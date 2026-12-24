# Tâches : préciser l'obsolescence d'une SBOM et les refus de l'inventaire

Partie touchée : Inventaire et forges (tests de `argos-server`) et documentation durable. Aucun code de production n'est modifié : chaque test ci-dessous doit passer dès son écriture ; un test qui échoue révèle un écart entre le code et la spec, à consigner dans la fiche (« Écarts constatés ») sans adapter ni l'exigence ni le test.

Fichiers de test : `argos-server/src/test/java/io/argos/chain/InventoryTest.java`, `argos-server/src/test/java/io/argos/chain/ConsultationInventaireTest.java`, `argos-server/src/test/java/io/argos/api/inventaire/ImportManuelTest.java` et `argos-server/src/test/java/io/argos/api/inventaire/AdministrationProjetsTest.java` (application démarrée, base réelle, jetons réels) ; `argos-server/src/test/java/io/argos/inventory/PlafondsLectureTest.java` (lecteur seul). Commande ciblée d'un groupe : `mvn -B -f argos-server/pom.xml clean verify -Dit.test=<Classe>`, un seul Maven à la fois dans le worktree.

## 1. Obsolescence et version de schéma (INV-03, INV-05)

- [ ] 1.1 Renommer `chain/InventoryTest#sbomDePlusDeTrenteJoursObsolete` en « inv03S3SbomObsolete », sans retirer d'assertion — couvre INV-03-S3 — vérification : le test passe
- [ ] 1.2 Écrire dans `InventoryTest` le test « inv03S4SbomDeTrenteJoursExactsNonObsolete » : horloge fixée par `argos-server/src/test/java/io/argos/testsupport/HorlogeReglable.java`, SBOM générée 30 jours exactement avant l'instant de l'horloge, `ageDays` égal à 30 et `obsolete` faux — couvre INV-03-S4 — vérification : le test passe
- [ ] 1.3 Écrire dans `InventoryTest` le test « inv03S5SbomDeTrenteJoursEtUneSecondeObsolete » : même montage, SBOM générée 30 jours et une seconde avant, `ageDays` égal à 30 et `obsolete` vrai ; il s'apparie à 1.2, qui prouve que le même montage donne `obsolete` faux — couvre INV-03-S5 — vérification : le test passe
- [ ] 1.4 Extraire de `chain/InventoryTest#inv05S1SbomNonConformeRefuseeEtMotifConsultable` le cas de la version `1.4` dans un test « inv05S2VersionDeSchemaNonAcceptee » (statut `REJECTED`, motif des imports refusés citant `1.4`, `1.5` et `1.6`, inventaire en place inchangé), et donner à la méthode d'origine un document qui n'est pas du CycloneDX, avec les mêmes assertions — couvre INV-05-S1, INV-05-S2 — vérification : les deux tests passent, aucune assertion retirée

## 2. Pagination, détachement, import manuel, imbrication (INV-06, INV-12, INV-13, INV-17)

