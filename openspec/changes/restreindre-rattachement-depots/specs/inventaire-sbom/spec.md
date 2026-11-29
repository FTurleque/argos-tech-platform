# Delta de spécification : inventaire-sbom

## ADDED Requirements

### Requirement: INV-15 Dépôts limités aux propriétaires admis
Pour une forge dotée d'un jeton du serveur, le système DOIT (MUST) refuser le rattachement d'un dépôt dont le propriétaire n'est pas admis par l'exploitant pour cette forge, et NE DOIT PAS (MUST NOT) interroger la forge pour importer un dépôt rattaché non admis, qui reste rattaché.
Source : AUD-SEC-34 (/docs/audit/2026-11-28/findings.md) ; sprints.md « Sprint 1 » ; porteur du projet, 2026-11-29, Q-1 à Q-3. Statut : [PROPOSITION].

#### Scenario: INV-15-S1 Propriétaire admis
- **GIVEN** un administrateur de l'espace E, un jeton GitHub configuré et l'organisation GitHub `org` parmi les propriétaires admis de GitHub
- **WHEN** il rattache le dépôt GitHub `org/portail` à un projet de E
- **THEN** la réponse est 201 et la synthèse de l'inventaire liste `org/portail`

#### Scenario: INV-15-S2 Rattachement hors liste
- **GIVEN** un administrateur de l'espace E, un jeton GitHub configuré et l'organisation `autre` absente des propriétaires admis de GitHub
- **WHEN** il rattache le dépôt GitHub `autre/prive` à un projet de E
- **THEN** la réponse est 400 `DONNEE_INVALIDE` avec l'attribut `depot` et un message qui nomme le propriétaire refusé
- **AND** aucun dépôt n'est enregistré et la forge ne reçoit aucune requête

#### Scenario: INV-15-S3 Création de projet avec un premier dépôt hors liste
- **GIVEN** un administrateur de l'espace E et un jeton configuré pour la forge du dépôt
- **WHEN** il crée un projet en indiquant un dépôt dont le propriétaire n'est pas admis
- **THEN** la réponse est 400 `DONNEE_INVALIDE` avec l'attribut `depot`
- **AND** aucun projet ni dépôt n'est enregistré

#### Scenario: INV-15-S4 Propriétaire indéterminable
- **GIVEN** un jeton GitLab configuré
- **WHEN** un administrateur d'espace rattache un dépôt GitLab désigné par un identifiant numérique
- **THEN** la réponse est 400 `DONNEE_INVALIDE` avec l'attribut `depot`, le chemin `groupe/projet` étant demandé
- **AND** aucun dépôt n'est enregistré

#### Scenario: INV-15-S5 Dépôt déjà rattaché devenu non admis
- **GIVEN** un projet rattaché au dépôt `ancien/depot`, dont le propriétaire ne figure plus parmi les propriétaires admis réglés au démarrage
- **WHEN** le passage planifié importe ce projet, ou un contributeur relance son import
- **THEN** l'issue de ce dépôt est `REJECTED`, motif « propriétaire non admis », visible dans les échecs d'import du projet, et l'inventaire en place est conservé
- **AND** le dépôt reste rattaché au projet, la forge ne reçoit aucune requête pour ce dépôt et les autres dépôts du projet sont importés

#### Scenario: INV-15-S6 Forge sans jeton exemptée
- **GIVEN** aucun jeton GitLab configuré et aucun propriétaire admis réglé pour GitLab
- **WHEN** un administrateur d'espace rattache le dépôt GitLab `groupe/projet` à un projet de son espace
- **THEN** la réponse est 201 et le dépôt est importé par une lecture sans jeton

#### Scenario: INV-15-S7 Jeton configuré et liste vide
- **GIVEN** un jeton GitHub configuré et une liste de propriétaires admis de GitHub vide
- **WHEN** un administrateur d'espace rattache un dépôt GitHub, quel que soit son propriétaire
- **THEN** la réponse est 400 `DONNEE_INVALIDE` avec l'attribut `depot`
- **AND** aucun dépôt n'est enregistré et la forge ne reçoit aucune requête
