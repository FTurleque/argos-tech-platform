# Fiche capacité : `radar-standards`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `RAD` |
| Spec de référence | [`/openspec/specs/radar-standards/spec.md`](/openspec/specs/radar-standards/spec.md) |
| Changements archivés | [`2026-11-16-construire-radar-et-standards`](/openspec/changes/archive/2026-11-16-construire-radar-et-standards/proposal.md) ; [`2026-11-25-isoler-erreurs-aux-frontieres`](/openspec/changes/archive/2026-11-25-isoler-erreurs-aux-frontieres/proposal.md) (RAD-07) ; [`2026-11-26-rendre-ingestion-asynchrone`](/openspec/changes/archive/2026-11-26-rendre-ingestion-asynchrone/proposal.md) (RAD-07 modifiée) ; [`2026-11-26-alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md) (RAD-08, RAD-09) |
| Changement du sprint 10 | [`2026-11-27-accelerer-requetes-chaudes`](/openspec/changes/archive/2026-11-27-accelerer-requetes-chaudes/proposal.md) (RAD-10) — archivé |
| Changement archivé du 2026-12-01 | [`paginer-listes-restantes`](/openspec/changes/archive/2026-12-01-paginer-listes-restantes/proposal.md) (contrat des dettes : exigence PERF-04 de [`performance-api-mcp`](performance-api-mcp.md)) |
| Changement archivé du 2026-12-13 | [`completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md) (RAD-11) |
| Changement archivé du 2026-12-27 | [`clarifier-rappels-et-bornes-du-radar`](/openspec/changes/archive/2026-12-27-clarifier-rappels-et-bornes-du-radar/proposal.md) (RAD-01 à RAD-06, RAD-09 et RAD-11 modifiées, RAD-12 à RAD-14) |
| Statut de la capacité | livrée ; implémentation et tests dans `argos-server` et `argos-ui` |
| Composants (arc42 §5) | `catalog`, `release-radar`, `impact-engine`, `alerting`, `ai-gateway`, IHM `argos-ui` |

## Objectif

