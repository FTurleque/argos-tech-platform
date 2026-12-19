---
id: DATA-0054
title: "PostgreSQL : stockage principal, recherche plein texte, migrations Flyway"
domain: data
rules: false
---

# PostgreSQL : stockage principal, recherche plein texte, migrations Flyway

- **Statut** : Accepté
- **Date** : 2026-12-19
- **Décideurs** : porteur du projet (consolidation validée le 2026-12-19, sens des décisions inchangé) ; décisions d'origine : ADR-0002 (cadrage ARGOS v2.4, acceptation du 2026-09-27, commit `228ace5e`, proposition du 2026-09-24), ADR-0015 (porteur du projet, acceptation du 2026-11-24, proposition du 2026-09-27), ADR-0032 (porteur du projet, acceptation du 2026-11-18, proposition du 2026-11-17)
- **Remplace** : [ADR-0002](archive/0002-postgresql-stockage-principal.md), [ADR-0015](archive/0015-postgresql-fts-pgvector.md), [ADR-0032](archive/0032-migrations-flyway.md)
- **Remplacé par** : —

## Context

ARGOS stocke des données relationnelles, des charges utiles externes variables, de l'historique et alimente la recherche. Multiplier les moteurs de données au MVP augmenterait la charge d'exploitation. La baseline v2.4 confirme PostgreSQL comme élément de la pile cible ([GEN-0019](GEN-0019-stack-java17-quarkus-vue3-postgresql.md)). Le MVP doit permettre recherche, filtrage et navigation sans chaîne RAG ni embeddings prématurés.

Le schéma est versionné par Flyway depuis la première version du serveur :

- extensions `quarkus-flyway` et `flyway-database-postgresql` (Flyway Community, Apache-2.0) ;
- `quarkus.flyway.migrate-at-start=true` et `quarkus.flyway.locations=db/migration` dans [`application.properties`](/argos-server/src/main/resources/application.properties) : le serveur applique les migrations en attente à son démarrage, avant de servir des requêtes ;
- la chaîne de migrations est l'ensemble des fichiers de `argos-server/src/main/resources/db/migration/` ; aucune migration répétable (`R__`), aucune annulation (`U__`), aucune migration Java.

Les migrations portent plus que des tables : privilèges par colonne, fonctions `SECURITY DEFINER` et politiques RLS ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)), recherche plein texte (V11). Le modèle physique est D-13 ([`d-13-modele-physique.md`](../diagrams/d-13-modele-physique.md)).

Le propriétaire du schéma, qui applique les migrations (`ARGOS_DB_OWNER`), est distinct du compte de connexion (`ARGOS_DB_USER`), sans droit de définition ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)). Aucun des deux n'a `CREATEROLE` : le rôle `argos_app` est créé en amont par `deploiement/postgres/initialiser-bases.sh` ; V2 ne le crée que s'il n'existe pas. Chaque `mvn verify` applique toutes les migrations sur une base vide (PostgreSQL 18 jetable, Dev Services). Le guide de déploiement demande une sauvegarde avant chaque mise à jour ([`synology-et-pc.md`](/docs/deploiement/synology-et-pc.md)). Plusieurs changements développés en parallèle reçoivent chacun un numéro de migration distinct, attribué avant le développement.

### Critères de décision

1. Robustesse transactionnelle, sauvegarde et restauration, coût d'exploitation : un seul moteur à opérer.
2. JSON flexible ; recherche suffisante pour les usages du MVP ; possibilité de RLS.
3. Réversibilité et besoin démontré de recherche sémantique.
4. Composant gratuit sous licence permissive ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)).
5. Fonctions PostgreSQL employées sans couche d'abstraction : RLS, `SECURITY DEFINER`, `tsvector`, index partiels.
6. Schéma identique sur le PC, le NAS et en test, sans étape manuelle ([GEN-0026](GEN-0026-hebergement-synology.md)) ; historique des migrations relisible en revue ; intégration Quarkus maintenue.

### Alternatives

