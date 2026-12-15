# Proposition : mutualiser les clients des sources externes

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Les trois clients de sources externes branchés pour les entités suivies et les baromètres de l'emploi, TMDB, MusicBrainz et France Travail, recopient le même squelette : état de santé de la source, motif d'erreur, contrôle d'exploitation, appel borné par délai et taille [EXISTANT — `/docs/audit/2026-12-14/findings.md`, constat AUD-QUA-42, sévérité Moyenne, sprint 1]. Tout correctif de ces clients est donc à écrire trois fois, et le sprint 1 de l'audit en attend trois :

- le client France Travail importe le limiteur de débit du paquet TMDB, homonyme d'un autre limiteur de sémantique différente (`commun.securite.LimiteurDebit`, par minute et par compte) (AUD-QUA-43) ;
- TMDB et MusicBrainz acceptent une adresse configurée en http vers n'importe quel hôte, alors que France Travail exige https ; le jeton de lecture de TMDB peut alors partir en clair (AUD-SEC-44) ;
- un passage de la collecte MusicBrainz n'a aucun plafond de durée : au-delà de quelques centaines d'artistes suivis, il dépasse la cadence de 6 heures (AUD-PER-44).

Le sprint 1 place AUD-QUA-42 avant les trois autres constats, qui en dépendent [EXISTANT — `/docs/audit/2026-12-14/sprints.md`, « Sprint 1 »].

## What Changes — Changements

