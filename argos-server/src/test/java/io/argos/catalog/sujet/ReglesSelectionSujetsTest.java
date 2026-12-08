package io.argos.catalog.sujet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Règle de sélection d'une source partagée et exemples rejoués (SUJ-09-S1 à S5). */
class ReglesSelectionSujetsTest {

    private static final String JOURNAL = "journal-github";

    /** Règle de la fiche {@code github-actions}, source partagée avec {@code github-copilot} (exemples de test). */
    private static RegleSelection reglesActions() {
        return new RegleSelection(List.of("actions"), List.of("actions", "runners", "workflow"), List.of("copilot"),
                List.of(new ExempleSelection("actions", "Larger runners are generally available"),
                        new ExempleSelection("actions", "GitHub Actions: new workflow syntax")),
                List.of(new ExempleSelection("copilot", "GitHub Copilot code review is generally available"),
                        new ExempleSelection("actions", "Copilot coding agent now runs on GitHub Actions")));
    }

    /** Règle de la fiche {@code github-copilot} (exemples de test). */
    private static RegleSelection reglesCopilot() {
        return new RegleSelection(List.of("copilot"), List.of("copilot"), List.of(),
                List.of(new ExempleSelection("copilot", "GitHub Copilot code review is generally available"),
                        new ExempleSelection("copilot", "Copilot coding agent now runs on GitHub Actions")),
                List.of(new ExempleSelection("actions", "Larger runners are generally available"),
                        new ExempleSelection("security", "Secret scanning alerts for Copilot-free repositories")));
    }

    private static FicheSujet fiche(String identifiant, RegleSelection regle) {
        return new FicheSujet(1, identifiant, "Libellé " + identifiant, "Description.", "developpement", "developpeur",
                "outil", null, new CriteresSujet(null, null, List.of(JOURNAL), null), regle);
    }

    /** SUJ-09-S1 : une annonce Copilot qui mentionne GitHub va à github-copilot et pas à github-actions. */
    @Test
    void suj09S1UneAnnonceCopilotNEstPasRattacheeAGithubActions() {
        String rubrique = "copilot";
        String titre = "GitHub Copilot coding agent is now available in GitHub Mobile";

        assertTrue(reglesCopilot().retient(rubrique, titre));
        assertFalse(reglesActions().retient(rubrique, titre));
    }

    /** SUJ-09-S1 : le terme exclu écarte l'annonce même rangée dans la rubrique que lit le sujet. */
    @Test
    void unTermeExcluEcarteLaPublicationDeLaRubriqueLue() {
        assertFalse(reglesActions().retient("actions", "Copilot coding agent now runs on GitHub Actions"));
        assertTrue(reglesActions().retient("actions", "Larger runners are generally available"));
    }

    @Test
    void laRubriqueEtLeTermeInclusSontTousDeuxRequis() {
        RegleSelection regle = reglesActions();

        assertFalse(regle.retient("security", "Actions workflow permissions"), "rubrique non lue");
        assertFalse(regle.retient("actions", "Nouveautés du mois"), "aucun terme inclus");
        assertFalse(regle.retient(null, "Actions workflow permissions"));
        assertFalse(regle.retient("actions", null));
    }

    @Test
    void laComparaisonIgnoreCasseEtAccents() {
        RegleSelection regle = new RegleSelection(List.of("Évolutions"), List.of("Génération"), List.of("brouillon"),
                List.of(), List.of());

        assertTrue(regle.retient("evolutions", "GENERATION de code"));
        assertFalse(regle.retient("evolutions", "génération de code (BROUILLON)"));
    }

    @Test
    void laComparaisonPorteSurDesMotsEntiers() {
        RegleSelection regle = new RegleSelection(List.of("actions"), List.of("action"), List.of("ia"), List.of(),
                List.of());

        assertTrue(regle.retient("actions", "Action requise sur les secrets"));
        assertFalse(regle.retient("actions", "Reactions et réactions"), "« action » n'est pas dans « reactions »");
        assertTrue(regle.retient("actions", "Une action pour la dialectique"), "« ia » n'est pas dans « dialectique »");
    }

    @Test
    void uneRegleSansRubriqueNeRetientRien() {
        RegleSelection vide = new RegleSelection(null, List.of("actions"), null, null, null);

        assertFalse(vide.retient("actions", "Actions"));
    }

    /** SUJ-09-S1, S4 : le contrôle du catalogue rejoue les exemples des deux fiches qui partagent le journal. */
    @Test
    void suj09S1LesExemplesDesFichesPartageantUneSourceSontRejoues() {
        List<String> erreurs = ValidateurSujets.erreurs(
                List.of(fiche("github-actions", reglesActions()), fiche("github-copilot", reglesCopilot())),
                Set.of("developpeur"), Set.of("outil"));

        assertEquals(List.of(), erreurs);
    }

    /** SUJ-09-S4 : au moins deux publications pertinentes et deux hors sujet pour la fiche à source partagée. */
    @Test
    void suj09S4LaFicheAAuMoinsDeuxExemplesDeChaqueSorte() {
        assertTrue(reglesActions().exemplesPertinents().size() >= 2);
        assertTrue(reglesActions().exemplesHorsSujet().size() >= 2);
        assertFalse(reglesActions().rubriquesSource().isEmpty());
        assertFalse(reglesActions().termesInclus().isEmpty());
        assertFalse(reglesActions().termesExclus().isEmpty());
    }

    /** SUJ-09-S2 et S5 : une règle modifiée fait échouer le contrôle sur l'exemple qu'elle classe mal. */
    @Test
    void suj09S2EtS5UneRegleQuiClasseMalUnExempleFaitEchouerLeControle() {
        RegleSelection sansExclusion = new RegleSelection(List.of("actions"),
                List.of("actions", "runners", "workflow"), List.of(), reglesActions().exemplesPertinents(),
                reglesActions().exemplesHorsSujet());
        RegleSelection tropEtroite = new RegleSelection(List.of("actions"), List.of("runners"), List.of("copilot"),
                reglesActions().exemplesPertinents(), reglesActions().exemplesHorsSujet());
        FicheSujet copilot = fiche("github-copilot", reglesCopilot());

        List<String> horsSujetRetenu = ValidateurSujets.erreurs(List.of(fiche("github-actions", sansExclusion), copilot),
                Set.of("developpeur"), Set.of("outil"));
        List<String> pertinentEcarte = ValidateurSujets.erreurs(List.of(fiche("github-actions", tropEtroite), copilot),
                Set.of("developpeur"), Set.of("outil"));

        assertEquals(1, horsSujetRetenu.size(), horsSujetRetenu.toString());
        assertTrue(horsSujetRetenu.get(0).contains("github-actions")
                && horsSujetRetenu.get(0).contains("Copilot coding agent now runs on GitHub Actions"));
        assertEquals(1, pertinentEcarte.size(), pertinentEcarte.toString());
        assertTrue(pertinentEcarte.get(0).contains("github-actions")
                && pertinentEcarte.get(0).contains("GitHub Actions: new workflow syntax"));
    }
}
