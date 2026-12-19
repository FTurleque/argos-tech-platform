package io.argos.api.veille;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.argos.emploi.ReferentielMetiers;
import io.argos.testsupport.Api;
import io.argos.testsupport.JeuRecherche;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;

/**
 * Veille d'un seul profil (PRF-02-S5, PRF-02-S6, ARCH-0060) et rattachement d'un abonnement personnel à un profil
 * (ABO-14), avec des jetons réels et la base. Les profils actifs de lina sont {@code developpeur} et {@code culture}.
 */
@QuarkusTest
class VeilleParProfilTest {

    private static final String VEILLE = "/api/v1/me/veille";
    private static final String ACTUALITES = "/api/v1/me/actualites";
    private static final String ABONNEMENTS = "/api/v1/subscriptions";
    private static final Instant JOUR = Instant.parse("2026-11-20T10:00:00Z");
    private static final String PAQUET_DU_PROJET = "pkg:maven/org.exemple/projet";
    private static final String PAQUET_SUIVI = "pkg:maven/org.exemple/suivi";
    /** Avis qui touche un projet de lina : il relève du profil developpeur. */
    private static final String AVIS_DU_PROJET = "Faille du projet";
    /** Avis que seul un abonnement au paquet {@link #PAQUET_SUIVI} retient. */
    private static final String AVIS_SUIVI = "Faille du paquet suivi";

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuRecherche jeu;

    @Inject
    ReferentielMetiers metiers;

    private UUID espace;

    @BeforeEach
    void preparer() {
        nettoyer();
        espace = Api.nouvelEspace("lina", "Espace des profils");
        UUID signal = jeu.signal("GHSA-PROFIL-PROJET", AVIS_DU_PROJET, "résumé", "HIGH", JOUR, PAQUET_DU_PROJET);
        jeu.impact(signal, jeu.projet(espace, "Portail"));
        jeu.signal("GHSA-PROFIL-SUIVI", AVIS_SUIVI, "résumé", "LOW", JOUR, PAQUET_SUIVI);
        activer("developpeur", "culture");
    }

    /** Les préférences survivent à la remise à zéro de la base : un profil de lina fausserait les classes suivantes. */
    @AfterEach
    void nettoyer() {
        baseDeTest.reset();
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur");
    }

