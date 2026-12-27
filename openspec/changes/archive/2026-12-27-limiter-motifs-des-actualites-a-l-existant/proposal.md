# Proposition : limiter les motifs de la page « Actualités » aux éléments qui en portent

**Statut** : proposé. **Capacité** : `profils-veille`. **Partie** : Abonnements et profils.

## Why — Pourquoi

PRF-23 exige des motifs pour tout élément de la page « Actualités ». Une actualité reçue d'une source web n'en porte aucun : seuls les éléments retenus par une entité ou un baromètre suivi en portent. La contradiction est relevée par la revue des specs du 2026-12-24 (`docs/specifications/revue-2026-12-24.md`).

## What Changes — Changements

- Exigences modifiées : PRF-23. Scénarios ajoutés : PRF-23-S4, PRF-23-S5.
- Un test est ajouté pour PRF-23-S5 et deux tests d'affichage sont complétés. Aucun code de production ne change.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `profils-veille` : PRF-23.

## Périmètre

### Inclus

- Le texte de PRF-23 et la preuve de ses scénarios S4 et S5.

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
| PRF-23 | [EXISTANT] une actualité de source web est restituée sans motif | `argos-server/src/main/java/io/argos/api/veille/ActualitesResource.java`, méthode `depuis` de `ActualiteVue` |
| PRF-23-S4 | [EXISTANT] une sortie porte le motif de l'entité suivie | `ActualitesParThemeTest#prf16S3S4ContenuDesSections` ; affichage : `argos-ui/src/contenu/ElementActualite.vue` (« Suivi pour : »), `argos-ui/tests/vues/actualites.spec.ts` |
| PRF-23-S5 | [EXISTANT] une actualité de source web porte source, date, lien et faits, sans le champ `motifs` | `ActualitesParThemeTest#prf23S5ActualiteDUneSourceWebSansMotif` ; affichage : `argos-ui/tests/vues/actualites.spec.ts` |

## Écarts constatés

Aucun écart entre le code et le texte proposé.

## Impact

- **API, IHM, desktop, MCP, base, configuration** : aucun.
- **Documentation durable** : fiche `docs/specifications/profils-veille.md` (en-tête, page « Actualités », matrice) et registre `docs/specifications/README.md`.

## Conception requise

Non applicable : le changement ne modifie aucun comportement exécutable.

## Questions ouvertes

Aucune. PRF-23 se limite à l'existant (porteur du projet, 2026-12-24).
