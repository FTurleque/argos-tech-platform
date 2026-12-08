# Tâches : suivre des sujets depuis un catalogue en vignettes

## 1. Catalogue des sujets

- [x] 1.1 Format des fiches `catalog/sujets/*.json` (`formatFiche`, `identifiant`, `libelle`, `description`, `categorie`, `profil`, `icone`, `motsCles`, `criteres` : `technologies`, `paquets`, `sources`, `produitsCalendrier`) et `CatalogueSujets` chargé au démarrage — couvre SUJ-01 — vérification : `ValidateurSujetsTest` passe
- [x] 1.2 Validateur : champs obligatoires, au moins un critère, profil connu du catalogue des profils, icône connue du jeu d'icônes, identifiants uniques ; message nommant le fichier et le champ — couvre SUJ-01-S2, S3 — vérification : `ValidateurSujetsTest` passe
- [ ] 1.3 Jeu d'icônes neutres (langage, framework, base de données, outil, film, musique) dans `argos-ui`, liste des noms partagée avec le validateur — couvre SUJ-07 — vérification : test du jeu d'icônes dans `argos-ui/tests/` — avancement : la liste des noms (`langage`, `framework`, `base-de-donnees`, `outil`, `film`, `musique`, ressource `argos-server/src/main/resources/catalog/icones-sujets.json`) est partagée avec le validateur ; reste le jeu d'icônes SVG et son test côté `argos-ui`
- [x] 1.4 Règle de sélection (`regleSelection` : rubriques, termes inclus et exclus) et exemples pertinents et hors sujet ; contrôle du catalogue qui rejoue les exemples de chaque fiche — couvre SUJ-09 — vérification : `ReglesSelectionSujetsTest` passe

## 2. Sujets de départ et calendrier

- [x] 2.1 Dix fiches Développement aux identifiants du catalogue : `openjdk` (support par distribution), `java` (propositions JEP), `python`, `node-js`, `kotlin`, `spring-boot`, `quarkus`, `vue-js`, `postgresql`, `docker` ; sources candidates de la réserve — décisions D-2 et D-7 — vérification : Argos démarre avec les dix sujets
- [ ] 2.2 Qualifier la source de chaque fiche : identifiants endoflife.date, mode de collecte (flux, page surveillée, API), conditions de réutilisation, quelques correspondances réelles (questions Q-1, Q-2) ; statut reporté dans la réserve — vérification : première synchronisation sans produit `EN_ERREUR` — avancement : identifiants endoflife.date vérifiés contre l'API, mode de collecte constaté et statut reportés dans la réserve ; reste les conditions de réutilisation (Q-2), Q-1, Q-3 et Q-4, et la première synchronisation (tâche 2.3)
- [x] 2.3 Synchronisation quotidienne étendue aux produits des fiches (`CyclesDeVie.synchroniser`) — couvre PRF-15-S3 — vérification : état de fraîcheur des produits des sujets restitué — preuve : `SynchronisationProduitsDesSujetsTest` (produit d'une fiche synchronisé sans référentiel d'espace, échec : échéances conservées et état `EN_ERREUR` restitué par `CyclesDeVie.etats`), `RadarProjetsEnErreurTest` (union des produits des référentiels et des fiches) ; la première synchronisation réelle contre endoflife.date n'est pas exécutée (tâche 2.2)
- [x] 2.4 `CalendrierSorties.echeancesProduits(produits, depuis, jusqua)` et son implémentation dans `CalendrierEndoflife`, sans référentiel d'espace — couvre PRF-15 — vérification : test unitaire du calendrier passe — preuve : `CalendrierCyclesDeVieTest` (échéances `EcheanceProduit` nommant leur produit ; les chemins par référentiel d'espace sont inchangés)

## 3. Abonnements

