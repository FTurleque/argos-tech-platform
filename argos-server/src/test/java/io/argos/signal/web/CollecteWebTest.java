package io.argos.signal.web;

import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.web.LecteurFlux;
import io.argos.ingestion.web.RecuperateurWeb;
import io.argos.testsupport.Api;
import io.argos.testsupport.EnParallele;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;
import io.argos.commun.RegleViolee;
import io.quarkus.arc.ClientProxy;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.argos.ingestion.web.LecteurPage;
import io.argos.observabilite.BilanPassage;
import io.argos.testsupport.DataSourceEnPanne;
import io.argos.testsupport.DonneesIncompressibles;
import io.argos.testsupport.Substitution;

/**
 * Collecte web : sérialisation de la collecte d'une même source, bornes d'un passage du
 * planificateur, état cohérent après l'échec de la première collecte et forme canonique des
 * adresses (constats de relecture du changement {@code collecter-veille-rss-web}).
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class CollecteWebTest {

    private static final Duration ATTENTE_MAX = Duration.ofSeconds(5);
    /** Octets aléatoires au-delà de la taille maximale : la forme compressée d'un gzip aléatoire reste au-dessus d'elle. */
    private static final int MARGE_AU_DELA_DE_LA_BORNE_OCTETS = 1024 * 1024;

    static final String HTML = "text/html; charset=utf-8";

    @ConfigProperty(name = "argos.veille-web.taille-max-octets")
    long tailleMax;

    @Inject
    TestDb baseDeTest;

    @Inject
    CollecteWeb collecte;

    @Inject
    Clock horlogeDuServeur;

    private BilanPassage<CollecteWeb.Rapport> collecterMaintenant() {
        return collecte.collecterSourcesEchues(horlogeDuServeur.instant());
    }

    @Inject
    StockActualites stock;

    @Inject
    LecteurPage lecteurPage;

    @Inject
    DataSource sourceDeDonnees;

    /** R-19, WEB-12 : la lecture rendue après le jeton ne garde que les éléments retenus, pas le reste du flux lu. */
    @Test
    void lectureDUnFluxNeGardeQueSesPremiersElements() {
        String articles = IntStream.range(0, 150)
                .mapToObj(rang -> "<item><title>Article " + rang + "</title><guid>g-" + rang + "</guid></item>")
                .collect(Collectors.joining());
        byte[] octets = ("<?xml version=\"1.0\"?><rss version=\"2.0\"><channel><title>Gros flux</title>" + articles
                + "</channel></rss>").getBytes(StandardCharsets.UTF_8);

        CollecteWeb.Lecture lecture = collecte.lireSousPlace(SourceWeb.FLUX,
                new RecuperateurWeb.Contenu(URI.create("https://flux.exemple.test/"), "application/rss+xml", octets));

        assertEquals(100, lecture.elements().size());
        // List.copyOf rend la liste elle-même quand elle est déjà une liste immuable propre, et copie une vue (subList),
        // immuable elle aussi mais qui retient tous les éléments lus.
        assertSame(lecture.elements(), List.copyOf(lecture.elements()), "liste propre aux éléments gardés, sans vue du flux lu");
    }

    @BeforeEach
    void reset() {
        baseDeTest.reset();
    }

    private static String page(String texte) {
        return "<html><head><title>Notes</title></head><body><p>" + texte + "</p></body></html>";
    }

    private static UUID ajouterPage(String user, String chemin) {
        return UUID.fromString(Api.enTantQue(user).contentType(ContentType.JSON)
                .body(Map.of("portee", "PERSONNELLE", "type", "PAGE", "adresse", StubServer.base() + chemin))
                .when().post("/api/v1/veille-web/sources").then().statusCode(201).extract().path("id"));
    }

    private void rendreEchue(UUID id) {
        EcheanceDesSources.rendreEchue(baseDeTest, id);
    }

    /** Gzip de données incompressibles dont la forme compressée dépasse la taille maximale de la veille web. */
    private Stub gzipTropVolumineux() throws IOException {
        byte[] compresse = DonneesIncompressibles.enGzip(
                DonneesIncompressibles.octets(Math.toIntExact(tailleMax + MARGE_AU_DELA_DE_LA_BORNE_OCTETS)));
        return new Stub(200, "", Map.of("Content-Type", "application/atom+xml", "Content-Encoding", "gzip"), false, compresse);
    }

    /** WEB-10-S1 : une source dont le contenu compressé dépasse la taille maximale passe EN_ERREUR, motif de taille. */
    @Test
    void collecteDUnContenuGzipTropVolumineuxLaissePasserLaSourceEnErreurDeTaille() throws Exception {
        StubServer.programmer("/gros", new Stub(200, page("Avant"), Map.of("Content-Type", HTML)));
        UUID id = ajouterPage("alice", "/gros");
        StubServer.programmer("/gros", gzipTropVolumineux());

        CollecteWeb.Rapport rapport = collecte.collecter(id);

        assertEquals("EN_ERREUR", rapport.etat());
        assertEquals("CONTENU_TROP_VOLUMINEUX : Le contenu dépasse la taille maximale acceptée.", rapport.erreur());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web WHERE id = ? AND etat = 'EN_ERREUR'"
                + " AND derniere_erreur LIKE 'CONTENU_TROP_VOLUMINEUX%'", id));
    }

    /** WEB-10-S2 : l'ajout d'une adresse au contenu compressé trop volumineux est refusé, aucune source n'est créée. */
    @Test
    void ajoutDUnContenuGzipTropVolumineuxRefuseSansCreerDeSource() throws Exception {
        StubServer.programmer("/gros-ajout", gzipTropVolumineux());

        Api.enTantQue("alice").contentType(ContentType.JSON)
                .body(Map.of("portee", "PERSONNELLE", "type", "FLUX", "adresse", StubServer.base() + "/gros-ajout"))
                .when().post("/api/v1/veille-web/sources").then()
                .statusCode(400).body("code", equalTo("CONTENU_TROP_VOLUMINEUX"));

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM source_web"));
    }

    /** Après un report sans place d'analyse, la source retrouve la prochaine collecte lue avant le report. */
    @Test
    void prochaineCollecteRetablieApresUnReport() {
        StubServer.programmer("/report", new Stub(200, page("A"), Map.of("Content-Type", HTML)));
        UUID id = ajouterPage("alice", "/report");
        rendreEchue(id);
        Instant avant = stock.prochaineCollecte(id).orElseThrow();
        Instant reportee = stock.reporter(id, Duration.ofHours(1));

        assertTrue(stock.retablir(id, avant, reportee));

        assertEquals(avant, stock.prochaineCollecte(id).orElseThrow());
    }

    /** Une reprogrammation survenue entre le report et le rétablissement n'est pas écrasée. */
    @Test
    void prochaineCollecteReprogrammeeEntreTempsNEstPasEcrasee() {
        StubServer.programmer("/reprogramme", new Stub(200, page("A"), Map.of("Content-Type", HTML)));
        UUID id = ajouterPage("alice", "/reprogramme");
        rendreEchue(id);
        Instant avant = stock.prochaineCollecte(id).orElseThrow();
        Instant reportee = stock.reporter(id, Duration.ofHours(1));
        Instant reprogrammee = stock.reporter(id, Duration.ofHours(2));

        assertFalse(stock.retablir(id, avant, reportee));

        assertEquals(reprogrammee, stock.prochaineCollecte(id).orElseThrow());
    }

    // ------------------------------------------------------------------ course sur une même page

    /**
     * Une collecte à la demande et le planificateur lancés pendant une collecte en cours de la même
     * page : ni l'une ni l'autre ne la collecte en parallèle, et le changement de la page ne produit
     * qu'une actualité.
     */
    @Test
    void collecteDUneMemeSourceSerialisee() throws Exception {
        StubServer.programmer("/course", new Stub(200, page("Version 1.0"), Map.of("Content-Type", HTML)));
        UUID id = ajouterPage("alice", "/course");
        StubServer.programmer("/course", Stub.retenue(200, page("Version 1.1"), Map.of("Content-Type", HTML)));
        rendreEchue(id);

        int requetes = StubServer.received("/course").size();
        CompletableFuture<CollecteWeb.Rapport> premiere = EnParallele.lancer(() -> collecte.collecter(id));
        // La requête vers la page est émise par la collecte réservée : sa réception prouve que la collecte est en cours.
        EnParallele.attendre(premiere, ATTENTE_MAX, () -> StubServer.received("/course").size() > requetes);

        RegleViolee refus = assertThrows(RegleViolee.class, () -> collecte.collecter(id));
        assertEquals("COLLECTE_EN_COURS", refus.code());
        Api.enTantQue("alice").when().post("/api/v1/veille-web/sources/" + id + "/collectes").then()
                .statusCode(409).body("code", equalTo("COLLECTE_EN_COURS"));
        rendreEchue(id);
        assertEquals(List.of(), collecterMaintenant().resultats(), "source en cours ignorée par le planificateur");

        StubServer.liberer();
        CollecteWeb.Rapport rapport = premiere.get(10, TimeUnit.SECONDS);
        assertEquals("ACTIVE", rapport.etat());
        assertEquals(1, rapport.nouvelles());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM actualite WHERE type = 'CHANGEMENT_PAGE'"));
        // Le verrou est libéré : la source est de nouveau collectable, sans nouveau changement.
        assertEquals(0, collecte.collecter(id).nouvelles());
    }

    /** Le planificateur ne collecte que les sources échues ; une collecte repousse l'échéance. */
    @Test
    void planificateurNeCollecteQueLesSourcesEchues() {
        StubServer.programmer("/echeance", new Stub(200, page("A"), Map.of("Content-Type", HTML)));
        UUID id = ajouterPage("alice", "/echeance");
        assertEquals(List.of(), collecterMaintenant().resultats());
        rendreEchue(id);
        assertEquals(1, collecterMaintenant().resultats().size());
        assertEquals(List.of(), collecterMaintenant().resultats(), "prochaine collecte repoussée d'une heure");
    }

    /** Horloge qui avance d'un pas à chaque lecture : le passage voit le temps s'écouler sans attente réelle. */
    private static final class HorlogeQuiAvance extends Clock {

        private final Instant depart;
        private final Duration pas;
        private final AtomicLong lectures = new AtomicLong();

        HorlogeQuiAvance(Instant depart, Duration pas) {
            this.depart = depart;
            this.pas = pas;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId fuseau) {
            return this;
        }

        @Override
        public Instant instant() {
            return depart.plus(pas.multipliedBy(lectures.getAndIncrement()));
        }
    }

    // ------------------------------------------------------------------ bornes d'un passage

    @Test
    void passageBorneEnNombreEtEnDuree() {
        for (int indice = 0; indice < 3; indice++) {
            StubServer.programmer("/borne" + indice, new Stub(200, page("B" + indice), Map.of("Content-Type", HTML)));
            rendreEchue(ajouterPage("alice", "/borne" + indice));
        }
        CollecteWeb instance = ClientProxy.unwrap(collecte);
        int sourcesParPassage = instance.sourcesParPassage;
        Duration dureeMax = instance.dureeMaxPassage;
        Clock horloge = instance.horloge;
        try {
            instance.sourcesParPassage = 2;
            assertEquals(2, collecterMaintenant().resultats().size(), "au plus sources-par-passage sources");

            instance.sourcesParPassage = 200;
            instance.dureeMaxPassage = Duration.ofMinutes(4);
            // Chaque lecture de l'horloge avance de 3 minutes : la deuxième source dépasserait la durée.
            instance.horloge = new HorlogeQuiAvance(Instant.parse("2026-11-24T08:00:00Z"), Duration.ofMinutes(3));
            baseDeTest.exec("UPDATE source_web SET prochaine_collecte_le = now() - interval '1 minute'");
            // L'instant de début est la première lecture de cette horloge.
            assertEquals(1, collecte.collecterSourcesEchues(instance.horloge.instant()).resultats().size(),
                    "aucune source commencée après la durée maximale");
            assertEquals(2, baseDeTest.count("SELECT count(*) FROM source_web WHERE prochaine_collecte_le <= now()"),
                    "sources restantes toujours échues, reprises au passage suivant");
        } finally {
            instance.sourcesParPassage = sourcesParPassage;
            instance.dureeMaxPassage = dureeMax;
            instance.horloge = horloge;
        }
    }

    /** La fin d'un passage se calcule depuis l'instant de début reçu, non depuis la lecture de l'horloge. */
    @Test
    void finDePassageCalculeeDepuisLInstantRecu() {
        StubServer.programmer("/instant", new Stub(200, page("Instant"), Map.of("Content-Type", HTML)));
        rendreEchue(ajouterPage("alice", "/instant"));
        CollecteWeb instance = ClientProxy.unwrap(collecte);
        Clock horlogeInitiale = instance.horloge;
        Instant maintenant = Instant.parse("2026-12-08T10:00:00Z");
        try {
            instance.horloge = Clock.fixed(maintenant, ZoneOffset.UTC);

            assertEquals(List.of(),
                    collecte.collecterSourcesEchues(maintenant.minus(instance.dureeMaxPassage).minusSeconds(1)).resultats(),
                    "durée maximale écoulée depuis l'instant reçu : aucune source commencée");
            assertEquals(1, collecte.collecterSourcesEchues(maintenant).resultats().size(),
                    "durée maximale non écoulée depuis l'instant reçu : la source échue est collectée");
        } finally {
            instance.horloge = horlogeInitiale;
        }
    }

    // ------------------------------------------------------------------ première collecte

    /**
     * Une première collecte qui échoue à l'enregistrement, après l'insertion, laisse la source EN_ERREUR avec le motif
     * générique. Un titre porteur du caractère nul est refusé par la base : la panne d'accès aux données est celle de
     * l'enregistrement.
     */
    @Test
    void premiereCollecteEnEchecLaisseLaSourceEnErreur() {
        UUID alice = Api.compte("alice");
        UUID id = UUID.randomUUID();
        baseDeTest.exec("""
                INSERT INTO source_web (id, portee, proprietaire_id, type, adresse, libelle, cree_par)
                VALUES ('%1$s', 'PERSONNELLE', '%2$s', 'FLUX', 'https://exemple.test/flux', 'Flux', '%2$s')
                """.formatted(id, alice));
        CollecteWeb.Lecture illisibleParLaBase = new CollecteWeb.Lecture("Flux", null, List.of(new LecteurFlux.ElementFlux(
                "urn:1", "titre\0nul", "https://exemple.test/1", "texte", Instant.parse("2026-11-24T08:00:00Z"))), null);

        CollecteWeb.Rapport rapport;
        try (StockActualites.Verrou verrou = stock.verrouiller(id).orElseThrow()) {
            rapport = collecte.premiereCollecte(id, illisibleParLaBase);
        }

        assertEquals("EN_ERREUR", rapport.etat());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web WHERE id = ? AND etat = 'EN_ERREUR'"
                + " AND echecs_consecutifs = 1 AND derniere_erreur = ?"
                + " AND prochaine_collecte_le = derniere_collecte_le + interval '1 hour'",
                id, "ERREUR_INTERNE : la collecte a été interrompue."));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM actualite"));
    }

    /** R-19 : un flux de trop d'éléments est refusé à l'ajout, sans source créée. */
    @Test
    void fluxDeTropDElementsRefuseALAjout() {
        String items = "<item><title>a</title></item>".repeat(10_001);
        StubServer.programmer("/geant", new Stub(200, "<rss version=\"2.0\"><channel><title>t</title>" + items + "</channel></rss>",
                Map.of("Content-Type", "application/rss+xml")));

        Api.enTantQue("alice").contentType(ContentType.JSON)
                .body(Map.of("portee", "PERSONNELLE", "type", "FLUX", "adresse", StubServer.base() + "/geant"))
                .when().post("/api/v1/veille-web/sources").then().statusCode(400).body("code", equalTo("FLUX_TROP_LONG"));

        assertEquals(0, baseDeTest.count("SELECT count(*) FROM source_web"));
    }

    // ------------------------------------------------------------------ frontière d'erreur d'une source (arc42 §8.5)

    /**
     * EXP-24-S1, EXP-24-S3 : une erreur imprévue à l'intégration d'une source la passe EN_ERREUR avec un motif
     * générique et la reporte ; la source suivante est collectée, l'erreur relancée, et la source fautive n'est pas
     * reprise avant la fin de son report.
     */
    @Test
    void exp24S1SourceEnErreurImprevueReporteeSansBloquerLesAutres() {
        StubServer.programmer("/fautive", new Stub(200, page("Version 1.0"), Map.of("Content-Type", HTML)));
        StubServer.programmer("/saine", new Stub(200, page("Version 1.0"), Map.of("Content-Type", HTML)));
        UUID fautive = ajouterPage("alice", "/fautive");
        UUID saine = ajouterPage("alice", "/saine");
        StubServer.programmer("/fautive", new Stub(200, page("Version 1.1"), Map.of("Content-Type", HTML)));
        StubServer.programmer("/saine", new Stub(200, page("Version 1.1"), Map.of("Content-Type", HTML)));
        baseDeTest.exec("UPDATE source_web SET prochaine_collecte_le = now() - interval '2 minutes' WHERE id = ?", fautive);
        rendreEchue(saine);
        IllegalArgumentException imprevue = new IllegalArgumentException("détail interne simulé");
        LecteurPage reel = Substitution.reel(lecteurPage);
        LecteurPage doublure = new LecteurPage() {
            @Override
            public Instantane lire(byte[] contenu, String typeContenu, String adresse) {
                if (adresse.endsWith("/fautive")) {
                    throw imprevue;
                }
                return reel.lire(contenu, typeContenu, adresse);
            }
        };

        try (Substitution substitution = Substitution.remplacer(collecte, "lecteurPage", doublure)) {
            BilanPassage<CollecteWeb.Rapport> bilan = collecterMaintenant();

            assertEquals(List.of("EN_ERREUR", "ACTIVE"), bilan.resultats().stream().map(CollecteWeb.Rapport::etat).toList());
            assertSame(imprevue, assertThrows(IllegalArgumentException.class, bilan::relancerErreurImprevue));
            int requetes = StubServer.received("/fautive").size();
            rendreEchue(saine);
            assertEquals(List.of(saine), collecterMaintenant().resultats().stream()
                    .map(CollecteWeb.Rapport::sourceId).toList(), "source fautive non reprise avant la fin de son report");
            assertEquals(requetes, StubServer.received("/fautive").size());
        }
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM actualite WHERE type = 'CHANGEMENT_PAGE'"), "seconde source");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web WHERE id = ? AND etat = 'EN_ERREUR'"
                + " AND derniere_erreur = 'ERREUR_INTERNE : la collecte a été interrompue.' AND echecs_consecutifs = 1"
                + " AND prochaine_collecte_le = derniere_collecte_le + interval '1 hour'", fautive));
    }

    /**
     * EXP-24-S4 : une panne d'accès aux données à la prise du verrou de la première source la passe EN_ERREUR et la
     * reporte ; la source suivante est collectée et le bilan ne retient aucune erreur.
     */
    @Test
    void exp24S4SourceEnPanneReporteeSansErreurRetenue() {
        StubServer.programmer("/en-panne", new Stub(200, page("Version 1.0"), Map.of("Content-Type", HTML)));
        StubServer.programmer("/saine", new Stub(200, page("Version 1.0"), Map.of("Content-Type", HTML)));
        UUID enPanne = ajouterPage("alice", "/en-panne");
        UUID saine = ajouterPage("alice", "/saine");
        StubServer.programmer("/saine", new Stub(200, page("Version 1.1"), Map.of("Content-Type", HTML)));
        baseDeTest.exec("UPDATE source_web SET prochaine_collecte_le = now() - interval '2 minutes' WHERE id = ?", enPanne);
        rendreEchue(saine);

        try (Substitution substitution = Substitution.remplacer(stock, "dataSource",
                DataSourceEnPanne.premiereConnexionEnPanne(sourceDeDonnees))) {
            BilanPassage<CollecteWeb.Rapport> bilan = collecterMaintenant();

            assertEquals(List.of("EN_ERREUR", "ACTIVE"), bilan.resultats().stream().map(CollecteWeb.Rapport::etat).toList());
            assertEquals(List.of(), bilan.erreursImprevues());
        }
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM actualite WHERE type = 'CHANGEMENT_PAGE'"), "seconde source");
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web WHERE id = ? AND etat = 'EN_ERREUR'"
                + " AND derniere_erreur = 'ERREUR_INTERNE : la collecte a été interrompue.' AND echecs_consecutifs = 1", enPanne));
    }

    // ------------------------------------------------------------------ forme canonique des adresses

    /** Une même adresse écrite autrement (casse, fragment) ne contourne pas l'unicité. */
    @Test
    void uniciteSurLAdresseCanonique() {
        StubServer.programmer("/unique.xml", new Stub(200, """
                <?xml version="1.0" encoding="utf-8"?>
                <feed xmlns="http://www.w3.org/2005/Atom"><title>U</title><id>urn:u</id><updated>2026-11-15T10:00:00Z</updated></feed>
                """, Map.of("Content-Type", "application/atom+xml")));
        String base = StubServer.base();
        String variante = base.replace("http://localhost", "HTTP://LOCALHOST") + "/unique.xml#haut";
        Api.enTantQue("alice").contentType(ContentType.JSON)
                .body(Map.of("portee", "PERSONNELLE", "type", "FLUX", "adresse", base + "/unique.xml"))
                .when().post("/api/v1/veille-web/sources").then().statusCode(201)
                .body("adresse", equalTo(base + "/unique.xml"));
        Api.enTantQue("alice").contentType(ContentType.JSON)
                .body(Map.of("portee", "PERSONNELLE", "type", "FLUX", "adresse", variante))
                .when().post("/api/v1/veille-web/sources").then().statusCode(409).body("code", equalTo("SOURCE_EXISTANTE"));
        assertTrue(baseDeTest.count("SELECT count(*) FROM source_web") == 1);
    }
}
