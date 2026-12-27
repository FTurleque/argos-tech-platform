# Conception : borner l'envoi et les liens des alertes

**Niveau de conception** : allégée — le changement écrit des exigences et des tests pour un comportement local à la partie « Alertes et diffusion » ; il n'ajoute ni module, ni table, ni route. « Non applicable » est écarté parce que les tâches livrent des tests exécutables et que la spec fixe un cycle de vie.

## Contexte technique

Motivation : voir [`proposal.md`](/openspec/changes/archive/2026-12-27-borner-envoi-et-liens-des-alertes/proposal.md). Chemins relatifs à `argos-server/src/main/java/io/argos/` sauf mention contraire.

| Fait | Statut | Preuve |
|---|---|---|
| La tâche `argos-envoi-alertes` ne reprend que les messages `EN_ATTENTE` dont l'échéance est passée ou absente (comparaison « inférieure ou égale ») | [EXISTANT] | `alerting/EnvoiAlertes.java:117-118`, `:289` |
| Une tentative est comptée à la réservation ; un échec non définitif à la tentative de rang inférieur à `tentatives-max` laisse le message `EN_ATTENTE` avec une échéance | [EXISTANT] | `alerting/EnvoiAlertes.java:301`, `:182-186`, `:321-324` |
| À la tentative de rang `tentatives-max` (5), l'échec écrit `EN_ECHEC` sans échéance ; un message déjà à 5 tentatives passe `EN_ECHEC` sans diffusion | [EXISTANT] | `alerting/EnvoiAlertes.java:182`, `:297-299`, `:311` ; `argos-server/src/main/resources/application.properties:158` |
| Délai après la tentative de rang N : délai initial multiplié par 2 puissance (N − 1), plafonné ; il s'ajoute à l'instant du passage de la tâche | [EXISTANT] | `alerting/EnvoiAlertes.java:238-244`, `:184` ; `application.properties:159-160` |
| Les quatre gabarits de lien, dont la fiche réglementaire ; les barres obliques finales de l'adresse publique sont retirées | [EXISTANT] | `alerting/LiensIhm.java:14-23`, `:39` ; appelants `alerting/MoteurAlertes.java:308`, `alerting/RappelsRadar.java:253`, `alerting/RappelsOpportunites.java:130`, `alerting/RappelsReglementaires.java:106` |
| Remise : alerte absente ou d'un autre compte, `INTROUVABLE` ; canal autre que `DESKTOP`, `CANAL_NON_DESKTOP` ; sinon mise à jour puis relecture de l'alerte | [EXISTANT] | `ConsultationAlertes#remettre` ; `AlertesResource#remettre` |
| La mise à jour de la remise porte la condition `etat = 'EN_ATTENTE'` : une alerte dans un autre état n'est pas réécrite | [EXISTANT] ; [DÉCISION] du porteur, 2026-12-24 | `ConsultationAlertes#remettre` ; commit `37b34bb6`, pull request #397 |
| Une alerte `ANNULEE` repasse `EN_ATTENTE`, tentatives à zéro, quand l'évaluation la réécrit | [EXISTANT] | `alerting/MoteurAlertes.java:381-386` |
| L'e-mail porte « Résumé IA non disponible. » dès que le résumé est absent, quel que soit le motif | [EXISTANT] | `alerting/CanalEmail.java:71-77` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ALR-05 | Décisions (D4) | aucun |
| ALR-06 | Traitements et interactions ; États et transitions | DC-1, DC-2 |
| ALR-07 | Traitements et interactions ; États et transitions | DC-1, DC-2 |
| ALR-09 | Décisions (D3) | aucun |
| ALR-13 | États et transitions ; Gestion des erreurs et reprise | DC-2 |
| ALR-14 | États et transitions ; Gestion des erreurs et reprise | DC-2 |
| ALR-15 | Traitements et interactions | DC-1, DC-2 |

