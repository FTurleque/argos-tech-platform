# Delta de spécification : veille-reglementaire

## ADDED Requirements

### Requirement: REG-11 Calendrier des entrées en vigueur paginé, total exact
Le système DOIT (MUST) restituer le calendrier des entrées en vigueur (`GET /api/v1/reglementaire/calendrier`) par pages au format commun des listes, dans l'ordre chronologique des dates d'effet puis de la référence du texte, avec dans `total` le nombre exact de fiches validées visibles de la période ; il NE DOIT PAS (MUST NOT) omettre une fiche au-delà d'un nombre fixe de fiches lues.
Source : AUD-PER-37 ; REG-07 ; ADR-0040 (Accepté) ; PERF-03. Statut : [PROPOSITION].

#### Scenario: REG-11-S1 Plus de 200 entrées en vigueur
- **GIVEN** un membre d'un espace qui compte 260 fiches validées entrant en vigueur dans les douze mois à venir
- **WHEN** il lit les pages 0 à 5 de taille 50 du calendrier sans autre paramètre
- **THEN** `total` vaut 260 dans chaque réponse
- **AND** les 260 fiches sont restituées, chacune une seule fois, de la date d'effet la plus proche à la plus lointaine

#### Scenario: REG-11-S2 Première page par défaut
- **GIVEN** un membre dont le calendrier compte 60 fiches sur la période
- **WHEN** il appelle le calendrier sans paramètre de page
- **THEN** la réponse contient les 50 premières fiches, `page` = 0, `size` = 50 et `total` = 60

#### Scenario: REG-11-S3 Fiches hors périmètre
- **GIVEN** des fiches en attente de validation dans l'espace du membre et des fiches validées d'un espace dont il n'est pas membre, sur la même période
- **WHEN** il lit le calendrier
- **THEN** ces fiches ne sont ni restituées ni comptées dans `total`

#### Scenario: REG-11-S4 Paramètre de page invalide
- **WHEN** un membre appelle le calendrier avec `size=abc`
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `size`
- **AND** aucune fiche n'est restituée
