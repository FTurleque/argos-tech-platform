# Tâches : préciser le lien des rappels d'opportunité et la priorité de la SBOM

Partie touchée : Alertes, Inventaire, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [x] 1.1 Relire ALR-09 et INV-08 face aux faits de `design.md`, « Exigences couvertes » — vérification : `openspec validate preciser-lien-des-rappels-et-priorite-de-la-sbom --strict` : valide le 2026-12-27
- [x] 1.2 Prouver les scénarios : `alr09S2RappelSansAdresseOfficielleVersLIhm` et `alr09S6RappelVersLAdresseOfficielle` ajoutés à `RappelsOpportunitesTest`, verts dès leur écriture ; INV-08-S3 par les tests existants d'`ImportPlanifieTest` — vérification : `RappelsOpportunitesTest`, `LiensIhmTest` et `ImportPlanifieTest` verts le 2026-12-27

## 2. Documentation durable

- [x] 2.1 Mettre à jour les fiches `docs/specifications/alertes-digests.md` et `docs/specifications/inventaire-sbom.md`, et le registre — vérification : `node scripts/verifier-docs.mjs` sans erreur après l'archivage

## 3. Vérifications d'intégration

- [x] 3.1 `openspec validate --all --strict`, `node scripts/verifier-docs.mjs` et `node scripts/verifier-nommage.mjs` — vérification : sans erreur le 2026-12-27

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ALR-09 | ALR-09-S2 | design.md, D1 | 1.2 | `RappelsOpportunitesTest#alr09S2RappelSansAdresseOfficielleVersLIhm` | vert |
| ALR-09 | ALR-09-S6 | design.md, D1 | 1.2 | `RappelsOpportunitesTest#alr09S6RappelVersLAdresseOfficielle` | vert |
| INV-08 | INV-08-S2 | design.md, D2 | 1.2 | `ImportPlanifieTest#inv08S2ImportManuelEtPassagePlanifieSimultanes` | vert |
| INV-08 | INV-08-S3 | design.md, D2 | 1.2 | `ImportPlanifieTest#inv04SbomImporteePendantLeRepliDepuisLaForge` | vert |
