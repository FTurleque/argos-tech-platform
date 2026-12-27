# Conception : préciser l'obsolescence d'une SBOM et les refus de l'inventaire

**Niveau de conception** : allégée — aucun comportement exécutable ne change. Le changement inscrit dans la spec `inventaire-sbom` des comportements que le code applique déjà, dont le refus de l'import manuel de manifestes quand l'inventaire du dépôt provient d'une SBOM (INV-13-S11, DC-1), et ajoute leurs tests. Ce document porte les preuves de chaque scénario et la stratégie de vérification.

## Contexte technique

Tous les faits ci-dessous sont [EXISTANT], lus dans le code le 2026-12-27. La motivation est dans `proposal.md`.

| Sujet | Comportement du code | Preuve |
|---|---|---|
| Seuil d'obsolescence | une SBOM est obsolète si `date de génération + seuil` est strictement antérieure à l'instant de l'horloge ; à l'égalité, elle ne l'est pas ; un inventaire de repli n'est jamais signalé obsolète | `InventoryQueries#sbomObsolete` |
| Valeur du seuil | `argos.inventory.sbom-max-age`, 30 jours par défaut | `InventoryQueries` (champ `sbomMaxAge`) ; `argos-server/src/main/resources/application.properties:114` |
| Âge affiché | nombre de jours entiers entre la date de génération et l'instant de l'horloge ; absent sans date | `InventoryQueries` (`Duration.between(…).toDays()`) |
| SBOM sans date | importée (`metadata.timestamp` facultatif), puis tenue pour obsolète, sans âge | `CycloneDxParser#dateSource` ; `InventoryQueries#sbomObsolete` |
| Import manuel de manifestes | la cible est le dépôt principal du projet, ou l'emplacement sans dépôt ; si l'inventaire de la cible provient d'une SBOM, ou au-delà du plafond de composants, l'échec est enregistré et la réponse porte `REJECTED` et son motif ; sinon l'inventaire est remplacé avec l'origine `MANIFEST` | `InventoryService#importManifests` ; origine de la cible : `InventoryQueries#originEmplacement` (table `repository_inventory`, ou `inventory` sans dépôt) |
| Corps HTTP | limite du serveur HTTP à 24 Mio (`quarkus.http.limits.max-body-size=24M`), au-dessus de la taille maximale d'un document ; au-delà, 413 selon le commentaire du réglage, mais la connexion est coupée pendant l'envoi et le client ne le lit pas (tâche 2.11) ; il n'est pas déclaré dans `argos-ui/src/api/openapi.json` | `argos-server/src/main/resources/application.properties:123-125` |
| Version de schéma | `specVersion` hors de 1.5 et 1.6 : refus, motif « version de schéma CycloneDX non acceptée : '<version>' (acceptées : 1.5, 1.6) » | `CycloneDxParser.ACCEPTED_SPEC_VERSIONS`, `CycloneDxParser#specVersion` |
| Refus d'une SBOM importée manuellement | l'échec est enregistré avec son motif, la réponse porte `REJECTED`, l'inventaire n'est pas écrit | `InventoryService#importSbom` |
| Taille d'un document | refus si le nombre d'octets est strictement supérieur à `argos.inventory.max-document-bytes` (20 971 520), avant toute lecture du JSON ; motif « document de <n> octets au-delà de la taille maximale » | `CycloneDxParser#racine` ; `argos-server/src/main/resources/application.properties:116` |
| Imbrication | la pré-lecture passe au contrôle le nombre de conteneurs ouverts après chaque ouverture, objet racine compris ; refus si ce nombre est strictement supérieur à `argos.inventory.profondeur-max` (64) | `PreLectureComposants#parcourir` ; `PlafondsLecture#verifierProfondeur` ; `argos-server/src/main/resources/application.properties:122` |
| Taille de page des composants | 50 sans paramètre ; une valeur hors de 1 à 200 est ramenée à la borne la plus proche, sans erreur | `InventoryResource#components` ; `InventoryQueries.DEFAULT_PAGE_SIZE`, `MAX_PAGE_SIZE` et `boundedSize` |
| Autorisation d'un import manuel | authentification, lecture de l'espace du projet (404 sans refus journalisé si le projet est inconnu), appartenance à l'espace (404, refus `NON_MEMBRE`), rôle (403), débit (429), puis lecture du document | `InventoryResource#importerSbom`, `#importerManifestes`, `#relancer`, `#autoriserImport` et `#admettreImport` ; `Access#member`, `#contributor` et `#outOfScope` |
| Détachement d'un dépôt | la suppression porte sur l'identifiant du dépôt et sur le projet ; si aucune ligne n'est supprimée, ni reconstitution ni événement de recorrélation, et la réponse est 404 | `InventoryStore#detacherDepot` ; `ProjectResource#detacher` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| INV-03 | Contexte technique (seuil, valeur, âge affiché, SBOM sans date) ; D1 | DF-INV-2 de la fiche (existant) |
| INV-05 | Contexte technique (version de schéma, refus d'une SBOM) | DF-INV-1 de la fiche (existant) |
| INV-06 | Contexte technique (taille de page) ; D2 | DF-INV-3 de la fiche (existant) |
| INV-12 | Contexte technique (détachement) | aucun |
| INV-13 | Contexte technique (autorisation, taille, import de manifestes, corps HTTP) ; D4 ; Traitements et interactions | DF-INV-1 de la fiche (existant) ; DC-1 |
| INV-17 | Contexte technique (imbrication) ; D5 | DF-INV-1 de la fiche (existant) |

## Vues du changement

Niveau « allégée » : seule la séquence du scénario INV-13-S11, qu'aucune vue en vigueur ne montre, est exigée. Les autres vues en vigueur de la [fiche](/docs/specifications/inventaire-sbom.md) couvrent déjà les exigences du delta, et en dessiner une seconde version serait une copie concurrente :

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Séquence nominale et refus | sequenceDiagram (UML) | DC-1 | que traverse l'import manuel de manifestes, et où est-il refusé quand l'inventaire provient d'une SBOM ? | Surfaces (`api`), Inventaire et forges (`inventory`), Données | INV-13 (S4, S6, S7, S11) | DF-INV-7 dans la [fiche](/docs/specifications/inventaire-sbom.md), tâche 3.5 |

| Vue exigée par les règles | Fait qui la rend sans objet |
|---|---|
| Composants | niveau « allégée » ; aucune partie ni dépendance ne change |
| Séquence de l'import d'une SBOM et de la consultation | DF-INV-1 montre déjà l'import d'une SBOM et son refus, DF-INV-3 la consultation paginée et le 404 d'un autre espace ; aucun message n'y est ajouté ni retiré |
| Activité ou décision | DF-INV-2 montre déjà la décision « SBOM générée depuis plus de 30 jours ? » ; seul son libellé est à préciser (tâche 3.2) |
| Domaine | aucun type, port ni record public ne change |
| États | DF-INV-6 montre déjà le cycle de vie de l'inventaire d'un dépôt ; la transition de la référence SBOM vers le repli, que le code refuse, en est retirée (tâche 5.3) |
| Persistance, paquets, cas d'utilisation, déploiement, contexte externe | ni table, ni dépendance entre modules, ni acteur, route ou outil, ni conteneur, ni système externe ne change |

## Objectifs et non-objectifs

**Objectifs :**
- écrire les bornes et les refus tels que le code les applique, avec leur preuve ;
- donner à chaque scénario nouveau un test qui le nomme ;
- décrire le refus décidé de l'import manuel de manifestes sur un inventaire issu d'une SBOM, que le code applique.

**Non-objectifs :**
- recoder le refus d'INV-13-S11, déjà dans le code ;
- étendre le refus à l'import planifié depuis une forge ;
- scinder INV-01 ou INV-14, réécrire INV-08-S1 ou INV-10-S4.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `inventory` (`InventoryService`, méthode `importManifests`) | refuser l'import manuel de manifestes quand l'inventaire de la cible provient d'une SBOM, enregistrer l'échec | modifier l'import d'une SBOM ni l'import planifié | existant ; Javadoc corrigée (groupe 5 des tâches) |
| `api` (`InventoryResource`) | autorisation, débit, restitution de l'issue | changer de contrat | existant, non modifié |

## Modèle de domaine et invariants

Non applicable — le modèle ne change pas.

## Traitements et interactions

Import d'une SBOM et consultation : voir DF-INV-1 et DF-INV-3 de la fiche, inchangés.

### DC-1 — Que traverse l'import manuel de manifestes, et où est-il refusé quand l'inventaire provient d'une SBOM ?

Type : sequenceDiagram (UML) · Portée : existant · Exigences : INV-13 (S4, S6, S7, S11)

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
            Store->>DB: remplace l'inventaire du dépôt cible
            Svc-->>Api: IMPORTED, origine MANIFEST
            Api-->>Contrib: 200, statut IMPORTED (INV-13-S4)
        end
    end
```

| Étape | Précision | Preuve |
|---|---|---|
| Autorisation | appartenance à l'espace, rôle, puis débit (INV-16), avant toute lecture des manifestes | `InventoryResource#importerManifestes` |
| Dépôt cible | dépôt principal du projet, ou emplacement sans dépôt | `InventoryService`, méthode `depotPrincipal` |
| Lecture de l'origine | origine du dernier import du dépôt cible, ou de l'inventaire du projet pour un emplacement sans dépôt | `InventoryQueries#originEmplacement` |
| Refus | même forme que le plafond de composants : échec enregistré (`recordFailure`), réponse 200 `REJECTED` avec un motif qui dit que l'inventaire provient d'une SBOM, aucune écriture de l'inventaire, aucune recorrélation | `InventoryService#importManifests`, `InventoryService.MOTIF_SBOM_EN_PLACE` |

Le diagramme ne montre ni le plafond de composants (INV-17-S2), ni les manifestes illisibles (statut `NONE`), ni le refus de débit (INV-16), inchangés.

## Règles de décision

Non applicable — voir DF-INV-2 de la fiche.

## Acteurs et cas d'utilisation

Non applicable — aucun acteur, écran, route ni outil nouveau.

## États et transitions

Voir DF-INV-6 de la fiche : aucun état n'est ajouté ; la transition « manifestes importés à la main » depuis la référence SBOM en est retirée, le code la refusant.

## Contrats d'interface

Aucun champ ni code nouveau. `POST /api/v1/projects/{projectId}/inventory/manifests` rend le statut `REJECTED`, déjà dans son contrat, pour INV-13-S11. Le refus d'un corps trop grand vient du serveur HTTP, avant la ressource : il n'est pas déclaré dans le contrat.

## Persistance et intégrité

Non applicable — aucune table, colonne ni contrainte ne change.

## Transactions, concurrence et idempotence

INV-13-S11 : la lecture de l'origine et le remplacement ne sont pas dans la même transaction (`importManifests` lit l'origine par `InventoryQueries#originEmplacement`, puis appelle `store.replace`). Une SBOM importée entre les deux par un autre appel serait remplacée par les manifestes ; la fiche le dit sous DF-INV-7.

