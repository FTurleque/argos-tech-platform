# Proposition : aligner la documentation sur PostgreSQL, le registre des spécifications et l'outillage d'assistant

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Trois constats du sprint 5 de l'audit du 2026-11-30 n'ont aucun changement OpenSpec : AUD-DOC-30, AUD-DOC-31 et AUD-DOC-32 [EXISTANT — `/docs/audit/2026-11-30/sprints.md`, « Sprint 5 — Documentation alignée »]. Les sept autres sont portés par `corriger-references-documentaires` et `actualiser-arc42-et-points-entree`.

- **AUD-DOC-30 (PostgreSQL).** L'audit relevait onze passages de la documentation à PostgreSQL 18 après le passage de l'image en 19, et un guide sans mise en garde sur la montée de version majeure [EXISTANT — `/docs/audit/2026-11-30/findings.md`, AUD-DOC-30]. Le changement `encadrer-montee-majeure-postgres` (fusionné par #98) a ramené `compose.yaml`, `e2e/compose.yaml` et les Dev Services à `postgres:18`, écrit la procédure de montée dans le guide et la garde de démarrage ; les mentions de la version 18 sont donc exactes [EXISTANT — `compose.yaml:41`, `e2e/compose.yaml:15`, `/docs/deploiement/synology-et-pc.md:299`, `:354-356`]. Reste l'action de contrôle de l'audit : aucun contrôle documentaire ne compare le tag `postgres:<n>` cité par la documentation à celui de `compose.yaml` [EXISTANT — `scripts/verifier-docs.mjs`].
- **AUD-DOC-31 (registre).** Le bilan du registre des spécifications est daté du 2026-11-27 : « Changements actifs : 2 » contre 20 dossiers actifs, et les lignes des capacités ignorent les changements actifs que leurs fiches citent [EXISTANT — `/docs/specifications/README.md:104-112`, `ls openspec/changes`].
- **AUD-DOC-32 (outillage d'assistant).** `.claude/settings.json` active trois plugins de deux catalogues externes et accorde des permissions ; `.claude/README.md` décrit les commandes, skills, agents, règles et hooks mais pas ces plugins, ces catalogues ni ces permissions ; le README racine ne mentionne pas l'outillage ; le dossier de rapports du superviseur (`docs/rapport-supervisor`) n'est ignoré que par un `.gitignore` local au dossier, absent d'un dépôt cloné [EXISTANT — `.claude/settings.json:3-20`, `:75-91`, `.claude/README.md`, `git ls-files docs/rapport-supervisor` vide].

Le critère de sortie du sprint demande : version de PostgreSQL et procédure de montée identiques au compose ; registre conforme aux changements actifs ; outillage `.claude/` expliqué et son dossier de rapports ignoré ou documenté [EXIGENCE — `/docs/audit/2026-11-30/sprints.md`, « Sprint 5 », critère de sortie].

## What Changes — Changements

- **Tag PostgreSQL cité** : `scripts/verifier-docs.mjs` refuse un `postgres:<n>` cité par le README racine ou par `/docs/` (audits datés et changements OpenSpec exclus, qui racontent l'historique) dont `<n>` diffère du tag de `compose.yaml` [PROPOSITION — action d'AUD-DOC-30 ; design.md, D1]. Les passages « PostgreSQL 18 » en prose ne sont pas contrôlés.
- **Registre** : bilan daté du jour, nombre et liste des changements actifs, archivés et des specs de référence recalculés, changements actifs ajoutés à la ligne de leur capacité ; `scripts/verifier-docs.mjs` refuse un registre en retard : changement actif qui porte un delta de spec absent de la ligne de sa capacité, nombre de changements actifs, archivés ou de specs de référence différent du dépôt [PROPOSITION — action d'AUD-DOC-31 ; design.md, D2].
- **Outillage d'assistant** : section « Outillage d'assistant » du README racine (renvoi, caractère facultatif) ; plugins, catalogues, permissions, configuration du superviseur et consigne `rtk` de `CLAUDE.md` décrits dans `.claude/README.md` ; `docs/rapport-supervisor` ajouté au `.gitignore` racine [PROPOSITION — action d'AUD-DOC-32 ; design.md, D3, D4].
- Aucun comportement du système ne change (**BREAKING** : aucun). Aucune migration Flyway.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — documentation et outillage de contrôle documentaire, sans comportement contractuel (`skip_specs: true` dans `.openspec.yaml`).

## Périmètre

### Inclus

- `scripts/verifier-docs.mjs`, `scripts/inventaires-docs.mjs` et leurs tests : contrôle du tag PostgreSQL cité et du registre.
- `/docs/specifications/README.md` (bilan, lignes des capacités).
- `README.md` (section « Outillage d'assistant »), `.claude/README.md`, `.gitignore`.
- `/docs/specifications/guide-openspec-detailed-uml.md`, description des contrôles.

### Exclu

- La procédure de montée de version majeure et son exercice R-6c (`/docs/deploiement/recette-poste.md`) : changement `encadrer-montee-majeure-postgres`, tâche 3.2 [EXISTANT — `openspec/changes/archive/2026-12-02-encadrer-montee-majeure-postgres/tasks.md`].
- Les passages « PostgreSQL 18 » en prose et `e2e/NOTICE` : exacts, non contrôlés (le contrôle porte sur les tags d'image).
- Le contenu de `CLAUDE.md` : décrit, non modifié (design.md, D4).
- L'archivage des changements actifs : sur demande explicite.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Développeur, agent de codage | lit le registre et l'outillage, écrit les règles | [PROPOSITION] |
| Exploitant | suit un guide dont la version de PostgreSQL est celle qui tourne | [EXISTANT] — `/docs/deploiement/synology-et-pc.md` |
| Intégration continue | exécute `node scripts/verifier-docs.mjs --rendu` et `node --test scripts/*.test.mjs` | [EXISTANT] — `.github/workflows/integration-continue.yml` |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Image `postgres:18` dans `compose.yaml` et `e2e/compose.yaml` | [EXISTANT] | `compose.yaml:41`, `e2e/compose.yaml:15` |
| Procédure de montée majeure et garde de démarrage | [EXISTANT] | `/docs/deploiement/synology-et-pc.md:299`, `:354-356` ; `deploiement/postgres/verifier-version-donnees.sh` |
| Mentions de la version 18 de la documentation | [EXISTANT] | `git grep -n "postgres:1[0-9]"` hors audits et archives : trois fichiers, tous à `18` |
| Registre figé au 2026-11-27, « Changements actifs : 2 » | [EXISTANT] | `/docs/specifications/README.md:104`, `:111` ; 20 dossiers dans `openspec/changes` hors archive |
| Plugins et catalogues de `.claude/settings.json` | [EXISTANT] | `.claude/settings.json:3-20` |
| Les plugins ne sont pas appelés par la CI | [EXISTANT] | recherche de `archgate`, `supervisor` et `openspec` dans `.github/workflows/*.yml` : aucune occurrence |
| Rapports du superviseur dans `docs/rapport-supervisor` | [EXISTANT] | `.claude/supervisor.config.json` (`log_subdir`) ; `.gitignore` du dossier de rapports, non versionné |
| Consigne `rtk` de `CLAUDE.md` | [EXISTANT] | `CLAUDE.md:1-9` (condense la sortie des commandes, `rtk proxy <cmd>` pour la sortie brute) |

## Écarts constatés

- **AUD-DOC-30 déjà corrigé quant au fond** : l'audit proposait « revenir à `postgres:18` » ou « garder 19 et écrire la procédure » ; `encadrer-montee-majeure-postgres` a retenu 18 et écrit la procédure. Les onze passages sont exacts ; seul le contrôle reste à faire.
- **AUD-DOC-32 partiellement corrigé** : `.claude/README.md` (PR #106) décrit commandes, skills, agents, règles et hooks ; il manque les plugins, catalogues, permissions, la configuration du superviseur, la consigne `rtk` et le renvoi depuis le README racine. Le `CLAUDE.md` que l'audit disait réduit à des consignes `rtk` décrit maintenant le projet (commandes, règles, méthode).
- **Nombres du registre** : 20 changements actifs, 35 archivés, 19 specs de référence, 172 exigences (`openspec list --specs`) au 2026-12-02, contre 2, 32, 19 et 165 dans le registre.

## Impact

- **Composants** (arc42 §5) : aucun composant du système ; outillage de contrôle documentaire.
- **Contrats d'interface** : aucun. **Données** : aucune. **Sécurité** : aucune.
- **Exploitation** : l'étape `verifier-docs` de l'intégration continue échoue sur deux nouvelles classes d'écart (tag PostgreSQL, registre).
- **Documentation durable à mettre à jour** : `/docs/specifications/README.md`, `/docs/specifications/guide-openspec-detailed-uml.md`, `README.md`, `.claude/README.md`.
- **ADR** : aucun nouvel ADR ; ADR-0034 (version majeure de PostgreSQL épinglée) inchangé.
- **Dépendances entre changements** : appliqué après `corriger-references-documentaires` et `actualiser-arc42-et-points-entree` (même script de contrôle).

## Conception requise

allégée — outillage documentaire local ; la conception fixe la forme des deux règles et le contenu des textes.

## Questions ouvertes

Aucune question bloquante. La consigne `rtk` de `CLAUDE.md` est décrite et non retirée : retirer une consigne d'outil du poste du porteur est une décision qui lui revient, hors de ce changement.
