# Conception : borner les listes et écrire les refus de la veille réglementaire

**Niveau de conception** : complète — REG-21 et REG-22 modifient une route de l'API (`GET /api/v1/reglementaire/fiches`) et une vue de l'IHM, soit deux parties de la carte. Les autres exigences du delta inscrivent dans la spec `veille-reglementaire` des comportements que le code applique déjà : ce document porte leurs preuves `chemin:ligne` et la stratégie de vérification.

## Contexte technique

Tous les faits ci-dessous sont [EXISTANT], lus dans le worktree le 2026-12-24. Aucun test n'a été exécuté pour ce changement. La motivation est dans `proposal.md` ; la cible de REG-21 et REG-22 est décrite à partir de « Vues du changement ».

| Sujet | Comportement du code | Preuve |
|---|---|---|
| Liste des fiches | paramètre `limite`, 50 par défaut ; hors de 1 à 200 : 400 `DONNEE_INVALIDE` ; réponse : tableau de fiches, sans `total` ; tri par date de publication décroissante puis référence du texte | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:236-251` ; `argos-server/src/main/java/io/argos/regintel/FichesEnBase.java:42`, `205-211` |
| Liste des fiches dans l'IHM | une seule lecture avec `limite=200` ; l'annonce « Les 200 fiches les plus récentes sont affichées » s'affiche dès que 200 fiches sont reçues ; `appelerApi` ne rend que le corps de la réponse | `argos-ui/src/api/reglementaire.ts:11` et `235-238` ; `argos-ui/src/views/espace/FichesReglementaires.vue:101-103` ; `argos-ui/src/api/client.ts:119-142` |
| En-têtes de réponse | des ressources posent déjà un en-tête sur une réponse (`Retry-After`, en-têtes de cache) ; la configuration CORS autorise l'origine `app://argos` du desktop sans exposer d'en-tête de réponse | `argos-server/src/main/java/io/argos/api/GestionErreurs.java:92` ; `argos-server/src/main/java/io/argos/api/EnTetesCache.java` ; `argos-server/src/main/resources/application.properties:608-613` |
| Calendrier | page lue par `DemandePage` ; taille ramenée entre 1 et 200, page négative ramenée à 0 ; `espace` d'un autre utilisateur : 404 avant toute lecture ; total compté par la base | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:347-360` ; `argos-server/src/main/java/io/argos/commun/Pagination.java:20-27` ; `argos-server/src/main/java/io/argos/regintel/FichesEnBase.java:95-108` |
| Action d'expertise, visibilité | la fiche est lue sous le contexte de l'appelant dans l'espace de la fiche ; fiche invisible : refus `NON_MEMBRE` (404 journalisé) ; visible d'un non-expert : `ROLE_INSUFFISANT` (403 journalisé) | `argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:237-263` |
| Fiche en attente et non-expert | la base ne restitue une fiche non validée qu'aux experts d'un de ses domaines : un membre non expert reçoit 404 | `argos-server/src/main/resources/db/migration/V16__veille_reglementaire.sql:201-206`, `282-283` |
| Lecture d'une fiche d'un autre espace | fiche existante mais invisible : refus hors périmètre (404 journalisé) ; identifiant inconnu : 404 | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:260-264` |
| Fiche décidée | corriger, valider et rejeter exigent l'état « en attente de validation », sinon 409 `FICHE_DECIDEE` ; le contrôle suit la validation de la saisie (résumé, motif) | `argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:80-94`, `135-137`, `154-160`, `355-359` |
| Transition | état demandé inconnu : 400 `ETAT_INCONNU`, avant tout accès à la fiche ; fiche non validée : 409 `TRANSITION_REFUSEE` ; hors de l'ordre : 409 `TRANSITION_REFUSEE` ; vers « spécifié » sans demande liée : 409 `DEMANDE_EVOLUTION_REQUISE` ; l'historique n'est écrit qu'après la mise à jour | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:312-322` ; `argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:168-179` ; `argos-server/src/main/java/io/argos/regintel/CycleVie.java:23-51` |
| Domaines d'un espace | le rôle d'administrateur de l'espace est contrôlé d'abord (403, ou 404 pour un non-membre) ; création refusée quand l'espace compte 100 domaines et que le code est nouveau : 400 `DONNEE_INVALIDE`, attribut `code` ; le libellé d'un code existant reste enregistrable | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:168-172` ; `argos-server/src/main/java/io/argos/catalog/dictionnaire/DictionnaireMetier.java:53`, `120-138` |
| Règles d'un domaine | liste absente ou de plus de 200 règles : 400 `DONNEE_INVALIDE`, attribut `regles`, avant toute écriture ; la borne compte les règles reçues, doublons compris | `argos-server/src/main/java/io/argos/catalog/dictionnaire/DictionnaireMetier.java:48`, `154-169`, `244-247` |
| Experts d'un domaine | liste absente ou de plus de 50 comptes : 400 `DONNEE_INVALIDE`, attribut `comptes`, avant toute écriture | `argos-server/src/main/java/io/argos/catalog/dictionnaire/DictionnaireMetier.java:54`, `175-179` |
| Jours de rappel | défaut `argos.reglementaire.rappels-jours=90,30,7` tant que l'espace n'a rien réglé ; saisie de 1 à 10 valeurs, chacune entre 0 et 365, sinon 400 `DONNEE_INVALIDE`, attribut `rappelsJours` ; valeurs dédoublonnées et triées de la plus grande à la plus petite ; écriture réservée à l'administrateur de l'espace | `argos-server/src/main/java/io/argos/regintel/EcheancesReglementaires.java:42-44`, `91-95`, `168-181` ; `argos-server/src/main/resources/application.properties:598` ; `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:211-226` |
| Abandon au cinquième échec | un échec propre aux archives du jour incrémente `echecs` ; l'échec qui porte le compte à `argos.reglementaire.tentatives-max` (5) abandonne le jour et la collecte continue ; avant, le jour reste en échec et la collecte s'arrête sur lui ; un rejeu n'abandonne jamais | `argos-server/src/main/java/io/argos/regintel/CollecteReglementaire.java:230-232`, `249-258`, `407-418` ; `argos-server/src/main/resources/application.properties:595` |
| Fenêtre de reprise | la borne vaut le jour courant moins 30 jours (`reprise-jours-max` = 31, jour courant compris) ; un jour en échec strictement antérieur à la borne est abandonné en début de collecte | `argos-server/src/main/java/io/argos/regintel/CollecteReglementaire.java:131-133`, `343-354` ; `argos-server/src/main/resources/application.properties:594` |
| Rejeu | réservé à l'administrateur plateforme (403 sinon) | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:382-393` |
| Relecture | chaque collecte parcourt les `relecture-jours` (3) derniers jours, jour courant compris, précédés des jours manqués ; seules les archives absentes de `archives_lues` sont téléchargées, sauf rejeu | `argos-server/src/main/java/io/argos/regintel/CollecteReglementaire.java:38-43`, `238` et `319-320` ; `argos-server/src/main/resources/application.properties:593` ; test `regintel/CollecteReglementaireTest#archivePublieeApresLePassageDeLaCollecteLueAuPassageSuivant` |
| Rattrapage d'un rappel | un rappel J-n est dû quand le nombre de jours restants est inférieur ou égal à n et strictement supérieur à n − 3 (`rattrapage-jours` = 3) : le jour prévu et les 2 jours suivants ; parmi les rappels dus, le plus proche de l'échéance part seul ; la clé d'idempotence empêche un second message | `argos-server/src/main/java/io/argos/regintel/EcheancesReglementaires.java:128-155` ; `argos-server/src/main/resources/application.properties:599` ; `argos-server/src/test/java/io/argos/chain/VeilleReglementaireTest.java:541-549` |
| Demande d'évolution, état requis | association admise sur une fiche validée « impact produit », « spécifié » ou « livré », sinon 409 `IMPACT_PRODUIT_REQUIS`, contrôlé avant l'appel à la forge puis dans la transaction d'écriture ; la demande déjà associée est remplacée et l'association historisée avec l'adresse d'avant | `argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:208-217`, `248-252` et `347-353` |
| Mention de l'IA | `produit par l'IA`, portée par la fiche tant que son résumé vient du modèle | `argos-server/src/main/java/io/argos/aigateway/ReponseIa.java:19` ; `argos-server/src/main/java/io/argos/regintel/ConstructionFiches.java:135` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| REG-01 | D3 | DF-REG-4 de la fiche (existant) |
| REG-04 | Contexte technique (mention de l'IA) | aucun |
| REG-05 | Contexte technique (visibilité, fiche décidée) | DF-REG-3 de la fiche (existant) |
| REG-06 | Contexte technique (transition) | DF-REG-3 de la fiche (existant) |
| REG-07 | Contexte technique (jours de rappel) | aucun |
| REG-09 | Contexte technique (demande d'évolution, état requis) ; D2 | DF-REG-2 de la fiche (existant) |
| REG-11 | Contexte technique (calendrier) | aucun |
| REG-15 | Contexte technique (transition) ; D2 | DF-REG-3 de la fiche (existant) |
| REG-16, REG-17, REG-18 | Contexte technique (domaines, règles, experts) ; D2 | DF-REG-5 de la fiche (existant) |
| REG-19 | Contexte technique (jours de rappel) | aucun |
| REG-20 | Contexte technique (abandon, fenêtre, rejeu) | DF-REG-4 de la fiche (existant) |
| REG-21 | Composants impactés ; Traitements et interactions ; Contrats d'interface ; D1, D4 | DC-1, DC-2 |
| REG-22 | Composants impactés ; Traitements et interactions ; D5 | DC-1, DC-2 |
| REG-23 | Contexte technique (relecture) | DF-REG-4 de la fiche (existant) |
| REG-24 | Contexte technique (rattrapage d'un rappel) | aucun |

## Vues du changement

Seules REG-21 et REG-22 changent un comportement exécutable. Pour les autres exigences, les vues en vigueur de la [fiche](/docs/specifications/veille-reglementaire.md) (DF-REG-2 à DF-REG-5) couvrent déjà le comportement, et en dessiner une seconde version serait une copie concurrente.

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Composants | flowchart (composants, stéréotypes C4) | DC-1, « Composants impactés » | quels composants portent le signalement des fiches restantes ? | IHM, Surfaces, Veilles spécialisées, Données | REG-21, REG-22 | fiche, vue nouvelle DF-REG-6 (tâche 4.5) |
| Séquence nominale et refus | sequenceDiagram (UML) | DC-2, « Traitements et interactions » | comment la liste des fiches signale-t-elle qu'il en reste, et quand refuse-t-elle ? | IHM, Surfaces, Veilles spécialisées, Données | REG-21, REG-22 | fiche, vue nouvelle DF-REG-7 (tâche 4.5) |
| Activité ou décision | flowchart (activité) | Non applicable | — | — | — | une seule comparaison (une ligne de plus que `limite` a-t-elle été lue ?), déjà portée par l'`alt` de DC-2 |
| Domaine | classDiagram (UML) | Non applicable | — | — | — | aucun port ni record de `FichesReglementaires` ne change ; le résultat de `FichesEnBase.lister` gagne un indicateur booléen, sans relation ni invariant à montrer |
| États | stateDiagram-v2 (UML) | Non applicable | — | — | — | aucun état ni transition n'est ajouté ; DF-REG-3 et DF-REG-4 couvrent REG-09, REG-20 et REG-23 |
| Persistance | erDiagram (entité-relation) | Non applicable | — | — | — | ni table, ni colonne, ni contrainte ne change |
| Paquets | flowchart (paquets) | Non applicable | — | — | — | aucune dépendance entre modules ne change : `api` lit déjà `regintel` (ALLOWED de `ModuleBoundariesTest` inchangé) |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable | — | — | — | ni acteur, ni écran, ni route, ni outil MCP nouveau : la route et la vue existent |
| Déploiement | flowchart (déploiement, stéréotypes C4) | Non applicable | — | — | — | ni conteneur, ni réseau, ni volume, ni port ne change ; seule une propriété CORS du serveur s'ajoute |
| Contexte externe | flowchart (contexte, stéréotypes C4) | Non applicable | — | — | — | aucun système externe nouveau |

## Objectifs et non-objectifs

**Objectifs :**
- signaler les fiches restantes sans changer le corps de la réponse ni le paramètre `limite` (REG-21), et l'annoncer dans l'IHM (REG-22) ;
- écrire les bornes et les refus tels que le code les applique, avec leur preuve ;
- donner à chaque scénario nouveau un test qui le nomme.

**Non-objectifs :**
- paginer la liste des fiches au format commun, ou en changer le tri ;
- modifier l'outil MCP `get_regulatory_changes` ;
- modifier REG-13 ou REG-14 ; scinder REG-02, REG-07, REG-12 ou REG-13 ;
- écrire une exigence pour le refus `DOMAINE_REQUIS`.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `API & Security` (`ReglementaireResource`) | pose l'en-tête `Argos-Fiches-Restantes: true` sur la réponse 200 quand `FichesEnBase` annonce un reste ; déclare l'en-tête dans le contrat | changer le corps (tableau), le paramètre `limite` ou les codes de refus | [PROPOSITION] |
| `reg-intel` (`FichesEnBase`) | lit une ligne de plus que `limite` sous le contexte de l'appelant, rend au plus `limite` fiches et dit si une ligne de plus existe | compter toutes les fiches ; lire hors RLS | [PROPOSITION] |
| `argos-ui` (`api/client.ts`, `api/reglementaire.ts`) | rend à la vue les fiches et l'indicateur lu dans l'en-tête | déduire le reste du nombre de fiches reçues | [PROPOSITION] |
| `argos-ui` (`FichesReglementaires.vue`) | affiche l'annonce quand l'indicateur est vrai | l'afficher sur le seul compte de 200 fiches | [PROPOSITION] |
| Configuration du serveur (CORS) | expose l'en-tête aux origines autorisées, dont `app://argos` | élargir les origines ou les méthodes | [PROPOSITION] |
| `catalog`, reste de `reg-intel` | décrits, non modifiés | — | [EXISTANT] |

