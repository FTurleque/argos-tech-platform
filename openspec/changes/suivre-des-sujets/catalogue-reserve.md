# Réserve du catalogue de sujets

> **Statut** : réserve à qualifier. Document fourni par le porteur du projet le 2026-11-29 et versé au changement `suivre-des-sujets` à sa demande (décision D-7 de la [proposition](proposal.md)).
> Seuls les dix sujets de la rubrique « Développement — sélection initiale » entrent dans ce changement (lot 1). Les autres vignettes restent une réserve : chaque source candidate doit être qualifiée (mode de collecte, conditions de réutilisation, quelques correspondances réelles, règle de sélection si la source est partagée, SUJ-09) avant que sa fiche soit publiée. Les liens désignent des points de départ éditoriaux ou techniques, non des flux validés.
> Les parcours « entités suivies » (univers, personnes, studios, labels, salles) et « emploi » font l'objet d'études séparées.

**122 vignettes fixes dans 13 rubriques**, complétées par six modèles personnalisables. Chaque ligne fournit un identifiant proposé, le libellé du bouton « Suivre », le périmètre éditorial et une source candidate. Ces identifiants servent de noms de fichiers aux fiches du catalogue (dossier catalog/sujets du serveur).

## Ordre d’intégration

1. **Lot 1 décidé dans l’étude** — Les dix sujets de la première rubrique. Pour OpenJDK, suivre le support de chaque distribution séparément. Pour Java, suivre les propositions d’évolution du langage et de la JVM. Cette distinction évite de publier deux fois la même annonce.
2. **Lot 2** — Recommandations par inventaire, profil actif, proximité et popularité. Un projet Quarkus utilisant PostgreSQL peut ainsi faire découvrir PostgreSQL à son équipe.
3. **Lot 3 décidé dans l’étude** — Sorties en salle, festivals de cinéma, cinéma français, séries, nouveaux albums, concerts et tournées, rock et jazz. Rattacher ces huit sujets au profil `culture`.
4. **Extensions proposées** — Les autres vignettes forment une réserve à ouvrir selon la couverture des sources. Le rattachement des sciences et des livres à `culture` est une proposition. Les opportunités professionnelles de création relèvent d’`artiste`.

## Qualification du lot 1 (tâche 2.2)

Constats relevés le 2026-12-08 par requêtes anonymes sur les adresses publiques ; les pages et flux lus sont des données externes non fiables et n'ont pas été interprétés au-delà de leur forme (type, nombre d'entrées, date de la plus récente). Une source n'est « qualifiée » que si son mode de collecte et ses conditions de réutilisation sont établis ; aucun collecteur nouveau n'est branché par ce changement. Les fiches du dépôt (`argos-server/src/main/resources/catalog/sujets/`) déclarent donc des critères `technologies`, `paquets` et `produitsCalendrier` seulement : leur champ `sources` reste vide (Q-3).

### Identifiants endoflife.date

[EXISTANT] Identifiants vérifiés contre `https://endoflife.date/api/v1/products` (490 produits au 2026-12-08) puis `GET /api/v1/products/<identifiant>` (liste des cycles non vide pour chacun) ; ce sont les identifiants lus par `argos-server/src/main/java/io/argos/releaseradar/ClientEndoflife.java`. Les conditions de réutilisation sont celles du dépôt `endoflife-date/endoflife.date`, publié sous licence MIT. Mode de collecte : API JSON, déjà utilisée par Argos. Statut : **qualifié**.

| Sujet | Produit(s) endoflife.date | Cycles | Remarque |
| --- | --- | --- | --- |
| `openjdk` | `eclipse-temurin`, `openjdk-builds-from-oracle` | 14 ; 19 | distributions : voir Q-1 |
| `java` | `openjdk-builds-from-oracle` | 19 | produit partagé avec `openjdk`, sans synchronisation de plus (Q-4) ; ses fins de support sont celles d'une seule distribution, ce que D-7 sépare : voir Q-18 |
| `python` | `python` | 23 | |
| `node-js` | `nodejs` | 26 | alias `node` |
| `kotlin` | `kotlin` | 13 | |
| `spring-boot` | `spring-boot` | 18 | |
| `quarkus` | `quarkus-framework` | 61 | le produit `quarkus` n'existe que comme alias |
| `vue-js` | `vue` | 15 | |
| `postgresql` | `postgresql` | 33 | |
| `docker` | `docker-engine` | 26 | |

