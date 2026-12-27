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
import io.restassured.response.ValidatableResponse;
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

    /** Trois pages d'alice, {@code /borne-0} à {@code /borne-2}, dont aucune n'est encore échue. */
    private static List<UUID> troisPages() {
        return IntStream.range(0, 3).mapToObj(rang -> {
            StubServer.programmer("/borne-" + rang, new Stub(200, page("B" + rang), Map.of("Content-Type", HTML)));
            return ajouterPage("alice", "/borne-" + rang);
        }).toList();
    }

    /** Rend échues les sources, la première depuis le plus longtemps. */
    private void rendreEchuesDansLOrdre(List<UUID> sources) {
        for (int rang = 0; rang < sources.size(); rang++) {
            baseDeTest.exec("UPDATE source_web SET prochaine_collecte_le = now() - ? * interval '1 minute' WHERE id = ?",
                    sources.size() - rang, sources.get(rang));
        }
    }

    private static List<UUID> collectees(BilanPassage<CollecteWeb.Rapport> bilan) {
        return bilan.resultats().stream().map(CollecteWeb.Rapport::sourceId).toList();
    }

    /**
     * WEB-19-S1, WEB-19-S2, avec une borne réduite à deux sources : deux sources échues sont toutes collectées ; de trois,
     * les deux plus anciennes le sont, et la dernière reste échue, inchangée, jusqu'au passage suivant.
     */
    @Test
    void web19S1EtS2NombreDeSourcesDUnPassage() {
        assertEquals(200, ClientProxy.unwrap(collecte).sourcesParPassage);
        List<UUID> sources = troisPages();
        List<UUID> deuxPremieres = sources.subList(0, 2);
        UUID derniere = sources.get(2);
        try (Substitution borne = Substitution.remplacer(collecte, "sourcesParPassage", 2)) {
            rendreEchuesDansLOrdre(deuxPremieres);
            assertEquals(deuxPremieres, collectees(collecterMaintenant()), "autant de sources échues que la borne");

            rendreEchuesDansLOrdre(sources);
            String etatAvant = EcheanceDesSources.etat(baseDeTest, derniere);
            int requetesAvant = StubServer.received("/borne-2").size();
            assertEquals(deuxPremieres, collectees(collecterMaintenant()), "au plus sources-par-passage sources");
            assertEquals(etatAvant, EcheanceDesSources.etat(baseDeTest, derniere), "source toujours échue, état inchangé");
            assertEquals(requetesAvant, StubServer.received("/borne-2").size());

            assertEquals(List.of(derniere), collectees(collecterMaintenant()), "reprise au passage suivant");
            assertEquals(requetesAvant + 1, StubServer.received("/borne-2").size());
        }
    }

    /**
     * WEB-20-S1, WEB-20-S2, à la durée livrée : la source atteinte 3 min 59 s après le début du passage est collectée ;
     * celle atteinte à 4 min exactes ne l'est pas, et reste échue, inchangée, comme la suivante, jusqu'au passage suivant.
     */
    @Test
    void web20S1EtS2DureeDUnPassage() {
        assertEquals(Duration.ofMinutes(4), ClientProxy.unwrap(collecte).dureeMaxPassage);
        List<UUID> sources = troisPages();
        List<UUID> restantes = sources.subList(1, 3);
        rendreEchuesDansLOrdre(sources);
        List<String> etatsAvant = restantes.stream().map(id -> EcheanceDesSources.etat(baseDeTest, id)).toList();
        int collecteeAvant = StubServer.received("/borne-0").size();
        int restantesAvant = StubServer.received("/borne-1").size() + StubServer.received("/borne-2").size();
        Instant debut = Instant.parse("2026-11-24T08:00:00Z");

        // Le passage lit l'horloge avant chaque source : 3 min 59 s à la première, 4 min à la deuxième.
        try (Substitution horloge = Substitution.remplacer(collecte, "horloge",
                new HorlogeQuiAvance(debut.plus(Duration.ofMinutes(4)).minusSeconds(1), Duration.ofSeconds(1)))) {
            assertEquals(sources.subList(0, 1), collectees(collecte.collecterSourcesEchues(debut)),
                    "aucune source commencée à la durée maximale");
        }

        assertEquals(collecteeAvant + 1, StubServer.received("/borne-0").size());
        assertEquals(restantesAvant, StubServer.received("/borne-1").size() + StubServer.received("/borne-2").size(),
                "aucune requête vers les sources non commencées");
        assertEquals(etatsAvant, restantes.stream().map(id -> EcheanceDesSources.etat(baseDeTest, id)).toList());
        assertEquals(restantes, collectees(collecterMaintenant()), "reprises au passage suivant");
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

    // ------------------------------------------------------------------ bornes d'un flux (WEB-17, WEB-18, WEB-21)

    private static Stub rss(String elements) {
        return new Stub(200, "<rss version=\"2.0\"><channel><title>t</title>" + elements + "</channel></rss>",
                Map.of("Content-Type", "application/rss+xml"));
    }

    /** Flux de {@code nombre} éléments identiques, qui font une seule actualité. */
    private static Stub fluxLong(int nombre) {
        return rss("<item><title>a</title></item>".repeat(nombre));
    }

    /** Flux d'un élément dont le balisage le plus profond est au niveau {@code profondeur} : l'élément est au niveau 3. */
    private static Stub fluxProfond(int profondeur) {
        return rss("<item><title>a</title>" + "<a>".repeat(profondeur - 3) + "</a>".repeat(profondeur - 3) + "</item>");
    }

    /** Flux de {@code nombre} articles distincts, « {@code serie} 1 » le premier. */
    private static Stub fluxDArticles(String serie, int nombre) {
        return rss(IntStream.rangeClosed(1, nombre)
                .mapToObj(rang -> "<item><title>" + serie + " " + rang + "</title><link>https://blog.exemple.test/" + serie + "/"
                        + rang + "</link></item>")
                .collect(Collectors.joining()));
    }

    private static ValidatableResponse ajouterFlux(String chemin, Stub flux) {
        StubServer.programmer(chemin, flux);
        return Api.enTantQue("alice").contentType(ContentType.JSON)
                .body(Map.of("portee", "PERSONNELLE", "type", "FLUX", "adresse", StubServer.base() + chemin))
                .when().post("/api/v1/veille-web/sources").then();
    }

    private long actualites() {
        return baseDeTest.count("SELECT count(*) FROM actualite");
    }

    private long actualitesDeTitre(String titre) {
        return baseDeTest.count("SELECT count(*) FROM actualite WHERE titre = ?", titre);
    }

    /** Le flux {@code refuse} ne crée aucune source ; {@code admis}, à la même adresse et à la borne exacte, en crée une. */
    private void refuseALAjoutPuisAdmisALaBorne(Stub refuse, String motif, Stub admis) {
        ajouterFlux("/borne-flux", refuse).statusCode(400).body("code", equalTo(motif));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM source_web"));

        ajouterFlux("/borne-flux", admis).statusCode(201).body("etat", equalTo("ACTIVE"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web"));
    }

    /** Une source {@code ACTIVE} d'un article reçoit {@code reponse} à sa collecte : elle passe EN_ERREUR, sans actualité. */
    private void collecteRefusee(Stub reponse, String motif) {
        UUID id = UUID.fromString(ajouterFlux("/collecte-refusee", fluxDArticles("Avant", 1)).statusCode(201)
                .body("etat", equalTo("ACTIVE")).extract().path("id"));
        assertEquals(1, actualites());
        StubServer.programmer("/collecte-refusee", reponse);

        CollecteWeb.Rapport rapport = collecte.collecter(id);

        assertEquals("EN_ERREUR", rapport.etat());
        assertTrue(rapport.erreur().startsWith(motif + " : "), rapport.erreur());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web WHERE id = ? AND etat = 'EN_ERREUR'"
                + " AND derniere_erreur = ?", id, rapport.erreur()));
        assertEquals(1, actualites(), "aucune actualité de plus");
    }

    /** WEB-17-S1, WEB-17-S2, R-19 : un flux de trop d'éléments est refusé à l'ajout, sans source créée. */
    @Test
    void web17S2FluxTropLongRefuseALAjout() {
        refuseALAjoutPuisAdmisALaBorne(fluxLong(10_001), "FLUX_TROP_LONG", fluxLong(10_000));
    }

    @Test
    void web17S3FluxTropLongALaCollecte() {
        collecteRefusee(fluxLong(10_001), "FLUX_TROP_LONG");
    }

    /** WEB-18-S1, WEB-18-S2, R-19 : un flux trop profond est refusé à l'ajout, sans source créée. */
    @Test
    void web18S2FluxTropProfondRefuseALAjout() {
        refuseALAjoutPuisAdmisALaBorne(fluxProfond(513), "FLUX_TROP_PROFOND", fluxProfond(512));
    }

    @Test
    void web18S3FluxTropProfondALaCollecte() {
        collecteRefusee(fluxProfond(513), "FLUX_TROP_PROFOND");
    }

    /** WEB-03-S5 : la source passe EN_ERREUR après cinq redirections suivies, la sixième ne l'étant pas. */
    @Test
    void web03S5SixiemeRedirectionALaCollecte() {
        for (int rang = 1; rang <= 5; rang++) {
            StubServer.programmer("/saut-" + rang, new Stub(302, "", Map.of("Location", StubServer.base() + "/saut-" + (rang + 1))));
        }
        StubServer.programmer("/saut-6", fluxDArticles("Jamais", 1));

        collecteRefusee(new Stub(302, "", Map.of("Location", StubServer.base() + "/saut-1")), "TROP_DE_REDIRECTIONS");

        assertEquals(1, StubServer.received("/saut-5").size(), "cinquième redirection suivie");
        assertEquals(0, StubServer.received("/saut-6").size(), "sixième redirection non suivie");
    }

    /** WEB-03-S6 : un serveur qui se tait passe la source EN_ERREUR à l'échéance, réduite à une seconde par le test. */
    @Test
    void web03S6ServeurMuetALaCollecte() {
        collecteRefusee(Stub.muet("<rss version=\"2.0\">"), "DELAI_DEPASSE");
    }

    /** WEB-21-S1 : à la valeur livrée, un flux de 100 articles est enregistré en entier. */
    @Test
    void web21S1FluxDeCentElementsTousEnregistres() {
        assertEquals(100, ClientProxy.unwrap(collecte).elementsMax);

        ajouterFlux("/cent", fluxDArticles("Annonce", 100)).statusCode(201).body("etat", equalTo("ACTIVE"));

        assertEquals(100, actualites());
        assertEquals(1, actualitesDeTitre("Annonce 100"));
    }

    /** WEB-21-S2 : d'un flux de 101 articles, le cent unième n'est pas enregistré, et la source est créée. */
    @Test
    void web21S2FluxDeCentUnElementsCentEnregistres() {
        ajouterFlux("/cent-un", fluxDArticles("Annonce", 101)).statusCode(201).body("etat", equalTo("ACTIVE"));

        assertEquals(100, actualites());
        assertEquals(1, actualitesDeTitre("Annonce 1"));
        assertEquals(1, actualitesDeTitre("Annonce 100"));
        assertEquals(0, actualitesDeTitre("Annonce 101"));
    }

    /** WEB-21-S3 : même borne à la collecte d'une source dont le flux compte 101 articles nouveaux. */
    @Test
    void web21S3FluxDeCentUnElementsALaCollecte() {
        UUID id = UUID.fromString(ajouterFlux("/grossi", fluxDArticles("Avant", 1)).statusCode(201).extract().path("id"));
        StubServer.programmer("/grossi", fluxDArticles("Nouvelle", 101));

        CollecteWeb.Rapport rapport = collecte.collecter(id);

        assertEquals("ACTIVE", rapport.etat());
        assertEquals(100, rapport.nouvelles());
        assertEquals(101, actualites(), "l'article d'avant et cent nouveaux");
        assertEquals(1, actualitesDeTitre("Nouvelle 100"));
        assertEquals(0, actualitesDeTitre("Nouvelle 101"));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM source_web WHERE id = ? AND etat = 'ACTIVE'", id));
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

    /**
     * WEB-15-S2 : une même adresse écrite autrement (casse, fragment) ne contourne pas l'unicité ; le port par défaut est
     * éprouvé par {@code DeduplicationTest}, le serveur simulé n'écoutant pas sur le port 80.
     */
    @Test
    void web15S2MemeAdresseEcriteAutrement() {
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
