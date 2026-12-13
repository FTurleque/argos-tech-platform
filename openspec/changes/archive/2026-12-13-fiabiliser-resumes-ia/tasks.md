# Tâches : fiabiliser les résumés produits par l'IA

## 1. Sortie bornée (IAG-07)

- [x] 1.1 Test du défaut avant correction : la requête envoyée à Ollama porte `options.num_predict` — couvre IAG-07-S1 — vérification : `FournisseurOllamaTest#iag07S1SortieBorneeEnJetonsDansLaRequete` en échec avant la correction (« num_predict absent : {"temperature":0} »), réussi après
- [x] 1.2 Borne `argos.ia.jetons-sortie-max` (400), remplaçable par tâche, transmise par `PasserelleIa` dans `FournisseurModele.Requete` et envoyée par `FournisseurOllama` ; démarrage refusé sur une borne non positive — couvre IAG-07-S1 — vérification : `PasserelleIaUnitaireTest#iag07S1BorneDeSortieTransmiseEtRemplacableParTache`, `#iag07S1BorneNonPositiveRefuseeAuDemarrage` réussis
- [x] 1.3 Sortie coupée à la borne rendue telle quelle par l'adaptateur et rejetée par la passerelle — couvre IAG-07-S2 — vérification : `FournisseurOllamaTest#iag07S2SortieCoupeeALaBorneRendueTelleQuelle`, `PasserelleIaUnitaireTest#iag07S2SortieCoupeeALaBorneRejetee` réussis

## 2. Résumé en français, sans recommandation ajoutée (IAG-08)

- [x] 2.1 Contrôle de langue `LangueSortie` appliqué à tout champ texte par `ValidationSortie` — couvre IAG-08-S1 — vérification : `LangueSortieTest`, `PasserelleIaUnitaireTest#iag08S1ResumeEnAnglaisRejete`, `#iag08S1ResumeFrancaisCitantUnTitreAnglaisAdmis` réussis
- [x] 2.2 Consignes `REGLES_RESUME` et version 2 des prompts `resume-alerte`, `resume-actualite`, `resume-avis` (portée à 3 par 2.6) — couvre IAG-08-S2 — vérification : `PasserelleIaUnitaireTest#iag08S2ConsignesDesResumesImposentLeFrancaisSansRecommandationAjoutee` réussi
- [x] 2.3 Tests qui lisent la version du prompt alignés sur le registre (`ProductionResumesTest`, `chain/ParcoursIaTest`, dont le champ `methode` `IA_V<version>`) et inscription des versions des prompts (3 depuis 2.6) au démarrage — couvre IAG-08-S2 — vérification : `mvn -B -f argos-server/pom.xml clean verify` réussi
- [x] 2.4 Résumé de veille dont la sortie est rejetée différé de `argos.ia.resumes.nouvel-essai-sortie-invalide` (PT24H) — couvre IAG-07-S2, IAG-08-S1 — vérification : `ProductionResumesTest#sortieRejeteeRedemandeeSeulementApresSonDelaiPropre` en échec avant la correction, réussi après
- [x] 2.5 Défaut relevé à la recette R-10 : alphabet latin exigé (`LangueSortie`), un marqueur français au moins pour un résumé de huit mots ou plus, copie du titre ou de l'entrée refusée dans un résumé (`CopieEntree`, entrées transmises par `PasserelleIa` à `ValidationSortie`) — couvre IAG-08-S1 — vérification : `LangueSortieTest#iag08S1ResumesDeLaRecetteR10Refuses`, `#iag08S1LettreHorsAlphabetLatinRefusee`, `#iag08S1TexteLongSansMarqueFrancaisRefuse`, `#resumeTelegraphiqueAdmis`, `#iag08S1ChampHorsResumeSansMinimumDeMarquesFrancaises`, `CopieEntreeTest`, `PasserelleIaUnitaireTest#iag08S1ResumeEnChinoisRejete`, `#iag08S1ResumeQuiRecopieLeTitreRejete` en échec avant la correction, réussis après
- [x] 2.6 Consignes des résumés renforcées (alphabet latin, titre non recopié) et version 3 des trois prompts, pour que les résumés de version 2 déjà conservés ne soient plus lus — couvre IAG-08-S2 — vérification : `PasserelleIaUnitaireTest#iag08S2ConsignesDesResumesImposentLeFrancaisSansRecommandationAjoutee` réussi
- [x] 2.7 Défauts relevés à la recette R-10 du 2026-12-12 : marqueur français exigé dès six mots, étiquettes « Titre : » et « Texte : » retirées des résumés, consigne ajoutée et version 4 des trois prompts — couvre IAG-08-S1, IAG-08-S3 — vérification : `LangueSortieTest#iag08S1ResumeCourtEnAnglaisRefuse` et `PasserelleIaUnitaireTest#iag08S3EtiquettesDesEntreesRetirees` en échec avant la correction, réussis après ; `mvn -B -f argos-server/pom.xml clean verify`

