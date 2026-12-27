package io.argos.catalog.sujet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Fiche de sujet et contrôles du catalogue (SUJ-01-S1 à S6, SUJ-09-S2 à S5). */
class ValidateurSujetsTest {

    private static final Set<String> PROFILS = Set.of("developpeur", "expert-metier");
    private static final Set<String> ICONES = Set.of("langage", "framework", "base-de-donnees", "outil");
    private static final String JOURNAL = "journal-github";

    private static CriteresSujet produits(String... produits) {
        return new CriteresSujet(null, null, null, List.of(produits));
    }

    private static FicheSujet fiche(String identifiant, CriteresSujet criteres, RegleSelection regle) {
        return new FicheSujet(FicheSujet.FORMAT_COURANT, identifiant, "Libellé " + identifiant,
                "Description de " + identifiant + ".", "developpement", "developpeur", "langage", List.of("mot"),
                criteres, regle);
    }

    private static FicheSujet fiche(String identifiant, CriteresSujet criteres) {
        return fiche(identifiant, criteres, null);
    }

    private static RegleSelection regle(String rubrique, String inclus, String exclus,
            List<ExempleSelection> pertinents, List<ExempleSelection> horsSujet) {
        return new RegleSelection(List.of(rubrique), List.of(inclus), exclus == null ? List.of() : List.of(exclus),
                pertinents, horsSujet);
    }

    private static RegleSelection regleCopilot() {
        return regle("copilot", "copilot", null,
                List.of(new ExempleSelection("copilot", "Copilot code review"),
                        new ExempleSelection("copilot", "Copilot coding agent")),
                List.of(new ExempleSelection("actions", "Larger runners"),
                        new ExempleSelection("security", "Secret scanning")));
    }

    private static List<String> erreurs(FicheSujet... fiches) {
        return ValidateurSujets.erreurs(List.of(fiches), PROFILS, ICONES);
    }

    private static void assertErreur(List<String> erreurs, String... fragments) {
        assertTrue(erreurs.stream().anyMatch(erreur -> List.of(fragments).stream().allMatch(erreur::contains)),
                "erreur attendue contenant " + List.of(fragments) + " parmi " + erreurs);
    }

    /** SUJ-01-S1 : une fiche complète est acceptée. */
    @Test
    void suj01S1UneFicheCompleteEstAcceptee() {
        FicheSujet openjdk = new FicheSujet(1, "openjdk", "OpenJDK", "Distributions du JDK et échéances de support.",
                "developpement", "developpeur", "langage", List.of("jdk"),
                produits("eclipse-temurin", "openjdk-builds-from-oracle"), null);

        assertEquals(List.of(), erreurs(openjdk));
    }

    /** SUJ-01-S2 : sans technologie, paquet, source, produit ni source éditoriale, l'erreur nomme le fichier et le champ. */
    @Test
    void suj01S2UneFicheSansCritereEstRefusee() {
        assertErreur(erreurs(fiche("vide", new CriteresSujet(null, null, null, null))),
                "catalog/sujets/vide.json", "criteres");
    }

    /** SUJ-01-S6 : une source éditoriale suffit comme unique critère ; la même fiche sans elle est refusée. */
    @Test
    void suj01S6UneSourceEditorialeSuffitCommeCritere() {
        assertEquals(List.of(), erreurs(fiche("quarkus", new CriteresSujet(null, null, null, null, List.of("quarkus-blog")))));

        List<String> sansCritere = erreurs(fiche("quarkus", new CriteresSujet(null, null, null, null, List.of())));
        assertEquals(1, sansCritere.size(), "une seule erreur : " + sansCritere);
        assertErreur(sansCritere, "catalog/sujets/quarkus.json", "criteres");
    }

    /** SUJ-01-S2 : chaque champ obligatoire absent est nommé. */
    @Test
    void suj01S2UnChampObligatoireAbsentEstNomme() {
        FicheSujet sansTexte = new FicheSujet(1, "texte", " ", null, null, null, null, null, produits("python"), null);

        List<String> erreurs = erreurs(sansTexte);

        for (String champ : List.of("libelle", "description", "categorie", "profil", "icone")) {
            assertErreur(erreurs, "catalog/sujets/texte.json", champ);
        }
    }

    /** SUJ-01-S3 : un profil absent du catalogue des profils est refusé en nommant fichier et valeur. */
    @Test
    void suj01S3UnProfilInconnuEstRefuse() {
        FicheSujet fiche = new FicheSujet(1, "x-profil", "Libellé", "Description.", "developpement", "inconnu",
                "langage", null, produits("python"), null);

        assertErreur(erreurs(fiche), "catalog/sujets/x-profil.json", "profil", "inconnu");
    }

    /** SUJ-01-S3 : une icône absente du jeu d'icônes est refusée en nommant fichier et valeur. */
    @Test
    void suj01S3UneIconeInconnueEstRefusee() {
        FicheSujet fiche = new FicheSujet(1, "x-icone", "Libellé", "Description.", "developpement", "developpeur",
                "logo-de-marque", null, produits("python"), null);

        assertErreur(erreurs(fiche), "catalog/sujets/x-icone.json", "icone", "logo-de-marque");
    }

