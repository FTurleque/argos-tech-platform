# Conception : aligner le libellé « Mes abonnements » et le refus d'ABO-06-S1

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il réécrit le texte de ABO-13, ABO-06 dans la spec `abonnements-veille`.

## Contexte technique

ABO-13 nomme le menu « Abonnements », alors qu'ABO-14-S2 et l'IHM le nomment « Mes abonnements ». ABO-06-S1 décrit sans code de réponse le refus qu'ABO-09-S2 fixe à 403.

## Exigences couvertes

| Exigence | Fait du code | Preuve |
|---|---|---|
| ABO-13 | le menu et le titre de la page sont « Mes abonnements » | `argos-ui/src/contenu/navigation.ts:96` ; `argos-ui/src/views/AbonnementsView.vue:183` |
| ABO-06-S1 | un membre non administrateur reçoit 403, refus journalisé, rien n'est créé | `argos-server/src/main/java/io/argos/api/SubscriptionResource.java:81`, `:89` ; ABO-09-S2 |

## Vues du changement

Non applicable : aucune partie, aucun flux, aucun état ni aucune donnée ne change. Les vues durables de la capacité restent celles de sa fiche.

## Objectifs et non-objectifs

- Objectif : que ABO-13, ABO-06 ne contredise plus les exigences voisines ni le code.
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

Aucun après ce changement pour ABO-13, ABO-06.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ABO-13, ABO-06 | relecture | `openspec validate aligner-libelle-et-refus-des-abonnements --strict` ; faits de « Exigences couvertes » | réussi |
| ABO-13-S1 à ABO-13-S4 | vue et navigation de l'IHM | `argos-ui/tests/vues/abonnements.spec.ts`, `argos-ui/tests/vues/veille.spec.ts`, `argos-ui/tests/navigation-entrees.test.mjs` | réussi |
| ABO-06-S1 | intégration (API et base) | `SubscriptionTest#abo06SeulLAdministrateurDeLEspaceCreeUnAbonnementTeam` : 403, refus journalisé, aucun abonnement créé | réussi |

## Documentation durable impactée

- `docs/specifications/abonnements-veille.md` : en-tête, règles ABO-06 et ABO-13, traçabilité.
- `docs/specifications/README.md` : registre, à l'archivage.

## Questions ouvertes

Aucune.
