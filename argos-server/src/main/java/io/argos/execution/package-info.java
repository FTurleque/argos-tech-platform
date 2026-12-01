/**
 * Module technique {@code execution} (arc42 §5, §8.5).
 *
 * <p>Exécuteurs bornés possédés par des beans CDI ({@link io.argos.execution.ExecuteurBorne}), qui propagent la
 * corrélation des journaux, et publication des événements à leurs observateurs asynchrones
 * ({@link io.argos.execution.PublicationAsynchrone}).
 *
 * <p>Dépendances autorisées : modules techniques transverses seulement. Vérifiées par {@code ModuleBoundariesTest}.
 */
package io.argos.execution;
