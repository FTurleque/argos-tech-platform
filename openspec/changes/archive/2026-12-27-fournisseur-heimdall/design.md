# Conception : fournisseur HEIMDALL

**Niveau de conception** : complète — le port public `FournisseurModele` change, un système externe s'ajoute (HEIMDALL) et la décision porte un ADR ([BE-0052](/docs/architecture/adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md), Accepté).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| IAG-10 | Décisions D1, D3 ; Composants ; Modèle de domaine ; Traitements et interactions | DC-1, DC-2, DC-3, DC-4 |
| IAG-11 | Décisions D2, D4, D5 ; Règles de décision ; Traitements et interactions | DC-1, DC-3, DC-4 |
| IAG-12 | Décision D1 ; Règles de décision | DC-1 |

## Vues du changement

Une vue reportée garde son numéro `DC` ici et porte un numéro `DF-IAG-n` dans la fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md).

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Composants | flowchart (composants, stéréotypes C4) | DC-2 | Où se place l'adaptateur HEIMDALL parmi les parties, et qui dépend de qui ? | Passerelle IA (`aigateway`), Alertes et diffusion, Veille web et recherche, Socle du serveur (`audit`), Exploitation et livraison (`ollama`) | IAG-10, IAG-12 | D-29 ([arc42 §8.8](/docs/architecture/arc42/08-concepts-transverses.md)) et D-12 (franchissement B8) : reporté (tâche 4.2) |
| Séquence nominale et refus | sequenceDiagram (UML) | DC-3 | Que se passe-t-il d'une demande de résumé à la réponse de HEIMDALL, et que devient le quota à chaque refus ? | Passerelle IA, HEIMDALL | IAG-10, IAG-11 | [DF-IAG-7](/docs/specifications/passerelle-ia.md#df-iag-7--comment-un-résumé-passe-t-il-par-heimdall-), fiche `passerelle-ia` : reporté (tâche 2.6) |
| Activité ou décision | flowchart (activité) | DC-1 | Quel fournisseur sert la tâche, et le quota est-il rendu ? | Passerelle IA | IAG-10, IAG-11, IAG-12 | [DF-IAG-6](/docs/specifications/passerelle-ia.md#df-iag-6--quel-fournisseur-sert-une-demande-et-que-devient-son-quota-), fiche `passerelle-ia` : reporté (tâche 2.5) |
| Domaine | classDiagram (UML) | DC-4 | Quels types portent le contrat du fournisseur, et quel refus rend le quota ? | Passerelle IA | IAG-10, IAG-11 | D-29 ([arc42 §8.8](/docs/architecture/arc42/08-concepts-transverses.md)), complété de `RefusAvantInference`, de `PanneComptee`, de `Requete` et de `nom(tache)` : reporté (tâche 1.4) |
| États | stateDiagram-v2 (UML) | — | Non applicable — aucun cycle de vie : `argos.ia.heimdall.active` est lue à chaque requête, sans état conservé | — | — | — |
| Persistance | erDiagram (entité-relation) | — | Non applicable — aucune table, colonne ni contrainte : la colonne `fournisseur` du journal des appels reçoit la valeur `HEIMDALL` | — | — | — |
| Paquets | flowchart (paquets) | — | Non applicable — aucune arête de `ALLOWED` ne change : `aigateway.heimdall` est un sous-paquet d'`aigateway`, fermé aux autres modules par `seuleLaPasserelleConnaitLeFournisseur` de `ModuleBoundariesTest` | — | — | — |
| Cas d'utilisation | flowchart (cas d'utilisation) | — | Non applicable — aucun acteur, écran, route ni outil MCP : le fournisseur se règle par la configuration | — | — | — |
| Déploiement | flowchart (déploiement, stéréotypes C4) | — | Non applicable — aucun service, réseau, volume ni port de `compose.yaml` : le service `argos` reçoit les variables `ARGOS_IA_HEIMDALL_*`, et D-11 place HEIMDALL hors du projet compose | — | — | — |
| Contexte externe | flowchart (contexte, stéréotypes C4) | — | Non applicable — HEIMDALL figure dans D-01.1 ([arc42 §3.4](/docs/architecture/arc42/03-contexte-perimetre.md)) et dans D-12 : un `DC` en serait la copie | — | — | — |

## Composants impactés, responsabilités et frontières

### DC-2 — Où se place l'adaptateur HEIMDALL parmi les parties, et qui dépend de qui ?

Type : flowchart (composants, stéréotypes C4) · Portée : existant · Exigences : IAG-10, IAG-12

