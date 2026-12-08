# Conception : rétablir et exécuter en continu l'essai de sauvegarde et de restauration

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — outillage de test et d'intégration continue ; seules les sections utiles sont remplies.

## Contexte technique

- L'essai crée un dossier jetable, y copie `compose.yaml`, `deploiement/postgres/initialiser-bases.sh`, `deploiement/age/Dockerfile` et les trois scripts de sauvegarde, écrit un `.env` jetable (projet `argos-essai-sauvegarde`, port 55433), construit l'image `age`, génère deux paires de clés, puis démarre `postgres` par `docker compose up -d --wait postgres` [EXISTANT — `scripts/essai-sauvegarde-restauration.sh:68-95`, `:169`].
- Le service `postgres` de `compose.yaml` a pour point d'entrée `sh /usr/local/lib/argos/verifier-version-donnees.sh`, monté depuis `./deploiement/postgres/verifier-version-donnees.sh` [EXISTANT — `compose.yaml:45`, `:81`]. Une source de montage absente est créée comme dossier par Docker ; `sh <dossier>` sort en 0 sans rien lancer et le service n'est jamais sain [EXISTANT — AUD-TST-34].
- Le job `outils` de l'intégration continue exécute déjà un essai Docker, `sh scripts/essai-garde-version-base.sh` [EXISTANT — `.github/workflows/integration-continue.yml:154-155`]. Le contrôle local retient une commande par motif de chemin (`CONTROLES`), testé par `hooks.test.mjs` (`controlesPour`) [EXISTANT — `.claude/scripts/verifier-changements.mjs:27-62`, `.claude/hooks/hooks.test.mjs:144-162`].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-TST-34 et AUD-DEP-03 et rend de nouveau exécutable la preuve d'EXP-01 à EXP-04 et EXP-20.

## Objectifs et non-objectifs

**Objectifs :**
- L'essai démarre et passe sur la base de `main`, en local et dans la CI.
- Un fichier monté oublié fait échouer l'essai avec un message qui le nomme, avant tout démarrage.
- Une régression des scripts de sauvegarde ou de restauration fait échouer une pull request.

**Non-objectifs :**
- Modifier les cas de l'essai, les scripts de sauvegarde ou de restauration (changement `durcir-sante-et-sauvegardes` pour EXP-20).
- Fixer la périodicité de l'exercice manuel R-6.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `scripts/essai-sauvegarde-restauration.sh` (outillage) | copier les fichiers montés ; vérifier les sources ; montrer le journal du démarrage en échec | toucher la pile réelle ou un dossier existant ; changer les cas EXP-xx | modifié |
| Job `outils` de `.github/workflows/integration-continue.yml` | lancer l'essai après celui de la garde | recevoir un secret ou un droit d'écriture | modifié |
| `.claude/scripts/verifier-changements.mjs` | contrôle `sauvegarde` déclenché par les chemins de D3 | lancer l'essai pour un fichier sans rapport | modifié |

## Modèle de domaine et invariants

Non applicable — aucun modèle. Invariants :
- INV-1 : toute source de montage relative (`./…`) des services `postgres` et `age` de `compose.yaml` se trouve dans le dossier jetable et y existe, comme fichier quand la source du dépôt est un fichier, avant le premier `docker compose up` ou `run`. Une source hors du dossier jetable fait échouer l'essai.
- INV-2 : l'essai ne laisse ni conteneur, ni volume, ni dossier du projet `argos-essai-sauvegarde-<numéro du processus>` après sa fin, réussie ou non (comportement existant, à garder).

## Traitements et interactions

### DC-1 — Préparation et démarrage de la pile jetable

Question : à quel moment un fichier monté manquant est-il détecté ? Type : organigramme (flowchart). Vue cible. Concerne AUD-TST-34.

```mermaid
flowchart TD
    A[Dossier jetable créé] --> B[Copie de compose.yaml et des dossiers deploiement/postgres et deploiement/age]
    B --> C[Copie des scripts de sauvegarde et du .env jetable]
    C --> D{Chaque source montée par postgres et age présente, de même nature ?}
    D -->|non| E[Échec : message qui nomme la source, code non nul, nettoyage]
    D -->|oui| F[Construction de l'image age, clés d'essai]
    F --> G[docker compose up --wait postgres]
    G -->|échec| H[Fin du journal du service affichée, code non nul, nettoyage]
    G -->|succès| I[Cas EXP-01 à EXP-04 et EXP-20 inchangés]
```

Explication : la copie par dossier évite l'oubli du prochain fichier ajouté ; le contrôle D2 garde l'essai même si `compose.yaml` monte un jour un fichier situé ailleurs.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable — interface en ligne de commande inchangée (`sh scripts/essai-sauvegarde-restauration.sh`, code 0, 1 ou 2, variable facultative `ESSAI_SAUVEGARDES`).

## Persistance et intégrité

Non applicable — pile jetable seulement.

## Transactions, concurrence et idempotence

