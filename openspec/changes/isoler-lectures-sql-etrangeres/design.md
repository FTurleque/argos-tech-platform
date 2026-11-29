# Conception : isoler les lectures SQL étrangères

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — refactoring borné ; la conception fixe la règle d'écriture, la règle de lecture (voie B), la forme des vues de `V33` et des services de lecture.

## Contexte technique

- [DÉCISION — porteur du projet, 2026-11-29, Q-1 et Q-2] Voie B : chaque lecture étrangère passe par une vue publiée ou un service de lecture, voie A écartée (D2) ; vues `V33` pour les jointures dans une même requête, services pour les recherches isolées (D3).
- `ProprieteTablesTest` lit les sources de production, repère les noms de table après `FROM`, `JOIN`, `INTO`, `UPDATE` (`CITATION`, l. 67) et admet la citation si le module est propriétaire, si la table est une vue publiée (`VUES_PUBLIEES`), si le lecteur dépend du propriétaire dans `ModuleBoundariesTest.ALLOWED`, ou si le propriétaire est transverse (`lectureAutorisee`, l. 99-106) ; `workspace_preference_utilisateur` n'est lisible que par le service de `workspace` (`LECTURE_PAR_SERVICE`) [EXISTANT].
- Recensement à `f441c47` : 13 couples (table, module lecteur) directs sur 12 tables, 1 par vue publiée, aucune écriture étrangère ; détail dans proposal.md [EXISTANT].
- Plusieurs lectures sont des fragments d'une requête plus large du lecteur : sous-requêtes `EXISTS` (`AlertesSansObjet.SANS_OBJET`), jointure dans une réservation `FOR UPDATE OF a SKIP LOCKED` (`EnvoiAlertes.java:264-268`), jointures de pagination (`InventoryQueries.java:284`, `ImpactQueries.java:108-110`) [EXISTANT].
- Modèle de vue publiée : `compte_nom_public` (V23), `security_invoker = true`, colonnes minimales, `GRANT SELECT` à `argos_app`, retour arrière par `DROP VIEW` [EXISTANT].

## Exigences couvertes

Non applicable — `skip_specs: true` ; constat traité : AUD-ARC-06 (et ses fusions AUD-QUA-07, AUD-ARC-17), matrice de `tasks.md`.

## Objectifs et non-objectifs

**Objectifs :**
- Aucune écriture d'une table hors de son module propriétaire, vérifiée par le test.
- Une seule règle de lecture étrangère, celle d'ADR-0037 (service de lecture ou vue publiée), reprise par arc42 §5.3.1 et appliquée par le test.

**Non-objectifs :**
- Voir le SQL construit dynamiquement.
- Modifier un résultat de requête, un plan d'exécution chaud (index de V27) ou une politique RLS.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Test d'architecture (`ProprieteTablesTest`) | écritures au seul propriétaire ; lecture selon la voie retenue | admettre un `DELETE FROM` étranger comme lecture | modifié |
| workspace, inventory, signal, catalog, impact-engine | publier vues ou services de lecture (D3) | exposer une colonne non lue | modifié |
| impact-engine, alerting, catalog, inventory, reg-intel, vuln-intel | lire par vue ou service | citer une table étrangère | modifié |

## Traitements et interactions

### DC-1 — Décision du test pour une citation de table

Question : quand une citation de table dans le SQL d'un module est-elle admise ? Type : organigramme. Vue cible (voie B, [DÉCISION — porteur du projet, 2026-11-29, Q-1]). Constat : AUD-ARC-06.

```mermaid
flowchart TD
    A["Citation d'une table t<br/>dans le module m"] --> B{"m propriétaire de t ?"}
    B -- "oui" --> OK["Admise"]
    B -- "non" --> C{"Écriture ?<br/>INSERT INTO, UPDATE, DELETE FROM"}
    C -- "oui" --> KO["Refusée : seul le propriétaire écrit"]
    C -- "non" --> D{"t vue publiée ?"}
    D -- "oui" --> OK
    D -- "non" --> KO2["Refusée : lecture étrangère directe<br/>(passer par une vue ou un service)"]
```

