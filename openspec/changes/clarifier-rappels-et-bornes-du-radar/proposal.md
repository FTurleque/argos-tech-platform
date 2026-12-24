# Proposition : clarifier les rappels et les bornes du radar

Type de changement : documentaire (spécification), avec des tests à écrire ou à renommer ; aucun code de production. Parties touchées, selon la carte de `/openspec/config.yaml` : « Veilles spécialisées » (`releaseradar`, capacité `radar-standards`), « Catalogue et profils » (`catalog`, référentiel), « Corrélation et impacts » (`impact`, dettes et échéances), « Alertes et diffusion » (`alerting`, rappels), « Surfaces » (`api`) et « IHM » (`argos-ui`).

## Why — Pourquoi

La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md) relève, pour `radar-standards`, une contradiction entre deux exigences et des bornes et refus que le code applique sans que la spec les énonce. RAD-04 fixe les rappels à « J-30, J-7 et J0 » alors que RAD-11 les laisse régler par espace ; RAD-11 exige des jours « distincts » alors que le serveur retire les doublons sans refuser ; les horizons du radar, le jour de la fin de support et la décision sur une suggestion n'ont ni scénario aux bornes ni scénario de refus. [DÉCISION — porteur du projet, 2026-12-24] Les jours de rappel sont réglables par espace, J-30, J-7 et J0 par défaut ; les doublons saisis sont retirés, sans refus ; un changement OpenSpec par capacité, contradictions et écarts avec le code d'abord. [DÉCISION — porteur du projet, 2026-12-24, réponses aux questions Q-1 à Q-5] Les rappels portent sur les sorties et les fins de support, non sur les correctifs ; les bornes des jours de rappel (1 à 10 valeurs, de 0 à 365) sont validées, le nombre de valeurs se comptant avant le retrait des doublons.

## What Changes — Changements

- RAD-04 : le rappel porte sur une sortie ou une fin de support, à la place d'« une échéance du radar » ; les jours de rappel sont ceux de l'espace, J-30, J-7 et J0 sans réglage enregistré ; six scénarios ajoutés (jour qui n'est pas un jour de rappel, J-7 et J0, jours réglés, rejeu, membre d'un autre espace, correctif non rappelé).
- RAD-11 : les doublons saisis sont retirés sans refus ; les scénarios S2 et S3 reçoivent leur situation initiale et leur événement ; deux scénarios ajoutés (doublons, saisie qui n'est pas une suite d'entiers).
- RAD-12 (nouvelle) : liste de jours de rappel acceptée par le serveur, de 1 à 10 valeurs entre 0 et 365, comptées avant le retrait des doublons, doublons retirés, refus 400 sur `rappelsJours` ; scénarios à chaque borne et juste au-delà, et scénario de onze valeurs dont un doublon, refusées (RAD-12-S9).
- RAD-13 (nouvelle) : lecture des jours de rappel par tout membre, remplacement par l'administrateur, refus 403 et 404.
- RAD-14 (nouvelle) : décision sur une suggestion, acceptation, rejet et refus (409 `SUGGESTION_DECIDEE`, 400, 403, 404).
- RAD-03 : bornes des trois horizons, jour courant et terme inclus ; refus 400 d'un horizon inconnu ; dix scénarios ajoutés, dont l'appelant d'un autre espace.
- RAD-05 : la fin de support est atteinte dès son jour ; une seule dette par projet et composant ; cinq scénarios ajoutés.
- RAD-01, RAD-02, RAD-06, RAD-09 : scénarios de refus ajoutés (ADOPT sans version, appelant d'un autre espace, création non annoncée, technologie sans projet, refus d'une suggestion depuis la vue) ; RAD-02-S1 nomme le code 403 `INTERDIT`.
- La Source des exigences modifiées cite arc42 §8.15, qui reprend dans le dépôt le contenu du « dossier v2.4 ».

