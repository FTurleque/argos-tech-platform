# Tâches : aligner les motifs et les refus du catalogue de sujets

Parties touchées : « Catalogue et profils » et sa surface `api`. Seule la tâche 3.1 modifie le code de production : ailleurs, un test qui échoue révèle un écart, qui se consigne dans la fiche et se signale au porteur, sans adapter l'exigence ni le test. Les tests du serveur sont dans `argos-server/src/test/java/io/argos/`, de même nature que ceux qu'ils complètent (application démarrée et base réelle pour `api/SujetsResourceTest.java`, unitaire pour `catalog/sujet/ValidateurSujetsTest.java`). Scinder ou renommer un test ne retire aucune assertion.

## 1. Tests nommés par scénario

- [ ] 1.1 Écrire dans `argos-server/src/test/java/io/argos/catalog/sujet/ValidateurSujetsTest.java` le test `suj01S6UneSourceEditorialeSuffitCommeCritere` : une fiche dont l'unique critère est une source éditoriale n'a aucune erreur, et la même fiche sans ce critère en a une sur `criteres` — couvre SUJ-01-S6 (et la réécriture de SUJ-01-S2) — vérification : `ValidateurSujetsTest` passe
- [ ] 1.2 Dans `argos-server/src/test/java/io/argos/api/SujetsResourceTest.java`, extraire de `suj03S3SujetInconnuEtSansJeton` le test `suj02S6AppelantNonAuthentifie` (401 du catalogue sans jeton, à côté d'un 200 avec jeton) ; les 401 du suivi et de la fin de suivi restent dans le test d'origine — couvre SUJ-02-S6 — vérification : `SujetsResourceTest` passe
- [ ] 1.3 Renommer `unSuiviSuspenduEstReactive` en `suj03S4SuiviSuspenduReactive` et y vérifier qu'un seul abonnement existe après la réactivation — couvre SUJ-03-S4 — vérification : `SujetsResourceTest` passe
- [ ] 1.4 Extraire de `suj04S2SujetNonSuivi` le test `suj04S3SujetInconnu` : l'appelant suit `python`, la fin de suivi d'un sujet inconnu répond 404 et son abonnement à `python` existe toujours ; renommer `neplusSuivreNAtteintQueLesAbonnementsDeLAppelant` en `suj04S4SuiviDUnAutreCompte` — couvre SUJ-04-S3, SUJ-04-S4 — vérification : `SujetsResourceTest` passe
- [ ] 1.5 Scinder `suj05S1SujetInclusParLEquipe` : `suj05S1` garde l'état « inclus », `suj05S2SuiviDUnSujetInclusRefuse` porte le 409 `SUJET_INCLUS` et l'absence d'abonnement personnel, `suj05S3RenoncementAUnAbonnementFacultatif` porte le renoncement puis le suivi créé (201) ; renommer `unAbonnementDEquipeNInclutPasLesNonMembres` en `suj05S4AppelantDUnAutreEspace` et y garder l'assertion positive d'un membre qui voit `INCLUS` — couvre SUJ-05-S2, SUJ-05-S3, SUJ-05-S4 — vérification : `SujetsResourceTest` passe
- [ ] 1.6 Scinder `suj06LeNombreDeComptesNEstRestituQuAuSeuil` : `suj06S3SeuilExact` (5 comptes : `comptes` vaut 5), `suj06S2SeuilNonAtteint` avec 4 comptes au lieu de 2 (`comptes` absent), `suj06S5SujetJamaisRecalcule` (`docker` sans `elements30j` ni `comptes`) — couvre SUJ-06-S3, SUJ-06-S5 et l'écart de SUJ-06-S2 — vérification : `SujetsResourceTest` passe
- [ ] 1.7 Écrire `suj06S4EntreDeuxRecalculs` dans `SujetsResourceTest` : 5 comptes au recalcul, un sixième suivi ensuite, le catalogue donne 5 avant le recalcul suivant et 6 après — couvre SUJ-06-S4 — vérification : `SujetsResourceTest` passe
- [ ] 1.8 Renommer `unEchecGardeLesValeursPrecedentes` de `argos-server/src/test/java/io/argos/api/CalculStatistiquesSujetsTest.java` en `suj06S6RecalculEnEchec` — couvre SUJ-06-S6 — vérification : `CalculStatistiquesSujetsTest` passe
- [ ] 1.9 Écrire dans `SujetsResourceTest` les tests `suj14S2TexteDUnCaractere` (`q=k` : 200 et les seuls sujets qui contiennent « k ») et `suj14S3TexteBlanc` (`q` fait d'espaces : 200 et les dix sujets) — couvre SUJ-14-S2, SUJ-14-S3 — vérification : `SujetsResourceTest` passe
- [ ] 1.10 Scinder `parametresInvalides` : `suj15S2TexteDe101Caracteres` et `suj15S3ValeurDeSuivisInconnue` (400 `DONNEE_INVALIDE`, attribut nommé, aucun élément `items`), le refus de `size=abc` restant dans `parametresInvalides` ; écrire `suj15S1TexteDe100Caracteres` (200, page au format commun) et `suj15S4SuivisVide` (`suivis=` : un sujet suivi et un sujet non suivi sont tous deux restitués) — couvre SUJ-15-S1 à SUJ-15-S4 — vérification : `SujetsResourceTest` passe
- [ ] 1.11 Vérifier dans `argos-ui/tests/sujets.test.mjs` que la vignette affiche « 5 personnes suivent » pour 5 comptes et aucun nombre quand `comptes` est absent, et ajouter le cas à 5 s'il manque — couvre SUJ-06-S3, SUJ-06-S5 (part IHM) — vérification : `npm --prefix argos-ui test` passe
- [ ] 1.12 Reporter dans la Javadoc de chaque test renommé l'identifiant du scénario qu'il prouve, et vérifier qu'aucun autre fichier ne cite un ancien nom (recherche dans `docs/` et `openspec/` hors archive) — couvre SUJ-02 à SUJ-06, SUJ-15 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 1.13 Écrire la classe `LimiteDebitSujetsValeurTest` dans `argos-server/src/test/java/io/argos/api/`, sur le modèle de `api/LimiteDebitSujetsTest.java` (application démarrée, base réelle), avec un profil qui règle `argos.sujets.debit.requetes-par-minute` à 60, valeur d'`argos-server/src/main/resources/application.properties` : `suj16S1SoixantiemeRequeteDuCompteAdmise` (59 requêtes puis une soixantième : 200) et `suj16S2SoixanteEtUniemeRequeteDuCompteRefusee` (catalogue puis suivi : 429, code `LIMITE_DEBIT`, `Retry-After` valant 60, aucun abonnement créé, refus `LIMITE_DEBIT` au journal des refus) — couvre SUJ-16-S1, SUJ-16-S2 — vérification : `LimiteDebitSujetsValeurTest` passe
- [ ] 1.14 Renommer dans `LimiteDebitSujetsTest` `laLimiteEstCelleDuCompte` en `suj16S3LimitePropreAuCompte` (y ajouter que le compte limité reste refusé) et `uneRequeteInvalideConsommeLaLimite` en `suj16S4RequeteInvalideComptee` ; citer SUJ-16-S5 dans la Javadoc de `LimiteurDebitTest#fenetreGlissante`, sans le renommer (le limiteur sert aussi le MCP et la veille web) — couvre SUJ-16-S3, SUJ-16-S4, SUJ-16-S5 — vérification : `LimiteDebitSujetsTest` et `LimiteurDebitTest` passent

## 2. Documentation durable

- [ ] 2.1 Fiche `/docs/specifications/catalogue-sujets.md` : retirer la mention « "Actualités" ne porte aucun motif » de « Interprétations introduites par un changement », retirer « Q-11 : "Ma veille" seule » de la ligne SUJ-10 de « Règles métier », et réécrire le paragraphe de Q-11 sous « Questions ouvertes » selon la décision du porteur du projet, 2026-12-24 (les motifs d'« Actualités » relèvent de PRF-23, limitée à l'existant : affichés quand une entité suivie retient l'élément, absents d'une actualité de source web, article d'une source éditoriale compris) — couvre SUJ-10 — vérification : `node scripts/verifier-docs.mjs` sans erreur ; la recherche de « aucun motif » dans la fiche ne rend rien
- [ ] 2.2 Fiche : citer ce changement dans l'en-tête (SUJ-01 à SUJ-06, SUJ-10, SUJ-14 modifiées ; SUJ-15, SUJ-16) ; ajouter SUJ-15, SUJ-16 et les refus nouveaux à « Entrées, sorties et validations » et « Critères d'acceptation » ; consigner dans « Écarts constatés » la fin de suivi d'un sujet retiré (404, défaut, jusqu'à la tâche 3.1) ; dans « Questions ouvertes », dater la réponse à Q-14 (limite de 60 requêtes validée, SUJ-16) et reporter Q-3, Q-4 et Q-5 de la proposition avec leur réponse du 2026-12-24, Q-1 y restant ouverte sous Q-8 ; mettre à jour « Traçabilité » avec les tests renommés — couvre SUJ-01 à SUJ-06, SUJ-14, SUJ-15, SUJ-16 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.3 Relire DF-SUJ-4 (composition d'une fiche) et DF-SUJ-1 de la fiche : la source éditoriale y figure comme critère et la fin de suivi d'un sujet inconnu y porte son 404 ; corriger la vue si ce n'est pas le cas et regarder son rendu — couvre SUJ-01-S6, SUJ-04-S3 — vérification : `node scripts/verifier-docs.mjs` sans erreur, rendu regardé
- [ ] 2.4 Registre `/docs/specifications/README.md` : citer ce changement sur la ligne de `catalogue-sujets` et dans l'inventaire OpenSpec (changements actifs) — couvre SUJ-15 — vérification : `node scripts/verifier-docs.mjs` sans erreur (RI-5, RI-6, RI-10)
- [ ] 2.5 Vérifier qu'aucune section arc42, aucun diagramme `D-nn` ni le glossaire ne reprend la mention retirée ou un comportement décrit ici (recherche de « SUJET_INCLUS » et de « aucun motif » dans `docs/architecture/`) ; corriger ce qui la reprend — couvre SUJ-05, SUJ-10 — vérification : résultat de la recherche noté dans la tâche ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.6 Reporter DC-1 (séquence de la fin de suivi) dans la fiche sous le numéro `DF-SUJ-n` libre, une fois le correctif livré, et compléter l'inventaire des diagrammes de `/docs/specifications/README.md` — couvre SUJ-04, SUJ-16 — vérification : `node scripts/verifier-docs.mjs` sans erreur, diagramme rendu sans erreur par l'outil de validation Mermaid

## 3. Défaut à corriger

- [ ] 3.1 Corriger par le skill `corriger-bug` la fin de suivi d'un sujet retiré du catalogue (« Surfaces », `argos-server/src/main/java/io/argos/api/SuiviDesSujets.java`, méthode `nePlusSuivre`) : un sujet absent du catalogue dont l'appelant garde un abonnement personnel est quitté (204, abonnement supprimé) ; absent et non suivi, il reste un 404 ; préciser la description du 404 de la route et régénérer `argos-ui/src/api/openapi.json` (skill `point-api`) — couvre SUJ-04-S5, SUJ-04-S3 — vérification : `SujetsResourceTest` passe ; `npm --prefix argos-ui run typecheck` passe
  - [ ] test de reproduction écrit et constaté en échec avant le correctif : `suj04S5SujetRetireDuCatalogue` dans `SujetsResourceTest` (deux comptes suivent `kotlin`, sujet retiré par substitution du catalogue comme `suj08S1SujetRetire` ; la fin de suivi du premier répond 204 et supprime son abonnement ; assertions appariées : l'abonnement du second compte existe toujours, et une seconde demande du premier répond 404)
  - [ ] correctif écrit, test vert, `suj04S3SujetInconnu` toujours vert
  - [ ] écart retiré de la fiche (« Écarts constatés »), règle métier de SUJ-04 mise à jour

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate aligner-motifs-et-refus-du-catalogue-de-sujets --strict` réussit
- [ ] 4.2 Rejouer les contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` sans échec
- [ ] 4.3 Contrôler les ADR — vérification : `archgate check` sans violation (un total de 0 règle exécutée ne prouve rien : le noter)
- [ ] 4.4 Tests du serveur sur la CI — vérification : job du serveur vert sur la pull request, décomptes de tests notés, sautés compris

## Matrice de traçabilité

Les scénarios déjà présents dans la spec de référence et repris sans changement gardent leur preuve de la fiche ; la matrice détaille les scénarios ajoutés ou réécrits. Aucun test n'a été exécuté à la rédaction.

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| SUJ-01 | SUJ-01-S2 (réécrit) | design.md, D2 | 1.1 | `ValidateurSujetsTest#suj01S2UneFicheSansCritereEstRefusee` | écrit, non exécuté |
| SUJ-01 | SUJ-01-S6 | design.md, D2 | 1.1 | `ValidateurSujetsTest`, test `suj01S6UneSourceEditorialeSuffitCommeCritere` | à écrire |
| SUJ-02 | SUJ-02-S1 (réécrit) | design.md, « Contexte technique » | 1.12 | `SujetsResourceTest#suj02S1OngletDeveloppement` | écrit, non exécuté |
| SUJ-02 | SUJ-02-S6 | design.md, « Contexte technique » | 1.2 | `SujetsResourceTest`, test `suj02S6AppelantNonAuthentifie` | à extraire d'un test existant |
| SUJ-03 | SUJ-03-S4 | design.md, D3 | 1.3 | `SujetsResourceTest#unSuiviSuspenduEstReactive` | à renommer |
| SUJ-04 | SUJ-04-S3 (réécrit) | design.md, « Contexte technique » ; DC-1 | 1.4 | `SujetsResourceTest#suj04S2SujetNonSuivi` (assertion 404) | à extraire et compléter |
| SUJ-04 | SUJ-04-S4 | design.md, « Sécurité et isolation » | 1.4 | `SujetsResourceTest#neplusSuivreNAtteintQueLesAbonnementsDeLAppelant` | à renommer |
| SUJ-04 | SUJ-04-S5 | design.md, D5 ; DC-1 | 3.1 | `SujetsResourceTest`, test `suj04S5SujetRetireDuCatalogue` | à écrire ; correctif non écrit |
| SUJ-05 | SUJ-05-S2 | design.md, D3 | 1.5 | `SujetsResourceTest#suj05S1SujetInclusParLEquipe` (assertion 409) | à extraire |
| SUJ-05 | SUJ-05-S3 | design.md, « Contexte technique » | 1.5 | `SujetsResourceTest#suj05S1SujetInclusParLEquipe` (renoncement) | à extraire |
| SUJ-05 | SUJ-05-S4 | design.md, « Sécurité et isolation » | 1.5 | `SujetsResourceTest#unAbonnementDEquipeNInclutPasLesNonMembres` | à renommer |
| SUJ-06 | SUJ-06-S3 | design.md, « Contexte technique » | 1.6, 1.11 | `SujetsResourceTest#suj06LeNombreDeComptesNEstRestituQuAuSeuil` ; `argos-ui/tests/sujets.test.mjs` | à extraire ; part IHM : preuve manquante |
| SUJ-06 | SUJ-06-S4 | design.md, « Contexte technique » | 1.7 | `SujetsResourceTest`, test `suj06S4EntreDeuxRecalculs` | à écrire |
| SUJ-06 | SUJ-06-S5 | design.md, « Contexte technique » | 1.6, 1.11 | `SujetsResourceTest#suj06LeNombreDeComptesNEstRestituQuAuSeuil` (sujet `docker`) | à extraire et compléter |
| SUJ-06 | SUJ-06-S6 | design.md, « Gestion des erreurs et reprise » | 1.8 | `CalculStatistiquesSujetsTest#unEchecGardeLesValeursPrecedentes` | à renommer |
| SUJ-10 | SUJ-10-S1 (inchangé) | design.md, D1 | 2.1 | `VeilleProfilsTest#suj10S1UneSeulePublicationPourDeuxSujets` ; relecture de la Source et de la fiche | écrit, non exécuté ; relecture à faire |
| SUJ-14 | SUJ-14-S2 | design.md, « Contexte technique » | 1.9 | `SujetsResourceTest`, test `suj14S2TexteDUnCaractere` | à écrire |
| SUJ-14 | SUJ-14-S3 | design.md, « Contexte technique » | 1.9 | `SujetsResourceTest`, test `suj14S3TexteBlanc` | à écrire |
| SUJ-15 | SUJ-15-S1 | design.md, D4 | 1.10 | `SujetsResourceTest`, test `suj15S1TexteDe100Caracteres` | à écrire |
| SUJ-15 | SUJ-15-S2 | design.md, D4 | 1.10 | `SujetsResourceTest#parametresInvalides` (101 caractères) | à extraire |
| SUJ-15 | SUJ-15-S3 | design.md, D4 | 1.10 | `SujetsResourceTest#parametresInvalides` (`suivis=peut-etre`) | à extraire |
| SUJ-15 | SUJ-15-S4 | design.md, D4 | 1.10 | `SujetsResourceTest`, test `suj15S4SuivisVide` | à écrire |
| SUJ-16 | SUJ-16-S1 | design.md, D6 | 1.13 | classe `LimiteDebitSujetsValeurTest`, test `suj16S1SoixantiemeRequeteDuCompteAdmise` | à écrire |
| SUJ-16 | SUJ-16-S2 | design.md, D6 ; DC-1 | 1.13 | classe `LimiteDebitSujetsValeurTest`, test `suj16S2SoixanteEtUniemeRequeteDuCompteRefusee` | à écrire |
| SUJ-16 | SUJ-16-S3 | design.md, D6 | 1.14 | `LimiteDebitSujetsTest#laLimiteEstCelleDuCompte` | à renommer et compléter |
| SUJ-16 | SUJ-16-S4 | design.md, D6 | 1.14 | `LimiteDebitSujetsTest#uneRequeteInvalideConsommeLaLimite` | à renommer |
| SUJ-16 | SUJ-16-S5 | design.md, D6 | 1.14 | `LimiteurDebitTest#fenetreGlissante` | écrit, non exécuté |

## Workflow follow-up

- Les exigences de ce changement portent déjà [EXIGENCE] ; dans la fiche, basculer en [EXISTANT] les lignes dont le test nommé existe et passe.
- Archiver le changement uniquement sur demande explicite du porteur, après revue (`openspec archive aligner-motifs-et-refus-du-catalogue-de-sujets`).
- Après archivage, remplacer dans la fiche et le registre les liens vers `/openspec/changes/aligner-motifs-et-refus-du-catalogue-de-sujets/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
- La réponse du porteur à Q-1 de la proposition ouvre, si elle change le comportement, un changement avec code.
