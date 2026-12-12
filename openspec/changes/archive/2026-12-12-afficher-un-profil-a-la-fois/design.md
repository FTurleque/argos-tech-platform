# Conception : afficher un profil de veille à la fois

**Niveau de conception** : complète — le modèle des abonnements change, une migration reprend les données existantes et le contrat REST s'étend.

## Contexte technique

- [EXISTANT] Les profils actifs sont une préférence du module `workspace` (`workspace_preference_utilisateur`, `argos-server/src/main/resources/db/migration/V7__preferences_utilisateur.sql`), lue par `GET /api/v1/preferences`.
- [EXISTANT] Les abonnements sont créés par `SubscriptionService` (`argos-server/src/main/resources/db/migration/V6__abonnements_veille.sql`) ; un sujet suivi active le profil du sujet (SUJ-03).
- [EXISTANT] `GET /api/v1/me/veille` et `GET /api/v1/me/actualites` calculent l'union des profils actifs et des abonnements `PERSONAL` (PRF-02, PRF-20).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| PRF-02 | Traitements et interactions ; Contrats d'interface | DC-2 |
| PRF-22 | Modèle de domaine ; Contrats d'interface | DC-1 |
| ABO-14 | Modèle de domaine ; Persistance et intégrité | DC-1, DC-3 |

## Objectifs et non-objectifs

**Objectifs :**
- Restreindre la lecture au profil demandé sans changer les droits ni la RLS.
- Garder l'union quand aucun profil n'est demandé, pour le client desktop publié et le serveur MCP.

**Non-objectifs :**
- Alertes, digests et notifications par profil.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `workspace` | profil des abonnements, préférence `profilAffiche`, reprise | accorder un droit par profil (PRF-05) | modifié |
| `api` | paramètre `profil`, route de choix du profil affiché, champ `profil` des abonnements | calculer la restitution | modifié |
| Vue.js 3 SPA | liste déroulante, choix du profil d'un abonnement | porter une règle de droits | modifié |

## Modèle de domaine et invariants

```mermaid
classDiagram
    class Utilisateur
    class Profil {
      identifiant
    }
    class PreferenceUtilisateur {
      profilsActifs
      profilAffiche
    }
    class Abonnement {
      portee
      profil
    }
    Utilisateur "1" --> "1" PreferenceUtilisateur
    PreferenceUtilisateur "*" --> "1..*" Profil : actifs
    PreferenceUtilisateur "*" --> "0..1" Profil : affiché
    Utilisateur "1" --> "*" Abonnement : PERSONAL
    Abonnement "*" --> "0..1" Profil : rattaché
```

**DC-1 — Diagramme de classes UML cible (PRF-22, ABO-14).** Un abonnement `PERSONAL` porte un profil ; un abonnement `TEAM` n'en porte pas.

- INV-1 : tout abonnement `PERSONAL` a un profil publié au catalogue ; tout abonnement `TEAM` n'en a aucun.
- INV-2 : le profil affiché, quand il est renseigné et actif, est l'un des profils actifs ; sinon le premier profil actif dans l'ordre du catalogue s'applique.
- INV-3 : la restitution avec un profil demandé est un sous-ensemble de l'union.

## Traitements et interactions

```mermaid
sequenceDiagram
    participant SPA as Vue.js 3 SPA
    participant API as api
    participant WS as workspace
    SPA->>API: GET /api/v1/me/veille?profil=culture
    API->>WS: profils actifs de l'appelant
    alt profil inactif ou inconnu
        API-->>SPA: 400 DONNEE_INVALIDE
    else profil actif
        API->>WS: abonnements PERSONAL rattachés à culture et socle TEAM
        API-->>SPA: page des éléments de culture
    end
```

**DC-2 — Séquence UML de la lecture par profil (PRF-02).** Dans « Actualités », le socle `TEAM` est retenu pour tout profil (Q-2, répondue le 2026-12-11) ; « Ma veille » ne l'intègre pas (Q-6), hors échéances de PRF-15-S4.

