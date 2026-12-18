package io.argos.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import io.argos.catalog.profil.CatalogueProfils;
import io.argos.catalog.sujet.CatalogueSujets;
import io.argos.commun.DonneeInvalide;
import io.argos.commun.Pagination;
import io.argos.commun.securite.Caller;

/**
 * Ordre des opérations de la page du catalogue des sujets (SUJ-14-S1) : un texte refusé l'est avant toute lecture des
 * abonnements et des statistiques. Les services qui lisent la base sont absents ({@code null}) : une lecture antérieure au
 * refus lèverait une {@link NullPointerException} au lieu de {@link DonneeInvalide}.
 */
class SuiviDesSujetsTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static SuiviDesSujets suiviSansLectureDeLaBase() {
        SuiviDesSujets suivi = new SuiviDesSujets();
        suivi.catalogue = new CatalogueSujets(MAPPER, new CatalogueProfils(MAPPER, List.of(), Optional.empty()), List.of(),
                Optional.empty());
        return suivi;
    }

    /** SUJ-14-S1 : un texte vide une fois sans accents est refusé avant de lire les suivis de l'appelant. */
    @Test
    void suj14S1UnTexteRefuseNeLitRienEnBase() {
        Caller appelant = new Caller(UUID.randomUUID(), Set.of(), Set.of(), false, Set.of());
        SuiviDesSujets suivi = suiviSansLectureDeLaBase();

        DonneeInvalide refus = assertThrows(DonneeInvalide.class,
                () -> suivi.catalogue(appelant, null, "\u0301", false, Pagination.PREMIERE));

        assertEquals("q", refus.attribut());
    }
}
