# Delta de spécification : catalogue-sujets

## ADDED Requirements

### Requirement: SUJ-14 Texte cherché compté sans accents
Le catalogue des sujets DOIT (MUST) refuser (400, paramètre `q`) un texte non vide qui ne compte aucun caractère une fois sans accents, avant toute recherche ; un texte d'un caractère reste admis, et un texte absent ou blanc ne restreint pas le catalogue (SUJ-02).
Source : décision du porteur, 2026-12-18 (règle d'ENT-22). Statut : [EXIGENCE].

#### Scenario: SUJ-14-S1 Texte sans caractère une fois sans accents
- **WHEN** un utilisateur cherche un texte fait seulement d'accents détachés
- **THEN** la recherche est refusée en 400, le paramètre `q` nommé
