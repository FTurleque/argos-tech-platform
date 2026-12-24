# Proposition : préciser les refus, les bornes et les rôles des comptes et des espaces

Type de changement : **documentaire** (spécification), avec des tests à écrire ou à renommer. Aucun code de production n'est modifié ici ; deux correctifs de code décidés par le porteur partent chacun dans une pull request à part (tâches 6.1 et 6.2). Parties touchées (carte des parties) : **Comptes, espaces, abonnements** (`workspace`), lue par les **Surfaces** (`api`, `mcp`) et l'**IHM** (`argos-ui`).

## Why — Pourquoi

La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md), section « comptes-acces », relève que la spec ne dit pas ce que le code applique : la gestion des rôles, des invitations et du nom d'un espace n'a pas de scénario pour l'appelant d'un autre espace, les bornes (120 caractères, 50 invitations en attente) n'ont pas de scénario à la valeur exacte, les refus métier ne nomment pas leur réponse 409, et l'acceptation, la durée de validité et la révocation d'une invitation n'ont aucune exigence. Elle relève aussi une contradiction entre ACC-01 et ACC-12. Le porteur a décidé de traiter la revue par un changement par capacité, contradictions et écarts avec le code d'abord, et que le texte le plus récent et le code l'emportent sur une exigence qu'ils contredisent : ACC-12 l'emporte sur ACC-01 [DÉCISION — porteur du projet, 2026-12-24].

## What Changes — Changements

