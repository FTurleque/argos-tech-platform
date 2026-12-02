# Conception : débloquer la file d'enrichissement, régler son débit sur NVD et sortir la corrélation du fil d'ingestion

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] (légende : /docs/specifications/README.md#statuts-des-informations). -->

**Niveau de conception** : complète — migration `V30`, nouvelle tâche planifiée, limiteur de débit vers un service externe, ordre de service de la file et déplacement de la corrélation hors du fil d'ingestion.

## Contexte technique

- [EXISTANT] Enregistrement d'un signal → `SignalChanged` ; deux observateurs `AFTER_SUCCESS` sur le fil de la synchronisation : `Enricher.onSignalChanged` (mise en file, `vulnintel/Enricher.java:71-78`) et `CorrelationEngine.onSignalChanged` (corrélation complète, `impact/CorrelationEngine.java:82-88`).
- [EXISTANT] Tâche `vulnintel-enrichissement` (30 s, `SKIP`) : `file.echus(maintenant, 5)` trié par échéance ; `Enricher.enrich` interroge NVD, KEV, EPSS et CERT-FR pour chaque CVE, hors transaction ; issue `ENRICHI` (retrait), `REPORTE`/`ABANDONNE` (source indisponible, 8 tentatives, 5 min doublés jusqu'à 6 h), `EN_ERREUR` (rien n'est écrit) (`vulnintel/TraitementEnrichissements.java:97-148`).
- [EXISTANT] Abandon = suppression de la ligne ; rattrapage toutes les 6 h des signaux à CVE sans aucun enrichissement et hors file (`FileEnrichissement.java:78-89`).
- [EXISTANT] `CorrelationEngine.correlerLot` corrèle un lot en une transaction en nombre fixe d'instructions (COR-13), publie `ImpactsRecorded` par `PublicationAsynchrone`, puis demande l'analyse complémentaire (systématique pour un signal, `:136-139`).
- [EXISTANT] Table `enrichissement_attente` (V25) : `signal_id` PK, `demande_le`, `tentatives`, `prochain_essai_le`, `derniere_erreur` ; index sur `prochain_essai_le`.
- [EXIGENCE] Limite publique de NVD : 5 requêtes par fenêtre glissante de 30 s sans clé, 50 avec clé (proposal.md, source à revérifier en tâche 1.6).
- [PROPOSITION] ADR-0039 (Proposé) : travail en attente qui doit survivre au redémarrage tenu dans une file persistante traitée par une tâche planifiée.
- [EXISTANT] `argos.correlation.taille-lot=500` (`application.properties:111`) ; aucune clé d'API NVD lue aujourd'hui (`NvdSource`, `argos.sources.nvd.url` seul).
- [DÉCISION — porteur du projet, 2026-11-29, Q-1 à Q-5] Réglages de report existants pour un signal en erreur (D1) ; abandon persistant (D2) ; dernière demande décroissante, sans part réservée (D3) ; file persistante de corrélation toutes les 30 s par lots de `argos.correlation.taille-lot` (D6) ; clé d'API NVD facultative, 50 requêtes par 30 s avec clé (D5, D7).

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| COL-15 | D1, D2 ; États et transitions | DC-1, DC-2 |
| COL-16 | D5, D7 ; Traitements et interactions ; Sécurité | DC-1 |
| COL-17 | D3, D4 | DC-1 |
| COR-14 | D6 ; Transactions | DC-3, DC-4 |

## Objectifs et non-objectifs

**Objectifs :** aucune tête de file bloquée par un signal en erreur ; débit NVD respecté par requête ; signaux sans CVE hors file ; avis récents avant l'arriéré ; synchronisation libérée de la corrélation, sans perte de corrélation.

**Non-objectifs :** appliquer KEV/CERT-FR sans attendre NVD ; API EPSS par lot ; changer la règle de corrélation (COR-01 à COR-13) ; changer la recorrélation d'un projet après import (`onInventoryReplaced`, hors fil d'ingestion).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| vuln-intel (`TraitementEnrichissements`, `FileEnrichissement`, `Enricher`, `NvdSource`) | Report sur erreur, état abandonné, ordre, mise en file des seuls signaux à CVE, limiteur NVD (nouveau concept : `LimiteurNvd`) | appeler une source dans une transaction (ADR-0039) ; dépasser la limite NVD | modifié |
| impact-engine (`CorrelationEngine`, nouvelle tâche `TraitementCorrelations`) | Mise en file de corrélation à l'enregistrement ; corrélation par lots en tâche planifiée ; isolation du signal fautif | corréler sur le fil de la synchronisation | modifié (nouveau traitement) |
| source-ingestion (`SourceSynchronizer`) | Inchangé : émet `SignalChanged` ; n'attend plus que deux insertions courtes | — | existant |
| module technique `observabilite` | Deux jauges de profondeur de file | porter un identifiant de signal en étiquette | modifié |

