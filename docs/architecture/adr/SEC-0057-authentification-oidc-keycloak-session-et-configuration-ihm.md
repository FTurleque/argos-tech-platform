---
id: SEC-0057
title: "Authentification OIDC par Keycloak, session de l'IHM en mémoire, configuration lue à l'exécution"
domain: security
rules: false
---

# Authentification OIDC par Keycloak, session de l'IHM en mémoire, configuration lue à l'exécution

- **Statut** : Accepté
- **Date** : 2026-12-19
- **Décideurs** : porteur du projet (consolidation validée le 2026-12-19, sens des décisions inchangé) ; décisions d'origine : ADR-0008 le 2026-11-24, ADR-0027 le 2026-11-18, ADR-0033 le 2026-11-18, ADR-0038 le 2026-11-29 (décision de principe du 2026-11-24)
- **Remplace** : [ADR-0008](archive/0008-iam-oidc.md), [ADR-0027](archive/0027-keycloak-idp-auto-heberge.md), [ADR-0033](archive/0033-session-oidc-ihm-memoire-bouclage.md), [ADR-0038](archive/0038-configuration-ihm-a-l-execution.md)
- **Remplacé par** : —
- **Précise** : [ARCH-0061](ARCH-0061-client-desktop-electron.md) pour la connexion du client desktop

## Context

ARGOS gère des accès par espace et par rôle. Il est un produit ouvert à tous les publics, porté à titre personnel ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)) et hébergé sur le Synology du porteur ([GEN-0026](GEN-0026-hebergement-synology.md)) : aucun IdP d'entreprise n'existe. Le porteur a choisi Keycloak le 2026-11-16 (question Q-1 du changement [`gerer-comptes-et-acces`](/openspec/changes/archive/2026-11-17-gerer-comptes-et-acces/proposal.md)), avec une inscription sur invitation (Q-2).

La même IHM Vue 3 tourne dans le navigateur (portail web) et dans le client desktop Electron, servie par le protocole interne `app://argos` sous une CSP stricte ([ARCH-0061](ARCH-0061-client-desktop-electron.md)). Le serveur valide les jetons avec `quarkus-oidc` (Apache-2.0) ; ses tests utilisent le Keycloak des Dev Services Quarkus.

Constat AUD-DEP-21 de l'audit du 2026-11-21 : un émetteur OIDC figé à la compilation par Vite ne permet la connexion que sur le poste hôte. L'image unique sert le PC et le Synology ; l'émetteur est une donnée de l'instance, comme l'adresse publique d'ARGOS. Le navigateur et les jetons connaissent l'émetteur **public** du royaume ; le serveur peut joindre le royaume par une adresse interne au réseau du projet (profil `idp-local`).

RFC 8252 : les applications natives utilisent un agent utilisateur externe (§8.12) ; la redirection vers l'interface de bouclage accepte un port quelconque (§7.3).

### Critères de décision

