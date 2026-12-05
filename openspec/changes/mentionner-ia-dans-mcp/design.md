# Conception : mentionner le contenu produit par l'IA dans l'outil MCP get_regulatory_changes

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — champs ajoutés à la sortie d'un outil MCP et résumé du modèle balisé par le composant existant ; seules les sections utiles sont remplies.

## Contexte technique

- [EXISTANT] `OutilsReglementaires.getRegulatoryChanges` lit `FichesReglementaires.fiches(...)`, garde les fiches validées des espaces de l'appelant et construit `FicheReglementaire(…, resumeValide = fiche.resume(), mentionValidation, titreOfficiel balisé)` (`argos-server/src/main/java/io/argos/mcp/OutilsReglementaires.java:37-39`, `:63-83`).
- [EXISTANT] `FichesReglementaires.Fiche` porte déjà `mentionIa` (« produit par l'IA » si `resume_origine = 'IA'`, absente sinon) et `mentionSource` (`regintel/FichesReglementaires.java:38-44` ; `regintel/FichesEnBase.java:127`, `:249-254`).
- [EXISTANT] `GET /api/v1/me/veille` rend ces deux mentions pour une fiche, `mentionIa` seulement si un résumé existe (`api/veille/CompositionVeille.java:258-263`).
- [EXISTANT] `BalisageExterne.baliser(source, texte)` rend un `TexteExterne` (nature `CONTENU_EXTERNE_NON_FIABLE`, source, texte tronqué, troncature, longueur d'origine) ; il balise déjà le titre officiel de la fiche (`argos-server/src/main/java/io/argos/mcp/BalisageExterne.java:25-35` ; `OutilsReglementaires.java`, méthode `restituer`).
- [EXISTANT] `mcp/ReglementaireMcpTest` vérifie les fiches validées et la mention de validation ; `mcp/ContratOutilsMcpTest` vérifie la liste des outils et leurs schémas.

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| IAG-05 (S1, par MCP) — inchangée | Contrats d'interface ; D1 | — |
| MCP-05 (modifiée, S2) | Contrats d'interface ; D2 ; INV-3 | — |

## Objectifs et non-objectifs

**Objectifs :**
- Un résumé de fiche venu du modèle porte « produit par l'IA » et la mention de source dans la réponse MCP.
- Un résumé rédigé par l'expert n'en porte pas.
- Un résumé venu du modèle est renvoyé balisé comme contenu externe et tronqué comme le titre officiel [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].

**Non-objectifs :**
- Changer le filtre des fiches (MCP-07), la limite de l'outil ou la composition de « Ma veille ».
- Baliser le résumé rédigé par l'expert : il reste en texte libre (seul le résumé du modèle est visé par la décision de Q-1).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| mcp-server | Recopie `mentionIa` et `mentionSource` de la fiche dans la sortie ; balise et tronque le résumé du modèle par `BalisageExterne` | Calculer lui-même l'origine du résumé | modifié |
| reg-intel | Fournit les mentions (inchangé) | — | existant |

## Modèle de domaine et invariants

- **INV-1** — `mentionIa` est présente dans la sortie MCP si et seulement si le résumé rendu vient du modèle (même règle que REST : présente seulement si un résumé existe).
- **INV-2** — `mentionSource` accompagne chaque fiche rendue.
- **INV-3** — Un résumé venu du modèle n'apparaît que dans un champ `TexteExterne`, tronqué à la même longueur que le titre officiel ; aucun champ en texte libre ne le reprend [DÉCISION — décision du porteur du projet, 2026-12-05 ; MCP-05-S2].

## Traitements et interactions

Non applicable — aucune interaction nouvelle ; DF-MCP-1 (`/docs/specifications/serveur-mcp.md`) reste valable.

## États et transitions

Non applicable — aucun cycle de vie.

## Contrats d'interface

| Élément | Valeur |
|---|---|
| Outil | `get_regulatory_changes` (sortie structurée `ChangementsReglementaires`) |
| Champs ajoutés à chaque fiche | `mentionIa` (texte, facultatif : présent si le résumé vient du modèle) ; `mentionSource` (texte : source, licence, date de mise à jour) |
| Résumé du modèle | champ `TexteExterne` (nature `CONTENU_EXTERNE_NON_FIABLE`, tronqué comme `titreOfficiel`), présent si le résumé vient du modèle ; `resumeValide` est alors absent [PROPOSITION — nom et forme du champ, D2] |
| Champs inchangés | `resumeValide` (résumé de l'expert), `mentionValidation`, `referenceOfficielle`, `lienOfficiel`, `titreOfficiel` balisé |
| Description de l'outil | précise qu'un résumé peut être produit par l'IA et le signale par `mentionIa` |
| Compatibilité | ajout de champs, qu'un client existant ignore ; un client qui lisait le résumé du modèle dans `resumeValide` le trouve désormais dans le champ balisé |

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

### D2 — Résumé du modèle dans un champ balisé distinct

- **Statut** : [DÉCISION — décision du porteur du projet, 2026-12-05] pour le balisage et la troncature du résumé du modèle (Q-1) ; [PROPOSITION] pour la forme du champ.
- **Choix** : un champ `TexteExterne` facultatif (nom proposé : `resumeIa`), construit par `BalisageExterne.baliser` avec la source de la fiche, présent seulement quand le résumé vient du modèle ; `resumeValide` ne porte plus que le résumé de l'expert.
- **Justification** : même traitement que le titre officiel (MCP-05) ; un texte produit à partir d'un texte externe peut en reprendre une consigne (risque R-11).
- **Alternatives écartées** : passer `resumeValide` en `TexteExterne` pour toutes les fiches — marquerait « non fiable » un résumé rédigé par l'expert ; garder le résumé du modèle aussi dans `resumeValide` — laisserait le texte non balisé dans la sortie.
- **Compromis** : un client qui lisait le résumé du modèle dans `resumeValide` doit lire le nouveau champ.
- **ADR** : non : application d'ADR-0014 et de MCP-05.

## Risques

- Un assistant ignore le champ `mentionIa` → la description de l'outil le signale ; risque résiduel accepté par IAG-05 (mention fournie, interprétation par le client).

## Écarts code / tests / specs / documentation

- IAG-05-S1 contre `OutilsReglementaires.java:76-80` : traité par ce changement.
- `/docs/specifications/passerelle-ia.md:120` (« Aucun outil MCP ne restitue de contenu produit par l'IA ») et `:61` (IAG-05 [EXISTANT] sans réserve) ; `/docs/specifications/profils-veille.md:235` (« ne restitue pas ces deux mentions ») ; `/docs/specifications/serveur-mcp.md:61` (sortie de l'outil sans les mentions) : corrigés par les tâches 2.1 à 2.3.
- Résumé du modèle rendu en texte libre (`resumeValide`) alors que MCP-05 modifiée l'exige balisé : traité par les tâches 1.4 et 1.5 [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].
- La mention IA est livrée par la PR #151 (`0cae69c`) avec `sourcesResumeIa` et sans `mentionSource` : écart avec INV-2 et D1 à rapprocher avant de cocher 1.1 et 1.2.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| IAG-05-S1 (MCP, résumé du modèle) | intégration | `mcp/ReglementaireMcpTest` : fiche validée à `resume_origine = 'IA'`, réponse avec `mentionIa` et `mentionSource` | à écrire |
| IAG-05-S1 (MCP, résumé de l'expert) | intégration | `mcp/ReglementaireMcpTest` : fiche à `resume_origine = 'EXPERT'`, sans `mentionIa`, avec `mentionSource` | à écrire |
| MCP-05-S2 | intégration | `mcp/ReglementaireMcpTest` : fiche validée à `resume_origine = 'IA'` dont le résumé dépasse la longueur maximale, rendu dans un champ `TexteExterne` tronqué, absent de `resumeValide` ; fiche à `resume_origine = 'EXPERT'`, résumé dans `resumeValide` | à écrire (échoue sur le code actuel) |
| Contrat de sortie | contrat | `mcp/ContratOutilsMcpTest` : schéma de sortie avec les champs ajoutés, dont le champ balisé | à adapter |

## Documentation durable impactée

- `/docs/specifications/passerelle-ia.md`, `/docs/specifications/profils-veille.md`, `/docs/specifications/serveur-mcp.md`.

## Questions ouvertes

Aucune. Q-1 de proposal.md est tranchée [DÉCISION — décision du porteur du projet, 2026-12-05] : le résumé du modèle est balisé comme contenu externe et tronqué comme le titre officiel, en plus de la mention IA (MCP-05 modifiée, D2).
