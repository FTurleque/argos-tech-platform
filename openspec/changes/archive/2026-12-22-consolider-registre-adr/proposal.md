# Proposition : consolider le registre des ADR et l'aligner sur le format Archgate

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Le porteur du projet juge que le registre compte trop d'ADR pour une application de cette taille et qu'il n'a pas le format Archgate des applications voisines [DÉCISION — porteur du projet, 2026-12-18, relayée par la session coordinatrice].

- Le registre compte 51 ADR actifs, aucun archivé [EXISTANT — `docs/architecture/adr/`, comptage du 2026-12-18]. Les applications voisines en comptent 5 à 9 (ai-toolkit-registry 5, jarvis 8, heimdall-ai-gateway 9, jarvis-watchtower 9) ; minos-code-intelligence en garde 49 actifs et 38 archivés, nexus 34 et 59, morpheus 86 et 90 [EXISTANT — dossiers `docs/architecture/adr/` de chaque application, lecture seule].
- Les 51 ADR portent `id: ADR-NNNN`, `domain: architecture`, `rules: false`, des sections en français (Contexte, Décision, Conséquences positives…), aucune section « Do's and Don'ts » et aucune règle ; `archgate check` passe avec 0 règle et signale `README.md` et `template.md` comme non lus [EXISTANT — `archgate check`, 2026-12-18].
- Quatre ADR sont remplacés (0004, 0006, 0017, 0018), quatre sont amendés en partie par quatre autres (0022 et 0042 par 0047 et 0048, 0024 par 0051, 0041 par 0049), deux sont des propositions que nul changement OpenSpec ne porte (0007, 0012), sept décrivent une convention de documentation, un outil ou un comportement déjà exigé par une spec (0005, 0020, 0034, 0036, 0045, 0046, 0050) [EXISTANT — `classement-adr.md`].
- minos-code-intelligence fixe le format et le cycle de vie dans son ADR GEN-0073 : identifiant par domaine, sections Archgate, un ADR amendé consolidé avec son amendement, un ADR remplacé, rejeté ou reclassé archivé avec un bandeau, une règle compagnon quand la contrainte se vérifie par lecture de fichiers [EXISTANT — `N:\workspace-dev\minos-code-intelligence\docs\architecture\adr\GEN-0073-tenir-le-registre-d-adr-au-format-archgate.md`, lecture seule].

Ce changement classe les 51 ADR, chiffre les options de format et porte le plan de migration en quatre pull requests, validé par le porteur le 2026-12-19.

## What Changes — Changements

- **Étape 1 (ce changement, documentation seule)** : le classement des 51 ADR (`classement-adr.md`), les options de format chiffrées et le plan de migration en quatre pull requests (`design.md`).
- **Étape 2 (validée le 2026-12-19)** : archivage de 13 ADR (remplacés, propositions non portées, reclassés), consolidation de 31 ADR en 10 ADR, réécriture des 7 ADR gardés, un ADR du registre avec sa règle Archgate, mise à jour de `verifier-docs.mjs`, des hooks, d'arc42 §9, de l'index et de la règle de documentation. Aucun ADR n'est supprimé : chaque ADR archivé part dans `archive/` avec un bandeau, et un ADR accepté ne change pas de décision.
- Registre cible : 18 ADR actifs, 19 tant que `barometres-emploi` n'est pas archivé.
- Aucun comportement du produit ne change : aucun code de production, aucune configuration, aucune migration de base. **BREAKING** : aucun.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — gouvernance documentaire seulement (`skip_specs: true` dans `.openspec.yaml`).

## Périmètre

### Inclus

- `/docs/architecture/adr/` (index, gabarit, ADR, futur dossier `archive/`), `/docs/architecture/arc42/09-decisions.md`, `/.archgate/config.json`.
- `/.claude/rules/documentation.md` (section ADR), `/.claude/hooks/garde-ecriture.mjs`, `/.claude/scripts/numeros-libres.mjs`, `/scripts/verifier-docs.mjs`, `/scripts/statuts-docs.mjs` et leurs tests.
- Les mentions d'ADR dans les fichiers suivis (liens et identifiants), hors `docs/project/audits/` et `openspec/changes/archive/`.

