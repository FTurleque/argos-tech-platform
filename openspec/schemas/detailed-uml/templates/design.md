# Conception : <!-- titre du changement -->

<!--
Niveau (repris de la proposition) : complète | allégée | non applicable.
Une section sans objet porte « Non applicable — <raison> » ; ne pas la remplir de généralités.
Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] (légende : /docs/specifications/README.md#statuts-des-informations).
Noms de composants : ceux de /docs/architecture/arc42/05-vue-blocs.md ; termes : glossaire arc42 §12.
Chaque diagramme Mermaid : identifiant DC-<n>, question posée, type réel (UML, C4, entité-relation, organigramme),
existant (trait plein) ou cible (trait pointillé), exigences concernées, explication sous le diagramme.
Les vues exigées sont fixées par les règles « design » de /openspec/config.yaml ; les parties sont celles de sa carte.
Lisibilité : /docs/architecture/diagrams/README.md, section « Lisibilité ».
-->

**Niveau de conception** : <!-- complète | allégée | non applicable — justification -->

## Contexte technique

<!-- État actuel et contraintes utiles ([EXISTANT] avec preuve, ou « aucune implémentation » le cas échéant). Renvoyer à proposal.md pour la motivation. -->

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| <!-- PRÉFIXE-NN --> | <!-- § --> | <!-- DC-n --> |

## Vues du changement

<!--
Niveau « non applicable » : écrire « Non applicable — <raison> » et supprimer le tableau.
Sinon : une ligne par vue, dessinée (identifiant DC-n et section) ou « Non applicable — <fait> ».
Destination durable : DF-<PRÉFIXE>-n dans la fiche de la capacité, ou D-nn dans arc42 ; une tâche de tasks.md l'y reporte.
-->

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Composants | flowchart (composants, stéréotypes C4) | | | | | |
| Séquence nominale et refus | sequenceDiagram (UML) | | | | | |
| Activité ou décision | flowchart (activité) | | | | | |
| Domaine | classDiagram (UML) | | | | | |
| États | stateDiagram-v2 (UML) | | | | | |
| Persistance | erDiagram (entité-relation) | | | | | |
| Paquets | flowchart (paquets) | | | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | | | | | |
| Déploiement | flowchart (déploiement, stéréotypes C4) | | | | | |
| Contexte externe | flowchart (contexte, stéréotypes C4) | | | | | |

## Objectifs et non-objectifs

**Objectifs :**
- <!-- limites propres à la conception -->

**Non-objectifs :**
- <!-- … -->

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| <!-- nom arc42 §5 --> | <!-- … --> | <!-- … --> | <!-- existant / nouveau / modifié --> |

<!-- Squelette à remplacer ou à supprimer : titre = la question traitée, noms réels à la place de chaque « Exemple ». -->

### DC-<n> — Quelles parties le changement touche-t-il, et qui dépend de qui ?

Type : flowchart (composants, stéréotypes C4) · Portée : <existant | cible | existant et cible> · Exigences : <PRÉFIXE-NN>

```mermaid
flowchart TB
    exempleApi["«Component» api<br/>ExempleResource"]
    exempleService["«Component» impact<br/>ExempleService"]
    exempleNouveau["«Component» impact<br/>ExempleNouveau"]
    exempleBase[("«database»<br/>PostgreSQL")]

    exempleApi -->|appelle| exempleService
    exempleService -->|SQL sous RLS| exempleBase
    exempleService -.->|cible| exempleNouveau
```

<!-- Explication : deux à cinq lignes, ce que le diagramme montre et ce qu'il ne montre pas. -->

<!-- Squelette à remplacer ou à supprimer : titre = la question traitée, noms réels à la place de chaque « Exemple ». -->

### DC-<n> — Quels paquets dépendent l'un de l'autre, et `ModuleBoundariesTest` le permet-il ?

Type : flowchart (paquets) · Portée : <existant | cible | existant et cible> · Exigences : <PRÉFIXE-NN>

```mermaid
flowchart LR
    subgraph moduleA["io.argos.exemplea"]
        paquetA["exemplea.service"]
    end
    subgraph moduleB["io.argos.exempleb"]
        paquetB["exempleb.port"]
    end
    paquetA -->|permis par ALLOWED| paquetB
    paquetA -.->|cible, à ajouter à ALLOWED| paquetB
```

<!-- Explication : deux à cinq lignes, ce que le diagramme montre et ce qu'il ne montre pas. -->

## Modèle de domaine et invariants

<!-- classDiagram si le modèle, un port ou un record public évolue. Lister les invariants testables (INV-1 …). Signaler toute cardinalité non établie. -->

<!-- Squelette à remplacer ou à supprimer : titre = la question traitée, noms réels à la place de chaque « Exemple ». -->

### DC-<n> — Quels types portent la règle, et avec quels invariants ?

Type : classDiagram (UML) · Portée : <existant | cible | existant et cible> · Exigences : <PRÉFIXE-NN>

```mermaid
classDiagram
    class ExempleAgregat {
        <<record>>
        +UUID id
        +ExempleStatut statut
    }
    class ExempleStatut {
        <<enumeration>>
        ACTIF
        REFUSE
    }
    class ExemplePort {
        <<interface>>
        +charger(UUID id) ExempleAgregat
    }
    ExempleAgregat --> "1" ExempleStatut
    ExemplePort ..> ExempleAgregat
```

<!-- Explication : deux à cinq lignes, ce que le diagramme montre et ce qu'il ne montre pas. -->

## Traitements et interactions

<!-- Un sequenceDiagram par scénario principal, de la surface d'entrée jusqu'à la base ou à la sortie, refus en alt. Ni message ni note ne contient « ; ». -->

<!-- Squelette à remplacer ou à supprimer : titre = la question traitée, noms réels à la place de chaque « Exemple ». -->

### DC-<n> — Que se passe-t-il de la demande au résultat, et quand est-ce refusé ?

Type : sequenceDiagram (UML) · Portée : <existant | cible | existant et cible> · Exigences : <PRÉFIXE-NN>

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    autonumber
    actor U as Exemple membre
    participant A as api
    participant S as ExempleService
    participant B as PostgreSQL
    U->>A: demande
    A->>S: demande validée, appelant contrôlé
    alt cas nominal
        S->>B: lecture ou écriture sous RLS
        B-->>S: résultat
        S-->>A: résultat
        A-->>U: 200 et contenu
    else appelant d'un autre espace
        S-->>A: refus
        A-->>U: 404, aucun état modifié
    end
```

<!-- Explication : deux à cinq lignes, ce que le diagramme montre et ce qu'il ne montre pas. -->

## Règles de décision

<!-- Vue d'activité pour une règle de décision, un traitement à embranchements, un script, un hook ou un workflow. -->

<!-- Squelette à remplacer ou à supprimer : titre = la question traitée, noms réels à la place de chaque « Exemple ». -->

### DC-<n> — Comment la décision est-elle prise ?

Type : flowchart (activité) · Portée : <existant | cible | existant et cible> · Exigences : <PRÉFIXE-NN>

```mermaid
flowchart TB
    debut(["Exemple entrée"]) --> lisible{"Entrée lisible ?"}
    lisible -->|non| refus["Refus et motif"]
    lisible -->|oui| conforme{"Règle respectée ?"}
    conforme -->|non| refus
    conforme -->|oui| traite["Exemple traitement"]
    refus --> echec(["Fin en échec"])
    traite --> succes(["Fin en succès"])
```

<!-- Explication : deux à cinq lignes, ce que le diagramme montre et ce qu'il ne montre pas. -->

## Acteurs et cas d'utilisation

<!-- Pour un nouvel acteur, un écran, une route ou un outil MCP : qui peut faire quoi, par quelle surface. -->

<!-- Squelette à remplacer ou à supprimer : titre = la question traitée, noms réels à la place de chaque « Exemple ». -->

### DC-<n> — Qui peut faire quoi, par quelle surface ?

Type : flowchart (cas d'utilisation) · Portée : <existant | cible | existant et cible> · Exigences : <PRÉFIXE-NN>

```mermaid
flowchart LR
    exempleActeur["«Person»<br/>Exemple contributeur"]
    subgraph argos["ARGOS"]
        casUn(["Exemple : déclarer"])
        casDeux(["Exemple : vérifier le droit"])
    end
    exempleActeur -->|IHM| casUn
    casUn -.->|include| casDeux
```

<!-- Explication : deux à cinq lignes, ce que le diagramme montre et ce qu'il ne montre pas. -->

## États et transitions

<!-- stateDiagram-v2 pour tout cycle de vie ou statut introduit ou modifié : transitions d'échec et transitions interdites comprises. -->

<!-- Squelette à remplacer ou à supprimer : titre = la question traitée, noms réels à la place de chaque « Exemple ». -->

### DC-<n> — Par quels états passe l'objet, échecs compris ?

Type : stateDiagram-v2 (UML) · Portée : <existant | cible | existant et cible> · Exigences : <PRÉFIXE-NN>

```mermaid
stateDiagram-v2
    [*] --> ExempleEnAttente
    ExempleEnAttente --> ExempleTraite: traitement réussi
    ExempleEnAttente --> ExempleEnEchec: source indisponible
    ExempleEnEchec --> ExempleEnAttente: reprise
    ExempleTraite --> [*]
```

<!-- Explication : deux à cinq lignes, ce que le diagramme montre et ce qu'il ne montre pas. -->

## Contrats d'interface

<!--
Référencer le contrat exécutable (OpenAPI, schéma MCP, schéma d'événement) plutôt que le recopier.
Pour une API, si applicable :
| Élément | Valeur |
|---|---|
| Opération et chemin | |
| Authentification / autorisations | |
| Champs (requis/facultatifs, types, contraintes) | |
| Exemple de requête / réponse | |
| Erreurs et codes | |
| Pagination, tri, filtrage | |
| Compatibilité et idempotence | |
-->

## Persistance et intégrité

<!-- erDiagram si une table, une colonne ou une contrainte change : clés, unicité, intégrité référentielle, RLS, numéro de migration réservé. -->

<!-- Squelette à remplacer ou à supprimer : titre = la question traitée, noms réels à la place de chaque « Exemple ». -->

### DC-<n> — Quelles données sont écrites, et comment sont-elles liées ?

Type : erDiagram (entité-relation) · Portée : <existant | cible | existant et cible> · Exigences : <PRÉFIXE-NN>

```mermaid
erDiagram
    espace ||--o{ exemple_table : possede
    exemple_table {
        uuid id PK
        uuid espace_id FK
        text statut "NOT NULL"
    }
```

<!-- Explication : deux à cinq lignes, ce que le diagramme montre et ce qu'il ne montre pas. -->

## Transactions, concurrence et idempotence

<!-- Frontières transactionnelles, clés d'idempotence, ordre des événements, verrouillage, rejeu. -->

## Sécurité et isolation

<!-- Authentification, autorisations (RBAC/RLS), classification des données, données envoyées hors du système, secrets, entrées non fiables. -->

## Gestion des erreurs et reprise

<!-- Erreurs transitoires vs permanentes, retry borné, état dégradé, reprise après redémarrage, visibilité des échecs. -->

## Observabilité

<!-- Journaux, métriques, traces, identifiants de corrélation, événements d'exploitation. -->

## Performance et stratégie de mesure

<!-- Cible chiffrée uniquement si elle provient d'une source (citer) ; sinon [QUESTION]. Méthode de mesure. -->

## Compatibilité, migration et retour arrière

<!-- Étapes de déploiement, migration de données, compatibilité des contrats, procédure de retour arrière. -->

## Déploiement et systèmes externes

<!-- Vue de déploiement pour un conteneur, un réseau, un volume ou un port ; vue de contexte pour un système externe (protocole, délai, borne). Partir de D-11 et D-12. -->

<!-- Squelette à remplacer ou à supprimer : titre = la question traitée, noms réels à la place de chaque « Exemple ». -->

### DC-<n> — Où s'exécute chaque processus, et quel système externe intervient ?

Type : flowchart (déploiement et contexte, stéréotypes C4) · Portée : <existant | cible | existant et cible> · Exigences : <PRÉFIXE-NN>

```mermaid
flowchart TB
    subgraph nas["«node» NAS"]
        exempleArgos["«Container»<br/>argos"]
        exempleBase[("«database»<br/>postgres")]
    end
    exempleExterne["«Software System»<br/>Exemple source externe"]
    exempleArgos -->|JDBC| exempleBase
    exempleArgos -.->|HTTPS, délai et taille bornés| exempleExterne
```

<!-- Explication : deux à cinq lignes, ce que le diagramme montre et ce qu'il ne montre pas. -->

## Recherche dans l'existant

<!-- Pour tout mécanisme écrit à la main : ce qui a été cherché (JDK, Quarkus, dépendances déclarées, socle d'ARGOS), dans quelle version, et ce qui n'y a pas été trouvé. « Non applicable » si le changement n'écrit aucun mécanisme. -->

| Besoin | Cherché dans | Version | Résultat |
|---|---|---|---|
| <!-- … --> | <!-- classe ou module inspecté --> | <!-- … --> | <!-- trouvé et réutilisé / absent : ce qui manque --> |

## Décisions, alternatives et compromis

### D1 — <!-- décision -->

- **Statut** : <!-- [DÉCISION] | [PROPOSITION] -->
- **Choix** : <!-- … -->
- **Justification** : <!-- … -->
- **Alternatives écartées** : <!-- option — raison -->
- **Compromis** : <!-- … -->
- **ADR** : <!-- ADR existant, candidat à un nouvel ADR (Proposé), ou « non : décision locale » -->

## Risques

- <!-- [Risque] → atténuation ; lien vers /docs/architecture/risks/register.md si le risque y figure -->

## Écarts code / tests / specs / documentation

<!-- Écart, sources comparées, conséquence, traitement proposé. « Aucun écart constaté » sinon. -->

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| <!-- PRÉFIXE-NN-S1 --> | <!-- unitaire, intégration, contrat, E2E, architecture, revue --> | <!-- test prévu, commande, mesure --> | <!-- à écrire / écrit / exécuté --> |

## Documentation durable impactée

- <!-- /docs/specifications/<capability-path>.md, sections arc42, diagrammes (inventaire), glossaire, ADR -->
- <!-- chaque vue dessinée de « Vues du changement » : sa destination durable et la tâche qui l'y reporte -->

## Questions ouvertes

<!-- Seulement les inconnues qui ne changent ni les specs, ni l'approche, ni les tâches. Les autres sont posées avant de continuer. -->
