# Delta de spécification : veille-rss-web

## ADDED Requirements

### Requirement: WEB-12 Contenus web tenus en mémoire bornés
Le système DOIT (MUST) tenir au plus 3 contenus web reçus à la fois, tous comptes et passages confondus, de leur réception à la fin de leur lecture. Une récupération au-delà NE DOIT PAS (MUST NOT) être commencée : refusée comme occupée (`ANALYSES_OCCUPEES`), sans requête vers l'adresse ni modification de la source, puis reprise plus tard.
Source : AUD-SEC-43 (/docs/audit/2026-12-14/findings.md) ; décision du porteur, 2026-12-15 (borne ; critère de mesure, Q-1) ; R-19. Statut : [PROPOSITION].

#### Scenario: WEB-12-S1 Ajout refusé au-delà de trois contenus
- **GIVEN** trois comptes dont la collecte à la demande d'une source lente est en cours de récupération
- **WHEN** un quatrième compte ajoute l'adresse d'un flux valide servi sans délai
- **THEN** l'ajout est refusé par un 503 de code `ANALYSES_OCCUPEES` avec un en-tête `Retry-After`
- **AND** aucune requête n'est émise vers l'adresse et aucune source n'est créée

#### Scenario: WEB-12-S2 Collecte à la demande refusée sans toucher la source
- **GIVEN** trois contenus web en cours de réception ou en attente de la place d'analyse
- **WHEN** un autre compte demande la collecte de l'une de ses sources
- **THEN** la demande est refusée par un 503 de code `ANALYSES_OCCUPEES` avec un en-tête `Retry-After`
- **AND** aucune requête n'est émise vers l'adresse, l'état et la prochaine collecte de la source sont inchangés

#### Scenario: WEB-12-S3 Passage planifié pendant que trois contenus sont tenus
- **GIVEN** trois contenus web tenus par des collectes à la demande, et des sources de la veille web échues
- **WHEN** le passage planifié de la veille web s'exécute
- **THEN** aucune de ces sources n'est récupérée, chacune reste échue avec son état inchangé, sans passer `EN_ERREUR`
- **AND** le passage planifié suivant, une fois un contenu rendu, les collecte

#### Scenario: WEB-12-S4 Contenu rendu quelle que soit l'issue
- **GIVEN** trois contenus web tenus, dont l'un se termine par un succès, par un refus de récupération (par exemple `CONTENU_TROP_VOLUMINEUX`) ou faute de place d'analyse en 20 s
- **WHEN** un autre compte ajoute ensuite une source valide
- **THEN** l'ajout est admis et la source créée

#### Scenario: WEB-12-S5 Collectes d'un profil et des médias comptées
- **GIVEN** trois contenus web tenus par la veille web
- **WHEN** la collecte d'une source d'un profil ou du flux d'un média publié s'exécute
- **THEN** sa récupération n'est pas commencée et son rapport porte le motif `ANALYSES_OCCUPEES`
- **AND** l'état de la source ou les articles du média sont inchangés, repris au passage suivant

#### Scenario: WEB-12-S6 Récupérations lentes sous la borne
- **GIVEN** deux comptes dont la collecte à la demande d'une source lente est en cours de récupération
- **WHEN** un troisième compte ajoute l'adresse d'un flux valide servi sans délai
- **THEN** la source est créée et sa première collecte intégrée, sans attendre la fin des deux récupérations

#### Scenario: WEB-12-S7 Vingt comptes et des contenus de 8 Mio
- **GIVEN** vingt comptes dont chacun ajoute en même temps une source servant un contenu de 8 Mio
- **WHEN** toutes les demandes s'exécutent
- **THEN** au plus trois contenus sont tenus en mémoire à tout instant, les autres demandes étant refusées par `ANALYSES_OCCUPEES`
- **AND** le serveur ne s'arrête pas sur `OutOfMemoryError` et le pic du tas est consigné dans un rapport versionné
