# Delta de spécification : profil-artiste

## MODIFIED Requirements

### Requirement: ART-07 Vues de l'IHM du profil artiste
Le système DOIT (MUST) offrir dans l'IHM, web et desktop, dans la page « Profil », le choix des disciplines et territoires suivis, les opportunités rapprochées, le résumé d'une opportunité, les sources vérifiées et les rubriques de veille de l'utilisateur, à une adresse stable par opportunité.
Source : AUD-ARC-15 ; ART-02, ART-03, ART-05 ; AUD-ARC-22 ; porteur du projet, 2026-12-05. Statut : [PROPOSITION].

#### Scenario: ART-07-S1 Choix des suivis
- **GIVEN** un utilisateur connecté sans suivi, profil artiste actif
- **WHEN** il choisit une discipline et un territoire dans la page « Profil » puis enregistre
- **THEN** ses suivis sont enregistrés et la liste des opportunités rapprochées s'affiche

#### Scenario: ART-07-S2 Suivis requis
- **GIVEN** un utilisateur sans suivi, profil artiste actif
- **WHEN** il ouvre la page « Profil »
- **THEN** elle affiche le message indiquant que des suivis sont requis, sans liste

#### Scenario: ART-07-S3 Adresse d'une opportunité
- **GIVEN** une opportunité rapprochée d'identifiant O
- **WHEN** l'utilisateur ouvre l'adresse de l'opportunité O
- **THEN** la page met en avant l'opportunité O et propose son résumé, marqué comme produit par l'IA lorsqu'il l'est