Le projet Compose est propre à chaque exécution, `argos-essai-sauvegarde-<numéro du processus>`, et le nettoyage ne vise que lui ; le port publié vaut `ESSAI_SAUVEGARDE_PORT`, 55433 par défaut. Deux essais simultanés sur un même poste prennent des ports distincts ; dans la CI, chaque job a son exécuteur.

## Sécurité et isolation

- L'essai continue de retirer les variables `ARGOS_*` héritées et n'emploie que son `.env` jetable [EXISTANT — `:14-18`] ; il retire aussi `COMPOSE_FILE`, `COMPOSE_ENV_FILES`, `COMPOSE_PROFILES` et `COMPOSE_PATH_SEPARATOR`, qui lui feraient lire les fichiers réels.
- Démon local seulement : `DOCKER_HOST` et `DOCKER_CONTEXT` hérités sont écartés, et un contexte courant dont l'adresse n'est ni `unix://` ni `npipe://` refuse l'essai (code 2). Écarter les variables plutôt que refuser laisse l'essai passer sur le démon local quand le poste exporte une adresse distante pour un autre usage ; un contexte choisi par `docker context use` ne se contourne pas sans modifier la configuration Docker du poste, d'où le refus.
- EXP-03-S2 (lecture refusée à un autre compte) ne se vérifie qu'en root ; l'exécuteur de la CI tourne sous `runner` et compte ce cas parmi les contrôles non vérifiés. Lancer l'essai sous `sudo` relève d'une décision du porteur.
- Aucun secret de CI : mots de passe et clés age générés pour l'essai, supprimés à la fin.

## Gestion des erreurs et reprise