### DC-1 — Composants du signalement des fiches restantes

Type : flowchart (composants, stéréotypes C4) · Portée : existant (trait plein) et cible (trait pointillé) · Exigences : REG-21, REG-22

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

La chaîne d'appel existe (traits pleins) ; le changement ajoute le retour de l'indicateur, de la base jusqu'à la vue (traits pointillés). Aucune dépendance nouvelle : `api` dépend déjà de `regintel`, et l'IHM ne connaît que le contrat REST. Le client desktop embarque `argos-ui` : il suit le même chemin, depuis l'origine `app://argos`.

## Modèle de domaine et invariants

Non applicable — le modèle ne change pas ; voir DF-REG-5 de la fiche. Invariant ajouté par REG-21 : l'indicateur de reste est calculé sur les seules fiches visibles de l'appelant qui répondent aux critères.

## Traitements et interactions

### DC-2 — Liste des fiches et signalement des fiches restantes

Type : sequenceDiagram (UML) · Portée : cible · Exigences : REG-21, REG-22

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    autonumber
    participant Ihm as argos-ui (FichesReglementaires.vue)
    participant Api as API & Security (ReglementaireResource)
    participant Reg as reg-intel (FichesEnBase)
    participant Db as PostgreSQL (RLS)
    Ihm->>Api: GET /api/v1/reglementaire/fiches?limite=200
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

