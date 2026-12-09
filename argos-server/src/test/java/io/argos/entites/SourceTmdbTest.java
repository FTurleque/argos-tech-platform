package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import jakarta.inject.Inject;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.StubServer;
import io.argos.testsupport.StubServer.Stub;
import io.argos.testsupport.TestDb;
import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.junit.QuarkusTest;

/**
 * TMDB derrière les ports du module (ENT-01, ENT-02) : la recherche rend des candidats de désambiguïsation, une source qui
 * ne répond pas fait restituer les fiches locales seules (ENT-02-S2), la résolution copie le nom et les autres noms. Les
 * réponses sont celles de {@code fixtures/tmdb}, servies par le serveur simulé.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class SourceTmdbTest {

    @Inject
    SourceTmdb source;

    @Inject
    RechercheEntites recherche;

    @Inject
    RegistreEntites registre;

    @Inject
    TestDb baseDeTest;

    @Inject
    RechercheExterneDeTest doublure;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        StubServer.reset();
        doublure.indisponible(true);
    }

    @AfterEach
    void rendre() {
        StubServer.reset();
        doublure.remettreAZero();
    }

    private static void programmer(String chemin, String fixture) {
        try {
            StubServer.programmer("/tmdb/3" + chemin, Stub.succes(Files.readString(
                    Path.of("src/test/resources/fixtures/tmdb", fixture), StandardCharsets.UTF_8)));
        } catch (IOException illisible) {
            throw new IllegalStateException(fixture, illisible);
        }
    }

    private static IdentifiantEntite identifiant(String texte) {
        return IdentifiantEntite.analyser(texte).orElseThrow();
    }

    /** ENT-02 : films, séries et personnes de TMDB deviennent des candidats d'identifiant {@code <source>:<id>}. */
    @Test
    void laRechercheRendDesCandidatsAvecUnIndice() {
        programmer("/search/multi", "recherche-multi.json");

        List<CandidatExterne> candidats = source.chercher("factice", null);

        assertEquals(List.of("tmdb-film:9101", "tmdb-serie:9201", "tmdb-personne:9301", "tmdb-film:9103"),
                candidats.stream().map(candidat -> candidat.identifiant().texte()).toList());
        assertEquals("2026 · The Fake Film", candidats.get(0).indice());
    }

    /** Le type demandé filtre les candidats ; une collection ou une société ne se cherche pas chez TMDB (aucun appel). */
    @Test
    void leTypeDemandeFiltreLesCandidats() {
        programmer("/search/multi", "recherche-multi.json");

        assertEquals(List.of("tmdb-personne:9301"),
                source.chercher("factice", TypeEntite.PERSONNE).stream().map(candidat -> candidat.identifiant().texte()).toList());
        assertEquals(List.of(), source.chercher("factice", TypeEntite.SOCIETE));
        assertEquals(1, StubServer.received("/tmdb/3/search/multi").size());
    }

    /**
     * ENT-02-S2 : TMDB en panne (la source de test des autres tests est coupée aussi), la recherche rend les fiches
     * locales avec la mention d'indisponibilité.
     */
    @Test
    void ent02S2UneSourceEnPanneFaitRestituerLesFichesLocalesSeules() {
        StubServer.programmer("/tmdb/3/search/multi", Stub.status(503));

        assertThrows(RechercheExterneIndisponibleException.class, () -> source.chercher("star wars", null));
        RechercheEntites.Reponse reponse = recherche.chercher("star wars", null);
        assertTrue(reponse.externeIndisponible());
        assertEquals(List.of("univers:star-wars"),
                reponse.resultats().stream().map(resultat -> resultat.identifiant().texte()).toList());
    }

    /** ENT-01 : l'identifiant d'une personne se résout en nom et autres noms, copiés localement. */
    @Test
    void unePersonneSeResoutEnNomEtAlias() {
        programmer("/person/9301", "personne-9301.json");

        Entite copie = registre.resoudre(identifiant("tmdb-personne:9301")).orElseThrow();

        assertEquals("Alex Factice", copie.nom());
        assertEquals(List.of("Alexandre Factice", "A. Factice"), copie.alias());
        assertEquals("9301", copie.identifiantsExternes().get("tmdb"));
    }

    /** Une entité inconnue de TMDB, ou une source en panne, ne donne aucune fiche ; les fiches locales ne sont pas de TMDB. */
    @Test
    void uneResolutionSansReponseNeDonneAucuneFiche() {
        StubServer.programmer("/tmdb/3/movie/777", Stub.status(500));

        assertEquals(Optional.empty(), source.resoudre(identifiant("tmdb-film:777")));
        assertEquals(Optional.empty(), source.resoudre(identifiant("tmdb-film:778")));
        assertEquals(Optional.empty(), source.resoudre(identifiant("univers:alien")));
        assertEquals(Optional.empty(), source.resoudre(identifiant("tmdb-fournisseur:8")));
        assertEquals(0, StubServer.received("/tmdb/3/discover").size());
    }
}
