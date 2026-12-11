package io.argos.catalog.media;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/** Fiche de média et contrôles du catalogue (ENT-08-S1, SUJ-09-S2 et S5 pour la règle de sélection). */
class ValidateurMediasTest {

    private static final String FLUX = "https://flux.exemple.invalid/mad-movies.xml";
    private static final String CONDITIONS = "https://exemple.invalid/conditions";

    private static FicheMedia fiche(String identifiant, String flux) {
        return new FicheMedia(FicheMedia.FORMAT_COURANT, identifiant, "Libellé " + identifiant, FamilleMedia.CINEMA, flux, CONDITIONS,
                null);
    }

    private static RegleMedia regleCinema() {
        return new RegleMedia(List.of("cinéma"), List.of("jeu vidéo"),
                List.of("Cinéma : le film du mois", "Le cinéma de genre"),
                List.of("Jeu vidéo : le test du mois", "Recette de saison"));
    }

    private static List<String> erreurs(FicheMedia... fiches) {
        return ValidateurMedias.erreurs(List.of(fiches));
    }

    private static void assertErreur(List<String> erreurs, String... fragments) {
        assertTrue(erreurs.stream().anyMatch(erreur -> List.of(fragments).stream().allMatch(erreur::contains)),
                "erreur attendue contenant " + List.of(fragments) + " parmi " + erreurs);
    }

    /** Une fiche complète, avec ou sans règle de sélection, est acceptée. */
    @Test
    void uneFicheCompleteEstAcceptee() {
        FicheMedia avecRegle = new FicheMedia(1, "avec-regle", "Média", FamilleMedia.CINEMA, FLUX, CONDITIONS, regleCinema());

        assertEquals(List.of(), erreurs(fiche("sans-regle", FLUX), avecRegle));
    }

    /** ENT-08-S1 : une fiche sans flux est refusée, l'erreur nomme le fichier et le champ {@code flux}. */
    @Test
    void ent08S1UneFicheSansFluxEstRefusee() {
        for (String absent : new String[] {null, "", "  "}) {
            assertErreur(erreurs(fiche("mad-movies", absent)), "catalog/medias/mad-movies.json", "« flux »", "absent");
        }
    }

    /** Le flux est une adresse http ou https absolue, sans identifiants ; toute autre forme est refusée. */
    @Test
    void unFluxMalFormeEstRefuse() {
        List<String> refuses = List.of("ftp://flux.exemple.invalid/f.xml", "flux.exemple.invalid/f.xml", "https://",
                "https://utilisateur:secret@flux.exemple.invalid/f.xml", "javascript:alert(1)", "https://exemple .invalid/f",
                "https://flux.exemple.invalid/" + "a".repeat(2000));
        for (String flux : refuses) {
            assertErreur(erreurs(fiche("mad-movies", flux)), "catalog/medias/mad-movies.json", "« flux »", "mal formé");
        }
    }

    /** Un flux en http simple est une adresse admise : la récupération contrôle l'adresse et le port. */
    @Test
    void unFluxHttpEstAdmis() {
        assertEquals(List.of(), erreurs(fiche("mad-movies", "http://flux.exemple.invalid/f.xml")));
    }

    /** Les conditions d'utilisation du flux sont consignées dans la fiche, sous forme d'adresse. */
    @Test
    void lesConditionsDuFluxSontExigees() {
        FicheMedia sansConditions = new FicheMedia(1, "mad-movies", "Média", FamilleMedia.CINEMA, FLUX, null, null);
        FicheMedia malFormees = new FicheMedia(1, "mad-movies", "Média", FamilleMedia.CINEMA, FLUX, "voir le site", null);

        assertErreur(erreurs(sansConditions), "catalog/medias/mad-movies.json", "« conditions »", "absent");
        assertErreur(erreurs(malFormees), "catalog/medias/mad-movies.json", "« conditions »", "mal formé");
    }

    @Test
    void unFormatDeFicheInconnuEstRefuse() {
        FicheMedia futur = new FicheMedia(2, "mad-movies", "Média", FamilleMedia.CINEMA, FLUX, CONDITIONS, null);

        assertErreur(erreurs(futur), "catalog/medias/mad-movies.json", "formatFiche", "2");
    }

    @Test
    void unIdentifiantAbsentOuMalFormeEstRefuse() {
        assertErreur(erreurs(fiche(null, FLUX)), "(sans identifiant)", "identifiant", "absent ou mal formé");
        assertErreur(erreurs(fiche("Mad Movies", FLUX)), "identifiant", "absent ou mal formé");
    }

    @Test
    void unLibelleVideEstRefuse() {
        FicheMedia sansNom = new FicheMedia(1, "mad-movies", " ", FamilleMedia.CINEMA, FLUX, CONDITIONS, null);

        assertErreur(erreurs(sansNom), "catalog/medias/mad-movies.json", "libelle", "absent");
    }

    /** La famille range les articles d'un média suivi dans un thème (F-Q60) : une fiche sans famille est refusée. */
    @Test
    void uneFicheSansFamilleEstRefusee() {
        FicheMedia sansFamille = new FicheMedia(1, "mad-movies", "Média", null, FLUX, CONDITIONS, null);

        assertErreur(erreurs(sansFamille), "catalog/medias/mad-movies.json", "famille", "absent");
    }

    @Test
    void unIdentifiantDeclareDeuxFoisEstRefuse() {
        assertErreur(erreurs(fiche("mad-movies", FLUX), fiche("mad-movies", FLUX)), "mad-movies", "identifiant",
                "déclaré deux fois");
    }

