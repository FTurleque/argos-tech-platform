# Conception : mutualiser les clients des sources externes

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : complète — socle partagé par trois sources du module `source-ingestion`, règle d'architecture nouvelle, deux exigences (ENT-19, ENT-20) et une jauge ; aucun modèle de données ni contrat externe ne change.

## Contexte technique

- Chaque source porte quatre classes de même forme : un état de santé `@ApplicationScoped` (dernière réussite, dernier motif d'erreur, échecs consécutifs, méthodes `synchronized`), une exception à motif et `reessayerApres`, un contrôle d'exploitation `@HealthGroup(SanteDetaillee.GROUPE)` toujours `UP` (`non-configure`, `degrade` à partir de 3 échecs consécutifs, `nominal`), et un client qui envoie par `ClientsHttp`, lit le corps par `LectureBornee` et traduit délai, panne, interruption et dépassement de taille en motif [EXISTANT — `ingestion/tmdb/`, `ingestion/musicbrainz/`, `ingestion/francetravail/`, voir proposal.md « Sources et preuves »].
- Les trois clients ne lisent le corps que pour un statut 200 ; une absence (404) compte comme une réussite de la source (TMDB, MusicBrainz) ou rend une liste vide (France Travail) ; un échec local, sans requête partie (clé, contact ou configuration absents, débit local, file pleine), ne touche pas l'état [EXISTANT — `ClientTmdb.java:142-165`, `ClientMusicBrainz.java:212-230`, `ClientMarcheTravail.java:96-110`].
- TMDB et France Travail refusent tout de suite un appel au-delà de leur débit local (`ingestion.tmdb.LimiteurDebit`, jetons par seconde) ; MusicBrainz fait attendre chaque requête dans une file équitable à une requête par `intervalle` [EXISTANT — `ClientTmdb.java:146-148`, `ClientMarcheTravail.java:137-141`, `ClientMusicBrainz.java:314-352`].
- `CollecteMusique` parcourt toutes les entités suivies par `PassageCollecte.parcourir`, qui ne s'arrête que sur une interruption (limite de débit, refus, contact absent) [EXISTANT — `entites/CollecteMusique.java:99-107`, `:132-144` ; `entites/PassageCollecte.java:35-46`]. `CollecteWeb` borne son passage par une échéance relue à chaque source [EXISTANT — `signal/web/CollecteWeb.java:139-147`].

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ENT-19 | D3 ; « Sécurité et isolation » ; RS-4 | DC-1 |
| ENT-20 | D4 ; « Traitements et interactions » ; « Observabilité » ; RS-5, RS-6 | DC-3 |
| AUD-QUA-42 (sans exigence) | D1 ; « Composants impactés » ; RS-1, RS-2 | DC-1 |
| AUD-QUA-43 (sans exigence) | D2 ; RS-3 | DC-2 |

## Objectifs et non-objectifs

**Objectifs :**
- Écrire une seule fois l'état de santé, l'erreur à motif, le contrôle d'exploitation, l'appel borné et le suivi de l'état autour d'un appel ; une quatrième source s'écrit sans les recopier.
- Aucun paquet de source d'`io.argos.ingestion` ne dépend d'un autre, et une règle d'architecture le garde.
- Une adresse de source TMDB ou MusicBrainz en http distant empêche le démarrage (ENT-19).
- Un passage MusicBrainz a un budget de temps et son retard se lit dans une jauge (ENT-20).

**Non-objectifs :**
- Changer un motif, une clé du contrôle d'exploitation, un message d'erreur ou un journal des trois sources.
- Unifier le classement des statuts HTTP : il reste propre à chaque source.
- Remplacer la file de MusicBrainz par le limiteur à jetons (D2).
- Porter les sources d'avis, des forges ou de la veille web sur ce socle.
- Plafonner la durée de la collecte des sorties TMDB.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `source-ingestion` — socle (`io.argos.ingestion`) | état de santé générique, erreur à motif, contrôle d'exploitation, appel borné, suivi de l'état, débit sortant par seconde, contrôle d'adresse https | connaître une source, une clé, un contact ou un jeton ; construire un client HTTP ailleurs que par `ClientsHttp` | nouveau |
| `source-ingestion` — TMDB (`io.argos.ingestion.tmdb`) | clé en en-tête, chemins, classement des statuts, décodage (`LecteurTmdb`) | dépendre d'un autre paquet de source | modifié |
| `source-ingestion` — MusicBrainz (`io.argos.ingestion.musicbrainz`) | `User-Agent` avec contact, file à une requête par seconde, reprises sur 503 et 429, redirection d'un identifiant fusionné, cache, décodage | dépendre d'un autre paquet de source ; contourner la file | modifié |
| `source-ingestion` — France Travail (`io.argos.ingestion.francetravail`) | jeton OAuth2, ressources configurées, contrôle du métier et du territoire, classement des statuts, décodage | dépendre d'un autre paquet de source ; écrire un métier ou un territoire dans un message | modifié |
| `entites` (`io.argos.entites`) | échéance du passage MusicBrainz, rapport d'arrêt, jauge du retard | ouvrir une transaction autour d'un appel réseau ; nommer un compte dans une métrique | modifié |

### DC-1 — Socle commun des sources externes (cible)

Question : quelles classes portent ce qui est commun, et que garde chaque source ? Type : UML, diagramme de classes. Cible. Concerne AUD-QUA-42, AUD-QUA-43, ENT-19. Noms indicatifs [PROPOSITION].

```mermaid
classDiagram
    class EtatSource~M~ {
        <<abstract>>
        +reussite(instant)
        +echec(motif)
        +derniereReussite() Optional
        +derniereErreur() Optional
        +echecsConsecutifs() int
    }
    class ErreurSource {
        <<abstract>>
        +motif() MotifSource
        +reessayerApres() Duration
    }
    class MotifSource {
        <<interface>>
        +nature() NatureEchec
    }
    class NatureEchec {
        <<enumeration>>
        LOCAL
        ABSENCE
        ECHEC
    }
    class SanteSource {
        +reponse(nom, configure, etat) HealthCheckResponseBuilder
    }
    class AppelBorne {
        +envoyer(client, requete, tailleMax) ReponseBornee
    }
    class DebitSortant {
        +prendre() boolean
    }
    class AdresseSource {
        +exigerAdresseSure(propriete, valeur) String
    }
    class EtatTmdb
    class EtatMusicBrainz {
        +reponseLimitee()
        +reponses503() long
    }
    class EtatMarcheTravail
    class ErreurTmdb
    class ErreurMusicBrainz
    class ErreurMarcheTravail
    EtatSource <|-- EtatTmdb
    EtatSource <|-- EtatMusicBrainz
    EtatSource <|-- EtatMarcheTravail
    ErreurSource <|-- ErreurTmdb
    ErreurSource <|-- ErreurMusicBrainz
    ErreurSource <|-- ErreurMarcheTravail
    ErreurSource --> MotifSource
    MotifSource --> NatureEchec
    SanteSource ..> EtatSource
    ClientTmdb ..> DebitSortant
    ClientMarcheTravail ..> DebitSortant
    ClientTmdb ..> AppelBorne
    ClientMusicBrainz ..> AppelBorne
    ClientMarcheTravail ..> AppelBorne
    ClientTmdb ..> AdresseSource
    ParametresMusicBrainz ..> AdresseSource
    ParametresMarcheTravail ..> AdresseSource
```

Explication : les classes du haut vivent à la racine d'`io.argos.ingestion` ; chaque source garde son état (`EtatMusicBrainz` ajoute le décompte des réponses 503 et 429), son exception et son énumération de motifs, qui implémente `MotifSource` et dit la nature de chaque motif : `LOCAL` (aucune requête partie : `CLE_ABSENTE`, `DEBIT_LOCAL`, `CONTACT_ABSENT`, `FILE_PLEINE`, `NON_CONFIGUREE`), `ABSENCE` (404 : `INTROUVABLE`), `ECHEC` (tous les autres). `AppelBorne` rend le statut, les en-têtes et, pour un 200 seulement, le corps lu sous la taille maximale ; il traduit délai, panne, interruption et dépassement en une catégorie que la source change en son propre motif. `SanteSource` construit la réponse commune ; `SanteMusicBrainz` y ajoute `reponses-limitees`.

## Modèle de domaine et invariants

Invariants vérifiables :
- RS-1 : pour chaque source, les noms de motifs, le nom du contrôle d'exploitation, ses clés (`etat`, `derniere-reponse`, `derniere-erreur`, `echecs-consecutifs`, et `reponses-limitees` pour MusicBrainz) et leurs valeurs sont ceux d'avant le changement ; les tests `ClientTmdbTest`, `ClientMusicBrainzTest`, `ClientMarcheTravailTest`, `SanteTmdbTest`, `SanteMusicBrainzTest`, `SanteMarcheTravailTest`, `ParametresMarcheTravailTest`, `CollecteSortiesTest`, `CollecteMusiqueTest` passent sans modification d'assertion.
- RS-2 : un motif de nature `LOCAL` ne modifie pas l'état de santé ; un motif `ABSENCE` compte comme une réussite ; un motif `ECHEC` incrémente les échecs consécutifs et est journalisé.
- RS-3 : aucune classe d'un paquet `io.argos.ingestion.<source>` ne dépend d'une classe d'un autre paquet `io.argos.ingestion.<autre>` ; seule la racine `io.argos.ingestion` est partagée.
- RS-4 : `argos.entites.tmdb.url`, `argos.entites.musicbrainz.url`, `argos.emploi.francetravail.url` et `argos.emploi.francetravail.url-jeton` sont contrôlées par la même méthode, au démarrage.
- RS-5 : aucune entité n'est commencée par un passage MusicBrainz à un instant postérieur ou égal à son échéance ; l'entité en cours à l'échéance va au bout.
- RS-6 : à la fin d'un passage effectif, la jauge vaut le nombre d'entités de la liste du passage qui n'ont pas été commencées, quel que soit le motif d'arrêt (échéance, limite de débit, refus) ; elle vaut 0 quand le passage va au bout.

## Traitements et interactions

### DC-2 — Dépendances entre paquets de source (avant et cible)

Question : quelles arêtes internes à `source-ingestion` changent ? Type : organigramme (flowchart, vue de paquets). Existant (pointillé) et cible (plein). Concerne AUD-QUA-43.

```mermaid
flowchart LR
    FT[ingestion.francetravail] -.->|avant : LimiteurDebit| TMDB[ingestion.tmdb]
    FT -->|cible : DebitSortant, AppelBorne, EtatSource| RACINE[ingestion]
    TMDB -->|cible : DebitSortant, AppelBorne, EtatSource| RACINE
    MB[ingestion.musicbrainz] -->|RetryPolicy, Sleeper et cible : AppelBorne, EtatSource| RACINE
    RACINE --> HTTP[commun.http]
```

Explication : l'arête pointillée disparaît ; chaque paquet de source ne dépend que de la racine d'`ingestion` et de `commun`. Aucune entrée de la table `ALLOWED` de `ModuleBoundariesTest` ne change : les arêtes sont internes au module, d'où la règle RS-3 (D2).

### DC-3 — Passage de collecte MusicBrainz borné (cible)

Question : où se décide l'arrêt d'un passage, et que voit l'exploitant ? Type : UML, séquence. Cible. Concerne ENT-20, ENT-17.

```mermaid
sequenceDiagram
    participant TACHE as Tâche entites-collecte-musique
    participant COL as CollecteMusique
    participant PAS as PassageCollecte
    participant CLI as ClientMusicBrainz
    participant JAU as Jauge du retard
    TACHE->>COL: passage planifié
    COL->>COL: échéance = début + duree-max-passage
    COL->>PAS: parcourir les entités suivies, moins récemment lues d'abord
    loop chaque entité
        alt échéance atteinte avant l'entité
            PAS-->>COL: arrêt, motif DUREE_MAX_PASSAGE
        else avant l'échéance
            PAS->>CLI: identité, parutions, éditions, crédits
            CLI-->>PAS: réponses à une requête par seconde
        end
    end
    COL->>JAU: entités non commencées
    COL-->>TACHE: rapport avec motif d'arrêt
```

Explication : l'échéance est relue par l'horloge injectée avant chaque entité, comme dans `CollecteWeb` ; une entité commencée n'est pas interrompue (RS-5), ce qui borne le dépassement à la durée d'une entité (au pire environ 71 requêtes, une par seconde, plus les reprises sur 503). Les entités restantes gardent leur date de dernière collecte et passent les premières au passage suivant (ordre de `CollecteMusique.java:110-117`), ce qui tient ENT-17-S2 : aucune n'est sautée.

## États et transitions

Non applicable — aucun cycle de vie persistant introduit ; le passage garde ses états en mémoire (en cours, interrompu).

## Contrats d'interface

Aucun contrat REST, MCP, IHM ni IPC ne change (instantané `argos-ui/src/api/openapi.json` inchangé). Contrats d'exploitation :

| Élément | Valeur |
|---|---|
| Contrôles d'exploitation | `source-tmdb`, `source-musicbrainz`, `source-marche-travail` : nom, clés et valeurs inchangés (RS-1) |
| Propriété nouvelle | `argos.entites.musicbrainz.duree-max-passage`, durée ISO-8601, `PT1H` dans `application.properties` [DÉCISION — porteur du projet, 2026-12-15] ; aucune variable `ARGOS_*` dans `compose.yaml`, `.env.example` ni le guide, comme `argos.veille-web.duree-max-passage` |
| Métrique nouvelle | jauge `argos_musicbrainz_collecte_restantes` (nom indicatif), sans étiquette [PROPOSITION] ; elle compte les artistes et les labels suivis que le dernier passage n'a pas commencés, 0 quand le passage va au bout [DÉCISION — porteur du projet, 2026-12-15, Q-1] |
| Motif d'arrêt nouveau | `DUREE_MAX_PASSAGE` dans le rapport de `CollecteMusique` et son journal (`interruption`) |
| Refus de démarrer | message `<propriété> : https attendu, http n'est admis que vers la machine locale` ou `<propriété> : adresse http ou https attendue`, sans l'adresse (forme de `ParametresMarcheTravail.java:133-137`) |

## Persistance et intégrité

Non applicable — aucune table ni requête modifiée ; `parutions_collectees_le` garde son rôle d'ordre de passage.

## Transactions, concurrence et idempotence

- Aucun appel réseau dans une transaction : inchangé (`StockMusique` écrit une entité lue en entier).
- `EtatSource` garde des méthodes `synchronized`, comme les trois états actuels. `DebitSortant` garde la synchronisation de `LimiteurDebit`.
- La tâche reste `concurrentExecution = SKIP` ; l'échéance (une heure) reste sous la cadence (six heures), donc un passage borné ne fait plus sauter le suivant.

## Sécurité et isolation

- ENT-19 : `AdresseSource.exigerAdresseSure` reprend la règle de `ParametresMarcheTravail.adresseConfiguree` : schéma `http` ou `https` et hôte présent, sinon refus ; `http` seulement si l'hôte est exactement `localhost`, `127.0.0.1` ou `[::1]` (`localhost.exemple.test` est refusé). Le contrôle s'applique que la source soit configurée ou non (clé ou contact absents), comme pour France Travail, et le message ne reprend pas l'adresse.
- Le jeton de lecture TMDB et le contact MusicBrainz ne partent plus que vers une adresse https ou la machine locale ; aucune redirection n'est suivie (`ClientsHttp`), sauf la redirection d'identifiant fusionné de MusicBrainz, limitée au même schéma, au même hôte et au même port (`ClientMusicBrainz.java:261-280`), donc en https.
- La jauge n'a aucune étiquette : ni compte, ni entité, ni adresse.

## Gestion des erreurs et reprise

- Les frontières d'erreur restent celles de `PassageCollecte.parcourir` (une erreur imprévue sur une entité est retenue, les suivantes continuent) ; l'arrêt pour échéance n'est pas une erreur : il pose le motif d'arrêt et laisse les entités restantes pour le passage suivant.
- Un refus de démarrer (ENT-19) est une `IllegalArgumentException` levée par le constructeur d'un bean `@Startup`, comme `CatalogueUnivers` : Quarkus arrête le démarrage et journalise le message.
- Les motifs d'erreur et leurs décisions (reporter, arrêter, renoncer) restent ceux de chaque source (RS-1).

## Observabilité

- Jauge du retard de collecte (RS-6) enregistrée par `CollecteMusique` dans le registre Micrometer, relevée à la fin de chaque passage effectif ; sans contact configuré, aucun passage n'a lieu et la jauge garde sa valeur (0 au démarrage). Elle compte les artistes et les labels suivis que le dernier passage n'a pas commencés, 0 quand le passage va au bout [DÉCISION — porteur du projet, 2026-12-15, Q-1].
- Journal du passage : `collecte des parutions : %d entités, %d échecs, interruption DUREE_MAX_PASSAGE`, et le nombre d'entités restantes, sur le modèle du journal de `CollecteWeb` (`passage de collecte web arrêté après …`).
- Les métriques `argos_musicbrainz_limitations_total` et `argos_musicbrainz_file`, absentes de la table d'arc42 §8.6, y sont ajoutées avec la jauge nouvelle.

## Performance et stratégie de mesure

- Cible : un passage MusicBrainz ne commence plus d'entité après une heure [DÉCISION — porteur du projet, 2026-12-15]. Mesure : test avec `HorlogeReglable` (avance de l'horloge pendant la collecte d'une entité simulée), pas de mesure contre MusicBrainz réel.
- Le socle n'ajoute aucune requête ni lecture ; la lecture bornée et les délais sont ceux d'avant.

## Compatibilité, migration et retour arrière

- Déploiement simple, sans migration. Une instance dont une adresse TMDB, MusicBrainz ou France Travail est en http vers un hôte distant ne démarre plus : corriger l'adresse (https) ou revenir à l'image précédente. Les valeurs livrées sont en https ; les variables France Travail sont vides par défaut.
- Retour arrière : `git revert` ; aucune donnée écrite par le changement.

## Décisions, alternatives et compromis

### D1 — Socle générique, motifs propres à chaque source

- **Statut** : [PROPOSITION] — action d'AUD-QUA-42.
- **Choix** : classes communes à la racine d'`io.argos.ingestion` (DC-1) ; chaque source garde son énumération de motifs, qui implémente `MotifSource` (nature `LOCAL`, `ABSENCE`, `ECHEC`), son exception (sous-classe d'`ErreurSource`, accesseur `motif()` typé par covariance), son état (sous-classe d'`EtatSource<M>`) et son contrôle d'exploitation (bean qui appelle `SanteSource`) ; le suivi de l'état autour d'un appel applique RS-2 une fois pour les trois sources.
- **Justification** : les noms de motifs sont visibles (clé `derniere-erreur`, rapports des collectes, journaux) et lus par le module `entites` (`CollecteMusique.java:133-137`) ; les garder évite tout changement de comportement et de contrat d'exploitation, tout en supprimant la recopie de structure.
- **Alternatives écartées** : une énumération unique de motifs pour les trois sources — chaque source accepterait des motifs qu'elle n'émet jamais et le `switch` exhaustif perdrait son sens ; une exception générique paramétrée par le motif — Java interdit une sous-classe générique de `Throwable` ; une seule classe de contrôle d'exploitation pour les trois — les noms et `reponses-limitees` imposent un bean par source.
- **Compromis** : trois petites sous-classes restent par source ; elles ne portent plus que leur nom et leurs motifs.
- **ADR** : non : décision locale au module `source-ingestion`, conforme à ADR-0039 (Accepté).

### D2 — `DebitSortant` pour TMDB et France Travail, file pour MusicBrainz

- **Statut** : [PROPOSITION] — action d'AUD-QUA-43, adaptée (proposal.md, « Écarts constatés »).
- **Choix** : déplacer `ingestion.tmdb.LimiteurDebit` à la racine d'`ingestion` sous le nom `DebitSortant`, à comportement constant (jetons par seconde, refus immédiat) ; TMDB et France Travail l'emploient ; MusicBrainz garde sa file. Règle d'architecture RS-3 (tranches `io.argos.ingestion.(*)..` sans dépendance mutuelle), prouvée contre une classe factice de `architecture/exemples`, à côté de `ClientsHttpCommunsTest`, qui reste la garde de la construction des clients.
- **Justification** : le nom distinct lève la confusion avec `commun.securite.LimiteurDebit` (fenêtre d'une minute par compte) ; la file de MusicBrainz fait attendre une collecte au lieu de la refuser, ce qu'ENT-17 exige (une requête par seconde pour l'instance, reprise sans perte).
- **Alternatives écartées** : brancher `DebitSortant` sur MusicBrainz — change ENT-17-S1 et ENT-17-S2 ; garder le limiteur dans `tmdb` et l'importer — couplage entre sources sans rapport, invisible pour `ModuleBoundariesTest` ; une règle limitée à France Travail et TMDB — une quatrième source y échapperait.
- **Compromis** : deux mécanismes de débit coexistent dans le module, chacun nommé par sa sémantique.
- **ADR** : non : décision locale.

### D3 — Contrôle d'adresse partagé, paramétrages créés au démarrage

- **Statut** : [DÉCISION — porteur du projet, 2026-12-15] — action d'AUD-SEC-44, exigence ENT-19.
- **Choix** : `AdresseSource.exigerAdresseSure(propriete, valeur)` porte la règle de `ParametresMarcheTravail.adresseConfiguree` ; `ClientTmdb` (ou un `ParametresTmdb` extrait sur le modèle de MusicBrainz), `ParametresMusicBrainz` et `ParametresMarcheTravail` l'appellent dans leur constructeur et portent `@Startup`, pour que le refus arrête le démarrage. Pour France Travail, le refus passe de la première collecte au démarrage.
- **Justification** : une seule règle pour trois sources ; « démarrage refusé » n'est vrai que si le bean est créé au démarrage (proposal.md, « Écarts constatés ») ; le modèle `@Startup` plus constructeur qui lève existe déjà (`CatalogueUnivers`).
- **Alternatives écartées** : contrôler l'adresse à chaque appel — l'erreur n'apparaît qu'à l'usage, la source reste silencieuse jusque-là ; un observateur de `StartupEvent` qui relit la configuration — duplique la lecture des propriétés ; laisser France Travail paresseux — deux comportements pour une même règle.
- **Compromis** : une adresse France Travail mal réglée empêche le démarrage alors que la fonction est inerte tant que l'accès n'est pas obtenu (`barometres-emploi`, tâche 1.1) ; les variables sont vides par défaut, donc sans effet sur une instance livrée. Le comportement est à signaler dans la fiche `profil-emploi`. Les autres contrôles de ces constructeurs arrêtent eux aussi le démarrage : contact MusicBrainz avec une parenthèse ou un caractère de contrôle, liste de ressources France Travail invalide ; le guide de mise à jour le signale.
- **ADR** : non : décision locale.

### D4 — Échéance du passage MusicBrainz dans `PassageCollecte`

- **Statut** : [PROPOSITION] — action d'AUD-PER-44 ; valeur `PT1H` : [DÉCISION — porteur du projet, 2026-12-15].
- **Choix** : `PassageCollecte.parcourir` reçoit une échéance facultative et l'horloge ; avant chaque entité, il arrête le passage (motif `DUREE_MAX_PASSAGE`) si l'échéance est atteinte et compte les entités non commencées. `CollecteMusique` lit `argos.entites.musicbrainz.duree-max-passage` et fixe l'échéance au début du passage ; `CollecteSorties` n'en passe pas et garde son comportement.
- **Justification** : même modèle que `argos.veille-web.duree-max-passage` ; l'ordre d'ancienneté existant reprend les entités restantes sans perte ; la jauge rend visible un retard qui ne l'est aujourd'hui que dans le journal.
- **Alternatives écartées** : borner le nombre d'entités par passage — ne borne pas la durée, qui dépend des pages et des 503 ; interrompre l'entité en cours — perdrait une lecture déjà payée en requêtes et compliquerait l'écriture en une transaction ; paralléliser — interdit par la limite d'une requête par seconde (ENT-17).
- **Compromis** : un passage peut dépasser son échéance de la durée d'une entité.
- **ADR** : non : décision locale.

## Risques

- Changement de comportement involontaire pendant la refonte → RS-1 : tests existants des trois sources et des deux collectes inchangés, relancés à chaque étape (tâches 1.3 à 1.5).
- Conflit avec `barometres-emploi` si sa tâche 1.1 modifie le client France Travail → ordre et rebase décrits dans proposal.md (« Impact », dépendances), tâche 6.1.
- Refus de démarrer en production à cause d'une adresse http déjà réglée → les adresses livrées sont en https ; note de version et guide d'exploitation (tâche 5.4).
- Jauge mal comprise → la description de la métrique dans arc42 §8.6 dit ce qu'elle compte : les entités non commencées par le dernier passage (Q-1).

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » : motifs différents d'une source à l'autre, contrôle d'adresse de France Travail exécuté à la première création du bean, action d'AUD-QUA-43 non applicable à MusicBrainz, métriques MusicBrainz absentes d'arc42 §8.6.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| RS-1 (AUD-QUA-42) | unitaire et intégration | tests existants des trois clients, des trois contrôles d'exploitation, de `ParametresMarcheTravailTest`, `CollecteSortiesTest`, `CollecteMusiqueTest`, `CollecteIndicateursTest`, sans modification d'assertion | à exécuter |
| RS-2 | unitaire | test du suivi de l'état : un motif par nature | à écrire |
| Socle (`DebitSortant`, `AppelBorne`, `SanteSource`, `AdresseSource`) | unitaire | tests des classes du socle (horloge réglable, serveur simulé) | à écrire |
| RS-3 (AUD-QUA-43) | architecture | règle ArchUnit nouvelle, échoue sur le code actuel (`francetravail` → `tmdb.LimiteurDebit`) et sur une classe factice | à écrire |
| ENT-19-S1 à S5 | unitaire | constructeurs de `ClientTmdb` (ou `ParametresTmdb`) et `ParametresMusicBrainz` : refus, message qui nomme la propriété sans l'adresse, http local admis | à écrire |
| ENT-19 (démarrage) | architecture | test qui vérifie `@Startup` sur les trois paramétrages de source | à écrire |
| ENT-20-S1 à S4 | intégration | `CollecteMusiqueTest` avec `HorlogeReglable` avancée par la réponse simulée d'une entité ; requêtes reçues par le serveur simulé ; valeur de la jauge lue dans le registre | à écrire |
| Non-régression globale | intégration | `mvn -B -f argos-server/pom.xml clean verify`, `archgate check` | à exécuter |

## Documentation durable impactée

- `/docs/specifications/entites-suivies.md` : en-tête (changement actif, ENT-19 et ENT-20), section « Musique » (règle d'échéance, jauge), « Qualités mesurables », question E-Q43 (partie https résolue par ENT-19), traçabilité.
- `/docs/specifications/README.md` : ligne `entites-suivies` (ENT-01 à ENT-20, changement actif cité).
- `/docs/specifications/profil-emploi.md` : refus de démarrer sur une adresse France Travail invalide (D3), sans modifier EMP-04 ni le changement `barometres-emploi`.
- `/docs/architecture/arc42/05-vue-blocs.md` : §5.4.5 et §5.4.6 (classes du socle dans `ingestion`, `DebitSortant`, règle RS-3).
- `/docs/architecture/arc42/08-concepts-transverses.md` : §8.5 (ligne `entites-collecte-musique` : échéance d'une heure), §8.6 (métriques MusicBrainz), paragraphe « Appels sortants » (socle, https des adresses de source).
- `/docs/architecture/diagrams/d-12-frontieres-confiance.md` : B13 et B14 (https exigé, http local seulement). Inventaire `/docs/architecture/diagrams/README.md` inchangé (aucun diagramme ajouté) ; DC-1 à DC-3 restent dans ce document.

## Questions ouvertes

Aucune. Q-1 (proposal.md, « Questions ») a sa réponse : la jauge compte les artistes et les labels suivis que le dernier passage n'a pas commencés, 0 quand le passage va au bout [DÉCISION — porteur du projet, 2026-12-15].
