# argos-desktop

Client desktop Electron d'ARGOS ([ADR-0022](../docs/architecture/adr/0022-client-desktop-electron.md)) : il emballe l'IHM `argos-ui` et y ajoute les notifications système des alertes, l'icône et le compteur de la zone de notification, les réglages du poste et la connexion OIDC par le navigateur du système. Il n'embarque ni base ni logique métier : c'est un client de l'API d'un serveur ARGOS.

## Commandes

| Commande | Rôle |
|---|---|
| `npm ci` | dépendances (le binaire d'Electron est téléchargé par le script d'installation du paquet `electron`) |
| `npm run check` | syntaxe, vérification des types JSDoc par `tsc`, tests (`node --test`, sans Electron) |
| `npm start` | construit l'IHM puis lance le client |
| `npm run dev` | lance le client sur le serveur de développement de l'IHM, qui doit déjà tourner (`npm --prefix ../argos-ui run dev`) : le client charge `http://localhost:5173`, ou l'adresse de `ARGOS_UI_DEV_URL` |
| `npm run dist` | construit l'IHM, l'avis des licences npm, puis l'installeur dans `release/` |

## Adresse du serveur et émetteur

Le client lit l'adresse du serveur et l'émetteur OIDC à l'exécution, puis les transmet à l'IHM ; l'IHM du desktop n'utilise aucune adresse fixée à son build ([ADR-0047](../docs/architecture/adr/0047-adresses-du-client-desktop-resolues-a-l-execution.md)). Pour chacune, la première source renseignée l'emporte :

1. variable du poste : `ARGOS_API_URL`, `ARGOS_OIDC_URL` ;
2. emballage : `npm run dist -- '-c.extraMetadata.argos.apiUrl=<adresse>' '-c.extraMetadata.argos.oidcUrl=<émetteur>'` ;
3. réglage conservé : les adresses d'un emballage, recopiées dans `reglages-poste.json` (dossier des données de l'application) au premier démarrage, gardées après l'installation d'une version publiée ;
4. défaut du poste de développement : `http://localhost:8080`, `http://localhost:8180/realms/argos`.

Une seule instance du client tourne à la fois : un second lancement quitte et remet au premier plan la fenêtre de la première.

Le journal du client indique au démarrage l'adresse retenue et sa source. Détails et exemple d'emballage : [guide de déploiement](../docs/deploiement/synology-et-pc.md#client-desktop).

## Liens ouverts dans le navigateur du système

Le client n'ouvre dans le navigateur du système qu'une adresse `https`, ou `http` sans identifiants d'hôte exactement `localhost`, `127.0.0.1` ou `[::1]` (NOT-10). Un lien `http` distant de la page, une adresse `file:`, `mailto:` ou `javascript:` n'ouvre rien : le refus est écrit au journal du processus principal (schéma et hôte seulement) et signalé par une boîte de message, une seule à la fois (« Lien non ouvert : seules les adresses https sont autorisées. », avec la précision sur le bouclage).

La page d'autorisation de la connexion suit la même règle : un émetteur `http` hors bouclage (par exemple `http://nas:8180/realms/argos` sur le réseau local) n'ouvre pas la page et un message nomme l'adresse refusée. Publier l'émetteur en HTTPS ([guide de déploiement](../docs/deploiement/synology-et-pc.md#https-derrière-le-reverse-proxy)) ; le poste de développement, où l'émetteur est `http://localhost:8180/realms/argos`, n'est pas concerné.

## Binaire publié et permissions

La page n'obtient que la permission `notifications`, aussi bien quand elle la demande que quand elle en vérifie l'état (NOT-11). Le client publié ignore `ELECTRON_RUN_AS_NODE`, `NODE_OPTIONS`, `NODE_EXTRA_CA_CERTS` et `--inspect` : il ne sert pas d'interpréteur Node.js, n'accepte aucune option d'exécution Node.js injectée par l'environnement et n'ouvre aucun inspecteur (fusibles Electron `RunAsNode`, `EnableNodeOptionsEnvironmentVariable` et `EnableNodeCliInspectArguments` désactivés). Le client n'appelle aucun service par la pile TLS de Node.js : aucun poste ne dépendait de `NODE_EXTRA_CA_CERTS`. Les développeurs lancent `npm run dev` ou `npm start`, binaire d'Electron non empaqueté, qui n'est pas concerné. Après `npm run dist`, `node scripts/verifier-fusibles.mjs release/win-unpacked/ARGOS.exe` (ou `release/linux-unpacked/argos-desktop`) lit les fusibles du binaire construit.

## Nouvelles versions

Les versions sont publiées sur les releases GitHub du dépôt (étiquettes `desktop-v<version>`). Au démarrage, sous Windows et Linux, le client cherche une version plus récente : il ne la télécharge ni ne l'installe, il l'annonce par une notification qui ouvre la page de sa release ([ADR-0048](../docs/architecture/adr/0048-annonce-des-versions-du-client-desktop.md)). `ARGOS_MISE_A_JOUR=off` coupe la recherche.

**Restriction d'usage** : les installeurs ne sont pas signés. Windows SmartScreen avertit à l'installation. Avant de passer outre, vérifier l'origine du fichier téléchargé :

```powershell
gh attestation verify ARGOS-Setup-<version>.exe --repo FTurleque/argos-tech-platform
```

puis son empreinte dans le fichier `SHA256SUMS-*.txt` de la release.
