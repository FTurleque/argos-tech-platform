package io.argos.api.veille;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.JeuImpacts;
import io.argos.testsupport.JeuImpacts.Rangs;
import io.argos.testsupport.ReglementaireFixtures;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;

/**
 * « Ma veille » par priorité (PRF-14) : {@code GET /api/v1/me/veille?ordre=PRIORITE} range d'abord les avis qui impactent
 * un projet visible, du plus grave au moins grave, puis les fiches réglementaires, puis les autres éléments ; à rang
 * égal, le plus récent d'abord. Sans le paramètre, l'ordre par date (PRF-09) est inchangé.
 */
@QuarkusTest
class VeilleParPrioriteTest {

    private static final String IMPACTANTS = "GHSA-PRIO";
    private static final String ABONNES = "GHSA-ABO";
    private static final int TAILLE_COMPLETE = 200;

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuImpacts jeu;

    @Inject
    ReglementaireFixtures reg;

    private UUID espace;
    private UUID projet;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur WHERE compte_id = ?", Api.compte("ines"));
        espace = Api.nouvelEspace("ines", "Priorité");
        projet = jeu.projet(espace, "Portail", 1);
        Api.enTantQue("ines").contentType(ContentType.JSON)
                .body(Map.of("profilsActifs", List.of("developpeur", "expert-metier")))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);
        Api.enTantQue("ines").contentType(ContentType.JSON)
                .body(Map.of("scope", "PERSONAL", "filters", List.of(Map.of("type", "SOURCE", "value", "OSV")),
                        "channel", "in_app", "frequency", "daily", "mandatory", false))
                .when().post("/api/v1/subscriptions").then().statusCode(201);
    }

    private void gravite(String prefixe, int rang, String gravite) {
        baseDeTest.exec("UPDATE signal SET severity = ? WHERE external_id = ?", gravite, prefixe + "-" + rang);
    }

    /**
     * Cinq avis impactants de gravités et de dates variées (GHSA-PRIO-1 à 5 : HIGH, CRITICAL, CRITICAL, LOW, sans gravité),
     * une fiche validée et deux avis que seul l'abonnement retient, dont le plus récent de toute la veille.
     */
    private void jeuDePriorite() {
        jeu.avis(IMPACTANTS, new Rangs(1, 5));
        jeu.impacts(projet, 1, IMPACTANTS, new Rangs(1, 5), "OUVERT");
        gravite(IMPACTANTS, 1, "HIGH");
        gravite(IMPACTANTS, 2, "CRITICAL");
        gravite(IMPACTANTS, 3, "CRITICAL");
        gravite(IMPACTANTS, 4, "LOW");
        baseDeTest.exec("UPDATE signal SET severity = NULL WHERE external_id = ?", IMPACTANTS + "-5");
        jeu.avis(ABONNES, new Rangs(0, 1));
        UUID ines = Api.compte("ines");
        reg.domaine(espace, "paie", "Paie", ines);
        reg.expert(espace, "paie", ines);
        reg.fiche(reg.texte("JORFTEXT000097300001", "Décret", LocalDate.of(2026, 11, 19), LocalDate.of(2027, 1, 1)),
                espace, "paie", "VALIDEE", "Résumé relu.", ines);
    }

    private static JsonPath page(String ordre, int page, int taille) {
        var requete = Api.enTantQue("ines").queryParam("page", page).queryParam("size", taille);
        if (ordre != null) {
            requete = requete.queryParam("ordre", ordre);
        }
        return requete.when().get("/api/v1/me/veille").then().statusCode(200).extract().jsonPath();
    }

    private static List<String> identifiants(String ordre, int page, int taille) {
        return page(ordre, page, taille).getList("items.identifiant", String.class);
    }

    private static final List<String> ORDRE_DE_PRIORITE = List.of(IMPACTANTS + "-2", IMPACTANTS + "-3", IMPACTANTS + "-1",
            IMPACTANTS + "-4", IMPACTANTS + "-5", "JORFTEXT000097300001", ABONNES + "-0", ABONNES + "-1");

    /** PRF-14-S1 : avis impactants du plus grave au moins grave (puis le plus récent), puis la fiche, puis le reste. */
    @Test
    void prf14S1OrdreDePriorite() {
        jeuDePriorite();

        assertEquals(ORDRE_DE_PRIORITE, identifiants("PRIORITE", 0, TAILLE_COMPLETE));
    }

    /** PRF-14-S2 : lues page après page, quelle que soit la taille, chaque élément paraît une fois, dans cet ordre. */
    @Test
    void prf14S2PagesStables() {
        jeuDePriorite();

        for (int taille : new int[] {1, 2, 3, 5}) {
            List<String> paginee = new ArrayList<>();
            for (int numero = 0; numero * taille < ORDRE_DE_PRIORITE.size(); numero++) {
                JsonPath page = page("PRIORITE", numero, taille);
                assertEquals(ORDRE_DE_PRIORITE.size(), page.getInt("total"), "taille " + taille + ", page " + numero);
                paginee.addAll(page.getList("items.identifiant", String.class));
            }
            assertEquals(ORDRE_DE_PRIORITE, paginee, "taille de page " + taille);
        }
    }

    /** PRF-14 : sans paramètre ou par DATE, l'ordre par date de PRF-09 est inchangé. */
    @Test
    void sansParametreOrdreParDate() {
        jeuDePriorite();

        List<String> parDate = identifiants(null, 0, TAILLE_COMPLETE);
        assertEquals(ORDRE_DE_PRIORITE.size(), parDate.size());
        assertEquals(ABONNES + "-0", parDate.get(0));
        assertEquals(parDate, identifiants("DATE", 0, TAILLE_COMPLETE));
        assertNotEquals(ORDRE_DE_PRIORITE, parDate);
    }

    /**
     * PRF-14-S3 : sans paramètre, la présentation enregistrée du compte s'applique, pour tout client ; `ordre` la
     * remplace pour une lecture ; le choix d'un compte ne touche pas celui d'un autre.
     */
    @Test
    void prf14S3PreferenceAppliqueeSansParametre() {
        jeuDePriorite();
        Api.enTantQue("ines").contentType(ContentType.JSON).body(Map.of("presentation", "PRIORITE"))
                .when().put("/api/v1/preferences/presentation").then().statusCode(200);

        assertEquals(ORDRE_DE_PRIORITE, identifiants(null, 0, TAILLE_COMPLETE));
        assertEquals(ABONNES + "-0", identifiants("DATE", 0, TAILLE_COMPLETE).get(0));
        assertEquals(ORDRE_DE_PRIORITE, identifiants("PRIORITE", 0, TAILLE_COMPLETE));
        Api.enTantQue("ines").contentType(ContentType.JSON).body(Map.of("presentation", "DATE"))
                .when().put("/api/v1/preferences/presentation").then().statusCode(200);
        assertEquals(ABONNES + "-0", identifiants(null, 0, TAILLE_COMPLETE).get(0));
    }

    /** PRF-14 : une valeur inconnue de `ordre` est refusée (400), le choix n'est jamais deviné. */
    @Test
    void ordreInconnuRefuse() {
        Api.enTantQue("ines").queryParam("ordre", "GRAVITE").when().get("/api/v1/me/veille").then().statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE"));
    }
}
