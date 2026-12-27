# abonnements-veille Specification

## Purpose
Permettre à chaque utilisateur de recevoir le socle de veille de son équipe et d'y ajouter une veille personnelle, sans que ces préférences modifient ses droits d'accès. Fiche : [/docs/specifications/abonnements-veille.md](/docs/specifications/abonnements-veille.md).

## Requirements

### Requirement: ABO-01 Portée d'un abonnement
Le système DOIT (MUST) attribuer à chaque abonnement de veille exactement une portée : `TEAM`, socle défini pour une équipe, ou `PERSONAL`, veille ajoutée par un utilisateur.
Source : baseline v2.4 §4 ; arc42 §5.4 ; arc42 §8.2. Statut : [EXIGENCE].

#### Scenario: ABO-01-S1 Abonnement sans portée refusé
- **GIVEN** une demande de création d'abonnement qui ne précise pas de portée
- **WHEN** le système valide la demande
- **THEN** la création est refusée avec un message indiquant la portée manquante
- **AND** aucun abonnement n'est créé

### Requirement: ABO-02 Attributs obligatoires d'un abonnement
Le système DOIT (MUST) refuser la création d'un abonnement dépourvu de l'un des attributs suivants : portée, propriétaire (équipe ou utilisateur), filtres, canal et fréquence, caractère obligatoire ou facultatif ; il enregistre la date de création et l'état.
Source : arc42 §8.2. Statut : [EXIGENCE].

#### Scenario: ABO-02-S1 Abonnement complet
- **GIVEN** une demande d'abonnement `PERSONAL` qui précise propriétaire, filtres, canal, fréquence et caractère facultatif
- **WHEN** l'utilisateur propriétaire la soumet
- **THEN** l'abonnement est créé avec sa date de création et son état

#### Scenario: ABO-02-S2 Filtre manquant
- **GIVEN** une demande d'abonnement sans filtre
- **WHEN** le système valide la demande
- **THEN** la création est refusée avec un message indiquant l'attribut manquant
- **AND** aucun abonnement n'est créé

### Requirement: ABO-03 Socle d'équipe hérité
Le système DOIT (MUST) appliquer à chaque utilisateur les abonnements `TEAM` de l'équipe à laquelle il appartient, sans action de sa part.
Source : baseline v2.4 §4 ; arc42 §4.2 (P7). Statut : [EXIGENCE].

#### Scenario: ABO-03-S1 Nouveau membre d'équipe
- **GIVEN** une équipe disposant d'abonnements `TEAM`
- **WHEN** un utilisateur rejoint cette équipe
- **THEN** sa veille inclut les éléments correspondant aux abonnements `TEAM` de l'équipe

### Requirement: ABO-04 Veille personnelle libre
Le système DOIT (MUST) permettre à un utilisateur de créer des abonnements `PERSONAL` sur des technologies, éditeurs, thèmes, domaines ou sources sans lien avec les projets de son équipe.
Source : baseline v2.4 §4 ; arc42 §8.2. Statut : [EXIGENCE].

#### Scenario: ABO-04-S1 Technologie hors périmètre de l'équipe
- **GIVEN** un développeur de l'équipe RH dont aucun projet n'utilise Rust
- **WHEN** il crée un abonnement `PERSONAL` sur Rust
- **THEN** l'abonnement est créé
- **AND** sa veille inclut les éléments de veille externes relatifs à Rust

### Requirement: ABO-05 Aucun droit accordé par un abonnement
Le système NE DOIT PAS (MUST NOT) donner accès, au titre d'un abonnement de veille, à un projet ou à une donnée interne situés hors du périmètre autorisé de l'utilisateur ; l'autorisation reste déterminée uniquement par ses rôles.
Source : baseline v2.4 §4 ; arc42 §5.4, §5.5 (règle 6), §8.2 ; SEC-0055. Statut : [EXIGENCE].

