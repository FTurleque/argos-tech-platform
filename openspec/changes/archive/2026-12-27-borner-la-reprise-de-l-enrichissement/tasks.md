# Tâches : borner dans COL-04 la reprise de l'enrichissement par COL-15

Partie touchée : Collecte et signaux, documentation durable. Aucun code de production n'est modifié.

## 1. Texte des exigences

- [x] 1.1 Relire COL-04 face aux faits de `design.md`, « Exigences couvertes » — preuve : tentatives, délais et abandon lus dans `TraitementEnrichissements#reporter` et `application.properties` ; `openspec validate borner-la-reprise-de-l-enrichissement --strict` valide
- [x] 1.2 Prouver la borne de COL-04 pour une source indisponible — preuve : `chain/EnrichmentTest#col04SourceToujoursIndisponibleRetenteeJusquALAbandon` (classe : 16 tests réussis)

## 2. Documentation durable

- [x] 2.1 Mettre à jour la fiche `docs/specifications/collecte-avis-securite.md` et la ligne de la capacité au registre ; l'inventaire OpenSpec et les liens vers l'archive sont tenus à l'archivage — preuve : `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [x] 3.1 `openspec validate --all --strict` et `node scripts/verifier-docs.mjs` — preuve : 47 éléments valides, aucune erreur de documentation

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| COL-04 | COL-04-S1 à COL-04-S4 | design.md, D1 | 1.1 | `chain/EnrichmentTest#col04S1ExploitationAvereeSignaleeParKev`, `#col04S2NvdRattacheAuSignalExistant`, `#col04S3SourceSecondaireIndisponible`, `#col04S4EnregistrementSansAttenteDesSourcesSecondaires` | réussi |
| COL-04 | borne de la reprise (COL-15-S3, COL-15-S4) | design.md, D1 | 1.2 | `chain/EnrichmentTest#col04SourceToujoursIndisponibleRetenteeJusquALAbandon`, `#col15S3S4AbandonPersistantPuisRepriseALaModification` | réussi |

## Workflow follow-up

- L'archivage est fait par le pilote de la campagne.
