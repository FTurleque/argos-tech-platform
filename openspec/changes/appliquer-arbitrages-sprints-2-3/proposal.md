# Proposition : Appliquer les arbitrages rendus après les sprints 2 et 3

## Why — Pourquoi

La livraison des sprints 2 et 3 de l'audit du 2026-11-30 a laissé des écarts à arbitrer. Le porteur du projet les a tranchés le 2026-12-01 [DÉCISION — porteur du projet, 2026-12-01] :

- l'historique d'un standard et les suggestions de l'IA d'un espace sont renvoyés en entier, alors qu'ADR-0040 impose de paginer toute liste qui croît avec les données [EXISTANT — `RadarResource.historique`, `RadarResource.suggestions`] ;
- la création d'un abonnement `TEAM` par un non-membre répond 403, alors que la convention des refus prévoit 404 [EXISTANT — `SubscriptionResource.create`, `matrice-isolation.tsv`] ;
- le contrôle d'intégrité des impacts n'a pas d'écran [EXISTANT — `GET /api/v1/ops/impacts/integrity`].

## What Changes — Changements

- **BREAKING** `GET /api/v1/radar/espaces/{espaceId}/standards/historique` et `GET …/suggestions` rendent une page au format commun (ADR-0040) ; `POST …/suggestions/{suggestionId}/decision` rend la page demandée au même format. La page des suggestions porte en plus `enAttente`, le nombre de suggestions en attente (PERF-06).
- `POST /api/v1/subscriptions` d'un abonnement `TEAM` répond 404 à un non-membre de l'espace ; le 403 reste celui d'un membre non administrateur (ABO-09).
- L'IHM présente à l'administrateur plateforme un écran « Intégrité des impacts » (COR-15) ; l'opération quitte la liste « API seule » du contrat de l'IHM.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — chaque comportement complète une capacité existante.

### Modified Capabilities — Capacités modifiées

- `performance-api-mcp` : ajout de PERF-06.
- `abonnements-veille` : ajout d'ABO-09.
- `correlation-impact` : ajout de COR-15.

## Périmètre

### Inclus

- Les trois comportements ci-dessus, leurs tests, l'instantané du contrat et les fiches de capacité.
- La consignation des autres arbitrages du 2026-12-01 : synchronisation expirée close puis remplacée (écart validé), scénario COL-15-S1 réécrit, `cross-spawn` adopté avant le délai de Renovate, politique de cloisonnement inchangée tant qu'aucune mesure ne dépasse sa cible, job E2E rendu obligatoire sur `main`.

### Exclu

- Toute migration : les deux listes sont lues par les accès existants.
- Un écran pour l'historique d'un standard : aucun client ne le lit aujourd'hui.

## Impact

Rupture de contrat des trois opérations du radar pour un client tiers ; l'IHM suit dans le même changement. Aucun rôle ni droit nouveau.
