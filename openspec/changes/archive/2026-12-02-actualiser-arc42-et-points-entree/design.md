# Conception : actualiser arc42 et les points d'entrée

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — documentation et outillage de contrôle ; seules les sections utiles sont remplies.

## Contexte technique

- Le statut d'un ADR est écrit à trois endroits : la ligne `- **Statut** :` du fichier `docs/architecture/adr/NNNN-*.md`, l'index `docs/architecture/adr/README.md` (« — **Accepté** », « — Proposé »…) et la colonne Statut d'arc42 §9.1 [EXISTANT]. Aucun contrôle ne les compare ; l'audit a utilisé un script local hors dépôt (`statuts-adr.mjs`) [EXISTANT — AUD-DOC-24].
- §8.7 tient l'inventaire des migrations (tableau « Version | Fichier | … ») à la place d'ADR-0032, §8.5 celui des tâches planifiées (tableau « Identité | Module | Échéance | Défaut ») à la place d'ADR-0031 [DÉCISION — porteur du projet, 2026-11-19 ; `/docs/architecture/arc42/08-concepts-transverses.md:148`, `:242`].
- Les versions verrouillées vivent dans `argos-desktop/package-lock.json`, `e2e/package-lock.json`, `argos-server/pom.xml` (propriétés `*.version`) et `Dockerfile` (`FROM`) ; Renovate les met à jour sans toucher la documentation [EXISTANT — `renovate.json`].
- `scripts/verifier-docs.mjs` (382 lignes) recevra d'abord les règles de `corriger-references-documentaires` [PROPOSITION — ordre du sprint 6].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-DOC-01, AUD-DOC-08, AUD-DOC-24, AUD-DOC-25 et AUD-DOC-26.

## Objectifs et non-objectifs

**Objectifs :**
- Un inventaire d'arc42 (ADR, migrations, tâches planifiées) qui ne peut plus prendre de retard sur le dépôt sans faire échouer le contrôle.
- Des points d'entrée et des ADR acceptés sans phrase devenue fausse.
- Des versions citées qui ne se périment plus à chaque mise à jour Renovate.

**Non-objectifs :**
- Changer une décision d'ADR, la licence, ou le statut d'un ADR.
- Contrôler toute la prose d'arc42 contre le code.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `scripts/verifier-docs.mjs` (outillage, hors arc42 §5) | appeler les contrôles d'inventaire | grossir d'un bloc monolithique | modifié |
| module de contrôles d'inventaire importé par le script (D1) | statuts d'ADR, migrations, tâches planifiées | lire autre chose que des fichiers versionnés | nouveau (outillage) |
| `scripts/verifier-docs.test.mjs` (ou fichier de test du module) | tests des fonctions pures | dépendre de l'état réel du dépôt pour les cas négatifs | modifié |

## Modèle de domaine et invariants