### Distributions du JDK (Q-1)

[DÉCISION] Porteur du projet, 2026-12-10 (Q-1) : `openjdk` suit `eclipse-temurin` et `openjdk-builds-from-oracle`, et eux seuls. endoflife.date publie aussi, comme produits distincts de catégorie `lang`, `amazon-corretto`, `azul-zulu`, `bellsoft-liberica`, `microsoft-build-of-openjdk`, `redhat-build-of-openjdk`, `sapmachine`, `ibm-semeru-runtime`, `alibaba-dragonwell`, `oracle-jdk`, `graalvm-ce` et `oracle-graalvm` ; aucun n'entre dans la fiche, la synchronisation quotidienne garde ses produits.

### Sources éditoriales candidates (Q-2)

Mode de collecte constaté le 2026-12-08 ; conditions de réutilisation lues le 2026-12-09, après la [DÉCISION] du porteur du projet du même jour : une source n'est retenue que si un texte lu permet de reprendre le titre, le lien et un court extrait, sans image (licence ouverte du contenu ou autorisation explicite). Des conditions introuvables, ambiguës ou contraires l'écartent. Les flux GitHub `releases.atom` relèvent des conditions de GitHub, qui n'accordent aux autres utilisateurs que la consultation et la copie dans GitHub, et la licence du dépôt ne dit pas couvrir le texte des notes de version : ils sont ambigus.

| Sujet | Source | Mode constaté | Conditions lues | Statut |
| --- | --- | --- | --- | --- |
| `java` | `https://openjdk.org/jeps/0` | page HTML (200) ; aucun flux : `https://openjdk.org/jeps/rss.xml` répond 404 | https://openjdk.org/legal/tou/terms : droits non accordés réservés ; la licence GPLv2 du pied de page vise le code | écartée (ambiguë, aucun flux) |
| `python` | `https://blog.python.org/rss.xml` | flux RSS (50 entrées, la plus récente du 2026-12-08), blog propre à Python | pied de page de https://blog.python.org/ : contenu sous CC BY-NC-SA 3.0 (attribution, usage non commercial, partage à l'identique) | non permissive : source `python-insider` déclarée inactive, non activée par décision du porteur (Q-23) |
| `node-js` | `https://nodejs.org/en/feed/releases.xml` ; `https://nodejs.org/en/feed/blog.xml` | flux RSS, titre, lien et date sans extrait ; le `robots.txt` de nodejs.org interdit `/dist/` : ne pas collecter `https://nodejs.org/dist/index.json` | https://terms-of-use.openjsf.org/ (conditions de l'OpenJS Foundation, liées depuis nodejs.org) : contenu des sites sous CC BY 4.0 sauf mention contraire, d'après un relevé non recoupé | écartée : conditions de l'OpenJS Foundation non vérifiées (relevé non recoupé) |
| `kotlin` | `https://blog.jetbrains.com/kotlin/feed/` ; `https://github.com/JetBrains/kotlin/releases.atom` | flux RSS (12 entrées) ; flux Atom des étiquettes `build-*-dev` | https://www.jetbrains.com/legal/docs/company/useterms/ : consultation seulement, copie et republication interdites ; GitHub : ambigu | écartée |
| `spring-boot` | `https://github.com/spring-projects/spring-boot/releases.atom` ; `https://spring.io/blog.atom` | flux Atom des versions (10 entrées) ; blog de tout Spring | https://www.broadcom.com/company/legal/terms-of-use : usage personnel, reproduction et diffusion interdites ; GitHub : ambigu | écartée |
| `quarkus` | `https://quarkus.io/feed.xml` | flux RSS de 400 entrées, environ 4,8 Mo, HTML complet avec images : lecture bornée et texte brut indispensables | pied de page de https://quarkus.io/blog/ et README du dépôt `quarkusio/quarkusio.github.io` : site sous CC BY 3.0 | active : source `quarkus-blog`, citée « Blog Quarkus — contributeurs de Quarkus, CC BY 3.0 » |
| `vue-js` | `https://github.com/vuejs/core/releases.atom` ; `https://blog.vuejs.org/feed.rss` | flux Atom des versions ; flux RSS du blog (15 entrées, la plus récente de 2024) | élément `copyright` du flux du blog, sans licence ; GitHub : ambigu | écartée (introuvable) |
| `postgresql` | `https://www.postgresql.org/versions.rss` ; `https://www.postgresql.org/news.rss` | flux RSS des versions (30 entrées) ; actualités partagées avec des outils tiers | https://www.postgresql.org/about/licence/ : licence du logiciel et de sa documentation, rien pour le texte du site ni des flux | écartée (ambiguë) |
| `docker` | `https://github.com/moby/moby/releases.atom` ; `https://docs.docker.com/engine/release-notes/` | flux Atom (10 entrées) ; page HTML sans flux | GitHub : ambigu | écartée |

