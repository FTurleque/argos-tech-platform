package io.argos.projectintel;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.inventory.ProjectDirectory;
import io.argos.scm.RepositoryRef;
import io.argos.testsupport.Api;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;

/** Collecte immédiate de l'activité d'un projet par l'API (PIN-06). */
@QuarkusTest
class CollecteImmediateTest {

    @Inject
    TestDb baseDeTest;

    @Inject
    ProjectDirectory projets;

    @Inject
    CollecteActivite collecteActivite;

    private UUID espace;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("alice", "Équipe A");
        Api.assurerCompte("jules");
        Api.ajouterMembre("alice", espace.toString(), "hugo", "CONTRIBUTEUR");
        Api.ajouterMembre("alice", espace.toString(), "ines", "LECTEUR");
    }

    private static String collecte(UUID projet) {
        return "/api/v1/projects/" + projet + "/activite/collecte";
    }

    @Test
    void pin06S1CollecteDUnProjetDoteDUnDepot() {
        UUID projet = projets.create(espace, "app", new RepositoryRef("GITHUB", "org/immediat", "main", null, null), List.of());
        ActiviteProjetsTest.depotGithub("org/immediat");

        Api.enTantQue("hugo").when().post(collecte(projet)).then().statusCode(200).body("issue", equalTo("A_JOUR"));

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM activite_collecte WHERE project_id = ?", projet));
    }

    @Test
    void pin06S2ProjetSansDepot() {
        UUID projet = projets.create(espace, "sans-depot", null, null);

        Api.enTantQue("alice").when().post(collecte(projet)).then().statusCode(200).body("issue", equalTo("SANS_DEPOT"));
    }

    @Test
    void pin06S3LecteurOuNonMembre() {
        UUID projet = projets.create(espace, "app", null, null);

        Api.enTantQue("ines").when().post(collecte(projet)).then().statusCode(403);
        Api.enTantQue("jules").when().post(collecte(projet)).then().statusCode(404);

        assertEquals(1, refus("ines", "ROLE_INSUFFISANT"));
        assertEquals(1, refus("jules", "NON_MEMBRE"));
    }

    /** PIN-06-S4 : quota épuisé à la demande, issue REPORTEE_QUOTA, compteurs et date de mise à jour conservés. */
    @Test
    void pin06S4QuotaEpuiseALaDemande() {
        UUID projet = projetCollecteIlYADeuxJours("org/quota");
        Map<String, Integer> compteurs = compteurs(projet);
        String miseAJour = miseAJour(projet);
        Instant reprise = Instant.now().plus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
        StubServer.programmer("/github/repos/org/quota/issues", new Stub(403, "{\"message\":\"API rate limit exceeded\"}",
                Map.of("x-ratelimit-remaining", "0", "x-ratelimit-reset", String.valueOf(reprise.getEpochSecond()))));

        Api.enTantQue("hugo").when().post(collecte(projet)).then().statusCode(200).body("issue", equalTo("REPORTEE_QUOTA"));

        Api.enTantQue("hugo").when().get(activite(projet)).then().statusCode(200)
                .body("fraicheur.etat", equalTo("REPORTEE_QUOTA"))
                .body("fraicheur.prochaineCollecte", equalTo(reprise.toString()));
        assertEquals(compteurs, compteurs(projet));
        assertEquals(miseAJour, miseAJour(projet));
    }

    /** PIN-06-S5 : erreur de la forge à la demande, issue ECHEC, motif sans jeton, compteurs et date conservés. */
    @Test
    void pin06S5ErreurDeForgeALaDemande() {
        UUID projet = projetCollecteIlYADeuxJours("org/panne");
        Map<String, Integer> compteurs = compteurs(projet);
        String miseAJour = miseAJour(projet);
        StubServer.programmer("/github/repos/org/panne/issues", Stub.status(500));

        Api.enTantQue("hugo").when().post(collecte(projet)).then().statusCode(200).body("issue", equalTo("ECHEC"));

        // Motif exact : l'état HTTP et l'hôte seulement, donc aucun jeton.
        Api.enTantQue("hugo").when().get(activite(projet)).then().statusCode(200)
                .body("fraicheur.etat", equalTo("ECHEC"))
                .body("fraicheur.motif", equalTo("HTTP 500 de localhost"));
        assertEquals(compteurs, compteurs(projet));
        assertEquals(miseAJour, miseAJour(projet));
    }

    /** PIN-06-S6 : projet inexistant, 404 sans requête vers la forge ; un projet existant de la même forge est lu. */
    @Test
    void pin06S6ProjetInexistant() {
        UUID projet = projets.create(espace, "app", new RepositoryRef("GITHUB", "org/existant", "main", null, null), List.of());
        ActiviteProjetsTest.depotGithub("org/existant");

        Api.enTantQue("hugo").when().post(collecte(UUID.randomUUID())).then().statusCode(404);

        assertEquals(List.of(), StubServer.received("/github/"));
        assertEquals(List.of(), StubServer.received("/gitlab/"));
        Api.enTantQue("hugo").when().post(collecte(projet)).then().statusCode(200).body("issue", equalTo("A_JOUR"));
        assertFalse(StubServer.received("/github/").isEmpty(), "la forge simulée reçoit les requêtes d'une collecte admise");
    }

    private static String activite(UUID projet) {
        return "/api/v1/projects/" + projet + "/activite";
    }

    /** Projet dont la dernière collecte réussie date de deux jours : une date réécrite par la demande se verrait. */
    private UUID projetCollecteIlYADeuxJours(String depot) {
        UUID projet = projets.create(espace, "app", new RepositoryRef("GITHUB", depot, "main", null, null), List.of());
        ActiviteProjetsTest.depotGithub(depot);
        Instant premiere = Instant.now().minus(2, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);
        assertEquals(CollecteActivite.Issue.A_JOUR, collecteActivite.collecterProjet(projet, premiere));
        assertEquals(premiere.toString(), miseAJour(projet));
        assertEquals(2, compteurs(projet).get("ticketsOuverts"));
        return projet;
    }

    private static Map<String, Integer> compteurs(UUID projet) {
        return Api.enTantQue("hugo").when().get(activite(projet)).then().statusCode(200).extract().path("compteurs");
    }

    private static String miseAJour(UUID projet) {
        return Api.enTantQue("hugo").when().get(activite(projet)).then().statusCode(200)
                .extract().path("fraicheur.derniereMiseAJour");
    }

    /** Refus journalisés pour le compte de l'utilisateur, avec le motif donné. */
    private long refus(String utilisateur, String motif) {
        return baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = ? AND motif = ?", Api.compte(utilisateur), motif);
    }
}
