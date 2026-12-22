# Durcir un royaume `argos` déjà importé, pas à pas

Keycloak n'importe le royaume livré qu'au premier démarrage sur une base `keycloak` vide. Une installation existante
garde ses réglages : ce guide les aligne sur ceux du royaume livré
([`argos-realm.json`](../../../deploiement/keycloak/argos-realm.json), résumé dans
[Royaume déjà importé](synology-et-pc.md#royaume-déjà-importé)). Une installation neuve n'a rien à régler.

Les captures viennent de Keycloak 26.7.4 (relevé du 2026-12-03), console en anglais, pour une instance ouverte sur `http://localhost:8088`.

## Avant de commencer

1. Sauvegardez les bases `argos` et `keycloak` ([Sauvegarder](synology-et-pc.md#4-sauvegarder)).
2. Relevez l'adresse publique d'Argos, notée `<ARGOS_PUBLIC_URL>` ci-dessous : la variable du même nom de `.env`, ou à
   défaut `http://localhost:` suivi d'`ARGOS_PORT` (`8080` sans réglage). Sur les captures : `http://localhost:8088`.
3. Ouvrez la console d'administration : depuis la machine qui héberge Argos, <http://localhost:8180/admin> (port
   `ARGOS_KEYCLOAK_PORT`) ; depuis un autre poste, `<ARGOS_KEYCLOAK_PUBLIC_URL>/admin`, si Keycloak est
   [ouvert au réseau](synology-et-pc.md#se-connecter-depuis-un-autre-poste).
   Identifiant : `ARGOS_KEYCLOAK_ADMIN`, par défaut `admin`. Mot de passe : `ARGOS_KEYCLOAK_ADMIN_MOT_DE_PASSE`.

Chaque écran s'enregistre séparément, avec son bouton **Save**. Sur une fenêtre étroite, le menu de gauche s'ouvre par
l'icône ☰.

## 1. Choisir le royaume `argos`

**Manage realms** › `argos`. La mention **Current realm** doit suivre `argos`, et non `master` : tous les réglages
ci-dessous portent sur ce royaume.

![Liste des royaumes de la console, argos marqué comme royaume courant](images/keycloak/01-royaume-argos.png)

## 2. Fermer les adresses du client `argos-ui`

**Clients** › `argos-ui` › onglet **Settings** › section **Access settings**.

| Champ | Valeurs, une par ligne |
|---|---|
| Valid redirect URIs | `<ARGOS_PUBLIC_URL>/` et `http://127.0.0.1/argos/retour` |
| Valid post logout redirect URIs | `<ARGOS_PUBLIC_URL>/` |
| Web origins | `<ARGOS_PUBLIC_URL>` (sans barre finale) et `app://argos` |

Chaque champ ne garde que les valeurs du tableau : supprimez toute autre ligne avec son bouton ⊖, en particulier
celles qui contiennent le joker `*`. `http://127.0.0.1/argos/retour` et `app://argos` servent le client desktop.

![Adresses de retour, adresse après déconnexion et origines web du client argos-ui](images/keycloak/02-client-argos-ui.jpg)

## 3. Protéger contre la force brute

**Realm settings** › **Security defenses** › **Brute force detection**.

| Champ | Valeur |
|---|---|
| Brute Force Mode | `Lockout temporarily` |
| Max login failures | `5` |
| Strategy to increase wait time | `Multiple` |
| Wait increment | `1` Minutes |
| Max wait | `15` Minutes |

Les autres champs gardent la valeur proposée par Keycloak.

![Détection de la force brute : blocage temporaire après cinq échecs](images/keycloak/03-force-brute.jpg)

## 4. Définir la politique de mot de passe

**Authentication** › **Policies** › **Password policy**. Ajoutez chaque règle par la liste **Add policy**.

| Règle | Valeur |
|---|---|
| Minimum Length | `12` |
| Not Username | activée |
| Not Email | activée |
| Not Recently Used | `3` |

La politique s'applique à chaque nouveau mot de passe ; un mot de passe existant reste accepté jusqu'à son changement.

![Politique de mot de passe : douze caractères, ni identifiant ni e-mail, trois derniers refusés](images/keycloak/04-politique-mot-de-passe.jpg)

## 5. Exiger TLS hors du réseau local

**Realm settings** › **General** › **Require SSL** : `External requests`. Le clair n'est alors accepté que depuis le
réseau local et la machine elle-même.

Un royaume réglé sur `All requests`, plus strict, garde ce réglage : c'est celui d'une instance en
[HTTPS derrière un reverse proxy](synology-et-pc.md#https-derrière-le-reverse-proxy).

![Réglage Require SSL sur External requests](images/keycloak/05-ssl-requis.jpg)

## 6. Changer le mot de passe provisoire de l'administrateur

Si le compte `ARGOS_ADMIN_EMAIL` emploie encore `ARGOS_ADMIN_MOT_DE_PASSE_INITIAL` : **Users** › ce compte ›
**Required user actions** : ajoutez `Update Password`, puis **Save**. Keycloak exige un nouveau mot de passe, conforme à
la politique de l'étape 4, à la connexion suivante. Un compte dont le mot de passe a été choisi par son titulaire n'a
rien à changer.

## Vérifier

1. Sur `<ARGOS_PUBLIC_URL>`, déconnectez-vous puis reconnectez-vous.
2. Faites de même dans le client desktop.
3. Contrôlez les adresses de retour (PowerShell). Mettez vos adresses dans les deux premières lignes : `<ARGOS_PUBLIC_URL>`
   et l'adresse de Keycloak. Les deux premiers résultats sont `200`, le troisième `400` :

   ```powershell
   $argos = 'http://localhost:8088'
   $keycloak = 'http://localhost:8180'
   $base = "$keycloak/realms/argos/protocol/openid-connect/auth?client_id=argos-ui&response_type=code&scope=openid&code_challenge=E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM&code_challenge_method=S256"
   foreach ($retour in "$argos/", 'http://127.0.0.1:50000/argos/retour', "$argos/autre") { "$retour -> $(curl.exe -s -o NUL -w '%{http_code}' "$base&redirect_uri=$retour")" }
   ```

`node scripts/verifier-royaume.mjs` contrôle le fichier du royaume livré, pas le royaume en service.

## En cas d'échec

| Symptôme | Cause et remède |
|---|---|
| Keycloak affiche `Invalid parameter: redirect_uri` | L'adresse ouverte dans le navigateur diffère d'`<ARGOS_PUBLIC_URL>` (`127.0.0.1` et `localhost` sont deux adresses distinctes). Ouvrez le portail par `<ARGOS_PUBLIC_URL>`, ou corrigez l'étape 2. |
| Argos affiche « La connexion n’a pas pu aboutir auprès du fournisseur d’identité. » | Vérifiez les **Web origins** de l'étape 2 : `<ARGOS_PUBLIC_URL>` sans barre finale, et `app://argos`. |
| Le mot de passe est refusé après plusieurs essais | Le compte est bloqué temporairement, 15 minutes au plus : attendez avant de réessayer. |
| Keycloak refuse un nouveau mot de passe | Il ne respecte pas la politique de l'étape 4. |
