# Conception : durcir les permissions et les fusibles du client desktop

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — frontière de sécurité du client desktop et chaîne de publication ; aucune donnée, aucun contrat, aucun cycle de vie.

## Contexte technique

- Le processus principal branche un seul gestionnaire de permissions, sur les demandes : `session.defaultSession.setPermissionRequestHandler(gestionnairePermissions)`, dans `app.whenReady()` avant l'enregistrement du protocole `app://argos` et la création de la fenêtre [EXISTANT — `argos-desktop/src/main.js:417-428`].
- La règle tient dans `fenetre.js` : l'ensemble `PERMISSIONS_ACCEPTEES` ne contient que `notifications`, `permissionAccordee(permission)` en teste l'appartenance et `gestionnairePermissions` transmet sa réponse au rappel d'Electron [EXISTANT — `argos-desktop/src/fenetre.js:13`, `:94-96`, `:237-245`].
- Les tests couvrent la règle et le gestionnaire de demandes : `argos-desktop/test/fenetre.test.js:96-107` et, à travers `main.js` chargé sur un double d'Electron, `argos-desktop/test/main.test.js:21-26` et `:133-140` ; le double n'offre que `setPermissionRequestHandler` [EXISTANT — `argos-desktop/test/electron-principal-factice.js:166-170`].
- L'empaquetage (bloc `build` d'`argos-desktop/package.json:24-73`) ne déclare aucun fusible ; electron-builder 26.18.1 accepte la propriété `electronFuses` et la traduit en options `FuseV1Options` de `@electron/fuses` 1.8.0, appliquées au binaire de chaque cible avant la création de l'installeur [EXISTANT — `argos-desktop/package-lock.json` ; `app-builder-lib/out/platformPackager.js` du paquet installé ; documentation d'electron-builder, « Adding Electron Fuses »].
- La publication construit les installeurs par `node node_modules/electron-builder/cli.js "$CIBLE" --publish never` dans le job `construction`, sans droit d'écriture, puis seul le job `publication` crée la release après approbation [EXISTANT — `.github/workflows/publication-desktop.yml:83-146`, `:147-184`].
- Les tests `node --test` ne lancent aucun binaire Electron et l'E2E lance le binaire non empaqueté du paquet `electron` : aucun d'eux ne voit les fusibles d'un binaire construit [EXISTANT — `.claude/rules/desktop-electron.md` (« Code ») ; `e2e/support/electron.ts:235-237`].

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| NOT-11 | D1, D2, D3 ; Sécurité et isolation ; Stratégie de vérification | DC-1, DC-2, DC-3 |

