# Fiche capacité : `inventaire-sbom`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `INV` |
| Spec de référence | [`/openspec/specs/inventaire-sbom/spec.md`](/openspec/specs/inventaire-sbom/spec.md) |
| Changements archivés | [`2026-11-20-formaliser-chaine-securite-poc`](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/specs/inventaire-sbom/spec.md) (INV-01 à INV-06) ; [`2026-11-20-automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/specs/inventaire-sbom/spec.md) (INV-07 à INV-10) ; [`2026-11-25-isoler-erreurs-aux-frontieres`](/openspec/changes/archive/2026-11-25-isoler-erreurs-aux-frontieres/proposal.md) (INV-11, archivé) ; [`2026-11-26-alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md) (INV-12, INV-13, archivé) ; [`2026-11-27-retenir-importer-et-paginer`](/openspec/changes/archive/2026-11-27-retenir-importer-et-paginer/proposal.md) (INV-14, INV-09 modifiée, archivé) |
| Changement archivé du 2026-12-27 | [`preciser-obsolescence-et-refus-de-l-inventaire`](/openspec/changes/archive/2026-12-27-preciser-obsolescence-et-refus-de-l-inventaire/proposal.md) (INV-03, INV-05, INV-06, INV-12, INV-13 et INV-17 modifiées) ; [`preciser-lien-des-rappels-et-priorite-de-la-sbom`](/openspec/changes/archive/2026-12-27-preciser-lien-des-rappels-et-priorite-de-la-sbom/proposal.md) (INV-08 modifiée) |
| Statut de la capacité | **livrée**, implémentée dans `argos-server` : paquets `io.argos.scm`, `io.argos.inventory` |
| Composants (arc42 §5) | `inventory`, `scm-connector`, adaptateur PostgreSQL |
| Autres changements archivés | [`2026-12-02-borner-memoire-lecture-inventaire`](/openspec/changes/archive/2026-12-02-borner-memoire-lecture-inventaire/proposal.md) (INV-18, archivé) ; [`2026-12-07-borner-imports-inventaire`](/openspec/changes/archive/2026-12-07-borner-imports-inventaire/proposal.md) (INV-16, INV-17, archivé) ; [`2026-12-07-restreindre-rattachement-depots`](/openspec/changes/archive/2026-12-07-restreindre-rattachement-depots/proposal.md) (INV-15, archivé) |

Les exigences INV-01 à INV-18 portent le statut [EXIGENCE] dans la spec de référence : leur changement est archivé et chaque exigence est prouvée par un test versionné (décision du porteur du projet), cité dans la section « Traçabilité ». Dans cette fiche, une ligne qui énonce une exigence, ou une entrée, une sortie, un acteur ou une règle qui en dérive, porte le statut [EXIGENCE] ; un fait que la spec ne porte pas et qui est observé dans le code porte [EXISTANT] avec sa preuve versionnée ; seule la cible « couverture SBOM des projets pilotes » de la section « Qualités mesurables » reste [PROPOSITION], faute de preuve.

## Objectif

Répondre de façon fiable à la question « quels composants, et dans quelles versions, chaque projet embarque-t-il ? », dépendances transitives comprises, pour permettre la corrélation déterministe. Source : BE-0058 (contexte).

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| CI de la branche principale des projets suivis | produit la SBOM CycloneDX | [DÉCISION] — BE-0058 (Accepté), section « Décision » ; cette CI est extérieure à ARGOS et aucune preuve versionnée ne montre sa production sur un projet suivi |
| GitLab / GitHub (via `scm-connector`) | donne accès aux SBOM et manifestes | [EXIGENCE] — INV-07 (interrogation de la forge en lecture seule), INV-01 ; arc42 §5.3 ; baseline v2.3 §2.4 |
| Utilisateur technique, Tech Lead | consultent l'inventaire et sa fraîcheur | [EXIGENCE] — INV-03, INV-06 (utilisateur autorisé) ; arc42 §1.3 |
| Administrateur d'espace | crée les projets de son espace, leur rattache et en détache des dépôts | [EXIGENCE] — INV-12 ; décision du porteur du projet, 2026-11-26 |
| Contributeur d'espace (ou administrateur) | importe une SBOM ou des manifestes, relance l'import depuis les dépôts du projet | [EXIGENCE] — INV-13 ; décision du porteur du projet, 2026-11-26 |

## Périmètre et exclusions

- **Inclus** : import de la SBOM de la branche principale, PURL et versions, dépendances transitives, âge de l'inventaire, repli sur les manifestes, rejet d'une SBOM non conforme.
- **Exclu** : génération de la SBOM (responsabilité de la CI des projets), Dependency-Track (ADR-0012, optionnel), analyse de licences, autres branches que la branche principale.

## Préconditions et déclencheurs

