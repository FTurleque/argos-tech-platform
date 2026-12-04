---
name: superviseur-faux-positifs
description: Faux positifs connus du plugin code-supervisor 1.5.0 (longueur de fonction après une regex à guillemets impairs, déclarations TypeScript vues comme dupliquées) ; rejouer ses règles avant de corriger
metadata:
  type: project
---

Le plugin `code-supervisor` 1.5.0 (`ai-toolkit-registry`) produit deux familles de faux positifs, constatées le 2026-12-04 :
- une expression régulière JavaScript portant un nombre impair de guillemets (`/href="([^"]*)"/g`) est lue comme une chaîne non fermée : la fonction paraît finir bien plus loin (`faits`, 9 lignes, annoncée à 98) ;
- des déclarations de champs d'interfaces TypeScript sans logique (`argos-ui/src/api/veille.ts`) sont comptées comme blocs dupliqués ; seule la forme Java est exemptée.

**Why:** découper ou factoriser pour faire taire l'outil dégraderait le code ; chaque interface d'API décrit un schéma distinct (`tests/contrat-types.test.mjs`).

**How to apply:** avant de corriger une remontée, la reproduire avec les modules du plugin (`resources/supervisor/` : `source.extract_functions`, `rules_duplication.check`) et lire la fonction citée ; écarter avec la preuve. La correction de l'outil se fait dans son dépôt. Voir [[feedback-superviseur]].
