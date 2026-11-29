# Proposition : consolider les décisions et la description des modules

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Le sprint 5 de l'audit du 2026-11-28 regroupe trois écarts de gouvernance qui ont le même effet : la documentation au plus près des décisions et du code ne dit plus ce que le code applique [EXISTANT — `/docs/audit/2026-11-28/sprints.md`, « Sprint 5 — Décisions et cohérence des modules »].

- Six ADR que le code applique et que ses tests citent comme règle restent « Proposé » (ADR-0034, 0035, 0038, 0039, 0040, 0041), alors que l'index définit ce statut comme « décision préparée mais pas encore validée » [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-ARC-14, vérification du 28/11 à `01fea6d`].
- Les deux changements OpenSpec actifs `completer-configuration-conteneurs` et `durcir-conteneurs-de-service` sont fusionnés dans le code, toutes tâches cochées sauf la recette sur le NAS, mais ne sont pas archivés et la fiche `exploitation-plateforme` garde EXP-07 à EXP-12 et EXP-16 en [PROPOSITION] [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-DEP-33].
- Des `package-info` de modules décrivent une table de dépendances qui n'est plus celle que vérifie le test des frontières, et les modules transverses `commun`, `execution`, `horloge` et `observabilite` n'en ont pas [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-ARC-25].

L'ordre interne du sprint est AUD-ARC-14 → AUD-DEP-33 → AUD-ARC-25 [EXISTANT — `/docs/audit/2026-11-28/sprints.md`].

## What Changes — Changements

