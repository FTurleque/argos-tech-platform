# veille-reglementaire Specification

## Purpose
Repérer les textes officiels qui touchent les domaines d'un espace, en préparer une fiche fiable et ne la diffuser qu'après validation par un expert. Fiche : [/docs/specifications/veille-reglementaire.md](/docs/specifications/veille-reglementaire.md).

## Requirements

### Requirement: REG-01 Collecte quotidienne sans doublon
Le système DOIT (MUST) collecter chaque jour les textes publiés au Journal officiel et les enregistrer une seule fois par identifiant officiel, même en cas de rejeu.
Source : ADR-0018 (Remplacé par BE-0030) ; arc42 §6.3 ; Q-1 de la fiche (porteur du projet, 2026-11-17). Statut : [EXIGENCE].

#### Scenario: REG-01-S1 Rejeu de la collecte
- **GIVEN** un décret déjà enregistré
- **WHEN** la collecte du jour est rejouée
- **THEN** le décret n'est pas enregistré une seconde fois

#### Scenario: REG-01-S2 API indisponible
- **GIVEN** les archives du Journal officiel publiées par la DILA indisponibles
- **WHEN** la collecte du jour s'exécute
- **THEN** la source passe en état dégradé et la collecte reprend au jour manqué à son retour

### Requirement: REG-02 Qualification par domaine
Le système DOIT (MUST) rattacher un texte aux domaines de l'espace par règles déterministes (nature, ministère, NOR, codes modifiés, dictionnaire métier) et, à défaut, marquer toute proposition de l'IA comme telle avec son niveau de confiance.
Source : ADR-0018 (Remplacé par BE-0030) ; BE-0058. Statut : [EXIGENCE].

#### Scenario: REG-02-S1 Code suivi modifié
- **GIVEN** un espace dont le dictionnaire rattache le code général de la fonction publique au domaine « Carrière »
- **WHEN** un décret modifie ce code
- **THEN** le texte est rattaché au domaine « Carrière » sans appel à l'IA

#### Scenario: REG-02-S2 Qualification incertaine
- **GIVEN** un texte qu'aucune règle ne rattache
- **WHEN** le système le qualifie
- **THEN** un domaine proposé par l'IA est affiché comme proposition, avec son niveau de confiance, en attente de l'expert

### Requirement: REG-03 Dates de publication et d'entrée en vigueur
Le système DOIT (MUST) distinguer la date de publication et la date d'entrée en vigueur d'un texte, et indiquer « date à confirmer » quand la seconde n'est pas extraite.
Source : ADR-0018 (Remplacé par BE-0030). Statut : [EXIGENCE].

#### Scenario: REG-03-S1 Date extraite
- **WHEN** un décret publié le 20 novembre fixe son entrée en vigueur au 1er janvier
- **THEN** les deux dates sont enregistrées et affichées séparément

#### Scenario: REG-03-S2 Date absente
- **WHEN** aucune date d'entrée en vigueur n'est extraite d'un texte
- **THEN** le texte est affiché avec la mention « date à confirmer »

### Requirement: REG-04 Fiche d'analyse préparée
Le système DOIT (MUST) préparer pour chaque texte qualifié une fiche d'analyse comprenant résumé, articles modifiés, date d'effet, domaines concernés et liens vers le texte publié et sa version consolidée.
Source : ADR-0018 (Remplacé par BE-0030) ; IAG-04. Statut : [EXIGENCE].

#### Scenario: REG-04-S1 Fiche préparée
- **WHEN** un texte est rattaché au domaine « Paie »
- **THEN** une fiche est préparée avec ses rubriques et les liens officiels
- **AND** son résumé rédigé par le modèle porte la mention `produit par l'IA`, et la fiche est « en attente de validation »

### Requirement: REG-05 Validation par l'expert avant diffusion
Le système NE DOIT PAS (MUST NOT) diffuser une fiche à d'autres utilisateurs que les experts du domaine tant qu'un expert ne l'a pas validée ; toute correction est historisée.
Source : ADR-0018 (Remplacé par BE-0030) ; PRF-06. Statut : [EXIGENCE].

#### Scenario: REG-05-S1 Fiche corrigée puis validée
- **GIVEN** une fiche en attente
- **WHEN** l'expert corrige la date d'effet puis valide
- **THEN** la fiche devient visible des utilisateurs du domaine
- **AND** la correction est conservée dans l'historique

#### Scenario: REG-05-S2 Fiche non validée
- **GIVEN** une fiche en attente
- **WHEN** un utilisateur non expert consulte sa veille
- **THEN** la fiche ne lui est pas restituée

#### Scenario: REG-05-S3 Membre d'un autre espace
- **GIVEN** une fiche validée et une fiche en attente de l'espace E, et un utilisateur qui n'est pas membre de E
- **WHEN** cet utilisateur lit chacune des deux fiches, puis demande la validation de la fiche en attente
- **THEN** chaque réponse est 404, comme pour une fiche inexistante, et le refus est journalisé
- **AND** la fiche en attente reste en attente

