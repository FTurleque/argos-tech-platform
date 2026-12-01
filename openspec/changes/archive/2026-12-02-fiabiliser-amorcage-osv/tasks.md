# Tâches : Fiabiliser l'amorçage OSV : archives sur disque et traitement tenu pendant les téléchargements

## 1. Décisions préalables

- [x] 1.1 Faire trancher Q-1 (taille du tmpfs `/tmp`, `ARGOS_MEM_LIMIT`), Q-3 (trois archives sur disque ou lecture par écosystème) et Q-4 (cadence de rafraîchissement) par le porteur — tranchées le 2026-11-29 : tmpfs `size=128m`, `ARGOS_MEM_LIMIT` à `1g` (design.md, D2) ; trois archives sur disque jusqu'à la fin de la lecture, `V32` non utilisée (D3) ; rafraîchissement toutes les 5 minutes, expiration `PT30M` (D4) — couvre AUD-PER-30, AUD-PER-32, EXP-18, COL-13, COL-14 — vérification : réponses datées dans proposal.md

## 2. Archives hors de la mémoire du conteneur (AUD-PER-30)

- [x] 2.1 Réglage `argos.sources.osv.repertoire-archives` lu par `LectureOsv`, création du répertoire, suppression des archives restantes au début d'une lecture (D1, INV-1, INV-2) — couvre AUD-PER-30, COL-13-S1, S2, S3 — vérification : `ingestion/osv/OsvAdvisoryFeedTest` (cas ajoutés) passe ; aucune archive dans `java.io.tmpdir`
- [x] 2.2 `Dockerfile` : répertoire des archives créé et propriété de 1001 ; `compose.yaml` : volume nommé monté sur ce répertoire, `tmpfs: - /tmp:size=128m`, `mem_limit: ${ARGOS_MEM_LIMIT:-1g}` inchangé (D2) — couvre AUD-PER-30, EXP-18-S1, S3 — vérification : `docker inspect` (montage, `Tmpfs` `/tmp` à `size=128m`) ; écriture de plus de 128 Mio dans `/tmp` refusée (`No space left on device`) ; `node scripts/verifier-configuration.mjs` sans erreur — vérifié le 2026-11-29 : `docker compose config` (volume `argos-sync` sur `/var/lib/argos/osv`, `/tmp:size=128m`) ; image construite lancée en lecture seule avec le même tmpfs et un volume neuf : répertoire `argos:argos` 0700 inscriptible par 1001, `dd` de 200 Mio dans `/tmp` refusé (`No space left on device`) ; `node scripts/verifier-configuration.mjs` sans erreur
- [x] 2.3 Commentaire de `application.properties:79-84` mis à jour (emplacement disque, trois archives gardées jusqu'à la fin de la lecture, nettoyage, rafraîchissement toutes les 5 minutes sous l'expiration de 30 minutes) — couvre AUD-PER-30 — vérification : relecture — emplacement, archives et nettoyage écrits le 2026-11-29 (sprint 1) ; la phrase sur le rafraîchissement s'écrit avec la tâche 3.1 (AUD-PER-32, sprint 3), le commentaire décrivant d'ici là le comportement en place
- [x] 2.4 Mesure de l'exploitant (Q-2) : amorçage complet sur le NAS (ou poste aux mêmes plafonds : 1 Gio, tmpfs 128 Mio) avec relevé `docker stats`, occupation de `/tmp` et espace occupé par le volume au plus fort (environ 3 Gio attendus) ; résultats et espace disque à prévoir dans `/docs/deploiement/synology-et-pc.md` (tableau des emplacements inscriptibles compris) ; occupation de `/tmp` proche de 128 Mio signalée au porteur — couvre AUD-PER-30, EXP-18-S2, Q-2 — vérification : relevé daté consigné, aucun arrêt par le noyau, Q-2 close dans proposal.md avec la valeur mesurée — état (2026-12-01) : relevé consigné (proposal.md, design.md, guide de déploiement), aucun arrêt par le noyau, Q-2 close (259 Mio mesurés) ; mesure faite sur le poste aux mêmes plafonds, pas sur le NAS
- [x] 2.5 Fiche `/docs/specifications/exploitation-plateforme.md` (EXP-18) et `/docs/specifications/collecte-avis-securite.md` (COL-13), statuts [PROPOSITION] avec lien vers ce changement — couvre EXP-18, COL-13 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Traitement tenu et propriétaire (AUD-PER-32)

