# 7. Vue de déploiement

La cible est le **serveur Synology du porteur** ([GEN-0062](../adr/GEN-0062-produit-ouvert-licence-et-titularite.md), [GEN-0026](../adr/GEN-0026-hebergement-synology.md)) ; le même `compose.yaml` sert sur un PC. Un hébergement en ligne viendra plus tard.

## 7.1 Environnements

| Environnement | Objectif | Statut |
|---|---|---|
| Poste de développement | développement : `docker compose up -d postgres`, `mvn quarkus:dev` (Keycloak des Dev Services), Vite ou Electron | retenu |
| PC sous Docker Compose | instance complète sur un poste | retenu (même `compose.yaml`) |
| Serveur Synology du porteur (Container Manager) | instance partagée | retenu (GEN-0026) |
| Hébergement en ligne | version publique hébergée | plus tard, ADR à venir |

## 7.2 Poste de développement

```mermaid
flowchart TB
    USER["«Person»\nDéveloppeur"]
    subgraph DEV["«node» Poste de développement"]
        WEB["«Container» Vue.js 3 (Vite, port 5173)"]
        DESK["«Application» Client desktop Electron\n(ARCH-0061)"]
        BACK["«Container» Quarkus API + MCP\nmvn quarkus:dev, port 8080"]
        KC["«Container» Keycloak des Dev Services\nport 8180, royaume de test"]
        DB["«database» PostgreSQL\ndocker compose up -d postgres"]
    end
    EXT["«Software System» Sources publiques / GitHub / GitLab"]

    USER --> WEB
    WEB -->|REST| BACK
    USER --> DESK
    DESK -->|REST| BACK
    WEB -->|OIDC| KC
    DESK -->|OIDC via le navigateur du système| KC
    BACK -->|valide les jetons| KC
    BACK --> DB
    BACK --> EXT
```

Le modèle d'IA n'est pas démarré en développement : la passerelle IA est désactivée par défaut et Argos fonctionne en mode déterministe.

## 7.3 Serveur Synology (GEN-0026)

```mermaid
flowchart TB
    USER["«Person» Utilisateurs\n(VPN par défaut)"]
    subgraph NAS["«node» Synology DSM / Container Manager (Docker Compose)"]
        RP["«Component» Reverse proxy DSM\nHTTPS Let's Encrypt"]
        BACK["«Container» Argos\nIHM Vue.js 3 + API Quarkus + MCP"]
        KC["«Container» Keycloak\nprofil idp-local"]
        LLM["«Container» Ollama\nprofil ia, facultatif"]
        DB["«database» PostgreSQL\nbases argos et keycloak"]
    end
    EXT["«Software System» GitHub / GitLab / sources publiques"]
    SMTP["«Software System» Relais SMTP de DSM"]
    HEIMDALL["«Software System» HEIMDALL, passerelle IA\nfacultative, désactivée par défaut\nPROPOSITION (BE-0052, proposé)"]

    USER -->|HTTPS| RP
    RP --> BACK
    RP --> KC
    BACK --> DB
    KC --> DB
    BACK -->|valide les jetons| KC
    BACK -->|passerelle IA| LLM
    BACK -.->|"trois résumés, si activé"| HEIMDALL
    BACK --> EXT
    BACK --> SMTP
```

### Principes

