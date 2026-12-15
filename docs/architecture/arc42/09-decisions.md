# 9. Décisions architecturales

Cette section indexe les ADR. Elle ne recopie pas leur contenu.

> ADR-0001 à ADR-0009 forment la baseline initiale, ADR-0010 à ADR-0018 viennent de la baseline v2.3 et ADR-0019 de la v2.4 ; ADR-0020 et les suivants sont pris pendant la réalisation. Les baselines restent des documents de cadrage datés ; les ADR acceptés qui les précisent ou les remplacent font foi.

## 9.1 Index

La colonne « Date » reprend la ligne « Date » de l’en-tête de chaque ADR : la date d’acceptation quand l’en-tête la distingue de la proposition, sinon la date qu’il porte.

| ID | Titre | Statut | Date | Remplace |
|---|---|---|---|---|
| ADR-0001 | Adopter un monolithe modulaire pour la première version | Accepté | 2026-11-24 | — |
| ADR-0002 | Utiliser PostgreSQL comme stockage principal | Accepté | 2026-09-27 | — |
| ADR-0003 | Introduire un modèle canonique d’événements | Accepté | 2026-11-24 | — |
| ADR-0004 | Encapsuler Claude derrière un AI Gateway | Remplacé par ADR-0029 | 2026-09-24 | — |
| ADR-0005 | Utiliser Mermaid comme source des diagrammes d’architecture | Accepté | 2026-09-24 | — |
| ADR-0006 | Maintenir FreshRSS et changedetection.io comme systèmes séparés | Remplacé par ADR-0028 pour la veille RSS/Atom et web | 2026-09-24 | — |
| ADR-0007 | Limiter n8n aux automatisations périphériques | Proposé | 2026-09-24 | — |
| ADR-0008 | Utiliser l’IdP d’entreprise via OIDC en première intention | Accepté | 2026-11-24 | — |
| ADR-0009 | Utiliser PolyForm Internal Use License 1.0.0 | Accepté | 2026-09-24 | — |
| ADR-0010 | OSV principal, enrichi par NVD / KEV / EPSS / CERT-FR | Accepté | 2026-11-24 | — |
| ADR-0011 | CycloneDX comme inventaire SBOM de référence | Accepté | 2026-11-24 | — |
| ADR-0012 | Dependency-Track optionnel au POC | Proposé | 2026-09-27 | — |
| ADR-0013 | Corrélation signal ↔ projet déterministe | Accepté | 2026-11-24 | — |
| ADR-0014 | Serveur MCP intégré, lecture seule, Streamable HTTP | Accepté | 2026-11-24 | — |
| ADR-0015 | PostgreSQL FTS au MVP, pgvector différé | Accepté | 2026-11-24 | — |
| ADR-0016 | Cloisonnement workspace avec RBAC + PostgreSQL RLS | Accepté | 2026-11-24 | — |
| ADR-0017 | POC local Docker puis VM interne | Remplacé (cible VM) par ADR-0026 | 2026-09-27 | — |
| ADR-0018 | Veille réglementaire intégrée avec validation MKP | Remplacé par ADR-0030 | 2026-09-27 | — |
| ADR-0019 | Java 17+ / Quarkus / Vue.js 3 / PostgreSQL | Accepté | 2026-09-27 | — |
| ADR-0020 | Spécifier les exigences avec OpenSpec et le schéma `detailed-uml` | Accepté | 2026-11-24 | — |
| ADR-0021 | Préserver la possibilité d'une double licence | Accepté | 2026-11-24 | — |
| ADR-0022 | Client desktop Electron réutilisant l'IHM Vue.js 3 | Accepté ; décision 3 remplacée par ADR-0047 pour le client desktop | 2026-11-24 | — |
| ADR-0023 | Mises en page sélectionnables par utilisateur | Accepté | 2026-11-18 | — |
| ADR-0024 | Profils de veille extensibles et cumulables | Accepté ; point 2 remplacé en partie par ADR-0051 | 2026-11-18 | — |
| ADR-0025 | Produit ouvert à tous les publics, porté à titre personnel | Accepté | 2026-11-18 | — |
| ADR-0026 | Hébergement sur le serveur Synology du porteur | Accepté | 2026-11-18 | ADR-0017 (cible VM) |
| ADR-0027 | Authentifier les utilisateurs avec un Keycloak auto-hébergé | Accepté | 2026-11-18 | — (complète ADR-0008) |
| ADR-0028 | Collecter les flux RSS/Atom et les pages surveillées dans le serveur Argos | Accepté | 2026-11-18 | ADR-0006 pour la veille RSS/Atom et web |
| ADR-0029 | Servir la passerelle IA par un modèle local Ollama | Accepté | 2026-11-18 | ADR-0004 |
| ADR-0030 | Veille réglementaire validée par l'expert métier, domaines par espace et données ouvertes JORF | Accepté | 2026-11-18 | ADR-0018 |
| ADR-0031 | Planifier les traitements périodiques avec quarkus-scheduler dans le serveur | Accepté | 2026-11-18 | — |
| ADR-0032 | Versionner le schéma PostgreSQL par des migrations SQL Flyway appliquées au démarrage | Accepté | 2026-11-18 | — |
| ADR-0033 | Tenir la session OIDC de l'IHM en mémoire et connecter le desktop par l'interface de bouclage | Accepté | 2026-11-18 | — (complète ADR-0027, précise ADR-0022 point 6) |
| ADR-0034 | Vérifier chaque changement par GitHub Actions et suivre les dépendances avec Renovate | Accepté | 2026-11-29 | — |
| ADR-0035 | Comptes et isolation des bases de la plateforme | Accepté | 2026-11-29 | — (précise ADR-0016, ADR-0026, ADR-0027) |
| ADR-0036 | Pile d'observabilité du serveur | Accepté | 2026-11-25 | — |
| ADR-0037 | Porter les mécanismes techniques partagés par un noyau commun du serveur | Accepté | 2026-11-25 | — (précise ADR-0001, ADR-0016) |
| ADR-0038 | Configuration de l'IHM lue à l'exécution dans la réponse publique du serveur | Accepté | 2026-11-29 | — (complète ADR-0033) |
| ADR-0039 | Exécuter hors requête les traitements longs, propager les événements selon trois styles et encadrer les appels sortants | Accepté | 2026-12-01 | — (précise ADR-0031, ADR-0037) |
| ADR-0040 | Paginer les listes de l'API au format unique `page`, `size`, `{items, page, size, total}` | Accepté | 2026-11-29 | — (précise arc42 §8.10) |
| ADR-0041 | Conserver les données journalisées pour une durée bornée par des règles déclarées par module | Accepté ; 4ᵉ puce de la décision remplacée par ADR-0049 | 2026-11-29 | — (précise ADR-0031, ADR-0037) |
| ADR-0042 | Distribuer le client desktop par GitHub Releases, mis à jour par electron-updater, sans certificat payant | Accepté ; décisions 2 et 3 remplacées par ADR-0048 | 2026-11-27 | — (précise ADR-0022) |
| ADR-0044 | Proposer des sujets à suivre depuis un catalogue tenu par l'exploitant | Accepté | 2026-11-29 | — (précise ADR-0024) |
| ADR-0045 | Suivre des entités culturelles par leur identifiant dans une source ouverte | Accepté | 2026-11-29 | — (précise ADR-0044) |
| ADR-0046 | Profil emploi : indicateurs officiels du marché du travail, suivis en toute discrétion | Accepté | 2026-11-29 | — (précise ADR-0024, ADR-0044) |
| ADR-0047 | Résoudre à l'exécution l'adresse du serveur et l'émetteur du client desktop | Accepté | 2026-11-29 | ADR-0022 décision 3 pour l'IHM du desktop |
| ADR-0048 | Annoncer les nouvelles versions du client desktop sans les télécharger ni les installer | Accepté | 2026-11-29 | ADR-0042 décisions 2 et 3 |
| ADR-0049 | Isoler chaque règle de purge de conservation, erreur imprévue comprise | Accepté | 2026-12-05 | ADR-0041, 4ᵉ puce de la décision (précise ADR-0039) |
| ADR-0050 | Collecter les sources éditoriales des sujets comme sources web du catalogue | Accepté | 2026-12-11 | — (précise ADR-0028, ADR-0044) |
| ADR-0051 | Cumuler les profils de veille actifs, en afficher un à la fois | Accepté | 2026-12-11 | ADR-0024 point 2, en partie (restitution de l'union des profils actifs) |
| ADR-0052 | Servir les trois résumés par HEIMDALL, fournisseur local facultatif | Proposé | 2026-12-15 | — (précise ADR-0029) |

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

1. mécanisme précis de scheduling/jobs : tranché par ADR-0031 (Accepté) ;
2. ajout ou non d’un broker après mesure : aucun broker retenu (ADR-0039, Accepté) ; son besoin au-delà du POC reste ouvert (§4.7) ;
3. Flyway ou Liquibase : tranché par ADR-0032 (Accepté, Flyway) ;
4. gestion des secrets et rotation : ouvert (§8.13) ;
5. stack d’observabilité imposée par une entreprise : sans objet pour un projet personnel (ADR-0025) ; pile du serveur tranchée par ADR-0036 (Accepté) ;
6. stratégie de sauvegarde et de reprise : sauvegarde sur le Synology (ADR-0026), archives chiffrées (EXP-20) ; RPO et RTO ouverts (§8.13) ;
7. mécanisme de notifications Teams/e-mail : e-mail par le relais SMTP du Synology, aucun canal de messagerie d’équipe (Q-1 et Q-2 de la fiche [`alertes-digests`](../../specifications/alertes-digests.md#questions-ouvertes)) ;
8. politique de rétention et suppression des données : tranchée par ADR-0041 (Accepté) ; convenance des durées par défaut ouverte (§8.13) ;
9. critères d’activation de pgvector et du RAG après le MVP : ouverts (ADR-0015 diffère pgvector).

Les questions ouvertes transverses sont tenues au [§8.13](08-concepts-transverses.md#813-questions-ouvertes).

Le frontend est **Vue.js 3** et le backend/API **Quarkus sur Java 17 minimum** (ADR-0019, Accepté).

## 9.4 Preuves

- les ADR listés sont versionnés dans `docs/architecture/adr/` ;
- ADR-0002 et ADR-0019 matérialisent les choix de stack, acceptés ;
- [DÉCISION] ADR-0023 à ADR-0033 sont acceptés par le porteur du projet le 2026-11-18, ADR-0025 compris (date d'acceptation d'ADR-0025 arbitrée par le porteur du projet, 2026-12-05) ; ADR-0029 remplace ADR-0004 ;
- [DÉCISION] ADR-0049 est accepté par le porteur du projet le 2026-12-05 ;
- [DÉCISION] ADR-0006 est remplacé par ADR-0028 pour la veille RSS/Atom et web, le reste de sa portée étant inchangé, et ADR-0018 est remplacé par ADR-0030 — porteur du projet, 2026-11-19 ;
- [DÉCISION] ADR-0036 et ADR-0037 sont acceptés par le porteur du projet le 2026-11-25, ADR-0042 le 2026-11-27 ;
- [DÉCISION] ADR-0034, 0035, 0038, 0040, 0041, 0047 et 0048 sont acceptés par le porteur du projet le 2026-11-29 ; ADR-0039 le 2026-12-01 ;
- ADR-0017 documente la stratégie POC local puis VM ;
- [DÉCISION] ADR-0001, 0003, 0008, 0010, 0011, 0013, 0014, 0015, 0016, 0020, 0021 et 0022 sont acceptés par le porteur du projet le 2026-11-24, après relecture de leur preuve dans le code ; ADR-0007 et ADR-0012 restent à confirmer par une preuve du POC.

## 9.5 Risque

Le principal risque est de laisser diverger le code, le dossier de proposition et la documentation versionnée. `scripts/verifier-docs.mjs`, exécuté par l’intégration continue, contrôle les liens, les sources Mermaid, les statuts d’ADR et de changements OpenSpec recopiés, les versions recopiées et les en-têtes des fiches de capacité ; le reste relève de la revue.
