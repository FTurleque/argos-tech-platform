# Proposition : compléter l'alignement de la documentation (audit du 2026-12-22)

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Cinq constats faibles de l'[audit du 2026-12-22](/docs/project/audits/2026-12-22/findings.md) n'ont aucun changement complet : AUD-DOC-58, AUD-DOC-61, AUD-DOC-62, AUD-DOC-63 et AUD-DOC-67. Les trois autres constats documentaires (AUD-DOC-54, AUD-DOC-56, AUD-DOC-57) sont portés par le changement actif `aligner-documentation-audit-2026-12-14`, qui reste séparé [DÉCISION — porteur du projet, 2026-12-22]. Trois de ces écarts ont échappé aux contrôles automatiques : ils reviendront si seul le texte est corrigé.

## What Changes — Changements

- **Migrations (AUD-DOC-58)** : l'inventaire des diagrammes décrit la plage réelle des migrations ; `verifier-docs.mjs` échoue si sa borne haute n'est pas la dernière migration [PROPOSITION].
- **Chargement de l'IHM (AUD-DOC-61)** : arc42 §8.10 le décrit comme livré.
- **HEIMDALL (AUD-DOC-62)** : cité, facultatif et au statut [PROPOSITION], dans le README racine, arc42 §3.1, §3.4, §6 et §7.3, et D-12.
- **Skills (AUD-DOC-63)** : `.claude/README.md` dit d'où viennent `pr-autopilot` et `adr-author` et quoi faire sans eux ; un contrôle signale un skill cité mais non déclaré [DÉCISION — porteur du projet, 2026-12-22].
- **n8n (AUD-DOC-67)** : arc42 §2 et §4 donnent l'ADR-0007 comme rejeté ; le contrôle des statuts lit les tableaux dont le statut précède l'ADR [PROPOSITION].
- Aucun comportement du produit ne change. **BREAKING** : aucun.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — documentation et contrôles documentaires (`skip_specs: true`).

## Périmètre

### Inclus

- `README.md` ; `/docs/architecture/arc42/02-contraintes.md`, `03-contexte-perimetre.md` (§3.1, §3.4), `04-strategie-solution.md`, `06-vue-execution.md`, `07-vue-deploiement.md` (§7.3), `08-concepts-transverses.md` (§8.10) ; `/docs/architecture/diagrams/README.md`, `/docs/architecture/diagrams/d-12-frontieres-confiance.md` (nœud HEIMDALL).
- `.claude/README.md` ; `.claude/rules/documentation.md` (liste des contrôles).
- `scripts/inventaires-docs.mjs`, `scripts/statuts-docs.mjs`, `scripts/verifier-docs.mjs` et leurs tests.

### Exclu

- AUD-DOC-60 (`.env.example`, contrôle des variables en double) : changement `corriger-doublon-modele-configuration` [DÉCISION — porteur du projet, 2026-12-23].
- AUD-DOC-54, AUD-DOC-56, AUD-DOC-57, et HEIMDALL dans arc42 §3.5 et D-11 : `aligner-documentation-audit-2026-12-14` (tâches 3.1 à 3.5, 4.2, 4.3).
- L'acceptation de BE-0052 : `fournisseur-heimdall`, tâche 4.3.
- La copie des deux skills dans le dépôt : écartée par le porteur du projet (2026-12-22).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Contributeur, agent | sait où trouver les skills imposés par les règles | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| « migrations V1 à V59 » alors que la dernière est V60 | [EXISTANT] | `/docs/architecture/diagrams/README.md:40` ; `argos-server/src/main/resources/db/migration` |
| §8.10 « [PROPOSITION — changement `charger-vues-ihm-a-la-demande`…] » alors que les vues sont livrées | [EXISTANT] | `/docs/architecture/arc42/08-concepts-transverses.md:407` ; `argos-ui/src/router.ts` ; `argos-ui/tests/vues-a-la-demande.test.mjs` |
| HEIMDALL absent du README, d'arc42 §3.1, §6 et §7 | [EXISTANT] | `git grep HEIMDALL` ; `README.md:26` ; `03-contexte-perimetre.md:24` ; `06-vue-execution.md:98` ; `07-vue-deploiement.md:50` |
| `pr-autopilot` et `adr-author` cités, sans définition dans le dépôt | [EXISTANT] | `CLAUDE.md:41` ; `.claude/README.md:13` ; `.claude/commands/livrer.md` ; `.claude/rules/documentation.md:54` ; `.claude/skills/nouvelle-fonctionnalite/SKILL.md:19` |
| Les deux skills sont installés dans le dossier personnel du porteur (`~/.claude/skills`) | [EXISTANT] | relevé du poste, 2026-12-22 |
| ADR-0007 rejeté le 2026-12-19, donné « Proposé » par arc42 | [EXISTANT] | `/docs/project/history/adr/README.md` (« Rejetés ») ; `02-contraintes.md:37` ; `04-strategie-solution.md:62`, `:108` |

## Écarts constatés

- **Changement encore actif** : `charger-vues-ihm-a-la-demande` garde une tâche ouverte (5.4, maquettes Figma). Le code et ses tests prouvent [EXISTANT] ; le changement est cité non archivé.
- **AUD-DOC-62, §3.5 et D-11** : la condition de la tâche 3.5 d'`aligner-documentation-audit-2026-12-14` (HEIMDALL fusionné) est remplie au HEAD `bdbecf2b`.

## Impact

- **Composants**, **contrats d'interface**, **données** : aucun.
- **Sécurité, confidentialité, droits** : la vue de contexte et le déploiement montrent une interface sortante qui porte un jeton.
- **Exploitation et observabilité** : aucun.
- **Documentation durable à mettre à jour** : celle du périmètre.
- **ADR** : BE-0052 reste `Proposé` ; aucun nouvel ADR.
- **Dépendances entre changements** : après `aligner-documentation-audit-2026-12-14`, qui modifie les mêmes scripts (RI-7, nouvelle règle RI) et les mêmes pages (README, arc42 §3).

## Conception requise

allégée — textes et trois contrôles documentaires.

## Questions ouvertes

Aucune.