## Vues du changement

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Composants | flowchart (composants, stéréotypes C4) | Non applicable — niveau « allégée », aucun composant ni dépendance ne change | | | | |
| Séquence nominale et refus | sequenceDiagram (UML) | DC-1 | que répond le serveur à une confirmation de remise, et quand la refuse-t-il ? | Client desktop, Surfaces (`api`), Alertes et diffusion, Données | ALR-06, ALR-07, ALR-15 | DF-ALR-5 (nouveau) dans la fiche `alertes-digests` |
| Activité ou décision | flowchart (activité) | Non applicable — la règle de délai est une suite de quatre valeurs, qu'un tableau porte mieux | | | | |
| Domaine | classDiagram (UML) | Non applicable — aucun type, port ni record public ne change ; DF-ALR-4 reste exact | | | | |
| États | stateDiagram-v2 (UML) | DC-2 | par quels états passe un message, avec la borne des tentatives et les confirmations sans effet ? | Alertes et diffusion | ALR-06, ALR-07, ALR-13, ALR-14, ALR-15 | DF-ALR-2 (mis à jour) dans la fiche `alertes-digests` |
| Persistance | erDiagram (entité-relation) | Non applicable — aucune table, colonne ni contrainte ne change | | | | |
| Paquets | flowchart (paquets) | Non applicable — aucune dépendance entre modules ne change | | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable — aucun acteur, écran, route ni outil MCP nouveau | | | | |
| Déploiement | flowchart (déploiement, stéréotypes C4) | Non applicable — aucun conteneur, réseau, volume ni port ne change | | | | |
| Contexte externe | flowchart (contexte, stéréotypes C4) | Non applicable — le relais SMTP est déjà dans D-01 et D-12, sans changement | | | | |

## Objectifs et non-objectifs

**Objectifs :**
- Écrire dans la spec les bornes et les refus que le code applique, avec la preuve de chacun.
- Situer la décision du porteur sur la remise d'une alerte annulée dans le cycle de vie d'un message.

**Non-objectifs :**
- Modifier le code de production : la condition sur l'état de la remise y est déjà.
- Trancher Q-5 de la fiche (« actualité »).
- Exiger le plafond de 30 minutes du délai : il reste un simple réglage (décision du porteur du projet, 2026-12-24, Q-2).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `alerting` | porte les tentatives, les délais, les gabarits de lien et la remise ; reçoit les tests ajoutés | changer de comportement dans ce changement | existant |
| `api` (`AlertesResource`) | traduit l'issue de la remise en 200, 404 ou 409 | décider de l'état d'une alerte | existant |
| `argos-desktop` | confirme la remise des alertes qu'il a affichées | supposer qu'une alerte lue est encore en attente | existant |

## Modèle de domaine et invariants

Non applicable pour le diagramme — aucun type ne change. Invariants testables que la spec énonce :

- INV-1 : un message n'a jamais plus de 5 tentatives comptées (ALR-13).
- INV-2 : seul un message `EN_ATTENTE` change d'état, par l'envoi, la remise ou l'annulation ; une alerte `ANNULEE` ne redevient `EN_ATTENTE` que par une nouvelle évaluation de son signal (ALR-07, ALR-15).
- INV-3 : la remise ne modifie que les alertes du canal du poste de l'appelant (ALR-15).

## Traitements et interactions

### DC-1 — Que répond le serveur à une confirmation de remise, et quand la refuse-t-il ?

Type : sequenceDiagram (UML) · Portée : existant · Exigences : ALR-06, ALR-07, ALR-15

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 150, "actorMargin": 60}}}%%
sequenceDiagram
    autonumber
    participant Poste as Client desktop
    participant Api as AlertesResource
    participant Cons as Consultation Alertes
    participant DB as PostgreSQL
    Poste->>Api: POST .../{id}/remise
    Api->>Cons: remettre
    Cons->>DB: lire l'alerte (RLS)
    alt inconnue ou d'autrui
        Cons-->>Api: INTROUVABLE
        Api-->>Poste: 404
    else canal e-mail
        Cons-->>Api: refus du canal
        Api-->>Poste: 409, alerte inchangée
    else alerte EN_ATTENTE
        Cons->>DB: UPDATE etat ENVOYEE
        Cons-->>Api: REMISE
        Api-->>Poste: 200, alerte ENVOYEE
    else autre état
        Cons->>DB: UPDATE sans effet
        Cons-->>Api: REMISE
        Api-->>Poste: 200, état courant
    end
