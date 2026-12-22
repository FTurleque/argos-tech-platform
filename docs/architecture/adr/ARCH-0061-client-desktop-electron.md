---
id: ARCH-0061
title: "Client desktop Electron : emballage de l'IHM, adresses à l'exécution, distribution sans signature, annonce des versions"
domain: architecture
rules: false
---

# Client desktop Electron : emballage de l'IHM, adresses à l'exécution, distribution sans signature, annonce des versions

## Context

Le porteur demande une application de poste : alertes critiques visibles sans onglet ouvert, icône permanente dans la zone de notification, et une seule IHM à maintenir. Le serveur reste la seule source de vérité pour la collecte, la corrélation, les autorisations et l'audit.

Contraintes :

- chaque utilisateur héberge son serveur ([GEN-0026](GEN-0026-hebergement-synology.md)) : un installeur commun ne peut pas porter son adresse, et un installeur publié sans adresse visait `localhost` (AUD-DEP-29) ;
- la licence PolyForm, non OSI, exclut les programmes gratuits de signature réservés à l'open source ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)) ;
- sans signature, la mise à jour automatique d'electron-updater ne contrôle qu'une empreinte lue dans la même release : elle garantit le transfert, pas l'origine (AUD-SEC-33, AUD-DEP-15) ;
- macOS n'installe une mise à jour que d'une application signée.

### Critères de décision

1. Une seule base de code d'IHM, rendue de la même façon sur tous les postes (critère décisif pour l'emballage).
2. Notifications natives et icône permanente ; aucun nouveau langage à maintenir.
3. Aucune capacité native inutile exposée à l'IHM.
4. Un même installeur pour tous les serveurs.
5. Aucune version installée sans le choix de l'utilisateur, coût récurrent nul, origine vérifiable (critère décisif pour la distribution).

### Alternatives

- **Tauri 2** — installeur très léger (5,1 Mo mesurés sous Linux le 2026-11-15), mais couche Rust absente des compétences et rendu lié à la WebView du système. Étudiée à l'époque (ADR-0022).
- **Client JavaFX** — seconde IHM complète. Étudiée à l'époque (ADR-0022).
- **PWA installable** — pas d'icône permanente, notifications soumises au navigateur. Étudiée à l'époque (ADR-0022).
- **IHM construite pour un serveur donné** — un installeur par instance. Étudiée à l'époque (ADR-0047).
- **Adresses par appel IPC asynchrone** — rend asynchrone l'initialisation de l'API et de la session. Étudiée à l'époque (ADR-0047).
- **Certificat payant** (environ 10 $ par mois à 400 € par an) — coût récurrent, sans effet sur l'AppImage. **Certificat auto-signé** — aucune confiance hors d'un parc géré. Étudiées à l'époque (ADR-0042).
- **Signature détachée par une clé du mainteneur** — code de sécurité et clé à maintenir. Étudiée à l'époque (ADR-0048).
- **Installation automatique des versions** — un fichier remplacé dans la release serait installé. Étudiée à l'époque (ADR-0048).

## Decision

**Statut : acceptée (2026-12-19).** Porteur du projet ; consolide ADR-0022 (2026-11-24), ADR-0042 (2026-11-27), ADR-0047 et ADR-0048 (2026-11-29).

Electron emballe l'IHM web : c'est l'option qui garde une seule IHM au rendu identique. Les installeurs ne sont pas signés, et le client annonce les versions sans les installer.

1. **Emballage.** `argos-desktop/` emballe le build d'`argos-ui/`, sans logique métier, base de données ni serveur embarqué. Il exige un serveur ARGOS joignable.
2. **Isolation.** `contextIsolation` et `sandbox` sont actifs, `nodeIntegration` absent. L'IHM est servie par `app://argos` sous une politique de sécurité du contenu limitée au serveur ARGOS et au fournisseur d'identité.
3. **Pont.** L'IHM ne voit que `window.argosDesktop`, limité à des valeurs simples. Aucun jeton ne le traverse.
4. **Liens externes.** Un lien ne s'ouvre dans le navigateur du système qu'en `https`, ou en `http` vers la boucle locale et sans identifiants. Un refus est affiché et journalisé.
5. **Connexion.** OIDC par le navigateur du système, avec retour sur la boucle locale ; jetons en mémoire ([SEC-0057](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)).
6. **Adresses à l'exécution.** Le processus principal résout l'adresse du serveur et celle de l'émetteur : variable du poste, puis emballage, puis réglage conservé, puis défaut de développement. La même valeur sert à l'IHM et à la politique de sécurité du contenu. L'adresse d'un emballage survit à une mise à jour et l'IHM ne peut pas la changer.
7. **Publication.** Une étiquette `desktop-v<version>` posée sur un commit de `main` construit les installeurs Windows et Linux, sans adresse de serveur, avec empreintes SHA-256 et attestation de provenance. La release est publiée après approbation du mainteneur. Aucun installeur macOS n'est publié.
8. **Aucune signature.** Ni certificat acquis, ni secret de signature dans le workflow. En adopter un demande un nouvel ADR.
9. **Annonce des versions.** Le client cherche une version au démarrage et l'annonce par une notification. Celle-ci ouvre la page de la release à une adresse que le client construit lui-même. Il ne télécharge ni n'installe rien.
10. **Licences.** L'installeur livre l'avis et le texte de licence de chaque dépendance npm.

