# Proposition : appliquer les décisions restées en suspens après le solde documentaire du sprint 5

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

L'audit du 2026-12-05 relève des écarts entre des ADR acceptés et l'état du dépôt, des preuves de test que le contrôle ne peut pas résoudre et une ACC-02 muette sur l'inscription sur invitation [EXISTANT — `/docs/audit/2026-12-05/findings.md`, AUD-DOC-45, AUD-DOC-48, AUD-TST-37, AUD-DOC-41]. État vérifié au 2026-12-08 :
- Renovate borne Quarkus à la ligne 3.40 LTS que retient ADR-0034 (`renovate.json`, règle Quarkus) ;
- ADR-0025 porte la date d'acceptation du 2026-11-18 dans son en-tête, dans le tableau d'arc42 §9.1 et dans la décision consignée en arc42 §9 ;
- `CollecteWeb` et `Enricher` délèguent à une méthode qui reçoit l'instant courant (`collecterSourcesEchues(Instant)`, `retryMissing(Instant, int)`), conformément à la règle d'ADR-0031 ;
- 14 fiches de `docs/specifications/` citent encore des preuves de test hors de la forme `paquet/Classe#méthode` ;
- la fiche `comptes-acces` ne porte aucun des scénarios ACC-02-S3 à S5 et aucun test du serveur ne règle `argos.comptes.inscription`.

[EXISTANT — `git` sur la branche, commits 1ee39c59 (points 1 et 2) et 387a153d (point 3) présents sur `origin/main` ; vérification décrite sous « Sources et preuves »]

Les points 1 à 3 sont appliqués ; les points 4 et 5 restent ouverts. La pull request #152 a soldé les changements documentaires qui portaient ces points et fait contrôler les ancres `Classe#méthode` (`scripts/citations-docs.mjs`, en tête de fichier).

Le porteur du projet décide de réunir ces cinq décisions dans un seul changement [DÉCISION — décision du porteur du projet, 2026-12-05].

## What Changes — Changements

- `renovate.json` : la règle Quarkus passe à `"allowedVersions": "<3.41.0"`, correctifs de la 3.40 LTS seulement, conformément à ADR-0034 [DÉCISION — décision du porteur du projet, 2026-12-05].
- En-tête d'ADR-0025 : la date passe au 2026-11-18, date de l'acceptation groupée d'arc42 §9.4. La ligne d'ADR-0025 du tableau d'arc42 §9.1 suit, ainsi que la décision consignée en arc42 §9 [DÉCISION — décision du porteur du projet, 2026-12-05].
- La règle d'ADR-0031 (« délègue à une méthode testable qui reçoit l'instant courant ») s'applique à `CollecteWeb` et `Enricher` par un refactoring à comportement constant, avec ses tests. La note d'écart d'ADR-0031 est remplacée par une note qui constate la conformité [DÉCISION — décision du porteur du projet, 2026-12-05].
- Les preuves de test Java des fiches de `docs/specifications/` sont toutes réécrites sous la seule forme `paquet/Classe#méthode`, une classe citée seule s'écrivant `paquet/Classe`. Les formes réécrites sont `Classe.méthode`, `Classe : méthode`, `Classe#méthode` non qualifiée, `paquet.Classe#méthode` et `chemin.java#méthode`. Le contrôle existant les résout [DÉCISION — décision du porteur du projet, 2026-12-05].
- ACC-02 reçoit les scénarios S3 (refus sans invitation, 403 `INSCRIPTION_SUR_INVITATION`), S4 (administrateur plateforme initial) et S5 (mode `ouverte`), avec le test du mode `ouverte` [DÉCISION — décision du porteur du projet, 2026-12-05].
- Aucun comportement du système ne change (**BREAKING** : aucun). Aucune migration Flyway, aucun ADR nouveau, aucune décision d'ADR modifiée.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucun comportement nouveau.

### Modified Capabilities — Capacités modifiées

- `comptes-acces` : ACC-02 modifiée. La description reste inchangée ; les scénarios ACC-02-S3 à ACC-02-S5 sont ajoutés et décrivent le comportement déjà livré.

## Périmètre

### Inclus

- `renovate.json` ; note datée d'ADR-0034, qui décrit la règle.
- `/docs/architecture/adr/0025-produit-ouvert-projet-personnel.md` (en-tête) ; `/docs/architecture/arc42/09-decisions.md` (tableau §9.1 et décision consignée).
- `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java`, `argos-server/src/main/java/io/argos/vulnintel/Enricher.java` et leurs tests ; note d'ADR-0031.
- Les 14 fiches de `docs/specifications/` qui citent une preuve hors de la forme retenue, listées dans `tasks.md`, tâche 4.1.
- Delta `specs/comptes-acces/spec.md` ; fiche `/docs/specifications/comptes-acces.md` ; test du mode `ouverte`.

### Exclu

- La tâche `argos-activite-purge`, qui transmet le jour courant et non l'instant (note d'ADR-0031) : hors de la décision, qui ne vise que `CollecteWeb` et `Enricher`.
- Les preuves citées hors de `docs/specifications/` (arc42, `tasks.md` des changements) : hors de la décision.
- `docs/specifications/README.md` : registre tenu à part.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Mainteneur, agent de codage | applique la règle Renovate, refond deux tâches planifiées, réécrit les preuves | [PROPOSITION] |
| Lecteur des fiches | lit des preuves toutes contrôlées, sous une seule forme | [PROPOSITION] |
| Porteur du projet | a décidé les cinq points le 2026-12-05 | [DÉCISION — décision du porteur du projet, 2026-12-05] |

