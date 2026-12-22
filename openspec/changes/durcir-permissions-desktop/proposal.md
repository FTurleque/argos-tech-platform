# Proposition : durcir les permissions et les fusibles du client desktop

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Le client desktop ne répond qu'aux demandes de permission de la page : `session.defaultSession.setPermissionRequestHandler(gestionnairePermissions)` n'accorde que `notifications` [EXISTANT — `argos-desktop/src/main.js:421-422`, `argos-desktop/src/fenetre.js:13`, `:94-96`, `:237-245`]. Aucune réponse n'est donnée aux vérifications de permission (`setPermissionCheckHandler`), qu'Electron accorde par défaut, et l'empaquetage ne déclare aucun fusible Electron : le binaire publié respecte `ELECTRON_RUN_AS_NODE`, `NODE_OPTIONS` et les arguments `--inspect` [EXISTANT — bloc `build` d'`argos-desktop/package.json:24-73` sans `electronFuses` ; aucune occurrence de `setPermissionCheckHandler` dans `argos-desktop/src`].

Aucune faille n'est démontrée : la fenêtre est isolée (`contextIsolation`, `sandbox`, sans `nodeIntegration`), la navigation et les liens sont filtrés et seule l'IHM embarquée est chargée. Le constat ne vise que la défense en profondeur, si un contenu non maîtrisé était un jour chargé ou si l'installation locale était modifiée [EXISTANT — `/docs/project/audits/2026-12-14/findings.md`, AUD-SEC-45, sévérité Faible, sprint 2 de `/docs/project/audits/2026-12-14/sprints.md`].

ARCH-0061 retient une « surface d'attaque maîtrisée : aucune capacité native non nécessaire exposée à l'IHM » [EXIGENCE — ARCH-0061 (Accepté), critère 6 et Décision 4].

## What Changes — Changements

