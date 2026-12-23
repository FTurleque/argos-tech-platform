# Tâches : retirer le doublon du modèle de configuration

<!-- AUD-DOC-60, skip_specs: true. `.env.example` n'est ni lu ni écrit par l'assistant. -->

## 1. Modèle de configuration

- [ ] 1.1 Relire dans le code le comportement sans clé TMDB ni contact MusicBrainz, remettre au porteur du projet le texte de design.md D1 et recevoir `.env.example` corrigé — couvre AUD-DOC-60 — vérification : commit du porteur sur la branche

## 2. Contrôle (test d'abord)

- [ ] 2.1 Variable en double : test dans `scripts/verifier-configuration.test.mjs` (doublon actif, doublon commenté, variable unique), puis contrôle — couvre AUD-DOC-60, INV-1 — vérification : test en échec puis vert ; `node scripts/verifier-configuration.mjs` sans erreur après 1.1

## 3. Vérifications d'intégration

- [ ] 3.1 Valider le changement — vérification : `openspec validate corriger-doublon-modele-configuration --strict` réussit
- [ ] 3.2 Rejouer les contrôles — vérification : `node --test scripts/*.test.mjs`, `node scripts/verifier-configuration.mjs`, `node scripts/verifier-nommage.mjs` et `node scripts/verifier-docs.mjs` sans erreur

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-60 | EXP-07 (inchangée) | D1, INV-1 | 1.1, 2.1 | `scripts/verifier-configuration.test.mjs` | à écrire |

## Preuves

Aucune à ce jour.
