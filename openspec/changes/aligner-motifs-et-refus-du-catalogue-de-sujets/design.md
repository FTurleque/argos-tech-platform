# Conception : aligner les motifs et les refus du catalogue de sujets

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il écrit dans la spec de `catalogue-sujets` ce que le serveur fait déjà, corrige une ligne Source selon la [DÉCISION] du porteur du 2026-12-24, et renomme ou complète des tests. Ce document porte les preuves de l'existant et la stratégie de vérification.

## Contexte technique

Motivation : [proposal.md](proposal.md). Chaque ligne est [EXISTANT], lue dans le code le 2026-12-24 ; aucun test n'a été exécuté. Les chemins sans préfixe sont relatifs à `argos-server/src/main/java/io/argos/`, ceux des tests à `argos-server/src/test/java/io/argos/`.

| Exigence, scénario | Comportement constaté | Preuve dans le code | Test existant |
|---|---|---|---|
| SUJ-01-S2, SUJ-01-S6 | une fiche n'est refusée pour absence de critère que si elle n'a ni technologie, ni paquet, ni source, ni produit du calendrier, ni source éditoriale | `catalog/sujet/ValidateurSujets.java:88-92` ; `catalog/sujet/CriteresSujet.java:22` | `catalog/sujet/ValidateurSujetsTest.java:67` (S2) ; aucun pour S6 |
| SUJ-02-S1 | état de suivi parmi `SUIVI`, `INCLUS`, `NON_SUIVI`, l'inclusion l'emportant | `api/SuiviDesSujets.java:134-141` | `api/SujetsResourceTest.java:94` |
| SUJ-02-S6 | la ressource exige un appelant authentifié | `api/SujetsResource.java:36` | `api/SujetsResourceTest.java:196` (401 des trois routes) |
| SUJ-03-S4 | un suivi qui retrouve un abonnement suspendu le réactive, réponse 200 | `api/SuivisPersonnels.java:58-60` ; `api/SujetsResource.java:121` | `api/SujetsResourceTest.java:182` |
| SUJ-04-S3 | la fin de suivi cherche d'abord le sujet au catalogue, 404 s'il est absent | `api/SuiviDesSujets.java:106-109` | `api/SujetsResourceTest.java:223` (assertion 404) |
| SUJ-04-S4 | seuls les abonnements personnels de l'appelant sont supprimés | `api/SuivisPersonnels.java:71-80`, `:83-91` | `api/SujetsResourceTest.java:299` |
| SUJ-05-S2 | suivre un sujet à l'état `INCLUS` lève un refus rendu en 409 `SUJET_INCLUS`, avant toute création | `api/SuiviDesSujets.java:92-94` ; `api/SujetsResource.java:123-126` | `api/SujetsResourceTest.java:234` |
| SUJ-05-S3, SUJ-05-S4 | l'état « inclus » vient des abonnements d'équipe actifs de l'appelant dans les espaces dont il est membre | `api/SuiviDesSujets.java:112-126` | `api/SujetsResourceTest.java:234` (renoncement), `:251` (non-membre) |
| SUJ-06-S3 | le nombre de comptes vaut 0 en base sous 5, le nombre exact à partir de 5 | `argos-server/src/main/resources/db/migration/V42__statistiques_des_sujets.sql:48`, `:62`, `:84` | `api/SujetsResourceTest.java:259` (5 comptes restitués, 2 comptes masqués) |
| SUJ-06-S4, SUJ-06-S5 | le catalogue lit les indicateurs enregistrés au dernier recalcul ; un sujet jamais recalculé n'en a pas | `catalog/sujet/StatistiquesSujets.java:49-60` ; `api/SuiviDesSujets.java:128-131` | `api/SujetsResourceTest.java:259` (sujet `docker` sans indicateur) ; aucun pour S4 |
| SUJ-06-S6 | un échec d'accès à la base pendant le recalcul planifié est journalisé, les valeurs précédentes restent | `api/CalculStatistiquesSujets.java:59-70` | `api/CalculStatistiquesSujetsTest.java:136` |
| SUJ-10 (Source) | « Actualités » restitue des motifs, l'IHM les affiche sous « Suivi pour : » | `api/veille/ActualitesResource.java:79`, `:112` ; `argos-ui/src/api/actualites.ts:131` ; `argos-ui/src/contenu/ElementActualite.vue:58` | non recherché : le comportement est exigé par PRF-23 |
| SUJ-14-S2, SUJ-14-S3 | un texte blanc ne restreint pas ; un texte non blanc compte au moins un caractère une fois sans accents | `catalog/sujet/CatalogueSujets.java:119-121` ; `catalog/TexteCherche.java:29-32` | aucun pour S2 ni S3 |
| SUJ-15-S1, SUJ-15-S2 | refus si le texte, espaces de bord retirés, dépasse 100 caractères | `api/SujetsResource.java:42`, `:71-76` | `api/SujetsResourceTest.java:313` (101 caractères) ; aucun à 100 |
| SUJ-15-S3, SUJ-15-S4 | `suivis` absent, vide ou `false` vaut faux, `true` vaut vrai, toute autre valeur est refusée | `api/SujetsResource.java:61-69` | `api/SujetsResourceTest.java:313` (`peut-etre`) ; aucun pour la valeur vide |

