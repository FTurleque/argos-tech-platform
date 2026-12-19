# Conception : retirer le mode d'inscription `ouverte`

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — suppression d'une branche de configuration d'un service du module `workspace` ; aucune donnée, aucun contrat, aucun cycle de vie nouveau.

## Contexte technique

- `ComptesService.creer` admet la création si `adminInitial`, si `argos.comptes.inscription` vaut `ouverte` (comparaison insensible à la casse) ou si une invitation en attente et non expirée est adressée à l'adresse vérifiée du jeton ; sinon il lève `InscriptionRefusee` [EXISTANT — `argos-server/src/main/java/io/argos/workspace/ComptesService.java:84-90`].
- `InscriptionRefusee` devient la réponse 403 `INSCRIPTION_SUR_INVITATION` à la frontière REST [EXISTANT — `api/comptes/PremiereConnexionTest#inscriptionSansInvitationRefusee`].
- La propriété est lue par `@ConfigProperty(name = "argos.comptes.inscription", defaultValue = "invitation")` ; `application.properties` la fixe à `invitation` [EXISTANT — `ComptesService.java:34-36` ; `application.properties:665-666`].
- La création est idempotente par sujet : `INSERT … ON CONFLICT (sujet_oidc) DO NOTHING`, puis relecture du compte du sujet [EXISTANT — `ComptesService.java:91-96`], sous la contrainte `sujet_oidc text NOT NULL UNIQUE` [EXISTANT — `V2__comptes_et_acces.sql:26`].

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ACC-02 (S3, S5) | D1 ; Compatibilité, migration et retour arrière | DF-ACC-1 (modifié dans la fiche) |
| ACC-27 | D2 ; Persistance et intégrité | — |

## Objectifs et non-objectifs

**Objectifs :**
- Une seule règle d'admission : administrateur plateforme initial ou invitation en attente.
- Un réglage d'inscription résiduel sans effet, qui refuse sans erreur de démarrage.
- Un compte par sujet OIDC, prouvé par un test.

**Non-objectifs :**
- Contraindre l'unicité de l'adresse e-mail en base (Q-2 de proposal.md).
- Créer des comptes Keycloak depuis ARGOS.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `workspace.ComptesService` | admettre la création du compte selon l'administrateur initial ou l'invitation | lire un réglage d'inscription | [PROPOSITION] |
| Configuration (`application.properties`) | ne plus déclarer `argos.comptes.inscription` | — | [PROPOSITION] |

## Modèle de domaine et invariants

- INV-1 : un compte n'est créé que pour l'administrateur plateforme initial ou une adresse vérifiée qui a une invitation en attente et non expirée (ACC-02).
- INV-2 : un sujet OIDC a au plus un compte (ACC-27).

## Traitements et interactions

Le traitement de première connexion est celui de DF-ACC-1 sans le mode `ouverte` : compte existant, alors renvoyé ; sinon administrateur initial ou invitation en attente, alors créé ; sinon refus 403. Le diagramme DF-ACC-1 de la fiche `comptes-acces` perd la mention du mode.

## États et transitions

Aucun état nouveau.

## Contrats d'interface

Aucun changement : 403 `INSCRIPTION_SUR_INVITATION` existe (ACC-02-S3, ACC-09).

## Persistance et intégrité

Aucune migration. La contrainte `sujet_oidc UNIQUE` porte INV-2 ; l'adresse e-mail n'est pas unique et le reste (Q-2).

## Transactions, concurrence et idempotence

Inchangées : la création concurrente du même sujet n'en produit pas de second (`ON CONFLICT DO NOTHING`).

## Sécurité et isolation

Le retrait ferme une voie de création de comptes sans invitation. Aucune donnée ni secret nouveau.

## Gestion des erreurs et reprise

Aucune erreur nouvelle : le refus est l'exception `InscriptionRefusee` existante, traduite à la frontière REST.

## Observabilité

Inchangée.

## Performance et stratégie de mesure

Sans objet : une comparaison de chaîne en moins.

## Compatibilité, migration et retour arrière

Une instance qui posait `argos.comptes.inscription=ouverte` (propriété ou variable `ARGOS_COMPTES_INSCRIPTION`) n'obtient plus de création sans invitation, sans erreur au démarrage : les personnes déjà inscrites gardent leur compte. Retour arrière : rétablir le champ et la clause ; aucune donnée à reprendre.

## Décisions, alternatives et compromis

### D1 — Supprimer la propriété plutôt que rejeter ses valeurs inconnues
- **Retenu** : la propriété disparaît ; une valeur résiduelle est ignorée, l'inscription reste sur invitation (échec fermé). Pas de ligne de configuration à documenter, pas de mode à tester.
- **Écartée** : refuser au démarrage toute valeur autre que `invitation` : un état d'échec de plus à tester pour une propriété que personne ne règle (aucune variable livrée).
- **Écartée** : garder la propriété à une seule valeur : un réglage sans choix.

### D2 — Unicité par sujet OIDC, prouvée par test, adresse e-mail laissée en question
- **Retenu** : consigner l'existant (contrainte de V2) en ACC-27 avec un test, et poser l'unicité par adresse en Q-2.
- **Écartée** : un index unique sur `lower(email)` : l'adresse suit le dernier jeton (ALR-08) et une collision ferait échouer la connexion d'une personne déjà inscrite ; décision à prendre avant, sans valeur inventée.

## Risques

- Un exploitant qui comptait sur `ouverte` voit les nouvelles personnes refusées : le défaut était déjà `invitation` et aucun fichier livré ne règle la propriété.

## Écarts code / tests / specs / documentation

- L'unicité par personne n'est garantie que par sujet (proposal.md, « Écarts constatés »).
- Les documents archivés (ADR 0027 archivé, audits, changements archivés) citent encore `ouverte` : jamais réécrits.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ACC-02-S3 | intégration | `api/comptes/PremiereConnexionTest#inscriptionSansInvitationRefusee` | existant |
| ACC-02-S4 | intégration | `api/comptes/PremiereConnexionTest#administrateurPlateformeInitial` | existant |
| ACC-02-S5 | intégration, profil `argos.comptes.inscription=ouverte` | `api/comptes/InscriptionSurInvitationSeuleTest` | à écrire, en échec avant le retrait |
| ACC-27-S1 | intégration | `api/comptes/CompteUniqueParSujetTest#reconnexionRetrouveLeMemeCompte` | à écrire |
| ACC-27-S2 | intégration, base | `api/comptes/CompteUniqueParSujetTest#secondCompteDuMemeSujetRefuse` | à écrire |

## Documentation durable impactée

- `/docs/specifications/comptes-acces.md` : en-tête, règle d'inscription, DF-ACC-1, critères d'acceptation, traçabilité, questions (Q-17 inchangée, Q-18 ajoutée).
- arc42 §8 « Comptes » ; SEC-0057 (« Écarts constatés »).
- Inventaire des diagrammes : inchangé.

## Questions ouvertes

Q-2 de proposal.md : unicité par adresse e-mail vérifiée [QUESTION].
