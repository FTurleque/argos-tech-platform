# Delta de spécification : abonnements-veille

## ADDED Requirements

### Requirement: ABO-10 Filtre sujet
Le système DOIT (MUST) accepter dans un abonnement un filtre `SUJET` dont la valeur est l'identifiant d'un sujet du catalogue, et DOIT (MUST) l'interpréter à chaque restitution selon la fiche courante du sujet : ses technologies, paquets et sources choisissent des signaux publics comme les filtres correspondants, sous réserve de sa règle de sélection (SUJ-09), ses produits du calendrier des sorties apportent leurs versions et fins de support. Un filtre `SUJET` qui désigne un sujet absent du catalogue est refusé à la création et ne retient aucun élément s'il existait déjà.
Source : demande du porteur du projet, 2026-11-29 ; ABO-04 ; SUJ-03, SUJ-08 ; ADR-0044 (Proposé). Statut : [PROPOSITION].

#### Scenario: ABO-10-S1 Fiche modifiée
- **GIVEN** un abonnement au filtre `SUJET=openjdk`, puis une version de la fiche `openjdk` qui ajoute le produit `amazon-corretto`
- **WHEN** l'abonnement est restitué
- **THEN** les versions et fins de support d'`amazon-corretto` sont restituées avec celles des autres produits de la fiche

#### Scenario: ABO-10-S2 Sujet inconnu à la création
- **WHEN** un utilisateur crée un abonnement au filtre `SUJET=inexistant`
- **THEN** la création est refusée par une réponse 400 nommant le filtre

#### Scenario: ABO-10-S3 Critères équivalents
- **GIVEN** une fiche `python` dont la seule technologie est `python`
- **WHEN** un abonnement au filtre `SUJET=python` et un abonnement au filtre `TECHNOLOGY=python` sont restitués
- **THEN** ils retiennent les mêmes signaux publics
