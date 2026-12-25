# Conception : borner dans COL-04 la reprise de l'enrichissement par COL-15

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il réécrit le texte de COL-04 dans la spec `collecte-avis-securite`.

## Contexte technique

COL-04 exige qu'un enrichissement manquant soit « retenté automatiquement », sans limite. COL-15, plus récente, abandonne le signal au nombre maximal de tentatives.

## Exigences couvertes

| Exigence | Fait du code | Preuve |
|---|---|---|
| COL-04 | un signal en erreur est reporté puis abandonné au nombre maximal de tentatives | COL-15 ; `argos-server/src/test/java/io/argos/chain/EnrichmentTest.java` |

## Vues du changement

Non applicable : aucune partie, aucun flux, aucun état ni aucune donnée ne change. Les vues durables de la capacité restent celles de sa fiche.

## Objectifs et non-objectifs

- Objectif : que COL-04 ne contredise plus les exigences voisines ni le code.
- Non-objectif : modifier le code, ou traiter les autres constats de la revue pour cette capacité.

## Composants impactés, responsabilités et frontières

Sans objet : aucun comportement exécutable ne change.

## Modèle de domaine et invariants

Sans objet : aucun comportement exécutable ne change.

## Traitements et interactions

Sans objet : aucun comportement exécutable ne change.

## Règles de décision

Sans objet : aucun comportement exécutable ne change.

## Acteurs et cas d'utilisation

Sans objet : aucun comportement exécutable ne change.

## États et transitions

Sans objet : aucun comportement exécutable ne change.

## Contrats d'interface

Sans objet : aucun comportement exécutable ne change.

## Persistance et intégrité

Sans objet : aucun comportement exécutable ne change.

## Transactions, concurrence et idempotence

Sans objet : aucun comportement exécutable ne change.

## Sécurité et isolation

Sans objet : aucun comportement exécutable ne change.

## Gestion des erreurs et reprise

Sans objet : aucun comportement exécutable ne change.

## Observabilité

Sans objet : aucun comportement exécutable ne change.

## Performance et stratégie de mesure

Sans objet : aucun comportement exécutable ne change.

## Compatibilité, migration et retour arrière

Sans objet : aucun comportement exécutable ne change.

## Déploiement et systèmes externes

Sans objet : aucun comportement exécutable ne change.

## Recherche dans l'existant

Les faits cités dans « Exigences couvertes » sont lus dans le code du dépôt.

## Décisions, alternatives et compromis

### D1 — Le texte suit l'exigence la plus récente et le code

- **Décision** : Le texte le plus récent et le code l'emportent (porteur du projet, 2026-12-24, règle des contradictions).
- **Alternative écartée** : changer le code pour suivre l'ancien texte — le comportement livré est celui que les exigences voisines décrivent.
- **Compromis** : aucun.

## Risques

Aucun : le comportement livré ne change pas.

## Écarts code / tests / specs / documentation

Aucun après ce changement pour COL-04.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| COL-04 | relecture | `openspec validate borner-la-reprise-de-l-enrichissement --strict` ; faits de « Exigences couvertes » | à jouer |

## Documentation durable impactée

- `docs/specifications/collecte-avis-securite.md` : en-tête.
- `docs/specifications/README.md` : registre.

## Questions ouvertes

Aucune.
