# Tâches : mutualiser les clients des sources externes

<!--
Sprint 1 de l'audit du 2026-12-14 : AUD-QUA-42 d'abord, puis AUD-QUA-43, AUD-SEC-44 (ENT-19) et AUD-PER-44 (ENT-20).
Constats : /docs/audit/2026-12-14/findings.md. Aucune migration Flyway, aucun ADR.
Configuration : une propriété nouvelle, argos.entites.musicbrainz.duree-max-passage=PT1H, sans variable ARGOS_*.
-->

## 1. Socle commun des sources externes (AUD-QUA-42) et débit sortant (AUD-QUA-43)

- [ ] 1.1 Écrire d'abord la règle d'architecture RS-3 (tranches `io.argos.ingestion.(*)..` sans dépendance mutuelle), à côté de `argos-server/src/test/java/io/argos/architecture/ClientsHttpCommunsTest.java`, prouvée contre une classe factice de `architecture/exemples` — couvre AUD-QUA-43, design.md RS-3, D2 — vérification : la règle échoue sur le code actuel en citant `ClientMarcheTravail` → `ingestion.tmdb.LimiteurDebit`, et sur la classe factice
- [ ] 1.2 Créer `DebitSortant` à la racine d'`io.argos.ingestion` en déplaçant `ingestion/tmdb/LimiteurDebit.java` à comportement constant ; `ClientTmdb` et `ClientMarcheTravail` l'emploient ; test unitaire de `DebitSortant` avec une horloge réglable (jetons rendus, refus sans sommeil) — couvre AUD-QUA-43, design.md D2 — vérification : la règle de 1.1 passe ; `ClientTmdbTest` et `ClientMarcheTravailTest` passent sans modification d'assertion (motif `DEBIT_LOCAL` compris) ; `grep -rn "LimiteurDebit" argos-server/src/main/java/io/argos/ingestion` vide
- [ ] 1.3 Écrire les tests puis créer `EtatSource`, `ErreurSource`, `MotifSource` et `NatureEchec` (noms indicatifs, design.md DC-1) et le suivi de l'état autour d'un appel (RS-2) ; faire hériter `EtatTmdb`, `EtatMusicBrainz`, `EtatMarcheTravail`, `ErreurTmdb`, `ErreurMusicBrainz`, `ErreurMarcheTravail` ; chaque énumération de motifs garde ses noms et déclare leur nature — couvre AUD-QUA-42, design.md D1, RS-1, RS-2 — vérification : test du suivi de l'état (un motif par nature) passe ; `ClientTmdbTest`, `ClientMusicBrainzTest`, `ClientMarcheTravailTest`, `CollecteSortiesTest`, `CollecteMusiqueTest` passent sans modification d'assertion
- [ ] 1.4 Écrire les tests puis créer `SanteSource` ; `SanteTmdb`, `SanteMusicBrainz` (avec `reponses-limitees`) et `SanteMarcheTravail` l'appellent — couvre AUD-QUA-42, RS-1 — vérification : `SanteTmdbTest`, `SanteMusicBrainzTest`, `SanteMarcheTravailTest` passent sans modification d'assertion
- [ ] 1.5 Écrire les tests (serveur simulé : 200 borné, 404, réponse trop volumineuse, délai, panne, interruption) puis créer `AppelBorne` ; les trois clients l'emploient et gardent leur classement des statuts, leur authentification, leur file ou leur débit et leur décodage — couvre AUD-QUA-42, design.md D1 — vérification : tests d'`AppelBorne` passent ; tests des trois clients et `CollecteIndicateursTest` passent sans modification d'assertion ; `ClientsHttpCommunsTest` passe ; `MethodesAtteintesEnProductionTest` passe
- [ ] 1.6 Mesurer la duplication restante entre les trois paquets de source (même méthode de lignes normalisées que le constat) et la consigner sous « Preuves » — couvre AUD-QUA-42 — vérification : état, erreur et contrôle d'exploitation ne portent plus que le nom de la source et ses motifs ; mesure consignée

## 2. Adresses des sources en https (AUD-SEC-44, ENT-19)

