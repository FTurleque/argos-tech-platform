package io.argos.observabilite;

import static io.restassured.RestAssured.given;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.execution.PublicationAsynchrone;
import io.argos.ingestion.LancementSynchronisation;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.observabilite.ObservateurEssai.EvenementEssai;
import io.argos.testsupport.Api;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.argos.testsupport.Substitution;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import org.jboss.logging.Logger;
import io.restassured.response.Response;

/**
 * Journaux structurés et corrélés (EXP-13, AUD-DEP-07) : chaque ligne du journal JSON est un objet valide ; les
 * événements d'une requête partagent l'identifiant restitué dans {@code X-Request-Id}, distinct de celui d'une requête
 * concurrente ; une exécution planifiée a son propre identifiant et le nom de sa tâche ; une erreur porte sa pile et
 * sa cause ; aucun jeton n'est écrit.
 */
@QuarkusTest
@TestProfile(ProfilObservabilite.class)
class JournauxJsonTest {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int REQUETES_CONCURRENTES = 6;
    private static final Duration ATTENTE_MAX = Duration.ofSeconds(20);
    private static final String RESSOURCE = "/api/v1/essai-observabilite";
    private static final String ECHEC_DE_LA_TACHE = "exécution de la tâche planifiée " + TacheEssai.IDENTITE + " en échec";

    @Inject
    TacheEssai tache;

    @Inject
    LancementSynchronisation lancement;

    @Inject
    PublicationAsynchrone publication;

    @Inject
    Event<EvenementEssai> evenementEssai;

    @Inject
    MeterRegistry registre;

    @Test
    void exp13S1EvenementsDUneRequeteCorreles() throws InterruptedException, ExecutionException {
        String jeton = Api.jeton("alice");
        ExecutorService appelants = Executors.newFixedThreadPool(REQUETES_CONCURRENTES);
        try {
            List<Future<Appel>> appels = new ArrayList<>();
            for (int rang = 0; rang < REQUETES_CONCURRENTES; rang++) {
                String marqueur = "marqueur-" + UUID.randomUUID();
                Callable<Appel> appel = () -> new Appel(marqueur, given().auth().oauth2(jeton)
                        .queryParam("marqueur", marqueur).when().get(RESSOURCE + "/etapes"));
                appels.add(appelants.submit(appel));
            }
            Set<String> identifiants = new HashSet<>();
            for (Future<Appel> resultat : appels) {
                Appel appel = resultat.get();
                assertEquals(200, appel.reponse().statusCode());
                String identifiant = appel.reponse().header(Correlation.EN_TETE_REPONSE);
                List<JsonNode> evenements = attendreEvenements(ligne -> ligne.path("message").asText()
                        .contains(appel.marqueur()), 2);
                assertEquals(2, evenements.size(), "deux événements par requête");
                evenements.forEach(evenement -> assertEquals(identifiant,
                        evenement.path("mdc").path(Correlation.CLE_CORRELATION).asText(), "identifiant de la requête"));
                identifiants.add(identifiant);
            }
            assertEquals(REQUETES_CONCURRENTES, identifiants.size(), "un identifiant distinct par requête concurrente");
        } finally {
            appelants.shutdownNow();
        }
    }

    @Test
    void exp13S2ExecutionPlanifieeCorrelee() {
        tache.executer();
        tache.executer();
        List<JsonNode> executions = attendreEvenements(ligne -> TacheEssai.MESSAGE.equals(ligne.path("message").asText())
                && ligne.path("mdc").has(Correlation.CLE_CORRELATION), 2);
        Set<String> identifiants = executions.stream()
                .map(evenement -> evenement.path("mdc").path(Correlation.CLE_CORRELATION).asText())
                .collect(Collectors.toSet());
        assertEquals(executions.size(), identifiants.size(), "un identifiant par exécution");
        executions.forEach(evenement -> assertEquals(TacheEssai.IDENTITE,
                evenement.path("mdc").path(Correlation.CLE_TACHE).asText(), "nom de la tâche"));
        assertFalse(identifiants.contains(""), "identifiant présent");
    }