- **Statuts d'ADR** : ADR-0034, 0035, 0038, 0040 et 0041 passent « Accepté » (acceptés par le porteur le 2026-11-29) dans le fichier de l'ADR, l'index `/docs/architecture/adr/README.md`, arc42 §9.1 et les mentions « (Proposé) » du corps de la documentation (arc42 §8, fiches) [DÉCISION — porteur du projet, 2026-11-29, Q-1, Q-2, Q-3, Q-5, Q-6 ; design.md, D1].
- **ADR-0039** : reste « Proposé » ; l'écart est consigné dans l'ADR et dans arc42 §9.1, avec renvoi à `debloquer-file-enrichissement` : la phrase « sans limiteur par jeton » pour les appels sortants contredit le limiteur NVD décidé le 2026-11-29 dans ce changement (COL-16 : 5 requêtes par 30 s sans clé, 50 avec clé) ; une acceptation ultérieure suppose d'abord de réviser ce point [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D1].
- **Changements actifs** : basculer EXP-07 à EXP-12 et EXP-16 de la fiche `exploitation-plateforme` en [EXISTANT] avec la réserve « non vérifié sur le NAS (recette R-8) » [PROPOSITION — action d'AUD-DEP-33] ; archiver `completer-configuration-conteneurs` et `durcir-conteneurs-de-service`, leur recette sur le NAS (tâches 5.1 et 5.2) étant reportée à la recette R-8 de la fiche `exploitation-plateforme` [DÉCISION — porteur du projet, 2026-11-29, Q-7, Q-8 ; design.md, D2, DC-1].
- **Règle de gouvernance** : écrire dans la section « Règles » de `/docs/architecture/adr/README.md` la règle « un ADR appliqué passe en Accepté, ou son écart est consigné, à la fusion du changement qui l'applique » [DÉCISION — porteur du projet, 2026-11-29, Q-9 ; design.md, D5].
- **package-info** : aligner la ligne « Dépendances autorisées » de chaque `package-info` de module sur la table `ALLOWED` du test des frontières ; créer ceux de `commun`, `execution`, `horloge` et `observabilite` ; ajouter dans le test des frontières un contrôle automatisé qui compare la ligne de chaque `package-info` à la table [PROPOSITION — action d'AUD-ARC-25 ; emplacement du contrôle : DÉCISION — recommandation appliquée sans objection du porteur, 2026-11-29, Q-10 ; design.md, D3].
- Aucun comportement du système ne change ; aucun contrat, aucune donnée (**BREAKING** : aucun). Aucune migration Flyway (aucun numéro réservé ni utilisé).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — gouvernance, documentation et test de structure, sans comportement contractuel (`skip_specs: true` dans `.openspec.yaml`). L'archivage des deux changements actifs synchronisera leurs deltas déjà rédigés (EXP-07 à EXP-12, EXP-16) dans `/openspec/specs/exploitation-plateforme/spec.md` ; ce changement n'en rédige aucun.

## Périmètre

### Inclus

- ADR-0034, 0035, 0038, 0040, 0041 : passage en « Accepté », synchronisation des trois emplacements de statut et des mentions dans le corps de la documentation ; ADR-0039 : écart consigné (ADR, arc42 §9.1).
- Règle d'acceptation à la fusion dans `/docs/architecture/adr/README.md` (« Règles »).
- Fiche `/docs/specifications/exploitation-plateforme.md` : statut de EXP-07 à EXP-12 et EXP-16 ; liens vers les deux changements après archivage.
- Archivage de `completer-configuration-conteneurs` et `durcir-conteneurs-de-service` (décidé, Q-7, Q-8), avec les vérifications post-archivage d'`openspec/config.yaml` (`operations.archive.guidance`).
- `package-info.java` des modules de premier niveau de `io.argos` et contrôle de concordance avec la table des frontières.

### Exclu

- ADR-0007 et ADR-0012 : « Proposé » à juste titre, non appliqués [EXISTANT — AUD-ARC-14, vérification du 28/11].
- La recette elle-même sur le NAS (tâches 5.1 et 5.2 des deux changements, recette R-8) : exécution sur le matériel du porteur, hors de ce changement.
- Les autres statuts [PROPOSITION] de la fiche `exploitation-plateforme` dont le changement est archivé (EXP-01 à EXP-06, EXP-13 à EXP-15, EXP-17) : hors constat ; consignés dans « Écarts constatés ». La fiche est aussi visée par d'autres changements préparés en parallèle.
- La révision du texte d'ADR-0039 (phrase « sans limiteur par jeton ») et son acceptation : préalable à une décision ultérieure du porteur, hors de ce changement.
- La reformulation des ADR acceptés et l'ajout d'ADR-0042 à arc42 §9.1 : changement `actualiser-arc42-et-points-entree`.
- La modification de la table `ALLOWED` ou des frontières elles-mêmes : la table fait foi ; seuls les `package-info` s'y alignent.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Porteur du projet | a tranché le statut de chaque ADR, chaque archivage et la règle d'acceptation le 2026-11-29 (Q-1 à Q-9) ; Q-10 : recommandation appliquée sans objection | [DÉCISION] |
| Développeur, agent de codage | prépare les recommandations, applique les décisions, aligne les `package-info`, écrit le contrôle | [PROPOSITION] |
| Lecteur du code ou de l'architecture | lit des statuts et des dépendances conformes à ce que le code applique et à ce que le test vérifie | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| ADR-0034, 0035, 0038, 0039, 0040, 0041 au statut « Proposé » (ligne `- **Statut** :`) | [EXISTANT] | `grep -m1 Statut docs/architecture/adr/0*.md` relu le 2026-11-29 ; `/docs/architecture/adr/README.md:79`, `:97`, `:103-105`, `:109` ; `/docs/architecture/arc42/09-decisions.md:44-51` |
| ADR-0034 appliqué | [EXISTANT] | `.github/workflows/integration-continue.yml` ; `renovate.json` |
| ADR-0035 appliqué | [EXISTANT] | `argos-server/src/main/resources/db/migration/V22__roles_connexion_et_technique.sql`, `application.properties` (5 fichiers du code le citent) |
| ADR-0038 appliqué | [EXISTANT] | `argos-ui/src/session/configuration.ts` |
| ADR-0039 appliqué | [EXISTANT] | 21 fichiers du code le citent, dont `argos-server/src/test/java/io/argos/architecture/ClientsHttpCommunsTest.java`, `ObservateursEvenementsTest.java`, `AppelsReseauHorsTransactionTest.java` |
| ADR-0040 appliqué | [EXISTANT] | 14 fichiers, dont `argos-server/src/main/java/io/argos/commun/Pagination.java`, `api/DemandePage.java` |
| ADR-0041 appliqué | [EXISTANT] | 17 fichiers, module `io.argos.conservation`, `argos-server/src/test/java/io/argos/architecture/ConservationCompleteTest.java` |
| Définition des statuts, synchronisation de l'index et d'arc42 §9 | [EXIGENCE] | `/docs/architecture/adr/README.md`, « Statuts » et « Règles » 5 ; `/docs/architecture/arc42/09-decisions.md`, §9.2 |
| Deux changements actifs fusionnés, seule la recette NAS manque | [EXISTANT] | `openspec/changes/archive/2026-11-30-completer-configuration-conteneurs/tasks.md:32` (5.1 non cochée) ; `openspec/changes/archive/2026-11-30-durcir-conteneurs-de-service/tasks.md:33` (5.2 non cochée) ; AUD-DEP-33 |
| Prérequis d'archivage « après `fiabiliser-sauvegarde-et-roles-base` » levé | [EXISTANT] | `openspec/changes/archive/2026-11-24-fiabiliser-sauvegarde-et-roles-base/` ; `completer-configuration-conteneurs/tasks.md:69`, `durcir-conteneurs-de-service/tasks.md:62` |
| EXP-07 à EXP-12 et EXP-16 en [PROPOSITION] dans la fiche | [EXISTANT] | `/docs/specifications/exploitation-plateforme.md:70-75` et `:79` (règles métier) ; mentions du changement aux lignes 9, 17, 27, 34, 36, 56-58, 86-101, 183-209, 224, 233 |
| Archivage sur demande explicite seulement ; vérifications après archivage (lien Purpose, statuts de la fiche, liens repointés, `node scripts/verifier-docs.mjs`) | [EXIGENCE] | `openspec/config.yaml`, `operations.archive.guidance` |
| Limiteur NVD : 5 requêtes par 30 s sans clé, 50 avec clé (contredit « sans limiteur par jeton » d'ADR-0039) | [DÉCISION] | porteur du projet, 2026-11-29 ; `openspec/changes/debloquer-file-enrichissement/proposal.md` (COL-16, Q-5) ; `docs/architecture/adr/0039-*.md`, « Conséquences neutres / compromis » |
| Table `ALLOWED` et `TRANSVERSES` du test des frontières | [EXISTANT] | `argos-server/src/test/java/io/argos/architecture/ModuleBoundariesTest.java:41-85` |
| `package-info` en écart avec la table | [EXISTANT] | voir « Écarts constatés » (relu le 2026-11-29) |
| `package-info` absents pour `commun`, `execution`, `horloge`, `observabilite` | [EXISTANT] | `ls argos-server/src/main/java/io/argos/{commun,execution,horloge,observabilite}/package-info.java` : absents ; `conservation/package-info.java:8` existe |
| arc42 §5.6 concorde avec la table | [EXISTANT] | `/docs/architecture/arc42/05-vue-blocs.md:272-288` |

## Écarts constatés

- **Preuve qui a bougé (AUD-ARC-25)** : l'audit compte neuf `package-info` en écart ; à la révision courante, `impact/package-info.java:7-8` et `signal/package-info.java:6-7` concordent avec la table (corrigés par `468bf74`, postérieur à la base `01fea6d` de l'audit). Restent **sept** écarts : `catalog` (annonce `audit` et `workspace` « règle `catalogNEmprunteQueRlsEtErreurs` », règle supprimée ; table : `workspace` seul), `mcp` (annonce `projectintel`, absent de la table), `projectintel` (annonce `workspace`), `regintel` (annonce `signal` et `workspace`), `releaseradar` (annonce `signal`), `vulnintel` (annonce `catalog`), `workspace` (annonce `audit` ; table : aucun).
- **Ligne citée (AUD-ARC-14)** : la mention « ADR-0039, Proposé » d'arc42 §8 est à `/docs/architecture/arc42/08-concepts-transverses.md:108` (l'audit cite `:287`) ; la fiche `exploitation-plateforme` cite aussi ADR-0035 et ADR-0041 « (Proposé) » (`/docs/specifications/exploitation-plateforme.md:68`, `:80`).
- **EXP-05** : la fiche classe la règle [DÉCISION — porteur du projet, 2026-11-24 (Q-1)] alors que l'ADR qui la porte (ADR-0035) est « Proposé » : décision du porteur sur le fond, statut d'ADR non mis à jour ; résorbé par l'acceptation d'ADR-0035 [DÉCISION — porteur du projet, 2026-11-29, Q-2].
- **ADR-0039** : « Conséquences neutres / compromis » écrit que le débit vers NVD est borné « sans limiteur par jeton » ; le changement `debloquer-file-enrichissement` décide un limiteur NVD (COL-16 : 5 requêtes par 30 s sans clé, 50 avec clé) [DÉCISION — porteur du projet, 2026-11-29, Q-4 de ce changement ; Q-5 de `debloquer-file-enrichissement`].
- **Fiche `exploitation-plateforme`** : EXP-01 à EXP-06, EXP-13 à EXP-15 et EXP-17 restent [PROPOSITION] alors que leurs changements sont archivés (`2026-11-24-fiabiliser-sauvegarde-et-roles-base`, `2026-11-25-instrumenter-observabilite`, `2026-11-27-retenir-importer-et-paginer`) ; hors constat, non traité ici.
- Aucun écart entre la table `ALLOWED` et arc42 §5.6.
- **Suivi OpenSpec (AUD-DEP-33, audit du 2026-11-30)** : `fiabiliser-outillage-poste-et-ci`, fusionné et sans tâche ouverte, est archivé (tâche 3.5) ; `actualiser-arc42-et-points-entree` porte la tâche 3.1 cochée, la ligne ADR-0042 étant en §9.1 (tâche 3.6).
- **Statuts d'ADR dans les specs principales** : les lignes « Source » de `openspec/specs/exploitation-plateforme/spec.md` et `openspec/specs/performance-api-mcp/spec.md` qualifient ADR-0041 et ADR-0040 de « Proposé » ; elles reprennent le texte des changements qui les ont écrites et ne sont pas des emplacements de statut (RD-2 porte sur `docs/`).
- **ADR-0016** : `docs/specifications/inventaire-sbom.md` le qualifie de « Proposé » alors qu'il est accepté ; hors périmètre de ce changement.

## Impact

- **Composants** (arc42 §5) : aucun comportement modifié ; documentation de paquet des modules de §5.6 (y compris les modules techniques transverses `observabilite`, `horloge`, `execution`, `commun`) et test d'architecture.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune ; aucune migration.
- **Sécurité, confidentialité, droits** : aucune modification ; ADR-0035 (comptes et isolation des bases) passe « Accepté » sans changement du code [DÉCISION — porteur du projet, 2026-11-29, Q-2].
- **Exploitation et observabilité** : aucune ; la réserve NAS d'EXP-07 à EXP-12 et EXP-16 devient explicite.
- **Documentation durable à mettre à jour** : ADR-0034, 0035, 0038, 0040, 0041 (ligne Statut) ; ADR-0039 (écart consigné, décision inchangée) ; `/docs/architecture/adr/README.md` (index, « Règles ») ; `/docs/architecture/arc42/09-decisions.md` ; mentions de statut dans `/docs/architecture/arc42/08-concepts-transverses.md` et les fiches qui les citent ; `/docs/specifications/exploitation-plateforme.md`. Aucun diagramme.
- **ADR** : cinq ADR passent « Accepté » (Q-1, Q-2, Q-3, Q-5, Q-6) ; ADR-0039 reste « Proposé » avec écart consigné (Q-4) ; aucun nouvel ADR. La règle « un ADR appliqué passe en Accepté, ou son écart est consigné, à la fusion du changement qui l'applique » (réserve d'AUD-ARC-14) est une décision de gouvernance du porteur, écrite dans `/docs/architecture/adr/README.md`, sans ADR [DÉCISION — porteur du projet, 2026-11-29, Q-9].
- **Dépendances entre changements** : `actualiser-arc42-et-points-entree` modifie aussi `/docs/architecture/arc42/09-decisions.md` (ajout d'ADR-0042) ; appliquer les deux sur la même révision du fichier. Le contrôle des statuts d'ADR (fichier = index = §9.1) est porté par `actualiser-arc42-et-points-entree` (AUD-DOC-24).

## Conception requise

allégée — aucun comportement livré ; la conception consigne la décision par ADR, le circuit d'archivage, la règle d'acceptation, la cible de chaque `package-info` et la forme du contrôle de concordance.

## Questions ouvertes

Aucune : Q-1 à Q-9 sont tranchées par le porteur du projet le 2026-11-29 ; Q-10 suit la recommandation de design.md D3, appliquée sans objection du porteur.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | ADR-0034 (GitHub Actions et Renovate) : « Accepté », ou maintenu « Proposé » avec l'écart consigné ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] : « Accepté » ; statut basculé dans l'ADR, l'index, arc42 §9.1 et les mentions « Proposé » (tâches 2.1 à 2.3) | porteur du projet |
| Q-2 | ADR-0035 (comptes et isolation des bases) : « Accepté » (la règle EXP-05 est déjà une décision du porteur du 2026-11-24), ou maintenu « Proposé » ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D1] : « Accepté » ; mentions de la fiche `exploitation-plateforme` (`:68`, `:80`) mises à jour (tâche 2.3) | porteur du projet |
| Q-3 | ADR-0038 (configuration de l'IHM lue à l'exécution) : « Accepté », ou maintenu « Proposé » ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D1] : « Accepté » | porteur du projet |
| Q-4 | ADR-0039 (traitements de fond, événements, appels sortants) : « Accepté », ou maintenu « Proposé » ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D1] : maintenu « Proposé », écart consigné : la phrase « sans limiteur par jeton » pour les appels sortants contredit le limiteur NVD décidé le 2026-11-29 dans `debloquer-file-enrichissement` (COL-16 : 5 requêtes par 30 s sans clé, 50 avec clé) ; écart écrit dans l'ADR (sans réécrire la décision) et dans arc42 §9.1 (tâche 1.2) ; une acceptation ultérieure suppose d'abord de réviser ce point | porteur du projet |
| Q-5 | ADR-0040 (pagination des listes) : « Accepté », ou maintenu « Proposé » ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-5 ; design.md, D1] : « Accepté » | porteur du projet |
| Q-6 | ADR-0041 (conservation des données journalisées) : « Accepté », ou maintenu « Proposé » ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-6 ; design.md, D1] : « Accepté » | porteur du projet |
| Q-7 | Archiver `completer-configuration-conteneurs` maintenant, la recette NAS (tâche 5.1) étant reportée à la recette R-8, ou attendre la recette ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-7 ; design.md, DC-1, D2] : archiver ; tâche 5.1 reportée à la recette R-8 de la fiche `exploitation-plateforme` ; « attendre la recette » écarté ; archivage exécuté par la tâche 3.2 | porteur du projet |
| Q-8 | Archiver `durcir-conteneurs-de-service` maintenant, la recette NAS (tâche 5.2) étant reportée à la recette R-8, ou attendre la recette ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-8 ; design.md, DC-1, D2] : archiver ; tâche 5.2 reportée à la recette R-8 ; « attendre la recette » écarté ; archivage exécuté par la tâche 3.3 | porteur du projet |
| Q-9 | Adopter la règle « un ADR appliqué passe en Accepté (ou son écart est consigné) à la fusion du changement qui l'applique » ? Où l'écrire (`/docs/architecture/adr/README.md`, « Règles ») ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-9 ; design.md, D5] : règle adoptée, écrite dans la section « Règles » de `/docs/architecture/adr/README.md` (tâche 2.4) | porteur du projet |
| Q-10 | Le contrôle de concordance `package-info` / table vit-il dans le test des frontières (recommandé, design.md D3) ou dans `scripts/verifier-docs.mjs` ? | [DÉCISION — recommandation appliquée sans objection du porteur, 2026-11-29, Q-10 ; design.md, D3] : dans le test des frontières (`ModuleBoundariesTest`) ; `scripts/verifier-docs.mjs` écarté | porteur du projet |
