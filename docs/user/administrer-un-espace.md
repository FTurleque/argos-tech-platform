# Administrer un espace

Un espace réunit des membres autour de projets, d'un radar et d'abonnements d'équipe. Rien de ce qu'il contient n'est visible en dehors de ses membres, pas même pour l'administrateur de la plateforme s'il n'en fait pas partie.

## Rôles

| Action | Lecteur | Contributeur | Administrateur |
|---|---|---|---|
| consulter projets, radar, fiches validées | oui | oui | oui |
| importer un inventaire, changer l'état de traitement d'un impact | non | oui | oui |
| créer un projet, rattacher un dépôt, gérer membres, invitations, réglages, radar et domaines | non | non | oui |

Deux rôles s'ajoutent, sans donner accès à d'autres espaces :

- l'**expert** d'un domaine réglementaire, désigné par l'administrateur parmi les contributeurs et les administrateurs ;
- l'**administrateur de la plateforme**, qui suit les sources communes et l'intégrité des impacts.

## Créer un espace et inviter

1. Icône de paramétrage › « Espaces » : saisissez un nom, puis « Créer l'espace ». Vous en êtes l'administrateur.
2. Ouvrez l'espace, puis « Invitations » : adresse e-mail et rôle.
3. Prévenez vous-même la personne : ARGOS n'envoie pas d'e-mail d'invitation. L'invitation vaut 14 jours.

La personne a aussi besoin d'un compte chez le fournisseur d'identité. Avec le Keycloak fourni, l'exploitant le crée : [Ajouter des utilisateurs](deploiement/synology-et-pc.md#ajouter-des-utilisateurs).

Un espace garde 50 invitations en attente au plus, une par adresse. Le seul administrateur d'un espace en nomme un autre avant de partir.

## Suivre un projet

1. Ouvrez « Inventaire », créez le projet, puis rattachez son dépôt GitHub ou GitLab.
2. Importez l'inventaire. ARGOS lit de préférence la **SBOM CycloneDX** produite par l'intégration continue du dépôt : elle contient aussi les dépendances indirectes. Sans SBOM, il lit les manifestes de dépendances, moins complets.
3. Contrôlez les « composants écartés » : sans identifiant de paquet, un composant n'est comparé à aucun avis.

L'import se refait ensuite chaque jour. Un projet peut avoir plusieurs dépôts : son inventaire est leur réunion.

## Traiter un impact

ARGOS compare le paquet et la version de chaque composant aux avis publiés. Un même inventaire donne toujours le même résultat.

| Niveau | Sens |
|---|---|
| exact | le paquet et la version sont touchés, d'après une SBOM à jour |
| probable | même constat, mais l'inventaire vient des manifestes ou d'une SBOM ancienne |
| à vérifier | la donnée ne suffit pas à conclure ; aucune alerte immédiate |

Un impact est `ouvert`, `confirmé`, `écarté` ou `résolu`, et son historique est conservé. Écarté ou résolu, il ne produit plus d'alerte. ARGOS résout lui-même un impact devenu sans objet, par exemple après la montée de version du composant.

## Tenir le radar

Ouvrez l'espace, puis « Radar » :

- le **référentiel** dit, technologie par technologie, son statut, la version recommandée et pourquoi. Changer un statut ou une version recommandée prévient les membres dont un projet l'emploie ;
- les **échéances** annoncent les sorties et les fins de support ;
- les **dettes de version** listent les composants dont la version n'est plus maintenue ;
- les **suggestions** viennent de l'IA et attendent votre décision : elles ne changent rien tant que vous ne les acceptez pas.

Les jours de rappel se règlent dans la page de l'espace.

## Suivre des textes officiels

1. Dans « Réglementaire », créez un domaine, puis ses règles, par exemple un mot du titre.
2. Désignez au moins un expert : sans lui, aucune fiche n'est validée.
3. L'expert relit chaque fiche, la corrige, puis la valide ou la rejette. Sa décision est définitive.

Avant la validation, seuls les experts du domaine voient la fiche. Une règle nouvelle ne s'applique qu'aux textes collectés ensuite. Une fiche informe : elle n'est pas un avis juridique.

La liste montre 200 fiches au plus, les plus récentes. Quand il en existe d'autres, un message l'annonce sous la liste : filtrez par domaine, ou par état si vous êtes expert, pour voir les plus anciennes.

## Voir aussi

[Le portail, page par page](portail.md#espaces) montre ces écrans.