Valeurs lues dans le code et non reprises dans la spec, faute de source : canal `in_app` et fréquence `daily` (`api/SuivisPersonnels.java:27-31`, Q-1 de la proposition) ; limite de 60 requêtes par minute et par compte (`api/RessourceLimiteeParCompte.java:23`, `argos-server/src/main/resources/application.properties:339`, Q-2).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| SUJ-01 | Contexte technique ; D2 | aucun (DF-SUJ-4 en vigueur) |
| SUJ-02 | Contexte technique | aucun |
| SUJ-03 | Contexte technique ; D3 | aucun (DF-SUJ-3 en vigueur) |
| SUJ-04 | Contexte technique | aucun (DF-SUJ-1 en vigueur) |
| SUJ-05 | Contexte technique ; D3 | aucun (DF-SUJ-1, DF-SUJ-3 en vigueur) |
| SUJ-06 | Contexte technique | aucun |
| SUJ-10 | D1 | aucun |
| SUJ-14 | Contexte technique | aucun |
| SUJ-15 | Contexte technique ; D4 | aucun |

## Vues du changement

Non applicable — aucun comportement exécutable ne change, donc aucune vue n'a d'existant et de cible à opposer. Les vues en vigueur couvrent déjà ce que le delta écrit : DF-SUJ-1 (état d'une vignette, 409 `SUJET_INCLUS`), DF-SUJ-3 (séquence de « Suivre » et ses refus, 429 et 409 compris), DF-SUJ-4 (composition d'une fiche). La tâche 2.3 vérifie que DF-SUJ-4 montre la source éditoriale comme critère.

## Objectifs et non-objectifs

- Objectif : que chaque refus et chaque borne du catalogue de sujets que le serveur applique ait son exigence et son scénario, et que SUJ-10 ne contredise plus PRF-23.
- Non-objectif : changer le code, fixer une valeur sans source, scinder SUJ-12, réécrire SUJ-13.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `catalog` | décrit : validation des fiches, recherche, indicateurs | être modifié | existant |
| `API & Security` | décrit : routes `/api/v1/sujets`, refus 400, 401, 404, 409 | être modifié | existant |
| IHM `argos-ui` | décrite : vignettes et leurs indicateurs | être modifiée | existant |

## Modèle de domaine et invariants

Non applicable — aucun type, port ni record ne change.

## Traitements et interactions

Non applicable — aucun traitement ne change ; la séquence de « Suivre » est DF-SUJ-3 de la fiche.

## Règles de décision

Non applicable — la décision de l'état d'une vignette est DF-SUJ-1 de la fiche, inchangée.

## Acteurs et cas d'utilisation

Non applicable — ni acteur, ni écran, ni route, ni outil MCP nouveau.

## États et transitions

Non applicable — aucun cycle de vie introduit ni modifié.

## Contrats d'interface

Non applicable — le contrat de `/api/v1/sujets` est inchangé ; les codes décrits y figurent déjà (`api/SujetsResource.java:89-94`, `:107-116`, `:132-136`).

## Persistance et intégrité

Non applicable — aucune table, colonne ni contrainte ne change.

## Transactions, concurrence et idempotence

Non applicable — aucun traitement ne change.

## Sécurité et isolation

Aucun changement. SUJ-05-S4 écrit un isolement déjà en place : l'état « inclus » ne se lit que dans les abonnements d'équipe des espaces dont l'appelant est membre (`api/SuiviDesSujets.java:115-116`). SUJ-04-S4 écrit que la fin de suivi n'atteint que les abonnements personnels de l'appelant.

## Gestion des erreurs et reprise

Aucun changement. SUJ-06-S6 écrit la reprise existante : un recalcul en échec garde les valeurs précédentes.

## Observabilité

