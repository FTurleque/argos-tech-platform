# ARGOS — Technology & Project Intelligence Platform

> **Observer. Corréler. Comprendre. Anticiper.**

ARGOS est une plateforme de **Technology Intelligence** et **Project Intelligence** destinée à centraliser la veille technologique, les changements de documentation, les releases, les vulnérabilités, les signaux GitHub/GitLab, la veille réglementaire et les indicateurs factuels d’avancement des projets.

Le nom **ARGOS** assume une double référence : **Argos Panoptès**, gardien aux multiples yeux de la mythologie grecque, et **Argo City** dans l’univers de Supergirl. L’ambition est la même : surveiller de nombreuses sources, relier les signaux utiles et donner une vision claire de l’écosystème technologique et des projets.

## Statut

**Phase : POC fonctionnel, porté à titre personnel et ouvert à tous les publics ([GEN-0062](docs/architecture/adr/GEN-0062-produit-ouvert-licence-et-titularite.md)).**

Le dépôt contient l'application et sa documentation :

- un serveur Quarkus (monolithe modulaire, API REST et serveur MCP en lecture seule), une IHM Vue.js 3 servie par le serveur et un client desktop Electron qui l'emballe ;
- les capacités décrites par les spécifications principales OpenSpec (`openspec/specs/`), dont le [registre des spécifications](docs/specifications/README.md) tient la liste et l'état : la collecte des avis de sécurité, l'inventaire SBOM, la corrélation, les abonnements, alertes et résumés, la veille RSS et web, la veille réglementaire, le radar des standards, la recherche, les sujets suivables, les entités suivies du cinéma, des séries et de la musique, l'affichage personnalisé et le thème, les comptes et accès, le serveur MCP, l'aide et l'exploitation ; s'y ajoutent les baromètres du marché du travail (changement `barometres-emploi`, actif) ;
- des services externes facultatifs, appelés seulement quand leur accès est réglé : TMDB pour le cinéma et les séries (jeton de lecture), MusicBrainz pour la musique (contact de l'exploitant), France Travail pour les baromètres du marché du travail (accès sur demande, identifiant et secret) ; réglages dans le [guide de déploiement](docs/user/deploiement/synology-et-pc.md) ;
- un déploiement Docker Compose pour le PC et le serveur Synology du porteur ([GEN-0026](docs/architecture/adr/GEN-0026-hebergement-synology.md)), avec Keycloak auto-hébergé ([SEC-0057](docs/architecture/adr/SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)) et un modèle d'IA local facultatif ([BE-0029](docs/architecture/adr/BE-0029-passerelle-ia-ollama-local.md)).

## Stack retenue

- **Java 17 minimum** et **Quarkus** pour le serveur et les API ;
- **Vue.js 3** pour l’IHM ;
- **PostgreSQL** comme stockage principal, schéma versionné par Flyway ([DATA-0054](docs/architecture/adr/DATA-0054-postgresql-stockage-recherche-et-migrations.md)) ;
- **Keycloak** comme fournisseur d'identité OIDC ;
- **Electron** pour le client desktop, qui réutilise l’IHM Vue.js 3 ;
- **Ollama** comme modèle d'IA local, derrière la passerelle IA, facultatif ;
- **HEIMDALL**, passerelle IA locale facultative pour les trois résumés, désactivée par défaut [PROPOSITION — [BE-0052](docs/architecture/adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md), Proposé] ;
- **Docker Compose** sur le PC et sur le serveur Synology du porteur.

Voir [GEN-0019](docs/architecture/adr/GEN-0019-stack-java17-quarkus-vue3-postgresql.md) et [ARCH-0061](docs/architecture/adr/ARCH-0061-client-desktop-electron.md).

> Quarkus 3.40 est la dernière LTS compatible Java 17 (support jusqu’au 30/09/2027). Quarkus 4 exigera Java 21.

## Arborescence applicative

| Dossier | Contenu |
|---|---|
| [`argos-server/`](argos-server/README.md) | Monolithe modulaire Quarkus (Java 17) : un paquet par module d’arc42 §5, frontières vérifiées par ArchUnit, Flyway, OpenAPI, santé |
| [`argos-ui/`](argos-ui/) | IHM Vue.js 3 + Vite + TypeScript, partagée par le portail web et le desktop |
| [`argos-desktop/`](argos-desktop/) | Client desktop Electron : emballe `argos-ui`, notifications système, icône de zone de notification |
| [`e2e/`](e2e/README.md) | Tests de bout en bout (Playwright) du portail web, du client desktop et du serveur MCP, et campagne de performance |
| [`compose.yaml`](compose.yaml) | PostgreSQL 18 et Argos ; Keycloak avec le profil `idp-local`, Ollama avec le profil `ia` ; outil `age` de chiffrement des sauvegardes (profil `outils`) ; sur le PC comme sur le Synology |
| [`Dockerfile`](Dockerfile) | image unique IHM + API (x86-64) |
| [`deploiement/`](deploiement/) | image Keycloak optimisée et royaume livré (`deploiement/keycloak/`), création des comptes et des bases PostgreSQL et garde de version des données (`deploiement/postgres/`), image de l'outil `age` de chiffrement des sauvegardes (`deploiement/age/`) |
| [`scripts/`](scripts/) | sauvegarde et restauration des bases, contrôles exécutés par l'intégration continue |
| [`docs/`](docs/README.md) | guides de l’utilisateur (`docs/user/`) et du développeur (`docs/developer/`), architecture (`docs/architecture/`), fiches fonctionnelles (`docs/specifications/`), histoire du projet (`docs/project/`) |
| [`openspec/`](openspec/config.yaml) | spécifications principales et changements OpenSpec |

## Démarrage local

Prérequis : JDK 17 ou plus, Maven, Node.js 22.18 ou plus (`^22.18.0 || >=23.6.0`), Docker démarré. Docker sert à la base de données de développement (service `postgres` de `compose.yaml`, étape 1), au Keycloak de développement que `mvn quarkus:dev` démarre lui-même (Dev Services) et aux tests du serveur (base et Keycloak jetables).

```bash
# 1. Base de données : .env copié de .env.example, avec les quatre mots de passe de base
docker compose up -d postgres

# 2. Serveur (http://localhost:8080, OpenAPI sur /q/openapi, santé sur /q/health/ready)
#    Mots de passe du rôle de connexion et du propriétaire (migrations), ceux du .env, lus dans l'environnement :
#    export ARGOS_DB_PASSWORD=… ARGOS_DB_OWNER_PASSWORD=…   (PowerShell : $env:ARGOS_DB_PASSWORD = '…')
#    quarkus:dev démarre aussi Keycloak sur http://localhost:8180 avec le royaume de test.
cd argos-server
mvn quarkus:dev          # tests : mvn clean verify (Docker requis : base et Keycloak jetables)

# 3a. Portail web (http://localhost:5173)
cd argos-ui
npm install
npm run dev

# 3b. ou client desktop Electron
npm --prefix argos-ui install
cd argos-desktop
npm install
npm run start            # construit l'IHM puis ouvre le desktop
npm run dev              # variante : recharge à chaud, avec « npm run dev » lancé dans argos-ui
npm run dist             # installeurs (Windows NSIS, Linux AppImage ; la cible macOS `dmg` est déclarée mais jamais publiée) dans argos-desktop/release/ (publication : ARCH-0061)
```

**Connexion en développement.** Le royaume de test ([`argos-server/src/test/resources/keycloak/argos-realm.json`](argos-server/src/test/resources/keycloak/argos-realm.json)) déclare des comptes dont le mot de passe est égal à l'identifiant : `alice` est l'administratrice plateforme (`alice@argos.test`) ; `bob`, `carla` et les autres n'entrent dans un espace qu'après une invitation. « Se connecter » dans le portail ou le desktop ouvre la page de Keycloak.

L’URL du serveur se règle avec `VITE_ARGOS_API_URL` (voir `argos-ui/.env.example`) ; l'émetteur OIDC est lu dans la réponse publique du serveur. Le client desktop vise par défaut `http://localhost:8080` et `http://localhost:8180/realms/argos` ([Client desktop](docs/user/deploiement/synology-et-pc.md#client-desktop)).

Tests de bout en bout (Playwright : portail web, client desktop, serveur MCP, avec Keycloak et PostgreSQL de test) : `npm --prefix e2e ci` puis `npm --prefix e2e test` ; voir [`e2e/README.md`](e2e/README.md).

Liste des dépendances tierces du serveur, de leurs licences et de leurs avis NOTICE (commande dédiée, hors `mvn verify`) : voir [`argos-server/README.md`](argos-server/README.md#licences-des-dépendances).

### Vérifications locales

L'intégration continue ([workflow](.github/workflows/integration-continue.yml), [arc42 §8.11](docs/architecture/arc42/08-concepts-transverses.md#intégration-continue)) exécute ces commandes à chaque pull request et à chaque push sur `main`, sur JDK 17. Elle ajoute la garde des migrations fusionnées, la construction de l'installeur Linux du desktop (AppImage, sans publication ni signature) et le contrôle des adresses locales figées dans l'IHM quand les manifestes npm du desktop changent, le contrôle des licences du serveur quand `argos-server/pom.xml` ou `scripts/verifier-licences-serveur.mjs` change, et le job « E2E et accessibilité sur l'image construite » : image du `Dockerfile`, campagne de bout en bout contre elle et audit d'accessibilité des mises en page ([`e2e/README.md`](e2e/README.md#sur-limage-construite)). Les mêmes commandes se rejouent sur le poste :

```bash
mvn -B -f argos-server/pom.xml clean verify                 # tests du serveur, seuil de couverture (Docker requis)
node scripts/verifier-couverture-modules.mjs                # seuils de couverture par module (après mvn clean verify)
npm --prefix argos-ui test && npm --prefix argos-ui run typecheck && npm --prefix argos-ui run build
node scripts/verifier-budget-ihm.mjs argos-ui/dist           # budget du paquet initial de l'IHM (après la construction)
npm --prefix argos-desktop run check                        # syntaxe, types (tsc --checkJs, mode strict) et tests
node scripts/verifier-licences-npm.mjs --paquet argos-ui --paquet argos-desktop   # licences npm livrées (après npm ci)
npm --prefix e2e ci && npm --prefix e2e run typecheck       # types des parcours E2E (tsc --strict)
node --test scripts/*.test.mjs "e2e/performance/*.test.mjs"
node --test ".claude/hooks/*.test.mjs"                     # gardes de l'assistant (avec origin/main ou main)
node scripts/verifier-docs.mjs --rendu                      # liens, chemins cités, rendu Mermaid (mmdc), identifiants, statuts et versions recopiés
node scripts/verifier-nommage.mjs                           # aucun identifiant d'une ou deux lettres
openspec validate --all --strict                            # spécifications et changements OpenSpec
node scripts/verifier-configuration.mjs                     # variables : application.properties, compose.yaml, .env.example, guide ; versions d'image citées
node scripts/signaler-fichiers-longs.mjs                    # fichiers Java de plus de 300 lignes, signalés sans faire échouer
sh scripts/essai-garde-version-base.sh                      # garde de version des données PostgreSQL (Docker requis)
sh scripts/essai-sauvegarde-restauration.sh                 # sauvegarde chiffrée, rotation et restauration sur une pile PostgreSQL jetable (Docker requis)
node scripts/verifier-royaume.mjs                           # réglages de sécurité du royaume Keycloak livré
npm --prefix argos-ui audit --omit=dev --audit-level=moderate        # dépendances livrées
npm --prefix argos-desktop audit --omit=dev --audit-level=moderate   # dépendances livrées
npm --prefix argos-ui audit --audit-level=high              # arbre complet ; de même pour argos-desktop et e2e
```

`node scripts/verifier-docs.mjs --rendu` contrôle aussi les README des sous-projets et rend chaque diagramme avec Mermaid CLI (`npm install -g @mermaid-js/mermaid-cli@12.2.0`, version de l'intégration continue) ; sans mmdc, il échoue.

`openspec validate --all --strict` traite un avertissement comme un échec, dont une exigence de plus de 500 caractères ; la commande vient d'OpenSpec CLI (`npm install -g @fission-ai/openspec@2.2.0`, version de l'intégration continue, Node.js 22.20 ou plus).

Fins de ligne : `.gitattributes` impose LF aux scripts `*.sh` et aux fichiers `*.json` sur tous les postes, y compris sous `core.autocrlf=true` (Windows) ; l'instantané du contrat `argos-ui/src/api/openapi.json` est ainsi comparé tel quel au contrat servi par `ContratClientIhmTest`. Une copie de travail extraite avant cette règle se rafraîchit par `git rm --cached -r -q . && git reset --hard` (après avoir validé ou mis de côté ses modifications).

Le build du serveur se lance toujours avec `clean` : un build incrémental peut réutiliser des classes compilées par un autre JDK ou ne lancer aucun test. L'IDE doit compiler hors de `target/` (dossier de sortie propre à l'IDE), pour que ses classes ne se mêlent pas à celles de Maven. L'intégration continue impose un JDK 17 (profil `integration-continue`, `mvn -P integration-continue clean verify` pour reproduire la contrainte) ; en local, Java 17 ou plus est accepté. Le rapport de couverture JaCoCo est écrit dans `argos-server/target/site/jacoco/index.html`.

`node scripts/verifier-nommage.mjs` applique la règle de nommage d'[arc42 §8.16](docs/architecture/arc42/08-concepts-transverses.md#816-conventions-de-code) : aucun type, méthode, fonction, import, variable, champ ou paramètre d'une ou deux lettres, hors `id`, paramètres de type générique et contrats externes inscrits dans sa liste blanche ; `node --test scripts/*.test.mjs` l'exécute aussi sur tout le dépôt. Le contrôle est en Node pur : il ne fait pas partie de `mvn verify`, l'image Maven du build Docker n'ayant pas Node.

### Argos complet sous Docker (PC ou Synology)

Argos exige un fournisseur d'identité : sur une machine sans Keycloak, le profil `idp-local` en fournit un.

```bash
cp .env.example .env
# .env : les quatre mots de passe de base, puis COMPOSE_PROFILES=idp-local, ARGOS_OIDC_URL,
# ARGOS_OIDC_ISSUER_PUBLIC, ARGOS_ADMIN_EMAIL, ARGOS_ADMIN_MOT_DE_PASSE_INITIAL et ARGOS_KEYCLOAK_ADMIN_MOT_DE_PASSE
docker compose up -d --build   # http://localhost:8080, Keycloak sur http://localhost:8180
```

Valeurs, première connexion, ajout d'utilisateurs, accès depuis un autre poste, client desktop et sauvegardes : [guide de déploiement](docs/user/deploiement/synology-et-pc.md).

### Outillage d'assistant (facultatif)

Le dépôt versionne une configuration pour Claude Code dans [`.claude/`](.claude/README.md) : commandes, skills, agents, règles par dossier, hooks, plugins et permissions. Elle est facultative : la construction ne l'appelle pas et les commandes de cette section suffisent ; l'intégration continue exécute seulement les tests de ses hooks (job `outils`). `.claude/settings.json` déclare deux catalogues de plugins (`archgate`, `ai-toolkit-registry`) et active trois plugins (`archgate`, `code-supervisor`, `openspec`) ; [`.claude/README.md`](.claude/README.md#plugins-catalogues-et-permissions-settingsjson) explique leur rôle, les permissions accordées et l'emplacement des rapports du superviseur.

## Mission

ARGOS doit permettre de :

- agréger des flux RSS/Atom et des sources Web ;
- surveiller releases, dépendances, vulnérabilités et fins de support ;
- maintenir un inventaire projet par SBOM CycloneDX ;
- corréler déterministiquement les signaux avec les projets ;
- fournir un radar des versions et standards internes ;
- surveiller les évolutions réglementaires, publiées après validation par un expert métier ([BE-0030](docs/architecture/adr/BE-0030-veille-reglementaire-expert-metier.md)) ;
- résumer et expliquer par un modèle d'IA local derrière une passerelle, facultatif, sans faire de l’IA la source de vérité ;
- exposer un serveur **MCP en lecture seule** aux IDE ;
- produire tableaux de bord, alertes et synthèses ;
- permettre à chaque utilisateur de compléter le socle de veille de son équipe par une **veille personnelle** sans élargir ses droits d’accès.

## Principes d’architecture

- monolithe modulaire avant microservices ;
- modèle canonique d’événements ;
- PostgreSQL/JSONB/FTS, pgvector seulement si besoin démontré ;
- REST + OpenAPI ;
- déterministe d’abord, IA ensuite ;
- Mermaid comme source de vérité des diagrammes ;
- arc42 pour la documentation ;
- ADR Markdown pour les décisions ;
- gratuit/self-hosted d’abord lorsque pertinent.

## Documentation

Le [sommaire de la documentation](docs/README.md) oriente selon le lecteur. L’architecture ([`docs/architecture/`](docs/architecture/README.md)) combine arc42, C4, Mermaid, ADR, scénarios qualité et registre des risques.

Les exigences fonctionnelles sont spécifiées avec OpenSpec (`openspec/`, schéma `detailed-uml`) ; les fiches par capacité et le suivi de couverture se trouvent dans [`docs/specifications/`](docs/specifications/README.md). Les changements en cours se listent par `openspec list` ; les vérifications qui exigent un environnement réel sont tenues dans la [recette sur le poste installé](docs/project/validation/recette-poste.md).

## Licence

ARGOS est **source-available** sous la **PolyForm Internal Use License 1.0.0**. L’utilisation personnelle et interne à une entreprise est autorisée ; la redistribution ou la revente à des tiers ne l’est pas sous cette licence.

Le texte applicable est celui du fichier [`LICENSE`](LICENSE). La décision et ses conséquences pour une diffusion à des tiers sont dans [GEN-0062](docs/architecture/adr/GEN-0062-produit-ouvert-licence-et-titularite.md).
