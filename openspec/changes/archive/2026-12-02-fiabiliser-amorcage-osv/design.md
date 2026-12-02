# Conception : Fiabiliser l'amorçage OSV : archives sur disque et traitement tenu pendant les téléchargements

**Niveau de conception** : complète. Le changement touche le déploiement (volume, tmpfs, mémoire du conteneur) et la concurrence entre traitements de synchronisation (proposal.md, « Conception requise »).

## Contexte technique

- [EXISTANT] `ingestion.osv.LectureOsv.telecharger` crée l'archive par `Files.createTempFile("argos-osv-", ".zip")` (répertoire `java.io.tmpdir`, soit `/tmp`) puis `HttpSourceClient.telechargerVers` → `LectureBornee.copier` borne la taille. `LectureOsv.close` ferme et supprime toutes les archives.
- [EXISTANT] `OsvAdvisoryFeed.lire` télécharge, pour chaque écosystème au-delà de `argos.sources.osv.seuil-archive`, son archive avant de trier toutes les entrées (`FeedEntry.ORDER` : date de modification puis identifiant). Le curseur (`sync_cursor.position`) suit cet ordre global (COL-05).
- [EXISTANT] `compose.yaml` : service `argos` `read_only` (fragment `x-durcissement`), `tmpfs: - /tmp` sans taille, `mem_limit: ${ARGOS_MEM_LIMIT:-1g}` ; `Dockerfile` : `-XX:MaxRAMPercentage=60`.
- [EXISTANT] `SourceSynchronizer.runOnce` appelle `feed.lire(position)` (index et archives) puis enregistre chaque avis ; `SyncStore.advanceCursor` rafraîchit `heartbeat_at` à chaque avis. Avant le premier avis, rien ne rafraîchit le traitement. `startOrResume` reclasse `RETRYABLE` un `RUNNING` dont `heartbeat_at` a dépassé `argos.ingestion.running-expiry` (PT30M) puis le reprend. `advanceCursor`, `succeed`, `fail` mettent à jour `WHERE id = ?` sans condition d'état ; seule `reprendre` exige `state = 'RUNNING'`.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| EXP-18 | D1, D2 ; Compatibilité | DC-1 |
| COL-13 | D1, D3 ; Gestion des erreurs | DC-1 |
| COL-14 | D4, D5 ; Transactions | DC-2 |

## Objectifs et non-objectifs

**Objectifs :**
- Sortir les archives de la mémoire du conteneur sans élargir la racine inscriptible au-delà d'emplacements déclarés (EXP-12 de `completer-configuration-conteneurs`).
- Garantir qu'un seul fil écrit dans un traitement de synchronisation.

**Non-objectifs :**
- Réduire la taille des archives ou leur nombre : les trois archives restent sur disque jusqu'à la fin de la lecture [DÉCISION — porteur du projet, 2026-11-29, Q-3].
- Changer l'expiration de 30 minutes, ou relever `ARGOS_MEM_LIMIT` (1 Gio) [DÉCISION — porteur du projet, 2026-11-29, Q-1 et Q-4].

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| source-ingestion (`ingestion.osv`) | Écrire les archives dans `argos.sources.osv.repertoire-archives`, nettoyer les restes au démarrage d'une lecture, rafraîchir le traitement pendant le téléchargement | Écrire une archive dans `java.io.tmpdir` | modifié |
| source-ingestion (`ingestion`) | Rafraîchissement pendant `feed.lire`, garde `RUNNING` sur curseur, réussite et échec, arrêt du fil non propriétaire | Marquer un traitement qu'il ne possède plus | modifié |
| Déploiement (`compose.yaml`, `Dockerfile`) | Volume nommé monté sur le répertoire des archives, propriété 1001 ; tmpfs `/tmp` à 128 Mio | Rendre inscriptible un autre chemin de la racine ; relever `ARGOS_MEM_LIMIT` | modifié |

```mermaid
flowchart LR
    subgraph argos["conteneur argos «Container» (mem_limit 1 Gio)"]
        jvm["JVM, tas 60 %"]
        tmp["tmpfs /tmp, 128 Mio"]
    end
    vol[("volume argos-sync «volume» (disque)")]
    jvm -- "archives all.zip (COL-13)" --> vol
    jvm -- "fichiers temporaires de la JVM et de Vert.x" --> tmp
```

**DC-1** — Organigramme à stéréotypes C4, cible. Question : où vont les archives d'amorçage, et qu'est-ce qui est compté dans le plafond mémoire ? Exigences : EXP-18-S1, S2 ; COL-13-S1. Explication : le tmpfs reste dans le plafond mais borné ; les archives, seules écritures volumineuses, vont sur un volume disque hors du groupe de contrôle mémoire.

