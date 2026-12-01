# Mesure de la latence p95 de l’API et du serveur MCP

<!-- Rapport produit par `npm --prefix e2e run test:performance` (e2e/performance/mesurer-p95.mjs) ; ne pas modifier à la main. -->

Cible : p95 < 500 ms par opération de consultation, hors appels externes et IA (arc42 §8, §10.2 Q-05 ; PERF-01). Exigences : PERF-01, PERF-02 ([fiche](../../specifications/performance-api-mcp.md)).

## Exécution

| Élément | Valeur |
|---|---|
| Date | 2026-12-01T09:54:08.903Z |
| Révision Git | 0928340 |
| Environnement | pile de test locale (PostgreSQL de e2e/compose.yaml, quarkus:dev http://localhost:8090, Keycloak des Dev Services) |
| Système | win32 10.0.19045 x64, 16 cœurs, 48 Gio |
| Node.js | v24.18.0 |
| Serveur | démarré par la campagne (tâches externes et IA désactivées) |
| Jeu de données | 20 projets × 100 composants, 1000 avis, 20000 impacts actifs (espace d’alice) ; 500000 impacts résolus ou écartés (espace volumineux) ; 150 impacts actifs (petit espace de bob) ; abonnements PERSONAL par paquet et par technologie |
| Appels par opération | 200 (après 20 appels d’échauffement) |
| Concurrence | 4 clients simultanés |
| Verdict | toutes les opérations dans la cible |
| Code de sortie | 0 |

## Espaces du jeu de données

| Espace | OUVERT | CONFIRME | RESOLU | ECARTE |
|---|---|---|---|---|
| Espace performance | 18036 | 1964 | 0 | 0 |
| Espace volumineux | 0 | 0 | 450000 | 50000 |
| Petit espace performance | 150 | 0 | 0 | 0 |

## Mesures par opération

| Opération | Type | Appels | p50 (ms) | p95 (ms) | max (ms) | Erreurs | Verdict |
|---|---|---|---|---|---|---|---|
| GET /api/v1/projects | REST | 200 | 30.3 | 43.8 | 63.4 | 0 | dans la cible |
| GET /api/v1/projects/{id}/inventory/summary | REST | 200 | 18.7 | 33.5 | 56.4 | 0 | dans la cible |
| GET /api/v1/projects/{id}/inventory/components | REST | 200 | 23.1 | 33.8 | 58 | 0 | dans la cible |
| GET /api/v1/impacts/{id} | REST | 200 | 14.2 | 19.2 | 22.3 | 0 | dans la cible |
| GET /api/v1/signals/{id}/impacts | REST | 200 | 16.9 | 32.1 | 58.3 | 0 | dans la cible |
| GET /api/v1/me/veille | REST | 200 | 132.9 | 170.4 | 210.4 | 0 | dans la cible |
| GET /api/v1/me/veille (petit espace) | REST | 200 | 41.6 | 52.8 | 72.8 | 0 | dans la cible |
| GET /api/v1/recherche | REST | 200 | 46.4 | 58.3 | 75.1 | 0 | dans la cible |
| GET /api/v1/subscriptions | REST | 200 | 14.5 | 20 | 35.5 | 0 | dans la cible |
| GET /api/v1/alertes | REST | 200 | 12.6 | 17.3 | 40.3 | 0 | dans la cible |
| MCP get_project_context | MCP | 200 | 45.6 | 61.4 | 73.7 | 0 | dans la cible |
| MCP get_technology_standard | MCP | 200 | 10.9 | 17.5 | 41.2 | 0 | dans la cible |
| MCP upcoming_releases | MCP | 200 | 106.6 | 136.8 | 170.9 | 0 | dans la cible |
| MCP get_regulatory_changes | MCP | 200 | 12.2 | 17.6 | 23.4 | 0 | dans la cible |
| MCP check_dependency | MCP | 200 | 45.9 | 63.9 | 99 | 0 | dans la cible |
| MCP search_signals | MCP | 200 | 34.4 | 47.6 | 66.8 | 0 | dans la cible |
| MCP get_security_alerts | MCP | 200 | 118.6 | 157.1 | 202.5 | 0 | dans la cible |

## Opérations exclues

| Opération | Motif de l’exclusion |
|---|---|
| POST /api/v1/ops/sources/{id}/synchronizations | synchronisation d’une source externe (OSV) |
| collectes planifiées (réglementaire, artistes, radar, activité, veille web) | appels à des sources externes ; tâches désactivées pendant la campagne |
| résumés IA des alertes, synthèses IA des fiches, analyse complémentaire | appel à un modèle d’IA (passerelle IA absente pendant la campagne) |
| GET /api/v1/veille-web/… (récupération d’une page à la demande) | récupération d’une page externe |
| MCP explain_change | synthèse d’un changement par le modèle d’IA |
| écritures (transitions d’impact, abonnements, préférences, vues, imports) | hors du périmètre « consultation » de la cible |

## Méthode

- Pile de test locale : PostgreSQL jetable de `e2e/compose.yaml`, serveur `quarkus:dev` sur le port 8090 avec le Keycloak des Dev Services (royaume de test du dépôt), tâches planifiées qui joindraient une source externe désactivées, aucune passerelle IA.
- Garde réseau : toute requête hors de la boucle locale (`localhost`, `127.0.0.1`, `[::1]`) fait échouer la campagne en nommant l’hôte (PERF-02-S3).
- Jetons : comptes du royaume de test (flux par mot de passe du client de test `argos-server`), aucun secret réel.
- Durée d’un appel : de l’envoi de la requête à la lecture complète de la réponse, mesurée par `performance.now()` côté client ; centiles par la méthode du rang le plus proche.
- Limites : le serveur tourne en mode développement (`quarkus:dev`), dont les latences sont plus élevées qu’un binaire de production ; la garde réseau porte sur les requêtes du client de mesure et ne prouve pas à elle seule l’absence d’appel externe côté serveur, garantie par la désactivation des tâches externes et de l’IA au démarrage ; la révision indiquée est celle du dépôt, modifications non validées éventuelles non comprises.
- Outillage : Node.js seul (`fetch`, `node:perf_hooks`), aucune dépendance ajoutée (ADR-0021). La campagne n’est lancée ni par `mvn verify`, ni par `npm --prefix argos-ui test`, ni par `npm --prefix e2e test` (PERF-02-S2).
