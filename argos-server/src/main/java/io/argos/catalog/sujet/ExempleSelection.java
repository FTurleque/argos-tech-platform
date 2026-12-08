package io.argos.catalog.sujet;

/**
 * Publication réelle servant d'exemple à une règle de sélection (SUJ-09) : la rubrique que la source lui donne
 * et son titre.
 *
 * @param rubrique rubrique de la source qui porte la publication
 * @param titre    titre de la publication
 */
public record ExempleSelection(String rubrique, String titre) {
}
