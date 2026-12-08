# Conception : Sécuriser la chaîne de publication et de mise à jour du client desktop

**Niveau de conception** : complète — frontière de sécurité Electron (pont), authenticité de la distribution, moindre privilège de la publication, remplacement partiel de deux ADR acceptés (proposal.md, « Conception requise »).

## Contexte technique

[EXISTANT, preuves relues le 2026-11-29] :

- **Adresse du serveur.** `argos-ui/src/api/client.ts:14-20` calcule `apiBaseUrl` une fois, au chargement du module, depuis `import.meta.env.VITE_ARGOS_API_URL` (valeur remplacée par Vite au build) : absente → `http://localhost:8080` ; vide → `window.location.origin` ; renseignée → cette adresse. Tous les appels (`client.ts:95`) et la lecture de l'émetteur OIDC (`session/session.ts:143`) en dépendent. Le processus principal du desktop résout de son côté `apiUrl` et `oidcUrl` (`reglages-emballes.js:15-21` : variable du poste, puis champ `argos` du `package.json` emballé, puis défaut) et ne s'en sert que pour la CSP (`main.js:35`, `:68`). Le pont `window.argosDesktop` (`preload.js:20-40`) n'expose aucune adresse.
- **Réglages du poste.** `preferences.js` lit et écrit `reglages-poste.json` dans `userData` (`main.js:234-235`) ; clés connues : `notificationsPoste`, `demarrageSession` (`preferences.js:11`), toute autre clé est ignorée.
- **Mise à jour.** `mise-a-jour.js:53-54` : `autoDownload` et `autoInstallOnAppQuit` à vrai ; recherche au démarrage (`:61`) sous Windows et Linux ; `ARGOS_MISE_A_JOUR=off` coupe la recherche (ADR-0042, décision 3). Aucune vérification de signature : bloc `build.win` sans `publisherName` (`package.json:45-49`).
- **Publication.** `publication-desktop.yml` : déclenchement sur étiquette seule (`:13-15`) ; job `brouillon` (`contents: write`) qui ne vérifie que l'égalité étiquette = version (`:42-48`) ; job `installeurs` qui exécute `npm ci`, le build de l'IHM et electron-builder `--publish always` avec `contents: write`, `id-token: write`, `attestations: write` (`:74-78`, `:90-115`) ; job `publication` qui marque la release `--latest` (`:143`).
- **Précédent de test.** `argos-ui/tests/bundle.test.mjs` construit l'IHM comme le Dockerfile (`VITE_ARGOS_API_URL` vide) et échoue si une adresse d'émetteur figée apparaît dans le bundle.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| NOT-07 | D1, D2, « Traitements et interactions » | DC-1 |
| NOT-08 | D3, « Gestion des erreurs et reprise » | DC-2 |
| NOT-09 | D4, D5 | — |

## Objectifs et non-objectifs

**Objectifs :**
- une seule source d'adresse dans le desktop : celle que résout le processus principal, partagée par la CSP et par l'IHM ;
- aucun téléchargement ni aucune installation automatique d'une nouvelle version : le client l'annonce et renvoie à la release [DÉCISION — porteur du projet, 2026-11-29, Q-1] ;
- aucune étape exécutant du code de dépendance ne détient un droit d'écriture sur le dépôt ni un jeton OIDC.

**Non-objectifs :**
- écran de saisie de l'adresse du serveur dans l'IHM (question ouverte, non bloquante) ;
- modification du comportement de la SPA servie par le serveur ou par Vite ;
- macOS (ADR-0042, décision 3).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Client desktop Electron — processus principal | Résoudre l'adresse et l'émetteur (variable, emballage, réglage conservé, défaut), conserver le réglage, les transmettre au pont et à la CSP ; rechercher une nouvelle version et l'annoncer (D3) | appeler l'API (arc42 §5, « il n'appelle pas l'API ») ; télécharger ou installer une version | modifié |
| Client desktop Electron — pont (`preload.js`) | Exposer deux chaînes en lecture (`serveur.apiUrl`, `serveur.oidcUrl`) | exposer un objet modifiable ou une capacité d'écriture des adresses | modifié |
| SPA Vue.js 3 — client de l'API | Préférer l'adresse fournie par le pont quand elle existe | changer de comportement hors du desktop | modifié |
| Chaîne de publication (GitHub Actions) | Vérifier, construire sans droit, publier et attester dans un job distinct, rattaché à l'environnement à approbation (D5) | publier une étiquette hors de `main` ; publier sans approbation du mainteneur | modifié |

