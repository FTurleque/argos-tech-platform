# 5. Vue des blocs

Cette section décrit les niveaux **C4 Container** puis **C4 Component**. La stack est fixée par GEN-0019 : Java 17 minimum, Quarkus, Vue.js 3 et PostgreSQL.

## 5.1 C4 Container

```mermaid
flowchart TB
    USER["«Person»<br/>Utilisateur"]

    subgraph ARGOS["«Software System» ARGOS"]
        WEB["«Container»<br/>IHM Vue.js 3"]
        DESK["«Container»<br/>Client desktop Electron"]
        BACK["«Container»<br/>Serveur Quarkus"]
        DB["«database»<br/>PostgreSQL"]
    end

    IDP["«Software System»<br/>Keycloak"]
    EXT["«Software System»<br/>Sources externes"]
    AI["«Software System»<br/>Ollama, facultatif"]

    USER -->|HTTPS| WEB
    USER -->|poste de travail| DESK
    WEB -->|REST| BACK
    DESK -->|REST| BACK
    WEB -->|OIDC, PKCE| IDP
    DESK -->|OIDC, navigateur du système| IDP
    BACK -->|valide les jetons| IDP
    BACK -->|SQL| DB
    BACK -->|HTTPS| EXT
    BACK -->|HTTP, ai-gateway| AI
```

### Vue.js 3 SPA

- navigation, tableaux de bord, recherche et préférences ;
- socle de veille d’équipe + veille personnelle ;
- aucune logique métier critique dans l’IHM ;
- session OIDC (exigences ACC-07 à ACC-10 de la capacité [`comptes-acces`](../../specifications/comptes-acces.md), livrées ; SEC-0057, Accepté) : code d’autorisation + PKCE S256 auprès de Keycloak, jetons en mémoire seulement, jeton porteur joint aux appels de `/api/v1` sauf l’identité du serveur ; trois vues sont publiques (« À propos », « Connexion » à `/connexion` et « Compte non créé » à `/compte-non-cree`, ACC-07 ; `argos-ui/src/router.ts`) ; toute autre vue exige une session.

#### D-30 — Couches de l'IHM

```mermaid
flowchart TB
    APP["«Component»<br/>App.vue, router.ts<br/>cadre et adresses"]
    VIEWS["«Component» views/<br/>écrans"]
    MEP["«Component» mises-en-page/<br/>quatre présentations"]
    CONTENU["«Component» contenu/<br/>modèles de vue"]
    SESSION["«Component» session/<br/>OIDC et garde"]
    API["«Component» api/<br/>appelerApi"]
    PF["«Component» platform.ts<br/>capacités du poste"]
    SRV["«Container»<br/>Serveur Quarkus"]
    KC["«Software System»<br/>Keycloak"]
    PONT["«interface»<br/>window.argosDesktop"]

    APP -->|ouvre| VIEWS
    APP -->|garde les adresses| SESSION
    VIEWS -->|modèle de vue| MEP
    VIEWS -->|prépare| CONTENU
    VIEWS -->|appelle| API
    CONTENU -->|appelle| API
    CONTENU -->|modèle, composants partagés| MEP
    SESSION -->|vérifie le compte| API
    APP --> PF
    PF -->|si présent| PONT
    SESSION -->|connexion du desktop| PONT
    API -->|REST, jeton porteur| SRV
    SESSION -->|OIDC, jetons| KC
```

Une flèche est un import ou un appel. Une mise en page ne connaît que son modèle (`mises-en-page/modele.ts`) et le composant des mentions obligatoires : elle n'appelle jamais l'API (`argos-ui/tests/architecture.test.mjs`). Le diagramme trace les liens principaux ; `api/client.ts` (adresse du serveur) et `theme.ts` (thème) lisent aussi le pont ; marche à suivre : [guide du développeur](../../developer/ihm-et-desktop.md).

### Client desktop Electron (ARCH-0061)

- même build Vue.js 3 que la SPA, servi par un protocole interne (`app://argos`) ;
- adresse du serveur et émetteur OIDC résolus par le processus principal (variable du poste, emballage, réglage conservé, défaut) et fournis à l'IHM par le pont (`window.argosDesktop.serveur`, lecture seule) : la même valeur sert aux appels de l'IHM et à la CSP ; aucune adresse n'est fixée au build de l'IHM du desktop (NOT-07, [ARCH-0061](../adr/ARCH-0061-client-desktop-electron.md)) ;
- nouvelle version cherchée au démarrage (Windows, Linux) et annoncée par une notification qui ouvre la page de sa release, sans téléchargement ni installation (NOT-08, [ARCH-0061](../adr/ARCH-0061-client-desktop-electron.md)) ;
- notifications natives et icône de zone de notification ;
- permissions : seule `notifications` est accordée à la page, en demande comme en vérification d'état, par la même règle ; le binaire publié a les fusibles Electron `RunAsNode`, `EnableNodeOptionsEnvironmentVariable` et `EnableNodeCliInspectArguments` désactivés, donc ignore `ELECTRON_RUN_AS_NODE`, `NODE_OPTIONS`, `NODE_EXTRA_CA_CERTS` et `--inspect` (NOT-11, [ARCH-0061](../adr/ARCH-0061-client-desktop-electron.md)) ;
- ni base de données ni serveur embarqué : client de l’API REST uniquement ;
- alertes du poste (capacité [`notifications-poste`](../../specifications/notifications-poste.md)) : la couche contenu de l’IHM lit les alertes `DESKTOP` en attente et confirme leur remise ; le processus principal affiche la notification (titre, gravité, nombre de projets), tient le compteur d’alertes ouvertes de la zone de notification et les réglages du poste (notifications du poste, démarrage avec la session désactivé par défaut) ; il n’appelle pas l’API ;
- fenêtre fermée, l’application reste dans la zone de notification ; quittée, plus rien ne tourne (aucun service en arrière-plan) ;
- connexion OIDC (SEC-0057, Accepté) : l’autorisation s’ouvre dans le navigateur du système ; le processus principal écoute le retour sur `127.0.0.1` (port éphémère, RFC 8252) et le rend à l’IHM, qui échange le code ; la CSP n’ajoute que l’origine du fournisseur d’identité configuré.

#### D-31 — Processus du client desktop

```mermaid
flowchart TB
    subgraph RENDU["Page, isolée et sans Node.js"]
        IHM["«Component»<br/>IHM Vue.js 3<br/>app://argos"]
        PRE["«interface» preload.js<br/>window.argosDesktop"]
    end
    subgraph PRINCIPAL["Processus principal"]
        CAN["«Component» canaux.js<br/>vérifie l'émetteur"]
        POSTE["«Component» poste.js<br/>notifications, compteur"]
        CONN["«Component» connexion.js<br/>écoute sur 127.0.0.1"]
        PREF["«Component» preferences.js<br/>réglages du poste"]
        MAJ["«Component» mise-a-jour.js<br/>annonce de version"]
    end
    SRV["«Container»<br/>Serveur Quarkus"]
    NAVIG["«Application»<br/>Navigateur du système"]
    REL["«Software System»<br/>GitHub Releases"]

    IHM -->|appelle| PRE
    PRE -->|canaux IPC argos:*| CAN
    CAN --> POSTE
    CAN --> CONN
    POSTE --> PREF
    CONN -->|ouvre l'autorisation| NAVIG
    MAJ -->|cherche une version| REL
    IHM -->|REST, jeton porteur| SRV
```

La page parle seule au serveur : le processus principal n'appelle pas l'API. Tout message d'un autre émetteur que la fenêtre principale est refusé (`canaux.js`).

### Quarkus Backend

- **Java 17 minimum** ;
- API REST/OpenAPI ;
- règles métier, ingestion, corrélation, alerting, AI Gateway et serveur MCP ;
- monolithe modulaire (ARCH-0053) ;
- aucune dépendance du domaine aux SDK externes.

### PostgreSQL

- persistance principale ;
- JSONB, FTS et RLS ;
- pgvector uniquement si besoin démontré.

## 5.2 C4 Component — Quarkus Backend

Trois vues : les couches, puis les dépendances de la chaîne de sécurité et celles des veilles spécialisées.

#### D-04.1 — Couches

```mermaid
flowchart TB
    ENTREES["«Component» Entrées<br/>api, mcp"]
    DIFF["«Component» Diffusion<br/>alerting"]
    METIER["«Component» Métier<br/>impact, inventory, regintel, releaseradar,<br/>entites, emploi, projectintel, vulnintel"]
    SIGNAUX["«Component» Signaux<br/>signal"]
    PARTAGE["«Component» Partagés<br/>workspace, catalog, aigateway, audit"]
    COLLECTE["«adapter» Collecte<br/>ingestion, scm"]
    SOCLE["«Component» Socle technique<br/>commun, conservation, execution,<br/>horloge, observabilite"]
    DB["«database»<br/>PostgreSQL"]

    ENTREES --> DIFF
    ENTREES --> METIER
    DIFF --> METIER
    METIER --> SIGNAUX
    METIER --> COLLECTE
    SIGNAUX --> COLLECTE
    METIER --> PARTAGE
    SIGNAUX --> PARTAGE
    PARTAGE --> SOCLE
    COLLECTE --> SOCLE
    SOCLE --> DB
```

