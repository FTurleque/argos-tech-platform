# Conception : filtrer la recherche d'entités en base

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : complète — migration avec reprise des lignes existantes par le serveur, requête de recherche, ajout au contrat REST et mesure de performance avant et après.

## Contexte technique

- `RechercheEntites.chercher` normalise le texte, lit les copies locales (`SELECT identifiant, nom, alias FROM entite [WHERE source = ANY (?)] ORDER BY nom, identifiant LIMIT 5000`), les filtre en Java (`Copie.correspond` : nom ou alias normalisé contenant le texte), ajoute les fiches publiées des médias et des univers filtrées en Java, puis les candidats des sources externes (200 au plus par source), et trie le tout par nom normalisé puis identifiant [EXISTANT — `argos-server/src/main/java/io/argos/entites/RechercheEntites.java:86-97`, `:113-168`, `:193-204`].
- `SuiviDesEntites.rechercher` extrait la page demandée de cette liste en mémoire (`Page.extraire`) et porte `externeIndisponible` sur chaque résultat [EXISTANT — `api/SuiviDesEntites.java:68-77` ; `api/EntiteVue.java:26-30`].
- `TexteComparable.normaliser` : décomposition NFD, marques retirées (`\p{M}+`), minuscules `Locale.ROOT`, bords retirés [EXISTANT — `catalog/TexteComparable.java:19-23`]. PostgreSQL ne la reproduit pas sans `unaccent` (écarté par la décision).
- `entite` est hors RLS, sans droit pour `argos_app`, lue et écrite sous le rôle technique ; trois écritures fixent `nom` ou `alias` [EXISTANT — `V43__entites_suivies.sql:46-48`, `:82-98` ; `entites/RegistreEntites.java:172-183` ; `entites/StockMusique.java:69-74` ; `entites/StockOeuvres.java:83-89`].
- Précédent de colonne calculée par le serveur et reprise par une tâche : V37 et `signal-reprise-textes` [EXISTANT — `V37__texte_reduit_des_avis.sql` ; `signal/RepriseTextesAvis.java`].

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ENT-21 | D1 à D5 ; Persistance et intégrité ; Traitements et interactions ; Performance et stratégie de mesure | DC-1, DC-2 |

## Objectifs et non-objectifs

**Objectifs :**
- Toute copie locale correspondante est candidate, quel que soit le nombre de copies.
- Une recherche ne transfère que les copies correspondantes, 201 au plus, et ne normalise en Java que le texte cherché (plus les copies non encore reprises).
- Une liste locale tronquée est signalée.

**Non-objectifs :**
- Recherche floue ou par trigrammes, classement par pertinence.
- Pagination poussée en base : la page se construit toujours sur la liste fusionnée (fiches, copies, sources externes).
- Recherche externe (TMDB, MusicBrainz) et sa latence.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `entites` — `RechercheEntites` | filtrer les copies en base, borner à 200, signaler la troncature, comparer en Java les seules copies non reprises | normaliser en SQL | modifié |
| `entites` — `RegistreEntites`, `StockMusique`, `StockOeuvres` | écrire `nom_normalise` et `alias_normalises` dans l'instruction qui écrit `nom` ou `alias` | écrire un nom sans sa forme normalisée | modifié |
| `entites` — `RepriseNomsEntites` (nom proposé) | remplir par lots les copies sans forme normalisée (tâche `entites-reprise-noms`) | écraser une copie modifiée depuis sa lecture | nouveau |
| `catalog` — `CatalogueMedias`, `CatalogueUnivers` | exposer les formes normalisées des fiches, calculées au chargement | — | modifié |
| `API & Security` — `SuiviDesEntites`, `EntiteVue` | porter `localesIncompletes` sur chaque résultat | changer les champs existants | modifié |
| IHM `argos-ui` — `RechercheEntites.vue`, `contenu/entites.ts` | afficher le message de liste locale incomplète | — | modifié |
| PostgreSQL | colonnes et index de V60 | utiliser une extension | modifié |

## Modèle de domaine et invariants

