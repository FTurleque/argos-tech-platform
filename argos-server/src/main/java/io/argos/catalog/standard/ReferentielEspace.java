package io.argos.catalog.standard;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

import io.argos.commun.ContexteBase;
import io.argos.commun.ContexteBase.Contexte;
import io.argos.commun.Conversions;
import io.argos.commun.ErreurBase;
import io.argos.commun.Introuvable;
import io.argos.commun.Jdbc;
import io.argos.commun.RegleViolee;
import io.argos.execution.PublicationAsynchrone;
import io.argos.horloge.LectureHeure;

/**
 * Référentiel des standards d'un espace (RAD-01, RAD-02, RAD-06) : chaque espace construit le sien,
 * sans référentiel modèle (Q-3, ADR-0025).
 *
 * <p>Les lectures et les écritures demandées par un compte s'exécutent sous le rôle {@code argos_app}
 * avec l'espace courant ({@link ContexteBase}) : la RLS de la migration V12 n'expose le référentiel
 * qu'aux membres de l'espace et n'en accepte la modification que d'un administrateur. Le contrôle du
 * rôle reste fait en amont par l'API, qui répond 403 à un lecteur (RAD-02-S1).
 *
 * <p>Une suggestion de l'IA ({@link #suggerer}) est enregistrée en attente par un traitement technique
 * et ne modifie jamais le référentiel : seul un administrateur l'applique ({@link #decider}, RAD-02-S2).
 * Un changement de statut ou de version recommandée publie {@link StandardModifie} après validation
 * de la transaction (RAD-06).
 */
@ApplicationScoped
public class ReferentielEspace {

    /** Entrée du référentiel d'un espace. */
    public record EntreeReferentiel(UUID id, UUID espaceId, String cle, String libelle, ReferentielStandards.Statut statut,
            String versionRecommandee, String responsable, String justification, LocalDate dateRevue,
            String produitCycleVie, Instant modifieLe) {
    }

    /** Valeurs successives d'une entrée. */
    public record Version(ReferentielStandards.Statut statut, String versionRecommandee, String responsable,
            String justification, LocalDate dateRevue, String origine, UUID modifiePar, Instant modifieLe) {
    }

    /** Suggestion en attente ou décidée. */
    public record Suggestion(UUID id, UUID espaceId, String cle, ReferentielStandards.Statut statut,
            String versionRecommandee, String justification, String origine, String etat, Instant creeLe,
            Instant decideLe) {
    }

    /** Décision d'un administrateur sur une suggestion : responsable et date de revue complètent une nouvelle entrée. */
    public record Decision(boolean accepter, String responsable, String dateRevue) {
    }

    private static final String COLONNES = """
            SELECT id, espace_id, cle, libelle, statut, version_recommandee, responsable, justification, date_revue,
                   produit_cycle_vie, modifie_le FROM standard_technologie
            """;

    private static final String ENTREES_DE_L_ESPACE = COLONNES + " WHERE espace_id = ? ORDER BY lower(libelle), cle";

    private static final String ENTREE_PAR_CLE = COLONNES + " WHERE espace_id = ? AND cle = ?";

    private static final String ENTREE_PAR_CLE_VERROUILLEE = ENTREE_PAR_CLE + " FOR UPDATE";

    @Inject
    Clock horloge;

    @Inject
    ContexteBase base;

    @Inject
    Jdbc jdbc;

    @Inject
    Event<StandardModifie> modifications;

    @Inject
    PublicationAsynchrone publication;

    /** Référentiel de l'espace, par libellé. */
    public List<EntreeReferentiel> lister(UUID compteId, UUID espaceId) {
        return base.executer(new Contexte(compteId, null, espaceId),
                connexion -> Jdbc.lister(connexion, ENTREES_DE_L_ESPACE, Jdbc.parametres(espaceId), ReferentielEspace::entree));
    }

