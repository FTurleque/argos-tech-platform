# Scénarios qualité ARGOS

Ce registre complète arc42 section 10. Les seuils sont **Hypothèses à valider** tant qu’ils ne sont pas approuvés et automatisés.

| ID | Type | Stimulus | Environnement | Réponse attendue | Mesure / seuil initial | Vérification | Propriétaire |
|---|---|---|---|---|---|---|---|
| QS-01 | Usage | consultation d’un impact | nominal | source et provenance visibles | 100 % impacts traçables | E2E + intégrité DB | à confirmer |
| QS-02 | Sécurité | contenu CONFIDENTIAL demandé par une analyse | prod | appel LLM bloqué/réduit selon policy | 0 violation | tests policy + audit | Sécurité |
| QS-03 | Défaillance | API GitHub/GitLab retourne 429/5xx | prod | retry borné, curseur stable | 0 perte | chaos/intégration | Backend |
| QS-04 | Défaillance | même élément d’une source reçu plusieurs fois | prod | un seul effet métier | 0 duplication logique | test idempotence | Backend |
| QS-05 | Changement | ajout d’une nouvelle source | dev | nouvel adapter sans couplage domaine | cœur métier inchangé sauf nouveau concept justifié | revue architecture | Architecte |
| QS-06 | Performance | chargement dashboard projet | charge nominale | données pré-calculées rendues sans LLM bloquant | API p95 < 500 ms ; mesuré le 2026-12-01 : 17 opérations API et MCP sur 17 dans la cible, `GET /api/v1/me/veille` p95 = 172,3 ms ([rapport](mesure-performance-api-mcp.md)) ; avis de plus de 20 000 caractères, mesuré le 2026-12-06 : p95 de 91,7 à 185,2 ms pour les pages de 50 avis, 424,2 et 428,3 ms pour celles de 200 ([rapport JSON](/e2e/resultats/performance/pages-profondes-2026-12-06.json)) | campagne `npm --prefix e2e run test:performance` (PERF-01, PERF-02) | Backend |
| QS-07 | Exploitation | redémarrage brutal du backend | prod | reprise des jobs/curseurs | 0 perte ; état READY après recovery | test reprise | Ops |
| QS-08 | Coût | hausse x10 du volume d’items | prod | budgets/quotas empêchent emballement LLM | budget workspace respecté | métriques coût | Produit/FinOps |
| QS-09 | Confidentialité | log d’une erreur adapter contenant un token | prod | secret masqué | 0 secret exploitable dans logs | scanner logs | Sécurité/Ops |
| QS-10 | Résilience | modèle d’IA local indisponible | prod | ingestion continue ; analyse différée ou mode dégradé | aucune perte d’item | test panne fournisseur | Backend |
| QS-11 | Données | suppression d’un workspace | prod | données supprimées/archivées selon politique et embeddings associés traités | 100 % conforme politique | test rétention | DPO/Backend |
| QS-12 | Sécurité | webhook avec signature invalide | sans objet | aucun point d’entrée n’accepte de webhook ([§3.3](../arc42/03-contexte-perimetre.md)) | — | — | — |
| QS-13 | Recherche | requête plein texte standard | prod | résultats pertinents et paginés | cible Q-05 : API p95 < 500 ms ; mesuré le 2026-11-16 : p95 = 250 ms sur 120 000 éléments visibles ([rapport](mesure-qs13-recherche.md)) | benchmark `MesurePerformanceRechercheTest` | Backend |
| QS-14 | PRA | corruption/perte instance DB | prod | restauration depuis sauvegarde | RPO/RTO validés | exercice restore | Ops |
| QS-15 | IA | structured output invalide | prod | réponse refusée ou réparée de façon contrôlée | 0 donnée métier persistée sans validation | tests contract IA | Backend |

## Scénarios encore manquants

Les informations suivantes sont nécessaires avant de fixer des seuils :

- volumétrie d’items/jour ;
- nombre de projets et dépôts ;
- nombre d’utilisateurs simultanés ;
- disponibilité attendue ;
- RPO/RTO validés ;
- convenance des durées de conservation par défaut (principe fixé par [DATA-0056](../adr/DATA-0056-conservation-et-purge-des-donnees-journalisees.md), question Q-9 de la fiche [`exploitation-plateforme`](../../specifications/exploitation-plateforme.md#questions-ouvertes), [§8.13](../arc42/08-concepts-transverses.md#813-questions-ouvertes)) ;
- temps maximal source → visibilité ;
- seuil acceptable de faux positifs/faux négatifs IA ;
- contraintes d’accessibilité au-delà des mises en page (RGAA 4.1.2 retenu pour les mises en page, AFF-05, [audit](audit-accessibilite-mises-en-page.md)) ;
- régions d’hébergement autorisées pour une instance en ligne (l’instance du porteur vise son Synology, [GEN-0026](../adr/GEN-0026-hebergement-synology.md) ; un hébergement en ligne relève d’un ADR à venir).

## Règle de gouvernance

Un scénario n’est considéré `Validé` que si :

1. son propriétaire est nommé ;
2. son seuil est accepté ;
3. sa méthode de vérification est exécutable ;
4. un résultat est conservé en CI, monitoring ou rapport de test.
