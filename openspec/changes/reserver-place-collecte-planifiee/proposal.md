# Proposition : réserver une place de contenu web à la collecte planifiée

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Au plus trois contenus web sont tenus en mémoire (WEB-12) et ces trois places sont communes aux demandes des comptes et aux collectes planifiées [EXISTANT — `argos-server/src/main/java/io/argos/signal/analyse/ContenusEnMemoire.java`]. Trois comptes qui répètent des demandes vers des serveurs lents les occupent toutes et arrêtent la collecte planifiée de la veille web ; deux suffisent si cette collecte lit l'une de leurs sources [EXISTANT — `/docs/architecture/risks/register.md`, R-19]. Le porteur du projet réserve une des trois places à la collecte planifiée [DÉCISION — porteur du projet, 2026-12-16].

## What Changes — Changements

- L'une des trois places est réservée à la collecte planifiée de la veille web : aucune autre récupération ne l'occupe, même quand elle est libre (WEB-13) [DÉCISION — porteur du projet, 2026-12-16].
- Les deux autres places sont communes à l'ajout d'une source, à la collecte à la demande, à la collecte des sources d'un profil et à celle des flux des médias [DÉCISION — porteur du projet, 2026-12-16 ; périmètre des collectes du profil et des médias : PROPOSITION, design.md D2].
- Le passage planifié de la veille web prend la place réservée, et elle seule ; les places ouvertes prises ne l'arrêtent plus [PROPOSITION — design.md D2, D3].
- La borne totale (3, `argos.veille-web.contenus-en-memoire-max`), le refus `ANALYSES_OCCUPEES` (503 avec `Retry-After`) et la prise sans attente avant la requête sont inchangés [DÉCISION — porteur du projet, 2026-12-16].
- Le serveur refuse de démarrer si la borne est inférieure à 2 : une place réservée et une place ouverte aux demandes [PROPOSITION — design.md D4].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — le comportement complète une capacité existante.

### Modified Capabilities — Capacités modifiées

- `veille-rss-web` : ajout de WEB-13 (place réservée à la collecte planifiée) ; modification des scénarios de WEB-12.

## Périmètre

### Inclus

- `ContenusEnMemoire` (module `signal`) : places ouvertes et place réservée.
- `CollecteWeb` : le passage planifié prend la place réservée ; l'arrêt du passage au premier refus et `ContenusEnMemoireOccupes`, sans emploi, sont retirés.
- La description du 503 de l'ajout et de la collecte à la demande (`openapi.json`).
- La fiche `veille-rss-web` (règles, DF-WEB-2), arc42 §8 et le risque R-19 ; la mesure du tas refaite.

### Exclu

- La borne totale, la borne par compte (WEB-09), la place d'analyse, la taille et le délai d'une récupération : inchangés.
- Une place réservée aux collectes planifiées d'un profil ou des flux des médias : la décision porte sur la veille web.
- Une réservation de la place d'analyse.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur qui ajoute une source ou demande une collecte | reçoit 503 `ANALYSES_OCCUPEES` quand les deux places ouvertes sont prises | [DÉCISION — porteur du projet, 2026-12-16] |
| Collecte planifiée de la veille web | obtient sa place quelles que soient les demandes en cours | [DÉCISION — porteur du projet, 2026-12-16] |
| Collectes d'un profil et des flux des médias | partagent les deux places ouvertes avec les demandes | [PROPOSITION — design.md D2] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Place réservée à la collecte planifiée | [DÉCISION] | porteur du projet, 2026-12-16 |
| Au plus trois contenus tenus, refus comme occupé | [DÉCISION] | porteur du projet, 2026-12-15 ; WEB-12 (`/openspec/changes/borner-contenus-web-en-attente/specs/veille-rss-web/spec.md`) |
| Passage planifié séquentiel, sans recouvrement | [EXISTANT] | `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java` (`planifier`, `concurrentExecution = SKIP`) |
| Collecte d'un profil déclenchée aussi par une route d'API | [EXISTANT] | `argos-server/src/main/java/io/argos/api/artiste/ProfilArtisteResource.java` (`collecter`, opérateur de la plateforme) |

## Écarts constatés

Aucun.

## Impact

- **Composants** (noms de arc42 §5) : `signal` (bornes des contenus, veille web).
- **Contrats d'interface** : aucun ; seule la description du 503 change.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : des comptes ne peuvent plus arrêter la collecte planifiée en occupant les places (R-19) ; deux comptes au lieu de trois suffisent à occuper les places ouvertes aux demandes.
- **Exploitation et observabilité** : une borne réglée à 1 refuse le démarrage.
- **Documentation durable à mettre à jour** : fiche `veille-rss-web`, registre des spécifications, arc42 §8, R-19.
- **ADR** : aucun ; décision locale au module `signal`.

## Conception requise

complète — concurrence entre les demandes et les collectes planifiées.

## Questions

| ID | Question | Réponse |
|---|---|---|
| Q-1 | Les collectes planifiées d'un profil et des flux des médias, qui partagent les deux places ouvertes avec les demandes, doivent-elles aussi être protégées ? Effet inverse : deux d'entre elles en même temps font refuser un compte seul. | [QUESTION] remontée au porteur du projet ; sans réponse, la décision du 2026-12-16 s'applique à la seule veille web (recommandation) |
| Q-2 | La place d'analyse reste commune : le passage planifié, qui l'attend 20 s au plus comme une demande, peut laisser des sources échues quand des analyses longues le précèdent (R-19). Doit-il l'attendre plus longtemps, et combien ? | [QUESTION] remontée au porteur du projet ; aucune valeur dans les sources, l'attente reste inchangée |
