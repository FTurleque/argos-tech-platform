# Proposition : écrire dans PERF-03 les listes exceptées du format paginé

**Statut** : proposé. **Capacité** : `performance-api-mcp`. **Partie** : Socle transverse.

## Why — Pourquoi

PERF-03 impose le format paginé commun à « toute liste » qui croît avec les données. ARCH-0059 (Accepté), point 5, en excepte la recherche, les alertes, les fiches réglementaires et les actualités web. La contradiction est relevée par la revue des specs du 2026-12-24 (`docs/specifications/revue-2026-12-24.md`).

## What Changes — Changements

- Exigences modifiées : PERF-03. Scénarios ajoutés : PERF-03-S6.
- Aucun code de production ne change.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `performance-api-mcp` : PERF-03.

## Périmètre

### Inclus

- Le texte de PERF-03.

### Exclu

- Les autres constats de la revue pour cette capacité (bornes sans scénario, refus non écrits) : ils restent au rapport.
- Tout changement de code.

## Acteurs et parties prenantes

| Acteur | Rôle | Statut |
|---|---|---|
| Porteur du projet | a fixé la règle appliquée | [DÉCISION] — 2026-12-24 |

## Sources et preuves

| Exigence | Fait | Preuve |
|---|---|---|
| PERF-03 | [EXISTANT] quatre listes gardent leur format propre | `docs/architecture/adr/ARCH-0059-surfaces-exposees-api-paginee-et-mcp-lecture-seule.md`, point 5 |

## Écarts constatés

Aucun écart entre le code et le texte proposé.

## Impact

- **API, IHM, desktop, MCP, base, configuration** : aucun.
- **Documentation durable** : en-tête de la fiche `docs/specifications/performance-api-mcp.md` et registre `docs/specifications/README.md`.

## Conception requise

Non applicable : le changement ne modifie aucun comportement exécutable.

## Questions ouvertes

Aucune. Exception écrite par MODIFIED (porteur du projet, 2026-12-24, « suivre les recommandations »).
