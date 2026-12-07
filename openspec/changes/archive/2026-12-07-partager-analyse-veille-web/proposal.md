# Proposition : Partager la capacité d'analyse de la veille web entre les comptes et borner la mémoire d'une récupération

## Why — Pourquoi

L'audit du 2026-12-05 relève trois défauts de la récupération des contenus web [EXISTANT — `/docs/audit/2026-12-05/README.md`, AUD-SEC-41, AUD-QUA-41 et AUD-PER-42] :

- AUD-SEC-41 : la place d'analyse unique (R-19) est tenue pendant la récupération réseau ; un seul compte qui fait collecter des sources servies lentement (10 collectes par minute, 10 s chacune) l'occupe en continu, et les ajouts et collectes des autres comptes reçoivent 503 après 20 s d'attente.
- AUD-QUA-41 : un contenu gzip dont la forme compressée dépasse 8 Mio est coupé par le transport puis refusé « erreur réseau » au lieu de « contenu trop volumineux ».
- AUD-PER-42 : depuis le passage de la borne à 8 Mio, une récupération copie le contenu plusieurs fois en mémoire (jusqu'à environ 40 Mio de tableaux d'octets, non mesuré).

Le porteur du projet a décidé : au plus une analyse en attente ou en cours par compte, et la récupération réseau sort de la place d'analyse, que seule l'analyse occupe [DÉCISION — décision du porteur du projet, 2026-12-05]. Le sprint 3 de l'audit fixe le critère de sortie : un compte ne peut pas occuper seul la capacité d'analyse, démontré par un test avec un serveur lent ; un gzip trop gros est refusé « contenu trop volumineux » ; la mémoire d'une analyse à 8 Mio est mesurée et bornée par une seule copie du contenu [EXIGENCE — `/docs/audit/2026-12-05/sprints.md`, « Sprint 3 »].

## What Changes — Changements

