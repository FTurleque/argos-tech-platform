package io.argos.ingestion.musicbrainz;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.ingestion.RetryPolicy;
import io.argos.ingestion.Sleeper;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Credit;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Edition;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Genre;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Groupe;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Identite;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Resultat;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.SousLabel;
import io.argos.ingestion.musicbrainz.DonneesMusicBrainz.Tranche;
import io.argos.testsupport.HorlogeReglable;
import io.argos.testsupport.ReglagesDeSources;
import io.argos.testsupport.ServeurHttpSimule;
import io.argos.testsupport.ServeurHttpSimule.Stub;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

/**
 * Client de l'API MusicBrainz (ENT-12, ENT-17, ENT-25) face à des réponses factices servies par un serveur simulé : aucune API
 * réelle n'est contactée. Le temps est celui d'une horloge réglable que l'attente simulée avance : l'espacement des requêtes
 * se mesure sur cette horloge, sans attente réelle.
 */
class ClientMusicBrainzTest {

    private static final String CONTACT = "exploitation@exemple.test";
    private static final Duration INTERVALLE = Duration.ofSeconds(1);
    private static final Instant DEPART = Instant.parse("2026-12-09T10:00:00Z");
    private static final String ARTISTE = "11111111-1111-4111-8111-111111111111";
    private static final String LABEL = "44444444-4444-4444-8444-444444444444";
    private static final String ARTISTE_FUSIONNE = "99999999-0000-4000-8000-999999999999";

    /** Attente simulée : avance l'horloge de la durée demandée et la note. */
    private static final class SommeilSimule extends Sleeper {
        private final HorlogeReglable horloge;
        private final List<Duration> attentes = Collections.synchronizedList(new ArrayList<>());

        SommeilSimule(HorlogeReglable horloge) {
            this.horloge = horloge;
        }

        @Override
        public void sleep(Duration duration) {
            attentes.add(duration);
            horloge.avancer(duration);
        }
    }

    /** Cache en mémoire, qui compte ses lectures. */
    private static final class CacheMemoire implements CacheMusicBrainz {
        private final Map<String, String> entrees = new HashMap<>();
        private final Map<String, Instant> dates = new HashMap<>();

        @Override
        public Optional<String> lire(String mbid, String ressource, Instant limite) {
            String cle = mbid + "|" + ressource;
            Instant ecrite = dates.get(cle);
            return ecrite != null && !ecrite.isBefore(limite) ? Optional.of(entrees.get(cle)) : Optional.empty();
        }

        @Override
        public void ecrire(String mbid, String ressource, String reponse, Instant instant) {
            entrees.put(mbid + "|" + ressource, reponse);
            dates.put(mbid + "|" + ressource, instant);
        }
    }

    private ServeurHttpSimule serveur;
    private HorlogeReglable horloge;
    private SommeilSimule sommeil;
    private EtatMusicBrainz etat;
    private CacheMemoire cache;

    @BeforeEach
    void demarrer() {
        serveur = ServeurHttpSimule.demarrer();
        horloge = new HorlogeReglable(DEPART, ZoneOffset.UTC);
        sommeil = new SommeilSimule(horloge);
        etat = new EtatMusicBrainz();
        cache = new CacheMemoire();
    }

    @AfterEach
    void arreter() {
        serveur.close();
    }

    private ClientMusicBrainz client() {
        return client(Optional.of(CONTACT), INTERVALLE, Duration.ofSeconds(5), 1_048_576);
    }

    private ClientMusicBrainz client(Optional<String> contact, Duration intervalle, Duration attenteRecherche, long tailleMax) {
        ParametresMusicBrainz parametres = new ParametresMusicBrainz(ReglagesDeSources.musicBrainz(serveur.base() + "/ws/2", contact)
                .avec("delai", Duration.ofSeconds(5)).avec("taille-max-octets", tailleMax).avec("intervalle", intervalle)
                .avec("attente-recherche", attenteRecherche).configuration());
        RetryPolicy reprise = new RetryPolicy(3, Duration.ofSeconds(2), Duration.ofMinutes(5), 3);
        return new ClientMusicBrainz(parametres, horloge, sommeil, reprise, etat, cache, new SimpleMeterRegistry());
    }

