# Delta de spécification : entites-suivies

## ADDED Requirements

### Requirement: ENT-19 Adresses des sources TMDB et MusicBrainz en https
Le système DOIT (MUST) refuser de démarrer quand l'adresse configurée de TMDB (`argos.entites.tmdb.url`) ou de MusicBrainz (`argos.entites.musicbrainz.url`) n'est pas en https, http n'étant admis que vers `localhost`, `127.0.0.1` ou `[::1]`, avec un message qui nomme la propriété sans reprendre l'adresse.
Source : AUD-SEC-44 (audit du 2026-12-14) ; E-Q43 ; règle de `ParametresMarcheTravail` (EMP-04). Statut : [PROPOSITION].

#### Scenario: ENT-19-S1 Adresse TMDB en http vers un hôte distant
- **GIVEN** `argos.entites.tmdb.url` réglée à `http://api.themoviedb.org/3`, avec ou sans clé d'API
- **WHEN** Argos démarre
- **THEN** le démarrage échoue avec un message qui nomme `argos.entites.tmdb.url` et ne contient pas l'adresse
- **AND** aucune requête n'est envoyée à TMDB

#### Scenario: ENT-19-S2 Adresse MusicBrainz en http vers un hôte distant
- **GIVEN** `argos.entites.musicbrainz.url` réglée à `http://10.0.0.5/ws/2`, puis à `http://localhost.exemple.test/ws/2`
- **WHEN** Argos démarre
- **THEN** le démarrage échoue avec un message qui nomme `argos.entites.musicbrainz.url`
- **AND** aucune requête n'est envoyée à MusicBrainz

#### Scenario: ENT-19-S3 Adresse sans schéma web ou sans hôte
- **GIVEN** l'une des deux adresses réglée à `ftp://exemple.test/x`, `file:///etc/passwd` ou `musicbrainz.org/ws/2`
- **WHEN** Argos démarre
- **THEN** le démarrage échoue avec un message qui nomme la propriété

#### Scenario: ENT-19-S4 Adresse http vers la machine locale
- **GIVEN** les adresses réglées à `http://localhost:8080/3`, `http://127.0.0.1:9000/ws/2` ou `http://[::1]:9000/ws/2`
- **WHEN** Argos démarre puis une recherche d'entités interroge la source
- **THEN** le démarrage réussit et la requête part vers cette adresse

#### Scenario: ENT-19-S5 Adresses livrées
- **GIVEN** la configuration livrée (`https://api.themoviedb.org/3`, `https://musicbrainz.org/ws/2`)
- **WHEN** Argos démarre
- **THEN** le démarrage réussit

### Requirement: ENT-20 Durée maximale d'un passage de collecte MusicBrainz
Le système NE DOIT PAS (MUST NOT) commencer un artiste ou un label après la durée `argos.entites.musicbrainz.duree-max-passage` (`PT1H`) depuis le début du passage ; les restants vont aux passages suivants, moins récemment lus d'abord, et une jauge DOIT (MUST) donner leur nombre.
Source : AUD-PER-44 (audit du 2026-12-14) ; porteur du projet, 2026-12-15 (`PT1H` ; jauge, Q-1) ; ENT-17. Statut : [PROPOSITION].

#### Scenario: ENT-20-S1 Passage arrêté à l'échéance
- **GIVEN** trois artistes suivis jamais collectés, la durée maximale réglée à `PT1H`, et une heure écoulée depuis le début du passage à la fin de la collecte du premier
- **WHEN** le passage planifié s'exécute
- **THEN** le premier artiste est collecté et les deux autres ne sont pas commencés : aucune requête MusicBrainz ne les concerne
- **AND** le rapport du passage dit l'arrêt pour durée maximale et la jauge vaut 2

#### Scenario: ENT-20-S2 Reprise au passage suivant
- **GIVEN** le passage de ENT-20-S1 arrêté avec deux artistes restants
- **WHEN** le passage suivant s'exécute sans atteindre son échéance
- **THEN** les deux artistes restants sont collectés avant le premier, lu au passage précédent
- **AND** la jauge vaut 0

#### Scenario: ENT-20-S3 Entité commencée avant l'échéance
- **GIVEN** un label commencé 59 minutes après le début du passage, dont la collecte dure 3 minutes, suivi d'un autre label
- **WHEN** l'échéance passe pendant sa collecte
- **THEN** la collecte du label commencé va au bout et est enregistrée
- **AND** le label suivant n'est pas commencé

#### Scenario: ENT-20-S4 Passage sans échéance atteinte
- **GIVEN** deux artistes suivis et un passage qui se termine avant son échéance
- **WHEN** le passage s'exécute
- **THEN** les deux artistes sont collectés, le rapport ne dit aucune interruption et la jauge vaut 0
