---
id: SEC-0057
title: "Authentification OIDC par Keycloak, session de l'IHM en mémoire, configuration lue à l'exécution"
domain: security
rules: false
---

# Authentification OIDC par Keycloak, session de l'IHM en mémoire, configuration lue à l'exécution

## Context

ARGOS doit identifier des personnes venues d'horizons différents, sans annuaire d'entreprise ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)). Il est hébergé sur un NAS de 8 Go ([GEN-0026](GEN-0026-hebergement-synology.md)). Le porteur a choisi Keycloak le 2026-11-16, avec une inscription sur invitation.

La même IHM tourne dans le navigateur et dans le client desktop ([ARCH-0061](ARCH-0061-client-desktop-electron.md)). Une image unique sert le PC et le NAS : un émetteur figé à la compilation n'autorise la connexion que depuis le poste hôte (AUD-DEP-21). La RFC 8252 demande à une application native d'ouvrir l'autorisation dans le navigateur du système.

### Critères de décision

1. Aucun jeton hors de la mémoire de la page (critère décisif pour la session).
2. Une image unique, une seule source de l'adresse de l'émetteur (critère décisif pour la configuration).
3. OIDC standard, avec Authorization Code et PKCE.
4. Fournisseur gratuit, sous licence permissive, auto-hébergeable sur le NAS et disponible en test.
5. Comptes créés sur invitation.
6. Même code de session pour le portail et le desktop.

### Alternatives

- **SAML** — moins adapté à une API ; gardé pour un fournisseur qui l'imposerait. Étudiée à l'époque (ADR-0008).
- **Comptes locaux** — mots de passe et second facteur à construire et à auditer. Étudiée à l'époque (ADR-0008).
- **SSO Server de DSM** — lié au NAS, aucune image pour les tests. Étudiée à l'époque (ADR-0027).
- **Authentik** — deux conteneurs de plus, environnement de test à construire. Étudiée à l'époque (ADR-0027).
- **`oidc-client-ts`** — jetons en `sessionStorage` par défaut, mal adapté au retour du desktop. Étudiée à l'époque (ADR-0033).
- **Connexion dans la fenêtre du desktop** — mot de passe saisi dans une fenêtre de l'application, contraire à la RFC 8252. Étudiée à l'époque (ADR-0033).
- **Jeton du desktop conservé par `safeStorage`** — jeton sur le disque, non demandé. Étudiée à l'époque (ADR-0033).
- **Émetteur en argument de construction de l'image** — une image par instance, deux copies de la valeur. Étudiée à l'époque (ADR-0038).

## Decision

**Statut : acceptée (2026-12-19).** Porteur du projet ; consolide ADR-0008 (2026-11-24), ADR-0027 et ADR-0033 (2026-11-18), ADR-0038 (2026-11-29).

ARGOS délègue l'authentification à un Keycloak auto-hébergé. L'IHM garde sa session en mémoire et lit l'adresse de l'émetteur auprès du serveur : aucun jeton n'est écrit et aucune image n'est liée à une instance.

1. **Partage des rôles.** Keycloak authentifie ; ARGOS autorise ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)). Keycloak ne connaît aucun rôle d'espace.
2. **Inscription.** L'inscription libre est fermée dans Keycloak. ARGOS crée un compte à la première connexion d'une adresse e-mail vérifiée et invitée, ou de l'administrateur initial.
3. **Jetons.** L'IHM et le desktop emploient un client public avec PKCE S256. L'API vérifie la signature, l'émetteur, l'audience et l'expiration de chaque jeton.
4. **Session.** Un code minimal, sans dépendance, tient les jetons dans la mémoire de la page. Ils sont perdus au rechargement et à la fermeture. Seule la demande de connexion en cours passe par `sessionStorage`, et elle est effacée au retour.
5. **Desktop.** L'autorisation s'ouvre dans le navigateur du système et revient sur `127.0.0.1`, port éphémère, ouvert cinq minutes au plus.
6. **Configuration.** L'IHM lit l'émetteur public et l'identifiant du client dans `GET /api/v1/system/info`. Sans réponse valable, elle affiche une erreur et ne tente rien. La politique de sécurité du contenu nomme ce même émetteur.
7. **Déploiement.** Keycloak est le service du profil `idp-local`, dans une image optimisée construite localement, compatible avec un système de fichiers en lecture seule.

Périmètre : comptes, session de l'IHM, connexion du desktop, royaume livré. Hors périmètre : rôles et cloisonnement ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)), autres comportements du desktop ([ARCH-0061](ARCH-0061-client-desktop-electron.md)).

