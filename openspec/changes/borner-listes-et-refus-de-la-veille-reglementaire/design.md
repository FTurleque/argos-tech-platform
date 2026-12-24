# Conception : borner les listes et écrire les refus de la veille réglementaire

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il inscrit dans la spec `veille-reglementaire` des comportements que le code applique déjà, et prévoit des tests. Ce document porte les preuves `chemin:ligne` de chaque exigence et la stratégie de vérification ; les autres sections du gabarit sont sans objet.

## Contexte technique

Tous les faits ci-dessous sont [EXISTANT], lus dans le worktree le 2026-12-24. Aucun test n'a été exécuté pour ce changement. La motivation est dans `proposal.md`.

| Sujet | Comportement du code | Preuve |
|---|---|---|
| Liste des fiches | paramètre `limite`, 50 par défaut ; hors de 1 à 200 : 400 `DONNEE_INVALIDE` ; réponse : tableau de fiches, sans `total` ; tri par date de publication décroissante puis référence du texte | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:236-251` ; `argos-server/src/main/java/io/argos/regintel/FichesEnBase.java:42`, `205-211` |
| Liste des fiches dans l'IHM | une seule lecture avec `limite=200` | `argos-ui/src/api/reglementaire.ts:11` et `235-238` |
| Calendrier | page lue par `DemandePage` ; taille ramenée entre 1 et 200, page négative ramenée à 0 ; `espace` d'un autre utilisateur : 404 avant toute lecture ; total compté par la base | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:347-360` ; `argos-server/src/main/java/io/argos/commun/Pagination.java:20-27` ; `argos-server/src/main/java/io/argos/regintel/FichesEnBase.java:95-108` |
| Action d'expertise, visibilité | la fiche est lue sous le contexte de l'appelant dans l'espace de la fiche ; fiche invisible : refus `NON_MEMBRE` (404 journalisé) ; visible d'un non-expert : `ROLE_INSUFFISANT` (403 journalisé) | `argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:237-263` |
| Fiche en attente et non-expert | la base ne restitue une fiche non validée qu'aux experts d'un de ses domaines : un membre non expert reçoit 404 | `argos-server/src/main/resources/db/migration/V16__veille_reglementaire.sql:201-206`, `282-283` |
| Lecture d'une fiche d'un autre espace | fiche existante mais invisible : refus hors périmètre (404 journalisé) ; identifiant inconnu : 404 | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:260-264` |
| Fiche décidée | corriger, valider et rejeter exigent l'état « en attente de validation », sinon 409 `FICHE_DECIDEE` ; le contrôle suit la validation de la saisie (résumé, motif) | `argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:80-94`, `135-137`, `154-160`, `355-359` |
| Transition | état demandé inconnu : 400 `ETAT_INCONNU`, avant tout accès à la fiche ; fiche non validée : 409 `TRANSITION_REFUSEE` ; hors de l'ordre : 409 `TRANSITION_REFUSEE` ; vers « spécifié » sans demande liée : 409 `DEMANDE_EVOLUTION_REQUISE` ; l'historique n'est écrit qu'après la mise à jour | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:312-322` ; `argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:168-179` ; `argos-server/src/main/java/io/argos/regintel/CycleVie.java:23-51` |
| Domaines d'un espace | le rôle d'administrateur de l'espace est contrôlé d'abord (403, ou 404 pour un non-membre) ; création refusée quand l'espace compte 100 domaines et que le code est nouveau : 400 `DONNEE_INVALIDE`, attribut `code` ; le libellé d'un code existant reste enregistrable | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:168-172` ; `argos-server/src/main/java/io/argos/catalog/dictionnaire/DictionnaireMetier.java:53`, `120-138` |
| Règles d'un domaine | liste absente ou de plus de 200 règles : 400 `DONNEE_INVALIDE`, attribut `regles`, avant toute écriture ; la borne compte les règles reçues, doublons compris | `argos-server/src/main/java/io/argos/catalog/dictionnaire/DictionnaireMetier.java:48`, `154-169`, `244-247` |
| Experts d'un domaine | liste absente ou de plus de 50 comptes : 400 `DONNEE_INVALIDE`, attribut `comptes`, avant toute écriture | `argos-server/src/main/java/io/argos/catalog/dictionnaire/DictionnaireMetier.java:54`, `175-179` |
| Jours de rappel | défaut `argos.reglementaire.rappels-jours=90,30,7` tant que l'espace n'a rien réglé ; saisie de 1 à 10 valeurs, chacune entre 0 et 365, sinon 400 `DONNEE_INVALIDE`, attribut `rappelsJours` ; valeurs dédoublonnées et triées de la plus grande à la plus petite ; écriture réservée à l'administrateur de l'espace | `argos-server/src/main/java/io/argos/regintel/EcheancesReglementaires.java:42-44`, `91-95`, `168-181` ; `argos-server/src/main/resources/application.properties:598` ; `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:211-226` |
| Abandon au cinquième échec | un échec propre aux archives du jour incrémente `echecs` ; l'échec qui porte le compte à `argos.reglementaire.tentatives-max` (5) abandonne le jour et la collecte continue ; avant, le jour reste en échec et la collecte s'arrête sur lui ; un rejeu n'abandonne jamais | `argos-server/src/main/java/io/argos/regintel/CollecteReglementaire.java:230-232`, `249-258`, `407-418` ; `argos-server/src/main/resources/application.properties:595` |
| Fenêtre de reprise | la borne vaut le jour courant moins 30 jours (`reprise-jours-max` = 31, jour courant compris) ; un jour en échec strictement antérieur à la borne est abandonné en début de collecte | `argos-server/src/main/java/io/argos/regintel/CollecteReglementaire.java:131-133`, `343-354` ; `argos-server/src/main/resources/application.properties:594` |
| Rejeu | réservé à l'administrateur plateforme (403 sinon) | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:382-393` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| REG-01 | D3 | DF-REG-4 de la fiche (existant) |
| REG-05 | Contexte technique (visibilité, fiche décidée) | DF-REG-3 de la fiche (existant) |
| REG-06 | Contexte technique (transition) | DF-REG-3 de la fiche (existant) |
| REG-07 | Contexte technique (jours de rappel) | aucun |
| REG-11 | Contexte technique (calendrier) | aucun |
| REG-15 | Contexte technique (transition) ; D2 | DF-REG-3 de la fiche (existant) |
| REG-16, REG-17, REG-18 | Contexte technique (domaines, règles, experts) ; D2 | DF-REG-5 de la fiche (existant) |
| REG-19 | Contexte technique (jours de rappel) | aucun |
| REG-20 | Contexte technique (abandon, fenêtre, rejeu) | DF-REG-4 de la fiche (existant) |

