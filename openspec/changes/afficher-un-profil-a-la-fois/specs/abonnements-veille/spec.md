# Delta de spécification : abonnements-veille

## ADDED Requirements

### Requirement: ABO-14 Abonnement personnel rattaché à un profil
Le système DOIT (MUST) rattacher chaque abonnement `PERSONAL` à exactement un profil publié au catalogue : le profil du sujet pour un sujet suivi (SUJ-03), sinon le profil choisi à la création, et permettre à son propriétaire de le changer. Une demande sans profil d'un client antérieur DOIT (MUST) recevoir le profil `developpeur` s'il est actif, sinon le premier profil actif.
Source : porteur du projet, 2026-12-11 ; PRF-22 ; ADR-0051 (Accepté). Statut : [EXIGENCE].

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
