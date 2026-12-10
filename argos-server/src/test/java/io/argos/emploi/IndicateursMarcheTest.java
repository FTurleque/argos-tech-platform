package io.argos.emploi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Restitution des indicateurs d'un baromètre (EMP-05, EMP-06, INV-9) : dernière publication de chaque indicateur et valeur de
 * la période précédente de même durée, jamais d'un autre territoire ni d'une autre durée ; l'unité d'un salaire est celle
 * publiée ; un couple sans publication n'a aucun indicateur.
 */
@QuarkusTest
class IndicateursMarcheTest {

    private static final IdentifiantBarometre RHONE = new IdentifiantBarometre("M1805", "DEP-69");

    @Inject
    TestDb baseDeTest;

    @Inject
    IndicateursMarche indicateurs;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
    }

    private void texte(String barometre, String territoire, String indicateur, String debut, String fin, String valeur) {
        baseDeTest.exec("INSERT INTO emploi_publication (id, code_rome, territoire, indicateur, periode_debut, periode_fin,"
                + " valeur_texte, publie_le, collecte_le) VALUES (?, ?, ?, ?, ?::date, ?::date, ?, ?::date, now())",
                UUID.randomUUID(), barometre, territoire, indicateur, debut, fin, valeur, fin);
    }

    private void nombre(String territoire, String indicateur, String debut, String fin, String valeur, String unite) {
        baseDeTest.exec("INSERT INTO emploi_publication (id, code_rome, territoire, indicateur, periode_debut, periode_fin,"
                + " valeur_nombre, unite, publie_le, collecte_le) VALUES (?, 'M1805', ?, ?, ?::date, ?::date, ?::numeric, ?,"
                + " ?::date, now())", UUID.randomUUID(), territoire, indicateur, debut, fin, valeur, unite, fin);
    }

    private IndicateursMarche.Indicateur lire(String indicateur) {
        return indicateurs.lire(List.of(RHONE)).get(0).indicateurs().stream()
                .filter(trouve -> trouve.indicateur().equals(indicateur)).findFirst().orElseThrow();
    }

    /** EMP-05-S1 : « très fortes » au 3e trimestre, « fortes » au 2e. */
    @Test
    void emp05S1DerniereValeurEtPeriodePrecedente() {
        texte("M1805", "DEP-69", "DIFFICULTES_RECRUTEMENT", "2026-04-01", "2026-06-30", "fortes");
        texte("M1805", "DEP-69", "DIFFICULTES_RECRUTEMENT", "2026-07-01", "2026-09-30", "très fortes");

        IndicateursMarche.Indicateur difficultes = lire("DIFFICULTES_RECRUTEMENT");

        assertEquals("très fortes", difficultes.derniere().texte());
        assertEquals(LocalDate.parse("2026-07-01"), difficultes.derniere().debut());
        assertEquals(LocalDate.parse("2026-09-30"), difficultes.derniere().fin());
        assertEquals(LocalDate.parse("2026-09-30"), difficultes.derniere().publieLe());
        assertEquals("fortes", difficultes.precedente().texte());
        assertEquals(LocalDate.parse("2026-04-01"), difficultes.precedente().debut());
    }

    /** EMP-05-S2 : seul le 3e trimestre est connu, aucune comparaison. */
    @Test
    void emp05S2PeriodePrecedenteAbsente() {
        texte("M1805", "DEP-69", "DIFFICULTES_RECRUTEMENT", "2026-07-01", "2026-09-30", "très fortes");

        IndicateursMarche.Indicateur difficultes = lire("DIFFICULTES_RECRUTEMENT");

        assertEquals("très fortes", difficultes.derniere().texte());
        assertNull(difficultes.precedente());
    }

    /** INV-9 : un trimestre n'est pas comparé à un mois, ni au trimestre d'un autre territoire. */
    @Test
    void inv9SeulesLesPeriodesDeMemeDureeEtDeMemeTerritoireSontComparees() {
        nombre("DEP-69", "DEMANDEURS_INSCRITS", "2026-07-01", "2026-09-30", "1310.5", null);
        nombre("DEP-69", "DEMANDEURS_INSCRITS", "2026-06-01", "2026-06-30", "400", null);
        nombre("FR", "DEMANDEURS_INSCRITS", "2026-04-01", "2026-06-30", "99999", null);

        assertNull(lire("DEMANDEURS_INSCRITS").precedente());

        nombre("DEP-69", "DEMANDEURS_INSCRITS", "2026-04-01", "2026-06-30", "1250", null);
        nombre("DEP-69", "DEMANDEURS_INSCRITS", "2026-01-01", "2026-03-31", "1200", null);

        IndicateursMarche.Indicateur demandeurs = lire("DEMANDEURS_INSCRITS");

        assertEquals(new BigDecimal("1310.5"), demandeurs.derniere().nombre());
        assertEquals(0, new BigDecimal("1250").compareTo(demandeurs.precedente().nombre()));
        assertEquals(LocalDate.parse("2026-04-01"), demandeurs.precedente().debut());
    }

    /** EMP-06-S1 : un salaire garde l'unité publiée ; un autre indicateur n'en a pas. */
    @Test
    void emp06S1UniteDuSalaire() {
        nombre("DEP-69", "SALAIRE_PROPOSE", "2026-07-01", "2026-09-30", "3100", "BRUT_MENSUEL");
        nombre("DEP-69", "DEMANDEURS_INSCRITS", "2026-07-01", "2026-09-30", "1310", null);

        assertEquals("BRUT_MENSUEL", lire("SALAIRE_PROPOSE").derniere().unite());
        assertNull(lire("DEMANDEURS_INSCRITS").derniere().unite());
    }

    /** Les indicateurs sont rendus dans l'ordre des sept ressources, et un couple sans publication n'en a aucun. */
    @Test
    void ordreDesIndicateursEtCoupleSansPublication() {
        texte("M1805", "DEP-69", "DYNAMIQUE_EMPLOI", "2026-07-01", "2026-09-30", "stable");
        nombre("DEP-69", "EMBAUCHES", "2026-07-01", "2026-09-30", "300", null);
        nombre("DEP-69", "DEMANDEURS_INSCRITS", "2026-07-01", "2026-09-30", "1310", null);

        List<IndicateursMarche.Barometre> barometres = indicateurs.lire(List.of(RHONE, new IdentifiantBarometre("M1810", "FR")));

        assertEquals(List.of("DEMANDEURS_INSCRITS", "EMBAUCHES", "DYNAMIQUE_EMPLOI"),
                barometres.get(0).indicateurs().stream().map(IndicateursMarche.Indicateur::indicateur).toList());
        assertEquals("M1810", barometres.get(1).codeRome());
        assertEquals("FR", barometres.get(1).territoire());
        assertTrue(barometres.get(1).indicateurs().isEmpty());
        assertTrue(indicateurs.lire(List.of()).isEmpty());
    }
}