## Modèle de domaine et invariants

- INV-1 : après un passage, aucun signal traité n'a la même échéance qu'avant le passage, sauf report par le limiteur NVD (COL-15, COL-16).
- INV-2 : un signal abandonné n'est rendu ni par `echus` ni par le rattrapage ; une nouvelle demande le réactive avec 0 tentative (COL-15-S3, S4).
- INV-3 : seuls les signaux ayant un alias `CVE-%` entrent dans `enrichissement_attente` (COL-17-S1, S3).
- INV-4 : sur toute fenêtre de 30 s, le nombre d'appels à NVD est ≤ 5 sans clé, ≤ 50 avec clé (COL-16-S1, S3).
- INV-5 : tout signal émis par `SignalChanged` a une ligne dans `correlation_attente` tant qu'il n'est pas corrélé (COR-14-S2, S3).

## Traitements et interactions

### DC-1 — Passage de la file d'enrichissement (UML séquence, cible ; COL-15, COL-16, COL-17)

Question : comment un passage traite-t-il les signaux, les erreurs et la limite NVD ?

```mermaid
sequenceDiagram
    participant T as TraitementEnrichissements
    participant F as FileEnrichissement
    participant E as Enricher
    participant L as LimiteurNvd
    participant N as NVD
    T->>F: échus non abandonnés, dernière demande d'abord
    loop chaque signal du lot
        T->>E: enrichir le signal
        E->>L: réserver une requête par CVE
        alt jetons disponibles
            E->>N: une requête par CVE
            N-->>E: fiches
            E-->>T: sources indisponibles éventuelles
            T->>F: retirer, ou reporter (source indisponible)
        else limite atteinte
            L-->>E: requête différée
            T->>F: reporter à la fin de la fenêtre, sans tentative
        else erreur (panne ou imprévue)
            E-->>T: erreur
            T->>F: tentative comptée, reporter ou abandonner
            T->>T: retenir l'erreur imprévue
        end
    end
    T->>T: relancer la première erreur imprévue
```

Explication : la branche « erreur » remplace l'issue `EN_ERREUR` sans écriture (cause d'AUD-QUA-24). La branche « limite atteinte » ne compte pas de tentative (COL-16). L'ordre de lecture sert les dernières demandes d'abord (COL-17-S2). Existant : seules les branches « jetons disponibles » (sans limiteur) et une branche « erreur » sans écriture existent.

### DC-3 — Corrélation différée (UML séquence, cible ; COR-14)

Question : qui corrèle un signal enregistré par la synchronisation, et quand ?

```mermaid
sequenceDiagram
    participant S as SourceSynchronizer
    participant C as CorrelationEngine
    participant Q as correlation_attente
    participant P as TraitementCorrelations
    participant A as alerting
    S->>S: enregistrer le signal, valider
    S-)C: SignalChanged après validation
    C->>Q: insérer ou rafraîchir la demande
    Note over S: la synchronisation passe à l'avis suivant
    P->>Q: lire les signaux échus, par lot
    P->>C: corréler le lot en une transaction
    alt lot corrélé
        C-)A: ImpactsRecorded, publication asynchrone
        P->>Q: retirer les signaux non redemandés
    else erreur sur le lot
        P->>C: corréler chaque signal du lot isolément
        P->>Q: reporter le signal fautif, tentative comptée
    end
```