[EXIGENCE] — changement archivé `construire-radar-et-standards`, tests de `chain/RadarStandardsTest` : être la source de vérité d'un espace sur « ce que nous utilisons et comment », et voir venir les sorties et fins de support.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Administrateur d'espace | modifie le référentiel de son espace, décide des suggestions de l'IA, règle les jours de rappel | [EXIGENCE] — ACC-03 ; `chain/RadarStandardsTest#rad02S1Lecteur`, `rlsDuReferentiel` |
| Utilisateur (membre de l'espace) | consulte référentiel, radar et dette de version ; reçoit rappels et annonces | [EXIGENCE] — PRF-03 ; `chain/RadarStandardsTest#rad04S1RappelAJ30` |
| IA (passerelle `ai-gateway`) | suggère, après la synchronisation des cycles de vie, de passer à `HOLD` une version recommandée arrivée en fin de support, sans effet tant qu'un administrateur ne l'accepte pas | [EXIGENCE] — RAD-02, RAD-08 ; `chain/RadarStandardsTest#rad02S2SuggestionDeLIa`, `impact/SuggestionsRadarTest` |
| endoflife.date | fournit sorties, correctifs et fins de support (API publique et gratuite, seule source : Q-2) | [DÉCISION] — Q-2 |

## Périmètre et exclusions

Inclus :

- référentiel par espace et son historique, suggestions de l'IA en attente, annonces de changement de standard ;
- radar par horizon (30 jours, 6 mois, 1 an), rappels J-30, J-7 et J0 paramétrables par espace, dette de version ;
- production planifiée des suggestions de l'IA sur les versions recommandées arrivées en fin de support (RAD-08) ;
- vue radar de l'espace dans l'IHM `argos-ui` (RAD-09).

Exclus :

- toute source de calendrier autre qu'endoflife.date (Q-2) ;
- un référentiel modèle publié par Argos : chaque espace construit le sien (Q-3) ;
- la saisie manuelle d'une échéance absente du calendrier public (risque de la conception, non traité) ;
- la modification du référentiel depuis l'IHM : la vue radar ne propose que la décision sur une suggestion ; le référentiel se modifie par l'API REST. Les jours de rappel se règlent dans la page de l'espace (RAD-11).

## Préconditions et déclencheurs

- Inventaires des projets disponibles (`inventaire-sbom`) : la dette de version et les rappels ne portent que sur les versions présentes dans un inventaire.
- Une technologie n'entre dans le radar que si son entrée du référentiel la relie à un produit endoflife.date (champ `produitCycleVie`, par exemple `postgresql`).
- Tâche quotidienne `argos-radar-quotidien` (`argos.radar.tache.cron`, 06:00 par défaut, fuseau `argos.alerting.fuseau`, le même que celui des horizons du radar REST) : synchronisation du calendrier, dettes de version, suggestions de l'IA (RAD-08), rappels. Une erreur sur un produit ou un espace est journalisée avec sa cause sans interrompre les autres, et une actualisation en échec n'empêche pas les rappels ; une erreur imprévue est relancée une fois les produits et espaces traités : l'exécution se termine en échec visible (arc42 §8.5).

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Entrée du référentiel | clé (PURL sans version), libellé, statut, version recommandée, responsable, justification, date de revue, produit endoflife.date | statut parmi `ADOPT`, `TRIAL`, `ASSESS`, `HOLD` ; version obligatoire pour `ADOPT` ; responsable, justification et date de revue (`AAAA-MM-JJ`) obligatoires ; clé sans version ; produit `^[a-z0-9][a-z0-9._+-]{0,99}$` ; refus `400` qui nomme le champ (`attribut`) | [EXIGENCE] — RAD-01 ; `chain/RadarStandardsTest#rad01S1StandardComplet`, `catalog/standard/SaisieStandardTest#rad01S2JustificationManquante`, `rad01S3AdoptSansVersion` |
| Suggestion de l'IA | clé, statut proposé, version, justification | enregistrée `EN_ATTENTE` ; acceptée ou rejetée par un administrateur ; au plus une suggestion en attente par espace et clé (`ReferentielEspace.suggerer` n'insère pas de doublon) | [EXIGENCE] — RAD-02, RAD-08 ; `chain/RadarStandardsTest#rad02S2SuggestionDeLIa`, `chain/RadarBornesEtRefusTest#rad14S2Rejet`, `impact/SuggestionsRadarTest` |
| Demande de suggestion à l'IA | prompt `suggestion-standard` : libellé de la technologie, version recommandée, date de fin de support, source (données publiques) | sortie validée par schéma : `avis` (1 = suggérer `HOLD`, 2 = ne rien suggérer), `justification` de 600 caractères au plus | [EXIGENCE] — RAD-08 ; `impact/SuggestionsRadarTest` |
| Échéance | clé, version ou branche, nature (`SORTIE`, `CORRECTIF`, `FIN_DE_SUPPORT`), date, source `endoflife.date` | source citée ; horizon `30j`, `6m` ou `1a`, du jour courant au terme inclus ; autre valeur : 400 sur `horizon` | [EXIGENCE] — RAD-03 ; `chain/RadarStandardsTest#rad03S1Horizon30Jours`, `chain/RadarBornesEtRefusTest#rad03BornesDesHorizons` |
| Jours de rappel | liste de jours avant l'échéance | 1 à 10 valeurs entières de 0 à 365, comptées avant le retrait des doublons, retirés sans refus ; rendues du plus lointain au plus proche ; `[30, 7, 0]` par défaut ; toute autre liste : 400 sur `rappelsJours`, jours enregistrés inchangés ; lues par tout membre, remplacées par l'administrateur (RAD-13) dans « Espaces », partie « Radar » (RAD-11) | [EXIGENCE] — RAD-12, RAD-13 ; Q-1, Q-4 ; `chain/RadarBornesEtRefusTest#rad12BornesDesJoursDeRappel`, `chain/RadarStandardsTest#rad04S4JoursReglesParLEspace` |
| Dette de version | projet, composant, version, branche, date de fin de support, version standard de l'espace | une par projet et composant | [EXIGENCE] — RAD-05 ; `chain/RadarStandardsTest#rad05S1VersionPlusMaintenue` |
| Page de dettes (`GET …/dettes?page=&size=`) | `{items, page, size, total}` : dettes de l'espace triées par fin de support, projet, technologie puis identifiant | 50 par défaut, de 1 à 200 ; valeur non entière : 400 `DONNEE_INVALIDE` ; la vue radar affiche le total et passe d'une page à l'autre | [EXISTANT] — PERF-04, `paginer-listes-restantes` ; `api/DettesEtVeillePagineesTest#perf04S1DettesParPages` |
| Page de suggestions (`GET …/suggestions?page=&size=`) | `{items, page, size, total, enAttente}`, en attente d'abord ; la vue radar passe d'une page des suggestions en attente à l'autre | 50 par défaut, de 1 à 200 ; valeur non entière : 400 `DONNEE_INVALIDE` ; même format en réponse d'une décision | [EXISTANT] — PERF-06 ; `api/ListesRadarPagineesTest#perf06S2EtS3SuggestionsParPages` ; [`appliquer-arbitrages-sprints-2-3`](/openspec/changes/archive/2026-12-01-appliquer-arbitrages-sprints-2-3/proposal.md) |
| Page d'historique (`GET …/standards/historique?cle=&page=&size=`) | `{items, page, size, total}`, du plus récent au plus ancien | mêmes bornes | [EXISTANT] — PERF-06 ; `api/ListesRadarPagineesTest#perf06S1HistoriqueParPages` ; [`appliquer-arbitrages-sprints-2-3`](/openspec/changes/archive/2026-12-01-appliquer-arbitrages-sprints-2-3/proposal.md) |

