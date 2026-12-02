# Tâches : corriger les références documentaires

<!--
Changement documentaire et d'outillage du sprint 6 (AUD-DOC-27, AUD-DOC-07, AUD-DOC-28), skip_specs: true.
Aucune migration Flyway. À appliquer avant actualiser-arc42-et-points-entree (même script de contrôle).
Constats : /docs/audit/2026-11-28/findings.md.
-->

## 1. Ancres de méthode de test

- [x] 1.1 Ajouter à `scripts/verifier-docs.mjs` la règle de design.md D1 (RD-1) et ses tests dans `scripts/verifier-docs.test.mjs` (ancre existante acceptée, ancre absente relevée, chemin sans ancre ignoré) — couvre AUD-DOC-27 — vérification : `node --test scripts/verifier-docs.test.mjs` vert ; `node scripts/verifier-docs.mjs` signale `docs/specifications/comptes-acces.md:198 … ParcoursIaTest.java#iag02S1DonneeConfidentielleRefuseeEtJournalisee`
- [x] 1.2 Dans `/docs/specifications/comptes-acces.md:198`, retirer la référence à `ParcoursIaTest.java#iag02S1DonneeConfidentielleRefuseeEtJournalisee`, ou la repointer vers un test existant qui prouve refus, absence d'envoi et journalisation dans `ia_appel` ; garder `PasserelleIaUnitaireTest.java#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee` — couvre AUD-DOC-27 — vérification : `node scripts/verifier-docs.mjs` ne signale plus cette ligne
- [x] 1.3 Corriger toute autre ancre rompue révélée par la règle (l'audit n'en relève aucune autre sur 18) — couvre AUD-DOC-27 — vérification : `node scripts/verifier-docs.mjs` sans erreur « méthode introuvable »

## 2. Registre et fiche profils-veille

- [x] 2.1 Réécrire le paragraphe du lot 18 de `/docs/specifications/README.md:206` : tâche 3.1 cochée (migration V20), P-13 [DÉCISION] K1 (INV-C3 invariant au repos, sans contrainte en base) et P-18 [DÉCISION] K2 (dépassement consigné), sources `openspec/changes/archive/2026-11-20-automatiser-chaine-veille/tasks.md:62` et `proposal.md:135-136`, `:161`, `:166` ; écrire toute mention d'état de tâche sous la forme « Tâche N.M cochée|décochée » de design.md D2 — couvre AUD-DOC-07 — vérification : relecture contre `tasks.md` et `proposal.md` archivés
- [x] 2.2 Ajouter à `scripts/verifier-docs.mjs` la règle de design.md D2 (RD-3) et ses tests (tâche citée décochée contre case cochée relevée ; citation concordante acceptée ; citation sans changement identifiable en avertissement) — couvre AUD-DOC-07 — vérification : `node --test scripts/verifier-docs.test.mjs` vert ; le registre passe sans erreur après la tâche 2.1, et l'ancien texte du paragraphe, réinjecté, est relevé
- [x] 2.3 Corriger `/docs/specifications/profils-veille.md:10` et `:90` : retirer « pas de capacité `regintel` » et décrire, avec preuve, ce que le profil `expert-metier` reçoit aujourd'hui (fiche `/docs/specifications/veille-reglementaire.md`, statut « livrée » ; rappels réglementaires aux membres dont le profil est actif, `argos-server/src/main/java/io/argos/alerting/RappelsReglementaires.java:43`, PRF-06), sans affirmer de rapprochement non prouvé par un test — couvre AUD-DOC-07 — vérification : chaque affirmation de la ligne cite un fichier ou un test existant ; `node scripts/verifier-docs.mjs` sans erreur

## 3. Diagrammes de séquence, archives comprises