#### Scenario: ABO-05-S1 Technologie utilisée par un projet d'une autre équipe
- **GIVEN** un utilisateur de l'espace A abonné à titre `PERSONAL` à une technologie utilisée par un projet de l'espace B
- **AND** un signal de sécurité qui impacte ce projet de l'espace B
- **WHEN** l'utilisateur consulte sa veille
- **THEN** le signal de sécurité public relatif à la technologie est restitué
- **AND** l'impact sur le projet de l'espace B n'est pas restitué

#### Scenario: ABO-05-S2 Filtre désignant un projet non autorisé
- **GIVEN** un utilisateur sans droit sur le projet P
- **WHEN** il crée un abonnement `PERSONAL` dont le filtre désigne le projet P
- **THEN** aucune donnée interne du projet P ne lui est restituée par cet abonnement
- **AND** ses rôles et autorisations sont inchangés

### Requirement: ABO-06 Socle d'équipe administré et obligatoire ou facultatif
Le système DOIT (MUST) réserver la création d'un abonnement `TEAM` à un administrateur de l'espace de l'équipe, refuser qu'un utilisateur quitte un abonnement `TEAM` obligatoire, et permettre à un utilisateur de quitter un abonnement `TEAM` facultatif sans effet sur les autres membres.
Source : décision du porteur du projet du 2026-11-16 (question Q-5) ; SEC-0055. Statut : [EXIGENCE].

#### Scenario: ABO-06-S1 Création d'un abonnement TEAM par un non-administrateur
- **GIVEN** un membre de l'espace qui n'en est pas administrateur
- **WHEN** il demande la création d'un abonnement `TEAM` pour cet espace
- **THEN** la demande est refusée par une réponse 403 (ABO-09) et le refus est journalisé
- **AND** aucun abonnement n'est créé

#### Scenario: ABO-06-S2 Abonnement TEAM obligatoire
- **GIVEN** un abonnement `TEAM` obligatoire de l'équipe d'un utilisateur
- **WHEN** l'utilisateur demande à le quitter
- **THEN** la demande est refusée
- **AND** sa veille inclut toujours les éléments de cet abonnement

#### Scenario: ABO-06-S3 Abonnement TEAM facultatif
- **GIVEN** un abonnement `TEAM` facultatif de l'équipe d'un utilisateur
- **WHEN** l'utilisateur demande à le quitter
- **THEN** l'abonnement ne s'applique plus à cet utilisateur
- **AND** il s'applique toujours aux autres membres de l'équipe

### Requirement: ABO-07 Abonnement actif ou suspendu
Le système DOIT (MUST) donner à chaque abonnement l'état `actif` ou `suspendu` ; suspendre un abonnement DOIT (MUST) conserver ses critères, son canal et sa fréquence et arrêter les notifications qui en découlent, et sa réactivation DOIT (MUST) les rétablir. Seuls le propriétaire d'un `PERSONAL` ou un administrateur de l'espace d'un `TEAM` suspendent ou réactivent.
Source : décision J7 du porteur du projet (2026-11-19, Q-ABO-1) ; ABO-06 (décision Q-5). Statut : [EXIGENCE].

#### Scenario: ABO-07-S1 Suspension d'un abonnement personnel
- **GIVEN** un abonnement `PERSONAL` actif de `jules` avec deux critères `PACKAGE` et le canal `EMAIL`
- **WHEN** `jules` suspend cet abonnement puis qu'un signal correspondant à ses critères est corrélé
- **THEN** l'abonnement est `suspendu` avec ses deux critères, son canal et sa fréquence inchangés
- **AND** aucune alerte ni mention dans un résumé n'est produite au titre de cet abonnement

#### Scenario: ABO-07-S2 Réactivation
- **GIVEN** un abonnement `PERSONAL` suspendu de `jules`
- **WHEN** `jules` le réactive puis qu'un nouveau signal correspondant est corrélé
- **THEN** l'abonnement est `actif` avec les mêmes critères
- **AND** une alerte est produite pour ce nouveau signal, et aucune pour les signaux corrélés pendant la suspension