API REST : `/api/v1/radar/espaces/{espaceId}/` — `standards` (GET, PUT), `standards/historique`, `suggestions`, `suggestions/{id}/decision`, `echeances`, `dettes`, `parametres` (GET, PUT). Outils MCP : `get_technology_standard`, `upcoming_releases`, `check_dependency` (fin de support). Vue radar de l'IHM : adresse `/#/espaces/{espaceId}/radar` (`RadarView`, module `argos-ui/src/api/radar.ts`), cible des liens des rappels du radar (ALR-09).

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Entrée du référentiel complète et historisée | RAD-01 | dossier v2.4 §8.3 | [EXIGENCE] — `chain/RadarStandardsTest#rad01S1StandardComplet`, `catalog/standard/SaisieStandardTest#rad01S2JustificationManquante`, `rad01S3AdoptSansVersion` |
| Modification réservée aux administrateurs de l'espace ; suggestion de l'IA en attente, sans effet direct | RAD-02 | dossier v2.4 §8.3 ; BE-0058 | [EXIGENCE] — `chain/RadarStandardsTest#rad02S1Lecteur`, `rad02S2SuggestionDeLIa`, `chain/RadarBornesEtRefusTest#rad02S4ModificationParUnAutreEspace` |
| Radar par horizon des technologies de l'espace reliées au calendrier : sorties, correctifs et fins de support datés du jour courant au terme de l'horizon, bornes incluses (30 jours, 6 mois ou 1 an calendaires) ; tout autre horizon est refusé | RAD-03 | baseline v2.3 §4 ; arc42 §8.15 | [EXIGENCE] — `chain/RadarStandardsTest#rad03S1Horizon30Jours`, `chain/RadarBornesEtRefusTest#rad03BornesDesHorizons` |
| Rappel d'une sortie ou d'une fin de support, non d'un correctif, aux membres de l'espace dont un projet est concerné, une seule fois à chacun des jours de rappel de l'espace (J-30, J-7 et J0 sans réglage) ; une fin de support ne concerne que les projets dont la version appartient à la branche | RAD-04 | dossier v2.4 §6.4 ; Q-1, Q-5 | [EXIGENCE] — `chain/RadarStandardsTest#rad04S1RappelAJ30`, `rad04S4JoursReglesParLEspace`, `chain/RadarBornesEtRefusTest#rad04S6MembreDUnAutreEspace`, `rad04S7CorrectifNonRappele` |
| Dette de version quand la fin de support d'une version de l'inventaire est atteinte, dès le jour de cette fin de support, une seule par projet et composant, avec la version recommandée de l'espace | RAD-05 | dossier v2.4 §6.4 ; BE-0058 | [EXIGENCE] — `chain/RadarStandardsTest#rad05S1VersionPlusMaintenue` |
| Annonce d'un changement de statut ou de version recommandée, avec sa justification, aux membres de l'espace dont un projet utilise la technologie ; une création, un changement sans nouveau statut ni nouvelle version et une technologie sans projet ne sont pas annoncés | RAD-06 | dossier v2.4 §8.2 (type STANDARD) | [EXIGENCE] — `chain/RadarStandardsTest#rad06S1PassageEnHold`, `chain/RadarBornesEtRefusTest#rad06S4TechnologieSansProjet`, `rad06S5ChangementSansStatutNiVersion` |
| Après chaque synchronisation des cycles de vie, la passerelle IA est consultée pour chaque technologie dont la version recommandée a atteint sa fin de support et n'est pas déjà `HOLD` ; une suggestion `HOLD` est enregistrée en attente si l'IA la recommande, sans modifier le référentiel, et jamais en double tant qu'une autre attend ; passerelle indisponible ou sortie refusée : rien n'est enregistré, l'absence est journalisée, les autres espaces sont traités ; version encore supportée : aucune demande à l'IA | RAD-08 | AUD-QUA-17 ; RAD-02-S2 ; BE-0029 ; décision du porteur du projet, 2026-11-26 | [EXIGENCE] — [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md) (archivé) ; `impact/SuggestionsRadarTest` |
| Vue radar de l'espace pour tout membre : échéances par horizon, dettes de version, référentiel et suggestions en attente ; la décision sur une suggestion n'est proposée qu'à l'administrateur de l'espace | RAD-09 | AUD-QUA-17 ; AUD-ARC-22 ; RAD-02, RAD-03 ; SEC-0055 (Accepté) | [EXIGENCE] — `alimenter-inventaire-et-completer-ihm` (archivé) ; `argos-ui/tests/vues/radar.spec.ts` |
| Une clé mal encodée (`pkg:maven/%zz/x`) est refusée en 400 sur le champ `cle`, sans rien modifier ; la modification enregistrée est confirmée sans attendre son annonce, qui s'exécute hors de la requête ; un échec de l'annonce (panne d'accès aux données ou erreur imprévue) ne change pas la réponse, est journalisé avec sa cause et, s'il est imprévu, compté (`argos_evenements_asynchrones_echecs_total`) | RAD-07 | AUD-QUA-20 ; AUD-ARC-09 ; arc42 §8.5 ; ARCH-0053 (Accepté) ; décision du porteur du projet, 2026-11-26 | [EXIGENCE] — `isoler-erreurs-aux-frontieres`, `rendre-ingestion-asynchrone` (archivés) ; `chain/RadarStandardsTest` |
| Les dettes de version et les échéances de rappel d'un espace se calculent en un nombre fixe de requêtes : composants filtrés par espace en base, calendrier lu une fois par espace, dettes écrites en une instruction, échéances de tous les jours de rappel lues en une passe | RAD-10 | AUD-PER-05 ; critère de sortie du sprint 10 | [EXIGENCE] — `2026-11-27-accelerer-requetes-chaudes` (archivé) ; `chain/RequetesConstantesTest#rad08RadarEnNombreFixeDeRequetes` (RAD-10-S1, S2) |
| Jours de rappel admis : 1 à 10 valeurs entières de 0 à 365, comptées avant le retrait des doublons ; un refus ne modifie rien | RAD-12 | Q-1, Q-4 ; décision du porteur du projet, 2026-12-24 | [EXIGENCE] — `chain/RadarBornesEtRefusTest#rad12BornesDesJoursDeRappel`, `chain/RadarStandardsTest#rad04S4JoursReglesParLEspace` |
| Jours de rappel lus par tout membre, remplacés par l'administrateur : 403 pour un autre rôle, 404 pour un non-membre | RAD-13 | SEC-0055 (Accepté) ; RAD-02 | [EXIGENCE] — `chain/RadarStandardsTest#rad02S1Lecteur`, `rad04S4JoursReglesParLEspace`, `chain/RadarBornesEtRefusTest#rad13AppelantDUnAutreEspace` |
| Décision de l'administrateur sur une suggestion en attente : acceptée, elle s'applique avec l'origine `SUGGESTION` ; rejetée, le référentiel est inchangé ; déjà décidée : 409 `SUGGESTION_DECIDEE` ; décision inconnue : 400 ; autre rôle : 403 ; non-membre ou suggestion d'un autre espace : 404 | RAD-14 | RAD-02 ; BE-0058 ; SEC-0055 (Accepté) | [EXIGENCE] — `chain/RadarStandardsTest#rad02S2SuggestionDeLIa`, `chain/RadarBornesEtRefusTest#rad14S2Rejet`, `rad14S4DecisionInconnue`, `rad14S6AppelantDUnAutreEspace`, `rad14S7SuggestionDUnAutreEspace` |

Une version appartient à la branche la plus longue dont elle est égale ou qu'elle prolonge par « . » ou « - » (`14.10` → branche `14`).

## Droits d'accès et restrictions

- Consultation par les membres de l'espace ; modification, décision sur une suggestion et jours de rappel par ses administrateurs. Non-membre : `404` ; rôle insuffisant : `403` ; chaque refus est journalisé (`refus_acces`).
- Garde-fou en base (migration `V12`, SEC-0055) : sous `argos_app`, lecture par les membres (`argos_espace_lisible`) et écriture par les administrateurs de l'espace courant (`argos_administre`). Une suggestion n'est créée que par un traitement technique (`impact.SuggestionsRadar`, appelé par la tâche quotidienne du radar).
- Vue radar : la commande de décision n'apparaît que pour le rôle `ADMINISTRATEUR` lu par `GET /api/v1/espaces/{id}` ; le serveur reste seul juge du droit (RAD-02).
- Une correspondance technologie → produit endoflife.date ne sert qu'aux espaces qui l'ont saisie : le calendrier d'un utilisateur MCP ne lit que les correspondances de ses espaces.

## Effets de bord observables

- Messages `RAPPEL` et `ANNONCE` dans la table `alerte` (un par membre, canal `EMAIL` si le compte a une adresse, sinon `DESKTOP`), consultables par `/api/v1/alertes` et diffusés par `EnvoiAlertes` ; clé d'idempotence `cle_radar` (rappel : échéance et jour de rappel ; annonce : entrée d'historique du changement ; au-delà de 600 caractères, début de la clé et empreinte SHA-256).
- Impacts `dette_version` ; copie locale du calendrier (`cycle_vie`) et fraîcheur de chaque produit (`cycle_vie_produit` : `A_JOUR` ou `EN_ERREUR` avec le motif).

