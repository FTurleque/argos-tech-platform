# Assistant de développement

Le dépôt versionne une configuration pour Claude Code. Elle est facultative : aucune construction n'en dépend. Référence : [configuration de Claude Code](../../.claude/README.md).

## Demander la bonne chose

| Besoin | Demande |
|---|---|
| savoir où en sont les branches et les numéros libres | `/etat` |
| lancer les contrôles de ses fichiers | `/verifier` |
| faire relire une branche par plusieurs relecteurs | `/relire` |
| auditer un axe sans rien modifier | `/auditer <axe>` |
| livrer jusqu'à la fusion | `/livrer` |

Une fonctionnalité, un défaut, une migration, une route ou une source externe chargent d'eux-mêmes la procédure qui leur correspond.

## Ce qui encadre l'assistant

- Les **règles** de `.claude/rules/` se chargent selon les fichiers ouverts.
- Les **hooks** refusent une écriture dangereuse (secret, migration fusionnée, contrat généré) ou demandent une confirmation (licence, seuil de qualité, ADR accepté).
- `archgate check` compare le registre des ADR à ses règles.

Un hook n'accorde jamais de droit. Le code produit passe les mêmes contrôles et la même revue que les autres.

## Travailler à plusieurs sessions

Chaque session a sa propre copie de travail, dans `.claude/worktrees/`, et ne touche qu'à celle-ci. La copie principale reste sur `main`, propre. Les numéros d'ADR et de migration se demandent au script, qui lit toutes les copies.

Une installation réelle peut tourner sur le poste : ses volumes ne se touchent pas.
