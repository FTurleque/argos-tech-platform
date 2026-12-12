package io.argos.api.veille;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.emploi.ReferentielMetiers;
import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Thème « Emploi » de la page « Actualités » (EMP-01, EMP-05, EMP-06, PRF-21) : un élément par baromètre suivi par l'appelant,
 * avec la dernière valeur de chaque indicateur, celle de la période précédente de même durée, la période, l'unité d'un salaire
 * et la mention France Travail ; jamais dans « Ma veille », ni dans la liste de toutes les actualités, ni chez un autre compte.
 */
@QuarkusTest
class ActualitesEmploiTest {

    private static final String ACTUALITES = "/api/v1/me/actualites";
    private static final String THEMES = "/api/v1/me/actualites/themes";
    private static final String THEME_EMPLOI = "Emploi";

    @Inject
    TestDb baseDeTest;

    @Inject
    ReferentielMetiers metiers;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur");
        Api.compte("lina");
        Api.compte("ines");
        try (InputStream csv = getClass().getClassLoader().getResourceAsStream("fixtures/emploi/rome-test.csv")) {
            metiers.importer(csv, "test-actualites");
        } catch (IOException illisible) {
            throw new UncheckedIOException(illisible);
        }
    }

    @AfterEach
    void nettoyer() {
        baseDeTest.exec("DELETE FROM subscription");
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur");
    }

    private static void suivre(String utilisateur, String territoire) {
        Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(Map.of("codeRome", "M1805", "territoire", territoire))
                .when().post("/api/v1/emploi/barometres").then().statusCode(201);
    }

    private void texte(String territoire, String indicateur, String debut, String fin, String valeur) {
        baseDeTest.exec("INSERT INTO emploi_publication (id, code_rome, territoire, indicateur, periode_debut, periode_fin,"
                + " valeur_texte, publie_le, collecte_le) VALUES (?, 'M1805', ?, ?, ?::date, ?::date, ?, ?::date, now())",
                UUID.randomUUID(), territoire, indicateur, debut, fin, valeur, fin);
    }

    private void nombre(String territoire, String indicateur, String debut, String fin, String valeur, String unite) {
        baseDeTest.exec("INSERT INTO emploi_publication (id, code_rome, territoire, indicateur, periode_debut, periode_fin,"
                + " valeur_nombre, unite, publie_le, collecte_le) VALUES (?, 'M1805', ?, ?, ?::date, ?::date, ?::numeric, ?,"
                + " ?::date, now())", UUID.randomUUID(), territoire, indicateur, debut, fin, valeur, unite, fin);
    }

    private static io.restassured.path.json.JsonPath emploi(String utilisateur) {
        return Api.enTantQue(utilisateur).queryParam("theme", THEME_EMPLOI).when().get(ACTUALITES).then().statusCode(200)
                .extract().jsonPath();
    }

    /** EMP-01-S1 : le premier suivi d'un baromètre ajoute le thème « Emploi » au sous-menu « Actualités ». */
    @Test
    void emp01S1LeThemeEmploiSAjouteAuPremierSuivi() {
        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200).body("$", empty());

        suivre("lina", "DEP-69");

        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200)
                .body("theme", contains(THEME_EMPLOI)).body("total", contains(1));
        Api.enTantQue("ines").when().get(THEMES).then().statusCode(200).body("$", empty());
    }

    /** PRF-02-S5, ABO-14 : un baromètre suivi paraît avec le profil emploi, pas avec un autre. */
    @Test
    void prf02S5LeThemeEmploiSuitLeProfilDemande() {
        suivre("lina", "DEP-69");
        Api.enTantQue("lina").contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of("developpeur", "emploi")))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);

        Api.enTantQue("lina").queryParam("profil", "emploi").when().get(THEMES).then().statusCode(200)
                .body("theme", contains(THEME_EMPLOI)).body("total", contains(1));
        Api.enTantQue("lina").queryParam("profil", "developpeur").when().get(THEMES).then().statusCode(200).body("$", empty());
        Api.enTantQue("lina").queryParam("theme", THEME_EMPLOI).queryParam("profil", "developpeur").when().get(ACTUALITES)
                .then().statusCode(200).body("total", equalTo(0));
    }

    /** EMP-05-S1 : « très fortes (2e trimestre : fortes) », avec le territoire, la période et la source. */
    @Test
    void emp05S1Comparaison() {
        suivre("lina", "DEP-69");
        texte("DEP-69", "DIFFICULTES_RECRUTEMENT", "2026-04-01", "2026-06-30", "fortes");
        texte("DEP-69", "DIFFICULTES_RECRUTEMENT", "2026-07-01", "2026-09-30", "très fortes");

        Api.enTantQue("lina").queryParam("theme", THEME_EMPLOI).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(1))
                .body("items[0].type", equalTo("BAROMETRE"))
                .body("items[0].section", equalTo("MARCHE"))
                .body("items[0].titre", equalTo("Études et développement informatique : Rhône"))
                .body("items[0].attribution", equalTo("France Travail"))
                .body("items[0].sources[0].libelle", equalTo("France Travail"))
                .body("items[0].contenu.fiable", equalTo(false))
                .body("items[0].contenu.texte", containsString("Difficultés de recrutement : très fortes (2e trimestre : fortes)"))
                .body("items[0].contenu.texte", containsString("3e trimestre 2026"))
                .body("items[0].motifs[0].type", equalTo("ABONNEMENT"))
                .body("items[0].marche.codeRome", equalTo("M1805"))
                .body("items[0].marche.territoire", equalTo("DEP-69"))
                .body("items[0].marche.territoireLibelle", equalTo("Rhône"))
                .body("items[0].marche.aucuneDonnee", equalTo(false))
                .body("items[0].marche.indicateurs[0].indicateur", equalTo("DIFFICULTES_RECRUTEMENT"))
                .body("items[0].marche.indicateurs[0].derniere.texte", equalTo("très fortes"))
                .body("items[0].marche.indicateurs[0].derniere.periode", equalTo("3e trimestre 2026"))
                .body("items[0].marche.indicateurs[0].derniere.publieLe", equalTo("2026-09-30"))
                .body("items[0].marche.indicateurs[0].precedente.texte", equalTo("fortes"))
                .body("items[0].marche.indicateurs[0].precedente.periode", equalTo("2e trimestre 2026"));
    }

    /** EMP-05-S2 : seul le 3e trimestre est connu, la valeur est restituée sans comparaison. */
    @Test
    void emp05S2PeriodePrecedenteAbsente() {
        suivre("lina", "DEP-69");
        texte("DEP-69", "DIFFICULTES_RECRUTEMENT", "2026-07-01", "2026-09-30", "très fortes");

        Api.enTantQue("lina").queryParam("theme", THEME_EMPLOI).when().get(ACTUALITES).then().statusCode(200)
                .body("items[0].contenu.texte", containsString("Difficultés de recrutement : très fortes"))
                .body("items[0].contenu.texte", not(containsString("(")))
                .body("items[0].marche.indicateurs[0]", not(hasKey("precedente")));
    }

    /** EMP-06-S1 : un salaire publié en brut mensuel indique « brut mensuel » à côté de la valeur. */
    @Test
    void emp06S1UniteDuSalaire() {
        suivre("lina", "FR");
        nombre("FR", "SALAIRE_PROPOSE", "2026-07-01", "2026-09-30", "3100", "BRUT_MENSUEL");
        nombre("FR", "DEMANDEURS_INSCRITS", "2026-07-01", "2026-09-30", "1310.5", null);

        Api.enTantQue("lina").queryParam("theme", THEME_EMPLOI).when().get(ACTUALITES).then().statusCode(200)
                .body("items[0].contenu.texte", containsString("Salaire proposé : 3100 (brut mensuel)"))
                .body("items[0].contenu.texte", containsString("Demandeurs d'emploi inscrits : 1310,5"))
                .body("items[0].marche.indicateurs[1].derniere.uniteLibelle", equalTo("brut mensuel"))
                .body("items[0].marche.indicateurs[0].indicateur", equalTo("DEMANDEURS_INSCRITS"));
    }

    /** La date de l'élément est celle de la dernière publication de France Travail, non la fin de la période. */
    @Test
    void lElementPorteLaDateDePublicationDeFranceTravail() {
        suivre("lina", "DEP-69");
        baseDeTest.exec("INSERT INTO emploi_publication (id, code_rome, territoire, indicateur, periode_debut, periode_fin,"
                + " valeur_texte, publie_le, collecte_le) VALUES (?, 'M1805', 'DEP-69', 'DIFFICULTES_RECRUTEMENT',"
                + " DATE '2026-07-01', DATE '2026-09-30', 'très fortes', DATE '2026-10-20', now())", UUID.randomUUID());

        Api.enTantQue("lina").queryParam("theme", THEME_EMPLOI).when().get(ACTUALITES).then().statusCode(200)
                .body("items[0].publieLe", equalTo("2026-10-20T00:00:00Z"));
    }

    /** Un baromètre sans publication dit « aucune donnée publiée pour ce territoire » et n'affiche aucun zéro. */
    @Test
    void unBarometreSansPublicationNAfficheAucunZero() {
        suivre("lina", "DEP-69");

        Api.enTantQue("lina").queryParam("theme", THEME_EMPLOI).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(1))
                .body("items[0].contenu.texte", equalTo("Aucune donnée publiée pour ce territoire."))
                .body("items[0].marche.aucuneDonnee", equalTo(true))
                .body("items[0].marche.indicateurs", empty());
    }

    /** Une nouvelle publication donne un nouvel identifiant d'élément ; les baromètres sont rendus par métier et territoire. */
    @Test
    void unElementParBarometreEtParPublication() {
        suivre("lina", "FR");
        suivre("lina", "DEP-69");
        texte("DEP-69", "DIFFICULTES_RECRUTEMENT", "2026-04-01", "2026-06-30", "fortes");
        List<String> avant = emploi("lina").getList("items.id");
        texte("DEP-69", "DIFFICULTES_RECRUTEMENT", "2026-07-01", "2026-09-30", "très fortes");

        List<String> apres = emploi("lina").getList("items.id");

        assertEquals(2, avant.size());
        assertEquals(2, apres.size());
        assertNotEquals(avant, apres);
        assertEquals(List.of("France entière", "Rhône"), List.of(
                emploi("lina").getString("items.find { it.marche.territoire == 'FR' }.marche.territoireLibelle"),
                emploi("lina").getString("items.find { it.marche.territoire == 'DEP-69' }.marche.territoireLibelle")));
    }

    /** PRF-21, EMP-08 : aucun élément du thème dans « Ma veille » ni dans toutes les actualités ; un autre compte n'en voit pas. */
    @Test
    void lesBarometresSontCeuxDeLAppelantEtAbsentsDeMaVeille() {
        suivre("lina", "DEP-69");
        texte("DEP-69", "DIFFICULTES_RECRUTEMENT", "2026-07-01", "2026-09-30", "très fortes");

        Api.enTantQue("lina").when().get("/api/v1/me/veille").then().statusCode(200).body("total", equalTo(0));
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200).body("total", equalTo(0));
        Api.enTantQue("ines").queryParam("theme", THEME_EMPLOI).when().get(ACTUALITES).then().statusCode(200)
                .body("items", empty()).body("total", equalTo(0));
    }
}