Non applicable pour le modèle métier (aucune entité nouvelle). Invariants testables :
- INV-1 : pour toute ligne d'`entite` dont `nom_normalise` n'est pas nul, `nom_normalise = TexteComparable.normaliser(nom)` et `alias_normalises[i] = TexteComparable.normaliser(alias[i])` pour tout `i`.
- INV-2 : `nom_normalise` et `alias_normalises` sont nuls ensemble (contrainte de V60) ; non nuls, le serveur écrit un alias normalisé par alias. La base n'impose pas cette cardinalité : un serveur antérieur gardé sur une base en V60 écrit `alias` seul et doit rester accepté.
- INV-3 : le résultat local d'une recherche est le même, à l'ordre près, qu'une copie soit reprise ou non (ENT-21-S4).
- INV-4 : au plus 200 copies locales sont restituées ; `localesIncompletes` est vrai si et seulement si plus de 200 copies correspondent (ENT-21-S5, S6).
- INV-5 : le texte cherché n'est jamais concaténé à la requête ; il est comparé par `strpos`, sans caractère de motif (ENT-21-S7).

## Traitements et interactions

### DC-1 — Recherche d'entités avec filtre en base

Question : comment la recherche réunit-elle les copies locales filtrées en base, les copies non reprises, les fiches publiées et les sources externes ? Type : diagramme de séquence UML. Vue cible. Concerne ENT-21 (S1, S4, S5, S8).

```mermaid
sequenceDiagram
    actor Utilisateur
    participant Api as EntitesResource
    participant Suivi as SuiviDesEntites
    participant Recherche as RechercheEntites
    participant Base as PostgreSQL
    participant Catalogue as Catalogues des médias et des univers
    participant Externes as Sources externes
    Utilisateur->>Api: GET /api/v1/entites?q=texte
    Api->>Suivi: rechercher(texte, type, page)
    Suivi->>Recherche: chercher(texte, type)
    Recherche->>Recherche: normaliser le texte une fois
    Recherche->>Base: copies dont nom_normalise ou un alias normalisé contient le texte, 201 au plus, par nom normalisé
    Base-->>Recherche: copies correspondantes
    Recherche->>Base: copies non reprises (index partiel, vide après la reprise)
    Base-->>Recherche: copies à comparer en Java
    Recherche->>Catalogue: fiches publiées dont une forme normalisée contient le texte
    Catalogue-->>Recherche: fiches
    opt source externe branchée pour le type
        Recherche->>Externes: chercher(texte, type)
        Externes-->>Recherche: 200 candidats au plus, ou indisponible
    end
    Recherche-->>Suivi: résultats triés, externeIndisponible, localesIncompletes
    Suivi-->>Api: page au format commun
    Api-->>Utilisateur: 200, chaque élément avec localesIncompletes
```

Explication : la première requête porte le filtre et la borne en base ; 201 lignes lues signalent plus de 200 copies correspondantes, la 201e est écartée. La seconde requête ne lit que les copies dont la forme normalisée manque (index partiel `entite_nom_a_normaliser`) : elle rend des lignes entre la migration et la fin de la reprise, ou après un retour arrière, et ces lignes sont comparées par `TexteComparable.normaliser` comme aujourd'hui ; la borne de 200 s'applique à l'union, dans l'ordre (nom normalisé, identifiant). Les fiches publiées et les candidats externes ne comptent pas dans la borne.

### DC-2 — Écriture et reprise des formes normalisées

Question : quand les formes normalisées d'une copie sont-elles écrites ? Type : organigramme (flowchart). Vue cible. Concerne ENT-21 (S3, S4).

```mermaid
flowchart TD
    A["Copie écrite : résolution, collecte TMDB, collecte MusicBrainz"] --> B["Nom et alias normalisés par le serveur"]
    B --> C["Même instruction SQL : nom, alias, nom_normalise, alias_normalises"]
    D["Migration V60 : colonnes nulles pour les copies existantes"] --> E["Tâche entites-reprise-noms : lot de 500 copies sans forme normalisée"]
    E --> F{"Nom et alias inchangés depuis la lecture du lot ?"}
    F -->|oui| G["Formes normalisées enregistrées"]
    F -->|non| H["Ligne laissée : son écriture a déjà posé ses formes, ou le lot suivant la reprend"]
    G --> I{"Copies restantes ?"}
    H --> I
    I -->|oui| E
    I -->|non| J["Index partiel vide : la recherche ne compare plus rien en Java"]
```

