# Tâches : compléter l'alignement de la documentation (audit du 2026-12-22)

<!--
Sprint 2 de l'audit du 2026-12-22, skip_specs: true. Aucune migration, aucun ADR.
À livrer après `aligner-documentation-audit-2026-12-14`. `.env.example` n'est ni lu ni écrit par l'assistant.
-->

## 1. Préparation

- [ ] 1.1 Vérifier que `aligner-documentation-audit-2026-12-14` est fusionné, relire au HEAD chaque ligne de « Textes cibles » et le comportement sans clé TMDB ni contact MusicBrainz — vérification : écarts avec design.md consignés sous « Preuves »
- [ ] 1.2 Remettre au porteur du projet le texte de design.md D2 et recevoir `.env.example` corrigé — couvre AUD-DOC-60 — vérification : commit du porteur sur la branche

## 2. Contrôles (test d'abord)

- [ ] 2.1 Plage des migrations (D1) : test dans `scripts/inventaires-docs.test.mjs`, puis règle et appel dans `scripts/verifier-docs.mjs` — couvre AUD-DOC-58, INV-1 — vérification : test en échec puis vert ; la règle signale l'inventaire si sa borne est périmée
- [ ] 2.2 Variable en double (D2) : test dans `scripts/verifier-configuration.test.mjs` (doublon actif, doublon commenté, variable unique), puis contrôle — couvre AUD-DOC-60, INV-2 — vérification : test en échec puis vert ; `node scripts/verifier-configuration.mjs` sans erreur après 1.2
- [ ] 2.3 Skills cités (D3) : test (skill local, déclaré, de plugin, inconnu), puis règle — couvre AUD-DOC-63, INV-3 — vérification : test en échec puis vert ; la règle signale `pr-autopilot` et `adr-author` avant 3.4
- [ ] 2.4 Statut avant l'ADR (D4) : test dans `scripts/statuts-docs.test.mjs` (statut faux, statut juste, plusieurs ADR), puis extension de RI-7 et de son en-tête — couvre AUD-DOC-67, INV-4 — vérification : test en échec puis vert ; la règle signale `02-contraintes.md:37` et `04-strategie-solution.md:62` avant 3.5
- [ ] 2.5 Citer les règles nouvelles dans `.claude/rules/documentation.md` — vérification : relecture

## 3. Textes

- [ ] 3.1 Inventaire des diagrammes, ligne D-13 — couvre AUD-DOC-58 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.2 arc42 §8.10 au statut [EXISTANT] — couvre AUD-DOC-61 — vérification : `node scripts/verifier-docs.mjs` sans erreur (RI-9)
- [ ] 3.3 HEIMDALL dans le README racine, arc42 §3.1, §6 et §7.3 — couvre AUD-DOC-62 — vérification : `git grep -c HEIMDALL` non nul pour les quatre fichiers ; diagramme validé par l'outil Mermaid ; BE-0052 cité `Proposé`
- [ ] 3.4 `.claude/README.md` : tableau « Skills du poste » — couvre AUD-DOC-63 — vérification : règle de 2.3 sans écart
- [ ] 3.5 arc42 §2 et §4 : ADR-0007 rejeté — couvre AUD-DOC-67 — vérification : règle de 2.4 sans écart

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate completer-documentation-audit-2026-12-22 --strict` réussit
- [ ] 4.2 Rejouer les contrôles — vérification : `node scripts/verifier-docs.mjs`, `node --test scripts/*.test.mjs`, `node scripts/verifier-nommage.mjs`, `node scripts/verifier-configuration.mjs` et `archgate check` sans erreur

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-58 | aucune (`skip_specs`) | D1, INV-1 | 2.1, 3.1 | `scripts/inventaires-docs.test.mjs` | à écrire |
| AUD-DOC-60 | EXP-07 (inchangée) | D2, INV-2 | 1.2, 2.2 | `scripts/verifier-configuration.test.mjs` | à écrire |
| AUD-DOC-61 | aucune | « Textes cibles » | 3.2 | relecture ; `node scripts/verifier-docs.mjs` | à faire |
| AUD-DOC-62 | aucune | « Textes cibles » | 3.3 | relecture ; outil Mermaid | à faire |
| AUD-DOC-63 | aucune | D3, INV-3 | 2.3, 3.4 | `scripts/inventaires-docs.test.mjs` | à écrire |
| AUD-DOC-67 | aucune | D4, INV-4 | 2.4, 3.5 | `scripts/statuts-docs.test.mjs` | à écrire |

## Preuves

Aucune à ce jour.

## Workflow follow-up

- Mettre à jour le statut des six constats dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive completer-documentation-audit-2026-12-22`).
