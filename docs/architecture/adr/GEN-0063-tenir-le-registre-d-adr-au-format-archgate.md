---
id: GEN-0063
title: "Tenir le registre d'ADR au format Archgate, un identifiant par domaine"
domain: general
rules: true
files: ["docs/architecture/adr/**", ".archgate/**"]
---

# Tenir le registre d'ADR au format Archgate, un identifiant par domaine

## Context

arc42 place les décisions d'architecture en section 9 et Archgate exécute les règles qui leur sont rattachées. Archgate impose un en-tête YAML en ligne 1 (`id`, `title`, `domain`, `rules`, `files` facultatif), nomme un ADR `{ID}-{slug}.md` et résume pour les agents les sections `Decision` et `Do's and Don'ts`. Les applications voisines du porteur tiennent leur registre de la même façon.

Un registre qui mêle décisions durables, états d'avancement et conventions locales n'est plus relu : ses ADR se contredisent et se répètent. Un ADR qui décrit aussi le mécanisme en détail se périme à chaque évolution du code.

Alternatives envisagées pour l'identifiant, le 2026-12-19 : `ADR-NNNN` pour tous, hors de la convention d'Archgate ; un numéro propre à chaque domaine (`ARCH-001`, `BE-001`), où un même numéro désigne plusieurs ADR.

## Decision

**Statut : acceptée (2026-12-19).** Porteur du projet ; emplacement des ADR historiques, trois gabarits et statut placé dans `Decision` : décision du porteur du 2026-12-22.

1. **Registre unique.** `docs/architecture/adr/` ne contient que les décisions en vigueur ou proposées. `.archgate/config.json` y pointe et déclare le domaine `security` ; `.archgate/adrs/` ne contient que son `README.md` (et un éventuel `.gitkeep`), exigé par la CLI.
2. **Identifiant.** Un ADR s'appelle `{PRÉFIXE}-{NNNN}-{slug}.md` et son `id` vaut `{PRÉFIXE}-{NNNN}` : préfixe du domaine (`ARCH`, `BE`, `DATA`, `GEN`, `SEC`) et numéro à quatre chiffres, unique parmi les ADR actifs et historiques, jamais réattribué. Le titre `#` reprend le `title`.
3. **Gabarit.** Un ADR part du gabarit le plus court qui explique le choix : `gabarit/adr-light.md`, `gabarit/template.md` ou `gabarit/adr-extended.md`. Les titres de section restent ceux d'Archgate, le texte est en français, et le statut ouvre la section `Decision`.
4. **Contenu.** Un ADR porte le choix, ses raisons et ses obligations. Le mécanisme se décrit dans arc42, dans une fiche de capacité ou dans le code, et l'ADR y renvoie.
5. **Pertinence et cycle de vie.** Un ADR ne s'écrit que pour une décision entre options réelles, durable et coûteuse à inverser. Une décision acceptée ne change pas de sens : un nouvel ADR la remplace, en entier ou par consolidation. L'ADR remplacé, rejeté ou reclassé va dans `docs/project/history/adr/`, avec un bandeau qui nomme son successeur ; il n'est jamais supprimé.
6. **Règle compagnon.** Une règle Archgate vit à côté de son ADR (`{ID}-{slug}.rules.ts`, `rules: true`), porte un identifiant en kebab-case anglais et a été vue en échec sur une mutation. L'en-tête la borne par `files` quand elle ne regarde qu'une partie du dépôt.

Périmètre : registre, ADR historiques et `.archgate/`. Hors périmètre : exigences (OpenSpec), conventions de code (`.claude/rules/`).

## Do's and Don'ts

### Do
- Passer le filtre « Quand écrire un ADR » de l'[index](README.md) avant d'écrire.
- Prendre le numéro que donne `node .claude/scripts/numeros-libres.mjs`.
- Ajouter l'ADR à l'index et à [arc42 §9](../arc42/09-decisions.md) dans le même commit.
- Consigner un écart entre la décision et le code dans une section « Écarts constatés » datée.

### Don't
- Ne pas renuméroter un ADR ni réutiliser un numéro.
- Ne pas créer de second registre dans `.archgate/adrs/`.
- Ne pas garder actif un ADR amendé à côté de son amendement.
- Ne pas réécrire une décision acceptée pour la faire coïncider avec le code.
- Ne pas déclarer `rules: true` sans règle vue en échec.

## Consequences

### Positive
- Une décision tient dans un fichier court, lu par les humains, l'index, arc42, Archgate et les agents.
- Le préfixe dit le domaine ; le numéro suffit à retrouver un ADR, actif ou historique.

### Negative
- Les titres de section sont en anglais dans des documents en français.
- Archgate signale `README.md` comme non lu, ce qui interdit le mode `--strict`.
- Une règle bornée par `files` ne s'exécute que si un fichier de son périmètre a changé.
- Les ADR historiques gardent la forme de leur date.

### Risks
- Une évolution du schéma d'Archgate impose de reprendre les en-têtes : lancer `archgate adr list` à chaque montée de version de la CLI.
- Les identifiants sont cités dans tout le dépôt : en changer la forme coûte un repointage complet.

## Compliance and Enforcement

### Automated Enforcement
- `GEN-0063-tenir-le-registre-d-adr-au-format-archgate.rules.ts`, exécuté par `archgate check` : nom, `id` et préfixe (`adr-id-matches-file-name`), unicité du numéro avec les ADR historiques (`adr-number-is-unique`), présence dans l'index (`adr-listed-in-index`), titre (`adr-heading-matches-title`), statut du gabarit (`adr-states-its-status`), sections (`adr-has-archgate-sections`, avertissement), registre unique (`archgate-adrs-holds-only-readme`).
- `node scripts/verifier-docs.mjs` : liens, et concordance des statuts entre les fichiers, l'index et arc42 §9.

### Manual Enforcement
- La revue vérifie que l'ADR passe le filtre de pertinence, part du bon gabarit et ne décrit pas un mécanisme déjà documenté ailleurs.

## References

- Changement OpenSpec : [`consolider-registre-adr`](/openspec/changes/archive/2026-12-22-consolider-registre-adr/proposal.md)
- Vues arc42 : [§9 Décisions](../arc42/09-decisions.md)
- Étude ou PR : documentation d'Archgate, `reference/adr-schema` et `guides/writing-rules`
- Remplace : — · Remplacé par : —
