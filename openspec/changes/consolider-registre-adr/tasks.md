# Tâches : consolider le registre des ADR et l'aligner sur le format Archgate

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION]. Les groupes 2 à 5 attendent la réponse du porteur du projet à Q-1 et Q-2 (proposal.md). -->

## 1. Classement et options (étape 1)

- [x] 1.1 Inventorier les 51 ADR, lire leur décision, leur statut et leurs citations — vérification : `classement-adr.md` porte une ligne par ADR
- [x] 1.2 Classer chaque ADR selon le filtre (garder, consolider, archiver, reclasser) — vérification : le décompte de `classement-adr.md` totalise 51
- [x] 1.3 Chiffrer les options de format O0, O1a, O1b, O2 — vérification : tableau comparatif de `design.md`
- [x] 1.4 Recueillir la réponse du porteur à Q-1 à Q-5 — vérification : décisions consignées dans `proposal.md`

## 2. PR 1 — Archivage et reclassement

- [ ] 2.1 Créer le dossier `archive/` du registre des ADR, y déplacer 0004, 0006, 0007, 0012, 0017, 0018, 0005, 0020, 0034, 0036, 0045, 0050 avec un bandeau (date, successeur ou emplacement) — vérification : `git ls-files` sur le dossier `archive/` liste 12 fichiers, aucun ADR supprimé
- [ ] 2.2 Faire lire `archive/` par `verifier-docs.mjs` (liens, statuts cités) et `statuts-docs.mjs`, section « Archives » de l'index et d'arc42 §9.1 — vérification : tests de `scripts/` passent, `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.3 Reporter les décisions reclassées : arc42 §8.6 et §8.11, specs `entites-suivies` et `catalogue-sujets`, règle de documentation — vérification : chaque décision reclassée est retrouvable à sa cible
- [ ] 2.4 Repointer par script les liens et les statuts cités vers les ADR déplacés — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. PR 2 — Format et consolidation

- [ ] 3.1 Attribuer les numéros des 10 ADR consolidés (`node .claude/scripts/numeros-libres.mjs`, 0043 réservé) — vérification : aucune collision dans les worktrees
- [ ] 3.2 Écrire le gabarit `gabarit/template.md`, déclarer les domaines dans `.archgate/config.json` si O2 — vérification : `archgate adr list` valide le gabarit copié
- [ ] 3.3 Écrire les 10 ADR consolidés et réécrire les 7 ADR gardés au format retenu — vérification : `archgate adr list` en liste 17, relecture du porteur
- [ ] 3.4 Archiver les 31 ADR consolidés avec bandeau « remplacé par » ; produire la table de correspondance ancien → nouveau — vérification : 31 fichiers dans `archive/`
- [ ] 3.5 Repointer par script les mentions et les liens ; adapter `verifier-docs.mjs`, `numeros-libres.mjs`, `garde-ecriture.mjs` et leurs tests au nouveau nom de fichier — vérification : `node scripts/verifier-docs.mjs`, tests des hooks et de `scripts/`

## 4. PR 3 — ADR du registre et règle Archgate

- [ ] 4.1 Écrire l'ADR du registre (R) — vérification : `archgate adr list`
- [ ] 4.2 Écrire la règle compagnon `.rules.ts` (identifiant égal au nom de fichier, numéro unique, ADR dans l'index, sections Archgate) — vérification : règle vue en échec sur une mutation de chaque contrôle, puis `archgate check` passant

## 5. PR 4 — Documentation et mémoire

- [ ] 5.1 Mettre à jour `.claude/rules/documentation.md` (section ADR), `docs/architecture/adr/README.md`, arc42 §9, `.claude/README.md` — vérification : `node scripts/verifier-docs.mjs`
- [ ] 5.2 Consigner la consigne de registre dans la mémoire de l'agent — vérification : `.claude/agent-memory/archgate-developer/MEMORY.md`

## 6. Vérifications d'intégration

- [ ] 6.1 Valider le changement — vérification : `openspec validate consolider-registre-adr --strict` réussit
- [ ] 6.2 Contrôles de chaque PR — vérification : `archgate check`, `archgate adr list`, `node scripts/verifier-docs.mjs`, `openspec validate --all --strict`, `node scripts/verifier-nommage.mjs` (après `git add`)

## Matrice de traçabilité

Aucune exigence : changement de gouvernance documentaire sans delta de spec (`skip_specs: true`).

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| Non applicable — `skip_specs: true` | Non applicable | design.md « Plan de migration » | 2.1 à 5.2 | contrôles de 6.2 | à exécuter à chaque PR |

## Workflow follow-up

- Archiver le changement uniquement sur demande explicite du porteur, après la PR 4 (openspec archive consolider-registre-adr).
- Après archivage, remplacer dans les documents les liens vers /openspec/changes/consolider-registre-adr/ par le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs.