1. Gratuit et sous licence permissive ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)).
2. Auto-hébergeable en conteneur sur le Synology, avec une empreinte mémoire compatible avec 8 Go partagés.
3. OIDC standard : Authorization Code + PKCE pour l'IHM et le client desktop, jetons porteurs pour l'API.
4. Inscription désactivable, comptes créés par invitation.
5. Aucun jeton lisible par un script hors de la mémoire de la page, ni dans une adresse ou un journal.
6. Même code de session pour le portail web et le desktop ; conformité RFC 8252 (aucune page du fournisseur dans l'application).
7. Aucune dépendance supplémentaire, ou une dépendance sous licence permissive.
8. Logique testable sans navigateur ni fournisseur réel ; tests automatisés sans service externe.
9. Une image unique, sans reconstruction pour changer d'émetteur ; une seule source de l'émetteur pour l'IHM, la politique de sécurité du contenu et Keycloak ; aucun émetteur par défaut dans le bundle de production ; aucune information sensible ajoutée à la réponse publique.

### Alternatives

- **SAML** — moins naturel pour les API modernes ; reste une option seulement si l'IdP l'impose. Étudiée à l'époque.
- **Comptes locaux ARGOS** — mots de passe, MFA et provisioning à construire et à auditer. Étudiée à l'époque.
- **SSO Server de DSM** — lié au NAS, donc à réécrire pour l'hébergement en ligne ; aucune image de conteneur pour les tests ; fonctions OIDC et MFA moins documentées. Étudiée à l'époque.
- **Authentik** — deux conteneurs supplémentaires (serveur et worker) en plus de sa base ; aucun Dev Services Quarkus, donc un environnement de test à construire. Étudiée à l'époque.
- **Bibliothèque `oidc-client-ts` (Apache-2.0)** — stockage par défaut dans `sessionStorage` à remplacer ; modèle de navigation mal adapté au retour mené par le processus principal du desktop ; dépendance à suivre. Étudiée à l'époque.
- **Desktop : redirection `app://argos/` interceptée dans la fenêtre** — la page du fournisseur s'afficherait dans l'application (RFC 8252 §8.12) et le mot de passe serait saisi dans une fenêtre contrôlée par l'application. Étudiée à l'époque.
- **Desktop : persistance du jeton de renouvellement par `safeStorage`** — jeton sur le disque, même chiffré ; non demandé. Étudiée à l'époque.
- **Émetteur fourni en arguments de construction de l'image** — reconstruction à chaque changement d'émetteur, image liée à une instance, seconde copie de la valeur pour la politique de sécurité du contenu (risque de désaccord). Étudiée à l'époque.

## Decision

**ARGOS délègue l'authentification à un Keycloak auto-hébergé par OIDC ; l'IHM tient sa session en mémoire avec une implémentation minimale sans dépendance ; l'émetteur est lu à l'exécution dans la réponse publique du serveur.**

1. **Protocole et autorisation.** OIDC. L'autorisation fine reste dans ARGOS : espace, projet, rôle et permissions ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)). Keycloak ne porte aucun rôle d'espace. SAML n'est utilisé que si l'IdP l'impose.
2. **Fournisseur.** Keycloak auto-hébergé, royaume `argos`. L'inscription libre est désactivée dans Keycloak. ARGOS ne crée un compte, à la première connexion, que pour une adresse e-mail vérifiée destinataire d'une invitation en attente, ou pour l'administrateur plateforme initial (`ARGOS_ADMIN_EMAIL`).
3. **Clients et jetons.** Client public `argos-ui` (Authorization Code + PKCE S256) pour l'IHM et le client desktop. L'API (`quarkus.oidc.application-type=service`) vérifie signature, émetteur, audience `argos-server` et expiration de chaque jeton.
4. **Déploiement.** Sur le PC et le NAS, Keycloak est le service du profil `idp-local` de `compose.yaml` ([guide de déploiement](/docs/deploiement/synology-et-pc.md)). Il s'exécute depuis une image optimisée construite localement ([`deploiement/keycloak/Dockerfile`](/deploiement/keycloak/Dockerfile), `kc.sh build` puis `start --optimized`), seule forme compatible avec un système de fichiers racine en lecture seule (EXP-16, décision du porteur du 2026-11-24 sur Q-1 du changement `durcir-conteneurs-de-service`). Le serveur lit l'URL du royaume dans `ARGOS_OIDC_URL`.
5. **Session de l'IHM.** `argos-ui/src/session/` est une implémentation minimale sans dépendance : PKCE S256, state aléatoire vérifié, adresse nettoyée au retour, renouvellement avant expiration, fin de session chez le fournisseur.
6. **Jetons en mémoire.** Les jetons vivent dans la seule mémoire de la page (champ privé), jamais dans un stockage du navigateur, un cookie, une adresse ou un journal ; ils sont perdus au rechargement de la page ou à la fermeture du desktop. Aucun jeton de renouvellement n'est persisté.
7. **Portail web.** Redirection pleine page. Seule la demande en cours (state, vérificateur PKCE, adresse de retour, vue demandée) est écrite dans `sessionStorage` pendant la redirection, puis effacée au retour avant vérification.
8. **Desktop.** Autorisation dans le navigateur du système. Le processus principal écoute `http://127.0.0.1:<port éphémère>/argos/retour` le temps d'un retour, n'ouvre que des adresses de l'émetteur configuré avec PKCE S256, et rend à l'IHM le code et le state, qu'elle échange avec son vérificateur. La CSP de l'IHM n'ajoute que l'origine du fournisseur configuré. Le port local reste ouvert au plus cinq minutes pendant une connexion.
9. **Configuration à l'exécution.** La réponse publique `GET /api/v1/system/info` porte `oidcIssuer` (émetteur public) et `oidcClientId` (client public de l'IHM). Le serveur les lit dans `argos.ui.oidc.emetteur` (`ARGOS_OIDC_ISSUER_PUBLIC`, par défaut `ARGOS_OIDC_URL`) et `argos.ui.oidc.client-id`. L'IHM lit ces deux valeurs avant toute connexion et ne conserve aucun émetteur par défaut : sans réponse valable, elle affiche l'état d'erreur de la connexion et ne tente rien.
10. **Politique de sécurité du contenu.** Celle que pose le serveur nomme l'origine de ce même émetteur. Un test construit le bundle de production et échoue s'il contient une adresse d'émetteur figée.
11. **Réglages du desktop.** Le client desktop garde ses réglages d'emballage (`apiUrl`, `oidcUrl`) pour sa politique de sécurité du contenu et la destination de l'autorisation ; ils désignent le même émetteur que le serveur.