Explication : l'`UPDATE` de reprise porte en garde le nom et les alias lus (`WHERE identifiant = ? AND nom = ? AND alias = ? AND nom_normalise IS NULL`), si bien qu'une collecte concurrente qui renomme la copie n'est jamais écrasée.

## États et transitions

Non applicable — aucun cycle de vie ; une copie passe une fois de « non reprise » à « reprise ».

## Contrats d'interface

| Élément | Valeur |
|---|---|
| Opération et chemin | `GET /api/v1/entites?q=&type=&page=&size=` (inchangés) |
| Authentification / autorisations | inchangées (`@Authenticated`, limite de débit par compte) |
| Champs | ajout à chaque élément de `localesIncompletes` (booléen, requis, vrai si plus de 200 copies locales correspondent, [DÉCISION — porteur du projet, 2026-12-15, Q-1 et Q-2]) ; `@Schema` décrit ; les autres champs sont inchangés |
| Erreurs et codes | inchangés (400 `DONNEE_INVALIDE`, 401, 429) |
| Pagination, tri | format commun ; `total` compte la liste fusionnée bornée ; tri inchangé |
| Compatibilité | ajout de champ : un client qui l'ignore fonctionne ; `argos-ui/src/api/openapi.json` régénéré et `argos-ui/src/api/entites.ts` complété ; MCP non concerné |

## Persistance et intégrité

### DC-3 — Colonnes ajoutées à `entite`

Question : quelles colonnes et quels index V60 ajoute-t-elle ? Type : diagramme entité-association. Vue cible. Concerne ENT-21.

```mermaid
erDiagram
    entite {
        text identifiant PK
        text source
        text type
        text nom
        text_array alias
        text nom_normalise "V60, nullable, forme de TexteComparable.normaliser"
        text_array alias_normalises "V60, nullable, un alias normalisé par alias"
        timestamptz mis_a_jour_le
        timestamptz suivie_le
    }
```

Explication : migration `V60__noms_normalises_des_entites.sql` (numéro réservé par la décision du porteur, ADR-0032), dans une transaction :
- `ALTER TABLE entite ADD COLUMN nom_normalise text, ADD COLUMN alias_normalises text[]` : colonnes nullables sans défaut, l'ajout ne réécrit pas la table ;
- `entite_noms_normalises_ck CHECK ((nom_normalise IS NULL) = (alias_normalises IS NULL))` (INV-2) ;
- `CREATE INDEX entite_nom_normalise ON entite (nom_normalise COLLATE "C", identifiant COLLATE "C")` : ordre des noms et des identifiants identique à celui de Java (points de code), borne lue dans l'index (D3) ;
- `CREATE INDEX entite_nom_a_normaliser ON entite (identifiant) WHERE nom_normalise IS NULL` : copies à reprendre, vide après la reprise ;
- aucun droit ni aucune politique ne change (table hors RLS, rôle technique, droits par défaut de V22) ; aucune nouvelle table : `ProprieteTablesTest` et `ConservationCompleteTest` inchangés ;
- en-tête : décision, reprise par la tâche `entites-reprise-noms`, évolution de la normalisation (une nouvelle migration remet les colonnes à `NULL` pour que la reprise les recalcule), retour arrière.

## Transactions, concurrence et idempotence

- Chaque écriture pose nom, alias et formes normalisées dans la même instruction : aucune fenêtre où une copie a un nom sans sa forme.
- `StockOeuvres.assurer` (`ON CONFLICT DO UPDATE SET nom = …`) met aussi à jour `nom_normalise` ; il ne touche pas aux alias, dont la forme reste cohérente.
- La reprise est idempotente : un lot ne lit que `nom_normalise IS NULL` et l'`UPDATE` est gardé par le nom et les alias lus (DC-2). Lots par ordre d'identifiant à partir du dernier lu, comme `RepriseTextesAvis`.
- La recherche est en lecture seule, hors transaction propre.