Explication : la synchronisation n'exécute plus qu'une insertion courte en base (style `AFTER_SUCCESS` d'ADR-0039). La tâche corrèle par lots (COR-13) ; une erreur sur un lot est isolée signal par signal pour qu'un signal fautif ne bloque pas les autres (même défaut qu'AUD-QUA-24 évité). Existant : `CorrelationEngine.onSignalChanged` corrèle directement sur le fil `S`.

## États et transitions

### DC-2 — Cycle de vie d'une entrée de la file d'enrichissement (UML états, cible ; COL-15, COL-16)

```mermaid
stateDiagram-v2
    [*] --> Echue: signal à CVE enregistré ou modifié
    Echue --> [*]: toutes les sources ont répondu
    Echue --> Reportee: source indisponible ou erreur, tentative comptée
    Echue --> Echue: limite NVD atteinte, sans tentative
    Reportee --> Echue: échéance atteinte
    Reportee --> Abandonnee: tentatives maximales atteintes
    Abandonnee --> Echue: nouvelle modification du signal, tentatives à zéro
```

Explication : l'état `Abandonnee` est nouveau et persistant (colonne `abandonne_le`, V30) [DÉCISION — porteur du projet, 2026-11-29, Q-2] ; aujourd'hui l'abandon supprime la ligne et le rattrapage peut la recréer ; le rattrapage ne sort plus une entrée de cet état, seule une nouvelle modification de l'avis le fait. Le passage `Echue → Reportee` sur erreur suit les réglages existants (8 tentatives, 5 min doublées jusqu'à 6 h) [DÉCISION — porteur du projet, 2026-11-29, Q-1]. La transition « limite NVD » reporte l'échéance à la fin de la fenêtre sans changer le compteur.

## Contrats d'interface

Non applicable — aucune API REST ni MCP modifiée. Contrat sortant vers NVD : mêmes requêtes `?cveId=` ; avec clé [DÉCISION — porteur du projet, 2026-11-29, Q-5], en-tête `apiKey` documenté par NVD, valeur tirée de la variable d'environnement facultative `ARGOS_NVD_API_KEY` (propriété `argos.sources.nvd.api-key=${ARGOS_NVD_API_KEY:}`, noms proposés), jamais journalisée.

## Persistance et intégrité

### DC-4 — Migration V30 (entité-association, cible ; COL-15, COR-14)

```mermaid
erDiagram
    signal ||--o| enrichissement_attente : "en attente d'enrichissement"
    signal ||--o| correlation_attente : "en attente de corrélation"
    enrichissement_attente {
        uuid signal_id PK
        timestamptz demande_le
        integer tentatives
        timestamptz prochain_essai_le
        text derniere_erreur
        timestamptz abandonne_le "V30, nul si actif"
    }
    correlation_attente {
        uuid signal_id PK
        timestamptz demande_le
        integer tentatives
        timestamptz prochain_essai_le
        text derniere_erreur
    }
```

`V30__files_enrichissement_et_correlation.sql` (nom proposé ; numéro utilisé par ce changement, [DÉCISION — porteur du projet, 2026-11-29, Q-2 et Q-4]) porte deux éléments : la colonne d'abandon (Q-2) et la table de corrélation en attente (Q-4) :
- `ALTER TABLE enrichissement_attente ADD COLUMN abandonne_le timestamptz` ; index partiel `(demande_le DESC, signal_id) WHERE abandonne_le IS NULL` pour l'ordre de COL-17 ; l'index existant sur `prochain_essai_le` est conservé.
- `CREATE TABLE correlation_attente` (mêmes contraintes que V25 : `REFERENCES signal (id) ON DELETE CASCADE`, `tentatives >= 0`, `derniere_erreur` ≤ 1000 caractères), index sur `prochain_essai_le` ; table technique de `impact`, sans RLS ni donnée personnelle ; droits d'`argos_technique` par les privilèges par défaut (V22).
- Aucune donnée existante transformée ; les lignes sans CVE déjà en file sont retirées par le passage normal (enrichissement vide → retrait).
- Volume : une ligne par signal au plus dans chaque table ; une ligne abandonnée disparaît avec son signal (cascade) ; pas de règle de conservation nécessaire (le volume est borné par celui de `signal`).

## Transactions, concurrence et idempotence

- Enrichissement : inchangé (aucune transaction pendant un appel ; écritures courtes). `demander` devient conditionnel : `INSERT … SELECT … WHERE EXISTS (alias CVE)` en une instruction ; sur conflit, une ligne abandonnée est réactivée (`abandonne_le = NULL`, `tentatives = 0`), une ligne active garde ses tentatives (existant).
- Corrélation : `TraitementCorrelations` en `concurrentExecution = SKIP` ; retrait d'un signal seulement si `demande_le` n'a pas changé depuis la lecture (même garde que `FileEnrichissement.terminer`) ; une corrélation rejouée est idempotente (COR-07), ce qui couvre la reprise après redémarrage (COR-14-S3).
- Limiteur NVD : en mémoire, propre à l'instance (déploiement à une instance, `compose.yaml`) ; fenêtre glissante des horodatages des N dernières requêtes, N = 5 sans clé, 50 avec clé (horloge injectée, `HorlogeInjecteeTest`), sans sommeil (`TestsSansSommeilTest`).
- Corrélation : `TraitementCorrelations` planifiée toutes les 30 s (`argos.correlation.cadence=30s`, nom proposé, valeur décidée), lots de `argos.correlation.taille-lot`.

## Sécurité et isolation

Tables techniques hors RLS (comme V25). La clé NVD facultative [DÉCISION — porteur du projet, 2026-11-29, Q-5] est un secret de déploiement : variable d'environnement `ARGOS_NVD_API_KEY` transmise par `compose.yaml` (`${ARGOS_NVD_API_KEY:-}`), déclarée sans valeur dans `.env.example`, absente des journaux (`FiltreJetons` ne la connaît pas : elle n'est jamais passée à un message ni à une exception).

## Gestion des erreurs et reprise

- D1 : dans `TraitementEnrichissements.enrichir`, la capture de la panne (`ErreurBase | QuarkusTransactionException`, après `traduire-erreurs-jdbc-domaine`) et celle de l'erreur imprévue appellent `reporter(attente, maintenant, motif)` (motif : type de l'erreur et message tronqué), avec les réglages existants `argos.enrichissement.tentatives-max=8`, `argos.enrichissement.delai-initial=PT5M` doublé à chaque tentative jusqu'à `argos.enrichissement.delai-max=PT6H` ; l'erreur imprévue est en outre retenue et relancée. Si `reporter` échoue lui-même (base injoignable), la panne est journalisée et le signal reste échu : la base est alors indisponible pour toute la file, ce qui n'est pas le blocage d'AUD-QUA-24.
- Corrélation : même schéma de tentatives et délais que l'enrichissement, sous `argos.correlation.tentatives-max`, `delai-initial`, `delai-max` (noms proposés), aux mêmes valeurs par défaut (8, PT5M, PT6H) [PROPOSITION] ; abandon journalisé.
- Le rattrapage d'enrichissement ignore les signaux abandonnés (leur ligne subsiste, `NOT EXISTS` existant) [DÉCISION — porteur du projet, 2026-11-29, Q-2].

## Observabilité

- Jauges `argos_enrichissement_file{etat}` (`echus`, `reportes`, `abandonnes`) et `argos_correlation_file{etat}` (`echus`, `reportes`), relevées en fin de passage (une requête de comptage par passage, pas à chaque lecture de `/q/metrics`) ; étiquettes bornées (EXP-14-S3).
- Nouvelle tâche `impact-correlation` (toutes les 30 s) : `@TacheObservee`, contrôle `tache-impact-correlation` (EXP-15) ; ligne ajoutée au tableau des tâches d'arc42 §8.4.
- Journal : report d'un signal en erreur au niveau erreur avec la pile (frontière), abandon au niveau avertissement (existant pour l'enrichissement).

