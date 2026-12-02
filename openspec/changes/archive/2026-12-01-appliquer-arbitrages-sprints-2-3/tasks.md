# Tâches

- [x] 1.1 PERF-06 : paginer l'historique, les suggestions et la réponse d'une décision, tests d'intégration
- [x] 1.2 PERF-06 : IHM du radar sur la page des suggestions, tests de vue
- [x] 2.1 ABO-09 : refus 404 au non-membre, matrice d'isolation et test
- [x] 3.1 COR-15 : écran « Intégrité des impacts », tests de vue, liste « API seule »
- [x] 4.1 Instantané OpenAPI, fiches de capacité, arc42 et arbitrages consignés
- [x] 4.2 `mvn -B -f argos-server/pom.xml clean verify`, tests de l'IHM, typecheck, build, contrôles de la documentation

## Matrice de traçabilité

| Constat / exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| PERF-06 | PERF-06-S1 à S4 | design.md D1 à D3 | 1.1, 1.2 | `api/ListesRadarPagineesTest`, `chain/RadarStandardsTest`, `argos-ui/tests/vues/radar.spec.ts` | exécutée en local |
| ABO-09 | ABO-09-S1, S2 | design.md D4 | 2.1 | `chain/SubscriptionTest` (`abo09S1NonMembreRecoitIntrouvable`, `abo06SeulLAdministrateurDeLEspaceCreeUnAbonnementTeam`), `securite/matrice-isolation.tsv` | exécutée en local |
| COR-15 | COR-15-S1 à S3 | design.md D5 | 3.1 | `argos-ui/tests/vues/integrite.spec.ts` | exécutée en local |
