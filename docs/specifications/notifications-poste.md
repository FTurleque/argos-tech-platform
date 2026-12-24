# Fiche capacité : `notifications-poste`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `NOT` |
| Spec de référence | [`/openspec/specs/notifications-poste/spec.md`](/openspec/specs/notifications-poste/spec.md) |
| Changement actif | [`durcir-permissions-desktop`](/openspec/changes/durcir-permissions-desktop/proposal.md) (NOT-11, implémentée ; version publiée sur décision du porteur) |
| Changements archivés | [`2026-11-20-notifier-sur-le-poste`](/openspec/changes/archive/2026-11-20-notifier-sur-le-poste/proposal.md) (NOT-01 à NOT-06) ; [`2026-12-10-securiser-publication-desktop`](/openspec/changes/archive/2026-12-10-securiser-publication-desktop/proposal.md) (NOT-07 à NOT-09) |
| Recette sur un poste installé | NOT-07-S3, NOT-08-S1, NOT-08-S2 : changement [`recetter-deploiement-nas-et-postes`](/openspec/changes/recetter-deploiement-nas-et-postes/proposal.md), tâches 2.2 et 2.3, sur la release `desktop-v0.3.0` |
| Changement archivé du 2026-12-09 | [`durcir-ia-invitations-et-liens-desktop`](/openspec/changes/archive/2026-12-09-durcir-ia-invitations-et-liens-desktop/proposal.md) (NOT-10) |
| Statut de la capacité | livrée, implémentée dans `argos-desktop` et `argos-ui` ; tests unitaires et d'intégration simulée (chaîne pont → canaux → poste avec doublures Electron, boucle de lecture sur horloge simulée) ; parcours E2E de l'application Electron réelle connectée à la pile locale (`e2e/desktop/notifications.spec.ts`), clic sur la notification, refus du système et coupure du serveur simulés ; bulle et refus réels par Windows à vérifier à la main (tâche 1.2 non cochée) |
| Composants (arc42 §5) | `argos-desktop`, IHM `argos-ui` (couche contenu), `alerting` |

## Objectif

[EXIGENCE — `notifier-sur-le-poste` (archivé), NOT-01 à NOT-06] Faire apparaître sur le poste les alertes immédiates de l'utilisateur, même fenêtre masquée, et y accéder en un clic.

[EXIGENCE — `securiser-publication-desktop` (archivé), NOT-07 à NOT-09] Faire du client de poste un client fiable de son serveur : il appelle le serveur et l'émetteur réglés pour le poste, quelle que soit la version installée ; il annonce les nouvelles versions sans jamais les installer à l'insu de l'utilisateur ; une version ne lui est proposée que si elle est issue de `main`, vérifiée et approuvée par le mainteneur.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur du client desktop | reçoit et ouvre les notifications, règle le poste | [EXISTANT] — `argos-desktop/src/poste.js`, `argos-ui/src/views/ReglagesPosteView.vue` |
| Serveur ARGOS (`alerting`) | met à disposition les alertes `DESKTOP` et enregistre leur remise | [EXISTANT] — `AlertesResource` (`alertes-digests`) |

## Périmètre et exclusions

Inclus :

- client desktop Electron : notifications système, compteur et menu de la zone de notification, réglages du poste ;
- client desktop Electron : adresse du serveur et émetteur du poste, annonce des nouvelles versions, publication des versions (NOT-07 à NOT-09) ;
- couche contenu de `argos-ui` : lecture des alertes `DESKTOP` en attente, confirmation de remise, reprise après coupure, vue des alertes.

Exclus :

- les notifications quand l'application est entièrement quittée : aucun service en arrière-plan ; fenêtre fermée, l'application continue de tourner dans la zone de notification [DÉCISION] du 2026-11-16 (Q-1) ;
- les notifications mobiles ;
- les notifications dans le navigateur : le canal `DESKTOP` est lu par le client desktop seulement.

## Préconditions et déclencheurs

