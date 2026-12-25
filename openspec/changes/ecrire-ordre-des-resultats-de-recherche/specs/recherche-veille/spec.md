## MODIFIED Requirements

### Requirement: RCH-01 Recherche plein texte
Le système DOIT (MUST) renvoyer les éléments autorisés dont le titre, le résumé ou le contenu correspondent aux mots recherchés, du plus pertinent au moins pertinent ; à pertinence égale, du plus récent au plus ancien, puis par identifiant.
Source : DATA-0054. Statut : [EXIGENCE].

#### Scenario: RCH-01-S1 Mot trouvé
- **WHEN** l'utilisateur recherche « Oracle correctif »
- **THEN** les éléments correspondants sont renvoyés, les plus pertinents en premier

#### Scenario: RCH-01-S2 Aucun résultat
- **WHEN** l'utilisateur recherche un mot absent de tout élément
- **THEN** une liste vide est renvoyée avec un message explicite

#### Scenario: RCH-01-S3 Pertinence égale
- **GIVEN** deux éléments autorisés de même pertinence pour le mot recherché, publiés à des dates différentes
- **WHEN** l'utilisateur lance la recherche
- **THEN** le plus récent paraît avant le plus ancien