    /** EXP-25-S2 : une erreur sortie d'une tâche sans frontière est journalisée une seule fois avec sa pile (V-1). */
    @Test
    void exp25S2ErreurSansFrontiereJournaliseeUneSeuleFois() {
        String marqueur = "marqueur-" + UUID.randomUUID();
        executerParLePlanificateur(() -> {
            throw new IllegalStateException(marqueur);
        });

        List<JsonNode> piles = evenements(ligne -> ligne.path("exception").toString().contains(marqueur));
        assertEquals(1, piles.size(), "une seule pile : " + piles);
        assertEquals(TacheEssai.IDENTITE, piles.get(0).path("mdc").path(Correlation.CLE_TACHE).asText(), "identité de la tâche");
    }

    /** EXP-25-S1 : une erreur retenue par une frontière garde sa seule pile ; l'échec de la tâche n'en a pas. */
    @Test
    void exp25S1ErreurRetenueParUneFrontiereJournaliseeUneSeuleFois() {
        String marqueur = "marqueur-" + UUID.randomUUID();
        executerParLePlanificateur(() -> {
            ErreursImprevues imprevues = new ErreursImprevues();
            IllegalStateException erreur = new IllegalStateException(marqueur);
            Logger.getLogger(JournauxJsonTest.class).errorf(erreur, "unité en échec %s", marqueur);
            imprevues.retenir(erreur);
            imprevues.relancer();
        });

        List<JsonNode> piles = evenements(ligne -> ligne.path("exception").toString().contains(marqueur));
        assertEquals(1, piles.size(), "une seule pile : " + piles);
        List<JsonNode> echecs = evenements(ligne -> ligne.path("message").asText().startsWith(ECHEC_DE_LA_TACHE)
                && ligne.path("message").asText().contains(IllegalStateException.class.getName()));
        assertFalse(echecs.isEmpty(), "échec de l'exécution journalisé avec le type de l'erreur");
        echecs.forEach(evenement -> assertFalse(evenement.has("exception"), "sans pile : " + evenement));
    }

    /**
     * EXP-28-S1 : l'erreur imprévue d'une synchronisation de fond, déjà journalisée par le synchroniseur, garde sa seule
     * pile ; l'échec du traitement de fond porte la source et le type de l'erreur, sans pile.
     */
    @Test
    void exp28S1SynchronisationDeFondJournaliseeUneSeuleFois() {
        String marqueur = "marqueur-" + UUID.randomUUID();
        SourceSynchronizer synchroniseurEnErreur = new SourceSynchronizer() {
            @Override
            public SyncReport poursuivre(String sourceId, UUID runId) {
                IllegalArgumentException imprevue = new IllegalArgumentException(marqueur);
                Logger.getLogger(JournauxJsonTest.class).errorf(imprevue, "synchronisation %s en échec", sourceId);
                ErreursImprevues.signalerJournalisee(imprevue);
                throw imprevue;
            }
        };

        try (Substitution substitution = Substitution.remplacer(lancement, "synchronizer", synchroniseurEnErreur)) {
            assertTrue(lancement.poursuivreEnFond(marqueur, UUID.randomUUID()), "traitement de fond accepté");
            List<JsonNode> echecs = attendreEvenements(ligne -> ligne.path("message").asText()
                    .startsWith("synchronisation de fond de la source " + marqueur), 1);
            echecs.forEach(evenement -> assertFalse(evenement.has("exception"), "sans pile : " + evenement));
            assertTrue(echecs.get(0).path("message").asText().contains(IllegalArgumentException.class.getName()),
                    "type de l'erreur : " + echecs.get(0));
        }

        List<JsonNode> piles = evenements(ligne -> ligne.path("exception").toString().contains(marqueur));
        assertEquals(1, piles.size(), "une seule pile : " + piles);
    }