Les deux refus existent et gardent leur ordre : appartenance à l'espace demandé, puis critères, puis `limite`. La cible ajoute la ligne lue en plus et les deux branches de la réponse 200. Avec 200 fiches visibles et `limite=200`, la base rend 200 lignes : aucun en-tête (REG-21-S1). Avec 201, elle en rend 201 : la dernière n'est pas restituée et l'en-tête est posé (REG-21-S2).

Les autres traitements du delta sont inchangés : voir DF-REG-2 et DF-REG-3 de la fiche.

## Règles de décision

Non applicable.

## Acteurs et cas d'utilisation

Non applicable — aucun acteur, écran, route ni outil nouveau.

## États et transitions

Non applicable — voir DF-REG-3 (fiche) et DF-REG-4 (jour de collecte) ; aucun état ni transition n'est ajouté ou retiré.

## Contrats d'interface

`GET /api/v1/reglementaire/fiches`, réponse 200 : en-tête `Argos-Fiches-Restantes`, de valeur `true`, présent seulement quand d'autres fiches visibles répondent aux critères ; déclaré dans le contrat par l'annotation d'en-tête de la réponse (MicroProfile OpenAPI), puis `argos-ui/src/api/openapi.json` régénéré. Corps (tableau de fiches), paramètres (`espace`, `domaine`, `etat`, `limite`) et réponses 400 et 404 inchangés. Un client qui ignore l'en-tête reçoit la même réponse qu'à ce jour.

