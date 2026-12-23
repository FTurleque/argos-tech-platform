# Conception : découper deux fichiers démesurés et remplacer l'attente fixe d'un parcours E2E

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — découpage à comportement constant et une attente de test ; seules les sections utiles sont remplies.

## Contexte technique

- `RechercheView.vue` tient dans un composant l'état de l'écran (critères, projets visés, résultats, source, chargement annulable, sujets trouvés, vues enregistrées, vue à supprimer), ses traitements (`afficher`, `chercherSujets`, `changerSuiviSujet`, `soumettre`, `chargerVues`, `enregistrer`, `confirmerSuppression`, `rappeler`) et quatre sections de gabarit [EXISTANT — `argos-ui/src/views/RechercheView.vue:54-345`, `:353-578`]. Les tests de composants montent l'écran par le routeur et le sélectionnent par rôles, identifiants de champs et attributs `data-section` (`argos-ui/tests/vues/recherche.spec.ts`, `argos-ui/tests/vues/recherche-sujets.spec.ts`) ; un test `node --test` lit le source du fichier (`argos-ui/tests/recherche.test.mjs:194-222`) [EXISTANT].
- `SubscriptionService` est un bean `@ApplicationScoped` du sous-paquet isolé `workspace.subscription` ; chaque méthode publique est `@Transactional` et travaille sous le rôle `argos_app` avec le compte de l'appelant (`sousLeCompte`, `:340-346`) [EXISTANT]. Ses types publics `Subscription`, `Suivi`, `LeaveOutcome` et ses constantes `BAROMETRES_PAR_COMPTE`, `SEVERITIES` sont lus par `api` et `alerting` ; ses méthodes statiques de paquet (`validate`, `verifierSujets`, `verifierEntites`, `verifierBarometres`, `cleVerrouSuivi`, type `Validated`) sont lues par `SubscriptionServiceTest` et `UniciteSuiviSujetTest` [EXISTANT].
- Le parcours de la chaîne programme l'avis « suspendu », attend que son impact soit `OUVERT`, attend 5 s puis lit les alertes `DESKTOP` de `gina` [EXISTANT — `e2e/tests/chaine-automatisee.spec.ts:151-155`]. L'impact est validé par la corrélation, puis publié à l'évaluation asynchrone des alertes (`CorrelationEngine.java:158-177`, `:203-212`) ; l'évaluation lit les membres des espaces touchés, leurs abonnements actifs et leurs alertes existantes, puis écrit les alertes immédiates de tous les destinataires dans une seule transaction, par une seule instruction (`MoteurAlertes.java:160-180`, `:384`) [EXISTANT].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-QUA-44 et AUD-TST-40. RCH-01 à RCH-04, RCH-08, les exigences des abonnements et ABO-07-S1 sont conservées à l'identique.

## Objectifs et non-objectifs

**Objectifs :**
- `RechercheView.vue`, `SubscriptionService.java` et chaque fichier extrait sous 300 lignes, une responsabilité par fichier.
- `CollecteMusiqueTest.java` et chaque classe de test extraite sous 800 lignes.
- Aucun test modifié dans ses assertions ; seuls les accès aux sources et aux méthodes déplacées changent.
- Un parcours de la chaîne sans délai fixe, qui échoue si une alerte apparaît pour l'abonnement suspendu.

**Non-objectifs :**
- Changer un comportement, un libellé, une requête ou un contrat.
- Découper d'autres fichiers longs (proposal.md, « Exclu »).
- Rendre bloquant le seuil de 300 lignes.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| IHM `argos-ui`, écran Recherche | vue qui orchestre l'écran et quatre composants de section | changer un identifiant de champ, un rôle, une annonce, un appel d'API | modifié |
| `workspace` (`workspace.subscription`) | façade `SubscriptionService` et classes de paquet par responsabilité | exposer une méthode nouvelle hors du paquet ; dépendre d'une notion d'autorisation | modifié |
| Parcours E2E de la chaîne | attendre l'alerte d'un compte témoin avant de constater l'absence | attendre un délai fixe | modifié |

## Modèle de domaine et invariants

Invariants vérifiables :
- I-1 : `RechercheView.vue`, `SubscriptionService.java` et chaque fichier extrait comptent au plus 300 lignes (`wc -l` ; `node scripts/signaler-fichiers-longs.mjs` ne cite plus `SubscriptionService.java`).
- I-2 : les signatures publiques de `SubscriptionService` et de ses types imbriqués sont identiques avant et après ; aucune classe hors de `workspace.subscription` n'est modifiée pour le découpage (tests d'`api`, d'`alerting` et `chain/SubscriptionTest` verts sans modification).
- I-3 : seules `api` et `workspace.subscription` appellent une méthode qui suspend, réactive ou supprime un abonnement, quelle que soit la classe du paquet qui la porte (`SubscriptionIsolationTest`).
- I-4 : dans le parcours de la chaîne, l'absence d'alerte de `gina` pour l'avis « suspendu » est constatée après l'écriture de l'alerte du témoin pour cet avis.
- I-5 : `CollecteMusiqueTest.java` et chaque classe de test extraite comptent moins de 800 lignes (`wc -l`) ; le nombre de tests du dossier `entites` et leurs assertions sont inchangés.

