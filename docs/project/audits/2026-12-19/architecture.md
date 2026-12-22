# Architecture observée au 19/12/2026 (base d2566f73)

23 modules de premier niveau (inchangé depuis le 14/12), 568 classes (+22) et 55 533 lignes (+1 558) sous `argos-server/src/main/java/io/argos`. 111 arêtes d'import, inchangées : 52 vers des modules métier, 59 vers le socle technique ; aucun cycle ; aucune arête hors de `ModuleBoundariesTest.ALLOWED`. HEIMDALL est un sous-paquet d'`aigateway` (une classe de 236 lignes).

| Famille | Modules | Classes | Lignes |
|---|---|---|---|
| Exposition | api, mcp | 88 | 10 831 |
| Analyse | impact, alerting | 52 | 6 440 |
| Veille | signal, regintel, vulnintel, releaseradar | 80 | 9 007 |
| Suivi d'entités | entites, emploi | 55 | 4 482 |
| Référentiels | catalog, inventory, projectintel | 84 | 7 272 |
| Collecte | ingestion, scm | 92 | 9 450 |
| Transverse | workspace, aigateway, audit | 66 | 5 335 |
| Socle technique | commun, execution, horloge, observabilite, conservation | 51 | 2 716 |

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

- Aucune violation : les 111 arêtes d'import observées sont dans ModuleBoundariesTest.ALLOWED ou visent un module transverse (TRANSVERSES) ; aucun cycle (DFS sur les arêtes).
- ALLOWED non observé par import Java : inventory→workspace (vue SQL espace_nom_public), inchangé.
- Aucun nouveau module, aucune nouvelle arête depuis c37b73dc ; HEIMDALL est un sous-paquet d'aigateway (aigateway.heimdall, 1 classe de 236 lignes) : aucune arête nouvelle vers aigateway ; les 4 arêtes existantes vers aigateway (alerting, impact, regintel, signal) sont dans ALLOWED.
- L'arête intra-module ingestion.francetravail→ingestion.tmdb.LimiteurDebit (AUD-QUA-43) a disparu ; elle est interdite par architecture/PaquetsDeSourceIndependantsTest (RS-3).
- entites→signal (PlacesAnalyse), signal→ingestion, entites→ingestion, emploi→ingestion : inchangés, dans ALLOWED.
