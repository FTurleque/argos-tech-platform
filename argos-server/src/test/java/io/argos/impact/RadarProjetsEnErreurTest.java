package io.argos.impact;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.argos.catalog.standard.ReferentielStandardsEnBase;
import io.argos.catalog.sujet.CataloguesDeTest;
import io.argos.releaseradar.CyclesDeVie;

/**
 * Frontières d'erreur de l'actualisation du radar (EXP-24-S2) : l'erreur imprévue d'une étape ou d'un espace n'empêche
 * pas la suite, puis elle est relancée. Les collaborateurs sont des doubles : aucun conteneur ni aucune base.
 */
class RadarProjetsEnErreurTest {

    private static final LocalDate JOUR = LocalDate.of(2027, 3, 1);
    private static final Instant MAINTENANT = Instant.parse("2027-03-01T07:00:00Z");

    @Test
    void synchronisationEnErreurImprevueNEmpechePasLesDettes() {
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");
        List<UUID> espacesTraites = new ArrayList<>();
        UUID espace = UUID.randomUUID();
        RadarProjets radar = new RadarProjets();
        radar.sujets = CataloguesDeTest.vide();
        radar.referentiel = referentiel(List.of(espace), espacesTraites, null, imprevue);
        radar.cycles = new CyclesDeVie() {
            @Override
            public Map<String, String> synchroniser(Collection<String> produits, Instant maintenant) {
                throw imprevue;
            }
        };

        assertSame(imprevue, assertThrows(IllegalArgumentException.class, () -> radar.actualiser(JOUR, MAINTENANT)));
        assertEquals(List.of(espace), espacesTraites, "les dettes sont calculées sur le calendrier déjà connu");
    }

    /**
     * PRF-15-S3 : la synchronisation quotidienne porte sur les produits des référentiels d'espaces et sur ceux des
     * fiches de sujets, sans doublon.
     */
    @Test
    void synchroniseLesProduitsDesReferentielsEtDesFichesDesSujets() {
        List<String> synchronises = new ArrayList<>();
        RadarProjets radar = new RadarProjets();
        radar.referentiel = referentiel(List.of(), new ArrayList<>(), null, null);
        radar.sujets = CataloguesDeTest.avec(
                CataloguesDeTest.fiche("sujet-a", CataloguesDeTest.criteres(null, null, null, List.of("biblio", "produit-a")),
                        null),
                CataloguesDeTest.fiche("sujet-b", CataloguesDeTest.criteres(null, null, null, List.of("produit-b")), null));
        radar.cycles = new CyclesDeVie() {
            @Override
            public Map<String, String> synchroniser(Collection<String> produits, Instant maintenant) {
                synchronises.addAll(produits);
                return Map.of();
            }
        };

        radar.actualiser(JOUR, MAINTENANT);

        assertEquals(List.of("biblio", "produit-a", "produit-b"), synchronises);
    }

    @Test
    void espaceEnErreurImprevueNEmpechePasLesDettesDuSuivant() {
        IllegalArgumentException imprevue = new IllegalArgumentException("erreur imprévue simulée");
        List<UUID> espacesTraites = new ArrayList<>();
        UUID fautif = UUID.randomUUID();
        UUID suivant = UUID.randomUUID();
        RadarProjets radar = new RadarProjets();
        radar.referentiel = referentiel(List.of(fautif, suivant), espacesTraites, fautif, imprevue);

        assertSame(imprevue, assertThrows(IllegalArgumentException.class, () -> radar.enregistrerDettes(JOUR, MAINTENANT)));
        assertEquals(List.of(fautif, suivant), espacesTraites);
    }

    /**
     * Référentiel sans technologie suivie, qui note chaque espace lu et lève {@code erreur} pour l'espace
     * {@code fautif} ({@code null} : aucun).
     */
    private static ReferentielStandardsEnBase referentiel(List<UUID> espaces, List<UUID> lus, UUID fautif, RuntimeException erreur) {
        // Classe anonyme : une sous-classe nommée hériterait la portée CDI et deviendrait un second bean.
        return new ReferentielStandardsEnBase() {
            @Override
            public List<String> produitsSuivis() {
                return List.of("biblio");
            }

            @Override
            public List<UUID> espacesSuivis() {
                return espaces;
            }

            @Override
            public List<TechnologieSuivie> technologies(Collection<UUID> demandes, boolean avecProduitSeulement) {
                lus.addAll(demandes);
                if (demandes.stream().anyMatch(demande -> demande.equals(fautif))) {
                    throw erreur;
                }
                return List.of();
            }
        };
    }
}
