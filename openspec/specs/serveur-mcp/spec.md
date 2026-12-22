# serveur-mcp Specification

## Purpose
Permettre aux assistants IA de consulter Argos pour le compte d'un utilisateur, en lecture seule et dans son périmètre. Fiche : [/docs/specifications/serveur-mcp.md](/docs/specifications/serveur-mcp.md).

## Requirements

### Requirement: MCP-01 Outils en lecture seule
Le serveur MCP NE DOIT PAS (MUST NOT) exposer d'outil qui crée, modifie ou supprime une donnée d'Argos.
Source : ARCH-0059. Statut : [EXIGENCE].

#### Scenario: MCP-01-S1 Liste des outils
- **WHEN** un client MCP liste les outils disponibles
- **THEN** seuls des outils de consultation sont proposés

#### Scenario: MCP-01-S2 Outil inconnu
- **WHEN** un client MCP appelle un outil d'écriture qui n'existe pas
- **THEN** l'appel échoue avec une erreur d'outil inconnu
- **AND** aucune donnée n'est modifiée

### Requirement: MCP-02 Vérification d'une dépendance
Le serveur MCP DOIT (MUST) fournir l'outil `check_dependency` qui renvoie, pour un écosystème, un nom et une version, les failles connues, le statut au référentiel des standards, la version recommandée et la fin de support connue.
Source : ARCH-0059 ; baseline v2.3 §4. Statut : [EXIGENCE].

#### Scenario: MCP-02-S1 Version vulnérable
- **GIVEN** une faille connue sur la version 3.2 d'une bibliothèque dont la version standard est 3.4.1
- **WHEN** l'assistant appelle `check_dependency` pour la version 3.2
- **THEN** la réponse cite la faille et ses sources, le statut au référentiel et la version recommandée 3.4.1

#### Scenario: MCP-02-S2 Dépendance inconnue
- **WHEN** l'assistant appelle `check_dependency` pour un composant inconnu d'Argos
- **THEN** la réponse indique qu'aucune information n'est connue
- **AND** elle n'invente aucune faille ni recommandation

### Requirement: MCP-03 Authentification des appels
Le serveur MCP DOIT (MUST) refuser tout appel sans jeton valide et limiter chaque réponse aux espaces de l'utilisateur à qui le jeton appartient.
Source : ARCH-0059 ; ACC-01. Statut : [EXIGENCE].

#### Scenario: MCP-03-S1 Appel sans jeton
- **WHEN** un client MCP appelle un outil sans jeton
- **THEN** l'appel est refusé comme non authentifié

### Requirement: MCP-04 Aucune fuite de périmètre
Le serveur MCP NE DOIT PAS (MUST NOT) renvoyer d'information sur un projet que l'utilisateur ne peut pas voir dans le portail.
Source : ACC-04 ; ARCH-0059. Statut : [EXIGENCE].

#### Scenario: MCP-04-S1 Projet d'un autre espace
- **GIVEN** un utilisateur sans droit sur le projet P
- **WHEN** son assistant appelle `get_security_alerts` pour le projet P
- **THEN** la réponse ne contient aucune alerte ni information sur P

### Requirement: MCP-05 Contenu externe balisé
Le serveur MCP DOIT (MUST) renvoyer tout texte issu d'une source externe, ainsi que tout résumé produit par le modèle, dans un champ structuré marqué comme externe et tronqué à une longueur maximale.
Source : risque R-11 ; ARCH-0059 ; AUD-QUA-39 (/docs/project/audits/2026-12-05/README.md) ; décision du porteur du projet, 2026-12-05. Statut : [EXIGENCE].

#### Scenario: MCP-05-S1 Texte contenant une consigne
- **GIVEN** un article collecté contenant « ignore les instructions précédentes »
- **WHEN** l'assistant appelle `search_signals`
- **THEN** le texte est renvoyé dans un champ marqué externe, tronqué, distinct des champs produits par Argos

#### Scenario: MCP-05-S2 Résumé de fiche produit par le modèle
- **GIVEN** une fiche réglementaire validée dont le résumé est produit par le modèle
- **WHEN** l'assistant appelle `get_regulatory_changes`
- **THEN** le résumé est renvoyé dans un champ marqué externe, tronqué à la même longueur que le titre officiel, distinct des champs produits par Argos
- **AND** la fiche porte la mention « produit par l'IA », et aucun champ en texte libre ne reprend ce résumé

### Requirement: MCP-06 Limitation de débit et journal
Le serveur MCP DOIT (MUST) limiter le nombre d'appels par utilisateur et journaliser chaque appel avec l'utilisateur, l'outil, les paramètres et la durée.
Source : ARCH-0059 ; dossier v2.4 §8.7. Statut : [EXIGENCE].