#### Scenario: REG-05-S4 Fiche déjà décidée
- **GIVEN** une fiche validée, ou rejetée, visible de son experte
- **WHEN** l'experte la corrige, la valide ou la rejette avec un motif
- **THEN** chaque réponse est 409 avec le code `FICHE_DECIDEE`
- **AND** le contenu, la décision et l'historique de la fiche sont inchangés

#### Scenario: REG-05-S5 Membre non expert et fiche en attente
- **GIVEN** une fiche en attente de l'espace E et un membre de E qui n'est expert d'aucun de ses domaines
- **WHEN** ce membre lit la fiche, puis demande sa validation
- **THEN** chaque réponse est 404, comme pour une fiche inexistante
- **AND** la fiche reste en attente

### Requirement: REG-06 Suivi jusqu'à la livraison
Le système DOIT (MUST) faire suivre à chaque texte les états nouveau, en analyse, sans impact ou impact produit, spécifié, livré, et refuser toute transition hors de cet ordre.
Source : ADR-0018 (Remplacé par BE-0030). Statut : [EXIGENCE].

#### Scenario: REG-06-S1 Transition valide
- **GIVEN** un texte « en analyse »
- **WHEN** l'expert le qualifie « impact produit »
- **THEN** l'état devient « impact produit »

#### Scenario: REG-06-S2 Transition invalide
- **GIVEN** un texte « nouveau »
- **WHEN** un utilisateur tente de le passer à « livré »
- **THEN** la transition est refusée
- **AND** l'état reste « nouveau »

#### Scenario: REG-06-S3 Fiche non validée
- **GIVEN** une fiche en attente de validation, au suivi « nouveau », et son experte
- **WHEN** l'experte demande la transition vers « impact produit »
- **THEN** la réponse est 409 avec le code `TRANSITION_REFUSEE`
- **AND** le suivi reste « nouveau »

#### Scenario: REG-06-S4 État demandé inconnu
- **GIVEN** une fiche validée « en analyse » et son experte
- **WHEN** l'experte demande la transition vers un état qui n'existe pas
- **THEN** la réponse est 400 avec le code `ETAT_INCONNU`
- **AND** l'état reste « en analyse »

#### Scenario: REG-06-S5 Membre non expert
- **GIVEN** une fiche validée « en analyse », visible d'un membre de l'espace qui n'est expert d'aucun de ses domaines
- **WHEN** ce membre demande la transition vers « sans impact »
- **THEN** la réponse est 403 et le refus est journalisé
- **AND** l'état reste « en analyse »

#### Scenario: REG-06-S6 Membre d'un autre espace
- **GIVEN** une fiche validée « en analyse » d'un espace dont l'appelant n'est pas membre
- **WHEN** l'appelant demande la transition vers « sans impact »
- **THEN** la réponse est 404, comme pour une fiche inexistante
- **AND** l'état reste « en analyse »

### Requirement: REG-07 Calendrier et rappels
Le système DOIT (MUST) présenter le calendrier des entrées en vigueur des textes validés et rappeler les échéances aux utilisateurs du domaine.
Source : ADR-0018 (Remplacé par BE-0030). Statut : [EXIGENCE].

#### Scenario: REG-07-S1 Rappel avant échéance
- **GIVEN** un texte validé entrant en vigueur le 1er janvier
- **WHEN** l'échéance de rappel configurée est atteinte
- **THEN** les utilisateurs du domaine reçoivent un rappel

#### Scenario: REG-07-S2 Jours de rappel par défaut
- **GIVEN** un espace dont les jours de rappel n'ont jamais été réglés
- **WHEN** un membre lit les jours de rappel de l'espace
- **THEN** la réponse donne 90, 30 et 7 jours avant l'entrée en vigueur

### Requirement: REG-08 Lien vers un outil de suivi
Le système DOIT (MUST) permettre d'associer à un texte un lien vers une demande d'évolution dans un outil de suivi externe.
Source : ADR-0018 (Remplacé par BE-0030). Statut : [EXIGENCE].

#### Scenario: REG-08-S1 Demande associée
- **WHEN** l'expert associe l'adresse d'une demande d'évolution à un texte « impact produit »
- **THEN** le lien est affiché sur la fiche

### Requirement: REG-09 Demande d'évolution contrôlée avant tout appel à la forge
Le système DOIT (MUST) vérifier que la fiche est visible de l'appelant, qu'il en est l'expert et qu'elle est à l'état « impact produit » ou au-delà avant d'interroger une forge sur une demande d'évolution ; pour un appelant non autorisé, la réponse NE DOIT PAS (MUST NOT) dépendre de l'existence de la demande sur la forge.
Source : AUD-SEC-22 (/docs/project/audits/2026-11-21/findings.md) ; REG-08 ; BE-0030 ; ACC-03 ; ACC-04 ; porteur du projet, 2026-12-24. Statut : [EXIGENCE].

#### Scenario: REG-09-S1 Appelant non membre de l'espace de la fiche
- **GIVEN** une fiche « impact produit » d'un espace dont l'appelant n'est pas membre
- **WHEN** l'appelant associe à cette fiche l'adresse d'un ticket existant puis celle d'un ticket inexistant d'une forge configurée
- **THEN** les deux demandes reçoivent la même réponse que pour une fiche inexistante
- **AND** aucune requête n'est envoyée à la forge et la fiche n'est pas modifiée