    /**
     * Crée ou modifie l'entrée de la technologie dans l'espace (RAD-01), avec une ligne d'historique.
     * Une saisie invalide est refusée sans rien modifier (RAD-01-S2).
     */
    public EntreeReferentiel enregistrer(UUID compteId, UUID espaceId, SaisieStandard saisie) {
        SaisieStandard.Validee saisieValidee = Objects.requireNonNull(saisie, "saisie").valider();
        Resultat bilan = base.executer(new Contexte(compteId, null, espaceId),
                connexion -> appliquer(connexion, compteId, espaceId, saisieValidee, "SAISIE"));
        bilan.changement().ifPresent(changement -> publication.publier(modifications, changement));
        return bilan.entree();
    }

    /** Historique d'une technologie, du plus récent au plus ancien ; vide si elle est absente. */
    public List<Version> historique(UUID compteId, UUID espaceId, String cle) {
        return base.executer(new Contexte(compteId, null, espaceId), connexion -> Jdbc.lister(connexion, """
                SELECT h.statut, h.version_recommandee, h.responsable, h.justification, h.date_revue, h.origine,
                       h.modifie_par, h.modifie_le
                FROM standard_historique h JOIN standard_technologie s ON s.id = h.standard_id
                WHERE s.espace_id = ? AND s.cle = ? ORDER BY h.modifie_le DESC, h.id
                """, Jdbc.parametres(espaceId, cle), ReferentielEspace::version));
    }

    private static Version version(ResultSet resultat) throws SQLException {
        return new Version(ReferentielStandards.Statut.valueOf(resultat.getString(1)), resultat.getString(2),
                resultat.getString(3), resultat.getString(4), resultat.getObject(5, LocalDate.class), resultat.getString(6),
                resultat.getObject(7, UUID.class), Conversions.instant(resultat, 8));
    }

    /**
     * Enregistre une suggestion de l'IA en attente de décision (RAD-02-S2, RAD-08). Traitement technique : le
     * référentiel n'est ni lu ni modifié ; la suggestion n'a d'effet qu'acceptée par un administrateur. Une
     * suggestion encore en attente pour la même technologie de l'espace n'est pas dupliquée (RAD-08-S2).
     *
     * @return identifiant de la suggestion enregistrée, vide si une suggestion était déjà en attente
     */
    public Optional<UUID> suggerer(UUID espaceId, String cle, String statut, String versionRecommandee, String justification) {
        SaisieStandard.Validee saisieValidee = new SaisieStandard(cle, null, statut, versionRecommandee, "IA", justification,
                LectureHeure.jour(horloge).toString(), null).valider();
        UUID id = UUID.randomUUID();
        int inserees = jdbc.modifier("""
                INSERT INTO standard_suggestion (id, espace_id, cle, statut, version_recommandee, justification, origine, cree_le)
                SELECT ?, ?, ?, ?, ?, ?, 'IA', ?
                WHERE NOT EXISTS (SELECT 1 FROM standard_suggestion
                                  WHERE espace_id = ? AND cle = ? AND etat = 'EN_ATTENTE')
                """, Jdbc.parametres(id, espaceId, saisieValidee.cle(), saisieValidee.statut().name(),
                saisieValidee.versionRecommandee(), saisieValidee.justification(), Conversions.utc(horloge.instant()), espaceId,
                saisieValidee.cle()));
        return inserees == 1 ? Optional.of(id) : Optional.empty();
    }

    /** Vrai si une suggestion attend une décision pour cette technologie de l'espace (traitement technique). */
    public boolean suggestionEnAttente(UUID espaceId, String cle) {
        return jdbc.unique("SELECT 1 FROM standard_suggestion WHERE espace_id = ? AND cle = ? AND etat = 'EN_ATTENTE'",
                Jdbc.parametres(espaceId, cle), resultat -> resultat.getInt(1)).isPresent();
    }

    /** Suggestions de l'espace, en attente d'abord. */
    public List<Suggestion> suggestions(UUID compteId, UUID espaceId) {
        return base.executer(new Contexte(compteId, null, espaceId), connexion -> Jdbc.lister(connexion, """
                SELECT id, espace_id, cle, statut, version_recommandee, justification, origine, etat, cree_le, decide_le
                FROM standard_suggestion WHERE espace_id = ?
                ORDER BY (etat = 'EN_ATTENTE') DESC, cree_le DESC, id
                """, Jdbc.parametres(espaceId), ReferentielEspace::suggestion));
    }

