# Architecture observée au 14/12/2026 (base c37b73dc)

23 modules de premier niveau (21 au 05/12 : s'ajoutent `entites` et `emploi`), 546 classes et 53 975 lignes sous `argos-server/src/main/java/io/argos`. 111 arêtes d'import : 52 vers des modules métier, 59 vers le socle technique ; aucun cycle ; aucune arête hors de `ModuleBoundariesTest.ALLOWED`.

| Famille | Modules | Classes | Lignes |
|---|---|---|---|
| Exposition | api, mcp | 87 | 10 749 |
| Analyse | impact, alerting | 52 | 6 440 |
| Veille | signal, regintel, vulnintel, releaseradar | 78 | 8 807 |
| Suivi d'entités (nouveau) | entites, emploi | 53 | 4 196 |
| Référentiels | catalog, inventory, projectintel | 83 | 7 185 |
| Collecte | ingestion, scm | 84 | 9 206 |
| Transverse | workspace, aigateway, audit | 59 | 4 756 |
| Socle technique | commun, execution, horloge, observabilite, conservation | 50 | 2 636 |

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

- Aucune violation : toutes les arêtes d'import observées sont dans ModuleBoundariesTest.ALLOWED ; aucun cycle (entites>signal, entites>ingestion, emploi>ingestion, signal>ingestion ne reviennent pas).
- inventory -> workspace : ALLOWED sans import Java (vue SQL espace_nom_public), seule dépendance autorisée non observée par les imports.
- entites et emploi lisent les abonnements uniquement par les fonctions SECURITY DEFINER de V43 et V51 (argos_entites_a_collecter, argos_suiveurs_entites, argos_suiveurs_barometres), pas par une dépendance Java vers workspace.
- entites -> signal : prend une place d'analyse de signal.analyse.PlacesAnalyse (ModuleBoundariesTest, commentaire entites).
- signal -.-> impact : vue publiée lue en SQL pour la purge (déjà au 05/12).
- Intra-module : ingestion.francetravail -> ingestion.tmdb.LimiteurDebit (AUD-QUA-43), invisible pour ArchUnit.

Source : `groupe-B` de la relecture du 14/12/2026 ; le tableau de bord reprend les mêmes chiffres.
