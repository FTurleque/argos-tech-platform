/**
 * Module {@code emploi} (arc42 §5).
 *
 * <p>Baromètres du marché du travail (ARCH-0046) : copie versionnée du référentiel des métiers ROME et recherche d'un métier
 * ({@code ReferentielMetiers}), indicateurs publiés par France Travail pour un métier et un territoire de France, collectés une
 * fois par couple suivi, conservés par période et lus avec la période précédente comparable. Le module ne lit aucun abonnement
 * par une requête : seules deux fonctions {@code SECURITY DEFINER} de la base (V51) lisent les filtres {@code BAROMETRE} des
 * abonnements, pour les couples à collecter et le nombre de comptes d'un baromètre ; elles ne rendent ni compte ni abonnement.
 * L'appelant lui donne les baromètres suivis.
 *
 * <p>Dépendances autorisées : {@code catalog} (territoires de France), {@code ingestion} (API Marché du travail).
 * Vérifiées par {@code ModuleBoundariesTest}.
 */
package io.argos.emploi;
