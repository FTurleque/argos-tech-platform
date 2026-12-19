---
id: ARCH-0061
title: "Client desktop Electron : emballage de l'IHM, adresses à l'exécution, distribution sans signature, annonce des versions"
domain: architecture
rules: false
---

# Client desktop Electron : emballage de l'IHM, adresses à l'exécution, distribution sans signature, annonce des versions

- **Statut** : Accepté
- **Date** : 2026-12-19
- **Décideurs** : porteur du projet (consolidation validée le 2026-12-19, sens des décisions inchangé) ; décisions d'origine : ADR-0022 (porteur du projet, acceptation du 2026-11-24), ADR-0042 (porteur du projet, 2026-11-27), ADR-0047 (porteur du projet, 2026-11-29), ADR-0048 (porteur du projet, 2026-11-29)
- **Remplace** : [ADR-0022](archive/0022-client-desktop-electron.md), [ADR-0042](archive/0042-distribution-et-mise-a-jour-du-client-desktop.md), [ADR-0047](archive/0047-adresses-du-client-desktop-resolues-a-l-execution.md), [ADR-0048](archive/0048-annonce-des-versions-du-client-desktop.md)
- **Remplacé par** : —

## Context

Le serveur ARGOS est la seule source de vérité : collecte, corrélation, autorisations (RBAC + RLS, [SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)) et audit restent côté Quarkus. L'IHM web est une SPA Vue.js 3 servie par le serveur ([GEN-0019](GEN-0019-stack-java17-quarkus-vue3-postgresql.md)). Le porteur du projet demande en plus une application desktop pour les postes de travail.

Besoins : recevoir les alertes critiques sans onglet de navigateur ouvert, disposer d'un point d'entrée permanent (icône de la zone de notification), ne pas maintenir deux interfaces. Il n'existe aucun canal Teams : les alertes partent par e-mail et vers le client desktop (arc42 [§9.3](../arc42/09-decisions.md#93-décisions-encore-à-formaliser-après-la-baseline-v24), point 7).

Le client est empaqueté par electron-builder (NSIS pour Windows, AppImage pour Linux). Constats d'audit : un installeur publié sans adresse de serveur vise `localhost` (AUD-DEP-29) ; sans `publisherName`, electron-updater ne vérifie qu'une empreinte SHA-512 lue dans le `latest*.yml` de la même release, ce qui garantit l'intégrité du transfert, pas l'authenticité (AUD-SEC-33, AUD-DEP-15) ; l'image Docker et l'installeur embarquent vue et vue-router (MIT), dont l'avis de licence doit être reproduit (AUD-DEP-19).

Contraintes : licences permissives ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)) ; la licence PolyForm Internal Use, non OSI, exclut les programmes gratuits de signature réservés à l'open source (SignPath Foundation) ; chaque utilisateur héberge son serveur ([GEN-0026](GEN-0026-hebergement-synology.md)), donc un installeur générique ne peut pas porter son adresse ; le preload est sandboxé et ne charge que le module `electron` ; macOS n'installe une mise à jour que d'une application signée.

### Critères de décision

