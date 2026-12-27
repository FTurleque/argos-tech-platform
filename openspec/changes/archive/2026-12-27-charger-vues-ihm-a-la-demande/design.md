# Conception : charger les vues de l'IHM à la demande

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — déclaration différée de vues existantes et un contrôle de taille ; seules les sections utiles sont remplies.

## Contexte technique

- Le routeur déclare chaque vue par une entrée `[Vue, { nom: 'chemin' }]` des tables `VUES_PUBLIQUES` et `VUES_PROTEGEES`, typée `VueAdressee = readonly [vue: RouteComponent | VueDifferee, adresses: …]`, puis `routes()` en tire une route par adresse ; la garde des vues est posée par la session [EXISTANT — `argos-ui/src/router.ts:38-109`]. L'historique est par « hash », pour le portail comme pour le desktop (`:111-116`).
- Les tests `node --test` lisent ces tables dans le source du routeur, faute de pouvoir charger les `.vue` : `argos-ui/tests/support/routes.mjs` reconnaît les entrées `[Identifiant, { … }]` [EXISTANT]. Les tests de composants montent l'application avec `ROUTES_IHM` et un historique en mémoire, puis attendent `router.isReady()` (`argos-ui/tests/vues/support.ts:111-118`) [EXISTANT].
- Avant le découpage, Vite construisait un seul script et une seule feuille de style, cités par `dist/index.html` [EXISTANT — mesure du 2026-12-15, proposal.md]. Une importation dynamique produit un fichier séparé sous `assets/`, ses dépendances partagées étant regroupées automatiquement ; `dist/index.html` ne cite que `theme-initial.js`, le script d'entrée et sa feuille de style [EXISTANT — tasks.md, « Preuves »].
- Le portail est servi par le serveur (`META-INF/resources`, étage `ui` du `Dockerfile`), `/assets/*` sans session [EXISTANT — `Dockerfile:51`, `argos-server/src/main/resources/application.properties:651`]. Le desktop sert `argos-ui/dist` copié en `ui` par son protocole `app://argos/` [EXISTANT — `argos-desktop/src/main.js:85-98`, `argos-desktop/src/ui-protocol.js:44-63`].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-PER-46. Les exigences des vues (ACC-07 pour la garde, RCH-01 à RCH-04 pour la recherche, celles des autres écrans différés) sont conservées à l'identique.

## Vues du changement

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Composants | flowchart (composants, stéréotypes C4) | Non applicable — niveau « allégée » ; `router.ts` et `contenu/` gardent leur place et leurs dépendances dans D-30 | | | | |
| Séquence nominale et refus | sequenceDiagram (UML) | DC-1, « Composants impactés, responsabilités et frontières » | Qui charge le code d'une vue rare, et que voit l'utilisateur quand il ne se charge pas ? | IHM, Surfaces (ressources statiques), Client desktop | AUD-PER-46 ; ACC-07 (inchangée) | D-33, arc42 §8.10 |
| Activité ou décision | flowchart (activité) | DC-2, « Règles de décision » | Comment `verifier-budget-ihm.mjs` décide-t-il de son code de sortie ? | Exploitation et livraison (script, job `ihm`) | AUD-PER-46 (I-2) | D-34, arc42 §8.11 |
| Domaine | classDiagram (UML) | Non applicable — aucun modèle, port ni record public ; le type `VueAdressee` est interne au routeur | | | | |
| États | stateDiagram-v2 (UML) | Non applicable — `etatChargementVues` n'a que deux états (vue affichée, message d'échec), sans transition interdite ; DC-1 les montre | | | | |
| Persistance | erDiagram (entité-relation) | Non applicable — aucune donnée | | | | |
| Paquets | flowchart (paquets) | Non applicable — aucun module du serveur touché, `ALLOWED` inchangé | | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable — ni acteur, ni écran, ni route, ni outil MCP ; le message d'échec remplace une vue existante | | | | |
| Déploiement | flowchart (déploiement, stéréotypes C4) | Non applicable — ni conteneur, ni réseau, ni volume, ni port ; `/assets/*` est déjà servi | | | | |
| Contexte externe | flowchart (contexte, stéréotypes C4) | Non applicable — aucun système externe | | | | |