- [x] 3.1 Filtre `SUJET` accepté par `SubscriptionService` pour un sujet connu, refus 400 sinon — couvre ABO-10-S2 — vérification : `SubscriptionTest` passe — preuve : `SubscriptionTest`, `SubscriptionServiceTest` (port `SujetsConnus`, implémenté par `api.SujetsConnusDuCatalogue` : aucune arête de module nouvelle)
- [x] 3.2 `SignauxAbonnements` : dépliage de `SUJET` en technologies, paquets et sources de la fiche courante ; sujet absent sans effet — couvre ABO-10-S1, S3, S4, SUJ-08 — vérification : `VeilleAbonnementsPersonnelsTest` passe — preuve : `VeilleAbonnementsPersonnelsTest` (fiche courante, équivalence avec `TECHNOLOGY`, sujet retiré, règle de sélection sur fiches de test injectées) ; le volet calendrier d'ABO-10-S1 relève de 6.1
- [x] 3.3 Unicité d'un abonnement personnel par sujet et par compte (index partiel ou contrôle sous verrou, conception « Persistance ») — couvre INV-2, SUJ-03-S2 — vérification : test de concurrence passe — preuve : `UniciteSuiviSujetTest` ; contrôle applicatif sous verrou consultatif de transaction (`SubscriptionService.suivreSujet`, `create`), sans migration
- [x] 3.4 Regroupement des éléments par identifiant avec leurs motifs dans `SignauxAbonnements` et « Ma veille » ; champ `motifs` des réponses — couvre SUJ-10 — vérification : `VeilleProfilsTest` et `VeilleAbonnementsPersonnelsTest` passent — preuve : `VeilleProfilsTest`, `VeilleAbonnementsPersonnelsTest` ; champ `motifs` ajouté (le champ `abonnements` est conservé), `openapi.json` régénéré, `ContratClientIhmTest` et `npm --prefix argos-ui test` passent

## 4. API

- [ ] 4.1 `SujetsResource` : `GET /api/v1/sujets` paginé (catégorie, texte, suivis), état de suivi `SUIVI` / `INCLUS` / `NON_SUIVI` — couvre SUJ-02-S1, S2, S4, SUJ-05 — vérification : `SujetsResourceTest` passe
- [ ] 4.2 `POST` et `DELETE /api/v1/sujets/{id}/suivi`, activation du profil du sujet, 409 pour un sujet inclus — couvre SUJ-03, SUJ-04 — vérification : `SujetsResourceTest` passe
- [ ] 4.3 Nombre de requêtes fixe pour `GET /api/v1/sujets` — vérification : test de comptage des requêtes passe
- [ ] 4.4 Contrat OpenAPI mis à jour (`argos-ui/src/api/openapi.json`) — vérification : `ContratClientIhmTest` passe

## 5. Statistiques

- [ ] 5.1 Migration Flyway : table `sujet_statistique` et fonction `SECURITY DEFINER` de recalcul appliquant le seuil de 5 — couvre SUJ-06 — vérification : `StatistiquesSujetsTest` passe
- [ ] 5.2 Tâche planifiée quotidienne : activité sur 30 jours (signaux et échéances que retiendrait un abonnement au sujet) et nombre de comptes ; valeurs précédentes conservées en cas d'échec — couvre SUJ-06-S1, S2 — vérification : `StatistiquesSujetsTest` passe ; classement de la table dans `ConservationCompleteTest`

## 6. « Ma veille »

