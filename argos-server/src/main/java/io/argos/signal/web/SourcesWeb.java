package io.argos.signal.web;

import java.sql.Connection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.ingestion.web.GardeAdresses;
import io.argos.ingestion.web.RecuperateurWeb;
import io.argos.ingestion.web.RecuperationRefusee;
import io.argos.commun.ContexteBase;
import io.argos.commun.Conversions;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;
import io.argos.commun.RegleViolee;
import io.argos.commun.ContexteBase.Contexte;
import io.argos.signal.analyse.AnalysesOccupees;
import io.argos.signal.analyse.ContenusEnMemoire;
import io.argos.signal.analyse.ContenusEnMemoireOccupes;
import io.argos.signal.analyse.DemandesParCompte;

/**
 * Sources de veille web d'un espace ou personnelles (WEB-01, WEB-02, WEB-03, Q-3).
 *
 * <p>Ce service ne décide d'aucune autorisation : la couche d'exposition vérifie qu'une source
 * d'espace est créée ou supprimée par un administrateur de l'espace. Chaque transaction s'exécute
 * sous le rôle {@code argos_app} avec le compte de l'appelant ({@link ContexteBase}) : les politiques
 * de la migration V10 refont le contrôle (source personnelle visible de son seul propriétaire,
 * source d'espace visible de ses membres et créée par ses administrateurs).
 *
 * <p>Une adresse n'est enregistrée qu'après sa récupération réussie : adresse publique, redirections
 * vérifiées, contenu qui est bien un flux (WEB-01-S2) ou une page HTML. Aucune source n'est créée
 * sinon. L'adresse est enregistrée sous sa forme canonique (schéma et hôte en minuscules, port par
 * défaut et fragment retirés) : deux écritures d'une même adresse ne contournent pas l'unicité.
 *
 * <p>Le contenu est récupéré hors de toute place d'analyse, puis lu sous une place d'analyse (R-19), une seule fois, sous
 * un jeton de contenu ({@link ContenusEnMemoire}, WEB-12) pris après la borne du compte et la validation de l'adresse et
 * rendu à la fin de la lecture : sans jeton libre, aucune requête n'est émise. La lecture sert à valider l'adresse, à
 * nommer la source et à sa première collecte. La source est ensuite insérée puis
 * sa première collecte enregistrée sous son verrou de collecte, pris avant l'insertion : le planificateur ne la
 * collecte pas en même temps. Si l'enregistrement échoue, la source reste enregistrée à l'état {@code EN_ERREUR} avec
 * son motif et le planificateur la reprend après l'attente d'un échec.
 *
 * <p>La source ajoutée reçoit son thème de la règle automatique (WEB-11, {@link RangementAutomatique}) ; un thème que le compte
 * change ou retire ensuite est tenu pour choisi.
 *
 * <p>Un compte a au plus un ajout ou une collecte à la demande en cours ({@link DemandesParCompte}).
 */
@ApplicationScoped
public class SourcesWeb {

    /** Demande de création ; {@code espaceId} n'est renseigné que pour une source d'espace. */
    public record Demande(String portee, UUID espaceId, String type, String adresse, String libelle) {
    }

    private static final Logger LOG = Logger.getLogger(SourcesWeb.class);

    /** Longueur maximale du libellé, celle de la colonne {@code source_web.libelle}. */
    static final int LIBELLE_MAX = 200;

    private static final String COLONNES = """
            id, portee, espace_id, proprietaire_id, type, adresse, libelle, etat, echecs_consecutifs, derniere_erreur,
            derniere_collecte_le, dernier_succes_le, prochaine_collecte_le, cree_le, theme,
            theme IS NOT NULL AND theme_provenance = 'AUTOMATIQUE'""";

    @Inject
    ContexteBase base;

    @Inject
    RecuperateurWeb recuperateur;

    @Inject
    CollecteWeb collecte;

    @Inject
    StockActualites stock;

    @Inject
    DemandesParCompte demandes;

    @Inject
    ContenusEnMemoire contenus;

    @Inject
    RangementAutomatique rangement;

    @ConfigProperty(name = "argos.veille-web.sources-personnelles-max", defaultValue = "50")
    int sourcesPersonnellesMax;

    /**
     * Valide l'adresse et son contenu, enregistre la source puis intègre sa première collecte.
     *
     * @throws RegleViolee {@code ANALYSE_EN_COURS} si le compte a déjà une demande de veille web en cours ; aucune
     *         requête n'est émise
     * @throws AnalysesOccupees sans jeton de contenu libre ({@link ContenusEnMemoireOccupes}), aucune requête n'étant
     *         émise, ou si aucune place d'analyse ne se libère à temps après la récupération
     */
    public SourceWeb creer(Demande demande, UUID compteId) {
        return demandes.admettre(compteId, () -> creerAdmise(demande, compteId));
    }

