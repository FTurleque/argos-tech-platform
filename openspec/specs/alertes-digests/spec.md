# alertes-digests Specification

## Purpose
Prévenir chaque utilisateur, sur le bon canal et au bon rythme, des éléments de veille qui le concernent, sans l'inonder d'alertes inutiles. Fiche : [/docs/specifications/alertes-digests.md](/docs/specifications/alertes-digests.md).

## Requirements

### Requirement: ALR-01 Alerte selon les règles de l'utilisateur
Le système DOIT (MUST) émettre une alerte immédiate lorsqu'un élément satisfait une règle d'abonnement de fréquence immédiate de l'utilisateur (type, gravité minimale, projets).
Source : ABO-02 ; BE-0058. Statut : [EXIGENCE].

#### Scenario: ALR-01-S1 Faille critique sur un projet suivi
- **GIVEN** un utilisateur abonné aux failles de gravité élevée de ses projets, en alerte immédiate
- **WHEN** une faille critique touche un de ses projets avec un impact exact
- **THEN** une alerte lui est envoyée sur le canal de la règle

#### Scenario: ALR-01-S2 Gravité insuffisante
- **GIVEN** la même règle
- **WHEN** une faille de gravité faible touche ce projet
- **THEN** aucune alerte immédiate n'est envoyée
- **AND** l'élément figure dans son prochain résumé

### Requirement: ALR-02 Pas d'alerte immédiate sur un impact à vérifier
Le système NE DOIT PAS (MUST NOT) émettre d'alerte immédiate pour un impact de niveau « à vérifier » ; l'élément reste visible dans le fil.
Source : BE-0058 ; porteur du projet, 2026-12-25. Statut : [EXIGENCE].

#### Scenario: ALR-02-S1 Correspondance par nom seulement
- **GIVEN** un article mentionnant une technologie utilisée par un projet de l'utilisateur
- **WHEN** le rapprochement le classe « à vérifier »
- **THEN** aucune alerte immédiate n'est envoyée
- **AND** l'élément apparaît dans le fil de veille

### Requirement: ALR-03 Une alerte par signal, utilisateur et canal
Le système DOIT (MUST) regrouper en une seule alerte, par utilisateur et par canal, un même signal qui satisfait plusieurs règles ou touche plusieurs projets.
Source : porteur du projet, 2026-12-25. Statut : [EXIGENCE].

#### Scenario: ALR-03-S1 Signal touchant trois projets
- **GIVEN** un utilisateur dont trois projets sont touchés par la même faille
- **WHEN** l'alerte est émise
- **THEN** il reçoit une seule alerte qui cite les trois projets

### Requirement: ALR-04 Résumés périodiques
Le système DOIT (MUST) envoyer à chaque utilisateur qui l'a demandé un résumé quotidien ou hebdomadaire des éléments qui ne lui ont pas été alertés immédiatement.
Source : ABO-02 (fréquence) ; arc42 §8.2. Statut : [EXIGENCE].

#### Scenario: ALR-04-S1 Résumé hebdomadaire
- **GIVEN** un utilisateur abonné au résumé hebdomadaire de l'actualité
- **WHEN** l'heure du résumé arrive
- **THEN** il reçoit un résumé listant les éléments de la semaine avec leurs sources

#### Scenario: ALR-04-S2 Rien de nouveau
- **GIVEN** un utilisateur sans aucun élément nouveau depuis son dernier résumé
- **WHEN** l'heure du résumé arrive
- **THEN** aucun résumé ne lui est envoyé

### Requirement: ALR-05 Diffusion sans IA bloquante
Le système DOIT (MUST) envoyer une alerte même lorsque son résumé IA est indisponible, refusé ou au-delà du plafond de coût, en le signalant dans l'alerte.
Source : baseline v2.3 §6 ; QS-10 ; COR-05. Statut : [EXIGENCE].

#### Scenario: ALR-05-S1 Plafond IA atteint
- **GIVEN** le plafond journalier des appels IA, de l'instance ou de l'espace, est atteint
- **WHEN** une faille critique touche un projet suivi
- **THEN** l'alerte est envoyée sans résumé IA
- **AND** elle indique que le résumé n'est pas disponible

