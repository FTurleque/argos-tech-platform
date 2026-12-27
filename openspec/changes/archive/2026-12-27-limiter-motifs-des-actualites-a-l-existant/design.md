# Conception : limiter les motifs de la page « Actualités » aux éléments qui en portent

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il réécrit le texte de PRF-23 dans la spec `profils-veille`.

## Contexte technique

PRF-23 exige des motifs pour tout élément de la page « Actualités ». Une actualité reçue d'une source web n'en porte aucun : seuls les éléments retenus par une entité ou un baromètre suivi en portent.

## Exigences couvertes

| Exigence | Fait du code | Preuve |
|---|---|---|
| PRF-23 | une actualité de source web est restituée sans motif | `argos-server/src/main/java/io/argos/api/veille/ActualitesResource.java`, méthode `depuis` de `ActualiteVue` |
| PRF-23-S4 | une sortie porte le motif de l'entité suivie | `ActualitesParThemeTest#prf16S3S4ContenuDesSections` ; affichage : `argos-ui/src/contenu/ElementActualite.vue` (« Suivi pour : »), `argos-ui/tests/vues/actualites.spec.ts` |
| PRF-23-S5 | l'article d'une source web porte source, date, lien et faits, sans motif | `ActualitesParThemeTest#prf23S5ActualiteDUneSourceWebSansMotif` ; affichage : `argos-ui/tests/vues/actualites.spec.ts` |

## Vues du changement

Non applicable : aucune partie, aucun flux, aucun état ni aucune donnée ne change. Les vues durables de la capacité restent celles de sa fiche.

## Objectifs et non-objectifs

- Objectif : que PRF-23 ne contredise plus les exigences voisines ni le code.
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

- **Décision** : PRF-23 se limite à l'existant (porteur du projet, 2026-12-24).
- **Alternative écartée** : changer le code pour suivre l'ancien texte — le comportement livré est celui que les exigences voisines décrivent.
- **Compromis** : aucun.

## Risques

Aucun : le comportement livré ne change pas.

## Écarts code / tests / specs / documentation

Aucun après ce changement pour PRF-23.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| PRF-23 | relecture | `openspec validate limiter-motifs-des-actualites-a-l-existant --strict` ; faits de « Exigences couvertes » | joué le 2026-12-27 |
| PRF-23-S4 | serveur (HTTP et base) et vue | `ActualitesParThemeTest#prf16S3S4ContenuDesSections`, `argos-ui/tests/vues/actualites.spec.ts` | vert le 2026-12-27 |
| PRF-23-S5 | serveur (HTTP et base) et vue | `ActualitesParThemeTest#prf23S5ActualiteDUneSourceWebSansMotif`, `argos-ui/tests/vues/actualites.spec.ts` | vert le 2026-12-27 |

## Documentation durable impactée

- `docs/specifications/profils-veille.md` : en-tête, page « Actualités », scénarios et matrice.
- `docs/specifications/README.md` : registre.

## Questions ouvertes

Aucune.
