# Tâches : aligner les motifs et les refus du catalogue de sujets

Partie touchée : « Catalogue et profils ». Aucune tâche ne modifie le code de production : un test qui échoue révèle un écart, qui se consigne dans la fiche et se signale au porteur, sans adapter l'exigence ni le test. Les tests du serveur sont dans `argos-server/src/test/java/io/argos/`, de même nature que ceux qu'ils complètent (application démarrée et base réelle pour `api/SujetsResourceTest.java`, unitaire pour `catalog/sujet/ValidateurSujetsTest.java`). Scinder ou renommer un test ne retire aucune assertion.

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

## 2. Documentation durable

- [ ] 2.1 Fiche `/docs/specifications/catalogue-sujets.md` : retirer la mention « "Actualités" ne porte aucun motif » de « Interprétations introduites par un changement », retirer « Q-11 : "Ma veille" seule » de la ligne SUJ-10 de « Règles métier », et réécrire le paragraphe de Q-11 sous « Questions ouvertes » selon la [DÉCISION] du porteur du 2026-12-24 (PRF-23 l'emporte, les motifs sont affichés dans « Actualités ») — couvre SUJ-10 — vérification : `node scripts/verifier-docs.mjs` sans erreur ; la recherche de « aucun motif » dans la fiche ne rend rien
- [ ] 2.2 Fiche : citer ce changement dans l'en-tête (SUJ-01 à SUJ-06, SUJ-10, SUJ-14 modifiées ; SUJ-15) ; ajouter SUJ-15 et les refus nouveaux à « Entrées, sorties et validations » et « Critères d'acceptation » ; consigner dans « Écarts constatés » l'article d'une source éditoriale sans motif et la fin de suivi d'un sujet retiré (404) ; reporter dans « Questions ouvertes » Q-3, Q-4 et Q-5 de la proposition sous des numéros libres de la fiche, Q-1 et Q-2 y étant déjà Q-8 et Q-14 ; mettre à jour « Traçabilité » avec les tests renommés — couvre SUJ-01 à SUJ-06, SUJ-14, SUJ-15 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.3 Relire DF-SUJ-4 (composition d'une fiche) et DF-SUJ-1 de la fiche : la source éditoriale y figure comme critère et la fin de suivi d'un sujet inconnu y porte son 404 ; corriger la vue si ce n'est pas le cas et regarder son rendu — couvre SUJ-01-S6, SUJ-04-S3 — vérification : `node scripts/verifier-docs.mjs` sans erreur, rendu regardé
- [ ] 2.4 Registre `/docs/specifications/README.md` : citer ce changement sur la ligne de `catalogue-sujets` et dans l'inventaire OpenSpec (changements actifs) — couvre SUJ-15 — vérification : `node scripts/verifier-docs.mjs` sans erreur (RI-5, RI-6, RI-10)
- [ ] 2.5 Vérifier qu'aucune section arc42, aucun diagramme `D-nn` ni le glossaire ne reprend la mention retirée ou un comportement décrit ici (recherche de « SUJET_INCLUS » et de « aucun motif » dans `docs/architecture/`) ; corriger ce qui la reprend — couvre SUJ-05, SUJ-10 — vérification : résultat de la recherche noté dans la tâche ; `node scripts/verifier-docs.mjs` sans erreur

## 3. Vérifications d'intégration

- [ ] 3.1 Valider le changement — vérification : `openspec validate aligner-motifs-et-refus-du-catalogue-de-sujets --strict` réussit
- [ ] 3.2 Rejouer les contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` sans échec
- [ ] 3.3 Contrôler les ADR — vérification : `archgate check` sans violation (un total de 0 règle exécutée ne prouve rien : le noter)
- [ ] 3.4 Tests du serveur sur la CI — vérification : job du serveur vert sur la pull request, décomptes de tests notés, sautés compris

## Matrice de traçabilité

Les scénarios déjà présents dans la spec de référence et repris sans changement gardent leur preuve de la fiche ; la matrice détaille les scénarios ajoutés ou réécrits. Aucun test n'a été exécuté à la rédaction.

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| SUJ-01 | SUJ-01-S2 (réécrit) | design.md, D2 | 1.1 | `ValidateurSujetsTest#suj01S2UneFicheSansCritereEstRefusee` | écrit, non exécuté |
| SUJ-01 | SUJ-01-S6 | design.md, D2 | 1.1 | `ValidateurSujetsTest`, test `suj01S6UneSourceEditorialeSuffitCommeCritere` | à écrire |
| SUJ-02 | SUJ-02-S1 (réécrit) | design.md, « Contexte technique » | 1.12 | `SujetsResourceTest#suj02S1OngletDeveloppement` | écrit, non exécuté |
| SUJ-02 | SUJ-02-S6 | design.md, « Contexte technique » | 1.2 | `SujetsResourceTest`, test `suj02S6AppelantNonAuthentifie` | à extraire d'un test existant |
| SUJ-03 | SUJ-03-S4 | design.md, D3 | 1.3 | `SujetsResourceTest#unSuiviSuspenduEstReactive` | à renommer |
| SUJ-04 | SUJ-04-S3 | design.md, « Contexte technique » | 1.4 | `SujetsResourceTest#suj04S2SujetNonSuivi` (assertion 404) | à extraire et compléter |
| SUJ-04 | SUJ-04-S4 | design.md, « Sécurité et isolation » | 1.4 | `SujetsResourceTest#neplusSuivreNAtteintQueLesAbonnementsDeLAppelant` | à renommer |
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

## Workflow follow-up

- Les exigences de ce changement portent déjà [EXIGENCE] ; dans la fiche, basculer en [EXISTANT] les lignes dont le test nommé existe et passe.
- Archiver le changement uniquement sur demande explicite du porteur, après revue (`openspec archive aligner-motifs-et-refus-du-catalogue-de-sujets`).
- Après archivage, remplacer dans la fiche et le registre les liens vers `/openspec/changes/aligner-motifs-et-refus-du-catalogue-de-sujets/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
- Les réponses du porteur à Q-1, Q-2 et Q-4 de la proposition ouvrent, si elles changent le comportement, un changement avec code.
