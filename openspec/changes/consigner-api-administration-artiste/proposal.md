# Proposition : consigner l'administration du profil artiste comme API seule

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Le profil artiste a été livré sans IHM ; le changement `alimenter-inventaire-et-completer-ihm` a depuis ajouté la vue `ProfilArtisteView` et son client pour les points d'entrée de l'utilisateur (listes, suivis, opportunités, résumé, sources vérifiées en lecture, rubriques de la veille). Il reste trois points d'entrée d'administration sans client dans l'IHM : déclarer une source (`POST /api/v1/profils/artiste/sources`), enregistrer ses conditions d'usage (`PUT …/sources/{id}/conditions-usage`) et lancer une collecte (`POST …/collectes`), tous réservés à l'administrateur plateforme [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-ARC-15, statut Partiel]. L'audit propose soit de livrer ces écrans, soit de consigner l'écart comme voulu s'ils sont réservés à l'exploitation [PROPOSITION — AUD-ARC-15, champs « action » et « réserve »]. La fiche de la capacité exclut déjà « l'administration des sources du pack dans l'IHM » [EXISTANT — `/docs/specifications/profil-artiste.md`, « Périmètre et exclusions »], mais sans décision tracée du porteur. Le porteur du projet retient l'API seule : les trois points d'entrée restent réservés à l'exploitant par l'API, écart voulu [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1]. Ce changement consigne cette décision dans la fiche et documente l'appel des trois points d'entrée pour l'exploitant.

## What Changes — Changements

- La fiche `/docs/specifications/profil-artiste.md` consigne en « Écarts constatés » que la déclaration de source, l'enregistrement des conditions d'usage et la collecte à la demande sont réservés à l'exploitant par l'API, écart voulu, décision du porteur du projet du 2026-11-29 ; l'exclusion de « Périmètre et exclusions » renvoie à cette décision [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- L'appel des trois points d'entrée est documenté pour l'exploitant (requête, corps, codes de retour, limite de débit de la collecte).
- Si le test de contrat de l'IHM tient une liste d'opérations « API seule » (changement `typer-contrat-ihm-openapi`, D3), les trois opérations y sont inscrites, au niveau de l'opération [PROPOSITION].
- Aucun code de production, aucune vue, aucun point d'entrée serveur ajouté ni modifié ; **BREAKING** : aucun.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — documentation d'un écart voulu sur des exigences existantes et inchangées (ART-05, ART-07) : `skip_specs: true` dans `.openspec.yaml`. ART-09 et ART-10 ne sont pas utilisés [DÉCISION — porteur du projet, 2026-11-29, Q-1].

## Périmètre

### Inclus

- Fiche `/docs/specifications/profil-artiste.md` : « Écarts constatés » (écart voulu, décision datée), « Périmètre et exclusions » (renvoi à la décision), « Traçabilité » (AUD-ARC-15).
- Documentation de l'appel des trois points d'entrée pour l'exploitant, dans la même fiche (« Entrées, sorties et validations », paragraphe « Appel par l'exploitant »).
- Liste « API seule » du test de contrat de l'IHM, si elle existe (dépendance `typer-contrat-ihm-openapi`).

### Exclu

