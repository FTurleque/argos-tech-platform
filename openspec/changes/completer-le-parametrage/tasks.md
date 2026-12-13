# Tâches : compléter le paramétrage

Quatre lots, une pull request chacun, dans l'ordre. Migration réservée : V59, à revérifier par `node .claude/scripts/numeros-libres.mjs` avant la fusion.

## 1. Espaces, serveur

- [x] 1.1 Migration V59 : politique `appartenance_depart`, fonction `argos_nom_espace_invite` — couvre ACC-20-S3, ACC-22-S2 — vérification : `DefenseEnProfondeurTest`, `CouvertureRlsTest`
- [x] 1.2 Quitter et renommer un espace, `espaceNom` d'une invitation — couvre ACC-20, ACC-21, ACC-22 — vérification : `EspacesEtRolesTest`, `InvitationsTest`, `MatriceRolesTest`, `IsolationObjetsTest`, `ContratClientIhmTest`

## 2. Espaces et radar, IHM

- [x] 2.1 Entrée « Espaces » du menu, compteur d'invitations — couvre AFF-10 — vérification : `argos-ui/tests/navigation-entrees.test.mjs`
- [x] 2.2 Vues « Espaces » et « Espace » : membres, invitations, renommer, quitter — couvre ACC-23 — vérification : Vitest et E2E
- [x] 2.3 Rappels du radar — couvre RAD-11 — vérification : Vitest

## 3. Réglementaire

- [x] 3.1 Réponses 200 déclarées au contrat — couvre REG-12, REG-13 — vérification : `ContratClientIhmTest`
- [x] 3.2 Domaines, règles, experts, rappels — couvre REG-12 — vérification : Vitest
- [x] 3.3 Fiches, expertise et calendrier — couvre REG-13 — vérification : Vitest et E2E

## 4. Sources officielles

- [x] 4.1 Entrée « Sources officielles » du menu, état, avis écartés, événements, relance, Journal officiel — couvre COL-18, AFF-10 — vérification : `argos-ui/tests/navigation-entrees.test.mjs`, Vitest et E2E

## 4 bis. Invitations et rappels

- [x] 4.2 Émission encadrée, invitations reçues par pages — couvre ACC-24, ACC-25-S1 — vérification : `InvitationsTest`, `EspacesServiceTest`, `ContratOpenApiTest`
- [x] 4.3 Pages d'invitations reçues, confirmation avant de baisser son propre rôle — couvre ACC-23-S6, ACC-25 — vérification : Vitest
- [x] 4.4 Lien d'un rappel réglementaire vers la fiche — couvre REG-14 — vérification : `LiensIhmTest`, `VeilleReglementaireTest`, `argos-ui/tests/liens-alertes.test.mjs`

## 5. Documentation et version

- [x] 5.1 Fiches des cinq capacités, registre, arc42 §8.1 et §8.7, guide intégré et captures — vérification : `node scripts/verifier-docs.mjs`
- [x] 5.2 Accessibilité des nouveaux écrans, identiques dans les quatre mises en page, en clair et en sombre — vérification : audits de `e2e/tests/espaces.spec.ts`, `reglementaire.spec.ts` et `accessibilite-ecrans.spec.ts`, banc `e2e/accessibilite/barre.spec.ts`
- [x] 5.3 Nouvelle version du client desktop — vérification : `npm --prefix argos-desktop run check`, publication par étiquette

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ACC-20 | S1 à S4 | Concurrence ; DC-1 | 1.1, 1.2 | `EspacesEtRolesTest`, `DefenseEnProfondeurTest` | passent (2026-12-12) |
| ACC-21 | S1 à S3 | Persistance et intégrité | 1.2 | `EspacesEtRolesTest` | passe (2026-12-12) |
| ACC-22 | S1, S2 | Sécurité et isolation | 1.1, 1.2 | `InvitationsTest`, `DefenseEnProfondeurTest` | passent (2026-12-12) |
| ACC-24 | S1 à S5 | Concurrence ; Sécurité et isolation | 4.2 | `InvitationsTest`, `DefenseEnProfondeurTest`, `EspacesServiceUnitaireTest` | passe (2026-12-13) |
| ACC-25 | S1 à S3 | Performance ; IHM | 4.2, 4.3 | `InvitationsTest`, `argos-ui/tests/vues/espaces.spec.ts` | passent (2026-12-13) |
| REG-14 | S1, S2 | Liens des rappels | 4.4 | `LiensIhmTest`, `VeilleReglementaireTest`, `argos-ui/tests/liens-alertes.test.mjs`, `argos-ui/tests/vues/alertes.spec.ts` | passent (2026-12-13) |
| ACC-23 | S1 à S6 | IHM | 2.2, 4.3 | `argos-ui/tests/vues/espaces.spec.ts`, `e2e/tests/espaces.spec.ts` | passent (2026-12-13) |
| RAD-11 | S1 à S3 | IHM | 2.3 | `argos-ui/tests/vues/espaces.spec.ts`, `e2e/tests/espaces.spec.ts` | passent (2026-12-12) |
| REG-12 | S1 à S4 | IHM | 3.1, 3.2 | `argos-ui/tests/vues/reglementaire.spec.ts`, `e2e/tests/reglementaire.spec.ts` | passent (2026-12-12) |
| REG-13 | S1 à S5 | IHM | 3.1, 3.3 | `argos-ui/tests/vues/reglementaire.spec.ts`, `e2e/tests/reglementaire.spec.ts` | passent (2026-12-12) |
| COL-18 | S1 à S5 | IHM | 4.1 | `argos-ui/tests/vues/sources-officielles.spec.ts`, `argos-ui/tests/exploitation.test.mjs`, `e2e/tests/accessibilite-ecrans.spec.ts` | passent (2026-12-12) |
| AFF-10 | S1 à S6 | IHM | 2.1, 4.1 | `argos-ui/tests/navigation-entrees.test.mjs`, `e2e/tests/espaces.spec.ts` | passent (2026-12-12) |
