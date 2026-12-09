package io.argos.entites;

import java.util.List;

/**
 * Fonction d'une personne suivie dans une œuvre (ENT-07). Les termes qui la désignent dans un article servent d'indice de
 * rattachement (ENT-09) ; ils sont comparés sans tenir compte de la casse ni des accents.
 */
public enum FonctionPersonne {
    INTERPRETATION("acteur", "actrice", "comédien", "comédienne"),
    REALISATION("réalisateur", "réalisatrice", "cinéaste"),
    SCENARIO("scénariste"),
    COMPOSITION("compositeur", "compositrice"),
    DOUBLAGE("doubleur", "doubleuse");

    private final List<String> termes;

    FonctionPersonne(String... termes) {
        this.termes = List.of(termes);
    }

    /** Termes français qui désignent cette fonction, dans l'ordre où ils sont cherchés. */
    List<String> termes() {
        return termes;
    }
}
