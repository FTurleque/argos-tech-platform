# Tâches : fournisseur HEIMDALL pour les trois résumés

## 1. Contrat et aiguillage (IAG-10, IAG-12)

- [x] 1.1 `FournisseurModele.Requete` porte la tâche, `nom(tache)` nomme le fournisseur qui l'a servie ; doublures et tests existants alignés — couvre IAG-10-S1 — vérification : `PasserelleIaUnitaireTest`, `FournisseurOllamaTest` passent
- [x] 1.2 `FournisseurModeleParTache` (`@Alternative @Priority(1)`) : HEIMDALL pour les trois résumés quand il est actif, Ollama sinon, aucun repli — couvre IAG-10-S1, IAG-10-S2, IAG-12-S1 — vérification : `FournisseurModeleParTacheTest`
- [x] 1.3 Règle d'architecture `seuleLaPasserelleConnaitLeFournisseur` étendue au paquet `aigateway.heimdall` — vérification : `ModuleBoundariesTest`
- [ ] 1.4 Reporter DC-4 dans D-29 ([arc42 §8.8](/docs/architecture/arc42/08-concepts-transverses.md)) : `RefusAvantInference`, la tâche portée par `Requete` et `nom(tache)` ; ligne D-29 de l'inventaire [`README`](/docs/architecture/diagrams/README.md) relue — couvre IAG-10, IAG-11 — partie : Passerelle IA — vérification : `node scripts/verifier-docs.mjs` passe et le diagramme est rendu sans erreur par l'outil de validation Mermaid

## 2. Adaptateur HEIMDALL (IAG-10, IAG-11)

- [x] 2.1 `FournisseurHeimdall` : `text` et `responseSchema`, jeton porteur, corrélation aléatoire, lecture de `output` resérialisé, aucune répétition, aucune redirection — couvre IAG-10-S1, IAG-11-S1 — vérification : `FournisseurHeimdallTest#demandeAuFormatDeHeimdall`, `#sortieResérialiseeEnTexteJson`, `#aucuneRepetitionAutomatique`, `#redirectionJamaisSuivie`
- [x] 2.2 Démarrage refusé sans jeton, avec une adresse invalide ou un délai d'au plus 30 s ; désactivé, aucune vérification — couvre IAG-10-S3 — vérification : `FournisseurHeimdallTest#configurationIncompleteOuDangereuseRefuseeAuDemarrage`, `#desactiveNeVerifieRienEtRefuseToutAppel`
- [x] 2.3 `RefusAvantInference` (400, 401, 403, 413, 415, 422, 429, message de plus de 12 000 caractères) : quota rendu par `PasserelleIa.nonTransmis` ; autres issues comptées — couvre IAG-11-S1, IAG-11-S2 — vérification : `FournisseurHeimdallTest#refusAvantInferenceTypeParStatut`, `#autresStatutsSontDesPannesOrdinaires`, `PasserelleIaUnitaireTest#reservationRendueApresUnRefusAvantInference`
- [x] 2.4 Propriétés `argos.ia.heimdall.*` désactivées par défaut, réglées par `ARGOS_IA_HEIMDALL_*` (`application.properties`, `compose.yaml`, `.env.example`, guide ; Q-1) — couvre IAG-10-S3, IAG-12-S1 — vérification : `node scripts/verifier-configuration.mjs`, `RetourOllamaTest`
- [ ] 2.5 Reporter DC-1 (activité : choix du fournisseur et sort du quota) dans la fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md) sous le numéro `DF-IAG-n` libre ; inventaire de [`README`](/docs/specifications/README.md) complété — couvre IAG-10, IAG-11, IAG-12 — partie : Passerelle IA — vérification : `node scripts/verifier-docs.mjs` passe et le diagramme est rendu sans erreur par l'outil de validation Mermaid
- [ ] 2.6 Reporter DC-3 (séquence : résumé servi par HEIMDALL, refus et quota) dans la fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md) sous le numéro `DF-IAG-n` libre, à la suite de DF-IAG-3 ; inventaire de [`README`](/docs/specifications/README.md) complété — couvre IAG-10, IAG-11 — partie : Passerelle IA — vérification : `node scripts/verifier-docs.mjs` passe et le diagramme est rendu sans erreur par l'outil de validation Mermaid

## 3. Preuves T05, T10 et compatibilité (IAG-10 à IAG-12)