- [ ] 2.1 Écrire d'abord les tests ENT-19-S1 à S5 sur les constructeurs de `ClientTmdb` (ou d'un `ParametresTmdb` extrait, design.md D3) et de `ParametresMusicBrainz` : http distant, `localhost.exemple.test`, autre schéma, adresse sans hôte refusés avec un message qui nomme la propriété sans l'adresse ; `localhost`, `127.0.0.1`, `[::1]` et les adresses livrées admis, clé ou contact présents ou non — couvre ENT-19-S1 à ENT-19-S5 — vérification : les tests de refus échouent avant 2.2 (aucun contrôle de schéma)
- [ ] 2.2 Créer `AdresseSource` à la racine d'`io.argos.ingestion` en y déplaçant la règle de `ParametresMarcheTravail.adresseConfiguree` ; l'appeler pour `argos.entites.tmdb.url`, `argos.entites.musicbrainz.url`, `argos.emploi.francetravail.url` et `argos.emploi.francetravail.url-jeton` — couvre ENT-19, design.md D3, RS-4 — vérification : tests de 2.1 et `ParametresMarcheTravailTest` passent, ce dernier sans modification d'assertion
- [ ] 2.3 Poser `@Startup` sur les trois paramétrages de source (`ClientTmdb` ou `ParametresTmdb`, `ParametresMusicBrainz`, `ParametresMarcheTravail`) et écrire le test qui le vérifie [DÉCISION — porteur du projet, 2026-12-15] — couvre ENT-19 (démarrage refusé), design.md D3 — vérification : le test échoue avant l'annotation et passe après ; la suite Quarkus démarre avec les adresses du serveur simulé (`http://localhost`)

## 3. Configuration

- [ ] 3.1 Ajouter `argos.entites.musicbrainz.duree-max-passage=PT1H` à `argos-server/src/main/resources/application.properties`, avec son commentaire, près de `argos.entites.musicbrainz.cadence` [DÉCISION — porteur du projet, 2026-12-15]. Aucune variable `ARGOS_*` n'est prévue : ni `compose.yaml`, ni `.env.example`, ni le guide `docs/deploiement/synology-et-pc.md` ne changent, comme pour `argos.veille-web.duree-max-passage` — couvre ENT-20 — vérification : `node scripts/verifier-configuration.mjs` sans erreur

## 4. Durée maximale d'un passage MusicBrainz (AUD-PER-44, ENT-20)

