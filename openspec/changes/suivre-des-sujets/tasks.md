# Tâches : suivre des sujets depuis un catalogue en vignettes

## 1. Catalogue des sujets

- [x] 1.1 Format des fiches `catalog/sujets/*.json` (`formatFiche`, `identifiant`, `libelle`, `description`, `categorie`, `profil`, `icone`, `motsCles`, `criteres` : `technologies`, `paquets`, `sources`, `produitsCalendrier`) et `CatalogueSujets` chargé au démarrage — couvre SUJ-01 — vérification : `ValidateurSujetsTest` passe
- [x] 1.2 Validateur : champs obligatoires, au moins un critère, profil connu du catalogue des profils, icône connue du jeu d'icônes, identifiants uniques ; message nommant le fichier et le champ — couvre SUJ-01-S2, S3 — vérification : `ValidateurSujetsTest` passe
- [x] 1.3 Jeu d'icônes neutres (langage, framework, base de données, outil, film, musique) dans `argos-ui`, liste des noms partagée avec le validateur — couvre SUJ-07 — vérification : test du jeu d'icônes dans `argos-ui/tests/` — preuve : `argos-ui/src/mises-en-page/icones-sujets.ts` (six tracés SVG locaux, repli `outil`) et `argos-ui/tests/icones-sujets.test.mjs` passent ; le test égale les noms à ceux de `argos-server/src/main/resources/catalog/icones-sujets.json` (`langage`, `framework`, `base-de-donnees`, `outil`, `film`, `musique`)
- [x] 1.4 Règle de sélection (`regleSelection` : rubriques, termes inclus et exclus) et exemples pertinents et hors sujet ; contrôle du catalogue qui rejoue les exemples de chaque fiche — couvre SUJ-09 — vérification : `ReglesSelectionSujetsTest` passe

## 2. Sujets de départ et calendrier

- [x] 2.1 Dix fiches Développement aux identifiants du catalogue : `openjdk` (support par distribution), `java` (propositions JEP), `python`, `node-js`, `kotlin`, `spring-boot`, `quarkus`, `vue-js`, `postgresql`, `docker` ; sources candidates de la réserve — décisions D-2 et D-7 — vérification : Argos démarre avec les dix sujets
- [ ] 2.2 Qualifier la source de chaque fiche : identifiants endoflife.date, mode de collecte (flux, page surveillée, API), conditions de réutilisation, quelques correspondances réelles (questions Q-1, Q-2) ; statut reporté dans la réserve — vérification : première synchronisation sans produit `EN_ERREUR` — avancement : identifiants endoflife.date vérifiés contre l'API, mode de collecte constaté et statut reportés dans la réserve ; conditions de réutilisation lues le 2026-12-09 (Q-2, tableau de la réserve : `python` et `quarkus` compatibles, `node-js` sous réserve, six sources écartées, aucune activée faute de collecteur, Q-3) ; reste Q-1, Q-3 et Q-4, et la première synchronisation (tâche 2.3)
- [x] 2.3 Synchronisation quotidienne étendue aux produits des fiches (`CyclesDeVie.synchroniser`) — couvre PRF-15-S3 — vérification : état de fraîcheur des produits des sujets restitué — preuve : `SynchronisationProduitsDesSujetsTest` (produit d'une fiche synchronisé sans référentiel d'espace, échec : échéances conservées et état `EN_ERREUR` restitué par `CyclesDeVie.etats`), `RadarProjetsEnErreurTest` (union des produits des référentiels et des fiches) ; la première synchronisation réelle contre endoflife.date n'est pas exécutée (tâche 2.2); un produit d'une fiche jamais synchronisé reçoit l'état `JAMAIS_SYNCHRONISE` (`VeilleProfilsTest.prf15S3ProduitJamaisSynchronise`)
- [x] 2.4 `CalendrierSorties.echeancesProduits(produits, depuis, jusqua)` et son implémentation dans `CalendrierEndoflife`, sans référentiel d'espace — couvre PRF-15 — vérification : test unitaire du calendrier passe — preuve : `CalendrierCyclesDeVieTest` (échéances `EcheanceProduit` nommant leur produit ; les chemins par référentiel d'espace sont inchangés)

## 3. Abonnements

