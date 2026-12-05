# Delta de spécification : profils-veille

## MODIFIED Requirements

### Requirement: PRF-07 Restitution de « Ma veille » dans la cible de latence
Le système DOIT (MUST) restituer `GET /api/v1/me/veille` avec un p95 inférieur à 500 ms, mesuré par la campagne de performance, y compris pour le membre d'un petit espace dans une table d'impacts volumineuse et avec des abonnements `PERSONAL`, sans modifier le contenu restitué (PRF-02, PRF-05).
Source : décisions K2 et K3 du porteur du projet (2026-11-19) ; arc42 §10.2 Q-05 ; PERF-01 ; AUD-PER-06, AUD-PER-26, AUD-PER-43 ; porteur, 2026-12-05 (Q-1). Statut : [PROPOSITION].

#### Scenario: PRF-07-S1 Ma veille dans la cible avec le jeu de référence
- **GIVEN** la pile de test locale chargée du jeu de référence : un espace de 20 projets de 100 composants, 1 000 avis et 20 000 impacts
- **AND** un utilisateur membre de cet espace, au profil actif `developpeur`, avec un abonnement `PERSONAL`
- **WHEN** la campagne de performance appelle `GET /api/v1/me/veille` 200 fois avec 4 clients simultanés, après échauffement
- **THEN** le rapport indique pour cette opération un p95 inférieur à 500 ms

#### Scenario: PRF-07-S2 Contenu restitué inchangé
- **GIVEN** des avis aux dates distinctes, dont un sans date de publication, qui impactent plusieurs projets de l'espace d'un utilisateur
- **AND** un impact écarté et un projet d'un espace dont l'utilisateur n'est pas membre
- **WHEN** l'utilisateur consulte sa veille
- **THEN** les éléments restitués, leurs champs et leur ordre sont ceux de l'union de ses profils actifs (PRF-02), du plus récent au plus ancien
- **AND** aucun impact écarté ni aucun projet d'un espace dont il n'est pas membre n'est restitué

#### Scenario: PRF-07-S3 Petit espace dans une grande table
- **GIVEN** une table d'au moins 500 000 impacts, majoritairement résolus, répartis entre plusieurs espaces de tailles différentes
- **AND** un utilisateur membre d'un seul espace qui compte moins de 200 impacts ouverts ou confirmés, avec des abonnements `PERSONAL` par paquet et par technologie
- **WHEN** la campagne de performance appelle `GET /api/v1/me/veille` pour cet utilisateur
- **THEN** le rapport indique pour cette opération un p95 inférieur à 500 ms

#### Scenario: PRF-07-S4 Avis aux textes longs
- **GIVEN** le jeu de référence de PRF-07-S1, dont chaque avis impactant porte un texte de source de plus de 20 000 caractères en Markdown
- **WHEN** la campagne de performance appelle `GET /api/v1/me/veille` en page 0 puis en page profonde, de taille 50 et de taille 200
- **THEN** le rapport indique pour chaque opération un p95 inférieur à 500 ms
- **AND** chaque élément porte l'extrait de PRF-11-S7, identique à celui d'un texte court de même début
- **AND** l'extrait est coupé dans le texte réduit enregistré avec l'avis, sans analyse du texte de la source à la consultation

### Requirement: PRF-10 Total exact de « Ma veille », sans troncature silencieuse
Le système DOIT (MUST) rendre dans `total` de « Ma veille » le nombre exact d'éléments de l'union (PRF-02, abonnements `PERSONAL`) et rendre chacun atteignable par pagination ; il NE DOIT PAS (MUST NOT) omettre un avis ou une fiche réglementaire au-delà d'un nombre fixe d'impacts ou de fiches lus.
Source : AUD-PER-37 (audits du 2026-11-28 et du 2026-12-05) ; PRF-09 ; ADR-0040 ; sans profondeur maximale : porteur, 2026-11-29, Q-3. Statut : [PROPOSITION].