#### Scenario: REG-09-S2 Membre non expert
- **GIVEN** une fiche « impact produit » visible d'un membre qui n'en est pas l'expert
- **WHEN** ce membre associe l'adresse d'une demande d'évolution d'une forge configurée
- **THEN** la demande est refusée pour rôle insuffisant, quelle que soit l'existence de la demande sur la forge
- **AND** aucune requête n'est envoyée à la forge et le refus est journalisé

#### Scenario: REG-09-S3 Fiche pas encore « impact produit »
- **GIVEN** une fiche visible de son expert, non validée, ou validée au suivi « nouveau », « en analyse » ou « sans impact »
- **WHEN** l'expert associe l'adresse d'une demande d'évolution
- **THEN** la demande est refusée par un 409 de code `IMPACT_PRODUIT_REQUIS`
- **AND** aucune requête n'est envoyée à la forge

#### Scenario: REG-09-S4 Expert autorisé
- **GIVEN** une fiche « impact produit » visible de son expert
- **WHEN** l'expert associe l'adresse d'une demande inexistante, puis celle d'une demande existante
- **THEN** la première est refusée comme demande introuvable, la seconde est associée avec l'état lu sur la forge
- **AND** l'association est historisée sur la fiche

#### Scenario: REG-09-S5 Fiche « spécifié » ou « livré »
- **GIVEN** une fiche validée au suivi « spécifié », puis « livré », visible de son expert, à laquelle une demande d'évolution est déjà associée
- **WHEN** l'expert associe l'adresse d'une autre demande existante
- **THEN** la nouvelle demande remplace la précédente avec l'état lu sur la forge, et le suivi de la fiche est inchangé
- **AND** l'association est historisée sur la fiche

### Requirement: REG-11 Calendrier des entrées en vigueur paginé, total exact
Le système DOIT (MUST) restituer le calendrier des entrées en vigueur (`GET /api/v1/reglementaire/calendrier`) par pages au format commun des listes, dans l'ordre chronologique des dates d'effet puis de la référence du texte, avec dans `total` le nombre exact de fiches validées visibles de la période ; il NE DOIT PAS (MUST NOT) omettre une fiche au-delà d'un nombre fixe de fiches lues.
Source : AUD-PER-37 ; REG-07 ; ARCH-0059 (Accepté) ; PERF-03. Statut : [EXIGENCE].

#### Scenario: REG-11-S1 Plus de 200 entrées en vigueur
- **GIVEN** un membre d'un espace qui compte 260 fiches validées entrant en vigueur dans les douze mois à venir
- **WHEN** il lit les pages 0 à 5 de taille 50 du calendrier sans autre paramètre
- **THEN** `total` vaut 260 dans chaque réponse
- **AND** les 260 fiches sont restituées, chacune une seule fois, de la date d'effet la plus proche à la plus lointaine

#### Scenario: REG-11-S2 Première page par défaut
- **GIVEN** un membre dont le calendrier compte 60 fiches sur la période
- **WHEN** il appelle le calendrier sans paramètre de page
- **THEN** la réponse contient les 50 premières fiches, `page` = 0, `size` = 50 et `total` = 60

#### Scenario: REG-11-S3 Fiches hors périmètre
- **GIVEN** des fiches en attente de validation dans l'espace du membre et des fiches validées d'un espace dont il n'est pas membre, sur la même période
- **WHEN** il lit le calendrier
- **THEN** ces fiches ne sont ni restituées ni comptées dans `total`

#### Scenario: REG-11-S4 Paramètre de page invalide
- **WHEN** un membre appelle le calendrier avec `size=abc`
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `size`
- **AND** aucune fiche n'est restituée

#### Scenario: REG-11-S5 Taille de page à la borne
- **GIVEN** un membre dont le calendrier compte 260 fiches sur la période
- **WHEN** il appelle le calendrier avec `size=200`
- **THEN** la réponse contient les 200 premières fiches, `size` = 200 et `total` = 260

#### Scenario: REG-11-S6 Taille de page au-delà de la borne
- **GIVEN** un membre dont le calendrier compte 260 fiches sur la période
- **WHEN** il appelle le calendrier avec `size=201`
- **THEN** la taille est ramenée à la borne de PERF-03 : la réponse contient 200 fiches, `size` = 200 et `total` = 260

#### Scenario: REG-11-S7 Espace d'un autre utilisateur
- **GIVEN** l'espace E et un utilisateur qui n'en est pas membre
- **WHEN** cet utilisateur appelle le calendrier avec `espace=E`
- **THEN** la réponse est 404
- **AND** aucune fiche de E n'est restituée

### Requirement: REG-10 Demande d'évolution lue pour les seuls propriétaires admis
Le système NE DOIT PAS (MUST NOT) interroger une forge dotée d'un jeton du serveur sur une demande d'évolution dont le dépôt a un propriétaire non admis par l'exploitant pour cette forge ; il DOIT (MUST) alors refuser l'association, après les contrôles de REG-09, sans modifier la fiche.
Source : AUD-SEC-34 (/docs/project/audits/2026-11-28/findings.md) ; REG-09 ; INV-15 ; porteur du projet, 2026-11-29, Q-4. Statut : [EXIGENCE].

