/**
 * Module {@code source-ingestion} (arc42 §5).
 *
 * <p>Connecteurs vers les sources externes, planification, idempotence. Aucune dépendance métier.
 *
 * <p>La racine du paquet porte le socle commun des clients de source : {@link io.argos.ingestion.AppelBorne}
 * (appel borné et défaillances traduites), {@link io.argos.ingestion.EtatSource} et
 * {@link io.argos.ingestion.ErreurSource} (état suivi selon la nature du motif d'échec),
 * {@link io.argos.ingestion.SanteSource} (contrôle d'exploitation), {@link io.argos.ingestion.AdresseSource}
 * (adresse en https contrôlée au démarrage), {@link io.argos.ingestion.AccesSource} (lecture des réglages d'accès) et
 * {@link io.argos.ingestion.DebitSortant} (débit sortant borné).
 * Un paquet de source ne dépend d'aucun autre : {@code PaquetsDeSourceIndependantsTest}.
 *
 * <p>Dépendances autorisées : aucune.
 * Vérifiées par {@code ModuleBoundariesTest}.
 */
package io.argos.ingestion;
