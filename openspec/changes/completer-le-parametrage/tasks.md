# Tâches : compléter le paramétrage

Trois lots, une pull request chacun, dans l'ordre. Migration réservée : V59, à revérifier par `node .claude/scripts/numeros-libres.mjs` avant la fusion.

## 1. Espaces, serveur

- [ ] 1.1 Migration V59 : politique `appartenance_depart`, fonction `argos_nom_espace_invite` — couvre ACC-20-S3, ACC-22-S2 — vérification : `DefenseEnProfondeurTest`, `CouvertureRlsTest`
- [ ] 1.2 Quitter et renommer un espace, `espaceNom` d'une invitation — couvre ACC-20, ACC-21, ACC-22 — vérification : `EspacesEtRolesTest`, `InvitationsTest`, `MatriceRolesTest`, `IsolationObjetsTest`, `ContratClientIhmTest`

## 2. Espaces et radar, IHM

- [ ] 2.1 Entrées « Espaces » et « Sources officielles » du menu, compteur d'invitations — couvre AFF-10 — vérification : `argos-ui/tests/navigation-entrees.test.mjs`
- [ ] 2.2 Vues « Espaces » et « Espace » : membres, invitations, renommer, quitter — couvre ACC-23 — vérification : Vitest et E2E
- [ ] 2.3 Rappels du radar — couvre RAD-11 — vérification : Vitest

## 3. Réglementaire

- [ ] 3.1 Réponses 200 déclarées au contrat — couvre REG-12, REG-13 — vérification : `ContratClientIhmTest`
- [ ] 3.2 Domaines, règles, experts, rappels — couvre REG-12 — vérification : Vitest
- [ ] 3.3 Fiches, expertise et calendrier — couvre REG-13 — vérification : Vitest et E2E

## 4. Sources officielles

- [ ] 4.1 État, avis écartés, événements, relance, Journal officiel — couvre COL-18 — vérification : Vitest et E2E

## 5. Documentation et version

- [ ] 5.1 Fiches des cinq capacités, registre, arc42 §8.1 et §8.7, guide intégré et captures — vérification : `node scripts/verifier-docs.mjs`
- [ ] 5.2 Accessibilité des nouveaux écrans dans les quatre mises en page, en clair et en sombre — vérification : bancs `e2e/accessibilite`
- [ ] 5.3 Nouvelle version du client desktop — vérification : `npm --prefix argos-desktop run check`, publication par étiquette

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ACC-20 | S1 à S4 | Concurrence ; DC-1 | 1.1, 1.2 | `EspacesEtRolesTest`, `DefenseEnProfondeurTest` | à écrire |
| ACC-21 | S1 à S3 | Persistance et intégrité | 1.2 | `EspacesEtRolesTest` | à écrire |
| ACC-22 | S1, S2 | Sécurité et isolation | 1.1, 1.2 | `InvitationsTest`, `DefenseEnProfondeurTest` | à écrire |
| ACC-23 | S1 à S5 | IHM | 2.2 | Vitest, E2E | à écrire |
| RAD-11 | S1 à S3 | IHM | 2.3 | Vitest | à écrire |
| REG-12 | S1 à S4 | IHM | 3.1, 3.2 | Vitest | à écrire |
| REG-13 | S1 à S5 | IHM | 3.1, 3.3 | Vitest, E2E | à écrire |
| COL-18 | S1 à S5 | IHM | 4.1 | Vitest, E2E | à écrire |
| AFF-10 | S1 à S6 | IHM | 2.1 | `argos-ui/tests/navigation-entrees.test.mjs`, E2E | à écrire |