    private static String fixture(String nom) {
        try {
            return Files.readString(Path.of("src/test/resources/fixtures/musicbrainz", nom), StandardCharsets.UTF_8);
        } catch (IOException illisible) {
            throw new IllegalStateException("fixture " + nom, illisible);
        }
    }

    private void programmer(String chemin, String fixture) {
        serveur.programmer("/ws/2" + chemin, Stub.succes(fixture(fixture)));
    }

    /** ENT-12 : la recherche d'artistes rend chaque homonyme avec son pays, ses années et sa désambiguïsation. */
    @Test
    void laRechercheDArtistesRendLesHomonymesAvecLeurIndice() {
        programmer("/artist", "recherche-artistes.json");

        List<Resultat> resultats = client().chercher(Genre.ARTISTE, "Nirvana");

        assertEquals(List.of(
                new Resultat(ARTISTE, "Nirvana", "Group", "US", "1987", "1994", "90s US grunge band"),
                new Resultat("22222222-2222-4222-8222-222222222222", "Nirvana", "Group", "GB", "1965", "1972",
                        "60s UK psychedelic pop band"),
                new Resultat("33333333-3333-4333-8333-333333333333", "Nirvana Savoury", "Person", "", "", "", "")), resultats);
    }

    @Test
    void laRechercheDeLabelsRendLeursChamps() {
        programmer("/label", "recherche-labels.json");

        List<Resultat> resultats = client().chercher(Genre.LABEL, "Disques");

        assertEquals(new Resultat(LABEL, "Disques Factices", "Original Production", "FR", "1998", "", ""), resultats.get(0));
        assertEquals("sous-label jazz", resultats.get(1).desambiguisation());
    }

    /** ENT-17 : le {@code User-Agent} nomme Argos, sa version et le contact ; le texte cherché est échappé puis encodé. */
    @Test
    void leUserAgentNommeArgosSaVersionEtLeContact() {
        programmer("/artist", "recherche-artistes.json");

        client().chercher(Genre.ARTISTE, "AC/DC \"live\" (1)");

        ServeurHttpSimule.Received recue = serveur.received("/ws/2/artist").get(0);
        assertEquals(List.of("Argos/1.2.3 ( " + CONTACT + " )"), recue.headers().get("User-agent"));
        assertTrue(recue.pathAndQuery().contains("fmt=json"), recue.pathAndQuery());
        assertTrue(recue.pathAndQuery().contains("query=%22AC%2FDC+%5C%22live%5C%22+%281%29%22"), recue.pathAndQuery());
    }

    /** Sans contact, aucune requête ne part. */
    @Test
    void sansContactAucuneRequeteNePart() {
        ClientMusicBrainz sansContact = client(Optional.empty(), INTERVALLE, Duration.ofSeconds(5), 1_048_576);

        ErreurMusicBrainz erreur = assertThrows(ErreurMusicBrainz.class, () -> sansContact.chercher(Genre.ARTISTE, "Nirvana"));

        assertEquals(ErreurMusicBrainz.Motif.CONTACT_ABSENT, erreur.motif());
        assertFalse(sansContact.configure());
        assertEquals(List.of(), serveur.received("/ws"));
    }

    /** Un contact qui contient un saut de ligne ou une parenthèse est refusé au démarrage : il ne passe pas dans l'en-tête. */
    @Test
    void unContactAvecSautDeLigneOuParentheseEstRefuse() {
        for (String contact : List.of("a@exemple.test\r\nX-Injecte: oui", "exploitation (bis)")) {
            assertThrows(IllegalArgumentException.class, () -> client(Optional.of(contact), INTERVALLE,
                    Duration.ofSeconds(5), 1_048_576));
        }
    }

