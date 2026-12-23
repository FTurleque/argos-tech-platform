# Proposition : découper deux fichiers démesurés et remplacer l'attente fixe d'un parcours E2E

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Deux fichiers portent plusieurs responsabilités au-delà du seuil de lecture de 300 lignes, un fichier de test dépasse le seuil de 800 lignes, et un parcours E2E constate l'absence d'une alerte après un délai fixe [EXISTANT — `/docs/project/audits/2026-12-14/findings.md`, constats AUD-QUA-44 et AUD-TST-40, sprint 2].

- `argos-ui/src/views/RechercheView.vue` compte 605 lignes (`wc -l`) : formulaire de critères, « Sujets à suivre », « Éléments de veille » paginés et « Mes vues » enregistrées dans un même composant (AUD-QUA-44).
- `argos-server/src/main/java/io/argos/workspace/subscription/SubscriptionService.java` compte 667 lignes : validation des demandes, contrôle des filtres, suivis uniques sous verrou, lectures, changements d'état et retrait dans une même classe ; `node scripts/signaler-fichiers-longs.mjs` le signale avec 24 autres fichiers Java (AUD-QUA-44).
- `CollecteMusiqueTest.java` (dossier `argos-server/src/test/java/io/argos/entites/`) compte 931 lignes (`wc -l`) pour un seuil de 800 lignes : les scénarios ENT-13 à ENT-16 de la collecte musicale (groupes de parutions, éditions, rééditions, rejeu sans doublon, correction de date) et leurs réponses factices tiennent dans une même classe [EXISTANT — `CollecteMusiqueTest.java` au HEAD `47c04b3d`, `:126-284` réponses factices et lectures, `:284-434` scénarios].
- `e2e/tests/chaine-automatisee.spec.ts:153-155` attend 5 secondes (`page.waitForTimeout(5_000)`) puis vérifie l'absence d'alerte pour l'abonnement suspendu : le parcours perd 5 secondes, et une alerte produite après ce délai passerait inaperçue ; c'est la seule attente fixe de `e2e/tests` (AUD-TST-40).

Le sprint 2 de l'audit place ces constats sans prérequis ; son critère de sortie exige qu'aucun test n'attende un délai fixe pour constater une absence [EXISTANT — `/docs/project/audits/2026-12-14/sprints.md`, « Sprint 2 »].

## What Changes — Changements

- Découper `RechercheView.vue` par responsabilité, chaque fichier sous 300 lignes : une vue qui orchestre l'écran et quatre composants de section (critères, sujets à suivre, éléments de veille, vues enregistrées) dans un dossier `views/recherche/` (design.md D1) [DÉCISION — porteur du projet, 2026-12-15 : découper sous le seuil de 300 lignes d'arc42 §8.16 ; PROPOSITION pour la répartition].
- Découper `SubscriptionService.java` par responsabilité, chaque fichier sous 300 lignes : la classe garde son nom, ses types publics et ses méthodes publiques, qui délèguent à des classes du paquet `workspace.subscription` (validation, suivis uniques, lectures, état) ; aucun appelant ne change (design.md D2) [DÉCISION — porteur du projet, 2026-12-15 ; PROPOSITION pour la répartition].
- `scripts/signaler-fichiers-longs.mjs` continue de signaler les fichiers Java de plus de 300 lignes sans faire échouer le build [DÉCISION — porteur du projet, 2026-12-15].
- `argos-server/src/main/java/io/argos/ingestion/legi/LecteurJorf.java` n'est pas touché [DÉCISION — porteur du projet, 2026-12-15].
- Découper `CollecteMusiqueTest.java` par groupe de scénarios, chaque fichier sous 800 lignes, les réponses factices et les lectures communes partagées par une classe d'appui du même dossier de test : mêmes tests, mêmes assertions, aucune ligne de production touchée (design.md D4) [DÉCISION — porteur du projet, 2026-12-18, relayée par la session de coordination ; PROPOSITION pour la répartition].
- Remplacer l'attente fixe par l'attente d'un état observable déterministe : un compte témoin du même espace, abonné aux mêmes paquets et actif, reçoit l'alerte de l'avis ; son alerte et celle qu'aurait reçue le compte suspendu sont écrites par la même instruction de la même transaction : dès que l'alerte du témoin existe, l'absence d'alerte du compte suspendu est définitive, et le parcours échoue si elle apparaît (design.md D3) [DÉCISION — porteur du projet, 2026-12-15 : remplacer l'attente par un état observable en gardant un contrôle qui échouerait ; PROPOSITION pour le témoin].
- Aucun comportement spécifié ne change ; **BREAKING** : aucun. Aucune migration Flyway, aucun contrat REST, MCP ni IPC modifié.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — refactoring à comportement constant et test E2E rendu déterministe (`skip_specs: true` dans `.openspec.yaml`). Les exigences touchées restent celles des specs principales : RCH-01 à RCH-04 et RCH-08 (recherche), ABO-01 à ABO-11 et ABO-13 à ABO-15 (abonnements ; ABO-12 est porté par le changement actif `barometres-emploi`), ABO-07-S1 (abonnement suspendu sans alerte).