#### Scenario: REG-10-S1 Demande d'un dépôt non admis
- **GIVEN** une fiche « impact produit » visible de son expert, un jeton GitHub configuré et l'organisation `autre` absente des propriétaires admis de GitHub
- **WHEN** l'expert associe l'adresse d'un ticket du dépôt `autre/prive`
- **THEN** la réponse est 400 `DEMANDE_NON_ADMISE` avec l'attribut `adresse` et un message qui nomme le propriétaire refusé
- **AND** aucune requête n'est envoyée à la forge et la fiche n'est pas modifiée

#### Scenario: REG-10-S2 Demande d'un dépôt admis
- **GIVEN** une fiche « impact produit » visible de son expert, un jeton GitLab configuré et le groupe `editeur` parmi les propriétaires admis de GitLab
- **WHEN** l'expert associe l'adresse d'une demande de fusion existante du projet `editeur/produit/portail`
- **THEN** la demande est associée avec l'état lu sur la forge et l'association est historisée sur la fiche

#### Scenario: REG-10-S3 Forge sans jeton exemptée
- **GIVEN** une fiche « impact produit » visible de son expert et aucun jeton GitHub configuré
- **WHEN** l'expert associe l'adresse d'un ticket existant d'un dépôt GitHub public, quel que soit son propriétaire
- **THEN** la demande est associée avec l'état lu sans jeton sur la forge

#### Scenario: REG-10-S4 Appelant non autorisé et dépôt non admis
- **GIVEN** une fiche « impact produit » d'un espace dont l'appelant n'est pas membre, et un ticket d'un dépôt dont le propriétaire n'est pas admis
- **WHEN** l'appelant associe l'adresse de ce ticket à la fiche
- **THEN** la réponse est celle d'une fiche inexistante (REG-09-S1), sans mention du propriétaire
- **AND** aucune requête n'est envoyée à la forge

### Requirement: REG-12 Réglages réglementaires dans l'IHM
L'IHM DOIT (MUST) afficher aux membres d'un espace ses domaines, leurs règles, leurs experts et les jours de rappel, et permettre à son administrateur de les modifier. Elle DOIT (MUST) ne proposer comme experts que les membres contributeurs ou administrateurs.
Source : porteur, 2026-12-12 ; REG-02 ; REG-07 ; BE-0030. Statut : [EXIGENCE].

#### Scenario: REG-12-S1 Domaine créé
- **GIVEN** un administrateur d'un espace sans domaine
- **WHEN** il crée le domaine « Paie » avec la règle « mot-clé : bulletin de paie » et une experte
- **THEN** le domaine s'affiche avec sa règle et le nom de l'experte

#### Scenario: REG-12-S2 Experts proposés
- **GIVEN** un espace avec un lecteur et un contributeur
- **WHEN** l'administrateur désigne les experts d'un domaine
- **THEN** le contributeur est proposé et le lecteur ne l'est pas

#### Scenario: REG-12-S3 Domaine supprimé
- **WHEN** l'administrateur supprime un domaine
- **THEN** la page demande confirmation en nommant le domaine et dit que ses règles, ses experts et ses rattachements disparaissent

#### Scenario: REG-12-S4 Règle refusée
- **WHEN** le serveur refuse une règle
- **THEN** la page affiche le motif et garde la saisie

### Requirement: REG-13 Fiches et calendrier dans l'IHM
L'IHM DOIT (MUST) lister les fiches d'un espace visibles de la personne et leur calendrier, et permettre à l'expert d'une fiche de la corriger, de la valider, de la rejeter avec un motif, d'en faire avancer le suivi et d'y associer une demande d'évolution. Elle DOIT (MUST) afficher les mentions de source, d'IA et d'avis juridique de la fiche.
Source : porteur, 2026-12-12 ; REG-04 à REG-08 ; REG-11. Statut : [EXIGENCE].

#### Scenario: REG-13-S1 Validation
- **GIVEN** une experte et une fiche en attente de son domaine, avec un résumé
- **WHEN** elle la valide
- **THEN** la fiche s'affiche comme validée
- **AND** les autres membres de l'espace la voient

#### Scenario: REG-13-S2 Membre non expert
- **GIVEN** un membre qui n'est expert d'aucun domaine
- **THEN** il ne voit que les fiches validées, sans commande d'expertise

#### Scenario: REG-13-S3 Résumé à rédiger
- **GIVEN** une fiche sans résumé
- **WHEN** l'experte la valide
- **THEN** la page affiche le motif du refus et laisse la fiche en attente

#### Scenario: REG-13-S4 Date proposée par l'IA
- **GIVEN** une fiche dont la date d'effet vient de l'IA
- **THEN** la date est présentée comme une proposition à confirmer

#### Scenario: REG-13-S5 Calendrier
- **WHEN** un membre ouvre le calendrier
- **THEN** les fiches validées s'affichent dans l'ordre de leur date d'effet, par pages

