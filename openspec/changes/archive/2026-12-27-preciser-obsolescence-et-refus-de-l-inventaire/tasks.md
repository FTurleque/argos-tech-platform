# Tâches : préciser l'obsolescence d'une SBOM et les refus de l'inventaire

Partie touchée : Inventaire et forges (tests de `argos-server`) et documentation durable. Le code de production ne change que par la Javadoc d'`InventoryService` (tâche 5.3) : le refus d'INV-13-S11 y est déjà. Chaque test doit passer dès son écriture ; un test qui échoue révèle un écart entre le code et la spec, à consigner dans la fiche (« Écarts constatés ») sans adapter ni l'exigence ni le test.

Fichiers de test : `argos-server/src/test/java/io/argos/chain/InventoryTest.java`, `argos-server/src/test/java/io/argos/chain/ConsultationInventaireTest.java`, `argos-server/src/test/java/io/argos/api/inventaire/ImportManuelTest.java` et `argos-server/src/test/java/io/argos/api/inventaire/AdministrationProjetsTest.java` (application démarrée, base réelle, jetons réels) ; `argos-server/src/test/java/io/argos/inventory/PlafondsLectureTest.java` (lecteur seul) ; `argos-server/src/test/java/io/argos/chain/BornesImportsTest.java` pour le renommage de la tâche 2.12. Commande ciblée d'un groupe : `mvn -B -f argos-server/pom.xml clean test -Dtest=<Classe>`, un seul Maven à la fois dans le worktree.

## 1. Obsolescence et version de schéma (INV-03, INV-05)

- [x] 1.1 Nommer « inv03S3SbomObsolete » le test à 31 jours d'`InventoryTest`, sans retirer d'assertion — couvre INV-03-S3 — vérification : le test passe
- [x] 1.2 Écrire dans `InventoryTest` le test « inv03S4SbomDeTrenteJoursExactsNonObsolete » : horloge fixée par `argos-server/src/test/java/io/argos/testsupport/HorlogeReglable.java`, SBOM générée 30 jours exactement avant l'instant de l'horloge, `ageDays` égal à 30 et `obsolete` faux — couvre INV-03-S4 — vérification : le test passe
- [x] 1.3 Écrire dans `InventoryTest` le test « inv03S5SbomDeTrenteJoursEtUneSecondeObsolete » : même montage, SBOM générée 30 jours et une seconde avant, `ageDays` égal à 30 et `obsolete` vrai ; il s'apparie à 1.2, qui prouve que le même montage donne `obsolete` faux — couvre INV-03-S5 — vérification : le test passe
- [x] 1.4 Écrire le test « inv05S2VersionDeSchemaNonAcceptee » (version `1.4`, statut `REJECTED`, motif des imports refusés citant `1.4`, `1.5` et `1.6`, inventaire en place inchangé), et ajouter à `chain/InventoryTest#inv05S1SbomNonConformeRefuseeEtMotifConsultable`, qui garde son cas de la version `1.4`, celui d'un document qui n'est pas du CycloneDX — couvre INV-05-S1, INV-05-S2 — vérification : les deux tests passent, aucune assertion retirée
- [x] 1.5 Écrire dans `InventoryTest` le test « inv03S6SbomSansDateDeGenerationObsolete » : SBOM CycloneDX conforme sans `metadata.timestamp`, `obsolete` vrai et `ageDays` absent ; il s'apparie à 1.2, où une SBOM datée de 30 jours donne `obsolete` faux et un âge — couvre INV-03-S6 — vérification : le test passe

## 2. Pagination, détachement, import manuel, imbrication (INV-06, INV-12, INV-13, INV-17)