## Performance et stratégie de mesure

- Débit NVD : ≤ 5 requêtes / 30 s sans clé, ≤ 50 avec clé (source NVD) ; preuve par test du limiteur sur horloge simulée (INV-4).
- Débit de la file : borné par NVD (au plus 14 400 CVE par jour sans clé, 144 000 avec clé, conséquence arithmétique de la limite) ; les signaux sans CVE ne consomment plus de place.
- Délai de corrélation après enregistrement : au plus une cadence de `impact-correlation` (30 s) hors arriéré de plus d'un lot (500 signaux) [DÉCISION — porteur du projet, 2026-11-29, Q-4].
- Taille du lot d'enrichissement : le limiteur gouverne désormais le débit NVD ; la valeur `argos.enrichissement.lot` reste 5 par défaut, son relèvement est une question d'exploitation non bloquante (débit EPSS non documenté par la source).
- Mesure : `EnrichmentTest` (ordre, limiteur) ; campagne `npm --prefix e2e run test:performance` ; durée d'une synchronisation OSV d'amorçage sur la pile E2E avant et après (corrélation sortie du fil).
- Mesure du 2026-12-01 (tâche 5.4), sur le poste de développement, pile isolée aux plafonds du déploiement, archives OSV réelles de Maven et PyPI (34 334 avis) servies par un miroir local, inventaire de 3 composants :
  - synchronisation d'amorçage en 3 min 06 s avant (commit `c22515b`, corrélation dans le fil d'ingestion) et en 3 min 06 s après (186,0 s contre 186,6 s) : à cette taille d'inventaire la corrélation coûte peu, sa sortie du fil n'accélère pas l'amorçage ;
  - impacts produits à la fin de la synchronisation : 83 avant, 0 après ; ils sont produits ensuite par la file (durée non chronométrée) ;
  - avis isolé sur une file vide : impact produit à l'enregistrement du signal avant (0,0 s), 22,1 s après, dans la cadence de 30 s ;
  - amorçage complet de 267 603 avis (Maven, npm, PyPI, 35 min 22 s) : 81 103 signaux attendaient encore leur corrélation à la fin de la synchronisation ; en amorçage, les impacts n'arrivent qu'après l'arriéré, ce que prévoit Q-4 (« hors arriéré de plus d'un lot »).

