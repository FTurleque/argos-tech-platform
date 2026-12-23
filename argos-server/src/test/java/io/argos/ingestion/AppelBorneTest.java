package io.argos.ingestion;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import io.argos.commun.http.ClientsHttp;
import io.argos.ingestion.SourceFactice.Erreur;
import io.argos.ingestion.SourceFactice.Motif;
import io.argos.testsupport.ServeurHttpSimule;
import io.argos.testsupport.ServeurHttpSimule.Stub;

/**
 * Appel borné d'une source externe (AUD-QUA-42) face à un serveur simulé : corps lu sous la taille maximale pour un 200
 * seulement ; dépassement, délai, panne, interruption et JSON illisible changés en motif de la source, avec un message qui
 * nomme la source sans l'adresse.
 */
class AppelBorneTest {

    private static final Duration DELAI = Duration.ofSeconds(5);
    private static final Duration DELAI_COURT = Duration.ofMillis(400);
    private static final long TAILLE_MAX = 64;

    private ServeurHttpSimule serveur;

    @BeforeEach
    void demarrer() {
        serveur = ServeurHttpSimule.demarrer();
    }

    @AfterEach
    void arreter() {
        serveur.close();
    }

    private static AppelBorne appel(long tailleMax) {
        return new AppelBorne("Factice", DELAI, tailleMax, SourceFactice.TRADUCTION);
    }

    private static AppelBorne appelPresse(long tailleMax) {
        return new AppelBorne("Factice", DELAI_COURT, tailleMax, SourceFactice.TRADUCTION);
    }

    private AppelBorne.Reponse envoyer(AppelBorne appel, String chemin, Duration delai) {
        return appel.envoyer(ClientsHttp.requete(URI.create(serveur.base() + chemin), delai).build());
    }

    private Erreur echec(AppelBorne appel, String chemin, Duration delai) {
        return assertThrows(Erreur.class, () -> envoyer(appel, chemin, delai));
    }

    @Test
    void unSuccesRendLeStatutLesEnTetesEtLeCorps() {
        serveur.programmer("/donnees", new Stub(200, "{\"cle\":1}", Map.of("Retry-After", "3")));

        AppelBorne.Reponse reponse = envoyer(appel(TAILLE_MAX), "/donnees", DELAI);

        assertEquals(200, reponse.statut());
        assertEquals("3", reponse.entetes().firstValue("Retry-After").orElseThrow());
        assertArrayEquals("{\"cle\":1}".getBytes(StandardCharsets.UTF_8), reponse.corps());
        assertEquals(1, appel(TAILLE_MAX).json(reponse.corps()).get("cle").asInt());
    }

    @Test
    void unAutreStatutNeLitPasLeCorps() {
        serveur.programmer("/absente", new Stub(404, "x".repeat((int) TAILLE_MAX * 2), Map.of()));

        AppelBorne.Reponse reponse = envoyer(appel(TAILLE_MAX), "/absente", DELAI);

        assertEquals(404, reponse.statut());
        assertEquals(0, reponse.corps().length, "un corps d'erreur n'est pas lu, même au-delà de la taille maximale");
    }

    @Test
    void uneReponseTropVolumineuseEstRefusee() {
        serveur.programmer("/grosse", Stub.succes("x".repeat((int) TAILLE_MAX + 1)));

        Erreur erreur = echec(appel(TAILLE_MAX), "/grosse", DELAI);

        assertEquals(Motif.REPONSE_TROP_VOLUMINEUSE, erreur.motif());
        assertEquals("Factice : réponse trop volumineuse", erreur.getMessage());
    }

    @Test
    void uneSourceLenteEstAbandonnee() {
        serveur.programmer("/lente", Stub.retenue(200, "{}", Map.of()));

        Erreur erreur = echec(appel(TAILLE_MAX), "/lente", Duration.ofMillis(300));

        assertEquals(Motif.DELAI, erreur.motif());
        assertEquals("Factice : délai dépassé", erreur.getMessage());
    }