## Sécurité

- Adresse d'endoflife.date fixée par la configuration (`argos.radar.endoflife.url`), identifiant de produit contrôlé puis encodé, aucune redirection suivie, délai (`PT10S`) et taille de réponse (1 Mio) bornés ; réponse traitée comme une donnée non fiable (cycle mal formé ignoré, textes tronqués).
- Saisies contrôlées (longueurs, caractères de contrôle refusés), requêtes SQL paramétrées.
- Suggestions de l'IA : seules des données publiques sont envoyées à la passerelle (libellé de la technologie, version, date de fin de support, source) ; la sortie passe par la validation de la passerelle (BE-0029) et n'écrit jamais dans le référentiel.

## Qualités mesurables

[QUESTION] Aucune cible chiffrée dans les sources.

## Diagrammes

### DF-RAD-1 — Statuts du référentiel

- **Question** : que signifie chaque statut d'une technologie ?
- **Type** : organigramme
- **Portée** : existant ; les quatre statuts et leur signification sont ceux de `ReferentielStandards.Statut` (RAD-01), les flèches figurent l'ordre habituel d'un radar et le serveur n'impose aucune transition entre statuts
- **Exigences** : RAD-01, RAD-02

```mermaid
flowchart LR
    AS["ASSESS<br/>à étudier"] --> TR["TRIAL<br/>projets pilotes"]
    TR --> AD["ADOPT<br/>standard recommandé"]
    AD --> HO["HOLD<br/>ne plus introduire"]
    TR --> HO
```

Les statuts suivent le principe d'un radar technologique ; chaque changement est justifié, historisé et annoncé aux projets concernés.

### DF-RAD-2 — Modification du référentiel et annonce

- **Question** : que traverse la modification d'un standard, où chaque refus est-il prononcé, et quand l'annonce part-elle ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `argos-server/src/main/java/io/argos/api/RadarResource.java` (`enregistrer`), `argos-server/src/main/java/io/argos/catalog/standard/ReferentielEspace.java` (`enregistrer`, `appliquer`), `argos-server/src/main/java/io/argos/catalog/standard/SaisieStandard.java`, `argos-server/src/main/java/io/argos/impact/RadarProjets.java` (`surStandardModifie`), `argos-server/src/main/java/io/argos/alerting/RappelsRadar.java` (`surAnnonce`) ; `chain/RadarStandardsTest`, `catalog/standard/SaisieStandardTest`
- **Exigences** : RAD-01, RAD-02, RAD-06, RAD-07

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Admin as Administrateur de l'espace
    participant Api as RadarResource
    participant Ref as ReferentielEspace
    participant DB as PostgreSQL
    participant Rad as RadarProjets
    participant Inv as InventoryQueries
    participant Rap as RappelsRadar

    Admin->>Api: PUT /api/v1/radar/espaces/{espaceId}/standards
    alt appelant non membre de l'espace
        Api-->>Admin: 404, refus journalisé NON_MEMBRE
    else membre non administrateur
        Api-->>Admin: 403, refus journalisé ROLE_INSUFFISANT (RAD-02-S1)
    else administrateur
        Api->>Ref: enregistrer(compte, espace, saisie)
        alt saisie invalide
            Ref-->>Api: DonneeInvalide
            Api-->>Admin: 400, champ nommé (RAD-01-S2, RAD-07-S1)
        else saisie valide
            Ref->>DB: verrouiller l'entrée, INSERT ou UPDATE standard_technologie, INSERT standard_historique
            Ref-->>Api: entrée enregistrée
            Api-->>Admin: 200, sans attendre l'annonce (RAD-07-S4)
            opt statut ou version recommandée modifiés
                Ref-)Rad: StandardModifie
                Rad->>Inv: composants de l'espace qui portent la clé
                opt au moins un projet concerné
                    Rad-)Rap: AnnonceStandard (projets, justification)
                    Rap->>DB: alerte ANNONCE par membre de l'espace, EN_ATTENTE
                end
            end
        end
    end
