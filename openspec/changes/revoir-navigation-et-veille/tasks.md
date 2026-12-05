# Tâches : revoir la navigation et les vignettes, ajouter « À propos »

## 1. Vignettes

- [x] 1.1 Trois éléments par ligne au plus dans les quatre mises en page — couvre AFF-08-S1, -S2 — vérification : banc `e2e/accessibilite`
- [x] 1.2 Extrait replié sur quatre lignes avec « Lire la suite » — couvre AFF-09-S1, -S2 — vérification : `npm --prefix argos-ui test` et banc

## 2. Navigation

- [x] 2.1 En-tête de « Ma veille » réduit — couvre PRF-18-S1, -S2 — vérification : `npm --prefix argos-ui test`
- [x] 2.2 Vue et menu « Abonnements » — couvre ABO-13-S1 à -S4 — vérification : `npm --prefix argos-ui test`
- [x] 2.3 Page « Profil », redirections et adresse d'opportunité — couvre PRF-19-S1 à -S4, ART-07-S1 à -S3 — vérification : `npm --prefix argos-ui test`

## 3. À propos

- [x] 3.1 Version du client dans la vue des réglages — couvre APR-01-S2 — vérification : `npm --prefix argos-desktop run check`
- [x] 3.2 Page « À propos », accueil sur « Ma veille », menu « État » retiré — couvre APR-01-S1 à -S3, ACC-07-S1, -S5, -S6 — vérification : vitest, `node --test` et E2E
- [x] 3.3 Guide d'utilisation — couvre APR-02-S1, -S2 — vérification : test des rubriques ; texte validé par le porteur (2026-12-05)

## 4. Documentation durable

- [x] 4.1 Fiche `a-propos-aide`, registre des préfixes (`APR`), fiches des capacités modifiées — vérification : `node scripts/verifier-docs.mjs`
- [x] 4.2 arc42 §5.4.1 et inventaire des diagrammes — vérification : `node scripts/verifier-docs.mjs`

## 5. Vérifications d'intégration

- [x] 5.1 `openspec validate revoir-navigation-et-veille --strict` réussit
- [x] 5.2 Parcours E2E repris, `/verifier`, relecture
- [x] 5.3 Recette sur l'installation du porteur — preuve : parcours des pages de l'application desktop (2026-12-05) ; hors parcours : détail d'une alerte, « Tester une notification », « À propos » sans session (couvert par `e2e/tests/connexion.spec.ts`), mises en page autres que « Fantaisie » et fenêtres étroites (couvertes par le banc `e2e/accessibilite`)

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AFF-08 | AFF-08-S1 | D1 | 1.1 | banc `e2e/accessibilite` | vert (2026-12-05) |
| AFF-08 | AFF-08-S2 | D1 | 1.1 | banc `e2e/accessibilite` | vert (2026-12-05) |
| AFF-09 | AFF-09-S1 | D2 | 1.2 | vitest et banc | vert (2026-12-05) |
| AFF-09 | AFF-09-S2 | D2 | 1.2 | vitest et banc | vert (2026-12-05) |
| PRF-18 | PRF-18-S1 | D3 | 2.1 | `argos-ui/tests/vues/veille.spec.ts` | vert (2026-12-05) |
| PRF-18 | PRF-18-S2 | D3 | 2.1 | `argos-ui/tests/vues/veille.spec.ts` | vert (2026-12-05) |
| ABO-13 | ABO-13-S1 à -S4 | D3 / DC-1 | 2.2 | `argos-ui/tests/vues/abonnements.spec.ts` | vert (2026-12-05) |
| PRF-19 | PRF-19-S1 à -S4 | D3 / DC-1 | 2.3 | `argos-ui/tests/vues/profil-artiste.spec.ts` | vert (2026-12-05) |
| ART-07 | ART-07-S1 à -S3 | D3 | 2.3 | `argos-ui/tests/vues/profil-artiste.spec.ts` | vert (2026-12-05) |
| APR-01 | APR-01-S2 | D4 | 3.1 | tests `argos-desktop` et vitest | vert (2026-12-05) |
| APR-01 | APR-01-S1, -S3 | D3 | 3.2 | `argos-ui/tests/vues/a-propos.spec.ts` | vert (2026-12-05) |
| ACC-07 | ACC-07-S1, -S5, -S6 | DC-1 | 3.2 | `argos-ui/tests/garde.test.mjs`, `e2e/tests/connexion.spec.ts` | vert (2026-12-05) |
| ACC-07 | ACC-07-S2, -S3 | inchangés | 5.2 | `e2e/tests/connexion.spec.ts` | vert (2026-12-05) |
| ACC-07 | ACC-07-S4 | inchangé | 5.2 | `argos-ui/tests/oidc.test.mjs`, `argos-ui/tests/session.test.mjs` | vert (2026-12-05) |
| APR-02 | APR-02-S1, -S2 | D5 | 3.3 | `argos-ui/tests/vues/a-propos-desktop.spec.ts` | vert (2026-12-05) |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive revoir-navigation-et-veille`).
- Après archivage, vérifier le lien vers la fiche dans la section Purpose, repointer les liens des fiches, puis exécuter `node scripts/verifier-docs.mjs`.
