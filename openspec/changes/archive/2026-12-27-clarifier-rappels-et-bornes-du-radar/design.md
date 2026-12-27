# Conception : clarifier les rappels et les bornes du radar

**Niveau de conception** : allégée — le changement est local à la capacité `radar-standards`, ne modifie aucun comportement exécutable et n'écrit que des exigences, des scénarios et des tests. Il n'est pas « non applicable » : chaque exigence écrite s'appuie sur une preuve dans le code, relevée ci-dessous, et le réglage des jours de rappel n'a aucune vue dans la fiche.

## Contexte technique

Motivation : voir `proposal.md`. [EXISTANT] Le comportement décrit par le delta est déjà en place ; ce relevé repose sur la lecture du code ; les tests cités le prouvent (« Stratégie de vérification »). Les chemins sont relatifs à `argos-server/src/main/java/io/argos/`, sauf mention contraire.

| Exigence | Fait | Preuve dans le code | Test |
|---|---|---|---|
| RAD-01 | version obligatoire pour ADOPT, refus sur le champ `versionRecommandee` | `catalog/standard/SaisieStandard.java:49-51` | `catalog/standard/SaisieStandardTest#rad01S3AdoptSansVersion` |
| RAD-02, RAD-13, RAD-14 | non-membre : refus `NON_MEMBRE` (404) ; membre d'un autre rôle : refus `ROLE_INSUFFISANT` (403) ; les deux journalisés | `api/security/Access.java:47-53`, `59-61`, `72-77`, `97-104` | `chain/RadarStandardsTest#rad02S1Lecteur` |
| RAD-03 | horizon `30j` : du jour courant au jour courant plus 30 jours ; `6m` : plus 6 mois ; `1a` : plus 1 an ; autre valeur : 400 sur `horizon` | `api/RadarResource.java:185-193`, `releaseradar/CalendrierSorties.java:23` | `chain/RadarStandardsTest#rad03S1Horizon30Jours` |
| RAD-03 | une échéance est retenue du premier au dernier jour de la fenêtre, bornes incluses | `releaseradar/CalendrierEndoflife.java:147-148` | `chain/RadarBornesEtRefusTest#rad03BornesDesHorizons` |
| RAD-04 | jours de rappel : ceux de l'espace, sinon `[30, 7, 0]` | `alerting/RappelsRadar.java:60`, `211-214` | `chain/RadarStandardsTest#rad04S4JoursReglesParLEspace` |
| RAD-04 | un rappel n'est calculé que pour une échéance datée du jour courant plus un jour de rappel | `alerting/RappelsRadar.java:143-155`, `impact/RadarProjets.java:209-211` | `chain/RadarStandardsTest#rad04S1RappelAJ30` |
| RAD-04 | les échéances de nature `CORRECTIF` sont écartées des rappels ; le radar les présente (RAD-03) | `impact/RadarProjets.java:209-210`, `releaseradar/CalendrierSorties.java:26`, `releaseradar/CalendrierEndoflife.java:138-140` | `chain/RadarBornesEtRefusTest#rad04S7CorrectifNonRappele` |
| RAD-04 | un rappel par membre de l'espace, une seule fois par échéance et jour de rappel (clé `cle_radar`) | `alerting/RappelsRadar.java:237-241`, `282-284` | `chain/RadarStandardsTest#rad04S1RappelAJ30` |
| RAD-05 | dette dès que la fin de support n'est pas postérieure au jour courant | `impact/RadarProjets.java:188` | `chain/RadarStandardsTest#rad05S1VersionPlusMaintenue` |
| RAD-06 | annonce seulement si le statut ou la version recommandée d'une entrée existante change | `catalog/standard/ReferentielEspace.java:201-206` | `chain/RadarStandardsTest#rad06S1PassageEnHold` |
| RAD-06 | aucune annonce si aucun projet de l'espace n'utilise la technologie | `impact/RadarProjets.java:241-248` | `chain/RadarBornesEtRefusTest#rad06S4TechnologieSansProjet` |
| RAD-09 | commandes « Accepter » et « Refuser » pour l'administrateur ; le refus du serveur s'affiche, la liste n'est pas relue | `argos-ui/src/contenu/SuggestionsEnAttente.vue`, `argos-ui/src/views/RadarView.vue` (`decider`) | `argos-ui/tests/vues/radar.spec.ts` |
| RAD-11 | l'IHM affiche les jours du plus lointain au jour même, refuse une saisie qui n'est pas une suite d'entiers et laisse le serveur juger des bornes | `argos-ui/src/contenu/espaces.ts` (`libelleRappels`, `joursDeSaisie`), `argos-ui/src/views/espace/RappelsJours.vue` (`enregistrer`) | `argos-ui/tests/vues/espaces.spec.ts`, `argos-ui/tests/espaces.test.mjs` |
| RAD-12 | 1 à 10 valeurs (compte avant retrait des doublons), chacune de 0 à 365 ; doublons retirés ; tri du plus lointain au plus proche ; refus `DONNEE_INVALIDE` sur `rappelsJours` | `regintel/EcheancesReglementaires.java:42-44`, `168-181` | `chain/RadarBornesEtRefusTest#rad12BornesDesJoursDeRappel`, `chain/RadarStandardsTest#rad04S4JoursReglesParLEspace` |
| RAD-12 | la validation précède l'écriture : un refus ne modifie rien | `alerting/RappelsRadar.java:198-208` | `chain/RadarBornesEtRefusTest#rad12BornesDesJoursDeRappel` |
| RAD-13 | lecture par un membre, remplacement par l'administrateur | `api/RadarResource.java:227-229`, `241-245` | `chain/RadarStandardsTest#rad02S1Lecteur`, `rad04S4JoursReglesParLEspace`, `chain/RadarBornesEtRefusTest#rad13AppelantDUnAutreEspace` |
| RAD-14 | décision `ACCEPTER` ou `REJETER`, autre valeur : 400 sur `decision` ; administrateur seulement | `api/RadarResource.java:166-175` | `chain/RadarStandardsTest#rad02S2SuggestionDeLIa`, `chain/RadarBornesEtRefusTest#rad14S4DecisionInconnue` |
| RAD-14 | acceptation appliquée avec l'origine `SUGGESTION` ; suggestion qui n'est plus en attente : `SUGGESTION_DECIDEE` ; suggestion absente de l'espace : introuvable | `catalog/standard/ReferentielEspace.java:147-170`, `251-258` | `chain/RadarStandardsTest#rad02S2SuggestionDeLIa`, `chain/RadarBornesEtRefusTest#rad14S7SuggestionDUnAutreEspace` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| RAD-01, RAD-02, RAD-06 | Contexte technique ; D2 | DF-RAD-2 de la fiche, inchangé |
| RAD-03, RAD-05 | Contexte technique ; D2 | aucun |
| RAD-04, RAD-11, RAD-12, RAD-13 | Contexte technique ; D1 ; D4 ; Traitements et interactions | DC-1 |
| RAD-09, RAD-14 | Contexte technique ; D3 | DF-RAD-3 de la fiche, inchangé |

