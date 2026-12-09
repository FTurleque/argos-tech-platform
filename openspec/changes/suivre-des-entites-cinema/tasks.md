# Tâches : suivre des entités du cinéma et des séries

Prérequis : changement `suivre-des-sujets` livré (page « Découvrir », SUJ-09, SUJ-10). La section 1 forme le socle commun aux entités : une fois livrée, ce changement et `suivre-des-entites-musique` avancent en parallèle (décision DE-1).

## 1. Socle des entités

- [x] 1.1 Module `entites` et arêtes `entites → catalog`, `entites → ingestion`, `api → entites` dans `ModuleBoundariesTest` — vérification : `ModuleBoundariesTest` passe
- [x] 1.2 Migration Flyway : `entite`, `entite_evenement` (unicité entité, pays, type), `entite_evenement_historique`, `entite_article`, `entite_signalement` — couvre ENT-01, INV-2 — vérification : migration appliquée par les tests d'intégration
- [x] 1.3 `RegistreEntites` : format `<source>:<identifiant>`, copie minimale, résolution — couvre ENT-01 — vérification : `RegistreEntitesTest` passe
- [x] 1.4 Filtre `ENTITE` et options dans `SubscriptionService` ; refus pour un abonnement d'équipe ou un identifiant mal formé — couvre ABO-11-S2, S3 — vérification : `SubscriptionTest` passe
- [x] 1.5 Dépliage de `ENTITE` dans `SignauxAbonnements`, options appliquées, regroupement avec motifs — couvre ABO-11-S1, ENT-09-S1 — vérification : `VeilleAbonnementsPersonnelsTest` passe
- [x] 1.6 Fiches de médias `catalog/medias/*.json` (flux obligatoire, règle de sélection) et validateur — couvre ENT-08-S1 — vérification : `ValidateurMediasTest` passe
- [x] 1.7 Collecte des flux des médias, extrait borné à 300 caractères, mention « rapporté par » — couvre ENT-08-S2, S3 — vérification : `CollecteEntitesTest` passe
- [x] 1.8 Rattachement des articles par deux indices, motifs listant les indices — couvre ENT-09-S1, S2 — vérification : `RattachementArticlesTest` passe
- [x] 1.9 Signalement « hors sujet » réservé à l'exploitant ; signalements versés aux exemples hors sujet de la règle du média — couvre ENT-09-S3, S4 — vérification : `EntitesResourceTest` passe
- [x] 1.10 Fonction privilégiée des entités à collecter et comptage des univers et médias avec seuil de 5 ; règle de conservation des entités non suivies depuis 90 jours (ADR-0041) et des rattachements d'articles disparus, classement des six tables de V43 (dont `media_article`, collectée par la tâche 1.7) dans `ConservationCompleteTest` — couvre ENT-10, ENT-11 — vérification : `EntitesResourceTest` et `PlansDesPurgesTest` passent — preuve : `mvn clean test` du 2026-12-09 : `EntitesSuivieesTest` (fonctions, seuil de 5 comptes), `ConservationEntitesTest`, `PlansEntitesTest` (EXPLAIN de la requête des articles et des purges, index `media_article_media_collecte`), `PlansDesPurgesTest`, `ConservationCompleteTest`, `SchemaEntitesTest` (droits et chemin de recherche des fonctions). Limites : la fonction des entités à collecter n'a pas encore d'appelant de production (tâche 3.2) ; l'EXPLAIN du lot d'`entites-non-suivies` ne voit que l'appel de la fonction ; plans mesurés sur un seul média (questions Q-11 à Q-14 du rapport)
- [x] 1.11 `EntitesResource` : recherche, détail, suivre, ne plus suivre ; contrat OpenAPI — couvre ENT-02, ENT-03 — vérification : `EntitesResourceTest` et `ContratClientIhmTest` passent — preuve : `EntitesResourceTest`, `LimiteDebitEntitesTest`, matrices `MatriceRolesTest` et `IsolationObjetsTest`, `ContratClientIhmTest` (instantané `openapi.json` régénéré), `npm --prefix argos-ui run typecheck`

## 2. Profil culture

- [x] 2.1 Manifeste `catalog/profils/culture.json` : rubriques `actualites`, `sorties`, `disponibilites` — couvre PRF-16 — vérification : `ValidateurManifeste` accepte le manifeste — preuve : `ManifesteCultureTest` (le manifeste est accepté par `ValidateurManifeste`)
- [x] 2.2 Rubriques du profil dans « Actualités », thème « Cinéma et séries », en trois sections (question Q-3, décision du porteur du 2026-12-08), attribution TMDB et JustWatch — couvre PRF-16-S1 à S4 — vérification : `ActualitesParThemeTest` étendu et test de la vue passent — preuve : `ActualitesParThemeTest` étendu et `tests/vues/actualites.spec.ts` ; sections Actualités et Sorties alimentées, Disponibilités vide jusqu'à la tâche 3.3 ; mention de TMDB et de JustWatch en texte, sans logo (question Q-17)
- [x] 2.3 Activation du profil `culture` au premier suivi d'une entité — couvre ENT-03-S1 — vérification : `EntitesResourceTest` passe — preuve : `EntitesResourceTest.ent03S1SuiviAvecLesOptionsParDefaut` et `ent03S2NePlusSuivre`

