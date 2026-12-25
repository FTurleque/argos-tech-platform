## MODIFIED Requirements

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
