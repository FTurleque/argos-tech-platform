---
name: feedback-reecrire-un-adr
description: Réécrire un ADR accepté sans changer la décision — comparer phrase à phrase avec origin/main et corriger les numéros de points cités par les specs
metadata:
  type: feedback
---

Une réécriture de forme d'un ADR accepté se relit contre la version de `origin/main` par un relecteur qui n'a pas écrit le texte, et les références à ses points numérotés se mettent à jour dans `openspec/specs/` et `docs/specifications/`.

**Why:** un ADR raccourci perd facilement une condition (« dès que », « au MVP », « proposé »), un risque accepté ou une lacune connue, et aucun contrôle ne vérifie le numéro d'un point cité ni la date d'acceptation recopiée dans arc42 §9. Le porteur accepte la fusion automatique d'une telle réécriture, à condition qu'aucune décision ne change de sens.

**How to apply:** chercher `<ID> … point <n>` et `décision <n>` dans les specs et les fiches après toute renumérotation ; toute obligation ou condition nouvelle se soumet au porteur. Voir [[feedback_adr_peu_nombreux]] et [[feedback_decisions]].
