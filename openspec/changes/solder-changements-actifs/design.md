# Conception : solder les changements actifs livrés et corriger leurs documents

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — correction documentaire et procédure d'archivage ; aucun comportement du système.

## Contexte technique

- `openspec archive <changement>` reporte les deltas dans `openspec/specs/` et déplace le dossier sous `openspec/changes/archive/<date>-<nom>/` ; `scripts/verifier-docs.mjs` exclut les archives de ses contrôles de liens et de chemins (`EXCLUS`) [EXISTANT — `/openspec/changes/archive/2026-12-02-corriger-references-documentaires/design.md`, « Contexte technique »]. Un passage faux d'un document archivé n'est donc plus contrôlé, et un delta faux entre dans la spec principale : les corrections précèdent l'archivage.
- L'archivage ne se fait que sur demande explicite ; après lui : lien de Purpose, statuts des fiches, liens repointés, `verifier-docs` [EXIGENCE — `openspec/config.yaml`, `operations.archive.guidance`].
- `scripts/verifier-docs.mjs` contrôle aussi les identifiants et matrices des changements actifs et le statut d'une tâche citée dans le registre [EXISTANT — même source].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-DEP-33, AUD-DOC-50 et AUD-DOC-52.

## Objectifs et non-objectifs

**Objectifs :**
- Chaque document d'un changement actif décrit le code et la preuve consignée dans sa propre matrice.
- Chaque changement livré est archivé, ou porte dans son `tasks.md` le motif écrit de son maintien.
- La spec `inventaire-sbom` contient l'exigence qu'elle cite.

**Non-objectifs :**
- Réécrire une exigence d'un changement pour la rendre conforme au code.
- Exécuter les preuves d'exploitation réservées au porteur (restauration chiffrée, approbation de publication).

## Composants impactés, responsabilités et frontières

Non applicable — aucun composant d'arc42 §5.

## Modèle de domaine et invariants

- RS-1 : dans un changement actif, aucune ligne de la stratégie de vérification de `design.md` ne dit « à écrire », « à adapter » ou « à exécuter » pour un scénario que la matrice de `tasks.md` consigne « passe », « réussi », « vert » ou « prouvé ».
- RS-2 : toute classe de test citée comme « étendue » ou « cas ajoutés » existe et porte les cas annoncés ; sinon la classe est écrite « à créer ».
- RS-3 : un changement livré reste actif seulement avec une section « Motif du maintien » dans son `tasks.md` (tâches restantes, preuve attendue, constat ou changement qui la porte).

## Traitements et interactions

### DC-1 — Solder un changement livré

Question : dans quel ordre corriger, compléter, archiver ? Type : organigramme (flowchart). Cible. Concerne AUD-DOC-50, AUD-DEP-33.

```mermaid
flowchart TD
    A[Changement livré actif] --> B[Corriger ses documents, tableau DOC-50]
    B --> C{Tâches restantes exécutables par un agent ?}
    C -->|oui| D[Exécuter et consigner la preuve]
    C -->|non| E[Écrire le motif du maintien, RS-3]
    D --> F{Toutes les tâches cochées ?}
    F -->|oui| G{Demande explicite du porteur ?}
    F -->|non| E
    G -->|oui| H[Archiver, puis fiches et statuts]
    G -->|non| I[Rester actif, documents justes]
```

Explication : la demande explicite d'archivage est donnée pour les changements soldés après les corrections [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1] ; la correction précède toujours l'archivage ; un changement qui attend une preuve d'exploitation reste actif avec son motif, sans être archivé avec une tâche décochée.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Non applicable. Plusieurs sessions travaillent en parallèle : avant l'archivage, vérifier qu'aucune branche ouverte ne modifie les specs principales touchées par les deltas (`inventaire-sbom`, `exploitation-plateforme`, `activite-projets`, `veille-reglementaire`, `notifications-poste`).

## Sécurité et isolation

Non applicable.

## Gestion des erreurs et reprise

Un archivage refusé par `openspec archive` (delta invalide, en-tête MODIFIED introuvable) est corrigé dans le changement concerné avant de reprendre ; aucun report manuel dans les specs principales.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Retour arrière d'un archivage : `git revert` du commit d'archivage (dossier et specs principales ensemble).

## Décisions, alternatives et compromis

### D1 — Corriger avant d'archiver, passage par passage

