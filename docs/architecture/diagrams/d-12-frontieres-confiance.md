# D-12 — Frontières de confiance

Vue de sécurité d'Argos : zones de confiance, flux qui les franchissent et contrôle appliqué à chaque franchissement. Elle complète arc42 [§8.1](../arc42/08-concepts-transverses.md#81-identité-et-accès) (D-14, contrôle d'une requête authentifiée) et [§8.3](../arc42/08-concepts-transverses.md#83-sécurité) ; le déploiement correspondant est D-11 ([`d-11-deploiement-cible.md`](d-11-deploiement-cible.md)).

```mermaid
flowchart LR
    subgraph Z0["Zone 0 — Internet et postes : non fiable"]
        U["«Person» Utilisateur\nnavigateur ou client desktop"]
        A["«Software System» Assistant IA\nclient MCP"]
        S["«Software System» Sources publiques\navis, flux, pages, JORF, endoflife.date,\ndata.culture.gouv.fr"]
        F["«Software System» GitLab / GitHub"]
        T["«Software System» TMDB\nAPI v3, disponibilités JustWatch"]
        MB["«Software System» MusicBrainz\nAPI web v2, données CC0"]
        V["«Software System» GitHub Releases\nversions du client desktop"]
    end

    subgraph Z1["Zone 1 — Bord du NAS"]
        RP["«Component» VPN et reverse proxy DSM\nHTTPS"]
    end

    subgraph Z2["Zone 2 — Processus Argos : fiable"]
        API["«Component» api\nREST et /mcp"]
        SEC["«Component» Contrôle d'accès\napi.security : Access, OidcCallerResolver\ncommun.securite : CallerResolver, LimiteurDebit\naudit : JournalRefus"]
        ADP["«adapter» source-ingestion, vuln-intel,\nscm-connector, radar, reg-intel, entites"]
        DOM["«Component» Domaine\nsignal, inventory, impact-engine, workspace,\nalerting, catalog"]
        AIG["«Component» ai-gateway"]
    end

    subgraph Z3["Zone 3 — Base PostgreSQL"]
        APP["«database» Rôle argos_app\nNOSUPERUSER NOBYPASSRLS, politiques RLS"]
        TECH["«database» Rôle argos_technique\ntraitements sans appelant, journaux refus_acces,\nmcp_appel et ia_appel ; RLS hors contexte utilisateur"]
        OWN["«database» Propriétaire de la base argos\nmigrations Flyway seulement"]
        KCB["«database» Base keycloak\ncompte keycloak, fermée aux comptes d'Argos"]
    end

    subgraph Z4["Zone 4 — Services de confiance du porteur"]
        KC["«Software System» Keycloak, royaume argos"]
        OLL["«Container» Ollama local"]
        SMTP["«Component» Relais SMTP DSM"]
    end

    U -->|"B1 HTTPS"| RP
    A -->|"B1 HTTPS, jeton Bearer"| RP
    RP -->|"B2 HTTP local"| API
    RP -->|"B12 HTTP local, X-Forwarded-*"| KC
    API -->|"B3 jeton OIDC validé"| SEC
    SEC -->|"appelant résolu, appartenances"| DOM
    U -.->|"connexion OIDC, PKCE"| KC
    SEC -->|"B4 clés JWKS"| KC
    U -.->|"client desktop : nouvelle version, HTTPS"| V
    DOM -->|"B5 SET LOCAL ROLE argos_app\n+ compte de l'appelant"| APP
    DOM -->|"traitements planifiés\net journaux"| TECH
    API -.->|"B10 migrations au démarrage"| OWN
    KC -->|"B11 compte keycloak"| KCB
    ADP -->|"B6 GET HTTPS, délais et tailles bornés"| S
    ADP -->|"B7 GET HTTPS, jeton de lecture,\naucune redirection suivie"| F
    ADP -->|"B13 GET HTTPS, clé en en-tête,\ndébit borné, aucune redirection"| T
    ADP -->|"B14 GET HTTPS, une requête par seconde,\ncontact dans le User-Agent, cache 30 jours"| MB
    ADP -->|"contenu validé, marqué non fiable"| DOM
    DOM -->|"B8 entrées classées, secrets refusés,\ndonnées personnelles masquées"| AIG
    AIG -->|"HTTP, réseau interne ia"| OLL
    DOM -->|"B9 SMTP STARTTLS"| SMTP
```

## Franchissements et contrôles

| Frontière | Menace principale | Contrôle en place | Preuve |
|---|---|---|---|
| B1 Internet → bord du NAS | écoute, exposition de services internes | VPN par défaut, HTTPS par le reverse proxy de DSM ; Argos et PostgreSQL liés à `127.0.0.1` par défaut | `compose.yaml`, [`synology-et-pc.md`](/docs/deploiement/synology-et-pc.md) |
| B2 bord → Argos | requête anonyme ou forgée | toute ressource exige un jeton, sauf `/api/v1/system/info`, `/q/health/live`, `/q/health/ready`, `/`, `/index.html`, `/theme-initial.js`, `/assets/*` et `/licences-polices.txt` ; refus par défaut | D-14, fiche [`comptes-acces`](../../specifications/comptes-acces.md) |
| B3 jeton → appelant | usurpation, escalade de rôle | signature, émetteur et audience validés par `quarkus-oidc` ; compte et appartenances relus en base par `CallerResolver` ; rôle vérifié par `Access` ; refus journalisés dans `refus_acces` (`JournalRefus`) ; débit borné par `LimiteurDebit` (MCP : 60 appels par minute et par utilisateur) | tests `io.argos.api`, `io.argos.mcp` |
| B4 Argos → Keycloak | faux fournisseur d'identité | URL du royaume fixée par `ARGOS_OIDC_URL` (en HTTP sur le réseau du projet avec le profil `idp-local`) ; Argos refuse de démarrer sans elle | `application.properties` |
| B5 Argos → base, chemin d'un appelant | fuite entre espaces malgré une erreur applicative | chaque transaction d'un appelant bascule sur `argos_app` par `SET LOCAL ROLE` avec le compte en contexte ; les politiques RLS filtrent les tables cloisonnées | tests RLS sous `argos_app` (`chain/CorrelationTest#rlsAppliqueeSurLeCheminApplicatif`) |
| B6 Argos → sources publiques | contenu malveillant, SSRF, épuisement | adresses proposées par un utilisateur contrôlées contre les plages internes à chaque collecte et à chaque redirection, connexion à l'adresse IP contrôlée sans nouvelle résolution du nom ; délais et tailles bornés ; XML sans DOCTYPE ; contenu restitué comme citation non fiable ; les flux des médias spécialisés, fixés par les fiches `catalog/medias` du dépôt (ENT-08, `CollecteEntites`), et les sources éditoriales des sujets, fixées par `catalog/sources-editoriales.json` (déclarées en `https`, SUJ-12), passent par le même contrôle ; les articles d'une source éditoriale ne sont lisibles sous RLS que des comptes qui suivent son sujet (`argos_sujets_suivis()`) | arc42 §8.3, fiche [`veille-rss-web`](../../specifications/veille-rss-web.md) |
| B7 Argos → forges | fuite du jeton, chemin hors du dépôt, quota | requêtes `GET` seulement ; aucune redirection suivie ; segments `.` et `..` retirés des chemins ; dépôt GitHub `owner/repo` validé ; réponse bornée (`argos.inventory.max-document-bytes`) ; jeton absent des messages ; jeton refusé (`AccesRefuse`) et dépôt introuvable (`DepotIntrouvable`) distingués d'un fichier absent ; quota épuisé signalé (`QuotaEpuise`) ; délai borné (`argos.sources.http-timeout`) | `chain/ScmContractTest`, `chain/ScmContratEnregistreTest` (réponses GitHub et GitLab enregistrées), `scm/RepositoryFilesTest#contratGitLabEtGitHub` |
| B13 Argos → TMDB | fuite de la clé, contenu externe hostile, débit, dépendance à un tiers | requêtes `GET` seulement vers l'adresse de base configurée (`argos.entites.tmdb.url`), en https, http admis vers la machine locale seulement, démarrage refusé sinon ([PROPOSITION] ENT-19, changement `mutualiser-clients-sources-externes`) ; clé d'API lue de la configuration d'environnement, transmise dans l'en-tête `Authorization`, jamais dans l'adresse, un message ou le journal ; aucune redirection suivie ; délai, taille de la réponse et débit local bornés ; identifiants numériques seulement ; texte réduit à du texte brut borné ; lien de bande-annonce construit par Argos d'après l'hébergeur (YouTube, Vimeo) et une clé contrôlée, adresse de plateforme gardée si elle est de `www.themoviedb.org` ; aucune image externe ; sans clé, aucun appel | `ClientTmdbTest`, `AdresseTmdbTest`, `AdressesControleesAuDemarrageTest`, `CollecteSortiesTest`, `SchemaEntitesTest` |
| B14 Argos → MusicBrainz | contenu externe hostile, débit supérieur à la limite de la source, contact divulgué, dépendance à un tiers | requêtes `GET` seulement vers l'adresse de base configurée (`argos.entites.musicbrainz.url`), en https, http admis vers la machine locale seulement, démarrage refusé sinon ([PROPOSITION] ENT-19, changement `mutualiser-clients-sources-externes`) ; une file unique pour toute l'instance espace deux requêtes d'au moins une seconde (`argos.entites.musicbrainz.intervalle`) et reprend sur 503 et 429 en suivant `Retry-After` ; le `User-Agent` `Argos/<version> ( contact )` vient de `ARGOS_ENTITES_MUSICBRAINZ_CONTACT`, sans contact aucun appel ne part ; aucune redirection suivie, sauf une fois vers l'identifiant courant d'une entité fusionnée de la même ressource ; délai et taille de la réponse bornés ; identifiants de la forme d'un MBID seulement ; texte réduit à du texte brut borné ; cache de 30 jours par identifiant ; aucune image externe | `ClientMusicBrainzTest`, `ParametresMusicBrainzTest`, `AdressesControleesAuDemarrageTest`, `CacheMusicBrainzTest`, `CollecteMusiqueParutionsTest`, `CollecteMusiqueCreditsEtPassagesTest`, `SourceMusicBrainzTest` |
| B8 domaine → IA | fuite de données, injection de consignes | entrées `CONFIDENTIAL` et `RESTRICTED` refusées, secrets refusés, données personnelles masquées, données séparées des consignes, sortie validée par schéma ; données transmises au seul modèle local (`ARGOS_OLLAMA_URL`, service `ollama` par défaut) ou, quand il est activé, à HEIMDALL (`argos.ia.heimdall.url`, boucle locale par défaut, jeton porteur jamais journalisé, aucune redirection suivie, [ADR-0052](../adr/0052-fournisseur-heimdall-pour-les-resumes.md) Proposé) ; le conteneur `ollama` n'est relié qu'au réseau interne `ia` (`internal: true`), sans passerelle vers l'extérieur, et le modèle se télécharge par le service ponctuel `ollama-telechargement` (EXP-29) | arc42 §8.8, fiche [`passerelle-ia`](../../specifications/passerelle-ia.md) |
| B9 Argos → messagerie | interception | relais SMTP du Synology, STARTTLS paramétrable (`ARGOS_SMTP_STARTTLS`) | fiche [`alertes-digests`](../../specifications/alertes-digests.md) |
| B10 Argos → schéma | modification du schéma par une requête injectée | le rôle de connexion n'est ni propriétaire ni superutilisateur : aucun droit de DDL ; migrations sous le propriétaire, avec ses propres identifiants | `RolesBaseTest` (EXP-05-S4, S5) |
| B12 bord → Keycloak | adresse ou schéma du poste usurpés par un en-tête `X-Forwarded-*` forgé | Keycloak lit `X-Forwarded-*` (`KC_PROXY_HEADERS: xforwarded`) et les tient pour vrais parce que seul le reverse proxy le joint : port lié à `127.0.0.1` (`ARGOS_KEYCLOAK_BIND`) ; la règle du proxy écrase `X-Forwarded-For` par l'adresse du client | `compose.yaml`, [`synology-et-pc.md`](/docs/deploiement/synology-et-pc.md#https-derrière-le-reverse-proxy) |
| B11 Argos ↔ Keycloak dans PostgreSQL | lecture de la base de l'autre application (clés de signature du royaume, comptes) | `CONNECT` retiré à `PUBLIC` sur les bases `argos` et `keycloak` : le compte de Keycloak, propriétaire de sa seule base, et les deux comptes d'Argos (propriétaire de sa base et rôle de connexion) n'accèdent, de ces deux bases, qu'à celle de leur application ; aucun superutilisateur applicatif | `RolesBaseTest` (EXP-05-S1, S2), [ADR-0035](../adr/0035-comptes-et-isolation-des-bases.md) |

Le rôle de connexion à la base (`ARGOS_DB_USER`) exécute, par `argos_technique`, les traitements planifiés sans appelant et l'écriture des journaux `refus_acces`, `mcp_appel` et `ia_appel`, sur lesquels `argos_app` n'a aucun droit ; les migrations s'exécutent sous le propriétaire de la base (ADR-0035, Accepté). Revenue à ce rôle par `RESET ROLE`, une transaction d'appelant garde son contexte et ne lit aucune ligne cloisonnée. La compromission du processus Argos donne accès à ce rôle, hors contexte utilisateur à toutes les lignes : la RLS protège contre une erreur de périmètre dans le code, pas contre un attaquant qui contrôle le processus ; ce rôle ne donne ni le schéma, ni la base de Keycloak, ni les fichiers du serveur. Le conteneur `argos` reçoit toutefois aussi `ARGOS_DB_OWNER` et son mot de passe, pour les migrations au démarrage : un processus compromis dispose donc aussi du schéma de la base `argos`, mais pas de la base `keycloak`.

Risques résiduels connus : Keycloak accepte les en-têtes `X-Forwarded-*` de toute source qui le joint ; un conteneur du réseau du projet (`argos`, `postgres`, `ollama`), compromis, peut joindre `keycloak:8080` directement et lui annoncer une fausse adresse de poste ; l'option `proxy-trusted-addresses` de Keycloak n'est pas activée, la documentation de Keycloak la qualifiant de protection faible, et la protection repose sur Keycloak lié à `127.0.0.1` et sur un proxy qui écrase `X-Forwarded-For` [DÉCISION — porteur du projet, 2026-12-05] ; aucun filtrage de sortie au niveau du réseau en complément du contrôle des adresses de la veille web (arc42 §8.3) ; jetons de forge et mots de passe de la base lus dans l'environnement du conteneur, sans coffre-fort (arc42 §8.13).
