# Proposition : aligner les motifs et les refus du catalogue de sujets

Type de changement : documentaire (spec de référence, fiche durable, noms de tests), avec un correctif (SUJ-04-S5, tâche 3.1). Parties touchées, selon la carte des parties : « Catalogue et profils » (capacité `catalogue-sujets`) et « Surfaces » (`api`). Aucun autre code de production n'est modifié.

## Why — Pourquoi

La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md#catalogue-sujets) relève pour `catalogue-sujets` une contradiction entre deux exigences (SUJ-10 et PRF-23, motifs dans « Actualités »), un écart entre un scénario et le code (SUJ-01-S2), et des refus et des bornes que le serveur applique sans qu'une exigence ni un scénario les porte (409 `SUJET_INCLUS`, 404 de la fin de suivi, texte cherché borné, seuil de 5 comptes). [DÉCISION — porteur du projet, 2026-12-24] : un changement OpenSpec par capacité, contradictions et écarts avec le code d'abord ; les motifs d'« Actualités » relèvent de PRF-23, limitée à l'existant ; la limite de 60 requêtes par minute et la borne de 100 caractères sont validées ; la fin de suivi d'un sujet retiré du catalogue est un défaut à corriger.

Ce changement n'invente aucun comportement : chaque exigence ou scénario écrit décrit ce que le serveur fait déjà (preuves dans [design.md](design.md#contexte-technique)) ou ce que le porteur a décidé. SUJ-04-S5 décrit la correction d'un défaut, livrée par le commit `81fc94a2`.

## What Changes — Changements

- **SUJ-10** : la mention « "Actualités" ne porte aucun motif » quitte la ligne Source ; les motifs d'« Actualités » relèvent de PRF-23 ([DÉCISION] du 2026-12-24). Le comportement exigé par SUJ-10 ne change pas.
- **SUJ-01** : le scénario S2 compte la source éditoriale parmi les critères d'une fiche, et S6 décrit la fiche dont c'est le seul critère (Q-3 du porteur, 2026-12-10, SUJ-12).
- **SUJ-02** : S1 nomme les trois états de suivi ; S6 porte le refus 401 de l'appelant non authentifié.
- **SUJ-03** : un suivi suspendu est réactivé sans second abonnement (S4).
- **SUJ-04** : la fin de suivi d'un sujet absent du catalogue que l'appelant ne suit pas est refusée en 404 (S3) et ne touche pas au suivi d'un autre compte (S4) ; ne plus suivre un sujet retiré du catalogue supprime l'abonnement personnel et répond 204 (S5, [DÉCISION] du 2026-12-24 : défaut du code, corrigé par le commit `81fc94a2`, preuve en tâche 3.1).
- **SUJ-05** : la demande de suivre un sujet inclus est refusée en 409 `SUJET_INCLUS` (S2) ; scénarios du renoncement à un abonnement facultatif (S3) et de l'appelant d'un autre espace (S4).
- **SUJ-06** : scénarios au seuil exact de 5 comptes (S3), entre deux recalculs (S4), avant le premier recalcul (S5) et après un recalcul en échec (S6).
- **SUJ-14** : scénarios du texte d'un caractère (S2) et du texte blanc (S3), que l'exigence énonce déjà.
- **SUJ-15** (nouvelle, [EXIGENCE]) : refus 400 d'un texte cherché de plus de 100 caractères, borne validée (décision du porteur du projet, 2026-12-24), et d'une valeur de `suivis` inconnue, avec les scénarios à 100 et à 101 caractères.
- **SUJ-16** (nouvelle, [EXIGENCE]) : refus 429 `LIMITE_DEBIT`, en-tête `Retry-After`, au-delà de 60 requêtes par minute et par compte sur `/api/v1/sujets`, limite validée (décision du porteur du projet, 2026-12-24), avec les scénarios à la soixantième et à la soixante-et-unième requête.

Aucune rupture de contrat : les réponses décrites sont celles du serveur livré, sauf le 204 de SUJ-04-S5, qui remplace un 404 pour le seul appelant qui suit encore le sujet retiré.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité nouvelle.

### Modified Capabilities — Capacités modifiées

- `catalogue-sujets` : SUJ-01, SUJ-02, SUJ-03, SUJ-04, SUJ-05, SUJ-06, SUJ-10 et SUJ-14 modifiées ; SUJ-15 et SUJ-16 ajoutées.