- **ACC-01 modifiée** : « seuls l'état de santé, l'identité du serveur et les ressources statiques de l'IHM servie (ACC-12) restent publics » (Q-1).
- **ACC-03 modifiée** : ACC-03-S3 (non-membre : 404) et ACC-03-S4 (compte visé non membre : 409 `MEMBRE_INCONNU`) ajoutés ; ACC-03-S5 (non-membre qui n'envoie pas de rôle : 404 journalisé) ajouté sur décision du porteur, en avance sur le code (Q-3).
- **ACC-04 modifiée** : ACC-04-S3 ajouté (demande par le serveur MCP, que l'énoncé nomme sans scénario).
- **ACC-05 modifiée** : ACC-05-S3 (membre non administrateur : 403), ACC-05-S4 (non-membre : 404) et ACC-05-S5 (retrait d'un compte non membre : 409) ajoutés ; ACC-05-S6 (non-membre qui envoie une adresse mal formée ou aucun rôle : 404 journalisé) ajouté sur décision du porteur, en avance sur le code (Q-3).
- **ACC-09 modifiée** : ACC-09-S3 précisé (vue protégée) ; ACC-09-S6 (vue publique qui reste affichée) et ACC-09-S7 (écran du compte non créé) ajoutés, selon la décision du porteur du 2026-12-06.
- **ACC-15 modifiée** : l'énoncé porte sa valeur, 30 refus écrits par minute glissante et par auteur, réglable par `argos.audit.refus.par-minute` (Q-6) ; ACC-15-S3 (trentième et trente et unième refus) et ACC-15-S4 (limite réglée) ajoutés.
- **ACC-20 modifiée** : ACC-20-S2 nomme la réponse 409 ; ACC-20-S5 (dernier administrateur rétrogradé ou retiré), ACC-20-S6 (`DEPART_A_REFAIRE`) et ACC-20-S7 (départs simultanés) ajoutés.
- **ACC-21 modifiée** : ACC-21-S4 (1 et 120 caractères), ACC-21-S5 (121 caractères) et ACC-21-S6 (non-membre : 404) ajoutés.
- **ACC-24 modifiée** : ACC-24-S1, S3 et S4 nomment la réponse 409 ; ACC-24-S6 (cinquantième invitation admise) et ACC-24-S7 (non-membre : 404) ajoutés.
- **ACC-25 modifiée** : ACC-25-S1 reformulé (« la seconde page, avec une taille de page d'une invitation »), sans changement de sens.
- **ACC-28 ajoutée** : acceptation réservée au destinataire d'une invitation en attente et non expirée.
- **ACC-29 ajoutée** : durée de validité d'une invitation, 14 jours, réglable, validée à sa valeur (Q-2) ; refus à l'instant de l'expiration.
- **ACC-30 ajoutée** : révocation d'une invitation par le seul administrateur de l'espace ; le 409 `INVITATION_INACTIVE` d'une invitation inconnue ou d'un autre espace est conservé (Q-5).

Aucune rupture de contrat dans ce changement : chaque comportement est celui du code livré, sauf ACC-03-S5 et ACC-05-S6, que le code ne satisfait pas avant le correctif de la tâche 6.1 (400 au lieu de 404). Seuls les énoncés d'ACC-01 et d'ACC-15 changent ; ailleurs, des scénarios sont ajoutés ou précisés.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité nouvelle.

### Modified Capabilities — Capacités modifiées

- `comptes-acces` : ACC-01, ACC-03, ACC-04, ACC-05, ACC-09, ACC-15, ACC-20, ACC-21, ACC-24 et ACC-25 modifiées ; ACC-28, ACC-29 et ACC-30 ajoutées. ACC-28 est le premier numéro libre : la spec de référence va jusqu'à ACC-27, et ni les changements actifs, ni les archives, ni le registre [/docs/specifications/README.md](/docs/specifications/README.md) ne citent de numéro supérieur hors de ce changement (recherche du 2026-12-24). Les numéros 17 et 18 sont réservés par le registre et ne sont pas repris.

## Périmètre

### Inclus

| Constat de la revue | Type | Traitement |
|---|---|---|
| ACC-01 : « seuls santé et identité publics » contredit ACC-12 | d | ACC-01 réécrite : ACC-12 l'emporte (Q-1) |
| ACC-19 [PROPOSITION] alors que livrée | f | déjà [EXIGENCE] dans la spec de référence ; rien à faire |
| ACC-11, ACC-16 [PROPOSITION], recette R-7 restante | f | [PROPOSITION] conservé (décision du 2026-12-24) ; aucun autre statut à basculer : toutes les autres exigences de la spec sont [EXIGENCE] |
| ACC-05 : pas de scénario invitation expirée, révoquée, déjà acceptée ; 14 jours hors exigence | a, b | ACC-28, ACC-29 ([EXIGENCE], Q-2), ACC-30 ; ACC-05-S3 à S5 |
| ACC-04 : pas de scénario MCP | a | ACC-04-S3 |
| ACC-03 : non-membre qui gère les rôles | a | ACC-03-S3, ACC-03-S4 |
| ACC-21 : 1 à 120 sans scénario à 120 | b | ACC-21-S4, S5, S6 |
| ACC-24 : 50 sans scénario « 49 + 1 » | b | ACC-24-S6, S7 |
| ACC-24, ACC-20-S2 : code métier sans 409 | c | ACC-20-S2, ACC-24-S1, S3 et S4 précisés |
| ACC-09-S3 : 401 sur une vue publique | g | ACC-09-S3 précisé, ACC-09-S6, ACC-09-S7 (décision du porteur, 2026-12-06, Q-12 et Q-14 de la fiche) |
| ACC-25-S1 : formulation | c | ACC-25-S1 reformulé |
| Fiche : `inviter` valide l'adresse et le rôle avant l'appartenance | g | ACC-03-S5 et ACC-05-S6 écrivent l'ordre décidé (Q-3) ; correctif de code à part, tâche 6.1 |
| ACC-13, ACC-15, ACC-08 : valeurs dans les scénarios seulement | c | ACC-15 porte ses valeurs dans son énoncé (Q-6) ; ACC-13 et ACC-08 ne changent pas |

### Exclu

- **ACC-12** : non modifiée ; ACC-01 y renvoie.
- **ACC-13 et ACC-08 : valeurs présentes dans les scénarios seulement** (5 échecs, 60 secondes, 15 minutes ; renouvellement à 540 secondes) : elles ne changent pas [DÉCISION — porteur du projet, 2026-12-24] ; ACC-13 atteint déjà la limite de 500 caractères et demande une scission, à traiter à part.
- **ACC-02, ACC-07, ACC-08, ACC-10, ACC-23 non atomiques** (plusieurs comportements par énoncé) : leur scission déplace des scénarios sous d'autres identifiants ; elle n'est pas simple : hors périmètre.
- **Identifiants 17 et 18** : le registre dit déjà qu'ils ne sont attribués à aucune exigence ; la fiche ne le dit pas. Correction de la fiche, inscrite en tâche, sans delta.
- **Conservation des invitations closes** (Q-16 de la fiche) : renvoyée à plus tard par le porteur le 2026-12-05.
- **Unicité de l'adresse e-mail** (Q-18 de la fiche) : hors de la revue.
- Aucune modification du code dans ce changement. Les deux correctifs décidés, l'appartenance contrôlée avant la saisie dans `inviter` et `changerRole` (Q-3) et l'échéance d'une invitation calculée depuis l'horloge injectée (Q-4), partent chacun dans une pull request à part, avec son test (tâches 6.1 et 6.2).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Administrateur d'espace | invite, révoque, change un rôle, renomme (ACC-03, ACC-05, ACC-21, ACC-24, ACC-30) | [EXISTANT] |
| Membre lecteur ou contributeur | reçoit 403 sur ces opérations ; quitte l'espace (ACC-20) | [EXISTANT] |
| Compte non membre, dont l'administrateur d'un autre espace | reçoit 404 sur l'espace, 409 quand il vise par son propre espace un objet d'un autre | [EXISTANT] |
| Destinataire d'une invitation | accepte tant qu'elle est en attente et non expirée (ACC-28, ACC-29) | [EXISTANT] |
| Porteur du projet | a décidé le découpage de la revue et la règle des statuts, et répondu à Q-1 à Q-6 | [DÉCISION] 2026-12-24 |

Surfaces : l'API REST porte tous les refus décrits. L'IHM et le client desktop, qui l'embarque, présentent ces refus (ACC-09, ACC-23) ; ACC-09-S6 et S7 valent pour les deux. Le serveur MCP est en lecture seule (ARCH-0059) : il n'expose ni invitation, ni rôle, ni renommage ; seul ACC-04-S3 le concerne.

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Un changement par capacité ; statuts selon la preuve | [DÉCISION] | porteur du projet, 2026-12-24, [/docs/specifications/revue-2026-12-24.md](/docs/specifications/revue-2026-12-24.md), « Décisions du porteur » |
| ACC-12 l'emporte sur ACC-01 ; invitation valable 14 jours, validée à sa valeur | [DÉCISION] | porteur du projet, 2026-12-24, même section, second tableau |
| Recommandation de chaque proposition suivie (Q-3 à Q-6) ; un correctif de code part dans une pull request à part, avec son test | [DÉCISION] | porteur du projet, 2026-12-24, même section, « Autres questions des propositions » |
| 30 refus écrits par minute glissante et par auteur, réglable | [EXISTANT] | `argos-server/src/main/resources/application.properties:390` ; `argos-server/src/main/java/io/argos/audit/JournalRefus.java:50` ; `argos-server/src/test/java/io/argos/audit/JournalRefusTest.java:80-93` |
| Non-membre : `NON_MEMBRE`, 404 `INTROUVABLE`, journalisé ; rôle insuffisant : 403 `INTERDIT` | [EXISTANT] | `argos-server/src/main/java/io/argos/workspace/EspacesService.java:91-106` ; `argos-server/src/main/java/io/argos/api/GestionErreurs.java:47-55` |
| Toute règle métier violée répond 409 avec son code | [EXISTANT] | `argos-server/src/main/java/io/argos/api/GestionErreurs.java:69-72` |
| Compte visé non membre de l'espace : `MEMBRE_INCONNU` | [EXISTANT] | `argos-server/src/main/java/io/argos/workspace/EspacesService.java:427-437` ; `argos-server/src/test/resources/securite/matrice-isolation.tsv:23-25` |
| Dernier administrateur ; départ à refaire | [EXISTANT] | `argos-server/src/main/java/io/argos/workspace/EspacesService.java:176-178`, `192-194`, `211-232`, `457-464` |
| Nom de 1 à 120 caractères, espaces de bord retirés, contrôlé après l'appartenance | [EXISTANT] | `argos-server/src/main/java/io/argos/workspace/EspacesService.java:125-144` ; `argos-server/src/main/resources/db/migration/V2__comptes_et_acces.sql:35` |
| 50 invitations en attente et non expirées au plus | [EXISTANT] | `argos-server/src/main/java/io/argos/workspace/EspacesService.java:74-75`, `277-281` ; `argos-server/src/test/java/io/argos/api/comptes/InvitationsTest.java:163-176` |
| Validité de 14 jours, réglable | [EXISTANT] | `argos-server/src/main/java/io/argos/workspace/EspacesService.java:70-71`, `259-261` ; `argos-server/src/main/resources/application.properties:671` ; fiche, DF-ACC-4 |
| Acceptation : destinataire seul, en attente, non expirée à l'instant près | [EXISTANT] | `argos-server/src/main/java/io/argos/workspace/EspacesService.java:338-369` ; fiche, DF-ACC-5 et DF-ACC-6 |
| Révocation d'une invitation : en attente seulement, dans l'espace de l'adresse | [EXISTANT] | `argos-server/src/main/java/io/argos/workspace/EspacesService.java:303-311` ; `argos-server/src/test/resources/securite/matrice-isolation.tsv:19-20` |
| MCP : projet d'un autre espace, `INTROUVABLE` et refus journalisé | [EXISTANT] | `argos-server/src/main/java/io/argos/mcp/GardeAppels.java:131-138` ; `mcp/CloisonnementMcpTest#mcp04S1ProjetDUnAutreEspace` |
| 401 de l'API : vue protégée remplacée, vue publique conservée, écran du compte non créé remplacé sans retour | [DÉCISION] | porteur du projet, 2026-12-06 (Q-12, Q-14 de la [fiche](/docs/specifications/comptes-acces.md)) ; `argos-ui/src/session/garde.ts:27-41` ; `argos-ui/tests/vues/sortie-session.spec.ts` |
| Chemins servis sans session | [EXISTANT] | `argos-server/src/main/resources/application.properties:649-650` ; `argos-server/src/test/java/io/argos/api/comptes/CheminsPublicsTest.java:62-64` |

## Écarts constatés

- **ACC-01 et ACC-12.** La spec de référence dit dans ACC-01 : « seuls l'état de santé et l'identité du serveur restent publics ». ACC-12, plus récente : le serveur sert « sans session les seules ressources statiques de l'IHM » et refuse « toute autre route hors santé et identité du serveur ». Le code suit ACC-12 : la permission publique couvre l'identité, deux sondes de santé et cinq chemins statiques de l'IHM (`argos-server/src/main/resources/application.properties:649`), liste fermée que `CheminsPublicsTest` impose. Le delta réécrit ACC-01 [DÉCISION — porteur du projet, 2026-12-24] ; Q-7 de la fiche est close par la tâche 4.1.
- **Contrôle de saisie avant l'appartenance.** `inviter` valide l'adresse et le rôle, et `changerRole` la présence du rôle, avant de contrôler l'appartenance (`argos-server/src/main/java/io/argos/workspace/EspacesService.java:245-252` et `169-172`) : un non-membre qui envoie une saisie invalide reçoit 400 et non 404, sans refus journalisé. `renommer` contrôle l'appartenance d'abord (lignes 126-127). ACC-03-S5 et ACC-05-S6 exigent 404 et le refus journalisé [DÉCISION — porteur du projet, 2026-12-24] : le code livré ne les satisfait pas avant le correctif de la tâche 6.1.
- **Deux horloges pour une invitation.** L'échéance est calculée par l'heure de la base (`now() + make_interval`, `argos-server/src/main/java/io/argos/workspace/EspacesService.java:259-261`), alors que l'expiration est jugée par l'horloge injectée du serveur (lignes 271, 318 et 350). L'échéance se calcule depuis l'horloge injectée [DÉCISION — porteur du projet, 2026-12-24] : correctif de code à part, tâche 6.2.
- **Révocation d'une invitation inconnue ou d'un autre espace** : 409 `INVITATION_INACTIVE`, alors qu'une acceptation dans le même cas répond 404 (`argos-server/src/main/java/io/argos/workspace/EspacesService.java:303-311` et `343-346`). Le 409 est conservé [DÉCISION — porteur du projet, 2026-12-24] ; ACC-30-S6 le décrit.
- **Preuves manquantes** : aucun test ne joue un nom de 120 caractères, l'instant exact de l'expiration, une durée de validité réglée, la révocation d'une invitation expirée ni le motif journalisé d'un non-membre sur les routes de rôles, ni le trentième et le trente et unième refus d'un auteur au réglage par défaut (`JournalRefusTest` règle sa propre limite à 3) ; ACC-28-S5 et S6 ne sont prouvés qu'au niveau du service (`argos-server/src/test/java/io/argos/workspace/EspacesServiceTest.java`). Les tâches les ajoutent.

## Impact

- **Composants** (noms de arc42 §5) : `workspace`, `API & Security`, `Vue.js 3 SPA`, sans modification de code ; tests de `argos-server` et de `argos-ui`.
- **Contrats d'interface** (OpenAPI, MCP, webhooks, événements) : aucun changement ; `argos-ui/src/api/openapi.json` décrit déjà ces codes de réponse. Le correctif de la tâche 6.1 change la réponse d'un non-membre à saisie invalide, de 400 à 404, sur deux routes : codes déjà déclarés.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : aucun changement du modèle de droits ; les scénarios écrivent les refus existants (401, 403, 404, 409), et ACC-03-S5 et ACC-05-S6 l'ordre « appartenance avant saisie » des autres routes.
- **Exploitation et observabilité** : aucun changement ; `argos.invitations.validite-jours` et `argos.invitations.en-attente-max` existent déjà.
- **Documentation durable à mettre à jour** : fiche [/docs/specifications/comptes-acces.md](/docs/specifications/comptes-acces.md) (en-tête, règles métier, critères d'acceptation, écarts, questions, traçabilité) ; registre [/docs/specifications/README.md](/docs/specifications/README.md) (ligne de la capacité, inventaire OpenSpec).
- **ADR** : aucun ; SEC-0055 et SEC-0057 (Acceptés) sont appliqués tels quels. Aucun effet coûteux à inverser.

## Conception requise

Non applicable — le changement ne modifie aucun comportement exécutable : il écrit dans la spec ce que le code fait déjà, et ajoute des tests. Les vues en vigueur de la fiche (DF-ACC-4 à DF-ACC-7) décrivent déjà ces comportements ; `design.md` porte les preuves `chemin:ligne`.

## Questions ouvertes

Les six questions ont leur réponse [DÉCISION — porteur du projet, 2026-12-24] ; aucune ne reste ouverte.

| ID | Question | Bloquante ? | Destinataire | Réponse |
|---|---|---|---|---|
| Q-1 | ACC-01 et ACC-12 se contredisent sur ce qui est public. Laquelle l'emporte ? Recommandation : ACC-12, que le code et `CheminsPublicsTest` appliquent ; ACC-01 dirait alors « seuls l'état de santé, l'identité du serveur et les ressources statiques de l'IHM servie (ACC-12) restent publics ». Reprend Q-7 de la fiche. | non : aucune des deux n'est réécrite | porteur du projet | répondue le 2026-12-24 : ACC-12 l'emporte ; ACC-01 est réécrite dans le delta |
| Q-2 | La durée de validité de 14 jours d'une invitation, présente dans le code et la fiche sans décision, devient-elle une exigence (ACC-29) ? Recommandation : oui, à sa valeur actuelle, comme les limites validées le 2026-12-24. | non : ACC-29 reste [PROPOSITION] | porteur du projet | répondue le 2026-12-24 : 14 jours validés à leur valeur ; ACC-29 est [EXIGENCE] |
| Q-3 | Un non-membre qui envoie une adresse, un rôle ou un corps invalide reçoit 400 avant le contrôle d'appartenance (`inviter`, `changerRole`), alors que `renommer` répond 404. Aligner sur 404 d'abord ? Recommandation : oui, par un correctif séparé avec son test ; rien n'est révélé aujourd'hui, mais l'ordre « appartenance avant saisie » est celui des autres routes. | non | porteur du projet | répondue le 2026-12-24 : oui, correctif de code séparé avec son test (tâche 6.1) ; ACC-03-S5 et ACC-05-S6 écrivent le comportement décidé |
| Q-4 | L'échéance d'une invitation suit l'heure de la base, son expiration l'horloge du serveur. Calculer l'échéance depuis l'horloge injectée ? Recommandation : oui, par un changement de dette séparé ; sans effet tant que les deux horloges concordent. | non | porteur du projet | répondue le 2026-12-24 : oui, correctif de code séparé avec son test (tâche 6.2) |
| Q-5 | Révoquer une invitation inconnue, ou celle d'un autre espace, répond 409 `INVITATION_INACTIVE` et non 404. Conserver ? Recommandation : conserver ; la réponse est la même dans les deux cas et ne révèle rien, et la matrice d'isolation l'atteste. | non : ACC-30-S6 décrit le code | porteur du projet | répondue le 2026-12-24 : le 409 `INVITATION_INACTIVE` est conservé |
| Q-6 | Faut-il remonter dans l'énoncé d'ACC-13, ACC-15 et ACC-08 les valeurs que seuls leurs scénarios portent ? Recommandation : oui pour ACC-15 (30 refus par minute, réglable) ; ACC-13 demande une scission, à traiter à part. | non : hors périmètre | porteur du projet | répondue le 2026-12-24 : ACC-15 porte ses valeurs dans son énoncé ; ACC-13 et ACC-08 ne changent pas |