- même stack applicative qu’en local ;
- secrets hors dépôt ;
- volumes persistants sur le NAS (`argos-pgdata`, `argos-ollama`, et `argos-sync` pour les archives OSV de l'amorçage, hors du `/tmp` en mémoire d'`argos`, borné à 128 Mio) ; export quotidien des bases `argos` et `keycloak`, vérifié, chiffré par age vers une clé publique (clé privée hors du NAS, conteneur outil `age` sans réseau, EXP-20), en 0600, dont l'échec se signale par le code de sortie de la tâche DSM, copié hors site (Hyper Backup) ; restauration des deux bases par un script rejouable, Keycloak démarré après elle (EXP-01 à EXP-04) ;
- une instance PostgreSQL 18, version majeure épinglée, la même pour l'e2e et les tests ; le service refuse de démarrer sur un volume qui ne porte que les données d'une autre version majeure, et une montée de version majeure passe par sauvegarde, volume neuf et restauration ([procédure](/docs/user/deploiement/synology-et-pc.md#monter-de-version-majeure-de-postgresql), EXP-27) ;
- un compte par usage dans cette instance : administration (superutilisateur), propriétaire et rôle de connexion d'Argos, compte de Keycloak propriétaire de sa seule base ; aucun mot de passe par défaut (SEC-0055, Accepté ; EXP-05, EXP-06) ;
- configuration transmise en entier au conteneur `argos` et décrite par `.env.example`, contrôlée par l'intégration continue ; profil `idp-local` refusé sans ses variables obligatoires (EXP-07, EXP-08) ;
- contrôle de santé sur chaque service, hors l'outil `age`, et journaux bornés sur chaque conteneur ; plafonds mémoire cumulés de 4,75 Gio avec les profils `ia` et `idp-local` sur les 8 Go du DS1522+, pools de connexions sous `max_connections` ; conteneur `argos` en lecture seule, sans capacité système ni élévation de privilèges (EXP-09 à EXP-12), de même que `postgres`, `keycloak` (image optimisée construite localement) et `ollama` (EXP-16) ; conteneur `ollama` relié au seul réseau interne `ia` (`internal: true`), sans accès à l'extérieur, partagé avec `argos` ; modèle téléchargé par le service ponctuel `ollama-telechargement` (profil `outils`, EXP-29) ;
- HEIMDALL hors de la pile Compose : passerelle IA facultative pour les trois résumés, désactivée par défaut, jointe à l'adresse configurée (`argos.ia.heimdall.url`) avec un jeton porteur [PROPOSITION — [BE-0052](../adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md), Proposé] ;
- aucun port ouvert par défaut : accès distant par VPN ; exposition publique seulement via le reverse proxy de DSM en HTTPS ;
- OIDC avec Keycloak auto-hébergé, fourni par le profil `idp-local` sur une machine sans Keycloak (SEC-0057) ;
- image x86-64 unique (NAS DS1522+ et PC), même `compose.yaml` partout ; guide : [`/docs/user/deploiement/synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md) ;
- avis de licence de l'image et de l'installeur desktop : dépendances du serveur et dépendances npm de l'IHM, avec leurs textes, licences contrôlées à chaque construction (GEN-0062, ARCH-0061) ;
- client desktop publié par GitHub Releases sur une étiquette `desktop-v*` posée sur `main` (Windows, Linux), après les vérifications de la CI et l'approbation du mainteneur (§8.11) ; installeurs non signés, provenance attestée (ARCH-0061). Le client annonce une nouvelle version sans la télécharger ni l'installer ; l'utilisateur vérifie l'attestation de l'installeur (`gh attestation verify`) avant de l'installer ([ARCH-0061](../adr/ARCH-0061-client-desktop-electron.md)). L'installeur publié ne porte aucune adresse de serveur : le client la lit sur le poste ([ARCH-0061](../adr/ARCH-0061-client-desktop-electron.md)).

### Adresses de l'instance

Trois adresses distinctes coexistent ; l'exploitant les règle dans `.env` (D-20, `rendre-portail-deployable`, ACC-11) :

```mermaid
flowchart LR
    env[".env de l'exploitant"] -->|adresse publique d'Argos| realm["Royaume livré : redirectUris, webOrigins, post.logout (à l'import)"]
    env -->|adresse publique de Keycloak| kch["KC_HOSTNAME : émetteur des jetons"]
    env -->|ARGOS_OIDC_URL interne| srvoidc["Validation des jetons par le serveur"]
    kch -->|même origine| info["Émetteur public lu par l'IHM dans la réponse de system/info"]
    kch -->|même origine| csp["CSP connect-src de l'IHM servie"]
    env -->|ARGOS_BIND, ARGOS_PORT| pub["Publication du port d'Argos"]
```

Hors de la machine hôte, l'adresse publique d'Argos et l'émetteur public sont des adresses `https://`, servies par le reverse proxy, seul point TLS, sous deux noms distincts sur le port 443 (par exemple `argos.<domaine>` vers le port d'Argos et `auth.<domaine>` vers celui de Keycloak, tous deux liés à `127.0.0.1`) ; Keycloak lit les en-têtes `X-Forwarded-*` du proxy (`KC_PROXY_HEADERS=xforwarded`), dignes de confiance parce que seul le proxy le joint ; pour l'accès par VPN, les deux noms pointent vers l'adresse privée de l'hôte et le certificat Let's Encrypt s'obtient par le défi DNS [DÉCISION — porteur du projet, 2026-12-05 ; `exiger-https-portail-distant` D1, D3, candidate ADR au statut Proposé]. Le navigateur ne fournit `crypto.subtle`, requis par le défi PKCE, que dans un contexte sécurisé : le portail ouvert en HTTP depuis un autre poste ne tente pas la connexion et le signale (ACC-16). L'accès en HTTP n'est pris en charge que depuis l'hôte.

Le royaume Keycloak livré n'est importé qu'une fois ; il est durci avant toute ouverture hors de `127.0.0.1` (force brute, politique de mot de passe, TLS exigé hors réseau privé, adresses de retour exactes). Le client desktop reçoit l'adresse publique d'Argos et l'émetteur public par une variable du poste ou à l'emballage, et les conserve sur le poste. Guide : [`/docs/user/deploiement/synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md#adresses-de-linstance).

Le détail de cette cible au niveau des conteneurs réellement décrits (Ollama facultatif, Keycloak, relais SMTP, sauvegarde, clients desktop et MCP) est D-11 : [`../diagrams/d-11-deploiement-cible.md`](../diagrams/d-11-deploiement-cible.md).

## 7.4 Hébergement en ligne (plus tard)

La haute disponibilité, plusieurs nœuds applicatifs, PITR, coffre-fort de secrets et observabilité centralisée ne sont introduits qu’après validation du besoin.

## 7.5 RPO/RTO proposés

- instance sur le Synology : RPO ≤ 24 h (export quotidien) ; RTO ≤ 8 h ;
- hébergement en ligne : à fixer avec son ADR.

Ces valeurs restent à valider.

## 7.6 Preuves

- `compose.yaml` (PC et NAS), `Dockerfile` unique (IHM + API), `deploiement/` (image Keycloak, royaume livré, comptes PostgreSQL) ;
- guide de déploiement rejoué sur un PC le 2026-11-27 ; NAS, machine vierge, second poste et client desktop emballé : recette R-8 de [`recette-poste.md`](/docs/project/validation/recette-poste.md), portée par le changement [`recetter-deploiement-nas-et-postes`](/openspec/changes/recetter-deploiement-nas-et-postes/proposal.md) ;
- backup/restore testé : [`scripts/essai-sauvegarde-restauration.sh`](/scripts/essai-sauvegarde-restauration.sh), exécuté par l'intégration continue à chaque pull request (tâche « Outils ») et chaque semaine sur `main` ([`essai-sauvegarde-hebdomadaire.yml`](/.github/workflows/essai-sauvegarde-hebdomadaire.yml), §8.11) ; exercice de bout en bout sur une instance vierge (recette R-6 de [`recette-poste.md`](/docs/project/validation/recette-poste.md)), à rejouer selon une périodicité à fixer (Q-4 de la fiche [`exploitation-plateforme.md`](/docs/specifications/exploitation-plateforme.md)).

## 7.7 Risques

- différences non maîtrisées entre le PC et le NAS (Container Manager, profils Compose) ;
- restauration non rejouée depuis longtemps (périodicité à fixer, R-10) ;
- migration manuelle d'un volume antérieur aux comptes distincts (sauvegarde, volume neuf, restauration ; retour arrière par copie de l'ancien volume) ;
- exposition accidentelle de services internes.
