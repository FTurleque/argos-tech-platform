---
paths:
  - "docs/**"
  - "openspec/**"
  - "**/README.md"
---

# Documentation, ADR et OpenSpec

S'applique à `docs/`, `openspec/` et à tout `README.md`. Références : [registre des spécifications](../../docs/specifications/README.md), [index des ADR](../../docs/architecture/adr/README.md), [`openspec/config.yaml`](../../openspec/config.yaml).

## Où ranger

| Contenu | Emplacement |
|---|---|
| arc42 (12 sections) | `docs/architecture/arc42/` |
| ADR en vigueur ou proposé | `docs/architecture/adr/{PRÉFIXE}-{NNNN}-{slug}.md`, trois gabarits dans `gabarit/` |
| ADR remplacé, rejeté ou reclassé | `docs/project/history/adr/` |
| Diagrammes d'architecture `D-nn` et leur inventaire | `docs/architecture/diagrams/` (`README.md`) |
| Qualité, risques, baselines | `docs/architecture/quality/`, `docs/architecture/risks/`, `docs/project/history/baseline-v*.md` |
| Fiche durable d'une capacité, diagrammes métier `DF-*` | `docs/specifications/<capacité>.md`, modèle `_modele-fiche-capacite.md`, inventaire dans `docs/specifications/README.md` |
| Exigences normatives | `openspec/specs/<capacité>/spec.md` |
| Changement en cours (diagrammes `DC-*` dans son `design.md`) | `openspec/changes/<nom>/` |
| Guide de l'utilisateur et de l'exploitant, lisible sans le dépôt | `docs/user/` ; déploiement dans `docs/user/deploiement/` |
| Guide du développeur : marches à suivre, avec renvoi vers la règle ou l'ADR | `docs/developer/` |
| Guide du portail, produit par `node scripts/generer-guide-portail.mjs` depuis `guide-rubriques.json` | `docs/user/portail.md` |
| Recette sur un environnement réel | `docs/project/validation/` |
| Audit daté | `docs/project/audits/<AAAA-MM-JJ>/`, jamais réécrit après sa date |

`docs/project/rapport-supervisor/` reçoit les rapports du superviseur : ignoré par Git, rien à y versionner.

## Rédaction

- Français ; les marqueurs OpenSpec restent en anglais : `## Why`, `## What Changes`, `## Capabilities`, `## Purpose`, `## ADDED/MODIFIED/REMOVED/RENAMED Requirements`, `### Requirement:`, `#### Scenario:`, `GIVEN/WHEN/THEN/AND`, `MUST`/`SHALL`, `**Reason**`, `**Migration**`, `FROM/TO`.
- Dans une fiche de capacité et dans OpenSpec, chaque fait porte son statut et sa source : `[EXIGENCE]` (exigence validée ou ADR accepté), `[EXISTANT]` (preuve versionnée citée : `chemin:ligne`, test), `[DÉCISION]`, `[PROPOSITION]` (y compris un ADR `Proposé` ou un contenu d'un changement non archivé, avec l'identifiant du changement), `[QUESTION]`.
- Une valeur absente des sources (seuil, délai, volumétrie, libellé) devient une `[QUESTION]` numérotée `Q-n`, jamais une valeur inventée.
- La prose décrit l'état présent. Pas de « désormais », « auparavant », « a été déplacé », ni de récit du changement : le commit le porte.
- Une exigence normative n'est écrite qu'une fois, dans OpenSpec ; une fiche ou arc42 la cite par identifiant (`PRÉFIXE-NN`).
- Le code fait foi sur ce qui existe, l'exigence sur ce qui est attendu : ne jamais réécrire une exigence pour la rendre conforme au code, consigner l'écart (section « Écarts constatés »).
- Liens écrits depuis `openspec/` : depuis la racine (`/docs/...`). Ailleurs, relatifs ou depuis la racine ; ancres au format GitHub. Un chemin du dépôt cité entre accents graves doit exister (contrôlé pour `docs`, `openspec`, `argos-*`, `e2e`, `scripts`, `deploiement`, `.github`, `.archgate`).
- Une version de composant ou d'image recopiée dans la documentation suit `compose.yaml`, les `pom.xml` et `package.json` (contrôles RI-4, RI-11 à RI-13) ; un ADR, une baseline ou un changement actif garde les versions de sa date.

## ADR

