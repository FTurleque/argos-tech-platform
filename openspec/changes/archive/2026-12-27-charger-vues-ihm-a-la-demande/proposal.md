# Proposition : charger les vues de l'IHM à la demande

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Avant ce changement (HEAD `c37b73dc`, 2026-12-15), le portail web et le client desktop chargent au premier affichage le code de toutes les vues de l'IHM, y compris celles qu'un utilisateur n'ouvre que rarement (exploitation, espaces et veille réglementaire, recherche, aide, réglages) [EXISTANT — `/docs/project/audits/2026-12-14/findings.md`, constat AUD-PER-46, sprint 2].

- Le routeur importe statiquement ses 22 vues (`argos-ui/src/router.ts:3-24`) et ne contient aucune importation dynamique ; la construction Vite ne fixe ni découpage ni seuil de taille (`argos-ui/vite.config.ts:13-16`) [EXISTANT].
- La construction de l'IHM au HEAD `c37b73dc` (Vite 8.4.4, Node 24.18.0, sortie dans le scratchpad de la session) produit un seul script et une seule feuille de style : `index-*.js` de 455 098 octets (138 179 compressé par gzip au niveau 9 ; Vite affiche 455,09 kB et 140,10 kB gzip) et `index-*.css` de 77 160 octets (11 429 compressé) ; `dist/assets` totalise 2 724 012 octets en 65 fichiers (1 script, 1 feuille de style, 17 images WebP, 46 fichiers de police) [EXISTANT — mesure du 2026-12-15].
- Aucun contrôle de l'intégration continue ne borne la taille du paquet initial : une croissance passe inaperçue [EXISTANT — job `ihm` de `.github/workflows/integration-continue.yml:73-97`].

Le sprint 2 de l'audit range ce constat parmi les bornes de charge, sans prérequis ; son critère de sortie exige que les vues se chargent à la demande [EXISTANT — `/docs/project/audits/2026-12-14/sprints.md`, « Sprint 2 »].

## What Changes — Changements

- Charger à la demande, par `component: () => import(...)`, les vues rares du routeur : exploitation (« Intégrité des impacts », « Sources officielles »), espaces (liste, espace avec sa veille réglementaire, radar), recherche, aide (« ARGOS en bref », guide) et réglages (affichage, poste) ; les vues du premier affichage et de l'usage quotidien restent dans le paquet initial (design.md D1) [PROPOSITION — action d'AUD-PER-46].
- Mesurer `npm --prefix argos-ui run build` avant et après le découpage : taille de `dist/assets`, paquet initial brut et compressé [DÉCISION — porteur du projet, 2026-12-15 ; mesure « avant » ci-dessus].
- Contrôler en intégration continue un budget de taille du paquet initial égal à la taille mesurée après découpage plus 10 % ; ce budget n'est relevé que sur décision du porteur [DÉCISION — porteur du projet, 2026-12-15]. Le contrôle est un script Node de `scripts/`, testé par son voisin `.test.mjs`, exécuté par le job `ihm` après `npm run build` (design.md D2) [PROPOSITION].
- Garantir que le client desktop, qui embarque la même IHM, sert les morceaux chargés à la demande par son protocole `app://argos/` ; aucun changement de code n'y est attendu, la preuve est un parcours E2E desktop qui ouvre une vue différée (design.md D3) [PROPOSITION].
- Quand le code d'une vue différée ne se charge pas (portail resté ouvert pendant une mise à jour du serveur, réseau coupé), la vue affiche « Cette page n'a pas pu se charger : ARGOS a peut-être été mis à jour. Après rechargement, vous devrez vous reconnecter. » avec un bouton « Recharger » ; aucun rechargement automatique, qui perdrait la session tenue en mémoire (SEC-0057) [DÉCISION — porteur du projet, 2026-12-15, Q-1 ; 2026-12-16 pour la reconnexion]. Le guide utilisateur décrit ce message dans une rubrique (design.md « Gestion des erreurs et reprise ») [DÉCISION — porteur du projet, 2026-12-16].
- Aucun comportement spécifié ne change ; **BREAKING** : aucun. Aucune migration Flyway, aucun contrat REST ni IPC modifié.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — optimisation du chargement de l'IHM sans changement de comportement spécifié (`skip_specs: true` dans `.openspec.yaml`). Les adresses, la garde des vues et leurs exigences (ACC-07, RCH-01 à RCH-04, celles des autres écrans différés) restent celles des specs principales.

## Périmètre

