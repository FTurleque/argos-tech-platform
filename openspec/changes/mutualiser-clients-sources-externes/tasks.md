# Tâches : mutualiser les clients des sources externes

<!--
Sprint 1 de l'audit du 2026-12-14 : AUD-QUA-42 d'abord, puis AUD-QUA-43, AUD-SEC-44 (ENT-19) et AUD-PER-44 (ENT-20).
Constats : /docs/audit/2026-12-14/findings.md. Aucune migration Flyway, aucun ADR.
Configuration : une propriété nouvelle, argos.entites.musicbrainz.duree-max-passage=PT1H, sans variable ARGOS_*.
-->

## 1. Socle commun des sources externes (AUD-QUA-42) et débit sortant (AUD-QUA-43)

- [x] 1.1 Écrire d'abord la règle d'architecture RS-3 (tranches `io.argos.ingestion.(*)..` sans dépendance mutuelle), à côté de `argos-server/src/test/java/io/argos/architecture/ClientsHttpCommunsTest.java`, prouvée contre une classe factice de `architecture/exemples` — couvre AUD-QUA-43, design.md RS-3, D2 — vérification : la règle échoue sur le code actuel en citant `ClientMarcheTravail` → `ingestion.tmdb.LimiteurDebit`, et sur la classe factice
- [x] 1.2 Créer `DebitSortant` à la racine d'`io.argos.ingestion` en déplaçant `ingestion/tmdb/LimiteurDebit.java` à comportement constant ; `ClientTmdb` et `ClientMarcheTravail` l'emploient ; test unitaire de `DebitSortant` avec une horloge réglable (jetons rendus, refus sans sommeil) — couvre AUD-QUA-43, design.md D2 — vérification : la règle de 1.1 passe ; `ClientTmdbTest` et `ClientMarcheTravailTest` passent sans modification d'assertion (motif `DEBIT_LOCAL` compris) ; `grep -rn "LimiteurDebit" argos-server/src/main/java/io/argos/ingestion` vide
- [x] 1.3 Écrire les tests puis créer `EtatSource`, `ErreurSource`, `MotifSource` et `NatureEchec` (noms indicatifs, design.md DC-1) et le suivi de l'état autour d'un appel (RS-2) ; faire hériter `EtatTmdb`, `EtatMusicBrainz`, `EtatMarcheTravail`, `ErreurTmdb`, `ErreurMusicBrainz`, `ErreurMarcheTravail` ; chaque énumération de motifs garde ses noms et déclare leur nature — couvre AUD-QUA-42, design.md D1, RS-1, RS-2 — vérification : test du suivi de l'état (un motif par nature) passe ; `ClientTmdbTest`, `ClientMusicBrainzTest`, `ClientMarcheTravailTest`, `CollecteSortiesTest`, `CollecteMusiqueTest` passent sans modification d'assertion
- [x] 1.4 Écrire les tests puis créer `SanteSource` ; `SanteTmdb`, `SanteMusicBrainz` (avec `reponses-limitees`) et `SanteMarcheTravail` l'appellent — couvre AUD-QUA-42, RS-1 — vérification : `SanteTmdbTest`, `SanteMusicBrainzTest`, `SanteMarcheTravailTest` passent sans modification d'assertion
- [x] 1.5 Écrire les tests (serveur simulé : 200 borné, 404, réponse trop volumineuse, délai, panne, interruption) puis créer `AppelBorne` ; les trois clients l'emploient et gardent leur classement des statuts, leur authentification, leur file ou leur débit et leur décodage — couvre AUD-QUA-42, design.md D1 — vérification : tests d'`AppelBorne` passent ; tests des trois clients et `CollecteIndicateursTest` passent sans modification d'assertion ; `ClientsHttpCommunsTest` passe ; `MethodesAtteintesEnProductionTest` passe
- [x] 1.6 Mesurer la duplication restante entre les trois paquets de source (même méthode de lignes normalisées que le constat) et la consigner sous « Preuves » — couvre AUD-QUA-42 — vérification : état, erreur et contrôle d'exploitation ne portent plus que le nom de la source et ses motifs ; mesure consignée

