# Architecture ARGOS

Cette documentation constitue la **source d’architecture versionnée** du projet ARGOS.

> Baselines de cadrage : [v2.4 — 27 septembre 2026](../project/history/baseline-v2.4.md) et [v2.3](../project/history/baseline-v2.3.md). Ce sont des documents datés ; les ADR acceptés qui les précisent ou les remplacent font foi, et arc42 décrit l’architecture livrée.

## Synthèse

ARGOS est un **POC fonctionnel**, produit ouvert à tous les publics porté à titre personnel ([GEN-0062](adr/GEN-0062-produit-ouvert-licence-et-titularite.md)), dont la cible d’hébergement décidée est le serveur Synology du porteur ([GEN-0026](adr/GEN-0026-hebergement-synology.md)) ; le démarrage et l’exploitation sur le NAS restent à rejouer (recette R-8, [arc42 §11](arc42/11-risques-dette.md) et [§7.6](arc42/07-vue-deploiement.md#76-preuves)). Le serveur `argos-server`, l’IHM `argos-ui` et le client desktop `argos-desktop` portent les capacités des spécifications principales OpenSpec (`openspec/specs/`), dont le [registre des spécifications](../specifications/README.md) tient la liste et l’état.

Choix structurants, tous fixés par des ADR acceptés :

- **Java 17 minimum**, **Quarkus**, **Vue.js 3** et **PostgreSQL** (GEN-0019) ;
- monolithe modulaire avec un noyau commun du serveur (ARCH-0053) ;
- modèle canonique pour découpler ARGOS des formats externes (BE-0058) ;
- schéma versionné par des migrations Flyway appliquées au démarrage (DATA-0054) ;
- Keycloak auto-hébergé comme fournisseur d’identité, autorisation fine dans ARGOS par RBAC et RLS (SEC-0055, SEC-0057) ;
- session OIDC de l’IHM en mémoire, desktop connecté par l’interface de bouclage (SEC-0057) ;
- collecteur RSS/Atom et pages surveillées intégré au serveur (BE-0028) ;
- passerelle IA servie par un modèle local Ollama, facultatif (BE-0029) ;
- SBOM CycloneDX et corrélation déterministe (BE-0058) ;
- serveur **MCP lecture seule** (ARCH-0059) ;
- veille réglementaire validée par l’expert métier, données ouvertes JORF (BE-0030) ;
- profils de veille cumulables et mises en page sélectionnables (ARCH-0023, ARCH-0060) ;
- traitements périodiques par `quarkus-scheduler` dans le serveur (ARCH-0053) ;
- observabilité sans collecteur : journaux JSON, métriques Prometheus, santé (ADR-0036) ;
- client desktop Electron réutilisant l’IHM (ARCH-0061) ;
- arc42 + C4 + ADR + Mermaid comme documentation-as-code (ADR-0005).

Le statut de chaque décision, proposées comprises, est tenu par l’[index des décisions](arc42/09-decisions.md#91-index).

## Personnalisation

Un utilisateur hérite du socle de veille de son espace et peut ajouter des technologies, thèmes ou sources à titre personnel. Ces préférences n’accordent aucun droit supplémentaire sur les projets ou données internes.

## État de la preuve

- **Observé** ([EXISTANT]) : artefact présent dans le dépôt ;
- **Décision proposée** : ADR `Proposé` ;
- **Hypothèse à valider** : preuve, mesure ou environnement manquant ;
- **Accepté** : ADR validé par le porteur du projet.

## Navigation arc42

1. [Introduction et objectifs](arc42/01-introduction-objectifs.md)
2. [Contraintes](arc42/02-contraintes.md)
3. [Contexte et périmètre](arc42/03-contexte-perimetre.md)
4. [Stratégie de solution](arc42/04-strategie-solution.md)
5. [Vue des blocs](arc42/05-vue-blocs.md)
6. [Vue d’exécution](arc42/06-vue-execution.md)
7. [Vue de déploiement](arc42/07-vue-deploiement.md)
8. [Concepts transverses](arc42/08-concepts-transverses.md)
9. [Décisions](arc42/09-decisions.md)
10. [Exigences qualité](arc42/10-exigences-qualite.md)
11. [Risques et dette](arc42/11-risques-dette.md)
12. [Glossaire](arc42/12-glossaire.md)

## Registres associés

- [ADR](adr/README.md)
- [Scénarios qualité](quality/scenarios.md)
- [Audit d’accessibilité des mises en page](quality/audit-accessibilite-mises-en-page.md)
- [Mesure de la corrélation sur le jeu de référence annoté](quality/mesure-correlation-jeu-reference.md)
- [Mesure de la latence de l’API et du serveur MCP](quality/mesure-performance-api-mcp.md)
- [Mesure de la recherche de veille (QS-13)](quality/mesure-qs13-recherche.md)
- [Registre des risques](risks/register.md) (registre unique)
- [Inventaire des diagrammes](diagrams/README.md)
- [Spécifications fonctionnelles et couverture des exigences](../specifications/README.md)
- [Guide de déploiement](../user/deploiement/synology-et-pc.md) et [recette sur le poste installé](../project/validation/recette-poste.md)

## Questions encore ouvertes

Les questions ouvertes transverses sont tenues au [§8.13](arc42/08-concepts-transverses.md#813-questions-ouvertes) et l’état des décisions à formaliser au [§9.3](arc42/09-decisions.md#93-décisions-encore-à-formaliser-après-la-baseline-v24) ; le [contexte](arc42/03-contexte-perimetre.md#37-questions-ouvertes), la [stratégie](arc42/04-strategie-solution.md#47-questions-ouvertes) et les [risques](arc42/11-risques-dette.md) portent les leurs.

Toute réponse structurante doit être reflétée dans un ADR, une exigence qualité ou une contrainte.