- Toute IHM d'administration des sources du profil artiste (ART-09, ART-10) : écartée [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- Le réglage des jours de rappel dans l'IHM : exclusion distincte de la fiche, non visée par AUD-ARC-15.
- La visibilité des sources vérifiées pour les utilisateurs non administrateurs (écart déjà consigné dans la fiche pour ART-07) : changement de droits côté serveur, hors de ce changement.
- Les autres opérations d'exploitation sans IHM (`/api/v1/ops/sources`) : traitées par `typer-contrat-ihm-openapi` (Q-2, API seule).
- Tout changement du serveur (droits, limites, états).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant (administrateur plateforme) | déclare une source, enregistre ses conditions d'usage, lance une collecte par l'API, avec une documentation d'appel | [EXISTANT] par l'API — ART-05 ; documentation [PROPOSITION] |
| Artiste | aucun changement ; aucune commande d'administration dans l'IHM | [EXISTANT] — ART-07 |
| Porteur du projet | a tranché Q-1 le 2026-11-29 : API seule, écart voulu | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Collecte des seules sources aux conditions d'usage vérifiées par l'administrateur plateforme | [EXIGENCE] | `/openspec/specs/profil-artiste/spec.md`, ART-05 (ADR-0024 point 8 ; ADR-0025, Accepté) |
| Vue du profil artiste de l'utilisateur | [PROPOSITION] | `/openspec/specs/profil-artiste/spec.md`, ART-07 |
| Trois points d'entrée réservés à l'administrateur plateforme | [EXISTANT] | `argos-server/src/main/java/io/argos/api/artiste/ProfilArtisteResource.java:269-286` (déclaration, `201`, `400`, `403`, `409`), `:288-302` (conditions d'usage, `400`, `404`), `:304-315` (collecte, `429`) ; contrôle `access.operator()` |
| Limite de débit de la collecte : 10 par minute et par compte | [EXISTANT] | `/docs/specifications/profil-artiste.md`, « Entrées, sorties et validations » |
| Client IHM sans ces trois appels | [EXISTANT] | `argos-ui/src/api/artiste.ts:103-136` (listes, suivis GET/PUT, opportunités, résumé, sources GET, rubriques) |
| Administration des sources exclue de l'IHM | [EXISTANT] | `/docs/specifications/profil-artiste.md:38`, ajoutée par `eb1a5a09` (2026-11-26, changement `alimenter-inventaire-et-completer-ihm`) |
| Action de l'audit : livrer les vues ou consigner l'écart | [PROPOSITION] | AUD-ARC-15 |
| API seule, écart voulu ; IHM (ART-09, ART-10) écartée | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 |

## Écarts constatés

- Le titre du constat (« six points d'entrée et la rubrique des préférences sans client ») ne tient plus : à `f441c47`, les points d'entrée de l'utilisateur et `GET /api/v1/preferences/rubriques` ont un client (`artiste.ts`) et une vue (`router.ts:45`) ; seuls les trois points d'entrée d'administration restent sans client, comme le dit la réserve de la vérification du 2026-11-28.
- Le lien des rappels vers `/profils/artiste/opportunites/<id>`, cité dans l'impact du constat, vise désormais une route servie (`argos-ui/src/router.ts:45`).
- La fiche exclut l'administration des sources de l'IHM (l. 38) sous « Périmètre et exclusions » et non sous « Écarts constatés », sans décision du porteur : ce changement y consigne la décision du 2026-11-29.
- Lignes du serveur : l'audit cite `:269-270`, `:288-289`, `:304-305` pour les annotations ; elles tiennent.
- Le test de contrat de l'IHM prévu par `typer-contrat-ihm-openapi` (D3) liste des préfixes de premier niveau ; `/api/v1/profils/artiste` est appelé par l'IHM pour d'autres opérations : reconnaître les trois opérations comme API seule demande une entrée au niveau de l'opération.

## Impact

- **Composants** (noms de arc42 §5) : aucun composant de production ; documentation de la capacité et, le cas échéant, test de contrat de l'IHM.
- **Contrats d'interface** : aucun changement ; les trois opérations restent servies par l'OpenAPI et appelées par l'exploitant seul.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : aucun changement ; le serveur reste seul juge (`access.operator()`, `403` journalisé).
- **Exploitation et observabilité** : documentation d'appel pour l'exploitant ; la collecte à la demande garde sa limite de débit.
- **Dépendances entre changes** : `typer-contrat-ihm-openapi` (même sprint) introduit la liste « API seule » du test de contrat ; si ce changement-là est fusionné le premier, la tâche 2.3 y ajoute les trois opérations, sinon elle est reprise par le second fusionné.
- **Documentation durable à mettre à jour** : fiche `/docs/specifications/profil-artiste.md` (Écarts constatés, Périmètre et exclusions, Entrées, sorties et validations : appel par l'exploitant, Traçabilité).
- **ADR** : ADR-0024 (Accepté ; la ligne Source d'ART-05 le cite encore « Proposé ») et ADR-0022 inchangés ; aucune décision candidate à un ADR.

## Conception requise

allégée — documentation d'un écart voulu ; aucune évolution de code de production.

## Questions ouvertes

Aucune : Q-1 est tranchée par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Les trois points d'entrée d'administration du profil artiste (déclaration de source, conditions d'usage, collecte à la demande) reçoivent-ils une IHM (ART-09, ART-10), ou restent-ils réservés à l'exploitation par l'API, consignés comme écart voulu dans la fiche ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] : API seule, écart voulu ; les trois points d'entrée restent réservés à l'exploitant par l'API ; « livrer l'IHM (ART-09, ART-10) » écarté ; delta de spec retiré, `skip_specs: true` | porteur du projet |
