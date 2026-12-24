# Tâches : baromètres du marché du travail (profil emploi)

Prérequis : changement `suivre-des-sujets` livré (page « Découvrir », comptage avec seuil). Indépendant des changements sur les entités.

## 1. Accès et référentiel

- [ ] 1.1 Demander l'accès à l'API Marché du travail et au ROME sur francetravail.io ; relever licence et mentions (question Q-1) ; secrets de configuration — vérification : jeton obtenu en recette
  - [DÉCISION] porteur du projet, 2026-12-10 : la tâche 1.1 reste en attente, sans échéance. La fonction livrée reste inerte tant que l'accès n'est pas demandé, et le changement `barometres-emploi` reste actif.
- [x] 1.2 `ClientMarcheTravail` : jeton, sept ressources, débit sous 10 appels par seconde, santé de la source ; niveaux territoriaux servis (question Q-2) — couvre EMP-04 — vérification : test du client contre réponses enregistrées
- [x] 1.3 Module `emploi` et arêtes `emploi → catalog`, `emploi → ingestion`, `api → emploi` dans `ModuleBoundariesTest` — vérification : `ModuleBoundariesTest` passe
- [x] 1.4 Migration Flyway : `rome_metier`, `rome_appellation`, `emploi_publication` — couvre INV-8 — vérification : migration appliquée par les tests d'intégration
- [x] 1.5 `ReferentielMetiers` : import versionné du ROME, recherche par intitulé ou appellation — couvre EMP-02 — vérification : `ReferentielMetiersTest` passe
- [ ] 1.6 Reporter DC-8 (classDiagram : métier, territoire, publication, abonnement) dans la fiche [`profil-emploi`](/docs/specifications/profil-emploi.md) sous le numéro `DF-EMP-n` libre, avec les noms du code (`IdentifiantBarometre`, `IndicateursMarche.Barometre`, `Indicateur`, `Valeur`, `ReferentielMetiers.Metier`) ; inventaire de [`README`](/docs/specifications/README.md) complété — couvre EMP-02, EMP-05 — partie : Veilles spécialisées — vérification : `node scripts/verifier-docs.mjs` passe et le diagramme est rendu sans erreur par l'outil de validation Mermaid
- [ ] 1.7 Reporter DC-12 (paquets : `api`, `emploi`, `catalog`, `ingestion`, port `ControleBarometres` de `workspace`) dans la fiche [`profil-emploi`](/docs/specifications/profil-emploi.md) sous le numéro `DF-EMP-n` libre ; inventaire de [`README`](/docs/specifications/README.md) complété — couvre ABO-12, EMP-07 — parties : Surfaces, Veilles spécialisées — vérification : `ModuleBoundariesTest` porte les arêtes dessinées et `node scripts/verifier-docs.mjs` passe

## 2. Suivi