## Sécurité et isolation

- Le texte cherché (2 à 100 caractères) est lié en paramètre ; `strpos` ne lit aucun caractère de motif : `%`, `_` et `\` sont pris à la lettre (INV-5).
- Aucune donnée de compte : la table reste hors RLS ; l'état de suivi et les comptes de suiveurs restent calculés comme aujourd'hui.

## Gestion des erreurs et reprise

- Tâche de reprise : frontière d'erreur par copie (arc42 §8.5) ; une copie en erreur imprévue est journalisée avec sa cause et laissée, les suivantes sont reprises, l'erreur est relancée en fin de passage (`BilanPassage`).
- Panne de base pendant une recherche : erreur commune existante (500), inchangée.
- Copie non reprise : trouvée par la comparaison en Java (INV-3) ; aucun état dégradé visible.

## Observabilité

- Tâche `entites-reprise-noms` observée (`@TacheObservee`) ; journal INFO du nombre de copies reprises par passage, rien quand l'index partiel est vide.
- Aucune métrique nouvelle.

## Performance et stratégie de mesure

- Méthode [DÉCISION — porteur du projet, 2026-12-15] : mesurer d'abord, sur la pile de test locale de la campagne (`e2e/compose.yaml`, sans clé TMDB ni contact MusicBrainz : aucune requête externe), le p95 de `GET /api/v1/entites` avec 5 000 copies locales portant chacune deux alias accentués, pour plusieurs textes : un texte fréquent de deux lettres, un texte rare, un texte accentué, un texte avec type (`type=PERSONNE`) ; nombre d'appels et concurrence de la campagne PERF-02 ; comptes et limite de débit adaptés pour ne pas recevoir de 429.
- Outil [PROPOSITION] : un script de mesure et un jeu de données dans `e2e/performance/` (noms proposés : recherche-entites.mjs, donnees-entites.sql ; modèle : `e2e/performance/pages-profondes.mjs`), rapports recherche-entites-<date>-avant.json puis -apres.json dans `e2e/resultats/performance/`.
- Cible : p95 de 500 ms pour la recherche locale, celle de PERF-01 [DÉCISION — porteur du projet, 2026-12-15, Q-3] ; les deux mesures sont consignées quel que soit leur résultat, et le filtre en base est fait même si la mesure de départ est dans la cible (décision du porteur).
- Plan : `EXPLAIN (ANALYZE, BUFFERS)` de la requête filtrée sur 5 000 lignes consigné dans la revue `relecteur-donnees` (balayage séquentiel attendu pour un texte rare, parcours de `entite_nom_normalise` arrêté après 201 lignes pour un texte fréquent).

## Compatibilité, migration et retour arrière

- Déploiement : V60 s'applique au démarrage ; la recherche est juste dès le démarrage (comparaison en Java des copies non reprises) ; la tâche de reprise vide l'index partiel au premier passage.
- Serveur antérieur gardé sur une base en V60 : il écrit `nom` sans sa forme normalisée. `StockMusique` et `StockOeuvres` antérieurs laisseraient une forme périmée sur une copie déjà reprise : avant de revenir à une version qui lit les colonnes, `UPDATE entite SET nom_normalise = NULL, alias_normalises = NULL WHERE mis_a_jour_le >= <instant du retour arrière>` (modèle V37, arc42 §8.7) ; une copie renommée sans changer `mis_a_jour_le` n'existe pas (les trois écritures le posent).
- Retour arrière complet : `DROP INDEX entite_nom_a_normaliser, entite_nom_normalise ; ALTER TABLE entite DROP CONSTRAINT entite_noms_normalises_ck, DROP COLUMN alias_normalises, DROP COLUMN nom_normalise ;` et retrait de la ligne V60 de `flyway_schema_history`, sans perte de données sources.
- Contrat : ajout compatible ; une IHM antérieure ignore `localesIncompletes`.

## Décisions, alternatives et compromis

### D1 — Deux colonnes normalisées, nom et alias

- **Statut** : [DÉCISION] pour la colonne de nom normalisé (porteur du projet, 2026-12-15) ; [PROPOSITION] pour la colonne des alias et les noms des objets.
- **Choix** : `nom_normalise text` et `alias_normalises text[]`, calculés par `TexteComparable.normaliser`.
- **Justification** : la recherche porte sur le nom et les alias (ENT-02, `RechercheEntites.java:116-119`) ; garder un tableau parallèle à `alias` évite tout séparateur qui ferait correspondre un texte à cheval sur deux alias.
- **Alternatives écartées** : une seule colonne concaténée — correspondances à cheval sur deux alias, ou séparateur à interdire dans le texte cherché ; `unaccent` ou `pg_trgm` — écartés par la décision.
- **Compromis** : un tableau de plus à tenir cohérent, gardé par INV-2.
- **ADR** : non : application d'ADR-0032.

### D2 — Reprise par une tâche du serveur, comparaison en Java en attendant

- **Statut** : [PROPOSITION]
- **Choix** : tâche `entites-reprise-noms` (`argos.entites.reprise-noms.cadence=1h`, `off` la désactive), lots de 500 ; la recherche compare en Java les copies non reprises.
- **Justification** : la normalisation ne se fait pas en SQL sans extension, et ADR-0032 exclut les migrations Java ; même solution que V37, éprouvée.
- **Alternatives écartées** : reprise synchrone au démarrage — retarde le démarrage et ajoute un cas d'échec au démarrage ; colonne `NOT NULL` — impossible sans valeur calculable en SQL.
- **Compromis** : deux chemins de comparaison tant que la reprise n'est pas passée ; INV-3 les rend équivalents. Les copies non reprises sont lues sans borne, dans la même instruction que les copies reprises (`UNION ALL`, un seul instantané : une copie que la reprise écrit pendant la recherche est lue une fois) : un coût transitoire, de la migration au premier passage de la reprise, ou durable si `argos.entites.reprise-noms.cadence=off` ; borner cette lecture contredirait ENT-21-S4.
- **ADR** : non.

### D3 — Filtre `strpos`, ordre `COLLATE "C"`, 201 lignes lues

- **Statut** : [PROPOSITION] ; valeur 200 : [DÉCISION — porteur du projet, 2026-12-15, Q-1]
- **Choix** : `WHERE (strpos(nom_normalise, ?) > 0 OR EXISTS (SELECT 1 FROM unnest(alias_normalises) AS alias_normalise WHERE strpos(alias_normalise, ?) > 0)) [AND source = ANY (?)] ORDER BY nom_normalise COLLATE "C", identifiant COLLATE "C" LIMIT 201`.
- **Justification** : `strpos` est une recherche de sous-chaîne exacte, comme `String.contains`, sans échappement ; l'ordre « C » suit les points de code, comme le tri Java, si bien que les 200 copies retenues sont les 200 premières de la liste finale ; la 201e ligne signale la troncature sans compter toute la table.
- **Alternatives écartées** : `LIKE '%…%'` — échappement à tenir ; `count(*)` séparé — seconde lecture de la table.
- **Compromis** : un texte rare fait lire toute la table en base, par balayage séquentiel et tri des premières lignes ou par parcours de l'index `entite_nom_normalise` selon les statistiques (5 000 lignes lues en base au lieu de 5 000 lignes transférées et normalisées ; moins de 6 ms d'exécution pour « zygmunt » sur 5 000 copies, rapport « après »). Le tri Java des copies compare par point de code, comme la collation « C » ; `String.compareTo`, par unité UTF-16, inverserait un caractère hors du plan de base et un caractère de U+E000 à U+FFFF. `localesIncompletes` se calcule sur les lignes lues, avant l'écart des identifiants illisibles.
- **ADR** : non.

### D4 — Fiches publiées normalisées au chargement, hors borne

- **Statut** : [PROPOSITION]
- **Choix** : `CatalogueMedias` et `CatalogueUnivers` gardent, pour chaque fiche publiée, ses formes normalisées (libellé, identifiant, alias), calculées au chargement ; la recherche les filtre sans normaliser.
- **Justification** : les fiches sont des fichiers du catalogue, absents d'`entite` tant qu'aucune résolution ne les copie ; leur nombre est celui du catalogue publié (2 médias, 7 univers).
- **Alternatives écartées** : copier les fiches dans `entite` — mélange le catalogue et les copies conservées (purge `entites-non-suivies`).
- **Compromis** : aucun.
- **ADR** : non.

### D5 — Signal de liste locale incomplète sur chaque résultat

- **Statut** : [DÉCISION — porteur du projet, 2026-12-15, Q-2]
- **Choix** : champ `localesIncompletes` sur chaque élément, comme `externeIndisponible` ; message de l'IHM « Plus de 200 fiches locales correspondent : précisez votre recherche. ».
- **Justification** : même forme que la mention existante, sans changer la structure de la page commune (ADR-0040) ; une liste tronquée n'est jamais vide, si bien que la limite d'E-Q37 ne s'applique pas.
- **Alternatives écartées** : champ au niveau de la page — change le format paginé commun pour une seule route.
- **Compromis** : information répétée sur chaque élément.
- **ADR** : non.

## Risques

- Une forme normalisée périmée après un retour arrière partiel → procédure de remise à `NULL` (Compatibilité) consignée en §8.7.
- Une évolution de `TexteComparable.normaliser` rend les colonnes périmées → règle de l'en-tête de V60 (nouvelle migration qui remet à `NULL`) et test d'INV-1.

## Écarts code / tests / specs / documentation

- ENT-02 promet toutes les entités correspondantes des fiches locales ; le code tronque au-delà de 5 000 copies lues (`RechercheEntites.java:129-133`) : ENT-21 le corrige.
- La fiche `entites-suivies` (ligne 50, tableau de l'API) ne liste pas `localesIncompletes` : à compléter.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ENT-21-S1, S2, S7 | intégration Quarkus | `entites/RechercheEntitesTest` (nom proposé) sur base de test : 5 001 copies, accents et alias, `0%` | à écrire |
| ENT-21-S3 | intégration Quarkus | même classe : renommage par `StockMusique.enregistrer` | à écrire |
| ENT-21-S4 | migration | `chain/MigrationV60Test` (nom proposé, modèle `chain/MigrationV58Test`) : `BaseJetable.migrer("59")`, copies, `migrer("60")`, recherche avant et après `RepriseNomsEntites.reprendre()` | à écrire |
| ENT-21-S5, S6, S8 | intégration Quarkus + API | `entites/RechercheEntitesTest` ; `api/EntitesResourceTest` (champ `localesIncompletes`) | à écrire |
| ENT-21-S5 (IHM) | unitaire IHM | `argos-ui/tests/vues/entites.spec.ts` : message affiché si un résultat porte `localesIncompletes` | à écrire |
| INV-1, INV-2 | intégration | test des trois écritures et de la contrainte de V60 | à écrire |
| Mesure | performance | rapports avant et après sous `e2e/resultats/performance/` | à réaliser |

## Documentation durable impactée

- `/docs/specifications/entites-suivies.md` : en-tête (changement), tableau de l'API (`localesIncompletes`), règles de recherche, critères, traçabilité ENT-21, question sur la latence.
- `/docs/architecture/arc42/08-concepts-transverses.md` : tâche `entites-reprise-noms` (§8.5, contrôlée par `scripts/verifier-docs.mjs`), inventaire et retour arrière de V60 (§8.7).
- `/docs/architecture/diagrams/d-13-modele-physique.md` : colonnes et index d'`entite`.
- `/docs/architecture/quality/scenarios.md` : QS-06, si la mesure y est reportée.

## Questions ouvertes

Aucune. Q-1 à Q-3 (proposal.md, « Questions ») ont leur réponse : 200 copies locales au plus, champ `localesIncompletes` et son message, cible p95 de 500 ms [DÉCISION — porteur du projet, 2026-12-15].