```mermaid
flowchart TB
    appelants["«Component» alerting, signal<br/>ResumeIaPasserelle, ResumesVeille"]
    passerelle["«Component» aigateway<br/>PasserelleIa"]
    aiguillage["«Component» aigateway<br/>FournisseurModeleParTache"]
    adaptateurOllama["«adapter» aigateway.ollama<br/>FournisseurOllama"]
    adaptateurHeimdall["«adapter» aigateway.heimdall<br/>FournisseurHeimdall"]
    journal["«Component» audit<br/>JournalAppelsIa"]
    ollama["«Container»<br/>ollama"]
    heimdall["«Software System»<br/>HEIMDALL"]

    appelants -->|demande de résumé| passerelle
    passerelle -->|«interface» FournisseurModele| aiguillage
    passerelle -->|trace le fournisseur| journal
    aiguillage -->|autres tâches, ou HEIMDALL inactif| adaptateurOllama
    aiguillage -->|trois résumés, HEIMDALL actif| adaptateurHeimdall
    adaptateurOllama -->|HTTP, réseau ia| ollama
    adaptateurHeimdall -->|POST /v1/summaries| heimdall
```

`PasserelleIa` ne connaît que l'interface `FournisseurModele` ; `FournisseurModeleParTache` est le seul à connaître les deux adaptateurs. Les modules appelants ne voient aucun fournisseur (`seuleLaPasserelleConnaitLeFournisseur`). HEIMDALL est hors du projet compose `argos` ; `ollama` en est un service, joint par le réseau `ia`. Le diagramme ne montre ni les quotas ni la validation de sortie, portés par DC-3.

## Modèle de domaine et invariants

### DC-4 — Quels types portent le contrat du fournisseur, et quel refus rend le quota ?

Type : classDiagram (UML) · Portée : existant · Exigences : IAG-10, IAG-11

```mermaid
classDiagram
    class FournisseurModele {
        <<interface>>
        +nom(String tache) String
        +executer(Requete) Reponse
    }
    class Requete {
        <<record>>
        +String tache
        +String message
        +Map schema
    }
    class IOException
    class RefusAvantInference
    class PanneComptee
    class FournisseurModeleParTache {
        TACHES_HEIMDALL
        -choisir(String tache) FournisseurModele
    }
    class FournisseurOllama
    class FournisseurHeimdall {
        +actif() boolean
    }
    class PasserelleIa {
        +demander(DemandeIa) ReponseIa
        nonTransmis(Throwable) boolean
    }
    PasserelleIa --> FournisseurModele
    FournisseurModele ..> Requete
    FournisseurModele <|.. FournisseurModeleParTache
    FournisseurModele <|.. FournisseurOllama
    FournisseurModele <|.. FournisseurHeimdall
    FournisseurModeleParTache --> FournisseurOllama
    FournisseurModeleParTache --> FournisseurHeimdall
    IOException <|-- RefusAvantInference
    IOException <|-- PanneComptee
    FournisseurHeimdall ..> RefusAvantInference : lève
    FournisseurHeimdall ..> PanneComptee : lève
```

`Requete` porte aussi le modèle, les consignes et la borne de jetons, omis ici ; `Requete`, `RefusAvantInference` et `PanneComptee` sont des types imbriqués de `FournisseurModele`.

- INV-1 : `PasserelleIa` reçoit un seul `FournisseurModele`, `FournisseurModeleParTache` (`@Alternative @Priority(1)`) ; aucun autre module ne dépend d'un fournisseur (IAG-10).
- INV-2 : `choisir` rend `FournisseurHeimdall` si et seulement si `actif()` est vrai et que la tâche est dans `TACHES_HEIMDALL` ; il n'appelle jamais le second fournisseur après l'échec du premier (IAG-10, IAG-12).
- INV-3 : pour HEIMDALL, seule une `RefusAvantInference` fait rendre la réservation par `nonTransmis` ; toute autre `IOException` laisse le quota compté, `PanneComptee` comprise, même causée par une connexion impossible (IAG-11). Pour Ollama, une connexion impossible rend la réservation.

## Traitements et interactions

### DC-3 — Que se passe-t-il d'une demande de résumé à la réponse de HEIMDALL, et que devient le quota à chaque refus ?

