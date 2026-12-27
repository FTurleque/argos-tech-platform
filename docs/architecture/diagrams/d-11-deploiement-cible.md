# D-11 — Déploiement cible sur le serveur Synology

Vue de déploiement de la cible retenue par [GEN-0026](../adr/GEN-0026-hebergement-synology.md) (Accepté, cible), au niveau des conteneurs réellement décrits par [`compose.yaml`](/compose.yaml) et des réglages de [`application.properties`](/argos-server/src/main/resources/application.properties). Elle détaille D-10 (arc42 [§7.3](../arc42/07-vue-deploiement.md#73-serveur-synology-gen-0026)) ; l'hébergement en ligne d'arc42 §7.4 n'a pas de diagramme tant qu'aucune décision ne le décrit.

Quatre vues, une par question :

- [D-11.1](#d-111--accès-et-conteneurs) : par où entre une requête, et quels conteneurs tournent ;
- [D-11.2](#d-112--flux-sortants) : ce que le serveur appelle à l'extérieur ;
- [D-11.3](#d-113--volumes-sauvegarde-et-restauration) : où vivent les données, et comment elles se sauvegardent ;
- [D-11.4](#d-114--adresses-de-heimdall-vues-du-conteneur) : par quelles adresses le conteneur `argos` joint HEIMDALL.

## D-11.1 — Accès et conteneurs

```mermaid
flowchart TB
    subgraph POSTES["«node» Postes des utilisateurs"]
        NAV["«Person»<br/>Navigateur"]
        DESK["«Application»<br/>Client desktop Electron"]
        ASSIST["«Software System»<br/>Assistant IA, client MCP"]
    end

    subgraph NAS["«node» Synology DS1522+ — DSM"]
        VPN["«Component»<br/>VPN Server DSM"]
        RP["«Component»<br/>Reverse proxy DSM"]
        subgraph CM["«node» Container Manager — projet compose « argos »"]
            ARGOS["«Container» argos<br/>IHM, API et MCP"]
            KCC["«Container» keycloak<br/>profil idp-local"]
            OLL["«Container» ollama<br/>profil ia"]
            PG["«database» postgres<br/>bases argos et keycloak"]
        end
    end

    NAV -->|HTTPS| VPN
    DESK -->|HTTPS, REST| VPN
    ASSIST -->|HTTPS, POST /mcp| VPN
    VPN --> RP
    RP -->|"HTTP local, port 8080"| ARGOS
    RP -->|"HTTP local, port 8180"| KCC
    ARGOS -->|OIDC, clés JWKS| KCC
    ARGOS -->|HTTP, réseau ia| OLL
    ARGOS -->|JDBC| PG
    KCC -->|JDBC| PG
```

L'accès distant passe par le VPN par défaut ; le réseau local joint directement le reverse proxy. Keycloak est ici le conteneur du profil `idp-local` ; une instance existante, désignée par `ARGOS_OIDC_URL`, peut le remplacer.

| Conteneur | Profil | Port publié | Plafond mémoire | Particularités |
|---|---|---|---|---|
| `argos` | toujours | 8080, lié à `127.0.0.1` par défaut | 1 Gio | image unique IHM, API et MCP ; JRE 17 ; utilisateur 1001 ; santé `/q/health/ready` |
| `postgres` | toujours | 5432, lié à `127.0.0.1` | 512 Mio | `postgres:18` ; un compte par usage, aucun superutilisateur applicatif ; `max_connections` 40 |
| `keycloak` | `idp-local` | 8180, lié à `127.0.0.1` | 768 Mio | image optimisée construite localement ; pool de 10 connexions |
| `ollama` | `ia` | aucun | 2560 Mio | port 11434 sur le seul réseau interne `ia`, sans accès à l'extérieur |
| `ollama-telechargement` | `outils` | aucun | 2560 Mio | ponctuel ; même image et même volume qu'`ollama` ; réseau dédié `telechargement` |
| `age` | `outils` | aucun | — | ponctuel ; aucun réseau ; image `argos-age` construite depuis `deploiement/age` |

## D-11.2 — Flux sortants

```mermaid
flowchart LR
    subgraph NAS["«node» Synology DSM"]
        ARGOS["«Container»<br/>argos"]
        DLM["«Container»<br/>ollama-telechargement"]
        SMTP["«Component»<br/>Relais SMTP DSM"]
    end
    DESK["«Application»<br/>Client desktop"]

    EXT["«Software System»<br/>Sources publiques"]
    FORGES["«Software System»<br/>GitLab et GitHub"]
    HEIMDALL["«Software System»<br/>HEIMDALL, facultatif"]
    MODELES["«Software System»<br/>Registre de modèles Ollama"]
    VERSIONS["«Software System»<br/>GitHub Releases"]

    ARGOS -->|HTTPS| EXT
    ARGOS -->|HTTPS GET, jeton de lecture| FORGES
    ARGOS -.->|trois résumés, jeton porteur| HEIMDALL
    ARGOS -->|SMTP, STARTTLS| SMTP
    DLM -->|HTTPS, modèle| MODELES
    DESK -->|HTTPS, nouvelle version| VERSIONS
```

Les sources publiques sont OSV, NVD, KEV, EPSS, CERT-FR, endoflife.date, DILA (JORF), data.culture.gouv.fr, les flux et pages surveillés, et, s'ils sont réglés, TMDB, MusicBrainz et France Travail. Argos n'y fait que des lectures ; seul le jeton de France Travail se demande par `POST`. Le contrôle appliqué à chaque flux est en [D-12](d-12-frontieres-confiance.md).

## D-11.3 — Volumes, sauvegarde et restauration

```mermaid
flowchart TB
    ARGOS["«Container»<br/>argos"] --- VOLSYNC[("«volume» argos-sync<br/>archives OSV")]
    OLL["«Container»<br/>ollama"] --- VOLOL[("«volume» argos-ollama<br/>modèle")]
    PG["«database»<br/>postgres"] --- VOLPG[("«volume» argos-pgdata<br/>bases")]

    PG -->|"1. pg_dump argos et keycloak"| AGE["«Container»<br/>age, sans réseau"]
    AGE -->|"2. chiffre vers la clé publique"| SAUV[("«dossier» sauvegardes/<br/>archives chiffrées")]
    SAUV -->|"3. copie planifiée DSM"| HB["«Software System»<br/>Hyper Backup, hors site"]

    SAUV -.->|"A. archive choisie"| AGE
    CLE["«artifact» Clé privée age<br/>gardée hors du NAS"] -.->|"B. déchiffre"| AGE
    AGE -.->|"C. recharge avant Keycloak"| PG
```

Les traits pleins (1 à 3) sont la sauvegarde, par `scripts/sauvegarder-base.sh`. Les pointillés (A à C) sont la restauration, par `scripts/restaurer-base.sh`. Chaque exécution écrit, par base, une archive `sql.gz.age` et sa somme SHA-256, en 0600 dans un dossier en 0700 ; 14 sont conservées par base.

## D-11.4 — Adresses de HEIMDALL vues du conteneur

```mermaid
flowchart TB
    subgraph HOTE["«node» Hôte Docker"]
        subgraph CMA["«node» Projet compose « argos »"]
            ARGOS["«Container»<br/>argos"]
            OLL["«Container»<br/>ollama"]
        end
        subgraph CMH["«node» Projet compose de HEIMDALL"]
            HSERV["«Software System»<br/>HEIMDALL, service heimdall"]
        end
        HHOTE["«Software System»<br/>HEIMDALL sur l'hôte,<br/>boucle locale"]
    end

    ARGOS -->|HTTP, réseau ia| OLL
    ARGOS -.->|"cible : http://heimdall:8085"| HSERV
    ARGOS -.->|"cible : http://host.docker.internal:8085"| HHOTE
```

Le trait plein est en place : `compose.yaml` relie `argos` et `ollama` par le réseau interne `ia`. Les pointillés sont la cible, une adresse ou l'autre selon l'endroit où tourne HEIMDALL. Le serveur admet déjà ces deux adresses en clair, à condition que l'hôte soit déclaré (IAG-13, [DF-IAG-9](../../specifications/passerelle-ia.md#df-iag-9--à-quelles-conditions-le-serveur-démarre-t-il-avec-heimdall-actif-)) ; en revanche, `compose.yaml` ne rattache `argos` à aucun réseau de HEIMDALL et ne déclare pas l'alias `host.docker.internal`. Ce raccordement dépend de l'installation ; sa recette est la tâche 2.4 de [`recetter-deploiement-nas-et-postes`](/openspec/changes/recetter-deploiement-nas-et-postes/tasks.md).

| Adresse (`ARGOS_IA_HEIMDALL_URL`) | Hôte à déclarer (`ARGOS_IA_HEIMDALL_HOTES_HTTP`) | Où va le jeton | État |
|---|---|---|---|
| `http://127.0.0.1:8085` (défaut) | aucun | le conteneur `argos` lui-même, où HEIMDALL n'écoute pas | en place, sans usage en conteneur |
| `http://heimdall:8085` | `heimdall` | service du réseau partagé, en clair | cible : réseau à rattacher |
| `http://host.docker.internal:8085` | `host.docker.internal` | hôte Docker, en clair | cible : alias à fournir |
| adresse en `https` | aucun | hôte de l'adresse, chiffré | admise par le serveur, non déployée |

## Lecture

| Élément | Fait observé | Source |
|---|---|---|
| Image | image unique x86-64 (DS1522+ et PC) : IHM construite puis servie par Quarkus, JRE 17, utilisateur non privilégié d'UID 1001 ; licences des dépendances du serveur contrôlées à la construction (profil Maven `licences`), avis `NOTICE`, `THIRD-PARTY.txt` et textes des licences retenues (Apache-2.0, MIT, MIT-0, BSD-2-Clause, BSD-3-Clause, EPL-2.0, JDOM) dans `/opt/argos/licenses/` ; images de base épinglées par tag | [`Dockerfile`](/Dockerfile) |
| Conteneurs | `argos`, `postgres` (image `postgres:18`), `keycloak` (profil `idp-local`), `ollama` (profil `ia`, désactivé par défaut, réseau interne `ia` sans accès à l'extérieur) dans le projet compose `argos` ; outil `age` (profil `outils`, sans réseau), lancé le temps d'une sauvegarde ou d'une restauration ; `ollama-telechargement` (profil `outils`, réseau dédié `telechargement`), lancé le temps du téléchargement d'un modèle (EXP-29) | `compose.yaml` |
| Comptes de base | superutilisateur d'administration (initialisation, sauvegarde, restauration) ; propriétaire de la base `argos` (migrations) ; rôle de connexion d'Argos, ni propriétaire ni BYPASSRLS ; compte `keycloak` propriétaire de sa seule base ; mots de passe obligatoires | [SEC-0055](../adr/SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md) (Accepté), [`initialiser-bases.sh`](/deploiement/postgres/initialiser-bases.sh) |
| Exploitation | contrôle de santé sur chaque service (hors l'outil `age`), journaux bornés (trois fichiers de 10 Mio) ; plafonds cumulés de 4,75 Gio avec les deux profils ; pools d'Argos et de Keycloak (10 chacun) sous `max_connections` (40) ; chaque conteneur en lecture seule, `cap_drop: [ALL]` sans réajout, `no-new-privileges` (`argos` : EXP-12 ; `postgres`, `keycloak`, `ollama` : EXP-16) ; toute variable lue en production transmise au conteneur | `compose.yaml`, fiche [`exploitation-plateforme`](../../specifications/exploitation-plateforme.md) (EXP-07 à EXP-12, EXP-16) |
| Sources facultatives | TMDB, MusicBrainz et France Travail ne sont appelés que si leur accès est réglé : jeton de lecture, contact de l'exploitant, adresses et identifiants OAuth2 | `compose.yaml`, [`synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md), D-12 (B13 à B15) |
| HEIMDALL | [EXIGENCE] passerelle IA hors du projet compose `argos`, pour trois résumés seulement ; désactivée par défaut (`ARGOS_IA_HEIMDALL_ACTIVE`), adresse et jeton porteur configurés ; adresses depuis le conteneur en D-11.4 | [BE-0052](../adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md) (Accepté), `compose.yaml` |
| Volumes | `argos-pgdata` (base), `argos-ollama` (modèle), `argos-sync` (archives OSV de l'amorçage, hors du `/tmp` en mémoire d'`argos`) | `compose.yaml`, arc42 [§7.3](../arc42/07-vue-deploiement.md#73-serveur-synology-gen-0026) |
| Exposition | ports d'Argos, de Keycloak et de PostgreSQL liés à `127.0.0.1` ; le réseau local et le VPN joignent Argos et Keycloak par le reverse proxy en HTTPS, sous deux noms ; `ARGOS_BIND=0.0.0.0` ne sert qu'au contrôle de la page HTTP de la recette R-7 ; Ollama ne publie aucun port | `compose.yaml`, [`synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md) |
| Accès distant | VPN Server de DSM par défaut ; nom de domaine en HTTPS par le reverse proxy de DSM | [`synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md) |
| Identité | Keycloak lu par `ARGOS_OIDC_URL` : existant, ou conteneur `keycloak` du profil `idp-local`, joint en HTTP sur le réseau du projet et dont la base partage l'instance PostgreSQL | SEC-0057 (Accepté), `compose.yaml` |
| Messagerie | relais SMTP du Synology, `ARGOS_SMTP_HOST`, STARTTLS | fiche [`alertes-digests`](../../specifications/alertes-digests.md) |
| Migrations | Flyway appliqué au démarrage d'Argos (`quarkus.flyway.migrate-at-start=true`) | `application.properties`, [DATA-0054](../adr/DATA-0054-postgresql-stockage-recherche-et-migrations.md) (Accepté) |
| Tâches planifiées | exécutées dans le conteneur `argos` par `quarkus-scheduler`, sans ordonnanceur externe | [ARCH-0053](../adr/ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md) (Accepté) |
| Sauvegarde | export des bases `argos` et `keycloak` par `scripts/sauvegarder-base.sh`, chiffré par age vers la clé publique `ARGOS_BACKUP_CLE_PUBLIQUE` avant écriture (échec signalé par le code de sortie, rotation après succès) ; restauration par `scripts/restaurer-base.sh` avec la clé privée gardée hors du NAS ; copie hors du NAS par Hyper Backup | `synology-et-pc.md`, fiche [`exploitation-plateforme`](../../specifications/exploitation-plateforme.md) |

Une seule instance du conteneur `argos` est prévue : les tâches planifiées et la réservation des traitements reposent sur cette hypothèse ou sur des verrous PostgreSQL (ARCH-0053).
