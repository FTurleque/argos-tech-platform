---
id: SEC-0055
title: "Isolation des données : rôles applicatifs, RBAC et RLS, comptes et bases"
domain: security
rules: false
---

# Isolation des données : rôles applicatifs, RBAC et RLS, comptes et bases

## Context

Les signaux sont communs à tous, mais les abonnements, impacts, vues et statuts appartiennent à un espace. ARGOS doit empêcher qu'un espace lise les données d'un autre, par l'API comme par le MCP.

Argos et Keycloak partagent une instance PostgreSQL sur le NAS ([GEN-0026](GEN-0026-hebergement-synology.md)), avec une base chacun. Avec un compte commun et superutilisateur, compromettre une application donne la base de l'autre, clés de signature comprises, et permet d'annuler la RLS (AUD-SEC-30, audit du 2026-11-21).

Les traitements de plateforme (collecte, import, corrélation, alertes) écrivent sans utilisateur courant dans des tables soumises à la RLS.

### Critères de décision

1. Aucune fuite entre espaces, même si un service oublie un contrôle (critère décisif).
2. Moindre privilège : aucun compte applicatif superutilisateur ni dispensé de RLS, aucun accès à la base de l'autre application.
3. Même politique pour le portail, l'API et le MCP.
4. Ni conteneur, ni volume, ni sauvegarde de plus sur le NAS.
5. Tests exécutés avec les comptes de la production.

### Alternatives

- **Une instance ou une base par équipe** — isolation forte, coût d'exploitation disproportionné. Étudiée à l'époque (ADR-0016).
- **Une instance PostgreSQL pour Keycloak** — meilleure isolation entre applications, mais un conteneur, un volume et une sauvegarde de plus. Étudiée à l'époque (ADR-0035).

## Decision

**Statut : acceptée (2026-12-19).** Porteur du projet ; consolide ADR-0016 (2026-11-24) et ADR-0035 (2026-11-29). Absence d'accès implicite de l'administrateur de la plateforme (point 1) : décision du porteur du 2026-12-22.

L'application contrôle l'espace et le rôle, la base les recontrôle par la RLS, et chaque application a ses propres comptes dans l'instance partagée. Deux contrôles indépendants couvrent l'oubli d'un seul.

1. **Rôles.** Lecteur, contributeur et administrateur dans un espace ; administrateur de la plateforme, sans accès implicite aux espaces. Chaque service vérifie l'espace.
2. **RLS.** Toute table cloisonnée porte ses politiques. Une transaction d'utilisateur bascule sur le rôle `argos_app` et transmet son contexte.
3. **Superutilisateur.** Il sert à l'initialisation, à la sauvegarde et à la restauration, depuis l'intérieur du conteneur.
4. **Keycloak.** Son compte est propriétaire de la seule base `keycloak`.
5. **Propriétaire de la base Argos.** Il applique les migrations.
6. **Compte de connexion d'Argos.** Il n'est propriétaire de rien et n'a aucun droit sur le schéma. Il bascule sur `argos_app` sans en hériter, et hérite d'`argos_technique`.
7. **Traitements de plateforme.** Chaque table sous RLS porte une politique `<table>_technique`, ouverte à `argos_technique` seulement quand aucun utilisateur n'est courant. Quitter `argos_app` ne donne donc aucune ligne.
8. **Bases fermées.** `CONNECT` est retiré à `PUBLIC` sur les deux bases.

Périmètre : autorisation, RLS, comptes et bases PostgreSQL. Hors périmètre : authentification ([SEC-0057](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)).

### Architecture et migration

Le script [`initialiser-bases.sh`](/deploiement/postgres/initialiser-bases.sh) crée les rôles et les bases au premier démarrage du volume ; les migrations posent les droits et les politiques. PostgreSQL ne permet pas de rétrograder le superutilisateur créé avec le volume : une installation antérieure passe aux comptes distincts par une sauvegarde et une restauration sur un volume neuf ([guide de déploiement](../../user/deploiement/synology-et-pc.md#passer-aux-comptes-de-base-distincts)).

## Do's and Don'ts

### Do
- Vérifier l'espace dans le service, même quand la RLS filtre déjà.
- Écrire la politique `<table>_technique` dans la migration qui crée la table.
- Lancer les tests avec les comptes et le script de la production.

### Don't
- Ne pas donner `SUPERUSER` ou `BYPASSRLS` à un compte applicatif.
- Ne pas ouvrir la politique technique à une session qui a un utilisateur courant.
- Ne pas désactiver la RLS pour accélérer une requête.

## Consequences

### Positive
- Un contrôle oublié dans un service ne suffit pas à faire fuir une donnée.
- Une injection SQL dans une application ne donne ni la base de l'autre, ni le schéma, ni les fichiers du serveur.
- Les tests emploient les droits de la production.

### Negative
- Chaque table cloisonnée demande ses politiques et leurs tests.
- La RLS a un coût de lecture, [mesuré sur les actualités](../quality/mesure-actualites-volume.md).
- Quatre mots de passe de base à gérer.
- Une installation antérieure se migre à la main.

### Risks
- Le contexte tient dans des paramètres de transaction, qu'une instruction injectée peut effacer. La RLS double donc le contrôle du service sans le remplacer ; deux pools de connexions distincts la renforceraient.
- Un droit oublié sur une table bloque un traitement de plateforme : un test le détecte.
- Les bases jetables des tests Maven acceptent toute connexion (« trust »), et Testcontainers les publie sur un port aléatoire, en général sur toutes les interfaces du poste. Risque accepté : elles ne portent que des données de test.
- L'instance partagée est un point de défaillance commun. Un hébergement en ligne rouvre le choix d'une instance pour Keycloak.

### Réversibilité
Séparer Keycloak demande une instance de plus et la restauration de sa base. Revenir à un compte commun n'est pas envisagé : il annulerait la décision.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/api/comptes/RolesBaseTest.java` : comptes, connexions croisées refusées, abandon de rôle sans effet, politique technique sur chaque table.
- `argos-server/src/test/java/io/argos/api/comptes/CouvertureRlsTest.java` : RLS sur toute table accessible à `argos_app`, aucune ligne sans contexte.
- `argos-server/src/test/java/io/argos/architecture/` : abonnements, suivis et préférences sans effet sur les droits (`SubscriptionIsolationTest`, `SuiviIsolationTest`, `PreferencesIsolationTest`).
- `scripts/essai-sauvegarde-restauration.sh` : restauration sous le propriétaire de chaque base.

### Manual Enforcement
- La revue vérifie les politiques et les droits de toute table ajoutée, et le contrôle de l'espace dans chaque service, MCP compris.

## References

- Changement OpenSpec : [`fiabiliser-sauvegarde-et-roles-base`](/openspec/changes/archive/2026-11-24-fiabiliser-sauvegarde-et-roles-base/proposal.md) ; exigences ACC-04, EXP-05
- Vues arc42 : [§8.1 Identité et accès](../arc42/08-concepts-transverses.md#81-identité-et-accès), [§8.7 Persistance](../arc42/08-concepts-transverses.md#87-persistance) ; [frontières de confiance D-12](../diagrams/d-12-frontieres-confiance.md)
- Étude ou PR : [audit du 2026-11-21](../../project/audits/2026-11-21/findings.md) (AUD-SEC-30)
- Remplace : [ADR-0016](../../project/history/adr/0016-workspace-rbac-rls.md), [ADR-0035](../../project/history/adr/0035-comptes-et-isolation-des-bases.md) · Remplacé par : —