## Vues du changement

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Composants | flowchart (composants, stéréotypes C4) | Non applicable — niveau « allégée » ; le gestionnaire s'ajoute dans `fenetre.js` et `main.js`, déjà situés par D-31, sans composant ni dépendance de plus | | | | |
| Séquence nominale et refus | sequenceDiagram (UML) | DC-2, « Traitements et interactions » | Que répond le client à une vérification ou à une demande de permission ? | Client desktop, IHM | NOT-11 (S1 à S3) | DF-NOT-n, numéro suivant libre de la fiche `/docs/specifications/notifications-poste.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | DC-1, « Traitements et interactions » | Où les fusibles sont-ils posés et où leur état est-il prouvé ? | Exploitation et livraison, Client desktop | NOT-11 (S4, S5) | DF-NOT-n, numéro suivant libre de la même fiche |
| Activité ou décision | flowchart (activité) | DC-3, « Règles de décision » | Comment `verifier-fusibles.mjs` décide-t-il de son code de sortie ? | Client desktop (script d'empaquetage) | NOT-11 (S4, S5) | DF-NOT-n, numéro suivant libre de la même fiche |
| Domaine | classDiagram (UML) | Non applicable — aucun type, port ni record public ; un ensemble `PERMISSIONS_ACCEPTEES` et deux fonctions | | | | |
| États | stateDiagram-v2 (UML) | Non applicable — aucun cycle de vie ni statut | | | | |
| Persistance | erDiagram (entité-relation) | Non applicable — aucune table, colonne ni contrainte | | | | |
| Paquets | flowchart (paquets) | Non applicable — aucun module du serveur touché, `ALLOWED` inchangé | | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable — ni acteur, ni écran, ni route, ni outil MCP | | | | |
| Déploiement | flowchart (déploiement, stéréotypes C4) | Non applicable — ni conteneur, ni réseau, ni volume, ni port | | | | |
| Contexte externe | flowchart (contexte, stéréotypes C4) | Non applicable — aucun système externe de plus ; GitHub Releases reste celui de D-32 | | | | |

## Objectifs et non-objectifs

**Objectifs :**
- Une seule règle de permission, appliquée aux demandes et aux vérifications.
- Un binaire publié qui n'accepte ni `ELECTRON_RUN_AS_NODE`, ni `NODE_OPTIONS`, ni les arguments d'inspection, prouvé sur le binaire construit.
- Une nouvelle version publiée qui porte ce durcissement [DÉCISION — porteur du projet, 2026-12-15].

**Non-objectifs :**
- Filtrer les permissions par origine (proposal.md, « Exclu »).
- Activer d'autres fusibles, dont la validation d'intégrité de l'asar et le chargement depuis l'asar seul [DÉCISION — porteur du projet, 2026-12-15, Q-2].
- Modifier le binaire de développement (`npm run dev`, `npm start`) ou celui de l'E2E : les fusibles ne s'appliquent qu'à l'empaquetage.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Client desktop Electron — processus principal (`main.js`, `fenetre.js`) | brancher le gestionnaire de vérification sur la session par défaut, avec la règle `permissionAccordee` | lire le contenu web appelant pour décider ; accorder une permission autre que `notifications` | modifié |
| Client desktop Electron — empaquetage (bloc `build`) | déclarer les trois fusibles désactivés | désactiver un fusible dont le client a besoin | modifié |
| Chaîne de publication du client desktop (`publication-desktop.yml`) | lire les fusibles du binaire construit, échouer avant la release si l'un reste actif | publier un binaire non contrôlé | modifié |

## Modèle de domaine et invariants

Non applicable — aucun modèle métier. Invariants testables :

- **INV-1** : pour tout type de permission `permission`, la réponse du gestionnaire de vérification égale `permissionAccordee(permission)`, quels que soient le contenu web (nul compris), l'origine et les détails transmis.
- **INV-2** : le binaire de chaque cible publiée porte `RunAsNode`, `EnableNodeOptionsEnvironmentVariable` et `EnableNodeCliInspectArguments` à l'état désactivé.

## Traitements et interactions

### DC-1 — Fusibles déclarés, appliqués et contrôlés à la publication

Question : où les fusibles sont-ils posés et où leur état est-il prouvé ?

Type : sequenceDiagram (UML) · Portée : existant (`.github/workflows/publication-desktop.yml`, job `construction`) · Exigences : NOT-11 (S4, S5)

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Etiquette as Étiquette desktop-v version
    participant Construction as Job construction
    participant Builder as electron-builder
    participant Controle as Lecture des fusibles
    participant Publication as Job publication
    Etiquette->>Construction: déclenche après les vérifications
    Construction->>Builder: construit la cible, publish never
    Builder->>Builder: applique electronFuses au binaire de la cible
    Builder-->>Construction: binaire décompressé et installeur
    Construction->>Controle: lit les fusibles du binaire décompressé
    alt un des trois fusibles actif ou illisible
        Controle-->>Construction: échec nommant le fusible
        Construction-->>Etiquette: job en échec, aucune release
    else trois fusibles désactivés
        Controle-->>Construction: succès
        Construction->>Publication: artefacts téléversés
        Publication->>Publication: approbation du mainteneur, release publiée
    end
```

Le contrôle porte sur le binaire décompressé (`release/<cible>-unpacked/`) dont l'installeur est tiré ; il s'exécute dans le job `construction`, en lecture seule, avant l'empreinte SHA-256 et le téléversement : un échec empêche toute release (NOT-11-S5), comme les gardes de NOT-09.

### DC-2 — Que répond le client à une vérification ou à une demande de permission ?