Une dépendance Java ne remonte jamais (`ModuleBoundariesTest`). Une lecture SQL remonte : `signal` lit la vue `impact_version_citee_public` d'`impact`, pour ne pas purger une version d'avis citée. Dans le diagramme, seules les arêtes les plus parlantes sont tracées, et la table de §5.6 dit lesquelles sont permises. Tous les modules peuvent employer le socle technique.

#### D-04.2 — Chaîne de sécurité

```mermaid
flowchart TB
    ALERT["«Component»<br/>alerting"]
    IMPACT["«Component»<br/>impact-engine"]
    VULN["«Component»<br/>vuln-intel"]
    SIGNAL["«Component»<br/>signal"]
    INVENTORY["«Component»<br/>inventory"]
    RELEASE["«Component»<br/>release-radar"]
    INGEST["«adapter»<br/>source-ingestion"]
    SCM["«adapter»<br/>scm-connector"]

    ALERT --> IMPACT
    IMPACT --> SIGNAL
    IMPACT --> INVENTORY
    IMPACT --> RELEASE
    VULN --> SIGNAL
    SIGNAL --> INGEST
    INVENTORY --> SCM
```

#### D-04.3 — Veilles spécialisées et activité

```mermaid
flowchart TB
    ALERT["«Component»<br/>alerting"]
    REG["«Component»<br/>reg-intel"]
    ENTITES["«Component»<br/>entites"]
    EMPLOI["«Component»<br/>emploi"]
    PROJ["«Component»<br/>project-intel"]
    SIGNAL["«Component»<br/>signal"]
    INVENTORY["«Component»<br/>inventory"]
    INGEST["«adapter»<br/>source-ingestion"]
    SCM["«adapter»<br/>scm-connector"]

    ALERT --> REG
    REG --> INGEST
    REG --> SCM
    ENTITES --> SIGNAL
    ENTITES --> INGEST
    EMPLOI --> INGEST
    PROJ --> INVENTORY
    PROJ --> SCM
    SIGNAL --> INGEST
    INVENTORY --> SCM
```

D-04.2 et D-04.3 omettent les dépendances vers les modules partagés :

| Module partagé | Employé par |
|---|---|
| `workspace` | `alerting`, `catalog`, `inventory` |
| `catalog` | `impact`, `inventory`, `signal`, `releaseradar`, `regintel`, `entites`, `emploi` |
| `aigateway` | `alerting`, `impact`, `signal`, `regintel` |
| `audit` | `aigateway` |

**Légende.** Une flèche `A --> B` se lit « A dépend de B » : appel Java dans le processus unique du serveur, sans protocole réseau. Elle suit le sens de la table `ALLOWED` de §5.6 (`ModuleBoundariesTest`), non celui du flux des données : un avis va de `source-ingestion` à `signal`, et `signal` dépend de `source-ingestion`. La table de §5.6 est la liste complète, `api` et `mcp` compris. `SyntheseIa` est un point d'extension de `project-intel` sans adaptateur : aucune flèche ne le relie à `ai-gateway`.

## 5.3 Responsabilités et frontières

