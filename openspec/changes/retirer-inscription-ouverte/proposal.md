# Proposition : retirer le mode d'inscription `ouverte`

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

`ComptesService` accepte deux valeurs de `argos.comptes.inscription` : `invitation` (défaut) et `ouverte`, qui crée le compte de toute personne authentifiée sans invitation [EXISTANT — `argos-server/src/main/java/io/argos/workspace/ComptesService.java:34-36`, `:86-87` ; `argos-server/src/main/resources/application.properties:665-666`]. Ce mode est prouvé par un test (`InscriptionOuverteTest`, ACC-02-S5) et décrit par la fiche, arc42 §8 et ACC-02, mais aucun ADR ne l'adopte : SEC-0057 le consigne comme écart hors de sa décision [EXISTANT — `docs/architecture/adr/SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md`, « Écarts constatés »].

Le porteur a tranché le 2026-12-19, de façon définitive : seul un administrateur invite des utilisateurs, et une personne n'a qu'un compte ; le mode `ouverte` n'est pas voulu [DÉCISION — porteur du projet, 2026-12-19]. Il contredit la décision Q-2 (« sur invitation ») que le mode laisse contourner par un simple réglage [EXISTANT — `docs/specifications/comptes-acces.md`, Q-2].

## What Changes — Changements

- `ComptesService` ne connaît que l'inscription sur invitation : le compte est créé pour l'administrateur plateforme initial ou pour l'adresse vérifiée d'une invitation en attente et non expirée ; la propriété `argos.comptes.inscription` et son champ sont supprimés [PROPOSITION].
- Une valeur `ouverte` encore posée par un exploitant (propriété ou variable d'environnement) n'a plus aucun effet : l'inscription reste sur invitation et la personne sans invitation reçoit 403 `INSCRIPTION_SUR_INVITATION` [PROPOSITION].
- `InscriptionOuverteTest` est retiré ; un test refuse l'inscription sans invitation même avec `argos.comptes.inscription=ouverte` (ACC-02-S5), écrit avant le retrait et en échec avant lui [PROPOSITION].
- ACC-02 perd la clause « ou `ouverte` » ; ACC-02-S5, qui décrivait l'inscription ouverte, décrit désormais son absence d'effet ; ACC-02-S3 ne dépend plus d'un mode [PROPOSITION].
- ACC-27 pose la règle « une personne n'a qu'un compte » pour ce que le code garantit : un compte par sujet OIDC (contrainte `compte_sujet_oidc_key`) [PROPOSITION ; décision du porteur, 2026-12-19].
- La fiche `comptes-acces`, arc42 §8 « Comptes » et SEC-0057 (écart retiré) disent l'état obtenu.
- Aucun contrat REST, MCP ou IPC ne change ; aucune migration. **BREAKING** : aucun pour un client, `ouverte` n'étant pas la valeur par défaut ; une instance qui l'aurait réglée refuse désormais les inscriptions sans invitation.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable.

### Modified Capabilities — Capacités modifiées

- `comptes-acces` : ACC-02 modifiée (mode `ouverte` retiré, ACC-02-S3 et ACC-02-S5 réécrits), ACC-27 ajoutée (un compte par sujet OIDC).

## Périmètre

### Inclus

- `argos-server/src/main/java/io/argos/workspace/ComptesService.java`, `argos-server/src/main/resources/application.properties` (propriété retirée), `argos-server/src/test/java/io/argos/api/comptes/` (test retiré, tests ajoutés), `argos-server/src/test/tests-docker.txt`.
- Fiche `/docs/specifications/comptes-acces.md`, arc42 §8, SEC-0057 (« Écarts constatés »), guide de déploiement s'il décrit l'inscription.

### Exclu

- L'unicité du compte par adresse e-mail vérifiée (Q-2 ci-dessous) : aucune contrainte nouvelle sans décision.
- Un parcours de création de compte par l'administrateur depuis ARGOS (Argos n'envoie aucune invitation par e-mail et ne crée aucun compte Keycloak : inchangé).
- Les archives (`docs/architecture/adr/archive/0027-…`, audits datés, changements archivés) : jamais réécrites.
- Le brouillon d'ADR 0043 (« inscription en libre-service »), rédigé dans le worktree `inscription-premiere-connexion.local` : non touché ; la décision du porteur le contredit (signalé au coordinateur).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Porteur du projet | décide : seul un administrateur invite, une personne n'a qu'un compte | [DÉCISION — 2026-12-19] |
| Exploitant d'une instance | n'a plus de réglage d'inscription ; l'inscription sur invitation s'applique | [PROPOSITION] |
| Personne sans invitation | reçoit 403 `INSCRIPTION_SUR_INVITATION`, aucun compte | [EXISTANT — ACC-02-S3] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Le mode `ouverte` existe et crée le compte de toute personne authentifiée | [EXISTANT] | `ComptesService.java:86-87` ; `InscriptionOuverteTest` |
| Aucune variable d'environnement, aucun `.env.example` ni `compose.yaml` ne règle la propriété | [EXISTANT] | `git grep -n "comptes.inscription\|COMPTES_INSCRIPTION"` : hors documentation, seuls `application.properties`, `ComptesService.java` et le test la citent |
| Un compte par sujet OIDC : `sujet_oidc text NOT NULL UNIQUE`, insertion `ON CONFLICT (sujet_oidc) DO NOTHING` | [EXISTANT] | `argos-server/src/main/resources/db/migration/V2__comptes_et_acces.sql:24-31` ; `ComptesService.java:92-96` |
| L'adresse e-mail du compte n'est pas unique (colonne nullable, index sur `invitation` seulement) | [EXISTANT] | `V2__comptes_et_acces.sql:28`, `:61` |
| Le royaume livré interdit l'inscription libre et les adresses e-mail en double | [EXISTANT] | `deploiement/keycloak/argos-realm.json:4`, `:6` |
| Aucun test ne prouve l'unicité par sujet | [EXISTANT] | recherche dans `argos-server/src/test/java/io/argos/api/comptes/` |
| Seul un administrateur invite ; une personne n'a qu'un compte | [DÉCISION] | porteur du projet, 2026-12-19 |