```

Le diagramme montre les quatre issues de la remise (ALR-15-S1 à S4, ALR-07-S3). La réponse 200 relit l'alerte après la mise à jour, ce qui rend l'état courant sans code de réponse nouveau. Il ne montre pas la lecture des alertes par le poste (`GET /api/v1/alertes`, ALR-06-S3).

## Règles de décision

Non applicable pour le diagramme. Délais d'ALR-14, lus dans `alerting/EnvoiAlertes.java:238-244` avec les valeurs d'`application.properties:158-160` :

| Tentative en échec | Délai avant la suivante | Issue |
|---|---|---|
| 1 | 1 minute | `EN_ATTENTE` |
| 2 | 2 minutes | `EN_ATTENTE` |
| 3 | 4 minutes | `EN_ATTENTE` |
| 4 | 8 minutes | `EN_ATTENTE` |
| 5 | aucun | `EN_ECHEC` |

Le plafond de 30 minutes n'intervient pas avec cette limite : il reste un simple réglage, sans exigence (décision du porteur du projet, 2026-12-24, Q-2 de la proposition).

## Acteurs et cas d'utilisation

Non applicable — aucun acteur, écran, route ni outil MCP nouveau.

## États et transitions

### DC-2 — Par quels états passe un message, avec la borne des tentatives et les confirmations sans effet ?

Type : stateDiagram-v2 (UML) · Portée : existant · Exigences : ALR-06, ALR-07, ALR-13, ALR-14, ALR-15

```mermaid
stateDiagram-v2
    state "EN_ATTENTE" as Attente
    state "ENVOYEE" as Envoyee
    state "EN_ECHEC" as Echec
    state "ANNULEE" as Annulee

    [*] --> Attente: message enregistré
    Attente --> Envoyee: e-mail accepté par le relais
    Attente --> Envoyee: remise confirmée par le poste
    Attente --> Attente: échec passager, tentatives 1 à 4
    Attente --> Echec: cinquième tentative en échec
    Attente --> Echec: échec définitif
    Attente --> Annulee: plus aucun impact actif visible
    Annulee --> Attente: impact de nouveau publié
    Annulee --> Annulee: remise confirmée, sans effet
    Envoyee --> Envoyee: remise confirmée, sans effet
    Envoyee --> [*]
    Echec --> [*]
```

Cette vue fait évoluer DF-ALR-2 de la fiche : elle y ajoute la borne des tentatives (ALR-13), l'attente entre deux tentatives (ALR-14, tableau ci-dessus) et les deux confirmations sans effet (ALR-07-S3, ALR-15-S2). Transitions interdites : aucune sortie de `EN_ECHEC` ni de `ENVOYEE` par l'envoi (ALR-13-S3) ; aucun passage de `ANNULEE` à `ENVOYEE`.

## Contrats d'interface

Aucun contrat ne change. Contrat exécutable : `argos-ui/src/api/openapi.json`, routes `/api/v1/alertes`, `/api/v1/alertes/{id}` et `/api/v1/alertes/{id}/remise`.

| Élément | Valeur |
|---|---|
| Opération et chemin | `POST /api/v1/alertes/{id}/remise` |
| Authentification / autorisations | appelant authentifié ; seules ses alertes (filtre sur le compte et RLS de `alerte`) |
| Erreurs et codes | 401 non authentifié ; 404 alerte inconnue ou d'un autre compte ; 409 `CANAL_NON_DESKTOP` |
| Compatibilité et idempotence | une seconde confirmation rend 200 et l'état courant, la date d'envoi restant celle de la première (condition sur l'état et `coalesce`, `ConsultationAlertes#remettre`) |

## Persistance et intégrité

Non applicable — aucune table, colonne ni contrainte ne change.

## Transactions, concurrence et idempotence

La condition sur l'état, dans la mise à jour elle-même, rend la remise sûre face à une annulation concurrente : l'alerte annulée entre la lecture et la mise à jour n'est pas réécrite. La réservation d'un envoi (`FOR UPDATE SKIP LOCKED`, `alerting/EnvoiAlertes.java:286-291`) n'est pas modifiée.

## Sécurité et isolation

Les scénarios ALR-06-S4 et ALR-15-S4 décrivent le refus opposé à un autre compte : 404, sans distinguer l'alerte inconnue de l'alerte d'autrui, et refus journalisé quand l'alerte existe (ACC-06, `AlertesResource#introuvable`). Une alerte est une donnée de compte, non d'espace : le scénario de refus porte sur un autre compte.

## Gestion des erreurs et reprise

ALR-13 et ALR-14 ne couvrent que l'échec passager (relais injoignable, panne d'accès aux données). L'échec définitif (aucune adresse vérifiée, contenu illisible) passe `EN_ECHEC` dès la première tentative : la fiche le décrit, la revue ne le relève pas, il reste hors périmètre.

## Observabilité

