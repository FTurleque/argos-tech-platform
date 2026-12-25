# Proposition : borner dans COL-04 la reprise de l'enrichissement par COL-15

**Statut** : proposé. **Capacité** : `collecte-avis-securite`. **Partie** : Collecte et signaux.

## Why — Pourquoi

COL-04 exige qu'un enrichissement manquant soit « retenté automatiquement », sans limite. COL-15, plus récente, abandonne le signal au nombre maximal de tentatives. La contradiction est relevée par la revue des specs du 2026-12-24 (`docs/specifications/revue-2026-12-24.md`).

## What Changes — Changements

- Exigences modifiées : COL-04.
- Aucun code de production ne change.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `collecte-avis-securite` : COL-04.

## Périmètre

### Inclus

- Le texte de COL-04.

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
| COL-04 | [EXISTANT] un signal en erreur est reporté puis abandonné au nombre maximal de tentatives | COL-15 ; `argos-server/src/test/java/io/argos/chain/EnrichmentTest.java` |

## Écarts constatés

Aucun écart entre le code et le texte proposé.

## Impact

- **API, IHM, desktop, MCP, base, configuration** : aucun.
- **Documentation durable** : en-tête de la fiche `docs/specifications/collecte-avis-securite.md` et registre `docs/specifications/README.md`.

## Conception requise

Non applicable : le changement ne modifie aucun comportement exécutable.

## Questions ouvertes

Aucune. Le texte le plus récent et le code l'emportent (porteur du projet, 2026-12-24, règle des contradictions).
