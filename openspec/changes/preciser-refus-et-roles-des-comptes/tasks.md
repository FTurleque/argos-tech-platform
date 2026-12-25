# Tâches : préciser les refus, les bornes et les rôles des comptes et des espaces

Parties touchées : Comptes, espaces, abonnements (tests de `argos-server`), IHM (titres de tests de `argos-ui`) et documentation durable. Aucun code de production n'est modifié par les groupes 1 à 5 : chacun de leurs tests doit passer dès son écriture ; un test qui échoue révèle un écart entre le code et la spec, à consigner dans la fiche (« Écarts constatés ») sans adapter ni l'exigence ni le test.

Fichiers de test du serveur : `argos-server/src/test/java/io/argos/api/comptes/EspacesEtRolesTest.java`, `argos-server/src/test/java/io/argos/api/comptes/InvitationsTest.java`, `argos-server/src/test/java/io/argos/api/comptes/DefenseEnProfondeurTest.java` (application démarrée, base réelle, jetons réels) et `argos-server/src/test/java/io/argos/workspace/EspacesServiceTest.java` (service, base réelle). Commande ciblée d'un groupe : `mvn -B -f argos-server/pom.xml clean verify -Dit.test=<Classe>`, un seul Maven à la fois dans le worktree. Un renommage ne retire aucune assertion.

## 1. Rôles, départ, nom d'un espace et journal des refus (ACC-01, ACC-03, ACC-04, ACC-15, ACC-20, ACC-21)

- [ ] 1.1 Écrire dans `EspacesEtRolesTest` le test « acc03S3GestionDesRolesParUnNonMembre » : un administrateur d'un autre espace change un rôle par l'adresse de l'espace E, 404 `INTROUVABLE`, rôles de E inchangés, une ligne `NON_MEMBRE` de plus dans `refus_acces` ; assertion positive appariée : l'administrateur de E réussit le même appel — couvre ACC-03-S3 — vérification : le test passe
- [ ] 1.2 Écrire dans `EspacesEtRolesTest` le test « acc03S4RoleDUnCompteNonMembre » : l'administrateur de F vise par l'adresse de F un membre de E, 409 `MEMBRE_INCONNU`, rôle inchangé dans E, aucun membre de plus dans F — couvre ACC-03-S4 — vérification : le test passe
- [ ] 1.3 Citer ACC-04-S3 dans le commentaire de `mcp/CloisonnementMcpTest#mcp04S1ProjetDUnAutreEspace`, qui affirme déjà l'erreur `INTROUVABLE`, l'absence de donnée, le refus `NON_MEMBRE` journalisé et la lecture réussie du membre de l'espace B ; `mcp/CloisonnementMcpTest#projetInexistant` prouve la réponse identique — couvre ACC-04-S3 — vérification : le test passe, aucune assertion retirée
- [ ] 1.4 Renommer `api/comptes/EspacesEtRolesTest#dernierAdministrateurConserve` en « acc20S5DernierAdministrateurNiRetrogradeNiRetire », en ajoutant l'assertion du code `DERNIER_ADMINISTRATEUR` sur le retrait et celle du rôle conservé — couvre ACC-20-S5 — vérification : le test passe
- [ ] 1.5 Renommer `api/comptes/DefenseEnProfondeurTest#acc20DepartCroiseAvecUnePromotion` en « acc20S6DepartCroiseAvecUnePromotion » et `api/comptes/DefenseEnProfondeurTest#acc20DepartsSimultanesDesDeuxAdministratrices` en « acc20S7DepartsSimultanesDesDeuxAdministratrices » — couvre ACC-20-S6, ACC-20-S7 — vérification : les deux tests passent
- [ ] 1.6 Vérifier que `api/comptes/EspacesEtRolesTest#acc20S2DernierAdministrateurRetenu` affirme la réponse 409 — couvre ACC-20-S2 — vérification : assertion `statusCode(409)` présente, référence inscrite dans la matrice
- [ ] 1.7 Écrire dans `EspacesEtRolesTest` le test « acc21S4NomDUnCaractereEtDeCentVingt » : nom d'un caractère puis de 120 caractères, 200 chaque fois, nom relu par un autre membre — couvre ACC-21-S4 — vérification : le test passe
- [ ] 1.8 Extraire de `api/comptes/EspacesEtRolesTest#acc21S2S3RenommageRefuse` le cas du nom de 121 caractères dans un test « acc21S5NomDeCentVingtEtUnCaracteres » (400 `DONNEE_INVALIDE`, nom inchangé) ; il s'apparie à 1.7, qui prouve que 120 caractères sont admis — couvre ACC-21-S5 — vérification : les deux tests passent, ACC-21-S2 et S3 gardent leurs assertions
- [ ] 1.9 Écrire dans `EspacesEtRolesTest` le test « acc21S6RenommageParUnNonMembre » : nom valide puis nom de 121 caractères, 404 les deux fois, nom de E inchangé — couvre ACC-21-S6 — vérification : le test passe
- [ ] 1.10 Écrire dans `argos-server/src/test/java/io/argos/audit/JournalRefusTest.java` le test « acc15S3TrentiemeEcritTrenteEtUniemeCompte » : limite par défaut de 30, 29 refus écrits, le trentième est écrit, le trente et unième n'est pas écrit et le compteur des refus non journalisés avance de 1 ; le trentième est l'assertion positive appariée — couvre ACC-15-S3 (Q-6) — vérification : le test passe
- [ ] 1.11 Écrire dans `JournalRefusTest` le test « acc15S4LimiteReglee » : limite de 5, 6 refus d'un même auteur, 5 écrits et 1 compté — couvre ACC-15-S4 (Q-6) — vérification : le test passe
- [ ] 1.12 Vérifier que `argos-server/src/test/java/io/argos/api/comptes/CheminsPublicsTest.java` impose la liste des chemins publics qu'ACC-01 nomme (santé, identité, ressources statiques de l'IHM servie), sans le modifier — couvre ACC-01 (Q-1) — vérification : le test passe, référence inscrite dans la matrice

