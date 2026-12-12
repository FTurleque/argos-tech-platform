---
name: feedback-sessions
description: Ne jamais archiver une session (ni laisser l'archivage automatique actif) avant la clôture réelle du changement ou du sprint ; toujours dire « Terminé » ou « Pas terminé »
metadata:
  type: feedback
---

Une session s'archive seulement quand le changement ou le sprint est réellement clos, pas quand sa PR fusionne. Chaque compte rendu dit d'emblée « Terminé » ou « Pas terminé », avec ce qui reste.

**Why:** le porteur s'est fâché (2026-12-02) : sessions archivées avant la fin du travail, et obligation d'intervenir à chaque fois pour savoir si c'était fini. Cause : le réglage « Auto-archive after PR merge or close » de l'application, passé à Off à sa demande.

**How to apply:** à chaque PR rattachée, vérifier que `auto_archive_on_close` est faux ; ne pas appeler `archive_session` sans demande ; le dire dans les consignes des sessions lancées. Voir [[feedback-pr-autopilot]] et [[feedback-cloture-sprint]].
