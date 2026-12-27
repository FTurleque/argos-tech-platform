# Tâches : inscrire les quotas et les refus de la passerelle IA

Partie touchée par toutes les tâches : Passerelle IA. Les tests sont sous `argos-server/src/test/java/io/argos/`. Aucune tâche ne modifie le code de production : un test qui échoue révèle un écart, à consigner et à traiter par le skill `corriger-bug`, jamais en affaiblissant le test. Constats : revue du 2026-12-24, section « passerelle-ia » (aucun identifiant AUD). Les classes hors conteneur partagent leurs doublures par `aigateway/MontagePasserelleIa`.

## 1. Tests des scénarios nouveaux

- [x] 1.1 Écrire `iag01S2RefusTraceSansJeton` dans `aigateway/PasserelleIaRefusTest` : pour un refus de classe, de secret, de plafond et de quota, une ligne du journal porte la tâche, la version du prompt, l'issue, zéro jeton et un coût nul, et le fournisseur n'a reçu aucune requête ; assertion positive appariée : une demande servie laisse une ligne `PRODUIT` avec ses jetons — couvre IAG-01-S2 — vérification : tâche 4.4 — preuve : test passé
- [x] 1.2 Limiter `aigateway/PasserelleIaUnitaireTest#iag02S1DonneeConfidentielleRefuseeSansEnvoiEtJournalisee` à la classe CONFIDENTIAL ; la partie RESTRICTED devient `iag02S3DonneeRestreinteRefuseeSansQuota`, et `iag02S4DonneeInterneTransmise` prouve qu'une entrée INTERNAL parvient au fournisseur, dans `aigateway/PasserelleIaDonneesTest` — couvre IAG-02-S3, IAG-02-S4 — vérification : tâche 4.4 — preuve : trois tests passés
- [x] 1.3 Écrire `iag03S2CentiemeAppelDeLEspaceAccorde` et `iag03S4MilliemeAppelDeLInstanceAccorde` dans `aigateway/PasserelleIaTest` (base réelle, modèle simulé) : compteur à 99 puis à 999, appel transmis, compteur à la limite, demande suivante refusée, compteur inchangé — couvre IAG-03-S2, IAG-03-S4 — vérification : tâche 4.4 — preuve : deux tests passés
- [x] 1.4 Nommer `aigateway/PasserelleIaUnitaireTest#iag03S3PlafondDeLInstanceAtteintRefuseToutAppel` et `aigateway/PasserelleIaTest#iag03S5ReservationRefuseeAnnuleLIncrementDeLInstance`, sans retirer d'assertion — couvre IAG-03-S3, IAG-03-S5 — vérification : tâche 4.4 — preuve : deux tests passés
- [x] 1.5 Écrire `iag04S2SortieConformeRendueEtTracee` dans `aigateway/PasserelleIaUnitaireTest` : champ « resume » rendu, issue `PRODUIT`, ligne au journal — couvre IAG-04-S2 — vérification : tâche 4.4 — preuve : test passé
- [x] 1.6 Scinder le test de l'extrait sans IA de `chain/ParcoursIaTest` en `iag05S2ExtraitSansIaNonMarque` et `iag18S2VingtEtUniemeAppelDuCompteRefuse` ; la seconde ajoute que le compteur du compte reste à 20, et qu'à 19 la même demande est servie — couvre IAG-05-S2, IAG-18-S2 — vérification : tâche 4.4 — preuve : deux tests passés
- [x] 1.7 Nommer le test de la file pleine `aigateway/ProductionResumesTest#iag06S6FilePleineFaitsSeulsSansTrace` et le compléter : fil de production retenu par un verrou observé comme atteint (`testsupport/FilRetenu`), file remplie, compteur `argos_ia_resumes_total` sous `FILE_PLEINE` augmenté, aucune ligne `ia_appel` pour la clé refusée, la même clé redemandée ensuite est produite ; assertion positive appariée : chaque clé acceptée laisse sa ligne ; `api/veille/ResumesVeilleTest#iag06S6FilePleineFaitsAffichesPuisResumeRedemande` le prouve sur la page — couvre IAG-06-S6 — vérification : tâche 4.4 — preuve : deux tests passés
- [x] 1.8 Nommer `aigateway/PasserelleIaUnitaireTest#iag07S4BorneNulleOuNegativeRefuseeAuDemarrage` (zéro et moins un, borne globale et borne d'une tâche) et écrire `iag07S3BorneDUnJetonAdmise` (borne globale puis borne d'une tâche à 1) — couvre IAG-07-S3, IAG-07-S4 — vérification : tâche 4.4 — preuve : deux tests passés
- [x] 1.9 Scinder le test des secrets et du masquage en `iag16S1JetonDeForgeRefuseSansEnvoiNiQuota` (avec l'assertion qu'aucune réservation n'est faite) et `iag17S1AdresseElectroniqueMasqueeEtComptee`, dans `aigateway/PasserelleIaDonneesTest` ; y écrire `iag16S2IdentifiantsPublicsTransmisInchanges` et `iag17S2EntreeSansDonneePersonnelleTransmiseTelleQuelle` ; nommer `aigateway/FiltreDonneesTest#iag16S2IdentifiantsPublicsConserves` — couvre IAG-16-S1, IAG-16-S2, IAG-17-S1, IAG-17-S2 — vérification : tâche 4.4 — preuve : cinq tests passés
- [x] 1.10 Écrire `iag18S1VingtiemeAppelDuCompteAccorde` dans `aigateway/PasserelleIaTest` (compteur à 19, appel transmis, compteur à 20, puis refus `QUOTA_COMPTE`) et nommer `aigateway/PasserelleIaUnitaireTest#iag18S3AutreCompteServiQuandUnCompteEstEpuise` — couvre IAG-18-S1, IAG-18-S3 — vérification : tâche 4.4 — preuve : deux tests passés
- [x] 1.11 Dans `aigateway/ProductionResumesTest`, écrire `iag19S1CinquantiemeResumeDeLEspaceProduit` (compteur à 49, résumé conservé, compteur à 50, suivant refusé) et `iag19S4SousBudgetDUnAutreEspaceIntact` ; nommer `iag19S2SousBudgetDesResumesDeVeilleNePriveAucuneAutreTache` et `iag19S3SousBudgetDesElementsSansEspaceRefuseCommePlafondDeLInstance` — couvre IAG-19-S1 à IAG-19-S4 — vérification : tâche 4.4 — preuve : quatre tests passés
- [x] 1.12 Relire que les tests des scénarios précisés passent sans retouche : `aigateway/PasserelleIaUnitaireTest#iag03S1QuotaDEspaceEpuiseRefuseSansAppel`, `aigateway/ProductionResumesTest#iag06S2DemandeRendueSansAttendreLeModele`, `aigateway/PasserelleIaUnitaireTest#iag07S1BorneDeSortieTransmiseEtRemplacableParTache`, `#iag08S2ConsignesDesResumesImposentLeFrancaisSansRecommandationAjoutee` — couvre IAG-03-S1, IAG-06-S2, IAG-07-S1, IAG-08-S2 — vérification : tâche 4.4 — preuve : quatre tests passés, sans retouche
- [x] 1.13 Écrire `iag01S3DemandeRefuseeSansLigneAuJournal` dans `aigateway/PasserelleIaRefusTest` : IA désactivée, refus `DESACTIVEE` ; compteurs de quota illisibles (réservation qui lève `ErreurBase`), refus `INDISPONIBLE` ; dans les deux cas aucune ligne au journal et aucune requête au fournisseur ; assertion positive appariée : une demande servie par la même passerelle laisse sa ligne `PRODUIT` — couvre IAG-01-S3 — vérification : tâche 4.4 — preuve : test passé
- [x] 1.14 Nommer `aigateway/ProductionResumesTest#iag01S4ResumeDeVeilleDemandeIaDesactiveeTraceUneFois`, sans retirer d'assertion, et y vérifier zéro jeton et un coût nul — couvre IAG-01-S4 — vérification : tâche 4.4 — preuve : test passé
- [x] 1.15 Écrire dans `aigateway/LangueSortieTest` les méthodes `iag08S4ResumeDeSixMotsSansMarqueDeFrancaisRefuse`, `iag08S5ResumeDeCinqMotsSansMarqueDeFrancaisAdmis`, `iag08S6ResumeDeSixMotsAvecUneMarqueDeFrancaisAdmis`, `iag08S7TroisMarqueursAnglaisRefuses` (3 anglais et 2 français refusé, 3 et 3 admis) et `iag08S8DeuxMarqueursAnglaisAdmis`, avec des textes dont le compte de mots et de marqueurs est écrit dans le test ; `aigateway/PasserelleIaUnitaireTest#iag08S4AS8SeuilsDeLangueAppliquesParLaPasserelle` vérifie le motif `LANGUE` et les textes admis — couvre IAG-08-S4 à IAG-08-S8 — vérification : tâche 4.4 — preuve : six tests passés

## 2. Documentation durable

- [x] 2.1 Fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md), en-tête : citer ce changement comme changement en cours (IAG-16 à IAG-19, IAG-01 à IAG-08 modifiées), un changement par ligne — couvre RI-10 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 2.2 Registre [`README`](/docs/specifications/README.md) : ligne de la capacité `passerelle-ia` ; l'inventaire OpenSpec est tenu à l'archivage — couvre RI-5, RI-6 — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : la ligne cite ce changement et ses exigences, relue
- [x] 2.3 Fiche, « Règles métier » : une ligne par exigence IAG-16 à IAG-19 avec sa décision ; la règle d'IAG-03 ne cite pas le quota par compte, celle d'IAG-06 renvoie à IAG-19 pour le sous-budget ; noms de tests à jour — couvre IAG-03, IAG-16 à IAG-19 — vérification : `node scripts/verifier-docs.mjs` sans erreur (ancres de méthode) — preuve : aucune erreur
- [x] 2.4 Fiche, « Critères d'acceptation » et « Interprétations » : scénarios IAG-01-S2 à IAG-19-S4 de ce changement ; le quota par compte est une exigence, plus une interprétation — couvre IAG-18 — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : aucune erreur
- [x] 2.5 Fiche, « Écarts constatés » : consigner l'issue `QUOTA_ESPACE` du sous-budget ; « Règles métier » : refus sans ligne au journal des appels (IAG-01-S3, IAG-01-S4), IAG-02 « modèle, local ou distant », seuils de langue validés (IAG-08-S4 à IAG-08-S8), chacun avec la décision du porteur du projet, 2026-12-24 — couvre IAG-01, IAG-02, IAG-07, IAG-08, IAG-19 — vérification : `node scripts/verifier-docs.mjs` sans erreur — preuve : aucune erreur
- [x] 2.6 Reporter DC-1 (activité : quel compteur refuse une réservation) dans la fiche sous le numéro DF-IAG-5, avec son tableau des limites, et compléter l'inventaire des diagrammes du [`README`](/docs/specifications/README.md) — couvre IAG-03, IAG-18, IAG-19 — vérification : `node scripts/verifier-docs.mjs` sans erreur et diagramme rendu — preuve : rendu par `mmdc`, image relue

