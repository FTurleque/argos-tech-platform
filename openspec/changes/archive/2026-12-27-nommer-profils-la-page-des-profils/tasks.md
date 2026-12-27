# Tâches : nommer « Profils » la page des profils

Partie touchée : IHM, documentation durable.

## 1. IHM

- [x] 1.1 Faire attendre « Profils » au titre de niveau 1 dans `argos-ui/tests/vues/profil-artiste.spec.ts`, et constater l'échec — couvre PRF-19-S1, PRF-19-S3 — vérification : trois tests en échec, « expected 'Profil' to be 'Profils' »
- [x] 1.2 Corriger le titre dans `argos-ui/src/views/profil/ChoixProfils.vue` — couvre PRF-19 — vérification : `profil-artiste.spec.ts` passe
- [x] 1.3 Corriger le titre attendu par `e2e/captures/guide.spec.ts` — couvre PRF-19 — vérification : campagne de captures lancée sur le poste (`npm --prefix e2e test -- --project=captures`, Keycloak de test sur 8181), 9 tests réussis, dont celui qui attend le titre « Profils » ; la CI ne lance pas ce projet

## 2. Documentation durable

- [x] 2.1 Nommer la page « Profils » dans les fiches `profils-veille.md`, `profil-artiste.md`, `alertes-digests.md` et le registre — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 2.2 Régénérer la capture `profils.webp` du guide — vérification : image relue, 1440 × 900 px, le titre « Profils » y est lisible

## 3. Vérifications d'intégration

- [x] 3.1 `openspec validate --all --strict`, `node scripts/verifier-docs.mjs`, tests et typecheck de l'IHM — vérification : aucun échec

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PRF-19 | PRF-19-S1 | design.md, DC-1, D1 | 1.1, 1.2 | `argos-ui/tests/vues/profil-artiste.spec.ts` | écrit |
| PRF-19 | PRF-19-S3 | design.md, DC-1 | 1.1, 1.2, 1.3 | `argos-ui/tests/vues/profil-artiste.spec.ts` | écrit |

## Workflow follow-up

- Archiver le changement sur demande du porteur du projet.
