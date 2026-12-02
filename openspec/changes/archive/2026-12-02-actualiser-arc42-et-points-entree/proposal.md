# Proposition : actualiser arc42 et les points d'entrée

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

La documentation a été réalignée au sprint 12, mais des inventaires et des points d'entrée ont repris du retard sur le code et sur les décisions acceptées [EXISTANT — `/docs/audit/2026-11-28/sprints.md`, « Sprint 6 — Documentation alignée »] :

- la section Licence du README racine ne renvoie pas à ADR-0025, qui juge la licence actuelle inadaptée à un produit ouvert [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-DOC-01, vérification du 28/11 : seul ce paragraphe reste] ;
- ADR-0029 et ADR-0030, acceptés, gardent une note qui subordonne le remplacement de leur prédécesseur à leur propre acceptation [EXISTANT — AUD-DOC-08, vérification du 28/11] ;
- aucun contrôle ne compare le statut d'un ADR entre son fichier, l'index et arc42 §9.1, ni ne signale une ligne absente [EXISTANT — AUD-DOC-24] ;
- arc42 §8 omet les migrations V25 et V26 et annonce 15 tâches planifiées pour 16 [EXISTANT — AUD-DOC-25] ;
- quatre versions citées par la documentation ont été dépassées par Renovate (Electron, Playwright, exec-maven-plugin, image `maven`) [EXISTANT — AUD-DOC-26].

Le critère de sortie du sprint demande que §8.7 et §9.1 listent toutes les migrations et tous les ADR, que les README ne citent plus de version dépassée, que la section Licence renvoie à ADR-0025 et que les ADR acceptés n'aient plus de clause conditionnelle caduque [EXISTANT — `/docs/audit/2026-11-28/sprints.md`, « Sprint 6 », critère de sortie].

## What Changes — Changements

