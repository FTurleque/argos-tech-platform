# Guide : schéma OpenSpec `detailed-uml`

Le schéma `detailed-uml` est le workflow OpenSpec du projet. Il dérive du schéma officiel `spec-driven` d'OpenSpec 1.14.3 et produit des spécifications en français, aux exigences identifiées, aux scénarios testables, accompagnées de diagrammes Mermaid et d'une traçabilité jusqu'aux preuves.

| Élément | Emplacement |
|---|---|
| Définition du schéma | `/openspec/schemas/detailed-uml/schema.yaml` |
| Modèles des artefacts | `/openspec/schemas/detailed-uml/templates/` |
| Copie de référence du schéma officiel | `/openspec/schemas/detailed-uml/upstream/spec-driven-1.14.3/` |
| Sélection du schéma, contexte et règles | `/openspec/config.yaml` |
| Modèle de fiche capacité | [`_modele-fiche-capacite.md`](_modele-fiche-capacite.md) |
| Contrôle documentaire | `/scripts/verifier-docs.mjs` |

## Workflow

```mermaid
flowchart LR
    P["proposal.md<br/>pourquoi, périmètre, sources"] --> S["specs/&lt;capacité&gt;/spec.md<br/>exigences et scénarios"]
    P --> D["design.md<br/>conception proportionnée"]
    S --> D
    S --> T["tasks.md<br/>tâches + matrice de traçabilité"]
    D --> T
    T --> A["apply<br/>implémentation"]
    T -.->|prévoit| F["/docs/specifications/&lt;capacité&gt;.md<br/>fiche durable + diagrammes métier"]
    T -.->|prévoit| R["/docs/architecture/<br/>arc42, diagrammes, ADR"]
```

Organigramme des dépendances déclarées dans `schema.yaml` (`requires`). Différence avec `spec-driven` : `design` dépend aussi de `specs`, pour que la conception cite les identifiants d'exigences ; `design.md` est toujours produit (les tâches en dépendent) et peut se réduire à « Non applicable » justifié pour un changement documentaire.

## Produire une spécification

Depuis la racine du dépôt :

```bash
openspec new change <change-id> --description "<résumé>"
```

```bash
openspec status --change <change-id>
```

```bash
openspec instructions proposal --change <change-id>
```

Puis, artefact par artefact, `openspec instructions specs|design|tasks --change <change-id>`. Les skills OpenSpec de l'assistant (`openspec-propose`, `openspec-continue-change`, `openspec-ff-change`), installés sur le poste par la CLI (`openspec init --tools claude --scope global`) et mis à jour avec elle (`openspec update`), appellent ces mêmes instructions et utilisent automatiquement le schéma du changement.

Contrôles avant revue :

```bash
openspec validate <change-id> --strict
```

```bash
node scripts/verifier-docs.mjs
```

L'archivage (`openspec archive <change-id>`) n'est lancé que sur décision explicite, après réalisation des tâches et bascule des statuts dans les fiches.

## Vues UML d'un changement

`design.md` porte un tableau « Vues du changement » : une ligne par vue, dessinée ou marquée « Non applicable » avec le fait qui le justifie. Les règles `design` de `/openspec/config.yaml` fixent les vues exigées.

| Ce qui change | Vue | Type Mermaid |
|---|---|---|
| toujours, au niveau « complète » | composants : le changement parmi les parties | `flowchart` à stéréotypes C4 |
| toujours, aux niveaux « complète » et « allégée » | séquence du scénario principal, refus compris | `sequenceDiagram` (UML) |
| script, hook, workflow, règle de décision | activité | `flowchart` |
| modèle de domaine, port, record public | classes | `classDiagram` (UML) |
| cycle de vie, statut | états, échecs compris | `stateDiagram-v2` (UML) |
| table, colonne, contrainte | persistance | `erDiagram` |
| dépendance entre modules | paquets, confrontés à `ModuleBoundariesTest` | `flowchart` |
| acteur, écran, route, outil MCP | cas d'utilisation | `flowchart` |
| conteneur, réseau, volume, port | déploiement | `flowchart` à stéréotypes C4 |
| système externe | contexte | `flowchart` à stéréotypes C4 |