    private static Suggestion suggestion(ResultSet resultat) throws SQLException {
        return new Suggestion(resultat.getObject(1, UUID.class), resultat.getObject(2, UUID.class), resultat.getString(3),
                ReferentielStandards.Statut.valueOf(resultat.getString(4)), resultat.getString(5), resultat.getString(6),
                resultat.getString(7), resultat.getString(8), Conversions.instant(resultat, 9),
                Conversions.instant(resultat, 10));
    }

    /**
     * Décision d'un administrateur sur une suggestion en attente. Acceptée, elle s'applique comme une
     * saisie (validation, historique, annonce) ; le responsable et la date de revue viennent de la
     * décision ou, à défaut, de l'entrée existante. Rejetée, le référentiel est inchangé.
     *
     * @return l'entrée modifiée, absente pour un rejet
     */
    public Optional<EntreeReferentiel> decider(UUID compteId, UUID espaceId, UUID suggestionId, Decision decision) {
        Objects.requireNonNull(decision, "decision");
        Resultat bilan = base.executer(new Contexte(compteId, null, espaceId), connexion -> {
            Suggestion suggestion = lireSuggestion(connexion, espaceId, suggestionId);
            Resultat resultat = null;
            if (decision.accepter()) {
                Optional<EntreeReferentiel> existante = lire(connexion, espaceId, suggestion.cle(), false);
                SaisieStandard saisie = new SaisieStandard(suggestion.cle(), existante.map(EntreeReferentiel::libelle).orElse(null),
                        suggestion.statut().name(), suggestion.versionRecommandee(),
                        premier(decision.responsable(), existante.map(EntreeReferentiel::responsable).orElse(null)),
                        suggestion.justification(),
                        premier(decision.dateRevue(), existante.map(entree -> entree.dateRevue().toString()).orElse(null)),
                        existante.map(EntreeReferentiel::produitCycleVie).orElse(null));
                resultat = appliquer(connexion, compteId, espaceId, saisie.valider(), "SUGGESTION");
            }
            int decidees = Jdbc.modifier(connexion, """
                    UPDATE standard_suggestion SET etat = ?, decide_par = argos_compte_courant(), decide_le = now()
                    WHERE id = ? AND espace_id = ? AND etat = 'EN_ATTENTE'
                    """, Jdbc.parametres(decision.accepter() ? "ACCEPTEE" : "REJETEE", suggestionId, espaceId));
            if (decidees != 1) {
                throw new RegleViolee("SUGGESTION_DECIDEE", "La suggestion n'est plus en attente.");
            }
            return resultat;
        });
        if (bilan == null) {
            return Optional.empty();
        }
        bilan.changement().ifPresent(changement -> publication.publier(modifications, changement));
        return Optional.of(bilan.entree());
    }

    // ------------------------------------------------------------------ interne

    private record Resultat(EntreeReferentiel entree, Optional<StandardModifie> changement) {
    }

    /** Crée ou modifie l'entrée dans la transaction courante, écrit l'historique et décrit le changement éventuel. */
    private Resultat appliquer(Connection connexion, UUID compteId, UUID espaceId, SaisieStandard.Validee saisieValidee,
            String origine) {
        Optional<EntreeReferentiel> avant = lire(connexion, espaceId, saisieValidee.cle(), true);
        UUID id = avant.map(EntreeReferentiel::id).orElseGet(UUID::randomUUID);
        if (avant.isEmpty()) {
            inserer(connexion, id, espaceId, saisieValidee);
        } else {
            modifier(connexion, id, saisieValidee);
        }
        UUID historiqueId = UUID.randomUUID();
        Jdbc.modifier(connexion, """
                INSERT INTO standard_historique (id, standard_id, espace_id, statut, version_recommandee, responsable,
                    justification, date_revue, origine, modifie_par, modifie_le)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, argos_compte_courant(), now())
                """, Jdbc.parametres(historiqueId, id, espaceId, saisieValidee.statut().name(), saisieValidee.versionRecommandee(),
                saisieValidee.responsable(), saisieValidee.justification(), saisieValidee.dateRevue(), origine));
        EntreeReferentiel apres = lire(connexion, espaceId, saisieValidee.cle(), false).orElseThrow();
        Optional<StandardModifie> changement = avant
                .filter(precedente -> precedente.statut() != apres.statut()
                        || !Objects.equals(precedente.versionRecommandee(), apres.versionRecommandee()))
                .map(precedente -> new StandardModifie(espaceId, apres.cle(), apres.libelle(), precedente.statut(),
                        precedente.versionRecommandee(),
                        apres.statut(), apres.versionRecommandee(), apres.justification(), compteId, historiqueId));
        return new Resultat(apres, changement);
    }

