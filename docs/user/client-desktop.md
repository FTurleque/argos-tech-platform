# Client desktop

Le client desktop affiche le même ARGOS que le portail. Il ajoute les notifications du poste, un compteur d'alertes et une icône dans la zone de notification. Il existe pour Windows et pour Linux (AppImage), et il a besoin d'un serveur ARGOS.

## Installer

1. Téléchargez l'installeur depuis la page des [versions publiées](https://github.com/FTurleque/argos-tech-platform/releases) : `ARGOS-Setup-<version>.exe` pour Windows, `ARGOS-<version>.AppImage` pour Linux.
2. Vérifiez l'origine du fichier. Les installeurs ne sont pas signés, et Windows affiche « Windows a protégé votre ordinateur » :

   ```powershell
   gh attestation verify ARGOS-Setup-<version>.exe --repo FTurleque/argos-tech-platform
   ```

3. Lancez l'installeur. Sous Linux, rendez d'abord le fichier exécutable.

Prenez une version du client publiée en même temps que celle de votre serveur, ou plus récente.

## Indiquer le serveur

Installé tel quel, le client vise un ARGOS sur le même poste (`http://localhost:8080`). Pour un autre serveur, définissez deux variables d'environnement, puis relancez le client. Demandez les valeurs à la personne qui administre ARGOS :

| Variable | Valeur |
|---|---|
| `ARGOS_API_URL` | adresse du portail, par exemple `https://argos.votre-domaine` |
| `ARGOS_OIDC_URL` | émetteur public, par exemple `https://auth.votre-domaine/realms/argos` |

Sous Windows :

```powershell
setx ARGOS_API_URL "https://argos.votre-domaine"
```

```powershell
setx ARGOS_OIDC_URL "https://auth.votre-domaine/realms/argos"
```

Hors du poste lui-même, les deux adresses sont en `https` : le client refuse d'ouvrir la connexion en `http`.

## Se connecter

« Se connecter » ouvre votre navigateur habituel. Une fois connecté, revenez au client : il reçoit la connexion seul. Il l'attend cinq minutes au plus.

Le client ne conserve aucune connexion sur le disque : elle se refait après chaque fermeture complète.

## Au quotidien

- **Fermer la fenêtre ne quitte pas ARGOS.** Le client reste dans la zone de notification pour recevoir les alertes. Pour l'arrêter, choisissez « Quitter ARGOS » dans le menu de l'icône.
- **Notifications.** Elles ne montrent ni titre d'avis ni nom de projet : un écran verrouillé ne révèle rien. Un clic ouvre l'alerte dans ARGOS.
- **Coupure.** « Hors ligne : serveur ARGOS injoignable » s'affiche. Au retour de la connexion, un bandeau compte les alertes émises entre-temps.
- **Réglages du poste.** Icône de paramétrage, « Poste » : notifications et démarrage avec la session (indisponible sous Linux).

## Mettre à jour

Au démarrage, le client cherche une version plus récente et l'annonce par une notification qui ouvre sa page. Il ne télécharge et n'installe rien : installez la nouvelle version par-dessus l'ancienne, les réglages du poste sont conservés. `ARGOS_MISE_A_JOUR=off` coupe cette recherche.

Mettez à jour le serveur avant les postes : face à un serveur plus ancien, un client récent n'annonce pas qu'il reste des fiches réglementaires au-delà des 200 affichées.

Un problème : voir [Dépannage](depannage.md#client-desktop). Préparer un installeur pour un parc de postes : [guide de déploiement](deploiement/synology-et-pc.md#client-desktop).
