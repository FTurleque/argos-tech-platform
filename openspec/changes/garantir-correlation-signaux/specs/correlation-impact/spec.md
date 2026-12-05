# Delta de spécification : correlation-impact

## MODIFIED Requirements

### Requirement: COR-14 Corrélation hors du fil de synchronisation
La synchronisation d'une source d'avis NE DOIT PAS (MUST NOT) attendre la corrélation des signaux qu'elle enregistre ou modifie ; chacun DOIT (MUST) entrer dans une file persistante avec son enregistrement, et être corrélé par une tâche planifiée toutes les 30 s, par lots de `argos.correlation.taille-lot`, même après un échec ou un redémarrage.
Source : AUD-PER-02 ; ADR-0039 ; porteur, 2026-11-29, Q-4 ; AUD-QUA-31 ; porteur, 2026-12-05. Statut : [PROPOSITION] ; mécanisme : [DÉCISION].

#### Scenario: COR-14-S1 Synchronisation sans attente de la corrélation
- **GIVEN** une corrélation qui tarde à se terminer
- **WHEN** la synchronisation de la source OSV enregistre un nouvel avis
- **THEN** la synchronisation se poursuit avec l'avis suivant sans attendre la corrélation de cet avis
- **AND** l'avis est ensuite corrélé et ses impacts sont publiés au plus tard au passage suivant de la corrélation différée (30 secondes), hors arriéré de plus d'un lot

#### Scenario: COR-14-S2 Échec de corrélation repris
- **GIVEN** un signal enregistré dont la corrélation échoue sur une panne d'accès aux données
- **WHEN** la base redevient accessible et que la corrélation différée s'exécute de nouveau
- **THEN** le signal est corrélé et ses impacts sont publiés, sans action de l'exploitant

#### Scenario: COR-14-S3 Redémarrage avant la corrélation
- **GIVEN** des signaux enregistrés mais pas encore corrélés
- **WHEN** le serveur redémarre
- **THEN** ces signaux sont corrélés après le redémarrage
- **AND** une même corrélation exécutée deux fois ne crée aucun impact en double (COR-07)

#### Scenario: COR-14-S4 Mise en file impossible
- **GIVEN** une base qui refuse l'inscription d'un signal dans la file de corrélation
- **WHEN** la synchronisation enregistre ou modifie cet avis
- **THEN** l'enregistrement ou la modification de l'avis échoue avec la mise en file
- **AND** aucun signal n'est enregistré ou modifié sans être inscrit dans la file, et l'avis est repris par la synchronisation suivante

## ADDED Requirements

### Requirement: COR-16 Corrélation abandonnée signalée et reprise
Le système DOIT (MUST) garder en file, marqué « corrélation abandonnée », compté et visible de l'exploitant, un signal qui épuise ses tentatives, sans le corréler de nouveau avant une nouvelle demande. Une nouvelle demande DOIT (MUST) le rendre échu, tentatives à zéro, même pendant un traitement en échec.
Source : AUD-QUA-31 ; COR-14 ; porteur, 2026-12-05. Statut : [PROPOSITION] ; sort de l'abandon : [DÉCISION].

#### Scenario: COR-16-S1 Tentatives épuisées
- **GIVEN** un signal dont la corrélation a échoué sept fois, avec le nombre maximal de tentatives par défaut (8)
- **WHEN** sa corrélation échoue une huitième fois
- **THEN** le signal reste dans la file, marqué « corrélation abandonnée » avec le motif de son dernier échec
- **AND** l'abandon est journalisé au niveau erreur, le compteur des abandons augmente de un et le nombre de signaux abandonnés de la file, publié aux métriques de l'exploitant, en tient compte

#### Scenario: COR-16-S2 Signal abandonné hors des passages
- **GIVEN** un signal marqué « corrélation abandonnée »
- **WHEN** la corrélation différée s'exécute plusieurs fois sans nouvelle demande pour ce signal
- **THEN** le signal n'est pas corrélé et ne compte aucune nouvelle tentative
- **AND** il reste marqué « corrélation abandonnée »

#### Scenario: COR-16-S3 Signal abandonné modifié
- **GIVEN** un signal marqué « corrélation abandonnée » après huit tentatives
- **WHEN** la source modifie l'avis et que la corrélation différée s'exécute
- **THEN** le signal est corrélé et ses impacts sont publiés
- **AND** s'il échoue de nouveau, il compte une tentative sur un compteur remis à zéro, et n'est pas marqué abandonné

#### Scenario: COR-16-S4 Nouvelle demande d'un signal en attente
- **GIVEN** un signal reporté après sept tentatives
- **WHEN** la source modifie l'avis
- **THEN** le signal est échu au passage suivant avec un compteur de tentatives remis à zéro
- **AND** un échec suivant le reporte au délai de la première tentative, sans l'abandonner

#### Scenario: COR-16-S5 Demande pendant un traitement en échec
- **GIVEN** un signal lu par un passage de la corrélation différée
- **WHEN** la source modifie l'avis pendant ce passage et que la corrélation de la version lue échoue
- **THEN** le signal n'est ni reporté ni abandonné
- **AND** il est échu au passage suivant, tentatives remises à zéro