- [ ] 4.1 Écrire d'abord les tests ENT-20-S1 à S4 dans `CollecteMusiqueTest` (`HorlogeReglable` avancée pendant la collecte simulée d'une entité ; requêtes reçues par le serveur simulé ; rapport du passage) — couvre ENT-20-S1 à ENT-20-S4 — vérification : S1 et S3 échouent avant 4.2 (le passage continue après l'échéance)
- [ ] 4.2 Ajouter l'échéance facultative à `PassageCollecte.parcourir` (contrôle avant chaque entité, motif `DUREE_MAX_PASSAGE`, décompte des entités non commencées) ; `CollecteMusique` lit la propriété de 3.1 et fixe l'échéance au début du passage ; `CollecteSorties` n'en passe pas — couvre ENT-20, design.md D4, RS-5 — vérification : tests de 4.1 passent ; `CollecteSortiesTest` et `CollecteMusiqueTest` passent sans modification des assertions existantes
- [ ] 4.3 Enregistrer la jauge du retard de collecte (nom indicatif `argos_musicbrainz_collecte_restantes`, sans étiquette), relevée à la fin de chaque passage effectif, qui compte les artistes et les labels suivis que le dernier passage n'a pas commencés, 0 quand le passage va au bout [DÉCISION — porteur du projet, 2026-12-15, Q-1] ; tests de sa valeur dans ENT-20-S1, S2 et S4 et après un arrêt sur limite de débit — couvre ENT-20, design.md RS-6 — vérification : tests passent ; la jauge figure dans `/q/metrics` (test de la page des métriques ou lecture du registre)

## 5. Documentation durable

- [ ] 5.1 Fiche `/docs/specifications/entites-suivies.md` : en-tête (changement `mutualiser-clients-sources-externes`, ENT-19 et ENT-20, RI-10), section « Musique » (échéance d'une heure, reprise, jauge), « Qualités mesurables », question E-Q43 (partie https traitée par ENT-19, le reste ouvert), traçabilité ; registre `/docs/specifications/README.md` (ENT-01 à ENT-20, changement cité) — couvre ENT-19, ENT-20 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 5.2 arc42 `/docs/architecture/arc42/05-vue-blocs.md` §5.4.5 et §5.4.6 (classes du socle d'`ingestion`, `DebitSortant`, règle RS-3) ; `/docs/architecture/arc42/08-concepts-transverses.md` : §8.5 ligne `entites-collecte-musique` (échéance d'une heure, `argos.entites.musicbrainz.duree-max-passage`), §8.6 table des métriques (jauge nouvelle, `argos_musicbrainz_limitations_total`, `argos_musicbrainz_file`), paragraphe « Appels sortants » (socle, https des adresses de source) — couvre AUD-QUA-42, AUD-QUA-43, ENT-19, ENT-20 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 5.3 Diagramme `/docs/architecture/diagrams/d-12-frontieres-confiance.md`, lignes B13 et B14 : adresse en https, http vers la machine locale seulement, démarrage refusé sinon ; inventaire `/docs/architecture/diagrams/README.md` inchangé (aucun diagramme ajouté) — couvre ENT-19 — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 5.4 Fiche `/docs/specifications/profil-emploi.md` : une adresse France Travail invalide arrête le démarrage (design.md D3), sans réécrire EMP-04 ni modifier `openspec/changes/barometres-emploi/` ; note de version : adresses de source en http distant refusées au démarrage — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 5.5 Javadoc des classes touchées (`ClientTmdb`, `ClientMusicBrainz`, `ClientMarcheTravail`, `CollecteMusique`, `PassageCollecte`) et `package-info.java` d'`io.argos.ingestion` (socle commun) mis à jour — vérification : relecture ; `ConcordancePackageInfoTest` passe

## 6. Coordination avec `barometres-emploi`

- [ ] 6.1 Avant 1.2 : vérifier qu'aucune modification de `argos-server/src/main/java/io/argos/ingestion/francetravail/` n'est fusionnée ou en cours pour la tâche 1.1 de `barometres-emploi` ; sinon rebaser sur elle et reprendre ses ajouts dans le socle — vérification : mention sous « Preuves » (`git log` du paquet, branches actives)
- [ ] 6.2 Signaler au coordinateur, pour la fiche `profil-emploi` et le suivi de `barometres-emploi`, que le client France Travail repose sur le socle et que toute suite de sa tâche 1.1 part de ce socle — vérification : mention sous « Preuves »

## 7. Vérifications d'intégration

- [ ] 7.1 Valider le changement — vérification : `openspec validate mutualiser-clients-sources-externes --strict` réussit
- [ ] 7.2 CI locale du serveur : `mvn -B -f argos-server/pom.xml clean verify` (PMD, seuils JaCoCo, ArchUnit) et `archgate check` — vérification : tout est vert ; sinon dire ce qui n'a pas été exécuté (JDK 17 de la CI)
- [ ] 7.3 Contrôles de documentation et de configuration : `node scripts/verifier-docs.mjs`, `node scripts/verifier-configuration.mjs`, `node scripts/verifier-nommage.mjs` — vérification : sans erreur

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ENT-19 | ENT-19-S1 | D3 ; RS-4 ; DC-1 | 2.1, 2.2, 2.3 | test du constructeur de `ClientTmdb` ou `ParametresTmdb` (à écrire), test `@Startup` (à écrire) | à écrire |
| ENT-19 | ENT-19-S2 | D3 ; RS-4 | 2.1, 2.2, 2.3 | test du constructeur de `ParametresMusicBrainz` (à écrire) | à écrire |
| ENT-19 | ENT-19-S3 | D3 | 2.1, 2.2 | tests des deux constructeurs (à écrire) | à écrire |
| ENT-19 | ENT-19-S4 | D3 | 2.1, 2.2 | tests des deux constructeurs (à écrire) ; suite Quarkus sur `http://localhost` | à écrire |
| ENT-19 | ENT-19-S5 | D3 | 2.1, 3.1 | tests des deux constructeurs avec les valeurs de `application.properties` (à écrire) | à écrire |
| ENT-20 | ENT-20-S1 | D4 ; RS-5, RS-6 ; DC-3 | 3.1, 4.1, 4.2, 4.3 | `entites/CollecteMusiqueTest` (cas à écrire) | à écrire |
| ENT-20 | ENT-20-S2 | D4 ; RS-6 ; DC-3 | 4.1, 4.2, 4.3 | `entites/CollecteMusiqueTest` (cas à écrire) | à écrire |
| ENT-20 | ENT-20-S3 | D4 ; RS-5 ; DC-3 | 4.1, 4.2 | `entites/CollecteMusiqueTest` (cas à écrire) | à écrire |
| ENT-20 | ENT-20-S4 | D4 ; RS-6 | 4.1, 4.2, 4.3 | `entites/CollecteMusiqueTest` (cas à écrire) | à écrire |

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-QUA-42 | aucune (refonte sans changement de comportement) | D1 ; RS-1, RS-2 ; DC-1 | 1.3, 1.4, 1.5, 1.6, 5.2, 5.5 | tests existants des trois sources sans modification d'assertion ; tests du socle (à écrire) ; mesure de duplication | à écrire |
| AUD-QUA-43 | aucune | D2 ; RS-3 ; DC-2 | 1.1, 1.2, 5.2 | règle ArchUnit RS-3 et classe factice (à écrire) ; test de `DebitSortant` (à écrire) | à écrire |
| AUD-SEC-44 | ENT-19 | D3 | 2.1 à 2.3, 5.3 | voir ENT-19 | à écrire |
| AUD-PER-44 | ENT-20 | D4 | 3.1, 4.1 à 4.3, 5.1, 5.2 | voir ENT-20 | à écrire |

## Preuves

Aucune à ce jour.

## Workflow follow-up

- Basculer dans la fiche `entites-suivies` les statuts [PROPOSITION] d'ENT-19 et ENT-20 en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Mettre à jour le statut d'AUD-QUA-42, AUD-QUA-43, AUD-SEC-44 et AUD-PER-44 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive mutualiser-clients-sources-externes`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/mutualiser-clients-sources-externes/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
