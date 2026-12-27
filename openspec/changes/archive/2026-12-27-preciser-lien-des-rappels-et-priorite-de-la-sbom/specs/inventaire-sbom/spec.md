# Delta de spécification : inventaire-sbom

## MODIFIED Requirements

### Requirement: INV-08 Import manuel conservé et imports sérialisés
Le système DOIT (MUST) conserver l'import manuel existant d'une SBOM ou de manifestes pour un projet et sérialiser les imports d'un même projet, qu'ils soient planifiés ou manuels, de sorte que l'inventaire de référence résulte toujours d'un import complet.
Source : décision J3 du porteur du projet (2026-11-19) ; INV-01 ; arc42 §6.1 (invariants). Statut : [EXIGENCE].

#### Scenario: INV-08-S1 Import manuel après l'introduction de l'import périodique
- **GIVEN** un projet dont l'inventaire a été importé par le passage quotidien
- **WHEN** une SBOM CycloneDX valide est importée manuellement pour ce projet
- **THEN** elle remplace l'inventaire de référence selon INV-01
- **AND** les avis connus sont recorrélés selon INV-09

#### Scenario: INV-08-S2 Import manuel et passage planifié simultanés
- **GIVEN** un import manuel en cours pour un projet
- **WHEN** le passage quotidien atteint ce même projet
- **THEN** les deux imports s'exécutent l'un après l'autre
- **AND** l'inventaire de référence final est celui de l'import terminé en dernier, sans mélange de composants des deux imports, sauf des manifestes face à une SBOM (INV-08-S3)

#### Scenario: INV-08-S3 Manifestes terminés après une SBOM
- **GIVEN** un projet sans SBOM, une SBOM importée manuellement et un import de manifestes commencé avant la fin de celui de la SBOM
- **WHEN** l'import des manifestes se termine en dernier
- **THEN** l'inventaire de référence reste celui de la SBOM, sans composant venu des manifestes (INV-04)
