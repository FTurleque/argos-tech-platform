package io.argos.scm;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

/** Propriétaires de dépôts admis par l'exploitant (INV-15, PIN-07, REG-10 ; INV-1, INV-2, INV-4 de la conception). */
class ProprietairesAdmisTest {

    private static final Duration DELAI = Duration.ofSeconds(1);
    /** Adresses injoignables : un test qui émettrait une requête échouerait par {@link ScmException}, pas par un refus. */
    private static final String FORGE_INJOIGNABLE = "http://localhost:1";

    private static ParametresForges parametres(Optional<String> jetonGitlab, Optional<String> jetonGithub,
            List<String> groupesGitlab, List<String> proprietairesGithub) {
        return new ParametresForges(DELAI, FORGE_INJOIGNABLE + "/gl", FORGE_INJOIGNABLE + "/gh", jetonGitlab, jetonGithub,
                groupesGitlab, proprietairesGithub);
    }

    private static ProprietairesAdmis avecJetons(List<String> groupesGitlab, List<String> proprietairesGithub) {
        return ProprietairesAdmis.depuis(parametres(Optional.of("jeton-gl"), Optional.of("jeton-gh"), groupesGitlab,
                proprietairesGithub));
    }

    @Test
    void proprietaireGithubComparéSansTenirCompteDeLaCasse() {
        ProprietairesAdmis admis = avecJetons(List.of(), List.of(" Mon-Org "));

        assertTrue(admis.admis("GITHUB", "mon-org/app"));
        assertTrue(admis.admis("github", "MON-ORG/App"));
        assertFalse(admis.admis("GITHUB", "autre-org/app"));
        assertFalse(admis.admis("GITHUB", "mon-org-bis/app"));
        assertFalse(admis.admis("GITHUB", "sans-barre"));
    }

    @Test
    void groupeGitlabAdmetSesSousGroupesParSegmentsEntiers() {
        ProprietairesAdmis admis = avecJetons(List.of("/Groupe/"), List.of());

        assertTrue(admis.admis("GITLAB", "groupe/projet"));
        assertTrue(admis.admis("GITLAB", "groupe/sous/projet"));
        assertFalse(admis.admis("GITLAB", "groupe-bis/projet"));
        assertFalse(admis.admis("GITLAB", "autre/groupe/projet"));
        assertFalse(admis.admis("GITLAB", "projet-sans-groupe"));
    }

    @Test
    void sousGroupeAdmisNAdmetPasLeGroupeParent() {
        ProprietairesAdmis admis = avecJetons(List.of("groupe/equipe"), List.of());

        assertTrue(admis.admis("GITLAB", "groupe/equipe/projet"));
        assertFalse(admis.admis("GITLAB", "groupe/projet"));
    }

    @Test
    void identifiantGitlabNumeriqueRefuseQuandLaListeSApplique() {
        ProprietairesAdmis admis = avecJetons(List.of("groupe"), List.of());

        assertFalse(admis.admis("GITLAB", "4242"));
        ProprietaireNonAdmis refus = assertThrows(ProprietaireNonAdmis.class, () -> admis.verifier("GITLAB", "4242"));
        assertEquals("propriétaire non admis pour GITLAB : 4242", refus.getMessage());
    }

    @Test
    void forgeSansJetonExemptee() {
        ProprietairesAdmis admis = ProprietairesAdmis.depuis(parametres(Optional.empty(), Optional.of("  "), List.of(), List.of()));

        assertFalse(admis.listeAppliquee("GITLAB"));
        assertFalse(admis.listeAppliquee("GITHUB"));
        assertTrue(admis.admis("GITLAB", "4242"));
        assertTrue(admis.admis("GITHUB", "nimporte/quoi"));
        assertFalse(admis.refuseTout("GITHUB"));
    }

    @Test
    void listeVideAvecJetonRefuseTout() {
        ProprietairesAdmis admis = avecJetons(List.of(), List.of());

        assertTrue(admis.refuseTout("GITHUB"));
        assertTrue(admis.refuseTout("GITLAB"));
        assertFalse(admis.admis("GITHUB", "org/app"));
        assertFalse(admis.admis("GITLAB", "groupe/app"));
    }

    @Test
    void refusNommeLeProprietaireSaisiSansLaListeAdmise() {
        ProprietairesAdmis admis = avecJetons(List.of(), List.of("secrete-org"));

        ProprietaireNonAdmis refus = assertThrows(ProprietaireNonAdmis.class, () -> admis.verifier("GITHUB", "Intrus/app"));
        assertEquals("propriétaire non admis pour GITHUB : intrus", refus.getMessage());
        assertFalse(refus.getMessage().contains("secrete-org"));
        assertFalse(admis.toString().contains("secrete-org"));
        assertDoesNotThrow(() -> admis.verifier("GITHUB", "secrete-org/app"));
    }

    @Test
    void lecteursRefusentAvantToutAppelVersLaForge() {
        ParametresForges forges = parametres(Optional.of("jeton-gl"), Optional.of("jeton-gh"), List.of("groupe"), List.of("org"));
        RepositoryRef horsListe = new RepositoryRef("GITHUB", "intrus/app", "main", null, "bom.json");
        RepositoryRef numerique = new RepositoryRef("GITLAB", "4242", "main", "sbom", "bom.json");

        RepositoryFiles fichiers = new RepositoryFiles(forges, 1024, Clock.systemUTC());
        assertThrows(ProprietaireNonAdmis.class, () -> fichiers.lecture(horsListe));
        assertThrows(ProprietaireNonAdmis.class, () -> fichiers.lecture(numerique));

        RepositoryActivity activite = new RepositoryActivity(forges, 1, 0, 1024, Clock.systemUTC());
        assertThrows(ProprietaireNonAdmis.class, () -> activite.lire(horsListe, Instant.EPOCH));

        DemandesEvolution demandes = new DemandesEvolution(forges, "https://github.com", Clock.systemUTC());
        DemandesEvolution.Demande demande = new DemandesEvolution.Demande(DemandesEvolution.Forge.GITHUB, "intrus/app", "issues",
                1, "https://github.com/intrus/app/issues/1");
        assertThrows(ProprietaireNonAdmis.class, () -> demandes.etat(demande));
        // Dépôt admis : la requête part et échoue sur la forge injoignable, preuve que le refus précède l'appel.
        DemandesEvolution.Demande admise = new DemandesEvolution.Demande(DemandesEvolution.Forge.GITHUB, "org/app", "issues", 1,
                "https://github.com/org/app/issues/1");
        ScmException echec = assertThrows(ScmException.class, () -> demandes.etat(admise));
        assertFalse(echec instanceof ProprietaireNonAdmis);
    }
}