- [ ] 2.1 Écrire dans `ConsultationInventaireTest` le test « inv06S5TailleDePageALaBorneHaute » : inventaire de 201 composants, `size=200`, réponse de taille 200 portant 200 composants — couvre INV-06-S5 — vérification : le test passe
- [ ] 2.2 Écrire le test « inv06S6TailleDePageAuDelaDeLaBorneHaute » : même inventaire, `size=201`, réponse 200 de taille 200, 200 composants, total 201 ; il s'apparie à 2.1 — couvre INV-06-S6 — vérification : le test passe
- [ ] 2.3 Extraire de `chain/ConsultationInventaireTest#bornesDePagination` l'assertion de la taille 0 ramenée à 1 dans un test « inv06S7TailleDePageSousLaBorneBasse » ; la méthode d'origine garde ses autres assertions — couvre INV-06-S7 — vérification : les deux tests passent
- [ ] 2.4 Écrire le test « inv06S8TailleDePageNonPrecisee » : inventaire de 201 composants, aucun paramètre `size`, réponse de taille 50 portant 50 composants — couvre INV-06-S8 — vérification : le test passe
- [ ] 2.5 Extraire de `api/inventaire/AdministrationProjetsTest#inv12S3DetachementDUnDepot` l'assertion du second détachement dans un test « inv12S7DetachementDUnDepotInconnu » : identifiant qu'aucun dépôt du projet ne porte, 404, nombre de lignes de `project_repository` et composants de l'inventaire inchangés ; assertion positive appariée : le détachement d'un dépôt du projet répond 204 (INV-12-S3) — couvre INV-12-S7 — vérification : les deux tests passent
- [ ] 2.6 Extraire de `api/inventaire/ImportManuelTest#inv13S6Lecteur` le cas du non-membre dans un test « inv13S7AppelantDUnAutreEspace » : envoi d'une SBOM, envoi de manifestes et relance par un compte non membre, 404 à chaque fois, trois lignes `NON_MEMBRE` dans `refus_acces`, inventaire en place inchangé, aucune ligne dans `inventory_import_failure` ; assertion positive appariée : le contributeur de l'espace importe la même SBOM (INV-13-S1) — couvre INV-13-S7 — vérification : le test passe, `inv13S6Lecteur` garde ses assertions du lecteur
- [ ] 2.7 Extraire de la même méthode le cas du projet inconnu dans un test « inv13S8ProjetInconnu » : SBOM, manifestes et relance sur un identifiant aléatoire, 404, aucune ligne de plus dans `refus_acces` — couvre INV-13-S8 — vérification : le test passe
- [ ] 2.8 Écrire dans `ImportManuelTest` le test « inv13S9DocumentALaTailleMaximale » : SBOM CycloneDX conforme de 20 971 520 octets exactement, la taille étant atteinte par des espaces entre les jetons et non par une seule chaîne (design.md, « Risques »), statut `IMPORTED` — couvre INV-13-S9 — vérification : le test passe
- [ ] 2.9 Écrire le test « inv13S10DocumentDUnOctetAuDelaDeLaTailleMaximale » : même document, un octet de plus, sur un projet doté d'un inventaire ; statut `REJECTED`, motif citant 20 971 521 octets, inventaire inchangé, un échec dans `GET …/inventory/failures` ; il s'apparie à 2.8 — couvre INV-13-S10 — vérification : le test passe
- [ ] 2.10 Écrire dans `PlafondsLectureTest` le test « inv17S6ImbricationAuPlafond » : SBOM CycloneDX conforme imbriquée sur le plafond de la classe de test exactement, objet racine compris, lue sans refus ; il s'apparie à `inventory/PlafondsLectureTest#inv17S3ImbricationExcessive`, à ramener à un niveau de plus exactement s'il en ajoute davantage — couvre INV-17-S6 — vérification : les deux tests passent

## 3. Documentation durable

