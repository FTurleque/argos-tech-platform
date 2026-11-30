# Proposition : Refuser un document d'inventaire trop riche avant de le charger en mémoire

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Le changement `borner-imports-inventaire` a posé un plafond de 10 000 composants et de 64 niveaux d'imbrication sur toute lecture de SBOM ou de manifestes (INV-17). Sa conception prévoyait que le plafond soit appliqué « pendant la lecture JSON », pour arrêter le travail tôt [PROPOSITION — `/openspec/changes/borner-imports-inventaire/design.md`, D2]. La Javadoc de `PlafondsLecture` l'affirme aussi. En réalité, le lecteur construit l'arbre JSON du document entier (jusqu'à 20 Mio) avant de compter les composants : seule la profondeur est bornée pendant la lecture. Une SBOM de 20 Mio de composants minimaux est donc chargée en mémoire, pour une taille plusieurs fois supérieure à celle du document, avant d'être refusée. Plusieurs comptes en parallèle peuvent cumuler ces arbres dans un tas d'environ 600 Mio [EXISTANT — `/docs/audit/2026-11-30/findings.md`, AUD-PER-38, sévérité Faible].

Le sprint 1 de l'audit du 2026-11-30 fixe le critère de sortie : la lecture d'un import d'inventaire est bornée en mémoire avant la construction de l'arbre JSON, ce que vérifie un test sur un corps de plus de 10 000 composants [PROPOSITION — `/docs/audit/2026-11-30/sprints.md`, « Sprint 1 »].

## What Changes — Changements

- Un document qui dépasse le plafond de composants est refusé dès que la lecture atteint le composant de trop, sans que le reste du document soit analysé ni sa représentation complète construite (INV-18) [PROPOSITION — design.md, D1].
- La règle vaut pour la SBOM CycloneDX et pour le `package.json`, à l'import manuel comme depuis une forge. Le `requirements.txt` est déjà lu ligne à ligne, sans représentation complète [EXISTANT — `inventory/ManifestParser.requirements`].
- La documentation au plus près du code (Javadoc de `PlafondsLecture`, commentaire d'`application.properties`) dit ce que borne chaque réglage : la taille du document borne la mémoire de réception, et le plafond de composants borne l'analyse et l'écriture [PROPOSITION — design.md, D2].
- Plafonds, tailles maximales, statut `REJECTED` et motif restent ceux d'INV-17 [DÉCISION — porteur du projet, 2026-11-29, Q-2 à Q-4 de `borner-imports-inventaire`].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable : le comportement complète la capacité `inventaire-sbom`.

### Modified Capabilities — Capacités modifiées

- `inventaire-sbom` : ajout d'INV-18 (refus d'un document au-delà du plafond de composants avant son analyse complète).

## Périmètre

### Inclus

- Compte des composants par une pré-lecture en flux dans `inventory.PlafondsLecture`, avant la construction de l'arbre, pour `CycloneDxParser` et pour le `package.json` de `ManifestParser`.
- Test d'un document de plus de 10 000 composants qui prouve l'arrêt avant la fin du document.
- Javadoc, commentaire de réglage, fiche `inventaire-sbom` et arc42 §8.3.

### Exclu

- Abaisser `argos.inventory.max-document-bytes` (20 Mio) ou `quarkus.http.limits.max-body-size` (24M) : tailles conservées [DÉCISION — porteur du projet, 2026-11-29, Q-4 de `borner-imports-inventaire`].
- Recevoir le corps HTTP en flux : le document reste reçu en entier, dans la limite de sa taille maximale.
- Plafond global d'imports simultanés : non demandé par l'audit ; le débit par compte d'INV-16 est conservé.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Contributeur d'un espace | Importe une SBOM ou des manifestes ; reçoit le même refus qu'aujourd'hui, plus tôt | [EXISTANT — INV-13, INV-17] |
| Import planifié depuis les forges | Applique la même lecture | [EXISTANT — INV-07, INV-17-S4] |
| Exploitant | Voit la mémoire du serveur protégée contre un document trop riche | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Javadoc qui promet une lecture sans arbre complet | [EXISTANT] | `argos-server/src/main/java/io/argos/inventory/PlafondsLecture.java:12-14` |
| Arbre complet construit avant le compte | [EXISTANT] | `PlafondsLecture.java:56` (`lecteur.readTree(document)`) ; `CycloneDxParser.java:56-60`, `:127` |
| `package.json` lu en arbre complet, puis compté | [EXISTANT] | `inventory/ManifestParser.java:91-96` |
| Taille maximale d'un document : 20 Mio ; corps HTTP : 24M ; 6 imports par minute et par compte | [EXISTANT] | `application.properties:102`, `:110`, `:302` |
| Plafond appliqué « pendant la lecture JSON » | [PROPOSITION] | `/openspec/changes/borner-imports-inventaire/design.md`, D2 |
| Lecture bornée en mémoire avant l'arbre, prouvée par un test de plus de 10 000 composants | [PROPOSITION] | `/docs/audit/2026-11-30/sprints.md`, « Sprint 1 » ; AUD-PER-38 (action) |

## Écarts constatés

- `borner-imports-inventaire` (design.md D2, tasks.md 3.1) annonce un compte « pendant le parcours » ; le code compte pendant le parcours de l'arbre déjà construit. Ce changement réalise ce que D2 décrivait, sans modifier INV-17.
- INV-17 n'est pas encore dans la spec principale (`borner-imports-inventaire` n'est pas archivé) : INV-18 la complète, d'où une dépendance d'archivage (Workflow follow-up de tasks.md).

## Impact

- **Composants** (arc42 §5) : module `inventory` (lecture des documents d'inventaire).
- **Contrats d'interface** : aucun ; même statut `REJECTED` et même motif pour un refus de plafond.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : réduit l'effet d'un import abusif sur la mémoire du serveur (disponibilité).
- **Exploitation et observabilité** : aucun réglage nouveau.
- **Documentation durable à mettre à jour** : fiche `inventaire-sbom`, arc42 §8.3.
- **ADR** : aucun ; décision locale au module.

## Conception requise

Allégée : évolution locale de la lecture, sans changement de contrat.

## Questions ouvertes

Aucune : le critère de sortie du sprint demande la garantie mémoire et les valeurs des plafonds restent celles d'INV-17.