#### Scenario: PRF-10-S1 Plus de 200 impacts actifs
- **GIVEN** un utilisateur au profil actif `developpeur`, membre d'un espace dont 260 avis distincts impactent des projets par 450 impacts `ouvert` ou `confirmé`
- **WHEN** il appelle `GET /api/v1/me/veille` sans paramètre de page
- **THEN** `total` vaut 260
- **AND** la lecture des pages 0 à 5 de taille 50 restitue les 260 avis, chacun une seule fois, dans l'ordre de PRF-09

#### Scenario: PRF-10-S2 Avis retenu à la fois par un profil et par un abonnement
- **GIVEN** un avis qui impacte un projet de l'utilisateur et qu'un de ses abonnements `PERSONAL` retient aussi
- **WHEN** il consulte « Ma veille »
- **THEN** l'avis est restitué une seule fois, avec ses rubriques et l'abonnement qui l'a retenu
- **AND** il n'est compté qu'une fois dans `total`

#### Scenario: PRF-10-S3 Dernière page
- **GIVEN** une veille de 260 éléments
- **WHEN** l'utilisateur demande la page 5 de taille 50, puis la page 6
- **THEN** la page 5 contient les 10 derniers éléments et la page 6 n'en contient aucun
- **AND** `total` vaut 260 dans les deux réponses
- **AND** la page 100 de taille 50 est acceptée (aucune profondeur maximale) et ne contient aucun élément

#### Scenario: PRF-10-S4 Impacts hors périmètre exclus du total
- **GIVEN** un avis qui n'impacte qu'un projet d'un espace dont l'utilisateur n'est pas membre, ou seulement par des impacts `résolu` ou `écarté`
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** cet avis n'est ni restitué ni compté dans `total`, sauf s'il est retenu par un de ses abonnements `PERSONAL`

#### Scenario: PRF-10-S5 Plus de 200 fiches réglementaires validées
- **GIVEN** un utilisateur au profil actif `expert-metier`, membre de deux espaces qui comptent ensemble 260 fiches réglementaires validées et 15 fiches en attente de validation
- **WHEN** il lit les pages 0 à 5 de taille 50 de « Ma veille »
- **THEN** `total` vaut 260 dans chaque réponse
- **AND** les 260 fiches validées sont restituées, chacune une seule fois, dans l'ordre de PRF-09, et aucune fiche en attente

## ADDED Requirements

### Requirement: PRF-17 Page de « Ma veille » en un nombre fixe de lectures
Le système DOIT (MUST) composer une page de « Ma veille » en un nombre de requêtes à la base qui ne dépend ni du nombre d'avis ni du nombre de fiches réglementaires de la page, ni du nombre d'impacts, de paquets ou de projets de chacun, sans changer les éléments restitués (PRF-02, PRF-10, PRF-11).
Source : AUD-TST-39 (/docs/audit/2026-12-05/README.md) ; COR-13 ; PRF-07. Statut : [PROPOSITION].

#### Scenario: PRF-17-S1 Une page d'un élément et une page de plusieurs
- **GIVEN** deux utilisateurs aux profils actifs `developpeur` et `expert-metier`, l'un avec une veille d'un avis impactant et d'une fiche validée, l'autre avec 30 avis impactants touchant chacun plusieurs projets et paquets et 20 fiches validées
- **WHEN** chacun lit la page 0 de taille 50 de « Ma veille »
- **THEN** les deux lectures exécutent le même nombre de requêtes à la base

#### Scenario: PRF-17-S2 Avis retenus par les abonnements
- **GIVEN** un utilisateur dont un abonnement `PERSONAL` retient un avis, puis dix avis, en plus de ses avis impactants
- **WHEN** il lit la page 0 de « Ma veille » dans chacune des deux situations
- **THEN** les deux lectures exécutent le même nombre de requêtes à la base