## 3. Décisions et preuve d'IAG-07-S5

- [x] 3.1 Reporter dans la fiche les réponses du porteur à Q-1 à Q-4 (2026-12-24) et le motif de rejet d'IAG-07-S5, `COUPEE_A_LA_BORNE` (Q-5, proposal.md) — couvre IAG-01, IAG-02, IAG-07, IAG-08 — vérification : réponses datées dans la fiche — preuve : fiche, « Questions ouvertes »
- [x] 3.2 Prouver IAG-07-S5, dont le rejet est déjà dans le code (`aigateway/ollama/FournisseurOllama.java`, `aigateway/PasserelleIa.java`) : une sortie que le fournisseur signale arrêtée à la borne (`done_reason` « length ») est rejetée `SORTIE_INVALIDE` même quand son JSON est complet et conforme — couvre IAG-07-S5 — vérification : tâche 4.4
  - [x] `aigateway/PasserelleIaUnitaireTest#iag07S5SortieCompleteArreteeALaBorneRejetee` relu contre le scénario : issue `SORTIE_INVALIDE`, jetons journalisés, aucun champ rendu, même sortie sans signal rendue `PRODUIT` ; ajoutés : borne portée par la demande, résumé rendu sans le signal, aucune mention au rejet, une ligne par demande
  - [x] `aigateway/ollama/FournisseurOllamaTest#iag07S2SortieCoupeeALaBorneRendueTelleQuelleEtSignalee` et `#iag07S2ArretALaBorneSignaleMemeAvecUnJsonComplet` prouvent que le signal est transmis
  - [x] signal de HEIMDALL examiné : `aigateway/heimdall/FournisseurHeimdall.java` n'en transmet aucun, consigné dans la fiche (« Écarts constatés »)
  - [x] règle métier d'IAG-07 à jour dans la fiche

