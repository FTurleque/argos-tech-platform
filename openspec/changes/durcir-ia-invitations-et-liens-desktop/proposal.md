# Proposition : isoler le modèle d'IA local, réserver la lecture des invitations et borner les liens du client desktop

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

L'audit du 2026-12-05 relève que la documentation affirme trois contrôles que le code n'applique pas : le conteneur Ollama « sans sortie vers Internet » alors que rien ne l'isole du réseau, la lecture des invitations « réservée aux administrateurs » alors que la politique RLS `invitation_lecture` l'ouvre à tout membre de l'espace, et `shell.openExternal` du client desktop « limité à `https` ou au bouclage » alors que tout lien `http` ou `https` est ouvert [EXISTANT — `/docs/audit/2026-12-05/findings.md`, AUD-DOC-41 (passages `d-12-frontieres-confiance.md:69`, `arc42/08-concepts-transverses.md:20`, `.claude/rules/desktop-electron.md:14`)].

Le porteur du projet retient les trois durcissements plutôt que d'aligner la documentation sur les faiblesses : le changement `corriger-documentation-securite-exploitation` décrit l'état présent et renvoie à celui-ci [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1 et Q-3 de `corriger-documentation-securite-exploitation`].

## What Changes — Changements

- Le conteneur du modèle d'IA local n'est plus relié au réseau extérieur une fois le modèle téléchargé : il ne partage qu'un réseau interne avec le serveur Argos ; le téléchargement d'un modèle passe par une procédure d'exploitation explicite (EXP-29) [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1].
- La base ne rend les invitations d'un espace qu'aux administrateurs de cet espace et à leur destinataire : la politique `invitation_lecture` est restreinte par une migration Flyway, au prochain numéro libre vérifié sur toutes les branches (ACC-19) [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1 de `corriger-documentation-securite-exploitation`].
- La même migration retire d'`argos_compte_visible` le cas qui rend visibles aux membres non administrateurs les auteurs des invitations de l'espace ; le destinataire et les administrateurs de l'espace les voient toujours (ACC-19-S5, moindre privilège) [DÉCISION — décision du porteur du projet, 2026-12-05, Q-2].
- **BREAKING** (comportement du client desktop) : `shell.openExternal` n'ouvre plus qu'une adresse `https`, ou `http` dont l'hôte est une adresse de bouclage (`localhost`, `127.0.0.1`, `[::1]`) ; un lien `http` distant de la page n'est plus ouvert, et un émetteur d'identité configuré en `http` hors bouclage ne permet plus la connexion du client desktop (NOT-10) [DÉCISION — décision du porteur du projet, 2026-12-05, Q-3 ; `.claude/rules/desktop-electron.md:14`].
- Chaque refus est signalé à l'utilisateur par un message explicite (par exemple « Lien non ouvert : seules les adresses https sont autorisées »), en plus de l'entrée du journal du processus principal (NOT-10-S7) [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1].
- Aucun contrat REST ni MCP ne change : la liste des invitations d'un espace est déjà réservée à ses administrateurs par le service [EXISTANT — `argos-server/src/main/java/io/argos/workspace/EspacesService.java:177-178`].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — chaque comportement complète une capacité existante.

### Modified Capabilities — Capacités modifiées

- `exploitation-plateforme` : ajout d'EXP-29 (modèle d'IA local sans accès au réseau extérieur).
- `comptes-acces` : ajout d'ACC-19 (lecture des invitations, et par elles des comptes de leurs auteurs, réservée en base aux administrateurs de l'espace et au destinataire).
- `notifications-poste` : ajout de NOT-10 (liens ouverts dans le navigateur du système limités à `https` et au bouclage, refus signalé par un message).

## Périmètre

### Inclus

