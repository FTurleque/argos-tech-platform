# Conception : mentionner la source des fiches dans l'outil MCP get_regulatory_changes

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — un champ ajouté à la sortie d'un outil MCP ; seules les sections utiles sont remplies.

## Contexte technique

- [EXISTANT] `OutilsReglementaires.getRegulatoryChanges` lit `FichesReglementaires.fiches(...)`, garde les fiches validées des espaces de l'appelant et les restitue (`FicheReglementaire`) avec `resumeValide`, `mentionValidation`, `mentionIa`, `sourcesResumeIa` et le titre officiel balisé (`argos-server/src/main/java/io/argos/mcp/OutilsReglementaires.java:39-45`, `:92-98`).
- [EXISTANT] `FichesReglementaires.Fiche` porte `mentionSource` (`regintel/FichesReglementaires.java:38-44` ; `regintel/FicheAnalyse#mentionSource`), absent de la sortie MCP.
- [EXISTANT] `GET /api/v1/me/veille` rend `mentionSource` pour une fiche (`api/veille/CompositionVeille.java:257`).
- [EXISTANT] `mcp/ReglementaireMcpTest` vérifie les fiches validées, la mention de validation et la mention d'un résumé venu du modèle ; `mcp/ContratOutilsMcpTest` vérifie la liste des outils et leurs schémas.

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| Aucune exigence modifiée (`skip_specs: true`) ; condition de la Licence Ouverte, ADR-0030 | Contrats d'interface ; D1 | — |

## Objectifs et non-objectifs

**Objectifs :**
- Chaque fiche rendue par MCP porte la mention de sa source, de sa licence et de la date de mise à jour des données.

**Non-objectifs :**
- Changer le filtre des fiches (MCP-07), la limite de l'outil ou la composition de « Ma veille ».
- Baliser le résumé comme contenu externe (Q-1 de proposal.md).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| mcp-server | Recopie `mentionSource` de la fiche dans la sortie | Composer lui-même la mention | modifié |
| reg-intel | Fournit la mention (inchangé) | — | existant |

## Modèle de domaine et invariants

- **INV-1** — `mentionSource` accompagne chaque fiche rendue.

## Traitements et interactions

Non applicable — aucune interaction nouvelle ; DF-MCP-1 (`/docs/specifications/serveur-mcp.md`) reste valable.

## États et transitions

Non applicable — aucun cycle de vie.

## Contrats d'interface

| Élément | Valeur |
|---|---|
| Outil | `get_regulatory_changes` (sortie structurée `ChangementsReglementaires`) |
| Champ ajouté à chaque fiche | `mentionSource` (texte : source, licence, date de mise à jour) |
| Champs inchangés | `resumeValide`, `mentionValidation`, `mentionIa`, `sourcesResumeIa`, `referenceOfficielle`, `lienOfficiel`, `titreOfficiel` balisé |
| Compatibilité | ajout d'un champ ; un client existant l'ignore |

## Persistance et intégrité

Non applicable — aucune donnée.

## Transactions, concurrence et idempotence

Non applicable — lecture seule.

## Sécurité et isolation

Aucun droit nouveau ; les fiches restent filtrées par validation et appartenance (MCP-04, MCP-07).

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable — champ déjà lu.

## Compatibilité, migration et retour arrière

Ajout d'un champ ; retour arrière par l'image précédente, sans donnée à reprendre.

## Décisions, alternatives et compromis

### D1 — Même champ que l'API REST

- **Statut** : [PROPOSITION]
- **Choix** : `mentionSource`, valeur fournie par `reg-intel`.
- **Justification** : une seule composition de la mention pour REST et MCP.
- **Alternatives écartées** : une mention unique en tête de réponse — la date de mise à jour des données diffère d'une fiche à l'autre.
- **Compromis** : aucun.
- **ADR** : non : décision locale.

## Risques

- Un assistant ignore le champ → la mention reste portée par la réponse ; son affichage dépend du client.

## Écarts code / tests / specs / documentation

- ADR-0030, méthode de validation : mention de la source et de la date de dernière mise à jour sur chaque fiche ; la sortie MCP ne la porte pas (`/docs/specifications/profils-veille.md`).
- Balisage du résumé (MCP-05) : Q-1 de proposal.md.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| Mention de la source par MCP | intégration | `mcp/ReglementaireMcpTest` : chaque fiche rendue porte `mentionSource` | à écrire |
| Contrat de sortie | contrat | `mcp/ContratOutilsMcpTest` : schéma de sortie avec le champ | à adapter |

## Documentation durable impactée

- `/docs/specifications/profils-veille.md`, `/docs/specifications/serveur-mcp.md`.

## Questions ouvertes

Q-1 de proposal.md (balisage MCP-05 du résumé) : ne change pas cette livraison.