    /**
     * EXP-28-S2 : un observateur asynchrone dont deux unités échouent (journalisées par sa frontière, la seconde en
     * erreur supprimée de la première) laisse chaque pile une seule fois ; l'échec de l'événement n'en a pas.
     */
    @Test
    void exp28S2ObservateurADeuxUnitesEnErreurJournaliseUneFoisChaquePile() {
        String premier = "marqueur-" + UUID.randomUUID();
        String second = "marqueur-" + UUID.randomUUID();
        Logger journal = Logger.getLogger(JournauxJsonTest.class);
        double echecsAvant = echecsDeLEvenementEssai();

        publierEtAttendreLEchec(() -> {
            ErreursImprevues imprevues = new ErreursImprevues();
            imprevues.isolerHorsTransaction(journal, "unité " + premier, () -> {
                throw new IllegalArgumentException(premier);
            });
            imprevues.isolerHorsTransaction(journal, "unité " + second, () -> {
                throw new IllegalArgumentException(second);
            });
            imprevues.relancer();
        });

        assertEquals(1, evenements(ligne -> ligne.path("exception").toString().contains(premier)).size(), "première pile");
        assertEquals(1, evenements(ligne -> ligne.path("exception").toString().contains(second)).size(), "seconde pile");
        List<JsonNode> echecs = evenements(ligne -> ligne.path("message").asText()
                .startsWith("observateur asynchrone de l'événement " + EvenementEssai.class.getSimpleName())
                && ligne.path("message").asText().contains(IllegalArgumentException.class.getName())
                && !ligne.has("exception"));
        assertFalse(echecs.isEmpty(), "échec de l'événement journalisé avec le type de l'erreur, sans pile");
        assertEquals(echecsAvant + 1, echecsDeLEvenementEssai(), "échec compté une fois");
    }

    /** Valeur du compteur des échecs asynchrones de l'événement d'essai (zéro tant qu'aucun n'est compté). */
    private double echecsDeLEvenementEssai() {
        Counter compteur = registre.find("argos.evenements.asynchrones.echecs")
                .tag("evenement", EvenementEssai.class.getSimpleName()).counter();
        return compteur == null ? 0 : compteur.count();
    }

    /** EXP-28-S3 : l'erreur imprévue d'un observateur asynchrone sans frontière est journalisée une fois avec sa pile. */
    @Test
    void exp28S3ObservateurSansFrontiereJournaliseUneFoisSaPile() {
        String marqueur = "marqueur-" + UUID.randomUUID();

        publierEtAttendreLEchec(() -> {
            throw new IllegalArgumentException(marqueur);
        });

        List<JsonNode> piles = evenements(ligne -> ligne.path("exception").toString().contains(marqueur));
        assertEquals(1, piles.size(), "une seule pile : " + piles);
        assertTrue(piles.get(0).path("message").asText().contains(EvenementEssai.class.getSimpleName()), "nom de l'événement");
    }

    /** Publie un événement d'essai dont l'observateur exécute {@code action}, puis attend la fin de son échec. */
    private void publierEtAttendreLEchec(Runnable action) {
        assertThrows(CompletionException.class,
                () -> publication.publier(evenementEssai, new EvenementEssai(action)).toCompletableFuture().join());
    }

    /** Fait exécuter l'action par la prochaine échéance de la tâche d'essai, puis attend l'échéance qui la suit. */
    private void executerParLePlanificateur(Runnable action) {
        AtomicInteger avant = new AtomicInteger(-1);
        tache.prochaineExecution(() -> {
            avant.set(evenements(ligne -> TacheEssai.MESSAGE.equals(ligne.path("message").asText())).size());
            action.run();
        });
        Awaitility.await().atMost(ATTENTE_MAX).until(() -> avant.get() >= 0
                && evenements(ligne -> TacheEssai.MESSAGE.equals(ligne.path("message").asText())).size() > avant.get());
    }

