# Delta de spécification : notifications-poste

## ADDED Requirements

### Requirement: NOT-07 Adresse du serveur et émetteur du poste
Le client desktop DOIT (MUST) appeler le serveur et l'émetteur réglés pour le poste, sans dépendre d'une adresse fixée au build de l'interface embarquée, et conserver ce réglage après l'installation d'une mise à jour publiée.
Source : AUD-DEP-29, AUD-DOC-04 (`/docs/audit/2026-11-28/findings.md`) ; sprint 2 ; ADR-0022 (Accepté) décision 3, partiellement remplacée par ADR-0047 (Accepté) [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D1]. Statut : [PROPOSITION].

#### Scenario: NOT-07-S1 Client emballé pour un serveur distant
- **GIVEN** un client desktop emballé avec l'adresse d'un serveur distant et son émetteur public
- **WHEN** l'utilisateur ouvre l'application
- **THEN** les appels de l'interface et la lecture de l'émetteur visent ce serveur
- **AND** la politique de sécurité du contenu autorise ce serveur et cet émetteur, et aucun autre

#### Scenario: NOT-07-S2 Variable du poste prioritaire
- **GIVEN** un client emballé pour un serveur A et une variable du poste désignant un serveur B
- **WHEN** l'utilisateur ouvre l'application
- **THEN** l'interface appelle le serveur B
- **AND** la politique de sécurité du contenu autorise le serveur B

#### Scenario: NOT-07-S3 Mise à jour publiée sans adresse
- **GIVEN** un poste dont le client vise le serveur A par son emballage
- **WHEN** une version publiée, emballée sans adresse, est installée sur ce poste
- **THEN** le client continue d'appeler le serveur A et son émetteur
- **AND** l'utilisateur n'a rien à ressaisir

#### Scenario: NOT-07-S4 Installeur publié sans adresse figée
- **GIVEN** un installeur produit par la publication
- **WHEN** son contenu est inspecté
- **THEN** l'interface embarquée ne contient aucune adresse de serveur `localhost` figée

### Requirement: NOT-08 Nouvelle version annoncée, jamais installée automatiquement
Le client desktop NE DOIT PAS (MUST NOT) télécharger ni installer automatiquement une nouvelle version ; il DOIT (MUST) l'annoncer et renvoyer à la page de la release, où l'installeur est vérifiable par attestation de provenance.
Source : AUD-SEC-33, AUD-DEP-15 (`/docs/audit/2026-11-28/findings.md`) ; sprint 2 ; [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3] ; ADR-0048 (Accepté) remplace la partie mise à jour d'ADR-0042 (Accepté). Statut : [PROPOSITION].

#### Scenario: NOT-08-S1 Nouvelle version disponible
- **GIVEN** une version plus récente publiée comme dernière version
- **WHEN** le client la détecte au démarrage
- **THEN** aucun fichier de cette version n'est téléchargé
- **AND** rien n'est installé, ni à la fermeture de l'application ni au démarrage suivant
- **AND** une notification annonce la version disponible et le journal du client la consigne

#### Scenario: NOT-08-S2 Annonce renvoyant à la release
- **GIVEN** une notification annonçant une nouvelle version
- **WHEN** l'utilisateur la sélectionne
- **THEN** la page de la release de cette version s'ouvre dans le navigateur
- **AND** l'installeur proposé sur cette page est vérifiable par son attestation de provenance avant installation

#### Scenario: NOT-08-S3 Mise à jour coupée sur le poste
- **GIVEN** la recherche de mise à jour désactivée par la variable du poste
- **WHEN** l'utilisateur ouvre l'application
- **THEN** aucune version n'est recherchée, téléchargée ni installée

### Requirement: NOT-09 Version proposée seulement si issue de main, vérifiée et approuvée
Une version du client desktop NE DOIT PAS (MUST NOT) être proposée aux postes si son commit n'est pas sur la branche principale, si les tests du client et de l'interface ou l'audit des dépendances au seuil de la CI échouent, ou sans approbation du mainteneur.
Source : AUD-DEP-30, fusionne AUD-TST-28 (`/docs/audit/2026-11-28/findings.md`) ; sprint 2 ; [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D5]. Statut : [PROPOSITION].

#### Scenario: NOT-09-S1 Étiquette posée hors de la branche principale
- **GIVEN** une étiquette de version posée sur un commit absent de la branche principale
- **WHEN** la publication est déclenchée
- **THEN** elle échoue avant toute construction d'installeur
- **AND** aucune release n'est publiée et aucune version n'est proposée aux postes

#### Scenario: NOT-09-S2 Vérification en échec
- **GIVEN** une étiquette posée sur un commit de la branche principale dont un test du client échoue, ou dont une dépendance présente une vulnérabilité au seuil de l'intégration continue
- **WHEN** la publication est déclenchée
- **THEN** elle échoue avant toute construction d'installeur
- **AND** aucune release n'est publiée

#### Scenario: NOT-09-S3 Version conforme
- **GIVEN** une étiquette égale à la version du client, posée sur un commit de la branche principale dont toutes les vérifications réussissent
- **WHEN** la publication est déclenchée et que le mainteneur l'approuve
- **THEN** la release est publiée comme dernière version avec ses installeurs, empreintes et attestation de provenance

#### Scenario: NOT-09-S4 Publication non approuvée
- **GIVEN** une étiquette égale à la version du client, posée sur un commit de la branche principale dont toutes les vérifications réussissent
- **WHEN** le mainteneur rejette la publication, ou ne l'approuve pas dans le délai de l'environnement
- **THEN** aucun fichier n'est déposé dans une release
- **AND** aucune version n'est proposée aux postes