Périmètre : `argos-server` (comptes, accès, en-têtes de sécurité, identité publique), `argos-ui/src/session/`, connexion du desktop, royaume livré, profil `idp-local`. Hors périmètre : rôles et isolation des données ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)), comportement général du client desktop ([ARCH-0061](ARCH-0061-client-desktop-electron.md)).

## Do's and Don'ts

### Do
- Faire vérifier par l'API la signature, l'émetteur, l'audience `argos-server` et l'expiration de chaque jeton.
- Créer un compte à la première connexion seulement pour une adresse e-mail vérifiée invitée ou pour `ARGOS_ADMIN_EMAIL`.
- Garder l'autorisation (espaces, rôles, cloisonnement) dans ARGOS.
- Tenir les jetons dans la mémoire de la page et utiliser PKCE S256 avec un state aléatoire vérifié.
- Lire l'émetteur et le client public de l'IHM dans `GET /api/v1/system/info` avant toute connexion.
- Faire nommer le même émetteur par la politique de sécurité du contenu du serveur.
- Ouvrir l'autorisation du desktop dans le navigateur du système.
- Changer d'émetteur par `.env` et un redémarrage, sans reconstruire l'image.

### Don't
- Ne pas activer l'inscription libre dans Keycloak ni confier un rôle d'espace à Keycloak.
- Ne pas écrire un jeton dans `localStorage`, `sessionStorage`, un cookie, une adresse ou un journal.
- Ne pas persister le jeton de renouvellement du desktop (`safeStorage`).
- Ne pas afficher une page du fournisseur dans une fenêtre de l'application.
- Ne pas figer une adresse d'émetteur dans le bundle de production, ni prévoir de repli vers un émetteur par défaut.
- Ne pas ajouter de dépendance de session sans licence permissive.
- Ne pas exposer dans la réponse publique d'autre donnée que l'émetteur et le client public.

## Consequences

### Positive
- La surface d'authentification est réduite ; MFA, gestion des mots de passe et révocation sont délégués à Keycloak.
- Même fournisseur en développement, en test et en exploitation ; passage à un hébergement en ligne sans changer le code.
- Aucun jeton écrit sur le disque ni exposé à un script hors de la mémoire de la page ; un seul code de session pour les deux clients ; aucune dépendance nouvelle ; mot de passe du desktop saisi dans le navigateur du système (RFC 8252).
- Le même artefact se déploie sur le PC et sur le NAS ; l'émetteur de l'IHM et celui de la politique de sécurité du contenu ne peuvent pas diverger.

### Negative
- Un conteneur de plus sur le Synology, avec sa sauvegarde ; une image Keycloak à reconstruire à chaque changement de version (`docker compose --profile idp-local up -d --build`).
- Disponibilité d'ARGOS liée à celle de Keycloak (risque R-18) : les jetons déjà émis restent valides jusqu'à expiration.
- Reconnexion à chaque rechargement de page et à chaque lancement du desktop (atténuée par la session du fournisseur).
- Code de sécurité maintenu dans le dépôt ; l'`id_token` n'est pas validé en signature côté client (utilisé seulement comme `id_token_hint`).
- La page dépend d'une requête au serveur avant de proposer la connexion ; le desktop reçoit l'émetteur à l'emballage et à l'exécution.

### Risks
- JVM Keycloak gourmande en mémoire. **Hypothèse à valider** : de l'ordre de 500 Mo à 1 Go. Mesure sur le Synology à faire.
- Erreur d'implémentation du code de session : réduite par les tests unitaires et le parcours réel contre Keycloak (`ClientIhmOidcTest`).
- Réponse inattendue du serveur à l'IHM : elle refuse alors toute connexion plutôt que de se rabattre sur une valeur par défaut.

### Réversibilité
Une persistance du jeton de renouvellement du desktop reste possible plus tard (question Q-1 du changement `connecter-ihm-oidc`) sans changer les exigences ACC-07 à ACC-10. Le fournisseur peut changer sans changer le protocole, l'émetteur étant lu à l'exécution.

## Écarts constatés

- [EXISTANT] `ComptesService` lit `argos.comptes.inscription` (`argos-server/src/main/resources/application.properties`, défaut `invitation`, valeur conforme à la décision) et accepte aussi `ouverte`, qui crée le compte de toute personne authentifiée (`InscriptionOuverteTest`, ACC-02-S5). Ce mode n'est pas une décision de cet ADR et reste hors de la décision tant qu'aucun ADR ne l'adopte. [DÉCISION — porteur du projet, 2026-12-19] Seul un administrateur invite des utilisateurs et une personne n'a qu'un compte : le mode `ouverte` n'est pas voulu, et son retrait relève d'un changement OpenSpec distinct.