    /** ENT-17-S1 : 120 requêtes successives, deux requêtes ne partent jamais à moins d'une seconde l'une de l'autre. */
    @Test
    void ent17S1DeuxRequetesSuccessivesSontEspaceesDUneSecondeAuMoins() {
        programmer("/release-group", "groupes-artiste.json");
        ClientMusicBrainz client = client();

        for (int artiste = 0; artiste < 120; artiste++) {
            client.groupes(ARTISTE, 0);
        }

        assertEquals(120, serveur.received("/ws/2/release-group").size());
        assertEquals(119, sommeil.attentes.size());
        sommeil.attentes.forEach(attente -> assertTrue(attente.compareTo(INTERVALLE) >= 0, attente.toString()));
        assertEquals(DEPART.plus(INTERVALLE.multipliedBy(119)), horloge.instant());
    }

    /** L'espacement part du départ de la requête précédente : le temps déjà écoulé se déduit de l'attente. */
    @Test
    void lAttenteDeduitLeTempsDejaEcoule() {
        programmer("/release-group", "groupes-artiste.json");
        ClientMusicBrainz client = client();
        client.groupes(ARTISTE, 0);
        horloge.avancer(Duration.ofMillis(400));

        client.groupes(ARTISTE, 0);

        assertEquals(List.of(Duration.ofMillis(600)), sommeil.attentes);
    }

    /** ENT-17-S2 : un 503 fait attendre puis reprend la même requête, sans en sauter aucune. */
    @Test
    void ent17S2UneReponse503FaitAttendrePuisReprendLaMemeRequete() {
        serveur.programmer("/ws/2/release-group", new Stub(503, "", Map.of("Retry-After", "7")),
                Stub.succes(fixture("groupes-artiste.json")));

        Tranche<Groupe> tranche = client().groupes(ARTISTE, 0);

        assertEquals(4, tranche.elements().size());
        assertEquals(2, serveur.received("/ws/2/release-group").size());
        assertTrue(sommeil.attentes.contains(Duration.ofSeconds(7)), sommeil.attentes.toString());
        assertEquals(1, etat.reponses503());
        assertEquals(0, etat.echecsConsecutifs());
    }

    /** Un 503 qui dure au-delà des reprises échoue en {@code LIMITEE} : le passage s'arrête, rien n'est perdu. */
    @Test
    void un503QuiDureEchoueEnLimitee() {
        serveur.programmer("/ws/2/release-group", Stub.status(503));

        ErreurMusicBrainz erreur = assertThrows(ErreurMusicBrainz.class, () -> client().groupes(ARTISTE, 0));

        assertEquals(ErreurMusicBrainz.Motif.LIMITEE, erreur.motif());
        assertEquals(3, serveur.received("/ws/2/release-group").size());
        assertEquals(3, etat.reponses503());
        assertEquals(1, etat.echecsConsecutifs());
    }

    /** Une recherche d'utilisateur ne reprend pas : elle échoue tout de suite sur un 503. */
    @Test
    void uneRechercheNeReprendPasSurUn503() {
        serveur.programmer("/ws/2/artist", Stub.status(503));

        ErreurMusicBrainz erreur = assertThrows(ErreurMusicBrainz.class, () -> client().chercher(Genre.ARTISTE, "Nirvana"));

        assertEquals(ErreurMusicBrainz.Motif.LIMITEE, erreur.motif());
        assertEquals(1, serveur.received("/ws/2/artist").size());
    }