#### Scenario: ABO-07-S3 Suspension d'un TEAM par un non-administrateur
- **GIVEN** un abonnement `TEAM` actif de l'espace A et un membre `CONTRIBUTEUR` de l'espace A
- **WHEN** ce membre demande la suspension de l'abonnement
- **THEN** la demande est refusée par une réponse 403 journalisée
- **AND** l'abonnement reste `actif`

#### Scenario: ABO-07-S4 Abonnements suspendus listés à leur propriétaire
- **GIVEN** un abonnement `PERSONAL` actif et un abonnement `PERSONAL` suspendu de `jules`
- **WHEN** `jules` consulte la liste de ses abonnements
- **THEN** les deux abonnements sont restitués, chacun avec son état

### Requirement: ABO-08 Suppression distincte de la suspension
Le système DOIT (MUST) permettre au propriétaire d'un `PERSONAL` ou à un administrateur de l'espace d'un `TEAM` de supprimer un abonnement, actif ou suspendu ; la suppression DOIT (MUST) retirer définitivement l'abonnement, ses critères et les retraits de ses membres, sans possibilité de réactivation.
Source : décision J7 du porteur du projet (2026-11-19). Statut : [EXIGENCE].

#### Scenario: ABO-08-S1 Suppression d'un abonnement suspendu
- **GIVEN** un abonnement `PERSONAL` suspendu de `jules`
- **WHEN** `jules` le supprime
- **THEN** l'abonnement n'est plus restitué dans ses abonnements
- **AND** une demande de réactivation de cet abonnement est refusée par une réponse 404

#### Scenario: ABO-08-S2 Suppression par un autre utilisateur
- **GIVEN** un abonnement `PERSONAL` de `jules`
- **WHEN** `ines` demande sa suppression
- **THEN** la demande est refusée par une réponse 404 sans révéler l'abonnement
- **AND** l'abonnement est inchangé

#### Scenario: ABO-08-S3 Suppression d'un TEAM facultatif quitté par des membres
- **GIVEN** un abonnement `TEAM` facultatif de l'espace A que deux membres ont quitté
- **WHEN** un administrateur de l'espace A le supprime
- **THEN** l'abonnement et les deux retraits sont supprimés
- **AND** aucun membre de l'espace A ne le voit plus

### Requirement: ABO-09 Création d'un abonnement d'équipe refusée au non-membre
Le système DOIT (MUST) répondre 404 à la création d'un abonnement `TEAM` demandée par un compte qui n'est pas membre de l'espace, que l'espace existe ou non, et 403 à un membre non administrateur ; chaque refus est journalisé et aucun abonnement n'est créé.
Source : convention des refus (`comptes-acces`) ; DÉCISION — porteur du projet, 2026-12-01. Statut : [EXIGENCE].

#### Scenario: ABO-09-S1 Non-membre
- **GIVEN** un compte qui n'est pas membre de l'espace E
- **WHEN** il demande un abonnement `TEAM` pour E, ou pour un identifiant d'espace inconnu
- **THEN** la réponse est 404 et aucun abonnement n'est créé

#### Scenario: ABO-09-S2 Membre non administrateur
- **GIVEN** un lecteur de l'espace E
- **WHEN** il demande un abonnement `TEAM` pour E
- **THEN** la réponse est 403 et aucun abonnement n'est créé

### Requirement: ABO-13 Vue « Mes abonnements »
L'IHM DOIT (MUST) offrir un menu « Mes abonnements » qui liste les abonnements de l'utilisateur avec leur état et les actions permises (ABO-07, ABO-08). « Ma veille » NE DOIT PAS (MUST NOT) les lister.
Source : porteur du projet, 2026-12-05 ; ABO-07 ; ABO-08. Statut : [EXIGENCE].