## Vues du changement

Non applicable — aucun comportement exécutable ne change, donc aucune vue nouvelle n'est à dessiner. Les vues en vigueur de la [fiche](/docs/specifications/veille-reglementaire.md) couvrent déjà chaque exigence du delta, et en dessiner une seconde version serait une copie concurrente :

| Vue exigée par les règles | Fait qui la rend sans objet |
|---|---|
| Composants | aucune partie ni dépendance ne change |
| Séquence nominale et refus | les refus d'une action d'expertise sont dans le tableau de DF-REG-3, ceux d'une demande d'évolution dans DF-REG-2 ; aucun enchaînement nouveau |
| États | DF-REG-3 montre déjà les états d'une fiche, la condition « demande liée » et les refus ; DF-REG-4 montre déjà l'abandon au cinquième échec, hors de la fenêtre, et le rejeu |
| Domaine | DF-REG-5 porte déjà les multiplicités 0..200 règles et 0..50 experts et l'invariant des 100 domaines |
| Activité ou décision | aucune règle de décision nouvelle : chaque borne est une comparaison simple |
| Persistance, paquets, cas d'utilisation, déploiement, contexte externe | ni table, ni dépendance entre modules, ni acteur, route ou outil, ni conteneur, ni système externe ne change |

## Objectifs et non-objectifs

