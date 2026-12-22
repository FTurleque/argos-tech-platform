# Proposition : limiter les alertes et résumés aux profils actifs

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

ARCH-0060 (Accepté) fait porter les alertes et les résumés sur tous les profils actifs [EXIGENCE]. La lecture des abonnements d'une évaluation ne retient que leur état, sans regarder leur profil [EXISTANT — `argos-server/src/main/java/io/argos/workspace/subscription/StockageAbonnements.java`, `activesDesComptes`] : sans autre filtre, un abonnement `PERSONAL` d'un profil désactivé alerte encore son propriétaire et alimente ses résumés. Aucune exigence de la capacité `alertes-digests` ne traite des profils.

Désactiver un profil arrête les alertes immédiates et les résumés de ses abonnements personnels ; le réactiver les rétablit, sans perte d'abonnement ; un abonnement `TEAM` n'est pas concerné [DÉCISION — porteur du projet, 2026-12-22].

## What Changes — Changements

- L'évaluation des règles d'alerte écarte les abonnements `PERSONAL` dont le profil est inactif pour leur propriétaire (ALR-11) [PROPOSITION].
- La composition d'un résumé retire les éléments en attente que seuls ces abonnements retiennent (ALR-12) [PROPOSITION].
- Les profils pris en compte sont ceux que l'API applique : profils enregistrés encore publiés, sinon profils par défaut de la plateforme [PROPOSITION].
- « Mes abonnements » et le guide disent qu'un abonnement masqué n'envoie ni alerte ni résumé [PROPOSITION].
- Aucun contrat REST, MCP ou IPC ne change ; aucune migration.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable.

### Modified Capabilities — Capacités modifiées

- `alertes-digests` : ALR-11 et ALR-12 ajoutées.

## Périmètre

### Inclus

- Modules `alerting` (évaluation, résumés), `workspace.preference` (lecture de plusieurs comptes, contrat `ProfilsApplicables`) et `api.preference` (réalisation du contrat).
- `impact` : la clé de paquet enregistrée avec l'impact est portée par `ImpactView`, sans paraître dans l'API.
- Textes de l'IHM : `argos-ui/src/contenu/abonnements.ts`, `argos-ui/src/contenu/guide-rubriques.json`.
- Fiche `/docs/specifications/alertes-digests.md`, registre des spécifications, arc42 §5.4.1 et §8.2.

### Exclu

- Les lectures d'affichage : `SubscriptionService#activeFor` et `#listFor` sont inchangées, une lecture sans profil demandé garde l'union (PRF-02, ABO-15).
- Les alertes immédiates enregistrées avant la désactivation : elles partent, comme après une suspension (ABO-07).
- Les éléments en attente d'un abonnement suspendu ou supprimé : comportement inchangé, sauf si un abonnement masqué par son profil retient aussi l'élément (ALR-12).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Porteur du projet | décide de l'effet de la désactivation d'un profil | [DÉCISION — 2026-12-22] |
| Utilisateur | ne reçoit plus de message d'un profil qu'il a désactivé | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Alertes et résumés portent sur les profils actifs | [EXIGENCE] | ARCH-0060 (Accepté) |
| Un abonnement `PERSONAL` a exactement un profil, un `TEAM` aucun | [EXISTANT] | contrainte `subscription_profil_ck`, `argos-server/src/main/resources/db/migration/V57__profil_des_abonnements_et_profil_affiche.sql` |
| Un élément de résumé ne porte pas l'abonnement qui l'a retenu | [EXISTANT] | table `resume_element`, `argos-server/src/main/resources/db/migration/V8__alertes_et_resumes.sql` |

## Impact

- **Composants** (arc42 §5) : `alerting`, `workspace`, `impact-engine`, `API & Security`, IHM (textes).
- **Contrats d'interface** : aucun champ ; la description de `PATCH /api/v1/subscriptions/{id}` mentionne l'effet sur les alertes.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : aucun droit ne dépend d'un profil (PRF-05) ; un profil ne fait que retirer des messages.
- **Exploitation** : à la mise à jour, un compte qui a des abonnements dans un profil désactivé cesse d'en recevoir les messages.
- **ADR** : ARCH-0060 appliqué ; aucun nouvel ADR.

## Conception requise

allégée — filtre appliqué à une lecture existante, sans donnée, contrat externe ni cycle de vie nouveau.

## Questions

Aucune.