- **PostgreSQL et moteur de recherche dédié dès le MVP** — fonctions de recherche spécialisées, mais synchronisation, exploitation et coûts en plus sans volumétrie prouvée. Étudiée à l'époque (ADR-0002).
- **Stockage documentaire principal** — schéma flexible, mais moins naturel pour les relations workspace, projet, technologie et pour des métriques cohérentes. Étudiée à l'époque (ADR-0002).
- **Recherche vectorielle ou RAG dès le MVP** — recherche sémantique plus riche, mais modèle d'embeddings et pipeline en plus, coût et complexité non justifiés. Étudiée à l'époque (ADR-0015).
- **Liquibase** — annulation déclarable et extension Quarkus, mais reprise des migrations existantes et de l'historique, abstraction peu utile pour un schéma propre à PostgreSQL, licence de l'édition communautaire à vérifier au regard du critère 4, migration d'outil sur une base déjà déployée. Étudiée à l'époque (ADR-0032).
- **Migrations par une étape d'exploitation distincte (Flyway en ligne de commande ou conteneur dédié)** — le serveur démarre sans droit `CREATEROLE`, mais étape manuelle ou conteneur de plus dans `compose.yaml`, risque d'écart entre le code déployé et le schéma, oubli lors d'une mise à jour sur le NAS. Étudiée à l'époque (ADR-0032).

## Decision

**PostgreSQL est le stockage principal ; la recherche est le plein texte PostgreSQL ; le schéma est versionné par des migrations SQL Flyway appliquées au démarrage.**

1. **Stockage principal.** PostgreSQL porte le stockage métier, JSONB et la recherche plein texte (FTS).
2. **Recherche.** Le MVP utilise PostgreSQL Full Text Search. `pgvector` et les embeddings ne sont introduits qu'après preuve qu'un cas d'usage ne peut pas être satisfait correctement par le FTS et les filtres structurés ; un jeu de requêtes métier représentatives, une mesure de pertinence et de latence précèdent toute activation.
3. **Migrations.** Le schéma est versionné par des migrations SQL Flyway dans `argos-server/src/main/resources/db/migration/`, appliquées au démarrage du serveur :
   - un fichier `V<n>__<sujet>.sql` par évolution, jamais modifié après sa fusion ; une correction passe par une nouvelle migration ;
   - un numéro attribué à chaque changement avant son développement ;
   - types PostgreSQL natifs, `varchar` plutôt que `char(n)` ;
   - toute table cloisonnée crée dans la même migration sa politique RLS et ses privilèges pour `argos_app`.

Le passage à plusieurs instances du serveur démarrant en même temps rouvre la décision sur l'application des migrations (étape d'exploitation distincte).

## Do's and Don'ts

### Do
- Écrire une nouvelle migration `V<n>__<sujet>.sql` pour toute évolution du schéma, au numéro attribué avant le développement.
- Créer, dans la migration d'une table cloisonnée, sa politique RLS et ses privilèges pour `argos_app`.
- Utiliser des types PostgreSQL natifs et `varchar` plutôt que `char(n)`.
- Mesurer pertinence et latence du FTS sur un jeu de requêtes métier représentatives avant d'activer `pgvector`.
- Faire une sauvegarde avant chaque mise à jour du déploiement.

### Don't
- Ne pas modifier ni supprimer une migration fusionnée.
- Ne pas introduire `pgvector`, des embeddings ni un moteur de recherche dédié sans preuve d'un besoin que le FTS et les filtres structurés ne satisfont pas.
- Ne pas donner à l'utilisateur de connexion un droit de définition du schéma ni `CREATEROLE` au propriétaire ou à la connexion.

## Consequences

### Positive
- Architecture simple : un seul moteur, transactions cohérentes, sauvegarde centralisée, cohérence avec Quarkus.
- Moins de composants pour la recherche ; architecture plus facile à tester et à exploiter.
- Aucun outil ni étape à ajouter au déploiement sur le NAS.
- Chaque `mvn verify` prouve que la chaîne complète s'applique sur une base vide.
- La sécurité du schéma (RLS, privilèges) est relue avec la table qu'elle protège.

### Negative
- La taille et l'indexation sont à surveiller.
- La recherche sémantique est différée ; un benchmark est à prévoir si la pertinence du FTS devient insuffisante.
- Aucun retour arrière automatique : la sauvegarde préalable à une mise à jour est la seule annulation.
- Les numéros de migration sont à coordonner entre branches parallèles.
- Les migrations historiques antérieures à la règle `varchar` restent inchangées : `char(64)` dans V3 et `char(64)` ajoutés par `V18__automatisation_collecte_et_abonnements.sql`.

