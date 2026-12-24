# Tâches : clarifier les rappels et les bornes du radar

Parties touchées : « Veilles spécialisées » (capacité `radar-standards`), tests de « Surfaces », « Alertes et diffusion », « Catalogue et profils », « Corrélation et impacts » et « IHM ». Aucun code de production n'est modifié. Un scénario dont le test échoue révèle un écart : il se consigne dans la fiche, le scénario ne se réécrit pas et aucun test n'est affaibli.

Tests du serveur : `argos-server/src/test/java/io/argos/chain/RadarStandardsTest.java` (application démarrée, base réelle, comme ses méthodes existantes) et `argos-server/src/test/java/io/argos/catalog/standard/SaisieStandardTest.java` (unitaire). Tests de l'IHM : `argos-ui/tests/vues/radar.spec.ts` et `argos-ui/tests/vues/espaces.spec.ts` (Vitest).

## 1. Tests existants à renommer ou à compléter

- [ ] 1.1 RAD-01-S3 — sortir de `SaisieStandardTest#rad01S2JustificationManquante` l'assertion « ADOPT sans version » dans une méthode `rad01S3AdoptSansVersion`, sans retirer les autres assertions — vérification : `mvn -B -f argos-server/pom.xml -P sans-docker clean test -Dtest=SaisieStandardTest` passe
- [ ] 1.2 RAD-02-S3, RAD-13-S2 — `RadarStandardsTest#rad02S1Lecteur` les prouve déjà (404 du non-membre en lecture, 403 du lecteur sur les jours de rappel, refus comptés) : citer les deux scénarios dans sa Javadoc et ajouter l'assertion que les jours de rappel restent 30, 7 et 0 après le 403 — vérification : `mvn -B -f argos-server/pom.xml clean test -Dtest=RadarStandardsTest` passe (commande du groupe, une seule exécution Maven à la fois)
- [ ] 1.3 RAD-03-S10, RAD-03-S11 — dans `RadarStandardsTest#rad03S1Horizon30Jours`, ajouter au 400 de l'horizon `10ans` l'assertion du champ nommé (`attribut` égal à `horizon`) ; citer S10 et S11 dans la Javadoc — vérification : commande du groupe
- [ ] 1.4 RAD-04-S2, RAD-04-S3, RAD-04-S5 — `RadarStandardsTest#rad04S1RappelAJ30` les prouve déjà (rejeu, J-29, J-7, J0) : citer les trois scénarios dans sa Javadoc — vérification : commande du groupe
- [ ] 1.5 RAD-04-S4, RAD-12-S1, RAD-13-S1 — renommer `RadarStandardsTest#rappelsParametrablesParEspace` en `rad04S4JoursReglesParLEspace` et citer les trois scénarios dans sa Javadoc ; mettre à jour les citations de l'ancien nom dans la fiche (tâche 3.1) — vérification : commande du groupe, et `node scripts/verifier-docs.mjs` sans ancre de méthode cassée
- [ ] 1.6 RAD-05-S2 à RAD-05-S6, RAD-06-S2, RAD-06-S3 — `RadarStandardsTest#rad05S1VersionPlusMaintenue` et `RadarStandardsTest#rad06S1PassageEnHold` les prouvent déjà : citer les scénarios dans leur Javadoc — vérification : commande du groupe
- [ ] 1.7 RAD-09-S5 — renommer le test « affiche le refus d'un espace dont l'utilisateur n'est pas membre » de `argos-ui/tests/vues/radar.spec.ts` en le préfixant de `RAD-09-S5`, et y ajouter l'assertion qu'aucune échéance, dette, entrée ni suggestion n'est affichée, appariée à l'assertion positive du message d'espace introuvable — vérification : `npm --prefix argos-ui test -- radar` passe
- [ ] 1.8 RAD-14-S1, RAD-14-S3, RAD-14-S5 — `RadarStandardsTest#rad02S2SuggestionDeLIa` les prouve déjà : citer les scénarios dans sa Javadoc et ajouter au 409 l'assertion du code `SUGGESTION_DECIDEE` — vérification : commande du groupe

## 2. Tests à écrire

