---
name: nouvelle-fonctionnalite
description: Mener une fonctionnalité ARGOS de bout en bout, de l'exigence OpenSpec au code testé, documenté et relu. À utiliser dès qu'on demande d'ajouter ou d'étendre un comportement du produit (écran, route d'API, outil MCP, collecte, alerte, réglage), même sans le mot « fonctionnalité ».
---

# Nouvelle fonctionnalité

## 1. Cadrer

- Lis la capacité concernée : `openspec/specs/<capacité>/spec.md`, `docs/specifications/<capacité>.md`, les changements actifs (`openspec list`).
- Lis les ADR applicables (`archgate adr list`, `archgate adr show <id>`) et arc42 §5 et §8.
- Une valeur (seuil, délai, volume, droit) absente des sources est une question au porteur, posée à choix, recommandation en premier. Ne l'invente pas.
- Dépendances : gratuites (choix du porteur) ; licence compatible, vérifiée et consignée, tout copyleft sur décision (ADR-0021).

## 2. Spécifier

Changement OpenSpec (`/openspec:propose`), schéma `detailed-uml` (`openspec/schemas/detailed-uml/`) : exigences `PRÉFIXE-NN`, scénarios `PRÉFIXE-NN-Sn` dont les refus et les pannes, tâches vérifiables, matrice de traçabilité. Fais valider avant d'implémenter.

Une décision structurante nouvelle devient un ADR `Proposé` (skill `adr-author`). Réserve dès la spécification les numéros d'ADR et de migration, libres dans toutes les branches et worktrees ouverts (`node .claude/scripts/numeros-libres.mjs`).

## 3. Concevoir

Écris pour chaque couche touchée : module propriétaire, dépendances de modules, tables et migration, contrat d'API ou MCP, droits et RLS, événements et leur style, frontières d'erreur, configuration, conservation, observabilité, IHM (quatre mises en page), desktop, documentation. Signale ce qui change un contrat ou un comportement existant : le desktop publié embarque l'IHM, une rupture du contrat REST casse les clients installés et se soumet au porteur avant d'être écrite.

Selon le cas, suis les skills `migration-flyway`, `point-api` et `source-externe`.

## 4. Implémenter par tranches

Pour chaque tâche : test d'abord (skill `ecrire-tests`), code minimal, test vert, puis la suivante. Réutilise `io.argos.commun`, les doublures de `testsupport` et les modules `src/contenu` de l'IHM avant d'écrire un mécanisme de plus. Une tâche n'est cochée qu'avec une preuve exécutée.

## 5. Vérifier et relire

`/verifier`, puis `/relire`. Un parcours critique nouveau a son test E2E (`e2e/README.md`).

## 6. Documenter

Fiche durable de la capacité, arc42, diagrammes et leur inventaire, guide de déploiement, `.env.example`, `e2e/README.md` ; `node scripts/verifier-docs.mjs`. L'archivage du changement attend une demande explicite.