## Compatibilité, migration et retour arrière

Déploiement : migration `V30` appliquée au démarrage (ADR-0032). Les signaux en file au déploiement restent valides (`abandonne_le` nul). L'ancienne version corrèle sur le fil de la synchronisation ; seul un signal dont cette corrélation est interrompue par l'arrêt de l'ancienne version n'est pas repris automatiquement (la recorrélation nocturne des projets, `ImportPlanifie`, ne couvre que les inventaires modifiés). Pas d'amorçage de `correlation_attente` dans `V30`, faute de marqueur fiable des signaux non corrélés ; le risque, borné à la fenêtre d'arrêt, est accepté et signalé dans la note de version [DÉCISION — porteur du projet, 2026-11-29, risque de déploiement accepté] (« Risques »). Retour arrière : revert du code ; `V30` est additive (colonne nullable, table nouvelle) et peut rester en place.

## Décisions, alternatives et compromis

### D1 — Reporter un signal en erreur

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1] pour les réglages ; mise en œuvre [PROPOSITION]
- **Choix** : réutiliser `reporter()` (tentative, délai croissant, abandon) pour la panne et l'erreur imprévue, avec les réglages existants `argos.enrichissement.tentatives-max=8`, `argos.enrichissement.delai-initial=PT5M` doublé à chaque tentative jusqu'à `argos.enrichissement.delai-max=PT6H` ; aucun nouveau réglage.
- **Justification** : action d'AUD-QUA-24 ; mécanisme déjà testé pour la source indisponible.
- **Alternatives écartées** : retirer le signal en erreur — perdrait l'enrichissement sans trace ; réglages propres aux erreurs — écartés [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- **Compromis** : une erreur de programmation persistante consomme jusqu'à 8 tentatives par signal.
- **ADR** : non : décision locale.

