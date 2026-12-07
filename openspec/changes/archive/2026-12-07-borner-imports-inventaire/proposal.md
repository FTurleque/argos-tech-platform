# Proposition : Borner le débit et le volume des imports d'inventaire

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Les imports manuels de SBOM et de manifestes n'ont ni limite de débit, ni plafond du nombre de composants, contrairement à la relance d'import. Chaque appel lit jusqu'à 24 Mio de corps en mémoire, les analyse en arbre JSON complet, insère autant de composants que le document en déclare et déclenche une recorrélation du projet. Un compte authentifié, qui peut devenir contributeur d'un espace qu'il crée, peut enchaîner ces imports en parallèle et pousser la JVM du NAS (plafond de 1 Gio) vers l'arrêt ou saturer la base ; chaque refus écrit en outre une ligne d'échec conservée 180 jours [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-SEC-35, sévérité Moyenne, preuves relues le 2026-11-29]. Le sprint 1 de l'audit fixe le critère de sortie : les imports SBOM et manifestes ont une limite de débit et un plafond de composants, testés [PROPOSITION — `/docs/audit/2026-11-28/sprints.md`, « Sprint 1 »].

## What Changes — Changements

- L'import manuel d'une SBOM ou de manifestes est limité à 6 par minute et par compte, sur une fenêtre glissante, par le compteur qui limite déjà la relance d'import des forges (`argos.forges.debit.requetes-par-minute=6`) : imports manuels et relances partagent ce débit ; au-delà, 429 `LIMITE_DEBIT`, aucun import, aucune ligne d'échec d'import [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] (INV-16).
- Tout import, manuel ou depuis une forge, refuse un document qui déclare plus de 10 000 composants ou dont la profondeur d'imbrication JSON dépasse 64 : statut `REJECTED` avec motif, inventaire en place conservé, aucune recorrélation [DÉCISION — porteur du projet, 2026-11-29, Q-2 et Q-3 ; design.md, D2] (INV-17).
- La lecture du document s'arrête dès que le plafond est dépassé, sans construire l'arbre complet [PROPOSITION — design.md, D2].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable : les comportements complètent la capacité `inventaire-sbom`.

### Modified Capabilities — Capacités modifiées

- `inventaire-sbom` : ajout d'INV-16 (débit des imports manuels) et d'INV-17 (plafond de composants et de profondeur).

## Périmètre

### Inclus

- Limiteur par compte sur `POST /api/v1/projects/{projectId}/inventory/sbom` et `.../manifests`, partagé avec celui de `POST /api/v1/projects/{projectId}/inventory/refresh`.
- Plafond du nombre de composants (10 000) et de la profondeur JSON (64) dans la lecture des SBOM CycloneDX et des manifestes, pour tous les imports.
- Réglages et documentation associés.

### Exclu

