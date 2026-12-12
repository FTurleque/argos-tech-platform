package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.commun.securite.Caller;
import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.argos.workspace.subscription.SubscriptionRequest;
import io.argos.workspace.subscription.SubscriptionService;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Un baromètre n'est ni un signal ni un critère de recherche (EMP-08) : l'abonnement qui le suit ne retient aucun signal ni
 * élément d'entité et ne donne aucun motif, même quand des signaux existent. Le contrôle des métiers est remplacé par
 * l'enregistrement direct de l'abonnement dans la base : seul le dépliage des filtres est visé ici.
 */
@QuarkusTest
class BarometresHorsSignauxTest {

    @Inject
    TestDb baseDeTest;

    @Inject
    SubscriptionService subscriptions;

    @Inject
    SignauxAbonnements signauxAbonnements;

    private UUID ines;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        ines = Api.compte("ines");
    }

    private SignauxAbonnements.Correspondances retenus() {
        Caller appelant = new Caller(ines, Set.of(), Set.of(), false, Set.of());
        return signauxAbonnements.pour(subscriptions.activeFor(ines, Set.of()), appelant);
    }

    /** EMP-08 : l'abonnement à un baromètre ne retient rien et le libellé de ses motifs ne le cite pas. */
    @Test
    void emp08UnBarometreNeRetientAucunSignal() {
        Api.enTantQue("ines").contentType(io.restassured.http.ContentType.JSON)
                .body("{\"scope\":\"PERSONAL\",\"filters\":[{\"type\":\"TECHNOLOGY\",\"value\":\"java\"}],"
                        + "\"channel\":\"in_app\",\"frequency\":\"daily\",\"mandatory\":false}")
                .when().post("/api/v1/subscriptions").then().statusCode(201);
        baseDeTest.exec("""
                INSERT INTO subscription (id, scope, owner_user_id, filters, channel, frequency, mandatory, state, created_at, profil)
                VALUES (?, 'PERSONAL', ?, ?::jsonb, 'IN_APP', 'DAILY', false, 'ACTIVE', now(), 'emploi')
                """, UUID.randomUUID(), ines, "[{\"type\":\"BAROMETRE\",\"value\":\"M1805:FR\"}]");

        SignauxAbonnements.Correspondances retenus = retenus();

        assertTrue(retenus.signaux().isEmpty());
        assertTrue(retenus.entites().isEmpty());
        assertEquals(List.of(), retenus.motifs().values().stream().flatMap(List::stream)
                .filter(motif -> motif.toString().contains("BAROMETRE")).toList());
        assertEquals(2, subscriptions.activeFor(ines, Set.of()).size());
        assertEquals(new SubscriptionRequest.Filter("BAROMETRE", "M1805:FR"), subscriptions.activeFor(ines, Set.of()).stream()
                .flatMap(abonnement -> abonnement.filters().stream()).filter(filtre -> "BAROMETRE".equals(filtre.type()))
                .findFirst().orElseThrow());
    }
}
