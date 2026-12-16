package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.RetryPolicy;
import io.argos.ingestion.Sleeper;
import io.argos.ingestion.musicbrainz.CacheMusicBrainz;
import io.argos.ingestion.musicbrainz.ClientMusicBrainz;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz;
import io.argos.ingestion.musicbrainz.EtatMusicBrainz;
import io.argos.ingestion.musicbrainz.ParametresMusicBrainz;
import io.argos.observabilite.BilanPassage;
import io.argos.testsupport.Api;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.ReglagesDeSources;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;

/**
 * Collecte planifiée des artistes et des labels suivis auprès de MusicBrainz (ENT-13 à ENT-17) : nouveaux groupes de parutions
 * restitués, nouvelles éditions d'un groupe connu restituées selon les options, participations et crédits avec leur rôle,
 * parutions d'un label sans déduction par un sous-label non daté, première collecte enregistrée sans restitution, une seule
 * lecture par entité quel que soit le nombre d'abonnés, reprise sans perte après un 503, passage borné à une heure et jauge
 * des entités non commencées (ENT-20). Les réponses sont composées par le test (structure de la documentation de
 * MusicBrainz), servies par le serveur simulé : aucun appel au service réel.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class CollecteMusiqueTest {

    private static final String RACINE = "/musicbrainz/ws/2";
    private static final String ARTISTE = "11111111-1111-4111-8111-111111111111";
    private static final String AUTRE_ARTISTE = "22222222-2222-4222-8222-222222222222";
    private static final String TROISIEME_ARTISTE = "33333333-3333-4333-8333-333333333333";
    private static final String PRODUCTEUR = "77777777-7777-4777-8777-777777777777";
    private static final String LABEL = "44444444-4444-4444-8444-444444444444";
    private static final String SOUS_LABEL = "55555555-5555-4555-8555-555555555555";
    private static final String SECOND_LABEL = "66666666-6666-4666-8666-666666666666";
    private static final String ALBUM = "a0000000-0000-4000-8000-000000000001";
    private static final String MINI_ALBUM = "a0000000-0000-4000-8000-000000000002";
    private static final String SINGLE = "a0000000-0000-4000-8000-000000000003";
    private static final String ALBUM_INVITE = "a0000000-0000-4000-8000-000000000004";
    private static final String NOUVEL_ALBUM = "a0000000-0000-4000-8000-000000000005";
    private static final String EDITION_CD = "b0000000-0000-4000-8000-000000000001";
    private static final String EDITION_VINYLE = "b0000000-0000-4000-8000-000000000002";
    private static final String EDITION_CASSETTE = "b0000000-0000-4000-8000-000000000003";
    private static final String NOUVELLE_EDITION_VINYLE = "b0000000-0000-4000-8000-000000000004";
    private static final String EDITION_DU_NOUVEL_ALBUM = "b0000000-0000-4000-8000-000000000005";
    private static final String EDITION_BELGE = "b0000000-0000-4000-8000-000000000006";
    private static final String EDITION_MONDIALE = "b0000000-0000-4000-8000-000000000007";
    private static final String COMPTE = "ines";
    private static final Instant MARS = Instant.parse("2026-03-01T09:00:00Z");
    private static final Stub SERVICE_LIMITE = new Stub(503, "", Map.of("Retry-After", "0"));
    private static final Stub AUCUN_GROUPE = Stub.succes(
            "{\"release-group-count\":0,\"release-group-offset\":0,\"release-groups\":[]}");

    @Inject
    TestDb baseDeTest;

    @Inject
    CollecteMusique collecte;

    @Inject
    EvenementsEntites evenements;

    @Inject
    EtatMusicBrainz etat;

    @Inject
    StockMusique reel;

    @Inject
    Sleeper sommeil;

    @Inject
    CacheMusicBrainz cache;

    @Inject
    MeterRegistry registre;

    private HorlogeReglable horloge;
    private Substitution substitution;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        horloge = new HorlogeReglable(MARS, ZoneOffset.UTC);
        substitution = Substitution.remplacer(collecte, "horloge", horloge);
        Api.compte(COMPTE);
        Api.compte("paul");
    }

    @AfterEach
    void rendre() {
        substitution.close();
        StubServer.reset();
    }

    // --- Réponses factices -------------------------------------------------------------------------------------------

    private static String adresse(String chemin, String parametres) {
        return RACINE + chemin + "?" + parametres + "&fmt=json";
    }

    private static String credit(String artiste) {
        return "{\"name\":\"x\",\"joinphrase\":\"\",\"artist\":{\"id\":\"" + artiste + "\",\"name\":\"x\"}}";
    }

    /** Groupe de parutions ; le premier artiste donné est l'artiste principal. */
    private static String groupe(String mbid, String titre, String type, String date, String... artistes) {
        return "{\"id\":\"" + mbid + "\",\"title\":\"" + titre + "\",\"primary-type\":\"" + type + "\",\"first-release-date\":\""
                + date + "\",\"artist-credit\":[" + Arrays.stream(artistes).map(CollecteMusiqueTest::credit)
                        .collect(Collectors.joining(",")) + "]}";
    }

    private static String edition(String mbid, String groupe, String date, String pays, String support, String label) {
        String labels = label == null ? "" : "{\"label\":{\"id\":\"" + LABEL + "\",\"name\":\"" + label + "\"}}";
        String media = support == null ? "" : "{\"format\":\"" + support.replace("\"", "\\\"") + "\"}";
        return "{\"id\":\"" + mbid + "\",\"title\":\"Édition\",\"date\":\"" + date + "\",\"country\":\"" + pays
                + "\",\"release-group\":{\"id\":\"" + groupe + "\",\"title\":\"Groupe\",\"primary-type\":\"Album\"},"
                + "\"label-info\":[" + labels + "],\"media\":[" + media + "]}";
    }

    private static void programmerIdentite(String genre, String mbid, String nom) {
        StubServer.programmer(adresse("/" + genre + "/" + mbid, "inc=aliases"), Stub.succes(
                "{\"id\":\"" + mbid + "\",\"name\":\"" + nom + "\",\"aliases\":[]}"));
    }

    private static void programmerGroupes(String artiste, String... groupes) {
        StubServer.programmer(adresse("/release-group", "artist=" + artiste + "&inc=artist-credits&limit=100&offset=0"),
                Stub.succes("{\"release-group-count\":" + groupes.length + ",\"release-group-offset\":0,\"release-groups\":["
                        + String.join(",", groupes) + "]}"));
    }

    private static void programmerEditions(String parametre, String mbid, String... editions) {
        StubServer.programmer(adresse("/release", parametre + "=" + mbid + "&inc=release-groups+labels+media&limit=100&offset=0"),
                Stub.succes("{\"release-count\":" + editions.length + ",\"release-offset\":0,\"releases\":["
                        + String.join(",", editions) + "]}"));
    }

    private static void programmerCredits(String artiste, String... relations) {
        StubServer.programmer(adresse("/artist/" + artiste, "inc=release-rels"), Stub.succes("{\"id\":\"" + artiste
                + "\",\"name\":\"x\",\"relations\":[" + String.join(",", relations) + "]}"));
    }

    private static String relation(String type, String edition) {
        return "{\"type\":\"" + type + "\",\"target-type\":\"release\",\"direction\":\"forward\",\"release\":{\"id\":\""
                + edition + "\",\"title\":\"x\"}}";
    }

    private static void programmerGroupeDeLEdition(String edition, String groupe) {
        StubServer.programmer(adresse("/release/" + edition, "inc=release-groups"), Stub.succes("{\"id\":\"" + edition
                + "\",\"title\":\"x\",\"release-group\":{\"id\":\"" + groupe + "\",\"title\":\"Album d'un autre\","
                + "\"primary-type\":\"Album\",\"first-release-date\":\"2026-04-10\"}}"));
    }

    /** Un artiste dont MusicBrainz ne connaît encore rien : aucun groupe, aucune édition, aucun crédit. */
    private static void programmerArtisteVide(String mbid, String nom) {
        programmerIdentite("artist", mbid, nom);
        programmerGroupes(mbid);
        programmerEditions("artist", mbid);
        programmerCredits(mbid);
    }

    private static String[] groupesConnus() {
        return new String[] {
            groupe(ALBUM, "Premier Album Factice", "Album", "1991-09-24", ARTISTE),
            groupe(MINI_ALBUM, "Mini Album Factice", "EP", "1992-11", ARTISTE),
            groupe(SINGLE, "Titre Seul Factice", "Single", "", ARTISTE),
            groupe(ALBUM_INVITE, "Album Invité Factice", "Album", "2026-03-20", AUTRE_ARTISTE, ARTISTE) };
    }

    private static String[] editionsConnues() {
        return new String[] {
            edition(EDITION_CD, ALBUM, "1991-09-24", "US", "CD", "Disques Factices"),
            edition(EDITION_VINYLE, ALBUM, "2026-06-01", "XW", "12\" Vinyl", "Disques Factices"),
            edition(EDITION_CASSETTE, MINI_ALBUM, "1992-11", "FR", "Cassette", null) };
    }

    private static String[] avec(String[] existants, String... ajouts) {
        return java.util.stream.Stream.concat(Arrays.stream(existants), Arrays.stream(ajouts)).toArray(String[]::new);
    }

    /** L'artiste du premier passage : trois groupes à lui, un où il est invité, trois éditions. */
    private static void programmerArtisteConnu() {
        programmerIdentite("artist", ARTISTE, "Nirvana");
        programmerGroupes(ARTISTE, groupesConnus());
        programmerEditions("artist", ARTISTE, editionsConnues());
        programmerCredits(ARTISTE);
    }

    /** Ce que MusicBrainz sait de l'artiste au second passage : un nouvel album, et deux éditions vinyle nouvelles. */
    private static void programmerArtisteAvecNouveautes() {
        programmerGroupes(ARTISTE, avec(groupesConnus(),
                groupe(NOUVEL_ALBUM, "Nouvel Album Factice", "Album", "2026-04-17", ARTISTE)));
        programmerEditions("artist", ARTISTE, avec(editionsConnues(),
                edition(NOUVELLE_EDITION_VINYLE, ALBUM, "2026-05-22", "FR", "12\" Vinyl", "Disques Factices"),
                edition(EDITION_DU_NOUVEL_ALBUM, NOUVEL_ALBUM, "2026-04-17", "FR", "12\" Vinyl", "Disques Factices")));
    }

    // --- Données de base et lectures ----------------------------------------------------------------------------------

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

    private void suivreArtiste(String mbid, String nom) {
        suivre(COMPTE, "mb-artiste:" + mbid, "ARTISTE", nom);
    }

    private List<String> lignes() {
        return baseDeTest.strings("""
                SELECT entite || ' ' || type_evenement || ' ' || type_sortie || ' ' || reference || ' ' || role || ' ' || pays
                       || ' ' || date_sortie || ' ' || precision_date || ' ' || statut || ' ' || restitue
                FROM entite_evenement ORDER BY entite, type_evenement, reference, role, pays
                """);
    }

    private static OptionsSuivi options(TypeEntite type, List<String> familles, List<String> formats, String territoire) {
        return OptionsSuivi.lire(type, familles, territoire, null, formats);
    }

    private static OptionsSuivi parDefaut() {
        return OptionsSuivi.lire(TypeEntite.ARTISTE, null, null, null, null);
    }

    private List<ElementEntite> parutionsRestituees(String identifiant, OptionsSuivi options) {
        return evenements.lire(List.of(IdentifiantEntite.analyser(identifiant).orElseThrow()), options).stream()
                .filter(element -> element.type() == ElementEntite.Type.PARUTION).toList();
    }

    /** Nature, titre, date, format, label et rôle de chaque parution, triés. */
    private static List<String> resume(List<ElementEntite> elements) {
        return elements.stream().map(element -> {
            ElementEntite.Parution parution = element.parution();
            return parution.nature() + " " + parution.titre() + " " + element.date() + " " + parution.format() + " "
                    + parution.label() + " " + parution.role();
        }).sorted().toList();
    }

    private void passerAuLendemain() {
        horloge.avancer(Duration.ofDays(1));
    }

    // --- ENT-13, ENT-14 : groupes de parutions et éditions ------------------------------------------------------------

    /**
     * ENT-13 : la première collecte d'un artiste enregistre tout son catalogue sans rien restituer ; un groupe de parutions
     * que MusicBrainz ajoute ensuite est restitué avec son type et sa date. Une date incomplète est complétée au premier jour
     * avec sa précision, une date absente est celle du jour d'observation.
     */
    @Test
    void ent13S1UnNouvelAlbumEstRestitueApresLaPremiereCollecteSansRestitution() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();

        CollecteMusique.Rapport premiere = collecte.collecter();

        assertEquals(1, premiere.entites());
        assertEquals(0, premiere.echecs());
        assertEquals(null, premiere.interruption());
        String artiste = "mb-artiste:" + ARTISTE;
        assertEquals(List.of(
                artiste + " EDITION EDITION " + EDITION_CD + "  US 1991-09-24 JOUR PASSE false",
                artiste + " EDITION EDITION " + EDITION_VINYLE + "  XW 2026-06-01 JOUR ANNONCE false",
                artiste + " EDITION EDITION " + EDITION_CASSETTE + "  FR 1992-11-01 MOIS PASSE false",
                artiste + " PARTICIPATION ALBUM " + ALBUM_INVITE + " INVITE XW 2026-03-20 JOUR ANNONCE false",
                artiste + " PARUTION ALBUM " + ALBUM + "  XW 1991-09-24 JOUR PASSE false",
                artiste + " PARUTION EP " + MINI_ALBUM + "  XW 1992-11-01 MOIS PASSE false",
                artiste + " PARUTION SINGLE " + SINGLE + "  XW 2026-03-01 JOUR ANNONCE false"), lignes());
        OptionsSuivi tout = options(TypeEntite.ARTISTE, List.of("ACTUALITES", "PARUTIONS", "REEDITIONS", "PARTICIPATIONS"),
                List.of("VINYLE"), "FR");
        assertEquals(List.of(), parutionsRestituees(artiste, tout));

        programmerArtisteAvecNouveautes();
        passerAuLendemain();
        collecte.collecter();

        List<ElementEntite> nouveaux = parutionsRestituees(artiste, parDefaut());
        assertEquals(List.of("PARUTION Nouvel Album Factice 2026-04-17 null null null"), resume(nouveaux));
        assertEquals("ALBUM", nouveaux.get(0).parution().genre());
        assertEquals("XW", nouveaux.get(0).pays());
        assertEquals("ANNONCE", nouveaux.get(0).statut());
    }

    /** ENT-13-S2 : seule une édition d'un groupe connu apparaît ; avec les options par défaut, rien n'est restitué. */
    @Test
    void ent13S2UneNouvelleEditionSeuleNeRestitueRien() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerEditions("artist", ARTISTE, avec(editionsConnues(),
                edition(NOUVELLE_EDITION_VINYLE, ALBUM, "2026-05-22", "FR", "12\" Vinyl", "Disques Factices")));
        passerAuLendemain();

        collecte.collecter();

        assertEquals(List.of(), parutionsRestituees("mb-artiste:" + ARTISTE, parDefaut()));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE restitue AND type_evenement = 'EDITION'"));
    }

    /** ENT-14-S1 : avec le format vinyle, la nouvelle édition vinyle d'un album connu est restituée avec son format et son label. */
    @Test
    void ent14S1LeFormatChoisiFaitRestituerLaNouvelleEdition() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerArtisteAvecNouveautes();
        passerAuLendemain();

        collecte.collecter();

        OptionsSuivi vinyle = options(TypeEntite.ARTISTE, null, List.of("VINYLE"), "FR");
        assertEquals(List.of("EDITION Édition 2026-05-22 VINYLE Disques Factices null",
                "PARUTION Nouvel Album Factice 2026-04-17 null null null"),
                resume(parutionsRestituees("mb-artiste:" + ARTISTE, vinyle)));
        OptionsSuivi cassette = options(TypeEntite.ARTISTE, null, List.of("CASSETTE"), "FR");
        assertEquals(List.of("PARUTION Nouvel Album Factice 2026-04-17 null null null"),
                resume(parutionsRestituees("mb-artiste:" + ARTISTE, cassette)));
    }

    /** ENT-14 : « Rééditions » restitue toute nouvelle édition d'un groupe connu, quel que soit son format. */
    @Test
    void ent14LesReeditionsRestituentToutesLesNouvellesEditionsDUnGroupeConnu() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerArtisteAvecNouveautes();
        passerAuLendemain();
        collecte.collecter();

        OptionsSuivi reeditions = options(TypeEntite.ARTISTE, List.of("PARUTIONS", "REEDITIONS"), null, "FR");

        assertEquals(List.of("EDITION Édition 2026-05-22 VINYLE Disques Factices null",
                "PARUTION Nouvel Album Factice 2026-04-17 null null null"),
                resume(parutionsRestituees("mb-artiste:" + ARTISTE, reeditions)),
                "l'édition du nouvel album n'est pas une réédition : le groupe était inconnu au passage qui l'a vue");
    }

    /** Un groupe et ses éditions vus pour la première fois au même passage : seul le groupe est une nouvelle parution. */
    @Test
    void lesEditionsDUnNouveauGroupeNeSontPasDesReeditions() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerArtisteAvecNouveautes();
        passerAuLendemain();

        collecte.collecter();

        assertEquals("false", baseDeTest.string("SELECT restitue::text FROM entite_evenement WHERE reference = ?",
                EDITION_DU_NOUVEL_ALBUM));
        assertEquals("true", baseDeTest.string("SELECT restitue::text FROM entite_evenement WHERE reference = ?",
                NOUVELLE_EDITION_VINYLE));
    }

    /** Le territoire borne les éditions : une édition d'un autre pays n'est pas restituée, une édition mondiale l'est. */
    @Test
    void leTerritoireBorneLesEditionsRestituees() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerEditions("artist", ARTISTE, avec(editionsConnues(),
                edition(NOUVELLE_EDITION_VINYLE, ALBUM, "2026-05-22", "FR", "12\" Vinyl", "Disques Factices"),
                edition(EDITION_BELGE, ALBUM, "2026-05-23", "BE", "12\" Vinyl", "Disques Factices"),
                edition(EDITION_MONDIALE, ALBUM, "2026-05-24", "XW", "Digital Media", null)));
        passerAuLendemain();
        collecte.collecter();

        List<String> pays = parutionsRestituees("mb-artiste:" + ARTISTE,
                options(TypeEntite.ARTISTE, List.of("REEDITIONS"), null, "BE")).stream().map(ElementEntite::pays).sorted()
                .toList();

        assertEquals(List.of("BE", "XW"), pays);
    }

    /** INV-5, INV-6 : rejouer la collecte sans changement n'écrit aucun doublon et ne restitue rien de plus. */
    @Test
    void uneCollecteRejoueeNEcritAucunDoublon() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerArtisteAvecNouveautes();
        collecte.collecter();
        List<String> apres = lignes();

        collecte.collecter();
        collecte.collecter();

        assertEquals(apres, lignes());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE restitue"
                + " AND type_evenement = 'PARUTION'"));
    }

    /** Une date corrigée met à jour l'événement sans nouvelle alerte : la date change, rien n'est restitué en plus. */
    @Test
    void uneDateCorrigeeMetAJourLEvenementSansNouvelleAlerte() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerArtisteAvecNouveautes();
        collecte.collecter();
        programmerGroupes(ARTISTE, avec(groupesConnus(),
                groupe(NOUVEL_ALBUM, "Nouvel Album Factice", "Album", "2026-05-08", ARTISTE)));

        collecte.collecter();

        assertEquals("2026-05-08", baseDeTest.string("SELECT date_sortie::text FROM entite_evenement WHERE reference = ?"
                + " AND type_evenement = 'PARUTION'", NOUVEL_ALBUM));
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite_evenement_historique"));
        assertEquals(1, parutionsRestituees("mb-artiste:" + ARTISTE, parDefaut()).size());
    }

    /** Une date absente de MusicBrainz reste celle du jour d'observation : les passages suivants ne la déplacent pas. */
    @Test
    void uneDateAbsenteResteCelleDuJourDObservation() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        passerAuLendemain();
        horloge.avancer(Duration.ofDays(30));

        collecte.collecter();

        assertEquals("2026-03-01", baseDeTest.string("SELECT date_sortie::text FROM entite_evenement WHERE reference = ?",
                SINGLE));
    }

    // --- ENT-15 : participations et crédits ---------------------------------------------------------------------------

    /**
     * ENT-15-S1 : un album d'un autre artiste qui crédite le producteur lui est restitué avec le rôle « production », à
     * condition d'avoir coché « Participations et crédits » ; la première collecte n'a rien restitué.
     */
    @Test
    void ent15S1UnCreditDeProductionEstRestituAvecSonRole() {
        suivre("paul", "mb-artiste:" + PRODUCTEUR, "ARTISTE", "Producteur Factice");
        programmerArtisteVide(PRODUCTEUR, "Producteur Factice");
        collecte.collecter();
        OptionsSuivi credits = options(TypeEntite.ARTISTE, List.of("PARTICIPATIONS"), null, "FR");
        assertEquals(List.of(), parutionsRestituees("mb-artiste:" + PRODUCTEUR, credits));

        String production = "e0000000-0000-4000-8000-000000000001";
        String arrangement = "e0000000-0000-4000-8000-000000000002";
        String composition = "e0000000-0000-4000-8000-000000000003";
        String photographie = "e0000000-0000-4000-8000-000000000004";
        programmerCredits(PRODUCTEUR, relation("producer", production), relation("arranger", arrangement),
                relation("composer", composition), relation("photographer", photographie));
        programmerGroupeDeLEdition(production, "f0000000-0000-4000-8000-000000000001");
        programmerGroupeDeLEdition(arrangement, "f0000000-0000-4000-8000-000000000002");
        programmerGroupeDeLEdition(composition, "f0000000-0000-4000-8000-000000000003");
        passerAuLendemain();

        collecte.collecter();

        assertEquals(List.of(
                "PARTICIPATION Album d'un autre 2026-04-10 null null ARRANGEMENT",
                "PARTICIPATION Album d'un autre 2026-04-10 null null COMPOSITION",
                "PARTICIPATION Album d'un autre 2026-04-10 null null PRODUCTION"),
                resume(parutionsRestituees("mb-artiste:" + PRODUCTEUR, credits)));
        assertEquals(List.of(), parutionsRestituees("mb-artiste:" + PRODUCTEUR, parDefaut()),
                "décochées par défaut : rien sans l'option");
        assertEquals(0, StubServer.received(RACINE + "/release/" + photographie).size(),
                "une relation autre que production, composition ou arrangement n'est pas suivie");
    }

    /** Des crédits illisibles ne privent pas l'artiste de ses parutions : elles sont écrites, les crédits sont ignorés. */
    @Test
    void desCreditsIllisiblesNEmpechentPasLEcritureDesParutions() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        collecte.collecter();
        programmerArtisteAvecNouveautes();
        StubServer.programmer(adresse("/artist/" + ARTISTE, "inc=release-rels"), Stub.succes("[]"));
        passerAuLendemain();

        CollecteMusique.Rapport rapport = collecte.collecter();

        assertEquals(1, rapport.entites());
        assertEquals(0, rapport.echecs());
        assertEquals(List.of("PARUTION Nouvel Album Factice 2026-04-17 null null null"),
                resume(parutionsRestituees("mb-artiste:" + ARTISTE, parDefaut())));
    }

    /** Un groupe sans titre est écarté de la page : le parcours n'attend pas pour autant une page que la source n'a pas. */
    @Test
    void unePageDontUnElementEstEcarteNeDecalePasLeParcours() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerIdentite("artist", ARTISTE, "Nirvana");
        StubServer.programmer(adresse("/release-group", "artist=" + ARTISTE + "&inc=artist-credits&limit=100&offset=0"),
                Stub.succes("{\"release-group-count\":2,\"release-group-offset\":0,\"release-groups\":["
                        + groupe(ALBUM, "Premier Album Factice", "Album", "1991-09-24", ARTISTE)
                        + ",{\"id\":\"" + SINGLE + "\",\"primary-type\":\"Single\"}]}"));
        programmerEditions("artist", ARTISTE);
        programmerCredits(ARTISTE);

        CollecteMusique.Rapport rapport = collecte.collecter();

        assertEquals(1, rapport.entites());
        assertEquals(0, rapport.echecs());
        assertEquals(1, StubServer.received(RACINE + "/release-group").size(), "une seule page lue");
    }

    /** Une participation en tant qu'invité d'un album qu'un autre artiste signe : restituée avec le rôle « invité ». */
    @Test
    void unAlbumOuLArtisteEstInviteEstUneParticipation() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteVide(ARTISTE, "Nirvana");
        collecte.collecter();
        programmerGroupes(ARTISTE, groupe(ALBUM_INVITE, "Album Invité Factice", "Album", "2026-03-20", AUTRE_ARTISTE, ARTISTE));
        passerAuLendemain();

        collecte.collecter();

        assertEquals(List.of("PARTICIPATION Album Invité Factice 2026-03-20 null null INVITE"), resume(parutionsRestituees(
                "mb-artiste:" + ARTISTE, options(TypeEntite.ARTISTE, List.of("PARTICIPATIONS"), null, "FR"))));
        assertEquals(List.of(), parutionsRestituees("mb-artiste:" + ARTISTE, parDefaut()));
    }

    // --- ENT-16 : labels ----------------------------------------------------------------------------------------------

    private static void programmerSousLabels(String... relations) {
        StubServer.programmer(adresse("/label/" + LABEL, "inc=label-rels"), Stub.succes("{\"id\":\"" + LABEL
                + "\",\"name\":\"Disques Factices\",\"relations\":[" + String.join(",", relations) + "]}"));
    }

    private static String sousLabel(String mbid, String debut, String fin) {
        return "{\"type\":\"label ownership\",\"direction\":\"forward\",\"target-type\":\"label\",\"begin\":"
                + (debut == null ? "null" : "\"" + debut + "\"") + ",\"end\":" + (fin == null ? "null" : "\"" + fin + "\"")
                + ",\"label\":{\"id\":\"" + mbid + "\",\"name\":\"Sous-label\"}}";
    }

    /** Premier passage d'un label dont MusicBrainz ne connaît encore aucune édition, puis lendemain. */
    private void suivreLabelVide() {
        suivre(COMPTE, "mb-label:" + LABEL, "LABEL", "Disques Factices");
        programmerIdentite("label", LABEL, "Disques Factices");
        programmerEditions("label", LABEL);
        programmerSousLabels();
        collecte.collecter();
        passerAuLendemain();
    }

    /**
     * ENT-16 : une parution dont une édition porte le MBID du label suivi est restituée, avec la date de sa première
     * édition ; les éditions d'un groupe vu pour la première fois ne sont pas des rééditions.
     */
    @Test
    void ent16LesParutionsDUnLabelSontCellesDeSesEditions() {
        suivreLabelVide();
        String groupe = "d0000000-0000-4000-8000-000000000001";
        programmerEditions("label", LABEL,
                edition("c0000000-0000-4000-8000-000000000002", groupe, "2026-07-01", "FR", "CD", "Disques Factices"),
                edition("c0000000-0000-4000-8000-000000000001", groupe, "2026-05-15", "FR", "Digital Media",
                        "Disques Factices"));

        collecte.collecter();

        OptionsSuivi avecReeditions = options(TypeEntite.LABEL, List.of("PARUTIONS", "REEDITIONS"), null, "FR");
        assertEquals(List.of("PARUTION Groupe 2026-05-15 null null null"),
                resume(parutionsRestituees("mb-label:" + LABEL, options(TypeEntite.LABEL, null, null, "FR"))));
        assertEquals(List.of("PARUTION Groupe 2026-05-15 null null null"),
                resume(parutionsRestituees("mb-label:" + LABEL, avecReeditions)));
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE type_evenement = 'EDITION'"));
    }

    /**
     * ENT-16-S1 : un sous-label que le label ne possède par aucune relation datée, ou hors de la période de la relation, ne
     * donne aucune parution au label suivi ; une édition datée dans la période est retenue.
     */
    @Test
    void ent16S1UnSousLabelSansRelationDateeNeDonneRien() {
        suivreLabelVide();
        String horsPeriode = "d0000000-0000-4000-8000-000000000002";
        String dansLaPeriode = "d0000000-0000-4000-8000-000000000003";
        String sansDate = "88888888-8888-4888-8888-888888888888";
        programmerSousLabels(sousLabel(SOUS_LABEL, "2005", "2012"), sousLabel(sansDate, null, null));
        programmerEditions("label", SOUS_LABEL,
                edition("c0000000-0000-4000-8000-000000000011", horsPeriode, "2026-06-01", "FR", "CD", "Sous-label"),
                edition("c0000000-0000-4000-8000-000000000012", dansLaPeriode, "2010-06-01", "FR", "CD", "Sous-label"));
        programmerEditions("label", sansDate,
                edition("c0000000-0000-4000-8000-000000000013", "d0000000-0000-4000-8000-000000000004", "2026-06-02", "FR", "CD",
                        "Sous-label"));

        collecte.collecter();

        assertEquals(List.of(dansLaPeriode), baseDeTest.strings(
                "SELECT reference FROM entite_evenement WHERE type_evenement = 'PARUTION' AND entite = ?", "mb-label:" + LABEL));
        assertEquals(0, StubServer.received(RACINE + "/release?label=" + sansDate).size(),
                "un sous-label sans date de relation n'est pas interrogé");
    }

    // --- ENT-17 : une lecture par entité, reprise sans perte ------------------------------------------------------------

    /** ENT-17 : deux abonnés au même artiste, une seule lecture de ses groupes de parutions par passage. */
    @Test
    void ent17UnArtisteSuiviParDeuxAbonnesEstLuUneSeuleFois() {
        suivreArtiste(ARTISTE, "Nirvana");
        suivre("paul", "mb-artiste:" + ARTISTE, "ARTISTE", "Nirvana");
        programmerArtisteConnu();

        collecte.collecter();

        assertEquals(1, StubServer.received(RACINE + "/release-group").size());
        assertEquals(1, StubServer.received(RACINE + "/release?").size());
    }

    /** Une entité qu'aucun abonnement ne désigne n'est pas collectée ; une entité du cinéma ne l'est pas non plus. */
    @Test
    void uneEntiteSansAbonnementOuDuCinemaNEstPasCollectee() {
        entite("mb-artiste:" + ARTISTE, "ARTISTE", "Nirvana");
        suivre(COMPTE, "tmdb-film:348", "FILM", "Alien");
        programmerArtisteConnu();

        CollecteMusique.Rapport rapport = collecte.collecter();

        assertEquals(0, rapport.entites());
        assertEquals(List.of(), StubServer.received(RACINE));
    }

    /**
     * ENT-17-S2 : un 503 passager fait attendre puis reprendre la même requête, sans sauter l'entité ; un 503 qui dure arrête
     * le passage, et le passage suivant collecte d'abord les entités qui n'ont pas été lues.
     */
    @Test
    void ent17S2UneReponse503NeFaitSauterAucuneEntite() {
        for (String artiste : List.of(ARTISTE, AUTRE_ARTISTE, TROISIEME_ARTISTE)) {
            suivreArtiste(artiste, "Artiste " + artiste.charAt(0));
            programmerArtisteVide(artiste, "Artiste " + artiste.charAt(0));
        }
        String groupesDuSecond = adresse("/release-group", "artist=" + AUTRE_ARTISTE + "&inc=artist-credits&limit=100&offset=0");
        StubServer.programmer(groupesDuSecond, SERVICE_LIMITE, AUCUN_GROUPE);

        CollecteMusique.Rapport passager = collecte.collecter();

        assertEquals(3, passager.entites());
        assertEquals(null, passager.interruption());
        assertEquals(3, baseDeTest.count("SELECT count(*) FROM entite WHERE parutions_collectees_le IS NOT NULL"));
        assertEquals(2, StubServer.received(RACINE + "/release-group?artist=" + AUTRE_ARTISTE).size());

        baseDeTest.exec("UPDATE entite SET parutions_collectees_le = NULL WHERE identifiant <> ?", "mb-artiste:" + ARTISTE);
        StubServer.programmer(groupesDuSecond, SERVICE_LIMITE);
        CollecteMusique.Rapport durable = collecte.collecter();

        assertEquals("LIMITEE", durable.interruption());
        assertEquals(2, baseDeTest.count("SELECT count(*) FROM entite WHERE parutions_collectees_le IS NULL"),
                "le passage s'arrête à l'entité limitée : ni elle ni la suivante ne sont collectées");
        StubServer.programmer(groupesDuSecond, AUCUN_GROUPE);

        CollecteMusique.Rapport reprise = collecte.collecter();

        assertEquals(null, reprise.interruption());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite WHERE parutions_collectees_le IS NULL"));
        assertTrue(etat.reponses503() >= 4, "chaque 503 est compté");
    }

    /** Un artiste que MusicBrainz ne connaît pas (404) est un échec isolé : les entités suivantes sont collectées. */
    @Test
    void unArtisteIntrouvableNArretePasLePassage() {
        suivreArtiste(ARTISTE, "Nirvana");
        suivreArtiste(AUTRE_ARTISTE, "Disparu");
        programmerArtisteVide(ARTISTE, "Nirvana");

        CollecteMusique.Rapport rapport = collecte.collecter();

        assertEquals(1, rapport.entites());
        assertEquals(1, rapport.echecs());
        assertEquals(null, rapport.interruption());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite WHERE parutions_collectees_le IS NOT NULL"));
    }

    /** Sans contact configuré pour le User-Agent, aucune requête ne part et le passage le dit. */
    @Test
    void sansContactAucuneRequeteNePart() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteConnu();
        ClientMusicBrainz sansContact = new ClientMusicBrainz(new ParametresMusicBrainz(ReglagesDeSources
                .musicBrainz(StubServer.base() + RACINE, Optional.empty()).avec("intervalle", "PT0.001S").configuration()),
                horloge, sommeil, new RetryPolicy(1, Duration.ofMillis(1), Duration.ofMillis(5), 3), new EtatMusicBrainz(),
                cache, new SimpleMeterRegistry());

        try (Substitution client = Substitution.remplacer(collecte, "client", sansContact)) {
            CollecteMusique.Rapport rapport = collecte.collecter();

            assertEquals(0, rapport.entites());
            assertEquals("CONTACT_ABSENT", rapport.interruption());
        }
        assertEquals(List.of(), StubServer.received(RACINE));
    }

    /** Un identifiant fusionné redirige vers l'artiste courant : la copie locale garde l'identifiant courant et est lue. */
    @Test
    void unIdentifiantFusionneEstRemplaceParLIdentifiantCourant() {
        suivreArtiste(AUTRE_ARTISTE, "Ancien nom");
        StubServer.programmer(adresse("/artist/" + AUTRE_ARTISTE, "inc=aliases"), new Stub(301, "",
                Map.of("Location", StubServer.base() + RACINE + "/artist/" + ARTISTE + "?inc=aliases&fmt=json")));
        programmerArtisteConnu();

        collecte.collecter();

        String ancien = "mb-artiste:" + AUTRE_ARTISTE;
        assertEquals(ARTISTE, baseDeTest.string("SELECT identifiants_externes ->> 'musicbrainz' FROM entite WHERE identifiant = ?",
                ancien));
        assertEquals("Nirvana", baseDeTest.string("SELECT nom FROM entite WHERE identifiant = ?", ancien));
        assertEquals(7, baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE entite = ?", ancien));
    }

    /**
     * Une erreur imprévue sur une entité (ici une défaillance du stock) est comptée en échec et relancée en fin de passage ;
     * les entités suivantes sont collectées (arc42 §8.5, règle 2).
     */
    @Test
    void uneErreurImprevueSurUneEntiteNArretePasLesSuivantes() {
        suivreArtiste(ARTISTE, "Nirvana");
        suivreArtiste(AUTRE_ARTISTE, "Artiste en défaut");
        programmerArtisteConnu();
        programmerArtisteVide(AUTRE_ARTISTE, "Artiste en défaut");
        StockMusique defaillant = new StockMusique() {
            @Override
            void enregistrer(IdentifiantEntite entite, DonneesMusicBrainz.Identite identite, List<Ligne> lignes,
                    Instant instant) {
                if (entite.texte().equals("mb-artiste:" + AUTRE_ARTISTE)) {
                    throw new IllegalStateException("défaillance de test");
                }
                reel.enregistrer(entite, identite, lignes, instant);
            }
        };

        try (Substitution stock = Substitution.remplacer(collecte, "stock", defaillant)) {
            BilanPassage<CollecteMusique.Rapport> bilan = collecte.collecterAvecBilan();

            assertEquals(1, bilan.resultats().get(0).echecs());
            assertEquals(1, bilan.resultats().get(0).entites());
            assertEquals(1, bilan.erreursImprevues().size());
            assertTrue(baseDeTest.count("SELECT count(*) FROM entite_evenement WHERE entite = ?", "mb-artiste:" + ARTISTE) > 0);
            assertThrows(IllegalStateException.class, collecte::collecter);
        }
    }

    /** ENT-17-S1 côté collecte : un passage de 120 artistes lit chacun une fois, à la file. */
    @Test
    void ent17S1CentVingtArtistesSontLusUneFoisChacun() {
        List<String> artistes = IntStream.rangeClosed(1, 120)
                .mapToObj(numero -> String.format("%08d-1111-4111-8111-111111111111", numero)).toList();
        for (String artiste : artistes) {
            suivreArtiste(artiste, "Artiste");
            programmerArtisteVide(artiste, "Artiste");
        }

        CollecteMusique.Rapport rapport = collecte.collecter();

        assertEquals(120, rapport.entites());
        assertEquals(120, StubServer.received(RACINE + "/release-group").size());
        assertEquals(120, StubServer.received(RACINE + "/release?").size());
    }

    // --- ENT-20 : durée maximale d'un passage -------------------------------------------------------------------------

    /** Jauge du retard de collecte : entités suivies que le dernier passage n'a pas commencées. */
    private double restantes() {
        return registre.get("argos.musicbrainz.collecte.restantes").gauge().value();
    }

    /**
     * Stock réel qui note l'ordre des entités enregistrées et avance l'horloge, pour chacune, de la durée donnée : la collecte
     * simulée d'une entité « dure » ce temps.
     */
    private StockMusique stockQuiDure(List<String> ordre, Map<String, Duration> durees) {
        return new StockMusique() {
            @Override
            void enregistrer(IdentifiantEntite entite, DonneesMusicBrainz.Identite identite, List<Ligne> lignes,
                    Instant instant) {
                horloge.avancer(durees.getOrDefault(entite.texte(), Duration.ZERO));
                ordre.add(entite.texte());
                reel.enregistrer(entite, identite, lignes, instant);
            }
        };
    }

    private void suivreTroisArtistesVides() {
        for (String artiste : List.of(ARTISTE, AUTRE_ARTISTE, TROISIEME_ARTISTE)) {
            suivreArtiste(artiste, "Artiste " + artiste.charAt(0));
            programmerArtisteVide(artiste, "Artiste " + artiste.charAt(0));
        }
    }

    /**
     * ENT-20-S1 : une heure s'est écoulée à la fin de la collecte du premier artiste ; les deux autres ne sont pas commencés,
     * aucune requête ne les concerne, le rapport dit l'arrêt pour durée maximale et la jauge vaut 2. ENT-20-S2 : le passage
     * suivant, sans atteindre son échéance, les collecte avant le premier, et la jauge revient à 0.
     */
    @Test
    void ent20S1S2UnPassageArreteALEcheanceEstReprisAuPassageSuivant() {
        suivreTroisArtistesVides();
        List<String> ordre = new ArrayList<>();

        CollecteMusique.Rapport arrete;
        try (Substitution stock = Substitution.remplacer(collecte, "stock",
                stockQuiDure(ordre, Map.of("mb-artiste:" + ARTISTE, Duration.ofHours(1))))) {
            arrete = collecte.collecter();
        }

        assertEquals(1, arrete.entites());
        assertEquals("DUREE_MAX_PASSAGE", arrete.interruption());
        assertEquals(2, arrete.restantes());
        assertEquals(2.0, restantes());
        assertEquals(List.of("mb-artiste:" + ARTISTE), ordre);
        for (String restant : List.of(AUTRE_ARTISTE, TROISIEME_ARTISTE)) {
            assertEquals(List.of(), StubServer.received(RACINE + "/artist/" + restant), "aucune requête pour " + restant);
            assertEquals(List.of(), StubServer.received(RACINE + "/release-group?artist=" + restant));
        }

        ordre.clear();
        passerAuLendemain();
        CollecteMusique.Rapport reprise;
        try (Substitution stock = Substitution.remplacer(collecte, "stock", stockQuiDure(ordre, Map.of()))) {
            reprise = collecte.collecter();
        }

        assertEquals(List.of("mb-artiste:" + AUTRE_ARTISTE, "mb-artiste:" + TROISIEME_ARTISTE, "mb-artiste:" + ARTISTE), ordre,
                "les entités restantes passent avant celle lue au passage précédent");
        assertEquals(null, reprise.interruption());
        assertEquals(0, reprise.restantes());
        assertEquals(0.0, restantes());
    }

    /**
     * ENT-20-S3 : un label commencé 59 minutes après le début du passage, dont la collecte dure 3 minutes, va au bout et est
     * enregistré ; le label suivant n'est pas commencé.
     */
    @Test
    void ent20S3UneEntiteCommenceeAvantLEcheanceVaAuBout() {
        suivreArtiste(ARTISTE, "Nirvana");
        programmerArtisteVide(ARTISTE, "Nirvana");
        suivre(COMPTE, "mb-label:" + LABEL, "LABEL", "Disques Factices");
        programmerIdentite("label", LABEL, "Disques Factices");
        programmerEditions("label", LABEL);
        programmerSousLabels();
        suivre(COMPTE, "mb-label:" + SECOND_LABEL, "LABEL", "Second Label");
        List<String> ordre = new ArrayList<>();

        CollecteMusique.Rapport rapport;
        try (Substitution stock = Substitution.remplacer(collecte, "stock", stockQuiDure(ordre,
                Map.of("mb-artiste:" + ARTISTE, Duration.ofMinutes(59), "mb-label:" + LABEL, Duration.ofMinutes(3))))) {
            rapport = collecte.collecter();
        }

        assertEquals(List.of("mb-artiste:" + ARTISTE, "mb-label:" + LABEL), ordre);
        assertEquals(2, rapport.entites());
        assertEquals("DUREE_MAX_PASSAGE", rapport.interruption());
        assertEquals(1, rapport.restantes());
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM entite WHERE identifiant = ? AND parutions_collectees_le IS NOT NULL",
                "mb-label:" + LABEL));
        assertEquals(List.of(), StubServer.received(RACINE + "/label/" + SECOND_LABEL));
        assertEquals(List.of(), StubServer.received(RACINE + "/release?label=" + SECOND_LABEL));
    }

    /** ENT-20-S4 : un passage qui se termine avant son échéance collecte tout, sans interruption, et la jauge vaut 0. */
    @Test
    void ent20S4UnPassageSansEcheanceAtteinteVaAuBout() {
        for (String artiste : List.of(ARTISTE, AUTRE_ARTISTE)) {
            suivreArtiste(artiste, "Artiste " + artiste.charAt(0));
            programmerArtisteVide(artiste, "Artiste " + artiste.charAt(0));
        }
        List<String> ordre = new ArrayList<>();

        CollecteMusique.Rapport rapport;
        try (Substitution stock = Substitution.remplacer(collecte, "stock",
                stockQuiDure(ordre, Map.of("mb-artiste:" + ARTISTE, Duration.ofMinutes(59))))) {
            rapport = collecte.collecter();
        }

        assertEquals(2, rapport.entites());
        assertEquals(null, rapport.interruption());
        assertEquals(0, rapport.restantes());
        assertEquals(0.0, restantes());
    }

    /** RS-6 : après un arrêt sur limite de débit, la jauge compte les entités que le passage n'a pas commencées. */
    @Test
    void laJaugeCompteLesEntitesNonCommenceesApresUneLimiteDeDebit() {
        suivreTroisArtistesVides();
        StubServer.programmer(adresse("/release-group", "artist=" + AUTRE_ARTISTE + "&inc=artist-credits&limit=100&offset=0"),
                SERVICE_LIMITE);

        CollecteMusique.Rapport rapport = collecte.collecter();

        assertEquals("LIMITEE", rapport.interruption());
        assertEquals(1, rapport.entites());
        assertEquals(1, rapport.restantes(), "l'artiste limité est commencé, seul le troisième ne l'est pas");
        assertEquals(1.0, restantes());
    }
}
