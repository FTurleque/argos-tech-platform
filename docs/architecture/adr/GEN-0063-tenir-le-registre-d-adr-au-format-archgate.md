---
id: GEN-0063
title: "Tenir le registre d'ADR au format Archgate, un identifiant par domaine"
domain: general
rules: true
files: ["docs/architecture/adr/**", ".archgate/**"]
---

# Tenir le registre d'ADR au format Archgate, un identifiant par domaine

- **Statut** : Accepté
- **Date** : 2026-12-19
- **Décideurs** : porteur du projet (décisions du 2026-12-19 : format Archgate comme les applications voisines, identifiants par domaine, registre réduit aux décisions durables)
- **Remplace** : —
- **Remplacé par** : —

## Context

Le registre des décisions d'ARGOS est `docs/architecture/adr/`, à l'emplacement que prévoit arc42 (section 9, `docs/architecture/arc42/09-decisions.md`). Archgate lit ces ADR et exécute les règles TypeScript qui leur sont rattachées. Son schéma impose un en-tête YAML en ligne 1 (`id`, `title`, `domain`, `rules`, `files` facultatif) ; sa convention nomme un ADR `{ID}-{slug}.md`, avec un `id` formé du préfixe du domaine et d'un numéro ; ses résumés pour agents (`archgate review-context`) lisent les sections intitulées `Decision` et `Do's and Don'ts`.

Les applications voisines du porteur tiennent leur registre de la même façon. Un registre qui mêle décisions durables, états d'avancement et conventions locales n'est plus relu : ses ADR se contredisent, se répètent et sont cités pour des raisons qui n'ont pas de rapport avec une décision d'architecture.

Options considérées pour l'identifiant :

- **`ADR-NNNN` pour tous** : un seul préfixe, mais `id` et nom de fichier hors de la convention Archgate.
- **Préfixe du domaine et numérotation propre à chaque domaine** (`ARCH-001`, `BE-001`) : convention Archgate stricte, mais le même numéro désigne plusieurs ADR.
- **Préfixe du domaine et numéro unique à quatre chiffres** (`ARCH-0053`) : convention `{ID}-{slug}.md`, un numéro ne désigne qu'un ADR, registre et archive compris.

## Decision

1. `docs/architecture/adr/` est le registre unique. `.archgate/config.json` y pointe (`"paths": { "adrs": "docs/architecture/adr" }`) et déclare le domaine `security` (préfixe `SEC`) ; `.archgate/adrs/` ne contient qu'un `README.md` (et un éventuel `.gitkeep`), exigé par la CLI.
2. Un ADR s'appelle `{ID}-{slug}.md` et son `id` vaut `{PRÉFIXE}-{NNNN}` : préfixe du domaine (`architecture` → `ARCH`, `backend` → `BE`, `data` → `DATA`, `general` → `GEN`, `security` → `SEC`) et numéro à quatre chiffres, unique dans le registre et l'archive, pris à la suite de l'index et jamais renuméroté. Le titre `#` reprend exactement le `title`.
3. Les sections portent les titres d'Archgate : `Context`, `Decision`, `Do's and Don'ts` (`Do`, `Don't`), `Consequences`, `Compliance and Enforcement`, `References` ; les autres sections gardent leur titre. Le texte est en français.
4. Une règle Archgate vit à côté de son ADR (`{ID}-{slug}.rules.ts`, `rules: true`), porte un identifiant en kebab-case anglais, lit les mêmes sources que le contrôle de la CI qui la double et a été vue en échec sur une mutation. Quand elle ne regarde qu'une partie du dépôt, l'en-tête la borne par `files`.
5. Un ADR ne s'écrit que pour une décision entre options réelles, durable et coûteuse à inverser (section « Quand écrire un ADR » de l'index). Un ADR amendé ne coexiste pas avec son amendement : amendement total, l'ancien passe `Remplacé` ; amendement partiel, un ADR consolidé remplace les deux. Un ADR `Remplacé`, `Rejeté` ou reclassé part dans `archive/` (non lu par Archgate) avec un bandeau qui dit ce qui le remplace ; il n'est jamais supprimé.
6. Un écart entre une décision et le code s'écrit dans une section « Écarts constatés » datée, sans modifier la décision. Le gabarit est `gabarit/template.md`.

## Do's and Don'ts

### Do

- Copier `gabarit/template.md`, prendre le numéro suivant de l'index, nommer le fichier `{PRÉFIXE}-{NNNN}-{slug}.md` et écrire `id: {PRÉFIXE}-{NNNN}`.
- Garder l'en-tête YAML en ligne 1 et un titre `#` égal au `title`.
- Passer le filtre « Quand écrire un ADR » avant d'écrire ; sinon orienter le contenu vers une spécification OpenSpec, une règle de `.claude/rules/`, la documentation ou l'historique du dépôt.
- Remplacer par un ADR consolidé tout ADR modifié en partie, et archiver l'ancien avec son bandeau.
- Ajouter le nouvel ADR à l'index `README.md` et à `docs/architecture/arc42/09-decisions.md` dans le même commit.

