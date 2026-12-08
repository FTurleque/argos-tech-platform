package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.api.SujetVue.EtatSuivi;
import io.argos.commun.Page;
import io.argos.commun.Pagination;
import io.argos.commun.securite.Caller;
import io.argos.testsupport.Api;
import io.argos.testsupport.CompteurInstructions;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Page du catalogue des sujets en un nombre fixe de lectures (SUJ-02) : le nombre d'instructions SQL, mesuré par
 * {@link CompteurInstructions} sur le fil qui compose la page, ne dépend ni du nombre de sujets suivis, ni du nombre de
 * sujets inclus par l'équipe.
 */
@QuarkusTest
class SujetsRequetesConstantesTest {

    private static final List<String> SUJETS_SUIVIS = List.of("python", "kotlin", "java", "quarkus", "vue-js");
    private static final List<String> SUJETS_INCLUS = List.of("docker", "postgresql", "openjdk");

    @Inject
    TestDb baseDeTest;

    @Inject
    SuiviDesSujets suivi;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
    }

    @AfterEach
    void nettoyer() {
        baseDeTest.exec("DELETE FROM subscription");
    }

    private Page<SujetVue> catalogue(Caller appelant) {
        return suivi.catalogue(appelant, null, null, false, Pagination.PREMIERE);
    }

    /** Instructions exécutées pour composer la page 0, après une composition d'échauffement. */
    private int instructionsDeLaPage(Caller appelant) {
        catalogue(appelant);
        try (CompteurInstructions compteur = CompteurInstructions.demarrer()) {
            assertEquals(10, catalogue(appelant).items().size());
            return compteur.nombre();
        }
    }

    /** SUJ-02 : un compte qui ne suit rien et un compte qui suit cinq sujets et en reçoit trois lisent autant. */
    @Test
    void suj02LeNombreDInstructionsNeDependPasDesSujetsSuivis() {
        UUID espace = Api.nouvelEspace("ines", "Sujets mesurés");
        Api.ajouterMembre("ines", espace.toString(), "jules", "LECTEUR");
        Caller sansSuivi = new Caller(Api.compte("jules"), Set.of(espace), Set.of(), false, Set.of());
        int instructionsSansSuivi = instructionsDeLaPage(sansSuivi);

        for (String sujet : SUJETS_SUIVIS) {
            Api.enTantQue("jules").when().post("/api/v1/sujets/" + sujet + "/suivi").then().statusCode(201);
        }
        for (String sujet : SUJETS_INCLUS) {
            Api.enTantQue("ines").contentType(ContentType.JSON).body(Map.of("scope", "TEAM", "teamWorkspaceId", espace,
                    "filters", List.of(Map.of("type", "SUJET", "value", sujet)), "channel", "in_app",
                    "frequency", "daily", "mandatory", true)).when().post("/api/v1/subscriptions").then().statusCode(201);
        }
        Page<SujetVue> page = catalogue(sansSuivi);
        long suivis = page.items().stream().filter(sujet -> sujet.etatSuivi() == EtatSuivi.SUIVI).count();
        long inclus = page.items().stream().filter(sujet -> sujet.etatSuivi() == EtatSuivi.INCLUS).count();
        int instructionsAvecSuivi = instructionsDeLaPage(sansSuivi);

        assertTrue(instructionsSansSuivi > 0, "le compteur voit les instructions du fil courant");
        assertEquals(SUJETS_SUIVIS.size(), suivis);
        assertEquals(SUJETS_INCLUS.size(), inclus);
        assertEquals(instructionsSansSuivi, instructionsAvecSuivi,
                "même nombre d'instructions sans suivi que pour 5 sujets suivis et 3 inclus");
    }
}
