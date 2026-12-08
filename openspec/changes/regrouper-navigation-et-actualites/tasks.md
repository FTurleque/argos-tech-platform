# Tâches : regrouper la navigation et séparer « Actualités » de « Ma veille »

## 1. Navigation

- [x] 1.1 Composant de sous-menu accessible (bouton `aria-expanded`, liste de liens, Échap, clic extérieur, repère de page) — couvre AFF-10-S3, -S4 — vérification : `npm --prefix argos-ui test`
- [x] 1.2 Barre regroupée : Ma veille, Actualités, Suivre, Inventaire, Alertes (desktop), paramètres avec Poste (desktop) et Intégrité (admin plateforme) — couvre AFF-10-S1, -S2, -S5 — vérification : `npm --prefix argos-ui test`
- [x] 1.3 Les quatre mises en page et l'écran de 320 px — couvre AFF-10 — vérification : banc `e2e/accessibilite`

## 2. Actualités

- [x] 2.1 `GET /api/v1/me/actualites` paginé par thème et `GET /api/v1/me/actualites/themes`, avec les règles de visibilité de « Ma veille » ; contrat OpenAPI — couvre PRF-20 — vérification : tests d'intégration et `ContratClientIhmTest`
- [x] 2.2 Vue « Actualités », sous-menu des thèmes non vides, état vide avec « Gérer mes sujets » — couvre PRF-20-S1 à -S3 — vérification : `npm --prefix argos-ui test`
- [x] 2.3 Règle de répartition : aucun élément dans les deux pages — couvre PRF-21-S2 ; S1 et S3 s'écrivent avec `suivre-des-sujets` et `barometres-emploi` — vérification : tests d'intégration sur les mêmes données

## 3. Documentation durable

- [x] 3.1 Fiches `affichage-personnalise`, `profils-veille`, guide d'« À propos » (chaque entrée et sous-entrée, répartition veille et actualités) — vérification : `node scripts/verifier-docs.mjs`
- [x] 3.2 arc42 §5.4.1 et inventaire des diagrammes — vérification : `node scripts/verifier-docs.mjs`

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AFF-10 | S1 à S5 | D1, D2 / DC-1 | 1.1 à 1.3 | tests de l'IHM ; banc `e2e/accessibilite` | preuve livrée : `argos-ui/tests/navigation-entrees.test.mjs`, `tests/vues/sous-menu.spec.ts`, `tests/vues/navigation.spec.ts`, banc `e2e/accessibilite/barre.spec.ts`, `e2e/tests/veille.spec.ts` |
| PRF-20 | S1 à S3 | D3 / DC-1 | 2.1, 2.2 | tests d'intégration et de la vue | preuve livrée : `argos-server/src/test/java/io/argos/api/veille/ActualitesParThemeTest.java`, `argos-ui/tests/vues/actualites.spec.ts`, `e2e/tests/actualites.spec.ts` ; PRF-20-S1 et S2 : le sous-menu et le filtre par thème sont prouvés par la vue (API simulée) ; côté serveur, aucun thème n'existe avant WEB-08 (`themes` vide, thème demandé : page vide), preuve différée avec `enrichir-ma-veille` |
| PRF-21 | S1 à S3 | D4 | 2.3 | tests d'intégration | S2 livrée : `ActualitesParThemeTest#prf21S2UnElementNeParaitPasDansLesDeuxPages` ; S1 (PRF-15) et S3 (`barometres-emploi`) à écrire avec ces changements |

## Workflow follow-up

- Archiver ce changement uniquement sur demande explicite, après revue.