### Exclu

- Le numéro 0043, réservé à l'ADR sur l'inscription en libre-service, écrit dans le worktree `inscription-premiere-connexion.local` : il suit le format retenu quand sa branche arrive.
- `docs/project/audits/` et `openspec/changes/archive/` : datés, jamais réécrits.
- Les ADR des autres applications (lecture seule).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Porteur du projet | a tranché le périmètre du format (Q-1), la numérotation des ADR consolidés (Q-2), les reclassements (Q-3), le sort de 0007 et 0012 (Q-4) et le moment de la migration (Q-5) | [DÉCISION — 2026-12-19] |
| Session coordinatrice | transmet les questions au porteur en un lot | [EXISTANT] |
| Sessions parallèles (13 changements OpenSpec actifs) | citent des ADR dans leurs documents : la migration touche leurs fichiers | [EXISTANT — `git ls-files openspec/changes`] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| 51 ADR actifs, 0 archivé, 0 règle | [EXISTANT] | `docs/architecture/adr/`, `archgate adr list`, `archgate check` du 2026-12-18 |
| Filtre « décision entre options réelles, durable, coûteuse à inverser » | [EXISTANT] | `minos-code-intelligence/docs/architecture/adr/README.md`, section « Quand écrire un ADR » |
| Format Archgate de minos | [EXISTANT] | `minos-code-intelligence/docs/architecture/adr/GEN-0073-…` et `.archgate/config.json` (domaine `security` → `SEC`) |
| Contrôles qui tiennent déjà les décisions d'architecture | [EXISTANT] | tests ArchUnit de `argos-server/src/test/java/io/argos/architecture/`, `argos-ui/tests/architecture.test.mjs`, hooks `.claude/hooks/` |
| 1 700 mentions d'ADR dans 506 fichiers (mesure du coordinateur) ; 460 fichiers dans le comptage de ce changement | [EXISTANT] | `git ls-files`, motif `ADR-00nn`, hors audit et archive OpenSpec, hors dossier des ADR |
| ADR-0007 et ADR-0012 « restent à confirmer par une preuve du POC » | [EXISTANT] | `docs/architecture/arc42/09-decisions.md` §9.4 |
| Aucun changement OpenSpec actif ne cite ADR-0007 ni ADR-0012 | [EXISTANT] | `git grep -E "ADR-0007\|ADR-0012" -- openspec/changes` (hors archive) : aucun résultat |
| Aucune règle Archgate à écrire pour les décisions d'architecture existantes | [PROPOSITION] | `classement-adr.md`, section « Contrôles automatiques » |

## Écarts constatés

- `.claude/rules/documentation.md` exige `id: ADR-NNNN`, `domain: architecture`, `rules: false` et les sections Contexte, Critères, Options, Décision, Conséquences : le registre actuel est conforme à cette règle, qui est distincte de la convention Archgate de minos.
- `archgate check` ne vérifie rien (0 règle) : la conformité des ADR ne repose que sur `verifier-docs.mjs` (RI-1, RI-7, RI-8) et sur les tests d'architecture du serveur.
- Les arc42 §9.4 et §9.3 citent des ADR par leur numéro et leur statut ; ils sont à réécrire avec le registre.

## Impact