1. Une seule base de code d'IHM pour le web et le desktop.
2. Notifications système natives et icône dans la zone de notification.
3. Rendu identique sur tous les postes ; aucun nouveau langage à maintenir.
4. Licence permissive.
5. Surface d'attaque maîtrisée : aucune capacité native non nécessaire exposée à l'IHM.
6. Authentification OIDC conforme à la RFC 8252 (code d'autorisation + PKCE).
7. Un installeur publié ne contient aucune adresse de serveur figée ; l'adresse utilisée par l'IHM et celle autorisée par la politique de sécurité du contenu sont la même valeur ; le pont reste limité à des valeurs simples, en lecture.
8. Aucune version n'est installée sur un poste sans le choix de l'utilisateur ; coût récurrent nul ; origine d'un installeur vérifiable avant installation ; aucun code cryptographique ni clé à maintenir dans le client.

### Alternatives

- **Tauri 2** — très léger (5,1 Mo mesurés, binaire Linux, IHM comprise, le 2026-11-15) mais couche Rust absente des compétences de l'équipe et rendu dépendant de la WebView du système. Prototype abandonné ; le porteur privilégie l'homogénéité du rendu.
- **Client JavaFX** — réécriture complète de l'IHM, deux interfaces à maintenir.
- **PWA installable** — notifications soumises au navigateur, pas d'icône permanente ; ne répond pas à la demande.
- **Adresses par appel IPC asynchrone** — rend asynchrone l'initialisation du client de l'API et de la session.
- **IHM construite pour un serveur donné** — un installeur publié vise `localhost` (AUD-DEP-29).
- **Mise à jour désactivée pour les emballages personnalisés** — prive ces postes des nouvelles versions.
- **Certificat auto-signé** — aucune confiance de Windows ou macOS hors d'un parc où la racine est déployée ; SmartScreen avertit toujours.
- **Certificat payant et `publisherName`** (Azure Artifact Signing, environ 10 $ par mois ; certificat OV, jusqu'à environ 400 € par an) — coût récurrent, sans effet sur l'AppImage.
- **Signature détachée des `latest*.yml` par une clé du mainteneur** — code de sécurité et clé à maintenir.
- **Téléchargement et installation automatiques** — sans signature, un fichier remplacé dans la release avec son empreinte serait installé.
- **Suppression de la recherche de version** — l'utilisateur n'est plus averti.
- **Serveur HTTP auto-hébergé comme canal (fournisseur `generic`)** — publication manuelle, serveur exposé à maintenir.

## Decision

Electron emballe l'IHM ; les adresses sont résolues à l'exécution ; les installeurs ne sont pas signés ; le client annonce les nouvelles versions sans les installer.

1. **Emballage.** Le module `argos-desktop/` emballe le build de `argos-ui/` avec Electron. Aucune logique métier n'est ajoutée côté desktop.
2. **Serveur requis.** Le desktop ne contient ni base de données ni serveur embarqué : il exige un serveur ARGOS joignable.
3. **Sécurité Electron.** `contextIsolation` et `sandbox` sont actifs, `nodeIntegration` est absent. L'IHM est servie par le protocole interne `app://argos`, avec une politique de sécurité du contenu qui n'autorise que le serveur ARGOS. Navigation et ouverture de fenêtres sont bloquées ; une seule instance tourne. Le serveur autorise l'origine `app://argos` dans sa configuration CORS.
4. **Pont `window.argosDesktop`.** L'IHM ne voit que ce pont, limité à des valeurs simples : notifications, plateforme, adresses du serveur et de l'émetteur OIDC (lecture seule), compteur de la zone de notification, réglages du poste, préparation puis autorisation de la connexion OIDC, thème d'affichage du compte (`setTheme`, canal `argos:theme`, une des valeurs `SYSTEME`, `CLAIR` ou `SOMBRE`, vérifiée par le processus principal). Aucun jeton ne le traverse.
5. **Liens externes.** Un lien ne s'ouvre dans le navigateur du système que s'il est en `https`, ou en `http` sans identifiants d'hôte exactement `localhost`, `127.0.0.1` ou `[::1]`. Un lien refusé n'ouvre rien, s'écrit au journal du processus principal (schéma et hôte seulement) et s'affiche à l'utilisateur dans une boîte de message. La page d'autorisation OIDC suit la même règle : un émetteur `http` hors bouclage ne permet pas la connexion (NOT-10, fiche [`notifications-poste`](../../specifications/notifications-poste.md)).
6. **Authentification.** OIDC code d'autorisation + PKCE, par le navigateur du système et une redirection locale (RFC 8252). Les jetons vivent en mémoire seulement ([SEC-0057](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)) ; le magasin sécurisé du système (`safeStorage`) n'est pas utilisé.
7. **Adresses résolues à l'exécution.** Le processus principal résout l'adresse du serveur et l'émetteur OIDC, pour chacun : variable du poste (`ARGOS_API_URL`, `ARGOS_OIDC_URL`), puis champ `argos` du `package.json` emballé, puis réglage conservé dans `reglages-poste.json`, puis défaut du poste de développement. Une valeur qui n'est pas une URL `http(s)` est ignorée et journalisée ; l'adresse retenue et sa source sont journalisées au démarrage (`argos-desktop/src/reglages-emballes.js`).
8. **Adresses d'un emballage.** Elles sont recopiées dans `reglages-poste.json` au premier démarrage, pour survivre à une version publiée sans adresse. L'IHM ne peut pas les modifier.
9. **Transmission à l'IHM.** Les deux adresses sont transmises à la page par ses arguments de lancement et exposées par le preload sous `window.argosDesktop.serveur` (`apiUrl`, `oidcUrl`), objet gelé de deux chaînes. La politique de sécurité du contenu est construite avec les mêmes valeurs. Dans le desktop, le client de l'API de l'IHM préfère l'adresse du pont à `VITE_ARGOS_API_URL`. Hors du desktop, l'adresse est fixée au build de l'IHM (`VITE_ARGOS_API_URL`) ; l'adresse du serveur local de développement n'existe que dans un build de développement, et un build de production sans variable vise l'origine de la page.
10. **Publication.** Une étiquette `desktop-v<version>`, égale à la version de `argos-desktop/package.json`, déclenche `.github/workflows/publication-desktop.yml`. Le workflow construit l'IHM sans adresse de serveur et vérifie qu'aucune adresse de serveur local n'y est figée (`scripts/verifier-adresses-figees.mjs`). Il construit les installeurs Windows (NSIS) et Linux (AppImage), puis dépose dans une release brouillon de même étiquette (préfixe `desktop-v` de la configuration de publication d'electron-builder) les installeurs, leurs fichiers `latest*.yml`, leurs empreintes SHA-256 et une attestation de provenance (`actions/attest-build-provenance`). La release n'est publiée, comme dernière version, qu'une fois tous ses fichiers déposés. La publication est gardée par la CI, limitée aux commits de `main` et soumise à l'approbation du mainteneur (arc42 §8.11). electron-updater lit la dernière release publiée du dépôt : aucune autre release du dépôt n'est marquée « dernière version ». Sous macOS, aucun installeur n'est publié.
11. **Aucune signature.** Aucun certificat de signature de code n'est acquis ; les installeurs ne sont pas signés et le workflow de publication ne détient aucun secret de signature. L'adoption d'un certificat demande un nouvel ADR.
12. **Annonce des versions.** Le client empaqueté (Windows et Linux) cherche une nouvelle version au démarrage par electron-updater (MIT), sans la télécharger ni l'installer (`autoDownload` et `autoInstallOnAppQuit` à faux). Une version plus récente est annoncée par une notification qui ouvre, dans le navigateur, la page de sa release ; le client construit cette adresse à partir du dépôt de publication et de la version, et n'ouvre aucun lien lu dans le flux de mise à jour (`argos-desktop/src/mise-a-jour.js`). `ARGOS_MISE_A_JOUR=off` désactive la recherche ; sous macOS, aucune version n'est recherchée.
13. **Restriction d'usage (AUD-DEP-15).** Le client est distribué non signé. L'avertissement SmartScreen à l'installation et la vérification par `gh attestation verify <fichier> --repo FTurleque/argos-tech-platform` sont documentés dans le guide de déploiement, le README de `argos-desktop/` et les notes de chaque release.
14. **Licences livrées.** Les dépendances npm livrées (IHM et desktop) sont inventoriées par `scripts/verifier-licences-npm.mjs` : une licence hors de la liste admise fait échouer le build de l'image, la CI et la publication. L'avis produit, avec le texte de licence de chaque dépendance, est livré dans l'image (`/opt/argos/licenses/THIRD-PARTY-npm.txt`) et dans l'installeur (ressources `licences/`).

Hors périmètre : l'analyse locale des dépendances présentes sur les postes (cas Shai-Hulud, dossier v2.4 §A.2). Elle demanderait un accès au système de fichiers et une revue RSSI / DPO (pas d'évaluation individuelle, consentement) ; elle fait l'objet d'un ADR distinct si elle est retenue.