- [x] 3.1 Rappel de progression dans `AdvisoryFeed.lire`, appelé par la lecture des index et `LectureBornee.copier` au plus une fois par intervalle ; réglage de l'intervalle à `PT5M` (`argos.ingestion.running-expiry` inchangé à `PT30M`), démarrage refusé si l'intervalle n'est pas plus court que l'expiration ; `SyncStore.rafraichir(runId)` gardé par `state = 'RUNNING'` (D4) — couvre AUD-PER-32, COL-14-S1 — vérification : test avec téléchargement simulé lent, expiration et intervalle réduits dans le même rapport : le traitement reste `RUNNING`, un lancement de l'exploitant reçoit 409 — vérifié le 2026-11-30 : `chain/TraitementTenuTest.col14S1LectureLongueGardeLeTraitement` (lecture de 40 minutes simulée par l'horloge, intervalle ramené à zéro, 409 et lancement planifié ignoré) ; `ingestion/osv/OsvAdvisoryFeedTest.laProgressionSuitLaReceptionDeLIndexEtDeLArchive` ; `ingestion/SyncRecoveryTest` (démarrage refusé)
- [x] 3.2 Garde `state = 'RUNNING'` sur `advanceCursor`, `succeed`, `fail` ; `TraitementPerdu` et arrêt du fil, journal `WARN` (D5, INV-3) — couvre AUD-PER-32, COL-14-S2 — vérification : test de `SyncStore` et de `SourceSynchronizer` : après reprise par un autre lancement, état et curseur inchangés par le premier fil ; tests existants d'ingestion (`chain/ResilienceTest`, `signal/SynchronisationPlanifieeTest`) passent — vérifié le 2026-11-30 : `chain/TraitementTenuTest.col14S2…` (fil remplacé et marque de vie refusée) ; `chain/ResilienceTest`, `chain/SynchronisationPlanifieeTest`, `signal/SynchronisationPlanifieeTest` verts ; un traitement expiré est clos et remplacé (design.md, « Écarts »)
- [x] 3.3 Fiche `/docs/specifications/collecte-avis-securite.md` (COL-14) ; arc42 §6 (séquence de synchronisation) et diagramme correspondant, inventaire `/docs/architecture/diagrams/README.md` si un diagramme change — couvre COL-14 — vérification : `node scripts/verifier-docs.mjs` sans erreur — vérifié le 2026-11-30 : fiche `collecte-avis-securite` (COL-14, DF-COL-1), arc42 §6.3 (diagramme validé par l'outil Mermaid, non inventorié) ; `verifier-docs.mjs` sans erreur

## 4. Documentation d'architecture

- [x] 4.1 arc42 §7 (volume du conteneur `argos`, tmpfs borné) et §5 (ligne source-ingestion : emplacement des archives) — couvre AUD-PER-30, EXP-18 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement — vérification : `openspec validate fiabiliser-amorcage-osv --strict` réussit — vérifié le 2026-11-30 : `openspec validate fiabiliser-amorcage-osv --strict` réussi
- [x] 5.2 CI locale serveur et outils, `archgate check`, démarrage de la pile `docker compose up -d` : `argos` `healthy` — vérification : tout est vert — état (2026-12-01) : `mvn -B -f argos-server/pom.xml clean verify` réussit (1 551 tests, 0 échec, 1 ignoré, 4 tests d'intégration, PMD et seuils JaCoCo tenus) ; `node --test scripts/*.test.mjs "e2e/performance/*.test.mjs"` 106/106, `verifier-docs`, `verifier-nommage`, `verifier-configuration` sans erreur, `archgate check` sans violation ; pile `docker compose --profile idp-local up -d` démarrée sur le projet isolé « argos-exercice » le 2026-12-01 : `argos` `healthy`

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| COL-13 | COL-13-S1 | D1, D3 / DC-1 | 2.1 | `ingestion/osv/OsvAdvisoryFeedTest.col13S1ArchiveEcriteDansLeRepertoireConfigure` | passe (2026-11-29) |
| COL-13 | COL-13-S2 | D1 | 2.1 | `ingestion/osv/OsvAdvisoryFeedTest.unIndexIllisibleApresLArchiveFermeEtSupprimeLArchive` | passe (2026-11-29) |
| COL-13 | COL-13-S3 | INV-2 | 2.1 | `ingestion/osv/OsvAdvisoryFeedTest.col13S3ArchiveLaisseeParUnArretBrutalSupprimee` | passe (2026-11-29) |
| COL-14 | COL-14-S1 | D4 / DC-2 | 3.1 | test de synchronisation à téléchargement lent | passe (2026-11-30) |
| COL-14 | COL-14-S2 | D5 / DC-2 | 3.2 | test de `SyncStore` et `SourceSynchronizer` | passe (2026-11-30) |
| EXP-18 | EXP-18-S1 | D2 / DC-1 | 2.2 | `docker inspect` | à exécuter |
| EXP-18 | EXP-18-S2 | D2 / DC-1 | 2.4 | relevé `docker stats` pendant l'amorçage | à exécuter |
| EXP-18 | EXP-18-S3 | D2 | 2.2 | écriture au-delà de la taille du tmpfs | à exécuter |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive fiabiliser-amorcage-osv`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/fiabiliser-amorcage-osv/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
