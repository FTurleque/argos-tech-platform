/**
 * Module technique {@code execution} (arc42 §5, §8.5).
 *
 * <p>Exécuteurs bornés possédés par des beans CDI ({@link io.argos.execution.ExecuteurBorne}), qui propagent la
 * corrélation des journaux, publication des événements à leurs observateurs asynchrones
 * ({@link io.argos.execution.PublicationAsynchrone}), signal lu dans une file de traitement différé
 * ({@link io.argos.execution.SignalEnAttente}) et délai croissant entre les tentatives d'une unité en échec
 * ({@link io.argos.execution.DelaiCroissant}).
 *
 * <p>Dépendances autorisées : modules techniques transverses seulement. Vérifiées par {@code ModuleBoundariesTest}.
 */
package io.argos.execution;
