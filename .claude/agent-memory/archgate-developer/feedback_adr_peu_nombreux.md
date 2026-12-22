---
name: adr-peu-nombreux
description: ADR rares, filtrés et au format Archgate des applications voisines (minos) ; archgate check avant toute livraison touchant les ADR
metadata:
  type: feedback
---

Un ADR n'est écrit que pour une décision durable, entre options réelles, coûteuse à inverser. Cinquante et un ADR sans aucun archivé, c'était trop pour ARGOS (porteur, 2026-12-18) : le registre compte 19 ADR actifs, au format Archgate par domaine (GEN-0063, règle `.rules.ts` qui contrôle le nom, l'id, le préfixe, l'unicité du numéro, l'index, le titre, le statut et les sections) ; les ADR historiques sont dans `docs/project/history/adr/`. Références en lecture seule : `N:\workspace-dev\minos-code-intelligence` (`docs/architecture/adr/README.md`, section « Quand écrire un ADR », ADR `GEN-0073` sur le format, modèle de GEN-0063) ; les applications voisines de `N:\workspace-dev` comptent de 5 à 9 ADR (heimdall, jarvis, ai-toolkit-registry).

**Why:** j'ai livré une PR de documentation sans lancer `archgate check` et sans avoir regardé les autres applications comme le porteur l'avait demandé ; `archgate check` passait sans rien vérifier, aucun ADR d'ARGOS n'ayant de règle.

**How to apply:** avant d'écrire un ADR, passer le filtre de minos et préférer une exigence OpenSpec, arc42 ou une règle `.claude/rules/`. Avant toute livraison qui touche `docs/architecture/adr/`, lancer `archgate check` et `archgate adr list`. Sur une pratique du projet qui prête à doute, lire d'abord les applications voisines, sans rien y écrire. Voir [[feedback-nommage]] pour le même réflexe de contrôle avant livraison.