- [x] 3.1 Filtre `SUJET` accepté par `SubscriptionService` pour un sujet connu, refus 400 sinon — couvre ABO-10-S2 — vérification : `SubscriptionTest` passe — preuve : `SubscriptionTest`, `SubscriptionServiceTest` (port `SujetsConnus`, implémenté par `api.SujetsConnusDuCatalogue` : aucune arête de module nouvelle)
- [x] 3.2 `SignauxAbonnements` : dépliage de `SUJET` en technologies, paquets et sources de la fiche courante ; sujet absent sans effet — couvre ABO-10-S1, S3, S4, SUJ-08 — vérification : `VeilleAbonnementsPersonnelsTest` passe — preuve : `VeilleAbonnementsPersonnelsTest` (fiche courante, équivalence avec `TECHNOLOGY`, sujet retiré, règle de sélection sur fiches de test injectées) ; le volet calendrier d'ABO-10-S1 relève de 6.1
- [x] 3.3 Unicité d'un abonnement personnel par sujet et par compte (index partiel ou contrôle sous verrou, conception « Persistance ») — couvre INV-2, SUJ-03-S2 — vérification : test de concurrence passe — preuve : `UniciteSuiviSujetTest` ; contrôle applicatif sous verrou consultatif de transaction (`SubscriptionService.suivreSujet`, `create`), sans migration
- [x] 3.4 Regroupement des éléments par identifiant avec leurs motifs dans `SignauxAbonnements` et « Ma veille » ; champ `motifs` des réponses ; « Actualités » (PRF-21) ne porte aucun motif — couvre SUJ-10 — vérification : `VeilleProfilsTest` et `VeilleAbonnementsPersonnelsTest` passent — preuve : `VeilleProfilsTest`, `VeilleAbonnementsPersonnelsTest` ; champ `motifs` ajouté (le champ `abonnements` est conservé), `openapi.json` régénéré, `ContratClientIhmTest` et `npm --prefix argos-ui test` passent ; décision du porteur du 2026-12-08 (Q-11) : motifs restitués dans « Ma veille » seulement

## 4. API