Seule une vue publiée est admise pour une lecture étrangère ; la tolérance « dépendance » disparaît. La règle `LECTURE_PAR_SERVICE` reste en tête. `DELETE FROM` est classé comme écriture, plus comme lecture.

## Persistance et intégrité

Migration `V33` (numéro réservé, ADR-0032), utilisée par ce changement [DÉCISION — porteur du projet, 2026-11-29, Q-2]. Une vue par lecture groupée, nommée par le propriétaire et suffixée `_publie` ou `_public` (nom exact fixé à l'écriture de `V33`), sur le modèle de V23 :

| Propriétaire | Vue (indicative) | Lecteurs | Colonnes : celles lues aujourd'hui |
|---|---|---|---|
| signal | `signal_publie` (signal, paquets, versions) | impact-engine | identifiant, référence, gravité, paquets et versions lus par `ImpactQueries`, `AnalyseComplementaireIa` |
| signal | `actualite_publiee` | impact-engine | colonnes lues par `RapprochementActualites` |
| inventory | `projet_composant_public` | impact-engine | projet, espace, composant, version lus par `ImpactQueries`, `ImpactsEnLot`, `ProjetsConcernes`, `RadarProjets`, `RapprochementActualites` |
| workspace | `membre_compte_public` | alerting | espace, compte, courriel, rôle lus par `Destinataires`, `AlertesSansObjet`, `EnvoiAlertes` |
| workspace | `espace_nom_public` | inventory | identifiant et nom d'espace |
| impact-engine | `impact_etat_public` | alerting | signal, espace, état |

Services de lecture pour les recherches isolées [DÉCISION — porteur du projet, 2026-11-29, Q-2] (noms indicatifs) :

| Propriétaire | Service de lecture | Lecteur | Lecture remplacée |
|---|---|---|---|
| signal | `SignalQueries` (méthode d'alias CVE d'un signal) | vuln-intel | `FROM signal_alias` (`FileEnrichissement.java:82`) |
| catalog | service de lecture des domaines métier | reg-intel | `JOIN domaine_metier` (`FichesEnBase.java:187`) |
| workspace | `LectureMembres` (noms de comptes) | catalog | `LEFT JOIN compte` (`DictionnaireMetier.java:374-375`) |

Chaque vue : `WITH (security_invoker = true)`, `GRANT SELECT … TO argos_app`, aucune écriture ; retour arrière `DROP VIEW` (arc42 §8.7). Les plans des requêtes chaudes sont contrôlés avant et après (`EXPLAIN`, mesure de `accelerer-requetes-chaudes`) : PostgreSQL déplie une vue simple dans la requête appelante.

## Transactions, concurrence et idempotence

Une lecture remplacée par un appel de service ne doit pas sortir d'une requête qui verrouille (`EnvoiAlertes`, `FOR UPDATE … SKIP LOCKED`) ni d'une sous-requête `EXISTS` : ces lectures passent par une vue, pas par un service, pour garder une seule instruction SQL et la même transaction JTA (ADR-0037) ; c'est le critère de la répartition D3.

## Sécurité et isolation

Vues `security_invoker` : la RLS des tables sous-jacentes s'applique à l'appelant `argos_app`, comme une lecture directe ; colonnes réduites à celles lues. Aucun droit nouveau.

## Décisions, alternatives et compromis

### D1 — Écritures réservées au propriétaire

- **Statut** : [DÉCISION] — arc42 §5.3.1 « lui seul l'écrit », appliquée par le test.
- **Choix** : le test classe `INSERT INTO`, `UPDATE`, `DELETE FROM` (et `MERGE INTO`, `TRUNCATE` s'ils apparaissent) comme écritures, refusées hors du propriétaire.
- **Justification** : la règle est écrite mais non vérifiée ; aucune écriture étrangère aujourd'hui, donc aucun code à changer.
- **Alternatives écartées** : contrôle par droits PostgreSQL par module — un seul rôle applicatif `argos_app` (ADR-0016).
- **Compromis** : SQL dynamique invisible, comme pour les lectures.
- **ADR** : non : application d'une règle existante.

### D2 — Règle de lecture étrangère : voie B

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1]
- **Choix** : appliquer ADR-0037 tel qu'accepté : chaque lecture étrangère passe par un service de lecture du propriétaire ou par une vue publiée (`V33`) ; le test retire la tolérance « dépendance ».
- **Justification** : couplage réduit à des vues nommées et à des services ; arc42 §5.3.1 et l'ADR accepté cessent de se contredire.
- **Alternatives écartées** : voie A, amender ADR-0037:61 pour admettre la lecture directe par un module dépendant avec une liste fermée — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- **Compromis** : coût moyen (six modules lecteurs), risque de régression couvert par la suite existante et par `EXPLAIN` avant/après.
- **ADR** : non : application d'ADR-0037 (Accepté), inchangé.

### D3 — Répartition entre vues et services

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-2] ; noms des vues et des méthodes [PROPOSITION]
- **Choix** : vues `V33` pour les jointures dans une même requête — `impact` → `signal`, `signal_package`, `signal_version`, `project`, `component`, `actualite` ; `alerting` → `appartenance`, `compte`, `project_impact` ; `inventory` → `espace` ; services de lecture pour les recherches isolées — `vulnintel` → `signal_alias`, `regintel` → `domaine_metier`, `catalog` → `compte`.
- **Justification** : une jointure, une sous-requête `EXISTS` ou une réservation verrouillée doit rester une seule instruction SQL (« Transactions ») ; une recherche isolée se remplace sans perte par un appel de service.
- **Alternatives écartées** : tout par services — sortirait des lectures de requêtes verrouillées ou paginées ; tout par vues — vues sans besoin pour des lectures isolées.
- **Compromis** : deux mécanismes à connaître ; arc42 §5.3.1 les liste par lecteur.
- **ADR** : non.

