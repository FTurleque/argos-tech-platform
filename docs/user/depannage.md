# Dépannage

Cherchez le message ou le symptôme, puis suivez la colonne de droite.

## Connexion

| Symptôme | Cause et solution |
|---|---|
| « Connexion impossible depuis une adresse non sécurisée » | le portail est ouvert en `http://` depuis un autre poste. Ouvrez-le à son adresse `https://` : [Se connecter depuis un autre poste](deploiement/synology-et-pc.md#se-connecter-depuis-un-autre-poste) |
| « Accès refusé : aucun compte ARGOS » | votre identité est reconnue, mais aucune invitation n'attend votre adresse. Demandez-en une, et vérifiez que l'adresse est la même et qu'elle est vérifiée |
| connexion refusée après plusieurs essais | cinq échecs bloquent le compte, d'abord une minute, puis plus longtemps à chaque série. Attendez, ou faites réinitialiser le mot de passe |
| connexion demandée à chaque rechargement | c'est voulu : la session n'est gardée qu'en mémoire |
| « Cette page n'a pas pu se charger » | ARGOS a été mis à jour pendant que la page était ouverte, ou le réseau est coupé. Choisissez « Recharger », puis reconnectez-vous |

## Veille

| Symptôme | Cause et solution |
|---|---|
| un abonnement ne donne rien | il est suspendu, ou « Masqué » parce que son profil n'est plus actif : voyez « Mes abonnements » |
| un élément attendu manque dans « Ma veille » | il peut être dans « Actualités », ou relever d'un autre profil que celui affiché |
| « Résumé non disponible pour le moment » | l'IA est désactivée, occupée ou a atteint son plafond du jour. Les faits restent complets |
| plus d'alerte ni de résumé pour un abonnement | son profil est désactivé : réactivez-le dans « Profils ». Les abonnements sont conservés, mais un élément déjà retiré d'un résumé ne revient pas |
| une source est « en erreur » | la page « Sources » donne son état. ARGOS réessaie seul |
| un projet n'a aucun impact | contrôlez dans « Inventaire » que le dernier import a réussi et que ses composants ne sont pas tous écartés |
| aucun e-mail | votre adresse doit être vérifiée par le fournisseur d'identité, et l'exploitant doit avoir réglé le relais ([E-mails et forges](deploiement/synology-et-pc.md#e-mails-et-forges)). Un résumé sans nouveauté n'est pas envoyé |

## Client desktop

| Symptôme | Cause et solution |
|---|---|
| « Hors ligne : serveur ARGOS injoignable » | le serveur est arrêté, ou `ARGOS_API_URL` désigne une autre adresse |
| « Lien non ouvert : seules les adresses https sont autorisées » à la connexion | l'émetteur est en `http` sur une autre machine. Il doit être publié en `https` |
| la connexion aboutit dans le navigateur, pas dans le client | plus de cinq minutes se sont écoulées, ou `ARGOS_OIDC_URL` diffère de l'émetteur du serveur. Corrigez, puis recommencez depuis le client |
| une page ne s'affiche pas après une mise à jour du serveur | le client est trop ancien : installez la dernière version |
| « Windows a protégé votre ordinateur » | l'installeur n'est pas signé. [Vérifiez son origine](client-desktop.md#installer) avant de passer outre |
| aucune notification | vérifiez « Poste » dans l'icône de paramétrage, puis les réglages de notification du système |

## Assistant IA (MCP)

| Réponse | Cause et solution |
|---|---|
| 401 | le jeton manque ou a expiré : [demandez-en un nouveau](assistant-ia.md#connecter-lassistant) |
| `NON_AUTORISE` | cette identité n'a pas de compte ARGOS |
| `INTROUVABLE` | la ressource n'existe pas, ou vous n'y avez pas accès |
| `PARAMETRES_INVALIDES` | un paramètre manque ou sort de ses bornes |
| `LIMITE_DEBIT` | trop d'appels en une minute : attendez |
| `INDISPONIBLE` | ARGOS ne joint pas ses données : prévenez l'exploitant |

## Serveur

Pour la personne qui exploite ARGOS.

| Symptôme | Cause et solution |
|---|---|
| `docker compose` refuse de démarrer et nomme une variable | un mot de passe obligatoire manque dans `.env` |
| `argos` redémarre en boucle et son journal cite `argos.ui.oidc.emetteur` | `ARGOS_OIDC_URL` manque : [Choisir le fournisseur d'identité](deploiement/synology-et-pc.md#choisir-le-fournisseur-didentité) |
| `keycloak` redémarre en boucle | une variable obligatoire du profil `idp-local` manque. `docker compose logs keycloak` la nomme |
| `postgres` s'arrête sur « Démarrage refusé : le volume contient des données PostgreSQL… » | l'image ne correspond plus aux données. Ne supprimez pas le volume : [Monter de version majeure](deploiement/synology-et-pc.md#monter-de-version-majeure-de-postgresql) |
| une adresse changée dans `.env` reste sans effet sur la connexion | le royaume n'est importé qu'une fois : [Royaume déjà importé](deploiement/synology-et-pc.md#royaume-déjà-importé) |
| une tâche ou une source semble en retard | « Sources officielles » dans l'icône de paramétrage, puis [Lire les journaux et les métriques](deploiement/synology-et-pc.md#lire-les-journaux-et-les-métriques) |

## Demander de l'aide

Notez l'heure, la page et le message. L'exploitant retrouve une requête dans le journal par l'identifiant de l'en-tête `X-Request-Id` de sa réponse. N'envoyez jamais un jeton, un mot de passe ni le fichier `.env`.
