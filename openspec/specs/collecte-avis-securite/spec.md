# collecte-avis-securite Specification

## Purpose
Collecter les avis de vulnérabilité publiés par les sources externes, les normaliser en signaux de sécurité traçables et rester fiable face aux rejeux et aux pannes de source. Fiche : [/docs/specifications/collecte-avis-securite.md](/docs/specifications/collecte-avis-securite.md).

## Requirements

### Requirement: COL-01 Collecte des avis depuis la source principale
Le système DOIT (MUST) collecter les avis de vulnérabilité publiés par OSV, source principale, et enregistrer chaque avis collecté sous la forme d'un signal de sécurité normalisé, indépendant du format OSV.
Source : BE-0058 ; baseline v2.3 §4. Statut : [EXIGENCE].

#### Scenario: COL-01-S1 Nouvel avis collecté
- **GIVEN** un avis OSV publié et inconnu d'ARGOS
- **WHEN** la synchronisation de la source OSV s'exécute
- **THEN** un signal de sécurité normalisé est enregistré pour cet avis
- **AND** le signal référence les paquets et plages de versions affectées déclarés par l'avis

#### Scenario: COL-01-S2 Aucun nouvel avis
- **GIVEN** aucun avis publié ni modifié depuis la dernière synchronisation réussie
- **WHEN** la synchronisation de la source OSV s'exécute
- **THEN** la synchronisation se termine sans erreur
- **AND** aucun signal n'est créé ni modifié

### Requirement: COL-02 Provenance de chaque signal
Le système DOIT (MUST) conserver pour chaque signal de sécurité la source, l'identifiant externe de l'avis, la date de collecte et le contenu brut reçu ou une référence d'audit vers ce contenu.
Source : arc42 §4.2 (P3) ; arc42 §10.2 Q-01. Statut : [EXIGENCE].

#### Scenario: COL-02-S1 Consultation de la provenance
- **GIVEN** un signal de sécurité issu d'un avis OSV
- **WHEN** un utilisateur autorisé consulte ce signal
- **THEN** la source, l'identifiant externe, la date de collecte et l'accès au contenu brut ou à sa référence d'audit sont affichés

#### Scenario: COL-02-S2 Signal sans provenance impossible
- **GIVEN** un avis reçu dont l'identifiant externe est absent
- **WHEN** le système tente de le normaliser
- **THEN** aucun signal n'est créé
- **AND** l'avis est mis à l'écart selon COL-08

### Requirement: COL-03 Idempotence sur source et identifiant externe
Le système DOIT (MUST) garantir qu'un même avis, identifié par sa source et son identifiant externe, ne produit qu'un seul signal logique, quel que soit le nombre de collectes ; une modification publiée par la source DOIT (MUST) être historisée sur ce même signal.
Source : arc42 §6.1 (invariants) ; baseline v2.3 §4 ; arc42 §10.2 Q-03. Statut : [EXIGENCE].

#### Scenario: COL-03-S1 Rejeu d'un avis inchangé
- **GIVEN** un avis déjà enregistré comme signal
- **WHEN** le même avis, au contenu identique, est collecté de nouveau
- **THEN** aucun nouveau signal ni nouvelle version n'est créé

#### Scenario: COL-03-S2 Avis modifié par la source
- **GIVEN** un avis déjà enregistré comme signal
- **WHEN** la source publie une modification de cet avis et la synchronisation s'exécute
- **THEN** le signal existant reflète le contenu modifié
- **AND** la version précédente reste consultable dans l'historique du signal
- **AND** aucun second signal n'est créé

#### Scenario: COL-03-S3 Collectes concurrentes du même avis
- **GIVEN** deux traitements de collecte qui reçoivent simultanément le même avis inconnu
- **WHEN** les deux traitements enregistrent l'avis
- **THEN** un seul signal existe pour cet avis à la fin des deux traitements

