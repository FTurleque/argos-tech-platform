# Plan d'action (audit du 23/12/2026, après-midi)

L'ordre d'exécution est celui de `sprints.md` ; ce plan classe par urgence.

## Immédiat

Rien : plus de Critique, d'Élevé ni de Moyen.

## Court terme (1 mois)

- Jouer et consigner les recettes : connexion depuis un second poste (R-7), restauration sur le NAS (R-6, R-6b), installation du poste (AUD-DEP-38, M). C'est le seul constat dont aucun correctif de code ne tient lieu.
- Mettre à jour les maquettes Figma quand le quota du connecteur le permet, puis archiver charger-vues-ihm-a-la-demande (AUD-TST-41).
- Retirer le bloc HEIMDALL en double de .env.example et faire détecter les clés en double par `verifier-configuration` (AUD-DOC-60).
- Relancer `mvn clean verify` sur la CI pour confirmer la fermeture d'AUD-PER-47 du matin.

## Fond

Aucun chantier structurel : le graphe de dépendances est sans cycle ni violation.