Type : sequenceDiagram (UML) · Portée : existant (`argos-desktop/src/main.js`, `argos-desktop/src/fenetre.js`) · Exigences : NOT-11 (S1 à S3)

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    autonumber
    participant Page as IHM, page app://argos
    participant Session as session.defaultSession
    participant Verif as verificationPermission
    participant Demande as gestionnairePermissions
    participant Regle as permissionAccordee
    Page->>Session: consulte l'état d'une permission
    Session->>Verif: contenu web ou null, permission
    Verif->>Regle: permission
    alt permission notifications
        Regle-->>Verif: true
        Verif-->>Session: true
        Session-->>Page: accordée
    else autre type, type inconnu ou chaîne vide
        Regle-->>Verif: false
        Verif-->>Session: false
        Session-->>Page: refusée
    end
    Page->>Session: demande une permission
    Session->>Demande: contenu web, permission, rappel
    Demande->>Regle: permission
    Regle-->>Demande: même réponse que la vérification
    Demande-->>Session: rappel avec la réponse
    Session-->>Page: accordée ou refusée
```

Les deux gestionnaires sont branchés par `main.js` sur `session.defaultSession` avant la création de la fenêtre, et tous deux rendent `permissionAccordee(permission)`, qui teste l'appartenance à `PERMISSIONS_ACCEPTEES` (INV-1). Ni le contenu web, ni l'origine, ni les détails ne sont lus : une vérification sans contenu web reçoit la même réponse. Le diagramme ne montre pas les notifications elles-mêmes, qui passent par le pont du préchargement (DF-NOT-1).

## Règles de décision

### DC-3 — Comment `verifier-fusibles.mjs` décide-t-il de son code de sortie ?

Type : flowchart (activité) · Portée : existant (`argos-desktop/scripts/verifier-fusibles.mjs`) · Exigences : NOT-11 (S4, S5)

```mermaid
flowchart TB
    debut(["node scripts/verifier-fusibles.mjs binaire…"]) --> donne{"Un binaire donné ?"}
    donne -->|non| usage(["Code 2, rappel de l'usage"])
    donne -->|oui| lecture["getCurrentFuseWire<br/>de chaque binaire"]
    lecture --> lisible{"Fil lu, et porteur<br/>des trois fusibles ?"}
    lisible -->|non| illisible["Écart : fusibles illisibles"]
    lisible -->|oui| etat{"Les trois fusibles<br/>désactivés ?"}
    etat -->|non| actif["Écart : fusible actif<br/>ou dans un état inattendu"]
    etat -->|oui| conforme["Binaire conforme, aucune ligne"]
    illisible --> bilan{"Au moins un écart ?"}
    actif --> bilan
    conforme --> bilan
    bilan -->|oui| echec(["Code 1, une ligne par écart<br/>nommant le binaire"])
    bilan -->|non| succes(["Code 0, sans sortie"])
```

Les trois fusibles sont ceux de `FUSIBLES_A_DESACTIVER` : `RunAsNode`, `EnableNodeOptionsEnvironmentVariable` et `EnableNodeCliInspectArguments`. Un fil illisible (sentinelle absente, fil trop court) échoue comme un fusible actif : le contrôle ne réussit jamais faute d'avoir lu. Le job `construction` (DC-1) et le job `desktop` de l'intégration continue lancent ce script sur le binaire décompressé de leur cible.

## États et transitions

Non applicable — aucun cycle de vie introduit.

## Contrats d'interface

Non applicable — ni IPC, ni REST, ni MCP. La signature du gestionnaire suit `session.setPermissionCheckHandler` d'Electron : `(webContents | null, permission, requestingOrigin, details) => boolean`.

## Persistance et intégrité

Non applicable — aucune donnée.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

- La page ne peut obtenir aucune permission autre que `notifications`, ni par demande ni par vérification (API qui consultent l'état sans demander, par exemple `navigator.permissions.query` ou l'énumération des périphériques) [PROPOSITION — NOT-11-S1 à S3].
- Le binaire installé ne sert plus d'interpréteur Node.js (`ELECTRON_RUN_AS_NODE`), n'accepte pas d'options d'exécution injectées par l'environnement (`NODE_OPTIONS`, `NODE_EXTRA_CA_CERTS`) et n'ouvre pas d'inspecteur (`--inspect`, `SIGUSR1`) : un tiers qui peut lancer le client sur le poste ne s'en sert pas pour exécuter du code sous son nom [PROPOSITION — NOT-11-S4, S6].
- Les protections en place restent : `contextIsolation`, `sandbox`, sans `nodeIntegration`, navigation filtrée, CSP de `app://argos`, canaux IPC gardés par l'émetteur (`.claude/rules/desktop-electron.md`, « Frontière de sécurité ») [EXISTANT].