```

| Étape | Précision | Preuve |
|---|---|---|
| Contrôle du rôle | par la couche API, puis par la RLS de `standard_technologie` (`argos_administre`, migration `V12__radar_et_standards.sql`) | `Access#administrator`, `ReferentielEspace#enregistrer` |
| Saisie invalide | champ manquant (`CHAMP_MANQUANT`) ou invalide (`DONNEE_INVALIDE`) : clé qui n'est pas un PURL sans version, statut inconnu, version absente pour `ADOPT`, date mal formée, caractères de contrôle | `SaisieStandard#valider` |
| Modification concurrente | deux créations simultanées de la même clé : 409 `MODIFICATION_CONCURRENTE` pour la seconde | `ReferentielEspace#inserer` |
| Création | une entrée créée est historisée mais ne publie aucun `StandardModifie` : aucune annonce | `ReferentielEspace#appliquer` |
| Annonce | deux observateurs asynchrones successifs, hors de la requête ; une panne d'accès aux données y est journalisée, une erreur imprévue est comptée (RAD-07-S2, S3) | `RadarProjets#surStandardModifie`, `RappelsRadar#annoncerOuJournaliser` |
| Idempotence | la clé de l'annonce porte l'identifiant de la ligne d'historique : un relais rejoué ne crée pas de second message | `RappelsRadar#annoncer` |

Trois modules se relaient parce que `catalog` ne connaît ni les inventaires ni les messages : `impact` confronte la clé aux inventaires de l'espace, `alerting` écrit un message par membre. L'acceptation d'une suggestion (DF-RAD-3) applique la même écriture avec l'origine `SUGGESTION`, annonce comprise. La tâche quotidienne du radar et la production des suggestions ont leurs séquences en arc42 (D-18, §8.15 ; D-22, §6.9).

### DF-RAD-3 — Suggestion de l'IA

- **Question** : quels états une suggestion traverse-t-elle, et qui peut la faire changer d'état ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : [EXISTANT] — colonne `standard_suggestion.etat` (migration `V12__radar_et_standards.sql`), `argos-server/src/main/java/io/argos/catalog/standard/ReferentielEspace.java` (`suggerer`, `decider`), `argos-server/src/main/java/io/argos/impact/SuggestionsRadar.java` ; `impact/SuggestionsRadarTest`, `chain/RadarStandardsTest#rad02S2SuggestionDeLIa`
- **Exigences** : RAD-02, RAD-08, RAD-09, RAD-14

```mermaid
stateDiagram-v2
    state "EN_ATTENTE" as Attente
    state "ACCEPTEE" as Acceptee
    state "REJETEE" as Rejetee

    [*] --> Attente: tâche quotidienne, version recommandée en fin de support
    Attente --> Acceptee: administrateur accepte
    Attente --> Rejetee: administrateur rejette
    Acceptee --> [*]
    Rejetee --> [*]
```

| Transition ou refus | Règle | Preuve |
|---|---|---|
| Création | par le seul traitement technique, si l'IA recommande `HOLD` et qu'aucune suggestion n'attend pour cette clé dans l'espace (RAD-08-S2) ; passerelle indisponible ou sortie refusée : rien n'est créé (RAD-08-S3) | `SuggestionsRadar#produire`, `ReferentielEspace#suggerer` |
| Acceptation | la suggestion s'applique au référentiel comme une saisie, origine `SUGGESTION`, dans la même transaction (RAD-09-S2) | `ReferentielEspace#decider` |
| Acceptation invalide | une entrée qui ne passe pas la validation (responsable ou date de revue absents pour une technologie nouvelle) : 400, suggestion toujours en attente | `ReferentielEspace#decider`, `SaisieStandard#valider` |
| Rejet | le référentiel est inchangé (RAD-14-S2) | `ReferentielEspace#decider` |
| Décision répétée | suggestion déjà décidée : 409 `SUGGESTION_DECIDEE`, état conservé (RAD-14-S3) | `ReferentielEspace#lireSuggestion` |
| Rôle | décision par un administrateur de l'espace ; membre d'un autre rôle : 403 ; non-membre ou suggestion d'un autre espace : 404 | `RadarResource#decider` |

`ACCEPTEE` et `REJETEE` sont terminaux : aucune route ne remet une suggestion en attente. Une suggestion ne modifie jamais le référentiel par elle-même (RAD-02-S2). Après un rejet, la tâche du lendemain peut en créer une nouvelle pour la même technologie si sa version recommandée reste en fin de support (« Écarts constatés »).

### DF-RAD-4 — Modèle du référentiel et du radar

- **Question** : quels objets le radar relie-t-il, et quels invariants portent-ils ?
- **Type** : UML classes (modèle conceptuel, pas un schéma de base)
- **Portée** : [EXISTANT] — tables de la migration `V12__radar_et_standards.sql` (`standard_technologie`, `standard_historique`, `standard_suggestion`, `radar_parametres`, `cycle_vie_produit`, `cycle_vie`, `dette_version`) ; `chain/RadarStandardsTest`
- **Exigences** : RAD-01, RAD-02, RAD-04, RAD-05, RAD-11, RAD-12

