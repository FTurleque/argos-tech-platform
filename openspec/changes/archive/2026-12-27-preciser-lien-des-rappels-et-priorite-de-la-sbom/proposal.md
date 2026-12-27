# Proposition : préciser le lien des rappels d'opportunité et la priorité de la SBOM

**Statut** : proposé. **Capacités** : `alertes-digests`, `inventaire-sbom`. **Partie** : Alertes, Inventaire.

## Why — Pourquoi

- ALR-09 impose à tout rappel un lien vers l'IHM. ART-04-S1 impose au rappel d'une opportunité le lien vers l'appel officiel. Les deux ne peuvent pas être tenues ensemble.
- INV-08-S2 retient l'inventaire « de l'import terminé en dernier ». INV-04 réserve les manifestes à un projet sans SBOM. Quand des manifestes se terminent après une SBOM, les deux se contredisent.

## What Changes — Changements

- ALR-09 modifiée : le rappel d'une opportunité vise l'adresse officielle de l'appel quand elle est connue, l'opportunité dans l'IHM sinon. Scénario modifié : ALR-09-S2. Scénario ajouté : ALR-09-S6.
- INV-08 modifiée : des manifestes ne remplacent pas une SBOM, même terminés en dernier. Scénario modifié : INV-08-S2. Scénario ajouté : INV-08-S3.
- Deux tests sont ajoutés pour ALR-09-S2 et ALR-09-S6. Aucun code de production ne change.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `alertes-digests` : ALR-09.
- `inventaire-sbom` : INV-08.

## Périmètre

### Inclus

- Le texte des deux exigences et la preuve des scénarios ajoutés ou modifiés.

### Exclu

- Tout changement de code de production.
- Le quota d'une demande à un HEIMDALL injoignable : il reste compté (BE-0052, point 4 ; [DÉCISION] du porteur du projet, 2026-12-27).

## Acteurs et parties prenantes

| Acteur | Rôle | Statut |
|---|---|---|
| Porteur du projet | a tranché les deux contradictions | [DÉCISION] — 2026-12-27 |

## Sources et preuves

| Exigence | Fait | Preuve |
|---|---|---|
| ALR-09 | [EXISTANT] le rappel prend l'adresse officielle, sinon le gabarit de l'IHM | `argos-server/src/main/java/io/argos/alerting/RappelsOpportunites.java`, méthode `contenu` |
| INV-08 | [EXISTANT] l'origine en place est relue sous le verrou du projet ; des manifestes n'écrivent rien sur une SBOM | `argos-server/src/main/java/io/argos/inventory/InventoryStore.java`, méthode `remplacerSousVerrou` |

## Écarts constatés

Aucun écart entre le code et le texte proposé.

## Impact

- **API, IHM, desktop, MCP, base, configuration** : aucun.
- **Documentation durable** : fiches `docs/specifications/alertes-digests.md` et `docs/specifications/inventaire-sbom.md`, registre `docs/specifications/README.md`.

## Conception requise

Non applicable : le changement ne modifie aucun comportement exécutable.

## Questions ouvertes

Aucune.