- Le projet est suivi et rattaché à au moins un dépôt (glossaire « Repository »). [DÉCISION — porteur du projet, 2026-11-19 ; J6] Un projet peut regrouper plusieurs dépôts ; son inventaire est l'union des inventaires de ses dépôts (INV-10 du changement [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/proposal.md), [EXIGENCE]). Le code rattache à un projet zéro, un ou plusieurs dépôts, dont au plus un principal (table `project_repository`, migration V19 ; `io.argos.inventory.ProjectDirectory`) ; les projets antérieurs reçoivent leur dépôt principal à la migration [EXISTANT — volet B, 2026-11-19]. L'administrateur de l'espace crée un projet, lui rattache un dépôt et en détache un par l'API REST et par la vue d'inventaire d'`argos-ui` ; le premier dépôt rattaché devient le dépôt principal (INV-12 du changement [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md), [EXIGENCE]). Un projet n'est ni renommé ni supprimé.
- Déclencheur de l'import : [DÉCISION — porteur du projet, 2026-11-19 ; J3, Q-INV-1] interrogation périodique, quotidienne et configurable, des dépôts GitHub/GitLab configurés, en réutilisant la récupération existante de `scm-connector` ; import manuel par un contributeur ou un administrateur de l'espace, par l'API REST et la vue d'inventaire (envoi d'une SBOM, de manifestes, ou relance de l'import depuis les dépôts du projet ; INV-13, [EXIGENCE]) ; aucun point d'entrée entrant (pas de webhook). Exigences INV-07 et INV-08 [EXIGENCE]. Le passage quotidien est la tâche `inventory-import-quotidien` (`io.argos.inventory.ImportPlanifie`, `cron` `argos.inventory.import.cron`, 03:00 par défaut, fuseau `argos.alerting.fuseau`, `SKIP`), désactivée dans le profil de test et exécutée toutes les 5 secondes dans la pile E2E, contre des forges simulées (`ARGOS_INVENTORY_IMPORT_CRON=*/5 * * * * ?` ; la campagne de performance la met à `off`) [EXISTANT — volet B].

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Entrée : SBOM CycloneDX | composants, PURL, versions, graphe de dépendances, date | document CycloneDX JSON exploitable, schéma 1.5 ou 1.6 (décision du 2026-11-16, Q-7) | [EXIGENCE] — INV-01 |
| Entrée : manifeste de dépendances | dépendances déclarées | utilisé seulement sans SBOM | [EXIGENCE] — INV-04 |
| Sortie : inventaire du projet | composants, PURL, version, direct/transitif, origine (SBOM ou manifeste), date de la source | un inventaire de référence par projet | [EXIGENCE] — INV-01 à INV-04 |
| Sortie : échec d'import | motif | consultable | [EXIGENCE] — INV-05 |
| Sortie : composants signalés à l'import | nombre total des composants écartés faute de PURL ; nom, groupe, version et motif (`SANS_PURL` : aucun PURL déclaré ; `PURL_INVALIDE` : PURL illisible) des 100 premiers | restitués avec l'inventaire (`ignoredCount`, `ignoredComponents` de `GET /api/v1/projects/{projectId}/inventory`) et affichés dans la vue d'inventaire d'`argos-ui`, web et desktop (section « Composants ignorés ») ; remplacés à chaque import | [DÉCISION] porteur du projet, 2026-11-18 (D6) et 2026-11-19 (E4) |
| Sortie : projets visibles | identifiant, espace (identifiant et nom) et nom de chaque projet des espaces de l'utilisateur, par nom de projet, nom d'espace puis identifiant ; nombre total | `GET /api/v1/projects`, liste paginée (`page` à partir de 0, `size` de 1 à 200, défaut 50, ramenés aux bornes) ; liste de choix « Projet » de la vue d'inventaire d'`argos-ui` | [DÉCISION] porteur du projet, 2026-11-19 (F1) ; INV-06-S1 [EXIGENCE] ; bornes de pagination et tri [EXISTANT] — `io.argos.commun.Pagination` (`TAILLE_DEFAUT` 50, `TAILLE_MIN` 1), `InventoryQueries.MAX_PAGE_SIZE`, `InventoryQueries.projects` (`ORDER BY p.name, e.nom, p.id`), `chain/ConsultationInventaireTest#bornesDePagination` |
| Sortie : composants inventoriés paginés | nom (clé du paquet sans `pkg:<type>/`), version, PURL, dépendance directe, transitive ou inconnue, par nom, version puis identifiant ; nombre total | `GET /api/v1/projects/{projectId}/inventory/components`, mêmes bornes ; section « Composants inventoriés » de la vue d'inventaire, pages de 20 | [DÉCISION] porteur du projet, 2026-11-19 (F5) ; INV-06-S2 [EXIGENCE] ; bornes de pagination [EXIGENCE] — INV-06-S5 à INV-06-S8 ; tri [EXISTANT] — `InventoryQueries.COMPOSANTS_PAR_NOM` (`ORDER BY name, version NULLS FIRST, id`), `chain/ConsultationInventaireTest#triStableEntreDeuxAppels` |
| Sortie : dépôts du projet | pour chaque dépôt, le principal d'abord : forge, identifiant, branche, principal, origine, date de la source et date du dernier import réussi, dernier échec postérieur à ce dernier import (motif sans jeton, date) | `repositories` de `GET /api/v1/projects/{projectId}/inventory/summary` ; tableau « Dépôts du projet » de la vue d'inventaire d'`argos-ui` ; liste vide pour un projet sans dépôt | [EXIGENCE] — INV-10-S1, INV-07-S2 ; la restitution du dernier échec seulement s'il est postérieur au dernier import réussi est [EXISTANT] — `InventoryQueries.RepositorySummary`, `chain/ProjetMultiDepotsTest#inv10S2ImportRefusePourUnSeulDepot` |
| Sortie : dépôts d'un composant | dépôts du projet qui contiennent le composant (identifiant, forge, identifiant du dépôt) | `repositories` de chaque composant de `GET /api/v1/projects/{projectId}/inventory/components` ; colonne « Dépôts » de la vue d'inventaire pour un projet à plusieurs dépôts | [EXIGENCE] — INV-10-S1 ; vérifiée par `chain/ProjetMultiDepotsTest#inv10S1UnionDeDeuxDepots` |
| Entrée : SBOM récupérée sur la forge | octets et format reconnu à l'en-tête : CycloneDX JSON, CycloneDX XML, SPDX JSON (dont l'export du graphe de dépendances GitHub), SPDX étiquette-valeur, inconnu | seule une SBOM CycloneDX JSON (ou de format inconnu, alors soumise au contrôle CycloneDX) est importée ; un autre format reconnu est refusé avec un motif qui le nomme, l'inventaire en place est conservé | [EXISTANT] — `io.argos.scm.SbomDocument`, `InventoryService.importerProjet` ; le refus d'un document qui n'est pas du CycloneDX exploitable est [EXIGENCE] — INV-05 ; le refus nommé des formats SPDX et CycloneDX XML est [EXISTANT] — `InventoryService` (motif « SBOM <format> non acceptée »), `scm/QuotasEtFormatsForgeTest#formatsDeSbomReconnusSurLEntete`, `chain/ScmContractTest#sbomSpdxRefuseeAvecMotifEtInventaireConserve` (SPDX JSON) |
| Entrée : création d'un projet | espace, nom, premier dépôt facultatif | `POST /api/v1/projects` ; nom de 1 à 200 caractères sans virgule ; espace obligatoire ; 201 `{id, espaceId, nom}` ; deux appels créent deux projets | [EXIGENCE] — INV-12 (INV-12-S1, INV-12-S6) ; limite de 200 caractères [EXISTANT] — `SaisieProjet.LONGUEUR_MAX`, `api/SaisieProjetTest#inv12S6SaisieInvalide` ; l'absence de contrôle d'unicité du nom est [EXISTANT] — `ProjectResource#creer`, sans test dédié |
| Entrée : dépôt rattaché | forge (`GITHUB` ou `GITLAB`), identifiant, branche (`main` par défaut), chemin de la SBOM, job CI GitLab, manifestes (20 au plus) | `POST /api/v1/projects/{projectId}/repositories` ; textes de 200 caractères au plus, sans virgule ; 201 `{id, principal}` ; même forge et même identifiant déjà rattachés au projet : 409 `DEPOT_DEJA_RATTACHE` | [EXIGENCE] — INV-12 (INV-12-S2, INV-12-S6) ; 409 `DEPOT_DEJA_RATTACHE` et limite de 20 manifestes [EXISTANT] — `io.argos.inventory.DepotDejaRattache`, `SaisieProjet.MANIFESTES_PAR_DEPOT_MAX`, `api/inventaire/AdministrationProjetsTest#inv12S2RattachementDUnSecondDepot` |
| Entrée : détachement d'un dépôt | identifiant du dépôt | `DELETE /api/v1/projects/{projectId}/repositories/{repositoryId}` ; 204, ou 404 pour un dépôt inconnu ; l'inventaire du projet est reconstitué sans les occurrences du dépôt (INV-10-S3) | [EXIGENCE] — INV-12 (INV-12-S3 ; dépôt inconnu : INV-12-S7), INV-10-S3 |
| Entrée : SBOM importée manuellement | document CycloneDX JSON brut | `POST /api/v1/projects/{projectId}/inventory/sbom` ; mêmes contrôles que l'import planifié ; document au-delà de `argos.inventory.max-document-bytes` (20 Mio) refusé `REJECTED` ; corps HTTP admis jusqu'à 24 Mio (`quarkus.http.limits.max-body-size`), refusé au-delà par le serveur HTTP (voir « Écarts constatés ») ; réponse 200 `ImportResult` (`status`, `origin`, `components`, `ignored`, `reason`) | [EXIGENCE] — INV-13 (INV-13-S1 à INV-13-S3 ; 20 Mio exactement et un octet de plus : INV-13-S9, INV-13-S10) ; la valeur de 24 Mio est un réglage [EXISTANT] — `application.properties` (`quarkus.http.limits.max-body-size`) |
| Entrée : manifestes importés manuellement | `{manifestes: [{chemin, contenu}]}` | `POST /api/v1/projects/{projectId}/inventory/manifests` ; 1 à 20 manifestes portant un chemin, sinon 400 `DONNEE_INVALIDE` ; issue `IMPORTED` (origine `MANIFEST`), `NONE` sans manifeste lisible, ou `REJECTED` quand l'inventaire en place provient d'une SBOM (refus visible dans les imports refusés, inventaire conservé) | [EXIGENCE] — INV-13 (INV-13-S4 ; refus sur une SBOM : INV-13-S11), INV-04 ; bornes de 1 à 20 manifestes [EXISTANT] — `InventoryResource.MANIFESTES_PAR_IMPORT_MAX`, `api/inventaire/ImportManuelTest#inv13S4ImportDeManifestes` |
| Entrée : relance de l'import | — | `POST /api/v1/projects/{projectId}/inventory/refresh` ; issue de chaque dépôt, le principal d'abord ; projet sans dépôt : 409 `PROJET_SANS_DEPOT`, rien n'est modifié | [EXIGENCE] — INV-13 (INV-13-S5) ; `api/inventaire/ImportManuelTest#inv13S5RelanceDepuisLesDepots` |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| La SBOM de la branche principale fait référence | INV-01 | BE-0058 | [EXIGENCE] |
| L'inventaire reste fondé sur le PURL : un composant de SBOM sans PURL exploitable n'y entre pas et il est signalé à l'utilisateur avec l'import (nom, groupe, version, motif « sans PURL ») | INV-01 (INV-01-S3) | décision du porteur du projet, 2026-11-18 (D6) | [DÉCISION] |
| Les composants ignorés faute de PURL sont affichés dans la vue d'inventaire d'`argos-ui` (web et desktop) : nom, groupe, version et motif, liste bornée comme l'API (100 entrées, champs de 200 caractères), nombre total, état vide | INV-01 (INV-01-S3) | décision du porteur du projet, 2026-11-19 (E4) | [DÉCISION] |
| Les dépendances transitives sont incluses et distinguées | INV-02 | BE-0058 ; baseline v2.3 §4, §6 | [EXIGENCE] |
| L'âge de la SBOM et l'absence de SBOM sont visibles ; une SBOM est signalée obsolète quand sa date de génération est absente ou remonte à strictement plus de 30 jours | INV-03 | BE-0058 ; décision du porteur du projet, 2026-12-24 | [EXIGENCE] |
| Sans SBOM, repli sur les manifestes, origine affichée | INV-04 | BE-0058 | [EXIGENCE] |
| SBOM non conforme refusée, motif visible | INV-05 | arc42 §8.3, §11.2 | [EXIGENCE] |
| La vue d'inventaire propose le choix du projet parmi les projets des espaces de l'utilisateur, lus sous la RLS de `project` ; les liens depuis les alertes restent | INV-06 (INV-06-S1) | décision du porteur du projet, 2026-11-19 (F1) | [DÉCISION] |
| Les composants inventoriés d'un projet (nom, version, PURL, direct ou transitif) sont listés par pages côté serveur et consultables dans la vue | INV-06 (INV-06-S2) | décision du porteur du projet, 2026-11-19 (F5) | [DÉCISION] |
| Pages de taille bornée (1 à 200, défaut 50, valeurs hors bornes ramenées), tri stable (composants : nom, version, identifiant ; projets : nom, espace, identifiant) ; projet inconnu ou d'un autre espace : 404, refus journalisé | INV-06 (INV-06-S2, INV-06-S3) | arc42 §8.10 ; design.md D7 | [EXIGENCE] — INV-06 (bornes des composants : INV-06-S5 à INV-06-S8) ; bornes de la liste des projets et clés de tri [EXISTANT] — `InventoryQueries.MAX_PAGE_SIZE`, `io.argos.commun.Pagination`, `InventoryQueries.COMPOSANTS_PAR_NOM`, `chain/ConsultationInventaireTest#bornesDePagination`, `#triStableEntreDeuxAppels` |
| Un paramètre de pagination non entier est refusé par 400 `DONNEE_INVALIDE`, sur toutes les listes paginées de l'API REST | INV-06 (INV-06-S2) | décision du porteur du projet, 2026-11-19 (G4) | [DÉCISION] |
| La synthèse de l'inventaire d'un projet (nombres, dates, origine, composants ignorés) est fournie sans la liste des composants ; la vue ne charge que la synthèse et la page de composants affichée | INV-06 (INV-06-S4) | décision du porteur du projet, 2026-11-19 (G5) | [DÉCISION] |
| Import quotidien, configurable, de l'inventaire de chaque dépôt configuré, par interrogation en lecture seule de la forge ; aucun webhook | INV-07 | décision J3 du porteur du projet, 2026-11-19 ; ARCH-0053 | [EXIGENCE] — INV-07 ; `automatiser-chaine-veille` (archivé) ; vérifiée par `chain/ImportPlanifieTest` (`inv07S1PassageQuotidien`, `inv07S2ForgeEnErreurPourUnDepot`, `inv07S3AucunPointDEntreeEntrant`) et `inventory/ImportPlanifieCadenceTest#inv07S4CadenceConfiguree` |
| L'import manuel reste possible à côté de l'import planifié ; les imports d'un même projet sont sérialisés | INV-08 | décision J3 du porteur du projet, 2026-11-19 | [EXIGENCE] — INV-08 ; `automatiser-chaine-veille` (archivé) ; vérifiée par `chain/ImportPlanifieTest` (`inv08S1ImportManuelApresLePassageQuotidien`, `inv08S2ImportsSerialisesParLeVerrouDuProjet`, `inv08S2ImportManuelEtPassagePlanifieSimultanes`, `inv04SbomImporteePendantLeRepliDepuisLaForge` pour INV-08-S3) ; point d'entrée : INV-13 |
| L'administrateur d'un espace crée un projet dans cet espace, lui rattache un dépôt GitHub ou GitLab et en détache un, par l'API et l'IHM ; tout autre rôle reçoit 403 (`ROLE_INSUFFISANT`), un non-membre 404 (`NON_MEMBRE`), refus journalisés ; une saisie invalide reçoit 400 `DONNEE_INVALIDE` avec l'attribut en cause, sans rien enregistrer | INV-12 | AUD-QUA-01 ; SEC-0055 (Accepté) ; décision du porteur du projet, 2026-11-26 | [EXIGENCE] — INV-12 ; [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md) (archivé) ; vérifiée par `api/inventaire/AdministrationProjetsTest` |
| Un contributeur ou un administrateur de l'espace d'un projet importe une SBOM CycloneDX JSON, importe des manifestes ou relance l'import depuis les dépôts, par l'API et l'IHM, avec les règles de l'import planifié (INV-01, INV-04, INV-05, INV-08, INV-09) ; des manifestes envoyés sur un inventaire issu d'une SBOM sont refusés (`REJECTED`) et cet inventaire est conservé ; un lecteur reçoit 403 et un non-membre 404, refus journalisés ; un projet inconnu répond 404 | INV-13 | AUD-QUA-01 ; INV-08 ; décisions du porteur du projet, 2026-11-26 et 2026-12-24 | [EXIGENCE] — INV-13 ; [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/proposal.md) (archivé) ; vérifiée par `api/inventaire/ImportManuelTest` |
| Chaque import réussi recorrèle les avis connus pour le projet ; les impacts devenus sans objet sont résolus (COR-11) | INV-09 | décision J4 du porteur du projet, 2026-11-19 | [EXIGENCE] — INV-09 ; `automatiser-chaine-veille` (archivé) ; recorrélation vérifiée par `chain/RecorrelationImportTest` ; l'impact sans objet est résolu par le système (COR-11, volet C), intégré le 2026-11-19 |
| Un projet regroupe un ou plusieurs dépôts ; son inventaire est l'union des inventaires de ses dépôts | INV-10 | décision J6 du porteur du projet, 2026-11-19 | [EXIGENCE] — INV-10 ; `automatiser-chaine-veille` (archivé) ; vérifiée par `chain/ProjetMultiDepotsTest` (`inv10S1` à `inv10S3`) et `chain/MigrationDepotsTest#inv10S4ProjetExistantAUnSeulDepot` |
| Un composant présent dans plusieurs dépôts est une seule ligne de l'inventaire ; son niveau d'impact se fonde sur sa meilleure occurrence (SBOM non obsolète, puis SBOM obsolète, puis manifestes) ; il est direct dès qu'un dépôt l'utilise directement | INV-10, COR-02, COR-06 | proposition P-7 du changement ; volet B | [EXISTANT] — `InventoryQueries.componentsMatching` (meilleure occurrence), `InventoryStore` (`bool_or(transitive = false)`), `chain/ProjetMultiDepotsTest#niveauFondeSurLaMeilleureOccurrence` ; la règle n'est portée ni par INV-10 ni par COR-02 ni par COR-06 (voir « Écarts constatés ») |
| Un dépôt refusé, en erreur, sans nouvelle SBOM ou dont la forge a épuisé son quota garde son dernier import réussi ; l'échec est enregistré avec le dépôt, sans jeton | INV-07-S2, INV-10-S2 | design.md du changement (« Gestion des erreurs ») ; volet B | [EXIGENCE] — INV-07-S2, INV-10-S2 (dépôt refusé ou en erreur), INV-09-S3 (sans nouvelle SBOM) ; quota épuisé [EXISTANT] — `chain/ScmContratEnregistreTest#gitlabLimiteDeDebitInventaireConserve` |
| Dans l'import planifié, une SBOM fautive ou une erreur imprévue n'arrête que son projet : il garde son inventaire en place, est compté en échec au bilan et l'erreur est journalisée avec sa cause ; les projets suivants sont importés, puis le passage relance l'erreur imprévue. Un composant au PURL mal encodé est écarté et signalé comme tout PURL illisible | INV-11 | AUD-QUA-20 ; arc42 §8.5 ; décisions Q-2 et « isoler puis relancer » du porteur du projet, 2026-11-24 | [EXIGENCE] — INV-11 ; `isoler-erreurs-aux-frontieres` (archivé) ; vérifiée par `inventory/ParseursInventaireTest#inv11S1PurlMalEncodeEcarteLeResteLu` (INV-11-S1) et `inventory/CheminsEchecInventaireTest#erreurImprevueRetenueEtRelanceeApresLePassage` (INV-11-S2) |
| L'import manuel d'un projet remplace l'inventaire de son dépôt principal, ou, sans dépôt principal, l'inventaire « sans dépôt » du projet ; des manifestes envoyés sur un inventaire issu d'une SBOM sont refusés (INV-13-S11) | INV-08 | proposition P-B1 (volet B, 2026-11-19) | [EXISTANT] — `InventoryService.importSbom` (cible : dépôt principal, sinon emplacement sans dépôt), `chain/ImportPlanifieTest#inv08S1ImportManuelApresLePassageQuotidien` (dépôt principal), `chain/MigrationDepotsTest#inv10S4ProjetExistantAUnSeulDepot` et `chain/ConsultationInventaireTest#depotsVidesPourUnProjetSansDepot` (projet sans dépôt) ; la règle n'est portée ni par INV-08 ni par INV-13 (voir « Écarts constatés ») |
| Un dépôt lu depuis sa forge dont le document (SBOM ou manifestes) a l'empreinte SHA-256 de son dernier import réussi est conservé (`KEPT`, « document inchangé depuis le dernier import ») sans écriture ni recorrélation ; un import manuel est toujours appliqué. Les composants sont écrits par lot, un composant inchangé n'est pas réécrit | INV-14 | AUD-PER-19, AUD-PER-20 | [EXIGENCE] — INV-14 ; `2026-11-27-retenir-importer-et-paginer` (archivé) ; vérifiée par `chain/ImportPlanifieTest` (`inv14S1` à `inv14S4`) |
| Une forge dotée d'un jeton du serveur ne lit que les dépôts des propriétaires admis par l'exploitant (`ARGOS_GITHUB_PROPRIETAIRES_ADMIS`, `ARGOS_GITLAB_PROPRIETAIRES_ADMIS`) : propriétaire GitHub = premier segment de `owner/repo`, propriétaire GitLab = espace de noms, un groupe admettant ses sous-groupes, comparaison insensible à la casse. Le rattachement d'un dépôt hors liste, ou d'un dépôt GitLab désigné par un identifiant numérique, est refusé (400 `DONNEE_INVALIDE`, attribut `depot`) sans requête vers la forge ; un dépôt déjà rattaché hors liste reste rattaché, n'est plus lu et son import donne `REJECTED`, motif « propriétaire non admis ». Avec un jeton, une liste vide n'admet aucun dépôt ; une forge sans jeton n'est pas restreinte | INV-15 | AUD-SEC-34 ; décisions Q-1 à Q-3 du porteur du projet, 2026-11-29 | [EXIGENCE] — INV-15 ; [`restreindre-rattachement-depots`](/openspec/changes/archive/2026-12-07-restreindre-rattachement-depots/proposal.md) (archivé) |
| Les imports manuels de SBOM et de manifestes et les relances d'import d'un même compte partagent un débit de 6 opérations par minute (`argos.forges.debit.requetes-par-minute`) ; au-delà, 429 `LIMITE_DEBIT` avec `Retry-After`, sans écriture, sans ligne d'échec d'import ni recorrélation ; un lecteur refusé (403) ne consomme pas le débit | INV-16 | AUD-SEC-35 ; décision Q-1 du porteur du projet, 2026-11-29 | [EXIGENCE] — INV-16 ; [`borner-imports-inventaire`](/openspec/changes/archive/2026-12-07-borner-imports-inventaire/proposal.md) (archivé) |
| Une SBOM ou des manifestes dont la lecture dépasse 10 000 composants (`argos.inventory.composants-max`, composants imbriqués et écartés compris, manifestes d'un même import cumulés) ou 64 niveaux d'imbrication JSON (`argos.inventory.profondeur-max`) sont refusés (`REJECTED`, motif qui cite le plafond), à l'import manuel comme depuis une forge ; l'inventaire en place est conservé. Les tailles maximales des documents et du corps HTTP sont conservées, et aucun plafond de projets ni de dépôts par espace n'est posé (décisions Q-4 et Q-5 du porteur du projet, 2026-11-29) | INV-17 | AUD-SEC-35 ; décisions Q-2 à Q-5 du porteur du projet, 2026-11-29 | [EXIGENCE] — INV-17 ; [`borner-imports-inventaire`](/openspec/changes/archive/2026-12-07-borner-imports-inventaire/proposal.md) (archivé) |
| Une SBOM ou un `package.json` qui dépasse le plafond de composants est refusé dès que la lecture en flux atteint le composant de trop, sans que le reste du document soit analysé ni son arbre construit : la mémoire d'un refus reste bornée par la taille maximale du document (20 Mio) | INV-18 | AUD-PER-38 ; critère de sortie du sprint 1 de l'audit du 2026-11-30 | [EXIGENCE] — INV-18 ; [`borner-memoire-lecture-inventaire`](/openspec/changes/archive/2026-12-02-borner-memoire-lecture-inventaire/proposal.md) (archivé) |

## Droits d'accès et restrictions

L'inventaire appartient au projet et suit le cloisonnement par espace (SEC-0055) : seuls les utilisateurs autorisés sur le projet le consultent. La liste des projets visibles n'applique aucun filtre d'espace dans sa requête : la RLS de `project` sous le rôle `argos_app` la limite aux espaces dont l'utilisateur est membre (INV-06-S1). Les exigences de cloisonnement des impacts sont portées par COR-08. Le cloisonnement de l'inventaire est appliqué et testé sur les points d'accès de consultation : `GET /api/v1/projects/{projectId}/inventory`, `GET /api/v1/projects/{projectId}/inventory/summary` et `GET /api/v1/projects/{projectId}/inventory/components` répondent 404 à un projet inconnu ou d'un espace dont l'appelant n'est pas membre, le second refus étant journalisé (motif `NON_MEMBRE`), et la RLS de `project`, `inventory` et `component` sous `argos_app` sert de garde-fou (INV-06-S3, `chain/ConsultationInventaireTest`). Les dépôts d'un projet, leur dernier import et les occurrences des composants (`project_repository`, `repository_inventory`, `component_occurrence`, migration V19) suivent la même règle : lecture seule sous `argos_app`, réservée aux membres de l'espace du projet (`argos_projet_lisible`), vérifiée par `chain/ProjetMultiDepotsTest` et `api/comptes/CouvertureRlsTest`. L'import planifié s'exécute sous l'utilisateur de connexion, comme la collecte et la corrélation (traitement technique). Les écritures demandées par l'API (création de projet, rattachement et détachement de dépôt, imports manuels) passent par les mêmes traitements du module `inventory` (`ProjectDirectory`, `InventoryService`), après le contrôle de rôle d'`api` (`Access.administrator` pour les projets et les dépôts, `Access.contributor` pour les imports) : un refus n'écrit rien, et l'écriture n'est pas doublée par une politique RLS d'écriture pour `argos_app` (décision D2 du changement `alimenter-inventaire-et-completer-ihm`, application d'SEC-0055 et d'SEC-0055). Les rôles fins au sein d'un espace (SEC-0055) relèvent de la capacité de contrôle d'accès.

## Effets de bord observables

- remplacement de l'inventaire de référence à chaque nouvelle SBOM, et du signalement des composants écartés faute de PURL ;
- nouvelle corrélation des signaux existants pour le projet après changement d'inventaire — attendu par la chaîne baseline v2.3 §3 ; [DÉCISION — porteur du projet, 2026-11-19 ; J4, Q-INV-2] à chaque import d'inventaire d'un projet, les avis connus sont recorrélés pour ce projet (INV-09, [EXIGENCE]) ; le code le fait sur l'événement `InventoryReplaced` [EXISTANT — `impact/CorrelationEngine#onInventoryReplaced`] ; depuis le volet B, la recorrélation parcourt aussi les signaux qui portent déjà un impact sur le projet, et le marqueur `inventory.recorrelation_pending`, posé par l'import, n'est effacé qu'après une recorrélation réussie ; un marqueur resté posé est repris au passage planifié suivant (INV-09-S4, P-10) ;
- enregistrement des échecs d'import, rattachés au dépôt concerné, y compris les erreurs de forge (INV-07-S2).

## Qualités mesurables

| Qualité | Cible | Source | Statut |
|---|---|---|---|
| Couverture SBOM des projets pilotes | 2 projets pilotes avec SBOM fraîche, transitives incluses | baseline v2.3 §6 critère 2 | [PROPOSITION] — aucune exigence de la spec ne fixe ce nombre de projets pilotes et aucun projet pilote réel n'est mesuré (tâche 3.2 du changement `formaliser-chaine-securite-poc`, ouverte) |
| Réponse « projets touchés » | < 5 min | BE-0058, traçabilité | [QUESTION] — cible non validée |
| Seuil d'obsolescence d'une SBOM | strictement plus de 30 jours après la date de génération (à 30 jours exacts, elle n'est pas obsolète), ou date de génération absente | INV-03 ; ADR-0011 ; décisions du porteur du projet, 2026-11-16 (Q-3) et 2026-12-24 | [EXIGENCE] — INV-03-S3 à INV-03-S6 |
| Taille d'une page de composants | de 1 à 200, 50 par défaut ; une taille hors bornes est ramenée à la borne la plus proche | INV-06 ; décision du porteur du projet, 2026-12-24 | [EXIGENCE] — INV-06-S5 à INV-06-S8 |

## Diagrammes

### DF-INV-1 — Import d'une SBOM

- **Question** : comment l'inventaire de référence d'un projet est-il remplacé par une nouvelle SBOM, et que se passe-t-il si elle est invalide ?
- **Type** : UML séquence
- **Portée** : implémentée (volet B du changement `automatiser-chaine-veille`, 2026-11-19) ; déclencheur : passage quotidien planifié ou import manuel (décision J3 du 2026-11-19, INV-07, INV-08 [EXIGENCE])
- **Exigences** : INV-01, INV-02, INV-05, INV-07, INV-08, INV-09

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Plan as quarkus-scheduler (passage quotidien)
    participant Inv as inventory (ImportPlanifie, InventoryService)
    participant SCM as scm-connector
    participant Forge as «Software System» GitHub / GitLab
    participant DB as PostgreSQL
    participant Imp as impact-engine

    Plan->>Inv: échéance quotidienne (INV-07)
    Inv->>DB: projets au marqueur de recorrélation resté posé
    Inv-)Imp: relancer leur recorrélation (INV-09-S4)
    loop pour chaque dépôt de chaque projet
        Inv->>SCM: lire la SBOM du dépôt
        SCM->>Forge: lecture seule de la branche principale
        Forge-->>SCM: SBOM CycloneDX publiée par la CI du projet
        SCM-->>Inv: transmettre la SBOM
        Inv->>Inv: valider le document CycloneDX
        alt SBOM non conforme ou forge en erreur
            Inv->>DB: enregistrer l'échec, son motif et le dépôt
            Note over Inv,DB: le dépôt garde son dernier import (INV-05, INV-07-S2)
        end
    end
    opt au moins un dépôt importé
        Inv->>DB: verrou du projet (partagé avec l'import manuel, INV-08)
        Inv->>DB: remplacer les occurrences des dépôts importés, recalculer l'union
        Inv->>DB: enregistrer date et origine par dépôt, composants sans PURL (INV-01-S3)
        Inv->>DB: poser le marqueur de recorrélation
        Inv-)Imp: inventaire du projet modifié (après validation)
        Imp->>DB: recorréler, puis effacer le marqueur
    end
```

L'envoi vers `impact-engine` est un événement CDI observé après la validation de la transaction d'import et matérialise l'effet de bord « nouvelle corrélation » : à chaque import réussi, les avis connus sont recorrélés pour le projet (décision J4 du 2026-11-19, INV-09 [EXIGENCE]). Aucun flux n'entre depuis la forge ou la CI : ARGOS interroge la forge (J3). Un import refusé conserve le dernier import réussi du dépôt (INV-07-S2, INV-10-S2) ; la question Q-INV-3 reste ouverte sur sa portée hors de ces scénarios. L'import manuel par l'API (INV-13) et son contrôle de rôle suivent la séquence d'[arc42 §6.8](../architecture/arc42/06-vue-execution.md#68-scénario-nominal--import-manuel-dune-sbom-par-lapi).

### DF-INV-2 — Origine de l'inventaire d'un projet

- **Question** : d'où provient l'inventaire utilisé pour un projet, et avec quelle conséquence sur la confiance ?
- **Type** : organigramme (flowchart)
- **Portée** : existant vérifié (`io.argos.inventory.InventoryService`, `io.argos.impact.MatchRules` ; `chain/InventoryTest#inv03S1EtS2AgeDeLaSbomEtProjetSansSbom`, `#inv04S1EtS2RepliSurLesManifestesPuisSbom`)
- **Exigences** : INV-01, INV-03, INV-04, COR-06

```mermaid
flowchart TD
    P["Projet suivi"] --> S{"SBOM CycloneDX de la<br/>branche principale importée ?"}
    S -- oui --> O{"SBOM générée depuis strictement<br/>plus de 30 jours, ou sans date ?"}
    O -- non --> R1["Inventaire SBOM<br/>niveau exact possible (COR-02)"]
    O -- oui --> R2["Inventaire SBOM obsolète<br/>niveau autre que exact (COR-06)"]
    S -- non --> M{"Manifeste lisible ?"}
    M -- oui --> R3["Inventaire de repli « manifeste »<br/>niveau autre que exact (INV-04, COR-06)"]
    M -- non --> R4["Aucun inventaire<br/>absence signalée (INV-03-S2)"]
```

Le diagramme relie l'origine de l'inventaire au niveau d'impact défini par `correlation-impact`. Le comportement d'un projet sans aucun inventaire vis-à-vis de la corrélation (aucun impact calculable) est une conséquence logique, non une règle écrite dans les sources.

### DF-INV-3 — Consultation de l'inventaire d'un projet choisi

- **Question** : comment un utilisateur choisit-il un projet et parcourt-il ses composants inventoriés, sans voir ceux d'un autre espace ?
- **Type** : UML séquence
- **Portée** : implémentée (décisions F1, F5 et G5 du 2026-11-19 ; INV-06 [EXIGENCE], design.md D7)
- **Exigences** : INV-06, INV-03

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    actor U as Utilisateur
    participant IHM as argos-ui (vue d'inventaire)
    participant API as api (REST)
    participant Inv as inventory
    participant DB as PostgreSQL (rôle argos_app, RLS)

    U->>IHM: ouvrir « Inventaire »
    IHM->>API: GET /api/v1/projects?page=0&size=200
    API->>Inv: projets lisibles du compte
    Inv->>DB: lire project et espace sous le compte
    DB-->>Inv: projets des espaces dont le compte est membre
    Inv-->>IHM: page de projets (nom, espace, identifiant, total)
    U->>IHM: choisir un projet, « Afficher l'inventaire »
    IHM->>API: GET /api/v1/projects/{id}/inventory/summary
    IHM->>API: GET /api/v1/projects/{id}/inventory/components?page=0&size=20
    alt projet d'un espace de l'utilisateur
        API->>Inv: synthèse sans composants (nombre de composants, composants ignorés)
        Inv->>DB: lire inventory et compter component sous le compte
        Inv-->>IHM: synthèse de l'inventaire de référence
        API->>Inv: page de composants (nom, version, identifiant)
        Inv->>DB: lire component sous le compte
        Inv-->>IHM: composants de la page et nombre total
        U->>IHM: « Page suivante » (clavier ou souris)
        IHM->>API: GET …/inventory/components?page=1&size=20
    else projet inconnu ou d'un autre espace
        API-->>IHM: 404, refus journalisé pour un autre espace
    end
```

La synthèse (origine, âge, obsolescence, nombre de composants) et les composants ignorés sont lus sur `/inventory/summary`, sans la liste des composants (INV-01-S3, INV-03, INV-06-S4 ; décision G5) ; la page de composants est un appel distinct. La réponse de `/inventory` porte l'inventaire et une page de ses composants (PERF-03 [EXIGENCE], `2026-11-27-retenir-importer-et-paginer` archivé) ; la vue ne la lit pas.

### DF-INV-4 — Projet à plusieurs dépôts

- **Question** : comment un projet regroupe-t-il ses dépôts, et comment son inventaire se déduit-il des leurs ?
- **Type** : UML classes (modèle conceptuel)
- **Portée** : implémentée (changement `automatiser-chaine-veille`, décision J6 du 2026-11-19, volet B : tables `project_repository`, `repository_inventory`, `component_occurrence` de la migration V19)
- **Exigences** : INV-10, INV-07, INV-03

```mermaid
classDiagram
    class Projet {
        nom
        espace
    }
    class Depot {
        fournisseur : GITHUB ou GITLAB
        depot
        branche
        principal : booléen
    }
    class InventaireDepot {
        origine : SBOM ou MANIFEST
        dateSource
        dateImport
    }
    class Composant {
        purl
        version
    }
    Projet "1" *-- "1..*" Depot : regroupe
    Depot "1" -- "0..1" InventaireDepot : dernier import réussi
    Projet "1" *-- "0..*" Composant : inventaire = union
    Composant "0..*" -- "1..*" Depot : présent dans
```

L'inventaire du projet est l'union des inventaires de ses dépôts (J6) : un composant présent dans deux dépôts n'y figure qu'une fois, avec ses dépôts ; chaque dépôt garde son origine, sa date et son dernier import réussi, si bien qu'un refus sur un dépôt ne retire rien des autres (INV-10-S2). Le passage quotidien importe chaque dépôt (INV-07). La règle de niveau d'un composant présent dans plusieurs dépôts (meilleure preuve parmi ses occurrences) est la règle P-7 du changement [EXISTANT] — `InventoryQueries.componentsMatching`, `chain/ProjetMultiDepotsTest#niveauFondeSurLaMeilleureOccurrence`. La présence d'un composant dans un dépôt est une occurrence ; un composant sans occurrence est retiré de l'inventaire du projet, y compris quand le dépôt qui le contenait est détaché (INV-10-S3). Une occurrence sans dépôt provient d'un import manuel d'un projet sans dépôt principal (P-B1) [EXISTANT] — `InventoryService.importSbom`, `chain/MigrationDepotsTest#inv10S4ProjetExistantAUnSeulDepot`.

### DF-INV-5 — Rattachement et lecture d'un dépôt selon les propriétaires admis

- **Question** : dans quel ordre le propriétaire d'un dépôt est-il contrôlé à la saisie puis à la lecture, et que devient l'inventaire en cas de refus ?
- **Type** : UML séquence
- **Portée** : implémentée (changement archivé `restreindre-rattachement-depots`, `argos-server/src/main/java/io/argos/scm/ProprietaireNonAdmis.java`)
- **Exigences** : INV-15

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 120, "actorMargin": 24}}}%%
sequenceDiagram
    participant Api as API et Security
    participant Inv as inventory
    participant Scm as scm-connector
    participant Forge as GitHub ou GitLab
    Api->>Inv: contrôle du propriétaire à la saisie
    alt propriétaire non admis ou indéterminable
        Inv-->>Api: refus, 400 DONNEE_INVALIDE (depot), rien enregistré
    else admis ou forge sans jeton
        Inv-->>Api: dépôt enregistré, 201
    end
    Inv->>Scm: lecture d'un dépôt rattaché (import planifié ou relance)
    alt propriétaire non admis
        Scm-->>Inv: refus sans requête
        Inv-->>Inv: REJECTED « propriétaire non admis », inventaire conservé
    else admis
        Scm->>Forge: GET avec le jeton du serveur
    end
