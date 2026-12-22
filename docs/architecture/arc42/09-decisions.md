# 9. Décisions architecturales

Cette section indexe les décisions en vigueur. Leur contenu n'est que dans les ADR. Le [registre](../adr/README.md) dit quand et comment en écrire un ; les décisions remplacées ou rejetées sont dans les [ADR historiques](../../project/history/adr/README.md).

## 9.1 Index

La date est celle de l'acceptation, ou de la proposition pour un ADR proposé.

| ID | Titre | Statut | Date |
|---|---|---|---|
| ARCH-0023 | [Séparer le contenu de la mise en page et laisser chaque utilisateur choisir la sienne](../adr/ARCH-0023-mises-en-page-selectionnables.md) | Accepté | 2026-11-18 |
| ARCH-0046 | [Profil emploi : indicateurs officiels du marché du travail, suivis en toute discrétion](../adr/ARCH-0046-profil-emploi-et-indicateurs-officiels.md) | Accepté | 2026-11-29 |
| ARCH-0053 | [Serveur : monolithe modulaire, noyau commun, traitements de fond et planification](../adr/ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md) | Accepté | 2026-12-19 |
| ARCH-0059 | [Surfaces exposées : API paginée au format unique, MCP en lecture seule](../adr/ARCH-0059-surfaces-exposees-api-paginee-et-mcp-lecture-seule.md) | Accepté | 2026-12-19 |
| ARCH-0060 | [Profils de veille cumulables, un seul affiché, catalogue de sujets](../adr/ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md) | Accepté | 2026-12-19 |
| ARCH-0061 | [Client desktop Electron : emballage de l'IHM, adresses à l'exécution, distribution sans signature, annonce des versions](../adr/ARCH-0061-client-desktop-electron.md) | Accepté | 2026-12-19 |
| BE-0028 | [Collecter les flux RSS/Atom et les pages surveillées dans le serveur Argos](../adr/BE-0028-collecteur-veille-web-integre.md) | Accepté | 2026-11-18 |
| BE-0029 | [Servir la passerelle IA par un modèle local Ollama](../adr/BE-0029-passerelle-ia-ollama-local.md) | Accepté | 2026-11-18 |
| BE-0030 | [Veille réglementaire validée par l'expert métier, domaines propres à chaque espace et données ouvertes JORF](../adr/BE-0030-veille-reglementaire-expert-metier.md) | Accepté | 2026-11-18 |
| BE-0052 | [Servir les trois résumés par HEIMDALL, fournisseur local facultatif](../adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md) | Proposé | 2026-12-15 |
| BE-0058 | [Veille des vulnérabilités : modèle canonique, OSV, SBOM CycloneDX, corrélation déterministe](../adr/BE-0058-veille-des-vulnerabilites-modele-osv-sbom-correlation.md) | Accepté | 2026-12-19 |
| DATA-0054 | [PostgreSQL : stockage principal, recherche plein texte, migrations Flyway](../adr/DATA-0054-postgresql-stockage-recherche-et-migrations.md) | Accepté | 2026-12-19 |
| DATA-0056 | [Conservation des données journalisées et purge isolée par règle](../adr/DATA-0056-conservation-et-purge-des-donnees-journalisees.md) | Accepté | 2026-12-19 |
| GEN-0019 | [Retenir Java 17+, Quarkus, Vue.js 3 et PostgreSQL](../adr/GEN-0019-stack-java17-quarkus-vue3-postgresql.md) | Accepté | 2026-09-27 |
| GEN-0026 | [Héberger Argos sur le serveur Synology du porteur avant toute offre en ligne](../adr/GEN-0026-hebergement-synology.md) | Accepté | 2026-11-18 |
| GEN-0062 | [Produit ouvert, licence PolyForm et titularité](../adr/GEN-0062-produit-ouvert-licence-et-titularite.md) | Accepté | 2026-12-19 |
| GEN-0063 | [Tenir le registre d'ADR au format Archgate, un identifiant par domaine](../adr/GEN-0063-tenir-le-registre-d-adr-au-format-archgate.md) | Accepté | 2026-12-19 |
| SEC-0055 | [Isolation des données : rôles applicatifs, RBAC et RLS, comptes et bases](../adr/SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md) | Accepté | 2026-12-19 |
| SEC-0057 | [Authentification OIDC par Keycloak, session de l'IHM en mémoire, configuration lue à l'exécution](../adr/SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md) | Accepté | 2026-12-19 |

## 9.2 Règles de gouvernance

- un choix coûteux à inverser passe par un ADR ; un ADR cite ses critères, ses options et ses contrôles ;
- le porteur du projet accepte les décisions ; une décision acceptée ne change que par un nouvel ADR ;
- un changement architectural met à jour, dans la même pull request, les ADR, arc42 et les diagrammes concernés ;
- le dossier Word/PDF est une vue de proposition ; `docs/architecture/` est la source versionnée.

## 9.3 Décisions encore à formaliser après la baseline v2.4

1. mécanisme précis de scheduling/jobs : tranché par ARCH-0053 (Accepté) ;
2. ajout ou non d’un broker après mesure : aucun broker retenu (ARCH-0053, Accepté) ; son besoin au-delà du POC reste ouvert (§4.7) ;
3. Flyway ou Liquibase : tranché par DATA-0054 (Accepté, Flyway) ;
4. gestion des secrets et rotation : ouvert (§8.13) ;
5. stack d’observabilité imposée par une entreprise : sans objet pour un projet personnel (GEN-0062) ; pile du serveur décrite en [§8.6](08-concepts-transverses.md#86-observabilité) ;
6. stratégie de sauvegarde et de reprise : sauvegarde sur le Synology (GEN-0026), archives chiffrées (EXP-20) ; RPO et RTO ouverts (§8.13) ;
7. mécanisme de notifications Teams/e-mail : e-mail par le relais SMTP du Synology, aucun canal de messagerie d’équipe (Q-1 et Q-2 de la fiche [`alertes-digests`](../../specifications/alertes-digests.md#questions-ouvertes)) ;
8. politique de rétention et suppression des données : tranchée par DATA-0056 (Accepté) ; convenance des durées par défaut ouverte (§8.13) ;
9. critères d’activation de pgvector et du RAG après le MVP : ouverts (DATA-0054 diffère pgvector).

Les questions ouvertes transverses sont tenues au [§8.13](08-concepts-transverses.md#813-questions-ouvertes).

Le frontend est **Vue.js 3** et le backend/API **Quarkus sur Java 17 minimum** (GEN-0019, Accepté).

## 9.4 Risque

Le principal risque est de laisser diverger le code et la documentation versionnée. `scripts/verifier-docs.mjs`, exécuté par l’intégration continue, contrôle les liens, les sources Mermaid, les statuts d’ADR et de changements OpenSpec recopiés, les versions recopiées et les en-têtes des fiches de capacité ; le reste relève de la revue.