## Do's and Don'ts

### Do
- Garder `contextIsolation` et `sandbox` actifs et `nodeIntegration` absent ; n'exposer à l'IHM que le pont `window.argosDesktop`.
- Résoudre l'adresse du serveur et l'émetteur OIDC dans le processus principal et construire la politique de sécurité du contenu avec les mêmes valeurs.
- Construire l'IHM publiée sans adresse de serveur ; faire échouer la publication quand une adresse locale y est figée.
- Annoncer une nouvelle version par une notification qui ouvre la page de sa release, adresse construite par le client.
- Publier les installeurs avec leurs empreintes SHA-256 et une attestation de provenance, après approbation du mainteneur, depuis un commit de `main`.
- Documenter l'avertissement SmartScreen et `gh attestation verify` dans le guide de déploiement, le README du desktop et les notes de release.

### Don't
- Ne pas ajouter de logique métier, de base de données ni de serveur embarqué au desktop.
- Ne pas faire traverser un jeton par le pont ; ne pas conserver de jeton hors de la mémoire.
- Ne pas laisser l'IHM modifier les adresses d'un emballage.
- Ne pas télécharger ni installer une version automatiquement (`autoDownload` et `autoInstallOnAppQuit` restent à faux) ; ne pas ouvrir un lien lu dans le flux de mise à jour.
- Ne pas ouvrir un lien externe `http` hors bouclage, ni un lien avec identifiants d'hôte.
- Ne pas acquérir de certificat de signature de code ni placer de secret de signature dans le workflow sans nouvel ADR.
- Ne pas marquer une autre release du dépôt « dernière version ».

