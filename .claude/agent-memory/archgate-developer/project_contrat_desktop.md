---
name: rupture-de-contrat-et-desktop-publie
description: Le client desktop embarque l'IHM ; une rupture de contrat REST casse la version publiée tant qu'une nouvelle n'est pas diffusée
metadata:
  type: project
---

Le desktop publié (étiquettes `desktop-v*`) embarque le `argos-ui/dist` de sa date. Changer la forme d'une réponse REST (tableau remplacé par une page, par exemple) casse ses vues face au nouveau serveur, même quand l'IHM web suit dans la même pull request.

**Why:** la version 0.1.0 plante sur la vue radar depuis que les suggestions sont paginées, et ne lit plus les dettes depuis leur pagination ; ni les tests ni la CI ne confrontent le desktop publié au serveur.

**How to apply:** avant une rupture de contrat, comparer avec le code à la dernière étiquette (`git show desktop-vX:argos-ui/src/...`), l'annoncer au porteur et dans la pull request, et lui demander si une version du desktop doit être publiée avec le serveur. Voir [[installation-poste]].