## Vues du changement

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Composants | flowchart (composants, stéréotypes C4) | Non applicable — niveau « allégée », aucune partie ni dépendance ne change | | | | |
| Séquence nominale et refus | sequenceDiagram (UML) | DC-1 | que traverse le réglage des jours de rappel, et où chaque refus est-il prononcé ? | IHM, Surfaces (`api`), Alertes et diffusion (`alerting`), Veilles spécialisées (`regintel`), Données | RAD-11, RAD-12, RAD-13 | DF-RAD-5 dans la [fiche](/docs/specifications/radar-standards.md), tâche 3.3 |
| Activité ou décision | flowchart (activité) | Non applicable — la validation tient en deux contrôles en série, dits par le tableau sous DC-1 | | | | |
| Domaine | classDiagram (UML) | Non applicable — aucun type ne change ; `ParametresRadar` figure dans DF-RAD-4 | | | | |
| États | stateDiagram-v2 (UML) | Non applicable — les états d'une suggestion sont ceux de DF-RAD-3, que RAD-14 ne modifie pas | | | | |
| Persistance | erDiagram (entité-relation) | Non applicable — aucune table, colonne ni contrainte ne change | | | | |
| Paquets | flowchart (paquets) | Non applicable — aucune dépendance entre modules n'est ajoutée | | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable — ni acteur, ni écran, ni route, ni outil MCP nouveau | | | | |
| Déploiement | flowchart (déploiement, stéréotypes C4) | Non applicable — ni conteneur, ni réseau, ni volume, ni port | | | | |
| Contexte externe | flowchart (contexte, stéréotypes C4) | Non applicable — aucun système externe nouveau | | | | |

## Objectifs et non-objectifs

**Objectifs :**
- Écrire dans la spec ce que le code fait déjà et ce que le porteur a décidé, avec une preuve par exigence.
- Donner à chaque scénario nouveau un test nommé, existant ou à écrire.

