package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.catalog.sujet.CataloguesDeTest;
import io.argos.catalog.sujet.FicheSujet;
import io.argos.catalog.sujet.StatistiquesSujets;
import io.argos.commun.ErreurBase;
import io.argos.ingestion.SourceSynchronizer;
import io.argos.releaseradar.CyclesDeVie;
import io.argos.signal.SignalQueries;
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
    SignauxAbonnements signauxAbonnements;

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

    /**
     * Un signal est daté de sa publication, à défaut de sa modification, comme dans « Ma veille » ([QUESTION] Q-17 de
     * {@code suivre-des-sujets}) : un avis publié il y a 61 jours et modifié il y a 2 jours ne compte pas.
     */
    @Test
    void unSignalEstDateDeSaPublicationEtNonDeSaModification() {
        Fixtures.stubOsv("GHSA-STAT-2", "2026-03-01T00:00:00Z",
                Fixtures.osv("GHSA-STAT-2", "2026-03-01T00:00:00Z", "Maven", "org.exemple:statistique", PAQUET, "0", "2.0.0"));
        synchronizer.synchronize("OSV");

        try (Substitution catalogue = catalogue()) {
            calcul.calculer(Instant.parse("2026-03-03T06:00:00Z"));
        }

        assertEquals(0, lire().get("avis").elements30j(), "publié le 2026-01-01, modifié le 2026-03-01");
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

    /**
     * Un sujet dont la recherche lève une erreur imprévue n'arrête pas le recalcul des autres : sa valeur précédente
     * est conservée, les autres sont recalculées, et l'erreur est relancée en fin de passe (arc42 §8.5).
     */
    @Test
    void unSujetEnErreurImprevueNEmpechePasLesAutres() {
        IllegalStateException illisible = new IllegalStateException("paquets affectés illisibles");
        SignauxAbonnements enErreur = new SignauxAbonnements() {
            @Override
            public List<SignalQueries.SignalView> signauxDuSujet(FicheSujet fiche, SignalQueries.Resume resume) {
                if ("avis".equals(fiche.identifiant())) {
                    throw illisible;
                }
                return signauxAbonnements.signauxDuSujet(fiche, resume);
            }
        };
        try (Substitution catalogue = catalogue()) {
            calcul.calculer(JOUR_DE_L_AVIS);
            assertEquals(1, lire().get("calendrier").elements30j());
            try (Substitution erreur = Substitution.remplacer(calcul, "signauxAbonnements", enErreur)) {
                assertSame(illisible, assertThrows(IllegalStateException.class, () -> calcul.calculer(BIEN_APRES)));
            }
        }

        Map<String, StatistiquesSujets.Statistique> lues = lire();
        assertEquals(1, lues.get("avis").elements30j(), "valeur précédente du sujet en erreur");
        assertEquals(0, lues.get("calendrier").elements30j(), "recalculé malgré l'erreur d'un autre sujet");
        assertEquals(BIEN_APRES, lues.get("calendrier").calculeLe());
        assertEquals(java.util.Set.of("avis", "calendrier", "vide"), lues.keySet(), "aucun sujet n'est retiré");
    }

    /** Sans valeur précédente, un sujet en erreur reste absent ; les autres sont écrits et l'erreur est relancée. */
    @Test
    void unSujetEnErreurSansValeurPrecedenteResteAbsent() {
        SignauxAbonnements enErreur = new SignauxAbonnements() {
            @Override
            public List<SignalQueries.SignalView> signauxDuSujet(FicheSujet fiche, SignalQueries.Resume resume) {
                if ("avis".equals(fiche.identifiant())) {
                    throw new IllegalStateException("paquets affectés illisibles");
                }
                return signauxAbonnements.signauxDuSujet(fiche, resume);
            }
        };
        try (Substitution catalogue = catalogue(); Substitution erreur = Substitution.remplacer(calcul, "signauxAbonnements", enErreur)) {
            assertThrows(IllegalStateException.class, () -> calcul.calculer(JOUR_DE_L_AVIS));
        }

        assertEquals(java.util.Set.of("calendrier", "vide"), lire().keySet());
    }
}
