# D-12 — Frontières de confiance

Vue de sécurité d'Argos : zones de confiance, flux qui les franchissent et contrôle appliqué à chaque franchissement. Elle complète arc42 [§8.1](../arc42/08-concepts-transverses.md#81-identité-et-accès) (D-14, contrôle d'une requête authentifiée) et [§8.3](../arc42/08-concepts-transverses.md#83-sécurité) ; le déploiement correspondant est D-11 ([`d-11-deploiement-cible.md`](d-11-deploiement-cible.md)).

Les frontières sont numérotées B1 à B15 ; le [tableau](#franchissements-et-contrôles) donne la menace et le contrôle de chacune. Trois vues :

- [D-12.1](#d-121--zones-de-confiance) : les zones et ce qui passe de l'une à l'autre ;
- [D-12.2](#d-122--de-lutilisateur-à-la-base) : le chemin d'une requête, jusqu'aux rôles de la base ;
- [D-12.3](#d-123--appels-sortants) : ce qu'Argos appelle.

## D-12.1 — Zones de confiance

```mermaid
flowchart TB
    Z0["«node» Zone 0 — non fiable<br/>Internet, postes, sources"]
    Z1["«node» Zone 1 — bord du NAS<br/>VPN et reverse proxy"]
    Z2["«node» Zone 2 — fiable<br/>processus Argos"]
    Z3["«database» Zone 3<br/>base PostgreSQL"]
    Z4["«node» Zone 4 — services du porteur<br/>Keycloak, Ollama, SMTP"]

    Z0 -->|B1| Z1
    Z1 -->|B2| Z2
    Z1 -->|B12| Z4
    Z2 -->|"B5, B10"| Z3
    Z4 -->|B11| Z3
    Z2 -->|"B4, B8, B9"| Z4
    Z2 -->|"B6, B7, B13, B14, B15"| Z0
```

B3, le contrôle du jeton, a lieu à l'intérieur de la zone 2 (D-12.2). Une donnée venue de la zone 0 reste non fiable après son entrée en zone 2 : elle est validée, bornée et restituée comme une citation.

## D-12.2 — De l'utilisateur à la base

```mermaid
flowchart TB
    U["«Person»<br/>Utilisateur"]
    A["«Software System»<br/>Assistant IA"]
    RP["«Component»<br/>VPN et reverse proxy"]
    KC["«Software System»<br/>Keycloak"]

    subgraph Z2["Zone 2 — processus Argos"]
        API["«Component» api, mcp"]
        SEC["«Component» Contrôle d'accès"]
        DOM["«Component» Modules métier"]
    end

    subgraph Z3["Zone 3 — PostgreSQL"]
        APP["«database»<br/>rôle argos_app<br/>soumis à la RLS"]
        TECH["«database»<br/>rôle argos_technique<br/>sans utilisateur"]
        OWN["«database»<br/>propriétaire<br/>migrations"]
        KCB["«database»<br/>base keycloak"]
    end

    U -->|B1 HTTPS| RP
    A -->|B1 HTTPS, jeton| RP
    U -.->|connexion OIDC, PKCE| KC
    RP -->|B2 HTTP local| API
    RP -->|B12 HTTP local| KC
    API -->|B3 jeton| SEC
    SEC -->|B4 clés JWKS| KC
    SEC -->|appelant résolu| DOM
    DOM -->|B5 SET LOCAL ROLE| APP
    DOM -->|tâches, journaux| TECH
    API -.->|B10 au démarrage| OWN
    KC -->|B11| KCB
```

| Élément | Code ou rôle |
|---|---|
| Contrôle d'accès | `api.security` (`Access`, `OidcCallerResolver`), `commun.securite` (`CallerResolver`, `LimiteurDebit`), `audit` (`JournalRefus`) |
| `argos_app` | `NOSUPERUSER NOBYPASSRLS` ; chaque transaction d'un appelant, avec son compte en contexte |
| `argos_technique` | traitements sans appelant et journaux `refus_acces`, `mcp_appel` et `ia_appel` ; politiques RLS hors contexte utilisateur |
| propriétaire de la base `argos` | migrations Flyway seulement |
| base `keycloak` | compte `keycloak`, fermée aux comptes d'Argos |

## D-12.3 — Appels sortants

```mermaid
flowchart LR
    subgraph Z2["Zone 2 — processus Argos"]
        ADP["«adapter»<br/>Connecteurs"]
        DOM["«Component»<br/>Modules métier"]
        AIG["«Component»<br/>ai-gateway"]
    end

    subgraph Z0["Zone 0 — non fiable"]
        S["«Software System»<br/>Sources publiques"]
        F["«Software System»<br/>GitLab, GitHub"]
        T["«Software System»<br/>TMDB"]
        MB["«Software System»<br/>MusicBrainz"]
        EMPLOI["«Software System»<br/>France Travail"]
    end

    subgraph Z4["Zone 4 — services du porteur"]
        OLL["«Container»<br/>Ollama local"]
        HEIMDALL["«Software System»<br/>HEIMDALL<br/>PROPOSITION"]
        SMTP["«Component»<br/>Relais SMTP DSM"]
    end

    ADP -->|B6| S
    ADP -->|B7 jeton de lecture| F
    ADP -->|B13 clé en en-tête| T
    ADP -->|B14 contact déclaré| MB
    ADP -->|B15 OAuth2| EMPLOI
    DOM -->|B8 entrées filtrées| AIG
    AIG -->|B8 réseau ia| OLL
    AIG -.->|B8 si activé| HEIMDALL
    DOM -->|B9 STARTTLS| SMTP
```

Un connecteur rend aux modules métier un contenu validé, toujours marqué non fiable. B6, B7, B13, B14 et B15 partent en HTTPS ; un flux ou une page surveillé peut aussi être en HTTP. Les connecteurs sont `ingestion`, `vulnintel`, `scm` et `releaseradar` ; `signal`, `regintel`, `entites` et `emploi` passent par ceux d'`ingestion`. Hors d'Argos, le client desktop lit aussi les versions publiées sur GitHub Releases, en HTTPS.

## Franchissements et contrôles

| Frontière | Menace principale | Contrôle en place | Preuve |
|---|---|---|---|
| B1 Internet → bord du NAS | écoute, exposition de services internes | VPN par défaut, HTTPS par le reverse proxy de DSM ; Argos et PostgreSQL liés à `127.0.0.1` par défaut | `compose.yaml`, [`synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md) |
| B2 bord → Argos | requête anonyme ou forgée | toute ressource exige un jeton, sauf `/api/v1/system/info`, `/q/health/live`, `/q/health/ready`, `/`, `/index.html`, `/theme-initial.js`, `/assets/*` et `/licences-polices.txt` ; refus par défaut | D-14, fiche [`comptes-acces`](../../specifications/comptes-acces.md) |
| B3 jeton → appelant | usurpation, escalade de rôle | signature, émetteur et audience validés par `quarkus-oidc` ; compte et appartenances relus en base par `CallerResolver` ; rôle vérifié par `Access` ; refus journalisés dans `refus_acces` (`JournalRefus`) ; débit borné par `LimiteurDebit` (MCP : 60 appels par minute et par utilisateur) | tests `io.argos.api`, `io.argos.mcp` |
| B4 Argos → Keycloak | faux fournisseur d'identité | URL du royaume fixée par `ARGOS_OIDC_URL` (en HTTP sur le réseau du projet avec le profil `idp-local`) ; Argos refuse de démarrer sans elle | `application.properties` |
| B5 Argos → base, chemin d'un appelant | fuite entre espaces malgré une erreur applicative | chaque transaction d'un appelant bascule sur `argos_app` par `SET LOCAL ROLE` avec le compte en contexte ; les politiques RLS filtrent les tables cloisonnées | tests RLS sous `argos_app` (`chain/CorrelationTest#rlsAppliqueeSurLeCheminApplicatif`) |
| B6 Argos → sources publiques (OSV, NVD, KEV, EPSS, CERT-FR, endoflife.date, JORF, data.culture.gouv.fr, flux et pages surveillés) | contenu malveillant, SSRF, épuisement | adresses proposées par un utilisateur contrôlées contre les plages internes à chaque collecte et à chaque redirection, connexion à l'adresse IP contrôlée sans nouvelle résolution du nom ; délais et tailles bornés ; XML sans DOCTYPE ; contenu restitué comme citation non fiable ; les flux des médias spécialisés, fixés par les fiches `catalog/medias` du dépôt (ENT-08, `CollecteEntites`), et les sources éditoriales des sujets, fixées par `catalog/sources-editoriales.json` (déclarées en `https`, SUJ-12), passent par le même contrôle ; les articles d'une source éditoriale ne sont lisibles sous RLS que des comptes qui suivent son sujet (`argos_sujets_suivis()`) | arc42 §8.3, fiche [`veille-rss-web`](../../specifications/veille-rss-web.md) |
| B7 Argos → forges (GitHub, GitLab) | fuite du jeton, chemin hors du dépôt, quota | requêtes `GET` seulement ; aucune redirection suivie ; segments `.` et `..` retirés des chemins ; dépôt GitHub `owner/repo` validé ; réponse bornée (`argos.inventory.max-document-bytes`) ; jeton absent des messages ; jeton refusé (`AccesRefuse`) et dépôt introuvable (`DepotIntrouvable`) distingués d'un fichier absent ; quota épuisé signalé (`QuotaEpuise`) ; délai borné (`argos.sources.http-timeout`) | `chain/ScmContractTest`, `chain/ScmContratEnregistreTest` (réponses GitHub et GitLab enregistrées), `scm/RepositoryFilesTest#contratGitLabEtGitHub` |
| B13 Argos → TMDB | fuite de la clé, contenu externe hostile, débit, dépendance à un tiers | requêtes `GET` seulement vers l'adresse de base configurée (`argos.entites.tmdb.url`), en https, http admis vers la machine locale seulement, démarrage refusé sinon ([EXISTANT] ENT-19, changement `mutualiser-clients-sources-externes`) ; clé d'API lue de la configuration d'environnement, transmise dans l'en-tête `Authorization`, jamais dans l'adresse, un message ou le journal ; aucune redirection suivie ; délai, taille de la réponse et débit local bornés ; identifiants numériques seulement ; texte réduit à du texte brut borné ; lien de bande-annonce construit par Argos d'après l'hébergeur (YouTube, Vimeo) et une clé contrôlée, adresse de plateforme gardée si elle est de `www.themoviedb.org` ; aucune image externe ; sans clé, aucun appel | `ClientTmdbTest`, `AdresseTmdbTest`, `AdressesControleesAuDemarrageTest`, `CollecteSortiesTest`, `SchemaEntitesTest` |
| B14 Argos → MusicBrainz | contenu externe hostile, débit supérieur à la limite de la source, contact divulgué, dépendance à un tiers | requêtes `GET` seulement vers l'adresse de base configurée (`argos.entites.musicbrainz.url`), en https, http admis vers la machine locale seulement, démarrage refusé sinon ([EXISTANT] ENT-19, changement `mutualiser-clients-sources-externes`) ; une file unique pour toute l'instance espace deux requêtes d'au moins une seconde (`argos.entites.musicbrainz.intervalle`) et reprend sur 503 et 429 en suivant `Retry-After` ; le `User-Agent` `Argos/<version> ( contact )` vient de `ARGOS_ENTITES_MUSICBRAINZ_CONTACT`, sans contact aucun appel ne part ; aucune redirection suivie, sauf une fois vers l'identifiant courant d'une entité fusionnée de la même ressource ; délai et taille de la réponse bornés ; identifiants de la forme d'un MBID seulement ; texte réduit à du texte brut borné ; cache de 30 jours par identifiant ; aucune image externe | `ClientMusicBrainzTest`, `ParametresMusicBrainzTest`, `AdressesControleesAuDemarrageTest`, `CacheMusicBrainzTest`, `CollecteMusiqueCreditsEtPassagesTest`, `SourceMusicBrainzTest` |
| B15 Argos → France Travail | fuite de l'identifiant, du secret ou du jeton, contenu externe hostile, contrat de l'API non relevé (question G-Q68), débit, dépendance à un tiers | `POST` vers le service d'authentification (OAuth2 `client_credentials`), puis requêtes `GET` seulement vers l'API ; les deux adresses (`argos.emploi.francetravail.url-jeton`, `argos.emploi.francetravail.url`) n'ont aucune valeur par défaut et sont en https, http admis vers la machine locale seulement, démarrage refusé sinon ; identifiant et secret lus de l'environnement, transmis dans le corps du formulaire de jeton, jeton dans l'en-tête `Authorization`, jamais dans une adresse, un message ou le journal ; aucune redirection suivie ; délai (`PT10S`), taille de la réponse (1 Mio) et débit local (8 appels par seconde, jeton compris) bornés ; code de métier et territoire contrôlés par motif ; réponse lue comme une donnée non fiable ; sans configuration, aucun appel | `ClientMarcheTravailTest`, `ParametresMarcheTravailTest`, `SanteMarcheTravailTest`, `AdressesControleesAuDemarrageTest`, `CollecteIndicateursTest` |
| B8 domaine → IA | fuite de données, injection de consignes | entrées `CONFIDENTIAL` et `RESTRICTED` refusées, secrets refusés, données personnelles masquées, données séparées des consignes, sortie validée par schéma ; données transmises au seul modèle local, servi par Ollama (`ARGOS_OLLAMA_URL`, service `ollama` par défaut) ou, quand il est activé, à HEIMDALL (`argos.ia.heimdall.url`, boucle locale par défaut, jeton porteur jamais journalisé, aucune redirection suivie, [BE-0052](../adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md) Proposé) ; le conteneur `ollama` n'est relié qu'au réseau interne `ia` (`internal: true`), sans passerelle vers l'extérieur, et le modèle se télécharge par le service ponctuel `ollama-telechargement` (EXP-29) | arc42 §8.8, fiche [`passerelle-ia`](../../specifications/passerelle-ia.md) |
| B9 Argos → messagerie | interception | relais SMTP du Synology, STARTTLS paramétrable (`ARGOS_SMTP_STARTTLS`) | fiche [`alertes-digests`](../../specifications/alertes-digests.md) |
| B10 Argos → schéma | modification du schéma par une requête injectée | le rôle de connexion n'est ni propriétaire ni superutilisateur : aucun droit de DDL ; migrations sous le propriétaire, avec ses propres identifiants | `RolesBaseTest` (EXP-05-S4, S5) |
| B12 bord → Keycloak | adresse ou schéma du poste usurpés par un en-tête `X-Forwarded-*` forgé | Keycloak lit `X-Forwarded-*` (`KC_PROXY_HEADERS: xforwarded`) et les tient pour vrais parce que seul le reverse proxy le joint : port lié à `127.0.0.1` (`ARGOS_KEYCLOAK_BIND`) ; la règle du proxy écrase `X-Forwarded-For` par l'adresse du client | `compose.yaml`, [`synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md#https-derrière-le-reverse-proxy) |
| B11 Argos ↔ Keycloak dans PostgreSQL | lecture de la base de l'autre application (clés de signature du royaume, comptes) | `CONNECT` retiré à `PUBLIC` sur les bases `argos` et `keycloak` : le compte de Keycloak, propriétaire de sa seule base, et les deux comptes d'Argos (propriétaire de sa base et rôle de connexion) n'accèdent, de ces deux bases, qu'à celle de leur application ; aucun superutilisateur applicatif | `RolesBaseTest` (EXP-05-S1, S2), [SEC-0055](../adr/SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md) |

Le rôle de connexion à la base (`ARGOS_DB_USER`) exécute, par `argos_technique`, les traitements planifiés sans appelant et l'écriture des journaux `refus_acces`, `mcp_appel` et `ia_appel`, sur lesquels `argos_app` n'a aucun droit ; les migrations s'exécutent sous le propriétaire de la base (SEC-0055, Accepté). Revenue à ce rôle par `RESET ROLE`, une transaction d'appelant garde son contexte et ne lit aucune ligne cloisonnée. La compromission du processus Argos donne accès à ce rôle, hors contexte utilisateur à toutes les lignes : la RLS protège contre une erreur de périmètre dans le code, pas contre un attaquant qui contrôle le processus ; ce rôle ne donne ni le schéma, ni la base de Keycloak, ni les fichiers du serveur. Le conteneur `argos` reçoit toutefois aussi `ARGOS_DB_OWNER` et son mot de passe, pour les migrations au démarrage : un processus compromis dispose donc aussi du schéma de la base `argos`, mais pas de la base `keycloak`.

Risques résiduels connus : Keycloak accepte les en-têtes `X-Forwarded-*` de toute source qui le joint ; un conteneur du réseau du projet (`argos`, `postgres`, `ollama`), compromis, peut joindre `keycloak:8080` directement et lui annoncer une fausse adresse de poste ; l'option `proxy-trusted-addresses` de Keycloak n'est pas activée, la documentation de Keycloak la qualifiant de protection faible, et la protection repose sur Keycloak lié à `127.0.0.1` et sur un proxy qui écrase `X-Forwarded-For` [DÉCISION — porteur du projet, 2026-12-05] ; aucun filtrage de sortie au niveau du réseau en complément du contrôle des adresses de la veille web (arc42 §8.3) ; jetons de forge et mots de passe de la base lus dans l'environnement du conteneur, sans coffre-fort (arc42 §8.13).
