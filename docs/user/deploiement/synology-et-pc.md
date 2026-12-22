# Déployer Argos sur le Synology ou sur un PC

Argos s'installe de la même façon sur le NAS Synology DS1522+ et sur un PC : avec Docker Compose, à partir du fichier [`compose.yaml`](../../../compose.yaml) à la racine du dépôt. Décision : [GEN-0026](../../architecture/adr/GEN-0026-hebergement-synology.md).

Argos exige un fournisseur d'identité OIDC, Keycloak ([SEC-0057](../../architecture/adr/SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)) : sans `ARGOS_OIDC_URL`, le conteneur `argos` s'arrête au démarrage. Sur une machine sans Keycloak, le profil Compose `idp-local` en fournit un, avec sa base dans le même PostgreSQL ([Choisir le fournisseur d'identité](#choisir-le-fournisseur-didentité)).

| Conteneur | Démarre | Rôle | Mémoire maximale par défaut |
|---|---|---|---|
| `postgres` | toujours | base de données PostgreSQL 18, données dans le volume `argos-pgdata` (bases `argos` et `keycloak`) | 512 Mio |
| `argos` | toujours | IHM web + API Quarkus, sur le port 8080 | 1 Gio |
| `keycloak` | avec le profil `idp-local` | fournisseur d'identité, sur le port 8180 | 768 Mio |
| `ollama` | avec le profil `ia` | modèle d'IA local, facultatif ([BE-0029](../../architecture/adr/BE-0029-passerelle-ia-ollama-local.md)), sur le réseau interne `ia`, sans accès à l'extérieur (EXP-29) | 2,5 Gio |

Chaque service de la pile durable déclare un contrôle de santé et borne ses journaux ([Santé et journaux des conteneurs](#santé-et-journaux-des-conteneurs)) ; l'outil `age`, conteneur éphémère du profil `outils` lancé par les scripts de sauvegarde et de restauration, borne ses journaux et n'a pas de contrôle de santé ; les plafonds tiennent dans la mémoire du NAS ([Dimensionnement du NAS](#dimensionnement-du-nas)).

Chaque application a son compte PostgreSQL, ni superutilisateur ni propriétaire d'une autre base ([SEC-0055](../../architecture/adr/SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)) :

| Compte | Variable (défaut) | Usage |
|---|---|---|
| administration | `ARGOS_DB_ADMIN_USER` (`argos_admin`) | superutilisateur de l'instance : initialisation, sauvegarde, restauration |
| propriétaire d'Argos | `ARGOS_DB_OWNER` (`argos`) | possède le schéma de la base `argos`, applique les migrations au démarrage |
| connexion d'Argos | `ARGOS_DB_USER` (`argos_connexion`) | requêtes de l'application, soumises à la RLS |
| Keycloak | `ARGOS_KEYCLOAK_DB_USER` (`keycloak`) | propriétaire de la seule base `keycloak` |

Les rôles et les deux bases sont créés au premier démarrage du volume par [`deploiement/postgres/initialiser-bases.sh`](../../../deploiement/postgres/initialiser-bases.sh). Les quatre mots de passe (`ARGOS_DB_ADMIN_PASSWORD`, `ARGOS_DB_OWNER_PASSWORD`, `ARGOS_DB_PASSWORD`, `ARGOS_KEYCLOAK_DB_PASSWORD`) sont obligatoires : sans eux, `docker compose` refuse de démarrer et nomme la variable manquante. Un volume créé avant ces comptes se migre selon [Passer aux comptes de base distincts](#passer-aux-comptes-de-base-distincts).

L'image `argos` est construite à partir du [`Dockerfile`](../../../Dockerfile) : elle compile l'IHM, l'embarque dans le serveur, contrôle les licences des dépendances du serveur et de l'IHM et ne garde qu'un JRE 17 et les avis de licence ([Avis de licence de l'image](#avis-de-licence-de-limage)). Elle cible les processeurs x86-64, ce qui couvre le DS1522+ (AMD Ryzen R1600) et les PC.

## Choisir le fournisseur d'identité

| Situation | Choix | Réglages dans `.env` |
|---|---|---|
| Aucun Keycloak disponible (machine vierge) | Keycloak fourni par `compose.yaml`, profil `idp-local` | `COMPOSE_PROFILES=idp-local` et le bloc [Keycloak fourni](#keycloak-fourni-profil-idp-local) |
| Un Keycloak existe déjà | royaume existant | le bloc [Keycloak existant](#keycloak-existant) |

`COMPOSE_PROFILES=idp-local`, écrit dans `.env`, active le profil pour toutes les commandes `docker compose` lancées dans le dossier, y compris la mise à jour et la restauration : il est inutile d'ajouter `--profile idp-local`.

### Keycloak fourni (profil `idp-local`)

```bash
COMPOSE_PROFILES=idp-local
ARGOS_OIDC_URL=http://keycloak:8080/realms/argos
ARGOS_OIDC_ISSUER_PUBLIC=http://localhost:8180/realms/argos
ARGOS_ADMIN_EMAIL=vous@exemple.fr
ARGOS_ADMIN_MOT_DE_PASSE_INITIAL=<provisoire, 12 caractères au moins>
ARGOS_KEYCLOAK_ADMIN_MOT_DE_PASSE=<console d'administration de Keycloak>
```

- `ARGOS_OIDC_URL` est l'adresse du royaume pour le serveur, sur le réseau du projet ; `ARGOS_OIDC_ISSUER_PUBLIC` est l'émetteur public, l'adresse que joint le navigateur ([Adresses de l'instance](#adresses-de-linstance)). Les valeurs ci-dessus servent un navigateur ouvert sur la machine elle-même ; depuis un autre poste, voir [Se connecter depuis un autre poste](#se-connecter-depuis-un-autre-poste).
- `ARGOS_ADMIN_EMAIL` désigne l'administrateur plateforme : c'est le seul compte du royaume importé, et Argos crée son compte sans invitation à sa première connexion.
- `ARGOS_ADMIN_EMAIL`, `ARGOS_ADMIN_MOT_DE_PASSE_INITIAL` et `ARGOS_KEYCLOAK_ADMIN_MOT_DE_PASSE` sont obligatoires avec ce profil : s'il en manque une, le conteneur `keycloak` s'arrête avant d'importer le royaume, avec un message qui la nomme (`docker compose logs keycloak`), et redémarre en boucle jusqu'à la correction du `.env`.

La première commande `docker compose up -d --build` construit aussi l'image Keycloak optimisée `argos-keycloak` ([`deploiement/keycloak/Dockerfile`](../../../deploiement/keycloak/Dockerfile)) : Keycloak s'exécute en lecture seule et ne peut pas reconstruire son installation au démarrage (EXP-16). Après tout changement de `ARGOS_KEYCLOAK_VERSION`, relancez la commande avec `--build` ; sans `--build`, l'image de la version précédente reste servie.

Keycloak répond sur <http://localhost:8180> (`ARGOS_KEYCLOAK_PORT`), Argos sur le port `ARGOS_PORT`. Le royaume importé ([`deploiement/keycloak/argos-realm.json`](../../../deploiement/keycloak/argos-realm.json)) déclare les clients `argos-server`, `argos-ui` et `argos-mcp` et un seul compte, l'administrateur. Les adresses de retour, les origines et les adresses de fin de session de `argos-ui` sont exactes, sans joker : elles reprennent `ARGOS_PUBLIC_URL` (par défaut `http://localhost:` suivi de `ARGOS_PORT`) au moment de l'import, plus `http://127.0.0.1/argos/retour` et `app://argos` pour le client desktop. Le royaume n'est importé qu'une fois, au premier démarrage sur une base `keycloak` vide : changer ensuite `ARGOS_PUBLIC_URL`, `ARGOS_ADMIN_EMAIL` ou `ARGOS_ADMIN_MOT_DE_PASSE_INITIAL` ne modifie ni le compte ni le royaume, qui se gèrent alors dans la console ([Royaume déjà importé](#royaume-déjà-importé)).

Le royaume livré est durci avant toute ouverture (ACC-13) :

| Réglage | Valeur |
|---|---|
| Protection contre la force brute | blocage après 5 échecs, attente de 60 s qui croît à chaque série d'échecs, jusqu'à 15 min |
| Mot de passe | au moins 12 caractères, ni l'identifiant ni l'adresse e-mail, différent des 3 derniers |
| TLS (`sslRequired`) | `external` : le clair n'est accepté que depuis le réseau local et la machine elle-même |
| Mot de passe provisoire de l'administrateur | à changer à la première connexion (la politique s'applique au nouveau mot de passe) |
| Inscription libre | désactivée : l'administrateur crée les comptes ([Ajouter des utilisateurs](#ajouter-des-utilisateurs)) |

`node scripts/verifier-royaume.mjs` contrôle ces valeurs dans le fichier, et la CI l'exécute.

La base `keycloak` porte les comptes et leurs sujets OIDC, auxquels Argos rattache ses propres comptes : elle est sauvegardée avec celle d'Argos ([Sauvegarder](#4-sauvegarder)). Après une reprise, restaurez-la **avant le premier démarrage de Keycloak** ([Restaurer](#5-restaurer)) : Keycloak n'importe le royaume que s'il n'existe pas, et un royaume réimporté donnerait de nouveaux sujets à tous les comptes, que les comptes Argos ne retrouveraient plus.

### Keycloak existant

Sans profil `idp-local` (pas de `COMPOSE_PROFILES`) :

```bash
ARGOS_OIDC_URL=https://auth.exemple.fr/realms/argos
ARGOS_ADMIN_EMAIL=vous@exemple.fr
```

`ARGOS_OIDC_URL` est l'adresse du royaume ; `ARGOS_OIDC_ISSUER_PUBLIC` reste vide quand cette adresse est aussi celle que joint le navigateur. Le royaume déclare les clients de [`deploiement/keycloak/argos-realm.json`](../../../deploiement/keycloak/argos-realm.json), réglés comme dans [Royaume déjà importé](#royaume-déjà-importé) : `argos-server` (audience des jetons, `ARGOS_OIDC_CLIENT_ID` et `ARGOS_OIDC_AUDIENCE`), `argos-ui` (client public, code d'autorisation avec PKCE S256, adresse de retour `<ARGOS_PUBLIC_URL>/`) et, pour un assistant IA, `argos-mcp`. Le compte de `ARGOS_ADMIN_EMAIL` a une adresse e-mail vérifiée.

## Sur un PC (Windows, macOS, Linux)

Prérequis : Docker Desktop (ou Docker Engine avec le plugin Compose) et Git.

1. Récupérez le dépôt et créez `.env` :

   ```bash
   git clone <adresse-du-dépôt> argos-tech-platform
   cd argos-tech-platform
   cp .env.example .env
   ```

2. Dans `.env`, renseignez les quatre mots de passe de base, longs et distincts, puis le bloc du fournisseur d'identité ([Keycloak fourni](#keycloak-fourni-profil-idp-local) sur une machine vierge).
3. Construisez et démarrez :

   ```bash
   docker compose up -d --build
   docker compose ps          # attendre l'état « healthy » de chaque conteneur
   ```

   La première construction télécharge les images de base et les dépendances : comptez plusieurs minutes.
4. Connectez-vous ([Première connexion](#première-connexion)) sur <http://localhost:8080>.

Pour arrêter : `docker compose down` (les données restent dans le volume). Pour développer, ne lancez que la base (`docker compose up -d postgres`) et suivez la section « Démarrage local » du [README](../../../README.md).

Depuis un autre poste du réseau local, voir [Se connecter depuis un autre poste](#se-connecter-depuis-un-autre-poste) : seul le port 443 du proxy inversé est ouvert au pare-feu du PC ; Argos et Keycloak restent liés à `127.0.0.1` (`ARGOS_BIND`, `ARGOS_KEYCLOAK_BIND`).

Si le conteneur `argos` redémarre en boucle et que `docker compose logs argos` affiche `Failed to load config value of type class java.lang.String for: argos.ui.oidc.emetteur`, `ARGOS_OIDC_URL` manque dans `.env`.

## Première connexion

1. Ouvrez le portail (`ARGOS_PUBLIC_URL`, par défaut <http://localhost:8080>) et choisissez « Se connecter », puis encore « Se connecter » : le navigateur passe sur la page de connexion de Keycloak.
2. Identifiant : `ARGOS_ADMIN_EMAIL` ; mot de passe : `ARGOS_ADMIN_MOT_DE_PASSE_INITIAL`. Keycloak exige aussitôt un nouveau mot de passe (12 caractères au moins), puis le prénom et le nom du compte.
3. Le navigateur revient sur le portail, connecté : le nom du compte s'affiche dans la barre de navigation. Ce compte est l'administrateur plateforme.

## Ajouter des utilisateurs

L'inscription libre est désactivée et Argos n'envoie aucune invitation par e-mail ni ne crée de compte Keycloak ([`comptes-acces`](../../specifications/comptes-acces.md)). L'écran « Espaces » du portail crée un espace, invite par adresse et accepte une invitation. Seule l'étape 3 (compte Keycloak) se fait alors hors du portail. Les mêmes opérations passent aussi par l'API, avec un jeton d'accès obtenu par le flux d'appareil du client `argos-mcp`, déclaré par le royaume livré.

1. **Jeton d'accès** de la personne qui agit (RFC 8628) :

   ```bash
   KC=http://localhost:8180/realms/argos      # émetteur public
   API=http://localhost:8080/api/v1           # ARGOS_PUBLIC_URL + /api/v1
   curl -s -d client_id=argos-mcp -d scope=openid "$KC/protocol/openid-connect/auth/device"
   # Ouvrez verification_uri_complete dans un navigateur, connectez-vous et accordez l'accès, puis :
   curl -s -d client_id=argos-mcp -d grant_type=urn:ietf:params:oauth:grant-type:device_code \
        -d device_code=<device_code> "$KC/protocol/openid-connect/token"
   JETON=<access_token>
   ```

2. **Premier espace**, créé par l'administrateur plateforme, qui en devient administrateur :

   ```bash
   curl -s -X POST -H "Authorization: Bearer $JETON" -H 'Content-Type: application/json' \
        -d '{"nom":"Mon espace"}' "$API/espaces"          # la réponse donne l'identifiant de l'espace
   ```

3. **Compte Keycloak** de la personne : console de Keycloak (<http://localhost:8180/admin>, compte `ARGOS_KEYCLOAK_ADMIN`, par défaut `admin`, mot de passe `ARGOS_KEYCLOAK_ADMIN_MOT_DE_PASSE`) › royaume `argos` › **Utilisateurs** › **Créer** : adresse e-mail, prénom, nom, « E-mail vérifié » activé ; onglet **Identifiants** : mot de passe provisoire.
4. **Invitation**, par un administrateur de l'espace, avec le rôle `LECTEUR`, `CONTRIBUTEUR` ou `ADMINISTRATEUR` ; elle vaut 14 jours. Le serveur répond 409 si l'adresse a déjà une invitation en attente dans l'espace, si la personne en est membre, ou au-delà de 50 invitations en attente :

   ```bash
   curl -s -X POST -H "Authorization: Bearer $JETON" -H 'Content-Type: application/json' \
        -d '{"email":"bea@exemple.fr","role":"LECTEUR"}' "$API/espaces/<espace>/invitations"
   ```

5. **Acceptation**, par la personne invitée : elle obtient son propre jeton (étape 1, en changeant son mot de passe provisoire à la connexion), lit ses invitations (dans `items`), puis accepte :

   ```bash
   curl -s -H "Authorization: Bearer $JETON" "$API/invitations"
   curl -s -X POST -H "Authorization: Bearer $JETON" "$API/invitations/<invitation>/acceptation"
   ```

   L'espace figure ensuite dans `GET $API/espaces` et dans le portail. Une personne connectée sans invitation en attente voit l'écran « aucun compte ARGOS ».

## Se connecter depuis un autre poste

### Adresses de l'instance

Trois adresses distinctes coexistent, et chacune a une valeur par défaut pour l'installation locale :

| Adresse | Variable | Défaut | Qui la consomme |
|---|---|---|---|
| Adresse publique d'Argos, telle que l'ouvre le navigateur, sans « / » final | `ARGOS_PUBLIC_URL` | `http://localhost:` + `ARGOS_PORT` (8080) | adresse de retour, origine et fin de session du client `argos-ui` du royaume livré (à l'import) ; liens des e-mails |
| Émetteur public : le royaume tel que le joint le navigateur et que le portent les jetons | `ARGOS_OIDC_ISSUER_PUBLIC` (avec Keycloak fourni, `ARGOS_KEYCLOAK_PUBLIC_URL` + `/realms/argos`) | `ARGOS_OIDC_URL` | IHM (lecture au démarrage dans `GET /api/v1/system/info`), politique de sécurité du contenu, `KC_HOSTNAME` de Keycloak, client desktop |
| Adresse interne du royaume, pour le serveur | `ARGOS_OIDC_URL` | aucune (obligatoire) | validation des jetons par le serveur |

Depuis un **autre poste**, le portail web ne s'ouvre qu'en **HTTPS**. Le navigateur ne fournit le calcul cryptographique de la connexion (`crypto.subtle`, défi PKCE) que dans un contexte sécurisé : une page `https://`, ou une page servie par la machine elle-même (`localhost`, `127.0.0.1`). Ouvert à une adresse `http://` depuis un autre poste, le portail ne tente pas la connexion et affiche « Connexion impossible depuis une adresse non sécurisée » (fiche [`comptes-acces`](../../specifications/comptes-acces.md), ACC-16). L'accès en HTTP n'est pris en charge que depuis la machine hôte, aux adresses par défaut. HTTPS protège aussi le code d'autorisation et les jetons sur le réseau local et dans le VPN.

Argos et Keycloak sont alors publiés par le proxy inversé, seul point TLS, chacun sous son propre nom sur le port 443 : par exemple `argos.votre-domaine` pour Argos et `auth.votre-domaine` pour Keycloak ([HTTPS derrière le reverse proxy](#https-derrière-le-reverse-proxy)). Avec Keycloak fourni, réglez ces variables dans `.env` (remplacez `votre-domaine` par votre domaine), puis `docker compose up -d` :

```bash
ARGOS_PUBLIC_URL=https://argos.votre-domaine
ARGOS_KEYCLOAK_PUBLIC_URL=https://auth.votre-domaine
ARGOS_OIDC_ISSUER_PUBLIC=https://auth.votre-domaine/realms/argos
```

**Mise à niveau d'une installation ouverte au réseau** : Keycloak fourni lit les en-têtes `X-Forwarded-*` ([HTTPS derrière le reverse proxy](#https-derrière-le-reverse-proxy)). Si `.env` porte `ARGOS_KEYCLOAK_BIND=0.0.0.0` ou `ARGOS_BIND=0.0.0.0`, remettez `127.0.0.1` avant de mettre à jour Argos : un poste qui joindrait Keycloak sans passer par le proxy pourrait lui annoncer une fausse adresse.

`ARGOS_BIND` et `ARGOS_KEYCLOAK_BIND` gardent `127.0.0.1` : le proxy inversé tourne sur la même machine et joint Argos et Keycloak par `localhost` ; aucun port en clair n'est ouvert hors de la machine. `ARGOS_OIDC_URL` ne change pas : le serveur joint toujours Keycloak par le réseau du projet. `ARGOS_PUBLIC_URL` sert à l'import du royaume : sur une base `keycloak` vide, réglez-le avant le premier démarrage ; sur un royaume déjà importé, déclarez la nouvelle adresse dans la console ([Royaume déjà importé](#royaume-déjà-importé)). Le navigateur de la machine hôte utilise alors lui aussi `https://argos.votre-domaine` : l'émetteur public est le même pour tous les postes.

Le royaume livré est déjà durci ; ne l'ouvrez pas avant d'avoir vérifié qu'il l'est : `node scripts/verifier-royaume.mjs` sur le dépôt, ou, sur un royaume déjà importé, les réglages de [Royaume déjà importé](#royaume-déjà-importé).

Le client desktop de cet autre poste reçoit les mêmes adresses ([Client desktop](#client-desktop)).

### Royaume déjà importé

Keycloak n'importe le royaume qu'une fois : une installation existante garde ses anciens réglages. Le [guide pas à pas](durcir-royaume-keycloak.md) détaille chaque écran, captures à l'appui. Dans la console d'administration (royaume `argos`) :

1. Clients › `argos-ui` : adresses de redirection valides = `<ARGOS_PUBLIC_URL>/` (et `http://127.0.0.1/argos/retour` pour le client desktop), origines web autorisées = `<ARGOS_PUBLIC_URL>` et `app://argos`, adresses de redirection après déconnexion = `<ARGOS_PUBLIC_URL>/`, sans joker.
2. Paramètres du royaume › Défenses de sécurité › Détection des attaques par force brute : activée, 5 échecs, attente de 60 s, attente maximale de 15 min, blocage temporaire.
3. Authentification › Politiques › Politique de mot de passe : longueur minimale 12, pas le nom d'utilisateur, pas l'e-mail, historique de 3.
4. Paramètres du royaume › Général › SSL requis : « Requêtes externes » ; un royaume réglé sur « Toutes les requêtes » garde ce réglage.
5. Utilisateurs › le compte `ARGOS_ADMIN_EMAIL`, s'il emploie encore `ARGOS_ADMIN_MOT_DE_PASSE_INITIAL` : action requise « Mettre à jour le mot de passe ».

### HTTPS derrière le reverse proxy

Le reverse proxy de DSM (Panneau de configuration › Portail de connexion › Avancé › **Proxy inversé**) termine TLS, avec deux règles :

| Règle | Source | Destination |
|---|---|---|
| Argos | `https://argos.votre-domaine`, port 443 | `http://localhost:8080` (`ARGOS_PORT`) |
| Keycloak | `https://auth.votre-domaine`, port 443 | `http://localhost:8180` (`ARGOS_KEYCLOAK_PORT`) |

Le proxy transmet à Keycloak les en-têtes `X-Forwarded-For`, `X-Forwarded-Proto` et `X-Forwarded-Host` ; Keycloak fourni les lit (`KC_PROXY_HEADERS=xforwarded` dans `compose.yaml`) et juge « SSL requis » sur l'adresse du poste. Ces en-têtes ne sont dignes de confiance que si seul le proxy joint Keycloak : `ARGOS_KEYCLOAK_BIND` reste à `127.0.0.1`, faute de quoi un poste du réseau pourrait se faire passer pour une autre adresse. La règle Keycloak **écrase** `X-Forwarded-For` par l'adresse du client au lieu de compléter une valeur reçue, et pose elle-même `X-Forwarded-Proto` et `X-Forwarded-Host` : Keycloak retient l'adresse que lui donne l'en-tête, et un en-tête envoyé par le poste ne doit pas lui parvenir ([guide du proxy inversé de Keycloak](https://www.keycloak.org/server/reverseproxy)). **À vérifier sur votre NAS** : la manière dont le proxy inversé de DSM remplit ces en-têtes ; s'il complète `X-Forwarded-For` ou ne pose pas ces en-têtes, réglez-les dans les en-têtes personnalisés de la règle Keycloak. Keycloak construit les adresses qu'il donne au navigateur et l'émetteur des jetons à partir de `ARGOS_KEYCLOAK_PUBLIC_URL` (`KC_HOSTNAME` dans `compose.yaml`) : cette variable et `ARGOS_OIDC_ISSUER_PUBLIC` reprennent le nom de la règle Keycloak. Sur un PC, un proxy inversé équivalent porte les deux mêmes règles.

Un seul certificat couvre les deux noms (Panneau de configuration › Sécurité › Certificat), attribué aux deux règles :

- nom de domaine joignable depuis Internet : certificat Let's Encrypt de DSM ;
- accès par le **VPN** ou le réseau local seulement : les deux noms sont déclarés dans le DNS public de votre domaine et pointent vers l'adresse privée de la machine (par exemple `192.168.1.20`) ; le certificat Let's Encrypt s'obtient par le défi DNS (DNS-01), qui prouve la maîtrise du domaine par un enregistrement TXT sans exposer la machine à Internet ([types de défis de Let's Encrypt](https://letsencrypt.org/docs/challenge-types/)). Le client ACME qui le demande pilote l'API de votre fournisseur DNS ; le certificat obtenu s'importe dans DSM (Sécurité › Certificat › Ajouter › Importer) et se renouvelle avant son expiration. Les postes reconnaissent ce certificat sans rien installer.

**À vérifier sur votre NAS** : si l'assistant Let's Encrypt de DSM propose le défi DNS pour votre fournisseur, il remplace le client ACME externe.

Le reverse proxy ajoute l'en-tête `Strict-Transport-Security` (Panneau de configuration › Portail de connexion › Avancé › Proxy inversé › en-têtes personnalisés), qu'Argos ne pose pas. Dans `.env`, `ARGOS_PUBLIC_URL`, `ARGOS_KEYCLOAK_PUBLIC_URL` et `ARGOS_OIDC_ISSUER_PUBLIC` prennent des adresses `https://`. Une fois le passage en HTTPS vérifié, passez « SSL requis » du royaume à « Toutes les requêtes » (`sslRequired: all` dans la console ou dans `argos-realm.json` avant un premier import) : Keycloak refuse alors tout accès en clair, y compris depuis le réseau local.

Ordre de mise en service : durcir avant d'exposer. Le royaume durci (force brute, politique de mot de passe, TLS) est en place avant de publier Keycloak par le proxy inversé ; Keycloak lui-même reste lié à `127.0.0.1` (`ARGOS_KEYCLOAK_BIND`).

## Sur le Synology DS1522+

Prérequis : DSM 7.2 ou plus récent, paquet **Container Manager** installé depuis le Centre de paquets.

### 1. Copier le projet et préparer `.env`

Créez le dossier partagé `docker` s'il n'existe pas, puis copiez le dépôt dans `/volume1/docker/argos` (File Station, partage réseau ou `git clone` en SSH).

Dans ce dossier, copiez `.env.example` en `.env` et renseignez :

- les quatre mots de passe de base (`ARGOS_DB_ADMIN_PASSWORD`, `ARGOS_DB_OWNER_PASSWORD`, `ARGOS_DB_PASSWORD`, `ARGOS_KEYCLOAK_DB_PASSWORD`), longs et distincts ;
- le fournisseur d'identité : le bloc [Keycloak fourni](#keycloak-fourni-profil-idp-local), avec `COMPOSE_PROFILES=idp-local`, ou le bloc [Keycloak existant](#keycloak-existant) ;
- les adresses HTTPS d'Argos et de Keycloak, pour se connecter depuis les autres postes : le bloc de [Se connecter depuis un autre poste](#se-connecter-depuis-un-autre-poste).

### 2. Créer le projet dans Container Manager

1. Container Manager › **Projet** › **Créer**.
2. Nom : `argos` ; chemin : `/volume1/docker/argos` ; source : utiliser le `compose.yaml` existant.
3. Lancez la création : les images `argos` et `argos-keycloak` sont construites sur le NAS, puis `postgres`, `keycloak` et `argos` démarrent.

La première construction télécharge les images de base et les dépendances : comptez plusieurs minutes. Elle peut aussi se faire en SSH, dans `/volume1/docker/argos` : `sudo docker compose up -d --build`.

**À vérifier sur votre NAS** : si Container Manager refuse de construire l'image, ou ne démarre pas le conteneur `keycloak` malgré `COMPOSE_PROFILES`, construisez et démarrez en SSH avec la commande ci-dessus, puis gérez le projet depuis Container Manager.

### 3. Accéder à Argos

| Usage | Réglage |
|---|---|
| Sur le NAS lui-même | <http://localhost:8080>, adresses par défaut de `.env` |
| Depuis le réseau local | les deux règles du proxy inversé et le certificat de [HTTPS derrière le reverse proxy](#https-derrière-le-reverse-proxy), les adresses `https://` dans `.env` ([Se connecter depuis un autre poste](#se-connecter-depuis-un-autre-poste)), puis <https://argos.votre-domaine> |
| À distance (recommandé) | VPN Server de DSM (ou WireGuard), puis la même adresse HTTPS que sur le réseau local ; certificat Let's Encrypt obtenu par le défi DNS, les deux noms pointant vers l'adresse privée du NAS |
| Nom de domaine joignable depuis Internet | les mêmes règles et le certificat Let's Encrypt de DSM ; royaume durci et « SSL requis » à « Toutes les requêtes » avant l'ouverture |

Argos et Keycloak n'écoutent que sur le NAS lui-même (`ARGOS_BIND=127.0.0.1`, `ARGOS_KEYCLOAK_BIND=127.0.0.1`) : seul le proxy inversé les publie, en HTTPS. N'ouvrez pas les ports 8080 et 8180, ni sur le réseau local ni sur votre box : un portail ouvert en `http://` depuis un autre poste refuse la connexion (ACC-16). L'accès distant passe par le VPN, ou par le reverse proxy en HTTPS une fois le royaume durci et `sslRequired` passé à « Toutes les requêtes ».

Connectez-vous ensuite selon [Première connexion](#première-connexion), puis ajoutez les utilisateurs ([Ajouter des utilisateurs](#ajouter-des-utilisateurs)), en remplaçant `http://localhost:8080` par `https://argos.votre-domaine` et `http://localhost:8180` par `https://auth.votre-domaine`.

### 4. Sauvegarder

Le script [`scripts/sauvegarder-base.sh`](../../../scripts/sauvegarder-base.sh) exporte, dans `sauvegardes/` (`ARGOS_BACKUP_DIR`), la base `argos` et, si elle existe, la base `keycloak` : une archive compressée et chiffrée par base, de même horodatage (`argos-AAAAMMJJ-HHMMSS.sql.gz.age`, `keycloak-AAAAMMJJ-HHMMSS.sql.gz.age`), accompagnée de sa somme SHA-256 (`….sql.gz.age.sha256`).

- Chaque export est chiffré par [age](https://age-encryption.org) vers la clé publique `ARGOS_BACKUP_CLE_PUBLIQUE`, dans le tube, avant d'être écrit : le NAS ne détient aucune archive en clair ni la clé qui les ouvre. Sans clé publique, le script s'arrête avant tout export.
- Le flux en clair est vérifié au passage (intégrité, export allé à son terme) avant que l'archive chiffrée soit conservée ; en cas d'échec, le script sort avec un code non nul en nommant la base, sans laisser d'archive invalide. La somme SHA-256 permet de vérifier une copie sans la clé : `sha256sum -c argos-AAAAMMJJ-HHMMSS.sql.gz.age.sha256`.
- Les 14 dernières archives de chaque base sont gardées (`ARGOS_BACKUP_KEEP`), archives chiffrées et anciennes archives en clair comptées ensemble ; les plus anciennes ne sont supprimées qu'après une sauvegarde complète réussie : une suite d'échecs ne fait disparaître aucune bonne sauvegarde.
- Les archives en clair écrites avant la mise en place du chiffrement (`….sql.gz`) ne sont pas réécrites : elles disparaissent par la rotation, au plus tard 14 sauvegardes après la mise à jour, et restent restaurables sans clé jusque-là.
- Archives en 0600 et dossier en 0700 : lisibles par le seul compte qui exécute le script.
- Les deux bases sont exportées l'une après l'autre : un compte créé pendant la sauvegarde peut manquer dans l'une des deux archives.

#### Clé de chiffrement

age (licence BSD-3-Clause, gratuit) tourne dans le conteneur du service `age` de `compose.yaml` : image `argos-age` construite depuis [`deploiement/age/Dockerfile`](../../../deploiement/age/Dockerfile), paquet `age` du dépôt Alpine (version 1.4.0 avec Alpine 3.25), sans réseau et jamais démarré par `docker compose up` (profil `outils`). Le script la construit au premier usage ; pour la construire à l'avance, ou la reconstruire après une mise à jour :

```bash
sudo docker compose --profile outils build age
```

Générez la paire de clés une fois, **hors du NAS** (sur le poste de l'exploitant), depuis une copie du dépôt munie d'un `.env` qui renseigne les quatre mots de passe de base (`ARGOS_DB_ADMIN_PASSWORD`, `ARGOS_DB_OWNER_PASSWORD`, `ARGOS_DB_PASSWORD`, `ARGOS_KEYCLOAK_DB_PASSWORD`). Compose les exige même pour le seul service `age`, qui n'en reçoit aucun : sans eux, il refuse la commande et le fichier de clé reste vide. Sur un poste qui n'héberge pas Argos, des valeurs quelconques non vides suffisent.

```bash
docker compose run --rm -T --entrypoint age-keygen age > argos-sauvegardes.age-key
grep '^# public key:' argos-sauvegardes.age-key    # clé publique « age1… »
```

`age-keygen` 1.4.0 produit une paire post-quantique : la clé publique commence par « age1pq1… » et est bien plus longue qu'une clé X25519, ce que `ARGOS_BACKUP_CLE_PUBLIQUE` et le script de sauvegarde acceptent. Une clé X25519 « age1… » générée avec une version antérieure reste utilisable pour chiffrer et déchiffrer ; `age` écrit alors sur sa sortie d'erreur un avertissement sur le risque d'un déchiffrement futur par un ordinateur quantique, sans effet sur le code de sortie ni sur l'archive.

- Copiez la clé publique dans `ARGOS_BACKUP_CLE_PUBLIQUE` du `.env` du NAS.
- Gardez `argos-sauvegardes.age-key` (la clé privée) hors du NAS, en au moins deux exemplaires (gestionnaire de mots de passe, clé USB rangée à part) : **sans elle, aucune sauvegarde ne se restaure**. Ne la copiez ni dans le `.env`, ni dans `sauvegardes/`, ni dans la destination d'Hyper Backup.

Planification sur le NAS :

1. Panneau de configuration › **Planificateur de tâches** › Créer › Tâche planifiée › Script défini par l'utilisateur.
2. Utilisateur : `root` ; planification : tous les jours, la nuit ; Paramètres de tâche › **Envoyer les détails d'exécution par e-mail**, en ne gardant que les exécutions terminées anormalement : un code de sortie non nul signale l'échec.
3. Script : `sh /volume1/docker/argos/scripts/sauvegarder-base.sh`
4. Copiez ensuite `/volume1/docker/argos/sauvegardes` hors du NAS avec **Hyper Backup** (disque USB ou stockage distant).

### 5. Restaurer

Le script [`scripts/restaurer-base.sh`](../../../scripts/restaurer-base.sh) restaure les deux bases d'une même sauvegarde. Il **remplace** leur contenu : sauvegardez d'abord l'état courant (`sh scripts/sauvegarder-base.sh`), même dégradé.

```bash
ls sauvegardes/                                   # choisir l'horodatage, par exemple 20261124-031500
sh scripts/restaurer-base.sh 20261124-031500 /chemin/vers/argos-sauvegardes.age-key
docker compose --profile idp-local up -d --wait keycloak   # avec Keycloak fourni
docker compose up -d argos
```

La clé privée est donnée en second argument, le temps de la restauration (clé USB branchée, fichier copié puis effacé) : le script la monte en lecture seule dans le conteneur `age` et ne la lit jamais dans le `.env`. Une ancienne archive en clair (`….sql.gz`) se restaure sans clé. Sans clé, ou avec une autre clé, le script s'arrête avant d'arrêter quoi que ce soit.

Le script vérifie les archives (déchiffrement complet compris), arrête Argos et Keycloak, démarre PostgreSQL, puis, pour chaque base : la recrée vide avec son propriétaire et ses droits, la recharge dans une seule transaction sous ce propriétaire et s'arrête à la première erreur (code non nul, base nommée, transaction annulée). Sans archive `keycloak` pour cet horodatage, la base `keycloak` reste en l'état. Argos et Keycloak restent arrêtés : démarrez Keycloak, puis Argos, une fois la restauration terminée. Argos applique au démarrage les migrations postérieures à la sauvegarde.

La procédure se rejoue sur une instance vierge (volume supprimé puis recréé par `docker compose up -d postgres`) comme sur une base en service ; elle est exercée par [`scripts/essai-sauvegarde-restauration.sh`](../../../scripts/essai-sauvegarde-restauration.sh) et par l'exercice R-6 de [`recette-poste.md`](../../project/validation/recette-poste.md).

### 6. Mettre à jour

```bash
cd /volume1/docker/argos
git pull
sudo docker compose up -d --build
```

Les migrations de base s'appliquent au démarrage d'Argos. Faites une sauvegarde avant chaque mise à jour.

La version majeure de PostgreSQL est épinglée dans `compose.yaml` (`postgres:18`) : une mise à jour ne la change pas. Si le service `postgres` reste arrêté avec le message « Démarrage refusé : le volume contient des données PostgreSQL… », l'image ne correspond plus aux données du volume : suivez [Monter de version majeure de PostgreSQL](#monter-de-version-majeure-de-postgresql), ou revenez à l'image nommée par le message.

Points d'attention de la mise à jour :

- **Première purge** : au premier passage de la purge de conservation (`ARGOS_CONSERVATION_CRON`, 04:45), les versions d'avis anciennes et les impacts résolus par le système depuis plus d'un an, ainsi que les résumés et les alertes annulées de plus de six mois, sont supprimés par lots. Seule une sauvegarde les restitue. Mesure du 2026-12-01 sur 520 150 impacts dont 450 000 résolus par le système depuis plus d'un an : 450 000 impacts supprimés en 8,0 s, 3 000 versions d'avis en 7,8 s, 15,9 s au total ; les impacts écartés par un utilisateur (50 000) sont conservés ([rapport](../../../e2e/resultats/performance/premiere-purge-2026-12-01.json)).
- **Contrat de l'API** : `GET /api/v1/radar/espaces/{espaceId}/dettes`, `…/standards/historique`, `…/suggestions` (et la réponse d'une décision sur une suggestion) ainsi que `GET /api/v1/me/watch` et `GET /api/v1/reglementaire/calendrier` (paramètres `page` et `size`, 50 par défaut, 200 au plus) rendent une page `{items, page, size, total}`, jamais un tableau. Un client tiers de ces opérations lit `items` et parcourt les pages par `page` et `size`. La création d'un abonnement d'équipe répond 404 à un non-membre de l'espace.
- **Invitations** : `GET /api/v1/espaces/{espaceId}/invitations` et `GET /api/v1/invitations` rendent une page `{items, page, size, total}` (50 par défaut, 200 au plus), comme les autres listes. Le client desktop les lit à partir de la version 0.4.0. Un client tiers lit `items` et parcourt les pages par `page` et `size`. L'outil MCP `check_dependency` rend au plus 50 failles et ajoute à sa réponse `totalFailles` et `tronquee` ; un client qui ignore les champs inconnus n'est pas touché.
- **Adresses des sources externes** : le serveur refuse de démarrer quand l'adresse de TMDB (`argos.entites.tmdb.url`), de MusicBrainz (`argos.entites.musicbrainz.url`) ou de France Travail (`argos.emploi.francetravail.url`, `argos.emploi.francetravail.url-jeton`) n'est pas en https ; http n'est admis que vers `localhost`, `127.0.0.1` et `[::1]`. Le démarrage est aussi refusé par un contact MusicBrainz (`ARGOS_ENTITES_MUSICBRAINZ_CONTACT`) qui contient une parenthèse ou un caractère de contrôle, et par une liste de ressources France Travail (`ARGOS_EMPLOI_FRANCETRAVAIL_RESSOURCES`) qui nomme un indicateur inconnu ou un chemin non admis. Le journal du démarrage nomme la propriété. Les adresses livrées sont en https ; avant la mise à jour, vérifier dans le `.env` de l'instance ces deux variables et toute adresse de source réglée à la main.
- **Texte réduit des avis** (migration V37) : au premier passage de la tâche `signal-reprise-textes` (toutes les heures), le texte de la source de chaque avis déjà collecté est analysé une fois et enregistré, par lots de 500. « Ma veille » reste complète pendant la reprise : un avis pas encore repris est analysé à la consultation.
- **Client desktop** : les versions publiées sont les 0.1.0, 0.2.1, 0.3.0 et 0.4.0. À partir de la 0.2.1, le client lit les pages `{items, page, size, total}` ; la 0.1.0 ne les lit pas, et sa vue radar ne s'affiche pas. La 0.4.0 contient les écrans « Espaces et membres », « Réglementaire » et « Sources officielles » : l'installer en même temps que le serveur.
- **Corrélation différée** (migration V30) : le serveur garde les signaux à corréler dans une file persistante. Une
  version du serveur antérieure à la migration V30 corrèle pendant la synchronisation, sans file : un signal dont la
  corrélation est en cours à l'arrêt de cette version n'est corrélé qu'à sa prochaine modification. Arrêter cette version
  en dehors d'une synchronisation réduit ce risque.

## Lire les journaux et les métriques

Choix d'observabilité : [ADR-0036](../../project/history/adr/0036-pile-observabilite-serveur.md) ; exigences EXP-13 à EXP-15 de la fiche [`exploitation-plateforme`](../../specifications/exploitation-plateforme.md).

**Journaux.** Argos écrit une ligne JSON par événement : `timestamp`, `level`, `loggerName`, `message`, `mdc` (identifiant de corrélation `correlation`, nom de la tâche planifiée `tache`) et, pour une erreur, `exception` (type, message, pile, causes). Tous les événements d'une requête portent le même identifiant, renvoyé au client dans l'en-tête `X-Request-Id` :

```bash
sudo docker compose logs argos | grep '"level":"ERROR"'
sudo docker compose logs argos | grep '"correlation":"<identifiant>"'
sudo docker compose logs argos | grep '"tache":"signal-synchronisation-sources"'
```

Aucun jeton, mot de passe ni adresse e-mail n'est journalisé ; un jeton cité par un message est remplacé par `[jeton masqué]`.

**État de santé.** `http://localhost:8080/q/health/ready` et `/q/health/live` sont publics et ne disent que `UP` ou `DOWN` : `ready` répond 200 tant que la base est joignable, 503 sinon. Le détail d'exploitation est servi par `http://localhost:8080/q/health/group/exploitation`, réservé comme les métriques à l'administrateur plateforme (401 anonyme, 403 autre compte). Ses contrôles `tache-<identité>` (une par tâche active : `a-l-heure`, `jamais-executee`, `en-echec` ou `en-retard`, après deux intervalles sans exécution), `sources-avis`, `envoi-alertes` et `passerelle-ia` restent `UP` et décrivent un état dégradé dans leurs données.

**Métriques.** `http://localhost:8080/q/metrics`, au format Prometheus, est réservé à l'administrateur plateforme (compte `ARGOS_ADMIN_EMAIL`) : il se lit avec son jeton OIDC, par exemple `curl -H "Authorization: Bearer <jeton>" http://localhost:8080/q/metrics`. Un appel anonyme reçoit 401, un autre compte 403. Les métriques d'Argos commencent par `argos_` (exécutions et durée des tâches, sources par état, file d'envoi des alertes, appels IA) ; HTTP, JVM et pool de connexions s'y ajoutent. Aucun collecteur n'est fourni.

## Passer aux comptes de base distincts

Un volume PostgreSQL créé avant [SEC-0055](../../architecture/adr/SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md) n'a qu'un compte, `argos`, superutilisateur de l'instance, que PostgreSQL ne permet pas de rétrograder ; les scripts d'initialisation ne s'exécutent que sur un volume neuf. La migration passe donc par une sauvegarde, un volume neuf et une restauration ; l'ancien volume est copié pour le retour arrière. Commandes en SSH sur le NAS (préfixe `sudo`) ou sur le PC, dans le dossier du déploiement ; `argos` est le nom du projet Compose.

1. Récupérez la nouvelle version (`git pull`) **sans redémarrer** les conteneurs, et gardez une copie de l'ancien `.env`.
2. Dans `.env` : supprimez la ligne `ARGOS_DB_USER=argos` (le compte `argos` devient le propriétaire, `ARGOS_DB_OWNER`), puis ajoutez les quatre mots de passe de base ([`.env.example`](../../../.env.example)) et la clé publique de chiffrement des sauvegardes `ARGOS_BACKUP_CLE_PUBLIQUE` ([Clé de chiffrement](#clé-de-chiffrement)), sans laquelle le script de sauvegarde de l'étape 3 s'arrête avant tout export.
3. Sauvegardez avec le nouveau script, qui s'exécute dans le conteneur en service : `sh scripts/sauvegarder-base.sh`. Notez l'horodatage affiché ; avec le profil `idp-local`, vérifiez que l'archive `keycloak` existe.
4. Arrêtez la pile et copiez l'ancien volume :

   ```bash
   docker compose --profile idp-local down
   docker volume create argos_argos-pgdata-avant-comptes
   docker run --rm -v argos_argos-pgdata:/source:ro -v argos_argos-pgdata-avant-comptes:/copie postgres:18 \
     sh -c 'cp -a /source/. /copie/'
   docker volume rm argos_argos-pgdata
   ```

5. Créez l'instance neuve, puis restaurez : `docker compose up -d --wait postgres`, puis `sh scripts/restaurer-base.sh <horodatage> /chemin/vers/argos-sauvegardes.age-key`.
6. Démarrez Argos : avec Keycloak fourni, `docker compose --profile idp-local up -d --wait keycloak`, puis `docker compose --profile idp-local up -d --build` ; avec un fournisseur d'identité existant, `docker compose up -d --build`. Au démarrage, Argos applique sous le propriétaire la migration des droits du rôle de connexion (V22).
7. Connectez-vous : votre mot de passe Keycloak et vos espaces sont ceux d'avant la migration. Supprimez la copie de l'ancien volume une fois l'installation vérifiée (`docker volume rm argos_argos-pgdata-avant-comptes`).

Retour arrière : `docker compose --profile idp-local down`, `docker volume rm argos_argos-pgdata`, recréez `argos_argos-pgdata` et recopiez-y la copie (même commande `docker run`, source et destination inversées), remettez l'ancien `.env` et la version précédente du dépôt (`git checkout <révision>`), puis, avec Keycloak fourni, `docker compose --profile idp-local up -d --build` ; sinon, `docker compose up -d --build`.

## Monter de version majeure de PostgreSQL

À partir de PostgreSQL 18, l'image range ses données dans un dossier propre à sa version majeure (`/var/lib/postgresql/<majeure>/docker` dans le volume `argos-pgdata`) : une autre version majeure ne voit pas les données de la précédente. Le service `postgres` démarre donc par une garde ([`verifier-version-donnees.sh`](../../../deploiement/postgres/verifier-version-donnees.sh)) qui refuse de démarrer, sans rien créer ni modifier, quand le volume ne porte que les données d'une autre version majeure ; Argos et Keycloak, qui attendent PostgreSQL, restent alors arrêtés (EXP-27).

La version épinglée est la même dans `compose.yaml`, dans `e2e/compose.yaml` et pour les tests du serveur (`quarkus.datasource.devservices.image-name` dans `application.properties`) ; `node scripts/verifier-configuration.mjs` refuse un écart. Renovate ne propose pas de nouvelle version majeure : la montée se décide et suit la procédure ci-dessous, par sauvegarde, volume neuf et restauration, le format des sauvegardes étant lisible d'une version majeure à l'autre. PostgreSQL 18 est maintenu jusqu'en novembre 2030 ([politique de versions](https://www.postgresql.org/support/versioning/)).

Commandes en SSH sur le NAS (préfixe `sudo`) ou sur le PC, dans le dossier du déploiement ; `argos` est le nom du projet Compose, `<ancienne>` et `<nouvelle>` les versions majeures.

1. Sauvegardez sous l'ancienne version, pile en service : `sh scripts/sauvegarder-base.sh`. Notez l'horodatage affiché ; avec le profil `idp-local`, vérifiez que l'archive `keycloak` existe. Gardez la clé privée de [Clé de chiffrement](#clé-de-chiffrement) à portée.
2. Arrêtez la pile et copiez l'ancien volume pour le retour arrière :

   ```bash
   docker compose --profile idp-local down
   docker volume create argos_argos-pgdata-avant-montee
   docker run --rm -v argos_argos-pgdata:/source:ro -v argos_argos-pgdata-avant-montee:/copie postgres:<ancienne>      sh -c 'cp -a /source/. /copie/'
   docker volume rm argos_argos-pgdata
   ```

3. Passez à la nouvelle image : `image: postgres:<nouvelle>` dans `compose.yaml` (version du dépôt qui l'apporte, ou modification locale), puis `docker compose pull postgres`.
4. Créez l'instance neuve, puis restaurez : `docker compose up -d --wait postgres`, puis `sh scripts/restaurer-base.sh <horodatage> /chemin/vers/argos-sauvegardes.age-key`.
5. Démarrez Argos : avec Keycloak fourni, `docker compose --profile idp-local up -d --wait keycloak`, puis `docker compose --profile idp-local up -d` ; avec un fournisseur d'identité existant, `docker compose up -d`.
6. Vérifiez : connexion avec votre mot de passe Keycloak, espaces et projets retrouvés, `docker compose ps` sans service en échec. Faites une première sauvegarde sous la nouvelle version, puis supprimez la copie (`docker volume rm argos_argos-pgdata-avant-montee`) une fois l'installation vérifiée.

Retour arrière : `docker compose --profile idp-local down`, `docker volume rm argos_argos-pgdata`, recréez `argos_argos-pgdata` et recopiez-y la copie (même commande `docker run`, source et destination inversées), remettez `image: postgres:<ancienne>`, puis, avec Keycloak fourni, `docker compose --profile idp-local up -d` ; sinon, `docker compose up -d`.

L'exercice R-6c de [`recette-poste.md`](../../project/validation/recette-poste.md) rejoue cette procédure sur une pile isolée.

## Client desktop

Le client desktop (ARCH-0061) emballe l'IHM et se connecte à un serveur Argos. Il a besoin de deux adresses, lues à l'exécution par le client puis transmises à l'IHM qu'il embarque : l'IHM du desktop n'utilise aucune adresse fixée à son build ([ARCH-0061](../../architecture/adr/ARCH-0061-client-desktop-electron.md)). Pour chaque adresse, le client retient la première source renseignée :

| Réglage | 1. Variable du poste | 2. Emballage (`package.json` emballé) | 3. Réglage conservé sur le poste | Valeur attendue |
|---|---|---|---|---|
| Adresse du serveur | `ARGOS_API_URL` | `argos.apiUrl` | `apiUrl` de `reglages-poste.json` | `ARGOS_PUBLIC_URL` du serveur |
| Émetteur OIDC | `ARGOS_OIDC_URL` | `argos.oidcUrl` | `oidcUrl` de `reglages-poste.json` | `ARGOS_OIDC_ISSUER_PUBLIC` du serveur (son émetteur public) |

Sans aucune de ces sources, le client vise `http://localhost:8080` et `http://localhost:8180/realms/argos`, les valeurs par défaut de Keycloak fourni sur le même poste ; c'est le cas d'un installeur publié installé tel quel. Une valeur qui n'est pas une URL `http` ou `https` est ignorée et signalée dans le journal du client, qui consigne au démarrage l'adresse retenue et sa source. Sur le poste, `ARGOS_OIDC_URL` désigne l'émetteur public, que le client joint depuis le poste : ce n'est pas l'adresse interne que le serveur reçoit sous le même nom.

Le client n'ouvre dans le navigateur du système qu'une adresse `https`, ou `http` sans identifiants d'hôte exactement `localhost`, `127.0.0.1` ou `[::1]` (NOT-10) : un émetteur OIDC en `http` sur une autre adresse (un Keycloak du réseau local en clair, par exemple) ne permet pas la connexion du client, qui affiche un message de refus. Publier l'émetteur en `https` ([HTTPS derrière le reverse proxy](#https-derrière-le-reverse-proxy)).

Les adresses d'un emballage sont recopiées dans `reglages-poste.json` (dossier des données de l'application) au premier démarrage : un poste emballé pour un serveur garde ce serveur après l'installation d'une version publiée, emballée sans adresse. La même adresse sert aux appels de l'IHM et à la politique de sécurité du contenu du client, qui n'autorise que ce serveur et cet émetteur. L'émetteur doit être exactement celui du serveur : l'IHM lit l'émetteur dans la réponse publique du serveur, et le client n'ouvre dans le navigateur du système que l'adresse d'autorisation de son émetteur. Un écart bloque la connexion.

Pour un serveur sur une autre adresse que `http://localhost:8080`, par exemple le NAS publié en `https://argos.votre-domaine` (mêmes valeurs que dans [Se connecter depuis un autre poste](#se-connecter-depuis-un-autre-poste)), deux façons de faire :

- sur un poste où le client est déjà installé, définir les variables du poste `ARGOS_API_URL=https://argos.votre-domaine` et `ARGOS_OIDC_URL=https://auth.votre-domaine/realms/argos` ;
- pour un parc, emballer le client avec ces adresses, sur le poste de construction :

```powershell
npm --prefix argos-ui ci
npm --prefix argos-desktop ci
npm --prefix argos-desktop run dist -- '-c.extraMetadata.argos.apiUrl=https://argos.votre-domaine' '-c.extraMetadata.argos.oidcUrl=https://auth.votre-domaine/realms/argos'
```

Le client desktop se connecte par l'interface de bouclage ([SEC-0057](../../architecture/adr/SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md)) : le client `argos-ui` du royaume accepte `http://127.0.0.1/argos/retour` et l'origine `app://argos`, déjà déclarées par le royaume livré ([Royaume déjà importé](#royaume-déjà-importé) pour un royaume existant). Changer d'émetteur côté serveur demande de modifier `.env` et de redémarrer `argos`, sans reconstruire l'image ; le client desktop, lui, reçoit la nouvelle adresse par `ARGOS_OIDC_URL` ou par un nouvel emballage.

L'installateur est écrit dans `argos-desktop/release/` ; `"ARGOS-Setup-<version>.exe" /S` l'installe sans interface dans le profil de l'utilisateur. Le [README du client](../../../argos-desktop/README.md) résume ses commandes et ses réglages.

### Distribution et mise à jour

Décisions du porteur du projet du 2026-11-27 ([ARCH-0061](../../architecture/adr/ARCH-0061-client-desktop-electron.md)), dont les décisions sur la signature et sur la mise à jour sont remplacées par celles du 2026-11-29 ([ARCH-0061](../../architecture/adr/ARCH-0061-client-desktop-electron.md)) :

- une étiquette `desktop-v<version>`, égale à la version de `argos-desktop/package.json` et posée sur un commit de `main`, déclenche le workflow « Publication du client desktop ». Il rejoue les vérifications du desktop et de l'IHM et `npm audit` au seuil de l'intégration continue, construit sans droit d'écriture l'installeur Windows (`ARGOS-Setup-<version>.exe`) et l'AppImage Linux (`ARGOS-<version>.AppImage`), puis, après approbation du mainteneur dans l'environnement GitHub `publication-desktop`, dépose dans une release de même étiquette les installeurs, leurs fichiers `latest.yml` et `latest-linux.yml`, leurs empreintes SHA-256 (`SHA256SUMS-*.txt`) et une attestation de provenance, et la publie comme dernière version. Une étiquette hors de `main`, une vérification en échec ou une approbation refusée n'en publie aucune ;
- le client installé cherche une version plus récente au démarrage, sous Windows et Linux. Il ne la télécharge ni ne l'installe : il l'annonce par une notification qui ouvre la page de la release dans le navigateur. `ARGOS_MISE_A_JOUR=off` désactive la recherche ; sous macOS, aucune version n'est recherchée ;
- restriction d'usage : les installeurs ne sont pas signés, aucun certificat de signature de code n'est acquis. Windows SmartScreen avertit à l'installation (« Windows a protégé votre ordinateur ») ; avant de passer outre, vérifier l'origine du fichier téléchargé par `gh attestation verify <fichier> --repo FTurleque/argos-tech-platform`, puis son contenu par l'empreinte SHA-256 publiée. Les notes de chaque release rappellent la commande ;
- l'installeur livre, dans ses ressources (`resources/licences/THIRD-PARTY-npm.txt`), l'avis des dépendances npm de l'IHM et du client avec leurs textes de licence ; Electron y ajoute ses propres avis (`LICENSE.electron.txt`, `LICENSES.chromium.html`).

Les recettes à dérouler avec cette installation sont dans [`recette-poste.md`](../../project/validation/recette-poste.md).

## Réglages (`.env`)

[`.env.example`](../../../.env.example) liste toutes les variables lues par Argos ou par `compose.yaml`, réglages facultatifs commentés avec leur défaut. Le contrôle [`scripts/verifier-configuration.mjs`](../../../scripts/verifier-configuration.mjs), exécuté par l'intégration continue, échoue si une variable lue par le serveur en production n'est pas transmise au conteneur `argos` ou manque au modèle, si une variable interpolée par `compose.yaml` manque au modèle, ou si une variable `ARGOS_*` lue par le serveur ou par `compose.yaml` n'est citée entre accents graves nulle part dans ce guide. Il n'examine pas les tableaux ci-dessous : une variable citée dans la prose seule passe.

### Base de données

| Variable | Défaut | Rôle |
|---|---|---|
| `ARGOS_DB_ADMIN_PASSWORD` | aucun (obligatoire) | mot de passe du superutilisateur d'administration (`ARGOS_DB_ADMIN_USER`, `argos_admin`) |
| `ARGOS_DB_OWNER_PASSWORD` | aucun (obligatoire) | mot de passe du propriétaire de la base `argos` (`ARGOS_DB_OWNER`, `argos`), employé par les migrations |
| `ARGOS_DB_PASSWORD` | aucun (obligatoire) | mot de passe du rôle de connexion d'Argos (`ARGOS_DB_USER`, `argos_connexion`) |
| `ARGOS_KEYCLOAK_DB_PASSWORD` | aucun (obligatoire) | mot de passe du compte de Keycloak (`ARGOS_KEYCLOAK_DB_USER`, `keycloak`) |
| `ARGOS_DB_ADMIN_USER` / `ARGOS_DB_OWNER` / `ARGOS_DB_USER` / `ARGOS_KEYCLOAK_DB_USER` | `argos_admin` / `argos` / `argos_connexion` / `keycloak` | noms des comptes, fixés au premier démarrage du volume |
| `ARGOS_DB_NAME` | `argos` | nom de la base d'Argos |
| `ARGOS_DB_URL` | `jdbc:postgresql://postgres:5432/` + `ARGOS_DB_NAME` | adresse JDBC de la base, pour une base hors du projet |
| `ARGOS_DB_PORT` | `5432` | port de la base sur la machine (accessible localement seulement) |

### Accès et identité

| Variable | Défaut | Rôle |
|---|---|---|
| `ARGOS_BIND` | `127.0.0.1` | adresse d'écoute d'Argos ; le réseau local et le VPN passent par le proxy inversé en HTTPS ([Se connecter depuis un autre poste](#se-connecter-depuis-un-autre-poste)) ; `0.0.0.0` ne sert qu'au contrôle de la page HTTP de la recette R-7 |
| `ARGOS_PORT` | `8080` | port d'Argos sur la machine |
| `ARGOS_PUBLIC_URL` | `http://localhost:` + `ARGOS_PORT` | adresse publique d'Argos, telle que l'ouvre le navigateur : adresse de retour du royaume livré, début des liens des e-mails (par exemple `https://argos.exemple.fr` derrière le reverse proxy de DSM) |
| `ARGOS_OIDC_URL` | aucun (obligatoire) | adresse du royaume pour le serveur (`http://keycloak:8080/realms/argos` avec Keycloak fourni) |
| `ARGOS_OIDC_ISSUER_PUBLIC` | `ARGOS_OIDC_URL` | émetteur public, l'adresse du royaume que joint le navigateur ([Adresses de l'instance](#adresses-de-linstance)) |
| `ARGOS_OIDC_CLIENT_ID` / `ARGOS_OIDC_AUDIENCE` | `argos-server` / `argos-server` | client OIDC du serveur et audience exigée dans les jetons d'accès |
| `ARGOS_ADMIN_EMAIL` | vide | e-mail vérifié de l'administrateur plateforme, créé sans invitation à sa première connexion ; obligatoire avec `idp-local` |
| `ARGOS_VERSION` | `local` | étiquette de l'image `argos` construite |

### Keycloak du profil `idp-local`

| Variable | Défaut | Rôle |
|---|---|---|
| `ARGOS_ADMIN_MOT_DE_PASSE_INITIAL` | aucun (obligatoire avec `idp-local`) | mot de passe provisoire de l'administrateur plateforme, à l'import du royaume |
| `ARGOS_KEYCLOAK_ADMIN` / `ARGOS_KEYCLOAK_ADMIN_MOT_DE_PASSE` | `admin` / aucun (obligatoire avec `idp-local`) | compte de la console d'administration de Keycloak |
| `ARGOS_KEYCLOAK_BIND` / `ARGOS_KEYCLOAK_PORT` | `127.0.0.1` / `8180` | adresse d'écoute et port de Keycloak sur la machine ; l'adresse reste `127.0.0.1`, seul le proxy inversé joint Keycloak, dont il lit les en-têtes `X-Forwarded-*` |
| `ARGOS_KEYCLOAK_PUBLIC_URL` | `http://localhost:` + `ARGOS_KEYCLOAK_PORT` | adresse de Keycloak vue par le navigateur (`KC_HOSTNAME`) |
| `ARGOS_KEYCLOAK_VERSION` | version nommée par `compose.yaml` | version de Keycloak de l'image `argos-keycloak` (reconstruire avec `--build`) |

### E-mails et forges

| Variable | Défaut | Rôle |
|---|---|---|
| `ARGOS_SMTP_HOST` / `ARGOS_SMTP_PORT` | `localhost` / `587` | relais SMTP des e-mails (celui de DSM sur le NAS) |
| `ARGOS_SMTP_USER` / `ARGOS_SMTP_PASSWORD` | vides | compte du relais SMTP |
| `ARGOS_SMTP_STARTTLS` / `ARGOS_SMTP_TIMEOUT` | `REQUIRED` / `PT10S` | STARTTLS exigé et délai d'envoi |
| `ARGOS_MAIL_FROM` | `argos@localhost` | expéditeur des e-mails |
| `ARGOS_GITLAB_TOKEN` / `ARGOS_GITHUB_TOKEN` | vides | jetons de forge en lecture seule, facultatifs (GitLab `read_api`, GitHub à granularité fine) |
| `ARGOS_NVD_API_KEY` | vide | clé d'API NVD facultative, secret ([demande de clé](https://nvd.nist.gov/developers/request-an-api-key)) : envoyée à NVD seul, jamais journalisée ; elle porte le débit de l'enrichissement de 5 à 50 requêtes par fenêtre de 30 secondes |
| `ARGOS_GITHUB_PROPRIETAIRES_ADMIS` / `ARGOS_GITLAB_PROPRIETAIRES_ADMIS` | vides | propriétaires dont le serveur lit les dépôts avec son jeton, séparés par des virgules : comptes ou organisations GitHub, groupes GitLab (un groupe admet ses sous-groupes) ; voir « Portée des jetons de forge » |

#### Portée des jetons de forge

Tout administrateur d'espace peut rattacher un dépôt à un projet ; le serveur le lit ensuite avec son propre jeton. Pour
qu'un compte ne puisse pas faire lire un dépôt privé hors du périmètre de l'exploitant, une forge dotée d'un jeton ne
lit que les dépôts des propriétaires inscrits dans `ARGOS_GITHUB_PROPRIETAIRES_ADMIS` ou
`ARGOS_GITLAB_PROPRIETAIRES_ADMIS` (inventaire, activité des projets et demandes d'évolution de la veille
réglementaire).

- **Jeton sans liste** : avec un jeton et une liste vide, aucun dépôt ni aucune demande d'évolution de cette forge
  n'est lu ; le journal de démarrage le signale. Renseigner la liste avant de mettre à jour une instance dotée d'un
  jeton.
- **Forge sans jeton** : elle n'est pas restreinte ; elle ne lit de toute façon que des dépôts publics.
- **Comparaison** : insensible à la casse ; un groupe GitLab admet ses sous-groupes (`editeur` admet
  `editeur/produit/portail`, pas `editeur-bis/portail`). Un dépôt GitLab désigné par un identifiant numérique est
  refusé quand la liste s'applique : le saisir par son chemin `groupe/projet`.
- **Dépôts déjà rattachés hors liste** : ils restent rattachés mais ne sont plus lus ; leur import affiche le motif
  « propriétaire non admis » et la collecte de leur activité l'issue « non admis ». Ajouter le propriétaire à la liste
  rétablit la lecture sans nouvelle saisie.
- La liste est lue au démarrage : redémarrer le conteneur `argos` après l'avoir modifiée.
- Préférer un jeton à portée fine (GitHub à granularité fine, GitLab `read_api` limité aux groupes utiles) : la liste
  borne ce que le serveur demande, le jeton borne ce que la forge accepte.

### Planifications

Expressions cron Quartz au fuseau `ARGOS_ALERTES_FUSEAU` ; la valeur `off` désactive la tâche.

| Variable | Défaut | Tâche |
|---|---|---|
| `ARGOS_ALERTES_FUSEAU` | `Europe/Paris` | fuseau horaire des planifications et des résumés |
| `ARGOS_INGESTION_PLANIFICATION_CADENCE` | `1h` | synchronisation planifiée de chaque source d'avis (durée entre deux passages) |
| `ARGOS_INVENTORY_IMPORT_CRON` | `0 0 3 * * ?` | import des inventaires des dépôts |
| `ARGOS_RESUME_QUOTIDIEN_CRON` / `ARGOS_RESUME_HEBDOMADAIRE_CRON` | `0 0 8 * * ?` / `0 0 8 ? * MON` | résumés quotidien et hebdomadaire |
| `ARGOS_RADAR_CRON` | `0 0 6 * * ?` | radar des standards |
| `ARGOS_ACTIVITE_PURGE_CRON` | `0 30 4 * * ?` | purge de l'historique d'activité des projets, conservé 13 mois |
| `ARGOS_SUJETS_STATISTIQUES_CRON` | `0 30 5 * * ?` | recalcul des indicateurs des sujets suivables (éléments des 30 derniers jours, nombre de comptes) ; `off` désactive la tâche |
| `ARGOS_CONSERVATION_CRON` | `0 45 4 * * ?` | purge des données journalisées ([DATA-0056](../../architecture/adr/DATA-0056-conservation-et-purge-des-donnees-journalisees.md)) |
| `ARGOS_ARTISTE_COLLECTE_CRON` / `ARGOS_ARTISTE_RAPPELS_CRON` | `0 0 5 * * ?` / `0 0 7 * * ?` | collecte et rappels du profil artiste |
| `ARGOS_REGLEMENTAIRE_COLLECTE_CRON` / `ARGOS_REGLEMENTAIRE_RAPPELS_CRON` | `0 30 6 * * ?` / `0 15 7 * * ?` | collecte et rappels de la veille réglementaire |
| `ARGOS_JORF_URL` | `https://echanges.dila.gouv.fr/OPENDATA/JORF` | archives JORF de la DILA (veille réglementaire) |

### Cinéma et séries (TMDB)

| Variable | Défaut | Rôle |
|---|---|---|
| `ARGOS_ENTITES_TMDB_CLE` | vide | jeton de lecture de l'API TMDB (secret, à créer sur le compte TMDB du porteur du projet) ; vide, la recherche d'entités ne rend que les fiches locales avec la mention « Recherche externe indisponible » et la collecte des sorties est inactive |

La clé ne se met jamais dans le dépôt ni dans une image ; elle s'écrit dans `.env` ([`.env.example`](../../../.env.example) ne la porte pas encore) et le conteneur du serveur est redémarré pour la lire. Les fiches d'univers et de médias, la cadence de collecte et le débit vers TMDB sont décrits dans [Univers et médias du cinéma et des séries](fiches-univers-et-medias.md).

### Musique (MusicBrainz)

| Variable | Défaut | Rôle |
|---|---|---|
| `ARGOS_ENTITES_MUSICBRAINZ_CONTACT` | vide | contact de l'exploitant, adresse électronique ou adresse web sans parenthèse, repris dans le `User-Agent` `Argos/<version> ( contact )` que MusicBrainz exige ; vide, la recherche d'artistes et de labels ne rend que les fiches locales avec la mention « Recherche externe indisponible » et la collecte des parutions est inactive |

MusicBrainz n'a pas de clé d'API : ses données de base sont sous licence CC0 et son service public limite à une requête par seconde et par adresse IP. Argos espace ses requêtes d'au moins une seconde pour toute l'instance ; la collecte des parutions lit une entité par passage, toutes les 6 heures par défaut (`ARGOS_ENTITES_MUSICBRAINZ_CADENCE`, `off` la désactive). Le contact s'écrit dans `.env` ([`.env.example`](../../../.env.example) ne le porte pas encore) et le conteneur du serveur est redémarré pour le lire. Les réponses de MusicBrainz sont gardées 30 jours en cache (`ARGOS_CONSERVATION_CACHE_MUSICBRAINZ`).

### Marché du travail (France Travail)

| Variable | Défaut | Rôle |
|---|---|---|
| `ARGOS_EMPLOI_FRANCETRAVAIL_URL_JETON` | vide | adresse du service d'authentification OAuth2 de France Travail (`client_credentials`) |
| `ARGOS_EMPLOI_FRANCETRAVAIL_URL` | vide | adresse de base de l'API « Marché du travail » |
| `ARGOS_EMPLOI_FRANCETRAVAIL_PORTEE` | vide | portée demandée avec le jeton, facultative |
| `ARGOS_EMPLOI_FRANCETRAVAIL_RESSOURCES` | vide | chemin des sept ressources, `INDICATEUR=/chemin/{rome}/{territoire}` séparés par des points-virgules ; `{rome}` est remplacé par le code du métier, `{territoire}` par `FR`, `REG-<code>` ou `DEP-<code>` |
| `ARGOS_EMPLOI_FRANCETRAVAIL_IDENTIFIANT` | vide | identifiant du client OAuth2 (secret) |
| `ARGOS_EMPLOI_FRANCETRAVAIL_SECRET` | vide | secret du client OAuth2 (secret) |
| `ARGOS_EMPLOI_ROME_FICHIER` | vide | chemin, dans le conteneur du serveur, du fichier CSV du ROME (UTF-8, séparateur `;`, en-tête `code_rome;intitule;appellation`) |
| `ARGOS_EMPLOI_ROME_VERSION` | vide | version du fichier, par exemple son millésime ; le fichier est importé au démarrage quand elle diffère de la copie en place |

Le référentiel des métiers (ROME) se place sur le serveur par un montage en lecture seule dans le conteneur `argos`, que l'exploitant ajoute à son déploiement ; son obtention et sa licence ne sont pas relevées (question G-Q69). Un fichier absent, illisible ou refusé ne bloque pas le démarrage : la copie en place est gardée et l'échec est journalisé sans le chemin du fichier. Sans copie, la recherche de métiers ne rend rien et aucun baromètre ne peut être suivi.

L'accès à l'API se demande sur francetravail.io, avec le compte du porteur du projet : l'identifiant et le secret ne se mettent jamais dans le dépôt ni dans une image ; ils s'écrivent dans `.env` ([`.env.example`](../../../.env.example) ne les porte pas encore) et le conteneur du serveur est redémarré pour les lire. Sans adresses, identifiants ni ressource, aucune requête ne part et les baromètres suivis gardent leurs publications connues. Les chemins des ressources et la forme des réponses se relèvent sur la documentation obtenue avec l'accès ; le client attend, tant qu'elle n'est pas relevée, la forme provisoire décrite dans `argos-server/src/test/resources/fixtures/NOTICE` (question G-Q68). Le débit local est de 8 appels par seconde, sous la limite de 10 de l'API.

### Passerelle IA (profil `ia`)

Facultative et désactivée par défaut : sans elle, Argos fonctionne en mode déterministe. `docker compose --profile ia up -d` (ou `COMPOSE_PROFILES=idp-local,ia`) démarre `ollama`, relié au seul réseau `ia`, interne : ce réseau n'a pas de passerelle vers l'extérieur, le conteneur ne joint donc aucune adresse hors du projet, et Argos, relié à ce réseau et au réseau par défaut, garde son accès aux sources (EXP-29).

Le modèle se télécharge, une première fois puis à chaque mise à jour, par le service ponctuel `ollama-telechargement` (profil `outils`, même image et même volume `argos-ollama`, seul réseau `telechargement`, avec sortie vers l'extérieur et sans `postgres`, `argos` ni `keycloak`), conteneur `ollama` arrêté pour une seule écriture à la fois dans le volume :

```bash
docker compose --profile ia stop ollama
docker compose --profile outils run --rm ollama-telechargement
docker compose --profile ia up -d
```

Le service télécharge le modèle `ARGOS_IA_MODELE` (`qwen2.5:1.5b` par défaut), puis s'arrête ; une coupure se rattrape en relançant la commande. Le volume garde le modèle : recréer le conteneur `ollama` n'impose aucun nouveau téléchargement. Contrôler l'isolement : `docker network inspect argos_ia` indique `"Internal": true` et ne relie que `ollama` et `argos` ; une requête sortante depuis `ollama` (`docker compose exec ollama ollama pull qwen2.5:0.5b`) échoue. Sur le Synology, Container Manager doit respecter `internal: true` : contrôle à la recette R-8.

| Variable | Défaut | Rôle |
|---|---|---|
| `ARGOS_IA_ACTIVE` | `false` | active la passerelle IA |
| `ARGOS_OLLAMA_URL` | `http://ollama:11434` | adresse du serveur Ollama |
| `ARGOS_IA_MODELE` / `ARGOS_IA_DELAI` | `qwen2.5:1.5b` / `PT60S` | modèle par défaut et délai d'un appel |
| `ARGOS_IA_PLAFOND_JOUR` | `1000` | appels par jour pour l'instance |
| `ARGOS_IA_QUOTA_ESPACE_JOUR` / `ARGOS_IA_QUOTA_COMPTE_JOUR` | `100` / `20` | appels par jour et par espace, par jour et par compte |
| `ARGOS_IA_ANALYSE_CORRELATION` | `false` | analyse complémentaire de la corrélation (noms de projets transmis au modèle) |
| `ARGOS_IA_HEIMDALL_ACTIVE` / `ARGOS_IA_HEIMDALL_URL` | `false` / `http://127.0.0.1:8085` | fournisseur HEIMDALL pour les trois résumés ; l'adresse est en `http` vers la boucle locale ou un hôte de `ARGOS_IA_HEIMDALL_HOTES_HTTP`, ou en `https` |
| `ARGOS_IA_HEIMDALL_JETON` / `ARGOS_IA_HEIMDALL_DELAI` | vide / `PT40S` | jeton porteur (secret, exigé quand HEIMDALL est actif) et délai d'un appel, lecture de la réponse comprise, au-dessus des 30 s de HEIMDALL |
| `ARGOS_IA_HEIMDALL_HOTES_HTTP` | vide | hôtes joints en `http` hors de la boucle locale : noms de service d'un réseau de conteneurs interne (un seul libellé, sans point) et `host.docker.internal`, séparés par des virgules |
| `ARGOS_OLLAMA_VERSION` / `ARGOS_OLLAMA_KEEP_ALIVE` | version nommée par `compose.yaml` / `10m` | version de l'image `ollama` et durée de maintien du modèle en mémoire |

### Fournisseur HEIMDALL pour les résumés (facultatif)

[PROPOSITION — changement `fournisseur-heimdall`, BE-0052 Proposé] Désactivé par défaut. Activé, il sert les seules tâches de résumé d'alerte, d'actualité et d'avis ; les autres tâches de l'IA restent sur Ollama. Les propriétés `argos.ia.heimdall.active` (`false`), `argos.ia.heimdall.url` (`http://127.0.0.1:8085`), `argos.ia.heimdall.jeton` (secret, vide) et `argos.ia.heimdall.delai` (`PT40S`, au-dessus des 30 s de HEIMDALL) se règlent par `ARGOS_IA_HEIMDALL_ACTIVE`, `ARGOS_IA_HEIMDALL_URL`, `ARGOS_IA_HEIMDALL_JETON` et `ARGOS_IA_HEIMDALL_DELAI`, que `compose.yaml` transmet au conteneur `argos` (voir le tableau des variables). Le jeton ne s'écrit ni dans le dépôt ni dans une image : il se renseigne dans le `.env` que le porteur édite lui-même. Activé sans jeton, avec un jeton qui contient un caractère invisible, avec un délai d'au plus 30 s, ou avec une adresse `http` hors de la boucle locale (`127.0.0.1`, `localhost`, `[::1]`) et hors de `argos.ia.heimdall.hotes-http`, le serveur refuse de démarrer : le jeton et les textes ne circulent en clair que sur la boucle locale et vers les hôtes que l'exploitant déclare, ailleurs l'adresse est en `https`. Remettre `argos.ia.heimdall.active` à `false` rend toutes les tâches à Ollama.

**ARGOS en conteneur.** Un conteneur ne joint pas `127.0.0.1` de l'hôte. Deux adresses sont qualifiées par la passerelle HEIMDALL (essai H-10, Windows et Compose) : `http://host.docker.internal:8085` pour une passerelle qui écoute sur la boucle locale de l'hôte, et `http://heimdall:8085` pour une passerelle du réseau Compose `clients` de HEIMDALL, auquel le conteneur d'ARGOS doit alors être rattaché. Dans les deux cas, déclarer l'hôte : `ARGOS_IA_HEIMDALL_HOTES_HTTP=host.docker.internal` ou `ARGOS_IA_HEIMDALL_HOTES_HTTP=heimdall`. N'élargir ni l'écoute de HEIMDALL ni la liste au-delà : un hôte déclaré reçoit le jeton et les textes en clair.

**Délai.** `argos.ia.heimdall.delai` borne la demande entière : un HEIMDALL qui répond ses en-têtes puis se fige est abandonné à ce délai (erreur ordinaire, quota compté, aucune répétition). Le même bornage vaut pour Ollama avec `argos.ia.delai`.

### Résumé en français dans « Ma veille » et « Actualités » (IAG-06)

[EXIGENCE — `enrichir-ma-veille` (archivé), IAG-06] Chaque utilisateur choisit le contenu de sa veille, dans « Ma veille » (« Contenu de votre veille ») : « Faits seuls » par défaut, ou « Faits et résumé produit par l'IA ». Le choix se garde pour le compte, sur le web et sur le desktop. Avec les faits seuls, ni lecture de résumé ni appel au modèle. Avec « faits et résumé », la page paraît toujours sans attendre le modèle : un élément sans résumé affiche ses faits et « Résumé non disponible pour le moment », le serveur en demande le résumé en arrière-plan (un fil, 64 demandes en file au plus), et le résumé paraît à la consultation suivante, avec la mention « produit par l'IA » et les sources de l'élément. Les actualités des sources web et les avis de sécurité de « Ma veille » reçoivent un résumé ; les fiches réglementaires gardent le résumé de leur préparation.

Activer l'IA sur l'installation du poste (décision du porteur du 2026-12-08, Q-2 de `enrichir-ma-veille` : Ollama, modèle local `qwen2.5:1.5b`) :

1. Dans `.env`, que le porteur édite lui-même : `COMPOSE_PROFILES=idp-local,ia` et `ARGOS_IA_ACTIVE=true` ; `ARGOS_IA_MODELE` ne se règle que pour un autre modèle que `qwen2.5:1.5b`.
2. Télécharger le modèle et démarrer `ollama`, par les trois commandes ci-dessus (`stop ollama`, `run --rm ollama-telechargement`, `up -d`), puis recréer le conteneur `argos` pour qu'il lise `ARGOS_IA_ACTIVE` (`docker compose up -d argos`).
3. Contrôler : `docker compose exec ollama ollama list` nomme le modèle ; `docker compose ps` montre `ollama` en bonne santé ; dans « Ma veille », choisir « Faits et résumé produit par l'IA », relire la page après quelques dizaines de secondes (la première réponse d'un petit modèle sur processeur peut durer jusqu'à `ARGOS_IA_DELAI`), puis constater le résumé et sa mention. La recette R-9 de [`recette-poste.md`](../../project/validation/recette-poste.md) consigne cette vérification.
4. Revenir en arrière : `ARGOS_IA_ACTIVE=false` et recréer `argos`. Les choix de contenu sont gardés ; sans IA, « faits et résumé » affiche les faits et « Résumé non disponible pour le moment ».

Limites : au plus 100 appels par jour et par espace, partagés avec les résumés d'alerte et de fiche, et 1 000 par jour pour l'instance (`ARGOS_IA_QUOTA_ESPACE_JOUR`, `ARGOS_IA_PLAFOND_JOUR`), dont 50 par jour et par espace au plus pour les résumés de la veille (`argos.ia.resumes.quota-jour`, sous-budget : une consultation ne prive ni les alertes ni les fiches de leur quota), la même borne valant pour l'ensemble des éléments sans espace, sans plafond par compte ; une clé refusée ou en échec n'est redemandée qu'après quinze minutes ; les résumés produits se conservent 365 jours dans la table `ia_resume`. Chaque réponse du modèle est bornée à 400 jetons (`argos.ia.jetons-sortie-max`, remplaçable par tâche par `argos.ia.jetons-sortie-max.<tâche>`) : une sortie coupée à cette borne, hors alphabet latin (chinois, cyrillique…), rédigée en anglais, sans marque de français ou recopiée de son entrée, est rejetée avec l'issue `SORTIE_INVALIDE`, l'élément garde ses faits seuls et son résumé n'est redemandé qu'après un jour (`argos.ia.resumes.nouvel-essai-sortie-invalide`). Le journal `ia_appel` garde l'issue de chaque appel, y compris `DESACTIVEE` quand l'IA est désactivée (une ligne par clé et par quart d'heure au plus), `argos_ia_resumes_total{nature, issue}` (`/q/metrics`) compte les demandes par issue. Le contrôle qui a rejeté une sortie est compté dans `argos_ia_sorties_rejetees_total{tache, motif}` (remis à zéro au redémarrage) et écrit au journal avec les jetons de sortie et leur borne, sans le texte du modèle (sur le NAS, `sudo docker compose logs argos | grep 'rejetée, motif'` ; sur un PC Windows, `docker compose logs argos | Select-String 'rejetée, motif'`) : `JSON_ILLISIBLE` (dont la sortie coupée à la borne), `SCHEMA`, `HORS_BORNE`, `LANGUE` ou `COPIE_ENTREE`. Aucun contenu `CONFIDENTIAL` ni `RESTRICTED` n'est transmis au modèle, et un résumé ne modifie jamais un impact, un droit ni une préférence.

### Dimensionnement et sauvegardes

| Variable | Défaut | Rôle |
|---|---|---|
| `ARGOS_MEM_LIMIT` / `ARGOS_DB_MEM_LIMIT` | `1g` / `512m` | mémoire maximale des conteneurs `argos` et `postgres` |
| `ARGOS_KEYCLOAK_MEM_LIMIT` / `ARGOS_OLLAMA_MEM_LIMIT` | `768m` / `2560m` | mémoire maximale des conteneurs `keycloak` et `ollama` |
| `ARGOS_DB_MAX_CONNECTIONS` / `ARGOS_DB_POOL_MAX_SIZE` / `ARGOS_KEYCLOAK_DB_POOL_MAX_SIZE` | `40` / `10` / `10` | connexions de PostgreSQL et pools d'Argos et de Keycloak ([Dimensionnement du NAS](#dimensionnement-du-nas)) |
| `ARGOS_DB_SHARED_BUFFERS` / `ARGOS_DB_WORK_MEM` | `128MB` / `4MB` | mémoire partagée et mémoire de travail de PostgreSQL |
| `ARGOS_BACKUP_DIR` / `ARGOS_BACKUP_KEEP` | `./sauvegardes` / `14` | dossier des sauvegardes et nombre d'archives conservées par base |
| `ARGOS_BACKUP_CLE_PUBLIQUE` | vide (obligatoire) | clé publique age « age1… » vers laquelle chaque archive est chiffrée ; la clé privée reste hors du NAS (« Clé de chiffrement ») |
| `COMPOSE_PROFILES` | vide | profils activés pour toutes les commandes `docker compose` (`idp-local`, `ia`) |
| `TZ` | `Europe/Paris` | fuseau horaire du conteneur `argos` |

## Santé et journaux des conteneurs

Sans jeton, `/q/health/ready` et `/q/health/live` ne disent que `UP` ou `DOWN` (disponibilité : connexions à la base). Le détail d'exploitation — état et dernière synchronisation des sources d'avis, file d'envoi des alertes, fournisseur IA, retard des tâches planifiées — est servi par `/q/health/group/exploitation`, réservé, comme `/q/metrics`, au compte administrateur plateforme (jeton OIDC) ; un anonyme reçoit 401, un autre compte 403.

Chaque conteneur de la pile durable a un contrôle de santé, dont Container Manager affiche l'état (`healthy`, `unhealthy`) ; `age`, éphémère, n'en a pas :

| Conteneur | Contrôle |
|---|---|
| `argos` | `/q/health/ready` (`HEALTHCHECK` de l'image) : non sain si la base est injoignable |
| `postgres` | `pg_isready` |
| `keycloak` | `/health/ready` sur son port de gestion |
| `ollama` | réponse de son API (`ollama list`) |

Les journaux de chaque conteneur tournent : trois fichiers de 10 Mio au plus (`docker compose logs <conteneur>` lit le plus récent). Une saturation du tas arrête le serveur (`Terminating due to java.lang.OutOfMemoryError` dans son journal) ; la politique `restart: unless-stopped` le relance.

Tous les conteneurs, l'outil `age` compris, sont durcis (EXP-12, EXP-16) : système de fichiers racine en lecture seule, aucune capacité système, élévation de privilèges interdite. Seuls restent inscriptibles :

| Conteneur | Utilisateur | Emplacements inscriptibles |
|---|---|---|
| `argos` | `argos` (1001) ; code de l'application à root | `/tmp` (en mémoire, 128 Mio au plus) ; volume `argos-sync` sur `/var/lib/argos/osv` (archives OSV de l'amorçage) |
| `postgres` | `postgres` (999) | volume `argos-pgdata`, `/tmp` et `/var/run/postgresql` (en mémoire) |
| `keycloak` | `keycloak` (1000), image optimisée | `/tmp` et `/opt/keycloak/data` (en mémoire) ; données dans la base `keycloak` |
| `ollama` | `root`, sans capacité | volume `argos-ollama`, `/tmp` (en mémoire) |
| `ollama-telechargement` (profil `outils`) | `root`, sans capacité | volume `argos-ollama`, `/tmp` (en mémoire) : conteneur éphémère lancé par `docker compose run --rm`, seul à joindre l'extérieur pour télécharger le modèle (EXP-29) |
| `age` (profil `outils`) | `nobody` (65534), ou l'utilisateur qui détient la clé lors d'une restauration | aucun : conteneur éphémère, sans réseau (`network_mode: none`), lancé par `docker compose run --rm` |

Les emplacements en mémoire sont vidés à chaque redémarrage. Le `/tmp` d'`argos` est compté dans son plafond mémoire : il est borné à 128 Mio, et une écriture au-delà échoue (`No space left on device`) sans arrêter le conteneur. Les archives OSV de l'amorçage (`<écosystème>/all.zip`, 1 Gio au plus chacune, jusqu'à trois ensemble au plus fort) sont écrites sur disque dans le volume `argos-sync`, puis supprimées à la fin de la lecture ; mesuré au plus fort d'un amorçage complet (Maven, npm et PyPI, 267 603 avis, 2026-12-01) : 259 Mio sur le volume, 571 Mio de mémoire pour le conteneur et 1 Mio de `/tmp`, la base grossissant d'environ 1,9 Go. Prévoir 1 Gio libre sur le volume Docker pour les archives d'aujourd'hui et 3 Gio au pire (trois archives de 1 Gio, plafond `argos.sources.osv.archive-taille-max-octets`), plus de la place pour la base. Une archive laissée par un arrêt brutal est supprimée au début de la synchronisation OSV suivante. Un volume `argos-pgdata` créé par l'image `postgres` lui appartient déjà. Si ses fichiers appartiennent à un autre utilisateur (copie manuelle), `postgres` s'arrête sur `Permission denied` ; rendez-les à l'utilisateur 999 avant de redémarrer :

```bash
sudo docker compose stop postgres
sudo docker run --rm -v argos_argos-pgdata:/var/lib/postgresql postgres:18 chown -R 999:999 /var/lib/postgresql
sudo docker compose up -d postgres
```

## Dimensionnement du NAS

Le DS1522+ est livré avec 8 Go ([GEN-0026](../../architecture/adr/GEN-0026-hebergement-synology.md)). Les plafonds par défaut laissent au moins 3 Go à DSM avec les deux profils actifs :

| Conteneur | Plafond (`mem_limit`) | Réglages |
|---|---|---|
| `postgres` | 512 Mio | `max_connections=40`, `shared_buffers=128MB`, `work_mem=4MB` |
| `keycloak` (`idp-local`) | 768 Mio | pool de 10 connexions |
| `argos` | 1 Gio | tas à 60 % du plafond, pool de 10 connexions, attente d'une connexion libre bornée à 5 s |
| `ollama` (`ia`) | 2,5 Gio | un modèle chargé, une requête à la fois ; `qwen2.5:1.5b` tient dans environ 2 Gio |
| **Total** | **4,75 Gio** | **3,25 Gio laissés à DSM** |

La somme des pools (20) reste sous `max_connections` (40) : la marge sert aux migrations au démarrage, à la sauvegarde et à l'administration. Un modèle plus gros demande de relever `ARGOS_OLLAMA_MEM_LIMIT` et de réduire un autre plafond, ou d'ajouter de la mémoire au NAS. Relevé `docker stats` sur un PC, pile au repos avec les deux profils : `postgres` 80 Mio, `keycloak` 614 Mio, `argos` 316 Mio, `ollama` 10 Mio sans modèle chargé. Ces valeurs restent à mesurer sur le NAS sous charge (`docker stats`, `SELECT count(*) FROM pg_stat_activity`).

## Avis de licence de l'image

La construction de l'image contrôle les licences des dépendances livrées du serveur (profil Maven `licences`, [README du serveur](../../../argos-server/README.md#licences-des-dépendances)) et celles des dépendances npm de l'IHM (`scripts/verifier-licences-npm.mjs`) : elle échoue si une dépendance n'a aucune licence déclarée ou porte une licence non admise, et affiche la liste des écarts. Ce contrôle demande l'accès au dépôt Maven Central, comme le reste de la construction.

L'image contient les avis de licence dans `/opt/argos/licenses/` :

| Fichier | Contenu |
|---|---|
| `NOTICE` | avis NOTICE propres au serveur (copie de `argos-server/NOTICE`) |
| `THIRD-PARTY.txt` | dépendances tierces livrées, leurs licences, les avis NOTICE de leurs archives, les titulaires des droits (licences MIT, BSD, JDOM) et l'adresse du code source des dépendances sous EPL-2.0, générés à la construction de l'image |
| `Apache-2.0.txt` | texte de l'Apache License 2.0 |
| `MIT.txt`, `MIT-0.txt` | textes des licences MIT et MIT No Attribution |
| `BSD-2-Clause.txt`, `BSD-3-Clause.txt` | textes des licences BSD à deux et trois clauses |
| `EPL-2.0.txt` | texte de l'Eclipse Public License 2.0 (neuf API Jakarta embarquées par Quarkus) |
| `JDOM.txt` | texte de la licence de JDOM (lecture des flux RSS et Atom) |
| `THIRD-PARTY-npm.txt` | dépendances npm de l'IHM servie (vue, vue-router, polices…), leurs versions, leurs licences et leurs textes de licence, générés à la construction de l'image par `scripts/verifier-licences-npm.mjs` |

[DÉCISION — porteur du projet, 2026-11-27] L'image livre les textes des licences MIT, BSD (variantes présentes) et EPL-2.0 des dépendances du serveur, à côté des avis existants, et l'avis des dépendances npm de l'IHM avec leurs textes ([ARCH-0061](../../architecture/adr/ARCH-0061-client-desktop-electron.md)). Seuls les textes des licences effectivement retenues par les dépendances entrent dans l'image. Le dossier (0755) et les fichiers (0444) appartiennent à root : l'utilisateur d'exécution (UID 1001) les lit sans pouvoir les modifier.

[DÉCISION — porteur du projet, 2026-11-19] `JDOM.txt` est livré en plus des textes des licences MIT, BSD et EPL-2.0 : la clause 2 de la licence de JDOM impose de reproduire l'avis dans la documentation d'une distribution binaire ([README du serveur](../../../argos-server/README.md#licences-des-dépendances)).

Pour les lire sans démarrer Argos :

```bash
docker run --rm --entrypoint ls argos:local /opt/argos/licenses
docker run --rm --entrypoint cat argos:local /opt/argos/licenses/THIRD-PARTY.txt
```

Remplacez `argos:local` par `argos:<ARGOS_VERSION>` si la variable est définie dans `.env`. Sur un conteneur démarré : `docker compose exec argos cat /opt/argos/licenses/NOTICE`.

Commande dédiée, hors de l'image (Maven et Node.js installés) : `mvn -B -f argos-server/pom.xml -P licences validate`, qui écrit `argos-server/target/THIRD-PARTY.txt` et copie les textes des licences retenues dans `argos-server/target/licenses/`.

## Images de base

| Image | Usage | Référence |
|---|---|---|
| `node:22-slim` | construction de l'IHM ; binaire Node.js du contrôle des licences | tag |
| `maven` (tag fixé par l'étage `server` du `Dockerfile`) | construction du serveur | tag |
| `eclipse-temurin:17-jre` | exécution d'Argos | tag |
| `postgres:18` | base de données (`compose.yaml`) | tag |
| `quay.io/keycloak/keycloak:${ARGOS_KEYCLOAK_VERSION}` (version par défaut dans `compose.yaml`) | base de l'image Keycloak optimisée du profil `idp-local` (`deploiement/keycloak/Dockerfile`) | tag |
| `ollama/ollama:${ARGOS_OLLAMA_VERSION}` (version par défaut dans `compose.yaml`) | modèle d'IA local, désactivé par défaut (`compose.yaml`) | tag |

[DÉCISION — porteur du projet, 2026-11-19 (H2)] Les images de base Docker restent épinglées par tag, sans empreinte (digest). Un tag désigne une ligne de versions, celle qu'écrivent le `Dockerfile` et `compose.yaml` : la reconstruction de l'image (`docker compose up -d --build`, ou `docker compose build --pull` pour forcer le téléchargement) reçoit les correctifs publiés sur cette ligne. En contrepartie, deux constructions à des dates différentes peuvent partir d'images de base différentes ; le contrôle des licences et les tests portent sur le serveur, non sur le contenu des images de base.

## Connecter un assistant IA (MCP)

Argos expose un serveur MCP en lecture seule sur `POST /mcp` (fiche [`serveur-mcp`](../../specifications/serveur-mcp.md)), en protocole sans état 2026-07-28 ; un client d'une version antérieure négocie une session, que le jeton accompagne toujours. Chaque appel porte un jeton d'accès Keycloak de l'utilisateur ; Argos ne stocke aucun jeton.

1. **Client Keycloak** : dans le royaume d'Argos, un client public `argos-mcp` avec le flux d'appareil activé (« OAuth 2.0 Device Authorization Grant ») et le mappeur d'audience `argos-server`. Le royaume de test (`argos-server/src/test/resources/keycloak/argos-realm.json`) en donne la définition.
2. **Obtenir un jeton par le flux d'appareil** (RFC 8628) :

   ```bash
   KC=https://auth.votre-domaine/realms/argos
   curl -s -d client_id=argos-mcp -d scope=openid "$KC/protocol/openid-connect/auth/device"
   # Ouvrez verification_uri_complete dans un navigateur et connectez-vous, puis :
   curl -s -d client_id=argos-mcp -d grant_type=urn:ietf:params:oauth:grant-type:device_code \
        -d device_code=<device_code> "$KC/protocol/openid-connect/token"
   export ARGOS_MCP_TOKEN=<access_token>
   ```

   Le jeton expire selon la durée de vie fixée dans Keycloak ; le `refresh_token` reçu en délivre un nouveau (`grant_type=refresh_token`). Ces jetons restent sur le poste du développeur.
3. **Configurer l'assistant** : fichier `.mcp.json` du projet, par exemple pour Claude Code :

   ```json
   {
     "mcpServers": {
       "argos": {
         "type": "http",
         "url": "https://argos.votre-domaine/mcp",
         "headers": { "Authorization": "Bearer ${ARGOS_MCP_TOKEN}" }
       }
     }
   }
   ```

   Claude Code développe `${ARGOS_MCP_TOKEN}` depuis l'environnement : le fichier ne contient aucun jeton et peut être versionné. Exemple pour la pile de test locale : [`e2e/donnees/mcp.json`](../../../e2e/donnees/mcp.json) ; procédure de constat avec Claude Code : fiche [`serveur-mcp`](../../specifications/serveur-mcp.md#procédure-manuelle-avec-claude-code).

Limites : 60 appels par minute et par utilisateur (`argos.mcp.debit.requetes-par-minute`) ; texte externe tronqué à 2 000 caractères (`argos.mcp.contenu-externe.longueur-max`).

## État de vérification

- `compose.yaml` validé par `docker compose config` : refusé sans `.env` en nommant chaque mot de passe manquant, accepté avec.
- Sauvegarde et restauration vérifiées par [`scripts/essai-sauvegarde-restauration.sh`](../../../scripts/essai-sauvegarde-restauration.sh) : PostgreSQL arrêté, export tronqué, échecs répétés, rotation, base `keycloak` présente ou absente, restauration rejouée, archive tronquée, erreur de rechargement ; permissions 0600 et 0700 sous `umask 000` sur un système de fichiers qui gère les modes POSIX (exécuteur Linux de l'intégration continue). La lecture refusée à un autre compte (EXP-03-S2) ne se vérifie que si l'essai tourne en root : sous un autre compte, celui de l'intégration continue compris, elle est signalée comme **non vérifiée**. Comptes de base vérifiés par les tests `RolesBaseTest` sur une base initialisée par `initialiser-bases.sh`.
- Serveur MCP : protocole, authentification et outils vérifiés par les tests `io.argos.mcp` ; **non vérifié** : la connexion réelle d'un assistant IA configuré par `.mcp.json`.
- Construction de l'image vérifiée le 2026-11-19 sur un PC Windows (Docker Engine 29.9.3 ; mesure du porteur, non versionnée, aucun rapport dans le dépôt) : `docker build` réussit, l'étape de contrôle affiche « 194 dépendances inventoriées, 26 avis NOTICE reproduits », « 7 textes de licence copiés » puis « Aucune licence absente ni non admise », et `/opt/argos/licenses/` (dossier 0755) contient `NOTICE`, `THIRD-PARTY.txt`, `Apache-2.0.txt`, `BSD-2-Clause.txt`, `BSD-3-Clause.txt`, `EPL-2.0.txt`, `JDOM.txt`, `MIT-0.txt` et `MIT.txt`, propriété de root en lecture seule (0444), lisibles et non modifiables par l'utilisateur d'UID 1001. Un inventaire factice (licence GPL-3.0, EPL-2.0 hors des neuf API Jakarta, licence absente) donné au script dans l'étage `server` fait échouer `docker build` avec le code 1.
- Pile complète (`ia` et `idp-local`) démarrée sur un PC Windows le 2026-11-24 (Docker Compose 5.7.0, projet de test isolé ; mesure du porteur, non versionnée, aucun rapport dans le dépôt) : quatre conteneurs `healthy`, IHM servie, API protégée (401 sans jeton) ; `argos` déclaré `unhealthy` 73 s après l'arrêt de la base, puis `healthy` après son redémarrage ; écriture refusée dans `/opt/argos` et hors de `/tmp`, acceptée dans `/tmp` ; `docker inspect` : `ReadonlyRootfs`, `CapDrop` `ALL`, `no-new-privileges`, journaux `json-file` bornés sur les quatre services ; `SHOW max_connections` : 40 ; arrêt sur `OutOfMemoryError` et redémarrages observés avec un tas réduit ; Keycloak arrêté en nommant `ARGOS_ADMIN_MOT_DE_PASSE_INITIAL` manquant, base `keycloak` restée vide.
- Parcours du PC rejoué le 2026-11-27 sur un PC Windows (Docker Engine 29.9.3, Docker Compose 5.7.0, révision `0140252` de `main`, projet Compose isolé `-p argos-sprint12`, ports 8095 et 8195 ; mesure du porteur, non versionnée : seule la révision est versionnée, aucun rapport du parcours n'est dans le dépôt) en suivant ce guide : `.env` tiré de `.env.example` avec les quatre mots de passe et le bloc [Keycloak fourni](#keycloak-fourni-profil-idp-local), `COMPOSE_PROFILES=idp-local` compris ; `docker compose up -d --build` : trois conteneurs `healthy` ; [Première connexion](#première-connexion) dans le navigateur de l'hôte : mot de passe provisoire, nouveau mot de passe, prénom et nom demandés, retour connecté sur le portail ; [Ajouter des utilisateurs](#ajouter-des-utilisateurs) : jeton par le flux d'appareil, espace créé, compte Keycloak créé, invitation, acceptation par la personne invitée, espace listé pour elle. Sans `ARGOS_OIDC_URL`, `argos` redémarre en boucle avec le message cité dans [Sur un PC](#sur-un-pc-windows-macos-linux). Bloc [Se connecter depuis un autre poste](#se-connecter-depuis-un-autre-poste) avec l'adresse réseau de l'hôte, sur un volume neuf : `GET /api/v1/system/info` et la politique de sécurité du contenu nomment l'émetteur à l'adresse réseau, le royaume importé porte cet émetteur, accepte les adresses de retour `http://<adresse>:<port>/` et `http://127.0.0.1:<port>/argos/retour` et refuse `http://localhost:<port>/`.
- **Non vérifié** : l'installation sur une machine vierge ; le démarrage réel sur le NAS, dont la prise en compte de `COMPOSE_PROFILES` par Container Manager ; la connexion du portail et du client desktop depuis un second poste ; l'emballage du client desktop avec les adresses d'un serveur distant ; la réception d'un e-mail par un relais SMTP réel (variables SMTP et adresse publique relevées dans le conteneur seulement). Ces vérifications forment la recette R-8 de [`recette-poste.md`](../../project/validation/recette-poste.md).
