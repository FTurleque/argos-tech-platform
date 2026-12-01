# Proposition : Fiabiliser l'amorçage OSV : archives sur disque et traitement tenu pendant les téléchargements

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Au premier passage (curseur vide), la synchronisation OSV télécharge une archive `all.zip` par écosystème au-delà de 1 000 avis, jusqu'à 1 Gio chacune, dans le répertoire temporaire de la JVM. Ce répertoire est le `/tmp` du conteneur `argos`, un tmpfs sans taille dont les pages sont comptées dans son plafond mémoire de 1 Gio, où le tas peut déjà prendre 60 %. Les trois écosystèmes configurés dépassent le seuil : le noyau peut tuer la JVM, le traitement reste `RUNNING` 30 minutes, puis la synchronisation horaire le reprend, retélécharge et peut retomber ; l'amorçage n'aboutit pas et l'API est coupée à chaque arrêt [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-PER-30, sévérité Élevée ; seul le plafond configuré est prouvé, la taille réelle des archives n'est pas mesurée]. Par ailleurs, le traitement n'est pas rafraîchi pendant la lecture des index et le téléchargement des archives, et ses écritures finales n'exigent pas l'état `RUNNING` : au-delà de 30 minutes, un second lancement peut reprendre la même source en parallèle et le premier fil peut marquer `SUCCEEDED` un traitement repris par l'autre [EXISTANT — même document, AUD-PER-32, sévérité Faible, dépend d'AUD-PER-30]. Le sprint 1 fixe pour AUD-PER-30 : archives sous un répertoire disque configurable hors du tmpfs, et tmpfs `/tmp` de taille fixée [PROPOSITION — `/docs/audit/2026-11-28/sprints.md`, « Sprint 1 »]. AUD-PER-32 est classé au sprint 3 de l'audit ; il est traité ici parce qu'il dépend d'AUD-PER-30 et touche le même traitement [DÉCISION — répartition du lot par la session de coordination, 2026-11-29].

## What Changes — Changements

- Le déploiement fournit au serveur un emplacement disque pour les fichiers volumineux de synchronisation, hors de la mémoire du conteneur ; le tmpfs `/tmp` du conteneur `argos` est fixé à 128 Mio (`size=128m`) et `ARGOS_MEM_LIMIT` reste à 1 Gio [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D2] (EXP-18).
- Les archives OSV sont écrites dans cet emplacement et les trois restent sur disque jusqu'à la fin de la lecture [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D3] ; elles sont supprimées à la fin de la lecture, en succès comme en échec ; un fichier laissé par un arrêt brutal est supprimé avant le téléchargement suivant (COL-13).
- Le traitement de synchronisation est rafraîchi toutes les 5 minutes pendant la lecture des index et le téléchargement des archives, l'expiration d'un traitement en cours restant à 30 minutes (`argos.ingestion.running-expiry=PT30M`) [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D4] ; l'avancement du curseur et les écritures finales n'aboutissent que si le traitement est toujours `RUNNING` ; un fil qui a perdu son traitement s'arrête sans le modifier (COL-14).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable : les comportements complètent des capacités existantes.

### Modified Capabilities — Capacités modifiées