- [ ] 3.1 Mettre à jour la fiche [/docs/specifications/inventaire-sbom.md](/docs/specifications/inventaire-sbom.md) : en-tête (ce changement, RI-10), « Qualités mesurables » et question Q-3 du changement d'origine (seuil strict, décision du 2026-12-24), interprétation d'INV-03 (SBOM sans date : question Q-1 de ce changement), critères d'acceptation, traçabilité, noms de tests renommés, et dans « Écarts constatés » la Javadoc fausse de `InventoryService#detacherDepot` ; ne pas toucher à l'écart d'INV-04 — couvre INV-03, INV-05, INV-06, INV-12, INV-13, INV-17 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.2 Préciser dans la fiche le libellé de la décision de DF-INV-2 : « SBOM générée depuis strictement plus de 30 jours ? » — couvre INV-03 — vérification : `node scripts/verifier-docs.mjs` sans erreur, rendu du diagramme relu
- [x] 3.3 Mettre à jour le registre [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de `inventaire-sbom` (ce changement, en cours) et tableau « Inventaire OpenSpec » (RI-5, RI-6) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.4 Arc42, glossaire, diagrammes et ADR : aucune mise à jour, aucune vue n'étant dessinée et aucun terme, frontière ni décision ne changeant — vérification : relecture de arc42 §6 et §12 pour le mot « obsolète », résultat noté ici

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate preciser-obsolescence-et-refus-de-l-inventaire --strict` réussit
- [ ] 4.2 Rejouer les contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` sans échec
- [ ] 4.3 Contrôler les ADR — vérification : `archgate check` sans violation, en relevant le nombre de règles exécutées (un total de 0 ne prouve rien)
- [ ] 4.4 Rejouer les cinq classes de test touchées — vérification, agent : `mvn -B -f argos-server/pom.xml clean verify` local, décomptes de tests et de tests sautés notés ici
- [ ] 4.5 Même vérification par l'intégration continue — vérification, CI : job du serveur vert sur la pull request

## Matrice de traçabilité

Preuves existantes : « écrit » signifie présent dans le dépôt, non exécuté pour ce changement.

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| INV-03 | INV-03-S1, INV-03-S2 | inchangés | — | `chain/InventoryTest#inv03S1EtS2AgeDeLaSbomEtProjetSansSbom` | écrit |
| INV-03 | INV-03-S3 | design.md, « Contexte technique » | 1.1 | `chain/InventoryTest#sbomDePlusDeTrenteJoursObsolete` | à renommer |
| INV-03 | INV-03-S4 | design.md, D1 | 1.2 | « inv03S4SbomDeTrenteJoursExactsNonObsolete » | à écrire |
| INV-03 | INV-03-S5 | design.md, D1 | 1.3 | « inv03S5SbomDeTrenteJoursEtUneSecondeObsolete » | à écrire |
| INV-05 | INV-05-S1 | inchangé | 1.4 | `chain/InventoryTest#inv05S1SbomNonConformeRefuseeEtMotifConsultable` | à compléter |
| INV-05 | INV-05-S2 | design.md, « Contexte technique » | 1.4 | « inv05S2VersionDeSchemaNonAcceptee » | à renommer |
| INV-06 | INV-06-S1 à INV-06-S4 | inchangés | — | `argos-server/src/test/java/io/argos/chain/ConsultationInventaireTest.java` | écrit |
| INV-06 | INV-06-S5 | design.md, D2 | 2.1 | « inv06S5TailleDePageALaBorneHaute » | à écrire |
| INV-06 | INV-06-S6 | design.md, D2 | 2.2 | « inv06S6TailleDePageAuDelaDeLaBorneHaute » | à écrire |
| INV-06 | INV-06-S7 | design.md, D2 | 2.3 | « inv06S7TailleDePageSousLaBorneBasse » | à renommer |
| INV-06 | INV-06-S8 | design.md, D2 | 2.4 | « inv06S8TailleDePageNonPrecisee » | à écrire |
| INV-12 | INV-12-S1 à INV-12-S6 | inchangés | — | `argos-server/src/test/java/io/argos/api/inventaire/AdministrationProjetsTest.java` ; `argos-server/src/test/java/io/argos/api/SaisieProjetTest.java` | écrit |
| INV-12 | INV-12-S7 | design.md, « Contexte technique » | 2.5 | « inv12S7DetachementDUnDepotInconnu » | à renommer et compléter |
| INV-13 | INV-13-S1 à INV-13-S6 | inchangés | — | `argos-server/src/test/java/io/argos/api/inventaire/ImportManuelTest.java` | écrit |
| INV-13 | INV-13-S7 | design.md, « Sécurité et isolation » | 2.6 | « inv13S7AppelantDUnAutreEspace » | à renommer et compléter |
| INV-13 | INV-13-S8 | design.md, « Contexte technique » | 2.7 | « inv13S8ProjetInconnu » | à renommer et compléter |
| INV-13 | INV-13-S9 | design.md, « Contexte technique » | 2.8 | « inv13S9DocumentALaTailleMaximale » | à écrire |
| INV-13 | INV-13-S10 | design.md, « Contexte technique » | 2.9 | « inv13S10DocumentDUnOctetAuDelaDeLaTailleMaximale » | à écrire |
| INV-17 | INV-17-S1 à INV-17-S5 | inchangés | — | `argos-server/src/test/java/io/argos/chain/BornesImportsTest.java` ; `argos-server/src/test/java/io/argos/inventory/PlafondsLectureTest.java` | écrit |
| INV-17 | INV-17-S6 | design.md, « Contexte technique » | 2.10 | « inv17S6ImbricationAuPlafond » | à écrire |

## Workflow follow-up

- Poser Q-1 à Q-5 de la proposition au porteur du projet ; Q-1 est commune avec le changement `preciser-obsolescence-et-transitions-des-impacts`.
- Corriger la Javadoc de `InventoryService#detacherDepot` par un changement de code distinct.
- Corriger la ligne Source d'INV-15 et d'INV-16 (chemin de `sprints.md`) directement dans la spec de référence, hors de ce changement.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive preciser-obsolescence-et-refus-de-l-inventaire`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/preciser-obsolescence-et-refus-de-l-inventaire/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