## 2. Adresses des sources en https (AUD-SEC-44, ENT-19)

- [x] 2.1 Écrire d'abord les tests ENT-19-S1 à S5 sur les constructeurs de `ClientTmdb` (ou d'un `ParametresTmdb` extrait, design.md D3) et de `ParametresMusicBrainz` : http distant, `localhost.exemple.test`, autre schéma, adresse sans hôte refusés avec un message qui nomme la propriété sans l'adresse ; `localhost`, `127.0.0.1`, `[::1]` et les adresses livrées admis, clé ou contact présents ou non — couvre ENT-19-S1 à ENT-19-S5 — vérification : les tests de refus échouent avant 2.2 (aucun contrôle de schéma)
- [x] 2.2 Créer `AdresseSource` à la racine d'`io.argos.ingestion` en y déplaçant la règle de `ParametresMarcheTravail.adresseConfiguree` ; l'appeler pour `argos.entites.tmdb.url`, `argos.entites.musicbrainz.url`, `argos.emploi.francetravail.url` et `argos.emploi.francetravail.url-jeton` — couvre ENT-19, design.md D3, RS-4 — vérification : tests de 2.1 et `ParametresMarcheTravailTest` passent, ce dernier sans modification d'assertion
- [x] 2.3 Poser `@Startup` sur les trois paramétrages de source (`ClientTmdb` ou `ParametresTmdb`, `ParametresMusicBrainz`, `ParametresMarcheTravail`) et écrire le test qui le vérifie [DÉCISION — porteur du projet, 2026-12-15] — couvre ENT-19 (démarrage refusé), design.md D3 — vérification : le test échoue avant l'annotation et passe après ; la suite Quarkus démarre avec les adresses du serveur simulé (`http://localhost`)

## 3. Configuration

- [x] 3.1 Ajouter `argos.entites.musicbrainz.duree-max-passage=PT1H` à `argos-server/src/main/resources/application.properties`, avec son commentaire, près de `argos.entites.musicbrainz.cadence` [DÉCISION — porteur du projet, 2026-12-15]. Aucune variable `ARGOS_*` n'est prévue : ni `compose.yaml`, ni `.env.example`, ni le guide `docs/deploiement/synology-et-pc.md` ne changent, comme pour `argos.veille-web.duree-max-passage` — couvre ENT-20 — vérification : `node scripts/verifier-configuration.mjs` sans erreur

## 4. Durée maximale d'un passage MusicBrainz (AUD-PER-44, ENT-20)