## Sécurité et isolation

Aucun changement. INV-13-S7 fixe l'ordre existant : l'appelant d'un autre espace reçoit 404 avant toute lecture du document, de sorte qu'aucun statut `REJECTED` ni aucun échec d'import ne révèle l'existence du projet ; son appel ne consomme pas le débit d'INV-16, compté après le contrôle de rôle.

## Gestion des erreurs et reprise

Le refus d'INV-13-S11 n'est pas une erreur technique : la réponse est 200 et l'échec est consultable parmi les imports refusés du projet, comme pour le plafond de composants. Un nouvel envoi des mêmes manifestes reçoit le même refus tant que l'inventaire provient d'une SBOM.

## Observabilité

Non applicable — les refus `NON_MEMBRE` sont déjà journalisés dans `refus_acces`.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Aucune migration. Un client qui envoie des manifestes sur un projet doté d'une SBOM reçoit `REJECTED` : même forme de réponse qu'`IMPORTED`, et l'IHM embarquée par les postes installés a déjà un libellé pour ce statut (`argos-ui/src/contenu/alimentation.ts`). Retour arrière : annuler le commit du changement.

## Déploiement et systèmes externes

Non applicable.

## Recherche dans l'existant

Non applicable — le changement n'écrit aucun mécanisme. Pour les tests, le socle fournit déjà ce qu'il faut : `argos-server/src/test/java/io/argos/testsupport/HorlogeReglable.java` (instant fixé, employé par `argos-server/src/test/java/io/argos/chain/CorrelationDiffereeTest.java`) pour les bornes d'INV-03, et `argos-server/src/test/java/io/argos/testsupport/Fixtures.java` pour les SBOM CycloneDX.