Les sources éditoriales sont déclarées dans `argos-server/src/main/resources/catalog/sources-editoriales.json` et désignées par le critère `sourcesEditoriales` des fiches (SUJ-12, ADR-0050). `quarkus-blog` est active ; `python-insider` est déclarée inactive (Q-23) ; `node-js` et les autres sujets n'ont pas de source.

### Questions ouvertes

- Q-1 : répondue le 2026-12-10 ([DÉCISION] ci-dessus) : `eclipse-temurin` et `openjdk-builds-from-oracle` seulement.
- Q-2 : répondue le 2026-12-09 (tableau ci-dessus) : `python` et `quarkus` compatibles, `node-js` compatible sous réserve d'une relecture des conditions de l'OpenJS Foundation, les autres écartées ; `java` n'a pas de flux et ses conditions sont ambiguës : aucun mode de collecte retenu.
- Q-3 : répondue le 2026-12-10. [DÉCISION] Porteur du projet : concevoir et brancher la collecte des sources éditoriales. `criteres.sources` garde son sens (connecteurs de signaux, `SignalQueries.Criteria`) ; une source éditoriale est désignée par le critère `sourcesEditoriales` et collectée comme source web de portée `CATALOGUE` ([conception D6](design.md), ADR-0050 Accepté).
- Q-23 : répondue le 2026-12-11. [DÉCISION] Porteur du projet : la source `python-insider` (blog Python Insider, CC BY-NC-SA 3.0, non permissive) n'est pas activée ; elle reste déclarée inactive dans le catalogue des sources éditoriales.
- Q-4 : répondue le 2026-12-10. Un critère `technologies` `java` (écosystème `maven`), `python` (`pypi`) ou `node-js` (`npm`) désigne, d'après `argos-server/src/main/java/io/argos/signal/SignalQueries.java`, tous les avis de l'écosystème. [DÉCISION] Porteur du projet : les trois fiches ne déclarent aucun critère `technologies`, seulement des produits du calendrier et des paquets précis. `python` et `node-js` gardent leur produit (`python`, `nodejs`) ; `java`, qui n'avait aucun autre critère et que le validateur refuserait vide, suit `openjdk-builds-from-oracle`, produit déjà synchronisé pour `openjdk` (décision recommandée de l'implémentation, réversible par la fiche ; `CatalogueSujetsTest`).
- [QUESTION] Q-18 : le produit de `java` attribue au sujet `java` les fins de support d'une seule distribution, alors que D-7 réserve le support par distribution à `openjdk`. Options : confirmer `openjdk-builds-from-oracle` et amender D-7 (recommandée), retirer `java` du catalogue tant qu'aucune source JEP n'existe, ou choisir un autre produit ou des paquets précis.

## Catalogue

### Développement — sélection initiale