### Requirement: COL-04 Enrichissement par les sources secondaires
Le système DOIT (MUST) enrichir un signal avec les données NVD, CISA KEV, FIRST EPSS et CERT-FR lorsque ses identifiants le permettent, sans créer de second signal pour une même vulnérabilité ; l'indisponibilité d'une source secondaire NE DOIT PAS (MUST NOT) empêcher ni retarder l'enregistrement du signal, et l'enrichissement manquant DOIT (MUST) être retenté automatiquement, jusqu'à l'abandon de COL-15.
Source : BE-0058 ; AUD-PER-02 ; ARCH-0053 (Accepté). Statut : [EXIGENCE].

#### Scenario: COL-04-S1 Enrichissement par un identifiant CVE
- **GIVEN** un signal issu d'OSV qui référence un identifiant CVE
- **WHEN** la vulnérabilité figure dans le catalogue CISA KEV et que l'enrichissement du signal s'exécute
- **THEN** le signal indique l'exploitation avérée et la source KEV de cette information

#### Scenario: COL-04-S2 Même vulnérabilité publiée par deux sources
- **GIVEN** un signal issu d'OSV qui référence un identifiant CVE
- **WHEN** NVD publie la fiche de cette même CVE
- **THEN** les données NVD sont rattachées au signal existant
- **AND** aucun second signal n'est créé

#### Scenario: COL-04-S3 Source secondaire indisponible
- **GIVEN** un nouvel avis OSV et la source EPSS indisponible
- **WHEN** la synchronisation de la source OSV s'exécute
- **THEN** le signal est enregistré et consultable sans l'enrichissement EPSS
- **AND** quand la source EPSS répond de nouveau, un passage suivant de l'enrichissement rattache les données EPSS au signal sans action de l'exploitant

#### Scenario: COL-04-S4 Enregistrement sans attente des sources secondaires
- **GIVEN** une source secondaire qui tarde à répondre
- **WHEN** la synchronisation de la source OSV enregistre un nouvel avis
- **THEN** la synchronisation se poursuit avec l'avis suivant sans attendre la réponse de la source secondaire

### Requirement: COL-05 Curseur de synchronisation durable
Le système DOIT (MUST) n'avancer le curseur de synchronisation d'une source qu'après l'enregistrement durable des avis reçus jusqu'à ce curseur.
Source : arc42 §6.3 (règles appliquées) ; arc42 §10.2 Q-03 ; QS-03, QS-07. Statut : [EXIGENCE].

#### Scenario: COL-05-S1 Échec après réception partielle
- **GIVEN** une synchronisation qui a reçu une partie des avis disponibles
- **WHEN** la source échoue avant la fin de la synchronisation
- **THEN** le curseur conserve la dernière position dont les avis sont enregistrés
- **AND** la reprise suivante collecte les avis restants sans perte ni duplication logique

#### Scenario: COL-05-S2 Arrêt brutal du backend
- **GIVEN** une synchronisation en cours
- **WHEN** le backend s'arrête brutalement puis redémarre
- **THEN** la synchronisation reprend depuis le dernier curseur persisté
- **AND** aucun avis enregistré avant l'arrêt n'est perdu ni dupliqué

### Requirement: COL-06 Nouvelles tentatives bornées
Le système DOIT (MUST) distinguer les erreurs transitoires des erreurs permanentes d'une source, retenter les erreurs transitoires avec un délai croissant et un nombre maximal de tentatives configuré, 5 par synchronisation par défaut, et respecter le délai `Retry-After` indiqué par la source.
Source : arc42 §6.3 ; arc42 §8.5 ; QS-03 ; décision du 2026-11-16 (question Q-4). Statut : [EXIGENCE].

#### Scenario: COL-06-S1 Limitation de débit avec Retry-After
- **GIVEN** une source qui répond 429 avec un en-tête `Retry-After`
- **WHEN** le système planifie la tentative suivante
- **THEN** aucune nouvelle requête n'est envoyée à cette source avant l'expiration du délai indiqué
- **AND** la tentative et l'erreur sont enregistrées

