# Delta de spécification : inventaire-sbom

## ADDED Requirements

### Requirement: INV-16 Débit des imports manuels limité par compte
Le système DOIT (MUST) limiter, par compte et sur une fenêtre glissante d'une minute, les imports manuels de SBOM et de manifestes par le débit configuré qui limite aussi la relance d'import des forges, un même compteur couvrant les deux ; au-delà, il NE DOIT PAS (MUST NOT) analyser ni importer le document.
Source : AUD-SEC-35 (/docs/audit/2026-11-28/findings.md) ; sprints.md « Sprint 1 » ; porteur du projet, 2026-11-29, Q-1. Statut : [PROPOSITION].

#### Scenario: INV-16-S1 Débit dépassé
- **GIVEN** un débit réglé à 6 par minute et un contributeur qui a fait 6 imports manuels dans la minute
- **WHEN** il envoie une septième SBOM, ou de nouveaux manifestes, pour un projet de son espace
- **THEN** la réponse est 429 `LIMITE_DEBIT` avec l'en-tête `Retry-After`
- **AND** l'inventaire est inchangé, aucune ligne d'échec d'import n'est écrite et aucune recorrélation n'est lancée

#### Scenario: INV-16-S2 Débit par compte
- **GIVEN** un premier contributeur qui a atteint le débit configuré
- **WHEN** un second contributeur du même espace importe une SBOM
- **THEN** l'import du second contributeur est traité normalement

#### Scenario: INV-16-S3 Débit retrouvé
- **GIVEN** un contributeur refusé pour débit dépassé
- **WHEN** il importe de nouveau après la fin de la fenêtre d'une minute
- **THEN** l'import est traité normalement

#### Scenario: INV-16-S4 Compteur partagé avec la relance
- **GIVEN** un débit réglé à 6 par minute et un contributeur qui a fait dans la minute 4 imports manuels et 2 relances d'import des forges
- **WHEN** il importe une nouvelle SBOM, ou relance de nouveau l'import depuis les forges
- **THEN** la réponse est 429 `LIMITE_DEBIT` et rien n'est importé

### Requirement: INV-17 Plafond de composants et de profondeur des documents importés
Le système DOIT (MUST) refuser, pour tout import manuel ou depuis une forge, un document dont le nombre de composants ou la profondeur d'imbrication dépasse le plafond configuré ; l'import est `REJECTED` avec son motif et l'inventaire en place est conservé.
Source : AUD-SEC-35 (/docs/audit/2026-11-28/findings.md) ; INV-05 ; INV-11 ; porteur du projet, 2026-11-29, Q-2 et Q-3. Statut : [PROPOSITION].

#### Scenario: INV-17-S1 SBOM au-delà du plafond de composants
- **GIVEN** un projet doté d'un inventaire et un plafond de 10 000 composants
- **WHEN** un contributeur importe une SBOM qui déclare 10 001 composants
- **THEN** la réponse est 200 avec le statut `REJECTED` et un motif qui cite le plafond
- **AND** l'inventaire en place est conservé, aucun composant n'est écrit et aucune recorrélation n'est lancée

#### Scenario: INV-17-S2 Manifestes au-delà du plafond
- **GIVEN** un projet sans SBOM et un plafond de 10 000 composants
- **WHEN** un contributeur importe des manifestes dont l'ensemble déclare plus de 10 000 dépendances
- **THEN** le statut est `REJECTED` avec son motif et l'inventaire en place est conservé

#### Scenario: INV-17-S3 Imbrication excessive
- **GIVEN** une profondeur d'imbrication maximale de 64
- **WHEN** un contributeur importe un document JSON imbriqué sur 65 niveaux
- **THEN** le statut est `REJECTED` avec son motif, sans que le document entier soit analysé

#### Scenario: INV-17-S4 Import planifié d'un dépôt au-delà du plafond
- **GIVEN** un projet à deux dépôts, dont l'un publie une SBOM de plus de 10 000 composants
- **WHEN** le passage quotidien importe ce projet
- **THEN** l'issue de ce dépôt est `REJECTED` avec son motif et son inventaire est conservé
- **AND** l'autre dépôt est importé et les projets suivants du passage sont traités

#### Scenario: INV-17-S5 Document au plafond
- **GIVEN** un plafond de 10 000 composants
- **WHEN** un contributeur importe une SBOM qui déclare exactement 10 000 composants
- **THEN** le statut est `IMPORTED`
