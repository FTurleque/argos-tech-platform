# Proposition : exiger HTTPS pour le portail web hors de l'hôte

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Le portail web ne peut pas ouvrir de session depuis un autre poste quand il est servi en HTTP : le défi PKCE est calculé par `crypto.subtle`, que le navigateur ne fournit que dans un contexte sécurisé (HTTPS, ou `localhost`), et tout échec de la préparation de la connexion s'affiche « Fournisseur d'identité injoignable » [EXISTANT — `/docs/audit/2026-12-05/README.md`, AUD-QUA-38, Élevée]. Le guide de déploiement fait pourtant ouvrir le portail en `http://<adresse>:8080` depuis le réseau local et par le VPN, et sa mise en service HTTPS ne décrit aucun proxy inversé vers Keycloak, alors que l'émetteur public doit y passer en `https://` [EXISTANT — même constat]. Le scénario ACC-11-S2 (connexion depuis un autre poste) n'a jamais été joué : la recette R-7 le laisse « à rejouer, faute de second poste » [EXISTANT — `/docs/deploiement/recette-poste.md`, R-7].

Le porteur a tranché l'alternative de l'audit : HTTPS obligatoire hors `localhost`, proxy TLS documenté, Keycloak compris, et un message explicite dans l'IHM quand `crypto.subtle` manque, au lieu de « Fournisseur d'identité injoignable » [DÉCISION — décision du porteur du projet, 2026-12-05]. Le calcul de SHA-256 sans `crypto.subtle` est donc écarté.

## What Changes — Changements

- Le portail web ouvert hors contexte sécurisé ne tente pas la connexion et affiche un message qui nomme la cause (adresse non sécurisée) et la marche à suivre (ouvrir le portail en HTTPS ou depuis l'hôte), distinct du message d'indisponibilité du fournisseur d'identité (ACC-16) [DÉCISION — porteur du projet, 2026-12-05].
- ACC-11-S2 précise que la connexion depuis un autre poste passe par des adresses publiques en HTTPS, celle d'Argos et celle de l'émetteur (ACC-11 modifiée) [DÉCISION — porteur du projet, 2026-12-05].
- Le guide de déploiement remplace les adresses `http://<adresse>:8080` et `:8180` données pour les autres postes par des adresses HTTPS servies par le proxy inversé, et décrit la règle de proxy de Keycloak (nom distinct sur le port 443, par exemple `auth.votre-domaine`, destination `http://localhost:8180`, en-têtes transmis) et, pour l'accès par VPN, un certificat Let's Encrypt d'un nom public pointant vers l'adresse privée, obtenu par défi DNS [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1, Q-2] ; l'accès en HTTP n'est documenté que depuis l'hôte (`localhost`).
- Le service `keycloak` de `compose.yaml` lit les en-têtes `X-Forwarded-*` du proxy inversé (`KC_PROXY_HEADERS: xforwarded`) ; Keycloak reste lié à `127.0.0.1`, si bien que seul le proxy le joint [DÉCISION — décision du porteur du projet, 2026-12-05, Q-3].
- Un test de l'IHM retire `crypto.subtle` et vérifie le message (ACC-16-S1) ; la recette R-7 est jouée depuis un second poste en HTTPS (ACC-11-S2).
- Aucun changement du serveur, du client desktop (schéma `app://` déclaré sécurisé) ni du schéma de base. **BREAKING** (exploitation) : une installation qui sert le portail en HTTP aux autres postes doit passer par le proxy HTTPS ; elle ne fonctionnait déjà pas.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `comptes-acces` : ACC-11 modifiée (ACC-11-S2 en HTTPS) ; ajout d'ACC-16 (contexte non sécurisé signalé avant toute connexion du portail).

## Périmètre

### Inclus

- `argos-ui` : détection du contexte non sécurisé avant la préparation de la connexion, message dédié, test sans `crypto.subtle`.
- `/docs/deploiement/synology-et-pc.md` : sections « Se connecter depuis un autre poste », « HTTPS derrière le reverse proxy », « 3. Accéder à Argos » ; `/docs/deploiement/recette-poste.md` (R-7, R-8) ; fiche `/docs/specifications/comptes-acces.md` ; arc42 §7 et §8 (déploiement, sécurité).

### Exclu

- Calcul de SHA-256 sans `crypto.subtle` (bibliothèque ou code embarqué) : écarté [DÉCISION — porteur du projet, 2026-12-05].
- Terminaison TLS par Argos ou par Keycloak eux-mêmes : le guide garde le proxy inversé de DSM (ou un proxy équivalent sur PC) comme seul point TLS [EXISTANT — `/docs/deploiement/synology-et-pc.md:197`].
- Client desktop : non touché (`app://` est un contexte sécurisé) [EXISTANT — AUD-QUA-38].
- Royaume Keycloak livré : réglages TLS et « SSL requis » inchangés (ACC-13).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur du portail depuis un autre poste | reçoit un message qui nomme la cause au lieu d'une fausse panne du fournisseur ; se connecte en HTTPS | [PROPOSITION] |
| Exploitant de l'instance (NAS ou PC) | configure le proxy inversé HTTPS pour Argos et pour Keycloak selon le guide | [PROPOSITION] |
| Porteur du projet | a tranché HTTPS obligatoire hors `localhost`, le nom distinct de Keycloak (Q-1) et le certificat de l'accès par VPN (Q-2) le 2026-12-05 ; joue la recette depuis un second poste | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Défi PKCE par `source.subtle.digest`, sans repli | [EXISTANT] | `argos-ui/src/session/oidc.ts:65-68` |
| Tout échec de préparation affiche « Fournisseur d'identité injoignable. Réessayez plus tard. » | [EXISTANT] | `argos-ui/src/session/gestionnaire.ts:138-140` |
| `crypto.subtle` absent hors contexte sécurisé, `getRandomValues` présent | [EXISTANT] | AUD-QUA-38 (vérification dans un navigateur, `isSecureContext=false`) ; MDN `Crypto.subtle` |
| Guide : autres postes en `http://192.168.1.20:8080` et `:8180` | [EXISTANT] | `/docs/deploiement/synology-et-pc.md:169-179`, `:229-230` |
| Guide : adresses `https://` exigées, aucune règle de proxy pour Keycloak | [EXISTANT] | `/docs/deploiement/synology-et-pc.md:197`, `:231` (seule règle : `https://argos.votre-domaine` vers `http://localhost:8080`), `:233` (ne pas ouvrir 8180) ; `compose.yaml:162` (Keycloak publié en HTTP sur `127.0.0.1:8180`), `:147` (`KC_HOSTNAME` = `ARGOS_KEYCLOAK_PUBLIC_URL`) |
| ACC-11-S2 « connexion depuis un autre poste » | [PROPOSITION] | `/openspec/specs/comptes-acces/spec.md` (ACC-11, statut [PROPOSITION]) |
| Second poste jamais joué | [EXISTANT] | `/docs/deploiement/recette-poste.md` R-7 (« second poste à rejouer ») et R-8 |
| HTTPS obligatoire hors `localhost`, proxy documenté Keycloak compris, message explicite | [DÉCISION] | décision du porteur du projet, 2026-12-05 |
| Keycloak publié derrière le proxy TLS sous un nom distinct (par exemple `auth.votre-domaine`), port 443 | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-1) |
| Accès par VPN sans nom public : certificat Let's Encrypt d'un nom public pointant vers l'adresse privée, défi DNS, rien à installer sur les postes | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-2) |

