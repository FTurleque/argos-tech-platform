package io.argos.alerting;

import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.Api;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusMock;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Tentatives d'envoi par e-mail à la configuration livrée : cinq au plus (ALR-13), séparées de 1, 2, 4 puis 8 minutes
 * (ALR-14). Aucune propriété {@code argos.alerting.envoi.*} n'est surchargée. Le canal est remplacé par un relais simulé
 * et l'instant de chaque passage est donné à {@link EnvoiAlertes#traiterEnAttente(Instant)} : aucune attente réelle.
 */
@QuarkusTest
class TentativesEnvoiTest {

    private static final Instant PREMIER_PASSAGE = Instant.parse("2026-11-20T10:00:00Z");
    private static final int TENTATIVES_MAX = 5;

    /** Délai exigé après l'échec de rang 1, 2, 3 puis 4. */
    private static final List<Duration> DELAIS = List.of(Duration.ofMinutes(1), Duration.ofMinutes(2), Duration.ofMinutes(4),
            Duration.ofMinutes(8));

    @Inject
    TestDb baseDeTest;

    @Inject
    EnvoiAlertes envoi;

    /** Messages remis au canal, dans l'ordre des tentatives. */
    private final List<UUID> essais = new ArrayList<>();
    private boolean relaisJoignable;
    private UUID alerte;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        Api.nouvelEspace("alice", "Tentatives d'envoi");
        // Classe anonyme : une sous-classe nommée hériterait la portée CDI et deviendrait un second bean.
        QuarkusMock.installMockForType(new CanalEmail() {
            @Override
            public void diffuser(MessageAlerte message) throws EchecDiffusion {
                essais.add(message.alerteId());
                if (!relaisJoignable) {
                    throw new EchecDiffusion("relais injoignable", false, null);
                }
            }
        }, CanalEmail.class);
        alerte = alerteImmediate("GHSA-TENTATIVES");
    }

    /** Alerte immédiate d'alice au canal e-mail, en attente de sa première tentative. */
    private UUID alerteImmediate(String avis) {
        UUID signal = UUID.randomUUID();
        UUID version = UUID.randomUUID();
        baseDeTest.exec("""
                BEGIN;
                INSERT INTO signal(id, source, external_id, modified_at, collected_at, updated_at, content_hash, affected,
                                   current_version_id)
                VALUES ('%1$s', 'OSV', '%3$s', now(), now(), now(), repeat('a', 64), '[]', '%2$s');
                INSERT INTO signal_version(id, signal_id, version_no, content_hash, source_modified_at, collected_at, raw_content)
                VALUES ('%2$s', '%1$s', 1, repeat('a', 64), now(), now(), '{}');
                COMMIT;
                """.formatted(signal, version, avis));
        return message("IMMEDIATE", signal, null, null);
    }

    private UUID message(String nature, UUID signal, String finDePeriode, String cleRadar) {
        UUID id = UUID.randomUUID();
        baseDeTest.exec("INSERT INTO alerte(id, nature, compte_id, canal, signal_id, fin_periode, cle_radar, titre, contenu,"
                + " etat_resume_ia, etat, cree_le) VALUES (?, ?, ?, 'EMAIL', ?::uuid, ?::timestamptz, ?, 'Message', ?::jsonb,"
                + " 'SANS_OBJET', 'EN_ATTENTE', now())", id, nature, Api.compte("alice"), signal, finDePeriode, cleRadar,
                "{\"elements\":[],\"resumeIa\":null,\"etatResumeIa\":\"SANS_OBJET\"}");
        return id;
    }

    /** Fait échouer les tentatives de rang 1 à {@code rang}, chacune à son échéance ; rend l'instant du dernier passage. */
    private Instant echouerJusquAuRang(int rang) {
        Instant passage = PREMIER_PASSAGE;
        envoi.traiterEnAttente(passage);
        for (Duration delai : DELAIS.subList(0, rang - 1)) {
            passage = passage.plus(delai);
            envoi.traiterEnAttente(passage);
        }
        assertEquals(rang, essais.size(), "une tentative à chaque passage");
        return passage;
    }

    /** État, nombre de tentatives comptées et présence d'une échéance. */
    private String etat(UUID id) {
        return baseDeTest.string("SELECT etat || '|' || tentatives || '|' || CASE WHEN prochain_essai IS NULL"
                + " THEN 'sans échéance' ELSE 'programmée' END FROM alerte WHERE id = ?", id);
    }

    @Test
    void alr13S1QuatriemeTentativeEnEchec() {
        Instant troisieme = echouerJusquAuRang(3);
        assertEquals("EN_ATTENTE|3|programmée", etat(alerte));

        Instant quatrieme = troisieme.plus(DELAIS.get(2));
        assertEquals(Map.of(alerte, EnvoiAlertes.Issue.A_RETENTER), envoi.traiterEnAttente(quatrieme));

        assertEquals("EN_ATTENTE|4|programmée", etat(alerte));
        assertEquals(1, baseDeTest.count("SELECT count(*) FROM alerte WHERE id = ? AND prochain_essai = ?::timestamptz", alerte,
                quatrieme.plus(DELAIS.get(3)).toString()), "cinquième tentative programmée");
    }

    @Test
    void alr13S2CinquiemeTentativeEnEchec() {
        Instant quatrieme = echouerJusquAuRang(4);

        assertEquals(Map.of(alerte, EnvoiAlertes.Issue.EN_ECHEC), envoi.traiterEnAttente(quatrieme.plus(DELAIS.get(3))));

        assertEquals(TENTATIVES_MAX, essais.size());
        assertEquals("EN_ECHEC|5|sans échéance", etat(alerte));
        Api.enTantQue("alice").when().get("/api/v1/alertes")
                .then().statusCode(200)
                .body("$", hasSize(1))
                .body("[0].id", equalTo(alerte.toString()))
                .body("[0].etat", equalTo("EN_ECHEC"))
                .body("[0].tentatives", equalTo(TENTATIVES_MAX));
    }

    @Test
    void alr13S3AucuneSixiemeTentative() {
        Instant cinquieme = echouerJusquAuRang(TENTATIVES_MAX);
        assertEquals("EN_ECHEC|5|sans échéance", etat(alerte));
        relaisJoignable = true;
        essais.clear();
        // Témoin : le même passage envoie une autre alerte, le relais étant de nouveau joignable.
        UUID temoin = alerteImmediate("GHSA-TEMOIN");

        Map<UUID, EnvoiAlertes.Issue> issues = envoi.traiterEnAttente(cinquieme.plus(1, ChronoUnit.DAYS));

        assertEquals(Map.of(temoin, EnvoiAlertes.Issue.ENVOYEE), issues);
        assertEquals(List.of(temoin), essais, "seule l'alerte témoin est remise au relais");
        assertEquals("EN_ECHEC|5|sans échéance", etat(alerte));
    }

    /** ALR-13 : la limite vaut pour tout message envoyé par e-mail (décision du porteur du projet, 2026-12-24, Q-3). */
    @Test
    void alr13LaLimiteVautPourChaqueNatureDeMessage() {
        Map<UUID, EnvoiAlertes.Issue> attendues = new HashMap<>();
        attendues.put(alerte, EnvoiAlertes.Issue.EN_ECHEC);
        attendues.put(message("DAILY", null, "2026-11-20T07:00:00Z", null), EnvoiAlertes.Issue.EN_ECHEC);
        attendues.put(message("WEEKLY", null, "2026-11-16T07:00:00Z", null), EnvoiAlertes.Issue.EN_ECHEC);
        attendues.put(message("RAPPEL", null, null, "rappel-essai"), EnvoiAlertes.Issue.EN_ECHEC);
        attendues.put(message("ANNONCE", null, null, "annonce-essai"), EnvoiAlertes.Issue.EN_ECHEC);
        Instant passage = PREMIER_PASSAGE;
        envoi.traiterEnAttente(passage);
        for (Duration delai : DELAIS.subList(0, DELAIS.size() - 1)) {
            passage = passage.plus(delai);
            envoi.traiterEnAttente(passage);
        }
        assertEquals(attendues.size(), baseDeTest.count("SELECT count(*) FROM alerte WHERE etat = 'EN_ATTENTE' AND tentatives = 4"));

        assertEquals(attendues, envoi.traiterEnAttente(passage.plus(DELAIS.get(DELAIS.size() - 1))));

        assertEquals(attendues.size(), baseDeTest.count("SELECT count(*) FROM alerte WHERE etat = 'EN_ECHEC' AND tentatives = 5"));
        assertEquals(attendues.size() * TENTATIVES_MAX, essais.size());
    }

    @Test
    void alr14S1EcheanceExacteApresLePremierEchec() {
        echouerJusquAuRang(1);

        assertEquals(Map.of(alerte, EnvoiAlertes.Issue.A_RETENTER),
                envoi.traiterEnAttente(PREMIER_PASSAGE.plus(1, ChronoUnit.MINUTES)));

        assertEquals(List.of(alerte, alerte), essais, "deuxième tentative faite");
        assertEquals("EN_ATTENTE|2|programmée", etat(alerte));
    }

    @Test
    void alr14S2PassageAvantLEcheance() {
        echouerJusquAuRang(1);

        assertEquals(Map.of(), envoi.traiterEnAttente(PREMIER_PASSAGE.plusSeconds(59)));

        assertEquals(List.of(alerte), essais, "aucune nouvelle tentative");
        assertEquals("EN_ATTENTE|1|programmée", etat(alerte));
        // Témoin : le relais est bien sollicité une seconde plus tard.
        envoi.traiterEnAttente(PREMIER_PASSAGE.plusSeconds(60));
        assertEquals("EN_ATTENTE|2|programmée", etat(alerte));
    }

    @Test
    void alr14S3DelaiDoubleAChaqueEchec() {
        Instant echec = echouerJusquAuRang(2);
        for (int rang = 2; rang < TENTATIVES_MAX; rang++) {
            Instant echeance = echec.plus(DELAIS.get(rang - 1));

            assertEquals(Map.of(), envoi.traiterEnAttente(echeance.minusSeconds(1)), "aucune tentative avant l'échéance");
            assertEquals(rang, essais.size());

            assertEquals(1, envoi.traiterEnAttente(echeance).size(), "tentative faite à l'échéance exacte");
            assertEquals(rang + 1, essais.size());
            echec = echeance;
        }
        assertEquals("EN_ECHEC|5|sans échéance", etat(alerte));
    }
}
