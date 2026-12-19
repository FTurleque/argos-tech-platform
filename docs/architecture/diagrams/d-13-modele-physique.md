# D-13 — Modèle physique

Modèle physique de la base PostgreSQL d'Argos tel que le produisent les migrations Flyway `V1__socle.sql` à `V28__recherche_bornee.sql`, puis `V30__files_enrichissement_et_correlation.sql`, `V31__index_purges_conservation.sql`, `V33__vues_publiees_lectures_etrangeres.sql`, `V34__index_avis_impactants.sql`, `V35__index_cles_etrangeres_purgees.sql`, `V36__correlation_abandonnee.sql`, `V37__texte_reduit_des_avis.sql`, `V40__lecture_invitations_reservee_aux_administrateurs.sql`, `V41__theme_source_web.sql`, `V42__statistiques_des_sujets.sql`, `V43__entites_suivies.sql`, `V44__entites_musique.sql`, `V46__gravite_dans_signal_public.sql`, `V47__presentation_de_ma_veille.sql`, `V48__politiques_actualites_par_requete.sql`, `V49__resumes_ia_des_elements_de_veille.sql`, `V50__contenu_de_ma_veille.sql`, `V51__barometres_emploi.sql`, `V53__issue_ia_desactivee.sql`, `V54__chemin_de_recherche_fonctions_privilegiees.sql`, `V55__sources_editoriales_des_sujets.sql`, `V56__theme_d_affichage.sql`, `V57__profil_des_abonnements_et_profil_affiche.sql`, `V58__provenance_du_theme_des_sources.sql`, `V59__depart_d_un_espace_et_nom_pour_l_invite.sql` et `V60__noms_normalises_des_entites.sql` (V40 ne change que la politique `invitation_lecture` et la fonction `argos_compte_visible` ; V21, V27, V34 et V35 n'ajoutent ou ne retirent que des index, V31 des index et la vue `impact_version_citee_public`, V33 des vues publiées de lecture, V22 que des rôles, des droits, des politiques et la fonction `argos_hors_contexte_utilisateur`, V24 que des droits, une politique et la reprise qui efface les adresses non vérifiées de `compte.email`, V23 la vue `compte_nom_public`, V28 une fonction de recherche, V36 la colonne `abandonne_le` de `correlation_attente` et son index partiel, V37 la colonne `signal.summary_reduit` et un index partiel, V41 la colonne `source_web.theme`, son droit de colonne et sa politique de modification, V42 la table `sujet_statistique` et sa fonction de recalcul, V43 les cinq tables des entités suivies, V46 la colonne `gravite_rang` de la vue `signal_public`, V47 la colonne `presentation_veille`, V48 les politiques de lecture des actualités et deux fonctions de visibilité, V49 la table `ia_resume`, V50 la colonne `contenu_veille`, V51 les trois tables des baromètres de l'emploi, V53 la contrainte `ia_appel_issue_ck` de `ia_appel`, V54 le chemin de recherche `public, pg_temp` des fonctions `SECURITY DEFINER`, V55 la portée `CATALOGUE` de `source_web`, ses colonnes `cle_catalogue` et `sujets` et le périmètre d'actualité du catalogue, V56 la colonne `theme` de `workspace_preference_utilisateur`, V57 la colonne `profil` de `subscription` et la colonne `profil_affiche` de `workspace_preference_utilisateur`, V58 la colonne `source_web.theme_provenance` et son droit de colonne, V59 que la politique `appartenance_depart` et la fonction `argos_nom_espace_invite`, V60 les colonnes `nom_normalise` et `alias_normalises` d'`entite` et leurs index) ([`argos-server/src/main/resources/db/migration/`](/argos-server/src/main/resources/db/migration/)). Chaque entité porte ses clés et ses colonnes significatives ; la définition complète (types exacts, contraintes `CHECK`, index, fonctions, politiques RLS) reste celle des migrations. Le modèle métier conceptuel est D-05 (arc42 [§5.7](../arc42/05-vue-blocs.md)).

Conventions : `PK` clé primaire, `FK` clé étrangère, `UK` unicité ; un type suffixé `_arr` est un tableau PostgreSQL (`varchar(64)[]`, `integer[]`). Une ligne pointillée relie deux tables par une référence logique, sans clé étrangère. Les entités d'un autre bloc (`compte`, `espace`, `project`, `component`, `signal`) n'y sont répétées qu'avec leur clé.

## D-13.1 — Comptes, espaces et préférences (V2, V7, V11, V15, V24)

