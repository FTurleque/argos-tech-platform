# Proposition : mentionner le contenu produit par l'IA dans l'outil MCP get_regulatory_changes

## Why — Pourquoi

L'outil MCP `get_regulatory_changes` renvoie le résumé d'une fiche réglementaire, qui peut venir du modèle, sans la mention « produit par l'IA » ni les mentions de source que l'API REST porte déjà ; un assistant reçoit ainsi un texte du modèle présenté comme seulement « validé par l'expert métier » [EXISTANT — `/docs/audit/2026-12-05/README.md`, AUD-QUA-39]. IAG-05 l'exige pourtant pour tout résumé « affiché […] ou renvoyé par MCP » [EXIGENCE — `/openspec/specs/passerelle-ia/spec.md`, IAG-05-S1]. La fiche `passerelle-ia` affirme à tort qu'aucun outil MCP ne restitue de contenu de l'IA, ce qui masquait l'écart [EXISTANT — AUD-DOC-47, passage sur la mention MCP].

## What Changes — Changements

- Chaque fiche renvoyée par `get_regulatory_changes` porte `mentionIa` (« produit par l'IA ») quand son résumé vient du modèle, absente sinon, et `mentionSource` (source, licence, date de mise à jour des données), à côté de la référence et du lien officiels déjà rendus [EXIGENCE — IAG-05 ; PROPOSITION — noms de champs repris de `GET /api/v1/me/veille`].
- Le résumé d'une fiche produit par le modèle est renvoyé dans un champ balisé comme contenu externe et tronqué comme le titre officiel (MCP-05), en plus de la mention IA ; aucun champ en texte libre ne le reprend [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].
- Test du scénario IAG-05-S1 par MCP : résumé produit par le modèle, puis résumé rédigé par l'expert [PROPOSITION — action d'AUD-QUA-39].
- Correction des fiches qui décrivent la mention MCP : `/docs/specifications/passerelle-ia.md` (écart « aucun outil MCP »), `/docs/specifications/profils-veille.md` (« ne restitue pas ces deux mentions »), `/docs/specifications/serveur-mcp.md` (sortie de `get_regulatory_changes`) [PROPOSITION — partie « mention » d'AUD-DOC-47].
- Ajout de champs à la sortie structurée de l'outil ; le résumé produit par le modèle quitte le champ en texte libre `resumeValide` pour un champ balisé [PROPOSITION — forme du champ, design.md D2].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable.

### Modified Capabilities — Capacités modifiées

- `serveur-mcp` : MCP-05 modifiée — le résumé produit par le modèle est balisé comme contenu externe et tronqué (scénario MCP-05-S2) [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].
- `passerelle-ia` : aucune exigence ne change ; IAG-05 couvre déjà la mention, MCP compris (IAG-05-S1).

## Périmètre

### Inclus

- Sortie de `get_regulatory_changes` (record `FicheReglementaire`), description de l'outil, test MCP d'IAG-05-S1, test MCP de MCP-05-S2 (résumé du modèle balisé et tronqué), test de contrat de la sortie.
- Fiches `passerelle-ia`, `profils-veille`, `serveur-mcp`.

### Exclu

- Autres passages d'AUD-DOC-47 (alertes, exploitation, radar, inventaire, recherche, corrélation, veille réglementaire) : changement `corriger-fiches-et-preuves-de-test`.
- Autres outils MCP : aucun ne restitue de contenu produit par le modèle [EXISTANT — `argos-server/src/main/java/io/argos/mcp/` ; résumés IA produits pour les alertes, les actualités et les fiches seulement, `/docs/specifications/passerelle-ia.md`].

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Assistant connecté au serveur MCP (et son utilisateur) | Distingue un résumé du modèle d'un résumé de l'expert, et voit la source | [EXIGENCE — IAG-05] |
| Expert métier | Sa validation reste signalée (`mentionValidation`), inchangée ; son résumé reste en texte libre | [EXISTANT — MCP-07] |
| Porteur du projet | A décidé le balisage et la troncature du résumé produit par le modèle (Q-1) | [DÉCISION — décision du porteur du projet, 2026-12-05] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Sortie MCP sans champ de mention IA ni de source ; résumé rendu tel quel | [EXISTANT] | `argos-server/src/main/java/io/argos/mcp/OutilsReglementaires.java:37-39` (record), `:76-80` (`fiche.resume()`) |
| Mention IA non nulle quand `resume_origine = 'IA'`, mention de source calculée | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/FichesEnBase.java:127`, `:249-254` ; `regintel/FicheAnalyse.java:21-22`, `:31` ; `regintel/FichesReglementaires.java:38-44` |
| Résumé de fiche produit par le modèle | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/PreparationFiches.java:209` |
| Mentions déjà restituées par REST pour une fiche | [EXISTANT] | `argos-server/src/main/java/io/argos/api/veille/CompositionVeille.java:258-263` ; `/docs/specifications/profils-veille.md` (« `GET /api/v1/me/veille` restitue […] `mentionIa` […] `mentionSource` ») |
| Mention « produit par l'IA » et sources, y compris par MCP | [EXIGENCE] | IAG-05, IAG-05-S1 (`/openspec/specs/passerelle-ia/spec.md`) ; ADR-0029 (Accepté) |
| Texte externe balisé dans la sortie MCP | [PROPOSITION] | MCP-05 (`/openspec/specs/serveur-mcp/spec.md`) |
| Résumé produit par le modèle balisé et tronqué comme le titre officiel, en plus de la mention IA | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-1) |

