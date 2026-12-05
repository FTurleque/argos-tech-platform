# Proposition : appliquer les décisions restées en suspens après le solde documentaire du sprint 5

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

L'audit du 2026-12-05 relève des écarts entre des ADR acceptés et l'état du dépôt :
- Renovate peut proposer Quarkus 3.41 et suivantes, alors qu'ADR-0034 retient la ligne 3.40 (`adr/0034:68`) ;
- la date d'acceptation d'ADR-0025 reste à confirmer (`09-decisions.md:89`, ex-86) ;
- `CollecteWeb` et `Enricher` ne délèguent pas à une méthode qui reçoit l'instant courant, contrairement à la règle d'ADR-0031 (`adr/0031:77`).

[EXISTANT — `/docs/audit/2026-12-05/findings.md`, AUD-DOC-45]

Il relève aussi des preuves de test que le contrôle ne peut pas résoudre (AUD-DOC-48, AUD-TST-37) et une ACC-02 muette sur l'inscription sur invitation (AUD-DOC-41). La pull request #152 a soldé les changements documentaires qui portaient ces points. Elle a consigné les deux premiers écarts par des notes datées (`adr/0034:16`, `adr/0031:16`), reformulé ACC-02 sans scénarios de refus ni d'administrateur, et fait contrôler les ancres `Classe#méthode` (`scripts/citations-docs.mjs:1-4`). Elle n'a appliqué aucune des cinq décisions ci-dessous [EXISTANT — `git show c3d58b7`, vérification du 2026-12-05 décrite sous « Sources et preuves »].

Le porteur du projet décide de réunir ces cinq décisions dans un seul changement [DÉCISION — décision du porteur du projet, 2026-12-05].

## What Changes — Changements

- `renovate.json` : la règle Quarkus passe à `"allowedVersions": "<3.41.0"`, correctifs de la 3.40 LTS seulement, conformément à ADR-0034 [DÉCISION — décision du porteur du projet, 2026-12-05].
- En-tête d'ADR-0025 : la date passe au 2026-11-18, date de l'acceptation groupée d'arc42 §9.4. La ligne d'ADR-0025 du tableau d'arc42 §9.1 suit (`09-decisions.md:37`), ainsi que la décision consignée à `09-decisions.md:94`, qui disait le 2026-11-16 [DÉCISION — décision du porteur du projet, 2026-12-05].
- La règle d'ADR-0031 (« délègue à une méthode testable qui reçoit l'instant courant ») s'applique à `CollecteWeb` et `Enricher` par un refactoring à comportement constant, avec ses tests. La note d'écart d'ADR-0031 (`:16`) est remplacée par une note qui constate la conformité [DÉCISION — décision du porteur du projet, 2026-12-05].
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

- `renovate.json` ; note datée d'ADR-0034 (`:16`), qui décrit la nouvelle règle.
- `/docs/architecture/adr/0025-produit-ouvert-projet-personnel.md:11` ; `/docs/architecture/arc42/09-decisions.md:37`, `:94`.
- `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java`, `argos-server/src/main/java/io/argos/vulnintel/Enricher.java` et leurs tests ; note d'ADR-0031 (`:16`).
- Les 14 fiches de `docs/specifications/` qui citent une preuve hors de la forme retenue, listées dans `tasks.md`, tâche 4.1.
- Delta `specs/comptes-acces/spec.md` ; fiche `/docs/specifications/comptes-acces.md` ; test du mode `ouverte`.

### Exclu

- La tâche `argos-activite-purge`, qui transmet le jour courant et non l'instant (`adr/0031:16`) : hors de la décision, qui ne vise que `CollecteWeb` et `Enricher`.
- Les preuves citées hors de `docs/specifications/` (arc42, `tasks.md` des changements) : hors de la décision.
- `docs/specifications/README.md` : registre tenu à part.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Mainteneur, agent de codage | applique la règle Renovate, refond deux tâches planifiées, réécrit les preuves | [PROPOSITION] |
| Lecteur des fiches | lit des preuves toutes contrôlées, sous une seule forme | [PROPOSITION] |
| Porteur du projet | a décidé les cinq points le 2026-12-05 | [DÉCISION — décision du porteur du projet, 2026-12-05] |

## Sources et preuves

