# Fiche capacité : `comptes-acces`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `ACC` ; les numéros 17 et 18 sont réservés par le [registre](README.md) et ne désignent aucune exigence |
| Spec de référence | [`/openspec/specs/comptes-acces/spec.md`](/openspec/specs/comptes-acces/spec.md) |
| Changements archivés | [`2026-11-17-gerer-comptes-et-acces`](/openspec/changes/archive/2026-11-17-gerer-comptes-et-acces/proposal.md) (ACC-01 à ACC-06) ; [`2026-11-18-connecter-ihm-oidc`](/openspec/changes/archive/2026-11-18-connecter-ihm-oidc/proposal.md) (ACC-07 à ACC-10) |
| Changements archivés, suite | [`rendre-portail-deployable`](/openspec/changes/archive/2026-11-25-rendre-portail-deployable/proposal.md) (ACC-11 à ACC-13) ; [`durcir-autorisations-et-debits`](/openspec/changes/archive/2026-11-25-durcir-autorisations-et-debits/proposal.md) (ACC-14) ; [`2026-11-27-retenir-importer-et-paginer`](/openspec/changes/archive/2026-11-27-retenir-importer-et-paginer/proposal.md) (ACC-15) |
| Changement archivé du 2026-12-07 | [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) (ACC-07 modifiée) |
| Changement archivé du 2026-12-09 | [`appliquer-reliquats-documentation`](/openspec/changes/archive/2026-12-09-appliquer-reliquats-documentation/proposal.md) (ACC-02 modifiée : S3 à S5) |
| Changements archivés du 2026-12-09, suite | [`exiger-https-portail-distant`](/openspec/changes/archive/2026-12-09-exiger-https-portail-distant/proposal.md) (ACC-11 modifiée, ACC-16 ; recette R-7 depuis un second poste : changement [`recetter-deploiement-nas-et-postes`](/openspec/changes/recetter-deploiement-nas-et-postes/proposal.md)) ; [`durcir-ia-invitations-et-liens-desktop`](/openspec/changes/archive/2026-12-09-durcir-ia-invitations-et-liens-desktop/proposal.md) (ACC-19 ; migration `V40__lecture_invitations_reservee_aux_administrateurs.sql`) |
| Changement archivé du 2026-12-13 | [`completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md) (ACC-20 à ACC-25) |
| Changement archivé du 2026-12-18 | [`mettre-en-cache-les-fichiers-de-l-ihm`](/openspec/changes/archive/2026-12-18-mettre-en-cache-les-fichiers-de-l-ihm/proposal.md) (ACC-26) |
| Changement archivé du 2026-12-22 | [`retirer-inscription-ouverte`](/openspec/changes/archive/2026-12-22-retirer-inscription-ouverte/proposal.md) (ACC-02 modifiée, ACC-27) |
| Changement archivé du 2026-12-27 | [`preciser-refus-et-roles-des-comptes`](/openspec/changes/archive/2026-12-27-preciser-refus-et-roles-des-comptes/proposal.md) (ACC-01, ACC-03 à ACC-05, ACC-09, ACC-15, ACC-20, ACC-21, ACC-24 et ACC-25 modifiées, ACC-28 à ACC-30) |
| Statut de la capacité | livrée |
| Composants (arc42 §5) | `API & Security`, `workspace`, `audit` ; `Vue.js 3 SPA` et `Client desktop Electron` (ACC-07 à ACC-10) |

## Objectif

[EXISTANT — `api/comptes/ParcoursComptesEtAccesTest`, `api/comptes/EspacesEtRolesTest`, `api/comptes/InvitationsTest`] Permettre à toute personne invitée de se connecter à Argos, de créer son espace et d'y inviter d'autres utilisateurs, chacun ne voyant que ce que ses rôles autorisent.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur | se connecte, crée son espace, rejoint un espace sur invitation | [EXISTANT] — `api/comptes/PremiereConnexionTest#premiereConnexionCreeLeCompteSansEspace`, `api/comptes/EspacesEtRolesTest#creationDUnEspace`, `api/comptes/InvitationsTest#invitationAccepteeDonneUnAccesEnLectureSeule` ; connexion depuis l'IHM : E2E `e2e/tests/connexion.spec.ts` ; création d'espace, acceptation d'une invitation et départ dans « Espaces » (ACC-20, ACC-23) : `argos-ui/tests/vues/espaces.spec.ts`, E2E `e2e/tests/espaces.spec.ts` ; GEN-0062 (Accepté) |
| Administrateur d'espace | invite, attribue et révoque les rôles de son espace | [EXISTANT] — `api/comptes/InvitationsTest#invitationAccepteeDonneUnAccesEnLectureSeule`, `#revocationImmediate`, `api/comptes/EspacesEtRolesTest#administrateurChangeUnRole`, `#gestionDesRolesParUnContributeurInterdite` ; écrans de la page d'un espace (ACC-21, ACC-23) : `argos-ui/tests/vues/espaces.spec.ts`, E2E `e2e/tests/espaces.spec.ts` ; SEC-0055 (Accepté) |
| Administrateur plateforme | gère les catalogues et l'exploitation, sans accès implicite aux données des espaces | [DÉCISION] du porteur, 2026-12-22 — SEC-0055 (Accepté), point 1 ; droits par rôle vérifiés par `argos-server/src/test/resources/securite/matrice-roles.tsv` ; [EXISTANT] pour l'accès réservé aux métriques et à la santé détaillée : `argos-server/src/main/java/io/argos/api/security/PolitiqueAdminPlateforme.java`, `api/comptes/PremiereConnexionTest#administrateurPlateformeInitial` |
| Fournisseur d'identité OIDC (Keycloak) | authentifie les utilisateurs | [DÉCISION] Q-1 — SEC-0057, GEN-0026, SEC-0057 (Acceptés) |

## Périmètre et exclusions

Inclus :

- Connexion, création de compte, espaces, rôles, invitations, révocation.
- Contrôle d'accès de l'API REST ; le serveur MCP réutilise ces règles (change `exposer-serveur-mcp`).
- [EXISTANT] — `argos-ui/tests/session.test.mjs`, `argos-desktop/test/connexion.test.js`, `e2e/tests/connexion.spec.ts`, `e2e/desktop/connexion.spec.ts` : connexion, renouvellement et déconnexion dans `argos-ui` et `argos-desktop` (Authorization Code + PKCE S256), garde des vues, écrans de connexion, de session expirée et de refus (ACC-07 à ACC-10).

Exclus :

- La persistance de la session entre deux lancements du client desktop (SEC-0057, Accepté ; question Q-5).
- Le déploiement de Keycloak sur le Synology.
- La facturation et les offres payantes : aucune décision (GEN-0062).
- La suppression de compte et l'export des données (RGPD) : changement dédié à créer.

[EXIGENCE — [`completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md), ACC-20 à ACC-25 ; décision du porteur, 2026-12-12] Dans l'IHM, « Paramètres » > « Espaces » (`#/espaces`, `argos-ui/src/views/EspacesView.vue`) montre les espaces de la personne et son rôle, les invitations reçues avec le nom de l'espace, et la création d'un espace ; le menu porte le nombre d'invitations reçues. La page d'un espace (`#/espaces/{id}`, `EspaceView.vue`) réunit ses parties, choisies par `?partie=` : membres (changer un rôle, retirer), invitations (émettre, suivre, révoquer ; administrateur seul), rappels du radar (RAD-11) et veille réglementaire (REG-12, REG-13, fiche [`veille-reglementaire`](veille-reglementaire.md)) ; l'administrateur y renomme l'espace et tout membre peut le quitter. Les invitations reçues se lisent par pages. Baisser son propre rôle se confirme. ARGOS n'envoie aucun e-mail d'invitation : la page le dit. Aucun écran ne supprime un espace.

## Préconditions et déclencheurs

Royaume Keycloak `argos` configuré, inscription libre désactivée ; `ARGOS_OIDC_URL` renseignée (GEN-0026, SEC-0057). Premier administrateur plateforme désigné par `ARGOS_ADMIN_EMAIL`.

[EXISTANT — `argos-desktop/src/reglages-emballes.js`, `argos-desktop/test/reglages-emballes.test.js`, `argos-ui/tests/session.test.mjs`, `api/comptes/RoyaumeLivreTest`] Côté clients : l'IHM lit l'émetteur public et le client public dans la réponse de `GET /api/v1/system/info` (`oidcIssuer`, `oidcClientId`), réglés par `ARGOS_OIDC_ISSUER_PUBLIC` (par défaut `ARGOS_OIDC_URL`) et `argos.ui.oidc.client-id` (`argos-ui`) ; le desktop résout l'émetteur à l'exécution, dans cet ordre : variable `ARGOS_OIDC_URL` du poste, valeur de son emballage, réglage conservé sur le poste (`reglages-poste.json`), défaut `http://localhost:8180/realms/argos` (ARCH-0061, Accepté ; `argos-desktop/src/reglages-emballes.js`). Client `argos-ui` du royaume livré : adresse de retour `<ARGOS_PUBLIC_URL>/`, origines web `<ARGOS_PUBLIC_URL>` et `app://argos`, redirection `http://127.0.0.1/argos/retour` (port libre), fin de session `<ARGOS_PUBLIC_URL>/`, PKCE S256 obligatoire, aucun joker.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Jeton OIDC | identité de l'utilisateur (sujet, nom, e-mail vérifié) | signature, émetteur, audience `argos-server`, expiration (ACC-01) | [EXISTANT] — `api/comptes/AuthentificationTest` |
| Adresse e-mail enregistrée du compte (`compte.email`) | l'adresse que le fournisseur déclare vérifiée dans le dernier jeton, normalisée en minuscules, ou aucune | écrite à la création du compte et mise à jour à chaque connexion si elle change (ALR-08) ; effacée pour tous les comptes par la migration V24, réécrite à la connexion suivante | [EXISTANT] — `alerting/AdresseVerifieeTest` |
| Invitation | espace, e-mail du destinataire, rôle, expiration (14 jours par défaut) | émise par un administrateur d'espace ; acceptée par le titulaire de l'e-mail vérifié (ACC-05, ACC-28) ; durée réglée par `argos.invitations.validite-jours` (ACC-29) ; la liste d'un espace, tous états, est une page `{items, page, size, total}` triée par date de création puis identifiant (PERF-07, ARCH-0059) ; la conservation des invitations closes reste une question ouverte | [EXISTANT] — `api/comptes/InvitationsTest` ; page : `api/comptes/InvitationsTest#perf07S1InvitationsParPages`, `#perf07S4ReponseAuFormatPage` (changement archivé le 2026-12-08, [`borner-listes-mcp-et-invitations`](/openspec/changes/archive/2026-12-08-borner-listes-mcp-et-invitations/proposal.md)) |
| Entrée du journal des refus | compte, méthode et chemin, motif, horodatage | aucune donnée de la ressource (ACC-06) | [EXISTANT] — `api/comptes/JournalRefusTest` |
| Réponse publique d'identité du serveur | `application`, `version`, `apiVersion`, `oidcIssuer` (émetteur public), `oidcClientId` ; aucune donnée d'utilisateur | lue par l'IHM avant toute connexion ; sans réponse valable en 5 secondes, aucune connexion n'est tentée et l'application s'ouvre sur l'erreur ; la page annonce le démarrage pendant cette attente (ACC-11, ACC-01-S2) | [EXISTANT] — `api/comptes/AuthentificationTest`, `argos-ui/tests/session.test.mjs`, `demarrage.test.mjs` |
| Retour du fournisseur dans l'IHM | `code`, `state` (ou `error`) | state égal à celui de la demande ; `iss`, s'il est présent, égal à l'émetteur (RFC 9207) ; adresse nettoyée ; message de refus choisi dans une liste fixe ; à « Se connecter » comme au retour, la découverte et l'échange du code sont abandonnés après 5 secondes chacun sans réponse, et l'erreur s'affiche ; l'issue d'une tentative remplacée ou suivie d'une déconnexion est ignorée (ACC-07) | [EXISTANT] — `argos-ui/tests/oidc.test.mjs`, `session.test.mjs` ; E2E `e2e/tests/connexion.spec.ts` ; délai de 5 secondes (`DELAI_APPEL_MS` de `argos-ui/src/api/delais.ts`) : [EXISTANT] — `argos-ui/tests/session.test.mjs` |
| Jetons de l'IHM | jeton d'accès, de renouvellement, d'identité | en mémoire seulement ; renouvelés avant expiration ; la réponse d'un renouvellement arrivée après la déconnexion, l'expiration ou une reconnexion est ignorée (ACC-08) | [EXISTANT] — `argos-ui/tests/session.test.mjs`, `securite-session.test.mjs` ; E2E `e2e/tests/connexion.spec.ts` |
| Appel de l'API par l'IHM | `Authorization: Bearer` | sur tout `/api/v1` sauf `/api/v1/system/info` (ACC-09) ; le refus d'un appel dont la session s'est close est sans effet sur l'IHM, et une vue de recherche ou un projet créé n'est pas affiché si la session est close, ou l'adresse affichée changée, avant son affichage (ACC-08, ACC-09) | [EXISTANT] — `argos-ui/tests/autorisation.test.mjs`, `tests/vues/sortie-session.spec.ts` ; `api/comptes/ClientIhmOidcTest` ; E2E `e2e/tests/connexion.spec.ts` |

API : `/api/v1/moi`, `/api/v1/espaces`, `/api/v1/espaces/{espaceId}/nom` (PUT), `/api/v1/espaces/{espaceId}/depart` (POST), `/api/v1/espaces/{espaceId}/membres`, `/api/v1/espaces/{espaceId}/invitations`, `/api/v1/invitations` ; contrat publié sur `/q/openapi` (`api/comptes/ContratOpenApiTest`).

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Authentification obligatoire ; seuls l'état de santé, l'identité du serveur et les ressources statiques de l'IHM servie (ACC-12) restent publics | ACC-01 | SEC-0057 (Accepté) ; décision du porteur, 2026-12-24 | [EXIGENCE] — `api/comptes/AuthentificationTest`, `api/comptes/CheminsPublicsTest` |
| La base ne rend les invitations d'un espace, et par elles le compte de leur auteur, qu'aux administrateurs de cet espace et au destinataire de chaque invitation, même pour une requête qui contourne le service ; un lecteur ou un contributeur ne les lit pas ; un rôle retiré s'applique à la requête suivante | ACC-19 | AUD-DOC-41 ; ADR-0016 ; décisions du porteur du projet, 2026-12-05 (Q-1, Q-2) | [EXISTANT — migration V40 : politique `invitation_lecture`, fonction `argos_compte_visible`] ; `api/comptes/DefenseEnProfondeurTest#lectureDesInvitationsReserveeAuxAdministrateursEtAuDestinataire`, `#auteurDUneInvitationInvisibleDUnMembreNonAdministrateur` |
| Création du compte à la première connexion, quand l'inscription est admise | ACC-02 | GEN-0062 (Accepté) | [EXISTANT] — `api/comptes/PremiereConnexionTest` |
| Inscription sur invitation : compte créé seulement pour un e-mail vérifié destinataire d'une invitation en attente, ou pour l'administrateur plateforme initial (`ARGOS_ADMIN_EMAIL`) ; toute autre personne authentifiée reçoit 403 `INSCRIPTION_SUR_INVITATION` sans compte. Aucun réglage ne dispense d'invitation : seul un administrateur invite des utilisateurs, et un réglage `argos.comptes.inscription=ouverte` n'a aucun effet | ACC-02 | Q-2 (2026-11-16) ; Q-9 (2026-12-05) ; porteur du projet, 2026-12-19 | [DÉCISION] — implémentée (`workspace/ComptesService`), vérifiée par `api/comptes/PremiereConnexionTest` (ACC-02-S3, S4) et `api/comptes/InscriptionSurInvitationSeuleTest` (ACC-02-S5) |
| Une personne n'a qu'un compte : un sujet OIDC n'a jamais deux comptes, la reconnexion renvoie le compte existant ; l'adresse e-mail vérifiée n'est pas unique en base (Q-18) | ACC-27 | porteur du projet, 2026-12-19 | [DÉCISION] — contrainte `compte.sujet_oidc` unique (`V2__comptes_et_acces.sql`), prouvée par `api/comptes/CompteUniqueParSujetTest` |
| Profil de veille `developpeur` activé à la création du compte | ACC-02, PRF-01 | Q-3 (2026-11-16) | [DÉCISION] — implémentée : l'événement `CompteCree` active le profil dans les préférences du compte (`io.argos.api.preference.ActivationProfilParDefaut`) |
| Espaces et rôles ; un espace garde au moins un administrateur, y compris en cas de changements concurrents (verrou de la ligne de l'espace) ; un non-membre qui gère un rôle reçoit 404, même quand sa saisie est invalide, et un administrateur qui vise le membre d'un autre espace, 409 `MEMBRE_INCONNU` | ACC-03, ACC-20 | SEC-0055 ; décision du porteur, 2026-12-24 (ACC-03-S5) | [EXISTANT] — `api/comptes/EspacesEtRolesTest`, `api/comptes/DefenseEnProfondeurTest` |
| Cloisonnement par espace, dans le service et par la RLS, pour l'API comme pour le serveur MCP | ACC-04 | SEC-0055 | [EXISTANT] — `api/comptes/CloisonnementTest`, `api/comptes/CouvertureRlsTest`, `mcp/CloisonnementMcpTest` |
| Accès refusé à un autre espace : « introuvable » (404) | ACC-04 | Q-4 (2026-11-16) | [DÉCISION] — implémentée |
| Un administrateur invite avec un rôle et retire un membre, avec effet dès la requête suivante ; un autre membre reçoit 403, un non-membre 404 avant tout contrôle de saisie, et le retrait d'un compte qui n'est pas membre de l'espace, 409 `MEMBRE_INCONNU` | ACC-05 | SEC-0055 ; décision du porteur, 2026-12-24 (ACC-05-S6) | [EXISTANT] — `api/comptes/InvitationsTest` |
| Seul le titulaire de l'adresse vérifiée accepte une invitation, tant qu'elle est en attente et non expirée ; pour toute autre personne elle est introuvable (404), comme un identifiant inconnu | ACC-28 | ACC-05 ; DF-ACC-5, DF-ACC-6 | [EXIGENCE] — `api/comptes/AcceptationEtRevocationDesInvitationsTest`, `workspace/EspacesServiceTest`, `api/comptes/DefenseEnProfondeurTest` |
| Une invitation expire 14 jours après son émission, durée réglable par `argos.invitations.validite-jours` ; à l'instant de l'expiration elle n'est plus acceptée ni affichée parmi les invitations reçues ; l'échéance et l'expiration suivent l'horloge du serveur | ACC-29 | décision du porteur, 2026-12-24 | [EXIGENCE] — `api/comptes/AcceptationEtRevocationDesInvitationsTest`, `api/comptes/DureeDeValiditeDesInvitationsTest` |
| Le seul administrateur de l'espace révoque une invitation en attente, expirée ou non ; une invitation close, inconnue ou d'un autre espace répond 409 `INVITATION_INACTIVE` | ACC-30 | ACC-05 ; décision du porteur, 2026-12-24 (ACC-30-S6) | [EXIGENCE] — `api/comptes/AcceptationEtRevocationDesInvitationsTest` |
| Tout membre quitte un espace ; le seul administrateur reçoit 409 `DERNIER_ADMINISTRATEUR`, qu'il parte, se rétrograde ou se retire ; un rôle changé pendant la demande, 409 `DEPART_A_REFAIRE` ; un membre ne supprime en base que sa propre appartenance | ACC-20 | décision du porteur, 2026-12-12 ; SEC-0055 | [EXISTANT — migration V59, politique `appartenance_depart`] — `api/comptes/EspacesEtRolesTest`, `api/comptes/DefenseEnProfondeurTest` |
| L'administrateur renomme l'espace, de 1 à 120 caractères ; un non-membre reçoit 404 avant tout contrôle du nom | ACC-21 | décision du porteur, 2026-12-12 | [EXISTANT] — `api/comptes/EspacesEtRolesTest` |
| Le destinataire d'une invitation en attente et non expirée lit le nom de l'espace, rien d'autre de l'espace | ACC-22 | SEC-0055 | [EXISTANT — migration V59, fonction `argos_nom_espace_invite`] — `api/comptes/InvitationsTest`, `api/comptes/DefenseEnProfondeurTest` |
| Une invitation est refusée, 409, pour l'adresse d'un membre (`DEJA_MEMBRE`), pour une adresse qu'une invitation de l'espace attend déjà (`INVITATION_DEJA_EMISE`) ou au-delà de 50 invitations en attente par espace (`INVITATIONS_TROP_NOMBREUSES`, `argos.invitations.en-attente-max`) ; la cinquantième est admise ; les invitations expirées ou closes ne comptent pas ; un non-membre reçoit 404, sans aucun de ces codes | ACC-24 | décision du porteur, 2026-12-13 | [EXISTANT] — `api/comptes/InvitationsTest` |
| Les invitations reçues sont une page `{items, page, size, total}`, de la plus ancienne à la plus récente | ACC-25 | décision du porteur, 2026-12-13 ; ARCH-0059 | [EXISTANT] — `api/comptes/InvitationsTest` |
| Journal des refus d'accès, unique pour toute l'API (espaces, impacts, inventaires, abonnements, exploitation) | ACC-06, COR-08 | SEC-0055 | [EXISTANT] — `api/comptes/JournalRefusTest` |
| Toute vue de l'IHM sauf « À propos » exige une session obtenue par code d'autorisation + PKCE S256, state vérifié ; la racine ouvre « Ma veille » | ACC-07 | SEC-0057 (Acceptés) ; porteur, 2026-12-05 | [EXISTANT] — `argos-ui/tests/garde.test.mjs`, `e2e/tests/connexion.spec.ts` ; « À propos » et racine : [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) |
| Jetons en mémoire seulement, renouvelés avant expiration, oubliés à la déconnexion ; « session expirée » si le renouvellement échoue ; à la déconnexion, l'écran de connexion remplace la vue affichée, publique ou protégée ; ensuite, tant qu'aucune autre session ne s'est ouverte, ni le retour par l'historique ni le clic sur la notification d'une alerte ne retiennent une vue de la session close, à la différence d'une adresse ouverte par la personne (ACC-07) ; sur le portail web rechargé, une entrée d’avant le rechargement garde son adresse de retour | ACC-08 | SEC-0057 (Accepté) ; demande du lot 7 ; porteur, 2026-12-05 (Q-10), 2026-12-06 (Q-13) | [EXISTANT] — `argos-ui/tests/session.test.mjs`, `securite-session.test.mjs`, `tests/vues/sortie-session.spec.ts` ; remplacement de la vue et portail web rechargé : [DÉCISION] |
| Le focus suit les remplacements de vue dus à la déconnexion, à l’expiration et à la connexion : après une déconnexion, ou une expiration qui mène à l’écran de connexion ou s’y produit, sur le titre de la connexion, que l'état « session expirée » décrit ; après une connexion aboutie sans quitter la page (client desktop), sur le titre de la vue ouverte (celui de l’opportunité pour son adresse, ART-07), ou sur la zone de contenu tant que ce titre attend les données ; après un 403 `INSCRIPTION_SUR_INVITATION` reçu en cours de session, sur le titre de l’écran « aucun compte ARGOS » | ACC-08, ACC-09, ACC-10 | RGAA ; Q-11 | [EXISTANT] — (`argos-ui/tests/vues/sortie-session.spec.ts`, `connexion.spec.ts`) ; restitution par lecteur d'écran non vérifiée |
| 401 sur une vue protégée → écran de connexion avec la vue en retour (autres vues : ligne suivante) ; 403 `INSCRIPTION_SUR_INVITATION` → écran « aucun compte ARGOS » sans invitation proposée ; autre 403 → message de refus | ACC-09 | ACC-01, ACC-02 ; Q-2 | [EXISTANT] — `argos-ui/tests/autorisation.test.mjs`, `argos-ui/tests/vues/sortie-session.spec.ts` (ACC-09-S3), `e2e/tests/connexion.spec.ts` (ACC-09-S4) |
| Session expirée sur l’écran « aucun compte ARGOS » : l’écran de connexion le remplace, sans vue de retour. Sur une autre vue publique (« À propos »), qui reste affichée : « Session expirée » visible dans l’en-tête et annoncé ; le focus porté par un élément que l’expiration retire (« Se déconnecter », lien « Intégrité », « Fermer » d’un refus, « Voir les alertes » et bandeaux du poste du client desktop) passe à « Se connecter », décrit par cette mention, et un focus placé sur un élément qui reste ne bouge pas | ACC-08, ACC-09 (ACC-09-S6, ACC-09-S7) | RGAA ; porteur, 2026-12-06 (Q-12, Q-14) | [DÉCISION] — implémentée (`argos-ui/tests/vues/sortie-session.spec.ts`, `tests/garde.test.mjs`, `e2e/accessibilite/barre.spec.ts`) ; restitution par lecteur d’écran non vérifiée. |
| « Fermer » retire le bandeau d’un refus (403) : le focus passe au titre de la vue affichée, ou à la zone de contenu tant que ce titre attend les données | ACC-09 | RGAA ; porteur, 2026-12-06 (Q-15) | [DÉCISION] — implémentée (`argos-ui/tests/vues/focus-bandeaux.spec.ts`) ; restitution par lecteur d’écran non vérifiée |
| Desktop : autorisation dans le navigateur du système, retour sur `127.0.0.1` à port éphémère, CSP limitée au serveur et au fournisseur | ACC-10 | ADR-0022 point 6, SEC-0057 (Accepté) ; RFC 8252 | [EXISTANT] — `argos-desktop/test/connexion.test.js`, `e2e/desktop/connexion.spec.ts` |
| Le portail servi mène la connexion auprès de l'émetteur et du client configurés pour l'instance, avec l'adresse de retour égale à l'adresse publique ; aucun émetteur ni port figé à la construction de l'image ; depuis un autre poste, adresse publique d'Argos et émetteur public en HTTPS derrière le proxy inversé | ACC-11 | AUD-DEP-21, AUD-DEP-25, AUD-QUA-38 ; SEC-0057 (Accepté) ; décision du porteur, 2026-12-05 | [EXISTANT] — `argos-ui/tests/session.test.mjs`, `bundle.test.mjs`, `api/comptes/RoyaumeLivreTest` ; ACC-11-S2 modifié : code livré par `2026-12-09-exiger-https-portail-distant`, recette R-7 en HTTPS portée par `recetter-deploiement-nas-et-postes` [PROPOSITION] |
| Seules les ressources statiques de l'IHM sont servies sans session ; API et routes techniques hors identité et santé refusées ; CSP nommant l'émetteur, `frame-ancestors 'none'`, `nosniff`, `Referrer-Policy` | ACC-12 | AUD-SEC-05, AUD-TST-25 ; SEC-0057 (Accepté) | [EXISTANT] — `api/comptes/CheminsPublicsTest`, `api/security/EnTetesSecuriteTest` |
| La page de l'IHM et ses fichiers sans empreinte sont revalidés à chaque ouverture ; les fichiers de `/assets/`, nommés d'après leur contenu, se gardent un an ; l'absence d'un fichier ne se garde pas | ACC-26 | porteur, 2026-12-16 | [EXISTANT] — `api/EnTetesCacheTest` |
| Royaume livré : force brute (5 échecs, 60 s, 15 min), mot de passe de 12 caractères sans identifiant ni e-mail et avec historique de 3, TLS exigé hors réseau privé, adresses sans joker | ACC-13 | AUD-SEC-29, AUD-DEP-25 ; SEC-0057 (Accepté) ; décision du porteur, 2026-11-24 | [EXISTANT] — `api/comptes/RoyaumeLivreTest`, `scripts/verifier-royaume.test.mjs` |
| L'écoute de bouclage du desktop ne se ferme que sur le retour dont le state est celui de l'URL d'autorisation validée (comparaison en temps constant) ; tout autre retour reçoit 400, sans rien reprendre de la requête, et laisse l'écoute ouverte | ACC-14 | AUD-SEC-23 ; ACC-10 ; SEC-0057 (Accepté) | [EXISTANT] — `argos-desktop/test/connexion.test.js` |
| Portail ouvert hors contexte sécurisé (page HTTP autre que l'hôte local, sans `crypto.subtle`) : aucune connexion tentée, aucune requête au fournisseur d'identité, message « Connexion impossible depuis une adresse non sécurisée » qui invite à ouvrir le portail en `https://`, distinct de « Fournisseur d'identité injoignable » | ACC-16 | AUD-QUA-38 ; ACC-07 ; SEC-0057 (Accepté) ; décision du porteur, 2026-12-05 | [EXISTANT] — `argos-ui/tests/session.test.mjs`, `argos-ui/tests/vues/connexion.spec.ts` ; recette R-7 depuis un second poste non jouée |
| Au plus `argos.audit.refus.par-minute` refus (30 par défaut) sont écrits au journal par minute glissante et par auteur (compte, ou sujet OIDC sans compte) ; au-delà, le refus est appliqué sans être écrit et il est compté (`argos_refus_non_journalises_total`) | ACC-15 | AUD-SEC-03 ; décision du porteur, 2026-12-24 | [EXIGENCE] — `audit/JournalRefusTest`, `argos-server/src/main/resources/application.properties` (`argos.audit.refus.par-minute`) |

## Droits d'accès et restrictions

Trois rôles d'espace : lecteur, contributeur, administrateur d'espace. L'administrateur plateforme est un attribut du compte, sans accès implicite aux espaces. Les préférences (abonnements, profils, mise en page) ne donnent aucun droit (ABO-05, PRF-05). Réponses : non authentifié 401, non-membre ou ressource inexistante 404, rôle insuffisant 403, inscription sans invitation 403.

## Effets de bord observables

Création de comptes, d'espaces, d'appartenances, d'invitations et d'entrées de journal des refus (table `refus_acces`). La création d'un compte enregistre aussi le profil `developpeur` dans ses préférences (table `workspace_preference_utilisateur`, capacité `profils-veille`).

## Qualités mesurables

[QUESTION] Aucune cible chiffrée dans les sources ; voir les questions ouvertes.

## Diagrammes

### DF-ACC-1 — Première visite d'un utilisateur

- **Question** : que se passe-t-il lors de la première connexion d'une personne ?
- **Type** : organigramme
- **Portée** : implémentation de `gerer-comptes-et-acces`
- **Exigences** : ACC-01, ACC-02, ACC-03

```mermaid
flowchart TD
    A["La personne ouvre Argos"] --> B{"Session valide ?"}
    B -- "non" --> C["Connexion auprès du<br/>fournisseur d'identité"]
    C -- "refusée" --> D["Message d'échec<br/>aucun compte créé"]
    C -- "acceptée" --> E{"Compte Argos<br/>existant ?"}
    E -- "non" --> I{"Inscription admise ?<br/>administrateur initial<br/>ou invitation<br/>en attente pour son e-mail vérifié"}
    I -- "non" --> J["Refus explicite<br/>aucun compte créé"]
    I -- "oui" --> F["Création du compte<br/>sans espace"]
    E -- "oui" --> G["Espaces dont la personne<br/>est membre"]
    F --> H["Créer son espace<br/>ou accepter une invitation"]
    B -- "oui" --> G
```

Une première connexion crée un compte sans aucun accès : la personne crée son propre espace ou rejoint celui qui l'a invitée. Sans invitation, la personne authentifiée reçoit un refus explicite et aucun compte n'est créé, quel que soit le réglage de l'instance. Une personne n'a qu'un compte, retrouvé à chaque connexion.

### DF-ACC-2 — Ouverture d'une vue de l'IHM

- **Question** : que voit une personne qui ouvre une vue de l'IHM, selon sa session et la réponse de l'API ?
- **Type** : organigramme
- **Portée** : implémentation de `connecter-ihm-oidc`, complétée par `rendre-portail-deployable` (lecture de la configuration au démarrage)
- **Exigences** : ACC-07, ACC-08, ACC-09, ACC-11, ACC-16

```mermaid
flowchart TD
    A["La personne ouvre une vue"] --> Z{"Configuration de l'instance<br/>(system/info) lue ?"}
    Z -- "non" --> Q["Écran de connexion en erreur<br/>aucune connexion tentée"]
    Z -- "oui" --> B{"Page<br/>« À propos » ?"}
    B -- "oui" --> V["Vue affichée<br/>sans jeton"]
    B -- "non" --> C{"Session ouverte ?"}
    C -- "non" --> L["Écran de connexion"]
    L --> S{"Contexte sécurisé ?<br/>(crypto.subtle)"}
    S -- "non : page HTTP hors de l'hôte" --> H["Message « adresse non sécurisée »<br/>aucune requête au fournisseur"]
    S -- "oui" --> K["Fournisseur d'identité de l'instance<br/>code + PKCE S256"]
    K -- "refus" --> R["Message de refus<br/>aucune session"]
    K -- "state invalide" --> E["Erreur<br/>aucun échange de code"]
    K -- "code et bon state" --> J["Jetons en mémoire"]
    J --> M{"Compte Argos ?<br/>(/api/v1/moi)"}
    M -- "403 INSCRIPTION_SUR_INVITATION" --> N["Écran « aucun compte ARGOS »<br/>aucune invitation proposée"]
    M -- "oui" --> W["Vue demandée"]
    C -- "oui" --> W
    W --> P{"Réponse de l'API"}
    P -- "401" --> X["Session expirée<br/>écran de connexion"]
    P -- "403" --> Y["Message de refus<br/>session conservée"]
```

L'IHM lit d'abord l'émetteur et le client de l'instance dans la réponse publique du serveur ; sans réponse valable, elle ne tente aucune connexion et l'écran de connexion l'indique. Hors contexte sécurisé, le navigateur ne fournit pas `crypto.subtle`, qu'exige le défi PKCE : l'IHM ne contacte pas le fournisseur et invite à ouvrir le portail en HTTPS (ACC-16). L'IHM ne décide d'aucun droit : elle présente la décision du serveur. La page « À propos » reste accessible sans session ; toute autre vue passe par l'écran de connexion, et un compte non créé faute d'invitation mène à un écran de refus dédié.

### DF-ACC-3 — Écoute de bouclage du client desktop

- **Question** : quand l'écoute locale du retour d'autorisation se ferme-t-elle ?
- **Type** : diagramme d'états
- **Portée** : implémentation de `durcir-autorisations-et-debits`
- **Exigences** : ACC-10, ACC-14

```mermaid
stateDiagram-v2
    [*] --> Active: URL d'autorisation validée (state mémorisé)
    Active --> Active: GET /argos/retour, state absent ou différent / 400
    Active --> Active: autre requête / 404
    Active --> Fermee: GET /argos/retour, state égal / page de retour, retour transmis
    Active --> Fermee: délai de 5 min écoulé ou abandon
    Fermee --> [*]
```

L'écoute se ferme à la première des deux issues : le retour au bon state ou le délai. Un processus local qui frappe l'adresse de retour sans connaître le state obtient un 400 et ne change ni l'état de l'écoute ni ce que reçoit l'IHM.

### DF-ACC-4 — Émission d'une invitation

- **Question** : quels contrôles une invitation passe-t-elle avant d'être enregistrée, et quel refus chacun produit-il ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] `argos-server/src/main/java/io/argos/api/EspacesResource.java` (`inviter`), `argos-server/src/main/java/io/argos/workspace/EspacesService.java` (`inviter`, `exiger`, `verifierEmission`), `argos-server/src/main/java/io/argos/api/GestionErreurs.java`, `argos-server/src/main/java/io/argos/audit/JournalRefus.java` ; `api/comptes/InvitationsTest` (dont `acc24S4NombreMaximalDInvitationsEnAttente`)
- **Exigences** : ACC-05, ACC-06, ACC-24, ACC-29

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Adm as Administrateur d'espace
    participant Res as EspacesResource
    participant Svc as EspacesService
    participant Err as GestionErreurs
    participant Jou as JournalRefus
    participant DB as PostgreSQL (RLS)

    Adm->>Res: POST /api/v1/espaces/{espaceId}/invitations
    Res->>Svc: inviter(compte, espace, e-mail, rôle)
    Svc->>DB: exiger, rôle lu dans appartenance
    alt non-membre ou rôle insuffisant
        Svc-->>Err: AccesRefuse
        Err->>Jou: enregistrer(compte, ressource, motif)
        Err-->>Adm: 404 INTROUVABLE ou 403 INTERDIT
    else administrateur de l'espace
        Svc->>DB: verrou de l'espace, puis contrôles d'émission
        alt émission refusée
            Svc-->>Err: RegleViolee
            Err-->>Adm: 409 avec le code de la règle
        else émission admise
            Svc->>DB: INSERT invitation, etat EN_ATTENTE, expire_le
            Res-->>Adm: 201 invitation
        end
    end
```

Les contrôles d'émission s'exécutent sous le verrou de la ligne de l'espace (`SELECT … FOR UPDATE`), que la base réserve à ses administrateurs : deux demandes simultanées pour la même adresse passent l'une après l'autre et une seule crée l'invitation (ACC-24-S5). ARGOS n'envoie aucun e-mail : l'administrateur prévient lui-même la personne invitée.

| Contrôle, dans l'ordre | Refus | Réponse |
|---|---|---|
| `exiger` : appartenance et rôle du compte | non-membre ou espace inconnu | 404 `INTROUVABLE`, journalisé (`refus_acces`), même quand la saisie est invalide (ACC-05-S6) |
| `exiger` | lecteur ou contributeur | 403 `INTERDIT`, journalisé |
| forme de l'adresse (254 caractères au plus) et rôle présent, une fois l'administrateur reconnu | adresse ou rôle invalide | 400 `DONNEE_INVALIDE` |
| `verifierEmission` : adresse d'un membre | déjà membre | 409 `DEJA_MEMBRE` (ACC-24-S3) |
| `verifierEmission` : invitation en attente et non expirée pour cette adresse, casse ignorée | déjà invitée | 409 `INVITATION_DEJA_EMISE` (ACC-24-S1) |
| `verifierEmission` : `argos.invitations.en-attente-max` invitations en attente et non expirées, 50 par défaut | nombre maximal atteint | 409 `INVITATIONS_TROP_NOMBREUSES` (ACC-24-S4) |

L'invitation enregistrée expire `argos.invitations.validite-jours` jours après son émission, 14 par défaut (ACC-29), comptés depuis l'horloge du serveur, qui juge aussi l'expiration.

### DF-ACC-5 — Acceptation d'une invitation, première connexion comprise

- **Question** : comment une personne invitée obtient-elle son compte puis son appartenance, et qu'est-ce qui l'en empêche ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] `argos-server/src/main/java/io/argos/api/InvitationsResource.java` (`accepter`), `argos-server/src/main/java/io/argos/api/UtilisateurCourant.java`, `argos-server/src/main/java/io/argos/workspace/ComptesService.java` (`obtenirOuCreer`), `argos-server/src/main/java/io/argos/workspace/EspacesService.java` (`accepter`) ; `api/comptes/PremiereConnexionTest`, `api/comptes/InvitationsTest#invitationAccepteeDonneUnAccesEnLectureSeule`, `api/comptes/AcceptationEtRevocationDesInvitationsTest`, `argos-server/src/test/java/io/argos/workspace/EspacesServiceTest.java`
- **Exigences** : ACC-02, ACC-05, ACC-19, ACC-27, ACC-28, ACC-29

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Inv as Personne invitée
    participant Res as InvitationsResource
    participant Uti as UtilisateurCourant
    participant Cpt as ComptesService
    participant Svc as EspacesService
    participant DB as PostgreSQL (RLS)

    Inv->>Res: POST /api/v1/invitations/{invitationId}/acceptation
    Res->>Uti: compte()
    Uti->>Cpt: obtenirOuCreer(identité du jeton)
    Cpt->>DB: lire le compte du sujet OIDC
    alt ni compte, ni invitation en attente, ni administrateur initial
        Cpt-->>Res: InscriptionRefusee
        Res-->>Inv: 403 INSCRIPTION_SUR_INVITATION, journalisé
    else compte existant ou inscription admise
        Cpt->>DB: INSERT compte s'il manque, sans appartenance
        Res->>Svc: accepter(compte, e-mail vérifié, invitation)
        Svc->>DB: lire l'invitation adressée à cet e-mail
        alt invitation absente, close ou expirée
            Svc-->>Res: Introuvable ou RegleViolee
            Res-->>Inv: 404, ou 409 avec le code de la règle
        else en attente et non expirée
            Svc->>DB: verrou de l'invitation, INSERT appartenance, etat ACCEPTEE
            Res-->>Inv: 200 espace rejoint, rôle de l'invitation
        end
    end
```

Le compte naît au premier appel authentifié de l'API, quel qu'il soit, et non à l'acceptation : `UtilisateurCourant#compte` le crée si une invitation en attente et non expirée vise l'e-mail vérifié du jeton (ACC-02), par un `INSERT … ON CONFLICT (sujet_oidc) DO NOTHING` qui ne produit jamais de second compte (ACC-27). Le compte créé n'a aucune appartenance : seule l'acceptation en ajoute une, avec le rôle de l'invitation.

| Situation à l'acceptation | Réponse | Journal des refus |
|---|---|---|
| e-mail du jeton non vérifié, invitation inconnue ou adressée à une autre personne | 404 `INTROUVABLE` | non |
| invitation acceptée ou révoquée, y compris pendant la demande | 409 `INVITATION_INACTIVE` | non |
| invitation en attente dont `expire_le` est atteint ou passé | 409 `INVITATION_EXPIREE` | non |
| compte déjà membre de l'espace | 409 `DEJA_MEMBRE`, l'invitation reste en attente | non |
| aucun compte et inscription non admise | 403 `INSCRIPTION_SUR_INVITATION` | oui |

### DF-ACC-6 — État d'une invitation

- **Question** : quels états une invitation connaît-elle, et que devient une demande faite sur une invitation close ou expirée ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : [EXISTANT] colonne `invitation.etat` et sa contrainte (`V2__comptes_et_acces.sql`), `argos-server/src/main/java/io/argos/workspace/EspacesService.java` (`inviter`, `accepter`, `revoquerInvitation`) ; `api/comptes/InvitationsTest`, `api/comptes/AcceptationEtRevocationDesInvitationsTest`, `argos-server/src/test/java/io/argos/workspace/EspacesServiceTest.java`
- **Exigences** : ACC-02, ACC-05, ACC-22, ACC-24, ACC-28, ACC-29, ACC-30

```mermaid
stateDiagram-v2
    [*] --> EN_ATTENTE: émission par un administrateur
    EN_ATTENTE --> ACCEPTEE: acceptation par le destinataire avant expire_le
    EN_ATTENTE --> REVOQUEE: révocation par un administrateur
    EN_ATTENTE --> EN_ATTENTE: acceptation à expire_le ou après / 409 INVITATION_EXPIREE
    ACCEPTEE --> ACCEPTEE: acceptation ou révocation / 409 INVITATION_INACTIVE
    REVOQUEE --> REVOQUEE: acceptation ou révocation / 409 INVITATION_INACTIVE
```

L'expiration n'est pas un état enregistré : une invitation `EN_ATTENTE` dont `expire_le` est atteint ou passé garde son état en base et cesse seulement de produire ses effets. `ACCEPTEE` et `REVOQUEE` sont définitifs ; aucune purge ne supprime une invitation close (Q-16).

| Effet d'une invitation | `EN_ATTENTE`, non expirée | `EN_ATTENTE`, expirée | `ACCEPTEE` ou `REVOQUEE` |
|---|---|---|---|
| admet la création du compte du destinataire (ACC-02) | oui | non | non |
| paraît dans les invitations reçues, avec le nom de l'espace (ACC-22, ACC-25) | oui | non | non |
| compte dans le nombre maximal et bloque une nouvelle invitation de l'adresse (ACC-24) | oui | non | non |
| peut être acceptée | oui | non, 409 `INVITATION_EXPIREE` | non, 409 `INVITATION_INACTIVE` |
| peut être révoquée par un administrateur | oui | oui | non, 409 `INVITATION_INACTIVE` |
| paraît dans la liste de l'espace, lue par ses administrateurs (ACC-19) | oui | oui | oui |

En base, le destinataire ne peut faire passer une invitation qu'à `ACCEPTEE`, à son nom (politique `invitation_acceptation`, V2) ; la révocation exige le rôle administrateur de l'espace.

### DF-ACC-7 — État de la session dans l'IHM

- **Question** : par quels états la session de l'IHM passe-t-elle, de la connexion à l'expiration ou à la déconnexion ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : [EXISTANT] type `EtatSession` et classe `GestionnaireSession` de `argos-ui/src/session/gestionnaire.ts`, traitement du 401 dans `argos-ui/src/session/session.ts`, délai de renouvellement dans `argos-ui/src/session/oidc.ts` ; `argos-ui/tests/session.test.mjs`, `argos-ui/tests/vues/sortie-session.spec.ts`
- **Exigences** : ACC-07, ACC-08, ACC-09, ACC-16

```mermaid
stateDiagram-v2
    [*] --> ANONYME
    ANONYME --> CONNEXION_EN_COURS: seConnecter
    ANONYME --> ERREUR: contexte non sécurisé
    CONNEXION_EN_COURS --> CONNECTE: code échangé, jetons en mémoire
    CONNEXION_EN_COURS --> REFUSEE: refus du fournisseur
    CONNEXION_EN_COURS --> ERREUR: retour invalide ou fournisseur injoignable
    CONNECTE --> CONNECTE: renouvellement réussi
    CONNECTE --> EXPIREE: renouvellement refusé ou réponse 401
    CONNECTE --> ANONYME: déconnexion, jetons oubliés
    EXPIREE --> CONNEXION_EN_COURS: seConnecter
    REFUSEE --> CONNEXION_EN_COURS: seConnecter
    ERREUR --> CONNEXION_EN_COURS: seConnecter
```

Seul l'état `CONNECTE` détient des jetons, en mémoire ; toute sortie de cet état les oublie (ACC-08). Sur le portail web, la redirection vers le fournisseur recharge la page : le retour est repris (`reprendre`) par un gestionnaire neuf, à l'état `ANONYME`, et mène aux mêmes issues que depuis `CONNEXION_EN_COURS`. Le client desktop garde la page et attend le retour de l'écoute de bouclage (DF-ACC-3).

| Transition | Déclencheur | Exigence |
|---|---|---|
| vers `ERREUR`, sans requête au fournisseur | `crypto.subtle` absent : page HTTP hors de l'hôte local | ACC-16-S1 |
| vers `ERREUR` | state absent ou différent, découverte ou échange du code en échec ou sans réponse en 5 secondes | ACC-07-S3, ACC-16-S2 |
| vers `REFUSEE` | `error` renvoyé par le fournisseur avec le bon state ; message choisi dans une liste fixe | ACC-07-S4 |
| `CONNECTE` vers `CONNECTE` | minuterie posée à l'installation des jetons : avant l'expiration, d'une avance de 20 % de la durée restante, 60 secondes au plus | ACC-08-S2 |
| vers `EXPIREE` | renouvellement refusé ou impossible, ou réponse 401 de l'API pendant une session ouverte | ACC-08-S3, ACC-09-S3, ACC-09-S6, ACC-09-S7 |
| vers `ANONYME` | déconnexion, depuis tout état ; la fin de session du fournisseur est ouverte | ACC-08-S4 |

Une réponse 403 de l'API ne change pas l'état de la session : elle affiche un refus, ou l'écran « aucun compte ARGOS » pour `INSCRIPTION_SUR_INVITATION` (ACC-09-S4, ACC-09-S5).

## Critères d'acceptation

Scénarios ACC-01-S1 à ACC-06-S1 du changement, couverts par les tests de `argos-server/src/test/java/io/argos/api/comptes/`.

Scénarios ACC-02-S3 à ACC-02-S5 [EXISTANT — `appliquer-reliquats-documentation`, `retirer-inscription-ouverte`] : refus sans invitation (403 `INSCRIPTION_SUR_INVITATION`, aucun compte), administrateur plateforme initial (compte avec l'administration de la plateforme, sans autre espace que les siens) et réglage `ouverte` sans effet (refus identique), prouvés par `api/comptes/PremiereConnexionTest#inscriptionSansInvitationRefusee`, `api/comptes/PremiereConnexionTest#administrateurPlateformeInitial` et `api/comptes/InscriptionSurInvitationSeuleTest` (profil de test `argos.comptes.inscription=ouverte`). Scénarios ACC-27-S1 et ACC-27-S2 : `api/comptes/CompteUniqueParSujetTest`.

Scénarios ACC-14-S1 et ACC-14-S2 : `argos-desktop/test/connexion.test.js`.

Scénarios ACC-19-S1 à ACC-19-S5 du changement archivé `2026-12-09-durcir-ia-invitations-et-liens-desktop` : `api/comptes/DefenseEnProfondeurTest` (base, sous `argos_app`) et `api/comptes/InvitationsTest` (API).

Scénarios ACC-20-S1 à ACC-25-S3 de la [spec de référence](/openspec/specs/comptes-acces/spec.md) : tests du serveur `EspacesEtRolesTest`, `InvitationsTest` et `DefenseEnProfondeurTest` ; `argos-ui/tests/espaces.test.mjs`, `argos-ui/tests/vues/espaces.spec.ts` ; parcours `e2e/tests/espaces.spec.ts`. Sur le poste, recette R-11 pour les écrans en lecture seule ; la recette R-13 (écritures et second compte) n’est pas jouée (`docs/project/validation/recette-poste.md`).

Refus, bornes et rôles (ACC-03-S3 à S5, ACC-05-S3 à S6, ACC-20-S5 à S7, ACC-21-S4 à S6, ACC-24-S6 et S7) : `api/comptes/EspacesEtRolesTest`, `api/comptes/InvitationsTest` et `api/comptes/DefenseEnProfondeurTest` ; là où un scénario annonce la réponse d'une ressource inexistante, le test compare le corps complet des deux réponses. ACC-04-S3 : `mcp/CloisonnementMcpTest#mcp04S1ProjetDUnAutreEspace`. ACC-09-S6 et ACC-09-S7 : `argos-ui/tests/vues/sortie-session.spec.ts`. ACC-15-S3 et ACC-15-S4 : `audit/JournalRefusTest`.

Scénarios ACC-28-S1 à ACC-30-S6 : `api/comptes/AcceptationEtRevocationDesInvitationsTest` ; ACC-29-S4 sous un profil de test réglé à 7 jours, `api/comptes/DureeDeValiditeDesInvitationsTest`. ACC-28-S5 et ACC-28-S6 sont prouvés au niveau du service (`workspace/EspacesServiceTest`), ACC-28-S7 par une transaction concurrente (`api/comptes/DefenseEnProfondeurTest`). ACC-29-S1 se vérifie à la minute près : l'échéance vient de l'horloge du serveur, la date de création de celle de la base [DÉCISION — porteur du projet, 2026-12-27].

Scénarios ACC-16-S1 et ACC-16-S2 : `argos-ui/tests/session.test.mjs` (source cryptographique sans `subtle`, fournisseur injoignable) et `argos-ui/tests/vues/connexion.spec.ts` (message affiché dans l'alerte de l'écran de connexion) ; recette R-7 depuis un second poste (`docs/project/validation/recette-poste.md`). ACC-11-S2 : recette R-7 depuis un second poste en HTTPS, non jouée.

Scénarios ACC-11-S1 à ACC-13-S4 : tests `node:test` (`argos-ui/tests/session.test.mjs` et `bundle.test.mjs`, `argos-desktop/test/reglages-emballes.test.js`, `scripts/verifier-royaume.test.mjs`), tests du serveur (`api/comptes/CheminsPublicsTest`, `api/security/EnTetesSecuriteTest`, `api/comptes/AuthentificationTest`) et `api/comptes/RoyaumeLivreTest` (royaume livré importé par un Keycloak réel), recette du portail servi par l'image (`docs/project/validation/recette-poste.md`, R-7).

Scénarios ACC-07-S1 à ACC-10-S4 : tests `node:test` d'`argos-ui/tests/` et d'`argos-desktop/test/`, parcours réel du client `argos-ui` contre le Keycloak des Dev Services (`api/comptes/ClientIhmOidcTest`) ; parcours de bout en bout du portail web (`e2e/tests/connexion.spec.ts`) et du client desktop Electron (`e2e/desktop/connexion.spec.ts`, ACC-10-S1, S2 et S4, navigateur du système simulé par une page Chromium).

## Interprétations introduites par un changement

- Aucun espace accessible par défaut (ACC-02) : déduit d'GEN-0062, à faire valider.
- Révocation effective dès la requête suivante (ACC-05) : l'appartenance est relue à chaque requête, sans cache.
- Inscription sur invitation (Q-2) : appliquée dans Keycloak (inscription libre désactivée) et dans Argos (invitation en attente exigée à la création du compte).
- Une invitation est rapprochée de l'e-mail vérifié du jeton ; un e-mail non vérifié ne permet ni l'inscription ni l'acceptation.

## Écarts constatés

- ACC-04-S2 : la RLS est vérifiée sous le rôle non super-utilisateur `argos_app` sur les tables de cette capacité (`api/comptes/CloisonnementTest`, `api/comptes/DefenseEnProfondeurTest`), sur les impacts (`argos-server/src/test/java/io/argos/chain/CorrelationTest.java`, `rlsGardeFouEnBase` et `rlsAppliqueeSurLeCheminApplicatif`) et sur l'ensemble du schéma (`api/comptes/CouvertureRlsTest`) : toute table accessible à `argos_app` est soumise à la RLS, sauf cinq données de référence globales sans espace ni compte (`signal`, `cycle_vie_produit`, `cycle_vie`, `texte_officiel`, `opportunite`) ; sans contexte, aucune table soumise à la RLS ne renvoie de ligne ; `argos_app` n'est ni super-utilisateur, ni `BYPASSRLS`, ni propriétaire d'un objet ; le rôle et l'espace courant transmis à la base sont locaux à la transaction. Le serveur MCP applique le même cloisonnement (`argos-server/src/test/java/io/argos/mcp/CloisonnementMcpTest.java`).
- L'espace courant est transmis par le chemin de la requête (`/api/v1/espaces/{id}/…`) ; `ContexteBase` le pose dans `argos.espace_courant`, avec le rôle `argos_app`, par `SET LOCAL` au début de chaque transaction.
- Sans espace courant, la RLS expose encore au compte courant ses propres appartenances et les espaces dont il est membre ou créateur, ainsi que les invitations adressées à son e-mail vérifié : c'est ce qui permet de lister « mes espaces » et « mes invitations ». Les autres lignes d'un espace exigent l'espace courant.
- Moindre privilège : `argos_app` ne lit que son compte et les comptes qui partagent un espace avec lui (ou l'auteur d'une invitation adressée à son e-mail, ou émise dans un espace dont il est administrateur), n'a aucun droit sur le journal des refus, et ne peut modifier que les colonnes que l'application modifie (`invitation.etat`, `invitation.destinataire_id`, `appartenance.role`, `espace.nom`). Le destinataire d'une invitation ne peut que la faire passer à l'état accepté, à son nom, et n'entre dans l'espace qu'avec le rôle de l'invitation.
- Une invitation déjà acceptée ou révoquée répond 409 (`INVITATION_INACTIVE`) ; une invitation inconnue ou adressée à une autre personne répond 404 à l'acceptation, sans être journalisée comme refus d'accès à un espace. La révocation d'une invitation inconnue ou d'un autre espace répond en revanche 409 `INVITATION_INACTIVE`, la même réponse dans les deux cas [DÉCISION — porteur du projet, 2026-12-24] (ACC-30-S6).
- ACC-02-S2 (« message explicite ») : le refus de Keycloak est vérifié côté serveur ; l'écran de connexion d'argos-ui affiche un message fixe pour un refus du fournisseur [EXISTANT] — ACC-07-S4, vérifié par `argos-ui/tests/session.test.mjs`, sans test de bout en bout.
- ACC-10-S1 et ACC-10-S2 : le parcours de bout en bout du client desktop simule le navigateur du système par une page Chromium. L'ouverture du navigateur réellement installé par `shell.openExternal` et le retour de la fenêtre ARGOS au premier plan restent à constater manuellement, selon la procédure du [`tasks.md` archivé](/openspec/changes/archive/2026-11-18-connecter-ihm-oidc/tasks.md) ; cette vérification manuelle n'est pas consignée [QUESTION].
- ADR-0022 point 6 prévoit de conserver les jetons du desktop par `safeStorage` ; `connecter-ihm-oidc` les garde en mémoire seulement (SEC-0057, Accepté). L'écart est consigné par une note du 2026-12-05 dans ARCH-0061 (la décision 6 n'est pas modifiée) [EXISTANT — `docs/project/history/adr/0022-client-desktop-electron.md`, `docs/project/history/adr/0033-session-oidc-ihm-memoire-bouclage.md`]
- Parcours réel d'invitation : Argos n'envoie aucun e-mail et ne crée aucun compte Keycloak ; tant que l'inscription libre est désactivée dans Keycloak, l'administrateur Keycloak crée le compte de la personne invitée (e-mail vérifié) avant sa première connexion.
- La tâche 3.3 du changement cite QS-02, qui porte sur la confidentialité des appels LLM et non sur le cloisonnement ; QS-02 est exécuté au niveau des tests de la passerelle IA (`aigateway/PasserelleIaUnitaireTest#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee` : refus `REFUS_CLASSE`, aucun envoi au fournisseur simulé, refus journalisé avec son espace et aucun jeton, aucun quota consommé). Aucun scénario du registre qualité ne couvre l'accès inter-espaces.
- ACC-13-S3 : le test du royaume livré fait varier l'adresse source vue par Keycloak (en-tête `X-Forwarded-For` derrière `--proxy-headers=xforwarded`) : une adresse publique est refusée (« HTTPS required »), une adresse du réseau privé est acceptée en http.
- Le mot de passe provisoire de l'administrateur est à changer à la première connexion : le royaume livré déclare l'action requise `UPDATE_PASSWORD` sur ce compte (le drapeau `temporary` du mot de passe ne suffit pas à l'import).

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | Quel fournisseur d'identité : SSO Server de DSM, Keycloak ou Authentik ? | répondue le 2026-11-16 : Keycloak (gratuit, Apache-2.0, Dev Services Quarkus) [DÉCISION] ; SEC-0057 | porteur du projet |
| Q-2 | L'inscription est-elle ouverte à tous ou sur invitation au démarrage ? | répondue le 2026-11-16 : sur invitation [DÉCISION] | porteur du projet |
| Q-3 | Quel profil de veille est activé à la création d'un compte (PRF-01 impose au moins un profil) ? | répondue le 2026-11-16 : profil `developpeur` [DÉCISION] | Product Owner |
| Q-4 | Un accès refusé à une ressource d'un autre espace répond-il « interdit » ou « introuvable » ? | répondue le 2026-11-16 : « introuvable » (HTTP 404), qui ne révèle pas l'existence de la ressource [DÉCISION] | architecte / sécurité |
| Q-5 | Le client desktop doit-il conserver la session entre deux lancements (jeton de renouvellement chiffré par `safeStorage`) ? | ouverte pour une persistance : les jetons sont en mémoire seulement, décision de SEC-0057 (Accepté), qui laisse une persistance à décider ; Q-1 de `connecter-ihm-oidc` | porteur du projet / sécurité |
| Q-6 | Quelles redirections et origines du client `argos-ui` déclarer dans le royaume de production ? | répondue pour le royaume livré : l'adresse publique d'Argos (`ARGOS_PUBLIC_URL`), exacte et sans joker (ACC-11, ACC-13) ; à régler à l'import ou dans la console | porteur du projet |
| Q-7 | Reformuler ACC-01 (« seuls l'état de santé et l'identité du serveur restent publics ») à l'archivage pour renvoyer à ACC-12 ? | répondue le 2026-12-24 : ACC-12 l'emporte ; ACC-01 nomme les ressources statiques de l'IHM servie et renvoie à ACC-12 [DÉCISION] | porteur du projet |
| Q-8 | OTP obligatoire pour l'administrateur plateforme (AUD-SEC-29, « envisager ») ? | ouverte : hors du changement `rendre-portail-deployable` | porteur du projet |
| Q-9 | La condition d'admission figure-t-elle dans ACC-02 et ACC-02-S1 de la spec de référence ? | répondue le 2026-12-05 : oui, le compte est créé quand le mode d'inscription l'admet ou pour l'administrateur plateforme initial ; le mode `ouverte` est retiré par la décision du 2026-12-19, l'inscription se faisant sur invitation seule [DÉCISION] | porteur du projet |
| Q-10 | La déconnexion remplace-t-elle la vue affichée ? | répondue le 2026-12-05 : oui, l'écran de connexion remplace la vue affichée, publique ou protégée (ACC-08-S4) [DÉCISION] | porteur du projet |
| Q-11 | Le portail web annonce-t-il la déconnexion aux aides techniques après le détour par le fournisseur ? | répondue le 2026-12-05 : non, le retour charge une page neuve et rien n'est écrit dans le stockage de session pour l'annoncer (ACC-08-S1) ; le focus sur le titre de la connexion vaut tant que l'IHM reste dans la même page, cas du client desktop [DÉCISION] | porteur du projet |
| Q-12 | Que devient l’écran « aucun compte ARGOS » à l’expiration de la session, et comment une vue publique qui reste affichée dit-elle l’expiration ? | répondue le 2026-12-06 : l’écran de refus cède la place à la connexion, sans vue de retour ; une autre vue publique reste, avec la mention visible « Session expirée » dans l’en-tête, annoncée, et le focus de « Se déconnecter » passe à « Se connecter » [DÉCISION] | porteur du projet |
| Q-13 | Sur le portail web, la déconnexion recharge la page : une entrée de l’historique d’avant ce rechargement, comme l’écran de connexion d’où la connexion a été lancée, garde-t-elle son adresse de retour ? | répondue le 2026-12-06 : oui, elle la garde [DÉCISION] ; la page rechargée ne connaît pas la session close sans stockage dans le navigateur, et écarter cette adresse la retirerait aussi à la personne qui revient par l’historique sans s’être déconnectée | porteur du projet |
| Q-14 | À l’expiration sur une vue publique qui reste affichée, où va le focus d’un élément retiré autre que « Se déconnecter » (« Intégrité », « Fermer » d’un refus, « Voir les alertes ») ? | répondue le 2026-12-06 : à « Se connecter », comme celui de « Se déconnecter » (Q-12) ; la règle vaut pour tout élément focalisé que l’expiration retire [DÉCISION] | porteur du projet |
| Q-15 | Où va le focus quand « Fermer » retire le bandeau d’un refus (403) ? | répondue le 2026-12-06 : au titre de la vue affichée, ou à la zone de contenu tant que ce titre attend les données [DÉCISION] | porteur du projet |
| Q-16 | Combien de temps conserver les invitations acceptées, révoquées ou expirées d'un espace, qu'aucune purge ne supprime ? | [QUESTION] ouverte : la durée est absente des sources ; le porteur du projet l'a renvoyée à plus tard le 2026-12-05, hors de `borner-listes-mcp-et-invitations` (la liste est paginée, PERF-07) [DÉCISION] | porteur du projet |
| Q-17 | Le statut d'ACC-02 se pose-t-il par scénario ou pour l'exigence entière ? | répondue le 2026-12-08 : pour l'exigence entière ; ACC-02 est [EXIGENCE] depuis le test d'ACC-02-S5 (2026-12-09) [DÉCISION] | porteur du projet |
| Q-18 | Une adresse e-mail vérifiée ne peut-elle correspondre qu'à un compte ? | [QUESTION] ouverte : deux sujets OIDC qui déclarent la même adresse donneraient deux comptes ; le royaume livré refuse les adresses en double (`duplicateEmailsAllowed: false`, `deploiement/keycloak/argos-realm.json`) sans que ACC-13-S4 le contrôle ; aucune contrainte en base (l'adresse suit le jeton, ALR-08). Recommandation : ajouter cette valeur au contrôle du royaume ; question Q-2 de `retirer-inscription-ouverte` | porteur du projet |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| ACC-01 | ACC-01-S1, ACC-01-S2 | DC-1 | 1.1, 2.1 | `api/comptes/AuthentificationTest`, `api/comptes/CheminsPublicsTest` |
| ACC-02 | ACC-02-S1 | DC-1 | 1.1, 1.2, 2.2 | `api/comptes/PremiereConnexionTest#premiereConnexionCreeLeCompteSansEspace` |
| ACC-02 | ACC-02-S2 | DC-1 | 1.1, 1.2, 2.2 | `api/comptes/PremiereConnexionTest#connexionRefuseeParLeFournisseur` |
| ACC-02 | ACC-02-S3 | `appliquer-reliquats-documentation` D5 ; DF-ACC-1 | 5.1 | [EXISTANT] `api/comptes/PremiereConnexionTest#inscriptionSansInvitationRefusee` |
| ACC-02 | ACC-02-S4 | `appliquer-reliquats-documentation` D5 ; DF-ACC-1 | 5.1, 5.2 | [EXISTANT] `api/comptes/PremiereConnexionTest#administrateurPlateformeInitial` |
| ACC-02 | ACC-02-S5 | `retirer-inscription-ouverte` D1 ; DF-ACC-1 | 1.1, 1.3 | [EXISTANT] `api/comptes/InscriptionSurInvitationSeuleTest#reglageOuvertNeDispenseDePasDInvitation` |
| ACC-03 | ACC-03-S1, ACC-03-S2 | DC-1 | 3.1, 3.2 | `api/comptes/EspacesEtRolesTest`, `api/comptes/ContratOpenApiTest` |
| ACC-03 | ACC-03-S3 à ACC-03-S5 | `preciser-refus-et-roles-des-comptes` D5 | 1.1, 1.2, 6.1 | `api/comptes/EspacesEtRolesTest#acc03S3GestionDesRolesParUnNonMembre`, `#acc03S4RoleDUnCompteNonMembre`, `#acc03S5SaisieInvalideDUnNonMembre` |
| ACC-04 | ACC-04-S1, ACC-04-S2 | DC-1, DC-2 ; `prouver-isolation-entre-espaces` D1, D3 | 3.3 | `api/comptes/CloisonnementTest`, `api/comptes/CouvertureRlsTest` ; `api/comptes/IsolationObjetsTest` et `securite/matrice-isolation.tsv` : chaque opération sur objet refusée aux rôles étrangers, sans donnée, et sans effet pour une opération à effet (ACC-04, sans exigence propre : [DÉCISION] du porteur du projet, 2026-11-29, Q-2) ; RCH-04-S2 et ABO-08-S2 pour les objets personnels |
| ACC-04 | ACC-04-S3 | `preciser-refus-et-roles-des-comptes` « Contexte technique » ; D-14 | 1.3 | `mcp/CloisonnementMcpTest#mcp04S1ProjetDUnAutreEspace` |
| ACC-05 | ACC-05-S1, ACC-05-S2 | DC-1 | 3.1, 3.2 | `api/comptes/InvitationsTest`, `api/comptes/ContratOpenApiTest` |
| ACC-05 | ACC-05-S3 à ACC-05-S6 | `preciser-refus-et-roles-des-comptes` D5 ; DF-ACC-4 | 2.1 à 2.3, 6.1 | `api/comptes/InvitationsTest#acc05S3InvitationOuRevocationParUnMembreNonAdministrateur`, `#acc05S4InvitationOuRevocationParUnNonMembre`, `#acc05S5RevocationDUnCompteNonMembre`, `#acc05S6SaisieInvalideDUnNonMembre` |
| ACC-06 | ACC-06-S1 | DC-2 | 3.4 | `api/comptes/JournalRefusTest` |
| ACC-07 | ACC-07-S1 à ACC-07-S6 | `connecter-ihm-oidc` DC-1, DC-2, DC-4 ; DF-ACC-2 ; `revoir-navigation-et-veille`, DC-1 | 2.1 à 2.4 ; 3.2 | `argos-ui/tests/oidc.test.mjs`, `session.test.mjs`, `autorisation.test.mjs`, `garde.test.mjs` ; `api/comptes/ClientIhmOidcTest` ; E2E `e2e/tests/connexion.spec.ts` |
| ACC-08 | ACC-08-S1 à ACC-08-S4 | `connecter-ihm-oidc` DC-4 | 2.1, 2.2, 2.4 | `argos-ui/tests/session.test.mjs`, `securite-session.test.mjs`, `tests/vues/sortie-session.spec.ts` (ACC-08-S3, S4) ; E2E `e2e/tests/connexion.spec.ts` (ACC-08-S1, S3, S4) |
| ACC-09 | ACC-09-S1 à ACC-09-S5 | `connecter-ihm-oidc` DC-2 ; DF-ACC-2 | 2.3, 2.4 | `argos-ui/tests/autorisation.test.mjs`, `tests/vues/sortie-session.spec.ts` (ACC-09-S3, S4, S5), `tests/vues/focus-bandeaux.spec.ts` (ACC-09, focus après « Fermer ») ; `api/comptes/ClientIhmOidcTest` ; E2E `e2e/tests/connexion.spec.ts` (ACC-09-S1, S2, S4) |
| ACC-09 | ACC-09-S6, ACC-09-S7 | `preciser-refus-et-roles-des-comptes` D3 ; DF-ACC-7 | 3.1, 3.2 | `argos-ui/tests/vues/sortie-session.spec.ts`, `argos-ui/tests/vues/focus-bandeaux.spec.ts` (ACC-09-S6), `argos-ui/tests/garde.test.mjs` |
| ACC-10 | ACC-10-S1 à ACC-10-S4 | `connecter-ihm-oidc` DC-1, DC-3 | 3.1 à 3.3 | `argos-desktop/test/connexion.test.js`, `canaux.test.js`, `preload.test.js`, `ui-protocol.test.js` ; `argos-ui/tests/vues/connexion.spec.ts` (focus) ; `api/comptes/ClientIhmOidcTest` ; E2E Electron `e2e/desktop/connexion.spec.ts` (ACC-10-S1, S2, S4) |
| ACC-11 | ACC-11-S1 à ACC-11-S4 | `rendre-portail-deployable` D1, D2 ; DC-1, DC-2 ; ACC-11-S2 : `2026-12-09-exiger-https-portail-distant` D1, D3 | 1.1 à 1.4, 2.1 à 2.3 ; `2026-12-09-exiger-https-portail-distant` 3.1 à 3.3, 4.2 | `argos-ui/tests/session.test.mjs`, `bundle.test.mjs` ; `api/comptes/RoyaumeLivreTest` ; recette R-7 |
| ACC-12 | ACC-12-S1 à ACC-12-S4 | `rendre-portail-deployable` D3, D4 | 4.1, 4.2 | `api/comptes/CheminsPublicsTest`, `api/security/EnTetesSecuriteTest` ; recette R-7 |
| ACC-26 | ACC-26-S1 à ACC-26-S4 | `mettre-en-cache-les-fichiers-de-l-ihm` D1, D2 | 1.1 à 1.4, 1.6 | `api/EnTetesCacheTest` ; `argos-ui/tests/noms-a-empreinte.test.mjs` ; E2E `e2e/tests/cache-ihm.spec.ts` |
| ACC-27 | ACC-27-S1, ACC-27-S2 | `retirer-inscription-ouverte` D2 | 2.1 | [EXISTANT] `api/comptes/CompteUniqueParSujetTest#reconnexionRetrouveLeMemeCompte`, `#secondCompteDuMemeSujetRefuse` |
| ACC-13 | ACC-13-S1 à ACC-13-S4 | `rendre-portail-deployable` D5 | 3.1 à 3.3 | `api/comptes/RoyaumeLivreTest` ; `scripts/verifier-royaume.test.mjs` |
| ACC-14 | ACC-14-S1, ACC-14-S2 | `durcir-autorisations-et-debits` D4 ; DF-ACC-3 | 4.1, 4.2 | `argos-desktop/test/connexion.test.js` |
| ACC-15 | S1, S2 | `2026-11-27-retenir-importer-et-paginer` design.md D7 | 3.1 | `audit/JournalRefusTest` |
| ACC-15 | ACC-15-S3, ACC-15-S4 | `preciser-refus-et-roles-des-comptes` D6 | 1.10, 1.11 | `audit/JournalRefusTest#acc15S3TrentiemeEcritTrenteEtUniemeCompte`, `#acc15S4LimiteReglee` |
| ACC-16 | ACC-16-S1, ACC-16-S2 | `2026-12-09-exiger-https-portail-distant` D2, DC-1 ; DF-ACC-2 | 2.1 à 2.4, 4.2 | `argos-ui/tests/session.test.mjs`, `argos-ui/tests/vues/connexion.spec.ts` ; recette R-7 depuis un second poste (changement `recetter-deploiement-nas-et-postes`, tâche 2.1) |
| ACC-19 | ACC-19-S1 à ACC-19-S5 | D2 ; INV-2, INV-2 bis (`2026-12-09-durcir-ia-invitations-et-liens-desktop`) | 2.1 à 2.4 | `api/comptes/DefenseEnProfondeurTest` (`lectureDesInvitationsReserveeAuxAdministrateursEtAuDestinataire`, `auteurDUneInvitationInvisibleDUnMembreNonAdministrateur`), `api/comptes/InvitationsTest#invitationAccepteeDonneUnAccesEnLectureSeule` (S2, S3 par l'API) |
| ACC-20 | ACC-20-S1 à S4 | `completer-le-parametrage` « Concurrence », DC-1 | 1.1, 1.2 | `api/comptes/EspacesEtRolesTest` (S1, S2, S4), `api/comptes/DefenseEnProfondeurTest` (S3, promotion concurrente) ; `e2e/tests/espaces.spec.ts` |
| ACC-20 | ACC-20-S5 à ACC-20-S7 | `preciser-refus-et-roles-des-comptes` D4 | 1.4, 1.5 | `api/comptes/EspacesEtRolesTest#acc20S5DernierAdministrateurNiRetrogradeNiRetire`, `api/comptes/DefenseEnProfondeurTest#acc20S6DepartCroiseAvecUnePromotion`, `#acc20S7DepartsSimultanesDesDeuxAdministratrices` |
| ACC-21 | ACC-21-S1 à S3 | `completer-le-parametrage` « Persistance et intégrité » | 1.2 | `api/comptes/EspacesEtRolesTest` |
| ACC-21 | ACC-21-S4 à ACC-21-S6 | `preciser-refus-et-roles-des-comptes` « Contexte technique » | 1.7 à 1.9 | `api/comptes/EspacesEtRolesTest#acc21S4NomDUnCaractereEtDeCentVingt`, `#acc21S5NomDeCentVingtEtUnCaracteres`, `#acc21S6RenommageParUnNonMembre` |
| ACC-22 | ACC-22-S1, S2 | `completer-le-parametrage` « Sécurité et isolation » | 1.1, 1.2 | `api/comptes/InvitationsTest` (S1), `api/comptes/DefenseEnProfondeurTest` (S2) ; `e2e/tests/espaces.spec.ts` (S1) |
| ACC-24 | ACC-24-S1 à S5 | `completer-le-parametrage` « Concurrence » | 4.2 | `api/comptes/InvitationsTest` |
| ACC-24 | ACC-24-S6, ACC-24-S7 | `preciser-refus-et-roles-des-comptes` « Sécurité et isolation » ; DF-ACC-4 | 2.4, 2.5 | `api/comptes/InvitationsTest#acc24S6CinquantiemeInvitationAdmise`, `#acc24S7EmissionParUnNonMembre` |
| ACC-25 | ACC-25-S1 à S3 | `completer-le-parametrage` « Performance et stratégie de mesure », « IHM » | 4.2, 4.3 | `api/comptes/InvitationsTest` (S1), `argos-ui/tests/vues/espaces.spec.ts` (S2, S3) |
| ACC-23 | ACC-23-S1 à S6 | `completer-le-parametrage` « IHM » | 2.1, 2.2, 4.3 | `argos-ui/tests/vues/espaces.spec.ts`, `argos-ui/tests/espaces.test.mjs` ; `e2e/tests/espaces.spec.ts` (S1, S2, S5) |
| ACC-28 | ACC-28-S1 à ACC-28-S4 | `preciser-refus-et-roles-des-comptes` D2 ; DF-ACC-5, DF-ACC-6 | 2.7 à 2.10 | `api/comptes/AcceptationEtRevocationDesInvitationsTest#acc28S1InvitationRevoquee`, `#acc28S2InvitationDejaAcceptee`, `#acc28S3InvitationAdresseeAUneAutrePersonne`, `#acc28S4AcceptationParLAdministrateurDUnAutreEspace` |
| ACC-28 | ACC-28-S5 à ACC-28-S7 | `preciser-refus-et-roles-des-comptes` D2 ; DF-ACC-5, DF-ACC-6 | 2.11 à 2.13 | `workspace/EspacesServiceTest#acc28S5AdresseNonVerifiee`, `#acc28S6PersonneDejaMembre` (service) ; `api/comptes/DefenseEnProfondeurTest#acc28S7AcceptationsSimultanees` |
| ACC-29 | ACC-29-S1 à ACC-29-S4 | `preciser-refus-et-roles-des-comptes` D2, D7 ; DF-ACC-6 | 2.14 à 2.17, 6.2 | `api/comptes/AcceptationEtRevocationDesInvitationsTest#acc29S1EcheanceAQuatorzeJours`, `#acc29S2AcceptationALInstantDeLExpiration`, `#acc29S3AcceptationUneSecondeAvantLExpiration`, `#lEcheanceSuitLHorlogeInjectee` ; `api/comptes/DureeDeValiditeDesInvitationsTest#acc29S4DureeRegleeASeptJours` |
| ACC-30 | ACC-30-S1 à ACC-30-S6 | `preciser-refus-et-roles-des-comptes` D2 ; DF-ACC-6 | 2.18 à 2.20 | `api/comptes/AcceptationEtRevocationDesInvitationsTest#acc30S1InvitationEnAttenteRevoquee`, `#acc30S2InvitationExpireeRevoquee`, `#acc30S3InvitationDejaClose`, `#acc30S4RevocationParUnContributeur`, `#acc30S5RevocationParUnNonMembre`, `#acc30S6InvitationDUnAutreEspace` |

Tests dans [`argos-server/src/test/java/io/argos/api/comptes/`](/argos-server/src/test/java/io/argos/api/comptes/) ; parcours de bout en bout : `api/comptes/ParcoursComptesEtAccesTest`. Les numéros de tâche des lignes ACC-07 à ACC-10 renvoient au [`tasks.md` de `connecter-ihm-oidc`](/openspec/changes/archive/2026-11-18-connecter-ihm-oidc/tasks.md#matrice-de-traçabilité).