### Requirement: REG-14 Lien d'un rappel réglementaire
Le lien d'un rappel réglementaire DOIT (MUST) ouvrir la fiche dans l'espace concerné. Le rappel DOIT (MUST) garder l'adresse du texte officiel parmi ses sources.
Source : porteur, 2026-12-13 ; REG-07 ; ALR-09. Statut : [EXIGENCE].

#### Scenario: REG-14-S1 Rappel reçu
- **GIVEN** une fiche validée F de l'espace E, à un jour de rappel de son entrée en vigueur
- **WHEN** le rappel est produit
- **THEN** son lien vaut l'adresse publique suivie de `/#/espaces/E?partie=reglementaire&fiche=F`
- **AND** ses sources portent l'adresse du texte officiel

#### Scenario: REG-14-S2 Rappel ouvert depuis les alertes du poste
- **GIVEN** le rappel de la fiche F de l'espace E, remis sur le canal du poste
- **WHEN** la personne ouvre ce rappel dans « Alertes »
- **THEN** un lien « Ouvrir dans ARGOS » mène à la fiche F, dans l'application affichée

### Requirement: REG-15 Passage à « spécifié » avec une demande d'évolution
Le système NE DOIT PAS (MUST NOT) faire passer un texte à « spécifié » tant qu'aucune demande d'évolution n'est associée à sa fiche ; il DOIT (MUST) refuser la transition par 409 `DEMANDE_EVOLUTION_REQUISE` sans changer l'état.
Source : conception du changement archivé `2026-11-17-suivre-veille-reglementaire` (DC-2) ; REG-06 ; REG-08 ; revue du 2026-12-24. Statut : [EXIGENCE].

#### Scenario: REG-15-S1 Aucune demande associée
- **GIVEN** une fiche validée « impact produit », sans demande d'évolution, et son experte
- **WHEN** l'experte demande la transition vers « spécifié »
- **THEN** la réponse est 409 avec le code `DEMANDE_EVOLUTION_REQUISE`
- **AND** l'état reste « impact produit » et l'historique ne reçoit aucune ligne

#### Scenario: REG-15-S2 Demande associée
- **GIVEN** une fiche validée « impact produit » à laquelle une demande d'évolution est associée
- **WHEN** son experte demande la transition vers « spécifié »
- **THEN** l'état devient « spécifié »
- **AND** la transition est historisée

#### Scenario: REG-15-S3 Membre d'un autre espace
- **GIVEN** une fiche « impact produit » sans demande d'évolution, dans un espace dont l'appelant n'est pas membre
- **WHEN** l'appelant demande la transition vers « spécifié »
- **THEN** la réponse est 404, comme pour une fiche inexistante, et non 409
- **AND** l'état reste « impact produit »

### Requirement: REG-16 Nombre de domaines d'un espace borné
Le système DOIT (MUST) refuser par 400 `DONNEE_INVALIDE` (attribut `code`) la création d'un domaine métier dans un espace qui en compte déjà 100, sans rien enregistrer ; le libellé d'un domaine existant reste modifiable.
Source : décision du porteur du projet, 2026-12-24 ; fiche `veille-reglementaire`, DF-REG-5 (`DOMAINES_MAX`) ; REG-12. Statut : [EXIGENCE].

#### Scenario: REG-16-S1 Centième domaine
- **GIVEN** un espace qui compte 99 domaines et son administrateur
- **WHEN** l'administrateur crée un domaine dont le code est nouveau
- **THEN** le domaine est enregistré et l'espace compte 100 domaines

#### Scenario: REG-16-S2 Cent unième domaine
- **GIVEN** un espace qui compte 100 domaines et son administrateur
- **WHEN** l'administrateur crée un domaine dont le code est nouveau
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `code`
- **AND** l'espace compte toujours 100 domaines

#### Scenario: REG-16-S3 Libellé modifié à la borne
- **GIVEN** un espace qui compte 100 domaines, dont « paie »
- **WHEN** l'administrateur enregistre un nouveau libellé pour « paie »
- **THEN** le libellé est remplacé et l'espace compte toujours 100 domaines

#### Scenario: REG-16-S4 Membre non administrateur
- **GIVEN** un contributeur d'un espace
- **WHEN** il crée un domaine dans cet espace
- **THEN** la réponse est 403 et le refus est journalisé
- **AND** aucun domaine n'est créé

#### Scenario: REG-16-S5 Administrateur d'un autre espace
- **GIVEN** l'espace E et un utilisateur qui n'en est pas membre
- **WHEN** cet utilisateur crée un domaine dans E
- **THEN** la réponse est 404
- **AND** aucun domaine n'est créé dans E

### Requirement: REG-17 Nombre de règles d'un domaine borné
Le système DOIT (MUST) refuser par 400 `DONNEE_INVALIDE` (attribut `regles`) le remplacement des règles d'un domaine par une liste de plus de 200 règles, en conservant les règles en place.
Source : décision du porteur du projet, 2026-12-24 ; fiche `veille-reglementaire`, DF-REG-5 (`REGLES_MAX`) ; REG-12. Statut : [EXIGENCE].

