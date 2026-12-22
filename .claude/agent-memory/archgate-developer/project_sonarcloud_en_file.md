---
name: project-sonarcloud-en-file
description: PR verte mais « BLOCKED » — SonarCloud, contrôle obligatoire, n'a pas analysé le dernier commit ; fermer et rouvrir la PR le déclenche en une minute
metadata:
  type: project
---

`main` exige « SonarCloud Code Analysis » sur le dernier commit et une branche à jour. Quand deux poussées se suivent, SonarCloud peut analyser le commit précédent et laisser le dernier en `queued` sans fin : la PR reste `BLOCKED`, CI verte.

**Why:** constaté le 2026-12-22 sur la PR 379 : 90 minutes d'attente sans analyse, puis analyse en moins de 90 secondes après fermeture et réouverture. Le passage en brouillon n'y change rien et coupe la fusion automatique ; `check-suites/rerequest` répond 404.

**How to apply:** une minute ou deux après la dernière poussée, lire les `check-runs` du commit de tête (application 12526). S'il en manque un, `gh pr close` puis `gh pr reopen`, puis réactiver la fusion automatique ; le faire tout de suite, car la CI repart aussi. Voir [[feedback_pr_autopilot]] et [[feedback_relance_ci]].
