package io.argos.ingestion.osv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import io.argos.ingestion.AdvisoryFeed;
import io.argos.ingestion.FeedEntry;
import io.argos.ingestion.HttpSourceClient;
import io.argos.ingestion.SourceException;
import io.argos.testsupport.ServeurHttpSimule;
import io.argos.testsupport.ServeurHttpSimule.Stub;

/**
 * Lecture OSV par archive d'écosystème (AUD-PER-01, design D8 du changement {@code rendre-ingestion-asynchrone}), servie
 * par un serveur simulé. Le connecteur est construit avec un seuil d'une seule entrée pour que l'archive serve dès deux
 * avis ; l'archive téléchargée est écrite dans le répertoire des archives configuré, jamais dans le répertoire temporaire
 * du système, et supprimée à la fermeture de la lecture (COL-13).
 */
class OsvAdvisoryFeedTest {

    private static final String INDEX = "/osv-export/Maven/modified_id.csv";
    private static final String ARCHIVE = "/osv-export/Maven/all.zip";
    private static final String API = "/osv-api/v1/vulns/";
    private static final long ARCHIVE_MAX = 1_000_000;
    private static final Duration DELAI = Duration.ofSeconds(5);
    private static final long TAILLE_MAX = 1_048_576;
    private static final int SEUIL_ELEVE = 1000;
    private static final String INDEX_NPM = "/osv-export/npm/modified_id.csv";
    private static final String FICHIERS_TEMPORAIRES = "argos-osv-*.zip";
    private static final int ERREUR_SERVEUR = 500;

    @TempDir
    Path racine;

    private ServeurHttpSimule serveur;
    private HttpSourceClient http;
    private Path repertoireArchives;

    @BeforeEach
    void demarrer() {
        serveur = ServeurHttpSimule.demarrer();
        repertoireArchives = racine.resolve("archives-osv");
        http = new HttpSourceClient(DELAI, TAILLE_MAX);
        serveur.programmer(INDEX, Stub.succes("""
                2026-11-20T00:00:00Z,GHSA-A1
                2026-11-21T00:00:00Z,GHSA-A2
                2026-11-22T00:00:00Z,GHSA-A3
                """));
    }

    @AfterEach
    void arreter() {
        serveur.close();
    }

    @Test
    void fermerLaLectureSupprimeLArchiveTemporaire() throws IOException {
        serveur.programmer(ARCHIVE, Stub.octets(zip(Map.of("GHSA-A1.json", "{\"id\":\"GHSA-A1\"}"))));
        Set<Path> avant = archivesTemporaires();

        try (AdvisoryFeed.Lecture lecture = feed(List.of("Maven"), 1).lire(null, () -> { })) {
            assertEquals("{\"id\":\"GHSA-A1\"}", lecture.avis(lecture.entrees().get(0)).content());
            assertEquals(avant.size() + 1, archivesTemporaires().size(), "archive téléchargée pendant la lecture");
        }

        assertEquals(avant, archivesTemporaires(), "archive fermée et supprimée à la fermeture de la lecture");
    }

    /** COL-13-S1 : l'archive est écrite dans le répertoire configuré, créé au besoin, jamais dans le répertoire temporaire. */
    @Test
    void col13S1ArchiveEcriteDansLeRepertoireConfigure() throws IOException {
        serveur.programmer(ARCHIVE, Stub.octets(zip(Map.of("GHSA-A1.json", "{\"id\":\"GHSA-A1\"}"))));
        Path temporaire = Path.of(System.getProperty("java.io.tmpdir"));
        Set<Path> dansLeTemporaire = archivesDans(temporaire);

        try (AdvisoryFeed.Lecture lecture = feed(List.of("Maven"), 1).lire(null, () -> { })) {
            assertEquals(1, archivesTemporaires().size(), "archive écrite dans le répertoire configuré");
            assertEquals(dansLeTemporaire, archivesDans(temporaire), "aucune archive dans le répertoire temporaire");
            assertEquals("{\"id\":\"GHSA-A1\"}", lecture.avis(lecture.entrees().get(0)).content());
        }

        assertEquals(Set.of(), archivesTemporaires(), "plus aucune archive à la fin de la lecture");
    }

