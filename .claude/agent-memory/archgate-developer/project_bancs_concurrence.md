---
name: bancs-concurrence
description: banc de charge Quarkus sur la veille web — 5 connexions Vert.x par hôte et port, délai RestAssured de 30 s imposé par Quarkus
metadata:
  type: project
---

Un banc qui lance des récupérations web simultanées depuis un `@QuarkusTest` (modèle : `signal/web/MesureMemoireContenusWebTest`) bute sur deux plafonds invisibles dans le code du projet :

- le transport Vert.x de `TransportEpingle` garde au plus 5 connexions par hôte et port : un seul serveur simulé plafonne la mesure à 5 récupérations simultanées. Il faut un `ServeurHttpSimule` par demande (un port chacun) et ajouter leurs `localhost:<port>` à `GardeAdresses.exceptions` par `Substitution` ;
- Quarkus fixe à 30 s le délai de lecture de RestAssured dans les tests : une demande retenue plus longtemps se donne son propre délai par requête (`HttpClientConfig`, `http.socket.timeout`).

**Why:** sans ces deux réglages, le banc mesure le plafond de l'outil, pas celui du serveur, ou s'arrête sans rapport.

**How to apply:** avant d'écrire un banc de concurrence sur la veille web, répartir les demandes sur des serveurs simulés distincts et relever les délais par requête ; écrire le rapport avant les assertions. Voir [[delais-sous-charge]] et [[tests-sources-web]].