#### Scenario: REG-17-S1 Deux cents règles
- **GIVEN** un domaine d'un espace et son administrateur
- **WHEN** l'administrateur remplace les règles du domaine par 200 règles distinctes
- **THEN** le domaine porte ces 200 règles

#### Scenario: REG-17-S2 Deux cent une règles
- **GIVEN** un domaine qui porte la règle « mot-clé : bulletin de paie »
- **WHEN** l'administrateur remplace ses règles par une liste de 201 règles
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `regles`
- **AND** le domaine porte toujours la seule règle « mot-clé : bulletin de paie »

#### Scenario: REG-17-S3 Administrateur d'un autre espace
- **GIVEN** un domaine de l'espace E et un utilisateur qui n'est pas membre de E
- **WHEN** cet utilisateur remplace les règles du domaine
- **THEN** la réponse est 404
- **AND** les règles du domaine sont inchangées

### Requirement: REG-18 Nombre d'experts d'un domaine borné
Le système DOIT (MUST) refuser par 400 `DONNEE_INVALIDE` (attribut `comptes`) la désignation de plus de 50 comptes comme experts d'un domaine, en conservant les experts en place.
Source : décision du porteur du projet, 2026-12-24 ; fiche `veille-reglementaire`, DF-REG-5 (`EXPERTS_MAX`) ; REG-12 ; BE-0030 (Accepté). Statut : [EXIGENCE].

#### Scenario: REG-18-S1 Cinquante experts
- **GIVEN** un domaine d'un espace qui compte 50 membres contributeurs
- **WHEN** l'administrateur désigne ces 50 comptes comme experts du domaine
- **THEN** le domaine a 50 experts

#### Scenario: REG-18-S2 Cinquante et un comptes
- **GIVEN** un domaine dont l'experte est Inès
- **WHEN** l'administrateur désigne une liste de 51 comptes
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `comptes`
- **AND** Inès reste la seule experte du domaine

#### Scenario: REG-18-S3 Administrateur d'un autre espace
- **GIVEN** un domaine de l'espace E et un utilisateur qui n'est pas membre de E
- **WHEN** cet utilisateur désigne les experts du domaine
- **THEN** la réponse est 404
- **AND** les experts du domaine sont inchangés

### Requirement: REG-19 Jours de rappel bornés
Le système DOIT (MUST) n'accepter comme jours de rappel d'un espace qu'une liste de 1 à 10 valeurs entières comprises entre 0 et 365 ; sinon il DOIT (MUST) répondre 400 `DONNEE_INVALIDE` (attribut `rappelsJours`) et garder les jours en place.
Source : décision du porteur du projet, 2026-12-24 ; contrat de `PUT /api/v1/reglementaire/espaces/{espaceId}/rappels` ; REG-07 ; REG-12. Statut : [EXIGENCE].

#### Scenario: REG-19-S1 Dix valeurs aux bornes
- **GIVEN** un administrateur d'un espace
- **WHEN** il enregistre dix jours de rappel distincts, dont 0 et 365
- **THEN** les dix jours sont enregistrés et rendus du plus lointain au plus proche

#### Scenario: REG-19-S2 Onze valeurs
- **GIVEN** un espace dont les jours de rappel sont 90, 30 et 7
- **WHEN** son administrateur enregistre onze jours de rappel
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `rappelsJours`
- **AND** les jours de rappel restent 90, 30 et 7

#### Scenario: REG-19-S3 Valeur de 366 jours
- **GIVEN** un espace dont les jours de rappel sont 90, 30 et 7
- **WHEN** son administrateur enregistre les jours 45 et 366
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `rappelsJours`
- **AND** les jours de rappel restent 90, 30 et 7

#### Scenario: REG-19-S4 Valeur négative
- **WHEN** l'administrateur d'un espace enregistre le jour -1
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `rappelsJours`
- **AND** les jours de rappel de l'espace sont inchangés

#### Scenario: REG-19-S5 Liste vide
- **WHEN** l'administrateur d'un espace enregistre une liste vide de jours de rappel
- **THEN** la réponse est 400 avec le code `DONNEE_INVALIDE` et l'attribut `rappelsJours`
- **AND** les jours de rappel de l'espace sont inchangés

#### Scenario: REG-19-S6 Membre non administrateur
- **GIVEN** un contributeur d'un espace
- **WHEN** il enregistre le jour de rappel 15
- **THEN** la réponse est 403 et le refus est journalisé
- **AND** les jours de rappel de l'espace sont inchangés

#### Scenario: REG-19-S7 Administrateur d'un autre espace
- **GIVEN** l'espace E et un utilisateur qui n'en est pas membre
- **WHEN** cet utilisateur lit puis enregistre les jours de rappel de E
- **THEN** les deux réponses sont 404
- **AND** les jours de rappel de E sont inchangés

