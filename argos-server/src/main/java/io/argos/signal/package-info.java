/**
 * Module {@code signal} (arc42 §5).
 *
 * <p>Signaux normalisés, taxonomie, déduplication, recherche plein texte de la veille ({@code signal.recherche}),
 * places d'analyse des contenus web ({@code signal.analyse}), signal lu dans une file de traitement différé
 * ({@link io.argos.signal.SignalEnAttente}), base de ces files ({@link io.argos.signal.FileAttente} : report et abandon
 * gardés par la date de demande, décompte par état) et leur jauge de profondeur ({@link io.argos.signal.JaugesFile}).
 *
 * <p>Dépendances autorisées : {@code ingestion}, {@code catalog}, {@code aigateway} (résumé IA des actualités web) et
 * les modules techniques transverses ({@code commun} : contexte RLS, JDBC, erreurs communes).
 * Vérifiées par {@code ModuleBoundariesTest}.
 */
package io.argos.signal;