    /** SUJ-01-S4 : une technologie, un paquet, une source propre ou un produit suffit comme unique critère. */
    @Test
    void suj01S4ChaqueTypeDeCritereSuffit() {
        FicheSujet technologie = fiche("par-technologie", new CriteresSujet(List.of("python"), null, null, null));
        FicheSujet paquet = fiche("par-paquet",
                new CriteresSujet(null, List.of("pkg:maven/io.quarkus/quarkus-core"), null, null));
        FicheSujet source = fiche("par-source", new CriteresSujet(null, null, List.of("blog-python"), null));
        FicheSujet produit = fiche("par-produit", produits("eclipse-temurin"));

        assertEquals(List.of(), erreurs(technologie, paquet, source, produit));
    }

    /** SUJ-01-S4 : un paquet qui n'est pas un PURL et une valeur de critère vide sont refusés. */
    @Test
    void unCritereMalFormeEstRefuse() {
        FicheSujet paquetIllisible = fiche("paquet-illisible",
                new CriteresSujet(List.of("python"), List.of("quarkus-core"), null, null));
        FicheSujet technologieVide = fiche("technologie-vide", new CriteresSujet(List.of(" "), null, null, List.of("python")));

        List<String> erreurs = erreurs(paquetIllisible, technologieVide);

        assertErreur(erreurs, "catalog/sujets/paquet-illisible.json", "criteres.paquets", "quarkus-core");
        assertErreur(erreurs, "catalog/sujets/technologie-vide.json", "criteres.technologies");
    }

    /** SUJ-01-S5 : une source partagée sans règle de sélection est refusée, pour chaque fiche concernée. */
    @Test
    void suj01S5UneSourcePartageeSansRegleEstRefusee() {
        FicheSujet actions = fiche("github-actions", new CriteresSujet(null, null, List.of(JOURNAL), null));
        FicheSujet copilot = fiche("github-copilot", new CriteresSujet(null, null, List.of("Journal-GitHub"), null),
                regleCopilot());

        List<String> erreurs = erreurs(actions, copilot);

        assertErreur(erreurs, "catalog/sujets/github-actions.json", "regleSelection", JOURNAL);
        assertEquals(1, erreurs.size(), "la fiche qui déclare une règle est acceptée : " + erreurs);
    }

    /** SUJ-01-S5 : les deux fiches qui partagent une source déclarent leur règle, le catalogue est accepté. */
    @Test
    void uneSourcePartageeAvecReglesEstAcceptee() {
        RegleSelection regleActions = regle("actions", "actions", "copilot",
                List.of(new ExempleSelection("actions", "Larger runners for Actions"),
                        new ExempleSelection("actions", "Actions workflow syntax")),
                List.of(new ExempleSelection("copilot", "Copilot code review"),
                        new ExempleSelection("actions", "Copilot coding agent and Actions")));
        FicheSujet actions = fiche("github-actions", new CriteresSujet(null, null, List.of(JOURNAL), null), regleActions);
        FicheSujet copilot = fiche("github-copilot", new CriteresSujet(null, null, List.of(JOURNAL), null),
                regleCopilot());

        assertEquals(List.of(), erreurs(actions, copilot));
    }

    /** SUJ-09-S3 : une source propre à un seul sujet n'exige pas de règle. */
    @Test
    void suj09S3UneSourceProprePeutSeDispenserDeRegle() {
        FicheSujet python = fiche("python", new CriteresSujet(List.of("python"), null, List.of("blog-python"), null));
        FicheSujet kotlin = fiche("kotlin", new CriteresSujet(null, null, List.of("blog-kotlin"), null));

        assertEquals(List.of(), erreurs(python, kotlin));
    }

    @Test
    void unIdentifiantDupliqueOuMalFormeEstRefuse() {
        FicheSujet premier = fiche("python", produits("python"));
        FicheSujet second = fiche("python", produits("python"));
        FicheSujet malForme = fiche("Python 3", produits("python"));

        List<String> erreurs = erreurs(premier, second, malForme);

        assertErreur(erreurs, "catalog/sujets/python.json", "identifiant", "déclaré deux fois");
        assertErreur(erreurs, "identifiant", "Python 3");
    }

    @Test
    void uneVersionDeFormatInconnueEstRefusee() {
        FicheSujet ancienne = new FicheSujet(2, "python", "Python", "Description.", "developpement", "developpeur",
                "langage", null, produits("python"), null);

        assertErreur(erreurs(ancienne), "catalog/sujets/python.json", "formatFiche");
    }

