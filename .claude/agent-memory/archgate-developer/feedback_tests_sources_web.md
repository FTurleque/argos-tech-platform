---
name: tests-sources-web
description: Un test de collecte web qui enregistre une adresse publique réelle émet une vraie requête ; ne rendre échues que les sources du StubServer
metadata:
  type: feedback
---

`StubServer` n'intercepte rien : il sert ses chemins et autorise `localhost`. Une source de test à une adresse publique réelle (`https://quarkus.io/feed.xml`) part donc sur Internet si le test lance `CollecteWeb.collecterSourcesEchues`.

**Why:** hors ligne, la collecte échoue avant le code visé et le test reste vert sans rien prouver.

**How to apply:** dans un test de passage planifié, ne rendre échues que les sources dont l'adresse commence par `StubServer.base()` ; garder une adresse réelle pour les seuls chemins sans requête (règle pure, reprise au démarrage). Voir [[e2e-local-sequence]] pour la pile E2E.
