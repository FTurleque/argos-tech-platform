# Tâches : rendre observable le motif de rejet d'une sortie de modèle

## 1. Motif, métrique et journal

- [x] 1.1 Écrire les tests IAG-09-S1 et S2, en échec avant l'implémentation — vérification : `mvn -B -f argos-server/pom.xml clean test -Dtest=PasserelleIaUnitaireTest`
- [x] 1.2 Porter le motif de `ValidationSortie` à `PasserelleIa`, compter et journaliser (IAG-09) — vérification : mêmes tests au vert
- [x] 1.3 Documentation durable : fiche `passerelle-ia`, arc42 §8, guide de déploiement — vérification : `node scripts/verifier-docs.mjs`

## 2. Vérifications d'intégration

- [x] 2.1 `mvn -B -f argos-server/pom.xml clean verify`, `node scripts/verifier-docs.mjs`, `archgate check`
- [x] 2.2 Sur l’installation du poste, après mise à jour : relever les rejets par motif (recette, porteur) — recette R-14 du 2026-12-13

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| IAG-09 | IAG-09-S1 | design.md D1, D2 | 1.1, 1.2 | `PasserelleIaUnitaireTest#iag09S1ChaqueRejetCompteParTacheEtMotif` | exécuté le 2026-12-13 |
| IAG-09 | IAG-09-S2 | design.md D3 | 1.1, 1.2 | `PasserelleIaUnitaireTest#iag09S2MotifJournaliseSansTexteDuModeleNiEntrees` | exécuté le 2026-12-13 |

## Workflow follow-up

- Archiver le changement uniquement sur demande explicite, après la recette de la tâche 2.2.