### Risks
- PostgreSQL peut devenir insuffisant pour des besoins de recherche à très grande échelle : une migration partielle vers un moteur dédié est alors à étudier.
- Une migration en échec empêche le démarrage du serveur ; une migration longue retarde la disponibilité.
- La restauration d'une sauvegarde suivie d'un démarrage a été exercée sur PC (recette R-6 de [`recette-poste.md`](/docs/deploiement/recette-poste.md), 2026-11-24) et reste à rejouer sur le NAS ; preuves en arc42 [§7.6](../arc42/07-vue-deploiement.md#76-preuves).

### Réversibilité
Une migration ne s'annule pas : la correction passe par une nouvelle migration, le retour arrière par la restauration d'une sauvegarde. `pgvector` s'ajoute ensuite sans refonte du domaine.

## Compliance and Enforcement

### Automated Enforcement
- Hook `.claude/hooks/garde-ecriture.mjs` : refuse la modification d'une migration déjà présente sur la branche principale (migration fusionnée immuable) ; demande confirmation quand la fusion ne peut pas être établie.
- Tâche `changements` (« Garde des migrations ») de `.github/workflows/integration-continue.yml` : échoue si une migration fusionnée est modifiée ou supprimée ; seuls les ajouts passent.
- `mvn -B -f argos-server/pom.xml verify` : applique toute la chaîne sur un PostgreSQL 18 jetable (Dev Services) ; la somme de contrôle de Flyway détecte une migration modifiée après application.
- `argos-server/src/test/java/io/argos/api/comptes/CouvertureRlsTest.java` : toute table accessible à `argos_app` est soumise à la RLS, sauf les données de référence globales listées dans le test.
- `argos-server/src/test/java/io/argos/architecture/ProprieteTablesTest.java` : chaque table et chaque vue créée par les migrations a un module propriétaire.
- `scripts/verifier-docs.mjs` : l'inventaire des migrations d'arc42 §8.7 correspond aux fichiers du dossier.
- `.claude/scripts/numeros-libres.mjs` : liste les numéros de migration libres sur toutes les branches et tous les worktrees.
- `scripts/essai-sauvegarde-restauration.sh`, exécuté par l'intégration continue : essai de sauvegarde et de restauration.
- Aucun contrôle automatique de la règle `varchar` plutôt que `char(n)`, ni de la mesure de pertinence du FTS avant `pgvector`.

### Manual Enforcement
- La revue vérifie qu'une migration est un ajout, qu'elle porte les politiques RLS et les privilèges de ses tables cloisonnées, qu'elle n'emploie pas `char(n)` et que son numéro est celui attribué.
- La revue vérifie qu'aucune activation de `pgvector` ni aucun moteur de recherche dédié n'est introduit sans preuve mesurée du besoin.
- Avant une mise à jour du déploiement, la sauvegarde est faite ; la restauration suivie d'un démarrage reste à rejouer sur le NAS.

## References

- Remplace : [ADR-0002](archive/0002-postgresql-stockage-principal.md), [ADR-0015](archive/0015-postgresql-fts-pgvector.md), [ADR-0032](archive/0032-migrations-flyway.md)
- Exigences : F07, COL-03 et COR-07 (contraintes d'unicité en base), ACC-04 (RLS sous `argos_app`) ; scénarios qualité : QS-07, p95 < 500 ms hors IA
- Vues arc42 : [§4](../arc42/04-strategie-solution.md), [§5](../arc42/05-vue-blocs.md), [§7.6](../arc42/07-vue-deploiement.md#76-preuves), [§8.7](../arc42/08-concepts-transverses.md#87-persistance) ; baseline [`baseline-v2.4.md`](../baseline-v2.4.md) ; diagrammes D-11, D-13 ([`d-13-modele-physique.md`](../diagrams/d-13-modele-physique.md))
- Changement OpenSpec : [`formaliser-chaine-securite-poc`](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/design.md) (décision D4)
- Fichiers source : `argos-server/pom.xml`, `argos-server/src/main/resources/application.properties`, `argos-server/src/main/resources/db/migration/`, `deploiement/postgres/initialiser-bases.sh`
