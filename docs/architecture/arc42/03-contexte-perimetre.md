# 3. Contexte et périmètre

## 3.1 Frontière du système

ARGOS est un **Software System** autonome qui consomme des sources externes, conserve un modèle interne normalisé et restitue de l’information aux utilisateurs, par le portail web, le client desktop, les e-mails et un serveur MCP.

### Dans la frontière ARGOS

- collecte et orchestration d’ingestion, collecteur RSS/Atom et pages surveillées compris ([BE-0028](../adr/BE-0028-collecteur-veille-web-integre.md)) ;
- normalisation et déduplication ;
- modèle métier ;
- corrélation technologie ↔ projet ;
- recherche ;
- calcul de métriques factuelles ;
- passerelle IA ;
- portail web et client desktop ;
- alertes et résumés ;
- serveur MCP en lecture seule ;
- contrôle d’accès et audit applicatif.

### Hors frontière ARGOS

- Keycloak, fournisseur d’identité auto-hébergé ([SEC-0057](../adr/SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)), déployé à côté d’Argos par le profil `idp-local` ou existant ;
- Ollama, modèle d’IA local facultatif ([BE-0029](../adr/BE-0029-passerelle-ia-ollama-local.md)) ;
- HEIMDALL, passerelle IA locale facultative pour les trois résumés, désactivée par défaut [PROPOSITION — [BE-0052](../adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md), Proposé] ;
- GitHub et GitLab ;
- sources d’avis de sécurité, calendrier des fins de support, archives JORF ;
- sites qui publient les flux et les pages surveillés ;
- TMDB (et JustWatch par TMDB), données du cinéma et des séries, facultatif ;
- MusicBrainz, données de la musique, facultatif ;
- France Travail, service d’authentification OAuth2 et API Marché du travail, facultatif ;
- data.culture.gouv.fr, jeux de données des opportunités du profil `artiste` ;
- GitHub Releases, où le client desktop cherche une nouvelle version ;
- relais SMTP ;
- assistants IA des développeurs, clients du serveur MCP.

## 3.2 Acteurs

| Acteur | Interaction principale | État |
|---|---|---|
| Utilisateur | consulte veille, impacts, projets et recherche ; gère ses abonnements et sa veille personnelle | [EXISTANT] |
| Administrateur d’espace | gère membres, rôles, projets et sources de son espace | [EXISTANT] |
| Expert métier | qualifie et valide les fiches réglementaires de ses domaines | [EXISTANT] |
| Administrateur plateforme | déclare les sources partagées, lit les métriques, lance les synchronisations | [EXISTANT] |
| Exploitant (le porteur) | déploie, sauvegarde, restaure et diagnostique la plateforme | [EXISTANT] |

## 3.3 Systèmes externes