- `compose.yaml` (réseaux du service `ollama` et du service `argos`), procédure de téléchargement du modèle dans `/docs/deploiement/synology-et-pc.md` et en en-tête de `compose.yaml`.
- Une migration Flyway qui remplace la politique `invitation_lecture`, au prochain numéro libre vérifié sur toutes les branches (aucun numéro réservé ici), et son test de défense en profondeur.
- `argos-desktop/src/fenetre.js` (filtre des adresses externes), ouverture de l'autorisation OIDC (`argos-desktop/src/main.js`, `src/connexion.js`) et leurs tests.
- Fiches `/docs/specifications/exploitation-plateforme.md`, `comptes-acces.md`, `notifications-poste.md` ; D-12 (B4, B8), D-11, arc42 §7 et §8.1, `.claude/rules/desktop-electron.md`, ADR-0022 (note datée).

### Exclu

- L'émetteur d'identité en HTTPS pour un accès distant : changement `exiger-https-portail-distant` (ACC-11, ACC-16).
- La conservation des invitations closes : question Q-3 de `borner-listes-mcp-et-invitations`, renvoyée à la fiche `comptes-acces`.
- La correction de la documentation à l'état présent : changement `corriger-documentation-securite-exploitation`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant de la plateforme | télécharge un modèle par la procédure dédiée ; le conteneur du modèle reste sans accès extérieur | [PROPOSITION] |
| Membre lecteur ou contributeur d'un espace | ne lit plus en base les invitations de l'espace ni, par elles, le compte de leur auteur | [PROPOSITION] |
| Administrateur d'espace, destinataire d'une invitation | lisent les invitations comme aujourd'hui | [EXIGENCE — ACC-05] |
| Utilisateur du client desktop | voit s'ouvrir les seuls liens `https` ou de bouclage, est informé par un message de chaque refus ; se connecte à un émetteur `https` ou de bouclage | [PROPOSITION] |
| Porteur du projet | a retenu les trois durcissements le 2026-12-05 | [DÉCISION — décision du porteur du projet, 2026-12-05] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Constat source : trois contrôles affirmés que le code n'applique pas | [EXISTANT] | `/docs/audit/2026-12-05/findings.md`, AUD-DOC-41 |
| Ollama sans isolement réseau ; seul `age` a `network_mode: none` ; le modèle se télécharge depuis le conteneur | [EXISTANT] | `compose.yaml:8`, `:275-299`, `:309` ; aucune clé `networks` dans `compose.yaml` |
| `invitation_lecture` : membre de l'espace courant ou destinataire | [EXISTANT] | `argos-server/src/main/resources/db/migration/V2__comptes_et_acces.sql:113-119`, `:232-233` |
| Liste des invitations d'un espace réservée à ses administrateurs par le service | [EXISTANT] | `EspacesService.java:177-178` (`exiger(…, Role.ADMINISTRATEUR)`) |
| Le destinataire lit ses invitations et l'invitation en attente sert à l'inscription | [EXISTANT] | `EspacesService.java:194` (`mesInvitations`) ; `ComptesService.java:127-131` |
| Liens `http` et `https` ouverts par le desktop ; émetteur `http` admis | [EXISTANT] | `argos-desktop/src/fenetre.js:14`, `:72-78`, `:100`, `:112` ; `src/main.js:117-118`, `:268` ; `src/connexion.js:98-133` ; `src/reglages-emballes.js:11` |
| `shell.openExternal` limité à `https` ou au bouclage (règle de projet) | [EXIGENCE] | `.claude/rules/desktop-electron.md:14` |
| Message explicite à chaque refus d'un lien par le desktop | [DÉCISION] | décision du porteur du projet, 2026-12-05, Q-1 |
| Auteurs d'invitations invisibles des membres non administrateurs (`argos_compte_visible`) | [DÉCISION] | décision du porteur du projet, 2026-12-05, Q-2 ; fonction actuelle `V2__comptes_et_acces.sql:153-165`, politique `compte` `:205` |
| Les trois durcissements retenus | [DÉCISION] | décision du porteur du projet, 2026-12-05, Q-1 et Q-3 de `corriger-documentation-securite-exploitation` |
| Modèle local, données traitées sur le NAS | [EXIGENCE] | ADR-0029 (Accepté) |
| Liens externes ouverts dans le navigateur du système | [EXIGENCE] | ADR-0022 (Accepté), Décision 4 (`:77`) |
| Migration : un numéro réservé par changement avant son développement | [EXIGENCE] | ADR-0032 (Accepté) |