**Non-objectifs :**
- Modifier le code de production, le contrat REST ou le texte de l'IHM.
- Rappeler les correctifs, compter les valeurs après le retrait des doublons, scinder RAD-07 : écartés par les réponses du porteur du projet du 2026-12-24 aux questions Q-1 à Q-3 de la proposition.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `api` (`RadarResource`) | contrôle du rôle, lecture de l'horizon et de la décision | être modifié | existant |
| `alerting` (`RappelsRadar`) | jours de rappel de l'espace et rappels | être modifié | existant |
| `regintel` (`EcheancesReglementaires#valider`) | validation commune des jours de rappel | être modifié | existant |
| `catalog` (`ReferentielEspace`) | référentiel, décision sur une suggestion | être modifié | existant |
| `impact-engine` (`RadarProjets`) | dettes de version, échéances touchant un projet | être modifié | existant |
| IHM `argos-ui` | saisie et affichage des jours de rappel, décision depuis la vue radar | être modifiée | existant |

## Modèle de domaine et invariants

Non applicable — aucun type ne change. Les invariants des jours de rappel (1 à 10 valeurs, 0 à 365, `[30, 7, 0]` sans ligne enregistrée) sont ceux de DF-RAD-4 dans la fiche.

## Traitements et interactions

### DC-1 — Que traverse le réglage des jours de rappel, et où chaque refus est-il prononcé ?

Type : sequenceDiagram (UML) · Portée : existant · Exigences : RAD-11, RAD-12, RAD-13

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Admin as Administrateur de l'espace
    participant Ihm as RappelsJours (IHM)
    participant Api as RadarResource
    participant Rap as RappelsRadar
    participant Val as EcheancesReglementaires
    participant DB as PostgreSQL

    Admin->>Ihm: saisit « 15, 2, 15 » et enregistre
    alt saisie qui n'est pas une suite d'entiers
        Ihm-->>Admin: demande des nombres entiers, rien n'est envoyé (RAD-11-S5)
    else suite d'entiers
        Ihm->>Api: PUT /api/v1/radar/espaces/{espaceId}/parametres
        alt appelant non membre de l'espace
            Api-->>Ihm: 404, refus journalisé (RAD-13-S4)
        else membre non administrateur
            Api-->>Ihm: 403, refus journalisé (RAD-13-S2)
        else administrateur
            Api->>Rap: modifierParametres(compte, espace, jours)
            Rap->>Val: valider(jours)
            alt liste vide, plus de 10 valeurs ou valeur hors de 0 à 365
                Val-->>Rap: DonneeInvalide sur rappelsJours
                Rap-->>Api: refus, rien n'est écrit
                Api-->>Ihm: 400 (RAD-12-S3, S4, S6, S8, S9)
                Ihm-->>Admin: refus affiché, saisie gardée (RAD-11-S2)
            else liste valide
                Val-->>Rap: jours sans doublon, du plus lointain au plus proche
                Rap->>DB: INSERT ou UPDATE radar_parametres sous RLS
                Rap-->>Api: jours enregistrés
                Api-->>Ihm: 200, [15, 2] (RAD-12-S1)
                Ihm-->>Admin: « J-15, J-2 », enregistrement annoncé (RAD-11-S4)
            end
        end
    end
```

| Étape | Précision | Preuve |
|---|---|---|
| Saisie de l'IHM | séparateurs : virgule, point-virgule, espace ; un élément qui n'est pas un entier positif de 1 à 6 chiffres arrête l'envoi | `argos-ui/src/contenu/espaces.ts` (`joursDeSaisie`) |
| Contrôle du rôle | par la couche API, puis par la RLS de `radar_parametres` (migration `V12__radar_et_standards.sql`) | `Access#administrator` |
| Validation | le nombre de valeurs se compte avant le retrait des doublons : onze valeurs dont un doublon sont refusées (RAD-12-S9, D4) | `EcheancesReglementaires#valider` |
| Lecture | `GET` de la même route par tout membre ; sans ligne enregistrée, `[30, 7, 0]` (RAD-13-S1) | `RappelsRadar#parametres` |
| Usage | la tâche quotidienne lit ces jours pour chaque espace suivi (RAD-04) ; sa séquence est D-18, arc42 §8.15 | `RappelsRadar#rappelerEspace` |

Le diagramme montre l'existant : aucun trait pointillé, rien n'est à construire. Il ne montre ni la lecture des jours ni la tâche quotidienne, déjà dessinée en D-18. `alerting` appelle la validation de `regintel` parce que les trois familles de rappels (radar, réglementaire, opportunités) partagent la même règle.

## Règles de décision

Non applicable — la seule règle à embranchements est la validation des jours de rappel, dite par DC-1 et son tableau.

