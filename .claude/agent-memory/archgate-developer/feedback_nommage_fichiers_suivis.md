---
name: nommage-fichiers-suivis
description: verifier-nommage sans argument ne lit que les fichiers suivis par Git ; un fichier neuf non ajouté échappe au contrôle local
metadata:
  type: feedback
---

`node scripts/verifier-nommage.mjs` sans argument analyse `git ls-files` : un fichier Java ou TS neuf, pas encore ajouté à l'index, n'est pas contrôlé, et la CI le refuse ensuite.

**Why:** un identifiant de deux lettres dans une classe neuve a passé le contrôle local et fait échouer le job « Scripts, documentation et e2e ».

**How to apply:** lancer `verifier-nommage` après `git add` des fichiers neufs (ou les lui passer en argument), avant de pousser. Voir [[nommage]].
