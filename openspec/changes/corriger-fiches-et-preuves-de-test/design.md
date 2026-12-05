# Conception : corriger les fiches et les preuves de test

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — une règle d'outillage documentaire et des corrections de texte ; seules les sections utiles sont remplies.

## Contexte technique

- `ancresDeMethodes` ne retient une ancre que si la partie avant `#` est un chemin cité qui finit par `.java` ; `verifierAncresDeMethodes` lit alors le fichier et appelle `methodeDeclaree` (déclaration hors commentaire, appel exclu) [EXISTANT — `scripts/verifier-docs.mjs:203-237`]. Une ancre chain/ResilienceTest#x ou MatchRulesTest#x est ignorée [EXISTANT — exécution de l'audit, `ancresDeMethodes` rend `[]`].
- Les sources Java sont sous `argos-server/src/main/java/io/argos/` et `argos-server/src/test/java/io/argos/` ; des noms de fichiers sont homonymes : `AccesRefuse`, `CorrelationTest`, `JournalRefusTest`, `ProprietairesAdmisTest`, `SynchronisationPlanifieeTest` [EXISTANT — `find argos-server/src -name "*.java"`, doublons de nom].
- Les fonctions pures du script sont testées par `scripts/verifier-docs.test.mjs` ; la CI exécute `node --test scripts/*.test.mjs` puis `node scripts/verifier-docs.mjs --rendu` [EXISTANT].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-TST-37, AUD-DOC-48, AUD-DOC-44, AUD-DOC-07, AUD-DOC-47 (hors mention IA par MCP) et AUD-DOC-49.

## Objectifs et non-objectifs

**Objectifs :**
- Toute ancre `Classe#méthode`, `paquet/Classe#méthode` ou `chemin.java#méthode` de la documentation contrôlée désigne une méthode déclarée d'une classe unique.
- Chaque preuve citée par les fiches touchées existe ; une preuve absente est écrite « preuve manquante ».
- Les fiches disent l'état livré et les comportements du HEAD ; les inventaires renvoient à leur source ou la recopient entièrement.

**Non-objectifs :**
- Contrôler les formes `Classe.méthode…` ou `Classe : méthode` : elles sont réécrites sous la forme `paquet/Classe#méthode` (D2) [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1].
- Contrôler les ancres d'autres langages (TypeScript, JavaScript : leurs preuves citent des noms de tests entre guillemets, pas des ancres).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `scripts/verifier-docs.mjs` (outillage, hors arc42 §5) | résoudre les ancres de classe (D1) | parcourir les archives et les audits | modifié |
| `scripts/verifier-docs.test.mjs` | cas acceptés et refusés de D1 | dépendre du dépôt réel pour les cas négatifs | modifié |

## Modèle de domaine et invariants

Non applicable — aucun modèle. Invariants vérifiables :
- RD-1 : une ancre `[paquet/]Classe#méthode` citée entre accents graves, hors archives et audits, se résout vers exactement un fichier `Classe.java` des sources Java d'`argos-server` dont le chemin finit par `[paquet/]Classe.java`, et ce fichier déclare `méthode`.
- RD-2 : aucune case d'une matrice de traçabilité des fiches touchées ne cite une classe ou une méthode absente du HEAD.
- RD-3 : une question close d'une fiche dit ce qui la tranche (décision, code ou spec de référence) ; une réponse fixée par le code sans décision consignée l'écrit ainsi.

## Traitements et interactions

### DC-1 — Résolution d'une ancre de méthode

Question : comment le contrôle juge-t-il une ancre ? Type : organigramme (flowchart). Vue cible. Concerne AUD-TST-37.

```mermaid
flowchart TD
    A["Ancre citée entre accents graves"] --> B{"Avant #, un chemin cité finissant par .java ?"}
    B -->|oui| C["Fichier désigné (règle existante)"]
    B -->|non| D{"Forme paquet/Classe ou Classe, majuscule initiale ?"}
    D -->|non| Z["Ignorée"]
    D -->|oui| E["Fichiers Java d'argos-server dont le chemin finit par paquet/Classe.java"]
    E --> F{"Combien ?"}
    F -->|aucun| G["ERREUR classe introuvable"]
    F -->|plusieurs| H["ERREUR classe homonyme, qualifier par le paquet"]
    F -->|un| C
    C --> I{"Méthode déclarée ?"}
    I -->|non| J["ERREUR méthode introuvable"]
    I -->|oui| K["Acceptée"]
```

Explication : la branche de gauche est la règle existante ; la branche de droite est ajoutée. Une forme sans majuscule initiale (`#ancre-de-titre`, `fichier#section`) reste hors de la règle.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable — `node scripts/verifier-docs.mjs [--rendu]`, code 0 ou 1, inchangé.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Non applicable.

## Gestion des erreurs et reprise

Chaque violation produit une ligne `ERREUR <fichier>:<ligne> <motif>` et le code 1, comme les règles existantes.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Index des fichiers `*.java` d'`argos-server/src` construit une fois par exécution (nom de fichier → chemins) ; coût négligeable devant le parcours actuel.

## Compatibilité, migration et retour arrière

La règle peut révéler d'autres ancres rompues que celles de l'audit (aucune des 22 n'est rompue selon l'audit) ; elles sont corrigées dans la tâche 1.3. Retour arrière : `git revert`.

## Décisions, alternatives et compromis