## Modèle de domaine et invariants

Non applicable pour le domaine métier. Invariants testables du client :

- INV-1 : l'adresse utilisée par l'IHM et celle autorisée par la CSP sont la même valeur (NOT-07-S1, -S2).
- INV-2 : un installeur publié ne porte pas de champ `argos.apiUrl` / `argos.oidcUrl` ; un réglage conservé n'est jamais écrasé par une valeur par défaut (NOT-07-S3).
- INV-3 : `autoDownload` et `autoInstallOnAppQuit` restent faux, et aucune méthode de téléchargement ou d'installation d'electron-updater n'est appelée (NOT-08-S1).

## Traitements et interactions

**DC-1 — Comment l'IHM du desktop obtient-elle l'adresse du serveur ?** UML, séquence, cible. Exigences : NOT-07.

```mermaid
sequenceDiagram
    participant P as Processus principal
    participant F as Fichier reglages-poste.json
    participant B as Pont preload
    participant I as IHM (client de l'API)
    P->>P: lire variable du poste ARGOS_API_URL et ARGOS_OIDC_URL
    P->>F: lire réglage conservé
    alt emballage avec champ argos
        P->>F: conserver adresse et émetteur emballés
    end
    P->>P: retenir variable, sinon emballage, sinon réglage conservé, sinon défaut
    P->>B: transmettre les deux adresses à la création de la fenêtre
    P->>P: construire la CSP avec les mêmes adresses
    I->>B: lire serveur.apiUrl au chargement du module
    alt adresse fournie par le pont
        I->>I: apiBaseUrl prend cette adresse
    else hors du desktop
        I->>I: règle actuelle VITE_ARGOS_API_URL
    end
```

Le pont étant sandboxé, la valeur doit être disponible de façon synchrone au chargement de l'IHM : elle passe par les arguments supplémentaires de la fenêtre (lus par le preload dans `process.argv`) plutôt que par un appel IPC asynchrone (D1).

**DC-2 — Que fait le client quand une version est disponible ?** UML, activité (organigramme), cible. Exigences : NOT-08.

```mermaid
flowchart TD
    A[Démarrage, recherche active] --> B[Recherche de version]
    B -->|aucune| Z[Rien]
    B -->|échec| Y[Échec journalisé, application poursuivie]
    B -->|version plus récente| C[Aucun téléchargement, aucune installation]
    C --> D[Notification nouvelle version disponible et journal]
    D -->|sélection par l'utilisateur| E[Page de la release ouverte dans le navigateur]
    E --> F[Installeur vérifiable par attestation, installé par l'utilisateur]
```

Même branche sous Windows et sous Linux [DÉCISION — porteur du projet, 2026-11-29, Q-1]. L'adresse de la page est construite par le client à partir du dépôt de publication (`build.publish`) et de la version annoncée, puis ouverte dans le navigateur par défaut ; aucun lien lu dans le flux de mise à jour n'est ouvert tel quel [PROPOSITION].

## États et transitions

Non applicable — aucun cycle de vie persistant nouveau.

## Contrats d'interface

Pont `window.argosDesktop` (contrat interne IHM ↔ desktop, vérifié par `test/preload.test.js`) : ajout d'une propriété `serveur` gelée `{ apiUrl: string, oidcUrl: string }`, valeurs simples. OpenAPI inchangé.

## Persistance et intégrité

