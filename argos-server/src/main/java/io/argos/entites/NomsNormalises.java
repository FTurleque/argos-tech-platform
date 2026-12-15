package io.argos.entites;

import java.util.List;

import io.argos.catalog.TexteComparable;

/**
 * Formes normalisées du nom et des alias d'une entité (ENT-21), écrites dans {@code entite.nom_normalise} et
 * {@code entite.alias_normalises} et comparées au texte cherché : nom et chaque alias passés par
 * {@link TexteComparable#normaliser}, un alias normalisé par alias, dans l'ordre des alias.
 */
final class NomsNormalises {

    private NomsNormalises() {
    }

    static String nom(String nom) {
        return TexteComparable.normaliser(nom);
    }

    static List<String> alias(List<String> alias) {
        return alias.stream().map(TexteComparable::normaliser).toList();
    }
}
