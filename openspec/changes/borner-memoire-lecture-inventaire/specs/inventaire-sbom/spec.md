# Delta de spécification : inventaire-sbom

## ADDED Requirements

### Requirement: INV-18 Refus d'un document trop riche avant son analyse complète
Le système DOIT (MUST) refuser une SBOM ou un `package.json` qui dépasse le plafond de composants d'INV-17 dès que la lecture atteint le composant de trop. Le reste du document NE DOIT PAS (MUST NOT) être analysé : la mémoire d'un refus reste bornée par la taille maximale du document.
Source : AUD-PER-38 (/docs/audit/2026-11-30/findings.md) ; INV-17. Statut : [PROPOSITION].

#### Scenario: INV-18-S1 SBOM au-delà du plafond refusée sans lecture complète
- **GIVEN** un plafond de 10 000 composants
- **WHEN** un contributeur importe une SBOM qui déclare 10 001 composants, suivis d'un contenu qui n'est pas du JSON valide
- **THEN** le statut est `REJECTED` avec le motif qui cite le plafond de composants, et non un motif de JSON illisible
- **AND** l'inventaire en place est conservé et aucune recorrélation n'est lancée

#### Scenario: INV-18-S2 Composants imbriqués comptés pendant la lecture
- **GIVEN** un plafond de 10 000 composants
- **WHEN** un contributeur importe une SBOM dont les composants de premier niveau et leurs composants imbriqués dépassent ensemble 10 000
- **THEN** le statut est `REJECTED` avec le motif qui cite le plafond de composants

#### Scenario: INV-18-S3 Manifeste au-delà du plafond refusé sans lecture complète
- **GIVEN** un plafond de 10 000 composants et un projet sans SBOM
- **WHEN** un contributeur importe un `package.json` qui déclare 10 001 dépendances, suivies d'un contenu qui n'est pas du JSON valide
- **THEN** le statut est `REJECTED` avec le motif qui cite le plafond de composants

#### Scenario: INV-18-S4 Import planifié d'une SBOM trop riche
- **GIVEN** un dépôt configuré qui publie une SBOM de plus de 10 000 composants
- **WHEN** le passage quotidien importe ce dépôt
- **THEN** l'issue de ce dépôt est `REJECTED` avec le motif qui cite le plafond, comme à l'import manuel

#### Scenario: INV-18-S5 Document au plafond inchangé
- **GIVEN** un plafond de 10 000 composants
- **WHEN** un contributeur importe une SBOM qui déclare exactement 10 000 composants
- **THEN** le statut est `IMPORTED` et l'inventaire obtenu est le même qu'avant ce changement
