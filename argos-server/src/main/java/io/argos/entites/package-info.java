/**
 * Module {@code entites} (arc42 §5).
 *
 * <p>Entités culturelles suivies par un identifiant {@code <source>:<identifiant>} (ADR-0045) : copie locale minimale,
 * résolution auprès d'une source, événements datés avec leur historique, articles rattachés. Le module ne lit aucun
 * abonnement : l'appelant lui donne les entités suivies et leurs options.
 *
 * <p>Dépendances autorisées : {@code catalog}, {@code ingestion}.
 * Vérifiées par {@code ModuleBoundariesTest}.
 */
package io.argos.entites;