#### Scenario: ABO-13-S1 Liste et actions
- **GIVEN** un utilisateur avec un abonnement actif et un abonnement suspendu
- **WHEN** il ouvre « Mes abonnements »
- **THEN** les deux sont listés avec leur état et leurs actions
- **AND** « Ma veille » n'en montre aucune liste

#### Scenario: ABO-13-S2 Suppression confirmée
- **WHEN** l'utilisateur demande la suppression d'un abonnement personnel puis la confirme dans la page
- **THEN** l'abonnement disparaît de la liste et la suppression est annoncée

#### Scenario: ABO-13-S3 Aucun abonnement
- **GIVEN** un utilisateur sans abonnement
- **WHEN** il ouvre « Mes abonnements »
- **THEN** la page indique qu'il n'a aucun abonnement

#### Scenario: ABO-13-S4 Lecture en échec
- **GIVEN** une lecture des abonnements refusée par le serveur
- **WHEN** l'utilisateur ouvre « Mes abonnements »
- **THEN** la page affiche l'échec et propose de réessayer, sans annoncer une liste vide

### Requirement: ABO-11 Filtre entité
Le système DOIT (MUST) accepter dans un abonnement personnel un filtre `ENTITE` de valeur `<source>:<identifiant>` (ENT-01), avec pour options les types d'événements, le territoire (code pays ISO 3166-1) et, pour une personne, les fonctions, et DOIT (MUST) l'interpréter à chaque restitution comme les événements et articles rattachés à l'entité qui respectent ses options.
Source : catalogue étendu du 2026-11-29 ; ENT-03 ; ABO-04 ; ADR-0045 (Accepté). Statut : [EXIGENCE].

#### Scenario: ABO-11-S1 Options appliquées
- **GIVEN** un abonnement `ENTITE=tmdb-film:348` avec le territoire `FR` et le seul type « Sorties »
- **WHEN** l'abonnement est restitué
- **THEN** seules les sorties en France de ce film sont retenues

#### Scenario: ABO-11-S2 Abonnement d'équipe
- **WHEN** un administrateur d'espace crée un abonnement d'équipe au filtre `ENTITE`
- **THEN** la création est refusée par une réponse 400 nommant le filtre

#### Scenario: ABO-11-S3 Identifiant mal formé
- **WHEN** un utilisateur crée un abonnement au filtre `ENTITE=star-wars`
- **THEN** la création est refusée par une réponse 400 nommant le filtre

### Requirement: ABO-10 Filtre sujet
Le système DOIT (MUST) accepter un filtre d'abonnement `SUJET` désignant un sujet du catalogue et DOIT (MUST) l'interpréter à chaque restitution selon la fiche courante du sujet : ses technologies, paquets et sources comme les filtres correspondants, sous sa règle de sélection (SUJ-09), ses produits du calendrier par leurs versions et fins de support.
Source : demande du porteur du projet, 2026-11-29 ; ABO-04 ; SUJ-03, SUJ-08 ; ARCH-0060 (Accepté). Statut : [EXIGENCE].

#### Scenario: ABO-10-S1 Fiche modifiée
- **GIVEN** un abonnement au filtre `SUJET=openjdk`, puis une version de la fiche `openjdk` qui ajoute le produit `amazon-corretto`
- **WHEN** l'abonnement est restitué
- **THEN** les versions et fins de support d'`amazon-corretto` sont restituées avec celles des autres produits de la fiche

#### Scenario: ABO-10-S2 Sujet inconnu à la création
- **WHEN** un utilisateur crée un abonnement au filtre `SUJET=inexistant`
- **THEN** la création est refusée par une réponse 400 nommant le filtre

#### Scenario: ABO-10-S3 Critères équivalents
- **GIVEN** une fiche `python` dont la seule technologie est `python`
- **WHEN** un abonnement au filtre `SUJET=python` et un abonnement au filtre `TECHNOLOGY=python` sont restitués
- **THEN** ils retiennent les mêmes signaux publics