| Système | Rôle | Interface | État |
|---|---|---|---|
| Keycloak | authentification des utilisateurs, émission des jetons | OIDC, code d’autorisation + PKCE S256 ; flux d’appareil pour les clients MCP | [EXISTANT] (SEC-0057) |
| Ollama | résumés et explications | API HTTP sur le réseau du projet | [EXISTANT], facultatif (BE-0029) |
| HEIMDALL | trois résumés, jeton porteur | API HTTP, adresse configurée (`127.0.0.1:8085` par défaut) | [PROPOSITION], désactivé par défaut (BE-0052, changement `fournisseur-heimdall`) |
| GitHub, GitLab | SBOM, manifestes et activité des dépôts | API REST en lecture seule, jetons facultatifs ; aucun webhook | [EXISTANT] |
| OSV, NVD, CISA KEV, FIRST EPSS, CERT-FR | avis de sécurité et enrichissement | API HTTP et archives | [EXISTANT] (BE-0058) |
| endoflife.date | calendrier des fins de support | API HTTP | [EXISTANT] |
| TMDB (et JustWatch par TMDB) | recherche d'entités, sorties, bandes-annonces en liens, crédits et disponibilités de visionnage des entités suivies | API HTTP v3, clé d'API en secret | [EXISTANT], changement archivé `2026-12-10-suivre-des-entites-cinema` ; conditions d'usage : décision D5 de la [conception](/openspec/changes/archive/2026-12-10-suivre-des-entites-cinema/design.md) ; TMDB n'est interrogé que tant qu'Argos reste non commercial, avec mention de TMDB et de JustWatch ; un usage commercial impose de renégocier l'accès à TMDB avant de poursuivre la collecte [DÉCISION — porteur du projet, 2026-11-29] |
| MusicBrainz | recherche et parutions des artistes et des labels suivis | API web v2 sur HTTPS, sans clé, contact de l’exploitant dans le `User-Agent`, une requête par seconde ; données de base sous CC0 | [EXISTANT], sans appel si le contact n’est pas réglé (ADR-0045) |
| France Travail | indicateurs des baromètres du marché du travail | OAuth2 `client_credentials` puis API HTTPS, identifiant et secret du client en secret, adresses configurées sans valeur par défaut | [EXISTANT], sans appel si l’accès n’est pas réglé (ARCH-0046) ; contrat réel de l’API non relevé, client éprouvé contre une forme provisoire (question G-Q68) |
| DILA (archives JORF) | textes officiels | archives HTTPS, Licence Ouverte | [EXISTANT] (BE-0030) |
| Sites publiés (RSS/Atom, pages) | veille web | HTTP(S), adresses contrôlées à chaque collecte | [EXISTANT] (BE-0028) |
| data.culture.gouv.fr | opportunités du profil `artiste` | API Opendatasoft « explore v2.1 », Licence Ouverte | [EXISTANT] (ARCH-0060) |
| GitHub Releases | annonce des nouvelles versions du client desktop (NOT-08) | HTTPS depuis l’application empaquetée, sans téléchargement ni installation | [EXISTANT] (ARCH-0061) |
| Relais SMTP | e-mails d’alertes et de résumés | SMTP avec STARTTLS | [EXISTANT] |
| Assistant IA d’un développeur | interrogation en lecture seule | MCP Streamable HTTP sur `POST /mcp` | [EXISTANT] (ARCH-0059) |

## 3.4 C4 — System Context

**Type : C4 Context. Portée : ARGOS et son environnement direct.**

```mermaid
flowchart LR
    USER["«Person»\nUtilisateur ARGOS\nConsulte veille, projets et impacts"]
    ADMIN["«Person»\nAdministrateur\nConfigure espaces, sources et accès"]
    OPS["«Person»\nExploitant\nDéploie et sauvegarde la plateforme"]
    DEV["«Person»\nDéveloppeur\nInterroge Argos depuis son IDE"]

    ARGOS["«Software System»\nARGOS\nTechnology & Project Intelligence Platform"]

    IDP["«Software System»\nKeycloak\nAuthentifie les utilisateurs"]
    LLM["«Software System»\nOllama\nModèle d'IA local, facultatif"]
    HEIMDALL["«Software System»\nHEIMDALL\nPasserelle IA, facultative, désactivée par défaut\nPROPOSITION (BE-0052, proposé)"]
    FORGE["«Software System»\nGitHub / GitLab\nDépôts, SBOM et activité"]
    AVIS["«Software System»\nSources d'avis de sécurité\nOSV, NVD, KEV, EPSS, CERT-FR"]
    EOL["«Software System»\nendoflife.date\nFins de support"]
    JORF["«Software System»\nDILA\nArchives JORF"]
    WEB["«Software System»\nSites publiés\nFlux RSS/Atom et pages"]
    SMTP["«Software System»\nRelais SMTP\nDiffuse les e-mails"]
    TMDB["«Software System»\nTMDB\nCinéma et séries, facultatif"]
    MUSIQUE["«Software System»\nMusicBrainz\nArtistes, labels et parutions, facultatif"]
    EMPLOI["«Software System»\nFrance Travail\nIndicateurs du marché du travail, facultatif"]
    CULTURE["«Software System»\ndata.culture.gouv.fr\nOpportunités du profil artiste"]
    VERSIONS["«Software System»\nGitHub Releases\nVersions du client desktop"]
    IA["«Software System»\nAssistant IA\nClient MCP"]

    USER -->|consulte via HTTPS, portail ou desktop| ARGOS
    ADMIN -->|configure via HTTPS| ARGOS
    OPS -->|déploie et observe| ARGOS
    DEV -->|utilise| IA
    IA -->|appelle les outils en lecture seule via MCP| ARGOS

    USER -->|se connecte via OIDC| IDP
    ARGOS -->|valide les jetons via OIDC| IDP
    ARGOS -->|soumet un contexte filtré via HTTP| LLM
    ARGOS -.->|"demande les trois résumés, si activé"| HEIMDALL
    ARGOS -->|lit SBOM et activité via API REST| FORGE
    ARGOS -->|collecte les avis via HTTPS| AVIS
    ARGOS -->|lit le calendrier via HTTPS| EOL
    ARGOS -->|télécharge les archives via HTTPS| JORF
    ARGOS -->|récupère flux et pages via HTTP ou HTTPS| WEB
    ARGOS -->|envoie alertes et résumés via SMTP| SMTP
    ARGOS -->|"recherche les œuvres et leurs sorties via HTTPS"| TMDB
    ARGOS -->|"recherche les artistes et leurs parutions via HTTPS"| MUSIQUE
    ARGOS -->|"lit les indicateurs via OAuth2 et HTTPS"| EMPLOI
    ARGOS -->|"lit les jeux de données d'opportunités"| CULTURE
    ARGOS -->|le client desktop y cherche une nouvelle version via HTTPS| VERSIONS
```

