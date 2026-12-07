/**
 * Module technique {@code execution} (arc42 §5, §8.5).
 *
 * <p>Exécuteurs bornés possédés par des beans CDI ({@link io.argos.execution.ExecuteurBorne}), qui propagent la
 * corrélation des journaux, publication des événements à leurs observateurs asynchrones
 * ({@link io.argos.execution.PublicationAsynchrone}), et délai croissant entre les tentatives d'une unité en échec
 * ({@link io.argos.execution.DelaiCroissant}). Aucune lecture de ligne SQL ni notion du domaine : la règle RM-1 de
 * {@code ModuleBoundariesTest} l'interdit aux modules transverses autres que {@code commun}.
 *
 * <p>Dépendances autorisées : modules techniques transverses seulement. Vérifiées par {@code ModuleBoundariesTest}.
 */
package io.argos.execution;
