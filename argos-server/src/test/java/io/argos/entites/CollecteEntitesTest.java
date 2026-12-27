package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static io.argos.testsupport.FluxMedias.NOM;
import static io.argos.testsupport.FluxMedias.flux;
import static io.argos.testsupport.FluxMedias.item;
import static io.argos.testsupport.FluxMedias.media;
import static io.argos.testsupport.FluxMedias.servir;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.catalog.media.FamilleMedia;
import io.argos.catalog.media.FicheMedia;
import io.argos.catalog.media.RegleMedia;
import io.argos.ingestion.web.LecteurFlux;
import io.argos.ingestion.web.RecuperationRefusee.Motif;
import io.argos.observabilite.BilanPassage;
import io.argos.signal.analyse.AnalysesOccupees;
import io.argos.signal.analyse.ContenusEnMemoire;
import io.argos.signal.analyse.PlacesAnalyse;
import io.argos.testsupport.ContenusWebTenus;
import io.argos.testsupport.EnParallele;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Collecte des flux des médias (ENT-08-S2 à S5) : un média n'est lu que par son flux, l'article garde un extrait borné,
 * le nom du média qui le rapporte et son lien ; un flux en erreur laisse les articles déjà collectés et n'arrête pas
 * les autres médias. Le serveur de flux est simulé : aucun média réel n'est joint.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class CollecteEntitesTest {

    private static final int EXTRAIT_MAX = 300;

    @Inject
    TestDb baseDeTest;

    @Inject
    CollecteEntites collecte;

    @Inject
    PlacesAnalyse places;

    @Inject
    ContenusEnMemoire contenus;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
    }

    /** Motif enregistré pour un refus : son code, puis son message générique, sans hôte ni adresse. */
    private static String refus(Motif motif) {
        return motif.name() + " : " + motif.message();
    }

    private long articles() {
        return baseDeTest.count("SELECT count(*) FROM media_article");
    }

    /** ENT-08-S2 : un article publié par un média garde la mention « rapporté par » et le nom du média. */
    @Test
    void ent08S2UneRumeurGardeLaMentionRapportePar() {
        servir("/flux/mad-movies", flux(item("Un acteur rejoindrait la saga Alien", "rumeur-1", "<p>Selon nos sources.</p>")));

        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media());

        assertEquals(new CollecteEntites.RapportMedia("mad-movies-test", 1, 0, null), rapport);
        assertEquals(NOM, baseDeTest.string("SELECT rapporte_par FROM media_article"));
        assertEquals("mad-movies-test", baseDeTest.string("SELECT media FROM media_article"));
    }

    /** ENT-08-S3 : un article se restitue par son titre, un extrait de {@value #EXTRAIT_MAX} caractères au plus, et son lien. */
    @Test
    void ent08S3UnArticleGardeSonTitreUnExtraitBorneEtSonLien() {
        String longTexte = "Alien ".repeat(200);
        servir("/flux/mad-movies", flux(item("Entretien avec Sigourney Weaver", "entretien-1", "<p>" + longTexte + "</p>")));

        collecte.collecterMedia(media());

        assertEquals("Entretien avec Sigourney Weaver", baseDeTest.string("SELECT titre FROM media_article"));
        assertEquals(EXTRAIT_MAX, baseDeTest.string("SELECT extrait FROM media_article").length());
        assertEquals("https://media.exemple.invalid/entretien-1", baseDeTest.string("SELECT lien FROM media_article"));
    }

    /** Texte brut d'une seule suite de lettres, dont chaque position se reconnaît : une coupe décalée se verrait. */
    private static String lettres(int nombre) {
        return IntStream.range(0, nombre).mapToObj(rang -> String.valueOf((char) ('a' + rang % 26)))
                .collect(Collectors.joining());
    }

    /** ENT-08-S4 : un texte de 300 caractères exactement est gardé entier. */
    @Test
    void ent08S4TexteDeTroisCentsCaracteresGardeEntier() {
        String texte = lettres(300);
        servir("/flux/mad-movies", flux(item("Texte à la borne", "borne-300", texte)));

        collecte.collecterMedia(media());

        assertEquals(texte, baseDeTest.string("SELECT extrait FROM media_article"));
    }

    /** ENT-08-S5 : un texte de 301 caractères est coupé à ses 300 premiers ; l'article garde son titre et son lien. */
    @Test
    void ent08S5TexteDeTroisCentUnCaracteresCoupe() {
        servir("/flux/mad-movies", flux(item("Texte au-delà de la borne", "borne-301", lettres(301))));

        collecte.collecterMedia(media());

        assertEquals(lettres(300), baseDeTest.string("SELECT extrait FROM media_article"));
        assertEquals("Texte au-delà de la borne", baseDeTest.string("SELECT titre FROM media_article"));
        assertEquals("https://media.exemple.invalid/borne-301", baseDeTest.string("SELECT lien FROM media_article"));
    }

    /** WEB-04 : le contenu d'un flux est réduit à du texte brut, sans balise ni script. */
    @Test
    void lExtraitEstUnTexteBrutSansBaliseNiScript() {
        servir("/flux/mad-movies", flux(item("Titre", "hostile-1",
                "<p>Texte <b>gras</b></p><script>alert(1)</script><img src=\"https://tiers.invalid/pixel.png\">")));

        collecte.collecterMedia(media());

        String extrait = baseDeTest.string("SELECT extrait FROM media_article");
        assertEquals("Texte gras", extrait);
        assertFalse(extrait.contains("<") || extrait.contains("alert"), extrait);
    }

    /** Un schéma en majuscules ou un lien vide ne bloque pas le média : tous les articles du flux sont gardés. */
    @Test
    void unLienAuSchemaEnMajusculesNeBloquePasLeFlux() {
        servir("/flux/mad-movies", flux(
                "<item><title>Premier</title><guid>g-1</guid><link>HTTPS://Media.exemple.invalid/A</link></item>",
                "<item><title>Second</title><guid>g-2</guid><link>http://</link></item>",
                item("Troisième", "g-3", "Texte")));

        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media());

        assertNull(rapport.erreur());
        assertEquals(3, articles());
        assertEquals("HTTPS://Media.exemple.invalid/A", baseDeTest.string("SELECT lien FROM media_article WHERE titre = 'Premier'"));
    }

    /** Un lien qui n'est pas une adresse http(s) n'est jamais gardé. */
    @Test
    void unLienAutreQueHttpEstEcarte() {
        servir("/flux/mad-movies", flux("<item><title>Sans lien sûr</title><guid>g-1</guid>"
                + "<link>javascript:alert(1)</link><description>Texte</description></item>"));

        collecte.collecterMedia(media());

        assertEquals(1, articles());
        assertNull(baseDeTest.string("SELECT lien FROM media_article"));
    }

    /** La règle de sélection du média écarte les articles dont le titre n'est pas retenu. */
    @Test
    void laRegleDeSelectionEcarteLesArticlesHorsSujet() {
        RegleMedia regle = new RegleMedia(List.of("cinéma"), List.of("jeu vidéo"), List.of("Cinéma : un film", "Le cinéma"),
                List.of("Recette", "Jeu vidéo"));
        servir("/flux/mad-movies", flux(item("Cinéma : la sélection d'avril", "a-1", "x"),
                item("Recette de saison", "a-2", "x"), item("Cinéma et jeu vidéo", "a-3", "x")));

        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media("mad-movies-test", "/flux/mad-movies", regle));

        assertEquals(1, rapport.nouveaux());
        assertEquals(List.of("Cinéma : la sélection d'avril"), baseDeTest.strings("SELECT titre FROM media_article"));
    }

    /** Une collecte rejouée sans changement n'écrit rien ; un nouvel article est ajouté sans toucher aux précédents. */
    @Test
    void uneCollecteRejoueeNEcritRienDeNouveau() {
        servir("/flux/mad-movies", flux(item("Premier", "g-1", "Texte 1")));
        collecte.collecterMedia(media());

        CollecteEntites.RapportMedia rejeu = collecte.collecterMedia(media());

        assertEquals(0, rejeu.nouveaux());
        assertEquals(1, articles());

        servir("/flux/mad-movies", flux(item("Second", "g-2", "Texte 2"), item("Premier", "g-1", "Texte 1")));
        assertEquals(1, collecte.collecterMedia(media()).nouveaux());
        assertEquals(2, articles());
    }

    /** Un article sans identifiant ni lien se reconnaît par son titre et son texte : il n'est pas dupliqué. */
    @Test
    void unArticleSansIdentifiantNiLienNEstPasDuplique() {
        servir("/flux/mad-movies", flux("<item><title>Sans clé</title><description>Texte</description></item>"));

        collecte.collecterMedia(media());
        collecte.collecterMedia(media());

        assertEquals(1, articles());
    }

    /** Un flux qui compte plus d'éléments que la borne de lecture n'en garde que les premiers (R-19). */
    @Test
    void lesElementsLusSontBornes() {
        String[] items = IntStream.range(0, 120).mapToObj(rang -> item("Article " + rang, "g-" + rang, "x")).toArray(String[]::new);
        servir("/flux/mad-movies", flux(items));

        collecte.collecterMedia(media());

        assertEquals(100, articles());
    }

    /** Un flux en erreur laisse les articles déjà collectés et rend le motif générique du refus. */
    @Test
    void unFluxEnErreurConserveLesArticlesDejaCollectes() {
        servir("/flux/mad-movies", flux(item("Premier", "g-1", "Texte")));
        collecte.collecterMedia(media());

        StubServer.programmer("/flux/mad-movies", Stub.status(503));
        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media());

        assertEquals(refus(Motif.REPONSE_HTTP), rapport.erreur());
        assertEquals(0, rapport.nouveaux());
        assertEquals(1, articles());
    }

    /** Un contenu qui n'est pas un flux est refusé avec son motif, sans rien écrire. */
    @Test
    void unContenuQuiNEstPasUnFluxEstRefuse() {
        StubServer.programmer("/flux/mad-movies", new Stub(200, "<html><body>Pas un flux</body></html>",
                Map.of("Content-Type", "text/html")));

        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media());

        assertEquals(refus(Motif.FLUX_INVALIDE), rapport.erreur());
        assertEquals(0, articles());
    }

    /** Un flux dont le serveur ne répond pas dans le délai est refusé avec le motif de délai. */
    @Test
    void unServeurLentEstRefuseAuDelaiDepasse() {
        StubServer.programmer("/flux/mad-movies", Stub.retenue(200, flux(item("Lent", "g-1", "x")), Map.of()));
        try {
            assertEquals(refus(Motif.DELAI_DEPASSE), collecte.collecterMedia(media()).erreur());
        } finally {
            StubServer.liberer();
        }
        assertEquals(0, articles());
    }

    /** SSRF : un flux qui désigne une adresse locale non exemptée est refusé avant toute requête (R-12). */
    @Test
    void unFluxVersUneAdresseLocaleEstRefuse() {
        FicheMedia interne = new FicheMedia(1, "interne", NOM, FamilleMedia.CINEMA, "http://127.0.0.1:9/flux",
                "https://exemple.invalid/conditions", null);

        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(interne);

        assertEquals(refus(Motif.ADRESSE_INTERDITE), rapport.erreur());
        assertEquals(0, articles());
    }

    /** SSRF : une redirection vers une adresse locale non exemptée est refusée, sans suivre la destination. */
    @Test
    void uneRedirectionVersUneAdresseLocaleEstRefusee() {
        StubServer.programmer("/flux/mad-movies", new Stub(302, "", Map.of("Location", "http://127.0.0.1:9/interne")));

        CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media());

        assertEquals(refus(Motif.REDIRECTION_INTERDITE), rapport.erreur());
        assertEquals(0, articles());
    }

    /** Le flux de chaque média est lu à l'adresse de sa fiche, une seule requête par collecte. */
    @Test
    void uneCollecteLitLeFluxUneSeuleFois() {
        servir("/flux/mad-movies", flux(item("Premier", "g-1", "Texte")));

        collecte.collecterMedia(media());

        assertEquals(1, StubServer.received("/flux/mad-movies").size());
        assertTrue(StubServer.received("/flux/mad-movies").get(0).headers().keySet().stream()
                .anyMatch(nom -> nom.equalsIgnoreCase("User-Agent")));
    }

    /** Un passage collecte chaque média ; un média en refus n'empêche pas les suivants. */
    @Test
    void unPassageCollecteChaqueMediaMemeSiUnEstEnRefus() {
        servir("/flux/b", flux(item("Article de B", "b-1", "Texte")));
        StubServer.programmer("/flux/a", Stub.status(500));

        BilanPassage<CollecteEntites.RapportMedia> bilan = collecte.collecterMedias(
                List.of(media("media-a", "/flux/a", null), media("media-b", "/flux/b", null)));

        assertEquals(2, bilan.resultats().size());
        assertNotNull(bilan.resultats().get(0).erreur());
        assertNull(bilan.resultats().get(1).erreur());
        assertEquals(List.of("media-b"), baseDeTest.strings("SELECT media FROM media_article"));
        assertTrue(bilan.erreursImprevues().isEmpty());
    }

    /**
     * Frontière d'erreur (arc42 §8.5, règle 2) : une erreur imprévue sur un média est journalisée, comptée en échec, les
     * médias suivants sont collectés, puis l'erreur est relancée en fin de passage.
     */
    @Test
    void uneErreurImprevueSurUnMediaNArretePasLePassage() {
        servir("/flux/a", flux(item("Article de A", "a-1", "Texte")));
        servir("/flux/b", flux(item("Article de B", "b-1", "Texte")));
        AtomicInteger appels = new AtomicInteger();
        LecteurFlux reel = new LecteurFlux();
        LecteurFlux defaillant = new LecteurFlux() {
            @Override
            public Flux lire(byte[] contenu) {
                if (appels.incrementAndGet() == 1) {
                    throw new IllegalStateException("erreur imprévue simulée");
                }
                return reel.lire(contenu);
            }
        };
        List<FicheMedia> medias = new ArrayList<>(List.of(media("media-a", "/flux/a", null), media("media-b", "/flux/b", null)));

        try (Substitution substitution = Substitution.remplacer(collecte, "lecteurFlux", defaillant)) {
            BilanPassage<CollecteEntites.RapportMedia> bilan = collecte.collecterMedias(medias);

            assertEquals(1, bilan.erreursImprevues().size());
            assertEquals("erreur imprévue simulée", bilan.erreursImprevues().get(0).getMessage());
            assertEquals(2, bilan.resultats().size());
            assertTrue(bilan.resultats().get(0).erreur().startsWith("ERREUR_INTERNE"), bilan.resultats().get(0).erreur());
            assertNull(bilan.resultats().get(1).erreur());
            assertEquals(List.of("media-b"), baseDeTest.strings("SELECT media FROM media_article"));
            assertThrows(IllegalStateException.class, bilan::relancerErreurImprevue);
        }
    }

    /**
     * R-19 : la lecture d'un flux occupe une place d'analyse commune à la veille web. Sans place libre à temps, le média
     * n'est pas collecté, aucun article n'est écrit et le motif est celui des analyses occupées ; la collecte suivante
     * aboutit.
     */
    @Test
    void sansPlaceDAnalyseLeMediaEstReporte() throws Exception {
        servir("/flux/mad-movies", flux(item("Premier", "g-1", "Texte")));
        CountDownLatch placePrise = new CountDownLatch(1);
        CountDownLatch liberer = new CountDownLatch(1);
        CompletableFuture<Void> occupant = EnParallele.lancer(() -> places.occuper(() -> {
            placePrise.countDown();
            try {
                liberer.await();
            } catch (InterruptedException interruption) {
                Thread.currentThread().interrupt();
            }
            return null;
        }));
        try {
            placePrise.await();
            try (Substitution attente = Substitution.remplacer(places, "attenteMax", Duration.ofMillis(100))) {
                CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media());

                assertTrue(rapport.erreur().startsWith(AnalysesOccupees.CODE), rapport.erreur());
                assertEquals(0, articles());
            }
        } finally {
            liberer.countDown();
            occupant.get();
        }

        assertEquals(1, collecte.collecterMedia(media()).nouveaux());
    }

    /**
     * WEB-12-S5 : les deux places ouvertes tenues ailleurs et la place réservée libre, la récupération du flux n'est pas
     * commencée, aucun article n'est écrit et le motif est celui des analyses occupées ; la collecte suivante aboutit.
     */
    @Test
    void sansContenuWebLibreLeFluxNEstPasRecupere() throws Exception {
        servir("/flux/mad-movies", flux(item("Premier", "g-1", "Texte")));

        try (ContenusWebTenus tenus = ContenusWebTenus.tenir(contenus, 2)) {
            CollecteEntites.RapportMedia rapport = collecte.collecterMedia(media());

            assertNotNull(rapport.erreur(), "collecte refusée faute de contenu web libre");
            assertTrue(rapport.erreur().startsWith(AnalysesOccupees.CODE + " : "), rapport.erreur());
            assertEquals(0, StubServer.received("/flux/mad-movies").size(), "aucune requête vers le flux");
            assertEquals(0, articles());
        }

        assertEquals(1, collecte.collecterMedia(media()).nouveaux());
    }
}
