---
name: migration-flyway
description: Ajouter ou modifier le schéma PostgreSQL d'ARGOS (table, colonne, index, contrainte, politique RLS, droit, fonction, vue, reprise de données). À utiliser dès qu'un besoin touche la base, avant d'écrire le moindre SQL de migration.
---

# Migration Flyway

## Avant d'écrire

1. `node .claude/scripts/numeros-libres.mjs` donne le numéro. Vérifie aussi les réservations d'arc42 §8.7 et des changements OpenSpec actifs ; un numéro est réservé par changement avant son développement.
2. Lis la migration la plus proche du besoin, `V2__comptes_et_acces.sql` (contexte RLS) et `V22__roles_connexion_et_technique.sql` (politique technique).
3. Nom : `V<n>__description_en_francais.sql` dans `argos-server/src/main/resources/db/migration/`.

## Contenu

- La base visée est remplie : `NOT NULL` avec défaut ou reprise, contraintes uniques vérifiées sur l'existant, pas de verrou long.
- Table d'espace : clé étrangère `espace(id)`, `ENABLE ROW LEVEL SECURITY`, droits minimaux à `argos_app`, politiques `argos_espace_autorise` ou `argos_espace_lisible`.
- Toute table sous RLS : politique `<table>_technique` ouverte seulement hors contexte utilisateur.
- Index des clés étrangères, des filtres et des purges.
- Aucun `now()` comparé à une valeur calculée en Java : l'instant est un paramètre.

## Dans la même pull request

| Quoi | Où |
|---|---|
| propriétaire de la table | `ProprieteTablesTest`, puis arc42 §5.3.1 |
| purge ou exclusion motivée | `conservation.RegleConservation`, `ConservationCompleteTest` |
| preuve de la RLS sous `argos_app` | test dédié (modèle : `CouvertureRlsTest`, `CloisonnementTest`) |
| reprise de données | test depuis l'état précédent (modèle : `chain/MigrationV18Test`) |
| inventaire et retour arrière | tableau des migrations d'arc42 §8.7, numéro suivant annoncé |
| modèle physique | `docs/architecture/diagrams/d-13-modele-physique.md` |

## Vérifier

`mvn -B -f argos-server/pom.xml clean verify` (Docker), `node scripts/verifier-docs.mjs`, agent `relecteur-donnees`. Une base persistante ne reçoit que des branches intégrées : ne démarre pas la pile installée sur une migration non fusionnée.