- Format et convention : GEN-0063 (règle Archgate compagnon, lue par `archgate check`). Un ADR ne s'écrit que pour une décision entre options réelles, durable et coûteuse à inverser (« Quand écrire un ADR », `adr/README.md`) ; sinon le contenu va dans OpenSpec, `.claude/rules/`, arc42 ou le commit.
- Numéro : `node .claude/scripts/numeros-libres.mjs`, qui parcourt toutes les branches et worktrees ; un numéro réservé dans `adr/README.md` n'est pas libre. Un numéro est unique parmi les ADR actifs et historiques, jamais réutilisé.
- Nom de fichier `{PRÉFIXE}-{NNNN}-{slug}.md` ; préfixe du domaine : `ARCH` architecture, `BE` backend, `DATA` données, `GEN` général, `SEC` sécurité.
- En-tête YAML exigé par Archgate : `id: {PRÉFIXE}-{NNNN}`, `title: "…"` (sans l'identifiant, égal au titre `#`), `domain`, `rules` (`true` avec un `{ID}-{slug}.rules.ts` à côté). Le statut n'est pas dans l'en-tête.
- Gabarit : le plus court qui explique le choix, `gabarit/adr-light.md`, `template.md` ou `adr-extended.md`. La section `Decision` s'ouvre sur `**Statut : proposée (AAAA-MM-JJ).** <responsables>` (règle Archgate `adr-states-its-status`). L'ADR porte le choix, ses raisons et ses obligations ; le mécanisme va dans arc42, une fiche ou le code, avec un lien.
- Statuts : `proposée`, `acceptée`, `dépréciée` dans l'ADR ; `Proposé`, `Accepté`, `Déprécié`, `Remplacé`, `Rejeté` dans l'index, arc42 §9.1 et la fiche d'identité des ADR historiques. Un nouvel ADR reste proposé jusqu'à l'accord du porteur ; il passe accepté, ou son écart est consigné, à la fusion du changement qui l'applique.
- Un ADR accepté ne change pas de décision : un nouvel ADR le remplace et les deux se citent (`Remplace` / `Remplacé par`). Seuls une clarification, un lien ou un changement de statut le touchent (le hook `garde-ecriture` demande confirmation).
- Jamais de suppression ni de renumérotation d'un ADR versionné. Un ADR remplacé, rejeté ou reclassé se range dans `docs/project/history/adr/` avec un bandeau d'archivage ; Archgate ne le lit plus, `scripts/verifier-docs.mjs` le contrôle toujours.
- Toute création ou bascule de statut met à jour, dans le même commit, `adr/README.md` et le tableau de `arc42/09-decisions.md` (RI-1). Un ADR accepté n'écrit pas sa décision comme « Proposition » (RI-8).
- Pour savoir s'il faut un ADR : skill `adr-author`.

## OpenSpec et fiches

- Changement : `.openspec.yaml`, `proposal.md`, `design.md`, `tasks.md`, `specs/<capacité>/spec.md` ; gabarits dans `openspec/schemas/detailed-uml/templates/`.
- Exigence : `### Requirement: PRÉFIXE-NN titre` avec `MUST` ou `SHALL`, une ligne `Source :` et `Statut :` ; scénario `#### Scenario: PRÉFIXE-NN-Sn` en `GIVEN/WHEN/THEN`. Préfixe déclaré dans le registre `docs/specifications/README.md`, jamais réattribué ; un identifiant retiré n'est jamais réutilisé.
- Une exigence tient en 500 caractères, lignes `Source` et `Statut` comprises (`openspec validate --all --strict`, job `outils`). Au-delà, elle se scinde en exigences qui énoncent chacune un comportement, avec leur identifiant ; un `MUST` ne descend pas dans un scénario pour raccourcir.
- `design.md` porte le tableau « Vues du changement » : chaque vue exigée par les règles `design` de `openspec/config.yaml` y a sa ligne, dessinée (`DC-n`) ou « Non applicable » avec son fait ; une tâche reporte chaque vue dessinée dans la fiche (`DF-*`) ou arc42 (`D-nn`). Aucun contrôle : la revue le lit.
- `tasks.md` porte la matrice de traçabilité (une ligne `| ID |` par exigence du changement) et les tâches de mise à jour des fiches, d'arc42, des diagrammes et de leur inventaire : l'archivage ne met rien de cela à jour.
- Une fiche cite dans son en-tête chaque changement qui porte un delta sur sa capacité (RI-10) ; toute spec principale a sa fiche.
- Archiver un changement seulement sur demande explicite du porteur ; ensuite, lien vers la fiche dans `## Purpose`, statuts de la fiche selon les preuves, liens repointés vers les specs principales.

## Diagrammes

- Mermaid uniquement ; un bloc `plantuml` est refusé ; les vues C4 portent des éléments stéréotypés (`«Person»`, `«Software System»`, `«Container»`, `«Component»`, `«interface»`, `«adapter»`, `«node»`, `«database»`). Le diagramme vit dans le Markdown qui l'explique, avec un titre `D-nn`, `DF-<PRÉFIXE>-n` ou `DC-n` et une explication après le bloc.
- Dans un `sequenceDiagram`, ni message ni note ne contient « ; » (Mermaid y lit une fin d'instruction).
- Lisible à la largeur d'une page : une question par diagramme, libellés courts, détails en tableau, retour à la ligne activé dans une séquence (« Lisibilité », `docs/architecture/diagrams/README.md`). Regarder le rendu avant de livrer.
- Inventaire tenu à la main (aucun contrôle) : `D-*` dans `docs/architecture/diagrams/README.md`, `DF-*` dans `docs/specifications/README.md`.
- Sans `mmdc` sur le poste, valider un diagramme nouveau ou modifié avec l'outil de validation Mermaid avant de pousser : la CI le rend avec `--rendu`.

## Vérifier

- `node scripts/verifier-docs.mjs` : liens et ancres, chemins cités, blocs de code, « ; » des séquences, identifiants d'exigences, matrices de traçabilité, cohérence des statuts d'ADR, des migrations (§8.7, et plage de la ligne D-13 de l'inventaire des diagrammes, RI-15), des tâches planifiées (§8.5), des interfaces sortantes (RI-14 : une propriété `argos.*.url` nouvelle s'ajoute à `INTERFACES_SORTANTES` de `scripts/inventaires-docs.mjs`, à arc42 §3.5 et à D-12), des skills cités par `CLAUDE.md` et `.claude/` (RI-16 : un skill du poste se déclare dans `.claude/README.md`), des versions et du registre. Ajouter `--rendu` quand un diagramme change et que `mmdc` est installé.
- Hors de son périmètre : les audits datés de `docs/project/audits/`, `docs/project/rapport-supervisor/`, `openspec/changes/archive/` (blocs seulement) et `.claude/`, sauf les skills cités (RI-16) ; les en-têtes d'ADR, les marqueurs `[...]` et les inventaires de diagrammes se relisent à la main.
