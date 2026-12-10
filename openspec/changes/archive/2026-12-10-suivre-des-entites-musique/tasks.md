# Tâches : suivre des entités de la musique

Prérequis : section 1 des tâches du changement `suivre-des-entites-cinema` (socle des entités) et tâche 2.1 du même changement (manifeste du profil `culture`). Ensuite, ce changement avance en parallèle du cinéma (décision DE-1).

## 1. Connecteur MusicBrainz

- [x] 1.1 `ClientMusicBrainz` : file séquentielle unique, une requête par seconde, User-Agent (nom, version, contact de configuration — question Q-2), reprise sur 503 — couvre ENT-17 — vérification : `ClientMusicBrainzTest` passe
- [x] 1.2 Cache `cache_musicbrainz` par MBID et ressource, purge à 30 jours ; migration Flyway — couvre ENT-17 — vérification : `ClientMusicBrainzTest` passe
- [x] 1.3 Recherche d'artistes et de labels dans `RegistreEntites`, indice de désambiguïsation — couvre ENT-12 — vérification : `EntitesResourceTest` passe

## 2. Collecte et événements

- [x] 2.1 Colonnes `type_evenement`, `format`, `role` et unicité ; migration Flyway — couvre INV-5, INV-6 — vérification : migration appliquée par les tests d'intégration
- [x] 2.2 Détection des nouveaux groupes de parutions ; première collecte enregistrée sans restitution — couvre ENT-13 — vérification : `CollecteMusiqueTest` passe
- [x] 2.3 Éditions, formats et rééditions selon les options — couvre ENT-14 — vérification : `CollecteMusiqueTest` et `EvenementsEntitesTest` passent
- [x] 2.4 Participations et crédits avec rôle — couvre ENT-15 — vérification : `CollecteMusiqueTest` passe
- [x] 2.5 Parutions d'un label, sous-labels par relation datée seulement — couvre ENT-16 — vérification : `CollecteMusiqueTest` passe

## 3. Profil, presse et IHM

