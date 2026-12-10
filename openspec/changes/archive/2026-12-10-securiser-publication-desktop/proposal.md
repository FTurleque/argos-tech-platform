# Proposition : Sécuriser la chaîne de publication et de mise à jour du client desktop

## Why — Pourquoi

Le workflow `publication-desktop.yml` construit, sur toute étiquette `desktop-v*`, un installeur dont l'IHM appelle `http://localhost:8080` : aucune adresse n'est donnée au build de l'IHM ni à l'emballage, et `ARGOS_API_URL` à l'exécution ne change que la politique de sécurité du contenu (CSP). La mise à jour automatique remplace alors chaque client emballé pour un serveur distant par ce client figé, qui ne se connecte plus (AUD-DEP-29, Élevée). La publication ne rejoue ni les tests ni `npm audit`, n'exige pas que le commit étiqueté soit sur `main` (AUD-DEP-30), et le job qui exécute les dépendances de build détient `contents: write` et `id-token: write`. Enfin, les installeurs ne sont pas signés : sans `publisherName`, electron-updater saute la vérification de signature et ne contrôle qu'une empreinte SHA-512 servie par la même release, ce qui garantit l'intégrité en transit, pas l'authenticité ; l'ADR-0042 affirme pourtant qu'« une mise à jour altérée est refusée » (AUD-SEC-33, AUD-DEP-15) [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-DEP-29, AUD-DEP-30, AUD-SEC-33, AUD-DEP-15 ; preuves relues le 2026-11-29]. Le guide décrit l'adresse du serveur comme remplaçable à l'exécution et `argos-desktop/` n'a pas de README (AUD-DOC-04). Le sprint 2 fixe le critère de sortie : publication gardée par la CI et limitée à `main`, installeur sans adresse figée, mise à jour signée ou désactivée, job de construction sans droit d'écriture [EXIGENCE — `/docs/audit/2026-11-28/sprints.md`, « Sprint 2 »].

**Mesure conservatoire** [PROPOSITION — `/docs/audit/2026-11-28/sprints.md`, « Sprint 2 », « Pourquoi ici »] : aucune étiquette `desktop-v*` avant la fin de ce changement. Le porteur du projet l'a levée le 2026-11-29 pour la première publication (tasks.md, « Preuves », 6.2) ; les étiquettes `desktop-v0.1.0` (2026-11-29), `desktop-v0.2.0` (2026-12-01) et `desktop-v0.2.1` (2026-12-07) existent ; les releases `desktop-v0.1.0` et `desktop-v0.2.1` sont publiées, `desktop-v0.2.0` n'a pas de release (publication rejetée) [EXISTANT — `gh release list`, 2026-12-08 ; tasks.md, 6.2].

## What Changes — Changements

- Le client desktop transmet à l'IHM qu'il embarque l'adresse du serveur et l'émetteur résolus pour le poste ; l'IHM du desktop n'utilise plus d'adresse fixée à son build (NOT-07). Un installeur publié ne contient aucune adresse `localhost` figée.
- L'adresse choisie pour un poste survit à une mise à jour publiée sans adresse (NOT-07-S3).
- Le client ne télécharge ni n'installe plus aucune mise à jour automatiquement : il annonce la nouvelle version et renvoie à la page de la release, où l'installeur est vérifiable par son attestation de provenance (`gh attestation verify`) ; aucun certificat de signature n'est acquis [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3] (NOT-08).
- L'usage du client est officiellement restreint (AUD-DEP-15) : le client est distribué non signé et l'avertissement SmartScreen de Windows à l'installation est documenté, avec la vérification par attestation [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3].
- Une version n'est proposée aux postes que si son commit appartient à `main` que les tests du desktop, ceux de l'IHM et `npm audit` (seuil de la CI) ont réussi, et que le mainteneur a approuvé sa publication (NOT-09).
- Le workflow de publication sépare la construction (lecture seule, sans `id-token`) du dépôt dans la release et de l'attestation de provenance.
- Le job de publication passe par un environnement GitHub à approbation obligatoire du mainteneur, en plus de la protection des étiquettes `desktop-v*` et du contrôle « commit sur `main` » [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D5] (NOT-09).
- Documentation : guide de déploiement (section « Client desktop »), README de `argos-desktop/`. Décisions : ADR-0048 (Accepté) remplace la partie mise à jour d'ADR-0042 (Accepté), qui décrit le téléchargement et l'installation automatiques [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3] ; ADR-0047 (Accepté), « adresse du serveur et émetteur résolus à l'exécution », remplace partiellement le point 3 d'ADR-0022 (Accepté), marqué partiellement remplacé, sans réécriture de son texte (arc42 §9.2) [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D1].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable : le client de poste est déjà porté par `notifications-poste`.

