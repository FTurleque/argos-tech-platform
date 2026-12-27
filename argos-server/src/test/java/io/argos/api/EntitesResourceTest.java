package io.argos.api;

import static io.argos.testsupport.FluxMedias.IDENTIFIANT;
import static io.argos.testsupport.FluxMedias.NOM;
import static io.argos.testsupport.FluxMedias.flux;
import static io.argos.testsupport.FluxMedias.item;
import static io.argos.testsupport.FluxMedias.media;
import static io.argos.testsupport.FluxMedias.servir;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.entites.CollecteEntites;
import io.argos.entites.RechercheExterneDeTest;
import io.argos.entites.SourceEntitesDeTest;
import io.argos.testsupport.EnParallele;
import io.argos.testsupport.FluxMedias;
import io.argos.testsupport.Api;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;

/**
 * Signalement « hors sujet » du rattachement d'un article à une entité ({@code POST /api/v1/entites/signalements},
 * ENT-09-S3, S4) : réservé à l'exploitant ; le titre signalé complète les exemples hors sujet de la règle du média.
 * {@code alice} est l'exploitante, {@code ines} une utilisatrice sans rôle d'exploitation.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class EntitesResourceTest {

    private static final String CHEMIN = "/api/v1/entites/signalements";
    private static final String PERSONNE = "tmdb-personne:101";
    private static final String TITRE = "Entretien avec Sigourney Weaver sur Alien";

    @Inject
    TestDb baseDeTest;

    @Inject
    CollecteEntites collecte;

    private UUID article;

    /** Les préférences sont conservées d'un test à l'autre : un profil culture resterait actif pour les classes suivantes. */
    @AfterEach
    void retirerLesPreferences() {
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur");
    }

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        // Les préférences sont conservées d'un test à l'autre : ENT-03-S1 ne vaut que si culture n'est pas déjà actif.
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur");
        Api.assurerCompte("ines");
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, alias, mis_a_jour_le)
                VALUES (?, 'tmdb-personne', 'PERSONNE', 'Sigourney Weaver', '{}', now())
                """, PERSONNE);
        servir(FluxMedias.CHEMIN, flux(item(TITRE, "entretien", "x")));
        collecte.collecterMedia(media());
        article = baseDeTest.uuid("SELECT id FROM media_article");
    }

    private static RequestSpecification enTantQue(String utilisateur) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON);
    }

    private Map<String, Object> demande() {
        Map<String, Object> corps = new HashMap<>();
        corps.put("entite", PERSONNE);
        corps.put("element", article.toString());
        return corps;
    }

    /** ENT-09-S3 : un utilisateur sans rôle d'exploitation reçoit 403 et rien n'est écrit. */
    @Test
    void ent09S3LeSignalementEstReserveAExploitant() {
        enTantQue("ines").body(demande()).when().post(CHEMIN).then().statusCode(403);

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_signalement"));
    }

    @Test
    void sansJetonLaDemandeEstRefusee() {
        RestAssured.given().contentType(ContentType.JSON).body(demande()).when().post(CHEMIN).then().statusCode(401);
    }

    /** ENT-09-S4 : le signalement de l'exploitant est accepté et gardé avec la date de l'horloge du serveur. */
    @Test
    void ent09S4LeSignalementDeLExploitantEstAccepte() {
        String id = enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201).extract().path("id");

        assertNotNull(UUID.fromString(id));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_signalement WHERE id = ?::uuid AND entite = ?"
                + " AND element_id = ? AND motif = 'HORS_SUJET'", id, PERSONNE, article));
    }

    /** Un motif court peut accompagner le signalement. */
    @Test
    void unMotifPeutAccompagnerLeSignalement() {
        Map<String, Object> corps = demande();
        corps.put("motif", "Homonyme sans rapport");

        enTantQue("alice").body(corps).when().post(CHEMIN).then().statusCode(201);

        assertEquals("Homonyme sans rapport", baseDeTest.string("SELECT motif FROM entite_signalement"));
    }

    /** Signaler deux fois le même rattachement ne crée qu'un signalement, rendu les deux fois. */
    @Test
    void unSignalementRepeteNEstGardeQuUneFois() {
        String premier = enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201).extract().path("id");
        String second = enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201).extract().path("id");

        assertEquals(premier, second);
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_signalement"));
    }

    /** Deux signalements simultanés du même rattachement ne laissent qu'une ligne. */
    @Test
    void deuxSignalementsSimultanesNeLaissentQuUneLigne() throws Exception {
        CompletableFuture<String> premier = EnParallele.lancer(
                () -> enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201).extract().path("id"));
        CompletableFuture<String> second = EnParallele.lancer(
                () -> enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201).extract().path("id"));

        assertEquals(premier.get(), second.get());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_signalement"));
    }

    /** ENT-09-S4 : le titre signalé complète les exemples hors sujet : un article de même titre n'est plus gardé. */
    @Test
    void ent09S4LeTitreSignaleCompleteLesExemplesHorsSujet() {
        enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201);
        servir(FluxMedias.CHEMIN, flux(item("  ENTRETIEN avec Sigourney Weaver sur Alien ", "reprise", "x"),
                item("Un autre entretien", "autre", "x")));

        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media());

        assertEquals(1, rapport.nouveaux());
        assertEquals(List.of(TITRE, "Un autre entretien"),
                baseDeTest.strings("SELECT titre FROM media_article ORDER BY titre"));
        assertEquals(IDENTIFIANT, baseDeTest.string("SELECT DISTINCT media FROM media_article"));
        assertEquals(NOM, baseDeTest.string("SELECT DISTINCT rapporte_par FROM media_article"));
    }

    /**
     * Décision provisoire (Q-5, à confirmer par le porteur) : le titre signalé est gardé dans le signalement, donc après
     * la suppression de l'article par sa règle de conservation ; un article de même titre n'est toujours pas gardé.
     */
    @Test
    void leTitreSignaleSurvitALaSuppressionDeLArticle() {
        enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201);
        baseDeTest.exec("DELETE FROM entite_article");
        baseDeTest.exec("DELETE FROM media_article");
        servir(FluxMedias.CHEMIN, flux(item(TITRE, "reprise", "x")));

        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media());

        assertEquals(TITRE, baseDeTest.string("SELECT titre FROM entite_signalement"));
        assertEquals(IDENTIFIANT, baseDeTest.string("SELECT media FROM entite_signalement"));
        assertEquals(0, rapport.nouveaux());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM media_article"));
    }

    /** Un signalement ne vaut que pour le média de l'article signalé. */
    @Test
    void unSignalementNeVautQuePourLeMediaDeLArticle() {
        enTantQue("alice").body(demande()).when().post(CHEMIN).then().statusCode(201);
        servir("/flux/autre", flux(item(TITRE, "autre-media", "x")));

        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media("autre-media", "/flux/autre", null));

        assertEquals(1, rapport.nouveaux());
    }

    /** Un rattachement qui n'existe pas ne peut pas être signalé : 404, rien n'est écrit. */
    @Test
    void unRattachementInconnuEstIntrouvable() {
        Map<String, Object> corps = demande();
        corps.put("element", UUID.randomUUID().toString());

        enTantQue("alice").body(corps).when().post(CHEMIN).then().statusCode(404);

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_signalement"));
    }

    /** Une demande mal formée est refusée en 400 pour l'exploitant, sans rien écrire. */
    @Test
    void uneDemandeMalFormeeEstRefusee() {
        for (Map<String, Object> corps : List.of(
                Map.<String, Object>of("element", article.toString()),
                Map.<String, Object>of("entite", PERSONNE),
                Map.<String, Object>of("entite", "n'importe quoi", "element", article.toString()),
                Map.<String, Object>of("entite", PERSONNE, "element", "pas-un-uuid"),
                Map.<String, Object>of("entite", PERSONNE, "element", article.toString(), "motif", " "),
                Map.<String, Object>of("entite", PERSONNE, "element", article.toString(), "motif", "m".repeat(201)),
                Map.<String, Object>of("entite", PERSONNE, "element", article.toString(), "motif", "nul "))) {
            enTantQue("alice").body(corps).when().post(CHEMIN).then().statusCode(400);
        }
        enTantQue("alice").when().post(CHEMIN).then().statusCode(400);

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_signalement"));
    }

    // --- Recherche, détail, suivi et fin de suivi (ENT-02, ENT-03, ENT-11, PRF-16) ---

    private static final String ENTITES = "/api/v1/entites";
    private static final String FILM = "tmdb-film:348";
    private static final String SERIE = "tmdb-serie:1399";
    private static final String UNIVERS = "univers:star-wars";
    private static final List<String> UTILISATEURS = List.of("ines", "jules", "karim", "lina", "oscar", "paul", "marc");

    @Inject
    RechercheExterneDeTest rechercheExterne;

    @Inject
    SourceEntitesDeTest sourceEntites;

    private RequestSpecification lecteur(String utilisateur) {
        return Api.enTantQue(utilisateur).contentType(ContentType.JSON);
    }

    private void suivre(String utilisateur, String entite, int statut) {
        lecteur(utilisateur).when().post(ENTITES + "/" + entite + "/suivi").then().statusCode(statut);
    }

    private long abonnements(String utilisateur, String entite) {
        return baseDeTest.count("SELECT count(*) FROM subscription WHERE owner_user_id = ?"
                + " AND filters -> 0 ->> 'value' = ?", Api.compte(utilisateur), entite);
    }

    private void entiteLocale(String identifiant, String type, String nom) {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES (?, split_part(?, ':', 1), ?, ?, now())
                """, identifiant, identifiant, type, nom);
    }

    private void suivreParSql(String utilisateur, String entite) {
        baseDeTest.exec("""
                INSERT INTO subscription (id, scope, owner_user_id, filters, channel, frequency, mandatory, state, created_at, profil)
                VALUES (?, 'PERSONAL', ?, ?::jsonb, 'in_app', 'daily', false, 'ACTIVE', now(), 'culture')
                """, UUID.randomUUID(), Api.compte(utilisateur),
                "[{\"type\":\"ENTITE\",\"value\":\"" + entite + "\"}]");
    }

    /** ENT-02-S1 : « Sigourney Weaver » donne les deux homonymes, chacun avec son type et son indice. */
    @Test
    void ent02S1RechercheDUnePersonne() {
        rechercheExterne.remettreAZero();

        lecteur("ines").queryParam("q", "Sigourney Weaver").when().get(ENTITES).then().statusCode(200)
                .body("items.id", org.hamcrest.Matchers.contains("tmdb-personne:101", "tmdb-personne:202"))
                .body("items[0].type", equalTo("PERSONNE"))
                .body("items[0].nom", equalTo("Sigourney Weaver"))
                .body("items[0].indice", equalTo("interprétation — Alien"))
                .body("items[0].etatSuivi", equalTo("NON_SUIVI"))
                .body("items[0].externeIndisponible", equalTo(false))
                .body("page", equalTo(0)).body("total", equalTo(2));
    }

    /** ENT-02-S2 : sans réponse de la source externe, les fiches locales sont restituées avec la mention. */
    @Test
    void ent02S2SourceExterneIndisponible() {
        rechercheExterne.indisponible(true);
        entiteLocale(UNIVERS, "UNIVERS", "Star Wars");
        try {
            lecteur("ines").queryParam("q", "Star Wars").when().get(ENTITES).then().statusCode(200)
                    .body("items.id", org.hamcrest.Matchers.contains(UNIVERS))
                    .body("items[0].type", equalTo("UNIVERS"))
                    .body("items[0].externeIndisponible", equalTo(true));
        } finally {
            rechercheExterne.remettreAZero();
        }
    }

    /** Copies locales reprises « Zzcopie 0001 » à « Zzcopie <nombre> », avec leurs formes normalisées. */
    private void copiesLocales(int premiere, int derniere) {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, nom_normalise, alias_normalises, mis_a_jour_le)
                SELECT 'tmdb-personne:' || (100000 + numero), 'tmdb-personne', 'PERSONNE', 'Zzcopie ' || lpad(numero::text, 4, '0'),
                       'zzcopie ' || lpad(numero::text, 4, '0'), '{}', now()
                FROM generate_series(?, ?) numero
                """, premiere, derniere);
    }

    /**
     * ENT-21-S5, S6 : avec 200 copies correspondantes, aucun résultat ne porte localesIncompletes ; avec 201, les 200
     * premières sont restituées et chacune le porte.
     */
    @Test
    void ent21S5S6IndicationDeListeLocaleIncomplete() {
        copiesLocales(1, 200);
        lecteur("ines").queryParam("q", "zzcopie").queryParam("size", 200).when().get(ENTITES).then().statusCode(200)
                .body("total", equalTo(200))
                .body("items.localesIncompletes", org.hamcrest.Matchers.everyItem(equalTo(false)));

        copiesLocales(201, 201);
        lecteur("ines").queryParam("q", "zzcopie").queryParam("size", 200).when().get(ENTITES).then().statusCode(200)
                .body("total", equalTo(200))
                .body("items[199].nom", equalTo("Zzcopie 0200"))
                .body("items.localesIncompletes", org.hamcrest.Matchers.everyItem(equalTo(true)));
    }

    /** Une source qui échoue de façon imprévue ne fait pas perdre les fiches locales : la recherche répond, avec la mention. */
    @Test
    void uneErreurImprevueDeLaSourceExterneNePerdPasLesFichesLocales() {
        rechercheExterne.planter(true);
        entiteLocale(UNIVERS, "UNIVERS", "Star Wars");
        try {
            lecteur("ines").queryParam("q", "Star Wars").when().get(ENTITES).then().statusCode(200)
                    .body("items.id", org.hamcrest.Matchers.contains(UNIVERS))
                    .body("items[0].externeIndisponible", equalTo(true));
        } finally {
            rechercheExterne.remettreAZero();
        }
    }

    /** Une option invalide est refusée avant toute résolution : 400 même pour une entité qu'aucune source ne connaît. */
    @Test
    void uneOptionInvalideEstRefuseeAvantLaResolution() {
        lecteur("ines").body(Map.of("territoire", "ZZ")).when().post(ENTITES + "/tmdb-film:999999/suivi").then()
                .statusCode(400).body("attribut", equalTo("territoire"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite WHERE identifiant = 'tmdb-film:999999'"));
    }

    /** Le type restreint la recherche, dès deux caractères. */
    @Test
    void leTypeRestreintLaRecherche() {
        rechercheExterne.remettreAZero();

        lecteur("ines").queryParam("q", "al").queryParam("type", "FILM").when().get(ENTITES).then().statusCode(200)
                .body("items.id", org.hamcrest.Matchers.contains(FILM));
    }

    /** ENT-22-S1 : le minimum de 2 caractères porte aussi sur le texte comparé, débarrassé de ses accents. */
    @Test
    void unTexteDeMoinsDeDeuxCaracteresHorsAccentsEstRefuse() {
        for (String texte : java.util.List.of("́́", "é")) {
            lecteur("ines").queryParam("q", texte).when().get(ENTITES).then().statusCode(400)
                    .body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("q"));
        }
    }

    /** La liste suit le format commun : page et taille choisies, total de toute la recherche (ARCH-0059). */
    @Test
    void laListeEstPagineeAuFormatCommun() {
        rechercheExterne.remettreAZero();

        lecteur("ines").queryParam("q", RechercheExterneDeTest.TOUT).queryParam("size", 1).queryParam("page", 1).when().get(ENTITES).then()
                .statusCode(200).body("items", org.hamcrest.Matchers.hasSize(1)).body("page", equalTo(1))
                .body("size", equalTo(1)).body("total", equalTo(4));
        lecteur("ines").queryParam("q", RechercheExterneDeTest.TOUT).queryParam("size", "x").when().get(ENTITES).then().statusCode(400);
    }

    /** Sans jeton, le détail, le suivi et la fin de suivi sont refusés ; la recherche : {@code RechercheEntitesResourceTest}. */
    @Test
    void sansJetonLeDetailEtLeSuiviSontRefuses() {
        RestAssured.given().when().get(ENTITES + "/" + FILM).then().statusCode(401);
        RestAssured.given().when().post(ENTITES + "/" + FILM + "/suivi").then().statusCode(401);
        RestAssured.given().when().delete(ENTITES + "/" + FILM + "/suivi").then().statusCode(401);
    }

    /** Le détail d'un film donne ses options ; celui d'une personne y ajoute les fonctions. */
    @Test
    void leDetailDonneLesOptionsDuType() {
        sourceEntites.remettreAZero();

        lecteur("ines").when().get(ENTITES + "/" + FILM).then().statusCode(200)
                .body("id", equalTo(FILM)).body("type", equalTo("FILM")).body("nom", equalTo("Alien"))
                .body("etatSuivi", equalTo("NON_SUIVI"))
                .body("options.evenements", org.hamcrest.Matchers.contains("ACTUALITES", "BANDES_ANNONCES", "SORTIES"))
                .body("options.territoireParDefaut", equalTo("FR"))
                .body("options.fonctions", org.hamcrest.Matchers.empty());
        lecteur("ines").when().get(ENTITES + "/" + PERSONNE).then().statusCode(200)
                .body("options.fonctions", org.hamcrest.Matchers.contains("INTERPRETATION", "REALISATION", "SCENARIO",
                        "COMPOSITION", "DOUBLAGE"));
    }

    /** ENT-03-S5 : une entité que ni la copie locale ni aucune source ne connaît est introuvable ; un film connu se suit. */
    @Test
    void ent03S5EntiteInconnueIntrouvable() {
        lecteur("ines").when().get(ENTITES + "/tmdb-film:999999").then().statusCode(404);
        suivre("ines", "tmdb-film:999999", 404);
        lecteur("ines").when().delete(ENTITES + "/tmdb-film:999999/suivi").then().statusCode(404);
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM subscription"));

        suivre("ines", FILM, 201);
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM subscription"));
    }

    /** ENT-03-S6 : un identifiant mal formé reçoit le même 404, corps compris, qu'une entité inconnue. */
    @Test
    void ent03S6IdentifiantMalFormeIntrouvable() {
        String detailInconnu = lecteur("ines").when().get(ENTITES + "/tmdb-film:999999").then().statusCode(404).extract().asString();
        String suiviInconnu = lecteur("ines").when().post(ENTITES + "/tmdb-film:999999/suivi").then().statusCode(404)
                .extract().asString();

        for (String malForme : List.of("film-348", "n-importe-quoi")) {
            lecteur("ines").when().get(ENTITES + "/" + malForme).then().statusCode(404).body(equalTo(detailInconnu));
            lecteur("ines").when().post(ENTITES + "/" + malForme + "/suivi").then().statusCode(404).body(equalTo(suiviInconnu));
        }
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM subscription"));

        suivre("ines", FILM, 201);
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM subscription"));
    }

    /**
     * ENT-03-S1, ENT-03-S4, PRF-16-S1 : suivre un film sans option crée l'abonnement personnel avec le territoire FR et tous
     * les types d'événements, et active le profil culture sans retirer les autres.
     */
    @Test
    void ent03S1SuiviAvecLesOptionsParDefaut() {
        Api.compte("ines");

        lecteur("ines").when().post(ENTITES + "/" + FILM + "/suivi").then().statusCode(201)
                .body("id", equalTo(FILM)).body("etatSuivi", equalTo("SUIVI"));

        assertEquals(1, abonnements("ines", FILM));
        assertEquals("PERSONAL", baseDeTest.string("SELECT scope FROM subscription"));
        assertEquals("ACTIVE", baseDeTest.string("SELECT state FROM subscription"));
        assertEquals("FR", baseDeTest.string("SELECT filters -> 0 -> 'options' ->> 'territoire' FROM subscription"));
        assertEquals("ACTUALITES,BANDES_ANNONCES,SORTIES", baseDeTest.string(
                "SELECT string_agg(e, ',' ORDER BY e) FROM subscription, jsonb_array_elements_text(filters -> 0 -> 'options'"
                        + " -> 'evenements') e"));
        lecteur("ines").when().get("/api/v1/preferences").then().statusCode(200)
                .body("profilsActifs", org.hamcrest.Matchers.hasItems("developpeur", "culture"));
    }

    /** ENT-03 : les options choisies sont celles de l'abonnement ; une personne garde ses fonctions choisies. */
    @Test
    void lesOptionsChoisiesSontCellesDeLAbonnement() {
        Map<String, Object> options = new HashMap<>();
        options.put("evenements", List.of("sorties"));
        options.put("territoire", "be");
        options.put("fonctions", List.of("realisation"));

        lecteur("ines").body(options).when().post(ENTITES + "/" + PERSONNE + "/suivi").then().statusCode(201);

        assertEquals("SORTIES", baseDeTest.string("SELECT filters -> 0 -> 'options' -> 'evenements' ->> 0 FROM subscription"));
        assertEquals("BE", baseDeTest.string("SELECT filters -> 0 -> 'options' ->> 'territoire' FROM subscription"));
        assertEquals("REALISATION", baseDeTest.string(
                "SELECT filters -> 0 -> 'options' -> 'fonctions' ->> 0 FROM subscription"));
        lecteur("ines").when().get(ENTITES + "/" + PERSONNE).then().statusCode(200)
                .body("etatSuivi", equalTo("SUIVI")).body("optionsChoisies.territoire", equalTo("BE"))
                .body("optionsChoisies.evenements", org.hamcrest.Matchers.contains("SORTIES"));
    }

    /** ENT-03-S3 : une option inconnue est refusée par un 400 qui la nomme ; rien n'est écrit. */
    @Test
    void ent03S3UneOptionInconnueEstRefusee() {
        lecteur("ines").body(Map.of("evenements", List.of("TOURNEES"))).when().post(ENTITES + "/" + SERIE + "/suivi").then()
                .statusCode(400).body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo("evenements"));
        lecteur("ines").body(Map.of("territoire", "ZZ")).when().post(ENTITES + "/" + SERIE + "/suivi").then()
                .statusCode(400).body("attribut", equalTo("territoire"));
        lecteur("ines").body(Map.of("fonctions", List.of("INTERPRETATION"))).when().post(ENTITES + "/" + SERIE + "/suivi")
                .then().statusCode(400).body("attribut", equalTo("fonctions"));
        lecteur("ines").body(Map.of("evenements", List.of())).when().post(ENTITES + "/" + SERIE + "/suivi").then()
                .statusCode(400).body("attribut", equalTo("evenements"));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM subscription"));
    }

    /** Suivre deux fois la même entité ne crée qu'un abonnement : 201 puis 200, options inchangées (INV-2). */
    @Test
    void suivreDeuxFoisNeCreeQuUnAbonnement() {
        lecteur("ines").body(Map.of("territoire", "BE")).when().post(ENTITES + "/" + FILM + "/suivi").then().statusCode(201);

        lecteur("ines").when().post(ENTITES + "/" + FILM + "/suivi").then().statusCode(200).body("etatSuivi", equalTo("SUIVI"));

        assertEquals(1, abonnements("ines", FILM));
        assertEquals("BE", baseDeTest.string("SELECT filters -> 0 -> 'options' ->> 'territoire' FROM subscription"));
    }

    /** Deux suivis simultanés du même film par le même compte ne laissent qu'un abonnement : un 201 et un 200. */
    @Test
    void deuxSuivisSimultanesNeLaissentQuUnAbonnement() throws Exception {
        Api.compte("ines");
        CompletableFuture<Integer> premier = EnParallele.lancer(() -> lecteur("ines").when()
                .post(ENTITES + "/" + FILM + "/suivi").statusCode());
        CompletableFuture<Integer> second = EnParallele.lancer(() -> lecteur("ines").when()
                .post(ENTITES + "/" + FILM + "/suivi").statusCode());

        assertEquals(List.of(200, 201), java.util.stream.Stream.of(premier.get(), second.get()).sorted().toList());
        assertEquals(1, abonnements("ines", FILM));
    }

    /** Un suivi suspendu est réactivé par un nouveau suivi, sans second abonnement. */
    @Test
    void unSuiviSuspenduEstReactive() {
        suivre("ines", FILM, 201);
        baseDeTest.exec("UPDATE subscription SET state = 'SUSPENDED'");

        suivre("ines", FILM, 200);

        assertEquals("ACTIVE", baseDeTest.string("SELECT state FROM subscription"));
        assertEquals(1, abonnements("ines", FILM));
    }

    /** ENT-03-S2 : ne plus suivre supprime l'abonnement, y compris sans suivi ; le profil culture reste actif. */
    @Test
    void ent03S2NePlusSuivre() {
        suivre("ines", FILM, 201);

        lecteur("ines").when().delete(ENTITES + "/" + FILM + "/suivi").then().statusCode(204);
        lecteur("ines").when().delete(ENTITES + "/" + FILM + "/suivi").then().statusCode(204);

        assertEquals(0, abonnements("ines", FILM));
        lecteur("ines").when().get(ENTITES + "/" + FILM).then().statusCode(200).body("etatSuivi", equalTo("NON_SUIVI"));
        lecteur("ines").when().get("/api/v1/preferences").then().body("profilsActifs",
                org.hamcrest.Matchers.hasItem("culture"));
    }

    /** ENT-03-S7 : ne plus suivre une entité que suit un autre compte répond 204 et laisse ce suivi en place. */
    @Test
    void ent03S7NePlusSuivreNeToucheQueSonPropreSuivi() {
        suivre("ines", FILM, 201);
        Api.assurerCompte("jules");

        lecteur("jules").when().delete(ENTITES + "/" + FILM + "/suivi").then().statusCode(204);

        assertEquals(1, abonnements("ines", FILM));
        lecteur("ines").when().get(ENTITES + "/" + FILM).then().statusCode(200).body("etatSuivi", equalTo("SUIVI"));
    }

    /** ENT-11-S5 : le film suivi par un compte est restitué à un autre comme non suivi, sans rien qui désigne le premier. */
    @Test
    void ent11S5SuiviInvisibleDUnAutreCompte() {
        suivre("ines", FILM, 201);
        Api.assurerCompte("jules");
        String film = "items.find { it.id == '" + FILM + "' }";
        String compteQuiSuit = Api.compte("ines").toString();

        lecteur("jules").queryParam("q", "alien").when().get(ENTITES).then().statusCode(200)
                .body(film + ".etatSuivi", equalTo("NON_SUIVI")).body(film + ".containsKey('comptes')", equalTo(false))
                .body(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(compteQuiSuit)));
        lecteur("jules").when().get(ENTITES + "/" + FILM).then().statusCode(200).body("etatSuivi", equalTo("NON_SUIVI"))
                .body("containsKey('comptes')", equalTo(false)).body("optionsChoisies", org.hamcrest.Matchers.nullValue())
                .body(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString(compteQuiSuit)));

        lecteur("ines").queryParam("q", "alien").when().get(ENTITES).then().statusCode(200)
                .body(film + ".etatSuivi", equalTo("SUIVI"));
        lecteur("ines").when().get(ENTITES + "/" + FILM).then().statusCode(200).body("etatSuivi", equalTo("SUIVI"))
                .body("optionsChoisies.territoire", equalTo("FR"));
    }

    /** ENT-11-S3 : un média suivi par 5 comptes exactement restitue ce nombre. */
    @Test
    void ent11S3LeNombreDeComptesDUnMedia() {
        entiteLocale("media:" + IDENTIFIANT, "MEDIA", NOM);
        UTILISATEURS.subList(0, 5).forEach(compte -> suivreParSql(compte, "media:" + IDENTIFIANT));

        lecteur("ines").when().get(ENTITES + "/media:" + IDENTIFIANT).then().statusCode(200).body("comptes", equalTo(5));
    }

    /** ENT-11-S2, S4 : un univers suivi par 12 comptes restitue 12 ; un univers suivi par 4 comptes n'en restitue aucun. */
    @Test
    void ent11S2LeNombreDeComptesDUnUnivers() {
        entiteLocale(UNIVERS, "UNIVERS", "Star Wars");
        entiteLocale("univers:alien", "UNIVERS", "Alien (univers)");
        List<String> comptes = List.of("ines", "jules", "karim", "lina", "oscar", "paul", "marc", "carla", "nina", "erin",
                "frank", "gina");
        comptes.forEach(compte -> suivreParSql(compte, UNIVERS));
        comptes.subList(0, 4).forEach(compte -> suivreParSql(compte, "univers:alien"));

        Api.assurerCompte("hugo");
        lecteur("hugo").queryParam("q", "star").when().get(ENTITES).then().statusCode(200)
                .body("items.find { it.id == '" + UNIVERS + "' }.comptes", equalTo(12));
        lecteur("hugo").queryParam("q", "alien").when().get(ENTITES).then().statusCode(200)
                .body("items.find { it.id == 'univers:alien' }.containsKey('comptes')", equalTo(false));
        lecteur("hugo").when().get(ENTITES + "/" + UNIVERS).then().statusCode(200).body("comptes", equalTo(12));
        lecteur("hugo").when().get(ENTITES + "/univers:alien").then().statusCode(200)
                .body("containsKey('comptes')", equalTo(false));
    }

    /** ENT-11-S1 : une personne suivie par beaucoup de comptes n'a jamais de nombre, dans la liste ni dans le détail. */
    @Test
    void ent11S1AucunNombrePourUnePersonne() {
        UTILISATEURS.forEach(compte -> suivreParSql(compte, PERSONNE));
        Api.assurerCompte("hugo");
        rechercheExterne.remettreAZero();

        lecteur("hugo").queryParam("q", "weaver").when().get(ENTITES).then().statusCode(200)
                .body("items.find { it.id == '" + PERSONNE + "' }.containsKey('comptes')", equalTo(false));
        lecteur("hugo").when().get(ENTITES + "/" + PERSONNE).then().statusCode(200)
                .body("containsKey('comptes')", equalTo(false));
    }

    // --- Artistes et labels de MusicBrainz (ENT-12, ENT-14, ENT-15) ---

    private static final String RACINE_MUSICBRAINZ = "/musicbrainz/ws/2";
    private static final String MBID_LABEL = "44444444-4444-4444-8444-444444444444";
    private static final String MBID_ARTISTE = "11111111-1111-4111-8111-111111111111";

    private static void programmerMusicBrainz(String chemin, String fixture) {
        try {
            StubServer.programmer(RACINE_MUSICBRAINZ + chemin, io.argos.testsupport.StubServer.Stub.succes(
                    java.nio.file.Files.readString(java.nio.file.Path.of("src/test/resources/fixtures/musicbrainz", fixture),
                            java.nio.charset.StandardCharsets.UTF_8)));
        } catch (java.io.IOException illisible) {
            throw new IllegalStateException(fixture, illisible);
        }
    }

    /**
     * ENT-12-S1, ENT-12-S3 : deux groupes nommés « Nirvana » sont restitués, chacun avec son type, son pays, ses années
     * d'activité et sa mention de désambiguïsation.
     */
    @Test
    void ent12S1LesHomonymesMusicauxSontRestituesAvecLeurIndice() {
        rechercheExterne.remettreAZero();
        programmerMusicBrainz("/artist", "recherche-artistes.json");

        lecteur("ines").queryParam("q", "Nirvana").queryParam("type", "ARTISTE").when().get(ENTITES).then().statusCode(200)
                .body("items.id", org.hamcrest.Matchers.contains("mb-artiste:" + MBID_ARTISTE,
                        "mb-artiste:22222222-2222-4222-8222-222222222222", "mb-artiste:33333333-3333-4333-8333-333333333333"))
                .body("items[0].type", equalTo("ARTISTE"))
                .body("items[0].indice", equalTo("groupe · US · 1987–1994 · 90s US grunge band"))
                .body("items[1].indice", equalTo("groupe · GB · 1965–1972 · 60s UK psychedelic pop band"))
                .body("items[0].externeIndisponible", equalTo(false));
    }

    /** ENT-12-S2 : suivre un label crée l'abonnement personnel, avec les options musicales par défaut, et active culture. */
    @Test
    void ent12S2SuiviDUnLabel() {
        programmerMusicBrainz("/label/" + MBID_LABEL, "identite-label.json");

        lecteur("ines").when().post(ENTITES + "/mb-label:" + MBID_LABEL + "/suivi").then().statusCode(201)
                .body("type", equalTo("LABEL")).body("nom", equalTo("Disques Factices"))
                .body("etatSuivi", equalTo("SUIVI"))
                .body("options.evenements", org.hamcrest.Matchers.contains("ACTUALITES", "PARUTIONS", "REEDITIONS"))
                .body("options.evenementsParDefaut", org.hamcrest.Matchers.contains("ACTUALITES", "PARUTIONS"))
                .body("options.formats", org.hamcrest.Matchers.contains("VINYLE", "CD", "CASSETTE", "NUMERIQUE"))
                .body("options.fonctions", org.hamcrest.Matchers.empty())
                .body("optionsChoisies.formats", org.hamcrest.Matchers.empty());

        assertEquals(1, abonnements("ines", "mb-label:" + MBID_LABEL));
        assertEquals("PERSONAL", baseDeTest.string("SELECT scope FROM subscription"));
        assertEquals("ACTUALITES,PARUTIONS", baseDeTest.string(
                "SELECT string_agg(e, ',' ORDER BY e) FROM subscription, jsonb_array_elements_text(filters -> 0 -> 'options'"
                        + " -> 'evenements') e"));
        lecteur("ines").when().get("/api/v1/preferences").then().statusCode(200)
                .body("profilsActifs", org.hamcrest.Matchers.hasItems("developpeur", "culture"));
    }

    /** ENT-12-S4 : un identifiant dont la partie droite n'est pas un MBID en minuscules est introuvable, sans requête. */
    @Test
    void ent12S4IdentifiantMusicalMalFormeIntrouvable() {
        for (String malForme : List.of("mb-artiste:348", "mb-label:nirvana", "mb-artiste:5B11F4CE-A62D-471E-81FC-A69A8278C7DA")) {
            lecteur("ines").when().get(ENTITES + "/" + malForme).then().statusCode(404);
            suivre("ines", malForme, 404);
        }
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM subscription"));
        assertEquals(List.of(), StubServer.received(RACINE_MUSICBRAINZ));

        programmerMusicBrainz("/label/" + MBID_LABEL, "identite-label.json");
        suivre("ines", "mb-label:" + MBID_LABEL, 201);
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM subscription"));
        assertEquals(1, StubServer.received(RACINE_MUSICBRAINZ).size());
    }

    /** ENT-03-S8 : sans choix, un artiste et un label se suivent en France, pour leurs actualités et parutions seulement. */
    @Test
    void ent03S8OptionsParDefautDUnArtisteEtDUnLabel() {
        programmerMusicBrainz("/artist/" + MBID_ARTISTE, "identite-artiste.json");
        programmerMusicBrainz("/label/" + MBID_LABEL, "identite-label.json");

        for (String entite : List.of("mb-artiste:" + MBID_ARTISTE, "mb-label:" + MBID_LABEL)) {
            lecteur("ines").when().post(ENTITES + "/" + entite + "/suivi").then().statusCode(201)
                    .body("optionsChoisies.territoire", equalTo("FR"))
                    .body("optionsChoisies.evenements", org.hamcrest.Matchers.contains("ACTUALITES", "PARUTIONS"))
                    .body("optionsChoisies.formats", org.hamcrest.Matchers.empty());
            assertEquals(1, baseDeTest.count("SELECT count(*) FROM subscription WHERE filters -> 0 ->> 'value' = ?"
                    + " AND filters -> 0 -> 'options' ->> 'territoire' = 'FR'"
                    + " AND filters -> 0 -> 'options' -> 'evenements' = '[\"ACTUALITES\", \"PARUTIONS\"]'::jsonb"
                    + " AND filters -> 0 -> 'options' -> 'formats' = '[]'::jsonb", entite), entite);
        }
    }

    /** ENT-14, ENT-15 : les options propres aux artistes se choisissent et se relisent ; un artiste propose les participations. */
    @Test
    void lesOptionsDUnArtisteSontChoisiesEtRelues() {
        programmerMusicBrainz("/artist/" + MBID_ARTISTE, "identite-artiste.json");
        Map<String, Object> options = new HashMap<>();
        options.put("evenements", List.of("parutions", "reeditions", "participations"));
        options.put("formats", List.of("vinyle"));
        options.put("territoire", "be");

        lecteur("ines").body(options).when().post(ENTITES + "/mb-artiste:" + MBID_ARTISTE + "/suivi").then().statusCode(201)
                .body("options.evenements", org.hamcrest.Matchers.contains("ACTUALITES", "PARUTIONS", "REEDITIONS",
                        "PARTICIPATIONS"));

        lecteur("ines").when().get(ENTITES + "/mb-artiste:" + MBID_ARTISTE).then().statusCode(200)
                .body("optionsChoisies.evenements", org.hamcrest.Matchers.contains("PARUTIONS", "REEDITIONS", "PARTICIPATIONS"))
                .body("optionsChoisies.formats", org.hamcrest.Matchers.contains("VINYLE"))
                .body("optionsChoisies.territoire", equalTo("BE"));
    }

    /** Suivi refusé par un 400 qui nomme l'option, sans abonnement écrit. */
    private void optionRefusee(String entite, String option, String valeur) {
        lecteur("ines").body(Map.of(option, List.of(valeur))).when().post(ENTITES + "/" + entite + "/suivi").then()
                .statusCode(400).body("code", equalTo("DONNEE_INVALIDE")).body("attribut", equalTo(option));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM subscription"));
    }

    /** ENT-14-S2 : un format inconnu est refusé ; le même label se suit avec un format connu. */
    @Test
    void ent14S2FormatInconnuRefuse() {
        programmerMusicBrainz("/label/" + MBID_LABEL, "identite-label.json");

        optionRefusee("mb-label:" + MBID_LABEL, "formats", "MINIDISC");

        lecteur("ines").body(Map.of("formats", List.of("VINYLE"))).when().post(ENTITES + "/mb-label:" + MBID_LABEL + "/suivi")
                .then().statusCode(201).body("optionsChoisies.formats", org.hamcrest.Matchers.contains("VINYLE"));
    }

    /** ENT-14-S3 : un format, puis les rééditions, sont refusés pour un film, qui se suit avec une option du cinéma. */
    @Test
    void ent14S3OptionsMusicalesRefuseesPourUnFilm() {
        optionRefusee(FILM, "formats", "VINYLE");
        optionRefusee(FILM, "evenements", "REEDITIONS");

        lecteur("ines").body(Map.of("evenements", List.of("SORTIES"))).when().post(ENTITES + "/" + FILM + "/suivi").then()
                .statusCode(201);
    }

    /** ENT-15-S2 : les participations sont refusées pour un label, qui se suit avec les rééditions. */
    @Test
    void ent15S2ParticipationsRefuseesPourUnLabel() {
        programmerMusicBrainz("/label/" + MBID_LABEL, "identite-label.json");

        optionRefusee("mb-label:" + MBID_LABEL, "evenements", "PARTICIPATIONS");

        lecteur("ines").body(Map.of("evenements", List.of("REEDITIONS"))).when()
                .post(ENTITES + "/mb-label:" + MBID_LABEL + "/suivi").then().statusCode(201);
    }
}