```mermaid
erDiagram
    compte {
        uuid id PK
        text sujet_oidc UK
        text nom_affiche
        text email "adresse vérifiée, posée à la connexion (V24)"
        boolean admin_plateforme
        timestamptz cree_le
    }
    espace {
        uuid id PK
        text nom
        uuid cree_par FK
        timestamptz cree_le
    }
    appartenance {
        uuid espace_id PK, FK
        uuid compte_id PK, FK
        text role "LECTEUR, CONTRIBUTEUR, ADMINISTRATEUR"
        timestamptz depuis
    }
    invitation {
        uuid id PK
        uuid espace_id FK
        text email
        text role
        text etat "EN_ATTENTE, ACCEPTEE, REVOQUEE"
        uuid invite_par FK
        uuid destinataire_id FK
        timestamptz expire_le
    }
    refus_acces {
        bigserial id PK
        uuid compte_id "sans clé étrangère"
        text sujet_oidc
        text ressource
        text motif
        timestamptz horodatage
    }
    workspace_preference_utilisateur {
        uuid compte_id PK, FK
        varchar mise_en_page
        varchar_arr profils_actifs
        varchar presentation_veille
        varchar contenu_veille
        varchar theme
        varchar profil_affiche
    }
    workspace_vue {
        uuid id PK
        uuid compte_id FK "UK avec nom"
        varchar nom
        jsonb criteres
    }
    suivi_profil {
        uuid compte_id PK, FK
        varchar profil PK
        varchar type_objet PK
        varchar_arr valeurs
    }
    suivi_rappels {
        uuid compte_id PK, FK
        varchar profil PK
        integer_arr jours
    }

    compte ||--o{ espace : "crée"
    espace ||--o{ appartenance : "regroupe"
    compte ||--o{ appartenance : "est membre"
    espace ||--o{ invitation : "émet"
    compte ||--o{ invitation : "invite ou reçoit"
    compte ||--o| workspace_preference_utilisateur : "choisit"
    compte ||--o{ workspace_vue : "enregistre"
    compte ||--o{ suivi_profil : "suit"
    compte ||--o{ suivi_rappels : "paramètre"
    compte |o..o{ refus_acces : "journalisé"
```

## D-13.2 — Chaîne sécurité : collecte, inventaire, impacts, abonnements (V3 à V6, V11, V17 à V20, V25, V26, V30, V36, V37)

