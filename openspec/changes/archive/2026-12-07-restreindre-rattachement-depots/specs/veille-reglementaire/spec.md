# Delta de spécification : veille-reglementaire

## ADDED Requirements

### Requirement: REG-10 Demande d'évolution lue pour les seuls propriétaires admis
Le système NE DOIT PAS (MUST NOT) interroger une forge dotée d'un jeton du serveur sur une demande d'évolution dont le dépôt a un propriétaire non admis par l'exploitant pour cette forge ; il DOIT (MUST) alors refuser l'association, après les contrôles de REG-09, sans modifier la fiche.
Source : AUD-SEC-34 (/docs/audit/2026-11-28/findings.md) ; REG-09 ; INV-15 ; porteur du projet, 2026-11-29, Q-4. Statut : [PROPOSITION].

#### Scenario: REG-10-S1 Demande d'un dépôt non admis
- **GIVEN** une fiche « impact produit » visible de son expert, un jeton GitHub configuré et l'organisation `autre` absente des propriétaires admis de GitHub
- **WHEN** l'expert associe l'adresse d'un ticket du dépôt `autre/prive`
- **THEN** la réponse est 400 `DEMANDE_NON_ADMISE` avec l'attribut `adresse` et un message qui nomme le propriétaire refusé
- **AND** aucune requête n'est envoyée à la forge et la fiche n'est pas modifiée

#### Scenario: REG-10-S2 Demande d'un dépôt admis
- **GIVEN** une fiche « impact produit » visible de son expert, un jeton GitLab configuré et le groupe `editeur` parmi les propriétaires admis de GitLab
- **WHEN** l'expert associe l'adresse d'une demande de fusion existante du projet `editeur/produit/portail`
- **THEN** la demande est associée avec l'état lu sur la forge et l'association est historisée sur la fiche

#### Scenario: REG-10-S3 Forge sans jeton exemptée
- **GIVEN** une fiche « impact produit » visible de son expert et aucun jeton GitHub configuré
- **WHEN** l'expert associe l'adresse d'un ticket existant d'un dépôt GitHub public, quel que soit son propriétaire
- **THEN** la demande est associée avec l'état lu sans jeton sur la forge

#### Scenario: REG-10-S4 Appelant non autorisé et dépôt non admis
- **GIVEN** une fiche « impact produit » d'un espace dont l'appelant n'est pas membre, et un ticket d'un dépôt dont le propriétaire n'est pas admis
- **WHEN** l'appelant associe l'adresse de ce ticket à la fiche
- **THEN** la réponse est celle d'une fiche inexistante (REG-09-S1), sans mention du propriétaire
- **AND** aucune requête n'est envoyée à la forge
