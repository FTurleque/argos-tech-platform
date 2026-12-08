# Proposition : solder les changements actifs livrés et corriger leurs documents

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Quatre changements OpenSpec dont le code est sur `main` sont livrés : `borner-imports-inventaire` et `restreindre-rattachement-depots` sont archivés (2026-12-07), `durcir-sante-et-sauvegardes` et `securiser-publication-desktop` restent actifs avec leur motif écrit. L'audit relève que leurs documents décrivent un état antérieur à leur livraison et que les changements de spécification ouverts répètent le même défaut [EXISTANT — `/docs/audit/2026-12-05/README.md`, constats AUD-DEP-33, AUD-DOC-50 et AUD-DOC-52].

- `borner-imports-inventaire`, `durcir-sante-et-sauvegardes`, `restreindre-rattachement-depots` et `securiser-publication-desktop` sont actifs avec six tâches non cochées, sans écrit qui justifie leur maintien ; la spec de référence `inventaire-sbom` cite INV-17, que seul le delta non archivé de `borner-imports-inventaire` contient (AUD-DEP-33).
- Leurs documents gardent 18 passages faux : stratégies de vérification « à écrire » contre des matrices « passe », tests annoncés dans des classes qui ne les portent pas, propositions tranchées présentées comme ouvertes, statut d'ADR « Proposé » périmé, diagrammes contraires au code ; l'archivage les reporterait dans les specs principales (AUD-DOC-50).
- Les changements de spécification `suivre-des-sujets`, `suivre-des-entites-cinema`, `suivre-des-entites-musique` et `barometres-emploi` citent des classes de test « étendues » qui n'existent pas ; `enrichir-ma-veille` garde « à écrire » pour PRF-11 alors que sa matrice consigne la preuve (AUD-DOC-52).

Ordre du sprint 4 : AUD-DOC-50 avant AUD-DEP-33, lui-même après AUD-DEP-37 (publication de `desktop-v0.2.0`) [EXISTANT — `/docs/audit/2026-12-05/sprints.md`, « Sprint 4 » ; `plan-action.md:39`].

## What Changes — Changements

- Corriger les documents des quatre changements livrés (design, proposal, tasks, deltas de spécification) selon le code et leurs propres matrices, passage par passage (design.md, tableau DOC-50) [PROPOSITION — action d'AUD-DOC-50].
- Corriger dans les cinq changements de spécification les classes de test citées : nommer la classe existante à étendre (`api/veille/VeilleProfilsTest`, `api/veille/VeilleAbonnementsPersonnelsTest`, `chain/SubscriptionTest`) ou écrire « à créer » ; aligner la ligne PRF-11 de la stratégie de vérification d'`enrichir-ma-veille` sur sa matrice [PROPOSITION — action d'AUD-DOC-52].
- Pour chacun des quatre changements livrés : exécuter et consigner les tâches restantes qui peuvent l'être, ou écrire dans son `tasks.md` pourquoi il reste actif (tâche, preuve attendue, constat qui la porte) [PROPOSITION — action d'AUD-DEP-33].
- Sur demande explicite du porteur seulement, archiver les changements soldés, `borner-imports-inventaire` en premier (INV-17 entre alors dans la spec de référence), puis repointer les fiches et basculer leurs statuts selon les preuves [EXIGENCE — `openspec/config.yaml`, `operations.archive.guidance` ; `.claude/rules/documentation.md`]. Le porteur demande cet archivage après les corrections (groupe 4), et accepte que restent actifs, avec leur motif écrit, les changements dont une preuve d'exploitation manque (restauration chiffrée, publication du desktop) [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].
- Aucun comportement du système ne change (**BREAKING** : aucun) ; aucune migration.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — documentation des changements et archivage (`skip_specs: true` dans `.openspec.yaml`). Les deltas des changements archivés entrent dans les specs principales par leur propre archivage, pas par ce changement.

## Périmètre

### Inclus