    private static void activer(String... profils) {
        Api.enTantQue("lina").contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of(profils)))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);
    }

    private static ValidatableResponse creer(String type, String valeur, String profil) {
        Map<String, Object> corps = new HashMap<>(Map.of("scope", "PERSONAL", "filters",
                List.of(Map.of("type", type, "value", valeur)), "channel", "in_app", "frequency", "daily", "mandatory", false));
        if (profil != null) {
            corps.put("profil", profil);
        }
        return Api.enTantQue("lina").contentType(ContentType.JSON).body(corps).when().post(ABONNEMENTS).then();
    }

    private static String suivreLePaquet(String profil) {
        return creer("PACKAGE", PAQUET_SUIVI, profil).statusCode(201).body("profil", equalTo(profil)).extract().path("id");
    }

    private static ValidatableResponse rattacher(String utilisateur, String abonnement, String profil) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(Map.of("profil", profil)).when()
                .patch(ABONNEMENTS + "/" + abonnement).then();
    }

    private static ValidatableResponse veille(String profil) {
        return Api.enTantQue("lina").queryParam("profil", profil).when().get(VEILLE).then().statusCode(200);
    }

    private String profilEnBase(String abonnement) {
        return baseDeTest.string("SELECT profil FROM subscription WHERE id = ?", UUID.fromString(abonnement));
    }

    /**
     * PRF-02-S5, INV-3 : chaque profil ne restitue que ses éléments et ceux de ses abonnements ; sans profil demandé, la
     * veille reste l'union que lit le desktop publié.
     */
    @Test
    void prf02S5ProfilDemande() {
        suivreLePaquet("culture");

        veille("developpeur").body("items.titre", contains(AVIS_DU_PROJET)).body("total", equalTo(1))
                .body("profilsActifs", contains("developpeur", "culture"));
        veille("culture").body("items.titre", contains(AVIS_SUIVI)).body("total", equalTo(1))
                .body("profilsActifs", contains("developpeur", "culture"));
        Api.enTantQue("lina").when().get(VEILLE).then().statusCode(200)
                .body("items.titre", containsInAnyOrder(AVIS_DU_PROJET, AVIS_SUIVI));
        veille(" ").body("total", equalTo(2));
    }

    /** PRF-02-S6 : un profil publié mais inactif, ou inconnu, est refusé sur les trois lectures. */
    @ParameterizedTest
    @ValueSource(strings = {VEILLE, ACTUALITES, ACTUALITES + "/themes"})
    void prf02S6ProfilInactifOuInconnu(String chemin) {
        for (String profil : List.of("artiste", "astrologue")) {
            Api.enTantQue("lina").queryParam("profil", profil).when().get(chemin).then().statusCode(400)
                    .body("code", equalTo("DONNEE_INVALIDE"));
        }
    }

    /** ABO-14-S1 : un sujet suivi est rattaché au profil du sujet, une entité au profil culture. */
    @Test
    void abo14S1ProfilDeLObjetSuivi() {
        activer("culture");
        Api.enTantQue("lina").when().post("/api/v1/sujets/docker/suivi").then().statusCode(201);
        Api.enTantQue("lina").when().get(ABONNEMENTS).then().statusCode(200).body("profil", contains("developpeur"));

        creer("SUJET", "python", null).statusCode(201).body("profil", equalTo("developpeur"));
        creer("ENTITE", "tmdb-film:348", null).statusCode(201).body("profil", equalTo("culture"));
    }

    /** Suivre de nouveau un sujet dont l'abonnement a changé de profil active ce profil : le suivi annoncé n'est pas masqué. */
    @Test
    void suivreDeNouveauActiveLeProfilDeLAbonnement() {
        Api.enTantQue("lina").when().post("/api/v1/sujets/docker/suivi").then().statusCode(201);
        String abonnement = baseDeTest.string("SELECT id::text FROM subscription");
        rattacher("lina", abonnement, "artiste").statusCode(200);
        Api.enTantQue("lina").when().post(ABONNEMENTS + "/" + abonnement + "/suspension").then().statusCode(200);

        Api.enTantQue("lina").when().post("/api/v1/sujets/docker/suivi").then().statusCode(200);

        assertEquals("artiste", profilEnBase(abonnement));
        Api.enTantQue("lina").when().get("/api/v1/preferences").then().statusCode(200)
                .body("profilsActifs", containsInAnyOrder("developpeur", "culture", "artiste"));
    }

    /** ABO-14 : sans profil demandé ni objet qui en désigne un, developpeur s'il est actif, sinon le premier profil actif. */
    @Test
    void abo14DemandeDUnClientAnterieur() {
        creer("PACKAGE", PAQUET_SUIVI, null).statusCode(201).body("profil", equalTo("developpeur"));
        activer("emploi", "culture");
        creer("PACKAGE", PAQUET_DU_PROJET, null).statusCode(201).body("profil", equalTo("culture"));
    }

    /** ABO-14-S2 : l'abonnement rattaché à un autre profil paraît avec lui et plus avec le précédent. */
    @Test
    void abo14S2ChangementDeProfil() {
        String abonnement = suivreLePaquet("developpeur");
        veille("developpeur").body("items.titre", containsInAnyOrder(AVIS_DU_PROJET, AVIS_SUIVI));

        rattacher("lina", abonnement, "culture").statusCode(200).body("id", equalTo(abonnement))
                .body("profil", equalTo("culture"));

        veille("culture").body("items.titre", contains(AVIS_SUIVI));
        veille("developpeur").body("items.titre", contains(AVIS_DU_PROJET));
    }

    /** Q-3 : rattaché à un profil inactif, l'abonnement est conservé et masqué ; la réactivation le rend. */
    @Test
    void abonnementDUnProfilInactifMasqueJusquALaReactivation() {
        String abonnement = suivreLePaquet("artiste");
        veille("developpeur").body("items.titre", contains(AVIS_DU_PROJET));
        veille("culture").body("items", empty());

        activer("developpeur", "artiste");

        veille("artiste").body("items.titre", contains(AVIS_SUIVI));
        assertEquals("artiste", profilEnBase(abonnement));
    }

    /** ABO-14-S3 : un profil absent du catalogue est refusé à la création comme au changement, sans rien modifier. */
    @Test
    void abo14S3ProfilInconnu() {
        creer("PACKAGE", PAQUET_SUIVI, "astrologue").statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM subscription"));

        String abonnement = suivreLePaquet("developpeur");
        rattacher("lina", abonnement, "astrologue").statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        rattacher("lina", abonnement, " ").statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        assertEquals("developpeur", profilEnBase(abonnement));
    }

    /** ABO-14-S5 : l'abonnement personnel d'un tiers est introuvable et reste inchangé. */
    @Test
    void abo14S5AbonnementDUnTiers() {
        String abonnement = suivreLePaquet("developpeur");
        Api.assurerCompte("ines");

        rattacher("ines", abonnement, "culture").statusCode(404);

        assertEquals("developpeur", profilEnBase(abonnement));
    }

    /**
     * ABO-14-S6 : l'objet suivi décide du profil même inactif ; l'abonnement ne paraît alors pas avec le profil actif.
     */
    @Test
    void abo14S6ObjetSuiviDUnProfilInactif() throws IOException {
        try (InputStream csv = getClass().getClassLoader().getResourceAsStream("fixtures/emploi/rome-test.csv")) {
            metiers.importer(csv, "test-profils");
        }
        activer("developpeur");

        creer("ENTITE", "tmdb-film:348", null).statusCode(201).body("profil", equalTo("culture"));
        creer("BAROMETRE", "M1805:FR", null).statusCode(201).body("profil", equalTo("emploi"));

        Api.enTantQue("lina").queryParam("profil", "developpeur").when().get(ACTUALITES + "/themes").then().statusCode(200)
                .body("$", empty());
    }

    /** PRF-02-S7 : l'avis que seul un abonnement d'équipe retient n'entre dans « Ma veille » pour aucun profil. */
    @Test
    void prf02S7AbonnementDEquipeAbsentDeMaVeille() {
        creerPourLEquipe(abonnementDEquipe()).statusCode(201);

        veille("developpeur").body("items.titre", contains(AVIS_DU_PROJET));
        veille("culture").body("items", empty());
        Api.enTantQue("lina").when().get(VEILLE).then().statusCode(200).body("items.titre", contains(AVIS_DU_PROJET));
    }

    private Map<String, Object> abonnementDEquipe() {
        return new HashMap<>(Map.of("scope", "TEAM", "teamWorkspaceId", espace, "filters",
                List.of(Map.of("type", "PACKAGE", "value", PAQUET_SUIVI)), "channel", "in_app", "frequency", "daily",
                "mandatory", false));
    }

    private static ValidatableResponse creerPourLEquipe(Map<String, Object> corps) {
        return Api.enTantQue("lina").contentType(ContentType.JSON).body(corps).when().post(ABONNEMENTS).then();
    }

    /** Q-2, INV-1 : un abonnement d'équipe, socle commun, n'est rattaché à aucun profil et ne peut pas l'être. */
    @Test
    void unAbonnementDEquipeNAAucunProfil() {
        Map<String, Object> corps = abonnementDEquipe();
        String equipe = creerPourLEquipe(corps).statusCode(201).body("profil", nullValue()).extract().path("id");

        rattacher("lina", equipe, "culture").statusCode(400).body("code", equalTo("DONNEE_INVALIDE"));
        corps.put("profil", "culture");
        creerPourLEquipe(corps).statusCode(400);
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM subscription WHERE profil IS NULL"));
    }
}