## Périmètre

### Inclus

- `argos-ui/src/views/RechercheView.vue` et ses composants de section ; `argos-ui/tests/recherche.test.mjs` (lecture des sources de l'écran).
- `argos-server/src/main/java/io/argos/workspace/subscription/SubscriptionService.java` et les classes extraites du même paquet ; `argos-server/src/test/java/io/argos/workspace/subscription/SubscriptionServiceTest.java`, `UniciteSuiviSujetTest` (références aux méthodes déplacées) ; `argos-server/src/test/java/io/argos/architecture/SubscriptionIsolationTest.java` (règle des changements d'état).
- `CollecteMusiqueTest.java` (`argos-server/src/test/java/io/argos/entites/`) et les classes de test extraites du même dossier.
- `e2e/tests/chaine-automatisee.spec.ts`, `e2e/support/donnees.ts` (abonnement du témoin, lecture de ses alertes), `e2e/README.md`.
- `/docs/architecture/arc42/05-vue-blocs.md` (§5.3, lignes `workspace` qui citent `SubscriptionService`) et `/docs/specifications/recherche-veille.md` (fichier de l'écran cité).

### Exclu

- Les autres fichiers longs du constat : `argos-ui/src/mises-en-page/fantaisie/MiseEnPageFantaisie.vue` (478 lignes), `argos-ui/src/mises-en-page/gazette/MiseEnPageGazette.vue` (460), `argos-ui/src/views/RechercheEntites.vue` (399), `argos-ui/src/views/SuiviMarche.vue` (394), `argos-server/src/main/java/io/argos/mcp/OutilsSecurite.java` : la décision du porteur limite le découpage à `RechercheView` et `SubscriptionService` [DÉCISION — porteur du projet, 2026-12-15].
- `LecteurJorf` et ses méthodes d'analyse XML [DÉCISION — porteur du projet, 2026-12-15].
- Le caractère bloquant du seuil de 300 lignes : il reste un signalement [DÉCISION — porteur du projet, 2026-12-15] ; le signalement n'est pas étendu aux fichiers `.vue` et `.ts` [DÉCISION — porteur du projet, 2026-12-15, Q-1].
- Le chargement à la demande de `RechercheView` : changement `charger-vues-ihm-a-la-demande` (AUD-PER-46).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Développeur, agent de codage | découpe les deux fichiers, adapte les tests qui lisent leurs sources ou leurs méthodes, rend le parcours déterministe | [PROPOSITION] |
| Relecteur | relit des fichiers d'une seule responsabilité | [PROPOSITION] |
| Porteur du projet | fixe le périmètre du découpage, le seuil, le remplacement de l'attente et le maintien du signalement aux seuls fichiers Java (Q-1) | [DÉCISION — porteur du projet, 2026-12-15] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Fichier Java de plus de 300 lignes signalé sans bloquer ; méthodes bornées par PMD | [DÉCISION] | `/docs/architecture/arc42/08-concepts-transverses.md#816-conventions-de-code` (porteur du projet, 2026-11-27, AUD-QUA-18) ; `scripts/signaler-fichiers-longs.mjs:2-4` |
| Le script ne mesure que les fichiers `.java` | [EXISTANT] | `scripts/signaler-fichiers-longs.mjs:16`, `:27-32` |
| `RechercheView.vue` : 605 lignes ; script `:1-351`, gabarit `:353-578`, style `:580-605` | [EXISTANT] | sections `:360` (formulaire de recherche), `:463-491` (« Sujets à suivre »), `:493-537` (« Éléments de veille »), `:539-577` (« Mes vues ») |
| Tests qui lisent le source de `RechercheView.vue` | [EXISTANT] | `argos-ui/tests/recherche.test.mjs:194-205`, `:215-222` (expressions sur `urlSure`, libellés, annulation, `role="alertdialog"`) |
| `SubscriptionService.java` : 667 lignes | [EXISTANT] | création et suivis `:101-260`, contrôle des filtres `:262-306`, enregistrement `:308-346`, lectures `:348-436`, état et retrait `:437-525`, validation `:527-625`, lecture des lignes `:626-667` |
| Quatorze classes de production appellent `SubscriptionService` | [EXISTANT] | `alerting/MoteurAlertes.java`, `alerting/RegleAlerte.java`, douze classes d'`api` (dont `api/SubscriptionResource.java`, `api/veille/PerimetreVeille.java`) |
| Seule l'API suspend, réactive ou supprime un abonnement ; règle écrite sur le nom de `SubscriptionService` | [EXISTANT] | `argos-server/src/test/java/io/argos/architecture/SubscriptionIsolationTest.java:59-70` (ABO-07, ABO-08) |
| Abonnements sans accès aux autorisations | [EXIGENCE] | ABO-05, INV-D7 ; `SubscriptionIsolationTest.java:31-50` |
| `CollecteMusiqueTest.java` : 931 lignes | [EXISTANT] | `wc -l argos-server/src/test/java/io/argos/entites/CollecteMusiqueTest.java` au HEAD `47c04b3d` (2026-12-18) |
| Attente fixe de 5 s avant l'absence d'alerte | [EXISTANT] | `e2e/tests/chaine-automatisee.spec.ts:151-155` |
| Évaluation des alertes asynchrone, après la validation des impacts | [EXISTANT] | `argos-server/src/main/java/io/argos/impact/CorrelationEngine.java:158-177`, `:203-212` ; `argos-server/src/main/java/io/argos/alerting/MoteurAlertes.java:142-157` (`@ObservesAsync`) |
| Alertes immédiates de tous les destinataires écrites ensemble | [EXISTANT] | `MoteurAlertes.java:160-180` (une transaction en fin d'évaluation, `:177-179`), `:384` (`creerImmediates` : une seule instruction `INSERT … FROM unnest(…)`) |
| Une recorrélation sans changement ne republie pas l'impact | [EXISTANT] | `argos-server/src/main/java/io/argos/impact/CorrelationDeterministe.java:193-198` |
| Espace de la chaîne : `marc` administrateur, `gina` contributrice, seule abonnée | [EXISTANT] | `e2e/support/donnees.ts:536-602` |
| IA coupée sur la pile E2E de l'image | [EXISTANT] | `e2e/compose.image.yaml:60` (`ARGOS_IA_ACTIVE: "false"`) |
| Attente d'une condition visible, pas de délai fixe, dans un parcours nouveau | [DÉCISION] | convention des parcours E2E (`.claude/rules/scripts-e2e.md`, « Parcours E2E ») ; même principe pour les tests du serveur, arc42 §8.11 (« indépendance du temps réel ») |

## Écarts constatés

- **Preuves revérifiées au HEAD `c37b73dc`** : `RechercheView.vue` compte 605 lignes et `SubscriptionService.java` 667 (`wc -l` ; l'audit cite 606 et 668, en comptant une dernière ligne sans fin de ligne) ; l'attente fixe est en `:154`, seule de `e2e/tests`.
- **Seuil des fichiers Vue** : arc42 §8.16 fixe le seuil de 300 lignes pour les fichiers Java ; la décision du porteur l'applique à `RechercheView.vue`, que `scripts/signaler-fichiers-longs.mjs` ne mesure pas ; ce changement ne l'étend pas aux fichiers `.vue` et `.ts` [DÉCISION — porteur du projet, 2026-12-15, Q-1].
- **Seuil de 800 lignes des fichiers de test** : le seuil vient du porteur du projet par la session de coordination (2026-12-18) ; aucun fichier versionné ne l'écrit et `scripts/signaler-fichiers-longs.mjs` ne mesure que les fichiers Java de production, à 300 lignes.
- **Règle d'architecture nominative** : la règle « seule l'API change l'état » vise les méthodes `suspend`, `reactivate` et `delete` de la seule classe `SubscriptionService` ; un déplacement de ces méthodes la rendrait vide sans la faire échouer (design.md D2).
- **Commentaire du parcours** : `e2e/tests/chaine-automatisee.spec.ts:153` dit les alertes « produites à l'enregistrement des impacts » ; elles sont évaluées de façon asynchrone après la validation des impacts (`CorrelationEngine.java:203-212`).

## Impact

- **Composants** (arc42 §5) : IHM `argos-ui` (écran Recherche) ; module `workspace` (`workspace.subscription`) ; parcours E2E.
- **Contrats d'interface** : aucun ; les méthodes publiques de `SubscriptionService` et ses types (`Subscription`, `Suivi`, `LeaveOutcome`) restent ceux qu'emploient `api` et `alerting`.
- **Données et persistance** : aucune ; mêmes requêtes, même table `subscription`, mêmes verrous consultatifs.
- **Sécurité, confidentialité, droits** : inchangés ; le paquet reste isolé des autorisations (`SubscriptionIsolationTest`), la règle des changements d'état reste vérifiée.
- **Exploitation et observabilité** : aucune.
- **Documentation durable à mettre à jour** : arc42 §5.3 (lignes `workspace`), fiche `recherche-veille` (fichiers de l'écran), `e2e/README.md` (données de la chaîne : abonnement du témoin).
- **ADR** : aucun nouvel ADR (refactoring local, test).
- **Dépendances entre changements** : `charger-vues-ihm-a-la-demande` rend `RechercheView` différée ; ordre libre, l'entrée du routeur garde son nom.

## Conception requise

allégée — découpage à comportement constant et une attente de test ; pas de modèle de données ni de contrat externe.

## Questions

| ID | Question | Réponse |
|---|---|---|
| Q-1 | `scripts/signaler-fichiers-longs.mjs` ne mesure que les fichiers Java ; doit-il aussi signaler, sans bloquer, les fichiers `.vue` et `.ts` d'`argos-ui` de plus de 300 lignes (au moins dix vues et mises en page aujourd'hui) ? | [DÉCISION — porteur du projet, 2026-12-15] non : le signalement n'est pas étendu aux fichiers `.vue` et `.ts` dans ce changement |
