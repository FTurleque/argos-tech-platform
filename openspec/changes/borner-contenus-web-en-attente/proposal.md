# Proposition : borner le nombre de contenus web tenus en mémoire

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Un contenu web récupéré (jusqu'à 8 Mio) est tenu en mémoire de sa réception jusqu'à la fin de son analyse, y compris pendant l'attente de la place d'analyse unique (20 s au plus). Rien ne borne le nombre de ces contenus : chaque compte peut avoir une demande en cours, à quoi s'ajoutent le passage planifié de la veille web, la collecte des sources d'un profil et celle des flux des médias. Vingt comptes simultanés tiennent ainsi jusqu'à 160 Mio d'octets reçus sur un tas d'environ 600 Mio, sans compter l'analyse en cours [EXISTANT — `/docs/audit/2026-12-14/findings.md`, AUD-SEC-43 ; code relu au HEAD, voir « Sources et preuves »].

Le porteur du projet fixe une borne globale : au plus 3 contenus web reçus en mémoire au total, tous comptes et passages confondus, en analyse ou en attente de la place d'analyse (la place unique plus deux en attente) ; au-delà, la récupération est refusée comme occupée et retentée plus tard [DÉCISION — porteur du projet, 2026-12-15]. Cette décision lève la réserve du registre des risques, qui laissait ces récupérations « sans borne globale […] tant que la mesure ne la justifie pas » [EXISTANT — `/docs/architecture/risks/register.md:25`, R-19, décision du 2026-12-05].

## What Changes — Changements

- Un contenu web occupe un jeton de contenu de sa réception à la fin de sa lecture ; le serveur compte au plus 3 jetons (`argos.veille-web.contenus-en-memoire-max=3`), communs à l'ajout d'une source, à la collecte à la demande, au passage planifié de la veille web, à la collecte des sources d'un profil et à la collecte des flux des médias (WEB-12) [DÉCISION — porteur du projet, 2026-12-15 ; nom du réglage : PROPOSITION].
- Le jeton se prend avant la requête vers l'adresse, sans attente : sans jeton libre, la récupération n'est pas commencée et la demande est refusée par le refus existant `ANALYSES_OCCUPEES` (503 avec `Retry-After` pour une demande d'utilisateur), sans requête vers l'adresse ni modification de la source [DÉCISION — porteur du projet, 2026-12-15 ; prise avant la réception : PROPOSITION, design.md D1].
- Une collecte planifiée refusée laisse la source échue, son état inchangé, reprise au passage suivant ; le passage planifié de la veille web s'arrête au premier refus [PROPOSITION — design.md D3].
- Le jeton est rendu dès la fin de la lecture, quelle qu'en soit l'issue, avant l'enregistrement : les octets reçus ne sont plus référencés au-delà [PROPOSITION — design.md D2].
- Une mesure du tas avec 20 comptes et des sources de 8 Mio est faite avant et après le changement, et versionnée [DÉCISION — consigne du porteur du projet, 2026-12-15].
- Aucun contrat d'API ne change : le code `ANALYSES_OCCUPEES`, le statut 503 et l'en-tête `Retry-After` existent déjà [EXISTANT — `argos-server/src/main/java/io/argos/api/GestionErreurs.java:94-100`].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — le comportement complète une capacité existante.

### Modified Capabilities — Capacités modifiées

- `veille-rss-web` : ajout de WEB-12 (au plus trois contenus web reçus en mémoire, tous comptes et passages confondus).

## Périmètre

### Inclus

- Le jeton de contenu dans le module `signal` (`io.argos.signal.analyse`), à côté de `PlacesAnalyse`, et son emploi par `CollecteWeb`, `SourcesWeb`, `CollecteOpportunites` et `CollecteEntites`.
- Le réglage `argos.veille-web.contenus-en-memoire-max` dans `application.properties`.
- La mesure du tas avant et après, avec 20 comptes et des sources de 8 Mio, versionnée sous `e2e/resultats/performance/`.
- La fiche `/docs/specifications/veille-rss-web.md` (règles, DF-WEB-2), les mentions de la place d'analyse dans les fiches `profil-artiste` et `entites-suivies`, arc42 §8 (tas, frontières d'erreur) et le risque R-19.

### Exclu

- Le nombre de places d'analyse (une) et leur délai d'attente (20 s) : inchangés.
- La taille maximale d'une récupération (8 Mio) et son délai (10 s) : inchangés.
- La borne par compte (WEB-09) : inchangée ; elle s'applique avant le jeton.
- La mesure sur le NAS : portée par la recette (`recetter-deploiement-nas-et-postes`).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur qui ajoute une source ou demande une collecte | reçoit 503 `ANALYSES_OCCUPEES` quand trois contenus sont déjà tenus, et réessaie après le délai indiqué | [DÉCISION — porteur du projet, 2026-12-15] |
| Collectes planifiées (veille web, sources d'un profil, flux des médias) | laissent la source ou le média en l'état et le reprennent au passage suivant | [DÉCISION — porteur du projet, 2026-12-15] |
| Exploitant | voit le serveur tenir sous la limite mémoire livrée (1 Gio) ; lit les refus au journal | [PROPOSITION] |
| Porteur du projet | fixe la borne de 3 et le critère de la mesure du tas (Q-1) | [DÉCISION — porteur du projet, 2026-12-15] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Constat source : contenus reçus en attente de place sans borne globale | [EXISTANT] | `/docs/audit/2026-12-14/findings.md`, AUD-SEC-43 |
| Récupération hors place, puis lecture seule sous la place (collecte) | [EXISTANT] | `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java:261-270` (`recuperateur.recuperer` à `:267`), `:272-280`, `:328-330` |
| Même ordre à l'ajout d'une source | [EXISTANT] | `signal/web/SourcesWeb.java:114-116` |
| Même ordre à la collecte des sources d'un profil et des flux des médias | [EXISTANT] | `signal/opportunite/CollecteOpportunites.java:189-190` ; `entites/CollecteEntites.java:129-130` |
| Une place d'analyse, 20 s d'attente, places communes | [EXISTANT] | `signal/analyse/PlacesAnalyse.java:13-24`, `:28-32`, `:55-64` ; `application.properties:216-219` |
| Contenu tenu en mémoire pendant sa réception, jusqu'à 8 Mio | [EXISTANT] | `ingestion/web/RecuperateurWeb.java:237-257` (`lireBorne`) ; `application.properties:202-205` |
| Au plus une demande par compte | [EXIGENCE] | WEB-09 (`/openspec/specs/veille-rss-web/spec.md`) ; `signal/analyse/DemandesParCompte.java:38-49` |
| Refus `ANALYSES_OCCUPEES` : 503 et `Retry-After` | [EXISTANT] | `signal/analyse/AnalysesOccupees.java:11-29` ; `api/GestionErreurs.java:94-100` |
| Collecte planifiée sans place : source laissée échue, état inchangé | [EXISTANT] | `CollecteWeb.java:165-173`, `:272-280` ; profil : `CollecteOpportunites.java:166-168` ; médias : `CollecteEntites.java:132-134` |
| Tas : `-XX:MaxRAMPercentage=60`, arrêt sur `OutOfMemoryError` ; limite de 1 Gio | [EXISTANT] | `Dockerfile:75` ; `compose.yaml:287` |
| Au plus 3 contenus reçus en mémoire, refus comme occupé, reprise plus tard | [DÉCISION] | porteur du projet, 2026-12-15 |
| Mesure du tas avec 20 comptes et des sources de 8 Mio ; critère : au plus 3 contenus tenus à tout instant, aucun `OutOfMemoryError`, pic consigné | [DÉCISION] | consigne du porteur du projet, 2026-12-15 ; Q-1 ; action d'AUD-SEC-43 |
| Récupérations simultanées « sans borne globale » | [EXISTANT] | `/docs/architecture/risks/register.md:25` (R-19, décision du 2026-12-05) |

## Écarts constatés

- **Registre des risques contre décision** : R-19 consigne l'absence de borne globale des récupérations ; la décision du 2026-12-15 la remplace par la borne de WEB-12. La ligne de R-19 est mise à jour par ce changement.
- **Commentaire de `PlacesAnalyse`** (`PlacesAnalyse.java:13-24`) et **fiche `veille-rss-web`** (DF-WEB-2) : ils décrivent la récupération comme ne tenant rien ; elle tiendra un jeton de contenu.
- **Mesure** : le tas de l'application en charge n'a jamais été mesuré avec plusieurs comptes simultanés (R-19, « Restes ») ; la mesure prévue le comble pour le poste.

## Impact

- **Composants** (noms de arc42 §5) : `signal` (veille web, collecte des sources d'un profil, place d'analyse), `source-ingestion` (récupération, inchangée), `entites` (collecte des flux des médias), `API & Security` (refus 503 existant).
- **Contrats d'interface** : aucun ; l'ajout d'une source et la collecte à la demande peuvent rendre 503 `ANALYSES_OCCUPEES` sans avoir émis de requête.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : réduit la surface de déni de service par épuisement du tas (R-19).
- **Exploitation et observabilité** : nouveau réglage ; refus journalisés au niveau INFO.
- **Documentation durable à mettre à jour** : fiches `veille-rss-web`, `profil-artiste`, `entites-suivies` ; arc42 §8 (tas, frontières d'erreur) ; registre des risques (R-19) ; commentaire de `application.properties`.
- **ADR** : aucun nouvel ADR ; décision locale au module `signal` (R-19).

## Conception requise

complète — concurrence entre quatre flux de collecte, ordre des bornes (compte, source, jeton, place, verrou) et mesure de mémoire.

## Questions

| ID | Question | Réponse |
|---|---|---|
| Q-1 | Quel critère chiffré d'acceptation pour la mesure du tas avec 20 comptes ? | [DÉCISION — porteur du projet, 2026-12-15] aucun seuil chiffré propre ; critère : au plus 3 contenus tenus à tout instant et aucun `OutOfMemoryError`, pic consigné dans le rapport (recommandation suivie) |
