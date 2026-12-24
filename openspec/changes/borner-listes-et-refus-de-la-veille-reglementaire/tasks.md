# Tâches : borner les listes et écrire les refus de la veille réglementaire

Parties touchées : Veilles spécialisées et Catalogue et profils (tests de `argos-server`), documentation durable. Aucun code de production n'est modifié : chaque test ci-dessous doit passer dès son écriture ; un test qui échoue révèle un écart entre le code et la spec, à consigner dans la fiche (« Écarts constatés ») sans adapter ni l'exigence ni le test.

Fichiers de test existants : `argos-server/src/test/java/io/argos/chain/VeilleReglementaireTest.java` (734 lignes) et `argos-server/src/test/java/io/argos/regintel/CollecteReglementaireTest.java` (application démarrée, base réelle, jetons réels, archives simulées). Les tests nouveaux de l'API vont dans une classe à créer, « RefusVeilleReglementaireTest », dans le dossier `argos-server/src/test/java/io/argos/chain/`, pour garder chaque fichier de test sous 800 lignes. Commande ciblée d'un groupe : `mvn -B -f argos-server/pom.xml clean verify -Dit.test=<Classe>`, un seul Maven à la fois dans le worktree.

## 1. Fiches : décision, suivi et calendrier (REG-05, REG-06, REG-07, REG-11, REG-15)

- [ ] 1.1 Écrire dans « RefusVeilleReglementaireTest » le test « reg05S3MembreDUnAutreEspace » : lecture d'une fiche validée et d'une fiche en attente, puis validation demandée, par un non-membre : 404 chaque fois, lignes `NON_MEMBRE` dans `refus_acces`, fiche toujours en attente ; assertion positive appariée : l'experte lit les deux fiches — couvre REG-05-S3 — vérification : le test passe
- [ ] 1.2 Extraire de `chain/VeilleReglementaireTest#reg05S1Reg05S2CorrectionValidationHistoriqueEtVisibilite` la correction refusée d'une fiche validée dans un test « reg05S4FicheDejaDecidee », et y ajouter la validation et le rejet (409 `FICHE_DECIDEE`), sur une fiche validée puis sur une fiche rejetée, avec l'historique inchangé — couvre REG-05-S4 — vérification : les deux tests passent, REG-05-S1 garde ses assertions
- [ ] 1.3 Écrire le test « reg05S5MembreNonExpertEtFicheEnAttente » : lecture puis validation par un membre non expert : 404 ; assertion positive appariée : le même membre lit la fiche une fois validée — couvre REG-05-S5 — vérification : le test passe
- [ ] 1.4 Écrire le test « reg06S3FicheNonValidee » (experte, fiche en attente, transition vers `IMPACT_PRODUIT` : 409 `TRANSITION_REFUSEE`, suivi `NOUVEAU`) — couvre REG-06-S3 — vérification : le test passe
- [ ] 1.5 Extraire de `chain/VeilleReglementaireTest#reg06Reg08S1CycleDeVieEtDemandeDEvolution` l'état inconnu dans un test « reg06S4EtatDemandeInconnu », en ajoutant l'assertion du code `ETAT_INCONNU` et de l'état inchangé — couvre REG-06-S4 — vérification : les deux tests passent
- [ ] 1.6 Extraire de `chain/VeilleReglementaireTest#reg05S1Reg05S2CorrectionValidationHistoriqueEtVisibilite` la transition demandée par un membre non expert dans un test « reg06S5MembreNonExpert » (403, ligne `ROLE_INSUFFISANT` dans `refus_acces`, état inchangé) — couvre REG-06-S5 — vérification : les deux tests passent
- [ ] 1.7 Écrire le test « reg06S6MembreDUnAutreEspace » (404, état inchangé) ; assertion positive appariée : l'experte obtient la transition — couvre REG-06-S6 — vérification : le test passe
- [ ] 1.8 Extraire de `chain/VeilleReglementaireTest#dictionnaireReserveALAdministrateurEtExpertsMembres` la lecture des jours de rappel d'un espace jamais réglé dans un test « reg07S2JoursDeRappelParDefaut » (90, 30, 7) — couvre REG-07-S2 — vérification : les deux tests passent
- [ ] 1.9 Écrire les tests « reg11S5TailleDePageALaBorne » (`size=200` : 200 fiches, `size` = 200, `total` = 260) et « reg11S6TailleDePageAuDelaDeLaBorne » (`size=201` : 200 fiches, `size` = 200), sur le jeu de 260 fiches de `chain/VeilleReglementaireTest#reg11S1EtS3CalendrierAuDelaDe200Fiches` — couvre REG-11-S5, REG-11-S6 — vérification : les tests passent
- [ ] 1.10 Écrire le test « reg11S7EspaceDUnAutreUtilisateur » (`espace=E` par un non-membre : 404) ; assertion positive appariée : un membre de E obtient une page non vide — couvre REG-11-S7 — vérification : le test passe
- [ ] 1.11 Extraire de `chain/VeilleReglementaireTest#reg06Reg08S1CycleDeVieEtDemandeDEvolution` un test « reg15S1EtS2SpecifieExigeUneDemande » : sans demande 409 `DEMANDE_EVOLUTION_REQUISE`, état et historique inchangés ; avec demande, état `SPECIFIE` et transition historisée — couvre REG-15-S1, REG-15-S2 — vérification : les deux tests passent ; la règle du module reste prouvée par `regintel/QualificationEtDatesTest#reg06S2TransitionInvalide`
- [ ] 1.12 Écrire le test « reg15S3MembreDUnAutreEspace » (fiche « impact produit » sans demande, non-membre : 404 et non 409) — couvre REG-15-S3 — vérification : le test passe

