# Conception : préciser les refus, les bornes et les rôles des comptes et des espaces

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il inscrit dans la spec `comptes-acces` des comportements que le code applique déjà et les décisions du porteur du 2026-12-24, et prévoit des tests ; les deux correctifs de code décidés sont dans le code, livrés à part. Ce document porte les preuves de chaque exigence et la stratégie de vérification ; les autres sections du gabarit sont sans objet.

## Contexte technique

Tous les faits ci-dessous sont [EXISTANT], relus dans le worktree le 2026-12-27. La motivation est dans `proposal.md`. Dans ce tableau, une méthode citée sans fichier est de `argos-server/src/main/java/io/argos/workspace/EspacesService.java`.

| Sujet | Comportement du code | Preuve |
|---|---|---|
| Contrôle de l'appelant | `exiger` lit le rôle du compte dans l'espace : absent, `NON_MEMBRE` (espace inexistant compris) ; insuffisant, `ROLE_INSUFFISANT` | `exiger`, `roleSuffisant` |
| Traduction des refus | `NON_MEMBRE` : 404 `INTROUVABLE` ; autre motif : 403 `INTERDIT` ; les deux sont journalisés. `Introuvable` : 404 non journalisé. `RegleViolee` : 409 avec son code, non journalisé. `DonneeInvalide` : 400 | `argos-server/src/main/java/io/argos/api/GestionErreurs.java` (`accesRefuse`, `introuvable`, `regleViolee`, `donneeInvalide`) |
| Changement de rôle | `exiger` administrateur, puis rôle absent (400), verrou de l'espace, rôle du compte visé (`MEMBRE_INCONNU` s'il n'est pas membre), dernier administrateur | `changerRole`, `roleDe` |
| Retrait d'un membre | `exiger` administrateur, verrou, `MEMBRE_INCONNU`, dernier administrateur, suppression | `revoquer` |
| Dernier administrateur | un administrateur ou moins dans l'espace : `DERNIER_ADMINISTRATEUR` | `verifierAutreAdministrateur` |
| Départ | l'administrateur prend le verrou et son rôle est relu ; la suppression porte le rôle lu ; rôle changé entre-temps : `DEPART_A_REFAIRE` | `quitter` |
| Renommage | `exiger` administrateur, puis nom rogné de ses espaces de bord, de 1 à 120 caractères, sinon 400 `DONNEE_INVALIDE` ; la base porte la même contrainte | `renommer`, `nomValide`, `NOM_MAX` ; `argos-server/src/main/resources/db/migration/V2__comptes_et_acces.sql:35` |
| Émission d'une invitation | `exiger` administrateur, puis adresse et rôle (400), verrou, rôle relu, puis `DEJA_MEMBRE`, `INVITATION_DEJA_EMISE`, `INVITATIONS_TROP_NOMBREUSES` quand le nombre d'invitations en attente et non expirées atteint le maximum | `inviter`, `verifierEmission` |
| Maximum d'invitations en attente | `argos.invitations.en-attente-max`, 50 par défaut ; comparaison « supérieur ou égal » avant l'insertion : la cinquantième est admise, la suivante refusée | `enAttenteMax`, `verifierEmission` ; `argos-server/src/main/resources/application.properties:675` |
| Durée de validité | `argos.invitations.validite-jours`, 14 par défaut ; échéance calculée par l'horloge injectée du serveur plus ce nombre de jours ; `cree_le` vaut le `now()` de la base | `validiteJours`, `inviter` ; `argos-server/src/main/resources/application.properties:673` ; `argos-server/src/main/resources/db/migration/V2__comptes_et_acces.sql:57-58` |
| Acceptation | sans adresse vérifiée, ou sans invitation à cette adresse : `Introuvable` ; état autre que `EN_ATTENTE` : `INVITATION_INACTIVE` ; échéance non postérieure à l'instant de l'horloge : `INVITATION_EXPIREE` ; verrou de l'invitation, puis `DEJA_MEMBRE` si l'appartenance existe | `accepter` |
| Invitations reçues | en attente et d'échéance strictement postérieure à l'instant de l'horloge, de la plus ancienne à la plus récente | `mesInvitations`, `LectureInvitations.EN_ATTENTE_POUR_EMAIL` |
| Révocation d'une invitation | `exiger` administrateur ; mise à jour conditionnée par l'identifiant, l'espace de l'adresse et l'état `EN_ATTENTE`, sans condition d'échéance ; aucune ligne modifiée : `INVITATION_INACTIVE` | `revoquerInvitation` |
| Serveur MCP | `AccesRefuse` : refus journalisé, puis erreur `INTROUVABLE`, identique à celle d'une ressource inexistante | `argos-server/src/main/java/io/argos/mcp/GardeAppels.java:131-138` |
| 401 dans l'IHM | la session passe à l'état expiré ; une vue protégée cède à la connexion avec sa vue de retour, l'écran du compte non créé y cède sans retour, une autre vue publique reste | `argos-ui/src/session/garde.ts` (`decisionExpiration`) ; `argos-ui/src/session/session.ts` (`expirationSurPlace`, `traiterRefus`, `installerSession`) |
| Chemins publics | identité du serveur, deux sondes de santé, cinq chemins statiques de l'IHM ; tout le reste exige une session | `argos-server/src/main/resources/application.properties:651-652`, `663-664` |
| Journal des refus borné | `argos.audit.refus.par-minute`, 30 par défaut ; au-delà, le refus est appliqué, compté et non écrit | `argos-server/src/main/resources/application.properties:390` ; `argos-server/src/main/java/io/argos/audit/JournalRefus.java` (`enregistrer`) ; `argos-server/src/test/java/io/argos/audit/JournalRefusTest.java` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ACC-01 | Contexte technique (chemins publics) ; D1 | aucun |
| ACC-03 | Contexte technique (contrôle de l'appelant, changement de rôle) ; D5 | aucun |
| ACC-04 | Contexte technique (serveur MCP) | D-14 d'arc42 §8.1 (existant) |
| ACC-05 | Contexte technique (émission, retrait) ; D5 | DF-ACC-4 de la fiche (existant) |
| ACC-09 | Contexte technique (401 dans l'IHM) ; D3 | DF-ACC-7 de la fiche (existant) |
| ACC-15 | Contexte technique (journal des refus borné) ; D6 | aucun |
| ACC-20 | Contexte technique (dernier administrateur, départ) ; D4 | aucun |
| ACC-21 | Contexte technique (renommage) | aucun |
| ACC-24 | Contexte technique (émission, maximum) | DF-ACC-4 de la fiche (existant) |
| ACC-25 | Contexte technique (invitations reçues) | aucun |
| ACC-28 | Contexte technique (acceptation) ; D2 | DF-ACC-5 et DF-ACC-6 de la fiche (existant) |
| ACC-29 | Contexte technique (durée de validité, acceptation) ; D2 | DF-ACC-6 de la fiche (existant) |
| ACC-30 | Contexte technique (révocation d'une invitation) ; D2 | DF-ACC-6 de la fiche (existant) |

## Vues du changement

Non applicable — aucun comportement exécutable ne change dans ce changement, donc aucune vue nouvelle n'est à dessiner. DF-ACC-4 montre déjà l'appartenance jugée avant la saisie ; seul le tableau qui la suit garde l'ordre inverse, que la tâche 4.1 corrige. Les vues en vigueur de la [fiche](/docs/specifications/comptes-acces.md) couvrent déjà chaque exigence du delta, et en dessiner une seconde version serait une copie concurrente :

| Vue exigée par les règles | Fait qui la rend sans objet |
|---|---|
| Composants | aucune partie ni dépendance ne change |
| Séquence nominale et refus | DF-ACC-4 montre déjà l'émission d'une invitation et ses refus 404, 403 et 409, le tableau qui la suit y ajoute le 400 ; DF-ACC-5 montre l'acceptation et ses refus 403, 404 et 409 |
| États | DF-ACC-6 montre déjà les états d'une invitation, l'expiration et les refus `INVITATION_INACTIVE` et `INVITATION_EXPIREE` ; DF-ACC-7 montre déjà le passage de la session à l'état expiré sur une réponse 401 |
| Activité ou décision | la décision d'expiration de l'IHM tient en trois cas, portés par ACC-09-S3, S6 et S7 ; un diagramme répéterait cette liste |
| Domaine | aucun type, port ni record public ne change |
| Persistance, paquets, cas d'utilisation, déploiement, contexte externe | ni table, ni dépendance entre modules, ni acteur, route ou outil, ni conteneur, ni système externe ne change |

## Objectifs et non-objectifs

**Objectifs :**
- écrire les refus, les bornes et les rôles tels que le code les applique, avec leur preuve ;
- donner à chaque scénario nouveau un test qui le nomme ;
- écrire dans le delta les réponses du porteur à Q-1, Q-2, Q-3, Q-5 et Q-6 [DÉCISION — porteur du projet, 2026-12-24].

**Non-objectifs :**
- modifier le code de production : l'ordre des contrôles de `inviter` et de `changerRole` et le calcul de l'échéance d'une invitation y sont déjà corrigés ;
- réécrire ACC-12, ACC-13 ou ACC-08 ;
- scinder les exigences non atomiques.

## Composants impactés, responsabilités et frontières

Non applicable — aucun composant n'est modifié ; `workspace`, la couche `api`, `mcp` et `argos-ui` sont seulement décrits.

## Modèle de domaine et invariants

Non applicable — le modèle ne change pas. L'invariant INV-1 (un espace garde au moins un administrateur), nommé par `verifierAutreAdministrateur`, devient observable hors du départ par ACC-20-S5 et S7.

## Traitements et interactions

Non applicable — voir DF-ACC-4 et DF-ACC-5 de la fiche.

## Règles de décision

Non applicable — voir « Vues du changement ».

## Acteurs et cas d'utilisation

Non applicable — aucun acteur, écran, route ni outil nouveau.

## États et transitions

Non applicable — voir DF-ACC-6 et DF-ACC-7 de la fiche ; aucun état ni transition n'est ajouté ou retiré.

## Contrats d'interface

Aucun changement. Les réponses décrites sont déjà déclarées par les routes (`argos-server/src/main/java/io/argos/api/EspacesResource.java`, `argos-server/src/main/java/io/argos/api/InvitationsResource.java`) et dans `argos-ui/src/api/openapi.json` : 400, 403, 404 et 409 de `PUT /api/v1/espaces/{espaceId}/nom`, des routes de membres et d'invitations, et de `POST /api/v1/invitations/{invitationId}/acceptation`.

## Persistance et intégrité

Non applicable — aucune table, colonne ni contrainte ne change.

## Transactions, concurrence et idempotence

Aucun changement. ACC-20-S6, ACC-20-S7 et ACC-28-S7 décrivent les verrous existants : ligne de l'espace (`SELECT … FOR UPDATE`, `verrouPris`) pour les rôles, les retraits, les départs d'administrateur et l'émission ; ligne de l'invitation (`accepter`) pour l'acceptation.

## Sécurité et isolation

Aucun changement. Les scénarios pour l'appelant d'un autre espace fixent deux réponses existantes : par l'adresse de l'espace E, un non-membre reçoit 404 avant toute règle métier, de sorte qu'un 409 ne révèle ni un membre ni une invitation (ACC-03-S3, ACC-05-S4, ACC-21-S6, ACC-24-S7, ACC-30-S5) ; par l'adresse de son propre espace F, il reçoit 409 pour un objet de E, comme pour un objet inexistant (ACC-03-S4, ACC-05-S5, ACC-30-S6). ACC-03-S5 et ACC-05-S6 étendent la première règle à une saisie invalide : `exiger` précède tout contrôle de saisie.

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable — les refus `NON_MEMBRE` et `ROLE_INSUFFISANT` sont déjà journalisés dans `refus_acces`, dans la limite d'ACC-15.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Non applicable — aucun déploiement. Retour arrière : retirer le delta avant archivage.

## Déploiement et systèmes externes

Non applicable.

## Recherche dans l'existant

Non applicable — le changement n'écrit aucun mécanisme. Pour les tests, le socle fournit déjà ce qu'il faut : `argos-server/src/test/java/io/argos/testsupport/HorlogeReglable.java`, posée et retirée par `argos-server/src/test/java/io/argos/testsupport/Substitution.java`, pour l'instant exact de l'expiration (ACC-29-S2, S3) ; un profil de test Quarkus, comme celui de `argos-server/src/test/java/io/argos/api/comptes/InscriptionSurInvitationSeuleTest.java`, pour la durée réglée (ACC-29-S4) ; `argos-server/src/test/java/io/argos/testsupport/TestDb.java` pour poser une échéance ou lire `refus_acces`.

## Décisions, alternatives et compromis

### D1 — ACC-12 l'emporte : ACC-01 nomme les ressources statiques de l'IHM servie

- **Statut** : [DÉCISION — porteur du projet, 2026-12-24].
- **Choix** : ACC-01 dit « seuls l'état de santé, l'identité du serveur et les ressources statiques de l'IHM servie (ACC-12) restent publics » ; ses deux scénarios sont recopiés tels quels ; ACC-12 n'est pas dans le delta.
- **Justification** : ACC-12 est plus récente et le code la suit (`argos-server/src/main/resources/application.properties:651-652`, `CheminsPublicsTest`). Sert ACC-01.
- **Alternatives écartées** : scénario des ressources statiques sous ACC-01 — ACC-12-S1 le porte déjà ; énumérer les chemins dans ACC-01 — la liste fermée est celle d'ACC-12.
- **Compromis** : ACC-01 renvoie à ACC-12 pour le détail de ce qui est servi.
- **ADR** : non.

### D2 — Trois exigences ajoutées pour l'acceptation, la durée et la révocation d'une invitation

- **Statut** : retenu pour le découpage ; [DÉCISION — porteur du projet, 2026-12-24] pour la durée de 14 jours (ACC-29, [EXIGENCE]) et pour le 409 `INVITATION_INACTIVE` d'une révocation d'invitation inconnue (ACC-30-S6).
- **Choix** : ACC-28, ACC-29 et ACC-30 sont des exigences distinctes ; ACC-05 ne reçoit que les scénarios de refus par rôle.
- **Justification** : l'énoncé d'ACC-05 ne parle ni d'expiration, ni de l'acceptation refusée, ni de la révocation d'une invitation ; y ajouter ces scénarios ferait descendre une obligation dans un scénario. Chacune des trois règles a son refus observable. La recherche des termes « expir », « révoqu » et « accept » dans `openspec/specs/` et dans les deltas actifs ne trouve ces comportements que cités par ACC-02, ACC-19, ACC-22 et ACC-24, jamais exigés.
- **Alternatives écartées** : réécrire ACC-05 — aucune décision ne le demande ; une seule exigence pour les trois règles — non atomique.
- **Compromis** : la vie d'une invitation se lit dans cinq exigences (ACC-05, ACC-24, ACC-28 à ACC-30) ; DF-ACC-6 les réunit.
- **ADR** : non : décision locale.

### D3 — ACC-09-S3 est précisé sur décision du porteur

- **Statut** : [DÉCISION] du porteur du projet, 2026-12-06 (Q-12 et Q-14 de la fiche).
- **Choix** : ACC-09-S3 garde son titre et reçoit la condition « une vue protégée affichée » ; ACC-09-S6 et S7 décrivent la vue publique et l'écran du compte non créé. L'énoncé d'ACC-09 n'est pas modifié.
- **Justification** : la fiche consigne l'écart « ACC-09-S3 annonce l'écran de connexion à tout 401 » ; la décision existe et le code l'applique.
- **Alternatives écartées** : laisser S3 et n'ajouter que S6 — les deux scénarios se contrediraient.
- **Compromis** : « relancer la connexion » de l'énoncé se lit, sur une vue publique, comme la proposition « Se connecter » de l'en-tête.
- **ADR** : non.

### D4 — Les refus du dernier administrateur vont sous ACC-20

- **Statut** : retenu.
- **Choix** : ACC-20-S5 décrit la rétrogradation et le retrait du seul administrateur.
- **Justification** : la seconde phrase d'ACC-20, « ne pas laisser un espace sans administrateur, même quand deux demandes se croisent », ne se limite pas au départ ; ACC-03 ne porte pas cette règle.
- **Alternatives écartées** : une exigence nouvelle — elle redirait cette phrase.
- **Compromis** : le titre d'ACC-20, « Quitter un espace », est plus étroit que ses scénarios.
- **ADR** : non.

### D5 — L'appartenance avant la saisie

- **Statut** : [DÉCISION — porteur du projet, 2026-12-24].
- **Choix** : ACC-03-S5 (`changerRole` sans rôle) et ACC-05-S6 (`inviter` avec une adresse mal formée ou sans rôle) exigent, pour un non-membre, 404 et un refus journalisé `NON_MEMBRE`. Le code l'applique : `inviter` et `changerRole` appellent `exiger` avant tout contrôle de saisie (tâche 6.1).
- **Justification** : l'ordre « appartenance avant saisie » est celui de `renommer` et des autres routes ; un non-membre n'apprend rien de la forme attendue. Sert ACC-03, ACC-05.
- **Alternatives écartées** : un scénario unique sous ACC-05 — le changement de rôle relève d'ACC-03.
- **Compromis** : aucun ; les deux tests comparent aussi le corps du refus à celui d'un espace inexistant.
- **ADR** : non.

### D6 — ACC-15 porte sa limite dans son énoncé

- **Statut** : [DÉCISION — porteur du projet, 2026-12-24].
- **Choix** : l'énoncé dit « limiter à 30, valeur réglable par `argos.audit.refus.par-minute` » ; ACC-15-S3 fixe la borne (trentième écrit, trente et unième non écrit), ACC-15-S4 le réglage. ACC-13 et ACC-08 ne changent pas.
- **Justification** : la valeur n'était que dans ACC-15-S1 ; elle est celle du code (`argos-server/src/main/resources/application.properties:390`). Sert ACC-15.
- **Alternatives écartées** : remonter aussi les valeurs d'ACC-13 — elle atteint 500 caractères et demande une scission.
- **Compromis** : `JournalRefusTest` règle la limite dans chaque test ; celui de la borne de 30 la compare à la valeur livrée dans `application.properties` (tâche 1.10).
- **ADR** : non.

### D7 — L'échéance d'une invitation suit l'horloge injectée

- **Statut** : [DÉCISION — porteur du projet, 2026-12-24].
- **Choix** : aucun scénario ne change : ACC-29-S1 dit déjà « postérieure de 14 jours à sa date de création ». `inviter` calcule l'échéance depuis l'horloge injectée (tâche 6.2).
- **Justification** : l'expiration est déjà jugée par l'horloge injectée ; une seule horloge suffit à juger l'émission et l'acceptation. Sert ACC-29.
- **Alternatives écartées** : juger l'expiration par l'heure de la base — les tests de borne dépendraient de l'heure réelle.
- **Compromis** : `cree_le` reste écrit par la base : l'écart entre création et expiration se vérifie à la minute près [DÉCISION — porteur du projet, 2026-12-27].
- **ADR** : non.

## Risques

- Un test de borne qui dépend de l'heure réelle (ACC-29-S2, S3) → horloge fixée par `HorlogeReglable` et échéance posée en base à cet instant ; l'instant est pris 400 jours après l'heure de la base, à laquelle des politiques RLS comparent aussi l'échéance.
- Un test de concurrence instable (ACC-20-S6, S7, ACC-28-S7) → les tests existants tiennent le verrou depuis une seconde connexion et n'affirment que l'issue ; les renommer sans changer leur montage.
- Renommer des tests cités par la fiche → la tâche 4.1 met la fiche à jour dans le même lot, sinon `node scripts/verifier-docs.mjs` échoue.

## Écarts code / tests / specs / documentation

| Écart | Sources comparées | Traitement |
|---|---|---|
| ACC-01 de la spec de référence dit publics les seuls santé et identité ; ACC-12 et le code ajoutent les ressources statiques de l'IHM | ACC-01 ; ACC-12 ; `argos-server/src/main/resources/application.properties:651` | delta : ACC-01 (D1) |
| Tableau de DF-ACC-4 : la saisie contrôlée avant l'appartenance ; le code et ACC-05-S6 font l'inverse | fiche ; `inviter` | fiche corrigée (tâche 4.1) |
| Échéance d'une invitation sur l'horloge du serveur, `cree_le` sur celle de la base | `inviter` ; `V2__comptes_et_acces.sql` | ACC-29-S1 vérifiée à la minute près |
| Révocation d'une invitation inconnue ou d'un autre espace : 409 et non 404 | `revoquerInvitation` ; `argos-server/src/test/resources/securite/matrice-isolation.tsv:20` | conservé [DÉCISION — porteur du projet, 2026-12-24] ; ACC-30-S6 le décrit |
| La fiche ne dit pas que les numéros 17 et 18 du préfixe `ACC` sont réservés | fiche ; registre, « Identifiants réservés » | tâche 4.1 |
| ACC-09-S3 annonçait l'écran de connexion à tout 401 | fiche, « Règles métier » ; `argos-ui/src/session/garde.ts` | levé par ACC-09-S3, S6, S7 ; mention à retirer de la fiche (tâche 4.1) |

## Stratégie de vérification

Niveau « intégration » pour le serveur : application démarrée et base réelle, comme `argos-server/src/test/java/io/argos/api/comptes/InvitationsTest.java` et `argos-server/src/test/java/io/argos/api/comptes/EspacesEtRolesTest.java`, qui portent déjà des preuves de même nature (jetons réels, RLS sous `argos_app`). Niveau « composant » pour l'IHM : `argos-ui/tests/vues/sortie-session.spec.ts`.

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ACC-01-S1, S2 | intégration | `argos-server/src/test/java/io/argos/api/comptes/CheminsPublicsTest.java` pour la liste des chemins publics ; scénarios inchangés | réussi |
| ACC-03-S3, S4 | intégration | `EspacesEtRolesTest`, `acc03S3…` et `acc03S4…` ; le code de réponse est déjà prouvé par `argos-server/src/test/resources/securite/matrice-isolation.tsv:24-25` | réussi |
| ACC-03-S5, ACC-05-S6 | intégration | `EspacesEtRolesTest#acc03S5SaisieInvalideDUnNonMembre`, `InvitationsTest#acc05S6SaisieInvalideDUnNonMembre` | réussi |
| ACC-15-S1, S2 | unitaire | `argos-server/src/test/java/io/argos/audit/JournalRefusTest.java`, méthodes `sujetSansCompteBorne` et `auteursIndependants` | réussi |
| ACC-15-S3, S4 | unitaire | `JournalRefusTest`, `acc15S3…` et `acc15S4…` | réussi |
| ACC-04-S3 | intégration | `mcp/CloisonnementMcpTest#mcp04S1ProjetDUnAutreEspace` | réussi |
| ACC-05-S3 à S5 | intégration | `InvitationsTest`, `acc05S3…` à `acc05S5…` | réussi |
| ACC-09-S3, S6, S7 | composant | `argos-ui/tests/vues/sortie-session.spec.ts`, `argos-ui/tests/vues/focus-bandeaux.spec.ts` et `argos-ui/tests/garde.test.mjs`, titres renumérotés | réussi |
| ACC-20-S2 | intégration | `api/comptes/EspacesEtRolesTest#acc20S2DernierAdministrateurRetenu` (409 déjà affirmé) | réussi |
| ACC-20-S5 à S7 | intégration | `api/comptes/EspacesEtRolesTest#acc20S5DernierAdministrateurNiRetrogradeNiRetire`, `api/comptes/DefenseEnProfondeurTest#acc20S6DepartCroiseAvecUnePromotion`, `#acc20S7DepartsSimultanesDesDeuxAdministratrices` | réussi |
| ACC-21-S4 à S6 | intégration | `EspacesEtRolesTest`, `acc21S4…` à `acc21S6…` | réussi |
| ACC-24-S1, S3, S4 | intégration | `api/comptes/InvitationsTest` (409 déjà affirmé) | réussi |
| ACC-24-S6, S7 | intégration | `InvitationsTest`, `acc24S6…` et `acc24S7…` | réussi |
| ACC-25-S1 | intégration | `api/comptes/InvitationsTest#acc25S1InvitationsRecuesParPages` | réussi |
| ACC-28-S1 à S7 | intégration et service | `AcceptationEtRevocationDesInvitationsTest` (S1 à S4), `EspacesServiceTest` (S5, S6), `DefenseEnProfondeurTest` (S7) | réussi |
| ACC-29-S1 à S4 | intégration | `AcceptationEtRevocationDesInvitationsTest` (S1 à S3), `DureeDeValiditeDesInvitationsTest` (S4, profil de test) | réussi |
| ACC-30-S1 à S6 | intégration | `AcceptationEtRevocationDesInvitationsTest`, `acc30S1…` à `acc30S6…` | réussi |

## Documentation durable impactée

- [/docs/specifications/comptes-acces.md](/docs/specifications/comptes-acces.md) : en-tête (changement cité), règles métier (ACC-01, ACC-15, ACC-28 à ACC-30), critères d'acceptation, écarts constatés, questions ouvertes, traçabilité, mention des identifiants 17 et 18.
- [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de la capacité et inventaire OpenSpec.
- arc42 §8.1 : la réponse 401 selon la vue affichée (ACC-09-S3, S6). Aucune vue dessinée : aucun diagramme à reporter.

## Questions ouvertes

Aucune question propre à la conception ; Q-1 à Q-6 sont dans la proposition, avec leur réponse du 2026-12-24.