## Acteurs et cas d'utilisation

Non applicable — aucun acteur, écran, route ni outil MCP nouveau.

## États et transitions

Non applicable — RAD-14 décrit les transitions de DF-RAD-3 (`EN_ATTENTE` vers `ACCEPTEE` ou `REJETEE`, terminaux) sans en ajouter.

## Contrats d'interface

Aucun changement. Contrat exécutable : `argos-ui/src/api/openapi.json`, routes `/api/v1/radar/espaces/{espaceId}/` (`standards`, `suggestions/{suggestionId}/decision`, `echeances`, `dettes`, `parametres`). Les codes 400, 403, 404 et 409 cités par le delta y sont déclarés (`argos-server/src/main/java/io/argos/api/RadarResource.java`, annotations `@APIResponse`).

## Persistance et intégrité

Non applicable — aucune table, colonne ni contrainte ne change ; aucun numéro de migration réservé.

## Transactions, concurrence et idempotence

Aucun changement. [EXISTANT] La validation des jours précède la transaction d'écriture (`RappelsRadar#modifierParametres`) ; un rappel est idempotent par sa clé `cle_radar` (RAD-04-S5) ; la décision sur une suggestion met à jour la ligne à la condition `etat = 'EN_ATTENTE'`, dans la transaction qui applique l'entrée (RAD-14-S3).

## Sécurité et isolation

Aucun changement. Les scénarios « appelant d'un autre espace » décrivent les refus de SEC-0055 (Accepté) : 404 pour un non-membre, 403 pour un rôle insuffisant, chacun journalisé dans `refus_acces`.

## Gestion des erreurs et reprise

Non applicable — aucun traitement d'erreur n'est ajouté ni modifié.

## Observabilité

Non applicable — aucun journal ni métrique ne change.

## Performance et stratégie de mesure

Non applicable — aucun code exécuté ne change ; RAD-10 reste l'exigence de performance du radar.

## Compatibilité, migration et retour arrière

Aucune migration, aucune rupture. Retour arrière : retirer le dossier du changement avant son archivage.

## Déploiement et systèmes externes

Non applicable — ni conteneur, ni réseau, ni système externe.

## Recherche dans l'existant

Non applicable — le changement n'écrit aucun mécanisme.

## Décisions, alternatives et compromis

### D1 — Le contrat des jours de rappel est porté par le serveur, l'IHM le cite

- **Statut** : [PROPOSITION] pour la répartition entre exigences ; [DÉCISION] pour les bornes de RAD-12 (décision du porteur du projet, 2026-12-24)
- **Choix** : RAD-12 (valeurs acceptées) et RAD-13 (droits) décrivent le serveur ; RAD-11 reste l'exigence de l'IHM et renvoie à RAD-12 ; RAD-04 porte les valeurs par défaut, selon la décision du porteur du 2026-12-24.
- **Justification** : l'IHM ne contrôle ni le nombre ni les bornes (`joursDeSaisie`) ; les scénarios aux bornes ne sont observables qu'à l'API, où les tests existants les prouvent.
- **Alternatives écartées** : tout écrire dans RAD-11 — l'exigence dépasserait 500 caractères et porterait sur l'IHM des refus prononcés par le serveur ; tout écrire dans RAD-04 — elle réunirait le rappel, sa validation et ses droits.
- **Compromis** : les bornes « 1 à 10 » et « 0 à 365 » sont citées par RAD-11 et RAD-12.
- **ADR** : non : décision locale.

### D2 — Un scénario par borne, exacte puis juste au-delà

- **Statut** : [DÉCISION] — règle `specs` de `/openspec/config.yaml`
- **Choix** : RAD-03 reçoit un scénario au terme de chaque horizon et un autre le lendemain, un au jour courant et un à la veille ; RAD-05 un à la veille, un au jour et un au lendemain de la fin de support ; RAD-12 un à chaque borne de nombre et de valeur.
- **Justification** : la revue relève ces bornes comme non couvertes (constat b).
- **Alternatives écartées** : un scénario qui réunit la borne et son dépassement, comme RAD-03-S1 — un échec ne dirait pas laquelle est fausse.
- **Compromis** : RAD-03 passe de 1 à 11 scénarios ; un seul test, `rad03BornesDesHorizons`, porte les huit bornes.
- **ADR** : non : décision locale.

### D3 — La décision sur une suggestion reçoit son exigence serveur

