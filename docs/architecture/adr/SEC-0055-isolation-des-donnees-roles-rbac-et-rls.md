---
id: SEC-0055
title: "Isolation des données : rôles applicatifs, RBAC et RLS, comptes et bases"
domain: security
rules: false
---

# Isolation des données : rôles applicatifs, RBAC et RLS, comptes et bases

- **Statut** : Accepté
- **Date** : 2026-12-19
- **Décideurs** : porteur du projet (consolidation validée le 2026-12-19, sens des décisions inchangé) ; décisions d'origine : acceptation du 2026-11-24 (proposition du 2026-09-27) pour le cloisonnement des espaces ; décision Q-1 du changement `fiabiliser-sauvegarde-et-roles-base` du 2026-11-24 et acceptation du 2026-11-29 pour les comptes et les bases
- **Remplace** : [ADR-0016](archive/0016-workspace-rbac-rls.md), [ADR-0035](archive/0035-comptes-et-isolation-des-bases.md)
- **Remplacé par** : —

## Context

- Les signaux sont globaux, mais les abonnements, impacts, vues et statuts appartiennent à un espace d'équipe. ARGOS doit empêcher toute fuite de périmètre, notamment via REST et MCP.
- Argos et Keycloak (profil `idp-local`, [SEC-0057](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)) partagent une instance PostgreSQL 18 sur le Synology du porteur ([GEN-0026](GEN-0026-hebergement-synology.md)), avec une base chacun : `argos` et `keycloak`.
- Constat AUD-SEC-30 de l'audit du 2026-11-21 (révision `b142695`) : avec un compte commun, `POSTGRES_USER` de l'image, superutilisateur de l'instance, la compromission de l'une des applications donne la base de l'autre (clés de signature du royaume comprises) et l'accès aux fichiers du serveur. La RLS d'Argos ne tient alors qu'au `SET LOCAL ROLE argos_app` que pose chaque transaction d'un utilisateur ([`ContexteBase`](/argos-server/src/main/java/io/argos/commun/ContexteBase.java)), qu'un superutilisateur annule en revenant à son rôle initial.
- Argos applique ses migrations au démarrage ([DATA-0054](DATA-0054-postgresql-stockage-recherche-et-migrations.md)). Ses traitements de plateforme (collectes, imports, corrélation, diffusion des alertes, journaux) écrivent sans contexte utilisateur dans des tables sous RLS : le propriétaire d'une table échappe à ses politiques, un autre rôle n'y accède que par une politique qui le nomme.
- Le NAS (DS1522+, 8 Go) compte déjà la mémoire de chaque conteneur (AUD-PER-28).

### Critères de décision

1. Moindre privilège.
2. Politique d'autorisation cohérente entre portail, API et MCP.
3. Défense en profondeur.
4. Administration simple des rôles.
5. Aucun compte utilisé par une application n'est superutilisateur ni ne contourne la RLS (`rolsuper`, `rolbypassrls`).
6. Une application ne peut ouvrir de session que sur sa propre base.
7. Le compte de connexion d'Argos ne peut ni modifier le schéma ni lire un espace étranger en quittant `argos_app`.
8. Pas de conteneur ni de volume supplémentaire sur le NAS ; une seule procédure de sauvegarde et de restauration.
9. Les tests d'intégration s'exécutent avec les mêmes comptes que la production.

### Alternatives

- **Une instance ou base par équipe** — isolation forte, mais coût d'exploitation et duplication disproportionnés au MVP. Étudiée à l'époque (ADR-0016).
- **Instance PostgreSQL dédiée à Keycloak** — isolation la plus forte entre les deux applications, mais un conteneur, un volume et une sauvegarde de plus ; mémoire du NAS ; deux instances à mettre à jour et à restaurer ; complexité élevée pour un usage personnel. Étudiée à l'époque (ADR-0035).

## Decision

Cloisonnement des espaces : **RBAC dans l'application**, relié aux identités OIDC, renforcé par **PostgreSQL Row Level Security**. Comptes et bases : **rôles dédiés dans l'instance partagée**. Décision du porteur du projet du 2026-11-24 pour les comptes.

