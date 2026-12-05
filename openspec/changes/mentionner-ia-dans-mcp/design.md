# Conception : mentionner le contenu produit par l'IA dans l'outil MCP get_regulatory_changes

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — deux champs ajoutés à la sortie d'un outil MCP ; seules les sections utiles sont remplies.

## Contexte technique

- [EXISTANT] `OutilsReglementaires.getRegulatoryChanges` lit `FichesReglementaires.fiches(...)`, garde les fiches validées des espaces de l'appelant et construit `FicheReglementaire(…, resumeValide = fiche.resume(), mentionValidation, titreOfficiel balisé)` (`argos-server/src/main/java/io/argos/mcp/OutilsReglementaires.java:37-39`, `:63-83`).
- [EXISTANT] `FichesReglementaires.Fiche` porte déjà `mentionIa` (« produit par l'IA » si `resume_origine = 'IA'`, absente sinon) et `mentionSource` (`regintel/FichesReglementaires.java:38-44` ; `regintel/FichesEnBase.java:127`, `:249-254`).
- [EXISTANT] `GET /api/v1/me/veille` rend ces deux mentions pour une fiche, `mentionIa` seulement si un résumé existe (`api/veille/CompositionVeille.java:258-263`).
- [EXISTANT] `mcp/ReglementaireMcpTest` vérifie les fiches validées et la mention de validation ; `mcp/ContratOutilsMcpTest` vérifie la liste des outils et leurs schémas.

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| IAG-05 (S1, par MCP) — inchangée, `skip_specs: true` | Contrats d'interface ; D1 | — |

## Objectifs et non-objectifs

**Objectifs :**
- Un résumé de fiche venu du modèle porte « produit par l'IA » et la mention de source dans la réponse MCP.
- Un résumé rédigé par l'expert n'en porte pas.

**Non-objectifs :**
- Changer le filtre des fiches (MCP-07), la limite de l'outil ou la composition de « Ma veille ».
- Baliser le résumé comme contenu externe (Q-1 de proposal.md).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| mcp-server | Recopie `mentionIa` et `mentionSource` de la fiche dans la sortie | Calculer lui-même l'origine du résumé | modifié |
| reg-intel | Fournit les mentions (inchangé) | — | existant |

## Modèle de domaine et invariants

- **INV-1** — `mentionIa` est présente dans la sortie MCP si et seulement si le résumé rendu vient du modèle (même règle que REST : présente seulement si un résumé existe).
- **INV-2** — `mentionSource` accompagne chaque fiche rendue.

## Traitements et interactions

Non applicable — aucune interaction nouvelle ; DF-MCP-1 (`/docs/specifications/serveur-mcp.md`) reste valable.

## États et transitions

Non applicable — aucun cycle de vie.

## Contrats d'interface

| Élément | Valeur |
|---|---|
| Outil | `get_regulatory_changes` (sortie structurée `ChangementsReglementaires`) |
| Champs ajoutés à chaque fiche | `mentionIa` (texte, facultatif : présent si le résumé vient du modèle) ; `mentionSource` (texte : source, licence, date de mise à jour) |
| Champs inchangés | `resumeValide`, `mentionValidation`, `referenceOfficielle`, `lienOfficiel`, `titreOfficiel` balisé |
| Description de l'outil | précise qu'un résumé peut être produit par l'IA et le signale par `mentionIa` |
| Compatibilité | ajout de champs ; un client existant les ignore |

## Persistance et intégrité

Non applicable — aucune donnée.

## Transactions, concurrence et idempotence

Non applicable — lecture seule.

## Sécurité et isolation

Aucun droit nouveau ; les fiches restent filtrées par validation et appartenance (MCP-04, MCP-07). La mention signale l'origine du texte (ADR-0029).

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable — champs déjà lus.

## Compatibilité, migration et retour arrière

Ajout de champs ; retour arrière par l'image précédente, sans donnée à reprendre.

## Décisions, alternatives et compromis

### D1 — Mêmes champs que l'API REST

- **Statut** : [PROPOSITION]
- **Choix** : `mentionIa` et `mentionSource`, valeurs fournies par `reg-intel`.
- **Justification** : une seule règle d'origine du résumé (`FichesEnBase`) pour REST et MCP.
- **Alternatives écartées** : préfixer le texte du résumé par la mention — mélange donnée et métadonnée, casse les clients qui comparent le résumé ; retirer le résumé IA de la sortie MCP — perte d'information contraire à l'usage de l'outil.
- **Compromis** : aucun.
- **ADR** : non : décision locale.

## Risques

- Un assistant ignore le champ `mentionIa` → la description de l'outil le signale ; risque résiduel accepté par IAG-05 (mention fournie, interprétation par le client).

## Écarts code / tests / specs / documentation

- IAG-05-S1 contre `OutilsReglementaires.java:76-80` : traité par ce changement.
- `/docs/specifications/passerelle-ia.md:120` (« Aucun outil MCP ne restitue de contenu produit par l'IA ») et `:61` (IAG-05 [EXISTANT] sans réserve) ; `/docs/specifications/profils-veille.md:235` (« ne restitue pas ces deux mentions ») ; `/docs/specifications/serveur-mcp.md:61` (sortie de l'outil sans les mentions) : corrigés par les tâches 2.1 à 2.3.
- Balisage du résumé (MCP-05) : Q-1 de proposal.md.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| IAG-05-S1 (MCP, résumé du modèle) | intégration | `mcp/ReglementaireMcpTest` : fiche validée à `resume_origine = 'IA'`, réponse avec `mentionIa` et `mentionSource` | à écrire |
| IAG-05-S1 (MCP, résumé de l'expert) | intégration | `mcp/ReglementaireMcpTest` : fiche à `resume_origine = 'EXPERT'`, sans `mentionIa`, avec `mentionSource` | à écrire |
| Contrat de sortie | contrat | `mcp/ContratOutilsMcpTest` : schéma de sortie avec les deux champs | à adapter |

## Documentation durable impactée

- `/docs/specifications/passerelle-ia.md`, `/docs/specifications/profils-veille.md`, `/docs/specifications/serveur-mcp.md`.

## Questions ouvertes

Q-1 de proposal.md (balisage MCP-05 du résumé) : ne change pas cette livraison.