### Inclus

- `argos-ui/src/router.ts` : déclaration différée des vues rares, type des entrées des tables de vues.
- `argos-ui/tests/support/routes.mjs` et les tests qui lisent le routeur ; un test du choix des vues différées.
- Un script de contrôle du budget sous `scripts/`, son test, son étape dans le job `ihm` de `.github/workflows/integration-continue.yml` et son entrée dans `CONTROLES` de `.claude/scripts/verifier-changements.mjs`.
- La preuve de service des morceaux par le client desktop (`argos-desktop/src/ui-protocol.js`, `e2e/desktop/recherche.spec.ts`).
- `/docs/architecture/arc42/08-concepts-transverses.md` (§8.10, §8.11) et la liste des vérifications locales de `README.md`.

### Exclu

- Le chargement différé des composants internes aux vues (les quatre mises en page de « Ma veille », `RechercheEntites.vue`, `SuiviMarche.vue`) : la décision porte sur les vues du routeur ; le même mécanisme (`defineAsyncComponent`) pourra les traiter si la mesure le justifie.
- Les polices et images : déjà des fichiers séparés, chargés par le navigateur à leur premier usage (`@font-face`, URL des images du guide, `argos-ui/src/views/GuideView.vue:14`).
- Un découpage manuel des dépendances (`manualChunks`) : le découpage automatique de Vite suffit (design.md D1).
- Le découpage de `argos-ui/src/views/RechercheView.vue` par responsabilité : changement `decouper-fichiers-et-attente-e2e` (AUD-QUA-44).
- Le durcissement des permissions du client desktop (AUD-SEC-45) : changement `durcir-permissions-desktop`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur du portail web | télécharge un paquet initial plus léger ; télécharge le code d'une vue rare à sa première ouverture | [PROPOSITION] |
| Utilisateur du client desktop | ouvre les vues différées comme les autres, servies localement par le protocole `app://argos/` | [PROPOSITION] |
| Développeur, agent de codage | déclare les vues différées, tient le budget, mesure avant et après | [PROPOSITION] |
| Porteur du projet | fixe la règle du budget (mesure après découpage plus 10 %) et seul peut le relever ; fixe le traitement de l'échec de chargement d'une vue différée (Q-1) | [DÉCISION — porteur du projet, 2026-12-15] |

## Sources et preuves

Les lignes citées sont celles du HEAD `c37b73dc` (2026-12-15), avant le découpage ; design.md cite le code livré.

| Élément | Statut | Source |
|---|---|---|
| 22 importations statiques de vues, aucune importation dynamique | [EXISTANT] | `argos-ui/src/router.ts:3-24`, tables `VUES_PUBLIQUES` et `VUES_PROTEGEES` (`:37-64`) |
| Construction sans découpage ni seuil | [EXISTANT] | `argos-ui/vite.config.ts:13-16` (`target: 'es2022'`, `sourcemap: false`) |
| Paquet initial avant découpage : 455 098 octets de script et 77 160 de style | [EXISTANT] | mesure du 2026-12-15, HEAD `c37b73dc`, `vite build` vers le scratchpad (proposal.md « Why ») |
| Le même build sert le portail et le desktop | [EXIGENCE] | ARCH-0061 (Accepté) ; `argos-ui/vite.config.ts:4-8` (`base: './'`) |
| Le desktop embarque tout `argos-ui/dist` | [EXISTANT] | `argos-desktop/package.json:35-39` (`extraResources`, `../argos-ui/dist` vers `ui`) |
| Le protocole `app://argos/` sert tout fichier de ce dossier, script compris | [EXISTANT] | `argos-desktop/src/ui-protocol.js:44-63` (`resolveUiFile`), `:66-77` (`.js` en `text/javascript`), `argos-desktop/src/main.js:85-98` (`protocol.handle`) ; `argos-desktop/test/ui-protocol.test.js:14` |
| Schéma `app` standard et sécurisé, `script-src 'self'` | [EXISTANT] | `argos-desktop/src/main.js:349-351` ; `argos-desktop/src/ui-protocol.js:24-34` |
| Ressources statiques `/assets/*` publiques sur le serveur | [EXISTANT] | `argos-server/src/main/resources/application.properties:624` ; `CheminsPublicsTest` (ACC-12) |
| Les tests lisent les tables du routeur dans son source, entrée `[Vue, { … }]` | [EXISTANT] | `argos-ui/tests/support/routes.mjs` (expression `\[(\w+), \{ ([^}]*) \}\]`) ; `argos-ui/tests/recherche.test.mjs:186-192` |
| Un parcours desktop ouvre la recherche dans Electron | [EXISTANT] | `e2e/desktop/recherche.spec.ts` (RCH-02-S1, RCH-04-S1) |
| Les notifications du poste ouvrent une alerte | [EXISTANT] | `argos-ui/src/App.vue:41` (`router.push(… /alertes/${id})`) |
| Budget du paquet initial = mesure après découpage + 10 %, relevé seulement sur décision du porteur | [DÉCISION] | porteur du projet, 2026-12-15 |
| Échec de chargement d'une vue différée : message dans la vue et bouton « Recharger », sans rechargement automatique | [DÉCISION] | porteur du projet, 2026-12-15 (Q-1) |
| Session de l'IHM en mémoire seulement | [EXIGENCE] | SEC-0057 (Accepté) ; arc42 §8.1 |

