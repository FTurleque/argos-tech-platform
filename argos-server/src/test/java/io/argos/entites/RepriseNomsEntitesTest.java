package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.function.UnaryOperator;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.catalog.TexteComparable;
import io.argos.observabilite.BilanPassage;
import io.argos.testsupport.Substitution;
import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Reprise des noms normalisés des copies enregistrées avant V60 (tâche {@code entites-reprise-noms}, ENT-21-S4, D2 de
 * filtrer-recherche-entites-en-base) : par lots, gardée par le nom et les alias lus, avec une frontière d'erreur par copie.
 */
@QuarkusTest
class RepriseNomsEntitesTest {

    private static final String FORMES = "SELECT coalesce(nom_normalise, 'NULL') || '|' || coalesce(alias_normalises::text, 'NULL')"
            + " FROM entite WHERE identifiant = ?";

    @Inject
    TestDb baseDeTest;

    @Inject
    RepriseNomsEntites reprise;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
    }

    /** Copies écrites sans forme normalisée, comme avant V60 ou par un serveur antérieur. */
    private void copiesNonReprises(int nombre) {
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, alias, mis_a_jour_le)
                SELECT 'tmdb-personne:' || numero, 'tmdb-personne', 'PERSONNE', 'Élise Dupré ' || numero,
                       ARRAY['Dupré, Élise ' || numero], now()
                FROM generate_series(1, ?) numero
                """, nombre);
    }

    /** Toutes les copies sont reprises, lot après lot, avec les formes de TexteComparable.normaliser. */
    @Test
    void lesCopiesSontRepriesParLots() {
        copiesNonReprises(RepriseNomsEntites.LOT * 2 + 1);

        BilanPassage<String> bilan = reprise.reprendre();

        assertEquals(RepriseNomsEntites.LOT * 2 + 1, bilan.resultats().size());
        assertTrue(bilan.erreursImprevues().isEmpty());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite WHERE nom_normalise IS NULL"));
        assertEquals("elise dupre 7|{\"dupre, elise 7\"}", baseDeTest.string(FORMES, "tmdb-personne:7"));
        assertEquals(TexteComparable.normaliser("Élise Dupré 1001"),
                baseDeTest.string("SELECT nom_normalise FROM entite WHERE identifiant = 'tmdb-personne:1001'"));
        // Un passage sans copie à reprendre ne reprend rien.
        assertTrue(reprise.reprendre().resultats().isEmpty());
    }

    /** Une copie renommée entre la lecture du lot et son écriture n'est pas écrasée ; le passage suivant la reprend. */
    @Test
    void uneCopieRenommeePendantLaRepriseNEstPasEcrasee() {
        copiesNonReprises(2);
        UnaryOperator<String> renommerPuisNormaliser = nom -> {
            if (nom.equals("Élise Dupré 1")) {
                baseDeTest.exec("UPDATE entite SET nom = 'Élise Dupré-Martin' WHERE identifiant = 'tmdb-personne:1'");
            }
            return TexteComparable.normaliser(nom);
        };

        try (Substitution normalisation = Substitution.remplacer(reprise, "normalisation", renommerPuisNormaliser)) {
            assertEquals(List.of("tmdb-personne:2"), reprise.reprendre().resultats());
        }

        assertEquals("NULL|NULL", baseDeTest.string(FORMES, "tmdb-personne:1"));
        assertEquals(List.of("tmdb-personne:1"), reprise.reprendre().resultats());
        assertEquals("elise dupre-martin|{\"dupre, elise 1\"}", baseDeTest.string(FORMES, "tmdb-personne:1"));
    }

    /**
     * Frontière d'erreur (arc42 §8.5) : une copie dont la normalisation échoue de façon imprévue est laissée à reprendre,
     * les autres sont reprises, et le passage planifié relance l'erreur retenue.
     */
    @Test
    void uneErreurImprevueSurUneCopieNArretePasLesAutres() {
        copiesNonReprises(3);
        IllegalStateException panne = new IllegalStateException("normalisation impossible");
        UnaryOperator<String> enPanne = nom -> {
            if (nom.equals("Élise Dupré 2")) {
                throw panne;
            }
            return TexteComparable.normaliser(nom);
        };

        try (Substitution normalisation = Substitution.remplacer(reprise, "normalisation", enPanne)) {
            BilanPassage<String> bilan = reprise.reprendre();
            assertEquals(List.of("tmdb-personne:1", "tmdb-personne:3"), bilan.resultats());
            assertEquals(1, bilan.erreursImprevues().size());
            assertSame(panne, assertThrows(IllegalStateException.class, () -> reprise.planifier()));
        }

        assertEquals("NULL|NULL", baseDeTest.string(FORMES, "tmdb-personne:2"));
        assertEquals(List.of("tmdb-personne:2"), reprise.reprendre().resultats());
    }
}