- Abaisser `quarkus.http.limits.max-body-size` (24M) et `argos.inventory.max-document-bytes` (20 Mio) : tailles conservées, hors périmètre [DÉCISION — porteur du projet, 2026-11-29, Q-4] ; INV-13-S3 reste inchangé.
- Plafond du nombre de projets et de dépôts par espace, proposé par l'audit : pas de plafond pour l'instant, hors périmètre [DÉCISION — porteur du projet, 2026-11-29, Q-5].
- Recorrélation différentielle : relève du moteur de corrélation.
- Restriction des dépôts rattachables : changement `restreindre-rattachement-depots`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Contributeur ou administrateur d'un espace | Importe une SBOM ou des manifestes ; reçoit 429 au-delà du débit, `REJECTED` au-delà du plafond | [PROPOSITION] |
| Exploitant de la plateforme | Peut relever ou abaisser débit et plafonds par réglage | [PROPOSITION] |
| Porteur du projet | A fixé les valeurs Q-1 à Q-5 le 2026-11-29 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Imports SBOM, manifestes et relances limités par un même compteur par compte | [EXISTANT] | `argos-server/src/main/java/io/argos/api/InventoryResource.java:186`, `:203`, `:217` (`admettreImport`), `:104-108` et `:241-245` (`limiteurImports`, `argos.forges.debit.requetes-par-minute=6`) |
| Document lu entier en mémoire puis en arbre JSON | [EXISTANT] | `InventoryResource.java:180` (`byte[]`) ; `inventory/CycloneDxParser.java:57`, `inventory/ManifestParser.java:50` (`readTree`) |
| Taille maximale 20 Mio, corps HTTP 24M | [EXISTANT] | `application.properties:97`, `:100` ; INV-13-S3 |
| Aucun plafond du nombre de composants | [EXISTANT] | `inventory/EcritureComposants.java`, `inventory/InventoryStore.java` (seul plafond : `ParsedInventory.MAX_SIGNALED` des composants écartés signalés) |
| Recorrélation après chaque remplacement | [EXISTANT] | `impact/CorrelationEngine.java:90-95` ; INV-09 |
| Refus de débit journalisé `LIMITE_DEBIT`, 429 et `Retry-After: 60` | [EXISTANT] | `api/GestionErreurs.java:78-85` |
| Limiteur par compte, borne du nombre de composants et de la profondeur, abaisser le corps HTTP, limiter projets et dépôts par espace | [PROPOSITION] | `/docs/audit/2026-11-28/findings.md`, AUD-SEC-35 (action) |
| 6 imports manuels par minute et par compte, compteur partagé avec la relance ; 10 000 composants par document ; profondeur JSON 64 ; tailles maximales conservées ; pas de plafond de projets ni de dépôts par espace | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 à Q-5 |

## Écarts constatés

- Les numéros de ligne de l'audit tiennent à une ou deux lignes près.
- L'audit indique que chaque refus écrit une ligne d'échec ; c'est vrai d'un document refusé (`REJECTED`) mais pas d'un refus de droits. Ce changement ne modifie pas l'écriture des échecs d'un document refusé (INV-13-S2).

## Impact

- **Composants** (arc42 §5) : API & Security (limiteur), inventory (plafonds de lecture).
- **Contrats d'interface** : `POST .../inventory/sbom` et `.../manifests` peuvent rendre 429 `LIMITE_DEBIT` ; nouveau motif de `REJECTED` pour un document au-delà des plafonds, aussi dans l'issue d'un dépôt importé depuis sa forge.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : réduit le risque d'indisponibilité provoquée par un compte.
- **Exploitation et observabilité** : deux nouveaux réglages (`argos.inventory.composants-max=10000`, `argos.inventory.profondeur-max=64`) ; le débit reprend le réglage existant `argos.forges.debit.requetes-par-minute` ; refus de débit journalisés comme aujourd'hui.
- **Documentation durable à mettre à jour** : fiche `inventaire-sbom`, arc42 §8.3 et §8.10, `.env.example` si les réglages y sont exposés.
- **ADR** : aucun ; ADR-0039 non concerné.

## Conception requise

Allégée : évolution locale de deux opérations et de deux lecteurs, sans modèle de données.

## Questions ouvertes

Aucune : Q-1 à Q-5 sont tranchées par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Combien d'imports manuels par minute et par compte, et ce débit est-il propre aux imports ou partagé avec la relance (6 par minute aujourd'hui) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] : 6 par minute et par compte, compteur partagé avec la relance des forges, par réutilisation du limiteur réglé par `argos.forges.debit.requetes-par-minute=6` | porteur du projet |
| Q-2 | Quel plafond du nombre de composants par document (SBOM ou ensemble de manifestes) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D2] : 10 000 composants par document | porteur du projet |
| Q-3 | Quelle profondeur d'imbrication JSON maximale ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-3 ; design.md, D2] : 64 | porteur du projet |
| Q-4 | Faut-il abaisser la taille maximale des documents (20 Mio) et du corps HTTP (24M) au besoin réel, et à quelle valeur ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-4] : tailles conservées ; hors périmètre | porteur du projet |
| Q-5 | Faut-il plafonner le nombre de projets et de dépôts par espace, et dans quel changement ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-5] : pas de plafond pour l'instant ; hors périmètre | porteur du projet |