Les autres routes décrites existent dans le contrat. Il ne documente pas tous les codes de refus écrits ici (par exemple le 409 du rejet et le 403 des écritures du dictionnaire autres que la création d'un domaine) : `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:296-303` ne déclare aucune réponse d'erreur. Cet écart de documentation de l'API n'est pas traité ici.

MCP : aucun changement ; l'outil `get_regulatory_changes` reste hors de REG-21.

## Persistance et intégrité

Non applicable — aucune table, colonne ni contrainte ne change.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Le signalement de REG-21 est calculé par la lecture qui rend les fiches, sous le contexte de l'appelant : une fiche en attente invisible d'un non-expert, ou une fiche d'un autre espace, n'est ni restituée ni signalée (REG-21-S6, REG-21-S7). L'en-tête ne porte qu'un booléen, sans nombre de fiches. L'exposition CORS ne concerne que cet en-tête, pour les origines déjà autorisées.

Pour le reste, aucun changement. Les scénarios REG-05-S3, REG-06-S6, REG-11-S7, REG-15-S3, REG-16-S5, REG-17-S3, REG-18-S3 et REG-19-S7 fixent l'ordre existant : l'appelant d'un autre espace reçoit 404 avant tout contrôle d'état ou de borne, de sorte qu'un refus 400 ou 409 ne révèle pas l'existence d'une fiche ni d'un domaine. Une exception connue : un état de transition inconnu donne 400 avant l'accès à la fiche (`ReglementaireResource.java:314-320`), quel que soit l'identifiant ; la réponse ne dépend donc pas de l'existence de la fiche.

## Gestion des erreurs et reprise

Non applicable — REG-20 décrit la reprise existante (DF-REG-4).

## Observabilité

Non applicable — les refus `NON_MEMBRE` et `ROLE_INSUFFISANT` sont déjà journalisés dans `refus_acces`.

## Performance et stratégie de mesure

La liste des fiches lit au plus 201 lignes par appel, une de plus qu'à ce jour, sans requête de comptage : aucun budget ne change (PERF-03 ne s'applique pas à cette liste, exceptée par le point 5 d'ARCH-0059). Aucune mesure prévue.

## Compatibilité, migration et retour arrière

- **Clients installés** : un poste desktop déjà installé embarque une IHM qui ignore l'en-tête ; il reçoit le même tableau et garde son annonce à 200 fiches reçues. Aucune rupture.
- **IHM livrée face à un serveur antérieur** (desktop mis à jour avant le serveur) : l'en-tête est absent, l'annonce ne s'affiche pas, même au-delà de 200 fiches. Le serveur et l'IHM web se livrent ensemble ; pour le desktop, l'ordre de mise à jour (serveur avant postes) est à écrire dans le guide de l'utilisateur (tâche 4.4).
- **Migration** : aucune.
- **Retour arrière** : retirer l'en-tête et la lecture de la ligne de plus ; l'IHM livrée n'affiche alors plus l'annonce. Avant archivage, retirer REG-21 et REG-22 du delta.

## Déploiement et systèmes externes

Non applicable.

## Recherche dans l'existant

Cherché le 2026-12-24, dans le worktree (Quarkus 3.40.2.1, `argos-server/pom.xml`) :

| Besoin | Cherché | Trouvé |
|---|---|---|
| poser un en-tête sur une réponse JAX-RS | ressources de `argos-server/src/main/java/io/argos/api/` | `GestionErreurs.java:92` (`Retry-After`) et `EnTetesCache.java` posent déjà des en-têtes : même moyen, aucune dépendance nouvelle |
| savoir qu'il reste des lignes sans les compter | `commun.Pagination`, `commun.Page`, `FichesEnBase` | `Page` porte un `total` compté par la base, hors sujet ici ; `FichesEnBase.lister` borne déjà la lecture par `LIMIT` : lire `limite + 1` lignes suffit |
| lire un en-tête de réponse dans l'IHM | `argos-ui/src/api/client.ts` | `appelerApi` ne rend que le corps ; aucun appel de l'IHM ne lit d'en-tête : une option de `appelerApi` est à ajouter (D5) |
| exposer un en-tête à l'origine du desktop | configuration CORS de Quarkus | propriété `quarkus.http.cors.exposed-headers` (guide CORS de Quarkus 3.40), absente de `application.properties` à ce jour |
| déclarer un en-tête de réponse dans le contrat | annotations MicroProfile OpenAPI déjà employées par les ressources | l'annotation d'en-tête d'une `@APIResponse` existe dans la spécification ; aucune ressource d'ARGOS ne l'emploie encore |

Pour les tests, le socle fournit déjà ce qu'il faut : `argos-server/src/test/java/io/argos/testsupport/ReglementaireFixtures.java` (archives JORF simulées, textes et fiches posés en base), `argos-server/src/test/java/io/argos/testsupport/StubServer.java` (archive en échec), `argos-server/src/test/java/io/argos/testsupport/Api.java` (appels sous un compte réel) et, côté IHM, `argos-ui/tests/vues/reglementaire.spec.ts`.

## Décisions, alternatives et compromis

### D1 — Les fiches restantes sont signalées par un en-tête de réponse

- **Statut** : [DÉCISION] pour le principe (porteur du projet, 2026-12-24 : limite de 200 gardée, signalement par un ajout compatible avec les clients installés) ; [PROPOSITION] pour le mécanisme et le nom de l'en-tête (Q-6 de la proposition).
- **Choix** : la réponse 200 de `GET /api/v1/reglementaire/fiches` porte l'en-tête `Argos-Fiches-Restantes: true` quand d'autres fiches visibles répondent aux critères ; l'en-tête est absent sinon. Le corps reste un tableau.
- **Justification** (REG-21) : un client installé lit le corps comme un tableau ; un en-tête qu'il ne connaît pas est ignoré. ARCH-0059 (Accepté) est respecté : son point 5 garde `limite` pour les fiches réglementaires, son point 2 ne fixe les champs que des réponses paginées, et aucun point n'interdit un en-tête.
- **Alternatives écartées** : envelopper le tableau dans un objet (`fiches`, `reste`) — le corps change de forme, ce qui casse l'IHM des postes desktop déjà installés et revient sur le point 5 d'ARCH-0059 ; l'en-tête standard `Link` avec `rel="next"` — il désigne l'adresse d'une suite, or la route n'a ni page ni curseur, seulement `limite` ; laisser l'IHM demander une fiche de plus que ce qu'elle affiche — la borne de 200 devrait monter à 201, contre la décision.
- **Compromis** : une information de la réponse vit hors du corps ; le desktop ne la lit que si le serveur l'expose à son origine (propriété CORS), et le nom de l'en-tête, absent des sources, reste à confirmer.
- **ADR** : non : ajout local à une route, sans décision transverse ; ARCH-0059 est appliqué tel quel.

### D2 — Des exigences ajoutées plutôt que REG-06 et REG-12 réécrites ; REG-09 suit le code

- **Statut** : [DÉCISION] pour les valeurs des bornes et pour REG-09 (porteur du projet, 2026-12-24) ; [PROPOSITION] pour le découpage.
- **Choix** : la condition du passage à « spécifié » (REG-15) et les bornes du dictionnaire et des rappels (REG-16 à REG-19) sont des exigences distinctes, une par borne ; la relecture (REG-23) et le rattrapage (REG-24) aussi. L'énoncé de REG-09 dit « impact produit » ou au-delà.
- **Justification** : REG-12 est une exigence de l'IHM, alors que ces refus sont ceux de l'API ; chaque borne a son refus observable et ses deux scénarios de borne. REG-15 ne contredit pas REG-06 : « refuser toute transition hors de cet ordre » fixe un maximum, que REG-15 restreint pour un passage. Pour REG-09, le porteur a décidé que le code l'emporte.
- **Alternatives écartées** : compléter REG-06 ou REG-12 — REG-12 déjà non atomique ; une seule exigence pour les trois bornes du dictionnaire — trois comportements dans un énoncé ; ajouter la relecture à REG-01 et le rattrapage à REG-07 — énoncés à deux comportements.
- **Compromis** : la capacité passe de 14 à 24 exigences ; DF-REG-3, DF-REG-4 et DF-REG-5 les réunissent.
- **ADR** : non : décision locale ; BE-0030 (Accepté) est appliqué.

### D3 — REG-01-S2 garde son titre

- **Statut** : [DÉCISION] pour la source (Q-1 de la fiche, 2026-11-17) ; [PROPOSITION] pour la forme.
- **Choix** : le scénario garde le titre « API indisponible » et son `GIVEN` nomme les archives du Journal officiel de la DILA.
- **Justification** : la règle des deltas interdit de renommer un scénario hors d'un retrait suivi d'un ajout ; le sens ne change pas (source indisponible, reprise au jour manqué). REG-09-S3 suit la même règle : titre gardé, contenu réécrit.
- **Alternatives écartées** : retirer REG-01-S2 et l'ajouter sous un autre nom — un identifiant de plus pour un libellé.
- **Compromis** : le titre garde le mot « API ».
- **ADR** : non.

### D4 — Le reste se détecte par une ligne lue en plus

- **Statut** : [PROPOSITION].
- **Choix** : `FichesEnBase.lister` lit `limite + 1` lignes sous le contexte de l'appelant, rend les `limite` premières et un indicateur vrai quand la ligne de plus existe (REG-21).
- **Justification** : une seule requête, bornée, sous la même RLS que les fiches restituées ; aucun comptage.
- **Alternatives écartées** : une requête `count` avec les mêmes critères — seconde requête et coût qui croît avec le nombre de fiches, pour une information booléenne ; déduire le reste de « `limite` fiches rendues » — faux à la borne exacte (200 fiches, `limite=200`), ce que REG-21-S1 interdit.
- **Compromis** : le type de retour de `FichesEnBase.lister` change (liste et indicateur) ; `ReglementaireResource` est son seul appelant.
- **ADR** : non.

### D5 — L'IHM lit l'en-tête par une option du point d'appel unique

- **Statut** : [PROPOSITION].
- **Choix** : `appelerApi` reçoit une option qui fait rendre, avec le corps, les en-têtes de réponse demandés ; `fetchFiches` rend les fiches et l'indicateur, et la vue affiche l'annonce d'après l'indicateur (REG-22).
- **Justification** : tous les appels de l'IHM passent par `appelerApi` (jeton, délai, refus) ; un second chemin d'appel dupliquerait ces règles.
- **Alternatives écartées** : un `fetch` direct dans `api/reglementaire.ts` — contourne le point d'appel unique ; garder le test « 200 fiches reçues » — annonce fausse à 200 fiches exactement.
- **Compromis** : la signature de `fetchFiches` change ; `FichesReglementaires.vue` est son seul appelant.
- **ADR** : non.

## Risques

- L'en-tête n'est pas lisible par le desktop si la propriété CORS manque → tâche 3.3 et test de la réponse à une demande d'origine `app://argos`.
- Une annonce qui ne s'affiche plus sur un desktop mis à jour avant son serveur → ordre de mise à jour rappelé dans « Compatibilité ».
- Le nom de l'en-tête change après la réponse à Q-6 → il n'apparaît que dans le delta, le contrat, la ressource, le client de l'IHM et leurs tests.
- Un test de borne coûteux (100 domaines, 200 règles, 50 experts membres, 201 fiches) → poser l'état par la base de test quand la route n'est pas l'objet du scénario, et n'appeler l'API que pour la demande à la borne.
- Un test de fenêtre qui dépend de la date réelle (REG-20-S3, S4, REG-23, REG-24) → passer le jour courant à `collecter` et à la tâche des rappels, comme `CollecteReglementaireTest#jourEnEchecHorsDeLaFenetreDeRepriseAbandonne`.
- Chevauchement avec `borner-envoi-et-liens-des-alertes` → ce delta ne recopie pas REG-14.

## Écarts code / tests / specs / documentation

| Écart | Sources comparées | Traitement |
|---|---|---|
| Fiches restantes non signalées ; annonce de l'IHM à 200 fiches reçues | `ReglementaireResource.java:236-251` ; `argos-ui/src/views/espace/FichesReglementaires.vue:101-103` ; REG-21, REG-22 | tâches du groupe 3 |
| Message du refus `IMPACT_PRODUIT_REQUIS` : ne cite que « impact produit » | `ExpertiseFiches.java:347-353` ; REG-09 | consigné dans la fiche (tâche 4.1), non traité |
| `DOMAINE_REQUIS` inatteignable par l'API | `ExpertiseFiches.java:141-143`, `332-335` ; migration V16, lignes 201-206 et 282-283 ; fiche, tableau de DF-REG-3 | garde interne sans exigence (Q-4) ; ligne retirée du tableau de DF-REG-3 (tâche 4.1) |
| Commentaire du réglage : rappel rattrapé « dans les 3 jours suivants » ; code : jour prévu et 2 jours suivants | `argos-server/src/main/resources/application.properties:597-598` ; `EcheancesReglementaires.java:152-153` ; REG-24 | commentaire à corriger (tâche 2.15) |
| Fiche, « Écrans » : « 200 au plus » pour la liste des fiches, sans le signalement | fiche ; REG-21, REG-22 | tâche 4.1 |
| Codes de refus absents du contrat OpenAPI | `ReglementaireResource.java:296-303` | consigné, non traité |

## Stratégie de vérification

Niveau « intégration » : application démarrée et base réelle, comme `argos-server/src/test/java/io/argos/chain/VeilleReglementaireTest.java` et `argos-server/src/test/java/io/argos/regintel/CollecteReglementaireTest.java`, qui portent déjà des preuves de même nature (jetons réels, RLS sous `argos_app`, archives simulées). `VeilleReglementaireTest` compte 734 lignes : les tests nouveaux vont dans une classe à créer à côté, pour rester sous 800 lignes par fichier de test. Niveau « composant de l'IHM » pour REG-22, comme `argos-ui/tests/vues/reglementaire.spec.ts`.

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| REG-01-S2 | intégration | `regintel/CollecteReglementaireTest#reg01S2SourceIndisponiblePuisRepriseDuJourManque` | écrit, non exécuté pour ce changement |
| REG-04-S1 | intégration | assertion de la mention exacte présente, `argos-server/src/test/java/io/argos/chain/VeilleReglementaireTest.java:222` | écrit, non exécuté pour ce changement |
| REG-05-S3, S5 | intégration | assertions partielles dans `chain/VeilleReglementaireTest#reg05S1Reg05S2CorrectionValidationHistoriqueEtVisibilite` ; méthodes à écrire | à écrire |
| REG-05-S4 | intégration | correction refusée présente dans la même méthode ; validation et rejet à ajouter | à renommer et compléter |
| REG-06-S3, S6 | intégration | méthodes à écrire | à écrire |
| REG-06-S4, S5 | intégration | assertions présentes dans `chain/VeilleReglementaireTest#reg06Reg08S1CycleDeVieEtDemandeDEvolution` et dans la méthode de REG-05 ; à extraire | à renommer |
| REG-07-S2 | intégration | assertion présente dans `chain/VeilleReglementaireTest#dictionnaireReserveALAdministrateurEtExpertsMembres` ; à extraire | à renommer |
| REG-09-S3 | intégration | `chain/DemandeEvolutionControleeTest#reg09S3FicheHorsImpactProduitSansRequeteVersLaForge` ; états « nouveau », « en analyse », « sans impact » et fiche non validée à couvrir | à compléter |
| REG-09-S5 | intégration | méthode à écrire dans `DemandeEvolutionControleeTest` | à écrire |
| REG-11-S5 à S7 | intégration | méthodes à écrire | à écrire |
| REG-15-S1, S2 | intégration et unitaire | assertions présentes dans `reg06Reg08S1CycleDeVieEtDemandeDEvolution` et `regintel/QualificationEtDatesTest#reg06S2TransitionInvalide` ; à extraire | à renommer |
| REG-15-S3 | intégration | méthode à écrire | à écrire |
| REG-16 à REG-18, bornes | intégration | méthodes à écrire ; règle unitaire des 201 règles : `catalog/dictionnaire/ValidationReglesTest#listeAbsenteOuAuDelaDuMaximumRefusee` | à écrire |
| REG-16-S4 | intégration | assertion présente dans `dictionnaireReserveALAdministrateurEtExpertsMembres` ; à extraire | à renommer |
| REG-19-S1 à S7 | intégration | S3 et S6 présents dans `VeilleReglementaireTest` ; les autres à écrire | à écrire et renommer |
| REG-20-S1, S2, S5 | intégration | `regintel/CollecteReglementaireTest#jourEnEchecRepeteAbandonnePuisRejoue` ; à scinder | à renommer |
| REG-20-S3, S4 | intégration | méthodes à écrire, aux dates exactes | à écrire |
| REG-20-S6 | intégration | assertion présente dans `regintel/CollecteReglementaireTest#etatEtRejeuReservesALAdministrateurPlateforme` ; à compléter par l'état du jour | à renommer et compléter |
| REG-21-S1 à S7 | intégration | méthodes à écrire, avant le code : S1 passe déjà, S2 et S3 échouent tant que l'en-tête n'est pas posé | à écrire |
| REG-21, origine du desktop | intégration | méthode à écrire : demande d'origine `app://argos`, en-tête listé par `Access-Control-Expose-Headers` | à écrire |
| REG-22-S1 à S3 | composant de l'IHM | cas à écrire dans `argos-ui/tests/vues/reglementaire.spec.ts`, avant le code : S2 échoue tant que l'annonce suit le nombre de fiches | à écrire |
| REG-23-S1, S3 | intégration | `regintel/CollecteReglementaireTest#archivePublieeApresLePassageDeLaCollecteLueAuPassageSuivant` ; à renommer et compléter (aucun second téléchargement) | à renommer et compléter |
| REG-23-S2 | intégration | méthode à écrire | à écrire |
| REG-24-S1, S3, S4 | intégration | assertions présentes dans `chain/VeilleReglementaireTest#reg07S1RappelAvantEcheanceEtCalendrier` ; à extraire | à renommer |
| REG-24-S2 | intégration | méthode à écrire | à écrire |

## Documentation durable impactée

- [/docs/specifications/veille-reglementaire.md](/docs/specifications/veille-reglementaire.md) : en-tête (changement cité), écrans (liste des fiches et annonce), règles métier (REG-15 à REG-24), tableau de DF-REG-3 (ligne `DOMAINE_REQUIS` retirée), vues nouvelles DF-REG-6 (DC-1) et DF-REG-7 (DC-2), écarts constatés, questions ouvertes, critères d'acceptation, traçabilité.
- [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de la capacité, inventaire OpenSpec, inventaire des diagrammes `DF-*` (DF-REG-6, DF-REG-7).
- arc42 §8.10 (`docs/architecture/arc42/08-concepts-transverses.md`) : la liste des fiches réglementaires garde `limite` et signale les fiches restantes par un en-tête.
- Guide de l'utilisateur (`docs/user/`) : l'annonce des fiches restantes, si la liste des fiches y est décrite.

## Questions ouvertes

Aucune question propre à la conception ; Q-1 à Q-5 de la proposition sont répondues, Q-6 (nom de l'en-tête) reste ouverte.
