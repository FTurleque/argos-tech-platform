# Tâches : baromètres du marché du travail (profil emploi)

Prérequis : changement `suivre-des-sujets` livré (page « Découvrir », comptage avec seuil). Indépendant des changements sur les entités.

## 1. Accès et référentiel

- [ ] 1.1 Demander l'accès à l'API Marché du travail et au ROME sur francetravail.io ; relever licence et mentions (question Q-1) ; secrets de configuration — vérification : jeton obtenu en recette
- [ ] 1.2 `ClientMarcheTravail` : jeton, sept ressources, débit sous 10 appels par seconde, santé de la source ; niveaux territoriaux servis (question Q-2) — couvre EMP-04 — vérification : test du client contre réponses enregistrées
- [ ] 1.3 Module `emploi` et arêtes `emploi → catalog`, `emploi → ingestion`, `api → emploi` dans `ModuleBoundariesTest` — vérification : `ModuleBoundariesTest` passe
- [ ] 1.4 Migration Flyway : `rome_metier`, `rome_appellation`, `emploi_publication` — couvre INV-8 — vérification : migration appliquée par les tests d'intégration
- [ ] 1.5 `ReferentielMetiers` : import versionné du ROME, recherche par intitulé ou appellation — couvre EMP-02 — vérification : `ReferentielMetiersTest` passe

## 2. Suivi

- [ ] 2.1 Manifeste `catalog/profils/emploi.json`, rubrique `marche` — couvre EMP-01 — vérification : `ValidateurManifeste` accepte le manifeste
- [ ] 2.2 Filtre `BAROMETRE` dans `SubscriptionService` : métier et territoire connus, territoire de France, refus pour une équipe — couvre ABO-12, EMP-03-S2 — vérification : `SubscriptionResourceTest` passe
- [ ] 2.3 `BarometresResource` : métiers, territoires, suivre, ne plus suivre, activation du profil ; contrat OpenAPI — couvre EMP-03 — vérification : `BarometresResourceTest` et `ContratClientIhmTest` passent
- [ ] 2.4 Fonctions privilégiées des couples à collecter et du nombre de personnes avec seuil de 5 — couvre EMP-07 — vérification : `BarometresResourceTest` passe

## 3. Collecte et restitution

- [ ] 3.1 `CollecteIndicateurs` hebdomadaire, une fois par couple, publications conservées — couvre EMP-04 — vérification : `CollecteIndicateursTest` passe
- [ ] 3.2 `IndicateursMarche` : dernière publication, période précédente comparable, unité du salaire, « aucune donnée publiée » — couvre EMP-05, EMP-06 — vérification : `IndicateursMarcheTest` passe
- [ ] 3.3 Rubrique « Marché du travail » dans « Ma veille », mention France Travail — couvre EMP-01, EMP-05 — vérification : `VeilleProfilsResourceTest` passe
- [ ] 3.4 Exclusion des éléments `BAROMETRE` des digests, alertes et notifications du poste — couvre EMP-08 — vérification : test des digests du module `alerting`
- [ ] 3.5 Journaux sans code ROME ni territoire liés à un compte ; baromètres absents des vues d'administration — couvre EMP-09 — vérification : test de capture des journaux ; `SubscriptionResourceTest`

## 4. IHM et documentation

- [ ] 4.1 Vignettes « Suivre le marché » dans « Découvrir » : choix du métier et du territoire, nombre de personnes à partir de 5, dans les quatre mises en page — couvre EMP-03, EMP-07 — vérification : test unitaire IHM
- [ ] 4.2 Fiche profil-emploi.md (à créer), fiches `abonnements-veille` et `alertes-digests`, arc42 §5, inventaire des diagrammes, guide d'exploitation — vérification : `node scripts/verifier-docs.mjs` passe

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| EMP-01 | S1 | Composants / DC-7 | 2.1, 3.3 | `VeilleProfilsResourceTest` | à écrire |
| EMP-02 | S1 | Modèle de domaine / DC-8 | 1.4, 1.5 | `ReferentielMetiersTest` | à écrire |
| EMP-03 | S1 à S4 | Traitements ; Contrats d'interface | 2.2, 2.3, 4.1 | `BarometresResourceTest` | à écrire |
| EMP-04 | S1 à S3 | Traitements ; Performance | 1.2, 3.1 | `CollecteIndicateursTest` | à écrire |
| EMP-05 | S1, S2 | D8 / DC-8 | 3.2, 3.3 | `IndicateursMarcheTest` ; `VeilleProfilsResourceTest` | à écrire |
| EMP-06 | S1 | D8 | 3.2 | `IndicateursMarcheTest` | à écrire |
| EMP-07 | S1 | Sécurité et isolation | 2.4, 4.1 | `BarometresResourceTest` | à écrire |
| EMP-08 | S1 | D9 | 3.4 | test des digests | à écrire |
| EMP-09 | S1, S2 | Sécurité ; Observabilité | 3.5 | `SubscriptionResourceTest` ; capture des journaux | à écrire |
| ABO-12 | S1 à S4 | Contrats d'interface | 2.2 | `SubscriptionResourceTest` | à écrire |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue, et après l'archivage de `suivre-des-sujets`.
- Si France Travail rouvre publiquement l'API Offres d'emploi, ouvrir le lot M2 sur la base de l'étude « Profil emploi ».