### D1 — Résolution des ancres de classe

- **Statut** : [PROPOSITION] — action d'AUD-TST-37.
- **Choix** : une fonction pure exportée reconnaît `([a-z0-9_]+/)*[A-Z]\w*#méthode` (méthode avec les variantes déjà admises par `FORME_ANCRE_METHODE`) ; une autre, pure, résout le nom contre une liste de chemins Java (`argos-server/src/main/java` et `src/test/java`) par suffixe `[paquet/]Classe.java` ; zéro résultat : « classe introuvable » ; plusieurs : « classe homonyme, qualifier par le paquet » ; un : `methodeDeclaree` existante.
- **Justification** : couvre les deux formes relevées par l'audit, distingue les homonymes réels, réutilise la détection de déclaration déjà testée ; les fonctions pures se testent sans le dépôt.
- **Alternatives écartées** : accepter une ancre si l'un des homonymes déclare la méthode — une preuve pourrait viser la mauvaise classe ; ignorer une classe introuvable — c'est le cas d'une classe déplacée ou supprimée qu'AUD-DOC-48 relève ; chercher hors d'`argos-server` — aucune ancre Java ailleurs.
- **Compromis** : une citation de classe main sans ancre de méthode n'est pas contrôlée par cette règle (le contrôle des chemins cités couvre les chemins complets).
- **ADR** : non.

### D2 — Forme des preuves repointées

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-05, Q-1 (action d'AUD-DOC-48).
- **Choix** : toutes les preuves de test Java des matrices de traçabilité et des colonnes de preuve des fiches de `docs/specifications/`, repointées ou non, s'écrivent `` `paquet/Classe#méthode` `` (paquet relatif à `io/argos/`, qualifié dès qu'un homonyme existe) ; une preuve qui n'existe pas s'écrit « preuve manquante » avec l'exigence visée, jamais un test supposé.
- **Justification** : la forme est contrôlée par D1 ; la mention explicite du manque suit la règle du gabarit (« Ne déclare jamais une exigence couverte sans preuve »).
- **Alternatives écartées** : étendre le contrôle aux formes `Classe.méthode…` et `Classe : méthode` — écartée par la décision ; chemin complet `argos-server/src/test/java/…#méthode` — contrôlé aussi, mais hors de la forme unique retenue pour les fiches.
- **ADR** : non.

### D3 — Inventaires : recopier entièrement ou renvoyer à la source

- **Statut** : [PROPOSITION] — action d'AUD-DOC-49.
- **Choix** : une liste qu'aucun contrôle ne tient (contrôles de la CI en §8.11 et dans `README.md`, contrôles de `verifier-docs` dans le guide) est remplacée par un renvoi à la source qui fait foi (`.github/workflows/integration-continue.yml`, en-tête de `scripts/verifier-docs.mjs`) suivi d'un résumé non exhaustif marqué comme tel ; une liste qui porte une information absente de la source (interfaces sortantes, inventaire des diagrammes, licences admises) est complétée.
- **Justification** : les listes recopiées dérivent à chaque job ajouté (cause d'AUD-DOC-49) ; une liste propre à la documentation n'a pas d'autre source.
- **Alternatives écartées** : un contrôle automatique de chaque liste — outillage disproportionné pour des listes de prose.
- **ADR** : non.

## Risques

- La règle D1 révèle d'autres ancres rompues ou ambiguës → corrigées dans la tâche 1.3.
- Une ancre de forme `Classe#méthode` vers une classe d'un autre dépôt ou d'un autre langage → aucune relevée ; le cas serait refusé et réécrit sans ancre.
- Conflits d'édition avec les deux changements `corriger-documentation-*` → branches rebasées.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-TST-37 | unitaire (script), injection | `scripts/verifier-docs.test.mjs` : cas de D1 ; injection d'une ancre inexistante dans une fiche : erreur | à écrire |
| AUD-DOC-48 | contrôle | `node scripts/verifier-docs.mjs` sans erreur après repointage (règle D1 active) | à faire |
| Q-1 (matrices des fiches) | contrôle | `verifier-docs` (règle D1) sur les preuves réécrites ; recherche des formes anciennes vide (tâche 2.4) | à faire |
| AUD-DOC-44, AUD-DOC-07 | revue, contrôle | relecture contre les preuves de `tasks.md` ; `verifier-docs` (RI-7 à RI-13, statut de tâche cité) | à faire |
| AUD-DOC-47 | revue | relecture contre le code cité | à faire |
| AUD-DOC-49 | revue | relecture contre le workflow, les scripts et `git ls-files .claude/agent-memory` | à faire |

## Documentation durable impactée

- Fiches et documents de proposal.md, « Inclus ».
- `/docs/specifications/guide-openspec-detailed-uml.md` (« Ce que contrôle `scripts/verifier-docs.mjs` ») et l'en-tête de `scripts/verifier-docs.mjs` : forme des ancres contrôlées.
- Inventaire `/docs/architecture/diagrams/README.md` : diagramme de §6.7 identifié (tâche 5.2).

## Questions ouvertes

Aucune : Q-1 à Q-3 de proposal.md sont tranchées [DÉCISION — décision du porteur du projet, 2026-12-05] ; Q-1 ajoute la tâche 2.4, Q-2 et Q-3 ferment Q-ABO-2 et Q-INV-3 dans la tâche 3.1.