    private SourceWeb creerAdmise(Demande demande, UUID compteId) {
        Demande demandeValidee = valider(demande);
        if (SourceWeb.PERSONNELLE.equals(demandeValidee.portee())) {
            verifierLimite(compteId);
        }
        String adresse = sansRefus(compteId, () -> normaliser(demandeValidee.adresse()));
        UUID id = enregistrer(demandeValidee, adresse, compteId);
        return trouver(id, compteId).orElseThrow();
    }

    /**
     * Sous un jeton de contenu, récupère le contenu de l'adresse hors place et le lit sous une place ; puis, le jeton rendu,
     * insère la source et intègre sa première collecte.
     */
    private UUID enregistrer(Demande demande, String adresse, UUID compteId) {
        ContenuLu contenuLu = contenus.tenir("ajout de source web du compte " + compteId,
                () -> recupererEtLire(demande, adresse, compteId));
        CollecteWeb.Lecture lecture = contenuLu.lecture();
        String libelle = demande.libelle() != null ? demande.libelle()
                : !lecture.titre().isBlank() ? lecture.titre() : contenuLu.hote();
        boolean personnelle = SourceWeb.PERSONNELLE.equals(demande.portee());
        UUID id = UUID.randomUUID();
        UUID espace = personnelle ? null : demande.espaceId();
        String theme = rangement.pour(adresse, lecture.categorie()).orElse(null);
        try (StockActualites.Verrou verrou = stock.verrouiller(id).orElseThrow(
                () -> new IllegalStateException("verrou de la source " + id + " indisponible"))) {
            inserer(demande, compteId, new SourceAInserer(id, espace, personnelle, adresse, libelle, theme));
            collecte.premiereCollecte(id, lecture);
        }
        return id;
    }

    /** Lecture du contenu d'une adresse et hôte de son adresse finale, libellé par défaut : les octets reçus n'en sortent pas. */
    private record ContenuLu(CollecteWeb.Lecture lecture, String hote) {
    }

    private ContenuLu recupererEtLire(Demande demande, String adresse, UUID compteId) {
        RecuperateurWeb.Contenu contenu = sansRefus(compteId, () -> recuperateur.recuperer(adresse));
        CollecteWeb.Lecture lecture = sansRefus(compteId, () -> collecte.lireSousPlace(demande.type(), contenu));
        return new ContenuLu(lecture, contenu.adresseFinale().getHost());
    }

    /** Exécute une étape de la validation ; un refus de récupération ou de lecture devient une donnée invalide. */
    private static <T> T sansRefus(UUID compteId, Supplier<T> etape) {
        try {
            return etape.get();
        } catch (RecuperationRefusee refus) {
            LOG.infof(refus, "ajout de source web refusé pour le compte %s : %s (%s)", compteId, refus.motif(), refus.getMessage());
            throw new DonneeInvalide(refus.motif().name(), refus.message(), "adresse");
        }
    }

    /** Source à insérer, adresse et contenu validés ; le thème est celui de la règle automatique, nul si elle n'en donne pas. */
    private record SourceAInserer(UUID id, UUID espaceId, boolean personnelle, String adresse, String libelle, String theme) {
    }

    private void inserer(Demande demande, UUID compteId, SourceAInserer source) {
        base.executer(new Contexte(compteId, null, source.espaceId()), connexion -> {
            if (source.personnelle()) {
                Jdbc.unique(connexion, "SELECT pg_advisory_xact_lock(hashtext(?))", Jdbc.parametres("source_web:" + compteId),
                        resultat -> null);
                if (compterPersonnelles(connexion) >= sourcesPersonnellesMax) {
                    throw limite();
                }
            }
            try {
                Jdbc.modifier(connexion, """
                        INSERT INTO source_web (id, portee, espace_id, proprietaire_id, type, adresse, libelle, theme,
                                                theme_provenance, cree_par)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'AUTOMATIQUE', argos_compte_courant())
                        """, Jdbc.parametres(source.id(), demande.portee(), source.espaceId(),
                        source.personnelle() ? compteId : null, demande.type(), source.adresse(),
                        Conversions.couper(source.libelle(), LIBELLE_MAX), source.theme()));
            } catch (ErreurBase erreur) {
                if (erreur.violationUnicite()) {
                    throw new RegleViolee("SOURCE_EXISTANTE", "Cette adresse est déjà suivie.");
                }
                throw erreur;
            }
            return null;
        });
    }

    /**
     * Sources visibles du compte : les siennes et celles des espaces dont il est membre. Les sources éditoriales du
     * catalogue, tenues par le serveur, n'y figurent pas (SUJ-12-S6).
     */
    public List<SourceWeb> visibles(UUID compteId) {
        return base.executer(new Contexte(compteId, null, null), connexion -> lire(connexion,
                "SELECT " + COLONNES + " FROM source_web WHERE portee <> 'CATALOGUE' ORDER BY portee, libelle, id"));
    }

    /** Source visible du compte, hors sources éditoriales du catalogue (SUJ-12-S6). */
    public Optional<SourceWeb> trouver(UUID id, UUID compteId) {
        return base.executer(new Contexte(compteId, null, null), connexion -> lire(connexion,
                "SELECT " + COLONNES + " FROM source_web WHERE id = ? AND portee <> 'CATALOGUE'", id)).stream().findFirst();
    }