## Gestion des erreurs et reprise

- Un type de permission inconnu d'Electron ou ajouté par une version future est refusé (refus par défaut de `permissionAccordee`) [PROPOSITION — NOT-11-S3].
- Un binaire dont les fusibles sont illisibles (sentinelle absente) fait échouer le contrôle de publication, comme un fusible actif [PROPOSITION — D2].

## Observabilité

Aucune journalisation ajoutée : un refus de vérification est silencieux pour la page (réponse « refusée »), comme un refus de demande. Le contrôle de publication écrit dans le journal du job le fusible et la cible en cause.

## Performance et stratégie de mesure

Non applicable — réponse synchrone en mémoire ; aucune cible chiffrée.

## Compatibilité, migration et retour arrière

- Postes installés : la nouvelle version est annoncée par le client en place (NOT-08) ; l'utilisateur l'installe après vérification de l'attestation (ARCH-0061). Aucune migration de réglage.
- Développement et E2E : inchangés (binaire non empaqueté).
- `NODE_EXTRA_CA_CERTS` : sans effet sur le client publié. Le processus principal ne fait aucun appel TLS par Node.js (electron-updater passe par `electron.net`, pile réseau de Chromium et magasin de certificats du système) : aucun poste n'en dépend [EXISTANT — `argos-desktop/src/main.js:9-34` ; `electron-updater/out/electronHttpExecutor.js:54`].
- Retour arrière : retirer `electronFuses` et le contrôle de publication, puis publier une version ; le gestionnaire de vérification se retire seul sans effet de bord.

## Décisions, alternatives et compromis

### D1 — Gestionnaire de vérification fondé sur la règle des demandes

