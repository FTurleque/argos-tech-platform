---
name: feedback-pr-autopilot
description: Toute livraison en PR passe par le skill pr-autopilot, dès l'ouverture : suivi Auto-fix, fusion automatique, ménage
metadata:
  type: feedback
---

Pour livrer une branche, invoquer le skill `pr-autopilot` dès l'ouverture de la PR, et ne pas se contenter de `gh pr create`. Le skill rattache la PR, active le suivi Auto-fix et la fusion automatique (méthode « merge », comme les PR précédentes), puis fait le ménage après la fusion.

**Why:** le 2026-11-30, la PR du sprint 1 a été ouverte à la main, sans le skill : le porteur a dû activer lui-même Auto-fix, et la fusion automatique n'avait pas été posée.

**How to apply:** à chaque « livre sur une branche et une PR », y compris depuis une session lancée par une autre. Voir aussi [[feedback-cycle-lots]].
