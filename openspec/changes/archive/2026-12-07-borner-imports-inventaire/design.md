# Conception : Borner le débit et le volume des imports d'inventaire

**Niveau de conception** : allégée. Deux opérations REST et deux lecteurs de documents du module inventory changent ; ni modèle de données, ni nouveau composant (proposal.md, « Conception requise »).

## Contexte technique

- [EXISTANT] `api/InventoryResource` : `importerSbom`, `importerManifestes` et `relancer` appellent `admettreImport(autoriserImport(projectId))`, qui interroge `limiteurImports.admettre(compte)` (`commun.securite.LimiteurDebit`, en mémoire, fenêtre glissante d'une minute, réglé par `argos.forges.debit.requetes-par-minute=6`, `%test` à 100000). `ActiviteResource` lit le même réglage pour sa propre instance de limiteur, distincte.
- [EXISTANT] `GestionErreurs.limiteDebit` traduit `LimiteDebitAtteinte` en 429 `LIMITE_DEBIT`, `Retry-After: 60`, refus journalisé (`refus_acces`).
- [EXISTANT] `inventory/CycloneDxParser.racine` refuse un document plus grand que `argos.inventory.max-document-bytes`, puis le lit sous les bornes d'`inventory/PlafondsLecture` (`argos.inventory.composants-max`, `argos.inventory.profondeur-max`) ; `ManifestParser` applique les mêmes bornes. La liste des composants écartés signalés est plafonnée à part (`ParsedInventory.MAX_SIGNALED`).
- [EXISTANT] Un document refusé (`InvalidDocumentException`) donne `REJECTED`, écrit une ligne `inventory_import_failure` et conserve l'inventaire (INV-05, INV-13-S2) ; le passage planifié isole l'erreur par projet (INV-11).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| INV-16 | D1 ; Contrats d'interface ; Compatibilité | — |
| INV-17 | D2, D3 ; Gestion des erreurs | — |

## Objectifs et non-objectifs

**Objectifs :**
- Refuser le débit avant toute analyse du document.
- Refuser un document trop riche pendant sa lecture, avant de construire l'inventaire, pour tous les imports.

**Non-objectifs :**
- Lecture du corps HTTP en flux, et abaissement des tailles : le corps reste borné par `quarkus.http.limits.max-body-size` (24M) et le document par `argos.inventory.max-document-bytes` (20 Mio) [DÉCISION — porteur du projet, 2026-11-29, Q-4].
- Plafonds de projets et de dépôts par espace : aucun pour l'instant [DÉCISION — porteur du projet, 2026-11-29, Q-5].

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| API & Security | Limiteur par compte des imports manuels, appliqué après `autoriserImport` : le limiteur existant de la relance, partagé | Écrire une ligne d'échec d'import pour un refus de débit ; créer un second limiteur ou un nouveau réglage de débit | modifié |
| inventory | Plafonds de composants et de profondeur dans `CycloneDxParser` et `ManifestParser`, motif de refus | Écrire un composant ou publier `InventoryReplaced` pour un document refusé | modifié |

## Modèle de domaine et invariants

- **INV-1** Un document refusé pour plafond ne modifie ni `inventory`, ni `repository_inventory`, ni `component`, ni `component_occurrence`, et ne publie pas `InventoryReplaced`.
- **INV-2** Le compte des composants porte sur les entrées lues avant dédoublonnage (borne du travail de lecture), composants écartés compris.
- **INV-3** Le limiteur ne compte que les requêtes autorisées : un lecteur refusé (403) ne consomme pas le débit d'un contributeur.
- **INV-4** Imports manuels et relances d'un même compte consomment le même compteur : au plus 6 opérations par minute, toutes confondues (D1).

## Traitements et interactions

Non applicable : même enchaînement qu'aujourd'hui, deux contrôles ajoutés (D1 : `limiteurImports.admettre` avant `imports.importSbom` et `imports.importManifests` ; D2 dans la lecture).

## États et transitions

Non applicable : aucun cycle de vie nouveau.

## Contrats d'interface

Le contrat exécutable reste `/q/openapi`.

| Opération | Changement |
|---|---|
| `POST /api/v1/projects/{projectId}/inventory/sbom` | 429 `LIMITE_DEBIT` au-delà du débit ; `REJECTED` avec motif de plafond |
| `POST /api/v1/projects/{projectId}/inventory/manifests` | idem |
| `POST /api/v1/projects/{projectId}/inventory/refresh` | issue d'un dépôt : nouveau motif de `REJECTED` pour plafond dépassé |

Réglages :

| Réglage | Valeur | Statut |
|---|---|---|
| `argos.forges.debit.requetes-par-minute` (existant, réutilisé) | 6 ; `%test` 100000, inchangé | [DÉCISION — porteur du projet, 2026-11-29, Q-1] |
| `argos.inventory.composants-max` (nouveau) | 10000 | [DÉCISION — porteur du projet, 2026-11-29, Q-2] ; nom : [PROPOSITION] |
| `argos.inventory.profondeur-max` (nouveau) | 64 | [DÉCISION — porteur du projet, 2026-11-29, Q-3] ; nom : [PROPOSITION] |

Aucun réglage `argos.inventory.debit.imports-par-minute` n'est créé.

## Persistance et intégrité

Non applicable : aucun schéma modifié.

## Transactions, concurrence et idempotence

Le limiteur existant est sûr en concurrence (`LimiteurDebit`). Les plafonds sont vérifiés hors transaction, avant le verrou du projet (`pg_advisory_xact_lock`).

## Sécurité et isolation

Réduit le travail qu'un compte peut imposer au serveur : débit borné, analyse arrêtée au premier dépassement. Les plafonds s'appliquent aussi aux documents lus sur une forge, entrée non fiable (arc42 §8.3).

## Gestion des erreurs et reprise

Refus permanent : `REJECTED` avec motif, ligne d'échec d'import comme pour tout document refusé (INV-13-S2). Le refus de débit n'écrit qu'une ligne `refus_acces` (`LIMITE_DEBIT`).

## Observabilité

Journaux existants ; pas de nouvelle métrique [PROPOSITION].

## Performance et stratégie de mesure

Aucune cible chiffrée dans les sources. Mesure proposée : mémoire de tas pendant l'import d'une SBOM au plafond, relevée dans un test d'intégration ou sur le NAS (`docker stats`), à consigner dans la fiche.

## Compatibilité, migration et retour arrière

- Un document de plus de 10 000 composants ou imbriqué sur plus de 64 niveaux, accepté hier, devient `REJECTED` : l'inventaire en place est conservé et le motif est visible dans les échecs d'import.
- Un compte qui enchaîne imports manuels et relances partage désormais 6 opérations par minute : une relance peut recevoir 429 après des imports manuels, et inversement.
- Aucune migration. Retour arrière : relever les réglages, ou retirer l'appel au limiteur des imports manuels.

## Décisions, alternatives et compromis

### D1 — Limiteur de la relance réutilisé pour les imports manuels

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1]
- **Choix** : `importerSbom`, `importerManifestes` et `relancer` appellent `limiteurImports.admettre(compte)` après `autoriserImport` ; 6 opérations par minute et par compte, imports manuels et relances confondus, réglées par `argos.forges.debit.requetes-par-minute`. Le nom du champ, `limiteurImports`, dit qu'il couvre les deux usages.
- **Justification** : un seul réglage et un seul compteur bornent tout ce qu'un compte peut déclencher sur l'inventaire ; aucun réglage nouveau à documenter ni à exposer.
- **Alternatives écartées** (porteur, 2026-11-29) : limiteur propre aux imports manuels, réglé par un nouveau `argos.inventory.debit.imports-par-minute` — sépare deux ressources (quota des forges, mémoire et base) au prix d'un réglage de plus.
- **Compromis** : un import manuel consomme le débit d'une relance et inversement ; limiteur en mémoire, propre à chaque instance (un seul conteneur aujourd'hui). Les tests du débit règlent la valeur bas par un profil de test, la valeur `%test` restant relevée pour les autres tests.
- **ADR** : non : décision locale.

