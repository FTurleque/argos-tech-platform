package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import io.argos.commun.DonneeInvalide;
import io.argos.inventory.ControleProprietaires;
import io.argos.inventory.DepotProjet;
import io.argos.scm.ParametresForges;
import io.argos.scm.ProprietairesAdmis;

/**
 * Saisies de l'administration des projets (INV-12-S6, INV-15) : une saisie invalide ou un dépôt dont le propriétaire
 * n'est pas admis est refusé par {@code DONNEE_INVALIDE} avec l'attribut en cause, avant tout appel au module
 * {@code inventory}.
 */
class SaisieProjetTest {

    private static final int NOM_TROP_LONG = 201;

    /** Forges dotées d'un jeton : seuls {@code org} (GitHub) et {@code groupe} (GitLab) sont admis. */
    private static final ControleProprietaires ADMIS = controle(Optional.of("jeton-gl"), Optional.of("jeton-gh"),
            List.of("groupe"), List.of("org"));

    private final UUID espace = UUID.randomUUID();

    private static ControleProprietaires controle(Optional<String> jetonGitlab, Optional<String> jetonGithub,
            List<String> groupesGitlab, List<String> proprietairesGithub) {
        return new ControleProprietaires(ProprietairesAdmis.depuis(new ParametresForges(Duration.ofSeconds(1),
                "http://localhost:1/gl", "http://localhost:1/gh", jetonGitlab, jetonGithub, groupesGitlab, proprietairesGithub)));
    }

    private static DonneeInvalide refuse(Executable saisie, String attribut) {
        DonneeInvalide erreur = assertThrows(DonneeInvalide.class, saisie, attribut);
        assertEquals("DONNEE_INVALIDE", erreur.code());
        assertEquals(attribut, erreur.attribut());
        return erreur;
    }

    private static SaisieProjet.Depot depot(String forge, String identifiant) {
        return new SaisieProjet.Depot(forge, identifiant, "main", null, null, null);
    }

    private static DepotProjet saisir(SaisieProjet.Depot depot) {
        return SaisieProjet.depot(depot, ADMIS);
    }

    /** INV-12-S6 : nom blanc ou trop long, espace absent, forge inconnue, dépôt absent ou mal formé. */
    @Test
    void inv12S6SaisieInvalide() {
        refuse(() -> SaisieProjet.nom(new SaisieProjet.NouveauProjet(espace, "  ", null)), "nom");
        refuse(() -> SaisieProjet.espace(new SaisieProjet.NouveauProjet(null, "sans espace", null)), "espaceId");
        refuse(() -> SaisieProjet.espace(null), "espaceId");
        refuse(() -> saisir(depot("BITBUCKET", "org/app")), "forge");
        refuse(() -> saisir(new SaisieProjet.Depot("GITHUB", null, null, null, null, null)), "depot");
        refuse(() -> SaisieProjet.nom(new SaisieProjet.NouveauProjet(espace, "a".repeat(NOM_TROP_LONG), null)), "nom");
        refuse(() -> saisir(depot("GITHUB", "sans-proprietaire")), "depot");
        refuse(() -> saisir(depot("GITHUB", "../..")), "depot");
    }

    /** Saisie valide : nom rogné, forge en majuscules, branche {@code main} par défaut. */
    @Test
    void saisieValideNormalisee() {
        assertEquals("app", SaisieProjet.nom(new SaisieProjet.NouveauProjet(espace, "  app ", null)));
        DepotProjet saisi = saisir(new SaisieProjet.Depot(" github ", "org/app", null, null, null, null));
        assertEquals("GITHUB", saisi.forge());
        assertEquals("org/app", saisi.depot());
        assertEquals("main", saisi.branche());
    }

    /** INV-15 : propriétaire hors liste refusé, le message nomme le propriétaire saisi et jamais la liste admise. */
    @Test
    void inv15ProprietaireHorsListeRefuse() {
        DonneeInvalide refus = refuse(() -> saisir(depot("GITHUB", "Intrus/app")), "depot");
        assertTrue(refus.getMessage().contains("« intrus »"), refus.getMessage());
        assertFalse(refus.getMessage().contains("org"), refus.getMessage());
        refuse(() -> saisir(depot("GITLAB", "groupe-bis/app")), "depot");
        assertEquals("groupe/sous/app", saisir(depot("GITLAB", "groupe/sous/app")).depot());
    }

    /** INV-15-S4 : identifiant GitLab numérique refusé quand la liste s'applique, le chemin groupe/projet est demandé. */
    @Test
    void inv15S4IdentifiantGitlabNumeriqueRefuse() {
        DonneeInvalide refus = refuse(() -> saisir(depot("GITLAB", "4242")), "depot");
        assertTrue(refus.getMessage().contains("groupe/projet"), refus.getMessage());
    }

    /** Forge sans jeton : aucune liste ne s'applique, un identifiant GitLab numérique reste accepté. */
    @Test
    void forgeSansJetonNonRestreinte() {
        ControleProprietaires sansJeton = controle(Optional.empty(), Optional.empty(), List.of(), List.of());
        assertEquals("4242", SaisieProjet.depot(depot("GITLAB", "4242"), sansJeton).depot());
        assertEquals("intrus/app", SaisieProjet.depot(depot("GITHUB", "intrus/app"), sansJeton).depot());
    }
}
