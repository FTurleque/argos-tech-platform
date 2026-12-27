# Proposition : aligner le libellé « Mes abonnements » et le refus d'ABO-06-S1

**Statut** : proposé. **Capacité** : `abonnements-veille`. **Partie** : Abonnements et profils.

## Why — Pourquoi

ABO-13 nomme le menu « Abonnements », alors qu'ABO-14-S2 et l'IHM le nomment « Mes abonnements ». ABO-06-S1 décrit sans code de réponse le refus qu'ABO-09-S2 fixe à 403. La contradiction est relevée par la revue des specs du 2026-12-24 (`docs/specifications/revue-2026-12-24.md`).

## What Changes — Changements

- Exigences modifiées : ABO-13, ABO-06.
- Aucun code de production ne change.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `abonnements-veille` : ABO-13, ABO-06.

## Périmètre

### Inclus

- Le texte de ABO-13, ABO-06.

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
| ABO-13 | [EXISTANT] le menu et le titre de la page sont « Mes abonnements » | `argos-ui/src/contenu/navigation.ts:96` ; `argos-ui/src/views/AbonnementsView.vue:183` |
| ABO-06-S1 | [EXISTANT] un membre non administrateur reçoit 403, refus journalisé | `argos-server/src/main/java/io/argos/api/SubscriptionResource.java:81`, `:89` ; ABO-09-S2 |

## Écarts constatés

Aucun écart entre le code et le texte proposé.

## Impact

- **API, IHM, desktop, MCP, base, configuration** : aucun.
- **Tests** : une assertion ajoutée à `SubscriptionTest#abo06SeulLAdministrateurDeLEspaceCreeUnAbonnementTeam` (aucun abonnement créé après le refus).
- **Documentation durable** : fiche `docs/specifications/abonnements-veille.md` et, à l'archivage, registre `docs/specifications/README.md`.

## Conception requise

Non applicable : le changement ne modifie aucun comportement exécutable.

## Questions ouvertes

Aucune. Le texte le plus récent et le code l'emportent (porteur du projet, 2026-12-24, règle des contradictions).