## 3. Connecteur TMDB

- [x] 3.1 `ClientTmdb` : recherche multiple, détails, crédits combinés, dates de sortie, fournisseurs de visionnage ; clé en secret ; débit borné ; santé de la source — couvre ENT-02 — vérification : test du client contre réponses enregistrées — preuve : `ClientTmdbTest` (29, réponses enregistrées sous `fixtures/tmdb`, `NOTICE`), `SanteTmdbTest` (3), `SourceTmdbTest` (5), `ClientsHttpCommunsTest`, `mvn clean test` du 2026-12-09 ; aucune clé ni valeur de quota dans le dépôt (questions D-Q23, D-Q24)
- [x] 3.2 Collecte planifiée une fois par entité suivie ; événements par pays et type, historique des reports, états — couvre ENT-05, ENT-10-S1 — vérification : `CollecteEntitesTest` passe — preuve : `CollecteSortiesTest` (21, la collecte des sorties est dans cette classe ; `CollecteEntitesTest` reste celle des flux de médias et passe), `PlansSortiesEntitesTest` (2, plans des lectures sur tables remplies, C-Q13), `TachesObserveesTest`, `mvn clean test` du 2026-12-09
- [x] 3.3 Disponibilités « repéré le » à la première observation, attribution JustWatch — couvre ENT-06 — vérification : `CollecteEntitesTest` passe — preuve : `CollecteSortiesTest.ent06S1UneDisponibiliteEstRepereeLaPremiereFois`, `ActualitesParThemeTest` (attribution JustWatch dans la section Disponibilités), `SchemaEntitesTest`, `mvn clean test` du 2026-12-09
- [x] 3.4 Filtre par fonction sur les crédits combinés — couvre ENT-07 — vérification : `EvenementsEntitesTest` passe — preuve : `EvenementsEntitesTest` (11), `RegistreEntitesTest`, `UniversEntitesTest` (7), `CollecteSortiesTest.lesCreditsSontEnregistresAvecLeurFonction`, `mvn clean test` du 2026-12-09
- [x] 3.5 Liens de bandes-annonces : vérifier ce que TMDB fournit ; décision du porteur du 2026-12-08 (Q-2) : simple lien externe — vérification : décision notée dans la proposition — preuve : vérification de la documentation publique de TMDB et décision consignées dans la décision D5 de la conception et la question Q-2 de la proposition ; `CollecteSortiesTest.lesBandesAnnoncesSontDesLiensExternes`, `ClientTmdbTest`, `SchemaEntitesTest` (la base refuse tout lien qui n'est pas celui de l'hébergeur), `mvn clean test` du 2026-12-09

## 4. Univers et médias de départ

- [ ] 4.1 Proposer au porteur du projet une liste de médias cinéma qui publient un flux RSS, vérifié un par un ; fiches des médias retenus (question Q-1) — vérification : liste validée, collecte sans erreur
- [x] 4.2 Fiches `catalog/univers/*.json` : Marvel (MCU), Marvel (toutes adaptations), DC, Star Wars, Star Trek, Alien, Le Seigneur des anneaux ; validateur — couvre ENT-04 — vérification : `ValidateurUniversTest` passe et Argos démarre avec les sept univers — preuve : `ValidateurUniversTest` (12), `CatalogueUniversTest` (8, les sept fiches de production), `UniversEntitesTest` et `EntitesResourceTest` (démarrage Quarkus avec les sept univers), `mvn clean test` du 2026-12-09 ; composition des univers à confirmer par le porteur (question D-Q27)

## 5. IHM

- [ ] 5.1 Recherche d'entités dans « Découvrir », indice de désambiguïsation, mention de recherche externe indisponible — couvre ENT-02 — vérification : test unitaire IHM
- [ ] 5.2 Vignette d'entité et panneau d'options (types, territoire, fonctions) dans les quatre mises en page — couvre ENT-03 — vérification : test unitaire IHM
- [ ] 5.3 Mentions TMDB et JustWatch ; aucune image externe — couvre ENT-10-S2 — vérification : entites.spec.ts (à créer)

## 6. Documentation

