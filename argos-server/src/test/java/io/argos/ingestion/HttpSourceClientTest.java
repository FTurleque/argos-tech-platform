package io.argos.ingestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

import io.argos.commun.http.LectureTropLongue;
import io.argos.testsupport.ServeurHttpSimule;
import io.argos.testsupport.ServeurHttpSimule.Stub;

/** Client HTTP des sources de collecte : lecture bornée des réponses en taille (AUD-PER-11) et en durée (EXP-30). */
class HttpSourceClientTest {

    private static final Duration DELAI = Duration.ofSeconds(5);
    private static final Duration DELAI_COURT = Duration.ofMillis(400);
    private static final long TAILLE_MINUSCULE = 8;
    private static final long TAILLE_MAX = 4_096;
    private static final String INDEX = "/osv-export/Maven/modified_id.csv";

    @TempDir
    Path dossier;

    @Test
    void uneReponseAuDelaDeLaTailleMaximaleEstRefuseeCommeErreurPermanente() {
        try (ServeurHttpSimule serveur = ServeurHttpSimule.demarrer()) {
            serveur.programmer(INDEX, Stub.succes("2026-11-20T00:00:00Z,GHSA-A1\n"));
            HttpSourceClient borne = new HttpSourceClient(DELAI, TAILLE_MINUSCULE);

            SourceException refus = assertThrows(SourceException.class, () -> borne.telecharger(URI.create(serveur.base() + INDEX)));

            assertEquals(SourceException.Kind.PERMANENT, refus.kind());
        }
    }

    private static void verifierDelaiDepasse(Executable lecture) {
        SourceException echec = assertThrows(SourceException.class, lecture);
        assertEquals(SourceException.Kind.TRANSIENT, echec.kind());
        assertEquals("délai dépassé pour localhost", echec.getMessage());
        assertInstanceOf(LectureTropLongue.class, echec.getCause(), "arrêt pendant la lecture du corps");
    }

    /** EXP-30-S1 et S4 : une source muette après ses en-têtes échoue comme un délai dépassé, quelle que soit la lecture. */
    @Test
    @Timeout(30)
    void exp30S1S4UneSourceMuetteEstUnDelaiDepasse() {
        try (ServeurHttpSimule serveur = ServeurHttpSimule.demarrer()) {
            serveur.programmer(INDEX, Stub.muet("2026-11-20T00:00:00Z,GHSA-A1\n"));
            URI uri = URI.create(serveur.base() + INDEX);
            HttpSourceClient presse = new HttpSourceClient(DELAI_COURT, TAILLE_MAX);
            List<String> lues = new ArrayList<>();

            verifierDelaiDepasse(() -> presse.telecharger(uri));
            verifierDelaiDepasse(() -> presse.lignes(uri, lues::add));
            verifierDelaiDepasse(() -> presse.telechargerVers(uri, dossier.resolve("muette.zip"), TAILLE_MAX, () -> { }));
        }
    }

    /** EXP-30-S2 : un corps en mémoire distillé est abandonné au délai. */
    @Test
    @Timeout(20)
    void exp30S2UnCorpsEnMemoireDistilleEstAbandonne() {
        try (ServeurHttpSimule serveur = ServeurHttpSimule.demarrer()) {
            serveur.programmer(INDEX, Stub.distille("x".repeat(200)));
            HttpSourceClient presse = new HttpSourceClient(DELAI_COURT, TAILLE_MAX);

            verifierDelaiDepasse(() -> presse.telecharger(URI.create(serveur.base() + INDEX)));
        }
    }

    /** EXP-30-S3 : un fichier plus long à venir que le délai est copié en entier tant que des octets arrivent. */
    @Test
    @Timeout(30)
    void exp30S3UnTelechargementQuiAvanceEstCopieEnEntier() throws IOException {
        Duration delai = Duration.ofSeconds(2);
        String contenu = "x".repeat(150);
        try (ServeurHttpSimule serveur = ServeurHttpSimule.demarrer()) {
            serveur.programmer(INDEX, Stub.distille(contenu));
            HttpSourceClient client = new HttpSourceClient(delai, TAILLE_MAX);
            Path cible = dossier.resolve("longue.zip");
            long debut = System.nanoTime();

            assertEquals(contenu.length(), client.telechargerVers(URI.create(serveur.base() + INDEX), cible, TAILLE_MAX, () -> { }));

            assertTrue(Duration.ofNanos(System.nanoTime() - debut).compareTo(delai) > 0, "le téléchargement dure plus que le délai");
            assertEquals(contenu, Files.readString(cible));
        }
    }
}