- `collecte-avis-securite` : ajout de COL-13 (fichiers d'amorçage sur disque, supprimés) et de COL-14 (traitement tenu et propriétaire).
- `exploitation-plateforme` : ajout d'EXP-18 (emplacement disque des fichiers volumineux, tmpfs borné).

## Périmètre

### Inclus

- Réglage de l'emplacement des archives OSV, volume nommé dans `compose.yaml`, taille du tmpfs `/tmp` du service `argos` (128 Mio).
- Nettoyage des archives laissées par un arrêt brutal.
- Rafraîchissement du traitement pendant les lectures longues et garde `RUNNING` sur l'avancement du curseur, la réussite et l'échec.
- Guide de déploiement : espace disque nécessaire à l'amorçage, relevé `docker stats` pendant un amorçage sur le NAS.

### Exclu

- Lecture et suppression écosystème par écosystème, proposée par l'audit : écartée [DÉCISION — porteur du projet, 2026-11-29, Q-3] ; elle romprait l'ordre global des avis sur lequel repose le curseur (COL-05). Aucune migration : le numéro `V32` n'est pas utilisé.
- Relèvement d'`ARGOS_MEM_LIMIT` : écarté, le plafond reste à 1 Gio [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- Taille des tmpfs des autres services : Q-2 du changement `durcir-conteneurs-de-service`.
- Les autres sources (KEV, EPSS, CERT-FR, DILA) : aucune n'écrit de fichier temporaire (`grep -rn createTempFile argos-server/src/main/java` : seul `LectureOsv`).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant de la plateforme | Prévoit l'espace disque et le mesure sur le NAS (Q-2), relève la mémoire pendant l'amorçage | [PROPOSITION] |
| Administrateur plateforme | Lance une synchronisation ; voit un traitement cohérent | [PROPOSITION] |
| Porteur du projet | A tranché Q-1, Q-3 et Q-4 le 2026-11-29 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Archive écrite dans le répertoire temporaire de la JVM | [EXISTANT] | `argos-server/src/main/java/io/argos/ingestion/osv/LectureOsv.java:117-118` |
| Une archive par écosystème au-delà du seuil, gardées jusqu'à la fermeture de la lecture | [EXISTANT] | `ingestion/osv/OsvAdvisoryFeed.java:59-70`, `LectureOsv.close` |
| Trois écosystèmes, seuil 1 000, archive de 1 Gio au plus | [EXISTANT] | `application.properties:55`, `:79-84` |
| Plafond mémoire 1 Gio, tmpfs `/tmp` sans taille, racine en lecture seule | [EXISTANT] | `compose.yaml:246`, `:250-253` (fragment `x-durcissement`) |
| Tas à 60 % du plafond | [EXISTANT] | `Dockerfile:62` |
| Lecture des index et archives sans rafraîchissement | [EXISTANT] | `ingestion/SourceSynchronizer.java:197-203` |
| Expiration à 30 minutes, reprise d'un `RUNNING` échu | [EXISTANT] | `ingestion/SyncStore.java:60-61`, `:93-97` ; `application.properties:67` |
| Curseur, réussite et échec sans condition d'état | [EXISTANT] | `SyncStore.java:70-75` (`advanceCursor`), `:164-177` (`succeed`, `fail`) ; seule `reprendre` exige `RUNNING` (`:129-132`) |
| Avis ordonnés par date de modification sur tous les écosystèmes | [EXISTANT] | `ingestion/FeedEntry.java:12-13`, `LectureOsv.trier` |
| Seul `/tmp` inscriptible dans le conteneur `argos` | [PROPOSITION] | EXP-12 du changement non archivé `completer-configuration-conteneurs` (« hors des emplacements temporaires déclarés ») |
| Volume ou propriété dédiée, tmpfs dimensionné, rafraîchissement pendant le téléchargement, garde `RUNNING` | [PROPOSITION] | `/docs/audit/2026-11-28/findings.md`, AUD-PER-30 et AUD-PER-32 (actions) |
| Tmpfs `/tmp` à 128 Mio, `ARGOS_MEM_LIMIT` à 1 Gio ; trois archives sur disque jusqu'à la fin de la lecture ; rafraîchissement toutes les 5 minutes, expiration à 30 minutes | [DÉCISION] | porteur du projet, 2026-11-29, Q-1, Q-3, Q-4 |
| Espace disque d'amorçage : 259 Mio mesurés pour trois archives, 3 Gio au pire (trois archives de 1 Gio au plus) | [EXISTANT] | Q-2 close : mesure du 2026-12-01 sur le poste, aux plafonds du déploiement (conteneur `argos` à 1 Go, `/tmp` en mémoire à 128 Mio), avec les archives OSV réelles de Maven (11 Mio), npm (213 Mio) et PyPI (37 Mio) servies par un miroir local : 267 603 avis lus en 35 min 22 s, mémoire du conteneur au plus 571 Mio, `/tmp` au plus 1 Mio, volume `argos-sync` au plus 259 Mio puis vidé, aucun redémarrage ni arrêt par le noyau ; base `argos` de 1,9 Go et volume `argos-pgdata` de 2,9 Gio après l'amorçage ; le NAS n'est pas mesuré |

## Écarts constatés

- Le commentaire de `application.properties:79-82` impose que le téléchargement dure moins que `argos.ingestion.running-expiry` ; aucune vérification ne le garantit (AUD-PER-32).
- Ni le changement archivé `2026-11-26-rendre-ingestion-asynchrone` (`design.md`, fichier temporaire de la JVM) ni `/docs/deploiement/synology-et-pc.md` (tableau des emplacements inscriptibles, `/tmp` « en mémoire ») ne mentionnent l'interaction entre archives et tmpfs.
- EXP-12 vit dans le changement non archivé `completer-configuration-conteneurs`, dont les tâches sont cochées : EXP-18 l'ajoute sans le modifier, l'emplacement disque étant un emplacement déclaré.
- Les preuves de l'audit tiennent ; `compose.yaml:251-253` est désormais `:250-253`.

## Impact

- **Composants** (arc42 §5) : source-ingestion (`ingestion`, `ingestion.osv`) ; déploiement (`compose.yaml`).
- **Contrats d'interface** : aucun changement d'API.
- **Données et persistance** : aucune migration (V32 non utilisée) ; les conditions s'ajoutent aux requêtes existantes de `sync_run`.
- **Sécurité, confidentialité, droits** : le volume reste inscriptible par le seul utilisateur d'exécution (1001).
- **Exploitation et observabilité** : nouveau volume, tmpfs `/tmp` à 128 Mio ; journal d'un fil qui a perdu son traitement ; espace disque à prévoir (259 Mio mesurés, 3 Gio au pire, Q-2).
- **Documentation durable à mettre à jour** : fiches `collecte-avis-securite` et `exploitation-plateforme`, arc42 §6 (synchronisation), §7 (volumes), guide de déploiement.
- **ADR** : aucun nouveau ; ADR-0039 (Proposé) et ADR-0031 (Accepté) restent applicables.

## Conception requise

Complète : concurrence entre traitements, déploiement et mémoire du conteneur.

## Questions ouvertes

Q-1, Q-3 et Q-4 sont tranchées par le porteur du projet le 2026-11-29. Q-2 est close par la mesure de la tâche 2.4, faite sur le poste aux plafonds du déploiement.

| ID | Question | Réponse consignée ou statut | Destinataire |
|---|---|---|---|
| Q-1 | Quelle taille fixer au tmpfs `/tmp` du conteneur `argos`, et faut-il relever `ARGOS_MEM_LIMIT` en conséquence ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D2] : `size=128m` ; `ARGOS_MEM_LIMIT` reste à `1g` | porteur du projet |
| Q-2 | Quel espace disque prévoir pour l'amorçage (trois archives au plus) ? | répondue le 2026-12-01 par la tâche 2.4 : mesure du 2026-12-01 sur le poste, aux plafonds du déploiement (conteneur `argos` à 1 Go, `/tmp` en mémoire à 128 Mio), avec les archives OSV réelles de Maven (11 Mio), npm (213 Mio) et PyPI (37 Mio) servies par un miroir local : 267 603 avis lus en 35 min 22 s, mémoire du conteneur au plus 571 Mio, `/tmp` au plus 1 Mio, volume `argos-sync` au plus 259 Mio puis vidé, aucun redémarrage ni arrêt par le noyau ; base `argos` de 1,9 Go et volume `argos-pgdata` de 2,9 Gio après l'amorçage ; une mesure sur le NAS reste possible, non bloquante | exploitant |
| Q-3 | Garder les trois archives sur disque jusqu'à la fin de la lecture, ou lire et supprimer écosystème par écosystème, avec un curseur par écosystème et une migration (V32) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D3] : les trois archives restent sur disque jusqu'à la fin de la lecture ; lecture écosystème par écosystème écartée ; `V32` non utilisée | porteur du projet |
| Q-4 | À quelle cadence rafraîchir le traitement pendant un téléchargement ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-4 ; design.md, D4] : toutes les 5 minutes, `argos.ingestion.running-expiry` restant à `PT30M` | porteur du projet |
