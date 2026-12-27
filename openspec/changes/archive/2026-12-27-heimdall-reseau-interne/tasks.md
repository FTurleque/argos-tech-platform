# Tâches : joindre HEIMDALL depuis un conteneur et borner la lecture

## 1. Lecture bornée en durée (IAG-14)

- [x] 1.1 `LectureBornee.octets(flux, tailleMax, echeance)` et `LectureTropLongue` — couvre IAG-14-S1 — vérification : `LectureBorneeTest#uneLectureFigeeEstInterrompueALEcheanceEtLeFluxFerme`, `#uneEcheanceNulleOuNegativeEstDejaDepassee`, `#laTailleMaximaleResteRefuseeSousEcheance`
- [x] 1.2 `FournisseurHeimdall` et `FournisseurOllama` lisent sous le reste du délai de la demande — couvre IAG-14-S1 — vérification : `FournisseurHeimdallTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai`, `FournisseurOllamaTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai` (le premier échoue par dépassement de 30 s avec l'ancien appel)
- [x] 1.3 Reporter DC-3 (séquence : corps figé après les en-têtes) dans la fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md) sous DF-IAG-8, avec les trois échecs de DC-1 en tableau ; inventaire de [`README`](/docs/specifications/README.md) complété — couvre IAG-14 — parties : Passerelle IA, Socle du serveur — vérification : `node scripts/verifier-docs.mjs` sans erreur, diagramme rendu par Mermaid CLI et image relue
- [x] 1.4 Reporter DC-2 dans D-29 ([arc42 §8.8](/docs/architecture/arc42/08-concepts-transverses.md)) : dépendance de `FournisseurHeimdall` et de `FournisseurOllama` vers `LectureBornee` ; ligne D-29 de l'inventaire [`README`](/docs/architecture/diagrams/README.md) complétée — couvre IAG-14 — parties : Passerelle IA, Socle du serveur — vérification : `node scripts/verifier-docs.mjs` sans erreur, diagramme rendu par Mermaid CLI et image relue

## 2. Hôtes joints en clair (IAG-13)

- [x] 2.1 `argos.ia.heimdall.hotes-http`, validée au démarrage — couvre IAG-13-S1, IAG-13-S2, IAG-13-S3 — vérification : `FournisseurHeimdallTest#httpVersUnHoteDeclareAccepte`, `#httpVersUnHoteNonDeclareRefuse`, `#declarationTropLargeRefuseeAuDemarrage`, `#declarationIgnoreeTantQueHeimdallEstDesactive`, `#adresseReseauEnUnSeulNombreRefuseeEnHttp` (échoue avec l'ancien motif, comme les nombres seuls ajoutés à `#declarationTropLargeRefuseeAuDemarrage`), `#nomDeServiceAvecDesChiffresAccepte`
- [x] 2.2 `ARGOS_IA_HEIMDALL_HOTES_HTTP` dans `application.properties`, `compose.yaml`, `.env.example` et le guide de déploiement — vérification : `node scripts/verifier-configuration.mjs`
- [x] 2.3 Reporter DC-4 (activité : conditions du démarrage avec HEIMDALL actif) dans la fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md) sous DF-IAG-9 ; inventaire de [`README`](/docs/specifications/README.md) complété — couvre IAG-13 — partie : Passerelle IA — vérification : `node scripts/verifier-docs.mjs` sans erreur, diagramme rendu par Mermaid CLI et image relue
- [x] 2.4 Reporter DC-5 dans D-11.4, [`d-11-deploiement-cible.md`](/docs/architecture/diagrams/d-11-deploiement-cible.md) : les deux adresses par lesquelles le conteneur `argos` joint HEIMDALL, en cible ; ligne D-11 de l'inventaire [`README`](/docs/architecture/diagrams/README.md) complétée — couvre IAG-13 — partie : Exploitation et livraison — vérification : `node scripts/verifier-docs.mjs` sans erreur, D-11.2 et D-11.4 rendus par Mermaid CLI et images relues

## 3. Caractérisation de la validation de sortie

- [x] 3.1 `ValidationSortieAvisHostilesTest` : sortie fidèle acceptée, anglais et copie rejetés, phrase injectée acceptée (limite constatée) — vérification : `ValidationSortieAvisHostilesTest`
- [x] 3.2 Rejet d'un résumé dont un lien est absent des entrées, motif `LIEN_INCONNU` — couvre IAG-15-S1, IAG-15-S2 — vérification : `ValidationSortieAvisHostilesTest#lienAjouteParLAvisRejete`, `#lienSansSchemaAjouteParLAvisRejete`, `#lienDeLAvisConservePasse`, `#lienPartielOuProlongeRejete` (échoue avec l'ancienne recherche par sous-chaîne), `#lienEntierDeLAvisPasseQuelleQueSoitSaPonctuation`, `#lienSansSchemaDeLAvisReconnu`

