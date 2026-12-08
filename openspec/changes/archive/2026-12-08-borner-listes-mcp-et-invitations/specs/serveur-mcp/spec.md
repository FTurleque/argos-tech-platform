# Delta de spécification : serveur-mcp

## ADDED Requirements

### Requirement: MCP-09 Réponse de check_dependency bornée
Le serveur MCP DOIT (MUST) rendre au plus 50 failles par appel de `check_dependency`, celles qui affectent la version puis celles à vérifier, chacune par gravité décroissante puis identifiant, avec le total des failles trouvées et l'indication d'une réponse tronquée ; le constat compte toutes les failles.
Source : AUD-PER-40 ; MCP-02 ; décision du porteur du projet, 2026-12-05. Statut : [PROPOSITION] ; borne et ordre : [DÉCISION].

#### Scenario: MCP-09-S1 Paquet touché par plus de failles que la borne
- **GIVEN** un paquet touché par 51 failles connues pour une version donnée, dont une seule affecte la version et vient en dernier dans l'ordre des identifiants
- **WHEN** l'assistant appelle `check_dependency` pour ce paquet et cette version
- **THEN** la réponse contient exactement 50 failles, dont la faille qui affecte la version, en premier
- **AND** elle indique qu'elle est tronquée et porte un total de 51, que la phrase de constat reprend

#### Scenario: MCP-09-S2 Paquet sous la borne
- **GIVEN** un paquet touché par deux failles connues pour une version donnée
- **WHEN** l'assistant appelle `check_dependency` pour ce paquet et cette version
- **THEN** la réponse contient les deux failles et un total de 2
- **AND** elle indique qu'elle n'est pas tronquée

#### Scenario: MCP-09-S3 Dépendance inconnue
- **WHEN** l'assistant appelle `check_dependency` pour un composant inconnu d'Argos
- **THEN** la réponse porte un total de 0 et n'est pas tronquée
- **AND** elle indique qu'aucune information n'est connue, comme MCP-02-S2

#### Scenario: MCP-09-S4 Ordre des failles d'une réponse tronquée
- **GIVEN** un paquet touché, pour une version donnée, par plus de 50 failles qui affectent la version ou sont à vérifier, de gravités différentes
- **WHEN** l'assistant appelle `check_dependency` pour ce paquet et cette version
- **THEN** la réponse rend d'abord les failles qui affectent la version, puis celles à vérifier
- **AND** chaque groupe est trié par gravité décroissante, puis par identifiant à gravité égale
