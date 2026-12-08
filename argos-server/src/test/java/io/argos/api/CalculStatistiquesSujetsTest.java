package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.catalog.sujet.CataloguesDeTest;
import io.argos.catalog.sujet.StatistiquesSujets;
import io.argos.commun.ErreurBase;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.releaseradar.CyclesDeVie;
import io.argos.testsupport.Api;
import io.argos.testsupport.Fixtures;
import io.argos.testsupport.RadarFixtures;
import io.argos.testsupport.RadarFixtures.Cycle;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Recalcul quotidien des indicateurs des sujets (SUJ-06, tâche 5.2) : éléments des 30 derniers jours (signaux et
 * échéances que retiendrait un abonnement au sujet) ; un échec garde les valeurs précédentes.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class CalculStatistiquesSujetsTest {

    private static final String PAQUET = "pkg:maven/org.exemple/statistique";
    private static final Instant JOUR_DE_L_AVIS = Instant.parse("2026-01-15T06:00:00Z");
    private static final Instant BIEN_APRES = Instant.parse("2026-06-01T06:00:00Z");

    @Inject
    TestDb baseDeTest;

    @Inject
    CalculStatistiquesSujets calcul;

    @Inject
    StatistiquesSujets statistiques;

    @Inject
    SourceSynchronizer synchronizer;

    @Inject
    CyclesDeVie cyclesDeVie;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        Fixtures.stubOsv("GHSA-STAT-1", "2026-01-05T00:00:00Z",
                Fixtures.osv("GHSA-STAT-1", "2026-01-05T00:00:00Z", "Maven", "org.exemple:statistique", PAQUET, "0", "2.0.0"));
        synchronizer.synchronize("OSV");
        RadarFixtures.publier("produit-stat", RadarFixtures.reponse("produit-stat",
                new Cycle("3", LocalDate.of(2026, 1, 10), LocalDate.of(2030, 1, 1), false, null, null)));
        cyclesDeVie.synchroniser(java.util.List.of("produit-stat"), JOUR_DE_L_AVIS);
    }

    private Substitution catalogue() {
        return Substitution.remplacer(calcul, "sujets", CataloguesDeTest.avec(
                CataloguesDeTest.fiche("avis", CataloguesDeTest.criteres(null, java.util.List.of(PAQUET), null, null), null),
                CataloguesDeTest.fiche("calendrier",
                        CataloguesDeTest.criteres(null, null, null, java.util.List.of("produit-stat")), null),
                CataloguesDeTest.fiche("vide", CataloguesDeTest.criteres(java.util.List.of("rien"), null, null, null), null)));
    }

    private Map<String, StatistiquesSujets.Statistique> lire() {
        return statistiques.lire(Api.compte("ines"));
    }

    /** Un avis publié le 2026-01-01 et une sortie du 2026-01-10 font un élément chacun, 15 jours plus tard. */
    @Test
    void elementsDesTrenteDerniersJours() {
        try (Substitution catalogue = catalogue()) {
            assertEquals(3, calcul.calculer(JOUR_DE_L_AVIS));
        }

        Map<String, StatistiquesSujets.Statistique> lues = lire();
        assertEquals(1, lues.get("avis").elements30j(), "l'avis du paquet");
        assertEquals(1, lues.get("calendrier").elements30j(), "la sortie du produit, la fin de support est lointaine");
        assertEquals(0, lues.get("vide").elements30j());
        assertEquals(JOUR_DE_L_AVIS, lues.get("avis").calculeLe());
        assertNull(lues.get("avis").comptes(), "personne ne suit ces sujets");
    }

    /** Cinq mois plus tard, plus rien ne relève des 30 derniers jours. */
    @Test
    void lesElementsAnciensNeComptentPlus() {
        try (Substitution catalogue = catalogue()) {
            calcul.calculer(BIEN_APRES);
        }

        Map<String, StatistiquesSujets.Statistique> lues = lire();
        assertEquals(0, lues.get("avis").elements30j());
        assertEquals(0, lues.get("calendrier").elements30j());
    }

    /** Un échec d'accès aux données est journalisé : les valeurs précédentes et leur date restent. */
    @Test
    void unEchecGardeLesValeursPrecedentes() {
        try (Substitution catalogue = catalogue()) {
            calcul.calculer(JOUR_DE_L_AVIS);
            StatistiquesSujets enPanne = new StatistiquesSujets() {
                @Override
                public int recalculer(Map<String, Integer> elementsParSujet, Instant calculeLe) {
                    throw new ErreurBase("base injoignable", new java.sql.SQLException("panne simulée"));
                }
            };
            try (Substitution panne = Substitution.remplacer(calcul, "statistiques", enPanne)) {
                calcul.planifiee();
            }
        }

        assertEquals(JOUR_DE_L_AVIS, lire().get("avis").calculeLe());
        assertEquals(1, lire().get("avis").elements30j());
    }
}