    /** Une recherche qui ne trouve pas de créneau dans le délai accordé renonce sans envoyer de requête. */
    @Test
    void uneRechercheRenonceQuandLaFileEstTropLongue() {
        programmer("/release-group", "groupes-artiste.json");
        programmer("/artist", "recherche-artistes.json");
        ClientMusicBrainz client = client(Optional.of(CONTACT), INTERVALLE, Duration.ofMillis(200), 1_048_576);
        client.groupes(ARTISTE, 0);

        ErreurMusicBrainz erreur = assertThrows(ErreurMusicBrainz.class, () -> client.chercher(Genre.ARTISTE, "Nirvana"));

        assertEquals(ErreurMusicBrainz.Motif.FILE_PLEINE, erreur.motif());
        assertEquals(List.of(), serveur.received("/ws/2/artist"));
    }

    /** Une résolution demandée par un utilisateur ne reprend pas sur un 503 : elle échoue tout de suite. */
    @Test
    void uneResolutionEnLigneNeReprendPasSurUn503() {
        serveur.programmer("/ws/2/artist/" + ARTISTE, Stub.status(503));

        ErreurMusicBrainz erreur = assertThrows(ErreurMusicBrainz.class,
                () -> client().identiteEnLigne(Genre.ARTISTE, ARTISTE));

        assertEquals(ErreurMusicBrainz.Motif.LIMITEE, erreur.motif());
        assertEquals(1, serveur.received("/ws/2/artist/" + ARTISTE).size());
    }

    /** Une résolution demandée par un utilisateur renonce, sans requête, quand la file ne se libère pas dans le délai. */
    @Test
    void uneResolutionEnLigneRenonceQuandLaFileEstTropLongue() {
        programmer("/release-group", "groupes-artiste.json");
        programmer("/artist/" + ARTISTE, "identite-artiste.json");
        ClientMusicBrainz client = client(Optional.of(CONTACT), INTERVALLE, Duration.ofMillis(200), 1_048_576);
        client.groupes(ARTISTE, 0);

        ErreurMusicBrainz erreur = assertThrows(ErreurMusicBrainz.class,
                () -> client.identiteEnLigne(Genre.ARTISTE, ARTISTE));

        assertEquals(ErreurMusicBrainz.Motif.FILE_PLEINE, erreur.motif());
        assertEquals(List.of(), serveur.received("/ws/2/artist/" + ARTISTE));
    }

    /** ENT-25-S1 : l'identité se met en cache par identifiant ; la seconde lecture ne part pas à MusicBrainz. */
    @Test
    void ent25S1IdentiteRelueDepuisLeCache() {
        programmer("/artist/" + ARTISTE, "identite-artiste.json");
        ClientMusicBrainz client = client();

        Identite premiere = client.identite(Genre.ARTISTE, ARTISTE);
        Identite seconde = client.identite(Genre.ARTISTE, ARTISTE);

        assertEquals(new Identite(ARTISTE, "Nirvana", List.of("Nirvana (US)", "ニルヴァーナ"), false), premiere);
        assertEquals(premiere, seconde);
        assertEquals(1, serveur.received("/ws/2/artist/" + ARTISTE).size());
    }

    /** Une entrée de cache de plus de trente jours n'est plus lue. */
    @Test
    void uneEntreeDeCachePerimeeEstRelue() {
        programmer("/artist/" + ARTISTE, "identite-artiste.json");
        ClientMusicBrainz client = client();
        client.identite(Genre.ARTISTE, ARTISTE);
        horloge.avancer(Duration.ofDays(31));

        client.identite(Genre.ARTISTE, ARTISTE);

        assertEquals(2, serveur.received("/ws/2/artist/" + ARTISTE).size());
    }

    /** Un identifiant fusionné redirige : le client suit la redirection une fois et rend l'identifiant courant. */
    @Test
    void unIdentifiantFusionneRedirigeVersLIdentifiantCourant() {
        serveur.programmer("/ws/2/artist/" + ARTISTE_FUSIONNE, new Stub(301, "",
                Map.of("Location", serveur.base() + "/ws/2/artist/" + ARTISTE + "?fmt=json")));
        programmer("/artist/" + ARTISTE, "identite-artiste.json");

        Identite identite = client().identite(Genre.ARTISTE, ARTISTE_FUSIONNE);

        assertEquals(ARTISTE, identite.mbid());
        assertTrue(identite.redirige());
        assertEquals(1, serveur.received("/ws/2/artist/" + ARTISTE + "?").size());
    }