### Requirement: REG-20 Abandon d'un jour de collecte en échec
Le système DOIT (MUST) cesser de reprendre un jour de collecte en échec à son cinquième échec consécutif, ou dès qu'il précède la fenêtre de reprise de 31 jours, jour courant compris ; il DOIT (MUST) alors poursuivre par les jours suivants et laisser l'administrateur plateforme rejouer ce jour.
Source : décision du porteur du projet, 2026-12-24 ; fiche `veille-reglementaire`, DF-REG-4 ; REG-01. Statut : [EXIGENCE].

#### Scenario: REG-20-S1 Quatrième échec
- **GIVEN** un jour dont la lecture des archives a échoué trois fois de suite
- **WHEN** la collecte échoue une quatrième fois sur les archives de ce jour
- **THEN** le jour reste en échec et les jours qui le suivent ne sont pas collectés
- **AND** la collecte suivante reprend ce jour

#### Scenario: REG-20-S2 Cinquième échec
- **GIVEN** un jour dont la lecture des archives a échoué quatre fois de suite
- **WHEN** la collecte échoue une cinquième fois sur les archives de ce jour
- **THEN** le jour est abandonné et les jours qui le suivent sont collectés
- **AND** la collecte suivante ne reprend pas ce jour

#### Scenario: REG-20-S3 Jour en échec à la limite de la fenêtre
- **GIVEN** un jour en échec daté de 30 jours avant le jour courant
- **WHEN** la collecte du jour courant s'exécute
- **THEN** ce jour est repris

#### Scenario: REG-20-S4 Jour en échec sorti de la fenêtre
- **GIVEN** un jour en échec daté de 31 jours avant le jour courant
- **WHEN** la collecte du jour courant s'exécute
- **THEN** ce jour est abandonné sans nouvelle lecture de ses archives
- **AND** la collecte porte sur les jours de la fenêtre

#### Scenario: REG-20-S5 Rejeu d'un jour abandonné
- **GIVEN** un jour abandonné dont les archives sont redevenues lisibles
- **WHEN** l'administrateur plateforme rejoue ce jour
- **THEN** ses textes sont enregistrés et le jour n'est plus abandonné

#### Scenario: REG-20-S6 Rejeu par un autre utilisateur
- **GIVEN** un jour abandonné et un utilisateur qui n'est pas administrateur plateforme
- **WHEN** cet utilisateur demande le rejeu de ce jour
- **THEN** la réponse est 403
- **AND** le jour reste abandonné

### Requirement: REG-21 Liste des fiches bornée, fiches restantes signalées
Le système DOIT (MUST) rendre par `GET /api/v1/reglementaire/fiches` un tableau d'au plus `limite` fiches visibles (de 1 à 200, 50 par défaut), des publications les plus récentes aux plus anciennes, et signaler par l'en-tête de réponse `Argos-Fiches-Restantes: true` que d'autres fiches visibles répondent aux critères ; sinon l'en-tête est absent.
Source : porteur du projet, 2026-12-24 et 2026-12-25 ; ARCH-0059 (Accepté), point 5 ; REG-13. Statut : [EXIGENCE].

#### Scenario: REG-21-S1 Deux cents fiches exactement
- **GIVEN** un membre d'un espace qui compte 200 fiches validées
- **WHEN** il liste les fiches de l'espace avec `limite=200`
- **THEN** la réponse est un tableau des 200 fiches
- **AND** elle ne porte pas l'en-tête `Argos-Fiches-Restantes`

#### Scenario: REG-21-S2 Deux cent une fiches
- **GIVEN** un membre d'un espace qui compte 201 fiches validées
- **WHEN** il liste les fiches de l'espace avec `limite=200`
- **THEN** la réponse est un tableau des 200 fiches aux publications les plus récentes
- **AND** elle porte l'en-tête `Argos-Fiches-Restantes: true`

#### Scenario: REG-21-S3 Limite par défaut
- **GIVEN** un membre d'un espace qui compte 51 fiches validées
- **WHEN** il liste les fiches de l'espace sans paramètre `limite`
- **THEN** la réponse est un tableau de 50 fiches et porte l'en-tête `Argos-Fiches-Restantes: true`

#### Scenario: REG-21-S4 Limite hors bornes
- **WHEN** un membre liste les fiches avec `limite=0`, puis avec `limite=201`
- **THEN** chaque réponse est 400 avec le code `DONNEE_INVALIDE`
- **AND** aucune fiche n'est restituée et l'en-tête `Argos-Fiches-Restantes` est absent

#### Scenario: REG-21-S5 Critères pris en compte
- **GIVEN** un membre d'un espace qui compte 201 fiches validées, dont 10 du domaine « paie »
- **WHEN** il liste les fiches de l'espace avec `domaine=paie` et `limite=200`
- **THEN** la réponse est un tableau des 10 fiches du domaine, sans l'en-tête `Argos-Fiches-Restantes`

#### Scenario: REG-21-S6 Fiches invisibles non signalées
- **GIVEN** un membre non expert d'un espace qui compte 200 fiches validées et une fiche en attente de validation
- **WHEN** il liste les fiches de l'espace avec `limite=200`
- **THEN** la réponse est un tableau des 200 fiches validées, sans l'en-tête `Argos-Fiches-Restantes`

