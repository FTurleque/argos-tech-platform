/**
 * Module {@code entites} (arc42 §5).
 *
 * <p>Entités culturelles suivies par un identifiant {@code <source>:<identifiant>} (ADR-0045) : copie locale minimale,
 * résolution auprès d'une source, événements datés avec leur historique, collecte des flux des médias et articles
 * rattachés par deux indices, signalements « hors sujet », recherche par nom ({@code RechercheEntites}) et règles de
 * conservation. Le module ne lit aucun abonnement par une requête : l'appelant lui donne les entités suivies et leurs
 * options, et seules quatre fonctions {@code SECURITY DEFINER} de la base (V43) lisent les filtres {@code ENTITE} des
 * abonnements, pour les entités à collecter, le nombre de comptes d'un univers ou d'un média et la conservation.
 *
 * <p>Dépendances autorisées : {@code catalog}, {@code ingestion}, {@code signal} (place d'analyse d'un contenu web,
 * {@code PlacesAnalyse}, R-19).
 * Vérifiées par {@code ModuleBoundariesTest}.
 */
package io.argos.entites;