- `openspec/changes/durcir-sante-et-sauvegardes/` et `securiser-publication-desktop/`, et les dossiers archivés `openspec/changes/archive/2026-12-07-borner-imports-inventaire/` et `openspec/changes/archive/2026-12-07-restreindre-rattachement-depots/` (tous les documents).
- `openspec/changes/suivre-des-sujets/`, `suivre-des-entites-cinema/`, `suivre-des-entites-musique/`, `barometres-emploi/`, `enrichir-ma-veille/` (`design.md`, `tasks.md` seulement).
- Après archivage sur demande : fiches liées (`inventaire-sbom`, `exploitation-plateforme`, `activite-projets`, `veille-reglementaire`, `notifications-poste`), `/docs/specifications/README.md`.

### Exclu

- La publication de `desktop-v0.2.0` et l'essai R-8 (AUD-DEP-37) : changement `fiabiliser-empaquetage-desktop` ; ce changement n'en consigne que la conséquence pour `securiser-publication-desktop`.
- L'exercice de restauration chiffrée (tâche 3.4 de `durcir-sante-et-sauvegardes`) : exercice d'exploitation sur la pile du porteur (AUD-TST-34), non exécutable par un agent ; consigné comme motif de maintien s'il n'est pas fait.
- Les passages faux des fiches et d'arc42 hors des changements actifs.
- Toute modification d'une exigence d'un changement pour la rendre conforme au code : l'écart est consigné (`openspec/config.yaml`, `operations.apply.guidance`).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Développeur, agent de codage | corrige les documents, exécute les contrôles restants, prépare l'archivage | [PROPOSITION] |
| Porteur du projet | a demandé l'archivage des changements soldés après les corrections et le maintien motivé des autres ; exécute la restauration chiffrée et approuve la publication du desktop | [DÉCISION — décision du porteur du projet, 2026-12-05] — archivage sur demande explicite, donnée pour le groupe 4 |
| Relecteur | lit un état documenté conforme au code livré | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Tâches non cochées des quatre changements | [EXISTANT] | `archive/2026-12-07-borner-imports-inventaire/tasks.md:21` (4.2) ; `durcir-sante-et-sauvegardes/tasks.md:18` (3.4), `:29` (5.2) ; `archive/2026-12-07-restreindre-rattachement-depots/tasks.md:28` (4.2) ; `securiser-publication-desktop/tasks.md:34` (4.3), `:48` (6.2) |
| INV-18 cite INV-17, absente de la spec de référence | [EXISTANT] | `openspec/specs/inventaire-sbom/spec.md:324-325` ; INV-17 définie dans `openspec/changes/archive/2026-12-07-borner-imports-inventaire/specs/inventaire-sbom/spec.md:30` |
| Tests annoncés dans des classes qui ne les portent pas | [EXISTANT] | `archive/2026-12-07-borner-imports-inventaire/tasks.md:9`, `:13`, `design.md:142-144` contre `api/inventaire/ImportManuelTest.java` (aucune occurrence d'INV-16, d'INV-17, de plafond ni de débit) et `chain/BornesImportsTest`, `inventory/PlafondsLectureTest` ; `archive/2026-12-07-restreindre-rattachement-depots/tasks.md:11-14`, `design.md:216-221` contre `chain/ProprietairesAdmisTest`, `chain/ForgesSansListeTest` (matrice `tasks.md:34-46`) |
| Stratégies de vérification « à écrire » contre des matrices « passe » | [EXISTANT] | `archive/2026-12-07-borner-imports-inventaire/design.md:142-144` ; `durcir-sante-et-sauvegardes/design.md:190-195` ; `archive/2026-12-07-restreindre-rattachement-depots/design.md:216-221` ; `securiser-publication-desktop/design.md:205-212` |
| Champ renommé, texte non suivi | [EXISTANT] | `archive/2026-12-07-borner-imports-inventaire/design.md:7`, `:45`, `:106` (`limiteurRelance`) contre `argos-server/src/main/java/io/argos/api/InventoryResource.java:104` (`limiteurImports`) |
| Statut d'ADR périmé dans un delta | [EXISTANT] | `securiser-publication-desktop/specs/notifications-poste/spec.md:7` (« ADR au statut Proposé ») contre ADR-0047 et ADR-0048 (Accepté) |
| Étiquettes du desktop existantes | [EXISTANT] | `git tag -l "desktop-v*"` : `desktop-v0.1.0`, `desktop-v0.2.0` ; contre `securiser-publication-desktop/proposal.md:7` (« Aucune n'existe à ce jour ») et `design.md:135` |
| Renvoi à un diagramme absent | [EXISTANT] | `securiser-publication-desktop/design.md:21` (DC-3) ; seuls DC-1 et DC-2 existent |
| Classes de test inexistantes citées « étendues » | [EXISTANT] | `SignauxAbonnementsTest`, `SubscriptionResourceTest`, `VeilleProfilsResourceTest` : aucun fichier sous `argos-server/src/test` ; cités dans `suivre-des-sujets/design.md:290-294`, `tasks.md:19-22`, `:38`, `:80-90` ; `suivre-des-entites-cinema/design.md:254`, `:263-264`, `tasks.md:10-11`, `:22`, `:55`, `:63-64` ; `suivre-des-entites-musique/design.md:179`, `tasks.md:22`, `:36` ; `barometres-emploi/design.md:188`, `:192`, `:196-197`, `tasks.md:16`, `:24`, `:26`, `:37`, `:41`, `:45-46` |
| PRF-11 « à écrire » contre une preuve consignée | [EXISTANT] | `enrichir-ma-veille/design.md:170` contre `tasks.md:7-10` (1.1 à 1.4 cochées) ; `api/veille/VeilleFaitsTest`, `FaitsSourceTest`, `ExtraitSourceTest` présents |
| Archivage sur demande explicite | [EXIGENCE] | `openspec/config.yaml` (`operations.archive.guidance`) ; `.claude/rules/documentation.md` |
| Archivage des changements soldés après les corrections (groupe 4) ; maintien motivé de ceux dont une preuve d'exploitation manque | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-1) |

## Écarts constatés

- **Preuves revérifiées au HEAD 8ec6271** : les 18 passages d'AUD-DOC-50 et ceux d'AUD-DOC-52 tiennent. Lignes à compléter : `suivre-des-sujets/design.md` cite aussi les classes aux lignes `:293-294` et `tasks.md:19`, `:81-85` (l'audit cite `:290-291`, `:20`, `:22`, `:38`, `:80-90`).
- **Titre d'AUD-DEP-33** : la preuve d'origine nomme `completer-configuration-conteneurs` et `durcir-conteneurs-de-service`, archivés depuis ; la vérification du 05/12 vise les quatre changements ci-dessus (six tâches non cochées), ce que ce changement retient.
- **Classe `chain/ProprietairesAdmisTest`** : l'audit la cite comme lieu des preuves ; une seconde classe homonyme existe sous `scm/` (`argos-server/src/test/java/io/argos/scm/ProprietairesAdmisTest.java`), citée par la matrice pour les cas unitaires. Les deux sont réelles.
- **Tâche 4.1 de `durcir-sante-et-sauvegardes`** : cochée avec « `docker build .` réussi le 2026-11-29 » (`tasks.md:24`) alors que la matrice du même fichier dit « à exécuter » (`tasks.md:48`) et la table de vérification du design aussi (`design.md:195`).

## Impact

- **Composants** (arc42 §5) : aucun composant du système.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : aucune.
- **Exploitation et observabilité** : aucune ; la restauration chiffrée reste une preuve d'exploitation à apporter par le porteur.
- **Documentation durable à mettre à jour** : documents des neuf changements cités ; après archivage, fiches liées et registre `/docs/specifications/README.md` (liens, statuts).
- **ADR** : ADR-0047 et ADR-0048 (Accepté) cités correctement ; aucun nouvel ADR.
- **Dépendances entre changements** : `fiabiliser-empaquetage-desktop` (AUD-DEP-37) conditionne la tâche 6.2 de `securiser-publication-desktop` ; `garantir-correlation-signaux` et les autres changements du sprint 2 ne touchent pas ces documents. Les changements de spécification corrigés restent actifs (non livrés).

## Conception requise

allégée — correction documentaire et procédure d'archivage ; la conception liste les passages et fixe l'ordre.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Le porteur demande-t-il l'archivage des changements soldés après les corrections (groupe 4), et accepte-t-il de garder actifs, avec leur motif écrit, ceux dont une preuve d'exploitation manque (restauration chiffrée, publication du desktop) ? [DÉCISION — décision du porteur du projet, 2026-12-05] : oui aux deux. | tranchée | — |
