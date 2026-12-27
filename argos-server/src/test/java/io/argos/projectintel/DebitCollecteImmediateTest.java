package io.argos.projectintel;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.inventory.ProjectDirectory;
import io.argos.scm.RepositoryRef;
import io.argos.testsupport.Api;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.ProprietesApplication;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

/**
 * Débit des collectes immédiates de l'activité à sa valeur livrée, 6 par minute et par compte (PIN-08). Chaque test emploie
 * ses propres comptes : les compteurs vivent aussi longtemps que l'application de test.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
@TestProfile(DebitCollecteImmediateTest.DebitLivre.class)
class DebitCollecteImmediateTest {

    private static final String CLE = "argos.forges.debit.requetes-par-minute";
    /** Collectes admises par compte et par minute (PIN-08). */
    private static final int COLLECTES_ADMISES = 6;
    private static final String DEPOT = "org/debit";

    /** Débit livré par {@code application.properties}, que le profil de test relève ailleurs. */
    public static class DebitLivre implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(CLE, ProprietesApplication.parDefaut(CLE));
        }
    }

    @Inject
    TestDb baseDeTest;

    @Inject
    ProjectDirectory projets;

    private UUID espace;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("alice", "Équipe débit");
        ActiviteProjetsTest.depotGithub(DEPOT);
    }

    private String jetonMembre(String utilisateur, String role) {
        Api.ajouterMembre("alice", espace.toString(), utilisateur, role);
        return Api.jeton(utilisateur);
    }

    private UUID projetAvecDepot() {
        return projets.create(espace, "app", new RepositoryRef("GITHUB", DEPOT, "main", null, null), List.of());
    }

    private static String chemin(UUID projet) {
        return "/api/v1/projects/" + projet + "/activite/collecte";
    }

    private static ValidatableResponse collecter(String jeton, UUID projet) {
        return RestAssured.given().auth().oauth2(jeton).when().post(chemin(projet)).then();
    }

    private static void collecterAdmises(String jeton, UUID projet, int nombre) {
        for (int demande = 0; demande < nombre; demande++) {
            collecter(jeton, projet).statusCode(200);
        }
    }

    private static void refusDebit(ValidatableResponse reponse) {
        reponse.statusCode(429).header("Retry-After", "60").body("code", equalTo("LIMITE_DEBIT"));
    }

    /** PIN-08-S1 : après cinq collectes, dont une sans dépôt, la sixième est admise et rend son issue. */
    @Test
    void pin08S1SixiemeCollecteAdmise() {
        String jeton = jetonMembre("hugo", "CONTRIBUTEUR");
        UUID projet = projetAvecDepot();
        collecter(jeton, projets.create(espace, "sans-depot", null, null)).statusCode(200).body("issue", equalTo("SANS_DEPOT"));
        collecterAdmises(jeton, projet, 4);

        collecter(jeton, projet).statusCode(200).body("issue", equalTo("A_JOUR"));
    }

    /** PIN-08-S2 : la septième collecte est refusée sans requête vers la forge ni écriture, et le refus est journalisé. */
    @Test
    void pin08S2SeptiemeCollecteRefusee() {
        String jeton = jetonMembre("ines", "CONTRIBUTEUR");
        UUID projet = projetAvecDepot();
        collecterAdmises(jeton, projet, COLLECTES_ADMISES);
        int requetes = StubServer.received("/github/").size();
        assertTrue(requetes > 0, "les collectes admises interrogent la forge");
        String ligne = ligneCollecte(projet);
        List<String> compteurs = compteurs(projet);
        assertFalse(compteurs.isEmpty(), "les collectes admises écrivent des compteurs");
        // Une collecte de plus lirait un dépôt sans ticket et changerait les compteurs.
        StubServer.programmer("/github/repos/" + DEPOT + "/issues", Stub.succes("[]"));

        refusDebit(collecter(jeton, projet));

        assertEquals(requetes, StubServer.received("/github/").size(), "aucune requête vers la forge");
        assertEquals(ligne, ligneCollecte(projet), "état de collecte inchangé");
        assertEquals(compteurs, compteurs(projet), "indicateurs inchangés");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = ? AND motif = 'LIMITE_DEBIT'"
                + " AND ressource = ?", UUID.fromString(Api.idCompte("ines")), "POST " + chemin(projet)));
    }

    /** PIN-08-S3 : le débit est propre à chaque compte. */
    @Test
    void pin08S3DebitParCompte() {
        String premier = jetonMembre("jules", "CONTRIBUTEUR");
        String second = jetonMembre("karim", "CONTRIBUTEUR");
        UUID projet = projetAvecDepot();
        collecterAdmises(premier, projet, COLLECTES_ADMISES);
        refusDebit(collecter(premier, projet));

        collecter(second, projet).statusCode(200).body("issue", equalTo("A_JOUR"));
    }

    /** PIN-08-S4 : six collectes sur trois projets comptent ensemble ; un quatrième projet est refusé au même compte. */
    @Test
    void pin08S4ProjetsConfondus() {
        String jeton = jetonMembre("lina", "CONTRIBUTEUR");
        for (int rang = 1; rang <= 3; rang++) {
            collecterAdmises(jeton, projets.create(espace, "projet-" + rang, null, null), 2);
        }
        UUID quatrieme = projetAvecDepot();

        refusDebit(collecter(jeton, quatrieme));

        collecter(jetonMembre("marc", "CONTRIBUTEUR"), quatrieme).statusCode(200).body("issue", equalTo("A_JOUR"));
    }

    /**
     * PIN-08-S6 : sept demandes d'un lecteur (403) et sept d'un membre d'un autre espace (404), jamais 429 ; aucune n'est
     * comptée, les deux comptes disposent ensuite de leurs six collectes dans l'espace où ils sont contributeurs.
     */
    @Test
    void pin08S6LecteurOuAutreEspaceSansConsommation() {
        UUID projet = projetAvecDepot();
        String lecteur = jetonMembre("nina", "LECTEUR");
        UUID autreEspace = Api.nouvelEspace("alice", "Équipe voisine");
        Api.ajouterMembre("alice", autreEspace.toString(), "nina", "CONTRIBUTEUR");
        Api.ajouterMembre("alice", autreEspace.toString(), "oscar", "CONTRIBUTEUR");
        String voisin = Api.jeton("oscar");
        for (int demande = 0; demande <= COLLECTES_ADMISES; demande++) {
            collecter(lecteur, projet).statusCode(403);
            collecter(voisin, projet).statusCode(404);
        }

        UUID projetVoisin = projets.create(autreEspace, "voisin", null, null);
        for (String jeton : List.of(lecteur, voisin)) {
            collecterAdmises(jeton, projetVoisin, COLLECTES_ADMISES);
            refusDebit(collecter(jeton, projetVoisin));
        }
    }

    /** PIN-08-S7 : le débit des imports atteint, une collecte immédiate du même compte est admise. */
    @Test
    void pin08S7CompteurDistinctDesImports() {
        String jeton = jetonMembre("paul", "CONTRIBUTEUR");
        UUID projet = projetAvecDepot();
        for (int demande = 0; demande < COLLECTES_ADMISES; demande++) {
            importerSbom(jeton, projet).statusCode(200).body("status", equalTo("IMPORTED"));
        }
        refusDebit(importerSbom(jeton, projet));

        collecter(jeton, projet).statusCode(200).body("issue", equalTo("A_JOUR"));
    }

    private static ValidatableResponse importerSbom(String jeton, UUID projet) {
        String document = Fixtures.cyclonedx("1.6", "2026-11-28T00:00:00Z",
                List.<String[]>of(new String[] {"paquet", "pkg:npm/paquet@1.0.0"}), List.of("paquet"));
        return RestAssured.given().auth().oauth2(jeton).contentType(ContentType.JSON).body(document)
                .when().post("/api/v1/projects/" + projet + "/inventory/sbom").then();
    }

    /** Ligne entière de l'état de collecte du projet, dates comprises. */
    private String ligneCollecte(UUID projet) {
        return baseDeTest.string("SELECT collecte::text FROM activite_collecte collecte WHERE project_id = ?", projet);
    }

    private List<String> compteurs(UUID projet) {
        return baseDeTest.strings("SELECT compteur::text FROM activite_compteur compteur WHERE project_id = ? ORDER BY 1", projet);
    }
}
