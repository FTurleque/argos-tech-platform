---
name: feedback-cycle-lots
description: Cycle des lots OpenSpec ARGOS — pousser et ouvrir la PR sans redemander une fois le lot revérifié, puis enchaîner le lot suivant dès la PR ouverte
metadata:
  type: feedback
---

Une fois un lot revérifié (suites complètes, e2e, licences), pousser la branche d'intégration et ouvrir la PR sans redemander ; dès la PR ouverte, lancer le lot suivant en parallèle. La fusion est automatique, par le skill `pr-autopilot` ([[feedback-pr-autopilot]]), une fois toute la CI verte, E2E compris (décision du porteur, 2026-11-30). Les pull requests Renovate font exception (arc42 §8.11).

**Why:** l'utilisateur veut un flux continu de lots sans attendre une validation intermédiaire pour le push et la PR.

**How to apply:** ne pas poser la question « pousser ? » après la revérification ; suivre le gate SonarCloud par Auto-fix pendant que le lot suivant tourne ; la règle de branche exige les contrôles de la CI, E2E compris, et une branche à jour de `main` : mettre la branche à jour puis activer la fusion automatique. Contraintes inchangées : gratuit, licences permissives (voir [[cycle-lots-argos]]).
