# inventaire-sbom Specification

## Purpose
Maintenir pour chaque projet suivi un inventaire de ses composants, directs et transitifs, identifiés par PURL et version, avec une fraîcheur mesurable. Fiche : [/docs/specifications/inventaire-sbom.md](/docs/specifications/inventaire-sbom.md).

## Requirements

### Requirement: INV-01 SBOM CycloneDX de la branche principale comme référence
Le système DOIT (MUST) constituer l'inventaire de référence d'un projet à partir de la dernière SBOM CycloneDX produite par la CI de sa branche principale, chaque composant étant identifié par son PURL et sa version. Les SBOM acceptées sont au format JSON, schéma CycloneDX 1.5 ou 1.6. Un composant sans PURL exploitable est écarté et signalé avec l'import.
Source : BE-0058 ; baseline v2.3 §4 ; décisions du 2026-11-16 (Q-7) et D6 du 2026-11-18. Statut : [EXIGENCE].

#### Scenario: INV-01-S1 Import d'une SBOM valide
- **GIVEN** un projet suivi dont la CI de la branche principale a produit une SBOM CycloneDX valide
- **WHEN** le système importe cette SBOM
- **THEN** l'inventaire du projet liste chaque composant de la SBOM avec son PURL et sa version
- **AND** la date de production de la SBOM est enregistrée avec l'inventaire

#### Scenario: INV-01-S2 Nouvelle SBOM remplaçant la précédente
- **GIVEN** un projet dont l'inventaire de référence provient d'une SBOM antérieure
- **WHEN** une SBOM plus récente de la branche principale est importée
- **THEN** l'inventaire de référence correspond à la nouvelle SBOM
- **AND** un composant absent de la nouvelle SBOM n'apparaît plus dans l'inventaire de référence

#### Scenario: INV-01-S3 Composant sans PURL signalé à l'import
- **GIVEN** une SBOM CycloneDX valide dont un composant n'est décrit que par son groupe, son nom, sa version et un CPE, sans PURL
- **WHEN** le système importe cette SBOM
- **THEN** ce composant n'apparaît pas dans l'inventaire de référence
- **AND** l'utilisateur qui consulte l'inventaire voit ce composant signalé avec son nom, son groupe, sa version et le motif « sans PURL »

### Requirement: INV-02 Dépendances transitives
Le système DOIT (MUST) inclure dans l'inventaire les dépendances transitives déclarées par la SBOM et permettre de distinguer une dépendance directe d'une dépendance transitive.
Source : BE-0058 (critère 3) ; baseline v2.3 §4 et §6 critère 2. Statut : [EXIGENCE].

#### Scenario: INV-02-S1 Dépendance transitive consultable
- **GIVEN** une SBOM importée dans laquelle le composant B n'est atteint que par le composant direct A
- **WHEN** un utilisateur autorisé consulte l'inventaire du projet
- **THEN** le composant B est listé avec son PURL et sa version
- **AND** B est indiqué comme dépendance transitive

### Requirement: INV-03 Âge de l'inventaire visible
Le système DOIT (MUST) afficher pour chaque projet l'âge de la SBOM à l'origine de son inventaire, signaler une SBOM obsolète et signaler un projet suivi sans SBOM. Une SBOM est obsolète quand sa date de génération est absente ou remonte à strictement plus de 30 jours ; à 30 jours exacts, elle ne l'est pas.
Source : BE-0058 (décision 3) ; baseline v2.3 §6 critère 2 ; décision du 2026-11-16 (Q-3) ; décision du porteur du projet, 2026-12-24 ; COR-06 (même règle). Statut : [EXIGENCE].

#### Scenario: INV-03-S1 Projet avec SBOM
- **GIVEN** un projet dont l'inventaire provient d'une SBOM produite à une date connue
- **WHEN** un utilisateur autorisé consulte le projet
- **THEN** l'âge de cette SBOM est affiché

#### Scenario: INV-03-S2 Projet sans SBOM
- **GIVEN** un projet suivi pour lequel aucune SBOM n'a été importée
- **WHEN** un utilisateur autorisé consulte le projet
- **THEN** l'absence de SBOM est signalée

#### Scenario: INV-03-S3 SBOM obsolète
- **GIVEN** un projet dont l'inventaire provient d'une SBOM générée il y a 31 jours
- **WHEN** un utilisateur autorisé consulte le projet
- **THEN** l'âge de la SBOM est affiché et la SBOM est signalée obsolète