## Traitements et interactions

### DC-1 — Constat déterministe de l'absence d'alerte

Question : quel état observable garantit que l'évaluation des alertes de l'avis est terminée ? Type : UML, séquence. Cible. Concerne AUD-TST-40, ABO-07-S1.

```mermaid
sequenceDiagram
    participant E as Parcours E2E
    participant C as Corrélation (impact)
    participant M as MoteurAlertes (alerting)
    participant B as Table alerte
    E->>C: programme l'avis suspendu (sources simulées)
    C->>C: impact OUVERT validé
    E->>C: attend l'impact OUVERT (API des impacts)
    C-)M: ImpactsRecorded (asynchrone)
    M->>M: lit membres, abonnements actifs (témoin seul), alertes existantes
    M->>B: une instruction pour toutes les alertes immédiates (témoin)
    E->>B: attend l'alerte du témoin (API des alertes de marc)
    E->>B: lit les alertes de gina : aucune pour l'avis
```

Explication : l'alerte de `gina`, si elle était produite, le serait par la même instruction que celle du témoin (`MoteurAlertes.java:177-179`, `:384`) ; quand l'alerte du témoin est lisible, l'évaluation de l'avis est validée et l'absence chez `gina` est définitive pour cet avis. Une recorrélation sans changement ne republie pas l'impact (`CorrelationDeterministe.java:193-198`).

## États et transitions

Non applicable — aucun cycle de vie modifié.

## Contrats d'interface

Inchangés : REST, MCP, IPC ; contrat Java public de `SubscriptionService` (I-2).

## Persistance et intégrité

Inchangées : mêmes requêtes SQL, déplacées sans modification, même table `subscription`, mêmes verrous consultatifs (`suivi_<type>:<propriétaire>:<valeur>`, `plafond_barometre:<propriétaire>`).

## Transactions, concurrence et idempotence

La frontière transactionnelle reste sur les méthodes publiques de `SubscriptionService` (`@Transactional`) ; les classes extraites s'exécutent dans la transaction de l'appel et ne l'ouvrent pas. Les verrous consultatifs restent pris dans la même transaction que la lecture et l'écriture qu'ils protègent (INV-2, EMP-03-S5).

## Sécurité et isolation

Inchangées : le paquet `workspace.subscription` reste sans dépendance vers les autorisations (`SubscriptionIsolationTest`, règles 1 et 2) ; la règle des changements d'état est étendue au paquet (I-3, D2).

## Gestion des erreurs et reprise

Inchangée : mêmes exceptions (`SubscriptionRejectedException`, `ErreurBase`) levées aux mêmes conditions.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Le parcours de la chaîne perd l'attente fixe de 5 s ; l'attente du témoin est bornée par l'échéance du parcours (`ECHEANCE`, 90 s, `e2e/tests/chaine-automatisee.spec.ts:26`). Avec l'IA coupée sur la pile E2E (`e2e/compose.image.yaml:60`), l'évaluation du témoin n'attend aucun résumé de modèle.

## Compatibilité, migration et retour arrière

Déploiement simple, sans migration. Retour arrière : `git revert`.

## Décisions, alternatives et compromis

### D1 — Écran Recherche : une vue d'orchestration et quatre sections

- **Statut** : découpage sous 300 lignes : [DÉCISION — porteur du projet, 2026-12-15] ; répartition : [PROPOSITION].
- **Choix** : `RechercheView.vue` garde la route (vue rappelée par `/recherche/vues/:id`), l'état partagé, le chargement annulable des résultats et des sujets et le rappel d'une vue ; quatre composants d'un dossier `views/recherche/`, sur le modèle de `views/espace/` : critères (formulaire `role="search"`, projets visés, profils), sujets à suivre (vignettes et bouton de suivi), éléments de veille (liste, liens filtrés par `urlSure`, pagination, titre focalisable), vues enregistrées (liste, enregistrement, confirmation de suppression `role="alertdialog"`). Les sections reçoivent l'état par propriétés et rendent les actions par événements ; les identifiants de champs, rôles, annonces `aria-live`, attributs `data-section` et le retour du focus sur le titre des résultats sont repris à l'identique. `argos-ui/tests/recherche.test.mjs` lit l'ensemble des sources de l'écran (vue et dossier `views/recherche/`) au lieu du seul fichier de la vue, avec les mêmes expressions.
- **Justification** : la répartition suit les quatre sections du gabarit et les traitements qui leur sont propres ; l'état qui relie critères, résultats et vues rappelées reste en un lieu.
- **Alternatives écartées** : un magasin d'état partagé — aucun n'existe dans l'IHM, coût hors de proportion ; extraire seulement des fonctions TypeScript — le gabarit seul dépasse 220 lignes.
- **Compromis** : un écran en cinq fichiers ; les tests de composants, qui passent par le routeur, ne changent pas.
- **ADR** : non : décision locale.