## Compliance and Enforcement

### Automated Enforcement
- `argos-ui/tests/oidc.test.mjs`, `session.test.mjs`, `autorisation.test.mjs` : PKCE, state, jetons en mémoire, renouvellement, expiration, lecture de la configuration dans l'identité publique, échec sans repli.
- `argos-ui/tests/securite-session.test.mjs` : seuls `suivi-poste.ts` et `session.ts` écrivent dans le stockage du navigateur (demande transitoire, aucun jeton) ; aucun cookie ; aucun `v-html` ; aucun journal dans la couche session.
- `argos-ui/tests/bundle.test.mjs` : le bundle de production, y compris celui embarqué par le desktop, ne contient aucune adresse d'émetteur figée.
- `argos-desktop/test/connexion.test.js`, `ui-protocol.test.js` : connexion par l'interface de bouclage, protocole `app://argos`.
- `argos-server/src/test/java/io/argos/api/comptes/` : `AuthentificationTest` (jeton absent, invalide, d'une autre audience ; réponse publique), `PremiereConnexionTest`, `InvitationsTest`, `ClientIhmOidcTest` (parcours réel contre le Keycloak des Dev Services : portail, bouclage à port libre, origine `app://argos`, PKCE obligatoire), `RoyaumeLivreTest` (royaume livré importé par un vrai Keycloak).
- `argos-server/src/test/java/io/argos/api/security/EnTetesSecuriteTest.java` : la politique de sécurité du contenu nomme l'émetteur configuré.
- `e2e/tests/connexion.spec.ts` (navigateur) et `e2e/desktop/connexion.spec.ts` (Electron) : connexion de bout en bout.
- `scripts/verifier-configuration.mjs` : toute variable `ARGOS_*` lue par le serveur en production (dont `ARGOS_OIDC_URL`, `ARGOS_OIDC_ISSUER_PUBLIC`) est transmise par `compose.yaml`, déclarée dans le modèle d'environnement et citée dans le guide de déploiement.

### Manual Enforcement
- Revue de sécurité de la configuration du royaume (durées des jetons, MFA, politique de mot de passe) et de la CSP et des canaux du desktop.
- Déploiement sur le Synology et mesure de la mémoire consommée par Keycloak.
- Recette du portail servi par l'image, depuis l'hôte puis depuis un autre poste (`docs/deploiement/recette-poste.md`).
- Revue de toute nouvelle dépendance de session au regard de la licence ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)).

## References

- Exigences : ACC-01, ACC-02, ACC-07 à ACC-12 ([spec principale](/openspec/specs/comptes-acces/spec.md)) ; changements archivés [`2026-11-17-gerer-comptes-et-acces`](/openspec/changes/archive/2026-11-17-gerer-comptes-et-acces/proposal.md), [`2026-11-18-connecter-ihm-oidc`](/openspec/changes/archive/2026-11-18-connecter-ihm-oidc/design.md) (DC-1 à DC-4), [`2026-11-25-rendre-portail-deployable`](/openspec/changes/archive/2026-11-25-rendre-portail-deployable/proposal.md) (DC-1, DC-2).
- Scénarios qualité : changement d'émetteur sans reconstruction (ACC-11-S3) ; risque R-18 ([registre](../risks/register.md)).
- Diagrammes : DF-ACC-1 et DF-ACC-2 ([`docs/specifications/comptes-acces.md`](/docs/specifications/comptes-acces.md)).
- Vues arc42 : [contexte et périmètre](../arc42/03-contexte-perimetre.md), [déploiement](../arc42/07-vue-deploiement.md), [concepts transverses](../arc42/08-concepts-transverses.md).
- Fichiers source : `argos-ui/src/session/`, `argos-ui/src/api/autorisation.ts`, `argos-desktop/src/connexion.js`, `argos-desktop/src/ui-protocol.js`, `argos-server/src/main/resources/application.properties`, `argos-server/src/main/java/io/argos/api/SystemInfoResource.java`, `argos-server/src/main/java/io/argos/api/security/EnTetesSecurite.java`, `argos-server/src/test/resources/keycloak/argos-realm.json`.
- Remplace : [ADR-0008](archive/0008-iam-oidc.md), [ADR-0027](archive/0027-keycloak-idp-auto-heberge.md), [ADR-0033](archive/0033-session-oidc-ihm-memoire-bouclage.md), [ADR-0038](archive/0038-configuration-ihm-a-l-execution.md).
- Liés : [SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md), [ARCH-0061](ARCH-0061-client-desktop-electron.md), [GEN-0026](GEN-0026-hebergement-synology.md), [GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md).
