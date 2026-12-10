# Lecture des actualités selon le volume

Mesure de PRF-07 pour `GET /api/v1/me/actualites` (toutes, par thème) et `GET /api/v1/me/actualites/themes`, cible p95 < 500 ms (arc42 §10.2 Q-05). Les mesures de la campagne complète sont dans [`mesure-performance-api-mcp.md`](mesure-performance-api-mcp.md), jeu de 2 000 actualités.

## Méthode

Un test Quarkus jetable (PostgreSQL 18 en conteneur, base migrée à V47) remplit l'espace d'un compte : 20 sources web d'espace rangées en 8 thèmes (une sur neuf sans thème), puis des actualités, une par empreinte, chacune portée par une source. Il appelle `ActualitesWeb.page` et `ActualitesWeb.themes` sous le rôle applicatif (RLS active), après `ANALYZE`, deux fois par volume, et compte aussi les empreintes hors RLS. Les durées sont des appels en processus, sans réseau ni sérialisation : la latence HTTP s'y ajoute.

## Mesures

| Actualités visibles | Toutes (page 1) | Un thème (page 1) | Totaux par thème | Comptage hors RLS |
|---|---|---|---|---|
| 2 000 | 209 ms (p50, HTTP) | 320 ms (p50, HTTP) | 143 ms (p50, HTTP) | — |
| 5 000 | 24 à 30 ms | 32 à 33 ms | 13 ms | 12 à 13 ms |
| 10 000 | 43 à 49 ms | 56 à 58 ms | 24 à 25 ms | 17 ms |
| 20 000 | 84 à 88 ms | 127 à 140 ms | 47 à 49 ms | 27 ms |
| 50 000 | 234 à 241 ms | 345 à 351 ms | 139 à 149 ms | 64 à 74 ms |

La première ligne vient de la campagne HTTP, les suivantes du test jetable (base migrée à V48) ; chaque cellule donne le plus petit et le plus grand de deux appels.

Entrée « Sans thème » (PRF-13-S5), même test jetable sur une base migrée à V50, 50 000 actualités visibles dont 7 500 de trois sources sans thème, trois appels par lecture : page 1 de « Sans thème » 326 à 353 ms, page 1 d'un thème 338 à 369 ms, toutes 181 à 194 ms, totaux par thème avec l'entrée « Sans thème » 140 à 159 ms. Lire « Sans thème » coûte comme lire un thème ; les totaux restent une seule requête.

## Lecture

- La lecture parcourt toutes les actualités visibles : elle déduplique les empreintes et compte le total exact. Le coût suit le nombre de lignes, à 5 µs par ligne pour toutes les actualités et 7 µs pour un thème (hors RLS, le comptage seul coûte 1,3 µs par ligne). La cible p95 < 500 ms tient jusqu'à 50 000 actualités visibles, la plus grande mesure.
- Le jeu de 365 jours de conservation (ADR-0041) avec 20 sources à dix articles par jour compte plus de 70 000 lignes : la lecture d'un thème y approcherait 500 ms (extrapolation linéaire, non mesurée).
- La politique de lecture évalue les espaces lisibles et les sources web lisibles du compte une seule fois par requête (V48 : `argos_espaces_lisibles`, `argos_sources_web_lisibles`, sous-requête scalaire du plan), puis compare chaque ligne à ces tableaux. Une politique qui appelle une fonction `SECURITY DEFINER` par ligne, que PostgreSQL n'intègre pas à la requête, coûte environ 80 µs par ligne lue : 4 s pour 50 000 actualités.
- La condition de source de `actualite_lecture` s'écrit par `IN` : un `EXISTS` corrélé est facturé à chaque ligne par le planificateur (coût estimé de plusieurs millions pour 50 000 lignes) et déclenche une compilation JIT de plus de 100 ms par requête. `PolitiqueActualitesTest` garde le coût estimé du plan sous `jit_above_cost`.
- Chaque requête qui évalue la politique construit une fois l'ensemble des citations des sources lisibles : une lecture d'une actualité par son identifiant paie ce coût fixe, 11 à 12 ms pour 50 000 citations visibles.
- « Ma veille » par priorité (p95 160 ms) et par date (168 ms) reste dans la cible : le tri par gravité ne demande aucun index supplémentaire.
