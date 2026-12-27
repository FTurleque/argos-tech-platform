# Tâches : borner l'envoi et les liens des alertes

Partie touchée par toutes les tâches : « Alertes et diffusion » (`alerting`), tests sous `argos-server/src/test/java/io/argos/alerting/`. Aucun code de production n'est modifié. Constats : [revue du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md), section « alertes-digests ».

## 1. Préparation

- [x] 1.1 Vérifier que `ConsultationAlertes#remettre` porte la condition `etat = 'EN_ATTENTE'` et que son test passe — couvre ALR-07-S3, ALR-15 — vérification : lecture du code et `AlertesImpactsTraitesTest` vert
  - Preuve : condition présente dans `ConsultationAlertes#remettre` (pull request #397) ; `AlertesImpactsTraitesTest`, 7 tests verts.

## 2. Tentatives d'envoi et délais

- [x] 2.1 Écrire la classe de test `TentativesEnvoiTest`, sans surcharge de `argos.alerting.envoi.tentatives-max`, avec un canal de substitution en échec passager, sur le modèle d'`EnvoiAlertesEtapesTest#panneDansLeCanalJournaliseeCommeTelle` (application démarrée, base réelle) — couvre ALR-13-S1, ALR-13-S2, ALR-13-S3 — méthodes `alr13S1QuatriemeTentativeEnEchec`, `alr13S2CinquiemeTentativeEnEchec`, `alr13S3AucuneSixiemeTentative` ; chaque assertion « aucune tentative » est appariée à l'assertion du compte de tentatives et à un passage où la tentative a lieu — vérification : `mvn -B -f argos-server/pom.xml clean test -Dtest=TentativesEnvoiTest` passe.
  - Preuve : `TentativesEnvoiTest`, 7 tests verts, dont `alr13LaLimiteVautPourChaqueNatureDeMessage` (alerte, résumés, rappel, annonce) ; classe inscrite dans `argos-server/src/test/tests-docker.txt`.
- [x] 2.2 Dans la même classe, écrire les tests des délais — couvre ALR-14-S1, ALR-14-S2, ALR-14-S3 — méthodes `alr14S1EcheanceExacteApresLePremierEchec`, `alr14S2PassageAvantLEcheance`, `alr14S3DelaiDoubleAChaqueEchec` (passages une seconde avant puis à l'instant exact, pour 2, 4 et 8 minutes, l'instant étant passé à `EnvoiAlertes#traiterEnAttente`) — vérification : même commande.
  - Preuve : mêmes exécution et classe ; mutation des réglages : voir 6.4.
- [x] 2.3 Relire `EchecSmtpTest#alr06S2EnvoiRetenteMarqueEnEchecEtAlerteVisible` contre ALR-06-S2 réécrit (limite réglée à 3 par le profil du test, renvoi à ALR-13) et l'indiquer dans sa Javadoc — couvre ALR-06-S2 — vérification : le test passe, sans changement d'assertion.
  - Preuve : Javadoc de la classe `EchecSmtpTest` ; 1 test vert, assertions inchangées.

## 3. Alertes du poste et remise

- [x] 3.1 Remplacer le test unique du contrat du poste d'`AlertesTest` par quatre méthodes nommées par leur scénario, sans retirer aucune assertion : `alr06S3AlerteMiseADispositionDuPoste`, `alr06S4AlerteDUnAutreCompte`, `alr15S1RemiseConfirmee`, `alr15S4AlerteDUnAutreCompte` (celle-ci vérifie aussi que l'alerte d'`alice` reste `EN_ATTENTE`) — couvre ALR-06-S3, ALR-06-S4, ALR-15-S1, ALR-15-S4 — vérification : les quatre méthodes passent ; le nombre d'assertions n'a pas baissé.
  - Preuve : `AlertesTest`, 25 tests verts ; assertions reprises, quatre ajoutées (identifiant, nombre de projets, lecture par `alice`, état conservé).
- [x] 3.2 Écrire `alr15S2RemiseConfirmeeUneSecondeFois` dans `AlertesTest` (seconde confirmation : 200, `ENVOYEE`, date d'envoi égale à la première) et nommer `alr15S3AlerteDuCanalEmail` le test du refus d'une alerte e-mail, en y ajoutant l'assertion de l'état inchangé — couvre ALR-15-S2, ALR-15-S3 — vérification : les deux méthodes passent.
  - Preuve : `AlertesTest`, 25 tests verts ; l'alerte e-mail est mise `EN_ATTENTE` avant le refus, état qu'une remise acceptée à tort changerait.
- [x] 3.3 Nommer `alr07S3RemiseConfirmeeApresLAnnulation` le test de la remise d'une alerte annulée d'`AlertesImpactsTraitesTest` — couvre ALR-07-S3 — vérification : le test passe ; il échoue si la condition sur l'état est retirée de `ConsultationAlertes#remettre` (à constater une fois, puis rétablir).
  - Preuve : test vert ; condition retirée, il échoue ; condition rétablie (voir 6.4).
- [x] 3.4 Extraire la seconde moitié d'`AlertesImpactsTraitesTest#alr07S1ImpactEcarteAvantLaRemiseAuPoste` dans une méthode `alr07S4ImpactRouvert` (alerte annulée, impact rouvert, signal recorrélé : même alerte `EN_ATTENTE`, une seule alerte immédiate) — couvre ALR-07-S4 — vérification : les deux méthodes passent.
  - Preuve : les deux méthodes passent ; `alr07S4ImpactRouvert` compare aussi l'identifiant de l'alerte.

## 4. Résumé IA et liens

- [x] 4.1 Scinder `AlertesTest#qs10IaIndisponibleRefuseeOuTropLenteNeRetientPasLAlerte` : garder la méthode QS-10 et écrire `alr05S2ResumeIaIndisponibleOuTropLent` et `alr05S3ResumeIaRefuse`, qui vérifient l'état du résumé (`INDISPONIBLE`, `REFUSE`), l'envoi de l'alerte et la mention « Résumé IA non disponible. » de l'e-mail — couvre ALR-05-S2, ALR-05-S3 — vérification : les trois méthodes passent.
  - Preuve : `AlertesTest`, 25 tests verts ; la mention est cherchée dans l'e-mail de chaque avis.
- [x] 4.2 Garder le nom de `LiensIhmTest#reg14S1LienDUneFicheReglementaire` (il porte REG-14-S1) et citer ALR-09-S4 dans sa Javadoc ; nommer `alr09S5AdressePubliqueTermineeParUneBarreOblique` le test des barres obliques finales et y ajouter le cas d'une seule barre — couvre ALR-09-S4, ALR-09-S5 — vérification : `LiensIhmTest` passe ; `npm --prefix argos-ui test` passe (`argos-ui/tests/liens-alertes.test.mjs`, ALR-09-S3).
  - Preuve : `LiensIhmTest`, 4 tests verts ; `npm --prefix argos-ui test` : 517 tests `node:test` et 706 tests Vitest verts.

## 5. Documentation durable et décisions

- [x] 5.1 Mettre à jour la fiche `/docs/specifications/alertes-digests.md` : en-tête (ce changement, ALR-13 à ALR-15), règles métier (ALR-06, ALR-07, ALR-09, lignes nouvelles ALR-13 à ALR-15), retrait de la limite de cinq tentatives et des délais des « Interprétations » sans validation (décision du porteur du projet, 2026-12-24), plafond de 30 minutes consigné comme simple réglage (Q-2), questions Q-1 à Q-3 de la proposition avec leur réponse datée et Q-4 répondue le 2026-12-25, critères d'acceptation, traçabilité — couvre ALR-05 à ALR-07, ALR-09, ALR-13 à ALR-15 — vérification : `node scripts/verifier-docs.mjs` sans erreur.
  - Preuve : fiche à jour ; `node scripts/verifier-docs.mjs` sans erreur.
- [x] 5.2 Reporter DC-2 dans DF-ALR-2 (diagramme, tableau des transitions, retrait de la phrase « écrit `ENVOYEE` sans lire l'état de départ ») et DC-1 dans un nouveau DF-ALR-5 de la fiche ; ajouter DF-ALR-5 à l'inventaire des diagrammes de `/docs/specifications/README.md` — vérification : `node scripts/verifier-docs.mjs` sans erreur, rendu regardé.
  - Preuve : DF-ALR-2 et DF-ALR-5 dans la fiche, DF-ALR-5 à l'inventaire ; rendus par `mmdc` et regardés ; `node scripts/verifier-docs.mjs` sans erreur.
- [x] 5.3 Mettre à jour le registre `/docs/specifications/README.md` : ligne de la capacité `alertes-digests` et inventaire OpenSpec (changement actif) — vérification : `node scripts/verifier-docs.mjs` sans erreur (RI-5, RI-6, RI-10).
- [x] 5.4 Chercher « tentatives », « remise » et « lien » dans `docs/architecture/arc42/`, `docs/user/` et le glossaire, et corriger ce qui contredit ALR-13 à ALR-15 — vérification : `node scripts/verifier-docs.mjs` sans erreur.
  - Preuve : aucun écart : arc42 §6.1.1 dit « nouvelles tentatives bornées, puis EN_ECHEC », le glossaire dit qu'une alerte annulée n'est pas remise, `docs/user/` ne cite ni tentative d'envoi ni remise.
- [x] 5.5 Reporter dans la fiche les réponses du porteur aux questions Q-1 à Q-4 de la proposition (2026-12-24 : délais validés, plafond de 30 minutes simple réglage, limite de 5 pour tout e-mail ; 2026-12-25 : sources d'ALR-02 et d'ALR-03) — couvre ALR-13, ALR-14 — vérification : réponses datées dans la fiche.
  - Preuve : questions Q-7 à Q-10 de la fiche, réponses datées.

## 6. Vérifications d'intégration

- [x] 6.1 Valider le changement — vérification : `openspec validate borner-envoi-et-liens-des-alertes --strict` réussit
  - Preuve : « Change is valid ».
- [x] 6.2 Rejouer les contrôles ciblés des fichiers modifiés — vérification : `node scripts/verifier-docs.mjs`, `node scripts/verifier-configuration.mjs` et `node scripts/verifier-nommage.mjs` sans erreur ; les contrôles complets sont lancés sur la branche de campagne
  - Preuve : les trois scripts passent.
- [x] 6.3 Contrôler les ADR — vérification : `archgate check` sans violation
  - Preuve : aucune violation.
- [x] 6.4 Rejouer les classes touchées, leurs voisines d'envoi et les tests d'architecture après les renommages — vérification : `mvn -B -f argos-server/pom.xml clean test -Dtest=<classes touchées>`, décomptes de tests reportés ici, sautés compris ; la suite complète est rejouée sur la branche de campagne
  - Preuve : 187 tests, 0 échec, 0 sauté : `TentativesEnvoiTest` (7), `AlertesTest` (25), `AlertesImpactsTraitesTest` (7), `LiensIhmTest` (4), `EchecSmtpTest` (1), `RelaisMuetTest` (2), `EnvoiAlertesTest` (1), `EnvoiAlertesEtapesTest` (2), `CanalEmailTest` (6), `AdresseVerifieeTest` (5) et `io.argos.architecture`. Mutations constatées puis rétablies : sans la condition sur l'état, `alr07S3…` échoue ; avec une limite de 6, `alr13S2…`, `alr13S3…` et le test des natures échouent ; avec un délai initial de 61 s, les tests d'ALR-14 échouent.

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ALR-05 | ALR-05-S1 | inchangé | aucune | `AlertesTest#alr05S1PlafondIaAtteintAlerteEnvoyeeSansResume` | passe |
| ALR-05 | ALR-05-S2 | design.md D4 | 4.1 | méthode `alr05S2ResumeIaIndisponibleOuTropLent` d'`AlertesTest` | passe |
| ALR-05 | ALR-05-S3 | design.md D4 | 4.1 | méthode `alr05S3ResumeIaRefuse` d'`AlertesTest` | passe |
| ALR-06 | ALR-06-S1 | inchangé | aucune | `AlertesTest#alr01S1EtAlr06S1FailleCritiqueSurUnProjetSuiviEnvoyeeParEmail` | passe |
| ALR-06 | ALR-06-S2 | design.md D1 ; DC-2 | 2.3 | `EchecSmtpTest#alr06S2EnvoiRetenteMarqueEnEchecEtAlerteVisible` | passe |
| ALR-06 | ALR-06-S3 | DC-1 | 3.1 | méthode `alr06S3AlerteMiseADispositionDuPoste` d'`AlertesTest` | passe |
| ALR-06 | ALR-06-S4 | DC-1 | 3.1 | méthode `alr06S4AlerteDUnAutreCompte` d'`AlertesTest` | passe |
| ALR-07 | ALR-07-S1 | inchangé | aucune | `AlertesImpactsTraitesTest#alr07S1ImpactEcarteAvantLaRemiseAuPoste`, `AlertesImpactsTraitesTest#alr07S1AlerteEmailEnAttenteNonEnvoyee` | passe |
| ALR-07 | ALR-07-S2 | inchangé | aucune | `AlertesImpactsTraitesTest#alr07S2ResumeSansImpactResolu` | passe |
| ALR-07 | ALR-07-S3 | DC-1, DC-2 ; design.md D4 | 1.1, 3.3 | méthode `alr07S3RemiseConfirmeeApresLAnnulation` d'`AlertesImpactsTraitesTest` | passe |
| ALR-07 | ALR-07-S4 | DC-2 | 3.4 | méthode `alr07S4ImpactRouvert` d'`AlertesImpactsTraitesTest` | passe |
| ALR-09 | ALR-09-S1 | inchangé | aucune | `LiensIhmTest#alr09S1LienDUnSignal` | passe |
| ALR-09 | ALR-09-S2 | inchangé | aucune | `LiensIhmTest#alr09S2LiensDuRadarEtDesOpportunites` | passe |
| ALR-09 | ALR-09-S3 | inchangé | 4.2 | `argos-ui/tests/liens-alertes.test.mjs` | passe |
| ALR-09 | ALR-09-S4 | design.md D3 | 4.2 | `LiensIhmTest#reg14S1LienDUneFicheReglementaire` | passe |
| ALR-09 | ALR-09-S5 | design.md D3 | 4.2 | `LiensIhmTest#alr09S5AdressePubliqueTermineeParUneBarreOblique` | passe |
| ALR-13 | ALR-13-S1 | DC-2 ; design.md D1 | 2.1 | classe `TentativesEnvoiTest`, méthode `alr13S1QuatriemeTentativeEnEchec` | passe |
| ALR-13 | ALR-13-S2 | DC-2 ; design.md D1 | 2.1 | classe `TentativesEnvoiTest`, méthode `alr13S2CinquiemeTentativeEnEchec` | passe |
| ALR-13 | ALR-13-S3 | DC-2 ; design.md D1 | 2.1 | classe `TentativesEnvoiTest`, méthode `alr13S3AucuneSixiemeTentative` | passe |
| ALR-14 | ALR-14-S1 | design.md D2, « Règles de décision » | 2.2 | classe `TentativesEnvoiTest`, méthode `alr14S1EcheanceExacteApresLePremierEchec` | passe |
| ALR-14 | ALR-14-S2 | design.md D2, « Règles de décision » | 2.2 | classe `TentativesEnvoiTest`, méthode `alr14S2PassageAvantLEcheance` | passe |
| ALR-14 | ALR-14-S3 | design.md D2, « Règles de décision » | 2.2 | classe `TentativesEnvoiTest`, méthode `alr14S3DelaiDoubleAChaqueEchec` | passe |
| ALR-15 | ALR-15-S1 | DC-1, DC-2 | 3.1 | méthode `alr15S1RemiseConfirmee` d'`AlertesTest` | passe |
| ALR-15 | ALR-15-S2 | DC-1, DC-2 | 3.2 | méthode `alr15S2RemiseConfirmeeUneSecondeFois` d'`AlertesTest` | passe |
| ALR-15 | ALR-15-S3 | DC-1 | 3.2 | `AlertesTest#alr15S3AlerteDuCanalEmail` | passe |
| ALR-15 | ALR-15-S4 | DC-1 | 3.1 | méthode `alr15S4AlerteDUnAutreCompte` d'`AlertesTest` | passe |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive borner-envoi-et-liens-des-alertes).
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/archive/2026-12-27-borner-envoi-et-liens-des-alertes/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
