package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/** Résolution d'un média suivi par sa fiche du catalogue : le nom est son libellé, et seul un média publié se résout. */
@QuarkusTest
class ResolutionMediasTest {

    @Inject
    TestDb baseDeTest;

    @Inject
    RegistreEntites registre;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
    }

    private static IdentifiantEntite identifiant(String texte) {
        return IdentifiantEntite.analyser(texte).orElseThrow();
    }

    @Test
    void unMediaPublieSeResoutParSonLibelle() {
        Optional<Entite> media = registre.resoudre(identifiant("media:media-factice-simple"));

        assertEquals("Média factice simple", media.orElseThrow().nom());
        assertEquals(List.of("media:media-factice-simple"), baseDeTest.strings("SELECT identifiant FROM entite"));
        assertEquals("MEDIA", baseDeTest.string("SELECT type FROM entite"));
    }

    @Test
    void unMediaSansFicheNeSeResoutPas() {
        assertTrue(registre.resoudre(identifiant("media:inconnu")).isEmpty());
        assertEquals(0, baseDeTest.count("SELECT count(*) FROM entite"));
    }

    /** Une fiche présente dans le catalogue de test mais non listée comme publiée ne se résout pas. */
    @Test
    void uneFicheNonPublieeNeSeResoutPas() {
        assertTrue(registre.resoudre(identifiant("media:media-factice-sans-flux")).isEmpty());
    }
}
