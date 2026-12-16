---
name: relance-ci
description: panne passagère de CI (HTTP 429 de Maven Central…) — relancer les seuls jobs en échec une fois l'exécution finie, jamais de commit vide
metadata:
  type: feedback
---

Sur une panne passagère de la CI (HTTP 429 de Maven Central, paquet du runner introuvable), aucun commit vide pour relancer. Attendre que l'exécution soit entièrement terminée, puis `gh run rerun <run-id> --repo FTurleque/argos-tech-platform --failed`. Au troisième 429 sur le même job, s'arrêter et envoyer au coordinateur le nom du job, l'étape et la dépendance refusée.

**Why:** un commit vide relance toute la CI (environ 30 minutes) au lieu du seul job en échec, et laisse un commit inutile dans l'historique de `main` (fusion en méthode « merge »). Consigne du coordinateur du sprint, 2026-12-10.

Un « 401 incorrect username or password » ou un « 429 too many failed login attempts » d'`auth.docker.io` (jobs E2E et Scripts) est une panne passagère du même ordre : le workflow ne se connecte pas à Docker Hub, il n'y a rien à corriger ; après trois échecs de suite, prévenir le coordinateur.

**How to apply:** à chaque événement Auto-fix d'échec, lire d'abord le journal du job. Une panne passagère se relance seule, une fois le run fini ; une erreur du code se corrige. Voir [[pr-autopilot]].
