# Fiche capacité : `collecte-avis-securite`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `COL` |
| Spec de référence | [`/openspec/specs/collecte-avis-securite/spec.md`](/openspec/specs/collecte-avis-securite/spec.md) |
| Changements archivés | [`2026-11-20-formaliser-chaine-securite-poc`](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/specs/collecte-avis-securite/spec.md) (COL-01 à COL-08) ; [`2026-11-20-automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/specs/collecte-avis-securite/spec.md) (COL-09, COL-10) ; [`2026-11-25-isoler-erreurs-aux-frontieres`](/openspec/changes/archive/2026-11-25-isoler-erreurs-aux-frontieres/proposal.md) (COL-11, archivé) ; [`2026-11-26-rendre-ingestion-asynchrone`](/openspec/changes/archive/2026-11-26-rendre-ingestion-asynchrone/proposal.md) (COL-04 modifiée, COL-12, archivé) |
| Changement archivé du 2026-12-13 | [`completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md) (COL-18) |
| Changement archivé du 2026-12-27 | [`borner-la-reprise-de-l-enrichissement`](/openspec/changes/archive/2026-12-27-borner-la-reprise-de-l-enrichissement/proposal.md) (COL-04 modifiée) |
| Statut de la capacité | **livrée**, implémentée dans `argos-server` : paquets `io.argos.ingestion`, `io.argos.signal`, `io.argos.vulnintel` |
| Composants (arc42 §5) | `source-ingestion`, `signal`, `vuln-intel`, `audit`, adaptateur PostgreSQL |
| Autres changements archivés | [`2026-12-02-debloquer-file-enrichissement`](/openspec/changes/archive/2026-12-02-debloquer-file-enrichissement/proposal.md) (COL-15 à COL-17, archivé) ; [`2026-12-02-fiabiliser-amorcage-osv`](/openspec/changes/archive/2026-12-02-fiabiliser-amorcage-osv/proposal.md) (COL-13, COL-14, archivé) |

Les exigences COL-01 à COL-17 de cette fiche viennent des changements archivés listés ci-dessus et portent le statut [EXIGENCE] dans la spec de référence, leur changement étant archivé et prouvé par un test versionné ; la capacité est livrée, et chaque ligne porte son classement et sa preuve. Une seule ligne n'est portée par aucune exigence de la spec de référence : la tentative ratée non comptée d'un signal redemandé pendant un passage de l'enrichissement (changement `garantir-correlation-signaux`, archivé le 2026-12-09, dont la spec ne reprend pas COL-15) ; elle n'est pas classée [EXIGENCE].

## Objectif

Disposer, sans veille manuelle, des avis de vulnérabilité qui concernent les composants open source, sous une forme normalisée et traçable, afin que la corrélation (`correlation-impact`) puisse désigner les projets touchés. Source : arc42 §1.2 objectifs 1 et 2 ; BE-0058.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| OSV | publie les avis, source principale | [EXISTANT] — `io.argos.ingestion.osv.OsvAdvisoryFeed`, `chain/CollecteTest#col01S1EtCol02S1NouvelAvisCollecteEtProvenanceConsultable` (source simulée) ; BE-0058 (Accepté) |
| NVD, CISA KEV, FIRST EPSS, CERT-FR | enrichissent les signaux | [EXISTANT] — `io.argos.vulnintel` ; `chain/EnrichmentTest#col04S1ExploitationAvereeSignaleeParKev`, `#col04S2NvdRattacheAuSignalExistant`, `#col04S3SourceSecondaireIndisponible` (EPSS), `chain/SynchronisationPlanifieeTest#col09S5IndexCertFrRafraichiAChaqueEcheanceSansBloquer` (CERT-FR) (sources simulées) ; BE-0058 (Accepté) |
| Utilisateur autorisé (arc42 §1.3, « Utilisateur ») | consulte les signaux et leur provenance | [EXIGENCE] — COL-02-S1 |
| Exploitant (administrateur plateforme, arc42 §1.3) | surveille l'état des sources et relance une synchronisation, par l'écran « Sources officielles » ou par l'API | [EXIGENCE] — COL-07, COL-12 ; droits : voir « Droits d'accès et restrictions » |
| API d'exploitation (`API & Security`) | déclenche une synchronisation à la demande de l'exploitant | [EXISTANT] — `POST /api/v1/ops/sources/{id}/synchronizations` |
| Planificateur du serveur (`quarkus-scheduler`) | déclenche la synchronisation de chaque source toutes les heures par défaut (COL-09) | [EXISTANT] — tâche `signal-synchronisation-sources` (`io.argos.signal.SynchronisationPlanifiee`, 2026-11-19) ; [DÉCISION] J1, porteur du projet, 2026-11-19 ; ARCH-0053 (Accepté) ; exigence [EXIGENCE] — COL-09 |

## Périmètre et exclusions

