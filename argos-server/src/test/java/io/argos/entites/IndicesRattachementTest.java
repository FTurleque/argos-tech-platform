package io.argos.entites;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Indices d'un article pour une entité (ENT-09, D4) : le nom ou un alias, une œuvre de l'entité, et pour une personne
 * une fonction. La comparaison ignore la casse et les accents et porte sur des mots entiers.
 */
class IndicesRattachementTest {

    private static IndicesRattachement.CandidatEntite personne(String nom, List<String> alias, List<String> oeuvres) {
        return new IndicesRattachement.CandidatEntite(IdentifiantEntite.analyser("tmdb-personne:101").orElseThrow(), nom,
                alias, oeuvres);
    }

    private static IndicesRattachement.CandidatEntite film(String nom, List<String> oeuvres) {
        return new IndicesRattachement.CandidatEntite(IdentifiantEntite.analyser("tmdb-film:348").orElseThrow(), nom,
                List.of(), oeuvres);
    }

    /** ENT-09-S1 : le nom et une œuvre sont cités, dans l'ordre nom, œuvre. */
    @Test
    void leNomEtUneOeuvreSontDeuxIndices() {
        IndicesRattachement.CandidatEntite weaver = personne("Sigourney Weaver", List.of(), List.of("Alien", "Aliens"));

        assertEquals(List.of("Sigourney Weaver", "Alien"),
                IndicesRattachement.indices(weaver, "Entretien avec Sigourney Weaver sur Alien"));
    }

    /** ENT-09-S2 : un nom seul, sans œuvre ni fonction, n'est qu'un indice : l'article n'est pas rattachable. */
    @Test
    void ent09S2UnNomSeulNEstQuUnIndice() {
        IndicesRattachement.CandidatEntite evans = personne("Chris Evans", List.of(), List.of("Captain America"));

        List<String> indices = IndicesRattachement.indices(evans, "Chris Evans présente son restaurant favori");

        assertEquals(List.of("Chris Evans"), indices);
        assertTrue(indices.size() < IndicesRattachement.INDICES_MINIMUM);
    }

    /** Le nom et un alias sont de même nature : cités ensemble, ils ne font qu'un indice. */
    @Test
    void unNomEtUnAliasNeFontQuUnIndice() {
        IndicesRattachement.CandidatEntite weaver = personne("Sigourney Weaver", List.of("Susan Weaver"), List.of());

        assertEquals(List.of("Sigourney Weaver"),
                IndicesRattachement.indices(weaver, "Sigourney Weaver, de son vrai prénom Susan Weaver, est de retour"));
    }

    /** Un alias remplace le nom quand seul lui est cité. */
    @Test
    void unAliasSeulSuffitCommeIndiceDeNom() {
        IndicesRattachement.CandidatEntite weaver = personne("Sigourney Weaver", List.of("Susan Weaver"), List.of("Alien"));

        assertEquals(List.of("Susan Weaver", "Alien"), IndicesRattachement.indices(weaver, "Susan Weaver dans Alien"));
    }

    /** La comparaison ignore casse et accents, mais l'indice garde la graphie de l'entité. */
    @Test
    void lIndiceGardeLaGraphieDeLEntite() {
        IndicesRattachement.CandidatEntite bouchez = personne("Élodie Bouchez", List.of(), List.of("Les Roseaux sauvages"));

        assertEquals(List.of("Élodie Bouchez", "Les Roseaux sauvages"),
                IndicesRattachement.indices(bouchez, "ELODIE BOUCHEZ revient sur les roseaux sauvages"));
    }

    /** Un terme se compare par mot entier : « Aliens » ne cite pas « Alien ». */
    @Test
    void uneOeuvreSeCompareParMotEntier() {
        IndicesRattachement.CandidatEntite weaver = personne("Sigourney Weaver", List.of(), List.of("Alien"));

        assertEquals(List.of("Sigourney Weaver"),
                IndicesRattachement.indices(weaver, "Sigourney Weaver dans Aliens, le retour"));
    }

    /** Une fonction de la personne est un indice : le nom et « actrice » suffisent. */
    @Test
    void uneFonctionDeLaPersonneEstUnIndice() {
        IndicesRattachement.CandidatEntite weaver = personne("Sigourney Weaver", List.of(), List.of());

        assertEquals(List.of("Sigourney Weaver", "actrice"),
                IndicesRattachement.indices(weaver, "L'actrice Sigourney Weaver prépare un nouveau projet"));
    }

    /** Une fonction ne compte que pour une personne : le titre d'un film n'a pas de fonction. */
    @Test
    void uneFonctionNeComptePasPourUnFilm() {
        assertEquals(List.of("Alien"), IndicesRattachement.indices(film("Alien", List.of()), "Alien : l'actrice en parle"));
    }

    /** Le nom de l'entité n'est pas aussi une de ses œuvres : un seul mot ne fait pas deux indices. */
    @Test
    void leNomDUneOeuvreNEstPasUneSecondeOeuvre() {
        assertEquals(List.of("Alien"), IndicesRattachement.indices(film("Alien", List.of("Alien", "Aliens")),
                "Alien revient au cinéma"));
    }

    /** Les trois sortes d'indices se cumulent dans l'ordre nom, œuvre, fonction. */
    @Test
    void lesTroisSortesDIndicesSeCumulent() {
        IndicesRattachement.CandidatEntite scott = personne("Ridley Scott", List.of(), List.of("Blade Runner"));

        assertEquals(List.of("Ridley Scott", "Blade Runner", "réalisateur"),
                IndicesRattachement.indices(scott, "Le réalisateur Ridley Scott évoque Blade Runner"));
    }

    /** Une fonction ou des œuvres, communes à beaucoup de personnes, ne désignent pas une personne sans que son nom soit cité. */
    @Test
    void sansLeNomUnePersonneNAAucunIndice() {
        IndicesRattachement.CandidatEntite scott = personne("Ridley Scott", List.of(), List.of("Blade Runner", "Alien"));

        assertTrue(IndicesRattachement.indices(scott, "Le réalisateur de Blade Runner et d'Alien parle de son acteur").isEmpty());
    }

    /** Plusieurs fonctions citées ne font qu'un indice : « acteur et réalisateur » ne suffit pas, avec le nom il en fait un. */
    @Test
    void plusieursFonctionsNeFontQuUnIndice() {
        IndicesRattachement.CandidatEntite scott = personne("Ridley Scott", List.of(), List.of());

        assertEquals(List.of("Ridley Scott", "acteur"),
                IndicesRattachement.indices(scott, "Ridley Scott, acteur, réalisateur et scénariste"));
    }

    /** Pour une œuvre, une saga ou une société, le nom n'est pas obligatoire : deux œuvres citées suffisent. */
    @Test
    void uneSagaSeRattacheParSesOeuvres() {
        IndicesRattachement.CandidatEntite saga = new IndicesRattachement.CandidatEntite(
                IdentifiantEntite.analyser("tmdb-collection:8091").orElseThrow(), "Saga Alien", List.of(),
                List.of("Aliens", "Alien 3"));

        assertEquals(List.of("Aliens", "Alien 3"), IndicesRattachement.indices(saga, "Aliens et Alien 3 ressortent en salle"));
    }

    @Test
    void unArticleSansRienDeCiteNAAucunIndice() {
        assertTrue(IndicesRattachement.indices(personne("Ridley Scott", List.of(), List.of("Blade Runner")),
                "Recette de la semaine").isEmpty());
    }
}
