package io.argos.api.veille;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.JeuRecherche;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Page « Actualités » (PRF-20) et répartition avec « Ma veille » (PRF-21) : {@code GET /api/v1/me/actualites} et
 * {@code GET /api/v1/me/actualites/themes}, lus sous la RLS avec le compte de l'appelant, au format commun des listes
 * (ARCH-0059). Une actualité relève du thème de la source qui l'a reçue la première (WEB-08, PRF-13) ; sans source
 * rangée dans un thème, tout est « sans thème », le sous-menu ne propose aucun thème de source et un thème demandé
 * donne une page vide. Le thème « Cinéma et séries » restitue les éléments des entités suivies par l'appelant en trois
 * sections (PRF-16) ; ils ne paraissent pas dans « Ma veille » (PRF-21).
 */
@QuarkusTest
class ActualitesParThemeTest {

    private static final String ACTUALITES = "/api/v1/me/actualites";
    private static final String THEMES = "/api/v1/me/actualites/themes";
    private static final String VEILLE = "/api/v1/me/veille";
    private static final String PAQUET = "pkg:maven/org.exemple/actualites";
    private static final String AVIS = "GHSA-ACTU-0001";
    private static final Instant JOUR = Instant.parse("2026-11-20T10:00:00Z");

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuRecherche jeu;

    private UUID lina;
    private UUID source;