    /** SUJ-09-S4 : une règle déclare ses rubriques, ses termes inclus et au moins deux exemples de chaque sorte. */
    @Test
    void suj09S4UneRegleIncompleteEstRefusee() {
        RegleSelection incomplete = new RegleSelection(null, null, null,
                List.of(new ExempleSelection("copilot", "Copilot code review")), List.of());
        FicheSujet fiche = fiche("github-copilot", new CriteresSujet(null, null, List.of(JOURNAL), null), incomplete);

        List<String> erreurs = erreurs(fiche);

        assertErreur(erreurs, "catalog/sujets/github-copilot.json", "regleSelection.rubriquesSource");
        assertErreur(erreurs, "catalog/sujets/github-copilot.json", "regleSelection.termesInclus");
        assertErreur(erreurs, "catalog/sujets/github-copilot.json", "regleSelection.exemplesPertinents");
        assertErreur(erreurs, "catalog/sujets/github-copilot.json", "regleSelection.exemplesHorsSujet");
    }

    /** SUJ-09-S2 : un exemple hors sujet que la règle retient fait échouer le contrôle, fiche et exemple nommés. */
    @Test
    void suj09S2UnExempleHorsSujetRetenuEstRefuse() {
        RegleSelection trop = regle("copilot", "copilot", null,
                List.of(new ExempleSelection("copilot", "Copilot code review"),
                        new ExempleSelection("copilot", "Copilot coding agent")),
                List.of(new ExempleSelection("copilot", "Copilot pour les équipes"),
                        new ExempleSelection("actions", "Larger runners")));
        FicheSujet fiche = fiche("github-copilot", new CriteresSujet(null, null, List.of(JOURNAL), null), trop);

        assertErreur(erreurs(fiche), "catalog/sujets/github-copilot.json", "exemplesHorsSujet",
                "Copilot pour les équipes", "retenu");
    }

    /** SUJ-09-S5 : un exemple pertinent que la règle écarte fait échouer le contrôle, fiche et exemple nommés. */
    @Test
    void suj09S5UnExemplePertinentEcarteEstRefuse() {
        RegleSelection trop = regle("copilot", "copilot", null,
                List.of(new ExempleSelection("copilot", "Copilot code review"),
                        new ExempleSelection("copilot", "Assistant de programmation")),
                List.of(new ExempleSelection("actions", "Larger runners"),
                        new ExempleSelection("security", "Secret scanning")));
        FicheSujet fiche = fiche("github-copilot", new CriteresSujet(null, null, List.of(JOURNAL), null), trop);

        assertErreur(erreurs(fiche), "catalog/sujets/github-copilot.json", "exemplesPertinents",
                "Assistant de programmation", "écarté");
    }

    /** Un message par exemple sans rubrique ou sans titre ; des exemples illisibles ne sont pas rejoués. */
    @Test
    void chaqueExempleIllisibleEstSignale() {
        RegleSelection illisible = regle("copilot", "copilot", null, List.of(new ExempleSelection("copilot", "Copilot code review")),
                List.of(new ExempleSelection(null, "Copilot pour les équipes"), new ExempleSelection("actions", " ")));
        FicheSujet fiche = fiche("github-copilot", new CriteresSujet(null, null, List.of(JOURNAL), null), illisible);

        String prefixe = "catalog/sujets/github-copilot.json : champ « regleSelection.";
        assertEquals(List.of(prefixe + "exemplesPertinents » : au moins 2 exemples attendus, 1 déclarés",
                prefixe + "exemplesHorsSujet » : exemple sans rubrique ou sans titre",
                prefixe + "exemplesHorsSujet » : exemple sans rubrique ou sans titre"), erreurs(fiche));
    }

    /** Le rejeu nomme chaque exemple mal classé avec sa rubrique. */
    @Test
    void leRejeuNommeLExempleEtSaRubrique() {
        RegleSelection incoherente = regle("copilot", "copilot", null,
                List.of(new ExempleSelection("copilot", "Copilot code review"),
                        new ExempleSelection("copilot", "Assistant de programmation")),
                List.of(new ExempleSelection("copilot", "Copilot pour les équipes"),
                        new ExempleSelection("actions", "Larger runners")));
        FicheSujet fiche = fiche("github-copilot", new CriteresSujet(null, null, List.of(JOURNAL), null), incoherente);

        String prefixe = "catalog/sujets/github-copilot.json : champ « regleSelection.";
        assertEquals(List.of(
                prefixe + "exemplesPertinents » : l'exemple « Assistant de programmation » (rubrique « copilot »)"
                        + " est écarté par la règle",
                prefixe + "exemplesHorsSujet » : l'exemple « Copilot pour les équipes » (rubrique « copilot »)"
                        + " est retenu par la règle"),
                erreurs(fiche));
    }

    @Test
    void lesErreursDeToutesLesFichesSontRapportees() {
        FicheSujet premiere = fiche("un", new CriteresSujet(null, null, null, null));
        FicheSujet seconde = fiche("deux", new CriteresSujet(null, null, null, null));

        List<String> erreurs = erreurs(premiere, seconde);

        assertErreur(erreurs, "catalog/sujets/un.json", "criteres");
        assertErreur(erreurs, "catalog/sujets/deux.json", "criteres");
    }
}