```mermaid
classDiagram
    class Espace
    class Standard {
        cle
        statut
        versionRecommandee
        produitCycleVie
    }
    class VersionHistorisee {
        origine : SAISIE ou SUGGESTION
        modifiePar
    }
    class Suggestion {
        cle
        statut
        etat
    }
    class ParametresRadar {
        rappelsJours
    }
    class Produit {
        etat : A_JOUR ou EN_ERREUR
    }
    class Cycle {
        sortieLe
        finSupportLe
    }
    class DetteVersion {
        version
        finSupportLe
        versionStandard
    }

    Espace "1" *-- "0..*" Standard : référentiel
    Standard "1" *-- "1..*" VersionHistorisee : historique
    Espace "1" *-- "0..*" Suggestion : suggestions
    Espace "1" *-- "0..1" ParametresRadar : jours de rappel
    Standard "0..*" ..> "0..1" Produit : produitCycleVie
    Produit "1" *-- "0..*" Cycle : calendrier
    Espace "1" o-- "0..*" DetteVersion : projets de l'espace
```

| Invariant | Portée | Preuve |
|---|---|---|
| Une entrée par espace et par clé | `Standard` | contrainte `standard_technologie_uk` |
| Version recommandée obligatoire pour `ADOPT` | `Standard` (RAD-01) | contrainte `standard_adopt_version_ck` |
| Responsable et justification non vides, date de revue présente | `Standard` (RAD-01) | contraintes de `standard_technologie` |
| Au plus une suggestion `EN_ATTENTE` par espace et par clé | `Suggestion` (RAD-08) | `ReferentielEspace#suggerer` (insertion conditionnelle, sans contrainte en base) |
| De 1 à 10 jours de rappel entre 0 et 365 ; `[30, 7, 0]` sans ligne enregistrée | `ParametresRadar` (RAD-04, RAD-12) | contrainte de `radar_parametres`, `RappelsRadar.RAPPELS_PAR_DEFAUT` |
| Une dette par projet et par composant | `DetteVersion` (RAD-05) | contrainte `dette_version_uk` |

Une suggestion désigne sa technologie par la clé, sans référence à l'entrée du référentiel : elle peut viser une technologie que l'espace n'a pas encore enregistrée. Le lien d'un standard vers un produit d'endoflife.date est une valeur saisie (`produit_cycle_vie`), sans clé étrangère : le calendrier (`Produit`, `Cycle`) est une copie publique, commune aux espaces, que le module `release-radar` écrit seul. La dette de version appartient au module `impact` et porte la version recommandée de l'espace au moment de son calcul.

### DF-RAD-5 — Réglage des jours de rappel

- **Question** : que traverse le réglage des jours de rappel, et où chaque refus est-il prononcé ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `argos-ui/src/views/espace/RappelsJours.vue` (`enregistrer`), `argos-server/src/main/java/io/argos/api/RadarResource.java` (`modifierParametres`), `argos-server/src/main/java/io/argos/alerting/RappelsRadar.java` (`modifierParametres`), `argos-server/src/main/java/io/argos/regintel/EcheancesReglementaires.java` (`valider`) ; `chain/RadarStandardsTest`, `chain/RadarBornesEtRefusTest`, `argos-ui/tests/vues/espaces.spec.ts`
- **Exigences** : RAD-11, RAD-12, RAD-13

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
| Validation | le nombre de valeurs se compte avant le retrait des doublons : onze valeurs dont un doublon sont refusées (RAD-12-S9) | `EcheancesReglementaires#valider` |
| Lecture | `GET` de la même route par tout membre ; sans ligne enregistrée, `[30, 7, 0]` (RAD-13-S1) | `RappelsRadar#parametres` |
| Usage | la tâche quotidienne lit ces jours pour chaque espace suivi (RAD-04) ; sa séquence est D-18, arc42 §8.15 | `RappelsRadar#rappelerEspace` |

La lecture des jours et la tâche quotidienne ne sont pas dessinées : la première tient en une lecture sous RLS, la seconde a sa séquence en arc42 (D-18, §8.15). `alerting` appelle la validation de `regintel` parce que les trois familles de rappels (radar, réglementaire, opportunités) partagent la même règle.

## Critères d'acceptation

Scénarios RAD-01-S1 à RAD-06-S1 du changement archivé ; RAD-07-S1 à RAD-07-S3 du changement `isoler-erreurs-aux-frontieres`, RAD-07 modifiée (S3, S4) par `rendre-ingestion-asynchrone` ; RAD-08-S1 à RAD-08-S4, RAD-09-S1 et RAD-09-S2 du changement [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/specs/radar-standards/spec.md) ; RAD-10-S1 et RAD-10-S2 du changement [`accelerer-requetes-chaudes`](/openspec/changes/archive/2026-11-27-accelerer-requetes-chaudes/specs/radar-standards/spec.md) ; aucun scénario qualité transverse supplémentaire. RAD-11-S1 à RAD-11-S3 de la [spec de référence](/openspec/specs/radar-standards/spec.md) (`completer-le-parametrage`) : lecture des rappels vue en recette R-11, enregistrement en recette R-13, non jouée (`docs/project/validation/recette-poste.md`). RAD-01-S3, RAD-02-S3 et S4, RAD-03-S2 à S11, RAD-04-S2 à S7, RAD-05-S2 à S6, RAD-06-S2 à S5, RAD-09-S3 à S5, RAD-11-S4 et S5, RAD-12-S1 à S9, RAD-13-S1 à S4 et RAD-14-S1 à S7 : changement [`clarifier-rappels-et-bornes-du-radar`](/openspec/changes/archive/2026-12-27-clarifier-rappels-et-bornes-du-radar/specs/radar-standards/spec.md), bornes et refus prouvés par les tests de la « Traçabilité ».

