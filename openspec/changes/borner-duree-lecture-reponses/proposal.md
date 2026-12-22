# Proposition : borner la durée de lecture des réponses externes

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Le délai d'une requête sortante ne couvre que la connexion et l'attente des en-têtes [EXISTANT — `argos-server/src/main/java/io/argos/commun/http/LectureBornee.java`, Javadoc]. Un serveur externe qui répond 200 puis cesse d'émettre garde le fil de la collecte sans limite ; les passages suivants de la même tâche planifiée sont alors ignorés jusqu'au redémarrage, sans alerte [EXISTANT — AUD-PER-47 (Moyenne), qui réunit AUD-SEC-46, `/docs/project/audits/2026-12-22/findings.md`]. Aucune occurrence n'a été observée en production : le risque est établi par lecture du code. C'est le premier constat du sprint 1 de l'[audit du 2026-12-22](/docs/project/audits/2026-12-22/sprints.md).

## What Changes — Changements

- La lecture d'un corps gardé en mémoire dure au plus le délai déjà configuré de la source, compté à partir de la réception des en-têtes [DÉCISION — porteur du projet, 2026-12-22].
- La lecture d'un fichier copié sur disque ou d'un flux lu ligne à ligne s'arrête quand aucun octet n'arrive pendant ce même délai ; un gros téléchargement qui avance n'est pas coupé [DÉCISION — porteur du projet, 2026-12-22].
- Un dépassement est traité comme un délai dépassé de la source : erreur transitoire, motif de délai quand la source en a un.
- Un contrôle d'architecture refuse un nouvel appelant réseau de la lecture sans échéance [PROPOSITION].
- Aucun réglage nouveau, aucun contrat REST, MCP ou IPC modifié, aucune migration. **BREAKING** : aucun.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `exploitation-plateforme` : EXP-30 ajoutée.

## Périmètre

### Inclus

| Appelant | Forme de lecture | Délai repris |
|---|---|---|
| `ingestion.AppelBorne` (TMDB, MusicBrainz, France Travail) | mémoire | `argos.entites.tmdb.delai`, `argos.entites.musicbrainz.delai`, `argos.emploi.francetravail.delai` (10 s) |
| `ingestion.HttpSourceClient.telecharger` | mémoire | `argos.sources.http-timeout` (30 s) |
| `ingestion.HttpSourceClient.lignes`, `telechargerVers` | flux, fichier | `argos.sources.http-timeout` (30 s), en inactivité |
| `ingestion.legi.ArchivesJorf` | mémoire | `argos.reglementaire.jorf.delai` (60 s) |
| `releaseradar.ClientEndoflife` | mémoire | `argos.radar.endoflife.delai` (10 s) |
| `scm.ForgeHttp` | mémoire | `argos.sources.http-timeout` (30 s) |
| `vulnintel.EnrichmentHttp` | mémoire | `argos.sources.http-timeout` (30 s) |

### Exclu

- `ingestion.osv.LectureOsv.lireDansArchive` : cette lecture porte sur une archive déjà copiée sur disque, pas sur le réseau (voir « Écarts constatés »).
- La passerelle IA (HEIMDALL, Ollama), déjà sous échéance.
- La veille web, dont la récupération a sa propre échéance.
- La durée totale d'un téléchargement de fichier : elle reste bornée par la taille maximale seulement.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant | voit l'échec d'une source muette au lieu d'une tâche arrêtée sans signal | [PROPOSITION] |
| Porteur du projet | a choisi les délais existants et les deux formes d'échéance | [DÉCISION — 2026-12-22] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Lecture sous échéance disponible, employée par la seule passerelle IA | [EXISTANT] | `LectureBornee.java` ; `FournisseurHeimdall.java:212` ; `FournisseurOllama.java:100` |
| Appels réseau sans échéance de lecture | [EXISTANT] | `AppelBorne.java:109` ; `HttpSourceClient.java:65`, `:73`, `:81` ; `ArchivesJorf.java:155` ; `ClientEndoflife.java:101` ; `ForgeHttp.java:76` ; `EnrichmentHttp.java:67` |
| Interruption d'une lecture figée par fermeture du flux | [EXISTANT] | `LectureBorneeTest` (`uneLectureFigeeEstInterrompueALEcheanceEtLeFluxFerme`), `FournisseurHeimdallTest` |
| Valeurs des délais | [EXISTANT] | `argos-server/src/main/resources/application.properties:54`, `:245`, `:476`, `:490`, `:528`, `:581` |
| Clients sortants construits et bornés en un seul point | [DÉCISION] | ARCH-0053 (Accepté) ; arc42 §8.3 « Appels sortants » |

## Écarts constatés

- **Audit** : AUD-PER-47 compte `LectureOsv.java:165` parmi les appelants réseau. Le code y lit une entrée d'une archive ZIP locale : une échéance réseau n'y a pas d'objet. Le téléchargement de cette archive passe par `HttpSourceClient.telechargerVers`, inclus.
- **Classement d'erreur** : `AppelBorne` et `HttpSourceClient` ne reconnaissent que `HttpTimeoutException` comme délai dépassé ; une lecture trop longue y serait classée « source injoignable » ou « erreur réseau ».

## Impact

- **Composants** (arc42 §5) : noyau commun (`commun.http`), `source-ingestion`, `release-radar`, `scm-connector`, enrichissement (`vulnintel`).
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : réduit un déni de service par un tiers défaillant ou usurpé.
- **Exploitation et observabilité** : un dépassement suit le chemin d'erreur existant de chaque source ; aucune métrique nouvelle.
- **Documentation durable à mettre à jour** : fiche `exploitation-plateforme`, arc42 §8.3, Javadoc de `LectureBornee` et des classes qui décrivent le délai (`ParametresForges`, `RepositoryFiles`).
- **ADR** : ARCH-0053 (Accepté) appliqué ; aucun nouvel ADR.

## Conception requise

allégée — une forme de lecture ajoutée au noyau commun et sept appels adaptés, sans nouveau composant.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Une archive JORF volumineuse se lit-elle en moins de 60 s sur la connexion du NAS ? | non : mesurée par la tâche 3.3 ; un dépassement réel est rapporté au porteur avant livraison | Porteur du projet |
