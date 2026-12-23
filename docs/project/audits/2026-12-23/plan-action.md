# Plan d'action (audit du 23/12/2026)

L'ordre d'exécution est celui de `sprints.md` ; ce plan classe par urgence.

## Immédiat

Rien de Critique ni d'Élevé, et plus aucune Moyenne dans le code : la lecture sans échéance des réponses externes est corrigée (AUD-PER-47). Relancer `mvn clean verify` sur la CI pour lever la réserve de cette fermeture.

## Court terme (1 mois)

- Mettre à jour la dépendance transitive du desktop (semver sous electron-updater, override 7.8.6 ou plus possible) et abaisser le seuil de la CI à « moderate » (AUD-DEP-40, S ; changement corriger-dependance-livree-desktop).
- Jouer et consigner les recettes : connexion depuis un second poste (R-7), restauration sur le NAS (R-6, R-6b), installation du poste (AUD-DEP-38, M). Solder les tâches OpenSpec livrées mais non cochées (AUD-TST-41).
- Dérouler les changements documentaires : inventaires d'interfaces sortantes avec HEIMDALL (AUD-DOC-54, Moyenne), chiffres de synthèse, guide de déploiement, statut de l'ADR-0007 dans arc42 et .env.example (AUD-DOC-56 à 63, AUD-DOC-67).

## Fond

Aucun chantier structurel : le graphe de dépendances est sans cycle ni violation.
