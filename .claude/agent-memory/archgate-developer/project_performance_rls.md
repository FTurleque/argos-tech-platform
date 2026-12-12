---
name: performance-listes-sous-rls
description: Une lecture sur une grande table sous RLS paie la politique ligne par ligne ; mesurer avant de livrer
metadata:
  type: project
---

Sur une table cloisonnée par RLS, une lecture qui parcourt beaucoup de lignes évalue la politique (`argos_espace_lisible`) sur chacune, même si la page rendue est petite. Les tests fonctionnels et la CI ne le voient pas : seule la campagne `npm --prefix e2e run test:performance` le montre (cible PRF-07, p95 sous 500 ms).

**Why:** la pagination de « Ma veille » a porté son p95 à 920 ms, tests verts ; la lecture d'un impact par couple (espace, avis) sur un index partiel a ramené le p95 à 170 ms.

**How to apply:** lancer la campagne pour tout changement d'une lecture sur une grande table cloisonnée ; réduire les lignes évaluées par la requête et l'index. Changer la politique elle-même touche au cloisonnement (ADR-0016) : décision du porteur.

Le Keycloak du poste installé tient le port 8180 : lancer la campagne avec `_DEV_QUARKUS_KEYCLOAK_DEVSERVICES_PORT=8181` et `ARGOS_E2E_EMETTEUR=http://localhost:8181/realms/argos`, sans rien arrêter. Elle réécrit `docs/architecture/quality/mesure-performance-api-mcp.md`. Une autre compilation en cours sur le poste gonfle les p95 : comparer aussi des opérations non modifiées avant d'imputer un écart au changement.
