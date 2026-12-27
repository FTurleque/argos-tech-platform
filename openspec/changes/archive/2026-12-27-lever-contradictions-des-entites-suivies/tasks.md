# Tâches : lever les contradictions de la spec des entités suivies et y inscrire les refus du code

Partie touchée : Veilles spécialisées (tests de `argos-server`) et documentation durable. Aucun code de production n'est modifié : chaque test ci-dessous doit passer dès son écriture ; un test qui échoue révèle un écart entre le code et la spec, à consigner dans la fiche (« Écarts constatés ») sans adapter ni l'exigence ni le test.

Fichiers de test : `argos-server/src/test/java/io/argos/api/EntitesResourceTest.java` et `argos-server/src/test/java/io/argos/api/RechercheEntitesResourceTest.java` (application démarrée, base réelle, jetons réels, sources externes simulées ; la seconde porte les bornes et le filtre de la recherche, pour garder chaque classe sous 800 lignes), `argos-server/src/test/java/io/argos/entites/EntitesSuivieesTest.java`, `argos-server/src/test/java/io/argos/entites/CollecteEntitesTest.java`, `argos-server/src/test/java/io/argos/entites/CollecteMusiqueCreditsEtPassagesTest.java`, `argos-server/src/test/java/io/argos/entites/TexteChercheMinimalTest.java` et `argos-server/src/test/java/io/argos/ingestion/musicbrainz/ClientMusicBrainzTest.java` (serveur simulé). Un seul Maven à la fois dans le worktree, toujours avec `clean` ; test ciblé d'une classe selon le skill `ecrire-tests`.

## 1. Recherche d'entités (ENT-02, ENT-23, ENT-24)