- [x] 4.1 Écrire d'abord les tests ENT-20-S1 à S4 dans `CollecteMusiqueTest` (`HorlogeReglable` avancée pendant la collecte simulée d'une entité ; requêtes reçues par le serveur simulé ; rapport du passage) — couvre ENT-20-S1 à ENT-20-S4 — vérification : S1 et S3 échouent avant 4.2 (le passage continue après l'échéance)
- [x] 4.2 Ajouter l'échéance facultative à `PassageCollecte.parcourir` (contrôle avant chaque entité, motif `DUREE_MAX_PASSAGE`, décompte des entités non commencées) ; `CollecteMusique` lit la propriété de 3.1 et fixe l'échéance au début du passage ; `CollecteSorties` n'en passe pas — couvre ENT-20, design.md D4, RS-5 — vérification : tests de 4.1 passent ; `CollecteSortiesTest` et `CollecteMusiqueTest` passent sans modification des assertions existantes
- [x] 4.3 Enregistrer la jauge du retard de collecte (nom indicatif `argos_musicbrainz_collecte_restantes`, sans étiquette), relevée à la fin de chaque passage effectif, qui compte les artistes et les labels suivis que le dernier passage n'a pas commencés, 0 quand le passage va au bout [DÉCISION — porteur du projet, 2026-12-15, Q-1] ; tests de sa valeur dans ENT-20-S1, S2 et S4 et après un arrêt sur limite de débit — couvre ENT-20, design.md RS-6 — vérification : tests passent ; la jauge figure dans `/q/metrics` (test de la page des métriques ou lecture du registre)

## 5. Documentation durable

- [x] 5.1 Fiche `/docs/specifications/entites-suivies.md` : en-tête (changement `mutualiser-clients-sources-externes`, ENT-19 et ENT-20, RI-10), section « Musique » (échéance d'une heure, reprise, jauge), « Qualités mesurables », question E-Q43 (partie https traitée par ENT-19, le reste ouvert), traçabilité ; registre `/docs/specifications/README.md` (ENT-01 à ENT-20, changement cité) — couvre ENT-19, ENT-20 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 5.2 arc42 `/docs/architecture/arc42/05-vue-blocs.md` §5.4.5 et §5.4.6 (classes du socle d'`ingestion`, `DebitSortant`, règle RS-3) ; `/docs/architecture/arc42/08-concepts-transverses.md` : §8.5 ligne `entites-collecte-musique` (échéance d'une heure, `argos.entites.musicbrainz.duree-max-passage`), §8.6 table des métriques (jauge nouvelle, `argos_musicbrainz_limitations_total`, `argos_musicbrainz_file`), paragraphe « Appels sortants » (socle, https des adresses de source) — couvre AUD-QUA-42, AUD-QUA-43, ENT-19, ENT-20 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 5.3 Diagramme `/docs/architecture/diagrams/d-12-frontieres-confiance.md`, lignes B13 et B14 : adresse en https, http vers la machine locale seulement, démarrage refusé sinon ; inventaire `/docs/architecture/diagrams/README.md` inchangé (aucun diagramme ajouté) — couvre ENT-19 — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 5.4 Fiche `/docs/specifications/profil-emploi.md` : une adresse France Travail invalide arrête le démarrage (design.md D3), sans réécrire EMP-04 ni modifier `openspec/changes/barometres-emploi/` ; note de version : adresses de source en http distant refusées au démarrage — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 5.5 Javadoc des classes touchées (`ClientTmdb`, `ClientMusicBrainz`, `ClientMarcheTravail`, `CollecteMusique`, `PassageCollecte`) et `package-info.java` d'`io.argos.ingestion` (socle commun) mis à jour — vérification : relecture ; `ConcordancePackageInfoTest` passe

## 6. Coordination avec `barometres-emploi`

- [x] 6.1 Avant 1.2 : vérifier qu'aucune modification de `argos-server/src/main/java/io/argos/ingestion/francetravail/` n'est fusionnée ou en cours pour la tâche 1.1 de `barometres-emploi` ; sinon rebaser sur elle et reprendre ses ajouts dans le socle — vérification : mention sous « Preuves » (`git log` du paquet, branches actives)
- [x] 6.2 Signaler au coordinateur, pour la fiche `profil-emploi` et le suivi de `barometres-emploi`, que le client France Travail repose sur le socle et que toute suite de sa tâche 1.1 part de ce socle — vérification : mention sous « Preuves »

## 7. Vérifications d'intégration

- [x] 7.1 Valider le changement — vérification : `openspec validate mutualiser-clients-sources-externes --strict` réussit
- [x] 7.2 CI locale du serveur : `mvn -B -f argos-server/pom.xml clean verify` (PMD, seuils JaCoCo, ArchUnit) et `archgate check` — vérification : tout est vert ; sinon dire ce qui n'a pas été exécuté (JDK 17 de la CI)
- [x] 7.3 Contrôles de documentation et de configuration : `node scripts/verifier-docs.mjs`, `node scripts/verifier-configuration.mjs`, `node scripts/verifier-nommage.mjs` — vérification : sans erreur

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ENT-19 | ENT-19-S1 | D3 ; RS-4 ; DC-1 | 2.1, 2.2, 2.3 | `ingestion/tmdb/AdresseTmdbTest.ent19S1UneAdresseHttpDistanteEstRefusee`, `ingestion/AdressesControleesAuDemarrageTest` | passe |
| ENT-19 | ENT-19-S2 | D3 ; RS-4 | 2.1, 2.2, 2.3 | `ingestion/musicbrainz/ParametresMusicBrainzTest.ent19S2UneAdresseHttpDistanteEstRefusee`, `ingestion/AdressesControleesAuDemarrageTest` | passe |
| ENT-19 | ENT-19-S3 | D3 | 2.1, 2.2 | `AdresseTmdbTest` et `ParametresMusicBrainzTest` (`ent19S3UneAdresseSansSchemaWebOuSansHoteEstRefusee`), `ingestion/AdresseSourceTest` | passe |
| ENT-19 | ENT-19-S4 | D3 | 2.1, 2.2 | `AdresseTmdbTest` et `ParametresMusicBrainzTest` (`ent19S4S5LaMachineLocaleEtLAdresseLivreeSontAdmises`) ; suite Quarkus sur `http://localhost` (`SourceTmdbTest`, `SourceMusicBrainzTest`) | passe |
| ENT-19 | ENT-19-S5 | D3 | 2.1, 3.1 | `AdresseTmdbTest` et `ParametresMusicBrainzTest` (`ent19S4S5LaMachineLocaleEtLAdresseLivreeSontAdmises`, adresses livrées, clé ou contact présents ou non) | passe |
| ENT-20 | ENT-20-S1 | D4 ; RS-5, RS-6 ; DC-3 | 3.1, 4.1, 4.2, 4.3 | `entites/CollecteMusiqueTest.ent20S1S2UnPassageArreteALEcheanceEstReprisAuPassageSuivant` | passe |
| ENT-20 | ENT-20-S2 | D4 ; RS-6 ; DC-3 | 4.1, 4.2, 4.3 | `entites/CollecteMusiqueTest.ent20S1S2UnPassageArreteALEcheanceEstReprisAuPassageSuivant` | passe |
| ENT-20 | ENT-20-S3 | D4 ; RS-5 ; DC-3 | 4.1, 4.2 | `entites/CollecteMusiqueTest.ent20S3UneEntiteCommenceeAvantLEcheanceVaAuBout` | passe |
| ENT-20 | ENT-20-S4 | D4 ; RS-6 | 4.1, 4.2, 4.3 | `entites/CollecteMusiqueTest.ent20S4UnPassageSansEcheanceAtteinteVaAuBout`, `laJaugeCompteLesEntitesNonCommenceesApresUneLimiteDeDebit` | passe |

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-QUA-42 | aucune (refonte sans changement de comportement) | D1 ; RS-1, RS-2 ; DC-1 | 1.3, 1.4, 1.5, 1.6, 5.2, 5.5 | tests existants des trois sources sans modification d'assertion ; `ingestion/EtatSourceTest`, `SanteSourceTest`, `AppelBorneTest` ; mesure de duplication (« Preuves ») | passe |
| AUD-QUA-43 | aucune | D2 ; RS-3 ; DC-2 | 1.1, 1.2, 5.2 | `architecture/PaquetsDeSourceIndependantsTest` (code de production et classe factice de `architecture/exemples/sources`) ; `ingestion/DebitSortantTest` | passe |
| AUD-SEC-44 | ENT-19 | D3 | 2.1 à 2.3, 5.3 | voir ENT-19 | passe |
| AUD-PER-44 | ENT-20 | D4 | 3.1, 4.1 à 4.3, 5.1, 5.2 | voir ENT-20 | passe |

## Preuves

Commits de la branche `claude/mutualiser-sources-externes-dee0a4` : `c616d6e0` (groupe 1), `d82331fe` (groupe 2), `6ea0c89b` (groupes 3 et 4), puis la documentation (groupe 5).

- 1.1 — `PaquetsDeSourceIndependantsTest`, lancé avant `DebitSortant`, échoue en citant les seules dépendances `ingestion.francetravail.ClientMarcheTravail` → `ingestion.tmdb.LimiteurDebit` (champ, constructeur, appel de `reserverAppel`) ; le cas de la classe factice (`architecture/exemples/sources/emprunteuse` → `preteuse`) échoue comme attendu. Après 1.2, la règle passe sur le code de production.
- 1.2 à 1.5 — `ClientTmdbTest` (29), `SanteTmdbTest` (3), `ClientMusicBrainzTest` (28), `SanteMusicBrainzTest` (3), `CacheMusicBrainzTest` (2), `ClientMarcheTravailTest` (22), `SanteMarcheTravailTest` (3), `ParametresMarcheTravailTest` (6), `ClientsHttpCommunsTest` (2), `MethodesAtteintesEnProductionTest` (2) passent sans modification de test ; tests du socle : `EtatSourceTest` (6, un motif par nature), `SanteSourceTest` (3), `AppelBorneTest` (9), `DebitSortantTest` (3). `grep -rn "LimiteurDebit" argos-server/src/main/java/io/argos/ingestion` est vide.
- 1.6 — Lignes de chaque fichier présentes dans les deux autres paquets de source (lignes normalisées : commentaires et imports retirés, noms de source et de motif remplacés), `origin/main` puis branche :

  | Fichiers | `origin/main` (TMDB ; MusicBrainz ; France Travail) | Branche |
  |---|---|---|
  | `Etat*` | 23/23 ; 25/30 ; 23/23 | 6/6 ; 8/13 ; 6/6 |
  | `Erreur*` | 28/31 ×3 | 32/35 ×3 |
  | `Sante*` | 20/22 ; 20/23 ; 20/22 | 11/13 ; 11/14 ; 11/13 |
  | `Client*` | 59/144 ; 103/284 ; 70/166 | 38/113 ; 77/256 ; 47/140 |

  Les lignes communes restantes d'`Etat*` et `Sante*` sont la déclaration de la classe, son constructeur et ses injections : la logique est dans le socle. Celles d'`Erreur*` sont imposées par Java : une énumération n'hérite pas (noms des motifs et leur nature), une exception n'est pas générique (deux constructeurs et l'accesseur typé `motif()`). L'état, l'erreur et le contrôle d'exploitation de chaque source ne portent plus que le nom de la source et ses motifs. Chaque client tient sa traduction des défaillances d'appel en une déclaration (`AppelBorne.traduction`, vers les motifs communs de même nom, contrôlés au chargement de la classe : `AppelBorneTest`).
- 2.1 à 2.3 — Avant `AdresseSource`, les tests de refus ENT-19-S1, S2 et S3 échouent, les tests d'admission passent ; `AdressesControleesAuDemarrageTest` échoue avant `@Startup` et passe après. Lot de 113 tests (dont `SourceMusicBrainzTest` 9 et `SourceTmdbTest` 5, suite Quarkus sur `http://localhost`) : succès ; `ParametresMarcheTravailTest` sans modification.
- 3.1 et 4.1 à 4.3 — Avec le rapport et la jauge mais sans échéance, ENT-20-S1 (1 attendu, 3 obtenu) et ENT-20-S3 (motif `DUREE_MAX_PASSAGE` attendu, `null` obtenu) échouent, S4 et le cas de limite de débit passent ; après l'échéance : `CollecteMusiqueTest` (27), `CollecteSortiesTest` (21), `CollecteParPassageTest` (3) passent, tests existants sans modification. La jauge est lue dans le registre Micrometer injecté (`argos.musicbrainz.collecte.restantes`, publiée `argos_musicbrainz_collecte_restantes`).
- 5.1 à 5.5 — `node scripts/verifier-docs.mjs` : aucune erreur. La note de version d'ENT-19 est un point d'attention de la section « Mettre à jour » de `/docs/deploiement/synology-et-pc.md` ; `argos.entites.musicbrainz.duree-max-passage` n'y figure pas (3.1).
- 6.1 — `git log origin/main -- argos-server/src/main/java/io/argos/ingestion/francetravail/` : dernier commit `32ea2608`, antérieur au changement ; aucune branche distante active (`claude/env-example-complement`, `renovate/*`) ne touche `ingestion/`, `CollecteMusique` ni `PassageCollecte`. Aucun rebasage nécessaire.
- 6.2 — Coordinateur prévenu le 2026-12-15 (message de la session) : le client France Travail repose sur le socle d'`io.argos.ingestion` (`AppelBorne`, `EtatSource`, `SanteSource`, `AdresseSource`, `DebitSortant`) et toute suite de la tâche 1.1 de `barometres-emploi` part de ce socle.

- 7.1 à 7.3 — `openspec validate mutualiser-clients-sources-externes --strict` et `openspec validate --all --strict` (32 éléments) réussissent ; `mvn -B -f argos-server/pom.xml clean verify` sur le poste (JDK 21, Docker) : 2 922 tests et 4 tests d'intégration, PMD et seuils JaCoCo verts, `node scripts/verifier-couverture-modules.mjs` sans erreur ; `archgate check` réussi ; `node scripts/verifier-docs.mjs`, `node scripts/verifier-configuration.mjs`, `node scripts/verifier-nommage.mjs` sans erreur. Non exécuté sur le poste : profil `integration-continue` (JDK 17 de la CI), parcours E2E sur l'image.

Relectures (`relecteur-serveur`, `relecteur-non-regression`, `relecteur-securite`, revue des ADR, superviseur), toutes « rien de bloquant » ; suites données dans la branche :

- Traduction des défaillances d'appel commune aux trois sources (`AppelBorne.traduction`) ; lecture JSON du cache MusicBrainz par `AppelBorne.json`.
- `EtatSource.suivre` relance l'erreur d'une autre source sans changer l'état (`EtatSourceTest.lErreurDUneAutreSourceEstRelanceeTelleQuelleSansChangerLEtat`, en échec sur une `ClassCastException` avant la correction).
- `AdresseSourceTest` couvre userinfo, fragment, requête, `LOCALHOST` et IPv6 développé, et vérifie qu'un refus ne rattache ni l'adresse ni l'erreur d'analyse.
- Javadoc des trois clients : le délai d'un appel court jusqu'aux en-têtes, la taille du corps est bornée.
- Guide de mise à jour, D3 et fiche `profil-emploi` : un contact MusicBrainz ou une liste de ressources France Travail invalides arrêtent eux aussi le démarrage ; D-12 cite les tests d'ENT-19 ; §8.6 précise quand la jauge est publiée.

Constats laissés en suite, hors de ce changement :

- La lecture d'un corps de réponse n'a pas de limite de durée, seulement de taille (comportement antérieur, aussi dans `scm.RepositoryFiles`) : une source lente bloque son appelant.
- `argos.entites.musicbrainz.duree-max-passage` nulle ou négative arrête chaque passage avant la première entité, comme `argos.veille-web.duree-max-passage` pour la veille web.
- Aucun test ne démarre Quarkus avec une adresse refusée : `AdressesControleesAuDemarrageTest` prouve `@Startup`, les tests des constructeurs prouvent le refus.
- Noms proches `SanteSource` (socle) et `SanteSources` (contrôle `sources-avis`) dans `io.argos.ingestion`.

Écarts de mise en œuvre, réversibles [DÉCISION — session d'implémentation, 2026-12-15] :

- L'échéance passe à `PassageCollecte.parcourir` comme une condition (`BooleanSupplier`) que `CollecteMusique` construit avec son horloge ; `CollecteSorties` appelle la forme sans échéance.
- `ClientTmdb` garde son constructeur (aucun `ParametresTmdb` extrait, design.md D3 le laissait ouvert) : les tests existants de TMDB ne changent pas ; c'est lui qui porte `@Startup`.
- `AdresseSource` refuse aussi une adresse mal formée, avec un message qui nomme la propriété sans l'adresse, pour les quatre adresses de source.
- `EtatSource.reussite` et `echec` sont publics : les tests de santé des paquets de source les appellent.
- La jauge compte comme commencée l'entité sur laquelle une limite de débit arrête le passage (RS-6 : entités non commencées).

## Workflow follow-up

- Basculer dans la fiche `entites-suivies` les statuts [PROPOSITION] d'ENT-19 et ENT-20 en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Mettre à jour le statut d'AUD-QUA-42, AUD-QUA-43, AUD-SEC-44 et AUD-PER-44 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive mutualiser-clients-sources-externes`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/mutualiser-clients-sources-externes/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