1. **RBAC applicatif** : les services vérifient systématiquement l'espace ; les rôles sont lecteur, contributeur, administrateur d'espace et administrateur plateforme.
2. **RLS** : PostgreSQL cloisonne les données d'espace en garde-fou.
3. **Superutilisateur d'administration** (`ARGOS_DB_ADMIN_USER`, défaut `argos_admin`) : `POSTGRES_USER` de l'image, réservé à l'initialisation, à la sauvegarde et à la restauration, depuis l'intérieur du conteneur.
4. **Keycloak** : rôle `keycloak` (`LOGIN NOSUPERUSER NOBYPASSRLS`), propriétaire de la seule base `keycloak`.
5. **Propriétaire de la base Argos** (`ARGOS_DB_OWNER`, défaut `argos`, `NOSUPERUSER`) : possède le schéma et applique les migrations ; Flyway s'y connecte avec ses propres identifiants (`quarkus.flyway.username` et `password`).
6. **Rôle de connexion d'Argos** (`ARGOS_DB_USER`, défaut `argos_connexion`, `NOSUPERUSER NOBYPASSRLS`, propriétaire d'aucun objet), membre :
   - d'`argos_app` sans en hériter les droits (`INHERIT FALSE, SET TRUE`) : il y bascule dans chaque transaction d'un utilisateur ;
   - d'`argos_technique`, dont il hérite les droits : lecture et écriture de toutes les tables sauf l'historique des migrations, aucun droit sur le schéma.
7. **RLS des traitements de plateforme** : chaque table sous RLS porte une politique `<table>_technique` pour `argos_technique`, ouverte seulement hors de tout contexte utilisateur (`argos_hors_contexte_utilisateur()` : compte, sujet, e-mail et espace courants vides). Une session d'utilisateur qui quitte `argos_app` par `RESET ROLE` garde son contexte et ne lit plus aucune ligne cloisonnée. Toute nouvelle table sous RLS reçoit cette politique dans sa migration.
8. **Bases fermées** : `CONNECT` retiré à `PUBLIC` sur les deux bases ; seul le rôle de connexion d'Argos est autorisé en plus du propriétaire sur la base `argos`.
9. Les rôles et les bases sont créés au premier démarrage du volume par [`deploiement/postgres/initialiser-bases.sh`](/deploiement/postgres/initialiser-bases.sh) ; les droits d'`argos_technique` et ses politiques, par la migration `V22__roles_connexion_et_technique.sql`. Une installation existante passe aux comptes distincts par sauvegarde et restauration sur un volume neuf ([guide de déploiement](/docs/deploiement/synology-et-pc.md#passer-aux-comptes-de-base-distincts)) : le compte initial y est le superutilisateur créé avec le volume, que PostgreSQL ne permet pas de rétrograder.

## Do's and Don'ts

### Do
- Vérifier l'espace dans chaque service, en plus de la RLS.
- Donner à chaque nouvelle table sous RLS sa politique `<table>_technique` dans sa migration.
- Appliquer les migrations sous le propriétaire de la base Argos et exécuter l'application sous le rôle de connexion.
- Réserver `argos_admin` à l'initialisation, à la sauvegarde et à la restauration, depuis l'intérieur du conteneur.
- Exécuter les tests d'intégration avec les comptes et le script d'initialisation de production.

### Don't
- Ne donner à aucun compte applicatif `rolsuper` ni `rolbypassrls`.
- Ne pas faire du rôle de connexion d'Argos le propriétaire d'un objet, ni lui donner de droit sur le schéma.
- Ne pas laisser un rôle ouvrir une session sur la base d'une autre application.
- Ne pas laisser `CONNECT` à `PUBLIC` sur les bases `argos` et `keycloak`.
- Ne pas ouvrir la politique `<table>_technique` à une session qui a un contexte utilisateur.

## Consequences

### Positive
- Défense en profondeur, un modèle unique d'autorisation, une architecture mutualisée.
- Une injection SQL dans Argos ne donne ni la base de Keycloak, ni l'accès aux fichiers du serveur, ni la modification du schéma ; dans Keycloak, elle ne donne pas la base d'Argos.
- La RLS d'une session d'utilisateur ne dépend pas du seul `SET LOCAL ROLE`.
- Les tests Maven appliquent les migrations sous le propriétaire et exécutent l'application sous le rôle de connexion, avec le script d'initialisation de production (Dev Services).
- `argos_technique` lit toutes les lignes hors contexte utilisateur, comme le propriétaire des tables : les traitements de plateforme gardent leur portée.

