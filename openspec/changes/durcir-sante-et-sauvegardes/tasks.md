# Tâches : Réserver le détail de santé, chiffrer les sauvegardes et construire l'IHM sans scripts d'installation

## 1. Décisions préalables

- [x] 1.1 Faire trancher Q-1 (chiffrement, outil, garde de la clé), Q-2 (port du contrôle détaillé) et Q-3 (anciennes archives en clair) par le porteur — tranchées le 2026-11-29 : chiffrement par le script avec une clé publique age, clé privée hors du NAS, GnuPG et Hyper Backup écartés (design.md, D2) ; détail servi sur le port publié à l'administrateur plateforme, port séparé écarté (D1) ; anciennes archives laissées à la rotation (D5) — couvre AUD-SEC-07, AUD-SEC-36, EXP-19, EXP-20 — vérification : réponses datées dans proposal.md

## 2. Santé publique sans détail (AUD-SEC-36)

- [x] 2.1 Déplacer les contrôles `SanteSources`, `SanteEnvoiAlertes`, `SantePasserelleIa`, `SanteTaches` (et le `@Readiness` d'`EnvoiAlertes`) dans le groupe détaillé ; chemins publics réduits à `/q/health/live` et `/q/health/ready` ; groupe et autres chemins de santé sous la politique `admin-plateforme` (D1) — couvre AUD-SEC-36, EXP-19-S1, S3, S4, EXP-15-S1, S2, S3 — vérification : `observabilite/MetriquesEtSanteTest` et `api/comptes/CheminsPublicsTest` (cas ajoutés et adaptés) passent : réponse anonyme sans donnée d'exploitation, 401 et 403 sur le détail, détail servi à l'administrateur plateforme — groupe `exploitation` (`observabilite.SanteDetaillee`), registre de groupe pour les contrôles des tâches
- [x] 2.2 Disponibilité anonyme toujours 503 base injoignable ; `HEALTHCHECK`, e2e et mesure p95 inchangés — couvre EXP-19-S2, EXP-15-S4 — vérification : `observabilite/BaseInjoignableTest` passe ; `docker compose up -d` : `argos` `healthy` — `BaseInjoignableTest` passe (2026-11-29) ; `HEALTHCHECK`, e2e et mesure p95 lisent `/q/health/ready`, resté public et inchangé ; démarrage d'une pile complète non rejoué (pile du porteur en service)
- [x] 2.3 Fiche `/docs/specifications/exploitation-plateforme.md` (EXP-19, EXP-15 modifiée, ligne « `/q/health` reste public » révisée) ; arc42 §8.6 — couvre EXP-19, EXP-15 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Sauvegardes chiffrées (AUD-SEC-07)

- [x] 3.1 age : vérifier la licence (BSD-3-Clause) et la provenance du binaire, puis choisir et mettre en place son mode d'exécution dans le tube de sauvegarde et de restauration — image `postgres` complétée ou conteneur dédié — sans affaiblir le durcissement du service (EXP-12, EXP-16) ; consigner licence, version et mode retenu dans le guide de déploiement (D2) — couvre AUD-SEC-07, EXP-20 — vérification : `age --version` exécuté là où le script l'appelle ; `node scripts/verifier-configuration.mjs` sans erreur si `compose.yaml` change — licence BSD-3-Clause et version 1.3.2 relevées dans le paquet Alpine 3.24 (`apk info`) ; conteneur dédié `argos-age` (service `age`, profil `outils`, sans réseau, `x-durcissement`), l'image `postgres` restant inchangée ; consigné dans le guide (« Clé de chiffrement »)
- [x] 3.2 `scripts/sauvegarder-base.sh` et `scripts/sauvegarde-commun.sh` : clé publique age obligatoire (`ARGOS_BACKUP_CLE_PUBLIQUE`), arrêt si age est absent, chiffrement par age dans le tube avant le fichier partiel, archives `<base>-<horodatage>.sql.gz.age`, contrôle d'intégrité sur le flux en clair (D2, D3, INV-3, INV-4) — couvre AUD-SEC-07, EXP-20-S1, S2 — vérification : `scripts/essai-sauvegarde-restauration.sh` étendu (paire de clés de test générée) : archive illisible sans la clé privée, aucune archive écrite sans clé configurée, sauvegardes existantes conservées — flux en clair contrôlé par un tube nommé hors du dossier des sauvegardes ; somme SHA-256 de l'archive chiffrée à côté d'elle ; `scripts/essai-sauvegarde-restauration.sh` réussi le 2026-11-29 (pile isolée, PC Windows)
- [x] 3.3 Rotation commune : `*.sql.gz` et `*.sql.gz.age` d'une base comptés ensemble par l'horodatage du nom, `ARGOS_BACKUP_KEEP` (14) inchangé (D5, INV-5) — couvre AUD-SEC-07, EXP-20-S5 — vérification : `scripts/essai-sauvegarde-restauration.sh` étendu : avec des archives en clair préexistantes, après `KEEP` sauvegardes chiffrées il ne reste aucune archive en clair de la base — sommes SHA-256 supprimées avec leur archive ; essai réussi le 2026-11-29
- [x] 3.4 `scripts/restaurer-base.sh` : déchiffrement par age avec la clé privée fournie à l'exécution, jamais lue depuis `.env`, arrêt avant toute recréation de base sans la bonne clé ; lecture des anciennes archives `.sql.gz` en clair tant qu'elles existent (D2, D5) — couvre AUD-SEC-07, EXP-20-S3, S4, S5 — vérification : exercice de restauration avec clé (compte et espaces retrouvés), sans clé (code non nul, base intacte) et d'une archive en clair, consigné dans `/docs/deploiement/recette-poste.md` — preuve : `scripts/restaurer-base.sh` déchiffre par age avec la clé privée donnée en second argument (montée en lecture seule, jamais lue depuis `.env`), vérifie toutes les archives, déchiffrement complet compris, avant d'arrêter quoi que ce soit ou de recréer une base, et lit les archives `.sql.gz` en clair sans clé ; `scripts/essai-sauvegarde-restauration.sh` rejoué le 2026-12-09 sur une pile jetable (projet Compose et volumes propres, clés d'essai) : « Essai réussi », aucun échec, un contrôle de permissions non vérifié (système de fichiers sans modes POSIX) ; avec la clé : contenus `argos` et `keycloak` égaux à la sauvegarde, objets sous le propriétaire, rejeu sans doublon ; sans clé et avec une autre clé : code non nul, rien arrêté, base intacte ; archive en clair restaurée sans clé ; archive tronquée et erreur de rechargement : base intacte ; la pile installée (ports 8088 et 8180) n'a pas été touchée. L'exercice sur l'installation complète et sur le NAS (R-6b) reste à jouer par le porteur
- [x] 3.5 `.env.example` (`ARGOS_BACKUP_CLE_PUBLIQUE`, destinataire age), guide `/docs/deploiement/synology-et-pc.md` (age, génération de la paire de clés, garde de la clé privée hors du NAS, restauration, anciennes archives en clair laissées à la rotation pendant 14 sauvegardes), fiche `exploitation-plateforme` (EXP-20, Q-2 de la fiche fermée par la décision du 2026-11-29) — couvre EXP-20 — vérification : `node scripts/verifier-configuration.mjs` et `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.6 Proposer au porteur l'ADR candidat (D2) ; s'il le demande : ADR « Chiffrement et garde de la clé des sauvegardes » au statut Proposé, index `/docs/architecture/arc42/09-decisions.md` et `docs/architecture/adr/README.md` ; arc42 §7 (sauvegarde chiffrée) dans tous les cas — vérification : `node scripts/verifier-docs.mjs` sans erreur — proposé au porteur le 2026-11-29 : pas d'ADR maintenant ; arc42 §7 (sauvegarde chiffrée) mis à jour

## 4. Image sans scripts d'installation npm (AUD-DEP-32, outillage sans exigence)

- [x] 4.1 `Dockerfile:11` : `RUN npm ci --ignore-scripts --no-audit --no-fund`, commentaire aligné sur `.github/workflows/integration-continue.yml:24` ; arc42 §8.12 si la règle y figure (D4) — couvre AUD-DEP-32 — vérification : `docker build .` réussit et l'IHM est servie par l'image ; `node scripts/verifier-docs.mjs` sans erreur — `docker build .` réussi le 2026-11-29 (étape `npm ci --ignore-scripts`), ressources de l'IHM présentes dans l'application de l'image (`META-INF/resources`) ; arc42 §8.12 complété

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement — vérification : `openspec validate durcir-sante-et-sauvegardes --strict` réussit
- [x] 5.2 CI locale serveur, IHM et outils, e2e, et `archgate check` — vérification : tout est vert — preuve (2026-12-09) : `mvn -B -f argos-server/pom.xml clean verify` vert (1822 tests, 0 échec, 1 ignoré) et `node scripts/verifier-couverture-modules.mjs` ; `npm --prefix argos-ui test` (286 verts), `typecheck`, `build` ; `npm --prefix argos-desktop run check` (128 verts) ; `npm --prefix e2e run typecheck` ; `node --test scripts/*.test.mjs` (181 verts), `verifier-docs`, `inventaires-docs`, `verifier-nommage`, `verifier-configuration` ; `openspec validate durcir-sante-et-sauvegardes --strict` et `--specs --strict` (20 sur 20) ; `archgate check` sans violation. Le parcours e2e n'est pas rejoué en local (il occupe les ports 8090, 8099, 8180 et 5173, dont le 8180 de la pile installée) : il relève du job « E2E et accessibilité sur l'image construite » de la CI de la pull request

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| EXP-19 | EXP-19-S1 | D1 / DC-1 | 2.1 | `observabilite/MetriquesEtSanteTest.exp19S1DisponibiliteSansDonneeDExploitation` | passe (2026-11-29) |
| EXP-19 | EXP-19-S2 | D1, INV-2 | 2.2 | `observabilite/BaseInjoignableTest` | passe (2026-11-29) |
| EXP-19 | EXP-19-S3 | D1 / DC-1 | 2.1 | `observabilite/MetriquesEtSanteTest.exp19S3DetailRefuse`, `api/comptes/CheminsPublicsTest` | passe (2026-11-29) |
| EXP-19 | EXP-19-S4 | D1 / DC-1 | 2.1 | `observabilite/MetriquesEtSanteTest.exp15S1SourceDegradeeServeurDisponible` (détail lu par l'administratrice plateforme) | passe (2026-11-29) |
| EXP-15 | EXP-15-S1 | D1 | 2.1 | `observabilite/MetriquesEtSanteTest` | passe (2026-11-29) |
| EXP-15 | EXP-15-S2 | D1 | 2.1 | `observabilite/MetriquesEtSanteTest` | passe (2026-11-29) |
| EXP-15 | EXP-15-S3 | D1 | 2.1 | `observabilite/MetriquesEtSanteTest` | passe (2026-11-29) |
| EXP-15 | EXP-15-S4 | INV-2 | 2.2 | `observabilite/BaseInjoignableTest` | passe (2026-11-29) |
| EXP-20 | EXP-20-S1 | D2, D3 / DC-2 | 3.1, 3.2 | `scripts/essai-sauvegarde-restauration.sh` | réussi (2026-11-29, pile isolée) |
| EXP-20 | EXP-20-S2 | D2 / DC-2 | 3.2 | `scripts/essai-sauvegarde-restauration.sh` | réussi (2026-11-29, pile isolée) |
| EXP-20 | EXP-20-S3 | D2 | 3.4 | `scripts/essai-sauvegarde-restauration.sh` ; recette R-6b de `recette-poste.md` | réussi sur bases d'essai (2026-11-29) ; installation complète du NAS : `recetter-deploiement-nas-et-postes` (1.3) |
| EXP-20 | EXP-20-S4 | D2 | 3.4 | `scripts/essai-sauvegarde-restauration.sh` (sans clé, autre clé) | réussi (2026-11-29, pile isolée) |
| EXP-20 | EXP-20-S5 | D5 / DC-2 | 3.3, 3.4 | `scripts/essai-sauvegarde-restauration.sh` (rotation commune, archive en clair restaurée) | réussi (2026-11-29, pile isolée) |
| — (AUD-DEP-32) | — | D4 | 4.1 | `docker build .` | réussi (2026-11-29) |

## Recette sur le NAS

- tâches 3.4 et 5.2 cochées (2026-12-09) : la restauration chiffrée est prouvée sur une pile jetable (`scripts/essai-sauvegarde-restauration.sh`, 2026-11-29 puis 2026-12-09) et la CI locale est consignée en 5.2 ;
- l'exercice R-6b de `/docs/deploiement/recette-poste.md` sur l'installation complète du NAS est porté par le changement [`recetter-deploiement-nas-et-postes`](/openspec/changes/recetter-deploiement-nas-et-postes/tasks.md), tâche 1.3 [DÉCISION — décision du porteur du projet, 2026-12-09]. Le rétablissement et l'exécution continue de l'essai de sauvegarde relèvent de AUD-TST-34 et du changement [`prouver-sauvegarde-restauration`](/openspec/changes/archive/2026-12-09-prouver-sauvegarde-restauration/proposal.md).

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive durcir-sante-et-sauvegardes`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/durcir-sante-et-sauvegardes/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