| Composant | Responsabilité | Ne doit pas |
|---|---|---|
| API & Security | REST/OpenAPI, authn/authz, validation ; contrôle du rôle avant toute écriture demandée (`Access.administrator`, `Access.contributor`) ; contrat servi sur `/q/openapi`, dont l'instantané `argos-ui/src/api/openapi.json` est vérifié par `ContratClientIhmTest` ; les chemins, les méthodes et la forme des corps utilisés par l'IHM sont vérifiés contre cet instantané (§8.4) | contenir les règles métier ; écrire en base sans passer par le module propriétaire |
| commun | contexte RLS (`ContexteBase`), frontière transactionnelle JTA, utilitaire JDBC (`Jdbc`, `Conversions`, `ErreurBase`), erreurs du domaine partagées ; `commun.securite` : appelant (`Caller`, `CallerResolver`) et limiteur de débit (`LimiteurDebit`) ; `commun.http` : fabrique des clients HTTP sortants, lecture bornée des réponses, délai `Retry-After` en secondes et statuts HTTP lus (`ClientsHttp`, `LectureBornee`, `DelaiReessai`, `StatutsHttp`, ARCH-0053) (`io.argos.commun`, ARCH-0053) | dépendre d'un module ; contenir une règle métier ; citer une table |
| workspace | équipes, rôles, abonnements TEAM/PERSONAL, dont le suivi d'un sujet (filtre `SUJET`, port `SujetsConnus`, `SubscriptionService.suivreSujet`) ; vues ; lectures publiées pour les autres modules (`LectureMembres`, `PreferencesService`, vue `compte_nom_public`) | confondre préférence de veille et autorisation ; dépendre de `catalog` pour vérifier un sujet |
| signal | avis de sécurité normalisés : enregistrement idempotent par source et identifiant externe, versions, alias et paquets touchés, événement `SignalChanged` (`SignalRecorder`) ; tâche horaire `signal-synchronisation-sources` (`SynchronisationPlanifiee`) ; files de traitement différé et leur jauge (`SignalEnAttente`, `FileAttente`, `JaugesFile`) ; actualités web : collecte, déduplication, résumé IA par `ai-gateway`, thème d'une source (`source_web.theme`, WEB-08), attribué par une règle déterministe et jamais recalculé après un choix manuel (`RangementAutomatique`, WEB-11), dont relève chacune de ses actualités (`signal.web`) ; recherche plein texte et filtres (`signal.recherche`) ; opportunités et sources du profil `artiste` (`signal.opportunite`) ; places d'analyse et demandes par compte (`signal.analyse`) ; vues publiées de lecture (§5.3.1) | dépendre de `impact`, de `vulnintel` ou de `api` (table §5.6) ; appeler le fournisseur d'IA autrement que par `ai-gateway` |
| audit | journaux de l'IA, des appels MCP et des refus d'accès, dans trois tables : appels du modèle d'IA (`ia_appel`, `JournalAppelsIa`, écrit par `ai-gateway`), appels MCP (`mcp_appel`, `JournalAppelsMcp`, écrit par `mcp`) et refus d'accès (`refus_acces`, `JournalRefus`, écrit par `api` et `mcp`) ; purge selon les règles de conservation (`ConservationJournaux`) | dépendre d'un autre module (table §5.6) ; recopier la donnée d'une ressource refusée |
| source-ingestion | collecte, idempotence, normalisation ; synchronisation lancée par l'exploitant poursuivie en tâche de fond (`LancementSynchronisation`, ARCH-0053) ; lecture OSV par archive d'écosystème au-delà d'un seuil, archives écrites sur disque dans `argos.sources.osv.repertoire-archives` (volume `argos-sync`) | connaître la présentation UI ; appeler une source dans une transaction |
| catalog | technologies, standards, domaines métier ; catalogue des médias spécialisés publiés (`catalog.media` : `CatalogueMedias`, `ValidateurMedias`, flux obligatoire et règle de sélection optionnelle, [EXIGENCE] changement archivé `2026-12-10-suivre-des-entites-cinema`, ENT-08) ; catalogue des sujets suivables chargé et validé au démarrage, avec leurs indicateurs (`catalog.sujet` : `CatalogueSujets`, `ValidateurSujets`, `StatistiquesSujets`, [§5.4.4](#544-sujets-suivables-arch-0060--accepté), [EXIGENCE] changement archivé `2026-12-11-suivre-des-sujets`) | dépendre d’un fournisseur externe ; lire les abonnements ou les préférences d'un compte |
| entites | entités culturelles suivies par un identifiant `<source>:<identifiant>` : copie locale minimale et résolution auprès des sources branchées (`RegistreEntites`, port `ResolutionEntites`), options d'un suivi (`OptionsSuivi`), lecture des événements et articles rattachés (`EvenementsEntites`), collecte des flux des médias publiés (`CollecteEntites`, `StockArticlesMedias`), rattachement des articles par deux indices (`RattachementArticles`, `IndicesRattachement`, port `ReferentielOeuvres`), signalements « hors sujet » (`SignalementsEntites`), recherche locale, du catalogue et externe (`RechercheEntites`, port `RechercheExterne`), conservation (`ConservationEntites`, `ConservationArticlesMedias`) ; tables `entite*` et `media_article` (V43, [EXIGENCE] changement archivé `2026-12-10-suivre-des-entites-cinema`, ADR-0045 `Accepté`), étendues pour la musique par V44 ([EXIGENCE] changement archivé `2026-12-10-suivre-des-entites-musique`) ; ne lit les abonnements que par quatre fonctions SECURITY DEFINER de V43 (entités à collecter, comptes qui suivent un univers ou un média avec un seuil de 5, rafraîchissement de `suivie_le`, entités non suivies), jamais la table | nommer un compte ; dépendre de `workspace` |
| emploi | baromètres du marché du travail : copie versionnée du ROME et recherche d'un métier (`ReferentielMetiers`, `ImportReferentielMetiers`), lecture des indicateurs publiés (`IndicateursMarche`), nombre de comptes d'un baromètre avec seuil de 5 (`SuiveursBarometres`), collecte hebdomadaire (`CollecteIndicateurs`, `StockPublications`) |
| inventory | projets, dépôts (un ou plusieurs par projet, inventaire = union des dépôts), SBOM, PURL ; import quotidien planifié des inventaires depuis les forges, sérialisé avec l'import manuel par projet (`ImportPlanifie`, changement `automatiser-chaine-veille`) ; création de projet, rattachement et détachement de dépôt, imports manuels demandés par `api` après son contrôle de rôle, par les mêmes traitements (`ProjectDirectory`, `InventoryService`, INV-12, INV-13) | calculer seul l’impact sécurité ; dépendre d'`impact-engine` (la recorrélation passe par l'événement `InventoryReplaced`) ; exposer un point d'entrée entrant (webhook) |
| release-radar | calendrier public endoflife.date (copie locale, fraîcheur), échéances par technologie du référentiel (`io.argos.releaseradar`, fiche [`radar-standards`](../../specifications/radar-standards.md)) ; échéances des produits désignés par les fiches de sujets, sans référentiel d'espace (`CalendrierSorties.echeancesProduits`, [PROPOSITION] `suivre-des-sujets`, PRF-15) | décider d’un statut du référentiel ; utiliser la correspondance produit d’un autre espace ; lire une fiche de sujet |
| impact-engine | corrélation déterministe, différée pour les signaux enregistrés ou modifiés par une file persistante (`TraitementCorrelations`, tâche `impact-correlation`, COR-14) ; état de traitement des impacts (`ouvert`, `confirmé`, `écarté`, `résolu`), transitions et historique, résolution système d'un impact devenu sans objet (`TraitementImpacts`, volet C de `automatiser-chaine-veille`) ; dette de version et projets touchés par une échéance ou un changement de standard (`RadarProjets`), dont la synchronisation quotidienne des produits des fiches de sujets ; suggestions de l'IA sur les versions recommandées arrivées en fin de support, demandées à `ai-gateway` et enregistrées en attente par `catalog` (`SuggestionsRadar`, RAD-08, §6.9) ; action de mise à jour d'un avis pour les paquets qu'utilisent les projets visibles (`ActionMiseAJour`, PRF-11), lue par `api` | modifier le référentiel des standards ; déléguer la décision au LLM ; contrôler le rôle d'un appelant (rôle résolu par `api`, garanti par la RLS) |
| ai-gateway | point d'appel unique au modèle local Ollama, ou à HEIMDALL pour les trois résumés quand il est activé ([BE-0052](../adr/BE-0052-fournisseur-heimdall-pour-les-resumes.md), Proposé) : prompts versionnés, classes de données, plafond et quotas journaliers, sorties validées par schéma, mention IA, journal `ia_appel` via `audit` (`io.argos.aigateway`, fiche [`passerelle-ia`](../../specifications/passerelle-ia.md), BE-0029 accepté) ; appelé par `alerting` (résumé d'alerte), `signal.web` (résumé d'actualité à la demande ; résumés des actualités et des avis de « Ma veille » produits en arrière-plan et conservés dans `ia_resume`, `ProductionResumes`, IAG-06), `impact` (analyse complémentaire, désactivée par défaut ; suggestion `HOLD` du référentiel, prompt `suggestion-standard`) et `regintel` (résumé de fiche et domaine proposé) | exposer le fournisseur au domaine ; décider d'un impact ; recevoir une donnée CONFIDENTIAL ou RESTRICTED |
| mcp-server | huit outils MCP en lecture seule sur `POST /mcp` (Streamable HTTP : sans session en protocole 2026-07-28 ; session en mémoire, négociations limitées et fermée après 30 minutes d'inactivité, pour une version antérieure ; jeton exigé à chaque requête) ; appelant établi par `api.security`, limitation de débit, journal des appels (`audit`), contenu externe balisé et tronqué (`io.argos.mcp`, fiche [`serveur-mcp`](../../specifications/serveur-mcp.md)) | modifier le domaine ; dépendre de `api` hors `api.security` |
| reg-intel | collecte quotidienne des archives JORF de la DILA, qualification par le dictionnaire de l'espace puis proposition IA marquée, fiche en attente de validation, correction et validation par l'expert, cycle de vie, demande d'évolution GitHub ou GitLab, échéances (`io.argos.regintel`, fiche [`veille-reglementaire`](../../specifications/veille-reglementaire.md), BE-0030 accepté) | produire un avis juridique ; diffuser une fiche non validée |
| vuln-intel | enrichissement des signaux à CVE par NVD, CISA KEV, FIRST EPSS et CERT-FR (`Enricher`) ; file d'enrichissement des signaux à CVE, dernière demande d'abord, avec report puis abandon d'un signal en erreur, traitée et rattrapée par `TraitementEnrichissements` (tâches `vulnintel-enrichissement` et `vulnintel-rattrapage`, COL-04, COL-15, COL-17) ; débit vers NVD borné par requête (COL-16) | bloquer l'enregistrement d'un signal faute d'enrichissement |
| alerting | règles d’alerte et digests ; tâche quotidienne du radar (`RappelsRadar` : actualisation, suggestions de l'IA par `impact`, rappels d’échéance) et annonces de standard ; rappels des entrées en vigueur réglementaires (`RappelsReglementaires`) ; liens des messages vers les vues de l'IHM, gabarits `/#/…` centralisés (`LiensIhm`, ALR-09) | accorder des droits d’accès ; viser un chemin que l'IHM ne sert pas |
| scm-connector | lecture des API GitHub et GitLab, sans webhook ; SBOM et manifestes de la branche principale remis à `inventory`, dépôt introuvable, jeton refusé et quota épuisé distingués d'un fichier absent (`RepositoryFiles`, `DepotIntrouvable`, `AccesRefuse`, `QuotaEpuise`) ; activité GitHub et GitLab en lecture seule, sans identité, quotas (`RepositoryActivity`) ; aucune lecture avec le jeton d'une forge pour un propriétaire hors de la liste admise par l'exploitant (`ProprietairesAdmis`) | injecter les payloads fournisseurs dans le domaine ; écrire dans un dépôt |
| project-intel | collecte planifiée et agrégation par jour de l'activité des dépôts, avancement des jalons avec dénominateur, synthèse IA marquée par le point d'extension `SyntheseIa`, purge à 13 mois (`io.argos.projectintel`, fiche [`activite-projets`](../../specifications/activite-projets.md)) | stocker ou restituer une identité de personne ; laisser l'IA calculer un indicateur |

### 5.3.1 Propriété des tables

Chaque table et chaque vue des migrations a un module propriétaire : lui seul l'écrit. Une lecture étrangère passe par un
service de lecture du propriétaire ou par une vue qu'il publie
([ARCH-0053](../adr/ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md)). `ProprieteTablesTest` porte la même table (« ajouter d'abord au test,
puis à arc42 ») et vérifie sur le SQL de chaque module qu'il n'écrit (`INSERT INTO`, `UPDATE`, `DELETE FROM`) que ses
tables et ne lit que ses tables ou une vue publiée ; les préférences d'un utilisateur ne se lisent que par le service de
`workspace`.

| Module propriétaire | Tables et vues |
|---|---|
| workspace | `compte`, `espace`, `appartenance`, `invitation`, `subscription`, `subscription_opt_out`, `suivi_profil`, `suivi_rappels`, `workspace_preference_utilisateur`, `workspace_vue`, vues `compte_nom_public`, `appartenance_public`, `compte_courriel_public`, `espace_nom_public` |
| catalog | `domaine_metier`, `expert_domaine`, `regle_dictionnaire`, `standard_technologie`, `standard_suggestion`, `standard_historique`, `sujet_statistique` |
| entites | `entite`, `entite_evenement`, `entite_evenement_historique`, `entite_article`, `entite_signalement`, `entite_lien`, `entite_disponibilite`, `entite_video`, `media_article` |
| emploi | `rome_metier`, `rome_appellation`, `emploi_publication` |
| inventory | `project`, `project_repository`, `inventory`, `repository_inventory`, `component`, `component_occurrence`, `inventory_import_failure`, vues `projet_public`, `composant_public` |
| signal | `signal`, `signal_alias`, `signal_package`, `signal_version`, `actualite`, `actualite_source`, `source_web`, `source_profil`, `opportunite`, vues `signal_public`, `signal_paquet_public`, `signal_version_public`, `actualite_public` |
| vulnintel | `enrichment`, `enrichissement_attente` |
| releaseradar | `cycle_vie`, `cycle_vie_produit` |
| regintel | `texte_officiel`, `fiche_reglementaire`, `fiche_domaine`, `fiche_historique`, `reg_source`, `reg_parametres`, `reg_collecte_jour` |
| impact | `project_impact`, `project_impact_transition`, `actualite_impact`, `dette_version`, `correlation_attente`, vues `impact_etat_public`, `impact_version_citee_public` |
| alerting | `alerte`, `resume_element`, `radar_parametres` |
| projectintel | `activite_collecte`, `activite_compteur`, `activite_jalon` |
| aigateway | `ia_prompt`, `ia_quota_jour`, `ia_resume` |
| audit | `ia_appel`, `mcp_appel`, `refus_acces` |
| ingestion | `source`, `sync_run`, `sync_attempt`, `sync_cursor`, `ingestion_failure`, `ops_event`, `cache_musicbrainz` |

Lectures étrangères, par module lecteur (migrations V23, V31 et V33 pour les vues) :

| Lecteur | Vues publiées lues | Services de lecture employés |
|---|---|---|
| impact | `signal_public`, `signal_paquet_public`, `signal_version_public`, `actualite_public` (`signal`) ; `projet_public`, `composant_public` (`inventory`) ; `compte_nom_public` (`workspace`) | `signal.SignalQueries`, `inventory.InventoryQueries` |
| signal | `impact_version_citee_public` (`impact`) | — |
| alerting | `appartenance_public`, `compte_courriel_public` (`workspace`) ; `impact_etat_public` (`impact`) | `workspace.preference.PreferencesService` |
| inventory | `espace_nom_public` (`workspace`) | — |
| catalog | — | `workspace.LectureMembres` (rôles, courriels) |
| regintel | — | `catalog.dictionnaire.LectureDomaines` |
| vulnintel | — | `signal.SignalQueries` (signaux à alias CVE, alias d'un signal) |

Une jointure, une sous-requête `EXISTS` ou une réservation verrouillée passe par une vue, qui garde une seule instruction
SQL dans la transaction ; une recherche isolée passe par un service.

## 5.4 Personnalisation

Une `Subscription` possède un `scope` :

- `TEAM` : socle d’équipe, éventuellement obligatoire ;
- `PERSONAL` : veille ajoutée volontairement par l’utilisateur.

Le scope de veille n’accorde **aucun droit supplémentaire** sur les projets. RBAC/RLS reste la source d’autorisation.

### 5.4.1 Profils de veille et mise en page (ARCH-0023, ARCH-0060 — acceptés)

Un utilisateur choisit sa **mise en page** et un ou plusieurs **profils de veille**. Ces préférences décident de ce qu’il voit parmi ce qu’il a le droit de voir, et de la façon dont il le voit ; elles ne décident jamais d’un droit.

| Composant | Responsabilité | Ne doit pas | Code |
|---|---|---|---|
| catalog | publier les manifestes de profils (format 1, validés au démarrage) et la liste des mises en page ; retirer un élément du catalogue | connaître les préférences d’un utilisateur | `io.argos.catalog.profil`, `io.argos.catalog.miseenpage` |
| workspace | enregistrer la mise en page, les profils actifs et le profil affiché de chaque utilisateur ; au moins un profil actif ; rattacher un abonnement `PERSONAL` à un profil (ABO-14) | accorder un droit ; lire le catalogue | `io.argos.workspace.preference` |
| API & Security | confronter les préférences au catalogue (défaut `classique`, profils par défaut) et les exposer avec le catalogue ; limiter « Ma veille » et « Actualités » au profil demandé, sinon à l’union des profils actifs (ARCH-0060) | appliquer une règle d’affichage | `io.argos.api.preference`, `io.argos.api.catalogue`, `io.argos.api.veille.PerimetreVeille` |
| IHM — couche contenu | appeler l’API et construire les modèles de vue avec leurs mentions obligatoires | dépendre d’une mise en page | `argos-ui/src/contenu`, `argos-ui/src/views` |
| IHM — couche mise en page | présenter les modèles de vue selon le style choisi | appeler l’API, filtrer un élément ou omettre une mention | `argos-ui/src/mises-en-page` |

Les préférences ne sont lues, par `PreferencesService`, que par `api` et `alerting` (destinataires d'un profil, abonnements des profils actifs) ; `alerting` tient les profils à appliquer du contrat `ProfilsApplicables`, réalisé par `api` ; `PreferencesIsolationTest` autorise aussi `mcp`, dont aucune classe ne les lit ; une mise en page n’importe ni le client API ni le reste de la couche contenu (`argos-ui/tests/architecture.test.mjs`). Les quatre mises en page reçoivent le même modèle de données (`argos-ui/src/mises-en-page/modele.ts`) ; le composant affiché est choisi par `MiseEnPage.vue` d’après la préférence. Leurs couleurs sont des jetons dont les contrastes sont contrôlés par les tests de l’IHM, leurs polices sont embarquées (ARCH-0023 point 5) ; audit d’accessibilité : [rapport](../quality/audit-accessibilite-mises-en-page.md).

La barre de navigation du cadre de l’IHM (`argos-ui/src/App.vue`, entrées dans `src/contenu/navigation.ts`, sous-menu dans `src/contenu/SousMenu.vue`) est la même dans les quatre mises en page et reste fixe en haut de la fenêtre pendant le défilement (AFF-10, AFF-11 ; [EXIGENCE], changement `2026-12-12-refondre-navigation-et-pages` (archivé), organigramme DC-1 de son `design.md` ; scénarios et preuves : fiche [`affichage-personnalise`](../../specifications/affichage-personnalise.md)). Elle présente « Ma veille » (`#/veille`), vue d’ouverture, « Actualités » (`#/actualites`, lien simple), « S’abonner » ▾ (« Recherche » `#/recherche`, « Gérer l’actualité » `#/abonner/actualite`, « Gérer ma veille » `#/abonner/veille`, « Mes abonnements » `#/abonnements`, « Sources » `#/sources`), « Inventaire », « Alertes » (client desktop) et « À propos » ▾ (« ARGOS en bref » `#/a-propos` et « Guide utilisateur » `#/a-propos/guide`, seules pages lisibles sans session) ; à droite, l’icône de paramétrage « Paramètres » ▾ (« Profils », « Mise en page », « Espaces » `#/espaces` avec le nombre d’invitations reçues, « Poste » pour le client desktop, « Sources officielles » `#/exploitation/sources` et « Intégrité » pour l’administrateur de la plateforme), le nom de la personne et « Se déconnecter ». Un sous-menu est un bouton `aria-expanded` qui montre une liste de liens, sans rôle ARIA `menu` ; un seul reste ouvert, et le bouton parent de la page courante porte `aria-current="true"`. Chaque page occupe 80 % de la largeur de la fenêtre, toute la largeur sous 48rem (AFF-11). « Gérer ma veille » (`src/views/GererVeilleView.vue`) présente le catalogue des sujets, qui alimente « Ma veille » ; « Gérer l’actualité » (`src/views/GererActualiteView.vue`) présente ce qui n’alimente qu’« Actualités » : une vignette par thème de source web, la recherche des entités du cinéma et des séries (`RechercheEntites.vue`) et le suivi du marché du travail (`SuiviMarche.vue`) (SUJ-02, SUJ-13 : fiche [`catalogue-sujets`](../../specifications/catalogue-sujets.md)). La page « Actualités » (`src/views/ActualitesView.vue`, thème par `?theme=`) lit `GET /api/v1/me/actualites` (`io.argos.api.veille.ActualitesResource`, sur `io.argos.signal.web.ActualitesWeb`, mêmes règles de visibilité que « Ma veille ») et les thèmes de son filtre, placé dans la page, par `GET /api/v1/me/actualites/themes` (PRF-21, PRF-23 : fiche [`profils-veille`](../../specifications/profils-veille.md)). « Ma veille » et « Actualités » rangent leurs cartes en maçonnerie, trois colonnes au plus, l’ordre du document restant l’ordre par date (AFF-08, composable `utiliserMaconnerie` de `src/mises-en-page/maconnerie.ts`). `#/`, `#/veille/profils`, `#/profils/artiste` et `#/decouvrir` (vers « Gérer ma veille ») redirigent ; les autres adresses restent celles de leur vue, et l’adresse d’une opportunité (`#/profils/artiste/opportunites/{id}`), envoyée par les rappels, affiche la page « Profils ». « ARGOS en bref » n’appelle que l’identité publique du serveur, et la version du client desktop lui vient de la vue des réglages du poste ; le « Guide utilisateur » (`src/views/GuideView.vue`) est un texte livré avec l’IHM (`src/contenu/guide-rubriques.json`, typé par `src/contenu/guide.ts`), avec une rubrique par page et une capture d’écran produite par Playwright sur le jeu de démonstration (APR-01, APR-02 : fiche [`a-propos-aide`](../../specifications/a-propos-aide.md)).

**D-15 — Type : C4 Component. Portée : préférences d’affichage et de veille, du serveur à l’IHM. Statut : implémenté pour le catalogue, les préférences, les couches de l’IHM et la restitution de la veille par profils (`api.veille`).**

```mermaid
flowchart TB
    subgraph UI["«Container» argos-ui"]
        MEP["«Component»<br/>mises-en-page<br/>quatre présentations"]
        CONTENU["«Component»<br/>couche contenu<br/>modèles de vue"]
    end
    subgraph BACK["«Container» Serveur Quarkus"]
        API["«Component» api<br/>/api/v1/preferences<br/>/api/v1/catalogue"]
        CAT["«Component» catalog<br/>manifestes de profils"]
        PREF["«Component»<br/>workspace.preference"]
    end
    DB["«database» PostgreSQL<br/>workspace_preference_utilisateur"]

    CONTENU -->|modèles de vue| MEP
    CONTENU -->|REST| API
    API -->|lit les publiés| CAT
    API -->|lit et remplace| PREF
    PREF -->|SQL| DB
```

### 5.4.2 Profil de veille `artiste` (ARCH-0060 — accepté)

Le profil `artiste` est un pack du catalogue (changement `ajouter-profil-artiste`, fiche [`profil-artiste`](../../specifications/profil-artiste.md)). Il ajoute des listes fermées d'objets suivis au manifeste (disciplines, territoires) et une stratégie de rapprochement sans identifiant de composant.

| Composant | Responsabilité | Ne doit pas | Code |
|---|---|---|---|
| catalog | publier le manifeste `artiste` : rubriques, listes de disciplines et de territoires, garde-fous `AUCUN_AVIS_ELIGIBILITE` et `SOURCES_VERIFIEES` | connaître les suivis d'un utilisateur | `io.argos.catalog.profil` (`artiste.json`) |
| workspace | enregistrer les objets suivis et les jours de rappel de chaque compte, sous RLS | accorder un droit ; lire le catalogue | `io.argos.workspace.suivi` |
| source-ingestion | lire une réponse de l'API data.culture.gouv.fr en texte brut ; lire les réponses de l'API TMDB (clé en en-tête, débit borné, texte brut, liens d'hébergeurs construits) et celles de l'API MusicBrainz (une requête par seconde pour l'instance, contact dans le `User-Agent`, cache de 30 jours, texte brut) ; récupérer par le collecteur de la veille web | récupérer une adresse lue dans un contenu | `io.argos.ingestion.culture`, `io.argos.ingestion.tmdb`, `io.argos.ingestion.musicbrainz`, `io.argos.ingestion.web` |
| signal | registre des sources du profil et de leurs conditions d'usage ; collecte des seules sources vérifiées ; opportunités | collecter une source non vérifiée | `io.argos.signal.opportunite` |
| impact-engine | stratégie discipline + territoire + date limite ; gabarit de résumé sans avis d'éligibilité | décider par l'IA ; lire les préférences | `io.argos.impact` (`StrategieDisciplineTerritoire`, `RapprochementOpportunites`, `ResumeOpportunite`) |
| alerting | rappels de date limite aux jours de rappel du compte | accorder un droit | `io.argos.alerting.RappelsOpportunites` |
| API & Security | vérifier que le profil est actif, confronter les suivis aux listes du pack, réserver le registre des sources à l'administrateur plateforme | appliquer la stratégie | `io.argos.api.artiste`, `io.argos.api.preference.RubriquesResource` |

Le paquet `workspace.suivi` ne dépend d'aucune classe de `workspace` hors de lui-même, utilise le contexte RLS du noyau commun (`ContexteBase`) et ne lit aucune donnée d'autorisation (`SuiviIsolationTest`). Ses classes ne dépendent que des modules déjà listés en §5.6.

### 5.4.3 Veille réglementaire (BE-0030 — accepté)

La veille réglementaire du profil `expert-metier` (changement `suivre-veille-reglementaire`, fiche [`veille-reglementaire`](../../specifications/veille-reglementaire.md)) repose sur les domaines, le dictionnaire et les experts de chaque espace.

| Composant | Responsabilité | Ne doit pas | Code |
|---|---|---|---|
| source-ingestion | lire les archives JORF de la DILA : index, archives `.tar.gz` bornées, XML sans DTD ni entité externe | connaître les espaces ou les domaines | `io.argos.ingestion.legi` |
| catalog | domaines métier, règles de rattachement et experts de chaque espace, sous RLS ; lecture technique des dictionnaires | qualifier un texte | `io.argos.catalog.dictionnaire` |
| reg-intel | collecte et reprise des jours manqués, textes uniques par identifiant officiel, qualification, fiche, validation, cycle de vie, demande d'évolution, échéances ; point d'extension MCP `FichesReglementaires` | diffuser une fiche non validée ; produire un avis juridique | `io.argos.regintel` |
| scm-connector | reconnaître un ticket ou une demande de fusion GitHub ou GitLab et lire son état en lecture seule | écrire dans une forge | `io.argos.scm.DemandesEvolution` |
| alerting | rappels J-90, J-30, J-7 (réglables par espace) aux experts et aux membres au profil `expert-metier` actif | accorder un droit | `io.argos.alerting.RappelsReglementaires` |
| API & Security | réserver la configuration aux administrateurs de l'espace et l'expertise aux experts du domaine ; état et rejeu de la collecte pour l'administrateur plateforme | appliquer les règles de rattachement | `io.argos.api.reglementaire` |

Dépendances de module de la veille réglementaire (table §5.6, règles de `ModuleBoundariesTest`) : `regintel` → `ingestion`, `scm` ; `alerting` → `regintel` ; `catalog` → `workspace` (`LectureMembres`).

### 5.4.4 Sujets suivables (ARCH-0060 — accepté)

[EXIGENCE] Statut : [ARCH-0060](../adr/ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md) est `Accepté` et le changement `suivre-des-sujets` est archivé ; le code décrit ci-dessous existe (fiche [`catalogue-sujets`](../../specifications/catalogue-sujets.md), exigences SUJ-01 à SUJ-12, ABO-10, PRF-15). Un sujet est une fiche JSON du catalogue ; le suivre crée un abonnement personnel au filtre `SUJET`, déplié à chaque restitution selon la fiche courante. Un sujet n'accorde aucun droit (ABO-05).

| Composant | Responsabilité | Ne doit pas | Code |
|---|---|---|---|
| catalog | charger et valider au démarrage les fiches `catalog/sujets/*.json` (format 1, règle de sélection, icônes) ; résoudre un identifiant de sujet ; lire et recalculer les indicateurs (`sujet_statistique`, V42) | lire les abonnements ; nommer un compte | `io.argos.catalog.sujet` (`CatalogueSujets`, `ValidateurSujets`, `RegleSelection`, `StatistiquesSujets`) |
| workspace | accepter le filtre `SUJET` par le port `SujetsConnus`, créer le suivi sans doublon sous verrou consultatif de transaction, le supprimer ; conserver l'abonnement d'un sujet retiré | interpréter les critères d'un sujet ; dépendre de `catalog` | `io.argos.workspace.subscription` (`SubscriptionService`, point d'entrée ; `SuivisUniques`, suivis uniques sous verrou ; `SujetsConnus`) |
| release-radar | lire les échéances des produits désignés par les fiches, sans référentiel d'espace | lire une fiche de sujet ; relier une technologie d'un espace à un produit par une fiche | `io.argos.releaseradar` (`CalendrierSorties.echeancesProduits`, `CalendrierEndoflife`) |
| impact-engine | synchroniser chaque jour les produits des référentiels d'espace et ceux des fiches | décider d'un sujet | `io.argos.impact.RadarProjets` (`produitsASynchroniser`) |
| API & Security | catalogue paginé, suivre, ne plus suivre, état « Inclus » ; implémentation du port (`SujetsConnusDuCatalogue`) ; dépliage du filtre et motifs (`SignauxAbonnements`) ; échéances de « Ma veille » (`EcheancesDesSujets`) ; recalcul quotidien des indicateurs, tâche `argos-statistiques-sujets` (§8.5) | tirer un droit d'un sujet ; compter les abonnements d'autres comptes hors de la fonction de la base | `io.argos.api` (`SujetsResource`, `SuiviDesSujets`, `SuivisPersonnels`, `CalculStatistiquesSujets`), `io.argos.api.veille` |
| IHM — couche contenu | lire l'API, transposer un sujet vers le modèle de vignette, porter le bouton de suivi | décider d'un état ou du seuil du nombre de personnes ; charger une image externe | `argos-ui/src/views/GererVeilleView.vue`, `argos-ui/src/contenu/sujets.ts`, `argos-ui/src/api/sujets.ts` |
| IHM — couche mise en page | dessiner la vignette dans les quatre mises en page, avec les icônes embarquées | appeler l'API ; porter une commande | `argos-ui/src/mises-en-page` (`ListeSujets.vue`, `IconeSujet.vue`, `icones-sujets.ts`) |

Dépendances de module (table §5.6) : aucune arête nouvelle. `api` → `catalog`, `workspace` et `releaseradar`, et `impact` → `catalog` et `releaseradar`, figurent déjà dans `ALLOWED` de `ModuleBoundariesTest`. `catalog` → `workspace` (`LectureMembres`) y figure aussi, mais `catalog.sujet` n'en importe aucune classe. `workspace` ne dépend d'aucun module : `SubscriptionService` vérifie un sujet par le port `SujetsConnus`, que `api` implémente avec `CatalogueSujets`, et `workspace.subscription` reste isolé (`SubscriptionIsolationTest`). `releaseradar` ne lit pas le catalogue des sujets : `impact` et `api` lui passent les produits. La liste des tables de `catalog` (§5.3.1) porte `sujet_statistique`.

### 5.4.5 Entités suivies (ADR-0045 — accepté)

[EXIGENCE] Statut : [ADR-0045](../../project/history/adr/0045-entites-suivies-par-identifiant-externe.md) est `Accepté` et le changement `suivre-des-entites-cinema` est archivé (`2026-12-10-suivre-des-entites-cinema`) ; le code décrit ci-dessous existe (fiche [`entites-suivies`](../../specifications/entites-suivies.md), exigences ENT-01 à ENT-11, ABO-11, PRF-16). Une entité est désignée par un identifiant `<source>:<identifiant>` ; la suivre crée un abonnement personnel au filtre `ENTITE` avec ses options et active le profil `culture`. Les sources `mb-artiste` et `mb-label`, dont l'identifiant est un MBID de MusicBrainz, la collecte planifiée `entites-collecte-musique` (parutions, éditions, crédits, labels) et le thème « Musique » de « Actualités » avec la rubrique `parutions` du profil `culture` répondent à ENT-12 à ENT-18 ([EXIGENCE], changement archivé `2026-12-10-suivre-des-entites-musique`). Les répartitions du module `entites` et ses arêtes de dépendance figurent aux tableaux des sections 5.2 et 5.6 ; cette section précise les rôles qui ne s'y lisent pas.

| Composant | Responsabilité | Ne doit pas | Code |
|---|---|---|---|
| catalog | charger et valider au démarrage les fiches `catalog/univers/*.json` et `catalog/medias/*.json` | appeler une source externe ; lire les abonnements | `io.argos.catalog` (`CatalogueDeFiches`, `ControleExemples`), `io.argos.catalog.univers` (`CatalogueUnivers`, `ValidateurUnivers`), `io.argos.catalog.media` (`CatalogueMedias`, `ValidateurMedias`) |
| ingestion | appeler TMDB (recherche, détails, crédits, dates de sortie, offres, vidéos) avec la clé en secret et un débit borné ; appeler MusicBrainz (recherche, artistes, labels, éditions) par une file à une requête par seconde, avec un cache de 30 jours ; lire les flux des médias | décider d'un rattachement ; journaliser la clé ou le contact ; contourner la file ; dépendre d'un autre paquet de source | `io.argos.ingestion` (socle commun : `AppelBorne`, `EtatSource`, `ErreurSource`, `SanteSource`, `AdresseSource`, `AccesSource`, `DebitSortant`), `io.argos.ingestion.tmdb` (`ClientTmdb`, `LecteurTmdb`, `SanteTmdb`), `io.argos.ingestion.musicbrainz` (`ClientMusicBrainz`, `CacheMusicBrainz`, `LecteurMusicBrainz`, `SanteMusicBrainz`) |
| entites | copie locale, résolution et recherche, options d'un suivi, collecte des sorties et des disponibilités, collecte des parutions, éditions, crédits et labels de la musique, collecte des articles des médias, rattachement par deux indices, signalements, conservation | nommer un compte ; dépendre de `workspace` | `io.argos.entites` (`RegistreEntites`, `RechercheEntites`, `CollecteSorties`, `CollecteMusique`, `StockMusique`, `SourceMusicBrainz`, `CollecteEntites`, `RattachementArticles`, `EvenementsEntites`, `SignalementsEntites`) |
| workspace | accepter le filtre `ENTITE` et ses options dans un abonnement personnel, le refuser pour une équipe | interpréter une entité | `io.argos.workspace.subscription.SubscriptionService` |
| API & Security | recherche, détail, suivre, ne plus suivre, signalement réservé à l'exploitant ; dépliage du filtre et motifs ; éléments de « Actualités » | tirer un droit d'un suivi | `io.argos.api` (`EntitesResource`, `SuiviDesEntites`, `SuivisPersonnels`, `DepliageEntites`, `SignauxAbonnements`) |
| IHM — couche contenu | lire l'API, transposer une entité vers le modèle de vignette, porter les boutons « Suivre » et « Options » et le panneau d'options, afficher les mentions de TMDB, de JustWatch et de MusicBrainz en texte, proposer les formats d'édition d'un artiste ou d'un label | décider d'un état de suivi ou du seuil du nombre de personnes ; charger une image externe | `argos-ui/src/views/RechercheEntites.vue` (ouverte par le bouton « Entités du cinéma et des séries » de `GererActualiteView.vue`), `argos-ui/src/contenu/entites.ts`, `argos-ui/src/contenu/PanneauOptionsEntite.vue`, `argos-ui/src/api/entites.ts` |
| IHM — couche mise en page | dessiner la vignette d'entité dans les quatre mises en page, avec les icônes embarquées et les créneaux `action` et `options` | appeler l'API ; porter une commande | `argos-ui/src/mises-en-page` (`ListeEntites.vue`, `<mise en page>/ListeEntites<Nom>.vue`) |

[EXISTANT] Socle commun des sources externes (changement `mutualiser-clients-sources-externes`, ENT-19, ENT-20) : chaque client de source appelle sa source par `AppelBorne` (client de `ClientsHttp`, corps lu sous taille maximale, défaillances traduites en erreur de la source), tient son état dans un `EtatSource` dont le motif d'échec porte sa nature (locale, absence, échec), publie sa santé par `SanteSource` et contrôle son adresse au démarrage par `AdresseSource` (https exigé, http admis vers la machine locale). `DebitSortant` borne le débit sortant de TMDB et de France Travail. Un paquet de source (`tmdb`, `musicbrainz`, `francetravail`) ne dépend d'aucun autre : règle RS-3, `PaquetsDeSourceIndependantsTest`. Un passage de `CollecteMusique` s'arrête à l'échéance `argos.entites.musicbrainz.duree-max-passage` (une heure) et publie les entités restantes (§8.5, §8.6).

Dépendances de module : voir §5.6 (`entites → catalog`, `entites → ingestion`, `entites → signal` pour la place d'analyse commune, `api → entites`). `entites` ne lit aucun abonnement hors des fonctions `SECURITY DEFINER` de V43 (entités à collecter, comptes qui suivent). Le contrat n'offre aucune route pour modifier les options d'un suivi : l'IHM supprime puis recrée le suivi (fiche `entites-suivies`, E-Q36).

### 5.4.6 Baromètres du marché du travail (ARCH-0046)

Décision : [ARCH-0046](../adr/ARCH-0046-profil-emploi-et-indicateurs-officiels.md), acceptée. [EXISTANT] Le code décrit ci-dessous existe (`CollecteIndicateursTest`, `ClientMarcheTravailTest` ; fiche [`profil-emploi`](../../specifications/profil-emploi.md), exigences EMP-01 à EMP-09, ABO-12) ; le changement `barometres-emploi` est actif.

| Composant | Responsabilité | Ne doit pas | Code |
|---|---|---|---|
| catalog | publier le manifeste `emploi` (rubrique `marche`) et la liste des territoires de France (France, 18 régions, 101 départements) | appeler une source externe ; lire les abonnements | `io.argos.catalog.territoire` (`CatalogueTerritoires`), `catalog/profils/emploi.json` |
| ingestion | appeler l'API Marché du travail de France Travail (jeton `client_credentials`, sept ressources) à 8 appels par seconde au plus (`DebitSortant`), par le socle commun d'`ingestion` (§5.4.5), à une adresse contrôlée au démarrage, rendre un résultat typé par ressource | écrire une publication ; journaliser un métier ou un territoire | `io.argos.ingestion.francetravail` (`ClientMarcheTravail`, `ParametresMarcheTravail`, `SanteMarcheTravail`) |
| emploi | tenir la copie du ROME, collecter chaque couple une fois par passage, conserver les publications, lire la dernière valeur et la période précédente de même durée, compter les comptes d'un baromètre avec le seuil de 5 | nommer un compte ; calculer un indicateur | `io.argos.emploi` |
| workspace | accepter le filtre `BAROMETRE` dans un abonnement personnel, le refuser pour une équipe | interpréter un baromètre | `io.argos.workspace.subscription.SubscriptionService` |
| API & Security | recherche de métiers, territoires, suivre, ne plus suivre, liste des suivis ; éléments du thème « Emploi » de « Actualités » ; exclusion des baromètres des signaux | tirer un droit d'un suivi ; ranger un baromètre dans « Ma veille » | `io.argos.api` (`BarometresResource`, `SuiviDesBarometres`, `SuivisPersonnels`, `ControleBarometresDuModule`), `io.argos.api.veille` (`ElementsEmploi`, `MarcheVue`) |
| IHM | vignettes « Suivre le marché » dans « Gérer l’actualité », quatre mises en page, mention « Source : France Travail » en texte | appeler un autre point que `/api/v1/emploi` ; porter une commande dans une mise en page | `argos-ui/src/views/SuiviMarche.vue`, `argos-ui/src/mises-en-page/ListeBarometres.vue` |

Dépendances de module : voir §5.6 (`emploi → catalog`, `emploi → ingestion`, `api → emploi`). Propriété des tables : §5.3.1. Tâche planifiée `emploi-collecte-indicateurs` et frontière `CollecteIndicateurs.collecter` : §8.5 ; migration V51 : §8.7.

## 5.5 Règles de dépendance

1. le domaine ne dépend pas des SDK externes ;
2. les adapters dépendent des ports, jamais l’inverse ;
3. l’AI Gateway est le seul composant autorisé à appeler le fournisseur LLM ;
4. les contrôleurs Quarkus ne parlent pas directement à la base ;
5. les événements externes sont normalisés avant usage métier ;
6. les préférences personnelles sont séparées des politiques d’autorisation ;
7. les mécanismes techniques partagés (contexte RLS, transaction, JDBC, erreurs du domaine, appelant, limiteur de débit) vivent dans le noyau commun `io.argos.commun`, autorisé à tous les modules et sans dépendance vers eux (ARCH-0053) ; aucune règle métier ni aucun nom de table n'y entre.

## 5.6 C4 Code

Le socle `argos-server/` matérialise chaque composant de §5.2 par un paquet Java `io.argos.<module>` (par exemple `impact` pour `impact-engine`, `ingestion` pour `source-ingestion`). Les dépendances autorisées entre modules sont vérifiées par `argos-server/src/test/java/io/argos/architecture/ModuleBoundariesTest.java`, dont la table `ALLOWED` est la liste fermée des modules : toute classe de `io.argos` réside dans un paquet de premier niveau qui y figure, sinon le test échoue (règle `chaqueClasseResideDansUnModuleDeclare`, prouvée contre une classe factice par `laRegleRefuseUnModuleNonDeclare`). Un nouveau module, ou une nouvelle dépendance entre modules, s'ajoute à la table dans la pull request qui l'introduit. Aucun test ne vérifie qu'une dépendance autorisée est utilisée : `inventory` → `workspace` n'a aucun usage Java et ne sert qu'à la lecture de la vue `espace_nom_public`. Table :

| Module | Peut dépendre de |
|---|---|
| `api` | `workspace`, `catalog`, `inventory`, `signal`, `vulnintel`, `releaseradar`, `regintel`, `impact`, `alerting`, `projectintel`, `audit`, `entites`, `emploi` |
| `mcp` | `workspace`, `catalog`, `inventory`, `signal`, `vulnintel`, `releaseradar`, `regintel`, `impact`, `alerting`, `audit` |
| `alerting` | `impact`, `workspace`, `aigateway`, `regintel` |
| `impact` | `signal`, `releaseradar`, `inventory`, `aigateway`, `catalog` |
| `regintel` | `catalog`, `aigateway`, `ingestion`, `scm` |
| `signal` | `ingestion`, `catalog`, `aigateway` |
| `inventory` | `workspace`, `catalog`, `scm` |
| `projectintel` | `inventory`, `scm` |
| `vulnintel` | `signal` |
| `releaseradar` | `catalog` |
| `catalog` | `workspace` (`LectureMembres`) |
| `entites` | `catalog` (fiches de médias), `ingestion` (récupération et lecture des flux), `signal` (place d'analyse `PlacesAnalyse`, R-19 ; arête à remplacer si la place passe dans un module technique) ; l'arête `catalog` sert les fiches d'univers (`catalog.univers`) ; le transport de TMDB est `ingestion.tmdb` (`ClientTmdb`) et celui de MusicBrainz `ingestion.musicbrainz` (`ClientMusicBrainz`) ; les adaptateurs des ports `RechercheExterne` et `ResolutionEntites` sont `entites.SourceTmdb` et `entites.SourceMusicBrainz` |
| `emploi` | `catalog` (territoires de France, lus par `CatalogueTerritoires`), `ingestion` (client de l'API Marché du travail, `ClientMarcheTravail`) ; aucune lecture des abonnements hors des fonctions `SECURITY DEFINER` de V51 |
| `aigateway` | `audit` |
| `workspace`, `ingestion`, `scm`, `audit` | aucun module |
| `observabilite`, `horloge`, `execution`, `conservation`, `commun` (techniques, transverses) | aucun module métier ; tout module peut en dépendre ; `commun` ne dépend d'aucun module |

Les modules techniques transverses (table `TRANSVERSES` de `ModuleBoundariesTest`) ne portent aucun code métier et ne dépendent d'aucun module métier ; ils peuvent dépendre les uns des autres. Seul `commun` lit le JDBC : aucune classe d'un autre module transverse ne dépend de `java.sql` (règle RM-1 de `ModuleBoundariesTest`, prouvée par une classe d'exemple). La couche `api` n'applique pas la règle d'atteinte des versions : aucune de ses classes n'appelle une méthode de `impact.MatchRules` (règle RM-2 de `ModuleBoundariesTest`, prouvée par une classe d'exemple), le type `MatchRules.Level` restant lisible comme champ de vues ; l'atteinte et la consigne de mise à jour d'« Ma veille » sont rédigées par `impact.ActionMiseAJour`, d'après l'impact enregistré. Le signal en attente lu dans une file de traitement différé, les règles communes de ces files (abandon gardé par la date de demande, décompte par état, dont chaque module propriétaire écrit l'instruction qui nomme sa table) et leur jauge de profondeur sont portés par `signal` (`SignalEnAttente`, `FileAttente`, `JaugesFile`), dont dépendent déjà `impact` et `vulnintel`. `observabilite` tient la corrélation des journaux, le filtre des jetons, l'observation des tâches planifiées, leur contrôle de santé (ADR-0036, §8.6), les jauges ventilées par état et les erreurs imprévues retenues aux frontières (§8.5) ; `horloge` produit le `Clock` commun (§8.16) ; `execution` fournit l'exécuteur borné possédé par un bean CDI (§8.5), qui propage la corrélation d'`observabilite`, publie les événements à leurs observateurs asynchrones et tient le délai croissant entre les tentatives d'une unité en échec ; `conservation` porte le contrat des règles de conservation et la purge quotidienne qui les applique (§8.5, DATA-0056), sans nommer aucune table.

Chaque module de la table a un `package-info.java` dont la phrase « Dépendances autorisées : … Vérifiées par `ModuleBoundariesTest` » la reprend : les modules cités, par leur nom, un sous-paquet ou une classe, sont ceux de sa ligne (le module lui-même et les modules transverses peuvent s'y citer en plus) ; un module métier sans dépendance écrit exactement « aucune. », un module transverse « modules techniques transverses seulement. » et `commun` « aucun module. ». Un fichier absent ou une phrase divergente fait échouer `ModuleBoundariesTest` (contrôle `chaquePackageInfoConcordeAvecLaTable`, prouvé par `ConcordancePackageInfoTest`), avec la phrase attendue dans le message.

Les paquets `ingestion`, `signal`, `vulnintel`, `scm`, `inventory`, `impact`, `workspace`, `audit` et `api` portent la chaîne sécurité du POC (changement `formaliser-chaine-securite-poc`) ainsi que les comptes, les espaces et les rôles (changement `gerer-comptes-et-acces`) ; `catalog`, `workspace.preference` et `api` portent le catalogue des profils et des mises en page et les préférences utilisateur (§5.4.1) ; `mcp` porte le serveur MCP (changement `exposer-serveur-mcp`), qui lit le référentiel des standards, le calendrier des sorties et les fiches réglementaires par les points d'extension `catalog.standard`, `releaseradar` et `regintel` ; `ingestion.web`, `signal.web` et `impact` portent la veille RSS/Atom et les pages surveillées (changement `collecter-veille-rss-web`, BE-0028) ; `signal.analyse` (`PlacesAnalyse`, `DemandesParCompte`) borne les analyses simultanées des contenus de `signal.web` et `signal.opportunite` et les demandes d'un compte (risque R-19, §8.3) ; `alerting` porte les alertes et les résumés (changement `diffuser-alertes-et-digests`) ; `signal.recherche` (`RechercheVeille`) porte la recherche plein texte et ses filtres, `impact` (`ProjetsConcernes`) complète chaque élément trouvé des projets visibles qu'il concerne, `api.recherche` et `workspace.vue` portent le point d'accès et les vues enregistrées, et l'outil MCP `search_signals` emploie la même requête (changement `rechercher-et-filtrer`) ; `catalog.standard`, `releaseradar`, `impact` (`RadarProjets`, `SuggestionsRadar`) et `alerting` (`RappelsRadar`) portent le référentiel des standards, le radar des sorties et les suggestions de l'IA (changements `construire-radar-et-standards` et `alimenter-inventaire-et-completer-ihm`, §8.15) ; `impact` lit le référentiel de `catalog` pour la dette de version et les annonces ; `aigateway` porte la passerelle IA (changement `encadrer-appels-ia`), appelée par `alerting`, `signal.web`, `impact` et `regintel` par son seul contrat, l'adaptateur Ollama et les quotas restant internes (règle `seuleLaPasserelleConnaitLeFournisseur`) ; `projectintel`, `scm` et `api` portent l'activité des projets (changement `mesurer-activite-projets`) ; `catalog.profil`, `workspace.suivi`, `ingestion.culture`, `signal.opportunite`, `impact` et `alerting` (`RappelsOpportunites`) portent le profil de veille `artiste` (changement `ajouter-profil-artiste`, §5.4.2) ; `ingestion.legi`, `catalog.dictionnaire`, `regintel`, `scm` (`DemandesEvolution`), `alerting` (`RappelsReglementaires`) et `api.reglementaire` portent la veille réglementaire (changement `suivre-veille-reglementaire`, §5.4.3) ; les autres paquets ne contiennent aucun code métier.

### Classes à connaître

Les diagrammes de classes suivants montrent les types qu'un changement du serveur rencontre le plus souvent. Ils ne gardent que les membres utiles à la lecture ; la hiérarchie des erreurs est D-23 (§8.5) et la passerelle IA D-29 (§8.8).

#### D-27 — Collecter une source

```mermaid
classDiagram
    direction TB
    class SourceSynchronizer {
        +synchronize(sourceId) SyncReport
    }
    class SyncStore {
        état, curseur, traitements
    }
    class AdvisoryPersister {
        +persist(sourceId, runId, avis, position)
    }
    class AdvisoryFeed {
        <<interface>>
        +changesSince(position) List~FeedEntry~
        +fetch(entree) RawAdvisory
        +normalize(brut) NormalizedAdvisory
    }
    class AdvisorySink {
        <<interface>>
        +record(sourceId, avis) Outcome
    }
    class OsvAdvisoryFeed
    class HttpSourceClient
    class SignalRecorder

    SourceSynchronizer --> AdvisoryFeed : lit
    SourceSynchronizer --> SyncStore : reprend
    SourceSynchronizer --> AdvisoryPersister : confie l'avis
    AdvisoryPersister --> AdvisorySink : enregistre
    AdvisoryPersister --> SyncStore : avance le curseur
    AdvisoryFeed <|.. OsvAdvisoryFeed
    OsvAdvisoryFeed --> HttpSourceClient
    AdvisorySink <|.. SignalRecorder : module signal
```

`ingestion` ne dépend pas de `signal` : il déclare le port `AdvisorySink`, que `signal` réalise. Une nouvelle source d'avis réalise `AdvisoryFeed`, sans toucher à la reprise ni à l'enregistrement.

Les sources interrogées à la demande ou par passage (TMDB, MusicBrainz, France Travail) partagent un autre socle, ici montré sur TMDB :

```mermaid
classDiagram
    direction LR
    class ClientTmdb
    class AppelBorne {
        +envoyer(requete) Reponse
        +json(corps) JsonNode
    }
    class EtatSource~M~ {
        <<abstract>>
        +suivre(horloge, appel, journal) T
        +echecsConsecutifs() int
    }
    class EtatTmdb
    class DebitSortant {
        +prendre() boolean
    }
    class SanteTmdb
    class SanteSource {
        +reponse(nom, configure, etat)$ HealthCheckResponse
    }
    class ClientsHttp
    class LectureBornee

    ClientTmdb --> AppelBorne : délai et taille
    ClientTmdb --> DebitSortant : débit
    ClientTmdb --> EtatTmdb : réussites, échecs
    EtatSource <|-- EtatTmdb
    SanteTmdb --> EtatTmdb : lit
    SanteTmdb --> SanteSource : compose
    AppelBorne --> ClientsHttp : sans redirection
    AppelBorne --> LectureBornee : corps borné
```

`ClientsHttp` et `LectureBornee` appartiennent à `commun.http`. Marche à suivre : [Brancher une source externe](../../developer/serveur.md#brancher-une-source-externe).

#### D-28 — Contrôler l'appelant et ouvrir une transaction

```mermaid
classDiagram
    direction TB
    class Access {
        +authenticated() Caller
        +member(espaceId) Caller
        +contributor(espaceId) Caller
        +administrator(espaceId) Caller
        +operator() Caller
    }
    class CallerResolver {
        <<interface>>
        +current() Optional~Caller~
    }
    class OidcCallerResolver
    class Caller {
        <<record>>
        accountId
        espacesMembre
        espacesAdministres
        operator
    }
    class ContexteBase {
        +executer(contexte, travail) T
    }
    class Contexte {
        <<record>>
        compteId, sujet, email, espaceId
    }
    class Jdbc {
        +lister(sql, liaison, lecture) List~T~
        +unique(sql, liaison, lecture) Optional~T~
        +modifier(sql, liaison) int
    }

    Access --> CallerResolver : identifie
    CallerResolver <|.. OidcCallerResolver
    CallerResolver ..> Caller : rend
    ContexteBase ..> Contexte : applique
    Jdbc ..> ContexteBase : même type de travail
    Contexte ..> Caller : compteId vient de accountId
```

La ressource appelle `Access` avant toute écriture. Le service ouvre ensuite sa transaction par `ContexteBase.executer` : elle passe sous `argos_app` avec le compte en contexte, et la RLS filtre les lignes. Dans cette transaction, le SQL passe par les variantes statiques de `Jdbc` qui reçoivent la connexion. `Jdbc` injecté et employé seul ne pose aucun contexte : il sert aux traitements sans utilisateur. Le déroulé d'une requête est D-14 (§8.1).

## 5.7 Modèle métier conceptuel (D-05)

**Type : UML classDiagram. Portée : concepts du domaine nommés en §4.2 (P2), §5.4 et au glossaire (§12). Statut : [PROPOSITION], modèle conceptuel dont `IntelligenceItem`, `SecuritySignal`, `ReleaseSignal`, `ProjectActivity` et `ProjectImpact` sont des noms de modélisation absents du code.**

```mermaid
classDiagram
    class Workspace
    class Project
    class Repository
    class Source
    class IntelligenceItem
    class SecuritySignal
    class ReleaseSignal
    class ProjectActivity
    class ProjectImpact
    class Subscription {
        scope : TEAM ou PERSONAL
    }

    Workspace "1" o-- "0..*" Project : regroupe
    Workspace "0..1" o-- "0..*" Source : sources web de l'espace
    Project "1" -- "0..*" Repository : associé à
    Source "1" --> "0..*" IntelligenceItem : produit
    IntelligenceItem <|-- SecuritySignal
    IntelligenceItem <|-- ReleaseSignal
    Repository "1" --> "0..*" ProjectActivity : émet
    ProjectImpact "0..*" --> "1" IntelligenceItem : élément source
    ProjectImpact "0..*" --> "1" Project : projet affecté
```

Le diagramme ne représente que les concepts et relations écrits dans la documentation. [EXISTANT] Aucun de ces cinq noms n'est une classe ni une table de `argos-server`, `argos-ui` ou `argos-desktop` ; leur correspondance avec les tables (`signal`, `actualite`, `activite_*`, `project_impact`) est donnée en [§4.2](04-strategie-solution.md#42-principes) (P2). Un projet regroupe les dépôts qui lui sont rattachés ([DÉCISION] J6, [glossaire](12-glossaire.md)). [EXISTANT] Les sources d'avis (table `source`, migration V3) sont globales ; une source de veille web (`source_web`, migration V10) appartient à un espace (`espace_id`) ou à une personne (`proprietaire_id`). Points non établis, à valider :

- spécialisation `SecuritySignal` / `ReleaseSignal` de `IntelligenceItem` : §4.2 les cite comme concepts distincts, la généralisation est une hypothèse de modélisation ;
- `Subscription` n’est reliée à aucune entité d’autorisation (§5.4) ; son propriétaire (équipe ou utilisateur) est détaillé dans la fiche [`abonnements-veille`](../../specifications/abonnements-veille.md).

Les modèles détaillés par capacité sont maintenus dans les fiches de [`docs/specifications/`](../../specifications/README.md).