#### Scenario: ABO-10-S4 Sujet retiré après la création
- **GIVEN** un abonnement au filtre `SUJET=kotlin` créé quand `kotlin` figurait au catalogue, puis une version du catalogue qui ne contient plus `kotlin`
- **WHEN** l'abonnement est restitué
- **THEN** le filtre `SUJET=kotlin` ne retient aucun élément

### Requirement: ABO-14 Abonnement personnel rattaché à un profil
Le système DOIT (MUST) rattacher chaque abonnement `PERSONAL` à exactement un profil publié au catalogue : le profil choisi à la création, sinon celui de l'objet suivi, actif ou non (profil du sujet (SUJ-03), `culture` pour une entité, `emploi` pour un baromètre), sinon `developpeur` s'il est actif, sinon le premier profil actif du catalogue. Son propriétaire DOIT (MUST) pouvoir le changer.
Source : porteur du projet, 2026-12-11 et 2026-12-12 ; PRF-22 ; ARCH-0060 (Accepté). Statut : [EXIGENCE].

#### Scenario: ABO-14-S1 Sujet suivi
- **WHEN** `bea` suit le sujet `docker`, du profil `developpeur`
- **THEN** l'abonnement créé est rattaché à `developpeur`

#### Scenario: ABO-14-S2 Changement de profil
- **GIVEN** un abonnement `PERSONAL` de `bea` rattaché à `developpeur`
- **WHEN** elle le rattache à `culture` dans « Mes abonnements »
- **THEN** ses éléments paraissent avec le profil `culture` et plus avec `developpeur`

#### Scenario: ABO-14-S3 Profil inconnu
- **WHEN** un utilisateur rattache un abonnement à un profil absent du catalogue
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE`
- **AND** l'abonnement est inchangé

#### Scenario: ABO-14-S4 Reprise des abonnements existants
- **GIVEN** avant la migration, un abonnement au sujet `docker` et un abonnement à un paquet npm de `bea`, dont les profils actifs sont `culture` et `developpeur`
- **WHEN** la migration est appliquée
- **THEN** l'abonnement au sujet est rattaché au profil du sujet et l'abonnement au paquet à `developpeur`

#### Scenario: ABO-14-S5 Abonnement d'un tiers
- **WHEN** un utilisateur tente de changer le profil de l'abonnement personnel d'un autre compte
- **THEN** la réponse est 404 et rien n'est modifié

#### Scenario: ABO-14-S6 Objet suivi d'un profil inactif
- **GIVEN** `bea`, dont le seul profil actif est `developpeur`
- **WHEN** elle s'abonne, sans nommer de profil, à une entité et à un baromètre
- **THEN** le premier abonnement est rattaché à `culture` et le second à `emploi`
- **AND** aucun des deux ne paraît avec le profil `developpeur`

### Requirement: ABO-15 Abonnement rattaché à un profil inactif
Rattaché à un profil inactif, l'abonnement DOIT (MUST) être conservé et masqué jusqu'à la réactivation, sauf d'une lecture sans profil demandé (PRF-02), et signalé dans « Mes abonnements ».
Source : porteur du projet, 2026-12-11 et 2026-12-12 ; PRF-22 ; ARCH-0060 (Accepté). Statut : [EXIGENCE].

#### Scenario: ABO-15-S1 Masquage et signalement
- **GIVEN** un abonnement `PERSONAL` de `bea` rattaché à un profil qu'elle n'a pas activé
- **WHEN** elle consulte sa veille avec un profil actif, puis ouvre « Mes abonnements »
- **THEN** les éléments retenus par cet abonnement ne paraissent pas dans la veille
- **AND** l'abonnement est conservé et signalé comme masqué

#### Scenario: ABO-15-S2 Réactivation du profil
- **GIVEN** un abonnement `PERSONAL` de `bea` masqué parce que son profil est inactif
- **WHEN** elle active ce profil
- **THEN** les éléments retenus par l'abonnement paraissent de nouveau avec ce profil