## Objectifs et non-objectifs

**Objectifs :**
- Un paquet initial sans le code des vues rares, mesuré avant et après.
- Un budget de taille du paquet initial contrôlé à chaque pull request, relevé seulement sur décision du porteur.
- Les mêmes vues différées servies par le portail et par le client desktop, sans code propre au desktop.

**Non-objectifs :**
- Différer les composants internes aux vues (mises en page de « Ma veille », `RechercheEntites`, `SuiviMarche`).
- Changer une adresse, un titre ou la garde d'une vue.
- Mettre en cache ou précharger les vues différées avant leur ouverture.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| IHM `argos-ui` (routeur) | déclarer les vues rares par une fonction d'importation nommée | changer une adresse ou la garde ; importer statiquement une vue différée depuis une autre vue du paquet initial | modifié |
| Contrôle du budget (script de `scripts/`) | mesurer le paquet initial cité par `dist/index.html`, brut et compressé, et le comparer au budget | lire autre chose que le dossier construit ; réussir si `index.html` ou un fichier cité manque | nouveau |
| Intégration continue, job `ihm` | exécuter le contrôle après `npm run build` | — | modifié |
| Client desktop `argos-desktop` | servir les morceaux de `ui/assets/` comme le script d'entrée | — | inchangé (preuve seulement) |
| API & Security (ressources statiques) | servir `/assets/*` sans session | — | inchangé |

### DC-1 — Ouverture d'une vue différée

Question : qui charge le code d'une vue rare, sur le portail et sur le desktop, et que voit l'utilisateur quand il ne se charge pas ?

Type : sequenceDiagram (UML) · Portée : existant (`argos-ui/src/router.ts`, `argos-ui/src/contenu/chargement-vues.ts`, `argos-ui/src/App.vue`) · Exigences : AUD-PER-46 ; ACC-07 (inchangée)

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    autonumber
    actor U as Utilisateur
    participant R as Routeur, router.ts
    participant G as Garde, session.ts
    participant C as Suivi du chargement
    participant S as Serveur ARGOS ou app://argos/
    participant A as App.vue
    U->>R: ouvre l'adresse d'une vue rare
    R->>G: beforeEach, decisionGarde
    alt vue protégée, sans session ou compte non créé
        G-->>R: connexion ou refus
        R-->>U: écran de connexion ou de refus
    else vue publique, ou session ouverte et compte créé
        G-->>R: vue admise
        R->>C: chargerVue
        C->>S: GET assets/, fichier de la vue
        alt fichier servi
            S-->>C: script de la vue
            C-->>R: composant
            R-->>U: vue affichée
        else 404 après une mise à jour, ou réseau coupé
            S-->>C: échec
            C-->>R: EchecChargementVue
            R->>C: onError, adresse demandée
            C->>A: adresseEnEchec retenue
            A-->>U: message et bouton Recharger
        end
    end
```

Explication : le suivi du chargement est `argos-ui/src/contenu/chargement-vues.ts`. Sans session, ou avec un compte non créé, aucun fichier d'une vue protégée n'est demandé. Le serveur sert `assets/` sans session, comme le script d'entrée ; le desktop lit le même fichier dans son dossier `ui` par `resolveUiFile`. Une fois chargé, le fichier reste en mémoire pour les ouvertures suivantes. `suivreChargementVues` ne retient que l'échec de la dernière navigation demandée, et toute navigation suivante retire le message ; « Recharger » appelle `rechargerA`, seul rechargement de la page. Le diagramme ne montre ni la reconnexion qui suit le rechargement (SEC-0057), ni la première navigation de `main.ts` (`retenirEchecInitial`).

## Modèle de domaine et invariants

Invariants vérifiables :
- I-1 : les vues différées sont exactement celles de D1 ; toute autre vue du routeur est importée statiquement (test du choix, tâche 1.1).
- I-2 : le paquet initial (script d'entrée, ses préchargements et ses feuilles de style cités par `dist/index.html`) ne dépasse pas le budget, brut ni compressé (contrôle, tâche 2.2).
- I-3 : toute adresse de l'IHM mène à la même vue, avec la même garde, qu'avant le découpage (tests de routes et de composants inchangés, tâche 1.3).

## Traitements et interactions

Voir DC-1. La garde de session s'exécute avant la résolution du composant différé : une vue protégée n'est téléchargée ni sans session, ni avec un compte non créé.

## Règles de décision

### DC-2 — Comment `verifier-budget-ihm.mjs` décide-t-il de son code de sortie ?

Type : flowchart (activité) · Portée : existant (`scripts/verifier-budget-ihm.mjs`) · Exigences : AUD-PER-46 (I-2, D2)

```mermaid
flowchart TB
    debut(["node scripts/verifier-budget-ihm.mjs dossier"]) --> entree{"Dossier donné, et sous<br/>le dossier courant ?"}
    entree -->|non| invalide(["Code 2, message d'erreur"])
    entree -->|oui| cites["Paquet initial : fichiers cités<br/>par index.html et leurs<br/>importations statiques"]
    cites --> lus{"index.html, ces fichiers<br/>et assets/ lisibles ?"}
    lus -->|non| invalide
    lus -->|oui| mesure["Mesure du paquet initial :<br/>octets bruts et gzip niveau 9"]
    mesure --> budget{"Dans le budget,<br/>brut et compressé ?"}
    budget -->|non| depasse(["Code 1, ligne ERREUR :<br/>mesures et budget"])
    budget -->|oui| tient(["Code 0, mesures affichées"])
