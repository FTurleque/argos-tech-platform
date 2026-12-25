package io.argos.chain;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.ReglementaireFixtures;
import io.argos.testsupport.ReglementaireFixtures.Serie;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;

/**
 * Bornes et refus de l'API de la veille réglementaire (changement
 * {@code borner-listes-et-refus-de-la-veille-reglementaire}) : liste des fiches bornée par {@code limite} et signalement
 * des fiches restantes par l'en-tête {@code Argos-Fiches-Restantes} (REG-21). Application démarrée, base réelle, jetons
 * réels ; les fiches sont posées en base par {@link ReglementaireFixtures}.
 *
 * <p>Utilisateurs : hugo administre l'espace ; ines (contributrice) est experte du domaine « carrière » ; jules
 * (lecteur) n'est expert d'aucun domaine ; karim n'est pas membre.
 */
@QuarkusTest
class RefusVeilleReglementaireTest {

    static final String FICHES = "/api/v1/reglementaire/fiches";
    static final String FICHES_RESTANTES = "Argos-Fiches-Restantes";
    static final String ORIGINE_DESKTOP = "app://argos";
    static final LocalDate PUBLICATION = LocalDate.of(2026, 11, 20);
    static final LocalDate EFFET = LocalDate.of(2027, 1, 1);
    static final int LIMITE_MAX = 200;

    @Inject
    TestDb baseDeTest;

    @Inject
    ReglementaireFixtures reg;

