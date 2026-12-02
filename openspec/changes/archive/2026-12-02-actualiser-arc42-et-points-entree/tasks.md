# Tâches : actualiser arc42 et les points d'entrée

<!--
Changement documentaire et d'outillage du sprint 6 (AUD-DOC-01, AUD-DOC-08, AUD-DOC-24, AUD-DOC-25, AUD-DOC-26), skip_specs: true.
Aucune migration Flyway. À appliquer après corriger-references-documentaires (même script de contrôle).
Décisions du porteur du 2026-11-29 (proposal.md, Q-1 à Q-3) : correction de rédaction des notes d'ADR-0029 et d'ADR-0030 admise comme exception à arc42 §9.2 ; numéros de version retirés au profit d'un renvoi au fichier source ; révision de la licence hors périmètre.
Constats : /docs/audit/2026-11-28/findings.md.
-->

## 1. Décisions du porteur et points d'entrée

- [x] 1.1 Faire trancher par le porteur Q-1 (correction de rédaction des notes d'ADR-0029:88 et d'ADR-0030:95, design.md D3), Q-2 (politique des versions, design.md D4) et Q-3 (révision de la licence) — tranchées le 2026-11-29 : correction admise comme exception à arc42 §9.2 ; option A (renvoi au fichier source) ; licence hors périmètre (« Décisions du porteur ») — couvre AUD-DOC-08, AUD-DOC-26 — vérification : réponses datées dans proposal.md et sous « Décisions du porteur »
- [x] 1.2 Section Licence de `README.md:157-161` : ajouter le renvoi à ADR-0025 (point « Licence » : la licence actuelle ne convient pas telle quelle à un produit ouvert à des tiers), à ADR-0009 et à ADR-0021, sans changer la licence ni `LICENSE`, ADR-0025 étant cité en l'état [DÉCISION — porteur du projet, 2026-11-29, Q-3] ; relire `docs/architecture/README.md` et `openspec/config.yaml` (aucune phrase du cadrage de septembre) — couvre AUD-DOC-01 — vérification : `node scripts/verifier-docs.mjs` (liens) sans erreur ; `grep -n -i "claude\|freshrss\|sans fonctionnalité métier\|baseline.*active" README.md docs/architecture/README.md openspec/config.yaml` vide

## 2. ADR acceptés

- [x] 2.1 Remplacer la note d'ADR-0029:88 par « Remplacement d'ADR-0004 effectif à l'acceptation du présent ADR (2026-11-18) ; ADR-0004 porte le statut Remplacé. » et celle d'ADR-0030:95 par l'équivalent pour ADR-0018, sans toucher aucun autre passage ; correction de rédaction admise comme exception à arc42 §9.2 [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3] — couvre AUD-DOC-08 — vérification : `grep -n "tant que le présent ADR" docs/architecture/adr/*.md` vide ; `grep -n "effectif à l'acceptation du présent ADR (2026-11-18)" docs/architecture/adr/0029-*.md docs/architecture/adr/0030-*.md` renvoie une ligne par fichier ; `git diff` limité aux deux notes

## 3. Index des décisions

- [x] 3.1 Ajouter à arc42 §9.1 la ligne ADR-0042 (« Distribuer le client desktop par GitHub Releases, mis à jour par electron-updater, sans certificat payant », Accepté, 2026-11-27, « — (précise ADR-0022) »), sur la même révision de `09-decisions.md` que la synchronisation des statuts de `consolider-decisions-et-modules` — couvre AUD-DOC-24 — vérification : `grep -c "^| ADR-" docs/architecture/arc42/09-decisions.md` égal au nombre de fichiers `docs/architecture/adr/0*.md` — preuve : ligne présente depuis `7e2aa1b` ; au 2026-11-30, 44 lignes pour 44 fichiers, statuts identiques à ceux des fichiers et de l'index
- [x] 3.2 Écrire dans le module de contrôles d'inventaire (design.md D1) le contrôle RI-1 (ADR sans entrée d'index ou sans ligne §9.1, statut divergent entre fichier, index et §9.1), l'appeler depuis `scripts/verifier-docs.mjs` et le tester (ADR manquant relevé, statut divergent relevé, trois statuts égaux acceptés) — couvre AUD-DOC-24 — vérification : tests verts ; `node scripts/verifier-docs.mjs` sans erreur après la tâche 3.1, et en erreur si la ligne ADR-0042 est retirée

