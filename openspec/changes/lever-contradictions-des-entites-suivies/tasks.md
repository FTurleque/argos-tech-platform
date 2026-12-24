# Tâches : lever les contradictions de la spec des entités suivies et y inscrire les refus du code

Partie touchée : Veilles spécialisées (tests de `argos-server`) et documentation durable. Aucun code de production n'est modifié : chaque test ci-dessous doit passer dès son écriture ; un test qui échoue révèle un écart entre le code et la spec, à consigner dans la fiche (« Écarts constatés ») sans adapter ni l'exigence ni le test.

Fichiers de test : `argos-server/src/test/java/io/argos/api/EntitesResourceTest.java` (application démarrée, base réelle, jetons réels, sources externes simulées), `argos-server/src/test/java/io/argos/entites/EntitesSuivieesTest.java`, `argos-server/src/test/java/io/argos/entites/CollecteEntitesTest.java`, `argos-server/src/test/java/io/argos/entites/CollecteMusiqueCreditsEtPassagesTest.java`, `argos-server/src/test/java/io/argos/entites/TexteChercheMinimalTest.java` et `argos-server/src/test/java/io/argos/ingestion/musicbrainz/ClientMusicBrainzTest.java` (serveur simulé). Un seul Maven à la fois dans le worktree, toujours avec `clean` ; test ciblé d'une classe selon le skill `ecrire-tests`.

## 1. Recherche d'entités (ENT-02, ENT-23, ENT-24)