## Écarts constatés

- Preuves d'AUD-QUA-39 à HEAD 8ec6271 : `OutilsReglementaires.java:37-39` (audit : 36-40) et `:80` exacts ; `FichesEnBase.java:122` et `:234` ont bougé en `:127` et `:250` ; `/docs/specifications/profils-veille.md:223` est désormais la ligne 235.
- Passage d'AUD-DOC-47 : `/docs/specifications/passerelle-ia.md:120` (audit : 119) affirme qu'aucun outil MCP ne restitue de contenu de l'IA ; la ligne 61 de la même fiche tient IAG-05 pour [EXISTANT] sans réserve MCP ; `profils-veille.md:235` consigne l'écart sans constat.
- Le résumé d'une fiche, produit par le modèle à partir du texte officiel, sort du serveur MCP en texte libre, alors que le titre officiel est balisé comme externe (`balisage.baliser`, MCP-05) ; le balisage et la troncature du résumé sont décidés [DÉCISION — décision du porteur du projet, 2026-12-05 ; Q-1].
- La mention IA par MCP est livrée par la PR #151 (commit `0cae69c`) : `mentionIa` et `sourcesResumeIa` (adresses des textes officiels) dans `FicheReglementaire`, test dans `mcp/ReglementaireMcpTest` ; le champ `mentionSource` décrit ici n'y figure pas, et les tâches 1.1, 1.2 et 2.1 à 2.3 restent à rapprocher de cette livraison.

## Impact

- **Composants** (noms de arc42 §5) : mcp-server (sortie de l'outil) ; reg-intel inchangé (fournit déjà les mentions par `FichesReglementaires.Fiche`).
- **Contrats d'interface** : schéma de sortie de `get_regulatory_changes` enrichi de `mentionIa` (facultatif) et `mentionSource`, et d'un champ balisé `TexteExterne` pour le résumé produit par le modèle, qui ne figure plus dans `resumeValide` (design.md D2) ; un client qui lit `resumeValide` n'y trouve plus que le résumé de l'expert.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : aucun droit nouveau ; transparence sur l'origine du texte (ADR-0029).
- **Exploitation et observabilité** : aucune.
- **Documentation durable à mettre à jour** : `/docs/specifications/passerelle-ia.md`, `/docs/specifications/profils-veille.md`, `/docs/specifications/serveur-mcp.md`.
- **ADR** : ADR-0029 (Accepté) appliqué ; aucun nouvel ADR.

## Conception requise

Allégée — ajout de champs à la sortie d'un outil et balisage du résumé du modèle par le composant existant (`BalisageExterne`), sans modèle ni frontière nouvelle.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Le résumé d'une fiche produit par le modèle doit-il, comme le titre officiel, être balisé comme contenu externe et tronqué (MCP-05), ou suffit-il de la mention IA ? [DÉCISION — décision du porteur du projet, 2026-12-05] : il est balisé comme contenu externe et tronqué comme le titre officiel, en plus de la mention IA (MCP-05 modifiée, MCP-05-S2 ; tâches 1.4 et 1.5). | tranchée | — |