- [x] 1.1 Extraire vers `RechercheEntitesResourceTest`, depuis « leTexteCompteDeDeuxACentCaracteres » (`EntitesResourceTest`) un test « ent02S4TexteDeDeuxCaracteresAccepte » (« zz » : 200, total 0) et un test « ent02S5TexteDUnCaractereRefuse » (« a », puis « a » entouré d'espaces : 400 `DONNEE_INVALIDE`, attribut `q`) ; le premier est l'assertion positive appariée au second — couvre ENT-02-S4, ENT-02-S5 — vérification : les deux tests passent — preuve : réussi le 2026-12-27
- [x] 1.2 Extraire vers `RechercheEntitesResourceTest`, depuis « sansJetonLaRechercheEtLeSuiviSontRefuses » (`EntitesResourceTest`) un test « ent02S6RechercheSansJetonRefusee » (401), en gardant dans la méthode d'origine les assertions du détail, du suivi et de la fin de suivi — couvre ENT-02-S6 — vérification : les deux tests passent — preuve : réussi le 2026-12-27 ; la méthode d'origine, qui ne porte plus que le détail et le suivi, s'appelle `sansJetonLeDetailEtLeSuiviSontRefuses`
- [x] 1.3 Écrire dans `RechercheEntitesResourceTest` le test « ent23S1TexteDeCentCaracteresAccepte » (100 lettres : 200, format paginé commun), source externe simulée remise à zéro — couvre ENT-23-S1 — vérification : le test passe — preuve : réussi le 2026-12-27
- [x] 1.4 Extraire vers `RechercheEntitesResourceTest`, depuis « leTexteCompteDeDeuxACentCaracteres » (`EntitesResourceTest`) un test « ent23S2TexteDeCentUnCaracteresRefuse » (400 `DONNEE_INVALIDE`, attribut `q`) et un test « ent23S3TexteAbsentRefuse » (400, attribut `q`) ; ils s'apparient à 1.3, qui prouve que la même route accepte 100 caractères — couvre ENT-23-S2, ENT-23-S3 — vérification : les deux tests passent — preuve : réussi le 2026-12-27
- [x] 1.5 Déplacer vers `RechercheEntitesResourceTest` et renommer « leTexteNePorteAucunCaractereDeControle » (`EntitesResourceTest`) en « ent23S4CaractereDeControleRefuse », sans retirer d'assertion — couvre ENT-23-S4 — vérification : le test passe — preuve : réussi le 2026-12-27
- [x] 1.6 Écrire dans `RechercheEntitesResourceTest` le test « ent23S5EspacesDeBordNonComptes » (100 lettres précédées et suivies d'espaces : 200) — couvre ENT-23-S5 — vérification : le test passe — preuve : réussi le 2026-12-27
- [x] 1.7 Déplacer vers `RechercheEntitesResourceTest` et renommer « uneEntiteLocaleEtExterneNeFaitQuUnResultat » (`EntitesResourceTest`) en « ent24S1RechercheRestreinteAuxFilms » en gardant ses assertions (le film restitué, l'univers homonyme écarté, total 1) — couvre ENT-24-S1 — vérification : le test passe — preuve : réussi le 2026-12-27
- [x] 1.8 Écrire dans `RechercheEntitesResourceTest` le test « ent24S2RechercheRestreinteAuxArtistes » (trois artistes « Nirvana », chacun du type `ARTISTE`, sans le film du même nom que le type `FILM` restitue) ; `EntitesResourceTest#ent12S1LesHomonymesMusicauxSontRestituesAvecLeurIndice`, dont le troisième artiste porte un autre nom, reste inchangé — couvre ENT-24-S2 — vérification : le test passe — preuve : réussi le 2026-12-27
- [x] 1.9 Écrire dans `RechercheEntitesResourceTest` le test « ent24S3TypeEnMinuscules » (type `film` : 200, le film restitué) — couvre ENT-24-S3 — vérification : le test passe — preuve : réussi le 2026-12-27
- [x] 1.10 Extraire vers `RechercheEntitesResourceTest`, depuis `EntitesResourceTest#leTypeRestreintLaRecherche` un test « ent24S4TypeInconnuRefuse » (type `TOURNEE` : 400 `DONNEE_INVALIDE`, attribut `type`), en gardant dans la méthode d'origine l'assertion positive du type `FILM` — couvre ENT-24-S4 — vérification : les deux tests passent — preuve : réussi le 2026-12-27

## 2. Suivi, confidentialité, presse, options musicales et MusicBrainz (ENT-01, ENT-03, ENT-08, ENT-11, ENT-12, ENT-14, ENT-15, ENT-17, ENT-22, ENT-25, ENT-26)

- [x] 2.1 Extraire de « uneEntiteInconnueOuMalFormeeEstIntrouvable » (`EntitesResourceTest`) un test « ent03S5EntiteInconnueIntrouvable » (`tmdb-film:999999` : 404 au suivi, aucun abonnement) et un test « ent03S6IdentifiantMalFormeIntrouvable » (`film-348` : 404 au détail et au suivi, aucun abonnement) ; assertion positive appariée : `EntitesResourceTest#ent03S1SuiviAvecLesOptionsParDefaut` crée l'abonnement d'un film connu — couvre ENT-03-S5, ENT-03-S6 — vérification : les tests passent, aucune assertion de la méthode d'origine n'est perdue — preuve : réussi le 2026-12-27 ; le corps du 404 d'un identifiant mal formé est celui d'une entité inconnue
- [x] 2.2 Scinder « lesSuivisSontPersonnels » (`EntitesResourceTest`) en « ent03S7NePlusSuivreNeToucheQueSonPropreSuivi » (204 pour l'autre compte, l'abonnement du premier reste) et « ent11S5SuiviInvisibleDUnAutreCompte » (état non suivi pour l'autre compte au détail et à la recherche, suivi pour le premier) — couvre ENT-03-S7, ENT-11-S5 — vérification : les deux tests passent — preuve : réussi le 2026-12-27
- [x] 2.3 Écrire dans `CollecteEntitesTest` le test « ent08S4TexteDeTroisCentsCaracteresGardeEntier » (texte brut de 300 caractères, sans balise : extrait égal au texte) — couvre ENT-08-S4 — vérification : le test passe — preuve : réussi le 2026-12-27
- [x] 2.4 Écrire dans `CollecteEntitesTest` le test « ent08S5TexteDeTroisCentUnCaracteresCoupe » (extrait de 300 caractères, égal aux 300 premiers du texte, titre et lien gardés) ; il s'apparie à 2.3 — couvre ENT-08-S5 — vérification : le test passe — preuve : réussi le 2026-12-27
- [x] 2.5 Scinder « leSeuilEstDeCinqComptes » (`EntitesSuivieesTest`) en « ent11S3MediaSuiviParCinqComptes » (nombre 5) et « ent11S4UniversSuiviParQuatreComptes » (aucun nombre) ; le premier est l'assertion positive appariée au second — couvre ENT-11-S3, ENT-11-S4 — vérification : les deux tests passent ; la restitution par l'API est prouvée par `EntitesResourceTest#ent11S3LeNombreDeComptesDUnMedia` (5 comptes) et `#ent11S2LeNombreDeComptesDUnUnivers` (4 comptes, recherche et détail) — preuve : réussi le 2026-12-27
- [x] 2.6 Écrire dans `EntitesResourceTest` le test « ent12S4IdentifiantMusicalMalFormeIntrouvable » (`mb-artiste:348`, `mb-label:nirvana`, MBID en majuscules : 404 au détail et au suivi, aucun abonnement, aucune requête reçue par la source MusicBrainz simulée) ; assertion positive appariée : `EntitesResourceTest#ent12S2SuiviDUnLabel` suit un MBID bien formé — couvre ENT-12-S4 — vérification : le test passe — preuve : réussi le 2026-12-27
- [x] 2.7 Scinder « uneOptionMusicaleInconnuePourLeTypeEstRefusee » (`EntitesResourceTest`) en « ent14S2FormatInconnuRefuse », « ent14S3OptionsMusicalesRefuseesPourUnFilm » et « ent15S2ParticipationsRefuseesPourUnLabel », chacun avec l'attribut nommé et l'absence d'abonnement ; assertion positive appariée : `EntitesResourceTest#lesOptionsDUnArtisteSontChoisiesEtRelues` — couvre ENT-14-S2, ENT-14-S3, ENT-15-S2 — vérification : les trois tests passent — preuve : réussi le 2026-12-27
- [x] 2.8 Écrire dans `EntitesResourceTest` le test « ent03S8OptionsParDefautDUnArtisteEtDUnLabel » (suivi d'un artiste puis d'un label sans option : territoire `FR`, `ACTUALITES` et `PARUTIONS`, ni `REEDITIONS`, ni `PARTICIPATIONS`, aucun format) ; assertion positive appariée : `EntitesResourceTest#lesOptionsDUnArtisteSontChoisiesEtRelues` relit des options choisies — couvre ENT-03-S8 (Q-2) — vérification : le test passe — preuve : réussi le 2026-12-27
- [x] 2.9 Compléter `TexteChercheMinimalTest#ent22S2UnTexteDontLesSignesCombinantsNonLatinsSontRetiresEstRefuse` par l'assertion qu'aucune base ni source externe n'est interrogée, appariée à une recherche acceptée qui en interroge une — couvre ENT-22-S2 (Q-6) — vérification : le test passe — preuve : réussi le 2026-12-27, avec des doublures de la base, des catalogues et de la source externe
- [x] 2.10 Renommer « lIdentiteEstMiseEnCacheParIdentifiant » (`ClientMusicBrainzTest`) en « ent25S1IdentiteRelueDepuisLeCache » et « leGroupeDUneEditionVientDuCacheLaSecondeFois » en « ent25S2GroupeDUneEditionReluDepuisLeCache », sans retirer d'assertion — couvre ENT-25-S1, ENT-25-S2 (Q-4) — vérification : les deux tests passent — preuve : réussi le 2026-12-27
- [x] 2.11 Écrire dans `ClientMusicBrainzTest` le test « ent25S3PageDeGroupesRelueALaSource » (même page lue deux fois : deux requêtes reçues, un groupe ajouté entre les deux lectures est rendu, le cache simulé n'a reçu aucune écriture) ; il s'apparie à 2.10 — couvre ENT-25-S3 (Q-4) — vérification : le test passe — preuve : réussi le 2026-12-27
- [x] 2.12 Renommer « ent17UnArtisteSuiviParDeuxAbonnesEstLuUneSeuleFois » (`CollecteMusiqueCreditsEtPassagesTest`) en « ent26S1ArtisteSuiviParDeuxComptesLuUneFois » et « uneEntiteSansAbonnementOuDuCinemaNEstPasCollectee » en « ent26S2EntiteSansAbonnementNonCollectee », sans retirer d'assertion — couvre ENT-26-S1, ENT-26-S2 (Q-4) — vérification : les deux tests passent — preuve : réussi le 2026-12-27
- [x] 2.13 Vérifier que `IdentifiantEntiteTest#ent01S3SourcesDIdentifiant` et `OptionsSuiviTest#ent03S4OptionsParDefaut` prouvent ENT-01-S3 et ENT-03-S4 tels que le delta les écrit, sans les modifier — couvre ENT-01-S3, ENT-03-S4 (Q-1, Q-2) — vérification : les deux tests passent — preuve : réussi le 2026-12-27 ; les défauts d'un artiste et d'un label : `OptionsSuiviTest#ent14EtEnt15LesOptionsMusicalesSontDecocheesParDefaut`

## 3. Documentation durable

- [x] 3.1 Mettre à jour la fiche [/docs/specifications/entites-suivies.md](/docs/specifications/entites-suivies.md) : en-tête (ce changement, RI-10), règles métier (ENT-17 pour le débit, ENT-23 à ENT-26 en [EXIGENCE]), explication de DF-ENT-1 (valeurs par défaut de la musique, refus 404), critères d'acceptation, tableau de traçabilité, noms de tests renommés ; dans les questions : F-Q47 répondue le 2026-12-24 (ENT-03-S4, ENT-03-S8), F-Q53 gardée pour la durée du cache — couvre ENT-01, ENT-02, ENT-03, ENT-08, ENT-11, ENT-12, ENT-14, ENT-15, ENT-17, ENT-22, ENT-23, ENT-24, ENT-25, ENT-26 — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : `node scripts/verifier-docs.mjs` sans erreur le 2026-12-27
- [x] 3.2 Mettre à jour le registre [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de `entites-suivies` (ce changement) ; le tableau « Inventaire OpenSpec » (RI-5, RI-6) se met à jour à l'archivage — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.3 Arc42, glossaire, diagrammes et ADR : aucune vue n'est dessinée, aucun terme, frontière ni décision ne change ; seul le renvoi du cache `cache_musicbrainz` passe d'ENT-17 à ENT-25 (arc42 §8.7, ligne V44, et D-13) — vérification : relecture de arc42 §5.4.5 pour la liste des sources et des types — preuve : §5.4.5 cite `mb-artiste` et `mb-label`, n'énumère pas les types et reste juste

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate lever-contradictions-des-entites-suivies --strict` réussit — preuve : « Change 'lever-contradictions-des-entites-suivies' is valid », 2026-12-27
- [x] 4.2 Rejouer les contrôles ciblés des fichiers modifiés — vérification : `node scripts/verifier-docs.mjs`, `node scripts/verifier-configuration.mjs`, `node scripts/verifier-nommage.mjs` et règles d'architecture du serveur (`io.argos.architecture`) sans échec ; la suite complète est rejouée sur la branche de campagne — preuve : sans échec le 2026-12-27
- [x] 4.3 Contrôler les ADR — vérification : `archgate check` sans violation, en relevant le nombre de règles exécutées (un total de 0 ne prouve rien) — preuve : 7 règles exécutées, 7 réussies, aucune violation, 2026-12-27
- [x] 4.4 Rejouer les classes de test touchées — vérification, agent : `mvn -B -f argos-server/pom.xml clean test -Dtest=<classes touchées>` local, décomptes de tests et de tests sautés notés ici ; la suite complète est rejouée sur la branche de campagne — preuve : 281 tests, 0 échec, 0 erreur, 0 sauté le 2026-12-27 (dix classes touchées ou citées et `io.argos.architecture`)

## 5. Correctif de code livré à part (Q-3)

- [x] 5.1 Dans une pull request à part (skills `corriger-bug` et `point-api`) : écrire d'abord le test de contrat qui échoue (la description du paramètre `type` de `GET /api/v1/entites` cite les dix types de `TypeEntite`, ou le paramètre est typé par cette énumération), puis corriger `argos-server/src/main/java/io/argos/api/EntitesResource.java:83` et régénérer `argos-ui/src/api/openapi.json` — couvre ENT-24 [DÉCISION — porteur du projet, 2026-12-24] — vérification : le test échoue avant, passe après — preuve : `DescriptionTypeEntiteTest#laDescriptionDuTypeNommeChaqueTypeDEntite` réussi le 2026-12-27, commit `0d312bc1`, contrat `argos-ui/src/api/openapi.json:4726`

## Matrice de traçabilité

« réussi » : exécuté pour ce changement (tâche 4.4) ; « écrit » : présent dans le dépôt, dans une classe hors des scénarios de ce changement.

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ENT-01 | ENT-01-S1, ENT-01-S2 | inchangés | — | `RegistreEntitesTest#ent01S1Homonymes`, `#ent01S2CopieMinimale` | écrit |
| ENT-01 | ENT-01-S3 | design.md, D1 | 2.13 | `IdentifiantEntiteTest#ent01S3SourcesDIdentifiant` | réussi |
| ENT-02 | ENT-02-S1 à ENT-02-S3 | inchangés | — | `EntitesResourceTest#ent02S1RechercheDUnePersonne`, `#ent02S2SourceExterneIndisponible` ; ENT-02-S3 : preuve manquante (aucun test ne porte ce nom) | écrit |
| ENT-02 | ENT-02-S4 | design.md, « Contexte technique » | 1.1 | `RechercheEntitesResourceTest#ent02S4TexteDeDeuxCaracteresAccepte` | réussi |
| ENT-02 | ENT-02-S5 | design.md, « Contexte technique » | 1.1 | `RechercheEntitesResourceTest#ent02S5TexteDUnCaractereRefuse` | réussi |
| ENT-02 | ENT-02-S6 | design.md, « Contexte technique » | 1.2 | `RechercheEntitesResourceTest#ent02S6RechercheSansJetonRefusee` | réussi |
| ENT-03 | ENT-03-S1 à ENT-03-S3 | inchangés | — | `EntitesResourceTest#ent03S1SuiviAvecLesOptionsParDefaut`, `#ent03S2NePlusSuivre`, `#ent03S3UneOptionInconnueEstRefusee` | écrit |
| ENT-03 | ENT-03-S4 | design.md, D1 | 2.13 | `OptionsSuiviTest#ent03S4OptionsParDefaut` | réussi |
| ENT-03 | ENT-03-S5 | design.md, D1 | 2.1 | `EntitesResourceTest#ent03S5EntiteInconnueIntrouvable` | réussi |
| ENT-03 | ENT-03-S6 | design.md, D1 | 2.1 | `EntitesResourceTest#ent03S6IdentifiantMalFormeIntrouvable` | réussi |
| ENT-03 | ENT-03-S7 | design.md, « Sécurité et isolation » | 2.2 | `EntitesResourceTest#ent03S7NePlusSuivreNeToucheQueSonPropreSuivi` | réussi |
| ENT-03 | ENT-03-S8 | design.md, D1 | 2.8 | `EntitesResourceTest#ent03S8OptionsParDefautDUnArtisteEtDUnLabel` | réussi |
| ENT-08 | ENT-08-S1 à ENT-08-S3 | inchangés | — | `CatalogueMediasTest#ent08S1UneFicheSansFluxEmpecheLeDemarrage` ; `CollecteEntitesTest#ent08S2UneRumeurGardeLaMentionRapportePar`, `#ent08S3UnArticleGardeSonTitreUnExtraitBorneEtSonLien` | écrit |
| ENT-08 | ENT-08-S4 | design.md, « Contexte technique » | 2.3 | `CollecteEntitesTest#ent08S4TexteDeTroisCentsCaracteresGardeEntier` | réussi |
| ENT-08 | ENT-08-S5 | design.md, « Contexte technique » | 2.4 | `CollecteEntitesTest#ent08S5TexteDeTroisCentUnCaracteresCoupe` | réussi |
| ENT-11 | ENT-11-S1, ENT-11-S2 | inchangés | — | `EntitesResourceTest#ent11S1AucunNombrePourUnePersonne`, `#ent11S2LeNombreDeComptesDUnUnivers` | écrit |
| ENT-11 | ENT-11-S3 | design.md, « Sécurité et isolation » | 2.5 | `EntitesSuivieesTest#ent11S3MediaSuiviParCinqComptes` ; `EntitesResourceTest#ent11S3LeNombreDeComptesDUnMedia` | réussi |
| ENT-11 | ENT-11-S4 | design.md, « Sécurité et isolation » | 2.5 | `EntitesSuivieesTest#ent11S4UniversSuiviParQuatreComptes` ; `EntitesResourceTest#ent11S2LeNombreDeComptesDUnUnivers` | réussi |
| ENT-11 | ENT-11-S5 | design.md, « Sécurité et isolation » | 2.2 | `EntitesResourceTest#ent11S5SuiviInvisibleDUnAutreCompte` | réussi |
| ENT-12 | ENT-12-S1 à ENT-12-S3 | inchangés | — | `EntitesResourceTest#ent12S1LesHomonymesMusicauxSontRestituesAvecLeurIndice`, `#ent12S2SuiviDUnLabel` | écrit |
| ENT-12 | ENT-12-S4 | design.md, D1 | 2.6 | `EntitesResourceTest#ent12S4IdentifiantMusicalMalFormeIntrouvable` ; analyse seule : `IdentifiantEntiteTest#ent12UnIdentifiantMusicalEstUnMbid` | réussi |
| ENT-14 | ENT-14-S1 | inchangé | — | `CollecteMusiqueParutionsTest#ent14S1LeFormatChoisiFaitRestituerLaNouvelleEdition` | écrit |
| ENT-14 | ENT-14-S2 | design.md, D1 | 2.7 | `EntitesResourceTest#ent14S2FormatInconnuRefuse` | réussi |
| ENT-14 | ENT-14-S3 | design.md, D1 | 2.7 | `EntitesResourceTest#ent14S3OptionsMusicalesRefuseesPourUnFilm` | réussi |
| ENT-15 | ENT-15-S1 | inchangé | — | `CollecteMusiqueCreditsEtPassagesTest#ent15S1UnCreditDeProductionEstRestituAvecSonRole` | écrit |
| ENT-15 | ENT-15-S2 | design.md, D1 | 2.7 | `EntitesResourceTest#ent15S2ParticipationsRefuseesPourUnLabel` | réussi |
| ENT-17 | ENT-17-S1, ENT-17-S2 | design.md, D4 | — | `ClientMusicBrainzTest#ent17S1DeuxRequetesSuccessivesSontEspaceesDUneSecondeAuMoins`, `#ent17S2UneReponse503FaitAttendrePuisReprendLaMemeRequete` | réussi |
| ENT-22 | ENT-22-S1 | inchangé | — | `TexteChercheMinimalTest#ent22S1UnTexteDeMoinsDeDeuxCaracteresHorsAccentsEstRefuse` | réussi |
| ENT-22 | ENT-22-S2 | design.md, D5 | 2.9 | `TexteChercheMinimalTest#ent22S2UnTexteDontLesSignesCombinantsNonLatinsSontRetiresEstRefuse` | réussi |
| ENT-23 | ENT-23-S1 | design.md, D2 | 1.3 | `RechercheEntitesResourceTest#ent23S1TexteDeCentCaracteresAccepte` | réussi |
| ENT-23 | ENT-23-S2 | design.md, D2 | 1.4 | `RechercheEntitesResourceTest#ent23S2TexteDeCentUnCaracteresRefuse` | réussi |
| ENT-23 | ENT-23-S3 | design.md, D2 | 1.4 | `RechercheEntitesResourceTest#ent23S3TexteAbsentRefuse` | réussi |
| ENT-23 | ENT-23-S4 | design.md, D2 | 1.5 | `RechercheEntitesResourceTest#ent23S4CaractereDeControleRefuse` | réussi |
| ENT-23 | ENT-23-S5 | design.md, D2 | 1.6 | `RechercheEntitesResourceTest#ent23S5EspacesDeBordNonComptes` | réussi |
| ENT-24 | ENT-24-S1 | design.md, D3 | 1.7 | `RechercheEntitesResourceTest#ent24S1RechercheRestreinteAuxFilms` | réussi |
| ENT-24 | ENT-24-S2 | design.md, D3 | 1.8 | `RechercheEntitesResourceTest#ent24S2RechercheRestreinteAuxArtistes` | réussi |
| ENT-24 | ENT-24-S3 | design.md, D3 | 1.9 | `RechercheEntitesResourceTest#ent24S3TypeEnMinuscules` | réussi |
| ENT-24 | ENT-24-S4 | design.md, D3 | 1.10 | `RechercheEntitesResourceTest#ent24S4TypeInconnuRefuse` | réussi |
| ENT-25 | ENT-25-S1 | design.md, D4 | 2.10 | `ClientMusicBrainzTest#ent25S1IdentiteRelueDepuisLeCache` | réussi |
| ENT-25 | ENT-25-S2 | design.md, D4 | 2.10 | `ClientMusicBrainzTest#ent25S2GroupeDUneEditionReluDepuisLeCache` | réussi |
| ENT-25 | ENT-25-S3 | design.md, D4 | 2.11 | `ClientMusicBrainzTest#ent25S3PageDeGroupesRelueALaSource` | réussi |
| ENT-26 | ENT-26-S1 | design.md, D4 | 2.12 | `CollecteMusiqueCreditsEtPassagesTest#ent26S1ArtisteSuiviParDeuxComptesLuUneFois` | réussi |
| ENT-26 | ENT-26-S2 | design.md, D4 | 2.12 | `CollecteMusiqueCreditsEtPassagesTest#ent26S2EntiteSansAbonnementNonCollectee` | réussi |

## Workflow follow-up

- Q-1 à Q-6 de la proposition ont leur réponse du 2026-12-24 ; le correctif de code de la tâche 5.1 est livré à part.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive lever-contradictions-des-entites-suivies`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/archive/2026-12-27-lever-contradictions-des-entites-suivies/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