- [x] 2.1 Écrire dans `ConsultationInventaireTest` le test « inv06S5TailleDePageALaBorneHaute » : inventaire de 201 composants, `size=200`, réponse de taille 200 portant 200 composants — couvre INV-06-S5 — vérification : le test passe
- [x] 2.2 Écrire le test « inv06S6TailleDePageAuDelaDeLaBorneHaute » : même inventaire, `size=201`, réponse 200 de taille 200, 200 composants, total 201 ; il s'apparie à 2.1 — couvre INV-06-S6 — vérification : le test passe
- [x] 2.3 Extraire de `chain/ConsultationInventaireTest#bornesDePagination` l'assertion de la taille 0 ramenée à 1 dans un test « inv06S7TailleDePageSousLaBorneBasse » ; la méthode d'origine garde ses autres assertions — couvre INV-06-S7 — vérification : les deux tests passent
- [x] 2.4 Écrire le test « inv06S8TailleDePageNonPrecisee » : inventaire de 201 composants, aucun paramètre `size`, réponse de taille 50 portant 50 composants — couvre INV-06-S8 — vérification : le test passe
- [x] 2.5 Écrire dans `AdministrationProjetsTest`, sans toucher à `api/inventaire/AdministrationProjetsTest#inv12S3DetachementDUnDepot` (second détachement : 404), un test « inv12S7DetachementDUnDepotInconnu » : identifiant qu'aucun dépôt du projet ne porte, 404, nombre de lignes de `project_repository` et composants de l'inventaire inchangés ; assertion positive appariée : le détachement d'un dépôt du projet répond 204 (INV-12-S3) — couvre INV-12-S7 — vérification : les deux tests passent
- [x] 2.6 Extraire de `api/inventaire/ImportManuelTest#inv13S6Lecteur` le cas du non-membre dans un test « inv13S7AppelantDUnAutreEspace » : envoi d'une SBOM, envoi de manifestes et relance par un compte non membre, 404 à chaque fois, trois lignes `NON_MEMBRE` dans `refus_acces`, inventaire en place inchangé, aucune ligne dans `inventory_import_failure` ; assertion positive appariée : le contributeur de l'espace importe la même SBOM (INV-13-S1) — couvre INV-13-S7 — vérification : le test passe, `inv13S6Lecteur` garde ses assertions du lecteur
- [x] 2.7 Extraire de la même méthode le cas du projet inconnu dans un test « inv13S8ProjetInconnu » : SBOM, manifestes et relance sur un identifiant aléatoire, 404, aucune ligne de plus dans `refus_acces` — couvre INV-13-S8 — vérification : le test passe
- [x] 2.8 Écrire dans `ImportManuelTest` le test « inv13S9DocumentALaTailleMaximale » : SBOM CycloneDX conforme de 20 971 520 octets exactement, la taille étant atteinte par des espaces entre les jetons et non par une seule chaîne (design.md, « Risques »), statut `IMPORTED` — couvre INV-13-S9 — vérification : le test passe
- [x] 2.9 Écrire le test « inv13S10DocumentDUnOctetAuDelaDeLaTailleMaximale » : même document, un octet de plus, sur un projet doté d'un inventaire ; statut `REJECTED`, motif citant 20 971 521 octets, inventaire inchangé, un échec dans `GET …/inventory/failures` ; il s'apparie à 2.8 — couvre INV-13-S10 — vérification : le test passe
- [x] 2.10 Écrire dans `PlafondsLectureTest` le test « inv17S6ImbricationAuPlafond » : SBOM CycloneDX conforme imbriquée sur le plafond exactement (celui de la classe, puis 64), objet racine compris, lue sans refus, un niveau de plus étant refusé ; il s'apparie à `inventory/PlafondsLectureTest#inv17S3ImbricationExcessive`, ramené à un niveau de plus que le plafond ; et dans `ImportManuelTest` « inv17S6ImbricationAuPlafondImportee » (64 niveaux par l'API, `IMPORTED`) — couvre INV-17-S6 — vérification : les trois tests passent
- [x] 2.11 Essayer l'envoi d'une SBOM d'un octet de plus que `quarkus.http.limits.max-body-size` sur un projet doté d'un inventaire — couvre le scénario prévu pour Q-4 — vérification : essai du 2026-12-27 dans `ImportManuelTest`, `java.net.SocketException` pendant l'écriture du corps, aucun 413 lu ; selon la décision du porteur du projet du 2026-12-27, le scénario est retiré du delta avec son test, et l'écart est consigné dans la fiche (« Écarts constatés »)
- [x] 2.12 Nommer « inv18S5DocumentAuPlafond » (`BornesImportsTest`) et « inv18S5DocumentAuPlafondLu » (`PlafondsLectureTest`) les tests du document au plafond de composants, Javadoc citant INV-18-S5, sans retirer d'assertion — couvre le retrait d'INV-17, scénario 5 — vérification : les deux tests passent, aucune méthode ne cite plus l'ancien identifiant

