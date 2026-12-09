package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;

/**
 * Résolution d'un média suivi par sa fiche du catalogue : le nom est son libellé, et seul un média publié se résout.
 * Les fiches de test sont déclarées par le profil du test : l'artefact empaqueté, lancé sous le profil {@code test}
 * sans les ressources de test, ne les réclame pas.
 */
@QuarkusTest
@TestProfile(ResolutionMediasTest.FichesFactices.class)
class ResolutionMediasTest {

    /** Publie deux fiches factices du dossier des ressources de test. */
    public static class FichesFactices implements QuarkusTestProfile {

        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("argos.catalogue.medias.fiches", "media-factice-complet,media-factice-simple");
        }
    }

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