### Modified Capabilities — Capacités modifiées

- `notifications-poste` : ajout de NOT-07 (adresse du serveur et émetteur du poste), NOT-08 (nouvelle version annoncée, jamais téléchargée ni installée automatiquement), NOT-09 (version proposée seulement si issue de `main`, vérifiée et approuvée). La section Purpose de la spec principale et l'objectif de la fiche, centrés sur les notifications, sont élargis au client de poste (tâche 1.3).

## Périmètre

### Inclus

- `argos-desktop` (pont vers l'IHM, résolution et conservation des réglages d'adresse, module de mise à jour), le client de l'API de `argos-ui` (source de l'adresse du serveur), `.github/workflows/publication-desktop.yml`, `argos-desktop/package.json` (bloc `build`).
- Protection des étiquettes `desktop-v*` et environnement GitHub à approbation obligatoire du mainteneur pour le job de publication [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D5] : réglages du dépôt GitHub créés par le porteur.
- Guide de déploiement, README de `argos-desktop/`, deux ADR distincts, ADR-0047 et ADR-0048 (acceptés le 2026-11-29 ; design.md, D3), mention de remplacement partiel d'ADR-0042 et d'ADR-0022, arc42 §5, §7, §8, §9, §11, fiche `notifications-poste`.

### Exclu

