# Conception : préciser le lien des rappels d'opportunité et la priorité de la SBOM

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il réécrit le texte d'ALR-09 et d'INV-08.

## Contexte technique

ALR-09 et ART-04-S1 donnent deux destinations au lien d'un même rappel. INV-08-S2 et INV-04 donnent deux inventaires de référence quand des manifestes se terminent après une SBOM.

## Exigences couvertes

| Exigence | Fait du code | Preuve |
|---|---|---|
| ALR-09 | le rappel d'une opportunité vise l'adresse officielle si elle est connue, l'IHM sinon | `argos-server/src/main/java/io/argos/alerting/RappelsOpportunites.java`, méthode `contenu` |
| INV-08 | des manifestes n'écrivent rien sur un inventaire issu d'une SBOM, origine relue sous le verrou | `argos-server/src/main/java/io/argos/inventory/InventoryStore.java`, méthode `remplacerSousVerrou` |

## Vues du changement

Non applicable : aucune partie, aucun flux, aucun état ni aucune donnée ne change. Les vues durables des deux capacités restent celles de leurs fiches.

## Objectifs et non-objectifs

- Objectif : que ces exigences ne se contredisent plus et décrivent le comportement livré.
- Non-objectif : modifier le code de production.

## Composants impactés, responsabilités et frontières

Sans objet : aucun comportement exécutable ne change.

## Modèle de domaine et invariants

Sans objet : aucun comportement exécutable ne change.

## Traitements et interactions

Sans objet : aucun comportement exécutable ne change.

## Règles de décision

Sans objet : aucun comportement exécutable ne change.

## Acteurs et cas d'utilisation

Sans objet : aucun comportement exécutable ne change.

## États et transitions

Sans objet : aucun comportement exécutable ne change.

## Contrats d'interface

Sans objet : aucun comportement exécutable ne change.

## Persistance et intégrité

Sans objet : aucun comportement exécutable ne change.

## Transactions, concurrence et idempotence

Sans objet : aucun comportement exécutable ne change.

## Sécurité et isolation

Sans objet : aucun comportement exécutable ne change.

## Gestion des erreurs et reprise

Sans objet : aucun comportement exécutable ne change.

## Observabilité

Sans objet : aucun comportement exécutable ne change.

## Performance et stratégie de mesure

Sans objet : aucun comportement exécutable ne change.

## Compatibilité, migration et retour arrière

Sans objet : aucun comportement exécutable ne change.

## Déploiement et systèmes externes

Sans objet : aucun comportement exécutable ne change.

## Recherche dans l'existant

Les faits cités dans « Exigences couvertes » sont lus dans le code du dépôt.

## Décisions, alternatives et compromis

### D1 — Le rappel d'une opportunité mène à l'appel officiel

- **Décision** : l'exception est écrite dans ALR-09 (porteur du projet, 2026-12-27).
- **Alternative écartée** : ouvrir l'opportunité dans Argos — un clic de plus avant le dépôt de la candidature.
- **Compromis** : ce lien quitte la plateforme ; c'est le seul lien principal d'un message dans ce cas.

### D2 — Une SBOM l'emporte sur des manifestes

- **Décision** : INV-08 renvoie à INV-04 pour ce cas (porteur du projet, 2026-12-27).
- **Alternative écartée** : garder toujours le dernier import — un inventaire de repli remplacerait une SBOM plus complète.
- **Compromis** : aucun.

## Risques

Aucun : le comportement livré ne change pas.

## Écarts code / tests / specs / documentation

Aucun après ce changement pour ALR-09 et INV-08.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ALR-09-S2 | serveur (base) | `RappelsOpportunitesTest#alr09S2RappelSansAdresseOfficielleVersLIhm`, `LiensIhmTest#alr09S2LiensDuRadarEtDesOpportunites` | vert le 2026-12-27 |
| ALR-09-S6 | serveur (base) | `RappelsOpportunitesTest#alr09S6RappelVersLAdresseOfficielle` | vert le 2026-12-27 |
| INV-08-S2 | serveur (base) | `ImportPlanifieTest#inv08S2ImportManuelEtPassagePlanifieSimultanes` | vert le 2026-12-27 |
| INV-08-S3 | serveur (base) | `ImportPlanifieTest#inv04SbomImporteePendantLeRepliDepuisLaForge`, `ImportPlanifieTest#inv13S11SbomImporteePendantLImportDeManifestes` | vert le 2026-12-27 |

## Documentation durable impactée

- `docs/specifications/alertes-digests.md` et `docs/specifications/inventaire-sbom.md` : en-tête, règles et preuves.
- `docs/specifications/README.md` : registre.

## Questions ouvertes

Aucune.