## Interprétations introduites par un changement

- [EXISTANT] « Utilisateurs des projets concernés » (RAD-04, RAD-06) : membres de l'espace du projet, quel que soit leur rôle ; rappels et annonces ne dépendent pas des abonnements (`argos-server/src/main/java/io/argos/alerting/RappelsRadar.java`).
- [EXISTANT] Canal des rappels et annonces : `EMAIL` si le compte a une adresse, sinon `DESKTOP` (`argos-server/src/main/java/io/argos/alerting/RappelsRadar.java`).
- [EXISTANT] La correspondance avec endoflife.date est saisie par l'administrateur dans l'entrée du référentiel (`produitCycleVie`, `argos-server/src/main/java/io/argos/catalog/standard/ReferentielEspace.java`).
- [EXISTANT] La suggestion de l'IA est enregistrée par un point d'entrée Java (`ReferentielEspace.suggerer`), appelé par le producteur planifié `impact.SuggestionsRadar` après la synchronisation des cycles de vie (RAD-08, décision D4 du changement `alimenter-inventaire-et-completer-ihm`) ; aucune route REST ni aucun outil MCP ne la crée (`impact/SuggestionsRadarTest`).
- [EXISTANT] Une version recommandée déjà au statut `HOLD` n'est pas soumise à l'IA (`impact/SuggestionsRadarTest#uneVersionDejaEnHoldNEstPasSoumise`).
- [EXISTANT] La tâche quotidienne est portée par `alerting` (`RappelsRadar`, identité `argos-radar-quotidien`), qui actualise d'abord le radar (`impact.RadarProjets`) : les règles de dépendance des modules (arc42 §5.6) ne permettent pas à `release-radar` d'appeler `inventory` ou `alerting`.

## Écarts constatés

