# Proposition : retirer le doublon du modèle de configuration

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

`.env.example` porte deux fois le bloc HEIMDALL et trois variables sans commentaire [EXISTANT — AUD-DOC-60 (Faible), `/docs/project/audits/2026-12-23/findings.md`]. La dernière définition l'emporte : une valeur écrite dans le premier bloc est sans effet. Seul le porteur du projet écrit ce fichier : sa correction se livre à part de l'alignement documentaire [DÉCISION — porteur du projet, 2026-12-23].

## What Changes — Changements

- Le second bloc HEIMDALL disparaît et les trois variables sont commentées ; le porteur du projet applique le texte de design.md [DÉCISION — porteur du projet, 2026-12-15].
- `verifier-configuration.mjs` échoue sur une variable déclarée deux fois [PROPOSITION].
- Aucun comportement du produit ne change. **BREAKING** : aucun.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — modèle de configuration et contrôle (`skip_specs: true`). Le refus d'une variable en double prolonge le contrôle d'EXP-07 sans changer l'exigence.

## Périmètre

### Inclus

- `.env.example` (par le porteur du projet) ; `scripts/verifier-configuration.mjs` et son test.

### Exclu

- Les autres constats documentaires : `completer-documentation-audit-2026-12-22` et `aligner-documentation-audit-2026-12-14`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Porteur du projet | applique le texte de `.env.example` | [DÉCISION — 2026-12-15] |
| Exploitant | copie un modèle de configuration sans doublon | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Bloc HEIMDALL en double, trois variables sans commentaire | [EXISTANT] | constat AUD-DOC-60, non relu ici : le fichier n'est pas ouvert |
| Le contrôle de configuration ne cherche pas les doublons | [EXISTANT] | `scripts/verifier-configuration.mjs`, en-tête |

## Écarts constatés

Aucun autre écart relevé.

## Impact

- **Composants**, **contrats d'interface**, **données** : aucun.
- **Exploitation et observabilité** : une valeur saisie dans `.env` n'est plus écrasée par un second bloc.
- **ADR** : aucun.
- **Dépendances entre changements** : aucune.

## Conception requise

allégée — un texte et un contrôle.

## Questions ouvertes

Aucune.
