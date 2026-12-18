# Proposition : filtrer la recherche d'entités en base

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

À chaque recherche d'entités, le serveur lit jusqu'à 5 000 copies locales avec leurs alias, dans l'ordre des noms, puis normalise chaque nom et chaque alias en Java pour les comparer au texte cherché ; une copie au-delà des 5 000 premières par nom n'est jamais trouvée, sans que rien ne l'indique. Les fiches publiées des médias et des univers sont de même normalisées à chaque requête [EXISTANT — `/docs/audit/2026-12-14/findings.md`, AUD-PER-45 ; `argos-server/src/main/java/io/argos/entites/RechercheEntites.java:50-51`, `:122-136`, `:143-168`].

Le porteur du projet décide de mesurer d'abord le temps de réponse p95 de la recherche avec 5 000 entités, puis de filtrer en base sur une colonne de nom normalisé, la normalisation étant faite par le serveur comme `TexteComparable.normaliser`, avec un `LIMIT` en base et sans extension PostgreSQL (ni `pg_trgm` ni `unaccent`) ; la migration porte le numéro V60 [DÉCISION — porteur du projet, 2026-12-15].

## What Changes — Changements

- Une mesure du p95 de `GET /api/v1/entites?q=` avec 5 000 copies locales est faite avant tout changement, puis rejouée après, et versionnée [DÉCISION — porteur du projet, 2026-12-15].
- La migration V60 ajoute à `entite` le nom normalisé (`nom_normalise`) et les alias normalisés (`alias_normalises`), un index pour l'ordre des noms et un index partiel des copies à reprendre [DÉCISION — porteur du projet, 2026-12-15, pour la colonne et le numéro ; noms des objets : PROPOSITION, design.md D1].
- Les trois écritures d'une copie (`RegistreEntites.copier`, `StockMusique.enregistrer`, `StockOeuvres.assurer`) écrivent les formes normalisées dans la même instruction, calculées par `TexteComparable.normaliser` [DÉCISION — porteur du projet, 2026-12-15].
- Une tâche planifiée `entites-reprise-noms` remplit par lots les copies existantes ; tant qu'une copie n'est pas reprise, la recherche la compare en Java, avec le même résultat (ENT-21-S4) [PROPOSITION — design.md D2, sur le modèle de V37 et `signal-reprise-textes`].
- La recherche filtre les copies en base (`strpos` sur le nom et les alias normalisés, type par `source`), les trie par nom normalisé et identifiant, et n'en lit que 201 ; au-delà de 200 copies correspondantes, chaque résultat porte l'indication `localesIncompletes` et l'IHM affiche « Plus de 200 fiches locales correspondent : précisez votre recherche. » (ENT-21) [DÉCISION — porteur du projet, 2026-12-15, Q-1 et Q-2 ; filtre `strpos` et ordre : PROPOSITION, design.md D3].
- Les fiches publiées des médias et des univers gardent leur comparaison en mémoire, sur des formes normalisées une fois au chargement du catalogue, hors de la borne des copies [PROPOSITION — design.md D4].
- Contrat REST : ajout du champ booléen `localesIncompletes` à `EntiteVue` (ajout compatible) ; `argos-ui/src/api/openapi.json` et `argos-ui/src/api/entites.ts` suivent.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — le comportement complète une capacité existante.

### Modified Capabilities — Capacités modifiées

