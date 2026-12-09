package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.argos.testsupport.TestDb;
import io.quarkus.test.junit.QuarkusTest;

/** Lecture des événements et des articles d'entités selon des options de suivi (ABO-11-S1). */
@QuarkusTest
class EvenementsEntitesTest {

    private static final IdentifiantEntite FILM = IdentifiantEntite.analyser("tmdb-film:348").orElseThrow();
    private static final IdentifiantEntite SERIE = IdentifiantEntite.analyser("tmdb-serie:1399").orElseThrow();

    @Inject
    TestDb baseDeTest;

    @Inject
    EvenementsEntites evenements;

    @BeforeEach
    void preparer() {
        baseDeTest.reset();
        for (String[] entite : List.of(new String[] {"tmdb-film:348", "tmdb-film", "FILM", "Alien"},
                new String[] {"tmdb-serie:1399", "tmdb-serie", "SERIE", "Game of Thrones"})) {
            baseDeTest.exec("INSERT INTO entite (identifiant, source, type, nom, mis_a_jour_le) VALUES (?, ?, ?, ?, now())",
                    (Object[]) entite);
        }
    }

    private UUID evenement(String entite, String pays, String type, String date, String statut) {
        UUID id = UUID.randomUUID();
        baseDeTest.exec("""
                INSERT INTO entite_evenement (id, entite, pays, type_sortie, date_sortie, statut, observe_le)
                VALUES (?, ?, ?, ?, ?::date, ?, now())
                """, id, entite, pays, type, date, statut);
        return id;
    }

    private static OptionsSuivi options(Set<FamilleEvenement> familles, String territoire) {
        return new OptionsSuivi(familles, territoire, EnumSet.noneOf(FonctionPersonne.class));
    }

    /** Une liste d'entités se lit en un appel : les événements du territoire, par date puis identifiant. */
    @Test
    void lesEvenementsDuTerritoireDeToutesLesEntitesSontLusParDate() {
        UUID serie = evenement("tmdb-serie:1399", "FR", "TELEVISION", "2026-01-10", "PASSE");
        UUID salle = evenement("tmdb-film:348", "FR", "SALLE", "2026-03-12", "ANNONCE");
        evenement("tmdb-film:348", "US", "SALLE", "2026-03-12", "ANNONCE");

        List<ElementEntite> lus = evenements.lire(List.of(FILM, SERIE), options(EnumSet.of(FamilleEvenement.SORTIES), "FR"));

        assertEquals(List.of(serie, salle), lus.stream().map(ElementEntite::id).toList());
        assertEquals("Game of Thrones", lus.get(0).nom());
        assertEquals(java.time.LocalDate.of(2026, 3, 12), lus.get(1).date());
    }

    @Test
    void sansLeTypeSortiesAucunEvenementNEstLu() {
        evenement("tmdb-film:348", "FR", "SALLE", "2026-03-12", "ANNONCE");

        assertTrue(evenements.lire(List.of(FILM), options(EnumSet.of(FamilleEvenement.ACTUALITES), "FR")).isEmpty());
    }

    @Test
    void uneListeVideNeLitRien() {
        assertTrue(evenements.lire(List.of(), options(EnumSet.allOf(FamilleEvenement.class), "FR")).isEmpty());
    }

    /** Au plus {@value EvenementsEntites#LIMITE} éléments de chaque nature sont lus. */
    @Test
    void lesLecturesSontBornees() {
        for (int rang = 0; rang < EvenementsEntites.LIMITE + 5; rang++) {
            evenement("tmdb-film:348", "FR", "T" + rang, "2026-03-12", "ANNONCE");
        }

        assertEquals(EvenementsEntites.LIMITE,
                evenements.lire(List.of(FILM), options(EnumSet.of(FamilleEvenement.SORTIES), "FR")).size());
    }
}
