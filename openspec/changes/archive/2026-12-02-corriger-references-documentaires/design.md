# Conception : corriger les références documentaires

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — outillage documentaire et corrections de texte ; seules les sections utiles sont remplies.

## Contexte technique

- `scripts/verifier-docs.mjs` contrôle le README racine, les README des sous-projets et le Markdown de `docs/` et `openspec/`, hors `openspec/schemas`, `openspec/changes/archive` et `docs/audit` (`EXCLUS`, `:37-40`) [EXISTANT]. Pour chaque fichier : liens internes et ancres de titres (`verifierLiens`), chemins cités entre accents graves (`verifierCheminsCites`, qui retire ancre et numéro de ligne via `cheminsCites`, `:157-171`), blocs de code (`verifierBlocs`, qui refuse PlantUML et les types Mermaid inconnus et collecte les blocs Mermaid pour `--rendu`) ; puis identifiants d'exigences et matrices de traçabilité des changements actifs [EXISTANT — `scripts/verifier-docs.mjs:336-382`].
- Les fonctions pures sont exportées et testées par `scripts/verifier-docs.test.mjs` (4 tests) ; l'intégration continue exécute `node --test scripts/*.test.mjs` puis `node scripts/verifier-docs.mjs --rendu` [EXISTANT — `.github/workflows/integration-continue.yml:132`, `:141`].
- Dans un `sequenceDiagram`, « ; » sépare deux instructions : un « ; » dans le texte d'un message (`A->>B: …`) ou d'une note (`Note over A: …`) coupe la ligne et fait échouer le rendu ; c'est la cause des quatre échecs relevés et de l'échec de D-19 déjà corrigé [EXISTANT — AUD-DOC-28 ; relevé du 2026-11-29].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-DOC-27, AUD-DOC-07 et AUD-DOC-28.

## Objectifs et non-objectifs

**Objectifs :**
- Une référence `Fichier.java#méthode` qui ne désigne plus de méthode fait échouer le contrôle.
- Un « ; » de séquence fait échouer le contrôle partout, archives comprises, sans dépendre de `mmdc`.
- Le registre et les fiches disent l'état des tâches et des capacités que montrent `tasks.md` et le code.

**Non-objectifs :**
- Contrôler liens et chemins des archives.
- Réécrire le sens d'un document archivé.
- Couvrir d'autres langages que Java pour les ancres de méthode (aucune autre forme `fichier#méthode` relevée par l'audit sur 18 références).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `scripts/verifier-docs.mjs` (outillage, hors arc42 §5) | trois règles nouvelles (D1, D2, D3) | parcourir les archives pour les liens et chemins | modifié |
| `scripts/verifier-docs.test.mjs` | tests des fonctions pures des trois règles | dépendre du dépôt réel pour les cas négatifs | modifié |

## Modèle de domaine et invariants

Non applicable — aucun modèle. Invariants vérifiables :
- RD-1 : tout chemin cité `<chemin>.java#<nom>` hors archives et audits désigne un fichier qui contient une déclaration de méthode `<nom>(`.
- RD-2 : aucun message ni aucune note d'un `sequenceDiagram` du dépôt, archives comprises, ne contient « ; ».
- RD-3 : une tâche `N.M` citée « cochée » ou « décochée » dans `/docs/specifications/README.md` avec le nom d'un changement a cet état dans le `tasks.md` de ce changement (actif ou archivé).

## Traitements et interactions

### DC-1 — Parcours du contrôle documentaire après le changement

Question : quels fichiers reçoivent quelles règles ? Type : organigramme (flowchart). Vue cible. Concerne AUD-DOC-27, AUD-DOC-07, AUD-DOC-28.

```mermaid
flowchart TD
    A[Fichiers Markdown du dépôt] --> B{Archive de changement ou audit daté ?}
    B -->|non| C[Liens, ancres de titre, chemins cités]
    C --> D[Ancre de méthode Java, RD-1]
    D --> E[Blocs : PlantUML refusé, type Mermaid connu]
    E --> F[Point-virgule de séquence, RD-2]
    B -->|archive de changement| F
    B -->|audit daté| G[Aucun contrôle]
    F --> H[Identifiants, matrices, statut de tâche cité RD-3]
    H --> I[Rendu mmdc si option rendu, hors archives]
```

Explication : les archives n'entrent que dans la règle de syntaxe Mermaid ; les audits datés restent hors contrôle, comme aujourd'hui.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable — interface en ligne de commande inchangée (`node scripts/verifier-docs.mjs [--rendu]`, code 0 ou 1) ; seules de nouvelles lignes `ERREUR` peuvent apparaître.

## Persistance et intégrité

Non applicable — aucune migration.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Non applicable.

## Gestion des erreurs et reprise

Chaque violation produit une ligne `ERREUR <fichier>:<ligne> <motif>` et le code de sortie 1, comme les règles existantes.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable — lecture d'un fichier Java par ancre citée (18 références relevées par l'audit) et d'un `tasks.md` par tâche citée.

## Compatibilité, migration et retour arrière

