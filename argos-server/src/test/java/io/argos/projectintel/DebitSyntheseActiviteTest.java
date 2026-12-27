package io.argos.projectintel;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.inventory.ProjectDirectory;
import io.argos.scm.RepositoryRef;
import io.argos.testsupport.Api;
import io.argos.testsupport.ProprietesApplication;
import io.argos.testsupport.SimulatedSyntheseIa;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.RestAssured;
import io.restassured.response.ValidatableResponse;

/**
 * Débit des demandes de synthèse de l'activité à sa valeur livrée, 10 par minute et par compte (PIN-10). Chaque test emploie
 * ses propres comptes : les compteurs vivent aussi longtemps que l'application de test.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
@TestProfile(DebitSyntheseActiviteTest.DebitLivre.class)
class DebitSyntheseActiviteTest {

    private static final String CLE = "argos.activite.synthese.debit.requetes-par-minute";
    /** Demandes de synthèse admises par compte et par minute (PIN-10). */
    private static final int SYNTHESES_ADMISES = 10;
    private static final String DEPOT = "org/synthese";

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

    @Inject
    CollecteActivite collecte;

    @Inject
    SimulatedSyntheseIa syntheseIa;

    private UUID espace;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("alice", "Équipe synthèse");
        ActiviteProjetsTest.depotGithub(DEPOT);
    }

    private String jetonMembre(String utilisateur, String role) {
        Api.ajouterMembre("alice", espace.toString(), utilisateur, role);
        return Api.jeton(utilisateur);
    }

    /** Projet de l'espace donné dont l'activité vient d'être collectée. */
    private UUID projetCollecte(UUID espaceDuProjet, String nom) {
        UUID projet = projets.create(espaceDuProjet, nom, new RepositoryRef("GITHUB", DEPOT, "main", null, null), List.of());
        assertEquals(CollecteActivite.Issue.A_JOUR, collecte.collecterProjet(projet, Instant.now()));
        return projet;
    }

    private static String chemin(UUID projet) {
        return "/api/v1/projects/" + projet + "/activite/synthese";
    }

    private static ValidatableResponse demander(String jeton, UUID projet) {
        return RestAssured.given().auth().oauth2(jeton).when().get(chemin(projet)).then();
    }

    private static void demanderAdmises(String jeton, UUID projet, int nombre) {
        for (int demande = 0; demande < nombre; demande++) {
            demander(jeton, projet).statusCode(200);
        }
    }

    private static void refusDebit(ValidatableResponse reponse) {
        reponse.statusCode(429).header("Retry-After", "60").body("code", equalTo("LIMITE_DEBIT"));
    }

    /** PIN-10-S1 : après neuf demandes, dont une sans donnée, la dixième est admise et rend la synthèse et son état. */
    @Test
    void pin10S1DixiemeSyntheseAdmise() {
        String jeton = jetonMembre("hugo", "LECTEUR");
        UUID projet = projetCollecte(espace, "app");
        demander(jeton, projets.create(espace, "jamais-collecte", null, null)).statusCode(200).body("etat", equalTo("SANS_DONNEES"));
        demanderAdmises(jeton, projet, 8);

        demander(jeton, projet).statusCode(200).body("etat", equalTo("DISPONIBLE")).body("mention", equalTo("produite par l'IA"));
    }

    /** PIN-10-S2 : la onzième demande est refusée sans appel au modèle, et le refus est journalisé. */
    @Test
    void pin10S2OnziemeSyntheseRefusee() {
        String jeton = jetonMembre("ines", "LECTEUR");
        UUID projet = projetCollecte(espace, "app");
        demanderAdmises(jeton, projet, SYNTHESES_ADMISES);
        assertEquals(SYNTHESES_ADMISES, syntheseIa.recues().size(), "chaque demande admise appelle le modèle");

        refusDebit(demander(jeton, projet));

        assertEquals(SYNTHESES_ADMISES, syntheseIa.recues().size(), "aucun appel au modèle pour la demande refusée");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM refus_acces WHERE compte_id = ? AND motif = 'LIMITE_DEBIT'"
                + " AND ressource = ?", UUID.fromString(Api.idCompte("ines")), "GET " + chemin(projet)));
    }

    /** PIN-10-S3 : le débit est propre à chaque compte. */
    @Test
    void pin10S3DebitParCompte() {
        String premier = jetonMembre("jules", "LECTEUR");
        String second = jetonMembre("karim", "LECTEUR");
        UUID projet = projetCollecte(espace, "app");
        demanderAdmises(premier, projet, SYNTHESES_ADMISES);
        refusDebit(demander(premier, projet));

        demander(second, projet).statusCode(200).body("etat", equalTo("DISPONIBLE"));
    }

    /** PIN-10-S4 : dix demandes sur trois projets comptent ensemble ; un quatrième projet est refusé au même compte. */
    @Test
    void pin10S4ProjetsConfondus() {
        String jeton = jetonMembre("lina", "LECTEUR");
        demanderAdmises(jeton, projetCollecte(espace, "projet-1"), 4);
        demanderAdmises(jeton, projetCollecte(espace, "projet-2"), 3);
        demanderAdmises(jeton, projetCollecte(espace, "projet-3"), 3);
        UUID quatrieme = projetCollecte(espace, "projet-4");

        refusDebit(demander(jeton, quatrieme));

        demander(jetonMembre("marc", "LECTEUR"), quatrieme).statusCode(200).body("etat", equalTo("DISPONIBLE"));
    }

    /**
     * PIN-10-S6 : onze demandes d'un membre d'un autre espace (404) et onze d'un membre avec {@code jours=0} (400), jamais
     * 429 ; aucune n'est comptée, les deux comptes disposent ensuite de leurs dix demandes.
     */
    @Test
    void pin10S6AutreEspaceOuPeriodeHorsBornesSansConsommation() {
        UUID projet = projetCollecte(espace, "app");
        String membre = jetonMembre("nina", "LECTEUR");
        UUID autreEspace = Api.nouvelEspace("alice", "Équipe voisine");
        Api.ajouterMembre("alice", autreEspace.toString(), "oscar", "LECTEUR");
        String voisin = Api.jeton("oscar");
        for (int demande = 0; demande <= SYNTHESES_ADMISES; demande++) {
            demander(voisin, projet).statusCode(404);
            RestAssured.given().auth().oauth2(membre).queryParam("jours", 0).when().get(chemin(projet)).then()
                    .statusCode(400).body("code", equalTo("PERIODE_INVALIDE"));
        }

        demanderAdmises(membre, projet, SYNTHESES_ADMISES);
        refusDebit(demander(membre, projet));
        UUID projetVoisin = projetCollecte(autreEspace, "voisin");
        demanderAdmises(voisin, projetVoisin, SYNTHESES_ADMISES);
        refusDebit(demander(voisin, projetVoisin));
    }

    /** PIN-10-S7 : le débit des synthèses atteint, une collecte immédiate du même compte est admise. */
    @Test
    void pin10S7CompteurDistinctDesCollectes() {
        String jeton = jetonMembre("paul", "CONTRIBUTEUR");
        UUID projet = projetCollecte(espace, "app");
        demanderAdmises(jeton, projet, SYNTHESES_ADMISES);
        refusDebit(demander(jeton, projet));

        RestAssured.given().auth().oauth2(jeton).when().post("/api/v1/projects/" + projet + "/activite/collecte").then()
                .statusCode(200).body("issue", equalTo("A_JOUR"));
    }
}