    /** Une redirection vers autre chose qu'un identifiant de la même ressource n'est pas suivie. */
    @Test
    void uneRedirectionVersUneAdresseEtrangereNEstPasSuivie() {
        serveur.programmer("/ws/2/artist/" + ARTISTE_FUSIONNE, new Stub(301, "",
                Map.of("Location", "http://exemple.test/hostile")));

        ErreurMusicBrainz erreur = assertThrows(ErreurMusicBrainz.class, () -> client().identite(Genre.ARTISTE, ARTISTE_FUSIONNE));

        assertEquals(ErreurMusicBrainz.Motif.REPONSE_INVALIDE, erreur.motif());
    }

    /** Un identifiant inconnu (404) est une réponse de la source : l'état de santé n'y voit pas un échec. */
    @Test
    void unIdentifiantInconnuEstUneAbsence() {
        ErreurMusicBrainz erreur = assertThrows(ErreurMusicBrainz.class, () -> client().identite(Genre.ARTISTE, ARTISTE));

        assertEquals(ErreurMusicBrainz.Motif.INTROUVABLE, erreur.motif());
        assertEquals(0, etat.echecsConsecutifs());
        assertTrue(etat.derniereReussite().isPresent());
    }

    /** Un identifiant qui n'a pas la forme d'un MBID ne part jamais dans une adresse. */
    @Test
    void unIdentifiantMalFormeNeFormePasUneAdresse() {
        assertThrows(IllegalArgumentException.class, () -> client().identite(Genre.ARTISTE, "../../etc"));
        assertEquals(List.of(), serveur.received("/ws"));
    }

    /** ENT-13 : les groupes de parutions d'un artiste, avec type, date et crédit dans l'ordre. */
    @Test
    void lesGroupesDeParutionsSontLusAvecTypeDateEtCredit() {
        programmer("/release-group", "groupes-artiste.json");

        Tranche<Groupe> tranche = client().groupes(ARTISTE, 0);

        assertEquals(4, tranche.total());
        assertEquals(new Groupe("a0000000-0000-4000-8000-000000000001", "Premier Album Factice", "ALBUM", "1991-09-24",
                List.of(ARTISTE)), tranche.elements().get(0));
        assertEquals("EP", tranche.elements().get(1).type());
        assertEquals("1992-11", tranche.elements().get(1).date());
        assertEquals("", tranche.elements().get(2).date());
        assertEquals(List.of("66666666-6666-4666-8666-666666666666", ARTISTE), tranche.elements().get(3).artistes());
        String requete = serveur.received("/ws/2/release-group").get(0).pathAndQuery();
        assertTrue(requete.contains("artist=" + ARTISTE) && requete.contains("limit=100") && requete.contains("offset=0")
                && requete.contains("inc=artist-credits"), requete);
    }

    /** ENT-14 : les éditions d'un artiste, avec format normalisé, pays, label et groupe. */
    @Test
    void lesEditionsSontLuesAvecFormatPaysEtLabel() {
        programmer("/release", "editions-artiste.json");

        Tranche<Edition> tranche = client().editionsDe(Genre.ARTISTE, ARTISTE, 0);

        assertEquals(3, tranche.total());
        Edition disqueCompact = tranche.elements().get(0);
        assertEquals("CD", disqueCompact.format());
        assertEquals("US", disqueCompact.pays());
        assertEquals(List.of("Disques Factices"), disqueCompact.labels());
        assertEquals("a0000000-0000-4000-8000-000000000001", disqueCompact.groupe().mbid());
        assertEquals("VINYLE", tranche.elements().get(1).format());
        assertEquals("XW", tranche.elements().get(1).pays());
        assertEquals("CASSETTE", tranche.elements().get(2).format());
        assertEquals(List.of(), tranche.elements().get(2).labels());
        String requete = serveur.received("/ws/2/release").get(0).pathAndQuery();
        assertTrue(requete.contains("artist=" + ARTISTE) && requete.contains("inc=release-groups+labels+media"), requete);
    }

