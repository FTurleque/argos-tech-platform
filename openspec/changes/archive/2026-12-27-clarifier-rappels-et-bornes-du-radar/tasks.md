# Tâches : clarifier les rappels et les bornes du radar

Parties touchées : « Veilles spécialisées » (capacité `radar-standards`), tests de « Surfaces », « Alertes et diffusion », « Catalogue et profils », « Corrélation et impacts » et « IHM ». Aucun code de production n'est modifié. Un scénario dont le test échoue révèle un écart : il se consigne dans la fiche, le scénario ne se réécrit pas et aucun test n'est affaibli.

Tests du serveur : `argos-server/src/test/java/io/argos/chain/RadarStandardsTest.java` (groupe 1) et `argos-server/src/test/java/io/argos/chain/RadarBornesEtRefusTest.java` (groupe 2), application démarrée et base réelle, sur l'appui commun `argos-server/src/test/java/io/argos/chain/AppuiRadarStandards.java` : une seule classe dépasserait 800 lignes ; `argos-server/src/test/java/io/argos/catalog/standard/SaisieStandardTest.java` (unitaire). Tests de l'IHM : `argos-ui/tests/vues/radar.spec.ts` et `argos-ui/tests/vues/espaces.spec.ts` (Vitest).

Preuve des groupes 1 et 2, exécutée le 2026-12-27 : `RadarStandardsTest` 15 tests, `RadarBornesEtRefusTest` 12, `SaisieStandardTest` 3, sans échec ; `radar.spec.ts` et `espaces.spec.ts` 66 tests, sans échec.

## 1. Tests existants à renommer ou à compléter

- [x] 1.1 RAD-01-S3 — sortir de `SaisieStandardTest#rad01S2JustificationManquante` l'assertion « ADOPT sans version » dans une méthode `rad01S3AdoptSansVersion`, sans retirer les autres assertions — vérification : `mvn -B -f argos-server/pom.xml -P sans-docker clean test -Dtest=SaisieStandardTest` passe
- [x] 1.2 RAD-02-S3, RAD-13-S2 — `RadarStandardsTest#rad02S1Lecteur` les prouve déjà (404 du non-membre en lecture, 403 du lecteur sur les jours de rappel, refus comptés) : citer les deux scénarios dans sa Javadoc et ajouter l'assertion que les jours de rappel restent 30, 7 et 0 après le 403 — vérification : `mvn -B -f argos-server/pom.xml clean test -Dtest=RadarStandardsTest` passe (commande du groupe, une seule exécution Maven à la fois)
- [x] 1.3 RAD-03-S10, RAD-03-S11 — dans `RadarStandardsTest#rad03S1Horizon30Jours`, ajouter au 400 de l'horizon `10ans` l'assertion du champ nommé (`attribut` égal à `horizon`), et au 404 du non-membre celle du refus journalisé ; citer S10 et S11 dans la Javadoc — vérification : commande du groupe
- [x] 1.4 RAD-04-S2, RAD-04-S3, RAD-04-S5 — `RadarStandardsTest#rad04S1RappelAJ30` les prouve déjà (rejeu, J-29, J-7, J0) : citer les trois scénarios dans sa Javadoc — vérification : commande du groupe
- [x] 1.5 RAD-04-S4, RAD-12-S1, RAD-13-S1 — nommer `rad04S4JoursReglesParLEspace` le test des jours de rappel réglés par l'espace et citer les trois scénarios dans sa Javadoc, la fiche citant ce nom (tâche 3.1) — vérification : commande du groupe, et `node scripts/verifier-docs.mjs` sans ancre de méthode cassée
- [x] 1.6 RAD-05-S2 à RAD-05-S6, RAD-06-S2, RAD-06-S3 — `RadarStandardsTest#rad05S1VersionPlusMaintenue` et `RadarStandardsTest#rad06S1PassageEnHold` les prouvent déjà : citer les scénarios dans leur Javadoc — vérification : commande du groupe
- [x] 1.7 RAD-09-S5 — renommer le test « affiche le refus d'un espace dont l'utilisateur n'est pas membre » de `argos-ui/tests/vues/radar.spec.ts` en le préfixant de `RAD-09-S5`, et y ajouter l'assertion qu'aucune échéance, dette, entrée ni suggestion n'est affichée, appariée à l'assertion positive du message d'espace introuvable — vérification : `npm --prefix argos-ui test -- radar` passe
- [x] 1.8 RAD-14-S1, RAD-14-S3, RAD-14-S5 — `RadarStandardsTest#rad02S2SuggestionDeLIa` les prouve déjà : citer les scénarios dans sa Javadoc et ajouter au 409 les assertions du code `SUGGESTION_DECIDEE` et de l'état conservé, au 403 celle de l'absence d'effet — vérification : commande du groupe

