# Tâches : joindre HEIMDALL depuis un conteneur et borner la lecture

## 1. Lecture bornée en durée (IAG-14)

- [x] 1.1 `LectureBornee.octets(flux, tailleMax, echeance)` et `LectureTropLongue` — couvre IAG-14-S1 — vérification : `LectureBorneeTest#uneLectureFigeeEstInterrompueALEcheanceEtLeFluxFerme`, `#uneEcheanceNulleOuNegativeEstDejaDepassee`, `#laTailleMaximaleResteRefuseeSousEcheance`
- [x] 1.2 `FournisseurHeimdall` et `FournisseurOllama` lisent sous le reste du délai de la demande — couvre IAG-14-S1 — vérification : `FournisseurHeimdallTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai`, `FournisseurOllamaTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai` (le premier échoue par dépassement de 30 s avec l'ancien appel)

## 2. Hôtes joints en clair (IAG-13)

- [x] 2.1 `argos.ia.heimdall.hotes-http`, validée au démarrage — couvre IAG-13-S1, IAG-13-S2, IAG-13-S3 — vérification : `FournisseurHeimdallTest#httpVersUnHoteDeclareAccepte`, `#httpVersUnHoteNonDeclareRefuse`, `#declarationTropLargeRefuseeAuDemarrage`, `#declarationIgnoreeTantQueHeimdallEstDesactive`
- [x] 2.2 `ARGOS_IA_HEIMDALL_HOTES_HTTP` dans `application.properties`, `compose.yaml`, `.env.example` et le guide de déploiement — vérification : `node scripts/verifier-configuration.mjs`

## 3. Caractérisation de la validation de sortie

- [x] 3.1 `ValidationSortieAvisHostilesTest` : sortie fidèle acceptée, anglais et copie rejetés, phrase injectée acceptée (limite constatée) — vérification : `ValidationSortieAvisHostilesTest`
- [x] 3.2 Rejet d'un résumé dont un lien est absent des entrées, motif `LIEN_INCONNU` — couvre IAG-15-S1, IAG-15-S2 — vérification : `ValidationSortieAvisHostilesTest#lienAjouteParLAvisRejete`, `#lienSansSchemaAjouteParLAvisRejete`, `#lienDeLAvisConservePasse`

## 4. Documentation durable et décisions

- [x] 4.1 Fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md), guide [`synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md), [BE-0052](../../../docs/architecture/adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md) (Proposé, texte mis à jour) et arc42 §8 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement — vérification : `openspec validate heimdall-reseau-interne --strict` réussit
- [ ] 5.2 Contrôles du dépôt — vérification : `mvn -B -f argos-server/pom.xml clean verify`, `node .claude/scripts/verifier-changements.mjs` et `archgate check` sans erreur
- [ ] 5.3 Essai avec HEIMDALL réel depuis un conteneur d'ARGOS (`host.docker.internal` puis `http://heimdall:8085`) et collecte avec HEIMDALL arrêté — vérification : recette consignée sur l'installation du porteur

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| IAG-13 | IAG-13-S1 | design.md D1 | 2.1 | `aigateway/heimdall/FournisseurHeimdallTest#httpVersUnHoteDeclareAccepte` | exécuté le 2026-12-15 |
| IAG-13 | IAG-13-S2 | design.md D1, D2 | 2.1 | `aigateway/heimdall/FournisseurHeimdallTest#httpVersUnHoteNonDeclareRefuse` | exécuté le 2026-12-15 |
| IAG-13 | IAG-13-S3 | design.md D1 | 2.1 | `aigateway/heimdall/FournisseurHeimdallTest#declarationTropLargeRefuseeAuDemarrage` | exécuté le 2026-12-15 |
| IAG-14 | IAG-14-S1 | design.md D3, D4, DC-1 | 1.1, 1.2 | `commun/http/LectureBorneeTest#uneLectureFigeeEstInterrompueALEcheanceEtLeFluxFerme` ; `aigateway/heimdall/FournisseurHeimdallTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai` ; `aigateway/ollama/FournisseurOllamaTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai` | exécutés le 2026-12-15 |
| IAG-15 | IAG-15-S1 | design.md D5 | 3.2 | `aigateway/ValidationSortieAvisHostilesTest#lienAjouteParLAvisRejete`, `#lienSansSchemaAjouteParLAvisRejete` | exécutés le 2026-12-15 |
| IAG-15 | IAG-15-S2 | design.md D5 | 3.2 | `aigateway/ValidationSortieAvisHostilesTest#lienDeLAvisConservePasse` | exécuté le 2026-12-15 |

## Workflow follow-up

- Basculer dans la fiche durable les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite du porteur (openspec archive heimdall-reseau-interne).
- Après archivage, remplacer dans la fiche les liens vers /openspec/changes/heimdall-reseau-interne/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs.