Non applicable — aucun journal ni métrique ne change.

## Performance et stratégie de mesure

Non applicable — aucune cible ; la limite de débit est Q-2 de la proposition.

## Compatibilité, migration et retour arrière

Non applicable — aucun déploiement. Le retour arrière est l'abandon du changement avant archivage.

## Déploiement et systèmes externes

Non applicable — aucun conteneur, réseau ni système externe concerné.

## Recherche dans l'existant

Non applicable — le changement n'écrit aucun mécanisme.

## Décisions, alternatives et compromis

### D1 — SUJ-10 ne dit rien d'« Actualités »

- **Statut** : [DÉCISION] — porteur du projet, 2026-12-24.
- **Choix** : retirer de la Source de SUJ-10 la mention « "Actualités" ne porte aucun motif » et y citer la décision ; le texte de l'exigence, qui porte sur « Ma veille » et le fil des abonnements, reste tel quel.
- **Justification** : PRF-23 exige déjà les motifs dans « Actualités » ; une exigence ne s'écrit qu'une fois.
- **Alternatives écartées** : étendre SUJ-10 à « Actualités » — doublon de PRF-23, source de la prochaine contradiction.
- **Compromis** : l'écart sur les articles des sources éditoriales (sans motif) reste ouvert, Q-5.
- **ADR** : non : décision locale.

### D2 — La source éditoriale est un critère d'une fiche

- **Statut** : [DÉCISION] — Q-3 du porteur (2026-12-10), ADR-0050 (Accepté, archivé).
- **Choix** : réécrire SUJ-01-S2 sous son titre pour compter la source éditoriale, et ajouter SUJ-01-S6 plutôt que modifier SUJ-01-S4.
- **Justification** : la conception archivée de `suivre-des-sujets` fait désigner une source éditoriale par un critère de la fiche ; le scénario S2 date d'avant cette décision. S4 garde son test tel quel.
- **Alternatives écartées** : consigner un écart dans la fiche sans toucher au scénario — le scénario resterait faux au regard d'une décision du porteur, pas seulement du code.
- **Compromis** : SUJ-01-S6 n'a pas de test ; la tâche 2.1 l'écrit.
- **ADR** : non : décision déjà portée par ADR-0050.

### D3 — Le refus 409 est porté par SUJ-05, la réactivation par SUJ-03

- **Statut** : [PROPOSITION] de ce changement.
- **Choix** : écrire le refus `SUJET_INCLUS` dans SUJ-05, qui définit « inclus », et la réactivation d'un suivi suspendu dans SUJ-03.
- **Justification** : SUJ-03 atteint 476 caractères ; y ajouter le refus dépasserait 500. Le refus découle de l'état « inclus ».
- **Alternatives écartées** : une exigence nouvelle pour le seul 409 — elle répéterait la définition de SUJ-05.
- **Compromis** : SUJ-05 énonce un état et son refus.
- **ADR** : non : décision locale.

### D4 — Une exigence nouvelle pour les paramètres refusés

- **Statut** : [PROPOSITION] de ce changement.
- **Choix** : SUJ-15 porte la borne de 100 caractères et la valeur de `suivis`, hors de SUJ-02 et de SUJ-14.
- **Justification** : SUJ-02 atteint 469 caractères ; SUJ-14 énonce une autre règle (le compte sans accents) et son titre ne peut changer hors d'un RENAMED. Les termes « 100 caractères » et `suivis=` ne figurent dans aucune autre exigence de `/openspec/specs/` ni dans un delta actif.
- **Alternatives écartées** : descendre les refus dans des scénarios de SUJ-02 — un MUST ne descend pas dans un scénario.
- **Compromis** : la borne de 100 n'a d'autre source que le code et la fiche ; Q-3 la fait confirmer.
- **ADR** : non : décision locale.

## Risques

- [Un renommage de test fait perdre une assertion] → les tâches scindent sans retirer d'assertion, et chaque scénario garde une assertion positive à côté de son refus.
- [Une réponse à Q-1, Q-2 ou Q-4 change le comportement] → elle ouvre un changement avec code ; ce delta ne fige aucune de ces valeurs.

## Écarts code / tests / specs / documentation

