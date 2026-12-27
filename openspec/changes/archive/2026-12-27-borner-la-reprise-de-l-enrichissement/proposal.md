# Proposition : borner dans COL-04 la reprise de l'enrichissement par COL-15

**Statut** : proposé. **Capacité** : `collecte-avis-securite`. **Partie** : Collecte et signaux.

## Why — Pourquoi

Avant ce changement, COL-04 exigeait qu'un enrichissement manquant soit « retenté automatiquement », sans limite. COL-15, plus récente, abandonne le signal au nombre maximal de tentatives. La contradiction est relevée par la revue des specs du 2026-12-24 (`docs/specifications/revue-2026-12-24.md`).

## What Changes — Changements

- Exigences modifiées : COL-04.
- Aucun code de production ne change ; un test prouve la borne pour une source indisponible.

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
- Tout changement du code de production.

## Acteurs et parties prenantes

| Acteur | Rôle | Statut |
|---|---|---|
| Porteur du projet | a fixé la règle appliquée | [DÉCISION] — 2026-12-24 |

## Sources et preuves

| Exigence | Fait | Preuve |
|---|---|---|
| COL-04 | [EXISTANT] une source indisponible ou une erreur compte une tentative ; le signal est reporté (5 minutes, délai doublé, plafond de 6 heures), puis abandonné à la huitième tentative (`argos.enrichissement.tentatives-max=8`), jusqu'à la prochaine modification de l'avis | `TraitementEnrichissements#reporter` ; `chain/EnrichmentTest#col04SourceToujoursIndisponibleRetenteeJusquALAbandon` (source indisponible), `#col15S3S4AbandonPersistantPuisRepriseALaModification` (erreur imprévue) ; `execution/DelaiCroissantTest` (plafond) |

## Écarts constatés

Aucun écart entre le code et le texte proposé.

## Impact

- **API, IHM, desktop, MCP, base, configuration** : aucun.
- **Documentation durable** : en-tête, règle, DF-COL-1 (texte), DF-COL-4 (exigences) et traçabilité de la fiche `docs/specifications/collecte-avis-securite.md` et registre `docs/specifications/README.md`.

## Conception requise

Non applicable : le changement ne modifie aucun comportement exécutable.

## Questions ouvertes

Aucune. Le texte le plus récent et le code l'emportent (porteur du projet, 2026-12-24, règle des contradictions).
