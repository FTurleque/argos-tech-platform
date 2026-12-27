# Tâches : aligner les motifs et les refus du catalogue de sujets

Parties touchées : « Catalogue et profils » et sa surface `api`. Seul le correctif de SUJ-04-S5 (commit `81fc94a2`) modifie le code de production : ailleurs, un test qui échoue révèle un écart, qui se consigne dans la fiche et se signale au porteur, sans adapter l'exigence ni le test. Les tests du serveur sont dans `argos-server/src/test/java/io/argos/`, de même nature que ceux qu'ils complètent (application démarrée et base réelle pour `api/SujetsResourceTest.java`, unitaire pour `catalog/sujet/ValidateurSujetsTest.java`). Scinder ou renommer un test ne retire aucune assertion. Sauf mention contraire, la preuve d'une tâche est l'exécution ciblée de la tâche 4.4.

## 1. Tests nommés par scénario

- [x] 1.1 Écrire dans `argos-server/src/test/java/io/argos/catalog/sujet/ValidateurSujetsTest.java` le test `suj01S6UneSourceEditorialeSuffitCommeCritere` : une fiche dont l'unique critère est une source éditoriale n'a aucune erreur, et la même fiche sans ce critère en a une sur `criteres` — couvre SUJ-01-S6 (et la réécriture de SUJ-01-S2) — preuve : `ValidateurSujetsTest` passe
- [x] 1.2 Extraire de `suj03S3SujetInconnuEtSansJeton`, dans `argos-server/src/test/java/io/argos/api/SujetsResourceTest.java`, le test `suj02S6AppelantNonAuthentifie` (401 du catalogue sans jeton, à côté d'un 200 avec jeton) ; les 401 du suivi et de la fin de suivi restent dans le test d'origine — couvre SUJ-02-S6 — preuve : `SujetsResourceTest` passe
- [x] 1.3 Nommer `suj03S4SuiviSuspenduReactive` le test de la réactivation et y vérifier que l'abonnement réactivé est le seul — couvre SUJ-03-S4 — preuve : `SujetsResourceTest` passe
- [x] 1.4 Extraire de `suj04S2SujetNonSuivi` le test `suj04S3SujetInconnu` : l'appelant suit `python`, la fin de suivi d'un sujet inconnu répond 404 et son abonnement à `python` existe toujours ; nommer `suj04S4SuiviDUnAutreCompte` le test des deux comptes — couvre SUJ-04-S3, SUJ-04-S4 — preuve : `SujetsResourceTest` passe
- [x] 1.5 Scinder `suj05S1SujetInclusParLEquipe`, qui garde l'état « inclus » : `suj05S2SuiviDUnSujetInclusRefuse` porte le 409 `SUJET_INCLUS` et l'absence d'abonnement personnel, `suj05S3RenoncementAUnAbonnementFacultatif` le renoncement puis le suivi créé (201), `suj05S4AppelantDUnAutreEspace` le compte non membre à côté d'un membre qui voit `INCLUS` — couvre SUJ-05-S2, SUJ-05-S3, SUJ-05-S4 — preuve : `SujetsResourceTest` passe
- [x] 1.6 Scinder le test du seuil : `suj06S3SeuilExact` (5 comptes : `comptes` vaut 5), `suj06S2SeuilNonAtteint` avec 4 comptes (`comptes` absent), `suj06S5SujetJamaisRecalcule` (`docker` sans `elements30j` ni `comptes`, à côté de `python` recalculé) — couvre SUJ-06-S2, SUJ-06-S3, SUJ-06-S5 — preuve : `SujetsResourceTest` passe
- [x] 1.7 Écrire `suj06S4EntreDeuxRecalculs` dans `SujetsResourceTest` : 5 comptes au recalcul, un sixième suivi ensuite, le catalogue donne 5 avant le recalcul suivant et 6 après — couvre SUJ-06-S4 — preuve : `SujetsResourceTest` passe
- [x] 1.8 Nommer `suj06S6RecalculEnEchec` le test du recalcul en échec de `argos-server/src/test/java/io/argos/api/CalculStatistiquesSujetsTest.java` et y vérifier que l'échec est journalisé — couvre SUJ-06-S6 — preuve : `CalculStatistiquesSujetsTest` passe
- [x] 1.9 Écrire dans `SujetsResourceTest` les tests `suj14S2TexteDUnCaractere` (`q=k` : `docker`, `java`, `kotlin`, `openjdk`, `quarkus` et `vue-js`, liste calculée d'après les libellés, descriptions et mots-clés des fiches) et `suj14S3TexteBlanc` (`q` fait d'espaces : les dix sujets) — couvre SUJ-14-S2, SUJ-14-S3 — preuve : `SujetsResourceTest` passe
- [x] 1.10 Scinder `parametresInvalides` : `suj15S2TexteDe101Caracteres` et `suj15S3ValeurDeSuivisInconnue` (400 `DONNEE_INVALIDE`, attribut nommé, aucun élément `items`), le refus de `size=abc` restant dans `parametresInvalides` ; écrire `suj15S1TexteDe100Caracteres` (200, page au format commun) et `suj15S4SuivisVide` (`suivis=` : un sujet suivi et un sujet non suivi sont tous deux restitués) — couvre SUJ-15-S1 à SUJ-15-S4 — preuve : `SujetsResourceTest` passe
- [x] 1.11 Prouver côté IHM « 5 personnes suivent » pour 5 comptes et, pour un sujet jamais recalculé, l'absence de valeur chiffrée et l'indication que l'activité n'est pas encore calculée, dans `argos-ui/tests/sujets.test.mjs` et `argos-ui/tests/vues/gerer-veille.spec.ts` — couvre SUJ-06-S3, SUJ-06-S5 (part IHM) — preuve : `npm --prefix argos-ui test` passe
- [x] 1.12 Reporter dans la Javadoc de chaque test renommé l'identifiant du scénario qu'il prouve, et vérifier qu'aucun autre fichier ne cite un ancien nom (recherche dans `docs/` et `openspec/` hors archive) — couvre SUJ-02 à SUJ-06, SUJ-15 — preuve : `node scripts/verifier-docs.mjs` sans erreur
- [x] 1.13 Écrire la classe `LimiteDebitSujetsValeurTest` dans `argos-server/src/test/java/io/argos/api/` (application démarrée, base réelle, un compte par test), avec un profil qui rétablit la limite lue dans `argos-server/src/main/resources/application.properties` : `suj16S1SoixantiemeRequeteDuCompteAdmise` (59 requêtes puis une soixantième : 200) et `suj16S2SoixanteEtUniemeRequeteDuCompteRefusee` (catalogue puis suivi : 429, code `LIMITE_DEBIT`, `Retry-After` valant 60, aucun abonnement créé, refus au journal des refus) — couvre SUJ-16-S1, SUJ-16-S2 — preuve : `LimiteDebitSujetsValeurTest` passe
- [x] 1.14 Nommer dans `LimiteDebitSujetsTest` `suj16S3LimitePropreAuCompte` (le compte limité reste refusé) et `suj16S4RequeteInvalideComptee` ; citer SUJ-16-S5 dans la Javadoc de `LimiteurDebitTest#fenetreGlissante`, sans le renommer (le limiteur sert aussi le MCP et la veille web) — couvre SUJ-16-S3, SUJ-16-S4, SUJ-16-S5 — preuve : `LimiteDebitSujetsTest` et `LimiteurDebitTest` passent

## 2. Documentation durable

- [x] 2.1 Fiche `/docs/specifications/catalogue-sujets.md` : retirer la mention « "Actualités" ne porte aucun motif » et « Q-11 : "Ma veille" seule », et réécrire Q-11 selon la décision du porteur du projet, 2026-12-24 (les motifs d'« Actualités » relèvent de PRF-23, limitée à l'existant) — couvre SUJ-10 — preuve : `node scripts/verifier-docs.mjs` sans erreur ; la recherche de « aucun motif » dans la fiche ne rend rien
- [x] 2.2 Fiche : en-tête, « Entrées, sorties et validations », « Règles métier », « Critères d'acceptation » et « Traçabilité » portent SUJ-15, SUJ-16, les refus et les tests nommés ; Q-14 datée (limite validée), questions Q-3, Q-4 et Q-5 de la proposition reportées sous Q-25, Q-26 et Q-27, Q-1 sous Q-8 — couvre SUJ-01 à SUJ-06, SUJ-14, SUJ-15, SUJ-16 — preuve : `node scripts/verifier-docs.mjs` sans erreur
- [x] 2.3 Relire DF-SUJ-4 et DF-SUJ-1 : DF-SUJ-4 montre la source éditoriale comme critère (inchangée) ; DF-SUJ-1 reçoit la branche du sujet absent du catalogue (404, ou 204 si l'appelant le suit encore) — couvre SUJ-01-S6, SUJ-04-S3 — preuve : `node scripts/verifier-docs.mjs` sans erreur, rendu de DF-SUJ-1 regardé
- [x] 2.4 Registre `/docs/specifications/README.md` : ligne de `catalogue-sujets` complétée par SUJ-16 ; le pilote tient l'inventaire OpenSpec à l'archivage — couvre SUJ-15, SUJ-16 — preuve : `node scripts/verifier-docs.mjs` sans erreur
- [x] 2.5 Vérifier qu'aucune section arc42, aucun diagramme `D-nn` ni le glossaire ne reprend la mention retirée ou un comportement décrit ici — couvre SUJ-05, SUJ-10 — preuve : la recherche de « SUJET_INCLUS » et de « aucun motif » dans `docs/architecture/` ne rend rien, aucune correction
- [x] 2.6 Reporter DC-1 dans la fiche sous le numéro DF-SUJ-5, libre dans la fiche et dans l'inventaire, dessinée selon l'ordre du code (suppression, puis consultation du catalogue), et compléter l'inventaire des diagrammes de `/docs/specifications/README.md` — couvre SUJ-04, SUJ-16 — preuve : `node scripts/verifier-docs.mjs` sans erreur, rendu par `mmdc` regardé

## 3. Défaut corrigé

- [x] 3.1 Compléter la preuve de la fin de suivi d'un sujet retiré du catalogue (`SuiviDesSujets#nePlusSuivre`), corrigée par le commit `81fc94a2` — couvre SUJ-04-S5, SUJ-04-S3 — preuve : `SujetsResourceTest` et `ContratClientIhmTest` passent
  - [x] `suj04S5SujetRetireDuCatalogue` dans `SujetsResourceTest` : deux comptes suivent `kotlin`, sujet retiré par substitution du catalogue ; la fin de suivi du premier répond 204 et supprime son abonnement ; celui du second subsiste ; une seconde demande du premier répond 404, au même corps que pour un identifiant jamais publié
  - [x] `suj04S3SujetInconnu` passe avec le correctif ; la description du 404 dans `argos-ui/src/api/openapi.json` est « Sujet inconnu du catalogue et non suivi par l'appelant »
  - [x] la fiche ne consigne plus cet écart, la règle métier de SUJ-04 est à jour

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — preuve : `openspec validate aligner-motifs-et-refus-du-catalogue-de-sujets --strict` réussit
- [x] 4.2 Rejouer les contrôles ciblés des fichiers modifiés — preuve : `node scripts/verifier-docs.mjs`, `node scripts/verifier-configuration.mjs`, `node scripts/verifier-nommage.mjs` et `npm --prefix argos-ui test` sans échec ; la suite complète est rejouée sur la branche de campagne
- [x] 4.3 Contrôler les ADR — preuve : `archgate check`, 7 règles exécutées, aucune violation
- [x] 4.4 Tests du serveur touchés et règles d'architecture — preuve : `mvn -B -f argos-server/pom.xml clean test -Dtest=<classes>` en deux exécutions, 218 tests passés hors `LimiteDebitSujetsValeurTest`, puis les 2 tests de cette classe, aucun sauté ; la suite complète est rejouée sur la branche de campagne

## Matrice de traçabilité

Les scénarios déjà présents dans la spec de référence et repris sans changement gardent leur preuve de la fiche ; la matrice détaille les scénarios ajoutés, réécrits ou dont la preuve est complétée.

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| SUJ-01 | SUJ-01-S2 (réécrit) | design.md, D2 | 1.1 | `ValidateurSujetsTest#suj01S2UneFicheSansCritereEstRefusee` | exécuté, passe |
| SUJ-01 | SUJ-01-S6 | design.md, D2 | 1.1 | `ValidateurSujetsTest#suj01S6UneSourceEditorialeSuffitCommeCritere` | exécuté, passe |
| SUJ-02 | SUJ-02-S1 (réécrit) | design.md, « Contexte technique » | 1.12 | `SujetsResourceTest#suj02S1OngletDeveloppement`, `SujetsResourceTest#suj02S4SujetsSuivisSeulement` (états `INCLUS` et `SUIVI`) | exécuté, passe |
| SUJ-02 | SUJ-02-S6 | design.md, « Contexte technique » | 1.2 | `SujetsResourceTest#suj02S6AppelantNonAuthentifie` | exécuté, passe |
| SUJ-03 | SUJ-03-S4 | design.md, D3 | 1.3 | `SujetsResourceTest#suj03S4SuiviSuspenduReactive` | exécuté, passe |
| SUJ-04 | SUJ-04-S3 | design.md, « Contexte technique » ; DC-1 | 1.4 | `SujetsResourceTest#suj04S3SujetInconnu` | exécuté, passe |
| SUJ-04 | SUJ-04-S4 | design.md, « Sécurité et isolation » | 1.4 | `SujetsResourceTest#suj04S4SuiviDUnAutreCompte` | exécuté, passe |
| SUJ-04 | SUJ-04-S5 | design.md, D5 ; DC-1 | 3.1 | `SujetsResourceTest#suj04S5SujetRetireDuCatalogue` | exécuté, passe |
| SUJ-05 | SUJ-05-S2 | design.md, D3 | 1.5 | `SujetsResourceTest#suj05S2SuiviDUnSujetInclusRefuse` | exécuté, passe |
| SUJ-05 | SUJ-05-S3 | design.md, « Contexte technique » | 1.5 | `SujetsResourceTest#suj05S3RenoncementAUnAbonnementFacultatif` | exécuté, passe |
| SUJ-05 | SUJ-05-S4 | design.md, « Sécurité et isolation » | 1.5 | `SujetsResourceTest#suj05S4AppelantDUnAutreEspace` | exécuté, passe |
| SUJ-06 | SUJ-06-S2 | design.md, « Contexte technique » | 1.6 | `SujetsResourceTest#suj06S2SeuilNonAtteint` ; `argos-ui/tests/sujets.test.mjs` | exécuté, passe |
| SUJ-06 | SUJ-06-S3 | design.md, « Contexte technique » | 1.6, 1.11 | `SujetsResourceTest#suj06S3SeuilExact` ; `argos-ui/tests/sujets.test.mjs` | exécuté, passe |
| SUJ-06 | SUJ-06-S4 | design.md, « Contexte technique » | 1.7 | `SujetsResourceTest#suj06S4EntreDeuxRecalculs` | exécuté, passe |
| SUJ-06 | SUJ-06-S5 | design.md, « Contexte technique » | 1.6, 1.11 | `SujetsResourceTest#suj06S5SujetJamaisRecalcule` ; `argos-ui/tests/sujets.test.mjs`, `argos-ui/tests/vues/gerer-veille.spec.ts` | exécuté, passe |
| SUJ-06 | SUJ-06-S6 | design.md, « Gestion des erreurs et reprise » | 1.8 | `CalculStatistiquesSujetsTest#suj06S6RecalculEnEchec` | exécuté, passe |
| SUJ-10 | SUJ-10-S1 (inchangé) | design.md, D1 | 2.1 | `VeilleProfilsTest#suj10S1UneSeulePublicationPourDeuxSujets` ; relecture de la Source et de la fiche | exécuté, passe ; relecture faite |
| SUJ-14 | SUJ-14-S2 | design.md, « Contexte technique » | 1.9 | `SujetsResourceTest#suj14S2TexteDUnCaractere` | exécuté, passe |
| SUJ-14 | SUJ-14-S3 | design.md, « Contexte technique » | 1.9 | `SujetsResourceTest#suj14S3TexteBlanc` | exécuté, passe |
| SUJ-15 | SUJ-15-S1 | design.md, D4 | 1.10 | `SujetsResourceTest#suj15S1TexteDe100Caracteres` | exécuté, passe |
| SUJ-15 | SUJ-15-S2 | design.md, D4 | 1.10 | `SujetsResourceTest#suj15S2TexteDe101Caracteres` | exécuté, passe |
| SUJ-15 | SUJ-15-S3 | design.md, D4 | 1.10 | `SujetsResourceTest#suj15S3ValeurDeSuivisInconnue` | exécuté, passe |
| SUJ-15 | SUJ-15-S4 | design.md, D4 | 1.10 | `SujetsResourceTest#suj15S4SuivisVide` | exécuté, passe |
| SUJ-16 | SUJ-16-S1 | design.md, D6 | 1.13 | `LimiteDebitSujetsValeurTest#suj16S1SoixantiemeRequeteDuCompteAdmise` | exécuté, passe |
| SUJ-16 | SUJ-16-S2 | design.md, D6 ; DC-1 | 1.13 | `LimiteDebitSujetsValeurTest#suj16S2SoixanteEtUniemeRequeteDuCompteRefusee` | exécuté, passe |
| SUJ-16 | SUJ-16-S3 | design.md, D6 | 1.14 | `LimiteDebitSujetsTest#suj16S3LimitePropreAuCompte` | exécuté, passe |
| SUJ-16 | SUJ-16-S4 | design.md, D6 | 1.14 | `LimiteDebitSujetsTest#suj16S4RequeteInvalideComptee` | exécuté, passe |
| SUJ-16 | SUJ-16-S5 | design.md, D6 | 1.14 | `LimiteurDebitTest#fenetreGlissante` | exécuté, passe |

## Workflow follow-up

- À l'archivage, le pilote remplace dans la fiche et le registre les liens vers `/openspec/changes/archive/2026-12-27-aligner-motifs-et-refus-du-catalogue-de-sujets/` par le dossier d'archive et met à jour l'inventaire OpenSpec, puis exécute `node scripts/verifier-docs.mjs`.
