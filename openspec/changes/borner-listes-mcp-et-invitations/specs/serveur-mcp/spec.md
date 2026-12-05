# Delta de spécification : serveur-mcp

## ADDED Requirements

### Requirement: MCP-09 Réponse de check_dependency bornée
Le serveur MCP DOIT (MUST) rendre au plus un nombre fixe de failles par appel de `check_dependency`, celles qui affectent la version en premier, avec le total des failles trouvées et l'indication d'une réponse tronquée ; le constat compte toutes les failles.
Source : AUD-PER-40 ; MCP-02 ; borne : Q-1 de `borner-listes-mcp-et-invitations`. Statut : [PROPOSITION].

#### Scenario: MCP-09-S1 Paquet touché par plus de failles que la borne
- **GIVEN** un paquet touché par plus de failles connues que la borne de l'outil, pour une version donnée
- **WHEN** l'assistant appelle `check_dependency` pour ce paquet et cette version
- **THEN** la réponse contient exactement la borne de failles, celles qui affectent la version en premier
- **AND** elle indique qu'elle est tronquée et porte le nombre total de failles, que la phrase de constat reprend

#### Scenario: MCP-09-S2 Paquet sous la borne
- **GIVEN** un paquet touché par deux failles connues pour une version donnée
- **WHEN** l'assistant appelle `check_dependency` pour ce paquet et cette version
- **THEN** la réponse contient les deux failles et un total de 2
- **AND** elle indique qu'elle n'est pas tronquée

#### Scenario: MCP-09-S3 Dépendance inconnue
- **WHEN** l'assistant appelle `check_dependency` pour un composant inconnu d'Argos
- **THEN** la réponse porte un total de 0 et n'est pas tronquée
- **AND** elle indique qu'aucune information n'est connue, comme MCP-02-S2