- **Socle commun des sources externes** dans `io.argos.ingestion` (AUD-QUA-42) : état de santé d'une source (dernière réponse, dernière erreur, échecs consécutifs), erreur d'une source portant un motif et le délai `Retry-After`, construction du contrôle d'exploitation, appel borné (envoi par le client de `commun.http.ClientsHttp`, corps lu sous la taille maximale, délai, interruption et panne traduits en motif), suivi de l'état autour d'un appel. Chaque source ne garde que sa spécificité : authentification (clé, contact du `User-Agent`, jeton OAuth2), file ou débit, pagination, décodage, classement des statuts HTTP [PROPOSITION — action d'AUD-QUA-42]. Les noms de motifs, les clés du contrôle d'exploitation, les messages et les tests existants restent inchangés : aucun comportement ne change.
- **Limiteur par seconde** déplacé à la racine d'`io.argos.ingestion` sous le nom `DebitSortant`, distinct de `commun.securite.LimiteurDebit`, employé par TMDB et France Travail ; une règle d'architecture refuse qu'un paquet de source d'`io.argos.ingestion` dépende d'un autre [PROPOSITION — action d'AUD-QUA-43]. MusicBrainz garde sa file à une requête par seconde, qui attend au lieu de refuser (ENT-17) : design.md D2.
- **ENT-19** (capacité `entites-suivies`) : les adresses configurées de TMDB et de MusicBrainz exigent https, http n'étant admis que vers `localhost`, `127.0.0.1` et `[::1]` ; sinon le serveur refuse de démarrer, en nommant la propriété. Le contrôle est celui de `ParametresMarcheTravail`, placé dans le socle et partagé par les trois sources [PROPOSITION — action d'AUD-SEC-44].
- **ENT-20** (capacité `entites-suivies`) : un passage de collecte MusicBrainz ne commence plus d'entité une fois écoulée la durée `argos.entites.musicbrainz.duree-max-passage`, réglée à `PT1H` [DÉCISION — porteur du projet, 2026-12-15] sur le modèle de `argos.veille-web.duree-max-passage` ; une jauge mesure le retard de collecte [PROPOSITION — action d'AUD-PER-44] : elle compte les artistes et les labels suivis que le dernier passage n'a pas commencés, 0 quand le passage va au bout [DÉCISION — porteur du projet, 2026-12-15, Q-1].
- Les trois paramétrages de source sont créés au démarrage du serveur (`@Startup`) : une adresse refusée arrête le démarrage, pour France Travail comme pour TMDB et MusicBrainz [DÉCISION — porteur du projet, 2026-12-15] (design.md D3).
- **BREAKING** : aucun contrat REST, MCP ni IHM ne change. Une instance dont `argos.entites.tmdb.url` ou `argos.entites.musicbrainz.url` vise un hôte distant en http ne démarre plus ; les valeurs livrées sont en https. Aucune migration Flyway.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `entites-suivies` : ENT-19 (adresses des sources TMDB et MusicBrainz en https) et ENT-20 (durée maximale d'un passage de collecte MusicBrainz) ajoutées. ENT-17 (débit et cache MusicBrainz) est inchangée : ENT-20 garde sa reprise sans perte.
- `profil-emploi` : aucun delta. La capacité n'a pas de spec principale ; elle est portée par le changement actif `barometres-emploi` (EMP-04), que ce changement ne modifie pas (voir « Impact », dépendances).

## Périmètre

### Inclus

- `argos-server/src/main/java/io/argos/ingestion/tmdb/` : `ClientTmdb`, `EtatTmdb`, `ErreurTmdb`, `SanteTmdb`, `LimiteurDebit` (déplacé et renommé).
- `argos-server/src/main/java/io/argos/ingestion/musicbrainz/` : `ClientMusicBrainz`, `EtatMusicBrainz`, `ErreurMusicBrainz`, `SanteMusicBrainz`, `ParametresMusicBrainz`.
- `argos-server/src/main/java/io/argos/ingestion/francetravail/` : `ClientMarcheTravail`, `EtatMarcheTravail`, `ErreurMarcheTravail`, `SanteMarcheTravail`, `ParametresMarcheTravail`.
- Nouvelles classes du socle à la racine d'`io.argos.ingestion` (noms indicatifs, design.md DC-1).
- `argos-server/src/main/java/io/argos/entites/CollecteMusique.java` et `PassageCollecte.java` (ENT-20), jauge du retard de collecte.
- `argos-server/src/main/resources/application.properties` : propriété `argos.entites.musicbrainz.duree-max-passage=PT1H`, sans variable `ARGOS_*`.
- Règle d'architecture des paquets de source, à côté de `argos-server/src/test/java/io/argos/architecture/ClientsHttpCommunsTest.java`, qui reste la garde de la construction des clients HTTP.
- Documentation durable : fiche `entites-suivies`, registre des spécifications, arc42 §5.4.5, §5.4.6, §8.5, §8.6, diagramme D-12.

### Exclu

- La collecte des sorties TMDB (`CollecteSorties`) : aucun constat ne vise sa durée ; elle garde `PassageCollecte` sans échéance.
- Les clients des sources d'avis, de l'activité des forges, d'endoflife.date, du JORF, de data.culture.gouv.fr et de la veille web : ils ont leur propre squelette (`HttpSourceClient`, `RecuperateurWeb`) et aucun constat ne les vise.
- Les autres points de la question E-Q43 de la fiche `entites-suivies` (durée totale de lecture d'un corps, lien de disponibilité contenant une espace) : seule l'exigence de https est traitée ici.
- Les inventaires d'interfaces sortantes d'arc42 et de D-12 qui omettent France Travail : constat AUD-DOC-54, sprint 3.
- Toute modification de `openspec/changes/barometres-emploi/` (voir « Impact »).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant | règle les adresses des sources ; voit un refus de démarrage pour une adresse http distante ; lit la jauge du retard de collecte | [PROPOSITION] |
| Développeur, agent de codage | écrit une quatrième source sur le socle, sans recopier état, erreur ni appel borné | [PROPOSITION] |
| Personne qui suit des artistes ou des labels | reçoit ses parutions au fil des passages, l'ordre d'ancienneté évitant la famine | [EXIGENCE] — ENT-13, ENT-17 |
| Porteur du projet | fixe la durée maximale d'un passage MusicBrainz à une heure, la définition de la jauge du retard (Q-1) et le contrôle des trois adresses de source au démarrage (design.md D3) | [DÉCISION — porteur du projet, 2026-12-15] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| État de santé recopié : mêmes champs, mêmes méthodes, seul le nom de la source change ; MusicBrainz compte en plus les réponses 503 et 429 | [EXISTANT] | `ingestion/tmdb/EtatTmdb.java:15-39`, `ingestion/musicbrainz/EtatMusicBrainz.java` (champ `reponses503`), `ingestion/francetravail/EtatMarcheTravail.java` |
| Erreur recopiée : même structure (motif, `reessayerApres`), motifs propres à chaque source | [EXISTANT] | `ingestion/tmdb/ErreurTmdb.java:14-57` (`CLE_ABSENTE`, `DEBIT_LOCAL`), `ingestion/musicbrainz/ErreurMusicBrainz.java` (`CONTACT_ABSENT`, `FILE_PLEINE`), `ingestion/francetravail/ErreurMarcheTravail.java` (`NON_CONFIGUREE`, `JETON_REFUSE`) |
| Contrôle d'exploitation recopié : `non-configure`, `degrade` à partir de 3 échecs consécutifs, `nominal`, contrôle toujours `UP` | [EXISTANT] | `ingestion/tmdb/SanteTmdb.java:22-46`, `ingestion/musicbrainz/SanteMusicBrainz.java:27-47`, `ingestion/francetravail/SanteMarcheTravail.java` |
| Appel borné recopié : envoi, statut, lecture bornée, délai, panne, interruption | [EXISTANT] | `ingestion/tmdb/ClientTmdb.java:167-193`, `ingestion/musicbrainz/ClientMusicBrainz.java:354-380`, `ingestion/francetravail/ClientMarcheTravail.java:195-222` |
| Le client France Travail importe le limiteur du paquet TMDB | [EXISTANT] | `ingestion/francetravail/ClientMarcheTravail.java:35`, `:61`, `:71` ; seul import entre paquets de source d'`ingestion` (recherche des imports `io.argos.ingestion.<source>.` hors de leur paquet) |
| Deux classes `LimiteurDebit` : par seconde (sources) et fenêtre glissante d'une minute par compte (API, MCP) | [EXISTANT] | `ingestion/tmdb/LimiteurDebit.java:10-36` ; `commun/securite/LimiteurDebit.java:13-22`, employé par 11 classes |
| MusicBrainz tient le débit par une file qui attend son créneau, sans limiteur à jetons | [EXISTANT] | `ingestion/musicbrainz/ClientMusicBrainz.java:314-352` (`prendreCreneau`) |
| Construction des clients HTTP gardée par une règle d'architecture | [EXIGENCE] | ADR-0039 (Accepté) ; `argos-server/src/test/java/io/argos/architecture/ClientsHttpCommunsTest.java` |
| Adresse TMDB lue sans contrôle de schéma ; jeton de lecture envoyé dans l'en-tête `Authorization` à cette adresse | [EXISTANT] | `ingestion/tmdb/ClientTmdb.java:67-72`, `:150-151` |
| Adresse MusicBrainz lue sans contrôle de schéma | [EXISTANT] | `ingestion/musicbrainz/ParametresMusicBrainz.java:38-57` |
| France Travail : https exigé, http admis vers `localhost`, `127.0.0.1`, `[::1]` seulement, message qui nomme la propriété | [EXISTANT] | `ingestion/francetravail/ParametresMarcheTravail.java:32`, `:126-140` ; `ParametresMarcheTravailTest#httpNEstAdmisQueVersLaMachineLocale` |
| Adresses livrées en https | [EXISTANT] | `argos-server/src/main/resources/application.properties:454` (TMDB), `:467` (MusicBrainz) |
| Les tests visent un serveur simulé en `http://localhost` | [EXISTANT] | `argos-server/src/test/java/io/argos/testsupport/ServeurHttpSimule.java:100-102`, `StubServer.java:91-97` |
| Passage MusicBrainz sans budget de temps : toutes les entités suivies, une à une | [EXISTANT] | `entites/CollecteMusique.java:105`, `entites/PassageCollecte.java:35-46` ; bornes par entité `:51`, `:54` et `pages-max=10` (`application.properties:480`) ; intervalle `PT1S` (`:475`) ; cadence `6h` (`:483`) ; `@Scheduled` `SKIP` (`CollecteMusique.java:87-88`) |
| Ordre d'ancienneté : entité jamais lue d'abord, puis la moins récemment lue | [EXISTANT] | `entites/CollecteMusique.java:110-117` |
| Modèle de durée maximale d'un passage | [EXISTANT] | `signal/web/CollecteWeb.java:113-114`, `:140-147` ; `application.properties:223` (`PT4M`) |
| Durée maximale d'un passage MusicBrainz : une heure | [DÉCISION — porteur du projet, 2026-12-15] | consigne du coordinateur du sprint 1, 2026-12-15 |
| Jauge du retard de collecte : les artistes et les labels suivis que le dernier passage n'a pas commencés, 0 quand le passage va au bout | [DÉCISION — porteur du projet, 2026-12-15] | Q-1 |
| Paramétrages des trois sources, France Travail compris, contrôlés au démarrage : une adresse invalide empêche le serveur de démarrer | [DÉCISION — porteur du projet, 2026-12-15] | design.md D3 |
| Refus de démarrer sur une configuration invalide : bean `@Startup` dont le constructeur lève l'erreur | [EXISTANT] | `catalog/univers/CatalogueUnivers.java:28-29` ; `CatalogueUniversTest#ent04S2UneListeSansOeuvreEmpecheLeDemarrage` |
| Débit et reprise MusicBrainz | [EXIGENCE] | ENT-17, `/openspec/specs/entites-suivies/spec.md` |
| Question E-Q43 ouverte : refuser une adresse TMDB qui n'est pas en https | [QUESTION] | `/docs/specifications/entites-suivies.md` (questions ouvertes, E-Q43) |

## Écarts constatés

- **Preuves revérifiées au HEAD c37b73dc** : toutes tiennent. La « copie ligne à ligne » d'AUD-QUA-42 est mesurée sur des lignes normalisées : les motifs d'erreur diffèrent d'une source à l'autre (`CLE_ABSENTE`, `CONTACT_ABSENT`, `NON_CONFIGUREE`, `FILE_PLEINE`, `JETON_REFUSE`), et le statut 400 n'a pas le même motif partout (`REFUSEE` pour MusicBrainz, `REPONSE_INVALIDE` pour TMDB, `JETON_REFUSE` pour la seule demande de jeton de France Travail). Le socle garde ces différences (design.md D1).
- **« Démarrage refusé » de France Travail** : `ParametresMarcheTravail` est un `@Singleton` sans `@Startup`, et aucun bean créé au démarrage ne l'injecte ; son contrôle d'adresse s'exécute à la première création du bean (première collecte des baromètres), non au démarrage [EXISTANT — `ingestion/francetravail/ParametresMarcheTravail.java:28` ; aucun `@Startup` sous `io/argos/ingestion/`]. La règle « démarrage refusé » d'ENT-19 demande une création au démarrage (design.md D3).
- **Action d'AUD-QUA-43** : l'audit propose d'employer le limiteur par seconde « pour les trois clients ». MusicBrainz n'emploie aucun limiteur à jetons : sa file attend son créneau et une recherche renonce après `attente-recherche` (ENT-17). L'y brancher changerait ENT-17-S1 et ENT-17-S2 ; le socle ne l'y impose pas (design.md D2).
- **arc42 §8.6** : la table des métriques ne cite pas `argos_musicbrainz_limitations_total` ni `argos_musicbrainz_file`, enregistrées par `ingestion/musicbrainz/ClientMusicBrainz.java:115-118`.

## Impact

- **Composants** (arc42 §5) : `source-ingestion` (socle commun, trois sources), `entites` (`CollecteMusique`, `PassageCollecte`).
- **Contrats d'interface** : aucun changement REST, MCP, IHM ni desktop. Contrôles d'exploitation `source-tmdb`, `source-musicbrainz`, `source-marche-travail` inchangés (nom, clés, valeurs).
- **Données et persistance** : aucune ; la jauge lit l'état du passage, pas une table nouvelle.
- **Sécurité, confidentialité, droits** : le jeton de lecture TMDB ne peut plus partir vers un hôte distant en clair ; le contact MusicBrainz non plus. Frontières B13 et B14 de D-12 renforcées.
- **Exploitation et observabilité** : propriété `argos.entites.musicbrainz.duree-max-passage` (`PT1H`), sans variable `ARGOS_*` : réglage par `application.properties`, comme `argos.veille-web.duree-max-passage` ; `.env.example`, `compose.yaml` et le guide de déploiement inchangés. Une jauge `argos_` nouvelle (nom indicatif `argos_musicbrainz_collecte_restantes`) : artistes et labels suivis non commencés par le dernier passage. Refus de démarrer sur une adresse de source http distante.
- **Documentation durable à mettre à jour** : `/docs/specifications/entites-suivies.md` (en-tête, musique, qualités, E-Q43, traçabilité), `/docs/specifications/README.md` (ENT-01 à ENT-20), `/docs/architecture/arc42/05-vue-blocs.md` (§5.4.5, §5.4.6), `/docs/architecture/arc42/08-concepts-transverses.md` (§8.5 ligne `entites-collecte-musique`, §8.6 métriques, appels sortants), `/docs/architecture/diagrams/d-12-frontieres-confiance.md` (B13, B14).
- **ADR** : ADR-0039 (Accepté, appels sortants) et ADR-0045 (Accepté, entités suivies) appliqués sans changement ; ADR-0046 (Accepté, France Travail) inchangé. Aucun nouvel ADR : rangement local d'un module (design.md, décisions D1 à D4).
- **Dépendances entre changements** :
  - `barometres-emploi` (actif, capacité `profil-emploi`, non archivé) porte `ClientMarcheTravail`, `ParametresMarcheTravail` et EMP-04 ; ses tâches 1.2 à 6.2 sont faites, la tâche 1.1 (demande d'accès à l'API Marché du travail) reste en attente sans échéance [DÉCISION — porteur du projet, 2026-12-10, `openspec/changes/barometres-emploi/tasks.md`]. Ordre de livraison : ce changement peut passer avant la clôture de `barometres-emploi`, puisque le code de France Travail est fusionné. Conflit possible : si la tâche 1.1 conduit à modifier le client (forme du jeton, statuts réels de l'API, chemins des ressources), cette modification part du socle et rebase sur ce changement s'il est fusionné ; à l'inverse, ce changement rebase sur toute modification de `ingestion/francetravail/` fusionnée avant lui. Une adresse France Travail invalide arrête le démarrage au lieu d'échouer à la première collecte (design.md D3) : comportement à signaler dans la fiche `profil-emploi` sans réécrire EMP-04.
  - Aucun autre changement actif ne touche `ingestion/tmdb/`, `ingestion/musicbrainz/` ni `entites/CollecteMusique.java` (`recetter-deploiement-nas-et-postes` ne touche pas au code).

## Conception requise

complète — un socle partagé par trois sources, deux exigences nouvelles, une décision de création au démarrage et une jauge ; les frontières d'`io.argos.ingestion` changent (règle d'architecture nouvelle).

## Questions

| ID | Question | Réponse |
|---|---|---|
| Q-1 | Définition de la jauge du retard de collecte MusicBrainz : nombre d'artistes et de labels suivis que le dernier passage n'a pas commencés (0 quand le passage va au bout), ou âge de la plus ancienne collecte des entités suivies ? | [DÉCISION — porteur du projet, 2026-12-15] nombre d'artistes et de labels suivis que le dernier passage n'a pas commencés, 0 quand le passage va au bout |