Périmètre : `argos-desktop/` et sa publication. Hors périmètre : l'analyse des dépendances présentes sur un poste, qui demanderait un accès au système de fichiers et un autre ADR.

## Do's and Don'ts

### Do
- Ajouter une capacité au pont seulement si l'IHM en a besoin, sous forme de valeur simple et vérifiée.
- Faire échouer la publication quand une adresse locale est figée dans l'IHM.
- Documenter l'avertissement SmartScreen et `gh attestation verify` dans le guide, le README du desktop et les notes de release.

### Don't
- Ne pas passer `autoDownload` ou `autoInstallOnAppQuit` à vrai, ni ouvrir un lien lu dans le flux de mise à jour.
- Ne pas afficher une page tierce dans une fenêtre de l'application.
- Ne pas garder un jeton sur le disque, même dans `safeStorage`.
- Ne pas marquer une autre release du dépôt « dernière version » : electron-updater la lirait.

## Consequences

### Positive
- Une seule IHM ; alertes visibles sans navigateur ; un installeur pour tous les serveurs.
- L'adresse appelée et l'adresse autorisée ne peuvent pas diverger.
- Un fichier remplacé dans une release ne s'installe pas à l'insu de l'utilisateur, et son origine se vérifie sans dépense ni clé.

### Negative
- Installeur et mémoire bien plus lourds qu'avec Tauri ; Chromium à maintenir à jour.
- Avertissement SmartScreen à chaque installation ; distribution liée à GitHub.
- Installé sans variable ni emballage, le client vise un serveur local : aucun écran ne permet de saisir l'adresse.
- Ni mise à jour automatique, ni annonce sous macOS.

### Risks
- Un poste peut rester en retard : l'annonce revient à chaque démarrage.
- L'utilisateur peut s'habituer à passer l'avertissement SmartScreen. Une diffusion à des tiers rouvre la question de la signature.
- Une faille de Chromium touche chaque version livrée : la veille des dépendances couvre Electron.

### Réversibilité
L'IHM ne dépend pas d'Electron : un autre emballage ne remplace qu'`argos-desktop/`. Ajouter une signature ne change pas l'application, seulement sa publication.

## Compliance and Enforcement

### Automated Enforcement
- `npm --prefix argos-desktop run check`, dans l'intégration continue et la publication : isolation de la fenêtre (`fenetre.test.js`), pont (`preload.test.js`), adresses (`reglages-emballes.test.js`, `preferences.test.js`), politique de sécurité du contenu (`ui-protocol.test.js`), annonce sans installation (`mise-a-jour.test.js`, `main.test.js`).
- `argos-ui/tests/adresse-serveur.test.mjs`, `argos-ui/tests/bundle.test.mjs`, `scripts/verifier-adresses-figees.mjs` : aucune adresse figée dans l'IHM.
- `scripts/verifier-licences-npm.mjs` : licences livrées.
- `.github/workflows/publication-desktop.yml` : version, présence du commit sur `main`, fusibles d'Electron, environnement à approbation obligatoire.
- Aucun contrôle automatique de la configuration CORS du serveur, de l'absence de secret de signature ni de la documentation de l'avertissement SmartScreen.

### Manual Enforcement
- La revue suit la liste de contrôle de sécurité d'Electron.
- La revue vérifie qu'une capacité ajoutée au pont est nécessaire et qu'aucun jeton ne le traverse.
- La recette vérifie qu'un poste garde son adresse après une mise à jour et que l'attestation d'une release publiée est valide.

## References

- Changement OpenSpec : [`notifier-sur-le-poste`](/openspec/changes/archive/2026-11-20-notifier-sur-le-poste/proposal.md), [`securiser-publication-desktop`](/openspec/changes/archive/2026-12-10-securiser-publication-desktop/design.md) ; exigences NOT-01 à NOT-11 ([`notifications-poste`](../../specifications/notifications-poste.md))
- Vues arc42 : [§5.1 Client desktop](../arc42/05-vue-blocs.md#client-desktop-electron-arch-0061), [§8.11 Publication](../arc42/08-concepts-transverses.md#intégration-continue)
- Étude ou PR : [audit du 2026-11-21](../../project/audits/2026-11-21/findings.md)
- Remplace : [ADR-0022](../../project/history/adr/0022-client-desktop-electron.md), [ADR-0042](../../project/history/adr/0042-distribution-et-mise-a-jour-du-client-desktop.md), [ADR-0047](../../project/history/adr/0047-adresses-du-client-desktop-resolues-a-l-execution.md), [ADR-0048](../../project/history/adr/0048-annonce-des-versions-du-client-desktop.md) · Remplacé par : —
