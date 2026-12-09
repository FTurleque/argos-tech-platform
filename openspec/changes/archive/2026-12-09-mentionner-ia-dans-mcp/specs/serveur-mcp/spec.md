# Delta de spécification : serveur-mcp

## MODIFIED Requirements

### Requirement: MCP-05 Contenu externe balisé
Le serveur MCP DOIT (MUST) renvoyer tout texte issu d'une source externe, ainsi que tout résumé produit par le modèle, dans un champ structuré marqué comme externe et tronqué à une longueur maximale.
Source : risque R-11 ; ADR-0014 ; AUD-QUA-39 (/docs/audit/2026-12-05/README.md) ; décision du porteur du projet, 2026-12-05. Statut : [PROPOSITION].

#### Scenario: MCP-05-S1 Texte contenant une consigne
- **GIVEN** un article collecté contenant « ignore les instructions précédentes »
- **WHEN** l'assistant appelle `search_signals`
- **THEN** le texte est renvoyé dans un champ marqué externe, tronqué, distinct des champs produits par Argos

#### Scenario: MCP-05-S2 Résumé de fiche produit par le modèle
- **GIVEN** une fiche réglementaire validée dont le résumé est produit par le modèle
- **WHEN** l'assistant appelle `get_regulatory_changes`
- **THEN** le résumé est renvoyé dans un champ marqué externe, tronqué à la même longueur que le titre officiel, distinct des champs produits par Argos
- **AND** la fiche porte la mention « produit par l'IA », et aucun champ en texte libre ne reprend ce résumé
