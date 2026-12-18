# Conception : réserver une place de contenu web à la collecte planifiée

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : complète — partage d'une borne de concurrence entre les demandes et les collectes planifiées.

## Contexte technique

- `ContenusEnMemoire` compte au plus `argos.veille-web.contenus-en-memoire-max` (3) contenus web, pris sans attente avant la requête vers l'adresse et rendus à la fin de la lecture [EXISTANT — `argos-server/src/main/java/io/argos/signal/analyse/ContenusEnMemoire.java`].
- Cinq récupérations en prennent : l'ajout d'une source, la collecte à la demande, le passage planifié de la veille web, la collecte des sources d'un profil (planifiée, et à la demande de l'opérateur de la plateforme) et celle des flux des médias [EXISTANT — `signal/web/SourcesWeb.java`, `signal/web/CollecteWeb.java`, `signal/opportunite/CollecteOpportunites.java`, `entites/CollecteEntites.java`].
- Le passage planifié de la veille web collecte ses sources une à une et ne se recouvre pas (`concurrentExecution = SKIP`) : il tient au plus un contenu [EXISTANT — `signal/web/CollecteWeb.java`].

Motivation : proposal.md.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| WEB-13 | D1 à D4 | DC-1 |
| WEB-12 (scénarios modifiés) | D2, D3 | DC-1 |

## Objectifs et non-objectifs

**Objectifs :**
- Aucune demande n'occupe la place réservée.
- Le passage planifié de la veille web obtient sa place quand les deux places ouvertes sont prises.
- Au plus trois contenus en mémoire, comme avant.

**Non-objectifs :**
- Réserver la place d'analyse, ou une place à une autre collecte planifiée.
- Rendre le nombre de places réservées réglable.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `signal.analyse` — `ContenusEnMemoire` | tenir les places ouvertes et la place réservée, refuser sans attente | prêter la place réservée à une autre récupération | modifié |
| `signal.web` — `CollecteWeb` | prendre la place réservée au passage planifié, une place ouverte à la demande | prendre une place ouverte pour le passage planifié | modifié |
| `signal.web` — `SourcesWeb`, `signal.opportunite`, `entites` | prendre une place ouverte | — | inchangé |
| `API & Security` | 503 `ANALYSES_OCCUPEES` et `Retry-After` | — | inchangé (description du contrat) |

## Modèle de domaine et invariants

Aucune entité persistée. Invariants testables, `N` étant `contenus-en-memoire-max` :
- INV-1 : au plus `N` contenus tenus à tout instant.
- INV-6 : au plus `N − 1` contenus tenus hors du passage planifié.
- INV-7 : au plus un contenu tenu par la place réservée ; elle n'est prise que par le passage planifié de la veille web.
- INV-5 : `N` ≥ 2 et `N` ≥ `analyses-simultanees-max`, sinon le serveur refuse de démarrer.

## Traitements et interactions

### DC-1 — Place prise par chaque récupération

Question : quelle place une récupération prend-elle ? Type : organigramme (flowchart). Vue cible. Concerne WEB-12 et WEB-13.

```mermaid
flowchart TD
    A["Ajout d'une source, collecte à la demande,<br/>sources d'un profil, flux des médias"] --> O{"Place ouverte libre ?<br/>(deux sur trois)"}
    P["Passage planifié de la veille web"] --> R{"Place réservée libre ?<br/>(une sur trois)"}
    O -->|non| X["ANALYSES_OCCUPEES, sans requête ni modification"]
    R -->|non| Y["Source laissée échue, état inchangé"]
    O -->|oui| T["Récupération et lecture, place rendue"]
    R -->|oui| T
```

Explication : les deux ensembles de places sont disjoints. Une demande refusée l'est même quand la place réservée est libre, et le passage planifié ne dépend pas des demandes en cours.

## États et transitions

Non applicable — aucun état de source n'est ajouté.

## Contrats d'interface

Non applicable — aucun contrat REST, MCP ou IPC ne change ; la description du 503 de l'ajout et de la collecte à la demande (`openapi.json`) dit « places ouvertes aux demandes ».

## Persistance et intégrité

Non applicable — aucune donnée ni migration.

## Transactions, concurrence et idempotence

- Deux sémaphores : `N − 1` places ouvertes, une place réservée ; chacun pris par `tryAcquire()` et rendu dans un bloc `finally`.
- Ordre des bornes inchangé : limite de débit, borne du compte, réservation de la source, place de contenu, place d'analyse.
- Aucun cycle d'attente : une place de contenu ne s'attend pas.

## Sécurité et isolation

- Des comptes aux serveurs lents occupent au plus les deux places ouvertes : la collecte planifiée de la veille web garde la sienne (R-19).
- Deux comptes suffisent à occuper les places ouvertes : les autres demandes reçoivent 503, et les collectes d'un profil et des médias sont reportées.

## Gestion des erreurs et reprise

- Demande sans place ouverte : 503 `ANALYSES_OCCUPEES`, source inchangée.
- Passage planifié sans place réservée libre : impossible tant qu'un seul passage s'exécute ; le refus suit le traitement d'`AnalysesOccupees` (source laissée échue, suivante tentée).
- Passage planifié sans place d'analyse après la récupération : prochaine collecte rétablie, comme avant.

