---
name: version-prompts-ia
description: incrémenter la version d'un prompt IA change des valeurs vues hors de aigateway (methode IA_V<n>, version_prompt, résumés conservés) — chercher les tests qui la figent
metadata:
  type: project
---

Une nouvelle version d'un prompt de `RegistrePrompts` se voit hors de la passerelle : le champ `methode` du résumé d'actualité (`IA_V<version>`), `ia_appel.version_prompt`, et la clé de `ia_resume` (les résumés de l'ancienne version ne sont plus lus et se reproduisent à la consultation, sur le sous-budget des résumés).

**Why:** les tests figeaient la version 1 à plusieurs endroits (`version_prompt = 1`, `equalTo("IA_V1")`, `new CleResume(…, 1)`) ; une seule assertion oubliée ne casse que le `mvn clean verify` avec Docker, pas le profil `sans-docker`.

**How to apply:** avant de livrer un prompt modifié, chercher `IA_V1`, `version_prompt = 1`, `versionPrompt()` et `CleResume(` dans `argos-server/src/test` et lire la version dans le registre (`production.version(tâche)`, `new RegistrePrompts().prompt(tâche)`) plutôt que de la recopier ; garder un seul test qui fige la version attendue. Voir [[maven-partage-worktree]].