## Risques

- Plan d'exécution dégradé sur une requête chaude → `EXPLAIN` avant/après sur les requêtes d'`ImpactQueries` et de `Destinataires` ; une vue qui dégrade est signalée au porteur avant tout changement de la répartition D3.
- Conflit avec `paginer-listes-restantes` sur `ImpactQueries` → ordre de fusion (ce changement en dernier).

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » : arc42 §5.3.1 (« lectures croisées autorisées ») contre ADR-0037:61 → §5.3.1 aligné sur l'ADR ; `DELETE FROM` classé comme lecture → classé comme écriture (D1).

## Stratégie de vérification

| Élément | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| Écriture étrangère refusée | architecture | `ProprieteTablesTest` : cas `@TempDir` avec `INSERT INTO`, `UPDATE`, `DELETE FROM` d'une table étrangère → refus | à écrire |
| `DELETE FROM` étranger non classé comme lecture | architecture | cas `@TempDir` → refus comme écriture | à écrire |
| Aucune lecture directe | architecture | `citationsInterdites` vide sans la tolérance « dépendance » ; cas `@TempDir` d'une lecture directe d'un module dépendant → refus | à écrire |
| Vues sous RLS | intégration | `CouvertureRlsTest` étendu aux vues de `V33` | à écrire |
| Non-régression | intégration | `mvn -B -f argos-server/pom.xml clean verify` | à exécuter |

## Documentation durable impactée

- arc42 §5.3.1 (règle d'ADR-0037, vues publiées et services par lecteur, à la place des « lectures croisées autorisées ») ; arc42 §8.7 (vues publiées, retour arrière).

## Questions ouvertes

Aucune : Q-1 et Q-2 sont tranchées le 2026-11-29 (D2, D3).