- **Statut** : [PROPOSITION]
- **Choix** : une fonction `verificationPermission(_webContents, permission)` (nom à fixer à l'implémentation) dans `fenetre.js`, qui rend `permissionAccordee(permission)` ; `main.js` la branche par `session.defaultSession.setPermissionCheckHandler`, à côté du gestionnaire de demandes, avant la création de la fenêtre.
- **Justification** : une seule règle, un seul ensemble `PERMISSIONS_ACCEPTEES` ; le contenu web peut être nul et n'est pas lu (INV-1).
- **Alternatives écartées** : filtrer aussi par `requestingOrigin` — seule l'IHM est chargée, la navigation est bornée, et le gestionnaire de demandes n'en tient pas compte ; deux règles divergeraient.
- **Compromis** : une IHM qui consulterait un jour une autre permission (presse-papiers) la verrait refusée ; aucune ne le fait (`argos-ui/src` n'emploie ni presse-papiers, ni plein écran, ni géolocalisation, relevé du 2026-12-15).
- **ADR** : non — application de la Décision 4 d'ADR-0022.

### D2 — Fusibles déclarés par `electronFuses`, prouvés sur le binaire construit

- **Statut** : [PROPOSITION]
- **Choix** : `build.electronFuses` d'`argos-desktop/package.json` porte `runAsNode: false`, `enableNodeOptionsEnvironmentVariable: false`, `enableNodeCliInspectArguments: false` ; un test `node --test` vérifie cette configuration ; un script `verifier-fusibles.mjs` (nouveau script sous `argos-desktop/scripts/`) lit les fusibles d'un binaire (`getCurrentFuseWire` de `@electron/fuses`) et sort en erreur si l'un des trois est actif ou illisible ; le job `construction` le lance sur le binaire décompressé de sa cible. `@electron/fuses` (MIT), déjà présent par electron-builder, devient une dépendance de développement à la version du verrou.
- **Justification** : la propriété est la voie documentée par electron-builder ; le test de configuration échoue avant la correction ; seule la lecture du binaire prouve NOT-11-S4 et garde la publication (S5).
- **Alternatives écartées** : crochet `afterPack` appelant `flipFuses` — plus de code pour le même effet ; lire la sentinelle des fusibles à la main dans le binaire — réimplémente `@electron/fuses` ; importer `@electron/fuses` sans le déclarer — dépendance transitive fragile.
- **Compromis** : une dépendance de développement de plus (licence permissive, gratuite) ; le contrôle s'exécute à la publication (Windows, Linux), dans le job `desktop` de l'intégration continue sur le binaire Linux quand les manifestes du desktop changent (le job construit alors l'installeur Linux), et en local après `npm run dist` ; il ne s'exécute pas sur Windows dans l'intégration continue.
- **ADR** : non — décision locale d'empaquetage (ARCH-0061 inchangé).

### D3 — Nouvelle version publiée par la chaîne existante

- **Statut** : [DÉCISION — porteur du projet, 2026-12-15]
- **Choix** : après la fusion, un commit de version (`argos-desktop/package.json` et `package-lock.json`, comme `f78bd70a` pour la 0.4.0), une pull request, puis l'étiquette `desktop-v<version>` sur le commit de `main` et l'approbation du mainteneur ; enfin la documentation des versions publiées (comme `ae084c49`). Numéro : `0.4.1` si seul ce changement touche le client et l'IHM embarquée depuis la 0.4.0, sinon `0.5.0`, constaté à la publication [DÉCISION — porteur du projet, 2026-12-15, Q-1].
- **Justification** : NOT-09 et ARCH-0061 s'appliquent sans changement.
- **Alternatives écartées** : attendre une version porteuse de fonctionnalités — écarté par la décision du porteur.
- **Compromis** : les postes restent sur l'ancienne version jusqu'à l'installation volontaire (ARCH-0061).
- **ADR** : non.

## Risques

- Une mise à jour d'electron-builder qui changerait le nom de la propriété ou des options → le test de configuration et le contrôle du binaire échouent à la publication suivante, aucune release silencieusement non durcie.
- Un besoin futur de `child_process.fork` dans le processus principal → impossible avec `RunAsNode` désactivé ; passer par `utilityProcess` (documentation d'Electron).

## Écarts code / tests / specs / documentation

- La fiche `notifications-poste` ne cite pas la release `desktop-v0.4.0` dans la règle de NOT-09 (proposal.md, « Écarts constatés ») : corrigé avec la nouvelle version (tâche 4.3).

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| NOT-11-S1 | unitaire (`fenetre.js`) et intégration simulée (`main.js` sur double d'Electron) | `argos-desktop/test/fenetre.test.js`, `argos-desktop/test/main.test.js` | à écrire |
| NOT-11-S2 | unitaire et intégration simulée | mêmes fichiers | à écrire |
| NOT-11-S3 | unitaire | `argos-desktop/test/fenetre.test.js` (contenu web nul, type inconnu, chaîne vide) | à écrire |
| NOT-11-S4 | configuration et binaire | test de `build.electronFuses` ; `verifier-fusibles.mjs` sur `release/win-unpacked` (poste Windows) et dans le job `construction` (Windows, Linux) | à écrire |
| NOT-11-S5 | script et workflow | tests `node --test` du script sur des binaires factices (sentinelle et fil de fusibles) ; étape du job `construction` | à écrire |
| NOT-11-S6 | recette sur poste | client installé depuis l'installeur publié : trois lancements consignés | à faire |

## Documentation durable impactée

- `/docs/specifications/notifications-poste.md` : règle, droits d'accès, traçabilité NOT-11, versions publiées.
- `.claude/rules/desktop-electron.md` (« Frontière de sécurité », « Publication »), `argos-desktop/README.md`.
- arc42 §5.1 « Client desktop Electron » et §8.11 « Publication du client desktop » ; `/docs/user/deploiement/synology-et-pc.md` (publication, versions publiées).
- Diagrammes : DC-1, DC-2 et DC-3 rejoignent la fiche `/docs/specifications/notifications-poste.md` sous des identifiants DF-NOT-n, inscrits à l'inventaire de `/docs/specifications/README.md` (tâches 1.4, 2.7 et 2.8) ; D-31 et D-32 restent inchangés.

## Questions ouvertes

Aucune. Q-1 (numéro de version) et Q-2 (autres fusibles) ont leur réponse dans proposal.md, « Questions » [DÉCISION — porteur du projet, 2026-12-15].