#### Scenario: COL-06-S2 Nombre maximal de tentatives atteint
- **GIVEN** une source qui renvoie des erreurs transitoires (timeout ou 5xx) à chaque tentative
- **WHEN** le nombre maximal de tentatives configuré est atteint
- **THEN** le système cesse de retenter cette synchronisation
- **AND** le curseur de la source est inchangé

#### Scenario: COL-06-S3 Erreur permanente
- **GIVEN** une source qui refuse la requête pour une cause permanente (authentification refusée ou requête invalide)
- **WHEN** la synchronisation échoue
- **THEN** l'erreur est enregistrée comme permanente
- **AND** aucune nouvelle tentative automatique n'est planifiée pour cette erreur

### Requirement: COL-07 Source dégradée visible
Le système DOIT (MUST) placer une source en état `DEGRADED` lorsque son seuil d'échec configuré est atteint, 3 synchronisations consécutives en échec par défaut, créer un événement d'exploitation et exposer cet état à l'exploitant.
Source : arc42 §6.3 ; arc42 §8.6 ; décision du 2026-11-16 (question Q-4). Statut : [EXIGENCE].

#### Scenario: COL-07-S1 Seuil d'échec atteint
- **GIVEN** une source dont les synchronisations échouent
- **WHEN** le seuil d'échec configuré est atteint
- **THEN** la source est affichée en état `DEGRADED` dans les indicateurs d'exploitation
- **AND** un événement d'exploitation daté est enregistré

#### Scenario: COL-07-S2 Retour à la normale
- **GIVEN** une source en état `DEGRADED`
- **WHEN** une synchronisation de cette source réussit
- **THEN** la source quitte l'état `DEGRADED`
- **AND** les avis reçus sont enregistrés selon COL-01 et COL-03

### Requirement: COL-08 Mise à l'écart des avis non conformes
Le système DOIT (MUST) mettre à l'écart, avec le motif du rejet, tout avis qui ne peut pas être normalisé, et poursuivre le traitement des autres avis de la même synchronisation.
Source : arc42 §8.3 (validation des entrées externes) ; arc42 §8.5 (table d'échec) ; arc42 §11.2 (pas de suppression silencieuse d'erreur). Statut : [EXIGENCE].

#### Scenario: COL-08-S1 Avis malformé au milieu d'un lot
- **GIVEN** une synchronisation qui reçoit trois avis dont le deuxième est malformé
- **WHEN** le système normalise le lot
- **THEN** les premier et troisième avis sont enregistrés comme signaux
- **AND** le deuxième avis est enregistré dans la zone d'échec avec son motif et sa provenance
- **AND** aucun signal n'est créé pour le deuxième avis

### Requirement: COL-09 Synchronisation planifiée des sources d'avis
Le système DOIT (MUST) synchroniser chaque source d'avis et rafraîchir chaque source d'enrichissement à une cadence configurable, une heure par défaut, depuis le curseur persisté ; il NE DOIT PAS (MUST NOT) démarrer une synchronisation planifiée pour une source déjà en cours de synchronisation. Le lancement par l'exploitant reste possible.
Source : décision J1 du porteur du projet (2026-11-19, Q-COL-1) ; ARCH-0053 (Accepté) ; COL-05. Statut : [EXIGENCE].

#### Scenario: COL-09-S1 Cadence atteinte
- **GIVEN** la source OSV configurée, en état `NOMINAL`, avec un curseur persisté, et la cadence par défaut d'une heure
- **WHEN** une heure s'est écoulée depuis la dernière synchronisation planifiée
- **THEN** une synchronisation de la source OSV démarre sans action de l'exploitant et ne demande que les avis postérieurs au curseur
- **AND** les avis reçus sont enregistrés selon COL-01 et COL-03, puis le curseur avance selon COL-05