- [x] 3.1 Proposer au porteur du projet une liste de médias musicaux qui publient un flux RSS, vérifié un par un ; fiches des médias retenus (question Q-1) — vérification : liste validée, collecte sans erreur — preuve : décision du porteur du 2026-12-09 (Q-1) : les cinq médias proposés, activés si leurs conditions le permettent ; conditions lues le 2026-12-09 : Consequence compatible (https://consequence.net/copyright-information/ : copie permise avec un lien visible, sans modification ni usage commercial), Stereogum, The Quietus et BrooklynVegan introuvables, Mowno contraires (https://www.mowno.com/mentions-legales/) ; fiche `argos-server/src/main/resources/catalog/medias/consequence.json` (famille `musique`, règle de sélection : le flux mêle musique, cinéma, séries et bons plans) publiée ; flux https://consequence.net/feed/ lu le 2026-12-09 : HTTP 200 sans redirection, 41 ko, 15 éléments relus sans erreur par `LecteurFlux`, 7 retenus et 8 écartés par la règle, extraits de 300 caractères au plus ; articles d'un média musical suivi rangés sous « Musique » (F-Q60, `ActualitesMediasMusicauxTest`, vu en échec avant le code) ; `CatalogueMediasTest`, `ValidateurMediasTest`, `mvn clean test` ciblé du 2026-12-09 (145 tests) ; limite : la collecte planifiée n'a pas tourné contre le site réel
- [x] 3.2 Rubrique `parutions` du manifeste `culture` et restitution dans « Actualités », thème « Musique », avec mention MusicBrainz — couvre ENT-18 — vérification : `ActualitesParThemeTest` étendu et test de la vue passent
- [x] 3.3 Options propres aux artistes et labels dans le panneau d'options, dans les quatre mises en page — couvre ENT-14, ENT-15 — vérification : test unitaire IHM
- [x] 3.4 Mention MusicBrainz, section musique de la fiche entites-suivies.md (à créer), guide d'exploitation — vérification : `node scripts/verifier-docs.mjs` passe (exécuté : « aucune erreur », 180 fichiers ; diagrammes D-12 et D-13.7 modifiés validés par l'outil de validation Mermaid, `mmdc` absent ; arc42 §5, §8.5 (22 tâches), §8.7, D-12 B14, D-13 V44, fiche, questions F-Q47 à F-Q57 ; contact du `User-Agent` déjà dans `compose.yaml` et `docs/deploiement/synology-et-pc.md`)

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ENT-12 | S1 à S3 | Contrats d'interface / DC-5 | 1.3 | `EntitesResourceTest` ; `SourceMusicBrainzTest` | prouvée : 1.3 (S1 : deux « Nirvana » avec type, pays, années et mention ; S2 : suivi d'un label, abonnement `mb-label:<MBID>` et profil `culture` actif ; S3 : indice ; 400 pour une option hors type), `mvn clean test -Dtest=SourceMusicBrainzTest,EntitesResourceTest,OptionsSuiviTest,IdentifiantEntiteTest,SchemaEntitesTest` du 2026-12-09, réponses factices sans appel réseau |
| ENT-13 | S1, S2 | D5 / DC-6 | 2.2 | `CollecteMusiqueTest` | prouvée : 2.2 (S1 : nouvel album restitué après une première collecte sans restitution, dates partielles complétées ; S2 : édition seule non restituée par défaut), `mvn clean test -Dtest=CollecteMusiqueTest,DatesMusiqueTest` du 2026-12-09, réponses factices sans appel réseau ; après relecture : un parcours avance de la taille de page demandée, des crédits ou sous-labels illisibles ne bloquent plus les parutions (`CollecteMusiqueTest`, 23 tests) |
| ENT-14 | S1 | D5 / DC-6 | 2.3, 3.3 | `CollecteMusiqueTest` ; `EvenementsEntitesTest` | prouvée : 2.3 (S1 : format vinyle, rééditions, territoire et monde ; un nouveau groupe n'a pas de réédition), `mvn clean test -Dtest=CollecteMusiqueTest,EvenementsEntitesTest` du 2026-12-09 ; 3.3 (S1 : panneau d'options d'un artiste avec « Formats », rééditions et participations décochées par défaut, formats envoyés au suivi et repris à la réouverture), `tests/vues/entites.spec.ts` et `tests/entites.test.mjs`, `npm --prefix argos-ui test` du 2026-12-09 |
| ENT-15 | S1 | Traitements / DC-6 | 2.4, 3.3 | `CollecteMusiqueTest` | prouvée : 2.4 (S1 : crédit de production avec son rôle ; invité ; relation autre non suivie), `mvn clean test -Dtest=CollecteMusiqueTest` du 2026-12-09 ; 3.3 (S1 : « Participations et crédits » proposée et décochée par défaut), `tests/vues/entites.spec.ts`, `npm --prefix argos-ui test` du 2026-12-09 |
| ENT-16 | S1 | D6 | 2.5 | `CollecteMusiqueTest` | prouvée : 2.5 (S1 : sous-label hors période ou sans relation datée sans parution), `mvn clean test -Dtest=CollecteMusiqueTest` du 2026-12-09 |
| ENT-17 | S1, S2 | D7 / DC-6 | 1.1, 1.2, 2.2 | `ClientMusicBrainzTest` ; `CacheMusicBrainzTest` ; `SanteMusicBrainzTest` ; `CollecteMusiqueTest` | prouvée : 1.1 et 1.2 (S1 : 120 requêtes espacées d'une seconde au moins ; S2 : reprise sur 503 sans perte), `mvn test -Dtest=ClientMusicBrainzTest,CacheMusicBrainzTest,SanteMusicBrainzTest` du 2026-12-09 ; collecte (2.2) : une lecture par entité pour deux abonnés, 120 artistes lus une fois chacun, 503 passager puis durable puis reprise sans entité sautée, `mvn clean test -Dtest=CollecteMusiqueTest` ; réponses factices sans appel réseau ; après relecture : une résolution demandée par un utilisateur n'attend que le temps de la recherche et ne reprend pas sur 503 (`ClientMusicBrainzTest`, 28 tests, `mvn clean test` ciblé du 2026-12-09, 77 tests verts avec `MigrationV44Test`, `CollecteMusiqueTest`, `SourceMusicBrainzTest`) |
| ENT-18 | S1, S2 | Composants | 3.1, 3.2 | `ActualitesParThemeTest` étendu ; `ActualitesMediasMusicauxTest` ; test de la vue « Actualités » | prouvée : 3.2 (S1 : rubrique `parutions` du manifeste `culture`, thème « Musique » proposé au suivi d'un artiste, section « Parutions » avec la mention de MusicBrainz, dates partielles à leur précision, aucun élément dans « Ma veille »), `mvn clean test -Dtest=ManifesteCultureTest,ActualitesParThemeTest` du 2026-12-09 (6 et 29 tests) ; vue : `tests/vues/actualites.spec.ts`, `npm --prefix argos-ui test` du 2026-12-09 (406 tests `node --test`, 423 Vitest) ; 3.1 : média musical Consequence publié, articles d'un média musical suivi rangés sous « Musique » (F-Q60), `ActualitesMediasMusicauxTest` du 2026-12-09 |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue, et après l'archivage de `suivre-des-entites-cinema`.
