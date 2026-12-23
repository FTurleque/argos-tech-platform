---
paths:
  - "argos-server/src/main/resources/db/migration/**"
  - "deploiement/postgres/**"
---

# Migrations Flyway et base PostgreSQL

S'applique aux migrations du schéma et aux scripts d'initialisation de PostgreSQL. Références : DATA-0054 (Flyway), SEC-0055 (RLS, comptes et bases), [arc42 §8.7](../../docs/architecture/arc42/08-concepts-transverses.md#87-persistance), modèle physique [D-13](../../docs/architecture/diagrams/d-13-modele-physique.md). Procédure complète : skill `migration-flyway` ; relecture : agent `relecteur-donnees`.

## Fichier

- Nom : `V<n>__<sujet_en_snake_case>.sql`, sans zéro devant (`V35__index_cles_etrangeres_purgees.sql`). Ni migration répétable (`R__`), ni d'annulation (`U__`), ni migration Java.
- `<n>` : `node .claude/scripts/numeros-libres.mjs` (plus grand numéro de toutes les branches et worktrees, plus un), réservé avant le développement et consigné dans arc42 §8.7. Flyway refuse l'ordre désordonné : jamais de numéro pris dans un trou.
- Une migration fusionnée sur `main` est immuable : la correction passe par une nouvelle migration. Le hook `garde-ecriture` refuse l'écriture ; le job `changements` de la CI refuse tout statut autre qu'un ajout dans ce dossier.
- En-tête de commentaires `--` : changement OpenSpec, identifiants d'exigences, ADR, et retour arrière.

## Écriture SQL

- Mots-clés en majuscules, identifiants en `snake_case` minuscule.
- Noms : contrainte d'unicité `<table>_<colonnes>_uk`, contrainte de validation `<table>_<objet>_ck`, index `<table>_<objet>`, politique `<table>_<action>` (`_lecture`, `_creation`, `_modification`, `_suppression`) et `<table>_technique`.
- Types natifs PostgreSQL ; `varchar` ou `text` plutôt que `char(n)` (DATA-0054).
- La base visée est remplie : colonne `NOT NULL` avec défaut ou reprise des lignes existantes, contrainte d'unicité vérifiée sur l'existant, aucun verrou long ; index partiel quand le filtre est sélectif.
- Comparaison de date : l'instant est passé en paramètre par Java, pas `now()` (sauf horodatage pur `cree_le`, `updated_at`).

## Cloisonnement et droits (SEC-0055)

- Table qui porte un identifiant d'espace : clé étrangère vers `espace (id)`, `ALTER TABLE … ENABLE ROW LEVEL SECURITY`, politiques `FOR <commande> TO argos_app` sur `argos_espace_autorise(…)` (gestion : espace courant et membre) ou `argos_espace_lisible(…)` (veille : membre). Donnée personnelle : `proprietaire_id = argos_compte_courant()`. Rôle : `argos_role_dans(…) = 'ADMINISTRATEUR'`.
- Droits minimaux à `argos_app`, accordés table par table (`GRANT SELECT, INSERT …`), colonnes modifiables comprises (`GRANT UPDATE (nom) ON …`) ; aucun droit par défaut pour `argos_app`.
- Toute table sous RLS reçoit dans la même migration sa politique `<table>_technique` pour `argos_technique`, `USING` et `WITH CHECK` sur `argos_hors_contexte_utilisateur()` (`RolesBaseTest` ; modèle : la boucle de `V22`). `CouvertureRlsTest` refuse une table lisible par `argos_app` hors RLS.
- Fonction `SECURITY DEFINER` : `SET search_path = public, pg_temp` (schéma temporaire en dernier, `CheminDeRechercheDesFonctionsTest`), `REVOKE EXECUTE … FROM PUBLIC`, `GRANT EXECUTE` aux seuls rôles applicatifs qui l'emploient.
- Un rôle se crée de façon idempotente (`DO $$ … IF NOT EXISTS … CREATE ROLE … NOLOGIN NOSUPERUSER NOBYPASSRLS`). En production les rôles et les bases sont créés par `deploiement/postgres/initialiser-bases.sh` ; Flyway tourne sous le propriétaire, le serveur se connecte sous un rôle ni superutilisateur, ni propriétaire, ni `BYPASSRLS`.
- Lecture par un autre module : vue `security_invoker` publiée par le module propriétaire.

## Index, purge, performance

- Index pour chaque clé étrangère et chaque filtre de requête chaude ou de purge. `IndexClesEtrangeresPurgeesTest` ne contrôle que les clés vers une table purgée : les autres se vérifient par `EXPLAIN`.
- La RLS se paie à chaque ligne lue : une requête nouvelle sur une grande table se mesure sous `argos_app`.
- Une table resynchronisée depuis un fichier n'a d'index unique que sur sa clé de synchronisation ; l'unicité des autres colonnes se valide en amont, au chargement du fichier (modèle : `source_web_cle_catalogue_uk` de `V55` et `ValidateurSourcesEditoriales`, qui refuse une adresse répétée).
- Toute table nouvelle est classée dans `ConservationCompleteTest` (purge par une `RegleConservation`, exclusion motivée ou donnée de référence) ; un lot de purge lit par index (`PlansDesPurgesTest`).

## Dans la même pull request

- Propriétaire de la table dans `PROPRIETAIRES` de `ProprieteTablesTest` et dans arc42 §5.3.1.
- Ligne de la migration dans le tableau d'arc42 §8.7 et son retour arrière dans le paragraphe prévu (contrôle RI-2 de `verifier-docs`).
- Table purgée par une nouvelle `RegleConservation` : la règle entre dans la liste exacte de `ConservationTest`, ses tables dans `TABLES` et son index de la limite dans `INDEX_DE_LA_LIMITE` de `PlansDesPurgesTest`, et `JeuPurges` la peuple.
- Modèle physique D-13 à jour (liste des migrations et tables), et plage « V1 à V<n> » de sa ligne dans `docs/architecture/diagrams/README.md` (contrôle RI-15).
- Table de données de référence ajoutée à `TABLES_CONSERVEES` de `TestDb` si elle ne doit pas être vidée (`NettoyageBaseTest`).
- Migration qui transforme des données : test qui part de l'état précédent par `BaseJetable.migrer("<n-1>")` puis `migrer("<n>")` (modèles : `chain/MigrationV18Test`, `chain/MigrationV30Test`).

## Vérifier

- `mvn -B -f argos-server/pom.xml clean verify` (Docker) : chaîne complète sur base vide et tests d'architecture.
- `node scripts/verifier-docs.mjs`.
- Changement de `deploiement/postgres/` : `sh scripts/essai-garde-version-base.sh` et `sh scripts/essai-sauvegarde-restauration.sh` (Docker).
- Ne jamais lancer une migration d'essai contre la pile installée du poste (profil `idp-local`) : ses volumes portent des données réelles.
