# Durcir un royaume `argos` déjà importé, pas à pas

Keycloak n'importe le royaume livré qu'au premier démarrage sur une base `keycloak` vide. Une installation existante
garde ses réglages : ce guide les aligne sur ceux du royaume livré
([`argos-realm.json`](../../deploiement/keycloak/argos-realm.json), résumé dans
[Royaume déjà importé](synology-et-pc.md#royaume-déjà-importé)). Une installation neuve n'a rien à régler.

Les captures viennent de Keycloak 26.7.4, console en anglais, pour une instance ouverte sur `http://localhost:8088`.

## Avant de commencer

1. Sauvegardez les bases `argos` et `keycloak` ([Sauvegarder](synology-et-pc.md#4-sauvegarder)).
2. Relevez l'adresse publique d'Argos, notée `<ARGOS_PUBLIC_URL>` ci-dessous : la variable du même nom de `.env`, ou à
   défaut `http://localhost:` suivi d'`ARGOS_PORT` (`8080` sans réglage). Sur les captures : `http://localhost:8088`.
3. Ouvrez la console d'administration, par défaut <http://localhost:8180/admin> (port `ARGOS_KEYCLOAK_PORT`).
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

Aucune adresse ne contient de joker `*`. `http://127.0.0.1/argos/retour` et `app://argos` servent le client desktop.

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

![Réglage Require SSL sur External requests](images/keycloak/05-ssl-requis.jpg)

## Vérifier

1. Sur `<ARGOS_PUBLIC_URL>`, déconnectez-vous puis reconnectez-vous.
2. Faites de même dans le client desktop.
3. Contrôlez les adresses de retour (PowerShell ; adaptez le port et l'adresse). Les deux premières lignes répondent
   `200`, la troisième `400` :

   ```powershell
   $base = 'http://localhost:8180/realms/argos/protocol/openid-connect/auth?client_id=argos-ui&response_type=code&scope=openid&code_challenge=E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM&code_challenge_method=S256'
   foreach ($retour in 'http://localhost:8088/', 'http://127.0.0.1:50000/argos/retour', 'http://localhost:8088/autre') { "$retour -> $(curl.exe -s -o NUL -w '%{http_code}' "$base&redirect_uri=$retour")" }
   ```

`node scripts/verifier-royaume.mjs` contrôle le fichier du royaume livré, pas le royaume en service.

## En cas d'échec

| Symptôme | Cause et remède |
|---|---|
| Keycloak affiche `Invalid parameter: redirect_uri` | L'adresse ouverte dans le navigateur diffère d'`<ARGOS_PUBLIC_URL>` (`127.0.0.1` et `localhost` sont deux adresses distinctes). Ouvrez le portail par `<ARGOS_PUBLIC_URL>`, ou corrigez l'étape 2. |
| Le mot de passe est refusé après plusieurs essais | Le compte est bloqué temporairement, 15 minutes au plus : attendez avant de réessayer. |
| Keycloak refuse un nouveau mot de passe | Il ne respecte pas la politique de l'étape 4. |
