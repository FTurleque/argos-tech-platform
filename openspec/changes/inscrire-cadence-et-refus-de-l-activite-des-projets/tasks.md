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

## 2. Débit des collectes immédiates et conservation (PIN-08, PIN-09)

- [ ] 2.1 Créer dans `argos-server/src/test/java/io/argos/projectintel/` la classe de test « DebitCollecteImmediateTest », avec un profil de test qui règle `argos.forges.debit.requetes-par-minute` à 6, sur le modèle de `argos-server/src/test/java/io/argos/chain/BornesImportsTest.java`, et y écrire « pin08S1SixiemeCollecteAdmise » (cinq collectes dont une d'issue `SANS_DEPOT`, puis une sixième : 200) — couvre PIN-08-S1 — vérification : le test passe
- [ ] 2.2 Écrire dans la même classe « pin08S2SeptiemeCollecteRefusee » : 429 `LIMITE_DEBIT`, `Retry-After: 60`, aucune requête de plus vers la forge simulée, ligne `activite_collecte` inchangée, une ligne `LIMITE_DEBIT` dans `refus_acces` ; il s'apparie à 2.1 — couvre PIN-08-S2 — vérification : le test passe
- [ ] 2.3 Écrire « pin08S3DebitParCompte » (second contributeur du même espace, même projet : 200) — couvre PIN-08-S3 — vérification : le test passe
- [ ] 2.4 Écrire « pin08S4ProjetsConfondus » (six collectes sur trois projets, septième sur un quatrième : 429) — couvre PIN-08-S4 — vérification : le test passe
- [ ] 2.5 Écrire « pin08S6LecteurOuAutreEspaceSansConsommation » : sept demandes d'un lecteur (403 à chaque fois) et sept d'un utilisateur d'un autre espace (404 à chaque fois) ; assertion positive appariée : 2.2 prouve que la septième demande d'un contributeur reçoit 429 — couvre PIN-08-S6 — vérification : le test passe
- [ ] 2.6 Écrire « pin08S7CompteurDistinctDesImports » (six imports manuels d'une SBOM par un contributeur, puis une collecte immédiate : 200) — couvre PIN-08-S7 — vérification : le test passe
- [ ] 2.7 Compléter `commun/securite/LimiteurDebitTest#fenetreGlissante` par un test « pin08S5DebitRetrouveApresUneMinute » : limite de 6, septième appel refusé à 59 999 ms du premier, admis à 60 000 ms — couvre PIN-08-S5 — vérification : le test passe
- [ ] 2.8 Renommer `projectintel/ActiviteProjetsTest#purgeDeLHistoriqueAuDelaDeTreizeMois` en « pin09S1AS4HistoriqueConserveTreizeMois », sans retirer d'assertion (compteur du 16 octobre 2025 conservé, celui du 15 supprimé, jalons, premier jour couvert, purge rejouée) — couvre PIN-09-S1 à PIN-09-S4 — vérification : le test passe, la fiche cite le nouveau nom (tâche 3.1)
- [ ] 2.9 Vérifier que `projectintel/PurgeActiviteTest#conservationDeTreizeMoisJusquAMinuitDuJourLimiteAParis` garde sa preuve de la limite des jalons (minuit du jour limite, fuseau commun) — couvre PIN-09-S3 — vérification : référence inscrite dans la matrice, aucune assertion retirée

## 3. Documentation durable

- [ ] 3.1 Mettre à jour la fiche [/docs/specifications/activite-projets.md](/docs/specifications/activite-projets.md) : en-tête (ce changement, RI-10), règles métier (lignes PIN-08 et PIN-09), droits d'accès, critères d'acceptation, tableau de traçabilité, noms de tests renommés ; dans « Écarts constatés », retirer l'écart de la limite de collecte sans exigence, et consigner la reprise horaire de la collecte planifiée (Q-1), la limite des synthèses (Q-2), le réglage partagé avec INV-16 (Q-3) et la borne de 397 jours indépendante du réglage de conservation (Q-5) — couvre PIN-01, PIN-04, PIN-06, PIN-08, PIN-09 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.2 Corriger l'explication de DF-PIN-2 dans la fiche : la limite de 6 collectes par minute et par compte est portée par PIN-08 ; ajouter PIN-08 à la ligne « Exigences » du diagramme — couvre PIN-08 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.3 Mettre à jour le registre [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de `activite-projets` (ce changement, en cours) et tableau « Inventaire OpenSpec » (RI-5, RI-6) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.4 Arc42, glossaire, diagrammes et ADR : aucune mise à jour, aucune vue n'étant dessinée et aucun terme, frontière ni décision ne changeant — vérification : relecture de arc42 §6.2 et §8.5 pour la collecte de l'activité, résultat noté ici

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

## Workflow follow-up

- Poser Q-1 à Q-5 de la proposition au porteur du projet ; Q-6 rappelle une question déjà ouverte dans la fiche.
- Si un test du groupe 1 ou 2 échoue, consigner l'écart dans la fiche et le signaler au porteur avant toute correction du code.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive inscrire-cadence-et-refus-de-l-activite-des-projets`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/inscrire-cadence-et-refus-de-l-activite-des-projets/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