- Une demande d'ajout de source ou de collecte à la demande est refusée sans attente quand le même compte a déjà une demande en attente ou en cours (WEB-09) Le refus est un 409 de code `ANALYSE_EN_COURS`, sans `Retry-After` [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].
- La récupération réseau d'un contenu (résolution, connexion, redirections, lecture du corps) se fait hors de la place d'analyse ; seule l'analyse du contenu reçu l'occupe, à l'ajout, à la collecte à la demande, au passage planifié et à la collecte des sources d'un profil (WEB-09) [DÉCISION — décision du porteur du projet, 2026-12-05].
- Une réponse dont le corps transmis dépasse la taille maximale est refusée `CONTENU_TROP_VOLUMINEUX`, qu'elle soit compressée ou non (WEB-10) [PROPOSITION — action d'AUD-QUA-41].
- Le corps reçu est rendu en flux sans copie et le tampon de lecture dimensionné ; la mémoire d'une récupération et d'une analyse de 8 Mio est mesurée avant toute hausse de `argos.veille-web.analyses-simultanees-max` [PROPOSITION — action d'AUD-PER-42]. La valeur actuelle est gardée ; une hausse n'est soumise au porteur que si la mesure la permet [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-3 ; valeur : EXISTANT, `application.properties:215`].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — les comportements complètent la veille RSS/web existante.

### Modified Capabilities — Capacités modifiées

- `veille-rss-web` : ajout de WEB-09 (capacité d'analyse partagée entre les comptes) et de WEB-10 (contenu transmis trop volumineux). La collecte des sources d'un profil (`profil-artiste`) emploie la même place ; aucune de ses exigences ne change (sa fiche est mise à jour).

## Périmètre

### Inclus

- Borne par compte des demandes d'ajout et de collecte à la demande ; refus typé ; test avec un serveur lent et deux comptes.
- Récupération hors place à l'ajout (`SourcesWeb`), à la collecte (`CollecteWeb`) et à la collecte des sources d'un profil (`CollecteOpportunites`).
- Marque de troncature portée par la réponse du transport ; test d'un gzip de plus de 8 Mio compressés.
- Corps en flux, tampon dimensionné, mesure du tas, mise à jour de R-19.
- Fiches `veille-rss-web` et `profil-artiste`, arc42 §8.3 et §8.5, OpenAPI de `VeilleWebResource`.

### Exclu

- Hausse de `argos.veille-web.analyses-simultanees-max` : soumise au porteur seulement si la mesure la permet [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-3].
- Limite de débit (`argos.veille-web.debit.requetes-par-minute=10`) : inchangée ; l'action d'AUD-SEC-41 l'évoquait en alternative, non retenue par le porteur.
- Équité entre comptes à l'intérieur d'un passage planifié : aucune borne par compte [DÉCISION — décision du porteur du projet, 2026-12-05, confirmée le 2026-12-07 au vu de la mesure de la tâche 3.3 ; Q-2].
- Borne globale des récupérations simultanées hors place : aucune tant que la mesure de la tâche 3.3 ne la justifie pas [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-4].

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur authentifié | Ajoute ou collecte une source sans être privé par un autre compte ; une seconde demande simultanée de son compte est refusée | [DÉCISION — porteur, 2026-12-05] |
| Administrateur d'espace | Même borne pour les sources d'espace qu'il gère, comptée sur son compte | [PROPOSITION] |
| Exploitant de la plateforme | Lit un refus `CONTENU_TROP_VOLUMINEUX` au lieu d'une erreur réseau ; dispose d'une mesure du tas avant de régler les places | [PROPOSITION] |
| Porteur du projet | A décidé la borne par compte, la sortie de la récupération et le refus 409 `ANALYSE_EN_COURS` ; a tranché Q-2 le 2026-12-07 au vu de la mesure de la tâche 3.3 ; une hausse des places (Q-3) reste soumise à une mesure qui la permette | [DÉCISION — décision du porteur du projet, 2026-12-05] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Une place, 20 s d'attente, 10 s de récupération, 10 requêtes par minute et par compte, 50 sources personnelles | [EXISTANT] | `argos-server/src/main/resources/application.properties:197`, `:199`, `:215`, `:216`, `:223` |
| Place tenue pendant la récupération, la lecture et l'enregistrement | [EXISTANT] | `argos-server/src/main/java/io/argos/signal/analyse/PlacesAnalyse.java:13-22`, `:45-52` ; `signal/web/SourcesWeb.java:105`, `:110-111` ; `signal/web/CollecteWeb.java:173` ; `signal/opportunite/CollecteOpportunites.java:167` |
| Collecte à la demande : limite de débit puis collecte | [EXISTANT] | `argos-server/src/main/java/io/argos/api/VeilleWebResource.java:139-143` |
| Corps coupé à `tailleMax + 1` octets puis rendu comme une réponse complète | [EXISTANT] | `argos-server/src/main/java/io/argos/ingestion/web/TransportEpingle.java:245-268` |
| Seule `ZipException` donne `REPONSE_HTTP`, toute autre `IOException` `ERREUR_RESEAU` | [EXISTANT] | `argos-server/src/main/java/io/argos/ingestion/web/RecuperateurWeb.java:206-215` |
| Aucun test d'un gzip de plus de 8 Mio compressés | [EXISTANT] | `argos-server/src/test/java/io/argos/ingestion/web/TransportEpingleTest.java:345-353` (petit gzip qui dépasse une fois décompressé) |
| Copies du corps : `Buffer` puis `getBytes()`, `ByteArrayOutputStream` sans taille initiale puis `toByteArray()`, analyse du même tableau | [EXISTANT] | `TransportEpingle.java:248-252` ; `RecuperateurWeb.java:221-237` ; `ingestion/web/LecteurFlux.java:60-64` |
| Mesure du 2026-12-04 : une analyse de contenu de 8 Mio demande au plus 271 Mio parmi les formes admises mesurées | [EXISTANT] | `/docs/architecture/risks/register.md`, R-19 |
| Borne par compte ; récupération hors place ; refus 409 `ANALYSE_EN_COURS` sans `Retry-After` ; places inchangées ; aucune borne globale ni par compte dans un passage planifié avant la mesure | [DÉCISION] | décision du porteur du projet, 2026-12-05 |
| Critère de sortie du sprint 3 | [EXIGENCE] | `/docs/audit/2026-12-05/sprints.md`, « Sprint 3 » |

## Écarts constatés

- Preuves de l'audit revérifiées au HEAD 8ec6271 : lignes de `application.properties`, `PlacesAnalyse.java:45-52`, `VeilleWebResource.java:139-143` inchangées ; `TransportEpingle.java:206-212` désigne `attendre` (délai), `:245-263` `lireCorps` (fin à la ligne 268) ; `RecuperateurWeb.java:198-202` désigne la minuterie de coupure et `:208-214` la traduction des erreurs (`:206-215`).
- La fiche `veille-rss-web` décrit « un seul contenu web à la fois est récupéré, lu et enregistré » [EXISTANT] : la règle change avec ce changement (récupération hors place).
- R-19 cite déjà, parmi ses restes, la place commune tenue par un compte et la résolution DNS faite dans la place ; ce changement traite les deux.
- Aucune exigence de `veille-rss-web` ne porte aujourd'hui les places d'analyse : la règle est dans la fiche ([DÉCISION] du 2026-12-04) ; WEB-09 la rend contractuelle pour la part décidée le 2026-12-05.

## Impact

- **Composants** (noms de arc42 §5) : source-ingestion (`ingestion.web` : transport, récupérateur), signal (`signal.web`, `signal.opportunite`, `signal.analyse`), API & Security (`VeilleWebResource`, `GestionErreurs`).
- **Contrats d'interface** : OpenAPI de `POST /api/v1/veille-web/sources` et `POST /api/v1/veille-web/sources/{id}/collectes` : nouveau refus 409 `ANALYSE_EN_COURS`, sans `Retry-After`, pour une demande simultanée du même compte [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1] ; 503 `ANALYSES_OCCUPEES` conservé ; motif `CONTENU_TROP_VOLUMINEUX` déjà déclaré.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : supprime un déni de service de la veille web par un seul compte (AUD-SEC-41) ; plusieurs récupérations peuvent se dérouler en parallèle hors place, chacune bornée à 10 s et 8 Mio ; aucune borne globale tant que la mesure de la tâche 3.3 ne la justifie pas [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-4].
- **Exploitation et observabilité** : refus par compte tracé au journal applicatif, hors journal des refus d'accès ; R-19 mis à jour avec la nouvelle mesure.
- **Documentation durable à mettre à jour** : `/docs/specifications/veille-rss-web.md`, `/docs/specifications/profil-artiste.md`, arc42 §8.3 (veille RSS/Atom) et §8.5 (inventaire), `/docs/architecture/risks/register.md` (R-19).
- **ADR** : ADR-0028 (Accepté) inchangé ; aucune décision candidate à un ADR (règle de capacité locale à la veille web).

## Conception requise

Complète — concurrence (borne par compte, place, verrou de source), sécurité (déni de service), mémoire mesurée et contrat d'API modifié.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Quel refus pour une seconde demande simultanée du même compte ? [DÉCISION — décision du porteur du projet, 2026-12-05] : 409, code `ANALYSE_EN_COURS`, sans `Retry-After`. | tranchée | — |
| Q-2 | Un passage planifié doit-il aussi borner les sources d'un même compte (un compte à 50 sources lentes retarde les autres sources du passage, limité à 4 minutes) ? [DÉCISION — décision du porteur du projet, 2026-12-05] : pas de borne par compte dans un passage planifié maintenant, décision confirmée le 2026-12-07 au vu de la mesure de la tâche 3.3 (le passage reste séquentiel, 200 sources et 4 minutes au plus ; la mesure ne montre aucun risque qui justifie une borne). | tranchée | — |
| Q-3 | Après la mesure du tas, faut-il relever `argos.veille-web.analyses-simultanees-max`, et à quelle valeur ? [DÉCISION — décision du porteur du projet, 2026-12-05] : la valeur actuelle est gardée ; la mesure du tas est consignée et une hausse n'est soumise au porteur que si la mesure la permet. | tranchée | — |
| Q-4 | Faut-il une borne globale du nombre de récupérations simultanées hors place (aujourd'hui bornées par compte, par le passage planifié unique et par la collecte du profil) ? [DÉCISION — décision du porteur du projet, 2026-12-05] : pas de borne globale tant que la mesure de la tâche 3.3 ne la justifie pas. | tranchée | — |