```

Le paquet initial compte les scripts et feuilles de style cités par `dist/index.html` (préchargements `modulepreload` compris) et les importations statiques de ces scripts ; un fichier de vue différée n'y entre pas. Une entrée invalide (argument absent, page qui ne cite rien, fichier cité ou `assets/` absent) sort en code 2, jamais en succès ni en dépassement. Le budget est la constante `BUDGET_PAQUET_INITIAL`, que seul le porteur du projet relève (D2).

## États et transitions

Non applicable — aucun cycle de vie modifié.

## Contrats d'interface

Contrats REST, MCP et IPC inchangés. Les noms des morceaux sont générés par Vite (empreinte de contenu) et ne sont lus par aucun autre composant.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Inchangées. Les morceaux ne contiennent que du code de l'IHM, déjà servi sans session dans le paquet unique. Sur le desktop, `script-src 'self'` couvre les morceaux de l'origine `app://argos` (schéma standard et sécurisé, `argos-desktop/src/main.js:349-351`) ; aucune origine n'est ajoutée à la politique de contenu.

## Gestion des erreurs et reprise

L'échec de chargement d'un morceau (réponse 404 après une mise à jour du serveur, réseau coupé) fait échouer la navigation dans le routeur. La vue affiche alors « Cette page n'a pas pu se charger : ARGOS a peut-être été mis à jour. Après rechargement, vous devrez vous reconnecter. » avec un bouton « Recharger », qui recharge l'application à l'adresse demandée ; aucun rechargement automatique, qui perdrait la session tenue en mémoire (SEC-0057) [DÉCISION — porteur du projet, 2026-12-15, Q-1]. Le desktop n'est pas exposé à ce cas : son IHM est locale et n'est remplacée qu'à l'installation d'une nouvelle version, application fermée (ARCH-0061).

Le message remplace la vue, titre compris : la page n'a pas de titre de niveau 1 tant qu'il est affiché, écart accepté [DÉCISION — porteur du projet, 2026-12-16]. Le guide utilisateur a une rubrique « Quand une page ne se charge pas » [DÉCISION — porteur du projet, 2026-12-16] ; elle ne décrit pas une page de la navigation et se trouve dans `argos-ui/src/contenu/guide.ts`, comme « S'abonner », `guide-rubriques.json` portant une rubrique et une capture par entrée de menu (APR-02-S1).

## Observabilité

Non applicable — aucun journal ni métrique ; le contrôle du budget écrit ses mesures dans le journal du job `ihm`.

## Performance et stratégie de mesure

- Mesure « avant » : faite le 2026-12-15 au HEAD `c37b73dc` (proposal.md) ; à refaire au début de l'application sur le HEAD de la branche, avec la même méthode que le contrôle.
- Méthode : `npm --prefix argos-ui run build`, puis le script de contrôle lit `dist/index.html`, additionne la taille des fichiers cités (script d'entrée, `modulepreload`, feuilles de style) et leur taille compressée par gzip au niveau 9 (`node:zlib`), et affiche aussi la taille totale de `dist/assets`.
- Budget : valeurs brute et compressée mesurées après découpage, plus 10 %, arrondies à l'octet supérieur [DÉCISION — porteur du projet, 2026-12-15 pour la règle ; PROPOSITION pour les deux grandeurs et l'arrondi].