## Décisions, alternatives et compromis

### D1 — INV-03 porte la borne pour l'affichage, COR-06 pour le niveau

- **Statut** : [DÉCISION] pour le seuil, la référence du délai et la SBOM sans date de génération (décision du porteur du projet, 2026-12-24) ; [PROPOSITION] pour la répartition.
- **Choix** : l'énoncé d'INV-03 dit « date de génération absente ou remontant à strictement plus de 30 jours » et reçoit deux scénarios de borne et un scénario sans date (INV-03-S6) sur le signalement ; les scénarios sur le niveau d'un impact restent dans COR-06 (changement `preciser-obsolescence-et-transitions-des-impacts`), avec la même formulation et les mêmes cas : 30 jours exacts, 30 jours et une seconde, sans date de génération.
- **Justification** : un seul calcul sert les deux effets (`sbomObsolete`), mais chacun s'observe sur une surface différente ; chaque capacité prouve le sien.
- **Alternatives écartées** : renvoyer INV-03 à COR-06 sans scénario — la revue demande la borne sur INV-03 ; remplacer INV-03-S3 (31 jours) par le scénario à 30 jours et une seconde — un scénario existant ne se retire pas sans raison, et son test existe.
- **Compromis** : le seuil est écrit dans deux capacités ; les deux changements citent la même décision.
- **ADR** : non : décision locale ; BE-0058 (Accepté) est appliqué.

