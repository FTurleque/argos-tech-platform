# Delta de spécification : affichage-personnalise

## ADDED Requirements

### Requirement: AFF-06 Décor propre à la nature d'un élément
Le système DOIT (MUST) réserver le décor d'avis de recherche, d'alerte ou de signalement aux avis de sécurité. Une fiche réglementaire dans « Ma veille » et une actualité dans « Actualités » portent un décor et des intertitres qui nomment leur nature.
Source : demande du porteur (2026-12-03) ; ADR-0023. Statut : [PROPOSITION].

#### Scenario: AFF-06-S1 Actualité
- **GIVEN** un avis de sécurité dans « Ma veille » et une actualité dans « Actualités »
- **WHEN** l'utilisateur ouvre « Actualités »
- **THEN** l'actualité ne porte ni « Avis de recherche », ni « Signalement », ni « Alerte »

### Requirement: AFF-07 Composition de la gazette
Le système DOIT (MUST) composer la mise en page `gazette` comme une page de journal : un titre de journal, une une, des colonnes de largeurs inégales, des encadrés, une lettrine à la une et un sommaire par thème. Elle ne reprend ni image ni nom d'un journal de fiction, garde l'ordre de lecture reçu et tient sur une colonne sur un téléphone.
Source : demande et décision du porteur (2026-12-03) ; AFF-02 ; AFF-05 ; ADR-0023. Statut : [PROPOSITION].

#### Scenario: AFF-07-S1 Grand écran
- **WHEN** la veille est affichée en `gazette` à 1920 px de large
- **THEN** la une occupe plusieurs colonnes et les éléments suivants se répartissent en colonnes de largeurs inégales
- **AND** l'ordre de tabulation suit l'ordre des éléments reçus

#### Scenario: AFF-07-S2 Téléphone
- **WHEN** la veille est affichée à 320 px de large
- **THEN** les éléments s'empilent, sans défilement horizontal ni texte hors de son cadre

#### Scenario: AFF-07-S3 Mêmes faits
- **WHEN** l'utilisateur passe de `classique` à `gazette`
- **THEN** les mêmes éléments, faits, résumés et mentions sont restitués (AFF-02)
