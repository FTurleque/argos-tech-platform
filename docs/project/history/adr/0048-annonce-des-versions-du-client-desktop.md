---
id: ADR-0048
title: "Annoncer les nouvelles versions du client desktop sans les télécharger ni les installer"
domain: architecture
rules: false
---

# ADR-0048 — Annoncer les nouvelles versions du client desktop sans les télécharger ni les installer

> **Archivé le 2026-12-19** (consolidation du registre, changement `consolider-registre-adr`). Remplacé par [ARCH-0061](../../../architecture/adr/ARCH-0061-client-desktop-electron.md). Ce document est conservé pour l'historique ; Archgate ne le lit plus.

- **Statut** : Remplacé par ARCH-0061
- **Date** : 2026-11-29 (proposition et acceptation)
- **Décideurs** : porteur du projet (option tranchée le 2026-11-29, Q-1 de `securiser-publication-desktop` ; acceptation du 2026-11-29)
- **Remplace** : ADR-0042, en partie (décisions 2 et 3 : signature par secrets et mise à jour téléchargée puis installée)
- **Remplacé par** : [ARCH-0061](../../../architecture/adr/ARCH-0061-client-desktop-electron.md)

## Contexte

ADR-0042 (Accepté) distribue le client desktop par GitHub Releases et le met à jour par electron-updater, qui
télécharge la nouvelle version et l'installe à la fermeture. Les installeurs ne sont pas signés. Sans éditeur déclaré
(`publisherName`), electron-updater ne vérifie aucune signature : il contrôle seulement une empreinte SHA-512 lue dans
le fichier `latest*.yml` de la même release, ce qui garantit l'intégrité du transfert, pas l'authenticité. La phrase
d'ADR-0042 « une mise à jour altérée est refusée par le client (empreinte SHA-512) » est donc inexacte : un fichier
remplacé dans la release avec son empreinte est installé (constats AUD-SEC-33 et AUD-DEP-15 de l'audit du 2026-11-28).

Contraintes : coût récurrent nul (ADR-0042, critère 1) ; licence du dépôt non OSI, qui exclut les programmes gratuits de
signature réservés à l'open source (ADR-0042, contexte) ; une AppImage Linux n'est pas signée par un certificat de
signature de code Windows.

## Critères de décision

1. Aucune version n'est installée sur un poste sans le choix de l'utilisateur.
2. Coût récurrent nul.
3. Origine d'un installeur vérifiable par l'utilisateur avant installation.
4. Aucun code cryptographique ni clé à maintenir dans le client.

## Options considérées

### Option A — Certificat de signature de code et `publisherName`

- avantages : vérification Authenticode par electron-updater ; plus d'avertissement SmartScreen après acquisition de
  réputation ;
- inconvénients : coût récurrent (Azure Artifact Signing, environ 10 $ par mois ; certificat OV, jusqu'à environ 400 €
  par an) ; sans effet sur l'AppImage Linux.

### Option B — Annonce seule renvoyant à la release

- avantages : gratuit ; aucune version installée à l'insu de l'utilisateur ; provenance vérifiable par l'attestation
  déjà produite par la publication ;
- inconvénients : installation à la charge de l'utilisateur ; avertissement SmartScreen à chaque installation.

### Option C — Signature détachée des fichiers `latest*.yml` par une clé du mainteneur

- avantages : authenticité vérifiée par le client ;
- inconvénients : code de sécurité et gestion de clé à maintenir.

### Option D — Suppression de la recherche de version

- avantages : aucun mécanisme ;
- inconvénients : l'utilisateur n'est plus averti d'une nouvelle version.

## Décision

Option B.

1. Aucun certificat de signature de code n'est acquis ; les installeurs ne sont pas signés et le workflow de publication
   ne détient aucun secret de signature.
2. Le client empaqueté (Windows et Linux) cherche une nouvelle version au démarrage par electron-updater, sans la
   télécharger ni l'installer (`autoDownload` et `autoInstallOnAppQuit` à faux). Une version plus récente est
   annoncée par une notification qui ouvre, dans le navigateur, la page de sa release ; le client construit cette
   adresse à partir du dépôt de publication et de la version, et n'ouvre aucun lien lu dans le flux de mise à jour
   (`argos-desktop/src/mise-a-jour.js`). `ARGOS_MISE_A_JOUR=off` désactive la recherche ; sous macOS, aucune version
   n'est recherchée.
3. Restriction d'usage du client (AUD-DEP-15) : client distribué non signé ; l'avertissement SmartScreen à
   l'installation et la vérification par `gh attestation verify <fichier> --repo FTurleque/argos-tech-platform` sont
   documentés dans le guide de déploiement, le README de `argos-desktop/` et les notes de chaque release.
4. Les décisions 1 (canal GitHub Releases) et 4 (avis des licences npm) d'ADR-0042 sont inchangées ; la publication
   est gardée par la CI, limitée aux commits de `main` et soumise à l'approbation du mainteneur (arc42 §8.11).

## Conséquences positives

- un fichier remplacé dans une release ne peut pas être installé à l'insu de l'utilisateur ;
- aucune dépense ni clé à gérer ;
- l'utilisateur est averti de chaque nouvelle version.

## Conséquences négatives

- des postes peuvent rester en retard : l'annonce revient à chaque démarrage tant que la version est en retard ;
- avertissement SmartScreen à chaque installation, avec le risque que l'utilisateur s'habitue à passer outre.

## Conséquences neutres / compromis

- ADR-0042 est marqué partiellement remplacé ; son texte n'est pas réécrit (arc42 §9.2) ;
- l'adoption ultérieure d'un certificat (option A) demanderait un nouvel ADR.

## Méthode de validation

- tests `argos-desktop/test/mise-a-jour.test.js` et `main.test.js` (NOT-08-S1 à S3) ;
- première release `desktop-v*` : attestation vérifiée par `gh attestation verify` ; nouvelle version annoncée sur un
  poste existant sans téléchargement.

## Traçabilité

- **Exigences** : NOT-08 (`/openspec/specs/notifications-poste/spec.md`) ;
  constats AUD-SEC-33 et AUD-DEP-15 de l'audit du 2026-11-28
- **Scénarios qualité** : —
- **Diagrammes** : DC-2 de `/openspec/changes/archive/2026-12-10-securiser-publication-desktop/design.md`
- **Tickets/PR** : sprint 2 de l'audit du 2026-11-28
- **Fichiers source** : `argos-desktop/src/mise-a-jour.js`, `argos-desktop/src/main.js`,
  `.github/workflows/publication-desktop.yml`

## Notes

Toute décision remplacée doit rester versionnée et pointer vers son successeur.