    private UUID espace;
    private UUID ines;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("hugo", "Espace RH réglementaire");
        Api.ajouterMembre("hugo", espace.toString(), "ines", "CONTRIBUTEUR");
        Api.ajouterMembre("hugo", espace.toString(), "jules", "LECTEUR");
        Api.assurerCompte("karim");
        ines = Api.compte("ines");
        reg.domaine(espace, "carriere", "Carrière", ines);
        reg.expert(espace, "carriere", ines);
    }

    /** Série de fiches de l'espace, rattachées au domaine, dans l'état donné. */
    private void poser(String bloc, int nombre, String domaine, String etatValidation) {
        reg.serie(espace, domaine, etatValidation, new Serie(bloc, nombre, PUBLICATION, EFFET, ines));
    }

    /** Liste des fiches de l'espace demandée par l'utilisateur, avec les paramètres donnés en plus de l'espace. */
    private ExtractableResponse<Response> lister(String utilisateur, Map<String, Object> parametres) {
        return Api.enTantQue(utilisateur).queryParam("espace", espace).queryParams(parametres)
                .when().get(FICHES).then().extract();
    }

    /** Fiches validées posées dans l'espace, lues par un lecteur avec la limite la plus grande. */
    private ExtractableResponse<Response> listerLesValidees(int nombre) {
        poser("9701", nombre, "carriere", "VALIDEE");
        ExtractableResponse<Response> reponse = lister("jules", Map.of("limite", LIMITE_MAX));
        assertEquals(200, reponse.statusCode());
        return reponse;
    }

    /** Identifiants des fiches d'une série, de la publication la plus récente à la plus ancienne, bornés. */
    private List<String> plusRecentes(String bloc, int nombre) {
        return baseDeTest.strings("""
                SELECT f.id::text FROM fiche_reglementaire f JOIN texte_officiel t ON t.id = f.texte_id
                WHERE t.identifiant LIKE 'JORFTEXT' || ? || '%' ORDER BY t.date_publication DESC, t.identifiant LIMIT ?
                """, bloc, nombre);
    }

    // ------------------------------------------------------------------ REG-21 : fiches restantes signalées

    /** REG-21-S1 : 200 fiches validées, {@code limite=200} : les 200 fiches, sans signalement. */
    @Test
    void reg21S1DeuxCentsFichesSansSignalement() {
        ExtractableResponse<Response> reponse = listerLesValidees(LIMITE_MAX);

        assertEquals(plusRecentes("9701", LIMITE_MAX), reponse.jsonPath().getList("id", String.class));
        assertEquals(LIMITE_MAX, reponse.jsonPath().getList("id").size());
        assertNull(reponse.header(FICHES_RESTANTES), "REG-21-S1 : aucune fiche ne reste");
    }

    /** REG-21-S2 : 201 fiches validées, {@code limite=200} : les 200 publications les plus récentes et le signalement. */
    @Test
    void reg21S2DeuxCentUneFichesSignalees() {
        ExtractableResponse<Response> reponse = listerLesValidees(LIMITE_MAX + 1);

        List<String> restituees = reponse.jsonPath().getList("id", String.class);
        assertEquals(LIMITE_MAX, restituees.size());
        assertEquals(plusRecentes("9701", LIMITE_MAX), restituees, "REG-21-S2 : les publications les plus récentes");
        assertEquals("true", reponse.header(FICHES_RESTANTES), "REG-21-S2 : une fiche reste");
    }

    /** REG-21-S3 : 51 fiches validées, sans paramètre {@code limite} : 50 fiches et le signalement. */
    @Test
    void reg21S3LimiteParDefaut() {
        poser("9702", 51, "carriere", "VALIDEE");

        ExtractableResponse<Response> reponse = lister("jules", Map.of());

        assertEquals(200, reponse.statusCode());
        assertEquals(plusRecentes("9702", 50), reponse.jsonPath().getList("id", String.class));
        assertEquals("true", reponse.header(FICHES_RESTANTES), "REG-21-S3 : une fiche reste au-delà de la limite par défaut");
    }

    /** REG-21-S4 : {@code limite=0} puis {@code limite=201} : 400 DONNEE_INVALIDE, aucune fiche, aucun signalement. */
    @Test
    void reg21S4LimiteHorsBornes() {
        poser("9703", LIMITE_MAX + 1, "carriere", "VALIDEE");

        for (int limite : List.of(0, LIMITE_MAX + 1)) {
            Api.enTantQue("jules").queryParam("espace", espace).queryParam("limite", limite).when().get(FICHES)
                    .then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE")).body("id", nullValue())
                    .header(FICHES_RESTANTES, nullValue());
        }
        // Assertion appariée : la borne haute est admise et rend des fiches.
        assertEquals(LIMITE_MAX, lister("jules", Map.of("limite", LIMITE_MAX)).jsonPath().getList("id").size());
    }

    /** REG-21-S5 : 201 fiches validées dont 10 du domaine « paie » ; filtrée sur ce domaine, la liste n'a aucun reste. */
    @Test
    void reg21S5CriteresPrisEnCompte() {
        reg.domaine(espace, "paie", "Paie", ines);
        poser("9704", 191, "carriere", "VALIDEE");
        poser("9705", 10, "paie", "VALIDEE");

        ExtractableResponse<Response> reponse = lister("jules", Map.of("domaine", "paie", "limite", LIMITE_MAX));

        assertEquals(200, reponse.statusCode());
        assertEquals(plusRecentes("9705", 10), reponse.jsonPath().getList("id", String.class));
        assertNull(reponse.header(FICHES_RESTANTES), "REG-21-S5 : aucune autre fiche du domaine");
    }

    /** REG-21-S6 : 200 fiches validées et une fiche en attente, invisible du lecteur : ni restituée ni signalée. */
    @Test
    void reg21S6FichesInvisiblesNonSignalees() {
        poser("9706", LIMITE_MAX, "carriere", "VALIDEE");
        poser("9707", 1, "carriere", "EN_ATTENTE_VALIDATION");

        ExtractableResponse<Response> reponse = lister("jules", Map.of("limite", LIMITE_MAX));

        assertEquals(200, reponse.statusCode());
        assertEquals(plusRecentes("9706", LIMITE_MAX), reponse.jsonPath().getList("id", String.class));
        assertNull(reponse.header(FICHES_RESTANTES), "REG-21-S6 : la fiche en attente n'est pas signalée au non-expert");
    }

    /** REG-21-S7 : l'espace compte 201 fiches validées ; un non-membre reçoit 404, sans fiche ni signalement. */
    @Test
    void reg21S7EspaceDUnAutreUtilisateur() {
        poser("9708", LIMITE_MAX + 1, "carriere", "VALIDEE");

        Api.enTantQue("karim").queryParam("espace", espace).queryParam("limite", LIMITE_MAX).when().get(FICHES)
                .then().statusCode(404).body("id", nullValue()).header(FICHES_RESTANTES, nullValue());
        // Assertion appariée : un membre de l'espace obtient la liste.
        assertEquals(LIMITE_MAX, lister("jules", Map.of("limite", LIMITE_MAX)).jsonPath().getList("id").size());
    }

    /** REG-21 : la réponse à une demande venue de l'origine du desktop expose l'en-tête de signalement à l'IHM. */
    @Test
    void reg21EnTeteExposeALOrigineDuDesktop() {
        poser("9709", 1, "carriere", "VALIDEE");

        Api.enTantQue("jules").header("Origin", ORIGINE_DESKTOP).queryParam("espace", espace).when().get(FICHES)
                .then().statusCode(200).header("Access-Control-Allow-Origin", equalTo(ORIGINE_DESKTOP))
                .header("Access-Control-Expose-Headers", containsString(FICHES_RESTANTES));
    }
}
