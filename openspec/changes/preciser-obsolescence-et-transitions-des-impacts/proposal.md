# Proposition : préciser l'obsolescence d'une SBOM et les refus des transitions d'un impact

Type de changement : **documentaire** (spécification), avec des tests à écrire ou à renommer. Aucun code de production n'est modifié. Partie touchée (carte des parties) : **Corrélation et impacts** (`impact`), lue par les **Surfaces** (`api`).

## Why — Pourquoi

La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md), section « correlation-impact », relève que la spec de la capacité ne dit pas ce que le code applique : le seuil d'obsolescence d'une SBOM est ambigu (« 30 jours après »), plusieurs refus n'ont ni code de réponse ni scénario, et trois règles des transitions d'état (longueur des textes, impact sans composant, demandes concurrentes) n'ont pas d'exigence [EXISTANT]. Le porteur a décidé de traiter la revue par un changement par capacité, contradictions et écarts avec le code d'abord, et a tranché le seuil : strictement plus de 30 jours [DÉCISION — porteur du projet, 2026-12-24]. Le délai court depuis la date de génération de la SBOM, et une SBOM sans date de génération est obsolète [DÉCISION — porteur du projet, 2026-12-24, réponses aux questions Q-1 et Q-2].

## What Changes — Changements

- **COR-06 modifiée** : une SBOM est obsolète quand sa date de génération est absente ou remonte à strictement plus de 30 jours ; scénarios à 30 jours exacts (`exact`), à 30 jours et une seconde (`probable`) et sans date de génération (`probable`). L'énoncé emploie les termes d'INV-03 (changement `preciser-obsolescence-et-refus-de-l-inventaire`).
- **COR-08 modifiée** : COR-08-S2 nomme la réponse 404 et le motif `NON_MEMBRE` ; COR-08-S3 ajouté (impact inexistant : 404 sans refus journalisé).
- **COR-11 modifiée** : COR-11-S1 renvoie à EXP-26 pour la durée de conservation au lieu de recopier « 365 jours ». Rien d'autre ne change dans COR-11.
- **COR-12 modifiée** : COR-12-S3 (filtre `etat` inconnu : 400) et COR-12-S4 (impacts du projet d'un autre espace : 404) ajoutés.
- **COR-17 ajoutée** : motif et commentaire d'une transition bornés à 1 000 caractères, refus 400 au-delà.
- **COR-18 ajoutée** : un impact dont le composant a quitté l'inventaire n'est ni rouvert ni confirmé par un utilisateur (409), et ces transitions ne sont pas proposées.
- **COR-19 ajoutée** : de deux demandes concurrentes depuis le même état, une seule est appliquée, l'autre reçoit 409 sans être historisée.

Aucune rupture de contrat : chaque comportement est celui du code livré.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité nouvelle.

### Modified Capabilities — Capacités modifiées

- `correlation-impact` : COR-06, COR-08, COR-11 et COR-12 modifiées ; COR-17, COR-18 et COR-19 ajoutées. COR-17 est le premier numéro libre : la spec de référence va jusqu'à COR-16, et ni les changements actifs, ni les archives, ni le registre [/docs/specifications/README.md](/docs/specifications/README.md) ne citent de numéro supérieur (recherche du 2026-12-24).

## Périmètre

### Inclus

| Constat de la revue | Type | Traitement |
|---|---|---|
| COR-02/COR-06 : seuil de 30 jours, code « strictement plus », test à 31 jours seulement | b | COR-06 modifiée, COR-06-S2 et COR-06-S3 |
| COR-06 redit COR-02 | d | COR-06 porte seule la définition de l'obsolescence et sa borne ; COR-02 emploie le terme sans le redéfinir |
| SBOM sans date de génération tenue pour obsolète par le code, sans exigence (Q-1) | g | COR-06 modifiée, COR-06-S4 — décision du porteur du projet, 2026-12-24 |
| COR-08-S2 : « refusée » sans code | c | COR-08-S2 réécrit (404, `NON_MEMBRE`), COR-08-S3 |
| COR-10 : motif borné à 1 000 caractères hors spec | b, g | COR-17 |
| COR-10 : un impact sans composant ne redevient pas ouvert | g | COR-18 |
| COR-10 : pas de scénario de concurrence (409) | a | COR-19 |
| COR-11 : « 365 jours » appartient à EXP-26 | d | COR-11-S1 renvoie à EXP-26 |
| COR-12 : filtre `etat` inconnu (400) sans scénario | a | COR-12-S3, COR-12-S4 |

### Exclu

- **Écart P-6 de COR-11** (un impact `résolu` par un utilisateur reste résolu quand il est de nouveau vérifié, alors que COR-11 exige la réouverture sans distinguer l'auteur) : il attend un arbitrage du porteur, consigné dans « Écarts constatés » de la [fiche](/docs/specifications/correlation-impact.md). Ce changement ne le tranche pas : la phrase de COR-11 et COR-11-S5 sont recopiés sans modification.
- **COR-10 non atomique** (transitions, rôles, motif obligatoire) : la scission déplacerait les scénarios COR-10-S2, S4 et S5 vers d'autres exigences, donc des retraits et des ajouts sous d'autres noms. Elle n'est pas simple : hors périmètre. Les trois règles absentes sont ajoutées comme exigences distinctes (COR-17 à COR-19) parce que COR-10 atteint déjà la limite de 500 caractères.
- **COR-11 non atomique** (résolution, conservation, réouverture) : sa scission dépend de l'arbitrage de P-6 ; hors périmètre.
- **COR-14 non atomique** (non-attente, file persistante, cadence, lots, reprise) : ses quatre scénarios s'appuient sur l'énoncé entier ; hors périmètre.
- **COR-15 placée avant COR-14** dans la spec de référence : défaut d'ordre qu'un delta ne corrige pas (l'archivage ne réordonne pas) ; correction de forme à faire directement dans la spec de référence, hors de ce changement.
- **COR-02 non modifiée** : COR-02-S2 dit déjà « il y a plus de 30 jours », ce qui est conforme à la décision ; la borne exacte est portée par COR-06.
- **INV-03** (même règle d'obsolescence, dans les mêmes termes, appliquée à l'affichage de l'âge de la SBOM) : capacité `inventaire-sbom`, changement `preciser-obsolescence-et-refus-de-l-inventaire`.
- **Délai compté depuis l'import** : écarté, le délai court depuis la date de génération (Q-2, décision du porteur du projet, 2026-12-24).
- Recalcul du niveau quand une SBOM vieillit sans nouvelle corrélation : écart déjà consigné dans la fiche, non traité ici.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Membre `CONTRIBUTEUR` ou `ADMINISTRATEUR` d'un espace | demande les transitions dont les refus sont précisés (COR-17 à COR-19) | [EXISTANT] |
| Membre d'un espace | consulte et filtre les impacts (COR-08, COR-12) | [EXISTANT] |
| Porteur du projet | a décidé le seuil strict, la référence du délai, le sort d'une SBOM sans date et le découpage de la revue | [DÉCISION] 2026-12-24 |

Surfaces : l'API REST porte tous les refus décrits. L'IHM et le client desktop, qui l'embarque, affichent les transitions proposées par l'API (COR-18-S2) et ses refus ; ils n'ont pas de règle propre. Le serveur MCP est en lecture seule (ARCH-0059) : il n'expose aucune transition ; ses listes d'impacts n'acceptent pas le filtre `etat` (défaut `ouvert` et `confirmé`, fiche, « Écarts constatés »), COR-12-S3 ne le concerne donc pas.

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| SBOM obsolète strictement au-delà de 30 jours, pas à 30 jours exacts | [DÉCISION] | porteur du projet, 2026-12-24, [/docs/specifications/revue-2026-12-24.md](/docs/specifications/revue-2026-12-24.md), « Décisions du porteur » |
| Le délai de 30 jours court depuis la date de génération de la SBOM, non depuis son import | [DÉCISION] | décision du porteur du projet, 2026-12-24, même section (second tableau, « SBOM obsolète ») |
| Une SBOM sans date de génération est obsolète | [DÉCISION] | décision du porteur du projet, 2026-12-24, même section ; `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:457-459` (`sourceDate == null`) ; date facultative à l'import, `argos-server/src/main/java/io/argos/inventory/CycloneDxParser.java:88-94` |
| Le code compare `date de génération + 30 jours` à l'instant courant par `isBefore` | [EXISTANT] | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:457-459` ; seuil `argos.inventory.sbom-max-age=P30D`, lignes 154-155 |
| Un candidat issu d'un repli ou d'une SBOM obsolète n'obtient pas `exact` | [EXISTANT] | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:369` ; `argos-server/src/main/java/io/argos/impact/MatchRules.java:57-65` |
| Impact d'un autre espace : 404 et refus `NON_MEMBRE` ; identifiant inconnu : 404 sans refus | [EXISTANT] | `argos-server/src/main/java/io/argos/api/ImpactResource.java:124-133` ; `argos-server/src/test/java/io/argos/chain/CorrelationTest.java:399-422` |
| Motif et commentaire bornés à 1 000 caractères | [EXISTANT] | conception archivée [/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/design.md](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/design.md), « Contrats d'interface » et « Sécurité et isolation » ; `argos-server/src/main/java/io/argos/impact/TraitementImpacts.java:44` et `150-161` ; `argos-server/src/main/java/io/argos/api/ImpactResource.java:152-157` |
| Impact sans composant : `ouvert` et `confirmé` refusés (409) et non proposés | [DÉCISION] | décision K1 du porteur du projet, 2026-11-19 (P-13, PI-3), [/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/proposal.md](/openspec/changes/archive/2026-11-20-automatiser-chaine-veille/proposal.md) ; `argos-server/src/main/java/io/argos/impact/EtatImpact.java:39-46` |
| Mise à jour conditionnée par l'état lu, 409 pour la seconde demande | [EXISTANT] | même conception, « Transactions, concurrence et idempotence » ; `argos-server/src/main/java/io/argos/impact/TraitementImpacts.java:139-141`, `167-170` et `243-246` |
| Filtre `etat` inconnu : 400 `DONNEE_INVALIDE` | [EXISTANT] | `argos-server/src/main/java/io/argos/api/SignalResource.java:99-110` |
| Impacts du projet d'un autre espace : 404, refus `NON_MEMBRE` | [EXISTANT] | `argos-server/src/main/java/io/argos/api/ProjectResource.java:101` ; `argos-server/src/main/java/io/argos/api/security/Access.java:87-99` |
| Durée de conservation des impacts résolus | [EXIGENCE] | EXP-26, scénario EXP-26-S5 |

## Écarts constatés

- **SBOM sans date de génération** : le code la tient pour obsolète (`argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:458`, `sourceDate == null`). COR-06 l'énonce (décision du porteur du projet, 2026-12-24, Q-1) ; aucun test de corrélation ne le prouve (COR-06-S4, tâche 1.5).
- **Référence du délai** : la spec et le code comptent depuis la date de génération de la SBOM (`metadata.timestamp`), non depuis la date d'import : confirmé (décision du porteur du projet, 2026-12-24, Q-2) ; aucun écart.
- **Preuves manquantes** : le seuil n'est testé qu'à 31 jours (`argos-server/src/test/java/io/argos/chain/InventoryTest.java:189-195`, sur l'affichage, pas sur le niveau) ; la borne de 1 000 caractères n'est testée par l'API que pour un commentaire de 1 001 caractères (`argos-server/src/test/java/io/argos/chain/EtatTraitementImpactTest.java:243-244`) ; aucun test ne joue deux demandes concurrentes. Les tâches les ajoutent.
- **P-6** : inchangé, voir « Exclu ».

## Impact

- **Composants** (noms de arc42 §5) : `impact-engine` et `inventory`, sans modification de code ; tests de `argos-server`.
- **Contrats d'interface** (OpenAPI, MCP, webhooks, événements) : aucun changement ; `argos-ui/src/api/openapi.json` décrit déjà ces codes de réponse.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : aucun changement ; les scénarios écrivent l'ordre existant des contrôles (visibilité avant saisie : 404 avant 400 ou 409).
- **Exploitation et observabilité** : aucun changement.
- **Documentation durable à mettre à jour** : fiche [/docs/specifications/correlation-impact.md](/docs/specifications/correlation-impact.md) (en-tête, règles métier, explication de DF-COR-3, traçabilité) ; registre [/docs/specifications/README.md](/docs/specifications/README.md) (ligne de la capacité, inventaire OpenSpec).
- **ADR** : aucun ; BE-0058 (Accepté) et SEC-0055 (Accepté) sont appliqués tels quels. Aucun effet coûteux à inverser.

## Conception requise

Non applicable — le changement ne modifie aucun comportement exécutable : il écrit dans la spec ce que le code fait déjà, et ajoute des tests. Les vues en vigueur (DF-COR-3, DF-COR-4, DF-COR-5 de la fiche) décrivent déjà ces comportements ; `design.md` porte les preuves `chemin:ligne`.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Une SBOM sans date de génération est tenue pour obsolète par le code. Faut-il l'inscrire dans COR-06 (et INV-03), ou est-ce un défaut ? Répondue le 2026-12-24 : une SBOM sans date de génération est obsolète ; la règle est inscrite dans COR-06 (énoncé et COR-06-S4) et, dans les mêmes termes, dans INV-03. | non | porteur du projet |
| Q-2 | Le délai de 30 jours court-il bien depuis la date de génération de la SBOM (spec et code actuels), et non depuis son import ? Répondue le 2026-12-24 : oui, le délai court depuis la date de génération. | non | porteur du projet |
| P-6 (rappel) | Un impact `résolu` par un utilisateur et de nouveau vérifié doit-il rester résolu (code) ou repasser `ouvert` (COR-11) ? Déjà posée dans la fiche. | non : hors périmètre | porteur du projet |