- **Statut** : [PROPOSITION]
- **Choix** : RAD-14 décrit l'acceptation, le rejet et leurs refus à l'API ; RAD-09 garde la vue de l'IHM et reçoit le refus d'une suggestion, le refus rendu par le serveur et l'appelant d'un autre espace.
- **Justification** : RAD-02 dit qu'une suggestion « reste en attente de décision » et RAD-09-S2 n'observe la décision que dans l'IHM ; le rejet et le 409 `SUGGESTION_DECIDEE` n'avaient aucune exigence. Aucun terme « un seul » ou « liste fermée » d'une exigence voisine n'est contredit.
- **Alternatives écartées** : ajouter ces cas à RAD-09 — une exigence de l'IHM ne peut pas exiger un code de réponse du serveur ; les ajouter à RAD-02 — déjà non atomique.
- **Compromis** : RAD-14 énumère quatre refus dans une exigence.
- **ADR** : non : décision locale.

### D4 — RAD-04 nomme les natures rappelées, RAD-12 compte avant le retrait des doublons

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-24 (réponses à Q-1 et Q-2 de la proposition)
- **Choix** : RAD-04 dit « une sortie ou une fin de support » et reçoit RAD-04-S7 (correctif présent au radar, non rappelé) ; RAD-12 dit que les valeurs se comptent avant le retrait des doublons et reçoit RAD-12-S9 (onze valeurs dont un doublon, refusées).
- **Justification** : le code écarte la nature `CORRECTIF` des rappels (`impact/RadarProjets.java:209-210`) et contrôle la taille de la liste saisie avant de la dédoublonner (`regintel/EcheancesReglementaires.java:168-181`) ; le porteur garde les deux comportements.
- **Alternatives écartées** : rappeler aussi les correctifs — un correctif est daté de sa publication, son rappel à J-30 n'a pas d'objet ; compter après le retrait des doublons — changement de code sans besoin exprimé.
- **Compromis** : une saisie de onze valeurs réduite à dix par ses doublons est refusée, alors que la même liste sans le doublon est acceptée.
- **ADR** : non : décision locale.

## Risques

- [RAD-04-S7 demande un correctif daté du jour courant] → le test pose l'échéance par le calendrier de test et l'apparie à la présence du correctif au radar, pour que l'absence de rappel ne tienne pas à l'absence d'échéance.
- [Les tests à écrire révèlent un écart avec un scénario] → l'écart se consigne dans la fiche, section « Écarts constatés » ; le scénario ne se réécrit pas pour suivre le code.

## Écarts code / tests / specs / documentation

Voir `proposal.md`, « Écarts constatés » : aide de la saisie laissée telle quelle (Q-5), horizon par défaut sans exigence. Les correctifs non rappelés et le compte des valeurs avant le retrait des doublons sont inscrits dans RAD-04 et RAD-12 (D4).

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| RAD-01-S3 | unitaire | `catalog/standard/SaisieStandardTest` | écrit : `rad01S3AdoptSansVersion` |
| RAD-02-S3, RAD-03-S10, S11, RAD-04-S2 à S5, RAD-05-S2 à S6, RAD-06-S2, S3, RAD-12-S1, RAD-13-S1, S2, RAD-14-S1, S3, S5 | intégration, application démarrée et base réelle | `chain/RadarStandardsTest` | écrits (groupe 1) |
| RAD-02-S4, RAD-03-S2 à S9, RAD-04-S6, S7, RAD-06-S4, S5, RAD-12-S2 à S9, RAD-13-S3, S4, RAD-14-S2, S4, S6, S7 | intégration, application démarrée et base réelle | `chain/RadarBornesEtRefusTest` | écrits (groupe 2) |
| RAD-09-S3, S4, RAD-11-S4, S5 | composant de l'IHM (Vitest) | `argos-ui/tests/vues/radar.spec.ts`, `argos-ui/tests/vues/espaces.spec.ts` | écrits (groupe 2) |
| RAD-09-S5 | composant de l'IHM (Vitest) | `argos-ui/tests/vues/radar.spec.ts` | écrit (tâche 1.7) |

## Documentation durable impactée

- [Fiche `radar-standards`](/docs/specifications/radar-standards.md) : en-tête, « Entrées, sorties et validations », « Règles métier », « Écarts constatés », « Traçabilité » (tâche 3.1).
- Registre `/docs/specifications/README.md` : ligne de la capacité et inventaire des `DF-*` (tâche 3.2).
- DC-1 : reportée en DF-RAD-5 dans la fiche par la tâche 3.3.
- arc42, glossaire, ADR : aucun changement.

## Questions ouvertes

Aucune : les questions Q-1 à Q-5 de `proposal.md` sont répondues le 2026-12-24.