## 4. Vérifications d'intégration

- [x] 4.1 Valider le changement — vérification : `openspec validate inscrire-quotas-et-refus-de-la-passerelle-ia --strict` réussit — preuve : réussi
- [x] 4.2 Rejouer les contrôles ciblés des fichiers modifiés — vérification : `node scripts/verifier-docs.mjs`, `node scripts/verifier-configuration.mjs`, `node scripts/verifier-nommage.mjs` et tests d'architecture sans échec — preuve : les trois scripts sans erreur ; 127 tests d'architecture passés
- [x] 4.3 Contrôler les ADR — vérification : `archgate check` sans violation, en notant le nombre de règles exécutées — preuve : 7 règles exécutées, 7 passées
- [x] 4.4 Rejouer les classes de test touchées — vérification : `mvn -B -f argos-server/pom.xml clean test -Dtest=<classes touchées>`, décomptes de tests et de tests sautés notés ici ; la suite complète est rejouée sur la branche de campagne — preuve : 248 tests passés, aucun sauté : 121 dans les 11 classes de la passerelle, du parcours et de la page, 127 tests d'architecture

## Matrice de traçabilité

« passé » : test exécuté pour ce changement (tâche 4.4).

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| IAG-01 | IAG-01-S2 | design.md, Contexte technique | 1.1 | `aigateway/PasserelleIaRefusTest#iag01S2RefusTraceSansJeton` | passé |
| IAG-01 | IAG-01-S3 | design.md D4 | 1.13 | `aigateway/PasserelleIaRefusTest#iag01S3DemandeRefuseeSansLigneAuJournal` | passé |
| IAG-01 | IAG-01-S4 | design.md D4 | 1.14 | `aigateway/ProductionResumesTest#iag01S4ResumeDeVeilleDemandeIaDesactiveeTraceUneFois` | passé |
| IAG-02 | IAG-02-S3 | design.md D3 | 1.2 | `aigateway/PasserelleIaDonneesTest#iag02S3DonneeRestreinteRefuseeSansQuota` | passé |
| IAG-02 | IAG-02-S4 | design.md D3 | 1.2 | `aigateway/PasserelleIaDonneesTest#iag02S4DonneeInterneTransmise` | passé |
| IAG-03 | IAG-03-S1 | design.md DC-1 | 1.12 | `aigateway/PasserelleIaUnitaireTest#iag03S1QuotaDEspaceEpuiseRefuseSansAppel` | passé |
| IAG-03 | IAG-03-S2 | design.md DC-1 | 1.3 | `aigateway/PasserelleIaTest#iag03S2CentiemeAppelDeLEspaceAccorde` | passé |
| IAG-03 | IAG-03-S3 | design.md DC-1 | 1.3, 1.4 | `aigateway/PasserelleIaUnitaireTest#iag03S3PlafondDeLInstanceAtteintRefuseToutAppel` ; compteur : `aigateway/PasserelleIaTest#iag03S4MilliemeAppelDeLInstanceAccorde` | passé |
| IAG-03 | IAG-03-S4 | design.md DC-1 | 1.3 | `aigateway/PasserelleIaTest#iag03S4MilliemeAppelDeLInstanceAccorde` | passé |
| IAG-03 | IAG-03-S5 | design.md DC-1, INV-2 | 1.4 | `aigateway/PasserelleIaTest#iag03S5ReservationRefuseeAnnuleLIncrementDeLInstance` | passé |
| IAG-04 | IAG-04-S2 | design.md, Contexte technique | 1.5 | `aigateway/PasserelleIaUnitaireTest#iag04S2SortieConformeRendueEtTracee` | passé |
| IAG-05 | IAG-05-S2 | design.md, Contrats d'interface | 1.6 | `chain/ParcoursIaTest#iag05S2ExtraitSansIaNonMarque` | passé |
| IAG-06 | IAG-06-S2 | design.md, Contexte technique | 1.12 | `aigateway/ProductionResumesTest#iag06S2DemandeRendueSansAttendreLeModele` | passé |
| IAG-06 | IAG-06-S6 | design.md, Contexte technique | 1.7 | `aigateway/ProductionResumesTest#iag06S6FilePleineFaitsSeulsSansTrace` ; `api/veille/ResumesVeilleTest#iag06S6FilePleineFaitsAffichesPuisResumeRedemande` | passé |
| IAG-07 | IAG-07-S1 | design.md, Contexte technique | 1.12 | `aigateway/PasserelleIaUnitaireTest#iag07S1BorneDeSortieTransmiseEtRemplacableParTache` | passé |
| IAG-07 | IAG-07-S3 | design.md, Contexte technique | 1.8 | `aigateway/PasserelleIaUnitaireTest#iag07S3BorneDUnJetonAdmise` | passé |
| IAG-07 | IAG-07-S4 | design.md, Contexte technique | 1.8 | `aigateway/PasserelleIaUnitaireTest#iag07S4BorneNulleOuNegativeRefuseeAuDemarrage` | passé |
| IAG-07 | IAG-07-S5 | design.md D5 | 3.2 | `aigateway/PasserelleIaUnitaireTest#iag07S5SortieCompleteArreteeALaBorneRejetee` ; `aigateway/ollama/FournisseurOllamaTest#iag07S2ArretALaBorneSignaleMemeAvecUnJsonComplet` | passé |
| IAG-08 | IAG-08-S2 | design.md D4 | 1.12 | `aigateway/PasserelleIaUnitaireTest#iag08S2ConsignesDesResumesImposentLeFrancaisSansRecommandationAjoutee` | passé |
| IAG-08 | IAG-08-S4 | design.md D4 | 1.15 | `aigateway/LangueSortieTest#iag08S4ResumeDeSixMotsSansMarqueDeFrancaisRefuse` ; `aigateway/PasserelleIaUnitaireTest#iag08S4AS8SeuilsDeLangueAppliquesParLaPasserelle` | passé |
| IAG-08 | IAG-08-S5 | design.md D4 | 1.15 | `aigateway/LangueSortieTest#iag08S5ResumeDeCinqMotsSansMarqueDeFrancaisAdmis` | passé |
| IAG-08 | IAG-08-S6 | design.md D4 | 1.15 | `aigateway/LangueSortieTest#iag08S6ResumeDeSixMotsAvecUneMarqueDeFrancaisAdmis` | passé |
| IAG-08 | IAG-08-S7 | design.md D4 | 1.15 | `aigateway/LangueSortieTest#iag08S7TroisMarqueursAnglaisRefuses` | passé |
| IAG-08 | IAG-08-S8 | design.md D4 | 1.15 | `aigateway/LangueSortieTest#iag08S8DeuxMarqueursAnglaisAdmis` | passé |
| IAG-16 | IAG-16-S1 | design.md, Sécurité et isolation | 1.9 | `aigateway/PasserelleIaDonneesTest#iag16S1JetonDeForgeRefuseSansEnvoiNiQuota` ; `aigateway/FiltreDonneesTest#secretsEtJetonsSontRefuses` | passé |
| IAG-16 | IAG-16-S2 | design.md, Sécurité et isolation | 1.9 | `aigateway/PasserelleIaDonneesTest#iag16S2IdentifiantsPublicsTransmisInchanges` ; `aigateway/FiltreDonneesTest#iag16S2IdentifiantsPublicsConserves` | passé |
| IAG-17 | IAG-17-S1 | design.md, Sécurité et isolation | 1.9 | `aigateway/PasserelleIaDonneesTest#iag17S1AdresseElectroniqueMasqueeEtComptee` ; `aigateway/FiltreDonneesTest#donneesPersonnellesMasquees` | passé |
| IAG-17 | IAG-17-S2 | design.md, Sécurité et isolation | 1.9 | `aigateway/PasserelleIaDonneesTest#iag17S2EntreeSansDonneePersonnelleTransmiseTelleQuelle` | passé |
| IAG-18 | IAG-18-S1 | design.md DC-1, D1 | 1.10 | `aigateway/PasserelleIaTest#iag18S1VingtiemeAppelDuCompteAccorde` | passé |
| IAG-18 | IAG-18-S2 | design.md DC-1, D1 | 1.6 | `chain/ParcoursIaTest#iag18S2VingtEtUniemeAppelDuCompteRefuse` | passé |
| IAG-18 | IAG-18-S3 | design.md DC-1, D1 | 1.10 | `aigateway/PasserelleIaUnitaireTest#iag18S3AutreCompteServiQuandUnCompteEstEpuise` | passé |
| IAG-19 | IAG-19-S1 | design.md DC-1, D2 | 1.11 | `aigateway/ProductionResumesTest#iag19S1CinquantiemeResumeDeLEspaceProduit` | passé |
| IAG-19 | IAG-19-S2 | design.md DC-1, D2, INV-3 | 1.11 | `aigateway/ProductionResumesTest#iag19S2SousBudgetDesResumesDeVeilleNePriveAucuneAutreTache` | passé |
| IAG-19 | IAG-19-S3 | design.md DC-1, D2 | 1.11 | `aigateway/ProductionResumesTest#iag19S3SousBudgetDesElementsSansEspaceRefuseCommePlafondDeLInstance`, `#sousBudgetSansEspaceEpuiseNeDifferePasLaClePourUnEspace` | passé |
| IAG-19 | IAG-19-S4 | design.md DC-1, D2 | 1.11 | `aigateway/ProductionResumesTest#iag19S4SousBudgetDUnAutreEspaceIntact` | passé |

Les scénarios IAG-01-S1, IAG-02-S1, IAG-02-S2, IAG-04-S1, IAG-05-S1, IAG-06-S1, IAG-06-S3 à IAG-06-S5, IAG-07-S2, IAG-08-S1 et IAG-08-S3 sont recopiés sans changement : leurs preuves restent celles de la fiche.

## Workflow follow-up

- Archiver le changement uniquement sur demande explicite du porteur, après revue (`openspec archive inscrire-quotas-et-refus-de-la-passerelle-ia`).
- Après archivage, remplacer dans la fiche et le registre les liens vers `/openspec/changes/archive/2026-12-27-inscrire-quotas-et-refus-de-la-passerelle-ia/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