    /** Une règle sans terme à inclure est refusée : elle ne retiendrait rien. */
    @Test
    void uneRegleSansTermeAInclureEstRefusee() {
        RegleMedia sansTerme = new RegleMedia(List.of(), List.of(), regleCinema().exemplesPertinents(),
                regleCinema().exemplesHorsSujet());

        assertErreur(erreurs(new FicheMedia(1, "mad-movies", "Média", FamilleMedia.CINEMA, FLUX, CONDITIONS, sansTerme)),
                "catalog/medias/mad-movies.json", "regleSelection.termesInclus", "aucun terme à inclure");
    }

    /** Une règle déclare au moins deux exemples pertinents et deux exemples hors sujet, chacun avec un titre. */
    @Test
    void uneRegleSansAssezDExemplesEstRefusee() {
        RegleMedia peuDExemples = new RegleMedia(List.of("cinéma"), List.of(), List.of("Cinéma : le film du mois"),
                List.of("Recette de saison", " "));

        List<String> erreurs = erreurs(new FicheMedia(1, "mad-movies", "Média", FamilleMedia.CINEMA, FLUX, CONDITIONS, peuDExemples));

        assertErreur(erreurs, "regleSelection.exemplesPertinents", "au moins 2 exemples attendus, 1 déclarés");
        assertErreur(erreurs, "regleSelection.exemplesHorsSujet", "exemple sans titre");
    }

    /** Un seul message pour les exemples sans titre d'une liste ; des exemples illisibles ne sont pas rejoués. */
    @Test
    void lesExemplesSansTitreDUneListeDonnentUnSeulMessage() {
        RegleMedia illisible = new RegleMedia(List.of("cinéma"), List.of(), List.of("Cinéma : le film du mois"),
                List.of("Cinéma d'auteur à la maison", " ", ""));

        String prefixe = "catalog/medias/mad-movies.json : champ « regleSelection.";
        assertEquals(List.of(prefixe + "exemplesPertinents » : au moins 2 exemples attendus, 1 déclarés",
                prefixe + "exemplesHorsSujet » : exemple sans titre"),
                erreurs(new FicheMedia(1, "mad-movies", "Média", FamilleMedia.CINEMA, FLUX, CONDITIONS, illisible)));
    }

    /** Le rejeu nomme chaque exemple mal classé par son titre. */
    @Test
    void leRejeuNommeLExemple() {
        RegleMedia incoherente = new RegleMedia(List.of("cinéma"), List.of(),
                List.of("Cinéma : le film du mois", "Une série très attendue"),
                List.of("Recette de saison", "Cinéma d'auteur à la maison"));

        String prefixe = "catalog/medias/mad-movies.json : champ « regleSelection.";
        assertEquals(List.of(prefixe + "exemplesPertinents » : l'exemple « Une série très attendue » est écarté par la règle",
                prefixe + "exemplesHorsSujet » : l'exemple « Cinéma d'auteur à la maison » est retenu par la règle"),
                erreurs(new FicheMedia(1, "mad-movies", "Média", FamilleMedia.CINEMA, FLUX, CONDITIONS, incoherente)));
    }

    /** SUJ-09-S2 : un exemple pertinent écarté par la règle fait échouer le chargement, en nommant l'exemple. */
    @Test
    void unExemplePertinentEcarteEstRefuse() {
        RegleMedia incoherente = new RegleMedia(List.of("cinéma"), List.of(),
                List.of("Cinéma : le film du mois", "Une série très attendue"), regleCinema().exemplesHorsSujet());

        assertErreur(erreurs(new FicheMedia(1, "mad-movies", "Média", FamilleMedia.CINEMA, FLUX, CONDITIONS, incoherente)),
                "catalog/medias/mad-movies.json", "regleSelection.exemplesPertinents", "Une série très attendue",
                "écarté par la règle");
    }

    /** SUJ-09-S5 : un exemple hors sujet retenu par la règle fait échouer le chargement, en nommant l'exemple. */
    @Test
    void unExempleHorsSujetRetenuEstRefuse() {
        RegleMedia incoherente = new RegleMedia(List.of("cinéma"), List.of(), regleCinema().exemplesPertinents(),
                List.of("Recette de saison", "Cinéma d'auteur à la maison"));

        assertErreur(erreurs(new FicheMedia(1, "mad-movies", "Média", FamilleMedia.CINEMA, FLUX, CONDITIONS, incoherente)),
                "catalog/medias/mad-movies.json", "regleSelection.exemplesHorsSujet", "Cinéma d'auteur à la maison",
                "retenu par la règle");
    }

    /** La règle compare des mots entiers, sans tenir compte de la casse ni des accents ; un terme exclu écarte. */
    @Test
    void laRegleRetientParMotsEntiersSansCasseNiAccents() {
        RegleMedia regle = regleCinema();

        assertTrue(regle.retient("CINEMA : la sélection d'avril"));
        assertFalse(regle.retient("Cinémathèque : la sélection d'avril"));
        assertFalse(regle.retient("Cinéma et jeu vidéo : un rapprochement"));
        assertFalse(regle.retient(null));
    }

    @Test
    void uneFicheSansRegleRetientTout() {
        FicheMedia avecRegle = new FicheMedia(1, "avec-regle", "Média", FamilleMedia.CINEMA, FLUX, CONDITIONS, regleCinema());

        assertTrue(fiche("mad-movies", FLUX).retient("N'importe quel titre"));
        assertFalse(avecRegle.retient("Recette de saison"));
    }
}