Les trois règles peuvent révéler d'autres écarts que ceux de l'audit (l'audit n'a trouvé qu'une ancre rompue sur 18) ; ils sont corrigés dans la même tâche. Retour arrière : `git revert`.

## Décisions, alternatives et compromis

### D1 — Ancre de méthode Java

- **Statut** : [PROPOSITION] — action d'AUD-DOC-27.
- **Choix** : une fonction pure exportée renvoie, pour une ligne, les couples (chemin, ancre) cités ; pour un chemin existant se terminant par `.java` avec une ancre, le contrôle cherche dans le fichier une déclaration `\b<ancre>\s*\(` hors commentaire de ligne. Ancre absente ⇒ `ERREUR … méthode introuvable : <chemin>#<ancre>`.
- **Justification** : forme exacte des 18 références relevées ; la recherche textuelle suffit pour une méthode de test JUnit et évite un analyseur Java.
- **Alternatives écartées** : interdire les ancres de méthode — perd une preuve précise ; analyser le Java — coût sans gain pour ce besoin.
- **Compromis** : une méthode homonyme dans une autre classe du même fichier passerait ; risque faible.
- **ADR** : non : décision locale.

### D2 — Statut d'une tâche citée dans le registre

- **Statut** : [PROPOSITION] — action d'AUD-DOC-07, réduite à une forme reconnaissable.
- **Choix** : dans `/docs/specifications/README.md`, une phrase « Tâche N.M cochée » ou « Tâche N.M décochée » rattachée au changement du paragraphe (dernier lien `/openspec/changes/…` qui la précède dans le même paragraphe) est comparée à la case `- [ ] N.M` ou `- [x] N.M` du `tasks.md` de ce changement ; une citation sans changement identifiable est un avertissement.
- **Justification** : c'est la forme de l'écart relevé (`README.md:206`) ; une règle plus générale (toute mention d'une tâche dans tout fichier) produirait des faux positifs sur des textes narratifs.
- **Alternatives écartées** : retirer du registre toute mention d'état de tâche — le registre perd l'information de couverture qu'il porte ; ne rien contrôler — l'écart se reforme à chaque lot.
- **Compromis** : seule la forme normalisée est contrôlée ; la tâche 2.1 réécrit le paragraphe dans cette forme.
- **ADR** : non : décision locale.

### D3 — « ; » de séquence, archives comprises

- **Statut** : [PROPOSITION] — action d'AUD-DOC-28 (option « règle statique »).
- **Choix** : pour chaque bloc `sequenceDiagram`, toute ligne de message (flèche `->>`, `-->>`, `->`, `-->`, `-x`, `--x`, `-)`, `--)` suivie de « : ») ou de note (`Note … :`) dont le texte après le premier « : » contient « ; » est une erreur. La règle s'applique aux blocs Mermaid des fichiers déjà contrôlés et à ceux de `openspec/changes/archive/` ; liens et chemins des archives restent exclus.
- **Justification** : la cause connue de tous les échecs relevés ; la règle est rapide, ne demande pas `mmdc` et couvre les archives, que l'inventaire des diagrammes désigne comme seul emplacement des DC (`/docs/architecture/diagrams/README.md:59`).
- **Alternatives écartées** : étendre le rendu `--rendu` aux archives — 63 blocs de plus rendus par un navigateur à chaque construction, pour une seule cause d'échec connue ; ne rien contrôler dans les archives — les DC archivés restent sans garde.
- **Compromis** : une autre erreur de syntaxe dans une archive ne serait vue que par un rendu ponctuel ; la tâche 3.3 l'exécute une fois.
- **ADR** : non : décision locale.

### D4 — Correction des quatre blocs archivés

- **Statut** : [PROPOSITION] — action d'AUD-DOC-28.
- **Choix** : remplacer « ; » par « , » (ou scinder le message en deux) dans `durcir-autorisations-et-debits/design.md:66`, `extraire-noyau-commun/design.md:146`, `retenir-importer-et-paginer/design.md:118` et dans la note de `accelerer-requetes-chaudes/design.md:98` ; aucun autre changement du document.
- **Justification** : correction de forme qui rend le diagramme lisible sans altérer la conception archivée.
- **Alternatives écartées** : laisser les archives en l'état — le DC reste illisible là où il est seul consigné.
- **Compromis** : un document archivé est modifié ; le commit le dit (« correction de forme Mermaid, AUD-DOC-28 »).
- **ADR** : non.

## Risques

- La règle D1 révèle d'autres ancres rompues → corrigées dans la tâche 1.3.
- La règle D3 révèle d'autres « ; » (docs ou archives) → corrigés dans la tâche 3.2, par la même correction de forme.
- `actualiser-arc42-et-points-entree` modifie le même script → appliquer ce changement d'abord.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (lignes fautives au lieu des lignes d'ouverture, « ; » dans une note, nom de la méthode valide, statut « implémentée, non archivée » non repris).

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-DOC-27 | unitaire (script) | test de `scripts/verifier-docs.test.mjs` : ancre existante acceptée, ancre absente relevée ; essai d'une ancre inexistante injectée dans un fichier contrôlé : erreur | à écrire |
| AUD-DOC-07 | unitaire (script), revue | test : « Tâche 3.1 décochée » contre `- [x] 3.1` relevé ; registre et fiche relus | à écrire |
| AUD-DOC-28 | unitaire (script), rendu | test : message et note avec « ; » relevés, sans « ; » acceptés ; rendu ponctuel `mmdc` des quatre `design.md` corrigés | à écrire |

## Documentation durable impactée

- `/docs/specifications/comptes-acces.md`, `/docs/specifications/README.md`, `/docs/specifications/profils-veille.md`.
- `/docs/specifications/guide-openspec-detailed-uml.md` (détail et limites du contrôle), `/docs/specifications/README.md` (« Vérification »), arc42 §8.11 (`/docs/architecture/arc42/08-concepts-transverses.md`, ligne « Outils » de l'intégration continue si elle décrit les règles).
- Quatre `design.md` archivés (blocs Mermaid seulement) ; aucun diagramme d'arc42, inventaire `/docs/architecture/diagrams/README.md` inchangé.

## Questions ouvertes

Aucune.
