# Proposition : isoler les lectures SQL étrangères

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

ADR-0037 (Accepté) dit qu'« un module métier propriétaire de ses tables en publie les lectures étrangères par un service de lecture ou une vue SQL nommée », et arc42 §5.3.1 que le propriétaire d'une table est le seul à l'écrire. Or `ProprieteTablesTest` admet toute lecture directe d'une table d'un module dont le lecteur dépend : 13 lectures étrangères directes subsistent sur 12 tables partagées (une quatorzième passe déjà par la vue publiée `compte_nom_public`), et le test autoriserait aussi un `INSERT` ou un `UPDATE` d'un module dépendant [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-ARC-06, statut Partiel, fusionné avec AUD-QUA-07 et AUD-ARC-17]. Renommer une colonne de `signal`, `project` ou `appartenance` casse `impact`, `alerting` ou `vulnintel` sans qu'un test d'architecture le signale : le schéma sert de contrat public. L'audit laissait deux voies : amender ADR-0037 pour admettre la lecture directe par un module dépendant, ou publier des services ou des vues pour ces 13 lectures ; le porteur du projet retient la seconde (voie B), qui applique ADR-0037 tel qu'accepté [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D2]. Dans tous les cas, le test refuse les écritures hors du propriétaire. Le constat relève du sprint 4 (`/docs/audit/2026-11-28/sprints.md`). Refactoring sans comportement visible modifié.

## What Changes — Changements

