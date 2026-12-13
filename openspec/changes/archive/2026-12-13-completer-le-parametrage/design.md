# Conception : compléter le paramétrage

**Niveau de conception** : détaillée — politique RLS ajoutée, invariant du dernier administrateur sous concurrence.

## Contexte technique

- [EXISTANT] `EspacesService` porte les règles des espaces ; `EspacesResource` et `InvitationsResource` les exposent.
- [EXISTANT] `GRANT UPDATE (nom) ON espace` et la politique `espace_modification` admettent déjà le renommage par un administrateur (`V2__comptes_et_acces.sql`).
- [EXISTANT] La politique `appartenance_revocation` réserve la suppression d'une appartenance aux administrateurs.
- [EXISTANT] Un expert désigné n'a d'effet que tant qu'il est membre CONTRIBUTEUR ou ADMINISTRATEUR (`argos_expert_domaine`, V16).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ACC-20 | Persistance et intégrité ; Concurrence | DC-1 |
| ACC-21, ACC-22 | Persistance et intégrité ; Sécurité et isolation | — |
| ACC-24 | Concurrence ; Sécurité et isolation | — |
| ACC-25 | Performance et stratégie de mesure ; IHM | — |
| REG-14 | Liens des rappels | — |
| ACC-23, RAD-11, REG-12, REG-13, COL-18, AFF-10 | IHM | — |

## Objectifs et non-objectifs

**Objectifs :**
- Chaque réglage du périmètre s'atteint sans appeler l'API à la main.

**Non-objectifs :**
- Recopier dans l'IHM une règle de droits du serveur : le rôle lu ne sert qu'à ne pas proposer une commande qui serait refusée.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `workspace` | quitter, renommer, nom de l'espace dans l'invitation | supprimer un espace | modifié |
| `api` | deux routes ; réponses 200 déclarées au contrat | porter une règle | modifié |
| Vue.js 3 SPA | vues « Espaces », « Espace », « Sources officielles » ; entrées du menu | décider d'un droit | modifié |

## IHM

| Adresse | Vue | Contenu |
|---|---|---|
| `#/espaces` | `EspacesView` | invitations reçues et « Rejoindre » ; espaces et rôle ; création |
| `#/espaces/:id` | `EspaceView` | onglets par adresse : `?partie=membres` (défaut), `invitations`, `radar`, `reglementaire` ; renommer ; quitter |
| `#/exploitation/sources` | `SourcesOfficiellesView` | sources d'avis ; collecte du Journal officiel |

- [DÉCISION] Les parties sont des liens (`aria-current`), pas un composant d'onglets : l'adresse se partage et le retour du navigateur fonctionne.
- [DÉCISION] « Invitations » n'est proposée qu'à l'administrateur de l'espace ; les autres parties sont lisibles par tout membre, et leurs commandes d'écriture n'apparaissent qu'à l'administrateur.
- [DÉCISION] Retirer un membre, révoquer une invitation, quitter un espace et supprimer un domaine demandent une confirmation dans la page, avec le nom de ce qui est touché.
- [DÉCISION] Le menu lit les invitations reçues à l'ouverture de la session et après une acceptation, jamais en boucle.

## Persistance et intégrité

Migration V59, sans table ni colonne :

- politique `appartenance_depart` : `DELETE` de sa propre ligne dans l'espace courant ;
- fonction `argos_nom_espace_invite(uuid)`, `SECURITY DEFINER`, `search_path` fixé, exécution réservée à `argos_app` : le nom de l'espace si le compte en est membre, ou si une invitation en attente et non expirée vise `argos_email_courant()` ; nul sinon.

## Concurrence

INV-1 (un espace garde un administrateur) tient au départ comme au retrait. Un administrateur verrouille la ligne de l'espace puis compte les administrateurs, comme `revoquer`. Un autre membre ne peut pas verrouiller cette ligne (la politique de modification la réserve aux administrateurs) : sa suppression porte le rôle lu au contrôle d'accès (`role = ?`), réévalué par PostgreSQL après l'attente d'une promotion concurrente. Aucune ligne supprimée : le départ est refusé avec `DEPART_A_REFAIRE`.

### DC-1 — Départ d'un membre

```mermaid
flowchart TD
    A[Demande de départ] --> B{Membre ?}
    B -- non --> C[404]
    B -- oui --> D{Administrateur ?}
    D -- oui --> E[Verrou de l'espace]
    E --> F{Autre administrateur ?}
    F -- non --> G[409 DERNIER_ADMINISTRATEUR]
    F -- oui --> H[Appartenance supprimée]
    D -- non --> I[Suppression si le rôle n'a pas changé]
    I -- une ligne --> H
    I -- aucune ligne --> J[409 DEPART_A_REFAIRE]
    H --> K[204]
```

Le dernier administrateur nomme d'abord un autre administrateur. Le rôle relu par la suppression empêche un espace sans administrateur quand une promotion et un départ se croisent.

L'émission d'une invitation prend le même verrou avant ses contrôles (ACC-24) : deux demandes concurrentes passent l'une après l'autre. Une contrainte unique en base ne convient pas : l'expiration dépend de l'heure, et des doublons antérieurs peuvent exister. Une acceptation concurrente insère une appartenance, dont la clé étrangère attend ce verrou ; l'acceptation garde son propre refus `DEJA_MEMBRE`.

## Liens des rappels

- [DÉCISION] `LiensIhm.FICHE_REGLEMENTAIRE` porte l'espace et la fiche ; `argos-ui/tests/liens-alertes.test.mjs` vérifie la route et la partie nommées. Le texte officiel reste une source du message : un expert qui a quitté l'espace le lit encore.

## Sécurité et isolation

- `DEJA_MEMBRE` à l'émission dit à l'administrateur qu'une adresse est celle d'un membre de son espace. La liste des membres ne montre pas leur adresse : un administrateur peut donc confirmer celle d'un membre qu'il devine (risque accepté, limité à son espace). La réponse ne dit rien des autres comptes.
- L'adresse invitée compte 254 caractères au plus ; la longueur se contrôle avant la forme, dont l'analyse coûte davantage sur un texte long.

- Nom d'espace : seul le destinataire d'une invitation en attente le lit (ACC-22-S2).
- Les deux routes sont ajoutées à `matrice-roles.tsv` et `matrice-isolation.tsv`.
- Un non-membre reçoit 404, un rôle insuffisant 403, tous deux journalisés (ACC-06).

## Performance et stratégie de mesure

Non applicable — lectures bornées (membres d'un espace, pages de 50) ; la fonction de nom lit `espace` et `invitation` par leurs clés, une fois par invitation rendue (page de l'administrateur, invitations reçues). Les invitations reçues sont paginées ; l'émission compte au plus les invitations d'un espace, par l'index `invitation_espace_idx`.
