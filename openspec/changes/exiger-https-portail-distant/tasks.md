# Tâches : exiger HTTPS pour le portail web hors de l'hôte

<!--
Constat AUD-QUA-38 (/docs/audit/2026-12-05/README.md), décision du porteur du 2026-12-05 : HTTPS obligatoire hors localhost.
Aucune migration Flyway, aucun ADR rédigé (D1 candidate).
-->

## 1. Questions du guide

- [x] 1.1 Faire trancher Q-1 (Keycloak derrière le proxy sous un nom ou sous un port distinct) et Q-2 (certificat recommandé pour l'accès par VPN sans nom public) par le porteur — couvre AUD-QUA-38, ACC-11-S2 — vérification : réponses datées consignées dans proposal.md (« Questions ouvertes ») et design.md D1, D3 [DÉCISION — décision du porteur du projet, 2026-12-05 : nom distinct sur le port 443 ; certificat Let's Encrypt par défi DNS]

## 2. Message de contexte non sécurisé dans l'IHM

- [x] 2.1 Écrire d'abord, dans `argos-ui/tests/session.test.mjs`, le test « source cryptographique sans `subtle` » : le gestionnaire reçoit un objet `crypto` avec `getRandomValues` et sans `subtle` ; `seConnecter` laisse l'état `ERREUR` avec le message d'adresse non sécurisée, sans appel de découverte ni de transport (design.md D2, INV-1) — couvre AUD-QUA-38, ACC-16-S1 — vérification : le test échoue avant la tâche 2.2 (message « Fournisseur d'identité injoignable » obtenu), `npm --prefix argos-ui test` le montre rouge
- [x] 2.2 Ajouter le contrôle de design.md D2 au début de `seConnecter` (`argos-ui/src/session/gestionnaire.ts`), avant la découverte, avec le texte de design.md « Contrats d'interface » — couvre ACC-16-S1 — vérification : le test de 2.1 passe ; `npm --prefix argos-ui test`, `npm --prefix argos-ui run typecheck` et `npm --prefix argos-ui run build` verts
- [x] 2.3 Compléter le test « fournisseur injoignable » (`argos-ui/tests/session.test.mjs:183`) : en contexte sécurisé, le message reste celui du fournisseur et le message d'adresse non sécurisée est absent (INV-2) — couvre ACC-16-S2 — vérification : `npm --prefix argos-ui test` vert
- [x] 2.4 Vérifier que le message est lisible dans l'écran de connexion des quatre mises en page (texte complet, contraste, 320 px), sans changement de couche — couvre ACC-16-S1 — vérification : `npm --prefix argos-ui test` (tests de mises en page et de contrastes) vert ; capture ou relecture consignée [relecture : l'écran de connexion (`ConnexionView.vue`) est une vue hors des quatre mises en page ; le message s'affiche dans l'alerte `status status-down` existante d'une `.card` à `overflow-wrap: anywhere`, sans nouveau style ; `tests/vues/connexion.spec.ts` vérifie le texte complet dans l'alerte]
- [x] 2.5 Documentation du groupe : fiche `/docs/specifications/comptes-acces.md` (ACC-16 marquée [PROPOSITION — `exiger-https-portail-distant`], règle et matrice ; DF-ACC-2 complété si l'écran d'erreur de connexion y figure, avec l'inventaire `/docs/architecture/diagrams/README.md`) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 3. Guide de déploiement en HTTPS

- [x] 3.1 Réécrire `/docs/deploiement/synology-et-pc.md`, « Se connecter depuis un autre poste » (`:169-179`) : adresses publiques `https://` pour Argos et pour l'émetteur, servies par le proxy inversé ; l'accès HTTP n'est décrit que depuis l'hôte ; phrase qui explique le message d'adresse non sécurisée (ACC-16) — couvre AUD-QUA-38, ACC-11-S2 — vérification : plus aucune adresse `http://<adresse>:8080` ni `:8180` donnée pour un autre poste (`grep -n "http://192.168" docs/deploiement/synology-et-pc.md` vide) ; `node scripts/verifier-configuration.mjs` et `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 Compléter « HTTPS derrière le reverse proxy » (`:195-199`) et le tableau « 3. Accéder à Argos » (`:229-233`) avec la règle de proxy de Keycloak sous un nom distinct (Q-1 tranchée, design.md D3 : source `https://auth.votre-domaine` sur le port 443, destination `http://localhost:8180`, en-têtes `X-Forwarded-*` (lus par Keycloak, tâche 3.5), Keycloak lié à `127.0.0.1`, `ARGOS_KEYCLOAK_PUBLIC_URL` et `ARGOS_OIDC_ISSUER_PUBLIC` sur ce nom) et, pour l'accès par VPN, un certificat Let's Encrypt d'un nom public pointant vers l'adresse privée, obtenu par défi DNS, sans certificat à installer sur les postes (Q-2 tranchée) ; la ligne « Depuis le réseau local » et la ligne VPN renvoient à l'adresse HTTPS — couvre AUD-QUA-38, ACC-11-S2 — vérification : relecture contre `compose.yaml:147`, `:162` ; le guide nomme la règle `auth.<domaine>` vers `http://localhost:8180` et le défi DNS de Let's Encrypt, et ne propose ni port distinct ni certificat auto-signé importé (`grep -n -i "auto-sign" docs/deploiement/synology-et-pc.md` vide) ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.3 Mettre à jour `/docs/deploiement/recette-poste.md` R-7 et R-8 : second poste par l'adresse HTTPS du guide ; ajouter le contrôle « page HTTP depuis un second poste : message d'adresse non sécurisée » — couvre ACC-11-S2, ACC-16-S1 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.4 arc42 §7.3 « Adresses de l'instance » (`/docs/architecture/arc42/07-vue-deploiement.md`) et §8.1 ou §8.3 (`/docs/architecture/arc42/08-concepts-transverses.md`) : HTTPS obligatoire hors de l'hôte, proxy inversé pour Argos et Keycloak (décision du porteur du 2026-12-05, candidate ADR D1 signalée) — couvre AUD-QUA-38 — vérification : `node scripts/verifier-docs.mjs` sans erreur

- [x] 3.5 Ajouter `KC_PROXY_HEADERS: xforwarded` au service `keycloak` de `compose.yaml` après avoir vérifié que Keycloak n'écoute que sur `127.0.0.1` par défaut (`ARGOS_KEYCLOAK_BIND`) ; guide et arc42 §7.3 le disent (design.md Q-3, décision du porteur du 2026-12-05) — couvre AUD-QUA-38, ACC-13 — vérification : `docker compose config` montre `KC_PROXY_HEADERS: xforwarded` et la publication `127.0.0.1:8180`, sans démarrer la pile ; `node scripts/verifier-configuration.mjs`, `node --test scripts/verifier-configuration.test.mjs scripts/verifier-royaume.test.mjs` verts
- [x] 3.6 Retirer du guide, de `compose.yaml` et de D-11 toute ouverture directe d'Argos ou de Keycloak au réseau (pare-feu limité au port 443 du proxy, `ARGOS_BIND=0.0.0.0` réservé au contrôle HTTP de R-7), ajouter la note de mise à niveau (liaisons remises à `127.0.0.1` avant la mise à jour), la règle du proxy qui écrase `X-Forwarded-For`, et la frontière B12 « bord → Keycloak » avec son risque résiduel dans D-12 — couvre AUD-QUA-38, ACC-13 — vérification : `node scripts/verifier-docs.mjs` sans erreur ; diagramme D-12 validé ; `docker compose config` [`proxy-trusted-addresses` non activée, design.md Q-4 (décision du porteur du 2026-12-05) ; `.env.example` vérifié par le porteur, sans contrôle automatique]

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate exiger-https-portail-distant --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 4.2 Jouer la recette R-7 depuis un second poste du réseau (puis par le VPN si disponible), en suivant le seul guide : connexion au portail en HTTPS aboutie, vue « Ma veille » affichée ; puis ouverture de l'adresse HTTP depuis ce poste : message d'adresse non sécurisée, aucune requête vers Keycloak (onglet réseau) — couvre ACC-11-S2, ACC-16-S1, AUD-QUA-38 — vérification : constat daté (poste, navigateur, adresses) consigné dans R-7 et sous « Preuves »

## Preuves

- **4.1 (2026-12-07)** : `openspec validate exiger-https-portail-distant --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur.
- **4.2 (reportée)** : la recette R-7 depuis un second poste n'est pas faisable pour l'instant (réponse du porteur du projet, 2026-12-07 : pas de second poste ni de proxy HTTPS disponibles). La tâche reste ouverte, ACC-11-S2 sans preuve de recette ; le test ACC-16-S1 (`argos-ui/tests/session.test.mjs`) couvre le message d'adresse non sécurisée.

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ACC-16 | ACC-16-S1 | design.md D2, DC-1, INV-1 | 2.1, 2.2, 2.4, 4.2 | `argos-ui/tests/session.test.mjs` (source sans `subtle`), `argos-ui/tests/vues/connexion.spec.ts` ; recette R-7 (page HTTP) | tests existants ; recette non réalisée |
| ACC-16 | ACC-16-S2 | design.md D2, DC-1, INV-2 | 2.3 | `argos-ui/tests/session.test.mjs` (« ACC-16-S2 : fournisseur injoignable en contexte sécurisé ») | existante |
| ACC-11 | ACC-11-S1 | inchangé | — | `argos-ui/tests/session.test.mjs` ; recette R-7 (hôte, 2026-11-25) | existante |
| ACC-11 | ACC-11-S2 | design.md D1, D3, DC-1 | 1.1, 3.1, 3.2, 3.3, 4.2 | recette R-7 depuis un second poste en HTTPS | preuve manquante (jamais jouée) |
| ACC-11 | ACC-11-S3 | inchangé | — | `argos-ui/tests/bundle.test.mjs` | existante |
| ACC-11 | ACC-11-S4 | inchangé | — | `RoyaumeLivreTest` | existante |

## Workflow follow-up

- Basculer dans la fiche `comptes-acces` les statuts [PROPOSITION] de ce changement selon les preuves obtenues ; mettre à jour le statut d'AUD-QUA-38 dans le prochain état d'audit.
- Proposer au porteur l'ADR candidat D1 (HTTPS obligatoire hors de l'hôte), au statut Proposé.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive exiger-https-portail-distant`).
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/exiger-https-portail-distant/ par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
