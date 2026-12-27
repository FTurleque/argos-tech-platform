# Tâches : retirer le doublon du modèle de configuration

<!-- AUD-DOC-60, skip_specs: true. `.env.example` n'est ni lu ni écrit par l'assistant. -->

## 1. Modèle de configuration

- [x] 1.1 Relire dans le code le comportement sans clé TMDB ni contact MusicBrainz, remettre au porteur du projet le texte de design.md D1 et recevoir `.env.example` corrigé — couvre AUD-DOC-60 — vérification : commit du porteur sur la branche

## 2. Contrôle (test d'abord)

- [x] 2.1 Variable en double : test dans `scripts/verifier-configuration.test.mjs` (doublon actif, doublon commenté, variable unique), puis contrôle — couvre AUD-DOC-60, INV-1 — vérification : test en échec puis vert ; `node scripts/verifier-configuration.mjs` sans erreur après 1.1
- [x] 2.2 Reporter DC-1 (activité du contrôle de configuration, doublon compris) dans la section « Diagrammes » de la fiche `/docs/specifications/exploitation-plateforme.md`, sous l'identifiant DF-EXP-n suivant libre, en trait plein une fois le contrôle livré, et l'inscrire à l'inventaire de `/docs/specifications/README.md` — couvre AUD-DOC-60, INV-1 ; partie : Exploitation et livraison — vérification : `node scripts/verifier-docs.mjs` sans erreur ; rendu du diagramme relu à la largeur d'une page

## 3. Vérifications d'intégration

- [x] 3.1 Valider le changement — vérification : `openspec validate corriger-doublon-modele-configuration --strict` réussit
- [x] 3.2 Rejouer les contrôles — vérification : `node --test scripts/*.test.mjs`, `node scripts/verifier-configuration.mjs`, `node scripts/verifier-nommage.mjs` et `node scripts/verifier-docs.mjs` sans erreur

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-60 | EXP-07 (inchangée) | D1, INV-1, DC-1 ; DF-EXP-8 | 1.1, 2.1 | `scripts/verifier-configuration.test.mjs` | réussi |

## Preuves

- 1.1, lecture du code (2026-12-27) : sans clé TMDB ni contact MusicBrainz, aucune requête ne part et la collecte est inactive (`CollecteSorties#collecterAvecBilan`, `CollecteMusique#collecterAvecBilan`) ; tests relus, non rejoués : `CollecteSortiesTest#sansCleLaCollecteEstInactive`, `CollecteMusiqueCreditsEtPassagesTest#sansContactAucuneRequeteNePart`. Le bloc HEIMDALL en double est retiré par le commit c299a596 du porteur du projet.
- 1.1, modèle corrigé par le porteur du projet (2026-12-27) : trois lignes d'explication commençaient par « # NOM=… » et comptaient comme des déclarations d'`ARGOS_OIDC_ISSUER_PUBLIC` et de `COMPOSE_PROFILES`.
- 2.1 (2026-12-27) : contrôle écrit après un test en échec ; `node scripts/verifier-configuration.mjs` sort en code 0 sur le modèle corrigé.
- 2.2 (2026-12-27) : DC-1 reporté en DF-EXP-8, avec les autres contrôles du script.
