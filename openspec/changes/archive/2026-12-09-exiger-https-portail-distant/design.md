# Conception : exiger HTTPS pour le portail web hors de l'hôte

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — un contrôle local dans la session OIDC de l'IHM et la documentation de déploiement ; seules les sections utiles sont remplies.

## Contexte technique

- La connexion du portail est menée par le gestionnaire de session de l'IHM (`argos-ui/src/session/gestionnaire.ts`) : lecture de la découverte, tirage du `state` et du vérificateur (`aleatoire`, `getRandomValues`), calcul du défi PKCE (`defiPkce`, `crypto.subtle.digest`), construction de l'adresse d'autorisation ; le tout dans un seul `try`, dont le `catch` affiche « Fournisseur d'identité injoignable. Réessayez plus tard. » [EXISTANT — `gestionnaire.ts:116-140` (`seConnecter`), `oidc.ts:58-68`].
- La source cryptographique est injectable (`dependances.crypto`, défaut `globalThis.crypto`) : un test peut fournir un objet sans `subtle` [EXISTANT — `gestionnaire.ts:72`, `:96`].
- Hors contexte sécurisé (page HTTP qui n'est pas `localhost` ni `127.0.0.1`), le navigateur expose `crypto.getRandomValues` mais pas `crypto.subtle` [EXISTANT — AUD-QUA-38, vérifié dans un navigateur ; MDN `Crypto.subtle`]. Le client desktop charge l'IHM par `app://`, déclaré sécurisé [EXISTANT — AUD-QUA-38].
- Le guide publie Keycloak en HTTP sur `127.0.0.1:8180` et ne décrit qu'une règle de proxy, vers Argos [EXISTANT — `compose.yaml:162`, `/docs/deploiement/synology-et-pc.md:231`]. Keycloak lit son adresse publique dans `KC_HOSTNAME` (= `ARGOS_KEYCLOAK_PUBLIC_URL`) [EXISTANT — `compose.yaml:147`]. Le Keycloak du test du royaume livré tourne avec `--proxy-headers=xforwarded` [EXISTANT — `RoyaumeLivreTest`] ; le service `keycloak` de `compose.yaml` lit les mêmes en-têtes (`KC_PROXY_HEADERS: xforwarded`, Q-3).

Motivation : proposal.md.

## Exigences couvertes

- ACC-16 (S1, S2) : contexte non sécurisé signalé avant toute connexion du portail.
- ACC-11-S2 modifié : connexion depuis un autre poste par des adresses HTTPS.

## Objectifs et non-objectifs

**Objectifs :**
- Une personne qui ouvre le portail en HTTP depuis un autre poste lit la vraie cause et la marche à suivre.
- Le guide mène à une connexion qui aboutit depuis un autre poste, Keycloak compris.

**Non-objectifs :**
- Rendre la connexion possible en HTTP hors de l'hôte (écarté par le porteur).
- Changer le serveur, le royaume livré ou le client desktop.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Vue.js 3 SPA — session OIDC (`argos-ui/src/session`) | refuser de lancer la connexion sans `crypto.subtle` et publier l'état d'erreur dédié | appeler la découverte ou le fournisseur dans ce cas ; changer le message des autres échecs | modifié |
| `compose.yaml`, service `keycloak` | lire les en-têtes `X-Forwarded-*` du proxy (`KC_PROXY_HEADERS`) | écouter hors de `127.0.0.1` par défaut | modifié |
| Documentation de déploiement | adresses HTTPS pour les autres postes ; règle de proxy de Keycloak | documenter un accès HTTP hors de l'hôte comme fonctionnel | modifiée |

## Modèle de domaine et invariants

Non applicable — aucun modèle. Invariants :
- INV-1 : sans `crypto.subtle`, aucune requête (découverte comprise) ne part vers le fournisseur d'identité et aucune redirection n'est lancée.
- INV-2 : le message « Fournisseur d'identité injoignable » n'est affiché que si la préparation a échoué alors que `crypto.subtle` existe.

## Traitements et interactions

### DC-1 — Lancement de la connexion du portail

Question : quel message la personne voit-elle selon le contexte de la page ? Type : organigramme (flowchart). Vue cible. Concerne ACC-16-S1, ACC-16-S2, ACC-11-S2.

```mermaid
flowchart TD
    A[Clic sur Se connecter] --> B{crypto.subtle disponible ?}
    B -->|non : page HTTP hors de l'hôte| C[Message : adresse non sécurisée, ouvrir le portail en HTTPS]
    C --> Z[Aucune requête vers le fournisseur]
    B -->|oui : HTTPS, localhost ou app://| D[Découverte, state, défi PKCE]
    D -->|échec| E[Message : fournisseur d'identité injoignable]
    D -->|succès| F[Redirection vers l'émetteur public]
```

Explication : le contrôle précède la découverte ; le message existant ne couvre plus que les échecs réels de préparation.

## États et transitions

Non applicable — l'état `ERREUR` du gestionnaire est réutilisé avec un autre message ; aucun état nouveau.

## Contrats d'interface

Non applicable — aucun contrat REST, MCP ou IPC. Texte affiché proposé (D2) : « Connexion impossible depuis une adresse non sécurisée. Ouvrez le portail à son adresse https:// (ou depuis la machine qui héberge Argos). »

## Persistance et intégrité

Non applicable — aucune donnée.

## Transactions, concurrence et idempotence

Non applicable — la règle de connexion caduque (`caduque()`) est inchangée.

## Sécurité et isolation

- Aucun repli cryptographique faible : la connexion reste en PKCE S256 (ADR-0033, Accepté).
- Le guide ne documente plus de jeton ni de code d'autorisation en clair sur le réseau : seules les adresses HTTPS sont données pour les autres postes.

## Gestion des erreurs et reprise

Le message dédié reste affiché jusqu'à une nouvelle tentative ; recharger le portail en HTTPS suffit.

## Observabilité

Non applicable — erreur côté navigateur, sans journal serveur.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Une installation servie en HTTP aux autres postes ne fonctionnait déjà pas ; elle reçoit désormais un message exact. Migration documentée : proxy inversé HTTPS pour Argos et Keycloak, puis `ARGOS_PUBLIC_URL`, `ARGOS_KEYCLOAK_PUBLIC_URL`, `ARGOS_OIDC_ISSUER_PUBLIC` en `https://` et déclaration de la nouvelle adresse dans le royaume déjà importé. Retour arrière : `git revert`.

## Décisions, alternatives et compromis

### D1 — HTTPS obligatoire hors de l'hôte

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-05.
- **Choix** : le portail n'est documenté et pris en charge, hors `localhost`, qu'en HTTPS derrière le proxy inversé, Keycloak compris.
- **Justification** : condition du navigateur pour `crypto.subtle` ; protège aussi le code d'autorisation et les jetons sur le réseau local et le VPN.
- **Alternatives écartées** : SHA-256 calculé sans `crypto.subtle` — garde un portail en clair sur le réseau et ajoute du code cryptographique à maintenir.
- **Compromis** : un certificat à gérer pour l'accès par VPN : certificat Let's Encrypt d'un nom public pointant vers l'adresse privée, obtenu par défi DNS, sans rien installer sur les postes [DÉCISION — décision du porteur du projet, 2026-12-05, Q-2 de la proposition].
- **ADR** : candidate ADR (statut Proposé, non rédigée ici) : règle transverse de déploiement qui précise ADR-0026 (Accepté).

### D2 — Point de contrôle et message

- **Statut** : [PROPOSITION].
- **Choix** : au début de la connexion, avant la découverte, le gestionnaire teste `this.#crypto?.subtle` ; s'il manque, il passe à l'état `ERREUR` avec le message de « Contrats d'interface » et sort. Le message existant reste pour les autres échecs.
- **Justification** : teste la capacité réellement requise (et non `isSecureContext`, que le code de test ne peut pas simuler sans toucher l'objet global) ; la source est déjà injectable.
- **Alternatives écartées** : distinguer l'erreur dans le `catch` — la découverte serait appelée pour rien et l'erreur levée par `subtle` absent n'est pas typée ; bandeau permanent dès l'ouverture du portail — affiché même à qui ne se connecte pas, hors du parcours de connexion.
- **Compromis** : un navigateur qui exposerait `subtle` hors contexte sécurisé passerait le contrôle ; la connexion y fonctionnerait.
- **ADR** : non : décision locale.

### D3 — Règle de proxy de Keycloak dans le guide

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-05 (principe ; forme : Q-1 de la proposition, nom distinct).
- **Choix** : une seconde règle du proxy inversé de DSM, source `https://<nom de Keycloak>` (nom distinct, par exemple `auth.votre-domaine`, port 443), destination `http://localhost:8180` ; en-têtes `X-Forwarded-*` transmis et lus par Keycloak (`KC_PROXY_HEADERS: xforwarded`, Q-3), qui construit ses adresses à partir de `KC_HOSTNAME` ; Keycloak reste lié à `127.0.0.1` (`ARGOS_KEYCLOAK_BIND`) ; `ARGOS_KEYCLOAK_PUBLIC_URL` et `ARGOS_OIDC_ISSUER_PUBLIC` reprennent cette adresse.
- **Justification** : même point TLS que pour Argos ; aucun port en clair ouvert hors du NAS.
- **Alternatives écartées** : TLS terminé par Keycloak — second certificat à gérer dans le conteneur ; port distinct du même nom — écarté par le porteur (Q-1).
- **ADR** : non — couvert par D1.

## Risques

- Certificat non reconnu par les postes (accès VPN) : la connexion échoue avant le portail → certificat Let's Encrypt d'un nom public obtenu par défi DNS (Q-2 tranchée) et recette depuis un second poste.
- Royaume déjà importé avec les anciennes adresses HTTP : redirection refusée (ACC-11-S4) → le guide renvoie à « Royaume déjà importé ».

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (lignes du guide décalées d'une ligne ; ACC-11-S2 lisible en HTTP).

## Stratégie de vérification

| Exigence | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ACC-16-S1 | unitaire (IHM) | `argos-ui/tests/session.test.mjs` : source cryptographique sans `subtle` ⇒ message d'adresse non sécurisée, aucun appel de découverte ni de transport ; `argos-ui/tests/vues/connexion.spec.ts` : message complet dans l'alerte | existant |
| ACC-16-S2 | unitaire (IHM) | test « fournisseur injoignable » de `session.test.mjs` complété : le message d'adresse non sécurisée n'apparaît pas | existant |
| ACC-11-S2 | recette | R-7 jouée depuis un second poste en HTTPS (NAS ou PC), adresses du guide | portée par `recetter-deploiement-nas-et-postes` (tâche 2.1) |

## Documentation durable impactée

- `/docs/specifications/comptes-acces.md` (ACC-11, ACC-16, DF-ACC-2 si le message y figure, matrice).
- `/docs/deploiement/synology-et-pc.md` (« Adresses de l'instance », « HTTPS derrière le reverse proxy », « 3. Accéder à Argos ») ; `/docs/deploiement/recette-poste.md` (R-7, R-8).
- arc42 §7.3 « Adresses de l'instance » (`/docs/architecture/arc42/07-vue-deploiement.md`) et §8.1/§8.3 (session OIDC, HTTPS hors de l'hôte).
- Aucun diagramme d'arc42 modifié ; inventaire `/docs/architecture/diagrams/README.md` inchangé sauf si DF-ACC-2 change.

## Questions ouvertes

Aucune. Tranchées : Q-1 (nom distinct pour Keycloak), Q-2 (certificat Let's Encrypt par défi DNS pour l'accès par VPN), Q-3 (lecture des en-têtes `X-Forwarded-*` par Keycloak, Keycloak lié à `127.0.0.1`) et Q-4 [DÉCISION — décision du porteur du projet, 2026-12-05]. Q-1 et Q-2 fixent le texte du guide ; Q-3 ajoute `KC_PROXY_HEADERS: xforwarded` au service `keycloak` de `compose.yaml`.

- Q-4 : l'option `proxy-trusted-addresses` de Keycloak (`KC_PROXY_TRUSTED_ADDRESSES`) n'est pas activée. La protection des en-têtes `X-Forwarded-*` repose sur Keycloak lié à `127.0.0.1` (`ARGOS_KEYCLOAK_BIND`), joint par le seul proxy, et sur une règle du proxy qui écrase `X-Forwarded-For` par l'adresse du client ; la documentation de Keycloak qualifie elle-même cette option de protection faible ([guide du proxy inversé de Keycloak](https://www.keycloak.org/server/reverseproxy)) [DÉCISION — décision du porteur du projet, 2026-12-05].