### D2 — Abandon persistant

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-2]
- **Choix** : colonne `abandonne_le` (V30) ; la ligne reste, exclue du passage et du rattrapage ; réactivée seulement par une nouvelle demande, c'est-à-dire la prochaine modification de l'avis.
- **Justification** : critère de sortie « reporté puis abandonné » ; évite qu'un signal fautif soit relancé huit fois toutes les 6 h par le rattrapage ; l'exploitant peut compter les abandons.
- **Alternatives écartées** : suppression avec reprise par le rattrapage (existant) — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-2] : l'abandon n'est pas définitif ; table d'abandons séparée — deux écritures pour un même état.
- **Compromis** : un signal abandonné pour une panne durable de source n'est repris qu'à sa prochaine modification ; COL-04 (« l'enrichissement manquant DOIT être retenté automatiquement ») est satisfaite dans la limite des tentatives (COL-15-S3).
- **ADR** : non : décision locale.

### D3 — Ordre : dernière demande d'abord

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-3]
- **Choix** : `ORDER BY demande_le DESC, signal_id` sur les signaux échus non abandonnés : date de la dernière demande (enregistrement ou modification du signal) décroissante, sans part réservée à l'arriéré.
- **Justification** : `demande_le` est mise à jour à chaque enregistrement ou modification (existant) ; le débit total est inchangé, l'arriéré s'écoule dès que les demandes nouvelles sont servies.
- **Alternatives écartées** : date de publication de l'avis — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-3] (non portée par la file, jointure à chaque passage) ; part réservée à l'arriéré — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-3] ; signaux porteurs d'impacts d'abord — dépend de la corrélation, désormais différée.
- **Compromis** : sous un flux continu de demandes nouvelles supérieur au débit NVD, l'arriéré peut attendre longtemps (risque accepté, suivi par la jauge).
- **ADR** : non.

### D4 — Mise en file des seuls signaux à CVE

- **Statut** : [PROPOSITION]
- **Choix** : condition d'alias `CVE-%` dans l'insertion de `demander`, identique à celle de `rattraper`.
- **Justification** : un signal sans CVE n'appelle aucune source (`Enricher.java:86-89`) ; action d'AUD-PER-31.
- **Alternatives écartées** : filtrer à la lecture — la ligne occuperait toujours la table et l'index.
- **Compromis** : aucun.
- **ADR** : non.

### D5 — Limiteur de débit NVD par requête

- **Statut** : [PROPOSITION]
- **Choix** : `LimiteurNvd` (vuln-intel), fenêtre glissante de 30 s, capacité 5 sans clé, 50 avec clé (D7), réservation par CVE avant l'appel ; refus → requête différée, signal reporté à la fin de la fenêtre sans tentative ; un signal dont les CVE dépassent la capacité d'une fenêtre est traité sur plusieurs fenêtres, les CVE dont la fiche NVD a déjà été enregistrée depuis la demande en cours n'étant pas réinterrogées.
- **Justification** : critère de sortie (« test du limiteur ») ; la limite porte sur les requêtes, pas sur les signaux.
- **Alternatives écartées** : régler seulement lot × cadence (existant, ADR-0039) — dépassé dès qu'un signal a plusieurs CVE ; attendre un jeton par sommeil — interdit (`TestsSansSommeilTest`) et bloque le fil de la tâche.
- **Compromis** : un signal différé peut réinterroger KEV, EPSS et CERT-FR au passage suivant (KEV et CERT-FR en cache local, EPSS par requête).
- **ADR** : mise à jour d'ADR-0039 (Proposé), dont le compromis « sans limiteur par jeton » devient faux.

