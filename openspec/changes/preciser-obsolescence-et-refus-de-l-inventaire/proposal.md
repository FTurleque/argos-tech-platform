# Proposition : préciser l'obsolescence d'une SBOM et les refus de l'inventaire

Type de changement : **documentaire** (spécification), avec des tests à écrire ou à renommer, et **fonctionnel** pour un défaut : l'import manuel de manifestes sur un inventaire issu d'une SBOM (INV-13-S11), dont le correctif de code part dans une pull request à part, avec son test. Partie touchée (carte des parties) : **Inventaire et forges** (`inventory`), lue par les **Surfaces** (`api`).

## Why — Pourquoi

La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md), section « inventaire-sbom », relève que la spec de la capacité ne dit pas ce que le code applique : le seuil d'obsolescence d'une SBOM n'a pas de scénario à 30 jours exacts, les bornes de taille, d'imbrication et de pagination n'ont pas de scénario à leur valeur, et plusieurs refus (version de schéma, appelant d'un autre espace, dépôt inconnu) n'en ont aucun [EXISTANT]. Le porteur a décidé de traiter la revue par un changement par capacité, contradictions et écarts avec le code d'abord, et a tranché le seuil : strictement plus de 30 jours [DÉCISION — porteur du projet, 2026-12-24]. Ses réponses aux questions Q-1 à Q-5 de cette proposition s'y ajoutent [DÉCISION — porteur du projet, 2026-12-24] : une SBOM sans date de génération est obsolète ; l'import manuel de manifestes qui remplace un inventaire issu d'une SBOM est un défaut à corriger ; les bornes de pagination sont validées à leur valeur ; le refus 413 du serveur HTTP reçoit un scénario ; INV-17-S5, doublon d'INV-18-S5, est retiré.

## What Changes — Changements

- **INV-03 modifiée** : une SBOM est obsolète quand sa date de génération est absente ou remonte à strictement plus de 30 jours, dans les termes de COR-06 (changement `preciser-obsolescence-et-transitions-des-impacts`) ; scénarios à 30 jours exacts (non obsolète), à 30 jours et une seconde (obsolète) et sans date de génération (INV-03-S6 : obsolète, aucun âge affiché). INV-03-S3 (31 jours) est conservé.
- **INV-05 modifiée** (scénario seulement) : INV-05-S2, version de schéma CycloneDX non acceptée.
- **INV-06 modifiée** : l'énoncé porte les bornes de pagination (pages de 1 à 200, 50 par défaut, taille hors bornes ramenée à la borne la plus proche) à la place de « pages de taille bornée » ; INV-06-S5 à INV-06-S8, taille de page à 200, à 201, à 0 et non précisée.
- **INV-12 modifiée** (scénario seulement) : INV-12-S7, détachement d'un dépôt inconnu (404).
- **INV-13 modifiée** : l'énoncé cite INV-04 parmi les règles de l'import planifié ; INV-13-S7 (appelant d'un autre espace : 404 journalisé), INV-13-S8 (projet inconnu : 404), INV-13-S9 et INV-13-S10 (document de 20 971 520 octets, puis d'un octet de plus), INV-13-S11 [DÉCISION] (manifestes refusés, statut `REJECTED`, quand l'inventaire du dépôt provient d'une SBOM, qui reste en place) et INV-13-S12 (corps HTTP au-delà de la limite du serveur : 413). INV-13-S4 (projet sans SBOM) reste vrai.
- **INV-17 modifiée** (scénario seulement) : INV-17-S6, document imbriqué sur 64 niveaux exactement.
- **INV-17-S5 retiré** [DÉCISION — porteur du projet, 2026-12-24] : INV-18-S5 le contient et vérifie en plus le nombre de composants. OpenSpec 2.4.1 refuse un bloc MODIFIED qui omet un scénario de la spec de référence (`openspec validate --strict`) : le bloc d'INV-17 garde donc INV-17-S5 jusqu'à la tâche 3.6, qui le retire de la spec de référence et du delta dans le même commit. Les tests qui portent son nom, `chain/BornesImportsTest#inv17S5DocumentAuPlafond` et `inventory/PlafondsLectureTest#inv17S5DocumentAuPlafond`, sont renommés pour citer INV-18-S5 (tâche 2.12) ; l'identifiant INV-17-S5 n'est pas réutilisé.