```mermaid
erDiagram
    source {
        varchar id PK
        varchar label
        varchar state "NOMINAL, FAILING, DEGRADED"
        integer consecutive_failures
        timestamptz last_success_at
    }
    sync_cursor {
        varchar source_id PK, FK
        varchar position
        timestamptz updated_at
    }
    sync_run {
        uuid id PK
        varchar source_id FK "un seul RUNNING par source"
        varchar state "RUNNING, RETRYABLE, SUCCEEDED, FAILED"
        integer attempts
        timestamptz heartbeat_at
        timestamptz next_attempt_at
    }
    sync_attempt {
        uuid id PK
        uuid run_id FK
        integer attempt_no
        integer http_status
        varchar error_kind "TRANSIENT, PERMANENT"
        bigint retry_after_seconds
    }
    ingestion_failure {
        uuid id PK
        varchar source_id FK
        uuid run_id FK
        varchar external_id
        varchar reason
        text raw_content
    }
    ops_event {
        uuid id PK
        varchar kind
        varchar source_id FK
        timestamptz occurred_at
    }
    signal {
        uuid id PK
        varchar source FK "UK avec external_id"
        varchar external_id
        varchar title
        text summary_reduit "texte réduit du résumé (V37)"
        char content_hash
        char normalized_hash "empreinte normalisée (V18)"
        jsonb affected
        uuid current_version_id FK
        tsvector recherche "V11"
    }
    signal_version {
        uuid id PK
        uuid signal_id FK "UK avec version_no, UK avec content_hash, UK partielle avec normalized_hash (V18)"
        integer version_no
        char content_hash
        char normalized_hash "V18"
        text raw_content
    }
    signal_alias {
        uuid signal_id PK, FK
        varchar alias PK
    }
    signal_package {
        uuid signal_id PK, FK
        varchar package_key PK
        varchar ecosystem
    }
    enrichment {
        uuid signal_id PK, FK
        varchar source PK "NVD, KEV, EPSS, CERTFR"
        varchar reference PK
        jsonb data
    }
    enrichissement_attente {
        uuid signal_id PK, FK "file d'enrichissement (V25)"
        timestamptz demande_le
        integer tentatives
        timestamptz prochain_essai_le
        text derniere_erreur "1 000 caractères au plus"
        timestamptz abandonne_le "V30, nul si actif"
    }
    correlation_attente {
        uuid signal_id PK, FK "file de corrélation (V30)"
        timestamptz demande_le
        integer tentatives
        timestamptz prochain_essai_le
        text derniere_erreur "1 000 caractères au plus"
        timestamptz abandonne_le "V36, nul si actif"
    }
    espace {
        uuid id PK
    }
    compte {
        uuid id PK
    }
    project {
        uuid id PK
        uuid workspace_id FK
        varchar name
        varchar scm_provider "GITLAB, GITHUB"
        varchar scm_repository
        varchar scm_branch
        varchar sbom_job
        varchar sbom_path
        varchar manifest_paths
    }
    inventory {
        uuid project_id PK, FK
        varchar origin "SBOM, MANIFEST"
        timestamptz source_date
        varchar spec_version
        uuid import_id
        integer ignored_count "composants sans PURL (V17)"
        jsonb ignored_components "100 au plus (V17)"
        boolean recorrelation_pending "marqueur (V19)"
    }
    component {
        uuid id PK
        uuid project_id FK "UK avec package_key et version"
        varchar package_key
        varchar purl
        varchar version
        boolean transitive
    }
    inventory_import_failure {
        uuid id PK
        uuid project_id FK
        uuid repository_id FK "dépôt (V19)"
        varchar reason
        varchar source_ref
    }
    project_repository {
        uuid id PK
        uuid project_id FK "UK avec provider et repository"
        varchar provider "GITLAB, GITHUB"
        varchar repository
        varchar branch
        boolean principal "au plus un par projet"
    }
    repository_inventory {
        uuid repository_id PK, FK
        uuid project_id FK
        varchar origin "SBOM, MANIFEST"
        timestamptz source_date
        timestamptz imported_at
        varchar empreinte "empreinte du dernier import (V26)"
    }
    component_occurrence {
        uuid component_id FK "UK avec repository_id"
        uuid repository_id FK "nul : import manuel sans dépôt"
        uuid project_id FK
        boolean transitive
    }
    project_impact {
        uuid id PK
        uuid signal_id FK "UK avec project_id et component_id"
        uuid signal_version_id FK
        uuid project_id FK
        uuid workspace_id FK
        uuid component_id FK "nul si retiré (V20, SET NULL)"
        varchar level "EXACT, PROBABLE, A_VERIFIER"
        varchar state "OUVERT, CONFIRME, ECARTE, RESOLU (V20)"
        varchar package_key "instantané (V20)"
        varchar method
        jsonb provenance
    }
    project_impact_transition {
        uuid id PK
        uuid impact_id FK
        uuid workspace_id FK
        varchar from_state
        varchar to_state
        uuid actor_account_id FK "nul si système"
        boolean actor_system
        varchar reason
        timestamptz occurred_at
    }
    subscription {
        uuid id PK
        varchar scope "TEAM, PERSONAL"
        uuid owner_workspace_id FK
        uuid owner_user_id FK
        jsonb filters
        boolean mandatory
        varchar profil "PERSONAL seulement (V57)"
        varchar state "ACTIVE, SUSPENDED (V18)"
    }
    subscription_opt_out {
        uuid subscription_id PK, FK
        uuid user_id PK, FK
    }

    source ||--o| sync_cursor : "reprend depuis"
    source ||--o{ sync_run : "exécute"
    sync_run ||--o{ sync_attempt : "tente"
    source ||--o{ ingestion_failure : "rejette"
    sync_run |o--o{ ingestion_failure : "pendant"
    source |o--o{ ops_event : "signale"
    source ||--o{ signal : "publie"
    signal ||--|{ signal_version : "historise"
    signal ||--o{ signal_alias : "alias"
    signal ||--o{ signal_package : "affecte"
    signal ||--o{ enrichment : "enrichi par"
    signal ||--o| enrichissement_attente : "en attente d'enrichissement"
    signal ||--o| correlation_attente : "en attente de corrélation"
    espace ||--o{ project : "suit"
    project ||--o| inventory : "inventaire de référence"
    inventory ||--o{ component : "liste"
    project ||--o{ inventory_import_failure : "refus d'import"
    project ||--o{ project_repository : "regroupe (V19)"
    project_repository ||--o| repository_inventory : "dernier import"
    project_repository |o--o{ component_occurrence : "contient"
    component ||--|{ component_occurrence : "présent dans"
    project_repository |o--o{ inventory_import_failure : "échec du dépôt"
    signal ||--o{ project_impact : "cause"
    signal_version ||--o{ project_impact : "version corrélée"
    project ||--o{ project_impact : "concerne"
    component |o--o{ project_impact : "via"
    espace ||--o{ project_impact : "cloisonne"
    project_impact ||--o{ project_impact_transition : "historise (V20)"
    espace |o--o{ subscription : "socle TEAM"
    compte |o--o{ subscription : "PERSONAL"
    subscription ||--o{ subscription_opt_out : "quittée par"
    compte ||--o{ subscription_opt_out : "quitte"
```

