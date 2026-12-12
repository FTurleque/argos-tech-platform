# Delta de spécification : profils-veille

## ADDED Requirements

### Requirement: PRF-22 Profil affiché
L'IHM DOIT (MUST) proposer, à gauche de la barre, une liste des profils actifs qui choisit le profil affiché dans « Ma veille » et « Actualités », et NE DOIT PAS (MUST NOT) l'afficher avec un seul profil actif. Le choix DOIT (MUST) être une préférence du compte, partagée entre portail web et desktop ; sans choix valable, le premier profil actif du catalogue s'applique.
Source : porteur, 2026-12-11 ; PRF-01 ; AFF-03. Statut : [EXIGENCE].

#### Scenario: PRF-22-S1 Deux profils actifs
- **GIVEN** `bea`, dont les profils actifs sont `developpeur` et `culture`, profil affiché `developpeur`
- **WHEN** elle choisit `culture` dans la liste
- **THEN** « Ma veille » et « Actualités » ne restituent que les éléments de `culture` et de ses abonnements rattachés à `culture`
- **AND** le desktop de `bea` affiche `culture` à sa prochaine ouverture

#### Scenario: PRF-22-S2 Un seul profil actif
- **GIVEN** un utilisateur dont le seul profil actif est `developpeur`
- **WHEN** il affiche n'importe quelle page
- **THEN** la barre ne montre aucune liste de profils

#### Scenario: PRF-22-S3 Profil affiché désactivé
- **GIVEN** `bea`, profil affiché `culture`
- **WHEN** elle désactive `culture` dans « Profils »
- **THEN** le profil affiché devient le premier de ses profils actifs restants

#### Scenario: PRF-22-S4 Clavier
- **WHEN** l'utilisateur atteint la liste par Tab et choisit un profil au clavier
- **THEN** la liste porte un nom accessible et la page annonce le profil affiché

## MODIFIED Requirements

### Requirement: PRF-02 Veille restituée comme l'union des profils actifs
Le système DOIT (MUST) restituer à un utilisateur, dans la limite de ses droits et sans doublon, les éléments du profil demandé, s'il est actif, et de ses abonnements `PERSONAL` rattachés à ce profil (ABO-14). Dans « Actualités » seulement, il DOIT (MUST) y joindre le socle commun à tous les profils : sources des sujets suivis par un abonnement `TEAM`, sources web personnelles et d'espace. Sans profil demandé, il DOIT (MUST) restituer l'union de ses profils actifs et de tous ses abonnements `PERSONAL`, avec les rubriques de chaque profil dont l'élément relève.
Source : ADR-0024 (Accepté) point 2 ; ADR-0051 (Accepté) ; ABO-04 ; porteur, 2026-12-11 et 2026-12-12. Statut : [EXIGENCE].

#### Scenario: PRF-02-S1 Élément commun à deux profils
- **GIVEN** un utilisateur dont les profils actifs sont `developpeur` et `expert-metier`
- **AND** un élément de veille qui relève des deux profils
- **WHEN** l'utilisateur consulte sa veille sans profil demandé
- **THEN** l'élément est restitué une seule fois
- **AND** il porte les rubriques des deux profils

#### Scenario: PRF-02-S2 Élément d'un profil inactif
- **GIVEN** un utilisateur dont le seul profil actif est `developpeur`
- **AND** un élément de veille qui ne relève que du profil `expert-metier`
- **WHEN** l'utilisateur consulte sa veille
- **THEN** l'élément n'est pas restitué

#### Scenario: PRF-02-S3 Source d'un abonnement personnel hors des profils actifs
- **GIVEN** un utilisateur dont le seul profil actif est `expert-metier`
- **AND** un abonnement `PERSONAL` de cet utilisateur, rattaché à `expert-metier`, qui retient un avis de sécurité
- **WHEN** l'utilisateur consulte sa veille
- **THEN** l'avis est restitué une seule fois, avec l'abonnement qui l'a retenu
- **AND** les éléments de son profil actif restent restitués avec leurs rubriques

#### Scenario: PRF-02-S4 Abonnement personnel dans la limite des droits
- **GIVEN** un utilisateur membre du seul espace A
- **AND** un abonnement `PERSONAL` de cet utilisateur qui vise un projet de l'espace B
- **WHEN** l'utilisateur consulte sa veille
- **THEN** aucun élément ni projet de l'espace B n'est restitué

#### Scenario: PRF-02-S5 Profil demandé
- **GIVEN** un utilisateur dont les profils actifs sont `developpeur` et `culture`
- **AND** un abonnement `PERSONAL` rattaché à `culture`
- **WHEN** il consulte sa veille avec le profil `developpeur`
- **THEN** seuls les éléments de `developpeur` et de ses abonnements rattachés à `developpeur` sont restitués
- **AND** l'élément retenu par l'abonnement rattaché à `culture` ne l'est pas

#### Scenario: PRF-02-S6 Profil demandé inactif ou inconnu
- **WHEN** l'utilisateur demande un profil qu'il n'a pas activé ou qui n'existe pas
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE`

#### Scenario: PRF-02-S7 Socle commun des actualités
- **GIVEN** un utilisateur dont les profils actifs sont `developpeur` et `culture`, sa source web personnelle et un abonnement `TEAM` de son espace à un sujet
- **WHEN** il consulte « Actualités » avec l'un puis l'autre profil
- **THEN** les articles de sa source et ceux des sources du sujet paraissent avec chacun
- **AND** « Ma veille » ne restitue aucun élément retenu par le seul abonnement `TEAM`, hormis les versions et fins de support de ce sujet avec le profil `developpeur` (PRF-15-S4)
