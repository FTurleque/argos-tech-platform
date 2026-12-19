# 9. Décisions architecturales

Cette section indexe les ADR. Elle ne recopie pas leur contenu.

> ADR-0001 à ADR-0009 forment la baseline initiale, ADR-0010 à ADR-0018 viennent de la baseline v2.3 et ADR-0019 de la v2.4 ; ADR-0020 et les suivants sont pris pendant la réalisation. Les baselines restent des documents de cadrage datés ; les ADR acceptés qui les précisent ou les remplacent font foi.

## 9.1 Index

La colonne « Date » reprend la ligne « Date » de l’en-tête de chaque ADR : la date d’acceptation quand l’en-tête la distingue de la proposition, sinon la date qu’il porte.

| ID | Titre | Statut | Date | Remplace |
|---|---|---|---|---|
| ADR-0001 | Adopter un monolithe modulaire pour la première version | Remplacé par ARCH-0053 | 2026-11-24 | — |
| ADR-0002 | Utiliser PostgreSQL comme stockage principal | Remplacé par DATA-0054 | 2026-09-27 | — |
| ADR-0003 | Introduire un modèle canonique d’événements | Remplacé par BE-0058 | 2026-11-24 | — |
| ADR-0004 | Encapsuler Claude derrière un AI Gateway | Remplacé par BE-0029 | 2026-09-24 | — |
| ADR-0005 | Utiliser Mermaid comme source des diagrammes d’architecture | Accepté | 2026-09-24 | — |
| ADR-0006 | Maintenir FreshRSS et changedetection.io comme systèmes séparés | Remplacé par BE-0028 | 2026-09-24 | — |
| ADR-0007 | Limiter n8n aux automatisations périphériques | Rejeté | 2026-09-24 | — |
| ADR-0008 | Utiliser l’IdP d’entreprise via OIDC en première intention | Remplacé par SEC-0057 | 2026-11-24 | — |
| ADR-0009 | Utiliser PolyForm Internal Use License 1.0.0 | Remplacé par GEN-0062 | 2026-09-24 | — |
| ADR-0010 | Utiliser OSV comme source principale de vulnérabilités | Remplacé par BE-0058 | 2026-11-24 | — |
| ADR-0011 | Utiliser CycloneDX comme inventaire SBOM de référence | Remplacé par BE-0058 | 2026-11-24 | — |
| ADR-0012 | Garder OWASP Dependency-Track optionnel au POC | Rejeté | 2026-09-27 | — |
| ADR-0013 | Rendre la corrélation signal ↔ projet déterministe | Remplacé par BE-0058 | 2026-11-24 | — |
| ADR-0014 | Intégrer un serveur MCP en lecture seule via Streamable HTTP | Remplacé par ARCH-0059 | 2026-11-24 | — |
| ADR-0015 | Utiliser PostgreSQL FTS au MVP et différer pgvector | Remplacé par DATA-0054 | 2026-11-24 | — |
| ADR-0016 | Cloisonner les workspaces avec RBAC et PostgreSQL RLS | Remplacé par SEC-0055 | 2026-11-24 | — |
| ADR-0017 | Démarrer le POC localement puis migrer sur VM interne | Remplacé | 2026-09-27 | — |
| ADR-0018 | Intégrer la veille réglementaire avec validation MKP obligatoire | Remplacé par BE-0030 | 2026-09-27 | — |
| GEN-0019 | Retenir Java 17+, Quarkus, Vue.js 3 et PostgreSQL | Accepté | 2026-09-27 | — |
| ADR-0020 | Spécifier les exigences avec OpenSpec et le schéma `detailed-uml` | Accepté | 2026-11-24 | — |
| ADR-0021 | Préserver la possibilité d'une double licence | Remplacé par GEN-0062 | 2026-11-24 | — |
| ADR-0022 | Ajouter un client desktop Electron qui réutilise l'IHM Vue.js 3 | Remplacé par ARCH-0061 | 2026-11-24 | — |
| ARCH-0023 | Séparer le contenu de la mise en page et laisser chaque utilisateur choisir la sienne | Accepté | 2026-11-18 | — |
| ADR-0024 | Décrire chaque profil de veille comme un pack déclaratif, cumulable par utilisateur | Remplacé par ARCH-0060 | 2026-11-18 | — |
| ADR-0025 | Faire d'Argos un produit ouvert à tous les publics, porté à titre personnel | Remplacé par GEN-0062 | 2026-11-18 | — |
| GEN-0026 | Héberger Argos sur le serveur Synology du porteur avant toute offre en ligne | Accepté | 2026-11-18 | ADR-0017, pour la cible d'hébergement (VM interne de Ciril) |
| ADR-0027 | Authentifier les utilisateurs avec un Keycloak auto-hébergé | Remplacé par SEC-0057 | 2026-11-18 | — |
| BE-0028 | Collecter les flux RSS/Atom et les pages surveillées dans le serveur Argos | Accepté | 2026-11-18 | ADR-0006 pour la veille RSS/Atom et web |
| BE-0029 | Servir la passerelle IA par un modèle local Ollama | Accepté | 2026-11-18 | ADR-0004 |
| BE-0030 | Veille réglementaire validée par l'expert métier, domaines propres à chaque espace et données ouvertes JORF | Accepté | 2026-11-18 | ADR-0018 |
| ADR-0031 | Planifier les traitements périodiques avec quarkus-scheduler dans le serveur | Remplacé par ARCH-0053 | 2026-11-18 | — |
| ADR-0032 | Versionner le schéma PostgreSQL par des migrations SQL Flyway appliquées au démarrage | Remplacé par DATA-0054 | 2026-11-18 | — |
| ADR-0033 | Tenir la session OIDC de l'IHM en mémoire et connecter le desktop par l'interface de bouclage | Remplacé par SEC-0057 | 2026-11-18 | — |
| ADR-0034 | Vérifier chaque changement par GitHub Actions et suivre les dépendances avec Renovate | Accepté | 2026-11-29 | — |
| ADR-0035 | Comptes et isolation des bases de la plateforme | Remplacé par SEC-0055 | 2026-11-29 | — |
| ADR-0036 | Pile d'observabilité du serveur | Accepté | 2026-11-25 | — |
| ADR-0037 | Porter les mécanismes techniques partagés par un noyau commun du serveur | Remplacé par ARCH-0053 | 2026-11-25 | — (précise ADR-0001 (frontières de modules), ADR-0016 (contexte RLS)) |
| ADR-0038 | Configuration de l'IHM lue à l'exécution dans la réponse publique du serveur | Remplacé par SEC-0057 | 2026-11-29 | — |
| ADR-0039 | Exécuter hors requête les traitements longs, propager les événements selon trois styles et encadrer les appels sortants | Remplacé par ARCH-0053 | 2026-12-01 | — (précise ADR-0031 (traitements planifiés), ADR-0037 (contenu du noyau commun)) |
| ADR-0040 | Paginer les listes de l'API au format unique `page`, `size`, `{items, page, size, total}` | Remplacé par ARCH-0059 | 2026-11-29 | — (précise arc42 §8.10 (pagination des collections)) |
| ADR-0041 | Conserver les données journalisées pour une durée bornée par des règles déclarées par module | Remplacé par DATA-0056 | 2026-11-29 | — (précise ADR-0031 (traitements planifiés), ADR-0037 (contenu du noyau commun)) |
| ADR-0042 | Distribuer le client desktop par GitHub Releases, mis à jour par electron-updater, sans certificat payant | Remplacé par ARCH-0061 | 2026-11-27 | — |
| ADR-0044 | Proposer des sujets à suivre depuis un catalogue tenu par l'exploitant | Remplacé par ARCH-0060 | 2026-11-29 | — (précise ADR-0024 (profils de veille extensibles et cumulables)) |
| ADR-0045 | Suivre des entités culturelles par leur identifiant dans une source ouverte | Accepté | 2026-11-29 | — (précise ADR-0044 (catalogue de sujets suivables)) |
| ARCH-0046 | Profil emploi : indicateurs officiels du marché du travail, suivis en toute discrétion | Accepté | 2026-11-29 | — (précise ARCH-0060 (profils de veille et catalogue de sujets suivables)) |
| ADR-0047 | Résoudre à l'exécution l'adresse du serveur et l'émetteur du client desktop | Remplacé par ARCH-0061 | 2026-11-29 | ADR-0022, décision 3, en partie (adresse du serveur fixée au build de l'IHM, pour l'IHM embarquée par le client desktop) |
| ADR-0048 | Annoncer les nouvelles versions du client desktop sans les télécharger ni les installer | Remplacé par ARCH-0061 | 2026-11-29 | ADR-0042, en partie (décisions 2 et 3 : signature par secrets et mise à jour téléchargée puis installée) |
| ADR-0049 | Isoler chaque règle de purge de conservation, erreur imprévue comprise | Remplacé par DATA-0056 | 2026-12-05 | ADR-0041, en partie (4ᵉ puce de la décision : « Toute autre erreur remonte au planificateur ») |
| ADR-0050 | Collecter les sources éditoriales des sujets comme sources web du catalogue | Accepté | 2026-12-11 | — (précise ADR-0044 (catalogue de sujets suivables), ADR-0028 (collecteur de veille web intégré)) |
| ADR-0051 | Cumuler les profils de veille actifs, en afficher un à la fois | Remplacé par ARCH-0060 | 2026-12-11 | ADR-0024, en partie (point 2 de la décision et critère 2 : la veille affichée est l'union des profils actifs) |
| BE-0052 | Servir les trois résumés par HEIMDALL, fournisseur local facultatif | Proposé | 2026-12-15 | — (précise BE-0029 (le contrat du fournisseur reste indépendant du fournisseur, R-08)) |
| ARCH-0053 | Serveur : monolithe modulaire, noyau commun, traitements de fond et planification | Accepté | 2026-12-19 | ADR-0001, ADR-0031, ADR-0037, ADR-0039 |
| DATA-0054 | PostgreSQL : stockage principal, recherche plein texte, migrations Flyway | Accepté | 2026-12-19 | ADR-0002, ADR-0015, ADR-0032 |
| SEC-0055 | Isolation des données : rôles applicatifs, RBAC et RLS, comptes et bases | Accepté | 2026-12-19 | ADR-0016, ADR-0035 |
| DATA-0056 | Conservation des données journalisées et purge isolée par règle | Accepté | 2026-12-19 | ADR-0041, ADR-0049 |
| SEC-0057 | Authentification OIDC par Keycloak, session de l'IHM en mémoire, configuration lue à l'exécution | Accepté | 2026-12-19 | ADR-0008, ADR-0027, ADR-0033, ADR-0038 |
| BE-0058 | Veille des vulnérabilités : modèle canonique, OSV, SBOM CycloneDX, corrélation déterministe | Accepté | 2026-12-19 | ADR-0003, ADR-0010, ADR-0011, ADR-0013 |
| ARCH-0059 | Surfaces exposées : API paginée au format unique, MCP en lecture seule | Accepté | 2026-12-19 | ADR-0014, ADR-0040 |
| ARCH-0060 | Profils de veille cumulables, un seul affiché, catalogue de sujets | Accepté | 2026-12-19 | ADR-0024, ADR-0044, ADR-0051 |
| ARCH-0061 | Client desktop Electron : emballage de l'IHM, adresses à l'exécution, distribution sans signature, annonce des versions | Accepté | 2026-12-19 | ADR-0022, ADR-0042, ADR-0047, ADR-0048 |
| GEN-0062 | Produit ouvert, licence PolyForm et titularité | Accepté | 2026-12-19 | ADR-0009, ADR-0021, ADR-0025 |
| GEN-0063 | Tenir le registre d'ADR au format Archgate, un identifiant par domaine | Accepté | 2026-12-19 | — |

Le numéro 0043 est réservé à l'ADR sur l'inscription en libre-service, en cours de rédaction dans le worktree local `inscription-premiere-connexion.local`, en fichier non suivi par Git : aucun commit ni aucune branche ne le porte [EXISTANT, vérifié par `git ls-tree` et `git log --all` le 2026-12-08].

## 9.2 Règles de gouvernance

- un ADR **Accepté** n’est jamais supprimé ni réécrit rétroactivement ;
- un changement crée un nouvel ADR et marque l’ancien **Remplacé** ;
- un ADR doit citer critères, options et méthode de validation ;
- tout choix coûteux à inverser doit passer par ADR ;
- les décisions encore hypothétiques restent `Proposé` ;
- le dossier Word/PDF est une vue de proposition et de décision ; `docs/architecture/` reste la source d’architecture versionnée ;
- tout changement architectural implémenté doit mettre à jour dans la même PR les ADR, arc42 et diagrammes concernés.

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

## 9.4 Preuves

- les ADR listés sont versionnés dans `docs/architecture/adr/` ;
- DATA-0054 et GEN-0019 matérialisent les choix de stack, acceptés ;
- [DÉCISION] ADR-0023 à ADR-0033 sont acceptés par le porteur du projet le 2026-11-18, ADR-0025 compris (date d'acceptation d'ADR-0025 arbitrée par le porteur du projet, 2026-12-05) ; ADR-0029 remplace ADR-0004 ;
- [DÉCISION] ADR-0049 est accepté par le porteur du projet le 2026-12-05 ;
- [DÉCISION] ADR-0006 est remplacé par ADR-0028 pour la veille RSS/Atom et web, le reste de sa portée étant inchangé, et ADR-0018 est remplacé par ADR-0030 — porteur du projet, 2026-11-19 ;
- [DÉCISION] ADR-0036 et ADR-0037 sont acceptés par le porteur du projet le 2026-11-25, ADR-0042 le 2026-11-27 ;
- [DÉCISION] ADR-0034, 0035, 0038, 0040, 0041, 0047 et 0048 sont acceptés par le porteur du projet le 2026-11-29 ; ADR-0039 le 2026-12-01 ;
- ADR-0017 documente la stratégie POC local puis VM ; GEN-0026 en reprend la cible ;
- [DÉCISION] ADR-0001, 0003, 0008, 0010, 0011, 0013, 0014, 0015, 0016, 0020, 0021 et 0022 sont acceptés par le porteur du projet le 2026-11-24, après relecture de leur preuve dans le code ; ADR-0007 et ADR-0012 restent à confirmer par une preuve du POC.

- [DÉCISION — porteur du projet, 2026-12-19] Les 31 ADR remplacés par ARCH-0053, DATA-0054, SEC-0055, DATA-0056, SEC-0057, BE-0058, ARCH-0059, ARCH-0060, ARCH-0061 et GEN-0062 sont archivés dans `docs/architecture/adr/archive/` ; les ADR gardés prennent un identifiant par domaine (changement `consolider-registre-adr`).

## 9.5 Risque

Le principal risque est de laisser diverger le code, le dossier de proposition et la documentation versionnée. `scripts/verifier-docs.mjs`, exécuté par l’intégration continue, contrôle les liens, les sources Mermaid, les statuts d’ADR et de changements OpenSpec recopiés, les versions recopiées et les en-têtes des fiches de capacité ; le reste relève de la revue.