### D2 — Les bornes de pagination sont dans l'énoncé d'INV-06

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-24 (Q-3 de la proposition).
- **Choix** : l'énoncé d'INV-06 dit « pages de 1 à 200, 50 par défaut, une taille hors bornes étant ramenée à la borne la plus proche » ; INV-06-S5 à INV-06-S8 en donnent les scénarios aux bornes.
- **Justification** : les valeurs sont celles du code (`InventoryQueries.DEFAULT_PAGE_SIZE`, `MAX_PAGE_SIZE`, `boundedSize`) et le porteur les valide comme exigence ; une valeur hors bornes est ramenée sans erreur, ce que la description de l'API annonce déjà.
- **Alternatives écartées** : garder « pages de taille bornée » et ne donner les valeurs que par les scénarios — l'exigence resterait sans valeur (constat c de la revue) ; refuser par un 400 une taille hors bornes — changement de contrat que personne ne demande.
- **Compromis** : l'énoncé d'INV-06 approche la limite de 500 caractères ; sa ligne Source regroupe les décisions du porteur.
- **ADR** : non.

### D3 — Aucune exigence ajoutée

- **Statut** : [PROPOSITION].
- **Choix** : chaque scénario nouveau se rattache à une exigence existante dont il précise un refus ou une borne.
- **Justification** : la règle `specs` demande de modifier l'exigence qui décrit déjà le comportement plutôt que d'en ajouter une voisine ; aucun des comportements ajoutés ne sort de l'énoncé de son exigence.
- **Alternatives écartées** : une exigence nouvelle pour la taille maximale d'un document — INV-13-S3 la porte déjà.
- **Compromis** : INV-13 atteint onze scénarios.
- **ADR** : non.

### D4 — L'import manuel de manifestes est refusé sur un inventaire issu d'une SBOM

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-24 (Q-2 de la proposition, « Défauts à corriger »).
- **Choix** : INV-13-S11 décrit le refus, dans la forme du plafond de composants : réponse 200, statut `REJECTED`, motif qui dit que l'inventaire provient d'une SBOM, échec enregistré, inventaire issu de la SBOM conservé. L'énoncé d'INV-13 cite INV-04. INV-13-S4 (projet sans SBOM) reste vrai. Le code applique déjà ce refus.
- **Justification** : INV-04 fait des manifestes un repli « lorsqu'aucune SBOM n'est disponible » ; remplacer une SBOM par un inventaire de repli abaisse le niveau des impacts (COR-06) sans que l'utilisateur le demande.
- **Alternatives écartées** : un 409 — l'import de manifestes rend déjà ses refus par un statut dans une réponse 200, et un code nouveau changerait le contrat ; admettre le remplacement dans INV-04 et INV-13-S4 — écarté par le porteur ; une exigence nouvelle — INV-04 et INV-13 portent déjà la règle (D3).
- **Compromis** : le libellé exact du motif est laissé au code (`InventoryService.MOTIF_SBOM_EN_PLACE`) : le scénario exige seulement qu'il dise que l'inventaire provient d'une SBOM.
- **ADR** : non : décision locale.

