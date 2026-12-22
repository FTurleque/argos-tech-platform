---
id: ADR-0047
title: "Résoudre à l'exécution l'adresse du serveur et l'émetteur du client desktop"
domain: architecture
rules: false
---

# ADR-0047 — Résoudre à l'exécution l'adresse du serveur et l'émetteur du client desktop

> **Archivé le 2026-12-19** (consolidation du registre, changement `consolider-registre-adr`). Remplacé par [ARCH-0061](../../../architecture/adr/ARCH-0061-client-desktop-electron.md). Ce document est conservé pour l'historique ; Archgate ne le lit plus.

- **Statut** : Remplacé par ARCH-0061
- **Date** : 2026-11-29 (proposition et acceptation)
- **Décideurs** : porteur du projet (forme de la décision tranchée le 2026-11-29, Q-2 de `securiser-publication-desktop` ; acceptation du 2026-11-29)
- **Remplace** : ADR-0022, décision 3, en partie (adresse du serveur fixée au build de l'IHM, pour l'IHM embarquée par le client desktop)
- **Remplacé par** : [ARCH-0061](../../../architecture/adr/ARCH-0061-client-desktop-electron.md)

## Contexte

ADR-0022 (décision 3) fixe l'adresse du serveur au build de l'IHM (`VITE_ARGOS_API_URL`). Le client desktop résout de
son côté l'adresse du serveur et l'émetteur OIDC (variable du poste, puis champ `argos` du `package.json` emballé, puis
défaut) pour sa politique de sécurité du contenu. L'installeur publié par la CI est construit sans adresse : son IHM
appelle `http://localhost:8080`, et la mise à jour remplace tout client emballé pour un serveur distant par ce client
qui ne se connecte plus (constat AUD-DEP-29 de l'audit du 2026-11-28). Un installeur générique ne peut pas porter
l'adresse d'un serveur : chaque utilisateur héberge le sien (ADR-0025, ADR-0026).

Contraintes : le preload est sandboxé et ne charge que le module `electron` (ADR-0022, décision 4) ; l'IHM lit l'adresse
du serveur au chargement de son client de l'API, de façon synchrone ; l'émetteur lu par l'IHM dans la réponse publique
du serveur (ADR-0038) doit coïncider avec celui que le client desktop autorise.

## Critères de décision

1. Un installeur publié ne contient aucune adresse de serveur figée.
2. L'adresse utilisée par l'IHM et celle autorisée par la politique de sécurité du contenu sont la même valeur.
3. Un poste garde son serveur après l'installation d'une version publiée sans adresse.
4. Le pont reste limité à des valeurs simples, en lecture.

## Options considérées

### Option A — Adresses transmises par le pont, résolues par le processus principal

- avantages : une seule résolution, déjà utilisée par la politique de sécurité du contenu ; IHM indépendante du serveur
  visé ; valeur disponible de façon synchrone par les arguments de la page (`additionalArguments`), lus par le preload ;
- inconvénients : le pont s'élargit de deux chaînes en lecture.

### Option B — Appel IPC asynchrone

- avantages : aucun argument de lancement ;
- inconvénients : oblige à rendre asynchrone l'initialisation du client de l'API et de la session.

### Option C — Une IHM construite par emballage (situation constatée)

- avantages : aucun changement du client ;
- inconvénients : un installeur publié vise `localhost` ; cause du constat AUD-DEP-29.

### Option D — Mise à jour désactivée pour les emballages personnalisés

- avantages : rien à changer dans l'IHM ;
- inconvénients : prive ces postes des nouvelles versions.

## Décision

Option A.

1. Le processus principal du client desktop résout l'adresse du serveur et l'émetteur OIDC, pour chacun : variable du
   poste (`ARGOS_API_URL`, `ARGOS_OIDC_URL`), puis champ `argos` du `package.json` emballé, puis réglage conservé dans
   `reglages-poste.json`, puis défaut du poste de développement. Une valeur qui n'est pas une URL `http(s)` est ignorée
   et journalisée ; l'adresse retenue et sa source sont journalisées au démarrage (`argos-desktop/src/reglages-emballes.js`).
2. Les adresses d'un emballage sont recopiées dans `reglages-poste.json` au premier démarrage, pour survivre à une
   version publiée sans adresse. L'IHM ne peut pas les modifier.
3. Les deux adresses sont transmises à la page par ses arguments de lancement et exposées par le preload sous
   `window.argosDesktop.serveur` (`apiUrl`, `oidcUrl`), objet gelé de deux chaînes. La politique de sécurité du contenu
   est construite avec les mêmes valeurs.
4. Dans le desktop, le client de l'API de l'IHM préfère l'adresse du pont à `VITE_ARGOS_API_URL`. Hors du desktop, la
   règle d'ADR-0022 (décision 3) reste celle de l'IHM ; l'adresse du serveur local de développement n'existe que dans un
   build de développement, et un build de production sans variable vise l'origine de la page.
5. La publication construit l'IHM sans adresse et vérifie qu'aucune adresse de serveur local n'y est figée
   (`scripts/verifier-adresses-figees.mjs`).

## Conséquences positives

- un même installeur sert tous les serveurs ; l'emballage reste la façon de configurer un parc ;
- un poste emballé garde son serveur après une mise à jour ;
- l'IHM et la politique de sécurité du contenu ne peuvent plus diverger.

## Conséquences négatives

- un installeur publié installé sans variable ni emballage vise le serveur local de développement ; aucun écran de
  saisie de l'adresse n'existe encore ;
- le pont expose deux valeurs de plus.

## Conséquences neutres / compromis

- ADR-0022 est marqué partiellement remplacé ; son texte n'est pas réécrit (arc42 §9.2).

## Méthode de validation

- tests du client desktop : `argos-desktop/test/reglages-emballes.test.js`, `preferences.test.js`, `preload.test.js`,
  `fenetre.test.js`, `main.test.js` (NOT-07-S1 à S3) ;
- tests de l'IHM : `argos-ui/tests/adresse-serveur.test.mjs`, `argos-ui/tests/bundle.test.mjs` (NOT-07-S4) ;
- étape « Aucune adresse locale figée » du job `construction` de `.github/workflows/publication-desktop.yml` ;
- recette sur un poste emballé pour une autre adresse, mis à jour depuis une release publiée.

## Traçabilité

- **Exigences** : NOT-07 (`/openspec/specs/notifications-poste/spec.md`) ;
  constats AUD-DEP-29 et AUD-DOC-04 de l'audit du 2026-11-28
- **Scénarios qualité** : —
- **Diagrammes** : DC-1 de `/openspec/changes/archive/2026-12-10-securiser-publication-desktop/design.md`
- **Tickets/PR** : sprint 2 de l'audit du 2026-11-28
- **Fichiers source** : `argos-desktop/src/reglages-emballes.js`, `argos-desktop/src/preferences.js`,
  `argos-desktop/src/fenetre.js`, `argos-desktop/src/preload.js`, `argos-desktop/src/main.js`,
  `argos-ui/src/api/adresse-serveur.ts`, `argos-ui/src/api/client.ts`, `scripts/verifier-adresses-figees.mjs`

## Notes

Toute décision remplacée doit rester versionnée et pointer vers son successeur.
