# Delta de spécification : alertes-digests

## MODIFIED Requirements

### Requirement: ALR-09 Liens des alertes vers des vues de l'IHM
Le système DOIT (MUST) construire chaque lien d'une alerte, d'un résumé ou d'un rappel depuis l'adresse publique de la plateforme, vers une vue que l'IHM sert : signal, radar de l'espace, opportunité ou fiche réglementaire. Seule exception : le rappel d'une opportunité DOIT (MUST) viser l'adresse officielle de l'appel quand elle est connue (ART-04).
Source : AUD-ARC-22 ; ALR-06 ; SEC-0057 ; REG-14 ; porteur, 2026-12-13 et 2026-12-27. Statut : [EXIGENCE].

#### Scenario: ALR-09-S1 Lien d'un signal
- **GIVEN** l'adresse publique `https://argos.example` et une alerte sur le signal S
- **WHEN** l'alerte est produite
- **THEN** le lien de son élément vaut `https://argos.example/#/signaux/S`
- **AND** ouvert dans l'IHM, il affiche la vue du signal S après connexion

#### Scenario: ALR-09-S2 Liens du radar et des opportunités
- **GIVEN** la même adresse publique
- **WHEN** un rappel du radar de l'espace E ou le rappel d'une opportunité O sans adresse officielle est produit
- **THEN** le lien vaut `https://argos.example/#/espaces/E/radar` ou `https://argos.example/#/profils/artiste/opportunites/O`

#### Scenario: ALR-09-S3 Gabarits couverts par l'IHM
- **GIVEN** les gabarits de lien produits par le serveur
- **WHEN** la suite de tests de l'IHM s'exécute
- **THEN** chaque gabarit correspond à une route déclarée de l'IHM, sinon la suite échoue

#### Scenario: ALR-09-S4 Lien d'une fiche réglementaire
- **GIVEN** la même adresse publique
- **WHEN** le rappel de la fiche réglementaire F de l'espace E est produit
- **THEN** le lien vaut `https://argos.example/#/espaces/E?partie=reglementaire&fiche=F` (REG-14-S1)

#### Scenario: ALR-09-S5 Adresse publique terminée par une barre oblique
- **GIVEN** l'adresse publique `https://argos.example/` et une alerte sur le signal S
- **WHEN** l'alerte est produite
- **THEN** le lien de son élément vaut `https://argos.example/#/signaux/S`, sans barre oblique doublée

#### Scenario: ALR-09-S6 Rappel d'une opportunité dont l'adresse officielle est connue
- **GIVEN** une opportunité collectée avec l'adresse `https://www.culture.gouv.fr/AAP-J7`
- **WHEN** le rappel de sa date limite est produit
- **THEN** le lien de son élément vaut `https://www.culture.gouv.fr/AAP-J7`
