# Proposition : aligner les motifs et les refus du catalogue de sujets

Type de changement : documentaire (spec de référence, fiche durable, noms de tests). Partie touchée, selon la carte des parties : « Catalogue et profils » (capacité `catalogue-sujets`). Aucun code de production n'est modifié.

## Why — Pourquoi

La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md#catalogue-sujets) relève pour `catalogue-sujets` une contradiction entre deux exigences (SUJ-10 et PRF-23, motifs dans « Actualités »), un écart entre un scénario et le code (SUJ-01-S2), et des refus et des bornes que le serveur applique sans qu'une exigence ni un scénario les porte (409 `SUJET_INCLUS`, 404 de la fin de suivi, texte cherché borné, seuil de 5 comptes). [DÉCISION — porteur du projet, 2026-12-24] : un changement OpenSpec par capacité, contradictions et écarts avec le code d'abord ; pour les motifs, PRF-23 l'emporte.

Ce changement n'invente aucun comportement : chaque exigence ou scénario écrit décrit ce que le serveur fait déjà (preuves dans [design.md](design.md#contexte-technique)) ou ce que le porteur a décidé.

## What Changes — Changements

- **SUJ-10** : la mention « "Actualités" ne porte aucun motif » quitte la ligne Source ; les motifs d'« Actualités » relèvent de PRF-23 ([DÉCISION] du 2026-12-24). Le comportement exigé par SUJ-10 ne change pas.
- **SUJ-01** : le scénario S2 compte la source éditoriale parmi les critères d'une fiche, et S6 décrit la fiche dont c'est le seul critère (Q-3 du porteur, 2026-12-10, SUJ-12).
- **SUJ-02** : S1 nomme les trois états de suivi ; S6 porte le refus 401 de l'appelant non authentifié.
- **SUJ-03** : un suivi suspendu est réactivé sans second abonnement (S4).
- **SUJ-04** : la fin de suivi d'un sujet absent du catalogue est refusée en 404 (S3) et ne touche pas au suivi d'un autre compte (S4).
- **SUJ-05** : la demande de suivre un sujet inclus est refusée en 409 `SUJET_INCLUS` (S2) ; scénarios du renoncement à un abonnement facultatif (S3) et de l'appelant d'un autre espace (S4).
- **SUJ-06** : scénarios au seuil exact de 5 comptes (S3), entre deux recalculs (S4), avant le premier recalcul (S5) et après un recalcul en échec (S6).
- **SUJ-14** : scénarios du texte d'un caractère (S2) et du texte blanc (S3), que l'exigence énonce déjà.
- **SUJ-15** (nouvelle) : refus 400 d'un texte cherché de plus de 100 caractères et d'une valeur de `suivis` inconnue, avec les scénarios à 100 et à 101 caractères.

Aucune rupture de contrat : les réponses décrites sont celles du serveur livré.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité nouvelle.

### Modified Capabilities — Capacités modifiées

- `catalogue-sujets` : SUJ-01, SUJ-02, SUJ-03, SUJ-04, SUJ-05, SUJ-06, SUJ-10 et SUJ-14 modifiées ; SUJ-15 ajoutée.

## Périmètre

### Inclus

- Le delta de spec de `catalogue-sujets` : 8 exigences modifiées, 1 ajoutée, 18 scénarios ajoutés, 2 scénarios réécrits sous leur titre (SUJ-01-S2, SUJ-02-S1).
- Les tâches qui rattachent chaque scénario nouveau à un test, existant à renommer ou à écrire.
- La mise à jour de la fiche [`catalogue-sujets`](/docs/specifications/catalogue-sujets.md) : retrait de la mention « "Actualités" ne porte aucun motif », écarts et questions de ce changement.

### Exclu