Une vue qui répète une liste, un diagramme de classes sans relation ou un diagramme d'états à deux états sans refus ne se dessine pas : la ligne du tableau le dit.

Chaque vue dessinée nomme sa destination durable, et une tâche de `tasks.md` l'y reporte : `DF-<PRÉFIXE>-<n>` dans la fiche de la capacité, ou `D-<nn>` dans arc42 avec son inventaire. L'archivage ne reporte rien. Les règles de lisibilité sont dans l'[inventaire des diagrammes](../architecture/diagrams/README.md#lisibilité).

Le modèle de `design.md` fournit un squelette par vue, aux noms commençant par « Exemple » : chacun se remplace par la vue réelle ou se supprime.

### Ce que contrôle `scripts/verifier-docs.mjs`

| Règle | Portée | Limite |
|---|---|---|
| Liens internes, ancres de titre, chemins du dépôt cités en code en ligne | README du dépôt et des sous-projets, `docs/` et `openspec/` hors audits datés et changements archivés | un chemin généré, un motif ou un nom sans extension n'est pas contrôlé |
| Ancre de méthode Java (`scripts/citations-docs.mjs`) : un chemin cité `<fichier>.java#<méthode>`, une classe citée `<Classe>#<méthode>`, `<paquet>/<Classe>#<méthode>` ou `<paquet>.<Classe>#<méthode>`, et `#<méthode>` à la suite d'une classe citée dans la même unité de lecture (avec son ancre, ou sans ancre pour une classe de test ou un fichier `.java`) désignent une source qui déclare `<méthode>(` hors commentaire de ligne ; une classe se cherche dans `argos-server/src/test/java` et `argos-server/src/main/java`, et une classe introuvable ou homonyme sans paquet est une erreur | mêmes fichiers | recherche textuelle d'une déclaration (type de retour puis nom, hors commentaires) : une méthode homonyme d'une autre classe du même fichier passe ; `#m`, `#m()` et `#m:12` sont lues ; une méthode citée sans `#` et les autres langages ne le sont pas |
| Identifiants d'exigences : tout identifiant `<PRÉFIXE>-nn` ou `<PRÉFIXE>-nn-Sn` cité, dont le préfixe est déclaré au registre des spécifications, désigne une exigence ou un scénario d'une spec (principale ou delta) ; une exigence définie dans deux capacités est une erreur, un préfixe déclaré sans exigence un avertissement | mêmes fichiers, hors blocs de code | un identifiant dont le préfixe n'est pas déclaré n'est pas lu |
| Matrice de traçabilité : chaque exigence définie par un changement actif a sa ligne `\| <identifiant> \|` dans le `tasks.md` du changement ; `tasks.md` absent : avertissement | changements actifs | seule la présence de la ligne est lue, pas son contenu |
| Blocs de code : tout bloc est fermé, un bloc `mermaid` n'est pas vide et commence par un type connu (liste `TYPES_MERMAID`), un bloc PlantUML (`plantuml`, `puml`) est interdit (ADR-0005) | mêmes fichiers et `openspec/changes/archive/` | la syntaxe d'un diagramme n'est vue que par le rendu |
| Statut d'une tâche citée : « Tâche N.M cochée » ou « Tâche N.M décochée » dans le registre `docs/specifications/README.md` a l'état de `- [x]` ou `- [ ]` dans le `tasks.md` du dernier changement cité avant elle dans la même ligne de tableau, le même item de liste, le même titre ou le même paragraphe (les blocs de code sont ignorés) ; le chemin du changement se lit avec ou sans « / » initial | registre des spécifications | seule cette forme est lue ; une citation sans changement identifiable est un avertissement |
| « ; » dans un message ou une note d'un `sequenceDiagram` (Mermaid y lit une fin d'instruction) | blocs Mermaid des fichiers contrôlés et de `openspec/changes/archive/` | règle statique sur les messages et les notes (ni `alt`, `loop`, `participant … as`, ni `title`) ; une autre erreur de syntaxe n'est vue que par le rendu |
| Inventaires d'arc42 (`scripts/inventaires-docs.mjs`) : RI-1, le statut de chaque ADR est le même dans son fichier, dans l'index `docs/architecture/adr/README.md` et en §9.1, et chaque ADR a son entrée ; celui d'un ADR historique est le même dans son fichier et dans `docs/project/history/adr/README.md` ; RI-2, chaque fichier de `argos-server/src/main/resources/db/migration` a sa ligne `| V<n> |` en §8.7 et aucune ligne ne désigne un fichier absent ; RI-3, chaque identité `@Scheduled(identity = "…")` du serveur a sa ligne en §8.5 et le décompte « (N tâches) » égale le nombre de lignes ; RI-14, chaque propriété d'adresse sortante du serveur (`argos.…url`, dans `application.properties` ou un `@ConfigProperty`) est rattachée à une interface de la table `INTERFACES_SORTANTES` ou en est exclue avec son motif, et chaque interface de la table est nommée en §3.5 et dans une ligne `B<n>` du tableau des frontières de D-12, « GitHub Releases » ne valant pas pour la forge GitHub ; RI-15, la plage `V1 à V<n>` de la ligne D-13 de `docs/architecture/diagrams/README.md` va jusqu'à la dernière migration ; RI-16, un skill cité par `CLAUDE.md` ou `.claude/` (« skill `nom` ») est défini sous `.claude/skills/`, déclaré avec son origine dans le tableau « Skills du poste » de `.claude/README.md`, ou fourni par un plugin activé | `docs/architecture/adr/`, `09-decisions.md`, `08-concepts-transverses.md`, `03-contexte-perimetre.md`, `d-12-frontieres-confiance.md`, `docs/architecture/diagrams/README.md`, `CLAUDE.md`, `.claude/` hors `agent-memory/` | une annotation `@Scheduled` sans identité littérale (calculée ou absente) n'est pas vue et une annotation en commentaire est comptée ; un statut illisible et un numéro ou une identité listés deux fois sont des écarts ; le contenu des colonnes rédigées n'est pas contrôlé ; RI-14 ne voit ni un hôte réglé par une liste, ni l'adresse d'un utilisateur ou du client desktop, ni une propriété absente d'`application.properties` que le code nomme par une constante ou un `@ConfigMapping` ; elle ne lit ni les nœuds ni les flux du diagramme D-12 ; RI-16 ne voit pas un skill nommé sans le mot « skill » et ne vérifie pas qu'il est installé |
| Tag d'image PostgreSQL cité (RI-4) : tout `postgres:<n>` du README racine et de `docs/` porte la version majeure de `compose.yaml` | README racine et Markdown de `docs/` hors audits datés et rapports du superviseur | seuls les tags numériques d'image sont lus (`postgres:latest`, `postgres:alpine`, un nom composé comme `argos-postgres:17` et un port comme `postgres:5432` ne le sont pas) : la prose « PostgreSQL 18 » et les fichiers qui ne sont pas du Markdown ne le sont pas ; les changements OpenSpec, qui racontent l'historique, sont exclus |
| Registre des spécifications contre le dépôt (RI-5, RI-6) : la ligne de chaque capacité cite les changements actifs qui portent un delta de sa spec ; dans le tableau « Inventaire OpenSpec », le nombre et les noms des specs de référence, des changements actifs et des changements archivés sont ceux des dossiers de `openspec/`, sans nom absent, périmé ou répété, et seuls des changements actifs sont cités « en cours » | `docs/specifications/README.md` | le nombre d'exigences (`openspec list --specs`) et le contenu des colonnes rédigées ne sont pas contrôlés ; un changement actif sans delta de spec n'a pas de ligne de capacité à citer |
| Statuts recopiés (`scripts/statuts-docs.mjs`) : RI-7, un statut cité à côté d'un identifiant d'ADR, écrit nu, dans un lien, entre accents graves ou en gras, est celui du fichier de l'ADR, de même qu'un statut placé dans une cellule de tableau avant celle du seul ADR de la ligne ; RI-8, la décision d'un ADR accepté n'ouvre aucune ligne ni aucun item par « Proposition » ou « [PROPOSITION] » ; RI-9, un changement dit « non archivé », « actif » ou « en cours » (`nom` suivi de son statut, « changement actif `nom` », ligne de tableau « Changement actif ») n'est pas archivé, et un changement dit « archivé » n'est pas actif ; RI-10, l'en-tête d'une fiche cite chaque changement qui porte un delta de sa capacité | RI-7 et RI-9 : fichiers contrôlés hors baselines, RI-9 hors documents de changement ; RI-8 : fichiers d'ADR ; RI-10 : fiches de capacité | seul un statut écrit juste après l'identifiant (espace, virgule, parenthèse, tiret, « est » ou « sont ») est lu, ou, dans un tableau, en tête d'une cellule placée avant celle du seul ADR de la ligne ; celui d'un point d'ADR ne l'est pas |
| Versions recopiées (`scripts/versions-docs.mjs`) : RI-11, une version écrite à la suite du nom d'un composant suivi (liste `COMPOSANTS`) est celle du pom, du verrou npm ou de `compose.yaml` ; RI-12, un tag d'une image du dépôt (hors PostgreSQL, RI-4) est employé par un `Dockerfile` ou un fichier Compose ; RI-13, une entrée « paquet version » d'un NOTICE est celle d'un verrou, polices `@fontsource` exceptées (`argos-ui/tests/polices.test.mjs`) | fichiers contrôlés hors ADR, baselines et documents de changement, et NOTICE des sous-projets | une version sans nom de composant n'est pas lue ; une ligne « relevé le (ou du) AAAA-MM-JJ » garde la version observée à cette date (RI-11, RI-12) ; une version citée comme repère à la suite d'un nom (« depuis… », version affectée par un avis) se lit comme une recopie |
| Rendu Mermaid avec `--rendu` | blocs Mermaid des fichiers contrôlés et de `openspec/changes/archive/` | exige `mmdc` ; erreur s'il est absent |

