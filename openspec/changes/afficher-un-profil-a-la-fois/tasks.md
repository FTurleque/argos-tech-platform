# Tâches : afficher un profil de veille à la fois

Réponses du porteur : Q-1, ADR-0051 accepté (2026-12-11) ; Q-2, un abonnement `TEAM` est un socle commun qui paraît avec chaque profil ; Q-3, un profil désactivé garde ses abonnements personnels, masqués jusqu'à sa réactivation et signalés dans « Mes abonnements » ; Q-4 à Q-6, décisions D-a à D-c ci-dessous (2026-12-12). La liste déroulante se pose dans la barre du changement `refondre-navigation-et-pages`. Numéros : ADR-0051 ; migration V57, V56 étant celle de `proposer-un-theme-sombre`.

## Décisions

Du porteur, le 2026-12-12 :

- D-a : une demande sans profil reçoit le profil de l'objet suivi au-delà du seul sujet : entité (`ENTITE`) → `culture`, baromètre (`BAROMETRE`) → `emploi`, que ce profil soit actif ou non ; le reste suit la règle du porteur (`developpeur` s'il est actif, sinon le premier profil actif). La reprise V57 applique la même règle.
- D-b : les sources web personnelles et d'espace ne sont rattachées à aucun profil ; leurs actualités paraissent avec chaque profil. Les sources du catalogue suivent les abonnements du profil et les abonnements `TEAM`.
- D-c : les abonnements `TEAM` valent pour « Actualités » avec chaque profil (Q-2), et pour « Ma veille » par PRF-15 avec `developpeur` seulement : les nouvelles versions, correctifs et fins de support des sujets suivis par l'équipe y paraissent dans les rubriques `versions` et `fins-de-support`, jamais quand un autre profil est affiché. Les avis que seul un abonnement `TEAM` retient n'entrent pas dans « Ma veille ». Sans paramètre `profil`, l'union est celle de PRF-15.

Prises pendant l'implémentation, réversibles :

- D-d : le garde-fou d'un profil actif s'applique aussi quand un autre profil est affiché (PRF-06).
- D-e : le choix du profil affiché est conservé quand ce profil est désactivé, et s'applique de nouveau à sa réactivation.
- D-f : « Mes abonnements » propose les profils actifs, et celui de l'abonnement même inactif ; l'API accepte tout profil publié au catalogue.

## 1. Décision

- [x] 1.1 Rédiger ADR-0051, accepté par le porteur le 2026-12-11, qui remplace ADR-0024 sur le point 2 ; `adr/README.md`, arc42 §9 — vérification : `node scripts/verifier-docs.mjs` passe

## 2. Serveur

- [x] 2.1 Migration V57 : profil des abonnements, préférence `profil_affiche`, reprise, contrainte — couvre ABO-14-S4 — vérification : `MigrationV57Test`, sur une base remplie
- [x] 2.2 `SubscriptionService` : profil déduit ou choisi, changement de profil — couvre ABO-14 — vérification : `SubscriptionServiceTest`, `VeilleParProfilTest`
- [x] 2.3 Paramètre `profil` des lectures de « Ma veille » et d'« Actualités » — couvre PRF-02-S5, PRF-02-S6 — vérification : `VeilleParProfilTest`, `SourcesEditorialesDesSujetsTest`, `ActualitesEmploiTest`, `VeilleRequetesConstantesTest` (PRF-17)
- [x] 2.4 Préférence `profilAffiche` et sa route ; repli sur le premier profil actif — couvre PRF-22 — vérification : `PreferencesResourceUnitaireTest`, `PreferencesResourceTest`, `ContratClientIhmTest`

## 3. IHM

- [x] 3.1 Liste déroulante des profils dans la barre, absente avec un profil ; « Ma veille » et « Actualités » relues pour le profil affiché — couvre PRF-22 — vérification : `argos-ui/tests/vues/profil-affiche.spec.ts`, `e2e/accessibilite/barre.spec.ts`
- [x] 3.2 Choix du profil d'un abonnement dans « Mes abonnements », signalement d'un abonnement masqué — couvre ABO-14-S2, Q-3 — vérification : `argos-ui/tests/vues/abonnements.spec.ts`
- [x] 3.3 Parcours E2E du portail web et du desktop, un profil à la fois — couvre PRF-22-S1 à S4, PRF-02-S5 — vérification : `e2e/tests/veille.spec.ts`, `e2e/desktop/affichage.spec.ts`

## 4. Documentation

- [x] 4.1 Fiches `profils-veille` et `abonnements-veille`, arc42 §8.7, guide intégré — vérification : `node scripts/verifier-docs.mjs` passe

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PRF-02 | S1 à S4 | Traitements / DC-2 | 2.3 | `api/veille/VeilleProfilsTest`, `api/veille/UnionProfilsTest` | réussis en CI, run [48906839719](https://github.com/FTurleque/argos-tech-platform/actions/runs/48906839719) (2026-12-12) |
| PRF-02 | S5 à S7 | Traitements / DC-2 | 2.3, 3.3 | `api/veille/VeilleParProfilTest` (S5 à S7), `api/veille/SourcesEditorialesDesSujetsTest` (S5, S7), `api/veille/ActualitesParThemeTest` (S5, S7), `api/veille/ActualitesEmploiTest` (S5) ; `e2e/tests/veille.spec.ts` (S5) | réussis en CI, E2E compris, run [48906839719](https://github.com/FTurleque/argos-tech-platform/actions/runs/48906839719) (2026-12-12) |
| PRF-22 | S1 à S4 | Modèle / DC-1 | 2.4, 3.1, 3.3 | `api/preference/PreferencesResourceUnitaireTest` (S1, S3), `api/preference/PreferencesResourceTest` (S1), `argos-ui/tests/vues/profil-affiche.spec.ts` (S1 à S4), `argos-ui/tests/vues/profil-affiche-courses.spec.ts` (réponses tardives), `e2e/accessibilite/barre.spec.ts` (S4) ; `e2e/tests/veille.spec.ts` (S1 à S4), `e2e/desktop/affichage.spec.ts` (S1) | réussis en CI, E2E web, desktop et accessibilité compris, run [48906839719](https://github.com/FTurleque/argos-tech-platform/actions/runs/48906839719) (2026-12-12) |
| ABO-14 | S1 à S6 | Persistance / DC-3 | 2.1, 2.2, 3.2 | `api/veille/VeilleParProfilTest` (S1 à S3, S5, S6), `chain/MigrationV57Test` (S4), `workspace/subscription/SubscriptionServiceTest`, `argos-ui/tests/vues/abonnements.spec.ts` (S2, masquage) | réussis en CI, run [48906839719](https://github.com/FTurleque/argos-tech-platform/actions/runs/48906839719) (2026-12-12) |