    /** EXP-30-S1 : un serveur muet après ses en-têtes échoue comme un délai dépassé, au délai de la source. */
    @Test
    @Timeout(20)
    void exp30S1UneSourceMuetteApresLesEnTetesEstAbandonnee() {
        serveur.programmer("/muette", Stub.muet("{"));

        Erreur erreur = echec(appelPresse(TAILLE_MAX), "/muette", DELAI);

        assertEquals(Motif.DELAI, erreur.motif());
        assertEquals("Factice : délai dépassé", erreur.getMessage());
    }

    /** EXP-30-S2 : un corps distillé octet par octet est abandonné au délai, compté depuis les en-têtes. */
    @Test
    @Timeout(20)
    void exp30S2UneSourceQuiDistilleSonCorpsEstAbandonnee() {
        int longueur = 200;
        serveur.programmer("/distillee", Stub.distille("x".repeat(longueur)));

        Erreur erreur = echec(appelPresse(longueur), "/distillee", DELAI);

        assertEquals(Motif.DELAI, erreur.motif());
    }

    @Test
    void uneSourceInjoignableEstSignaleeSansSonAdresse() {
        AppelBorne appel = appel(TAILLE_MAX);
        Erreur erreur = assertThrows(Erreur.class,
                () -> appel.envoyer(ClientsHttp.requete(URI.create("http://localhost:1/x"), DELAI).build()));

        assertEquals(Motif.INJOIGNABLE, erreur.motif());
        assertTrue(erreur.getMessage().startsWith("Factice : source injoignable ("), erreur.getMessage());
        assertFalse(erreur.getMessage().contains("localhost"), erreur.getMessage());
    }

    @Test
    void unAppelInterrompuRetablitLIndicateur() {
        serveur.programmer("/lente", Stub.retenue(200, "{}", Map.of()));
        Thread.currentThread().interrupt();
        try {
            Erreur erreur = echec(appel(TAILLE_MAX), "/lente", DELAI);

            assertEquals(Motif.INJOIGNABLE, erreur.motif());
            assertEquals("Factice : appel interrompu", erreur.getMessage());
            assertTrue(Thread.currentThread().isInterrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void unJsonIllisibleEstUneReponseInvalide() {
        Erreur erreur = assertThrows(Erreur.class,
                () -> appel(TAILLE_MAX).json("{illisible".getBytes(StandardCharsets.UTF_8)));

        assertEquals(Motif.REPONSE_INVALIDE, erreur.motif());
        assertEquals("Factice : réponse illisible", erreur.getMessage());
    }

    @Test
    void laTraductionCommuneDonneLeMotifDeMemeNomDeLaSource() {
        AppelBorne.Traduction traduction = AppelBorne.traduction(Motif.class,
                (motif, message, cause) -> new Erreur(motif, message, cause, null));
        Map<AppelBorne.Defaillance, Motif> attendus = Map.of(
                AppelBorne.Defaillance.TROP_VOLUMINEUSE, Motif.REPONSE_TROP_VOLUMINEUSE,
                AppelBorne.Defaillance.DELAI, Motif.DELAI,
                AppelBorne.Defaillance.INJOIGNABLE, Motif.INJOIGNABLE,
                AppelBorne.Defaillance.INTERROMPU, Motif.INJOIGNABLE,
                AppelBorne.Defaillance.ILLISIBLE, Motif.REPONSE_INVALIDE);
        IllegalStateException cause = new IllegalStateException("cause");
        attendus.forEach((defaillance, motif) -> {
            ErreurSource erreur = traduction.erreur(defaillance, "Factice : message", cause);
            assertEquals(motif, erreur.motif());
            assertEquals("Factice : message", erreur.getMessage());
            assertEquals(cause, erreur.getCause());
        });
    }

    /** Motifs d'une source sans les motifs communs d'un appel borné. */
    enum MotifsIncomplets implements MotifSource {
        DELAI;

        @Override
        public NatureEchec nature() {
            return NatureEchec.ECHEC;
        }
    }

    @Test
    void desMotifsSansLesMotifsCommunsSontRefusesALaConstruction() {
        IllegalArgumentException refus = assertThrows(IllegalArgumentException.class,
                () -> AppelBorne.traduction(MotifsIncomplets.class,
                        (motif, message, cause) -> new Erreur(Motif.DELAI, message, cause, null)));
        assertTrue(refus.getMessage().contains("REPONSE_TROP_VOLUMINEUSE"), refus.getMessage());
    }
}
