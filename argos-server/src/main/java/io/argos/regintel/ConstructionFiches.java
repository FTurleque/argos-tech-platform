package io.argos.regintel;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;

import io.argos.aigateway.ReponseIa;
import io.argos.catalog.dictionnaire.LectureDomaines;
import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Construction des fiches d'analyse lues par {@link FichesEnBase} : colonnes lues, fiche tirée d'une ligne, puis
 * domaines rattachés et historique lus pour toutes les fiches ensemble, sur la connexion de l'appelant et donc sous son
 * contexte RLS.
 */
@ApplicationScoped
class ConstructionFiches {

    /** Colonnes d'une fiche et de son texte officiel, lues par {@link #fiche}. */
    static final String COLONNES_FICHE = """
            f.id, f.espace_id, f.etat_validation, f.etat_suivi, f.resume, f.resume_origine, f.date_effet,
            f.date_effet_origine, f.date_effet_ia, f.articles_modifies, f.demande_url, f.demande_forge, f.demande_etat,
            f.decide_le, argos_expert_fiche(f.id),
            t.id, t.identifiant, t.nature, t.numero, t.nor, t.ministere, t.titre, t.date_publication, t.date_signature,
            t.date_effet, t.motif_date_effet, t.codes_ids, t.codes_libelles, t.articles_modifies, t.extrait,
            t.archive, t.collecte_le""";

    @Inject
    LectureDomaines domainesMetier;

    @ConfigProperty(name = "argos.reglementaire.legifrance.url")
    String legifrance;

    /**
     * Fiches complétées de leurs domaines rattachés et, sur demande, de leur historique, lus pour toutes les fiches
     * ensemble : le nombre de requêtes ne dépend pas du nombre de fiches.
     */
    List<FicheAnalyse> completer(Connection connexion, List<FicheAnalyse> fiches, boolean avecHistorique) {
        if (fiches.isEmpty()) {
            return fiches;
        }
        Jdbc.Liaison parFiches = Jdbc.parametres(new Jdbc.Tableau("uuid", fiches.stream().map(FicheAnalyse::id).toList()));
        Map<UUID, List<FicheAnalyse.DomaineRattache>> domaines = domaines(connexion, fiches, parFiches);
        Map<UUID, List<FicheAnalyse.EvenementHistorique>> historiques =
                avecHistorique ? historiques(connexion, parFiches) : Map.of();
        List<FicheAnalyse> resultat = new ArrayList<>();
        for (FicheAnalyse analyse : fiches) {
            resultat.add(new FicheAnalyse(analyse.id(), analyse.espaceId(), analyse.texte(), analyse.etatValidation(),
                    analyse.etatSuivi(), analyse.libelleSuivi(), analyse.resume(), analyse.resumeOrigine(), analyse.mentionIa(),
                    analyse.dateEffet(), analyse.dateEffetOrigine(), analyse.dateEffetLibelle(), analyse.motifDateEffet(),
                    analyse.dateEffetIa(), analyse.articlesModifies(), domaines.getOrDefault(analyse.id(), List.of()),
                    analyse.demande(), analyse.decideLe(), analyse.peutExpertiser(), analyse.mentionValidation(),
                    analyse.mentionAvisJuridique(), analyse.mentionSource(),
                    historiques.getOrDefault(analyse.id(), List.of())));
        }
        return resultat;
    }

    /** Domaines rattachés à chaque fiche, avec les libellés publiés par {@code catalog} (ARCH-0053). */
    private Map<UUID, List<FicheAnalyse.DomaineRattache>> domaines(Connection connexion, List<FicheAnalyse> fiches,
            Jdbc.Liaison parFiches) {
        Map<LectureDomaines.CodeDomaine, String> libelles = domainesMetier.libelles(connexion,
                fiches.stream().map(FicheAnalyse::espaceId).distinct().toList());
        Map<UUID, List<FicheAnalyse.DomaineRattache>> domaines = new LinkedHashMap<>();
        Jdbc.lister(connexion, """
                SELECT fd.fiche_id, fd.domaine, fd.espace_id, fd.origine, fd.confiance, fd.motif FROM fiche_domaine fd
                WHERE fd.fiche_id = ANY (?) ORDER BY fd.fiche_id, fd.domaine
                """, parFiches, lignes -> {
                    Integer confiance = lignes.getObject(5) == null ? null : lignes.getInt(5);
                    String libelle = libelles.get(
                            new LectureDomaines.CodeDomaine(lignes.getObject(3, UUID.class), lignes.getString(2)));
                    return Map.entry(lignes.getObject(1, UUID.class), new FicheAnalyse.DomaineRattache(lignes.getString(2),
                            libelle, lignes.getString(4), confiance, lignes.getString(6)));
                }).forEach(ligne -> domaines.computeIfAbsent(ligne.getKey(), ficheId -> new ArrayList<>()).add(ligne.getValue()));
        return domaines;
    }