#### Scenario: COL-09-S2 Synchronisation déjà en cours
- **GIVEN** une synchronisation de la source OSV lancée à la demande de l'exploitant et toujours en cours
- **WHEN** l'échéance de la synchronisation planifiée arrive
- **THEN** aucune seconde synchronisation de cette source ne démarre
- **AND** la synchronisation en cours se poursuit et un seul traitement en cours existe pour cette source

#### Scenario: COL-09-S3 Cadence configurée
- **GIVEN** la cadence de synchronisation réglée à 30 minutes dans la configuration
- **WHEN** le serveur démarre puis que 30 minutes s'écoulent
- **THEN** la synchronisation planifiée de chaque source s'exécute toutes les 30 minutes, sans recompilation

#### Scenario: COL-09-S4 Source dégradée
- **GIVEN** la source OSV en état `DEGRADED`
- **WHEN** l'échéance de la synchronisation planifiée arrive
- **THEN** une synchronisation de la source est tentée selon COL-06
- **AND** en cas de succès la source quitte l'état `DEGRADED` (COL-07-S2)

#### Scenario: COL-09-S5 Source d'enrichissement rafraîchie
- **GIVEN** l'index des avis CERT-FR chargé depuis plus d'une cadence
- **WHEN** la synchronisation planifiée s'exécute
- **THEN** l'index CERT-FR est relu avant l'enrichissement des signaux de cette synchronisation
- **AND** l'indisponibilité du CERT-FR n'empêche pas l'enregistrement des signaux (COL-04-S3)

### Requirement: COL-10 Avis inchangé jugé sur l'empreinte du contenu normalisé
Le système DOIT (MUST) juger un avis déjà connu inchangé lorsque l'empreinte de son contenu normalisé est identique à celle de la version courante du signal, et le mettre à jour en historisant une nouvelle version dans le cas contraire ; une différence de présentation du contenu brut NE DOIT PAS (MUST NOT) créer de version.
Source : décision J2 du porteur du projet (2026-11-19, Q-COL-2) ; COL-03. Statut : [EXIGENCE].

#### Scenario: COL-10-S1 Contenu brut réorganisé, contenu normalisé identique
- **GIVEN** un signal enregistré pour un avis OSV
- **WHEN** la source renvoie le même avis avec les champs JSON dans un autre ordre et des espaces différents
- **THEN** l'avis est jugé inchangé
- **AND** aucune nouvelle version n'est créée et aucune corrélation n'est déclenchée

#### Scenario: COL-10-S2 Seule la date de modification change
- **GIVEN** un signal enregistré pour un avis OSV
- **WHEN** la source republie l'avis avec une date de modification plus récente et un contenu normalisé identique
- **THEN** l'avis est jugé inchangé
- **AND** aucune nouvelle version n'est créée

#### Scenario: COL-10-S3 Plage affectée modifiée
- **GIVEN** un signal enregistré dont l'avis affecte un paquet pour les versions inférieures à 1.3.0
- **WHEN** la source republie l'avis avec une plage étendue aux versions inférieures à 1.4.0
- **THEN** une nouvelle version du signal est historisée avec le contenu brut reçu et la nouvelle empreinte
- **AND** la corrélation du signal est déclenchée

#### Scenario: COL-10-S4 Premier passage après le changement d'empreinte
- **GIVEN** des signaux enregistrés avant l'introduction de l'empreinte du contenu normalisé
- **WHEN** la première synchronisation suivante reçoit ces avis sans modification de contenu
- **THEN** l'empreinte normalisée de chaque signal est enregistrée
- **AND** aucune nouvelle version n'est créée pour ces avis