## Écarts constatés

- Les lignes du guide citées par l'audit ont bougé d'une ligne à HEAD `8ec6271` : `:228-229` sont `:229-230`, `:230` est `:231`, `:196` est `:197`, `:232` est `:233`. Le message est en `gestionnaire.ts:139` (bloc `catch` `:138-140`). Le reste des preuves tient.
- ACC-11-S2 se lit aujourd'hui comme satisfaisable en HTTP ; la modification le rend conforme à la décision du porteur sans affaiblir l'exigence.

## Impact

- **Composants** (arc42 §5) : Vue.js 3 SPA (session OIDC du portail) ; aucun composant du Quarkus Backend ; documentation de déploiement.
- **Contrats d'interface** : aucun contrat REST, MCP ou IPC ne change.
- **Données et persistance** : aucune ; aucune migration.
- **Sécurité, confidentialité, droits** : le portail distant n'est plus documenté qu'en HTTPS (jetons et code d'autorisation jamais en clair sur le réseau).
- **Exploitation et observabilité** : l'exploitant ajoute une règle de proxy inversé pour Keycloak ; un certificat couvre les deux noms (Argos et Keycloak) ; pour l'accès par VPN, ce certificat Let's Encrypt est obtenu par défi DNS, sans rien installer sur les postes.
- **Documentation durable à mettre à jour** : fiche `comptes-acces`, guide de déploiement, recette du poste, arc42 §7 (déploiement) et §8 (sécurité, session OIDC).
- **ADR** : ADR-0026 et ADR-0027 (Acceptés) inchangés ; la décision « HTTPS obligatoire hors `localhost` » est candidate à un ADR (design.md, D1), non rédigé par ce changement.
- **Dépendances entre changements** : aucune ; `securiser-publication-desktop` touche aussi le guide (section « Client desktop »), sans recouvrement de section.

## Conception requise

allégée — un contrôle local dans l'IHM et un message ; la conception fixe le point de contrôle, le texte et la forme de la règle de proxy.

## Questions ouvertes

Aucune : Q-1, Q-2 et Q-3 sont tranchées par le porteur du projet le 2026-12-05.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Keycloak est-il publié derrière le proxy sous un **nom** distinct (par exemple `auth.votre-domaine`) ou sous un **port** distinct du même nom ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md, D3] : nom distinct (par exemple `auth.votre-domaine`) sur le port 443, derrière le proxy TLS ; le guide documente cette option. Port distinct du même nom écarté (tâche 3.2) | porteur du projet |
| Q-2 | Pour l'accès par VPN sans nom de domaine public, quel certificat le guide recommande-t-il (certificat Let's Encrypt d'un nom public pointant vers l'adresse privée, ou certificat auto-signé de DSM importé sur les postes) ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md, D1, D3] : certificat Let's Encrypt d'un nom public pointant vers l'adresse privée, obtenu par défi DNS ; aucun certificat à installer sur les postes. Certificat auto-signé importé sur les postes écarté (tâche 3.2) | porteur du projet |
| Q-3 | Le Keycloak fourni lit-il les en-têtes `X-Forwarded-*` du proxy (`KC_PROXY_HEADERS=xforwarded` dans `compose.yaml`), pour juger « SSL requis » sur l'adresse du poste ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md Q-3] : oui, dans ce changement ; Keycloak reste lié à `127.0.0.1` pour que seul le proxy le joigne (tâche 3.5) | porteur du projet |