## Sources et preuves

Vérification sur la branche `claude/sprint-6-audit-f3c3c1` (fusionnée avec `origin/main`) le 2026-12-08.

| Élément | Statut | Source |
|---|---|---|
| Point 1 appliqué : règle Quarkus `allowedVersions: "<3.41.0"` ; note d'ADR-0034 qui décrit la règle | [EXISTANT] | `renovate.json` (règle Quarkus) ; `adr/0034-integration-continue-github-actions-renovate.md` (« Note du 2026-12-08 ») ; commit 1ee39c59 |
| Point 2 appliqué : en-tête d'ADR-0025, tableau d'arc42 §9.1 et décision consignée au 2026-11-18 | [EXISTANT] | `adr/0025-produit-ouvert-projet-personnel.md` (`- **Date** : 2026-11-18`) ; `arc42/09-decisions.md` ; commit 1ee39c59 |
| Point 3 appliqué : `CollecteWeb.collecterSourcesEchues(Instant)` et `Enricher.retryMissing(Instant, int)` reçoivent l'instant ; note d'ADR-0031 | [EXISTANT] | `CollecteWeb.java`, `Enricher.java` ; `CollecteWebTest`, `EnricherTest` ; `adr/0031-planification-quarkus-scheduler.md` (« Note du 2026-12-08 ») ; commit 387a153d |
| Point 4 ouvert : 14 fiches portent des citations hors de la forme retenue ; `inventaire-sbom` 25 lignes, `radar-standards` 23, `activite-projets` 16, `profils-veille` 12, `recherche-veille` et `veille-reglementaire` 11 chacune | [EXISTANT] | recherche décrite en tâche 4.1, au commit 0a34569e (2026-12-08) |
| Contrôle en place : ancres `Classe#méthode`, `paquet/Classe#méthode`, `paquet.Classe#méthode`, `chemin.java#méthode` et `#méthode` qui prolonge la classe précédente, résolues vers une méthode déclarée | [EXISTANT] | `scripts/citations-docs.mjs` ; `scripts/verifier-docs.mjs` |
| Point 5 ouvert : ACC-02 de la spec de référence porte S1 et S2 seulement ; aucun test du mode `ouverte` | [EXISTANT] | `/openspec/specs/comptes-acces/spec.md` (ACC-02) ; `git grep -n "argos.comptes.inscription" -- argos-server/src/test` vide |
| Comportement de S3 à S5 livré | [EXISTANT] | `argos-server/src/main/java/io/argos/workspace/ComptesService.java` (création du compte selon le mode d'inscription) ; `api/GestionErreurs.java` (`INSCRIPTION_SUR_INVITATION`) ; `application.properties` (`argos.comptes.inscription`) ; `api/comptes/PremiereConnexionTest` |
| Cinq décisions | [DÉCISION] | décision du porteur du projet, 2026-12-05 |

## Écarts constatés

- **Décision consignée** : arc42 §9 consigne l'acceptation d'ADR-0025 le 2026-11-18, conformément à la décision du porteur du projet du 2026-12-05 (tâche 2.1).
- **Formes admises par le contrôle** : `scripts/citations-docs.mjs` accepte `Classe#méthode` et `paquet.Classe#méthode`. Les fiches doivent s'en tenir à `paquet/Classe#méthode`, mais aucun contrôle n'interdit les autres formes, ce que la décision n'exige pas : la recherche de la tâche 4.1 fait la preuve.
- **Preuve partielle d'ACC-02-S4** : `PremiereConnexionTest#administrateurPlateformeInitial` vérifie l'administration, mais pas l'absence d'espace (tâche 5.2).

## Impact

- **Composants** (arc42 §5) : `signal` (`CollecteWeb`) et `vuln-intel` (`Enricher`), refondus à comportement constant.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : aucune.
- **Exploitation et observabilité** : Renovate ne propose aucune mineure Quarkus 3.41 ou suivante ; une pull request Renovate ouverte sur Quarkus (`renovate/quarkus.platform.version`) est à relire contre la règle.
- **Documentation durable à mettre à jour** : fiche `comptes-acces` ; 14 fiches (preuves) ; ADR-0025 (en-tête), ADR-0031 et ADR-0034 (notes) ; arc42 §9.
- **ADR** : ADR-0031 et ADR-0034 appliqués ; date de l'en-tête d'ADR-0025 corrigée. Aucune décision modifiée, aucun nouvel ADR.
- **Dépendances entre changements** : les fiches réécrites (tâche 4.1) sont aussi touchées par d'autres changements actifs ; appliquer sur une branche rebasée. La branche non fusionnée `claude/inscription-premiere-connexion` modifie ACC-13 et ajoute des exigences à partir d'ACC-16 : elle doit être rebasée sur ce delta d'ACC-02.

## Conception requise

allégée — une règle de configuration, un refactoring local à comportement constant, des corrections documentaires et trois scénarios qui décrivent un comportement livré.

## Questions ouvertes

Aucune : les cinq points sont décidés par le porteur du projet le 2026-12-05.