Type : sequenceDiagram (UML) · Portée : existant · Exigences : IAG-10, IAG-11

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    autonumber
    participant App as module appelant
    participant Pass as PasserelleIa
    participant Quotas as QuotasIa
    participant Aig as FournisseurModeleParTache
    participant Adapt as FournisseurHeimdall
    participant Ext as HEIMDALL
    participant Valid as ValidationSortie
    App->>Pass: demander(DemandeIa d'un résumé)
    Pass->>Quotas: reserver(espace, compte, sous-budget)
    Pass->>Aig: executer(Requete avec sa tâche)
    Aig->>Adapt: executer(Requete), HEIMDALL actif
    Adapt->>Ext: POST /v1/summaries, text et responseSchema
    alt 200 avec output
        Ext-->>Adapt: output
        Adapt-->>Pass: Reponse, modèle tracé heimdall
        Pass->>Valid: valider(prompt, texte, entrées)
        Pass-->>App: PRODUIT, ou SORTIE_INVALIDE
    else 400, 401, 403, 413, 415, 422 ou 429
        Ext-->>Adapt: refus avant l'inférence
        Adapt-->>Pass: RefusAvantInference
        Pass->>Quotas: liberer(espace, compte, sous-budget)
        Pass-->>App: INDISPONIBLE, quota rendu
    else HEIMDALL non joint, autre statut, délai dépassé ou réponse illisible
        Adapt-->>Pass: IOException
        Pass-->>App: INDISPONIBLE, quota compté
    end
```

La séquence prolonge DF-IAG-3 de la fiche à partir de l'appel du fournisseur ; les contrôles de classe, de secret et de quota qui précèdent y sont décrits. La demande part une seule fois, avec le jeton porteur et un en-tête `X-Correlation-Id` aléatoire ; ni le jeton ni le texte ne sont écrits au journal (IAG-11-S3). Aucune branche n'appelle `FournisseurOllama` (IAG-10, aucun repli).

| Cas hors diagramme | Issue | Quota |
|---|---|---|
| HEIMDALL inactif, ou tâche autre qu'un résumé | `FournisseurOllama` sert la demande, HEIMDALL ne reçoit rien (IAG-10-S2, IAG-12-S1) | selon l'issue d'Ollama |
| Message de plus de 12 000 caractères | `RefusAvantInference`, demande non envoyée (D5) | rendu |
| Configuration incomplète ou dangereuse, HEIMDALL actif | le serveur ne démarre pas (IAG-10-S3) | sans objet |

## Règles de décision

### DC-1 — Choix du fournisseur et sort du quota

Type : flowchart (activité) · Portée : existant · Exigences : IAG-10, IAG-11, IAG-12

```mermaid
flowchart TB
    debut(["Demande filtrée,<br/>quota réservé"]) --> choix{"Résumé demandé,<br/>HEIMDALL actif ?"}
    choix -->|oui| longueur{"Message trop long<br/>pour HEIMDALL ?"}
    choix -->|non| ollama["Émission unique<br/>vers Ollama"]
    longueur -->|"oui, rien n'est envoyé"| rendu["Quota rendu"]
    longueur -->|non| heimdall["Émission unique<br/>vers HEIMDALL"]
    heimdall --> retourHeimdall{"Issue chez<br/>HEIMDALL ?"}
    ollama --> retourOllama{"Issue chez<br/>Ollama ?"}
    retourHeimdall -->|"refus avant<br/>l'inférence"| rendu
    retourHeimdall -->|"non joint<br/>ou panne"| compte["Quota compté"]
    retourHeimdall -->|"réponse<br/>lisible"| validation["Quota compté,<br/>sortie validée ou rejetée"]
    retourOllama -->|"non joint"| rendu
    retourOllama -->|"panne"| compte
    retourOllama -->|"réponse<br/>lisible"| validation
    rendu --> absence(["INDISPONIBLE,<br/>aucun repli"])
    compte --> absence
    validation --> issue(["PRODUIT ou<br/>SORTIE_INVALIDE"])
```

Le même schéma de sortie valide la réponse, quel que soit le fournisseur ; une absence laisse la collecte continuer sans résumé.

## Décisions

- **D1 Aiguillage** : `FournisseurModeleParTache` (`@Alternative @Priority(1)`) est le `FournisseurModele` que `PasserelleIa` reçoit ; il lit `argos.ia.heimdall.active` à chaque requête et choisit entre `FournisseurHeimdall` (trois tâches de résumé) et `FournisseurOllama`. Aucun repli.
- **D2 Quota** : un refus de HEIMDALL antérieur à l'inférence lève `RefusAvantInference` ; `PasserelleIa.nonTransmis` rend alors la réservation. Toute autre issue reste comptée (BE-0052, point 4) : autre statut, réponse illisible, délai dépassé et connexion refusée, trop lente ou vers une adresse introuvable. Une demande sans réponse lève `PanneComptee`, qui garde l'erreur du client HTTP en cause : sans elle, `nonTransmis` rendrait la réservation comme pour Ollama, dont le comportement ne change pas.
- **D3 Délai** : `argos.ia.heimdall.delai` (`PT40S`) doit dépasser l'échéance totale de HEIMDALL (30 s), sans quoi ARGOS ne démarre pas : un délai plus court abandonnerait des travaux que HEIMDALL mène encore.
- **D4 Aucune répétition** : une seule émission par demande ; le client Java ne rejoue pas un `POST`.
- **D5 Message trop long** : au-delà de 12 000 caractères (contrat HEIMDALL), la demande est refusée avant envoi comme refus antérieur à l'inférence.
- **D6 Modèle tracé** : `heimdall`, HEIMDALL ne révélant pas le sien ; jetons et coût à zéro.
