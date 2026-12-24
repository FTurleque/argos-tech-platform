# Spécifications et documentation

## Où écrire quoi

| Vous avez… | Écrivez-le dans |
|---|---|
| un comportement attendu | `openspec/specs/`, par un changement OpenSpec |
| un choix durable entre options réelles, coûteux à inverser | un [ADR](../architecture/adr/README.md#quand-écrire-un-adr) |
| la description d'un mécanisme | [arc42](../architecture/README.md#navigation-arc42) |
| le résumé d'une capacité, avec ses preuves | `docs/specifications/` |
| un mode d'emploi pour l'utilisateur ou l'exploitant | `docs/user/` |
| une marche à suivre pour développer | `docs/developer/` |
| une recette, un audit, un document remplacé | `docs/project/` |
| ce qui a changé et pourquoi | le commit et la pull request |

Une information n'a qu'une place ; les autres pages y renvoient.

## Conduire un changement avec OpenSpec

1. **Proposer** : `openspec/changes/<nom>/` contient `proposal.md`, `design.md`, `tasks.md` et les exigences modifiées. Une valeur que les sources ne donnent pas devient une question numérotée, jamais une hypothèse. `design.md` porte le tableau « Vues du changement » : les vues UML exigées selon ce qui change, chacune avec sa destination durable.
2. **Réaliser** : chaque exigence a un test qui la nomme, et `tasks.md` garde la preuve exécutée.
3. **Valider** : `openspec validate --all --strict`. Une exigence tient en 500 caractères.
4. **Archiver** : sur demande du porteur seulement.

Format détaillé : [guide OpenSpec](../specifications/guide-openspec-detailed-uml.md).

## Écrire un ADR

1. Vérifiez qu'il en faut un. La plupart des changements n'en demandent pas.
2. Prenez le numéro donné par `node .claude/scripts/numeros-libres.mjs`.
3. Choisissez le [gabarit](../architecture/adr/README.md#écrire-un-adr) le plus court qui explique le choix.
4. Laissez-le `proposé` : l'acceptation vient du porteur.
5. Ajoutez-le à l'index et à arc42 [§9](../architecture/arc42/09-decisions.md).

Un ADR accepté ne change pas de décision : un nouvel ADR le remplace.

## Écrire une page

- Décrivez l'état présent ; l'historique est dans Git.
- Une page de `docs/user/` se lit sans le dépôt : ni numéro de commit, ni commande de construction, ni chemin du code.
- Les diagrammes sont en Mermaid, dans la page qui les explique.
- Le [guide du portail](../user/portail.md) est produit par un script : modifiez le guide de l'application, pas le Markdown.

## Vérifier

```bash
node scripts/verifier-docs.mjs
archgate check
openspec validate --all --strict
```