Client desktop lancé (fenêtre visible ou masquée) ; utilisateur authentifié auprès du serveur ; alertes du canal `DESKTOP` enregistrées par `alertes-digests` (abonnement `DESKTOP`). La couche contenu lit les alertes en attente au démarrage puis toutes les 30 s.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Alertes en attente | `GET /api/v1/alertes?canal=DESKTOP&etat=EN_ATTENTE&limite=200` | alertes de l'appelant seulement (RLS, `alertes-digests`) | [EXISTANT] — `fetchAlertesPosteEnAttente` |
| Confirmation de remise | `POST /api/v1/alertes/{id}/remise` | l'alerte passe `ENVOYEE` ; une alerte non confirmée revient à la lecture suivante | [EXISTANT] — `confirmerRemise` |
| Pont vers le poste | identifiant (UUID), gravité, nombre de projets | tout autre champ (titre, noms, liens) est ignoré ; alerte invalide rejetée | [EXISTANT] — `preload.js`, `canaux.js`, `notifications.js` |
| Notification | titre fixe « Nouvelle alerte ARGOS » ; « Gravité critique · 3 projets » | contenu minimal (NOT-05) : ni le titre du signal, qui nomme souvent le composant, ni un nom de projet | [EXISTANT] — `texteNotification`, `alertePoste` |
| Compteur | nombre d'alertes ouvertes, de 0 à 9 999 | infobulle « ARGOS — 3 alertes ouvertes » et ligne du menu de la zone de notification | [EXISTANT] — `poste.js` |
| Réglages du poste | `notificationsPoste` (défaut : vrai), `demarrageSession` (défaut : faux) | booléens seulement pour l'IHM et le menu ; fichier `reglages-poste.json` dans le dossier de données de l'application, qui conserve aussi les adresses `apiUrl` et `oidcUrl` recopiées d'un emballage (NOT-07-S3) | [EXISTANT] — `preferences.js`, `preferences.test.js` |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Chaque alerte immédiate `DESKTOP` en attente donne une notification système, fenêtre visible ou masquée, puis sa remise est confirmée | NOT-01 | ARCH-0061 ; ALR-06 | [EXISTANT] |
| Notification refusée ou indisponible : l'alerte est quand même comptée et visible dans l'application | NOT-01 | NOT-01-S2 | [EXISTANT] |
| Le clic sur une notification remet la fenêtre au premier plan sur la vue de l'alerte (`#/alertes/{id}`) ; après une déconnexion, sur l'écran de connexion, qui ne retient pas l'alerte | NOT-02 | ARCH-0061 | [EXISTANT] |
| Le compteur indique les alertes ouvertes du compte connecté : reçues sur le poste et pas encore consultées dans l'application ; à la fin de la session, compteur et bandeaux reviennent à zéro | NOT-03 | ARCH-0061 | [EXISTANT] |
| « Notifications du poste » coupées : aucune notification système, compteur et vue inchangés ; aucun autre canal modifié | NOT-04 | ABO-02 (canal) | [EXISTANT] |
| Une notification n'affiche qu'un titre générique, la gravité et le nombre de projets ; aucun nom de projet ni de composant | NOT-05 | interprétation de `notifier-sur-le-poste` (écran verrouillé), validée par le porteur du projet [DÉCISION — 2026-12-08] ; ACC-04 | [EXISTANT] |
| Perte de connexion signalée (« Hors ligne ») ; au retour, les alertes immédiates émises pendant la coupure sont notifiées et leur nombre affiché, sans perte ; aucun doublon, y compris après un rechargement de la fenêtre (seul un arrêt de l'application entre la notification et l'enregistrement de son identifiant peut en produire un) | NOT-06 | ARCH-0061 ; arc42 §8.5 | [EXISTANT] |
| Le focus porté par un bandeau du poste ou par son lien passe au bandeau qui le remplace (« Hors ligne », « Connexion requise », « Connexion rétablie ») ; sans bandeau, au titre de la vue affichée, ou à la zone de contenu tant que ce titre attend les données ; « Voir les alertes » activé le mène au titre « Alertes du poste » ; un focus placé ailleurs ne bouge pas ; à la fin de la session, la règle de cette fin s’applique (`comptes-acces`) | NOT-06 | RGAA ; porteur, 2026-12-06 (Q-3) | [DÉCISION] — implémentée (`argos-ui/tests/vues/focus-bandeaux.spec.ts`) ; restitution par lecteur d’écran non vérifiée |
| Adresse du serveur et émetteur : variable du poste, puis emballage, puis réglage conservé, puis défaut de développement ; une valeur non `http(s)` est ignorée et journalisée ; la même adresse sert à l'IHM (pont) et à la politique de sécurité du contenu ; les adresses d'un emballage sont conservées sur le poste et survivent à une version publiée sans adresse | NOT-07 | [ARCH-0061](../architecture/adr/ARCH-0061-client-desktop-electron.md) (Accepté) ; AUD-DEP-29 | [EXISTANT] — implémenté (`argos-desktop/src/reglages-emballes.js`, `preferences.js`, `preload.js`, `argos-ui/src/api/adresse-serveur.ts`) |
| Nouvelle version : recherchée au démarrage (Windows, Linux), jamais téléchargée ni installée ; annoncée par une notification qui ouvre la page de sa release, adresse construite par le client ; `ARGOS_MISE_A_JOUR=off` coupe la recherche | NOT-08 | [ARCH-0061](../architecture/adr/ARCH-0061-client-desktop-electron.md) (Accepté) ; AUD-SEC-33 | [EXISTANT] — implémenté (`argos-desktop/src/mise-a-jour.js`) |
| Publication : étiquette égale à la version, commit sur `main`, tests du desktop et de l'IHM et `npm audit` réussis, approbation du mainteneur ; sinon aucune release | NOT-09 | arc42 §8.11 ; AUD-DEP-30 | [EXISTANT] — implémenté (`.github/workflows/publication-desktop.yml`) ; règle de dépôt `etiquettes-desktop` et environnement `publication-desktop` en place (constats du 2026-11-29 et du 2026-12-10, [`tasks.md`](/openspec/changes/archive/2026-12-10-securiser-publication-desktop/tasks.md#preuves)) ; releases publiées par ce workflow : `desktop-v0.1.0` (2026-11-29), `desktop-v0.2.1` (2026-12-07, [exécution](https://github.com/FTurleque/argos-tech-platform/actions/runs/47781850616)) et `desktop-v0.3.0` (2026-12-10, [exécution](https://github.com/FTurleque/argos-tech-platform/actions/runs/48579380015)), étiquettes `desktop-v0.1.0`, `desktop-v0.2.0`, `desktop-v0.2.1` et `desktop-v0.3.0` toutes issues de `main` (`git tag -l "desktop-v*"`, `git merge-base --is-ancestor`) |
| Une adresse n'est remise au navigateur du système que si elle est en `https`, ou en `http` sans identifiants d'hôte exactement `localhost`, `127.0.0.1` ou `[::1]` (liens de la page, nouvelle fenêtre, page d'autorisation de l'émetteur) ; toute autre adresse n'ouvre rien : le refus est écrit au journal du processus principal (schéma et hôte seulement) et signalé à l'utilisateur par un message explicite ; un émetteur `http` hors bouclage ne permet plus la connexion | NOT-10 | AUD-DOC-41 ; ARCH-0061 (Accepté) ; décisions du porteur du projet, 2026-12-05 (Q-1, Q-3) | [EXISTANT — `argos-desktop/src/fenetre.js` (`adresseExterneAutorisee`), `argos-desktop/src/main.js` (`ouvrirSiAutorisee`) ; `argos-desktop/test/fenetre.test.js`, `argos-desktop/test/main.test.js`] ; rupture de comportement pour un émetteur `http` du réseau local ([`argos-desktop/README.md`](/argos-desktop/README.md)) |
| Seule la permission `notifications` est accordée, en demande comme en vérification : `setPermissionRequestHandler` et `setPermissionCheckHandler` appliquent la même règle (`permissionAccordee`), sans lire le contenu web, qui peut être nul ; le binaire publié ignore `ELECTRON_RUN_AS_NODE`, `NODE_OPTIONS`, `NODE_EXTRA_CA_CERTS` et `--inspect` (fusibles `RunAsNode`, `EnableNodeOptionsEnvironmentVariable` et `EnableNodeCliInspectArguments` désactivés), lus dans le binaire construit avant toute release | NOT-11 | AUD-SEC-45 ; ARCH-0061 (Accepté), Décision 4 | [EXISTANT — `argos-desktop/src/fenetre.js` (`verificationPermission`), `argos-desktop/src/main.js`, bloc `build.electronFuses` d'`argos-desktop/package.json`, `argos-desktop/scripts/verifier-fusibles.mjs`, étape « Fusibles Electron du binaire » de `.github/workflows/publication-desktop.yml` ; `argos-desktop/test/fenetre.test.js`, `main.test.js`, `empaquetage.test.js`, `verifier-fusibles.test.js`] ; fusibles lus sur le binaire Windows construit le 2026-12-18 ([`tasks.md`](/openspec/changes/durcir-permissions-desktop/tasks.md#preuves)) ; NOT-11-S6 (client installé depuis la version publiée) [PROPOSITION — `durcir-permissions-desktop`, tâche 4.4] |
| Démarrage avec la session : option désactivée par défaut, activable dans les réglages du poste ou le menu de la zone de notification ; lancée ainsi, l'application démarre masquée ; sous Linux, l'option est indisponible et toute demande de l'activer est ignorée | — | [DÉCISION] du 2026-11-16 (Q-2) | [EXISTANT] |
| La page d'un signal visée par le lien d'une alerte (`#/signaux/{id}` ; lien « Voir le signal » de la vue `#/alertes/{id}` du client desktop) existe : le gabarit que déclare le serveur est contrôlé contre les routes de l'IHM | ALR-09 (`alertes-digests`) | `argos-server/src/main/java/io/argos/alerting/LiensIhm.java` | [EXISTANT] — route `signal` d'`argos-ui/src/router.ts`, `argos-ui/src/views/SignalView.vue`, `argos-ui/tests/liens-alertes.test.mjs` (ALR-09-S3) |
| Une seule instance du client : un second lancement quitte sans rien initialiser ni lire ou écrire `reglages-poste.json`, et la première remet sa fenêtre au premier plan | — | code (`argos-desktop/src/main.js`) | [EXISTANT] — `argos-desktop/test/main.test.js` (tests « instance unique ») |

## Droits d'accès et restrictions

Le client ne lit que les alertes de l'utilisateur connecté : le serveur filtre sur le compte et la RLS de `alerte` sert de garde-fou (`alertes-digests`). Le processus principal d'Electron n'appelle pas l'API et ne reçoit de l'IHM que l'identifiant, la gravité et le nombre de projets d'une alerte ; seuls les messages de la fenêtre principale sont acceptés. Le pont `window.argosDesktop` est limité aux notifications, au compteur, aux réglages du poste, aux adresses du serveur et de l'émetteur résolues par le processus principal (lecture seule, NOT-07) et à l'ouverture de la connexion OIDC dans le navigateur du système (`comptes-acces`, ACC-10 ; aucun jeton ne le traverse) : `contextIsolation`, `sandbox`, sans `nodeIntegration` (`argos-desktop/src/fenetre.js`, `argos-desktop/src/preload.js`), CSP du protocole `app://argos`, ARCH-0061. La mémoire locale de l'IHM ne contient que des identifiants d'alertes (alertes ouvertes et alertes déjà traitées, 500 au plus chacune), jamais leur contenu. La page ne peut obtenir aucune permission autre que `notifications`, ni par demande ni par vérification d'état (`navigator.permissions.query`, énumération des périphériques) ; le binaire installé ne sert pas d'interpréteur Node.js, n'accepte aucune option d'exécution Node.js injectée par l'environnement et n'ouvre aucun inspecteur (NOT-11, `durcir-permissions-desktop`).

## Effets de bord observables

- notifications système ;
- infobulle et menu de la zone de notification ; badge de l'application sous macOS et Linux (Unity) ;
- alertes `DESKTOP` passées `ENVOYEE` côté serveur ;
- fichier `reglages-poste.json` ; entrée de démarrage automatique de la session (Windows, macOS) quand l'option est active ;
- boîte de message du client desktop quand une adresse n'est pas ouverte (NOT-10) ;
- bandeau « Hors ligne » puis « Connexion rétablie : n alertes émises pendant la coupure » dans l'IHM.

## Qualités mesurables

[QUESTION] Aucune cible chiffrée dans les sources. Délai visé entre l'enregistrement d'une alerte et sa notification : 30 s, connexion établie ; la fenêtre masquée garde ses minuteries (`backgroundThrottling` désactivé), mais le délai n'est pas mesuré de bout en bout. Après un échec, nouvelle tentative au bout de 5 s, attente doublée à chaque échec, plafonnée à 5 minutes.

## Diagrammes

### DF-NOT-1 — Affichage d'une alerte sur le poste

- **Question** : quand une alerte s'affiche-t-elle en notification système ?
- **Type** : organigramme
- **Portée** : comportement implémenté
- **Exigences** : NOT-01, NOT-03, NOT-04

```mermaid
flowchart TD
    A["Alerte immédiate DESKTOP<br/>lue en attente"] --> K{"Déjà traitée<br/>sur ce poste ?"}
    K -- "oui" --> R["Confirmation de remise<br/>seulement"]
    K -- "non" --> B["Compteur mis à jour"]
    B --> C{"Notifications du poste<br/>actives dans Argos ?"}
    C -- "non" --> E["Pas de notification"]
    C -- "oui" --> D{"Autorisées par<br/>le système ?"}
    D -- "non" --> E
    D -- "oui" --> F["Notification système<br/>titre générique, gravité,<br/>nombre de projets"]
    E --> R
    F --> R
```

Le compteur est toujours à jour ; la notification dépend du réglage du poste et des réglages du système. Une alerte dont la confirmation a échoué revient à la lecture suivante sans nouvelle notification.

### DF-NOT-2 — Nouvelle version disponible

- **Question** : que fait le client quand une version plus récente est publiée ?
- **Type** : organigramme
- **Portée** : comportement implémenté [EXISTANT — `argos-desktop/src/mise-a-jour.js`, `argos-desktop/test/mise-a-jour.test.js`]
- **Exigences** : NOT-08

```mermaid
flowchart TD
    A["Démarrage, recherche active<br/>(Windows, Linux)"] --> B["Recherche de version"]
    B -- "aucune" --> Z["Rien"]
    B -- "échec" --> Y["Échec journalisé,<br/>application poursuivie"]
    B -- "version plus récente" --> C["Aucun téléchargement,<br/>aucune installation"]
    C --> D["Notification et journal"]
    D -- "clic" --> E["Page de la release<br/>ouverte dans le navigateur"]
    E --> F["Attestation vérifiée,<br/>installeur installé par l'utilisateur"]
```

### DF-NOT-3 — États de la connexion du poste au serveur

- **Question** : par quels états passe la lecture des alertes du poste, et quand une reprise après coupure est-elle annoncée ?
- **Type** : UML états
- **Portée** : [EXISTANT] — `argos-ui/src/contenu/alertes-poste.ts` (`SuiviAlertesPoste`, type `Connexion`, `echecLecture`, `lectureReussie`, `delaiReprise`), `argos-ui/src/contenu/suivi-poste.ts` ; `argos-ui/tests/alertes-poste.test.mjs` (« NOT-06-S1 : serveur injoignable pendant deux alertes… », « un refus d’authentification est distingué d’une coupure », « NOT-06 : la première connexion n’est pas une reprise… », « attente croissante après des échecs, bornée à cinq minutes »), `argos-ui/tests/reprise-poste.test.mjs`. L'échange nominal avec le serveur est en D-17 (arc42 §6.1.2).
- **Exigences** : NOT-06, NOT-03

```mermaid
stateDiagram-v2
    [*] --> INCONNUE : session ouverte
    INCONNUE --> CONNECTE : lecture réussie
    INCONNUE --> HORS_LIGNE : lecture impossible
    INCONNUE --> NON_AUTORISE : lecture refusée
    CONNECTE --> CONNECTE : lecture réussie, 30 s
    CONNECTE --> HORS_LIGNE : lecture impossible
    CONNECTE --> NON_AUTORISE : lecture refusée
    HORS_LIGNE --> CONNECTE : lecture réussie
    HORS_LIGNE --> HORS_LIGNE : nouvel échec
    NON_AUTORISE --> CONNECTE : lecture réussie
    NON_AUTORISE --> NON_AUTORISE : nouvel échec
    CONNECTE --> [*] : fin de session
```

Les quatre états sont les valeurs du type `Connexion`. La fin de session (`arreterSuiviPoste`) est possible depuis chaque état : elle arrête la lecture et remet à zéro l'état présenté, compteur compris.

| Transition | Effet | Attente avant la lecture suivante |
|---|---|---|
| lecture réussie depuis `INCONNUE` | alertes immédiates notifiées et comptées ; ce n'est pas une reprise, aucun nombre « pendant la coupure » | 30 s |
| lecture réussie depuis `HORS_LIGNE` ou `NON_AUTORISE`, la session ayant déjà été connectée | reprise : les alertes immédiates nouvelles sont notifiées et leur nombre est présenté (`recuesPendantCoupure`) | 30 s |
| lecture réussie depuis `HORS_LIGNE` ou `NON_AUTORISE`, sans connexion antérieure dans la session | comme la première connexion : aucun nombre présenté | 30 s |
| lecture impossible | bandeau « Hors ligne », nombre « pendant la coupure » remis à zéro | 5 s, doublée à chaque échec, 5 minutes au plus |
| lecture refusée (statut non autorisé) | bandeau « Connexion requise », même remise à zéro | 5 s, doublée à chaque échec, 5 minutes au plus |

Une alerte n'est jamais perdue par une coupure : tant que sa remise n'est pas confirmée, le serveur la garde `EN_ATTENTE` et la lecture suivante la rend. Elle n'est pas notifiée deux fois : son identifiant est mémorisé sur le poste avant la notification (500 identifiants au plus).

### DF-NOT-4 — Ouverture d'une adresse hors de l'IHM

- **Question** : que devient une adresse que la page demande d'ouvrir, et comment un refus est-il signalé ?
- **Type** : UML séquence
- **Portée** : [EXISTANT] — `argos-desktop/src/fenetre.js` (`gestionnaireNavigation`, `gestionnaireOuverture`, `adresseExterneAutorisee`), `argos-desktop/src/main.js` (`ouvrirSiAutorisee`, `ouvrirExterne`, `refuserLien`, `signalerRefus`, `ouvrirAutorisation`) ; `argos-desktop/test/fenetre.test.js` (« NOT-10-S1, S3… », « NOT-10-S2, S4, S5, S8… », « NOT-10-S2, S5 : une navigation vers une adresse refusée… »), `argos-desktop/test/main.test.js` (« NOT-10-S7… », « NOT-10-S6… »)
- **Exigences** : NOT-10

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Util as utilisateur
    participant Page as IHM embarquée
    participant Fenetre as fenetre.js
    participant Main as main.js
    participant Nav as navigateur du système

    Util->>Page: suit un lien externe
    Page->>Fenetre: navigation ou nouvelle fenêtre (url)
    Fenetre->>Fenetre: adresseExterneAutorisee(url)
    alt https, ou http de bouclage sans identifiants
        Fenetre->>Main: ouvrirExterne(url)
        Main->>Nav: shell.openExternal(url)
    else toute autre adresse
        Fenetre->>Main: refuserLien(url)
        Main->>Main: journal, schéma et hôte seulement
        Main-->>Util: boîte de message « Lien non ouvert »
    end
    Fenetre-->>Page: navigation empêchée, aucune fenêtre secondaire
```

`adresseExterneAutorisee` est le seul point de décision et `ouvrirSiAutorisee` le seul appelant de `shell.openExternal` : la règle vaut aussi pour les deux autres entrées, qui ne passent pas par la page.

| Entrée | Fonction | Refus |
|---|---|---|
| Lien de la page, redirection, `window.open` | `gestionnaireNavigation`, `gestionnaireOuverture` | boîte « Lien non ouvert », une seule à la fois ; la fenêtre reste sur l'IHM |
| Page d'autorisation de l'émetteur, à la connexion | `ouvrirAutorisation` | boîte nommant l'émetteur refusé ; la connexion échoue, aucune session n'est ouverte (NOT-10-S6) |
| Page de la release, au clic sur l'annonce d'une version | `ouvrirExterne`, appelée par `creerMiseAJour` | comme un lien de la page |

Une navigation interne à l'IHM n'atteint pas ce filtre : `navigationAutorisee` la laisse passer.

## Critères d'acceptation

Scénarios NOT-01-S1 à NOT-06-S1 du changement `notifier-sur-le-poste` ; NOT-07-S1 à NOT-09-S4 du changement archivé `2026-12-10-securiser-publication-desktop` ; NOT-10-S1 à NOT-10-S8 du changement archivé `2026-12-09-durcir-ia-invitations-et-liens-desktop` ; NOT-11-S1 à NOT-11-S6 du changement actif [`durcir-permissions-desktop`](/openspec/changes/durcir-permissions-desktop/specs/notifications-poste/spec.md) ; aucun scénario qualité transverse supplémentaire.

## Interprétations introduites par un changement

Interprétations du changement `notifier-sur-le-poste` (archivé) : la première, celle de NOT-05, est validée par le porteur du projet [DÉCISION — 2026-12-08] ; les autres sont à faire valider [PROPOSITION] (aucune décision datée du porteur ; observés dans le code : le titre fixe de la notification, `argos-desktop/src/notifications.js` ; la lecture toutes les 30 s des alertes `DESKTOP` `EN_ATTENTE`, `argos-ui/src/contenu/alertes-poste.ts` ; le démarrage avec la session sous Windows et macOS seulement, `argos-desktop/src/main.js`) :

- contenu minimal pour l'écran verrouillé (NOT-05) : le « titre » de NOT-05-S1 est celui de la notification, fixe (« Nouvelle alerte ARGOS ») ; le titre public du signal, qui nomme souvent le composant touché, n'est affiché que dans l'application [DÉCISION — porteur du projet, 2026-12-08] ;
- lecture périodique (30 s) du contrat existant `GET /api/v1/alertes` puis confirmation de remise, à la place d'un flux Server-Sent Events : l'état `EN_ATTENTE` tient lieu de curseur de reprise, sans modification du serveur ;
- « alerte ouverte » : alerte immédiate reçue sur le poste et pas encore consultée dans l'application ; les identifiants sont gardés dans la mémoire locale de l'IHM, comme ceux des alertes déjà traitées, sous des clés propres au compte (compte illisible : gardés le temps de la session seulement) ;
- « alertes émises pendant la coupure » : alertes immédiates lues à la première lecture réussie qui suit un échec, une fois la session déjà connectée ; la première connexion n'en annonce aucune ;
- un résumé `DESKTOP` (quotidien, hebdomadaire) est remis et visible dans la vue des alertes, sans notification ni compteur ;
- le réglage « notifications du poste » est propre au poste et reste sur lui ; il ne touche à aucun abonnement ni canal côté serveur ;
- démarrage avec la session proposé sous Windows et macOS seulement (API d'Electron), désactivé sous Linux ;
- un refus d'authentification (401, 403) est présenté comme « connexion requise », distinct d'une coupure.

[DÉCISION — porteur du projet, 2026-11-18] La coupure réseau dans la session du desktop, serveur en marche, prouve NOT-06-S1 (tâche 1.1) : le scénario porte sur un serveur injoignable depuis le client.

[DÉCISION — porteur du projet, 2026-12-05] Les listes d'alertes gardées sur le poste sans compte (ouvertes et déjà traitées) reviennent au premier compte connecté qui les lit, puis sont effacées : les comptes suivants du poste ne les voient pas.

## Écarts constatés

- Le parcours E2E (tâche 3.2) observe les objets `Notification` et `Tray` réels du processus principal, mais pas l'affichage de la bulle par Windows : le clic sur la bulle est simulé par l'événement `click` de la notification créée ; le refus des notifications dans les réglages de Windows est simulé par l'événement `failed` que Windows fait émettre (sous Windows, `Notification.isSupported` ne reflète pas ce refus) ; la coupure du serveur est simulée dans la session du desktop, le serveur restant en marche (preuve acceptée par la [DÉCISION] du 2026-11-18). Procédures manuelles : [`tasks.md`](/openspec/changes/archive/2026-11-20-notifier-sur-le-poste/tasks.md#preuves-e2e-du-client-desktop).
- Poste partagé entre plusieurs comptes, à la reprise des listes d'alertes gardées sans compte (écart à NOT-03) : une alerte ouverte d'un autre compte entre dans le compteur du premier connecté, qui ne peut pas la consulter (le serveur filtre sur le compte) ; elle y reste comptée, jusqu'à son éviction au-delà de 500. L'autre compte ne retrouve pas ses alertes déjà traitées : une alerte dont la remise a échoué peut lui être notifiée une seconde fois. Écart accepté, sans correction [DÉCISION — porteur du projet, 2026-12-05].

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-1 | Faut-il recevoir les notifications quand l'application est entièrement fermée (service en arrière-plan) ? | répondue le 2026-11-16 : non : les notifications arrivent tant que l'application tourne, fenêtre fermée dans la zone de notification ; aucun service en arrière-plan [DÉCISION] | porteur du projet |
| Q-2 | L'application doit-elle démarrer avec la session de l'utilisateur ? | répondue le 2026-11-16 : oui, en option désactivée par défaut et activable par l'utilisateur [DÉCISION] | porteur du projet |
| Q-3 | Où va le focus quand un bandeau du poste qui le porte est remplacé ou retiré ? | répondue le 2026-12-06 : au bandeau qui le remplace ; à la reconnexion sans bandeau, au titre de la vue affichée ; à l’activation de « Voir les alertes », au titre « Alertes du poste » [DÉCISION] | porteur du projet |
| Q-4 | L'interprétation de NOT-05 (titre fixe, ni titre du signal ni nom de projet sur l'écran verrouillé) est-elle validée ? | répondue le 2026-12-08 : oui [DÉCISION] | porteur du projet |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| NOT-01 | NOT-01-S1, NOT-01-S2 | DC-1 | 1.1, 1.2 | `argos-desktop/test/poste.test.js` (`NOT-01-S1…`, `NOT-01-S2…`), `argos-desktop/test/chaine-poste.test.js` (`NOT-01-S1…`, `NOT-01-S2…`), `argos-desktop/test/preload.test.js` (`NOT-01-S1 / NOT-05…`), `argos-ui/tests/alertes-poste.test.mjs` (`NOT-01…`, `NOT-01-S2…`) ; E2E Electron `e2e/desktop/notifications.spec.ts` (`NOT-01-S1…`, `NOT-01-S2 (partie application)…`) |
| NOT-02 | NOT-02-S1 | DC-1 | 1.2 | `argos-desktop/test/poste.test.js` (`NOT-02-S1…`), `argos-desktop/test/chaine-poste.test.js` (`NOT-02-S1…`), `argos-desktop/test/canaux.test.js` (`NOT-02-S1…`), `argos-desktop/test/preload.test.js` (`NOT-02-S1…`), `argos-ui/tests/vues/sortie-session.spec.ts` (`NOT-02-S1…`) ; E2E Electron `e2e/desktop/notifications.spec.ts` (`…clic`) |
| NOT-03 | NOT-03-S1 | DC-1 | 1.2 | `argos-desktop/test/poste.test.js` (`NOT-03-S1…`), `argos-desktop/test/chaine-poste.test.js` (`NOT-03-S1…`), `argos-desktop/test/preload.test.js` (`NOT-03-S1…`), `argos-desktop/test/notifications.test.js` (`NOT-03…`), `argos-ui/tests/alertes-poste.test.mjs` (`NOT-03-S1…`, `NOT-03…`), `argos-ui/tests/vues/alertes-poste-session.spec.ts` (`NOT-03…`) ; E2E Electron `e2e/desktop/notifications.spec.ts` (`…NOT-03-S1…`) |
| NOT-04 | NOT-04-S1 | DC-1 | 1.4 | `argos-desktop/test/poste.test.js` (`NOT-04-S1…`), `argos-desktop/test/preferences.test.js` (`NOT-04…`) ; e-mail : `alerting/AlertesTest` (`alertes-digests`), canal indépendant ; E2E Electron `e2e/desktop/notifications.spec.ts` (`NOT-04-S1 (partie poste)…`) |
| NOT-05 | NOT-05-S1 | DC-1 | 1.3 | `argos-desktop/test/notifications.test.js` (`NOT-05-S1…`), `argos-ui/tests/alertes-poste.test.mjs` (`NOT-05-S1…`) ; E2E Electron `e2e/desktop/notifications.spec.ts` |
| NOT-06 | NOT-06-S1 | DC-1 | 1.1 | `argos-ui/tests/alertes-poste.test.mjs` (`NOT-06-S1…`, `NOT-06…`), `argos-ui/tests/reprise-poste.test.mjs` (`NOT-06-S1…`, `NOT-06…`), `argos-ui/tests/vues/alertes-poste-session.spec.ts` (`NOT-06…`), `argos-ui/tests/vues/focus-bandeaux.spec.ts` (`NOT-06…`) ; E2E Electron `e2e/desktop/notifications.spec.ts` (`NOT-06-S1…`) |
| NOT-07 | NOT-07-S1 à S4 | DC-1 (`2026-12-10-securiser-publication-desktop`) | 2.1 à 2.4 | `argos-desktop/test/reglages-emballes.test.js`, `preferences.test.js`, `preload.test.js` (`NOT-07-S1…`), `fenetre.test.js`, `main.test.js` (`NOT-07-S1…` à `NOT-07-S3…`) ; `argos-ui/tests/adresse-serveur.test.mjs`, `argos-ui/tests/bundle.test.mjs` (`NOT-07-S4…`), `scripts/verifier-adresses-figees.test.mjs` |
| NOT-08 | NOT-08-S1 à S3 | DC-2 (`2026-12-10-securiser-publication-desktop`) | 3.1 à 3.3 | `argos-desktop/test/mise-a-jour.test.js` (`NOT-08-S1…` à `NOT-08-S3…`), `main.test.js` (`NOT-08-S1…`) |
| NOT-09 | NOT-09-S1 à S4 | D4, D5 (`2026-12-10-securiser-publication-desktop`) | 4.1 à 4.4, 6.2 | `.github/workflows/publication-desktop.yml` ; NOT-09-S1 et NOT-09-S3 prouvés le 2026-11-29 ([release desktop-v0.1.0](https://github.com/FTurleque/argos-tech-platform/releases/tag/desktop-v0.1.0)), rejoués le 2026-12-09 (NOT-09-S1) et le 2026-12-10 ([release desktop-v0.3.0](https://github.com/FTurleque/argos-tech-platform/releases/tag/desktop-v0.3.0), attestations vérifiées) ; NOT-09-S2 prouvé le 2026-12-09 pour un test du desktop cassé ([exécution en échec](https://github.com/FTurleque/argos-tech-platform/actions/runs/48422489856), essai jetable décrit dans [`tasks.md`](/openspec/changes/archive/2026-12-10-securiser-publication-desktop/tasks.md#preuves)), vulnérabilité au seuil non exercée ; NOT-09-S4 : attente d'approbation prouvée le 2026-11-29 (même exécution, job `publication` non démarré), et, sur l'étiquette `desktop-v0.2.0` (2026-12-01), [exécution rejetée](https://github.com/FTurleque/argos-tech-platform/actions/runs/46705899615) par le mainteneur (`gh api …/actions/runs/46705899615/approvals` : `rejected` ; job `publication` sans étape ; aucune release `desktop-v0.2.0`) |
| NOT-10 | NOT-10-S1 à S8 | D3, D4, DC-2 (`2026-12-09-durcir-ia-invitations-et-liens-desktop`) | 3.1 à 3.3, 5.2 | `argos-desktop/test/fenetre.test.js` (`NOT-10-S1, S3…`, `NOT-10-S2, S4, S5, S8…`, `NOT-10-S2, S5…`, `NOT-10-S3…`, `NOT-10-S6 : l’émetteur refusé est décrit par son origine…`), `argos-desktop/test/main.test.js` (`NOT-10-S2, S5, S7…`, `NOT-10-S6…`) ; E2E Electron `e2e/desktop/connexion.spec.ts` (émetteur `http` de bouclage, pile E2E) |
| NOT-11 | NOT-11-S1 à S6 | D1, D2, D3, DC-1 (`durcir-permissions-desktop`) | 1.1 à 1.3, 2.1 à 2.6, 4.1 à 4.4 | `argos-desktop/test/fenetre.test.js` (`NOT-11-S1…` à `NOT-11-S3…`, `INV-1…`), `argos-desktop/test/main.test.js` (`NOT-11-S1, S2…`), `argos-desktop/test/empaquetage.test.js` (`NOT-11-S4…`), `argos-desktop/test/verifier-fusibles.test.js` (`NOT-11-S5…`) ; fusibles du binaire Windows lus, puis échec constaté avec un fusible retiré (2026-12-18, [`tasks.md`](/openspec/changes/durcir-permissions-desktop/tasks.md#preuves)) ; étapes de contrôle des fusibles du job `construction` (`.github/workflows/publication-desktop.yml`) et du job `desktop` de l'intégration continue (binaire Linux) ; NOT-11-S6 non réalisée (recette sur poste après publication) |

Matrice détaillée : [`tasks.md`](/openspec/changes/archive/2026-11-20-notifier-sur-le-poste/tasks.md#matrice-de-traçabilité).