    private static Map<UUID, List<FicheAnalyse.EvenementHistorique>> historiques(Connection connexion, Jdbc.Liaison parFiches) {
        Map<UUID, List<FicheAnalyse.EvenementHistorique>> historiques = new LinkedHashMap<>();
        Jdbc.lister(connexion, """
                SELECT fiche_id, action, detail::text, auteur, le FROM fiche_historique
                WHERE fiche_id = ANY (?) ORDER BY le, id
                """, parFiches, lignes -> Map.entry(lignes.getObject(1, UUID.class), new FicheAnalyse.EvenementHistorique(
                        lignes.getString(2), lignes.getString(3), lignes.getObject(4, UUID.class),
                        Conversions.instant(lignes, 5))))
                .forEach(ligne -> historiques.computeIfAbsent(ligne.getKey(), ficheId -> new ArrayList<>()).add(ligne.getValue()));
        return historiques;
    }

    /** Fiche lue d'une ligne de {@link #COLONNES_FICHE}, sans domaines ni historique ({@link #completer}). */
    FicheAnalyse fiche(ResultSet resultat) throws SQLException {
        UUID id = resultat.getObject(1, UUID.class);
        UUID espace = resultat.getObject(2, UUID.class);
        String validation = resultat.getString(3);
        CycleVie.Etat suivi = CycleVie.Etat.valueOf(resultat.getString(4));
        String resume = resultat.getString(5);
        String resumeOrigine = resultat.getString(6);
        LocalDate effet = resultat.getObject(7, LocalDate.class);
        String effetOrigine = resultat.getString(8);
        LocalDate effetIa = resultat.getObject(9, LocalDate.class);
        List<String> articles = TextesOfficiels.tableau(resultat.getArray(10));
        String demandeUrl = resultat.getString(11);
        String demandeForge = resultat.getString(12);
        String demandeEtat = resultat.getString(13);
        Instant decide = Conversions.instant(resultat, 14);
        boolean expert = resultat.getBoolean(15);
        TexteOfficiel texteOfficiel = TextesOfficiels.texte(resultat, 16);
        LocalDate miseAJour = FicheAnalyse.dateMiseAJour(resultat.getString(31), Conversions.instant(resultat, 32));
        String base = legifrance.replaceAll("/+$", "");
        FicheAnalyse.Texte texte = new FicheAnalyse.Texte(texteOfficiel.identifiant(), texteOfficiel.nature(),
                texteOfficiel.numero(), texteOfficiel.nor(), texteOfficiel.ministere(), texteOfficiel.titre(),
                texteOfficiel.datePublication(), texteOfficiel.codes(), base + "/jorf/id/" + texteOfficiel.identifiant(),
                base + "/loda/id/" + texteOfficiel.identifiant());
        String mentionValidation = switch (validation) {
            case "VALIDEE" -> FicheAnalyse.MENTION_VALIDEE;
            case "REJETEE" -> "rejetée par l'expert métier : non diffusée";
            default -> "en attente de validation par l'expert métier : non diffusée";
        };
        String motif = "TEXTE".equals(effetOrigine) ? texteOfficiel.motifDateEffet()
                : "EXPERT".equals(effetOrigine) ? "date corrigée par l'expert métier" : null;
        return new FicheAnalyse(id, espace, texte, validation, suivi, CycleVie.libelle(suivi), resume, resumeOrigine,
                "IA".equals(resumeOrigine) ? ReponseIa.MENTION : null, effet, effetOrigine,
                effet == null ? DatesTexte.DATE_A_CONFIRMER : effet.toString(), motif, effetIa, articles, List.of(),
                demandeUrl == null ? null : new FicheAnalyse.Demande(demandeUrl, demandeForge, demandeEtat),
                decide, expert, mentionValidation, FicheAnalyse.AVIS_JURIDIQUE,
                FicheAnalyse.mentionSource(miseAJour), List.of());
    }
}