    @Test
    void exp13S3ErreurAvecSaCauseEtSaPile() {
        String marqueur = "marqueur-" + UUID.randomUUID();
        String identifiant = Api.enTantQue("alice").queryParam("marqueur", marqueur).when().get(RESSOURCE + "/erreur")
                .then().statusCode(200).extract().header(Correlation.EN_TETE_REPONSE);
        JsonNode evenement = attendreEvenements(ligne -> ligne.path("message").asText().contains(marqueur), 1).get(0);
        assertEquals("ERROR", evenement.path("level").asText());
        assertEquals(identifiant, evenement.path("mdc").path(Correlation.CLE_CORRELATION).asText());
        JsonNode exception = evenement.path("exception");
        assertEquals(IllegalStateException.class.getName(), exception.path("exceptionType").asText());
        assertTrue(exception.path("frames").size() > 0, "pile de l'exception");
        String texte = exception.toString();
        assertTrue(texte.contains(UncheckedIOException.class.getName()) && texte.contains("cause simulée " + marqueur),
                "causes de l'exception : " + texte);
    }

    @Test
    void exp13S4JetonAbsentDesJournaux() {
        String jeton = Api.jeton("alice");
        String marqueur = "marqueur-" + UUID.randomUUID();
        given().auth().oauth2(jeton).queryParam("marqueur", marqueur)
                .when().get(RESSOURCE + "/erreur").then().statusCode(200);
        given().auth().oauth2(jeton).queryParam("marqueur", marqueur)
                .when().get(RESSOURCE + "/erreur-jeton").then().statusCode(200);
        given().auth().oauth2(jeton + "altere").queryParam("marqueur", marqueur)
                .when().get(RESSOURCE + "/etapes").then().statusCode(401);
        attendreEvenements(ligne -> ligne.path("message").asText().contains(marqueur), 1);
        String journal = lireJournal();
        assertFalse(journal.contains(jeton.substring(jeton.lastIndexOf('.') + 1)), "signature du jeton absente");
        assertFalse(journal.contains(jeton), "jeton absent");
    }

    @Test
    void chaqueLigneEstUnObjetJson() {
        Api.enTantQue("alice").queryParam("marqueur", "lignes").when().get(RESSOURCE + "/etapes").then().statusCode(200);
        List<String> lignes = lireJournal().lines().filter(ligne -> !ligne.isBlank()).toList();
        assertFalse(lignes.isEmpty());
        for (String ligne : lignes) {
            assertTrue(analyser(ligne).isObject(), "objet JSON : " + ligne);
        }
    }

    @Test
    void lIdentifiantRecuNEstPasRepris() {
        String impose = "identifiant-impose-par-l-appelant";
        String identifiant = Api.enTantQue("alice").header(Correlation.EN_TETE_REPONSE, impose)
                .queryParam("marqueur", "impose").when().get(RESSOURCE + "/etapes")
                .then().statusCode(200).extract().header(Correlation.EN_TETE_REPONSE);
        assertNotEquals(impose, identifiant);
    }

    private record Appel(String marqueur, Response reponse) {
    }

    /** Événements du journal satisfaisant le critère, attendus jusqu'à en compter {@code minimum}. */
    private static List<JsonNode> attendreEvenements(Predicate<JsonNode> critere, int minimum) {
        return Awaitility.await().atMost(ATTENTE_MAX).until(() -> evenements(critere),
                trouves -> trouves.size() >= minimum);
    }

    private static List<JsonNode> evenements(Predicate<JsonNode> critere) {
        return lireJournal().lines().filter(ligne -> !ligne.isBlank()).map(JournauxJsonTest::analyser).filter(critere).toList();
    }

    private static String lireJournal() {
        try {
            Path journal = Path.of(ProfilObservabilite.JOURNAL);
            return Files.exists(journal) ? Files.readString(journal) : "";
        } catch (IOException erreur) {
            throw new UncheckedIOException(erreur);
        }
    }

    private static JsonNode analyser(String ligne) {
        try {
            return JSON.readTree(ligne);
        } catch (JsonProcessingException erreur) {
            throw new AssertionError("ligne de journal non JSON : " + ligne, erreur);
        }
    }
}