### D6 — File persistante de corrélation

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-4] ; tentatives et délais de la file de corrélation : [PROPOSITION]
- **Choix** : `correlation_attente` (V30, même migration que D2) remplie par `CorrelationEngine.onSignalChanged`, traitée toutes les 30 s par la tâche `impact-correlation` par lots de `argos.correlation.taille-lot` (500, existant) via `correlerLot`, avec isolation signal par signal en cas d'erreur sur un lot ; reprise après redémarrage par relecture de la table.
- **Justification** : reprise après panne et redémarrage (COR-14-S2, S3) ; ADR-0039 décision 2 (« file persistante quand le travail doit survivre au redémarrage ») ; corrélation par lots (COR-13) plutôt qu'un signal par transaction.
- **Alternatives écartées** : observateur asynchrone sans persistance (`PublicationAsynchrone`) — écarté [DÉCISION — porteur du projet, 2026-11-29, Q-4] : pas de reprise, et file pleine exécutée sur le fil émetteur (retour sur le fil d'ingestion) ; corrélation en fin de synchronisation — reste sur le fil d'ingestion.
- **Compromis** : impacts et alertes publiés jusqu'à 30 s plus tard ; une table et une tâche de plus.
- **ADR** : entre dans la mise à jour d'ADR-0039 (Proposé, tâche 5.2) ; non déclarée acceptée.

### D7 — Clé d'API NVD facultative

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-5] ; noms de variable et de propriété : [PROPOSITION]
- **Choix** : variable d'environnement de déploiement facultative `ARGOS_NVD_API_KEY`, lue par `argos.sources.nvd.api-key=${ARGOS_NVD_API_KEY:}` ; présente, elle est envoyée dans l'en-tête `apiKey` et porte la capacité du limiteur à 50 requêtes par 30 s ; absente ou vide, capacité 5. Secret : transmis par `compose.yaml` (`${ARGOS_NVD_API_KEY:-}`), déclaré sans valeur dans `.env.example` à côté des jetons de forge, cité dans le guide de déploiement, jamais journalisé.
- **Justification** : la limite publique de NVD avec clé décuple le débit sans coût ; même traitement que `ARGOS_GITHUB_TOKEN` et `ARGOS_GITLAB_TOKEN` (jetons facultatifs).
- **Alternatives écartées** : refuser la clé — débit limité à 5 requêtes par 30 s en toutes circonstances.
- **Compromis** : un secret de plus à gérer par l'exploitant ; le contrôle `scripts/verifier-configuration.mjs` garantit la parité entre `application.properties`, `compose.yaml`, `.env.example` et le guide.
- **ADR** : non : décision locale, consignée avec D5 dans la mise à jour d'ADR-0039.

## Risques

- Arriéré affamé par un flux continu de demandes nouvelles (D3) → jauge `argos_enrichissement_file{etat="echus"}` à surveiller ; part réservée écartée [DÉCISION — porteur du projet, 2026-11-29, Q-3] ; une clé NVD (D7) décuple le débit.
- Corrélation différée retardant les alertes critiques → cadence de 30 s [DÉCISION — porteur du projet, 2026-11-29, Q-4] ; mesuré le 2026-12-01 : 22,1 s pour un avis isolé (voir « Performance »).
- Clé NVD divulguée → secret de déploiement, jamais journalisé, absent de `.env.example` (valeur vide) ; test en tâche 4.3.
- Signaux non corrélés pendant la bascule de version → voir « Compatibilité ».

## Écarts code / tests / specs / documentation