Les énoncés d'INV-03, d'INV-06 et d'INV-13 changent, sur décision du porteur ; INV-05, INV-12 et INV-17 gardent leur texte et ne reçoivent que des scénarios. Tout décrit le code livré, sauf INV-13-S11, qui décrit le comportement décidé : le code remplace encore l'inventaire issu de la SBOM (« Écarts constatés »). Aucune rupture de contrat : le statut `REJECTED` et son motif sont déjà dans la réponse de l'import de manifestes (plafond de composants, INV-17-S2).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité nouvelle.

### Modified Capabilities — Capacités modifiées

- `inventaire-sbom` : INV-03, INV-05, INV-06, INV-12, INV-13 et INV-17 modifiées. Aucune exigence ajoutée : aucun identifiant d'exigence nouveau n'est pris ; les scénarios INV-03-S6, INV-13-S11 et INV-13-S12 prennent le premier numéro libre de leur exigence. Le dernier numéro employé reste INV-18 : ni la spec de référence, ni les changements actifs, ni les archives, ni le registre [/docs/specifications/README.md](/docs/specifications/README.md) ne citent de numéro supérieur (recherche du 2026-12-24).

## Périmètre

### Inclus

| Constat de la revue | Type | Traitement |
|---|---|---|
| INV-03 : 30 jours, pas de scénario à 30 jours exactement | b | INV-03 modifiée, INV-03-S4 et INV-03-S5 |
| INV-13 : pas de scénario pour l'appelant d'un autre espace | a | INV-13-S7, INV-13-S8 |
| INV-13-S3 : taille maximale sans scénario à la borne | b | INV-13-S9, INV-13-S10 |
| INV-17 : profondeur 64, pas de scénario à 64 | b | INV-17-S6 |
| INV-06 : « pages de taille bornée » sans valeur | c, b | énoncé d'INV-06 (bornes validées, Q-3) ; INV-06-S5 à INV-06-S8 |
| INV-04 / INV-13-S4 : l'import manuel de manifestes remplace un inventaire issu d'une SBOM | g | INV-13-S11 [DÉCISION] ; correctif de code dans une pull request à part (Q-2, tâches du groupe 5) |
| INV-18-S5 / INV-17-S5 : doublon de scénario | d | INV-17-S5 retiré (Q-5, tâches 2.12 et 3.6) |
| SBOM sans date de génération tenue pour obsolète, sans exigence | g | énoncé d'INV-03, INV-03-S6 (Q-1) |
| Corps HTTP au-delà de la limite du serveur : 413, sans scénario | a | INV-13-S12 (Q-4) |
| INV-01/INV-05 : version de schéma refusée sans scénario | a | INV-05-S2 |
| INV-12-S3 : détachement d'un dépôt inconnu sans scénario | a | INV-12-S7 |

### Exclu

