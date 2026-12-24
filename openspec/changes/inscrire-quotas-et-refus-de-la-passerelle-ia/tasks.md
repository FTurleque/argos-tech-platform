# Tâches : inscrire les quotas et les refus de la passerelle IA

Partie touchée par toutes les tâches : Passerelle IA. Les tests sont sous `argos-server/src/test/java/io/argos/`. Seule la tâche 3.2 modifie le code de production : ailleurs, un test qui échoue révèle un écart, à consigner dans la fiche et à traiter par le skill `corriger-bug`, jamais en affaiblissant le test. Constats : revue du 2026-12-24, section « passerelle-ia » (aucun identifiant AUD).

## 1. Tests des scénarios nouveaux

- [ ] 1.1 Écrire `iag01S2RefusTraceSansJeton` dans `aigateway/PasserelleIaUnitaireTest` : pour un refus de classe, de secret, de plafond et de quota, une ligne du journal porte la tâche, la version du prompt, l'issue, zéro jeton et un coût nul, et le fournisseur n'a reçu aucune requête ; assertion positive appariée : une demande servie laisse une ligne `PRODUIT` avec ses jetons — couvre IAG-01-S2 — vérification : `mvn -f argos-server/pom.xml clean test -Dtest=PasserelleIaUnitaireTest`
- [ ] 1.2 Scinder `aigateway/PasserelleIaUnitaireTest#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee` : la partie RESTRICTED devient `iag02S3DonneeRestreinteRefuseeSansQuota` ; écrire `iag02S4DonneeInterneTransmise` (une entrée INTERNAL parvient au fournisseur) — couvre IAG-02-S3, IAG-02-S4 — vérification : même commande que 1.1
- [ ] 1.3 Écrire `iag03S2CentiemeAppelDeLEspaceAccorde` et `iag03S4MilliemeAppelDeLInstanceAccorde` dans `aigateway/PasserelleIaTest` (base réelle, comme `#restitutionRetireUnAppelAChaquePortee`) : compteur à 99 puis à 999, réservation accordée, compteur à la limite, réservation suivante refusée — couvre IAG-03-S2, IAG-03-S4 — vérification : `mvn -f argos-server/pom.xml clean test -Dtest=PasserelleIaTest`
- [ ] 1.4 Renommer `aigateway/PasserelleIaUnitaireTest#plafondDeLInstanceAtteintRefuseToutAppel` en `iag03S3PlafondDeLInstanceAtteintRefuseToutAppel` et `aigateway/PasserelleIaTest#iag03S1ReservationRefuseeAnnuleLIncrementDeLInstance` en `iag03S5ReservationRefuseeAnnuleLIncrementDeLInstance`, sans retirer d'assertion — couvre IAG-03-S3, IAG-03-S5 — vérification : les deux classes passent
- [ ] 1.5 Écrire `iag04S2SortieConformeRendueEtTracee` dans `aigateway/PasserelleIaUnitaireTest` : champ « resume » rendu, issue `PRODUIT`, ligne au journal — couvre IAG-04-S2 — vérification : même commande que 1.1
- [ ] 1.6 Scinder `chain/ParcoursIaTest#resumeIaDUneActualiteSansIaOuAuDelaDuQuotaDuCompte` en `iag05S2ExtraitSansIaNonMarque` et `iag18S2VingtEtUniemeAppelDuCompteRefuse` ; ajouter à la seconde que le compteur du compte reste à 20 — couvre IAG-05-S2, IAG-18-S2 — vérification : `ParcoursIaTest` passe
- [ ] 1.7 Renommer `aigateway/ProductionResumesTest#filePleineRefuseSansBloquerLAppelant` en `iag06S6FilePleineFaitsSeulsSansTrace` et le compléter : compteur `argos_ia_resumes_total` sous `FILE_PLEINE` augmenté, aucune ligne `ia_appel` pour une clé refusée, la même clé redemandée ensuite est acceptée ; assertion positive appariée : une clé acceptée laisse sa ligne — couvre IAG-06-S6 — vérification : `ProductionResumesTest` passe
- [ ] 1.8 Renommer `aigateway/PasserelleIaUnitaireTest#iag07S1BorneNonPositiveRefuseeAuDemarrage` en `iag07S4BorneNulleOuNegativeRefuseeAuDemarrage` et écrire `iag07S3BorneDUnJetonAdmise` (borne globale puis borne d'une tâche à 1) — couvre IAG-07-S3, IAG-07-S4 — vérification : même commande que 1.1
- [ ] 1.9 Scinder `aigateway/PasserelleIaUnitaireTest#secretsRefusesEtDonneesPersonnellesMasquees` en `iag16S1JetonDeForgeRefuseSansEnvoiNiQuota` (avec l'assertion qu'aucune réservation n'est faite) et `iag17S1AdresseElectroniqueMasqueeEtComptee` ; écrire `iag17S2EntreeSansDonneePersonnelleTransmiseTelleQuelle` ; renommer `aigateway/FiltreDonneesTest#identifiantsPublicsConserves` en `iag16S2IdentifiantsPublicsConserves` — couvre IAG-16-S1, IAG-16-S2, IAG-17-S1, IAG-17-S2 — vérification : `PasserelleIaUnitaireTest` et `FiltreDonneesTest` passent
- [ ] 1.10 Écrire `iag18S1VingtiemeAppelDuCompteAccorde` dans `aigateway/PasserelleIaTest` (compteur à 19, accordé, puis refusé `QUOTA_COMPTE`) et renommer `aigateway/PasserelleIaUnitaireTest#quotaDuCompteDemandeurEpuiseRefuseSansAppel` en `iag18S3AutreCompteServiQuandUnCompteEstEpuise` — couvre IAG-18-S1, IAG-18-S3 — vérification : les deux classes passent
- [ ] 1.11 Dans `aigateway/ProductionResumesTest`, écrire `iag19S1CinquantiemeResumeDeLEspaceProduit` (compteur à 49, résumé conservé, compteur à 50) et `iag19S4SousBudgetDUnAutreEspaceIntact` ; renommer `#sousBudgetDesResumesDeVeilleNePriveAucuneAutreTache` en `iag19S2…` et `#sousBudgetDesElementsSansEspaceRefuseCommePlafondDeLInstance` en `iag19S3…`, en gardant leur suffixe — couvre IAG-19-S1 à IAG-19-S4 — vérification : `ProductionResumesTest` passe
- [ ] 1.12 Relire que les tests des scénarios précisés passent sans retouche : `aigateway/PasserelleIaUnitaireTest#iag03S1QuotaDEspaceEpuiseRefuseSansAppel`, `aigateway/ProductionResumesTest#iag06S2DemandeRendueSansAttendreLeModele`, `aigateway/PasserelleIaUnitaireTest#iag07S1BorneDeSortieTransmiseEtRemplacableParTache`, `#iag08S2ConsignesDesResumesImposentLeFrancaisSansRecommandationAjoutee` — couvre IAG-03-S1, IAG-06-S2, IAG-07-S1, IAG-08-S2 — vérification : les deux classes passent, décomptes de tests notés ici, sautés compris
- [ ] 1.13 Écrire `iag01S3DemandeRefuseeSansLigneAuJournal` dans `aigateway/PasserelleIaUnitaireTest` : IA désactivée, refus `DESACTIVEE` ; compteurs de quota illisibles (réservation qui lève `ErreurBase`), refus `INDISPONIBLE` ; dans les deux cas aucune ligne au journal et aucune requête au fournisseur ; assertion positive appariée : une demande servie par la même passerelle laisse sa ligne `PRODUIT` — couvre IAG-01-S3 — vérification : même commande que 1.1
- [ ] 1.14 Renommer `aigateway/ProductionResumesTest#iaDesactiveeTraceeUneFoisParCleDansLeJournal` en `iag01S4ResumeDeVeilleDemandeIaDesactiveeTraceUneFois`, sans retirer d'assertion — couvre IAG-01-S4 — vérification : `ProductionResumesTest` passe
- [ ] 1.15 Écrire dans `aigateway/LangueSortieTest` les méthodes `iag08S4ResumeDeSixMotsSansMarqueDeFrancaisRefuse`, `iag08S5ResumeDeCinqMotsSansMarqueDeFrancaisAdmis`, `iag08S6ResumeDeSixMotsAvecUneMarqueDeFrancaisAdmis`, `iag08S7TroisMarqueursAnglaisRefuses` (3 anglais et 2 français refusé, 3 et 3 admis) et `iag08S8DeuxMarqueursAnglaisAdmis`, avec des textes dont le compte de mots et de marqueurs est écrit dans le test ; ajouter dans `aigateway/PasserelleIaUnitaireTest` l'assertion du motif `LANGUE` pour le texte d'IAG-08-S4 — couvre IAG-08-S4 à IAG-08-S8 — vérification : `mvn -f argos-server/pom.xml clean test -Dtest=LangueSortieTest+PasserelleIaUnitaireTest`

## 2. Documentation durable

- [x] 2.1 Fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md), en-tête : citer ce changement comme changement en cours (IAG-16 à IAG-19, IAG-01 à IAG-08 modifiées) — couvre RI-10 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.2 Registre [`README`](/docs/specifications/README.md) : ligne de la capacité `passerelle-ia` et inventaire OpenSpec — couvre RI-5, RI-6 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.3 Fiche, « Règles métier » : une ligne par exigence IAG-16 à IAG-19 avec la décision du porteur du 2026-12-24 ; la règle d'IAG-03 ne cite plus le quota par compte, celle d'IAG-06 renvoie à IAG-19 pour le sous-budget ; noms de tests mis à jour partout où la tâche 1 les change — couvre IAG-03, IAG-16 à IAG-19 — vérification : `node scripts/verifier-docs.mjs` sans erreur (ancres de méthode)
- [ ] 2.4 Fiche, « Critères d'acceptation » et « Interprétations » : scénarios IAG-01-S2 à IAG-19-S4 de ce changement ; le quota par compte passe d'interprétation à exigence — couvre IAG-18 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.5 Fiche, « Écarts constatés » : consigner la sortie complète arrêtée à la borne, diffusée par le code (défaut, IAG-07-S5, jusqu'à la tâche 3.2) et l'issue `QUOTA_ESPACE` du sous-budget ; « Règles métier » : refus sans ligne au journal des appels (IAG-01-S3, IAG-01-S4), IAG-02 « modèle, local ou distant », seuils de langue validés (IAG-08-S4 à IAG-08-S8), chacun avec la décision du porteur du projet, 2026-12-24 — couvre IAG-01, IAG-02, IAG-07, IAG-08, IAG-19 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [ ] 2.6 Reporter DC-1 (activité : quel compteur refuse une réservation) dans la fiche sous le numéro `DF-IAG-n` libre, avec son tableau des limites, et compléter l'inventaire des diagrammes du [`README`](/docs/specifications/README.md) — couvre IAG-03, IAG-18, IAG-19 — vérification : `node scripts/verifier-docs.mjs` sans erreur et diagramme rendu sans erreur par l'outil de validation Mermaid

## 3. Décisions et défaut à corriger

- [ ] 3.1 Reporter dans la fiche les réponses du porteur à Q-1 à Q-4 (2026-12-24) et lui poser Q-5 (motif de rejet d'IAG-07-S5) — couvre IAG-01, IAG-02, IAG-07, IAG-08 — vérification : réponses datées dans la fiche
  - [ ] réponse du porteur à Q-5 reçue
  - [ ] fiche mise à jour, `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.2 Corriger le défaut d'IAG-07-S5 par le skill `corriger-bug` (Passerelle IA ; `aigateway/ollama/FournisseurOllama.java`, validation de `aigateway/PasserelleIa.java`) : une sortie que le fournisseur signale arrêtée à la borne (`done_reason` « length ») est rejetée `SORTIE_INVALIDE` même quand son JSON est complet et conforme ; examiner le même signal dans `aigateway/heimdall/FournisseurHeimdall.java` ; si `FournisseurModele.Reponse` reçoit un composant, reprendre ses quatre constructeurs (design.md D5) et relire D-29 — couvre IAG-07-S5 — vérification : `mvn -f argos-server/pom.xml clean test -Dtest=PasserelleIaUnitaireTest+FournisseurOllamaTest`
  - [ ] test de reproduction écrit et constaté en échec avant le correctif : méthode `iag07S5SortieCompleteArreteeALaBorneRejetee` dans `aigateway/PasserelleIaUnitaireTest` (sortie complète signalée arrêtée : issue `SORTIE_INVALIDE`, jetons journalisés, aucun champ rendu ; assertion positive appariée : la même sortie sans signal est rendue `PRODUIT`)
  - [x] correctif écrit, test vert ; `aigateway/ollama/FournisseurOllamaTest#iag07S2SortieCoupeeALaBorneRendueTelleQuelleEtSignalee` prouve que le signal est transmis, `aigateway/PasserelleIaUnitaireTest#iag07S2SortieCoupeeALaBorneRejeteeMemeAvecUnJsonComplet` que la sortie est rejetée
  - [ ] écart retiré de la fiche (« Écarts constatés »), règle métier d'IAG-07 mise à jour

## 4. Vérifications d'intégration

- [ ] 4.1 Valider le changement — vérification : `openspec validate inscrire-quotas-et-refus-de-la-passerelle-ia --strict` réussit
- [ ] 4.2 Rejouer les contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` sans échec
- [ ] 4.3 Contrôler les ADR — vérification : `archgate check` sans violation, en notant le nombre de règles exécutées
- [ ] 4.4 Construction complète du serveur — vérification : `mvn -B -f argos-server/pom.xml clean verify`
  - [ ] en local, commande, commit, date et décomptes de tests notés
  - [ ] en CI, sur la pull request

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| IAG-01 | IAG-01-S2 | design.md, Contexte technique | 1.1 | `aigateway/PasserelleIaUnitaireTest`, `iag01S2RefusTraceSansJeton` | à écrire |
| IAG-01 | IAG-01-S3 | design.md D4 | 1.13 | `aigateway/PasserelleIaUnitaireTest`, `iag01S3DemandeRefuseeSansLigneAuJournal` | à écrire |
| IAG-01 | IAG-01-S4 | design.md D4 | 1.14 | `aigateway/ProductionResumesTest#iaDesactiveeTraceeUneFoisParCleDansLeJournal` | à renommer, non rejoué |
| IAG-02 | IAG-02-S3 | design.md D3 | 1.2 | `aigateway/PasserelleIaUnitaireTest#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee` | à scinder, non rejoué |
| IAG-02 | IAG-02-S4 | design.md D3 | 1.2 | `aigateway/PasserelleIaUnitaireTest`, `iag02S4DonneeInterneTransmise` | à écrire |
| IAG-03 | IAG-03-S1 | design.md DC-1 | 1.12 | `aigateway/PasserelleIaUnitaireTest#iag03S1QuotaDEspaceEpuiseRefuseSansAppel` | écrit, non rejoué |
| IAG-03 | IAG-03-S2 | design.md DC-1 | 1.3 | `aigateway/PasserelleIaTest`, `iag03S2CentiemeAppelDeLEspaceAccorde` | à écrire |
| IAG-03 | IAG-03-S3 | design.md DC-1 | 1.4 | `aigateway/PasserelleIaUnitaireTest#plafondDeLInstanceAtteintRefuseToutAppel` | à renommer, non rejoué |
| IAG-03 | IAG-03-S4 | design.md DC-1 | 1.3 | `aigateway/PasserelleIaTest`, `iag03S4MilliemeAppelDeLInstanceAccorde` | à écrire |
| IAG-03 | IAG-03-S5 | design.md DC-1, INV-2 | 1.4 | `aigateway/PasserelleIaTest#iag03S1ReservationRefuseeAnnuleLIncrementDeLInstance` | à renommer, non rejoué |
| IAG-04 | IAG-04-S2 | design.md, Contexte technique | 1.5 | `aigateway/PasserelleIaUnitaireTest`, `iag04S2SortieConformeRendueEtTracee` | à écrire |
| IAG-05 | IAG-05-S2 | design.md, Contrats d'interface | 1.6 | `chain/ParcoursIaTest#resumeIaDUneActualiteSansIaOuAuDelaDuQuotaDuCompte` | à scinder, non rejoué |
| IAG-06 | IAG-06-S2 | design.md, Contexte technique | 1.12 | `aigateway/ProductionResumesTest#iag06S2DemandeRendueSansAttendreLeModele` | écrit, non rejoué |
| IAG-06 | IAG-06-S6 | design.md, Contexte technique | 1.7 | `aigateway/ProductionResumesTest#filePleineRefuseSansBloquerLAppelant` | à renommer et compléter |
| IAG-07 | IAG-07-S1 | design.md, Contexte technique | 1.12 | `aigateway/PasserelleIaUnitaireTest#iag07S1BorneDeSortieTransmiseEtRemplacableParTache` | écrit, non rejoué |
| IAG-07 | IAG-07-S3 | design.md, Contexte technique | 1.8 | `aigateway/PasserelleIaUnitaireTest`, `iag07S3BorneDUnJetonAdmise` | à écrire |
| IAG-07 | IAG-07-S4 | design.md, Contexte technique | 1.8 | `aigateway/PasserelleIaUnitaireTest#iag07S1BorneNonPositiveRefuseeAuDemarrage` | à renommer, non rejoué |
| IAG-07 | IAG-07-S5 | design.md D5 | 3.2 | `aigateway/PasserelleIaUnitaireTest`, `iag07S5SortieCompleteArreteeALaBorneRejetee` | à écrire ; correctif non écrit |
| IAG-08 | IAG-08-S2 | design.md D4 | 1.12 | `aigateway/PasserelleIaUnitaireTest#iag08S2ConsignesDesResumesImposentLeFrancaisSansRecommandationAjoutee` | écrit, non rejoué |
| IAG-08 | IAG-08-S4 | design.md D4 | 1.15 | `aigateway/LangueSortieTest`, `iag08S4ResumeDeSixMotsSansMarqueDeFrancaisRefuse` | à écrire |
| IAG-08 | IAG-08-S5 | design.md D4 | 1.15 | `aigateway/LangueSortieTest`, `iag08S5ResumeDeCinqMotsSansMarqueDeFrancaisAdmis` | à écrire |
| IAG-08 | IAG-08-S6 | design.md D4 | 1.15 | `aigateway/LangueSortieTest`, `iag08S6ResumeDeSixMotsAvecUneMarqueDeFrancaisAdmis` | à écrire |
| IAG-08 | IAG-08-S7 | design.md D4 | 1.15 | `aigateway/LangueSortieTest`, `iag08S7TroisMarqueursAnglaisRefuses` | à écrire |
| IAG-08 | IAG-08-S8 | design.md D4 | 1.15 | `aigateway/LangueSortieTest`, `iag08S8DeuxMarqueursAnglaisAdmis` | à écrire |
| IAG-16 | IAG-16-S1 | design.md, Sécurité et isolation | 1.9 | `aigateway/PasserelleIaUnitaireTest#secretsRefusesEtDonneesPersonnellesMasquees` ; `aigateway/FiltreDonneesTest#secretsEtJetonsSontRefuses` | à scinder, non rejoué |
| IAG-16 | IAG-16-S2 | design.md, Sécurité et isolation | 1.9 | `aigateway/FiltreDonneesTest#identifiantsPublicsConserves` | à renommer, non rejoué |
| IAG-17 | IAG-17-S1 | design.md, Sécurité et isolation | 1.9 | `aigateway/PasserelleIaUnitaireTest#secretsRefusesEtDonneesPersonnellesMasquees` ; `aigateway/FiltreDonneesTest#donneesPersonnellesMasquees` | à scinder, non rejoué |
| IAG-17 | IAG-17-S2 | design.md, Sécurité et isolation | 1.9 | `aigateway/PasserelleIaUnitaireTest`, `iag17S2EntreeSansDonneePersonnelleTransmiseTelleQuelle` | à écrire |
| IAG-18 | IAG-18-S1 | design.md DC-1, D1 | 1.10 | `aigateway/PasserelleIaTest`, `iag18S1VingtiemeAppelDuCompteAccorde` | à écrire |
| IAG-18 | IAG-18-S2 | design.md DC-1, D1 | 1.6 | `chain/ParcoursIaTest#resumeIaDUneActualiteSansIaOuAuDelaDuQuotaDuCompte` | à scinder, non rejoué |
| IAG-18 | IAG-18-S3 | design.md DC-1, D1 | 1.10 | `aigateway/PasserelleIaUnitaireTest#quotaDuCompteDemandeurEpuiseRefuseSansAppel` | à renommer, non rejoué |
| IAG-19 | IAG-19-S1 | design.md DC-1, D2 | 1.11 | `aigateway/ProductionResumesTest`, `iag19S1CinquantiemeResumeDeLEspaceProduit` | à écrire |
| IAG-19 | IAG-19-S2 | design.md DC-1, D2, INV-3 | 1.11 | `aigateway/ProductionResumesTest#sousBudgetDesResumesDeVeilleNePriveAucuneAutreTache` | à renommer, non rejoué |
| IAG-19 | IAG-19-S3 | design.md DC-1, D2 | 1.11 | `aigateway/ProductionResumesTest#sousBudgetDesElementsSansEspaceRefuseCommePlafondDeLInstance`, `#sousBudgetSansEspaceEpuiseNeDifferePasLaClePourUnEspace` | à renommer, non rejoué |
| IAG-19 | IAG-19-S4 | design.md DC-1, D2 | 1.11 | `aigateway/ProductionResumesTest`, `iag19S4SousBudgetDUnAutreEspaceIntact` | à écrire |

Les scénarios IAG-01-S1, IAG-02-S1, IAG-02-S2, IAG-04-S1, IAG-05-S1, IAG-06-S1, IAG-06-S3 à IAG-06-S5, IAG-07-S2, IAG-08-S1 et IAG-08-S3 sont recopiés sans changement : leurs preuves restent celles de la fiche.

## Workflow follow-up

- Basculer dans la fiche les statuts de ce changement selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite du porteur, après revue (`openspec archive inscrire-quotas-et-refus-de-la-passerelle-ia`).
- Après archivage, remplacer dans la fiche et le registre les liens vers `/openspec/changes/inscrire-quotas-et-refus-de-la-passerelle-ia/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