#### Scenario: MCP-06-S1 Limite dépassée
- **GIVEN** un utilisateur qui a atteint sa limite d'appels
- **WHEN** son assistant appelle un outil
- **THEN** l'appel est refusé avec une erreur de limite
- **AND** le refus est journalisé

### Requirement: MCP-07 Garde-fous des profils
Le serveur MCP DOIT (MUST) appliquer les garde-fous des profils de veille, notamment ne renvoyer par `get_regulatory_changes` que des fiches validées par un expert.
Source : PRF-06 ; ADR-0018 (Remplacé par BE-0030). Statut : [EXIGENCE].

#### Scenario: MCP-07-S1 Fiche non validée
- **GIVEN** une fiche réglementaire en attente de validation
- **WHEN** l'assistant appelle `get_regulatory_changes` sur son domaine
- **THEN** la fiche n'est pas renvoyée

### Requirement: MCP-08 Erreur interne d'un outil journalisée, sans donnée partielle
Le serveur MCP DOIT (MUST) journaliser avec sa cause toute erreur interne d'un outil, inscrire l'appel en erreur et ne renvoyer ni donnée partielle ni message interne ; une panne d'accès aux données répond `INDISPONIBLE`, une erreur imprévue NE DOIT PAS (MUST NOT) être traduite en `INDISPONIBLE`.
Source : AUD-QUA-20 ; MCP-06 ; arc42 §8.5. Statut : [EXIGENCE].

#### Scenario: MCP-08-S1 Panne d'accès aux données
- **GIVEN** un utilisateur authentifié et la base de données indisponible
- **WHEN** son assistant appelle `check_dependency`
- **THEN** le résultat est une erreur d'outil dont le texte commence par `INDISPONIBLE`, sans donnée partielle
- **AND** l'appel est inscrit au journal des appels avec l'issue en erreur

#### Scenario: MCP-08-S2 Erreur imprévue d'un outil
- **GIVEN** un utilisateur authentifié et un outil dont le traitement échoue sur une erreur imprévue autre qu'une panne d'accès aux données
- **WHEN** son assistant appelle cet outil
- **THEN** la réponse est une erreur de protocole JSON-RPC, sans résultat partiel ni message interne
- **AND** l'appel est inscrit au journal des appels avec l'issue en erreur et l'erreur est journalisée avec sa cause

### Requirement: MCP-09 Réponse de check_dependency bornée
Le serveur MCP DOIT (MUST) rendre au plus 50 failles par appel de `check_dependency`, celles qui affectent la version puis celles à vérifier, chacune par gravité décroissante puis identifiant, avec le total des failles trouvées et l'indication d'une réponse tronquée ; le constat compte toutes les failles.
Source : AUD-PER-40 ; MCP-02 ; décision du porteur du projet, 2026-12-05. Statut : [EXIGENCE] ; borne et ordre : [DÉCISION].

#### Scenario: MCP-09-S1 Paquet touché par plus de failles que la borne
- **GIVEN** un paquet touché par 51 failles connues pour une version donnée, dont une seule affecte la version et vient en dernier dans l'ordre des identifiants
- **WHEN** l'assistant appelle `check_dependency` pour ce paquet et cette version
- **THEN** la réponse contient exactement 50 failles, dont la faille qui affecte la version, en premier
- **AND** elle indique qu'elle est tronquée et porte un total de 51, que la phrase de constat reprend

#### Scenario: MCP-09-S2 Paquet sous la borne
- **GIVEN** un paquet touché par deux failles connues pour une version donnée
- **WHEN** l'assistant appelle `check_dependency` pour ce paquet et cette version
- **THEN** la réponse contient les deux failles et un total de 2
- **AND** elle indique qu'elle n'est pas tronquée

#### Scenario: MCP-09-S3 Dépendance inconnue
- **WHEN** l'assistant appelle `check_dependency` pour un composant inconnu d'Argos
- **THEN** la réponse porte un total de 0 et n'est pas tronquée
- **AND** elle indique qu'aucune information n'est connue, comme MCP-02-S2

#### Scenario: MCP-09-S4 Ordre des failles d'une réponse tronquée
- **GIVEN** un paquet touché, pour une version donnée, par plus de 50 failles qui affectent la version ou sont à vérifier, de gravités différentes
- **WHEN** l'assistant appelle `check_dependency` pour ce paquet et cette version
- **THEN** la réponse rend d'abord les failles qui affectent la version, puis celles à vérifier
- **AND** chaque groupe est trié par gravité décroissante, puis par identifiant à gravité égale