`signal.current_version_id` référence la version courante dans `signal_version` (contrainte `signal_current_version_fk`, différée).

## D-13.3 — Alertes, journaux d'appels et passerelle IA (V8, V9, V12, V13, V20, V49, V53)

```mermaid
erDiagram
    compte {
        uuid id PK
    }
    signal {
        uuid id PK
    }
    alerte {
        uuid id PK
        varchar nature "IMMEDIATE, DAILY, WEEKLY, RAPPEL, ANNONCE"
        uuid compte_id FK
        varchar canal "EMAIL, DESKTOP"
        uuid signal_id FK
        timestamptz fin_periode
        varchar cle_radar "V12"
        varchar etat "EN_ATTENTE, ENVOYEE, EN_ECHEC, ANNULEE (V20)"
        integer tentatives
        timestamptz prochain_essai
    }
    resume_element {
        uuid compte_id PK, FK
        uuid signal_id PK, FK
        varchar frequence PK "DAILY, WEEKLY"
        varchar canal PK
        uuid alerte_id FK
    }
    mcp_appel {
        bigserial id PK
        uuid compte_id "sans clé étrangère"
        varchar outil
        jsonb parametres
        varchar issue
        timestamptz horodatage
    }
    ia_prompt {
        varchar tache PK
        integer version PK
        varchar empreinte
    }
    ia_appel {
        bigserial id PK
        varchar tache
        integer version_prompt
        varchar modele
        uuid espace_id "sans clé étrangère"
        varchar issue
        numeric cout_eur
        varchar empreinte_entrees
    }
    ia_quota_jour {
        date jour PK
        varchar portee PK
        integer appels
    }
    ia_resume {
        varchar nature PK
        uuid element_id PK "sans clé étrangère"
        integer version_prompt PK
        text resume
        varchar modele
        timestamptz cree_le
    }

    compte ||--o{ alerte : "destinataire"
    signal |o--o{ alerte : "alerte immédiate"
    compte ||--o{ resume_element : "attend"
    signal ||--o{ resume_element : "à résumer"
    alerte |o--o{ resume_element : "regroupe"
    compte |o..o{ mcp_appel : "journalisé"
    ia_prompt |o..o{ ia_appel : "tache et version"
```

## D-13.4 — Veille web, radar des standards et activité des projets (V10, V11, V12, V14)