## Consequences

### Positive
- Une seule IHM pour le web et le desktop ; rendu identique sur tous les postes ; aucun nouveau langage dans l'équipe.
- Alertes critiques visibles sur le poste, indépendamment du navigateur.
- Un même installeur sert tous les serveurs ; un poste emballé garde son serveur après une mise à jour ; l'IHM et la politique de sécurité du contenu ne peuvent pas diverger.
- Un fichier remplacé dans une release ne peut pas être installé à l'insu de l'utilisateur ; aucune dépense ni clé à gérer ; l'origine d'un installeur se vérifie par `gh attestation verify`.
- Les obligations des licences MIT (vue, vue-router) et OFL (polices) sont remplies dans l'image et l'installeur.

### Negative
- Installeur et mémoire nettement plus lourds qu'avec Tauri.
- Suivi des versions d'Electron (correctifs Chromium) à intégrer à la veille d'ARGOS elle-même.
- Un livrable de plus à construire, distribuer et annoncer ; la distribution dépend de GitHub.
- Un installeur publié installé sans variable ni emballage vise le serveur local de développement ; aucun écran de saisie de l'adresse n'existe.
- Le pont expose plusieurs valeurs en lecture (dont les deux adresses).
- Avertissement SmartScreen à chaque installation.
- Pas de mise à jour automatique ni d'annonce sous macOS.

### Risks
- Des postes peuvent rester en retard : l'annonce revient à chaque démarrage tant que la version est en retard.
- L'utilisateur peut s'habituer à passer outre l'avertissement SmartScreen.
- Chaque version livrée embarque un Chromium à maintenir à jour ; la surface d'attaque s'élargit si les règles de sécurité d'Electron ne sont pas appliquées.

### Réversibilité
L'IHM ne dépend pas d'Electron : un autre emballage ne toucherait que `argos-desktop/`. L'adoption d'un certificat de signature passe par un nouvel ADR.

## Mise en œuvre

Code : `argos-desktop/src/` (`reglages-emballes.js`, `preferences.js`, `fenetre.js`, `preload.js`, `main.js`, `mise-a-jour.js`), `argos-ui/src/api/adresse-serveur.ts`, `argos-ui/src/api/client.ts`, `argos-desktop/package.json` (`build.publish`). Exigences : NOT-01 à NOT-08 et NOT-10 (`/openspec/specs/notifications-poste/spec.md`).