- **Inclus** : collecte OSV, enrichissement, normalisation en signal, historisation des modifications, idempotence, reprise sur erreur, état dégradé, mise à l'écart des avis non conformes.
- **Exclu** : corrélation avec les projets (`correlation-impact`), alertes (lot 2), analyse IA, autres familles de signaux (releases, réglementation, RSS).
- **Écran** : [DÉCISION — porteur du projet, 2026-12-12 ; [`completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md), COL-18] « Paramètres » > « Sources officielles » (`#/exploitation/sources`, `argos-ui/src/views/SourcesOfficiellesView.vue`) est proposé à l'administrateur plateforme. Il montre l'état de chaque source d'avis, sa dernière réussite, son dernier échec et sa dernière erreur ; ses avis écartés et ses événements se lisent à l'ouverture de leur liste, 20 par page. La relance annonce le démarrage du traitement ou le refus du serveur (`SYNCHRONISATION_EN_COURS`, `LANCEMENT_SATURE`). Le même écran porte la collecte du Journal officiel ([`veille-reglementaire`](veille-reglementaire.md)). Pour un autre compte, il affiche le refus du serveur, sans aucune donnée.

## Préconditions et déclencheurs

- La source OSV est configurée et joignable depuis l'environnement (proxy sortant selon politique SI : arc42 §7.3) [QUESTION].
- Déclencheur : synchronisation planifiée ou reprise après redémarrage (arc42 §6.3, §6.4). [DÉCISION — porteur du projet, 2026-11-19 ; J1, Q-COL-1] Les sources d'avis (OSV, CERT-FR et autres collecteurs existants) sont synchronisées toutes les heures par la planification existante (`quarkus-scheduler`, ARCH-0053), avec le curseur delta existant ; fréquence configurable. Exigence COL-09 [EXIGENCE] du changement archivé [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/proposal.md) ; implémentée [EXISTANT] par la tâche `signal-synchronisation-sources`, cadence `argos.ingestion.planification.cadence` (`1h` par défaut, variable `ARGOS_INGESTION_PLANIFICATION_CADENCE`, `off` la désactive), désactivée dans le profil de test et exécutée toutes les 5 secondes dans la pile E2E, contre des sources simulées (la campagne de performance la met à `off`). Le CERT-FR, source d'enrichissement sans curseur, est rafraîchi à chaque échéance (index invalidé puis relu à la consultation suivante, COL-09-S5).

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Entrée : avis OSV | identifiant, paquets (PURL), plages de versions, alias CVE, dates | identifiant externe obligatoire ; contenu traité comme donnée non fiable (arc42 §8.3) | [EXIGENCE] — COL-01, COL-02-S2, COL-08 |
| Entrée : données d'enrichissement | score/fiche NVD, présence KEV, probabilité EPSS, avis CERT-FR | rattachées par identifiant (CVE) | [EXIGENCE] — COL-04 |
| Sortie : signal de sécurité | contenu normalisé, provenance, historique des versions | un signal logique par source + identifiant externe | [EXIGENCE] — COL-01, COL-03 |
| Sortie : zone d'échec | avis rejeté, motif, provenance | aucune suppression silencieuse (arc42 §11.2) | [EXIGENCE] — COL-08 |
| Sortie : événement d'exploitation | passage en `DEGRADED` | daté, visible de l'exploitant | [EXIGENCE] — COL-07 |
| Sortie : requête à NVD | `?cveId=<CVE>`, avec la clé d'API facultative dans l'en-tête `apiKey` | au plus 5 requêtes par fenêtre glissante de 30 secondes sans clé, 50 avec clé (COL-16) | [EXIGENCE] — COL-16 |

### Limite publique de NVD

[EXIGENCE] NVD borne le débit de ses API : sans clé d'API, 5 requêtes par fenêtre glissante de 30 secondes ; avec une clé, 50 sur la même fenêtre ; la clé se transmet dans l'en-tête `apiKey` et sa valeur est sensible à la casse ; une requête refusée pour dépassement reçoit le statut 429. Source : NIST National Vulnerability Database, pages [« Start Here »](https://nvd.nist.gov/developers/start-here), [« API Key Request »](https://nvd.nist.gov/developers/request-an-api-key) et [« API User Workflows »](https://nvd.nist.gov/developers/api-workflows), relevées le 2026-11-30 par une recherche sur `nvd.nist.gov` (le contenu des pages n'a pas pu être extrait directement).

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| OSV est la source principale ; les autres enrichissent | COL-01, COL-04 | BE-0058 | [EXIGENCE] — COL-01, COL-04 |
| Un avis = un signal logique ; les modifications sont historisées | COL-03 | arc42 §6.1 ; baseline v2.3 §4 | [EXIGENCE] — COL-03 |
| L'historique des versions est borné : au-delà de 365 jours (`argos.conservation.versions-avis`), restent la version courante, les versions précédentes (COL-03-S2) et les versions citées par un impact | EXP-26 (fiche [`exploitation-plateforme`](exploitation-plateforme.md)) | AUD-PER-35 ; durée : décision du porteur du projet, 2026-11-29 | [EXIGENCE] — EXP-26 ; changement archivé [`completer-conservation-donnees`](/openspec/changes/archive/2026-12-02-completer-conservation-donnees/proposal.md) |
| Un signal conserve sa provenance complète | COL-02 | arc42 §4.2 P3 | [EXIGENCE] — COL-02 |
| Le curseur n'avance qu'après persistance durable | COL-05 | arc42 §6.3 | [EXIGENCE] — COL-05 |
| Retry borné, `Retry-After` respecté, erreurs permanentes distinguées | COL-06 | arc42 §6.3, §8.5 | [EXIGENCE] — COL-06 |
| Seuil d'échec → `DEGRADED` + événement d'exploitation | COL-07 | arc42 §6.3 | [EXIGENCE] — COL-07 |
| Avis non normalisable → zone d'échec, lot poursuivi | COL-08 | arc42 §8.3, §8.5, §11.2 | [EXIGENCE] — COL-08 |
| Synchronisation planifiée de chaque source, une heure par défaut, depuis le curseur persisté ; aucune seconde synchronisation d'une source déjà en cours ; index d'enrichissement rafraîchis à chaque cadence | COL-09 | décision J1 du porteur du projet, 2026-11-19 ; ARCH-0053 | [EXIGENCE] — `automatiser-chaine-veille` (archivé) ; implémentée et vérifiée le 2026-11-19 (`chain/SynchronisationPlanifieeTest` et `signal/SynchronisationPlanifieeTest`) |
| Avis connu inchangé si l'empreinte de son contenu normalisé est identique ; sinon nouvelle version | COL-10 | décision J2 du porteur du projet, 2026-11-19 | [EXIGENCE] — `automatiser-chaine-veille` (archivé) ; implémentée et vérifiée le 2026-11-19 (`ingestion/EmpreinteNormaliseeTest`, `chain/CollecteTest`) |
| L'enrichissement suit l'enregistrement du signal sans le retarder : le signal attend dans une file persistante, traitée par lots hors transaction ; une source indisponible est retentée avec un délai croissant, jusqu'à l'abandon du signal à la huitième tentative (COL-15), et un signal à CVE resté sans enrichissement et sans ligne dans la file y est replacé | COL-04 | AUD-PER-02 ; ARCH-0053 (Accepté) ; borne : [DÉCISION] du porteur du projet, 2026-12-24 (règle des contradictions) | [EXIGENCE] — `rendre-ingestion-asynchrone` (archivé), `borner-la-reprise-de-l-enrichissement` ; vérifiée par `chain/EnrichmentTest`, dont `#col04SourceToujoursIndisponibleRetenteeJusquALAbandon` pour la borne |
| Un signal dont l'enrichissement échoue sur une erreur compte une tentative et est reporté avec les réglages de report (8 tentatives, 5 minutes doublées jusqu'à 6 heures), puis abandonné ; les autres signaux du passage sont traités ; un signal abandonné le reste jusqu'à la prochaine modification de l'avis. Une tentative ratée n'est pas comptée si le signal a été demandé de nouveau pendant le passage : l'abandon d'un avis souvent modifié et toujours en échec est donc retardé | COL-15 | AUD-QUA-24 ; arc42 §8.5 ; réglages et abandon persistant : décisions Q-1 et Q-2 du porteur du projet, 2026-11-29 ; tentative non comptée après une nouvelle demande : décision du porteur du projet, 2026-12-05 | [EXIGENCE] — [`debloquer-file-enrichissement`](/openspec/changes/archive/2026-12-02-debloquer-file-enrichissement/proposal.md) (archivé) ; vérifiée par `chain/EnrichmentTest` ; tentative non comptée : [DÉCISION] et [EXISTANT] (`signal/FileAttente#reporter`, `chain/EnrichmentTest#signalModifiePendantUnPassageEnEchecResteEchu`), aucune exigence de la spec de référence ne l'énonce pour la file d'enrichissement (changement archivé [`garantir-correlation-signaux`](/openspec/changes/archive/2026-12-09-garantir-correlation-signaux/proposal.md), dont la spec ne reprend pas COL-15) : non classée [EXIGENCE] |
| Au plus 5 requêtes à NVD par fenêtre glissante de 30 secondes sans clé d'API, 50 avec la clé facultative ; une requête au-delà est différée à la fin de la fenêtre, sans tentative ; la clé n'apparaît dans aucun journal | COL-16 | limite publique de NVD ; AUD-PER-31, AUD-PER-02 ; clé facultative : décision Q-5 du porteur du projet, 2026-11-29 | [EXIGENCE] — [`debloquer-file-enrichissement`](/openspec/changes/archive/2026-12-02-debloquer-file-enrichissement/proposal.md) ; vérifiée par `vulnintel/LimiteurNvdTest`, `chain/EnrichmentTest`, `chain/EnrichissementCleNvdTest` |
| Seuls les signaux porteurs d'un identifiant CVE sont soumis à l'enrichissement, par date de dernière demande décroissante, sans part réservée à l'arriéré | COL-17 | AUD-PER-31 ; décision Q-3 du porteur du projet, 2026-11-29 | [EXIGENCE] — [`debloquer-file-enrichissement`](/openspec/changes/archive/2026-12-02-debloquer-file-enrichissement/proposal.md) ; vérifiée par `chain/EnrichmentTest` |
| Le lancement par l'exploitant répond 202 avec l'identifiant du traitement, poursuivi en tâche de fond ; un traitement en cours, attente de reprise comprise, refuse un second lancement (409 `SYNCHRONISATION_EN_COURS`) | COL-12 | AUD-PER-01, AUD-PER-27 ; décision du porteur du projet, 2026-11-26 | [EXIGENCE] — `rendre-ingestion-asynchrone` (archivé) ; vérifiée par `chain/LancementSynchronisationTest` |
| Les archives OSV d'un amorçage (`<écosystème>/all.zip`) sont écrites dans le répertoire disque configuré (`argos.sources.osv.repertoire-archives`), jamais dans le répertoire temporaire du conteneur ; elles y restent ensemble jusqu'à la fin de la lecture, puis sont supprimées, y compris quand la lecture échoue ; une lecture supprime d'abord les archives laissées par un arrêt brutal | COL-13 | AUD-PER-30 ; décision Q-3 du porteur du projet, 2026-11-29 | [EXIGENCE] — [`fiabiliser-amorcage-osv`](/openspec/changes/archive/2026-12-02-fiabiliser-amorcage-osv/proposal.md) ; vérifiée par `ingestion/osv/OsvAdvisoryFeedTest` |
| Pendant la lecture des index et le téléchargement des archives, le traitement reçoit une marque de vie toutes les `argos.ingestion.heartbeat-interval` (5 minutes), intervalle plus court que l'expiration (30 minutes, démarrage refusé sinon) ; seul un traitement `RUNNING` avance le curseur ou se termine ; un traitement expiré est clos `FAILED` et remplacé au lancement suivant, qui reprend depuis le curseur [DÉCISION — porteur du projet, 2026-12-01], et le fil remplacé s'arrête en journalisant la perte | COL-14 | AUD-PER-32 ; cadence : décision Q-4 du porteur du projet, 2026-11-29 | [EXIGENCE] — [`fiabiliser-amorcage-osv`](/openspec/changes/archive/2026-12-02-fiabiliser-amorcage-osv/proposal.md) ; vérifiée par `chain/TraitementTenuTest`, `ingestion/SyncRecoveryTest`, `ingestion/osv/OsvAdvisoryFeedTest` |
| Une erreur imprévue, y compris due à un avis mal formé (PURL mal encodé), termine la synchronisation de sa source en `FAILED` (motif `PERMANENT`, compté pour `DEGRADED`), jamais `RUNNING` ; les autres sources du passage sont synchronisées, puis le passage relance l'erreur et se termine en échec visible. Un PURL mal encodé est illisible : l'avis est indexé par écosystème et nom | COL-11 | AUD-QUA-20 ; arc42 §8.5 (frontières d'erreur) ; décision « isoler puis relancer » du porteur du projet, 2026-11-24 | [EXIGENCE] — `isoler-erreurs-aux-frontieres` (archivé) ; vérifiée par `chain/FrontieresCollecteTest`, `chain/ResilienceTest` |

## Droits d'accès et restrictions

Les signaux de sécurité sont globaux, non rattachés à un espace (SEC-0055, contexte). Leur consultation exige une identité authentifiée (SEC-0057). L'état des sources, leurs avis en échec, leurs événements et le lancement d'une synchronisation (`/api/v1/ops/sources`) sont réservés à l'administrateur plateforme (arc42 §8.1, `SourceOperationsResource`) ; il n'existe pas de rôle d'exploitation distinct [EXISTANT].

## Effets de bord observables

- création ou mise à jour de signaux et de leur historique ;
- avancement du curseur de la source ;
- enregistrements dans la zone d'échec ;
- changement d'état de la source et événement d'exploitation ;
- mise en file de corrélation des signaux créés ou modifiés, corrélés par une tâche planifiée (capacité `correlation-impact`, COR-14).

## Qualités mesurables

| Qualité | Cible | Source | Statut |
|---|---|---|---|
| Perte d'avis lors d'une panne | 0 | arc42 §10.2 Q-03 ; QS-03 | [EXIGENCE] — COL-05 |
| Duplication logique après rejeu | 0 | arc42 §10.2 Q-03 ; QS-04 | [EXIGENCE] — COL-03 |
| Délai publication source → signal | « alerte sécurité < 1 h » | BE-0058, traçabilité | [DÉCISION] Q-6 du changement — porteur du projet, 2026-11-18 : cible de qualité mesurée pendant le POC, sans être un critère d'acceptation |
| Fraîcheur des sources | métrique à exposer, seuil non défini | arc42 §8.6 | [QUESTION] |

## Diagrammes

### DF-COL-1 — Synchronisation d'une source de vulnérabilités

- **Question** : comment un avis OSV devient-il un signal enrichi, et que se passe-t-il quand une source répond en erreur ?
- **Type** : UML séquence
- **Portée** : implémenté dans `argos-server` (`io.argos.ingestion.SourceSynchronizer`, `SyncStore`, `RetryPolicy`, `io.argos.ingestion.osv`, `io.argos.vulnintel`) ; une synchronisation se lance par `POST /api/v1/ops/sources/{id}/synchronizations` (202, poursuivie en tâche de fond, COL-12) ou par la tâche planifiée horaire `signal-synchronisation-sources` (`io.argos.signal.SynchronisationPlanifiee`, COL-09, changement `automatiser-chaine-veille`), qui suit la même séquence (DC-3 du changement)
- **Exigences** : COL-01, COL-03, COL-04, COL-05, COL-06, COL-12, COL-14, COL-15, COL-16, COL-17

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Plan as API & Security
    participant Ing as source-ingestion
    participant OSV as «Software System» OSV
    participant Sig as signal
    participant Vuln as vuln-intel
    participant Sec as «Software System» NVD / KEV / EPSS / CERT-FR
    participant DB as PostgreSQL

    Plan->>Ing: lancer la synchronisation OSV (demande de l'exploitant ou échéance planifiée)
    alt traitement déjà en cours, attente de reprise comprise
        Ing-->>Plan: refus (409 pour l'exploitant, source sautée pour l'échéance)
    else traitement démarré
        Ing-->>Plan: identifiant du traitement (202 pour l'exploitant), suite en tâche de fond
    end
    Ing->>DB: lire le dernier curseur persisté
    Ing->>OSV: demander les avis depuis le curseur
    loop pendant la réception des index et des archives
        OSV-->>Ing: octets reçus
        Ing->>DB: marque de vie du traitement encore RUNNING, au plus toutes les 5 minutes
    end
    alt réponse reçue
        OSV-->>Ing: avis publiés ou modifiés
        loop pour chaque avis
            Ing->>Ing: normaliser (voir DF-COL-2)
            Ing->>Sig: créer ou historiser le signal (source + identifiant externe)
            Sig->>DB: enregistrer signal, version et provenance
            Ing->>DB: avancer le curseur jusqu'à cet avis, dans la même transaction
            Sig--)Vuln: signal enregistré
            Vuln->>DB: placer le signal à CVE dans la file d'enrichissement
        end
    else 429 avec Retry-After, timeout ou 5xx
        OSV--xIng: erreur transitoire
        Ing->>DB: enregistrer tentative et erreur, curseur inchangé
        Ing->>Ing: attendre Retry-After ou un délai croissant, traitement toujours en cours, puis rejouer (tentatives bornées)
    else erreur permanente
        OSV--xIng: authentification refusée ou requête invalide
        Ing->>DB: enregistrer erreur permanente, sans nouvelle tentative
    end
    loop file d'enrichissement, tâche planifiée, hors transaction
        Vuln->>DB: lire les signaux échus non abandonnés, dernière demande d'abord (lot borné)
        Vuln->>Sec: lire les données d'enrichissement des CVE, débit vers NVD borné par requête
        alt toutes les sources répondent
            Vuln->>DB: rattacher l'enrichissement, retirer le signal de la file
        else source secondaire indisponible ou erreur
            Vuln->>DB: compter une tentative, reporter (délai croissant) ou abandonner, si non redemandé depuis sa lecture
        else requête à NVD différée par la limite de débit
            Vuln->>DB: reporter le signal à la fin de la fenêtre, sans tentative, si non redemandé depuis sa lecture
        end
    end
```

Le curseur avance avec chaque avis, dans la transaction qui l'enregistre ou le met à l'écart (COL-05) [EXISTANT] — `argos-server/src/main/java/io/argos/ingestion/AdvisoryPersister.java` (`persist`, `persistFailure`), `SyncStore#advanceCursor` : une panne entre deux avis fait reprendre la lecture après le dernier avis enregistré, et l'idempotence (COL-03) absorbe un avis reçu deux fois. L'enrichissement est facultatif et différé : la synchronisation n'attend aucune source secondaire (COL-04-S4), et un enrichissement manquant est repris par la file (COL-04-S3), jusqu'à l'abandon du signal (COL-15). Le débit vers NVD est tenu en mémoire, propre à l'instance ; les CVE auxquelles NVD a répondu pour la demande en cours le sont aussi, si bien qu'un signal qui en porte plus qu'une fenêtre n'en admet progresse d'un passage à l'autre, et qu'elles sont réinterrogées après un redémarrage (DF-COL-4). La synchronisation se lance à la demande de l'exploitant par l'API d'exploitation, ou toutes les heures par le planificateur (COL-09, changement `automatiser-chaine-veille`) : la tâche planifiée suit la même séquence, saute une source déjà en cours de synchronisation (index unique `sync_run_one_running`) et retente une source `DEGRADED` [EXISTANT, 2026-11-19].

### DF-COL-2 — Traitement d'un avis reçu

- **Question** : quelle décision le système prend-il pour chaque avis reçu ?
- **Type** : organigramme (flowchart), pas un diagramme UML
- **Portée** : existant vérifié (`io.argos.ingestion.SourceSynchronizer`, `EmpreinteNormalisee` ; `chain/CollecteTest#col03S1EtS2RejeuIdempotentEtModificationHistorisee`, `#col08S1EtCol02S2AvisMalformeMisALEcartSansBloquerLeLot`, `#col10ContenuRevenuAUneVersionAnterieure`)
- **Exigences** : COL-02, COL-03, COL-08

```mermaid
flowchart TD
    A["Avis reçu de la source"] --> B{"Identifiant externe présent<br/>et contenu normalisable ?"}
    B -- non --> F["Zone d'échec : avis, motif, provenance<br/>(COL-08, COL-02-S2)"]
    B -- oui --> C{"Signal existant pour<br/>source + identifiant externe ?"}
    C -- non --> N["Créer le signal et sa provenance<br/>(COL-01, COL-02)"]
    C -- oui --> D{"Empreinte du contenu normalisé identique<br/>à celle de la version courante ? (COL-10)"}
    D -- oui --> I["Aucun effet<br/>(COL-03-S1)"]
    D -- non --> H["Historiser la nouvelle version<br/>sur le même signal (COL-03-S2)"]
    F --> S["Avis suivant du lot"]
    N --> S
    I --> S
    H --> S
```

Un avis rejeté n'interrompt pas le lot (COL-08-S1). [DÉCISION — porteur du projet, 2026-11-19 ; J2, Q-COL-2] « Contenu identique » signifie : même empreinte (hash) du contenu normalisé ; sinon l'avis est mis à jour (COL-10, changement `automatiser-chaine-veille`). Depuis le volet A (2026-11-19), le code compare l'empreinte du contenu normalisé [EXISTANT] : `io.argos.ingestion.EmpreinteNormalisee`, SHA-256 du JSON canonique (clés triées, sans espaces) de l'identifiant externe, du titre, du résumé, de la gravité, des alias triés, des paquets affectés triés avec leurs plages et versions, de la date de publication et de la date de retrait ; la date de modification déclarée par la source et la date de collecte en sont exclues (la date de modification par COL-10-S2 [EXIGENCE]). L'empreinte du contenu brut reste enregistrée pour l'audit. Un signal antérieur à la migration V18 reçoit son empreinte normalisée au premier passage, sans nouvelle version (COL-10-S4).

### DF-COL-3 — État de synchronisation d'une source

- **Question** : comment une source passe-t-elle en état dégradé et en sort-elle ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : existant vérifié (`io.argos.ingestion.SyncStore`, `SanteSources` ; `chain/ResilienceTest#col07S1EtS2SourceDegradeePuisRetourALaNormale`) ; seul l'état `DEGRADED` est nommé par les sources (arc42 §6.3) ; `Nominale` et `En échec` sont les libellés du diagramme pour `NOMINAL` et `FAILING`
- **Exigences** : COL-06, COL-07

```mermaid
stateDiagram-v2
    state "Nominale" as Nominale
    state "En échec (compteur < seuil)" as EnEchec
    state "DEGRADED" as Degraded

    [*] --> Nominale
    Nominale --> EnEchec: synchronisation en erreur
    EnEchec --> EnEchec: nouvel échec, compteur incrémenté
    EnEchec --> Nominale: synchronisation réussie
    EnEchec --> Degraded: seuil d'échec atteint / événement d'exploitation
    Degraded --> Nominale: synchronisation réussie (COL-07-S2)
```

Seuils décidés le 2026-11-16 (Q-4) [DÉCISION] : 5 tentatives par synchronisation avec attente exponentielle ; `DEGRADED` après 3 synchronisations consécutives en échec. Ce sont les valeurs par défaut de `argos.ingestion.max-attempts` et `argos.ingestion.degraded-threshold`. Le retour de `DEGRADED` à `Nominale` sur succès est une interprétation validée par le porteur du projet le 2026-11-16 [DÉCISION] (COL-07-S2, voir « Interprétations introduites par un changement »). Dans le code, `Nominale` vaut `NOMINAL` et `En échec` vaut `FAILING`.

### DF-COL-4 — Cycle de vie d'un signal dans la file d'enrichissement

- **Question** : quand un signal quitte-t-il la file d'enrichissement, et quand y revient-il ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : implémenté dans `argos-server` (`io.argos.vulnintel.FileEnrichissement`, `TraitementEnrichissements`)
- **Exigences** : COL-04, COL-15, COL-16, COL-17

```mermaid
stateDiagram-v2
    state "Échu" as Echu
    state "Reporté" as Reporte
    state "Abandonné" as Abandonne

    [*] --> Echu: signal à CVE enregistré ou modifié
    Echu --> [*]: toutes les sources ont répondu
    Echu --> Reporte: source indisponible ou erreur, tentative comptée
    Echu --> Reporte: requête à NVD différée, sans tentative
    Reporte --> Echu: échéance atteinte ou avis modifié
    Echu --> Abandonne: huitième tentative en échec
    Abandonne --> Echu: avis modifié, tentatives à zéro
```

Un signal abandonné reste dans la table de la file, daté, hors des passages et du rattrapage. La jauge `argos_enrichissement_file` compte les signaux échus, reportés et abandonnés. Un signal demandé de nouveau (avis modifié) pendant un passage dont l'enrichissement échoue ou est différé par le débit vers NVD n'est ni reporté, ni différé, ni abandonné par ce passage : il reste échu pour le passage suivant, avec ses tentatives, sans compter la tentative ratée (COL-15 ; même garde que la file de corrélation, COR-16) [EXISTANT] — `signal/FileAttente#reporter` et `#abandonner` (gardés par `demande_le`), `vulnintel/FileEnrichissement#differer` ; vérifiée par `chain/EnrichmentTest#signalModifiePendantUnPassageEnEchecResteEchu` et `#signalModifiePendantUnPassageDiffereResteEchu` ; [DÉCISION] du porteur du projet, 2026-12-05 ; aucune exigence de la spec de référence ne l'énonce pour la file d'enrichissement (changement `garantir-correlation-signaux`, archivé le 2026-12-09 ; COL-15 inchangée) : ligne non classée [EXIGENCE]. Un avis souvent modifié et toujours en échec voit donc son abandon retardé [DÉCISION — décision du porteur du projet, 2026-12-05].

### DF-COL-5 — Cycle de vie d'un traitement de synchronisation

- **Question** : par quels états passe un traitement de synchronisation (`sync_run`), et quelles écritures lui sont refusées ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : existant vérifié [EXISTANT] — `argos-server/src/main/java/io/argos/ingestion/SyncStore.java` (`startOrResume`, `attendreReprise`, `abandonner`, `succeed`, `fail`, `recoverExpired`), `argos-server/src/main/java/io/argos/ingestion/SourceSynchronizer.java`, contrainte `state` et index `sync_run_one_running` de `argos-server/src/main/resources/db/migration/V3__collecte_avis_securite.sql` ; `argos-server/src/test/java/io/argos/chain/LancementSynchronisationTest.java`, `argos-server/src/test/java/io/argos/chain/TraitementTenuTest.java`, `argos-server/src/test/java/io/argos/ingestion/SyncRecoveryTest.java`
- **Exigences** : COL-05, COL-06, COL-09, COL-11, COL-12, COL-14

```mermaid
stateDiagram-v2
    [*] --> RUNNING: lancement accepté
    RUNNING --> RUNNING: erreur transitoire, attente puis reprise
    RUNNING --> SUCCEEDED: avis enregistrés
    RUNNING --> FAILED: échec définitif
    RUNNING --> FAILED: expiré, remplacé
    RUNNING --> RETRYABLE: interrompu
    RETRYABLE --> RUNNING: lancement suivant
    SUCCEEDED --> [*]
    FAILED --> [*]
```

Une source a au plus un traitement `RUNNING` (index unique `sync_run_one_running`) : tant qu'il existe et n'a pas expiré, un lancement est refusé, par 409 `SYNCHRONISATION_EN_COURS` pour l'exploitant, par un saut de la source pour l'échéance planifiée (COL-09-S2, COL-12-S2). L'attente d'une nouvelle tentative ne quitte pas `RUNNING` (COL-12-S3). Chaque écriture d'un traitement porte la garde `state = 'RUNNING'` : le fil d'un traitement qui n'est plus `RUNNING` n'avance pas le curseur, ne le marque ni réussi ni en échec, et s'arrête en journalisant la perte (`TraitementPerdu`, COL-14-S2). `SUCCEEDED` et `FAILED` sont terminaux ; aucune transition ne ramène un traitement terminé à `RUNNING`.

| Transition | Déclencheur | Effet | Preuve |
|---|---|---|---|
| lancement accepté | demande de l'exploitant ou échéance planifiée, sans traitement `RUNNING` ni `RETRYABLE` | nouvelle ligne `sync_run`, tentatives à zéro | `SyncStore#startOrResume` |
| erreur transitoire, attente puis reprise | 429, délai dépassé ou 5xx, tentatives restantes (COL-06) | tentative enregistrée dans `sync_attempt`, `next_attempt_at` posé, puis lecture reprise depuis le curseur | `SyncStore#attendreReprise`, `#reprendre` |
| avis enregistrés | lecture terminée sans erreur | `finished_at` posé, source `NOMINAL` (DF-COL-3) | `SyncStore#succeed`, `#sourceSucceeded` |
| échec définitif | erreur permanente de la source (`PERMANENT`), tentatives épuisées (`EXHAUSTED`), panne d'accès aux données ou erreur imprévue (`PERMANENT`, COL-11) | `error_kind` et `last_error` posés, échec compté pour l'état de la source (DF-COL-3) | `SourceSynchronizer#apresErreurDeSource`, `#echecPermanent`, `SyncStore#fail`, `#sourceFailed` |
| expiré, remplacé | lancement suivant alors que la dernière marque de vie date de plus de `argos.ingestion.running-expiry` (30 minutes) | traitement clos, un nouveau traitement démarre depuis le curseur (COL-14) | `SyncStore#startOrResume` |
| interrompu | attente d'une tentative interrompue ; file des lancements de l'exploitant pleine (409 `LANCEMENT_SATURE`) ; traitement expiré constaté au démarrage du serveur (COL-05-S2) | `next_attempt_at` effacé, tentatives conservées | `SyncStore#abandonner`, `#recoverExpired`, `SourceOperations#lancer`, `SyncRecovery` |
| lancement suivant | demande de l'exploitant ou échéance planifiée | le traitement `RETRYABLE` le plus ancien de la source est repris, sans nouvelle ligne | `SyncStore#startOrResume` |

### DF-COL-6 — Relance d'une synchronisation depuis « Sources officielles »

- **Question** : que se passe-t-il, de l'écran à la base, quand l'administrateur plateforme relance la synchronisation d'une source, et quand la relance est-elle refusée ?
- **Type** : UML séquence
- **Portée** : existant vérifié [EXISTANT] — `argos-ui/src/views/exploitation/SourceAvis.vue`, `argos-ui/src/api/exploitation.ts` (`relancerSynchronisation`), `argos-server/src/main/java/io/argos/api/SourceOperationsResource.java`, `argos-server/src/main/java/io/argos/signal/SourceOperations.java`, `argos-server/src/main/java/io/argos/ingestion/LancementSynchronisation.java` ; `argos-server/src/test/java/io/argos/chain/LancementSynchronisationTest.java`, `argos-ui/tests/vues/sources-officielles.spec.ts`
- **Exigences** : COL-12, COL-18

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor Adm as Administrateur plateforme
    participant IHM as argos-ui (SourceAvis)
    participant API as api (SourceOperationsResource)
    participant Sig as signal (SourceOperations)
    participant Ing as source-ingestion
    participant DB as PostgreSQL

    Adm->>IHM: « Relancer la synchronisation »
    IHM->>API: POST /api/v1/ops/sources/{id}/synchronizations
    alt compte sans le rôle d'administrateur plateforme
        API-->>IHM: 403, refus journalisé
    else source inconnue
        API-->>IHM: 404
    else demande recevable
        API->>Sig: lancer(id)
        Sig->>Ing: demarrer(id)
        Ing->>DB: clore le traitement RUNNING expiré, chercher un traitement RUNNING
        alt traitement RUNNING, attente de reprise comprise
            API-->>IHM: 409 SYNCHRONISATION_EN_COURS
        else aucun traitement en cours
            Ing->>DB: reprendre le traitement RETRYABLE ou créer un traitement RUNNING
            Sig->>Ing: poursuivreEnFond(id, runId)
            alt file des lancements pleine
                Sig->>DB: traitement RETRYABLE
                API-->>IHM: 409 LANCEMENT_SATURE
            else lancement admis
                API-->>IHM: 202 avec sourceId et runId
                IHM-->>Adm: « Synchronisation démarrée »
                Ing->>DB: synchroniser en tâche de fond (DF-COL-1)
            end
        end
    end
```

La réponse 202 précède la fin de la synchronisation : l'écran annonce le démarrage, et l'issue se lit dans l'état de la source après actualisation (COL-12-S1, COL-18-S2). Un refus du serveur est affiché par l'écran sans seconde tentative (COL-18-S3). Après `LANCEMENT_SATURE`, le traitement reste `RETRYABLE` et la prochaine échéance planifiée le reprend (DF-COL-5) ; ce refus n'est porté par aucune exigence de la spec de référence et n'a pas de test côté serveur [EXISTANT] — `SourceOperations#lancer`.

| Élément | Précision | Preuve |
|---|---|---|
| Contrôle du rôle | `Access#operator` : compte authentifié, administrateur plateforme, sinon refus `ROLE_INSUFFISANT` | `argos-server/src/main/java/io/argos/api/security/Access.java` |
| Exécuteur des lancements | un fil, deux au plus, file de huit traitements par défaut (`argos.ingestion.lancement.fils`, `.fils-max`, `.file`) | `LancementSynchronisation` |
| Codes 409 | `RegleViolee` traduite en 409 avec son code | `argos-server/src/main/java/io/argos/api/GestionErreurs.java` |

## Critères d'acceptation

- Scénarios `COL-01-S1` à `COL-08-S1` de la spec.
- Scénarios `COL-09-S1` à `COL-09-S5` (synchronisation planifiée) et `COL-10-S1` à `COL-10-S4` (empreinte du contenu normalisé) du changement [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/proposal.md), vérifiés par `argos-server/src/test/java/io/argos/chain/SynchronisationPlanifieeTest.java`, `argos-server/src/test/java/io/argos/ingestion/EmpreinteNormaliseeTest.java` et `chain/CollecteTest`.
- Scénarios `COL-11-S1` à `COL-11-S3` (erreur d'une source isolée), `COL-04-S1` à `COL-04-S4` (enrichissement modifié) et `COL-12-S1` à `COL-12-S3` (lancement par l'exploitant) des changements `isoler-erreurs-aux-frontieres` et `rendre-ingestion-asynchrone`, vérifiés par `chain/FrontieresCollecteTest.java`, `chain/EnrichmentTest.java` et `chain/LancementSynchronisationTest.java`.
- Scénarios `COL-13-S1` à `COL-13-S3` et `COL-14-S1`, `COL-14-S2` du changement [`fiabiliser-amorcage-osv`](/openspec/changes/archive/2026-12-02-fiabiliser-amorcage-osv/proposal.md), vérifiés par `ingestion/osv/OsvAdvisoryFeedTest` et `chain/TraitementTenuTest.java`.
- Scénarios `COL-15-S1` à `COL-17-S4` du changement [`debloquer-file-enrichissement`](/openspec/changes/archive/2026-12-02-debloquer-file-enrichissement/proposal.md) [EXIGENCE].
- Scénarios `COL-18-S1` à `COL-18-S5` (écran « Sources officielles ») du changement [`completer-le-parametrage`](/openspec/changes/archive/2026-12-13-completer-le-parametrage/proposal.md), vérifiés par `argos-ui/tests/vues/sources-officielles.spec.ts`, `argos-ui/tests/exploitation.test.mjs` et `e2e/tests/accessibilite-ecrans.spec.ts` ; lecture vue en recette R-12, source dégradée, relance, rejeu et autre compte en recette R-13, non jouée (`docs/project/validation/recette-poste.md`).
- QS-03 (429/5xx sans perte) et QS-04 (rejeu sans duplication logique) du registre `/docs/architecture/quality/scenarios.md`.
- Baseline v2.3 §4 : « avis OSV collecté, normalisé, dédupliqué et historisé avec provenance ».

## Interprétations introduites par un changement

Interprétations validées par le porteur du projet le 2026-11-16 [DÉCISION].

Comportements absents des sources, ajoutés pour rendre les règles testables (changement `formaliser-chaine-securite-poc`) :

- COL-03-S3 : collectes concurrentes du même avis → un seul signal ;
- COL-06-S3 : une erreur permanente n'est pas retentée automatiquement ;
- COL-07-S2 : une synchronisation réussie fait quitter l'état `DEGRADED`.

## Écarts constatés

- Le code de `argos-server` implémente les règles de cette fiche (tests `argos-server/src/test/java/io/argos/chain/CollecteTest.java`, `chain/EnrichmentTest`, `chain/ResilienceTest`). Une panne d'accès aux données pendant une synchronisation (et pas seulement une erreur de source) termine le traitement en échec permanent et fait changer l'état de la source, comme une erreur imprévue (COL-11). Un traitement `RUNNING` sans marque de vie depuis `argos.ingestion.running-expiry` (30 minutes) est clos et remplacé au lancement suivant (COL-14) ; au démarrage, il est reclassé `RETRYABLE` et repris.
- Le délai imposé par `Retry-After` est borné par le délai maximal des tentatives (`argos.ingestion.backoff-max`, 5 minutes).
- Un avis OSV retiré (champ `withdrawn`) reste historisé comme signal, mais ne déclare plus aucun paquet affecté : il ne produit aucun impact.
- La synchronisation planifiée horaire est installée par le volet A du changement `automatiser-chaine-veille` (COL-09, 2026-11-19). La première synchronisation OSV sans curseur énumère tout l'index `modified_id.csv` des écosystèmes configurés, sans borne de volume ; lancée par le planificateur, elle s'exécute en tâche de fond et ne bloque plus une requête d'exploitation.
- Un avis dont le contenu revient exactement à celui d'une version antérieure (même empreinte normalisée qu'une version déjà historisée, mais différente de la version courante) est mis à jour, comme l'exige J2 : le signal reprend ce contenu, sa version courante redevient cette version antérieure, sans nouvelle version, et l'événement de modification déclenche la recorrélation. L'invariant INV-A1 (deux versions d'un signal n'ont jamais la même empreinte normalisée) reste ainsi respecté [DÉCISION] du porteur du projet, 2026-11-19 (J2), appliquée par la vérification d'intégration (PA-2 révisée).


## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-COL-1 | Fréquence de synchronisation de chaque source ? | levée le 2026-11-19 : toutes les heures, par `quarkus-scheduler` (ARCH-0053), avec le curseur delta existant, fréquence configurable [DÉCISION — porteur du projet, 2026-11-19 ; J1] ; voir COL-09 du changement [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/design.md) | sécurité / exploitation |
| Q-COL-2 | Qu'est-ce qu'un avis « modifié » : contenu différent ou date de modification de l'avis ? | levée le 2026-11-19 : inchangé si l'empreinte du contenu normalisé est identique, sinon mis à jour [DÉCISION — porteur du projet, 2026-11-19 ; J2] ; voir COL-10 du changement `automatiser-chaine-veille` | backend |
| Q-COL-3 | Quels écosystèmes (Maven, npm, PyPI…) le POC doit-il couvrir ? | périmètre COL-01 | Tech Lead |
| Q-4 (changement) | Nombre maximal de tentatives et seuil d'échec ? | répondue le 2026-11-16 : 5 tentatives par synchronisation, avec attente exponentielle ; `DEGRADED` après 3 synchronisations consécutives en échec [DÉCISION] | backend / exploitation |

## Traçabilité

Voir la matrice du changement : [`tasks.md`](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/tasks.md#matrice-de-traçabilité). Les scénarios COL-01-S1 à COL-08-S1 sont vérifiés par `argos-server/src/test/java/io/argos/chain/CollecteTest.java`, `chain/ResilienceTest`, `chain/EnrichmentTest` et `chain/DocumentParsingTest` (contrat sur une réponse OSV réelle enregistrée) ; les sources externes y sont simulées. COL-09 et COL-10 : matrice du changement [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/tasks.md#matrice-de-traçabilité) ; vérifiés le 2026-11-19 par `argos-server/src/test/java/io/argos/chain/SynchronisationPlanifieeTest.java` (COL-09-S1 à S5), `argos-server/src/test/java/io/argos/ingestion/EmpreinteNormaliseeTest.java` et `chain/CollecteTest` (COL-10-S1 à S4), et `chain/MigrationV18Test` (migration V18). COL-04 (modifiée) et COL-12 : matrice du changement [`rendre-ingestion-asynchrone`](/openspec/changes/archive/2026-11-26-rendre-ingestion-asynchrone/tasks.md#matrice-de-traçabilité) ; vérifiées par `chain/EnrichmentTest` (COL-04-S1 à S4 ; borne de la reprise : `#col04SourceToujoursIndisponibleRetenteeJusquALAbandon`, matrice du changement [`borner-la-reprise-de-l-enrichissement`](/openspec/changes/archive/2026-12-27-borner-la-reprise-de-l-enrichissement/tasks.md#matrice-de-traçabilité)) et `chain/LancementSynchronisationTest` (COL-12-S1 à S3). COL-11 : matrice du changement [`isoler-erreurs-aux-frontieres`](/openspec/changes/archive/2026-11-25-isoler-erreurs-aux-frontieres/tasks.md#matrice-de-traçabilité) ; vérifiée par `argos-server/src/test/java/io/argos/chain/FrontieresCollecteTest.java` (COL-11-S1 à S3) et `chain/ResilienceTest` (erreur imprévue relancée après l'échec du traitement). COL-14 : matrice du changement [`fiabiliser-amorcage-osv`](/openspec/changes/archive/2026-12-02-fiabiliser-amorcage-osv/proposal.md) ; vérifiée par `chain/TraitementTenuTest.java` (COL-14-S1, S2), `ingestion/SyncRecoveryTest.java` et `ingestion/osv/OsvAdvisoryFeedTest.java`. COL-15 à COL-17 : matrice du changement [`debloquer-file-enrichissement`](/openspec/changes/archive/2026-12-02-debloquer-file-enrichissement/tasks.md#matrice-de-traçabilité) ; vérifiés par `chain/EnrichmentTest.java`, `chain/EnrichissementCleNvdTest.java` et `vulnintel/LimiteurNvdTest.java`. COL-13 ([EXIGENCE] [`fiabiliser-amorcage-osv`](/openspec/changes/archive/2026-12-02-fiabiliser-amorcage-osv/proposal.md), matrice de [`tasks.md`](/openspec/changes/archive/2026-12-02-fiabiliser-amorcage-osv/tasks.md#matrice-de-traçabilité)) : `ingestion/osv/OsvAdvisoryFeedTest` (`col13S1ArchiveEcriteDansLeRepertoireConfigure`, `unIndexIllisibleApresLArchiveFermeEtSupprimeLArchive`, `col13S3ArchiveLaisseeParUnArretBrutalSupprimee`).
