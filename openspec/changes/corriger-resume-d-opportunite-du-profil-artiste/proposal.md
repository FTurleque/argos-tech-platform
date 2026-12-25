# Proposition : corriger ART-07-S3 : le résumé d'une opportunité n'est pas produit par l'IA

**Statut** : proposé. **Capacité** : `profil-artiste`. **Partie** : Abonnements et profils.

## Why — Pourquoi

ART-07-S3 attend un résumé « marqué comme produit par l'IA lorsqu'il l'est ». Ce résumé est un gabarit rempli depuis le texte officiel, sans appel à un modèle : le cas décrit ne peut pas se produire. La contradiction est relevée par la revue des specs du 2026-12-24 (`docs/specifications/revue-2026-12-24.md`).

## What Changes — Changements

- Exigences modifiées : ART-07.
- ART-07 nomme la page « Profils », libellé de PRF-19 (changement `nommer-profils-la-page-des-profils`).
- Aucun code de production ne change.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `profil-artiste` : ART-07.

## Périmètre

### Inclus

- Le texte de ART-07.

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
| ART-07-S3 | [EXISTANT] le résumé est un gabarit sans IA, suivi d'une mention fixe | `argos-server/src/main/java/io/argos/impact/ResumeOpportunite.java:10-18` |

## Écarts constatés

Aucun écart entre le code et le texte proposé.

## Impact

- **API, IHM, desktop, MCP, base, configuration** : aucun.
- **Documentation durable** : en-tête de la fiche `docs/specifications/profil-artiste.md` et registre `docs/specifications/README.md`.

## Conception requise

Non applicable : le changement ne modifie aucun comportement exécutable.

## Questions ouvertes

Aucune. Le texte le plus récent et le code l'emportent (porteur du projet, 2026-12-24, règle des contradictions).
