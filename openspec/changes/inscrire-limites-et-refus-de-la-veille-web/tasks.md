# Tâches : inscrire les limites et les refus de la veille web

Partie touchée : Veille web et recherche (tests de `argos-server`) et documentation durable. Aucun code de production n'est modifié : chaque test ci-dessous doit passer dès son écriture ; un test qui échoue révèle un écart entre le code et la spec, à consigner dans la fiche (« Écarts constatés ») sans adapter ni l'exigence ni le test.

Fichiers de test (application démarrée, base réelle, serveur HTTP simulé) : `argos-server/src/test/java/io/argos/chain/VeilleWebTest.java`, `argos-server/src/test/java/io/argos/chain/LimiteDebitVeilleWebTest.java`, `argos-server/src/test/java/io/argos/signal/web/CollecteWebTest.java`, `argos-server/src/test/java/io/argos/signal/web/ContenusEnMemoireVeilleWebTest.java`, `argos-server/src/test/java/io/argos/api/veille/ThemeSourceWebTest.java`. Tests unitaires : `argos-server/src/test/java/io/argos/ingestion/web/RecuperateurWebTest.java`, `argos-server/src/test/java/io/argos/ingestion/web/GardeAdressesTest.java`, `argos-server/src/test/java/io/argos/ingestion/web/TransportEpingleTest.java`, `argos-server/src/test/java/io/argos/ingestion/web/LecteursTest.java`, `argos-server/src/test/java/io/argos/commun/securite/LimiteurDebitTest.java`, `argos-server/src/test/java/io/argos/signal/web/DeduplicationTest.java`. Commande ciblée : `mvn -B -f argos-server/pom.xml clean test -Dtest=<Classe>`, un seul Maven à la fois dans le worktree. Un renommage ou une extraction ne retire aucune assertion.

## 1. Limites de l'ajout et du débit (WEB-14, WEB-15, WEB-16)