#### Scenario: REG-21-S7 Espace d'un autre utilisateur
- **GIVEN** l'espace E, qui compte 201 fiches validées, et un utilisateur qui n'en est pas membre
- **WHEN** cet utilisateur liste les fiches avec `espace=E`
- **THEN** la réponse est 404, sans fiche ni en-tête `Argos-Fiches-Restantes`

### Requirement: REG-22 Fiches restantes annoncées dans l'IHM
L'IHM DOIT (MUST) annoncer sous la liste des fiches d'un espace que seules les fiches les plus récentes sont affichées et qu'un filtre montre les autres, quand la réponse porte le signalement de REG-21 ; elle NE DOIT PAS (MUST NOT) l'annoncer sans ce signalement.
Source : décision du porteur du projet, 2026-12-24 ; REG-13 ; REG-21. Statut : [EXIGENCE].

#### Scenario: REG-22-S1 Signalement reçu
- **GIVEN** un membre d'un espace qui compte 201 fiches validées
- **WHEN** il ouvre la liste des fiches de l'espace
- **THEN** la page affiche 200 fiches et l'annonce que d'autres fiches existent, atteignables par un filtre

#### Scenario: REG-22-S2 Deux cents fiches sans signalement
- **GIVEN** un membre d'un espace qui compte 200 fiches validées
- **WHEN** il ouvre la liste des fiches de l'espace
- **THEN** la page affiche les 200 fiches
- **AND** elle n'affiche pas l'annonce

#### Scenario: REG-22-S3 Filtre qui ramène toutes les fiches
- **GIVEN** la liste d'un espace de 201 fiches validées, affichée avec l'annonce
- **WHEN** le membre filtre sur un domaine qui compte 10 fiches
- **THEN** la page affiche ces 10 fiches et l'annonce disparaît

### Requirement: REG-23 Relecture des derniers jours du Journal officiel
Le système DOIT (MUST) relire à chaque collecte quotidienne les 3 derniers jours, jour courant compris, en ne téléchargeant que leurs archives non encore lues : une archive publiée après la collecte de son jour est lue à la collecte suivante, tant que ce jour est l'un de ces 3 jours.
Source : décision du porteur du projet, 2026-12-24 ; REG-01 ; réglage `argos.reglementaire.relecture-jours`. Statut : [EXIGENCE].

#### Scenario: REG-23-S1 Archive tardive du troisième jour
- **GIVEN** un jour déjà collecté, daté de 2 jours avant le jour courant, dont une archive est publiée après sa collecte
- **WHEN** la collecte du jour courant s'exécute
- **THEN** l'archive tardive est lue et ses textes sont enregistrés

#### Scenario: REG-23-S2 Archive tardive d'un jour sorti de la relecture
- **GIVEN** un jour déjà collecté, daté de 3 jours avant le jour courant, dont une archive est publiée après sa collecte
- **WHEN** la collecte du jour courant s'exécute, tous les jours intermédiaires étant collectés
- **THEN** l'archive tardive n'est pas téléchargée et aucun de ses textes n'est enregistré

#### Scenario: REG-23-S3 Archive déjà lue
- **GIVEN** un jour de la relecture dont toutes les archives ont été lues
- **WHEN** la collecte du jour courant s'exécute
- **THEN** aucune archive de ce jour n'est téléchargée de nouveau

### Requirement: REG-24 Rattrapage d'un rappel manqué
Le système DOIT (MUST) envoyer, une seule fois, un rappel d'échéance que la tâche n'a pas envoyé le jour prévu lors d'un passage de l'un des 2 jours suivants (3 jours, jour prévu compris) ; au-delà, il NE DOIT PAS (MUST NOT) l'envoyer.
Source : décision du porteur du projet, 2026-12-24 ; REG-07 ; réglage `argos.reglementaire.rappels.rattrapage-jours`. Statut : [EXIGENCE].

#### Scenario: REG-24-S1 Rappel rattrapé le lendemain
- **GIVEN** une fiche validée entrant en vigueur dans 29 jours, dans un espace aux rappels 90, 30 et 7, dont le rappel J-30 n'est pas parti la veille
- **WHEN** la tâche des rappels s'exécute
- **THEN** les experts du domaine reçoivent le rappel, qui annonce 29 jours restants

#### Scenario: REG-24-S2 Dernier jour du rattrapage
- **GIVEN** la même fiche, entrant en vigueur dans 28 jours, dont le rappel J-30 n'est parti ni l'avant-veille ni la veille
- **WHEN** la tâche des rappels s'exécute
- **THEN** les experts du domaine reçoivent le rappel, qui annonce 28 jours restants

#### Scenario: REG-24-S3 Rattrapage dépassé
- **GIVEN** la même fiche, entrant en vigueur dans 27 jours, dont le rappel J-30 n'est jamais parti
- **WHEN** la tâche des rappels s'exécute
- **THEN** aucun rappel n'est envoyé pour cette fiche

#### Scenario: REG-24-S4 Rappel déjà envoyé
- **GIVEN** une fiche dont le rappel J-30 est parti le jour prévu
- **WHEN** la tâche des rappels s'exécute le lendemain, puis le surlendemain
- **THEN** aucun second message n'est envoyé pour ce rappel