- `entites-suivies` : ajout d'ENT-21 (recherche des copies locales filtrée en base, liste locale incomplète signalée).
- `catalogue-sujets` : ajout de SUJ-14 (texte cherché compté sans accents, règle d'ENT-22) [DÉCISION — porteur du projet, 2026-12-18].

## Périmètre

### Inclus

- Mesure du p95 avant et après (5 000 copies locales avec alias, sans source externe branchée).
- Migration `V60__noms_normalises_des_entites.sql`, écritures des copies, tâche de reprise, requête de recherche, champ `localesIncompletes`, mention dans la vue `RechercheEntites.vue`.
- Fiche `/docs/specifications/entites-suivies.md`, arc42 §8 (tâches planifiées, inventaire et retour arrière des migrations), modèle physique D-13.

### Exclu

- Index trigramme, `unaccent` ou toute autre extension PostgreSQL : écartés par la décision du porteur.
- La recherche auprès des sources externes (TMDB, MusicBrainz) et sa latence (fiche `entites-suivies`, question sur la cible de latence) : inchangées.
- La portée de `externeIndisponible` (par résultat ou par page, E-Q37 de la fiche) : inchangée ; `localesIncompletes` suit le même modèle.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur connecté | trouve toute copie locale correspondante ; est averti quand la liste locale est incomplète | [PROPOSITION] |
| Collectes TMDB et MusicBrainz | écrivent les formes normalisées avec le nom et les alias | [PROPOSITION] |
| Exploitant | voit la reprise des copies existantes au journal ; peut désactiver la tâche (`off`) | [PROPOSITION] |
| Porteur du projet | fixe la méthode (mesure, colonne normalisée, `LIMIT`, sans extension), le numéro V60, la borne de 200 copies locales, le signal `localesIncompletes` et la cible p95 de 500 ms | [DÉCISION — porteur du projet, 2026-12-15] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Constat source : jusqu'à 5 000 copies relues et normalisées en Java à chaque recherche | [EXISTANT] | `/docs/audit/2026-12-14/findings.md`, AUD-PER-45 |
| `COPIES_MAX = 5000`, lecture `ORDER BY nom, identifiant LIMIT ?` puis filtre `correspond` en Java | [EXISTANT] | `RechercheEntites.java:50-51`, `:113-136` |
| Fiches de médias et d'univers normalisées à chaque requête | [EXISTANT] | `RechercheEntites.java:143-168` |
| Résultats fusionnés triés par nom normalisé puis identifiant, page extraite en mémoire | [EXISTANT] | `RechercheEntites.java:86-97` ; `api/SuiviDesEntites.java:68-77` ; `commun/Page.java` (`extraire`) |
| Normalisation : NFD, marques retirées, minuscules `Locale.ROOT`, bords retirés | [EXISTANT] | `catalog/TexteComparable.java:19-23` |
| Table `entite` : `nom`, `alias text[]`, hors RLS, sous le rôle technique | [EXISTANT] | `argos-server/src/main/resources/db/migration/V43__entites_suivies.sql:46-48`, `:82-98` |
| Écritures d'une copie | [EXISTANT] | `entites/RegistreEntites.java:172-183` ; `entites/StockMusique.java:69-74` ; `entites/StockOeuvres.java:83-89` |
| Modèle de reprise par le serveur d'une colonne calculée | [EXISTANT] | `V37__texte_reduit_des_avis.sql` ; `signal/RepriseTextesAvis.java` ; `application.properties:80-82` |
| Migrations SQL seulement, un numéro par changement | [EXIGENCE] | ADR-0032 (Accepté) |
| Recherche au format paginé commun, fiches locales et externes | [EXIGENCE] | ENT-02 (`/openspec/specs/entites-suivies/spec.md`) |
| p95 des consultations inférieur à 500 ms, hors source externe | [EXIGENCE] | PERF-01 (`/openspec/specs/performance-api-mcp/spec.md`) |
| Méthode : mesurer, puis filtrer en base sur un nom normalisé par le serveur, `LIMIT`, sans extension ; V60 | [DÉCISION] | porteur du projet, 2026-12-15 |
| 200 copies locales au plus ; champ booléen `localesIncompletes` sur chaque résultat et message « Plus de 200 fiches locales correspondent : précisez votre recherche. » ; cible p95 de 500 ms de la recherche locale | [DÉCISION] | porteur du projet, 2026-12-15 (Q-1 à Q-3) |
| V60 libre au 2026-12-15 | [EXISTANT] | `node .claude/scripts/numeros-libres.mjs` (« prochaine V60 »), aucun changement actif ni arc42 §8.7 ne la réserve ; à revérifier avant fusion |

## Écarts constatés

- **Troncature silencieuse** : ENT-02 promet les entités correspondantes des fiches locales ; au-delà des 5 000 premières copies par nom, une copie correspondante n'est pas restituée (`RechercheEntites.java:129-133`).
- **Fiche `entites-suivies`** : la question « Aucune cible de latence de la recherche n'est fixée par une source » (`/docs/specifications/entites-suivies.md:95`) reste ouverte pour la recherche externe ; la cible de la recherche locale est un p95 de 500 ms, celle de PERF-01 [DÉCISION — porteur du projet, 2026-12-15, Q-3].

## Impact

- **Composants** (noms de arc42 §5) : `entites` (recherche, écritures, tâche de reprise), `catalog` (formes normalisées des fiches), `API & Security` (champ de `EntiteVue`), IHM `argos-ui` (mention), PostgreSQL (V60).
- **Contrats d'interface** : champ ajouté `localesIncompletes` à l'élément de `GET /api/v1/entites` ; aucune suppression ; MCP non concerné.
- **Données et persistance** : V60 additive (deux colonnes nullables, deux index) ; reprise par le serveur.
- **Sécurité, confidentialité, droits** : aucun changement : table hors RLS, rôle technique ; le texte cherché est lié en paramètre.
- **Exploitation et observabilité** : nouvelle tâche planifiée (`argos.entites.reprise-noms.cadence`) ; journal du nombre de copies reprises.
- **Documentation durable à mettre à jour** : fiche `entites-suivies` ; arc42 §8 (tâches planifiées, §8.7) ; D-13 ; `docs/architecture/quality/scenarios.md` (QS-06) si la mesure y est reportée.
- **ADR** : ADR-0032 appliqué ; aucun nouvel ADR.

## Conception requise

complète — migration avec reprise par le serveur, requête de recherche, contrat REST et mesure de performance.

## Questions

| ID | Question | Réponse |
|---|---|---|
| Q-1 | Combien de copies locales la recherche rend-elle au plus ? (borne des candidats de chaque source externe : 200, `RechercheEntites.java:47-48`, `CANDIDATS_MAX`) | [DÉCISION — porteur du projet, 2026-12-15] 200 copies locales au plus |
| Q-2 | Forme et libellé du signal d'une liste locale incomplète. | [DÉCISION — porteur du projet, 2026-12-15] champ booléen `localesIncompletes` sur chaque résultat, comme `externeIndisponible`, et message « Plus de 200 fiches locales correspondent : précisez votre recherche. » |
| Q-3 | Cible du p95 de la recherche locale (sans source externe) avec 5 000 copies. | [DÉCISION — porteur du projet, 2026-12-15] 500 ms, la cible de PERF-01 |