- [ ] 1.1 Extraire de `EntitesResourceTest#leTexteCompteDeDeuxACentCaracteres` un test « ent02S4TexteDeDeuxCaracteresAccepte » (« zz » : 200, total 0) et un test « ent02S5TexteDUnCaractereRefuse » (« a », puis « a » entouré d'espaces : 400 `DONNEE_INVALIDE`, attribut `q`) ; le premier est l'assertion positive appariée au second — couvre ENT-02-S4, ENT-02-S5 — vérification : les deux tests passent
- [ ] 1.2 Extraire de `EntitesResourceTest#sansJetonLaRechercheEtLeSuiviSontRefuses` un test « ent02S6RechercheSansJetonRefusee » (401), en gardant dans la méthode d'origine les assertions du détail, du suivi et de la fin de suivi — couvre ENT-02-S6 — vérification : les deux tests passent
- [ ] 1.3 Écrire dans `EntitesResourceTest` le test « ent23S1TexteDeCentCaracteresAccepte » (100 lettres : 200, format paginé commun), source externe simulée remise à zéro — couvre ENT-23-S1 — vérification : le test passe
- [ ] 1.4 Extraire de `EntitesResourceTest#leTexteCompteDeDeuxACentCaracteres` un test « ent23S2TexteDeCentUnCaracteresRefuse » (400 `DONNEE_INVALIDE`, attribut `q`) et un test « ent23S3TexteAbsentRefuse » (400, attribut `q`) ; ils s'apparient à 1.3, qui prouve que la même route accepte 100 caractères — couvre ENT-23-S2, ENT-23-S3 — vérification : les deux tests passent
- [ ] 1.5 Renommer `EntitesResourceTest#leTexteNePorteAucunCaractereDeControle` en « ent23S4CaractereDeControleRefuse », sans retirer d'assertion — couvre ENT-23-S4 — vérification : le test passe
- [ ] 1.6 Écrire dans `EntitesResourceTest` le test « ent23S5EspacesDeBordNonComptes » (100 lettres précédées et suivies d'espaces : 200) — couvre ENT-23-S5 — vérification : le test passe
- [ ] 1.7 Renommer `EntitesResourceTest#uneEntiteLocaleEtExterneNeFaitQuUnResultat` en « ent24S1RechercheRestreinteAuxFilms » en gardant ses assertions (le film restitué, l'univers homonyme écarté, total 1) — couvre ENT-24-S1 — vérification : le test passe
- [ ] 1.8 Vérifier que `EntitesResourceTest#ent12S1LesHomonymesMusicauxSontRestituesAvecLeurIndice` prouve ENT-24-S2 (type `ARTISTE`, trois artistes) et y ajouter l'assertion que chaque résultat porte le type `ARTISTE` — couvre ENT-24-S2 — vérification : le test passe
- [ ] 1.9 Écrire dans `EntitesResourceTest` le test « ent24S3TypeEnMinuscules » (type `film` : 200, le film restitué) — couvre ENT-24-S3 — vérification : le test passe
- [ ] 1.10 Extraire de `EntitesResourceTest#leTypeRestreintLaRecherche` un test « ent24S4TypeInconnuRefuse » (type `TOURNEE` : 400 `DONNEE_INVALIDE`, attribut `type`), en gardant dans la méthode d'origine l'assertion positive du type `FILM` — couvre ENT-24-S4 — vérification : les deux tests passent

## 2. Suivi, confidentialité, presse, options musicales et MusicBrainz (ENT-01, ENT-03, ENT-08, ENT-11, ENT-12, ENT-14, ENT-15, ENT-17, ENT-22, ENT-25, ENT-26)

- [ ] 2.1 Extraire de `EntitesResourceTest#uneEntiteInconnueOuMalFormeeEstIntrouvable` un test « ent03S5EntiteInconnueIntrouvable » (`tmdb-film:999999` : 404 au suivi, aucun abonnement) et un test « ent03S6IdentifiantMalFormeIntrouvable » (`film-348` : 404 au détail et au suivi, aucun abonnement) ; assertion positive appariée : `EntitesResourceTest#ent03S1SuiviAvecLesOptionsParDefaut` crée l'abonnement d'un film connu — couvre ENT-03-S5, ENT-03-S6 — vérification : les tests passent, aucune assertion de la méthode d'origine n'est perdue
- [ ] 2.2 Scinder `EntitesResourceTest#lesSuivisSontPersonnels` en « ent03S7NePlusSuivreNeToucheQueSonPropreSuivi » (204 pour l'autre compte, l'abonnement du premier reste) et « ent11S5SuiviInvisibleDUnAutreCompte » (état non suivi pour l'autre compte au détail et à la recherche, suivi pour le premier) — couvre ENT-03-S7, ENT-11-S5 — vérification : les deux tests passent
- [ ] 2.3 Écrire dans `CollecteEntitesTest` le test « ent08S4TexteDeTroisCentsCaracteresGardeEntier » (texte brut de 300 caractères, sans balise : extrait égal au texte) — couvre ENT-08-S4 — vérification : le test passe
- [ ] 2.4 Écrire dans `CollecteEntitesTest` le test « ent08S5TexteDeTroisCentUnCaracteresCoupe » (extrait de 300 caractères, égal aux 300 premiers du texte, titre et lien gardés) ; il s'apparie à 2.3 — couvre ENT-08-S5 — vérification : le test passe
- [ ] 2.5 Scinder `EntitesSuivieesTest#leSeuilEstDeCinqComptes` en « ent11S3MediaSuiviParCinqComptes » (nombre 5) et « ent11S4UniversSuiviParQuatreComptes » (aucun nombre) ; le premier est l'assertion positive appariée au second — couvre ENT-11-S3, ENT-11-S4 — vérification : les deux tests passent ; la restitution par l'API reste prouvée par `EntitesResourceTest#ent11S2LeNombreDeComptesDUnUnivers`
- [ ] 2.6 Écrire dans `EntitesResourceTest` le test « ent12S4IdentifiantMusicalMalFormeIntrouvable » (`mb-artiste:348`, `mb-label:nirvana`, MBID en majuscules : 404 au détail et au suivi, aucun abonnement, aucune requête reçue par la source MusicBrainz simulée) ; assertion positive appariée : `EntitesResourceTest#ent12S2SuiviDUnLabel` suit un MBID bien formé — couvre ENT-12-S4 — vérification : le test passe
- [ ] 2.7 Scinder `EntitesResourceTest#uneOptionMusicaleInconnuePourLeTypeEstRefusee` en « ent14S2FormatInconnuRefuse », « ent14S3OptionsMusicalesRefuseesPourUnFilm » et « ent15S2ParticipationsRefuseesPourUnLabel », chacun avec l'attribut nommé et l'absence d'abonnement ; assertion positive appariée : `EntitesResourceTest#lesOptionsDUnArtisteSontChoisiesEtRelues` — couvre ENT-14-S2, ENT-14-S3, ENT-15-S2 — vérification : les trois tests passent
- [ ] 2.8 Écrire dans `EntitesResourceTest` le test « ent03S8OptionsParDefautDUnArtisteEtDUnLabel » (suivi d'un artiste puis d'un label sans option : territoire `FR`, `ACTUALITES` et `PARUTIONS`, ni `REEDITIONS`, ni `PARTICIPATIONS`, aucun format) ; assertion positive appariée : `EntitesResourceTest#lesOptionsDUnArtisteSontChoisiesEtRelues` relit des options choisies — couvre ENT-03-S8 (Q-2) — vérification : le test passe
- [ ] 2.9 Compléter `TexteChercheMinimalTest#ent22S2UnTexteDontLesSignesCombinantsNonLatinsSontRetiresEstRefuse` par l'assertion qu'aucune base ni source externe n'est interrogée, appariée à une recherche acceptée qui en interroge une — couvre ENT-22-S2 (Q-6) — vérification : le test passe
- [ ] 2.10 Renommer `ClientMusicBrainzTest#lIdentiteEstMiseEnCacheParIdentifiant` en « ent25S1IdentiteRelueDepuisLeCache » et `#leGroupeDUneEditionVientDuCacheLaSecondeFois` en « ent25S2GroupeDUneEditionReluDepuisLeCache », sans retirer d'assertion — couvre ENT-25-S1, ENT-25-S2 (Q-4) — vérification : les deux tests passent
- [ ] 2.11 Écrire dans `ClientMusicBrainzTest` le test « ent25S3PageDeGroupesRelueALaSource » (même page lue deux fois : deux requêtes reçues, un groupe ajouté entre les deux lectures est rendu, le cache simulé n'a reçu aucune écriture) ; il s'apparie à 2.10 — couvre ENT-25-S3 (Q-4) — vérification : le test passe
- [ ] 2.12 Renommer `CollecteMusiqueCreditsEtPassagesTest#ent17UnArtisteSuiviParDeuxAbonnesEstLuUneSeuleFois` en « ent26S1ArtisteSuiviParDeuxComptesLuUneFois » et `#uneEntiteSansAbonnementOuDuCinemaNEstPasCollectee` en « ent26S2EntiteSansAbonnementNonCollectee », sans retirer d'assertion — couvre ENT-26-S1, ENT-26-S2 (Q-4) — vérification : les deux tests passent
- [ ] 2.13 Vérifier que `IdentifiantEntiteTest#ent01S3SourcesDIdentifiant` et `OptionsSuiviTest#ent03S4OptionsParDefaut` prouvent ENT-01-S3 et ENT-03-S4 tels que le delta les écrit, sans les modifier — couvre ENT-01-S3, ENT-03-S4 (Q-1, Q-2) — vérification : les deux tests passent

## 3. Documentation durable

- [ ] 3.1 Mettre à jour la fiche [/docs/specifications/entites-suivies.md](/docs/specifications/entites-suivies.md) : en-tête (ce changement, RI-10), règles métier (ENT-17 pour le débit, ENT-23 à ENT-26 en [EXIGENCE]), explication de DF-ENT-1 (valeurs par défaut de la musique, refus 404), critères d'acceptation, tableau de traçabilité, noms de tests renommés ; dans « Écarts constatés » : description OpenAPI du paramètre `type` jusqu'à la tâche 5.1 ; dans les questions : F-Q47 répondue le 2026-12-24 (ENT-03-S4, ENT-03-S8), F-Q53 gardée pour la durée du cache — couvre ENT-01, ENT-02, ENT-03, ENT-08, ENT-11, ENT-12, ENT-14, ENT-15, ENT-17, ENT-22, ENT-23, ENT-24, ENT-25, ENT-26 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 Mettre à jour le registre [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de `entites-suivies` (ce changement, en cours) et tableau « Inventaire OpenSpec » (RI-5, RI-6) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.3 Arc42, glossaire, diagrammes et ADR : aucune mise à jour, aucune vue n'étant dessinée et aucun terme, frontière ni décision ne changeant — vérification : relecture de arc42 §5.4.5 pour la liste des sources et des types, résultat noté ici

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate lever-contradictions-des-entites-suivies --strict` réussit
- [ ] 4.2 Rejouer les contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` sans échec
- [ ] 4.3 Contrôler les ADR — vérification : `archgate check` sans violation, en relevant le nombre de règles exécutées (un total de 0 ne prouve rien)
- [ ] 4.4 Rejouer les classes de test touchées — vérification, agent : `mvn -B -f argos-server/pom.xml clean verify` local, décomptes de tests et de tests sautés notés ici
- [ ] 4.5 Même vérification par l'intégration continue — vérification, CI : job du serveur vert sur la pull request

## 5. Correctif de code livré à part (Q-3)

- [ ] 5.1 Dans une pull request à part (skills `corriger-bug` et `point-api`) : écrire d'abord le test de contrat qui échoue (la description du paramètre `type` de `GET /api/v1/entites` cite les dix types de `TypeEntite`, ou le paramètre est typé par cette énumération), puis corriger `argos-server/src/main/java/io/argos/api/EntitesResource.java:83` et régénérer `argos-ui/src/api/openapi.json` — couvre ENT-24 [DÉCISION — porteur du projet, 2026-12-24] — vérification : le test échoue avant, passe après

## Matrice de traçabilité

Preuves existantes : « écrit » signifie présent dans le dépôt, non exécuté pour ce changement.

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ENT-01 | ENT-01-S1, ENT-01-S2 | inchangés | — | `RegistreEntitesTest#ent01S1Homonymes`, `#ent01S2CopieMinimale` | écrit |
| ENT-01 | ENT-01-S3 | design.md, D1 | 2.13 | `IdentifiantEntiteTest#ent01S3SourcesDIdentifiant` | écrit |
| ENT-02 | ENT-02-S1 à ENT-02-S3 | inchangés | — | `EntitesResourceTest#ent02S1RechercheDUnePersonne`, `#ent02S2SourceExterneIndisponible` ; ENT-02-S3 : preuve manquante (aucun test ne porte ce nom) | écrit |
| ENT-02 | ENT-02-S4 | design.md, « Contexte technique » | 1.1 | « ent02S4TexteDeDeuxCaracteresAccepte » | à renommer |
| ENT-02 | ENT-02-S5 | design.md, « Contexte technique » | 1.1 | « ent02S5TexteDUnCaractereRefuse » | à renommer |
| ENT-02 | ENT-02-S6 | design.md, « Contexte technique » | 1.2 | « ent02S6RechercheSansJetonRefusee » | à renommer |
| ENT-03 | ENT-03-S1 à ENT-03-S3 | inchangés | — | `EntitesResourceTest#ent03S1SuiviAvecLesOptionsParDefaut`, `#ent03S2NePlusSuivre`, `#ent03S3UneOptionInconnueEstRefusee` | écrit |
| ENT-03 | ENT-03-S4 | design.md, D1 | 2.13 | `OptionsSuiviTest#ent03S4OptionsParDefaut` | écrit |
| ENT-03 | ENT-03-S5 | design.md, D1 | 2.1 | « ent03S5EntiteInconnueIntrouvable » | à renommer |
| ENT-03 | ENT-03-S6 | design.md, D1 | 2.1 | « ent03S6IdentifiantMalFormeIntrouvable » | à renommer |
| ENT-03 | ENT-03-S7 | design.md, « Sécurité et isolation » | 2.2 | « ent03S7NePlusSuivreNeToucheQueSonPropreSuivi » | à renommer |
| ENT-03 | ENT-03-S8 | design.md, D1 | 2.8 | « ent03S8OptionsParDefautDUnArtisteEtDUnLabel » | à écrire |
| ENT-08 | ENT-08-S1 à ENT-08-S3 | inchangés | — | `CatalogueMediasTest#ent08S1UneFicheSansFluxEmpecheLeDemarrage` ; `CollecteEntitesTest#ent08S2UneRumeurGardeLaMentionRapportePar`, `#ent08S3UnArticleGardeSonTitreUnExtraitBorneEtSonLien` | écrit |
| ENT-08 | ENT-08-S4 | design.md, « Contexte technique » | 2.3 | « ent08S4TexteDeTroisCentsCaracteresGardeEntier » | à écrire |
| ENT-08 | ENT-08-S5 | design.md, « Contexte technique » | 2.4 | « ent08S5TexteDeTroisCentUnCaracteresCoupe » | à écrire |
| ENT-11 | ENT-11-S1, ENT-11-S2 | inchangés | — | `EntitesResourceTest#ent11S1AucunNombrePourUnePersonne`, `#ent11S2LeNombreDeComptesDUnUnivers` | écrit |
| ENT-11 | ENT-11-S3 | design.md, « Sécurité et isolation » | 2.5 | « ent11S3MediaSuiviParCinqComptes » | à renommer |
| ENT-11 | ENT-11-S4 | design.md, « Sécurité et isolation » | 2.5 | « ent11S4UniversSuiviParQuatreComptes » | à renommer |
| ENT-11 | ENT-11-S5 | design.md, « Sécurité et isolation » | 2.2 | « ent11S5SuiviInvisibleDUnAutreCompte » | à renommer |
| ENT-12 | ENT-12-S1 à ENT-12-S3 | inchangés | — | `EntitesResourceTest#ent12S1LesHomonymesMusicauxSontRestituesAvecLeurIndice`, `#ent12S2SuiviDUnLabel` | écrit |
| ENT-12 | ENT-12-S4 | design.md, D1 | 2.6 | « ent12S4IdentifiantMusicalMalFormeIntrouvable » ; analyse seule : `IdentifiantEntiteTest#ent12UnIdentifiantMusicalEstUnMbid` | à écrire |
| ENT-14 | ENT-14-S1 | inchangé | — | `CollecteMusiqueParutionsTest#ent14S1LeFormatChoisiFaitRestituerLaNouvelleEdition` | écrit |
| ENT-14 | ENT-14-S2 | design.md, D1 | 2.7 | « ent14S2FormatInconnuRefuse » | à renommer |
| ENT-14 | ENT-14-S3 | design.md, D1 | 2.7 | « ent14S3OptionsMusicalesRefuseesPourUnFilm » | à renommer |
| ENT-15 | ENT-15-S1 | inchangé | — | `CollecteMusiqueCreditsEtPassagesTest#ent15S1UnCreditDeProductionEstRestituAvecSonRole` | écrit |
| ENT-15 | ENT-15-S2 | design.md, D1 | 2.7 | « ent15S2ParticipationsRefuseesPourUnLabel » | à renommer |
| ENT-17 | ENT-17-S1, ENT-17-S2 | design.md, D4 | — | `ClientMusicBrainzTest#ent17S1DeuxRequetesSuccessivesSontEspaceesDUneSecondeAuMoins`, `#ent17S2UneReponse503FaitAttendrePuisReprendLaMemeRequete` | écrit |
| ENT-22 | ENT-22-S1 | inchangé | — | `TexteChercheMinimalTest#ent22S1UnTexteDeMoinsDeDeuxCaracteresHorsAccentsEstRefuse` | écrit |
| ENT-22 | ENT-22-S2 | design.md, D5 | 2.9 | `TexteChercheMinimalTest#ent22S2UnTexteDontLesSignesCombinantsNonLatinsSontRetiresEstRefuse` | écrit, à compléter |
| ENT-23 | ENT-23-S1 | design.md, D2 | 1.3 | « ent23S1TexteDeCentCaracteresAccepte » | à écrire |
| ENT-23 | ENT-23-S2 | design.md, D2 | 1.4 | « ent23S2TexteDeCentUnCaracteresRefuse » | à renommer et compléter |
| ENT-23 | ENT-23-S3 | design.md, D2 | 1.4 | « ent23S3TexteAbsentRefuse » | à renommer |
| ENT-23 | ENT-23-S4 | design.md, D2 | 1.5 | `EntitesResourceTest#leTexteNePorteAucunCaractereDeControle` | à renommer |
| ENT-23 | ENT-23-S5 | design.md, D2 | 1.6 | « ent23S5EspacesDeBordNonComptes » | à écrire |
| ENT-24 | ENT-24-S1 | design.md, D3 | 1.7 | `EntitesResourceTest#uneEntiteLocaleEtExterneNeFaitQuUnResultat` | à renommer |
| ENT-24 | ENT-24-S2 | design.md, D3 | 1.8 | `EntitesResourceTest#ent12S1LesHomonymesMusicauxSontRestituesAvecLeurIndice` | écrit, à compléter |
| ENT-24 | ENT-24-S3 | design.md, D3 | 1.9 | « ent24S3TypeEnMinuscules » | à écrire |
| ENT-24 | ENT-24-S4 | design.md, D3 | 1.10 | « ent24S4TypeInconnuRefuse » | à renommer |
| ENT-25 | ENT-25-S1 | design.md, D4 | 2.10 | `ClientMusicBrainzTest#lIdentiteEstMiseEnCacheParIdentifiant` | à renommer |
| ENT-25 | ENT-25-S2 | design.md, D4 | 2.10 | `ClientMusicBrainzTest#leGroupeDUneEditionVientDuCacheLaSecondeFois` | à renommer |
| ENT-25 | ENT-25-S3 | design.md, D4 | 2.11 | « ent25S3PageDeGroupesRelueALaSource » | à écrire |
| ENT-26 | ENT-26-S1 | design.md, D4 | 2.12 | `CollecteMusiqueCreditsEtPassagesTest#ent17UnArtisteSuiviParDeuxAbonnesEstLuUneSeuleFois` | à renommer |
| ENT-26 | ENT-26-S2 | design.md, D4 | 2.12 | `CollecteMusiqueCreditsEtPassagesTest#uneEntiteSansAbonnementOuDuCinemaNEstPasCollectee` | à renommer |

## Workflow follow-up

- Q-1 à Q-6 de la proposition ont leur réponse du 2026-12-24. Reste hors de ce changement : le correctif de code de la tâche 5.1, dans sa propre pull request.
- Basculer dans la fiche le statut [PROPOSITION] de ENT-24 en [EXIGENCE] quand ses tests sont écrits et verts, et dans la spec principale après archivage.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive lever-contradictions-des-entites-suivies`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/lever-contradictions-des-entites-suivies/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