## 2. Dictionnaire, rappels et collecte (REG-16 à REG-20, REG-01)

- [ ] 2.1 Écrire dans « RefusVeilleReglementaireTest » les tests « reg16S1CentiemeDomaine », « reg16S2CentUniemeDomaine » (400 `DONNEE_INVALIDE`, attribut `code`, 100 domaines en base) et « reg16S3LibelleModifieALaBorne », les domaines antérieurs étant posés par la base de test — couvre REG-16-S1, REG-16-S2, REG-16-S3 — vérification : les tests passent
- [ ] 2.2 Extraire de `chain/VeilleReglementaireTest#dictionnaireReserveALAdministrateurEtExpertsMembres` la création refusée à un contributeur dans un test « reg16S4MembreNonAdministrateur » (403, refus journalisé, aucun domaine créé), et écrire « reg16S5AdministrateurDUnAutreEspace » (404, aucun domaine créé) — couvre REG-16-S4, REG-16-S5 — vérification : les tests passent
- [ ] 2.3 Écrire les tests « reg17S1DeuxCentsRegles », « reg17S2DeuxCentUneRegles » (400, attribut `regles`, règle antérieure conservée) et « reg17S3AdministrateurDUnAutreEspace » (404) — couvre REG-17-S1, REG-17-S2, REG-17-S3 — vérification : les tests passent ; la règle du module reste prouvée par `catalog/dictionnaire/ValidationReglesTest#listeAbsenteOuAuDelaDuMaximumRefusee`
- [ ] 2.4 Écrire les tests « reg18S1CinquanteExperts » (50 membres contributeurs posés par la base de test), « reg18S2CinquanteEtUnComptes » (400, attribut `comptes`, experte antérieure conservée) et « reg18S3AdministrateurDUnAutreEspace » (404) — couvre REG-18-S1, REG-18-S2, REG-18-S3 — vérification : les tests passent
- [ ] 2.5 Écrire les tests « reg19S1DixValeursAuxBornes » (dix jours dont 0 et 365, rendus en ordre décroissant), « reg19S2OnzeValeurs », « reg19S4ValeurNegative » et « reg19S5ListeVide » (400, attribut `rappelsJours`, jours antérieurs relus inchangés) — couvre REG-19-S1, REG-19-S2, REG-19-S4, REG-19-S5 — vérification : les tests passent
- [ ] 2.6 Extraire de `chain/VeilleReglementaireTest#reg07S1RappelAvantEcheanceEtCalendrier` le refus de la valeur trop grande dans un test « reg19S3ValeurDe366Jours », avec la valeur 366, l'attribut et les jours inchangés ; extraire de `chain/VeilleReglementaireTest#dictionnaireReserveALAdministrateurEtExpertsMembres` le refus du contributeur dans « reg19S6MembreNonAdministrateur » ; écrire « reg19S7AdministrateurDUnAutreEspace » (lecture et écriture : 404) — couvre REG-19-S3, REG-19-S6, REG-19-S7 — vérification : les tests passent, REG-07-S1 garde ses assertions
- [ ] 2.7 Scinder `regintel/CollecteReglementaireTest#jourEnEchecRepeteAbandonnePuisRejoue` en « reg20S1QuatriemeEchecJourRepris », « reg20S2CinquiemeEchecJourAbandonne » et « reg20S5RejeuDUnJourAbandonne », sans retirer d'assertion — couvre REG-20-S1, REG-20-S2, REG-20-S5 — vérification : les trois tests passent, la fiche cite les nouveaux noms (tâche 3.1)
- [ ] 2.8 Écrire dans `CollecteReglementaireTest` les tests « reg20S3JourEnEchecALaLimiteDeLaFenetre » (jour en échec daté de 30 jours avant le jour passé à la collecte : repris) et « reg20S4JourEnEchecSortiDeLaFenetre » (31 jours avant : abandonné, aucune requête vers ses archives) ; les deux s'apparient ; `regintel/CollecteReglementaireTest#jourEnEchecHorsDeLaFenetreDeRepriseAbandonne` reste — couvre REG-20-S3, REG-20-S4 — vérification : les tests passent
- [ ] 2.9 Extraire de `regintel/CollecteReglementaireTest#etatEtRejeuReservesALAdministrateurPlateforme` un test « reg20S6RejeuParUnAutreUtilisateur » : jour abandonné posé en base, rejeu demandé par un compte sans le rôle : 403, jour toujours abandonné — couvre REG-20-S6 — vérification : les deux tests passent
- [ ] 2.10 Vérifier que REG-01-S2 garde sa preuve (`regintel/CollecteReglementaireTest#reg01S2SourceIndisponiblePuisRepriseDuJourManque`, archives de la DILA simulées indisponibles) — couvre REG-01-S2 — vérification : référence inscrite dans la matrice, aucune assertion retirée

