# Conception : joindre HEIMDALL depuis un conteneur et borner la lecture

**Niveau de conception** : complète — deux parties sont touchées, la Passerelle IA (`aigateway`) et le Socle du serveur (`commun.http`), et le changement règle où le jeton part en clair.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| IAG-13 | Décisions D1, D2 ; Règles de décision ; Déploiement et systèmes externes | DC-4, DC-5 |
| IAG-14 | Décisions D3, D4 ; Composants ; Traitements et interactions ; Règles de décision | DC-1, DC-2, DC-3 |
| IAG-15 | Décision D5 | — |

## Vues du changement

Une vue reportée garde son numéro `DC` ici ; la fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md) la porte sous DF-IAG-8 (lecture d'une réponse) et DF-IAG-9 (conditions du démarrage).

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Composants | flowchart (composants, stéréotypes C4) | DC-2 | Quels composants lisent une réponse de fournisseur, et par quel service du socle ? | Passerelle IA, Socle du serveur (`commun.http`), HEIMDALL, `ollama` | IAG-14 | D-29 ([arc42 §8.8](/docs/architecture/arc42/08-concepts-transverses.md)), complété de la dépendance des deux adaptateurs vers `LectureBornee` (tâche 1.4) |
| Séquence nominale et refus | sequenceDiagram (UML) | DC-3 | Que se passe-t-il quand un fournisseur répond ses en-têtes puis se fige ? | Passerelle IA, Socle du serveur, fournisseur de modèle | IAG-14 | DF-IAG-8, fiche `passerelle-ia` (tâche 1.3) |
| Activité ou décision | flowchart (activité) | DC-1 | Quelles issues la lecture d'une réponse a-t-elle sous le délai de la demande ? | Passerelle IA, Socle du serveur | IAG-14 | DF-IAG-8, comme DC-3, dont ses trois échecs forment le tableau (tâche 1.3) |
| Activité ou décision | flowchart (activité) | DC-4 | À quelles conditions le serveur démarre-t-il avec HEIMDALL actif ? | Passerelle IA | IAG-13 | DF-IAG-9, fiche `passerelle-ia` (tâche 2.3) |
| Domaine | classDiagram (UML) | — | Non applicable — le changement ajoute l'exception `LectureTropLongue` et le motif `LIEN_INCONNU`, sans relation autre que l'héritage d'`IOException` dit en D4 | — | — | — |
| États | stateDiagram-v2 (UML) | — | Non applicable — aucun cycle de vie ni statut | — | — | — |
| Persistance | erDiagram (entité-relation) | — | Non applicable — aucune table, colonne ni contrainte | — | — | — |
| Paquets | flowchart (paquets) | — | Non applicable — aucune arête de `ALLOWED` ne change : `commun` est un module transverse de `ModuleBoundariesTest`, ouvert aux deux adaptateurs comme à tout module | — | — | — |
| Cas d'utilisation | flowchart (cas d'utilisation) | — | Non applicable — aucun acteur, écran, route ni outil MCP | — | — | — |
| Déploiement | flowchart (déploiement, stéréotypes C4) | DC-5 | Par quelles adresses le conteneur `argos` joint-il HEIMDALL ? | Exploitation et livraison (`compose.yaml`), Passerelle IA, HEIMDALL | IAG-13 | D-11.4, [`d-11-deploiement-cible.md`](/docs/architecture/diagrams/d-11-deploiement-cible.md) (tâche 2.4) |
| Contexte externe | flowchart (contexte, stéréotypes C4) | — | Non applicable — aucun système externe ne s'ajoute : HEIMDALL figure dans D-01.1 et D-12 | — | — | — |

## Composants impactés, responsabilités et frontières

### DC-2 — Quels composants lisent une réponse de fournisseur, et par quel service du socle ?

Type : flowchart (composants, stéréotypes C4) · Portée : existant · Exigences : IAG-14

```mermaid
flowchart TB
    passerelle["«Component» aigateway<br/>PasserelleIa"]
    adaptateurHeimdall["«adapter» aigateway.heimdall<br/>FournisseurHeimdall"]
    adaptateurOllama["«adapter» aigateway.ollama<br/>FournisseurOllama"]
    lecture["«Component» commun.http<br/>LectureBornee"]
    heimdall["«Software System»<br/>HEIMDALL"]
    ollama["«Container»<br/>ollama"]

    passerelle -->|«interface» FournisseurModele| adaptateurHeimdall
    passerelle -->|«interface» FournisseurModele| adaptateurOllama
    adaptateurHeimdall -->|corps lu sous le reste du délai| lecture
    adaptateurOllama -->|corps lu sous le reste du délai| lecture
    adaptateurHeimdall -->|POST /v1/summaries| heimdall
    adaptateurOllama -->|HTTP, réseau ia| ollama
```