## Observabilité

Le refus d'une place ouverte reste journalisé au niveau INFO, avec la source ou le compte, sans adresse.

## Performance et stratégie de mesure

La borne mémoire est inchangée (trois contenus). La mesure à vingt comptes (`signal/web/MesureMemoireContenusWebTest`) est refaite : les demandes tiennent au plus deux contenus.

## Compatibilité, migration et retour arrière

- Aucune migration ; aucun réglage nouveau. Une borne réglée à 1 refuse le démarrage (D4) ; le défaut est 3.
- Retour arrière : image précédente.

## Décisions, alternatives et compromis

### D1 — Une place réservée, en nombre fixe

- **Statut** : [DÉCISION] pour la réservation (porteur du projet, 2026-12-16) ; [PROPOSITION] pour le nombre fixe dans le code.
- **Choix** : une place réservée, les `N − 1` autres ouvertes.
- **Justification** : la décision fixe « une place » ; le passage planifié n'en tient jamais deux.
- **Alternatives écartées** : réglage du nombre de places réservées — aucune source ne demande une autre valeur.
- **Compromis** : la capacité des demandes passe de trois à deux.
- **ADR** : non.

### D2 — Seul le passage planifié de la veille web prend la place réservée, et aucune autre

- **Statut** : [PROPOSITION]
- **Choix** : le passage planifié de la veille web prend la place réservée, sans repli sur une place ouverte ; les collectes d'un profil et des médias prennent les places ouvertes.
- **Justification** : la décision nomme la collecte planifiée de la veille web ; la collecte d'un profil est aussi déclenchée par une route d'API, donc une demande ; un passage séquentiel n'a besoin que d'une place.
- **Alternatives écartées** : place ouverte d'abord, réservée en repli — le passage prendrait une place aux demandes tandis que la sienne reste libre ; place réservée à toutes les collectes planifiées — trois passages se la disputeraient, la veille web n'aurait plus de garantie.
- **Compromis** : des demandes continues reportent les collectes d'un profil et des médias (proposal.md, Q-1).
- **ADR** : non.

### D3 — Le passage planifié ne s'arrête plus faute de place

- **Statut** : [PROPOSITION]
- **Choix** : retrait de l'arrêt du passage au premier refus et du type `ContenusEnMemoireOccupes` (remplace D3 de `borner-contenus-web-en-attente`).
- **Justification** : la place réservée est libre à chaque prise d'un passage qui ne se recouvre pas ; le traitement n'aurait aucun emploi en production.
- **Alternatives écartées** : le garder — code atteint par les seuls tests.
- **Compromis** : si deux passages s'exécutaient, le second tenterait ses sources une à une sans les modifier.
- **ADR** : non.

### D4 — Borne inférieure à 2 refusée au démarrage

- **Statut** : [PROPOSITION]
- **Choix** : le serveur refuse de démarrer si `N` < 2.
- **Justification** : avec une seule place, réservée, aucune demande ne serait jamais admise.
- **Alternatives écartées** : ne rien réserver quand `N` = 1 — la garantie de WEB-13 disparaîtrait sans le dire.
- **Compromis** : une valeur admise jusque-là devient refusée.
- **ADR** : non.

## Risques

- Deux comptes, au lieu de trois, occupent les places des demandes → message 503 avec `Retry-After` ; R-19 le consigne.
- La collecte d'un profil et celle des médias, en même temps, remplissent les deux places ouvertes : un compte seul reçoit alors 503, y compris pendant la récupération lente d'un autre (WEB-09-S1) → refus avec `Retry-After` ; question Q-1.
- Des demandes continues reportent les collectes d'un profil (quotidienne) et des médias → rapport au motif `ANALYSES_OCCUPEES` ; question Q-1 au porteur.
- La place d'analyse reste commune : le passage planifié l'attend 20 s au plus derrière les contenus déjà en attente, puis laisse la source échue → reprise au passage suivant.
- Le registre des risques porte R-19 : `/docs/architecture/risks/register.md`.

## Écarts code / tests / specs / documentation

Aucun.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve |
|---|---|---|
| WEB-13 (INV-5 à INV-7) | unitaire | `signal/analyse/ContenusEnMemoireTest` |
| WEB-13-S1 à S3 ; WEB-12-S1 à S4, S6 | intégration Quarkus | `signal/web/ContenusEnMemoireVeilleWebTest` |
| WEB-12-S5 | intégration Quarkus | `entites/CollecteEntitesTest`, `chain/ProfilArtisteTest` |
| WEB-12-S7 | mesure | `signal/web/MesureMemoireContenusWebTest` |

## Documentation durable impactée

- `/docs/specifications/veille-rss-web.md` (en-tête, règles, DF-WEB-2, traçabilité) ; `/docs/specifications/README.md` (WEB-13).
- `/docs/architecture/arc42/08-concepts-transverses.md` (tas, frontières d'erreur) ; `/docs/architecture/risks/register.md` (R-19).

## Questions ouvertes

Q-1 de proposal.md.