- `EnrichmentTest` ne teste ni `EN_ERREUR` ni erreur imprévue, alors qu'arc42 §8.5 le cite comme test de la frontière (proposal.md).
- Commentaire de `application.properties` (lot = débit NVD) inexact ; corrigé en tâche 3.1.
- ADR-0039 (compromis « sans limiteur par jeton ») contredit COL-16 ; mis à jour en tâche 5.2.
- Abandon non définitif aujourd'hui (rattrapage) ; COL-04 muette, précisée par COL-15-S3 (abandon persistant, Q-2).
- D5 : les CVE auxquelles NVD a répondu pour la demande en cours sont tenues en mémoire (`Enricher`), non lues dans `enrichment` : une CVE que NVD ne connaît pas n'y produit aucune ligne, et un signal qui en porte plus qu'une fenêtre n'en admet ne progresserait pas ; après un redémarrage, elles sont réinterrogées.
- COL-15-S1 place l'erreur sur le signal en tête de file, le plus récemment demandé : l'ordre de D3 le sert au premier passage [DÉCISION — porteur du projet, 2026-12-01].

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| COL-15-S1, S2 | intégration | `EnrichmentTest` : source simulée levant une erreur imprévue, puis une panne, sur un signal parmi six | à écrire |
| COL-15-S3, S4 | intégration | `EnrichmentTest` : 8 échecs → abandon ; rattrapage sans effet ; modification → réactivation | à écrire |
| COL-16-S1 | unitaire + intégration | test de `LimiteurNvd` sur horloge simulée ; `EnrichmentTest` avec 12 CVE et NVD simulée comptant les appels | à écrire |
| COL-16-S2 | intégration | NVD simulée répondant 429 | à écrire |
| COL-16-S3 | unitaire + intégration | test de `LimiteurNvd` capacité 50 ; `EnrichmentTest` avec clé : en-tête `apiKey`, journaux sans la valeur | à écrire |
| D7 (configuration) | outillage | `node scripts/verifier-configuration.mjs` sans écart | à exécuter |
| COL-17-S1, S3 | intégration | `EnrichmentTest` : avis sans CVE non mis en file ; CVE ajoutée par modification | à écrire |
| COL-17-S2, S4 | intégration | `EnrichmentTest` : arriéré puis avis nouveau ; signal de l'arriéré modifié ; ordre vérifié | à écrire |
| COR-14-S1 | intégration | corrélation ralentie, synchronisation OSV poursuivie ; impacts publiés au passage suivant de la tâche | à écrire |
| COR-14-S2, S3 | intégration | panne simulée puis reprise ; file relue après redémarrage simulé ; COR-07 sans doublon | à écrire |
| V30 | intégration | Flyway sur base vide et sur base V28 ; `RolesBaseTest`, `ProprieteTablesTest` | à écrire |

## Documentation durable impactée

- `/docs/specifications/collecte-avis-securite.md` : COL-15 à COL-17 ([PROPOSITION], changement `debloquer-file-enrichissement` ; décisions Q-1, Q-2, Q-3, Q-5 du porteur), DF-COL-1 (séquence d'enrichissement : report, limiteur, ordre), critères d'acceptation.
- `/docs/deploiement/synology-et-pc.md` : variable facultative `ARGOS_NVD_API_KEY` (secret).
- `/docs/specifications/correlation-impact.md` : COR-14, DF-COR-2 (corrélation différée).
- arc42 §5.3 (vuln-intel, impact-engine), §5.3.1 (`correlation_attente` à `impact`), §6 (scénario d'ingestion), §8.4 (tâche `impact-correlation`, ligne `vulnintel-enrichissement`), §8.5 (frontière « file de corrélation », test), §8.6 (deux jauges), §8.7 (inventaire des migrations : V30).
- `/docs/architecture/diagrams/d-13-modele-physique.md` et inventaire `/docs/architecture/diagrams/README.md`.
- ADR-0039 (Proposé) : limiteur par requête, file de corrélation.

## Questions ouvertes

Aucune : Q-1 à Q-5 sont tranchées (proposal.md ; D1, D2, D3, D6, D7). Points d'exploitation non bloquants, sans question au porteur : relèvement de `argos.enrichissement.lot` ; signaux dont la corrélation est interrompue par l'arrêt de l'ancienne version (« Compatibilité »).