### D5 — INV-17, scénario 5 se retire de la spec de référence et du delta ensemble

- **Statut** : [DÉCISION] pour le retrait (décision du porteur du projet, 2026-12-24, Q-5) ; [PROPOSITION] pour le moyen.
- **Choix** : la tâche 3.6 retire INV-17, scénario 5 de la spec de référence et du bloc MODIFIED d'INV-17 dans le même commit, et la tâche 2.12 renomme les deux tests qui portaient son nom pour citer INV-18-S5.
- **Justification** : `openspec validate --strict` (OpenSpec 2.4.1) refuse un MODIFIED qui omet un scénario de la spec de référence, et l'archivage refuserait de le retirer. Une fois le scénario absent de la spec de référence, le bloc sans lui est valide.
- **Alternatives écartées** : REMOVED d'INV-17 puis ADDED sous un autre identifiant — retire un identifiant que citent INV-18, la configuration du serveur et les tests, pour un doublon de scénario ; garder le doublon — contraire à la décision.
- **Compromis** : le retrait modifie la spec de référence hors archivage, comme la correction des lignes Source d'INV-15 et d'INV-16.
- **ADR** : non.

## Risques

- Un test de borne qui dépend de l'heure réelle (INV-03-S4, INV-03-S5) → horloge fixée par `HorlogeReglable` ; `Instant.now()` rendrait le cas « 30 jours exacts » faux d'une fraction de seconde.
- Un document de 20 971 520 octets rempli par une seule chaîne peut être refusé pour une autre borne du lecteur JSON (longueur d'une chaîne), avec le motif « JSON illisible » → le test d'INV-13-S9 atteint la taille par des espaces entre les jetons, ou par plusieurs champs. La valeur de cette autre borne n'a pas été relevée.
- Un test d'INV-13-S9 et d'INV-13-S10 envoie deux corps de 20 Mio : mémoire et durée du test à surveiller ; le test existant d'INV-13-S3 envoie déjà 21 000 000 caractères.
- Le décompte des niveaux d'INV-17-S6 inclut l'objet racine : un test qui l'oublie construit 65 niveaux et obtient un refus.

## Écarts code / tests / specs / documentation

| Écart | Sources comparées | Traitement |
|---|---|---|
| SBOM sans date de génération tenue pour obsolète | `InventoryQueries#sbomObsolete` ; INV-03, COR-06 | inscrit dans INV-03 (décision du porteur du projet, 2026-12-24, Q-1) ; INV-03-S6, tâche 1.5 |
| Fiche : l'import manuel de manifestes y remplace encore un inventaire issu d'une SBOM, que le code et INV-13-S11 refusent | fiche (DF-INV-6, « Écarts constatés ») ; `InventoryService#importManifests` ; INV-04, INV-13-S11 | fiche corrigée (décision du porteur du projet, 2026-12-24, Q-2) ; D4, tâche 5.3 |
| INV-17, scénario 5, doublon d'INV-18-S5 | `openspec/specs/inventaire-sbom/spec.md` ; décision du 2026-12-24 (Q-5) | D5, tâches 2.12 et 3.6 |
| Fiche : « obsolète 30 jours après sa date de génération » (qualités mesurables, question Q-3 du changement d'origine), libellé de DF-INV-2 | fiche ; décision du 2026-12-24 | tâches 3.1 et 3.2 |
| Javadoc « aucune API ne l'expose » | `InventoryService#detacherDepot` ; `ProjectResource#detacher` | corrigée, tâche 5.3 |
| Corps HTTP au-delà de 24 Mio : 413 annoncé, non observable à l'envoi | `argos-server/src/main/resources/application.properties:123-125` ; essai de la tâche 2.11 | aucun scénario ; écart consigné dans la fiche (décision du porteur du projet, 2026-12-27) |

## Stratégie de vérification

Niveau « intégration » : application démarrée et base réelle, comme `argos-server/src/test/java/io/argos/api/inventaire/ImportManuelTest.java` et `argos-server/src/test/java/io/argos/chain/ConsultationInventaireTest.java`, qui portent déjà des preuves de même nature (jetons réels, RLS sous `argos_app`). INV-17-S6 se prouve au niveau du lecteur et par l'API, comme INV-17-S3 dans `argos-server/src/test/java/io/argos/inventory/PlafondsLectureTest.java`.

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| INV-03-S3 | intégration | `chain/InventoryTest#inv03S3SbomObsolete` | exécuté |
| INV-03-S4, INV-03-S5 | intégration | `chain/InventoryTest#inv03S4SbomDeTrenteJoursExactsNonObsolete`, `#inv03S5SbomDeTrenteJoursEtUneSecondeObsolete`, horloge fixée | exécuté |
| INV-03-S6 | intégration | `chain/InventoryTest#inv03S6SbomSansDateDeGenerationObsolete` | exécuté |
| INV-05-S1 | intégration | `chain/InventoryTest#inv05S1SbomNonConformeRefuseeEtMotifConsultable`, qui garde le cas de la version 1.4 et reçoit celui d'un document qui n'est pas du CycloneDX | exécuté |
| INV-05-S2 | intégration | `chain/InventoryTest#inv05S2VersionDeSchemaNonAcceptee` | exécuté |
| INV-06-S5 à INV-06-S8 | intégration | `chain/ConsultationInventaireTest` (`inv06S5TailleDePageALaBorneHaute` à `inv06S8TailleDePageNonPrecisee`) | exécuté |
| INV-12-S7 | intégration | `api/inventaire/AdministrationProjetsTest#inv12S7DetachementDUnDepotInconnu` | exécuté |
| INV-13-S7, INV-13-S8 | intégration | `api/inventaire/ImportManuelTest#inv13S7AppelantDUnAutreEspace`, `#inv13S8ProjetInconnu` | exécuté |
| INV-13-S9, INV-13-S10 | intégration | `api/inventaire/ImportManuelTest#inv13S9DocumentALaTailleMaximale`, `#inv13S10DocumentDUnOctetAuDelaDeLaTailleMaximale` | exécuté |
| INV-13-S11 | intégration | `api/inventaire/ImportManuelTest#inv13S11ManifestesRefusesSurUnInventaireIssuDUneSbom` (projet sans dépôt), `#inv13S11ManifestesRefusesSurLaSbomDuDepotPrincipal` ; appariés à `#inv13S4ImportDeManifestes` (projet sans SBOM : `IMPORTED`) | exécuté |
| INV-17, scénario 5 (retiré) | intégration et unitaire | `chain/BornesImportsTest#inv18S5DocumentAuPlafond`, `inventory/PlafondsLectureTest#inv18S5DocumentAuPlafondLu`, qui citent INV-18-S5 | exécuté |
| INV-17-S6 | unitaire et intégration | `inventory/PlafondsLectureTest#inv17S6ImbricationAuPlafond`, `api/inventaire/ImportManuelTest#inv17S6ImbricationAuPlafondImportee` | exécuté |

## Documentation durable impactée

- [/docs/specifications/inventaire-sbom.md](/docs/specifications/inventaire-sbom.md) : en-tête (changement cité), qualités mesurables (seuil strict, bornes de pagination), interprétation d'INV-03 (SBOM sans date : règle validée), question Q-3 du changement d'origine, libellé de DF-INV-2, écart d'INV-04 (levé), DF-INV-6, scénarios INV-17-S1 à INV-17-S4 et INV-17-S6, critères d'acceptation, traçabilité, DF-INV-7.
- [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de la capacité et inventaire des diagrammes.
- DC-1 : reportée en DF-INV-7 dans la fiche et inscrite à l'inventaire des `DF-*` du registre (tâche 3.5). Arc42 : entrée « Import manuel » du glossaire (§12).

## Questions ouvertes

Aucune : Q-1 à Q-5 de la proposition sont répondues le 2026-12-24.