- [ ] 6.1 Fiche entites-suivies.md (à créer), fiches `abonnements-veille` et `profils-veille`, arc42 §5, inventaire des diagrammes, guide d'exploitation — vérification : `node scripts/verifier-docs.mjs` passe

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ENT-01 | S1 à S3 | Modèle de domaine / DC-2 ; D1 | 1.2, 1.3 | `RegistreEntitesTest`, `SchemaEntitesTest` | prouvée : 1.2 et 1.3 (S1 à S3), `mvn clean test` du 2026-12-09 |
| ENT-02 | S1 à S3 | Contrats d'interface ; Gestion des erreurs | 1.11, 3.1, 5.1 | `EntitesResourceTest` ; `ClientTmdbTest` ; `SourceTmdbTest` | partielle : 1.11 et 3.1 prouvées (S1 à S3, connecteur TMDB contre réponses enregistrées), `mvn clean test` du 2026-12-09 ; l'IHM (5.1) reste à faire |
| ENT-03 | S1 à S4 | Traitements / DC-3 | 1.11, 2.3, 5.2 | `EntitesResourceTest` | partielle : 1.11 et 2.3 prouvées (S1 à S3 et S4 côté serveur), `mvn clean test` du 2026-12-09 ; l'IHM (5.2) reste à faire |
| ENT-04 | S1 à S3 | D2 / DC-2 | 4.2, 1.5 | `ValidateurUniversTest` ; `CatalogueUniversTest` ; `UniversEntitesTest` ; `VeilleAbonnementsPersonnelsTest` | prouvée : 1.5 et 4.2 (S1 à S3), `mvn clean test` du 2026-12-09 ; identifiants TMDB des fiches provisoires (question D-Q27) |
| ENT-05 | S1 à S3 | États / DC-4 | 3.2 | `CollecteSortiesTest` ; `EvenementsEntitesTest` | prouvée : 3.2 (S1 report conservé dans l'historique, S2 sorties numériques non restituées, S3 sorties en salle et séries), `mvn clean test` du 2026-12-09 |
| ENT-06 | S1 | Traitements | 3.3 | `CollecteSortiesTest` ; `ActualitesParThemeTest` | prouvée : 3.3 (S1), `mvn clean test` du 2026-12-09 |
| ENT-07 | S1 | Traitements | 3.4 | `EvenementsEntitesTest` ; `CollecteSortiesTest` ; `UniversEntitesTest` | prouvée : 3.4 (S1), `mvn clean test` du 2026-12-09 |
| ENT-08 | S1 à S3 | D3 | 1.6, 1.7 | `ValidateurMediasTest` ; `CollecteEntitesTest` | prouvée : 1.6 (S1) et 1.7 (S2, S3), `mvn clean test` du 2026-12-09 ; fiches d'essai seulement, aucune fiche réelle (tâche 4.1) |
| ENT-09 | S1 à S4 | D4 | 1.5, 1.8, 1.9 | `RattachementArticlesTest` ; `EntitesResourceTest` | partielle : S1 prouvée pour le dépliage (1.5) et pour le motif de la personne et le média suivi (1.8, `RattachementArticlesTest`), le motif d'univers attend 4.2 ; S2 (1.8), S3 et S4 (1.9) prouvées, `mvn clean test` du 2026-12-09 |
| ENT-10 | S1, S2 | Performance ; Sécurité | 1.10, 3.2, 5.3 | `CollecteSortiesTest` ; E2E | partielle : 1.10 et 3.2 prouvées (S1, une requête de détail pour deux abonnés, `CollecteSortiesTest.ent10S1DeuxAbonnesUneSeuleRequeteDeDetail`), `mvn clean test` du 2026-12-09 ; S2 (aucune image externe) côté serveur seulement, l'IHM (5.3) reste à faire |
| ENT-11 | S1, S2 | Sécurité et isolation | 1.10 | `EntitesResourceTest` | prouvée : S1 et S2 (seuil de 5 appliqué en base), `mvn clean test` du 2026-12-09 |
| ABO-11 | S1 à S3 | D1 / DC-3 | 1.4, 1.5 | `SubscriptionTest` ; `VeilleAbonnementsPersonnelsTest` ; `ElementsEntitesAbonnementsTest` | prouvée : 1.4 et 1.5 (S1 à S3), `mvn clean test` du 2026-12-09 |
| PRF-16 | S1 à S4 | Composants / DC-1 | 2.1, 2.2, 3.3, 3.5 | `ActualitesParThemeTest` étendu ; test de la vue « Actualités » | prouvée : S1 à S4, `mvn clean test` et vitest du 2026-12-09 ; sections Sorties et Disponibilités alimentées par la collecte (3.2, 3.3), bandes-annonces en liens (3.5) |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue, et après l'archivage de `suivre-des-sujets`.
- Après archivage, vérifier que la section Purpose de la spec principale `entites-suivies` contient le lien vers la fiche durable, puis exécuter node scripts/verifier-docs.mjs.
