# Tâches : inscrire la cadence et les refus de l'activité des projets

Parties touchées : Veilles spécialisées (`projectintel`), Surfaces (`api`) et Socle du serveur (`commun`), par leurs tests seulement, et documentation durable. Aucun code de production n'est modifié : chaque test ci-dessous doit passer dès son écriture ; un test qui échoue révèle un écart entre le code et la spec, à consigner dans la fiche (« Écarts constatés ») sans adapter ni l'exigence ni le test.

Fichiers de test : `argos-server/src/test/java/io/argos/projectintel/ActiviteProjetsTest.java`, `argos-server/src/test/java/io/argos/projectintel/CollecteImmediateTest.java`, `argos-server/src/test/java/io/argos/projectintel/PurgeActiviteTest.java` et `argos-server/src/test/java/io/argos/commun/securite/LimiteurDebitTest.java`. Commande ciblée d'un groupe : `mvn -B -f argos-server/pom.xml clean verify -Dit.test=<Classe>`, un seul Maven à la fois dans le worktree.

## 1. Consultation, synthèse et issues de la collecte immédiate (PIN-01, PIN-04, PIN-06)

- [ ] 1.1 Extraire de `projectintel/ActiviteProjetsTest#cloisonnementSousArgosAppEtRefusJournalise` les assertions de l'activité vue d'un autre espace (404, refus `NON_MEMBRE`) dans un test « pin01S2AppelantDUnAutreEspace », avec l'assertion positive appariée : un membre de l'espace obtient les compteurs ; la méthode d'origine garde le contrôle sous `argos_app` — couvre PIN-01-S2 — vérification : les deux tests passent
- [ ] 1.2 Écrire dans `ActiviteProjetsTest` le test « pin01S3PeriodeAuxBornes » (`jours=1` et `jours=397` : 200, `periode.jours` égal à 1 puis à 397) — couvre PIN-01-S3 — vérification : le test passe
- [ ] 1.3 Écrire dans `ActiviteProjetsTest` le test « pin01S4PeriodeHorsBornes » (`jours=0` et `jours=398` : 400 `PERIODE_INVALIDE`) ; il s'apparie à 1.2, qui prouve que le même montage répond 200 aux bornes — couvre PIN-01-S4 — vérification : le test passe
- [ ] 1.4 Extraire de `projectintel/ActiviteProjetsTest#pin04S1SyntheseMarqueeEtFondeeSurLesIndicateurs` quatre tests « pin04S2AucuneCollecteReussie », « pin04S3TexteFondeSurUnChiffreAbsent », « pin04S4ModeleIndisponible » et « pin04S5PlafondAtteint », sans retirer d'assertion ; PIN-04-S1 garde l'état `DISPONIBLE`, qui prouve que la synthèse simulée répond — couvre PIN-04-S2 à PIN-04-S5 — vérification : les cinq tests passent
- [ ] 1.5 Écrire dans `ActiviteProjetsTest` le test « pin04S6SyntheseVueDUnAutreEspace » (404, aucune demande reçue par la synthèse simulée), à partir de l'assertion 404 de `cloisonnementSousArgosAppEtRefusJournalise` — couvre PIN-04-S6 — vérification : le test passe
- [ ] 1.6 Écrire dans `CollecteImmediateTest` le test « pin06S4QuotaEpuiseALaDemande » : collecte réussie, puis forge simulée en quota épuisé, `POST` de la collecte par un contributeur (200, `REPORTEE_QUOTA`), puis consultation (état `REPORTEE_QUOTA`, compteurs et date de dernière mise à jour inchangés) — couvre PIN-06-S4 — vérification : le test passe
- [ ] 1.7 Écrire dans `CollecteImmediateTest` le test « pin06S5ErreurDeForgeALaDemande » : même montage, forge simulée en erreur 500 (200, `ECHEC`, motif sans jeton, compteurs et date inchangés) — couvre PIN-06-S5 — vérification : le test passe
- [ ] 1.8 Écrire dans `CollecteImmediateTest` le test « pin06S6ProjetInexistant » (404 pour un identifiant aléatoire, aucune requête reçue par la forge simulée) ; assertion positive appariée : `projectintel/CollecteImmediateTest#pin06S1CollecteDUnProjetDoteDUnDepot` prouve que la forge simulée reçoit les requêtes d'une collecte admise — couvre PIN-06-S6 — vérification : le test passe