- Le client desktop répond aux vérifications de permission par la même règle que les demandes : `notifications` accordée, toute autre permission refusée, sans dépendre du contenu web appelant (absent pour certaines vérifications) [PROPOSITION — action d'AUD-SEC-45].
- L'empaquetage désactive trois fusibles Electron inutiles au client : `RunAsNode`, `EnableNodeOptionsEnvironmentVariable` et `EnableNodeCliInspectArguments`, déclarés par la propriété `electronFuses` du bloc `build` d'electron-builder [PROPOSITION — action d'AUD-SEC-45 ; documentation d'electron-builder, tutoriel « Adding Electron Fuses » et interface `FuseOptionsV1`, relevée le 2026-12-15 ; propriété présente dans `app-builder-lib` 26.18.1 du `package-lock.json`].
- La publication lit les fusibles du binaire construit et échoue, avant toute release, si l'un des trois reste actif [PROPOSITION].
- Une nouvelle version du client desktop est publiée une fois le changement fusionné, par la chaîne de publication existante [DÉCISION — porteur du projet, 2026-12-15].
- Aucun contrat IPC, REST ni MCP ne change ; aucun comportement visible de l'IHM ne change (les notifications passent par le pont du préchargement, `argos-ui/src/platform.ts:8-19`). **BREAKING** : aucun pour l'utilisateur ; le binaire installé ne peut plus servir d'interpréteur Node.js ni être débogué par `--inspect`.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — le comportement complète la capacité existante du client desktop.

### Modified Capabilities — Capacités modifiées

- `notifications-poste` : ajout de NOT-11 (vérifications de permission refusées sauf `notifications`, fusibles inutiles désactivés dans le binaire publié).

## Périmètre

### Inclus

- `argos-desktop/src/fenetre.js` (gestionnaire de vérification fondé sur `permissionAccordee`) et `argos-desktop/src/main.js` (branchement sur `session.defaultSession`), leurs tests et le double `argos-desktop/test/electron-principal-factice.js`.
- Bloc `build` d'`argos-desktop/package.json` (`electronFuses`), un test de cette configuration et un script de lecture des fusibles d'un binaire construit, appelé par `.github/workflows/publication-desktop.yml`.
- Publication d'une nouvelle version (`argos-desktop/package.json`, `package-lock.json`, étiquette `desktop-v<version>`).
- Fiche `/docs/specifications/notifications-poste.md`, `.claude/rules/desktop-electron.md`, `argos-desktop/README.md`, arc42 §5.1 (client desktop) et §8.11 (publication), guide de déploiement (versions publiées).

### Exclu

- Les autres fusibles (`EnableEmbeddedAsarIntegrityValidation`, `OnlyLoadAppFromAsar`, `EnableCookieEncryption`, `GrantFileProtocolExtraPrivileges`, `LoadBrowserProcessSpecificV8Snapshot`) : hors de l'action du constat ; pour `EnableEmbeddedAsarIntegrityValidation` et `OnlyLoadAppFromAsar` : [DÉCISION — porteur du projet, 2026-12-15, Q-2].
- Le filtrage des permissions par origine de la page : seule l'IHM embarquée est chargée et la navigation est déjà bornée par `navigationAutorisee` (`argos-desktop/src/fenetre.js`) ; la règle reste fondée sur le type de permission, comme le gestionnaire de demandes.
- macOS : aucune version n'est publiée pour ce système (ARCH-0061) ; la signature ad hoc qu'exigerait la modification des fusibles sous macOS n'est pas traitée.
- La signature de code des installeurs : décision inchangée (ARCH-0061).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur du client desktop | aucun changement visible ; installe la nouvelle version annoncée | [PROPOSITION] |
| Mainteneur (porteur du projet) | approuve la publication dans l'environnement `publication-desktop` | [EXIGENCE — NOT-09] |
| Porteur du projet | décide la publication d'une nouvelle version après fusion, son numéro (Q-1) et le périmètre des fusibles (Q-2) | [DÉCISION — porteur du projet, 2026-12-15] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Constat : ni gestionnaire de vérification, ni fusibles déclarés | [EXISTANT] | `/docs/project/audits/2026-12-14/findings.md`, AUD-SEC-45 |
| Seules les demandes de permission sont traitées ; `notifications` seule accordée | [EXISTANT] | `argos-desktop/src/main.js:421-422` ; `argos-desktop/src/fenetre.js:13`, `:94-96`, `:237-245` ; tests `argos-desktop/test/fenetre.test.js:96-107`, `argos-desktop/test/main.test.js:133-140` |
| Bloc `build` sans fusibles ; asar par défaut | [EXISTANT] | `argos-desktop/package.json:24-73` |
| electron-builder 26.18.1 accepte `electronFuses` (`runAsNode`, `enableNodeOptionsEnvironmentVariable`, `enableNodeCliInspectArguments`) | [EXISTANT] | `argos-desktop/package-lock.json` (`app-builder-lib` 26.18.1, `@electron/fuses` 1.8.0) ; documentation d'electron-builder, interface `FuseOptionsV1` |
| La vérification de permission peut arriver sans contenu web (`webContents` nul), la réponse est un booléen synchrone | [EXISTANT] | documentation d'Electron, `session.setPermissionCheckHandler` |
| Désactiver `EnableNodeOptionsEnvironmentVariable` ignore aussi `NODE_EXTRA_CA_CERTS` ; désactiver `RunAsNode` casse `process.fork` | [EXISTANT] | documentation d'Electron (tutoriel « Electron Fuses ») et d'electron-builder (`FuseOptionsV1`), relevées le 2026-12-15 |
| Le processus principal n'ouvre aucune connexion TLS par Node.js (serveur de bouclage `node:http` seulement) et n'emploie pas `process.fork` ; electron-updater passe par `electron.net` | [EXISTANT] | `argos-desktop/src/main.js:9-34` (modules requis) ; paquet `electron-updater`, `out/electronHttpExecutor.js:54` |
| L'E2E du desktop lance le binaire non empaqueté du paquet `electron` | [EXISTANT] | `e2e/support/electron.ts:235-237` |
| Surface d'attaque maîtrisée, règles de sécurité Electron | [EXIGENCE] | ARCH-0061 (Accepté), critère 6, Décision 4 |
| Publication : étiquette sur `main`, vérifications, approbation du mainteneur ; annonce sans installation | [EXIGENCE] | NOT-08, NOT-09 ; ARCH-0061 (Accepté) ; `.github/workflows/publication-desktop.yml` |
| Publication de la 0.4.0 : commit de version, étiquette, puis commit de documentation | [EXISTANT] | commits `f78bd70a` (version 0.4.0) et `ae084c49` (publication consignée) |
| Nouvelle version publiée après fusion | [DÉCISION] | porteur du projet, 2026-12-15 |
| Numéro : `0.4.1` si seul ce changement touche le client et l'IHM embarquée depuis la 0.4.0, sinon `0.5.0`, constaté à la publication | [DÉCISION] | porteur du projet, 2026-12-15 (Q-1) |

## Écarts constatés

- **Fiche contre publications** : la règle de NOT-09 de la fiche `notifications-poste` cite les releases jusqu'à `desktop-v0.3.0` ; `desktop-v0.4.0` est publiée (`git tag -l "desktop-v*"`, commit `ae084c49`) et le guide de déploiement la cite. La tâche 4.3 met la fiche à jour avec la nouvelle version.
- **Preuve sur le binaire** : ni les tests `node --test` ni l'E2E (binaire non empaqueté) ne voient les fusibles ; seule la lecture du binaire construit le prouve (design.md D2).

## Impact

- **Composants** (noms d'arc42 §5) : Client desktop Electron (processus principal, empaquetage) ; chaîne de publication du client desktop (arc42 §8.11).
- **Contrats d'interface** : aucun (IPC, REST, MCP inchangés).
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : aucune permission autre que les notifications n'est accordée à la page, même en vérification ; le binaire installé n'exécute plus de code Node.js arbitraire par `ELECTRON_RUN_AS_NODE` ou `NODE_OPTIONS`, ni n'ouvre d'inspecteur.
- **Exploitation et observabilité** : un poste qui comptait sur `NODE_EXTRA_CA_CERTS` pour le client n'en a pas l'usage (aucun appel TLS par Node.js dans le client) ; nouvelle version à installer sur les postes.
- **Documentation durable à mettre à jour** : fiche `notifications-poste` ; `.claude/rules/desktop-electron.md` ; `argos-desktop/README.md` ; arc42 §5.1, §8.11 ; `/docs/user/deploiement/synology-et-pc.md` (versions publiées, publication). Inventaire des diagrammes inchangé.
- **ADR** : ARCH-0061 (Acceptés) appliqués ; aucun nouvel ADR (durcissement local dans la Décision 4 d'ADR-0022).

## Conception requise

allégée — frontière de sécurité du client desktop et chaîne de publication, sans donnée ni contrat.

## Questions

| ID | Question | Réponse |
|---|---|---|
| Q-1 | Quel numéro pour la version publiée ? Aucune règle de numérotation n'est écrite dans les sources. | [DÉCISION — porteur du projet, 2026-12-15] `0.4.1` si seul ce changement touche le client et l'IHM embarquée depuis la 0.4.0, sinon `0.5.0`, constaté à la publication |
| Q-2 | Faut-il aussi activer la validation d'intégrité de l'archive asar et le chargement depuis l'asar seul (`EnableEmbeddedAsarIntegrityValidation`, `OnlyLoadAppFromAsar`) ? | [DÉCISION — porteur du projet, 2026-12-15] non, hors de ce changement (recommandation suivie : hors de l'action du constat, validation non prise en charge sous Linux), à rouvrir par un constat dédié |
