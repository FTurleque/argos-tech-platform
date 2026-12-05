# Conception : mentionner la source des fiches dans l'outil MCP get_regulatory_changes

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — un champ ajouté à la sortie d'un outil MCP et résumé du modèle balisé par le composant existant ; seules les sections utiles sont remplies.

## Contexte technique

- [EXISTANT] `OutilsReglementaires.getRegulatoryChanges` lit `FichesReglementaires.fiches(...)`, garde les fiches validées des espaces de l'appelant et les restitue (`FicheReglementaire`) avec `resumeValide`, `mentionValidation`, `mentionIa`, `sourcesResumeIa` et le titre officiel balisé (`argos-server/src/main/java/io/argos/mcp/OutilsReglementaires.java:39-45`, `:92-98`).
- [EXISTANT] `FichesReglementaires.Fiche` porte `mentionSource` (`regintel/FichesReglementaires.java:38-44` ; `regintel/FicheAnalyse#mentionSource`), absent de la sortie MCP.
- [EXISTANT] `GET /api/v1/me/veille` rend `mentionSource` pour une fiche (`api/veille/CompositionVeille.java:257`).
- [EXISTANT] `BalisageExterne.baliser(source, texte)` rend un `TexteExterne` (nature `CONTENU_EXTERNE_NON_FIABLE`, source, texte tronqué, troncature, longueur d'origine) ; il balise déjà le titre officiel de la fiche (`argos-server/src/main/java/io/argos/mcp/BalisageExterne.java`, méthode `baliser` ; `OutilsReglementaires`, méthode `restituer`). Le résumé du modèle sort en texte libre dans `resumeValide`.
- [EXISTANT] `mcp/ReglementaireMcpTest` vérifie les fiches validées, la mention de validation et la mention d'un résumé venu du modèle ; `mcp/ContratOutilsMcpTest` vérifie la liste des outils et leurs schémas.

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| Condition de la Licence Ouverte, ADR-0030 (aucune exigence) | Contrats d'interface ; D1 | — |
| MCP-05 (modifiée, S2) | Contrats d'interface ; D2 ; INV-2 | — |

## Objectifs et non-objectifs

**Objectifs :**
- Chaque fiche rendue par MCP porte la mention de sa source, de sa licence et de la date de mise à jour des données.
- Un résumé venu du modèle est renvoyé balisé comme contenu externe et tronqué comme le titre officiel [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].

**Non-objectifs :**
- Changer le filtre des fiches (MCP-07), la limite de l'outil ou la composition de « Ma veille ».
- Baliser le résumé rédigé par l'expert : il reste en texte libre (seul le résumé du modèle est visé par la décision de Q-1).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| mcp-server | Recopie `mentionSource` de la fiche dans la sortie ; balise et tronque le résumé du modèle par `BalisageExterne` | Composer lui-même la mention ; calculer lui-même l'origine du résumé | modifié |
| reg-intel | Fournit la mention (inchangé) | — | existant |

## Modèle de domaine et invariants

- **INV-1** — `mentionSource` accompagne chaque fiche rendue.
- **INV-2** — Un résumé venu du modèle n'apparaît que dans un champ `TexteExterne`, tronqué à la même longueur que le titre officiel ; aucun champ en texte libre ne le reprend [DÉCISION — décision du porteur du projet, 2026-12-05 ; MCP-05-S2].

## Traitements et interactions

Non applicable — aucune interaction nouvelle ; DF-MCP-1 (`/docs/specifications/serveur-mcp.md`) reste valable.

## États et transitions

Non applicable — aucun cycle de vie.

## Contrats d'interface

| Élément | Valeur |
|---|---|
| Outil | `get_regulatory_changes` (sortie structurée `ChangementsReglementaires`) |
| Champ ajouté à chaque fiche | `mentionSource` (texte : source, licence, date de mise à jour) |
| Résumé du modèle | champ `TexteExterne` (nature `CONTENU_EXTERNE_NON_FIABLE`, tronqué comme `titreOfficiel`), présent si le résumé vient du modèle ; `resumeValide` est alors absent [PROPOSITION — nom et forme du champ, D2] |
| Champs inchangés | `resumeValide` (résumé de l'expert), `mentionValidation`, `mentionIa`, `sourcesResumeIa`, `referenceOfficielle`, `lienOfficiel`, `titreOfficiel` balisé |
| Compatibilité | ajout de champs, qu'un client existant ignore ; un client qui lisait le résumé du modèle dans `resumeValide` le trouve désormais dans le champ balisé |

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

### D2 — Résumé du modèle dans un champ balisé distinct

- **Statut** : [DÉCISION — décision du porteur du projet, 2026-12-05] pour le balisage et la troncature du résumé du modèle (Q-1) ; [PROPOSITION] pour la forme du champ.
- **Choix** : un champ `TexteExterne` facultatif (nom proposé : `resumeIa`), construit par `BalisageExterne.baliser` avec la source de la fiche, présent seulement quand le résumé vient du modèle ; `resumeValide` ne porte plus que le résumé de l'expert.
- **Justification** : même traitement que le titre officiel (MCP-05) ; un texte produit à partir d'un texte externe peut en reprendre une consigne (risque R-11).
- **Alternatives écartées** : passer `resumeValide` en `TexteExterne` pour toutes les fiches — marquerait « non fiable » un résumé rédigé par l'expert ; garder le résumé du modèle aussi dans `resumeValide` — laisserait le texte non balisé dans la sortie.
- **Compromis** : un client qui lisait le résumé du modèle dans `resumeValide` doit lire le nouveau champ.
- **ADR** : non : application d'ADR-0014 et de MCP-05.

## Risques

- Un assistant ignore le champ → la mention reste portée par la réponse ; son affichage dépend du client.

## Écarts code / tests / specs / documentation

- ADR-0030, méthode de validation : mention de la source et de la date de dernière mise à jour sur chaque fiche ; la sortie MCP ne la porte pas (`/docs/specifications/profils-veille.md`).
- Résumé du modèle rendu en texte libre (`resumeValide`) alors que MCP-05 modifiée l'exige balisé : traité par les tâches 2.5 et 2.6 [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| Mention de la source par MCP | intégration | `mcp/ReglementaireMcpTest` : chaque fiche rendue porte `mentionSource` | à écrire |
| MCP-05-S2 | intégration | `mcp/ReglementaireMcpTest` : fiche validée à `resume_origine = 'IA'` dont le résumé dépasse la longueur maximale, rendu dans un champ `TexteExterne` tronqué, absent de `resumeValide` ; fiche à `resume_origine = 'EXPERT'`, résumé dans `resumeValide` | à écrire (échoue sur le code actuel) |
| Contrat de sortie | contrat | `mcp/ContratOutilsMcpTest` : schéma de sortie avec `mentionSource` et le champ balisé | à adapter |

## Documentation durable impactée

- `/docs/specifications/profils-veille.md`, `/docs/specifications/serveur-mcp.md`.

## Questions ouvertes

Aucune. Q-1 de proposal.md est tranchée [DÉCISION — décision du porteur du projet, 2026-12-05] : le résumé du modèle est balisé comme contenu externe et tronqué comme le titre officiel, en plus de la mention IA (MCP-05 modifiée, D2).