```

Le contrôle de saisie donne un refus immédiat ; le contrôle de lecture, dans `scm-connector`, couvre les dépôts rattachés avant la mise en place de la liste et tout appelant futur, puisque c'est le seul module qui interroge les forges [EXIGENCE] — INV-15-S5 ; [`restreindre-rattachement-depots`](/openspec/changes/archive/2026-12-07-restreindre-rattachement-depots/proposal.md), design.md DC-1.

### DF-INV-6 — Cycle de vie de l'inventaire d'un dépôt

- **Question** : par quels états passe l'inventaire d'un dépôt rattaché, et quelles issues d'import le laissent inchangé ?
- **Type** : UML états (stateDiagram-v2)
- **Portée** : existant vérifié [EXISTANT] — `argos-server/src/main/java/io/argos/inventory/InventoryService.java` (`lire`, `lireSbom`, `lireManifestes`, `importSbom`, `importManifests`), `argos-server/src/main/java/io/argos/inventory/InventoryStore.java` (`remplacer`, `detacherDepot`), `argos-server/src/main/java/io/argos/inventory/StatutImport.java`, colonne `repository_inventory.origin` de `argos-server/src/main/resources/db/migration/V19__depots_projet_et_occurrences.sql` ; `argos-server/src/test/java/io/argos/chain/InventoryTest.java`, `argos-server/src/test/java/io/argos/chain/ImportPlanifieTest.java`
- **Exigences** : INV-01, INV-04, INV-05, INV-07, INV-10, INV-13, INV-14, INV-15, INV-17

```mermaid
stateDiagram-v2
    state "Sans inventaire" as Sans
    state "Repli MANIFEST" as Manifeste
    state "Référence SBOM" as Sbom

    [*] --> Sans: dépôt rattaché
    Sans --> Sbom: SBOM importée
    Sans --> Manifeste: manifestes importés
    Sans --> Sans: import sans effet
    Manifeste --> Sbom: SBOM importée
    Manifeste --> Manifeste: manifestes importés ou import sans effet
    Sbom --> Sbom: SBOM importée ou import sans effet
    Sans --> [*]: dépôt détaché
    Manifeste --> [*]: dépôt détaché
    Sbom --> [*]: dépôt détaché