## Do's and Don'ts

### Do
- Vérifier le `state` au retour et nettoyer l'adresse.
- Changer d'émetteur dans `.env`, puis redémarrer.
- Servir le portail et l'émetteur en HTTPS hors du poste hôte : PKCE l'exige.

### Don't
- Ne pas écrire un jeton dans `localStorage`, `sessionStorage`, un cookie, une adresse ou un journal.
- Ne pas prévoir d'émetteur par défaut dans le bundle de production.
- Ne pas ouvrir l'inscription libre.
- Ne pas exposer dans la réponse publique autre chose que l'émetteur et le client public.

## Consequences

### Positive
- Mots de passe, second facteur et révocation sont l'affaire de Keycloak.
- Aucun jeton n'est écrit sur le disque, et un seul code de session sert les deux clients.
- La même image se déploie partout, et l'IHM ne peut pas diverger de la politique de sécurité du contenu.

### Negative
- Un conteneur de plus, à sauvegarder et à reconstruire à chaque version de Keycloak.
- Reconnexion à chaque rechargement, adoucie par la session du fournisseur.
- Du code de sécurité à maintenir ; la signature de l'`id_token` n'est pas vérifiée côté client, où il ne sert qu'à la déconnexion.

### Risks
- Keycloak arrêté, plus personne ne se connecte ; les jetons émis valent jusqu'à leur expiration (risque R-18).
- La mémoire de Keycloak est estimée entre 500 Mo et 1 Go. **Hypothèse à valider** sur le NAS.
- Un défaut du code de session exposerait des comptes : parcours testé contre un vrai Keycloak. Une fonction OIDC que ce code ne couvre pas rouvre le choix d'une bibliothèque.

### Réversibilité
Le fournisseur OIDC peut changer sans changer le protocole. Conserver la session du desktop reste possible plus tard, sans changer les exigences ACC-07 à ACC-10.

## Compliance and Enforcement

### Automated Enforcement
- `argos-ui/tests/` : session et PKCE (`oidc.test.mjs`, `session.test.mjs`, `autorisation.test.mjs`), aucun jeton stocké (`securite-session.test.mjs`), aucun émetteur figé (`bundle.test.mjs`).
- `argos-desktop/test/connexion.test.js`, `argos-desktop/test/ui-protocol.test.js` : retour local et politique de sécurité du contenu.
- `argos-server/src/test/java/io/argos/api/comptes/` : jetons (`AuthentificationTest`), invitation (`PremiereConnexionTest`, `InvitationsTest`), parcours et royaume contre un vrai Keycloak (`ClientIhmOidcTest`, `RoyaumeLivreTest`).
- `argos-server/src/test/java/io/argos/api/security/EnTetesSecuriteTest.java` : émetteur nommé par la politique de sécurité du contenu.
- `e2e/tests/connexion.spec.ts`, `e2e/desktop/connexion.spec.ts` : connexion de bout en bout.

### Manual Enforcement
- La revue de sécurité contrôle le royaume (durées, second facteur, mots de passe), la politique de sécurité du contenu et les canaux du desktop.
- La recette ouvre le portail depuis l'hôte, puis depuis un autre poste. La mémoire de Keycloak reste à mesurer sur le NAS.

## References

- Changement OpenSpec : [`gerer-comptes-et-acces`](/openspec/changes/archive/2026-11-17-gerer-comptes-et-acces/proposal.md), [`connecter-ihm-oidc`](/openspec/changes/archive/2026-11-18-connecter-ihm-oidc/design.md), [`rendre-portail-deployable`](/openspec/changes/archive/2026-11-25-rendre-portail-deployable/proposal.md) ; exigences ACC-01, ACC-02, ACC-07 à ACC-12 ([`comptes-acces`](../../specifications/comptes-acces.md))
- Vues arc42 : [§8.1 Identité et accès](../arc42/08-concepts-transverses.md#81-identité-et-accès), [§7.3 Serveur Synology](../arc42/07-vue-deploiement.md#73-serveur-synology-gen-0026)
- Étude ou PR : risque R-18 ([registre](../risks/register.md))
- Remplace : [ADR-0008](../../project/history/adr/0008-iam-oidc.md), [ADR-0027](../../project/history/adr/0027-keycloak-idp-auto-heberge.md), [ADR-0033](../../project/history/adr/0033-session-oidc-ihm-memoire-bouclage.md), [ADR-0038](../../project/history/adr/0038-configuration-ihm-a-l-execution.md) · Remplacé par : —