- [ ] 2.1 RAD-02-S4 — écrire `rad02S4ModificationParUnAutreEspace` dans `RadarStandardsTest` : `PUT …/standards` par le compte extérieur, 404, refus journalisé, statut inchangé (assertion positive : l'entrée existe et vaut ADOPT) — vérification : `mvn -B -f argos-server/pom.xml clean test -Dtest=RadarStandardsTest` passe
- [ ] 2.2 RAD-03-S2 à RAD-03-S9 — écrire `rad03BornesDesHorizons` dans `RadarStandardsTest` (ou un test paramétré par horizon) : échéances au jour courant, à la veille, au terme et au lendemain du terme de `30j`, `6m` et `1a`, calculées depuis l'horloge du test ; chaque absence est appariée à la présence de l'échéance à la borne — vérification : commande de 2.1
- [ ] 2.3 RAD-04-S6 — écrire `rad04S6MembreDUnAutreEspace` dans `RadarStandardsTest` : un espace voisin dont un projet utilise la même technologie ; les membres de l'espace reçoivent le rappel, le compte extérieur n'a aucune alerte `RAPPEL` — vérification : commande de 2.1
- [ ] 2.4 RAD-06-S4, RAD-06-S5 — écrire `rad06S4TechnologieSansProjet` dans `RadarStandardsTest` et `rad06S5ChangementSansStatutNiVersion` : la modification est enregistrée (ligne d'historique présente) et aucune alerte `ANNONCE` n'est créée, une fois l'observateur asynchrone achevé — vérification : commande de 2.1
- [ ] 2.5 RAD-12-S2 à RAD-12-S9 — écrire `rad12BornesDesJoursDeRappel` dans `RadarStandardsTest` : dix valeurs, onze valeurs distinctes, onze valeurs dont un doublon (dix distinctes), liste vide, 365, 366, 0 et -1 ; chaque refus vérifie le 400, le champ `rappelsJours` et les jours relus inchangés — vérification : commande de 2.1
- [ ] 2.6 RAD-13-S3, RAD-13-S4 — écrire `rad13AppelantDUnAutreEspace` dans `RadarStandardsTest` : `GET` et `PUT …/parametres` par le compte extérieur, 404, refus journalisés, jours relus inchangés par l'administrateur — vérification : commande de 2.1
- [ ] 2.7 RAD-14-S2, RAD-14-S4, RAD-14-S6, RAD-14-S7 — écrire `rad14S2Rejet` dans `RadarStandardsTest`, `rad14S4DecisionInconnue`, `rad14S6AppelantDUnAutreEspace` et `rad14S7SuggestionDUnAutreEspace` : état de la suggestion, statut du référentiel et nombre de lignes d'historique vérifiés après chaque demande — vérification : commande de 2.1
- [ ] 2.8 RAD-09-S3, RAD-09-S4 — écrire dans `argos-ui/tests/vues/radar.spec.ts` « RAD-09-S3 : l'administrateur refuse une suggestion » (décision `REJETER` envoyée, annonce, référentiel affiché inchangé) et « RAD-09-S4 : le refus du serveur s'affiche » (409 simulé, message affiché, référentiel inchangé) — vérification : `npm --prefix argos-ui test -- radar` passe
- [ ] 2.9 RAD-11-S4, RAD-11-S5 — écrire dans `argos-ui/tests/vues/espaces.spec.ts` « RAD-11-S4 : des doublons saisis sont enregistrés sans refus » (envoi de `[15, 2, 15]`, affichage de la réponse `[15, 2]`) et « RAD-11-S5 : une saisie qui n'est pas une suite d'entiers n'est pas envoyée » (aucun `PUT`, message, saisie gardée) — vérification : `npm --prefix argos-ui test -- espaces` passe
- [ ] 2.10 Citer les scénarios RAD-11-S2 et RAD-11-S3, dont le contenu est précisé, dans les tests existants de `argos-ui/tests/vues/espaces.spec.ts` sans en changer les assertions — vérification : commande de 2.9
- [ ] 2.11 RAD-04-S7 — écrire `rad04S7CorrectifNonRappele` dans `RadarStandardsTest` : un correctif daté du jour courant d'une technologie utilisée par un projet de l'espace, sans réglage de rappels ; après la tâche quotidienne, aucune alerte `RAPPEL` ne porte sur ce correctif, et le radar de l'espace le présente (assertion positive appariée) — vérification : commande de 2.1

## 3. Documentation durable et décisions

- [ ] 3.1 Mettre à jour la fiche `/docs/specifications/radar-standards.md` : citer ce changement dans l'en-tête (RI-10) ; ligne « Jours de rappel » des entrées (doublons retirés, RAD-12, RAD-13) ; règles métier de RAD-03, RAD-04, RAD-05 et lignes de RAD-12 à RAD-14 ; « Écarts constatés » (aide de la saisie, horizon par défaut sans exigence ; les correctifs non rappelés et le compte des valeurs avant le retrait des doublons en sortent, RAD-04 et RAD-12 les énonçant) ; « Traçabilité » (scénarios et tests des groupes 1 et 2, nouveau nom de la méthode de la tâche 1.5) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 Mettre à jour le registre `/docs/specifications/README.md` : ligne `radar-standards` (ce changement, RAD-12 à RAD-14) et « Inventaire OpenSpec » (RI-5, RI-6) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.3 Reporter DC-1 dans la fiche sous le titre « DF-RAD-5 — Réglage des jours de rappel », avec son tableau, et l'inscrire à l'inventaire des `DF-*` du registre — vérification : `node scripts/verifier-docs.mjs` sans erreur, rendu regardé
- [ ] 3.4 Reporter dans la fiche les réponses du porteur du projet du 2026-12-24 aux questions Q-1 à Q-5 de la proposition, et consigner la scission de RAD-07 et de RAD-02 comme changement suivant (Q-3) — vérification : chaque question porte sa réponse datée dans « Questions ouvertes » de la fiche

Aucun ADR, aucune section arc42 et aucun diagramme `D-nn` n'est à modifier : le changement n'écrit ni décision structurante ni vue d'ensemble.

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate clarifier-rappels-et-bornes-du-radar --strict` réussit
- [ ] 4.2 Rejouer les contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` sans échec
- [ ] 4.3 Contrôler les ADR — vérification : `archgate check` sans violation
- [ ] 4.4 Rejouer les tests du serveur et de l'IHM sur l'union des modules touchés (`chain`, `catalog`, `argos-ui`) — vérification, en local : `mvn -B -f argos-server/pom.xml clean verify` et `npm --prefix argos-ui test` passent, décomptes notés ici
- [ ] 4.5 Même vérification par l'intégration continue — vérification : jobs du serveur, de l'IHM et E2E verts sur la pull request

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| RAD-01 | RAD-01-S1, RAD-01-S2 | design.md « Contexte technique » | — | `chain/RadarStandardsTest#rad01S1StandardComplet`, `catalog/standard/SaisieStandardTest#rad01S2JustificationManquante` | écrits, non exécutés pour ce changement |
| RAD-01 | RAD-01-S3 | design.md « Contexte technique » | 1.1 | `SaisieStandardTest`, méthode `rad01S3AdoptSansVersion` | à scinder du test existant |
| RAD-02 | RAD-02-S1, RAD-02-S2, RAD-02-S3 | design.md « Contexte technique » | 1.2 | `chain/RadarStandardsTest#rad02S1Lecteur`, `chain/RadarStandardsTest#rad02S2SuggestionDeLIa` | écrits, non exécutés pour ce changement |
| RAD-02 | RAD-02-S4 | design.md « Contexte technique » | 2.1 | `RadarStandardsTest`, méthode `rad02S4ModificationParUnAutreEspace` | à écrire |
| RAD-03 | RAD-03-S1, RAD-03-S11 | design.md D2 | 1.3 | `chain/RadarStandardsTest#rad03S1Horizon30Jours` | écrit, non exécuté pour ce changement |
| RAD-03 | RAD-03-S10 | design.md D2 | 1.3 | `chain/RadarStandardsTest#rad03S1Horizon30Jours` | à compléter (champ nommé) |
| RAD-03 | RAD-03-S2 à RAD-03-S9 | design.md D2 | 2.2 | `RadarStandardsTest`, méthode `rad03BornesDesHorizons` | à écrire |
| RAD-04 | RAD-04-S1, RAD-04-S2, RAD-04-S3, RAD-04-S5 | design.md « Contexte technique » | 1.4 | `chain/RadarStandardsTest#rad04S1RappelAJ30` | écrit, non exécuté pour ce changement |
| RAD-04 | RAD-04-S4 | design.md D1 | 1.5 | `chain/RadarStandardsTest#rappelsParametrablesParEspace` | écrit, à renommer |
| RAD-04 | RAD-04-S6 | design.md « Contexte technique » | 2.3 | `RadarStandardsTest`, méthode `rad04S6MembreDUnAutreEspace` | à écrire |
| RAD-04 | RAD-04-S7 | design.md D4 | 2.11 | `RadarStandardsTest`, méthode `rad04S7CorrectifNonRappele` | à écrire |
| RAD-05 | RAD-05-S1 à RAD-05-S6 | design.md D2 | 1.6 | `chain/RadarStandardsTest#rad05S1VersionPlusMaintenue` | écrit, non exécuté pour ce changement |
| RAD-06 | RAD-06-S1, RAD-06-S2, RAD-06-S3 | design.md « Contexte technique » | 1.6 | `chain/RadarStandardsTest#rad06S1PassageEnHold` | écrit, non exécuté pour ce changement |
| RAD-06 | RAD-06-S4, RAD-06-S5 | design.md « Contexte technique » | 2.4 | `RadarStandardsTest`, méthodes `rad06S4TechnologieSansProjet` et `rad06S5ChangementSansStatutNiVersion` | à écrire |
| RAD-09 | RAD-09-S1, RAD-09-S2 | design.md D3 | — | `argos-ui/tests/vues/radar.spec.ts` | écrits, non exécutés pour ce changement |
| RAD-09 | RAD-09-S3, RAD-09-S4 | design.md D3 | 2.8 | `argos-ui/tests/vues/radar.spec.ts` | à écrire |
| RAD-09 | RAD-09-S5 | design.md D3 | 1.7 | `argos-ui/tests/vues/radar.spec.ts` | écrit, à renommer et à compléter |
| RAD-11 | RAD-11-S1, RAD-11-S2, RAD-11-S3 | design.md D1, DC-1 | 2.10 | `argos-ui/tests/vues/espaces.spec.ts`, `e2e/tests/espaces.spec.ts` (S1) | écrits, non exécutés pour ce changement |
| RAD-11 | RAD-11-S4, RAD-11-S5 | design.md D1, DC-1 | 2.9 | `argos-ui/tests/vues/espaces.spec.ts` ; `argos-ui/tests/espaces.test.mjs` (lecture de la saisie) | à écrire |
| RAD-12 | RAD-12-S1 | design.md D1, DC-1 | 1.5 | `chain/RadarStandardsTest#rappelsParametrablesParEspace` | écrit, à renommer |
| RAD-12 | RAD-12-S2 à RAD-12-S9 | design.md D1, D2, D4, DC-1 | 2.5 | `RadarStandardsTest`, méthode `rad12BornesDesJoursDeRappel` | à écrire |
| RAD-13 | RAD-13-S1 | design.md D1, DC-1 | 1.5 | `chain/RadarStandardsTest#rappelsParametrablesParEspace` | écrit, à renommer |
| RAD-13 | RAD-13-S2 | design.md D1, DC-1 | 1.2 | `chain/RadarStandardsTest#rad02S1Lecteur` | à compléter (jours inchangés) |
| RAD-13 | RAD-13-S3, RAD-13-S4 | design.md D1, DC-1 | 2.6 | `RadarStandardsTest`, méthode `rad13AppelantDUnAutreEspace` | à écrire |
| RAD-14 | RAD-14-S1, RAD-14-S5 | design.md D3 | 1.8 | `chain/RadarStandardsTest#rad02S2SuggestionDeLIa` | écrit, non exécuté pour ce changement |
| RAD-14 | RAD-14-S3 | design.md D3 | 1.8 | `chain/RadarStandardsTest#rad02S2SuggestionDeLIa` | à compléter (code `SUGGESTION_DECIDEE`) |
| RAD-14 | RAD-14-S2, RAD-14-S4, RAD-14-S6, RAD-14-S7 | design.md D3 | 2.7 | `RadarStandardsTest`, méthodes `rad14S2Rejet`, `rad14S4DecisionInconnue`, `rad14S6AppelantDUnAutreEspace`, `rad14S7SuggestionDUnAutreEspace` | à écrire |

## Workflow follow-up

- Les statuts de la fiche restent [EXIGENCE] pour RAD-01 à RAD-11 ; RAD-12 à RAD-14 y entrent en [EXIGENCE] une fois les tests des groupes 1 et 2 passés, « preuve manquante » sinon.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive clarifier-rappels-et-bornes-du-radar`).
- Après archivage, remplacer dans la fiche et le registre les liens vers `/openspec/changes/clarifier-rappels-et-bornes-du-radar/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