## Modèle de domaine et invariants

- **INV-1** Aucune archive OSV n'est écrite hors de `argos.sources.osv.repertoire-archives`.
- **INV-2** À la fermeture d'une lecture, le répertoire ne contient plus d'archive de cette lecture ; au début d'une lecture, il ne contient plus d'archive d'une lecture précédente de la même source.
- **INV-3** Toute écriture d'un fil dans `sync_run` (rafraîchissement, curseur, réussite, échec) porte `AND state = 'RUNNING'` ; une écriture qui ne touche aucune ligne signifie que le fil a perdu son traitement.

## Traitements et interactions

```mermaid
sequenceDiagram
    participant Sync as SourceSynchronizer
    participant Feed as OsvAdvisoryFeed et LectureOsv
    participant Store as SyncStore
    participant Base as PostgreSQL
    Sync->>Feed: lire(position, rappel de progression)
    loop toutes les 5 minutes pendant index et téléchargements
        Feed->>Sync: progression
        Sync->>Store: rafraichir(runId)
        Store->>Base: UPDATE sync_run SET heartbeat_at WHERE id AND state RUNNING
        alt aucune ligne mise à jour
            Store-->>Sync: traitement perdu
            Sync-->>Feed: interruption de la lecture, archives supprimées
        end
    end
    loop chaque avis
        Sync->>Store: advanceCursor(source, position, runId)
        alt traitement plus RUNNING
            Store-->>Sync: TraitementPerdu, transaction annulée
        end
    end
    Sync->>Store: succeed(runId) WHERE state RUNNING
    alt aucune ligne
        Sync-->>Sync: journal WARN, pas de bilan SUCCEEDED
    end
```

**DC-2** — Diagramme de séquence UML, cible. Question : comment un fil qui a perdu son traitement cesse-t-il d'écrire ? Exigences : COL-14-S1, S2. Explication : le rafraîchissement, appelé par un rappel de progression de la lecture, garde le traitement vivant pendant les téléchargements ; toute écriture porte la garde `RUNNING`, et son échec arrête le fil comme le fait déjà `reprendre`.

## États et transitions

Non applicable : les états de `sync_run` (`RUNNING`, `RETRYABLE`, `SUCCEEDED`, `FAILED`) ne changent pas ; seules des gardes s'ajoutent aux transitions existantes.

## Contrats d'interface

Non applicable : aucune API modifiée. Réglages :

| Réglage | Valeur | Statut |
|---|---|---|
| `argos.sources.osv.repertoire-archives` (nouveau) | `/var/lib/argos/sync` dans l'image | [PROPOSITION] |
| intervalle de rafraîchissement pendant la lecture (nouveau, nom proposé `argos.ingestion.heartbeat-interval`) | `PT5M` | valeur : [DÉCISION — porteur du projet, 2026-11-29, Q-4] ; nom : [PROPOSITION] |
| `argos.ingestion.running-expiry` (existant) | `PT30M`, inchangé | [DÉCISION — porteur du projet, 2026-11-29, Q-4] |
| `tmpfs` du service `argos` (`compose.yaml`) | `/tmp:size=128m` | [DÉCISION — porteur du projet, 2026-11-29, Q-1] |
| `ARGOS_MEM_LIMIT` (existant) | `1g`, inchangé | [DÉCISION — porteur du projet, 2026-11-29, Q-1] |

Le démarrage refuse un intervalle de rafraîchissement supérieur ou égal à `argos.ingestion.running-expiry` [PROPOSITION].

## Persistance et intégrité

Aucune migration : `V32` non utilisée, la lecture écosystème par écosystème et son curseur par écosystème étant écartés [DÉCISION — porteur du projet, 2026-11-29, Q-3]. Les gardes s'ajoutent aux requêtes `UPDATE sync_run` existantes.

## Transactions, concurrence et idempotence