- [x] 4.1 `SujetsResource` : `GET /api/v1/sujets` paginé (catégorie, texte, suivis), état de suivi `SUIVI` / `INCLUS` / `NON_SUIVI` — couvre SUJ-02-S1, S2, S4, SUJ-05 — vérification : `SujetsResourceTest` passe — preuve : `SujetsResourceTest` (onglet Développement, recherche, pagination, filtre « suivis », états `SUIVI` / `INCLUS` / `NON_SUIVI`, paramètres invalides) ; indicateurs `elements30j` et `comptes` restitués par `SujetsResourceTest`
- [x] 4.2 `POST` et `DELETE /api/v1/sujets/{id}/suivi`, activation du profil du sujet, 409 pour un sujet inclus — couvre SUJ-03, SUJ-04 — vérification : `SujetsResourceTest` passe — preuve : `SujetsResourceTest` (premier suivi 201 et profil activé, suivi répété 200, abonnement suspendu repris, 404 sujet inconnu, 401 sans jeton, fin du suivi sans désactiver le profil, 409 `SUJET_INCLUS`, suivi d'un autre compte intact) ; matrices `matrice-roles.tsv` et `matrice-isolation.tsv` (`MatriceRolesTest`, `IsolationObjetsTest` passent); limite de débit comptée avant la validation des paramètres (`LimiteDebitSujetsTest`, 429 d'une requête invalide) ; activation du profil atomique (`ActivationProfilAtomiqueTest`, deux activations simultanées gardent chacune leur profil)
- [x] 4.3 Nombre de requêtes fixe pour `GET /api/v1/sujets` — vérification : test de comptage des requêtes passe — preuve : `SujetsRequetesConstantesTest` (même nombre d'instructions SQL sans suivi et avec 5 sujets suivis et 3 inclus)
- [x] 4.4 Contrat OpenAPI mis à jour (`argos-ui/src/api/openapi.json`) — vérification : `ContratClientIhmTest` passe — preuve : `openapi.json` régénéré par `mvn -f argos-server/pom.xml clean test -Dtest=ContratClientIhmTest -Dargos.contrat.regenerer=true` (ajouts seulement : `/api/v1/sujets`, `/api/v1/sujets/{id}/suivi`, champ `sujetsRetires`, `calendrier` et `echeance` de « Ma veille »), `ContratClientIhmTest` et `npm --prefix argos-ui test` passent ; `/api/v1/sujets` figure dans `API_SEULE` de `contrat-api.test.mjs` jusqu'à la tâche 7.1

## 5. Statistiques

- [x] 5.1 Migration Flyway : table `sujet_statistique` et fonction `SECURITY DEFINER` de recalcul appliquant le seuil de 5 — couvre SUJ-06 — vérification : `StatistiquesSujetsTest` passe — preuve : `StatistiquesSujetsTest` (11 tests : seuil en base, contrainte, droits `argos_app` et `argos_technique`, remplacement, validation des entrées, liste vide refusée, calcul plus ancien sans effet) ; migration V42 ; `ProprieteTablesTest`, `ConservationCompleteTest`, `CouvertureRlsTest`, `NettoyageBaseTest` passent ; relecture `relecteur-donnees` faite : aucun constat bloquant ; liste vide, ordre des calculs et bornes de date corrigés, plafond de 100 signaux consigné en Q-9 et arrondi du nombre de comptes en Q-10 de `design.md`; relecture indépendante : un calcul plus ancien ne supprime plus les lignes d'un plus récent (`StatistiquesSujetsTest`), index unique partiel `subscription_suivi_sujet_uk` refusant un doublon de suivi (`UniciteSuiviSujetTest`, `ErreurBase.violationUnicite`), retour arrière complété
- [x] 5.2 Tâche planifiée quotidienne : activité sur 30 jours (signaux et échéances que retiendrait un abonnement au sujet) et nombre de comptes ; valeurs précédentes conservées en cas d'échec — couvre SUJ-06-S1, S2 — vérification : `StatistiquesSujetsTest` passe ; classement de la table dans `ConservationCompleteTest` — preuve : `CalculStatistiquesSujetsTest` (éléments des 30 derniers jours, nombre de comptes, valeurs précédentes conservées en cas d'échec) ; tâche `argos-statistiques-sujets` (`argos.sujets.statistiques.cron`, 05:30), `TachesObserveesTest` et `MethodesAtteintesEnProductionTest` passent; relecture indépendante : un sujet en erreur imprévue garde sa valeur précédente et n'arrête pas les autres, erreur relancée en fin de passe (`CalculStatistiquesSujetsTest`, frontière inscrite à arc42 §8.5) ; date d'un signal consignée en Q-17

## 6. « Ma veille »