- macOS : aucune publication ni mise à jour automatique (ADR-0042, décision 3) ; inchangé.
- Certificat de signature de code (option A), signature détachée maison des fichiers de mise à jour (option C) et suppression de la recherche de version (option D) : écartés [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3].
- Révision datée d'ADR-0022 : écartée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D1].
- Protection des étiquettes seule, sans environnement à approbation : écartée [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D5].
- Typage strict d'`argos-desktop`, Renovate pour l'e2e, fins de ligne : changement `fiabiliser-outillage-poste-et-ci`.
- Aucune migration de base : le serveur n'est pas modifié.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur du client desktop | Garde la connexion à son serveur après une mise à jour ; est averti d'une nouvelle version, la télécharge lui-même depuis la release et peut vérifier son attestation avant de l'installer | [PROPOSITION] ; mise à jour : [DÉCISION — porteur du projet, 2026-11-29, Q-1] |
| Porteur du projet (mainteneur unique) | A tranché Q-1 à Q-3 le 2026-11-29 ; crée la protection des étiquettes et l'environnement à approbation ; approuve chaque publication ; pose la première étiquette après la fin du changement | [EXIGENCE — `/docs/audit/2026-11-28/sprints.md`] ; approbation : [DÉCISION — porteur du projet, 2026-11-29, Q-3] |
| Personne qui emballe le client pour un serveur | Fournit l'adresse et l'émetteur à l'emballage ou par variable du poste | [EXISTANT — `/docs/deploiement/synology-et-pc.md`, « Client desktop »] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| IHM construite sans `VITE_ARGOS_API_URL`, emballage sans `argos.apiUrl` ni `argos.oidcUrl` | [EXISTANT] | `.github/workflows/publication-desktop.yml:97`, `:115` |
| Adresse par défaut `http://localhost:8080` fixée au build, utilisée par tous les appels et par la lecture de l'émetteur | [EXISTANT] | `argos-ui/src/api/client.ts:6`, `:14-20`, `:95` ; `argos-ui/src/session/session.ts:143` |
| `ARGOS_API_URL` / `argos.apiUrl` ne servent qu'à la CSP | [EXISTANT] | `argos-desktop/src/reglages-emballes.js:15-21` ; `argos-desktop/src/main.js:35`, `:68` |
| Pont `window.argosDesktop` sans adresse du serveur | [EXISTANT] | `argos-desktop/src/preload.js:20-40` |
| Même `appId` et même canal pour tous les emballages | [EXISTANT] | `argos-desktop/package.json:25`, `:64-72` |
| Téléchargement et installation automatiques à la fermeture | [EXISTANT] | `argos-desktop/src/mise-a-jour.js:53-54`, `:61` |
| Bloc `win` sans signature ni `publisherName` ; installeur non signé sans secret | [EXISTANT] | `argos-desktop/package.json:45-49` ; `publication-desktop.yml:108-113` |
| Sans `publisherName`, la vérification de signature est sautée | [EXISTANT] | `/docs/audit/2026-11-28/findings.md`, AUD-SEC-33 (documentation electron-builder citée par l'audit) |
| Déclencheur sur étiquette seule, seul contrôle étiquette = version, publication `--latest` | [EXISTANT] | `publication-desktop.yml:13-15`, `:42-48`, `:143` |
| Job « installeurs » : `contents: write`, `id-token: write`, `attestations: write` pour toutes ses étapes | [EXISTANT] | `publication-desktop.yml:74-78` |
| Tests, typage et `npm audit` du desktop en CI, absents de la publication | [EXISTANT] | `.github/workflows/integration-continue.yml:97-118` |
| Distribution par GitHub Releases, sans certificat payant, coût récurrent nul | [EXIGENCE] | ADR-0042 (Accepté), critère 1, décision 2 |
| Adresse du serveur fixée au build de l'IHM | [EXIGENCE] | ADR-0022 (Accepté), décision 3 — partiellement remplacée par ADR-0047 (Accepté ; Q-2) |
| Pont limité, `contextIsolation`, `sandbox` | [EXIGENCE] | ADR-0022 (Accepté), décision 4 |
| Lire l'adresse à l'exécution par un pont preload ou un réglage persistant | [PROPOSITION] | `/docs/audit/2026-11-28/findings.md`, AUD-DEP-29, action |
| Signer, ou ne pas installer automatiquement, ou vérifier une signature détachée ; séparer construction et publication | [PROPOSITION] | `/docs/audit/2026-11-28/findings.md`, AUD-SEC-33, action |
| Ancêtre de `origin/main`, `npm run check`, `npm test`, `npm audit --audit-level=high` avant electron-builder | [PROPOSITION] | `/docs/audit/2026-11-28/findings.md`, AUD-DEP-30, action |
| Pas de certificat, annonce seule renvoyant à la release, restriction d'usage (client non signé, avertissement SmartScreen documenté) ; ADR-0047 (Accepté) « adresse du serveur et émetteur résolus à l'exécution » ; environnement à approbation obligatoire | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 à Q-3 |
| Seuil de `npm audit` | [EXISTANT] | variable `NPM_AUDIT_NIVEAU` de `integration-continue.yml` ; la publication reprend la même valeur |

## Écarts constatés

- ADR-0042, « Conséquences positives » : « une mise à jour altérée est refusée par le client (empreinte SHA-512) ». Le code ne vérifie qu'une empreinte publiée dans la même release (AUD-SEC-33).
- `/docs/deploiement/synology-et-pc.md` (section « Client desktop », dernier paragraphe et tableau) présente l'adresse du serveur comme remplaçable à l'exécution ; `argos-ui/src/api/client.ts:20` la fige au build. arc42 §7 (ligne « client desktop publié… après vérification de l'empreinte SHA-512 ») reprend la même garantie.
- La preuve AUD-DOC-04 citait `argos-desktop/src/main.js:27` et `:31` ; la résolution est désormais dans `reglages-emballes.js` appelée par `main.js:35`. Le constat tient : `argos-desktop/` n'a toujours pas de README (vérifié par `ls -a argos-desktop` le 2026-11-29).
- Toutes les autres preuves citées par les constats tiennent au 2026-11-29 (numéros de ligne vérifiés).

## Impact

- **Composants** (noms de arc42 §5) : Client desktop Electron (processus principal, pont, mise à jour), SPA Vue.js 3 (client de l'API, quand elle tourne dans le desktop). Chaîne de publication (workflow GitHub Actions).
- **Contrats d'interface** : pont `window.argosDesktop` étendu d'une lecture des adresses (valeurs simples). OpenAPI inchangé.
- **Données et persistance** : réglage d'adresse conservé dans le fichier de réglages du poste (design.md, D2). Aucune base de données ; aucune migration.
- **Sécurité, confidentialité, droits** : authenticité des mises à jour, moindre privilège du workflow, protection des étiquettes. La CSP continue de n'autoriser que l'adresse résolue.
- **Exploitation et observabilité** : nouvelle version annoncée : journalisée par le client ; publication refusée : échec visible du workflow ; publication en attente d'approbation : visible dans l'exécution du workflow.
- **Documentation durable à mettre à jour** : `/docs/specifications/notifications-poste.md`, `/docs/deploiement/synology-et-pc.md`, README de `argos-desktop/` (nouveau), arc42 §5 (client desktop), §7 (distribution), §8 (sécurité du client), §9 (index des ADR), §11 (client non signé, restriction d'usage d'AUD-DEP-15).
- **ADR** : ADR-0048 (Accepté) remplace la partie mise à jour d'ADR-0042 (Accepté), qui décrit la mise à jour automatique avec installation [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3]. ADR-0047 (Accepté), « adresse du serveur et émetteur résolus à l'exécution », remplace partiellement le point 3 d'ADR-0022 (Accepté) [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D1]. Ce sont deux ADR distincts, acceptés le 2026-11-29.

## Conception requise

Complète : sécurité de la chaîne de distribution, frontière Electron (pont), mise à jour réduite à une annonce et remplacement partiel de deux ADR acceptés.

## Questions ouvertes

Aucune : Q-1 à Q-3 sont tranchées par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Authenticité de la mise à jour (NOT-08) : certificat de signature (A), annonce seule renvoyant à la release (B), signature détachée des `latest*.yml` par une clé du mainteneur (C), ou suppression de la recherche de version (D) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3] : option B. Pas de certificat de signature ; le client ne télécharge ni n'installe aucune mise à jour automatiquement, il annonce la nouvelle version et renvoie à la page de la release, où l'installeur est vérifiable par attestation de provenance (`gh attestation verify`) ; AUD-DEP-15 se règle par une restriction officielle d'usage (client non signé, avertissement SmartScreen documenté). Écartées : A (certificat payant, contraire au critère « coût récurrent nul » d'ADR-0042), C (signature détachée maison), D (suppression de la recherche). Modifie ADR-0042 : ADR-0048 (Accepté) remplace sa partie mise à jour (tâche 5.2) | porteur du projet |
| Q-2 | Amender ADR-0022 (décision 3, « URL du serveur fixée au build ») par un ADR qui le remplace partiellement, ou par une révision datée de l'ADR existant ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D1] : nouvel ADR « adresse du serveur et émetteur résolus à l'exécution », ADR-0047 (Accepté), qui remplace partiellement le point 3 d'ADR-0022 ; ADR-0022 marqué partiellement remplacé, son texte n'est pas réécrit (arc42 §9.2). Révision datée d'ADR-0022 écartée (tâche 5.3) | porteur du projet |
| Q-3 | Publication soumise à un environnement GitHub avec approbation obligatoire, ou protection des étiquettes seule ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D5] : le job de publication passe par un environnement GitHub à approbation obligatoire du mainteneur, en plus de la protection des étiquettes `desktop-v*` et du contrôle « commit sur `main` ». Protection des étiquettes seule écartée (tâche 4.4) | porteur du projet |
