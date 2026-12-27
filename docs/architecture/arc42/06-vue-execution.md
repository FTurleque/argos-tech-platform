# 6. Vue d’exécution

Cette section décrit des scénarios dynamiques. Les participants des diagrammes portent les noms des composants de la section 5 ; une tâche planifiée figure comme un appel du module qui la porte (`quarkus-scheduler`, ARCH-0053).

Les vues métier des fiches de [`docs/specifications/`](../../specifications/README.md) emploient aussi les noms de la section 5.

## 6.1 Scénario nominal — signal technologique vers impact projet

**Type : UML sequence diagram. Portée : traitement d’un avis normalisé (`NormalizedAdvisory`, enregistré comme `signal`) jusqu’aux impacts (`project_impact`) ; `IntelligenceItem` et `ProjectImpact` du modèle conceptuel D-05 ([§5.7](05-vue-blocs.md#57-modèle-métier-conceptuel-d-05)) sont des noms de modélisation absents du code.**

#### D-06.1 — De l’avis à l’impact

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Ingestion as source-ingestion
    participant Signal as signal
    participant Vuln as vuln-intel
    participant Corr as impact-engine
    participant Core as inventory / workspace
    participant AI as ai-gateway
    participant Persist as PostgreSQL
    participant Alert as alerting

    Ingestion->>Signal: enregistrer l’avis normalisé
    Signal->>Persist: signal, version, alias et paquets
    Signal->>Vuln: SignalChanged, après validation
    Vuln->>Persist: placer le signal dans la file d’enrichissement
    Note over Vuln: tâche vulnintel-enrichissement, sources interrogées pour les seuls alias CVE
    Signal->>Corr: SignalChanged, dans la transaction de l’enregistrement
    Corr->>Persist: placer le signal dans la file de corrélation, avec l’enregistrement
    Note over Corr: tâche impact-correlation, toutes les 30 secondes, par lots
    Corr->>Core: rechercher les composants des projets qui portent les paquets touchés
    Core->>Persist: charger projets et contexte
    Persist-->>Core: retourner projets concernés
    Core-->>Corr: retourner contexte projet
    Corr->>Corr: calculer les impacts par règles déterministes, sans LLM
    Corr->>Persist: enregistrer les impacts (project_impact) et leur provenance
    Corr--)Alert: publier les impacts (asynchrone, ARCH-0053)

    opt analyse complémentaire activée et budget disponible
        Corr->>AI: demander des suggestions informatives
        AI-->>Corr: suggestions validées par schéma, sans création d’impact
    end

    Alert->>Persist: enregistrer alerte/digest éventuel
```

#### D-06.2 — Consultation des impacts

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor User as Utilisateur
    participant API as API & Security
    participant Corr as impact-engine
    participant Persist as PostgreSQL

    User->>API: consulter les impacts
    API->>Corr: lire les impacts de l'appelant
    Corr->>Persist: lire les impacts autorisés
    Persist-->>Corr: impacts et provenance
    Corr-->>API: page d'impacts
    API-->>User: afficher impacts et sources
```

### Invariants

- aucune synthèse ne remplace la source ;
- la corrélation est déterministe ; l’analyse complémentaire par l’IA, désactivée par défaut (`argos.ia.analyse-correlation.active`), ne produit que des suggestions informatives ;
- toute analyse LLM doit être associée à la version du prompt/modèle ;
- la politique de confidentialité doit être évaluée avant l’appel à `ai-gateway` ;
- l’opération doit être idempotente sur la source + l’identifiant externe.
- l’enrichissement par les sources secondaires et l’évaluation des alertes ne s’exécutent ni dans une transaction ouverte ni dans le fil d’une requête (file d’enrichissement, observateur asynchrone : ARCH-0053, arc42 §8).
- la synchronisation d’une source n’attend ni l’enrichissement ni la corrélation d’un signal : chacun passe par une file persistante, relue après un échec ou un redémarrage ([EXIGENCE] COR-14, archivée dans la spec de référence `correlation-impact` ; `chain/CorrelationDiffereeTest`) ; l’inscription dans la file de corrélation est validée avec l’enregistrement du signal, ou l’enregistrement échoue avec elle ([EXIGENCE] COR-14 modifiée, archivée dans la spec de référence `correlation-impact` par le changement `garantir-correlation-signaux`) ;
- un signal dont la corrélation épuise ses tentatives reste en file, marqué « corrélation abandonnée », journalisé et compté (`argos_correlation_abandons_total`, jauge `argos_correlation_file{etat="abandonnes"}`), jusqu’à la prochaine modification de l’avis, qui le rend échu, tentatives à zéro ([EXIGENCE] COR-16, archivée dans la spec de référence `correlation-impact` par le changement `garantir-correlation-signaux` ; `chain/CorrelationDiffereeTest`).

### 6.1.1 Alerte immédiate et résumé périodique

**Type : UML sequence diagram. Portée : comportement implémenté (capacité [`alertes-digests`](../../specifications/alertes-digests.md)).**

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Corr as impact-engine
    participant Alert as alerting
    participant Core as workspace
    participant IA as Point d'extension ResumeIa
    participant Persist as PostgreSQL
    participant Mail as Relais SMTP (Synology)
    actor Desk as Client desktop

    Corr->>Alert: ImpactsRecorded (après validation des impacts)
    Alert->>Core: membres des espaces touchés et leurs abonnements actifs
    Alert->>Persist: lire une fois les impacts actifs du signal (traitement technique)
    Alert->>Alert: filtrer pour chaque destinataire selon les espaces dont il est membre
    opt nouvelle alerte immédiate à créer
        Alert->>IA: un résumé par signal (délai de 10 s, demande expirée annulée)
    end
    alt règle immédiate satisfaite et impact exact ou probable
        Alert->>Persist: alerte unique (signal, destinataire, canal), EN_ATTENTE
        Note over Alert: tâche argos-envoi-alertes, toutes les minutes
        Alert->>Mail: e-mail (délai d'envoi de 10 s, nouvelles tentatives bornées, puis EN_ECHEC)
        Desk->>Alert: GET /api/v1/alertes puis POST /remise
    else autre élément concerné
        Alert->>Persist: élément du prochain résumé
    end
    Note over Alert: 08:00 quotidien, lundi 08:00 hebdomadaire (Europe/Paris)
    Alert->>Persist: composer les résumés non vides, hors éléments déjà alertés
    Alert->>Mail: résumé par e-mail
    Desk->>Alert: résumé sur le canal DESKTOP : GET /api/v1/alertes puis POST /remise
```

L’indisponibilité de l’IA ou du serveur d’e-mails ne bloque ni les impacts ni l’enregistrement des alertes ; une alerte en échec d’envoi reste consultable dans Argos. L’évaluation est asynchrone (`@ObservesAsync`) : la corrélation ne l’attend pas, sauf quand la file de l’exécuteur d’événements est pleine, l’évaluation s’exécutant alors sur le fil émetteur (§8.5). Elle attend au plus le délai du résumé IA (`argos.alerting.resume-ia.delai-max`, 10 s) et écrit les alertes `EN_ATTENTE` ; la tâche `argos-envoi-alertes` (`argos.alerting.envoi.intervalle`, toutes les minutes) les envoie, chaque envoi SMTP étant borné par `quarkus.mailer.timeout` (10 s). Les résumés périodiques et les rappels appellent l’envoi directement. Les impacts sont lus une fois par le traitement technique puis filtrés selon les espaces de chaque destinataire ; les résumés périodiques les lisent sous le compte du destinataire (RLS). Aucun verrou ni aucune transaction n’est tenu pendant l’envoi ; chaque tentative est comptée, quelle que soit la cause de l’échec. Le résumé passe par l’interface `ResumeIa`, implémentée par `ResumeIaPasserelle` sur le contrat d’`ai-gateway` (changement `encadrer-appels-ia`) : appel imputé au premier espace concerné dont le quota n’est pas épuisé, alerte envoyée sans résumé si le plafond ou les quotas sont atteints, si le fournisseur est injoignable ou si la sortie est rejetée. Le fournisseur est Ollama ; HEIMDALL, facultatif et désactivé par défaut, sert les trois résumés quand l'exploitant l'active, et son indisponibilité a le même effet, sans repli vers Ollama [EXIGENCE — [BE-0052](../adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md), Accepté].

### 6.1.2 Alerte sur le poste, clic et reprise après coupure

**Type : UML sequence diagram. Portée : comportement implémenté (capacité [`notifications-poste`](../../specifications/notifications-poste.md)).**

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Alert as alerting
    participant UI as Client desktop (IHM, couche contenu)
    participant Main as Client desktop (processus principal)
    actor U as Utilisateur

    loop toutes les 30 s, fenêtre visible ou masquée
        UI->>Alert: GET /api/v1/alertes?canal=DESKTOP&etat=EN_ATTENTE
        Alert-->>UI: alertes de l'appelant (RLS)
        opt alerte immédiate pas encore traitée sur ce poste
            UI->>Main: identifiant, gravité, nombre de projets
            Main-->>U: notification système (titre générique) si le poste et le système l'autorisent
        end
        UI->>Alert: POST /api/v1/alertes/{id}/remise
        UI->>Main: compteur d'alertes ouvertes
    end
    U->>Main: clic sur la notification
    Main->>UI: fenêtre au premier plan sur la vue de l'alerte
    Note over UI,Alert: coupure : « Hors ligne », nouvelle tentative après 5 s puis attente doublée (5 min au plus), puis au retour les alertes restées EN_ATTENTE sont notifiées et leur nombre affiché
```

Une alerte non confirmée reste `EN_ATTENTE` côté serveur : elle revient à la lecture suivante, sans perte ; les identifiants déjà traités, gardés dans la mémoire locale de l'IHM, évitent une seconde notification, y compris après un rechargement de la fenêtre. La fenêtre masquée garde ses minuteries (`backgroundThrottling` désactivé).

## 6.2 Scénario nominal — activité GitHub/GitLab vers Project Intelligence

**Type : UML sequence diagram. Portée : collecte planifiée de l’activité d’un projet relié à un dépôt, puis consultation (changement `mesurer-activite-projets`).**

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor User as Utilisateur ARGOS
    participant Proj as project-intel
    participant Core as inventory
    participant Ext as scm-connector
    participant Forge as «Software System» GitHub/GitLab
    participant API as API & Security
    participant Persist as PostgreSQL

    Proj->>Proj: tâche planifiée horaire : chercher les projets échus
    Proj->>Core: projets reliés à un dépôt
    Core-->>Proj: projets et références de dépôt
    Proj->>Ext: activité depuis le début de la fenêtre (30 jours)
    Ext->>Forge: requêtes GET en lecture seule, pagination bornée
    alt quota épuisé (429, ou 403 avec x-ratelimit-remaining à 0, Retry-After ou mention « rate limit »)
        Forge-->>Ext: date de réinitialisation
        Ext-->>Proj: quota épuisé
        Proj->>Persist: collecte REPORTEE_QUOTA jusqu’à la réinitialisation, données conservées
    else réponse lue
        Forge-->>Ext: tickets, demandes de fusion, jalons, pipelines, versions
        Ext-->>Proj: dates et états, sans identité de personne
        Proj->>Proj: agréger par jour et par type
        Proj->>Persist: remplacer les compteurs de la fenêtre et les jalons, collecte A_JOUR
    end
    User->>API: GET /api/v1/projects/{id}/activite?jours=30
    API->>Proj: membre de l’espace du projet
    Proj->>Persist: lire sous argos_app (RLS)
    Persist-->>Proj: compteurs, jalons, fraîcheur
    Proj-->>API: indicateurs, avancement « fermés sur total », date de dernière mise à jour
```

La collecte remplace les compteurs des jours de sa fenêtre : rejouée, elle produit le même résultat. Aucune donnée d’identité n’est conservée ; l’historique est supprimé au-delà de 13 mois par une tâche quotidienne.

## 6.3 Scénario d’erreur — API externe indisponible

**Type : UML sequence diagram. Portée : synchronisation d’une source lancée par l’exploitant (`POST /api/v1/ops/sources/{id}/synchronizations`) ou par la tâche planifiée `signal-synchronisation-sources` du module `signal` (toutes les heures par défaut, `argos.ingestion.planification.cadence` ; COL-09, changement `automatiser-chaine-veille`, 2026-11-19 ; ARCH-0053).**

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Ops as Exploitant
    participant API as API & Security
    participant Plan as signal (SynchronisationPlanifiee)
    participant Ingestion as source-ingestion
    participant Ext as «Software System» Source externe
    participant Persist as PostgreSQL

    alt lancement par l’exploitant
        Ops->>API: lancer la synchronisation d’une source
        API->>Ingestion: synchroniser la source
    else échéance horaire (quarkus-scheduler)
        Plan->>Ingestion: synchroniser chaque source enregistrée
    end
    Ingestion->>Persist: réserver le traitement (index sync_run_one_running)
    opt traitement déjà en cours pour cette source
        Persist-->>Ingestion: réservation refusée
        Ingestion-->>Plan: source sautée (COL-09-S2)
    end
    Ingestion->>Ext: demander delta depuis dernier curseur
    loop pendant la réception des index et des archives
        Ext-->>Ingestion: octets reçus
        Ingestion->>Persist: marque de vie du traitement encore RUNNING, au plus toutes les 5 minutes
    end
    opt traitement expiré et remplacé par un autre lancement
        Ingestion->>Ingestion: écriture refusée, le fil journalise la perte et s'arrête
    end
    Ext--xIngestion: timeout / 429 / 5xx
    Ingestion->>Persist: enregistrer tentative et erreur

    loop retry borné avec backoff
        Ingestion->>Ingestion: attendre le délai, puis rejouer la synchronisation
        Ingestion->>Ext: reprendre depuis curseur stable
        alt succès
            Ext-->>Ingestion: retourner événements
            Ingestion->>Persist: stocker événements + nouveau curseur
        else nouvel échec
            Ingestion->>Persist: incrémenter compteur d’échec
        end
    end

    opt seuil d’échec atteint
        Ingestion->>Persist: placer source en état DEGRADED
        Ingestion->>Persist: créer événement d’exploitation
    end
```

### Règles appliquées

- ne jamais avancer le curseur avant persistance durable ;
- distinguer erreurs transitoires et permanentes ;
- respecter `Retry-After` et les rate limits ;
- ne pas boucler indéfiniment ;
- rendre visible la source dégradée dans l’observabilité ;
- à chaque échéance planifiée, rafraîchir les index d’enrichissement (CERT-FR, KEV) sans bloquer la synchronisation, retenter une source `DEGRADED` et ne jamais lancer une seconde synchronisation d’une source déjà en cours (COL-09) ;
- garder le traitement vivant pendant les lectures longues (marque de vie toutes les `argos.ingestion.heartbeat-interval`, plus courte que `argos.ingestion.running-expiry`) et n’accepter l’avance du curseur et la clôture que du traitement encore `RUNNING`, un traitement expiré étant clos et remplacé ([EXIGENCE] COL-14, archivée dans la spec de référence `collecte-avis-securite` ; `chain/TraitementTenuTest`).

## 6.4 Scénario d’exploitation — redémarrage/reprise

**Type : UML sequence diagram. Portée : reprise du conteneur `Quarkus Backend`.**

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Ops as Exploitant
    participant Back as Quarkus Backend
    participant Ingestion as source-ingestion
    participant Persist as PostgreSQL
    participant Ext as «Software System» Sources externes

    Ops->>Back: démarrer / redémarrer le service
    Back->>Persist: vérifier connectivité et migrations
    Persist-->>Back: état base OK
    Back->>Ingestion: notifier le démarrage
    Ingestion->>Persist: rechercher traitements RUNNING expirés
    Persist-->>Ingestion: retourner traitements à reprendre
    Ingestion->>Persist: reclasser en RETRYABLE
    Back-->>Ops: exposer état READY
    Ops->>Back: lancer la synchronisation d’une source
    Back->>Ingestion: synchroniser la source
    Ingestion->>Persist: reprendre le traitement RETRYABLE
    Ingestion->>Ext: reprendre depuis le curseur persisté
    Ext-->>Ingestion: retourner deltas
    Ingestion->>Persist: enregistrer reprise et nouveau curseur
```

## 6.5 Choix en place et preuves

### Choix en place

- planification interne au serveur par `quarkus-scheduler` ([ARCH-0053](../adr/ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md)) ;
- curseurs et états des traitements persistés dans PostgreSQL (tables `sync_cursor`, `sync_run` et `sync_attempt`, migration V3) ;
- retry sans broker externe ([ARCH-0053](../adr/ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md)).

### Preuves

- contrat des forges GitHub et GitLab simulées : `chain/ScmContractTest` ;
- flux RSS/Atom : `chain/VeilleWebTest` ;
- idempotence, reprise après arrêt forcé, réponses 429 et 5xx, délais dépassés : `chain/ResilienceTest` ;
- métriques des sources et des files : `argos_sources`, `argos_enrichissement_file`, `argos_correlation_file` (§8.6) ;
- tentatives enregistrées dans `sync_attempt` ; aucune métrique ne compte les nouvelles tentatives.

### Risques et parades

- doubles traitements : unicité de la source et de l’identifiant externe, empreinte du contenu normalisé ;
- perte d’événement : le curseur n’avance qu’après la persistance ;
- tempête de retry : tentatives bornées avec attente croissante et aléa ; `Retry-After` suivi dans la limite du délai maximal (`argos.ingestion.backoff-max`, 5 minutes).

### Fichiers source concernés

- `argos-server/src/main/java/io/argos/ingestion/` ;
- `argos-server/src/main/java/io/argos/signal/` ;
- `argos-server/src/main/java/io/argos/scm/` ;
- `argos-server/src/main/resources/db/migration/V3__collecte_avis_securite.sql` ;
- `argos-server/src/test/java/io/argos/chain/` et `argos-server/src/test/java/io/argos/ingestion/`.

## 6.6 Scénario nominal — texte officiel vers fiche validée

**Type : UML sequence diagram. Portée : collecte quotidienne du Journal officiel, qualification, fiche, validation par l’expert et rappel (changement `suivre-veille-reglementaire`, BE-0030 accepté).**

#### D-19.1 — Collecte et qualification

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Ingestion as source-ingestion
    participant DILA as «Software System» DILA (archives JORF)
    participant Reg as reg-intel
    participant Cat as catalog
    participant AI as ai-gateway
    participant Persist as PostgreSQL

    Reg->>Reg: tâche planifiée 06:30 : collecte des 3 derniers jours et des jours manqués
    Reg->>Ingestion: archives non encore lues de chaque jour
    Ingestion->>DILA: GET index et archives (sans redirection, tailles bornées)
    alt source indisponible
        DILA--xIngestion: erreur HTTP ou délai dépassé
        Reg->>Persist: jour EN_ECHEC, source DEGRADE, repris à la collecte suivante, abandonné après 5 échecs de ses archives
    else archives lues
        DILA-->>Ingestion: JORF_AAAAMMJJ-HHMMSS.tar.gz
        Ingestion-->>Reg: textes lus (XML sans DTD ni entité externe)
        Reg->>Persist: texte enregistré une fois par identifiant officiel, dates extraites
        Reg->>Cat: règles du dictionnaire de chaque espace
        opt aucune règle ne s’applique
            Reg->>AI: domaine proposé (facultatif)
        end
        Reg->>AI: résumé de la fiche (facultatif)
        Reg->>Persist: fiche EN_ATTENTE_VALIDATION, historique
    end
```

#### D-19.2 — Validation et rappels

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Expert as Expert métier
    participant API as API & Security
    participant Reg as reg-intel
    participant Alert as alerting
    participant Persist as PostgreSQL

    Expert->>API: corrige puis valide la fiche
    API->>Reg: expert d’un des domaines
    Reg->>Persist: sous argos_app (RLS) : fiche VALIDEE, suivi EN_ANALYSE, historique
    Alert->>Alert: tâche planifiée 07:15 : rappels J-90, J-30, J-7
    Alert->>Reg: échéances des fiches validées
    Alert->>Persist: rappel par destinataire, clé d’idempotence
```

Une fiche en attente n’est restituée qu’aux experts de ses domaines, par la base elle-même ; l’API REST, le serveur MCP et les rappels ne voient que des fiches validées pour les autres utilisateurs. Sans IA, la fiche est préparée sans résumé et l’expert le rédige avant de valider.

## 6.7 Scénario nominal — import quotidien des inventaires et recorrélation

**Type : UML sequence diagram. Portée : import planifié des inventaires depuis les dépôts GitHub/GitLab de chaque projet, puis recorrélation (changement `automatiser-chaine-veille`, volet B ; décisions J3, J4 et J6 du porteur du projet, 2026-11-19).**

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Core as inventory
    participant Ext as scm-connector
    participant Forge as «Software System» GitHub/GitLab
    participant Persist as PostgreSQL
    participant Impact as impact-engine

    Core->>Core: tâche planifiée quotidienne (03:00, argos.inventory.import.cron)
    Core->>Persist: projets au marqueur de recorrélation resté posé
    Core->>Impact: relancer leur recorrélation (après validation, même fil)
    loop pour chaque projet ayant au moins un dépôt
        loop pour chaque dépôt du projet
            Core->>Ext: SBOM, sinon manifestes, de la branche principale
            Ext->>Forge: lecture seule (jeton en configuration)
            Forge-->>Ext: document ou erreur
            Ext-->>Core: octets et format reconnu
            opt refus, erreur de forge ou quota épuisé
                Core->>Persist: échec enregistré avec le dépôt, sans jeton
            end
        end
        opt au moins un dépôt importé
            Core->>Persist: verrou du projet, occurrences des dépôts importés remplacées, union recalculée
            Core->>Persist: marqueur de recorrélation posé
            Core->>Impact: InventoryReplaced (après validation, même fil)
            Impact->>Persist: impacts recalculés pour le projet, marqueur effacé
        end
    end
```

Aucun flux n'entre depuis une forge ou une CI : seule la tâche planifiée, ou un import manuel, déclenche un import. L'import manuel prend le même verrou consultatif par projet, si bien que deux imports d'un même projet s'exécutent l'un après l'autre. Un dépôt en échec garde son dernier import réussi ; une recorrélation en échec laisse le marqueur posé, et le passage suivant la relance. La tâche est désactivée dans le profil de test ; la pile E2E l'exécute toutes les 5 secondes contre les forges simulées (§8.5).

## 6.8 Scénario nominal — import manuel d'une SBOM par l'API

**Type : UML sequence diagram. Portée : import manuel d'une SBOM CycloneDX JSON depuis la vue d'inventaire de l'IHM, du contrôle de rôle à la limite de débit (INV-13, INV-16, changement `alimenter-inventaire-et-completer-ihm`, DC-1 de sa conception ; décision du porteur du projet, 2026-11-26).**

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Contributeur as Contributeur de l'espace
    participant UI as Vue.js 3 SPA (vue d'inventaire)
    participant API as API & Security (InventoryResource, Access)
    participant Core as inventory (InventoryService)
    participant Persist as PostgreSQL
    participant Impact as impact-engine

    Contributeur->>UI: choisit un fichier SBOM
    UI->>API: POST /api/v1/projects/{id}/inventory/sbom (JSON, jeton)
    API->>API: contributeur ou administrateur de l'espace du projet ?
    alt projet inconnu ou appelant non membre
        API-->>UI: 404 (refus journalisé NON_MEMBRE pour un non-membre)
    else lecteur
        API-->>UI: 403 (refus journalisé ROLE_INSUFFISANT)
    else autorisé
        API->>API: débit du compte dans la limite (INV-16) ?
        alt débit dépassé
            API-->>UI: 429 LIMITE_DEBIT et Retry-After (rien n'est analysé ni importé)
        else dans la limite
            API->>Core: importSbom(projet, document, "import manuel")
            Core->>Core: contrôle CycloneDX 1.5 ou 1.6, taille (20 Mio)
            alt document refusé
                Core->>Persist: échec enregistré, inventaire en place conservé
                Core-->>API: REJECTED et motif
            else document conforme
                Core->>Persist: verrou du projet, inventaire du dépôt principal remplacé
                Core->>Impact: InventoryReplaced (après validation, même fil)
                Core-->>API: IMPORTED, origine SBOM, nombre de composants
            end
            API-->>UI: 200 et issue de l'import
        end
    end
```

L'API contrôle le rôle, le module `inventory` écrit : le traitement est celui de l'import planifié (§6.7), avec le même verrou par projet et la même recorrélation après validation (INV-08, INV-09). Un refus de rôle n'écrit rien. La limite de débit s'applique après le contrôle de rôle : un lecteur refusé ne la consomme pas, et un même compteur par compte (`argos.forges.debit.requetes-par-minute`, 6 par minute) couvre les imports de SBOM, les imports de manifestes et les relances (INV-16). L'import de manifestes (`…/inventory/manifests`) et la relance depuis les dépôts (`…/inventory/refresh`, 409 `PROJET_SANS_DEPOT` sans dépôt) suivent la même séquence de contrôle ; la collecte immédiate de l'activité (`…/activite/collecte`) a son propre compteur par compte, de même valeur (`ActiviteResource`) ; la création d'un projet et le rattachement ou le détachement d'un dépôt exigent le rôle d'administrateur de l'espace (INV-12). Un corps HTTP au-delà de 24 Mio (`quarkus.http.limits.max-body-size`) est refusé par le serveur HTTP avant l'API, sans réponse garantie au client : la connexion peut être coupée pendant l'envoi du corps (fiche [`inventaire-sbom`](../../specifications/inventaire-sbom.md#écarts-constatés)).

## 6.9 Scénario nominal — suggestions de l'IA sur le référentiel des standards

**Type : UML sequence diagram. Portée : production des suggestions `HOLD` par la tâche quotidienne du radar (RAD-08, changement `alimenter-inventaire-et-completer-ihm`, DC-2 de sa conception ; BE-0029).**

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Alert as alerting (RappelsRadar)
    participant Impact as impact-engine (RadarProjets, SuggestionsRadar)
    participant Release as release-radar (CalendrierSorties)
    participant AI as ai-gateway
    participant Cat as catalog (ReferentielEspace)

    Alert->>Alert: tâche planifiée argos-radar-quotidien (06:00)
    Alert->>Impact: actualiser (cycles de vie, dettes de version)
    Alert->>Impact: produire les suggestions du jour
    loop technologie recommandée, reliée au calendrier, hors HOLD
        Impact->>Release: fin de support de la version recommandée
        opt fin de support atteinte et aucune suggestion en attente
            Impact->>AI: prompt suggestion-standard (données publiques)
            alt sortie validée, avis 1
                Impact->>Cat: suggerer(espace, clé, HOLD, version, justification)
            else passerelle indisponible ou sortie refusée
                Impact->>Impact: journaliser, technologie suivante
            else autre avis
                Impact->>Impact: technologie suivante
            end
        end
    end
    Alert->>Alert: rappels d'échéance
```

La suggestion est enregistrée `EN_ATTENTE` et n'a d'effet qu'acceptée par un administrateur de l'espace, depuis l'API ou la vue radar de l'IHM (RAD-02, RAD-09) ; le référentiel n'est jamais modifié par la tâche. Une erreur d'accès aux données d'un espace est journalisée et n'arrête que cet espace ; une erreur imprévue est retenue dans le bilan de la tâche et relancée en fin de passage (§8.5).


## 6.10 Scénario nominal — résumé en français d'un élément de veille

**Type : UML sequence diagram. Portée : lecture d'une page de « Ma veille » ou d'« Actualités » par un utilisateur qui a choisi « faits et résumé », et production du résumé en arrière-plan (IAG-06, changement `enrichir-ma-veille`, D1 de sa conception ; BE-0029).**

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Ihm as argos-ui
    participant Api as api (CompositionVeille, ActualitesResource)
    participant Web as signal (ResumesVeille)
    participant AI as ai-gateway (ProductionResumes)
    participant Pass as ai-gateway (PasserelleIa)
    participant Base as PostgreSQL (ia_resume)

    Ihm->>Api: GET /api/v1/me/veille ou /me/actualites
    Api->>Api: lire la préférence de contenu du compte (une fois par requête)
    alt contenu « faits seuls » (défaut)
        Api-->>Ihm: page de faits, sans lecture ni demande de résumé
    else contenu « faits et résumé »
        Api->>Web: résumés de la page
        Web->>Base: lire les résumés des éléments de la page (une requête, RLS du compte)
        loop élément sans résumé et avec texte à résumer
            Web->>AI: demander(nature, élément, version du prompt)
            AI-->>Web: demandée, déjà en cours, différée, file pleine ou IA inactive
        end
        Web-->>Api: résumés conservés
        Api-->>Ihm: page de faits avec résumé et mention IA (éléments déjà résumés)
    end
    AI-)Pass: demander (tâche resume-actualite ou resume-avis, entrées publiques) en arrière-plan
    alt sortie validée
        Pass-->>AI: résumé et modèle
        AI->>Base: conserver (clé nature, élément, version) sans doublon
    else refus, quota ou plafond épuisé, panne, sortie refusée
        Pass-->>AI: issue
        AI->>AI: mémoriser l'échec jusqu'au délai de reprise, compter l'issue
    end
```

La page part toujours avant l'appel au modèle : le résumé produit paraît à la consultation suivante et, à chaque refus, les faits restent affichés. Une demande est idempotente par sa clé (nature, élément, version du prompt) ; l'exécuteur est borné (un fil, 64 demandes en file), une clé en échec n'est redemandée qu'après `argos.ia.resumes.nouvel-essai` (15 minutes), ou après `argos.ia.resumes.nouvel-essai-sortie-invalide` (un jour) quand sa sortie a été rejetée, et un refus de quota ou de plafond ne retarde que l'espace imputé. Le modèle ne reçoit que le titre et le texte de la source, entrées publiques ; le résumé est conservé comme texte (365 jours, règle `resumes-ia`, §8.7) et n'écrit aucune donnée d'impact, de droit ni de préférence. Une erreur imprévue de l'exécuteur est retenue par la frontière d'erreur du traitement `resume-ia` (§8.5).
