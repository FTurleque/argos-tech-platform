package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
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
 * MusicBrainz derrière les ports du module (ENT-01, ENT-02, ENT-12) : la recherche rend des candidats avec leur indice de
 * désambiguïsation, une source qui ne répond pas fait restituer les fiches locales seules (ENT-02-S2), la résolution copie le
 * nom, les autres noms et l'identifiant courant. Les réponses sont celles de {@code fixtures/musicbrainz}, servies par le
 * serveur simulé ; aucun appel au service réel.
 */
@QuarkusTest
@QuarkusTestResource(StubServer.class)
class SourceMusicBrainzTest {

    private static final String RACINE = "/musicbrainz/ws/2";
    private static final String ARTISTE = "11111111-1111-4111-8111-111111111111";
    private static final String LABEL = "44444444-4444-4444-8444-444444444444";

    @Inject
    SourceMusicBrainz source;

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
            StubServer.programmer(RACINE + chemin, Stub.succes(Files.readString(
                    Path.of("src/test/resources/fixtures/musicbrainz", fixture), StandardCharsets.UTF_8)));
        } catch (IOException illisible) {
            throw new IllegalStateException(fixture, illisible);
        }
    }

    private static IdentifiantEntite identifiant(String texte) {
        return IdentifiantEntite.analyser(texte).orElseThrow();
    }

    /** ENT-12-S1, ENT-12-S3 : deux groupes homonymes, chacun avec son type, son pays, ses années et sa mention. */
    @Test
    void ent12S1EtS3LesHomonymesGardentLeurIndiceDeDesambiguisation() {
        programmer("/artist", "recherche-artistes.json");

        List<CandidatExterne> candidats = source.chercher("Nirvana", TypeEntite.ARTISTE);

        assertEquals(List.of("mb-artiste:" + ARTISTE, "mb-artiste:22222222-2222-4222-8222-222222222222",
                "mb-artiste:33333333-3333-4333-8333-333333333333"),
                candidats.stream().map(candidat -> candidat.identifiant().texte()).toList());
        assertEquals("groupe · US · 1987–1994 · 90s US grunge band", candidats.get(0).indice());
        assertEquals("groupe · GB · 1965–1972 · 60s UK psychedelic pop band", candidats.get(1).indice());
        assertEquals("personne", candidats.get(2).indice());
    }

    @Test
    void lIndiceDUnLabelNommeSonTypeSesAnneesEtSaMention() {
        programmer("/label", "recherche-labels.json");

        List<CandidatExterne> candidats = source.chercher("Disques", TypeEntite.LABEL);

        assertEquals("label · FR · depuis 1998", candidats.get(0).indice());
        assertEquals("label · 2005–2012 · sous-label jazz", candidats.get(1).indice());
    }

    /** Sans type, artistes et labels sont cherchés ; un autre type ne fait aucun appel à MusicBrainz. */
    @Test
    void leTypeDemandeDecideDesRessourcesCherchees() {
        programmer("/artist", "recherche-artistes.json");
        programmer("/label", "recherche-labels.json");

        assertEquals(5, source.chercher("x", null).size());
        assertEquals(List.of(), source.chercher("x", TypeEntite.FILM));
        assertEquals(1, StubServer.received(RACINE + "/artist").size());
        assertEquals(1, StubServer.received(RACINE + "/label").size());
    }

    /** Une ressource qui échoue laisse les résultats de l'autre ; les deux en échec, la source est indisponible. */
    @Test
    void uneSourceEnPanneRendIndisponibleSeulementSiToutEchoue() {
        programmer("/artist", "recherche-artistes.json");
        StubServer.programmer(RACINE + "/label", Stub.status(500));
        assertEquals(3, source.chercher("x", null).size());

        StubServer.programmer(RACINE + "/artist", Stub.status(500));
        assertThrows(RechercheExterneIndisponibleException.class, () -> source.chercher("x", null));
    }

    /**
     * ENT-02-S2 : MusicBrainz en panne, la recherche rend les fiches locales avec la mention d'indisponibilité, même si une
     * autre source ne cherche pas ce type : seule une source qui le cherche compte parmi celles qui ont répondu.
     */
    @Test
    void ent02S2UneSourceEnPanneFaitRestituerLesFichesLocalesSeules() {
        StubServer.programmer(RACINE + "/artist", Stub.status(503));
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le)
                VALUES ('mb-artiste:11111111-1111-4111-8111-111111111111', 'mb-artiste', 'ARTISTE', 'Nirvana', now())
                """);

        RechercheEntites.Reponse reponse = recherche.chercher("nirvana", TypeEntite.ARTISTE);

        assertTrue(reponse.externeIndisponible());
        assertEquals(List.of("mb-artiste:" + ARTISTE),
                reponse.resultats().stream().map(resultat -> resultat.identifiant().texte()).toList());
    }

    /** ENT-01 : l'identifiant d'un artiste se résout en nom, autres noms et identifiant courant, copiés localement. */
    @Test
    void unArtisteSeResoutEnNomAliasEtIdentifiantCourant() {
        programmer("/artist/" + ARTISTE, "identite-artiste.json");

        Entite copie = registre.resoudre(identifiant("mb-artiste:" + ARTISTE)).orElseThrow();

        assertEquals("Nirvana", copie.nom());
        assertEquals(List.of("Nirvana (US)", "ニルヴァーナ"), copie.alias());
        assertEquals(ARTISTE, copie.identifiantsExternes().get("musicbrainz"));
    }

    @Test
    void unLabelSeResoutEnNom() {
        programmer("/label/" + LABEL, "identite-label.json");

        assertEquals("Disques Factices", registre.resoudre(identifiant("mb-label:" + LABEL)).orElseThrow().nom());
    }

    /** Une entité inconnue de MusicBrainz, ou une source en panne, ne donne aucune fiche ; les autres sources ne sont pas jointes. */
    @Test
    void uneResolutionSansReponseNeDonneAucuneFiche() {
        StubServer.programmer(RACINE + "/artist/" + ARTISTE, Stub.status(500));

        assertEquals(Optional.empty(), source.resoudre(identifiant("mb-artiste:" + ARTISTE)));
        assertEquals(Optional.empty(), source.resoudre(identifiant("mb-label:" + LABEL)));
        assertEquals(Optional.empty(), source.resoudre(identifiant("tmdb-film:777")));
        assertEquals(Optional.empty(), source.resoudre(identifiant("univers:alien")));
        assertEquals(Map.of(), registre.trouver(identifiant("mb-artiste:" + ARTISTE)).map(Entite::identifiantsExternes)
                .orElse(Map.of()));
    }

    /** Un type que seule une source cherche : l'autre source n'est pas interrogée et ne dit pas « indisponible ». */
    @Test
    void uneSourceQuiNeCherchePasLeTypeNeCompteNiCommeRepondueNiCommeEnPanne() {
        doublure.indisponible(false);
        programmer("/artist", "recherche-artistes.json");

        assertFalse(recherche.chercher("nirvana", TypeEntite.ARTISTE).externeIndisponible());
        assertEquals(0, StubServer.received("/tmdb/3/search").size());
        assertFalse(recherche.chercher("rien", TypeEntite.SOCIETE).externeIndisponible(), "aucune source ne cherche ce type");
    }
}