- [x] 3.1 T05 : faux HEIMDALL en panne ou en refus, bout en bout dans l'application — couvre IAG-11-S1, IAG-11-S2, IAG-11-S3 — vérification : `ParcoursHeimdallTest`
- [x] 3.2 T10 : configuration par défaut, HEIMDALL configuré mais désactivé, résumés servis par Ollama seul — couvre IAG-12-S1 — vérification : `RetourOllamaTest`
- [x] 3.3 Essai de compatibilité 2026-12-15 : passerelle HEIMDALL réelle (prototype `quarkus-gateway`, révision `777c898`) sur `127.0.0.1` avec un faux moteur Ollama, adaptateur d'ARGOS : succès, jeton invalide (401), moteur arrêté (503), passerelle arrêtée (connexion refusée) — couvre IAG-10-S1, IAG-11-S1, IAG-11-S2 — vérification : rapport de la session, hors dépôt

## 4. Documentation durable et décisions

- [x] 4.1 Fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md), registre [`README`](/docs/specifications/README.md) et guide [`synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md) — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 4.2 [BE-0052](../../../docs/architecture/adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md) `Proposé`, index des ADR, arc42 §3, §5, §8 et §9, diagramme D-12 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 4.3 Acceptation d'BE-0052 par le porteur (Q-1 répondue : variable `ARGOS_*` et ligne `compose.yaml`) — vérification : statut de l'ADR et proposal.md à jour

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement — vérification : `openspec validate fournisseur-heimdall --strict` réussit
- [x] 5.2 Contrôles du dépôt — vérification : `mvn -B -f argos-server/pom.xml clean verify`, `node .claude/scripts/verifier-changements.mjs` et `archgate check` sans erreur
- [ ] 5.3 Recette sur l'installation du porteur avec la vraie passerelle et un vrai modèle — vérification : recette consignée (hors de ce changement : H-10 du dépôt HEIMDALL)

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| IAG-10 | IAG-10-S1 | design.md D1, DC-1, DC-2, DC-3, DC-4 | 1.1, 1.2, 1.4, 2.1, 2.5, 2.6 | `aigateway/FournisseurModeleParTacheTest#heimdallActifNeSertQueLesTroisResumes` ; `aigateway/heimdall/FournisseurHeimdallTest#demandeAuFormatDeHeimdall` ; `aigateway/ParcoursHeimdallTest#lesTroisResumesPassentParHeimdall` | exécutés le 2026-12-15 ; essai avec la passerelle réelle le 2026-12-15 |
| IAG-10 | IAG-10-S2 | design.md D1, DC-1, DC-2 | 1.2, 2.5 | `aigateway/FournisseurModeleParTacheTest#heimdallActifNeSertQueLesTroisResumes` ; `aigateway/ParcoursHeimdallTest#lesAutresTachesRestentSurOllama` | exécutés le 2026-12-15 |
| IAG-10 | IAG-10-S3 | design.md D3 | 2.2, 2.4 | `aigateway/heimdall/FournisseurHeimdallTest#configurationIncompleteOuDangereuseRefuseeAuDemarrage` | exécuté le 2026-12-15 |
| IAG-11 | IAG-11-S1 | design.md D2, D4, DC-1, DC-3 | 2.1, 2.3, 2.5, 2.6, 3.1 | `aigateway/ParcoursHeimdallTest#t05MoteurIndisponibleDonneUneAbsenceSansRepli` ; `aigateway/heimdall/FournisseurHeimdallTest#aucuneRepetitionAutomatique` | exécutés le 2026-12-15 ; moteur arrêté essayé avec la passerelle réelle |
| IAG-11 | IAG-11-S2 | design.md D2, D5, DC-1, DC-3, DC-4 | 1.4, 2.3, 2.5, 2.6, 3.1 | `aigateway/ParcoursHeimdallTest#refusAvantInferenceRendLeQuota` ; `aigateway/PasserelleIaUnitaireTest#reservationRendueApresUnRefusAvantInference` | exécutés le 2026-12-15 ; jeton invalide essayé avec la passerelle réelle |
| IAG-11 | IAG-11-S3 | design.md D2 | 3.1 | `aigateway/heimdall/FournisseurHeimdallTest#niJetonNiTexteDansLesErreursEtLesJournaux` ; `aigateway/ParcoursHeimdallTest#niJetonNiTexteAuJournalPendantUnePanne` | exécutés le 2026-12-15 |
| IAG-12 | IAG-12-S1 | design.md D1, DC-1, DC-2 | 1.2, 2.4, 2.5, 3.2 | `aigateway/RetourOllamaTest` ; `aigateway/FournisseurModeleParTacheTest#retourArriereParLaSeuleActivation` | exécutés le 2026-12-15 |

## Workflow follow-up

- Basculer dans la fiche durable les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues, à l'acceptation d'BE-0052.
- Archiver le changement uniquement sur demande explicite du porteur (openspec archive fournisseur-heimdall).
- Après archivage, remplacer dans la fiche les liens vers /openspec/changes/fournisseur-heimdall/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs.
