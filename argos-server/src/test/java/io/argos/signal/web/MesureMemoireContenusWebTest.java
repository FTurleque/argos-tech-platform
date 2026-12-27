package io.argos.signal.web;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

import javax.management.ListenerNotFoundException;
import javax.management.Notification;
import javax.management.NotificationEmitter;
import javax.management.NotificationListener;
import javax.management.openmbean.CompositeData;

import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import com.sun.management.GarbageCollectionNotificationInfo;

import io.argos.ingestion.web.GardeAdresses;
import io.argos.ingestion.web.RecuperateurWeb;
import io.argos.testsupport.Api;
import io.argos.testsupport.EnParallele;
import io.argos.testsupport.ServeurHttpSimule;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.http.ContentType;
import io.restassured.response.Response;

/**
 * Mesure du tas de l'application quand vingt comptes ajoutent en même temps une source web servant un contenu de 8 Mio
 * (WEB-12-S7, AUD-SEC-43, R-19). Chaque compte ajoute sa propre page, servie avec une réponse retenue par son propre
 * serveur simulé (un port par compte : le transport limite les connexions simultanées vers un même hôte et port) :
 * toutes les demandes admises sont en cours de récupération en même temps, puis toutes les réponses partent ensemble.
 * Relevés : récupérations commencées pendant que les réponses sont retenues (contenus tenus en même temps),
 * réponses de l'API par statut, pic du tas utilisé ({@code MemoryPoolMXBean.getPeakUsage}, remis à zéro avant la
 * mesure) et pic du tas utilisé après chaque collecte de mémoire (notifications des collecteurs). Le rapport est écrit
 * dans {@code target/mesure-memoire-contenus-web.json}, avant les assertions : une réponse 500 (dont un
 * {@code OutOfMemoryError}) n'empêche pas son écriture.
 *
 * <p>Mesure à la demande seulement, dans les conditions de la mesure du 2026-12-04 (R-19 : JRE 17, collecteur série,
 * tas maximal de 616 Mio), depuis la racine du dépôt, JDK 17 en {@code JAVA_HOME} :
 * {@code mvn -f argos-server/pom.xml clean test -Dtest=MesureMemoireContenusWebTest -Dargos.performance=true
 * "-DargLine=-XX:+UseSerialGC -Xmx616m"}.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
@EnabledIfSystemProperty(named = "argos.performance", matches = "true")
class MesureMemoireContenusWebTest {

    /** Vingt comptes du royaume de test ({@code quentin} est réservé à {@code InscriptionSurInvitationSeuleTest}). */
    private static final List<String> COMPTES = List.of("alice", "bob", "carla", "dave", "erin", "frank", "gina", "hugo",
            "ines", "jules", "karim", "lina", "marc", "nina", "oscar", "paul", "rachel", "sophie", "theo", "ugo");
    private static final int TAILLE_8_MIO = 8 * 1024 * 1024;
    /** Marge sous la taille maximale : un corps coupé à cette taille serait refusé avant sa lecture. */
    private static final int MARGE = 64 * 1024;
    private static final String CHEMIN = "/memoire-contenus";
    private static final String HTML = "text/html; charset=utf-8";
    /** Délai de récupération qui laisse les réponses retenues en attente pendant toute la mesure. */
    private static final Duration DELAI_RECUPERATION = Duration.ofSeconds(120);
    private static final Duration ARRIVEE_MAX = Duration.ofSeconds(60);
    private static final long FIN_SECONDES = 300;
    /** Contenus web tenus à la fois (WEB-12). */
    private static final int CONTENUS_MAX = 3;
    private static final int CREEE = 201;
    private static final int OCCUPEE = 503;
    private static final Path SORTIE = Path.of("target", "mesure-memoire-contenus-web.json");
    /** Statut consigné pour une demande restée sans réponse (délai de lecture dépassé, connexion fermée). */
    private static final int SANS_REPONSE = 0;
    private static final int LECTURE_MAX_MS = (int) TimeUnit.SECONDS.toMillis(FIN_SECONDES);
    /** Délai de lecture des réponses de l'API au-delà des 30 s par défaut des tests Quarkus : les demandes attendent leur place. */
    private static final RestAssuredConfig LECTURE_LONGUE = RestAssured.config().httpClient(HttpClientConfig.httpClientConfig()
            .setParam("http.socket.timeout", LECTURE_MAX_MS).setParam("http.connection.timeout", LECTURE_MAX_MS));

    /** Issue d'une demande : statut de la réponse et code du refus, s'il y en a un. */
    private record Issue(int statut, String code) {

        static Issue lue(Response reponse) {
            return new Issue(reponse.statusCode(), reponse.statusCode() == CREEE ? null
                    : String.valueOf(reponse.jsonPath().getString("code")));
        }
    }

    @Inject
    TestDb baseDeTest;

    @Inject
    RecuperateurWeb recuperateur;

    @Inject
    GardeAdresses garde;

    /** Un serveur simulé par compte : le transport limite les connexions simultanées vers un même hôte et port. */
    private final List<ServeurHttpSimule> serveurs = new ArrayList<>();
    private Substitution delaiAllonge;
    private Substitution adressesExemptees;

    @AfterEach
    void retablir() {
        serveurs.forEach(ServeurHttpSimule::close);
        if (adressesExemptees != null) {
            adressesExemptees.close();
        }
        if (delaiAllonge != null) {
            delaiAllonge.close();
        }
    }

    private int recues() {
        return serveurs.stream().mapToInt(serveur -> serveur.received(CHEMIN).size()).sum();
    }

    /** Page HTML valide d'environ 8 Mio, sous la taille maximale. */
    private static byte[] pageDe8Mio() {
        StringBuilder page = new StringBuilder(TAILLE_8_MIO).append("<html><head><title>Mesure</title></head><body>");
        String paragraphe = "<p>" + "mot ".repeat(250) + "</p>\n";
        while (page.length() + paragraphe.length() < TAILLE_8_MIO - MARGE) {
            page.append(paragraphe);
        }
        return page.append("</body></html>").toString().getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void vingtComptesAjoutentEnMemeTempsUneSourceDe8Mio() throws IOException {
        baseDeTest.reset();
        COMPTES.forEach(Api::assurerCompte);
        Map<String, String> jetons = COMPTES.stream().collect(Collectors.toMap(compte -> compte, Api::jeton));
        byte[] page = pageDe8Mio();
        for (int rang = 0; rang < COMPTES.size(); rang++) {
            serveurs.add(ServeurHttpSimule.demarrer());
            serveurs.get(rang).programmer(CHEMIN,
                    new ServeurHttpSimule.Stub(200, "", Map.of("Content-Type", HTML), true, page));
        }
        delaiAllonge = Substitution.remplacer(recuperateur, "delai", DELAI_RECUPERATION);
        adressesExemptees = Substitution.remplacer(garde, "exceptions",
                serveurs.stream().map(serveur -> "localhost:" + serveur.port()).collect(Collectors.toUnmodifiableSet()));

        PicsDuTas pics = PicsDuTas.demarrer();
        long debut = System.nanoTime();
        List<CompletableFuture<Issue>> demandes = new ArrayList<>();
        for (int rang = 0; rang < COMPTES.size(); rang++) {
            String jeton = jetons.get(COMPTES.get(rang));
            String adresse = serveurs.get(rang).base() + CHEMIN;
            demandes.add(EnParallele.lancer(() -> Issue.lue(given().auth().oauth2(jeton).config(LECTURE_LONGUE)
                    .contentType(ContentType.JSON).body(Map.of("portee", "PERSONNELLE", "type", "PAGE", "adresse", adresse))
                    .when().post("/api/v1/veille-web/sources"))));
        }
        Awaitility.await().atMost(ARRIVEE_MAX).until(() -> recues()
                + demandes.stream().filter(CompletableFuture::isDone).count() >= COMPTES.size());
        int recuperationsSimultanees = recues();
        serveurs.forEach(ServeurHttpSimule::liberer);
        Map<Integer, Integer> statuts = new TreeMap<>();
        Map<String, Integer> codes = new TreeMap<>();
        for (CompletableFuture<Issue> demande : demandes) {
            Issue issue = demande.orTimeout(FIN_SECONDES, TimeUnit.SECONDS)
                    .exceptionally(erreur -> new Issue(SANS_REPONSE, erreur.getClass().getSimpleName())).join();
            statuts.merge(issue.statut(), 1, Integer::sum);
            if (issue.statut() != CREEE) {
                codes.merge(issue.code(), 1, Integer::sum);
            }
        }
        long dureeMs = (System.nanoTime() - debut) / 1_000_000L;
        pics.arreter();

        ecrireRapport(page.length, recuperationsSimultanees, statuts, codes, pics, dureeMs);
        assertEquals(COMPTES.size(), statuts.getOrDefault(CREEE, 0) + statuts.getOrDefault(OCCUPEE, 0),
                "chaque demande est créée ou refusée comme occupée, aucune erreur du serveur : " + statuts);
        assertTrue(codes.keySet().stream().allMatch("ANALYSES_OCCUPEES"::equals), "refus : " + codes);
        assertTrue(recuperationsSimultanees >= 1 && recuperationsSimultanees <= CONTENUS_MAX,
                "au plus trois contenus tenus en même temps : " + recuperationsSimultanees);
    }

    private static void ecrireRapport(int octetsParContenu, int recuperationsSimultanees, Map<Integer, Integer> statuts,
            Map<String, Integer> codes, PicsDuTas pics, long dureeMs) throws IOException {
        List<String> options = ManagementFactory.getRuntimeMXBean().getInputArguments().stream()
                .filter(option -> option.startsWith("-Xmx") || option.startsWith("-XX:+Use")).toList();
        String collecteurs = ManagementFactory.getGarbageCollectorMXBeans().stream().map(GarbageCollectorMXBean::getName)
                .collect(Collectors.joining(", "));
        String rapport = String.format(Locale.ROOT, """
                {
                  "jvm": "%s %s",
                  "options": "%s",
                  "collecteurs": "%s",
                  "tasMaxOctets": %d,
                  "comptes": %d,
                  "octetsParContenu": %d,
                  "recuperationsSimultanees": %d,
                  "reponsesParStatut": %s,
                  "codesDesRefus": %s,
                  "picTasOctets": %d,
                  "picTasApresCollecteOctets": %d,
                  "collectesDeMemoire": %d,
                  "dureeMs": %d
                }
                """, System.getProperty("java.vm.name"), System.getProperty("java.version"), String.join(" ", options),
                collecteurs, Runtime.getRuntime().maxMemory(), COMPTES.size(), octetsParContenu, recuperationsSimultanees,
                json(statuts), json(codes), pics.picUtilise(), pics.picApresCollecte(), pics.collectes(), dureeMs);
        Files.createDirectories(SORTIE.getParent());
        Files.writeString(SORTIE, rapport, StandardCharsets.UTF_8);
    }

    private static String json(Map<?, Integer> valeurs) {
        return valeurs.entrySet().stream().map(entree -> "\"" + entree.getKey() + "\": " + entree.getValue())
                .collect(Collectors.joining(", ", "{", "}"));
    }

    /**
     * Pics du tas pendant la mesure : somme des pics d'utilisation des espaces du tas, et plus grande utilisation du tas
     * relevée après une collecte de mémoire, qui approche le volume des objets encore référencés.
     */
    private static final class PicsDuTas implements NotificationListener {

        private final List<MemoryPoolMXBean> espaces = ManagementFactory.getMemoryPoolMXBeans().stream()
                .filter(espace -> espace.getType() == MemoryType.HEAP).toList();
        private final Set<String> nomsDesEspaces = espaces.stream().map(MemoryPoolMXBean::getName).collect(Collectors.toSet());
        private final AtomicLong picApresCollecte = new AtomicLong();
        private final AtomicLong collectes = new AtomicLong();

        static PicsDuTas demarrer() {
            System.gc();
            PicsDuTas pics = new PicsDuTas();
            pics.espaces.forEach(MemoryPoolMXBean::resetPeakUsage);
            for (GarbageCollectorMXBean collecteur : ManagementFactory.getGarbageCollectorMXBeans()) {
                ((NotificationEmitter) collecteur).addNotificationListener(pics, null, null);
            }
            return pics;
        }

        void arreter() {
            for (GarbageCollectorMXBean collecteur : ManagementFactory.getGarbageCollectorMXBeans()) {
                try {
                    ((NotificationEmitter) collecteur).removeNotificationListener(this);
                } catch (ListenerNotFoundException absent) {
                    // Collecteur sans notification reçue de cet écouteur : rien à retirer.
                    continue;
                }
            }
        }

        @Override
        public void handleNotification(Notification notification, Object contexte) {
            if (!GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(notification.getType())) {
                return;
            }
            GarbageCollectionNotificationInfo collecte = GarbageCollectionNotificationInfo.from((CompositeData) notification.getUserData());
            long utilise = collecte.getGcInfo().getMemoryUsageAfterGc().entrySet().stream()
                    .filter(espace -> nomsDesEspaces.contains(espace.getKey()))
                    .mapToLong(espace -> espace.getValue().getUsed()).sum();
            picApresCollecte.accumulateAndGet(utilise, Math::max);
            collectes.incrementAndGet();
        }

        long picUtilise() {
            return espaces.stream().mapToLong(espace -> espace.getPeakUsage().getUsed()).sum();
        }

        long picApresCollecte() {
            return picApresCollecte.get();
        }

        long collectes() {
            return collectes.get();
        }
    }
}
