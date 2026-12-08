package io.argos.impact;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.catalog.sujet.CataloguesDeTest;
import io.argos.releaseradar.CalendrierSorties;
import io.argos.releaseradar.CyclesDeVie;
import io.argos.testsupport.RadarFixtures;
import io.argos.testsupport.RadarFixtures.Cycle;
import io.argos.testsupport.StubServer;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Synchronisation quotidienne du calendrier pour les produits des fiches de sujets (PRF-15-S3, tâche 2.3) : un produit
 * d'une fiche se synchronise sans référentiel d'espace, son échec garde ses échéances connues et son état de fraîcheur
 * reste consultable avec celui des autres produits.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class SynchronisationProduitsDesSujetsTest {

    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);
    private static final Instant PREMIERE = Instant.parse("2027-03-01T07:00:00Z");
    private static final Instant SECONDE = Instant.parse("2027-03-02T07:00:00Z");
    private static final LocalDate DEBUT = LocalDate.of(2020, 1, 1);
    private static final LocalDate FIN = LocalDate.of(2035, 12, 31);

    @Inject
    TestDb baseDeTest;

    @Inject
    RadarProjets radar;

    @Inject
    CyclesDeVie cycles;

    @Inject
    CalendrierSorties calendrier;

    @BeforeEach
    void reinitialiser() {
        baseDeTest.reset();
    }

    @Test
    void prf15S3LesProduitsDesFichesSontSynchronisesEtLeurEchecGardeLesEcheancesConnues() {
        RadarFixtures.publier("produit-sujet", RadarFixtures.reponse("produit-sujet",
                new Cycle("3", LocalDate.of(2025, 1, 1), LocalDate.of(2028, 1, 1), false, null, null)));
        RadarFixtures.publier("autre-produit", RadarFixtures.reponse("autre-produit",
                new Cycle("9", LocalDate.of(2025, 1, 1), LocalDate.of(2029, 1, 1), false, null, null)));
        try (Substitution catalogue = Substitution.remplacer(radar, "sujets", CataloguesDeTest.avec(CataloguesDeTest.fiche(
                "sujet-test", CataloguesDeTest.criteres(null, null, null, List.of("produit-sujet", "autre-produit")), null)))) {
            RadarProjets.Bilan premiere = radar.actualiser(JOUR, PREMIERE);
            assertEquals(Map.of("autre-produit", "A_JOUR", "produit-sujet", "A_JOUR"), premiere.produits());
            assertEquals(2, calendrier.echeancesProduits(List.of("produit-sujet"), DEBUT, FIN).size(), "sortie et fin de support");

            StubServer.programmer("/endoflife/api/v1/products/produit-sujet", StubServer.Stub.status(503));
            RadarProjets.Bilan seconde = radar.actualiser(JOUR.plusDays(1), SECONDE);

            assertEquals(Map.of("autre-produit", "A_JOUR", "produit-sujet", "EN_ERREUR"), seconde.produits());
            assertEquals(2, calendrier.echeancesProduits(List.of("produit-sujet"), DEBUT, FIN).size(),
                    "échéances connues conservées");
            List<CyclesDeVie.EtatProduit> etats = cycles.etats(List.of("produit-sujet", "autre-produit"));
            assertEquals(List.of("autre-produit", "produit-sujet"), etats.stream().map(CyclesDeVie.EtatProduit::produit).toList());
            CyclesDeVie.EtatProduit enErreur = etats.get(1);
            assertEquals("EN_ERREUR", enErreur.etat());
            assertEquals(PREMIERE, enErreur.dernierSucces());
            assertEquals("réponse HTTP 503", enErreur.derniereErreur());
            assertEquals("A_JOUR", etats.get(0).etat());
        }
    }
}
