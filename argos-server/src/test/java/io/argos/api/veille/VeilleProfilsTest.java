package io.argos.api.veille;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.aigateway.ReponseIa;
import io.argos.api.SignauxAbonnements;
import io.argos.catalog.sujet.CataloguesDeTest;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.regintel.FicheAnalyse;
import io.argos.releaseradar.CyclesDeVie;
import io.argos.testsupport.Api;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.Mcp;
import io.argos.testsupport.PassageCorrelation;
import io.argos.testsupport.RadarFixtures;
import io.argos.testsupport.RadarFixtures.Cycle;
import io.argos.testsupport.ReglementaireFixtures;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;
import io.restassured.response.ExtractableResponse;
import io.restassured.response.Response;

/**
 * Veille restituée comme l'union des profils actifs ({@code GET /api/v1/me/veille}) et garde-fous appliqués
 * par le serveur, dans l'API et le serveur MCP (PRF-02, PRF-06). Jetons réels, lectures sous la RLS du rôle
 * {@code argos_app} : un avis de sécurité réel (collecte OSV simulée, rapprochement du moteur d'impact) et
 * des fiches réglementaires de l'espace.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class VeilleProfilsTest {

    private static final String LIB = "pkg:maven/org.exemple/veille";
    private static final String AVIS = "GHSA-VEILLE-PRF";
    private static final String VALIDEE = "JORFTEXT000097100001";
    private static final String EN_ATTENTE = "JORFTEXT000097100002";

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

    @Inject
    EcheancesDesSujets echeancesDesSujets;

    @Inject
    CyclesDeVie cyclesDeVie;

    private UUID espace;
    private UUID projet;
    private UUID ficheEnAttente;
    private UUID ficheValidee;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        for (String utilisateur : List.of("ines", "jules", "oscar")) {
            baseDeTest.exec("DELETE FROM workspace_preference_utilisateur WHERE compte_id = '" + Api.compte(utilisateur) + "'");
        }
        espace = Api.nouvelEspace("ines", "Veille des profils");
        Api.ajouterMembre("ines", espace.toString(), "jules", "LECTEUR");
        Api.ajouterMembre("ines", espace.toString(), "oscar", "CONTRIBUTEUR");

        projet = projects.create(espace, "paie-app", null, null);
        inventories.importSbom(projet, Fixtures.cyclonedx("1.6", Instant.now().minus(2, ChronoUnit.DAYS).toString(),
                java.util.Collections.singletonList(new String[] {"c", LIB + "@1.2.0"}), List.of("c"))
                .getBytes(StandardCharsets.UTF_8), "ci");
        Fixtures.stubOsv(AVIS, "2026-11-10T00:00:00Z",
                Fixtures.osv(AVIS, "2026-11-10T00:00:00Z", "Maven", "org.exemple:veille", LIB, "0", "1.3.0"));
        synchronizer.synchronize("OSV");
        passageCorrelation.executer();

        UUID oscar = Api.compte("oscar");
        reg.domaine(espace, "paie", "Paie", Api.compte("ines"));
        reg.expert(espace, "paie", oscar);
        ficheValidee = reg.fiche(reg.texte(VALIDEE, "Décret relatif à la paie", LocalDate.of(2026, 11, 2), LocalDate.of(2027, 1, 1)),
                espace, "paie", "VALIDEE", "Résumé relu par l'expert.", oscar);
        ficheEnAttente = reg.fiche(reg.texte(EN_ATTENTE, "Arrêté relatif à la paie", LocalDate.of(2026, 11, 3), null),
                espace, "paie", "EN_ATTENTE_VALIDATION", "Résumé proposé.", oscar);
    }

    private static void activer(String utilisateur, String... profils) {
        Api.enTantQue(utilisateur).contentType(ContentType.JSON)
                .body(Map.of("profilsActifs", List.of(profils)))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);
    }

    private static JsonPath veilleDuProfil(String utilisateur, String profil) {
        return Api.enTantQue(utilisateur).queryParam("profil", profil).when().get("/api/v1/me/veille").then().statusCode(200)
                .extract().jsonPath();
    }

    private static JsonPath veille(String utilisateur) {
        return Api.enTantQue(utilisateur).when().get("/api/v1/me/veille").then().statusCode(200).extract().jsonPath();
    }

    private static List<String> identifiants(JsonPath veille) {
        return veille.getList("items.identifiant");
    }

    /**
     * PRF-02 : un utilisateur developpeur + expert-metier reçoit l'union des deux veilles, chaque élément une
     * seule fois, avec les rubriques du profil dont il relève et ses mentions obligatoires.
     */
    @Test
    void prf02UnionDesDeuxProfilsSansDoublon() {
        activer("jules", "developpeur", "expert-metier");

        JsonPath veille = veille("jules");
        assertEquals(List.of("developpeur", "expert-metier"), veille.getList("profilsActifs"));
        List<String> ids = identifiants(veille);
        assertEquals(new HashSet<>(ids).size(), ids.size(), "aucun doublon : " + ids);
        assertEquals(List.of(VALIDEE, AVIS), ids, "du plus récent au plus ancien : fiche publiée le 2026-11-02, avis"
                + " publié le 2026-01-01 ; la fiche en attente n'est pas restituée");

        assertTrue(identifiants(veille).containsAll(List.of(VALIDEE, AVIS)), veille.prettify());
        String avis = "items.find { it.identifiant == '" + AVIS + "' }.";
        assertEquals("AVIS_SECURITE", veille.getString(avis + "type"));
        assertEquals(List.of("developpeur"), veille.getList(avis + "profils"));
        assertEquals(List.of("securite"), veille.getList(avis + "rubriques.identifiant"));
        assertEquals(List.of(projet.toString()), veille.getList(avis + "projets.projetId"));
        assertTrue(veille.getList(avis + "gardeFous", String.class).stream().anyMatch(gardeFou -> gardeFou.contains("impact")));

        String fiche = "items.find { it.identifiant == '" + VALIDEE + "' }.";
        assertEquals("FICHE_REGLEMENTAIRE", veille.getString(fiche + "type"));
        assertEquals(List.of("expert-metier"), veille.getList(fiche + "profils"));
        assertEquals(List.of("reglementation"), veille.getList(fiche + "rubriques.identifiant"));
        // ARCH-0023 et Licence Ouverte : mention de paternité de la source ; résumé relu, sans mention IA.
        assertTrue(veille.getString(fiche + "mentionSource").startsWith(FicheAnalyse.SOURCE), veille.prettify());
        assertNull(veille.getString(fiche + "mentionIa"), veille.prettify());
        assertEquals("Réglementation", veille.getString(fiche + "rubriques[0].libelle"));
        assertEquals(FicheAnalyse.MENTION_VALIDEE, veille.getString(fiche + "mentionValidation"));
        assertEquals("2027-01-01", veille.getString(fiche + "dateEffet"));
        assertTrue(veille.getString(fiche + "lien").startsWith("http"));
        assertTrue(veille.getList(fiche + "gardeFous", String.class).stream().anyMatch(gardeFou -> gardeFou.contains("avis juridique")));
    }

    /**
     * SUJ-10-S1 : un avis que retiennent deux sujets suivis, et le profil developpeur, apparaît une seule fois, avec ses
     * deux sujets pour motifs ; l'élément d'un profil seul n'a aucun motif.
     */
    @Test
    void suj10S1UneSeulePublicationPourDeuxSujets() {
        activer("jules", "developpeur", "expert-metier");
        for (String sujet : List.of("quarkus", "postgresql")) {
            Api.enTantQue("jules").contentType(ContentType.JSON).body("{\"scope\":\"PERSONAL\",\"filters\":"
                    + "[{\"type\":\"SUJET\",\"value\":\"" + sujet + "\"}],\"channel\":\"in_app\",\"frequency\":\"daily\","
                    + "\"mandatory\":false}").when().post("/api/v1/subscriptions").then().statusCode(201);
        }
        try (Substitution fiches = Substitution.remplacer(signauxAbonnements, "sujets", CataloguesDeTest.avec(
                CataloguesDeTest.fiche("quarkus", CataloguesDeTest.criteres(null, List.of(LIB), null, null), null),
                CataloguesDeTest.fiche("postgresql", CataloguesDeTest.criteres(null, List.of(LIB), null, null), null)))) {
            JsonPath veille = veille("jules");

            assertEquals(List.of(VALIDEE, AVIS), identifiants(veille), "l'avis n'apparaît qu'une fois");
            String avis = "items.find { it.identifiant == '" + AVIS + "' }.";
            assertEquals(List.of("SUJET", "SUJET"), veille.getList(avis + "motifs.type"));
            assertEquals(List.of("quarkus", "postgresql"), veille.getList(avis + "motifs.id"));
            assertEquals(List.of("developpeur"), veille.getList(avis + "profils"), "le profil le range aussi");
            assertEquals(List.of(), veille.getList("items.find { it.identifiant == '" + VALIDEE + "' }.motifs"));
        }
    }

    /** Le sommaire suit les profils actifs puis leurs manifestes, fiches validées et avis comptés, rubriques vides comprises. */
    @Test
    void leSommaireDonneChaqueRubriqueDesProfilsActifs() {
        activer("jules", "developpeur", "expert-metier");

        JsonPath veille = veille("jules");

        assertEquals(List.of("securite", "versions", "fins-de-support", "reglementation", "normes-declaratives"),
                veille.getList("sommaire.identifiant"));
        assertEquals(List.of(1, 0, 0, 1, 0), veille.getList("sommaire.nombre", Integer.class));
    }

    /** PRF-02-S2 : avec le seul profil developpeur, la fiche qui ne relève que d'expert-metier n'est pas restituée. */
    @Test
    void prf02S2ElementDUnProfilInactif() {
        activer("jules", "developpeur");
        assertEquals(List.of(AVIS), identifiants(veille("jules")));

        activer("jules", "expert-metier");
        assertEquals(List.of(VALIDEE), identifiants(veille("jules")));
    }

    /**
     * PRF-06-S1 : une fiche non validée n'est restituée ni dans la veille ni par le serveur MCP, à un
     * développeur comme à l'expert du domaine, qui la voit pourtant dans la file de relecture.
     */
    @Test
    void prf06S1FicheNonValideeNiVeilleNiMcp() {
        activer("jules", "developpeur", "expert-metier");
        activer("oscar", "developpeur", "expert-metier");
        assertEquals(1, Api.enTantQue("oscar").queryParam("etat", "EN_ATTENTE_VALIDATION")
                .when().get("/api/v1/reglementaire/fiches").then().statusCode(200)
                .extract().jsonPath().getList("$").size(), "l'expert voit la fiche en attente dans la file de relecture");

        for (String utilisateur : List.of("jules", "oscar")) {
            assertFalse(identifiants(veille(utilisateur)).contains(EN_ATTENTE), utilisateur + " : veille");
            ExtractableResponse<Response> mcp = Mcp.appeler(utilisateur, "get_regulatory_changes", Map.of());
            assertEquals(Boolean.FALSE, mcp.path("result.isError"), mcp.asString());
            assertFalse(mcp.asString().contains(EN_ATTENTE), utilisateur + " : MCP");
            assertTrue(mcp.asString().contains(VALIDEE), utilisateur + " : MCP");
        }
    }

    /**
     * ARCH-0023 : une fiche validée dont le résumé vient encore du modèle porte la mention « produit par l'IA »
     * dans la veille ; un avis de sécurité, sans résumé, n'en porte pas.
     */
    @Test
    void ficheValideeAuResumeIaPorteLaMentionIa() {
        reg.origineResume(ficheValidee, "IA");
        activer("jules", "developpeur", "expert-metier");

        JsonPath veille = veille("jules");
        String fiche = "items.find { it.identifiant == '" + VALIDEE + "' }.";
        assertEquals(ReponseIa.MENTION, veille.getString(fiche + "mentionIa"), veille.prettify());
        assertTrue(veille.getString(fiche + "mentionSource").startsWith(FicheAnalyse.SOURCE), veille.prettify());
        String avis = "items.find { it.identifiant == '" + AVIS + "' }.";
        assertNull(veille.getString(avis + "mentionIa"), veille.prettify());
        assertNull(veille.getString(avis + "mentionSource"), veille.prettify());
    }

    /**
     * PRF-06-S2 : validée par l'expert référent, la fiche est restituée avec la mention de sa validation, dans
     * la veille d'un utilisateur dont un profil actif couvre ce domaine et par le serveur MCP.
     */
    @Test
    void prf06S2FicheValidee() {
        Api.enTantQue("oscar").when().post("/api/v1/reglementaire/fiches/" + ficheEnAttente + "/validation")
                .then().statusCode(200);
        activer("jules", "expert-metier");

        JsonPath veille = veille("jules");
        String fiche = "items.find { it.identifiant == '" + EN_ATTENTE + "' }.";
        assertEquals(FicheAnalyse.MENTION_VALIDEE, veille.getString(fiche + "mentionValidation"));
        assertEquals(List.of("reglementation"), veille.getList(fiche + "rubriques.identifiant"));

        ExtractableResponse<Response> mcp = Mcp.appeler("jules", "get_regulatory_changes", Map.of());
        List<Map<String, Object>> fiches = mcp.path("result.structuredContent.fiches");
        Map<String, Object> validee = fiches.stream().filter(candidate -> EN_ATTENTE.equals(candidate.get("referenceOfficielle")))
                .findFirst().orElseThrow(() -> new AssertionError(mcp.asString()));
        assertEquals(FicheAnalyse.MENTION_VALIDEE, validee.get("mentionValidation"));

        activer("jules", "developpeur");
        assertFalse(identifiants(veille("jules")).contains(EN_ATTENTE), "PRF-02-S2 : profil inactif");
    }

    /** Contrat MCP : le schéma de sortie de get_regulatory_changes publie la mention de validation. */
    @Test
    void contratMcpMentionDeValidation() {
        List<Map<String, Object>> outils = Mcp.lister("jules").path("result.tools");
        Map<String, Object> outil = outils.stream().filter(candidat -> "get_regulatory_changes".equals(candidat.get("name")))
                .findFirst().orElseThrow();
        assertTrue(String.valueOf(outil.get("outputSchema")).contains("mentionValidation"), String.valueOf(outil));
    }

    // ------------------------------------------------------------------ échéances des produits des sujets (PRF-15)

    private static LocalDate jour(int decalage) {
        return LocalDate.now().plusDays(decalage);
    }

    /** Publie les cycles du produit chez le simulateur d'endoflife.date puis les synchronise. */
    private void synchroniser(String produit, Cycle... cycles) {
        RadarFixtures.publier(produit, RadarFixtures.reponse(produit, cycles));
        cyclesDeVie.synchroniser(List.of(produit), Instant.now());
    }

    private static Cycle cycle(String nom, LocalDate sortie, LocalDate finSupport, String derniere, LocalDate derniereLe) {
        return new Cycle(nom, sortie, finSupport, false, derniere, derniereLe);
    }

    /** Catalogue de test dont chaque sujet désigne les produits donnés, aux identifiants des sujets réels. */
    private static io.argos.catalog.sujet.CatalogueSujets sujets(Map<String, List<String>> produitsParSujet) {
        return CataloguesDeTest.avec(produitsParSujet.entrySet().stream().map(entree -> CataloguesDeTest.fiche(entree.getKey(),
                CataloguesDeTest.criteres(null, null, null, entree.getValue()), null)).toArray(
                io.argos.catalog.sujet.FicheSujet[]::new));
    }

    private static String suivre(String utilisateur, String sujet) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON).body("{\"scope\":\"PERSONAL\",\"filters\":"
                + "[{\"type\":\"SUJET\",\"value\":\"" + sujet + "\"}],\"channel\":\"in_app\",\"frequency\":\"daily\","
                + "\"mandatory\":false}").when().post("/api/v1/subscriptions").then().statusCode(201).extract().path("id");
    }

    private static List<Map<String, Object>> echeances(JsonPath veille) {
        return veille.getList("items.findAll { it.type == 'ECHEANCE_PRODUIT' }");
    }

    private static String echeance(String produit, String nature) {
        return "items.find { it.type == 'ECHEANCE_PRODUIT' && it.echeance.produit == '" + produit
                + "' && it.echeance.nature == '" + nature + "' }.";
    }

    /**
     * PRF-15-S1 : une fin de support d'un produit d'un sujet suivi, dans la fenêtre, figure dans la rubrique « Fins de
     * support », avec la source endoflife.date, le produit et le sujet ; une échéance hors de la fenêtre n'est pas
     * restituée ; le sommaire compte la rubrique.
     */
    @Test
    void prf15S1FinDeSupportDUnProduitSuivi() {
        synchroniser("python-sujet", cycle("3.9", jour(-700), jour(12), null, null),
                cycle("2.7", jour(-4000), jour(-3000), null, null), cycle("4.0", jour(500), jour(900), null, null));
        activer("jules", "developpeur");
        suivre("jules", "python");
        try (Substitution catalogue = Substitution.remplacer(echeancesDesSujets, "sujets",
                sujets(Map.of("python", List.of("python-sujet"))))) {
            JsonPath veille = veille("jules");

            assertEquals(1, echeances(veille).size(), "la sortie et la fin de support hors fenêtre ne sont pas restituées : "
                    + veille.prettify());
            String fin = echeance("python-sujet", "FIN_DE_SUPPORT");
            assertEquals("endoflife.date", veille.getString(fin + "source"));
            assertEquals("3.9", veille.getString(fin + "echeance.version"));
            assertEquals(jour(12).toString(), veille.getString(fin + "dateEffet"));
            assertEquals(List.of("fins-de-support"), veille.getList(fin + "rubriques.identifiant"));
            assertEquals(List.of("developpeur"), veille.getList(fin + "profils"));
            assertEquals(List.of("SUJET"), veille.getList(fin + "motifs.type"));
            assertEquals(List.of("python"), veille.getList(fin + "motifs.id"));
            assertEquals(List.of(0, 1), veille.getList("sommaire.findAll { it.identifiant in ['versions', 'fins-de-support'] }"
                    + ".nombre", Integer.class));
        }
    }

    /** PRF-15-S2 : aucune échéance d'un produit que ni l'utilisateur ni son équipe ne suit. */
    @Test
    void prf15S2ProduitNonSuivi() {
        synchroniser("python-sujet", cycle("3.9", jour(-700), jour(12), null, null));
        synchroniser("node-sujet", cycle("18", jour(-700), jour(8), null, null));
        activer("jules", "developpeur");
        suivre("jules", "python");
        try (Substitution catalogue = Substitution.remplacer(echeancesDesSujets, "sujets",
                sujets(Map.of("python", List.of("python-sujet"), "node-js", List.of("node-sujet"))))) {
            JsonPath veille = veille("jules");

            assertEquals(List.of("python-sujet"), echeances(veille).stream()
                    .map(element -> ((Map<?, ?>) element.get("echeance")).get("produit")).toList(), veille.prettify());
        }
    }

    /**
     * PRF-15-S3 : la dernière synchronisation du produit a échoué ; ses échéances connues restent restituées et son état
     * de fraîcheur, avec celui des autres produits suivis, est consultable.
     */
    @Test
    void prf15S3SynchronisationEnEchec() {
        synchroniser("python-sujet", cycle("3.9", jour(-700), jour(12), null, null));
        synchroniser("postgres-sujet", cycle("16", jour(-300), jour(300), null, null));
        io.argos.testsupport.StubServer.programmer("/endoflife/api/v1/products/python-sujet",
                io.argos.testsupport.StubServer.Stub.status(503));
        cyclesDeVie.synchroniser(List.of("python-sujet"), Instant.now());
        activer("jules", "developpeur");
        suivre("jules", "python");
        suivre("jules", "postgresql");
        try (Substitution catalogue = Substitution.remplacer(echeancesDesSujets, "sujets",
                sujets(Map.of("python", List.of("python-sujet"), "postgresql", List.of("postgres-sujet"))))) {
            JsonPath veille = veille("jules");

            assertEquals(1, echeances(veille).size(), "échéance connue conservée : " + veille.prettify());
            assertEquals(List.of("postgres-sujet", "python-sujet"), veille.getList("calendrier.produit"));
            assertEquals(List.of("A_JOUR", "EN_ERREUR"), veille.getList("calendrier.etat"));
            assertEquals("réponse HTTP 503", veille.getString("calendrier.find { it.produit == 'python-sujet' }.derniereErreur"));
        }
    }

    /**
     * PRF-15-S3 : un produit d'un sujet suivi que la synchronisation n'a jamais enregistré (fiche récente) n'a pas de ligne
     * de calendrier ; son état est restitué explicitement, avec celui des produits connus, sans échéance.
     */
    @Test
    void prf15S3ProduitJamaisSynchronise() {
        synchroniser("python-sujet", cycle("3.9", jour(-700), jour(12), null, null));
        activer("jules", "developpeur");
        suivre("jules", "python");
        suivre("jules", "postgresql");
        try (Substitution catalogue = Substitution.remplacer(echeancesDesSujets, "sujets",
                sujets(Map.of("python", List.of("python-sujet"), "postgresql", List.of("produit-recent"))))) {
            JsonPath veille = veille("jules");

            assertEquals(List.of("produit-recent", "python-sujet"), veille.getList("calendrier.produit"), veille.prettify());
            assertEquals(List.of("JAMAIS_SYNCHRONISE", "A_JOUR"), veille.getList("calendrier.etat"));
            assertNull(veille.getString("calendrier.find { it.produit == 'produit-recent' }.dernierSucces"));
            assertNull(veille.getString("calendrier.find { it.produit == 'produit-recent' }.derniereErreur"));
            assertEquals(1, echeances(veille).size(), "seul le produit connu a une échéance");
        }
    }

    /**
     * PRF-15-S4 : le correctif d'un produit d'un sujet que l'équipe suit par un abonnement d'équipe actif figure dans la
     * rubrique « Versions », avec sa source, son produit et le sujet qui l'a retenu.
     */
    @Test
    void prf15S4CorrectifDUnSujetSuiviParLEquipe() {
        synchroniser("postgres-sujet", cycle("16", jour(-300), jour(300), "16.4", jour(-6)));
        activer("jules", "developpeur");
        Api.enTantQue("ines").contentType(ContentType.JSON).body("{\"scope\":\"TEAM\",\"teamWorkspaceId\":\""
                + espace + "\",\"filters\":[{\"type\":\"SUJET\",\"value\":\"postgresql\"}],"
                + "\"channel\":\"in_app\",\"frequency\":\"daily\",\"mandatory\":false}")
                .when().post("/api/v1/subscriptions").then().statusCode(201);
        try (Substitution catalogue = Substitution.remplacer(echeancesDesSujets, "sujets",
                sujets(Map.of("postgresql", List.of("postgres-sujet"))))) {
            JsonPath veille = veille("jules");

            String correctif = echeance("postgres-sujet", "CORRECTIF");
            assertEquals("16.4", veille.getString(correctif + "echeance.version"));
            assertEquals("endoflife.date", veille.getString(correctif + "source"));
            assertEquals(List.of("versions"), veille.getList(correctif + "rubriques.identifiant"));
            assertEquals(List.of("postgresql"), veille.getList(correctif + "motifs.id"));
            assertEquals(List.of(), veille.getList(correctif + "abonnements"), "aucun abonnement personnel");

            activer("jules", "developpeur", "culture");
            assertEquals(1, echeances(veilleDuProfil("jules", "developpeur")).size());
            JsonPath culture = veilleDuProfil("jules", "culture");
            assertEquals(List.of(), culture.getList("items"), "PRF-02-S7 : l'échéance ne paraît qu'avec le profil qui la range");
            assertEquals(0, culture.getInt("total"));
            assertEquals(List.of(), culture.getList("calendrier"));

            activer("jules", "culture");
            assertEquals(List.of("postgres-sujet"), veille("jules").getList("calendrier.produit"),
                    "sans profil demandé, l'union garde les sujets de l'équipe");
        }
    }

    /**
     * SUJ-11-S1 : un sujet qui regroupe deux distributions : la fin de support d'une seule est restituée avec le nom de
     * sa distribution, aucune pour l'autre ; l'échéance n'est rattachée qu'aux sujets dont la fiche contient le produit.
     */
    @Test
    void suj11S1FinDeSupportDUneDistribution() {
        synchroniser("distribution-a", cycle("17", jour(-900), jour(-900), null, null));
        synchroniser("distribution-b", cycle("8", jour(-2000), jour(9), null, null));
        activer("jules", "developpeur");
        suivre("jules", "openjdk");
        suivre("jules", "kotlin");
        try (Substitution catalogue = Substitution.remplacer(echeancesDesSujets, "sujets",
                sujets(Map.of("openjdk", List.of("distribution-a", "distribution-b"), "kotlin", List.of("kotlin-sujet"))))) {
            JsonPath veille = veille("jules");

            assertEquals(1, echeances(veille).size(), veille.prettify());
            String fin = echeance("distribution-b", "FIN_DE_SUPPORT");
            assertEquals("distribution-b", veille.getString(fin + "echeance.produit"));
            assertEquals(List.of("openjdk"), veille.getList(fin + "motifs.id"), "pas le sujet kotlin");
        }
    }

    /**
     * SUJ-10-S1 : deux sujets suivis qui désignent le même produit (comme {@code java} et {@code openjdk} pour
     * {@code openjdk-builds-from-oracle}) en restituent l'échéance une seule fois, avec les deux sujets pour motifs et
     * les deux abonnements qui l'ont retenue.
     */
    @Test
    void suj10S1UneSeuleEcheancePourDeuxSujets() {
        synchroniser("produit-partage", cycle("25", jour(-180), jour(10), null, null));
        activer("jules", "developpeur");
        String abonnementJava = suivre("jules", "java");
        String abonnementOpenjdk = suivre("jules", "openjdk");
        try (Substitution catalogue = Substitution.remplacer(echeancesDesSujets, "sujets",
                sujets(Map.of("java", List.of("produit-partage"), "openjdk", List.of("produit-partage", "autre-produit"))))) {
            JsonPath veille = veille("jules");

            assertEquals(1, echeances(veille).size(), veille.prettify());
            String fin = echeance("produit-partage", "FIN_DE_SUPPORT");
            assertEquals(Set.of("java", "openjdk"), Set.copyOf(veille.getList(fin + "motifs.id")));
            assertEquals(2, veille.getList(fin + "motifs").size(), "un motif par sujet, sans doublon");
            assertEquals(Set.of(abonnementJava, abonnementOpenjdk), Set.copyOf(veille.getList(fin + "abonnements")));
        }
    }

    /** Sans compte authentifié, la veille est refusée. */
    @Test
    void veilleSansJeton() {
        io.restassured.RestAssured.given().when().get("/api/v1/me/veille").then().statusCode(401);
    }
}