## 3. Documentation durable

- [x] 3.1 Mettre à jour la fiche [/docs/specifications/inventaire-sbom.md](/docs/specifications/inventaire-sbom.md) : en-tête (ce changement, RI-10), « Qualités mesurables » et question Q-3 du changement d'origine (seuil strict compté depuis la date de génération, bornes de pagination, décisions du 2026-12-24), interprétation d'INV-03 (SBOM sans date de génération : règle validée, INV-03-S6), critères d'acceptation, traçabilité, noms de tests renommés, réponses du porteur du projet du 2026-12-24 à Q-1 à Q-5 ; l'écart d'INV-04 et la Javadoc fausse de `InventoryService#detacherDepot`, corrigés dans le code, ne sont pas consignés — couvre INV-03, INV-05, INV-06, INV-12, INV-13, INV-17 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 Préciser dans la fiche le libellé de la décision de DF-INV-2 : « SBOM générée depuis strictement plus de 30 jours, ou sans date ? » — couvre INV-03 — vérification : `node scripts/verifier-docs.mjs` sans erreur, rendu du diagramme relu
- [x] 3.3 Mettre à jour le registre [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de `inventaire-sbom` (ce changement) ; l'inventaire OpenSpec et les liens vers l'archive sont tenus par le pilote de la campagne à l'archivage — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.4 Arc42, diagrammes `D-nn` et ADR : aucune mise à jour, aucune frontière ni décision structurante ne changeant ; glossaire (§12) : l'entrée « Import manuel » dit le refus des manifestes sur un inventaire issu d'une SBOM — vérification : relecture de arc42 §6 et §12 ; aucune occurrence d'« obsolète »
- [x] 3.5 Reporter DC-1 dans la fiche sous le titre « DF-INV-7 — Import manuel de manifestes », avec son tableau, et l'inscrire à l'inventaire des `DF-*` du registre — couvre INV-13 — vérification : `node scripts/verifier-docs.mjs` sans erreur, rendu regardé avec `mmdc`
- [x] 3.6 Retirer INV-17, scénario 5 (« Document au plafond »), dans le même commit, de `openspec/specs/inventaire-sbom/spec.md` et du bloc MODIFIED d'INV-17 de ce delta, puis corriger dans la fiche la liste des scénarios d'INV-17 — couvre ce retrait (décision du porteur du projet, 2026-12-24, Q-5) — vérification : `openspec validate preciser-obsolescence-et-refus-de-l-inventaire --strict` et `node scripts/verifier-docs.mjs` sans erreur

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate preciser-obsolescence-et-refus-de-l-inventaire --strict` réussit
- [x] 4.2 Rejouer les contrôles ciblés des fichiers modifiés, la suite complète étant rejouée sur la branche de campagne — vérification : `node scripts/verifier-docs.mjs`, `node scripts/verifier-configuration.mjs`, `node scripts/verifier-nommage.mjs` et les tests d'architecture d'`argos-server` sans échec
- [x] 4.3 Contrôler les ADR — vérification : `archgate check` sans violation, 7 règles exécutées, 7 réussies
- [x] 4.4 Rejouer les six classes de test touchées — vérification : `mvn -B -f argos-server/pom.xml clean test -Dtest=<classes touchées et io.argos.architecture>` local, 200 tests, aucun échec, aucun sauté (73 dans les six classes, 127 dans les 25 classes d'architecture) ; la suite complète est rejouée sur la branche de campagne

## 5. Refus de l'import manuel de manifestes (INV-13-S11), déjà dans le code

Parties touchées : Inventaire et forges (`inventory`), tests de `argos-server`.

- [x] 5.1 Vérifier que `api/inventaire/ImportManuelTest#inv13S11ManifestesRefusesSurUnInventaireIssuDUneSbom` prouve le refus : statut `REJECTED`, motif qui dit que l'inventaire provient d'une SBOM, origine et composants inchangés, un échec dans `GET …/inventory/failures` — couvre INV-13-S11 — vérification : le test passe ; assertions ajoutées sur le libellé du motif, l'identité des composants et l'échec consultable ; `#inv13S11ManifestesRefusesSurLaSbomDuDepotPrincipal` ajouté pour le dépôt principal
- [x] 5.2 Vérifier dans `InventoryService`, méthode `importManifests`, le refus quand l'inventaire du dépôt cible provient d'une SBOM (échec enregistré, `REJECTED`, motif, inventaire non écrit, aucune recorrélation), et les occurrences voisines : l'import planifié et la relance conservent une SBOM en place sans lire les manifestes (`KEPT`, `InventoryService#lire`) ; la lecture de l'origine précède l'écriture hors de sa transaction (consigné sous DF-INV-7) — couvre INV-13-S11 — vérification : `api/inventaire/ImportManuelTest#inv13S4ImportDeManifestes` et `chain/BornesImportsTest` passent
- [x] 5.3 Corriger la Javadoc de `importManifests` et de `detacherDepot`, et retirer de la fiche l'écart d'INV-04 (« Écarts constatés », DF-INV-6) — couvre INV-13-S11 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 5.4 Vérifier le refus — vérification : même exécution que la tâche 4.4 ; la suite complète est rejouée sur la branche de campagne

## Matrice de traçabilité

« Exécuté » : le test passe dans l'exécution de la tâche 4.4.

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| INV-03 | INV-03-S1, INV-03-S2 | inchangés | — | `chain/InventoryTest#inv03S1EtS2AgeDeLaSbomEtProjetSansSbom` | exécuté |
| INV-03 | INV-03-S3 | design.md, « Contexte technique » | 1.1 | `chain/InventoryTest#inv03S3SbomObsolete` | exécuté |
| INV-03 | INV-03-S4 | design.md, D1 | 1.2 | `chain/InventoryTest#inv03S4SbomDeTrenteJoursExactsNonObsolete` | exécuté |
| INV-03 | INV-03-S5 | design.md, D1 | 1.3 | `chain/InventoryTest#inv03S5SbomDeTrenteJoursEtUneSecondeObsolete` | exécuté |
| INV-03 | INV-03-S6 | design.md, D1 | 1.5 | `chain/InventoryTest#inv03S6SbomSansDateDeGenerationObsolete` | exécuté |
| INV-05 | INV-05-S1 | inchangé | 1.4 | `chain/InventoryTest#inv05S1SbomNonConformeRefuseeEtMotifConsultable` | exécuté |
| INV-05 | INV-05-S2 | design.md, « Contexte technique » | 1.4 | `chain/InventoryTest#inv05S2VersionDeSchemaNonAcceptee` | exécuté |
| INV-06 | INV-06-S1 à INV-06-S4 | inchangés | — | `argos-server/src/test/java/io/argos/chain/ConsultationInventaireTest.java` | exécuté |
| INV-06 | INV-06-S5 | design.md, D2 | 2.1 | `chain/ConsultationInventaireTest#inv06S5TailleDePageALaBorneHaute` | exécuté |
| INV-06 | INV-06-S6 | design.md, D2 | 2.2 | `chain/ConsultationInventaireTest#inv06S6TailleDePageAuDelaDeLaBorneHaute` | exécuté |
| INV-06 | INV-06-S7 | design.md, D2 | 2.3 | `chain/ConsultationInventaireTest#inv06S7TailleDePageSousLaBorneBasse` | exécuté |
| INV-06 | INV-06-S8 | design.md, D2 | 2.4 | `chain/ConsultationInventaireTest#inv06S8TailleDePageNonPrecisee` | exécuté |
| INV-12 | INV-12-S1 à INV-12-S6 | inchangés | — | `argos-server/src/test/java/io/argos/api/inventaire/AdministrationProjetsTest.java` ; `argos-server/src/test/java/io/argos/api/SaisieProjetTest.java` | exécuté, sauf INV-12-S6 (`SaisieProjetTest`, écrit, non rejoué) |
| INV-12 | INV-12-S7 | design.md, « Contexte technique » | 2.5 | `api/inventaire/AdministrationProjetsTest#inv12S7DetachementDUnDepotInconnu` | exécuté |
| INV-13 | INV-13-S1 à INV-13-S6 | inchangés | — | `argos-server/src/test/java/io/argos/api/inventaire/ImportManuelTest.java` | exécuté |
| INV-13 | INV-13-S7 | design.md, « Sécurité et isolation » | 2.6 | `api/inventaire/ImportManuelTest#inv13S7AppelantDUnAutreEspace` | exécuté |
| INV-13 | INV-13-S8 | design.md, « Contexte technique » | 2.7 | `api/inventaire/ImportManuelTest#inv13S8ProjetInconnu` | exécuté |
| INV-13 | INV-13-S9 | design.md, « Contexte technique » | 2.8 | `api/inventaire/ImportManuelTest#inv13S9DocumentALaTailleMaximale` | exécuté |
| INV-13 | INV-13-S10 | design.md, « Contexte technique » | 2.9 | `api/inventaire/ImportManuelTest#inv13S10DocumentDUnOctetAuDelaDeLaTailleMaximale` | exécuté |
| INV-13 | INV-13-S11 | design.md, D4, DC-1 | 5.1, 5.2 | `api/inventaire/ImportManuelTest#inv13S11ManifestesRefusesSurUnInventaireIssuDUneSbom`, `#inv13S11ManifestesRefusesSurLaSbomDuDepotPrincipal` | exécuté |
| INV-17 | INV-17-S1 à INV-17-S4 | inchangés | — | `argos-server/src/test/java/io/argos/chain/BornesImportsTest.java` ; `argos-server/src/test/java/io/argos/inventory/PlafondsLectureTest.java` | exécuté |
| INV-17 | scénario 5 (retiré, doublon d'INV-18-S5) | design.md, D5 | 2.12, 3.6 | `chain/BornesImportsTest#inv18S5DocumentAuPlafond` ; `inventory/PlafondsLectureTest#inv18S5DocumentAuPlafondLu` | exécuté |
| INV-17 | INV-17-S6 | design.md, « Contexte technique » | 2.10 | `inventory/PlafondsLectureTest#inv17S6ImbricationAuPlafond` ; `api/inventaire/ImportManuelTest#inv17S6ImbricationAuPlafondImportee` | exécuté |

## Workflow follow-up

- Q-1 à Q-5 de la proposition sont répondues le 2026-12-24 ; Q-1 est commune avec le changement `preciser-obsolescence-et-transitions-des-impacts`.

- Corriger la ligne Source d'INV-15 et d'INV-16 (chemin de `sprints.md`) directement dans la spec de référence, hors de ce changement.
- L'archivage est mené par le pilote de la campagne, qui met à jour l'inventaire OpenSpec du registre et les liens ; après archivage, remplacer dans la fiche les liens vers `/openspec/changes/archive/2026-12-27-preciser-obsolescence-et-refus-de-l-inventaire/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