## 2. Tests à écrire

- [x] 2.1 RAD-02-S4 — écrire `rad02S4ModificationParUnAutreEspace` dans `RadarBornesEtRefusTest` : `PUT …/standards` par le compte extérieur, 404, refus journalisé, statut inchangé (assertion positive : l'entrée existe et vaut ADOPT) — vérification : `mvn -B -f argos-server/pom.xml clean test -Dtest=RadarBornesEtRefusTest` passe
- [x] 2.2 RAD-03-S2 à RAD-03-S9 — écrire `rad03BornesDesHorizons` dans `RadarBornesEtRefusTest` : échéances au jour courant, à la veille, au terme et au lendemain du terme de `30j`, `6m` et `1a`, calculées depuis l'horloge du test ; chaque absence est appariée à la présence de l'échéance à la borne — vérification : commande de 2.1
- [x] 2.3 RAD-04-S6 — écrire `rad04S6MembreDUnAutreEspace` dans `RadarBornesEtRefusTest` : un espace voisin dont un projet utilise la même technologie ; les membres de l'espace reçoivent le rappel, le compte extérieur n'a aucune alerte `RAPPEL` — vérification : commande de 2.1
- [x] 2.4 RAD-06-S4, RAD-06-S5 — écrire `rad06S4TechnologieSansProjet` dans `RadarBornesEtRefusTest` et `rad06S5ChangementSansStatutNiVersion` : la modification est enregistrée (ligne d'historique présente) et aucune alerte `ANNONCE` n'est créée, une fois l'observateur asynchrone achevé (exécuteur inactif) ; le même test observe ensuite une annonce, dès qu'un projet utilise la technologie ou que la version change — vérification : commande de 2.1
- [x] 2.5 RAD-12-S2 à RAD-12-S9 — écrire `rad12BornesDesJoursDeRappel` dans `RadarBornesEtRefusTest` : dix valeurs, onze valeurs distinctes, onze valeurs dont un doublon (dix distinctes), liste vide, 365, 366, 0 et -1 ; chaque refus vérifie le 400, le champ `rappelsJours` et les jours relus inchangés — vérification : commande de 2.1
- [x] 2.6 RAD-13-S3, RAD-13-S4 — écrire `rad13AppelantDUnAutreEspace` dans `RadarBornesEtRefusTest` : `GET` et `PUT …/parametres` par le compte extérieur, 404, refus journalisés, jours relus inchangés par l'administrateur — vérification : commande de 2.1
- [x] 2.7 RAD-14-S2, RAD-14-S4, RAD-14-S6, RAD-14-S7 — écrire `rad14S2Rejet` dans `RadarBornesEtRefusTest`, `rad14S4DecisionInconnue`, `rad14S6AppelantDUnAutreEspace` et `rad14S7SuggestionDUnAutreEspace` : état de la suggestion, statut du référentiel et nombre de lignes d'historique vérifiés après chaque demande — vérification : commande de 2.1
- [x] 2.8 RAD-09-S3, RAD-09-S4 — écrire dans `argos-ui/tests/vues/radar.spec.ts` « RAD-09-S3 : l'administrateur refuse une suggestion » (décision `REJETER` envoyée, annonce, référentiel affiché inchangé) et « RAD-09-S4 : le refus du serveur s'affiche » (409 simulé, message affiché, référentiel inchangé) — vérification : `npm --prefix argos-ui test -- radar` passe
- [x] 2.9 RAD-11-S4, RAD-11-S5 — écrire dans `argos-ui/tests/vues/espaces.spec.ts` « RAD-11-S4 : des doublons saisis sont enregistrés sans refus » (envoi de `[15, 2, 15]`, affichage de la réponse `[15, 2]`) et « RAD-11-S5 : une saisie qui n'est pas une suite d'entiers n'est pas envoyée » (aucun `PUT`, message, saisie gardée) — vérification : `npm --prefix argos-ui test -- espaces` passe
- [x] 2.10 RAD-11-S1 à RAD-11-S3 — les tests existants de `argos-ui/tests/vues/espaces.spec.ts` portent ces identifiants et prouvent les scénarios précisés : cités dans la fiche, sans modification — vérification : commande de 2.9
- [x] 2.11 RAD-04-S7 — écrire `rad04S7CorrectifNonRappele` dans `RadarBornesEtRefusTest` : un correctif daté du jour courant d'une technologie utilisée par un projet de l'espace, sans réglage de rappels ; après la tâche quotidienne, aucune alerte `RAPPEL` ne porte sur ce correctif, et le radar de l'espace le présente (assertion positive appariée) ; une sortie du même jour est rappelée par la même exécution ; le jour courant est `LectureHeure.jour(horloge)`, comme pour la tâche quotidienne — vérification : commande de 2.1

## 3. Documentation durable et décisions

- [x] 3.1 Mettre à jour la fiche `/docs/specifications/radar-standards.md` : citer ce changement dans l'en-tête (RI-10) ; ligne « Jours de rappel » des entrées (doublons retirés, RAD-12, RAD-13) ; règles métier de RAD-03, RAD-04, RAD-05 et lignes de RAD-12 à RAD-14 ; « Écarts constatés » (aide de la saisie, horizon par défaut sans exigence ; les correctifs non rappelés et le compte des valeurs avant le retrait des doublons en sortent, RAD-04 et RAD-12 les énonçant) ; « Traçabilité » (scénarios et tests des groupes 1 et 2, nouveau nom de la méthode de la tâche 1.5) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 Mettre à jour le registre `/docs/specifications/README.md` : ligne `radar-standards` (ce changement, RAD-12 à RAD-14) ; le pilote tient l'« Inventaire OpenSpec » à l'archivage (RI-5, RI-6) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.3 Reporter DC-1 dans la fiche sous le titre « DF-RAD-5 — Réglage des jours de rappel », avec son tableau, et l'inscrire à l'inventaire des `DF-*` du registre — vérification : `node scripts/verifier-docs.mjs` sans erreur, rendu regardé
- [x] 3.4 Reporter dans la fiche les réponses du porteur du projet du 2026-12-24 aux questions Q-1 à Q-5 de la proposition, et consigner la scission de RAD-07 et de RAD-02 comme changement suivant (Q-3) — vérification : chaque question porte sa réponse datée dans « Questions ouvertes » de la fiche

Aucun ADR, aucune section arc42 et aucun diagramme `D-nn` n'est à modifier : le changement n'écrit ni décision structurante ni vue d'ensemble.

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate clarifier-rappels-et-bornes-du-radar --strict` réussit
- [x] 4.2 Exécuter les contrôles ciblés des fichiers modifiés — preuve : `node scripts/verifier-docs.mjs`, `node scripts/verifier-configuration.mjs`, `node scripts/verifier-nommage.mjs` et `npm --prefix argos-ui run typecheck` sans erreur
- [x] 4.3 Contrôler les ADR — vérification : `archgate check` sans violation
- [x] 4.4 Exécuter les tests ciblés du serveur et de l'IHM ; la suite complète est exécutée sur la branche de campagne — preuve : `mvn -B -f argos-server/pom.xml clean test` sur les trois classes du changement, `ParcoursRadarTest` et le paquet `architecture`, 158 tests sans échec ; Vitest sur `radar.spec.ts` et `espaces.spec.ts`, 66 tests sans échec ; `argos-ui/tests/espaces.test.mjs`, 6 tests sans échec

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| RAD-01 | RAD-01-S1, RAD-01-S2 | design.md « Contexte technique » | — | `chain/RadarStandardsTest#rad01S1StandardComplet`, `catalog/standard/SaisieStandardTest#rad01S2JustificationManquante` | exécuté, sans échec |
| RAD-01 | RAD-01-S3 | design.md « Contexte technique » | 1.1 | `SaisieStandardTest`, méthode `rad01S3AdoptSansVersion` | exécuté, sans échec |
| RAD-02 | RAD-02-S1, RAD-02-S2, RAD-02-S3 | design.md « Contexte technique » | 1.2 | `chain/RadarStandardsTest#rad02S1Lecteur`, `chain/RadarStandardsTest#rad02S2SuggestionDeLIa` | exécuté, sans échec |
| RAD-02 | RAD-02-S4 | design.md « Contexte technique » | 2.1 | `chain/RadarBornesEtRefusTest`, méthode `rad02S4ModificationParUnAutreEspace` | exécuté, sans échec |
| RAD-03 | RAD-03-S1, RAD-03-S11 | design.md D2 | 1.3 | `chain/RadarStandardsTest#rad03S1Horizon30Jours` | exécuté, sans échec |
| RAD-03 | RAD-03-S10 | design.md D2 | 1.3 | `chain/RadarStandardsTest#rad03S1Horizon30Jours` | exécuté, sans échec |
| RAD-03 | RAD-03-S2 à RAD-03-S9 | design.md D2 | 2.2 | `chain/RadarBornesEtRefusTest`, méthode `rad03BornesDesHorizons` | exécuté, sans échec |
| RAD-04 | RAD-04-S1, RAD-04-S2, RAD-04-S3, RAD-04-S5 | design.md « Contexte technique » | 1.4 | `chain/RadarStandardsTest#rad04S1RappelAJ30` | exécuté, sans échec |
| RAD-04 | RAD-04-S4 | design.md D1 | 1.5 | `chain/RadarStandardsTest#rad04S4JoursReglesParLEspace` | exécuté, sans échec |
| RAD-04 | RAD-04-S6 | design.md « Contexte technique » | 2.3 | `chain/RadarBornesEtRefusTest`, méthode `rad04S6MembreDUnAutreEspace` | exécuté, sans échec |
| RAD-04 | RAD-04-S7 | design.md D4 | 2.11 | `chain/RadarBornesEtRefusTest`, méthode `rad04S7CorrectifNonRappele` | exécuté, sans échec |
| RAD-05 | RAD-05-S1 à RAD-05-S6 | design.md D2 | 1.6 | `chain/RadarStandardsTest#rad05S1VersionPlusMaintenue` | exécuté, sans échec |
| RAD-06 | RAD-06-S1, RAD-06-S2, RAD-06-S3 | design.md « Contexte technique » | 1.6 | `chain/RadarStandardsTest#rad06S1PassageEnHold` | exécuté, sans échec |
| RAD-06 | RAD-06-S4, RAD-06-S5 | design.md « Contexte technique » | 2.4 | `chain/RadarBornesEtRefusTest`, méthodes `rad06S4TechnologieSansProjet` et `rad06S5ChangementSansStatutNiVersion` | exécuté, sans échec |
| RAD-09 | RAD-09-S1, RAD-09-S2 | design.md D3 | — | `argos-ui/tests/vues/radar.spec.ts` | exécuté, sans échec |
| RAD-09 | RAD-09-S3, RAD-09-S4 | design.md D3 | 2.8 | `argos-ui/tests/vues/radar.spec.ts` | exécuté, sans échec |
| RAD-09 | RAD-09-S5 | design.md D3 | 1.7 | `argos-ui/tests/vues/radar.spec.ts` | exécuté, sans échec |
| RAD-11 | RAD-11-S1, RAD-11-S2, RAD-11-S3 | design.md D1, DC-1 | 2.10 | `argos-ui/tests/vues/espaces.spec.ts`, `e2e/tests/espaces.spec.ts` (S1) | Vitest exécuté, sans échec ; E2E non exécuté pour ce changement |
| RAD-11 | RAD-11-S4, RAD-11-S5 | design.md D1, DC-1 | 2.9 | `argos-ui/tests/vues/espaces.spec.ts` ; `argos-ui/tests/espaces.test.mjs` (lecture de la saisie) | exécuté, sans échec |
| RAD-12 | RAD-12-S1 | design.md D1, DC-1 | 1.5 | `chain/RadarStandardsTest#rad04S4JoursReglesParLEspace` | exécuté, sans échec |
| RAD-12 | RAD-12-S2 à RAD-12-S9 | design.md D1, D2, D4, DC-1 | 2.5 | `chain/RadarBornesEtRefusTest`, méthode `rad12BornesDesJoursDeRappel` | exécuté, sans échec |
| RAD-13 | RAD-13-S1 | design.md D1, DC-1 | 1.5 | `chain/RadarStandardsTest#rad04S4JoursReglesParLEspace` | exécuté, sans échec |
| RAD-13 | RAD-13-S2 | design.md D1, DC-1 | 1.2 | `chain/RadarStandardsTest#rad02S1Lecteur` | exécuté, sans échec |
| RAD-13 | RAD-13-S3, RAD-13-S4 | design.md D1, DC-1 | 2.6 | `chain/RadarBornesEtRefusTest`, méthode `rad13AppelantDUnAutreEspace` | exécuté, sans échec |
| RAD-14 | RAD-14-S1, RAD-14-S5 | design.md D3 | 1.8 | `chain/RadarStandardsTest#rad02S2SuggestionDeLIa` | exécuté, sans échec |
| RAD-14 | RAD-14-S3 | design.md D3 | 1.8 | `chain/RadarStandardsTest#rad02S2SuggestionDeLIa` | exécuté, sans échec |
| RAD-14 | RAD-14-S2, RAD-14-S4, RAD-14-S6, RAD-14-S7 | design.md D3 | 2.7 | `chain/RadarBornesEtRefusTest`, méthodes `rad14S2Rejet`, `rad14S4DecisionInconnue`, `rad14S6AppelantDUnAutreEspace`, `rad14S7SuggestionDUnAutreEspace` | exécuté, sans échec |

## Workflow follow-up

- Les statuts de la fiche sont [EXIGENCE] pour RAD-01 à RAD-14.
- L'archivage, le basculement de la mention « en cours » de la fiche et du registre et les liens vers l'archive relèvent du pilote de la campagne.
