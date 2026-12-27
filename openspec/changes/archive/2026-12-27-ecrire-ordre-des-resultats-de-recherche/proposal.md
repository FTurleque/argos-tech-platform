# Proposition : écrire dans RCH-01 l'ordre des résultats que RCH-07-S2 lui attribue

**Statut** : proposé. **Capacité** : `recherche-veille`. **Partie** : Veille web et recherche.

## Why — Pourquoi

RCH-07-S2 renvoie à « l'ordre de RCH-01 (pertinence, puis date, puis identifiant) », alors que RCH-01 ne parle que de pertinence. La contradiction est relevée par la revue des specs du 2026-12-24 (`docs/specifications/revue-2026-12-24.md`).

## What Changes — Changements

- Exigences modifiées : RCH-01. Scénarios ajoutés : RCH-01-S3.
- Aucun code de production ne change ; deux tests prouvent le départage par date et par identifiant.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `recherche-veille` : RCH-01.

## Périmètre

### Inclus

- Le texte de RCH-01.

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
| RCH-01 | [EXISTANT] le classement est `rang DESC, date_ref DESC NULLS LAST, id` | `argos-server/src/main/java/io/argos/signal/recherche/RechercheVeille.java:148` |

## Écarts constatés

Aucun écart entre le code et le texte proposé.

## Impact

- **API, IHM, desktop, MCP, base, configuration** : aucun.
- **Documentation durable** : en-tête, règle de tri, DF-RCH-1 et traçabilité de la fiche `docs/specifications/recherche-veille.md` et registre `docs/specifications/README.md`.

## Conception requise

Non applicable : le changement ne modifie aucun comportement exécutable.

## Questions ouvertes

Aucune. Le texte le plus récent et le code l'emportent (porteur du projet, 2026-12-24, règle des contradictions).
