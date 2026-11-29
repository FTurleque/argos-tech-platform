# Tâches : Réserver le détail de santé, chiffrer les sauvegardes et construire l'IHM sans scripts d'installation

## 1. Décisions préalables

- [x] 1.1 Faire trancher Q-1 (chiffrement, outil, garde de la clé), Q-2 (port du contrôle détaillé) et Q-3 (anciennes archives en clair) par le porteur — tranchées le 2026-11-29 : chiffrement par le script avec une clé publique age, clé privée hors du NAS, GnuPG et Hyper Backup écartés (design.md, D2) ; détail servi sur le port publié à l'administrateur plateforme, port séparé écarté (D1) ; anciennes archives laissées à la rotation (D5) — couvre AUD-SEC-07, AUD-SEC-36, EXP-19, EXP-20 — vérification : réponses datées dans proposal.md

## 2. Santé publique sans détail (AUD-SEC-36)

- [ ] 2.1 Déplacer les contrôles `SanteSources`, `SanteEnvoiAlertes`, `SantePasserelleIa`, `SanteTaches` (et le `@Readiness` d'`EnvoiAlertes`) dans le groupe détaillé ; chemins publics réduits à `/q/health/live` et `/q/health/ready` ; groupe et autres chemins de santé sous la politique `admin-plateforme` (D1) — couvre AUD-SEC-36, EXP-19-S1, S3, S4, EXP-15-S1, S2, S3 — vérification : `observabilite/MetriquesEtSanteTest` et `api/comptes/CheminsPublicsTest` (cas ajoutés et adaptés) passent : réponse anonyme sans donnée d'exploitation, 401 et 403 sur le détail, détail servi à l'administrateur plateforme
- [ ] 2.2 Disponibilité anonyme toujours 503 base injoignable ; `HEALTHCHECK`, e2e et mesure p95 inchangés — couvre EXP-19-S2, EXP-15-S4 — vérification : `observabilite/BaseInjoignableTest` passe ; `docker compose up -d` : `argos` `healthy`
- [ ] 2.3 Fiche `/docs/specifications/exploitation-plateforme.md` (EXP-19, EXP-15 modifiée, ligne « `/q/health` reste public » révisée) ; arc42 §8.6 — couvre EXP-19, EXP-15 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Sauvegardes chiffrées (AUD-SEC-07)

- [ ] 3.1 age : vérifier la licence (BSD-3-Clause) et la provenance du binaire, puis choisir et mettre en place son mode d'exécution dans le tube de sauvegarde et de restauration — image `postgres` complétée ou conteneur dédié — sans affaiblir le durcissement du service (EXP-12, EXP-16) ; consigner licence, version et mode retenu dans le guide de déploiement (D2) — couvre AUD-SEC-07, EXP-20 — vérification : `age --version` exécuté là où le script l'appelle ; `node scripts/verifier-configuration.mjs` sans erreur si `compose.yaml` change
- [ ] 3.2 `scripts/sauvegarder-base.sh` et `scripts/sauvegarde-commun.sh` : clé publique age obligatoire (`ARGOS_BACKUP_CLE_PUBLIQUE`), arrêt si age est absent, chiffrement par age dans le tube avant le fichier partiel, archives `<base>-<horodatage>.sql.gz.age`, contrôle d'intégrité sur le flux en clair (D2, D3, INV-3, INV-4) — couvre AUD-SEC-07, EXP-20-S1, S2 — vérification : `scripts/essai-sauvegarde-restauration.sh` étendu (paire de clés de test générée) : archive illisible sans la clé privée, aucune archive écrite sans clé configurée, sauvegardes existantes conservées
- [ ] 3.3 Rotation commune : `*.sql.gz` et `*.sql.gz.age` d'une base comptés ensemble par l'horodatage du nom, `ARGOS_BACKUP_KEEP` (14) inchangé (D5, INV-5) — couvre AUD-SEC-07, EXP-20-S5 — vérification : `scripts/essai-sauvegarde-restauration.sh` étendu : avec des archives en clair préexistantes, après `KEEP` sauvegardes chiffrées il ne reste aucune archive en clair de la base
- [ ] 3.4 `scripts/restaurer-base.sh` : déchiffrement par age avec la clé privée fournie à l'exécution, jamais lue depuis `.env`, arrêt avant toute recréation de base sans la bonne clé ; lecture des anciennes archives `.sql.gz` en clair tant qu'elles existent (D2, D5) — couvre AUD-SEC-07, EXP-20-S3, S4, S5 — vérification : exercice de restauration avec clé (compte et espaces retrouvés), sans clé (code non nul, base intacte) et d'une archive en clair, consigné dans `/docs/deploiement/recette-poste.md`
- [ ] 3.5 `.env.example` (`ARGOS_BACKUP_CLE_PUBLIQUE`, destinataire age), guide `/docs/deploiement/synology-et-pc.md` (age, génération de la paire de clés, garde de la clé privée hors du NAS, restauration, anciennes archives en clair laissées à la rotation pendant 14 sauvegardes), fiche `exploitation-plateforme` (EXP-20, Q-2 de la fiche fermée par la décision du 2026-11-29) — couvre EXP-20 — vérification : `node scripts/verifier-configuration.mjs` et `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.6 Proposer au porteur l'ADR candidat (D2) ; s'il le demande : ADR « Chiffrement et garde de la clé des sauvegardes » au statut Proposé, index `/docs/architecture/arc42/09-decisions.md` et `docs/architecture/adr/README.md` ; arc42 §7 (sauvegarde chiffrée) dans tous les cas — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. Image sans scripts d'installation npm (AUD-DEP-32, outillage sans exigence)

- [ ] 4.1 `Dockerfile:11` : `RUN npm ci --ignore-scripts --no-audit --no-fund`, commentaire aligné sur `.github/workflows/integration-continue.yml:24` ; arc42 §8.12 si la règle y figure (D4) — couvre AUD-DEP-32 — vérification : `docker build .` réussit et l'IHM est servie par l'image ; `node scripts/verifier-docs.mjs` sans erreur

## 5. Vérifications d'intégration

- [ ] 5.1 Valider le changement — vérification : `openspec validate durcir-sante-et-sauvegardes --strict` réussit
- [ ] 5.2 CI locale serveur, IHM et outils, e2e, et `archgate check` — vérification : tout est vert

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| EXP-19 | EXP-19-S1 | D1 / DC-1 | 2.1 | `observabilite/MetriquesEtSanteTest` | à écrire |
| EXP-19 | EXP-19-S2 | D1, INV-2 | 2.2 | `observabilite/BaseInjoignableTest` | à adapter |
| EXP-19 | EXP-19-S3 | D1 / DC-1 | 2.1 | `api/comptes/CheminsPublicsTest` | à écrire |
| EXP-19 | EXP-19-S4 | D1 / DC-1 | 2.1 | `observabilite/MetriquesEtSanteTest` | à écrire |
| EXP-15 | EXP-15-S1 | D1 | 2.1 | `observabilite/MetriquesEtSanteTest` | à adapter |
| EXP-15 | EXP-15-S2 | D1 | 2.1 | `observabilite/MetriquesEtSanteTest` | à adapter |
| EXP-15 | EXP-15-S3 | D1 | 2.1 | `observabilite/MetriquesEtSanteTest` | à adapter |
| EXP-15 | EXP-15-S4 | INV-2 | 2.2 | `observabilite/BaseInjoignableTest` | à adapter |
| EXP-20 | EXP-20-S1 | D2, D3 / DC-2 | 3.1, 3.2 | `scripts/essai-sauvegarde-restauration.sh` | à écrire |
| EXP-20 | EXP-20-S2 | D2 / DC-2 | 3.2 | `scripts/essai-sauvegarde-restauration.sh` | à écrire |
| EXP-20 | EXP-20-S3 | D2 | 3.4 | exercice de restauration, `recette-poste.md` | à exécuter |
| EXP-20 | EXP-20-S4 | D2 | 3.4 | exercice de restauration sans clé | à exécuter |
| EXP-20 | EXP-20-S5 | D5 / DC-2 | 3.3, 3.4 | `scripts/essai-sauvegarde-restauration.sh` (rotation commune, archive en clair restaurée) | à écrire |
| — (AUD-DEP-32) | — | D4 | 4.1 | `docker build .` | à exécuter |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive durcir-sante-et-sauvegardes`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/durcir-sante-et-sauvegardes/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
