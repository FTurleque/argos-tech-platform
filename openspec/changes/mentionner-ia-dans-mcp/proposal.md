# Proposition : mentionner la source des fiches dans l'outil MCP get_regulatory_changes

## Why — Pourquoi

L'outil MCP `get_regulatory_changes` rend des fiches tirées des archives JORF de la DILA, publiées sous Licence Ouverte, sans la mention de la source ni de la date de dernière mise à jour des données, que l'API REST porte (`mentionSource`) [EXISTANT — `/docs/specifications/profils-veille.md`]. L'ADR-0030 demande ces deux mentions sur chaque fiche [DÉCISION — ADR-0030, méthode de validation]. La mention d'un résumé produit par le modèle (IAG-05) est servie par `mentionIa` et `sourcesResumeIa` [EXISTANT — `mcp/ReglementaireMcpTest#iag05S1ResumeIaParMcpPorteLaMentionEtSesSources`].

## What Changes — Changements

- Chaque fiche rendue par `get_regulatory_changes` porte `mentionSource` (source, licence, date de mise à jour des données), à côté de la référence et du lien officiels [PROPOSITION — nom de champ repris de `GET /api/v1/me/veille`].
- Le résumé d'une fiche produit par le modèle est renvoyé dans un champ balisé comme contenu externe et tronqué comme le titre officiel (MCP-05), en plus de la mention IA ; aucun champ en texte libre ne le reprend [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].
- Tests écrits avant la correction.
- Ajout de champs à la sortie structurée de l'outil ; le résumé produit par le modèle quitte le champ en texte libre `resumeValide` pour un champ balisé [PROPOSITION — forme du champ, design.md D2].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable.

### Modified Capabilities — Capacités modifiées

- `serveur-mcp` : MCP-05 modifiée — le résumé produit par le modèle est balisé comme contenu externe et tronqué (scénario MCP-05-S2) [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].

## Périmètre

### Inclus

- Sortie de `get_regulatory_changes` (record `FicheReglementaire`) : `mentionSource` et résumé du modèle balisé ; tests MCP ; test de contrat de la sortie.
- Fiches `profils-veille` et `serveur-mcp`.

### Exclu

- Autres outils MCP : `get_technology_standard` et `check_dependency` restituent sans mention la justification d'une suggestion de standard rédigée par le modèle puis acceptée ; cet écart, consigné dans `/docs/specifications/passerelle-ia.md`, n'est pas traité par ce changement [EXISTANT — `argos-server/src/main/java/io/argos/catalog/standard/ReferentielEspace.java`].

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Assistant connecté au serveur MCP (et son utilisateur) | Voit la source et sa date de mise à jour | [DÉCISION — ADR-0030] |
| Expert métier | Sa validation reste signalée (`mentionValidation`), inchangée ; son résumé reste en texte libre | [EXISTANT — MCP-07] |
| Porteur du projet | A décidé le balisage et la troncature du résumé produit par le modèle (Q-1) | [DÉCISION — décision du porteur du projet, 2026-12-05] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Sortie MCP sans mention de la source | [EXISTANT] | `argos-server/src/main/java/io/argos/mcp/OutilsReglementaires.java:39-45` (record), `:92-98` |
| Mention de la source calculée par `reg-intel` | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/FicheAnalyse.java:57` ; `regintel/FichesReglementaires.java:38-44` |
| Mention rendue par REST | [EXISTANT] | `argos-server/src/main/java/io/argos/api/veille/CompositionVeille.java:257` ; `/docs/specifications/profils-veille.md` |
| Mention de la source et de la date de mise à jour sur chaque fiche | [DÉCISION] | `/docs/architecture/adr/0030-veille-reglementaire-expert-metier.md` |
| Texte externe balisé dans la sortie MCP | [PROPOSITION] | MCP-05 (`/openspec/specs/serveur-mcp/spec.md`) |
| Résumé produit par le modèle balisé et tronqué comme le titre officiel, en plus de la mention IA | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-1) |

## Écarts constatés

- Le résumé d'une fiche, produit par le modèle à partir du texte officiel, sort du serveur MCP en texte libre, alors que le titre officiel est balisé comme externe (`balisage.baliser`, MCP-05) ; le balisage et la troncature du résumé sont décidés [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].

## Impact

- **Composants** (noms de arc42 §5) : mcp-server (sortie de l'outil) ; reg-intel inchangé.
- **Contrats d'interface** : schéma de sortie de `get_regulatory_changes` enrichi de `mentionSource` et d'un champ balisé `TexteExterne` pour le résumé produit par le modèle, qui ne figure plus dans `resumeValide` (design.md D2) ; un client qui lit `resumeValide` n'y trouve plus que le résumé de l'expert.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : aucun droit nouveau.
- **Exploitation et observabilité** : aucune.
- **Documentation durable à mettre à jour** : `/docs/specifications/profils-veille.md`, `/docs/specifications/serveur-mcp.md` (en-tête, MCP-05, champs externes balisés).
- **ADR** : ADR-0030 et ADR-0014 (Acceptés) appliqués ; aucun nouvel ADR.

## Conception requise

Allégée — ajout de champs à la sortie d'un outil et balisage du résumé du modèle par le composant existant (`BalisageExterne`), sans modèle ni frontière nouvelle.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Le résumé d'une fiche produit par le modèle doit-il, comme le titre officiel, être balisé comme contenu externe et tronqué (MCP-05), ou suffit-il de la mention IA ? [DÉCISION — décision du porteur du projet, 2026-12-05] : il est balisé comme contenu externe et tronqué comme le titre officiel, en plus de la mention IA (MCP-05 modifiée, MCP-05-S2 ; tâches 2.5 et 2.6). | tranchée | — |