- `ProprieteTablesTest` distingue lecture et écriture : `INSERT INTO`, `UPDATE` et `DELETE FROM` d'une table ne sont admis que dans le module propriétaire, quelle que soit la dépendance (règle « lui seul l'écrit » d'arc42 §5.3.1).
- Chaque lecture étrangère passe par un service de lecture du propriétaire ou par une vue SQL nommée publiée par lui (voie B, application d'ADR-0037) ; le test n'admet plus que la propre table du module et les vues publiées [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D2]. Répartition : vues publiées (migration `V33`) pour les jointures dans une même requête — `impact` → `signal`, `signal_package`, `signal_version`, `project`, `component`, `actualite` ; `alerting` → `appartenance`, `compte`, `project_impact` ; `inventory` → `espace` — et services de lecture pour les recherches isolées — `vulnintel` → `signal_alias`, `regintel` → `domaine_metier`, `catalog` → `compte` [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D3].
- Le test cesse de classer `DELETE FROM` comme une lecture.
- arc42 §5.3.1 est aligné sur ADR-0037 : la mention « lectures croisées autorisées » (l. 176-180) est remplacée par la liste des vues publiées et des services de lecture par lecteur.
- **BREAKING** : aucun ; requêtes, résultats, OpenAPI et MCP identiques.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — refactoring sans changement de comportement spécifié : `skip_specs: true` dans `.openspec.yaml`.

## Périmètre

### Inclus

- `argos-server/src/test/java/io/argos/architecture/ProprieteTablesTest.java` : écritures réservées au propriétaire, `DELETE FROM` classé comme écriture, lectures étrangères admises par vue publiée seulement.
- `argos-server/src/main/java/io/argos/{impact,alerting,catalog,inventory,regintel,vulnintel}` (lecteurs) et `{signal,inventory,workspace,catalog,impact}` (propriétaires qui publient) ; `V33__vues_publiees_lectures_etrangeres.sql` (à créer dans `argos-server/src/main/resources/db/migration/`) (nom indicatif), utilisée par ce changement [DÉCISION — porteur du projet, 2026-11-29, Q-2].
- arc42 §5.3.1 (alignement sur ADR-0037) et §8.7 (vues publiées).

### Exclu

- Le SQL construit dynamiquement, que le test ne voit pas (`ProprieteTablesTest.java:31`, dit lui-même) : limite connue, inchangée.
- Les dépendances Java entre modules (`ModuleBoundariesTest`) : inchangées ; chaque lecture SQL double déjà une arête Java autorisée.
- Toute modification de colonne ou de table.
- L'amendement d'ADR-0037 pour admettre la lecture directe par un module dépendant (voie A) : écarté [DÉCISION — porteur du projet, 2026-11-29, Q-1].

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Développeur du serveur (humain ou agent) | modifie le schéma d'un module en sachant qui le lit | [PROPOSITION] — AUD-ARC-06 |
| Porteur du projet | a tranché Q-1 (voie B) et Q-2 (répartition vues et services) le 2026-11-29 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Lectures étrangères par service de lecture ou vue nommée | [DÉCISION] | ADR-0037 (Accepté), `/docs/architecture/adr/0037-noyau-commun-du-serveur.md:61` |
| Le propriétaire seul écrit sa table | [DÉCISION] | `/docs/architecture/arc42/05-vue-blocs.md` §5.3.1, l. 155 |
| Lecture admise dès que le lecteur dépend du propriétaire, sans distinguer lecture et écriture | [EXISTANT] | `ProprieteTablesTest.java` `lectureAutorisee` (l. 99-106) et motif `CITATION` `FROM|JOIN|INTO|UPDATE` (l. 67) |
| 12 tables lues hors de leur module, 13 couples (table, lecteur) directs, 1 par vue publiée, aucune écriture étrangère | [EXISTANT] | script de recensement reprenant `PROPRIETAIRES` du test, à `f441c47` : `impact` lit `signal`, `signal_package`, `signal_version`, `actualite`, `project`, `component` ; `alerting` lit `appartenance`, `compte`, `project_impact` ; `catalog` lit `compte` ; `inventory` lit `espace` ; `regintel` lit `domaine_metier` ; `vulnintel` lit `signal_alias` ; `impact` lit `compte_nom_public` (vue) |
| Exemples de lectures | [EXISTANT] | `impact/ImpactQueries.java:108-110` (`JOIN signal`, `JOIN project`, `JOIN component`) ; `alerting/Destinataires.java:41` (`FROM appartenance a JOIN compte c`) ; `alerting/AlertesSansObjet.java:40` (`FROM project_impact`) ; `alerting/EnvoiAlertes.java:267` (`JOIN compte`, sous `FOR UPDATE OF a SKIP LOCKED`) ; `catalog/dictionnaire/DictionnaireMetier.java:374-375` (`FROM expert_domaine x LEFT JOIN compte co`) ; `inventory/InventoryQueries.java:284` (`JOIN espace`) ; `vulnintel/FileEnrichissement.java:82` (`FROM signal_alias`) ; `regintel/FichesEnBase.java:187` (`JOIN domaine_metier`) |
| Modèle de vue publiée : droits de l'appelant | [EXISTANT] | `V23` : `CREATE VIEW compte_nom_public WITH (security_invoker = true)`, `GRANT SELECT … TO argos_app` |
| Services de lecture existants des propriétaires | [EXISTANT] | `signal/SignalQueries.java`, `inventory/InventoryQueries.java`, `workspace/LectureMembres.java`, `workspace/EspacesService.java`, `impact/ImpactQueries.java` |
| Migrations : dernière fusionnée `V28`, numéro réservé à ce changement `V33`, utilisé (vues publiées) | [DÉCISION] | ADR-0032 ; réservation du coordinateur de l'audit ; usage : porteur du projet, 2026-11-29, Q-2 |
| Voie B : service de lecture ou vue publiée pour chaque lecture étrangère ; voie A écartée | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 |
| Répartition vues (`V33`) et services de lecture | [DÉCISION] | porteur du projet, 2026-11-29, Q-2 |
| Action de l'audit : documenter le propriétaire, passer par les services ou des vues, tester | [PROPOSITION] | AUD-ARC-06, champs « action » et « réserve » |

## Écarts constatés

- Décompte de l'audit tenu à `f441c47` : 12 tables, 13 lectures directes, 1 par vue, aucune écriture étrangère. Les lignes ont bougé : `ImpactQueries.java:108-110` (audit : 107-109), `DictionnaireMetier.java:374-375` (audit : 367-368), `InventoryQueries.java:284` (audit : 281) ; `lectureAutorisee` aux lignes 99-106 (audit : 99-105). Les preuves de la première rédaction (`impact/RechercheVeille.java`, `vulnintel/Enricher.java`) ne tiennent plus : la recherche a quitté `impact` (PR #80) et la lecture de `signal_alias` est dans `vulnintel/FileEnrichissement.java`.
- arc42 §5.3.1 qualifie ces 13 lectures de « lectures croisées autorisées » (l. 176-180) alors qu'ADR-0037:61 demande un service ou une vue : la documentation et l'ADR accepté se contredisent ; arc42 est aligné sur l'ADR [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- Le motif du test classe `DELETE FROM t` comme une lecture (`FROM`) : une suppression étrangère passerait aujourd'hui pour une lecture admise.

## Impact

- **Composants** (noms de arc42 §5) : `impact-engine`, `alerting`, `catalog`, `inventory`, `reg-intel`, `vuln-intel` (lecteurs) ; `workspace`, `inventory`, `catalog`, `impact-engine` et le module `signal` (propriétaires qui publient).
- **Contrats d'interface** : aucun.
- **Données et persistance** : `V33` crée des vues `security_invoker` en lecture seule, sans donnée copiée ; aucune table modifiée [DÉCISION — porteur du projet, 2026-11-29, Q-2].
- **Sécurité, confidentialité, droits** : les vues s'exécutent avec les droits de l'appelant (RLS inchangée, modèle V23) ; `GRANT SELECT` à `argos_app` seulement.
- **Exploitation et observabilité** : aucun.
- **Dépendances entre changes** : `paginer-listes-restantes` (même sprint) modifie `ImpactQueries.forProject` ; ce changement passe après lui pour éviter un conflit (ordre interne du sprint : AUD-ARC-06 en dernier).
- **Documentation durable à mettre à jour** : arc42 §5.3.1 (alignement sur ADR-0037 : vues publiées et services de lecture, à la place des « lectures croisées autorisées ») ; arc42 §8.7 (vues publiées) ; inventaire des diagrammes si une vue C4 est touchée. Aucune fiche de capacité.
- **ADR** : ADR-0037 (Accepté) appliqué, inchangé ; ADR-0032 (Accepté) pour `V33`.

## Conception requise

allégée — refactoring borné ; la conception fixe la règle du test, la forme des vues de `V33` et les services de lecture.

## Questions ouvertes

Aucune : Q-1 et Q-2 sont tranchées par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Voie A (amender ADR-0037:61 pour admettre la lecture directe par un module dépendant, liste fermée dans le test) ou voie B (publier un service ou une vue pour chacune des 13 lectures) ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D2] : voie B, chaque lecture étrangère passe par un service de lecture ou une vue publiée ; voie A (amendement d'ADR-0037) écartée | porteur du projet |
| Q-2 | En voie B, mécanisme par lecture : vue publiée pour les jointures dans une même requête, service de lecture pour les recherches isolées ? | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-2 ; design.md, D3] : répartition proposée retenue — vues publiées (migration `V33`) pour les jointures dans une même requête — `impact` → `signal`, `signal_package`, `signal_version`, `project`, `component`, `actualite` ; `alerting` → `appartenance`, `compte`, `project_impact` ; `inventory` → `espace` — et services de lecture pour les recherches isolées — `vulnintel` → `signal_alias`, `regintel` → `domaine_metier`, `catalog` → `compte` ; `V33` utilisée | porteur du projet |
