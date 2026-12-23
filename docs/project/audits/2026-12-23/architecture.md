# Architecture observée au 23/12/2026 (base 643a68ca, graphe inchangé depuis ce matin : aucun fichier Java de production modifié)

> Mise à jour du 23/12 : volumes ajustés du delta (différence git : aucun fichier nouveau, environ +150 lignes dont +113 dans `commun`), non recomptés ; arêtes contrôlées sur les imports ajoutés (aucune nouvelle).

23 modules de premier niveau (inchangé), 570 classes (+2) et 55 837 lignes (+155) sous `argos-server/src/main/java/io/argos`. 111 arêtes d'import, identiques au 19/12 : 52 vers des modules métier, 59 vers le socle technique ; aucun cycle ; aucune arête hors de `ModuleBoundariesTest.ALLOWED`.

| Famille | Modules | Classes | Lignes |
|---|---|---|---|
| Exposition | api, mcp | 88 | 10 838 |
| Analyse | impact, alerting | 53 | 6 544 |
| Veille | signal, regintel, vulnintel, releaseradar | 80 | 9 018 |
| Suivi d'entités | entites, emploi | 55 | 4 482 |
| Référentiels | catalog, inventory, projectintel | 84 | 7 272 |
| Collecte | ingestion, scm | 92 | 9 475 |
| Transverse | workspace, aigateway, audit | 67 | 5 379 |
| Socle technique | commun, execution, horloge, observabilite, conservation | 51 | 2 829 |

```mermaid
flowchart TD
  UI[argos-ui + argos-desktop] --> EXP
  EXP[Exposition : api, mcp] --> ANA[Analyse : impact, alerting]
  EXP --> VEI[Veille : signal, regintel, vulnintel, releaseradar]
  EXP --> REF[Référentiels : catalog, inventory, projectintel]
  EXP --> ENT[Suivi d'entités : entites, emploi]
  ANA --> VEI
  VEI --> REF
  VEI --> COL[Collecte : ingestion, scm]
  REF --> COL
  ENT --> COL
  ENT -.->|place d'analyse| VEI
  TRA[Transverse : workspace, aigateway, audit]
  ANA --> SOC[Socle technique : commun, execution, horloge, observabilite, conservation]
  VEI --> SOC
  REF --> SOC
  ENT --> SOC
  COL --> SOC
  TRA --> SOC
```

## Exceptions et réserves

- Aucune violation : 0 arête hors de ModuleBoundariesTest.ALLOWED (les cibles de TRANSVERSES exclues) ; aucun cycle (DFS).
- ALLOWED non observé par import Java : inventory→workspace (vue SQL espace_nom_public), inchangé.
- Aucune arête nouvelle ni disparue entre d2566f73 et bdbecf2b (comparaison des deux listes d'arêtes : écart vide). La dépendance nouvelle alerting→workspace.preference (AbonnementsDesProfils) tombe sur l'arête alerting→workspace déjà présente et déjà dans ALLOWED ; PreferencesIsolationTest autorisait déjà alerting (seulsApiMcpEtAlertingLisentLesPreferences).
- Nouveau mécanisme d'inversion : workspace.preference.ProfilsApplicables (interface, 16 l.) réalisée par api.preference.ResolutionPreferences (ResolutionPreferences.java:30,51). alerting ne lit donc pas catalog (alerting→catalog n'existe pas). Cohérent avec l'ALLOWED d'alerting.
- Aucun fichier de production nouveau de plus de 300 lignes ; 25 fichiers > 300 l. au HEAD contre 25 à d2566f73, MoteurAlertes 449→436 et ImpactQueries 322→328 ; le plus long reste mcp/OutilsSecurite.java (544).
- Hors Java de production : un seul fichier nouveau > 300 l. (argos-server/src/test/java/io/argos/alerting/AlertesProfilsActifsTest.java, 329 l., 13 tests) ; scripts/verifier-docs.mjs 730→740.