- `advanceCursor` est appelé en `MANDATORY` dans la transaction de l'avis : si la garde échoue, `TraitementPerdu` annule la transaction, donc l'avis et le curseur, ce qui reste sans perte (l'avis est rejoué par le propriétaire, upsert par empreinte, COL-03 et COL-10).
- `succeed` et `fail` renvoient le nombre de lignes ; zéro signifie perte du traitement et aucun bilan n'est publié pour ce fil.
- Le nettoyage des restes (INV-2) se fait sous le traitement `RUNNING` de la source, donc sans lecture concurrente de la même source (COL-12).

## Sécurité et isolation

Volume propriété de l'utilisateur 1001, monté seulement dans `argos`. Les noms d'entrée des archives ne servent toujours pas de chemin (`LectureOsv`).

## Gestion des erreurs et reprise

- Volume plein : `IOException` pendant la copie, archive indisponible, avis lus par l'API (comportement actuel de `LectureOsv.telecharger`), fichier partiel supprimé.
- Arrêt brutal : l'archive reste sur le volume persistant (contrairement au tmpfs) ; la lecture suivante la supprime (COL-13-S3).

## Observabilité

Journal `WARN` « traitement perdu » (source, run) quand une garde échoue ; journal `INFO` du nombre d'archives nettoyées. Relevé `docker stats` et occupation de `/tmp` pendant un amorçage consignés dans le guide (tâche 2.4).

## Performance et stratégie de mesure

Aucune cible chiffrée dans les sources. Mesure : `docker stats` du conteneur `argos` pendant un amorçage complet, occupation du tmpfs `/tmp` (sous 128 Mio), espace occupé par le volume (`du`) au plus fort. Résultat : mesure du 2026-12-01 sur le poste, aux plafonds du déploiement (conteneur `argos` à 1 Go, `/tmp` en mémoire à 128 Mio), avec les archives OSV réelles de Maven (11 Mio), npm (213 Mio) et PyPI (37 Mio) servies par un miroir local : 267 603 avis lus en 35 min 22 s, mémoire du conteneur au plus 571 Mio, `/tmp` au plus 1 Mio, volume `argos-sync` au plus 259 Mio puis vidé, aucun redémarrage ni arrêt par le noyau ; base `argos` de 1,9 Go et volume `argos-pgdata` de 2,9 Gio après l'amorçage (Q-2) ; consigné dans `/docs/deploiement/synology-et-pc.md`.

## Compatibilité, migration et retour arrière

- Ajout d'un volume nommé : `docker compose up -d` le crée ; aucune donnée à migrer, aucune migration de base (`V32` non utilisée).
- Tmpfs `/tmp` fixé à 128 Mio : une écriture temporaire de la JVM ou de Vert.x au-delà échoue (`No space left on device`) ; l'usage réel de `/tmp` est relevé pendant l'amorçage (tâche 2.4) et signalé au porteur s'il approche 128 Mio. `ARGOS_MEM_LIMIT` reste à 1 Gio : le tmpfs compte au plus 128 Mio dans ce plafond.
- Prévoir l'espace disque de trois archives : 259 Mio mesurés pour Maven, npm et PyPI (Q-2), 3 Gio au pire (plafond d'une archive : 1 Gio).
- Retour arrière : retirer le réglage, l'archive revient dans `java.io.tmpdir` ; retirer la taille du tmpfs.

## Décisions, alternatives et compromis

### D1 — Réglage dédié plutôt que `java.io.tmpdir`

- **Statut** : [PROPOSITION]
- **Choix** : propriété `argos.sources.osv.repertoire-archives`, utilisée par `LectureOsv`.
- **Justification** : seules les archives sont volumineuses ; déplacer tout `java.io.tmpdir` sur disque ralentirait les petits fichiers de Vert.x et mélangerait leur nettoyage.
- **Alternatives écartées** : `-Djava.io.tmpdir` vers le volume — plus simple, mais tous les fichiers temporaires deviennent persistants et doivent être nettoyés.
- **Compromis** : un réglage de plus.
- **ADR** : non : décision locale.

### D2 — Volume nommé et tmpfs dimensionné

- **Statut** : [PROPOSITION] ; taille du tmpfs et plafond mémoire : [DÉCISION — porteur du projet, 2026-11-29, Q-1]
- **Choix** : volume nommé `argos-sync` monté sur le répertoire des archives ; `tmpfs: - /tmp:size=128m` ; `mem_limit: ${ARGOS_MEM_LIMIT:-1g}` inchangé.
- **Justification** : critère de sortie du sprint 1 ; compatible avec la racine en lecture seule (EXP-12) ; tas (60 % de 1 Gio) et tmpfs (128 Mio au plus) tiennent ensemble dans le plafond.
- **Alternatives écartées** : tmpfs agrandi et `mem_limit` relevé — consomme la mémoire du NAS pour un usage ponctuel, écarté par le porteur (Q-1).
- **Compromis** : espace disque à prévoir (Q-2, mesuré le 2026-12-01) ; un fichier temporaire de plus de 128 Mio échoue.
- **ADR** : non : décision locale de déploiement (ADR-0026, Accepté, reste le cadre).

### D3 — Trois archives gardées jusqu'à la fin de la lecture

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-3]
- **Choix** : garder le modèle actuel, sur disque : les trois archives restent dans `argos.sources.osv.repertoire-archives` jusqu'à la fin de la lecture.
- **Justification** : la lecture écosystème par écosystème romprait l'ordre global des avis qui fonde le curseur (COL-05) ; il faudrait un curseur par écosystème, donc un nouveau modèle de curseur.
- **Alternatives écartées** (porteur, 2026-11-29) : lecture et suppression écosystème par écosystème avec curseur par écosystème — migration (`V32`, non utilisée) et refonte de `SyncStore`.
- **Compromis** : jusqu'à trois archives sur disque au plus fort (259 Mio mesurés, 3 Gio au pire, Q-2).
- **ADR** : non : décision locale.