**Objectifs :**
- écrire les bornes et les refus tels que le code les applique, avec leur preuve ;
- donner à chaque scénario nouveau un test qui le nomme ;
- décrire l'écart de la liste des fiches et le soumettre au porteur (Q-1).

**Non-objectifs :**
- modifier le code de production ;
- écrire une exigence sur la liste des fiches avant la réponse à Q-1 ;
- modifier REG-09, REG-04, REG-13 ou REG-14 ; scinder REG-02, REG-07, REG-12 ou REG-13.

## Composants impactés, responsabilités et frontières

Non applicable — aucun composant n'est modifié ; `reg-intel`, `catalog` et la couche `api` sont seulement décrits.

## Modèle de domaine et invariants

Non applicable — le modèle ne change pas ; voir DF-REG-5 de la fiche.

## Traitements et interactions

Non applicable — voir DF-REG-2 et DF-REG-3 de la fiche.

## Règles de décision

Non applicable.

## Acteurs et cas d'utilisation

Non applicable — aucun acteur, écran, route ni outil nouveau.

## États et transitions

Non applicable — voir DF-REG-3 (fiche) et DF-REG-4 (jour de collecte) ; aucun état ni transition n'est ajouté ou retiré.

## Contrats d'interface

Aucun changement. Les routes décrites existent dans le contrat (`argos-ui/src/api/openapi.json`). Le contrat ne documente pas tous les codes de refus écrits ici (par exemple le 409 du rejet et le 403 des écritures du dictionnaire autres que la création d'un domaine) : `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:296-303` ne déclare aucune réponse d'erreur. Cet écart de documentation de l'API n'est pas traité ici.

## Persistance et intégrité

Non applicable — aucune table, colonne ni contrainte ne change.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Aucun changement. Les scénarios REG-05-S3, REG-06-S6, REG-11-S7, REG-15-S3, REG-16-S5, REG-17-S3, REG-18-S3 et REG-19-S7 fixent l'ordre existant : l'appelant d'un autre espace reçoit 404 avant tout contrôle d'état ou de borne, de sorte qu'un refus 400 ou 409 ne révèle pas l'existence d'une fiche ni d'un domaine. Une exception connue : un état de transition inconnu donne 400 avant l'accès à la fiche (`ReglementaireResource.java:314-320`), quel que soit l'identifiant ; la réponse ne dépend donc pas de l'existence de la fiche.

## Gestion des erreurs et reprise

Non applicable — REG-20 décrit la reprise existante (DF-REG-4).

## Observabilité

Non applicable — les refus `NON_MEMBRE` et `ROLE_INSUFFISANT` sont déjà journalisés dans `refus_acces`.

## Performance et stratégie de mesure

Non applicable. La liste des fiches lit au plus 200 lignes par appel ; sa pagination éventuelle relève de Q-1.

## Compatibilité, migration et retour arrière

Non applicable — aucun déploiement. Retour arrière : retirer le delta avant archivage.

## Déploiement et systèmes externes

Non applicable.

## Recherche dans l'existant

Non applicable — le changement n'écrit aucun mécanisme. Pour les tests, le socle fournit déjà ce qu'il faut : `argos-server/src/test/java/io/argos/testsupport/ReglementaireFixtures.java` (archives JORF simulées, textes et fiches posés en base), `argos-server/src/test/java/io/argos/testsupport/StubServer.java` (archive en échec) et `argos-server/src/test/java/io/argos/testsupport/Api.java` (appels sous un compte réel). Pour Q-1, si l'option A est retenue : `commun.Pagination`, `commun.Page` et `api.ParametresPagination` existent et servent déjà le calendrier.

## Décisions, alternatives et compromis

### D1 — La liste des fiches n'est pas écrite comme exigence

- **Statut** : [PROPOSITION].
- **Choix** : aucun scénario ni exigence ne fixe la borne de 200 de `GET /api/v1/reglementaire/fiches` ; l'écart est décrit et soumis au porteur (Q-1 de la proposition).
- **Justification** : écrire la borne rendrait conforme un comportement que le point 4 d'ARCH-0059 et PERF-03 contredisent ; la paginer contredit l'exception du point 5 du même ADR. Les deux lectures demandent un arbitrage.
- **Alternatives écartées** : inscrire « 200 fiches au plus » dans REG-13 — réécrit une exigence pour la rendre conforme au code ; exiger la pagination — décision structurante (contrat REST, ADR) qui n'appartient pas à un changement documentaire.
- **Compromis** : REG-13 (« lister les fiches visibles ») reste sans scénario de volume.
- **ADR** : candidat si l'option A de Q-1 est retenue : un ADR remplaçant ARCH-0059 sur son point 5, ou une clarification décidée par le porteur.

### D2 — Des exigences ajoutées plutôt que REG-06 et REG-12 réécrites

- **Statut** : [PROPOSITION].
- **Choix** : la condition du passage à « spécifié » (REG-15) et les bornes du dictionnaire et des rappels (REG-16 à REG-19) sont des exigences distinctes, une par borne.
- **Justification** : l'énoncé d'une exigence existante ne change que sur décision du porteur ; REG-12 est une exigence de l'IHM, alors que ces refus sont ceux de l'API ; chaque borne a son refus observable et ses deux scénarios de borne. REG-15 ne contredit pas REG-06 : « refuser toute transition hors de cet ordre » fixe un maximum, que REG-15 restreint pour un passage.
- **Alternatives écartées** : compléter REG-06 ou REG-12 — énoncé modifié sans décision, et REG-12 déjà non atomique ; une seule exigence pour les trois bornes du dictionnaire — trois comportements dans un énoncé.
- **Compromis** : la capacité passe de 14 à 20 exigences ; DF-REG-3 et DF-REG-5 les réunissent.
- **ADR** : non : décision locale ; BE-0030 (Accepté) est appliqué.

### D3 — REG-01-S2 garde son titre

- **Statut** : [DÉCISION] pour la source (Q-1 de la fiche, 2026-11-17) ; [PROPOSITION] pour la forme.
- **Choix** : le scénario garde le titre « API indisponible » et son `GIVEN` nomme les archives du Journal officiel de la DILA.
- **Justification** : la règle des deltas interdit de renommer un scénario hors d'un retrait suivi d'un ajout ; le sens ne change pas (source indisponible, reprise au jour manqué).
- **Alternatives écartées** : retirer REG-01-S2 et l'ajouter sous un autre nom — un identifiant de plus pour un libellé.
- **Compromis** : le titre garde le mot « API ».
- **ADR** : non.

## Risques

- Un test de borne coûteux (100 domaines, 200 règles, 50 experts membres) → poser l'état par la base de test quand la route n'est pas l'objet du scénario, et n'appeler l'API que pour la demande à la borne.
- Un test de fenêtre qui dépend de la date réelle (REG-20-S3, S4) → passer le jour courant à `collecter`, comme `CollecteReglementaireTest#jourEnEchecHorsDeLaFenetreDeRepriseAbandonne`.
- Archivage avant la réponse à Q-5 → les exigences REG-15 à REG-20 gardent le statut [PROPOSITION].
- Chevauchement avec `borner-envoi-et-liens-des-alertes` → ce delta ne recopie pas REG-14.

## Écarts code / tests / specs / documentation

| Écart | Sources comparées | Traitement |
|---|---|---|
| Liste des fiches bornée à 200, sans total ni page | `ReglementaireResource.java:236-251` ; ARCH-0059, points 4 et 5 ; PERF-03 ; REG-11 | Q-1 de la proposition ; tâche 3.1 (fiche, « Écarts constatés ») |
| Demande d'évolution admise à « spécifié » et « livré » | `ExpertiseFiches.java:347-353` ; REG-09, REG-09-S3 | Q-2 ; REG-09 non modifiée |
| « produite par l'IA » | REG-04-S1 ; `argos-server/src/main/java/io/argos/aigateway/ReponseIa.java:19` | Q-3 |
| `DOMAINE_REQUIS` inatteignable par l'API | `ExpertiseFiches.java:141-143`, `332-335` ; migration V16, lignes 201-206 et 282-283 ; fiche, tableau de DF-REG-3 | Q-4 ; aucun scénario écrit |
| Fiche, « Écrans » : « 200 au plus » pour la liste des fiches | fiche ; Q-1 | à réviser selon la réponse à Q-1 |
| Codes de refus absents du contrat OpenAPI | `ReglementaireResource.java:296-303` | consigné, non traité |

## Stratégie de vérification

Niveau « intégration » : application démarrée et base réelle, comme `argos-server/src/test/java/io/argos/chain/VeilleReglementaireTest.java` et `argos-server/src/test/java/io/argos/regintel/CollecteReglementaireTest.java`, qui portent déjà des preuves de même nature (jetons réels, RLS sous `argos_app`, archives simulées). `VeilleReglementaireTest` compte 734 lignes : les tests nouveaux vont dans une classe à créer à côté, pour rester sous 800 lignes par fichier de test.

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| REG-01-S2 | intégration | `regintel/CollecteReglementaireTest#reg01S2SourceIndisponiblePuisRepriseDuJourManque` | écrit, non exécuté pour ce changement |
| REG-05-S3, S5 | intégration | assertions partielles dans `chain/VeilleReglementaireTest#reg05S1Reg05S2CorrectionValidationHistoriqueEtVisibilite` ; méthodes à écrire | à écrire |
| REG-05-S4 | intégration | correction refusée présente dans la même méthode ; validation et rejet à ajouter | à renommer et compléter |
| REG-06-S3, S6 | intégration | méthodes à écrire | à écrire |
| REG-06-S4, S5 | intégration | assertions présentes dans `chain/VeilleReglementaireTest#reg06Reg08S1CycleDeVieEtDemandeDEvolution` et dans la méthode de REG-05 ; à extraire | à renommer |
| REG-07-S2 | intégration | assertion présente dans `chain/VeilleReglementaireTest#dictionnaireReserveALAdministrateurEtExpertsMembres` ; à extraire | à renommer |
| REG-11-S5 à S7 | intégration | méthodes à écrire | à écrire |
| REG-15-S1, S2 | intégration et unitaire | assertions présentes dans `reg06Reg08S1CycleDeVieEtDemandeDEvolution` et `regintel/QualificationEtDatesTest#reg06S2TransitionInvalide` ; à extraire | à renommer |
| REG-15-S3 | intégration | méthode à écrire | à écrire |
| REG-16 à REG-18, bornes | intégration | méthodes à écrire ; règle unitaire des 201 règles : `catalog/dictionnaire/ValidationReglesTest#listeAbsenteOuAuDelaDuMaximumRefusee` | à écrire |
| REG-16-S4 | intégration | assertion présente dans `dictionnaireReserveALAdministrateurEtExpertsMembres` ; à extraire | à renommer |
| REG-19-S1 à S7 | intégration | S3 et S6 présents dans `VeilleReglementaireTest` ; les autres à écrire | à écrire et renommer |
| REG-20-S1, S2, S5 | intégration | `regintel/CollecteReglementaireTest#jourEnEchecRepeteAbandonnePuisRejoue` ; à scinder | à renommer |
| REG-20-S3, S4 | intégration | méthodes à écrire, aux dates exactes | à écrire |
| REG-20-S6 | intégration | assertion présente dans `regintel/CollecteReglementaireTest#etatEtRejeuReservesALAdministrateurPlateforme` ; à compléter par l'état du jour | à renommer et compléter |

## Documentation durable impactée

- [/docs/specifications/veille-reglementaire.md](/docs/specifications/veille-reglementaire.md) : en-tête (changement cité), règles métier (REG-15 à REG-20), écarts constatés (liste des fiches, REG-09-S3, mention de l'IA, `DOMAINE_REQUIS`), questions ouvertes, critères d'acceptation, traçabilité.
- [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de la capacité et inventaire OpenSpec.
- Aucune vue dessinée : rien à reporter vers une fiche ni vers arc42.

## Questions ouvertes

Aucune question propre à la conception ; Q-1 à Q-5 sont dans la proposition.
