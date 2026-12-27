# Conception : écrire dans RCH-01 l'ordre des résultats que RCH-07-S2 lui attribue

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il réécrit le texte de RCH-01 dans la spec `recherche-veille`.

## Contexte technique

RCH-07-S2 renvoie à « l'ordre de RCH-01 (pertinence, puis date, puis identifiant) », alors que RCH-01 ne parle que de pertinence.

## Exigences couvertes

| Exigence | Fait du code | Preuve |
|---|---|---|
| RCH-01 | le classement est `rang DESC, date_ref DESC NULLS LAST, id` | `argos-server/src/main/java/io/argos/signal/recherche/RechercheVeille.java:148` |

## Vues du changement

Non applicable : aucune partie, aucun flux, aucun état ni aucune donnée ne change. Les vues durables de la capacité restent celles de sa fiche.

## Objectifs et non-objectifs

- Objectif : que RCH-01 ne contredise plus les exigences voisines ni le code.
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

Aucun après ce changement pour RCH-01.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| RCH-01 | relecture | `openspec validate ecrire-ordre-des-resultats-de-recherche --strict` ; faits de « Exigences couvertes » | joué |
| RCH-01-S3 | intégration (`@QuarkusTest`) | `RechercheVeilleTest#rch01S3PertinenceEgalePlusRecentDAbord` | vert |
| RCH-01, départage par identifiant | intégration (`@QuarkusTest`) | `RechercheVeilleTest#rch01PertinenceEtDateEgalesParIdentifiant` | vert |

## Documentation durable impactée

- `docs/specifications/recherche-veille.md` : en-tête, règle de tri, DF-RCH-1, critères d'acceptation, `search_signals` et traçabilité.
- `docs/specifications/README.md` : registre.

## Questions ouvertes

Aucune.