    /** ENT-16 : les éditions d'un label se parcourent par le label ; un SHM-CD est un CD. */
    @Test
    void lesEditionsDUnLabelSeParcourentParLeLabel() {
        programmer("/release", "editions-label.json");

        Tranche<Edition> tranche = client().editionsDe(Genre.LABEL, LABEL, 0);

        assertEquals(List.of("NUMERIQUE", "CD"), tranche.elements().stream().map(Edition::format).toList());
        assertTrue(serveur.received("/ws/2/release").get(0).pathAndQuery().contains("label=" + LABEL));
    }

    /** ENT-15 : crédits de production, d'arrangement et de composition ; les autres relations sont ignorées. */
    @Test
    void lesCreditsSontLimitesAuxRolesSuivis() {
        String producteur = "77777777-7777-4777-8777-777777777777";
        programmer("/artist/" + producteur, "credits-artiste.json");

        List<Credit> credits = client().credits(producteur);

        assertEquals(List.of(
                new Credit("PRODUCTION", "e0000000-0000-4000-8000-000000000001"),
                new Credit("ARRANGEMENT", "e0000000-0000-4000-8000-000000000002"),
                new Credit("COMPOSITION", "e0000000-0000-4000-8000-000000000003")), credits);
        assertTrue(serveur.received("/ws/2/artist/" + producteur).get(0).pathAndQuery().contains("inc=release-rels"));
    }

    /** ENT-25-S2 : le groupe d'une édition se lit une fois puis vient du cache. */
    @Test
    void ent25S2GroupeDUneEditionReluDepuisLeCache() {
        String edition = "e0000000-0000-4000-8000-000000000001";
        programmer("/release/" + edition, "release-e1.json");
        ClientMusicBrainz client = client();

        Groupe premier = client.groupeDeLEdition(edition).orElseThrow();
        Groupe second = client.groupeDeLEdition(edition).orElseThrow();

        assertEquals("f0000000-0000-4000-8000-000000000001", premier.mbid());
        assertEquals("ALBUM", premier.type());
        assertEquals(premier, second);
        assertEquals(1, serveur.received("/ws/2/release/" + edition).size());
    }

    /**
     * ENT-25-S3 : une page de groupes de parutions se relit à la source et rend le groupe paru entre les deux lectures ; elle
     * n'entre pas dans le cache, que l'identité du même artiste remplit.
     */
    @Test
    void ent25S3PageDeGroupesRelueALaSource() {
        String nouveau = "a0000000-0000-4000-8000-000000000005";
        String page = fixture("groupes-artiste.json");
        serveur.programmer("/ws/2/release-group", Stub.succes(page), Stub.succes(page.replace("\"release-groups\": [",
                "\"release-groups\": [{\"id\": \"" + nouveau + "\", \"title\": \"Album Paru Entre Deux\","
                        + " \"primary-type\": \"Album\", \"first-release-date\": \"2026-12-01\", \"artist-credit\": []},")));
        programmer("/artist/" + ARTISTE, "identite-artiste.json");
        ClientMusicBrainz client = client();

        Tranche<Groupe> premiere = client.groupes(ARTISTE, 0);
        Tranche<Groupe> seconde = client.groupes(ARTISTE, 0);

        assertEquals(2, serveur.received("/ws/2/release-group").size());
        assertFalse(premiere.elements().stream().anyMatch(groupe -> nouveau.equals(groupe.mbid())));
        assertEquals(nouveau, seconde.elements().get(0).mbid());
        assertEquals(Map.of(), cache.entrees);
        client.identite(Genre.ARTISTE, ARTISTE);
        assertEquals(1, cache.entrees.size());
    }

