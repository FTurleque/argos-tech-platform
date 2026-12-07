# Conception : Partager la capacité d'analyse de la veille web entre les comptes et borner la mémoire d'une récupération

**Niveau de conception** : complète — concurrence entre comptes, place d'analyse et verrou de source, déni de service, mémoire, contrat d'API (proposal.md, « Conception requise »).

## Contexte technique

- [EXISTANT] `signal.analyse.PlacesAnalyse` : sémaphore équitable de `argos.veille-web.analyses-simultanees-max` places (1), attente au plus `analyses-attente-max` (20 s), puis `AnalysesOccupees` (503 `ANALYSES_OCCUPEES` par `api.GestionErreurs`) (`PlacesAnalyse.java:25-63`).
- [EXISTANT] La place enveloppe tout le travail : `SourcesWeb.creer` occupe la place autour de `enregistrer` (récupération, lecture, insertion, première collecte) (`signal/web/SourcesWeb.java:105-111`) ; `CollecteWeb.dansUnePlace` réserve la source en mémoire (`reservees`), vérifie le verrou consultatif puis occupe la place autour de la collecte sous verrou (`signal/web/CollecteWeb.java:163-176`, `:178-186`) ; `CollecteOpportunites` occupe la place autour de `recupererEtEnregistrer` (`signal/opportunite/CollecteOpportunites.java:167`).
- [EXISTANT] Le verrou de collecte d'une source est un verrou consultatif PostgreSQL tenu par une connexion du pool (`signal/web/StockActualites.java:89`, `:131`) ; pool de 10 connexions par défaut (`application.properties:19`).
- [EXISTANT] Transport : le corps est accumulé dans un `Buffer` jusqu'à `tailleMax + 1` octets, puis rendu par `getBytes()` (copie) comme une réponse complète, sans marque de troncature (`ingestion/web/TransportEpingle.java:245-268`). Récupérateur : décodage puis copie bornée dans un `ByteArrayOutputStream` sans taille initiale, puis `toByteArray()` ; seule `ZipException` donne `REPONSE_HTTP`, toute autre `IOException` `ERREUR_RESEAU` (`ingestion/web/RecuperateurWeb.java:206-237`).
- [EXISTANT] Limite de débit commune à l'ajout et à la collecte à la demande, appliquée avant la collecte (`api/VeilleWebResource.java:139-143`).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| WEB-09-S1, S2, S3 | D1, D2, « Transactions, concurrence et idempotence » | DC-1 |
| WEB-09-S4 | D2 | DC-1 |
| WEB-10-S1, S2, S3 | D3 | DC-2 |
| Critère mémoire du sprint 3 (sans exigence fonctionnelle) | D4, « Performance et stratégie de mesure » | — |

## Objectifs et non-objectifs

**Objectifs :**
- Aucun compte ne peut tenir seul la capacité d'analyse (critère du sprint 3).
- Une récupération lente n'occupe que son propre compte et sa propre connexion réseau.
- Une copie du contenu au plus en plus des octets reçus ; mesure du tas d'une récupération et d'une analyse de 8 Mio.

