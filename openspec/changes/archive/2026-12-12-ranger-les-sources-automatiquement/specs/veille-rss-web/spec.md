# Delta de spécification : veille-rss-web

## ADDED Requirements

### Requirement: WEB-11 Thème attribué automatiquement
Le système DOIT (MUST) attribuer un thème à une source web ajoutée, et une fois aux sources existantes sans thème : le libellé du sujet dont elle est une source éditoriale, sinon la catégorie déclarée par son flux, nettoyée et admise par WEB-08, sinon aucun. Il DOIT (MUST) signaler un thème attribué ainsi et NE DOIT PAS (MUST NOT) remplacer un thème choisi ou retiré à la main.
Source : porteur du projet, 2026-12-11 ; WEB-08 ; SUJ-12 ; WEB-04. Statut : [EXIGENCE].

#### Scenario: WEB-11-S1 Source d'un sujet
- **GIVEN** une source éditoriale du sujet `java`, sans thème
- **WHEN** la reprise est appliquée
- **THEN** la source est rangée dans « Java », signalé comme automatique

#### Scenario: WEB-11-S2 Catégorie du flux
- **GIVEN** un flux qui déclare la catégorie « Intelligence artificielle » et n'appartient à aucun sujet
- **WHEN** son propriétaire l'ajoute
- **THEN** la source est rangée dans « Intelligence artificielle », signalé comme automatique

#### Scenario: WEB-11-S3 Catégorie refusée
- **GIVEN** un flux qui déclare une catégorie vide, trop longue ou réservée
- **WHEN** son propriétaire l'ajoute
- **THEN** la source n'a pas de thème
- **AND** l'ajout de la source réussit

#### Scenario: WEB-11-S4 Choix manuel conservé
- **GIVEN** une source dont le propriétaire a retiré le thème à la main
- **WHEN** la reprise est rejouée
- **THEN** la source reste sans thème

#### Scenario: WEB-11-S5 Correction
- **GIVEN** une source rangée automatiquement dans « Java »
- **WHEN** son propriétaire la range dans « JVM »
- **THEN** la source relève de « JVM », signalé comme choisi