| Écart | Sources comparées | Conséquence | Traitement |
|---|---|---|---|
| Source de SUJ-10 contre PRF-23 | spec `catalogue-sujets`, spec `profils-veille`, `api/veille/ActualitesResource.java:79` | deux exigences contradictoires | ce changement (D1) |
| SUJ-01-S2 énumère quatre critères | spec, `catalog/sujet/ValidateurSujets.java:88-92` | scénario faux pour une fiche à seule source éditoriale | ce changement (D2) |
| Article d'une source éditoriale sans motif | PRF-23, `api/veille/ActualitesResource.java:122-127` | l'utilisateur ne voit pas quel sujet lui vaut l'article | Q-5 ; écart à consigner dans la fiche (tâche 2.2) |
| Fin de suivi d'un sujet retiré : 404 | SUJ-08, `catalog/sujet/CatalogueSujets.java:105-108`, `api/SuiviDesSujets.java:107` | l'abonnement ne se supprime que depuis la page des abonnements | Q-4 ; écart à consigner dans la fiche (tâche 2.2) |
| SUJ-06-S2 : 4 comptes dans la spec, 2 dans le test | spec, `api/SujetsResourceTest.java:259` | valeur juste sous le seuil non prouvée | tâche 1.6 |
| Fiche : « "Actualités" ne porte aucun motif », « motifs dans "Ma veille" seulement » | fiche `catalogue-sujets`, décision du 2026-12-24 | fiche contraire à la décision | tâche 2.1 |

## Stratégie de vérification

Tous les tests du serveur cités sont de même nature que l'existant : application démarrée et base réelle (`SujetsResourceTest`, `CalculStatistiquesSujetsTest`) ou unitaire (`ValidateurSujetsTest`). La part « vignette » des scénarios SUJ-06 se prouve dans `argos-ui/tests/sujets.test.mjs`.

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| SUJ-01-S2 | unitaire | `ValidateurSujetsTest#suj01S2UneFicheSansCritereEstRefusee` | écrit, non exécuté ici |
| SUJ-01-S6 | unitaire | test à écrire dans `ValidateurSujetsTest` | à écrire |
| SUJ-02-S1 | intégration | `SujetsResourceTest#suj02S1OngletDeveloppement` | écrit, non exécuté ici |
| SUJ-02-S6 | intégration | à extraire de `SujetsResourceTest#suj03S3SujetInconnuEtSansJeton` | à renommer |
| SUJ-03-S4 | intégration | `SujetsResourceTest#unSuiviSuspenduEstReactive` | à renommer |
| SUJ-04-S3 | intégration | à extraire de `SujetsResourceTest#suj04S2SujetNonSuivi` | à renommer et compléter |
| SUJ-04-S4 | intégration | `SujetsResourceTest#neplusSuivreNAtteintQueLesAbonnementsDeLAppelant` | à renommer |
| SUJ-05-S2, SUJ-05-S3 | intégration | à extraire de `SujetsResourceTest#suj05S1SujetInclusParLEquipe` | à renommer |
| SUJ-05-S4 | intégration | `SujetsResourceTest#unAbonnementDEquipeNInclutPasLesNonMembres` | à renommer |
| SUJ-06-S3, SUJ-06-S5 | intégration, IHM | à extraire de `SujetsResourceTest#suj06LeNombreDeComptesNEstRestituQuAuSeuil` ; `argos-ui/tests/sujets.test.mjs` | à renommer et compléter |
| SUJ-06-S4 | intégration | test à écrire dans `SujetsResourceTest` | à écrire |
| SUJ-06-S6 | intégration | `CalculStatistiquesSujetsTest#unEchecGardeLesValeursPrecedentes` | à renommer |
| SUJ-10 | revue | relecture de la ligne Source et de la fiche | à faire |
| SUJ-14-S2, SUJ-14-S3 | intégration | tests à écrire dans `SujetsResourceTest` | à écrire |
| SUJ-15-S1, SUJ-15-S4 | intégration | tests à écrire dans `SujetsResourceTest` | à écrire |
| SUJ-15-S2, SUJ-15-S3 | intégration | à extraire de `SujetsResourceTest#parametresInvalides` | à renommer |

## Documentation durable impactée

- `/docs/specifications/catalogue-sujets.md` : en-tête (ce changement), « Règles métier » (ligne SUJ-10), « Interprétations introduites par un changement », « Écarts constatés », « Questions ouvertes » (Q-11 et les questions de la proposition), « Traçabilité » — tâches 2.1 et 2.2.
- `/docs/specifications/README.md` : ligne de la capacité et inventaire OpenSpec — tâche 2.4.
- Aucune vue dessinée : rien à reporter ; DF-SUJ-4 est relue par la tâche 2.3.

## Questions ouvertes

Aucune question propre à la conception : les cinq questions du changement sont dans [proposal.md](proposal.md#questions-ouvertes).
