# Tâches : suivre des entités de la musique

Prérequis : section 1 des tâches du changement `suivre-des-entites-cinema` (socle des entités) et tâche 2.1 du même changement (manifeste du profil `culture`). Ensuite, ce changement avance en parallèle du cinéma (décision DE-1).

## 1. Connecteur MusicBrainz

- [x] 1.1 `ClientMusicBrainz` : file séquentielle unique, une requête par seconde, User-Agent (nom, version, contact de configuration — question Q-2), reprise sur 503 — couvre ENT-17 — vérification : `ClientMusicBrainzTest` passe
- [x] 1.2 Cache `cache_musicbrainz` par MBID et ressource, purge à 30 jours ; migration Flyway — couvre ENT-17 — vérification : `ClientMusicBrainzTest` passe
- [x] 1.3 Recherche d'artistes et de labels dans `RegistreEntites`, indice de désambiguïsation — couvre ENT-12 — vérification : `EntitesResourceTest` passe

## 2. Collecte et événements

- [ ] 2.1 Colonnes `type_evenement`, `format`, `role` et unicité ; migration Flyway — couvre INV-5, INV-6 — vérification : migration appliquée par les tests d'intégration
- [ ] 2.2 Détection des nouveaux groupes de parutions ; première collecte enregistrée sans restitution — couvre ENT-13 — vérification : `CollecteMusiqueTest` passe
- [ ] 2.3 Éditions, formats et rééditions selon les options — couvre ENT-14 — vérification : `CollecteMusiqueTest` et `EvenementsEntitesTest` passent
- [ ] 2.4 Participations et crédits avec rôle — couvre ENT-15 — vérification : `CollecteMusiqueTest` passe
- [ ] 2.5 Parutions d'un label, sous-labels par relation datée seulement — couvre ENT-16 — vérification : `CollecteMusiqueTest` passe

## 3. Profil, presse et IHM

- [ ] 3.1 Proposer au porteur du projet une liste de médias musicaux qui publient un flux RSS, vérifié un par un ; fiches des médias retenus (question Q-1) — vérification : liste validée, collecte sans erreur
- [ ] 3.2 Rubrique `parutions` du manifeste `culture` et restitution dans « Actualités », thème « Musique », avec mention MusicBrainz — couvre ENT-18 — vérification : `ActualitesParThemeTest` étendu et test de la vue passent
- [ ] 3.3 Options propres aux artistes et labels dans le panneau d'options, dans les quatre mises en page — couvre ENT-14, ENT-15 — vérification : test unitaire IHM
- [ ] 3.4 Mention MusicBrainz, section musique de la fiche entites-suivies.md (à créer), guide d'exploitation — vérification : `node scripts/verifier-docs.mjs` passe

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ENT-12 | S1 à S3 | Contrats d'interface / DC-5 | 1.3 | `EntitesResourceTest` ; `SourceMusicBrainzTest` | prouvée : 1.3 (S1 : deux « Nirvana » avec type, pays, années et mention ; S2 : suivi d'un label, abonnement `mb-label:<MBID>` et profil `culture` actif ; S3 : indice ; 400 pour une option hors type), `mvn clean test -Dtest=SourceMusicBrainzTest,EntitesResourceTest,OptionsSuiviTest,IdentifiantEntiteTest,SchemaEntitesTest` du 2026-12-09, réponses factices sans appel réseau |
| ENT-13 | S1, S2 | D5 / DC-6 | 2.2 | `CollecteMusiqueTest` | à écrire |
| ENT-14 | S1 | D5 / DC-6 | 2.3, 3.3 | `CollecteMusiqueTest` ; `EvenementsEntitesTest` | à écrire |
| ENT-15 | S1 | Traitements / DC-6 | 2.4, 3.3 | `CollecteMusiqueTest` | à écrire |
| ENT-16 | S1 | D6 | 2.5 | `CollecteMusiqueTest` | à écrire |
| ENT-17 | S1, S2 | D7 / DC-6 | 1.1, 1.2 | `ClientMusicBrainzTest` ; `CacheMusicBrainzTest` ; `SanteMusicBrainzTest` | prouvée : 1.1 et 1.2 (S1 : 120 requêtes espacées d'une seconde au moins ; S2 : reprise sur 503 sans perte), `mvn test -Dtest=ClientMusicBrainzTest,CacheMusicBrainzTest,SanteMusicBrainzTest` du 2026-12-09, réponses factices sans appel réseau |
| ENT-18 | S1 | Composants | 3.2 | `ActualitesParThemeTest` étendu ; test de la vue « Actualités » | à écrire |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue, et après l'archivage de `suivre-des-entites-cinema`.
