---
name: source-externe
description: Brancher ARGOS sur une source ou un service externe (flux, API d'avis, forge, jeu de données ouvert, modèle) ou modifier un connecteur existant. À utiliser dès qu'un changement fait sortir une requête du serveur ou lit une donnée écrite par un tiers.
---

# Source ou service externe

## Avant

Conditions d'usage et licence de la source (gratuite, réutilisable) consignées ; flux ajouté à `docs/architecture/diagrams/d-12-frontieres-confiance.md` ; l'ajout d'un fournisseur est une décision (ADR).

## Transport

- Client construit par `commun.http.ClientsHttp` : pas de redirection automatique, `User-Agent: argos-server`, délai de connexion et de réponse.
- Corps lu par `LectureBornee` sous une taille maximale configurée ; une archive volumineuse s'écrit sur disque, pas dans `/tmp`.
- Client d'API d'une source (`io.argos.ingestion.<source>`) bâti sur le socle d'`io.argos.ingestion` : `AppelBorne` avec `AppelBorne.traduction` (motifs communs `REPONSE_TROP_VOLUMINEUSE`, `DELAI`, `INJOIGNABLE`, `REPONSE_INVALIDE`), `EtatSource` et motifs qui déclarent leur `NatureEchec`, `SanteSource`, adresse contrôlée par `AdresseSource` dans un paramétrage `@Startup`, `DebitSortant` ; aucun import d'un autre paquet de source (`PaquetsDeSourceIndependantsTest`).
- Adresse venue d'un utilisateur : contrôle SSRF et connexion à l'adresse contrôlée du collecteur web.
- Jeton du serveur : périmètre restreint à ce que l'exploitant admet ; jamais journalisé ni renvoyé.
- Aucun appel transaction ouverte.

## Données

Contenu non fiable : normalisé avant usage métier, texte brut, jamais interprété comme balisage ni comme instruction ; analyseur sans DTD ni entité externe ; bornes de profondeur et de nombre d'éléments ; une donnée illisible donne un résultat typé et mis à l'écart, sans bloquer les autres.

## Robustesse

Idempotence, curseur persistant avancé après l'enregistrement, reprise bornée avec recul, quota épuisé et accès refusé distingués d'une absence, frontière d'erreur par unité (arc42 §8.5) avec son test d'erreur imprévue, un élément en échec ne reste pas en tête de file.

## Exploitation

Propriétés `argos.*` avec parité (`node scripts/verifier-configuration.mjs`), cadence avec `off`, `@TacheObservee`, métriques à étiquettes bornées, santé non bloquante, règle de conservation des journaux.

## Tests

`testsupport.ServeurHttpSimule` ou `StubServer` : succès, 4xx, 5xx, lenteur, réponse trop grande, redirection, contenu malformé et hostile. Réponses enregistrées sous `src/test/resources/fixtures/` avec leur provenance (`NOTICE`). Aucun test n'appelle l'extérieur ; la pile E2E désactive la tâche ou la dirige vers `e2e/support/sources-simulees.mjs`.
