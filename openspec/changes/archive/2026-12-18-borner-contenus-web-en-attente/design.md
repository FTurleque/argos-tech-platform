# Conception : borner le nombre de contenus web tenus en mémoire

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : complète — borne de concurrence partagée par quatre flux de collecte, ordre des bornes et mesure de mémoire.

[DÉCISION — porteur du projet, 2026-12-16] Une des trois places est réservée à la collecte planifiée de la veille web : [`reserver-place-collecte-planifiee`](/openspec/changes/reserver-place-collecte-planifiee/design.md) remplace ici la communauté des trois jetons, D3, DC-2 et les scénarios de WEB-12.

## Contexte technique

- Une collecte de la veille web réserve la source, la reporte d'une fréquence, récupère le contenu hors de toute place (`recuperateur.recuperer`), puis le lit sous une place d'analyse et l'enregistre sous le verrou de la source [EXISTANT — `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java:261-270`, `:272-280`, `:328-330`]. L'ajout d'une source suit le même ordre sans verrou avant l'insertion [EXISTANT — `signal/web/SourcesWeb.java:114-116`] ; la collecte des sources d'un profil et celle des flux des médias aussi [EXISTANT — `signal/opportunite/CollecteOpportunites.java:189-190` ; `entites/CollecteEntites.java:129-130`].
- `PlacesAnalyse` tient un sémaphore équitable d'une place (`argos.veille-web.analyses-simultanees-max=1`), attendue 20 s au plus (`argos.veille-web.analyses-attente-max=PT20S`), puis lève `AnalysesOccupees` [EXISTANT — `signal/analyse/PlacesAnalyse.java:28-64` ; `application.properties:216-219`].
- `RecuperateurWeb.lireBorne` copie la réponse dans un tableau qui grandit jusqu'à la taille maximale (8 Mio) : les octets sont en mémoire dès la réception [EXISTANT — `ingestion/web/RecuperateurWeb.java:237-257`].
- `DemandesParCompte` admet au plus une demande à la demande par compte (WEB-09) ; les passages planifiés n'ont pas de borne de compte [EXISTANT — `signal/analyse/DemandesParCompte.java:38-49`].
- Rien ne borne donc le nombre de contenus tenus : une demande par compte, plus un par passage planifié en cours (veille web, sources d'un profil, flux des médias).

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| WEB-12 | D1 à D4 ; Traitements et interactions ; Performance et stratégie de mesure | DC-1, DC-2 |

## Objectifs et non-objectifs

**Objectifs :**
- Le nombre de contenus web en mémoire ne dépasse jamais 3, quel que soit le nombre de comptes.
- Un refus ne coûte ni requête sortante, ni écriture, ni attente.
- WEB-09 reste vrai tant que moins de trois récupérations lentes sont en cours.

**Non-objectifs :**
- Changer le nombre de places d'analyse, leur attente, la taille ou le délai d'une récupération.
- Borner la mémoire de l'analyse elle-même (déjà bornée par la place unique, R-19).
- Répartir les jetons par flux (la réservation d'une place au passage planifié relève de `reserver-place-collecte-planifiee`).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `signal` — `signal.analyse` (nouvelle classe `ContenusEnMemoire`, nom proposé) | compter les contenus tenus, refuser sans attente au-delà de la borne | attendre un jeton, être pris sous le verrou d'une source ou depuis un travail qui tient déjà un jeton | nouveau |
| `signal` — `signal.web` (`CollecteWeb`, `SourcesWeb`) | prendre le jeton avant le report et la récupération, le rendre après la lecture | prendre le jeton avant la borne du compte et la réservation de la source | modifié |
| `signal` — `signal.opportunite` (`CollecteOpportunites`) | prendre le jeton autour de la récupération et de la lecture | — | modifié |
| `entites` (`CollecteEntites`) | prendre le jeton autour de la récupération et de la lecture d'un flux de média | dépendre d'autre chose que `signal.analyse` (arête existante, arc42 §5) | modifié |
| `source-ingestion` (`RecuperateurWeb`) | inchangé | connaître le jeton | existant |
| `API & Security` (`GestionErreurs`) | inchangé : 503 `ANALYSES_OCCUPEES` et `Retry-After` | journaliser le refus comme un refus d'accès | existant |

## Modèle de domaine et invariants

Non applicable pour le modèle (aucune entité persistée). Invariants testables :
- INV-1 : à tout instant, le nombre de jetons tenus est compris entre 0 et `argos.veille-web.contenus-en-memoire-max` (3).
- INV-2 : aucune requête vers l'adresse d'une source n'est émise sans jeton tenu par le travail qui l'émet.
- INV-3 : le jeton est rendu à la fin de la lecture, en succès comme en échec (refus de récupération, `AnalysesOccupees`, erreur imprévue) ; aucun jeton ne survit à son travail.
- INV-4 : un refus faute de jeton ne modifie aucune ligne (`source_web`, `source_profil`, `media_article`) et n'émet aucune requête.
- INV-5 : `contenus-en-memoire-max` ≥ `analyses-simultanees-max` ; sinon le serveur refuse de démarrer (D4).

## Traitements et interactions

### DC-1 — Ordre des bornes d'une collecte à la demande

Question : dans quel ordre une collecte à la demande prend-elle la borne du compte, la source, le jeton de contenu, la place d'analyse et le verrou ? Type : diagramme de séquence UML. Vue cible. Concerne WEB-12 (S1, S2, S4, S6).

```mermaid
sequenceDiagram
    actor Utilisateur
    participant Api as VeilleWebResource
    participant Collecte as CollecteWeb
    participant Jetons as ContenusEnMemoire
    participant Recup as RecuperateurWeb
    participant Places as PlacesAnalyse
    participant Stock as StockActualites
    Utilisateur->>Api: POST collectes
    Api->>Api: limite de débit du compte
    Api->>Collecte: collecter(source, compte)
    Note over Collecte: borne du compte puis réservation de la source (WEB-09)
    Collecte->>Jetons: tenir(travail), sans attente
    alt trois contenus déjà tenus
        Jetons-->>Api: 503 ANALYSES_OCCUPEES, Retry-After, sans requête ni écriture
    else jeton obtenu
        Collecte->>Stock: prochaine collecte avancée d'une fréquence
        Collecte->>Recup: récupérer (10 s, 8 Mio)
        Recup-->>Collecte: contenu reçu ou refus typé
        Collecte->>Places: occuper(lecture du contenu)
        alt aucune place en 20 s
            Places-->>Collecte: AnalysesOccupees
            Collecte->>Stock: prochaine collecte rétablie
            Jetons-->>Collecte: jeton rendu
            Collecte-->>Api: 503 ANALYSES_OCCUPEES
        else place obtenue
            Places-->>Collecte: lecture, place rendue
            Jetons-->>Collecte: jeton rendu, octets reçus abandonnés
            Collecte->>Stock: verrou de la source, enregistrement, verrou rendu
            Collecte-->>Api: rapport
        end
    end
```

Explication : le jeton se prend après la borne du compte et la réservation de la source, pour qu'une demande déjà refusée par WEB-09 ou par `COLLECTE_EN_COURS` n'en consomme pas, et avant le report de la source, pour qu'un refus ne la modifie pas. Il couvre la réception, l'attente de la place et la lecture ; il est rendu avant l'enregistrement, qui ne lit que le résultat de la lecture. L'ajout d'une source suit le même ordre, sans report ni verrou avant l'insertion.

### DC-2 — Passage planifié de la veille web sans jeton libre

Question : que fait le passage planifié quand trois contenus sont tenus ? Type : organigramme (flowchart). Vue cible. Concerne WEB-12-S3.

```mermaid
flowchart TD
    A["Source échue suivante du passage"] --> B{"Durée du passage dépassée ?"}
    B -->|oui| F["Fin du passage : sources restantes reprises au suivant"]
    B -->|non| C{"Source réservée ou verrouillée ailleurs ?"}
    C -->|oui| A
    C -->|non| D{"Jeton de contenu libre ?"}
    D -->|non| G["Source laissée échue, état inchangé, refus journalisé"]
    G --> F
    D -->|oui| E["Report, récupération, lecture sous place, enregistrement"]
    E --> A
```

Explication : un refus faute de jeton arrête le passage, comme l'échéance de sa durée, au lieu de parcourir les 200 sources du passage avec autant de lectures en base inutiles ; la cadence (5 min) reprend les sources échues.

## États et transitions

Non applicable — aucun état de source n'est ajouté ; un refus laisse l'état inchangé.

## Contrats d'interface

Non applicable — aucun contrat REST, MCP ou IPC ne change : `POST` d'ajout d'une source et de collecte à la demande rendent déjà 503 `ANALYSES_OCCUPEES` avec `Retry-After` (`api/GestionErreurs.java:94-100`) ; le délai indiqué reste celui de l'attente d'une place (20 s, D1).

## Persistance et intégrité

Non applicable — aucune donnée ni migration.

## Transactions, concurrence et idempotence

- Le jeton est un sémaphore de `contenus-en-memoire-max` permis, pris par `tryAcquire()` sans délai et rendu dans un bloc `finally` (INV-3).
- Ordre de prise, toujours le même : limite de débit → borne du compte (`DemandesParCompte`) → réservation de la source → jeton → place d'analyse ; le verrou de la source n'est pris qu'après le rendu du jeton. Aucun cycle d'attente n'est possible : le jeton ne s'attend pas.
- Le jeton ne se prend pas depuis un travail qui en tient déjà un (la première collecte d'une source ajoutée réutilise la lecture déjà faite, `CollecteWeb.premiereCollecte`, sans nouvelle récupération).
- La borne vaut pour un processus du serveur, comme la place d'analyse et la borne du compte.

## Sécurité et isolation

- La borne retire la voie d'épuisement du tas par de nombreux comptes simultanés (R-19) ; un compte ne peut tenir qu'un jeton (WEB-09), donc trois comptes au moins sont nécessaires pour occuper toute la borne.
- Le refus ne révèle rien des autres comptes : même message que l'attente de place dépassée.

## Gestion des erreurs et reprise

- À la demande : 503 `ANALYSES_OCCUPEES`, la source inchangée ; l'utilisateur réessaie après `Retry-After`.
- Passage planifié de la veille web : source laissée échue, passage arrêté (D3), repris à la cadence suivante.
- Collecte des sources d'un profil, des flux des médias : le refus emprunte le traitement existant d'`AnalysesOccupees` (rapport au motif `ANALYSES_OCCUPEES`, état inchangé), puis l'élément suivant est tenté [EXISTANT — `CollecteOpportunites.java:166-168`, `CollecteEntites.java:132-134`].
- Arrêt du processus : les jetons sont en mémoire et repartent de zéro au démarrage.
- Ajout d'une source quand les trois jetons sont tenus : seule la forme de l'adresse est contrôlée avant le jeton ; une adresse dont la résolution donne une adresse interdite reçoit 503 au lieu de 400, et le contrôle SSRF s'applique au nouvel essai, avant toute connexion [DÉCISION — session d'implémentation, 2026-12-15].

## Observabilité

- Refus journalisé au niveau INFO, avec la source ou le compte, sans l'adresse complète, comme les refus d'`AnalysesOccupees` existants.
- Aucune métrique nouvelle [PROPOSITION] : le nombre de jetons tenus est lu par les tests (accesseur de paquet) ; une jauge Micrometer pourra suivre si la mesure sur le NAS le demande.

## Performance et stratégie de mesure

- Borne mémoire visée : 3 × 8 Mio d'octets reçus, plus leurs copies de décodage (environ 3,1 copies pour un corps gzip, R-19), au lieu de N comptes × 8 Mio.
- Mesure [DÉCISION — consigne du porteur du projet, 2026-12-15] : 20 comptes ajoutent ou collectent en même temps une source simulée (`testsupport.StubServer`) servant 8 Mio, dont la réponse est retenue pour que les demandes se chevauchent ; on relève le nombre maximal de jetons tenus, le nombre de demandes refusées, le pic du tas utilisé après chaque collecte de mémoire (`MemoryPoolMXBean.getPeakUsage`, remis à zéro avant la mesure), dans les conditions de la mesure du 2026-12-04 (JRE 17, collecteur série, tas maximal de 616 Mio). La même mesure est faite avant le changement (branche de base) et après ; les deux résultats sont versionnés dans `e2e/resultats/performance/memoire-contenus-web-<date>.json` (modèle : `memoire-recuperation-web-2026-12-07.json`).
- Critère d'acceptation : au plus 3 jetons tenus à tout instant et aucun `OutOfMemoryError` ; aucun seuil chiffré de pic, le pic est consigné dans le rapport [DÉCISION — porteur du projet, 2026-12-15, Q-1].

## Compatibilité, migration et retour arrière

- Aucune migration. Déploiement : nouvelle image ; le réglage a une valeur par défaut (3).
- Retour arrière : revenir à l'image précédente ; ou, sans changer d'image, relever `ARGOS_VEILLE_WEB_CONTENUS_EN_MEMOIRE_MAX` (variable d'environnement de Quarkus) pour retrouver un comportement voisin de l'actuel.
- Compatibilité avec WEB-09 : WEB-09-S1 et S4 (une récupération lente) restent vrais ; avec trois récupérations lentes en cours, une quatrième demande est refusée par `ANALYSES_OCCUPEES`, ce qu'énonce WEB-12.

## Décisions, alternatives et compromis

### D1 — Jeton pris avant la réception, sans attente

- **Statut** : [DÉCISION] pour la borne et le refus (porteur du projet, 2026-12-15) ; [PROPOSITION] pour le moment de la prise et l'absence d'attente.
- **Choix** : le jeton se prend avant la requête vers l'adresse ; sans jeton libre, `AnalysesOccupees` est levée aussitôt, avec le délai conseillé de l'attente d'une place (20 s).
- **Justification** : les octets s'accumulent en mémoire pendant la réception (`lireBorne`) ; un jeton pris après la réception laisserait N réceptions simultanées sans borne. Le refus sans requête répond à « la récupération est refusée ». Une réception est bornée à 10 s : un serveur lent ne tient un jeton que ce temps.
- **Alternatives écartées** : jeton pris après la réception, contenu abandonné sans jeton — ne borne pas la mémoire des réceptions en cours ; attente d'un jeton — ajoute des fils en attente et retarde le refus que la décision demande.
- **Compromis** : trois serveurs lents de trois comptes occupent la borne jusqu'à 10 s par demande (+ 20 s d'attente de place au plus) ; des comptes qui renvoient leurs demandes la tiennent aussi longtemps qu'ils les renvoient, six demandes de 10 s par minute restant sous la limite de débit.
- **ADR** : non : décision locale au module `signal` (R-19).

### D2 — Jeton rendu à la fin de la lecture

- **Statut** : [PROPOSITION]
- **Choix** : un seul point d'entrée `ContenusEnMemoire.tenir(String travail, Supplier<T>)` englobe récupération et lecture et rend le résultat de la lecture ; les octets reçus ne sortent pas de ce travail.
- **Justification** : la lecture produit des objets bornés (éléments retenus copiés dans une liste propre, sans vue sur le flux lu : 100 au plus pour la veille web et les médias, 500 pour un profil ; instantané de page borné) ; l'enregistrement, sous le verrou de la source, n'a pas besoin des octets.
- **Alternatives écartées** : rendre le jeton après l'enregistrement — allonge sa tenue de la durée d'une transaction sans gain de mémoire.
- **Compromis** : les quatre appelants sont réécrits autour d'un même point d'entrée.
- **ADR** : non.

### D3 — Passage planifié arrêté au premier refus

- **Statut** : [PROPOSITION]
- **Choix** : dans `CollecteWeb.collecterSourcesEchues`, un refus faute de jeton termine le passage ; les sources restantes restent échues.
- **Justification** : un jeton libéré ne l'est pas en quelques millisecondes ; poursuivre ferait jusqu'à 200 séries de lectures en base pour rien. Même motif que l'échéance de la durée du passage.
- **Alternatives écartées** : continuer source par source — coût en base inutile ; attendre un jeton — contraire à D1.
- **Compromis** : des demandes à la demande continues pendant 5 minutes retardent le passage d'une cadence.
- **ADR** : non.

### D4 — Réglage dédié, contrôlé au démarrage

- **Statut** : [PROPOSITION]
- **Choix** : `argos.veille-web.contenus-en-memoire-max=3` (valeur de la décision), distinct de `analyses-simultanees-max` ; le démarrage échoue si la valeur est inférieure au nombre de places (INV-5).
- **Justification** : la décision fixe un total (« la place unique plus deux en attente ») ; un réglage explicite garde la valeur lisible et ajustable après la mesure sur le NAS.
- **Alternatives écartées** : valeur dérivée (`places + 2`) — cache la décision dans le code.
- **Compromis** : deux réglages à tenir cohérents, gardés par INV-5.
- **ADR** : non.

## Risques

- Des comptes aux sources lentes occupent les places ouvertes aux demandes pendant au plus 30 s par demande, et aussi longtemps qu'ils les renvoient → message 503 explicite avec `Retry-After` ; le passage planifié de la veille web a sa place réservée (`reserver-place-collecte-planifiee`) ; R-19 le consigne.
- Les collectes d'un profil et des médias partagent les places ouvertes avec les demandes → reprises à la collecte suivante.
- Le registre des risques porte R-19 : `/docs/architecture/risks/register.md`.

## Écarts code / tests / specs / documentation

- R-19 (`register.md:25`) consigne l'absence de borne globale ; WEB-12 la crée : ligne à mettre à jour.
- `PlacesAnalyse.java:13-24` et la fiche `veille-rss-web` (DF-WEB-2) décrivent une récupération qui ne tient rien : à mettre à jour avec le jeton.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| WEB-12 (INV-1, INV-3, INV-5) | unitaire | `signal/analyse/ContenusEnMemoireTest` (nom proposé) : quatrième prise refusée sans attente, jeton rendu en succès et en échec, démarrage refusé si la borne est sous le nombre de places | à écrire |
| WEB-12-S1, S2, S6 | intégration Quarkus | `signal/web/ContenusEnMemoireVeilleWebTest` (nom proposé), modèle `CapaciteAnalyseParCompteTest` : sources lentes du `StubServer`, aucune requête reçue par le stub après le refus | à écrire |
| WEB-12-S3 | intégration Quarkus | même classe : passage planifié avec trois jetons tenus, sources échues inchangées, passage suivant | à écrire |
| WEB-12-S4 | intégration Quarkus | même classe : jeton rendu après succès, `CONTENU_TROP_VOLUMINEUX` et attente de place dépassée | à écrire |
| WEB-12-S5 | intégration Quarkus | `entites/CollecteEntitesTest`, `chain/ProfilArtisteTest` : rapport `ANALYSES_OCCUPEES`, état inchangé | à écrire |
| WEB-12-S7 | mesure | 20 comptes, sources de 8 Mio, avant et après ; rapport `e2e/resultats/performance/memoire-contenus-web-<date>.json` | à réaliser |
| WEB-09 (non-régression) | intégration Quarkus | `CapaciteAnalyseParCompteTest`, `CollecteSimultaneeTest`, `DemandesParCompteTest`, `PlacesAnalyseTest` verts | à exécuter |

## Documentation durable impactée

- `/docs/specifications/veille-rss-web.md` : règle « Interprétations introduites », DF-WEB-2 (ordre des bornes), critères d'acceptation, en-tête (changement).
- `/docs/specifications/profil-artiste.md`, `/docs/specifications/entites-suivies.md` : mention du jeton de contenu commun.
- `/docs/architecture/arc42/08-concepts-transverses.md` : concept « tas » (§8.3) et tableau des frontières d'erreur (collectes du profil, de la veille web, des médias).
- `/docs/architecture/risks/register.md` : R-19 (mesures, restes, tests, mesure du jour).
- `argos-server/src/main/resources/application.properties` : commentaire du réglage.
- Inventaire des diagrammes : DF-WEB-2 est modifié, aucun diagramme d'architecture ajouté.

## Questions ouvertes

Aucune. Q-1 (proposal.md, « Questions ») a sa réponse : aucun seuil chiffré propre, au plus 3 contenus tenus et aucun `OutOfMemoryError`, pic consigné [DÉCISION — porteur du projet, 2026-12-15].
