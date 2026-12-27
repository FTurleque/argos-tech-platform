package io.argos.signal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.conservation.PurgesConservation;
import io.argos.testsupport.Api;
import io.argos.testsupport.JeuImpacts;
import io.argos.testsupport.JeuImpacts.Rangs;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Conservation des versions d'avis (EXP-26-S1, S2, S8, S9) : au-delà de 365 jours, seules la version courante, les versions
 * précédentes et les versions citées par un impact restent ; une version plus récente est gardée.
 */
@QuarkusTest
class ConservationVersionsAvisTest {

    private static final Instant MAINTENANT = Instant.parse("2027-12-01T03:45:00Z");
    private static final String AVIS = "GHSA-VERSIONS";
    private static final int ECHUE_JOURS = 400;
    private static final int RECENTE_JOURS = 100;

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuImpacts jeu;

    @Inject
    PurgesConservation purges;

    private UUID signal;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        jeu.avis(AVIS, new Rangs(1, 1));
        signal = jeu.avisId(AVIS, 1);
        baseDeTest.exec("UPDATE signal_version SET collected_at = ? WHERE signal_id = ?", ilYA(ECHUE_JOURS), signal);
    }

    private static OffsetDateTime ilYA(int jours) {
        return MAINTENANT.minus(Duration.ofDays(jours)).atOffset(ZoneOffset.UTC);
    }

    private UUID version(int numero, int ageJours) {
        UUID version = UUID.randomUUID();
        baseDeTest.exec("INSERT INTO signal_version (id, signal_id, version_no, content_hash, source_modified_at,"
                + " collected_at, raw_content) VALUES (?, ?, ?, md5(?) || md5(?), now(), ?, '{}')",
                version, signal, numero, version.toString(), version.toString(), ilYA(ageJours));
        return version;
    }

    private void courante(UUID version) {
        baseDeTest.exec("UPDATE signal SET current_version_id = ? WHERE id = ?", version, signal);
    }

    private void citer(UUID version) {
        UUID projet = jeu.projet(Api.nouvelEspace("alice", "Espace versions"), "Cité", 1);
        jeu.impacts(projet, 1, AVIS, new Rangs(1, 1), "RESOLU");
        baseDeTest.exec("UPDATE project_impact SET signal_version_id = ? WHERE project_id = ?", version, projet);
    }

    private long purger() {
        return purges.executer(MAINTENANT).bilans().stream()
                .collect(Collectors.toMap(PurgesConservation.Bilan::regle, bilan -> bilan))
                .get("versions-avis").supprimees();
    }

    private List<Long> numeros() {
        return java.util.stream.LongStream.rangeClosed(1, 5)
                .filter(numero -> baseDeTest.count("SELECT count(*) FROM signal_version WHERE signal_id = ? AND version_no = ?",
                        signal, numero) == 1)
                .boxed().toList();
    }

    /** EXP-26-S1 : de cinq versions anciennes dont la 2 est citée, restent la 2, la précédente et la courante. */
    @Test
    void exp26S1VersionsAnciennes() {
        UUID citee = version(2, ECHUE_JOURS);
        version(3, ECHUE_JOURS);
        version(4, ECHUE_JOURS);
        courante(version(5, ECHUE_JOURS));
        citer(citee);

        assertEquals(2, purger());

        assertEquals(List.of(2L, 4L, 5L), numeros());
    }

    /** EXP-26-S2 : une version ni courante, ni précédente, ni citée, collectée il y a 100 jours, est conservée. */
    @Test
    void exp26S2VersionRecenteConservee() {
        version(2, RECENTE_JOURS);
        version(3, ECHUE_JOURS);
        courante(version(4, ECHUE_JOURS));

        assertEquals(1, purger(), "seule la version 1, ancienne, est supprimée");

        assertEquals(List.of(2L, 3L, 4L), numeros());
    }

    /** Versions restantes quand la 2, ni courante, ni précédente, ni citée, a l'âge donné ; la 1 est échue. */
    private List<Long> numerosAvecVersionAgeeDe(Duration age) {
        UUID version = version(2, RECENTE_JOURS);
        baseDeTest.exec("UPDATE signal_version SET collected_at = ? WHERE id = ?",
                MAINTENANT.minus(age).atOffset(ZoneOffset.UTC), version);
        version(3, ECHUE_JOURS);
        courante(version(4, ECHUE_JOURS));
        purger();
        return numeros();
    }

    @Test
    void exp26S8VersionALaDureeExacteConservee() {
        assertEquals(List.of(2L, 3L, 4L), numerosAvecVersionAgeeDe(Duration.ofDays(365)));
    }

    @Test
    void exp26S9VersionJusteAuDelaSupprimee() {
        assertEquals(List.of(3L, 4L), numerosAvecVersionAgeeDe(Duration.ofDays(365).plusSeconds(1)));
    }

    /**
     * Source revenue à un contenu antérieur (COL-10) : la courante n'est plus la plus haute ; restent la courante, la
     * version immédiatement inférieure et la plus haute, publiée juste avant le retour.
     */
    @Test
    void retourAUnContenuAnterieurGardeLesVersionsPrecedentes() {
        version(2, ECHUE_JOURS);
        courante(version(3, ECHUE_JOURS));
        version(4, ECHUE_JOURS);
        version(5, ECHUE_JOURS);

        assertEquals(2, purger());

        assertEquals(List.of(2L, 3L, 5L), numeros());
    }
}
