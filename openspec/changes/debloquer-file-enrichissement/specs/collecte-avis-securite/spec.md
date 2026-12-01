# Delta de spécification : collecte-avis-securite

## ADDED Requirements

### Requirement: COL-15 Signal en erreur reporté puis abandonné
Le système DOIT (MUST) compter une tentative et reporter, avec les réglages de report existants de l'enrichissement, un signal dont l'enrichissement échoue sur une erreur, l'abandonner au nombre maximal de tentatives et enrichir les autres signaux du passage. Un signal abandonné DOIT (MUST) rester abandonné jusqu'à la prochaine modification de l'avis.
Source : AUD-QUA-24 ; COL-04 ; arc42 §8.5 ; porteur, 2026-11-29, Q-1, Q-2. Statut : [PROPOSITION] ; réglages, abandon persistant : [DÉCISION].

#### Scenario: COL-15-S1 Erreur imprévue sur un signal
- **GIVEN** six signaux à CVE en attente d'enrichissement, dont le plus récemment demandé échoue sur une erreur imprévue
- **WHEN** un passage de l'enrichissement s'exécute
- **THEN** les autres signaux traités par ce passage sont enrichis
- **AND** le signal fautif, à sa première tentative, a une tentative comptée et une prochaine échéance 5 minutes après le passage (`argos.enrichissement.delai-initial=PT5M`)
- **AND** l'exécution du passage se termine en échec visible

#### Scenario: COL-15-S2 Panne d'accès aux données sur un signal
- **GIVEN** un signal dont l'enregistrement de l'enrichissement échoue sur une panne d'accès aux données, la file restant accessible
- **WHEN** un passage de l'enrichissement s'exécute
- **THEN** le signal a une tentative de plus et une prochaine échéance postérieure au passage, selon le délai croissant de COL-15 (5 minutes doublées à chaque tentative, au plus 6 heures)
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
Source : limite publique de NVD ; AUD-PER-31, AUD-PER-02 ; porteur, 2026-11-29, Q-5. Statut : [PROPOSITION] ; clé facultative : [DÉCISION].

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
Source : AUD-PER-31 ; critère de sortie du sprint 3 ; porteur, 2026-11-29, Q-3. Statut : [PROPOSITION] ; critère d'ordre : [DÉCISION].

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
