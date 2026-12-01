# Tâches : Refuser un document d'inventaire trop riche avant de le charger en mémoire

## 1. Pré-lecture en flux (AUD-PER-38)

- [x] 1.1 `inventory/PlafondsLecture` : ajouter une pré-lecture par analyseur de jetons, avec la même contrainte de profondeur, qui compte l'ensemble défini par INV-3 (SBOM : `components` de la racine et `components` imbriqués des composants comptés ; `package.json` : entrées de `dependencies`). Elle appelle `verifierComposants` à chaque élément, et `readTree` n'est appelé que sous le plafond. Brancher `CycloneDxParser.racine` et `ManifestParser.packageJson` sur cette pré-lecture (D1, INV-1, INV-2, INV-3). Couvre AUD-PER-38 et INV-18-S1, S2, S3, S5. Vérification : `inventory/PlafondsLectureTest` passe avec les cas ajoutés (10 001 composants puis octets invalides : motif du plafond ; imbriqués au-delà du plafond ; `package.json` de 10 001 dépendances puis octets invalides ; concordance au plafond). `inventory/ParseursInventaireTest` passe sans modification. — pré-lecture portée par `inventory.PreLectureComposants`, appelée par `PlafondsLecture.lireJson` ; `PlafondsLectureTest` (12 tests) et `ParseursInventaireTest` passent le 2026-11-30
- [x] 1.2 Import depuis une forge : vérifier que le refus par la pré-lecture donne la même issue `REJECTED`, avec le même motif, pour le dépôt concerné, et que les autres dépôts du projet sont importés. Couvre INV-18-S4. Vérification : `chain/BornesImportsTest` (cas `inv17S4` adapté) passe. — état (2026-12-01) : `chain/BornesImportsTest.inv18S4SbomTropRicheDUnDepotRefuseeAvantLaFinDuDocument` passe : une SBOM de forge trop riche et à fin illisible est refusée avec le motif du plafond
- [x] 1.3 Corriger la Javadoc de `PlafondsLecture` et le commentaire `application.properties:103-105` (D2). Couvre AUD-PER-38. Vérification : relecture. `mvn -B -f argos-server/pom.xml verify` passe (PMD et Checkstyle compris). — Javadoc de `PlafondsLecture` et commentaire d'`application.properties` réécrits ; `mvn -B clean verify` du 2026-11-30 sans erreur de compilation, PMD ni Checkstyle sur ces fichiers

## 2. Documentation durable

- [x] 2.1 Fiche `/docs/specifications/inventaire-sbom.md` : INV-18, statut [PROPOSITION] avec lien vers ce changement, ligne de la matrice et tests. Mettre à jour arc42 §8.3 (entrées externes bornées : taille, pré-lecture, arbre). Couvre INV-18. Vérification : `node scripts/verifier-docs.mjs` est sans erreur. — fiche (INV-18, scénarios, preuves), arc42 §8.3 ; `node scripts/verifier-docs.mjs` sans erreur le 2026-11-30

## 3. Vérifications d'intégration

- [x] 3.1 Valider le changement. Vérification : `openspec validate borner-memoire-lecture-inventaire --strict` réussit.
- [x] 3.2 Lancer la CI locale du serveur et des outils, et `archgate check`. Vérification : tout est vert. — état (2026-12-01) : `mvn -B -f argos-server/pom.xml clean verify` réussit (1 551 tests, 0 échec, 1 ignoré, 4 tests d'intégration, PMD et seuils JaCoCo tenus) ; `node --test scripts/*.test.mjs "e2e/performance/*.test.mjs"` 106/106, `verifier-docs`, `verifier-nommage`, `verifier-configuration` sans erreur, `archgate check` sans violation

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| INV-18 | INV-18-S1 | D1, INV-1 / DC-1 | 1.1 | `inventory/PlafondsLectureTest` (cas ajouté) | passe le 2026-11-30 (`PlafondsLectureTest.inv18S1…`, deux cas) |
| INV-18 | INV-18-S2 | D1, INV-3 / DC-1 | 1.1 | `inventory/PlafondsLectureTest` (imbriqués, concordance) | passe le 2026-11-30 (`inv18S2…`, `inv18S5ImbriquesAuPlafondLus`) |
| INV-18 | INV-18-S3 | D1, INV-3 / DC-1 | 1.1 | `inventory/PlafondsLectureTest` (`package.json`) | passe le 2026-11-30 (`inv18S3…`) |
| INV-18 | INV-18-S4 | D1 / DC-1 | 1.2 | `chain/BornesImportsTest` (`inv17S4` adapté) | non exécuté sur le poste (Keycloak des Dev Services hors délai) ; CI à confirmer |
| INV-18 | INV-18-S5 | D1, INV-2 | 1.1 | `inventory/PlafondsLectureTest.inv17S5DocumentAuPlafond`, `inventory/ParseursInventaireTest` | passe le 2026-11-30 (`inv17S5DocumentAuPlafond`, `ParseursInventaireTest`) |
| — (Javadoc) | — | D2 | 1.3 | relecture | relue le 2026-11-30 |

## Workflow follow-up

- Archiver `borner-imports-inventaire` (INV-17) avant ce changement : INV-18 complète INV-17 dans la spec principale.
- Basculer dans la fiche `inventaire-sbom` le statut [PROPOSITION] d'INV-18 en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement seulement sur demande explicite, après revue (`openspec archive borner-memoire-lecture-inventaire`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/borner-memoire-lecture-inventaire/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