Aucune rupture de contrat : chaque exigence et chaque scénario décrit ce que le code fait déjà (preuves dans `design.md`) ou ce que le porteur a décidé.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité créée.

### Modified Capabilities — Capacités modifiées

- `radar-standards` : RAD-01, RAD-02, RAD-03, RAD-04, RAD-05, RAD-06, RAD-09, RAD-11 modifiées ; RAD-12, RAD-13, RAD-14 ajoutées.

## Périmètre

### Inclus

- La contradiction RAD-04 / RAD-11 (constat d) et l'écart RAD-11 / code sur les doublons (constat g).
- La contradiction RAD-04 / code sur les correctifs, qui figurent au radar (RAD-03) sans être rappelés : RAD-04 nomme les sorties et les fins de support (décision du porteur du projet, 2026-12-24).
- Les bornes sans scénario (constat b) : horizons de RAD-03, jour de la fin de support de RAD-05, nombre et valeurs des jours de rappel.
- Les refus manquants (constat a) : appelant d'un autre espace pour RAD-02, RAD-03, RAD-05, RAD-06, RAD-09, RAD-13, RAD-14 ; rejet et décision répétée d'une suggestion ; cas sans annonce de RAD-06.
- Les scénarios sans situation initiale ou sans événement de RAD-01, RAD-02 et RAD-11 (constat c), et « refusée comme interdite » de RAD-02-S1.
- Les tâches de test, de mise à jour de la fiche et du registre.

### Exclu