```

L'état est l'origine du dernier import réussi du dépôt (`repository_inventory.origin`, `SBOM` ou `MANIFEST`) ; un dépôt sans ligne n'a pas d'inventaire. Seule l'issue `IMPORTED` change l'état ou le contenu : toute autre issue est un « import sans effet », qui conserve le dernier import réussi (INV-10-S2). Un dépôt en « Référence SBOM » ne redescend jamais au repli : depuis la forge, sans SBOM lisible, son inventaire est conservé (`KEPT`) et ses manifestes ne sont pas lus (INV-04) ; si la SBOM est importée à la main pendant la lecture des manifestes, l'origine relue sous le verrou du projet la conserve aussi (`KEPT`, `chain/ImportPlanifieTest#inv04SbomImporteePendantLeRepliDepuisLaForge`) ; à la main, des manifestes sont refusés (`REJECTED`, INV-13-S11, DF-INV-7). L'obsolescence d'une SBOM (strictement plus de 30 jours après sa génération, ou sans date) n'est pas un état enregistré : elle se calcule à la consultation (`InventoryQueries`, INV-03). Le détachement supprime le dernier import et les occurrences du dépôt, puis l'inventaire du projet est reconstitué (INV-10-S3).


| Issue (`StatutImport`) | Cause | Effet sur l'inventaire du dépôt | Exigence |
|---|---|---|---|
| `IMPORTED` | SBOM CycloneDX JSON 1.5 ou 1.6 lue, ou manifestes lisibles en l'absence de SBOM | remplacé, recorrélation du projet (INV-09) | INV-01, INV-04 |
| `KEPT` | SBOM absente d'un dépôt en « Référence SBOM » ; document de la forge identique à celui du dernier import | conservé, sans écriture ni recorrélation | INV-09-S3, INV-14 |
| `REJECTED` | document non conforme, autre format reconnu, taille maximale ou plafond (composants, imbrication) dépassé, propriétaire non admis, manifestes envoyés à la main sur une « Référence SBOM » | conservé, échec enregistré avec son motif | INV-05, INV-13, INV-15, INV-17, INV-18 |
| `ERROR` | forge en erreur, dépôt introuvable, jeton refusé, quota épuisé | conservé, échec enregistré sans jeton | INV-07-S2 |
| `DEFERRED` | quota de la forge déjà épuisé pendant le passage : dépôt non interrogé | conservé | [EXISTANT] — `InventoryService#importerProjet` |
| `NONE` | ni SBOM ni manifeste lisible | conservé ; un dépôt sans inventaire le reste | INV-03-S2 |

