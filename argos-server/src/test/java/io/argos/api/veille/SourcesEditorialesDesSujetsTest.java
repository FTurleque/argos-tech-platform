package io.argos.api.veille;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.api.SynchronisationSourcesEditoriales;
import io.argos.catalog.sujet.CatalogueSujets;
import io.argos.catalog.sujet.CataloguesDeTest;
import io.argos.catalog.sujet.CriteresSujet;
import io.argos.catalog.sujet.SourceEditoriale;
import io.argos.commun.ContexteBase;
import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;
import io.argos.signal.web.CollecteWeb;
import io.argos.signal.web.SourcesDuCatalogue;
import io.argos.testsupport.Api;
import io.argos.testsupport.JeuRecherche;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.path.json.JsonPath;

/**
 * Sources éditoriales des sujets (SUJ-12, ADR-0050, migration V55) : une source du catalogue est collectée une fois pour
 * l'instance et ses articles ne sont lus, dans « Actualités », que des comptes qu'un abonnement actif fait suivre l'un de
 * ses sujets ; les sources d'espace et personnelles gardent leur cloisonnement.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class SourcesEditorialesDesSujetsTest {

    private static final String ACTUALITES = "/api/v1/me/actualites";
    private static final String CLE = "flux-du-sujet";
    private static final String LIBELLE = "Flux du sujet — éditeur de test, CC BY 4.0";
    private static final String CHEMIN_FLUX = "/catalogue/python.xml";
    /** Adresse du catalogue de test : le validateur exige https ; aucune collecte n'a lieu dans ces scénarios. */
    private static final String ADRESSE_DECLAREE = "https://flux.test/feed.xml";
    private static final Instant JOUR = Instant.parse("2026-12-10T10:00:00Z");

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuRecherche jeu;

    @Inject
    SourcesDuCatalogue sourcesDuCatalogue;

    @Inject
    SynchronisationSourcesEditoriales synchronisation;

    @Inject
    CollecteWeb collecte;

    @Inject
    Clock horloge;

    @Inject
    ContexteBase base;

    private UUID espaceA;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        espaceA = Api.nouvelEspace("ines", "Espace A des sources éditoriales");
        Api.ajouterMembre("ines", espaceA.toString(), "jules", "LECTEUR");
        Api.nouvelEspace("hugo", "Espace B des sources éditoriales");
    }

    private UUID synchroniser(String... sujets) {
        sourcesDuCatalogue.synchroniser(List.of(new SourcesDuCatalogue.Declaration(CLE, LIBELLE,
                StubServer.base() + CHEMIN_FLUX, List.of(sujets))));
        return baseDeTest.uuid("SELECT id FROM source_web WHERE cle_catalogue = ?", CLE);
    }

    private static void suivre(String utilisateur, String sujet) {
        Api.enTantQue(utilisateur).when().post("/api/v1/sujets/" + sujet + "/suivi").then().statusCode(201);
    }

    private static JsonPath actualites(String utilisateur) {
        return Api.enTantQue(utilisateur).when().get(ACTUALITES).then().statusCode(200).extract().jsonPath();
    }

    private static List<String> titres(String utilisateur) {
        return actualites(utilisateur).getList("items.titre");
    }

    private String abonnementEquipe(String sujet, boolean obligatoire) {
        return Api.enTantQue("ines").contentType(ContentType.JSON).body(Map.of("scope", "TEAM", "teamWorkspaceId", espaceA,
                "filters", List.of(Map.of("type", "SUJET", "value", sujet)), "channel", "in_app", "frequency", "daily",
                "mandatory", obligatoire)).when().post("/api/v1/subscriptions").then().statusCode(201).extract().path("id");
    }

    /** SUJ-12-S1 : l'article de la source éditoriale d'un sujet suivi paraît dans « Actualités », cité avec sa licence. */
    @Test
    void suj12S1ArticleDUnSujetSuivi() {
        UUID source = synchroniser("python");
        jeu.actualite(source, "Python 3.15 publié", "Notes de version", "https://blog.python.org/p", JOUR);
        suivre("jules", "python");

        JsonPath page = actualites("jules");
        assertEquals(List.of("Python 3.15 publié"), page.getList("items.titre"));
        assertEquals(1, page.getInt("total"));
        assertEquals(List.of(LIBELLE), page.getList("items[0].sources.libelle"));
        assertEquals(List.of("CATALOGUE"), page.getList("items[0].sources.portee"));
        List<String> veille = Api.enTantQue("jules").when().get("/api/v1/me/veille").then().statusCode(200).extract()
                .jsonPath().getList("items.titre");
        assertFalse(veille.contains("Python 3.15 publié"), "PRF-21 : un article ne paraît pas dans « Ma veille »");
    }

    /** WEB-11, PRF-13 : l'article d'un sujet suivi relève du thème de son sujet, proposé par le menu et par le filtre. */
    @Test
    void articleDUnSujetSuiviRangeSousLeThemeDuSujet() {
        jeu.actualite(synchroniser("python"), "Python 3.15 publié", "Notes de version", null, JOUR);
        suivre("jules", "python");

        JsonPath themes = Api.enTantQue("jules").when().get("/api/v1/me/actualites/themes").then().statusCode(200)
                .extract().jsonPath();
        assertEquals(List.of("Python"), themes.getList("theme"));
        assertEquals(List.of(1), themes.getList("total"));
        assertEquals(List.of("Python 3.15 publié"), Api.enTantQue("jules").queryParam("theme", "Python").when()
                .get(ACTUALITES).then().statusCode(200).extract().jsonPath().getList("items.titre"));
    }

    /** SUJ-12-S2 : un compte qui ne suit pas le sujet ne lit ni l'article ni sa source. */
    @Test
    void suj12S2SujetNonSuivi() {
        UUID source = synchroniser("python");
        jeu.actualite(source, "Python 3.15 publié", "Notes de version", null, JOUR);
        suivre("jules", "kotlin");

        assertEquals(List.of(), titres("jules"));
        assertEquals(0, actualites("hugo").getInt("total"));
        assertEquals(List.of(), Api.enTantQue("hugo").when().get("/api/v1/me/actualites/themes").then().statusCode(200)
                .extract().jsonPath().getList("$"), "aucun thème pour un sujet non suivi");
        assertEquals(0, compterSousArgosApp("hugo", "SELECT count(*) FROM source_web WHERE portee = 'CATALOGUE'"));
    }

    private static JsonPath actualitesDuProfil(String profil, String chemin) {
        return Api.enTantQue("jules").queryParam("profil", profil).when().get(chemin).then().statusCode(200).extract().jsonPath();
    }

    /**
     * PRF-02-S5, PRF-02-S7 : la source d'un sujet paraît avec le profil de l'abonnement, celle d'un sujet suivi par l'équipe avec
     * chaque profil (Q-2) ; une source d'espace n'est rattachée à aucun profil et paraît avec chacun. Le thème du sujet
     * (WEB-11) comme « Sans thème » ne paraissent qu'avec le profil qui en a un article.
     */
    @Test
    void prf02S5ActualitesDuProfilDemande() {
        UUID sourceDuSujet = synchroniser("python");
        jeu.actualite(sourceDuSujet, "Python 3.15 publié", "Notes de version", null, JOUR);
        UUID sourceA = jeu.sourceEspace(espaceA, Api.compte("ines"));
        baseDeTest.exec("UPDATE source_web SET theme = 'Interne' WHERE id = ?", sourceA);
        jeu.actualite(sourceA, "Note interne de l'espace A", "texte", null, JOUR.minusSeconds(60));
        suivre("jules", "python");
        Api.enTantQue("jules").contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of("developpeur", "culture")))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);

        JsonPath developpeur = actualitesDuProfil("developpeur", ACTUALITES);
        assertEquals(List.of("Python 3.15 publié", "Note interne de l'espace A"), developpeur.getList("items.titre"));
        assertEquals(2, developpeur.getInt("total"));
        JsonPath culture = actualitesDuProfil("culture", ACTUALITES);
        assertEquals(List.of("Note interne de l'espace A"), culture.getList("items.titre"));
        assertEquals(1, culture.getInt("total"));
        assertEquals(List.of("Interne", "Python"), actualitesDuProfil("developpeur", ACTUALITES + "/themes").getList("theme"));
        assertEquals(0, actualitesDuProfil("culture", ACTUALITES + "?theme=Python").getInt("total"));
        baseDeTest.exec("UPDATE source_web SET theme = NULL WHERE id = ?", sourceDuSujet);
        assertEquals(List.of("Interne", "Sans thème"), actualitesDuProfil("developpeur", ACTUALITES + "/themes").getList("theme"));
        assertEquals(List.of("Interne", "Cinéma et séries"),
                actualitesDuProfil("culture", ACTUALITES + "/themes").getList("theme"));
        assertEquals(0, actualitesDuProfil("culture", ACTUALITES + "?theme=Sans thème").getInt("total"));
        assertEquals(1, actualitesDuProfil("culture", ACTUALITES + "?theme=Interne").getInt("total"));
        assertEquals(2, actualites("jules").getInt("total"), "sans profil demandé : l'union");

        abonnementEquipe("python", false);
        assertEquals(2, actualitesDuProfil("culture", ACTUALITES).getInt("total"), "le socle d'équipe paraît avec chaque profil");
    }

    /** SUJ-12-S3 : un abonnement d'équipe au sujet ouvre l'article aux membres, sauf à celui qui le quitte. */
    @Test
    void suj12S3SuiviParLEquipePuisQuitte() {
        UUID source = synchroniser("python");
        jeu.actualite(source, "Python 3.15 publié", "Notes de version", null, JOUR);
        String facultatif = abonnementEquipe("python", false);

        assertEquals(List.of("Python 3.15 publié"), titres("jules"));
        assertEquals(List.of(), titres("hugo"), "hugo n'est pas membre de l'espace A");
        Api.enTantQue("jules").when().post("/api/v1/subscriptions/" + facultatif + "/leave").then().statusCode(204);
        assertEquals(List.of(), titres("jules"));
        assertEquals(List.of("Python 3.15 publié"), titres("ines"));
    }

    /** SUJ-12-S3 : un abonnement d'équipe obligatoire ou un abonnement suspendu suit la règle des abonnements actifs. */
    @Test
    void suj12S3AbonnementObligatoireEtAbonnementSuspendu() {
        UUID source = synchroniser("python");
        jeu.actualite(source, "Python 3.15 publié", "Notes de version", null, JOUR);
        abonnementEquipe("python", true);
        assertEquals(List.of("Python 3.15 publié"), titres("jules"));

        baseDeTest.exec("DELETE FROM subscription");
        suivre("hugo", "python");
        String abonnement = Api.enTantQue("hugo").when().get("/api/v1/subscriptions").then().statusCode(200).extract()
                .jsonPath().getString("[0].id");
        Api.enTantQue("hugo").when().post("/api/v1/subscriptions/" + abonnement + "/suspension").then().statusCode(200);
        assertEquals(List.of(), titres("hugo"), "un abonnement suspendu ne fait rien suivre");
    }

    /** SUJ-12-S4 : la source éditoriale est lue des deux espaces, la source propre à l'espace A ne l'est que de lui. */
    @Test
    void suj12S4IsolementEntreEspaces() {
        UUID catalogue = synchroniser("python");
        jeu.actualite(catalogue, "Python 3.15 publié", "Notes de version", null, JOUR);
        UUID sourceA = jeu.sourceEspace(espaceA, Api.compte("ines"));
        jeu.actualite(sourceA, "Note interne de l'espace A", "texte", null, JOUR.minusSeconds(60));
        suivre("jules", "python");
        suivre("hugo", "python");

        assertEquals(List.of("Python 3.15 publié", "Note interne de l'espace A"), titres("jules"));
        assertEquals(List.of("Python 3.15 publié"), titres("hugo"));
        assertEquals(0, compterSousArgosApp("hugo", "SELECT count(*) FROM source_web WHERE portee = 'ESPACE'"));
        assertEquals(1, compterSousArgosApp("hugo", "SELECT count(*) FROM actualite"));
        assertEquals(1, compterSousArgosApp("hugo", "SELECT count(*) FROM actualite_source"));
    }

    /** SUJ-12-S4 : un même article reçu par la source éditoriale et par une source d'espace paraît une fois. */
    @Test
    void suj12S4ArticleRecuDansDeuxPerimetresUneFois() {
        UUID catalogue = synchroniser("python");
        UUID sourceA = jeu.sourceEspace(espaceA, Api.compte("ines"));
        jeu.actualiteDEmpreinte(catalogue, "commun", "Python 3.15 publié", "texte", null, JOUR);
        jeu.actualiteDEmpreinte(sourceA, "commun", "Python 3.15 publié", "texte", null, JOUR);
        suivre("jules", "python");
        suivre("hugo", "python");

        JsonPath pageDeJules = actualites("jules");
        assertEquals(1, pageDeJules.getInt("total"));
        assertEquals(2, pageDeJules.getList("items[0].sources").size());
        JsonPath pageDeHugo = actualites("hugo");
        assertEquals(1, pageDeHugo.getInt("total"));
        assertEquals(List.of("CATALOGUE"), pageDeHugo.getList("items[0].sources.portee"), "aucune citation de l'espace A");
    }

    /**
     * SUJ-12-S5 : une source renommée au catalogue, à la même adresse, remplace l'ancienne clé sans heurter l'unicité
     * de l'adresse.
     */
    @Test
    void suj12S5CleRenommeeALaMemeAdresse() {
        synchroniser("python");
        String adresse = StubServer.base() + CHEMIN_FLUX;
        SourcesDuCatalogue.Bilan bilan = sourcesDuCatalogue.synchroniser(List.of(
                new SourcesDuCatalogue.Declaration("flux-renomme", LIBELLE, adresse, List.of("python"))));

        assertEquals(new SourcesDuCatalogue.Bilan(1, 1), bilan);
        assertEquals(List.of("flux-renomme"), baseDeTest.strings("SELECT cle_catalogue FROM source_web"));
    }

    /**
     * Une adresse changée au catalogue remet la source en attente de collecte immédiate, sans état d'erreur ; une
     * adresse inchangée garde l'état et l'échéance de la source.
     */
    @Test
    void adresseChangeeRemetLaSourceEnAttenteDeCollecte() {
        UUID source = synchroniser("python");
        String enErreur = """
                UPDATE source_web SET etat = 'EN_ERREUR', echecs_consecutifs = 3, derniere_erreur = 'délai dépassé',
                       prochaine_collecte_le = now() + interval '1 day' WHERE id = ?""";
        baseDeTest.exec(enErreur, source);
        synchroniser("python");
        assertEquals("EN_ERREUR 3 délai dépassé true", etatDeCollecte(source));

        sourcesDuCatalogue.synchroniser(List.of(new SourcesDuCatalogue.Declaration(CLE, LIBELLE,
                StubServer.base() + "/catalogue/nouveau.xml", List.of("python"))));
        assertEquals("ACTIVE 0 null false", etatDeCollecte(source));
    }

    /** État, échecs, dernière erreur et échéance future de la source, en une ligne. */
    private String etatDeCollecte(UUID source) {
        return baseDeTest.string("""
                SELECT etat || ' ' || echecs_consecutifs || ' ' || coalesce(derniere_erreur, 'null') || ' '
                       || (prochaine_collecte_le > now()) FROM source_web WHERE id = ?""", source);
    }

    /** Deux sources du catalogue qui échangent leurs adresses d'une version à l'autre sont synchronisées sans erreur. */
    @Test
    void deuxSourcesEchangentLeursAdresses() {
        String premiere = StubServer.base() + "/catalogue/premier.xml";
        String seconde = StubServer.base() + "/catalogue/second.xml";
        sourcesDuCatalogue.synchroniser(List.of(
                new SourcesDuCatalogue.Declaration("flux-a", LIBELLE, premiere, List.of("python")),
                new SourcesDuCatalogue.Declaration("flux-b", LIBELLE, seconde, List.of("kotlin"))));

        assertEquals(new SourcesDuCatalogue.Bilan(2, 0), sourcesDuCatalogue.synchroniser(List.of(
                new SourcesDuCatalogue.Declaration("flux-a", LIBELLE, seconde, List.of("python")),
                new SourcesDuCatalogue.Declaration("flux-b", LIBELLE, premiere, List.of("kotlin")))));
        assertEquals(seconde, baseDeTest.string("SELECT adresse FROM source_web WHERE cle_catalogue = 'flux-a'"));
    }

    /** SUJ-12-S5 : une source dont le sujet change suit le nouveau sujet et garde son identifiant. */
    @Test
    void suj12S5SujetChange() {
        UUID source = synchroniser("python");
        jeu.actualite(source, "Python 3.15 publié", "Notes de version", null, JOUR);
        suivre("jules", "python");
        assertEquals(List.of("Python 3.15 publié"), titres("jules"));

        assertEquals(source, synchroniser("kotlin"), "la source garde son identifiant");
        assertEquals(List.of(), titres("jules"));
    }

    /**
     * SUJ-12-S5 : au démarrage, la synchronisation tient en base la source active que désigne un sujet publié ; une fois
     * la fiche du sujet retirée, la source est supprimée et plus aucun de ses articles n'est lisible.
     */
    @Test
    void suj12S5FicheRetireeAuDemarrage() {
        suivre("jules", "python");
        try (Substitution catalogue = Substitution.remplacer(synchronisation, "catalogue", catalogueDeTest(Set.of()))) {
            assertEquals(new SourcesDuCatalogue.Bilan(1, 0), synchronisation.synchroniser());
        }
        UUID source = baseDeTest.uuid("SELECT id FROM source_web WHERE cle_catalogue = ?", CLE);
        assertEquals("{python}", baseDeTest.string("SELECT sujets::text FROM source_web WHERE id = ?", source));
        jeu.actualite(source, "Python 3.15 publié", "Notes de version", null, JOUR);
        assertEquals(List.of("Python 3.15 publié"), titres("jules"));

        try (Substitution catalogue = Substitution.remplacer(synchronisation, "catalogue",
                catalogueDeTest(Set.of("python")))) {
            assertEquals(new SourcesDuCatalogue.Bilan(0, 1), synchronisation.synchroniser());
        }
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM source_web WHERE portee = 'CATALOGUE'"));
        assertEquals(List.of(), titres("jules"));
    }

    /**
     * Catalogue dont la fiche {@code python} désigne la source {@link #CLE} (adresse déclarée https) ; {@code retires}
     * liste les sujets retirés.
     */
    private static CatalogueSujets catalogueDeTest(Set<String> retires) {
        return CataloguesDeTest.avecSources(List.of(CataloguesDeTest.fiche("python",
                new CriteresSujet(null, null, null, null, List.of(CLE)), null)), retires,
                List.of(new SourceEditoriale(CLE, LIBELLE, ADRESSE_DECLAREE, true)));
    }

    /** SUJ-12-S6 : la source du catalogue n'est ni listée ni gérable par un utilisateur, même abonné. */
    @Test
    void suj12S6SourceReserveeALExploitant() {
        UUID source = synchroniser("python");
        suivre("jules", "python");

        List<String> listees = Api.enTantQue("jules").when().get("/api/v1/veille-web/sources").then().statusCode(200)
                .extract().jsonPath().getList("id");
        assertFalse(listees.contains(source.toString()));
        Api.enTantQue("jules").when().delete("/api/v1/veille-web/sources/" + source).then().statusCode(404);
        Api.enTantQue("jules").contentType(ContentType.JSON).body(Map.of("theme", "Python")).when()
                .patch("/api/v1/veille-web/sources/" + source).then().statusCode(404);
        Api.enTantQue("jules").when().post("/api/v1/veille-web/sources/" + source + "/collectes").then().statusCode(404);
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web WHERE id = ?", source));

        assertThrows(ErreurBase.class, () -> sousArgosApp("jules", """
                INSERT INTO source_web (id, portee, type, adresse, libelle, cle_catalogue, sujets)
                VALUES (gen_random_uuid(), 'CATALOGUE', 'FLUX', 'https://exemple.test/flux', 'Faux', 'faux', '{python}')
                """));
        assertEquals(0, sousArgosApp("jules", "DELETE FROM source_web WHERE id = ?", source));
        assertEquals(0, sousArgosApp("jules", "UPDATE source_web SET theme = 'Python' WHERE id = ?", source));
        assertThrows(ErreurBase.class, () -> sousArgosApp("jules",
                "UPDATE source_web SET sujets = '{kotlin}' WHERE id = ?", source));
        assertEquals("{python}", baseDeTest.string("SELECT sujets::text FROM source_web WHERE id = ?", source));
    }

    /** SUJ-12-S1 : la collecte lit le flux simulé une fois pour l'instance, sans doublon à la collecte suivante. */
    @Test
    void suj12S1CollecteDuFluxPourLInstance() {
        StubServer.programmer(CHEMIN_FLUX, new StubServer.Stub(200, """
                <rss version="2.0"><channel><title>Python Insider</title>
                <item><title>Python 3.15 publié</title><link>https://blog.python.org/p</link>
                <description>&lt;p&gt;Notes &lt;img src="https://exemple.test/i.png"/&gt;de version&lt;/p&gt;</description></item>
                </channel></rss>""", Map.of("Content-Type", "application/rss+xml")));
        UUID source = synchroniser("python");
        suivre("jules", "python");
        suivre("hugo", "python");

        collecte.collecterSourcesEchues(horloge.instant());
        baseDeTest.exec("UPDATE source_web SET prochaine_collecte_le = now() - interval '1 minute' WHERE id = ?", source);
        collecte.collecterSourcesEchues(horloge.instant());

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM actualite WHERE espace_id IS NULL AND proprietaire_id IS NULL"));
        assertEquals("ACTIVE", baseDeTest.string("SELECT etat FROM source_web WHERE id = ?", source));
        assertEquals(List.of("Python 3.15 publié"), titres("jules"));
        assertEquals(List.of("Python 3.15 publié"), titres("hugo"));
        String texte = actualites("jules").getString("items[0].contenu.texte");
        assertFalse(texte.contains("<"), "texte brut, sans balisage ni image : " + texte);
        assertTrue(texte.contains("de version"), texte);
    }

    private long compterSousArgosApp(String utilisateur, String sql) {
        return base.executer(ContexteBase.Contexte.duCompte(Api.compte(utilisateur)),
                connexion -> Jdbc.unique(connexion, sql, Jdbc.sansParametre(), resultat -> resultat.getLong(1)).orElse(0L));
    }

    private int sousArgosApp(String utilisateur, String sql, Object... parametres) {
        return base.executer(ContexteBase.Contexte.duCompte(Api.compte(utilisateur)),
                connexion -> Jdbc.modifier(connexion, sql, Jdbc.parametres(parametres)));
    }
}
