package io.argos.workspace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.argos.workspace.preference.PreferencesService;
import io.argos.workspace.preference.PreferencesUtilisateur;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Activation d'un profil sans perte (PRF-01, SUJ-03) : l'ajout lit et écrit sous le verrou de la ligne du compte, deux
 * activations simultanées gardent chacune leur profil, et un profil déjà effectif n'est pas ajouté une seconde fois.
 */
@QuarkusTest
class ActivationProfilAtomiqueTest {

    private static final String DEFAUT = "developpeur";
    private static final long DELAI_SECONDES = 60;

    @Inject
    PreferencesService preferences;

    @Inject
    TestDb baseDeTest;

    private UUID compte;

    @BeforeEach
    void preparer() {
        compte = Api.compte("lina");
        effacer();
    }

    @AfterEach
    void effacer() {
        baseDeTest.exec("DELETE FROM workspace_preference_utilisateur WHERE compte_id = ?::uuid", compte.toString());
    }

    private static List<String> effectifs(PreferencesUtilisateur enregistrees) {
        return enregistrees.profilsActifs().isEmpty() ? List.of(DEFAUT) : enregistrees.profilsActifs();
    }

    private static void attendre(CountDownLatch signal) {
        try {
            if (!signal.await(DELAI_SECONDES, TimeUnit.SECONDS)) {
                throw new IllegalStateException("signal attendu");
            }
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("attente interrompue", interrompu);
        }
    }

    /**
     * La première activation tient le verrou de la ligne ; la seconde reste bloquée (verrou en attente dans
     * {@code pg_locks}), puis lit les profils que la première a validés et y ajoute le sien : aucun profil n'est perdu.
     */
    @Test
    void deuxActivationsSimultaneesGardentChacuneLeurProfil() throws InterruptedException, ExecutionException, TimeoutException {
        ExecutorService executeur = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch premiereTientLeVerrou = new CountDownLatch(1);
            CountDownLatch secondeEnAttente = new CountDownLatch(1);
            Future<?> premiere = executeur.submit(() -> preferences.activerProfil(compte, "expert-metier", enregistrees -> {
                premiereTientLeVerrou.countDown();
                attendre(secondeEnAttente);
                return effectifs(enregistrees);
            }));
            attendre(premiereTientLeVerrou);
            Future<?> seconde = executeur.submit(() -> preferences.activerProfil(compte, "artiste",
                    ActivationProfilAtomiqueTest::effectifs));

            Awaitility.await().atMost(DELAI_SECONDES, TimeUnit.SECONDS)
                    .until(() -> baseDeTest.count("SELECT count(*) FROM pg_locks WHERE NOT granted") >= 1);
            assertFalse(seconde.isDone(), "la seconde activation attend le verrou de la ligne");
            secondeEnAttente.countDown();
            premiere.get(DELAI_SECONDES, TimeUnit.SECONDS);
            seconde.get(DELAI_SECONDES, TimeUnit.SECONDS);

            assertEquals(Set.of(DEFAUT, "expert-metier", "artiste"), Set.copyOf(preferences.lire(compte).profilsActifs()));
            assertEquals(3, preferences.lire(compte).profilsActifs().size());
        } finally {
            executeur.shutdownNow();
        }
    }

    /** Un compte sans préférence reçoit les profils effectifs et le profil ajouté ; un profil déjà effectif ne change rien. */
    @Test
    void activationSansLigneEtProfilDejaEffectif() {
        preferences.activerProfil(compte, "expert-metier", ActivationProfilAtomiqueTest::effectifs);
        assertEquals(List.of(DEFAUT, "expert-metier"), preferences.lire(compte).profilsActifs());

        preferences.activerProfil(compte, "expert-metier", ActivationProfilAtomiqueTest::effectifs);
        preferences.activerProfil(compte, DEFAUT, ActivationProfilAtomiqueTest::effectifs);

        assertEquals(List.of(DEFAUT, "expert-metier"), preferences.lire(compte).profilsActifs());
    }
}
