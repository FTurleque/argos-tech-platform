---
name: feedback-veille-fusions
description: Plusieurs PR en fusion automatique — lancer une veille de fond qui remet à jour les PR en retard sur main
metadata:
  type: feedback
---

Dès que plusieurs PR attendent leur fusion automatique en même temps, lancer en arrière-plan une boucle qui lit leur état toutes les 90 secondes et appelle `gh api -X PUT repos/<dépôt>/pulls/<n>/update-branch` sur celles qui sont `BEHIND`, jusqu'à ce que toutes soient fusionnées.

**Why:** la règle « Protect main » exige une branche à jour avec `main` ; chaque fusion remet les autres PR en retard et aucun événement ne réveille la session. Le porteur a constaté l'attente le 2026-12-25 et a choisi cette veille de session plutôt qu'un workflow (une mise à jour par le jeton intégré ne relance pas la CI, il faudrait un jeton personnel).

**How to apply:** à chaque livraison de deux PR ou plus, voir [[feedback-pr-autopilot]]. Après une mise à jour, relancer en local le contrôle documentaire de chaque branche : un changement arrivé par `main` peut citer un nom que la branche a renommé.
