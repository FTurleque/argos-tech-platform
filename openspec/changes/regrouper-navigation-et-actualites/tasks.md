# Tâches : regrouper la navigation et séparer « Actualités » de « Ma veille »

## 1. Navigation

- [ ] 1.1 Composant de sous-menu accessible (bouton `aria-expanded`, liste de liens, Échap, clic extérieur, repère de page) — couvre AFF-10-S3, -S4 — vérification : `npm --prefix argos-ui test`
- [ ] 1.2 Barre regroupée : Ma veille, Actualités, Suivre, Inventaire, Alertes (desktop), paramètres avec Poste (desktop) et Intégrité (admin plateforme) — couvre AFF-10-S1, -S2, -S5 — vérification : `npm --prefix argos-ui test`
- [ ] 1.3 Les quatre mises en page et l'écran de 320 px — couvre AFF-10 — vérification : banc `e2e/accessibilite`

## 2. Actualités

- [ ] 2.1 `GET /api/v1/me/actualites` paginé par thème et `GET /api/v1/me/actualites/themes`, avec les règles de visibilité de « Ma veille » ; contrat OpenAPI — couvre PRF-20 — vérification : tests d'intégration et `ContratClientIhmTest`
- [ ] 2.2 Vue « Actualités », sous-menu des thèmes non vides, état vide avec « Gérer mes sujets » — couvre PRF-20-S1 à -S3 — vérification : `npm --prefix argos-ui test`
- [ ] 2.3 Règle de répartition : aucun élément dans les deux pages — couvre PRF-21-S1 à -S3 — vérification : tests d'intégration sur les mêmes données

## 3. Documentation durable

- [ ] 3.1 Fiches `affichage-personnalise`, `profils-veille`, guide d'« À propos » (chaque entrée et sous-entrée, répartition veille et actualités) — vérification : `node scripts/verifier-docs.mjs`
- [ ] 3.2 arc42 §5.4.1 et inventaire des diagrammes — vérification : `node scripts/verifier-docs.mjs`

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AFF-10 | S1 à S5 | D1, D2 / DC-1 | 1.1 à 1.3 | tests de l'IHM ; banc `e2e/accessibilite` | à écrire |
| PRF-20 | S1 à S3 | D3 / DC-1 | 2.1, 2.2 | tests d'intégration et de la vue | à écrire |
| PRF-21 | S1 à S3 | D4 | 2.3 | tests d'intégration | à écrire |

## Workflow follow-up

- Archiver ce changement uniquement sur demande explicite, après revue.
