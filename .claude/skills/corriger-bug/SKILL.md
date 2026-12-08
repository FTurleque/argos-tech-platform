---
name: corriger-bug
description: Corriger un défaut d'ARGOS avec un test de non-régression écrit avant la correction et la recherche des occurrences voisines. À utiliser pour tout bug, test en échec, CI rouge, remontée SonarCloud ou du superviseur, ou comportement inattendu, même quand la correction paraît évidente.
argument-hint: "[symptôme | test en échec | numéro de PR]"
---

# Corriger un bug

1. **Qualifier** : comportement attendu (scénario OpenSpec, ADR, arc42) et observé. Si aucune source ne dit l'attendu, demande au porteur.
2. **Reproduire par un test** qui échoue pour la bonne raison, au niveau le plus bas qui exhibe le défaut. Montre l'échec. Cause obscure : agent `diagnostiqueur`. Test délicat à écrire : agent `redacteur-tests`, qui rend le test en échec sans toucher au code de production.
3. **Remonter à la cause racine.** Une garde ajoutée à l'endroit du symptôme ne suffit pas si la donnée fautive naît plus haut.
4. **Corriger au plus juste.** Pas de refonte dans la même pull request. Les capteurs restent précis (arc42 §8.5).
5. **Chercher le même motif** ailleurs (`Grep`) : corrige les occurrences du même défaut, liste les autres.
6. **Prouver** : le test passe, puis `/verifier`.
7. **Prévenir** : pourquoi aucun contrôle ne l'a arrêté ? Quand la faute peut revenir, propose le contrôle qui l'empêchera (test d'architecture avec exemple négatif, règle de `scripts/`, invariant du hook `.claude/hooks/controle-apres-ecriture.mjs`, règle de `.claude/rules/`).
8. **Tracer** : identifiant de constat ou de scénario dans le test et le commit ; fiche et arc42 si le comportement documenté était faux. Un écart de recette ouvre un changement OpenSpec.

Rends : cause, correction, test (avant : échec ; après : succès), autres occurrences, ce qui reste à vérifier en conditions réelles.