## 4. Documentation durable et décisions

- [x] 4.1 Fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md), guide [`synology-et-pc.md`](/docs/user/deploiement/synology-et-pc.md), [BE-0052](../../../docs/architecture/adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md) (Accepté, texte mis à jour) et arc42 §8 — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement — vérification : `openspec validate heimdall-reseau-interne --strict` réussit
- [x] 5.2 Contrôles ciblés — vérification, le 2026-12-27 : `mvn -B -f argos-server/pom.xml clean test -Dtest=<classes>` réussit, 334 tests sans échec ni test ignoré (`LectureBorneeTest` 13 ; les 14 classes de tests d'`aigateway` 154, dont `FournisseurHeimdallTest` 25, `FournisseurOllamaTest` 7, `ValidationSortieAvisHostilesTest` 11, `ParcoursHeimdallTest` 8, `PasserelleIaUnitaireTest` 36 ; `ResumesVeilleTest` 10, `ParcoursIaTest` 7, `VeilleReglementaireTest` 18, `SuggestionsRadarTest` 5 ; les 25 classes de tests d'architecture 127) ; `openspec validate --strict`, `verifier-docs`, `verifier-configuration`, `verifier-nommage` et `archgate check` sans erreur

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| IAG-13 | IAG-13-S1 | design.md D1, DC-4, DC-5 | 2.1, 2.3, 2.4 | `aigateway/heimdall/FournisseurHeimdallTest#httpVersUnHoteDeclareAccepte` ; le jeton ne part qu'à l'adresse réglée : `#demandeAuFormatDeHeimdall`, `#redirectionJamaisSuivie` | exécutés le 2026-12-27 |
| IAG-13 | IAG-13-S2 | design.md D1, D2, DC-4 | 2.1, 2.3 | `aigateway/heimdall/FournisseurHeimdallTest#httpVersUnHoteNonDeclareRefuse` | exécuté le 2026-12-27 |
| IAG-13 | IAG-13-S3 | design.md D1, DC-4 | 2.1, 2.3 | `aigateway/heimdall/FournisseurHeimdallTest#declarationTropLargeRefuseeAuDemarrage`, `#adresseReseauEnUnSeulNombreRefuseeEnHttp` | exécutés le 2026-12-27 |
| IAG-14 | IAG-14-S1 | design.md D3, D4, DC-1, DC-2, DC-3 | 1.1, 1.2, 1.3, 1.4 | `commun/http/LectureBorneeTest#uneLectureFigeeEstInterrompueALEcheanceEtLeFluxFerme` ; `aigateway/heimdall/FournisseurHeimdallTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai` ; `aigateway/ollama/FournisseurOllamaTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai` ; quota compté : `aigateway/PasserelleIaUnitaireTest#fournisseurIndisponibleOuTropLentDonneUnRefusSansException` | exécutés le 2026-12-27 |
| IAG-15 | IAG-15-S1 | design.md D5 | 3.2 | `aigateway/ValidationSortieAvisHostilesTest#lienAjouteParLAvisRejete`, `#lienSansSchemaAjouteParLAvisRejete`, `#lienPartielOuProlongeRejete` | exécutés le 2026-12-27 |
| IAG-15 | IAG-15-S2 | design.md D5 | 3.2 | `aigateway/ValidationSortieAvisHostilesTest#lienDeLAvisConservePasse`, `#lienEntierDeLAvisPasseQuelleQueSoitSaPonctuation` | exécutés le 2026-12-27 |

## Workflow follow-up

- IAG-13 à IAG-15 sont en [EXIGENCE] dans le delta et la fiche.
- Recette avec HEIMDALL réel sur l'installation du porteur : tâche 2.4 de [`recetter-deploiement-nas-et-postes`](/openspec/changes/recetter-deploiement-nas-et-postes/tasks.md), non faite.
- Archiver le changement uniquement sur demande explicite du porteur (openspec archive heimdall-reseau-interne).
- Après archivage, remplacer dans la fiche les liens vers /openspec/changes/archive/2026-12-27-heimdall-reseau-interne/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs.