#### Scenario: ALR-05-S2 Résumé IA indisponible ou trop lent
- **GIVEN** le modèle est injoignable, ou ne répond pas dans le délai accordé au résumé
- **WHEN** une faille critique touche un projet suivi par une règle immédiate au canal e-mail
- **THEN** l'alerte est envoyée sans résumé IA, l'état de son résumé valant `INDISPONIBLE`
- **AND** l'e-mail indique que le résumé n'est pas disponible

#### Scenario: ALR-05-S3 Résumé IA refusé
- **GIVEN** la passerelle IA refuse la demande de résumé
- **WHEN** une faille critique touche un projet suivi par une règle immédiate au canal e-mail
- **THEN** l'alerte est envoyée sans résumé IA, l'état de son résumé valant `REFUSE`
- **AND** l'e-mail indique que le résumé n'est pas disponible

### Requirement: ALR-06 Canaux de diffusion
Le système DOIT (MUST) diffuser les alertes et résumés par e-mail et vers le client desktop, chaque message contenant un lien vers l'élément et ses sources, sans aucune donnée d'un espace non autorisé.
Source : ARCH-0061 ; ACC-04. Statut : [EXIGENCE].

#### Scenario: ALR-06-S1 Alerte par e-mail
- **GIVEN** une règle dont le canal est l'e-mail
- **WHEN** une alerte est émise
- **THEN** l'e-mail contient le titre, la gravité, les projets autorisés du destinataire, les sources et un lien vers l'élément

#### Scenario: ALR-06-S2 Échec d'envoi
- **GIVEN** le serveur d'e-mails est injoignable
- **WHEN** une alerte doit partir par e-mail
- **THEN** l'envoi est retenté dans la limite d'ALR-13, puis l'alerte passe `EN_ECHEC`
- **AND** l'alerte reste visible dans Argos pour son destinataire

#### Scenario: ALR-06-S3 Alerte mise à disposition du poste
- **GIVEN** une règle immédiate d'`alice` dont le canal est le poste
- **WHEN** une alerte est émise
- **THEN** `GET /api/v1/alertes?canal=desktop&etat=EN_ATTENTE` appelé par `alice` rend cette alerte avec son titre, sa gravité, les projets autorisés d'`alice` et un lien vers l'élément
- **AND** aucun e-mail n'est envoyé à `alice`

#### Scenario: ALR-06-S4 Alerte d'un autre compte
- **GIVEN** une alerte d'`alice` et `jules`, autre compte
- **WHEN** `jules` appelle `GET /api/v1/alertes/{id}` pour cette alerte, puis `GET /api/v1/alertes`
- **THEN** la lecture répond 404 et la liste est vide
- **AND** le refus de la lecture est journalisé (ACC-06)