### DF-INV-7 — Import manuel de manifestes

- **Question** : que traverse l'import manuel de manifestes, et où est-il refusé quand l'inventaire provient d'une SBOM ?
- **Type** : UML séquence
- **Portée** : implémentée — `InventoryResource#importerManifestes`, `InventoryService#importManifests`, `api/inventaire/ImportManuelTest`
- **Exigences** : INV-13 (INV-13-S4, INV-13-S6, INV-13-S7, INV-13-S11), INV-04

```mermaid
%%{init: {"sequence": {"wrap": true, "width": 150, "actorMargin": 24}}}%%
sequenceDiagram
    actor Contrib as Contributeur de l'espace
    participant Api as InventoryResource
    participant Svc as InventoryService
    participant Store as InventoryStore
    participant DB as PostgreSQL

    Contrib->>Api: POST …/inventory/manifests
    alt appelant non membre de l'espace
        Api-->>Contrib: 404, refus journalisé (INV-13-S7)
    else lecteur
        Api-->>Contrib: 403, refus journalisé (INV-13-S6)
    else contributeur ou administrateur
        Api->>Svc: importManifests(projet, manifestes)
        Svc->>DB: lit l'origine de l'inventaire en place
        alt origine SBOM
            Svc->>Store: recordFailure(projet, dépôt cible, motif)
            Svc-->>Api: REJECTED, motif
            Api-->>Contrib: 200, statut REJECTED (INV-13-S11)
        else aucun inventaire ou origine MANIFEST
            Svc->>Store: replace(projet, remplacement MANIFEST)
            Store->>DB: prend le verrou du projet, relit l'origine
            alt SBOM importée entre-temps
                Store-->>Svc: SBOM_EN_PLACE
                Svc->>Store: recordFailure(projet, dépôt cible, motif)
                Svc-->>Api: REJECTED, motif
                Api-->>Contrib: 200, statut REJECTED (INV-13-S11)
            else origine inchangée
                Store->>DB: remplace l'inventaire du dépôt cible
                Store-->>Svc: ECRIT
                Svc-->>Api: IMPORTED, origine MANIFEST
                Api-->>Contrib: 200, statut IMPORTED (INV-13-S4)
            end
        end
    end
```

| Étape | Précision | Preuve |
|---|---|---|
| Autorisation | appartenance à l'espace, rôle, puis débit (INV-16), avant toute lecture des manifestes | `InventoryResource#importerManifestes` |
| Dépôt cible | dépôt principal du projet, ou emplacement sans dépôt | `InventoryService#depotPrincipal` |
| Lecture de l'origine | origine du dernier import du dépôt cible, ou de l'inventaire du projet pour un emplacement sans dépôt ; lue avant l'analyse des manifestes, puis relue sous le verrou du projet, qui décide | `InventoryQueries#originEmplacement`, `InventoryStore#remplacer` |
| Refus | échec enregistré, réponse 200 `REJECTED` dont le motif dit que l'inventaire provient d'une SBOM ; ni écriture de l'inventaire, ni recorrélation | `InventoryService.MOTIF_SBOM_EN_PLACE`, `api/inventaire/ImportManuelTest#inv13S11ManifestesRefusesSurUnInventaireIssuDUneSbom` et `#inv13S11ManifestesRefusesSurLaSbomDuDepotPrincipal` |

Le diagramme ne montre ni le plafond de composants (INV-17-S2), ni les manifestes illisibles (statut `NONE`), ni le refus de débit (INV-16). Une SBOM importée par un autre appel entre la première lecture de l'origine et l'écriture reste en place : l'origine relue sous le verrou refuse les manifestes [EXISTANT] — `InventoryStore#remplacer`, `chain/ImportPlanifieTest#inv13S11SbomImporteePendantLImportDeManifestes`.

## Critères d'acceptation

