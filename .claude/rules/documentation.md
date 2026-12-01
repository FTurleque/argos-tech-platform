---
paths:
  - "docs/**"
  - "openspec/**"
  - "**/README.md"
---

# Documentation, ADR et OpenSpec

- Rangement : `docs/architecture/` (arc42, C4, ADR, diagrammes), `docs/specifications/` (fiches par capacité), `docs/deploiement/`, `docs/audit/<date>/` (audits datés, jamais réécrits), `docs/rapport-supervisor/`.
- Français. Les marqueurs OpenSpec restent en anglais (`## Why`, `### Requirement:`, `#### Scenario:`, `MUST`/`SHALL`).
- Chaque fait est classé `[EXIGENCE]`, `[EXISTANT]`, `[DÉCISION]`, `[PROPOSITION]` ou `[QUESTION]`, avec sa source. Rien n'est `[EXISTANT]` sans preuve versionnée. Une valeur absente des sources devient une `[QUESTION]`.
- La prose décrit l'état présent, sans raconter le changement.
- ADR : numéro libre dans toutes les branches ouvertes (`node .claude/scripts/numeros-libres.mjs`), en-tête YAML, statut `Proposé` tant que le porteur n'a pas accepté. Un ADR appliqué passe en `Accepté`, ou son écart est consigné, à la fusion du changement qui l'applique. Un ADR accepté ne change pas de décision : un nouvel ADR le remplace. Index `adr/README.md` et `arc42/09-decisions.md` synchronisés.
- Diagrammes : Mermaid uniquement (ADR-0005), versionnés avec le Markdown qui les explique, inventaire `diagrams/README.md`.
- Dans un `sequenceDiagram`, un message ne contient pas de « ; » (Mermaid y lit une fin d'instruction). Sans `mmdc` sur le poste, un diagramme nouveau ou modifié se valide avant de pousser (outil de validation Mermaid) : la CI le rend avec `--rendu`.
- Ne pas adapter une exigence pour la rendre conforme au code : consigner l'écart.
- N'archiver un changement OpenSpec que sur demande explicite.
- Contrôle : `node scripts/verifier-docs.mjs` (ajouter `--rendu` quand un diagramme change et que `mmdc` est installé).