## 2. Invitations : émission, acceptation, durée et révocation (ACC-05, ACC-24, ACC-25, ACC-28, ACC-29, ACC-30)

- [ ] 2.1 Écrire dans `InvitationsTest` le test « acc05S3InvitationOuRevocationParUnMembreNonAdministrateur » : un lecteur puis un contributeur invitent et demandent un retrait, 403, aucune invitation ni retrait ; assertion positive appariée : l'administrateur réussit — couvre ACC-05-S3 — vérification : le test passe
- [ ] 2.2 Écrire dans `InvitationsTest` le test « acc05S4InvitationOuRevocationParUnNonMembre » : 404, rien de créé ni de retiré, lignes `NON_MEMBRE` dans `refus_acces` — couvre ACC-05-S4 — vérification : le test passe
- [ ] 2.3 Écrire dans `InvitationsTest` le test « acc05S5RevocationDUnCompteNonMembre » : par l'adresse de F, retrait d'un membre de E, 409 `MEMBRE_INCONNU`, accès à E conservé — couvre ACC-05-S5 — vérification : le test passe
- [ ] 2.4 Extraire de `api/comptes/InvitationsTest#acc24S4NombreMaximalDInvitationsEnAttente` la cinquantième invitation admise dans un test « acc24S6CinquantiemeInvitationAdmise » (49 en attente, une expirée, une révoquée : 201, puis 50 en attente comptées) ; la méthode d'origine garde le refus de la suivante — couvre ACC-24-S4, ACC-24-S6 — vérification : les deux tests passent
- [ ] 2.5 Écrire dans `InvitationsTest` le test « acc24S7EmissionParUnNonMembre » : l'adresse d'un membre de E puis une adresse déjà invitée, 404 sans `DEJA_MEMBRE` ni `INVITATION_DEJA_EMISE`, aucune invitation créée — couvre ACC-24-S7 — vérification : le test passe
- [ ] 2.6 Vérifier que les tests d'ACC-24-S1, S3 et S4 et `api/comptes/InvitationsTest#acc25S1InvitationsRecuesParPages` couvrent les scénarios précisés (409 ; seconde page de taille 1) — couvre ACC-24-S1, ACC-24-S3, ACC-24-S4, ACC-25-S1 — vérification : assertions présentes, références inscrites dans la matrice
- [ ] 2.7 Renommer `api/comptes/InvitationsTest#invitationRevoquee` en « acc28S1InvitationRevoquee » — couvre ACC-28-S1 — vérification : le test passe
- [ ] 2.8 Extraire de `api/comptes/InvitationsTest#invitationAccepteeDonneUnAccesEnLectureSeule` la seconde acceptation dans un test « acc28S2InvitationDejaAcceptee » (409 `INVITATION_INACTIVE`, rôle lecteur conservé, invitation `ACCEPTEE`) — couvre ACC-28-S2 — vérification : les deux tests passent, ACC-05-S1 garde ses assertions
- [ ] 2.9 Renommer `api/comptes/InvitationsTest#invitationDUnTiersIntrouvable` en « acc28S3InvitationAdresseeAUneAutrePersonne », en ajoutant les assertions du rôle lecteur conservé et de l'invitation restée `EN_ATTENTE` — couvre ACC-28-S3 — vérification : le test passe
- [ ] 2.10 Écrire dans `InvitationsTest` le test « acc28S4AcceptationParLAdministrateurDUnAutreEspace » : 404, aucune appartenance à E, invitation `EN_ATTENTE` ; assertion positive appariée : le destinataire l'accepte ensuite — couvre ACC-28-S4 — vérification : le test passe
- [ ] 2.11 Extraire de `workspace/EspacesServiceTest#invitationAdresseeAUneAutrePersonneOuSansEmailVerifieIntrouvable` le cas sans adresse vérifiée dans un test « acc28S5AdresseNonVerifiee » de `EspacesServiceTest`, avec l'assertion qu'aucune appartenance n'est créée — couvre ACC-28-S5 — vérification : les deux tests passent ; preuve au niveau du service, à noter dans la matrice
- [ ] 2.12 Renommer `workspace/EspacesServiceTest#compteDejaMembreNeRejointPasDeuxFois` en « acc28S6PersonneDejaMembre », en ajoutant l'assertion de l'invitation restée `EN_ATTENTE` — couvre ACC-28-S6 — vérification : le test passe
- [ ] 2.13 Renommer `api/comptes/DefenseEnProfondeurTest#acc05AcceptationsSimultanees` en « acc28S7AcceptationsSimultanees », en ajoutant l'assertion d'une seule appartenance — couvre ACC-28-S7 — vérification : le test passe
- [ ] 2.14 Écrire dans `InvitationsTest` le test « acc29S1EcheanceAQuatorzeJours » : `expireLe` de l'invitation rendue égale `creeLe` plus 14 jours — couvre ACC-29-S1 — vérification : le test passe
- [ ] 2.15 Écrire le test « acc29S2AcceptationALInstantDeLExpiration » : horloge fixée par `argos-server/src/test/java/io/argos/testsupport/HorlogeReglable.java`, échéance posée en base à cet instant, 409 `INVITATION_EXPIREE`, aucune appartenance, invitation absente des invitations reçues — couvre ACC-29-S2 — vérification : le test passe
- [ ] 2.16 Écrire le test « acc29S3AcceptationUneSecondeAvantLExpiration » : même montage, échéance une seconde après l'instant de l'horloge, 200 et rôle lecteur ; il s'apparie à 2.15 — couvre ACC-29-S3 — vérification : le test passe
- [ ] 2.17 Écrire une classe de test « DureeDeValiditeDesInvitationsTest » sous profil `argos.invitations.validite-jours=7`, sur le modèle de `argos-server/src/test/java/io/argos/api/comptes/InscriptionSurInvitationSeuleTest.java`, avec le test « acc29S4DureeRegleeASeptJours » — couvre ACC-29-S4 — vérification : le test passe
- [ ] 2.18 Écrire dans `InvitationsTest` les tests « acc30S1InvitationEnAttenteRevoquee » (204, état `REVOQUEE` dans la liste de l'espace, absente des invitations reçues) et « acc30S2InvitationExpireeRevoquee » (échéance passée posée en base, 204) — couvre ACC-30-S1, ACC-30-S2 — vérification : les deux tests passent
- [ ] 2.19 Écrire dans `InvitationsTest` le test « acc30S3InvitationDejaClose » : invitation acceptée puis invitation révoquée, 409 `INVITATION_INACTIVE`, état inchangé, membre conservé ; `workspace/EspacesServiceTest#invitationRevoqueeNeSeRevoqueNiNeSAccepteUneSecondeFois` reste — couvre ACC-30-S3 — vérification : le test passe
- [ ] 2.20 Écrire dans `InvitationsTest` les tests « acc30S4RevocationParUnContributeur » (403), « acc30S5RevocationParUnNonMembre » (404) et « acc30S6InvitationDUnAutreEspace » (409 `INVITATION_INACTIVE` par l'adresse de F), chacun avec l'assertion de l'invitation restée `EN_ATTENTE` et, apparié, la révocation réussie de 2.18 — couvre ACC-30-S4, ACC-30-S5, ACC-30-S6 — vérification : les trois tests passent
- [ ] 2.21 Si `InvitationsTest` approche 800 lignes après ces ajouts, déplacer les tests d'ACC-28 à ACC-30 dans une classe « AcceptationEtRevocationDesInvitationsTest » du même paquet — vérification : `wc -l` des deux fichiers sous 800

## 3. Réponse 401 dans l'IHM (ACC-09)

- [ ] 3.1 Dans `argos-ui/tests/vues/sortie-session.spec.ts`, renuméroter en ACC-09-S6 les titres des tests du 401 sur une vue publique (« un 401 sur une vue publique la laisse affichée », « le focus placé ailleurs ne bouge pas, et l’en-tête annonce l’état », « le focus de … passe au lien Se connecter », « sans élément focalisé, l’expiration ne pose aucun focus ») et en ACC-09-S7 celui de l'écran « aucun compte » ; le test du 401 sur « Ma veille » garde ACC-09-S3 — couvre ACC-09-S3, ACC-09-S6, ACC-09-S7 — vérification : `npm --prefix argos-ui test` passe, aucune assertion retirée
- [ ] 3.2 Dans `argos-ui/tests/garde.test.mjs`, renuméroter en ACC-09-S7 le test de la session expirée sur l'écran de refus, et nommer ACC-09-S6 dans celui qui parcourt les vues publiques — couvre ACC-09-S6, ACC-09-S7 — vérification : `npm --prefix argos-ui test` passe

## 4. Documentation durable

- [ ] 4.1 Mettre à jour la fiche [/docs/specifications/comptes-acces.md](/docs/specifications/comptes-acces.md) : en-tête (ce changement, RI-10) ; règles métier (ACC-01 et ses ressources publiques, ACC-15 et sa limite, ACC-29 en [EXIGENCE], ACC-28 et ACC-30 en [PROPOSITION] ; retrait de la mention d'écart sur ACC-09-S3) ; critères d'acceptation ; tableau de traçabilité et noms des tests renommés ; mention que les numéros 17 et 18 du préfixe `ACC` sont réservés par le registre ; dans « Écarts constatés », la saisie contrôlée avant l'appartenance (ACC-03-S5, ACC-05-S6, jusqu'à la tâche 6.1) et les deux horloges d'une invitation (jusqu'à la tâche 6.2) ; dans « Questions ouvertes », Q-7 répondue le 2026-12-24 (ACC-12 l'emporte) — couvre ACC-01, ACC-03, ACC-04, ACC-05, ACC-09, ACC-15, ACC-20, ACC-21, ACC-24, ACC-25, ACC-28, ACC-29, ACC-30 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 4.2 Mettre à jour le registre [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de `comptes-acces` (ce changement, en cours) et tableau « Inventaire OpenSpec » (RI-5, RI-6) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 4.3 Arc42, glossaire, diagrammes et ADR : aucune mise à jour, aucune vue n'étant dessinée et aucun terme, frontière ni décision ne changeant — vérification : relecture de arc42 §8.1 (D-14) pour les codes de refus, résultat noté ici

## 5. Vérifications d'intégration

- [ ] 5.1 Valider le changement — vérification : `openspec validate preciser-refus-et-roles-des-comptes --strict` réussit
- [ ] 5.2 Rejouer les contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` sans échec
- [ ] 5.3 Contrôler les ADR — vérification : `archgate check` sans violation, en relevant le nombre de règles exécutées (un total de 0 ne prouve rien)
- [ ] 5.4 Rejouer les classes de test touchées du serveur et de l'IHM — vérification, agent : `mvn -B -f argos-server/pom.xml clean verify` et `npm --prefix argos-ui test` en local, décomptes de tests et de tests sautés notés ici
- [ ] 5.5 Même vérification par l'intégration continue — vérification, CI : jobs du serveur et de l'IHM verts sur la pull request

## 6. Correctifs de code livrés à part (Q-3, Q-4)

Chaque correctif part dans sa propre pull request (skill `corriger-bug`), après ce changement ; son test échoue avant la correction.

- [x] 6.1 Appartenance contrôlée avant la saisie : écrire d'abord dans `EspacesEtRolesTest` le test « acc03S5SaisieInvalideDUnNonMembre » (changement de rôle sans rôle par un non-membre : 404 `INTROUVABLE`, une ligne `NON_MEMBRE` de plus dans `refus_acces`, rôles inchangés) et dans `InvitationsTest` le test « acc05S6SaisieInvalideDUnNonMembre » (adresse mal formée, puis adresse valide sans rôle : 404, refus journalisés, aucune invitation) ; assertion positive appariée : un administrateur de l'espace reçoit 400 pour la même saisie ; puis appeler `exiger` avant les contrôles de saisie dans `inviter` et `changerRole` de `argos-server/src/main/java/io/argos/workspace/EspacesService.java`, et corriger l'ordre des refus de DF-ACC-4 dans la fiche — couvre ACC-03-S5, ACC-05-S6 [DÉCISION — porteur du projet, 2026-12-24] — vérification : les deux tests échouent avant, passent après
- [x] 6.2 Échéance d'une invitation calculée depuis l'horloge injectée : écrire d'abord un test « lEcheanceSuitLHorlogeInjectee » dans `InvitationsTest` (horloge fixée par `argos-server/src/test/java/io/argos/testsupport/HorlogeReglable.java` à un instant éloigné de l'heure de la base : l'invitation émise expire 14 jours après l'instant de l'horloge ; elle est acceptée une seconde avant cette échéance, refusée à l'échéance), puis remplacer `now() + make_interval` par l'instant de l'horloge dans `inviter` — couvre ACC-29-S1, ACC-29-S2, ACC-29-S3 [DÉCISION — porteur du projet, 2026-12-24] — vérification : le test échoue avant, passe après

## Matrice de traçabilité

Preuves existantes : « écrit » signifie présent dans le dépôt, non exécuté pour ce changement.

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ACC-01 | ACC-01-S1, ACC-01-S2 | design.md, D1 | 1.12 | `api/comptes/AuthentificationTest#accesSansSessionRefuse`, `#identiteDuServeurPublique`, `#santePublique` ; `api/comptes/CheminsPublicsTest#ressourcesDeLIhmSansSession`, `#seuleLaPermissionPublicOuvreSansSession` | écrit |
| ACC-03 | ACC-03-S1, ACC-03-S2 | inchangés | — | `api/comptes/EspacesEtRolesTest#creationDUnEspace`, `#gestionDesRolesParUnContributeurInterdite` | écrit |
| ACC-03 | ACC-03-S3 | design.md, « Sécurité et isolation » | 1.1 | « acc03S3GestionDesRolesParUnNonMembre » | à écrire |
| ACC-03 | ACC-03-S4 | design.md, « Sécurité et isolation » | 1.2 | « acc03S4RoleDUnCompteNonMembre » | à écrire |
| ACC-03 | ACC-03-S5 | design.md, D5 | 6.1 | `api/comptes/EspacesEtRolesTest#acc03S5SaisieInvalideDUnNonMembre` | écrit |
| ACC-04 | ACC-04-S1, ACC-04-S2 | inchangés | — | `api/comptes/CloisonnementTest#lectureDUnAutreEspaceRefusee`, `#requeteEnBaseSansContexteNeRenvoieRien` | écrit |
| ACC-04 | ACC-04-S3 | design.md, « Contexte technique » | 1.3 | `mcp/CloisonnementMcpTest#mcp04S1ProjetDUnAutreEspace` | écrit |
| ACC-05 | ACC-05-S1, ACC-05-S2 | inchangés | — | `api/comptes/InvitationsTest#invitationAccepteeDonneUnAccesEnLectureSeule`, `#revocationImmediate` | écrit |
| ACC-05 | ACC-05-S3 | design.md, « Contexte technique » | 2.1 | « acc05S3InvitationOuRevocationParUnMembreNonAdministrateur » | à écrire |
| ACC-05 | ACC-05-S4 | design.md, « Sécurité et isolation » | 2.2 | « acc05S4InvitationOuRevocationParUnNonMembre » | à écrire |
| ACC-05 | ACC-05-S5 | design.md, « Sécurité et isolation » | 2.3 | « acc05S5RevocationDUnCompteNonMembre » | à écrire |
| ACC-05 | ACC-05-S6 | design.md, D5 | 6.1 | `api/comptes/InvitationsTest#acc05S6SaisieInvalideDUnNonMembre` | écrit |
| ACC-09 | ACC-09-S1, S2, S4, S5 | inchangés | — | `argos-ui/tests/autorisation.test.mjs` ; `argos-ui/tests/vues/sortie-session.spec.ts` | écrit |
| ACC-09 | ACC-09-S3 | design.md, D3 | 3.1 | `argos-ui/tests/vues/sortie-session.spec.ts`, test du 401 sur « Ma veille » | écrit |
| ACC-09 | ACC-09-S6 | design.md, D3 | 3.1, 3.2 | `argos-ui/tests/vues/sortie-session.spec.ts`, tests du 401 sur une vue publique | à renommer |
| ACC-09 | ACC-09-S7 | design.md, D3 | 3.1, 3.2 | `argos-ui/tests/vues/sortie-session.spec.ts` ; `argos-ui/tests/garde.test.mjs` | à renommer |
| ACC-15 | ACC-15-S1, ACC-15-S2 | inchangés | — | `sujetSansCompteBorne` et `auteursIndependants` dans `JournalRefusTest` | écrit |
| ACC-15 | ACC-15-S3 | design.md, D6 | 1.10 | « acc15S3TrentiemeEcritTrenteEtUniemeCompte » | à écrire |
| ACC-15 | ACC-15-S4 | design.md, D6 | 1.11 | « acc15S4LimiteReglee » | à écrire |
| ACC-20 | ACC-20-S1, S3, S4 | inchangés | — | `api/comptes/EspacesEtRolesTest#acc20S1DepartDUnLecteur`, `#acc20S4DepartDUnNonMembre` ; `api/comptes/DefenseEnProfondeurTest#acc20S3UnMembreNeRetireQueLuiMeme` | écrit |
| ACC-20 | ACC-20-S2 | design.md, « Contexte technique » | 1.6 | `api/comptes/EspacesEtRolesTest#acc20S2DernierAdministrateurRetenu` | écrit |
| ACC-20 | ACC-20-S5 | design.md, D4 | 1.4 | `api/comptes/EspacesEtRolesTest#dernierAdministrateurConserve` | à renommer |
| ACC-20 | ACC-20-S6 | design.md, « Transactions, concurrence et idempotence » | 1.5 | `api/comptes/DefenseEnProfondeurTest#acc20DepartCroiseAvecUnePromotion` | à renommer |
| ACC-20 | ACC-20-S7 | design.md, « Transactions, concurrence et idempotence » | 1.5 | `api/comptes/DefenseEnProfondeurTest#acc20DepartsSimultanesDesDeuxAdministratrices` | à renommer |
| ACC-21 | ACC-21-S1 à S3 | inchangés | — | `api/comptes/EspacesEtRolesTest#acc21S1Renommage`, `#acc21S2S3RenommageRefuse` | écrit |
| ACC-21 | ACC-21-S4 | design.md, « Contexte technique » | 1.7 | « acc21S4NomDUnCaractereEtDeCentVingt » | à écrire |
| ACC-21 | ACC-21-S5 | design.md, « Contexte technique » | 1.8 | « acc21S5NomDeCentVingtEtUnCaracteres » | à renommer |
| ACC-21 | ACC-21-S6 | design.md, « Sécurité et isolation » | 1.9 | « acc21S6RenommageParUnNonMembre » | à écrire |
| ACC-24 | ACC-24-S1 à S5 | design.md, « Contexte technique » | 2.6 | `api/comptes/InvitationsTest#acc24S1UneSeuleInvitationEnAttenteParAdresse`, `#acc24S2InvitationExpireeRemplacable`, `#acc24S3PersonneDejaMembre`, `#acc24S4NombreMaximalDInvitationsEnAttente`, `#acc24S5DemandesSimultanees` | écrit |
| ACC-24 | ACC-24-S6 | design.md, « Contexte technique » | 2.4 | « acc24S6CinquantiemeInvitationAdmise » | à renommer |
| ACC-24 | ACC-24-S7 | design.md, « Sécurité et isolation » | 2.5 | « acc24S7EmissionParUnNonMembre » | à écrire |
| ACC-25 | ACC-25-S1 | design.md, « Contexte technique » | 2.6 | `api/comptes/InvitationsTest#acc25S1InvitationsRecuesParPages` | écrit |
| ACC-25 | ACC-25-S2, ACC-25-S3 | inchangés | — | `argos-ui/tests/vues/espaces.spec.ts` | écrit |
| ACC-28 | ACC-28-S1 | design.md, D2 | 2.7 | `api/comptes/InvitationsTest#invitationRevoquee` | à renommer |
| ACC-28 | ACC-28-S2 | design.md, D2 | 2.8 | « acc28S2InvitationDejaAcceptee » | à renommer |
| ACC-28 | ACC-28-S3 | design.md, D2 | 2.9 | `api/comptes/InvitationsTest#invitationDUnTiersIntrouvable` | à renommer et compléter |
| ACC-28 | ACC-28-S4 | design.md, « Sécurité et isolation » | 2.10 | « acc28S4AcceptationParLAdministrateurDUnAutreEspace » | à écrire |
| ACC-28 | ACC-28-S5 | design.md, « Contexte technique » | 2.11 | « acc28S5AdresseNonVerifiee » (niveau du service) | à renommer |
| ACC-28 | ACC-28-S6 | design.md, « Contexte technique » | 2.12 | `workspace/EspacesServiceTest#compteDejaMembreNeRejointPasDeuxFois` | à renommer et compléter |
| ACC-28 | ACC-28-S7 | design.md, « Transactions, concurrence et idempotence » | 2.13 | `api/comptes/DefenseEnProfondeurTest#acc05AcceptationsSimultanees` | à renommer et compléter |
| ACC-29 | ACC-29-S1 | design.md, « Contexte technique » | 2.14 | « acc29S1EcheanceAQuatorzeJours » | à écrire |
| ACC-29 | ACC-29-S2 | design.md, « Contexte technique » | 2.15 | « acc29S2AcceptationALInstantDeLExpiration » | à écrire |
| ACC-29 | ACC-29-S3 | design.md, « Contexte technique » | 2.16 | « acc29S3AcceptationUneSecondeAvantLExpiration » | à écrire |
| ACC-29 | ACC-29-S4 | design.md, « Recherche dans l'existant » | 2.17 | « acc29S4DureeRegleeASeptJours » | à écrire |
| ACC-30 | ACC-30-S1, ACC-30-S2 | design.md, D2 | 2.18 | « acc30S1InvitationEnAttenteRevoquee », « acc30S2InvitationExpireeRevoquee » | à écrire |
| ACC-30 | ACC-30-S3 | design.md, D2 | 2.19 | « acc30S3InvitationDejaClose » ; `workspace/EspacesServiceTest#invitationRevoqueeNeSeRevoqueNiNeSAccepteUneSecondeFois` | à écrire |
| ACC-30 | ACC-30-S4 à S6 | design.md, « Sécurité et isolation » | 2.20 | « acc30S4RevocationParUnContributeur », « acc30S5RevocationParUnNonMembre », « acc30S6InvitationDUnAutreEspace » | à écrire |

## Workflow follow-up

- Q-1 à Q-6 de la proposition ont leur réponse du 2026-12-24. Restent hors de ce changement : les correctifs de code des tâches 6.1 et 6.2, chacun dans sa pull request.
- Basculer dans la fiche les statuts [PROPOSITION] d'ACC-28 et d'ACC-30 en [EXIGENCE] quand leurs tests sont écrits et verts, et dans la spec principale après archivage. ACC-11 et ACC-16 gardent [PROPOSITION] jusqu'à la recette R-7.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive preciser-refus-et-roles-des-comptes`).
- Après archivage, remplacer dans la fiche les liens vers `/openspec/changes/preciser-refus-et-roles-des-comptes/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
