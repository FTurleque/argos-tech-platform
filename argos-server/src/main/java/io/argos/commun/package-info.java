/**
 * Module technique {@code commun}, noyau commun du serveur (arc42 §5, ARCH-0053).
 *
 * <p>Contexte RLS et frontière transactionnelle ({@link io.argos.commun.ContexteBase}), accès JDBC
 * ({@link io.argos.commun.Jdbc}), format de pagination, erreurs du domaine partagées, clients HTTP sortants et
 * lecture bornée des réponses ({@code commun.http}), appelant et limiteur de débit ({@code commun.securite}).
 * Aucune règle métier ni aucun nom de table n'y figure.
 *
 * <p>Dépendances autorisées : aucun module. Vérifiées par {@code ModuleBoundariesTest}.
 */
package io.argos.commun;
