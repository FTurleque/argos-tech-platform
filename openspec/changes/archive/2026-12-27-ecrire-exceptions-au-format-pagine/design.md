# Conception : écrire dans PERF-03 les listes exceptées du format paginé

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il réécrit le texte de PERF-03 dans la spec `performance-api-mcp`.

## Contexte technique

PERF-03 impose le format paginé commun à « toute liste » qui croît avec les données. ARCH-0059 (Accepté), point 5, en excepte la recherche, les alertes, les fiches réglementaires et les actualités web.

## Exigences couvertes

| Exigence | Fait du code | Preuve |
|---|---|---|
| PERF-03 | quatre listes gardent leur format propre : `RechercheResource` et `VuesResource#resultats` (`page`, `taille`, `elements`) ; `AlertesResource#lister`, `ReglementaireResource#listerFiches`, `VeilleWebResource#actualites` (tableau borné par `limite`) | `docs/architecture/adr/ARCH-0059-surfaces-exposees-api-paginee-et-mcp-lecture-seule.md`, point 5 ; `argos-server/src/test/java/io/argos/api/ListesPagineesTest.java`, `alertesExcepteesDuFormatPagine` |

## Vues du changement

Non applicable : aucune partie, aucun flux, aucun état ni aucune donnée ne change. Les vues durables de la capacité restent celles de sa fiche.

## Objectifs et non-objectifs

- Objectif : que PERF-03 ne contredise plus les exigences voisines ni le code.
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

- **Décision** : Exception écrite par MODIFIED (porteur du projet, 2026-12-24, « suivre les recommandations »).
- **Alternative écartée** : changer le code pour suivre l'ancien texte — le comportement livré est celui que les exigences voisines décrivent.
- **Compromis** : aucun.

## Risques

Aucun : le comportement livré ne change pas.

## Écarts code / tests / specs / documentation

Aucun après ce changement pour PERF-03.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| PERF-03 | relecture | `openspec validate ecrire-exceptions-au-format-pagine --strict` ; faits de « Exigences couvertes » | validé |
| PERF-03-S6 | intégration (API et base) | `argos-server/src/test/java/io/argos/api/ListesPagineesTest.java`, `alertesExcepteesDuFormatPagine` | vert |

## Documentation durable impactée

- `docs/specifications/performance-api-mcp.md` : en-tête, règles métier, critères d'acceptation, écarts constatés, traçabilité.
- `docs/specifications/README.md` : ligne de la capacité ; l'inventaire OpenSpec est tenu par le pilote à l'archivage.

## Questions ouvertes

Aucune.