- **README racine, Licence** : ajouter le renvoi à ADR-0025 (point « Licence ») et à ADR-0009 / ADR-0021, sans changer la licence ni le fichier `LICENSE` [PROPOSITION — action d'AUD-DOC-01] ; le README renvoie à ADR-0025 en l'état, la révision de la licence restant hors périmètre, à ouvrir plus tard par le porteur [DÉCISION — porteur du projet, 2026-11-29, Q-3].
- **ADR-0029 et ADR-0030** : remplacer la note caduque (« ADR-0004 / ADR-0018 reste la référence tant que le présent ADR n'est pas accepté ; l'acceptation le marquera Remplacé ») par une note datée du type « Remplacement d'ADR-0004 effectif à l'acceptation du présent ADR (2026-11-18) ; ADR-0004 porte le statut Remplacé. » (ADR-0018 pour ADR-0030). **Seule la rédaction change** : la décision, ses options et ses conséquences ne sont pas touchées. Le porteur admet cette correction comme exception à la règle « un ADR Accepté n'est jamais réécrit rétroactivement » d'arc42 §9.2, consignée comme telle ; l'option « laisser les notes » est écartée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3] ; action d'AUD-DOC-08.
- **arc42 §9.1** : faire contrôler par `scripts/verifier-docs.mjs` que le statut de chaque ADR est le même dans son fichier, dans `/docs/architecture/adr/README.md` et dans §9.1, et que chaque ADR a sa ligne [PROPOSITION — action d'AUD-DOC-24].
- **arc42 §8** : ajouter à §8.7 les lignes V25 et V26 (contenu, changement, retour arrière), dater l'état de la liste, corriger le décompte des tâches planifiées de §8.5 ; faire contrôler par script que chaque fichier de `db/migration` a sa ligne en §8.7 et chaque identité `@Scheduled` la sienne en §8.5 [PROPOSITION — action d'AUD-DOC-25].
- **Versions citées** : retirer les numéros de version des README et du guide de déploiement (Electron, Playwright et révision de Chromium, exec-maven-plugin, image `maven`, et toute autre version citée relevée par la tâche 5.1) et renvoyer au fichier qui les fixe (lockfile, `pom.xml`, `Dockerfile`, `renovate.json` selon le cas) ; l'option « garder les numéros et faire contrôler leur égalité par `verifier-docs` » est écartée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D4] ; action d'AUD-DOC-26.
- Aucun comportement du système ne change (**BREAKING** : aucun). Aucune migration Flyway.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — documentation et outillage de contrôle documentaire, sans comportement contractuel (`skip_specs: true` dans `.openspec.yaml`).

## Périmètre

### Inclus

- `README.md` (section Licence).
- `docs/architecture/adr/0029-passerelle-ia-ollama-local.md:88`, `docs/architecture/adr/0030-veille-reglementaire-expert-metier.md:95`.
- `/docs/architecture/arc42/09-decisions.md` (§9.1, ligne ADR-0042 présente) ; `/docs/architecture/arc42/08-concepts-transverses.md` (§8.5 « Tâches planifiées », §8.7 « Persistance »).
- `e2e/README.md:7`, `:11` ; `argos-server/README.md:28` ; `/docs/deploiement/synology-et-pc.md:532`.
- `scripts/verifier-docs.mjs` (ou un module qu'il importe, design.md D1) et ses tests : statuts d'ADR, inventaires de migrations et de tâches planifiées ; aucun contrôle des versions citées [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D4].

### Exclu

- `docs/architecture/README.md` et `openspec/config.yaml` : déjà réécrits (`1e96b80`, #74) ; l'audit du 28/11 les juge corrigés [EXISTANT — AUD-DOC-01, vérification]. Relus seulement (tâche 1.2).
- Les sections Décision des ADR 0023, 0024, 0027 à 0033 : déjà rédigées « Option X retenue » (`1e96b80`) [EXISTANT — AUD-DOC-08, vérification].
- Le statut des ADR « Proposé » (0034, 0035, 0038 à 0041) : changement `consolider-decisions-et-modules`.
- La révision de la licence (ADR de suite d'ADR-0009 et ADR-0021 demandé par ADR-0025) : à ouvrir plus tard par le porteur [DÉCISION — porteur du projet, 2026-11-29, Q-3].
- La documentation du client desktop (AUD-DOC-04) : changement `securiser-publication-desktop`.
- Les contrôles d'ancres de méthode, de statut de tâche et de syntaxe de séquence : changement `corriger-references-documentaires`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Porteur du projet | a admis la correction de rédaction des deux ADR, retenu le retrait des numéros de version et laissé la révision de la licence hors périmètre le 2026-11-29 (Q-1 à Q-3) | [DÉCISION] |
| Développeur, agent de codage | met à jour README, arc42, ADR (rédaction), écrit les contrôles | [PROPOSITION] |
| Renovate | met à jour les versions verrouillées sans toucher la documentation | [EXISTANT] — `renovate.json` |
| Lecteur (et agent OpenSpec) | part des points d'entrée et des inventaires d'arc42 | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Licence décrite sans renvoi à ADR-0025 | [EXISTANT] | `README.md:157-161` ; ADR-0025 (Accepté) `docs/architecture/adr/0025-produit-ouvert-projet-personnel.md:47`, `:57`, `:69` |
| Notes conditionnelles caduques | [EXISTANT] | `docs/architecture/adr/0029-passerelle-ia-ollama-local.md:88`, `0030-veille-reglementaire-expert-metier.md:95` ; acceptation du 2026-11-18 (`:11` de chacun) ; ADR-0004 et ADR-0018 « Remplacé » (`/docs/architecture/arc42/09-decisions.md:14`, `:28`) |
| Un ADR accepté n'est jamais réécrit rétroactivement | [EXIGENCE] | `/docs/architecture/arc42/09-decisions.md`, §9.2 |
| Correction des notes d'ADR-0029 et d'ADR-0030 admise comme exception à §9.2 | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 |
| ADR-0042 présent en §9.1 (commit `7e2aa1b`) | [EXISTANT] | `grep -c "^| ADR-" docs/architecture/arc42/09-decisions.md` = 44, égal au nombre de fichiers d'ADR (2026-11-30) ; `docs/architecture/adr/0042-distribution-et-mise-a-jour-du-client-desktop.md:10-11` (Accepté, 2026-11-27) ; `/docs/architecture/adr/README.md:63` |
| Synchronisation de l'index et de §9 | [EXIGENCE] | `/docs/architecture/adr/README.md`, règle 5 |
| §8.7 sans V25 ni V26, « état au 2026-11-24 » | [EXISTANT] | `/docs/architecture/arc42/08-concepts-transverses.md:242`, `:271-273` ; `argos-server/src/main/resources/db/migration/V25__file_enrichissement.sql` (changement `rendre-ingestion-asynchrone`), `V26__empreinte_dernier_import_depot.sql` (changement `retenir-importer-et-paginer`) |
| §8.7 tient l'inventaire à la place d'ADR-0032 | [DÉCISION] | porteur du projet, 2026-11-19 (`/docs/architecture/arc42/08-concepts-transverses.md:242`) |
| « 15 tâches » pour 16 lignes et 16 identités `@Scheduled` | [EXISTANT] | `/docs/architecture/arc42/08-concepts-transverses.md:148`, tableau `:150-167` ; `grep -rho 'identity *= *"[^"]*"' argos-server/src/main/java \| sort -u` : 16 |
| Versions citées dépassées | [EXISTANT] | `e2e/README.md:7` (Electron 45.3.2) contre `argos-desktop/package-lock.json:1450-1451` (45.5.0) ; `e2e/README.md:11` (Playwright 1.61.1, Chromium révision 1228) contre `e2e/package-lock.json:20-21` (1.65.1) ; `argos-server/README.md:28` (3.6.4) contre `argos-server/pom.xml:33` (3.7.0) ; `/docs/deploiement/synology-et-pc.md:532` (`maven:3.9-eclipse-temurin-17`) contre `Dockerfile:23` (`maven:3.10-eclipse-temurin-17`) |
| Renovate ne touche pas la documentation | [EXISTANT] | `renovate.json` ; AUD-DOC-26 |

## Écarts constatés

- **ADR-0042 (AUD-DOC-24)** : sa ligne figure en §9.1 (tâche 3.1 cochée) ; reste le contrôle automatique des statuts (tâche 3.2).
- **Points d'entrée (AUD-DOC-01)** : à la révision courante, `README.md`, `docs/architecture/README.md` et `openspec/config.yaml` ne contiennent plus « Claude », « FreshRSS », « sans fonctionnalité métier », ni « baseline … active » (`grep -n -i` relu le 2026-11-29) ; seule la section Licence reste, conformément à la vérification du 28/11.
- **ADR acceptés (AUD-DOC-08)** : le titre du constat (« neuf ADR … rédigés comme propositions ») ne tient plus ; seules restent les deux notes d'ADR-0029:88 et ADR-0030:95.
- **§8.7** : la phrase « la prochaine migration porte le numéro V29 » (`:242`) deviendra fausse dès qu'un des changements préparés en parallèle aura fusionné sa migration réservée ; la tâche 4.1 recalcule le numéro au moment de l'application.
- **Prérequis Maven** : `e2e/README.md:7` demande « Maven 3.9 » en local alors que l'image de construction est `maven:3.10` ; le numéro est retiré au profit d'un renvoi au `Dockerfile` (image de construction) [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D4].
- **Dépendance** : AUD-DOC-25 dépend d'AUD-QUA-25 (sprint 3, boucles planifiées hors frontières d'erreur), qui modifie aussi §8.5 (ligne « Frontières à aligner », `:204`) [EXISTANT — champ `depends_on` d'AUD-DOC-25].

## Impact

- **Composants** (arc42 §5) : aucun composant du système ; outillage de contrôle documentaire.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune ; aucune migration (§8.7 est seulement complété).
- **Sécurité, confidentialité, droits** : aucune.
- **Exploitation et observabilité** : l'étape `verifier-docs` de l'intégration continue échoue sur un ADR sans ligne ou de statut divergent, une migration ou une tâche planifiée non inventoriée ; aucune règle sur les versions citées [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D4].
- **Documentation durable à mettre à jour** : `README.md` ; ADR-0029, ADR-0030 (notes) ; arc42 §8.5, §8.7, §9.1 ; `e2e/README.md`, `argos-server/README.md`, `/docs/deploiement/synology-et-pc.md` ; description du contrôle (`/docs/specifications/guide-openspec-detailed-uml.md`). Aucun diagramme, aucune fiche de capacité.
- **ADR** : aucun nouvel ADR ; ADR-0029 et ADR-0030 corrigés dans leur note seulement, exception à arc42 §9.2 admise par le porteur [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3].
- **Dépendances entre changements** : après `corriger-references-documentaires` (même script) ; `consolider-decisions-et-modules` modifie aussi `09-decisions.md` (statuts) : même révision du fichier ; après `isoler-erreurs-taches-planifiees` (AUD-QUA-25) pour §8.5, s'il fusionne d'abord.

## Conception requise

allégée — documentation et outillage ; la conception fixe l'organisation des nouveaux contrôles, leurs sources de vérité et la forme des corrections d'ADR.

## Questions ouvertes

Aucune : Q-1 à Q-3 sont tranchées par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Le porteur accepte-t-il que les notes caduques d'ADR-0029:88 et d'ADR-0030:95 soient remplacées par une note datée « remplacement effectif à l'acceptation du 2026-11-18 », correction de rédaction sans changement de la décision (arc42 §9.2) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D3] : oui ; chaque note est remplacée par une note datée du type « Remplacement d'ADR-0004 effectif à l'acceptation du présent ADR (2026-11-18) ; ADR-0004 porte le statut Remplacé. » (ADR-0018 pour ADR-0030) ; correction de rédaction seule, admise comme exception à la règle d'arc42 §9.2 et consignée comme telle ; « laisser les notes » écarté (tâche 2.1) | porteur du projet |
| Q-2 | Politique des versions dans la documentation : (A) retirer les numéros et renvoyer au fichier qui les fixe (lockfile, `pom.xml`, `Dockerfile`), ou (B) garder les numéros et faire contrôler leur égalité avec la version verrouillée ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D4] : option A ; numéros retirés, renvoi au fichier source (lockfile, `pom.xml`, `Dockerfile`, `renovate.json` selon le cas) ; option B et contrôle d'égalité par `verifier-docs` écartés (tâche 5.1) | porteur du projet |
| Q-3 | La révision de la licence demandée par ADR-0025 (ADR de suite d'ADR-0009 et ADR-0021) est-elle planifiée ? Le README n'y renvoie qu'en l'état. | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-3] : hors périmètre, à ouvrir plus tard par le porteur ; le README renvoie à ADR-0025 en l'état (tâche 1.2) | porteur du projet |