`reglages-poste.json` reçoit deux clés facultatives `apiUrl`, `oidcUrl` (chaînes d'URL `http`/`https` validées à la lecture ; une valeur invalide est ignorée et journalisée). Aucune base de données ; **aucune migration Flyway**.

## Transactions, concurrence et idempotence

Une seule instance du client (ADR-0022, décision 4) : pas d'écriture concurrente du fichier de réglages. Publication : `concurrency` du workflow conservée ; une release n'est marquée « dernière version » qu'après le dépôt de tous ses fichiers (ADR-0042, décision 1).

## Sécurité et isolation

- Le pont n'expose que des chaînes en lecture ; l'IHM ne peut pas modifier l'adresse, donc ne peut pas élargir la CSP.
- La CSP reste construite à partir de l'adresse résolue (INV-1).
- Workflow : construction en `contents: read` sans `id-token` ; seul le job de publication détient `contents: write`, `id-token: write`, `attestations: write`, et il n'exécute aucune dépendance npm (téléchargement d'artefacts, `gh`, action d'attestation épinglée).
- Aucun certificat ni clé de signature n'est géré : le workflow ne détient aucun secret de signature [DÉCISION — porteur du projet, 2026-11-29, Q-1]. L'authenticité d'un installeur se vérifie par son attestation de provenance (`gh attestation verify <installeur> --repo FTurleque/argos-tech-platform`), produite par le job `publication` ; cette vérification est faite par l'utilisateur, pas par le client.
- Le client ne télécharge aucun fichier de mise à jour : un flux `latest*.yml` ou un installeur remplacé dans la release ne peut pas être installé à l'insu de l'utilisateur (NOT-08).
- Le client n'ouvre que l'adresse de release qu'il construit lui-même (DC-2) [PROPOSITION].
- Le job `publication` est rattaché à un environnement GitHub à approbation obligatoire du mainteneur : ses droits d'écriture et son jeton OIDC ne sont délivrés qu'après approbation [DÉCISION — porteur du projet, 2026-11-29, Q-3] (D5).

## Gestion des erreurs et reprise

Échec de la recherche de version : journalisé (`journal.consignerErreur`), l'application continue, aucune annonce (comportement actuel de `mise-a-jour.js:55`, `:61-63`). Publication refusée (NOT-09) : le workflow échoue avant la création de la release brouillon ; rien à nettoyer. Approbation refusée ou expirée : le job `publication` ne démarre pas ; aucune release n'est créée ni publiée. Échec après la création du brouillon : la release reste brouillon, invisible d'electron-updater (ADR-0042, décision 1).

## Observabilité

Journal du client : adresse retenue et son origine (variable, emballage, réglage, défaut) au démarrage, sans secret ; issue de la recherche de mise à jour (aucune version, version annoncée, échec). Workflow : message `::error::` explicite pour chaque garde (commit hors `main`, test, audit).

## Performance et stratégie de mesure

Non applicable — aucune cible de performance ; le temps du workflow augmente des vérifications ajoutées.

## Compatibilité, migration et retour arrière

- Postes existants : les versions publiées, `desktop-v0.1.0` (2026-11-29) et `desktop-v0.2.1` (2026-12-07), contiennent ce changement ; la publication de `desktop-v0.2.0` (2026-12-01) est rejetée et n'a pas de release ; aucun installeur antérieur à lui n'a été publié [EXISTANT — `gh release list`, 2026-12-08 ; `tasks.md`, tâche 6.2]. Les clients emballés localement gardent leur champ `argos`, recopié dans le réglage du poste au premier démarrage d'une version publiée.
- SPA web et image Docker : inchangées (le pont n'existe pas dans le navigateur).
- Retour arrière : revenir au workflow précédent suffit ; aucune donnée à migrer. Ne poser aucune étiquette tant que le retour arrière n'est pas lui-même gardé.

## Décisions, alternatives et compromis

### D1 — Adresse fournie à l'IHM par le pont, de façon synchrone

- **Statut** : [PROPOSITION]
- **Choix** : le processus principal passe `apiUrl` et `oidcUrl` en arguments supplémentaires de la fenêtre ; le preload les expose sous `window.argosDesktop.serveur` ; `client.ts` les préfère à `VITE_ARGOS_API_URL`.
- **Justification** : une seule résolution (celle qui alimente déjà la CSP) ; `apiBaseUrl` est lu au chargement du module, donc il faut une valeur synchrone ; le build de l'IHM devient indépendant du serveur visé.
- **Alternatives écartées** : désactiver la mise à jour des emballages personnalisés (palliatif de l'audit : prive ces postes des correctifs) ; IPC asynchrone `invoke` (oblige à rendre asynchrone l'initialisation du client de l'API et de la session) ; reconstruire l'IHM par emballage (statu quo, cause du constat).
- **Compromis** : le pont s'élargit de deux chaînes en lecture (ADR-0022, décision 4 : « limité aux notifications » — déjà élargi aux réglages et à la connexion).
- **ADR** : ADR-0047 (Accepté le 2026-11-29), « adresse du serveur et émetteur résolus à l'exécution », remplace partiellement le point 3 d'ADR-0022 (Accepté) ; ADR-0022 est marqué partiellement remplacé, comme les remplacements consignés en arc42 §9, et son texte n'est pas réécrit (arc42 §9.2) [DÉCISION — porteur du projet, 2026-11-29, Q-2]. Alternative écartée : révision datée d'ADR-0022 [DÉCISION — porteur du projet, 2026-11-29, Q-2].

### D2 — Réglage d'adresse conservé sur le poste

- **Statut** : [PROPOSITION]
- **Choix** : ordre de résolution : variable du poste, puis champ `argos` de l'emballage (recopié dans `reglages-poste.json` quand il est présent), puis réglage conservé, puis défaut de développement.
- **Justification** : un installeur publié, emballé sans adresse, ne doit pas faire perdre l'adresse d'un poste (NOT-07-S3) ; l'emballage reste la façon documentée de configurer un parc.
- **Alternatives écartées** : un `appId` ou un canal par emballage (multiplie les releases) ; adresse publiée dans l'installeur générique (impossible : un serveur par utilisateur).
- **Compromis** : un poste installé directement depuis la release, sans emballage ni variable, vise le défaut de développement (comportement actuel) ; documenté dans le guide.
- **ADR** : non : décision locale, sous l'ADR de D1.

### D3 — Nouvelle version annoncée, jamais installée automatiquement

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1] ; mise en œuvre (réglages d'electron-updater, notification, lien) : [PROPOSITION]
- **Choix** : aucun certificat de signature. `autoDownload` et `autoInstallOnAppQuit` à faux : la recherche de version ne déclenche ni téléchargement ni installation. Quand une version plus récente existe, le client l'annonce par une notification qui renvoie à la page de la release ; l'installeur y est vérifiable par son attestation de provenance (`gh attestation verify`). AUD-DEP-15 se règle par une restriction officielle d'usage : client distribué non signé, avertissement SmartScreen à l'installation documenté (guide, README de `argos-desktop/`, arc42 §11). Même comportement sous Windows et sous Linux ; la coupure `ARGOS_MISE_A_JOUR=off` est conservée.
- **Justification** : coût récurrent nul (ADR-0042, critère 1) ; aucune version n'est installée sans que l'utilisateur l'ait choisie, donc NOT-08 tient sans code cryptographique dans le client ; la provenance reste vérifiable par l'attestation déjà produite par la publication.
- **Alternatives écartées** (porteur, 2026-11-29) : A — certificat de signature (Azure Artifact Signing, environ 10 $ par mois, ou certificat OV, jusqu'à environ 400 € par an, chiffres d'ADR-0042), contraire au critère « coût récurrent nul » d'ADR-0042 et sans effet sur l'AppImage Linux ; C — signature détachée maison des `latest*.yml`, code de sécurité et gestion de clé à maintenir ; D — suppression de la recherche, l'utilisateur n'est plus averti. Déjà écarté par ADR-0042 : certificat auto-signé (option B d'ADR-0042, aucune confiance accordée par le système).
- **Compromis** : l'installation reste à la charge de l'utilisateur, d'où un risque de postes en retard (annonce répétée à chaque démarrage tant que la version est en retard) ; avertissement SmartScreen à chaque installation.
- **ADR** : cette décision modifie ADR-0042 (Accepté), qui décrit la mise à jour automatique avec téléchargement et installation, et dont la phrase « une mise à jour altérée est refusée par le client (empreinte SHA-512) » est inexacte (AUD-SEC-33). ADR-0048 (Accepté le 2026-11-29) remplace la partie mise à jour d'ADR-0042 (décisions 2 et 3) ; ADR-0042 n'est pas réécrit (arc42 §9.2) (tâche 5.2). Il est distinct de l'ADR de D1 (ADR-0047).

### D4 — Publication en trois temps, moindre privilège

- **Statut** : [PROPOSITION]
- **Choix** : job `verifications` (`contents: read`, `fetch-depth: 0`) : étiquette = version, `git merge-base --is-ancestor "$GITHUB_SHA" origin/main`, `npm ci --ignore-scripts`, `npm run check` (desktop), `npm test` et typage (IHM), `npm audit --audit-level=high` (IHM et desktop, même valeur que `NPM_AUDIT_NIVEAU` de la CI). Job `construction` (matrice Windows/Linux, `contents: read`, sans `id-token`) : IHM, licences, electron-builder `--publish never`, contrôle « aucune adresse localhost figée », artefacts téléversés. Job `publication` (`contents: write`, `id-token: write`, `attestations: write`), rattaché à l'environnement à approbation obligatoire (D5) : récupère les artefacts, crée la release brouillon, y dépose installeurs, `latest*.yml`, empreintes, produit l'attestation, puis publie `--latest`.
- **Justification** : critère de sortie du sprint 2 ; une dépendance de build compromise n'a plus de jeton d'écriture.
- **Alternatives écartées** : appeler `integration-continue.yml` par `workflow_call` (rejoue la suite serveur et l'e2e, très long ; à reconsidérer si le porteur préfère une seule définition) ; garder `--publish always` dans la matrice (impose `contents: write` à la construction).
- **Compromis** : duplication des commandes de vérification du desktop et de l'IHM entre deux workflows ; dépôt manuel des fichiers par `gh release upload` au lieu d'electron-builder.
- **ADR** : non : mise en œuvre d'ADR-0042 décision 1 ; arc42 §8.11 mis à jour.

### D5 — Protection des étiquettes et environnement à approbation

- **Statut** : environnement à approbation obligatoire : [DÉCISION — porteur du projet, 2026-11-29, Q-3] ; règle de dépôt et réglages de l'environnement : [PROPOSITION]
- **Choix** : règle de dépôt (ruleset) réservant la création des étiquettes `desktop-v*` au mainteneur et interdisant leur suppression ou déplacement ; job `publication` rattaché à un environnement GitHub (nom proposé : `publication-desktop`) dont le mainteneur est approbateur obligatoire, limité aux étiquettes `desktop-v*`. Ces deux gardes s'ajoutent au contrôle « commit sur `main` » du job `verifications` (D4).
- **Justification** : la garde « ancêtre de `main` » empêche une étiquette sur une branche non relue ; la règle empêche un tiers ou un jeton d'intégration de poser l'étiquette ; l'approbation rend explicite l'étape qui donne les droits d'écriture et le jeton OIDC.
- **Alternatives écartées** : protection des étiquettes seule [DÉCISION — porteur du projet, 2026-11-29, Q-3] ; aucune garde côté dépôt (une seule ligne de défense).
- **Compromis** : mainteneur unique : il approuve ses propres publications (l'option qui interdit l'auto-approbation reste désactivée) ; l'étape est explicite mais n'apporte pas de second regard ; aucune publication possible en son absence. Réglages hors du dépôt versionné, créés par le porteur et consignés dans les preuves de la tâche, comme la protection de `main` (changement archivé `2026-11-24-mettre-en-place-integration-continue`, tâche 5.2). Le dépôt étant public, les approbateurs obligatoires d'environnement sont disponibles sans offre payante.
- **ADR** : non.

## Risques

- Poste installé depuis la release sans adresse : vise `localhost` → documenter variable du poste et emballage ; question ouverte d'un écran de saisie.
- Annonce seule : postes non mis à jour → notification visible à chaque démarrage tant que la version est en retard ; restriction d'usage documentée (AUD-DEP-15, action « à défaut »).
- Avertissement SmartScreen sur un client non signé : l'utilisateur s'habitue à passer outre → le guide et le README décrivent la vérification par attestation avant de passer outre l'avertissement.
- Texte d'ADR-0042 qui décrit encore l'installation automatique → ADR-0042 est marqué partiellement remplacé par ADR-0048 (tâche 5.2).
- Garde `merge-base` contournée par un `main` lui-même compromis → hors périmètre ; protection de `main` déjà active (ruleset du 2026-11-24).

## Écarts code / tests / specs / documentation

- ADR-0042, conséquences positives (« mise à jour altérée refusée ») et arc42 §7 (« après vérification de l'empreinte SHA-512 ») : garantie d'authenticité non apportée par le code (AUD-SEC-33). Traitement : tâches 3.5 et 5.2.
- Guide `/docs/deploiement/synology-et-pc.md`, section « Client desktop » : adresse présentée comme remplaçable à l'exécution, ce qui ne vaut que pour la CSP (AUD-DEP-29, AUD-DOC-04). Traitement : tâche 5.1.
- ADR-0022 décision 3 (adresse fixée au build) contredite par D1 : partiellement remplacée par ADR-0047 (Accepté) [DÉCISION — porteur du projet, 2026-11-29, Q-2], tâche 5.3.
- ADR-0042 (Accepté), mise à jour automatique avec téléchargement et installation : modifiée par D3 [DÉCISION — porteur du projet, 2026-11-29, Q-1] ; ADR-0048 (Accepté) remplace cette partie, tâche 5.2.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| NOT-07-S1, -S2 | unitaire (desktop) | `argos-desktop/test/reglages-emballes.test.js`, `preload.test.js`, `fenetre.test.js`, `main.test.js` : adresse transmise au pont égale à celle de la CSP | vert (2026-11-29) |
| NOT-07-S1 | unitaire (IHM) | `argos-ui/tests/adresse-serveur.test.mjs` : avec `window.argosDesktop.serveur`, les appels visent cette adresse | vert (2026-11-29) |
| NOT-07-S3 | unitaire (desktop) et recette | `preferences.test.js`, `reglages-emballes.test.js`, `main.test.js` : emballage recopié, emballage absent → réglage conservé ; recette R-8 | tests verts (2026-11-29) ; poste réel à constater (tâche 6.2) |
| NOT-07-S4 | build | `argos-ui/tests/bundle.test.mjs`, `scripts/verifier-adresses-figees.test.mjs` ; étape « Aucune adresse locale figée » du job `construction` | vert (2026-11-29) ; étape réussie à la publication de la 0.1.0 |
| NOT-08-S1, -S2, -S3 | unitaire (desktop) | `argos-desktop/test/mise-a-jour.test.js`, `main.test.js` : `autoDownload` et `autoInstallOnAppQuit` faux, aucune méthode de téléchargement ou d'installation appelée, notification avec l'adresse de la release, coupure par variable | vert (2026-11-29) ; annonce sur un poste à constater (tâche 6.2) |
| NOT-09-S4 | intégration (workflow) | exécution en attente d'approbation puis rejetée : aucun fichier déposé, aucune release publiée | partiel (2026-11-29) : attente d'approbation constatée, rejet non exercé |
| NOT-09-S1 | intégration (workflow) | étiquette posée sur un commit absent de `main` ; journal d'échec | prouvé (2026-11-29) |
| NOT-09-S2 | intégration (workflow) | exécution avec un test du desktop cassé ; journal d'échec | non réalisée |
| NOT-09-S3 | intégration | première étiquette réelle, approuvée par le mainteneur : release, installeurs, `latest*.yml`, empreintes, attestation vérifiée par `gh attestation verify` | prouvé (2026-11-29) |

## Documentation durable impactée

- `/docs/specifications/notifications-poste.md` (objectif élargi, NOT-07 à NOT-09, diagramme de DC-2).
- `/docs/deploiement/synology-et-pc.md` (« Client desktop », « Distribution et mise à jour ») ; un `README.md` dans `argos-desktop/` (nouveau).
- arc42 §5 (client desktop), §7 (distribution), §8.11 (chaîne de publication), §11 (client non signé, restriction d'usage) ; inventaire `/docs/architecture/diagrams/README.md` si un diagramme est ajouté.
- ADR-0048 (partie mise à jour d'ADR-0042) et ADR-0047 (adresses résolues à l'exécution), acceptés ; mention de remplacement partiel sur ADR-0042 et ADR-0022 ; index arc42 §9.

## Questions ouvertes

- Écran de saisie de l'adresse du serveur dans les réglages du poste (au-delà de la variable et de l'emballage) : peut attendre, ne change pas NOT-07.
- Q-1 à Q-3 : tranchées par le porteur le 2026-11-29 (proposal.md ; D1, D3, D5). Forme des ADR : un par décision, ADR-0047 (D1) et ADR-0048 (D3).
