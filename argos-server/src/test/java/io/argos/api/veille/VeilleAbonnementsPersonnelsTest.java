package io.argos.api.veille;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.api.SignauxAbonnements;
import io.argos.catalog.sujet.CatalogueSujets;
import io.argos.catalog.sujet.CataloguesDeTest;
import io.argos.catalog.sujet.ExempleSelection;
import io.argos.catalog.sujet.RegleSelection;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.testsupport.Api;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.PassageCorrelation;
import io.argos.testsupport.ReglementaireFixtures;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;

/**
 * Sources des abonnements {@code PERSONAL} ajoutées à la veille par profils ({@code GET /api/v1/me/veille},
 * décision Q-3 de {@code profils-veille}, tâche 3.9, PRF-02, ABO-04, ABO-05, PRF-05). Jetons réels, lectures
 * sous la RLS du rôle {@code argos_app}, deux espaces : l'espace A (ines, jules) et l'espace B (karim).
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class VeilleAbonnementsPersonnelsTest {

    private static final String LIB = "pkg:maven/org.exemple/abonnement";
    /** Avis qui impacte le projet de l'espace A. */
    private static final String AVIS_A = "GHSA-ABO-A";
    /** Avis qui impacte le projet de l'espace B. */
    private static final String AVIS_B = "GHSA-ABO-B";
    private static final String VALIDEE = "JORFTEXT000097200001";

    @Inject
    TestDb baseDeTest;

    @Inject
    ReglementaireFixtures reg;

    @Inject
    ProjectDirectory projects;

    @Inject
    InventoryService inventories;

    @Inject
    SourceSynchronizer synchronizer;

    @Inject
    PassageCorrelation passageCorrelation;

    @Inject
    SignauxAbonnements signauxAbonnements;

    private UUID espaceA;
    private UUID projetA;
    private UUID projetB;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        for (String utilisateur : List.of("ines", "jules", "karim")) {
            baseDeTest.exec("DELETE FROM workspace_preference_utilisateur WHERE compte_id = '" + Api.compte(utilisateur) + "'");
        }
        espaceA = Api.nouvelEspace("ines", "Espace A");
        Api.ajouterMembre("ines", espaceA.toString(), "jules", "LECTEUR");
        UUID espaceB = Api.nouvelEspace("karim", "Espace B");

        projetA = projects.create(espaceA, "paie-app", null, null);
        importer(projetA, LIB + "@1.2.0");
        projetB = projects.create(espaceB, "rh-app", null, null);
        importer(projetB, "pkg:cargo/hyper@0.14.0");
        Fixtures.stubOsv(
                AVIS_A, "2026-11-10T00:00:00Z",
                Fixtures.osv(AVIS_A, "2026-11-10T00:00:00Z", "Maven", "org.exemple:abonnement", LIB, "0", "1.3.0"),
                AVIS_B, "2026-11-09T00:00:00Z",
                Fixtures.osv(AVIS_B, "2026-11-09T00:00:00Z", "crates.io", "hyper", "pkg:cargo/hyper", "0", "9.9.9"));
        synchronizer.synchronize("OSV");
        passageCorrelation.executer();
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM project_impact WHERE project_id = '" + projetA + "'"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM project_impact WHERE project_id = '" + projetB + "'"));

        UUID ines = Api.compte("ines");
        reg.domaine(espaceA, "paie", "Paie", ines);
        reg.expert(espaceA, "paie", ines);
        reg.fiche(reg.texte(VALIDEE, "Décret relatif à la paie", LocalDate.of(2026, 11, 2), LocalDate.of(2027, 1, 1)),
                espaceA, "paie", "VALIDEE", "Résumé relu par l'expert.", ines);
    }

    private void importer(UUID projet, String purl) {
        inventories.importSbom(projet, Fixtures.cyclonedx("1.6", Instant.now().minus(2, ChronoUnit.DAYS).toString(),
                java.util.Collections.singletonList(new String[] {"c", purl}), List.of("c"))
                .getBytes(StandardCharsets.UTF_8), "ci");
    }

    private static void activer(String utilisateur, String... profils) {
        Api.enTantQue(utilisateur).contentType(ContentType.JSON)
                .body(Map.of("profilsActifs", List.of(profils)))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);
    }

    private static String abonnement(String utilisateur, String scope, UUID espace, String type, String valeur) {
        String equipe = espace == null ? "" : ",\"teamWorkspaceId\":\"" + espace + "\"";
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON)
                .body("{\"scope\":\"" + scope + "\"" + equipe + ",\"filters\":[{\"type\":\"" + type + "\",\"value\":\""
                        + valeur + "\"}],\"channel\":\"in_app\",\"frequency\":\"daily\",\"mandatory\":false}")
                .when().post("/api/v1/subscriptions").then().statusCode(201).extract().path("id");
    }

    private static String personnel(String utilisateur, String type, String valeur) {
        return abonnement(utilisateur, "PERSONAL", null, type, valeur);
    }

    private static JsonPath veille(String utilisateur) {
        return Api.enTantQue(utilisateur).when().get("/api/v1/me/veille").then().statusCode(200).extract().jsonPath();
    }

    private static List<String> identifiants(JsonPath veille) {
        return veille.getList("items.identifiant");
    }

    private static String element(String identifiant) {
        return "items.find { it.identifiant == '" + identifiant + "' }.";
    }

    /**
     * PRF-02-S3 (Q-3) : un abonnement PERSONAL vise une source hors des profils actifs ; elle s'ajoute à
     * l'union, sans rubrique de profil, avec l'abonnement qui l'a retenue. Les éléments des profils gardent
     * leurs rubriques.
     */
    @Test
    void prf02S3SourceDUnAbonnementPersonnelHorsDesProfils() {
        activer("jules", "expert-metier");
        assertEquals(List.of(VALIDEE), identifiants(veille("jules")), "sans abonnement : la seule veille du profil");

        String rust = personnel("jules", "TECHNOLOGY", "rust");
        JsonPath veille = veille("jules");
        assertEquals(List.of("expert-metier"), veille.getList("profilsActifs"));
        assertEquals(List.of(VALIDEE, AVIS_B), identifiants(veille), "fiche publiée le 2026-11-02, avis le 2026-01-01");

        assertEquals("AVIS_SECURITE", veille.getString(element(AVIS_B) + "type"));
        assertEquals(List.of(), veille.getList(element(AVIS_B) + "profils"));
        assertEquals(List.of(), veille.getList(element(AVIS_B) + "rubriques"));
        assertEquals(List.of(rust), veille.getList(element(AVIS_B) + "abonnements"));
        assertEquals(List.of(), veille.getList(element(AVIS_B) + "projets"),
                "le projet impacté appartient à l'espace B, hors des espaces de jules");

        assertEquals(List.of("reglementation"), veille.getList(element(VALIDEE) + "rubriques.identifiant"));
        assertEquals(List.of(), veille.getList(element(VALIDEE) + "abonnements"));
    }

    /**
     * ABO-11, PRF-21 : un abonnement au filtre ENTITE retient des événements d'entités, qui ne sont pas des éléments de
     * « Ma veille » : elle garde la veille du profil et ne restitue aucun d'eux.
     */
    @Test
    void abo11PrfUnFiltreEntiteNAjouteRienAMaVeille() {
        activer("jules", "expert-metier");
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES ('tmdb-film:348', 'tmdb-film', 'FILM', 'Alien', now())
                """);
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le)
                VALUES (gen_random_uuid(), 'tmdb-film:348', 'FR', 'SALLE', current_date, 'ANNONCE', now())
                """);
        personnel("jules", "ENTITE", "tmdb-film:348");

        JsonPath veille = veille("jules");

        assertEquals(List.of(VALIDEE), identifiants(veille), "seule la veille du profil reste");
        assertEquals(1, veille.getInt("total"));
    }

    /**
     * Dédoublonnage : un avis retenu par le profil developpeur et par deux abonnements PERSONAL est restitué une
     * fois, avec sa rubrique de profil, ses projets et les deux abonnements.
     */
    @Test
    void q3UnionSansDoublonProfilEtAbonnements() {
        activer("jules", "developpeur");
        String parPaquet = personnel("jules", "PACKAGE", LIB);
        String parTechnologie = personnel("jules", "TECHNOLOGY", "java");

        JsonPath veille = veille("jules");
        List<String> ids = identifiants(veille);
        assertEquals(new HashSet<>(ids).size(), ids.size(), "aucun doublon : " + ids);
        assertEquals(List.of(AVIS_A), ids);
        assertEquals(List.of("developpeur"), veille.getList(element(AVIS_A) + "profils"));
        assertEquals(List.of("securite"), veille.getList(element(AVIS_A) + "rubriques.identifiant"));
        assertEquals(List.of(projetA.toString()), veille.getList(element(AVIS_A) + "projets.projetId"));
        assertEquals(List.of(parPaquet, parTechnologie).stream().sorted().toList(),
                veille.getList(element(AVIS_A) + "abonnements"));
        assertTrue(veille.getList(element(AVIS_A) + "gardeFous", String.class).stream().anyMatch(gardeFou -> gardeFou.contains("impact")));
    }

    /**
     * PRF-02-S4, inter-espaces (ABO-05, PRF-05) : un abonnement n'élargit jamais les données visibles. Les
     * projets concernés restent limités aux espaces de l'appelant, un critère PROJECT hors de ses espaces ne
     * retient rien, et l'abonnement PERSONAL d'un autre utilisateur ne s'applique pas.
     */
    @Test
    void prf02S4AbonnementPersonnelDansLaLimiteDesDroits() {
        activer("karim", "expert-metier");
        personnel("karim", "TECHNOLOGY", "rust");
        JsonPath deKarim = veille("karim");
        assertEquals(List.of(AVIS_B), identifiants(deKarim), "la fiche de l'espace A n'est pas visible de karim");
        assertEquals(List.of(projetB.toString()), deKarim.getList(element(AVIS_B) + "projets.projetId"));

        activer("jules", "expert-metier");
        assertEquals(List.of(VALIDEE), identifiants(veille("jules")), "l'abonnement de karim ne s'applique pas à jules");

        personnel("jules", "PROJECT", projetB.toString());
        String brut = Api.enTantQue("jules").when().get("/api/v1/me/veille").then().statusCode(200).extract().asString();
        assertEquals(List.of(VALIDEE), identifiants(veille("jules")), "projet de l'espace B : rien n'est retenu");
        assertFalse(brut.contains(projetB.toString()), brut);
        assertFalse(brut.contains("rh-app"), brut);

        personnel("jules", "PROJECT", projetA.toString());
        JsonPath veille = veille("jules");
        assertEquals(List.of(VALIDEE, AVIS_A), identifiants(veille), "projet de l'espace A : son avis est retenu");
        assertEquals(List.of(projetA.toString()), veille.getList(element(AVIS_A) + "projets.projetId"));
    }

    /**
     * Seuls les abonnements PERSONAL actifs de l'appelant s'ajoutent : le socle TEAM reste restitué par
     * {@code GET /api/v1/me/watch}, et un abonnement PERSONAL quitté cesse de s'appliquer.
     */
    @Test
    void q3SeulsLesAbonnementsPersonnelsActifs() {
        activer("jules", "expert-metier");
        abonnement("ines", "TEAM", espaceA, "TECHNOLOGY", "rust");
        assertEquals(List.of(VALIDEE), identifiants(veille("jules")));
        assertTrue(Api.enTantQue("jules").when().get("/api/v1/me/watch").then().statusCode(200).extract().jsonPath()
                .getList("items.externalId").contains(AVIS_B), "le socle TEAM figure dans /me/watch");

        String rust = personnel("jules", "TECHNOLOGY", "rust");
        assertTrue(identifiants(veille("jules")).contains(AVIS_B));
        Api.enTantQue("jules").when().post("/api/v1/subscriptions/" + rust + "/leave").then().statusCode(204);
        assertEquals(List.of(VALIDEE), identifiants(veille("jules")));
    }

    // ------------------------------------------------------------------ filtre SUJET (ABO-10, SUJ-08, SUJ-09, SUJ-10)

    /** Catalogue de test d'un sujet dont les critères sont donnés : technologies, paquets, sources. */
    private static CatalogueSujets sujet(String identifiant, List<String> technologies, List<String> paquets,
            List<String> sources, RegleSelection regle) {
        return CataloguesDeTest.avec(CataloguesDeTest.fiche(identifiant,
                CataloguesDeTest.criteres(technologies, paquets, sources, null), regle));
    }

    private static List<String> externalIds(String utilisateur) {
        return Api.enTantQue(utilisateur).when().get("/api/v1/me/watch").then().statusCode(200).extract().jsonPath()
                .getList("items.externalId");
    }

    /**
     * ABO-10-S1 (signaux) : l'abonnement ne stocke que l'identifiant du sujet ; la fiche courante fait foi à chaque
     * restitution, sans migration de l'abonnement. (Les produits du calendrier de la fiche relèvent de PRF-15.)
     */
    @Test
    void abo10S1LaFicheCouranteFaitFoi() {
        activer("jules", "expert-metier");
        personnel("jules", "SUJET", "python");

        try (Substitution fiche = Substitution.remplacer(signauxAbonnements, "sujets",
                sujet("python", null, List.of(LIB), null, null))) {
            assertEquals(List.of(VALIDEE, AVIS_A), identifiants(veille("jules")), "paquet de la fiche : avis A");
        }
        try (Substitution fichePlusRecente = Substitution.remplacer(signauxAbonnements, "sujets",
                sujet("python", List.of("rust"), null, null, null))) {
            assertEquals(List.of(VALIDEE, AVIS_B), identifiants(veille("jules")), "fiche corrigée : avis B, même abonnement");
        }
    }

    /** ABO-10-S3 : un sujet dont la seule technologie est rust retient les mêmes signaux que TECHNOLOGY=rust. */
    @Test
    void abo10S3CriteresEquivalentsAUnFiltreTechnologie() {
        String sujet = personnel("jules", "SUJET", "python");
        List<String> parSujet;
        try (Substitution fiche = Substitution.remplacer(signauxAbonnements, "sujets",
                sujet("python", List.of("rust"), null, null, null))) {
            parSujet = externalIds("jules");
        }
        Api.enTantQue("jules").when().delete("/api/v1/subscriptions/" + sujet).then().statusCode(204);
        personnel("jules", "TECHNOLOGY", "rust");

        assertEquals(List.of(AVIS_B), externalIds("jules"));
        assertEquals(externalIds("jules"), parSujet);
    }

    /**
     * ABO-10-S4, SUJ-08 : un abonnement à un sujet que le catalogue ne publie plus est conservé et ne retient aucun
     * élément, sans erreur.
     */
    @Test
    void abo10S4SujetRetireNeRetientRien() {
        activer("jules", "expert-metier");
        String abonnement = personnel("jules", "SUJET", "kotlin");
        try (Substitution fiche = Substitution.remplacer(signauxAbonnements, "sujets",
                sujet("kotlin", null, List.of(LIB), null, null))) {
            assertEquals(List.of(AVIS_A), externalIds("jules"), "sujet présent : l'avis de son paquet");
        }

        try (Substitution sansKotlin = Substitution.remplacer(signauxAbonnements, "sujets", CataloguesDeTest.vide())) {
            assertEquals(List.of(), externalIds("jules"));
            assertEquals(List.of(VALIDEE), identifiants(veille("jules")), "seule la veille du profil reste");
        }
        assertTrue(Api.enTantQue("jules").when().get("/api/v1/subscriptions").then().statusCode(200).extract().jsonPath()
                .getList("id").contains(abonnement), "abonnement conservé");
    }

    /**
     * SUJ-09, D5 : sur une source partagée, la règle de la fiche écarte les publications hors sujet. Les deux avis
     * viennent de la même source OSV ; la règle ne retient que l'avis B. Sans règle, la source donne les deux.
     */
    @Test
    void suj09LaRegleDeSelectionTriLesSignauxDUneSourcePartagee() {
        personnel("jules", "SUJET", "python");
        RegleSelection regle = new RegleSelection(List.of("osv"), List.of("GHSA-ABO-B"), List.of(),
                List.of(new ExempleSelection("osv", "Vulnérabilité de test GHSA-ABO-B"),
                        new ExempleSelection("osv", "Alerte GHSA-ABO-B")),
                List.of(new ExempleSelection("osv", "Vulnérabilité de test GHSA-ABO-A"),
                        new ExempleSelection("osv", "Alerte GHSA-ABO-A")));

        try (Substitution sansRegle = Substitution.remplacer(signauxAbonnements, "sujets",
                sujet("python", null, null, List.of("OSV"), null))) {
            assertEquals(List.of(AVIS_A, AVIS_B), externalIds("jules").stream().sorted().toList(), "sans règle");
        }
        try (Substitution avecRegle = Substitution.remplacer(signauxAbonnements, "sujets",
                sujet("python", null, null, List.of("OSV"), regle))) {
            assertEquals(List.of(AVIS_B), externalIds("jules"), "règle : la rubrique osv et le terme GHSA-ABO-B");
        }
    }

    /**
     * SUJ-10 : un avis que retiennent deux sujets et un abonnement personnel est restitué une fois, avec ses trois
     * motifs ; le champ abonnements des clients installés reste renseigné.
     */
    @Test
    void suj10UnAvisPlusieursMotifs() {
        activer("jules", "expert-metier");
        String premier = personnel("jules", "SUJET", "python");
        String second = personnel("jules", "SUJET", "quarkus");
        String technologie = personnel("jules", "TECHNOLOGY", "java");
        CatalogueSujets deuxSujets = CataloguesDeTest.avec(
                CataloguesDeTest.fiche("python", CataloguesDeTest.criteres(null, List.of(LIB), null, null), null),
                CataloguesDeTest.fiche("quarkus", CataloguesDeTest.criteres(null, List.of(LIB), null, null), null));

        try (Substitution fiches = Substitution.remplacer(signauxAbonnements, "sujets", deuxSujets)) {
            JsonPath veille = veille("jules");
            assertEquals(List.of(VALIDEE, AVIS_A), identifiants(veille), "l'avis A n'est restitué qu'une fois");
            assertEquals(List.of("SUJET", "SUJET", "ABONNEMENT"), veille.getList(element(AVIS_A) + "motifs.type"));
            assertEquals(List.of("python", "quarkus", technologie), veille.getList(element(AVIS_A) + "motifs.id"));
            assertEquals(List.of("Sujet python", "Sujet quarkus", "TECHNOLOGY=java"),
                    veille.getList(element(AVIS_A) + "motifs.libelle"));
            assertEquals(List.of(premier, second, technologie).stream().sorted().toList(),
                    veille.getList(element(AVIS_A) + "abonnements"), "champ conservé pour les clients installés");
            assertEquals(List.of(), veille.getList(element(VALIDEE) + "motifs"), "fiche du profil : aucun motif");

            JsonPath suivi = Api.enTantQue("jules").when().get("/api/v1/me/watch").then().statusCode(200).extract().jsonPath();
            String avis = "items.find { it.externalId == '" + AVIS_A + "' }.";
            assertEquals(List.of("python", "quarkus", technologie), suivi.getList(avis + "motifs.id"));
            assertEquals(3, suivi.getList(avis + "subscriptions").size());
        }
    }
}
