# Delta de spécification : passerelle-ia

## ADDED Requirements

### Requirement: IAG-07 Sortie du modèle bornée
Le système DOIT (MUST) borner le nombre de jetons que le modèle peut produire pour chaque demande, par une valeur de configuration positive, globale et remplaçable par tâche. Une sortie coupée à la borne NE DOIT PAS (MUST NOT) être diffusée.
Source : recette R-9 du 2026-12-11 (sortie de plus de 900 jetons jusqu'au délai) ; décision du porteur du 2026-12-11 ; IAG-04. Statut : [PROPOSITION].

#### Scenario: IAG-07-S1 Borne transmise au modèle
- **GIVEN** une borne de sortie configurée pour la tâche, ou à défaut pour toutes les tâches
- **WHEN** la passerelle transmet une demande au modèle
- **THEN** la requête porte cette borne
- **AND** une borne nulle ou négative empêche le démarrage

#### Scenario: IAG-07-S2 Sortie coupée à la borne
- **WHEN** le modèle atteint la borne avant d'avoir terminé sa réponse
- **THEN** la sortie est rejetée comme non conforme et l'issue journalisée avec les jetons produits
- **AND** aucun résumé n'est diffusé pour cet élément

### Requirement: IAG-08 Résumé en français, sans recommandation ajoutée
Le système DOIT (MUST) demander au modèle un résumé en français, même d'une source dans une autre langue, sans recommandation absente de la source, et NE DOIT PAS (MUST NOT) diffuser un texte du modèle rédigé pour l'essentiel en anglais. La fidélité au sens de la source reste une consigne, sans contrôle.
Source : recette R-9 du 2026-12-11 (résumé en anglais, contresens) ; IAG-06 ; décision du porteur du 2026-12-11. Statut : [PROPOSITION].

#### Scenario: IAG-08-S1 Résumé rédigé en anglais
- **WHEN** le modèle renvoie un résumé rédigé pour l'essentiel en anglais
- **THEN** la sortie est rejetée comme non conforme et l'issue journalisée
- **AND** un résumé français qui cite entre guillemets un titre anglais de la source reste admis

#### Scenario: IAG-08-S2 Consignes des résumés
- **WHEN** la passerelle demande le résumé d'une alerte, d'une actualité ou d'un avis de sécurité
- **THEN** les consignes imposent le français même pour une source dans une autre langue
- **AND** elles interdisent toute recommandation, tout conseil et toute action absents des données
- **AND** le prompt porte une version nouvelle, tracée avec chaque appel