## 3.5 Interfaces

### Interfaces entrantes

- portail web et client desktop (IHM servie par le serveur, API REST `/api/v1`) ;
- serveur MCP `POST /mcp` ;
- santé `/q/health` et métriques `/q/metrics`.

### Interfaces sortantes

- Keycloak (validation des jetons) ;
- Ollama (passerelle IA) ;
- HEIMDALL (passerelle IA, trois résumés) : [PROPOSITION], facultatif et désactivé par défaut (BE-0052, changement `fournisseur-heimdall`) ;
- API GitHub et GitLab ;
- sources d’avis (OSV, NVD, CISA KEV, FIRST EPSS, CERT-FR), endoflife.date, archives JORF, sites publiés, data.culture.gouv.fr ;
- TMDB, MusicBrainz et France Travail (service d’authentification OAuth2 et API Marché du travail), facultatifs ;
- relais SMTP ;
- GitHub Releases, depuis le client desktop (recherche d’une nouvelle version).

## 3.6 Données échangées

| Flux | Données principales | Sensibilité |
|---|---|---|
| Sources publiques → ARGOS | avis, calendriers, textes officiels, titres, liens, contenu | Public |
| GitHub/GitLab → ARGOS | SBOM, manifestes, compteurs d’activité sans identité | Internal |
| ARGOS → Ollama | entrées classées PUBLIC ou INTERNAL, secrets refusés, données personnelles masquées | Public à Internal |
| ARGOS → utilisateurs | veille, impacts, métriques, synthèses, filtrés par espace (RLS) | Internal |
| ARGOS → relais SMTP | alertes et résumés, liens vers le portail | Internal |

## 3.7 Questions ouvertes

- Quels canaux de notification au-delà de l’e-mail et du client desktop ?
- Quelles sources d’avis supplémentaires pour un hébergement en ligne ?

## 3.8 Risques associés

- dépendance aux limites d’API des forges et des sources ;
- contenu externe hostile (injection d’instructions, falsification de requête côté serveur) ;
- indisponibilité de Keycloak, qui bloque toute connexion ;
- couplage excessif à un fournisseur si le modèle canonique est insuffisant.

Registre : [`../risks/register.md`](../risks/register.md).

## 3.9 Fichiers source concernés

- `argos-server/src/main/resources/application.properties` (adresses des sources) ;
- `compose.yaml` (Keycloak, Ollama) ;
- `argos-ui/src/api/openapi.json` (contrat REST).
