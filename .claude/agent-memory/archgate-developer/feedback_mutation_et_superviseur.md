---
name: feedback-mutation-et-superviseur
description: Un essai de mutation en arrière-plan sur un fichier suivi fait lire au superviseur un fichier modifié exprès (faux positif critique)
metadata:
  type: feedback
---

Ne pas rendre la main pendant qu'un essai de mutation modifie un fichier suivi : le lancer au premier plan, restauration comprise, ou n'attendre son résultat qu'en sachant que le superviseur lira l'arbre de travail tel quel.

**Why:** le 2026-12-14, le hook du superviseur s'est déclenché à la fin d'un tour alors qu'un script en arrière-plan rétrécissait `application.properties` : remontée CRITICAL sur une configuration qui n'était pas celle du commit.

**How to apply:** pour un essai « le test échoue-t-il si la règle est affaiblie ? ». Devant une telle remontée, comparer avec `git show HEAD:<fichier>` et ne pas « corriger » le fichier que le script restaure lui-même. Voir [[superviseur]] et [[maven-partage-worktree]].