- [x] 6.1 `VeilleProfilsResource` : candidats `versions` et `fins-de-support` pour les produits des sujets suivis (abonnements personnels et d'équipe actifs), avec source, produit et sujets — couvre PRF-15-S1, S2, S4, SUJ-11 — vérification : `VeilleProfilsTest` passe ; cible de latence PRF-07 tenue — preuve : `VeilleProfilsTest` (PRF-15-S1 à S4, SUJ-11-S1, 14 tests) ; `VeilleRequetesConstantesTest` ; la cible de latence PRF-07 n'est pas remesurée par ce changement

## 7. IHM

- [x] 7.1 Couche contenu : client `api/sujets.ts`, modèle de vignette, libellés d'état — couvre SUJ-02 — vérification : tests `node --test` de la couche contenu passent — preuve : `argos-ui/tests/sujets.test.mjs` (11 tests : requête, vignette, libellés d'état, messages d'échec) et `contrat-api.test.mjs` passent, `/api/v1/sujets` ayant quitté `API_SEULE`
- [x] 7.2 Page « Découvrir » (onglets, recherche, filtre « Suivis », pagination) et entrée de navigation — couvre SUJ-02-S1, S2, S4 — vérification : `tests/vues/decouvrir.spec.ts` passe — preuve : `decouvrir.spec.ts` (25 tests : onglet, recherche, filtre « Suivis », pagination, états de chargement, vide et erreur), `navigation-entrees.test.mjs`, `garde.test.mjs` et `npm --prefix argos-ui run build` passent ; entrée « Découvrir » du groupe « Suivre », route `/decouvrir`, lien « Gérer mes sujets » vers cette page
- [x] 7.3 Vignette dans les quatre mises en page, mêmes informations, bouton à trois états avec « Ne plus suivre » au survol et au clavier — couvre SUJ-02-S3, S5, SUJ-05 — vérification : `tests/vues/decouvrir.spec.ts` et tests de contraste passent — preuve : `decouvrir.spec.ts` (bouton à trois états, « Ne plus suivre » au survol et au clavier, `INCLUS` sans bouton), `mises-en-page-sujets.test.mjs` (quatre mises en page, mêmes informations) et `contrastes.test.mjs` (styles de la liste) passent
- [ ] 7.4 Parcours E2E : suivre puis ne plus suivre un sujet, aucune image externe — couvre SUJ-03-S1, SUJ-04-S1, SUJ-07-S1 — vérification : `npm --prefix e2e test` passe
- [x] 7.5 Affichage des motifs, des échéances et des sujets retirés : mention « Sujets suivis » des éléments de « Ma veille » dans les quatre mises en page, échéance de produit nommée par sa nature (sortie, correctif, fin de support), son produit, sa version, sa date et sa source à la place du type brut, signalement d'un abonnement à un sujet retiré dans la page « Abonnements », commentaire de `sujets.ts` rapporté à Q-15 — couvre SUJ-08-S1, SUJ-10-S1, SUJ-11-S1, PRF-15 (Q-12) — vérification : tests `node --test` et Vitest des vues passent — preuve : `argos-ui/tests/veille-affichee.test.mjs` (motifs d'un élément retenu par deux sujets, échéance nommée par sa nature, son produit, sa version, sa date et sa source, produit d'une distribution, nature inconnue), `mises-en-page.test.mjs` (échéance et sujets identiques dans les quatre mises en page, type brut absent), `tests/vues/veille.spec.ts` (« Ma veille » dans chacune des quatre mises en page), `abonnements.test.mjs` et `tests/vues/abonnements.spec.ts` (sujet retiré signalé, actions conservées, aucun signalement sans le champ), `sujets.test.mjs` (Q-15) ; `npm --prefix argos-ui test` (node --test : 340 réussis ; Vitest : 355 réussis), `npm --prefix argos-ui run typecheck` et `npm --prefix argos-ui run build` passent ; le fil des abonnements (`GET /api/v1/me/watch`) reste servi sans client de l'IHM (`API_SEULE` de `contrat-api.test.mjs`) : ses motifs ne s'affichent pas dans l'IHM

## 8. Documentation durable et décisions

- [x] 8.1 Fiche `docs/specifications/catalogue-sujets.md` et ligne `catalogue-sujets` (`SUJ`) dans le registre de `docs/specifications/README.md` — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : fiche créée (états `[EXISTANT]` avec preuves, écarts, Q-12 à Q-15, DF-SUJ-1 et DF-SUJ-2 inventoriés dans le registre) ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 8.2 Fiches `abonnements-veille` (ABO-10) et `profils-veille` (PRF-15) ; arc42 §5.3 et §5.4 ; inventaire des diagrammes (DC-1 à DC-3) — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : fiches mises à jour, ainsi que `affichage-personnalise` et `a-propos-aide` (navigation « Découvrir ») ; arc42 §5.3 (catalog, workspace, release-radar, impact-engine), §5.4.4 (nouveau), §8.15 ; §5.6 inchangé (aucune arête nouvelle) ; `docs/architecture/diagrams/README.md` : aucun diagramme d'architecture, DC-1 à DC-3 restent dans `design.md` ; texte de `design.md` sur `catalog → workspace` corrigé ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 8.3 Guide d'exploitation : rédiger, vérifier et publier une fiche de sujet — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : `docs/deploiement/fiches-de-sujets.md` (rédiger, vérifier, publier, corriger, retirer, quotas) ; `node scripts/verifier-docs.mjs` sans erreur ; les commandes de vérification du guide ne sont pas exécutées par cette tâche
- [x] 8.4 ADR-0044 soumis au porteur du projet ; à son acceptation, index mis à jour — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : ADR-0044 accepté par le porteur le 2026-12-09, statut `Accepté` dans l'ADR, `docs/architecture/adr/README.md` et `arc42/09-decisions.md`

## 9. Vérifications d'intégration

- [x] 9.1 Valider le changement — vérification : `openspec validate suivre-des-sujets --strict` réussit — preuve : « Change 'suivre-des-sujets' is valid » le 2026-12-10 (OpenSpec 2.2.0, `main` à `16bce5e4`)
- [x] 9.2 Aucune arête de module nouvelle (`releaseradar → catalog` déjà autorisée) — vérification : `ModuleBoundariesTest` passe — preuve : `mvn -B -f argos-server/pom.xml clean test -Dtest=ActualitesEmploiTest,ModuleBoundariesTest` du 2026-12-10 sur `main` à `16bce5e4` : `ModuleBoundariesTest` 55 tests, aucun échec, BUILD SUCCESS
- [ ] 9.3 Suite complète — vérification : `mvn -B verify`, `npm --prefix argos-ui test`, `npm --prefix e2e test` passent

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| SUJ-01 | SUJ-01-S1 | Modèle de domaine / DC-3 | 1.1, 2.1 | `ValidateurSujetsTest` | passé (2026-12-08) |
| SUJ-01 | SUJ-01-S2 | D1 | 1.2 | `ValidateurSujetsTest` | passé (2026-12-08) |
| SUJ-01 | SUJ-01-S3 | D1 | 1.2, 1.3 | `ValidateurSujetsTest` | passé (2026-12-08) |
| SUJ-01 | SUJ-01-S4 | Modèle de domaine / DC-3 | 1.1, 1.2 | `ValidateurSujetsTest` | passé (2026-12-08) |
| SUJ-01 | SUJ-01-S5 | D1 ; D5 | 1.2, 1.4 | `ValidateurSujetsTest` | passé (2026-12-08) |
| SUJ-02 | SUJ-02-S1 | Contrats d'interface / DC-1 | 4.1, 7.2 | `SujetsResourceTest` ; `decouvrir.spec.ts` | passé (2026-12-08) : serveur (`SujetsResourceTest`) et IHM (`decouvrir.spec.ts`) |
| SUJ-02 | SUJ-02-S2 | Contrats d'interface | 4.1, 7.2 | `SujetsResourceTest` | passé (2026-12-08) |
| SUJ-02 | SUJ-02-S3 | Composants | 7.3 | `decouvrir.spec.ts` ; `mises-en-page-sujets.test.mjs` | passé (2026-12-08) |
| SUJ-02 | SUJ-02-S4 | Contrats d'interface | 4.1, 7.2 | `SujetsResourceTest` ; `decouvrir.spec.ts` | passé (2026-12-08) : serveur (`SujetsResourceTest`) et IHM (`decouvrir.spec.ts`) |
| SUJ-02 | SUJ-02-S5 | Composants | 7.3 | `decouvrir.spec.ts` | passé (2026-12-08) |
| SUJ-03 | SUJ-03-S1 | Traitements / DC-2 | 4.2, 7.4 | `SujetsResourceTest` ; E2E | passé (2026-12-08) côté serveur (`SujetsResourceTest`) ; E2E `sujets.spec.ts` écrit, non exécuté (7.4) |
| SUJ-03 | SUJ-03-S2 | Transactions | 3.3, 4.2 | test de concurrence | passé (2026-12-08) : unicité sous verrou et par index (`UniciteSuiviSujetTest`), profils sans perte (`ActivationProfilAtomiqueTest`) et 200 de `POST /api/v1/sujets/{id}/suivi` (`SujetsResourceTest`) |
| SUJ-03 | SUJ-03-S3 | Contrats d'interface | 4.2 | `SujetsResourceTest` | passé (2026-12-08) |
| SUJ-04 | SUJ-04-S1 | Traitements / DC-2 | 4.2, 7.4 | `SujetsResourceTest` ; E2E | passé (2026-12-08) côté serveur (`SujetsResourceTest`) ; E2E `sujets.spec.ts` écrit, non exécuté (7.4) |
| SUJ-04 | SUJ-04-S2 | Transactions | 4.2 | `SujetsResourceTest` | passé (2026-12-08) |
| SUJ-05 | SUJ-05-S1 | Traitements / DC-2 | 4.1, 7.3 | `SujetsResourceTest` | passé (2026-12-08) : serveur (`SujetsResourceTest`) et bouton à trois états (`decouvrir.spec.ts`) |
| SUJ-06 | SUJ-06-S1 | Persistance ; D4 | 5.1, 5.2 | `StatistiquesSujetsTest` ; `CalculStatistiquesSujetsTest` ; `SujetsResourceTest` | passé (2026-12-08) : dont isolement d'un sujet en erreur et calcul plus ancien sans effet |
| SUJ-06 | SUJ-06-S2 | Sécurité et isolation ; D4 | 5.1 | `StatistiquesSujetsTest` | passé (2026-12-08) |
| SUJ-07 | SUJ-07-S1 | Sécurité et isolation | 1.3, 7.4 | `icones-sujets.test.mjs` ; E2E `sujets.spec.ts` | icônes locales passées (2026-12-08) ; E2E écrit, non exécuté (7.4) |
| SUJ-08 | SUJ-08-S1 | Gestion des erreurs | 3.2, 4.2, 7.5 | `SujetsResourceTest` ; `VeilleAbonnementsPersonnelsTest` ; `abonnements.test.mjs` ; `abonnements.spec.ts` | passé (2026-12-08) : serveur (`SujetsResourceTest`) et IHM (`abonnements.spec.ts`) |
| ABO-10 | ABO-10-S1 | D2 / DC-1 | 3.2 | `VeilleAbonnementsPersonnelsTest` | passé (2026-12-08) |
| ABO-10 | ABO-10-S2 | Contrats d'interface | 3.1 | `SubscriptionTest` | passé (2026-12-08) |
| ABO-10 | ABO-10-S3 | D2 | 3.2 | `VeilleAbonnementsPersonnelsTest` | passé (2026-12-08) |
| ABO-10 | ABO-10-S4 | Gestion des erreurs | 3.2 | `VeilleAbonnementsPersonnelsTest` | passé (2026-12-08) |
| PRF-15 | PRF-15-S1 | D3 / DC-1 | 2.4, 6.1, 7.5 | `VeilleProfilsTest` ; `veille-affichee.test.mjs` ; `veille.spec.ts` | passé (2026-12-08) : serveur (`VeilleProfilsTest`) et IHM (`veille.spec.ts`, source, produit, nature, sujet) |
| PRF-15 | PRF-15-S2 | D3 | 6.1 | `VeilleProfilsTest` | passé (2026-12-08) |
| PRF-15 | PRF-15-S3 | Gestion des erreurs | 2.3 | `VeilleProfilsTest` | passé (2026-12-08) : dont produit jamais synchronisé |
| PRF-15 | PRF-15-S4 | D3 | 6.1, 7.5 | `VeilleProfilsTest` ; `veille-affichee.test.mjs` | passé (2026-12-08) : serveur (`VeilleProfilsTest`) et IHM (`veille-affichee.test.mjs`, tous les sujets d'une échéance) |
| SUJ-09 | SUJ-09-S1 | D5 / DC-3 | 1.4 | `ReglesSelectionSujetsTest` | passé (2026-12-08) |
| SUJ-09 | SUJ-09-S2 | D5 | 1.4 | `ReglesSelectionSujetsTest` | passé (2026-12-08) |
| SUJ-09 | SUJ-09-S3 | D5 | 1.4 | `ReglesSelectionSujetsTest` | passé (2026-12-08) |
| SUJ-09 | SUJ-09-S4 | D5 / DC-3 | 1.4 | `ReglesSelectionSujetsTest` | passé (2026-12-08) |
| SUJ-09 | SUJ-09-S5 | D5 | 1.4 | `ReglesSelectionSujetsTest` | passé (2026-12-08) |
| SUJ-10 | SUJ-10-S1 | Traitements et interactions | 3.4, 7.5 | `VeilleProfilsTest` ; `veille-affichee.test.mjs` ; `mises-en-page.test.mjs` | passé (2026-12-08) : serveur (`VeilleProfilsTest`) et IHM (`veille-affichee.test.mjs`, `mises-en-page.test.mjs`) |
| SUJ-11 | SUJ-11-S1 | D3 | 6.1, 7.5 | `VeilleProfilsTest` ; `veille-affichee.test.mjs` | passé (2026-12-08) : serveur (`VeilleProfilsTest`) et IHM (`veille-affichee.test.mjs`, produit nommé) |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive suivre-des-sujets).
- Après archivage, vérifier que la section Purpose de la spec principale `catalogue-sujets` contient le lien vers la fiche durable.
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/suivre-des-sujets/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
