# Proposition : Épingler la version majeure de PostgreSQL et encadrer sa montée

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

L'image de la base est passée de `postgres:18` à `postgres:19` (commit `9fb9032`) sans procédure de montée de version majeure. L'image range ses données dans un sous-dossier propre à sa version majeure (`/var/lib/postgresql/18/docker` en 18, `/var/lib/postgresql/19/docker` en 19) et le volume `argos-pgdata` est monté sur `/var/lib/postgresql` sans `PGDATA` explicite. Sur un volume existant, l'image 19 ne voit donc pas les données 18 : elle initialise un cluster vide, `initialiser-bases.sh` recrée des bases vides, Flyway recrée le schéma et Keycloak repart sans comptes. Aucune erreur ne signale le problème : la plateforme démarre « saine » mais vide. La sauvegarde nocturne archive ensuite la base vide, et la rotation (`ARGOS_BACKUP_KEEP=14`) efface en 14 jours les dernières archives valides [EXISTANT — `/docs/audit/2026-11-30/findings.md`, AUD-DEP-35, sévérité Élevée].

La suite Maven démarre en outre `postgres:18` (Dev Services, image par défaut de Quarkus) alors que `compose.yaml` déploie `postgres:19` : les tests ne vérifient pas la version déployée [EXISTANT — AUD-DEP-35, journal Testcontainers de `mvn -B clean verify` à `8c6c5b3`].

Le sprint 1 de l'audit du 2026-11-30 fixe le critère de sortie : l'image de la base est épinglée sur une version majeure explicite ; une montée majeure suit une procédure écrite ; un démarrage sur un dossier de données d'une autre version majeure échoue au lieu de créer une base vide ; Renovate ne propose plus de montée majeure de postgres sans revue [PROPOSITION — `/docs/audit/2026-11-30/sprints.md`, « Sprint 1 »].

## What Changes — Changements

- `compose.yaml`, `e2e/compose.yaml` et les Dev Services de la suite Maven démarrent tous la même version majeure, PostgreSQL 18 [DÉCISION — porteur du projet, 2026-11-30, Q-1 ; design.md, D1] (EXP-27).
- Le service `postgres` refuse de démarrer, sans créer de base, quand le volume contient les données d'une autre version majeure et aucune donnée pour la sienne ; le message nomme la version trouvée et renvoie à la procédure [PROPOSITION — design.md, D2] (EXP-27).
- Le guide de déploiement décrit la montée de version majeure par sauvegarde, volume neuf et restauration avec les scripts existants, l'ancien volume étant gardé pour le retour arrière [DÉCISION — porteur du projet, 2026-11-30, Q-2 ; design.md, D3] (EXP-27).
- Renovate ne propose plus de version majeure de l'image `postgres`, comme pour les images Java, Maven et Node.js [DÉCISION — porteur du projet, 2026-11-30, Q-3 ; design.md, D4] (outillage, sans exigence).
- `scripts/verifier-configuration.mjs` vérifie que les trois emplacements déclarent la même version majeure [PROPOSITION — design.md, D1] (outillage, sans exigence).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable : le comportement complète la capacité `exploitation-plateforme`.

### Modified Capabilities — Capacités modifiées

- `exploitation-plateforme` : ajout d'EXP-27 (version majeure de la base épinglée, démarrage refusé sur les données d'une autre version majeure, montée par la procédure écrite).

## Périmètre

### Inclus

