---
name: maquettes-figma
description: Maquettes Figma des écrans web et desktop d'ARGOS, à mettre à jour avec tout lot qui change un écran ; quota d'appels du forfait Starter
metadata:
  type: reference
---

Les maquettes des écrans d'ARGOS sont dans un fichier Figma du porteur (pages « Écrans web », « Composants », « Archive », sections numérotées par groupe du menu). Le lien n'est pas écrit ici : le dépôt est public. Le retrouver par le connecteur Figma ou le demander au porteur.

**Why:** le porteur a demandé le 2026-12-12 que les maquettes suivent les écrans.

**How to apply:** un lot qui change un écran met sa maquette à jour, avec des données fictives. Le forfait Starter limite le nombre d'appels du connecteur : préparer le script entier avant d'appeler, grouper les captures, ne pas appeler pour une simple lecture.

Le porteur modifie aussi ce fichier à la main : relire les écrans et le composant « Barre » avant d'écrire, reprendre ses modifications dans l'IHM, ne jamais recréer un écran par-dessus. Quota épuisé : le fichier se lit dans le navigateur intégré, en lecture seule, par `?node-id=<écran>` ; aucun script dans la page.

Écrire sans quota : un plugin de développement local (`maquettes-figma.local/` du dépôt principal, ignoré par Git), importé dans Figma Desktop par « Plugins », « Développement », et lancé avec l'accord du porteur. Une session pilotée ne prépare pas ce plugin dans le dossier de notes partagé (refus du mode automatique) : elle remonte la maquette non faite au coordinateur. Un plugin ordinaire n'a ni `figma.createAutoLayout` ni `node.screenshot`. Relire chaque écran à 50 % après l'envoi, et le comparer à l'IHM.