## 3. Documentation durable et décisions

- [x] 3.1 Fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md) : changement cité en en-tête, règles IAG-07 et IAG-08, limites du contrôle de langue — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 Guide [`synology-et-pc.md`](/docs/deploiement/synology-et-pc.md) (borne et rejet des sorties) et recette R-10 de [`recette-poste.md`](/docs/deploiement/recette-poste.md) — vérification : `node scripts/verifier-docs.mjs` et `node scripts/verifier-configuration.mjs` sans erreur
- [x] 3.3 ADR : aucun nouvel ADR (filtre du skill `adr-author` : réglage d'un adaptateur et règle de validation locaux à `ai-gateway`, réversibles, sous ADR-0029 accepté) ; arc42 §8.8 (IA et coûts) cite la borne de sortie et le contrôle de langue ; aucun diagramme ne change — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.4 Réponses du porteur consignées, [DÉCISION — porteur du projet, 2026-12-11] : Q-1 borne de 400 jetons, Q-2 valeur fixe sans variable `ARGOS_*` ni entrée dans `.env.example`, Q-3 nouvel essai après PT24H — vérification : proposal.md (Questions), design.md D1 et D5, fiche `passerelle-ia`

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate fiabiliser-resumes-ia --strict` réussit
- [x] 4.2 Contrôles du dépôt — vérification : `node .claude/scripts/verifier-changements.mjs` et `archgate check` sans erreur
- [x] 4.3 Recette R-10 sur l'installation du porteur (Ollama, `qwen2.5:1.5b`) : résumés de version 4 en français et en alphabet latin, aucun titre recopié, aucune sortie au-delà de 400 jetons, aucun `INDISPONIBLE` dû à une sortie trop longue — vérification : relevé de `ia_appel` et lecture des résumés, consignés dans `recette-poste.md`

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| IAG-07 | IAG-07-S1 | design.md D1 | 1.1, 1.2 | `aigateway/ollama/FournisseurOllamaTest#iag07S1SortieBorneeEnJetonsDansLaRequete` ; `aigateway/PasserelleIaUnitaireTest#iag07S1BorneDeSortieTransmiseEtRemplacableParTache`, `#iag07S1BorneNonPositiveRefuseeAuDemarrage` | exécuté le 2026-12-11 |
| IAG-07 | IAG-07-S2 | design.md D2 | 1.3 | `aigateway/ollama/FournisseurOllamaTest#iag07S2SortieCoupeeALaBorneRendueTelleQuelle` ; `aigateway/PasserelleIaUnitaireTest#iag07S2SortieCoupeeALaBorneRejetee` ; recette R-10 | tests exécutés le 2026-12-11 ; recette R-10 réussie le 2026-12-13 |
| IAG-08 | IAG-08-S1 | design.md D4, D5, D6 | 2.1, 2.4, 2.5 | `aigateway/LangueSortieTest` ; `aigateway/CopieEntreeTest` ; `aigateway/PasserelleIaUnitaireTest#iag08S1ResumeEnAnglaisRejete`, `#iag08S1ResumeFrancaisCitantUnTitreAnglaisAdmis`, `#iag08S1ResumeEnChinoisRejete`, `#iag08S1ResumeQuiRecopieLeTitreRejete`, `#iag08S1ResumeFrancaisReformulantLeTitreAdmis` ; `aigateway/ProductionResumesTest#sortieRejeteeRedemandeeSeulementApresSonDelaiPropre` ; recette R-10 | exécutés le 2026-12-11 (`mvn clean verify`) ; recette R-10 réussie le 2026-12-13 |
| IAG-08 | IAG-08-S2 | design.md D3, D6 | 2.2, 2.3, 2.6 | `aigateway/PasserelleIaUnitaireTest#iag08S2ConsignesDesResumesImposentLeFrancaisSansRecommandationAjoutee` ; `aigateway/PasserelleIaTest#registreDesPromptsVersionnesInscritAuDemarrage` ; recette R-10 (fidélité jugée à la lecture) | exécutés le 2026-12-11 (`mvn clean verify`) ; recette R-10 réussie le 2026-12-13 |
| IAG-08 | IAG-08-S3 | design.md D7 | 2.7 | `aigateway/PasserelleIaUnitaireTest#iag08S3EtiquettesDesEntreesRetirees` ; recette R-10 | exécuté le 2026-12-12 ; recette R-10 réussie le 2026-12-13 |

## Workflow follow-up

- Basculer dans la fiche durable les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après la recette R-10 (openspec archive fiabiliser-resumes-ia).
- Après archivage, remplacer dans la fiche les liens vers /openspec/changes/fiabiliser-resumes-ia/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs.