    /** COL-13-S3 : une archive laissée par une lecture interrompue est supprimée au début de la suivante, rien d'autre. */
    @Test
    void col13S3ArchiveLaisseeParUnArretBrutalSupprimee() throws IOException {
        Files.createDirectories(repertoireArchives);
        Path reste = Files.write(repertoireArchives.resolve("argos-osv-reste.zip"), new byte[] {1, 2, 3});
        Path autre = Files.write(repertoireArchives.resolve("autre-fichier.txt"), new byte[] {1});
        serveur.programmer(ARCHIVE, Stub.octets(zip(Map.of("GHSA-A1.json", "{\"id\":\"GHSA-A1\"}"))));

        try (AdvisoryFeed.Lecture lecture = feed(List.of("Maven"), 1).lire(null, () -> { })) {
            assertFalse(Files.exists(reste), "archive de la lecture précédente supprimée");
            assertEquals(1, archivesTemporaires().size(), "seule l'archive de la lecture en cours reste");
        }

        assertTrue(Files.exists(autre), "un fichier qui n'est pas une archive OSV est laissé en place");
    }

    /** COL-13-S2 : l'échec d'un index suivant supprime l'archive déjà téléchargée. */
    @Test
    void unIndexIllisibleApresLArchiveFermeEtSupprimeLArchive() throws IOException {
        serveur.programmer(ARCHIVE, Stub.octets(zip(Map.of("GHSA-A1.json", "{\"id\":\"GHSA-A1\"}"))));
        serveur.programmer(INDEX_NPM, Stub.status(ERREUR_SERVEUR));
        Set<Path> avant = archivesTemporaires();
        OsvAdvisoryFeed deuxEcosystemes = feed(List.of("Maven", "npm"), 1);

        assertThrows(SourceException.class, () -> deuxEcosystemes.lire(null, () -> { }));

        assertEquals(1, serveur.received(ARCHIVE).size(), "archive Maven téléchargée avant l'index npm");
        assertEquals(avant, archivesTemporaires(), "archive fermée et supprimée quand la lecture n'aboutit pas");
    }

    @Test
    void unFichierQuiNEstPasUneArchiveEstSupprimeEtLesAvisSontLusParLApi() throws IOException {
        serveur.programmer(ARCHIVE, Stub.octets("pas une archive".getBytes(StandardCharsets.UTF_8)));
        serveur.programmer(API + "GHSA-A1", Stub.succes("{\"id\":\"GHSA-A1\"}"));
        Set<Path> avant = archivesTemporaires();

        try (AdvisoryFeed.Lecture lecture = feed(List.of("Maven"), 1).lire(null, () -> { })) {
            assertEquals(avant, archivesTemporaires(), "fichier illisible supprimé dès le téléchargement");
            assertEquals("{\"id\":\"GHSA-A1\"}", lecture.avis(lecture.entrees().get(0)).content());
        }
    }

    @Test
    void auDelaDuSeuilLesAvisSontLusDansLArchiveEtLApiSertDeRepli() throws IOException {
        serveur.programmer(ARCHIVE, Stub.octets(zip(Map.of("GHSA-A1.json", "{\"id\":\"GHSA-A1\"}", "GHSA-A2.json",
                "{\"id\":\"GHSA-A2\"}"))));
        serveur.programmer(API + "GHSA-A3", Stub.succes("{\"id\":\"GHSA-A3\"}"));

        try (AdvisoryFeed.Lecture lecture = feed(List.of("Maven"), 1).lire(null, () -> { })) {
            List<FeedEntry> entrees = lecture.entrees();
            assertEquals(List.of("GHSA-A1", "GHSA-A2", "GHSA-A3"), entrees.stream().map(FeedEntry::externalId).toList());
            assertEquals(List.of("{\"id\":\"GHSA-A1\"}", "{\"id\":\"GHSA-A2\"}", "{\"id\":\"GHSA-A3\"}"),
                    entrees.stream().map(entree -> lecture.avis(entree).content()).toList());
        }

        assertEquals(List.of(API + "GHSA-A3"),
                serveur.received(API).stream().map(ServeurHttpSimule.Received::pathAndQuery).toList(),
                "seul l'avis absent de l'archive est lu par l'API");
        assertEquals(1, serveur.received(ARCHIVE).size());
    }