```mermaid
erDiagram
    espace {
        uuid id PK
    }
    compte {
        uuid id PK
    }
    project {
        uuid id PK
    }
    component {
        uuid id PK
    }
    source_web {
        uuid id PK
        varchar portee "ESPACE, PERSONNELLE, CATALOGUE"
        uuid espace_id FK "UK avec adresse"
        uuid proprietaire_id FK
        varchar type "FLUX, PAGE"
        varchar adresse
        varchar etat "ACTIVE, EN_ERREUR"
        varchar theme "40 caractères au plus, nul sans thème"
        varchar theme_provenance "V58, A_RANGER, AUTOMATIQUE, CHOISI"
        timestamptz prochaine_collecte_le
        uuid cree_par FK "nul pour CATALOGUE"
        varchar cle_catalogue UK "V55, CATALOGUE seulement"
        text_arr sujets "V55, sujets publiés qui désignent la source"
    }
    actualite {
        uuid id PK "UK avec espace_id"
        uuid espace_id FK "UK avec empreinte"
        uuid proprietaire_id FK
        varchar empreinte "UK sans espace ni propriétaire, V55"
        varchar type "ARTICLE, CHANGEMENT_PAGE"
        varchar titre
        tsvector recherche "V11"
    }
    actualite_source {
        uuid actualite_id PK, FK
        uuid source_id PK, FK
    }
    actualite_impact {
        uuid id PK
        uuid actualite_id FK "FK composée avec workspace_id"
        uuid project_id FK
        uuid workspace_id FK
        varchar technologie
        varchar niveau "A_VERIFIER"
    }
    standard_technologie {
        uuid id PK
        uuid espace_id FK "UK avec cle"
        varchar cle
        varchar statut "ADOPT, TRIAL, ASSESS, HOLD"
        varchar version_recommandee
        varchar produit_cycle_vie
        uuid modifie_par FK
    }
    standard_historique {
        uuid id PK
        uuid standard_id FK
        uuid espace_id FK
        varchar statut
        varchar origine "SAISIE, SUGGESTION"
        uuid modifie_par FK
    }
    standard_suggestion {
        uuid id PK
        uuid espace_id FK
        varchar cle
        varchar statut
        varchar etat "EN_ATTENTE, ACCEPTEE, REJETEE"
        uuid decide_par FK
    }
    radar_parametres {
        uuid espace_id PK, FK
        integer_arr rappels_jours
        uuid modifie_par FK
    }
    cycle_vie_produit {
        varchar produit PK
        varchar etat "A_JOUR, EN_ERREUR"
    }
    cycle_vie {
        varchar produit PK, FK
        varchar cycle PK
        date fin_support_le
        boolean en_fin_support
    }
    dette_version {
        uuid id PK
        uuid project_id FK "UK avec component_id"
        uuid workspace_id FK
        uuid component_id FK
        varchar cle
        varchar version
        date fin_support_le
    }
    activite_compteur {
        uuid project_id PK, FK
        date jour PK
        varchar type PK
        integer valeur
    }
    activite_jalon {
        uuid project_id PK, FK
        varchar reference PK
        varchar etat "OUVERT, FERME"
        date echeance
    }
    activite_collecte {
        uuid project_id PK, FK
        varchar etat "A_JOUR, REPORTEE_QUOTA, ECHEC"
        timestamptz prochaine_collecte
    }

    espace |o--o{ source_web : "source d'espace"
    compte |o--o{ source_web : "source personnelle"
    source_web ||--o{ actualite_source : "reçoit"
    actualite ||--o{ actualite_source : "citée par"
    espace |o--o{ actualite : "périmètre"
    compte |o--o{ actualite : "périmètre"
    actualite ||--o{ actualite_impact : "rapprochée"
    project ||--o{ actualite_impact : "concerne"
    espace ||--o{ standard_technologie : "référentiel"
    standard_technologie ||--o{ standard_historique : "historise"
    espace ||--o{ standard_suggestion : "reçoit"
    espace ||--o| radar_parametres : "paramètre"
    cycle_vie_produit ||--o{ cycle_vie : "cycles"
    standard_technologie }o..o| cycle_vie_produit : "produit_cycle_vie"
    project ||--o{ dette_version : "dette"
    component ||--o| dette_version : "version en fin de support"
    project ||--o{ activite_compteur : "compte"
    project ||--o{ activite_jalon : "jalons"
    project ||--o| activite_collecte : "état de collecte"
```

## D-13.5 — Profil artiste et veille réglementaire (V15, V16)

```mermaid
erDiagram
    espace {
        uuid id PK
    }
    compte {
        uuid id PK
    }
    source_profil {
        uuid id PK
        varchar profil "UK avec adresse"
        varchar type "DATA_CULTURE, FLUX"
        varchar adresse
        varchar etat "CONDITIONS_A_VERIFIER, ACTIVE, EN_ERREUR"
        uuid conditions_verifiees_par FK
        uuid cree_par FK
    }
    opportunite {
        uuid id PK
        uuid source_id FK "UK avec empreinte"
        varchar empreinte
        varchar titre
        date date_limite
    }
    domaine_metier {
        uuid espace_id PK, FK
        varchar code PK
        varchar libelle
        uuid modifie_par FK
    }
    expert_domaine {
        uuid espace_id PK, FK
        varchar domaine PK, FK
        uuid compte_id PK, FK
    }
    regle_dictionnaire {
        uuid espace_id PK, FK
        varchar domaine PK, FK
        varchar type PK "NATURE, MINISTERE, NOR, CODE, MOT_CLE"
        varchar valeur PK
    }
    reg_parametres {
        uuid espace_id PK, FK
        integer_arr rappels_jours
    }
    texte_officiel {
        uuid id PK
        varchar identifiant UK
        varchar source "JORF"
        varchar nor
        varchar titre
        date date_publication
        date date_effet
    }
    reg_source {
        varchar id PK
        varchar etat "NOMINAL, DEGRADE"
        integer echecs_consecutifs
    }
    reg_collecte_jour {
        date jour PK
        varchar etat "COLLECTE, EN_ECHEC, ABANDONNE"
        integer tentatives
    }
    fiche_reglementaire {
        uuid id PK "UK avec espace_id"
        uuid texte_id FK "UK avec espace_id"
        uuid espace_id FK
        varchar etat_validation "EN_ATTENTE_VALIDATION, VALIDEE, REJETEE"
        varchar etat_suivi
        varchar resume_origine "IA, EXPERT, AUCUN"
        date date_effet
        uuid decide_par FK
    }
    fiche_domaine {
        uuid fiche_id PK, FK
        varchar domaine PK, FK
        uuid espace_id FK
        varchar origine "REGLE, IA, EXPERT"
        integer confiance
    }
    fiche_historique {
        uuid id PK
        uuid fiche_id FK
        uuid espace_id FK
        varchar action
        jsonb detail
        uuid auteur FK
    }

    source_profil ||--o{ opportunite : "publie"
    compte |o--o{ source_profil : "vérifie les conditions"
    espace ||--o{ domaine_metier : "définit"
    domaine_metier ||--o{ expert_domaine : "expertisé par"
    compte ||--o{ expert_domaine : "expert"
    domaine_metier ||--o{ regle_dictionnaire : "règles"
    espace ||--o| reg_parametres : "paramètre"
    texte_officiel ||--o{ fiche_reglementaire : "analysé dans"
    espace ||--o{ fiche_reglementaire : "cloisonne"
    fiche_reglementaire ||--o{ fiche_domaine : "rattachée à"
    domaine_metier ||--o{ fiche_domaine : "qualifie"
    fiche_reglementaire ||--o{ fiche_historique : "historise"
```