Non applicable — aucun modèle. Invariants vérifiables :
- RI-1 : chaque fichier `docs/architecture/adr/NNNN-*.md` a une entrée dans `adr/README.md` et une ligne dans §9.1, et son statut (premier mot : Proposé, Accepté, Remplacé, Déprécié, Rejeté) est le même aux trois endroits.
- RI-2 : chaque fichier `argos-server/src/main/resources/db/migration/V<n>__*.sql` a une ligne `| V<n> |` en §8.7 (le tableau couvre aujourd'hui V1 à V24, V27 et V28), et aucune ligne ne désigne un fichier absent.
- RI-3 : chaque identité `@Scheduled(identity = "…")` de `argos-server/src/main/java` a une ligne en §8.5, et le nombre annoncé dans la phrase d'introduction est égal au nombre de lignes.

## Traitements et interactions

Non applicable — aucun traitement du système ; les contrôles sont des lectures de fichiers dans le processus de `verifier-docs`.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable — interface en ligne de commande inchangée (`node scripts/verifier-docs.mjs [--rendu]`).

## Persistance et intégrité

Non applicable — aucune migration ; §8.7 est complété (V25, V26) sans changement de schéma.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Non applicable.

## Gestion des erreurs et reprise

Chaque écart produit `ERREUR <fichier> <motif>` et le code 1, comme les règles existantes.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable — quelques dizaines de fichiers lus en plus.

## Compatibilité, migration et retour arrière

Les contrôles rendent bloquant un inventaire jusqu'ici déclaratif : toute migration ou tâche planifiée ajoutée par un changement futur devra être inventoriée dans le même commit (règle déjà écrite pour la table des frontières dans `ModuleBoundariesTest`). Retour arrière : `git revert`.

## Décisions, alternatives et compromis

### D1 — Contrôles d'inventaire dans un module importé par `verifier-docs`

- **Statut** : [PROPOSITION].
- **Choix** : un module `scripts/` dédié (nom à fixer à l'application, par exemple `inventaires-docs.mjs`) exporte des fonctions pures (lecture des statuts d'ADR, des lignes de §8.7 et §8.5, comparaison) ; `verifier-docs.mjs` les appelle et reporte les erreurs ; tests unitaires avec des textes construits.
- **Justification** : garde `verifier-docs.mjs` lisible (382 lignes avant ce changement et celui de `corriger-references-documentaires`) ; les fonctions pures se testent sans le dépôt réel, comme `cheminsCites` aujourd'hui.
- **Alternatives écartées** : tout ajouter dans `verifier-docs.mjs` — fichier long, responsabilités mêlées ; un script séparé lancé à part par l'intégration continue — une étape de plus à maintenir et à oublier en local.
- **Compromis** : un fichier de plus dans `scripts/`.
- **ADR** : non : décision locale.

### D2 — Sources de vérité des inventaires

- **Statut** : [PROPOSITION].
- **Choix** : statut d'ADR → fichier de l'ADR (l'index et §9.1 doivent le suivre) ; migrations → liste des fichiers de `db/migration` ; tâches planifiées → identités `@Scheduled(identity = …)` du code de production (lecture textuelle, sans compilation).
- **Justification** : le fichier versionné qui produit l'effet fait foi ; c'est le sens de la règle 5 du README des ADR et de la décision du 2026-11-19 sur §8.7.
- **Alternatives écartées** : générer §8.7 et §8.5 depuis le code — perd les colonnes rédigées (contenu, retour arrière, défaut) ; contrôler seulement le nombre de lignes — ne dit pas laquelle manque.
- **Compromis** : une identité calculée (non littérale) ne serait pas vue ; aucune à la révision du 2026-11-29 (16 littérales).
- **ADR** : non : décision locale.

### D3 — Correction de rédaction des notes d'ADR-0029 et d'ADR-0030

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- **Choix** : remplacer la phrase conditionnelle par une note datée du type « Remplacement d'ADR-0004 effectif à l'acceptation du présent ADR (2026-11-18) ; ADR-0004 porte le statut Remplacé. » (et l'équivalent pour ADR-0018 dans ADR-0030). Aucun autre passage de l'ADR n'est modifié ; la décision de fond n'est pas rouverte. Le porteur admet cette correction de rédaction comme exception à la règle d'arc42 §9.2 ; l'exception est consignée comme telle.
- **Justification** : l'action d'AUD-DOC-08 qualifie cette correction de « modification d'acceptation, pas réécriture rétroactive au sens d'arc42 §9.2 » ; la note décrivait un état futur devenu passé.
- **Alternatives écartées** : laisser la note — le corps contredit l'en-tête, écarté par le porteur (Q-1) ; rayer la phrase et ajouter une note — lourd pour une phrase de constat.
- **Compromis** : un ADR accepté est édité ; l'édition est datée et limitée à la note.
- **ADR** : non : correction de rédaction, pas de nouvelle décision.

### D4 — Versions citées : renvoi au fichier qui les fixe

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-2] — option A.
- **Choix** : retirer chaque numéro de version de la documentation (Electron, Playwright et révision de Chromium, exec-maven-plugin, image `maven`, prérequis « Maven 3.9 », et toute autre version citée relevée par la tâche 5.1) et le remplacer par un renvoi au fichier qui le fixe (« la version d'Electron verrouillée par `argos-desktop/package-lock.json` », « l'image de construction du `Dockerfile` », `pom.xml`, `renovate.json` selon le cas) ; aucune règle de contrôle des versions.
- **Justification** : aucune des versions citées n'est nécessaire à la compréhension ; un renvoi ne se périme pas à chaque mise à jour Renovate.
- **Alternatives écartées** : garder les numéros et faire contrôler leur égalité avec la version verrouillée par `verifier-docs` (option B) — écarté par le porteur (Q-2) ; chaque PR Renovate touchant une version citée échouerait jusqu'à mise à jour de la documentation.
- **Compromis** : la lecture demande d'ouvrir le fichier cité.
- **ADR** : non : décision locale de documentation.

## Risques

- Un changement préparé en parallèle fusionne une migration ou une tâche planifiée avant celui-ci → RI-2 ou RI-3 échoue au premier passage ; la ligne manquante est ajoutée dans la tâche concernée.
- `isoler-erreurs-taches-planifiees` (AUD-QUA-25) modifie §8.5 → appliquer après lui s'il fusionne d'abord, sinon rebaser.
- Une version figée réapparaît dans un README lors d'une modification future → aucun contrôle ne la relève (option A sans contrôle) ; la revue la signale.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (points d'entrée déjà corrigés hors Licence, titre d'AUD-DOC-08 dépassé, numéro V29 à recalculer, prérequis Maven, dépendance à AUD-QUA-25).

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-DOC-01 | revue | section Licence relue ; `node scripts/verifier-docs.mjs` (liens vers ADR-0025, ADR-0009, ADR-0021) | à faire |
| AUD-DOC-08 | revue | `grep -n "tant que le présent ADR" docs/architecture/adr/*.md` vide | à faire |
| AUD-DOC-24 | unitaire (script) | tests RI-1 (ADR sans ligne, statut divergent) ; `verifier-docs` vert sur le dépôt, ligne ADR-0042 comprise | à écrire |
| AUD-DOC-25 | unitaire (script) | tests RI-2 et RI-3 (fichier sans ligne, ligne sans fichier, décompte faux) ; `verifier-docs` vert après ajout de V25, V26 et correction du décompte | à écrire |
| AUD-DOC-26 | revue | `grep` des numéros retirés vide ; renvois au fichier source relus | à faire |

## Documentation durable impactée

- `README.md` (Licence) ; ADR-0029, ADR-0030 (notes, exception à arc42 §9.2 admise par le porteur, Q-1).
- `/docs/architecture/arc42/09-decisions.md` (§9.1) ; `/docs/architecture/arc42/08-concepts-transverses.md` (§8.5, §8.7, et ligne « Outils » de §8.11 si elle décrit les contrôles).
- `e2e/README.md`, `argos-server/README.md`, `/docs/deploiement/synology-et-pc.md`.
- `/docs/specifications/guide-openspec-detailed-uml.md` (contrôles et limites). Aucun diagramme ; inventaire `/docs/architecture/diagrams/README.md` inchangé.

## Questions ouvertes

Aucune : Q-1 à Q-3 tranchées par le porteur du projet le 2026-11-29 (proposal.md, « Questions ouvertes ») ; Q-1 → D3, Q-2 → D4, Q-3 : révision de la licence hors périmètre.