Les archives de changements n'ont ni liens ni chemins contrôlés. Leurs blocs de code (type Mermaid, clôture) et le « ; » de séquence le sont, et `--rendu` rend leurs diagrammes ([DÉCISION] du porteur du projet, 2026-12-02, pour le rendu). Les audits datés ne sont pas contrôlés.

## Contraintes de format vérifiées sur OpenSpec 1.14.3

Comportements constatés dans une copie isolée du dépôt (validation stricte puis archivage) :

| Constat | Conséquence dans le schéma |
|---|---|
| Une section `##` autre que `Purpose` et les sections de delta est ignorée par l'archivage (avertissement, échec en `--strict`) | le contexte fonctionnel et les diagrammes vont dans la fiche durable |
| `## Why` et `## What Changes` sont exigés dans `proposal.md` ; `## Why — Pourquoi` est accepté | en-têtes bilingues dans le modèle |
| Une exigence sans `MUST` ni `SHALL` déclenche un avertissement (échec en `--strict`) | « DOIT (MUST) », « NE DOIT PAS (MUST NOT) » |
| `**GIVEN**` et `**AND**` sont acceptés dans les scénarios | scénarios GIVEN / WHEN / THEN / AND |
| Le contenu d'un scénario (y compris un bloc Mermaid) est recopié tel quel dans la spec principale | possible, mais réservé aux cas où le diagramme est propre au scénario |
| `Purpose` est recopié dans une nouvelle spec principale | `Purpose` porte le lien vers la fiche durable |
| Un lien relatif ne survit pas : le delta (`openspec/changes/<id>/specs/<cap>/`) et la spec principale (`openspec/specs/<cap>/`) n'ont pas la même profondeur | liens écrits depuis la racine du dépôt (`/docs/...`), interprétés par GitHub et par le script de contrôle |
| Une section ajoutée à la main après `## Requirements` dans une spec principale est conservée lors d'un archivage MODIFIED | possible pour des références durables, à éditer directement dans la spec principale |
| Après archivage, le dossier du changement part sous `openspec/changes/archive/<date>-<id>/` : les liens des fiches vers le changement cassent | étape « repointer les liens » dans `## Workflow follow-up` ; `node scripts/verifier-docs.mjs` les signale |
| Le format RENAMED `- FROM:` / `- TO:` avec en-têtes entre accents graves fonctionne | repris dans le modèle |

