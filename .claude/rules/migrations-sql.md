---
paths:
  - "argos-server/src/main/resources/db/migration/**"
  - "deploiement/postgres/**"
---

# Migrations Flyway et base

Références : ADR-0032, ADR-0016, ADR-0035, [arc42 §8.7](../../docs/architecture/arc42/08-concepts-transverses.md#87-persistance). Procédure complète : skill `migration-flyway`.

- Une migration fusionnée est immuable : la correction passe par une nouvelle migration. L'intégration continue refuse tout autre changement qu'un ajout dans ce dossier.
- Le numéro `V<n>` est libre dans toutes les branches et tous les worktrees ouverts, pas seulement sur `main` : `node .claude/scripts/numeros-libres.mjs`.
- Aucune migration répétable (`R__`), d'annulation (`U__`) ni Java.
- Table portant un identifiant d'espace : clé étrangère vers `espace(id)`, `ENABLE ROW LEVEL SECURITY`, droits minimaux à `argos_app` (colonnes modifiables comprises), politiques sur `argos_espace_autorise` (gestion) ou `argos_espace_lisible` (veille).
- Toute table sous RLS reçoit sa politique `<table>_technique` dans la même migration (`RolesBaseTest`).
- Fonction `SECURITY DEFINER` : `search_path` fixé, droit d'exécution limité aux rôles qui l'emploient.
- Index pour chaque clé étrangère et chaque filtre de requête chaude ou de purge.
- Une migration qui transforme des données a un test qui part de l'état précédent (modèle : `chain/MigrationV18Test`).
- Dans la même pull request : ligne dans le tableau des migrations d'arc42 §8.7 avec le retour arrière, modèle physique D-13, `ProprieteTablesTest` et arc42 §5.3.1, purge dans `ConservationCompleteTest`.
