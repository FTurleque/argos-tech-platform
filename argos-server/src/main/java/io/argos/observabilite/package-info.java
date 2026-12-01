/**
 * Module technique {@code observabilite} (arc42 §5, §8.6, ADR-0036).
 *
 * <p>Corrélation des journaux, filtre des jetons, observation des tâches planifiées et leur contrôle de santé,
 * groupe de santé détaillé, comptage des échecs sans appelant, jauges ventilées par état
 * ({@link io.argos.observabilite.JaugesParEtat}) et erreurs imprévues retenues aux frontières
 * ({@link io.argos.observabilite.ErreursImprevues}, arc42 §8.5).
 *
 * <p>Dépendances autorisées : modules techniques transverses seulement. Vérifiées par {@code ModuleBoundariesTest}.
 */
package io.argos.observabilite;