## Écarts constatés

- **Unicité par personne** : la base garantit un compte par sujet OIDC, pas par personne. Deux sujets qui déclarent la même adresse vérifiée donnent deux comptes ; le royaume livré l'empêche (`duplicateEmailsAllowed: false`), ARGOS ne contrôle ni cette valeur du royaume ni l'adresse en base. Consigné en Q-2 ; aucune valeur n'est inventée.
- **Registre des ADR** : la question Q-8 de `consolider-registre-adr` (quelle décision fixe le mode `ouverte` ?) reçoit sa réponse de la décision du porteur du 2026-12-19 ; ce changement n'y touche pas.

## Impact

- **Composants** (arc42 §5) : module `workspace` (`ComptesService`).
- **Contrats d'interface** : aucun ; la réponse 403 `INSCRIPTION_SUR_INVITATION` existe déjà.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : la création d'un compte exige une invitation ou l'administrateur initial ; plus aucun réglage ne l'ouvre.
- **Exploitation** : une instance qui réglait `argos.comptes.inscription=ouverte` perd ce comportement sans erreur au démarrage ; le comportement par défaut ne change pas.
- **Documentation durable à mettre à jour** : fiche `comptes-acces` (règles, diagramme DF-ACC-1, critères, traçabilité, questions), arc42 §8, SEC-0057. Inventaire des diagrammes inchangé (DF-ACC-1 modifié sur place).
- **ADR** : SEC-0057 (Accepté) appliqué, son écart retiré ; aucun nouvel ADR.

## Conception requise

allégée — suppression d'une branche de configuration d'un service, sans donnée, contrat ni cycle de vie nouveau.

## Questions

| ID | Question | Réponse |
|---|---|---|
| Q-1 | Le mode `ouverte` est-il conservé ? | [DÉCISION — porteur du projet, 2026-12-19] non : seul un administrateur invite des utilisateurs |
| Q-2 | L'unicité d'un compte par personne se garantit-elle aussi par l'adresse e-mail vérifiée ? | [QUESTION] ouverte, posée au coordinateur. Recommandation : aucune contrainte en base (l'adresse suit le jeton, ALR-08, et peut changer) ; ajouter `duplicateEmailsAllowed: false` aux valeurs que ACC-13-S4 contrôle sur le royaume livré, à décider avant écriture |