- Les statuts du référentiel et les rappels ne figurent que dans le dossier de proposition v2.4, hors dépôt ; ils sont reportés en arc42 §8.15.
- La vue radar d'`argos-ui` ne modifie pas le référentiel ; la tâche 4.2 du changement archivé reste vérifiée par un parcours de bout en bout au niveau de l'API (`chain/ParcoursRadarTest`).
- La durée de la tâche quotidienne du radar dépend des appels à la passerelle IA (un par technologie en fin de support sans suggestion en attente), bornés par les quotas et le délai de la passerelle (IAG-03).
- Une suggestion rejetée par un administrateur peut être proposée de nouveau au passage suivant si la version recommandée reste en fin de support : seul l'état `EN_ATTENTE` empêche une nouvelle demande.
- Un rappel n'est calculé que pour le jour exact (aujourd'hui + N) : un jour où la tâche ne s'exécute pas, ses rappels ne sont pas rattrapés le lendemain.
- L'aide de la saisie de l'IHM annonce « De 1 à 10 nombres distincts » (`argos-ui/src/views/espace/RappelsJours.vue`) et la réponse 400 du contrat REST « De 1 à 10 jours distincts » (`argos-server/src/main/java/io/argos/api/RadarResource.java`), alors que les doublons sont acceptés puis retirés (RAD-12) ; le texte de l'IHM est gardé (Q-8).
- Aucune exigence ne dit que `GET …/echeances` sans paramètre vaut l'horizon `30j`, ni que ce paramètre se lit sans tenir compte de la casse et des espaces (`argos-server/src/main/java/io/argos/api/RadarResource.java`, `echeances`).

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | Les rappels J-30, J-7, J0 sont-ils fixes ou paramétrables par espace ? | répondue le 2026-11-16 : paramétrables par espace, J-30, J-7 et J0 par défaut [DÉCISION] | Product Owner |
| Q-2 | Quelles sources de calendrier en plus d'endoflife.date ? | répondue le 2026-11-16 : endoflife.date seulement (API publique gratuite) ; d'autres sources plus tard [DÉCISION] | porteur du projet |
| Q-3 | Un espace peut-il partir d'un référentiel modèle publié par Argos ? | répondue le 2026-11-16 : non pour l'instant : chaque espace construit son référentiel [DÉCISION] | Product Owner |
| Q-4 | Une liste de onze jours de rappel dont un doublon est-elle refusée ? | répondue le 2026-12-24 : oui, les valeurs se comptent avant le retrait des doublons (RAD-12-S9) [DÉCISION] | porteur du projet |
| Q-5 | Les correctifs du radar sont-ils rappelés ? | répondue le 2026-12-24 : non, seules les sorties et les fins de support le sont (RAD-04-S7) [DÉCISION] | porteur du projet |
| Q-6 | Faut-il scinder RAD-07 (refus d'une clé mal encodée, confirmation sans attente de l'annonce) et retirer de RAD-02 la part « suggestion de l'IA » ? | répondue le 2026-12-24 : oui, dans un changement distinct, à ouvrir ; RAD-02 et RAD-07 gardent leur portée d'ici là [DÉCISION] | porteur du projet |
| Q-7 | Les sources hors dépôt (dossier v2.4, baseline v2.3) restent-elles citées ? | répondue le 2026-12-24 : oui, à côté d'arc42 §8.15 [DÉCISION] | porteur du projet |
| Q-8 | L'aide de la saisie, « nombres distincts », est-elle corrigée ? | répondue le 2026-12-24 : non, le texte est gardé [DÉCISION] | porteur du projet |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| RAD-01 | RAD-01-S1 à S3 | Composants | 1.1 | `chain/RadarStandardsTest#rad01S1StandardComplet`, `catalog/standard/SaisieStandardTest#rad01S2JustificationManquante`, `rad01S3AdoptSansVersion` |
| RAD-02 | RAD-02-S1 à S4 | Composants ; DF-RAD-2 | 1.2 | `chain/RadarStandardsTest#rad02S1Lecteur` (S1, S3), `rlsDuReferentiel`, `rad02S2SuggestionDeLIa`, `chain/RadarBornesEtRefusTest#rad02S4ModificationParUnAutreEspace` |
| RAD-03 | RAD-03-S1 à S11 | DC-1 | 2.1 | `chain/RadarStandardsTest#rad03S1Horizon30Jours` (S1, S10, S11), `contratConnecteurEndoflife`, `chain/RadarBornesEtRefusTest#rad03BornesDesHorizons` (S2 à S9) |
| RAD-04 | RAD-04-S1 à S7 | DC-1 | 2.2 | `chain/RadarStandardsTest#rad04S1RappelAJ30` (S1, S2, S3, S5), `rad04S4JoursReglesParLEspace`, `chain/RadarBornesEtRefusTest#rad04S6MembreDUnAutreEspace`, `rad04S7CorrectifNonRappele` |
| RAD-05 | RAD-05-S1 à S6 | DC-1 | 2.3 | `chain/RadarStandardsTest#rad05S1VersionPlusMaintenue` |
| RAD-06 | RAD-06-S1 à S5 | Composants ; DF-RAD-2 | 1.3 | `chain/RadarStandardsTest#rad06S1PassageEnHold` (S1 à S3), `chain/RadarBornesEtRefusTest#rad06S4TechnologieSansProjet`, `rad06S5ChangementSansStatutNiVersion` |
| RAD-08 | RAD-08-S1 à S4 | `alimenter-inventaire-et-completer-ihm` design.md D4, DC-2 ; arc42 §6.9 | 2.1 | `impact/SuggestionsRadarTest` (`rad08S1VersionRecommandeeEnFinDeSupport` à `rad08S4VersionEncoreSupportee`, `uneVersionDejaEnHoldNEstPasSoumise`) |
| RAD-09 | RAD-09-S1 à S5 | `alimenter-inventaire-et-completer-ihm` design.md D6 | 4.2 | `argos-ui/tests/vues/radar.spec.ts` (Vitest) |
| RAD-07 | RAD-07-S1 à S4 | `isoler-erreurs-aux-frontieres` design.md D2, D4, DC-3 ; `rendre-ingestion-asynchrone` design.md D5, DC-5 | 1.2, 3.1, 3.3 ; 5.1 | `catalog/standard/SaisieStandardTest#rad07S1CleMalEncodee`, `chain/RadarStandardsTest#rad07S2AnnonceEnPanneApresLEnregistrement`, `rad07S3AnnonceEnErreurImprevueJournaliseeEtComptee`, `rad07S4AnnonceSansAttente` ; boucles du radar : `espaceEnErreurImprevueDansLaTacheQuotidienne`, `produitEnErreurImprevueDansLaSynchronisationDesCycles` |
| RAD-10 | RAD-10-S1, S2 | `2026-11-27-accelerer-requetes-chaudes` D8 | 5.1 | `chain/RequetesConstantesTest#rad08RadarEnNombreFixeDeRequetes` (le nom de la méthode porte `rad08`, mais sa Javadoc l'attribue à RAD-10-S1 et S2 ; RAD-08 est couvert par `impact/SuggestionsRadarTest` ; la méthode n'est pas renommée [DÉCISION — porteur du projet, 2026-12-08]) ; `chain/RadarStandardsTest`, `chain/ParcoursRadarTest` |
| RAD-11 | RAD-11-S1 à S5 | `completer-le-parametrage` « IHM » ; DF-RAD-5 | 2.3 | `argos-ui/tests/vues/espaces.spec.ts`, `argos-ui/tests/espaces.test.mjs` ; `e2e/tests/espaces.spec.ts` (S1) |
| RAD-12 | RAD-12-S1 à S9 | DF-RAD-5 ; `clarifier-rappels-et-bornes-du-radar` design.md D1, D2, D4 | 1.5, 2.5 | `chain/RadarStandardsTest#rad04S4JoursReglesParLEspace` (S1), `chain/RadarBornesEtRefusTest#rad12BornesDesJoursDeRappel` (S2 à S9) |
| RAD-13 | RAD-13-S1 à S4 | DF-RAD-5 ; `clarifier-rappels-et-bornes-du-radar` design.md D1 | 1.2, 1.5, 2.6 | `chain/RadarStandardsTest#rad04S4JoursReglesParLEspace` (S1), `rad02S1Lecteur` (S2), `chain/RadarBornesEtRefusTest#rad13AppelantDUnAutreEspace` (S3, S4) |
| RAD-14 | RAD-14-S1 à S7 | DF-RAD-3 ; `clarifier-rappels-et-bornes-du-radar` design.md D3 | 1.8, 2.7 | `chain/RadarStandardsTest#rad02S2SuggestionDeLIa` (S1, S3, S5), `chain/RadarBornesEtRefusTest#rad14S2Rejet`, `rad14S4DecisionInconnue`, `rad14S6AppelantDUnAutreEspace`, `rad14S7SuggestionDUnAutreEspace` |

Tests dans `argos-server/src/test/java/io/argos/` : paquet `chain`, sauf `catalog/standard/SaisieStandardTest` et `impact/SuggestionsRadarTest` ; parcours de bout en bout : `chain/ParcoursRadarTest`.
