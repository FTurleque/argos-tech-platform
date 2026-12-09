package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.EnumSet;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Options d'un suivi d'entité : types d'événements, territoire, fonctions (ABO-11, ENT-03-S3, ENT-03-S4). */
class OptionsSuiviTest {

    /** ENT-03-S4 : sans choix, le territoire vaut FR et tous les types d'événements du cinéma sont cochés. */
    @Test
    void ent03S4OptionsParDefaut() {
        OptionsSuivi film = OptionsSuivi.lire(TypeEntite.FILM, null, null, null, null);

        assertEquals("FR", film.territoire());
        assertEquals(EnumSet.of(FamilleEvenement.ACTUALITES, FamilleEvenement.BANDES_ANNONCES, FamilleEvenement.SORTIES),
                film.familles());
        assertEquals(EnumSet.noneOf(FonctionPersonne.class), film.fonctions());
        assertEquals(EnumSet.noneOf(FormatEdition.class), film.formats());
    }

    /** ENT-07 : toutes les fonctions sont cochées par défaut pour une personne. */
    @Test
    void toutesLesFonctionsParDefautPourUnePersonne() {
        OptionsSuivi personne = OptionsSuivi.lire(TypeEntite.PERSONNE, null, null, null, null);

        assertEquals(EnumSet.allOf(FonctionPersonne.class), personne.fonctions());
    }

    @Test
    void desOptionsChoisiesSontConserveesEtNormalisees() {
        OptionsSuivi options = OptionsSuivi.lire(TypeEntite.PERSONNE, List.of("sorties"), "be", List.of("realisation"), null);

        assertEquals(EnumSet.of(FamilleEvenement.SORTIES), options.familles());
        assertEquals("BE", options.territoire());
        assertEquals(EnumSet.of(FonctionPersonne.REALISATION), options.fonctions());
    }

    /** ENT-03-S3 : un type d'événement inconnu est refusé en nommant l'option. */
    @Test
    void ent03S3TypeInconnuRefuse() {
        OptionInvalideException refus = assertThrows(OptionInvalideException.class,
                () -> OptionsSuivi.lire(TypeEntite.SERIE, List.of("TOURNEES"), null, null, null));

        assertEquals("evenements", refus.option());
        assertEquals("type d'événement inconnu : TOURNEES", refus.getMessage());
    }

    @Test
    void unTerritoireHorsIso3166EstRefuse() {
        for (String mauvais : List.of("FRA", "F", "ZZ", "1A", " ")) {
            OptionInvalideException refus = assertThrows(OptionInvalideException.class,
                    () -> OptionsSuivi.lire(TypeEntite.FILM, null, mauvais, null, null), mauvais);
            assertEquals("territoire", refus.option());
        }
    }

    /** Les fonctions ne concernent que les personnes. */
    @Test
    void desFonctionsPourUneOeuvreSontRefusees() {
        OptionInvalideException refus = assertThrows(OptionInvalideException.class,
                () -> OptionsSuivi.lire(TypeEntite.FILM, null, null, List.of("INTERPRETATION"), null));
        assertEquals("fonctions", refus.option());

        OptionInvalideException inconnue = assertThrows(OptionInvalideException.class,
                () -> OptionsSuivi.lire(TypeEntite.PERSONNE, null, null, List.of("PRODUCTION"), null));
        assertEquals("fonctions", inconnue.option());
    }

    @Test
    void uneListeVideChoisieEstRefusee() {
        assertThrows(OptionInvalideException.class, () -> OptionsSuivi.lire(TypeEntite.FILM, List.of(), null, null, null));
    }

    /** ENT-14, ENT-15 : pour un artiste ou un label, les rééditions, les formats et les participations sont décochés. */
    @Test
    void ent14EtEnt15LesOptionsMusicalesSontDecocheesParDefaut() {
        OptionsSuivi artiste = OptionsSuivi.lire(TypeEntite.ARTISTE, null, null, null, null);
        OptionsSuivi label = OptionsSuivi.lire(TypeEntite.LABEL, null, null, null, null);

        assertEquals(EnumSet.of(FamilleEvenement.ACTUALITES, FamilleEvenement.PARUTIONS), artiste.familles());
        assertEquals(EnumSet.of(FamilleEvenement.ACTUALITES, FamilleEvenement.PARUTIONS), label.familles());
        assertEquals(EnumSet.noneOf(FormatEdition.class), artiste.formats());
        assertEquals(EnumSet.noneOf(FonctionPersonne.class), artiste.fonctions());
        assertEquals("FR", artiste.territoire());
    }

    @Test
    void lesOptionsMusicalesChoisiesSontConserveesEtNormalisees() {
        OptionsSuivi options = OptionsSuivi.lire(TypeEntite.ARTISTE, List.of("reeditions", "participations"), "be", null,
                List.of("vinyle", "cd"));

        assertEquals(EnumSet.of(FamilleEvenement.REEDITIONS, FamilleEvenement.PARTICIPATIONS), options.familles());
        assertEquals(EnumSet.of(FormatEdition.VINYLE, FormatEdition.CD), options.formats());
    }

    /** Une liste de formats vide est admise : aucun format n'est suivi. */
    @Test
    void uneListeDeFormatsVideEstAdmise() {
        assertEquals(EnumSet.noneOf(FormatEdition.class),
                OptionsSuivi.lire(TypeEntite.LABEL, null, null, null, List.of()).formats());
    }

    /** ENT-14, ENT-15 : une option qui ne concerne pas le type d'entité est refusée en nommant l'option. */
    @Test
    void uneOptionMusicaleSurUnAutreTypeEstRefusee() {
        for (TypeEntite type : List.of(TypeEntite.FILM, TypeEntite.PERSONNE, TypeEntite.UNIVERS)) {
            assertEquals("formats", assertThrows(OptionInvalideException.class,
                    () -> OptionsSuivi.lire(type, null, null, null, List.of("VINYLE"))).option());
            assertEquals("evenements", assertThrows(OptionInvalideException.class,
                    () -> OptionsSuivi.lire(type, List.of("REEDITIONS"), null, null, null)).option());
        }
        assertEquals("evenements", assertThrows(OptionInvalideException.class,
                () -> OptionsSuivi.lire(TypeEntite.LABEL, List.of("PARTICIPATIONS"), null, null, null)).option());
        assertEquals("evenements", assertThrows(OptionInvalideException.class,
                () -> OptionsSuivi.lire(TypeEntite.ARTISTE, List.of("SORTIES"), null, null, null)).option());
    }

    @Test
    void desFonctionsOuUnFormatInconnuPourUnArtisteSontRefuses() {
        assertEquals("fonctions", assertThrows(OptionInvalideException.class,
                () -> OptionsSuivi.lire(TypeEntite.ARTISTE, null, null, List.of("COMPOSITION"), null)).option());
        OptionInvalideException refus = assertThrows(OptionInvalideException.class,
                () -> OptionsSuivi.lire(TypeEntite.ARTISTE, null, null, null, List.of("MINIDISC")));
        assertEquals("formats", refus.option());
        assertEquals("format inconnu : MINIDISC", refus.getMessage());
    }
}