### Negative
- Politiques RLS à tester et à maintenir ; attention particulière aux traitements batch et aux comptes techniques.
- Quatre mots de passe de base à gérer dans `.env`.
- Une installation existante demande une migration manuelle de son volume (sauvegarde, volume neuf, restauration).
- La politique hors contexte utilisateur repose sur des paramètres de transaction qu'une instruction injectée peut effacer avant de quitter `argos_app` : elle double la bascule sans remplacer le contrôle d'accès du service (défense en profondeur). Contre une injection SQL, la protection du rôle de connexion tient à ce qu'il ne peut pas faire (schéma, base de Keycloak, fichiers du serveur), non à la RLS ; deux pools de connexions distincts, l'un réduit à `argos_app`, la renforceraient.

### Risks
- Un oubli de droit sur une nouvelle table bloque un traitement ; les tests le couvrent.
- L'instance reste un point de défaillance commun aux deux applications ; la sauvegarde exporte les deux bases à chaque exécution.
- Les bases jetables des tests Maven (Dev Services) et de la pile e2e sont en authentification « trust », le même script d'initialisation y créant les rôles sans mot de passe : le dépôt ne contient aucun mot de passe de base. Celle de la pile e2e n'est joignable que de la machine ; celle des tests Maven est publiée par Testcontainers sur un port aléatoire, en général sur toutes les interfaces du poste ou de l'exécuteur d'intégration continue, pendant la durée des tests. Elle ne contient que des données de test.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/api/comptes/RolesBaseTest.java` (EXP-05-S1 à S5 et couverture des politiques techniques), sur une base initialisée par le script de production : connexions croisées refusées, aucun superutilisateur applicatif, abandon du rôle restreint sans effet, schéma hors de portée du rôle de connexion, migrations sous le propriétaire et requêtes sous le rôle de connexion, politique technique sur toute table sous RLS.
- `argos-server/src/test/java/io/argos/api/comptes/CouvertureRlsTest.java` : toute table accessible au rôle applicatif est sous RLS, le rôle applicatif n'a aucun privilège de contournement, aucune ligne n'est lisible sans contexte, les vues appliquent la RLS de l'appelant, le contexte est local à la transaction.
- `argos-server/src/test/java/io/argos/architecture/ProprieteTablesTest.java` : chaque table et chaque vue des migrations a un module propriétaire ; les préférences d'un utilisateur ne se lisent que par le service de `workspace`.
- `argos-server/src/test/java/io/argos/architecture/SubscriptionIsolationTest.java`, `SuiviIsolationTest.java` et `PreferencesIsolationTest.java` : la gestion des abonnements, les suivis d'un profil et les préférences ne dépendent d'aucune classe de rôle, d'appartenance ou de sécurité.
- `scripts/essai-sauvegarde-restauration.sh` : restauration sous le propriétaire de chaque base.

### Manual Enforcement
- La revue vérifie qu'une migration qui crée une table sous RLS ajoute sa politique `<table>_technique` et les droits d'`argos_technique`.
- La revue vérifie que tout accès à un espace passe par la vérification de l'espace du service, y compris pour REST et MCP, et que les refus sont journalisés.
- Exercice de restauration de bout en bout et migration d'une installation existante, consignés dans les tâches du changement `fiabiliser-sauvegarde-et-roles-base`.

## References

- Exigences : F08, F10, F12 ; EXP-05 (fiche [`exploitation-plateforme`](/docs/specifications/exploitation-plateforme.md)) ; ACC-04 (cloisonnement).
- Scénarios qualité : QS-14 ([`scenarios.md`](../quality/scenarios.md)) ; tentative d'accès à un autre espace refusée et journalisée.
- Diagrammes : D-11 ([`d-11-deploiement-cible.md`](../diagrams/d-11-deploiement-cible.md)), D-12 ([`d-12-frontieres-confiance.md`](../diagrams/d-12-frontieres-confiance.md)).
- Changement OpenSpec : [`fiabiliser-sauvegarde-et-roles-base`](/openspec/changes/archive/2026-11-24-fiabiliser-sauvegarde-et-roles-base/proposal.md) ; constat AUD-SEC-30.
- Vues arc42 : [`08-concepts-transverses.md`](../arc42/08-concepts-transverses.md).
- Fichiers source : [`compose.yaml`](/compose.yaml), [`initialiser-bases.sh`](/deploiement/postgres/initialiser-bases.sh), [`V22__roles_connexion_et_technique.sql`](/argos-server/src/main/resources/db/migration/V22__roles_connexion_et_technique.sql), [`application.properties`](/argos-server/src/main/resources/application.properties).
- Remplace : [ADR-0016](archive/0016-workspace-rbac-rls.md), [ADR-0035](archive/0035-comptes-et-isolation-des-bases.md) · Remplacé par : —