## 4. Concepts transverses (arc42 §8)

- [x] 4.1 §8.7 : ajouter les lignes V25 (`V25__file_enrichissement.sql`, changement `rendre-ingestion-asynchrone`, file d'enrichissement de `vulnintel`) et V26 (`V26__empreinte_dernier_import_depot.sql`, changement `retenir-importer-et-paginer`, empreinte du dernier import, INV-14) avec contenu et retour arrière lus dans les migrations et les `design.md` archivés ; dater l'état de la liste ; recalculer « la prochaine migration porte le numéro V… » d'après `db/migration` à la date d'application — couvre AUD-DOC-25 — vérification : relecture contre les deux fichiers SQL
- [x] 4.2 §8.5 : corriger le décompte « 15 tâches » d'après le tableau (16 lignes au 2026-11-29) et vérifier qu'il liste toutes les identités `@Scheduled` ; si `isoler-erreurs-taches-planifiees` (AUD-QUA-25) a fusionné, partir de sa version de §8.5 — couvre AUD-DOC-25 — vérification : `grep -rho 'identity *= *"[^"]*"' argos-server/src/main/java | sort -u | wc -l` égal au nombre annoncé et au nombre de lignes
- [x] 4.3 Écrire les contrôles RI-2 (migration sans ligne, ligne sans fichier) et RI-3 (identité sans ligne, décompte faux) dans le module D1, appelés par `scripts/verifier-docs.mjs`, avec leurs tests — couvre AUD-DOC-25 — vérification : tests verts ; `node scripts/verifier-docs.mjs` sans erreur après 4.1 et 4.2, et en erreur si la ligne V25 est retirée

## 5. Versions citées

- [x] 5.1 Retirer les numéros de version de `e2e/README.md:7` (Electron, prérequis « Maven 3.9 »), `:11` (Playwright, révision de Chromium), `argos-server/README.md:28` (exec-maven-plugin) et `/docs/deploiement/synology-et-pc.md:532` (image `maven`), ainsi que toute autre version figée relevée dans les README et le guide de déploiement, et renvoyer au fichier qui les fixe (`argos-desktop/package-lock.json`, `e2e/package-lock.json`, `argos-server/pom.xml`, `Dockerfile`, `renovate.json` selon le cas) ; aucun contrôle d'égalité des versions dans `verifier-docs` [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D4] — couvre AUD-DOC-26 — vérification : `grep -n "45\.3\.2\|1\.61\.1\|3\.6\.4\|maven:3\.9\|Maven 3\.9" e2e/README.md argos-server/README.md docs/deploiement/synology-et-pc.md` vide ; renvois relus ; `node scripts/verifier-docs.mjs` sans lien cassé

## 6. Documentation du contrôle

- [x] 6.1 Décrire les contrôles d'inventaire (RI-1 à RI-3) et leurs limites dans `/docs/specifications/guide-openspec-detailed-uml.md`, l'en-tête de `scripts/verifier-docs.mjs` et, si elle les énumère, la ligne « Outils » d'arc42 §8.11 ; rappeler en §8.5 et §8.7 que le tableau est contrôlé — couvre AUD-DOC-24, AUD-DOC-25 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 7. Vérifications d'intégration

- [x] 7.1 Valider le changement et la documentation — vérification : `openspec validate actualiser-arc42-et-points-entree --strict` réussit ; `node --test scripts/*.test.mjs` vert ; `node scripts/verifier-docs.mjs --rendu` sans erreur

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-01 (Licence) | aucune (`skip_specs`) | proposal.md « What Changes » | 1.2 | README relu ; `verifier-docs` | réalisée |
| AUD-DOC-08 (notes caduques) | aucune | design.md D3 | 1.1, 2.1 | décision du porteur du 2026-11-29 (Q-1) ; `grep "tant que le présent ADR"` | réalisée |
| AUD-DOC-24 (ADR-0042) | aucune | design.md D2 | 3.1 | décompte des lignes de §9.1 | réalisée (44 lignes, 44 fichiers) |
| AUD-DOC-24 (contrôle des statuts) | aucune | design.md D1, D2, RI-1 | 3.2 | tests du module de contrôles d'inventaire | réalisée |
| AUD-DOC-25 (V25, V26, décompte) | aucune | design.md D2 | 4.1, 4.2 | relecture contre `db/migration` et `@Scheduled` | réalisée |
| AUD-DOC-25 (contrôle des inventaires) | aucune | design.md D1, RI-2, RI-3 | 4.3 | tests du module | réalisée |
| AUD-DOC-26 (versions) | aucune | design.md D4 | 1.1, 5.1 | décision du porteur du 2026-11-29 (Q-2) ; `grep` des numéros retirés | réalisée |

## Preuves

Contrôles locaux du 2026-12-02 : `node --test scripts/*.test.mjs` 118/118 ; `node scripts/verifier-docs.mjs` sans erreur ni avertissement ; `node scripts/verifier-nommage.mjs` 0 violation ; `openspec validate actualiser-arc42-et-points-entree --strict` valide. `node scripts/verifier-docs.mjs --rendu` n'est pas exécuté sur le poste (`mmdc` absent) : la CI l'exécute ; aucun diagramme n'est modifié par ce changement.

Essais d'injection (écart ajouté, contrôle lancé, fichier restauré) : ligne V25 retirée de §8.7 → `ERREUR … migration V25 sans ligne en §8.7` ; ligne ADR-0042 retirée de §9.1 → `ERREUR … ADR-0042 absent de arc42 §9.1` ; décompte « 17 tâches » changé en « 16 tâches » → `ERREUR … §8.5 annonce 16 tâches pour 17 lignes`.

Écarts relevés par RI-1 au premier passage et corrigés : l'entrée d'ADR-0017 de l'index ne donnait pas son statut (« cible VM interne remplacée par ADR-0026 ») ; elle porte maintenant « **Remplacé** pour la cible VM interne par ADR-0026 ; POC local toujours valable », comme son fichier et §9.1.

Au 2026-12-02 : 17 identités `@Scheduled` littérales pour 17 lignes de §8.5 (la tâche 4.2 trouve le décompte déjà exact, `isoler-erreurs-taches-planifiees` ayant fusionné) ; 32 fichiers de migration (V1 à V28, V30, V31, V33, V34) pour 32 lignes de §8.7, V25 et V26 ajoutées.

## Décisions du porteur

- Q-1 — notes caduques d'ADR-0029 et d'ADR-0030 remplacées par une note datée du type « Remplacement d'ADR-0004 effectif à l'acceptation du présent ADR (2026-11-18) ; ADR-0004 porte le statut Remplacé. » (ADR-0018 pour ADR-0030) ; correction de rédaction seule, sans changer la décision, admise comme exception à la règle d'arc42 §9.2 ; « laisser les notes » écarté (tâche 2.1) [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3].
- Q-2 — option A : numéros de version retirés de la documentation, renvoi au fichier qui les fixe (lockfile, `pom.xml`, `Dockerfile`, `renovate.json` selon le cas) ; option B (contrôle d'égalité par `verifier-docs`) écartée (tâche 5.1) [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D4].
- Q-3 — révision de la licence (ADR-0025) hors périmètre, à ouvrir plus tard par le porteur ; le README renvoie à ADR-0025 en l'état (tâche 1.2) [DÉCISION — porteur du projet, 2026-11-29, Q-3].

## Workflow follow-up

- Mettre à jour le statut d'AUD-DOC-01, AUD-DOC-08, AUD-DOC-24, AUD-DOC-25 et AUD-DOC-26 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive actualiser-arc42-et-points-entree`).
- Rappeler au porteur la révision de la licence demandée par ADR-0025, laissée hors périmètre (Q-3).