## Écarts constatés

- **Preuves revérifiées au HEAD `c37b73dc`** : le constat ne mesurait pas la taille du paquet (« build non lancé ») ; la mesure ci-dessus la fournit. Le compte de 22 importations statiques tient.
- **Poids des vues** : une construction de mesure qui range chaque vue dans son propre morceau (scratchpad, non versionnée) attribue environ 37 kio bruts au dossier `views/espace/` (veille réglementaire comprise), 15 kio à la recherche, 8 kio au dossier `views/exploitation/` et 26 kio de texte au guide ; l'essentiel du paquet tient au moteur Vue, au routeur et aux contenus partagés. Le gain attendu est donc de l'ordre du quart du script initial ; seule la mesure après découpage fait foi [PROPOSITION].
- **Règle des contrôles** : la règle des scripts de contrôle range un contrôle nouveau dans le job `outils` ; ce job ne construit pas l'IHM, le contrôle du budget s'exécute donc dans le job `ihm`, après `npm run build`, et son test dans le job `outils` (design.md D2).

## Impact

- **Composants** (arc42 §5) : IHM `argos-ui` (routeur) ; client desktop `argos-desktop` sans modification attendue ; aucun composant du serveur.
- **Contrats d'interface** : aucun ; adresses de l'IHM inchangées.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : aucune donnée nouvelle n'est servie sans session : les morceaux sont du code de l'IHM, déjà public dans le paquet unique (`/assets/*`, ACC-12). La politique de contenu du desktop est inchangée.
- **Exploitation et observabilité** : un portail resté ouvert pendant une mise à jour du serveur peut demander un morceau qui n'existe plus ; la vue affiche alors un message et un bouton « Recharger » (Q-1).
- **Documentation durable à mettre à jour** : arc42 §8.10 (chargement à la demande et budget) et §8.11 (tableau de l'intégration continue, ligne IHM) ; `README.md`, « Vérifications locales ».
- **ADR** : ARCH-0061 (Accepté, client desktop) inchangé ; aucun nouvel ADR (décision locale d'optimisation et règle de budget décidée par le porteur).
- **Dépendances entre changements** : `decouper-fichiers-et-attente-e2e` découpe `RechercheView.vue` ; l'entrée du routeur garde le nom `RechercheView`, les deux changements s'appliquent dans un ordre libre. Le changement `durcir-permissions-desktop` (AUD-SEC-45) touche `argos-desktop/src/main.js` et `argos-desktop/src/fenetre.js` (permissions, fusibles Electron), pas `argos-desktop/src/ui-protocol.js` ; le parcours desktop de la tâche 3.1 se rejoue après la fusion du second des deux changements.

## Conception requise

allégée — déclaration différée de vues existantes et un contrôle de taille ; pas de modèle de données ni de contrat externe.

## Questions

| ID | Question | Réponse |
|---|---|---|
| Q-1 | Quand le code d'une vue différée ne se charge pas (portail ouvert pendant une mise à jour du serveur, réseau coupé), l'IHM doit-elle (a) afficher dans la page un message avec un bouton qui recharge l'application à l'adresse demandée, ou (b) recharger la page d'elle-même ? Le rechargement perd la session, tenue en mémoire (SEC-0057). | [DÉCISION — porteur du projet, 2026-12-15] (a) : la vue affiche « Cette page n'a pas pu se charger : ARGOS a peut-être été mis à jour. » avec un bouton « Recharger » ; aucun rechargement automatique, qui perdrait la session tenue en mémoire (SEC-0057) |