### Don't

- Ne pas renuméroter un ADR ni réutiliser un numéro.
- Ne pas créer de second registre dans `.archgate/adrs/`.
- Ne pas laisser un ADR amendé actif à côté de son amendement.
- Ne pas modifier une décision acceptée pour la faire coïncider avec le code : consigner l'écart.
- Ne pas déclarer `rules: true` sans règle compagnon vue en échec.

## Consequences

### Positives

- Un seul fichier par décision, lu par les humains, l'index arc42, Archgate et les agents, aux noms de la convention Archgate.
- Le préfixe dit le domaine au premier regard ; le numéro suffit à retrouver un ADR actif ou archivé.

### Négatives

- Les titres de section sont en anglais dans des documents en français.
- `README.md` reste dans le dossier sans en-tête : Archgate le signale comme non lu, ce qui interdit le mode `--strict`.
- Une règle bornée par `files` n'est exécutée par `archgate check` que si un fichier de son périmètre a changé.

### Risques

- Une évolution du schéma Archgate impose de reprendre les en-têtes : vérifier `archgate adr list` à chaque montée de version de la CLI.
- Un domaine ambigu (un ADR à la fois d'architecture et de backend) se range selon son sujet principal ; le préfixe ne se change pas après coup.

### Réversibilité

Les identifiants sont cités par la documentation, le code et les contrôles : les changer coûte un repointage de tout le dépôt. Le format de section se reprend sans toucher aux identifiants.

## Compliance and Enforcement

### Automated Enforcement

- Règle Archgate `GEN-0063-tenir-le-registre-d-adr-au-format-archgate.rules.ts` : `adr-id-matches-file-name` (nom `{PRÉFIXE}-{NNNN}-…`, `id` égal, préfixe conforme au domaine), `adr-number-is-unique` (registre et archive), `adr-listed-in-index`, `adr-heading-matches-title`, `adr-has-archgate-sections` (avertissement), `archgate-adrs-holds-only-readme`.
- `node scripts/verifier-docs.mjs` contrôle les liens, les statuts et la synchronisation de l'index, de `arc42/09-decisions.md` et des fichiers.
- `archgate adr list` liste chaque ADR actif ; un ADR absent de la liste a un en-tête invalide.

### Manual Enforcement

- La revue vérifie qu'un nouvel ADR passe le filtre « Quand écrire un ADR » et part du gabarit.

## References

- Index du registre et critères : [`README.md`](README.md).
- Vues arc42 : [§9 Décisions d'architecture](../arc42/09-decisions.md).
- Changement OpenSpec : `consolider-registre-adr`.
- Documentation Archgate : `reference/configuration` (`paths.adrs`), `reference/adr-schema`, `guides/writing-rules`.
