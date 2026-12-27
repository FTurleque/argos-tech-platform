# 12. Glossaire

| Terme | Définition dans ARGOS |
|---|---|
| **ARGOS** | Technology & Project Intelligence Platform |
| **Technology Intelligence** | collecte, qualification et analyse des changements technologiques externes |
| **Project Intelligence** | consolidation factuelle de l’activité, des jalons, releases, pipelines et signaux projet |
| **IntelligenceItem** | [PROPOSITION] nom de modélisation du modèle conceptuel D-05 ([§5.7](05-vue-blocs.md#57-modèle-métier-conceptuel-d-05)), absent du code : élément de veille normalisé provenant d’une source externe ; [EXISTANT] un avis normalisé est enregistré comme `signal` (`signal_version`), une actualité web comme `actualite` ([§4.2](04-strategie-solution.md#42-principes), P2) |
| **ProjectActivity** | [PROPOSITION] nom de modélisation du modèle conceptuel D-05 ([§5.7](05-vue-blocs.md#57-modèle-métier-conceptuel-d-05)), absent du code : activité d’un projet, conservée sous deux formes seulement : les compteurs journaliers (voir « Compteur d’activité ») et les jalons ; aucun événement de forge n’est conservé et les déploiements ne sont pas collectés (capacité `activite-projets`) |
| **Compteur d’activité** | nombre d’événements d’un type (ticket ouvert ou fermé, demande de fusion ouverte ou fusionnée, pipeline, version) pour un projet et un jour ; seule forme conservée de l’activité d’un dépôt, sans identité de personne, supprimée après 13 mois (capacité `activite-projets`) |
| **Avancement d’un jalon** | « fermés sur total » d’un jalon, avec un pourcentage arrondi à l’entier inférieur, affiché seulement quand le total est connu et positif (capacité `activite-projets`) |
| **Fraîcheur** | état de la collecte d’activité d’un projet (`A_JOUR`, `REPORTEE_QUOTA`, `ECHEC`, `JAMAIS_COLLECTE`) et date de dernière mise à jour des indicateurs affichés (capacité `activite-projets`) |
| **ProjectImpact** | [PROPOSITION] nom de modélisation du modèle conceptuel D-05 ([§5.7](05-vue-blocs.md#57-modèle-métier-conceptuel-d-05)), absent du code : relation argumentée entre un `IntelligenceItem` et un projet potentiellement affecté ; [EXISTANT] un impact est enregistré comme `project_impact` ([§4.2](04-strategie-solution.md#42-principes), P2), avec un niveau et un état de traitement (voir « Niveau d'impact » et « État de traitement d'un impact ») |
| **Référentiel des standards** | technologies d’un espace avec leur statut (`ADOPT`, `TRIAL`, `ASSESS`, `HOLD`), version recommandée, responsable, justification et date de revue ; tenu par les administrateurs de l’espace (§8.15) |
| **Radar des sorties** | échéances (sortie, correctif, fin de support) des technologies d’un espace sur 30 jours, 6 mois ou 1 an, issues d’endoflife.date |
| **Rappel d’échéance** | message envoyé aux membres d’un espace, aux jours de rappel de l’espace (J-30, J-7, J0 par défaut), pour une échéance qui touche un de ses projets |
| **Dette de version** | impact d’un projet dont une version de l’inventaire a atteint sa fin de support, avec la version recommandée de l’espace |
| **Suggestion de l'IA** | proposition de statut pour une technologie du référentiel d'un espace (`HOLD` pour une version recommandée arrivée en fin de support), produite par la tâche quotidienne du radar via la passerelle IA et enregistrée `EN_ATTENTE` ; sans effet tant qu'un administrateur de l'espace ne l'accepte pas, au plus une en attente par technologie (RAD-02, RAD-08) |
| **Source** | configuration permettant de collecter une origine de veille |
| **Frontière d'erreur** | point où un traitement parcourt des unités indépendantes (source, projet, espace, produit, texte, message), reçoit un événement d'un autre composant ou répond à un client externe ; l'unité fautive y est journalisée et comptée en échec, les suivantes traitées, puis la première erreur imprévue relancée (§8.5) |
| **Horloge commune** | `java.time.Clock` unique du serveur, au fuseau `argos.alerting.fuseau`, injecté dans chaque bean qui lit l'heure murale et remplacé en test par une horloge réglable (§8.16) |
| **Identifiant de corrélation** | valeur créée par le serveur pour chaque requête HTTP et chaque exécution planifiée, portée par tous les événements de journal correspondants et restituée dans l'en-tête `X-Request-Id` (§8.6) |
| **Projet** | ensemble suivi dans un espace, qui regroupe un ou plusieurs dépôts ; son inventaire est l'union des inventaires de ses dépôts : un composant présent dans plusieurs dépôts n'y figure qu'une fois, avec la liste de ses dépôts ([DÉCISION] du porteur du projet, 2026-11-19, J6 ; exigence INV-10 de la capacité `inventaire-sbom`, [EXIGENCE] ; table `project_repository`, migration V19) |
| **Repository** | dépôt GitHub/GitLab rattaché à un projet ; un projet peut en regrouper plusieurs (J6), dont au plus un **dépôt principal** (celui des colonnes `scm_*` du projet, cible de l'import manuel) ; chaque dépôt garde son dernier import réussi, importé chaque jour depuis sa forge (INV-07, INV-10) |
| **Import manuel** | import de l'inventaire d'un projet demandé par un contributeur ou un administrateur de son espace, par l'API REST ou la vue d'inventaire de l'IHM : envoi d'une SBOM CycloneDX JSON ou de manifestes, qui remplace l'inventaire du dépôt principal (des manifestes sont refusés si cet inventaire provient d'une SBOM, DF-INV-7), ou relance de l'import depuis les dépôts du projet ; mêmes traitements et même verrou par projet que l'import planifié (INV-08, INV-13) |
| **Workspace** | frontière organisationnelle et d’autorisation regroupant ses projets et ses sources web ; les sources d’avis sont globales à l’instance (§5.7) |
| **Espace** | nom de l’IHM et de l’API (`/api/v1/espaces`) pour un workspace ; ses membres y ont un rôle (capacité `comptes-acces`) |
| **Compte** | identité Argos d’une personne, créée à sa première connexion OIDC et reliée au sujet du jeton |
| **Appartenance** | lien entre un compte et un espace, portant le rôle `LECTEUR`, `CONTRIBUTEUR` ou `ADMINISTRATEUR` |
| **Invitation** | proposition, émise par un administrateur d’espace, de rejoindre l’espace avec un rôle ; adressée à un e-mail, valable 14 jours par défaut |
| **Administrateur plateforme** | attribut d’un compte pour l’exploitation et les catalogues, sans accès implicite aux espaces |
| **Espace courant** | espace transmis à PostgreSQL dans chaque transaction (`argos.espace_courant`) pour la RLS |
| **Keycloak** | fournisseur d’identité OIDC open source (Apache-2.0) auto-hébergé, retenu par SEC-0057 (Accepté) |
| **Profil de veille** | type de veille qu’un utilisateur active (`developpeur`, `expert-metier`…) : sources, rubriques, stratégies de rapprochement et garde-fous décrits par un manifeste du catalogue ; cumulable, sans effet sur les droits ; à ne pas confondre avec un rôle (ARCH-0060) |
| **Objet suivi** | valeur qu'un utilisateur suit pour un profil de veille, choisie dans une liste fermée du manifeste (par exemple discipline `arts-visuels`, territoire `occitanie` du profil `artiste`) ; visible de lui seul, sans effet sur les droits |
| **Opportunité** | appel à projets, résidence, aide, information ou événement collecté par une source vérifiée du profil `artiste`, avec ses disciplines, ses territoires et sa date limite (absente : « date à confirmer ») ; restituée par la stratégie discipline + territoire + date limite (capacité `profil-artiste`) |
| **Conditions d'usage** | licence et règles de réutilisation d'une source de profil, vérifiées et enregistrées par l'administrateur plateforme avant toute collecte (ART-05) |
| **Expert métier** | membre CONTRIBUTEUR ou ADMINISTRATEUR d'un espace, désigné par un administrateur pour un domaine métier ; seul à voir, corriger et valider les fiches réglementaires de ce domaine avant leur diffusion (BE-0030, accepté) |
| **Domaine métier** | thème réglementaire propre à un espace (par exemple « Carrière », « Paie »), avec ses règles de rattachement et ses experts |
| **Dictionnaire métier** | règles déterministes d'un espace qui rattachent un texte officiel à un domaine : nature, ministère, préfixe NOR, code modifié, mot-clé du titre ; aucun dictionnaire type n'est fourni |
| **Texte officiel** | texte publié au Journal officiel, collecté dans les archives JORF de la DILA (Licence Ouverte) et enregistré une seule fois par identifiant officiel (`JORFTEXT…`) |
| **NOR** | numéro d'identification normalisé d'un texte officiel ; ses quatre premières lettres désignent le ministère et la direction |
| **Fiche réglementaire** | fiche d'analyse d'un texte officiel pour un espace : résumé, articles modifiés, dates de publication et d'entrée en vigueur, domaines, liens officiels ; en attente de validation, validée ou rejetée par un expert métier ; ne constitue pas un avis juridique |
| **Date à confirmer** | mention affichée quand aucune date d'entrée en vigueur n'est extraite d'un texte officiel |
| **Mise en page** | présentation de l’IHM choisie par l’utilisateur (`classique`, `journal`, `fantaisie`, `gazette`) ; change la forme, jamais le contenu ni les mentions (ARCH-0023) |
| **Alerte** | message immédiat adressé à un utilisateur sur un canal quand un impact exact ou probable, ouvert ou confirmé, satisfait une de ses règles ; une seule par signal, utilisateur et canal (capacité `alertes-digests`) |
| **Alerte annulée** | alerte immédiate encore en attente dont tous les impacts visibles du destinataire ont été écartés ou résolus avant l'envoi : elle n'est ni envoyée ni remise au poste et reste consultable (état `ANNULEE`, exigence ALR-07 de la capacité `alertes-digests`, [EXIGENCE]) |
| **Résumé périodique** | message quotidien ou hebdomadaire listant les éléments non alertés immédiatement ; jamais envoyé vide (en anglais : *digest*) |
| **Vue enregistrée** | recherche nommée d’un utilisateur (mots et filtres), visible de lui seul et rejouée sous ses droits courants ; n’accorde aucun droit (capacité `recherche-veille`) |
| **Horizon** | filtre de recherche retenant les éléments des N derniers jours, d’après leur date de publication, sinon de modification ou de réception (capacité `recherche-veille`) |
| **Canal de diffusion** | moyen d’acheminement d’une alerte ou d’un résumé : `EMAIL` (relais SMTP du Synology) ou `DESKTOP` (client desktop) |
| **Alerte ouverte** | alerte immédiate reçue par le client desktop et pas encore consultée dans l’application ; leur nombre s’affiche dans la zone de notification (capacité `notifications-poste`) |
| **Réglages du poste** | réglages propres à un client desktop, gardés sur le poste : notifications du poste (actives par défaut) et démarrage avec la session (désactivé par défaut) ; sans effet sur les autres canaux |
| **C4** | modèle de visualisation d’architecture par niveaux Context, Container, Component et Code |
| **arc42** | structure de documentation d’architecture en douze sections |
| **ADR** | Architecture Decision Record ; enregistrement versionné d’une décision structurante |
| **OpenAPI** | spécification de description d’API HTTP ; à ne pas confondre avec OpenAI |
| **OpenAI** | fournisseur de services IA ; non retenu comme fournisseur IA initial dans le cadrage actuel |
| **Claude** | famille de modèles d’Anthropic, fournisseur IA d'ADR-0004, remplacé par BE-0029 (modèle local Ollama) |
| **LLM** | Large Language Model |
| **AI Gateway** | composant ARGOS encapsulant appels LLM, prompts, politiques, quotas, validation et audit |
| **Ollama** | serveur de modèles d'IA local (licence MIT) appelé par la passerelle IA (BE-0029, accepté) ; service facultatif du profil `ia` de `compose.yaml` |
| **Quota IA** | nombre maximal d'appels transmis au modèle par jour : 1 000 pour l'instance, 100 par espace, 20 par compte pour ses demandes explicites, paramétrables (IAG-03) ; un appel qui n'a pas pu joindre le modèle est rendu |
| **Structured output** | réponse LLM contrainte/validée selon une structure attendue, idéalement un schéma |
| **RAG** | Retrieval-Augmented Generation ; enrichissement d’un appel LLM par des données retrouvées à la demande |
| **Embedding** | représentation vectorielle utilisée pour similarité/recherche sémantique |
| **pgvector** | extension PostgreSQL pour stocker et rechercher des vecteurs |
| **FTS** | Full-Text Search, recherche plein texte |
| **JSONB** | format JSON binaire/indexable de PostgreSQL |
| **RLS** | Row-Level Security ; contrôle d’accès au niveau des lignes PostgreSQL |
| **Webhook** | appel HTTP poussé par un système externe lors d’un événement |
| **Polling** | interrogation périodique d’une source pour détecter de nouvelles données |
| **Idempotence** | propriété garantissant qu’un même événement rejoué ne produit pas plusieurs effets métier |
| **DLQ** | Dead Letter Queue ; zone de mise à l’écart de messages/traitements en échec |
| **Outbox** | pattern garantissant la cohérence entre transaction métier et publication d’événements |
| **OIDC** | OpenID Connect, protocole d’identité au-dessus d’OAuth 2.0 |
| **PKCE** | Proof Key for Code Exchange (RFC 7636) : le client public prouve, à l’échange du code d’autorisation, qu’il est l’auteur de la demande (vérificateur secret, défi S256) |
| **Interface de bouclage** | adresse locale `127.0.0.1` sur laquelle une application native reçoit le retour d’une autorisation ouverte dans le navigateur du système (RFC 8252 §7.3) ; utilisée par le client desktop (SEC-0057, Accepté) |
| **SAML** | protocole d’échange d’assertions d’identité, courant en entreprise |
| **RBAC** | Role-Based Access Control |
| **SSO** | Single Sign-On |
| **IdP** | Identity Provider |
| **SLO** | Service Level Objective |
| **RPO** | Recovery Point Objective ; perte maximale de données acceptable |
| **RTO** | Recovery Time Objective ; délai maximal visé pour restaurer le service |
| **SBOM** | Software Bill of Materials ; inventaire des composants/dépendances d’un logiciel |
| **SAST** | Static Application Security Testing |
| **DAST** | Dynamic Application Security Testing |
| **CVE** | Common Vulnerabilities and Exposures |
| **Signal de sécurité** | avis de vulnérabilité normalisé, unique par source et identifiant externe, avec sa provenance et l'historique de ses versions (exigences COL-01 à COL-03) |
| **Inventaire** | liste de référence des composants d'un projet, issue de la SBOM CycloneDX de la branche principale ou, à défaut, des manifestes, avec son origine et sa date (INV-01, INV-04) |
| **Composant** | élément d'un inventaire identifié par son PURL et sa version, direct ou transitif (INV-01, INV-02) |
| **Niveau d'impact** | niveau de confiance de la corrélation d'un impact : `exact`, `probable` ou `à vérifier` (COR-02, BE-0058) ; distinct de l'état de traitement ([DÉCISION] du porteur du projet, 2026-11-19, J5) |
| **État de traitement d'un impact** | avancement du traitement d'un impact par l'équipe : `ouvert` (à la création), `confirmé`, `écarté` (avec motif) ou `résolu` ; changé par un membre autorisé de l'espace, ou passé à `résolu` par le système quand un import retire le composant ou le met à jour hors plage ; indépendant du niveau d'impact ([DÉCISION] du porteur du projet, 2026-11-19, J5 ; exigences COR-09 à COR-11 de la capacité `correlation-impact`, [EXIGENCE]) |
| **Abonnement suspendu** | abonnement de veille dont les critères sont conservés mais qui ne produit plus de notification jusqu'à sa réactivation ; distinct d'un abonnement supprimé, qui disparaît avec ses critères et ses retraits ; état `SUSPENDED` dans le code, `ACTIVE` pour un abonnement actif (migration V18) ([DÉCISION] du porteur du projet, 2026-11-19, J7 ; exigences ABO-07 et ABO-08 de la capacité `abonnements-veille`, [EXIGENCE]) |
| **MCP** | Model Context Protocol ; protocole par lequel un assistant IA appelle les outils d'un serveur. Argos expose huit outils en lecture seule, en protocole sans état 2026-07-28 ; les versions antérieures, avec session, restent acceptées (MCP-01 à MCP-07) |
| **Contenu externe** | texte issu d'une source tierce (avis, calendrier, texte officiel), renvoyé par le serveur MCP dans un champ `TexteExterne` marqué `CONTENU_EXTERNE_NON_FIABLE` et tronqué, à part des champs produits par Argos (MCP-05) |
| **Flux d'appareil** | OAuth 2.0 Device Authorization Grant (RFC 8628) : un outil sans navigateur intégré, comme un IDE, obtient un jeton après que l'utilisateur s'est connecté sur une page de vérification (Q-3 du changement `exposer-serveur-mcp`) |
| **Source web** | flux RSS/Atom ou page surveillée, d'un espace (créée par ses administrateurs) ou personnelle, dont l'adresse a passé le contrôle SSRF ; état `ACTIVE` ou `EN_ERREUR` avec le motif du dernier échec (WEB-01 à WEB-03, BE-0028) |
| **Actualité** | élément de veille issu d'une source web : article d'un flux ou changement d'une page surveillée, dédupliqué par empreinte et cité avec toutes ses sources ; son contenu est une citation externe non fiable (WEB-04, WEB-05) |
| **Rapprochement par nom** | association d'une actualité à un projet dont un composant porte le nom de technologie mentionné ; toujours au niveau `à vérifier`, sans impact projet ni alerte (WEB-06) |
| **OTLP** | OpenTelemetry Protocol |
| **POC** | Proof of Concept |
| **MVP** | Minimum Viable Product |

## Termes encore ambigus à préciser

- **progression** : aucun pourcentage global ne doit être utilisé sans définition objective ;
- **risque projet** : doit être défini par règle mesurable et provenance ;
- **source critique** : seuil et règles à définir.

Deux termes ont une définition arrêtée par le porteur du projet (2026-11-19) : **projet** (agrégat d'un ou plusieurs dépôts, J6 : voir « Projet ») et **impact** (niveau de confiance et état de traitement distincts, J5 : voir « Niveau d'impact » et « État de traitement d'un impact »).

## Preuve et maintenance

Le glossaire doit être mis à jour dès qu’un terme métier est introduit dans le code, l’API, un ADR ou un diagramme.
