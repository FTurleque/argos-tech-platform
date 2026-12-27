package io.argos.impact;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.conservation.PurgesConservation;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.inventory.InventoryService;
import io.argos.inventory.ProjectDirectory;
import io.argos.testsupport.Api;
import io.argos.testsupport.Asynchrone;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.JeuImpacts;
import io.argos.testsupport.JeuImpacts.Rangs;
import io.argos.testsupport.PassageCorrelation;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Conservation des impacts résolus (EXP-26-S5, S6, S8, S9, COR-11-S1) : seul un impact résolu par le système depuis plus de
 * 365 jours est supprimé, avec son historique ; une nouvelle vérification crée un seul impact ouvert.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class ConservationImpactsResolusTest {

    private static final String LIB = "pkg:maven/org.exemple/resolue";
    private static final String AVIS = "GHSA-RESOLU";
    private static final int ECHU_JOURS = 400;
    private static final int RECENT_JOURS = 300;

    @Inject
    TestDb baseDeTest;

    @Inject
    JeuImpacts jeu;

    @Inject
    Asynchrone asynchrone;

    @Inject
    ProjectDirectory projects;

    @Inject
    InventoryService inventories;

    @Inject
    SourceSynchronizer synchronizer;

    @Inject
    PurgesConservation purges;

    @Inject
    PassageCorrelation passageCorrelation;

    private UUID espace;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        espace = Api.nouvelEspace("alice", "Espace impacts résolus");
    }

    private long purger() {
        return purger(Instant.now());
    }

    private long purger(Instant instant) {
        return purges.executer(instant).bilans().stream()
                .collect(Collectors.toMap(PurgesConservation.Bilan::regle, bilan -> bilan))
                .get("impacts-resolus").supprimees();
    }

    /** Impact du composant donné, avec sa dernière transition vieille de {@code jours} jours. */
    private UUID impact(UUID projet, int composant, String etat, int jours, boolean systeme) {
        jeu.impacts(projet, composant, "GHSA-PURGE", new Rangs(1, 1), etat);
        UUID impact = baseDeTest.uuid("SELECT i.id FROM project_impact i JOIN component c ON c.id = i.component_id"
                + " WHERE i.project_id = ? AND c.package_key = ?", projet, "pkg:maven/org.jeu/lib-" + composant);
        baseDeTest.exec("UPDATE project_impact SET updated_at = now() - make_interval(days => ?) WHERE id = ?", jours, impact);
        baseDeTest.exec("INSERT INTO project_impact_transition (id, impact_id, workspace_id, from_state, to_state,"
                + " actor_account_id, actor_system, reason, occurred_at) VALUES (gen_random_uuid(), ?, ?, 'OUVERT', ?, ?, ?,"
                + " 'motif', now() - make_interval(days => ?))", impact, espace, etat,
                systeme ? null : Api.compte("alice"), systeme, jours);
        return impact;
    }

    private long enregistres(UUID impact) {
        return baseDeTest.count("SELECT count(*) FROM project_impact WHERE id = ?", impact);
    }

    private long transitions(UUID impact) {
        return baseDeTest.count("SELECT count(*) FROM project_impact_transition WHERE impact_id = ?", impact);
    }

    /** EXP-26-S5 : résolutions humaines, impacts écartés et résolutions récentes conservés. */
    @Test
    void exp26S5SeulLImpactResoluParLeSystemeEchuEstSupprime() {
        jeu.avis("GHSA-PURGE", new Rangs(1, 1));
        UUID projet = jeu.projet(espace, "Portail", 4);
        UUID echu = impact(projet, 1, "RESOLU", ECHU_JOURS, true);
        UUID parUnContributeur = impact(projet, 2, "RESOLU", ECHU_JOURS, false);
        UUID ecarte = impact(projet, 3, "ECARTE", ECHU_JOURS, false);
        UUID recent = impact(projet, 4, "RESOLU", RECENT_JOURS, true);

        assertEquals(1, purger());

        assertEquals(0, enregistres(echu));
        assertEquals(0, transitions(echu), "l'historique part avec l'impact");
        for (UUID conserve : List.of(parUnContributeur, ecarte, recent)) {
            assertEquals(1, enregistres(conserve));
            assertEquals(1, transitions(conserve));
        }
    }

    /** Impact résolu par le système dont la dernière transition a exactement l'âge donné, après une purge. */
    private UUID impactPurgeALAge(Duration age) {
        jeu.avis("GHSA-PURGE", new Rangs(1, 1));
        UUID impact = impact(jeu.projet(espace, "Portail", 1), 1, "RESOLU", RECENT_JOURS, true);
        Instant purge = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        OffsetDateTime transition = purge.minus(age).atOffset(ZoneOffset.UTC);
        baseDeTest.exec("UPDATE project_impact SET updated_at = ? WHERE id = ?", transition, impact);
        baseDeTest.exec("UPDATE project_impact_transition SET occurred_at = ? WHERE impact_id = ?", transition, impact);
        purger(purge);
        return impact;
    }

    @Test
    void exp26S8ImpactALaDureeExacteConserve() {
        UUID impact = impactPurgeALAge(Duration.ofDays(365));
        assertEquals(1, enregistres(impact));
        assertEquals(1, transitions(impact));
    }

    @Test
    void exp26S9ImpactJusteAuDelaSupprimeAvecSonHistorique() {
        UUID impact = impactPurgeALAge(Duration.ofDays(365).plusSeconds(1));
        assertEquals(0, enregistres(impact));
        assertEquals(0, transitions(impact));
    }

    private UUID publier(String modifie, String corrige) {
        Fixtures.stubOsv(AVIS, modifie, Fixtures.osv(AVIS, modifie, "Maven", "org.exemple:resolue", LIB, "0", corrige));
        synchronizer.synchronize("OSV");
        passageCorrelation.executer();
        asynchrone.attendre();
        return baseDeTest.uuid("SELECT id FROM signal WHERE external_id = ?", AVIS);
    }

    /**
     * EXP-26-S6, COR-11-S1 : l'impact résolu par le système reste consultable pendant la durée, puis purgé ; la
     * republication d'une plage qui couvre de nouveau le composant crée un seul impact ouvert, sans historique.
     */
    @Test
    void exp26S6ImpactPurgeDeNouveauVerifie() {
        UUID projet = projects.create(espace, "app", null, null);
        inventories.importSbom(projet, Fixtures.cyclonedx("1.6", Instant.now().minus(2, ChronoUnit.DAYS).toString(),
                List.<String[]>of(new String[] {"c0", LIB + "@1.2.0"}), List.of("c0")).getBytes(StandardCharsets.UTF_8), "ci");
        asynchrone.attendre();
        UUID signal = publier("2026-11-10T00:00:00Z", "1.3.0");
        publier("2026-11-11T00:00:00Z", "1.1.0");
        UUID resolu = baseDeTest.uuid("SELECT id FROM project_impact WHERE signal_id = ? AND state = 'RESOLU'", signal);
        assertEquals(0, purger(), "résolu depuis moins de 365 jours : consultable");
        Api.enTantQue("alice").when().get("/api/v1/impacts/" + resolu).then().statusCode(200);
        baseDeTest.exec("UPDATE project_impact SET updated_at = updated_at - interval '400 days' WHERE id = ?", resolu);
        baseDeTest.exec("UPDATE project_impact_transition SET occurred_at = occurred_at - interval '400 days'"
                + " WHERE impact_id = ?", resolu);

        assertEquals(1, purger());
        publier("2026-11-12T00:00:00Z", "1.4.0");

        assertEquals(1, baseDeTest.count("SELECT count(*) FROM project_impact WHERE signal_id = ? AND project_id = ?",
                signal, projet));
        UUID recree = baseDeTest.uuid("SELECT id FROM project_impact WHERE signal_id = ?", signal);
        assertEquals("OUVERT", baseDeTest.string("SELECT state FROM project_impact WHERE id = ?", recree));
        assertEquals(0, transitions(recree));
    }
}
