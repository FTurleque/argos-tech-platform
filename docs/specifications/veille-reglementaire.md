# Fiche capacité : `veille-reglementaire`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `REG` |
| Spec de référence | [`/openspec/specs/veille-reglementaire/spec.md`](/openspec/specs/veille-reglementaire/spec.md) |
| Changements archivés | [`2026-11-17-suivre-veille-reglementaire`](/openspec/changes/archive/2026-11-17-suivre-veille-reglementaire/proposal.md) |
| Changements archivés, suite | [`durcir-autorisations-et-debits`](/openspec/changes/archive/2026-11-25-durcir-autorisations-et-debits/proposal.md) (REG-09) ; [`fiabiliser-ma-veille`](/openspec/changes/archive/2026-12-06-fiabiliser-ma-veille/proposal.md) (REG-11) |
| Changement archivé du 2026-12-13 | [`completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md) (REG-12 à REG-14) |
| Changement archivé du 2026-12-27 | [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/proposal.md) (REG-01, REG-04 à REG-07, REG-09 et REG-11 modifiées, REG-15 à REG-24) |
| Statut de la capacité | livrée |
| Composants (arc42 §5) | `reg-intel`, `source-ingestion`, `catalog`, `ai-gateway`, `scm-connector`, `alerting` (arc42 §5.4.3) |
| Décision | [BE-0030](../architecture/adr/BE-0030-veille-reglementaire-expert-metier.md) (Accepté), qui remplace ADR-0018 |
| Autres changements archivés | [`2026-12-07-restreindre-rattachement-depots`](/openspec/changes/archive/2026-12-07-restreindre-rattachement-depots/proposal.md) (REG-10, archivé) |

## Objectif

[EXISTANT — `suivre-veille-reglementaire`] Les experts métier d'un espace reçoivent les textes du Journal officiel qui touchent leurs domaines, avec une fiche fiable et un calendrier ; aucune analyse n'est diffusée avant leur validation.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Administrateur de l'espace | définit les domaines, les règles de rattachement, les experts et les jours de rappel | [EXISTANT] — `ReglementaireResource` |
| Expert métier | membre CONTRIBUTEUR ou ADMINISTRATEUR désigné pour un domaine ; voit, corrige, valide ou rejette les fiches de ses domaines, fait avancer le suivi | [EXISTANT] — `ExpertiseFiches` ; BE-0030 (Accepté) |
| Membre de l'espace | consulte les fiches validées et le calendrier ; reçoit les rappels si son profil `expert-metier` est actif | [EXISTANT] — PRF-06 |
| Administrateur plateforme | consulte l'état de la source et rejoue la collecte d'un jour | [EXISTANT] — `ReglementaireResource` (`GET /api/v1/reglementaire/collecte`, `POST /api/v1/reglementaire/collectes`) |
| DILA (jeux de données JORF) | publie les archives quotidiennes du Journal officiel sous Licence Ouverte | [DÉCISION] — Q-1 ; [EXISTANT] — `ArchivesJorf` |
| GitHub, GitLab | hébergent la demande d'évolution associée à un texte | [DÉCISION] — Q-3 ; [EXISTANT] — `DemandesEvolution` |

## Périmètre et exclusions

Inclus :

- Textes du Journal officiel lus dans les archives JORF de la DILA ; codes consolidés modifiés repérés par les liens de ces textes.

Exclus :

- L'API PISTE de Légifrance, tant que ses conditions d'usage ne sont pas vérifiées (Q-1).
- La lecture des archives LEGI (codes consolidés) : les liens « version consolidée » pointent vers Légifrance.
- Les autres sources réglementaires (normes déclaratives, sites ministériels) : pages surveillées par `veille-rss-web`.
- Tout avis juridique.

## Écrans

[DÉCISION — porteur du projet, 2026-12-12] La page d'un espace de l'IHM porte la partie « Réglementaire » (`#/espaces/:id?partie=reglementaire`, `argos-ui/src/views/espace/ReglementaireEspace.vue`) :

| Zone | Contenu | Commandes |
|---|---|---|
| Fiches réglementaires | fiches visibles de la personne, 200 au plus, de la plus récente publication à la plus ancienne ; filtre par domaine, et par état pour un expert désigné ; sous la liste, quand le serveur signale des fiches restantes (REG-21), l'annonce « Les 200 fiches les plus récentes sont affichées ; un filtre montre les plus anciennes. » (REG-22), absente sans ce signalement | ouvrir une fiche (`&fiche=<id>`) |
| Fiche | texte et liens, résumé, date d'effet ou date à confirmer avec la proposition de l'IA, domaines et leur origine, suivi, historique, mentions de source, d'IA et d'avis juridique | expert d'un domaine de la fiche : corriger, valider, rejeter avec un motif, avancer le suivi, associer une demande d'évolution |
| Calendrier des entrées en vigueur | fiches validées et datées des douze mois à venir, par pages | — |
| Domaines | règles et experts de chaque domaine | administrateur : créer, renommer, supprimer, ajouter ou retirer une règle, désigner les experts parmi les contributeurs et les administrateurs |
| Rappels réglementaires | jours de rappel | administrateur : les remplacer |

- Une validation, un rejet et une étape du suivi sont définitifs ; chacun demande une confirmation, et une correction non enregistrée retient la validation. Un champ que l'expert n'a pas touché suit la fiche relue.
- Le code d'un domaine vient de son nom (minuscules, sans accent) ; un nom dont le code est déjà pris est refusé par l'écran, pour ne pas renommer le domaine existant.
- Les règles et les experts sont relus juste avant d'être remplacés, la route les remplaçant en bloc : seuls les ajouts et retraits de la personne sont appliqués.

L'administrateur plateforme suit la collecte du Journal officiel dans « Paramètres » > « Sources officielles » (COL-18, [`collecte-avis-securite`](collecte-avis-securite.md)) : état, dernier jour collecté, jours en échec ou abandonnés, rejeu d'un jour de l'année écoulée et bilan de cette collecte.

## Préconditions et déclencheurs

Domaines, règles et experts configurés dans l'espace (aucun dictionnaire type : Q-4). Collecte quotidienne à 06:30 (`argos.reglementaire.collecte.cron`) des trois derniers jours (`argos.reglementaire.relecture-jours`) et des jours manqués, rappels à 07:15 (`argos.reglementaire.rappels.cron`), fuseau `argos.alerting.fuseau`.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Archive JORF | index et `JORF_AAAAMMJJ-HHMMSS.tar.gz` | `GET` sans redirection, délai et tailles bornés ; XML sans DTD ni entité externe (refus de tout `DOCTYPE`) ; archive lue une seule fois (`reg_collecte_jour.archives_lues`) ; archive absente ou trop volumineuse écartée sans bloquer son jour | [EXISTANT] |
| Texte officiel | identifiant `JORFTEXT…`, nature, NOR, ministère, titre, dates de publication et d'effet, codes et articles modifiés | enregistré une seule fois par identifiant (REG-01) ; données externes non fiables, texte brut borné | [EXISTANT] |
| Règle du dictionnaire | type `NATURE`, `MINISTERE`, `NOR`, `CODE`, `MOT_CLE` et valeur | 200 règles au plus par domaine ; préfixe NOR en lettres | [EXISTANT] |
| Fiche | résumé, articles modifiés, date d'effet (« date à confirmer » sinon), domaines et leur origine, liens vers le texte publié et sa version consolidée, mentions IA, validation, avis juridique, source et date de dernière mise à jour des données (date de l'archive DILA) | invisible des non-experts avant validation (REG-05) ; résumé obligatoire pour valider | [EXISTANT] |
| Demande d'évolution | adresse d'un ticket ou d'une demande de fusion GitHub ou GitLab | forge configurée seulement ; état lu en lecture seule ; demande inexistante refusée | [EXISTANT] |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Collecte quotidienne sans doublon ; reprise du jour manqué, source `DEGRADE` en cas d'échec ; le rejeu d'un jour prépare les fiches manquantes | REG-01 | BE-0030 (Accepté) | [EXIGENCE] — `2026-11-17-suivre-veille-reglementaire` (archivé) ; `CollecteReglementaire`, `regintel/CollecteReglementaireTest` |
| Qualification par les règles de l'espace ; proposition IA marquée avec sa confiance si aucune règle ne s'applique (natures `LOI`, `ORDONNANCE`, `DECRET`, `ARRETE`, 20 propositions au plus par espace et par collecte) | REG-02 | BE-0058, BE-0030 (Accepté) | [EXIGENCE] — `2026-11-17-suivre-veille-reglementaire` (archivé) ; `Qualification`, `PreparationFiches`, `regintel/QualificationEtDatesTest` |
| Date de publication et date d'effet distinctes ; « date à confirmer » sans date extraite ; date proposée par l'IA affichée comme proposition | REG-03 | BE-0030 (Accepté) | [EXIGENCE] — `2026-11-17-suivre-veille-reglementaire` (archivé) ; `DatesTexte`, `regintel/QualificationEtDatesTest` |
| Fiche préparée, « en attente de validation », avec la mention `produit par l'IA` tant que son résumé vient du modèle ; sans IA, préparée sans résumé | REG-04 | IAG-04, BE-0029 (Accepté) | [EXIGENCE] — `2026-11-17-suivre-veille-reglementaire` (archivé) ; `AnalyseIa`, `chain/VeilleReglementaireTest` |
| Fiche visible des seuls experts de ses domaines avant validation ; corrections et décisions historisées ; une fiche décidée ne se corrige, ne se valide ni ne se rejette plus (409 `FICHE_DECIDEE`) | REG-05 | PRF-06 | [EXIGENCE] — `2026-11-17-suivre-veille-reglementaire` (archivé) ; RLS V16, `ExpertiseFiches`, `chain/VeilleReglementaireTest`, `chain/RefusVeilleReglementaireTest` |
| Suivi nouveau → en analyse → sans impact / impact produit → spécifié → livré ; il commence à la validation de la fiche, et seul un expert le fait avancer | REG-06 | BE-0030 (Accepté) | [EXIGENCE] — `2026-11-17-suivre-veille-reglementaire` (archivé) ; `CycleVie`, `regintel/QualificationEtDatesTest` |
| Calendrier des fiches validées ; rappels J-90, J-30 et J-7 par défaut, réglables par espace ; le lien du rappel ouvre la fiche de l'espace, le texte officiel figure parmi ses sources | REG-07, REG-14 | Q-2 ; décision du porteur, 2026-12-13 | [EXIGENCE] — `2026-11-17-suivre-veille-reglementaire` (archivé) ; `EcheancesReglementaires`, `RappelsReglementaires`, `chain/VeilleReglementaireTest` |
| Lien vers une demande d'évolution GitHub ou GitLab | REG-08 | Q-3 | [EXIGENCE] — `2026-11-17-suivre-veille-reglementaire` (archivé) ; `DemandesEvolution`, `scm/DemandesEvolutionTest` |
| La visibilité de la fiche, l'expertise de l'appelant et l'état, « impact produit » ou au-delà (« spécifié », « livré »), sont contrôlés avant tout appel à la forge, dans une transaction terminée avant l'appel, puis de nouveau dans la transaction d'écriture ; un appelant non autorisé reçoit la réponse d'une fiche inexistante (non-membre) ou un refus pour rôle insuffisant, sans requête vers la forge ni consommation du quota du jeton du serveur | REG-09 | AUD-SEC-22 ; REG-08 ; ACC-03, ACC-04 | [EXIGENCE] — `durcir-autorisations-et-debits` (archivé) ; `chain/DemandeEvolutionControleeTest`, `api/comptes/MatriceRolesTest` |
| L'état d'une demande d'évolution est lu avec le jeton du serveur, comme l'inventaire : quand la forge en est dotée, le propriétaire du dépôt de la demande doit être admis par l'exploitant, sinon 400 `DEMANDE_NON_ADMISE` (attribut `adresse`, propriétaire nommé), fiche inchangée, aucune requête. Ce contrôle suit ceux de REG-09, si bien qu'un appelant non autorisé ne peut pas sonder la liste admise ; une forge sans jeton n'est pas restreinte | REG-10 | AUD-SEC-34 ; INV-15 ; décision Q-4 du porteur du projet, 2026-11-29 | [EXIGENCE] — [`restreindre-rattachement-depots`](/openspec/changes/archive/2026-12-07-restreindre-rattachement-depots/proposal.md) (archivé) ; `chain/ProprietairesAdmisTest` |
| `GET /api/v1/reglementaire/calendrier` rend une page au format commun des listes (`page`, `size` : 50 par défaut, 200 au plus ; `{items, page, size, total}`), dans l'ordre des dates d'effet, de la référence du texte puis de l'identifiant de la fiche, avec dans `total` le nombre exact de fiches validées visibles de la période, compté par la base ; un paramètre de page non entier donne 400 `DONNEE_INVALIDE` ; l'espace d'un autre utilisateur donne 404 | REG-11 | AUD-PER-37 ; ARCH-0059 ; rupture de forme acceptée : décision du porteur du projet, 2026-12-05 (Q-3) | [EXIGENCE] — [`fiabiliser-ma-veille`](/openspec/changes/archive/2026-12-06-fiabiliser-ma-veille/proposal.md) (archivé) ; `chain/VeilleReglementaireTest`, `chain/RefusVeilleReglementaireTest` |
| Le passage à « spécifié » exige une demande d'évolution associée, sinon 409 `DEMANDE_EVOLUTION_REQUISE`, état et historique inchangés | REG-15 | REG-06 ; REG-08 ; revue des spécifications du 2026-12-24 | [EXIGENCE] — [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/proposal.md) ; `CycleVie`, `chain/RefusVeilleReglementaireTest` |
| 100 domaines au plus par espace ; au-delà, la création est refusée (400 `DONNEE_INVALIDE`, attribut `code`), le libellé d'un domaine existant reste modifiable | REG-16 | décision du porteur du projet, 2026-12-24 | [EXIGENCE] — [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/proposal.md) ; `DictionnaireMetier`, `chain/BornesVeilleReglementaireTest` |
| 200 règles au plus par domaine ; au-delà, le remplacement est refusé (400 `DONNEE_INVALIDE`, attribut `regles`) et les règles en place sont conservées | REG-17 | décision du porteur du projet, 2026-12-24 | [EXIGENCE] — [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/proposal.md) ; `DictionnaireMetier`, `chain/BornesVeilleReglementaireTest` |
| 50 experts au plus par domaine ; au-delà, la désignation est refusée (400 `DONNEE_INVALIDE`, attribut `comptes`) et les experts en place sont conservés | REG-18 | décision du porteur du projet, 2026-12-24 | [EXIGENCE] — [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/proposal.md) ; `DictionnaireMetier`, `chain/BornesVeilleReglementaireTest` |
| De 1 à 10 jours de rappel par espace, chacun entre 0 et 365 ; sinon 400 `DONNEE_INVALIDE` (attribut `rappelsJours`) et les jours en place sont conservés | REG-19 | décision du porteur du projet, 2026-12-24 | [EXIGENCE] — [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/proposal.md) ; `EcheancesReglementaires`, `chain/BornesVeilleReglementaireTest` |
| Un jour de collecte en échec est abandonné au cinquième échec consécutif de ses archives, ou dès qu'il précède la fenêtre de reprise de 31 jours, jour courant compris ; la collecte passe aux jours suivants et l'administrateur plateforme peut le rejouer | REG-20 | décision du porteur du projet, 2026-12-24 | [EXIGENCE] — [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/proposal.md) ; `CollecteReglementaire`, `regintel/CollecteReglementaireTest` |
| `GET /api/v1/reglementaire/fiches` rend un tableau d'au plus `limite` fiches visibles (de 1 à 200, 50 par défaut ; hors bornes : 400 `DONNEE_INVALIDE`), de la publication la plus récente à la plus ancienne, et porte l'en-tête de réponse `Argos-Fiches-Restantes: true` quand d'autres fiches visibles de l'appelant répondent aux critères ; l'en-tête est absent sinon. Le reste se lit par une ligne de plus que `limite`, sous le contexte de l'appelant : une fiche invisible n'est ni restituée ni signalée. L'en-tête est exposé aux origines autorisées, dont `app://argos` (`quarkus.http.cors.exposed-headers`) | REG-21 | décision du porteur du projet, 2026-12-24 (principe) et 2026-12-25 (nom de l'en-tête) ; ARCH-0059 (Accepté), point 5 | [EXIGENCE] — [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/proposal.md) ; `FichesEnBase.lister`, `ReglementaireResource.listerFiches`, `chain/RefusVeilleReglementaireTest` |
| L'IHM annonce sous la liste des fiches que seules les plus récentes sont affichées et qu'un filtre montre les autres, quand la réponse porte le signalement de REG-21, et jamais sur le seul nombre de fiches reçues | REG-22 | décision du porteur du projet, 2026-12-24 ; REG-13 ; REG-21 | [EXIGENCE] — [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/proposal.md) ; `argos-ui/src/api/reglementaire.ts` (`fetchFiches`), `argos-ui/src/views/espace/FichesReglementaires.vue`, `argos-ui/tests/vues/reglementaire.spec.ts` |
| Chaque collecte relit les 3 derniers jours, jour courant compris, et ne télécharge que leurs archives non encore lues : une archive publiée après la collecte de son jour est lue tant que ce jour est l'un des trois | REG-23 | décision du porteur du projet, 2026-12-24 | [EXIGENCE] — [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/proposal.md) ; `CollecteReglementaire`, `regintel/CollecteReglementaireTest` |
| Un rappel manqué le jour prévu part lors d'un passage de l'un des 2 jours suivants (3 jours, jour prévu compris), une seule fois ; au-delà, il ne part plus | REG-24 | décision du porteur du projet, 2026-12-24 | [EXIGENCE] — [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/proposal.md) ; `EcheancesReglementaires`, `chain/BornesVeilleReglementaireTest` |

## Droits d'accès et restrictions

- Configuration des domaines, règles, experts et rappels : administrateurs de l'espace (politiques `argos_administre`, migration V16).
- Lecture, correction, validation, rejet, transitions et demande d'évolution d'une fiche en attente : experts d'un des domaines de la fiche, membres CONTRIBUTEUR ou ADMINISTRATEUR (fonction `argos_expert_fiche`). Seul un expert de la fiche lui rattache un domaine (politique `fiche_domaine_ajout`).
- Une fiche validée ou rejetée ne change plus de contenu ni de décision sous `argos_app`, seul son suivi évolue ; une décision est attribuée au compte courant (déclencheur `fiche_reglementaire_garde`, migration V16).
- Fiches validées et calendrier : tout membre de l'espace ; serveur MCP : fiches validées seulement (MCP-07).
- Fiche hors périmètre : réponse 404 `INTROUVABLE` et refus journalisé, réponse identique à celle d'une fiche inexistante, dont le refus n'est pas journalisé ; action d'un non-expert sur une fiche visible : 403 journalisé. Pour la demande d'évolution, ces refus et le refus d'une fiche avant « impact produit » (409) précèdent tout appel à une forge (REG-09) ; viennent ensuite le contrôle du propriétaire du dépôt de la demande (400 `DEMANDE_NON_ADMISE`, REG-10), puis la seule requête vers la forge, avec le jeton du serveur s'il est configuré.
- Les profils n'accordent aucun droit (PRF-05) ; le profil `expert-metier` actif désigne seulement les destinataires des rappels.

## Effets de bord observables

Les fiches validées des espaces de l'utilisateur apparaissent dans « Ma veille » quand son profil `expert-metier` est actif ([`profils-veille`](profils-veille.md), `GET /api/v1/me/veille`) et par le serveur MCP (`get_regulatory_changes`).

Textes et fiches enregistrés ; jours collectés, en échec et abandonnés, et état de la source (`GET /api/v1/reglementaire/collecte`) ; historique des corrections et décisions ; rappels `RAPPEL` (clé `REGLEMENTAIRE|fiche|date|J-n`) sur le canal `EMAIL`, sinon `DESKTOP` ; appels IA tracés dans `ia_appel`.

## Qualités mesurables

[QUESTION] Aucune cible chiffrée propre à la capacité dans les sources (durée d'une collecte réelle sur le NAS à mesurer). L'outil MCP `get_regulatory_changes` est mesuré par la campagne du 2026-12-01 (p95 = 21,4 ms, cible générale de 500 ms ; [rapport](../architecture/quality/mesure-performance-api-mcp.md)).

## Diagrammes

### DF-REG-1 — Parcours d'un texte officiel

- **Question** : quelles étapes un texte suit-il avant d'être diffusé ?
- **Type** : organigramme
- **Portée** : existant
- **Exigences** : REG-02, REG-04, REG-05

```mermaid
flowchart LR
    A["Texte publié<br/>au Journal officiel"] --> B["Rattachement aux domaines<br/>règles, puis IA si doute"]
    B --> C["Fiche préparée<br/>marquée IA"]
    C --> D{"Validée par<br/>l'expert ?"}
    D -- "non : corrigée" --> C
    D -- "rejetée" --> F["Fiche jamais diffusée"]
    D -- "oui" --> E["Fiche diffusée<br/>calendrier et rappels"]
```

Rien n'est diffusé au-delà des experts tant que la fiche n'est pas validée. Vue d'exécution : arc42 §6.6.

### DF-REG-2 — Association d'une demande d'évolution

- **Question** : dans quel ordre les contrôles et l'appel à la forge s'enchaînent-ils ?
- **Type** : diagramme de séquence
- **Portée** : implémentation de `durcir-autorisations-et-debits` et de `restreindre-rattachement-depots`
- **Exigences** : REG-08, REG-09, REG-10

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    autonumber
    participant Client
    participant Api as API & Security (ReglementaireResource)
    participant Reg as reg-intel (ExpertiseFiches)
    participant Db as PostgreSQL (RLS)
    participant Forge as scm-connector → forge
    Client->>Api: PUT /api/v1/reglementaire/fiches/{id}/demande-evolution
    Api->>Api: authentifié, limite de débit (10/min)
    Api->>Reg: associerDemande(compte, id, adresse)
    Reg->>Reg: adresse reconnue ? sinon 400 DEMANDE_INVALIDE
    Reg->>Db: lecture de la fiche sous le contexte de l'appelant
    alt fiche inexistante ou invisible
        Reg-->>Client: 404 (refus journalisé)
    else appelant non expert
        Reg-->>Client: 403 (refus journalisé)
    else fiche non validée ou avant « impact produit »
        Reg-->>Client: 409 IMPACT_PRODUIT_REQUIS
    else forge dotée d'un jeton et propriétaire du dépôt non admis
        Reg-->>Client: 400 DEMANDE_NON_ADMISE, aucune requête
    else autorisé
        Reg->>Forge: état de la demande (jeton du serveur s'il est configuré)
        alt 404 forge
            Reg-->>Client: 400 DEMANDE_INTROUVABLE
        else lu ou forge injoignable
            Reg->>Db: transaction : nouveau contrôle, mise à jour, historique
            Reg-->>Client: 200 fiche
        end
    end
```

Les contrôles de la fiche (REG-09) puis du propriétaire du dépôt de la demande (REG-10) précèdent l'appel à la forge, hors de toute transaction ouverte pendant l'appel HTTP ; la transaction finale refait les contrôles de la fiche (l'expertise ou l'état peuvent changer entre-temps).

### DF-REG-3 — Décision et suivi d'une fiche

- **Question** : quels états une fiche traverse-t-elle, de sa préparation à la livraison, et quelles demandes sont refusées ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : [EXISTANT] — `argos-server/src/main/java/io/argos/regintel/CycleVie.java` (`TRANSITIONS`, `apresValidation`), `argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java` (`valider`, `rejeter`, `transition`), contraintes `fiche_reglementaire_suivi_ck` et déclencheur `fiche_reglementaire_garde` de la migration `V16__veille_reglementaire.sql` ; `regintel/QualificationEtDatesTest`, `chain/VeilleReglementaireTest`
- **Exigences** : REG-05, REG-06, REG-08, REG-15

```mermaid
stateDiagram-v2
    state "en attente de validation" as EnAttente
    state "rejetée" as Rejetee
    state "validée" as Validee {
        state "en analyse" as EnAnalyse
        state "sans impact" as SansImpact
        state "impact produit" as ImpactProduit
        state "spécifié" as Specifie
        state "livré" as Livre
        [*] --> EnAnalyse
        EnAnalyse --> SansImpact: expert
        EnAnalyse --> ImpactProduit: expert
        ImpactProduit --> Specifie: expert, demande liée
        Specifie --> Livre: expert
    }

    [*] --> EnAttente: fiche préparée, suivi « nouveau »
    EnAttente --> EnAttente: correction historisée
    EnAttente --> Validee: validation, résumé et domaine présents
    EnAttente --> Rejetee: rejet avec motif
    Rejetee --> [*]
    SansImpact --> [*]
    Livre --> [*]
```

Deux colonnes portent l'état : `etat_validation` (en attente, validée, rejetée) et `etat_suivi` (REG-06). Le suivi reste « nouveau » tant que la fiche n'est pas validée, et la validation le fait passer « en analyse » ; une fiche rejetée garde le suivi « nouveau » et n'est jamais diffusée. Toute transition absente du diagramme est refusée et l'état ne change pas (REG-06-S2).

| Demande | Situation | Réponse |
|---|---|---|
| toute action d'expertise | fiche inexistante ou invisible de l'appelant | 404, refus journalisé |
| toute action d'expertise | fiche visible, appelant non expert de ses domaines | 403, refus journalisé |
| corriger, valider, rejeter | fiche déjà validée ou rejetée | 409 `FICHE_DECIDEE` |
| valider | fiche sans résumé | 409 `RESUME_REQUIS` |
| rejeter | motif vide ou de plus de 500 caractères | 400 `DONNEE_INVALIDE` (`motif`) |
| transition | état demandé inconnu, quelle que soit la fiche | 400 `ETAT_INCONNU` |
| transition | fiche non validée, ou état d'arrivée hors de l'ordre | 409 `TRANSITION_REFUSEE` |
| transition vers « spécifié » | aucune demande d'évolution associée | 409 `DEMANDE_EVOLUTION_REQUISE` |

La base refuse elle aussi, sous `argos_app`, de modifier le contenu ou la décision d'une fiche décidée et d'attribuer une décision à un autre compte que le compte courant.

### DF-REG-4 — État d'un jour de collecte

- **Question** : que devient un jour de publication dont la collecte échoue ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : [EXISTANT] — `argos-server/src/main/java/io/argos/regintel/CollecteReglementaire.java` (`marquerEchec`, `aAbandonner`, `abandonnerHorsFenetre`, `rejouer`), table `reg_collecte_jour` de la migration `V16__veille_reglementaire.sql` ; `regintel/CollecteReglementaireTest`
- **Exigences** : REG-01, REG-20, REG-23

```mermaid
stateDiagram-v2
    state "COLLECTE" as Collecte
    state "EN_ECHEC" as EnEchec
    state "ABANDONNE" as Abandonne

    [*] --> Collecte: archives du jour lues
    [*] --> EnEchec: source injoignable ou archive en échec
    Collecte --> Collecte: relecture, un échec ne change pas l'état
    EnEchec --> Collecte: reprise réussie
    EnEchec --> EnEchec: nouvel échec
    EnEchec --> Abandonne: cinquième échec consécutif
    EnEchec --> Abandonne: jour sorti de la fenêtre de reprise
    Abandonne --> Collecte: rejeu réussi
    Abandonne --> EnEchec: rejeu en échec
```

| Élément | Règle | Preuve |
|---|---|---|
| Relecture | chaque collecte relit les trois derniers jours, sans retélécharger les archives de `archives_lues` | `argos.reglementaire.relecture-jours` |
| Échec compté | seul un échec propre aux archives du jour incrémente `echecs` ; une source injoignable ne compte pas | `marquerEchec` |
| Abandon | au cinquième échec consécutif (`argos.reglementaire.tentatives-max`), ou quand le jour en échec précède la fenêtre de 31 jours (`argos.reglementaire.reprise-jours-max`) | `aAbandonner`, `abandonnerHorsFenetre` |
| Rejeu | réservé à l'administrateur plateforme (`POST /api/v1/reglementaire/collectes`) ; il relit toutes les archives du jour et n'abandonne jamais | `rejouer` |

Un jour abandonné n'est plus repris par la tâche quotidienne. Chaque échec place la source `JORF` à l'état `DEGRADE` (`reg_source`) ; elle revient à `NOMINAL` après une exécution sans échec ni abandon (REG-01-S2). La séquence de la collecte est la vue D-19.1 d'arc42 §6.6.

### DF-REG-5 — Modèle de domaine de la veille réglementaire

- **Question** : quels objets relient un texte officiel, sa fiche et les domaines d'un espace, et quels invariants les tiennent ?
- **Type** : UML classes (modèle conceptuel, pas un schéma de base)
- **Portée** : [EXISTANT] — `argos-server/src/main/java/io/argos/regintel/FicheAnalyse.java`, `argos-server/src/main/java/io/argos/regintel/TexteOfficiel.java`, `argos-server/src/main/java/io/argos/catalog/dictionnaire/DictionnaireMetier.java` (`Domaine`, `Regle`, `Expert`), migration `V16__veille_reglementaire.sql` ; `chain/VeilleReglementaireTest`
- **Exigences** : REG-01, REG-02, REG-04, REG-05, REG-08, REG-12, REG-16, REG-17, REG-18

```mermaid
classDiagram
    class TexteOfficiel {
        identifiant
        datePublication
        dateEffet
    }
    class FicheAnalyse {
        espaceId
        etatValidation
        etatSuivi
        resume
        dateEffet
    }
    class DomaineRattache {
        origine
        confiance
        motif
    }
    class Demande {
        adresse
        forge
        etat
    }
    class EvenementHistorique {
        action
        auteur
    }
    class Domaine {
        code
        libelle
    }
    class Regle {
        type
        valeur
    }
    class Expert {
        compteId
    }

    TexteOfficiel "1" <-- "0..*" FicheAnalyse : analyse
    FicheAnalyse "1" *-- "0..*" DomaineRattache : rattachée à
    FicheAnalyse "1" *-- "0..1" Demande : demande d'évolution
    FicheAnalyse "1" *-- "1..*" EvenementHistorique : historique
    DomaineRattache "0..*" --> "1" Domaine : domaine de l'espace
    Domaine "1" *-- "0..200" Regle : règles
    Domaine "1" o-- "0..50" Expert : experts
```

| Invariant | Où il est tenu |
|---|---|
| Un texte est enregistré une fois par identifiant officiel (REG-01) ; il n'appartient à aucun espace | `texte_officiel.identifiant` unique |
| Une fiche au plus par texte et par espace | `fiche_reglementaire_texte_espace_uk` |
| Le suivi ne quitte « nouveau » que sur une fiche validée (DF-REG-3) | `fiche_reglementaire_suivi_ck` |
| `confiance` n'est renseignée que pour une origine `IA` ; les origines sont `REGLE`, `IA`, `EXPERT` (REG-02) | `fiche_domaine_confiance_ck` |
| Un résumé absent a l'origine `AUCUN` ; une date d'effet a toujours son origine, `TEXTE` ou `EXPERT` | `fiche_reglementaire_resume_ck`, `fiche_reglementaire_date_ck` |
| Un domaine rattaché est un domaine de l'espace de la fiche | clé étrangère de `fiche_domaine` vers `domaine_metier` |
| Une règle a un type parmi `NATURE`, `MINISTERE`, `NOR`, `CODE`, `MOT_CLE` ; 200 règles et 50 experts au plus par domaine, 100 domaines au plus par espace | `DictionnaireMetier` (`REGLES_MAX`, `EXPERTS_MAX`, `DOMAINES_MAX`) |
| Un expert est membre contributeur ou administrateur de l'espace, sinon 400 `EXPERT_NON_MEMBRE` (REG-12) | `DictionnaireMetier`, fonction `argos_expert_domaine` |
| Une ligne d'historique n'est jamais modifiée ; la préparation écrit la première | table `fiche_historique` |

Les domaines, leurs règles et leurs experts appartiennent au module `catalog`, les textes et les fiches au module `regintel`. Le modèle physique est la vue D-13.5 de [`d-13-modele-physique.md`](../architecture/diagrams/d-13-modele-physique.md).

### DF-REG-6 — Composants du signalement des fiches restantes

- **Question** : quels composants portent le signalement des fiches restantes, de la base à l'écran ?
- **Type** : flowchart (composants, stéréotypes C4)
- **Portée** : [EXISTANT] — `FichesEnBase.lister`, `ReglementaireResource.listerFiches`, `argos-ui/src/api/client.ts` (`appelerApi`), `argos-ui/src/api/reglementaire.ts` (`fetchFiches`), `argos-ui/src/views/espace/FichesReglementaires.vue`
- **Exigences** : REG-21, REG-22

```mermaid
flowchart TB
    vue["«Component» argos-ui<br/>FichesReglementaires.vue"]
    client["«Component» argos-ui<br/>api/reglementaire.ts, appelerApi"]
    api["«Component» API & Security<br/>ReglementaireResource"]
    reg["«Component» reg-intel<br/>FichesEnBase"]
    db[("«database» PostgreSQL<br/>fiche_reglementaire sous RLS")]
    vue -->|"liste des fiches"| client
    client -->|"GET /fiches, limite"| api
    api -->|"lister"| reg
    reg -->|"lecture bornée"| db
    reg -.->|"indicateur de reste"| api
    api -.->|"en-tête de signalement"| client
    client -.->|"fiches restantes"| vue
```

Traits pleins : les appels ; traits pointillés : le retour de l'indicateur de reste jusqu'à la vue. L'IHM ne connaît que le contrat REST. Le client desktop embarque `argos-ui` et suit le même chemin depuis l'origine `app://argos` : il lit l'en-tête parce que le serveur l'expose à cette origine (`quarkus.http.cors.exposed-headers`).

### DF-REG-7 — Liste des fiches et signalement des fiches restantes

- **Question** : comment la liste des fiches signale-t-elle qu'il en reste, et quand refuse-t-elle ?
- **Type** : diagramme de séquence
- **Portée** : [EXISTANT] — `ReglementaireResource.listerFiches`, `FichesEnBase.lister` ; `chain/RefusVeilleReglementaireTest`, `argos-ui/tests/vues/reglementaire.spec.ts`
- **Exigences** : REG-21, REG-22

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    autonumber
    participant Ihm as argos-ui (vue des fiches)
    participant Api as API & Security (ReglementaireResource)
    participant Reg as reg-intel (FichesEnBase)
    participant Db as PostgreSQL (RLS)
    Ihm->>Api: GET des fiches, limite=200
    alt espace d'un autre utilisateur
        Api-->>Ihm: 404, refus journalisé
    else limite hors de 1 à 200
        Api-->>Ihm: 400 DONNEE_INVALIDE
    else demande admise
        Api->>Reg: lister(compte, critères)
        Reg->>Db: lecture de limite + 1 lignes sous le contexte de l'appelant
        Db-->>Reg: lignes visibles
        Reg-->>Api: fiches (limite au plus) et indicateur de reste
        alt une ligne de plus a été lue
            Api-->>Ihm: 200, tableau, en-tête Argos-Fiches-Restantes: true
            Ihm->>Ihm: affiche le message des fiches restantes
        else aucune ligne de plus
            Api-->>Ihm: 200, tableau, sans cet en-tête
            Ihm->>Ihm: n'affiche pas le message
        end
    end
```

L'appartenance à l'espace est contrôlée avant les critères et la limite. Avec 200 fiches visibles et `limite=200`, la base rend 200 lignes et la réponse n'a pas d'en-tête (REG-21-S1) ; avec 201, la dernière ligne n'est pas restituée et l'en-tête est posé (REG-21-S2). La lecture se fait sous le contexte de l'appelant : une fiche invisible n'est ni restituée ni signalée (REG-21-S6).

## Critères d'acceptation

Scénarios REG-01-S1 à REG-14-S2 de la [spec de référence](/openspec/specs/veille-reglementaire/spec.md) : REG-01 à REG-08 du changement `suivre-veille-reglementaire`, REG-09 de `durcir-autorisations-et-debits`, REG-10 de `restreindre-rattachement-depots`, REG-11 de `fiabiliser-ma-veille`, REG-12 à REG-14 de `completer-le-parametrage` ; chacun est couvert par un test (voir la traçabilité). Scénarios REG-15-S1 à REG-24-S4, et scénarios ajoutés à REG-05, REG-06, REG-07, REG-09 et REG-11, du delta de [`borner-listes-et-refus-de-la-veille-reglementaire`](/openspec/changes/archive/2026-12-27-borner-listes-et-refus-de-la-veille-reglementaire/specs/veille-reglementaire/spec.md) : chacun est couvert par un test (voir la traçabilité). Sur le poste, recette R-11 pour les écrans sans domaine ni fiche ; la recette R-13 (domaine, fiches, rappel) n’est pas jouée (`docs/project/validation/recette-poste.md`).

## Interprétations introduites par un changement

- [DÉCISION] Domaines et dictionnaire métier propres à chaque espace (GEN-0062) ; expert désigné par un administrateur parmi les membres CONTRIBUTEUR ou ADMINISTRATEUR — BE-0030 (Accepté).
- [EXISTANT] — `argos-server/src/main/java/io/argos/alerting/RappelsReglementaires.java` (`membresAvecProfil`), `argos-server/src/main/java/io/argos/regintel/FichesEnBase.java`, `chain/ParcoursReglementaireTest`. « Utilisateurs du domaine » destinataires des rappels : experts des domaines de la fiche et membres de l'espace dont le profil `expert-metier` est actif ; toute fiche validée est lisible de tous les membres de l'espace.
- [EXISTANT] — `argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java` (`exigerEnAttente`, `exigerImpactProduit` : états `IMPACT_PRODUIT`, `SPECIFIE` et `LIVRE`), `chain/DemandeEvolutionControleeTest`. Une fiche validée ou rejetée n'est plus corrigée ; une demande d'évolution ne s'associe qu'à un texte « impact produit » ou au-delà.
- [EXISTANT] — `argos-server/src/main/java/io/argos/regintel/CollecteReglementaire.java` (`argos.reglementaire.relecture-jours=3`, `reprise-jours-max=31`, `tentatives-max=5`), `regintel/CollecteReglementaireTest#archiveEnErreurPermanenteEcarteeSansBloquerLesJoursSuivants`. La première collecte porte sur les trois derniers jours (REG-23) ; un échec compte pour l'abandon du jour (REG-20) seulement s'il vient de ses archives, une source injoignable ne compte pas ; une archive en erreur permanente est écartée.
- [EXISTANT] — `argos-server/src/main/java/io/argos/regintel/EcheancesReglementaires.java` (`rattrapageJours`, `echeancesDuJour`). Le réglage `argos.reglementaire.rappels.rattrapage-jours` (3) compte le jour prévu : un rappel manqué part l'un des 2 jours suivants (REG-24). Quand plusieurs rappels d'une fiche sont dus, seul le plus proche de l'échéance part.
- [EXISTANT] — `EcheancesReglementaires` (`argos.reglementaire.legifrance.url`, adresse `/jorf/id/<identifiant>`). Le texte officiel sur Légifrance est une source du rappel ; son lien ouvre la fiche (`LiensIhm.FICHE_REGLEMENTAIRE`, REG-14).
- [EXISTANT] — `argos-server/src/main/java/io/argos/regintel/FicheAnalyse.java` (`dateMiseAJour`, `mentionSource`). Date de dernière mise à jour des données exigée par la Licence Ouverte : date de l'archive DILA qui a apporté le texte, à défaut date de sa collecte.

## Écarts constatés

- ADR-0018 nomme les MKP et les modules RH d'un éditeur ; BE-0030 (Accepté) le remplace (expert métier, domaines par espace, données ouvertes JORF).
- Le connecteur lit les seules archives JORF de la DILA, sans l'API PISTE (Q-1) ; le titre de la tâche 2.1 le précise.
- Le message du refus `IMPACT_PRODUIT_REQUIS` ne cite que « impact produit », alors qu'une fiche « spécifié » ou « livré » admet aussi une demande d'évolution (`ExpertiseFiches.exigerImpactProduit`, REG-09).
- Le contrat OpenAPI ne déclare pas tous les codes de refus, par exemple le 409 du rejet d'une fiche ou le 403 du remplacement des règles et des experts (`ReglementaireResource.rejeter`, `remplacerRegles`, `remplacerExperts`).

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | Les conditions d'usage de l'API Légifrance autorisent-elles un produit diffusé, éventuellement commercial ? | répondue le 2026-11-17 : source principale : jeux de données LEGI et JORF de la DILA, publiés sur data.gouv.fr sous Licence Ouverte / Open Licence (réutilisation gratuite, commerciale comprise, avec mention de la source : https://www.data.gouv.fr/datasets/legi-codes-lois-et-reglements-consolides) ; l'API PISTE de Légifrance n'est pas utilisée tant que ses conditions d'usage ne sont pas vérifiées [DÉCISION] | porteur du projet |
| Q-2 | À quelles échéances envoyer les rappels avant une entrée en vigueur ? | répondue le 2026-11-17 : J-90, J-30 et J-7 avant l'entrée en vigueur, paramétrables [DÉCISION] | Product Owner |
| Q-3 | Quel outil de suivi externe relier (Jira, GitHub, GitLab) ? | répondue le 2026-11-17 : GitHub et GitLab, par les adapters `scm` existants ; pas de Jira [DÉCISION] | porteur du projet |
| Q-4 | Faut-il fournir des dictionnaires métier types à la création d'un espace ? | répondue le 2026-11-17 : non pour l'instant : chaque espace construit son dictionnaire [DÉCISION] | Product Owner |
| Q-5 | La liste des fiches, coupée à 200 sans total ni page, doit-elle être paginée, signaler qu'il en reste, ou rester telle quelle ? (Q-1 de la proposition `borner-listes-et-refus-de-la-veille-reglementaire`) | répondue le 2026-12-24 : la limite de 200 est gardée et la réponse signale, par un ajout compatible avec les clients installés, que d'autres fiches existent (REG-21, REG-22) [DÉCISION] | porteur du projet |
| Q-6 | Une demande d'évolution s'associe-t-elle aussi à une fiche « spécifié » ou « livré » ? (Q-2 de la même proposition) | répondue le 2026-12-24 : oui (REG-09) [DÉCISION] | porteur du projet |
| Q-7 | REG-04-S1 reprend-il la mention exacte `produit par l'IA` ? (Q-3 de la même proposition) | répondue le 2026-12-24 : oui [DÉCISION] | porteur du projet |
| Q-8 | Le refus `DOMAINE_REQUIS`, que l'API ne peut pas atteindre, appelle-t-il une exigence ? (Q-4 de la même proposition) | répondue le 2026-12-24 : non, il reste une garde interne de `ExpertiseFiches.valider` [DÉCISION] | porteur du projet |
| Q-9 | Les bornes du dictionnaire, des rappels et de l'abandon d'un jour sont-elles validées à leur valeur, et faut-il inscrire la relecture et le rattrapage ? (Q-5 de la même proposition) | répondue le 2026-12-24 : oui aux deux (REG-16 à REG-20, REG-23, REG-24) [DÉCISION] | porteur du projet |
| Q-10 | Quel nom porte l'en-tête de signalement ? (Q-6 de la même proposition) | répondue le 2026-12-25 : `Argos-Fiches-Restantes` [DÉCISION] | porteur du projet |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| REG-01 | REG-01-S1, REG-01-S2 | DC-1 | 1.1, 2.1 | `regintel/CollecteReglementaireTest` (`reg01S1RejeuSansDoublon`, `reg01S2SourceIndisponiblePuisRepriseDuJourManque`, `archiveEnErreurPermanenteEcarteeSansBloquerLesJoursSuivants`), `ingestion/legi/LecteurJorfTest`, `chain/VeilleReglementaireTest#rejeuDUnJourPrepareLesFichesManquantes` |
| REG-02 | REG-02-S1, REG-02-S2 | DC-1 | 2.2, 2.3 | `regintel/QualificationEtDatesTest#reg02S1CodeSuiviModifieRattacheAuDomaineCarriere`, `chain/VeilleReglementaireTest#reg02S1Reg02S2Reg04S1QualificationPuisFichesPrepareesParLIa` |
| REG-03 | REG-03-S1, REG-03-S2 | DC-1 | 2.4 | `regintel/QualificationEtDatesTest#reg03S1DateExtraiteDistincteDeLaPublication`, `regintel/QualificationEtDatesTest#reg03S2DateAbsente` ; `regintel/CollecteReglementaireTest` |
| REG-04 | REG-04-S1 | DC-1 | 3.1 | `chain/VeilleReglementaireTest#reg02S1Reg02S2Reg04S1QualificationPuisFichesPrepareesParLIa` |
| REG-05 | REG-05-S1 à REG-05-S5 | DC-1, DC-2 ; DF-REG-3 | 3.2 | `chain/VeilleReglementaireTest#reg05S1Reg05S2CorrectionValidationHistoriqueEtVisibilite`, `rlsSousArgosApp`, `correctionDesDomainesRetireAussiUnDomaineDontLExpertNEstPasExpert` ; `mcp/ReglementaireMcpTest#fichesEnAttenteNEvincentPasLesFichesValidees` ; `chain/RefusVeilleReglementaireTest` (`reg05S3MembreDUnAutreEspace`, `reg05S4FicheDejaDecidee`, `reg05S5MembreNonExpertEtFicheEnAttente`) |
| REG-06 | REG-06-S1 à REG-06-S6 | DC-2 ; DF-REG-3 | 3.3 | `regintel/QualificationEtDatesTest#reg06S1TransitionValide`, `regintel/QualificationEtDatesTest#reg06S2TransitionInvalide` ; `chain/VeilleReglementaireTest#reg06Reg08S1CycleDeVieEtDemandeDEvolution` ; `chain/RefusVeilleReglementaireTest` (`reg06S3FicheNonValidee`, `reg06S4EtatDemandeInconnu`, `reg06S5MembreNonExpert`, `reg06S6MembreDUnAutreEspace`) |
| REG-07 | REG-07-S1, REG-07-S2 | DC-1 | 3.4 | `chain/VeilleReglementaireTest#reg07S1RappelAvantEcheanceEtCalendrier`, `chain/BornesVeilleReglementaireTest#reg07S2JoursDeRappelParDefaut` |
| REG-08 | REG-08-S1 | DC-2 | 3.4 | `chain/VeilleReglementaireTest#reg06Reg08S1CycleDeVieEtDemandeDEvolution`, `scm/DemandesEvolutionTest` |
| REG-09 | REG-09-S1 à REG-09-S5 | `durcir-autorisations-et-debits` D1, D5 ; DF-REG-2 | 1.1, 1.2, 5.1 | `chain/DemandeEvolutionControleeTest` (serveur de forge simulé qui compte les requêtes) ; `api/comptes/MatriceRolesTest` ; `chain/VeilleReglementaireTest#reg06Reg08S1CycleDeVieEtDemandeDEvolution` |
| REG-10 | REG-10-S1 à REG-10-S4 | `restreindre-rattachement-depots` D5, DC-2 | 2.1, 2.5 | `chain/ProprietairesAdmisTest` (`reg10S1…`, `reg10S2…`, `reg10S4…`, serveur de forge simulé qui compte les requêtes) ; S3 (forge sans jeton) : `chain/DemandeEvolutionControleeTest#reg09S4ExpertAutorise`, sous la configuration de test sans jeton ; `scm/ProprietairesAdmisTest` (`forgeSansJetonExemptee`) |
| REG-11 | REG-11-S1 à REG-11-S7 | `fiabiliser-ma-veille` D2 | 4.1, 4.2 | `chain/VeilleReglementaireTest` (`reg11S1EtS3CalendrierAuDelaDe200Fiches`, `reg11S2PremierePageParDefaut`, `reg11S4ParametreDePageInvalide`) ; `chain/RefusVeilleReglementaireTest` (`reg11S5TailleDePageALaBorne`, `reg11S6TailleDePageAuDelaDeLaBorne`, `reg11S7EspaceDUnAutreUtilisateur`) |
| REG-12 | REG-12-S1 à REG-12-S4 | `completer-le-parametrage`, conception « IHM » | 3.1, 3.2 | `argos-ui/tests/vues/reglementaire.spec.ts`, `argos-ui/tests/reglementaire.test.mjs`, E2E `e2e/tests/reglementaire.spec.ts` |
| REG-14 | REG-14-S1, REG-14-S2 | `completer-le-parametrage`, conception « Liens des rappels » | 4.4 | `alerting/LiensIhmTest`, `chain/VeilleReglementaireTest`, `argos-ui/tests/liens-alertes.test.mjs`, `argos-ui/tests/vues/alertes.spec.ts` |
| REG-13 | REG-13-S1 à REG-13-S5 | `completer-le-parametrage`, conception « IHM » | 3.1, 3.3 | `argos-ui/tests/vues/reglementaire.spec.ts`, `argos-ui/tests/reglementaire.test.mjs`, E2E `e2e/tests/reglementaire.spec.ts` |
| REG-15 | REG-15-S1 à REG-15-S3 | `borner-listes-et-refus-de-la-veille-reglementaire` D2 ; DF-REG-3 | 1.11, 1.12 | `chain/RefusVeilleReglementaireTest` (`reg15S1EtS2SpecifieExigeUneDemande`, `reg15S3MembreDUnAutreEspace`), `regintel/QualificationEtDatesTest#reg06S2TransitionInvalide` |
| REG-16 | REG-16-S1 à REG-16-S5 | `borner-listes-et-refus-de-la-veille-reglementaire` D2 ; DF-REG-5 | 2.1, 2.2 | `chain/BornesVeilleReglementaireTest` (`reg16S1CentiemeDomaine`, `reg16S2CentUniemeDomaine`, `reg16S3LibelleModifieALaBorne`, `reg16S4MembreNonAdministrateur`, `reg16S5AdministrateurDUnAutreEspace`) |
| REG-17 | REG-17-S1 à REG-17-S3 | `borner-listes-et-refus-de-la-veille-reglementaire` D2 ; DF-REG-5 | 2.3 | `chain/BornesVeilleReglementaireTest` (`reg17S1DeuxCentsRegles`, `reg17S2DeuxCentUneRegles`, `reg17S3AdministrateurDUnAutreEspace`), `catalog/dictionnaire/ValidationReglesTest#listeAbsenteOuAuDelaDuMaximumRefusee` |
| REG-18 | REG-18-S1 à REG-18-S3 | `borner-listes-et-refus-de-la-veille-reglementaire` D2 ; DF-REG-5 | 2.4 | `chain/BornesVeilleReglementaireTest` (`reg18S1CinquanteExperts`, `reg18S2CinquanteEtUnComptes`, `reg18S3AdministrateurDUnAutreEspace`) |
| REG-19 | REG-19-S1 à REG-19-S7 | `borner-listes-et-refus-de-la-veille-reglementaire` D2 | 2.5, 2.6 | `chain/BornesVeilleReglementaireTest` (`reg19S1DixValeursAuxBornes`, `reg19S2OnzeValeurs`, `reg19S3ValeurDe366Jours`, `reg19S4ValeurNegative`, `reg19S5ListeVide`, `reg19S6MembreNonAdministrateur`, `reg19S7AdministrateurDUnAutreEspace`) |
| REG-20 | REG-20-S1 à REG-20-S6 | DF-REG-4 | 2.7 à 2.9 | `regintel/CollecteReglementaireTest` (`reg20S1QuatriemeEchecJourRepris`, `reg20S2CinquiemeEchecJourAbandonne`, `reg20S3JourEnEchecALaLimiteDeLaFenetre`, `reg20S4JourEnEchecSortiDeLaFenetre`, `reg20S5RejeuDUnJourAbandonne`, `reg20S6RejeuParUnAutreUtilisateur`, `jourEnEchecHorsDeLaFenetreDeRepriseAbandonne`) |
| REG-21 | REG-21-S1 à REG-21-S7 | `borner-listes-et-refus-de-la-veille-reglementaire` D1, D4 ; DF-REG-6, DF-REG-7 | 3.1 à 3.4 | `chain/RefusVeilleReglementaireTest` (`reg21S1DeuxCentsFichesSansSignalement`, `reg21S2DeuxCentUneFichesSignalees`, `reg21S3LimiteParDefaut`, `reg21S4LimiteHorsBornes`, `reg21S5CriteresPrisEnCompte`, `reg21S6FichesInvisiblesNonSignalees`, `reg21S7EspaceDUnAutreUtilisateur` ; exposition à l'origine du desktop : `reg21EnTeteExposeALOrigineDuDesktop`) ; contrat : `api/ContratClientIhmTest` |
| REG-22 | REG-22-S1 à REG-22-S3 | `borner-listes-et-refus-de-la-veille-reglementaire` D5 ; DF-REG-6, DF-REG-7 | 3.5 à 3.8 | `argos-ui/tests/vues/reglementaire.spec.ts` (cas « REG-22-S1 », « REG-22-S2 », « REG-22-S3 ») |
| REG-23 | REG-23-S1 à REG-23-S3 | DF-REG-4 | 2.11, 2.12 | `regintel/CollecteReglementaireTest` (`reg23S1ArchiveTardiveDuTroisiemeJour`, `reg23S2ArchiveTardiveDUnJourSortiDeLaRelecture`, `reg23S3ArchiveDejaLueNonTelechargee`) |
| REG-24 | REG-24-S1 à REG-24-S4 | `borner-listes-et-refus-de-la-veille-reglementaire`, « Contexte technique » | 2.13, 2.14 | `chain/BornesVeilleReglementaireTest` (`reg24S1RappelRattrapeLeLendemain`, `reg24S2DernierJourDuRattrapage`, `reg24S3RattrapageDepasse`, `reg24S4RappelDejaEnvoye`) |

Parcours de bout en bout (tâche 5.2) : `chain/ParcoursReglementaireTest`. Code : `argos-server/src/main/java/io/argos/regintel/`, `ingestion/legi/`, `catalog/dictionnaire/`, `api/reglementaire/` ; migration `V16__veille_reglementaire.sql`.
