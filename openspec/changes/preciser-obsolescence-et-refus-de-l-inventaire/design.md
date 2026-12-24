# Conception : préciser l'obsolescence d'une SBOM et les refus de l'inventaire

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il inscrit dans la spec `inventaire-sbom` des comportements que le code applique déjà, et prévoit des tests. Ce document porte les preuves `chemin:ligne` de chaque scénario et la stratégie de vérification ; les autres sections du gabarit sont sans objet.

## Contexte technique

Tous les faits ci-dessous sont [EXISTANT], lus dans le worktree le 2026-12-24. Aucun test n'a été exécuté pour ce changement. La motivation est dans `proposal.md`.

| Sujet | Comportement du code | Preuve |
|---|---|---|
| Seuil d'obsolescence | une SBOM est obsolète si `date de génération + seuil` est strictement antérieure à l'instant de l'horloge ; à l'égalité, elle ne l'est pas ; un inventaire de repli n'est jamais signalé obsolète | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:457-459` |
| Valeur du seuil | `argos.inventory.sbom-max-age`, 30 jours par défaut | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:154-155` ; `argos-server/src/main/resources/application.properties:114` |
| Âge affiché | nombre de jours entiers entre la date de génération et l'instant de l'horloge ; absent sans date | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:252` |
| SBOM sans date | importée (`metadata.timestamp` facultatif), puis tenue pour obsolète | `argos-server/src/main/java/io/argos/inventory/CycloneDxParser.java:90-94` ; `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:458` |
| Version de schéma | `specVersion` hors de 1.5 et 1.6 : refus, motif « version de schéma CycloneDX non acceptée : '<version>' (acceptées : 1.5, 1.6) » | `argos-server/src/main/java/io/argos/inventory/CycloneDxParser.java:31` et `67-78` |
| Refus d'une SBOM importée manuellement | l'échec est enregistré avec son motif, la réponse porte `REJECTED`, l'inventaire n'est pas écrit | `argos-server/src/main/java/io/argos/inventory/InventoryService.java:108-118` |
| Taille d'un document | refus si le nombre d'octets est strictement supérieur à `argos.inventory.max-document-bytes` (20 971 520), avant toute lecture du JSON ; motif « document de <n> octets au-delà de la taille maximale » | `argos-server/src/main/java/io/argos/inventory/CycloneDxParser.java:55-59` ; `argos-server/src/main/resources/application.properties:116` |
| Imbrication | la pré-lecture passe au contrôle le nombre de conteneurs ouverts après chaque ouverture, objet racine compris ; refus si ce nombre est strictement supérieur à `argos.inventory.profondeur-max` (64) | `argos-server/src/main/java/io/argos/inventory/PreLectureComposants.java:71` ; `argos-server/src/main/java/io/argos/inventory/PlafondsLecture.java:70-75` ; `argos-server/src/main/resources/application.properties:122` |
| Taille de page des composants | 50 sans paramètre ; une valeur hors de 1 à 200 est ramenée à la borne la plus proche, sans erreur | `argos-server/src/main/java/io/argos/api/InventoryResource.java:151-161` ; `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:121`, `124`, `289` et `472-474` |
| Autorisation d'un import manuel | authentification, lecture de l'espace du projet (404 sans refus journalisé si le projet est inconnu), appartenance à l'espace (404, refus `NON_MEMBRE`), rôle (403), débit (429), puis lecture du document | `argos-server/src/main/java/io/argos/api/InventoryResource.java:185-188`, `202-205`, `216-218` et `229-243` ; `argos-server/src/main/java/io/argos/api/security/Access.java:47-53`, `67-78` et `96-99` |
| Détachement d'un dépôt | la suppression porte sur l'identifiant du dépôt et sur le projet ; si aucune ligne n'est supprimée, ni reconstitution ni événement de recorrélation, et la réponse est 404 | `argos-server/src/main/java/io/argos/inventory/InventoryStore.java:138-153` ; `argos-server/src/main/java/io/argos/api/ProjectResource.java:150-155` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| INV-03 | Contexte technique (seuil, valeur, âge affiché) ; D1 | DF-INV-2 de la fiche (existant) |
| INV-05 | Contexte technique (version de schéma, refus d'une SBOM) | DF-INV-1 de la fiche (existant) |
| INV-06 | Contexte technique (taille de page) ; D2 | DF-INV-3 de la fiche (existant) |
| INV-12 | Contexte technique (détachement) | aucun |
| INV-13 | Contexte technique (autorisation, taille) | DF-INV-1 de la fiche (existant) |
| INV-17 | Contexte technique (imbrication) | DF-INV-1 de la fiche (existant) |

## Vues du changement

Non applicable — aucun comportement exécutable ne change, donc aucune vue nouvelle n'est à dessiner. Les vues en vigueur de la [fiche](/docs/specifications/inventaire-sbom.md) couvrent déjà les exigences du delta, et en dessiner une seconde version serait une copie concurrente :

| Vue exigée par les règles | Fait qui la rend sans objet |
|---|---|
| Composants | aucune partie ni dépendance ne change |
| Séquence nominale et refus | DF-INV-1 montre déjà l'import d'une SBOM et son refus, DF-INV-3 la consultation paginée et le 404 d'un autre espace ; aucun message n'est ajouté ni retiré |
| Activité ou décision | DF-INV-2 montre déjà la décision « SBOM générée depuis plus de 30 jours ? » ; seul son libellé est à préciser (tâche 3.2) |
| Domaine | aucun type, port ni record public ne change |
| États | DF-INV-6 montre déjà le cycle de vie de l'inventaire d'un dépôt ; aucune issue d'import n'est ajoutée |
| Persistance, paquets, cas d'utilisation, déploiement, contexte externe | ni table, ni dépendance entre modules, ni acteur, route ou outil, ni conteneur, ni système externe ne change |

## Objectifs et non-objectifs

**Objectifs :**
- écrire les bornes et les refus tels que le code les applique, avec leur preuve ;
- donner à chaque scénario nouveau un test qui le nomme.

**Non-objectifs :**
- modifier le code de production ;
- trancher le sort d'une SBOM sans date de génération (Q-1) ni celui de l'import de manifestes sur un inventaire issu d'une SBOM (Q-2) ;
- scinder INV-01 ou INV-14, retirer un scénario en double, réécrire INV-08-S1 ou INV-10-S4.

## Composants impactés, responsabilités et frontières

Non applicable — aucun composant n'est modifié ; `inventory` et la couche `api` sont seulement décrits.

## Modèle de domaine et invariants

Non applicable — le modèle ne change pas.

## Traitements et interactions

Non applicable — voir DF-INV-1 et DF-INV-3 de la fiche.

## Règles de décision

Non applicable — voir DF-INV-2 de la fiche.

## Acteurs et cas d'utilisation

Non applicable — aucun acteur, écran, route ni outil nouveau.

## États et transitions

Non applicable — voir DF-INV-6 de la fiche ; aucun état ni transition n'est ajouté ou retiré.

## Contrats d'interface

Aucun changement. Les réponses décrites sont déjà dans le contrat (`argos-ui/src/api/openapi.json`) : 200 et 404 de `POST /api/v1/projects/{projectId}/inventory/sbom`, de `…/manifests` et de `…/refresh`, 404 de `DELETE /api/v1/projects/{projectId}/repositories/{repositoryId}`, paramètre `size` de `GET /api/v1/projects/{projectId}/inventory/components`.

## Persistance et intégrité

Non applicable — aucune table, colonne ni contrainte ne change.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Aucun changement. INV-13-S7 fixe l'ordre existant : l'appelant d'un autre espace reçoit 404 avant toute lecture du document, de sorte qu'aucun statut `REJECTED` ni aucun échec d'import ne révèle l'existence du projet ; son appel ne consomme pas le débit d'INV-16, compté après le contrôle de rôle.

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable — les refus `NON_MEMBRE` sont déjà journalisés dans `refus_acces`.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Non applicable — aucun déploiement. Retour arrière : retirer le delta avant archivage.

## Déploiement et systèmes externes

Non applicable.

## Recherche dans l'existant

Non applicable — le changement n'écrit aucun mécanisme. Pour les tests, le socle fournit déjà ce qu'il faut : `argos-server/src/test/java/io/argos/testsupport/HorlogeReglable.java` (instant fixé, employé par `argos-server/src/test/java/io/argos/chain/CorrelationDiffereeTest.java`) pour les bornes d'INV-03, et `argos-server/src/test/java/io/argos/testsupport/Fixtures.java` pour les SBOM CycloneDX.

## Décisions, alternatives et compromis

### D1 — INV-03 porte la borne pour l'affichage, COR-06 pour le niveau

- **Statut** : [DÉCISION] pour le seuil (porteur du projet, 2026-12-24) ; [PROPOSITION] pour la répartition.
- **Choix** : l'énoncé d'INV-03 dit « strictement plus de 30 jours » et reçoit deux scénarios de borne sur le signalement ; les scénarios sur le niveau d'un impact restent dans COR-06 (changement `preciser-obsolescence-et-transitions-des-impacts`), avec la même formulation et les mêmes valeurs : 30 jours exacts, 30 jours et une seconde.
- **Justification** : un seul calcul sert les deux effets (`sbomObsolete`), mais chacun s'observe sur une surface différente ; chaque capacité prouve le sien.
- **Alternatives écartées** : renvoyer INV-03 à COR-06 sans scénario — la revue demande la borne sur INV-03 ; remplacer INV-03-S3 (31 jours) par le scénario à 30 jours et une seconde — un scénario existant ne se retire pas sans raison, et son test existe.
- **Compromis** : le seuil est écrit dans deux capacités ; les deux changements citent la même décision.
- **ADR** : non : décision locale ; BE-0058 (Accepté) est appliqué.

### D2 — Les bornes de pagination entrent par des scénarios, pas par l'énoncé

- **Statut** : [PROPOSITION].
- **Choix** : INV-06 garde « pages de taille bornée » ; INV-06-S5 à INV-06-S8 donnent les valeurs du code (1, 200, 50 par défaut).
- **Justification** : l'énoncé d'une exigence ne change que sur décision du porteur, et celle du 2026-12-24 sur les limites du code n'énumère pas la pagination. Les scénarios décrivent un comportement livré, déjà consigné [EXISTANT] dans la fiche.
- **Alternatives écartées** : écrire « de 1 à 200, 50 par défaut » dans l'énoncé — sans décision (Q-3) ; ne rien écrire — la borne resterait sans scénario (constat b de la revue).
- **Compromis** : les valeurs figurent dans des scénarios sans être dans l'énoncé, jusqu'à la réponse à Q-3.
- **ADR** : non.

### D3 — Aucune exigence ajoutée

- **Statut** : [PROPOSITION].
- **Choix** : chaque scénario nouveau se rattache à une exigence existante dont il précise un refus ou une borne.
- **Justification** : la règle `specs` demande de modifier l'exigence qui décrit déjà le comportement plutôt que d'en ajouter une voisine ; aucun des comportements ajoutés ne sort de l'énoncé de son exigence.
- **Alternatives écartées** : une exigence nouvelle pour la taille maximale d'un document — INV-13-S3 la porte déjà.
- **Compromis** : INV-13 atteint dix scénarios.
- **ADR** : non.

## Risques

- Un test de borne qui dépend de l'heure réelle (INV-03-S4, INV-03-S5) → horloge fixée par `HorlogeReglable` ; `Instant.now()` rendrait le cas « 30 jours exacts » faux d'une fraction de seconde.
- Un document de 20 971 520 octets rempli par une seule chaîne peut être refusé pour une autre borne du lecteur JSON (longueur d'une chaîne), avec le motif « JSON illisible » → le test d'INV-13-S9 atteint la taille par des espaces entre les jetons, ou par plusieurs champs. La valeur de cette autre borne n'a pas été relevée.
- Un test d'INV-13-S9 et d'INV-13-S10 envoie deux corps de 20 Mio : mémoire et durée du test à surveiller ; le test existant d'INV-13-S3 envoie déjà 21 000 000 caractères.
- Le décompte des niveaux d'INV-17-S6 inclut l'objet racine : un test qui l'oublie construit 65 niveaux et obtient un refus.

## Écarts code / tests / specs / documentation

| Écart | Sources comparées | Traitement |
|---|---|---|
| SBOM sans date de génération tenue pour obsolète, sans exigence | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:458` ; INV-03, COR-06 | Q-1 de la proposition ; non inscrit |
| Import manuel de manifestes sur un inventaire issu d'une SBOM | `argos-server/src/main/java/io/argos/inventory/InventoryService.java:129-146` ; INV-04, INV-13-S4 | Q-2 de la proposition ; hors périmètre |
| Fiche : « obsolète 30 jours après sa date de génération » (qualités mesurables, question Q-3 du changement d'origine), libellé de DF-INV-2 | fiche ; décision du 2026-12-24 | tâches 3.1 et 3.2 |
| Javadoc « aucune API ne l'expose » | `argos-server/src/main/java/io/argos/inventory/InventoryService.java:186-189` ; `argos-server/src/main/java/io/argos/api/ProjectResource.java:143-155` | signalé ; correction de code hors de ce changement |
| Corps HTTP au-delà de 24 Mio : 413, sans scénario ni test | `argos-server/src/main/resources/application.properties:125` ; INV-13 | Q-4 de la proposition |

## Stratégie de vérification

Niveau « intégration » : application démarrée et base réelle, comme `argos-server/src/test/java/io/argos/api/inventaire/ImportManuelTest.java` et `argos-server/src/test/java/io/argos/chain/ConsultationInventaireTest.java`, qui portent déjà des preuves de même nature (jetons réels, RLS sous `argos_app`). INV-17-S6 se prouve au niveau du lecteur, comme INV-17-S3 dans `argos-server/src/test/java/io/argos/inventory/PlafondsLectureTest.java`.

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| INV-03-S3 | intégration | `chain/InventoryTest#sbomDePlusDeTrenteJoursObsolete`, à renommer pour nommer le scénario | à renommer |
| INV-03-S4, INV-03-S5 | intégration | deux méthodes à écrire dans `InventoryTest`, horloge fixée | à écrire |
| INV-05-S2 | intégration | assertions présentes dans `chain/InventoryTest#inv05S1SbomNonConformeRefuseeEtMotifConsultable` (version 1.4) ; à extraire, INV-05-S1 gardant un document qui n'est pas du CycloneDX | à renommer et compléter |
| INV-06-S5, S6, S8 | intégration | méthodes à écrire dans `ConsultationInventaireTest` | à écrire |
| INV-06-S7 | intégration | assertion présente dans `chain/ConsultationInventaireTest#bornesDePagination` (taille 0 ramenée à 1) ; à extraire | à renommer |
| INV-12-S7 | intégration | assertion présente dans `api/inventaire/AdministrationProjetsTest#inv12S3DetachementDUnDepot` (second détachement : 404) ; à extraire et compléter par l'inventaire inchangé | à renommer et compléter |
| INV-13-S7 | intégration | assertion présente pour la relance dans `api/inventaire/ImportManuelTest#inv13S6Lecteur` ; à extraire et étendre à la SBOM, aux manifestes et au refus journalisé | à renommer et compléter |
| INV-13-S8 | intégration | assertion présente pour la relance dans la même méthode ; à extraire et étendre | à renommer et compléter |
| INV-13-S9, INV-13-S10 | intégration | méthodes à écrire dans `ImportManuelTest` ; `api/inventaire/ImportManuelTest#inv13S3DocumentTropVolumineux` reste la preuve d'INV-13-S3 | à écrire |
| INV-17-S6 | unitaire (lecteur) | méthode à écrire dans `PlafondsLectureTest`, appariée à `inventory/PlafondsLectureTest#inv17S3ImbricationExcessive` | à écrire |

## Documentation durable impactée

- [/docs/specifications/inventaire-sbom.md](/docs/specifications/inventaire-sbom.md) : en-tête (changement cité), qualités mesurables (seuil strict), interprétation d'INV-03 (SBOM sans date, Q-1), question Q-3 du changement d'origine, libellé de DF-INV-2, critères d'acceptation, traçabilité.
- [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de la capacité et inventaire OpenSpec.
- Aucune vue dessinée : rien à reporter vers une fiche ni vers arc42.

## Questions ouvertes

Aucune question propre à la conception ; Q-1 à Q-5 sont dans la proposition.