- [x] 2.1 Manifeste `catalog/profils/emploi.json`, rubrique `marche` — couvre EMP-01 — vérification : `ValidateurManifeste` accepte le manifeste
- [x] 2.2 Filtre `BAROMETRE` dans `SubscriptionService` : métier et territoire connus, territoire de France, refus pour une équipe — couvre ABO-12, EMP-03-S2 — vérification : `SubscriptionTest` passe
- [x] 2.3 `BarometresResource` : métiers, territoires, suivre, ne plus suivre, activation du profil ; contrat OpenAPI — couvre EMP-03 — vérification : `BarometresResourceTest` et `ContratClientIhmTest` passent
- [x] 2.4 Fonctions privilégiées des couples à collecter et du nombre de personnes avec seuil de 5 — couvre EMP-07 — vérification : `BarometresResourceTest` passe
- [ ] 2.5 Reporter DC-9 (séquence : suivre un baromètre, refus 400 et plafond de 50) dans la fiche [`profil-emploi`](/docs/specifications/profil-emploi.md) sous le numéro `DF-EMP-n` libre ; inventaire de [`README`](/docs/specifications/README.md) complété — couvre EMP-03, EMP-07, ABO-12 — parties : Surfaces, Comptes, espaces, abonnements — vérification : `node scripts/verifier-docs.mjs` passe et le diagramme est rendu sans erreur par l'outil de validation Mermaid
- [ ] 2.6 Reporter DC-13 (cas d'utilisation : utilisateur connecté, exploitant) dans la fiche [`profil-emploi`](/docs/specifications/profil-emploi.md) sous le numéro `DF-EMP-n` libre ; inventaire de [`README`](/docs/specifications/README.md) complété — couvre EMP-02, EMP-03, EMP-09 — parties : IHM, Surfaces, Exploitation et livraison — vérification : `node scripts/verifier-docs.mjs` passe et le diagramme est rendu sans erreur par l'outil de validation Mermaid

## 3. Collecte et restitution

- [x] 3.1 `CollecteIndicateurs` hebdomadaire, une fois par couple, publications conservées — couvre EMP-04 — vérification : `CollecteIndicateursTest` passe
- [x] 3.2 `IndicateursMarche` : dernière publication, période précédente comparable, unité du salaire, « aucune donnée publiée » — couvre EMP-05, EMP-06 — vérification : `IndicateursMarcheTest` passe
- [x] 3.3 Rubrique « Marché du travail » dans « Actualités », thème « Emploi », mention France Travail — couvre EMP-01, EMP-05 — vérification : `ActualitesEmploiTest` (nouvelle classe, thème « Emploi ») et `ActualitesParThemeTest` passent
- [x] 3.4 Exclusion des éléments `BAROMETRE` des digests, alertes et notifications du poste — couvre EMP-08 — vérification : `BarometresHorsDigestsTest` (module `alerting`) et `BarometresHorsSignauxTest` passent
- [x] 3.5 Journaux sans code ROME ni territoire liés à un compte ; baromètres absents des vues d'administration — couvre EMP-09 — vérification : `BarometresJournauxTest` (capture des journaux), `CollecteIndicateursTest` (journal de collecte) et `SubscriptionTest` passent
- [ ] 3.6 Reporter DC-10 (séquence : passage de collecte, arrêt et échecs) dans la fiche [`profil-emploi`](/docs/specifications/profil-emploi.md) sous le numéro `DF-EMP-n` libre ; inventaire de [`README`](/docs/specifications/README.md) complété — couvre EMP-04, EMP-09 — parties : Veilles spécialisées, Collecte et signaux — vérification : `node scripts/verifier-docs.mjs` passe et le diagramme est rendu sans erreur par l'outil de validation Mermaid
- [ ] 3.7 Reporter DC-11 (séquence : thème « Emploi » d'« Actualités » pour un seul compte) dans la fiche [`profil-emploi`](/docs/specifications/profil-emploi.md) sous le numéro `DF-EMP-n` libre ; inventaire de [`README`](/docs/specifications/README.md) complété — couvre EMP-01, EMP-05, EMP-06 — parties : Surfaces, Veilles spécialisées — vérification : `node scripts/verifier-docs.mjs` passe et le diagramme est rendu sans erreur par l'outil de validation Mermaid

## 4. IHM et documentation

- [x] 4.1 Vignettes « Suivre le marché » dans « Découvrir » : choix du métier et du territoire, nombre de personnes à partir de 5, dans les quatre mises en page — couvre EMP-03, EMP-07 — vérification : test unitaire IHM
- [x] 4.2 Fiche profil-emploi.md (à créer), fiches `abonnements-veille` et `alertes-digests`, arc42 §5, inventaire des diagrammes, guide d'exploitation — vérification : `node scripts/verifier-docs.mjs` passe

## 5. Décisions du porteur du 2026-12-09

- [x] 5.1 Plafond de 50 baromètres par compte, refus en 400 au-delà, décompte sérialisé par compte (G-Q78) — couvre EMP-03-S5 — vérification : `BarometresResourceTest` (`emp03S5PlafondDeCinquanteBarometres`) passe
- [x] 5.2 Thème « Emploi » refusé à une source web, sans distinction de casse, avec invitation à choisir un autre nom ; guide de « Sources » et de « Découvrir » complété (G-Q79) — couvre EMP-01-S2 — vérification : `ThemeSourceWebTest` (`emp01S2ThemeEmploiReserve`) passe
- [x] 5.3 EMP-05 amendée : un élément par baromètre suivi, qui présente sa dernière publication (G-Q75) — vérification : `node scripts/verifier-docs.mjs` passe ; comportement déjà couvert par `IndicateursMarcheTest` et `ActualitesEmploiTest`

## 6. Décisions du porteur du 2026-12-10

- [x] 6.1 `GET /api/v1/emploi/barometres` liste les suivis suspendus avec leur état (champ `etat` ajouté à `BarometreVue`, `ACTIF` ou `SUSPENDU`) ; la vignette d'un suivi suspendu le dit et propose de reprendre le suivi ; le thème « Emploi » ne restitue que les suivis actifs (G-Q82) — couvre EMP-03-S6 — vérification : `BarometresResourceTest` (`emp03S6SuiviSuspenduListeAvecSonEtat`, liste et thème « Emploi » d'« Actualités »), Vitest `marche.spec.ts` (EMP-03-S6, « Reprendre le suivi »), `marche.test.mjs`, `mises-en-page-barometres.test.mjs` passent
- [x] 6.2 Code ROME ou de territoire en minuscules refusé, sans conversion (G-Q83) — couvre EMP-03-S7 — vérification : `BarometresResourceTest` (`emp03S7CodesEnMinusculesRefuses`) passe
- [x] 6.3 Texte cherché compté sans accents : une lettre suivie d'un accent détaché refusée pour les métiers, un texte sans caractère une fois sans accents refusé pour les territoires, en 400 avec le paramètre `q` (règle d'ENT-22, `catalog.TexteCherche`) — couvre EMP-02-S2, EMP-03-S8 [DÉCISION — porteur du projet, 2026-12-18] — vérification : `ReferentielMetiersTest`, `CatalogueTerritoiresTest`, `BarometresResourceTest` ; les cas échouent avant la correction

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| EMP-01 | S1 à S3 | Composants / DC-7 ; Traitements / DC-11 | 2.1, 3.3, 5.2 | `ManifesteEmploiTest` ; `ActualitesEmploiTest` (EMP-01-S1 ; EMP-01-S3 : `lesBarometresSontCeuxDeLAppelantEtAbsentsDeMaVeille`) ; `ThemeSourceWebTest` (EMP-01-S2) | exécutée sur la branche (suite serveur complète puis tests ciblés, Vitest) ; recette sur l'API réelle non faite |
| EMP-02 | S1, S2 | Modèle de domaine / DC-8 ; Cas d'utilisation / DC-13 | 1.4, 1.5, 1.6, 2.6, 6.3 | `ReferentielMetiersTest`, `ImportReferentielMetiersTest` | exécutée sur la branche (suite serveur complète puis tests ciblés, Vitest) ; recette sur l'API réelle non faite |
| EMP-03 | S1 à S8 | Traitements / DC-9 ; Cas d'utilisation / DC-13 ; Contrats d'interface | 2.2, 2.3, 2.5, 2.6, 4.1, 5.1, 6.1, 6.2, 6.3 | `BarometresResourceTest`, `SubscriptionTest`, Vitest `marche.spec.ts` | exécutée sur la branche (suite serveur complète puis tests ciblés, Vitest) ; recette sur l'API réelle non faite |
| EMP-04 | S1 à S3 | Traitements / DC-10 ; Performance | 1.2, 3.1, 3.6 | `CollecteIndicateursTest`, `ClientMarcheTravailTest` | exécutée sur la branche (suite serveur complète puis tests ciblés, Vitest) ; recette sur l'API réelle non faite |
| EMP-05 | S1 à S3 | D8 / DC-8 ; Traitements / DC-11 | 1.6, 3.2, 3.3, 3.7, 5.3 | `IndicateursMarcheTest`, `ActualitesEmploiTest` (EMP-05-S3 : `unElementParBarometreEtParPublication`, `lElementPorteLaDateDePublicationDeFranceTravail`, `emp05S1Comparaison`), Vitest `actualites.spec.ts` | exécutée sur la branche (suite serveur complète puis tests ciblés, Vitest) ; recette sur l'API réelle non faite |
| EMP-06 | S1 | D8 ; Traitements / DC-11 | 3.2, 3.7 | `IndicateursMarcheTest`, `ActualitesEmploiTest` (EMP-06-S1) | exécutée sur la branche (suite serveur complète puis tests ciblés, Vitest) ; recette sur l'API réelle non faite |
| EMP-07 | S1 | Sécurité et isolation ; Paquets / DC-12 ; Traitements / DC-9 | 1.7, 2.4, 2.5, 4.1 | `BarometresResourceTest`, `SchemaEmploiTest` | exécutée sur la branche (suite serveur complète puis tests ciblés, Vitest) ; recette sur l'API réelle non faite |
| EMP-08 | S1 | D9 | 3.4 | `BarometresHorsSignauxTest`, `BarometresHorsDigestsTest` | exécutée sur la branche (suite serveur complète puis tests ciblés, Vitest) ; recette sur l'API réelle non faite |
| EMP-09 | S1, S2 | Sécurité ; Observabilité ; DC-10, DC-13 | 2.6, 3.5, 3.6 | `SubscriptionTest`, `BarometresJournauxTest`, `GestionErreursRessourceTest` | exécutée sur la branche (suite serveur complète puis tests ciblés, Vitest) ; recette sur l'API réelle non faite |
| ABO-12 | S1 à S4 | Contrats d'interface ; Traitements / DC-9 ; Paquets / DC-12 | 1.7, 2.2, 2.5 | `SubscriptionTest`, `SubscriptionServiceTest` | exécutée sur la branche (suite serveur complète puis tests ciblés, Vitest) ; recette sur l'API réelle non faite |

## Workflow follow-up

- Tâche 1.1 non cochée : la demande d'accès à l'API et au ROME et le relevé de la licence relèvent de l'exploitant ; « jeton obtenu en recette » n'est pas exécuté (questions G-Q67 à G-Q69 de la fiche `profil-emploi`).
- Parcours E2E `e2e/tests/marche.spec.ts` écrit, typecheck passé, exécution Playwright réservée à la CI.
- Basculer dans les fiches durables les statuts [PROPOSITION] en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue, et après l'archivage de `suivre-des-sujets`.
- Si France Travail rouvre publiquement l'API Offres d'emploi, ouvrir le lot M2 sur la base de l'étude « Profil emploi ».