## D-13.6 — Statistiques des sujets suivables (V42)

```mermaid
erDiagram
    sujet_statistique {
        text sujet PK
        integer elements_30j
        integer comptes "0 ou au moins 5"
        timestamptz calcule_le
    }
    subscription {
        uuid id PK
    }
    subscription }o..o| sujet_statistique : "comptés par la fonction de recalcul"
```

`sujet_statistique` compte une ligne par sujet publié du catalogue : les éléments des 30 derniers jours et le nombre de comptes qui suivent le sujet par un abonnement personnel actif à filtre unique `SUJET`, remplacés à chaque recalcul. La table est une donnée de référence globale, sans RLS, lue par `argos_app` seul ; la fonction `SECURITY DEFINER` `argos_recalculer_statistiques_sujets`, exécutable par `argos_technique` seul, la remplit et écrit `comptes = 0` sous le seuil de 5 (SUJ-06). Le lien avec `subscription` est une référence logique, sans clé étrangère : le filtre `SUJET` vit dans le champ `filters`. L'index unique partiel `subscription_suivi_sujet_uk` (compte et sujet, abonnements personnels à filtre unique `SUJET`, tous états) garantit en base un seul suivi par compte et par sujet (INV-2).

## D-13.7 — Entités suivies (V43, V44)

