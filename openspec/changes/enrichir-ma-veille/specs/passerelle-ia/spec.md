# Delta de spécification : passerelle-ia

## ADDED Requirements

### Requirement: IAG-06 Résumé en français d'un élément de veille
Le système DOIT (MUST), pour un utilisateur qui choisit « faits et résumé », ajouter aux faits un résumé en français produit par la passerelle, signalé comme tel avec ses sources (IAG-05). Les faits restent affichés quand le résumé manque, et l'affichage de la veille NE DOIT PAS (MUST NOT) attendre le modèle.
Source : demande du porteur (2026-12-03) ; ADR-0029 ; IAG-01 à IAG-05. Statut : [PROPOSITION].

#### Scenario: IAG-06-S1 Résumé disponible
- **GIVEN** un élément dont le résumé a été produit
- **WHEN** un utilisateur ayant choisi « faits et résumé » le consulte
- **THEN** il lit les faits et le résumé, avec la mention « produit par l'IA » et les sources

#### Scenario: IAG-06-S2 Résumé pas encore produit
- **WHEN** un élément sans résumé est affiché
- **THEN** la page paraît sans attendre, avec les faits et la mention que le résumé n'est pas disponible
- **AND** la production du résumé est demandée en arrière-plan

#### Scenario: IAG-06-S3 IA désactivée, quota épuisé ou modèle en panne
- **WHEN** la passerelle refuse ou échoue
- **THEN** les faits restent affichés, sans résumé
- **AND** l'issue est journalisée selon IAG-01

#### Scenario: IAG-06-S4 Choix « faits seuls »
- **GIVEN** un utilisateur ayant choisi les faits seuls, valeur par défaut
- **WHEN** il consulte sa veille
- **THEN** aucun résumé n'est affiché et aucun appel au modèle n'est déclenché pour lui

#### Scenario: IAG-06-S5 Contenu piégé
- **GIVEN** un article contenant une consigne destinée au modèle
- **WHEN** son résumé est produit
- **THEN** aucune donnée d'impact, de droit ni de préférence n'est modifiée (WEB-04)