Les deux adaptateurs lisent leur réponse par `LectureBornee.octets(flux, tailleMax, echeance)` : la borne en durée vaut pour HEIMDALL comme pour Ollama. `PasserelleIa` ne connaît aucune de ces lectures, elle reçoit une `IOException`. Le diagramme omet `FournisseurModeleParTache`, qui choisit l'adaptateur (DC-2 du changement `fournisseur-heimdall`).

## Traitements et interactions

### DC-3 — Que se passe-t-il quand un fournisseur répond ses en-têtes puis se fige ?

Type : sequenceDiagram (UML) · Portée : existant · Exigences : IAG-14

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    autonumber
    participant App as module appelant
    participant Pass as PasserelleIa
    participant Adapt as FournisseurHeimdall ou FournisseurOllama
    participant Lect as LectureBornee
    participant Ext as fournisseur de modèle
    App->>Pass: demander(DemandeIa)
    Pass->>Adapt: executer(Requete)
    Adapt->>Ext: POST sous le délai de la demande
    alt en-têtes absents au délai
        Adapt-->>Pass: HttpTimeoutException, ou PanneComptee pour HEIMDALL
        Pass-->>App: INDISPONIBLE, quota compté
    else statut 200, en-têtes reçus
        Adapt->>Lect: octets(flux, taille max, reste du délai)
        alt corps complet
            Lect-->>Adapt: octets
            Adapt-->>Pass: Reponse
            Pass-->>App: suite de la demande
        else corps figé, échéance atteinte
            Lect->>Ext: flux fermé par la minuterie
            Lect-->>Adapt: LectureTropLongue
            Adapt-->>Pass: IOException
            Pass-->>App: INDISPONIBLE, quota compté
        end
    end
```

La séquence part d'une connexion établie : une connexion impossible reste comptée pour HEIMDALL (`PanneComptee`, BE-0052, point 4) et rend le quota pour Ollama (DF-IAG-6 de la fiche). L'échéance de lecture est le délai de la demande moins le temps passé jusqu'aux en-têtes : le délai borne la demande entière (D3). Le fournisseur ne reçoit la demande qu'une fois (IAG-14-S1). Une réponse au-delà de la taille maximale lève `ReponseTropVolumineuse`, avec la même issue pour l'appelant (DC-1). La séquence ne reprend pas les contrôles qui précèdent l'appel, décrits par DF-IAG-3 de la fiche.

## Règles de décision

### DC-1 — Lecture de la réponse sous le délai de la demande

Type : flowchart (activité) · Portée : existant · Exigences : IAG-14

```mermaid
flowchart TD
    A[Fournisseur : demande envoyée, délai de la demande] --> B{En-têtes reçus avant le délai ?}
    B -- non --> C[HttpTimeoutException]
    B -- oui --> D[Lecture du corps sous le reste du délai]
    D -- corps complet et sous la taille maximale --> E[Réponse lue]
    D -- au-delà de la taille maximale --> F[ReponseTropVolumineuse]
    D -- échéance atteinte, flux fermé --> G[LectureTropLongue]
```

Les trois échecs d'une demande transmise sont des `IOException` ordinaires : la passerelle traduit chacune en « indisponible », quota compté. Pour HEIMDALL, `HttpTimeoutException` est la cause d'une `PanneComptee`.

### DC-4 — À quelles conditions le serveur démarre-t-il avec HEIMDALL actif ?

Type : flowchart (activité) · Portée : existant · Exigences : IAG-13

```mermaid
flowchart TB
    debut(["Démarrage du serveur"]) --> actif{"HEIMDALL actif ?"}
    actif -->|non| inerte(["Démarre sans rien vérifier"])
    actif -->|oui| hotes{"Chaque hôte déclaré<br/>a un motif admis ?"}
    hotes -->|non| refus(["Démarrage refusé"])
    hotes -->|oui| adresse{"Adresse http(s)<br/>sans identifiants ?"}
    adresse -->|non| refus
    adresse -->|oui| clair{"https, boucle locale<br/>ou hôte déclaré ?"}
    clair -->|non| refus
    clair -->|oui| reste{"Jeton visible et délai<br/>de plus de 30 s ?"}
    reste -->|non| refus
    reste -->|oui| pret(["Démarre, client HEIMDALL créé"])