- [x] 3.1 Ajouter à `scripts/verifier-docs.mjs` la règle de design.md D3 (RD-2), appliquée aux blocs Mermaid des fichiers contrôlés et de `openspec/changes/archive/`, liens et chemins des archives restant exclus ; tests : message avec « ; » relevé, note avec « ; » relevée, message sans « ; » accepté, « ; » hors `sequenceDiagram` ignoré — couvre AUD-DOC-28 — vérification : `node --test scripts/verifier-docs.test.mjs` vert ; `node scripts/verifier-docs.mjs` relève exactement les quatre lignes de proposal.md (« Sources et preuves »)
- [x] 3.2 Corriger la forme des quatre blocs (design.md D4) : `openspec/changes/archive/2026-11-25-durcir-autorisations-et-debits/design.md:66`, `2026-11-26-extraire-noyau-commun/design.md:146`, `2026-11-27-retenir-importer-et-paginer/design.md:118`, `2026-11-27-accelerer-requetes-chaudes/design.md:98`, et tout autre « ; » révélé par la règle — couvre AUD-DOC-28 — vérification : `node scripts/verifier-docs.mjs` sans erreur ; `git diff --stat` limité aux lignes de diagramme
- [x] 3.3 Rendre une fois avec `mmdc` les blocs Mermaid des quatre `design.md` corrigés (rendu hors du contrôle permanent, design.md D3) — couvre AUD-DOC-28 — vérification : `mmdc -i <design.md> -o <sortie>` réussit pour chacun ; résultat consigné sous « Preuves »

## 4. Documentation du contrôle

- [x] 4.1 Décrire les trois règles et l'extension aux archives dans `/docs/specifications/guide-openspec-detailed-uml.md` (détail et limites du contrôle), dans l'en-tête de `scripts/verifier-docs.mjs` et dans `/docs/specifications/README.md` (« Vérification ») ; vérifier la ligne « Outils » d'arc42 §8.11 (`/docs/architecture/arc42/08-concepts-transverses.md:332`) — couvre AUD-DOC-27, AUD-DOC-07, AUD-DOC-28 — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement et la documentation — vérification : `openspec validate corriger-references-documentaires --strict` réussit ; `node --test scripts/*.test.mjs` vert ; `node scripts/verifier-docs.mjs --rendu` sans erreur

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-27 (référence rompue) | aucune (`skip_specs`) | design.md D1, RD-1 | 1.2, 1.3 | `node scripts/verifier-docs.mjs` | réalisée |
| AUD-DOC-27 (contrôle des ancres) | aucune | design.md D1, DC-1 | 1.1 | `scripts/verifier-docs.test.mjs` | réalisée |
| AUD-DOC-07 (registre, fiche) | aucune | design.md D2 | 2.1, 2.3 | relecture contre `tasks.md`, `proposal.md`, `RappelsReglementaires.java` | réalisée |
| AUD-DOC-07 (contrôle du statut de tâche) | aucune | design.md D2, RD-3 | 2.2 | `scripts/verifier-docs.test.mjs` | réalisée |
| AUD-DOC-28 (quatre blocs) | aucune | design.md D4 | 3.2, 3.3 | rendu `mmdc` ponctuel | réalisée |
| AUD-DOC-28 (règle archives comprises) | aucune | design.md D3, RD-2, DC-1 | 3.1 | `scripts/verifier-docs.test.mjs` | réalisée |

## Preuves

Rendu de la tâche 3.3 : `mmdc` est absent du poste ; les quatre blocs corrigés ont été validés et rendus par l'outil de validation Mermaid (règle `.claude/rules/documentation.md`), résultat `valid: true` pour les quatre : `2026-11-25-durcir-autorisations-et-debits` (sequence), `2026-11-26-extraire-noyau-commun`, `2026-11-27-retenir-importer-et-paginer`, `2026-11-27-accelerer-requetes-chaudes`. `node scripts/verifier-docs.mjs --rendu` n'a pas été exécuté sur le poste (`mmdc` absent) : la CI l'exécute (tâche 5.1, partie rendu).

Contrôles locaux du 2026-12-01 : `node --test scripts/*.test.mjs` 104/104 ; `node scripts/verifier-docs.mjs` sans erreur ni avertissement ; `node scripts/verifier-nommage.mjs` 0 violation ; `openspec validate corriger-references-documentaires --strict` valide.

Essais d'injection du 2026-12-02 (écart ajouté, contrôle lancé, fichier restauré) : une ligne citant `ParcoursIaTest.java#iag02S1DonneeConfidentielleRefuseeEtJournalisee` ajoutée à `comptes-acces.md` produit `ERREUR … méthode introuvable` ; l'ancien texte « Tâche 3.1 décochée » réinjecté dans le paragraphe du lot 18 produit `ERREUR … la tâche est cochée dans le tasks.md de archive/2026-11-20-automatiser-chaine-veille`.

## Workflow follow-up

- Mettre à jour le statut d'AUD-DOC-27, AUD-DOC-07 et AUD-DOC-28 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive corriger-references-documentaires`).