- **Le correctif de code d'INV-13-S11** : il part dans une pull request à part, avec un test qui échoue avant (skill `corriger-bug`) ; ce changement porte le scénario et les tâches du groupe 5, pas le code.
- **Import planifié et repli sur les manifestes d'une forge** quand l'inventaire du dépôt provient d'une SBOM importée à la main : INV-04 et INV-07 le régissent, la décision du 2026-12-24 porte sur l'import manuel ; non traité ici.
- **L'énoncé d'INV-04** : non modifié ; INV-13 le cite.
- **INV-01 non atomique** (référence, formats acceptés, composant sans PURL) et **INV-14 non atomique** (document inchangé, écriture par lot, composant inchangé) : leurs scénarios s'appuient sur l'énoncé entier ; la scission déplacerait des scénarios sous d'autres identifiants. Elle n'est pas simple : hors périmètre.
- **La valeur de la limite du corps HTTP** (`quarkus.http.limits.max-body-size`, 24 Mio) : elle reste un réglage, hors de l'énoncé ; INV-13-S12 ne la fige pas et n'a pas de scénario à la borne exacte (Q-4).
- **INV-08-S1, INV-10-S4** (scénarios écrits comme le récit d'un changement ou d'une reprise passée) : les réécrire change leur sens sans décision ; hors périmètre.
- **INV-15, INV-16** (Source « sprints.md » sans chemin) : correction de forme d'une ligne Source, à faire directement dans la spec de référence (le fichier visé est `docs/project/audits/2026-11-28/sprints.md`) ; un delta imposerait de recopier deux exigences et onze scénarios pour un chemin.
- **INV-03 et l'appelant d'un autre espace** : déjà porté par INV-06-S3 pour toute consultation de l'inventaire ; non redit.
- **COR-06** (même règle d'obsolescence, dans les mêmes termes, effet sur le niveau d'un impact) : capacité `correlation-impact`, changement `preciser-obsolescence-et-transitions-des-impacts`.
- **Javadoc de `InventoryService#detacherDepot`** (« aucune API ne l'expose », faux) : défaut de commentaire dans le code, hors spec ; signalé dans « Écarts constatés ».

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Membre d'un espace | consulte l'inventaire, son âge et ses pages de composants (INV-03, INV-06) | [EXISTANT] |
| Membre `CONTRIBUTEUR` ou `ADMINISTRATEUR` d'un espace | importe une SBOM dont les refus sont précisés (INV-05, INV-13, INV-17) | [EXISTANT] |
| Membre `ADMINISTRATEUR` d'un espace | détache un dépôt (INV-12) | [EXISTANT] |
| Utilisateur d'un autre espace | reçoit 404, refus journalisé (INV-13-S7) | [EXISTANT] |
| Porteur du projet | a décidé le seuil strict, le découpage de la revue et les réponses à Q-1 à Q-5 | [DÉCISION] 2026-12-24 |

Surfaces : l'API REST porte tous les comportements décrits. L'IHM et le client desktop, qui l'embarque, affichent l'âge, l'obsolescence et les refus rendus par l'API ; ils n'ont pas de règle propre, et la vue d'inventaire demande des pages de 20 composants, à l'intérieur des bornes. Le serveur MCP est en lecture seule (ARCH-0059) : il n'importe rien et ne détache rien ; il lit la synthèse de l'inventaire par la même requête (fiche, « Écarts constatés »).

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| SBOM obsolète strictement au-delà de 30 jours, pas à 30 jours exacts | [DÉCISION] | porteur du projet, 2026-12-24, [/docs/specifications/revue-2026-12-24.md](/docs/specifications/revue-2026-12-24.md), « Décisions du porteur » |
| Une SBOM sans date de génération est obsolète ; le délai court depuis la date de génération | [DÉCISION] | décision du porteur du projet, 2026-12-24, même section (second tableau, « SBOM obsolète ») ; `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:457-459` (`sourceDate == null`) ; âge absent sans date, ligne 251 |
| L'import manuel de manifestes sur un inventaire issu d'une SBOM est un défaut à corriger, avec un test de non-régression | [DÉCISION] | décision du porteur du projet, 2026-12-24, même section (second tableau, « Défauts à corriger ») ; code actuel : `argos-server/src/main/java/io/argos/inventory/InventoryService.java:129-146` (`importManifests`, aucun contrôle d'origine) ; forme du refus : même méthode, lignes 135-139 (plafond de composants) |
| Bornes de pagination validées à leur valeur : 1 à 200, 50 par défaut | [DÉCISION] | décision du porteur du projet, 2026-12-24, même section (« pages de 200 éléments au plus » ; recommandation de Q-3 suivie) |
| Scénario du refus 413, la valeur restant un réglage ; retrait d'INV-17-S5 | [DÉCISION] | décision du porteur du projet, 2026-12-24, même section (« Autres questions des propositions » : recommandations de Q-4 et Q-5 suivies) |
| Corps HTTP limité à 24 Mio par le serveur HTTP, au-delà : 413 | [EXISTANT] | `argos-server/src/main/resources/application.properties:123-125` (commentaire et réglage) ; aucun test |
| Le code compare `date de génération + 30 jours` à l'instant courant par `isBefore` | [EXISTANT] | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:457-459` ; seuil `argos.inventory.sbom-max-age=P30D`, lignes 154-155 |
| L'âge affiché est le nombre de jours entiers écoulés | [EXISTANT] | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:252` |
| Versions de schéma acceptées : 1.5 et 1.6 ; une autre est refusée avec un motif qui la cite | [EXISTANT] | `argos-server/src/main/java/io/argos/inventory/CycloneDxParser.java:31` et `67-78` ; décision du 2026-11-16 (Q-7) |
| Taille de page de 1 à 200, 50 par défaut, valeur hors bornes ramenée à la borne | [EXISTANT] | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:121`, `124` et `472-474` ; `argos-server/src/main/java/io/argos/api/InventoryResource.java:151-161` ; fiche, « Règles métier » |
| Détachement d'un dépôt que le projet ne porte pas : 404, rien n'est modifié | [EXISTANT] | `argos-server/src/main/java/io/argos/api/ProjectResource.java:150-155` ; `argos-server/src/main/java/io/argos/inventory/InventoryStore.java:138-153` |
| Import par un non-membre : 404 et refus `NON_MEMBRE` avant toute lecture du document ; projet inconnu : 404 sans refus | [EXISTANT] | `argos-server/src/main/java/io/argos/api/InventoryResource.java:185-188` et `229-233` ; `argos-server/src/main/java/io/argos/api/security/Access.java:47-53`, `67-78` et `96-99` |
| Document refusé au-delà de 20 971 520 octets, admis à cette taille | [EXISTANT] | `argos-server/src/main/java/io/argos/inventory/CycloneDxParser.java:57-59` ; `argos-server/src/main/resources/application.properties:116` |
| Le refus d'une SBOM enregistre un échec d'import consultable | [EXISTANT] | `argos-server/src/main/java/io/argos/inventory/InventoryService.java:112-118` |
| Imbrication refusée au-delà de 64 conteneurs ouverts, racine comprise, admise à 64 | [EXISTANT] | `argos-server/src/main/java/io/argos/inventory/PlafondsLecture.java:70-75` ; `argos-server/src/main/java/io/argos/inventory/PreLectureComposants.java:71` ; `argos-server/src/main/resources/application.properties:122` |

## Écarts constatés

- **SBOM sans date de génération** : le code la tient pour obsolète (`argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:458`, `sourceDate == null`) ; l'import l'accepte, la date étant facultative (`argos-server/src/main/java/io/argos/inventory/CycloneDxParser.java:90-94`). INV-03 l'énonce (décision du porteur du projet, 2026-12-24, Q-1) ; la fiche le consigne encore comme interprétation non validée (tâche 3.1) et aucun test ne le prouve (INV-03-S6, tâche 1.5).
- **Âge affiché et obsolescence** : l'âge est compté en jours entiers, l'obsolescence à la seconde. Une SBOM de 30 jours et une seconde affiche « 30 jours » et est signalée obsolète (INV-03-S5) ; c'est le comportement du code, cohérent avec la décision.
- **Import manuel de manifestes sur un inventaire issu d'une SBOM** : il le remplace (`argos-server/src/main/java/io/argos/inventory/InventoryService.java:129-146`), alors qu'INV-04 réserve le repli à l'absence de SBOM. C'est un défaut à corriger (décision du porteur du projet, 2026-12-24, Q-2) : INV-13-S11 décrit le refus attendu, que le code n'applique pas tant que le correctif du groupe 5 n'est pas fusionné.
- **Corps HTTP au-delà de la limite** : le 413 est annoncé par un commentaire de `argos-server/src/main/resources/application.properties:123-125`, sans test ; INV-13-S12 le décrit, et l'absence d'échec d'import enregistré, déduite de ce que le refus précède la ressource, reste à prouver (tâche 2.11).
- **INV-17-S5** : le scénario figure encore dans la spec de référence et dans le bloc MODIFIED, OpenSpec refusant de l'omettre ; son retrait est la tâche 3.6.
- **Javadoc fausse** : `argos-server/src/main/java/io/argos/inventory/InventoryService.java:186-189` dit du détachement qu'« aucune API ne l'expose », alors que `DELETE /api/v1/projects/{projectId}/repositories/{repositoryId}` l'expose (INV-12). À corriger dans le code, hors de ce changement.
- **Preuves manquantes** : le seuil n'est testé qu'à 31 jours, sur l'horloge réelle (`argos-server/src/test/java/io/argos/chain/InventoryTest.java:188-195`) ; la taille n'est testée qu'à 21 000 000 caractères, sans contrôle du motif ni de l'échec enregistré (`argos-server/src/test/java/io/argos/api/inventaire/ImportManuelTest.java:87-93`) ; l'imbrication n'est testée qu'au-delà du plafond ; le refus d'un non-membre n'est testé que pour la relance, sans contrôle du refus journalisé (même fichier, ligne 132) ; les tailles de page 200, 201 et par défaut ne sont pas testées. Les tâches les ajoutent.

## Impact

- **Composants** (noms de arc42 §5) : `inventory` ; son code change par le seul correctif d'INV-13-S11 (`InventoryService`), dans une pull request à part ; tests de `argos-server`.
- **Contrats d'interface** (OpenAPI, MCP, webhooks, événements) : aucun champ ni code nouveau ; `argos-ui/src/api/openapi.json` décrit déjà les codes de réponse et les bornes, à l'exception du 413, rendu par le serveur HTTP et absent du contrat. Avec le correctif, `POST …/inventory/manifests` rend `REJECTED` au lieu d'`IMPORTED` sur un inventaire issu d'une SBOM : l'IHM, que le desktop embarque, a déjà un libellé pour ce statut (`argos-ui/src/contenu/alimentation.ts`).
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : aucun changement ; INV-13-S7 écrit l'ordre existant des contrôles (appartenance à l'espace avant toute lecture du document).
- **Exploitation et observabilité** : aucun changement.
- **Documentation durable à mettre à jour** : fiche [/docs/specifications/inventaire-sbom.md](/docs/specifications/inventaire-sbom.md) (en-tête, qualités mesurables, interprétations, question Q-3 du changement d'origine, critères d'acceptation, traçabilité, DF-INV-2) ; registre [/docs/specifications/README.md](/docs/specifications/README.md) (ligne de la capacité, inventaire OpenSpec).
- **ADR** : aucun ; BE-0058 (Accepté) et SEC-0055 (Accepté) sont appliqués tels quels. Aucun effet coûteux à inverser : ni migration, ni champ de contrat, ni dépendance.

## Conception requise

Allégée — le seul comportement exécutable qui change est le refus de l'import manuel de manifestes sur un inventaire issu d'une SBOM (INV-13-S11), local à la partie « Inventaire et forges » ; `design.md` en porte la séquence (DC-1). Le reste écrit dans la spec ce que le code fait déjà : les vues en vigueur (DF-INV-1, DF-INV-2, DF-INV-3 de la fiche) le décrivent, et `design.md` porte les preuves `chemin:ligne`.

## Questions ouvertes

| ID | Question | Recommandation | Bloquante ? | Destinataire |
|---|---|---|---|---|
| Q-1 | Une SBOM sans date de génération est tenue pour obsolète par le code. Faut-il l'inscrire dans INV-03 (et COR-06), ou est-ce un défaut ? Même question que Q-1 du changement `preciser-obsolescence-et-transitions-des-impacts`. | l'inscrire : sans date, la fraîcheur ne se prouve pas. Répondue le 2026-12-24 : une SBOM sans date de génération est obsolète ; énoncé d'INV-03 et INV-03-S6, dans les termes de COR-06. | non | porteur du projet |
| Q-2 | L'import manuel de manifestes doit-il être refusé quand l'inventaire du dépôt provient d'une SBOM (INV-04), ou INV-04 et INV-13-S4 doivent-ils admettre ce remplacement (code actuel) ? | le refuser, par un changement de code distinct : INV-04 fait du manifeste un repli. Répondue le 2026-12-24 : c'est un défaut à corriger ; INV-13-S11 décrit le refus (`REJECTED`, inventaire issu de la SBOM conservé), le correctif part dans une pull request à part avec son test. | non | porteur du projet |
| Q-3 | Les bornes de pagination (taille de 1 à 200, 50 par défaut, valeur hors bornes ramenée) sont dans le code et la fiche, pas dans l'énoncé d'INV-06. Les valider comme exigence et les écrire dans l'énoncé ? | oui, à leur valeur actuelle, comme les autres limites validées le 2026-12-24. Répondue le 2026-12-24 : bornes validées et écrites dans l'énoncé d'INV-06. | non | porteur du projet |
| Q-4 | Un corps HTTP au-delà de 24 Mio est refusé par le serveur HTTP (413) avant l'import. Faut-il un scénario et un test dans INV-13 ? | oui, un scénario et un test, la valeur restant un réglage. Répondue le 2026-12-24 : INV-13-S12 et sa tâche de test 2.11. | non | porteur du projet |
| Q-5 | INV-17-S5 et INV-18-S5 décrivent le même document au plafond de 10 000 composants. Lequel retirer ? | retirer INV-17-S5 : INV-18-S5 le contient et vérifie en plus le nombre de composants. Répondue le 2026-12-24 : INV-17-S5 est retiré (tâches 2.12 et 3.6). | non | porteur du projet |