- **Composants** (noms de arc42 §5) : aucun composant du produit.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : la garantie portée par ADR-0016 et ADR-0035 (RLS, rôles `NOBYPASSRLS`) reste inchangée ; elle est regroupée dans un ADR sans changer de sens.
- **Exploitation et observabilité** : aucune.
- **Documentation durable à mettre à jour** : index des ADR, arc42 §9, §8.6 et §8.11 (reclassements de 0036 et 0034), spec `entites-suivies` et `catalogue-sujets` (reclassements de 0045 et 0050), `.claude/rules/documentation.md`, `.claude/README.md`.
- **ADR** : les 51 ADR existants ; un ADR du registre candidat (Q-1) ; dix ADR consolidés au statut Proposé jusqu'à l'accord du porteur.

## Conception requise

Allégée — pas de modèle de domaine ni de diagramme d'architecture : le design porte les options de format chiffrées, le plan de migration et les risques.

## Questions ouvertes

Toutes répondues ou vérifiées le 2026-12-19 ; les réponses du porteur sont définitives.

| ID | Question | Réponse | Statut |
|---|---|---|---|
| Q-1 | Périmètre du format | Format O2 : identifiants par domaine `{PRÉFIXE}-{NNNN}` (ARCH, BE, DATA, GEN, SEC), fichiers `{ID}-{slug}.md`, sections Archgate, domaines déclarés dans `.archgate/config.json`, avec l'ADR du registre (R, sur le modèle de GEN-0073 de minos-code-intelligence) et sa règle `.rules.ts` | [DÉCISION — porteur du projet, 2026-12-19] |
| Q-2 | Numérotation des dix ADR consolidés | Numéros neufs à partir de 0053, uniques dans tout le registre ; contrôle par `node .claude/scripts/numeros-libres.mjs` sur toutes les branches | [DÉCISION — porteur du projet, 2026-12-19] |
| Q-3 | Reclassements discutables | Reclasser 0034, 0036, 0045, 0050, et 0046 à l'archivage de `barometres-emploi` | [DÉCISION — porteur du projet, 2026-12-19] |
| Q-4 | ADR-0007 et ADR-0012 | Archiver au statut `Rejeté` | [DÉCISION — porteur du projet, 2026-12-19] |
| Q-5 | Moment de la migration | Immédiatement, par vagues, selon le plan en quatre PR, la PR 1 d'abord | [DÉCISION — porteur du projet, 2026-12-19] |
| Q-6 | SEC-0055 cite des tests d'isolation que les sources ne mentionnent pas : existent-ils ? | Oui : `RolesBaseTest`, `CouvertureRlsTest`, `ProprieteTablesTest`, `SubscriptionIsolationTest`, `SuiviIsolationTest` et `PreferencesIsolationTest` existent sous `argos-server/src/test/java/io/argos/` | [EXISTANT — vérifié le 2026-12-19] |
| Q-7 | GEN-0026, décision 4 (accès par VPN) : acceptée ou proposée ? | Reste `Proposé` ; GEN-0026 reste `Accepté` pour le reste | [DÉCISION — porteur du projet, 2026-12-19] |
| Q-8 | SEC-0057 : le mode d'inscription `ouverte` du code, que la décision ne prévoit pas | Seul un administrateur invite des utilisateurs, et une personne n'a qu'un compte : le mode `ouverte` n'est pas voulu ; le changement [`retirer-inscription-ouverte`](/openspec/changes/archive/2026-12-22-retirer-inscription-ouverte/proposal.md) le retire du code, et ACC-02-S5 décrit un réglage `ouverte` sans effet | [DÉCISION — porteur du projet, 2026-12-19] |
| Q-9 | DATA-0054 cite `D-16`, `D-18`, `D-19` et `Q-04` : références exactes ? | Le texte de DATA-0054 ne les cite plus ; `Q-04` désigne le scénario qualité « Ajout d'une source » d'arc42 §10 | [EXISTANT — vérifié le 2026-12-19] |
| Q-10 | GEN-0062 : la revue de licence et de titularité (décision 3 d'ADR-0025) a-t-elle eu lieu ? | Close : elle n'est due qu'avant une vente d'ARGOS, condition écrite dans GEN-0062 | [DÉCISION — porteur du projet, 2026-12-19] |