### Requirement: COL-11 Erreur d'une source isolée
Le système DOIT (MUST) terminer en échec visible la synchronisation d'une source qu'interrompt une erreur imprévue, y compris due à un avis mal formé, et poursuivre la synchronisation des autres sources du même passage ; il NE DOIT PAS (MUST NOT) laisser cette synchronisation en cours.
Source : AUD-QUA-20 ; COL-07 ; COL-08 ; arc42 §8.5. Statut : [EXIGENCE].

#### Scenario: COL-11-S1 Avis au PURL mal encodé
- **GIVEN** deux sources d'avis synchronisées dans le même passage planifié, la première recevant un avis dont un paquet porte le PURL `pkg:npm/%zz@1.0.0`
- **WHEN** le passage planifié s'exécute
- **THEN** la seconde source est synchronisée et ses avis enregistrés selon COL-01 et COL-03
- **AND** la synchronisation de la première source n'est plus en cours à la fin du passage, et l'avis au PURL mal encodé est enregistré comme signal ou mis à l'écart avec son motif (COL-08), jamais ignoré sans trace

#### Scenario: COL-11-S2 Erreur imprévue pendant la synchronisation d'une source
- **GIVEN** deux sources d'avis, le traitement d'un avis de la première (lecture, normalisation ou enregistrement) échouant sur une erreur imprévue autre qu'une panne d'accès aux données
- **WHEN** le passage planifié s'exécute
- **THEN** la synchronisation de la première source se termine en échec permanent, avec son motif, et compte pour le seuil de COL-07
- **AND** le curseur de la première source est inchangé (COL-05), la seconde source est synchronisée, puis le passage relance l'erreur imprévue

#### Scenario: COL-11-S3 Seuil atteint par des erreurs imprévues
- **GIVEN** une source dont les synchronisations échouent sur la même erreur imprévue
- **WHEN** le seuil d'échec configuré est atteint
- **THEN** la source passe en état `DEGRADED` et un événement d'exploitation daté est enregistré (COL-07-S1)

### Requirement: COL-12 Lancement d'une synchronisation par l'exploitant
Le système DOIT (MUST) accepter le lancement d'une synchronisation par l'exploitant sans attendre sa fin, en renvoyant l'identifiant du traitement démarré, et NE DOIT PAS (MUST NOT) démarrer un second traitement pour une source dont un traitement est en cours, y compris pendant l'attente d'une nouvelle tentative.
Source : AUD-PER-01 ; AUD-PER-27 ; COL-06 ; COL-09 ; décision du porteur du projet (2026-11-26 : 409 pour un traitement en cours). Statut : [EXIGENCE].

#### Scenario: COL-12-S1 Lancement accepté
- **GIVEN** la source OSV sans traitement en cours
- **WHEN** l'exploitant lance sa synchronisation
- **THEN** la demande est acceptée par une réponse 202 qui porte l'identifiant du traitement, avant la fin de la synchronisation
- **AND** la synchronisation se poursuit en tâche de fond et son issue est visible dans l'état de la source (COL-07)

#### Scenario: COL-12-S2 Traitement déjà en cours
- **GIVEN** une synchronisation de la source OSV en cours
- **WHEN** l'exploitant lance une synchronisation de cette source
- **THEN** la demande est refusée par une réponse 409 qui indique qu'une synchronisation est en cours
- **AND** aucun second traitement n'est créé

#### Scenario: COL-12-S3 Attente d'une nouvelle tentative
- **GIVEN** une synchronisation de la source OSV en attente d'une nouvelle tentative après une erreur transitoire (COL-06)
- **WHEN** l'exploitant ou la synchronisation planifiée lance une synchronisation de cette source
- **THEN** aucun second traitement ne démarre et un seul traitement en cours existe pour cette source
- **AND** la nouvelle tentative reprend ensuite depuis le curseur persisté (COL-05)