- Scénarios `INV-01-S1` à `INV-05-S2` de la spec, dont les bornes du seuil d'obsolescence (`INV-03-S4` à `INV-03-S6`), et `INV-06-S1` à `INV-06-S8` (consultation par projet, [EXIGENCE] issue des décisions F1, F5 et G5 du 2026-11-19 ; bornes de pagination, décision du 2026-12-24).
- Scénarios `INV-12-S7` (détachement d'un dépôt inconnu) et `INV-13-S7` à `INV-13-S11` (appelant d'un autre espace, projet inconnu, taille maximale, manifestes sur une SBOM) de la spec [EXIGENCE].
- Scénarios `INV-12-S1` à `INV-12-S6` (administration des projets et des dépôts) et `INV-13-S1` à `INV-13-S6` (import manuel) du changement [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/specs/inventaire-sbom/spec.md) [EXIGENCE].
- Scénarios `INV-16-S1` à `INV-16-S4` (débit des imports) et `INV-17-S1` à `INV-17-S4` (plafonds de lecture) du changement [`borner-imports-inventaire`](/openspec/changes/archive/2026-12-07-borner-imports-inventaire/proposal.md), et `INV-17-S6` (imbrication au plafond) [EXIGENCE]. Le document au plafond de composants relève d'`INV-18-S5`.
- Scénarios `INV-18-S1` à `INV-18-S5` (refus avant l'analyse complète) du changement [`borner-memoire-lecture-inventaire`](/openspec/changes/archive/2026-12-02-borner-memoire-lecture-inventaire/proposal.md) [EXIGENCE].
- Scénarios `INV-15-S1` à `INV-15-S7` (propriétaires admis) du changement [`restreindre-rattachement-depots`](/openspec/changes/archive/2026-12-07-restreindre-rattachement-depots/proposal.md) [EXIGENCE].
- Baseline v2.3 §4 : « SBOM CycloneDX de deux projets, PURL et versions transitives consultables ».

## Interprétations introduites par un changement

Interprétations validées par le porteur du projet le 2026-11-16 [DÉCISION].

- INV-01-S2 : un composant absent de la nouvelle SBOM disparaît de l'inventaire de référence (remplacement complet) ;
- INV-02 : la distinction direct/transitif est affichée — la source exige la couverture des transitives, pas l'affichage de la distinction.

Réponses du porteur du projet du 2026-12-24 aux questions du changement [`preciser-obsolescence-et-refus-de-l-inventaire`](/openspec/changes/archive/2026-12-27-preciser-obsolescence-et-refus-de-l-inventaire/proposal.md) [DÉCISION] :

- Q-1 — INV-03 : une SBOM sans date de génération est obsolète, faute de pouvoir établir sa fraîcheur (INV-03-S6) ; la corrélation lui attribue un niveau autre que `exact` (COR-06) ;
- Q-2 — INV-13 : l'import manuel de manifestes est refusé quand l'inventaire provient d'une SBOM (INV-13-S11) ;
- Q-3 — INV-06 : les bornes de pagination des composants sont une exigence (INV-06-S5 à INV-06-S8) ;
- Q-4 — INV-13 : le refus d'un corps HTTP au-delà de la limite du serveur devait recevoir un scénario ; le 413 n'étant pas observable par le client à l'envoi, aucun scénario n'est écrit et l'écart est consigné (décision du porteur du projet, 2026-12-27 ; « Écarts constatés »), la valeur de la limite restant un réglage ;
- Q-5 — INV-17 : le scénario du document au plafond de composants n'est porté que par INV-18-S5 ; l'identifiant qu'il avait sous INV-17 n'est pas réutilisé.

[DÉCISION — porteur du projet, 2026-11-18] Tâche 3.2 : le test de contrat GitLab/GitHub enregistré se fait sur une capture d'un dépôt pilote réel, notamment de l'artefact SBOM GitLab. Les réponses enregistrées sur des dépôts publics de `api.github.com` et `gitlab.com` restent une preuve partielle ; la tâche reste ouverte jusqu'à cette capture.

Interprétations introduites par l'implémentation, non validées par le porteur du projet ; chacune est un fait observé dans le code, avec sa preuve :

- INV-04 [EXISTANT — `chain/ScmContratEnregistreTest` (`githubSbomAbsenteRepliSurLeManifeste`, `gitlabArtefactAbsentRepliSurLeManifeste`, `githubDepotIntrouvableRafraichissementEnErreurSansInventaire`, `gitlabLimiteDeDebitInventaireConserve`)] : le repli sur les manifestes ne s'applique qu'à une SBOM absente d'un dépôt accessible ; un dépôt introuvable, un jeton refusé ou un quota épuisé fait échouer le rafraîchissement sans repli, l'inventaire en place étant conservé.
- INV-01-S3 [EXISTANT — `ParsedInventory.MAX_SIGNALED` (100), `CycloneDxParser.MAX_FIELD` (200), `chain/DocumentParsingTest`] : la description des composants signalés est bornée à 100 entrées par import et chaque champ à 200 caractères ; au-delà, seul le nombre total est conservé. Un PURL présent mais illisible porte le motif `PURL_INVALIDE`, distinct de `SANS_PURL`.
- INV-01, INV-05 [EXISTANT — `InventoryService` (motif de refus), `chain/ScmContractTest#sbomSpdxRefuseeAvecMotifEtInventaireConserve`] : une SBOM SPDX ou CycloneDX XML trouvée sur la forge est reconnue et refusée avec le motif « SBOM <format> non acceptée : CycloneDX JSON 1.5 ou 1.6 attendu » ; elle n'est ni convertie ni importée, conformément à la décision Q-7. L'import de SPDX demanderait de modifier INV-01.

Interprétations introduites par le volet B du changement `automatiser-chaine-veille` (2026-11-19), non validées par le porteur du projet ; chacune est un fait observé dans le code, avec sa preuve :

- P-B1 — INV-08 [EXISTANT — `InventoryService.importSbom` et `importManifests`, `chain/ImportPlanifieTest#inv08S1ImportManuelApresLePassageQuotidien`, `chain/MigrationDepotsTest#inv10S4ProjetExistantAUnSeulDepot`] : l'import manuel (`POST /api/v1/projects/{projectId}/inventory/sbom` et `…/manifests`, INV-13, par `InventoryService.importSbom` et `importManifests`) remplace l'inventaire du dépôt principal du projet, sauf par des manifestes s'il provient d'une SBOM (INV-13-S11) ; un projet sans dépôt principal reçoit un inventaire « sans dépôt » (occurrences sans dépôt), que le premier import d'un dépôt de ce projet remplace. Une API d'import manuel par dépôt n'est pas ouverte.
- INV-10-S1 [EXISTANT — `InventoryQueries.InventorySummary`, `InventoryStore` (agrégation de la ligne de synthèse)] : dans la synthèse, l'origine, la date de la source et la date d'import restent celles du dépôt principal (ou, sans dépôt principal importé, du dernier dépôt importé), pour la compatibilité des clients existants ; le nombre de composants ignorés est la somme des dépôts et leur description réunit au plus 100 entrées, celles du dépôt de référence d'abord.
- INV-07-S2 [EXISTANT — `InventoryQueries.RepositorySummary`, `chain/ProjetMultiDepotsTest#inv10S2ImportRefusePourUnSeulDepot`, `chain/ImportPlanifieTest#inv07S2ForgeEnErreurPourUnDepot`, `#inv07S2EchecVisibleQuandLaBaseAvanceSurLeServeur`] : le dernier échec d'un dépôt n'est restitué que s'il est postérieur à son dernier import réussi ; les erreurs de forge (dépôt introuvable, jeton refusé, quota épuisé, autre statut) sont enregistrées comme les refus, et apparaissent donc aussi dans `GET …/inventory/failures`.
- INV-07 (quota) [EXISTANT — `InventoryService.importerProjet(UUID, Map)`, `chain/ScmContratEnregistreTest#gitlabLimiteDeDebitInventaireConserve`] : un quota épuisé sur une forge pendant un passage arrête l'interrogation de cette forge jusqu'au passage suivant (issue `DEFERRED` pour ses autres dépôts) ; les autres forges continuent (design.md, « Gestion des erreurs »).
- INV-08-S2 [EXISTANT — `InventoryStore` (`pg_advisory_xact_lock`), `chain/ImportPlanifieTest#inv08S2ImportsSerialisesParLeVerrouDuProjet`] : les imports d'un même projet sont sérialisés par le verrou consultatif transactionnel `inventory:<projet>`, pris à l'écriture ; la lecture des forges se fait hors verrou et hors transaction. L'inventaire final est celui de l'écriture validée en dernier ; des manifestes n'écrivent rien sur un inventaire issu d'une SBOM (INV-08-S3, `chain/ImportPlanifieTest#inv04SbomImporteePendantLeRepliDepuisLaForge`, `#inv13S11SbomImporteePendantLImportDeManifestes`).
- INV-10-S1 (IHM) [EXISTANT — `argos-ui/tests/inventaire-depots.test.mjs`] : la colonne « Dépôts » des composants n'est affichée que pour un projet à plusieurs dépôts ; le tableau « Dépôts du projet » l'est dès qu'un dépôt est rattaché.
- P-12 [EXISTANT — `inventory/ImportPlanifieCadenceTest#inv07S4CadenceConfiguree`, `application.properties`] : l'heure par défaut du passage quotidien est 03:00 (`0 0 3 * * ?`), au fuseau commun `argos.alerting.fuseau`.

## Écarts constatés

- Le code de `argos-server` implémente les règles de cette fiche (`io.argos.inventory`, `io.argos.scm` ; tests `argos-server/src/test/java/io/argos/chain/InventoryTest.java` et `chain/DocumentParsingTest`). La consultation de l'inventaire s'exécute sous le rôle applicatif `argos_app` : la RLS des tables `project`, `inventory`, `component`, `inventory_import_failure`, `project_repository`, `repository_inventory` et `component_occurrence` limite la lecture aux membres de l'espace du projet.
- L'indicateur `obsolete` de la consultation ne vaut vrai que pour une SBOM ; un inventaire de repli (manifestes) n'est pas une SBOM, mais la corrélation ne lui accorde jamais le niveau `exact`.
- Les niveaux des impacts sont calculés à la corrélation et enregistrés : une SBOM qui dépasse ensuite les 30 jours ne fait pas recalculer les impacts existants tant qu'aucun nouveau signal ni inventaire ne déclenche de corrélation (aucune tâche planifiée ne le fait à ce jour ; le passage quotidien d'INV-07 et la recorrélation d'INV-09, changement `automatiser-chaine-veille`, recalculent les niveaux à chaque import réussi, pas lorsqu'une SBOM inchangée est conservée).
- `scm-connector` (`io.argos.scm.RepositoryFiles`) récupère la SBOM et les manifestes en lecture seule : GitLab, SBOM = artefact du job désigné sur la branche principale, fichiers par l'API des fichiers bruts, jeton `PRIVATE-TOKEN` ; GitHub, SBOM et fichiers par l'API des contenus en média brut, jeton `Bearer`. Les jetons sont lus dans la configuration (`argos.scm.gitlab.token`, `argos.scm.github.token`, variables d'environnement) ; le délai `argos.sources.http-timeout` borne l'établissement de la connexion, l'attente des en-têtes de réponse, puis la lecture du corps, bornée aussi en taille (EXP-30). Une réponse 404 sur un fichier d'un dépôt existant signifie « absent » et ouvre le repli sur les manifestes ; un dépôt introuvable (`DepotIntrouvable` : corps `404 Project Not Found` de GitLab ; pour GitHub, dont le 404 est identique pour un fichier et un dépôt absents, un `GET /repos/:owner/:repo` répondant 404), un jeton refusé (401) ou un accès interdit (403 hors quota, `AccesRefuse`), un quota épuisé (`QuotaEpuise` : 429, ou 403 avec `x-ratelimit-remaining: 0`, `Retry-After` ou un message mentionnant une limite de débit, comme la limite secondaire GitHub signalée sans `Retry-After`), un autre statut, une redirection (jamais suivie) ou une réponse au-delà de `argos.inventory.max-document-bytes` font échouer le rafraîchissement (`ERROR`) sans repli ni modification de l'inventaire. Les segments `.` et `..` sont retirés des chemins, un dépôt GitHub hors de la forme `owner/repo` est refusé, le jeton n'apparaît dans aucun message. Les points d'accès utilisés ne sont pas paginés. Au cours d'un même rafraîchissement (`RepositoryFiles.Lecture`), le dépôt GitHub n'est vérifié qu'une fois, quel que soit le nombre de fichiers absents.
- Le contrat de ces appels est vérifié sans accès à Internet, sur un serveur HTTP local qui rejoue des réponses de `api.github.com` et `gitlab.com` enregistrées le 2026-11-18 sur des dépôts publics, en-têtes compris (`argos-server/src/test/resources/fixtures/scm/enregistrees/`, `chain/ScmContratEnregistreTest`) : SBOM CycloneDX 1.6 trouvée et importée, SBOM absente avec repli sur `package.json`, dépôt introuvable, jeton refusé, artefact interdit. Les limites de débit et l'artefact SBOM GitLab servi en 200 sont composés d'après la documentation des forges (`fixtures/NOTICE`) ; `chain/ScmContractTest` complète ces cas sur des réponses composées (formats SPDX et CycloneDX XML, redirection, taille, chemins hostiles). Aucune réponse n'est enregistrée sur un dépôt pilote.
- Les artefacts de job GitLab ne sont pas lisibles anonymement sur les projets publics essayés (403 enregistré) ; la récupération d'un artefact réel n'est vérifiée qu'avec une réponse composée.
- Écart E-2 du [jeu de référence](../architecture/quality/mesure-correlation-jeu-reference.md) (composant décrit sans PURL) : signalé à l'import et affiché dans l'IHM.
- [DÉCISION — porteur du projet, 2026-11-19 ; E4] Composants ignorés faute de PURL : ils sont affichés dans la vue d'inventaire d'`argos-ui` (web et desktop), à partir du champ déjà exposé par `GET /api/v1/projects/{id}/inventory`.
- Les composants signalés à l'import sont restitués par l'API d'inventaire et affichés par la vue d'inventaire d'`argos-ui`, web et desktop (`argos-ui/src/views/InventaireView.vue`, adresses `/inventaire` et `/inventaire/{id}`, entrée « Inventaire » de la navigation) : l'IHM lit la synthèse `GET /api/v1/projects/{projectId}/inventory/summary` par `appelerApi` (`argos-ui/src/api/inventaire.ts`, décision G5), affiche la synthèse de l'inventaire de référence (origine, date et âge de la source, obsolescence, date d'import, nombre de composants inventoriés), puis la section « Composants ignorés » : nombre total, tableau à en-têtes de colonne (nom, groupe, version, motif) borné comme l'API, ou l'état vide (« Aucun composant ignoré au dernier import. ») ; un projet sans inventaire est nommé comme tel. Les valeurs issues de la SBOM sont rendues comme texte. Le détail d'une alerte mène à la vue d'inventaire de chaque projet cité. Le projet se choisit dans la liste des projets visibles ou se désigne par son identifiant (décision F1 ci-dessous). Les outils MCP ne restituent pas le signalement ; le résultat d'un import manuel (`InventoryService.ImportResult`, réponse des routes d'INV-13) en donne le nombre (`ignored`). Ils sont conservés dans les colonnes `ignored_count` et `ignored_components` de `inventory` (migration V17), sous la RLS de la table.
- [DÉCISION — porteur du projet, 2026-11-19 ; F1] Vue d'inventaire : nouveau point d'accès `GET /api/v1/projects` listant les projets visibles par l'utilisateur (sous RLS, adossé à `InventoryQueries.visibleProjects` ou équivalent existant), et liste de choix du projet dans la vue Inventaire d'`argos-ui` ; les liens depuis les alertes restent.
- [DÉCISION — porteur du projet, 2026-11-19 ; F5] Vue d'inventaire : liste paginée côté serveur des composants inventoriés d'un projet (nom, version, PURL, direct ou transitif), consultable dans la vue.
- Les décisions F1 et F5 sont implémentées (exigence INV-06 [EXIGENCE], tâche 3.8, design.md D7) : `io.argos.api.ProjectResource` (`GET /api/v1/projects`) et `InventoryResource#components` (`GET /api/v1/projects/{projectId}/inventory/components`), adossés à `InventoryQueries.projects` et `InventoryQueries.components`, exécutés sous `argos_app` avec le compte de l'appelant ; `GET /api/v1/projects/{projectId}/inventory` porte l'inventaire et une page de ses composants (PERF-03). La vue d'inventaire d'`argos-ui` (web et desktop) propose la liste de choix « Projet » (libellé « nom du projet — nom de l'espace », 200 premiers projets ; au-delà, un message renvoie à la désignation par identifiant, conservée sous « Ou identifiant du projet ») et la section « Composants inventoriés » : tableau à en-têtes (nom, version, PURL, dépendance), pages de 20, navigation « Page précédente » / « Page suivante » au clavier, position « Page n sur m », annonce dans la région live, focus sur le tableau après un changement de page, état vide (« Aucun composant inventorié. ») et erreurs avec nouvelle tentative. L'ordre des versions est l'ordre alphabétique de la base, et non l'ordre des versions de l'écosystème [EXISTANT] — `InventoryQueries.COMPOSANTS_PAR_NOM` (`ORDER BY name, version`).
- [DÉCISION — porteur du projet, 2026-11-19 ; G4] Toutes les listes paginées de l'API REST refusent un paramètre de pagination non entier par 400 `DONNEE_INVALIDE` (helper `io.argos.api.ParametresPagination`), contrat OpenAPI à jour.
- [DÉCISION — porteur du projet, 2026-11-19 ; G5] L'API fournit la synthèse d'inventaire d'un projet sans la liste des composants (nombres, date, source, composants ignorés faute de PURL) ; la vue Inventaire charge la synthèse et la page de composants affichée, jamais l'inventaire complet.
- [DÉCISION — porteur du projet, 2026-11-19 ; G6] Une seule requête de liste des projets visibles : les outils MCP passent par la requête paginée `InventoryQueries.projects` (ou son équivalent unifié) ; `visibleProjects` disparaît si plus rien ne l'utilise ; comportement des outils MCP inchangé pour l'appelant (cloisonnement, contenu), tests MCP verts.
- Les décisions G4, G5 et G6 sont implémentées (tâche 3.9, design.md D7, révision G) : `GET /api/v1/projects/{projectId}/inventory/summary` (`InventoryResource#summary`, `InventoryQueries.summary`) renvoie `{projectId, status, summary}`, `summary` portant les champs de l'inventaire de référence avec `componentCount` à la place de `components`, mêmes règles d'accès que `/inventory` (404 journalisé hors des espaces de l'appelant, RLS sous `argos_app`) ; `GET /api/v1/projects/{projectId}/inventory` porte l'inventaire et une page de ses composants (`page`, `size`, PERF-03). La vue d'inventaire d'`argos-ui` (web et desktop) lit la synthèse et la page de composants affichée, jamais l'inventaire complet. Les paramètres `page`, `size`, `taille` et `limite` des listes paginées de l'API passent par `ParametresPagination` ; les bornes propres à chaque liste sont conservées. Les outils MCP `get_project_context` et `upcoming_releases` lisent les projets par `InventoryQueries.projects`, page après page (`io.argos.mcp.ProjetsVisibles`) ; `InventoryQueries.projects` est la seule requête de liste des projets visibles. Le résumé des projets de `get_project_context` lit la synthèse de l'inventaire et non ses composants.
- DATA-0054 décrit les migrations V1 à V16 à sa date d'acceptation ; la migration V17 figure dans la liste à jour des migrations d'[arc42 §8.7](../architecture/arc42/08-concepts-transverses.md#87-persistance), qui fait foi pour les migrations suivantes. [DÉCISION — porteur du projet, 2026-11-19 ; F4] DATA-0054 n'est pas modifié ; l'écart est levé.
- La tâche planifiée `inventory-import-quotidien` (`ImportPlanifie`) appelle `InventoryService.importerProjet` pour chaque projet ayant au moins un dépôt (décision J3, INV-07) ; la relance manuelle (`POST …/inventory/refresh`, INV-13) appelle le même traitement pour un projet.
- Import manuel (décision J3, INV-13) : `io.argos.api.InventoryResource` (`importerSbom`, `importerManifestes`, `relancer`) et `ProjectResource` (`creer`, `rattacher`, `detacher`, saisies validées par `SaisieProjet`) appellent les traitements du module `inventory` après le contrôle de rôle ; la vue d'inventaire d'`argos-ui` (web et desktop) propose la création d'un projet (`CreationProjet.vue`), le rattachement et le détachement d'un dépôt, l'envoi d'une SBOM ou de manifestes et la relance (`AlimentationInventaire.vue`), par `argos-ui/src/api/projets.ts`. Aucun outil MCP n'importe un inventaire (ARCH-0059, lecture seule). [EXIGENCE] — MCP-01.
- Le détachement d'un dépôt n'est proposé par la vue d'inventaire qu'une fois un inventaire disponible : le tableau « Dépôts du projet » est alimenté par la synthèse, qui ne liste les dépôts que si son statut vaut `AVAILABLE`. Un dépôt rattaché à un projet encore sans inventaire ne se détache que par l'API.
- L'écriture déclenchée par l'API repose sur le contrôle de rôle du service et non sur la RLS (décision D2 du changement `alimenter-inventaire-et-completer-ihm`) : défense en profondeur moindre que pour les consultations, assumée comme pour les traitements de plateforme (SEC-0055, conséquences négatives).
- Le refus d'un rattachement en double porte sur la forge et l'identifiant du dépôt (`DepotDejaRattache`), quelle que soit la branche.
- Règles P-7 et P-B1 : ni INV-10, COR-02 et COR-06 (niveau d'un composant présent dans plusieurs dépôts : meilleure occurrence, direct dès qu'un dépôt l'utilise directement) ni INV-08 et INV-13 (cible d'un import manuel : dépôt principal, sinon emplacement sans dépôt) ne portent ces règles ; elles sont observées dans le code et prouvées par des tests, sans exigence correspondante dans la spec de référence. Elles restent à faire valider par le porteur du projet, sans adapter la spec au code.
- Un corps HTTP au-delà de `quarkus.http.limits.max-body-size` (24 Mio) est refusé par le serveur HTTP avant l'API. Aucune réponse n'est garantie au client : à l'envoi d'une SBOM d'un octet de plus que la limite, la connexion est coupée pendant l'écriture du corps et le client lève une erreur de socket sans lire de réponse (essai du 2026-12-27, Apache HttpClient sous Windows). Aucune exigence ne porte ce refus et aucun test versionné ne le couvre ; l'effet sur l'inventaire et sur les imports refusés n'a pas été vérifié.
- L'âge affiché est compté en jours entiers et l'obsolescence à la seconde : une SBOM de 30 jours et une seconde affiche « 30 jours » et est signalée obsolète (INV-03-S5) [EXISTANT] — `InventoryQueries` (`Duration.toDays`, `sbomObsolete`).
- Une forge qui sert durablement une SBOM SPDX ou CycloneDX XML fait refuser chaque rafraîchissement (`REJECTED`) sans repli sur les manifestes : un inventaire existant reste en l'état et n'est plus mis à jour tant que la SBOM n'est ni retirée ni remplacée par une SBOM CycloneDX JSON, comme pour une SBOM CycloneDX invalide.

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| Q-INV-1 | Qu'est-ce qui déclenche l'import d'une SBOM ? | levée le 2026-11-19 : interrogation périodique (quotidienne, configurable) des dépôts GitHub/GitLab configurés, par la récupération existante de `scm-connector` ; import manuel existant conservé ; aucun webhook [DÉCISION — porteur du projet, 2026-11-19 ; J3] ; voir INV-07 et INV-08 du changement [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/design.md) | Tech Lead |
| Q-INV-2 | Un changement d'inventaire relance-t-il la corrélation des signaux existants ? | levée le 2026-11-19 : oui, à chaque import d'inventaire d'un projet, pour ce projet ; impacts sans objet traités selon l'état de traitement (J5) [DÉCISION — porteur du projet, 2026-11-19 ; J4] ; voir INV-09 et COR-11 du changement `automatiser-chaine-veille` | architecte |
| Q-INV-3 | Après un import refusé, l'inventaire précédent reste-t-il la référence ? | répondue par la spec de référence pour les cas qu'elle couvre : l'inventaire en place est conservé (INV-07-S2, INV-09-S3, INV-13-S2, INV-13-S3, INV-18-S1) [EXIGENCE] ; [QUESTION] ouverte hors de ces scénarios : aucune décision du porteur du projet n'est consignée | Tech Lead |
| Q-INV-4 | Quels formats de manifeste le repli doit-il lire ? | INV-04 ; [EXISTANT] `io.argos.inventory.ManifestParser` lit `package.json` (section `dependencies`) et `requirements.txt` (preuves : `chain/InventoryTest#inv04S1EtS2RepliSurLesManifestesPuisSbom`, `chain/ScmContractTest`) ; [QUESTION] ouverte : aucune décision du porteur du projet ne fixe la liste des formats | Tech Lead |
| Q-3 (changement) | Âge à partir duquel une SBOM est obsolète ? | répondue le 2026-11-16 et précisée le 2026-12-24 : obsolète à strictement plus de 30 jours de sa date de génération, ou sans date de génération [DÉCISION] ; INV-03 | sécurité / Tech Lead |
| Q-7 (changement) | Versions du schéma CycloneDX acceptées ? | répondue le 2026-11-16 : CycloneDX 1.5 et 1.6, format JSON [DÉCISION] | Tech Lead |

## Traçabilité

Voir la matrice du changement : [`tasks.md`](/openspec/changes/archive/2026-11-20-formaliser-chaine-securite-poc/tasks.md#matrice-de-traçabilité). Les scénarios INV-01-S1 à INV-05-S2 sont vérifiés par `argos-server/src/test/java/io/argos/chain/InventoryTest.java` et `chain/DocumentParsingTest` ; INV-01-S3 l'est aussi par `chain/JeuReferenceCorrelationTest` (composant sans PURL du projet `outil-sans-purl`) et, pour l'affichage dans la vue d'inventaire d'`argos-ui`, par `argos-ui/tests/composants-ignores.test.mjs` (conversion, rendu, règles de l'écran), `argos-ui/tests/inventaire-projet.test.mjs` (synthèse, chargement, erreur et nouvelle tentative, annulation) et les parcours E2E `e2e/tests/inventaire.spec.ts` (portail web) et `e2e/desktop/inventaire.spec.ts` (client desktop). Les scénarios INV-06-S1 à INV-06-S8 sont vérifiés par `argos-server/src/test/java/io/argos/chain/ConsultationInventaireTest.java` (cloisonnement entre espaces, RLS sous `argos_app`, bornes de pagination, paramètres non entiers, tri stable, projet inconnu ou d'un autre espace, synthèse sans composants égale à l'inventaire complet, contrat OpenAPI), `argos-server/src/test/java/io/argos/api/ParametresPaginationTest.java` (paramètres non entiers des autres listes paginées de l'API, décision G4), `argos-server/src/test/java/io/argos/mcp/CloisonnementMcpTest.java` (projets des outils MCP lus page après page, décision G6), `argos-ui/tests/inventaire-listes.test.mjs` (chemins, liste de choix, pages, chargements, rendu du tableau et de la pagination, accessibilité de l'écran), `argos-ui/tests/inventaire-projet.test.mjs` et `argos-ui/tests/composants-ignores.test.mjs` (synthèse lue sur `/inventory/summary`) et les mêmes parcours E2E (choix du projet dans la liste, seconde page atteinte au clavier, synthèse lue sans appel de l'inventaire complet). La récupération GitLab et GitHub est vérifiée par `argos-server/src/test/java/io/argos/chain/ScmContratEnregistreTest.java` (réponses enregistrées) et `chain/ScmContractTest` (réponses composées), forges simulées par un serveur HTTP local (tâche 3.2). INV-07 à INV-10 : matrice du changement [`automatiser-chaine-veille`](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/tasks.md#matrice-de-traçabilité) ; vérifiés le 2026-11-19 (volet B) par `argos-server/src/test/java/io/argos/chain/ImportPlanifieTest.java` (INV-07-S1 à S3, INV-08-S1, S2 : forges simulées par les réponses enregistrées, imports concurrents sous le verrou du projet, aucune route entrante) et `inventory/ImportPlanifieCadenceTest#inv07S4CadenceConfiguree` (INV-07-S4), `chain/RecorrelationImportTest` (INV-09-S1 à S4), `chain/ProjetMultiDepotsTest` (INV-10-S1 à S3, meilleure occurrence P-7, cloisonnement et RLS des nouvelles tables), `chain/MigrationDepotsTest` (INV-10-S4, reprise des données de V19), `chain/ConsultationInventaireTest` (contrat OpenAPI des dépôts) et `argos-ui/tests/inventaire-depots.test.mjs` (affichage des dépôts). INV-11 : matrice du changement [`isoler-erreurs-aux-frontieres`](/openspec/changes/archive/2026-11-25-isoler-erreurs-aux-frontieres/tasks.md#matrice-de-traçabilité) ; vérifiée par `inventory/ParseursInventaireTest#inv11S1PurlMalEncodeEcarteLeResteLu` (INV-11-S1, composant écarté et signalé, le reste de la SBOM lu ; l'import du second projet avec cette SBOM n'est pas rejoué) et `inventory/CheminsEchecInventaireTest#erreurImprevueRetenueEtRelanceeApresLePassage` (INV-11-S2). INV-12 et INV-13 : matrice du changement [`alimenter-inventaire-et-completer-ihm`](/openspec/changes/archive/2026-11-26-alimenter-inventaire-et-completer-ihm/tasks.md#matrice-de-traçabilité) ; vérifiées par `argos-server/src/test/java/io/argos/api/inventaire/AdministrationProjetsTest.java` (`inv12S1CreationDUnProjetAvecSonPremierDepot` à `inv12S5EspaceEtranger`, `inv12S7DetachementDUnDepotInconnu`, `creationSansDepot`), `argos-server/src/test/java/io/argos/api/SaisieProjetTest.java` (`inv12S6SaisieInvalide`), `api/inventaire/ImportManuelTest` (`inv13S1ImportDUneSbomConforme` à `inv13S11ManifestesRefusesSurLaSbomDuDepotPrincipal`) et, pour l'IHM, `argos-ui/tests/vues/inventaire.spec.ts` (Vitest) ; chaque appel du client (méthode et chemin) est vérifié contre l'instantané `argos-ui/src/api/openapi.json` par `argos-ui/tests/contrat-api.test.mjs`, l'instantané contre le schéma servi par `api/ContratClientIhmTest`.

INV-14 ([EXIGENCE] — `2026-11-27-retenir-importer-et-paginer` archivé, design.md D8, D9, DC-3, tâches 5.1 à 5.3) est vérifiée par `chain/ImportPlanifieTest` (`inv14*`) et `inventory/EcritureComposantsTest`.

INV-15 ([EXIGENCE] — [`restreindre-rattachement-depots`](/openspec/changes/archive/2026-12-07-restreindre-rattachement-depots/proposal.md), matrice de [`tasks.md`](/openspec/changes/archive/2026-12-07-restreindre-rattachement-depots/tasks.md#matrice-de-traçabilité)) est vérifiée par `chain/ProprietairesAdmisTest` (`inv15S1` à `inv15S5`), `chain/ForgesSansListeTest` (`inv15S6`, `inv15S7`), `api/SaisieProjetTest` (`inv15*`) et `scm/ProprietairesAdmisTest` (casse, sous-groupes, identifiant numérique, forge sans jeton, liste vide, refus avant toute requête).

INV-16 et INV-17 ([EXIGENCE] — [`borner-imports-inventaire`](/openspec/changes/archive/2026-12-07-borner-imports-inventaire/proposal.md), matrice de [`tasks.md`](/openspec/changes/archive/2026-12-07-borner-imports-inventaire/tasks.md#matrice-de-traçabilité)) sont vérifiées par `chain/BornesImportsTest` (débit réduit et plafonds réduits par un profil de test : `inv16S1`, `inv16S2`, `inv16S4`, `inv17S1`, `inv17S2`, `inv17S4`), `inventory/PlafondsLectureTest` (lecteurs CycloneDX et manifestes, `inv17S3` et `inv17S6` de part et d'autre du plafond d'imbrication), `api/inventaire/ImportManuelTest#inv17S6ImbricationAuPlafondImportee` (64 niveaux, réglage de production) et, pour la fenêtre glissante du débit retrouvé (INV-16-S3), `commun/securite/LimiteurDebitTest`.

INV-18 ([EXIGENCE] — [`borner-memoire-lecture-inventaire`](/openspec/changes/archive/2026-12-02-borner-memoire-lecture-inventaire/proposal.md), matrice de [`tasks.md`](/openspec/changes/archive/2026-12-02-borner-memoire-lecture-inventaire/tasks.md#matrice-de-traçabilité)) est vérifiée par `inventory/PlafondsLectureTest` (`inv18S1…`, `inv18S2…`, `inv18S3…`, `inv18S5…` : document au-delà du plafond suivi d'une fin illisible, refusé pour plafond et non pour illisibilité ; concordance des ensembles comptés), par `chain/BornesImportsTest#inv18S5DocumentAuPlafond` (INV-18-S5, import par l'API) et, pour l'import depuis une forge (INV-18-S4), par `chain/BornesImportsTest#inv18S4SbomTropRicheDUnDepotRefuseeAvantLaFinDuDocument` (complété par `inv17S4ImportPlanifieDUnDepotAuDelaDuPlafond`).