`openspec new change` affiche « with schema 'spec-driven' » mais écrit `schema: detailed-uml` dans `.openspec.yaml` lorsque `config.yaml` sélectionne `detailed-uml` ; `openspec status` confirme le schéma réellement utilisé.

## Identifiants et traçabilité

- Exigence : `<PRÉFIXE>-<NN>` dans l'en-tête `### Requirement:` ; scénario : `<PRÉFIXE>-<NN>-S<n>`.
- Les préfixes sont enregistrés dans le [registre des capacités](README.md#registre-des-capacités-et-des-préfixes) ; un préfixe ou un identifiant retiré n'est jamais réutilisé.
- Diagrammes : `DF-<PRÉFIXE>-<n>` (métier, fiches), `DC-<n>` (conception, `design.md` du changement), `D-<nn>` (architecture, arc42).
- Chaîne de traçabilité : exigence → scénario → section de conception ou diagramme → tâche → test ou preuve, tenue dans la matrice de `tasks.md` puis reportée dans la fiche à l'archivage.

## Maintenir `config.yaml`

`/openspec/config.yaml` porte ce qui est propre au projet : contexte, carte des parties, invariants, effets en chaîne, faits constatés datés, règles par artefact. OpenSpec l'injecte dans chaque instruction.

- Chaque règle est un bloc `>-`. Dans un scalaire nu, un deux-points suivi d'un espace crée une clé et un astérisque en tête crée un alias : OpenSpec ignore alors les règles, avec un simple avertissement.
- Le contexte cite ses sources au lieu de les recopier : une règle vit dans `.claude/rules/`, une décision dans un ADR, une version dans le `pom.xml` ou le `package.json`.
- Un fait constaté porte sa date et sa mesure ; il se relit avant de s'y appuyer.
- Vérifier après chaque modification que les règles sont bien transmises :

  ```bash
  openspec instructions design --change <change-id> --json
  ```

  La réponse porte une entrée `rules` par règle de l'artefact et le `context` entier.

## Maintenir le schéma

1. Modifier `schema.yaml` ou un modèle, en gardant alignées l'instruction et la structure du modèle (aucune consigne de concision contraire aux sections attendues).
2. Valider :

   ```bash
   openspec schema validate detailed-uml
   ```

3. Vérifier les instructions réellement transmises sur un changement existant :

   ```bash
   openspec instructions specs --change <change-id>
   ```

4. Rejouer le parcours de création, validation stricte et archivage dans une copie temporaire du dossier `openspec/` (jamais sur un changement réel), puis contrôler la spec principale produite.

`openspec schema validate` ne détecte pas un champ mal orthographié (il est ignoré) : relire tout champ ajouté dans `schema.yaml` (référence : [schema.yaml](https://openspec.dev/docs/schemas/schema-yaml)).

## Comparer avec une nouvelle version du schéma officiel

Un fork ne reçoit pas les évolutions de `spec-driven` : `openspec update` ne touche pas `openspec/schemas/`. Procédure lors d'une montée de version d'OpenSpec :

1. Dans une copie temporaire du dépôt, créer une copie du nouveau schéma officiel :

   ```bash
   openspec schema fork spec-driven spec-driven-upstream
   ```

2. Comparer l'ancienne référence et la nouvelle pour isoler les évolutions officielles :

   ```bash
   git diff --no-index openspec/schemas/detailed-uml/upstream/spec-driven-1.14.3 openspec/schemas/spec-driven-upstream
   ```

3. Comparer la référence et la personnalisation pour rappeler les écarts propres au projet :

   ```bash
   git diff --no-index openspec/schemas/detailed-uml/upstream/spec-driven-1.14.3 openspec/schemas/detailed-uml --stat
   ```

4. Reporter dans `detailed-uml` les évolutions officielles utiles (nouveaux champs, nouvelles règles de validation, formats), remplacer le dossier `upstream/` par la nouvelle version, puis valider et rejouer le parcours de l'étape 4 de la section précédente.

## Limites

- Une validation OpenSpec réussie prouve la structure, pas la complétude des règles métier : la revue sémantique reste humaine.
- Le script de contrôle vérifie la présence et le type déclaré des blocs Mermaid, pas leur rendu ; le rendu se vérifie avec un moteur Mermaid (voir le script, option `--rendu`).
- Les fiches ne sont pas mises à jour par OpenSpec : leur cohérence repose sur les tâches et sur la revue.
- Aucun contrôle ne vérifie que le tableau « Vues du changement » est rempli ni qu'une vue a atteint sa destination : la revue le lit.