    /** Supprime une source visible ; renvoie faux si la politique RLS l'a refusé. */
    public boolean supprimer(SourceWeb source, UUID compteId) {
        return base.executer(new Contexte(compteId, null, source.espaceId()),
                connexion -> Jdbc.modifier(connexion, "DELETE FROM source_web WHERE id = ?", Jdbc.parametres(source.id())) == 1);
    }

    /**
     * Range une source dans un thème, ou l'en retire (thème nul) ; renvoie faux si la politique RLS a refusé la
     * modification. Le contrôle du rôle est celui de la couche d'exposition. Le thème, ou son absence, est dès lors choisi :
     * la règle automatique ne le remplace plus (WEB-11).
     *
     * @throws DonneeInvalide si le nom est refusé (voir {@link NomsDeTheme#valide})
     */
    public boolean changerTheme(SourceWeb source, String theme, UUID compteId) {
        String nom = theme == null ? null : NomsDeTheme.valide(theme);
        return base.executer(new Contexte(compteId, null, source.espaceId()),
                connexion -> Jdbc.modifier(connexion,
                        "UPDATE source_web SET theme = ?, theme_provenance = 'CHOISI' WHERE id = ?",
                        Jdbc.parametres(nom, source.id())) == 1);
    }

    private void verifierLimite(UUID compteId) {
        long nombre = base.executer(new Contexte(compteId, null, null), SourcesWeb::compterPersonnelles);
        if (nombre >= sourcesPersonnellesMax) {
            throw limite();
        }
    }

    private RegleViolee limite() {
        return new RegleViolee("LIMITE_SOURCES",
                "Nombre maximal de sources personnelles atteint (" + sourcesPersonnellesMax + ").");
    }

    private static long compterPersonnelles(Connection connexion) {
        return Jdbc.unique(connexion,
                "SELECT count(*) FROM source_web WHERE portee = 'PERSONNELLE' AND proprietaire_id = argos_compte_courant()",
                Jdbc.sansParametre(), resultat -> resultat.getLong(1)).orElse(0L);
    }

    /** Demande validée : portée et espace cohérents, type connu (flux par défaut), libellé nettoyé. */
    static Demande valider(Demande demande) {
        if (demande == null) {
            throw new DonneeInvalide("DONNEE_INVALIDE", "Demande vide.", "adresse");
        }
        String portee = portee(demande);
        String type = demande.type() == null ? SourceWeb.FLUX : demande.type().strip().toUpperCase(Locale.ROOT);
        if (!type.equals(SourceWeb.FLUX) && !type.equals(SourceWeb.PAGE)) {
            throw new DonneeInvalide("DONNEE_INVALIDE", "Type attendu : FLUX ou PAGE.", "type");
        }
        String libelle = demande.libelle() == null || demande.libelle().isBlank() ? null : demande.libelle().strip();
        return new Demande(portee, demande.espaceId(), type, demande.adresse(), libelle);
    }

    /** Portée normalisée : une source d'espace désigne son espace, une source personnelle n'en a pas. */
    private static String portee(Demande demande) {
        String portee = demande.portee() == null ? "" : demande.portee().strip().toUpperCase(Locale.ROOT);
        if (!portee.equals(SourceWeb.ESPACE) && !portee.equals(SourceWeb.PERSONNELLE)) {
            throw new DonneeInvalide("DONNEE_INVALIDE", "Portée attendue : ESPACE ou PERSONNELLE.", "portee");
        }
        if (portee.equals(SourceWeb.ESPACE) && demande.espaceId() == null) {
            throw new DonneeInvalide("DONNEE_INVALIDE", "Espace obligatoire pour une source d'espace.", "espaceId");
        }
        if (portee.equals(SourceWeb.PERSONNELLE) && demande.espaceId() != null) {
            throw new DonneeInvalide("DONNEE_INVALIDE", "Une source personnelle n'a pas d'espace.", "espaceId");
        }
        return portee;
    }

    /**
     * Forme canonique de l'adresse saisie, après son contrôle syntaxique (schéma http(s), hôte,
     * absence d'identifiants, longueur) ; une adresse refusée lève {@code ADRESSE_INVALIDE}.
     */
    static String normaliser(String adresse) {
        return Deduplication.adresse(GardeAdresses.analyser(adresse).toString());
    }

    private static List<SourceWeb> lire(Connection connexion, String sql, Object... parametres) {
        return Jdbc.lister(connexion, sql, Jdbc.parametres(parametres), resultat -> new SourceWeb(resultat.getObject(1, UUID.class),
                resultat.getString(2), resultat.getObject(3, UUID.class), resultat.getObject(4, UUID.class), resultat.getString(5),
                resultat.getString(6), resultat.getString(7), resultat.getString(8), resultat.getInt(9), resultat.getString(10),
                Conversions.instant(resultat, 11), Conversions.instant(resultat, 12), Conversions.instant(resultat, 13),
                Conversions.instant(resultat, 14), resultat.getString(15), resultat.getBoolean(16)));
    }
}