    /** ENT-16 : seuls les sous-labels que le label possède par une relation datée sont rendus, avec leurs dates. */
    @Test
    void lesSousLabelsSontCeuxDUneRelationDatee() {
        programmer("/label/" + LABEL, "label-sous-labels.json");

        List<SousLabel> sousLabels = client().sousLabels(LABEL);

        assertEquals(List.of(new SousLabel("55555555-5555-4555-8555-555555555555", "Disques Factices Jazz", "2005", "2012")),
                sousLabels);
    }

    /** Une réponse au-delà de la taille maximale est refusée ; une réponse illisible l'est aussi. */
    @Test
    void uneReponseTropGrosseOuIllisibleEstRefusee() {
        serveur.programmer("/ws/2/artist", Stub.succes("{\"artists\":[" + "{\"id\":\"x\"},".repeat(200) + "{}]}"));
        ClientMusicBrainz petit = client(Optional.of(CONTACT), INTERVALLE, Duration.ofSeconds(5), 100);

        assertEquals(ErreurMusicBrainz.Motif.REPONSE_TROP_VOLUMINEUSE,
                assertThrows(ErreurMusicBrainz.class, () -> petit.chercher(Genre.ARTISTE, "x")).motif());

        serveur.programmer("/ws/2/artist", Stub.succes("pas du json"));
        assertEquals(ErreurMusicBrainz.Motif.REPONSE_INVALIDE,
                assertThrows(ErreurMusicBrainz.class, () -> client().chercher(Genre.ARTISTE, "x")).motif());
        serveur.programmer("/ws/2/artist", Stub.succes("{\"artists\":\"non\"}"));
        assertEquals(ErreurMusicBrainz.Motif.REPONSE_INVALIDE,
                assertThrows(ErreurMusicBrainz.class, () -> client().chercher(Genre.ARTISTE, "x")).motif());
    }

    /** Contenu hostile : texte borné et sans balisage interprété, identifiant mal formé écarté, liste bornée. */
    @Test
    void unContenuHostileEstBorneEtLesIdentifiantsMalFormesSontEcartes() {
        String nom = "<script>alert(1)</script>" + "x".repeat(500);
        serveur.programmer("/ws/2/artist", Stub.succes("{\"artists\":["
                + "{\"id\":\"11111111-1111-4111-8111-111111111111\",\"name\":\"" + nom.replace("\"", "'")
                + "\",\"country\":\"<b>\",\"life-span\":{\"begin\":\"abcd\"}},"
                + "{\"id\":\"../../etc/passwd\",\"name\":\"Piège\"}]}"));

        List<Resultat> resultats = client().chercher(Genre.ARTISTE, "x");

        assertEquals(1, resultats.size());
        assertEquals(DonneesMusicBrainz.TEXTE_MAX, resultats.get(0).nom().length());
        assertEquals("", resultats.get(0).pays());
        assertEquals("", resultats.get(0).debut());
    }

    /** L'état de santé compte les réussites et les échecs ; le contact n'y figure jamais. */
    @Test
    void lEtatCompteReussitesEtEchecs() {
        programmer("/artist", "recherche-artistes.json");
        ClientMusicBrainz client = client();
        client.chercher(Genre.ARTISTE, "Nirvana");
        assertEquals(DEPART, etat.derniereReussite().orElseThrow());

        serveur.programmer("/ws/2/artist", Stub.status(500));
        assertThrows(ErreurMusicBrainz.class, () -> client.chercher(Genre.ARTISTE, "Nirvana"));

        assertEquals(1, etat.echecsConsecutifs());
        assertEquals(ErreurMusicBrainz.Motif.ERREUR_SERVEUR, etat.derniereErreur().orElseThrow());
        assertFalse(client.toString().contains(CONTACT));
    }
}
