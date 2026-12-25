# Tâches : borner l'envoi et les liens des alertes

Partie touchée par toutes les tâches : « Alertes et diffusion » (`alerting`), tests sous `argos-server/src/test/java/io/argos/alerting/`. Aucun code de production n'est modifié. Constats : [revue du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md), section « alertes-digests ».

## 1. Préparation

- [ ] 1.1 Vérifier que la branche `fix/remise-alerte-annulee` est fusionnée dans `main` et présente dans la branche de travail — couvre ALR-07-S3, ALR-15 — vérification : `git merge-base --is-ancestor origin/fix/remise-alerte-annulee HEAD` réussit, et `ConsultationAlertes#remettre` porte la condition `etat = 'EN_ATTENTE'`. Sinon, s'arrêter : les tâches 3.3 et 3.4 n'ont pas de preuve possible.

## 2. Tentatives d'envoi et délais

- [ ] 2.1 Écrire la classe de test `TentativesEnvoiTest` (à créer dans `argos-server/src/test/java/io/argos/alerting/`), sans surcharge de `argos.alerting.envoi.tentatives-max`, avec un canal de substitution en échec passager, sur le modèle d'`EnvoiAlertesEtapesTest#panneDansLeCanalJournaliseeCommeTelle` (application démarrée, base réelle) — couvre ALR-13-S1, ALR-13-S2, ALR-13-S3 — méthodes `alr13S1QuatriemeTentativeEnEchec`, `alr13S2CinquiemeTentativeEnEchec`, `alr13S3AucuneSixiemeTentative` ; chaque assertion « aucune tentative » est appariée à l'assertion du compte de tentatives et à un passage où la tentative a lieu — vérification : `mvn -B -f argos-server/pom.xml clean verify -Dit.test=TentativesEnvoiTest` passe.
- [ ] 2.2 Dans la même classe, écrire les tests des délais — couvre ALR-14-S1, ALR-14-S2, ALR-14-S3 — méthodes `alr14S1EcheanceExacteApresLePremierEchec`, `alr14S2PassageAvantLEcheance`, `alr14S3DelaiDoubleAChaqueEchec` (passages une seconde avant puis à l'instant exact, pour 2, 4 et 8 minutes, l'instant étant passé à `EnvoiAlertes#traiterEnAttente`) — vérification : même commande.
- [ ] 2.3 Relire `EchecSmtpTest#alr06S2EnvoiRetenteMarqueEnEchecEtAlerteVisible` contre ALR-06-S2 réécrit (limite réglée à 3 par le profil du test, renvoi à ALR-13) et l'indiquer dans sa Javadoc — couvre ALR-06-S2 — vérification : le test passe, sans changement d'assertion.

## 3. Alertes du poste et remise

