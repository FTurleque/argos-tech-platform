# Tâches : aligner la documentation sur PostgreSQL, le registre des spécifications et l'outillage d'assistant

<!--
Changement documentaire et d'outillage du sprint 5 de l'audit du 2026-11-30 (AUD-DOC-30, AUD-DOC-31, AUD-DOC-32), skip_specs: true.
Aucune migration Flyway. À appliquer après actualiser-arc42-et-points-entree (même module de contrôles).
Constats : /docs/audit/2026-11-30/findings.md.
-->

## 1. Tag PostgreSQL cité

- [x] 1.1 Écrire dans `scripts/inventaires-docs.mjs` la fonction pure RI-4 (tags `postgres:<n>` d'un texte, écarts contre la version de `compose.yaml`) et ses tests, l'appeler depuis `scripts/verifier-docs.mjs` pour le README racine et les fichiers de `/docs/` hors `/docs/audit/` — couvre AUD-DOC-30 — vérification : tests verts ; `node scripts/verifier-docs.mjs` sans erreur ; en erreur si un `postgres:19` est ajouté au guide de déploiement
- [x] 1.2 Relire les passages de la documentation qui citent la version de PostgreSQL (README, guide de déploiement, ADR-0032 et ADR-0035, diagramme D-11, fiche `exploitation-plateforme`) : tous à `18`, procédure de montée du guide présente avant « Mettre à jour » — couvre AUD-DOC-30 — vérification : `git grep -n "postgres:1[0-9]\|PostgreSQL 1[0-9]"` hors audits et archives : aucune mention différente de `compose.yaml`

## 2. Registre des spécifications

- [x] 2.1 Écrire dans `scripts/inventaires-docs.mjs` les fonctions pures RI-5 et RI-6 (`ecartsRegistre`) et leurs tests, les appeler depuis `scripts/verifier-docs.mjs` avec les changements actifs et leurs capacités, les changements archivés et les specs de référence lus dans `openspec/` — couvre AUD-DOC-31 — vérification : tests verts ; en erreur avant la mise à jour du registre, sans erreur après
- [x] 2.2 Mettre à jour `/docs/specifications/README.md` : date du bilan, tableau « Inventaire OpenSpec » (specs, changements actifs avec leurs capacités, changements archivés, nombre d'exigences d'`openspec list --specs`), changements actifs ajoutés à la ligne de leur capacité — couvre AUD-DOC-31 — vérification : `node scripts/verifier-docs.mjs` sans erreur ; en erreur si le nom d'un changement actif est retiré d'une ligne ; décompte d'exigences égal à `openspec list --specs`

## 3. Outillage d'assistant

- [x] 3.1 Ajouter à `README.md` (section Développement) un paragraphe « Outillage d'assistant » : renvoi à `.claude/README.md`, outillage facultatif — couvre AUD-DOC-32 — vérification : lien valide ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 Ajouter à `.claude/README.md` la section « Plugins, catalogues et permissions » (catalogues et plugins de `.claude/settings.json`, permissions accordées et refusées, `supervisor.config.json` et emplacement des rapports) et la ligne sur la consigne `rtk` de `CLAUDE.md` — couvre AUD-DOC-32 — vérification : relecture contre `.claude/settings.json` et `.claude/supervisor.config.json`
- [x] 3.3 Ajouter `docs/rapport-supervisor` au `.gitignore` racine — couvre AUD-DOC-32 — vérification : `git check-ignore -v docs/rapport-supervisor/rapport-x.md` désigne le `.gitignore` racine ; `git status` ne montre aucun rapport

## 4. Documentation du contrôle

- [x] 4.1 Décrire RI-4 à RI-6 et leurs limites dans `/docs/specifications/guide-openspec-detailed-uml.md`, l'en-tête de `scripts/inventaires-docs.mjs` et `scripts/verifier-docs.mjs`, et la phrase « Vérification » de `/docs/specifications/README.md` — couvre AUD-DOC-30, AUD-DOC-31 — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement et la documentation — vérification : `openspec validate aligner-documentation-postgres-registre-outillage --strict` réussit ; `node --test scripts/*.test.mjs` vert ; `node scripts/verifier-docs.mjs --rendu` sans erreur (rendu exécuté par la CI si `mmdc` est absent)

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-30 (tag cité) | aucune (`skip_specs`) | design.md D1, RI-4 | 1.1 | `scripts/inventaires-docs.test.mjs` | réalisée |
| AUD-DOC-30 (passages à 18) | aucune | proposal.md « Écarts constatés » | 1.2 | `git grep` des tags | réalisée |
| AUD-DOC-31 (registre) | aucune | design.md D2, RI-5, RI-6 | 2.1, 2.2 | `scripts/inventaires-docs.test.mjs`, `verifier-docs` | réalisée |
| AUD-DOC-32 (outillage) | aucune | design.md D3, D4 | 3.1, 3.2, 3.3 | relecture, `git check-ignore` | réalisée |

## Preuves

Contrôles locaux du 2026-12-02 : `node --test scripts/*.test.mjs` 128 tests ; `node scripts/verifier-docs.mjs` sans erreur ni avertissement ; `node scripts/verifier-nommage.mjs` 0 violation ; `openspec validate aligner-documentation-postgres-registre-outillage --strict` valide. `node scripts/verifier-docs.mjs --rendu` n'est pas exécuté sur le poste (`mmdc` absent) : la CI l'exécute ; aucun diagramme n'est modifié.

Essais d'injection (écart ajouté, contrôle lancé, fichier restauré) : une ligne citant `postgres:19` ajoutée au guide de déploiement → `ERREUR … tag postgres:19 cité, compose.yaml porte postgres:18` ; `borner-imports-inventaire` retiré de la ligne `inventaire-sbom` du registre → `ERREUR … changement actif borner-imports-inventaire absent de la ligne de la capacité inventaire-sbom` ; « Changements actifs | 21 » changé en 20 → `ERREUR … annonce 20 pour 21 dans le dépôt`.

Tâche 1.2 : `git grep -n "postgres:1[0-9]|PostgreSQL 1[0-9]"` sur le README racine et `docs/` hors audits et rapports ne relève aucune version autre que 18 ; la procédure de montée majeure du guide (`docs/deploiement/synology-et-pc.md`, avant « Mettre à jour ») est celle d'`encadrer-montee-majeure-postgres`.

Tâche 3.3 : `git check-ignore -v docs/rapport-supervisor/rapport-x.md` désigne `.gitignore:25` ; les rapports du superviseur sont aussi exclus de `verifier-docs` (`EXCLUS`).

Registre au 2026-12-02 : 21 changements actifs (dont celui-ci), 35 archivés, 19 specs de référence, 172 exigences d'`openspec list --specs`.

## Workflow follow-up

- Mettre à jour le statut d'AUD-DOC-30, AUD-DOC-31 et AUD-DOC-32 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive aligner-documentation-postgres-registre-outillage`).
- L'exercice R-6c de montée de PostgreSQL reste porté par `encadrer-montee-majeure-postgres` (tâche 3.2).
