# Delta de spécification : profils-veille

## ADDED Requirements

### Requirement: PRF-15 Versions et fins de support des sujets suivis
« Ma veille » DOIT (MUST) restituer dans les rubriques `versions` et `fins-de-support` du profil `developpeur` les sorties, correctifs et fins de support des produits des sujets suivis, sur sa fenêtre de restitution, chacun citant sa source, son produit et ses sujets (SUJ-10, SUJ-11).
Source : demande du porteur du projet, 2026-11-29 ; manifeste du profil `developpeur` (rubriques `versions` et `fins-de-support`) ; ABO-10 ; décision D-7 du 2026-11-29 ; PRF-21. Statut : [PROPOSITION].

#### Scenario: PRF-15-S1 Fin de support d'un produit suivi
- **GIVEN** `bea`, qui suit `python`, et une fin de support d'une branche de Python dans la fenêtre de « Ma veille »
- **WHEN** elle ouvre « Ma veille »
- **THEN** la rubrique « Fins de support » contient cette échéance, avec la source `endoflife.date` et le sujet `python`

#### Scenario: PRF-15-S2 Produit non suivi
- **GIVEN** `bea`, qui ne suit pas `node-js` et dont aucune équipe ne le suit
- **WHEN** elle ouvre « Ma veille »
- **THEN** aucune échéance de Node.js n'est restituée

#### Scenario: PRF-15-S3 Synchronisation en échec
- **GIVEN** un produit d'un sujet suivi dont la dernière synchronisation a échoué
- **WHEN** « Ma veille » est restituée
- **THEN** les échéances déjà connues de ce produit sont restituées
- **AND** l'état de fraîcheur du produit reste consultable avec celui des autres produits du calendrier

#### Scenario: PRF-15-S4 Correctif d'un sujet suivi par l'équipe
- **GIVEN** `bea`, qui ne suit pas `postgresql` personnellement mais dont l'équipe le suit par un abonnement d'équipe actif, et un correctif de PostgreSQL dans la fenêtre de « Ma veille »
- **WHEN** elle ouvre « Ma veille »
- **THEN** la rubrique « Versions » contient ce correctif, avec sa source, son produit et tous les sujets suivis qui l'ont retenu