- [ ] 3.1 Scinder `AlertesTest#contratDuClientDesktopListeRemiseEtCloisonnement` en quatre méthodes nommées par leur scénario, sans retirer aucune assertion : `alr06S3AlerteMiseADispositionDuPoste`, `alr06S4AlerteDUnAutreCompte`, `alr15S1RemiseConfirmee`, `alr15S4AlerteDUnAutreCompte` (ajouter à celle-ci l'assertion que l'alerte d'`alice` reste `EN_ATTENTE`) — couvre ALR-06-S3, ALR-06-S4, ALR-15-S1, ALR-15-S4 — vérification : les quatre méthodes passent ; le nombre d'assertions n'a pas baissé.
- [ ] 3.2 Écrire `alr15S2RemiseConfirmeeUneSecondeFois` dans `AlertesTest` (seconde confirmation : 200, `ENVOYEE`, date d'envoi égale à la première) et renommer `AlertesTest#remiseRefuseePourUneAlerteEmail` en `alr15S3AlerteDuCanalEmail`, en y ajoutant l'assertion de l'état inchangé — couvre ALR-15-S2, ALR-15-S3 — vérification : les deux méthodes passent.
- [ ] 3.3 Renommer en `alr07S3RemiseConfirmeeApresLAnnulation` la méthode `alr07S1RemiseDemandeePourUneAlerteAnnuleeLaLaisseAnnulee` d'`AlertesImpactsTraitesTest`, livrée par `fix/remise-alerte-annulee` — couvre ALR-07-S3 — vérification : le test passe ; il échoue si la condition sur l'état est retirée de `ConsultationAlertes#remettre` (à constater une fois, puis rétablir).
- [ ] 3.4 Extraire la seconde moitié d'`AlertesImpactsTraitesTest#alr07S1ImpactEcarteAvantLaRemiseAuPoste` dans une méthode `alr07S4ImpactRouvert` (alerte annulée, impact rouvert, signal recorrélé : même alerte `EN_ATTENTE`, une seule alerte immédiate) — couvre ALR-07-S4 — vérification : les deux méthodes passent.

## 4. Résumé IA et liens

- [ ] 4.1 Scinder `AlertesTest#qs10IaIndisponibleRefuseeOuTropLenteNeRetientPasLAlerte` : garder la méthode QS-10 et écrire `alr05S2ResumeIaIndisponibleOuTropLent` et `alr05S3ResumeIaRefuse`, qui vérifient l'état du résumé (`INDISPONIBLE`, `REFUSE`), l'envoi de l'alerte et la mention « Résumé IA non disponible. » de l'e-mail — couvre ALR-05-S2, ALR-05-S3 — vérification : les trois méthodes passent.
- [ ] 4.2 Garder le nom de `LiensIhmTest#reg14S1LienDUneFicheReglementaire` (il porte REG-14-S1) et citer ALR-09-S4 dans sa Javadoc ; renommer `LiensIhmTest#lesBarresObliquesFinalesDeLAdresseSontRetirees` en `alr09S5AdressePubliqueTermineeParUneBarreOblique` — couvre ALR-09-S4, ALR-09-S5 — vérification : `LiensIhmTest` passe ; `npm --prefix argos-ui test` passe (`argos-ui/tests/liens-alertes.test.mjs`, ALR-09-S3).

## 5. Documentation durable et décisions

- [ ] 5.1 Mettre à jour la fiche `/docs/specifications/alertes-digests.md` : en-tête (ce changement, ALR-13 à ALR-15), règles métier (ALR-06, ALR-07, ALR-09, lignes nouvelles ALR-13 à ALR-15), retrait de la limite de cinq tentatives et des délais des « Interprétations » sans validation (décision du porteur du projet, 2026-12-24), plafond de 30 minutes consigné comme simple réglage (Q-2), questions Q-1 à Q-3 de la proposition avec leur réponse datée et Q-4 ouverte, critères d'acceptation, traçabilité — couvre ALR-05 à ALR-07, ALR-09, ALR-13 à ALR-15 — vérification : `node scripts/verifier-docs.mjs` sans erreur.
- [ ] 5.2 Reporter DC-2 dans DF-ALR-2 (diagramme, tableau des transitions, retrait de la phrase « écrit `ENVOYEE` sans lire l'état de départ ») et DC-1 dans un nouveau DF-ALR-5 de la fiche ; ajouter DF-ALR-5 à l'inventaire des diagrammes de `/docs/specifications/README.md` — vérification : `node scripts/verifier-docs.mjs` sans erreur, rendu regardé.
- [x] 5.3 Mettre à jour le registre `/docs/specifications/README.md` : ligne de la capacité `alertes-digests` et inventaire OpenSpec (changement actif) — vérification : `node scripts/verifier-docs.mjs` sans erreur (RI-5, RI-6, RI-10).
- [ ] 5.4 Chercher « tentatives », « remise » et « lien » dans `docs/architecture/arc42/`, `docs/user/` et le glossaire, et corriger ce qui contredit ALR-13 à ALR-15 ; aucun écart relevé à la rédaction (arc42 §6.1.1 dit « nouvelles tentatives bornées, puis EN_ECHEC ») — vérification : `node scripts/verifier-docs.mjs` sans erreur.
- [ ] 5.5 Reporter dans la fiche les réponses du porteur aux questions Q-1 à Q-4 de la proposition (2026-12-24 : délais validés, plafond de 30 minutes simple réglage, limite de 5 pour tout e-mail ; 2026-12-25 : sources d'ALR-02 et d'ALR-03) — couvre ALR-13, ALR-14 — vérification : réponses datées dans la fiche.

## 6. Vérifications d'intégration

- [ ] 6.1 Valider le changement — vérification : `openspec validate borner-envoi-et-liens-des-alertes --strict` réussit
- [ ] 6.2 Rejouer les contrôles des fichiers modifiés — vérification : `node .claude/scripts/verifier-changements.mjs` sans échec
- [ ] 6.3 Contrôler les ADR — vérification : `archgate check` sans violation
- [ ] 6.4 Rejouer le module `alerting` entier après les renommages (agent, en local) — vérification : `mvn -B -f argos-server/pom.xml clean verify`, décomptes de tests reportés ici, sautés compris
- [ ] 6.5 Même contrôle par l'intégration continue — vérification : CI verte sur la pull request

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ALR-05 | ALR-05-S1 | inchangé | aucune | `AlertesTest#alr05S1PlafondIaAtteintAlerteEnvoyeeSansResume` | écrit ; non exécuté pour ce changement |
| ALR-05 | ALR-05-S2 | design.md D4 | 4.1 | méthode `alr05S2ResumeIaIndisponibleOuTropLent` d'`AlertesTest` | à écrire |
| ALR-05 | ALR-05-S3 | design.md D4 | 4.1 | méthode `alr05S3ResumeIaRefuse` d'`AlertesTest` | à écrire |
| ALR-06 | ALR-06-S1 | inchangé | aucune | `AlertesTest#alr01S1EtAlr06S1FailleCritiqueSurUnProjetSuiviEnvoyeeParEmail` | écrit ; non exécuté pour ce changement |
| ALR-06 | ALR-06-S2 | design.md D1 ; DC-2 | 2.3 | `EchecSmtpTest#alr06S2EnvoiRetenteMarqueEnEchecEtAlerteVisible` | écrit ; non exécuté pour ce changement |
| ALR-06 | ALR-06-S3 | DC-1 | 3.1 | méthode `alr06S3AlerteMiseADispositionDuPoste` d'`AlertesTest` | à scinder du test existant |
| ALR-06 | ALR-06-S4 | DC-1 | 3.1 | méthode `alr06S4AlerteDUnAutreCompte` d'`AlertesTest` | à scinder du test existant |
| ALR-07 | ALR-07-S1 | inchangé | aucune | `AlertesImpactsTraitesTest#alr07S1ImpactEcarteAvantLaRemiseAuPoste`, `AlertesImpactsTraitesTest#alr07S1AlerteEmailEnAttenteNonEnvoyee` | écrit ; non exécuté pour ce changement |
| ALR-07 | ALR-07-S2 | inchangé | aucune | `AlertesImpactsTraitesTest#alr07S2ResumeSansImpactResolu` | écrit ; non exécuté pour ce changement |
| ALR-07 | ALR-07-S3 | DC-1, DC-2 ; design.md D4 | 1.1, 3.3 | méthode `alr07S3RemiseConfirmeeApresLAnnulation` d'`AlertesImpactsTraitesTest` | à renommer ; test présent dans `fix/remise-alerte-annulee` seulement |
| ALR-07 | ALR-07-S4 | DC-2 | 3.4 | méthode `alr07S4ImpactRouvert` d'`AlertesImpactsTraitesTest` | à extraire du test existant |
| ALR-09 | ALR-09-S1 | inchangé | aucune | `LiensIhmTest#alr09S1LienDUnSignal` | écrit ; non exécuté pour ce changement |
| ALR-09 | ALR-09-S2 | inchangé | aucune | `LiensIhmTest#alr09S2LiensDuRadarEtDesOpportunites` | écrit ; non exécuté pour ce changement |
| ALR-09 | ALR-09-S3 | inchangé | 4.2 | `argos-ui/tests/liens-alertes.test.mjs` | écrit ; non exécuté pour ce changement |
| ALR-09 | ALR-09-S4 | design.md D3 | 4.2 | `LiensIhmTest#reg14S1LienDUneFicheReglementaire` | écrit ; non exécuté pour ce changement |
| ALR-09 | ALR-09-S5 | design.md D3 | 4.2 | `LiensIhmTest#lesBarresObliquesFinalesDeLAdresseSontRetirees` | écrit ; à renommer |
| ALR-13 | ALR-13-S1 | DC-2 ; design.md D1 | 2.1 | classe `TentativesEnvoiTest`, méthode `alr13S1QuatriemeTentativeEnEchec` | à écrire |
| ALR-13 | ALR-13-S2 | DC-2 ; design.md D1 | 2.1 | classe `TentativesEnvoiTest`, méthode `alr13S2CinquiemeTentativeEnEchec` | à écrire |
| ALR-13 | ALR-13-S3 | DC-2 ; design.md D1 | 2.1 | classe `TentativesEnvoiTest`, méthode `alr13S3AucuneSixiemeTentative` | à écrire |
| ALR-14 | ALR-14-S1 | design.md D2, « Règles de décision » | 2.2 | classe `TentativesEnvoiTest`, méthode `alr14S1EcheanceExacteApresLePremierEchec` | à écrire |
| ALR-14 | ALR-14-S2 | design.md D2, « Règles de décision » | 2.2 | classe `TentativesEnvoiTest`, méthode `alr14S2PassageAvantLEcheance` | à écrire |
| ALR-14 | ALR-14-S3 | design.md D2, « Règles de décision » | 2.2 | classe `TentativesEnvoiTest`, méthode `alr14S3DelaiDoubleAChaqueEchec` | à écrire |
| ALR-15 | ALR-15-S1 | DC-1, DC-2 | 3.1 | méthode `alr15S1RemiseConfirmee` d'`AlertesTest` | à scinder du test existant |
| ALR-15 | ALR-15-S2 | DC-1, DC-2 | 3.2 | méthode `alr15S2RemiseConfirmeeUneSecondeFois` d'`AlertesTest` | à écrire |
| ALR-15 | ALR-15-S3 | DC-1 | 3.2 | `AlertesTest#remiseRefuseePourUneAlerteEmail` | écrit ; à renommer et à compléter |
| ALR-15 | ALR-15-S4 | DC-1 | 3.1 | méthode `alr15S4AlerteDUnAutreCompte` d'`AlertesTest` | à scinder du test existant |

## Workflow follow-up

- Basculer dans les fiches durables les statuts [PROPOSITION] de ce changement en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (openspec archive borner-envoi-et-liens-des-alertes).
- Après archivage, remplacer dans les fiches les liens vers /openspec/changes/borner-envoi-et-liens-des-alertes/ par la spec principale ou le dossier d'archive, puis exécuter node scripts/verifier-docs.mjs (il signale ces liens cassés).
