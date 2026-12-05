# Proposition : mentionner la source des fiches dans l'outil MCP get_regulatory_changes

## Why — Pourquoi

L'outil MCP `get_regulatory_changes` rend des fiches tirées des archives JORF de la DILA, publiées sous Licence Ouverte, sans la mention de la source ni de la date de dernière mise à jour des données, que l'API REST porte (`mentionSource`) [EXISTANT — `/docs/specifications/profils-veille.md`]. L'ADR-0030 demande ces deux mentions sur chaque fiche [DÉCISION — ADR-0030, méthode de validation]. La mention d'un résumé produit par le modèle (IAG-05) est servie par `mentionIa` et `sourcesResumeIa` [EXISTANT — `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources`].

## What Changes — Changements

- Chaque fiche rendue par `get_regulatory_changes` porte `mentionSource` (source, licence, date de mise à jour des données), à côté de la référence et du lien officiels [PROPOSITION — nom de champ repris de `GET /api/v1/me/veille`].
- Test écrit avant la correction.
- Ajout d'un champ à la sortie structurée de l'outil : pas de rupture de contrat MCP.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable.

### Modified Capabilities — Capacités modifiées

Non applicable — aucune exigence modifiée. `skip_specs: true` dans `.openspec.yaml`.

## Périmètre

### Inclus

- Sortie de `get_regulatory_changes` (record `FicheReglementaire`), test MCP, test de contrat de la sortie.
- Fiches `profils-veille` et `serveur-mcp`.

### Exclu

- Autres outils MCP : `get_technology_standard` et `check_dependency` restituent sans mention la justification d'une suggestion de standard rédigée par le modèle puis acceptée ; cet écart, consigné dans `/docs/specifications/passerelle-ia.md`, n'est pas traité par ce changement [EXISTANT — `argos-server/src/main/java/io/argos/catalog/standard/ReferentielEspace.java`].
- Balisage du résumé comme contenu externe (MCP-05) : Q-1.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Assistant connecté au serveur MCP (et son utilisateur) | Voit la source et sa date de mise à jour | [DÉCISION — ADR-0030] |
| Expert métier | Sa validation reste signalée (`mentionValidation`), inchangée | [EXISTANT — MCP-07] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Sortie MCP sans mention de la source | [EXISTANT] | `argos-server/src/main/java/io/argos/mcp/OutilsReglementaires.java:39-45` (record), `:92-98` |
| Mention de la source calculée par `reg-intel` | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/FicheAnalyse.java:57` ; `regintel/FichesReglementaires.java:38-44` |
| Mention rendue par REST | [EXISTANT] | `argos-server/src/main/java/io/argos/api/veille/CompositionVeille.java:257` ; `/docs/specifications/profils-veille.md` |
| Mention de la source et de la date de mise à jour sur chaque fiche | [DÉCISION] | `/docs/architecture/adr/0030-veille-reglementaire-expert-metier.md` |
| Texte externe balisé dans la sortie MCP | [PROPOSITION] | MCP-05 (`/openspec/specs/serveur-mcp/spec.md`) |

## Écarts constatés

- Le résumé d'une fiche, produit par le modèle à partir du texte officiel, sort du serveur MCP en texte libre, alors que le titre officiel est balisé comme externe (`balisage.baliser`, MCP-05) : Q-1.

## Impact

- **Composants** (noms de arc42 §5) : mcp-server (sortie de l'outil) ; reg-intel inchangé.
- **Contrats d'interface** : schéma de sortie de `get_regulatory_changes` enrichi de `mentionSource` ; aucune rupture.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : aucun droit nouveau.
- **Exploitation et observabilité** : aucune.
- **Documentation durable à mettre à jour** : `/docs/specifications/profils-veille.md`, `/docs/specifications/serveur-mcp.md`.
- **ADR** : ADR-0030 (Accepté) appliqué ; aucun nouvel ADR.

## Conception requise

Allégée — ajout d'un champ à la sortie d'un outil, sans modèle ni frontière nouvelle.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Le résumé d'une fiche produit par le modèle doit-il, comme le titre officiel, être balisé comme contenu externe et tronqué (MCP-05), ou suffit-il de la mention IA ? | non : le balisage serait une tâche de plus | porteur du projet |