#### Scenario: INV-03-S4 SBOM de 30 jours exacts
- **GIVEN** un projet dont l'inventaire provient d'une SBOM générée 30 jours exactement avant la consultation, avec le seuil par défaut (`argos.inventory.sbom-max-age=P30D`)
- **WHEN** un utilisateur autorisé consulte le projet
- **THEN** un âge de 30 jours est affiché et la SBOM n'est pas signalée obsolète

#### Scenario: INV-03-S5 SBOM de 30 jours et une seconde
- **GIVEN** un projet dont l'inventaire provient d'une SBOM générée 30 jours et une seconde avant la consultation, avec le seuil par défaut (`argos.inventory.sbom-max-age=P30D`)
- **WHEN** un utilisateur autorisé consulte le projet
- **THEN** un âge de 30 jours est affiché et la SBOM est signalée obsolète

#### Scenario: INV-03-S6 SBOM sans date de génération
- **GIVEN** un projet dont l'inventaire provient d'une SBOM importée la veille de la consultation, qui ne déclare aucune date de génération (`metadata.timestamp` absent)
- **WHEN** un utilisateur autorisé consulte le projet
- **THEN** la SBOM est signalée obsolète
- **AND** aucun âge n'est affiché

### Requirement: INV-04 Repli sur les manifestes
Le système DOIT (MUST), lorsqu'aucune SBOM n'est disponible pour un projet, constituer un inventaire de repli à partir de la lecture de ses manifestes de dépendances, et indiquer que l'inventaire provient de ce repli.
Source : BE-0058. Statut : [EXIGENCE].

#### Scenario: INV-04-S1 Projet sans SBOM avec manifeste
- **GIVEN** un projet suivi sans SBOM dont le dépôt contient un manifeste de dépendances lisible
- **WHEN** le système constitue l'inventaire du projet
- **THEN** l'inventaire liste les dépendances déclarées par le manifeste
- **AND** l'origine « manifeste » de l'inventaire est affichée

#### Scenario: INV-04-S2 SBOM disponible après un repli
- **GIVEN** un projet dont l'inventaire provient du repli sur les manifestes
- **WHEN** une SBOM CycloneDX de la branche principale est importée
- **THEN** l'inventaire de référence provient de la SBOM selon INV-01

