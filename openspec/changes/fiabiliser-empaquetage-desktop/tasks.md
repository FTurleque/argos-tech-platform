# Tâches : empaqueter le client desktop dans l'intégration continue et débloquer la version 0.2.0

<!--
Outillage et documentation (skip_specs: true) : AUD-DEP-36, AUD-DEP-37 (/docs/audit/2026-12-05/README.md).
Aucune migration Flyway. Ne modifie pas publication-desktop.yml (changement securiser-publication-desktop).
-->

## 1. Empaquetage avec l'override actuel

- [ ] 1.1 Lancer une fois `npm --prefix argos-desktop run dist` (ou la commande Linux de la publication) avec le `package-lock.json` actuel, override `tar` 8 compris, après `npm ci --ignore-scripts` de l'IHM et du desktop — couvre AUD-DEP-36 — vérification : installeur produit dans `argos-desktop/release/` (répertoire ignoré par Git, à vérifier avant), versions de `tar`, app-builder-lib et electron-builder relevées par `npm ls tar` et journal consignés sous « Preuves »
- [ ] 1.2 Si 1.1 échoue à cause de `tar` : retirer ou réduire l'override de `argos-desktop/package.json` en gardant couverte la vulnérabilité qui l'a motivé (`0ca0d3d`), puis rejouer 1.1 — couvre AUD-DEP-36 — vérification : empaquetage réussi ; `npm --prefix argos-desktop audit --audit-level=high` et `node scripts/verifier-licences-npm.mjs --paquet argos-ui --paquet argos-desktop` verts ; sinon tâche marquée sans objet avec la preuve de 1.1

## 2. Empaquetage de vérification dans la CI

- [ ] 2.1 Ajouter au job `desktop` de `.github/workflows/integration-continue.yml` la détection de design.md D1 et, sous sa condition, les étapes de DC-1 : `npm ci --ignore-scripts` et construction de l'IHM, avis des licences, `node node_modules/electron-builder/cli.js --linux --publish never` avec `CSC_IDENTITY_AUTO_DISCOVERY=false`, puis contrôle de la présence de `release/latest-linux.yml` — couvre AUD-DEP-36, INV-1, INV-2 — vérification : `grep -n "publish never\|CSC_IDENTITY" .github/workflows/integration-continue.yml` ; aucune permission, aucun secret ni téléversement d'artefact ajoutés ; actions épinglées par empreinte
- [ ] 2.2 Prouver la condition dans les deux sens — couvre AUD-DEP-36 — vérification : sur la pull request du changement (qui touche le workflow, et un commit d'essai qui touche `argos-desktop/package.json` sans effet, par exemple l'ordre d'une clé, retiré ensuite), étape exécutée et verte ; sur une pull request qui ne touche pas les manifestes, étape sautée ; liens consignés sous « Preuves »
- [ ] 2.3 Mesurer la durée de l'empaquetage et du job `desktop` contre son plafond de 15 minutes — couvre AUD-DEP-36 — vérification : durées consignées ; si le plafond n'est pas tenu avec marge, décision consignée (plafond ou job dédié) avant fusion
- [ ] 2.4 Documentation du groupe : arc42 §8.11 (`/docs/architecture/arc42/08-concepts-transverses.md`, ligne « Desktop » du tableau « Intégration continue » : installeur Linux construit sans publication quand les manifestes changent) ; `argos-desktop/README.md` si ses commandes le demandent — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Version 0.2.0 du client

- [ ] 3.1 Faire trancher Q-1 par le porteur (design.md D3 : approuver l'exécution 46705899615, écrire la consigne au guide, ou relancer une publication après 1.1) — couvre AUD-DEP-37 — vérification : réponse datée consignée dans proposal.md (« Questions ouvertes ») ; aucune approbation donnée par un agent
- [ ] 3.2 Selon la réponse : (a) ou (c) — constater la release 0.2.0 publiée (`gh release list`) et renvoyer les preuves d'attestation et de recette R-8 à la tâche 6.2 de `securiser-publication-desktop`, sans les dupliquer ici ; (b) — écrire dans `/docs/deploiement/synology-et-pc.md:306` (note « Client desktop » de « 6. Mettre à jour ») qu'un serveur ne se met pas à jour tant que la 0.2.0 n'est pas publiée, et comment le vérifier (page des releases) — couvre AUD-DEP-37 — vérification : release visible, ou phrase présente ; `node scripts/verifier-docs.mjs` sans erreur

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate fiabiliser-empaquetage-desktop --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 4.2 CI complète verte sur la pull request, job `desktop` avec empaquetage compris — vérification : lien de l'exécution consigné

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DEP-36 (override jamais exercé) | aucune (`skip_specs`) | design.md « Stratégie de vérification » | 1.1, 1.2 | `npm --prefix argos-desktop run dist` | non réalisée |
| AUD-DEP-36 (empaquetage en CI) | aucune | design.md D1, D2, DC-1, INV-1, INV-2 | 2.1, 2.2, 2.3 | étape d'empaquetage du job `desktop` | non réalisée |
| AUD-DEP-37 (0.2.0 non publiée) | aucune | design.md D3 | 3.1, 3.2 | décision du porteur ; `gh release list` ou phrase du guide | preuve manquante (Q-1 ouverte) |

## Workflow follow-up

- Mettre à jour le statut d'AUD-DEP-36 et d'AUD-DEP-37 dans le prochain état d'audit ; retirer l'override `tar` dès qu'electron-builder admet `tar` 8 (Renovate).
- Signaler au responsable de `securiser-publication-desktop` l'écart de sa tâche 6.2 (proposal.md, « Écarts constatés »).
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive fiabiliser-empaquetage-desktop`).