```

L'ordre est celui de `FournisseurHeimdall.initialiser`. Désactivé, HEIMDALL ne contrôle rien, déclaration comprise (D2).

| Contrôle | Règle | Exigence |
|---|---|---|
| Motif d'un hôte de `argos.ia.heimdall.hotes-http` | libellé `[a-z0-9-]` de 63 caractères au plus, sans point et autre qu'un nombre seul (décimal ou `0x…`), ou `host.docker.internal` ; une entrée vide est ignorée | IAG-13-S3 |
| Adresse en clair | `http` admis vers `127.0.0.1`, `localhost`, `[::1]` ou un hôte déclaré ; `https` toujours admis | IAG-13-S1, IAG-13-S2 |
| Jeton et délai | contrôles d'IAG-10-S3, inchangés | IAG-10-S3 |

Le contrôle des liens d'un résumé (IAG-15) n'a pas de vue : `ValidationSortie.valider` rejette avec `LIEN_INCONNU` un résumé dont un lien manque à toutes les entrées, sans autre embranchement.

## Déploiement et systèmes externes

### DC-5 — Par quelles adresses le conteneur `argos` joint-il HEIMDALL ?

Type : flowchart (déploiement, stéréotypes C4) · Portée : existant et cible · Exigences : IAG-13

```mermaid
flowchart TB
    subgraph hote["«node» Hôte Docker"]
        subgraph projet["Projet compose argos"]
            argos["«Container»<br/>argos"]
            ollama["«Container»<br/>ollama"]
        end
        heimdallHote["«Software System»<br/>HEIMDALL sur l'hôte<br/>boucle locale, port 8085"]
        heimdallService["«Container»<br/>heimdall<br/>autre projet compose"]
    end
    argos -->|réseau ia| ollama
    argos -.->|http://host.docker.internal:8085| heimdallHote
    argos -.->|http://heimdall:8085| heimdallService
```

En trait plein, ce que `compose.yaml` déploie : `argos` et `ollama` sur le réseau interne `ia`. En pointillé, les deux chemins que la déclaration d'un hôte ouvre : `compose.yaml` ne rattache `argos` à aucun réseau de HEIMDALL et ne déclare pas l'alias `host.docker.internal`, ce rattachement dépend du déploiement du porteur (tâche 2.4 de `recetter-deploiement-nas-et-postes`). Dans un conteneur, la valeur par défaut `http://127.0.0.1:8085` désigne le conteneur lui-même.

| Adresse réglée | Valeur de `ARGOS_IA_HEIMDALL_HOTES_HTTP` | Où va le jeton |
|---|---|---|
| `http://127.0.0.1:8085` | vide | boucle locale du processus `argos` |
| `http://host.docker.internal:8085` | `host.docker.internal` | hôte Docker |
| `http://heimdall:8085` | `heimdall` | conteneur du réseau partagé |
| adresse `https` | vide | hôte de l'adresse, chiffré |

## Décisions

- **D1 Hôtes en clair déclarés** : `argos.ia.heimdall.hotes-http` est une liste, vide par défaut. Un hôte déclaré est un libellé de service (`[a-z0-9-]`, 63 caractères au plus, sans point) ou `host.docker.internal` : un nom sans point ne peut pas désigner un site public, et l'alias de l'hôte reste sur la machine. Adresses IP (y compris en un seul nombre, décimal ou hexadécimal, qu'un résolveur peut lire comme une IPv4), noms pointés, jokers, schémas et ports refusent le démarrage. La boucle locale reste admise sans déclaration ; `https` n'est pas concerné.
- **D2 Validation au démarrage seulement** : désactivé, HEIMDALL ne vérifie rien, déclaration comprise (IAG-10-S3).
- **D3 Lecture bornée en durée** : `LectureBornee.octets(flux, tailleMax, echeance)` programme la fermeture du flux à l'échéance sur un fil démon unique ; la lecture bloquée échoue, `LectureTropLongue` est levée. L'échéance de lecture est le reste du délai de la demande après la réception des en-têtes : le délai borne la demande entière.
- **D4 Issue ordinaire** : `LectureTropLongue` est une `IOException` ordinaire, non un refus antérieur à l'inférence : le fournisseur a pu commencer, le quota reste compté, aucune répétition.
- **D5 Caractérisation de la validation** : `ValidationSortieAvisHostilesTest` constate la phrase injectée sans la durcir et vérifie le rejet des liens absents des entrées (IAG-15, décision Q-1). Le lien entier du résumé est comparé aux liens des entrées, extraits de la même façon : un lien tronqué ou prolongé est inconnu.