### Requirement: INV-05 Rejet d'une SBOM non conforme
Le système DOIT (MUST) refuser l'import d'une SBOM qui n'est pas un document CycloneDX exploitable et rendre l'échec visible avec son motif.
Source : arc42 §8.3 (validation des entrées externes) ; arc42 §11.2 (pas de suppression silencieuse d'erreur). Statut : [EXIGENCE].

#### Scenario: INV-05-S1 Fichier non conforme
- **GIVEN** un projet suivi et un fichier SBOM qui n'est pas un document CycloneDX valide
- **WHEN** le système tente de l'importer
- **THEN** l'import est refusé et son motif est enregistré et consultable
- **AND** aucun composant issu de ce fichier n'est ajouté à l'inventaire

#### Scenario: INV-05-S2 Version de schéma non acceptée
- **GIVEN** un projet doté d'un inventaire et un document JSON dont `bomFormat` vaut `CycloneDX` et `specVersion` vaut `1.4`
- **WHEN** le système tente de l'importer
- **THEN** l'import est refusé et son motif, consultable parmi les imports refusés du projet, cite la version `1.4` et les versions acceptées 1.5 et 1.6
- **AND** l'inventaire en place est conservé

### Requirement: INV-06 Consultation de l'inventaire par projet
Le système DOIT (MUST) proposer le choix du projet parmi ceux des espaces de l'utilisateur, fournir la synthèse de l'inventaire de référence sans la liste des composants et lister les composants inventoriés du projet par pages de 1 à 200, 50 par défaut, une taille hors bornes étant ramenée à la borne la plus proche, dans un ordre stable par nom puis version.
Source : décisions du porteur du projet, 2026-11-19 (F1, F5, G5) et 2026-12-24 (bornes) ; SEC-0055 ; arc42 §8.10. Statut : [EXIGENCE].

#### Scenario: INV-06-S1 Projets visibles limités aux espaces de l'utilisateur
- **GIVEN** un utilisateur membre de l'espace A, des projets dans l'espace A et un projet dans l'espace B dont il n'est pas membre
- **WHEN** l'utilisateur ouvre la vue d'inventaire
- **THEN** la liste de choix propose chaque projet de l'espace A avec le nom de son espace, triés par nom
- **AND** le projet de l'espace B n'y figure pas

#### Scenario: INV-06-S2 Composants inventoriés par pages
- **GIVEN** un projet visible de l'utilisateur dont l'inventaire de référence compte 25 composants
- **WHEN** l'utilisateur consulte la seconde page de 20 composants
- **THEN** les 5 derniers composants sont listés par nom puis version, chacun avec sa version, son PURL et son caractère direct ou transitif
- **AND** le nombre total de 25 composants et la position « page 2 sur 2 » sont affichés

#### Scenario: INV-06-S3 Projet inconnu ou d'un autre espace
- **GIVEN** un utilisateur membre de l'espace A seulement
- **WHEN** il demande les composants d'un projet inconnu ou d'un projet de l'espace B
- **THEN** la réponse est identique à celle d'un projet inexistant et ne révèle aucun composant
- **AND** le refus portant sur le projet de l'espace B est journalisé

#### Scenario: INV-06-S4 Synthèse de l'inventaire sans la liste des composants
- **GIVEN** un projet visible de l'utilisateur dont l'inventaire de référence compte 25 composants et 3 composants écartés faute de PURL
- **WHEN** l'utilisateur ouvre la vue d'inventaire de ce projet
- **THEN** la synthèse affiche l'origine, la date de la source, le nombre de 25 composants inventoriés et les composants écartés
- **AND** seule la page de composants affichée est transférée, jamais la liste complète des composants

#### Scenario: INV-06-S5 Taille de page à la borne haute
- **GIVEN** un projet visible de l'utilisateur dont l'inventaire de référence compte 201 composants
- **WHEN** l'utilisateur demande la première page des composants avec une taille de 200
- **THEN** la page porte la taille 200 et liste 200 composants

#### Scenario: INV-06-S6 Taille de page au-delà de la borne haute
- **GIVEN** un projet visible de l'utilisateur dont l'inventaire de référence compte 201 composants
- **WHEN** l'utilisateur demande la première page des composants avec une taille de 201
- **THEN** la demande est acceptée, la taille est ramenée à 200 et la page liste 200 composants
- **AND** le nombre total de 201 composants est restitué

#### Scenario: INV-06-S7 Taille de page sous la borne basse
- **GIVEN** un projet visible de l'utilisateur dont l'inventaire de référence compte 201 composants
- **WHEN** l'utilisateur demande la première page des composants avec une taille de 0
- **THEN** la demande est acceptée, la taille est ramenée à 1 et la page liste un seul composant

#### Scenario: INV-06-S8 Taille de page non précisée
- **GIVEN** un projet visible de l'utilisateur dont l'inventaire de référence compte 201 composants
- **WHEN** l'utilisateur demande la première page des composants sans préciser de taille
- **THEN** la page porte la taille 50 et liste 50 composants

### Requirement: INV-07 Import périodique depuis les dépôts configurés
Le système DOIT (MUST) importer, à une cadence configurable, quotidienne par défaut, l'inventaire de chaque dépôt GitHub ou GitLab configuré d'un projet, en interrogeant la forge en lecture seule selon INV-01, INV-04 et INV-05 ; il NE DOIT PAS (MUST NOT) exposer de point d'entrée entrant (webhook) pour déclencher un import.
Source : décision J3 du porteur du projet (2026-11-19, Q-INV-1) ; ARCH-0053 (Accepté) ; BE-0058. Statut : [EXIGENCE].

#### Scenario: INV-07-S1 Passage quotidien
- **GIVEN** deux projets dont les dépôts GitLab et GitHub publient chacun une SBOM CycloneDX JSON 1.6 sur leur branche principale
- **WHEN** l'échéance quotidienne de l'import arrive
- **THEN** l'inventaire de chaque dépôt est importé depuis sa forge sans action d'un utilisateur
- **AND** l'origine, la date de la source et la date d'import de chaque inventaire sont enregistrées

#### Scenario: INV-07-S2 Forge en erreur pour un dépôt
- **GIVEN** deux projets dont la forge du premier répond 503 et celle du second répond normalement
- **WHEN** le passage quotidien de l'import s'exécute
- **THEN** l'inventaire du second projet est importé
- **AND** l'inventaire en place du premier projet est conservé et l'échec, avec son motif, est enregistré sans jeton dans le message

#### Scenario: INV-07-S3 Aucun point d'entrée entrant
- **GIVEN** le serveur démarré
- **WHEN** un client non authentifié envoie à l'API une requête de notification de pipeline ou de webhook de forge
- **THEN** aucune route ne l'accepte et aucun import n'est déclenché

#### Scenario: INV-07-S4 Cadence configurée
- **GIVEN** l'expression de planification de l'import réglée à 02:00 chaque jour dans la configuration
- **WHEN** le serveur démarre
- **THEN** le passage d'import s'exécute chaque jour à 02:00, au fuseau configuré, sans recompilation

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

### Requirement: INV-09 Recorrélation à chaque import
Le système DOIT (MUST), après chaque import réussi de l'inventaire d'un projet, recorréler pour ce projet les signaux de sécurité déjà connus : les impacts nouvellement vérifiés sont créés et les impacts qui ne sont plus vérifiés sont traités selon COR-11.
Source : décision J4 du porteur du projet (2026-11-19, Q-INV-2) ; baseline v2.3 §3. Statut : [EXIGENCE].

#### Scenario: INV-09-S1 Nouveau composant affecté
- **GIVEN** un signal connu qui affecte `pkg:npm/exemple@<2.0.0` et un projet dont l'inventaire ne contient pas ce paquet
- **WHEN** un import ajoute `pkg:npm/exemple@1.5.0` à l'inventaire du projet
- **THEN** un impact `ouvert` relie ce signal, ce projet et ce composant, sans nouvelle collecte de l'avis

#### Scenario: INV-09-S2 Composant retiré
- **GIVEN** un impact `ouvert` sur un composant d'un projet
- **WHEN** un import produit un inventaire qui ne contient plus ce composant
- **THEN** l'impact n'est plus compté parmi les impacts ouverts du projet et est traité selon COR-11

#### Scenario: INV-09-S3 Import refusé ou inventaire conservé
- **GIVEN** un projet avec un inventaire de référence et des impacts
- **WHEN** le passage quotidien refuse la SBOM du dépôt (INV-05), conserve l'inventaire faute de nouvelle SBOM, ou lit un document identique à celui du dernier import (INV-14)
- **THEN** aucune recorrélation n'est lancée pour ce projet
- **AND** ses impacts et leurs états sont inchangés

#### Scenario: INV-09-S4 Échec de la recorrélation
- **GIVEN** un import réussi pour un projet
- **WHEN** la recorrélation qui le suit échoue
- **THEN** l'inventaire importé reste l'inventaire de référence
- **AND** l'échec est journalisé et la recorrélation du projet est relancée au passage planifié suivant

### Requirement: INV-10 Projet à plusieurs dépôts
Le système DOIT (MUST) permettre de rattacher un ou plusieurs dépôts à un projet et constituer l'inventaire du projet comme l'union des inventaires de ses dépôts, chaque composant indiquant les dépôts qui le contiennent.
Source : décision J6 du porteur du projet (2026-11-19, glossaire « projet ») ; glossaire « Repository ». Statut : [EXIGENCE].

#### Scenario: INV-10-S1 Union de deux dépôts
- **GIVEN** un projet rattaché à un dépôt `front` dont l'inventaire contient `pkg:npm/a@1.0.0` et `pkg:npm/b@2.0.0`, et à un dépôt `back` dont l'inventaire contient `pkg:npm/b@2.0.0` et `pkg:maven/org.exemple/c@3.0.0`
- **WHEN** un utilisateur autorisé consulte l'inventaire du projet
- **THEN** l'inventaire contient trois composants, `pkg:npm/b@2.0.0` une seule fois avec les dépôts `front` et `back`
- **AND** l'origine et la date de la source de chaque dépôt sont affichées

#### Scenario: INV-10-S2 Import refusé pour un seul dépôt
- **GIVEN** un projet à deux dépôts dont les inventaires sont importés
- **WHEN** la nouvelle SBOM du dépôt `front` est refusée et celle du dépôt `back` importée
- **THEN** les composants issus de `front` restent ceux de son dernier import réussi
- **AND** les composants issus de `back` sont remplacés par ceux de sa nouvelle SBOM

#### Scenario: INV-10-S3 Dépôt détaché du projet
- **GIVEN** un projet à deux dépôts dont un composant n'est présent que dans le dépôt `front`
- **WHEN** le dépôt `front` est détaché du projet puis que l'inventaire du projet est reconstitué
- **THEN** ce composant ne figure plus dans l'inventaire du projet
- **AND** ses impacts sont traités selon COR-11

#### Scenario: INV-10-S4 Projet existant à un seul dépôt
- **GIVEN** un projet créé avant l'introduction des projets à plusieurs dépôts, avec un seul dépôt et un inventaire
- **WHEN** la migration des données s'exécute
- **THEN** le projet est rattaché à ce dépôt, son inventaire et ses impacts sont inchangés

### Requirement: INV-11 Erreur d'un projet isolée
Le système DOIT (MUST), lors de l'import planifié, limiter à son projet l'effet d'une SBOM fautive ou d'une erreur imprévue : les projets suivants du passage sont importés, le projet en échec est compté au bilan du passage et l'erreur est journalisée avec sa cause.
Source : AUD-QUA-20 ; INV-05 ; INV-07-S2 ; arc42 §8.5. Statut : [EXIGENCE].

#### Scenario: INV-11-S1 SBOM portant un PURL mal encodé
- **GIVEN** deux projets dont le premier publie une SBOM CycloneDX dont un composant porte le PURL `pkg:npm/%zz@1.0.0`
- **WHEN** le passage quotidien de l'import s'exécute
- **THEN** l'inventaire du second projet est importé
- **AND** le composant au PURL mal encodé du premier projet est écarté et signalé comme tout composant au PURL illisible (INV-01), les autres composants de sa SBOM étant importés

#### Scenario: INV-11-S2 Erreur imprévue pendant l'import d'un projet
- **GIVEN** deux projets, l'import du premier échouant sur une erreur imprévue autre qu'une panne d'accès aux données
- **WHEN** le passage quotidien de l'import s'exécute
- **THEN** l'inventaire du second projet est importé
- **AND** l'inventaire en place du premier projet est conservé, le bilan du passage compte un projet en échec, l'erreur est journalisée avec sa cause et le passage la relance

### Requirement: INV-12 Administration des projets et de leurs dépôts
Le système DOIT (MUST) permettre à l'administrateur d'un espace, par l'API et l'IHM, de créer un projet dans cet espace, de lui rattacher un dépôt GitHub ou GitLab et de détacher un dépôt ; il NE DOIT PAS (MUST NOT) l'autoriser à un autre rôle ni hors de l'espace de l'appelant.
Source : AUD-QUA-01 ; INV-10 ; SEC-0055 (Accepté) ; décision du porteur du projet, 2026-11-26. Statut : [EXIGENCE].

#### Scenario: INV-12-S1 Création d'un projet avec son premier dépôt
- **GIVEN** un administrateur de l'espace E
- **WHEN** il crée le projet « portail » dans E en indiquant le dépôt GitHub `org/portail`, branche `main`
- **THEN** la réponse est 201 avec l'identifiant du projet
- **AND** le projet apparaît dans la liste des projets de l'appelant et la synthèse de son inventaire liste `org/portail` comme dépôt principal, sans import

#### Scenario: INV-12-S2 Rattachement d'un second dépôt
- **GIVEN** un projet de l'espace E qui a déjà un dépôt principal
- **WHEN** l'administrateur de E lui rattache le dépôt GitLab `groupe/api`
- **THEN** la réponse est 201 et la synthèse liste deux dépôts, `groupe/api` non principal

#### Scenario: INV-12-S3 Détachement d'un dépôt
- **GIVEN** un projet à deux dépôts importés
- **WHEN** l'administrateur détache le second dépôt
- **THEN** la réponse est 204, la synthèse ne liste plus ce dépôt et l'inventaire du projet ne contient plus les composants de ce seul dépôt

#### Scenario: INV-12-S4 Rôle insuffisant
- **GIVEN** un contributeur de l'espace E
- **WHEN** il tente de créer un projet dans E ou d'y rattacher un dépôt
- **THEN** la réponse est 403 et le refus est journalisé (motif `ROLE_INSUFFISANT`)
- **AND** aucun projet ni dépôt n'est enregistré

#### Scenario: INV-12-S5 Espace étranger
- **GIVEN** un utilisateur qui n'est pas membre de l'espace F
- **WHEN** il tente de créer un projet dans F ou de rattacher un dépôt à un projet de F
- **THEN** la réponse est 404 et le refus est journalisé (motif `NON_MEMBRE`)

#### Scenario: INV-12-S6 Saisie invalide
- **GIVEN** un administrateur de l'espace E
- **WHEN** il crée un projet sans nom, ou rattache un dépôt d'une forge autre que GitHub ou GitLab, ou sans identifiant de dépôt
- **THEN** la réponse est 400 `DONNEE_INVALIDE` avec l'attribut en cause et rien n'est enregistré

#### Scenario: INV-12-S7 Détachement d'un dépôt inconnu
- **GIVEN** un administrateur de l'espace E et un projet de E dont le seul dépôt est importé
- **WHEN** il demande le détachement par un identifiant qu'aucun dépôt de ce projet ne porte
- **THEN** la réponse est 404
- **AND** le dépôt du projet reste rattaché et l'inventaire du projet est inchangé

### Requirement: INV-13 Import manuel par l'API et l'IHM
Le système DOIT (MUST) permettre à un contributeur ou à un administrateur de l'espace d'un projet d'importer une SBOM CycloneDX JSON, d'importer des manifestes de dépendances et de relancer l'import depuis les dépôts du projet, par l'API et l'IHM, avec les mêmes règles que l'import planifié (INV-01, INV-04, INV-05, INV-08, INV-09).
Source : AUD-QUA-01 ; INV-08 ; décisions du porteur du projet, 2026-11-26 et 2026-12-24 (manifestes refusés sur un inventaire issu d'une SBOM). Statut : [EXIGENCE].

#### Scenario: INV-13-S1 Import d'une SBOM conforme
- **GIVEN** un projet de l'espace E et un contributeur de E
- **WHEN** il envoie une SBOM CycloneDX 1.6 JSON de trois composants dotés d'un PURL
- **THEN** la réponse est 200 avec le statut `IMPORTED`, l'origine `SBOM` et trois composants
- **AND** la page des composants du projet liste les trois composants et les avis connus sont recorrélés pour le projet

#### Scenario: INV-13-S2 SBOM non conforme
- **GIVEN** un projet doté d'un inventaire
- **WHEN** un contributeur envoie un document qui n'est pas une SBOM CycloneDX exploitable
- **THEN** la réponse est 200 avec le statut `REJECTED` et le motif
- **AND** l'inventaire en place est conservé et l'échec apparaît dans les imports refusés du projet

#### Scenario: INV-13-S3 Document trop volumineux
- **GIVEN** la taille maximale configurée des documents importés
- **WHEN** un contributeur envoie une SBOM plus grande que cette taille
- **THEN** l'import est refusé avec le statut `REJECTED` et l'inventaire en place est conservé

#### Scenario: INV-13-S4 Import de manifestes
- **GIVEN** un projet sans SBOM
- **WHEN** un contributeur envoie un `package.json` lisible
- **THEN** la réponse est 200 avec le statut `IMPORTED` et l'origine `MANIFEST`

#### Scenario: INV-13-S5 Relance depuis les dépôts
- **GIVEN** un projet rattaché à un dépôt dont la forge publie une SBOM
- **WHEN** un contributeur relance l'import du projet
- **THEN** la réponse donne l'issue de chaque dépôt et l'inventaire du dépôt importé est remplacé
- **AND** un projet sans dépôt reçoit 409 sans modification

#### Scenario: INV-13-S6 Lecteur
- **GIVEN** un lecteur de l'espace du projet
- **WHEN** il tente un import ou une relance
- **THEN** la réponse est 403 et le refus est journalisé

#### Scenario: INV-13-S7 Appelant d'un autre espace
- **GIVEN** un projet de l'espace E doté d'un inventaire et un utilisateur qui n'est pas membre de E
- **WHEN** il envoie une SBOM, envoie des manifestes ou relance l'import de ce projet
- **THEN** la réponse est 404 et le refus est journalisé (motif `NON_MEMBRE`)
- **AND** l'inventaire en place est conservé et aucun échec d'import n'est enregistré pour le projet

#### Scenario: INV-13-S8 Projet inconnu
- **GIVEN** un utilisateur authentifié
- **WHEN** il envoie une SBOM, envoie des manifestes ou relance l'import pour un identifiant qu'aucun projet ne porte
- **THEN** la réponse est 404
- **AND** aucun refus n'est journalisé

#### Scenario: INV-13-S9 Document à la taille maximale
- **GIVEN** la taille maximale par défaut des documents importés (`argos.inventory.max-document-bytes=20971520`)
- **WHEN** un contributeur envoie une SBOM CycloneDX conforme de 20 971 520 octets exactement
- **THEN** la réponse est 200 avec le statut `IMPORTED`

#### Scenario: INV-13-S10 Document d'un octet au-delà de la taille maximale
- **GIVEN** un projet doté d'un inventaire et la taille maximale par défaut des documents importés (`argos.inventory.max-document-bytes=20971520`)
- **WHEN** un contributeur envoie une SBOM de 20 971 521 octets
- **THEN** la réponse est 200 avec le statut `REJECTED` et un motif qui cite la taille du document
- **AND** l'inventaire en place est conservé et l'échec apparaît dans les imports refusés du projet

#### Scenario: INV-13-S11 Manifestes refusés sur un inventaire issu d'une SBOM
- **GIVEN** un projet dont l'inventaire du dépôt principal provient d'une SBOM
- **WHEN** un contributeur envoie un `package.json` lisible
- **THEN** la réponse est 200 avec le statut `REJECTED` et un motif qui dit que l'inventaire provient d'une SBOM
- **AND** l'inventaire issu de la SBOM reste en place, avec l'origine `SBOM`, et l'échec apparaît dans les imports refusés du projet

### Requirement: INV-14 Document inchangé conservé et écriture par lot
Le système DOIT (MUST) conserver sans écriture l'inventaire d'un dépôt lorsque le document lu sur sa forge (SBOM ou manifestes) est identique à celui de son dernier import réussi. Un import DOIT (MUST) écrire ses composants en un nombre d'instructions indépendant de leur nombre, et NE DOIT PAS (MUST NOT) réécrire un composant inchangé.
Source : /docs/project/audits/2026-11-21/findings.md, AUD-PER-19 et AUD-PER-20 (actions). Statut : [EXIGENCE].

#### Scenario: INV-14-S1 Passage nocturne sans changement
- **GIVEN** un dépôt importé dont la SBOM n'a pas changé sur la forge
- **WHEN** le passage quotidien lit de nouveau ce dépôt
- **THEN** le résultat du dépôt est `KEPT`, motif « document inchangé depuis le dernier import »
- **AND** l'inventaire, ses composants et leurs occurrences ne sont pas réécrits, et aucune recorrélation n'est lancée

#### Scenario: INV-14-S2 Document modifié
- **GIVEN** le même dépôt dont la SBOM ajoute un composant
- **WHEN** le passage quotidien lit ce dépôt
- **THEN** le résultat est `IMPORTED` et l'inventaire contient le nouveau composant
- **AND** les composants déjà présents gardent leur identifiant

#### Scenario: INV-14-S3 Import manuel toujours appliqué
- **GIVEN** un dépôt principal dont le dernier import porte un document donné
- **WHEN** un contributeur importe manuellement ce même document
- **THEN** le résultat est `IMPORTED` et l'inventaire est réécrit

#### Scenario: INV-14-S4 Gros document
- **GIVEN** une SBOM de plusieurs milliers de composants, dont des doublons de même paquet et même version
- **WHEN** elle est importée
- **THEN** chaque paquet et version donne un seul composant, direct si une occurrence au moins est directe
- **AND** le nombre d'instructions SQL de l'écriture ne dépend pas du nombre de composants

### Requirement: INV-18 Refus d'un document trop riche avant son analyse complète
Le système DOIT (MUST) refuser une SBOM ou un `package.json` qui dépasse le plafond de composants d'INV-17 dès que la lecture atteint le composant de trop. Le reste du document NE DOIT PAS (MUST NOT) être analysé : la mémoire d'un refus reste bornée par la taille maximale du document.
Source : AUD-PER-38 (/docs/project/audits/2026-11-30/findings.md) ; INV-17. Statut : [EXIGENCE].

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
- **THEN** le statut est `IMPORTED` et l'inventaire obtenu contient les 10 000 composants déclarés

### Requirement: INV-16 Débit des imports manuels limité par compte
Le système DOIT (MUST) limiter, par compte et sur une fenêtre glissante d'une minute, les imports manuels de SBOM et de manifestes par le débit configuré qui limite aussi la relance d'import des forges, un même compteur couvrant les deux ; au-delà, il NE DOIT PAS (MUST NOT) analyser ni importer le document.
Source : AUD-SEC-35 (/docs/project/audits/2026-11-28/findings.md) ; sprints.md « Sprint 1 » ; porteur du projet, 2026-11-29, Q-1. Statut : [EXIGENCE].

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
Source : AUD-SEC-35 (/docs/project/audits/2026-11-28/findings.md) ; INV-05 ; INV-11 ; porteur du projet, 2026-11-29, Q-2 et Q-3. Statut : [EXIGENCE].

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

#### Scenario: INV-17-S6 Imbrication au plafond
- **GIVEN** une profondeur d'imbrication maximale de 64
- **WHEN** un contributeur importe une SBOM CycloneDX conforme dont le JSON est imbriqué sur 64 niveaux exactement, objet racine compris
- **THEN** le statut est `IMPORTED`

### Requirement: INV-15 Dépôts limités aux propriétaires admis
Pour une forge dotée d'un jeton du serveur, le système DOIT (MUST) refuser le rattachement d'un dépôt dont le propriétaire n'est pas admis par l'exploitant pour cette forge, et NE DOIT PAS (MUST NOT) interroger la forge pour importer un dépôt rattaché non admis, qui reste rattaché.
Source : AUD-SEC-34 (/docs/project/audits/2026-11-28/findings.md) ; sprints.md « Sprint 1 » ; porteur du projet, 2026-11-29, Q-1 à Q-3. Statut : [EXIGENCE].

#### Scenario: INV-15-S1 Propriétaire admis
- **GIVEN** un administrateur de l'espace E, un jeton GitHub configuré et l'organisation GitHub `org` parmi les propriétaires admis de GitHub
- **WHEN** il rattache le dépôt GitHub `org/portail` à un projet de E
- **THEN** la réponse est 201 et la synthèse de l'inventaire liste `org/portail`

#### Scenario: INV-15-S2 Rattachement hors liste
- **GIVEN** un administrateur de l'espace E, un jeton GitHub configuré et l'organisation `autre` absente des propriétaires admis de GitHub
- **WHEN** il rattache le dépôt GitHub `autre/prive` à un projet de E
- **THEN** la réponse est 400 `DONNEE_INVALIDE` avec l'attribut `depot` et un message qui nomme le propriétaire refusé
- **AND** aucun dépôt n'est enregistré et la forge ne reçoit aucune requête

#### Scenario: INV-15-S3 Création de projet avec un premier dépôt hors liste
- **GIVEN** un administrateur de l'espace E et un jeton configuré pour la forge du dépôt
- **WHEN** il crée un projet en indiquant un dépôt dont le propriétaire n'est pas admis
- **THEN** la réponse est 400 `DONNEE_INVALIDE` avec l'attribut `depot`
- **AND** aucun projet ni dépôt n'est enregistré

#### Scenario: INV-15-S4 Propriétaire indéterminable
- **GIVEN** un jeton GitLab configuré
- **WHEN** un administrateur d'espace rattache un dépôt GitLab désigné par un identifiant numérique
- **THEN** la réponse est 400 `DONNEE_INVALIDE` avec l'attribut `depot`, le chemin `groupe/projet` étant demandé
- **AND** aucun dépôt n'est enregistré

#### Scenario: INV-15-S5 Dépôt déjà rattaché devenu non admis
- **GIVEN** un projet rattaché au dépôt `ancien/depot`, dont le propriétaire ne figure plus parmi les propriétaires admis réglés au démarrage
- **WHEN** le passage planifié importe ce projet, ou un contributeur relance son import
- **THEN** l'issue de ce dépôt est `REJECTED`, motif « propriétaire non admis », visible dans les échecs d'import du projet, et l'inventaire en place est conservé
- **AND** le dépôt reste rattaché au projet, la forge ne reçoit aucune requête pour ce dépôt et les autres dépôts du projet sont importés

#### Scenario: INV-15-S6 Forge sans jeton exemptée
- **GIVEN** aucun jeton GitLab configuré et aucun propriétaire admis réglé pour GitLab
- **WHEN** un administrateur d'espace rattache le dépôt GitLab `groupe/projet` à un projet de son espace
- **THEN** la réponse est 201 et le dépôt est importé par une lecture sans jeton

#### Scenario: INV-15-S7 Jeton configuré et liste vide
- **GIVEN** un jeton GitHub configuré et une liste de propriétaires admis de GitHub vide
- **WHEN** un administrateur d'espace rattache un dépôt GitHub, quel que soit son propriétaire
- **THEN** la réponse est 400 `DONNEE_INVALIDE` avec l'attribut `depot`
- **AND** aucun dépôt n'est enregistré et la forge ne reçoit aucune requête
