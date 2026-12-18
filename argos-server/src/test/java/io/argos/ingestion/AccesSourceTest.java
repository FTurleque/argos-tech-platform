package io.argos.ingestion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.argos.testsupport.ReglagesDeSources;

/** La clé ou le contact d'une source n'est pas écrit par le texte de son accès réglé. */
class AccesSourceTest {

    private static final String CLE = "cle-de-test-0123456789";

    @Test
    void leTexteDeLAccesNeContientPasLaCle() {
        AccesSource acces = AccesSource.lire(
                ReglagesDeSources.tmdb("https://exemple.test/3", Optional.of(CLE)).configuration(), "argos.entites.tmdb", "cle");

        assertEquals(CLE, acces.identification());
        assertFalse(acces.toString().contains(CLE), acces.toString());
    }
}