## Écarts constatés

- **Documentation contre code** : D-12 `:69` (B8), arc42 §8.1 `:20` et `.claude/rules/desktop-electron.md:14` affirment les contrôles que ce changement met en œuvre (AUD-DOC-41) ; `corriger-documentation-securite-exploitation` les réécrit d'abord à l'état présent.
- **Émetteur `http` du réseau local** : `src/reglages-emballes.js:11` admet un émetteur `http` quelconque ; NOT-10 le refuse hors bouclage, ce qui rejoint l'émetteur HTTPS exigé pour un portail distant par `exiger-https-portail-distant` mais rompt une installation qui joint Keycloak en `http` sur le réseau local (**BREAKING**).
- **Lecture technique** : les traitements sans appelant lisent `invitation` par les politiques `<table>_technique` (V22) ; ils ne sont pas concernés par `invitation_lecture` (à vérifier dans la migration, tâche 2.1).

## Impact

- **Composants** (noms de arc42 §5) : Ollama, modèle d'IA local, et Quarkus Backend (réseaux Compose) ; PostgreSQL (politique RLS de `invitation`, module `Workspace`) ; Client desktop Electron (ouverture des liens et de l'autorisation OIDC).
- **Contrats d'interface** : aucun contrat REST, MCP ni IPC ; le comportement du client desktop change (NOT-10, **BREAKING**).
- **Données et persistance** : une migration Flyway (politique `invitation_lecture` et fonction `argos_compte_visible`, aucune donnée modifiée), numéro à réserver au démarrage du développement : prochain numéro libre vérifié sur toutes les branches (`node .claude/scripts/numeros-libres.mjs`, changements actifs, arc42 §8.7).
- **Sécurité, confidentialité, droits** : le modèle local ne peut plus exfiltrer de données ; un membre non administrateur ne lit plus les adresses invitées ; le desktop n'ouvre plus d'adresse `http` distante.
- **Exploitation et observabilité** : nouvelle procédure de téléchargement du modèle ; la mise à jour d'un modèle suit la même procédure.
- **Documentation durable à mettre à jour** : fiches `exploitation-plateforme`, `comptes-acces`, `notifications-poste` ; D-11, D-12, arc42 §7 et §8.1 (inventaire des diagrammes inchangé) ; `/docs/deploiement/synology-et-pc.md` ; `.claude/rules/desktop-electron.md` ; `argos-desktop/README.md`.
- **ADR** : ADR-0029, ADR-0022 et ADR-0032 (Acceptés) appliqués ; ADR-0022 reçoit une note datée (précision de la Décision 4) ; aucun nouvel ADR.
- **Dépendances entre changements** : `corriger-documentation-securite-exploitation` (mêmes passages de documentation, à fusionner avant) ; `exiger-https-portail-distant` (émetteur HTTPS) ; `borner-listes-mcp-et-invitations` (liste des invitations).

## Conception requise

complète — sécurité (RLS, réseau des conteneurs, frontière du client desktop), migration et rupture de comportement du desktop.

## Questions ouvertes

Aucune : Q-1 et Q-2 sont tranchées par le porteur du projet le 2026-12-05.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Quand le client desktop refuse d'ouvrir un lien ou la page d'autorisation d'un émetteur `http` hors bouclage, l'utilisateur en est-il informé, et par quel message ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1] : oui, par un message explicite (par exemple « Lien non ouvert : seules les adresses https sont autorisées »), en plus de l'entrée du journal du processus principal (NOT-10-S6, NOT-10-S7 ; design.md D4) | porteur du projet |
| Q-2 | `argos_compte_visible` doit-elle encore rendre visibles aux membres d'un espace les auteurs des invitations de cet espace, alors que les membres non administrateurs ne lisent plus ces invitations ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05, Q-2] : non, le cas est retiré (moindre privilège) ; destinataire et administrateurs de l'espace les voient toujours (ACC-19-S5 ; design.md D2) | porteur du projet / sécurité |
