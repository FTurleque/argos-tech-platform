# Delta de spécification : notifications-poste

## ADDED Requirements

### Requirement: NOT-11 Permissions et fusibles du client desktop
Le client desktop DOIT (MUST) refuser toute vérification de permission de la page sauf `notifications`, par la même règle que les demandes, et son binaire publié NE DOIT PAS (MUST NOT) admettre les fusibles Electron `RunAsNode`, `EnableNodeOptionsEnvironmentVariable` et `EnableNodeCliInspectArguments`.
Source : AUD-SEC-45 (audit du 2026-12-14) ; ARCH-0061 (Accepté), Décision 4. Statut : [PROPOSITION].

#### Scenario: NOT-11-S1 Vérification d'une permission autre que les notifications
- **GIVEN** le client desktop démarré sur l'IHM
- **WHEN** la page vérifie la permission `geolocation`, `media`, `clipboard-read`, `fullscreen` ou `openExternal`
- **THEN** chaque vérification répond « refusée »
- **AND** la demande de la même permission est refusée aussi

#### Scenario: NOT-11-S2 Notifications admises en vérification et en demande
- **GIVEN** le client desktop démarré sur l'IHM
- **WHEN** la page vérifie puis demande la permission `notifications`
- **THEN** la vérification et la demande répondent « accordée »

#### Scenario: NOT-11-S3 Vérification sans contenu web ou permission inconnue
- **WHEN** Electron vérifie la permission `media` sans contenu web appelant, ou une permission de type inconnu ou vide
- **THEN** la vérification répond « refusée »
- **AND** la réponse ne dépend que du type de permission

#### Scenario: NOT-11-S4 Fusibles du binaire construit
- **GIVEN** l'installeur Windows et l'AppImage Linux construits par la publication
- **WHEN** les fusibles du binaire de chacun sont lus
- **THEN** `RunAsNode`, `EnableNodeOptionsEnvironmentVariable` et `EnableNodeCliInspectArguments` sont désactivés

#### Scenario: NOT-11-S5 Publication refusée avec un fusible actif
- **GIVEN** une configuration d'empaquetage qui laisse actif l'un des trois fusibles
- **WHEN** la publication est déclenchée par une étiquette de version
- **THEN** elle échoue avant la création de la release
- **AND** aucun installeur n'est déposé

#### Scenario: NOT-11-S6 Variables et arguments Node.js sans effet sur le client installé
- **GIVEN** le client installé depuis l'installeur publié
- **WHEN** il est lancé avec `ELECTRON_RUN_AS_NODE=1`, avec `NODE_OPTIONS=--require <script>`, ou avec l'argument `--inspect=9229`
- **THEN** aucun script n'est exécuté comme par Node.js et aucun inspecteur n'écoute sur le port 9229
- **AND** le client démarre comme sans ces réglages