## Compatibilité, migration et retour arrière

Déploiement simple, sans migration ni réglage. Retour arrière : `git revert` ; le budget redevient alors trop bas pour le paquet unique, ce qui fait échouer le job `ihm` : le retour arrière se fait avec celui du contrôle.

## Décisions, alternatives et compromis

### D1 — Vues différées et forme de leur déclaration

- **Statut** : [PROPOSITION] — action d'AUD-PER-46.
- **Choix** : différer `IntegriteImpactsView`, `SourcesOfficiellesView` (exploitation, administrateur plateforme), `EspacesView`, `EspaceView` (avec la veille réglementaire de `views/espace/`), `RadarView` (espaces), `RechercheView`, `AProposView`, `GuideView` (aide), `AffichageView`, `ReglagesPosteView` (réglages). Restent dans le paquet initial : `VeilleView` (adresse d'arrivée, `argos-ui/src/router.ts:77`), `ConnexionView`, `CompteNonCreeView` (premier affichage sans session ou refus), `AlertesView` (ouverte par une notification du poste, `argos-ui/src/App.vue:42`), `ActualitesView`, `AbonnementsView`, `GererVeilleView`, `GererActualiteView`, `InventaireView`, `SignalView`, `ProfilView`, `SourcesWebView`. Chaque vue différée est une constante nommée comme la vue (`const RechercheView = () => import('./views/RechercheView.vue')`), placée avec les importations : les tables gardent la forme `[RechercheView, { … }]` que lisent les tests, et le type `VueAdressee` accepte un composant ou sa fonction d'importation (type de composant de route de vue-router).
- **Justification** : la liste suit l'usage : les écrans d'exploitation ne servent qu'à l'administrateur plateforme, les espaces, la recherche, l'aide et les réglages sont des écrans d'occasion ; les écrans de la veille quotidienne restent immédiats. La forme nommée laisse les tables, leurs tests et leur lecture inchangés.
- **Alternatives écartées** : différer toutes les vues — le premier affichage attendrait un second téléchargement pour « Ma veille » ou la connexion ; découper par `manualChunks` — Vite regroupe déjà les dépendances partagées, et une liste manuelle vieillit avec le code ; écrire `() => import(...)` dans les tables — casse la lecture des tables par `argos-ui/tests/support/routes.mjs`.
- **Compromis** : la première ouverture d'une vue différée attend son morceau (local sur le desktop) ; la liste se révise sur mesure.
- **ADR** : non : décision locale.

### D2 — Contrôle du budget dans le job `ihm`

- **Statut** : règle du budget : [DÉCISION — porteur du projet, 2026-12-15] ; emplacement et forme : [PROPOSITION].
- **Choix** : un script Node pur de `scripts/` (nom proposé : `verifier-budget-ihm.mjs`), sur le modèle de `scripts/verifier-adresses-figees.mjs` : argument = dossier construit ; fonctions pures exportées (fichiers du paquet initial lus dans `index.html`, mesure brute et compressée, comparaison au budget) testées par son voisin `.test.mjs` ; budget en constantes en tête du script, avec la décision du porteur citée ; code 0 si le paquet tient, 1 s'il dépasse (ligne `ERREUR` avec les mesures, le budget et le rappel que seul le porteur relève le budget), 2 si le dossier, `index.html` ou un fichier cité manque. Étape « Budget du paquet initial » du job `ihm`, après `npm run build` : `node ../scripts/verifier-budget-ihm.mjs dist`. Entrée `ihm` de `CONTROLES` dans `.claude/scripts/verifier-changements.mjs` : la même commande après la construction.
- **Justification** : le job `ihm` est le seul qui construit l'IHM à chaque pull request ; le job `outils` exécute déjà tous les `scripts/*.test.mjs`, donc le test du script. Le modèle de `verifier-adresses-figees.mjs` est déjà employé sur le dossier construit.
- **Alternatives écartées** : un test `node --test` d'`argos-ui` qui construit l'IHM (comme `argos-ui/tests/bundle.test.mjs`) — une seconde construction par exécution des tests, et un budget caché dans un test ; un plugin Vite (`build.chunkSizeWarningLimit`) — n'avertit que par morceau, sans échouer ; un service externe de suivi de taille — dépendance non gratuite ou hors du dépôt.
- **Compromis** : le contrôle s'écarte de la règle « contrôle nouveau dans le job `outils` », faute d'IHM construite dans ce job (proposal.md, « Écarts constatés »).
- **ADR** : non : décision locale ; la règle du budget est tracée dans arc42 §8.10.

### D3 — Morceaux servis par le client desktop

- **Statut** : [PROPOSITION].
- **Choix** : aucun changement d'`argos-desktop` ; la preuve est le parcours `e2e/desktop/recherche.spec.ts`, qui ouvre `RechercheView` (différée) dans Electron, et le test de `resolveUiFile` sur un fichier de `assets/` (`argos-desktop/test/ui-protocol.test.js:14`), complété d'un nom de morceau à empreinte.
- **Justification** : le desktop copie tout `argos-ui/dist` et son protocole sert tout fichier de ce dossier avec le type `text/javascript` pour `.js` ; l'origine `app://argos` satisfait `script-src 'self'`.
- **Alternatives écartées** : un parcours desktop dédié — le parcours de recherche couvre déjà une vue différée de bout en bout.
- **ADR** : non.

## Risques

- Un test de composant qui monte une vue différée sans attendre la navigation → `monter()` attend déjà `router.isReady()` ; les autres montages (`argos-ui/tests/vues/a-propos-desktop.spec.ts`, `argos-ui/tests/vues/alertes-poste-session.spec.ts`) sont relus et attendent la navigation (tâche 1.3).
- Une vue du paquet initial importe statiquement une vue différée, qui retombe dans le paquet initial → le contrôle du budget et la mesure après découpage le montrent ; Vite le signale aussi à la construction.
- Le gain est inférieur à 10 % et le contrôle ne prouve rien sur l'ancien code → la tâche 2.2 constate l'échec du contrôle sur le paquet unique ; sinon l'écart est consigné sous « Preuves ».

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (mesure absente du constat, poids des vues, emplacement du contrôle).

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| I-1 vues différées de D1 | unitaire (`node --test`) | test d'`argos-ui/tests` qui lit le routeur : vues différées et vues statiques attendues | vert (tâche 1.1) |
| I-2 budget du paquet initial | script et intégration continue | test du script (dépassement, fichiers absents, paquet conforme) ; étape du job `ihm` | vert (tâches 2.1 à 2.3) |
| I-3 adresses et garde inchangées | unitaire et composants | `argos-ui/tests/recherche.test.mjs`, `argos-ui/tests/garde.test.mjs`, tests de `argos-ui/tests/vues/` sans modification d'assertion | vert (tâche 1.3) |
| D3 desktop | E2E | `e2e/desktop/recherche.spec.ts` (job E2E) ; `argos-desktop/test/ui-protocol.test.js` | vert (tâche 3.1) |
| Échec de chargement (Q-1) | composants | test qui simule un morceau introuvable : message, bouton « Recharger », aucun rechargement automatique | vert (tâche 2.4) |

## Documentation durable impactée

- `/docs/architecture/arc42/08-concepts-transverses.md` : §8.10 (vues rares chargées à la demande, budget du paquet initial et règle de relèvement), §8.11 (tableau de l'intégration continue, ligne IHM : contrôle du budget).
- `README.md`, « Vérifications locales » : commande du contrôle après la construction de l'IHM.
- Diagrammes : DC-1 est D-33 (arc42 §8.10) et DC-2 est D-34 (arc42 §8.11), inscrits à l'inventaire `/docs/architecture/diagrams/README.md` (tâches 1.5 et 2.6) ; D-30 reste inchangé.

## Questions ouvertes

Aucune. Q-1 (proposal.md, « Questions ») a sa réponse : message dans la vue et bouton « Recharger », sans rechargement automatique [DÉCISION — porteur du projet, 2026-12-15].
