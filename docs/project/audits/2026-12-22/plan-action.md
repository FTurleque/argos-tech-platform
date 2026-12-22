# Plan d'action (audit du 22/12/2026)

L'ordre d'exécution est celui de `sprints.md` ; ce plan classe par urgence.

## Immédiat

Rien de Critique ni d'Élevé. Borner dans le temps la lecture du corps des réponses externes (AUD-PER-47, S) : c'est la seule Moyenne du code, et un serveur qui se tait après les en-têtes bloque la tâche planifiée sans alerte.

## Court terme (1 mois)

- Mettre à jour la dépendance transitive du desktop (semver sous electron-updater, override 7.8.6 ou plus possible) et abaisser le seuil de la CI à « moderate » (AUD-DEP-40, S).
- Jouer et consigner les recettes : connexion depuis un second poste (R-7), restauration sur le NAS (R-6, R-6b), installation du poste (AUD-DEP-38, M). Solder les tâches OpenSpec livrées mais non cochées (AUD-TST-41).
- Dérouler le changement aligner-documentation-audit-2026-12-14 sur les nouveaux chemins : inventaires d'interfaces sortantes avec HEIMDALL (AUD-DOC-54, Moyenne), chiffres de synthèse, guide de déploiement, statut de l'ADR-0007 dans arc42 et .env.example (AUD-DOC-56 à 63, AUD-DOC-67).

## Fond

Aucun chantier structurel : le graphe de dépendances est sans cycle ni violation, et les fichiers démesurés du 14/12 sont découpés.