### D2 — Plafonds appliqués pendant la lecture JSON

- **Statut** : [PROPOSITION] ; valeurs : [DÉCISION — porteur du projet, 2026-11-29, Q-2 et Q-3]
- **Choix** : contraintes de lecture du lecteur JSON (profondeur d'imbrication maximale 64) et compte des composants pendant le parcours (10 000 au plus) ; arrêt au premier dépassement, `InvalidDocumentException` avec un motif qui cite le plafond.
- **Justification** : arrête le travail tôt, sans changer le format accepté.
- **Alternatives écartées** : lecture entière en flux du document CycloneDX — plus intrusive pour un gain limité tant que le corps HTTP reste lu en mémoire ; compter après `readTree` — l'arbre complet est déjà construit.
- **Compromis** : le corps reste reçu en entier, tailles maximales conservées (Q-4).
- **ADR** : non : décision locale.

### D3 — Plafond commun à tous les imports

- **Statut** : [PROPOSITION]
- **Choix** : même plafond pour l'import manuel et l'import depuis une forge.
- **Justification** : un document de forge est aussi une entrée non fiable ; une seule règle à tester.
- **Alternatives écartées** : plafond manuel seul — laisse le passage nocturne exposé à un dépôt hostile.
- **Compromis** : un très gros monorepo légitime peut être refusé ; le réglage permet de relever le plafond.
- **ADR** : non : décision locale.

## Risques

- Plafond trop bas pour une SBOM légitime → refus visible avec son motif, réglage à relever.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| INV-16-S1, S2, S3, S4 | intégration REST ; unitaire pour la fenêtre glissante (S3) | `chain/BornesImportsTest` (`argos.forges.debit.requetes-par-minute` réglé bas par un profil de test), `commun/securite/LimiteurDebitTest.fenetreGlissante` | passe (2026-11-29) |
| INV-17-S1, S2, S3, S5 | unitaire et intégration | `inventory/PlafondsLectureTest`, `chain/BornesImportsTest` | passe (2026-11-29) |
| INV-17-S4 | intégration | `chain/BornesImportsTest.inv17S4ImportPlanifieDUnDepotAuDelaDuPlafond` | passe (2026-11-29) |

## Documentation durable impactée

- `/docs/specifications/inventaire-sbom.md` (INV-16, INV-17, réglages, débit partagé avec la relance).
- arc42 §8.3 Sécurité (entrées externes bornées), §8.10 Performance.

## Questions ouvertes

Aucune : Q-1 à Q-5 sont tranchées (proposal.md, « Questions ouvertes » ; D1, D2).
