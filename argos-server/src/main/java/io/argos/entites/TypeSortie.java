package io.argos.entites;

import java.util.Optional;

/**
 * Types de sortie de TMDB (ENT-05), dans l'ordre de leur numéro : de 1 (avant-première) à 6 (télévision). Seules les sorties
 * en salle limitée et en salle sont des sorties en salle ; une sortie numérique ou télévisée n'en est jamais une.
 */
enum TypeSortie {
    PREMIERE, SALLE_LIMITEE, SALLE, NUMERIQUE, PHYSIQUE, TELEVISION;

    /** Type de ce numéro de TMDB ; vide hors de 1 à 6. */
    static Optional<TypeSortie> depuis(int numero) {
        TypeSortie[] types = values();
        return numero >= 1 && numero <= types.length ? Optional.of(types[numero - 1]) : Optional.empty();
    }
}