### Requirement: COL-15 Signal en erreur reporté puis abandonné
Le système DOIT (MUST) compter une tentative et reporter, avec les réglages de report existants de l'enrichissement, un signal dont l'enrichissement échoue sur une erreur, l'abandonner au nombre maximal de tentatives et enrichir les autres signaux du passage. Un signal abandonné DOIT (MUST) rester abandonné jusqu'à la prochaine modification de l'avis.
Source : AUD-QUA-24 ; COL-04 ; arc42 §8.5 ; porteur, 2026-11-29, Q-1, Q-2. Statut : [EXIGENCE] ; réglages, abandon persistant : [DÉCISION].

#### Scenario: COL-15-S1 Erreur imprévue sur un signal
- **GIVEN** six signaux à CVE en attente d'enrichissement, dont le plus récemment demandé échoue sur une erreur imprévue
- **WHEN** un passage de l'enrichissement s'exécute
- **THEN** les autres signaux traités par ce passage sont enrichis
- **AND** le signal fautif, à sa première tentative, a une tentative comptée et une prochaine échéance 5 minutes après le passage (`argos.enrichissement.delai-initial=PT5M`)
- **AND** l'exécution du passage se termine en échec visible

#### Scenario: COL-15-S2 Panne d'accès aux données sur un signal
- **GIVEN** un signal dont l'enregistrement de l'enrichissement échoue sur une panne d'accès aux données, la file restant accessible
- **WHEN** un passage de l'enrichissement s'exécute
- **THEN** le signal a une tentative de plus et une prochaine échéance postérieure au passage, selon les réglages de report de l'enrichissement (`argos.enrichissement.delai-initial=PT5M` doublé à chaque tentative, au plus `argos.enrichissement.delai-max=PT6H`)
- **AND** les autres signaux du passage sont traités

#### Scenario: COL-15-S3 Erreur persistante jusqu'à l'abandon
- **GIVEN** un signal dont l'enrichissement échoue à chaque tentative, avec le réglage existant `argos.enrichissement.tentatives-max=8`
- **WHEN** la huitième tentative échoue
- **THEN** le signal est abandonné et marqué abandonné, l'abandon est journalisé avec son motif
- **AND** ni les passages suivants ni le rattrapage ne le reprennent, même s'il n'a aucun enrichissement

#### Scenario: COL-15-S4 Signal abandonné puis modifié
- **GIVEN** un signal abandonné
- **WHEN** la source principale publie une modification de cet avis
- **THEN** le signal est de nouveau soumis à l'enrichissement, avec un compteur de tentatives remis à zéro, et n'est plus marqué abandonné

### Requirement: COL-16 Débit vers NVD borné par requête
Le système NE DOIT PAS (MUST NOT) adresser à NVD plus de 5 requêtes par fenêtre glissante de 30 secondes sans clé d'API, ni plus de 50 avec une clé facultative ; une requête au-delà DOIT (MUST) être différée sans tentative comptée ni NVD déclarée indisponible. La clé NE DOIT PAS (MUST NOT) apparaître dans les journaux.
Source : limite publique de NVD ; AUD-PER-31, AUD-PER-02 ; porteur, 2026-11-29, Q-5. Statut : [EXIGENCE] ; clé facultative : [DÉCISION].

#### Scenario: COL-16-S1 Signaux à plusieurs CVE
- **GIVEN** des signaux en attente portant ensemble douze identifiants CVE, sans clé d'API NVD
- **WHEN** les passages de l'enrichissement s'exécutent
- **THEN** aucune fenêtre de 30 secondes ne contient plus de 5 requêtes vers NVD
- **AND** les CVE non interrogées sont interrogées lors de passages suivants, sans tentative comptée pour leur signal

#### Scenario: COL-16-S2 Refus de NVD malgré la limite
- **GIVEN** NVD qui refuse une requête pour dépassement de débit
- **WHEN** l'enrichissement du signal concerné s'exécute
- **THEN** NVD est traitée comme indisponible pour ce signal, qui est reporté selon COL-04-S3