### D4 — Rafraîchissement par rappel de progression

- **Statut** : [PROPOSITION] ; cadence : [DÉCISION — porteur du projet, 2026-11-29, Q-4]
- **Choix** : `AdvisoryFeed.lire` reçoit un rappel ; `LectureBornee.copier` et la lecture des index l'appellent au plus une fois toutes les 5 minutes (intervalle réglé, `PT5M`), soit six rafraîchissements par expiration de 30 minutes ; le rappel exécute `SyncStore.rafraichir(runId)`.
- **Justification** : aucun fil supplémentaire ; le rafraîchissement cesse naturellement si la lecture est bloquée.
- **Alternatives écartées** : tâche périodique tant que la lecture est ouverte — garde vivant un traitement dont la lecture est bloquée sans progrès ; allonger l'expiration — retarde la reprise d'un traitement vraiment arrêté ; l'expiration reste à 30 minutes (Q-4).
- **Compromis** : une lecture bloquée sans aucun octet reçu laisse expirer le traitement, ce qui est voulu (délai `argos.sources.http-timeout`).
- **ADR** : non : décision locale.

### D5 — Garde `RUNNING` sur toutes les écritures du fil

- **Statut** : [PROPOSITION]
- **Choix** : `AND state = 'RUNNING'` sur `rafraichir`, la mise à jour de `heartbeat_at` d'`advanceCursor`, `succeed` et `fail` ; zéro ligne → arrêt du fil.
- **Justification** : même règle que `reprendre` ; empêche le premier fil d'écraser le traitement repris.
- **Alternatives écartées** : jeton de propriété (colonne `owner`) — migration pour un gain nul tant qu'un seul traitement `RUNNING` existe par source.
- **Compromis** : un avis peut être enregistré puis annulé par le fil perdu ; il est rejoué sans doublon.
- **ADR** : non : décision locale.

## Risques

- Tmpfs de 128 Mio trop bas → écriture temporaire refusée ; atténuation : relevé de l'usage de `/tmp` pendant l'amorçage (tâche 2.4), signalé au porteur s'il approche la taille.
- Volume plein sur le NAS → avis lus par l'API, amorçage lent mais sans arrêt.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

- D5 : un traitement expiré repris sous le même identifiant garderait l'état `RUNNING`, et la garde ne distinguerait pas le premier fil du nouveau (COL-14-S2). `SyncStore.startOrResume` clôt donc le traitement `RUNNING` expiré (`FAILED`, motif « traitement expiré, remplacé par un nouveau lancement ») et le lancement en ouvre un autre, qui reprend depuis le curseur ; la reprise au démarrage (`RETRYABLE`, aucun fil vivant) garde son identifiant. [DÉCISION — porteur du projet, 2026-12-01]

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| COL-13-S1, S2, S3 | intégration | `ingestion/osv/OsvAdvisoryFeedTest` (cas ajoutés, répertoire de test) | à écrire |
| COL-14-S1 | intégration | `chain/ResilienceTest` ou `signal/SynchronisationPlanifieeTest` (téléchargement simulé lent, expiration et intervalle réduits par propriété de test dans le même rapport 1/6) | à écrire |
| COL-14-S2 | intégration | test de `SyncStore` : traitement repris, écritures du premier fil sans effet | à écrire |
| EXP-18-S1 | commande | `docker inspect` : montage du volume, `Tmpfs` `/tmp` avec `size=128m` | à exécuter |
| EXP-18-S2 | mesure | amorçage sur le NAS, `docker stats`, aucun arrêt par le noyau | à exécuter |
| EXP-18-S3 | commande | écriture au-delà de la taille du tmpfs dans le conteneur : `No space left on device` | à exécuter |

## Documentation durable impactée

- `/docs/specifications/collecte-avis-securite.md` (COL-13, COL-14) et `/docs/specifications/exploitation-plateforme.md` (EXP-18).
- arc42 §6 (synchronisation d'une source), §7 (volumes du conteneur `argos`) ; `/docs/deploiement/synology-et-pc.md` (tableau des emplacements inscriptibles, espace disque d'amorçage) ; commentaire de `application.properties:79-82`.

## Questions ouvertes

Q-1, Q-3 et Q-4 sont tranchées (proposal.md ; D2, D3, D4). Q-2 (espace disque d'amorçage) est close par la mesure de la tâche 2.4 : 259 Mio, 3 Gio au pire.
