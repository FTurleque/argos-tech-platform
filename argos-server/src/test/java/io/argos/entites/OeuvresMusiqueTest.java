package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/**
 * Œuvres d'un artiste ou d'un label observées chez MusicBrainz, indices de rattachement d'un article (ENT-09) : les titres de
 * ses groupes de parutions et de ses participations, sans doublon, lus en une requête pour toutes les entités.
 */
@QuarkusTest
class OeuvresMusiqueTest {

    private static final IdentifiantEntite ARTISTE = identifiant("mb-artiste:11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEntite LABEL = identifiant("mb-label:44444444-4444-4444-8444-444444444444");
    private static final IdentifiantEntite FILM = identifiant("tmdb-film:348");

    @Inject
    TestDb baseDeTest;

    @Inject
    OeuvresMusique oeuvres;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        baseDeTest.exec("""
                INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le) VALUES
                    ('mb-artiste:11111111-1111-4111-8111-111111111111', 'mb-artiste', 'ARTISTE', 'Nirvana', now()),
                    ('mb-label:44444444-4444-4444-8444-444444444444', 'mb-label', 'LABEL', 'Disques Factices', now()),
                    ('tmdb-film:348', 'tmdb-film', 'FILM', 'Alien', now())
                """);
    }

    private void parution(IdentifiantEntite entite, String nature, String reference, String titre, String role) {
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le, type_evenement,
                                              reference, titre, role)
                VALUES (?, ?, 'XW', 'ALBUM', '2026-05-01', 'PASSE', now(), ?, ?, ?, ?)
                """, UUID.randomUUID(), entite.texte(), nature, reference, titre, role);
    }

    private static IdentifiantEntite identifiant(String texte) {
        return IdentifiantEntite.analyser(texte).orElseThrow();
    }

    @Test
    void lesTitresDesParutionsEtDesParticipationsSontLesOeuvresDeLEntite() {
        parution(ARTISTE, "PARUTION", "a0000000-0000-4000-8000-000000000001", "Second Album Factice", "");
        parution(ARTISTE, "PARUTION", "a0000000-0000-4000-8000-000000000002", "Premier Album Factice", "");
        parution(ARTISTE, "PARTICIPATION", "a0000000-0000-4000-8000-000000000003", "Album Invité Factice", "INVITE");
        parution(ARTISTE, "PARTICIPATION", "a0000000-0000-4000-8000-000000000003", "Album Invité Factice", "PRODUCTION");
        parution(LABEL, "PARUTION", "a0000000-0000-4000-8000-000000000004", "Album du Label Factice", "");

        assertEquals(List.of("Album Invité Factice", "Premier Album Factice", "Second Album Factice"), oeuvres.oeuvres(ARTISTE));
        assertEquals(List.of("Album du Label Factice"), oeuvres.oeuvres(LABEL));
    }

    /** Les éditions ne sont pas des œuvres : leur titre répète celui du groupe. Une entité du cinéma n'en a pas ici. */
    @Test
    void lesEditionsEtLesEntitesDuCinemaNOntPasDOeuvresMusicales() {
        parution(ARTISTE, "EDITION", "b0000000-0000-4000-8000-000000000001", "Édition vinyle", "");

        Map<IdentifiantEntite, List<String>> lues = oeuvres.oeuvresDe(List.of(ARTISTE, FILM));

        assertEquals(List.of(), lues.get(ARTISTE));
        assertEquals(List.of(), lues.get(FILM));
        assertEquals(List.of(ARTISTE, FILM), List.copyOf(lues.keySet()));
    }
}
