# Delta de spécification : collecte-avis-securite

## ADDED Requirements

### Requirement: COL-13 Fichiers d'amorçage sur disque et supprimés
Le système DOIT (MUST) écrire les archives téléchargées par une synchronisation dans l'emplacement disque configuré, les y garder jusqu'à la fin de la lecture et les supprimer alors, qu'elle réussisse ou échoue ; il DOIT (MUST) supprimer avant tout nouveau téléchargement une archive laissée par une synchronisation interrompue.
Source : AUD-PER-30 (/docs/audit/2026-11-28/findings.md) ; EXP-18 ; porteur du projet, 2026-11-29, Q-3. Statut : [PROPOSITION].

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
Source : AUD-PER-32 (/docs/audit/2026-11-28/findings.md) ; COL-05 ; COL-09 ; COL-12 ; porteur du projet, 2026-11-29, Q-4. Statut : [PROPOSITION].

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
