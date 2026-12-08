# Tâches : Borner le débit et le volume des imports d'inventaire

## 1. Décisions préalables

- [x] 1.1 Faire trancher Q-1 à Q-5 par le porteur — tranchées le 2026-11-29 : 6 imports par minute et par compte, compteur partagé avec la relance (design.md, D1) ; 10 000 composants et profondeur 64 (D2) ; tailles maximales conservées et pas de plafond de projets ni de dépôts par espace, hors périmètre — couvre AUD-SEC-35, INV-16, INV-17 — vérification : valeurs datées dans proposal.md et design.md (Contrats d'interface)

## 2. Débit des imports manuels (AUD-SEC-35)

- [x] 2.1 `importerSbom` et `importerManifestes` : appel de `limiteurImports.admettre(compte)` après `autoriserImport`, sans nouveau réglage ni second limiteur (`argos.forges.debit.requetes-par-minute=6` inchangé) ; commentaire de `application.properties` et javadoc du champ mis à jour pour dire que le débit couvre relances et imports manuels ; annotations OpenAPI 429 (D1, INV-4) — couvre AUD-SEC-35, INV-16-S1, S2, S3, S4 — vérification : `chain/BornesImportsTest` (débit réglé bas par un profil de test) passe, y compris le compteur partagé avec `relancer` ; aucune ligne `inventory_import_failure` écrite pour un refus de débit — champ renommé `limiteurImports` ; débit retrouvé (INV-16-S3) prouvé par la fenêtre glissante de `commun/securite/LimiteurDebitTest`, le limiteur de la ressource lisant l'horloge système

## 3. Plafonds de lecture (AUD-SEC-35)

- [x] 3.1 Plafond de profondeur et compte des composants pendant la lecture dans `CycloneDxParser` et `ManifestParser`, réglages `argos.inventory.composants-max=10000` et `argos.inventory.profondeur-max=64` dans `application.properties`, motif de refus qui cite le plafond — couvre AUD-SEC-35, INV-17-S1, S2, S3, S5 — vérification : `inventory/PlafondsLectureTest` et `chain/BornesImportsTest` passent ; inventaire en place conservé pour un refus, qui précède l'écriture : un import ne publie `InventoryReplaced` qu'après avoir écrit — plafonds portés par `inventory.PlafondsLecture` (contrainte de profondeur du lecteur Jackson, compte pendant le parcours) et refus `PlafondDepasse` ; manifestes d'un même import cumulés
- [x] 3.2 Plafond appliqué à l'import depuis une forge — couvre AUD-SEC-35, INV-17-S4 — vérification : `chain/BornesImportsTest.inv17S4ImportPlanifieDUnDepotAuDelaDuPlafond` passe, l'autre dépôt du projet est importé
- [x] 3.3 Fiche `/docs/specifications/inventaire-sbom.md` (INV-16 avec débit partagé avec la relance, INV-17, réglages et valeurs, tailles maximales conservées et absence de plafond par espace consignées comme décisions du 2026-11-29), statuts [PROPOSITION] avec lien vers ce changement ; arc42 §8.3 (entrées externes bornées) et §8.10 — couvre INV-16, INV-17 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.4 Si `argos.inventory.composants-max` et `argos.inventory.profondeur-max` sont exposés à l'exploitant par une variable `ARGOS_*` : `compose.yaml`, `.env.example` et guide de déploiement — vérification : `node scripts/verifier-configuration.mjs` sans erreur — plafonds non exposés par une variable `ARGOS_*` : réglages de `application.properties` seulement, rien à transmettre

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate borner-imports-inventaire --strict` réussit
- [x] 4.2 CI locale serveur et outils, et `archgate check` — vérification : tout est vert

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| INV-16 | INV-16-S1 | D1 | 2.1 | `chain/BornesImportsTest.inv16S1DebitDepasse` | passe (2026-11-29) |
| INV-16 | INV-16-S2 | D1, INV-3 | 2.1 | `chain/BornesImportsTest.inv16S2DebitParCompte`, `lecteurRefuseSansConsommerLeDebit` | passe (2026-11-29) |
| INV-16 | INV-16-S3 | D1 | 2.1 | `commun/securite/LimiteurDebitTest.fenetreGlissante` (fenêtre d'une minute) | passe (2026-11-29) |
| INV-16 | INV-16-S4 | D1, INV-4 | 2.1 | `chain/BornesImportsTest.inv16S4CompteurPartageAvecLaRelance` | passe (2026-11-29) |
| INV-17 | INV-17-S1 | D2, INV-1 | 3.1 | `inventory/PlafondsLectureTest`, `chain/BornesImportsTest.inv17S1SbomAuDelaDuPlafondDeComposants` | passe (2026-11-29) |
| INV-17 | INV-17-S2 | D2 | 3.1 | `inventory/PlafondsLectureTest`, `chain/BornesImportsTest.inv17S2ManifestesAuDelaDuPlafond` | passe (2026-11-29) |
| INV-17 | INV-17-S3 | D2 | 3.1 | `inventory/PlafondsLectureTest.inv17S3ImbricationExcessive` | passe (2026-11-29) |
| INV-17 | INV-17-S4 | D3 | 3.2 | `chain/BornesImportsTest.inv17S4ImportPlanifieDUnDepotAuDelaDuPlafond` | passe (2026-11-29) |
| INV-17 | INV-17-S5 | D2 | 3.1 | `inventory/PlafondsLectureTest.inv17S5DocumentAuPlafond`, `chain/BornesImportsTest.inv17S5DocumentAuPlafond` | passe (2026-11-29) |

## Preuves

Relevées le 2026-12-07 sur `origin/main` (commit `e014235`, intégration continue verte, parcours e2e compris) augmenté des branches du sprint 4 :

- tâche 4.2 : `mvn -B -f argos-server/pom.xml clean verify` : BUILD SUCCESS (tests, PMD, seuils JaCoCo) ; `npm --prefix argos-ui test`, `run typecheck` et `run build`, `npm --prefix e2e run typecheck` verts ; `node scripts/verifier-docs.mjs`, `verifier-nommage.mjs`, `verifier-configuration.mjs` et `archgate check` sans erreur.
- Les tests de plafonds de lecture et de débit des imports (`chain/BornesImportsTest`, `inventory/PlafondsLectureTest`) sont dans cette exécution du serveur.

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive borner-imports-inventaire`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/borner-imports-inventaire/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