Non applicable — aucun journal ni compteur ne change (`argos_alertes_envois_total`, EXP-14).

## Performance et stratégie de mesure

Non applicable — aucune cible nouvelle ; Q-4 de la fiche (« alerte en moins d'une heure ») reste ouverte.

## Compatibilité, migration et retour arrière

Aucune migration ni rupture. Le code satisfait déjà ALR-07-S3 et ALR-15 : la tâche 1.1 le vérifie avant les tests du groupe 3.

## Déploiement et systèmes externes

Non applicable — aucun conteneur ni système externe nouveau.

## Recherche dans l'existant

Non applicable — le changement n'écrit aucun mécanisme.

## Décisions, alternatives et compromis

### D1 — La borne des tentatives est une exigence distincte, ALR-13

- **Statut** : [PROPOSITION]
- **Choix** : écrire la limite de 5 dans une exigence nouvelle, et faire renvoyer ALR-06-S2 à ALR-13.
- **Justification** : ALR-06 réunit déjà deux canaux, le lien et le cloisonnement ; y ajouter une borne et ses trois scénarios l'éloignerait davantage d'un comportement atomique. La décision du porteur (« exigence, ALR-06 ») est servie par le renvoi du scénario ALR-06-S2.
- **Alternatives écartées** : écrire la borne dans le texte d'ALR-06 — exigence à quatre comportements ; ne l'écrire que dans ALR-06-S2 — une borne sans énoncé normatif.
- **Compromis** : la règle se lit à deux endroits liés par un renvoi.
- **ADR** : non : décision locale.

### D2 — Les délais forment ALR-14, au statut [EXIGENCE]

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-24 (Q-1 et Q-2 de la proposition)
- **Choix** : énoncer les quatre délais observables (1, 2, 4, 8 minutes), validés à la valeur du code (`alerting/EnvoiAlertes.java:238-244`, `application.properties:159`). Le plafond de 30 minutes n'y figure pas : il reste un simple réglage.
- **Justification** : la décision du 24 décembre valide la limite de 5 pour tout e-mail (Q-3) et les quatre délais ; un plafond que cinq tentatives n'atteignent jamais n'a pas de scénario d'échec observable.
- **Alternatives écartées** : exiger le plafond de 30 minutes — écarté par le porteur (Q-2) ; taire les délais — « retenté » resterait sans borne de temps (constat b de la revue).
- **Compromis** : changer la valeur de `argos.alerting.envoi.delai-initial` contredit ALR-14 ; l'exigence et ses scénarios se réécrivent alors.
- **ADR** : non : décision locale.

### D3 — ALR-09 nomme la fiche réglementaire et renvoie à REG-14

- **Statut** : [PROPOSITION]
- **Choix** : ajouter la quatrième vue à la liste d'ALR-09, REG-14 gardant la règle propre au rappel réglementaire.
- **Justification** : ALR-09 est une liste fermée ; REG-14, plus récente (porteur, 2026-12-13), et `LiensIhm` la contredisent.
- **Alternatives écartées** : ouvrir la liste (« toute vue de l'IHM ») — ALR-09-S3 perdrait son ensemble de référence ; retirer la liste d'ALR-09 — la règle ne dirait plus quels liens existent.
- **Compromis** : un cinquième gabarit modifiera de nouveau ALR-09.
- **ADR** : non : décision locale.

### D4 — La remise d'une alerte annulée s'écrit sous ALR-07, la règle générale sous ALR-15

- **Statut** : [DÉCISION] du porteur, 2026-12-24, pour le scénario sous ALR-07 ; [PROPOSITION] pour ALR-15
- **Choix** : ALR-07-S3 porte le cas de l'alerte annulée ; ALR-15 porte la confirmation de remise et ses refus, que la revue relève sous ALR-06. Les scénarios d'ALR-05 reprennent les trois issues que le test QS-10 exerce déjà.
- **Justification** : la remise n'avait aucune exigence ; la loger dans ALR-06 ou ALR-07 les rendrait moins atomiques.
- **Alternatives écartées** : tous les scénarios de remise sous ALR-06 — exigence déjà composite.
- **Compromis** : la remise se lit dans deux exigences, liées par un renvoi dans DF-ALR-5.
- **ADR** : non : décision locale.

## Risques

- [Une régression de la condition sur l'état passe inaperçue] → `alr07S3RemiseConfirmeeApresLAnnulation` échoue sans elle (tâche 3.3).
- [Les tests à la limite de 5 allongent la suite] → un canal de substitution en échec, sans attente réelle, comme `EnvoiAlertesEtapesTest#panneDansLeCanalJournaliseeCommeTelle` ; l'instant est passé en paramètre à `EnvoiAlertes#traiterEnAttente`.

## Écarts code / tests / specs / documentation

| Écart | Sources comparées | Traitement proposé |
|---|---|---|
| Liste des liens fermée à trois vues | ALR-09 ; REG-14 ; `alerting/LiensIhm.java:23` | ALR-09 modifiée (D3) |
| Remise d'une alerte annulée sans exigence écrite | `ConsultationAlertes#remettre` (condition présente) ; décision du 2026-12-24 | ALR-07-S3, ALR-15 |
| Limite de 5 non prouvée par `EchecSmtpTest` (3) ni `RelaisMuetTest` (2) | tests ; `application.properties:158` | `TentativesEnvoiTest`, tâche 2.1 |
| Plafond de 30 minutes jamais atteint | `application.properties:160` ; `alerting/EnvoiAlertes.java:238-244` | simple réglage, sans exigence (décision du porteur du projet, 2026-12-24, Q-2) ; consigné dans la fiche |
| Phrase de la fiche sous DF-ALR-2 : la remise « écrit `ENVOYEE` sans lire l'état de départ » | fiche ; décision du 2026-12-24 | fiche mise à jour, tâche 5.2 |
| Tests qui couvrent plusieurs scénarios sous un seul nom, ou sous le nom d'un autre scénario | `AlertesTest`, `AlertesImpactsTraitesTest`, `LiensIhmTest` | tests scindés, complétés ou renommés, groupes 3 et 4 |

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ALR-13-S1 à S3 | intégration (application démarrée, base réelle, canal de substitution) | `TentativesEnvoiTest` (`alr13…`) | passe |
| ALR-14-S1 à S3 | intégration, même classe | `TentativesEnvoiTest` (`alr14…`) | passe |
| ALR-06-S2 | intégration (relais réel injoignable) | `EchecSmtpTest#alr06S2EnvoiRetenteMarqueEnEchecEtAlerteVisible` | passe |
| ALR-06-S3, ALR-06-S4, ALR-15-S1, ALR-15-S4 | intégration (API) | `AlertesTest` (`alr06S3…`, `alr06S4…`, `alr15S1…`, `alr15S4…`) | passe |
| ALR-15-S2 | intégration (API) | `AlertesTest#alr15S2RemiseConfirmeeUneSecondeFois` | passe |
| ALR-15-S3 | intégration (API) | `AlertesTest#alr15S3AlerteDuCanalEmail` | passe |
| ALR-07-S3 | intégration (API) | `AlertesImpactsTraitesTest#alr07S3RemiseConfirmeeApresLAnnulation` | passe |
| ALR-07-S4 | intégration | `AlertesImpactsTraitesTest#alr07S4ImpactRouvert` | passe |
| ALR-05-S2, ALR-05-S3 | intégration | `AlertesTest` (`alr05S2…`, `alr05S3…`) | passe |
| ALR-09-S4 | unitaire et test de l'IHM | `LiensIhmTest#reg14S1LienDUneFicheReglementaire` ; `argos-ui/tests/liens-alertes.test.mjs` | passe |
| ALR-09-S5 | unitaire | `LiensIhmTest#alr09S5AdressePubliqueTermineeParUneBarreOblique` | passe |

Décomptes et commandes : tâche 6.4 de `tasks.md`.

## Documentation durable impactée

- `/docs/specifications/alertes-digests.md` : en-tête (changement cité), règles métier, « Interprétations introduites par un changement », écarts, questions, critères d'acceptation, traçabilité.
- DC-1 : nouveau DF-ALR-5 dans la fiche, tâche 5.2 ; DC-2 : mise à jour de DF-ALR-2, tâche 5.2 ; inventaire des diagrammes de `/docs/specifications/README.md`.
- `/docs/specifications/README.md` : ligne de la capacité et inventaire OpenSpec.
- arc42 et glossaire : aucun terme ni vue ne change ; `docs/architecture/arc42/06-vue-execution.md` dit déjà « nouvelles tentatives bornées, puis EN_ECHEC ».

## Questions ouvertes

Aucune : Q-1 à Q-3 de la proposition sont répondues le 2026-12-24, Q-4 le 2026-12-25.
