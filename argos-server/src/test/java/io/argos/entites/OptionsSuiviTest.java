package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Options d'un suivi d'entité : types d'événements, territoire, fonctions (ABO-11, ENT-03-S3, ENT-03-S4). */
class OptionsSuiviTest {

    /** ENT-03-S4 : sans choix, le territoire vaut FR et tous les types d'événements sont cochés. */
    @Test
    void ent03S4OptionsParDefaut() {
        OptionsSuivi film = OptionsSuivi.lire(TypeEntite.FILM, null, null, null);

        assertEquals("FR", film.territoire());
        assertEquals(EnumSet.allOf(FamilleEvenement.class), film.familles());
        assertEquals(EnumSet.noneOf(FonctionPersonne.class), film.fonctions());
    }

    /** ENT-07 : toutes les fonctions sont cochées par défaut pour une personne. */
    @Test
    void toutesLesFonctionsParDefautPourUnePersonne() {
        OptionsSuivi personne = OptionsSuivi.lire(TypeEntite.PERSONNE, null, null, null);

        assertEquals(EnumSet.allOf(FonctionPersonne.class), personne.fonctions());
    }

    @Test
    void desOptionsChoisiesSontConserveesEtNormalisees() {
        OptionsSuivi options = OptionsSuivi.lire(TypeEntite.PERSONNE, List.of("sorties"), "be", List.of("realisation"));

        assertEquals(EnumSet.of(FamilleEvenement.SORTIES), options.familles());
        assertEquals("BE", options.territoire());
        assertEquals(EnumSet.of(FonctionPersonne.REALISATION), options.fonctions());
    }

    /** ENT-03-S3 : un type d'événement inconnu est refusé en nommant l'option. */
    @Test
    void ent03S3TypeInconnuRefuse() {
        OptionInvalideException refus = assertThrows(OptionInvalideException.class,
                () -> OptionsSuivi.lire(TypeEntite.SERIE, List.of("TOURNEES"), null, null));

        assertEquals("evenements", refus.option());
        assertEquals("type d'événement inconnu : TOURNEES", refus.getMessage());
    }

    @Test
    void unTerritoireHorsIso3166EstRefuse() {
        for (String mauvais : List.of("FRA", "F", "ZZ", "1A", " ")) {
            OptionInvalideException refus = assertThrows(OptionInvalideException.class,
                    () -> OptionsSuivi.lire(TypeEntite.FILM, null, mauvais, null), mauvais);
            assertEquals("territoire", refus.option());
        }
    }

    /** Les fonctions ne concernent que les personnes. */
    @Test
    void desFonctionsPourUneOeuvreSontRefusees() {
        OptionInvalideException refus = assertThrows(OptionInvalideException.class,
                () -> OptionsSuivi.lire(TypeEntite.FILM, null, null, List.of("INTERPRETATION")));
        assertEquals("fonctions", refus.option());

        OptionInvalideException inconnue = assertThrows(OptionInvalideException.class,
                () -> OptionsSuivi.lire(TypeEntite.PERSONNE, null, null, List.of("PRODUCTION")));
        assertEquals("fonctions", inconnue.option());
    }

    @Test
    void uneListeVideChoisieEstRefusee() {
        assertThrows(OptionInvalideException.class, () -> OptionsSuivi.lire(TypeEntite.FILM, List.of(), null, null));
    }
}
