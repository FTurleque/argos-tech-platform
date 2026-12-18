package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.tmdb.ClientTmdb;
import io.argos.ingestion.tmdb.EtatTmdb;
import io.argos.observabilite.BilanPassage;
import io.argos.testsupport.Api;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.ReglagesDeSources;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Collecte planifiée des entités suivies auprès de TMDB (ENT-05, ENT-06, ENT-07, ENT-10) : une fois par entité pour toute
 * l'instance, sorties par pays et type avec l'historique des reports, disponibilités repérées à la première observation,
 * bandes-annonces en liens, crédits par fonction. Les réponses sont celles de {@code fixtures/tmdb} ou composées par le
 * test, servies par le serveur simulé.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class CollecteSortiesTest {

    private static final String FILM = "tmdb-film:9101";
    private static final Instant MARS = Instant.parse("2026-03-01T09:00:00Z");
    private static final Instant DECEMBRE = Instant.parse("2026-12-03T09:00:00Z");
    private static final String CHEMIN_FILM = "/tmdb/3/movie/9101";

    @Inject
    TestDb baseDeTest;

    @Inject
    CollecteSorties collecte;

    @Inject
    EvenementsEntites evenements;

    @Inject
    StockOeuvres reel;

    private HorlogeReglable horloge;
    private Substitution substitution;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        horloge = new HorlogeReglable(MARS, ZoneOffset.UTC);
        substitution = Substitution.remplacer(collecte, "horloge", horloge);
        Api.compte("ines");
        Api.compte("paul");
    }

    @AfterEach
    void rendre() {
        substitution.close();
        StubServer.reset();
    }

    private static String fixture(String nom) {
        try {
            return Files.readString(Path.of("src/test/resources/fixtures/tmdb", nom), StandardCharsets.UTF_8);
        } catch (IOException illisible) {
            throw new IllegalStateException(nom, illisible);
        }
    }

    private static void programmer(String chemin, String fixture) {
        StubServer.programmer("/tmdb/3" + chemin, Stub.succes(fixture(fixture)));
    }

    private static String sortieDeFilm(String pays, int type, String date) {
        return "{\"iso_3166_1\":\"" + pays + "\",\"release_dates\":[{\"type\":" + type + ",\"release_date\":\"" + date
                + "T00:00:00.000Z\"}]}";
    }

    /** Film dont les sorties sont celles données, sans vidéo ni offre. */
    private static void filmAvecSorties(String... sorties) {
        StubServer.programmer(CHEMIN_FILM, Stub.succes("{\"id\":9101,\"title\":\"Le Film Factice\",\"release_dates\":{\"results\":["
                + String.join(",", sorties) + "]}}"));
    }

    private void entite(String identifiant, String type, String nom) {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES (?, split_part(?, ':', 1), ?, ?, now())
                ON CONFLICT (identifiant) DO NOTHING
                """, identifiant, identifiant, type, nom);
    }

    private void suivre(String compte, String identifiant, String type, String nom) {
        entite(identifiant, type, nom);
        Api.enTantQue(compte).contentType(ContentType.JSON)
                .body("{\"scope\":\"PERSONAL\",\"filters\":[{\"type\":\"ENTITE\",\"value\":\"" + identifiant
                        + "\"}],\"channel\":\"in_app\",\"frequency\":\"daily\",\"mandatory\":false}")
                .when().post("/api/v1/subscriptions").then().statusCode(201);
    }

    private List<String> evenements() {
        return baseDeTest.strings("""
                SELECT entite || ' ' || pays || ' ' || type_sortie || ' ' || date_sortie || ' ' || statut
                FROM entite_evenement ORDER BY entite, pays, date_sortie, type_sortie
                """);
    }

    /** ENT-10-S1 : deux abonnés au même film, une seule requête de détail adressée à TMDB. */
    @Test
    void ent10S1DeuxAbonnesUneSeuleRequeteDeDetail() {
        suivre("ines", FILM, "FILM", "Le Film Factice");
        suivre("paul", FILM, "FILM", "Le Film Factice");
        programmer("/movie/9101", "film-9101.json");

        CollecteSorties.Rapport rapport = collecte.collecter();

        assertEquals(1, StubServer.received(CHEMIN_FILM).size());
        assertEquals(1, rapport.oeuvres());
        assertEquals(0, rapport.echecs());
        assertEquals(null, rapport.interruption());
    }

    /** Une entité qu'aucun abonnement ne désigne n'est pas collectée. */
    @Test
    void uneEntiteSansAbonnementNEstPasCollectee() {
        entite(FILM, "FILM", "Le Film Factice");
        programmer("/movie/9101", "film-9101.json");

        assertEquals(0, collecte.collecter().oeuvres());
        assertEquals(List.of(), StubServer.received("/tmdb/3"));
    }

    /** ENT-05 : une ligne par pays et type de sortie, avec le nom du type et le statut d'après la date du jour. */
    @Test
    void lesSortiesSontEnregistreesParPaysEtParType() {
        suivre("ines", FILM, "FILM", "Le Film Factice");
        programmer("/movie/9101", "film-9101.json");

        collecte.collecter();

        assertEquals(List.of(
                "tmdb-film:9101 FR SALLE_LIMITEE 2026-03-05 ANNONCE",
                "tmdb-film:9101 FR SALLE 2026-03-12 ANNONCE",
                "tmdb-film:9101 FR NUMERIQUE 2026-06-01 ANNONCE",
                "tmdb-film:9101 US SALLE 2026-03-12 ANNONCE"), evenements());
    }

    /** Une sortie dont la date est passée est « passée ». */
    @Test
    void uneSortieDejaPasseeEstPassee() {
        suivre("ines", FILM, "FILM", "Le Film Factice");
        filmAvecSorties(sortieDeFilm("FR", 3, "2026-03-12"));
        horloge.regler(Instant.parse("2026-03-13T09:00:00Z"));

        collecte.collecter();

        assertEquals(List.of("tmdb-film:9101 FR SALLE 2026-03-12 PASSE"), evenements());
    }

    /** ENT-05-S1 : la collecte suivante indique le 16 avril ; l'événement est reporté et l'historique garde le 12 mars. */
    @Test
    void ent05S1UnReportEstConserveDansLHistorique() {
        suivre("ines", FILM, "FILM", "Le Film Factice");
        filmAvecSorties(sortieDeFilm("FR", 3, "2026-03-12"));
        collecte.collecter();
        filmAvecSorties(sortieDeFilm("FR", 3, "2026-04-16"));
        horloge.avancer(Duration.ofDays(1));

        collecte.collecter();

        assertEquals(List.of("tmdb-film:9101 FR SALLE 2026-04-16 REPORTE"), evenements());
        assertEquals(List.of("2026-03-12 2026-04-16"),
                baseDeTest.strings("SELECT date_avant || ' ' || date_apres FROM entite_evenement_historique"));
        String statut = evenements.lire(List.of(IdentifiantEntite.analyser(FILM).orElseThrow()),
                new OptionsSuivi(java.util.EnumSet.of(FamilleEvenement.SORTIES), "FR",
                        java.util.EnumSet.noneOf(FonctionPersonne.class), java.util.EnumSet.noneOf(FormatEdition.class)))
                .get(0).statut();
        assertEquals("REPORTE", statut);
    }

    /** Une collecte rejouée sans changement n'écrit aucun historique et garde le statut « reportée » tant que la date est future. */
    @Test
    void uneCollecteRejoueeNeChangeRien() {
        suivre("ines", FILM, "FILM", "Le Film Factice");
        filmAvecSorties(sortieDeFilm("FR", 3, "2026-03-12"));
        collecte.collecter();
        filmAvecSorties(sortieDeFilm("FR", 3, "2026-04-16"));
        collecte.collecter();

        collecte.collecter();

        assertEquals(List.of("tmdb-film:9101 FR SALLE 2026-04-16 REPORTE"), evenements());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_evenement_historique"));
    }

    /** Une sortie qui disparaît de la réponse de TMDB est retirée (DC-4) ; les autres restent. */
    @Test
    void uneSortieRetireeDeLaSourceEstRetiree() {
        suivre("ines", FILM, "FILM", "Le Film Factice");
        filmAvecSorties(sortieDeFilm("FR", 3, "2026-03-12"), sortieDeFilm("US", 3, "2026-03-12"));
        collecte.collecter();
        filmAvecSorties(sortieDeFilm("FR", 3, "2026-03-12"));

        collecte.collecter();

        assertEquals(List.of("tmdb-film:9101 FR SALLE 2026-03-12 ANNONCE", "tmdb-film:9101 US SALLE 2026-03-12 RETIRE"),
                evenements());
    }

    /** ENT-06-S1 : « repéré le » garde la première observation ; une offre disparue est retirée, puis repérée de nouveau. */
    @Test
    void ent06S1UneDisponibiliteEstRepereeLaPremiereFois() {
        suivre("ines", FILM, "FILM", "Le Film Factice");
        horloge.regler(DECEMBRE);
        programmer("/movie/9101", "film-9101.json");
        collecte.collecter();
        assertEquals(5, baseDeTest.count("SELECT count(*) FROM entite_disponibilite"));
        assertEquals(List.of("2026-12-03T09:00:00Z"), baseDeTest.strings("""
                SELECT DISTINCT to_char(repere_le AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') FROM entite_disponibilite
                """));

        horloge.regler(Instant.parse("2026-12-10T09:00:00Z"));
        StubServer.programmer(CHEMIN_FILM, Stub.succes("{\"title\":\"Le Film Factice\",\"watch/providers\":{\"results\":{\"FR\":"
                + "{\"flatrate\":[{\"provider_id\":8,\"provider_name\":\"Plateforme Factice\"}]}}}}"));
        collecte.collecter();

        assertEquals(List.of("FR 8 FLATRATE 2026-12-03T09:00:00Z 2026-12-10T09:00:00Z"), baseDeTest.strings("""
                SELECT pays || ' ' || fournisseur || ' ' || offre || ' '
                    || to_char(repere_le AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') || ' '
                    || to_char(vu_le AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') FROM entite_disponibilite
                """));

        horloge.regler(Instant.parse("2026-12-11T09:00:00Z"));
        StubServer.programmer(CHEMIN_FILM, Stub.succes("{\"title\":\"Le Film Factice\",\"watch/providers\":{\"results\":{}}}"));
        collecte.collecter();
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_disponibilite"));

        horloge.regler(Instant.parse("2026-12-12T09:00:00Z"));
        programmer("/movie/9101", "film-9101.json");
        collecte.collecter();
        assertEquals(List.of("2026-12-12T09:00:00Z"), baseDeTest.strings("""
                SELECT DISTINCT to_char(repere_le AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') FROM entite_disponibilite
                """));
    }

    /**
     * Une réponse valide qui n'a pas certains blocs (sorties, offres, vidéos absentes) ne retire rien : seule une liste
     * présente, même vide, retire ce qui ne s'y trouve plus.
     */
    @Test
    void uneReponseSansBlocsNeRetireRien() {
        suivre("ines", FILM, "FILM", "Le Film Factice");
        programmer("/movie/9101", "film-9101.json");
        collecte.collecter();
        long sorties = baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE statut <> 'RETIRE'");
        long offres = baseDeTest.count("SELECT count(*) FROM entite_disponibilite");
        long videos = baseDeTest.count("SELECT count(*) FROM entite_video");
        assertTrue(sorties > 0 && offres > 0 && videos > 0);

        StubServer.programmer(CHEMIN_FILM, Stub.succes("{\"id\":9101,\"title\":\"Le Film Factice\"}"));
        collecte.collecter();

        assertEquals(sorties, baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE statut <> 'RETIRE'"));
        assertEquals(offres, baseDeTest.count("SELECT count(*) FROM entite_disponibilite"));
        assertEquals(videos, baseDeTest.count("SELECT count(*) FROM entite_video"));
    }

    /** Deux dates pour un même pays et type, dans un ordre qui change : aucun report fictif, aucun historique. */
    @Test
    void uneSortieDeMemeCleDansUnOrdreQuiChangeNeCreeAucunReport() {
        suivre("ines", FILM, "FILM", "Le Film Factice");
        String tot = "{\"type\":3,\"release_date\":\"2026-03-12T00:00:00.000Z\"}";
        String tard = "{\"type\":3,\"release_date\":\"2026-09-30T00:00:00.000Z\"}";
        for (String ordre : List.of(tot + "," + tard, tard + "," + tot, tot + "," + tard)) {
            filmAvecSorties("{\"iso_3166_1\":\"FR\",\"release_dates\":[" + ordre + "]}");
            collecte.collecter();
        }

        assertEquals(List.of("tmdb-film:9101 FR SALLE 2026-03-12 ANNONCE"), evenements());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_evenement_historique"));
    }

    /**
     * Une erreur imprévue sur une entité (ici une défaillance du stock) est comptée en échec et relancée en fin de passage ;
     * les entités suivantes sont collectées (arc42 §8.5, règle 2).
     */
    @Test
    void uneErreurImprevueSurUneEntiteNArretePasLesSuivantes() {
        suivre("ines", "tmdb-film:9100", "FILM", "Film en défaut");
        suivre("ines", FILM, "FILM", "Le Film Factice");
        StubServer.programmer("/tmdb/3/movie/9100", Stub.succes("{\"title\":\"Film en défaut\"}"));
        programmer("/movie/9101", "film-9101.json");
        StockOeuvres defaillant = new StockOeuvres() {
            @Override
            void enregistrer(IdentifiantEntite entite, io.argos.ingestion.tmdb.DonneesTmdb.Oeuvre oeuvre, Instant instant) {
                if (entite.texte().equals("tmdb-film:9100")) {
                    throw new IllegalStateException("défaillance de test");
                }
                reel.enregistrer(entite, oeuvre, instant);
            }
        };

        try (Substitution stock = Substitution.remplacer(collecte, "stock", defaillant)) {
            BilanPassage<CollecteSorties.Rapport> bilan = collecte.collecterAvecBilan();

            assertEquals(1, bilan.resultats().get(0).echecs());
            assertEquals(1, bilan.resultats().get(0).oeuvres());
            assertEquals(1, bilan.erreursImprevues().size());
            assertTrue(baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE entite = 'tmdb-film:9101'") > 0);
            assertThrows(IllegalStateException.class, collecte::collecter);
        }
    }

    /**
     * Une panne d'accès aux données sur une entité (ici une écriture refusée par la base) est journalisée et comptée en
     * échec : les entités suivantes sont collectées.
     */
    @Test
    void uneEcritureRefuseeParLaBaseNArretePasLesSuivantes() {
        suivre("ines", "tmdb-film:9100", "FILM", "Film refusé par la base");
        suivre("ines", FILM, "FILM", "Le Film Factice");
        StubServer.programmer("/tmdb/3/movie/9100", Stub.succes("{\"title\":\"Film refusé\",\"release_dates\":{\"results\":["
                + sortieDeFilm("FR", 3, "2026-03-12") + "]}}"));
        programmer("/movie/9101", "film-9101.json");
        baseDeTest.exec("""
                CREATE FUNCTION refuser_film_9100() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                    IF NEW.entite = 'tmdb-film:9100' THEN RAISE EXCEPTION 'écriture refusée pour le test'; END IF;
                    RETURN NEW;
                END $$
                """);
        baseDeTest.exec("CREATE TRIGGER refuser_film_9100 BEFORE INSERT ON entite_evenement FOR EACH ROW"
                + " EXECUTE FUNCTION refuser_film_9100()");
        try {
            BilanPassage<CollecteSorties.Rapport> bilan = collecte.collecterAvecBilan();

            assertEquals(1, bilan.resultats().get(0).echecs());
            assertEquals(1, bilan.resultats().get(0).oeuvres());
            assertTrue(baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE entite = 'tmdb-film:9101'") > 0);
        } finally {
            baseDeTest.exec("DROP TRIGGER refuser_film_9100 ON entite_evenement");
            baseDeTest.exec("DROP FUNCTION refuser_film_9100()");
        }
    }

    /** Un parent collecté (collection d'un univers suivi) est daté comme ses œuvres : la conservation de 90 jours le garde. */
    @Test
    void unParentCollecteParUnUniversEstDate() {
        suivre("ines", "univers:alien", "UNIVERS", "Alien");
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le, suivie_le)
                VALUES ('tmdb-collection:8091', 'tmdb-collection', 'COLLECTION', 'Alien (saga)', now(), '2025-01-01T00:00:00Z')
                """);
        programmer("/collection/8091", "collection-9401.json");
        programmer("/movie/9101", "film-9101.json");
        programmer("/movie/348", "film-9101.json");

        collecte.collecter();

        assertEquals(List.of("2026-03-01T09:00:00Z"), baseDeTest.strings("""
                SELECT to_char(suivie_le AT TIME ZONE 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS"Z"') FROM entite
                WHERE identifiant = 'tmdb-collection:8091'
                """));
    }

    /** Au-delà du plafond de liens, l'équipe (réalisation, scénario, composition) est gardée avant les rôles d'acteur. */
    @Test
    void lePlafondDeLiensGardeLEquipeAvantLesRoles() {
        suivre("ines", "tmdb-personne:9301", "PERSONNE", "Alex Factice");
        StringBuilder acteurs = new StringBuilder();
        for (int rang = 1; rang <= CollecteSorties.LIENS_MAX + 100; rang++) {
            acteurs.append(rang == 1 ? "" : ",").append("{\"media_type\":\"movie\",\"id\":").append(20000 + rang)
                    .append(",\"title\":\"Film ").append(rang).append("\",\"character\":\"X\"}");
        }
        StubServer.programmer("/tmdb/3/person/9301/combined_credits", Stub.succes("{\"cast\":[" + acteurs + "],\"crew\":["
                + "{\"media_type\":\"movie\",\"id\":9102,\"title\":\"Réalisé\",\"job\":\"Director\"},"
                + "{\"media_type\":\"movie\",\"id\":9103,\"title\":\"Composé\",\"job\":\"Composer\"}]}"));

        collecte.collecter();

        assertEquals(CollecteSorties.LIENS_MAX, baseDeTest.count("SELECT count(*) FROM entite_lien"));
        assertEquals(List.of("tmdb-film:9102", "tmdb-film:9103"), baseDeTest.strings(
                "SELECT enfant FROM entite_lien WHERE fonction IN ('REALISATION', 'COMPOSITION') ORDER BY enfant"));
    }

    /** Tâche 3.5 : les bandes-annonces sont des liens externes construits par Argos, jamais des images ni des intégrations. */
    @Test
    void lesBandesAnnoncesSontDesLiensExternes() {
        suivre("ines", FILM, "FILM", "Le Film Factice");
        programmer("/movie/9101", "film-9101.json");

        collecte.collecter();

        assertEquals(List.of("YouTube AbC_123-xyz https://www.youtube.com/watch?v=AbC_123-xyz",
                "Vimeo 123456789 https://vimeo.com/123456789"), baseDeTest.strings("""
                SELECT site || ' ' || cle || ' ' || lien FROM entite_video ORDER BY publie_le DESC
                """));
    }

    /** ENT-07 : les crédits d'une personne suivie sont enregistrés avec leur fonction, et chaque œuvre est lue une fois. */
    @Test
    void lesCreditsSontEnregistresAvecLeurFonction() {
        suivre("ines", "tmdb-personne:9301", "PERSONNE", "Alex Factice");
        programmer("/person/9301/combined_credits", "credits-9301.json");
        programmer("/movie/9101", "film-9101.json");
        programmer("/tv/9201", "serie-9201.json");

        CollecteSorties.Rapport rapport = collecte.collecter();

        assertEquals(List.of(
                "tmdb-film:9101 DOUBLAGE", "tmdb-film:9101 INTERPRETATION", "tmdb-film:9102 REALISATION",
                "tmdb-film:9102 SCENARIO", "tmdb-film:9103 COMPOSITION", "tmdb-serie:9201 INTERPRETATION"),
                baseDeTest.strings("SELECT enfant || ' ' || fonction FROM entite_lien WHERE parent = 'tmdb-personne:9301'"
                        + " ORDER BY enfant, fonction"));
        assertEquals(1, StubServer.received(CHEMIN_FILM).size());
        assertEquals(1, StubServer.received("/tmdb/3/tv/9201").size());
        assertEquals(List.of("Autre Film Factice"), baseDeTest.strings("SELECT nom FROM entite WHERE identifiant = 'tmdb-film:9102'"));
        assertEquals(2, rapport.oeuvres());
        assertEquals(2, rapport.echecs());
    }

    /** Une œuvre créditée disparue des crédits n'est plus liée à la personne. */
    @Test
    void uneOeuvreRetireeDesCreditsEstDelieeDeLaPersonne() {
        suivre("ines", "tmdb-personne:9301", "PERSONNE", "Alex Factice");
        programmer("/person/9301/combined_credits", "credits-9301.json");
        collecte.collecter();
        StubServer.programmer("/tmdb/3/person/9301/combined_credits", Stub.succes("{\"cast\":[],\"crew\":[{\"media_type\":\"movie\","
                + "\"id\":9102,\"title\":\"Autre Film Factice\",\"job\":\"Director\"}]}"));

        collecte.collecter();

        assertEquals(List.of("tmdb-film:9102 REALISATION"),
                baseDeTest.strings("SELECT enfant || ' ' || fonction FROM entite_lien WHERE parent = 'tmdb-personne:9301'"));
    }

    /** ENT-04-S1 : un univers se collecte par ses membres (collection puis ses films, œuvre citée directement). */
    @Test
    void unUniversSeCollecteParSesMembres() {
        suivre("ines", "univers:alien", "UNIVERS", "Alien");
        programmer("/collection/8091", "collection-9401.json");
        programmer("/movie/9101", "film-9101.json");
        programmer("/movie/348", "film-9101.json");

        CollecteSorties.Rapport rapport = collecte.collecter();

        assertEquals(List.of("tmdb-film:9101", "tmdb-film:9105"),
                baseDeTest.strings("SELECT enfant FROM entite_lien WHERE parent = 'tmdb-collection:8091' ORDER BY enfant"));
        assertEquals(1, StubServer.received("/tmdb/3/movie/348").size());
        assertEquals(1, StubServer.received(CHEMIN_FILM).size());
        assertEquals(2, rapport.oeuvres());
    }

    /** Une erreur de TMDB sur une œuvre ne ferme pas le passage : les œuvres suivantes sont collectées. */
    @Test
    void uneErreurDeTmdbNArretePasLePassage() {
        suivre("ines", "tmdb-film:9100", "FILM", "Film en panne");
        suivre("ines", FILM, "FILM", "Le Film Factice");
        StubServer.programmer("/tmdb/3/movie/9100", Stub.status(500));
        programmer("/movie/9101", "film-9101.json");

        CollecteSorties.Rapport rapport = collecte.collecter();

        assertEquals(1, rapport.oeuvres());
        assertEquals(1, rapport.echecs());
        assertEquals(null, rapport.interruption());
        assertTrue(baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE entite = 'tmdb-film:9101'") > 0);
    }

    /** Une clé refusée ou un débit atteint interrompt le passage : le reste est reporté à la collecte suivante. */
    @Test
    void uneCleRefuseeInterromptLePassage() {
        suivre("ines", "tmdb-film:9100", "FILM", "Film refusé");
        suivre("ines", FILM, "FILM", "Le Film Factice");
        StubServer.programmer("/tmdb/3/movie/9100", Stub.status(401));
        programmer("/movie/9101", "film-9101.json");

        CollecteSorties.Rapport rapport = collecte.collecter();

        assertEquals("REFUSEE", rapport.interruption());
        assertEquals(0, rapport.oeuvres());
        assertEquals(List.of(), StubServer.received(CHEMIN_FILM));
    }

    /** Sans clé d'API, la collecte est inactive : aucune requête ne part. */
    @Test
    void sansCleLaCollecteEstInactive() {
        suivre("ines", FILM, "FILM", "Le Film Factice");
        ClientTmdb sansCle = new ClientTmdb(ReglagesDeSources.tmdb(StubServer.base() + "/tmdb/3", Optional.empty()).configuration(),
                horloge, new EtatTmdb());

        try (Substitution client = Substitution.remplacer(collecte, "client", sansCle)) {
            CollecteSorties.Rapport rapport = collecte.collecter();

            assertEquals("CLE_ABSENTE", rapport.interruption());
        }
        assertEquals(List.of(), StubServer.received("/tmdb/3"));
    }
}