- [ ] 1.1 Remplacer `chain/VeilleWebTest#limiteDeSourcesPersonnellesAppliquee` par le test « web14S1EtS2CinquantiemeAdmiseCinquanteEtUniemeRefusee » dans `VeilleWebTest` : 49 sources posées en base, un ajout admis (201, 50 sources), puis un ajout refusé (409 `LIMITE_SOURCES`, 50 sources, aucune requête reçue par le serveur simulé pour la seconde adresse) ; l'ajout admis est l'assertion positive appariée — couvre WEB-14-S1, WEB-14-S2 — vérification : le test passe
- [ ] 1.2 Écrire le test « web14S3SourceDEspaceNonComptee » dans `VeilleWebTest` (50 sources personnelles, ajout dans un espace administré : 201) — couvre WEB-14-S3 — vérification : le test passe
- [ ] 1.3 Écrire le test « web14S4LimitePropreAChaqueCompte » dans `VeilleWebTest` (A à 50 ; B ajoute : 201 ; la liste de B ne compte que sa source) — couvre WEB-14-S4 — vérification : le test passe
- [ ] 1.4 Écrire le test « web14S5AjoutAdmisApresUneSuppression » dans `VeilleWebTest` — couvre WEB-14-S5 — vérification : le test passe
- [ ] 1.5 Renommer `chain/VeilleWebTest#adresseDejaSuivieRefusee` en « web15S1MemeAdresseAjouteeDeuxFois » et y compter les sources du compte (une seule) — couvre WEB-15-S1 — vérification : le test passe
- [ ] 1.6 Renommer `signal/web/CollecteWebTest#uniciteSurLAdresseCanonique` en « web15S2MemeAdresseEcriteAutrement » (casse et fragment, par l'API) et écrire le test « web15S2PortParDefautRetireDeLaFormeCanonique » dans `DeduplicationTest` (le serveur simulé n'écoute pas sur le port 80) — couvre WEB-15-S2 — vérification : les deux tests passent
- [ ] 1.7 Écrire le test « web15S3MemeAdresseSuivieParUnAutreCompte » dans `VeilleWebTest` (201 pour B, corps sans identifiant de la source de A) — couvre WEB-15-S3 — vérification : le test passe
- [ ] 1.8 Écrire le test « web15S4MemeAdresseATitrePersonnelEtDansUnEspace » dans `VeilleWebTest` (201 dans l'espace, puis 409 `SOURCE_EXISTANTE` au second ajout dans l'espace) — couvre WEB-15-S4 — vérification : le test passe
- [ ] 1.9 Renommer `chain/LimiteDebitVeilleWebTest#ajoutsEtCollectesLimitesParCompte` en « web16S2S3S5S6LimiteParCompteEtLecturesLibres », sans retirer d'assertion ; ce test joue la borne avec la limite de 3 de son profil — couvre WEB-16-S2, WEB-16-S3, WEB-16-S5, WEB-16-S6 — vérification : le test passe
- [ ] 1.10 Écrire le test « web16S1EtS2DixiemeAdmiseOnziemeRefuseeALaValeurLivree » dans `LimiteurDebitTest` : limiteur construit avec la valeur par défaut lue par `ProprietesApplication.parDefaut("argos.veille-web.debit.requetes-par-minute")`, dix appels admis, le onzième refusé — couvre WEB-16-S1, WEB-16-S2 — vérification : le test passe
- [ ] 1.11 Écrire le test « web16S4ResumeIaCompteAvecLesAutresDemandes » dans `LimiteDebitVeilleWebTest` (limite atteinte par des ajouts, puis `POST /api/v1/veille-web/actualites/{id}/resume-ia` : 429, aucun appel reçu par l'IA simulée ; assertion positive appariée : sous la limite, la même demande reçoit 200) — couvre WEB-16-S4 — vérification : le test passe
- [ ] 1.12 Écrire le test « web16S7DemandeAdmiseUneMinutePlusTard » dans `LimiteurDebitTest` (horloge remplaçable : refus à 59 999 ms du plus ancien appel, admission à 60 000 ms) — couvre WEB-16-S7 — vérification : le test passe

## 2. Bornes d'un flux, d'un passage et d'une récupération (WEB-03, WEB-07, WEB-08, WEB-10, WEB-12, WEB-17 à WEB-21)

- [ ] 2.1 Renommer `ingestion/web/LecteursTest#fluxDePlusDeDixMilleElementsRefuse` en « web17S1EtS2DixMilleElementsLusDixMilleUnRefuses » et `signal/web/CollecteWebTest#fluxDeTropDElementsRefuseALAjout` en « web17S2FluxTropLongRefuseALAjout » — couvre WEB-17-S1, WEB-17-S2 — vérification : les deux tests passent
- [ ] 2.2 Écrire le test « web17S3FluxTropLongALaCollecte » dans `CollecteWebTest` (source `ACTIVE`, flux porté à 10 001 éléments, collecte : `EN_ERREUR`, motif `FLUX_TROP_LONG`, aucune actualité de plus) — couvre WEB-17-S3 — vérification : le test passe
- [ ] 2.3 Renommer `ingestion/web/LecteursTest#fluxImbriqueSurPlusDe512NiveauxRefuse` en « web18S1EtS2CinqCentDouzeNiveauxLusCinqCentTreizeRefuses » et écrire dans `CollecteWebTest` les tests « web18S2FluxTropProfondRefuseALAjout » (400 `FLUX_TROP_PROFOND`, aucune source) et « web18S3FluxTropProfondALaCollecte » — couvre WEB-18-S1, WEB-18-S2, WEB-18-S3 — vérification : les trois tests passent
- [ ] 2.4 Scinder `signal/web/CollecteWebTest#passageBorneEnNombreEtEnDuree` : test « web19S1EtS2NombreDeSourcesDUnPassage » (borne réduite à N : N sources échues toutes collectées, puis N + 1 dont la dernière reste échue, état inchangé, et collectée au passage suivant ; valeur livrée 200 lue par `ProprietesApplication.parDefaut`) — couvre WEB-19-S1, WEB-19-S2 — vérification : le test passe
- [ ] 2.5 Même scission : test « web20S1EtS2DureeDUnPassage » avec l'horloge qui avance de la classe (source atteinte à 3 min 59 s : collectée ; source atteinte à 4 min exactes : non collectée, aucune requête reçue, toujours échue) — couvre WEB-20-S1, WEB-20-S2 — vérification : le test passe
- [ ] 2.6 Renommer `ingestion/web/GardeAdressesTest#portsLimitesAuxPortsAutorises` en « web03S3PortsLimitesAuxPortsAutorises » et écrire dans `VeilleWebTest` le test « web03S3PortNonAutoriseRefuseALAjout » (400 `ADRESSE_INTERDITE`, message sans hôte, aucune source) — couvre WEB-03-S3 — vérification : les deux tests passent
- [ ] 2.7 Écrire dans `RecuperateurWebTest` les tests « web03S4CinqRedirectionsSuivies » et « web03S5SixiemeRedirectionRefusee » avec la borne livrée (5, lue par `ProprietesApplication.parDefaut`) ; `ingestion/web/RecuperateurWebTest#redirectionPubliqueSuivieEtNombreDeRedirectionsBorne` reste — couvre WEB-03-S4, WEB-03-S5 — vérification : les deux tests passent
- [ ] 2.8 Écrire dans `RecuperateurWebTest` le test « web03S6DelaiLivreDeDixSecondes » (valeur par défaut de `argos.veille-web.delai`) ; le refus `DELAI_DEPASSE` reste prouvé par `ingestion/web/RecuperateurWebTest#delaiEtTailleBornes` et `ingestion/web/RecuperateurWebTest#corpsMuetInterrompuALEcheance` — couvre WEB-03-S6 — vérification : les tests passent
- [ ] 2.9 Scinder `ingestion/web/TransportEpingleTest#certificatVerifiePourLeNomDHote` en « web07S4CertificatValidePourLeNomDHote » et « web07S5CertificatDUnAutreNomRefuse » — couvre WEB-07-S4, WEB-07-S5 — vérification : les deux tests passent
- [ ] 2.10 Scinder `api/veille/ThemeSourceWebTest#web08S4NomTropLongRefuse` en « web08S5NomDeQuaranteCaracteres » (200) et « web08S6NomDeQuaranteEtUnCaracteres » (400, thème précédent conservé) — couvre WEB-08-S4, WEB-08-S5, WEB-08-S6 — vérification : les deux tests passent, `api/veille/ThemeSourceWebTest#web08S4NomVideRefuse` reste
- [ ] 2.11 Écrire dans `RecuperateurWebTest` le test « web10S4ContenuDeHuitMebioctetsExactsAccepte » et extraire de `ingestion/web/RecuperateurWebTest#borneLivreeAccepteUnFluxVolumineux` le test « web10S5ContenuDeHuitMebioctetsEtUnOctetRefuse » — couvre WEB-10-S4, WEB-10-S5 — vérification : les deux tests passent
- [ ] 2.12 Renommer dans `ContenusEnMemoireVeilleWebTest` `contenuRenduApresUnSucces` en « web12S4ContenuRenduApresUnSucces », `contenuRenduApresUnRefusDeRecuperation` en « web12S8ContenuRenduApresUnRefusDeRecuperation » et `contenuRenduApresUneAttenteDePlaceDepassee` en « web12S9ContenuRenduFauteDePlaceDAnalyse » — couvre WEB-12-S4, WEB-12-S8, WEB-12-S9 — vérification : les trois tests passent
- [ ] 2.13 Écrire dans `CollecteWebTest` les tests « web21S1FluxDeCentElementsTousEnregistres » (ajout d'un flux de 100 articles distincts : 201, 100 actualités) et « web21S2FluxDeCentUnElementsCentEnregistres » (101 articles : 201, source `ACTIVE`, 100 actualités, le cent unième absent), la valeur livrée 100 étant lue par `ProprietesApplication.parDefaut("argos.veille-web.elements-max")` ; les deux s'apparient ; `signal/web/CollecteWebTest#lectureDUnFluxNeGardeQueSesPremiersElements` reste — couvre WEB-21-S1, WEB-21-S2 — vérification : les deux tests passent
- [ ] 2.14 Écrire dans `CollecteWebTest` le test « web21S3FluxDeCentUnElementsALaCollecte » (source `ACTIVE`, flux porté à 101 articles nouveaux, collecte : 100 actualités de plus, la cent unième absente, source `ACTIVE`) — couvre WEB-21-S3 — vérification : le test passe
- [ ] 2.15 Vérifier que `argos-server/src/test/java/io/argos/signal/web/MesureMemoireContenusWebTest.java` prouve WEB-12-S7 sans dépendre d'un rapport versionné (au plus trois contenus tenus, pas d'arrêt sur `OutOfMemoryError`) — couvre WEB-12-S7 — vérification : référence inscrite dans la matrice, aucune assertion retirée

## 3. Appelant d'un autre compte ou d'un autre espace, contenu externe (WEB-01, WEB-02, WEB-04, WEB-05, WEB-06)

- [ ] 3.1 Extraire de `chain/VeilleWebTest#sourceEspaceReserveeAuxAdministrateursEtRefusJournalise` les tests « web01S3AjoutDansLEspaceDUnAutre » (404, refus `NON_MEMBRE` journalisé, aucune requête reçue, aucune source) et « web01S4AjoutSansEtreAdministrateur » (403, refus `ROLE_INSUFFISANT` journalisé, aucune requête reçue) ; assertion positive appariée : l'ajout de l'administrateur reçoit 201 et le serveur simulé reçoit sa requête — couvre WEB-01-S3, WEB-01-S4 — vérification : les tests passent
- [ ] 3.2 Renommer `chain/VeilleWebTest#cloisonnementEnBaseSousLeRoleApplicatif` en « web01S5SourcePersonnelleInvisibleDUnAutreCompte » — couvre WEB-01-S5 — vérification : le test passe
- [ ] 3.3 Extraire de `chain/VeilleWebTest#pageSurveilleeModifieeCreeUnElementDateAvecApercu` les tests « web02S2PremiereLectureSansElement » et « web02S3PageInchangeeSansElement » — couvre WEB-02-S2, WEB-02-S3 — vérification : les trois tests passent
- [ ] 3.4 Écrire le test « web02S4CollecteDemandeeParUnAutreCompte » dans `VeilleWebTest` (404, aucune requête reçue pour la page, aucune actualité ; assertion positive appariée : la collecte du propriétaire reçoit 200) — couvre WEB-02-S4 — vérification : le test passe
- [ ] 3.5 Renommer `chain/VeilleWebTest#contenuDUneSourcePersonnelleCloisonneParCompte` en « web05S2MemeArticleDansLesSourcesDeDeuxComptes » — couvre WEB-05-S2 — vérification : le test passe
- [ ] 3.6 Extraire de `chain/VeilleWebTest#articleSurUneTechnologieUtiliseeRapprocheAVerifierSansAlerte` le test « web06S2ArticleSansTechnologieUtilisee » et écrire le test « web06S3RapprochementInvisibleHorsDeLEspace » (non-membre : 404 sur l'actualité, liste vide ; membre : 200 et un rapprochement) — couvre WEB-06-S2, WEB-06-S3 — vérification : les tests passent
- [ ] 3.7 Renommer `chain/VeilleWebTest#articlePiegeCiteCommeDonneeSansEffetSurLesImpacts` en « web04S1ArticlePiegeCiteSansEffetSurLesImpacts », sans retirer d'assertion (nature `CITATION_EXTERNE` et `fiable = false` sur le contenu et sur l'extrait du résumé, consigne citée, impacts inchangés) — couvre WEB-04-S1 — vérification : le test passe, la fiche cite le nouveau nom (tâche 4.1)

## 4. Documentation durable

- [ ] 4.1 Mettre à jour la fiche [/docs/specifications/veille-rss-web.md](/docs/specifications/veille-rss-web.md) : en-tête (ce changement, RI-10), règles métier (colonne « Exigence(s) » des lignes de la limite de sources, de l'adresse unique, du débit, des bornes d'un flux et d'un passage : WEB-14 à WEB-20 ; WEB-14, WEB-16, WEB-19 et WEB-20 en [EXIGENCE], WEB-15, WEB-17 et WEB-18 en [PROPOSITION] ; ligne nouvelle « seuls les 100 premiers éléments d'un flux sont enregistrés à l'ajout et à chaque collecte (`argos.veille-web.elements-max`) », WEB-21, [EXIGENCE], décision du porteur du projet, 2026-12-24 ; ligne du thème : 40 caractères dans l'énoncé de WEB-08), une phrase sous DF-WEB-1 pour les refus `LIMITE_SOURCES` et `SOURCE_EXISTANTE`, critères d'acceptation, tableau de traçabilité, noms de tests renommés, « Questions ouvertes » (Q-1 à Q-7 de la proposition avec leur réponse du 2026-12-24) — couvre WEB-01 à WEB-21 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 4.2 Ajouter à « Écarts constatés » de la fiche l'ordre des refus `LIMITE_SOURCES` et `SOURCE_EXISTANTE`, et la preuve manquante de WEB-21 tant que la tâche 2.13 n'est pas faite — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 4.3 Mettre à jour le registre [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de `veille-rss-web` (ce changement, en cours) et tableau « Inventaire OpenSpec » (RI-5, RI-6) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 4.4 Arc42, glossaire, diagrammes et ADR : aucune mise à jour, aucune vue n'étant dessinée et aucun terme, frontière ni décision ne changeant — vérification : relecture de arc42 §8.3 pour les valeurs 50, 10 par minute, 200, 4 minutes et 100 éléments, résultat noté ici

## 5. Vérifications d'intégration

- [ ] 5.1 Valider le changement — vérification : `openspec validate inscrire-limites-et-refus-de-la-veille-web --strict` réussit
- [ ] 5.2 Rejouer les contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` sans échec
- [ ] 5.3 Contrôler les ADR — vérification : `archgate check` sans violation, en relevant le nombre de règles exécutées (un total de 0 ne prouve rien)
- [ ] 5.4 Rejouer les classes de test touchées — vérification, agent : `mvn -B -f argos-server/pom.xml clean verify` local, décomptes de tests et de tests sautés notés ici
- [ ] 5.5 Même vérification par l'intégration continue — vérification, CI : job du serveur vert sur la pull request

## Matrice de traçabilité

Preuves existantes : « écrit » signifie présent dans le dépôt, non exécuté pour ce changement.

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| WEB-14 | WEB-14-S1, WEB-14-S2 | design.md, D1 | 1.1 | « web14S1EtS2CinquantiemeAdmiseCinquanteEtUniemeRefusee » | à écrire (refus seul écrit) |
| WEB-14 | WEB-14-S3 | design.md, « Contexte technique » | 1.2 | « web14S3SourceDEspaceNonComptee » | à écrire |
| WEB-14 | WEB-14-S4 | design.md, « Sécurité et isolation » | 1.3 | « web14S4LimitePropreAChaqueCompte » | à écrire |
| WEB-14 | WEB-14-S5 | design.md, « Contexte technique » | 1.4 | « web14S5AjoutAdmisApresUneSuppression » | à écrire |
| WEB-15 | WEB-15-S1 | design.md, D2 | 1.5 | `chain/VeilleWebTest#adresseDejaSuivieRefusee` | à renommer |
| WEB-15 | WEB-15-S2 | design.md, « Contexte technique » | 1.6 | `signal/web/CollecteWebTest#uniciteSurLAdresseCanonique` ; « web15S2PortParDefautRetireDeLaFormeCanonique » | à renommer ; à écrire |
| WEB-15 | WEB-15-S3 | design.md, « Sécurité et isolation » | 1.7 | « web15S3MemeAdresseSuivieParUnAutreCompte » | à écrire |
| WEB-15 | WEB-15-S4 | design.md, « Contexte technique » | 1.8 | « web15S4MemeAdresseATitrePersonnelEtDansUnEspace » | à écrire |
| WEB-16 | WEB-16-S1 | design.md, D3 | 1.10 | « web16S1EtS2DixiemeAdmiseOnziemeRefuseeALaValeurLivree » | à écrire |
| WEB-16 | WEB-16-S2, WEB-16-S3, WEB-16-S5, WEB-16-S6 | design.md, D3 | 1.9, 1.10 | `chain/LimiteDebitVeilleWebTest#ajoutsEtCollectesLimitesParCompte` | à renommer |
| WEB-16 | WEB-16-S4 | design.md, D3 | 1.11 | « web16S4ResumeIaCompteAvecLesAutresDemandes » | à écrire |
| WEB-16 | WEB-16-S7 | design.md, « Contexte technique » | 1.12 | « web16S7DemandeAdmiseUneMinutePlusTard » | à écrire |
| WEB-17 | WEB-17-S1, WEB-17-S2 | design.md, « Contexte technique » | 2.1 | `ingestion/web/LecteursTest#fluxDePlusDeDixMilleElementsRefuse` ; `signal/web/CollecteWebTest#fluxDeTropDElementsRefuseALAjout` | à renommer |
| WEB-17 | WEB-17-S3 | design.md, « Contexte technique » | 2.2 | « web17S3FluxTropLongALaCollecte » | à écrire |
| WEB-18 | WEB-18-S1 | design.md, « Contexte technique » | 2.3 | `ingestion/web/LecteursTest#fluxImbriqueSurPlusDe512NiveauxRefuse` | à renommer |
| WEB-18 | WEB-18-S2, WEB-18-S3 | design.md, « Contexte technique » | 2.3 | « web18S2FluxTropProfondRefuseALAjout », « web18S3FluxTropProfondALaCollecte » | à écrire |
| WEB-19 | WEB-19-S1, WEB-19-S2 | design.md, D4 | 2.4 | `signal/web/CollecteWebTest#passageBorneEnNombreEtEnDuree` | à scinder et compléter |
| WEB-20 | WEB-20-S1, WEB-20-S2 | design.md, D4 | 2.5 | `signal/web/CollecteWebTest#passageBorneEnNombreEtEnDuree` | à scinder et compléter |
| WEB-21 | WEB-21-S1, WEB-21-S2 | design.md, D6 | 2.13 | « web21S1FluxDeCentElementsTousEnregistres », « web21S2FluxDeCentUnElementsCentEnregistres » ; `signal/web/CollecteWebTest#lectureDUnFluxNeGardeQueSesPremiersElements` (150 éléments, lecture seule) | à écrire |
| WEB-21 | WEB-21-S3 | design.md, D6 | 2.14 | « web21S3FluxDeCentUnElementsALaCollecte » | à écrire |
| WEB-01 | WEB-01-S1, WEB-01-S2 | inchangés | — | `chain/VeilleWebTest#fluxAtomValideCreeLaSourceEtSesArticlesApparaissent`, `chain/VeilleWebTest#refusSansIndiceReseau` | écrit |
| WEB-01 | WEB-01-S3, WEB-01-S4 | design.md, « Sécurité et isolation » | 3.1 | `chain/VeilleWebTest#sourceEspaceReserveeAuxAdministrateursEtRefusJournalise` | à extraire et compléter |
| WEB-01 | WEB-01-S5 | design.md, « Sécurité et isolation » | 3.2 | `chain/VeilleWebTest#cloisonnementEnBaseSousLeRoleApplicatif` | à renommer |
| WEB-02 | WEB-02-S1 | inchangé | — | `chain/VeilleWebTest#pageSurveilleeModifieeCreeUnElementDateAvecApercu` | écrit |
| WEB-02 | WEB-02-S2, WEB-02-S3 | design.md, « Contexte technique » | 3.3 | `chain/VeilleWebTest#pageSurveilleeModifieeCreeUnElementDateAvecApercu` | à extraire |
| WEB-02 | WEB-02-S4 | design.md, « Sécurité et isolation » | 3.4 | « web02S4CollecteDemandeeParUnAutreCompte » | à écrire |
| WEB-03 | WEB-03-S1, WEB-03-S2 | inchangés | — | `ingestion/web/RecuperateurWebTest#adressePriveeRefuseeSansAucuneRequete`, `ingestion/web/RecuperateurWebTest#redirectionVersLaBoucleLocaleInterrompue` | écrit |
| WEB-03 | WEB-03-S3 | design.md, « Contexte technique » | 2.6 | `ingestion/web/GardeAdressesTest#portsLimitesAuxPortsAutorises` ; « web03S3PortNonAutoriseRefuseALAjout » | à renommer ; à écrire |
| WEB-03 | WEB-03-S4, WEB-03-S5 | design.md, « Contexte technique » | 2.7 | « web03S4CinqRedirectionsSuivies », « web03S5SixiemeRedirectionRefusee » | à écrire |
| WEB-03 | WEB-03-S6 | design.md, « Contexte technique » | 2.8 | `ingestion/web/RecuperateurWebTest#delaiEtTailleBornes` ; « web03S6DelaiLivreDeDixSecondes » | écrit ; à écrire |
| WEB-04 | WEB-04-S1 | design.md, D7 | 3.7 | `chain/VeilleWebTest#articlePiegeCiteCommeDonneeSansEffetSurLesImpacts` | à renommer |
| WEB-05 | WEB-05-S1 | inchangé | — | `signal/web/DeduplicationTest#memeArticleDansDeuxFluxAMemeEmpreinte`, `chain/ParcoursVeilleWebTest#parcoursVeilleWeb` | écrit |
| WEB-05 | WEB-05-S2 | design.md, « Sécurité et isolation » | 3.5 | `chain/VeilleWebTest#contenuDUneSourcePersonnelleCloisonneParCompte` | à renommer |
| WEB-06 | WEB-06-S1 | inchangé | — | `chain/VeilleWebTest#articleSurUneTechnologieUtiliseeRapprocheAVerifierSansAlerte` | écrit |
| WEB-06 | WEB-06-S2 | design.md, « Contexte technique » | 3.6 | `chain/VeilleWebTest#articleSurUneTechnologieUtiliseeRapprocheAVerifierSansAlerte` | à extraire |
| WEB-06 | WEB-06-S3 | design.md, « Sécurité et isolation » | 3.6 | « web06S3RapprochementInvisibleHorsDeLEspace » | à écrire |
| WEB-07 | WEB-07-S1 à WEB-07-S3 | inchangés | — | `ingestion/web/RecuperateurWebTest#rebindingVersLaBoucleLocaleSansEffet`, `ingestion/web/RecuperateurWebTest#rebindingApresRedirectionSansEffet`, `ingestion/web/RecuperateurWebTest#redirectionResolueVersUneAdressePriveeInterrompue` | écrit |
| WEB-07 | WEB-07-S4, WEB-07-S5 | design.md, D5 | 2.9 | `ingestion/web/TransportEpingleTest#certificatVerifiePourLeNomDHote` | à scinder |
| WEB-08 | WEB-08-S1 à WEB-08-S4 | inchangés | — | `api/veille/ThemeSourceWebTest#web08S1RangerUneSource`, `api/veille/ThemeSourceWebTest#web08S2RoleInsuffisant`, `api/veille/ThemeSourceWebTest#web08S3SourceHorsDePortee`, `api/veille/ThemeSourceWebTest#web08S4NomVideRefuse` | écrit |
| WEB-08 | WEB-08-S5, WEB-08-S6 | design.md, « Contexte technique » | 2.10 | `api/veille/ThemeSourceWebTest#web08S4NomTropLongRefuse` | à scinder |
| WEB-10 | WEB-10-S1 à WEB-10-S3 | inchangés | — | `argos-server/src/test/java/io/argos/ingestion/web/ContenuVolumineuxTest.java` ; `signal/web/CollecteWebTest#collecteDUnContenuGzipTropVolumineuxLaissePasserLaSourceEnErreurDeTaille`, `signal/web/CollecteWebTest#ajoutDUnContenuGzipTropVolumineuxRefuseSansCreerDeSource` | écrit |
| WEB-10 | WEB-10-S4 | design.md, « Contexte technique » | 2.11 | « web10S4ContenuDeHuitMebioctetsExactsAccepte » | à écrire |
| WEB-10 | WEB-10-S5 | design.md, « Contexte technique » | 2.11 | `ingestion/web/RecuperateurWebTest#borneLivreeAccepteUnFluxVolumineux` | à extraire |
| WEB-12 | WEB-12-S1 à WEB-12-S3, WEB-12-S5, WEB-12-S6 | inchangés | — | `argos-server/src/test/java/io/argos/signal/web/ContenusEnMemoireVeilleWebTest.java` ; `entites/CollecteEntitesTest#sansContenuWebLibreLeFluxNEstPasRecupere` | écrit |
| WEB-12 | WEB-12-S7 | design.md, « Contexte technique » | 2.15 | `argos-server/src/test/java/io/argos/signal/web/MesureMemoireContenusWebTest.java` | écrit |
| WEB-12 | WEB-12-S4 | design.md, D5 | 2.12 | `signal/web/ContenusEnMemoireVeilleWebTest#contenuRenduApresUnSucces` | à renommer |
| WEB-12 | WEB-12-S8 | design.md, D5 | 2.12 | `signal/web/ContenusEnMemoireVeilleWebTest#contenuRenduApresUnRefusDeRecuperation` | à renommer |
| WEB-12 | WEB-12-S9 | design.md, D5 | 2.12 | `signal/web/ContenusEnMemoireVeilleWebTest#contenuRenduApresUneAttenteDePlaceDepassee` | à renommer |

## Workflow follow-up

- Q-1 à Q-7 de la proposition sont répondues (2026-12-24) : aucune question à poser.
- WEB-15, WEB-17 et WEB-18 gardent le statut [PROPOSITION] : les basculer en [EXIGENCE], dans le delta et dans la fiche, quand leurs tests sont écrits et verts et que le porteur les a validées.
- Ouvrir le changement ultérieur qui scinde WEB-03 (Q-3), après vérification du comportement du client HTTP à 32 768 octets d'en-têtes exacts.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive inscrire-limites-et-refus-de-la-veille-web`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/inscrire-limites-et-refus-de-la-veille-web/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