- **Tout code de production** : le changement décrit l'existant.
- **Canal et fréquence par défaut d'un suivi (SUJ-03, constat c)** : aucune source ne fixe ces valeurs ; Q-1 ci-dessous, pas une valeur écrite.
- **Limite de débit et refus 429 (SUJ-02, constat g)** : le refus existe, sa valeur n'a pas de source ; aucune exigence tant que Q-2 est ouverte.
- **Scission de SUJ-12 (constat c, non atomique)** : huit scénarios à répartir entre collecte, restitution, isolement et validation du catalogue des sources ; la scission n'est pas simple et demande son propre changement.
- **SUJ-13, « une fois livrés » (constat c)** : retirer ce récit suppose de constater ce que « Gérer l'actualité » présente pour la musique et les baromètres de l'emploi, alors que le changement `barometres-emploi` est encore actif ; à traiter à son archivage.
- **Bornes de la fenêtre de 30 jours de SUJ-06** : la date retenue pour compter un élément est une question ouverte de la fiche (Q-17) ; aucun scénario aux bornes tant qu'elle l'est.
- **Motif d'un article de source éditoriale dans « Actualités »** : écart avec PRF-23 consigné ci-dessous (Q-5) ; il relève de la capacité `profils-veille` et du code.
- **Constats de la revue sur PRF-23 et PRF-16-S3** : capacité `profils-veille`, autre changement.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur connecté | reçoit les refus décrits (401, 404, 409, 400) et les indicateurs des vignettes | [EXISTANT] — `argos-server/src/main/java/io/argos/api/SujetsResource.java` |
| Administrateur d'espace | son abonnement d'équipe rend un sujet « inclus » pour les membres, et pour eux seuls | [EXISTANT] — `SujetsResourceTest#unAbonnementDEquipeNInclutPasLesNonMembres` |
| Exploitant | publie les fiches, dont celles qui n'ont qu'une source éditoriale pour critère | [EXISTANT] — `argos-server/src/main/java/io/argos/catalog/sujet/ValidateurSujets.java` |
| Porteur du projet | a tranché les motifs d'« Actualités » ; répond aux questions Q-1 à Q-5 | [DÉCISION] du 2026-12-24 |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Un changement par capacité, contradictions et écarts avec le code d'abord | [DÉCISION] | porteur du projet, 2026-12-24, [revue](/docs/specifications/revue-2026-12-24.md#décisions-du-porteur) |
| Motifs dans « Actualités » : PRF-23 l'emporte, la mention contraire quitte la Source de SUJ-10 et la fiche | [DÉCISION] | porteur du projet, 2026-12-24, même section |
| « Actualités » restitue des motifs et l'IHM les affiche (« Suivi pour : ») | [EXISTANT] | `argos-server/src/main/java/io/argos/api/veille/ActualitesResource.java:79` et `:112` ; `argos-ui/src/api/actualites.ts:131` ; `argos-ui/src/contenu/ElementActualite.vue:58` |
| Une fiche désigne une source éditoriale par un critère | [DÉCISION] | Q-3 (porteur, 2026-12-10) ; ADR-0050 (Accepté, archivé) ; [conception archivée](/openspec/changes/archive/2026-12-11-suivre-des-sujets/design.md) |
| Refus 409 `SUJET_INCLUS`, réactivation d'un suivi suspendu, 404 de la fin de suivi | [EXISTANT] | `SujetsResourceTest#suj05S1SujetInclusParLEquipe`, `#unSuiviSuspenduEstReactive`, `#suj04S2SujetNonSuivi` |
| Texte cherché borné à 100 caractères, `suivis` limité à `true` et `false` | [EXISTANT] | `SujetsResourceTest#parametresInvalides` ; fiche, « Entrées, sorties et validations » |
| Seuil de 5 comptes, appliqué en base | [EXIGENCE] | SUJ-06 (D-3 du porteur, 2026-11-29) ; `argos-server/src/main/resources/db/migration/V42__statistiques_des_sujets.sql` |
| Canal `in_app` et fréquence `daily` d'un suivi | [QUESTION] | Q-1 ; le code les nomme provisoires, `argos-server/src/main/java/io/argos/api/SuivisPersonnels.java:27` |
| Limite de 60 requêtes par minute et par compte | [QUESTION] | Q-2 ; `argos-server/src/main/resources/application.properties:339` |

## Écarts constatés

Comparés : la spec de référence, la fiche, le code de `io.argos.api` et `io.argos.catalog.sujet`, et leurs tests. Aucun test n'a été exécuté pour ce changement.

- **SUJ-10 contre PRF-23** : la Source de SUJ-10 dit qu'« Actualités » ne porte aucun motif ; PRF-23 les exige et le code les restitue. Traité par ce changement.
- **SUJ-01-S2 contre le code** : le scénario énumère quatre critères ; le validateur en compte cinq, source éditoriale comprise. Traité par ce changement.
- **Article d'une source éditoriale sans motif** : une actualité de source web, donc aussi l'article d'une source éditoriale d'un sujet suivi (SUJ-12), est restituée sans motif (`ActualitesResource.java:122`, méthode `depuis`), alors que PRF-23 exige les motifs de chaque élément. Non traité : Q-5.
- **Fin de suivi d'un sujet retiré** : un sujet retiré du catalogue n'est plus trouvé, et la demande de ne plus le suivre répond 404 ; l'abonnement, conservé (SUJ-08), ne se supprime alors que depuis la page des abonnements. Non traité : Q-4.
- **SUJ-06-S2 contre son test** : le scénario porte sur 4 comptes, le test sur 2 ; la valeur juste sous le seuil n'est pas prouvée. Une tâche complète le test.
- **Tests sans identifiant de scénario** : plusieurs comportements décrits ici sont prouvés par des tests dont le nom ne porte aucun scénario, ou par un test qui en couvre plusieurs. Les tâches les renomment ou les scindent.

## Impact

- **Composants** (noms de arc42 §5) : `catalog` et `API & Security`, décrits et non modifiés.
- **Contrats d'interface** (OpenAPI, MCP, webhooks, événements) : aucun changement ; les codes décrits figurent déjà dans le contrat de `/api/v1/sujets`.
- **Données et persistance** : aucun changement.
- **Sécurité, confidentialité, droits** : aucun changement ; le scénario SUJ-05-S4 écrit l'isolement entre espaces déjà prouvé par un test.
- **Exploitation et observabilité** : aucun changement.
- **Documentation durable à mettre à jour** : fiche `/docs/specifications/catalogue-sujets.md` (en-tête, « Règles métier », « Interprétations introduites par un changement », « Écarts constatés », « Questions ouvertes », « Traçabilité ») ; registre `/docs/specifications/README.md` (ligne de la capacité et inventaire OpenSpec).
- **ADR** : aucun ADR à écrire ni à remplacer ; ARCH-0059 (Accepté) et ARCH-0060 (Accepté) s'appliquent sans changement.
- **Effets coûteux à inverser** : aucun (ni migration, ni contrat, ni appel sortant, ni modèle de droits, ni dépendance).
- **Surfaces** : API REST et IHM, donc le client desktop qui embarque l'IHM. Le serveur MCP n'expose pas le catalogue des sujets.

## Conception requise

Non applicable — le changement ne modifie aucun comportement exécutable : il écrit dans la spec ce que le serveur fait déjà et renomme des tests. Les vues en vigueur du comportement sont dans la fiche (DF-SUJ-1, DF-SUJ-3, DF-SUJ-4). [design.md](design.md) porte les preuves `chemin:ligne`.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Canal et fréquence par défaut de l'abonnement créé par un suivi (SUJ-03) : le code emploie `in_app` et `daily` et les dit provisoires. Quelles valeurs l'exigence doit-elle porter ? Reprend Q-8 de la fiche. | non : SUJ-03 garde « par défaut » sans valeur | porteur du projet |
| Q-2 | Limite de débit de `/api/v1/sujets` : le code refuse en 429 au-delà de 60 requêtes par minute et par compte. Cette valeur est-elle validée comme exigence, à l'image des limites validées le 2026-12-24 ? Reprend Q-14 de la fiche. | non : aucune exigence 429 n'est écrite | porteur du projet |
| Q-3 | Borne de 100 caractères du texte cherché (SUJ-15) : présente dans le code et la fiche, absente de la liste des limites validées le 2026-12-24. Est-elle confirmée ? | non : SUJ-15 décrit l'existant | porteur du projet |
| Q-4 | Ne plus suivre un sujet retiré du catalogue répond 404 et laisse l'abonnement (SUJ-08). Est-ce voulu, ou la fin de suivi doit-elle rester possible depuis cette route ? | non : SUJ-04-S3 ne porte que sur un sujet inconnu | porteur du projet |
| Q-5 | L'article d'une source éditoriale d'un sujet suivi paraît dans « Actualités » sans motif. PRF-23 l'emportant, doit-il porter le sujet qui le fait suivre ? | non : relève de `profils-veille` et du code | porteur du projet |