## 2. Débits, conservation et reprise de la collecte planifiée (PIN-08 à PIN-11)

- [ ] 2.1 Créer dans `argos-server/src/test/java/io/argos/projectintel/` la classe de test « DebitCollecteImmediateTest », avec un profil de test qui règle `argos.forges.debit.requetes-par-minute` à 6, sur le modèle de `argos-server/src/test/java/io/argos/chain/BornesImportsTest.java`, et y écrire « pin08S1SixiemeCollecteAdmise » (cinq collectes dont une d'issue `SANS_DEPOT`, puis une sixième : 200) — couvre PIN-08-S1 — vérification : le test passe
- [ ] 2.2 Écrire dans la même classe « pin08S2SeptiemeCollecteRefusee » : 429 `LIMITE_DEBIT`, `Retry-After: 60`, aucune requête de plus vers la forge simulée, ligne `activite_collecte` inchangée, une ligne `LIMITE_DEBIT` dans `refus_acces` ; il s'apparie à 2.1 — couvre PIN-08-S2 — vérification : le test passe
- [ ] 2.3 Écrire « pin08S3DebitParCompte » (second contributeur du même espace, même projet : 200) — couvre PIN-08-S3 — vérification : le test passe
- [ ] 2.4 Écrire « pin08S4ProjetsConfondus » (six collectes sur trois projets, septième sur un quatrième : 429) — couvre PIN-08-S4 — vérification : le test passe
- [ ] 2.5 Écrire « pin08S6LecteurOuAutreEspaceSansConsommation » : sept demandes d'un lecteur (403 à chaque fois) et sept d'un utilisateur d'un autre espace (404 à chaque fois) ; assertion positive appariée : 2.2 prouve que la septième demande d'un contributeur reçoit 429 — couvre PIN-08-S6 — vérification : le test passe
- [ ] 2.6 Écrire « pin08S7CompteurDistinctDesImports » (six imports manuels d'une SBOM par un contributeur, puis une collecte immédiate : 200) — couvre PIN-08-S7 — vérification : le test passe
- [ ] 2.7 Compléter `commun/securite/LimiteurDebitTest#fenetreGlissante` par un test « pin08S5DebitRetrouveApresUneMinute » : limite de 6, septième appel refusé à 59 999 ms du premier, admis à 60 000 ms — couvre PIN-08-S5 — vérification : le test passe
- [ ] 2.8 Renommer `projectintel/ActiviteProjetsTest#purgeDeLHistoriqueAuDelaDeTreizeMois` en « pin09S1AS4HistoriqueConserveTreizeMois », sans retirer d'assertion (compteur du 16 octobre 2025 conservé, celui du 15 supprimé, jalons, premier jour couvert, purge rejouée) — couvre PIN-09-S1 à PIN-09-S4 — vérification : le test passe, la fiche cite le nouveau nom (tâche 3.1)
- [ ] 2.9 Vérifier que `projectintel/PurgeActiviteTest#conservationDeTreizeMoisJusquAMinuitDuJourLimiteAParis` garde sa preuve de la limite des jalons (minuit du jour limite, fuseau commun) — couvre PIN-09-S3 — vérification : référence inscrite dans la matrice, aucune assertion retirée
- [ ] 2.10 Créer dans `argos-server/src/test/java/io/argos/projectintel/` la classe de test « DebitSyntheseActiviteTest », avec un profil de test qui règle `argos.activite.synthese.debit.requetes-par-minute` à 10, sur le modèle de `argos-server/src/test/java/io/argos/chain/BornesImportsTest.java`, et y écrire « pin10S1DixiemeSyntheseAdmise » (neuf demandes dont une d'état `SANS_DONNEES`, puis une dixième : 200) et « pin10S2OnziemeSyntheseRefusee » (429 `LIMITE_DEBIT`, `Retry-After: 60`, aucune demande de plus reçue par la synthèse simulée, une ligne `LIMITE_DEBIT` dans `refus_acces`) ; les deux s'apparient — couvre PIN-10-S1, PIN-10-S2 — vérification : les deux tests passent
- [ ] 2.11 Écrire dans la même classe « pin10S3DebitParCompte » (second membre du même espace, même projet : 200) et « pin10S4ProjetsConfondus » (dix demandes sur trois projets, onzième sur un quatrième : 429) — couvre PIN-10-S3, PIN-10-S4 — vérification : les deux tests passent
- [ ] 2.12 Écrire « pin10S6AutreEspaceOuPeriodeHorsBornesSansConsommation » : onze demandes d'un utilisateur d'un autre espace (404 à chaque fois) et onze demandes d'un membre avec `jours=0` (400 `PERIODE_INVALIDE` à chaque fois), puis une demande valide du même membre : 200 ; assertion positive appariée : 2.10 prouve que la onzième demande valide reçoit 429 — couvre PIN-10-S6 — vérification : le test passe
- [ ] 2.13 Écrire « pin10S7CompteurDistinctDesCollectes » (dix synthèses par un contributeur, puis une collecte immédiate : 200), et ajouter à `LimiteurDebitTest` le test « pin10S5DebitRetrouveApresUneMinute » (limite de 10, onzième appel refusé à 59 999 ms du premier, admis à 60 000 ms) — couvre PIN-10-S5, PIN-10-S7 — vérification : les deux tests passent
- [ ] 2.14 Renommer `projectintel/ActiviteProjetsTest#projetEnErreurImprevueNInterromptPasLePassage` en « pin11S1ErreurImprevuePourUnProjet » et y ajouter, sans retirer d'assertion, que la ligne `activite_collecte` du projet fautif (état et prochaine collecte) est la même avant et après le passage — couvre PIN-11-S1 — vérification : le test passe
- [ ] 2.15 Écrire dans `ActiviteProjetsTest` le test « pin11S2RepriseAuPassageSuivant » : même montage, puis second passage une heure plus tard sans la doublure fautive : projet collecté, état `A_JOUR` ; il s'apparie à 2.14 — couvre PIN-11-S2 — vérification : le test passe
- [ ] 2.16 Écrire dans `ActiviteProjetsTest` le test « pin11S3PanneDAccesAuxDonnees » : doublure qui lève `ErreurBase` à la lecture du dépôt d'un projet : un échec compté, aucune erreur imprévue retenue, ligne `activite_collecte` inchangée, puis deux passages de suite qui reprennent le projet ; assertion positive appariée : un projet sain du même passage est collecté — couvre PIN-11-S3 — vérification : le test passe

## 3. Documentation durable

- [ ] 3.1 Mettre à jour la fiche [/docs/specifications/activite-projets.md](/docs/specifications/activite-projets.md) : en-tête (ce changement, RI-10), règles métier (lignes PIN-08 à PIN-11, en [EXIGENCE]), droits d'accès (limite des synthèses portée par PIN-10), critères d'acceptation, tableau de traçabilité, noms de tests renommés ; dans « Écarts constatés », retirer l'écart de la limite de collecte sans exigence et la mention « sans réponse du porteur » du rôle de contributeur (confirmé, décision du porteur du projet, 2026-12-24), et consigner que la borne de 397 jours de la période consultable est une constante qui ne suit pas le réglage `argos.activite.conservation-mois`, valeur voulue (même décision), ainsi que le réglage de débit commun avec INV-16 ; dans « Questions ouvertes », Q-1 à Q-6 de la proposition avec leur réponse — couvre PIN-01, PIN-04, PIN-06, PIN-08 à PIN-11 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.2 Corriger l'explication de DF-PIN-2 dans la fiche : la limite de 6 collectes par minute et par compte est portée par PIN-08 ; ajouter PIN-08 à la ligne « Exigences » du diagramme, et PIN-11 à celle de DF-PIN-3 (panne sans écriture de la collecte planifiée) — couvre PIN-08, PIN-11 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.3 Mettre à jour le registre [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de `activite-projets` (ce changement, en cours) et tableau « Inventaire OpenSpec » (RI-5, RI-6) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.4 Arc42, glossaire, diagrammes et ADR : aucune mise à jour, aucune vue n'étant dessinée et aucun terme, frontière ni décision ne changeant — vérification : relecture de arc42 §6.2 et §8.5 pour la collecte de l'activité et la reprise après une erreur imprévue (PIN-11), résultat noté ici

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate inscrire-cadence-et-refus-de-l-activite-des-projets --strict` réussit
- [ ] 4.2 Rejouer les contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` sans échec
- [ ] 4.3 Contrôler les ADR — vérification : `archgate check` sans violation, en relevant le nombre de règles exécutées (un total de 0 ne prouve rien)
- [ ] 4.4 Rejouer les classes de test touchées — vérification, agent : `mvn -B -f argos-server/pom.xml clean verify` local, décomptes de tests et de tests sautés notés ici
- [ ] 4.5 Même vérification par l'intégration continue — vérification, CI : job du serveur vert sur la pull request

## Matrice de traçabilité

Preuves existantes : « écrit » signifie présent dans le dépôt, non exécuté pour ce changement.

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PIN-01 | PIN-01-S1 | inchangé | — | `projectintel/ActiviteProjetsTest#pin01S1ProjetReliéGithubIndicateursSur30Jours` | écrit |
| PIN-01 | PIN-01-S2 | design.md, « Sécurité et isolation » | 1.1 | « pin01S2AppelantDUnAutreEspace » | à renommer |
| PIN-01 | PIN-01-S3 | design.md, « Contexte technique » | 1.2 | « pin01S3PeriodeAuxBornes » | à écrire |
| PIN-01 | PIN-01-S4 | design.md, « Contexte technique » | 1.3 | « pin01S4PeriodeHorsBornes » | à écrire |
| PIN-04 | PIN-04-S1 | inchangé | — | `projectintel/ActiviteProjetsTest#pin04S1SyntheseMarqueeEtFondeeSurLesIndicateurs` | écrit |
| PIN-04 | PIN-04-S2 | design.md, « Contexte technique » | 1.4 | « pin04S2AucuneCollecteReussie » | à renommer |
| PIN-04 | PIN-04-S3 | design.md, « Contexte technique » | 1.4 | « pin04S3TexteFondeSurUnChiffreAbsent » | à renommer |
| PIN-04 | PIN-04-S4 | design.md, « Contexte technique » | 1.4 | « pin04S4ModeleIndisponible » | à renommer |
| PIN-04 | PIN-04-S5 | design.md, « Contexte technique » | 1.4 | « pin04S5PlafondAtteint » | à renommer |
| PIN-04 | PIN-04-S6 | design.md, « Sécurité et isolation » | 1.5 | « pin04S6SyntheseVueDUnAutreEspace » | à renommer et compléter |
| PIN-06 | PIN-06-S1 à PIN-06-S3 | inchangés | — | `projectintel/CollecteImmediateTest` (`pin06S1CollecteDUnProjetDoteDUnDepot`, `pin06S2ProjetSansDepot`, `pin06S3LecteurOuNonMembre`) | écrit |
| PIN-06 | PIN-06-S4 | design.md, « Contexte technique » | 1.6 | « pin06S4QuotaEpuiseALaDemande » | à écrire |
| PIN-06 | PIN-06-S5 | design.md, « Contexte technique » | 1.7 | « pin06S5ErreurDeForgeALaDemande » | à écrire |
| PIN-06 | PIN-06-S6 | design.md, « Contexte technique » | 1.8 | « pin06S6ProjetInexistant » | à écrire |
| PIN-08 | PIN-08-S1 | design.md, D1 | 2.1 | « pin08S1SixiemeCollecteAdmise » | à écrire |
| PIN-08 | PIN-08-S2 | design.md, D1 | 2.2 | « pin08S2SeptiemeCollecteRefusee » | à écrire |
| PIN-08 | PIN-08-S3 | design.md, « Contexte technique » | 2.3 | « pin08S3DebitParCompte » | à écrire |
| PIN-08 | PIN-08-S4 | design.md, « Contexte technique » | 2.4 | « pin08S4ProjetsConfondus » | à écrire |
| PIN-08 | PIN-08-S5 | design.md, « Risques » | 2.7 | « pin08S5DebitRetrouveApresUneMinute » ; `commun/securite/LimiteurDebitTest#fenetreGlissante` | à compléter |
| PIN-08 | PIN-08-S6 | design.md, « Sécurité et isolation » | 2.5 | « pin08S6LecteurOuAutreEspaceSansConsommation » | à écrire |
| PIN-08 | PIN-08-S7 | design.md, « Contexte technique » | 2.6 | « pin08S7CompteurDistinctDesImports » | à écrire |
| PIN-09 | PIN-09-S1, PIN-09-S2, PIN-09-S4 | design.md, D2 | 2.8 | `projectintel/ActiviteProjetsTest#purgeDeLHistoriqueAuDelaDeTreizeMois` | à renommer |
| PIN-09 | PIN-09-S3 | design.md, D2 | 2.8, 2.9 | `projectintel/ActiviteProjetsTest#purgeDeLHistoriqueAuDelaDeTreizeMois`, `projectintel/PurgeActiviteTest#conservationDeTreizeMoisJusquAMinuitDuJourLimiteAParis` | à renommer |
| PIN-10 | PIN-10-S1, PIN-10-S2 | design.md, D4 | 2.10 | « pin10S1DixiemeSyntheseAdmise », « pin10S2OnziemeSyntheseRefusee » | à écrire |
| PIN-10 | PIN-10-S3, PIN-10-S4 | design.md, « Contexte technique » | 2.11 | « pin10S3DebitParCompte », « pin10S4ProjetsConfondus » | à écrire |
| PIN-10 | PIN-10-S5, PIN-10-S7 | design.md, D4 | 2.13 | « pin10S5DebitRetrouveApresUneMinute », « pin10S7CompteurDistinctDesCollectes » | à écrire |
| PIN-10 | PIN-10-S6 | design.md, « Sécurité et isolation » | 2.12 | « pin10S6AutreEspaceOuPeriodeHorsBornesSansConsommation » | à écrire |
| PIN-11 | PIN-11-S1 | design.md, D5 | 2.14 | `projectintel/ActiviteProjetsTest#projetEnErreurImprevueNInterromptPasLePassage` | à renommer et compléter |
| PIN-11 | PIN-11-S2 | design.md, D5 | 2.15 | « pin11S2RepriseAuPassageSuivant » | à écrire |
| PIN-11 | PIN-11-S3 | design.md, D5 | 2.16 | « pin11S3PanneDAccesAuxDonnees » | à écrire |

## Workflow follow-up

- Q-1 à Q-6 de la proposition sont répondues (2026-12-24) : aucune question à poser.
- Ouvrir le changement ultérieur qui scinde PIN-02 et PIN-05 (Q-4).
- Si un test du groupe 1 ou 2 échoue, consigner l'écart dans la fiche et le signaler au porteur avant toute correction du code.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive inscrire-cadence-et-refus-de-l-activite-des-projets`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/inscrire-cadence-et-refus-de-l-activite-des-projets/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
