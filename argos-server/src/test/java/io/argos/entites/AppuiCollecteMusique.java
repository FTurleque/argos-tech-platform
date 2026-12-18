package io.argos.entites;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import io.argos.ingestion.Sleeper;
import io.argos.ingestion.musicbrainz.CacheMusicBrainz;
import io.argos.ingestion.musicbrainz.EtatMusicBrainz;
import io.argos.testsupport.Api;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.micrometer.core.instrument.MeterRegistry;
import io.restassured.http.ContentType;

/**
 * Appui des tests de la collecte planifiée des artistes et des labels suivis auprès de MusicBrainz (ENT-13 à ENT-20) :
 * constantes, base remise à zéro et horloge réglable avant chaque test, réponses factices composées selon la structure de
 * la documentation de MusicBrainz et servies par le serveur simulé, abonnements et lectures des événements. Aucun appel au
 * service réel.
 */
abstract class AppuiCollecteMusique {

    static final String RACINE = "/musicbrainz/ws/2";
    static final String ARTISTE = "11111111-1111-4111-8111-111111111111";
    static final String AUTRE_ARTISTE = "22222222-2222-4222-8222-222222222222";
    static final String TROISIEME_ARTISTE = "33333333-3333-4333-8333-333333333333";
    static final String PRODUCTEUR = "77777777-7777-4777-8777-777777777777";
    static final String LABEL = "44444444-4444-4444-8444-444444444444";
    static final String SOUS_LABEL = "55555555-5555-4555-8555-555555555555";
    static final String SECOND_LABEL = "66666666-6666-4666-8666-666666666666";
    static final String ALBUM = "a0000000-0000-4000-8000-000000000001";
    static final String MINI_ALBUM = "a0000000-0000-4000-8000-000000000002";
    static final String SINGLE = "a0000000-0000-4000-8000-000000000003";
    static final String ALBUM_INVITE = "a0000000-0000-4000-8000-000000000004";
    static final String NOUVEL_ALBUM = "a0000000-0000-4000-8000-000000000005";
    static final String EDITION_CD = "b0000000-0000-4000-8000-000000000001";
    static final String EDITION_VINYLE = "b0000000-0000-4000-8000-000000000002";
    static final String EDITION_CASSETTE = "b0000000-0000-4000-8000-000000000003";
    static final String NOUVELLE_EDITION_VINYLE = "b0000000-0000-4000-8000-000000000004";
    static final String EDITION_DU_NOUVEL_ALBUM = "b0000000-0000-4000-8000-000000000005";
    static final String EDITION_BELGE = "b0000000-0000-4000-8000-000000000006";
    static final String EDITION_MONDIALE = "b0000000-0000-4000-8000-000000000007";
    static final String COMPTE = "ines";
    static final Instant MARS = Instant.parse("2026-03-01T09:00:00Z");
    static final Stub SERVICE_LIMITE = new Stub(503, "", Map.of("Retry-After", "0"));
    static final Stub AUCUN_GROUPE = Stub.succes(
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

    HorlogeReglable horloge;
    Substitution substitution;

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

    static String adresse(String chemin, String parametres) {
        return RACINE + chemin + "?" + parametres + "&fmt=json";
    }

    static String credit(String artiste) {
        return "{\"name\":\"x\",\"joinphrase\":\"\",\"artist\":{\"id\":\"" + artiste + "\",\"name\":\"x\"}}";
    }

    /** Groupe de parutions ; le premier artiste donné est l'artiste principal. */
    static String groupe(String mbid, String titre, String type, String date, String... artistes) {
        return "{\"id\":\"" + mbid + "\",\"title\":\"" + titre + "\",\"primary-type\":\"" + type + "\",\"first-release-date\":\""
                + date + "\",\"artist-credit\":[" + Arrays.stream(artistes).map(AppuiCollecteMusique::credit)
                        .collect(Collectors.joining(",")) + "]}";
    }

    static String edition(String mbid, String groupe, String date, String pays, String support, String label) {
        String labels = label == null ? "" : "{\"label\":{\"id\":\"" + LABEL + "\",\"name\":\"" + label + "\"}}";
        String media = support == null ? "" : "{\"format\":\"" + support.replace("\"", "\\\"") + "\"}";
        return "{\"id\":\"" + mbid + "\",\"title\":\"Édition\",\"date\":\"" + date + "\",\"country\":\"" + pays
                + "\",\"release-group\":{\"id\":\"" + groupe + "\",\"title\":\"Groupe\",\"primary-type\":\"Album\"},"
                + "\"label-info\":[" + labels + "],\"media\":[" + media + "]}";
    }

    static void programmerIdentite(String genre, String mbid, String nom) {
        StubServer.programmer(adresse("/" + genre + "/" + mbid, "inc=aliases"), Stub.succes(
                "{\"id\":\"" + mbid + "\",\"name\":\"" + nom + "\",\"aliases\":[]}"));
    }

    static void programmerGroupes(String artiste, String... groupes) {
        StubServer.programmer(adresse("/release-group", "artist=" + artiste + "&inc=artist-credits&limit=100&offset=0"),
                Stub.succes("{\"release-group-count\":" + groupes.length + ",\"release-group-offset\":0,\"release-groups\":["
                        + String.join(",", groupes) + "]}"));
    }

    static void programmerEditions(String parametre, String mbid, String... editions) {
        StubServer.programmer(adresse("/release", parametre + "=" + mbid + "&inc=release-groups+labels+media&limit=100&offset=0"),
                Stub.succes("{\"release-count\":" + editions.length + ",\"release-offset\":0,\"releases\":["
                        + String.join(",", editions) + "]}"));
    }

    static void programmerCredits(String artiste, String... relations) {
        StubServer.programmer(adresse("/artist/" + artiste, "inc=release-rels"), Stub.succes("{\"id\":\"" + artiste
                + "\",\"name\":\"x\",\"relations\":[" + String.join(",", relations) + "]}"));
    }

    static String relation(String type, String edition) {
        return "{\"type\":\"" + type + "\",\"target-type\":\"release\",\"direction\":\"forward\",\"release\":{\"id\":\""
                + edition + "\",\"title\":\"x\"}}";
    }

    static void programmerGroupeDeLEdition(String edition, String groupe) {
        StubServer.programmer(adresse("/release/" + edition, "inc=release-groups"), Stub.succes("{\"id\":\"" + edition
                + "\",\"title\":\"x\",\"release-group\":{\"id\":\"" + groupe + "\",\"title\":\"Album d'un autre\","
                + "\"primary-type\":\"Album\",\"first-release-date\":\"2026-04-10\"}}"));
    }

    /** Un artiste dont MusicBrainz ne connaît encore rien : aucun groupe, aucune édition, aucun crédit. */
    static void programmerArtisteVide(String mbid, String nom) {
        programmerIdentite("artist", mbid, nom);
        programmerGroupes(mbid);
        programmerEditions("artist", mbid);
        programmerCredits(mbid);
    }

    static String[] groupesConnus() {
        return new String[] {
            groupe(ALBUM, "Premier Album Factice", "Album", "1991-09-24", ARTISTE),
            groupe(MINI_ALBUM, "Mini Album Factice", "EP", "1992-11", ARTISTE),
            groupe(SINGLE, "Titre Seul Factice", "Single", "", ARTISTE),
            groupe(ALBUM_INVITE, "Album Invité Factice", "Album", "2026-03-20", AUTRE_ARTISTE, ARTISTE) };
    }

    static String[] editionsConnues() {
        return new String[] {
            edition(EDITION_CD, ALBUM, "1991-09-24", "US", "CD", "Disques Factices"),
            edition(EDITION_VINYLE, ALBUM, "2026-06-01", "XW", "12\" Vinyl", "Disques Factices"),
            edition(EDITION_CASSETTE, MINI_ALBUM, "1992-11", "FR", "Cassette", null) };
    }

    static String[] avec(String[] existants, String... ajouts) {
        return java.util.stream.Stream.concat(Arrays.stream(existants), Arrays.stream(ajouts)).toArray(String[]::new);
    }

    /** L'artiste du premier passage : trois groupes à lui, un où il est invité, trois éditions. */
    static void programmerArtisteConnu() {
        programmerIdentite("artist", ARTISTE, "Nirvana");
        programmerGroupes(ARTISTE, groupesConnus());
        programmerEditions("artist", ARTISTE, editionsConnues());
        programmerCredits(ARTISTE);
    }

    /** Ce que MusicBrainz sait de l'artiste au second passage : un nouvel album, et deux éditions vinyle nouvelles. */
    static void programmerArtisteAvecNouveautes() {
        programmerGroupes(ARTISTE, avec(groupesConnus(),
                groupe(NOUVEL_ALBUM, "Nouvel Album Factice", "Album", "2026-04-17", ARTISTE)));
        programmerEditions("artist", ARTISTE, avec(editionsConnues(),
                edition(NOUVELLE_EDITION_VINYLE, ALBUM, "2026-05-22", "FR", "12\" Vinyl", "Disques Factices"),
                edition(EDITION_DU_NOUVEL_ALBUM, NOUVEL_ALBUM, "2026-04-17", "FR", "12\" Vinyl", "Disques Factices")));
    }

    // --- Données de base et lectures ----------------------------------------------------------------------------------

    void entite(String identifiant, String type, String nom) {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES (?, split_part(?, ':', 1), ?, ?, now())
                ON CONFLICT (identifiant) DO NOTHING
                """, identifiant, identifiant, type, nom);
    }

    void suivre(String compte, String identifiant, String type, String nom) {
        entite(identifiant, type, nom);
        Api.enTantQue(compte).contentType(ContentType.JSON)
                .body("{\"scope\":\"PERSONAL\",\"filters\":[{\"type\":\"ENTITE\",\"value\":\"" + identifiant
                        + "\"}],\"channel\":\"in_app\",\"frequency\":\"daily\",\"mandatory\":false}")
                .when().post("/api/v1/subscriptions").then().statusCode(201);
    }

    void suivreArtiste(String mbid, String nom) {
        suivre(COMPTE, "mb-artiste:" + mbid, "ARTISTE", nom);
    }

    List<String> lignes() {
        return baseDeTest.strings("""
                SELECT entite || ' ' || type_evenement || ' ' || type_sortie || ' ' || reference || ' ' || role || ' ' || pays
                       || ' ' || date_sortie || ' ' || precision_date || ' ' || statut || ' ' || restitue
                FROM entite_evenement ORDER BY entite, type_evenement, reference, role, pays
                """);
    }

    static OptionsSuivi options(TypeEntite type, List<String> familles, List<String> formats, String territoire) {
        return OptionsSuivi.lire(type, familles, territoire, null, formats);
    }

    static OptionsSuivi parDefaut() {
        return OptionsSuivi.lire(TypeEntite.ARTISTE, null, null, null, null);
    }

    List<ElementEntite> parutionsRestituees(String identifiant, OptionsSuivi options) {
        return evenements.lire(List.of(IdentifiantEntite.analyser(identifiant).orElseThrow()), options).stream()
                .filter(element -> element.type() == ElementEntite.Type.PARUTION).toList();
    }

    /** Nature, titre, date, format, label et rôle de chaque parution, triés. */
    static List<String> resume(List<ElementEntite> elements) {
        return elements.stream().map(element -> {
            ElementEntite.Parution parution = element.parution();
            return parution.nature() + " " + parution.titre() + " " + element.date() + " " + parution.format() + " "
                    + parution.label() + " " + parution.role();
        }).sorted().toList();
    }

    void passerAuLendemain() {
        horloge.avancer(Duration.ofDays(1));
    }
}
