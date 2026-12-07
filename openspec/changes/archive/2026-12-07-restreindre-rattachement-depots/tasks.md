# Tâches : Restreindre les dépôts rattachables aux propriétaires admis par l'exploitant

## 1. Décisions préalables

- [x] 1.1 Faire trancher Q-1 (mode de réglage de la liste) et Q-2 (forge sans jeton, liste vide) par le porteur, puis reporter les réponses dans proposal.md et design.md — tranchées le 2026-11-29 : configuration de l'exploitant, aucune migration, `V29` rendue (design.md, D1) ; forge sans jeton exemptée, liste vide avec jeton refusant tout (D4) — couvre AUD-SEC-34, INV-15, PIN-07 — vérification : réponses datées dans proposal.md
- [x] 1.2 Faire trancher Q-3 (dépôts déjà rattachés hors liste) et Q-4 (demandes d'évolution) — tranchées le 2026-11-29 : dépôt conservé, non lu, `REJECTED` avec motif visible, sans détachement automatique (D2) ; liste appliquée aux demandes d'évolution dans ce changement, REG-10 (D5) — couvre AUD-SEC-34, INV-15-S5, REG-10 — vérification : réponses datées dans proposal.md

## 2. Contrôle des propriétaires admis (AUD-SEC-34)

- [x] 2.1 scm-connector : réglages `argos.scm.github.proprietaires-admis` et `argos.scm.gitlab.proprietaires-admis` lus au démarrage dans `ParametresForges`, extraction du propriétaire (INV-1, INV-2, D3), exemption d'une forge sans jeton et refus de tout propriétaire pour une liste vide avec jeton (INV-4, D4), refus `ProprietaireNonAdmis` avant toute requête dans `RepositoryFiles`, `RepositoryActivity` et `DemandesEvolution.etat`, avertissement au démarrage pour une forge dotée d'un jeton sans liste — couvre AUD-SEC-34, INV-15, PIN-07, REG-10 — vérification : test unitaire du contrôle (casse, sous-groupes, identifiant numérique, forge sans jeton, liste vide), `scm/RepositoryFilesTest` et `scm/DemandesEvolutionTest` passent, la forge simulée ne reçoit aucune requête pour un dépôt refusé
- [x] 2.2 API & Security : contrôle dans `SaisieProjet.depot` (par `inventory.ControleProprietaires`, l'API ne dépendant pas de `scm`) pour `POST /api/v1/projects` et `POST /api/v1/projects/{projectId}/repositories`, 400 `DONNEE_INVALIDE` attribut `depot` — couvre AUD-SEC-34, INV-15-S1, S2, S3, S4, S6, S7 — vérification : `chain/ProprietairesAdmisTest`, `chain/ForgesSansListeTest` et `api/SaisieProjetTest` passent ; aucune ligne `project` ni `project_repository` créée en cas de refus
- [x] 2.3 inventory : refus traduit en `REJECTED`, motif « propriétaire non admis » écrit dans les échecs d'import, inventaire conservé, dépôt laissé rattaché, dépôts suivants importés (D2) — couvre AUD-SEC-34, INV-15-S5 — vérification : `chain/ProprietairesAdmisTest.inv15S5DepotDejaRattacheDevenuNonAdmis` (import planifié et relance) passe ; la ligne `project_repository` est conservée
- [x] 2.4 project-intel : issue `NON_ADMIS` dans `CollecteActivite.Issue`, indicateurs conservés, refus journalisé sans jeton ; annotation OpenAPI de `ActiviteResource.collecter` — couvre AUD-SEC-34, PIN-07-S1, S2 — vérification : `chain/ProprietairesAdmisTest` (`pin07S1CollecteImmediateDUnDepotNonAdmis`, `pin07S2CollectePlanifiee`) passe
- [x] 2.5 reg-intel : contrôle des propriétaires dans `ExpertiseFiches.associerDemande`, après `controlerAvantForge` et avant `DemandesEvolution.etat` ; refus 400 `DEMANDE_NON_ADMISE`, attribut `adresse`, fiche inchangée ; annotation OpenAPI de l'opération `demande-evolution` (D5) — couvre AUD-SEC-34, REG-10-S1, S2, S3, S4 — vérification : `chain/ProprietairesAdmisTest` (cas `reg10S1`, `reg10S2`, `reg10S4`) passe, forge simulée sans requête reçue pour un dépôt non admis ; `chain/DemandeEvolutionControleeTest` et `chain/VeilleReglementaireTest` passent
- [x] 2.6 IHM : message du refus de rattachement, libellé de l'issue `NON_ADMIS` et message du refus `DEMANDE_NON_ADMISE` — couvre INV-15-S2, PIN-07-S1, REG-10-S1 — vérification : `npm test` et `npm run typecheck` dans `argos-ui`
- [x] 2.7 Configuration : variables `ARGOS_GITHUB_PROPRIETAIRES_ADMIS` et `ARGOS_GITLAB_PROPRIETAIRES_ADMIS` (vides par défaut) lues par `application.properties`, transmises par le service `argos` de `compose.yaml` et déclarées dans `.env.example` avec la règle de D4 en commentaire (D1) — couvre AUD-SEC-34 — vérification : `node scripts/verifier-configuration.mjs` sans erreur (parité propriétés, `compose.yaml`, `.env.example` et guide)

## 3. Documentation durable et décisions

- [x] 3.1 Fiches `/docs/specifications/inventaire-sbom.md` (INV-15, règle et diagramme de rattachement), `/docs/specifications/activite-projets.md` (PIN-07) et `/docs/specifications/veille-reglementaire.md` (REG-10, portée du jeton qui lit l'état d'une demande d'évolution, DF-REG-2), statuts [PROPOSITION] et lien vers ce changement — couvre INV-15, PIN-07, REG-10 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 arc42 §5 (ligne scm-connector : portée des jetons), §8.3 Sécurité ; fiche `/docs/specifications/exploitation-plateforme.md` (jetons de forge et propriétaires admis) ; guide `/docs/deploiement/synology-et-pc.md` (variables `ARGOS_GITHUB_PROPRIETAIRES_ADMIS` et `ARGOS_GITLAB_PROPRIETAIRES_ADMIS`, forge sans jeton exemptée, rupture d'exploitation, jeton à portée fine) ; inventaire `/docs/architecture/diagrams/README.md` si un diagramme est ajouté — couvre AUD-SEC-34 — vérification : `node scripts/verifier-docs.mjs` et `node scripts/verifier-configuration.mjs` sans erreur
- [x] 3.3 Si le porteur le demande (D1) : ADR « Portée des jetons de forge du serveur » au statut Proposé, index `/docs/architecture/arc42/09-decisions.md` et `docs/architecture/adr/README.md` — vérification : `node scripts/verifier-docs.mjs` sans erreur — porteur du projet, 2026-11-29 : pas d'ADR maintenant, la décision reste consignée dans ce changement, arc42 §8.3 et le guide de déploiement
- [x] 3.4 Note de version : rupture d'exploitation (D4) et dépôts hors liste conservés non lus (D2) — couvre AUD-SEC-34 — vérification : relecture — le dépôt n'a pas de fichier de notes de version : la note figure dans la description de la pull request et dans le guide de déploiement (« Portée des jetons de forge »)

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate restreindre-rattachement-depots --strict` réussit
- [x] 4.2 CI locale serveur, IHM et outils, et `archgate check` — vérification : tout est vert ; matrice des rôles inchangée

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| INV-15 | INV-15-S1 | D1 / DC-1 | 2.1, 2.2 | `chain/ProprietairesAdmisTest.inv15S1ProprietaireAdmis` | passe (2026-11-29) |
| INV-15 | INV-15-S2 | D1, D2 / DC-1 | 2.1, 2.2 | `chain/ProprietairesAdmisTest.inv15S2RattachementHorsListe` (forge simulée sans requête) | passe (2026-11-29) |
| INV-15 | INV-15-S3 | D2 / DC-1 | 2.2 | `chain/ProprietairesAdmisTest.inv15S3CreationAvecUnPremierDepotHorsListe` | passe (2026-11-29) |
| INV-15 | INV-15-S4 | D3 | 2.1, 2.2 | `chain/ProprietairesAdmisTest.inv15S4ProprietaireIndeterminable`, `api/SaisieProjetTest.inv15S4IdentifiantGitlabNumeriqueRefuse`, `scm/ProprietairesAdmisTest` | passe (2026-11-29) |
| INV-15 | INV-15-S5 | D2 / DC-1 | 2.1, 2.3 | `chain/ProprietairesAdmisTest.inv15S5DepotDejaRattacheDevenuNonAdmis` (passage planifié et relance) | passe (2026-11-29) |
| INV-15 | INV-15-S6 | D4 | 2.1, 2.2 | `chain/ForgesSansListeTest.inv15S6ForgeSansJetonExemptee` | passe (2026-11-29) |
| INV-15 | INV-15-S7 | D4 / DC-1 | 2.1, 2.2 | `chain/ForgesSansListeTest.inv15S7JetonConfigureEtListeVide` (forge simulée sans requête) | passe (2026-11-29) |
| PIN-07 | PIN-07-S1 | D2 / DC-1 | 2.1, 2.4 | `chain/ProprietairesAdmisTest.pin07S1CollecteImmediateDUnDepotNonAdmis` | passe (2026-11-29) |
| PIN-07 | PIN-07-S2 | D2 / DC-1 | 2.1, 2.4 | `chain/ProprietairesAdmisTest.pin07S2CollectePlanifiee` | passe (2026-11-29) |
| REG-10 | REG-10-S1 | D5 / DC-2 | 2.1, 2.5 | `chain/ProprietairesAdmisTest.reg10S1DemandeDUnDepotNonAdmis` (forge simulée sans requête) | passe (2026-11-29) |
| REG-10 | REG-10-S2 | D5 / DC-2 | 2.1, 2.5 | `chain/ProprietairesAdmisTest.reg10S2DemandeDUnDepotAdmis` | passe (2026-11-29) |
| REG-10 | REG-10-S3 | D4, D5 / DC-2 | 2.1, 2.5 | `chain/DemandeEvolutionControleeTest.reg09S4ExpertAutorise` (configuration de test sans jeton), `scm/ProprietairesAdmisTest.forgeSansJetonExemptee` | passe (2026-11-29) |
| REG-10 | REG-10-S4 | D5 / DC-2 | 2.5 | `chain/ProprietairesAdmisTest.reg10S4AppelantNonAutoriseEtDepotNonAdmis` | passe (2026-11-29) |

## Preuves

Relevées le 2026-12-07 sur `origin/main` (commit `e014235`, intégration continue verte, parcours e2e compris) augmenté des branches du sprint 4 :

- tâche 4.2 : `mvn -B -f argos-server/pom.xml clean verify` : BUILD SUCCESS (tests, PMD, seuils JaCoCo) ; `npm --prefix argos-ui test`, `run typecheck` et `run build`, `npm --prefix e2e run typecheck` verts ; `node scripts/verifier-docs.mjs`, `verifier-nommage.mjs`, `verifier-configuration.mjs` et `archgate check` sans erreur.
- La matrice des rôles est inchangée : `api/comptes/MatriceRolesTest` passe dans cette exécution du serveur.

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive restreindre-rattachement-depots`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/restreindre-rattachement-depots/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
- Mettre à jour le statut d'AUD-SEC-34 dans le prochain audit.