- **Statut** : [PROPOSITION] — action d'AUD-DOC-50.
- **Choix** : corriger chaque passage du tableau DOC-50 ci-dessous selon la source citée, sans toucher aux exigences ; les tables de vérification reprennent l'état et les classes de la matrice.
- **Justification** : l'archivage sort ces documents du contrôle et reporte les deltas ; corriger ensuite toucherait des archives.
- **Alternatives écartées** : archiver d'abord et corriger les archives — contraire à la règle des audits et archives (documents datés), et la spec principale recevrait un statut d'ADR faux.
- **Compromis** : documents d'un changement livré modifiés après coup ; le commit cite AUD-DOC-50.
- **ADR** : non.

### D2 — Ordre d'archivage

- **Statut** : [PROPOSITION] — action d'AUD-DEP-33 ; archivage des changements soldés et maintien motivé des autres : [DÉCISION — décision du porteur du projet, 2026-12-05] (Q-1).
- **Choix** : `borner-imports-inventaire` d'abord (INV-17 entre dans la spec de référence) ; puis `restreindre-rattachement-depots` ; puis `durcir-sante-et-sauvegardes` et `securiser-publication-desktop` quand leurs tâches sont cochées, sinon motif écrit (RS-3).
- **Justification** : priorité donnée par le constat (`plan-action.md:39`) ; les deux premiers n'attendent qu'une CI locale.
- **Alternatives écartées** : archiver les quatre avec leurs tâches décochées — l'archive affirmerait une livraison sans preuve (restauration, publication).
- **Compromis** : deux changements peuvent rester actifs ; leur motif est visible.
- **ADR** : non.

### D3 — Classes de test des changements de spécification

- **Statut** : [PROPOSITION] — action d'AUD-DOC-52.
- **Choix** : `SignauxAbonnementsTest` → `chain/SubscriptionTest` (ou `workspace/subscription/SubscriptionServiceTest` pour un cas de service) ; `SubscriptionResourceTest` → `chain/SubscriptionTest` ou `api/veille/VeilleAbonnementsPersonnelsTest` selon l'opération ; `VeilleProfilsResourceTest` → `api/veille/VeilleProfilsTest` ; à défaut de classe pertinente, « à créer » avec le nom prévu.
- **Justification** : nommer une classe existante évite les doublons ; le choix suit l'opération testée, lue dans chaque tâche.
- **Alternatives écartées** : créer les classes citées — doublons des tests existants.
- **Compromis** : un choix par ligne, relu contre le contenu de la classe.
- **ADR** : non.

## Tableau DOC-50 — passages à corriger

