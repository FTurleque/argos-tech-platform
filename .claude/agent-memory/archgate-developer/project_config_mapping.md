---
name: config-mapping-prefixe-partage
description: un @ConfigMapping refuse au démarrage (SRCFG00050) toute propriété de son préfixe qu'il ne déclare pas
metadata:
  type: project
---

Une interface `@ConfigMapping(prefix = "argos.x")` rend SmallRye strict sur tout le préfixe : une propriété `argos.x.*` lue ailleurs (`cadence` d'un `@Scheduled`, `duree-max-passage` d'un `@ConfigProperty`) arrête le démarrage avec `SRCFG00050`.

**Why:** les préfixes des sources (`argos.entites.tmdb`, `argos.entites.musicbrainz`) sont partagés entre le client et la collecte ; les noms des propriétés ne changent pas dans une refonte.

**How to apply:** sur un préfixe partagé, lire les réglages depuis `org.eclipse.microprofile.config.Config` (voir `io.argos.ingestion.AccesSource`) ; les unitaires ne voient pas ce refus, seul un `@QuarkusTest` le montre.
