# Delta de spécification : abonnements-veille

## ADDED Requirements

### Requirement: ABO-14 Abonnement personnel rattaché à un profil
Le système DOIT (MUST) rattacher chaque abonnement `PERSONAL` à exactement un profil publié au catalogue : le profil choisi à la création, sinon celui de l'objet suivi, actif ou non (profil du sujet (SUJ-03), `culture` pour une entité, `emploi` pour un baromètre), sinon `developpeur` s'il est actif, sinon le premier profil actif du catalogue. Son propriétaire DOIT (MUST) pouvoir le changer. Rattaché à un profil inactif, l'abonnement DOIT (MUST) être conservé et masqué jusqu'à la réactivation, sauf d'une lecture sans profil demandé (PRF-02), et signalé dans « Mes abonnements ».
Source : porteur du projet, 2026-12-11 et 2026-12-12 ; PRF-22 ; ADR-0051 (Accepté). Statut : [EXIGENCE].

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