| Changement | Passage | Correction attendue (source) |
|---|---|---|
| `borner-imports-inventaire` | `tasks.md:9`, `:13` | classes réelles : `chain/BornesImportsTest`, `inventory/PlafondsLectureTest` (matrice `tasks.md:27-35`) |
| `borner-imports-inventaire` | `design.md:142-144` | stratégie alignée sur la matrice (classes, « passe ») |
| `borner-imports-inventaire` | `design.md:7`, `:45`, `:106` (D1) | `limiteurImports` (`api/InventoryResource.java:104`) ; renommage tranché |
| `durcir-sante-et-sauvegardes` | `design.md:73` (DC-2) | intégrité contrôlée sur le flux en clair, sans déchiffrement (D3, `design.md:153-155` ; `scripts/sauvegarder-base.sh:80-94`) |
| `durcir-sante-et-sauvegardes` | `design.md:153` | ce qui est enregistré : somme SHA-256 de l'archive chiffrée (`scripts/sauvegarder-base.sh:7-9`, `:98-100`) |
| `durcir-sante-et-sauvegardes` | `design.md:144`, `proposal.md:39` | choix fait : conteneur dédié `argos-age` (`compose.yaml:305-309`, `tasks.md:15`) |
| `durcir-sante-et-sauvegardes` | `design.md:148` | renvoi à la tâche 3.6 (proposition d'ADR) et état de cette proposition (`tasks.md:19-20`) |
| `durcir-sante-et-sauvegardes` | `design.md:190-195` | stratégie alignée sur la matrice (`tasks.md:35-47`) |
| `durcir-sante-et-sauvegardes` | `tasks.md:48` | matrice alignée sur la tâche 4.1 cochée (`tasks.md:24`) |
| `restreindre-rattachement-depots` | `tasks.md:11`, `:13`, `:14` | classes réelles : `chain/ProprietairesAdmisTest`, `chain/ForgesSansListeTest` (matrice `tasks.md:34-46`) |
| `restreindre-rattachement-depots` | `design.md:216-221` | stratégie alignée sur la matrice |
| `restreindre-rattachement-depots` | `design.md:209-210` | écarts de départ marqués traités (tâches 3.1, 3.2 cochées, `tasks.md:20-21`) |
| `restreindre-rattachement-depots` | `design.md:36`, `:56` (DC-1) | contrôle par `inventory.ControleProprietaires`, `api` sans dépendance à `scm` (`api/ProjectResource.java:33`, `inventory/ControleProprietaires.java:8-20`) |
| `securiser-publication-desktop` | `specs/notifications-poste/spec.md:7` | ADR-0047 et ADR-0048 « Accepté » (`/docs/architecture/adr/0047-adresses-du-client-desktop-resolues-a-l-execution.md`, `/docs/architecture/adr/0048-annonce-des-versions-du-client-desktop.md`, ligne 10) |
| `securiser-publication-desktop` | `proposal.md:36`, `:94`, `design.md:166`, `:224` | question tranchée : deux ADR distincts (`tasks.md:74`) |
| `securiser-publication-desktop` | `design.md:21` | renvoi à DC-1 ou DC-2 (aucun DC-3) |
| `securiser-publication-desktop` | `design.md:135`, `proposal.md:7` | releases publiées `desktop-v0.1.0` (2026-11-29) et `desktop-v0.2.1` (2026-12-07) ; `desktop-v0.2.0` sans release (publication rejetée) ; section de compatibilité alignée (`tasks.md`, tâche 6.2) |
| `securiser-publication-desktop` | `design.md:205-212` | stratégie alignée sur la matrice (`tasks.md:54-64`) |

## Risques

- Un changement de spécification (DOC-52) est modifié en parallèle par son auteur → corriger sur sa branche ou après sa fusion, après lecture de l'état courant.
- L'archivage de deux changements qui touchent `inventaire-sbom` (INV-15, INV-16, INV-17) dans la même session → archiver l'un après l'autre et relancer `openspec validate --specs` entre les deux.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés », et le tableau DOC-50.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| RS-1 | revue et commande | relecture ; `grep -n "à écrire\|à adapter\|à exécuter"` sur les `design.md` des quatre changements, comparé à leurs matrices | réalisé (tâches 1.1 à 1.4 et 2.2, `tasks.md`) |
| RS-2 | commande | pour chaque classe citée « étendue » ou « cas ajoutés » : fichier présent sous `argos-server/src/test/java` (ou « à créer ») | réalisé (tâches 1.1, 1.3 et 2.1, `tasks.md`, « Preuves » du 2026-12-08) |
| RS-3 | revue | section « Motif du maintien » présente dans chaque changement livré resté actif | réalisé (tâche 3.4 ; `grep -c "## Motif du maintien" openspec/changes/*/tasks.md`) |
| INV-17 dans la spec de référence | commande | `grep -n "INV-17" openspec/specs/inventaire-sbom/spec.md` montre l'exigence après archivage | réalisé (tâche 4.1, `tasks.md`, « Preuves » du 2026-12-07) |
| Documents valides | commande | `openspec validate <changement> --strict` pour les neuf changements ; `node scripts/verifier-docs.mjs` | réalisé (tâches 1.1 à 2.2 et 5.2, `tasks.md`) |

## Documentation durable impactée

- Documents des neuf changements cités (design, proposal, tasks, deltas).
- Après archivage : fiches `/docs/specifications/inventaire-sbom.md`, `exploitation-plateforme.md`, `activite-projets.md`, `veille-reglementaire.md`, `notifications-poste.md`, registre `/docs/specifications/README.md`.
- Aucun diagramme d'arc42 ; DC-2 de `durcir-sante-et-sauvegardes` et DC-1 de `restreindre-rattachement-depots` corrigés dans leurs `design.md` (validation Mermaid).

## Questions ouvertes

Aucune. Q-1 (proposal.md) est tranchée [DÉCISION — décision du porteur du projet, 2026-12-05] : le porteur demande l'archivage des changements soldés après les corrections (groupe 4) et accepte que restent actifs, avec leur motif écrit, ceux dont une preuve d'exploitation manque (restauration chiffrée, publication du desktop).
