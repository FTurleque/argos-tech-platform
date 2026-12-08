# Tâches : rétablir et exécuter en continu l'essai de sauvegarde et de restauration

<!--
Outillage (skip_specs: true) : AUD-TST-34 et AUD-DEP-03 (/docs/audit/2026-12-05/README.md).
Aucune migration Flyway. À appliquer avant la tâche 3.4 de durcir-sante-et-sauvegardes (même script d'essai).
-->

## 1. Réparer l'essai

- [x] 1.1 Constater l'échec avant correction : `sh scripts/essai-sauvegarde-restauration.sh` sur la base actuelle (pile jetable, aucune pile réelle touchée) — couvre AUD-TST-34 — vérification : code non nul au démarrage de `postgres`, sortie consignée sous « Preuves » (état rouge qui tient lieu de test qui échoue avant la correction)
- [x] 1.2 Copier `deploiement/postgres/` et `deploiement/age/` entiers dans le dossier jetable (design.md D1), en remplacement des copies fichier par fichier de `scripts/essai-sauvegarde-restauration.sh:68-71` — couvre AUD-TST-34 — vérification : l'essai de 1.1 rejoué réussit (« Essai réussi »), contrôles non vérifiés comptés et consignés
- [x] 1.3 Ajouter le contrôle des sources montées de design.md D2 (services `postgres` et `age`, par `docker compose config`, avant tout démarrage) et l'affichage de la fin du journal de `postgres` quand `up --wait` échoue (`:169`, `:255`) — couvre AUD-TST-34, INV-1 — vérification : copie jetable privée volontairement de `verifier-version-donnees.sh` (modification temporaire non commitée) ⇒ échec immédiat qui nomme la source ; essai normal toujours réussi ; aucune ressource `argos-essai-sauvegarde` restante (`docker ps -a`, `docker volume ls`, INV-2)
- [x] 1.4 Mettre à jour l'en-tête de l'essai (fichiers copiés, contrôle des sources) — vérification : relecture ; `sh -n scripts/essai-sauvegarde-restauration.sh` sans erreur ; fichier en LF

## 2. Exécution dans la CI et déclenchement local

- [x] 2.1 Ajouter au job `outils` de `.github/workflows/integration-continue.yml`, après « Garde de version de la base », l'étape « Sauvegarde et restauration (essai) » : `sh scripts/essai-sauvegarde-restauration.sh`, avec un commentaire qui cite EXP-01 à EXP-04, EXP-20 et AUD-TST-34 (design.md D3) — couvre AUD-TST-34, AUD-DEP-03 — vérification : étape verte sur la pull request du changement ; aucune permission ajoutée au workflow
- [x] 2.2 Ajouter le contrôle `sauvegarde` à `CONTROLES` de `.claude/scripts/verifier-changements.mjs` (chemins de design.md D3, commande `sh scripts/essai-sauvegarde-restauration.sh`), et ses cas au test « contrôles retenus selon les fichiers modifiés » de `.claude/hooks/hooks.test.mjs` (retenu pour `scripts/restaurer-base.sh`, `deploiement/age/Dockerfile`, `compose.yaml` ; non retenu pour `README.md`) — couvre AUD-TST-34 — vérification : le nouveau cas échoue avant l'ajout du contrôle, puis `node --test ".claude/hooks/*.test.mjs"` vert ; `node .claude/scripts/verifier-changements.mjs --liste` après modification de `scripts/restaurer-base.sh` montre `sauvegarde`
- [x] 2.3 Mesurer la durée de l'étape et du job `outils` sur la première exécution ; si le plafond de 15 minutes n'est pas tenu avec marge, déplacer l'essai dans un job dédié, à ajouter à la protection de `main` par le porteur (design.md, « Performance ») — couvre AUD-DEP-03 — vérification : durées consignées sous « Preuves » avec le lien de l'exécution
- [x] 2.4 Faire trancher Q-1 (exécution planifiée en plus des pull requests, fréquence) par le porteur — couvre AUD-DEP-03 — vérification : réponse datée dans proposal.md [DÉCISION — décision du porteur du projet, 2026-12-05 : chaque semaine sur `main`]
- [x] 2.5 Documentation du groupe : arc42 §8.11 (`/docs/architecture/arc42/08-concepts-transverses.md`, ligne « Outils » du tableau « Intégration continue » : essais de la garde de version et de la sauvegarde ; ligne du workflow planifié hebdomadaire de la tâche 2.6) ; `.claude/README.md` (contrôles de `verifier-changements.mjs`, s'ils y sont listés) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 2.6 Ajouter un workflow planifié dédié sous `.github/workflows/` (design.md D3) : déclencheurs `schedule` (une exécution par semaine, jour et heure fixes) et `workflow_dispatch`, exécution sur `main` seulement, `permissions: contents: read`, actions épinglées par empreinte comme les autres workflows, une seule étape métier `sh scripts/essai-sauvegarde-restauration.sh`, commentaire d'en-tête qui cite AUD-DEP-03, AUD-TST-34 et la décision du porteur du 2026-12-05 (Q-1) — couvre AUD-DEP-03 (exécution périodique), EXP-01 à EXP-04 et EXP-20 (preuve) — vérification : `node scripts/verifier-nommage.mjs` et `node scripts/verifier-configuration.mjs` sans erreur ; une exécution du workflow sur `main` (lancée par `workflow_dispatch` après la fusion, puis la première exécution planifiée) verte, liens consignés sous « Preuves »

## 3. Documentation des preuves de sauvegarde

- [x] 3.1 arc42 §7.6 (`/docs/architecture/arc42/07-vue-deploiement.md`, §7.6 « Preuves ») et registre des risques R-10 (`/docs/architecture/risks/register.md`) : essai automatisé exécuté par l'intégration continue à chaque pull request et chaque semaine sur `main` ; périodicité de l'exercice de bout en bout renvoyée à Q-4 de la fiche `/docs/specifications/exploitation-plateforme.md` au lieu du changement archivé — couvre AUD-DEP-03 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 Vérifier que la règle « un changement de sauvegarde ou de restauration se prouve par `scripts/essai-sauvegarde-restauration.sh` » (`.claude/rules/deploiement-configuration.md`) reste exacte, et y ajouter que l'essai tourne aussi en CI, à chaque pull request et chaque semaine sur `main` — couvre AUD-TST-34 — vérification : relecture

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate prouver-sauvegarde-restauration --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur ; `node --test ".claude/hooks/*.test.mjs"` vert
- [x] 4.2 CI complète verte sur la pull request, job `outils` compris — vérification : lien de l'exécution consigné

## Preuves

Poste de développement (Windows, Git Bash, Docker Desktop), 2026-12-05, piles jetables `argos-essai-sauvegarde` puis `argos-essai-sauvegarde-<numéro du processus>` (port 55433 par défaut) ; aucune ressource d'essai restante après chaque exécution (`docker ps -a`, `docker volume ls`), pile installée `argos-v2` non touchée.

Portée de la preuve : les cas d'EXP-01 à EXP-04 et d'EXP-20 de l'essai, sauf EXP-03-S2 (lecture refusée à un autre compte), vérifié seulement quand l'essai tourne en root. Sur le poste, les permissions 0600 et 0700 ne sont pas vérifiées (système de fichiers sans modes POSIX) ; l'exécuteur Linux de la CI vérifie ces permissions, mais, sous le compte `runner`, compte EXP-03-S2 parmi les contrôles non vérifiés. Lancer l'essai sous `sudo` dans la CI relève d'une décision du porteur.

- 1.1 : essai sur la base de `main`, avant correction : code 1 après 15 s, sortie limitée à « Pile jetable : démarrage de PostgreSQL. » (échec muet de `up --wait`).
- 1.2, 1.3 : essai corrigé : « Essai réussi (1 contrôle(s) non vérifié(s)) », code 0, 79 s ; contrôle non vérifié : permissions (système de fichiers du poste sans modes POSIX).
- Source montée hors de la copie jetable (copie de `compose.yaml` modifiée pour monter `initialiser-bases.sh` depuis le dépôt, modification temporaire non commitée) : acceptée avant correction ; après correction, code 1 immédiat, « ÉCHEC préparation : source montée hors de la copie jetable : <chemin> ».
- Construction de l'image `age` en échec (`RUN false` ajouté au `Dockerfile` copié, modification temporaire non commitée) : code 1 sans aucun message avant correction ; après correction, fin de la sortie de la construction puis « ÉCHEC préparation : construction de l'image age ».
- Deux essais simultanés : avant correction (projet et port fixes), les deux échouent (« container … is not running », puis démarrage de PostgreSQL en échec) ; après correction (projet suffixé par le numéro du processus, `ESSAI_SAUVEGARDE_PORT` à 55433 et 55434), les deux réussissent.
- Démon Docker : avec `DOCKER_HOST=tcp://192.0.2.1:2375` hérité, l'essai échouait sans message avant correction ; après correction, `DOCKER_HOST` et `DOCKER_CONTEXT` sont écartés et l'essai réussit sur le démon local. Contexte courant distant (`docker context use` dans un `DOCKER_CONFIG` jetable) : code 2, « Essai impossible : le contexte Docker courant ne désigne pas un démon local (« tcp://192.0.2.1:2375 ») ».
- 1.3 : `verifier-version-donnees.sh` retiré de la copie jetable (modification temporaire non commitée) : code 1 immédiat, « ÉCHEC préparation : source montée absente : deploiement/postgres/verifier-version-donnees.sh ». Même retrait, contrôle des sources désactivé : code 1, état du conteneur affiché (`sh /usr/local/lib/a…`, redémarré, « health: starting ») ; journal du service vide, le point d'entrée s'arrêtant sans rien écrire.
- 2.2 : cas ajouté à « contrôles retenus selon les fichiers modifiés » en échec avant l'ajout du contrôle (`AssertionError: scripts/restaurer-base.sh`), puis `node --test ".claude/hooks/*.test.mjs"` : 17 réussis ; `verifier-changements.mjs --liste` retient `sauvegarde`.
- 2.1, 2.3, 4.2 (pull request 162, exécution [47538847078](https://github.com/FTurleque/argos-tech-platform/actions/runs/47538847078), 2026-12-05) : toutes les vérifications vertes ; l'étape « Sauvegarde et restauration (essai) » réussit en 33 s ; le job « Scripts, documentation et e2e » dure 3 min 15 s (plafond de 15 minutes tenu avec marge), donc aucun job dédié. Une exécution antérieure de la même pull request ([47537182568](https://github.com/FTurleque/argos-tech-platform/actions/runs/47537182568)) était rouge ; la suivante est verte.
- 2.6 : premier déclenchement planifié sur `main`, exécution [47753527105](https://github.com/FTurleque/argos-tech-platform/actions/runs/47753527105), 2026-12-07 05:03 UTC : réussi, 59 s ; déclenchement manuel (`workflow_dispatch`) sur `main`, exécution [47781898225](https://github.com/FTurleque/argos-tech-platform/actions/runs/47781898225), 2026-12-07 : réussi, 57 s.
- 4.1 (2026-12-07) : `openspec validate prouver-sauvegarde-restauration --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur ; `node --test ".claude/hooks/*.test.mjs"` : 17 réussis, 1 sauté hors intégration continue (la branche principale est disponible dans l'intégration continue).

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-TST-34 (essai cassé) | EXP-01 à EXP-04, EXP-20 (inchangées, preuve rétablie ; EXP-03-S2 en root seulement) | design.md D1, DC-1 | 1.1, 1.2 | `sh scripts/essai-sauvegarde-restauration.sh` (rouge puis vert) | réalisée en local |
| AUD-TST-34 (fichier monté oublié) | aucune (`skip_specs`) | design.md D2, DC-1, INV-1 | 1.3 | essai avec source retirée : échec nommant la source | réalisée en local |
| AUD-TST-34 (CI) | aucune | design.md D3 | 2.1, 2.3 | étape du job `outils` | réalisée (« Preuves ») |
| AUD-TST-34 (déclenchement local) | aucune | design.md D3 | 2.2 | `.claude/hooks/hooks.test.mjs` | réalisée |
| AUD-DEP-03 (exécution périodique) | aucune | design.md D3, Q-1 et Q-2 (tranchées) | 2.1, 2.4, 2.6 | exécution à chaque pull request ; workflow planifié hebdomadaire sur `main` | réalisée (« Preuves ») |
| AUD-DEP-03 (documentation) | aucune | « Documentation durable impactée » | 3.1, 3.2 | `node scripts/verifier-docs.mjs` | réalisée (4.1) |

## Motif du maintien

Changement livré, maintenu actif jusqu'à la demande explicite d'archivage du porteur du projet (règle d'archivage d'OpenSpec) : toutes les tâches sont cochées et leurs preuves consignées ci-dessus (étape du job `outils`, workflow `essai-sauvegarde-hebdomadaire.yml` exécuté sur `main`).

## Workflow follow-up

- Mettre à jour le statut d'AUD-TST-34 et d'AUD-DEP-03 dans le prochain état d'audit.
- Signaler à `durcir-sante-et-sauvegardes` (tâche 3.4) que l'essai démarre de nouveau et tourne en CI.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive prouver-sauvegarde-restauration`).
