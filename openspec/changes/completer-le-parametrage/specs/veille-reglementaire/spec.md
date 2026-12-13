# Delta de spécification : veille-reglementaire

## ADDED Requirements

### Requirement: REG-12 Réglages réglementaires dans l'IHM
L'IHM DOIT (MUST) afficher aux membres d'un espace ses domaines, leurs règles, leurs experts et les jours de rappel, et permettre à son administrateur de les modifier. Elle DOIT (MUST) ne proposer comme experts que les membres contributeurs ou administrateurs.
Source : porteur, 2026-12-12 ; REG-02 ; REG-07 ; ADR-0030. Statut : [EXIGENCE].

#### Scenario: REG-12-S1 Domaine créé
- **GIVEN** un administrateur d'un espace sans domaine
- **WHEN** il crée le domaine « Paie » avec la règle « mot-clé : bulletin de paie » et une experte
- **THEN** le domaine s'affiche avec sa règle et le nom de l'experte

#### Scenario: REG-12-S2 Experts proposés
- **GIVEN** un espace avec un lecteur et un contributeur
- **WHEN** l'administrateur désigne les experts d'un domaine
- **THEN** le contributeur est proposé et le lecteur ne l'est pas

#### Scenario: REG-12-S3 Domaine supprimé
- **WHEN** l'administrateur supprime un domaine
- **THEN** la page demande confirmation en nommant le domaine et dit que ses règles, ses experts et ses rattachements disparaissent

#### Scenario: REG-12-S4 Règle refusée
- **WHEN** le serveur refuse une règle
- **THEN** la page affiche le motif et garde la saisie

### Requirement: REG-13 Fiches et calendrier dans l'IHM
L'IHM DOIT (MUST) lister les fiches d'un espace visibles de la personne et leur calendrier, et permettre à l'expert d'une fiche de la corriger, de la valider, de la rejeter avec un motif, d'en faire avancer le suivi et d'y associer une demande d'évolution. Elle DOIT (MUST) afficher les mentions de source, d'IA et d'avis juridique de la fiche.
Source : porteur, 2026-12-12 ; REG-04 à REG-08 ; REG-11. Statut : [EXIGENCE].

#### Scenario: REG-13-S1 Validation
- **GIVEN** une experte et une fiche en attente de son domaine, avec un résumé
- **WHEN** elle la valide
- **THEN** la fiche s'affiche comme validée
- **AND** les autres membres de l'espace la voient

#### Scenario: REG-13-S2 Membre non expert
- **GIVEN** un membre qui n'est expert d'aucun domaine
- **THEN** il ne voit que les fiches validées, sans commande d'expertise

#### Scenario: REG-13-S3 Résumé à rédiger
- **GIVEN** une fiche sans résumé
- **WHEN** l'experte la valide
- **THEN** la page affiche le motif du refus et laisse la fiche en attente

#### Scenario: REG-13-S4 Date proposée par l'IA
- **GIVEN** une fiche dont la date d'effet vient de l'IA
- **THEN** la date est présentée comme une proposition à confirmer

#### Scenario: REG-13-S5 Calendrier
- **WHEN** un membre ouvre le calendrier
- **THEN** les fiches validées s'affichent dans l'ordre de leur date d'effet, par pages

### Requirement: REG-14 Lien d'un rappel réglementaire
Le lien d'un rappel réglementaire DOIT (MUST) ouvrir la fiche dans l'espace concerné. Le rappel DOIT (MUST) garder l'adresse du texte officiel parmi ses sources.
Source : porteur, 2026-12-13 ; REG-07 ; ALR-09. Statut : [EXIGENCE].

#### Scenario: REG-14-S1 Rappel reçu
- **GIVEN** une fiche validée F de l'espace E, à un jour de rappel de son entrée en vigueur
- **WHEN** le rappel est produit
- **THEN** son lien vaut l'adresse publique suivie de `/#/espaces/E?partie=reglementaire&fiche=F`
- **AND** ses sources portent l'adresse du texte officiel

#### Scenario: REG-14-S2 Rappel ouvert depuis les alertes du poste
- **GIVEN** le rappel de la fiche F de l'espace E, remis sur le canal du poste
- **WHEN** la personne ouvre ce rappel dans « Alertes »
- **THEN** un lien « Ouvrir dans ARGOS » mène à la fiche F, dans l'application affichée