- [ ] 6.1 `VeilleProfilsResource` : candidats `versions` et `fins-de-support` pour les produits des sujets suivis (abonnements personnels et d'équipe actifs), avec source, produit et sujets — couvre PRF-15-S1, S2, S4, SUJ-11 — vérification : `VeilleProfilsTest` passe ; cible de latence PRF-07 tenue

## 7. IHM

- [ ] 7.1 Couche contenu : client `api/sujets.ts`, modèle de vignette, libellés d'état — couvre SUJ-02 — vérification : tests `node --test` de la couche contenu passent
- [ ] 7.2 Page « Découvrir » (onglets, recherche, filtre « Suivis », pagination) et entrée de navigation — couvre SUJ-02-S1, S2, S4 — vérification : `tests/vues/decouvrir.spec.ts` passe
- [ ] 7.3 Vignette dans les quatre mises en page, mêmes informations, bouton à trois états avec « Ne plus suivre » au survol et au clavier — couvre SUJ-02-S3, S5, SUJ-05 — vérification : `tests/vues/decouvrir.spec.ts` et tests de contraste passent
- [ ] 7.4 Parcours E2E : suivre puis ne plus suivre un sujet, aucune image externe — couvre SUJ-03-S1, SUJ-04-S1, SUJ-07-S1 — vérification : `npm --prefix e2e test` passe

## 8. Documentation durable et décisions

- [ ] 8.1 Fiche fiche catalogue-sujets.md (à créer) et ligne `catalogue-sujets` (`SUJ`) dans le registre de `docs/specifications/README.md` — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 8.2 Fiches `abonnements-veille` (ABO-10) et `profils-veille` (PRF-15) ; arc42 §5.3 et §5.4 ; inventaire des diagrammes (DC-1 à DC-3) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 8.3 Guide d'exploitation : rédiger, vérifier et publier une fiche de sujet — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 8.4 ADR-0044 (Proposé) soumis au porteur du projet ; à son acceptation, index mis à jour — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 9. Vérifications d'intégration

- [ ] 9.1 Valider le changement — vérification : `openspec validate suivre-des-sujets --strict` réussit
- [ ] 9.2 Aucune arête de module nouvelle (`releaseradar → catalog` déjà autorisée) — vérification : `ModuleBoundariesTest` passe
- [ ] 9.3 Suite complète — vérification : `mvn -B verify`, `npm --prefix argos-ui test`, `npm --prefix e2e test` passent

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| SUJ-01 | SUJ-01-S1 | Modèle de domaine / DC-3 | 1.1, 2.1 | `ValidateurSujetsTest` | passé (2026-12-08) |
| SUJ-01 | SUJ-01-S2 | D1 | 1.2 | `ValidateurSujetsTest` | passé (2026-12-08) |
| SUJ-01 | SUJ-01-S3 | D1 | 1.2, 1.3 | `ValidateurSujetsTest` | passé (2026-12-08) |
| SUJ-01 | SUJ-01-S4 | Modèle de domaine / DC-3 | 1.1, 1.2 | `ValidateurSujetsTest` | passé (2026-12-08) |
| SUJ-01 | SUJ-01-S5 | D1 ; D5 | 1.2, 1.4 | `ValidateurSujetsTest` | passé (2026-12-08) |
| SUJ-02 | SUJ-02-S1 | Contrats d'interface / DC-1 | 4.1, 7.2 | `SujetsResourceTest` ; `decouvrir.spec.ts` | à écrire |
| SUJ-02 | SUJ-02-S2 | Contrats d'interface | 4.1, 7.2 | `SujetsResourceTest` | à écrire |
| SUJ-02 | SUJ-02-S3 | Composants | 7.3 | `decouvrir.spec.ts` | à écrire |
| SUJ-02 | SUJ-02-S4 | Contrats d'interface | 4.1, 7.2 | `SujetsResourceTest` | à écrire |
| SUJ-02 | SUJ-02-S5 | Composants | 7.3 | `decouvrir.spec.ts` | à écrire |
| SUJ-03 | SUJ-03-S1 | Traitements / DC-2 | 4.2, 7.4 | `SujetsResourceTest` ; E2E | à écrire |
| SUJ-03 | SUJ-03-S2 | Transactions | 3.3, 4.2 | test de concurrence | passé (2026-12-08) pour l'unicité ; le 200 de `POST /api/v1/sujets/{id}/suivi` reste à écrire (4.2) |
| SUJ-03 | SUJ-03-S3 | Contrats d'interface | 4.2 | `SujetsResourceTest` | à écrire |
| SUJ-04 | SUJ-04-S1 | Traitements / DC-2 | 4.2, 7.4 | `SujetsResourceTest` ; E2E | à écrire |
| SUJ-04 | SUJ-04-S2 | Transactions | 4.2 | `SujetsResourceTest` | à écrire |
| SUJ-05 | SUJ-05-S1 | Traitements / DC-2 | 4.1, 7.3 | `SujetsResourceTest` | à écrire |
| SUJ-06 | SUJ-06-S1 | Persistance ; D4 | 5.1, 5.2 | `StatistiquesSujetsTest` | à écrire |
| SUJ-06 | SUJ-06-S2 | Sécurité et isolation ; D4 | 5.1 | `StatistiquesSujetsTest` | à écrire |
| SUJ-07 | SUJ-07-S1 | Sécurité et isolation | 1.3, 7.4 | E2E | à écrire |
| SUJ-08 | SUJ-08-S1 | Gestion des erreurs | 3.2 | `SujetsResourceTest` | partiel : aucun élément tiré d'un sujet retiré, passé (2026-12-08) ; abonnement listé comme « sujet retiré » à écrire |
| ABO-10 | ABO-10-S1 | D2 / DC-1 | 3.2 | `VeilleAbonnementsPersonnelsTest` | partiel : fiche courante pour les signaux, passé (2026-12-08) ; versions et fins de support du produit ajouté, à écrire (6.1) |
| ABO-10 | ABO-10-S2 | Contrats d'interface | 3.1 | `SubscriptionTest` | passé (2026-12-08) |
| ABO-10 | ABO-10-S3 | D2 | 3.2 | `VeilleAbonnementsPersonnelsTest` | passé (2026-12-08) |
| ABO-10 | ABO-10-S4 | Gestion des erreurs | 3.2 | `VeilleAbonnementsPersonnelsTest` | passé (2026-12-08) |
| PRF-15 | PRF-15-S1 | D3 / DC-1 | 2.4, 6.1 | `VeilleProfilsTest` | partiel : `echeancesProduits` (2.4) passé (2026-12-08) ; restitution dans « Ma veille » à écrire (6.1) |
| PRF-15 | PRF-15-S2 | D3 | 6.1 | `VeilleProfilsTest` | à écrire |
| PRF-15 | PRF-15-S3 | Gestion des erreurs | 2.3 | `VeilleProfilsTest` | partiel : synchronisation, échéances conservées et état de fraîcheur passés (2026-12-08) ; restitution dans « Ma veille » à écrire (6.1) |
| PRF-15 | PRF-15-S4 | D3 | 6.1 | `VeilleProfilsTest` | à écrire |
| SUJ-09 | SUJ-09-S1 | D5 / DC-3 | 1.4 | `ReglesSelectionSujetsTest` | passé (2026-12-08) |
| SUJ-09 | SUJ-09-S2 | D5 | 1.4 | `ReglesSelectionSujetsTest` | passé (2026-12-08) |
| SUJ-09 | SUJ-09-S3 | D5 | 1.4 | `ReglesSelectionSujetsTest` | passé (2026-12-08) |
| SUJ-09 | SUJ-09-S4 | D5 / DC-3 | 1.4 | `ReglesSelectionSujetsTest` | passé (2026-12-08) |
| SUJ-09 | SUJ-09-S5 | D5 | 1.4 | `ReglesSelectionSujetsTest` | passé (2026-12-08) |
| SUJ-10 | SUJ-10-S1 | Traitements et interactions | 3.4 | `VeilleProfilsTest` | passé (2026-12-08) |
| SUJ-11 | SUJ-11-S1 | D3 | 6.1 | `VeilleProfilsTest` | partiel : échéances nommant leur produit (2.4), passé (2026-12-08) ; restitution dans « Ma veille » à écrire (6.1) |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive suivre-des-sujets).
- Après archivage, vérifier que la section Purpose de la spec principale `catalogue-sujets` contient le lien vers la fiche durable.
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/suivre-des-sujets/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