## Portée du profil demandé

- « Ma veille » : catégories des rubriques du profil et avis retenus par les abonnements `PERSONAL` qui lui sont rattachés. Les abonnements `TEAM` sont restitués par `GET /api/v1/me/watch` (Q-6, répondue le 2026-12-12) ; seule exception : les versions et fins de support des sujets suivis par l'équipe, que le profil `developpeur` range dans ses rubriques (PRF-15-S4).
- « Actualités » : sources du catalogue des sujets que désignent les abonnements du profil et les abonnements `TEAM` ; éléments d'entités avec `culture`, baromètres avec `emploi`.
- Une source web personnelle ou d'espace n'est rattachée à aucun profil : ses actualités paraissent avec chacun (Q-5, répondue le 2026-12-12).
- Les garde-fous des profils actifs non affichés s'appliquent toujours (PRF-06, INV-3).
- Le thème d'une actualité est celui de sa première source visible (PRF-13-S3), quel que soit le profil demandé.

## Contrats d'interface

| Élément | Valeur |
|---|---|
| Lecture | `GET /api/v1/me/veille`, `GET /api/v1/me/actualites` et `GET /api/v1/me/actualites/themes`, paramètre facultatif `profil` |
| Préférence | champ `profilAffiche` de `PreferencesEffectives` ; `PUT /api/v1/preferences/profil-affiche` |
| Abonnement | champ `profil` du schéma d'abonnement ; facultatif en entrée, déduit selon ABO-14 ; modifiable par `PATCH /api/v1/subscriptions/{id}` ; refusé pour un abonnement `TEAM` |
| Erreurs | 400 `DONNEE_INVALIDE` pour un profil inactif ou inconnu ; 404 pour un abonnement hors de portée |
| Compatibilité | sans `profil`, la réponse reste l'union : le desktop publié n'est pas cassé |

## Persistance et intégrité

```mermaid
erDiagram
    subscription {
        uuid id PK
        varchar scope
        varchar profil "NULL si TEAM"
    }
    workspace_preference_utilisateur {
        uuid compte_id PK
        varchar profil_affiche "NULL"
    }
```

**DC-3 — Entité-association cible (ABO-14, PRF-22).** Migration V57 : ajout des deux colonnes, reprise des abonnements `PERSONAL` (profil de l'objet suivi : celui du sujet, `culture` pour une entité, `emploi` pour un baromètre ; sinon `developpeur` s'il est actif, sinon premier profil actif), puis contrainte de vérification `scope = 'PERSONAL'` ⇔ `profil IS NOT NULL`. `argos_app` reçoit `UPDATE (profil)` ; la politique de V18 le limite au propriétaire d'un `PERSONAL` et à l'administrateur de l'espace d'un `TEAM`, auquel la contrainte refuse tout profil.

## Transactions, concurrence et idempotence

La reprise se fait dans la migration, en une transaction. Le choix du profil affiché est une écriture idempotente.

## Sécurité et isolation

Le paramètre `profil` restreint une lecture déjà filtrée par la RLS ; il n'élargit jamais ce que l'appelant voit (INV-3).

## Gestion des erreurs et reprise

Un profil affiché devenu inactif retombe sur le premier profil actif (PRF-22-S3), sans erreur.

## Observabilité

Non applicable — aucun traitement de fond.

## Performance et stratégie de mesure

Le filtre par profil réduit la sélection ; la page de « Ma veille » reste en un nombre fixe de lectures (PRF-17), vérifié par le test existant.

## Décisions candidates à un ADR

- [ADR-0051](/docs/architecture/adr/0051-un-profil-de-veille-affiche-a-la-fois.md) (Accepté) : l'activation des profils reste cumulable, l'affichage porte sur un profil à la fois ; remplace ADR-0024 sur le point 2.
