# D-11 — Déploiement cible sur le serveur Synology

Vue de déploiement de la cible retenue par [GEN-0026](../adr/GEN-0026-hebergement-synology.md) (Accepté, cible), au niveau des conteneurs réellement décrits par [`compose.yaml`](/compose.yaml) et des réglages de [`application.properties`](/argos-server/src/main/resources/application.properties). Elle détaille D-10 (arc42 [§7.3](../arc42/07-vue-deploiement.md#73-serveur-synology-gen-0026)) ; l'hébergement en ligne d'arc42 §7.4 n'a pas de diagramme tant qu'aucune décision ne le décrit.

```mermaid
flowchart TB
    subgraph POSTES["«node» Postes des utilisateurs"]
        NAV["«Person» Navigateur\nIHM Vue.js 3"]
        DESK["«Application» Client desktop Electron\nargos-desktop (ARCH-0061)"]
        ASSIST["«Software System» Assistant IA\nclient MCP (.mcp.json)"]
    end

    subgraph NAS["«node» Synology DS1522+ — DSM"]
        VPN["«Component» VPN Server DSM\naccès distant par défaut"]
        RP["«Component» Reverse proxy DSM\nHTTPS, certificat Let's Encrypt"]
        SMTP["«Component» Relais SMTP DSM"]
        subgraph CM["«node» Container Manager — projet compose « argos »"]
            ARGOS["«Container» argos\nimage unique : IHM Vue.js 3 + API Quarkus + MCP\nJRE 17, utilisateur 1001, lecture seule · port 8080 lié à 127.0.0.1 par défaut\nmem_limit 1g · santé /q/health/ready"]
            PG["«database» postgres:18 · bases argos et keycloak\nun compte par usage, aucun superutilisateur applicatif\nport 5432 lié à 127.0.0.1 · mem_limit 512m · max_connections 40\nutilisateur postgres, lecture seule"]
            KCC["«Container» keycloak\nprofil « idp-local » seulement\nport 8180 lié à 127.0.0.1 · mem_limit 768m · pool de 10\nimage optimisée construite localement, lecture seule"]
            OLL["«Container» ollama/ollama\nprofil « ia » seulement, aucun port publié\nréseau interne « ia » seul, sans accès à l'extérieur\nmem_limit 2560m · lecture seule"]
            DLM["«Container» ollama-telechargement\nprofil « outils » seulement, ponctuel\nmême image et même volume qu'ollama, réseau dédié « telechargement »"]
            AGE["«Container» age, outil de chiffrement\nprofil « outils » seulement, aucun réseau\nimage argos-age construite depuis deploiement/age"]
        end
        VOLPG[("«volume» argos-pgdata")]
        VOLOL[("«volume» argos-ollama")]
        VOLSYNC[("«volume» argos-sync\narchives OSV de l'amorçage")]
        SAUV[("«dossier» sauvegardes/ (0700)\npar base et par exécution, une archive chiffrée\nsql.gz.age et sa somme SHA-256,\n0600, 14 conservées par base")]
    end

    KC["«Software System» Keycloak, royaume argos\nauto-hébergé (SEC-0057, accepté)\nexistant (ARGOS_OIDC_URL) ou conteneur keycloak"]
    HB["«Software System» Copie hors site\nHyper Backup"]
    CLE["«artifact» Clé privée age\ngardée hors du NAS"]
    EXT["«Software System» Sources publiques\nOSV, NVD, KEV, EPSS, CERT-FR, endoflife.date,\nDILA (JORF), data.culture.gouv.fr, flux et pages surveillés,\nTMDB, MusicBrainz, France Travail (facultatifs)"]
    HEIMDALL["«Software System» HEIMDALL, passerelle IA\nPROPOSITION, facultatif, désactivé par défaut\n(BE-0052, proposé)"]
    FORGES["«Software System» GitLab / GitHub\nAPI REST en lecture seule"]
    VERSIONS["«Software System» GitHub Releases\nversions du client desktop"]

    NAV -->|HTTPS| VPN
    DESK -->|HTTPS, REST| VPN
    ASSIST -->|HTTPS, POST /mcp, jeton Bearer| VPN
    VPN --> RP
    RP -->|HTTP local, localhost:8080| ARGOS
    ARGOS -->|JDBC, réseau du projet| PG
    ARGOS -->|HTTP, réseau interne ia, ollama:11434| OLL
    DLM -->|HTTPS, téléchargement du modèle| EXT
    ARGOS -->|SMTP, STARTTLS| SMTP
    ARGOS -->|"découverte OIDC et clés JWKS, à l'adresse ARGOS_OIDC_URL"| KC
    DESK -->|"HTTPS, recherche d'une nouvelle version"| VERSIONS
    NAV -->|HTTPS, connexion OIDC| KC
    ARGOS -->|"HTTPS GET, POST pour le jeton de France Travail"| EXT
    ARGOS -.->|"trois résumés, adresse configurée, jeton porteur"| HEIMDALL
    ARGOS -->|HTTPS GET, jeton de lecture| FORGES
    PG --- VOLPG
    OLL --- VOLOL
    DLM --- VOLOL
    ARGOS --- VOLSYNC
    KCC -->|JDBC, compte keycloak, base keycloak| PG
    KCC -.->|profil idp-local| KC
    PG -->|scripts/sauvegarder-base.sh : pg_dump argos et keycloak| AGE
    AGE -->|chiffrement vers la clé publique| SAUV
    SAUV -->|scripts/restaurer-base.sh : déchiffrement| AGE
    AGE -->|rechargement avant le démarrage de Keycloak| PG
    CLE -.->|restauration seulement| AGE
    SAUV -->|copie planifiée DSM| HB
```

## Lecture

| Élément | Fait observé | Source |
|---|---|---|
| Image | image unique x86-64 (DS1522+ et PC) : IHM construite puis servie par Quarkus, JRE 17, utilisateur non privilégié d'UID 1001 ; licences des dépendances du serveur contrôlées à la construction (profil Maven `licences`), avis `NOTICE`, `THIRD-PARTY.txt` et textes des licences retenues (Apache-2.0, MIT, MIT-0, BSD-2-Clause, BSD-3-Clause, EPL-2.0, JDOM) dans `/opt/argos/licenses/` ; images de base épinglées par tag | [`Dockerfile`](/Dockerfile) |
| Conteneurs | `argos`, `postgres` (image `postgres:18`), `keycloak` (profil `idp-local`), `ollama` (profil `ia`, désactivé par défaut, réseau interne `ia` sans accès à l'extérieur) dans le projet compose `argos` ; outil `age` (profil `outils`, sans réseau), lancé le temps d'une sauvegarde ou d'une restauration ; `ollama-telechargement` (profil `outils`, réseau dédié `telechargement`), lancé le temps du téléchargement d'un modèle (EXP-29) | `compose.yaml` |
| Comptes de base | superutilisateur d'administration (initialisation, sauvegarde, restauration) ; propriétaire de la base `argos` (migrations) ; rôle de connexion d'Argos, ni propriétaire ni BYPASSRLS ; compte `keycloak` propriétaire de sa seule base ; mots de passe obligatoires | [SEC-0055](../adr/SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md) (Accepté), [`initialiser-bases.sh`](/deploiement/postgres/initialiser-bases.sh) |
| Exploitation | contrôle de santé sur chaque service (hors l'outil `age`), journaux bornés (trois fichiers de 10 Mio) ; plafonds cumulés de 4,75 Gio avec les deux profils ; pools d'Argos et de Keycloak (10 chacun) sous `max_connections` (40) ; chaque conteneur en lecture seule, `cap_drop: [ALL]` sans réajout, `no-new-privileges` (`argos` : EXP-12 ; `postgres`, `keycloak`, `ollama` : EXP-16) ; toute variable lue en production transmise au conteneur | `compose.yaml`, fiche [`exploitation-plateforme`](../../specifications/exploitation-plateforme.md) (EXP-07 à EXP-12, EXP-16) |
| Sources facultatives | TMDB, MusicBrainz et France Travail ne sont appelés que si leur accès est réglé : jeton de lecture, contact de l'exploitant, adresses et identifiants OAuth2 | `compose.yaml`, [`synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md), D-12 (B13 à B15) |
| HEIMDALL | [PROPOSITION] passerelle IA hors du projet compose `argos`, pour trois résumés seulement ; désactivée par défaut (`ARGOS_IA_HEIMDALL_ACTIVE`), adresse et jeton porteur configurés | [BE-0052](../adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md) (Proposé), `compose.yaml` |
| Volumes | `argos-pgdata` (base), `argos-ollama` (modèle), `argos-sync` (archives OSV de l'amorçage, hors du `/tmp` en mémoire d'`argos`) | `compose.yaml`, arc42 [§7.3](../arc42/07-vue-deploiement.md#73-serveur-synology-gen-0026) |
| Exposition | ports d'Argos, de Keycloak et de PostgreSQL liés à `127.0.0.1` ; le réseau local et le VPN joignent Argos et Keycloak par le reverse proxy en HTTPS, sous deux noms ; `ARGOS_BIND=0.0.0.0` ne sert qu'au contrôle de la page HTTP de la recette R-7 ; Ollama ne publie aucun port | `compose.yaml`, [`synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md) |
| Accès distant | VPN Server de DSM par défaut ; nom de domaine en HTTPS par le reverse proxy de DSM | [`synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md) |
| Identité | Keycloak lu par `ARGOS_OIDC_URL` : existant, ou conteneur `keycloak` du profil `idp-local`, joint en HTTP sur le réseau du projet et dont la base partage l'instance PostgreSQL | SEC-0057 (Accepté), `compose.yaml` |
| Messagerie | relais SMTP du Synology, `ARGOS_SMTP_HOST`, STARTTLS | fiche [`alertes-digests`](../../specifications/alertes-digests.md) |
| Migrations | Flyway appliqué au démarrage d'Argos (`quarkus.flyway.migrate-at-start=true`) | `application.properties`, [DATA-0054](../adr/DATA-0054-postgresql-stockage-recherche-et-migrations.md) (Accepté) |
| Tâches planifiées | exécutées dans le conteneur `argos` par `quarkus-scheduler`, sans ordonnanceur externe | [ARCH-0053](../adr/ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md) (Accepté) |
| Sauvegarde | export des bases `argos` et `keycloak` par `scripts/sauvegarder-base.sh`, chiffré par age vers la clé publique `ARGOS_BACKUP_CLE_PUBLIQUE` avant écriture (échec signalé par le code de sortie, rotation après succès) ; restauration par `scripts/restaurer-base.sh` avec la clé privée gardée hors du NAS ; copie hors du NAS par Hyper Backup | `synology-et-pc.md`, fiche [`exploitation-plateforme`](../../specifications/exploitation-plateforme.md) |

Une seule instance du conteneur `argos` est prévue : les tâches planifiées et la réservation des traitements reposent sur cette hypothèse ou sur des verrous PostgreSQL (ARCH-0053).
