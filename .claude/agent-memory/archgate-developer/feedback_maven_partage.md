---
name: maven-partage-worktree
description: un seul Maven à la fois par worktree — les relecteurs lancés en parallèle de `mvn clean verify` cassent le build
metadata:
  type: feedback
---

Ne lancer aucun relecteur (relecteur-serveur, relecteur-non-regression…) pendant qu'un `mvn clean …` tourne dans le même worktree, et ne pas lancer deux Maven en même temps : ils partagent `argos-server/target/`, et le `clean` de l'un efface les classes de l'autre.

**Why:** le 2026-12-10, un relecteur a lancé `mvn clean test` pendant le `clean verify` de `/verifier` : échec « Could not find resource …BaseInjoignableTest.class » et `jacoco.csv` absent, sans rapport avec le code ; il a fallu tout relancer.

**How to apply:** lancer `/relire` avant ou après `/verifier`, jamais pendant ; avant toute commande Maven, vérifier qu'aucune JVM ne tourne sur ce worktree (`Get-CimInstance Win32_Process -Filter "name='java.exe'"`, filtrer sur le chemin du worktree). Un échec de classe introuvable en plein build se diagnostique d'abord ainsi. Voir [[relance-ci]].