- Image `postgres:18` dans `compose.yaml` et `e2e/compose.yaml` ; image des Dev Services de test épinglée sur la même version.
- Garde au démarrage du service `postgres` (script monté en lecture seule, point d'entrée du conteneur).
- Procédure de montée majeure dans `/docs/deploiement/synology-et-pc.md`, exercée sur une pile isolée.
- Règle Renovate et contrôle de cohérence des versions dans `scripts/verifier-configuration.mjs`.
- Mise à jour d'ADR-0034 (Proposé, point 5), de la fiche `exploitation-plateforme` et d'arc42 §7.

### Exclu

- Montée effective en PostgreSQL 19 : elle se fera plus tard, par la procédure de ce changement, dans un changement à part [DÉCISION — porteur du projet, 2026-11-30, Q-1].
- `pg_upgrade --link` : non documenté [DÉCISION — porteur du projet, 2026-11-30, Q-2].
- Récupération d'un cluster 19 déjà démarré sur le NAS : sans objet, aucun déploiement durable n'a tiré l'image 19 [DÉCISION — porteur du projet, 2026-11-30, Q-4].
- Alignement de la documentation restée en 18 (AUD-DOC-30) : avec le retour à 18, ces mentions redeviennent exactes ; le reste de l'alignement relève du sprint 5.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant de la plateforme | Redéploie la pile ; suit la procédure de montée majeure le moment venu | [PROPOSITION] |
| Renovate | Ne propose plus de montée majeure de `postgres` | [PROPOSITION] |
| Porteur du projet | A tranché Q-1 à Q-4 le 2026-11-30 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| `image: postgres:19` dans la pile et dans l'e2e | [EXISTANT] | `compose.yaml:39` ; `e2e/compose.yaml:14` |
| Volume monté sur `/var/lib/postgresql`, sans `PGDATA` | [EXISTANT] | `compose.yaml:73-74` |
| Bases et rôles créés au premier démarrage d'un dossier de données vide | [EXISTANT] | `compose.yaml:75-76` ; `deploiement/postgres/initialiser-bases.sh` |
| `PGDATA` par défaut propre à la version majeure de l'image | [EXISTANT] | AUD-DEP-35 (documentation de l'image officielle, « PGDATA »), non rejoué ici |
| Dev Services sans `image-name` | [EXISTANT] | `argos-server/src/main/resources/application.properties:29-37` |
| Majeures désactivées pour `node`, `maven`, `eclipse-temurin`, pas pour `postgres` | [EXISTANT] | `renovate.json:45-50` ; ADR-0034 (Proposé), point 5 |
| Aucune procédure de montée majeure | [EXISTANT] | `git grep -n pg_upgrade` sans résultat ; `/docs/deploiement/synology-et-pc.md` |
| Sauvegarde et restauration rejouables sur un volume neuf | [EXISTANT] | `scripts/sauvegarder-base.sh`, `scripts/restaurer-base.sh` ; EXP-01 à EXP-04 ; guide, « Passer aux comptes de base distincts » |
| Retour à 18, dump et restauration, majeures désactivées, NAS jamais passé en 19 | [DÉCISION] | porteur du projet, 2026-11-30, Q-1 à Q-4 |

## Écarts constatés

- `compose.yaml` déploie 19, la suite Maven teste 18 et la documentation décrit 18 (`README.md`, guide de déploiement, ADR-0032, ADR-0035, diagramme D-11, `e2e/NOTICE`) : le retour à 18 rend ces mentions exactes.
- Le commentaire `compose.yaml:73` (« À partir de PostgreSQL 18, l'image attend le volume sur /var/lib/postgresql ») ne dit pas que le sous-dossier dépend de la version majeure.
- Les autres preuves de l'audit tiennent.

## Impact

- **Composants** (arc42 §5) : PostgreSQL ; outillage d'exploitation (`deploiement/postgres/`, `scripts/`) ; configuration de test du Quarkus Backend.
- **Contrats d'interface** : aucun contrat d'API ; nouveau refus de démarrage du service `postgres` (design.md, Contrats d'interface).
- **Données et persistance** : aucune migration Flyway ; aucune donnée déplacée par le retour à 18 (Q-4).
- **Sécurité, confidentialité, droits** : aucun changement des comptes ; le script de garde tourne sous l'utilisateur `postgres` (999), sans capacité (EXP-16).
- **Exploitation et observabilité** : un démarrage refusé rend `postgres` non sain ; `argos` et `keycloak`, qui attendent sa santé, ne démarrent pas.
- **Documentation durable à mettre à jour** : fiche `exploitation-plateforme`, arc42 §7, guide `/docs/deploiement/synology-et-pc.md`, ADR-0034.
- **ADR** : ADR-0034 (Proposé), point 5, complété en place pour les majeures de `postgres` ; aucune décision candidate à un nouvel ADR (design.md).

## Conception requise

Complète : démarrage du service de données, procédure d'exploitation et outillage de dépendances.

## Questions ouvertes

Aucune : Q-1 à Q-4 sont tranchées par le porteur du projet le 2026-11-30.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Quelle version majeure épingler : retour à 18 ou maintien de 19 avec procédure ? | tranchée [DÉCISION — porteur du projet, 2026-11-30, Q-1 ; design.md, D1] : retour à 18 ; la montée en 19 suivra plus tard la procédure de ce changement | porteur du projet |
| Q-2 | Quelle méthode de montée majeure documenter ? | tranchée [DÉCISION — porteur du projet, 2026-11-30, Q-2 ; design.md, D3] : sauvegarde, volume neuf et restauration par les scripts existants ; `pg_upgrade` non documenté | porteur du projet |
| Q-3 | Renovate doit-il désactiver les majeures de `postgres` ou les soumettre à approbation ? | tranchée [DÉCISION — porteur du projet, 2026-11-30, Q-3 ; design.md, D4] : désactivées, comme Java, Maven et Node.js | porteur du projet |
| Q-4 | Un déploiement durable a-t-il déjà démarré l'image 19 ? | répondue [DÉCISION — porteur du projet, 2026-11-30, Q-4] : non ; aucune récupération à prévoir | porteur du projet |