## Périmètre

### Inclus

- Le delta de spec de `catalogue-sujets` : 8 exigences modifiées, 2 ajoutées, 24 scénarios ajoutés, 3 scénarios réécrits sous leur titre (SUJ-01-S2, SUJ-02-S1, SUJ-04-S3).
- Le correctif de la fin de suivi d'un sujet retiré du catalogue (SUJ-04-S5), par le skill `corriger-bug`.
- Les tâches qui rattachent chaque scénario nouveau à un test, existant à renommer ou à écrire.
- La mise à jour de la fiche [`catalogue-sujets`](/docs/specifications/catalogue-sujets.md) : retrait de la mention « "Actualités" ne porte aucun motif », écarts et questions de ce changement.

### Exclu

- **Tout code de production autre que le correctif de SUJ-04-S5** : le reste du changement décrit l'existant.
- **Canal et fréquence par défaut d'un suivi (SUJ-03, constat c)** : SUJ-03 porte le canal `in_app` et la fréquence `daily`, valeurs du code (Q-1 ci-dessous).
- **Scission de SUJ-12 (constat c, non atomique)** : huit scénarios à répartir entre collecte, restitution, isolement et validation du catalogue des sources ; la scission n'est pas simple et demande son propre changement.
- **SUJ-13, « une fois livrés » (constat c)** : retirer ce récit suppose de constater ce que « Gérer l'actualité » présente pour la musique et les baromètres de l'emploi, alors que le changement `barometres-emploi` est encore actif ; à traiter à son archivage.
- **Bornes de la fenêtre de 30 jours de SUJ-06** : la date retenue pour compter un élément est une question ouverte de la fiche (Q-17) ; aucun scénario aux bornes tant qu'elle l'est.
- **Motif d'un article de source éditoriale dans « Actualités »** : une actualité de source web n'en porte pas, PRF-23 se limitant à l'existant (décision du porteur du projet, 2026-12-24, Q-5) ; aucun scénario ici.
- **Texte de PRF-23 et constats de la revue sur PRF-16-S3** : capacité `profils-veille`, autre changement.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur connecté | reçoit les refus décrits (401, 404, 409, 400, 429) et les indicateurs des vignettes | [EXISTANT] — `argos-server/src/main/java/io/argos/api/SujetsResource.java` |
| Administrateur d'espace | son abonnement d'équipe rend un sujet « inclus » pour les membres, et pour eux seuls | [EXISTANT] — `SujetsResourceTest#suj05S4AppelantDUnAutreEspace` |
| Exploitant | publie les fiches, dont celles qui n'ont qu'une source éditoriale pour critère | [EXISTANT] — `argos-server/src/main/java/io/argos/catalog/sujet/ValidateurSujets.java` |
| Porteur du projet | a tranché les motifs d'« Actualités » et répondu aux questions Q-2 à Q-5, puis à Q-1 | [DÉCISION] du 2026-12-24 et du 2026-12-25 |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Un changement par capacité, contradictions et écarts avec le code d'abord | [DÉCISION] | porteur du projet, 2026-12-24, [revue](/docs/specifications/revue-2026-12-24.md#décisions-du-porteur) |
| Motifs dans « Actualités » : ils relèvent de PRF-23, limitée à l'existant (affichés quand une entité suivie retient l'élément, absents d'une actualité de source web) ; la mention « ne porte aucun motif » quitte la Source de SUJ-10 et la fiche | [DÉCISION] | décision du porteur du projet, 2026-12-24, même section (seconde série) |
| « Actualités » restitue des motifs et l'IHM les affiche (« Suivi pour : ») | [EXISTANT] | `argos-server/src/main/java/io/argos/api/veille/ActualitesResource.java` ; `argos-ui/src/api/actualites.ts` ; `argos-ui/src/contenu/ElementActualite.vue` |
| Une fiche désigne une source éditoriale par un critère | [DÉCISION] | Q-3 (porteur, 2026-12-10) ; ADR-0050 (Accepté, archivé) ; [conception archivée](/openspec/changes/archive/2026-12-11-suivre-des-sujets/design.md) |
| Refus 409 `SUJET_INCLUS`, réactivation d'un suivi suspendu, 404 de la fin de suivi | [EXISTANT] | `SujetsResourceTest#suj05S2SuiviDUnSujetInclusRefuse`, `#suj03S4SuiviSuspenduReactive`, `#suj04S3SujetInconnu` |
| Texte cherché borné à 100 caractères | [DÉCISION] | décision du porteur du projet, 2026-12-24 (Q-3) ; `argos-server/src/main/java/io/argos/api/SujetsResource.java` (`RECHERCHE_MAX`) ; `SujetsResourceTest#suj15S1TexteDe100Caracteres`, `#suj15S2TexteDe101Caracteres` |
| `suivis` limité à `true` et `false` | [EXISTANT] | `SujetsResourceTest#suj15S3ValeurDeSuivisInconnue`, `#suj15S4SuivisVide` ; fiche, « Entrées, sorties et validations » |
| Seuil de 5 comptes, appliqué en base | [EXIGENCE] | SUJ-06 (D-3 du porteur, 2026-11-29) ; `argos-server/src/main/resources/db/migration/V42__statistiques_des_sujets.sql` |
| Canal `in_app` et fréquence `daily` d'un suivi | [DÉCISION] | Q-1, porteur du projet, 2026-12-25 ; `argos-server/src/main/java/io/argos/api/SuivisPersonnels.java` (`CANAL_PAR_DEFAUT`, `FREQUENCE_PAR_DEFAUT`) |
| Limite de 60 requêtes par minute et par compte, refus 429 `LIMITE_DEBIT` avec `Retry-After` | [DÉCISION] | décision du porteur du projet, 2026-12-24 (Q-2) ; `argos-server/src/main/resources/application.properties:339` ; `argos-server/src/main/java/io/argos/api/GestionErreurs.java` (`limiteDebit`) ; `LimiteDebitSujetsValeurTest`, `LimiteDebitSujetsTest` |
| Ne plus suivre un sujet retiré du catalogue supprime l'abonnement personnel (204) | [DÉCISION] | décision du porteur du projet, 2026-12-24 (Q-4) ; `argos-server/src/main/java/io/argos/api/SuiviDesSujets.java` (`nePlusSuivre`) ; `SujetsResourceTest#suj04S5SujetRetireDuCatalogue` |

## Écarts constatés

Comparés : la spec de référence, la fiche, le code de `io.argos.api` et `io.argos.catalog.sujet`, et leurs tests. Les écarts ci-dessous sont ceux du 2026-12-24 ; les tests de tasks.md prouvent leur traitement.

- **SUJ-10 contre PRF-23** : la Source de SUJ-10 dit qu'« Actualités » ne porte aucun motif ; PRF-23 les exige et le code les restitue. Traité par ce changement.
- **SUJ-01-S2 contre le code** : le scénario énumère quatre critères ; le validateur en compte cinq, source éditoriale comprise. Traité par ce changement.
- **Article d'une source éditoriale sans motif** : une actualité de source web, donc aussi l'article d'une source éditoriale d'un sujet suivi (SUJ-12), est restituée sans motif (`ActualitesResource`, méthode `depuis`). PRF-23 se limite à l'existant (décision du porteur du projet, 2026-12-24, Q-5) : ce n'est pas un écart de `catalogue-sujets` ; le texte de PRF-23 est porté par un changement de `profils-veille`.
- **Fin de suivi d'un sujet retiré** : un sujet retiré du catalogue n'est plus trouvé, et la demande de ne plus le suivre répondait 404, l'abonnement conservé (SUJ-08) restant en place. Défaut (décision du porteur du projet, 2026-12-24, Q-4) corrigé par le commit `81fc94a2` : SUJ-04-S5 décrit le comportement du code, la tâche 3.1 en complète la preuve.
- **Limite de débit sans test à sa valeur** : `LimiteDebitSujetsTest` règle la limite à 3 ; `LimiteDebitSujetsValeurTest` prouve la valeur de 60 (tâche 1.13).
- **SUJ-06-S2 contre son test** : le scénario porte sur 4 comptes, le test sur 2 ; la valeur juste sous le seuil n'est pas prouvée. Une tâche complète le test.
- **Tests sans identifiant de scénario** : plusieurs comportements décrits ici sont prouvés par des tests dont le nom ne porte aucun scénario, ou par un test qui en couvre plusieurs. Les tâches les renomment ou les scindent.

## Impact

- **Composants** (noms de arc42 §5) : `catalog`, décrit et non modifié ; `API & Security`, modifié par le seul correctif de SUJ-04-S5 (`api/SuiviDesSujets`).
- **Contrats d'interface** (OpenAPI, MCP, webhooks, événements) : aucun code de réponse nouveau ; les codes décrits, 429 compris, figurent déjà dans le contrat de `/api/v1/sujets`. La description du 404 de `DELETE /api/v1/sujets/{id}/suivi` est précisée par le correctif (sujet absent du catalogue et non suivi).
- **Données et persistance** : aucun changement.
- **Sécurité, confidentialité, droits** : aucun changement ; le scénario SUJ-05-S4 écrit l'isolement entre espaces déjà prouvé par un test.
- **Exploitation et observabilité** : aucun changement.
- **Documentation durable à mettre à jour** : fiche `/docs/specifications/catalogue-sujets.md` (en-tête, « Règles métier », « Interprétations introduites par un changement », « Écarts constatés », « Questions ouvertes », « Traçabilité ») ; registre `/docs/specifications/README.md` (ligne de la capacité et inventaire OpenSpec).
- **ADR** : aucun ADR à écrire ni à remplacer ; ARCH-0059 (Accepté) et ARCH-0060 (Accepté) s'appliquent sans changement.
- **Effets coûteux à inverser** : aucun (ni migration, ni appel sortant, ni modèle de droits, ni dépendance) ; le correctif de SUJ-04-S5 n'ajoute ni route ni champ.
- **Surfaces** : API REST et IHM, donc le client desktop qui embarque l'IHM. Le serveur MCP n'expose pas le catalogue des sujets.

## Conception requise

Allégée — le changement est local à la fin de suivi d'un sujet : il écrit dans la spec ce que le serveur fait déjà, renomme des tests et corrige un défaut (SUJ-04-S5). La séquence de la fin de suivi est dessinée (DC-1) ; les autres vues en vigueur sont dans la fiche (DF-SUJ-1, DF-SUJ-3, DF-SUJ-4). [design.md](design.md) porte les preuves `chemin:ligne`.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Canal et fréquence par défaut de l'abonnement créé par un suivi (SUJ-03) : le code emploie `in_app` et `daily`. Quelles valeurs l'exigence doit-elle porter ? Reprend Q-8 de la fiche. | non ; répondue le 2026-12-25 : les valeurs du code, inscrites dans SUJ-03 | porteur du projet |
| Q-2 | Limite de débit de `/api/v1/sujets` : le code refuse en 429 au-delà de 60 requêtes par minute et par compte. Cette valeur est-elle validée comme exigence, à l'image des limites validées le 2026-12-24 ? Reprend Q-14 de la fiche. | non — répondue le 2026-12-24 : oui, 60 requêtes par minute et par compte, validée à sa valeur ; SUJ-16 | porteur du projet |
| Q-3 | Borne de 100 caractères du texte cherché (SUJ-15) : présente dans le code et la fiche, absente de la liste des limites validées le 2026-12-24. Est-elle confirmée ? | non — répondue le 2026-12-24 : oui, la borne de 100 caractères est validée ; SUJ-15 est une [EXIGENCE] | porteur du projet |
| Q-4 | Ne plus suivre un sujet retiré du catalogue répond 404 et laisse l'abonnement (SUJ-08). Est-ce voulu, ou la fin de suivi doit-elle rester possible depuis cette route ? | non — répondue le 2026-12-24 : c'est un défaut à corriger ; ne plus suivre un sujet retiré supprime l'abonnement personnel et répond 204 (SUJ-04-S5, tâche 3.1), un identifiant jamais publié et non suivi reste un 404 (SUJ-04-S3) | porteur du projet |
| Q-5 | L'article d'une source éditoriale d'un sujet suivi paraît dans « Actualités » sans motif. PRF-23 l'emportant, doit-il porter le sujet qui le fait suivre ? | non — répondue le 2026-12-24 : non ; PRF-23 se limite à l'existant (motifs affichés quand une entité suivie retient l'élément, une actualité de source web n'en porte pas) ; le texte de PRF-23 est porté par un changement de `profils-veille` | porteur du projet |