Vérification sur main (`c3d58b7`, fusion de la pull request #152) le 2026-12-05.

| Élément | Statut | Source |
|---|---|---|
| Point 1 non appliqué : Quarkus borné à `<4.0.0` ; écart consigné par note | [EXISTANT] | `renovate.json:55-58` ; `adr/0034-integration-continue-github-actions-renovate.md:16` |
| Point 2 non appliqué : en-tête d'ADR-0025 au 2026-11-16, tableau et décision consignée au 2026-11-16 | [EXISTANT] | `adr/0025-produit-ouvert-projet-personnel.md:11` ; `09-decisions.md:37`, `:94` |
| Point 3 non appliqué : lectures d'horloge dans les méthodes déléguées ; écart consigné par note | [EXISTANT] | `CollecteWeb.java:128`, `:132` ; `Enricher.java:92`, `:155` ; `adr/0031-planification-quarkus-scheduler.md:16` |
| Point 4 non appliqué : 109 citations hors de la forme retenue, sur 78 lignes et 14 fiches ; 38 déjà sous la forme `paquet/Classe#méthode` | [EXISTANT] | recherche décrite en tâche 4.1, au 2026-12-05 |
| Contrôle déjà en place : ancres `Classe#méthode`, `paquet/Classe#méthode`, `paquet.Classe#méthode`, `chemin.java#méthode` et `#méthode` qui prolonge la classe précédente, résolues vers une méthode déclarée | [EXISTANT] | `scripts/citations-docs.mjs:1-4`, `:83-130` ; `scripts/verifier-docs.mjs:4`, `:174-176` |
| Point 5 non appliqué : ACC-02 reformulée avec S1 et S2 seulement ; aucun test du mode `ouverte` | [EXISTANT] | `/openspec/specs/comptes-acces/spec.md` (ACC-02) ; `grep -rn "inscription=ouverte" argos-server/src/test` vide |
| Comportement de S3 à S5 livré | [EXISTANT] | `argos-server/src/main/java/io/argos/workspace/ComptesService.java:84-90` ; `api/GestionErreurs.java:52-54` ; `application.properties:506`, `:510` ; `api/comptes/PremiereConnexionTest.java:95`, `:103` |
| Cinq décisions | [DÉCISION] | décision du porteur du projet, 2026-12-05 |

## Écarts constatés

- **Décision consignée contredite** : `09-decisions.md:94` consigne « ADR-0025 est accepté à la date de son en-tête, le 2026-11-16 — porteur du projet, 2026-12-05 ». La décision du même jour retient le 2026-11-18 : la ligne est remplacée, elle n'est pas complétée (tâche 2.1).
- **Formes admises par le contrôle** : `scripts/citations-docs.mjs` accepte `Classe#méthode` et `paquet.Classe#méthode`. Les fiches s'en tiennent désormais à `paquet/Classe#méthode`, mais aucun contrôle n'interdit les autres formes, ce que la décision n'exige pas : la recherche de la tâche 4.1 fait la preuve.
- **Preuve partielle d'ACC-02-S4** : `PremiereConnexionTest#administrateurPlateformeInitial` vérifie l'administration, mais pas l'absence d'espace (tâche 5.2).

## Impact

- **Composants** (arc42 §5) : `signal` (`CollecteWeb`) et `vuln-intel` (`Enricher`), refondus à comportement constant.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : aucune.
- **Exploitation et observabilité** : Renovate ne propose plus de mineure Quarkus 3.41 ou suivante ; une pull request Renovate ouverte sur Quarkus (`renovate/quarkus.platform.version`) est à relire.
- **Documentation durable à mettre à jour** : fiche `comptes-acces` ; 14 fiches (preuves) ; ADR-0025 (en-tête), ADR-0031 et ADR-0034 (notes) ; arc42 §9.
- **ADR** : ADR-0031 et ADR-0034 appliqués ; date de l'en-tête d'ADR-0025 corrigée. Aucune décision modifiée, aucun nouvel ADR.
- **Dépendances entre changements** : les fiches réécrites (tâche 4.1) sont aussi touchées par d'autres changements actifs ; appliquer sur une branche rebasée. La branche non fusionnée `claude/inscription-premiere-connexion` modifie ACC-13 et ajoute des exigences à partir d'ACC-16 : elle doit être rebasée sur ce delta d'ACC-02.

## Conception requise

allégée — une règle de configuration, un refactoring local à comportement constant, des corrections documentaires et trois scénarios qui décrivent un comportement livré.

## Questions ouvertes

Aucune : les cinq points sont décidés par le porteur du projet le 2026-12-05.