### D2 — `SubscriptionService` : façade et classes de paquet

- **Statut** : découpage sous 300 lignes : [DÉCISION — porteur du projet, 2026-12-15] ; répartition : [PROPOSITION].
- **Choix** : `SubscriptionService` garde ses types publics, ses constantes et ses méthodes publiques `@Transactional`, dont `create`, qui orchestre la validation et les suivis uniques ; chaque méthode délègue à une classe du paquet `workspace.subscription` dont les méthodes ne sont pas publiques (noms indicatifs) : validation des demandes et contrôle des filtres (`validate`, `Validated`, `verifierSujets`, `verifierEntites`, `verifierBarometres`, `filtreSeul`, sans état) ; suivis uniques sous verrou (sujet, entité, baromètre, plafond des baromètres, `cleVerrouSuivi`) ; stockage et lectures (enregistrement, `find`, `activeFor`, `activesDesComptes`, `listFor`, lecture des lignes et des sujets retirés, travail sous le compte) ; état et retrait (`suspend`, `reactivate`, `delete`, `changerProfil`, `leave`). Les tests de paquet appellent les méthodes déplacées dans leur nouvelle classe, sans modification d'assertion. La règle `seuleLApiChangeLEtatOuSupprimeUnAbonnement` vise les méthodes `suspend`, `reactivate` et `delete` de toute classe du paquet, et non plus du seul `SubscriptionService` (I-3).
- **Justification** : aucun des quatorze appelants ne change ; la frontière transactionnelle et le rôle de base restent en un lieu ; les classes extraites, non publiques, n'élargissent pas ce que voient les autres modules ; la règle d'architecture garde son effet quel que soit le porteur des méthodes.
- **Alternatives écartées** : services publics séparés appelés directement par `api` et `alerting` — quatorze classes modifiées, contrat du module élargi et règle d'isolation à réécrire ; extraire seulement la validation (`:527-625`) — le fichier resterait au-dessus de 500 lignes.
- **Compromis** : une couche de délégation d'une ligne par méthode publique ; elle porte la documentation des méthodes et le `@Transactional`.
- **ADR** : non : décision locale de rangement.

### D3 — Témoin du même espace pour constater l'absence d'alerte

