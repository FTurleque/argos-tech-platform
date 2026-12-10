# Tâches : enrichir « Ma veille »

Chaque groupe est une tranche livrable par sa propre pull request, dans cet ordre.

## 1. Faits de la source

- [x] 1.1 Extrait en texte brut, paquets, versions affectées et corrigées, action, dans `GET /api/v1/me/veille` — couvre PRF-11-S1, -S2, -S4 à -S10 — vérification : tests Quarkus et contrat client
- [x] 1.2 Rubrique « À savoir » des quatre mises en page — couvre PRF-11, AFF-02 — vérification : `npm --prefix argos-ui test` et banc d'accessibilité
- [x] 1.3 Fiches `profils-veille` et `affichage-personnalise` — vérification : `node scripts/verifier-docs.mjs`
- [x] 1.4 Consigne de vérification pour une version utilisée inconnue, libellé « à vérifier » — couvre PRF-11-S11 — vérification : tests Quarkus et `npm --prefix argos-ui test`

## 2. Actualités

- [x] 2.1 Faits de source des actualités dans « Actualités » (et non dans « Ma veille »), total exact, matrice d'isolation ; la lecture `GET /api/v1/me/actualites` est livrée par `regrouper-navigation-et-actualites` — couvre PRF-12, PRF-11-S3 — vérification : tests Quarkus, matrice d'isolation
- [x] 2.2 Intertitre de la nature, sans décor propre dans « Actualités » (décision du porteur du 2026-12-08, question Q-11 de la proposition ; le scénario AFF-06-S1 s'aligne sur cette décision) — couvre AFF-06-S1 — vérification : tests de l'IHM
- [x] 2.3 Fiches et diagrammes — vérification : `node scripts/verifier-docs.mjs`

## 3. Thèmes et priorité

- [x] 3.1 Migration et thème d'une source — couvre WEB-08 — vérification : tests Quarkus, matrices de rôles et d'isolation
- [x] 3.2 Thème d'une source servi par `GET /api/v1/me/actualites` et ses totaux par thème, paramètre `ordre` de « Ma veille » — couvre PRF-13, PRF-14-S1, -S2 — vérification : tests Quarkus
- [x] 3.3 Préférence de présentation de « Ma veille » (question Q-10 : valeurs `DATE` par défaut et `PRIORITE`), rangement des sources ; le menu des thèmes d'« Actualités » est livré par `regrouper-navigation-et-actualites` — couvre PRF-13-S1, PRF-14-S3 — vérification : vitest et E2E web puis desktop
- [x] 3.4 Mesure de performance — couvre PRF-07 — vérification : campagne consignée dans `docs/architecture/quality/mesure-performance-api-mcp.md` (toutes les opérations dans la cible, jeu de 2 000 actualités) ; « Ma veille » par priorité p95 160 ms, aucun index sur `project_impact` justifié ; les politiques de lecture des actualités (V48) calculent espaces et sources lisibles une fois par requête : la lecture tient la cible jusqu'à 50 000 actualités visibles, la plus grande mesure (courbe dans `mesure-actualites-volume.md`)
- [x] 3.5 Fiches, arc42 et diagrammes — vérification : `node scripts/verifier-docs.mjs` (fiches `profils-veille`, `veille-rss-web`, `passerelle-ia` et `affichage-personnalise` à jour ; arc42 §6.10 et diagramme D-25 du résumé en français, inventaire des diagrammes jusqu'à V50)
- [x] 3.6 Entrée « Sans thème » du menu d'« Actualités » (décision du porteur du 2026-12-09) : total exact sous RLS, filtre `theme=Sans thème` sans égard à la casse, absente sans thème nommé ou sans actualité ; nom refusé à une source, un thème présent en base sous ce nom valant l'absence de thème — couvre PRF-13-S5, PRF-13-S2 — vérification : `ActualitesThemesTest`, `ThemeSourceWebTest`, `ContratClientIhmTest`, `argos-ui/tests/vues/actualites.spec.ts`, `argos-ui/tests/vues/navigation.spec.ts`, mesure à 50 000 actualités visibles (`docs/architecture/quality/mesure-actualites-volume.md`), `node scripts/verifier-docs.mjs`
- [x] 3.7 Chemin de recherche `public, pg_temp` des fonctions `SECURITY DEFINER` (migration V54, décision du porteur du 2026-12-09), fusion sur `main` après V51 à V53 — vérification : `CheminDeRechercheDesFonctionsTest`, `DefenseEnProfondeurTest`, `PolitiqueActualitesTest`, `SchemaEntitesTest`

## 4. Résumé en français

- [x] 4.1 Production asynchrone, conservation et quotas — couvre IAG-06-S2, -S3, -S5 — vérification : tests Quarkus avec modèle simulé
- [x] 4.2 Préférence de contenu et affichage avec mention — couvre IAG-06-S1, -S4 — vérification : vitest
- [x] 4.3 Guide d'activation de l'IA, fiche `passerelle-ia` — vérification : `node scripts/verifier-docs.mjs`
- [x] 4.4 Décisions du porteur du 2026-12-09 (Q-13 à Q-19) : sous-budget des résumés de veille, issue `DESACTIVEE` journalisée (V53), mention « résumé non disponible » limitée aux éléments résumables — couvre IAG-06-S2, -S3 — vérification : tests Quarkus et vitest cités dans la matrice ; la PR attend la fusion de la branche qui porte V51

## 5. Composition de la gazette

- [x] 5.1 Composition de journal responsive — couvre AFF-07 — vérification : banc d'accessibilité à 320, 768, 1280 et 1920 px (`e2e/accessibilite/composition-gazette.spec.ts`, colonnes de largeurs inégales dans `MiseEnPageGazette.vue`)
- [x] 5.2 Captures soumises au porteur — vérification : accord du porteur (captures de la gazette à 320, 768, 1280 et 1920 px approuvées le 2026-12-09, ainsi que les proportions des colonnes ; captures des finitions de D5, `gazette-320.png`, `gazette-768.png`, `gazette-1280.png` et `gazette-1920.png`, approuvées le 2026-12-09)

## 6. Vérifications d'intégration

- [x] 6.1 `openspec validate enrichir-ma-veille --strict` réussit (exigences PRF-12 et PRF-13 raccourcies, thèmes propres de PRF-13 déplacés dans le scénario PRF-13-S4)
- [ ] 6.2 Parcours E2E complet et recette sur l'installation du porteur

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PRF-11 | PRF-11-S1, -S2, -S4 à -S10 | design.md D3, D4, DC-1 | 1.1, 1.2 | tests Quarkus et IHM | réussie le 2026-12-04 : `mvn clean verify` (1675 tests, aucun échec), `npm --prefix argos-ui test`, banc d'accessibilité (37 sur 37) |
| PRF-11 | PRF-11-S3 | design.md | 2.1 | `ActualitesFaitsTest`, `argos-ui/tests/vues/actualites.spec.ts` | réussie le 2026-12-09 : tests Quarkus ciblés et `npm --prefix argos-ui test` (324 tests vitest) |
| PRF-11 | PRF-11-S11 | design.md INV-4 | 1.4 | `VeilleFaitsTest`, `FaitsSourceTest`, `veille-affichee.test.mjs` | réussie le 2026-12-04 : `mvn clean verify` (1709 tests, aucun échec), `npm --prefix argos-ui test` |
| PRF-12 | PRF-12-S1 à -S3 | design.md, DC-1 | 2.1 | `ActualitesParThemeTest` (S2, S3 : une fois, deux sources ; isolation), `ActualitesFaitsTest` | réussie le 2026-12-09 : tests Quarkus ciblés |
| PRF-13 | PRF-13-S1 à -S3, -S5 | design.md « Contrats » | 3.2, 3.3, 3.6 | tests Quarkus (`ActualitesThemesTest` : S1, S3, S5 ; `ThemeSourceWebTest#prf13S5NomSansThemeReserveRefuse`), vitest (`actualites.spec.ts`, `navigation.spec.ts` : S5), E2E | partielle le 2026-12-09 : thème et totaux servis, tests Quarkus ciblés réussis ; rangement des sources dans l'IHM et E2E à écrire (3.3) |
| PRF-14 | PRF-14-S1 à -S3 | design.md D2 | 3.2, 3.3 | tests Quarkus, vitest, E2E | S1 et S2 : `VeilleParPrioriteTest`, `AvisImpactantsTest`, `MigrationV46Test` ; S3 : `PreferencesPresentationTest`, `VeilleParPrioriteTest#prf14S3PreferenceAppliqueeSansParametre`, `MigrationV47Test`, `veille.spec.ts` ; E2E web puis desktop à écrire (3.3) |
| WEB-08 | WEB-08-S1 à -S4 | design.md « Sécurité » | 3.1 | `ThemeSourceWebTest`, `ActualitesThemesTest`, `MigrationV41Test`, matrices de rôles et d'isolation | réussie le 2026-12-09 : tests Quarkus ciblés |
| IAG-06 | IAG-06-S1 à -S5 | design.md D1, DC-1 | 4.1, 4.2, 4.3 | S2, S3, S5 : `ProductionResumesTest`, `ResumesVeilleTest` ; S1, S4 : `ResumesVeilleTest`, `PreferencesContenuTest`, `MigrationV49Test`, `MigrationV50Test`, `MigrationV53Test`, `argos-ui/tests/vues/veille.spec.ts`, `argos-ui/tests/vues/actualites.spec.ts`, `argos-ui/tests/veille-affichee.test.mjs` | réussie le 2026-12-09 : tests Quarkus ciblés, `npm --prefix argos-ui test` (412 tests `node --test`, 451 tests vitest) et `typecheck`, `node scripts/verifier-docs.mjs` ; recette R-9 sur l'installation du poste à faire |
| AFF-06 | AFF-06-S1 | design.md « Composants » | 2.2 | `argos-ui/tests/vues/actualites.spec.ts` | réussie le 2026-12-09 : `npm --prefix argos-ui test` |
| AFF-07 | AFF-07-S1 à -S3 | design.md « Composants » | 5.1, 5.2 | `e2e/accessibilite/composition-gazette.spec.ts` (S1, S2), `mises-en-page.spec.ts` (S3) | réussie le 2026-12-09 : banc d'accessibilité réussi à 320, 768, 1280 et 1920 px (75 tests) ; captures de la composition et de ses finitions (D5) approuvées par le porteur le 2026-12-09 (5.2) ; parcours sur la pile complète non exécuté (tâche 6.2) |

## Workflow follow-up

- Basculer les statuts [PROPOSITION] des fiches selon les preuves obtenues.
- Archiver uniquement sur demande explicite, puis repointer les liens et exécuter `node scripts/verifier-docs.mjs`.
