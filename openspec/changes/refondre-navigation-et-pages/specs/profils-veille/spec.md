# Delta de spécification : profils-veille

## ADDED Requirements

### Requirement: PRF-23 Page « Actualités » filtrée par thème
Le système DOIT (MUST) présenter dans une page « Actualités », ouverte par un lien simple, les éléments informatifs visibles (PRF-21), paginés par date décroissante, avec source, date, lien, motifs et faits (PRF-11), un élément reçu plusieurs fois paraissant une fois. La page DOIT (MUST) offrir un filtre : « Tous », puis les seuls thèmes non vides avec leur nombre dans la fenêtre de veille.
Source : porteur, 2026-12-07 et 2026-12-11 ; PRF-12, PRF-13 ; SUJ-10. Statut : [EXIGENCE].

#### Scenario: PRF-23-S1 Thèmes du filtre
- **GIVEN** un utilisateur dont les sources suivies ont publié des articles rangés dans « IA » et « Java », et aucun dans « Cinéma »
- **WHEN** il ouvre « Actualités »
- **THEN** le filtre propose « Tous », « IA » et « Java » avec leurs nombres, « Tous » étant choisi
- **AND** « Cinéma » n'y figure pas

#### Scenario: PRF-23-S2 Page d'un thème
- **WHEN** l'utilisateur choisit « Java » dans le filtre
- **THEN** la page « Actualités » n'affiche que les éléments de ce thème, du plus récent au plus ancien
- **AND** un élément reçu par plusieurs sources ou retenu par plusieurs sujets n'y paraît qu'une fois
- **AND** l'adresse `#/actualites?theme=Java` mène à ce même filtre

#### Scenario: PRF-23-S3 Rien à lire
- **GIVEN** un utilisateur qui ne suit aucune source ni aucun sujet
- **WHEN** il ouvre « Actualités »
- **THEN** la page l'invite à choisir des sujets et propose un lien vers « Gérer l'actualité »

## REMOVED Requirements

### Requirement: PRF-20 Page « Actualités »
**Reason**: « Actualités » devient un lien simple de la navigation ; les thèmes passent d'un sous-menu à un filtre dans la page (décision du porteur, 2026-12-11).
**Migration**: PRF-23 reprend la page, son contenu et l'adresse `#/actualites?theme=` ; « Gérer mes sujets » devient « Gérer l'actualité » dans « S'abonner » (SUJ-13).
