/**
 * Module {@code impact-engine} (arc42 §5).
 *
 * <p>Corrélation déterministe signal ↔ projet, niveau de confiance, statut d'action ; projets concernés par les
 * éléments d'une recherche de veille ({@link io.argos.impact.ProjetsConcernes}), action de mise à jour d'un avis pour
 * les paquets que des projets visibles utilisent ({@link io.argos.impact.ActionMiseAJour}).
 *
 * <p>Dépendances autorisées : {@code signal}, {@code releaseradar}, {@code inventory}, {@code aigateway},
 * {@code catalog} (référentiel des standards : dette de version et annonces, {@link io.argos.impact.RadarProjets}).
 * Vérifiées par {@code ModuleBoundariesTest}.
 */
package io.argos.impact;