- Source montée manquante : `ÉCHEC préparation : source montée absente : <chemin>` ; source hors de la copie jetable : `ÉCHEC préparation : source montée hors de la copie jetable : <chemin>` ; puis sortie non nulle, avant tout démarrage (D2).
- Construction de l'image `age` en échec : les 30 dernières lignes de sa sortie, puis `ÉCHEC préparation : construction de l'image age` et sortie non nulle.
- Démarrage de `postgres` en échec : l'état du conteneur (`docker compose ps -a postgres`) et les 30 dernières lignes de `docker compose logs postgres` sont écrits sur la sortie d'erreur, puis sortie non nulle (D2) ; le nombre de lignes reprend l'ordre de grandeur des autres essais et n'a pas d'enjeu fonctionnel.

## Observabilité

Non applicable — journal de la CI.

## Performance et stratégie de mesure

Le job `outils` a un plafond de 15 minutes [EXISTANT — `.github/workflows/integration-continue.yml:123`]. La durée de l'essai dans la CI est mesurée à la première exécution (tâche 2.3) ; si le plafond devient insuffisant, l'essai passe dans un job dédié plutôt que d'augmenter le plafond sans mesure.

## Compatibilité, migration et retour arrière

Aucun effet sur une installation. Retour arrière : `git revert`.

## Décisions, alternatives et compromis

### D1 — Copier les dossiers montés entiers

- **Statut** : [PROPOSITION] — action d'AUD-TST-34 (« ou tout le dossier »).
- **Choix** : copier `deploiement/postgres/` et `deploiement/age/` entiers dans le dossier jetable, au lieu d'une liste de fichiers.
- **Justification** : le prochain fichier ajouté à ces dossiers et monté par `compose.yaml` est copié sans changer l'essai.
- **Alternatives écartées** : ajouter le seul `verifier-version-donnees.sh` — corrige l'écart sans empêcher le suivant ; monter le dépôt lui-même — l'essai écrirait à côté du `.env` réel et viserait la pile réelle.
- **Compromis** : quelques fichiers copiés sans être montés ; sans effet.
- **ADR** : non.

### D2 — Contrôle des sources montées avant démarrage

- **Statut** : [PROPOSITION].
- **Choix** : avant la construction de l'image `age` et tout démarrage, lire les sources des montages liés (`type: bind`) des services `postgres` et `age` dans la sortie YAML normalisée de `docker compose --profile outils config postgres age`, par `awk`, dans le dossier jetable, et vérifier que chacune existe, en fichier quand son pendant du dépôt est un fichier ; une liste vide fait aussi échouer l'essai. En cas d'échec de `up --wait`, afficher l'état du conteneur (`docker compose ps -a postgres`) et la fin du journal du service.
- **Justification** : Docker transforme un fichier manquant en dossier sans erreur ; seul un contrôle explicite donne la cause. `docker compose config` résout les chemins comme Compose les montera. La sortie YAML se lit avec `awk`, présent partout, alors que `jq` manque au poste de développement. Un point d'entrée qui s'arrête sans rien écrire laisse le journal vide : l'état du conteneur montre alors sa commande et ses redémarrages.
- **Alternatives écartées** : se fier au seul échec de `up --wait` — l'échec reste muet (« is unhealthy ») et la cause doit être reconstituée à la main ; sortie JSON lue par `jq` — outil absent du poste de développement.
- **Compromis** : dépendance à la forme de la sortie YAML de `docker compose config` (Compose v2, déjà exigé par l’essai) ; un changement de cette forme vide la liste et fait échouer l'essai au lieu de le laisser passer sans contrôle.
- **ADR** : non.

### D3 — Exécution dans la CI et déclenchement local

- **Statut** : [PROPOSITION] — action d'AUD-TST-34 ; exécution hebdomadaire planifiée sur `main` : [DÉCISION] — décision du porteur du projet, 2026-12-05 (Q-1 de la proposition).
- **Choix** : une étape « Sauvegarde et restauration (essai) » du job `outils`, après « Garde de version de la base », à chaque pull request et push sur `main` (`sh scripts/essai-sauvegarde-restauration.sh`) ; dans `verifier-changements.mjs`, un contrôle `sauvegarde` déclenché par `compose.yaml`, `deploiement/postgres/`, `deploiement/age/`, `scripts/sauvegarde-commun.sh`, `scripts/sauvegarder-base.sh`, `scripts/restaurer-base.sh` et `scripts/essai-sauvegarde-restauration.sh`. En plus, un workflow planifié dédié (`schedule` hebdomadaire, plus `workflow_dispatch` pour le rejouer à la main) ne lance que l'essai, sur `main`, avec le jeton en lecture seule ; son échec est signalé par l'avis d'échec de workflow de GitHub.
- **Justification** : le job `outils` est déjà requis par la protection de `main` et dispose de Docker ; un essai lancé à chaque pull request ne peut plus rester cassé sans qu'on le voie, ce qu'aucun filtre de chemins ne garantit (une mise à jour d'image peut le casser sans toucher ces chemins) ; l'exécution hebdomadaire couvre une image `postgres:18` ou `alpine` republiée sous la même étiquette sans aucune pull request.
- **Alternatives écartées** : job dédié filtré par chemins — un job requis mais sauté bloque la protection de `main`, et un job non requis peut rester rouge ; exécution planifiée seule — l'écart serait vu après la fusion ; `schedule` ajouté à `integration-continue.yml` — relancerait chaque semaine tous les jobs, E2E compris, pour un seul essai.
- **Compromis** : quelques minutes de plus par pull request (mesure, tâche 2.3).
- **ADR** : non — application d'ADR-0034 (Accepté).

## Risques

- Durée du job `outils` au-delà de 15 minutes → mesure et, si besoin, job dédié requis (tâche 2.3).
- Le système de fichiers de l'exécuteur gère les modes POSIX : les contrôles de permissions (EXP-03) s'y exécutent ; un contrôle « non vérifié » restant (lecture par un autre compte, exécution non root) est relevé tel quel, sans être compté comme réussi.
- `durcir-sante-et-sauvegardes` modifie le même script : appliquer ce changement d'abord, puis rebaser.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (ligne citée décalée, preuve d'AUD-DEP-03 périmée, renvois à Q-4 d'un changement archivé).

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-TST-34 | essai (Docker) | `sh scripts/essai-sauvegarde-restauration.sh` en échec sur la base actuelle (état constaté avant correction), puis réussi après D1 ; essai rejoué après suppression volontaire de `verifier-version-donnees.sh` de la copie : échec nommant la source (D2) | réalisé en local (`tasks.md`, « Preuves » 1.1 à 1.3, 2026-12-05) |
| AUD-TST-34, AUD-DEP-03 | CI | étape du job `outils` verte sur la pull request ; durée consignée | réalisé : exécution 47538847078, étape de 33 s, job de 3 min 15 s (`tasks.md`, « Preuves » 2.1, 2.3, 4.2) |
| AUD-DEP-03 | CI planifiée | workflow hebdomadaire sur `main` vert (exécution manuelle puis première exécution planifiée) | réalisé : exécutions 47753527105 (planifiée) et 47781898225 (manuelle), 2026-12-07 (`tasks.md`, « Preuves » 2.6) |
| AUD-TST-34 | unitaire (script) | `node --test ".claude/hooks/*.test.mjs"` : `controlesPour` retient `sauvegarde` pour les chemins de D3, pas pour `README.md` | réalisé : 17 tests réussis (`tasks.md`, « Preuves » 2.2) |

## Documentation durable impactée

- arc42 §7.6 (`/docs/architecture/arc42/07-vue-deploiement.md:115`) : essai exécuté par l'intégration continue ; renvoi à Q-4 de la fiche `exploitation-plateforme`.
- arc42 §8.11 (`/docs/architecture/arc42/08-concepts-transverses.md`, tableau « Intégration continue », ligne « Outils ») : essais de la garde et de la sauvegarde.
- `/docs/architecture/risks/register.md` (R-10) : essai automatisé exécuté à chaque pull request.
- `.claude/README.md` (contrôles de `verifier-changements.mjs`, si listés).
- Aucun diagramme d'arc42 ; inventaire `/docs/architecture/diagrams/README.md` inchangé.

## Questions ouvertes

Aucune : Q-1 (exécution planifiée) et Q-2 (jour et heure) sont tranchées — chaque semaine sur `main`, le lundi à 05:00 UTC [DÉCISION — décision du porteur du projet, 2026-12-05].
