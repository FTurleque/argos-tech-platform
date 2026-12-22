---
id: DATA-0054
title: "PostgreSQL : stockage principal, recherche plein texte, migrations Flyway"
domain: data
rules: false
---

# PostgreSQL : stockage principal, recherche plein texte, migrations Flyway

## Context

ARGOS stocke des données relationnelles, des réponses de sources à la forme variable et de l'historique, puis cherche dans l'ensemble. Une seule personne exploite l'instance, sur un NAS ([GEN-0026](GEN-0026-hebergement-synology.md)).

Le schéma porte plus que des tables : privilèges par colonne, politiques RLS et fonctions privilégiées ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)). Il doit être identique sur le PC, le NAS et en test. Plusieurs changements avancent en parallèle.

### Critères de décision

1. Un seul moteur à exploiter, à sauvegarder et à restaurer (critère décisif).
2. Transactions, JSON, recherche suffisante et RLS.
3. Fonctions de PostgreSQL employées sans couche d'abstraction.
4. Schéma appliqué sans étape manuelle et relisible en revue.
5. Licences permissives ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)).

### Alternatives

- **PostgreSQL et un moteur de recherche dédié** — synchronisation et exploitation en plus, sans volumétrie qui le justifie. Étudiée à l'époque (ADR-0002).
- **Stockage documentaire** — schéma flexible, mais relations entre espaces, projets et composants moins naturelles. Étudiée à l'époque (ADR-0002).
- **Recherche vectorielle dès le MVP** — modèle et chaîne d'indexation en plus, sans besoin démontré. Étudiée à l'époque (ADR-0015).
- **Liquibase** — abstraction peu utile pour un schéma propre à PostgreSQL, licence à vérifier, reprise de l'historique. Étudiée à l'époque (ADR-0032).
- **Migrations lancées à part** — étape ou conteneur de plus, écart possible entre le code et le schéma. Étudiée à l'époque (ADR-0032).

## Decision

**Statut : acceptée (2026-12-19).** Porteur du projet ; consolide ADR-0002 (2026-09-27), ADR-0015 (2026-11-24) et ADR-0032 (2026-11-18).

PostgreSQL porte tout : stockage, JSON et recherche. C'est l'option qui garde un seul moteur à exploiter.

1. **Stockage.** PostgreSQL est le stockage principal ; `JSONB` reçoit les contenus à la forme variable.
2. **Recherche.** Le plein texte de PostgreSQL et des filtres structurés. `pgvector` n'est activé qu'après la preuve, sur des requêtes métier mesurées, qu'ils ne suffisent pas.
3. **Migrations.** Flyway applique au démarrage du serveur les fichiers `V<n>__<sujet>.sql`. Une migration fusionnée ne change plus : une correction est une nouvelle migration. Son numéro est attribué avant le développement.
4. **Écriture.** Types natifs de PostgreSQL, `varchar` plutôt que `char(n)`. Une table cloisonnée crée sa politique RLS et ses privilèges dans la même migration.

Périmètre : base `argos` et ses migrations. Hors périmètre : comptes et rôles ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)), durées de conservation ([DATA-0056](DATA-0056-conservation-et-purge-des-donnees-journalisees.md)).

## Do's and Don'ts

### Do
- Prendre le numéro que donne `node .claude/scripts/numeros-libres.mjs`.
- Penser une migration pour une base déjà remplie.
- Sauvegarder avant chaque mise à jour du déploiement.

### Don't
- Ne pas modifier ni supprimer une migration fusionnée.
- Ne pas ajouter un moteur de recherche ou `pgvector` sans mesure du besoin.
- Ne pas donner au compte de connexion un droit sur le schéma, ni `CREATEROLE` à ce compte ou au propriétaire.

## Consequences

### Positive
- Un seul moteur à exploiter, une seule sauvegarde, des transactions cohérentes.
- Chaque build applique toute la chaîne de migrations sur une base vide.
- Les droits d'une table se relisent avec sa création.

### Negative
- Aucun retour arrière automatique : la sauvegarde préalable est la seule annulation.
- Les numéros de migration se coordonnent entre branches.
- La recherche ne comprend pas le sens des mots.
- Quelques migrations antérieures à la règle gardent `char(64)`.

### Risks
- Une migration en échec empêche le serveur de démarrer ; une migration longue retarde sa disponibilité.
- Une pertinence ou une latence insuffisante de la recherche déclenche l'étude de `pgvector` ou d'un moteur dédié.
- Plusieurs instances démarrant ensemble rouvrent le choix des migrations au démarrage.
- La restauration suivie d'un démarrage est éprouvée sur PC et reste à rejouer sur le NAS (arc42 [§7.6](../arc42/07-vue-deploiement.md#76-preuves)).

### Réversibilité
Une migration se corrige par une autre, ou par la restauration d'une sauvegarde. `pgvector` s'ajouterait sans refondre le domaine. Changer de moteur demanderait de réécrire le SQL, la RLS et la recherche.

## Compliance and Enforcement

### Automated Enforcement
- Tâche « Garde des migrations » de `.github/workflows/integration-continue.yml` et `.claude/hooks/garde-ecriture.mjs` : une migration fusionnée ne change pas.
- `mvn -B -f argos-server/pom.xml clean verify` : toute la chaîne sur un PostgreSQL jetable.
- `argos-server/src/test/java/io/argos/api/comptes/CouvertureRlsTest.java`, `argos-server/src/test/java/io/argos/architecture/ProprieteTablesTest.java` : RLS et module propriétaire de chaque table.
- `scripts/verifier-docs.mjs` : inventaire des migrations d'arc42 §8.7.
- Aucun contrôle automatique de `char(n)` ni de la mesure qui doit précéder `pgvector`.

### Manual Enforcement
- La revue vérifie qu'une migration est un ajout au numéro attribué, qu'elle porte ses politiques et ses privilèges, et qu'elle tient sur une base remplie.

## References

- Changement OpenSpec : [`formaliser-chaine-securite-poc`](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/design.md) (D4)
- Vues arc42 : [§8.7 Persistance](../arc42/08-concepts-transverses.md#87-persistance), [§8.10 Performance](../arc42/08-concepts-transverses.md#810-performance) ; [modèle physique D-13](../diagrams/d-13-modele-physique.md)
- Étude ou PR : [mesure de la recherche (QS-13)](../quality/mesure-qs13-recherche.md)
- Remplace : [ADR-0002](../../project/history/adr/0002-postgresql-stockage-principal.md), [ADR-0015](../../project/history/adr/0015-postgresql-fts-pgvector.md), [ADR-0032](../../project/history/adr/0032-migrations-flyway.md) · Remplacé par : —