#### Scenario: COL-16-S3 Clé d'API NVD configurée
- **GIVEN** une clé d'API NVD renseignée dans la configuration de déploiement, et des signaux en attente portant ensemble soixante identifiants CVE
- **WHEN** les passages de l'enrichissement s'exécutent
- **THEN** chaque requête vers NVD porte la clé, et aucune fenêtre de 30 secondes ne contient plus de 50 requêtes vers NVD
- **AND** aucun journal ne contient la valeur de la clé

### Requirement: COL-17 File réservée aux signaux à CVE, récents d'abord
Le système DOIT (MUST) ne soumettre à l'enrichissement que les signaux porteurs d'un identifiant CVE, et servir les signaux échus par date de dernière demande (enregistrement ou modification du signal) décroissante, sans part réservée à l'arriéré.
Source : AUD-PER-31 ; critère de sortie du sprint 3 ; porteur, 2026-11-29, Q-3. Statut : [EXIGENCE] ; critère d'ordre : [DÉCISION].

#### Scenario: COL-17-S1 Signal sans CVE
- **GIVEN** un avis OSV sans identifiant CVE
- **WHEN** la synchronisation enregistre le signal
- **THEN** le signal n'est pas soumis à l'enrichissement
- **AND** il ne retarde l'enrichissement d'aucun signal à CVE

#### Scenario: COL-17-S2 Avis récent devant l'arriéré
- **GIVEN** un arriéré de signaux à CVE en attente depuis un amorçage
- **WHEN** un nouvel avis à CVE est enregistré puis qu'un passage de l'enrichissement s'exécute
- **THEN** le nouvel avis est enrichi lors de ce passage, avant les signaux de l'arriéré

#### Scenario: COL-17-S4 Signal de l'arriéré modifié
- **GIVEN** un arriéré de signaux à CVE en attente, dont l'un est modifié par la source principale après les autres
- **WHEN** un passage de l'enrichissement s'exécute
- **THEN** le signal modifié est servi avant les autres signaux de l'arriéré, sa dernière demande étant la plus récente
- **AND** la date de publication de l'avis n'intervient pas dans l'ordre

#### Scenario: COL-17-S3 CVE ajoutée par une modification
- **GIVEN** un signal enregistré sans identifiant CVE
- **WHEN** une modification de l'avis lui ajoute un identifiant CVE
- **THEN** le signal est soumis à l'enrichissement

### Requirement: COL-13 Fichiers d'amorçage sur disque et supprimés
Le système DOIT (MUST) écrire les archives téléchargées par une synchronisation dans l'emplacement disque configuré, les y garder jusqu'à la fin de la lecture et les supprimer alors, qu'elle réussisse ou échoue ; il DOIT (MUST) supprimer avant tout nouveau téléchargement une archive laissée par une synchronisation interrompue.
Source : AUD-PER-30 (/docs/project/audits/2026-11-28/findings.md) ; EXP-18 ; porteur du projet, 2026-11-29, Q-3. Statut : [EXIGENCE].

#### Scenario: COL-13-S1 Amorçage réussi
- **GIVEN** la source OSV sans curseur et trois écosystèmes au-delà du seuil de lecture par archive
- **WHEN** la synchronisation s'exécute jusqu'au bout
- **THEN** les trois archives ont été écrites dans l'emplacement disque configuré, et aucune dans le répertoire temporaire du conteneur
- **AND** elles y restent ensemble jusqu'à la fin de la lecture, avis ordonnés sur les trois écosystèmes
- **AND** l'emplacement ne contient plus aucune archive à la fin du traitement

#### Scenario: COL-13-S2 Échec pendant la lecture
- **GIVEN** une synchronisation OSV qui a téléchargé une archive
- **WHEN** la lecture d'un index suivant échoue
- **THEN** le traitement se termine en échec visible
- **AND** l'archive téléchargée est supprimée

