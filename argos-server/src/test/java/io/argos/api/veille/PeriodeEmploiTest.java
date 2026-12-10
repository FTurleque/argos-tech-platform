package io.argos.api.veille;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/** Libellé de période d'un indicateur du marché du travail ({@code ElementsEmploi.periode}), sans base ni conteneur. */
class PeriodeEmploiTest {

    private static String periode(String debut, String fin, boolean avecAnnee) {
        return ElementsEmploi.periode(LocalDate.parse(debut), LocalDate.parse(fin), avecAnnee);
    }

    @Test
    void trimestreCivilNommeParSonRang() {
        assertEquals("1er trimestre 2026", periode("2026-01-01", "2026-03-31", true));
        assertEquals("3e trimestre 2026", periode("2026-07-01", "2026-09-30", true));
        assertEquals("4e trimestre", periode("2026-10-01", "2026-12-31", false));
    }

    @Test
    void troisMoisHorsTrimestreCivilDonnentLesBornes() {
        assertEquals("du 1 février 2026 au 30 avril 2026", periode("2026-02-01", "2026-04-30", true));
    }

    @Test
    void moisCivilNommeAvecOuSansAnnee() {
        assertEquals("septembre 2026", periode("2026-09-01", "2026-09-30", true));
        assertEquals("septembre", periode("2026-09-01", "2026-09-30", false));
    }

    @Test
    void anneeCivileNommeeParSonMillesime() {
        assertEquals("2026", periode("2026-01-01", "2026-12-31", true));
        assertEquals("2026", periode("2026-01-01", "2026-12-31", false));
    }

    @Test
    void douzeMoisHorsAnneeCivileDonnentLesBornes() {
        assertEquals("du 1 juillet 2025 au 30 juin 2026", periode("2025-07-01", "2026-06-30", true));
    }

    @Test
    void periodeNonAligneeDonneLesBornes() {
        assertEquals("du 1 avril 2026 au 15 mai 2026", periode("2026-04-01", "2026-05-15", true));
        assertEquals("du 2 septembre 2026 au 1 octobre 2026", periode("2026-09-02", "2026-10-01", true));
        assertEquals("du 1 janvier 2026 au 28 février 2026", periode("2026-01-01", "2026-02-28", true));
    }
}