**Non-objectifs :**
- Relever `analyses-simultanees-max` (Q-3 : valeur gardée, hausse soumise au porteur si la mesure la permet [DÉCISION — décision du porteur du projet, 2026-12-05]), changer la limite de débit, borner les comptes dans un passage planifié (Q-2 : pas maintenant, décision après la mesure de la tâche 3.3 [DÉCISION — décision du porteur du projet, 2026-12-05]), borner globalement les récupérations hors place (Q-4 : pas tant que la mesure ne le justifie pas [DÉCISION — décision du porteur du projet, 2026-12-05]).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| API & Security (`VeilleWebResource`, `GestionErreurs`) | Traduire le refus par compte en 409 `ANALYSE_EN_COURS` (Q-1) ; documenter la réponse dans OpenAPI | Tenir la borne par compte (règle de la veille web) | modifié |
| signal (`signal.web`) | Borne par compte (réservation de l'appelant) ; ordre récupération → place → analyse → enregistrement à l'ajout et à la collecte | Occuper une place pendant la récupération | modifié |
| signal (`signal.opportunite`) | Même ordre pour la collecte des sources d'un profil | — | modifié |
| signal (`signal.analyse`) | Place d'analyse inchangée ; javadoc : la place ne couvre que l'analyse | — | modifié (documentation du contrat) |
| source-ingestion (`ingestion.web`) | Marque de troncature dans la réponse ; refus `CONTENU_TROP_VOLUMINEUX` ; corps en flux sans copie ; tampon dimensionné | Appeler une source dans une transaction | modifié |

## Modèle de domaine et invariants

- INV-1 : à tout instant, un compte a au plus une demande d'ajout ou de collecte à la demande admise et non terminée.
- INV-2 : une place d'analyse n'est tenue que pendant l'analyse d'un contenu déjà reçu (lecture du flux ou de la page).
- INV-3 : une source n'est jamais collectée deux fois en même temps (réservation en mémoire et verrou de source, inchangés).
- INV-4 : un corps transmis au-delà de `taille-max-octets` donne `CONTENU_TROP_VOLUMINEUX`, jamais `ERREUR_RESEAU`.

## Traitements et interactions

DC-1 — Question : dans quel ordre une collecte à la demande prend-elle la borne du compte, la source, la place et l'enregistrement ? Type : UML, diagramme de séquence. Portée : cible. Exigences : WEB-09-S1 à S4.

```mermaid
sequenceDiagram
    actor Utilisateur
    participant Api as VeilleWebResource
    participant Collecte as CollecteWeb
    participant Recup as RecuperateurWeb
    participant Places as PlacesAnalyse
    participant Stock as StockActualites
    Utilisateur->>Api: POST collectes
    Api->>Api: limite de débit du compte
    Api->>Collecte: collecter(source, compte)
    alt une demande du compte est déjà admise
        Collecte-->>Api: 409 ANALYSE_EN_COURS, sans requête
    else source déjà réservée ou verrouillée
        Collecte-->>Api: 409 COLLECTE_EN_COURS
    else demande admise
        Collecte->>Stock: prochaine collecte avancée d'une fréquence
        Collecte->>Recup: récupérer (10 s, 8 Mio), hors place, sans connexion tenue
        Recup-->>Collecte: contenu reçu ou refus typé
        Collecte->>Places: occuper(analyse)
        alt aucune place en 20 s
            Places-->>Api: 503 ANALYSES_OCCUPEES
        else place obtenue
            Places-->>Collecte: actualités lues, place rendue
            Collecte->>Stock: verrou de la source, enregistrement, verrou rendu
        end
        Collecte-->>Api: rapport
    end
    Note over Collecte: la réservation du compte est rendue en fin de demande, quelle que soit l'issue
```

Explication : la borne du compte est prise après la limite de débit (un refus par compte est donc compté dans le débit, comme un ajout refusé aujourd'hui) et rendue dans un `finally`. La récupération ne tient ni place ni connexion du pool ; la place ne couvre que la lecture du contenu ; l'enregistrement se fait sous le verrou de la source (D2). L'ajout d'une source suit le même ordre, sans verrou de source (la source n'existe pas encore). Le passage planifié et la collecte des sources d'un profil suivent le même ordre sans borne de compte.

DC-2 — Question : quel motif reçoit un corps coupé par le transport ? Type : organigramme. Portée : cible. Exigences : WEB-10-S1 à S3.

```mermaid
flowchart TD
    A["Corps reçu par le transport"] --> B{"Plus de taille-max-octets<br/>transmis ?"}
    B -- "oui : corps coupé, marqué tronqué" --> T["CONTENU_TROP_VOLUMINEUX<br/>sans décoder"]
    B -- "non" --> C{"Décodage et lecture bornée"}
    C -- "décompressé au-delà de la borne" --> T
    C -- "gzip illisible" --> H["REPONSE_HTTP"]
    C -- "échéance atteinte" --> D["DELAI_DEPASSE"]
    C -- "autre interruption" --> R["ERREUR_RESEAU"]
    C -- "lu" --> OK["Contenu"]
```

Explication : la marque de troncature est posée par le transport quand il coupe le corps ; le récupérateur la lit avant tout décodage.

## États et transitions

Non applicable — l'état d'une source (`ACTIVE`, `EN_ERREUR`) et son report ne changent pas ; seul le motif d'un corps coupé change.

## Contrats d'interface

| Élément | Valeur |
|---|---|
| Opérations et chemins | `POST /api/v1/veille-web/sources`, `POST /api/v1/veille-web/sources/{id}/collectes` (contrat servi sur `/q/openapi`, instantané `argos-ui/src/api/openapi.json`) |
| Authentification / autorisations | inchangées (ACC-06, fiche `veille-rss-web`, « Droits d'accès ») |
| Nouveau refus | demande simultanée du même compte : 409, code `ANALYSE_EN_COURS`, sans `Retry-After` [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1 de la proposition] |
| Refus inchangés | 400 avec motif (dont `CONTENU_TROP_VOLUMINEUX`), 409 `COLLECTE_EN_COURS`, 429 `LIMITE_DEBIT`, 503 `ANALYSES_OCCUPEES` |
| Compatibilité | ajout d'une réponse ; l'IHM affiche le message du refus (à vérifier dans `argos-ui` : traitement générique des 409) |

## Persistance et intégrité

Non applicable — aucun schéma ni donnée nouveaux.

## Transactions, concurrence et idempotence

- **Borne par compte** (D1) : ensemble en mémoire des comptes ayant une demande admise, ajouté de façon atomique (ajout qui échoue si présent) et retiré en `finally`. Portée : une instance du serveur, comme la réservation des sources `reservees` (`CollecteWeb.java:168-176`) et le limiteur de débit par compte (« une instance », arc42 §8.3).
- **Récupération hors verrou** (D2) : la prochaine collecte est avancée d'une fréquence avant la récupération (règle existante de la fiche) ; la réservation en mémoire de la source empêche une seconde collecte dans l'instance ; le verrou consultatif n'est pris que pour l'enregistrement, et une collecte qui le trouve tenu abandonne son contenu (pas de double enregistrement, INV-3).
- **Place** : prise après la récupération, jamais depuis un travail qui en tient déjà une, jamais sous le verrou de source (règle de `PlacesAnalyse` conservée).

## Sécurité et isolation

- AUD-SEC-41 : un compte ne peut plus tenir la place ; sa propre demande lente ne bloque que lui.
- Récupérations simultanées hors place : au plus une par compte à la demande, plus le passage planifié (séquentiel, `concurrentExecution = SKIP`) et la collecte des sources d'un profil ; chacune bornée à 10 s, 8 Mio, 32 Kio d'en-têtes ; aucune borne globale tant que la mesure de la tâche 3.3 ne la justifie pas [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-4 de la proposition].
- Contrôle SSRF (WEB-03, WEB-07) inchangé ; la résolution DNS sort de la place avec la récupération (reste de R-19 levé).

## Gestion des erreurs et reprise

- Refus par compte : aucune requête émise, aucune écriture.
- Refus de récupération (motifs WEB-03, WEB-10) : source `EN_ERREUR` avec son motif et report, comme aujourd'hui.
- Pas de place après la récupération : à la demande, 503 `ANALYSES_OCCUPEES` (le contenu reçu est abandonné, la prochaine collecte de la source est rétablie) ; au passage planifié, la source reste échue sans passer `EN_ERREUR`, comme aujourd'hui (la fiche dit « la source reste échue »).
- Frontières d'erreur (arc42 §8.5) inchangées ; voir aussi le changement `unifier-frontieres-erreur` pour `CollecteWeb.collecterOuReporter` et `CollecteOpportunites.collecterOuMarquer` : les deux changements touchent ces méthodes et s'intègrent l'un après l'autre.

## Observabilité

- Refus par compte tracé au journal applicatif, non inscrit au journal des refus d'accès : ce n'est pas un refus d'accès, comme `ANALYSES_OCCUPEES` [PROPOSITION].
- Aucune métrique nouvelle ; la mesure du tas est un artefact versionné (D4).

## Performance et stratégie de mesure

- Cible issue des sources : « bornée par une seule copie du contenu » [EXIGENCE — `/docs/audit/2026-12-05/sprints.md`, « Sprint 3 »] ; aucune cible chiffrée de tas.
- Méthode : reprendre le protocole de la mesure du 2026-12-04 consignée dans R-19 (JRE 17, collecteur série, tas maximal de 616 Mio, contenus de 8 Mio, hors tas de l'application) ; mesurer le pic de tas d'une récupération seule puis d'une récupération suivie de l'analyse, pour un contenu non compressé et un contenu gzip, avant et après D4 ; verser le résultat daté dans `e2e/resultats/performance/` et le résumer dans R-19.
- La valeur de `analyses-simultanees-max` est gardée ; la mesure est consignée et une hausse n'est soumise au porteur que si la mesure la permet [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-3]. La mesure sert aussi à trancher une borne par compte dans un passage planifié (Q-2) et une borne globale des récupérations hors place (Q-4).

## Compatibilité, migration et retour arrière

Aucune migration. Retour arrière par reversion du code ; le nouveau refus disparaît du contrat.

## Décisions, alternatives et compromis

### D1 — Au plus une demande admise par compte

- **Statut** : [DÉCISION — décision du porteur du projet, 2026-12-05] pour la règle et le refus 409 `ANALYSE_EN_COURS` sans `Retry-After` (Q-1) ; mise en œuvre : [PROPOSITION].
- **Choix** : réservation en mémoire par compte autour de l'ajout et de la collecte à la demande, refus immédiat d'une seconde demande par un 409 `ANALYSE_EN_COURS`, sans `Retry-After`.
- **Justification** : critère du sprint 3 ; l'attaque d'AUD-SEC-41 suppose plusieurs demandes enchaînées d'un même compte.
- **Alternatives écartées** : part réservée au planificateur — ne protège pas les autres comptes ; abaisser la limite de débit — gêne l'usage normal sans borner la durée tenue ; file équitable par compte — plus complexe, non retenue par le porteur.
- **Compromis** : un compte ne peut pas ajouter deux sources en parallèle depuis deux onglets ; le second reçoit un refus explicite.
- **ADR** : non : décision locale à la veille web, tracée dans la fiche.

### D2 — Récupération hors place et hors verrou, analyse seule sous la place

- **Statut** : [DÉCISION — décision du porteur du projet, 2026-12-05] pour la sortie de la récupération ; [PROPOSITION] pour l'enregistrement hors place et le verrou pris à l'enregistrement.
- **Choix** : récupération → place (lecture du flux ou de la page) → enregistrement sous le verrou de la source.
- **Justification** : « seule l'analyse occupe la place » ; ne pas tenir une connexion du pool pendant 10 s de récupération et 20 s d'attente de place, multipliées par le nombre de comptes actifs.
- **Alternatives écartées** : verrou pris avant la récupération (ordre actuel) — une connexion tenue par récupération lente, pool de 10 épuisable par une dizaine de comptes ; enregistrement sous la place — allonge la place sans besoin de mémoire (le résultat de lecture est borné à 100 éléments, `argos.veille-web.elements-max`).
- **Compromis** : une collecte qui trouve le verrou tenu à l'enregistrement perd sa récupération ; cas d'une seconde instance seulement.
- **ADR** : non : règle de capacité interne, tracée dans la fiche et arc42 §8.3.

### D3 — Troncature portée par la réponse du transport

- **Statut** : [PROPOSITION]
- **Choix** : la réponse du transport porte un indicateur « corps coupé » ; le récupérateur refuse `CONTENU_TROP_VOLUMINEUX` quand il est vrai, avant décodage.
- **Justification** : action d'AUD-QUA-41 ; le corps transmis est déjà borné par le transport.
- **Alternatives écartées** : traduire l'`EOFException` du décodeur en `CONTENU_TROP_VOLUMINEUX` — confondrait une vraie coupure réseau (WEB-10-S3).
- **Compromis** : un contenu peu compressible dont la forme décompressée tiendrait juste sous 8 Mio mais dont la forme compressée dépasse 8 Mio est refusé ; écart de quelques octets d'en-tête gzip, accepté par WEB-10.
- **ADR** : non : décision locale.

### D4 — Corps en flux sans copie et tampon dimensionné

- **Statut** : [PROPOSITION]
- **Choix** : rendre le `Buffer` reçu en flux de lecture sans `getBytes()` ; dimensionner le tampon de sortie à la taille annoncée ou reçue, au plus `taille-max-octets` ; viser au plus une copie du contenu en plus des octets reçus.
- **Justification** : action d'AUD-PER-42 et critère du sprint 3.
- **Alternatives écartées** : analyser directement le flux décodé sans tableau — `BornesFlux` et ROME lisent deux fois le contenu (`LecteurFlux.java:60-64`).
- **Compromis** : la mesure peut montrer que la copie finale (`toByteArray`) reste ; elle est alors consignée.
- **ADR** : non : décision locale.

## Risques

- R-19 : plusieurs récupérations simultanées hors place multiplient la mémoire des octets reçus (8 Mio chacune, plus la copie) → borne par compte, mesure D4 ; borne globale seulement si la mesure la justifie (Q-4) ; mise à jour du registre.
- Concurrence avec le changement `unifier-frontieres-erreur` sur les mêmes méthodes → intégrer l'un après l'autre et rejouer les tests d'EXP-24.

## Écarts code / tests / specs / documentation

- La fiche décrit une place qui couvre récupération, lecture et enregistrement [EXISTANT] ; cible : analyse seule (WEB-09).
- `CollecteSimultaneeTest` vérifie l'exclusion, pas l'équité entre comptes (constat AUD-SEC-41).
- `TransportEpingleTest.contenuDecompresseTropVolumineuxRefuse` ne couvre qu'un petit gzip qui dépasse une fois décompressé.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| WEB-09-S1 | intégration (serveur local lent) | `signal/web/CollecteSimultaneeTest` : compte A en récupération lente, ajout de B servi sans 503 | à écrire (échoue avant D2) |
| WEB-09-S2, S3 | intégration (REST) | test de `VeilleWebResource` : seconde demande de A refusée sans requête émise ; admise après la fin de la première | à écrire |
| WEB-09-S4 | intégration | `signal/web/CollecteSimultaneeTest` : passage planifié pendant une récupération lente | à écrire |
| WEB-10-S1 | intégration (transport) | `ingestion/web/ContenuVolumineuxTest` : gzip de données aléatoires de plus de 8 Mio compressés → `CONTENU_TROP_VOLUMINEUX` | à écrire (échoue avant D3 avec `ERREUR_RESEAU`) |
| WEB-10-S2 | intégration | `signal/web/CollecteWebTest` ou test de l'ajout : refus 400 `CONTENU_TROP_VOLUMINEUX` | à écrire |
| WEB-10-S3 | intégration (transport) | coupure de connexion sous la borne → `ERREUR_RESEAU` | existant à vérifier, sinon à écrire |
| Critère mémoire | mesure | fichier daté sous `e2e/resultats/performance/`, résumé dans R-19 | à faire |

## Documentation durable impactée

- `/docs/specifications/veille-rss-web.md` : règle des places (récupération hors place, borne par compte), motif d'un corps coupé, erreurs (nouveau refus), qualités mesurables (mesure du tas), questions (Q-1, Q-3, Q-4 tranchées ; Q-2 rattachée à la mesure), diagramme comportemental de la demande.
- `/docs/specifications/profil-artiste.md` : la collecte d'une source occupe la place pour la seule analyse.
- arc42 §8.3 (veille RSS/Atom et pages surveillées) et §8.5 (inventaire : lignes de `CollecteWeb` et `CollecteOpportunites`).
- `/docs/architecture/risks/register.md` : R-19 (restes levés, mesure).
- Inventaire `/docs/architecture/diagrams/README.md` si un diagramme de fiche est ajouté.

## Questions ouvertes

Q-1 à Q-4 sont tranchées [DÉCISION — décision du porteur du projet, 2026-12-05] : refus 409 `ANALYSE_EN_COURS` sans `Retry-After` (WEB-09-S2), places inchangées sauf hausse soumise au porteur si la mesure la permet, aucune borne globale des récupérations hors place tant que la mesure ne la justifie pas. Q-2 (borne par compte dans un passage planifié) : pas de borne, confirmée par le porteur le 2026-12-07 au vu de la mesure de la tâche 3.3.

## Écarts de réalisation

- La borne par compte est `signal.analyse.DemandesParCompte`, à côté de `PlacesAnalyse`, et non dans `signal.web` : elle porte sur la capacité d'analyse, et les trois consommateurs (`CollecteWeb`, `SourcesWeb`, `CollecteOpportunites`) dépendent déjà de ce paquet. Elle est appelée par `SourcesWeb.creer` et par `CollecteWeb.collecter(source, compte)`.
- Le refus par compte est une `RegleViolee` (409), comme `COLLECTE_EN_COURS` : il n'est pas inscrit au journal des refus d'accès, comme `ANALYSES_OCCUPEES` (ce n'est pas un refus d'accès) ; il est inscrit au journal applicatif. La proposition d'une inscription au journal des refus n'est pas retenue.
- Le contenu d'un ajout est lu une seule fois, sous la place, avant l'insertion de la source ; `CollecteWeb.premiereCollecte` enregistre cette lecture. Aucune source n'existe donc pendant la lecture, et un contenu qui arrêterait le processus à la lecture n'a laissé aucune source à reprendre.
- Une demande refusée faute de place après la récupération a déjà émis sa requête : le contenu reçu est abandonné (D2). La source, avancée d'une fréquence avant sa récupération pour la sûreté du processus (R-19), retrouve la prochaine collecte lue avant ce report (`StockActualites.prochaineCollecte`, `retablir`), sous la réservation de la source, à la demande comme au passage planifié : elle garde son rang et la fiche reste vraie.
- Le passage planifié contrôle l'échéance d'une source avant sa récupération et non plus sous le verrou de collecte ; la réservation est locale au processus, comme la borne par compte. Avec deux instances du serveur, la même source pourrait être récupérée deux fois ; l'enregistrement reste sous le verrou de la source et l'empreinte évite tout doublon.
- Le corps non compressé est lu dans un tableau de la taille annoncée par le tampon du transport, une seule fois ; un corps compressé grandit par doublement puis est copié à sa taille exacte (D4, compromis consigné).

