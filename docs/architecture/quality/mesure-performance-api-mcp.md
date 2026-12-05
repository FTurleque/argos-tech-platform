# Mesure de la latence p95 de l’API et du serveur MCP

<!-- Rapport produit par `npm --prefix e2e run test:performance` (e2e/performance/mesurer-p95.mjs) ; ne pas modifier à la main. -->

Cible : p95 < 500 ms par opération de consultation, hors appels externes et IA (arc42 §8, §10.2 Q-05 ; PERF-01). Exigences : PERF-01, PERF-02 ([fiche](../../specifications/performance-api-mcp.md)).

## Exécution

| Élément | Valeur |
|---|---|
| Date | 2026-12-01T22:37:33.152Z |
| Révision Git | 0143ea8 |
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
| GET /api/v1/projects | REST | 200 | 25.7 | 38.9 | 66.4 | 0 | dans la cible |
| GET /api/v1/projects/{id}/inventory/summary | REST | 200 | 16 | 24.8 | 38.9 | 0 | dans la cible |
| GET /api/v1/projects/{id}/inventory/components | REST | 200 | 23.1 | 32.7 | 36.7 | 0 | dans la cible |
| GET /api/v1/impacts/{id} | REST | 200 | 13.6 | 19.7 | 38.7 | 0 | dans la cible |
| GET /api/v1/signals/{id}/impacts | REST | 200 | 16.8 | 29.2 | 35.1 | 0 | dans la cible |
| GET /api/v1/me/veille | REST | 200 | 125.3 | 172.3 | 201.7 | 0 | dans la cible |
| GET /api/v1/me/veille (petit espace) | REST | 200 | 42.6 | 58.8 | 82.6 | 0 | dans la cible |
| GET /api/v1/recherche | REST | 200 | 47.1 | 59.1 | 81.8 | 0 | dans la cible |
| GET /api/v1/subscriptions | REST | 200 | 13.9 | 17.9 | 23.6 | 0 | dans la cible |
| GET /api/v1/alertes | REST | 200 | 14.3 | 21.2 | 24.2 | 0 | dans la cible |
| MCP get_project_context | MCP | 200 | 49.1 | 73.4 | 132.4 | 0 | dans la cible |
| MCP get_technology_standard | MCP | 200 | 9.2 | 15.9 | 17.2 | 0 | dans la cible |
| MCP upcoming_releases | MCP | 200 | 110.5 | 130.3 | 163 | 0 | dans la cible |
| MCP get_regulatory_changes | MCP | 200 | 13.1 | 21.4 | 41.6 | 0 | dans la cible |
| MCP check_dependency | MCP | 200 | 46.5 | 57.2 | 71.9 | 0 | dans la cible |
| MCP search_signals | MCP | 200 | 32.2 | 55.2 | 72.2 | 0 | dans la cible |
| MCP get_security_alerts | MCP | 200 | 112.2 | 142 | 203.1 | 0 | dans la cible |

## Opérations exclues

| Opération | Motif de l’exclusion |
|---|---|
| POST /api/v1/ops/sources/{id}/synchronizations | synchronisation d’une source externe (OSV) |
| collectes planifiées (réglementaire, artistes, radar, activité, veille web) | appels à des sources externes ; tâches désactivées pendant la campagne |
| résumés IA des alertes, synthèses IA des fiches, analyse complémentaire | appel à un modèle d’IA (passerelle IA absente pendant la campagne) |
| GET /api/v1/veille-web/… (récupération d’une page à la demande) | récupération d’une page externe |
| MCP explain_change | consultation sans IA que la campagne ne mesure pas encore |
| écritures (transitions d’impact, abonnements, préférences, vues, imports) | hors du périmètre « consultation » de la cible |

## Méthode

- Pile de test locale : PostgreSQL jetable de `e2e/compose.yaml`, serveur `quarkus:dev` sur le port 8090 avec le Keycloak des Dev Services (royaume de test du dépôt), tâches planifiées qui joindraient une source externe désactivées, aucune passerelle IA.
- Garde réseau : toute requête hors de la boucle locale (`localhost`, `127.0.0.1`, `[::1]`) fait échouer la campagne en nommant l’hôte (PERF-02-S3).
- Jetons : comptes du royaume de test (flux par mot de passe du client de test `argos-server`), aucun secret réel.
- Durée d’un appel : de l’envoi de la requête à la lecture complète de la réponse, mesurée par `performance.now()` côté client ; centiles par la méthode du rang le plus proche.
- Limites : le serveur tourne en mode développement (`quarkus:dev`), dont les latences sont plus élevées qu’un binaire de production ; la garde réseau porte sur les requêtes du client de mesure et ne prouve pas à elle seule l’absence d’appel externe côté serveur, garantie par la désactivation des tâches externes et de l’IA au démarrage ; la révision indiquée est celle du dépôt, modifications non validées éventuelles non comprises.
- Outillage : Node.js seul (`fetch`, `node:perf_hooks`), aucune dépendance ajoutée (ADR-0021). La campagne n’est lancée ni par `mvn verify`, ni par `npm --prefix argos-ui test`, ni par `npm --prefix e2e test` (PERF-02-S2).
