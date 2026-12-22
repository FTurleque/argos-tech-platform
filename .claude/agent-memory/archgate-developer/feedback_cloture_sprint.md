---
name: feedback-cloture-sprint
description: Clore un sprint d'audit — contrôler le critère de sortie mot à mot dans le code, pas seulement les tâches cochées ; tout écart se soumet au porteur
metadata:
  type: feedback
---

Un sprint d'audit se déclare clos après contrôle de chaque clause de son « Critère de sortie » (`docs/project/audits/<date>/sprints.md`) dans le dépôt. Les tâches cochées et les changements archivés ne suffisent pas : un `design.md` peut avoir retenu moins que le critère.

**Why:** sur un écart entre le critère et le choix de conception, le porteur a choisi de tenir le critère à la lettre (2026-12-02, rendu Mermaid des archives).

**How to apply:** pour « finalise le sprint N » ou « le sprint N est-il clos ? » ; présenter l'écart par une question à choix, voir [[feedback-decisions]].

Désigner un sprint par la date de son audit : chaque mise à jour redécoupe les seuls constats restants en sprints renumérotés à partir de 1, tous ouverts par construction. Ne pas étiqueter « sprint N » une PR qui n'en traite qu'une partie, et redire qu'un sprint n'est pas clos avant de passer à un autre travail. **Why:** le porteur croyait le sprint 5 du 30/11 terminé et ne comprenait pas le tableau des sprints (2026-12-05).