- Toute modification du code de production, du contrat REST, du schéma de base ou du texte de l'IHM : décision du porteur du 2026-12-24 pour les rappels ; pour le reste, le code est déjà conforme.
- RAD-07 (constat c, non atomique : refus d'une clé mal encodée et confirmation sans attente de l'annonce) : sa scission retire RAD-07-S1 et renumérote un scénario cité par deux changements archivés et par `catalog/standard/SaisieStandardTest#rad07S1CleMalEncodee` ; hors périmètre, la scission se fait dans un changement suivant (Q-3, décision du porteur du projet, 2026-12-24).
- Le rappel des correctifs : le porteur garde le comportement du code, qui ne rappelle que les sorties et les fins de support (Q-2).
- Le compte des valeurs après le retrait des doublons : le porteur garde le refus de onze valeurs dont un doublon (Q-1).
- Le texte d'aide de la saisie de l'IHM (« nombres distincts ») : laissé tel quel (Q-5).
- RAD-02 (non atomique : droit de modification et suggestion de l'IA) : la part « suggestion » est portée par RAD-08 et RAD-14 ; le retrait de cette part de RAD-02 attend la même décision que RAD-07 (Q-3).
- RAD-08 et RAD-10 : aucun constat de la revue.
- La valeur par défaut de l'horizon (`30j` quand le paramètre est absent) et la tolérance de casse et d'espaces de ce paramètre : présentes dans le code, non relevées par la revue, consignées en « Écarts constatés ».
- Les exigences de pagination des dettes, des suggestions et de l'historique : capacité `performance-api-mcp` (PERF-04, PERF-06).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Administrateur d'espace | règle les jours de rappel, décide d'une suggestion ; ses refus de saisie sont décrits | [EXISTANT] — `argos-server/src/main/java/io/argos/api/RadarResource.java` |
| Membre de l'espace | lit le radar, les dettes et les jours de rappel ; reçoit rappels et annonces | [EXISTANT] — `argos-server/src/test/java/io/argos/chain/RadarStandardsTest.java` |
| Appelant d'un autre espace | reçoit 404 sur chaque route du radar ; ne reçoit ni rappel ni annonce | [EXISTANT] — `argos-server/src/main/java/io/argos/api/security/Access.java` |
| Porteur du projet | a tranché les questions Q-1 à Q-5 | [DÉCISION] 2026-12-24 |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Jours de rappel réglables par espace, J-30, J-7 et J0 par défaut ; doublons retirés sans refus | [DÉCISION] | porteur du projet, 2026-12-24, [revue](/docs/specifications/revue-2026-12-24.md), « Décisions du porteur » ; Q-1 de la [fiche](/docs/specifications/radar-standards.md), 2026-11-16 |
| Un changement OpenSpec par capacité, contradictions et écarts avec le code d'abord | [DÉCISION] | porteur du projet, 2026-12-24, même section |
| RAD-04 nomme « une sortie ou une fin de support » ; les correctifs ne sont pas rappelés | [DÉCISION] | décision du porteur du projet, 2026-12-24, même section (second tableau, exigence contredite par le code) ; `argos-server/src/main/java/io/argos/impact/RadarProjets.java:209-211` |
| Bornes des jours de rappel validées : 1 à 10 valeurs, de 0 à 365 ; compte avant le retrait des doublons | [DÉCISION] | décision du porteur du projet, 2026-12-24, même section (second tableau, autres limites du code ; recommandation de Q-1 suivie) ; `argos-server/src/main/java/io/argos/regintel/EcheancesReglementaires.java:168-181` |
| Constats traités | [EXISTANT] | [revue](/docs/specifications/revue-2026-12-24.md), section « radar-standards » |
| Valeurs par défaut et validation des jours de rappel | [EXISTANT] | `RappelsRadar.RAPPELS_PAR_DEFAUT`, `EcheancesReglementaires#valider` ; `chain/RadarStandardsTest#rappelsParametrablesParEspace` |
| Bornes des horizons, refus d'un horizon inconnu | [EXISTANT] | `RadarResource#echeances` ; `chain/RadarStandardsTest#rad03S1Horizon30Jours` |
| Fin de support atteinte dès son jour | [EXISTANT] | `RadarProjets#enregistrerDettes` ; `chain/RadarStandardsTest#rad05S1VersionPlusMaintenue` |
| Décision sur une suggestion et ses refus | [EXISTANT] | `ReferentielEspace#decider`, `RadarResource#decider` ; `chain/RadarStandardsTest#rad02S2SuggestionDeLIa` |
| Refus 404 du non-membre, 403 du rôle insuffisant | [EXIGENCE] | SEC-0055 (Accepté) ; `Access#member`, `Access#administrator` |

Les lignes de code de chaque preuve sont dans `design.md`, « Contexte technique ».

## Écarts constatés

- La spec de référence dit dans RAD-04 « une échéance du radar » et RAD-03 compte les correctifs parmi les échéances ; le code ne rappelle que les sorties et les fins de support (`argos-server/src/main/java/io/argos/impact/RadarProjets.java:210`). Le delta de RAD-04 lève l'écart sur décision du porteur du projet, 2026-12-24 (Q-2) ; aucun test ne prouve qu'un correctif n'est pas rappelé (RAD-04-S7, tâche 2.11).
- Le nombre de valeurs (10 au plus) se compte avant le retrait des doublons (`argos-server/src/main/java/io/argos/regintel/EcheancesReglementaires.java:169`) : onze valeurs dont un doublon sont refusées. Ce refus est gardé (décision du porteur du projet, 2026-12-24, Q-1) et décrit par RAD-12-S9 ; aucun test ne le prouve (tâche 2.5).
- L'aide de la saisie de l'IHM annonce « De 1 à 10 nombres distincts » (`argos-ui/src/views/espace/RappelsJours.vue`), alors qu'une saisie avec doublons est acceptée : le texte est laissé (décision du porteur du projet, 2026-12-24, Q-5) ; l'écart reste consigné.
- `GET …/echeances` sans paramètre vaut l'horizon `30j`, et le paramètre est lu sans tenir compte de la casse ni des espaces (`argos-server/src/main/java/io/argos/api/RadarResource.java:185-193`) : aucune exigence ne le dit, la revue ne le relève pas.
- Preuves partielles, détaillées dans `tasks.md` : `chain/RadarStandardsTest#rad03S1Horizon30Jours` vérifie le code 400 d'un horizon inconnu sans vérifier le champ nommé ; `chain/RadarStandardsTest#rad02S2SuggestionDeLIa` vérifie le 409 sans vérifier le code `SUGGESTION_DECIDEE` ; aucun test ne porte sur le rejet d'une suggestion depuis la vue radar.
- La fiche et le registre ne citent pas ce changement tant que ses tâches 3.1 et 3.2 ne sont pas faites : `node scripts/verifier-docs.mjs` le signale (RI-5, RI-10).

## Impact

- **Composants** (noms de arc42 §5) : `catalog`, `release-radar`, `impact-engine`, `alerting`, `api`, IHM `argos-ui` ; aucun n'est modifié.
- **Contrats d'interface** (OpenAPI, MCP, webhooks, événements) : aucun changement ; les routes `/api/v1/radar/espaces/{espaceId}/` gardent leurs champs et leurs codes.
- **Données et persistance** : aucun changement, aucune migration.
- **Sécurité, confidentialité, droits** : aucun changement ; les refus 403 et 404 existants reçoivent leurs scénarios.
- **Exploitation et observabilité** : aucun changement.
- **Documentation durable à mettre à jour** : [fiche `radar-standards`](/docs/specifications/radar-standards.md) (en-tête, entrées et validations, règles métier, écarts constatés, traçabilité, vue DF-RAD-5) ; registre `/docs/specifications/README.md` (ligne de la capacité, inventaire des `DF-*`).
- **ADR** : aucun ; SEC-0055 (Accepté) s'applique sans changement.
- **Effets coûteux à inverser** : aucun (ni migration, ni contrat, ni format conservé, ni appel sortant, ni modèle de droits, ni dépendance).

## Conception requise

Allégée — le changement est local à la capacité `radar-standards` et n'écrit aucun code de production ; `design.md` porte les preuves `chemin:ligne` de chaque exigence et la séquence du réglage des jours de rappel, que la fiche ne dessine pas.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | [QUESTION] Une liste de onze valeurs dont un doublon (dix distinctes) est refusée par le code, qui compte avant de retirer les doublons. Garder ce refus (recommandé : aucun changement de code), ou compter après le retrait ? Répondue le 2026-12-24 : le refus est gardé, le compte se fait avant le retrait des doublons ; RAD-12-S9 le décrit, et les bornes de RAD-12 sont validées. | non | porteur du projet |
| Q-2 | [QUESTION] Les correctifs figurent au radar (RAD-03) mais ne sont pas rappelés. Écrire dans RAD-04 « une sortie ou une fin de support » (recommandé : la fiche le dit déjà), ou rappeler aussi les correctifs ? Répondue le 2026-12-24 : RAD-04 dit « une sortie ou une fin de support » ; RAD-04-S7 décrit le correctif non rappelé. | non | porteur du projet |
| Q-3 | [QUESTION] Scinder RAD-07 (refus d'une clé mal encodée ; confirmation sans attente de l'annonce) et retirer de RAD-02 la part « suggestion de l'IA », dans un changement suivant (recommandé), ou les laisser ? Répondue le 2026-12-24 : scission dans un changement suivant ; aucune exigence de ce changement n'est modifiée. | non | porteur du projet |
| Q-4 | [QUESTION] Les Sources « dossier v2.4 » et « baseline v2.3 », hors dépôt, restent citées à côté d'arc42 §8.15. Les garder (recommandé), ou ne citer que les sources du dépôt ? Répondue le 2026-12-24 : les sources hors dépôt restent citées à côté d'arc42 §8.15. | non | porteur du projet |
| Q-5 | [QUESTION] L'aide de la saisie dit « nombres distincts » alors que les doublons sont acceptés. Laisser le texte (recommandé : aucun changement de code décidé), ou le corriger dans un changement de l'IHM ? Répondue le 2026-12-24 : le texte d'aide est laissé. | non | porteur du projet |
