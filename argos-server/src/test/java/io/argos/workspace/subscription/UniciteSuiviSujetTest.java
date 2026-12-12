package io.argos.workspace.subscription;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;
import io.argos.testsupport.Api;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Unicité d'un abonnement personnel à un sujet par compte (INV-2, SUJ-03-S2) : des suivis simultanés du même sujet par le
 * même compte ne créent qu'un abonnement ; deux comptes, ou deux sujets, ne se gênent pas.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class UniciteSuiviSujetTest {

    private static final int SUIVIS_SIMULTANES = 8;
    private static final long DELAI_SECONDES = 60;
    private static final String COMPTES_DU_SUJET = """
            SELECT count(*) FROM subscription WHERE scope = 'PERSONAL' AND owner_user_id = ?
              AND filters->0->>'type' = 'SUJET' AND filters->0->>'value' = ?""";

    @Inject
    TestDb baseDeTest;

    @Inject
    SubscriptionService subscriptions;

    @Inject
    DataSource dataSource;

    private UUID alice;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        alice = Api.compte("alice");
    }

    private static SubscriptionRequest suivi(UUID compte, String sujet) {
        return new SubscriptionRequest("PERSONAL", null, compte,
                List.of(new SubscriptionRequest.Filter("SUJET", sujet)), "in_app", "daily", false, "developpeur");
    }

    /** SUJ-03-S2 : huit suivis simultanés de `python` par le même compte donnent un abonnement, créé une seule fois. */
    @Test
    void suj03S2SuivisSimultanesDuMemeSujetParLeMemeCompte() throws InterruptedException, ExecutionException, TimeoutException {
        ExecutorService executeur = Executors.newFixedThreadPool(SUIVIS_SIMULTANES);
        try {
            CountDownLatch pretsAuDepart = new CountDownLatch(SUIVIS_SIMULTANES);
            CountDownLatch depart = new CountDownLatch(1);
            List<Future<SubscriptionService.Suivi>> suivis = new ArrayList<>();
            for (int rang = 0; rang < SUIVIS_SIMULTANES; rang++) {
                suivis.add(executeur.submit(() -> {
                    pretsAuDepart.countDown();
                    depart.await();
                    return subscriptions.suivreSujet(suivi(alice, "python"), alice);
                }));
            }
            pretsAuDepart.await(DELAI_SECONDES, TimeUnit.SECONDS);
            depart.countDown();

            int crees = 0;
            List<UUID> identifiants = new ArrayList<>();
            for (Future<SubscriptionService.Suivi> futur : suivis) {
                SubscriptionService.Suivi resultat = futur.get(DELAI_SECONDES, TimeUnit.SECONDS);
                crees += resultat.cree() ? 1 : 0;
                identifiants.add(resultat.abonnement().id());
            }

            assertEquals(1, crees, "un seul suivi crée l'abonnement");
            assertEquals(1, identifiants.stream().distinct().count(), "tous les suivis renvoient le même abonnement");
            assertEquals(1, baseDeTest.count(COMPTES_DU_SUJET, alice, "python"));
        } finally {
            executeur.shutdownNow();
        }
    }

    /**
     * INV-2 : le suivi attend le verrou du couple compte et sujet. Une transaction tient ce verrou ; le suivi reste
     * bloqué (verrou en attente dans {@code pg_locks}) sans rien créer, puis aboutit, une seule fois, quand elle valide.
     */
    @Test
    void suj03S2LeSuiviAttendLeVerrouDuCoupleCompteEtSujet() throws InterruptedException, ExecutionException, TimeoutException {
        ExecutorService executeur = Executors.newSingleThreadExecutor();
        try {
            QuarkusTransaction.begin();
            Jdbc.surConnexion(dataSource, "pose du verrou de test impossible", connexion -> Jdbc.lister(connexion,
                    "SELECT pg_advisory_xact_lock(hashtext(?::text))",
                    Jdbc.parametres(SubscriptionService.cleVerrouSuivi(alice, "python")), resultat -> 1));
            Future<SubscriptionService.Suivi> suivi = executeur.submit(() -> subscriptions.suivreSujet(suivi(alice, "python"), alice));

            Awaitility.await().atMost(DELAI_SECONDES, TimeUnit.SECONDS).until(() -> baseDeTest
                    .count("SELECT count(*) FROM pg_locks WHERE locktype = 'advisory' AND NOT granted") == 1);
            assertEquals(false, suivi.isDone(), "le suivi attend le verrou");
            QuarkusTransaction.commit();

            assertEquals(true, suivi.get(DELAI_SECONDES, TimeUnit.SECONDS).cree());
            assertEquals(1, baseDeTest.count(COMPTES_DU_SUJET, alice, "python"));
        } finally {
            executeur.shutdownNow();
        }
    }

    /** INV-2 : l'unicité vaut par compte et par sujet, et la création par l'API générale la respecte aussi. */
    @Test
    void inv2UnAbonnementParCompteEtParSujet() {
        UUID marc = Api.compte("marc");

        assertEquals(true, subscriptions.suivreSujet(suivi(alice, "python"), alice).cree());
        assertEquals(false, subscriptions.suivreSujet(suivi(alice, "python"), alice).cree());
        assertEquals(true, subscriptions.suivreSujet(suivi(alice, "kotlin"), alice).cree());
        assertEquals(true, subscriptions.suivreSujet(suivi(marc, "python"), marc).cree());

        SubscriptionRejectedException refus = assertThrows(SubscriptionRejectedException.class,
                () -> subscriptions.create(suivi(alice, "python"), alice));
        assertEquals("filters", refus.attribute());
        assertEquals(1, baseDeTest.count(COMPTES_DU_SUJET, alice, "python"));
        assertEquals(1, baseDeTest.count(COMPTES_DU_SUJET, alice, "kotlin"));
        assertEquals(1, baseDeTest.count(COMPTES_DU_SUJET, marc, "python"));
    }

    /** Un abonnement qui ne vise que le sujet est seul concerné : le suivi d'un sujet demande ce seul filtre. */
    @Test
    void suivreUnSujetDemandeCeSeulFiltre() {
        SubscriptionRequest deuxFiltres = new SubscriptionRequest("PERSONAL", null, alice,
                List.of(new SubscriptionRequest.Filter("SUJET", "python"), new SubscriptionRequest.Filter("TECHNOLOGY", "java")),
                "in_app", "daily", false, "developpeur");

        assertEquals("filters", assertThrows(SubscriptionRejectedException.class,
                () -> subscriptions.suivreSujet(deuxFiltres, alice)).attribute());
    }

    private static final String INSERTION_SUIVI = """
            INSERT INTO subscription(id, scope, owner_user_id, filters, channel, frequency, mandatory, state, created_at, profil)
            VALUES (gen_random_uuid(), 'PERSONAL', ?, ?::jsonb, 'IN_APP', 'DAILY', false, 'ACTIVE', now(), 'developpeur')""";

    private void inserer(UUID compte, String filtres) {
        Jdbc.surConnexion(dataSource, "insertion du suivi de test impossible", connexion -> Jdbc.modifier(connexion,
                INSERTION_SUIVI, Jdbc.parametres(compte, filtres)));
    }

    /**
     * INV-2, défense en profondeur du verrou : la base refuse un second abonnement personnel dont l'unique filtre est le
     * même sujet pour le même compte, même suspendu ; un autre compte, un autre sujet, un abonnement à plusieurs filtres
     * ou d'un autre type ne sont pas concernés.
     */
    @Test
    void inv2LaBaseRefuseUnDoublonDeSuivi() {
        UUID marc = Api.compte("marc");
        String python = "[{\"type\":\"SUJET\",\"value\":\"python\"}]";
        inserer(alice, python);

        ErreurBase doublon = assertThrows(ErreurBase.class, () -> inserer(alice, python));
        assertTrue(doublon.violationUnicite(), doublon.getMessage());

        baseDeTest.exec("UPDATE subscription SET state = 'SUSPENDED'");
        assertTrue(assertThrows(ErreurBase.class, () -> inserer(alice, python)).violationUnicite(),
                "un suivi suspendu occupe toujours la place");

        inserer(marc, python);
        inserer(alice, "[{\"type\":\"SUJET\",\"value\":\"kotlin\"}]");
        inserer(alice, "[{\"type\":\"SUJET\",\"value\":\"python\"},{\"type\":\"TECHNOLOGY\",\"value\":\"java\"}]");
        inserer(alice, "[{\"type\":\"TECHNOLOGY\",\"value\":\"python\"}]");
        assertEquals(1, baseDeTest.count(COMPTES_DU_SUJET + " AND jsonb_array_length(filters) = 1", alice, "python"));
        assertEquals(5, baseDeTest.count("SELECT count(*) FROM subscription"));
    }
}
