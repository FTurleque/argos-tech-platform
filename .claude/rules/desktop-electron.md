---
paths:
  - "argos-desktop/**"
  - ".github/workflows/publication-desktop.yml"
---

# Client desktop Electron (argos-desktop)

S'applique au client Electron qui embarque l'IHM (`argos-ui/dist`) et à sa publication. Références : ARCH-0061 (client Electron), SEC-0057 (connexion par bouclage), ARCH-0061 (GitHub Releases), ARCH-0061 (adresses à l'exécution), ARCH-0061 (annonce de version), [arc42 §5.1](../../docs/architecture/arc42/05-vue-blocs.md), §8.16. Relecture : agent `relecteur-ihm-desktop`.

## Rôle

- Aucune logique métier, ni base ni serveur embarqué : le desktop affiche l'IHM, notifie et tient les réglages du poste. Le processus principal n'appelle pas l'API (`src/poste.js`).
- Une seule instance ; fermer la fenêtre la masque dans la zone de notification ; quitter arrête tout.
- Modules : `main.js` (cycle de vie, protocole `app://argos`), `fenetre.js` (fenêtre, navigation), `ui-protocol.js` (fichiers et CSP), `canaux.js` (IPC), `preload.js` (pont `window.argosDesktop`), `connexion.js` (OIDC), `reglages-emballes.js` et `preferences.js` (adresses et réglages), `notifications.js`, `poste.js`, `mise-a-jour.js`.

## Frontière de sécurité

- `contextIsolation: true`, `sandbox: true`, `nodeIntegration: false`, `webSecurity` jamais désactivé (`test/fenetre.test.js`, hook).
- Le préchargement n'expose que des fonctions précises, jamais `ipcRenderer` ni un objet Electron (`test/preload.test.js`).
- Canaux IPC déclarés dans `src/canaux.js`. Le préchargement sandboxé ne peut pas l'importer : il recopie les noms en littéraux, dont `test/preload.test.js` vérifie l'égalité. Un canal ajouté se déclare aux deux endroits, dans `test/canaux.test.js` et dans le type `ArgosDesktopBridge` de `argos-ui/src/env.d.ts`.
- Le processus principal traite tout argument reçu par IPC comme non fiable : émetteur égal à la fenêtre principale, type vérifié, longueur bornée, réglages filtrés par `preferences.fusionner`.
- CSP posée par `ui-protocol.js` : seuls le serveur et l'émetteur résolus à l'exécution sont ajoutés, et la même valeur sert aux appels et à la CSP ; `object-src`, `base-uri` et `frame-ancestors` à `'none'`.
- Navigation (`will-navigate`), redirection serveur (`will-redirect`) et nouvelles fenêtres bloquées hors de l'IHM, par la même règle (`navigationAutorisee`, `src/fenetre.js`).
- Seule la permission « notifications » est accordée, en demande (`setPermissionRequestHandler`) comme en vérification (`setPermissionCheckHandler`) : `gestionnairePermissions` et `verificationPermission` (`src/fenetre.js`) répondent par la même règle `permissionAccordee`, sans lire le contenu web, qui peut être nul (NOT-11, `test/fenetre.test.js`, `test/main.test.js`).
- `shell.openExternal` ne reçoit que :
  - une adresse `https`, ou `http` sans identifiants dont l'hôte est exactement `localhost`, `127.0.0.1` ou `[::1]` : `adresseExterneAutorisee` (`src/fenetre.js`) est l'unique décideur, appliqué par `ouvrirSiAutorisee` (`src/main.js`), seul appelant de `shell.openExternal` (NOT-10) ;
  - un lien ouvert par la page (navigation ou nouvelle fenêtre), s'il passe ce filtre ;
  - l'adresse d'autorisation OIDC reconstruite depuis l'émetteur configuré, PKCE S256, `state` et redirection locale contrôlés (`urlAutorisationSure`, `src/connexion.js`), s'il passe ce filtre : un émetteur `http` hors bouclage n'ouvre pas la page d'autorisation ;
  - l'adresse `https` de la release annoncée (`adresseRelease`, `src/mise-a-jour.js`).
- Chaque adresse refusée n'ouvre rien, s'écrit au journal du processus principal (schéma et hôte seulement) et s'affiche à l'utilisateur dans une boîte de message (`dialog.showMessageBox`) sans fenêtre parente, donc ni modale ni liée à une fenêtre masquée, une seule à la fois (les refus suivants ne s'écrivent qu'au journal), sans canal IPC.
- Connexion (SEC-0057) : écoute sur `127.0.0.1`, port éphémère, ouverte 5 minutes au plus, `state` comparé ; jetons jamais dans un journal.

## Adresses et mise à jour

- Adresses du serveur et de l'émetteur résolues à l'exécution (ARCH-0061) : variable `ARGOS_API_URL` / `ARGOS_OIDC_URL`, puis champ `argos` emballé, puis réglage conservé, puis défaut local. Une adresse invalide est ignorée et journalisée ; l'IHM ne modifie pas les adresses. Aucune adresse figée dans le paquet publié (`scripts/verifier-adresses-figees.mjs`).
- Mise à jour : annonce seulement, sans téléchargement ni installation (ARCH-0061) ; `ARGOS_MISE_A_JOUR=off` la coupe ; aucun lien lu dans le flux n'est ouvert.
- Une notification du poste ne reprend ni titre de signal ni nom de projet (`notifications.js`, NOT-05).

## Code

- JavaScript CommonJS annoté en JSDoc, `tsc --checkJs` strict sur `src/` et `scripts/`, sans `// @ts-ignore` ni `@ts-nocheck`.
- Pas de `return null` dans une fonction interne (choix du porteur) : rendre une collection vide, un objet explicite ou `undefined`. Le contrat IPC vers l'IHM garde `null`, converti au point d'envoi. Code existant encore écrit autrement : `bornerNotification` (`canaux.js`), `preparer` et `autoriser` (`connexion.js`) ; le corriger quand on le touche.
- Aucun identifiant d'une ou deux lettres (`scripts/verifier-nommage.mjs`).
- Tests `node --test` : `electron` est remplacé par `test/electron-factice.js` (préchargement, canaux) ou `test/electron-principal-factice.js` (`main.js`) ; aucun binaire Electron lancé.

## Publication

- Empaquetage electron-builder (bloc `build` de `package.json`) : NSIS pour Windows, AppImage pour Linux, IHM copiée sous `ui`, avis de licences sous `licences` (`npm run licences`).
- Workflow `publication-desktop.yml`, déclenché par une étiquette `desktop-v<version>` égale à la version de `package.json` et à un commit de `main` : vérifications, construction sans `VITE_ARGOS_API_URL`, empreintes SHA-256, attestation de provenance, publication approuvée par l'environnement `publication-desktop`. Aucun secret de signature.
- Fusibles Electron : `build.electronFuses` désactive `runAsNode`, `enableNodeOptionsEnvironmentVariable` et `enableNodeCliInspectArguments` (`test/empaquetage.test.js`) ; `scripts/verifier-fusibles.mjs <binaire>` les lit dans le binaire construit (`release/win-unpacked/ARGOS.exe`, `release/linux-unpacked/argos-desktop`) et échoue si l'un est actif ou illisible : le job `construction` le lance avant les empreintes (NOT-11). Un code du processus principal qui lancerait `child_process.fork` passe par `utilityProcess`.
- Une rupture du contrat REST casse les postes installés : la signaler au porteur avant de livrer.
- Sorties non versionnées : `release/`, `licences-tierces/`.

## Vérifier

- `npm --prefix argos-desktop run check` (syntaxe, `tsc`, tests).
- Si l'IHM ou le pont change : `npm --prefix argos-ui test`.
