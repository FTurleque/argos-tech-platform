/**
 * Module technique {@code horloge} (arc42 §5, §8.16).
 *
 * <p>Horloge commune du serveur : producteur du {@link java.time.Clock} injecté
 * ({@link io.argos.horloge.ProducteurHorloge}) et dates lues sur cette horloge
 * ({@link io.argos.horloge.LectureHeure}).
 *
 * <p>Dépendances autorisées : modules techniques transverses seulement. Vérifiées par {@code ModuleBoundariesTest}.
 */
package io.argos.horloge;