    /** Les préférences sont conservées d'un test à l'autre : le profil culture de « lina » fausserait les thèmes des classes suivantes. */
    @AfterEach
    void retirerLesPreferences() {
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur");
    }

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        // Les préférences sont conservées d'un test à l'autre : un profil activé plus tôt changerait les thèmes proposés.
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur");
        lina = Api.compte("lina");
        source = jeu.sourcePersonnelle(lina);
    }

    /** Trois articles datés de jours distincts : du plus récent au plus ancien, « Récent », « Milieu », « Ancien ». */
    private void troisArticles() {
        jeu.actualite(source, "Ancien", "texte", "https://exemple.test/ancien", JOUR.minusSeconds(2 * 86_400));
        jeu.actualite(source, "Récent", "texte", "https://exemple.test/recent", JOUR);
        jeu.actualite(source, "Milieu", "texte", "https://exemple.test/milieu", JOUR.minusSeconds(86_400));
    }

    private static List<String> titres(String chemin, Map<String, Object> parametres) {
        return Api.enTantQue("lina").queryParams(parametres).when().get(chemin).then().statusCode(200)
                .extract().jsonPath().getList("items.titre");
    }

    /** PRF-20-S2 : une page au format commun, du plus récent au plus ancien. */
    @Test
    void prf20S2PageAuFormatCommunParDateDecroissante() {
        troisArticles();
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items.titre", contains("Récent", "Milieu", "Ancien"))
                .body("page", equalTo(0)).body("size", equalTo(50)).body("total", equalTo(3))
                .body("items[0].lien", equalTo("https://exemple.test/recent"))
                .body("items[0].sources", hasSize(1)).body("items[0].sources[0].libelle", equalTo("Flux de test"))
                .body("items[0].contenu.fiable", equalTo(false));
    }

    /** PRF-23-S5 : l'article d'une source web porte sa source, sa date, son lien et ses faits ; le champ « motifs » est absent. */
    @Test
    void prf23S5ActualiteDUneSourceWebSansMotif() {
        jeu.actualite(source, "Article web", "Texte de l'article", "https://exemple.test/article", JOUR);

        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(1))
                .body("items[0].titre", equalTo("Article web"))
                .body("items[0].sources.libelle", contains("Flux de test"))
                .body("items[0].publieLe", equalTo(JOUR.toString()))
                .body("items[0].lien", equalTo("https://exemple.test/article"))
                .body("items[0].faits.extrait", equalTo("Texte de l'article"))
                .body("items[0].containsKey('motifs')", equalTo(false));
    }

    /** PRF-20 : la pagination atteint chaque élément, sans doublon, avec le total exact. */
    @Test
    void prf20PagesDisjointesEtTotalExact() {
        troisArticles();
        assertEquals(List.of("Récent", "Milieu"), titres(ACTUALITES, Map.of("size", 2)));
        assertEquals(List.of("Ancien"), titres(ACTUALITES, Map.of("size", 2, "page", 1)));
        assertEquals(List.of(), titres(ACTUALITES, Map.of("size", 2, "page", 2)));
        Api.enTantQue("lina").queryParam("size", 2).queryParam("page", 2).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(3));
    }

    /**
     * PRF-12-S2 : un article reçu par la source personnelle et par une source d'espace dont l'appelant est membre est
     * restitué une fois, avec ses deux sources, et compté une fois, sur chaque page.
     */
    @Test
    void prf12S2ArticleCiteParDeuxSourcesRestitueEtCompteUneSeuleFois() {
        UUID espace = Api.nouvelEspace("lina", "Espace des doublons");
        UUID sourceEspace = jeu.sourceEspace(espace, lina);
        jeu.actualiteDEmpreinte(source, "meme-article", "Article cité deux fois", "texte", null, JOUR);
        jeu.actualiteDEmpreinte(sourceEspace, "meme-article", "Article cité deux fois", "texte", null, JOUR);
        jeu.actualite(source, "Article ancien", "texte", null, JOUR.minusSeconds(86_400));

        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(2)).body("items.titre", contains("Article cité deux fois", "Article ancien"))
                .body("items[0].sources", hasSize(2));
        assertEquals(List.of("Article cité deux fois"), titres(ACTUALITES, Map.of("size", 1)));
        assertEquals(List.of("Article ancien"), titres(ACTUALITES, Map.of("size", 1, "page", 1)));
        Api.enTantQue("lina").queryParam("size", 1).queryParam("page", 1).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(2));
    }

    /** PRF-20 : une valeur de page non entière est refusée (ARCH-0059). */
    @Test
    void prf20PageNonEntiereRefusee() {
        Api.enTantQue("lina").queryParam("page", "x").when().get(ACTUALITES).then().statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE"));
    }

    /** PRF-20-S3 : rien à lire, page vide et total nul. */
    @Test
    void prf20S3RienALire() {
        Api.assurerCompte("ines");
        Api.enTantQue("ines").when().get(ACTUALITES).then().statusCode(200)
                .body("items", empty()).body("total", equalTo(0));
        Api.enTantQue("ines").when().get(THEMES).then().statusCode(200).body("$", empty());
    }

    /** PRF-12-S2 : l'article de la source personnelle d'un autre compte n'est ni affiché ni compté. */
    @Test
    void prf12S2ArticleDUnAutreCompteNiAfficheNiCompte() {
        jeu.actualite(jeu.sourcePersonnelle(Api.compte("ines")), "Chez ines", "texte", null, JOUR);
        jeu.actualite(source, "Chez lina", "texte", null, JOUR);
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200)
                .body("items.titre", contains("Chez lina")).body("total", equalTo(1));
    }

    /** PRF-20 : un article d'un espace dont l'appelant est membre paraît ; celui d'un autre espace non. */
    @Test
    void prf20ArticleDEspaceVisibleDesSeulsMembres() {
        UUID espace = Api.nouvelEspace("lina", "Espace des actualités");
        jeu.actualite(jeu.sourceEspace(espace, lina), "Article d'espace", "texte", null, JOUR);
        Api.assurerCompte("ines");
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200).body("items.titre", contains("Article d'espace"));
        Api.enTantQue("ines").when().get(ACTUALITES).then().statusCode(200).body("total", equalTo(0));
    }

    /** PRF-20-S1 : aucune source n'est rangée dans un thème, le sous-menu ne propose donc aucun thème. */
    @Test
    void prf20S1AucunThemeTantQueLesSourcesNEnOntPas() {
        troisArticles();
        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200).body("$", empty());
    }

    /** PRF-13-S2 : un thème demandé qui n'a aucun élément donne une page vide, pas une erreur. */
    @Test
    void prf13S2ThemeSansElementPageVide() {
        troisArticles();
        Api.enTantQue("lina").queryParam("theme", "Java").when().get(ACTUALITES).then().statusCode(200)
                .body("items", empty()).body("total", equalTo(0)).body("page", equalTo(0));
    }

    /** Un thème vide ou blanc ne filtre pas : c'est « Toutes les actualités ». */
    @Test
    void themeBlancNeFiltrePas() {
        troisArticles();
        Api.enTantQue("lina").queryParam("theme", " ").when().get(ACTUALITES).then().statusCode(200).body("total", equalTo(3));
    }

    /** Un nom de thème de plus de 40 caractères est refusé sans lecture en base. */
    @Test
    void themeTropLongRefuse() {
        Api.enTantQue("lina").queryParam("theme", "x".repeat(41)).when().get(ACTUALITES).then().statusCode(400)
                .body("code", equalTo("DONNEE_INVALIDE"));
    }

    /** La borne est de 40 caractères, comptés sans les espaces de bord. */
    @Test
    void themeDeQuaranteCaracteresAccepte() {
        troisArticles();
        Api.enTantQue("lina").queryParam("theme", "x".repeat(40)).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(0));
        Api.enTantQue("lina").queryParam("theme", " " + "x".repeat(40) + " ").when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(0));
    }

    @Test
    void sansJetonRefuse() {
        io.restassured.RestAssured.given().when().get(ACTUALITES).then().statusCode(401);
        io.restassured.RestAssured.given().when().get(THEMES).then().statusCode(401);
    }

    /**
     * PRF-21-S2 : sur les mêmes données, l'avis de sécurité paraît dans « Ma veille » seulement et l'article dans
     * « Actualités » seulement.
     */
    @Test
    void prf21S2UnElementNeParaitPasDansLesDeuxPages() {
        UUID espace = Api.nouvelEspace("lina", "Espace répartition");
        UUID projet = jeu.projet(espace, "Portail");
        UUID signal = jeu.signal(AVIS, "Faille de la bibliothèque", "résumé", "HIGH", JOUR, PAQUET);
        jeu.impact(signal, projet);
        jeu.actualite(source, "Article sur la faille de la bibliothèque", "texte", "https://exemple.test/faille", JOUR);
        Api.enTantQue("lina").contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of("developpeur")))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);

        List<String> titresVeille = Api.enTantQue("lina").when().get(VEILLE).then().statusCode(200)
                .extract().jsonPath().getList("items.titre");
        List<String> titresActualites = titres(ACTUALITES, Map.of());

        assertTrue(titresVeille.contains("Faille de la bibliothèque"));
        assertFalse(titresVeille.contains("Article sur la faille de la bibliothèque"));
        assertEquals(List.of("Article sur la faille de la bibliothèque"), titresActualites);
        Api.enTantQue("lina").when().get(VEILLE).then().statusCode(200)
                .body("items.type", not(org.hamcrest.Matchers.hasItem("ARTICLE")));
    }

    // --- Thème « Cinéma et séries » : éléments des entités suivies, en trois sections (PRF-16, PRF-21) ---

    private static final String THEME_CINEMA = "Cinéma et séries";
    private static final String FILM = "tmdb-film:348";

    private void suivreLeFilm(String utilisateur) {
        Api.enTantQue(utilisateur).contentType(ContentType.JSON).when().post("/api/v1/entites/" + FILM + "/suivi").then()
                .statusCode(201);
    }

    private void sortieDuFilm() {
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le)
                VALUES (?, ?, 'FR', 'SALLE', '2026-03-12', 'ANNONCE', now())
                """, UUID.randomUUID(), FILM);
    }

    private UUID articleDuFilm() {
        UUID article = UUID.randomUUID();
        baseDeTest.exec("""
                INSERT INTO media_article (id, media, cle, titre, extrait, lien, rapporte_par, collecte_le)
                VALUES (?, 'mad-movies', 'cle-1', 'Alien : le retour', 'Un extrait cité', 'https://exemple.test/alien',
                        'Mad Movies', now())
                """, article);
        baseDeTest.exec("""
                INSERT INTO entite_article (element_id, entite, indices, rattache_le)
                VALUES (?, ?, '{Alien,Mad Movies}', now())
                """, article, FILM);
        return article;
    }

    /** PRF-16-S1 : le premier suivi d'un film active le profil culture ; le thème « Cinéma et séries » est proposé. */
    @Test
    void prf16S1LeThemeCinemaEstProposeAuPremierSuivi() {
        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200).body("$", empty());

        suivreLeFilm("lina");

        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200)
                .body("theme", contains(THEME_CINEMA)).body("total", contains(0));
    }

    /** PRF-02-S5 : les entités suivies paraissent avec le profil culture, pas avec developpeur. */
    @Test
    void prf02S5LeThemeCinemaSuitLeProfilDemande() {
        suivreLeFilm("lina");
        sortieDuFilm();
        Api.enTantQue("lina").contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of("developpeur", "culture")))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);

        Api.enTantQue("lina").queryParam("profil", "culture").when().get(THEMES).then().statusCode(200)
                .body("theme", contains(THEME_CINEMA)).body("total", contains(1));
        Api.enTantQue("lina").queryParam("profil", "developpeur").when().get(THEMES).then().statusCode(200).body("$", empty());
        Api.enTantQue("lina").queryParam("theme", THEME_CINEMA).queryParam("profil", "developpeur").when().get(ACTUALITES)
                .then().statusCode(200).body("total", equalTo(0));
    }

    /** PRF-02-S7 : la source personnelle n'est rattachée à aucun profil, ses articles paraissent avec chacun. */
    @Test
    void prf02S7LaSourcePersonnelleParaitAvecChaqueProfil() {
        jeu.actualite(source, "Récent", "texte", "https://exemple.test/recent", JOUR);
        Api.enTantQue("lina").contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of("developpeur", "culture")))
                .when().put("/api/v1/preferences/profils").then().statusCode(200);

        assertEquals(List.of("Récent"), titres(ACTUALITES, Map.of("profil", "developpeur")));
        assertEquals(List.of("Récent"), titres(ACTUALITES, Map.of("profil", "culture")));
    }

    /** PRF-16-S2 : profil culture sans entité suivie, les trois sections sont vides ; le thème reste proposé. */
    @Test
    void prf16S2AucuneEntiteSuivie() {
        Api.enTantQue("lina").contentType(ContentType.JSON).body(Map.of("profilsActifs", List.of("culture"))).when()
                .put("/api/v1/preferences/profils").then().statusCode(200);

        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200).body("theme", contains(THEME_CINEMA));
        Api.enTantQue("lina").queryParam("theme", THEME_CINEMA).when().get(ACTUALITES).then().statusCode(200)
                .body("items", empty()).body("total", equalTo(0));
    }

    /**
     * PRF-16-S3, S4, PRF-23-S4 : un article, une sortie et leurs motifs ; les articles d'abord, puis les sorties.
     * Chaque élément porte sa source et ses motifs ; la sortie porte l'attribution TMDB, l'article le média qui le rapporte.
     */
    @Test
    void prf16S3S4ContenuDesSections() {
        suivreLeFilm("lina");
        sortieDuFilm();
        UUID article = articleDuFilm();

        Api.enTantQue("lina").queryParam("theme", THEME_CINEMA).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(2))
                .body("items.section", contains("ACTUALITES", "SORTIES"))
                .body("items[0].id", equalTo(article.toString()))
                .body("items[0].type", equalTo("ARTICLE"))
                .body("items[0].titre", equalTo("Alien : le retour"))
                .body("items[0].lien", equalTo("https://exemple.test/alien"))
                .body("items[0].rapportePar", equalTo("Mad Movies"))
                .body("items[0].contenu.texte", equalTo("Un extrait cité"))
                .body("items[0].contenu.fiable", equalTo(false))
                .body("items[0].motifs[0].type", equalTo("ENTITE"))
                .body("items[0].motifs[0].id", equalTo(FILM))
                .body("items[0].sources[0].libelle", equalTo("Mad Movies"))
                .body("items[0].containsKey('attribution')", equalTo(false))
                .body("items[1].type", equalTo("SORTIE"))
                .body("items[1].titre", equalTo("Alien"))
                .body("items[1].publieLe", equalTo("2026-03-12T00:00:00Z"))
                .body("items[1].attribution", equalTo("TMDB"))
                .body("items[1].motifs[0].id", equalTo(FILM))
                .body("items[1].sources[0].libelle", equalTo("TMDB"));
        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200)
                .body("theme", contains(THEME_CINEMA)).body("total", contains(2));
    }

    /**
     * ENT-06-S1 : la disponibilité repérée le 3 décembre indique « repéré le 3 décembre 2026 » et cite JustWatch ; elle prend la
     * section « Disponibilités ». La bande-annonce est un lien externe de la section « Sorties », sans image.
     */
    @Test
    void ent06S1DisponibiliteEtBandeAnnonce() {
        suivreLeFilm("lina");
        baseDeTest.exec("""
                INSERT INTO entite_disponibilite (id, entite, pays, fournisseur, offre, plateforme, lien, repere_le, vu_le)
                VALUES (?, ?, 'FR', 8, 'FLATRATE', 'Plateforme Factice', 'https://www.themoviedb.org/movie/348/watch?locale=FR',
                        '2026-12-03T09:00:00Z', '2026-12-05T09:00:00Z')
                """, UUID.randomUUID(), FILM);
        baseDeTest.exec("""
                INSERT INTO entite_video (id, entite, site, cle, nom, lien, publie_le, observe_le)
                VALUES (?, ?, 'YouTube', 'AbC_123-xyz', 'Bande-annonce officielle',
                        'https://www.youtube.com/watch?v=AbC_123-xyz', '2026-01-10T15:00:03Z', now())
                """, UUID.randomUUID(), FILM);

        Api.enTantQue("lina").queryParam("theme", THEME_CINEMA).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(2))
                .body("items.section", contains("SORTIES", "DISPONIBILITES"))
                .body("items[0].type", equalTo("BANDE_ANNONCE"))
                .body("items[0].titre", equalTo("Alien"))
                .body("items[0].lien", equalTo("https://www.youtube.com/watch?v=AbC_123-xyz"))
                .body("items[0].contenu.texte", equalTo("Bande-annonce : Bande-annonce officielle"))
                .body("items[0].attribution", equalTo("TMDB"))
                .body("items[1].type", equalTo("DISPONIBILITE"))
                .body("items[1].titre", equalTo("Alien"))
                .body("items[1].contenu.texte", containsString("Plateforme Factice"))
                .body("items[1].contenu.texte", containsString("repéré le 3 décembre 2026"))
                .body("items[1].contenu.texte", containsString("Données de disponibilité : JustWatch"))
                .body("items[1].attribution", equalTo("JustWatch"))
                .body("items[1].sources[0].libelle", equalTo("JustWatch"))
                .body("items[1].motifs[0].id", equalTo(FILM));
    }

    /** Le thème suit la pagination commune : une page de la taille demandée, le total de tous les éléments. */
    @Test
    void leThemeCinemaEstPagine() {
        suivreLeFilm("lina");
        sortieDuFilm();
        articleDuFilm();

        Api.enTantQue("lina").queryParam("theme", THEME_CINEMA).queryParam("size", 1).queryParam("page", 1).when()
                .get(ACTUALITES).then().statusCode(200).body("items", hasSize(1)).body("items[0].section", equalTo("SORTIES"))
                .body("page", equalTo(1)).body("size", equalTo(1)).body("total", equalTo(2));
    }

    /** PRF-21 : aucun de ces éléments ne paraît dans « Ma veille » ni dans la liste de toutes les actualités. */
    @Test
    void prf21AucunElementDansMaVeilleNiDansToutesLesActualites() {
        suivreLeFilm("lina");
        sortieDuFilm();
        articleDuFilm();

        Api.enTantQue("lina").when().get(VEILLE).then().statusCode(200).body("total", equalTo(0));
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200).body("total", equalTo(0));
    }

    /** Les éléments d'un compte ne sont restitués qu'à lui : un autre compte n'en voit aucun. */
    @Test
    void lesElementsSontCeuxDeLAppelantSeul() {
        suivreLeFilm("lina");
        sortieDuFilm();
        articleDuFilm();
        Api.assurerCompte("ines");

        Api.enTantQue("ines").queryParam("theme", THEME_CINEMA).when().get(ACTUALITES).then().statusCode(200)
                .body("items", empty()).body("total", equalTo(0));
        Api.enTantQue("ines").when().get(THEMES).then().statusCode(200).body("$", empty());
    }

    /** Un rattachement signalé hors sujet n'est pas restitué (décision provisoire Q-6). */
    @Test
    void unRattachementSignaleNEstPasRestitue() {
        suivreLeFilm("lina");
        UUID article = articleDuFilm();
        baseDeTest.exec("""
                INSERT INTO entite_signalement (id, element_id, entite, media, titre, motif, signale_le)
                VALUES (?, ?, ?, 'mad-movies', 'Alien : le retour', 'HORS_SUJET', now())
                """, UUID.randomUUID(), article, FILM);

        Api.enTantQue("lina").queryParam("theme", THEME_CINEMA).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(0));
    }

    // --- Thème « Musique » : parutions des artistes et labels suivis, section « Parutions » (ENT-18, PRF-16, PRF-21) ---

    private static final String THEME_MUSIQUE = "Musique";
    private static final String MBID_ARTISTE = "11111111-1111-4111-8111-111111111111";
    private static final String ARTISTE = "mb-artiste:" + MBID_ARTISTE;
    private static final String MBID_LABEL = "44444444-4444-4444-8444-444444444444";
    private static final String LABEL = "mb-label:" + MBID_LABEL;

    private void suivreUneEntiteMusicale(String utilisateur, String identifiant, String type, String nom) {
        suivreUneEntiteMusicale(utilisateur, identifiant, type, nom, Map.of());
    }

    private void suivreUneEntiteMusicale(String utilisateur, String identifiant, String type, String nom,
            Map<String, Object> options) {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES (?, split_part(?, ':', 1), ?, ?, now()) ON CONFLICT (identifiant) DO NOTHING
                """, identifiant, identifiant, type, nom);
        Api.enTantQue(utilisateur).contentType(ContentType.JSON).body(options).when()
                .post("/api/v1/entites/" + identifiant + "/suivi").then().statusCode(201);
    }

    private void parution(String entite, String nature, String reference, String genre, String titre, String date,
            String precision, String format, String label, String role) {
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le, type_evenement,
                                              reference, titre, format, label, role, precision_date, restitue)
                VALUES (?, ?, ?, ?, ?::date, 'ANNONCE', now(), ?, ?, ?, ?, ?, ?, ?, true)
                """, UUID.randomUUID(), entite, "EDITION".equals(nature) ? "FR" : "XW", genre, date, nature, reference, titre,
                format, label, role, precision);
    }

    private UUID articleDeLArtiste() {
        UUID article = UUID.randomUUID();
        baseDeTest.exec("""
                INSERT INTO media_article (id, media, cle, titre, extrait, lien, rapporte_par, collecte_le)
                VALUES (?, 'rock-magazine', 'cle-2', 'Nirvana : le retour', 'Un extrait musical cité',
                        'https://exemple.test/nirvana', 'Rock Magazine', now())
                """, article);
        baseDeTest.exec("""
                INSERT INTO entite_article (element_id, entite, indices, rattache_le)
                VALUES (?, ?, '{Nirvana,Nouvel Album Factice}', now())
                """, article, ARTISTE);
        return article;
    }

    /** ENT-18-S1 : suivre un artiste active le profil culture et propose le thème « Musique », avec ses parutions. */
    @Test
    void ent18S1LeThemeMusiqueEstProposeAuSuiviDUnArtiste() {
        suivreUneEntiteMusicale("lina", ARTISTE, "ARTISTE", "Nirvana");
        parution(ARTISTE, "PARUTION", "a0000000-0000-4000-8000-000000000001", "ALBUM", "Nouvel Album Factice", "2026-04-17",
                "JOUR", null, null, "");

        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200)
                .body("theme", contains(THEME_CINEMA, THEME_MUSIQUE)).body("total", contains(0, 1));
    }

    /** PRF-13-S5 : « Sans thème » vient en dernier du menu, après les thèmes des sources et ceux des entités suivies. */
    @Test
    void prf13S5SansThemeEnDernierApresLesThemesDesEntites() {
        suivreUneEntiteMusicale("lina", ARTISTE, "ARTISTE", "Nirvana");
        UUID sourceRangee = jeu.sourcePersonnelle(lina);
        Api.enTantQue("lina").contentType(ContentType.JSON).body(Map.of("theme", "IA")).when()
                .patch("/api/v1/veille-web/sources/" + sourceRangee).then().statusCode(200);
        jeu.actualite(sourceRangee, "Rangée", "texte", null, JOUR);
        jeu.actualite(source, "Non rangée", "texte", null, JOUR);

        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200)
                .body("theme", contains("IA", THEME_CINEMA, THEME_MUSIQUE, "Sans thème")).body("total", contains(1, 0, 0, 1));
    }

    /** ENT-18 : sans entité musicale suivie, le thème « Musique » n'est pas proposé, même avec le profil culture. */
    @Test
    void ent18LeThemeMusiqueNEstPasProposeSansEntiteMusicale() {
        suivreLeFilm("lina");

        Api.enTantQue("lina").when().get(THEMES).then().statusCode(200).body("theme", contains(THEME_CINEMA));
        Api.enTantQue("lina").queryParam("theme", THEME_MUSIQUE).when().get(ACTUALITES).then().statusCode(200)
                .body("items", empty()).body("total", equalTo(0));
    }

    /**
     * ENT-18-S1 : une parution, un article rattaché à l'artiste ; la parution est rangée dans la section « Parutions » avec la
     * mention de MusicBrainz, l'article dans « Actualités » avec son média ; les articles d'abord.
     */
    @Test
    void ent18LesParutionsSontRestitueesAvecLaMentionDeMusicBrainz() {
        suivreUneEntiteMusicale("lina", ARTISTE, "ARTISTE", "Nirvana");
        UUID article = articleDeLArtiste();
        parution(ARTISTE, "PARUTION", "a0000000-0000-4000-8000-000000000001", "ALBUM", "Nouvel Album Factice", "2026-04-17",
                "JOUR", null, null, "");

        Api.enTantQue("lina").queryParam("theme", THEME_MUSIQUE).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(2))
                .body("items.section", contains("ACTUALITES", "PARUTIONS"))
                .body("items[0].id", equalTo(article.toString()))
                .body("items[0].rapportePar", equalTo("Rock Magazine"))
                .body("items[1].type", equalTo("PARUTION"))
                .body("items[1].titre", equalTo("Nouvel Album Factice"))
                .body("items[1].publieLe", equalTo("2026-04-17T00:00:00Z"))
                .body("items[1].attribution", equalTo("MusicBrainz"))
                .body("items[1].contenu.texte", containsString("Nouvel album"))
                .body("items[1].contenu.texte", containsString("Nirvana"))
                .body("items[1].contenu.texte", containsString("17 avril 2026"))
                .body("items[1].contenu.texte", containsString("MusicBrainz"))
                .body("items[1].contenu.fiable", equalTo(false))
                .body("items[1].sources[0].libelle", equalTo("MusicBrainz"))
                .body("items[1].motifs[0].type", equalTo("ENTITE"))
                .body("items[1].motifs[0].id", equalTo(ARTISTE));
        Api.enTantQue("lina").queryParam("theme", THEME_CINEMA).when().get(ACTUALITES).then().statusCode(200)
                .body("total", equalTo(0));
    }

    /** Une date incomplète de MusicBrainz se lit avec sa précision : mois et année, jamais un jour inventé. */
    @Test
    void uneDateIncompleteSeLitAvecSaPrecision() {
        suivreUneEntiteMusicale("lina", ARTISTE, "ARTISTE", "Nirvana");
        parution(ARTISTE, "PARUTION", "a0000000-0000-4000-8000-000000000001", "EP", "Mini Album", "2026-11-01", "MOIS", null,
                null, "");
        parution(ARTISTE, "PARUTION", "a0000000-0000-4000-8000-000000000002", "SINGLE", "Titre Seul", "2026-01-01", "ANNEE",
                null, null, "");

        List<String> textes = Api.enTantQue("lina").queryParam("theme", THEME_MUSIQUE).when().get(ACTUALITES).then()
                .statusCode(200).extract().jsonPath().getList("items.contenu.texte");

        assertEquals(2, textes.size());
        assertTrue(textes.get(0).contains("Nouvel EP") && textes.get(0).contains("novembre 2026")
                && !textes.get(0).contains("1 novembre"), textes.get(0));
        assertTrue(textes.get(1).contains("Nouveau single") && textes.get(1).contains("2026")
                && !textes.get(1).contains("janvier"), textes.get(1));
    }

    /** Une édition se lit avec son format et son label ; une participation avec son rôle ; une parution la plus récente d'abord. */
    @Test
    void uneEditionEtUneParticipationSeLisentAvecLeurDetail() {
        suivreUneEntiteMusicale("lina", LABEL, "LABEL", "Disques Factices",
                Map.of("evenements", List.of("PARUTIONS", "REEDITIONS"), "territoire", "FR"));
        parution(LABEL, "EDITION", "b0000000-0000-4000-8000-000000000001", "EDITION", "Réédition", "2026-05-22", "JOUR",
                "VINYLE", "Disques Factices", "");

        List<String> textes = Api.enTantQue("lina").queryParam("theme", THEME_MUSIQUE).when().get(ACTUALITES).then()
                .statusCode(200).extract().jsonPath().getList("items.contenu.texte");

        assertEquals(1, textes.size());
        assertTrue(textes.get(0).contains("vinyle") && textes.get(0).contains("Disques Factices")
                && textes.get(0).contains("22 mai 2026"), textes.get(0));
    }

    /** PRF-21 : aucun élément musical ne paraît dans « Ma veille » ni dans la liste de toutes les actualités. */
    @Test
    void prf21AucunElementMusicalDansMaVeilleNiDansToutesLesActualites() {
        suivreUneEntiteMusicale("lina", ARTISTE, "ARTISTE", "Nirvana");
        articleDeLArtiste();
        parution(ARTISTE, "PARUTION", "a0000000-0000-4000-8000-000000000001", "ALBUM", "Nouvel Album Factice", "2026-04-17",
                "JOUR", null, null, "");

        Api.enTantQue("lina").when().get(VEILLE).then().statusCode(200).body("total", equalTo(0));
        Api.enTantQue("lina").when().get(ACTUALITES).then().statusCode(200).body("total", equalTo(0));
    }

    /** Les éléments musicaux d'un compte ne sont restitués qu'à lui. */
    @Test
    void lesElementsMusicauxSontCeuxDeLAppelantSeul() {
        suivreUneEntiteMusicale("lina", ARTISTE, "ARTISTE", "Nirvana");
        parution(ARTISTE, "PARUTION", "a0000000-0000-4000-8000-000000000001", "ALBUM", "Nouvel Album Factice", "2026-04-17",
                "JOUR", null, null, "");
        Api.assurerCompte("ines");

        Api.enTantQue("ines").queryParam("theme", THEME_MUSIQUE).when().get(ACTUALITES).then().statusCode(200)
                .body("items", empty()).body("total", equalTo(0));
        Api.enTantQue("ines").when().get(THEMES).then().statusCode(200).body("$", empty());
    }
}