- **Statut** : remplacement de l'attente par un état observable avec un contrôle qui échouerait : [DÉCISION — porteur du projet, 2026-12-15] ; témoin : [PROPOSITION].
- **Choix** : `preparerChaine` crée, s'il n'existe pas, un abonnement `PERSONAL` immédiat sur le canal `DESKTOP` de `marc` (administrateur de l'espace de la chaîne), avec les mêmes critères de paquets que celui de `gina`. Dans l'étape de l'abonnement suspendu, après l'impact `OUVERT`, le parcours attend (`expect.poll`, `ECHEANCE`) l'alerte `DESKTOP` de `marc` pour l'avis « suspendu », puis vérifie qu'aucune alerte de `gina` ne cite cet avis ; le commentaire décrit cette garantie (DC-1). Un essai de mutation local, non versionné, réactive l'abonnement de `gina` par l'API juste avant la programmation de l'avis et constate l'échec de l'assertion d'absence.
- **Justification** : l'alerte du témoin n'est écrite qu'à la fin de l'évaluation qui aurait écrit celle de `gina`, dans la même instruction : son apparition borne l'attente sans délai et sans hypothèse sur l'ordre des tâches asynchrones. Le parcours reste en boîte noire (API publique), sans accès à la base ni code de production ajouté.
- **Alternatives écartées** : lire en base une trace de l'évaluation — aucune n'existe, il faudrait en ajouter une en production pour un test ; lire la métrique de la publication asynchrone — l'interface `/q/metrics` n'est pas publique et la métrique compte toutes les publications ; allonger l'attente fixe — lente et toujours non probante ; un second abonnement actif de `gina` sur un autre canal — l'alerte du canal courriel exige un envoi.
- **Compromis** : `marc` reçoit des alertes de la chaîne ; aucun autre parcours ne lit les alertes ni les abonnements de `marc`, et l'espace de la chaîne n'est lu que par ce parcours (`e2e/support/donnees.ts:536-541`).
- **ADR** : non.

### D4 — `CollecteMusiqueTest` : classes de test par groupe de scénarios

- **Statut** : découpage sous 800 lignes : [DÉCISION — porteur du projet, 2026-12-18] ; répartition : [PROPOSITION].
- **Choix** : les réponses factices (`:126-228`) et les lectures de base (`:228-284`) passent dans une classe d'appui du dossier de test ; les scénarios se répartissent en classes par exigence (ENT-13 et ENT-14 : groupes et éditions ; ENT-15 et ENT-16 : rejeu, correction de date, autres cas), chacune avec sa déclaration `@QuarkusTest` et `@QuarkusTestResource(StubServer.class)`.
- **Justification** : la répartition suit les exigences que les tests nomment ; le serveur factice et les réponses restent écrits une fois.
- **Alternatives écartées** : relever le seuil — le seuil est celui du porteur ; supprimer des scénarios — aucun test ne s'affaiblit.
- **Compromis** : plusieurs classes de test dans un même dossier ; chacune porte sa déclaration Quarkus.
- **ADR** : non : décision locale de rangement.

## Risques

- Collision avec `charger-vues-ihm-a-la-demande` sur `argos-ui/src/router.ts` et les tests qui lisent le routeur → ce changement ne touche pas le routeur ; l'entrée `RechercheView` garde son nom.
- Collision avec une branche qui modifie `SubscriptionService` (le changement actif `barometres-emploi` y a livré le filtre `BAROMETRE`, sa tâche 2.2) → rebaser avant le découpage ; tout ajout rejoint la classe de sa responsabilité.
- Perte d'un comportement de l'écran (focus, annonce, annulation d'un chargement dépassé) → `argos-ui/tests/vues/recherche.spec.ts` et `argos-ui/tests/vues/recherche-sujets.spec.ts` couvrent l'annulation, la vue quittée, la pagination et la suppression ; ils passent sans modification ; parcours E2E `e2e/tests/recherche.spec.ts` et `e2e/desktop/recherche.spec.ts`.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (seuil des fichiers Vue, règle d'architecture nominative, commentaire du parcours).

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| I-1 longueur des fichiers | script | `wc -l` des fichiers découpés ; `node scripts/signaler-fichiers-longs.mjs` | à exécuter (tâches 1.3, 2.4) |
| RCH-01 à RCH-04, RCH-08 inchangés | unitaire, composants, E2E | `argos-ui/tests/recherche.test.mjs`, `argos-ui/tests/vues/recherche.spec.ts`, `argos-ui/tests/vues/recherche-sujets.spec.ts`, `e2e/tests/recherche.spec.ts`, `e2e/desktop/recherche.spec.ts` | à exécuter (tâche 1.2) |
| I-2 contrat de `SubscriptionService` | intégration | `chain/SubscriptionTest`, `SubscriptionServiceTest`, `UniciteSuiviSujetTest`, tests d'`api` et d'`alerting` | à exécuter (tâche 2.3) |
| I-3 règle des changements d'état | architecture | `SubscriptionIsolationTest`, prouvée contre une classe d'exemple qui appelle une méthode d'état d'une classe extraite | à écrire (tâche 2.1) |
| I-5 longueur de `CollecteMusiqueTest` | script, intégration | `wc -l` des classes de test ; `mvn clean verify` ; nombre de tests inchangé | à exécuter (tâche 4.1) |
| I-4, ABO-07-S1 | E2E | `e2e/tests/chaine-automatisee.spec.ts` sans attente fixe ; essai de mutation | à écrire (tâches 3.1, 3.2) |

## Documentation durable impactée

- `/docs/architecture/arc42/05-vue-blocs.md` : lignes `workspace` de §5.3 (`:139`, `:284`, `:302`, `:318`) : `SubscriptionService` reste le point d'entrée ; citer la classe qui porte les suivis uniques sous verrou si la ligne la décrit.
- `/docs/specifications/recherche-veille.md:33` : fichiers de l'écran (vue et dossier de ses sections).
- `e2e/README.md` : données de la chaîne (abonnement du témoin `marc`) et ligne du tableau « Parcours » de `tests/chaine-automatisee.spec.ts`.
- Aucun diagramme d'arc42 ne montre ces classes ; `/docs/specifications/entites-suivies.md` cite `SubscriptionService` comme participant d'une séquence, toujours exact. DC-1 reste dans ce document (inventaire `/docs/architecture/diagrams/README.md` inchangé).

## Questions ouvertes

Aucune. Q-1 (proposal.md, « Questions ») a sa réponse : le signalement des fichiers longs n'est pas étendu aux fichiers `.vue` et `.ts` dans ce changement [DÉCISION — porteur du projet, 2026-12-15].
