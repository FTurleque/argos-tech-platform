package io.argos.entites;

import java.util.List;

import io.argos.catalog.TexteComparable;

/**
 * Formes normalisées des alias d'une entité (ENT-21) : chaque alias passé par {@link TexteComparable#normaliser}, dans
 * l'ordre et le nombre des alias, comme la contrainte {@code entite_noms_normalises_ck} l'exige.
 */
final class NomsNormalises {

    private NomsNormalises() {
    }

    static List<String> alias(List<String> alias) {
        return alias.stream().map(TexteComparable::normaliser).toList();
    }
}
