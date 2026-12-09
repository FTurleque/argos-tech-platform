# Lecture des actualités selon le volume

Mesure de PRF-07 pour `GET /api/v1/me/actualites` (toutes, par thème) et `GET /api/v1/me/actualites/themes`, cible p95 < 500 ms (arc42 §10.2 Q-05). Les mesures de la campagne complète sont dans [`mesure-performance-api-mcp.md`](mesure-performance-api-mcp.md), jeu de 2 000 actualités.

## Méthode

Un test Quarkus jetable (PostgreSQL 18 en conteneur, base migrée à V47) remplit l'espace d'un compte : 20 sources web d'espace rangées en 8 thèmes (une sur neuf sans thème), puis des actualités, une par empreinte, chacune portée par une source. Il appelle `ActualitesWeb.page` et `ActualitesWeb.themes` sous le rôle applicatif (RLS active), après `ANALYZE`, deux fois par volume, et compte aussi les empreintes hors RLS. Les durées sont des appels en processus, sans réseau ni sérialisation : la latence HTTP s'y ajoute.

## Mesures

| Actualités visibles | Toutes (page 1) | Un thème (page 1) | Totaux par thème | Comptage hors RLS |
|---|---|---|---|---|
| 2 000 | 209 ms (p50, HTTP) | 320 ms (p50, HTTP) | 143 ms (p50, HTTP) | — |
| 5 000 | 402 à 430 ms | 587 à 611 ms | 240 à 246 ms | 12 à 15 ms |
| 10 000 | 804 à 811 ms | 1 167 à 1 200 ms | 515 à 521 ms | 16 à 18 ms |
| 20 000 | 1 587 à 1 650 ms | 2 322 à 2 527 ms | 972 à 1 137 ms | 27 à 29 ms |
| 50 000 | 4 060 à 4 171 ms | 6 123 ms | 2 548 à 2 687 ms | 63 à 77 ms |

La première ligne vient de la campagne HTTP, les suivantes du test jetable.

## Lecture

- Le coût suit le nombre d'actualités visibles, à environ 80 µs par ligne lue : la requête déduplique les empreintes et compte le total exact, donc elle lit toutes les lignes du périmètre. Le plan montre un parcours séquentiel de `actualite` (2,1 s pour 50 000 lignes) puis un tri de 100 ms ; hors RLS, la même lecture coûte 1,5 µs par ligne.
- Le coût par ligne vient de la politique `actualite_lecture` (V10) : `argos_espace_lisible` et `argos_actualite_lisible` sont des fonctions `SECURITY DEFINER` appelées pour chaque ligne.
- Au-delà d'environ 4 000 actualités visibles, « Actualités » par thème sort de la cible ; au-delà d'environ 6 000, la lecture de toutes les actualités aussi. La conservation garde 365 jours d'actualités (ADR-0041) : 20 sources à dix articles par jour dépassent 70 000 lignes.
- « Ma veille » par priorité (p95 160 ms) et par date (168 ms) reste dans la cible : le tri par gravité ne demande aucun index supplémentaire.