```mermaid
erDiagram
    entite {
        text identifiant PK "source:identifiant"
        text source
        text type
        text nom
        text_arr alias
        text nom_normalise "V60, nom passé par TexteComparable.normaliser, nul tant que la copie n'est pas reprise"
        text_arr alias_normalises "V60, nul avec nom_normalise, un alias normalisé par alias"
        jsonb identifiants_externes
        timestamptz mis_a_jour_le
        timestamptz suivie_le "dernier passage d'un abonnement, conservation 90 jours"
        timestamptz parutions_collectees_le "dernière collecte des parutions musicales"
    }
    entite_evenement {
        uuid id PK
        text entite FK
        text pays "2 lettres majuscules, XW pour le monde"
        text type_sortie "UK avec entite, type_evenement, reference, role et pays"
        date date_sortie
        text statut "ANNONCE, REPORTE, PASSE, RETIRE"
        timestamptz observe_le
        text type_evenement "SORTIE, PARUTION, EDITION, PARTICIPATION"
        text reference "MBID du groupe ou de l'édition, vide pour une sortie"
        text titre
        text format "VINYLE, CD, CASSETTE, NUMERIQUE, AUTRE"
        text label
        text role "INVITE, PRODUCTION, COMPOSITION, ARRANGEMENT, ou vide"
        text precision_date "JOUR, MOIS, ANNEE"
        boolean restitue "faux pour la première collecte"
    }
    cache_musicbrainz {
        uuid id PK
        text mbid "UK avec ressource"
        text ressource
        text reponse
        timestamptz lu_le "purge à 30 jours"
    }
    entite_evenement_historique {
        uuid id PK
        uuid evenement_id FK
        date date_avant
        date date_apres
        timestamptz observe_le
    }
    entite_article {
        uuid element_id PK "avec entite"
        text entite PK, FK
        text_arr indices "deux au moins"
        timestamptz rattache_le
    }
    entite_signalement {
        uuid id PK
        uuid element_id
        text entite FK
        text media "média de l'article signalé"
        text titre "titre signalé, gardé après la purge de l'article"
        text motif "1 à 200 caractères"
        timestamptz signale_le
    }
    entite_lien {
        text parent PK, FK
        text enfant PK, FK
        text fonction PK "INTERPRETATION, REALISATION, SCENARIO, COMPOSITION, DOUBLAGE, ou vide"
        timestamptz observe_le
    }
    entite_disponibilite {
        uuid id PK
        text entite FK "UK avec pays, fournisseur et offre"
        text pays "2 lettres majuscules"
        integer fournisseur
        text offre "FLATRATE, ADS, RENT, BUY"
        text plateforme
        text lien "page de TMDB, http(s)"
        timestamptz repere_le "première observation"
        timestamptz vu_le "dernière observation"
    }
    entite_video {
        uuid id PK
        text entite FK "UK avec site et cle"
        text site "YouTube ou Vimeo"
        text cle "identifiant simple"
        text nom
        text lien "construit par Argos"
        timestamptz publie_le
        timestamptz observe_le
    }
    media_article {
        uuid id PK
        text media "identifiant de la fiche locale, UK avec cle"
        text cle "empreinte de l'élément du flux"
        text titre
        text extrait "300 caractères au plus"
        text lien "http(s)"
        timestamptz publie_le
        text rapporte_par "nom du média"
        timestamptz collecte_le
    }
    entite ||--o{ entite_evenement : "date"
    entite_evenement ||--o{ entite_evenement_historique : "historise"
    entite ||--o{ entite_article : "rattache"
    entite ||--o{ entite_signalement : "signalée"
    entite ||--o{ entite_lien : "regroupe (parent)"
    entite ||--o{ entite_lien : "est regroupée (enfant)"
    entite ||--o{ entite_disponibilite : "disponible"
    entite ||--o{ entite_video : "bande-annonce"
```

`entite` porte la copie locale minimale d'une entité suivie, identifiée par `<source>:<identifiant>` (INV-1), avec son nom et ses alias normalisés pour la recherche (V60 : index `entite_nom_normalise` de l'ordre des noms en collation « C », index partiel `entite_nom_a_normaliser` des copies à reprendre par la tâche `entites-reprise-noms`) ; la source et le type sont des codes que Java valide, sans liste fermée en base. `entite_evenement` est unique par entité, type d'événement, référence, rôle, pays et type de sortie (INV-2, INV-5, INV-6) : un report modifie la ligne et ajoute une ligne d'historique. La table porte aussi (V44) les parutions de la musique (`PARUTION`, `EDITION`, `PARTICIPATION`) à côté des sorties du cinéma (`SORTIE`, référence vide) ; `restitue` est faux pour ce que la première collecte d'une entité enregistre, et `precision_date` dit si la date de MusicBrainz était complète. `cache_musicbrainz` garde la réponse de MusicBrainz par identifiant et par ressource, remplacée à chaque lecture et purgée à 30 jours (ENT-17) ; elle ne porte aucun lien avec les autres tables et appartient à `ingestion`. `entite_lien` relie une collection, une société ou une personne à ses œuvres observées chez TMDB (index `entite_lien_enfant` pour le sens inverse), une ligne par fonction (ENT-07) ; `entite_disponibilite` garde chaque offre de visionnage par pays, fournisseur et offre avec sa première observation `repere_le` (ENT-06) ; `entite_video` garde les liens externes de bandes-annonces, que la base limite à YouTube et Vimeo. `media_article` garde l'article d'un média collecté par son flux (ENT-08) : unique par média et clé, extrait borné à 300 caractères, lien http(s), nom du média qui le rapporte. `entite_article.element_id` désigne l'article collecté (`media_article.id`), sans clé étrangère : l'article peut être purgé avant son rattachement. `entite.suivie_le` date le dernier passage d'un abonnement, actif ou suspendu (fonction `argos_marquer_entites_suivies`) ; la règle `entites-non-suivies` supprime la copie d'une entité sans abonnement depuis 90 jours. `entite_signalement` copie le média et le titre de l'article signalé : la liste des titres signalés d'un média survit à la purge de l'article (`articles-medias`, 90 jours). Quatre fonctions SECURITY DEFINER lisent les abonnements sans rendre aucun compte : `argos_entites_a_collecter`, `argos_suiveurs_entites` (seuil de 5 comptes distincts, univers et médias seulement), `argos_marquer_entites_suivies` et `argos_entites_non_suivies`, exécutables par le seul rôle technique. L'index `media_article_media_collecte` sert la lecture des articles d'un média. Les neuf tables d'entités ne portent ni espace ni compte : elles sont hors RLS, et `argos_app` n'a aucun droit sur elles ; le module `entites` les lit et les écrit sous le rôle technique.