    @Test
    void sousLeSeuilLArchiveNEstPasTelechargee() {
        serveur.programmer(API + "GHSA-A3", Stub.succes("{\"id\":\"GHSA-A3\"}"));

        try (AdvisoryFeed.Lecture lecture = feed(List.of("Maven"), SEUIL_ELEVE).lire("2026-11-21T00:00:00Z|GHSA-A2", () -> { })) {
            assertEquals("{\"id\":\"GHSA-A3\"}", lecture.avis(lecture.entrees().get(0)).content());
        }

        assertTrue(serveur.received(ARCHIVE).isEmpty());
    }

    /** EXP-30-S4 : une archive dont la source se tait est supprimée, partielle, et les avis sont lus par l'API. */
    @Test
    @Timeout(30)
    void exp30S4UneArchiveMuetteEstSupprimeeEtLesAvisSontLusParLApi() throws IOException {
        http = new HttpSourceClient(Duration.ofSeconds(1), TAILLE_MAX);
        serveur.programmer(ARCHIVE, Stub.muet("PK"));
        serveur.programmer(API + "GHSA-A1", Stub.succes("{\"id\":\"GHSA-A1\"}"));

        try (AdvisoryFeed.Lecture lecture = feed(List.of("Maven"), 1).lire(null, () -> { })) {
            assertEquals(1, serveur.received(ARCHIVE).size(), "archive demandée");
            assertEquals(Set.of(), archivesTemporaires(), "fichier partiel supprimé");
            assertEquals("{\"id\":\"GHSA-A1\"}", lecture.avis(lecture.entrees().get(0)).content());
        }
    }

    @Test
    void uneArchiveIndisponibleLaisseLApiLireLesAvis() {
        serveur.programmer(API + "GHSA-A1", Stub.succes("{\"id\":\"GHSA-A1\"}"));

        try (AdvisoryFeed.Lecture lecture = feed(List.of("Maven"), 1).lire(null, () -> { })) {
            assertEquals("{\"id\":\"GHSA-A1\"}", lecture.avis(lecture.entrees().get(0)).content());
        }
    }

    /** COL-14 : la progression est appelée à chaque ligne d'index, puis à mesure que l'archive est reçue. */
    @Test
    void laProgressionSuitLaReceptionDeLIndexEtDeLArchive() throws IOException {
        serveur.programmer(ARCHIVE, Stub.octets(zip(Map.of("GHSA-A1.json", "{\"id\":\"GHSA-A1\"}"))));
        AtomicInteger appels = new AtomicInteger();
        List<Integer> avantLArchive = new ArrayList<>();

        try (AdvisoryFeed.Lecture lecture = feed(List.of("Maven"), 1).lire(null, () -> {
            appels.incrementAndGet();
            if (serveur.received(ARCHIVE).isEmpty()) {
                avantLArchive.add(appels.get());
            }
        })) {
            assertEquals(3, lecture.entrees().size());
        }

        assertEquals(3, avantLArchive.size(), "une progression par ligne d'index");
        assertTrue(appels.get() > avantLArchive.size(), "progression pendant le téléchargement de l'archive");
    }

    private OsvAdvisoryFeed feed(List<String> ecosystemes, int seuil) {
        return new OsvAdvisoryFeed(http, new ParametresOsv(serveur.base() + "/osv-export", serveur.base() + "/osv-api",
                ecosystemes, seuil, ARCHIVE_MAX, repertoireArchives));
    }

    /** Archives OSV présentes dans le répertoire des archives configuré ; aucune s'il n'existe pas encore. */
    private Set<Path> archivesTemporaires() throws IOException {
        return Files.isDirectory(repertoireArchives) ? archivesDans(repertoireArchives) : Set.of();
    }

    /** Archives OSV présentes dans un dossier. */
    private static Set<Path> archivesDans(Path dossier) throws IOException {
        Set<Path> fichiers = new HashSet<>();
        try (DirectoryStream<Path> contenu = Files.newDirectoryStream(dossier, FICHIERS_TEMPORAIRES)) {
            contenu.forEach(fichiers::add);
        }
        return fichiers;
    }

    private static byte[] zip(Map<String, String> fichiers) throws IOException {
        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        try (ZipOutputStream archive = new ZipOutputStream(octets)) {
            for (Map.Entry<String, String> fichier : fichiers.entrySet()) {
                archive.putNextEntry(new ZipEntry(fichier.getKey()));
                archive.write(fichier.getValue().getBytes(StandardCharsets.UTF_8));
                archive.closeEntry();
            }
        }
        return octets.toByteArray();
    }
}