    private static void inserer(Connection connexion, UUID id, UUID espaceId, SaisieStandard.Validee saisieValidee) {
        List<Object> valeurs = new ArrayList<>(Arrays.asList(id, espaceId, saisieValidee.cle()));
        valeurs.addAll(champs(saisieValidee));
        try {
            Jdbc.modifier(connexion, """
                    INSERT INTO standard_technologie (id, espace_id, cle, libelle, statut, version_recommandee, responsable,
                        justification, date_revue, produit_cycle_vie, cree_le, modifie_le, modifie_par)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, now(), now(), argos_compte_courant())
                    """, Jdbc.parametres(valeurs.toArray()));
        } catch (ErreurBase erreur) {
            if (erreur.violationUnicite()) {
                throw new RegleViolee("MODIFICATION_CONCURRENTE",
                        "Cette technologie vient d'être ajoutée au référentiel : rechargez puis recommencez.");
            }
            throw erreur;
        }
    }

    private static void modifier(Connection connexion, UUID id, SaisieStandard.Validee saisieValidee) {
        List<Object> valeurs = new ArrayList<>(champs(saisieValidee));
        valeurs.add(id);
        Jdbc.modifier(connexion, """
                UPDATE standard_technologie SET libelle = ?, statut = ?, version_recommandee = ?, responsable = ?,
                    justification = ?, date_revue = ?, produit_cycle_vie = ?, modifie_le = now(),
                    modifie_par = argos_compte_courant()
                WHERE id = ?
                """, Jdbc.parametres(valeurs.toArray()));
    }

    /** Champs saisis d'une entrée, dans l'ordre des colonnes écrites. */
    private static List<Object> champs(SaisieStandard.Validee saisieValidee) {
        return Arrays.asList(saisieValidee.libelle(), saisieValidee.statut().name(), saisieValidee.versionRecommandee(),
                saisieValidee.responsable(), saisieValidee.justification(), saisieValidee.dateRevue(),
                saisieValidee.produitCycleVie());
    }

    private static Optional<EntreeReferentiel> lire(Connection connexion, UUID espaceId, String cle, boolean verrouiller) {
        String requete = verrouiller ? ENTREE_PAR_CLE_VERROUILLEE : ENTREE_PAR_CLE;
        return Jdbc.unique(connexion, requete, Jdbc.parametres(espaceId, cle), ReferentielEspace::entree);
    }

    private static Suggestion lireSuggestion(Connection connexion, UUID espaceId, UUID suggestionId) {
        Suggestion lue = Jdbc.unique(connexion, """
                SELECT id, espace_id, cle, statut, version_recommandee, justification, origine, etat, cree_le, decide_le
                FROM standard_suggestion WHERE id = ? AND espace_id = ?
                """, Jdbc.parametres(suggestionId, espaceId), ReferentielEspace::suggestion)
                .orElseThrow(() -> new Introuvable("Aucune suggestion de cet espace ne porte cet identifiant."));
        if (!"EN_ATTENTE".equals(lue.etat())) {
            throw new RegleViolee("SUGGESTION_DECIDEE", "La suggestion n'est plus en attente.");
        }
        return lue;
    }

    private static EntreeReferentiel entree(ResultSet resultat) throws SQLException {
        return new EntreeReferentiel(resultat.getObject(1, UUID.class), resultat.getObject(2, UUID.class), resultat.getString(3),
                resultat.getString(4), ReferentielStandards.Statut.valueOf(resultat.getString(5)), resultat.getString(6),
                resultat.getString(7), resultat.getString(8), resultat.getObject(9, LocalDate.class), resultat.getString(10),
                Conversions.instant(resultat, 11));
    }

    private static String premier(String valeur, String defaut) {
        return valeur == null || valeur.isBlank() ? defaut : valeur;
    }
}