## D-13.8 — Baromètres du marché du travail (V51)

```mermaid
erDiagram
    rome_metier ||--o{ rome_appellation : "code_rome"
    rome_metier {
        text code_rome PK "une lettre et quatre chiffres"
        text intitule
        text intitule_recherche "sans accent ni majuscule"
        text version "version du fichier importé"
    }
    rome_appellation {
        bigint id PK
        text code_rome FK
        text appellation
        text appellation_recherche
        text version
    }
    emploi_publication {
        uuid id PK
        text code_rome "unique avec territoire, indicateur et période"
        text territoire "FR, REG-code ou DEP-code"
        text indicateur "sept indicateurs publiés"
        date periode_debut
        date periode_fin
        numeric valeur_nombre "ou valeur_texte"
        text valeur_texte
        text unite "salaire seulement"
        date publie_le
        timestamptz corrige_le
        timestamptz collecte_le "dernière lecture, conservation"
    }
```

`rome_metier` et `rome_appellation` portent la copie versionnée du ROME, remplacée en une transaction à chaque import (EMP-02). `emploi_publication` garde un indicateur publié par France Travail pour un couple métier-territoire et une période : une nouvelle période ajoute une ligne, une correction de la source remplace la valeur de la même période et date `corrige_le` (INV-8, EMP-04) ; `collecte_le` est l'instant de la dernière lecture et sert la conservation de deux ans (G-Q73). Aucune clé étrangère ne relie une publication au référentiel, pour qu'un métier retiré du ROME garde ses publications. Deux fonctions SECURITY DEFINER lisent les abonnements sans rendre aucun compte : `argos_barometres_a_collecter` (couples désignés par un abonnement personnel actif) et `argos_suiveurs_barometres` (seuil de 5 comptes distincts, EMP-07), exécutables par le seul rôle technique. Les trois tables ne portent ni espace ni compte : elles sont hors RLS, `argos_app` n'a aucun droit sur elles et le module `emploi` les lit et les écrit sous le rôle technique.

## Cloisonnement

Les politiques RLS, appliquées sous le rôle `argos_app` (SEC-0055, migration V2), couvrent les tables : `compte`, `espace`, `appartenance`, `invitation` (V2) ; `project`, `inventory`, `component`, `inventory_import_failure` (V4) ; `project_impact` (V5), `project_impact_transition` (V20) ; `subscription`, `subscription_opt_out` (V6) ; `workspace_preference_utilisateur` (V7) ; `alerte`, `resume_element` (V8) ; `source_web` (V10), `actualite`, `actualite_source`, `actualite_impact` (V10, réécrites en V48 sur des tableaux d'espaces et de sources lisibles calculés une fois par requête) ; `workspace_vue` (V11) ; `standard_technologie`, `standard_historique`, `standard_suggestion`, `radar_parametres`, `dette_version` (V12) ; `activite_compteur`, `activite_jalon`, `activite_collecte` (V14) ; `suivi_profil`, `suivi_rappels` (V15) ; `domaine_metier`, `expert_domaine`, `regle_dictionnaire`, `reg_parametres`, `fiche_reglementaire`, `fiche_domaine`, `fiche_historique` (V16) ; `project_repository`, `repository_inventory`, `component_occurrence` (V19) ; `ia_resume` (V49, lecture seule pour `argos_app`, alignée sur l'actualité visible ou l'avis public).

Les tables de la collecte des avis (`source`, `sync_*`, `ingestion_failure`, `ops_event`, `signal*`, `enrichment`, `enrichissement_attente`, `correlation_attente`), du calendrier des produits (`cycle_vie*`), des statistiques des sujets (`sujet_statistique`), des entités suivies (`entite*`, sans aucun droit pour `argos_app`), des sources du profil artiste (`source_profil`, `opportunite`) et de la collecte réglementaire (`texte_officiel`, `reg_source`, `reg_collecte_jour`) sont communes à tous les espaces. `refus_acces`, `mcp_appel`, `ia_prompt`, `ia_appel` et `ia_quota_jour` sont des journaux et compteurs internes, écrits sous l'utilisateur de connexion, sur lesquels `argos_app` n'a aucun droit.
