package io.argos.api.veille;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.JeuRecherche;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

/**
 * Thème d'une source web (WEB-08) : {@code PATCH /api/v1/veille-web/sources/{id}} range, change ou enlève le thème ;
 * propriétaire d'une source personnelle ou administrateur de l'espace seulement ; un thème n'accorde aucun droit.
 */
@QuarkusTest
class ThemeSourceWebTest {

    private static final String SOURCES = "/api/v1/veille-web/sources";
    private static final int THEME_MAX = 40;

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuRecherche jeu;

    @Inject
    DataSource dataSource;

    private UUID lina;
    private UUID sourcePersonnelle;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        lina = Api.compte("lina");
        sourcePersonnelle = jeu.sourcePersonnelle(lina);
    }

    private static ValidatableResponse ranger(String utilisateur, UUID source, String theme) {
        Map<String, Object> corps = new HashMap<>();
        corps.put("theme", theme);
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(corps).when()
                .patch(SOURCES + "/" + source).then();
    }

    private String themeLu(String utilisateur, UUID source) {
        return Api.enTantQue(utilisateur).when().get(SOURCES).then().statusCode(200).extract().jsonPath()
                .getString("find { it.id == '" + source + "' }.theme");
    }

    /** WEB-08-S1 : une source sans thème est rangée dans « IA », la réponse et la liste le montrent. */
    @Test
    void web08S1RangerUneSource() {
        assertNull(themeLu("lina", sourcePersonnelle));
        ranger("lina", sourcePersonnelle, "IA").statusCode(200)
                .body("id", equalTo(sourcePersonnelle.toString())).body("theme", equalTo("IA"));
        assertEquals("IA", themeLu("lina", sourcePersonnelle));
    }

    /** WEB-08 : changer le thème, puis l'enlever (valeur nulle). */
    @Test
    void web08ChangerPuisEnleverLeTheme() {
        ranger("lina", sourcePersonnelle, "IA").statusCode(200);
        ranger("lina", sourcePersonnelle, "Java").statusCode(200).body("theme", equalTo("Java"));
        ranger("lina", sourcePersonnelle, null).statusCode(200).body("theme", nullValue());
        assertEquals(null, themeLu("lina", sourcePersonnelle));
    }

    /** WEB-08 : les blancs de bord sont retirés ; le nom garde sa casse. */
    @Test
    void web08NomNettoyeDesBlancsDeBord() {
        ranger("lina", sourcePersonnelle, "  Cinéma et séries \n").statusCode(200)
                .body("theme", equalTo("Cinéma et séries"));
    }

    /** WEB-08-S4 : un nom vide ou blanc est refusé, le thème reste inchangé. */
    @Test
    void web08S4NomVideRefuse() {
        ranger("lina", sourcePersonnelle, "IA").statusCode(200);
        ranger("lina", sourcePersonnelle, "").statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        ranger("lina", sourcePersonnelle, "   ").statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        assertEquals("IA", themeLu("lina", sourcePersonnelle));
    }

    /**
     * PRF-13-S5 : « Sans thème » désigne dans le menu les actualités des sources sans thème ; ce nom, quelle que soit sa
     * casse et ses blancs de bord, est refusé à une source, dont le thème reste inchangé.
     */
    @Test
    void prf13S5NomSansThemeReserveRefuse() {
        ranger("lina", sourcePersonnelle, "IA").statusCode(200);
        ranger("lina", sourcePersonnelle, "Sans thème").statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        ranger("lina", sourcePersonnelle, " SANS THÈME ").statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        ranger("lina", sourcePersonnelle, "sans thème").statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        ranger("lina", sourcePersonnelle, "Sans thème").statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        ranger("lina", sourcePersonnelle, "Sans  thème").statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        assertEquals("IA", themeLu("lina", sourcePersonnelle));
        ranger("lina", sourcePersonnelle, "Sans thèmes").statusCode(200).body("theme", equalTo("Sans thèmes"));
    }

    /** WEB-08-S5 : 40 caractères sont admis (décision Q-3), blancs de début et de fin non comptés. */
    @Test
    void web08S5NomDeQuaranteCaracteres() {
        ranger("lina", sourcePersonnelle, "  " + "x".repeat(THEME_MAX) + "  ").statusCode(200);
        assertEquals("x".repeat(THEME_MAX), themeLu("lina", sourcePersonnelle));
    }

    /** WEB-08-S4, WEB-08-S6 : 41 caractères sont refusés, le thème reste inchangé. */
    @Test
    void web08S6NomDeQuaranteEtUnCaracteres() {
        ranger("lina", sourcePersonnelle, "IA").statusCode(200);
        ranger("lina", sourcePersonnelle, "y".repeat(THEME_MAX + 1)).statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE"));
        assertEquals("IA", themeLu("lina", sourcePersonnelle));
    }

    /** WEB-08-S4 : la longueur se compte en caractères, pas en octets. */
    @Test
    void web08NomAccentueCompteEnCaracteres() {
        ranger("lina", sourcePersonnelle, "é".repeat(THEME_MAX)).statusCode(200);
    }

    /** WEB-08-S4 : la longueur se compte en caractères, y compris ceux de deux unités UTF-16. */
    @Test
    void web08NomDeCaracteresHorsPlanDeBaseCompteEnCaracteres() {
        String quarante = "\uD83C\uDFAC".repeat(THEME_MAX);
        ranger("lina", sourcePersonnelle, quarante).statusCode(200);
        assertEquals(quarante, themeLu("lina", sourcePersonnelle));
        ranger("lina", sourcePersonnelle, quarante + "\uD83C\uDFAC").statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE"));
    }

    /** WEB-08-S4 : un nom fait de blancs invisibles ou qui contient un caractère de contrôle est refusé. */
    @Test
    void web08NomInvisibleOuAvecCaractereDeControleRefuse() {
        ranger("lina", sourcePersonnelle, "IA").statusCode(200);
        for (String refuse : new String[] {"\u00A0\u200B", "IA" + (char) 0, "a" + (char) 10 + "b", "a" + (char) 9 + "b"}) {
            ranger("lina", sourcePersonnelle, refuse).statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        }
        ranger("lina", sourcePersonnelle, "\u00A0Java\u00A0").statusCode(200).body("theme", equalTo("Java"));
    }

    /**
     * EMP-01-S2 : « Emploi », thème des baromètres de l'emploi, est refusé à une source web en toute casse, avec un message
     * qui invite à choisir un autre nom ; le thème reste inchangé, et un nom qui ne fait que le contenir est admis.
     */
    @Test
    void emp01S2ThemeEmploiReserve() {
        ranger("lina", sourcePersonnelle, "IA").statusCode(200);
        for (String reserve : new String[] {"Emploi", "emploi", " EMPLOI "}) {
            ranger("lina", sourcePersonnelle, reserve).statusCode(400).body("code", equalTo("DONNEE_INVALIDE"))
                    .body("message", containsString("autre nom"));
        }
        assertEquals("IA", themeLu("lina", sourcePersonnelle));
        ranger("lina", sourcePersonnelle, "Emploi du temps").statusCode(200).body("theme", equalTo("Emploi du temps"));
    }

    /** WEB-08 : un corps sans la clé theme, vide ou absent est refusé sans effacer le thème ; seul null le retire. */
    @Test
    void web08CorpsSansCleThemeRefuse() {
        ranger("lina", sourcePersonnelle, "IA").statusCode(200);
        for (String corps : new String[] {"{}", "{\"them\":\"Java\"}"}) {
            Api.enTantQue("lina").contentType(ContentType.JSON).body(corps).when().patch(SOURCES + "/" + sourcePersonnelle)
                    .then().statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        }
        Api.enTantQue("lina").contentType(ContentType.JSON).when().patch(SOURCES + "/" + sourcePersonnelle).then()
                .statusCode(400);
        assertEquals("IA", themeLu("lina", sourcePersonnelle));
        ranger("lina", sourcePersonnelle, null).statusCode(200).body("theme", nullValue());
    }

    /**
     * WEB-08 : sous le rôle {@code argos_app}, la base refuse seule ce que l'API contrôle : le thème d'une source d'autrui ou
     * d'une source d'espace dont on n'est pas administrateur ne change pas (0 ligne), et aucune autre colonne ne se modifie.
     */
    @Test
    void web08PolitiqueEtDroitDeColonneSousArgosApp() throws SQLException {
        UUID espace = Api.nouvelEspace("karim", "Équipe base");
        Api.ajouterMembre("karim", espace.toString(), "lina", "CONTRIBUTEUR");
        UUID sourceEspace = jeu.sourceEspace(espace, Api.compte("karim"));
        Api.compte("ines");
        String rangement = "UPDATE source_web SET theme = 'Base' WHERE id = ?";

        assertEquals(1, sousArgosApp("lina", null, rangement, sourcePersonnelle));
        assertEquals(0, sousArgosApp("ines", null, rangement, sourcePersonnelle));
        assertEquals(0, sousArgosApp("lina", espace, rangement, sourceEspace));
        assertEquals(1, sousArgosApp("karim", espace, rangement, sourceEspace));
        SQLException refus = assertThrows(SQLException.class, () -> sousArgosApp("lina", null,
                "UPDATE source_web SET libelle = 'Autre' WHERE id = ?", sourcePersonnelle));
        assertEquals("42501", refus.getSQLState(), "privilège UPDATE limité à la colonne theme");
    }

    /** Exécute une écriture sous {@code argos_app} avec le compte et l'espace courants donnés ; renvoie le nombre de lignes. */
    private int sousArgosApp(String utilisateur, UUID espace, String instruction, UUID source) throws SQLException {
        UUID compte = Api.compte(utilisateur);
        try (Connection connexion = dataSource.getConnection()) {
            connexion.setAutoCommit(false);
            try (Statement requete = connexion.createStatement()) {
                requete.execute("SET LOCAL ROLE argos_app");
                try (PreparedStatement contexte = connexion.prepareStatement(
                        "SELECT set_config('argos.compte_courant', ?, true), set_config('argos.espace_courant', ?, true)")) {
                    contexte.setString(1, compte.toString());
                    contexte.setString(2, espace == null ? "" : espace.toString());
                    contexte.execute();
                }
                try (PreparedStatement ecriture = connexion.prepareStatement(instruction)) {
                    ecriture.setObject(1, source);
                    int lignes = ecriture.executeUpdate();
                    connexion.commit();
                    return lignes;
                }
            } catch (SQLException erreur) {
                connexion.rollback();
                throw erreur;
            }
        }
    }

    /** WEB-08-S2 : un membre non administrateur ne change pas le thème d'une source d'espace (403). */
    @Test
    void web08S2RoleInsuffisant() {
        UUID espace = Api.nouvelEspace("karim", "Équipe thèmes");
        Api.ajouterMembre("karim", espace.toString(), "lina", "CONTRIBUTEUR");
        UUID sourceEspace = jeu.sourceEspace(espace, Api.compte("karim"));
        ranger("karim", sourceEspace, "IA").statusCode(200);

        ranger("lina", sourceEspace, "Java").statusCode(403);
        assertEquals("IA", themeLu("karim", sourceEspace));
        assertEquals("IA", themeLu("lina", sourceEspace));
    }

    /** WEB-08 : l'administrateur de l'espace range une source d'espace. */
    @Test
    void web08AdministrateurRangeUneSourceDEspace() {
        UUID espace = Api.nouvelEspace("karim", "Équipe admin");
        UUID sourceEspace = jeu.sourceEspace(espace, Api.compte("karim"));
        ranger("karim", sourceEspace, "Sécurité").statusCode(200).body("theme", equalTo("Sécurité"));
        Api.enTantQue("karim").when().get(SOURCES).then().statusCode(200).body("theme", hasItem("Sécurité"));
    }

    /** WEB-08-S3 : la source personnelle d'un autre compte est introuvable (404), rien n'est modifié. */
    @Test
    void web08S3SourceHorsDePortee() {
        Api.assurerCompte("ines");
        ranger("lina", sourcePersonnelle, "IA").statusCode(200);
        ranger("ines", sourcePersonnelle, "Intrus").statusCode(404);
        assertEquals("IA", themeLu("lina", sourcePersonnelle));
    }

    /** WEB-08 : une source inconnue est introuvable (404). */
    @Test
    void web08SourceInconnue() {
        ranger("lina", UUID.randomUUID(), "IA").statusCode(404);
    }

    /** Un thème n'accorde aucun droit : le non-membre d'un espace ne voit pas la source rangée dans un thème. */
    @Test
    void web08UnThemeNAccordeAucunDroit() {
        UUID espace = Api.nouvelEspace("karim", "Équipe droits");
        UUID sourceEspace = jeu.sourceEspace(espace, Api.compte("karim"));
        ranger("karim", sourceEspace, "IA").statusCode(200);
        Api.assurerCompte("oscar");
        ranger("oscar", sourceEspace, "IA").statusCode(404);
        Api.enTantQue("oscar").when().get(SOURCES).then().statusCode(200).body("size()", equalTo(0));
    }

    @Test
    void sansJetonRefuse() {
        RestAssured.given().contentType(ContentType.JSON).body("{\"theme\":\"IA\"}").when()
                .patch(SOURCES + "/" + sourcePersonnelle).then().statusCode(401);
    }
}
