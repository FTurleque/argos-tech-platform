# Tâches : compléter l'alignement de la documentation (audit du 2026-12-22)

<!--
Sprint 2 de l'audit du 2026-12-22, skip_specs: true. Aucune migration, aucun ADR.
À livrer après `aligner-documentation-audit-2026-12-14`. AUD-DOC-60 (`.env.example`) : changement `corriger-doublon-modele-configuration` [DÉCISION — porteur du projet, 2026-12-23].
-->

## 1. Préparation

- [x] 1.1 Vérifier que `aligner-documentation-audit-2026-12-14` est intégré à la branche du sprint (`docs/fury-2026-12-23-s2`, livrée par la même pull request), relire au HEAD chaque ligne de « Textes cibles » — vérification : écarts avec design.md consignés sous « Preuves »

## 2. Contrôles (test d'abord)

- [x] 2.1 Plage des migrations (D1) : test dans `scripts/inventaires-docs.test.mjs`, puis règle et appel dans `scripts/verifier-docs.mjs` — couvre AUD-DOC-58, INV-1 — vérification : test en échec puis vert ; la règle signale l'inventaire si sa borne est périmée
- [x] 2.3 Skills cités (D3) : test (skill local, déclaré, de plugin, inconnu), puis règle — couvre AUD-DOC-63, INV-3 — vérification : test en échec puis vert ; la règle signale `pr-autopilot` et `adr-author` avant 3.4
- [x] 2.4 Statut avant l'ADR (D4) : test dans `scripts/statuts-docs.test.mjs` (statut faux, statut juste, plusieurs ADR), puis extension de RI-7 et de son en-tête — couvre AUD-DOC-67, INV-4 — vérification : test en échec puis vert ; la règle signale `02-contraintes.md:37` et `04-strategie-solution.md:62` avant 3.5
- [x] 2.5 Citer les règles nouvelles dans `.claude/rules/documentation.md` — vérification : relecture

## 3. Textes

- [x] 3.1 Inventaire des diagrammes, ligne D-13 — couvre AUD-DOC-58 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 arc42 §8.10 au statut [EXISTANT] — couvre AUD-DOC-61 — vérification : `node scripts/verifier-docs.mjs` sans erreur (RI-9)
- [x] 3.3 HEIMDALL dans le README racine, arc42 §3.1, §6 et §7.3 ; nœud et flux pointillé dans le diagramme d'arc42 §3.4 et dans D-12 (ajout du pilote, 2026-12-23) — couvre AUD-DOC-62 — vérification : `git grep -c HEIMDALL` non nul pour chaque fichier ; diagrammes de §3.4, §7.3 et D-12 validés par l'outil Mermaid ; BE-0052 cité `Proposé`
- [x] 3.4 `.claude/README.md` : tableau « Skills du poste » — couvre AUD-DOC-63 — vérification : règle de 2.3 sans écart
- [x] 3.5 arc42 §2 et §4 : ADR-0007 rejeté — couvre AUD-DOC-67 — vérification : règle de 2.4 sans écart

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate completer-documentation-audit-2026-12-22 --strict` réussit
- [x] 4.2 Rejouer les contrôles — vérification : `node scripts/verifier-docs.mjs`, `node --test scripts/*.test.mjs`, `node scripts/verifier-nommage.mjs`, `node scripts/verifier-configuration.mjs` et `archgate check` sans erreur

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-58 | aucune (`skip_specs`) | D1, INV-1 | 2.1, 3.1 | `scripts/inventaires-docs.test.mjs` | fait |
| AUD-DOC-61 | aucune | « Textes cibles » | 3.2 | relecture ; `node scripts/verifier-docs.mjs` | fait |
| AUD-DOC-62 | aucune | « Textes cibles » | 3.3 | relecture ; outil Mermaid | fait |
| AUD-DOC-63 | aucune | D3, INV-3 | 2.3, 3.4 | `scripts/inventaires-docs.test.mjs` | fait |
| AUD-DOC-67 | aucune | D4, INV-4 | 2.4, 3.5 | `scripts/statuts-docs.test.mjs` | fait |

## Preuves

Relevé du 2026-12-23, branche `docs/fury-2026-12-23-s2`.

- **1.1** — `aligner-documentation-audit-2026-12-14` est archivé sur cette branche et livré par la même pull request. Écarts entre design.md et le HEAD : HEIMDALL figure déjà en §3.5 et dans D-11 ; la dernière migration est V60, que D-13 décrit déjà ; les autres emplacements sont ceux de design.md, à quelques lignes près.
- **2.1, 2.3, 2.4** — avant les règles (exports provisoires sans effet, retirés ensuite), 6 tests en échec et 61 réussis dans les deux fichiers de test ; tous réussissent après. RI-15 et RI-16 n'étaient cités sur aucune branche. Avant le groupe 3, `node scripts/verifier-docs.mjs` signale dix écarts : la plage V59 de la ligne D-13 ; `pr-autopilot` (trois fois), `adr-author` (deux fois), `adr-audit` et `arc42-architecture` ; ADR-0007 en `02-contraintes.md:37` et `04-strategie-solution.md:62`. Aucun faux positif, aucune exception ajoutée.
- **2.3** — le contrôle ne lit que la forme « skill `nom` », comme le dit le compromis de D3 ; aucune étape de skill du dépôt ne s'ouvre par un nom de skill seul.
- **3.3** — le pilote a rendu §3.4, §7.3 et D-12 (texte du commit `2bbb8404`) avec l'outil Mermaid du connecteur, sans erreur, le 2026-12-23.
- **3.4** — `adr-audit` et `arc42-architecture`, trouvés par la règle, sont présents dans `~/.claude/skills` comme les deux autres : déclarés dans le même tableau.
- **4.1, 4.2** — `openspec validate` strict réussit ; `node --test scripts/*.test.mjs` : 231 réussis ; `verifier-docs`, `verifier-nommage` et `verifier-configuration` sans erreur ; `archgate check` sort en 0 sans exécuter de règle, aucun ADR n'étant modifié.
- **Relecture de `2bbb8404`** — `verifier-changements.mjs` relance `verifier-docs` pour les migrations, `application.properties`, `CLAUDE.md` et la configuration de Claude (test en échec, puis vert dans `.claude/hooks/hooks.test.mjs`) ; un source Java seul ne le relance pas, la CI le fait. Limites de RI-7, RI-15 et RI-16 écrites en tête des scripts ; RI-15 a son message quand aucune migration n'est lisible (testé).

## Workflow follow-up

- Mettre à jour le statut des cinq constats dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive completer-documentation-audit-2026-12-22`).