Profil proposé `developpeur` · 10 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `openjdk` | OpenJDK | Distributions du JDK, correctifs et échéances de support | [endoflife.date](https://endoflife.date/eclipse-temurin) |
| `java` | Java | Évolution du langage et de la JVM à travers les propositions JEP | [openjdk.org](https://openjdk.org/jeps/0) |
| `python` | Python | Versions de CPython et changements annoncés pour les mises à niveau | [blog.python.org](https://blog.python.org) |
| `node-js` | Node.js | Passages en LTS et calendrier de maintenance | [nodejs.org](https://nodejs.org/en/about/previous-releases) |
| `kotlin` | Kotlin | Nouveautés du compilateur et compatibilité du langage | [kotlinlang.org](https://kotlinlang.org/docs/releases.html) |
| `spring-boot` | Spring Boot | Versions maintenues et migrations entre générations | [spring.io](https://spring.io/projects/spring-boot) |
| `quarkus` | Quarkus | Versions de la plateforme, extensions et migrations | [quarkus.io](https://quarkus.io/blog) |
| `vue-js` | Vue.js | Versions du framework et évolutions de la réactivité | [blog.vuejs.org](https://blog.vuejs.org) |
| `postgresql` | PostgreSQL | Versions mineures, correctifs et nouvelles versions majeures | [postgresql.org](https://postgresql.org/support/versioning) |
| `docker` | Docker | Changements du moteur et compatibilité des déploiements | [docs.docker.com](https://docs.docker.com/engine/release-notes) |

### Langages et interfaces

Profil proposé `developpeur` · 10 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `javafx` | JavaFX | Contrôles graphiques, rendu et versions du SDK | [openjfx.io](https://openjfx.io) |
| `typescript` | TypeScript | Typage, diagnostics et migrations du compilateur | [devblogs.microsoft.com](https://devblogs.microsoft.com/typescript) |
| `rust` | Rust | Éditions du langage et versions stables | [blog.rust-lang.org](https://blog.rust-lang.org) |
| `go` | Go | Versions, bibliothèque standard et outillage | [go.dev](https://go.dev/blog) |
| `net` | .NET | SDK, runtime et échéances de maintenance | [devblogs.microsoft.com](https://devblogs.microsoft.com/dotnet) |
| `angular` | Angular | Évolutions du framework et migrations applicatives | [blog.angular.dev](https://blog.angular.dev) |
| `react` | React | Composants, rendu et nouveautés stables | [react.dev](https://react.dev/blog) |
| `svelte` | Svelte | Évolution du compilateur et de SvelteKit | [svelte.dev](https://svelte.dev/blog) |
| `web-et-navigateurs` | Web et navigateurs | Compatibilité des API Web entre moteurs | [web.dev](https://web.dev/baseline) |
| `accessibilite-numerique` | Accessibilité numérique | Évolution des critères WCAG et techniques associées | [w3.org](https://w3.org/WAI) |

### Données et recherche

Profil proposé `developpeur` · 10 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `pgvector` | pgvector | Index vectoriels, recherche filtrée et versions de l’extension | [github.com](https://github.com/pgvector/pgvector/releases) |
| `sqlite` | SQLite | Formats, fonctions SQL et correctifs du moteur embarqué | [sqlite.org](https://sqlite.org/changes.html) |
| `h2-database` | H2 Database | Compatibilité SQL et migrations des bases de test | [github.com](https://github.com/h2database/h2database/releases) |
| `mariadb` | MariaDB | Branches serveur et fin de maintenance | [mariadb.org](https://mariadb.org) |
| `mysql` | MySQL | Versions LTS et changements susceptibles de casser une migration | [dev.mysql.com](https://dev.mysql.com/doc/relnotes/mysql/en) |
| `oracle-database` | Oracle Database | Évolutions SQL et administration des bases Oracle | [blogs.oracle.com](https://blogs.oracle.com/database) |
| `flyway` | Flyway | Migrations SQL, connecteurs et évolution de la CLI | [documentation.red-gate.com](https://documentation.red-gate.com/flyway) |
| `apache-kafka` | Apache Kafka | Versions du broker et compatibilité des clients | [kafka.apache.org](https://kafka.apache.org) |
| `opensearch` | OpenSearch | Évolutions de la recherche textuelle et vectorielle | [opensearch.org](https://opensearch.org/blog) |
| `duckdb` | DuckDB | Analyse locale de fichiers Parquet et nouveautés SQL | [duckdb.org](https://duckdb.org/news) |

### Qualité et architecture

Profil proposé `developpeur` · 11 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `maven` | Maven | Résolution des dépendances et versions de l’outil de build | [maven.apache.org](https://maven.apache.org) |
| `gradle` | Gradle | Compatibilité JVM et évolution du moteur de build | [gradle.org](https://gradle.org/releases) |
| `junit` | JUnit | Versions de la plateforme et migrations des suites de tests | [junit.org](https://junit.org) |
| `testcontainers` | Testcontainers | Modules de test et compatibilité des moteurs de conteneurs | [github.com](https://github.com/testcontainers/testcontainers-java/releases) |
| `spotbugs` | SpotBugs | Détecteurs ajoutés et prise en charge du bytecode Java | [github.com](https://github.com/spotbugs/spotbugs/releases) |
| `pit` | PIT | Mutation testing et compatibilité des plugins Java | [pitest.org](https://pitest.org) |
| `archunit` | ArchUnit | Règles d’architecture testables et intégration JUnit | [archunit.org](https://archunit.org) |
| `sonarqube` | SonarQube | Analyseurs et évolution des quality gates | [sonarsource.com](https://sonarsource.com/products/sonarqube) |
| `architecture-arc42` | Architecture arc42 | Modèles et exemples de dossiers d’architecture | [arc42.org](https://arc42.org) |
| `diagrammes-mermaid` | Diagrammes Mermaid | Types de diagrammes et changements de syntaxe | [github.com](https://github.com/mermaid-js/mermaid/releases) |
| `openapi` | OpenAPI | Versions de la spécification des contrats REST | [spec.openapis.org](https://spec.openapis.org/oas) |

### Infrastructure et auto-hébergement

Profil proposé `developpeur` · 10 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `github-actions` | GitHub Actions | Exécuteurs, images et dépréciations de workflows | [github.blog](https://github.blog/changelog) |
| `gitlab-ci-cd` | GitLab CI/CD | Pipelines, runners et changements de versions | [about.gitlab.com](https://about.gitlab.com/releases) |
| `docker-compose` | Docker Compose | Évolutions des fichiers Compose et de la CLI | [github.com](https://github.com/docker/compose/releases) |
| `kubernetes` | Kubernetes | Versions du cluster et retraits d’API | [kubernetes.io](https://kubernetes.io/blog) |
| `wsl` | WSL | Compatibilité Linux sous Windows et versions du noyau livré | [github.com](https://github.com/microsoft/WSL/releases) |
| `synology-dsm` | Synology DSM | Mises à jour applicables au modèle de NAS suivi | [synology.com](https://synology.com/fr-fr/releaseNote/DSM) |
| `freshrss` | FreshRSS | Agrégation de flux, extensions et versions | [github.com](https://github.com/FreshRSS/FreshRSS/releases) |
| `changedetection-io` | changedetection.io | Surveillance de pages et évolution des notifications | [github.com](https://github.com/dgtlmoon/changedetection.io/releases) |
| `n8n` | n8n | Nœuds disponibles et changements de workflows | [github.com](https://github.com/n8n-io/n8n/releases) |
| `opentelemetry` | OpenTelemetry | Évolutions des traces, métriques et conventions | [opentelemetry.io](https://opentelemetry.io/blog) |

### IA et outils de développement

Profil proposé `developpeur` · 9 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `ollama` | Ollama | Modèles exécutables localement et versions du serveur | [github.com](https://github.com/ollama/ollama/releases) |
| `llama-cpp` | llama.cpp | Compatibilité matérielle et formats d’inférence locale | [github.com](https://github.com/ggml-org/llama.cpp/releases) |
| `model-context-protocol` | Model Context Protocol | Versions du protocole et évolution des échanges outil-client | [modelcontextprotocol.io](https://modelcontextprotocol.io) |
| `claude-code` | Claude Code | Commandes, intégrations et évolutions de l’agent de développement | [github.com](https://github.com/anthropics/claude-code/releases) |
| `github-copilot` | GitHub Copilot | Fonctions de l’assistant et intégrations IDE | [github.blog](https://github.blog/changelog) |
| `intellij-idea` | IntelliJ IDEA | Versions de l’IDE et prise en charge des JDK | [blog.jetbrains.com](https://blog.jetbrains.com/idea) |
| `visual-studio-code` | Visual Studio Code | Éditeur, extensions et nouveautés par version | [code.visualstudio.com](https://code.visualstudio.com/updates) |
| `recherche-semantique` | Recherche sémantique | Travaux sur embeddings, pertinence et évaluation | [arxiv.org](https://arxiv.org/list/cs.IR/recent) |
| `generation-augmentee-par-recherche` | Génération augmentée par recherche | Publications sur le RAG, la citation et la fidélité aux sources | [arxiv.org](https://arxiv.org/list/cs.CL/recent) |

### Cybersécurité défensive

Profil proposé `developpeur` · 8 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `alertes-cert-fr` | Alertes CERT-FR | Alertes urgentes publiées par le CERT national | [cert.cyber.gouv.fr](https://cert.cyber.gouv.fr) |
| `avis-cert-fr` | Avis CERT-FR | Correctifs éditeur applicables aux produits de l’inventaire | [cert.cyber.gouv.fr](https://cert.cyber.gouv.fr) |
| `vulnerabilites-exploitees` | Vulnérabilités exploitées | Entrées ajoutées au catalogue KEV de la CISA | [cisa.gov](https://cisa.gov/known-exploited-vulnerabilities-catalog) |
| `dependances-vulnerables` | Dépendances vulnérables | Avis OSV rapprochés du paquet et de la version installée | [osv.dev](https://osv.dev) |
| `nomenclatures-logicielles` | Nomenclatures logicielles | Versions du standard CycloneDX pour les SBOM | [cyclonedx.org](https://cyclonedx.org) |
| `detection-de-secrets` | Détection de secrets | Évolution des règles et des versions de Gitleaks | [github.com](https://github.com/gitleaks/gitleaks/releases) |
| `securite-des-dependances-java` | Sécurité des dépendances Java | Versions et changements de sources de Dependency-Check | [github.com](https://github.com/dependency-check/DependencyCheck/releases) |
| `authentification-sans-mot-de-passe` | Authentification sans mot de passe | Évolution du standard WebAuthn | [w3.org](https://w3.org/TR/webauthn-3) |

### RH et collectivités françaises

Profil proposé `expert-metier` · 10 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `teletravail-public` | Télétravail public | Textes et fiches pratiques sur le télétravail des agents | [fonction-publique.gouv.fr](https://fonction-publique.gouv.fr) |
| `forfait-mobilites-durables` | Forfait mobilités durables | Publications sur les bénéficiaires, campagnes et justificatifs | [fonction-publique.gouv.fr](https://fonction-publique.gouv.fr) |
| `paie-et-dsn` | Paie et DSN | Nouvelles consignes déclaratives et versions du cahier technique | [net-entreprises.fr](https://net-entreprises.fr) |
| `retraites-territoriales` | Retraites territoriales | Actualités employeurs et consignes CNRACL | [cnracl.retraites.fr](https://cnracl.retraites.fr) |
| `formation-territoriale` | Formation territoriale | Ouvertures de formations et événements par délégation | [cnfpt.fr](https://cnfpt.fr) |
| `concours-territoriaux` | Concours territoriaux | Calendriers, inscriptions et changements de session | [concours-territorial.fr](https://concours-territorial.fr) |
| `handicap-dans-l-emploi-public` | Handicap dans l’emploi public | Aides et campagnes destinées aux employeurs publics | [fiphfp.fr](https://fiphfp.fr) |
| `protection-des-donnees-rh` | Protection des données RH | Guides CNIL sur les traitements de données des salariés et agents | [cnil.fr](https://cnil.fr) |
| `dialogue-social-public` | Dialogue social public | Actualités des instances et accords collectifs | [fonction-publique.gouv.fr](https://fonction-publique.gouv.fr) |
| `donnees-publiques-locales` | Données publiques locales | Nouveaux jeux de données publiés par une collectivité | [data.gouv.fr](https://data.gouv.fr) |

### Cinéma et séries

Profil proposé `culture` · 13 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `sorties-en-salle-en-france` | Sorties en salle en France | Premières sorties françaises en salles, par semaine | [developer.themoviedb.org](https://developer.themoviedb.org/reference/discover-movie) |
| `festivals-de-cinema` | Festivals de cinéma | Sélections, calendriers et palmarès des festivals français | [cnc.fr](https://cnc.fr) |
| `cinema-francais` | Cinéma français | Nouvelles œuvres avec la France parmi les pays de production | [developer.themoviedb.org](https://developer.themoviedb.org/reference/discover-movie) |
| `series` | Séries | Premières diffusions des nouvelles séries | [developer.themoviedb.org](https://developer.themoviedb.org/reference/discover-tv) |
| `films-de-science-fiction` | Films de science-fiction | Sorties cinéma classées dans le genre science-fiction | [developer.themoviedb.org](https://developer.themoviedb.org/reference/discover-movie) |
| `films-fantastiques` | Films fantastiques | Sorties du genre fantastique par territoire | [developer.themoviedb.org](https://developer.themoviedb.org/reference/discover-movie) |
| `cinema-d-animation` | Cinéma d’animation | Longs métrages d’animation annoncés en salles | [developer.themoviedb.org](https://developer.themoviedb.org/reference/discover-movie) |
| `documentaires` | Documentaires | Nouvelles sorties de documentaires au cinéma | [developer.themoviedb.org](https://developer.themoviedb.org/reference/discover-movie) |
| `cinema-d-horreur` | Cinéma d’horreur | Sorties en salles par genre et par date locale | [developer.themoviedb.org](https://developer.themoviedb.org/reference/discover-movie) |
| `patrimoine-restaure` | Patrimoine restauré | Restaurations, rétrospectives et ressorties annoncées | [cinematheque.fr](https://cinematheque.fr) |
| `festival-de-cannes` | Festival de Cannes | Sélection officielle et palmarès cannois | [festival-cannes.com](https://festival-cannes.com) |
| `festival-d-annecy` | Festival d’Annecy | Sélections et prix du cinéma d’animation | [annecyfestival.com](https://annecyfestival.com) |
| `editions-blu-ray-et-uhd` | Éditions Blu-ray et UHD | Annonces d’édition physique avec format, éditeur et date | [carlottafilms.com](https://carlottafilms.com) |

### Musique et spectacle

Profil proposé `culture` · 11 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `nouveaux-albums` | Nouveaux albums | Premières parutions d’albums par date et territoire | [musicbrainz.org](https://musicbrainz.org/doc/MusicBrainz_API) |
| `concerts-et-tournees` | Concerts et tournées | Dates annoncées par les salles et organisateurs référencés | [openagenda.com](https://openagenda.com) |
| `rock` | Rock | Sorties et actualités des artistes rock | [rollingstone.fr](https://rollingstone.fr) |
| `jazz` | Jazz | Parutions, concerts et sélections éditoriales jazz | [radiofrance.fr](https://radiofrance.fr/francemusique) |
| `musique-classique` | Musique classique | Créations, concerts et nouvelles interprétations | [radiofrance.fr](https://radiofrance.fr/francemusique) |
| `musiques-electroniques` | Musiques électroniques | Programmation de festivals et annonces de concerts électroniques | [openagenda.com](https://openagenda.com) |
| `rap-francophone` | Rap francophone | Sorties et entretiens d’artistes rap francophones | [radiofrance.fr](https://radiofrance.fr/mouv) |
| `bandes-originales` | Bandes originales | Parutions de bandes originales de films et de séries | [musicbrainz.org](https://musicbrainz.org/doc/MusicBrainz_API) |
| `reeditions-vinyle` | Rééditions vinyle | Nouvelles éditions au format vinyle d’enregistrements déjà parus | [musicbrainz.org](https://musicbrainz.org/doc/MusicBrainz_API) |
| `festivals-musicaux` | Festivals musicaux | Dates et annonces de programmation par territoire | [openagenda.com](https://openagenda.com) |
| `opera` | Opéra | Nouvelles productions et dates de représentation | [operadeparis.fr](https://operadeparis.fr) |

### Livres, jeux et création

Profil proposé `culture` · 8 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `rentree-litteraire` | Rentrée littéraire | Annonces de romans et sélections de rentrée | [centrenationaldulivre.fr](https://centrenationaldulivre.fr) |
| `prix-litteraires` | Prix littéraires | Sélections successives et lauréats annoncés | [academiegoncourt.com](https://academiegoncourt.com) |
| `bande-dessinee` | Bande dessinée | Expositions, rencontres et nouvelles publications autour de la BD | [citebd.org](https://citebd.org) |
| `litteratures-de-l-imaginaire` | Littératures de l’imaginaire | Sélections, rencontres et prix en science-fiction et fantasy | [utopiales.org](https://utopiales.org) |
| `jeux-independants` | Jeux indépendants | Annonces de jeux retenus en sélection de festival | [igf.com](https://igf.com) |
| `godot` | Godot | Versions du moteur et outils pour créateurs de jeux | [godotengine.org](https://godotengine.org/blog) |
| `blender` | Blender | Versions de production et nouveaux outils de création 3D | [blender.org](https://blender.org) |
| `patrimoine-numerise` | Patrimoine numérisé | Nouveaux corpus et sélections de documents numérisés | [gallica.bnf.fr](https://gallica.bnf.fr) |

### Opportunités artistiques

Profil proposé `artiste` · 4 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `aides-au-court-metrage` | Aides au court métrage | Ouvertures de dispositifs et échéances de dépôt | [cnc.fr](https://cnc.fr) |
| `residences-d-ecriture` | Résidences d’écriture | Appels à candidatures et dates limites | [centrenationaldulivre.fr](https://centrenationaldulivre.fr) |
| `aides-a-la-musique` | Aides à la musique | Dispositifs de soutien aux projets musicaux professionnels | [cnm.fr](https://cnm.fr) |
| `commandes-artistiques` | Commandes artistiques | Appels publics dans le champ des arts visuels | [cnap.fr](https://cnap.fr) |

### Sciences et environnement

Profil proposé `culture` · 8 sujets

| Identifiant | Vignette | Ce qui déclenche un élément de veille | Source candidate |
| --- | --- | --- | --- |
| `missions-spatiales-europeennes` | Missions spatiales européennes | Lancements, étapes de mission et premiers résultats | [esa.int](https://esa.int) |
| `exploration-de-mars` | Exploration de Mars | Nouvelles des missions et observations de la planète | [science.nasa.gov](https://science.nasa.gov/planetary-science/programs/mars-exploration) |
| `astronomie-observationnelle` | Astronomie observationnelle | Découvertes issues des instruments de l’ESO | [eso.org](https://eso.org/public/france/news) |
| `oceans-et-littoraux` | Océans et littoraux | Résultats des campagnes océanographiques | [ifremer.fr](https://ifremer.fr) |
| `climat-en-france` | Climat en France | Bilans mensuels et indicateurs climatiques | [meteofrance.fr](https://meteofrance.fr) |
| `biodiversite-francaise` | Biodiversité française | Publications et inventaires sur les espèces et habitats | [ofb.gouv.fr](https://ofb.gouv.fr) |
| `transition-energetique` | Transition énergétique | Études, indicateurs et retours d’expérience territoriaux | [ademe.fr](https://ademe.fr) |
| `culture-scientifique-locale` | Culture scientifique locale | Conférences, ateliers et événements scientifiques par territoire | [openagenda.com](https://openagenda.com) |

## Six modèles de suivi personnalisé

| Vignette | Paramètre enregistré | Événement attendu |
| --- | --- | --- |
| Mon artiste | Identifiant MusicBrainz de l’artiste | Première sortie d’un album crédité à cet artiste |
| Ma série | Identifiant TMDB de la série | Annonce ou changement de date de première diffusion d’une saison |
| Mes concerts à proximité | Agendas sélectionnés, commune et rayon | Nouveau concert dans le périmètre ou changement de date |
| Mon paquet logiciel | Écosystème, nom et version de l’inventaire | Publication ou mise à jour d’un avis OSV applicable |
| Mon festival | Identifiant du festival et page de programmation | Ouverture des inscriptions, sélection ou palmarès |
| Ma collectivité | Identifiant du producteur sur data.gouv.fr | Publication d’un jeu de données ou mise à jour d’une ressource |

## Passer d’une idée à une vignette active

Les liens des tableaux désignent des points de départ éditoriaux ou techniques. Certains sont des pages web, d’autres des documentations d’API. Les flux, les identifiants de produits, les conditions de réutilisation et la couverture de chaque sujet restent à qualifier avant activation.

| Famille | Règle de sélection à tester | Exemple à écarter |
| --- | --- | --- |
| Versions et support | Croiser produit, distribution et branche avec le radar endoflife.date | Fin de support d’une distribution Java attribuée à toutes les JVM |
| Actualités logicielles | Préférer le flux des versions ou le blog du projet. Pour un journal partagé, filtrer par rubrique produit | Une annonce Copilot classée GitHub Actions parce qu’elle mentionne GitHub |
| RH | Croiser thème, employeur public concerné et date de publication. Conserver la date d’effet si elle figure dans le texte | Une consigne réservée au secteur privé dans la veille territoriale |
| Cinéma | Croiser territoire, type de sortie et date. Le pays de production sert au sujet « Cinéma français » | Une sortie numérique comptée comme sortie en salle |
| Musique | Grouper les éditions d’un même album pour « Nouveaux albums ». Conserver chaque édition pertinente pour « Rééditions vinyle » | Une repressée importée déclenchant une alerte de nouvel album |
| Agendas | Mémoriser l’identifiant de l’événement, son lieu, sa date et son statut | Un simple changement de description annoncé comme un nouveau concert |

Le profil ne suffit pas à filtrer une source partagée. Pour chaque vignette, associer la source approuvée à une règle de sélection testée sur quelques publications pertinentes et hors sujet. Plusieurs vignettes peuvent partager le même élément et le même connecteur. Dans « Ma veille », conserver un seul élément et indiquer les sujets correspondants.

**Références consultées pour cadrer les sources** — [Radar des cycles de support](https://endoflife.date/), [publications CERT-FR](https://cert.cyber.gouv.fr/), [CNFPT](https://www.cnfpt.fr/), [CNC](https://www.cnc.fr/), [découverte de films TMDB](https://developer.themoviedb.org/reference/discover-movie), [API MusicBrainz](https://musicbrainz.org/doc/MusicBrainz_API), [agendas événementiels OpenAgenda](https://openagenda.com/).
