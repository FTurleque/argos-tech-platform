# Tâches : limiter les alertes et résumés aux profils actifs

<!-- Décision du porteur du projet du 2026-12-22. Aucune migration Flyway, aucun ADR. -->

## 1. Alertes et résumés (ALR-11, ALR-12)

- [x] 1.1 Écrire d'abord `argos-server/src/test/java/io/argos/alerting/AlertesProfilsActifsTest.java` — couvre ALR-11, ALR-12 — vérification : S1 à S3 d'ALR-11 et S1 d'ALR-12 échouent avant 1.2
- [x] 1.2 Répartir les abonnements selon leur profil (`AbonnementsDesProfils`, `ProfilsApplicables`, `PreferencesService#lireTous`) et l'appliquer à `MoteurAlertes` et `ResumesPeriodiques` — vérification : 1.1, `RequetesConstantesTest`, `PreferencesIsolationTest` et `SubscriptionIsolationTest` réussissent

- [x] 1.3 Comparer les critères de paquet à la clé enregistrée avec l'impact (`ImpactQueries`, `MoteurAlertes`, `ResumesPeriodiques`) — vérification : les deux tests `…PaquetNpmAPortee…` d'`AlertesProfilsActifsTest` échouent avant
- [x] 1.4 Dire dans « Mes abonnements » et dans le guide qu'un abonnement masqué n'alerte plus — vérification : `argos-ui/tests/vues/abonnements.spec.ts`

## 2. Documentation durable

- [x] 2.1 Mettre à jour la fiche `/docs/specifications/alertes-digests.md`, le registre `/docs/specifications/README.md` et arc42 §5.4.1 et §8.2

## 3. Vérifications d'intégration

- [x] 3.1 `mvn -B -f argos-server/pom.xml clean verify` réussit
- [x] 3.2 `openspec validate --all --strict` et `node .claude/scripts/verifier-changements.mjs` sans erreur
- [x] 3.3 Revues `relecteur-serveur` et `relecteur-non-regression`

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ALR-11 | ALR-11-S1 | D1 ; DF-ALR-1 | 1.1, 1.2 | `alerting/AlertesProfilsActifsTest#alr11S1AucuneAlerteImmediateAuTitreDUnProfilDesactive` | prouvé le 2026-12-22 |
| ALR-11 | ALR-11-S2 | D1 | 1.1, 1.2 | `alerting/AlertesProfilsActifsTest#alr11S2AucunElementDeResumeAuTitreDUnProfilDesactive` | prouvé le 2026-12-22 |
| ALR-11 | ALR-11-S3 | D1 | 1.1, 1.2 | `alerting/AlertesProfilsActifsTest#alr11S3ReactivationSansPerteNiRejeu` | prouvé le 2026-12-22 |
| ALR-11 | ALR-11-S4 | INV-2 | 1.1, 1.2 | `alerting/AlertesProfilsActifsTest#alr11S4AbonnementDEquipeIndependantDesProfils` | prouvé le 2026-12-22 |
| ALR-11 | ALR-11-S5 | D2 | 1.1, 1.2 | `alerting/AlertesProfilsActifsTest#alr11S5ProfilsParDefautSansChoixEnregistre` | prouvé le 2026-12-22 |
| ALR-12 | ALR-12-S1 | D3 | 1.1, 1.2 | `alerting/AlertesProfilsActifsTest#alr12S1ElementEnAttenteRetireSiLeProfilEstDesactiveAvantLeResume` | prouvé le 2026-12-22 |
| ALR-12 | ALR-12-S2 | D3 | 1.1, 1.2 | `alerting/AlertesProfilsActifsTest#alr12S2ElementEnAttenteGardeSiUnAbonnementDUnProfilActifLeRetient` | prouvé le 2026-12-22 |