### Requirement: ALR-07 Aucune alerte pour un impact écarté ou résolu
Le système NE DOIT PAS (MUST NOT) émettre d'alerte immédiate ni citer dans un résumé périodique un impact à l'état `écarté` ou `résolu` (COR-09) ; un impact qui repasse `ouvert` redevient éligible selon ALR-01 à ALR-03.
Source : décision J5 du porteur du projet (2026-11-19) ; COR-09, COR-11 ; décision du porteur du projet, 2026-12-24 (remise d'une alerte annulée). Statut : [EXIGENCE].

#### Scenario: ALR-07-S1 Impact écarté avant l'envoi
- **GIVEN** un impact `exact` qui satisfait une règle d'alerte immédiate de `jules`, en attente d'envoi
- **WHEN** un contributeur écarte l'impact avant l'envoi
- **THEN** aucune alerte n'est envoyée à `jules` pour cet impact

#### Scenario: ALR-07-S2 Résumé sans impact résolu
- **GIVEN** un impact `probable` destiné au résumé quotidien de `jules`, résolu par le système avant l'heure du résumé
- **WHEN** le résumé quotidien est produit
- **THEN** il ne cite pas cet impact
- **AND** aucun résumé n'est envoyé s'il ne reste aucun élément (ALR-04)

#### Scenario: ALR-07-S3 Remise confirmée après l'annulation
- **GIVEN** une alerte immédiate du canal du poste de `jules`, lue par son poste, puis passée `ANNULEE` parce que son seul impact a été écarté
- **WHEN** le poste de `jules` confirme sa remise par `POST /api/v1/alertes/{id}/remise`
- **THEN** la réponse est 200 et rend l'alerte à l'état `ANNULEE`, sans date d'envoi
- **AND** l'alerte reste `ANNULEE`

#### Scenario: ALR-07-S4 Impact rouvert
- **GIVEN** une alerte immédiate de `jules` passée `ANNULEE` parce que son seul impact a été écarté
- **WHEN** un contributeur rouvre l'impact, puis que le signal est de nouveau corrélé
- **THEN** la même alerte repasse `EN_ATTENTE`
- **AND** `jules` n'a toujours qu'une alerte immédiate pour ce signal et ce canal (ALR-03)

### Requirement: ALR-08 E-mail seulement vers une adresse vérifiée
Le système DOIT (MUST) n'envoyer d'alerte, de résumé ou de rappel par e-mail qu'à l'adresse que le fournisseur d'identité déclare vérifiée pour le compte, tenue à jour à chaque connexion ; sans adresse vérifiée connue, il NE DOIT PAS (MUST NOT) envoyer d'e-mail et laisse l'élément visible dans Argos et sur le poste.
Source : AUD-SEC-04 (/docs/project/audits/2026-11-21/findings.md) ; ALR-06 ; SEC-0057 (Accepté) ; comptes existants : décision du porteur, 2026-11-24. Statut : [EXIGENCE].

#### Scenario: ALR-08-S1 Adresse non vérifiée
- **GIVEN** un compte dont le jeton porte une adresse e-mail que le fournisseur ne déclare pas vérifiée
- **AND** une règle d'alerte de ce compte au canal e-mail
- **WHEN** une alerte, un résumé ou un rappel réglementaire doit lui être diffusé
- **THEN** aucun e-mail n'est envoyé, ni à cette adresse ni à une autre
- **AND** l'élément reste visible dans Argos et sur le client desktop

#### Scenario: ALR-08-S2 Adresse vérifiée
- **GIVEN** un compte dont l'adresse e-mail est déclarée vérifiée par le fournisseur
- **WHEN** une alerte au canal e-mail lui est diffusée
- **THEN** l'e-mail est envoyé à cette adresse vérifiée

#### Scenario: ALR-08-S3 Adresse vérifiée modifiée chez le fournisseur
- **GIVEN** un compte existant dont l'adresse vérifiée a changé chez le fournisseur
- **WHEN** l'utilisateur se reconnecte puis qu'une alerte au canal e-mail lui est diffusée
- **THEN** l'e-mail est envoyé à la nouvelle adresse vérifiée
- **AND** plus aucun e-mail ne part vers l'ancienne adresse

#### Scenario: ALR-08-S4 Compte sans adresse vérifiée connue avant sa reconnexion
- **GIVEN** un compte dont aucune adresse vérifiée n'est connue (adresse enregistrée effacée, compte non reconnecté depuis)
- **WHEN** une alerte au canal e-mail doit lui être diffusée avant sa prochaine connexion
- **THEN** aucun e-mail n'est envoyé
- **AND** après sa reconnexion avec un jeton qui déclare son adresse vérifiée, les e-mails suivants partent à cette adresse

### Requirement: ALR-09 Liens des alertes vers des vues de l'IHM
Le système DOIT (MUST) construire chaque lien d'une alerte, d'un résumé ou d'un rappel depuis l'adresse publique de la plateforme, vers une vue que l'IHM sert : signal, radar de l'espace, opportunité ou fiche réglementaire. Seule exception : le rappel d'une opportunité DOIT (MUST) viser l'adresse officielle de l'appel quand elle est connue (ART-04).
Source : AUD-ARC-22 ; ALR-06 ; SEC-0057 ; REG-14 ; porteur, 2026-12-13 et 2026-12-27. Statut : [EXIGENCE].

#### Scenario: ALR-09-S1 Lien d'un signal
- **GIVEN** l'adresse publique `https://argos.example` et une alerte sur le signal S
- **WHEN** l'alerte est produite
- **THEN** le lien de son élément vaut `https://argos.example/#/signaux/S`
- **AND** ouvert dans l'IHM, il affiche la vue du signal S après connexion

#### Scenario: ALR-09-S2 Liens du radar et des opportunités
- **GIVEN** la même adresse publique
- **WHEN** un rappel du radar de l'espace E ou le rappel d'une opportunité O sans adresse officielle est produit
- **THEN** le lien vaut `https://argos.example/#/espaces/E/radar` ou `https://argos.example/#/profils/artiste/opportunites/O`

#### Scenario: ALR-09-S3 Gabarits couverts par l'IHM
- **GIVEN** les gabarits de lien produits par le serveur
- **WHEN** la suite de tests de l'IHM s'exécute
- **THEN** chaque gabarit correspond à une route déclarée de l'IHM, sinon la suite échoue

#### Scenario: ALR-09-S4 Lien d'une fiche réglementaire
- **GIVEN** la même adresse publique
- **WHEN** le rappel de la fiche réglementaire F de l'espace E est produit
- **THEN** le lien vaut `https://argos.example/#/espaces/E?partie=reglementaire&fiche=F` (REG-14-S1)

#### Scenario: ALR-09-S5 Adresse publique terminée par une barre oblique
- **GIVEN** l'adresse publique `https://argos.example/` et une alerte sur le signal S
- **WHEN** l'alerte est produite
- **THEN** le lien de son élément vaut `https://argos.example/#/signaux/S`, sans barre oblique doublée

#### Scenario: ALR-09-S6 Rappel d'une opportunité dont l'adresse officielle est connue
- **GIVEN** une opportunité collectée avec l'adresse `https://www.culture.gouv.fr/AAP-J7`
- **WHEN** le rappel de sa date limite est produit
- **THEN** le lien de son élément vaut `https://www.culture.gouv.fr/AAP-J7`

### Requirement: ALR-10 Évaluation des alertes en un nombre fixe de requêtes
Le système DOIT (MUST) évaluer les règles d'alerte des impacts publiés d'un signal en un nombre de requêtes indépendant du nombre de membres des espaces touchés et de leurs canaux, et DOIT (MUST) laisser la diffusion des alertes créées à la tâche planifiée d'envoi, sans changer les alertes ni les résumés produits (ALR-01 à ALR-08).
Source : AUD-PER-04 ; critère de sortie du sprint 10 ; décision du porteur du projet (2026-11-26, lecture technique filtrée par appartenance). Statut : [EXIGENCE].

#### Scenario: ALR-10-S1 Nombre de requêtes constant
- **GIVEN** deux espaces touchés par un signal, l'un de 2 membres, l'autre de 11 membres, chacun avec des abonnements immédiats et périodiques sur deux canaux
- **WHEN** les règles sont évaluées pour chaque espace
- **THEN** les deux évaluations exécutent le même nombre de requêtes

#### Scenario: ALR-10-S2 Diffusion par la tâche d'envoi
- **GIVEN** une alerte immédiate créée par l'évaluation d'un signal
- **WHEN** l'évaluation se termine
- **THEN** l'alerte est enregistrée en attente d'envoi
- **AND** elle est diffusée au passage suivant de la tâche planifiée d'envoi

#### Scenario: ALR-10-S3 Contenu limité aux espaces du destinataire
- **GIVEN** un signal qui touche un projet d'un espace A et un projet d'un espace B, et un destinataire membre de A seulement
- **WHEN** son alerte est créée
- **THEN** elle ne cite que le projet de l'espace A

### Requirement: ALR-11 Alertes et résumés des profils actifs
Le système NE DOIT PAS (MUST NOT) produire d'alerte immédiate ni d'élément de résumé au titre d'un abonnement `PERSONAL` dont le profil est inactif pour son propriétaire (PRF-01) ; réactiver le profil DOIT (MUST) les rétablir pour les signaux suivants. Un abonnement `TEAM` n'est pas concerné.
Source : ARCH-0060 (Accepté) ; ABO-14, ABO-15 ; porteur du projet, 2026-12-22. Statut : [EXIGENCE].

#### Scenario: ALR-11-S1 Alerte immédiate
- **GIVEN** un abonnement `PERSONAL` immédiat de `jules` rattaché à `developpeur`, profil qu'il a désactivé
- **WHEN** un signal qui satisfait cet abonnement est corrélé
- **THEN** `jules` ne reçoit aucune alerte ni mention dans un résumé au titre de cet abonnement

#### Scenario: ALR-11-S2 Résumé
- **GIVEN** un abonnement `PERSONAL` quotidien de `jules` rattaché à un profil qu'il a désactivé
- **WHEN** un signal qui satisfait cet abonnement est corrélé, puis que l'heure du résumé arrive
- **THEN** aucun résumé ne cite ce signal au titre de cet abonnement

#### Scenario: ALR-11-S3 Réactivation du profil
- **GIVEN** un abonnement `PERSONAL` immédiat de `jules`, dont le profil est désactivé pendant qu'un premier signal est corrélé
- **WHEN** `jules` réactive le profil, puis qu'un second signal qui satisfait l'abonnement est corrélé
- **THEN** l'abonnement est conservé et une alerte est produite pour le second signal
- **AND** aucune ne l'est pour le premier

#### Scenario: ALR-11-S4 Abonnement d'équipe
- **GIVEN** un abonnement `TEAM` immédiat de l'espace de `jules`, qui a désactivé le profil `developpeur`
- **WHEN** un signal qui satisfait cet abonnement est corrélé
- **THEN** `jules` reçoit l'alerte

#### Scenario: ALR-11-S5 Aucun profil enregistré
- **GIVEN** un compte sans choix de profil enregistré, auquel les profils par défaut de la plateforme s'appliquent
- **WHEN** un signal satisfait son abonnement `PERSONAL` rattaché à un profil par défaut
- **THEN** l'alerte est produite

### Requirement: ALR-12 Élément en attente d'un profil désactivé
À la composition d'un résumé, le système DOIT (MUST) retirer un élément en attente que retient un abonnement `PERSONAL` dont le profil est inactif et qu'aucun abonnement applicable de même canal et de même fréquence ne retient.
Source : ARCH-0060 (Accepté) ; ALR-04, ALR-11 ; porteur du projet, 2026-12-22. Statut : [EXIGENCE].

#### Scenario: ALR-12-S1 Profil désactivé avant l'heure du résumé
- **GIVEN** un élément en attente du résumé hebdomadaire de `jules`, retenu par le seul abonnement rattaché à `developpeur`
- **WHEN** `jules` désactive `developpeur`, puis que l'heure du résumé arrive
- **THEN** l'élément est retiré et aucun résumé n'est envoyé s'il n'en reste aucun (ALR-04)

#### Scenario: ALR-12-S2 Élément retenu aussi par un profil actif
- **GIVEN** un élément en attente retenu par deux abonnements hebdomadaires de même canal, rattachés à `developpeur` et à `expert-metier`
- **WHEN** `jules` désactive `developpeur`, puis que l'heure du résumé arrive
- **THEN** le résumé cite l'élément

### Requirement: ALR-13 Nombre de tentatives d'envoi borné
Le système DOIT (MUST) tenter au plus 5 fois l'envoi par e-mail d'un message (alerte, résumé, rappel ou annonce) : à l'échec de la cinquième tentative, le message passe à l'état `EN_ECHEC`, n'est plus retenté et reste consultable par son destinataire.
Source : décision du porteur du projet, 2026-12-24 (limite validée à sa valeur) ; ALR-06 ; `argos.alerting.envoi.tentatives-max`. Statut : [EXIGENCE].

#### Scenario: ALR-13-S1 Quatrième tentative en échec
- **GIVEN** une alerte au canal e-mail d'`alice`, à l'état `EN_ATTENTE`, dont trois tentatives ont échoué parce que le relais est injoignable
- **WHEN** la quatrième tentative échoue pour la même raison
- **THEN** l'alerte reste `EN_ATTENTE` avec quatre tentatives comptées
- **AND** une cinquième tentative est programmée

#### Scenario: ALR-13-S2 Cinquième tentative en échec
- **GIVEN** la même alerte, dont quatre tentatives ont échoué
- **WHEN** la cinquième tentative échoue
- **THEN** l'alerte passe `EN_ECHEC` avec cinq tentatives comptées et sans nouvelle échéance
- **AND** `GET /api/v1/alertes` appelé par `alice` la rend à l'état `EN_ECHEC`

#### Scenario: ALR-13-S3 Aucune sixième tentative
- **GIVEN** la même alerte, passée `EN_ECHEC` après cinq tentatives
- **WHEN** la tâche d'envoi repasse, un jour plus tard, le relais étant de nouveau joignable
- **THEN** aucune tentative n'est faite et aucun e-mail n'est envoyé
- **AND** l'alerte reste `EN_ECHEC` avec cinq tentatives comptées

### Requirement: ALR-14 Délai entre deux tentatives d'envoi
Après une tentative d'envoi en échec passager, le système NE DOIT PAS (MUST NOT) retenter l'envoi avant un délai compté depuis le passage de la tâche d'envoi où elle a échoué : 1 minute après le premier échec, 2 après le deuxième, 4 après le troisième, 8 après le quatrième.
Source : décision du porteur du projet, 2026-12-24 (délais validés à leur valeur) ; ALR-13 ; `EnvoiAlertes#delai`, `argos.alerting.envoi.delai-initial`. Statut : [EXIGENCE].

#### Scenario: ALR-14-S1 Échéance exacte après le premier échec
- **GIVEN** une alerte au canal e-mail dont la première tentative a échoué au passage de la tâche d'envoi de l'instant T, le relais étant injoignable
- **WHEN** la tâche d'envoi passe à T + 1 minute
- **THEN** la deuxième tentative est faite

#### Scenario: ALR-14-S2 Passage avant l'échéance
- **GIVEN** la même alerte, après l'échec de sa première tentative à l'instant T
- **WHEN** la tâche d'envoi passe à T + 59 secondes
- **THEN** aucune tentative n'est faite
- **AND** l'alerte reste `EN_ATTENTE` avec une tentative comptée

#### Scenario: ALR-14-S3 Délai doublé à chaque échec
- **GIVEN** une alerte au canal e-mail dont la tentative de rang 2, 3 puis 4 échoue au passage de l'instant T
- **WHEN** la tâche d'envoi passe une seconde avant T + 2, 4 puis 8 minutes, puis à cet instant exact
- **THEN** aucune tentative n'est faite au premier passage
- **AND** la tentative suivante est faite au second

### Requirement: ALR-15 Confirmation de remise par le poste
Le système DOIT (MUST) marquer `ENVOYEE` une alerte du canal du poste à l'état `EN_ATTENTE` dont le destinataire confirme la remise (`POST /api/v1/alertes/{id}/remise`) ; dans tout autre état, il la rend inchangée. Il DOIT (MUST) refuser sans rien modifier la confirmation d'une alerte d'un autre canal (409, `CANAL_NON_DESKTOP`) ou d'un autre compte (404).
Source : décision du porteur du projet, 2026-12-24 ; ALR-06 ; ACC-06. Statut : [EXIGENCE].

#### Scenario: ALR-15-S1 Remise confirmée
- **GIVEN** une alerte du canal du poste d'`alice`, à l'état `EN_ATTENTE`
- **WHEN** `alice` appelle `POST /api/v1/alertes/{id}/remise`
- **THEN** la réponse est 200 et rend l'alerte à l'état `ENVOYEE`, avec sa date d'envoi
- **AND** l'alerte ne figure plus parmi ses alertes `EN_ATTENTE` du canal du poste

#### Scenario: ALR-15-S2 Remise confirmée une seconde fois
- **GIVEN** la même alerte, déjà `ENVOYEE` par une première confirmation
- **WHEN** `alice` confirme de nouveau sa remise
- **THEN** la réponse est 200 et rend l'alerte à l'état `ENVOYEE`
- **AND** sa date d'envoi est celle de la première confirmation

#### Scenario: ALR-15-S3 Alerte du canal e-mail
- **GIVEN** une alerte du canal e-mail d'`alice`
- **WHEN** `alice` appelle `POST /api/v1/alertes/{id}/remise`
- **THEN** la réponse est 409 avec le code `CANAL_NON_DESKTOP`
- **AND** l'état de l'alerte est inchangé

#### Scenario: ALR-15-S4 Alerte d'un autre compte
- **GIVEN** une alerte du canal du poste d'`alice`, à l'état `EN_ATTENTE`, et `jules`, autre compte
- **WHEN** `jules` appelle `POST /api/v1/alertes/{id}/remise`
- **THEN** la réponse est 404 et le refus est journalisé (ACC-06)
- **AND** l'alerte d'`alice` reste `EN_ATTENTE`