#### Scenario: COL-13-S3 Archive laissée par un arrêt brutal
- **GIVEN** une archive d'une synchronisation précédente restée dans l'emplacement après l'arrêt du serveur
- **WHEN** une nouvelle synchronisation de la source démarre
- **THEN** l'archive restante est supprimée avant tout téléchargement

### Requirement: COL-14 Traitement tenu pendant les lectures longues et écritures du seul propriétaire
Le système DOIT (MUST) rafraîchir à intervalle configuré, plus court que l'expiration, un traitement de synchronisation pendant la lecture des index et le téléchargement des archives, et NE DOIT PAS (MUST NOT) avancer le curseur ni marquer réussi ou en échec un traitement qui n'est plus en cours ; le fil qui l'a perdu s'arrête sans le modifier.
Source : AUD-PER-32 (/docs/project/audits/2026-11-28/findings.md) ; COL-05 ; COL-09 ; COL-12 ; porteur du projet, 2026-11-29, Q-4. Statut : [EXIGENCE].

#### Scenario: COL-14-S1 Téléchargement plus long que l'expiration
- **GIVEN** une expiration d'un traitement en cours de 30 minutes, un rafraîchissement toutes les 5 minutes et une synchronisation OSV dont le téléchargement d'archive dure plus de 30 minutes en recevant des octets
- **WHEN** la synchronisation planifiée de la source se déclenche pendant ce téléchargement, ou l'exploitant la lance
- **THEN** aucun second traitement ne démarre : le lancement planifié est ignoré et le lancement de l'exploitant reçoit 409
- **AND** le traitement en cours garde l'état `RUNNING`, sa dernière marque de vie datant de moins de 5 minutes

#### Scenario: COL-14-S2 Traitement repris par un autre lancement
- **GIVEN** un traitement dont le fil a cessé de le rafraîchir et qu'un nouveau lancement a repris après expiration
- **WHEN** le premier fil tente d'avancer le curseur, de marquer le traitement réussi ou de le marquer en échec
- **THEN** l'écriture n'aboutit pas et le premier fil s'arrête en journalisant la perte du traitement
- **AND** l'état du traitement et le curseur restent ceux qu'écrit le nouveau lancement

### Requirement: COL-18 Écran des sources officielles
L'IHM DOIT (MUST) offrir à l'administrateur plateforme l'état de chaque source d'avis, ses avis écartés, ses événements et la relance de sa synchronisation, ainsi que l'état de la collecte du Journal officiel et le rejeu d'un jour. Elle NE DOIT PAS (MUST NOT) montrer une donnée de cet écran à une autre personne.
Source : porteur, 2026-12-12 ; COL-07 ; COL-08 ; COL-12 ; REG-01. Statut : [EXIGENCE].

#### Scenario: COL-18-S1 Source dégradée
- **GIVEN** une source en état `DEGRADED`
- **WHEN** l'administrateur plateforme ouvre « Sources officielles »
- **THEN** la source est dite dégradée par un texte, avec sa dernière réussite et sa dernière erreur

#### Scenario: COL-18-S2 Relance
- **WHEN** il relance une synchronisation
- **THEN** la page annonce que le traitement est démarré, sans attendre sa fin

#### Scenario: COL-18-S3 Synchronisation déjà en cours
- **WHEN** la relance reçoit `SYNCHRONISATION_EN_COURS`
- **THEN** la page le dit et aucune seconde synchronisation n'est démarrée

#### Scenario: COL-18-S4 Jour du Journal officiel rejoué
- **GIVEN** un jour abandonné
- **WHEN** l'administrateur plateforme le rejoue
- **THEN** la page affiche le résultat de la collecte et l'état à jour de la source

#### Scenario: COL-18-S5 Autre compte
- **GIVEN** un compte qui n'est pas administrateur plateforme
- **WHEN** il ouvre l'adresse de l'écran
- **THEN** il voit le refus du serveur et aucune donnée