## 3. Documentation durable

- [ ] 3.1 Mettre à jour la fiche [/docs/specifications/veille-reglementaire.md](/docs/specifications/veille-reglementaire.md) : en-tête (ce changement, RI-10), règles métier (lignes REG-15 à REG-20 en [PROPOSITION], défaut des jours de rappel sous REG-07), critères d'acceptation, tableau de traçabilité avec les noms de tests renommés, « Écarts constatés » (liste des fiches coupée à 200, REG-09-S3, mention de l'IA de REG-04-S1, refus `DOMAINE_REQUIS` inatteignable, codes de refus absents du contrat OpenAPI) et « Questions ouvertes » (Q-1 à Q-5 de la proposition, numérotées à la suite de la fiche) — couvre REG-01, REG-05, REG-06, REG-07, REG-11, REG-15 à REG-20 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 Mettre à jour le registre [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de `veille-reglementaire` (ce changement, en cours) et tableau « Inventaire OpenSpec » (RI-5, RI-6) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.3 Arc42, glossaire, diagrammes et ADR : aucune mise à jour, aucune vue n'étant dessinée et aucun terme, frontière ni décision ne changeant ; ARCH-0059 n'est pas touché tant que Q-1 n'est pas répondue — vérification : relecture de arc42 §8.10 pour la liste des fiches, résultat noté ici

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate borner-listes-et-refus-de-la-veille-reglementaire --strict` réussit
- [ ] 4.2 Rejouer les contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` sans échec
- [ ] 4.3 Contrôler les ADR — vérification : `archgate check` sans violation, en relevant le nombre de règles exécutées (un total de 0 ne prouve rien)
- [ ] 4.4 Rejouer les classes de test touchées — vérification, agent : `mvn -B -f argos-server/pom.xml clean verify` local, décomptes de tests et de tests sautés notés ici
- [ ] 4.5 Même vérification par l'intégration continue — vérification, CI : job du serveur vert sur la pull request

## Matrice de traçabilité

Preuves existantes : « écrit » signifie présent dans le dépôt, non exécuté pour ce changement.

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| REG-01 | REG-01-S1 | inchangé | — | `regintel/CollecteReglementaireTest#reg01S1RejeuSansDoublon` | écrit |
| REG-01 | REG-01-S2 | design.md, D3 | 2.10 | `regintel/CollecteReglementaireTest#reg01S2SourceIndisponiblePuisRepriseDuJourManque` | écrit |
| REG-05 | REG-05-S1, REG-05-S2 | inchangés | — | `chain/VeilleReglementaireTest#reg05S1Reg05S2CorrectionValidationHistoriqueEtVisibilite` | écrit |
| REG-05 | REG-05-S3 | design.md, « Sécurité et isolation » | 1.1 | « reg05S3MembreDUnAutreEspace » | à écrire |
| REG-05 | REG-05-S4 | design.md, « Contexte technique » | 1.2 | « reg05S4FicheDejaDecidee » | à renommer et compléter |
| REG-05 | REG-05-S5 | design.md, « Contexte technique » | 1.3 | « reg05S5MembreNonExpertEtFicheEnAttente » | à écrire |
| REG-06 | REG-06-S1, REG-06-S2 | inchangés | — | `regintel/QualificationEtDatesTest#reg06S1TransitionValide`, `regintel/QualificationEtDatesTest#reg06S2TransitionInvalide` | écrit |
| REG-06 | REG-06-S3 | design.md, « Contexte technique » | 1.4 | « reg06S3FicheNonValidee » | à écrire |
| REG-06 | REG-06-S4 | design.md, « Contexte technique » | 1.5 | « reg06S4EtatDemandeInconnu » | à renommer et compléter |
| REG-06 | REG-06-S5 | design.md, « Contexte technique » | 1.6 | « reg06S5MembreNonExpert » | à renommer |
| REG-06 | REG-06-S6 | design.md, « Sécurité et isolation » | 1.7 | « reg06S6MembreDUnAutreEspace » | à écrire |
| REG-07 | REG-07-S1 | inchangé | — | `chain/VeilleReglementaireTest#reg07S1RappelAvantEcheanceEtCalendrier` | écrit |
| REG-07 | REG-07-S2 | design.md, « Contexte technique » | 1.8 | « reg07S2JoursDeRappelParDefaut » | à renommer |
| REG-11 | REG-11-S1 à REG-11-S4 | inchangés | — | `chain/VeilleReglementaireTest#reg11S1EtS3CalendrierAuDelaDe200Fiches`, `chain/VeilleReglementaireTest#reg11S2PremierePageParDefaut`, `chain/VeilleReglementaireTest#reg11S4ParametreDePageInvalide` | écrit |
| REG-11 | REG-11-S5, REG-11-S6 | design.md, « Contexte technique » | 1.9 | « reg11S5TailleDePageALaBorne », « reg11S6TailleDePageAuDelaDeLaBorne » | à écrire |
| REG-11 | REG-11-S7 | design.md, « Sécurité et isolation » | 1.10 | « reg11S7EspaceDUnAutreUtilisateur » | à écrire |
| REG-15 | REG-15-S1, REG-15-S2 | design.md, D2 | 1.11 | « reg15S1EtS2SpecifieExigeUneDemande » | à renommer |
| REG-15 | REG-15-S3 | design.md, « Sécurité et isolation » | 1.12 | « reg15S3MembreDUnAutreEspace » | à écrire |
| REG-16 | REG-16-S1 à REG-16-S3 | design.md, D2 | 2.1 | « reg16S1CentiemeDomaine », « reg16S2CentUniemeDomaine », « reg16S3LibelleModifieALaBorne » | à écrire |
| REG-16 | REG-16-S4, REG-16-S5 | design.md, « Sécurité et isolation » | 2.2 | « reg16S4MembreNonAdministrateur », « reg16S5AdministrateurDUnAutreEspace » | à renommer, à écrire |
| REG-17 | REG-17-S1 à REG-17-S3 | design.md, D2 | 2.3 | « reg17S1DeuxCentsRegles », « reg17S2DeuxCentUneRegles », « reg17S3AdministrateurDUnAutreEspace » | à écrire |
| REG-18 | REG-18-S1 à REG-18-S3 | design.md, D2 | 2.4 | « reg18S1CinquanteExperts », « reg18S2CinquanteEtUnComptes », « reg18S3AdministrateurDUnAutreEspace » | à écrire |
| REG-19 | REG-19-S1, REG-19-S2, REG-19-S4, REG-19-S5 | design.md, D2 | 2.5 | « reg19S1DixValeursAuxBornes », « reg19S2OnzeValeurs », « reg19S4ValeurNegative », « reg19S5ListeVide » | à écrire |
| REG-19 | REG-19-S3, REG-19-S6, REG-19-S7 | design.md, « Sécurité et isolation » | 2.6 | « reg19S3ValeurDe366Jours », « reg19S6MembreNonAdministrateur », « reg19S7AdministrateurDUnAutreEspace » | à renommer, à écrire |
| REG-20 | REG-20-S1, REG-20-S2, REG-20-S5 | design.md, « Contexte technique » | 2.7 | `regintel/CollecteReglementaireTest#jourEnEchecRepeteAbandonnePuisRejoue` | à renommer |
| REG-20 | REG-20-S3, REG-20-S4 | design.md, « Contexte technique » | 2.8 | « reg20S3JourEnEchecALaLimiteDeLaFenetre », « reg20S4JourEnEchecSortiDeLaFenetre » | à écrire |
| REG-20 | REG-20-S6 | design.md, « Contexte technique » | 2.9 | « reg20S6RejeuParUnAutreUtilisateur » | à renommer et compléter |

## Workflow follow-up

- Poser Q-1 à Q-5 de la proposition au porteur du projet. La réponse à Q-1 ouvre, selon l'option, un changement de code (pagination ou signalement de la liste des fiches) et, pour l'option A, un ADR remplaçant le point 5 d'ARCH-0059.
- Basculer dans la fiche et dans le delta les statuts [PROPOSITION] de REG-15 à REG-20 en [EXIGENCE] quand Q-5 est répondue et que leurs tests sont écrits et verts.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive borner-listes-et-refus-de-la-veille-reglementaire`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/borner-listes-et-refus-de-la-veille-reglementaire/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