## Compliance and Enforcement

### Automated Enforcement
- `npm --prefix argos-desktop run check` (`check:syntax`, `typecheck`, `npm test` = `node --test "test/*.test.js"`), exécuté par le job `desktop` de `.github/workflows/integration-continue.yml` et par le job `verifications` de `publication-desktop.yml`. Tests cités par les exigences : `argos-desktop/test/reglages-emballes.test.js`, `preferences.test.js`, `preload.test.js`, `fenetre.test.js`, `main.test.js` (NOT-07-S1 à S3), `mise-a-jour.test.js` et `main.test.js` (NOT-08-S1 à S3), `ui-protocol.test.js` (politique de sécurité du contenu) ; `fenetre.test.js` fixe `contextIsolation`, `nodeIntegration` et `sandbox`.
- Tests de l'IHM : `argos-ui/tests/adresse-serveur.test.mjs`, `argos-ui/tests/bundle.test.mjs` (NOT-07-S4).
- `scripts/verifier-adresses-figees.mjs` (test `scripts/verifier-adresses-figees.test.mjs`) : étape du job `construction` de `publication-desktop.yml` et de l'intégration continue quand les manifestes npm du desktop changent.
- `scripts/verifier-licences-npm.mjs` (test `scripts/verifier-licences-npm.test.mjs`) : jobs d'intégration continue de l'IHM et du desktop, `Dockerfile`, publication.
- `publication-desktop.yml` : étiquette égale à la version de `argos-desktop/package.json`, commit étiqueté présent sur `main`, job `publication` rattaché à l'environnement `publication-desktop` à approbation obligatoire.
- CORS : `quarkus.http.cors.origins` dans `argos-server/src/main/resources/application.properties` ; aucun test dédié ne le fixe.
- Aucun contrôle automatique : liens externes (NOT-10) au-delà des tests du desktop ci-dessus, absence de secret de signature, documentation de la restriction d'usage.

### Manual Enforcement
- La revue vérifie qu'aucune capacité native nouvelle n'est exposée par le pont et qu'aucun jeton ne le traverse.
- La revue vérifie qu'un changement de `mise-a-jour.js` ne télécharge ni n'installe rien et n'ouvre aucun lien du flux de mise à jour.
- La revue vérifie que la documentation de déploiement, le README du desktop et les notes de release portent l'avertissement SmartScreen et la commande `gh attestation verify`.
- Recette : poste emballé pour une autre adresse, conservé après la mise à jour depuis une release publiée ; première release `desktop-v*` avec attestation vérifiée et nouvelle version annoncée sans téléchargement ; mesure de l'installeur et de la mémoire au repos sur un poste Windows ; revue selon la liste de contrôle officielle d'Electron.

## References

- Exigences : NOT-01 à NOT-08 et NOT-10, `/openspec/specs/notifications-poste/spec.md` ; constats AUD-DEP-15, AUD-DEP-19, AUD-DEP-29, AUD-SEC-33
- Changements OpenSpec : `notifier-sur-le-poste` ([proposal](/openspec/changes/archive/2026-11-20-notifier-sur-le-poste/proposal.md)), `securiser-publication-desktop` ([design](/openspec/changes/archive/2026-12-10-securiser-publication-desktop/design.md), DC-1 et DC-2)
- Vues arc42 : §5.1 (C4 Container), §7 (déploiement), §8.11
- ADR liés : [SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md), [SEC-0057](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md), [GEN-0019](GEN-0019-stack-java17-quarkus-vue3-postgresql.md), [GEN-0026](GEN-0026-hebergement-synology.md), [GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)
- Remplace : [ADR-0022](archive/0022-client-desktop-electron.md), [ADR-0042](archive/0042-distribution-et-mise-a-jour-du-client-desktop.md), [ADR-0047](archive/0047-adresses-du-client-desktop-resolues-a-l-execution.md), [ADR-0048](archive/0048-annonce-des-versions-du-client-desktop.md) · Remplacé par : —
