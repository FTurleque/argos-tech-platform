# Tâches : rétablir et exécuter en continu l'essai de sauvegarde et de restauration

<!--
Outillage (skip_specs: true) : AUD-TST-34 et AUD-DEP-03 (/docs/audit/2026-12-05/README.md).
Aucune migration Flyway. À appliquer avant la tâche 3.4 de durcir-sante-et-sauvegardes (même script d'essai).
-->

## 1. Réparer l'essai

- [ ] 1.1 Constater l'échec avant correction : `sh scripts/essai-sauvegarde-restauration.sh` sur la base actuelle (pile jetable, aucune pile réelle touchée) — couvre AUD-TST-34 — vérification : code non nul au démarrage de `postgres`, sortie consignée sous « Preuves » (état rouge qui tient lieu de test qui échoue avant la correction)
- [ ] 1.2 Copier `deploiement/postgres/` et `deploiement/age/` entiers dans le dossier jetable (design.md D1), en remplacement des copies fichier par fichier de `scripts/essai-sauvegarde-restauration.sh:68-71` — couvre AUD-TST-34 — vérification : l'essai de 1.1 rejoué réussit (« Essai réussi »), contrôles non vérifiés comptés et consignés
- [ ] 1.3 Ajouter le contrôle des sources montées de design.md D2 (services `postgres` et `age`, par `docker compose config`, avant tout démarrage) et l'affichage de la fin du journal de `postgres` quand `up --wait` échoue (`:169`, `:255`) — couvre AUD-TST-34, INV-1 — vérification : copie jetable privée volontairement de `verifier-version-donnees.sh` (modification temporaire non commitée) ⇒ échec immédiat qui nomme la source ; essai normal toujours réussi ; aucune ressource `argos-essai-sauvegarde` restante (`docker ps -a`, `docker volume ls`, INV-2)
- [ ] 1.4 Mettre à jour l'en-tête de l'essai (fichiers copiés, contrôle des sources) — vérification : relecture ; `sh -n scripts/essai-sauvegarde-restauration.sh` sans erreur ; fichier en LF

## 2. Exécution dans la CI et déclenchement local

- [ ] 2.1 Ajouter au job `outils` de `.github/workflows/integration-continue.yml`, après « Garde de version de la base », l'étape « Sauvegarde et restauration (essai) » : `sh scripts/essai-sauvegarde-restauration.sh`, avec un commentaire qui cite EXP-01 à EXP-04, EXP-20 et AUD-TST-34 (design.md D3) — couvre AUD-TST-34, AUD-DEP-03 — vérification : étape verte sur la pull request du changement ; aucune permission ajoutée au workflow
- [ ] 2.2 Ajouter le contrôle `sauvegarde` à `CONTROLES` de `.claude/scripts/verifier-changements.mjs` (chemins de design.md D3, commande `sh scripts/essai-sauvegarde-restauration.sh`), et ses cas au test « contrôles retenus selon les fichiers modifiés » de `.claude/hooks/hooks.test.mjs` (retenu pour `scripts/restaurer-base.sh`, `deploiement/age/Dockerfile`, `compose.yaml` ; non retenu pour `README.md`) — couvre AUD-TST-34 — vérification : le nouveau cas échoue avant l'ajout du contrôle, puis `node --test ".claude/hooks/*.test.mjs"` vert ; `node .claude/scripts/verifier-changements.mjs --liste` après modification de `scripts/restaurer-base.sh` montre `sauvegarde`
- [ ] 2.3 Mesurer la durée de l'étape et du job `outils` sur la première exécution ; si le plafond de 15 minutes n'est pas tenu avec marge, déplacer l'essai dans un job dédié, à ajouter à la protection de `main` par le porteur (design.md, « Performance ») — couvre AUD-DEP-03 — vérification : durées consignées sous « Preuves » avec le lien de l'exécution
- [x] 2.4 Faire trancher Q-1 (exécution planifiée en plus des pull requests, fréquence) par le porteur — couvre AUD-DEP-03 — vérification : réponse datée dans proposal.md [DÉCISION — décision du porteur du projet, 2026-12-05 : chaque semaine sur `main`]
- [ ] 2.5 Documentation du groupe : arc42 §8.11 (`/docs/architecture/arc42/08-concepts-transverses.md`, ligne « Outils » du tableau « Intégration continue » : essais de la garde de version et de la sauvegarde ; ligne du workflow planifié hebdomadaire de la tâche 2.6) ; `.claude/README.md` (contrôles de `verifier-changements.mjs`, s'ils y sont listés) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.6 Ajouter un workflow planifié dédié sous `.github/workflows/` (design.md D3) : déclencheurs `schedule` (une exécution par semaine, jour et heure fixes) et `workflow_dispatch`, exécution sur `main` seulement, `permissions: contents: read`, actions épinglées par empreinte comme les autres workflows, une seule étape métier `sh scripts/essai-sauvegarde-restauration.sh`, commentaire d'en-tête qui cite AUD-DEP-03, AUD-TST-34 et la décision du porteur du 2026-12-05 (Q-1) — couvre AUD-DEP-03 (exécution périodique), EXP-01 à EXP-04 et EXP-20 (preuve) — vérification : `node scripts/verifier-nommage.mjs` et `node scripts/verifier-configuration.mjs` sans erreur ; une exécution du workflow sur `main` (lancée par `workflow_dispatch` après la fusion, puis la première exécution planifiée) verte, liens consignés sous « Preuves »

## 3. Documentation des preuves de sauvegarde

- [ ] 3.1 arc42 §7.6 (`/docs/architecture/arc42/07-vue-deploiement.md:115`) et registre des risques R-10 (`/docs/architecture/risks/register.md:16`) : essai automatisé exécuté par l'intégration continue à chaque pull request et chaque semaine sur `main` ; périodicité de l'exercice de bout en bout renvoyée à Q-4 de la fiche `/docs/specifications/exploitation-plateforme.md` au lieu du changement archivé — couvre AUD-DEP-03 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.2 Vérifier que la règle « un changement de sauvegarde ou de restauration se prouve par `scripts/essai-sauvegarde-restauration.sh` » (`.claude/rules/deploiement-configuration.md`) reste exacte, et y ajouter que l'essai tourne aussi en CI, à chaque pull request et chaque semaine sur `main` — couvre AUD-TST-34 — vérification : relecture

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate prouver-sauvegarde-restauration --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur ; `node --test ".claude/hooks/*.test.mjs"` vert
- [ ] 4.2 CI complète verte sur la pull request, job `outils` compris — vérification : lien de l'exécution consigné

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-TST-34 (essai cassé) | EXP-01 à EXP-04, EXP-20 (inchangées, preuve rétablie) | design.md D1, DC-1 | 1.1, 1.2 | `sh scripts/essai-sauvegarde-restauration.sh` (rouge puis vert) | non réalisée |
| AUD-TST-34 (fichier monté oublié) | aucune (`skip_specs`) | design.md D2, DC-1, INV-1 | 1.3 | essai avec source retirée : échec nommant la source | à exécuter |
| AUD-TST-34 (CI) | aucune | design.md D3 | 2.1, 2.3 | étape du job `outils` | non réalisée |
| AUD-TST-34 (déclenchement local) | aucune | design.md D3 | 2.2 | `.claude/hooks/hooks.test.mjs` | à écrire |
| AUD-DEP-03 (exécution périodique) | aucune | design.md D3, Q-1 (tranchée) | 2.1, 2.4, 2.6 | exécution à chaque pull request ; workflow planifié hebdomadaire sur `main` | non réalisée |
| AUD-DEP-03 (documentation) | aucune | « Documentation durable impactée » | 3.1, 3.2 | `node scripts/verifier-docs.mjs` | non réalisée |

## Workflow follow-up

- Mettre à jour le statut d'AUD-TST-34 et d'AUD-DEP-03 dans le prochain état d'audit.
- Signaler à `durcir-sante-et-sauvegardes` (tâche 3.4) que l'essai démarre de nouveau et tourne en CI.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive prouver-sauvegarde-restauration`).
