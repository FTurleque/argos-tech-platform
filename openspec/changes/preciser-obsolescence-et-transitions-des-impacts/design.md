# Conception : préciser l'obsolescence d'une SBOM et les refus des transitions d'un impact

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il inscrit dans la spec `correlation-impact` des comportements que le code applique déjà, et prévoit des tests. Ce document porte les preuves `chemin:ligne` de chaque exigence et la stratégie de vérification ; les autres sections du gabarit sont sans objet.

## Contexte technique

Tous les faits ci-dessous sont [EXISTANT], lus dans le worktree le 2026-12-24. Aucun test n'a été exécuté pour ce changement. La motivation est dans `proposal.md`.

| Sujet | Comportement du code | Preuve |
|---|---|---|
| Seuil d'obsolescence | une SBOM est obsolète si `date de génération + seuil` est strictement antérieure à l'instant de l'horloge ; à l'égalité, elle ne l'est pas | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:457-459` |
| SBOM sans date de génération | importée (`metadata.timestamp` facultatif), puis tenue pour obsolète : le candidat de la corrélation est dégradé | `argos-server/src/main/java/io/argos/inventory/CycloneDxParser.java:88-94` ; `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:369` et `457-459` |
| Valeur du seuil | `argos.inventory.sbom-max-age`, 30 jours par défaut | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:154-155` ; `argos-server/src/main/resources/application.properties:114` |
| Effet sur le niveau | un candidat de la corrélation est « dégradé » si son inventaire n'est pas une SBOM ou si la SBOM est obsolète ; le niveau est alors `PROBABLE` au lieu de `EXACT` | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:369` ; `argos-server/src/main/java/io/argos/impact/MatchRules.java:57-65` |
| Consultation d'un impact | impact invisible de l'appelant : refus journalisé `NON_MEMBRE` s'il existe dans un autre espace, simple 404 sinon | `argos-server/src/main/java/io/argos/api/ImpactResource.java:124-133` ; `argos-server/src/main/java/io/argos/api/security/Access.java:96-99` |
| Ordre des contrôles d'une transition | visibilité (404), rôle (403), état visé et motif (400), longueur (400), puis transition (409) | `argos-server/src/main/java/io/argos/api/ImpactResource.java:85-112` |
| Longueur des textes | 1 000 caractères au plus pour le motif et pour le commentaire, comptés sans les espaces de bord ; un texte vide est absent | `argos-server/src/main/java/io/argos/api/ImpactResource.java:152-157` ; `argos-server/src/main/java/io/argos/impact/TraitementImpacts.java:44`, `150-161` et `263-265` |
| Impact sans composant | les états `OUVERT` et `CONFIRME` sortent des transitions possibles ; la demande reçoit 409 avec les transitions restantes, et la consultation ne les propose pas | `argos-server/src/main/java/io/argos/impact/EtatImpact.java:39-46` ; `argos-server/src/main/java/io/argos/impact/TraitementImpacts.java:134-138` ; `argos-server/src/main/java/io/argos/api/ImpactResource.java:136-142` |
| Demandes concurrentes | la mise à jour porte `WHERE state = :de` ; si aucune ligne n'est modifiée et que l'état a changé, la demande reçoit 409 avec les transitions possibles depuis l'état relu ; l'historique n'est écrit qu'après une mise à jour réussie | `argos-server/src/main/java/io/argos/impact/TraitementImpacts.java:139-142`, `167-170` et `243-246` |
| Transition vers l'état courant | aucun état ne figure dans ses propres suivants : 409 | `argos-server/src/main/java/io/argos/impact/EtatImpact.java:24-28` |
| Filtre `etat` | une valeur inconnue donne 400 `DONNEE_INVALIDE`, attribut `etat`, pour la liste d'un signal comme pour celle d'un projet | `argos-server/src/main/java/io/argos/api/SignalResource.java:99-110` ; `argos-server/src/main/java/io/argos/api/ProjectResource.java:102` |
| Impacts d'un projet d'un autre espace | l'appartenance à l'espace du projet est contrôlée avant la lecture du filtre : 404 et refus `NON_MEMBRE` | `argos-server/src/main/java/io/argos/api/ProjectResource.java:101` ; `argos-server/src/main/java/io/argos/api/security/Access.java:87-94` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| COR-06 | Contexte technique (seuil, valeur, effet) ; D1 | DF-COR-3 de la fiche (existant) |
| COR-08 | Contexte technique (consultation) | DF-COR-5 de la fiche (existant) |
| COR-11 | D3 | DF-COR-4 de la fiche (existant) |
| COR-12 | Contexte technique (filtre, autre espace) | aucun |
| COR-17 | Contexte technique (ordre des contrôles, longueur) ; D2 | DF-COR-5 de la fiche (existant) |
| COR-18 | Contexte technique (impact sans composant) | DF-COR-4 et DF-COR-5 de la fiche (existant) |
| COR-19 | Contexte technique (demandes concurrentes, état courant) | DF-COR-5 de la fiche (existant) |

## Vues du changement

Non applicable — aucun comportement exécutable ne change, donc aucune vue nouvelle n'est à dessiner. Les vues en vigueur de la [fiche](/docs/specifications/correlation-impact.md) couvrent déjà chaque exigence du delta, et en dessiner une seconde version serait une copie concurrente :

| Vue exigée par les règles | Fait qui la rend sans objet |
|---|---|
| Composants | aucune partie ni dépendance ne change |
| Séquence nominale et refus | DF-COR-5 montre déjà la transition demandée et ses refus 404, 403, 400 et 409, texte trop long, impact sans composant et concurrence compris |
| Activité ou décision | DF-COR-3 montre déjà la détermination du niveau ; seule sa phrase d'explication sur le seuil est à préciser (tâche 3.2) |
| Domaine | aucun type, port ni record public ne change |
| États | DF-COR-4 montre déjà les états et les transitions ; la règle de l'impact sans composant figure dans le tableau de DF-COR-5 |
| Persistance, paquets, cas d'utilisation, déploiement, contexte externe | ni table, ni dépendance entre modules, ni acteur, route ou outil, ni conteneur, ni système externe ne change |

## Objectifs et non-objectifs

**Objectifs :**
- écrire les bornes et les refus tels que le code les applique, avec leur preuve ;
- donner à chaque scénario nouveau un test qui le nomme.

**Non-objectifs :**
- modifier le code de production ;
- trancher l'écart P-6 de COR-11 ;
- scinder COR-10, COR-11 ou COR-14.

## Composants impactés, responsabilités et frontières

Non applicable — aucun composant n'est modifié ; `impact-engine`, `inventory` et la couche `api` sont seulement décrits.

## Modèle de domaine et invariants

Non applicable — le modèle ne change pas. L'invariant INV-C3 (un impact sans composant est `résolu` ou `écarté` au repos), défini par la conception archivée de `2026-11-20-automatiser-chaine-veille`, devient observable par COR-18.

## Traitements et interactions

Non applicable — voir DF-COR-5 de la fiche.

## Règles de décision

Non applicable — voir DF-COR-3 de la fiche.

## Acteurs et cas d'utilisation

Non applicable — aucun acteur, écran, route ni outil nouveau.

## États et transitions

Non applicable — voir DF-COR-4 de la fiche ; aucun état ni transition n'est ajouté ou retiré.

## Contrats d'interface

Aucun changement. Les réponses décrites sont déjà dans le contrat (`argos-ui/src/api/openapi.json`) : 400, 403, 404 et 409 de `POST /api/v1/impacts/{id}/transitions`, 400 et 404 de `GET /api/v1/projects/{projectId}/impacts`, 400 de `GET /api/v1/signals/{id}/impacts`.

## Persistance et intégrité

Non applicable — aucune table, colonne ni contrainte ne change.

## Transactions, concurrence et idempotence

Aucun changement. COR-19 décrit la concurrence optimiste existante : lecture de l'état, `UPDATE … WHERE state = :de`, puis insertion de l'historique dans la même transaction. Sous le niveau d'isolation par défaut de PostgreSQL, la seconde mise à jour attend la validation de la première, réévalue sa condition et ne modifie aucune ligne.

## Sécurité et isolation

Aucun changement. Les scénarios COR-17-S5, COR-18-S6 et COR-12-S4 fixent l'ordre existant : l'appelant d'un autre espace reçoit 404 avant tout contrôle de saisie ou d'état, de sorte qu'un refus 400 ou 409 ne révèle pas l'existence d'un impact.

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

Non applicable — le changement n'écrit aucun mécanisme. Pour les tests, le socle fournit déjà ce qu'il faut : `argos-server/src/test/java/io/argos/testsupport/HorlogeReglable.java` (instant fixé, employé par `argos-server/src/test/java/io/argos/chain/CorrelationDiffereeTest.java`) pour les bornes de COR-06, et `argos-server/src/test/java/io/argos/testsupport/EnParallele.java` pour les demandes concurrentes de COR-19.

## Décisions, alternatives et compromis

### D1 — COR-06 porte seule la borne d'obsolescence

- **Statut** : [DÉCISION] pour le seuil, la référence du délai (date de génération) et la SBOM sans date de génération (décision du porteur du projet, 2026-12-24) ; [PROPOSITION] pour le choix de l'exigence porteuse.
- **Choix** : la définition « strictement plus de 30 jours depuis la date de génération, ou sans date de génération », ses deux scénarios de borne et le scénario sans date (COR-06-S4) vont dans COR-06, dans les termes d'INV-03 (changement `preciser-obsolescence-et-refus-de-l-inventaire`) ; COR-02 n'est pas modifiée.
- **Justification** : COR-06 énonce déjà la définition ; COR-02-S2 dit déjà « plus de 30 jours ». Écrire la borne deux fois recréerait la redite que la revue relève (constat de type d).
- **Alternatives écartées** : ajouter les scénarios de borne à COR-02 — deux exigences porteraient le même seuil ; retirer COR-06 — son scénario COR-06-S1 (repli sur les manifestes) perdrait son exigence, et un identifiant retiré ne se réutilise pas.
- **Compromis** : la première phrase de COR-06 recoupe encore la définition du niveau `probable` de COR-02 ; la définition de l'obsolescence est écrite dans deux capacités (COR-06, INV-03), qui se citent.
- **ADR** : non : décision locale ; BE-0058 (Accepté) est appliqué.

### D2 — Trois exigences ajoutées plutôt que COR-10 modifiée

- **Statut** : [PROPOSITION].
- **Choix** : COR-17 (longueur), COR-18 (impact sans composant) et COR-19 (concurrence) sont des exigences distinctes.
- **Justification** : COR-10 compte déjà près de 500 caractères, la limite d'une exigence ; chacune des trois règles a son propre refus observable. Aucune ne contredit COR-10 : « n'accepter que » ces transitions fixe un maximum, que COR-18 restreint pour un cas et que COR-19 précise sous concurrence.
- **Alternatives écartées** : compléter COR-10 — dépasse 500 caractères ; scinder COR-10 en même temps — déplace COR-10-S2, S4 et S5, scission non simple (hors périmètre).
- **Compromis** : la règle des transitions se lit dans quatre exigences ; DF-COR-5 les réunit.
- **ADR** : non : décision locale.

### D3 — COR-11-S1 renvoie à EXP-26

- **Statut** : [PROPOSITION].
- **Choix** : le scénario ne recopie plus « 365 jours » ni la propriété ; il renvoie à EXP-26, qui porte la durée (scénario EXP-26-S5).
- **Justification** : une valeur écrite dans deux capacités diverge au premier réglage.
- **Alternatives écartées** : laisser la valeur — constat d de la revue non traité.
- **Compromis** : COR-11 est recopiée entière dans le delta alors que P-6 attend un arbitrage ; rien d'autre n'y est modifié.
- **ADR** : non.

## Risques

- Un test de concurrence instable (COR-19-S1, S2) → faire partir les deux demandes ensemble avec `EnParallele` et n'affirmer que l'invariant (une acceptée, une refusée, une transition historisée), jamais l'ordre.
- Un test de borne qui dépend de l'heure réelle (COR-06-S2, S3) → horloge fixée par `HorlogeReglable` ; `Instant.now()` rendrait le cas « 30 jours exacts » faux d'une fraction de seconde.
- Archivage avant l'arbitrage de P-6 → sans effet : le bloc COR-11 du delta garde le texte en vigueur.

## Écarts code / tests / specs / documentation

| Écart | Sources comparées | Traitement |
|---|---|---|
| SBOM sans date de génération tenue pour obsolète, sans test de corrélation | `argos-server/src/main/java/io/argos/inventory/InventoryQueries.java:458` ; COR-06, INV-03 | inscrit dans COR-06 (décision du porteur du projet, 2026-12-24, Q-1) ; COR-06-S4, tâche 1.5 |
| Explication de DF-COR-3 : « obsolète 30 jours après sa date de génération » | fiche ; décision du 2026-12-24 | tâche 3.2 |
| P-6 (réouverture d'un impact résolu par un utilisateur) | COR-11 ; `argos-server/src/main/java/io/argos/impact/TraitementImpacts.java:177-187` | hors périmètre, arbitrage du porteur attendu |

## Stratégie de vérification

Niveau « intégration » : application démarrée et base réelle, comme `argos-server/src/test/java/io/argos/chain/EtatTraitementImpactTest.java` et `argos-server/src/test/java/io/argos/chain/CorrelationTest.java`, qui portent déjà des preuves de même nature (jetons réels, RLS sous `argos_app`).

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| COR-06-S2, COR-06-S3 | intégration | deux méthodes à écrire dans `CorrelationTest`, horloge fixée | à écrire |
| COR-06-S4 | intégration | méthode à écrire dans `CorrelationTest` : SBOM sans `metadata.timestamp` | à écrire |
| COR-08-S2 | intégration | `chain/CorrelationTest#cor08S1EtS2ConsultationFiltreeEtRefusJournalise` (404, `NON_MEMBRE`) | écrit, non exécuté pour ce changement |
| COR-08-S3 | intégration | assertions présentes dans la même méthode ; à extraire dans une méthode qui nomme le scénario | à renommer |
| COR-11-S1 | intégration | preuve inchangée (`CorrelationTest`), durée prouvée par EXP-26-S5 | écrit, non exécuté pour ce changement |
| COR-12-S3, COR-12-S4 | intégration | assertions présentes dans `EtatTraitementImpactTest#cor12S2ListeFiltreeParEtat` ; à extraire, avec l'attribut `etat` sur la liste du projet et le refus journalisé | à renommer et compléter |
| COR-17-S1, S2, S4, S5 | intégration | méthodes à écrire dans `EtatTraitementImpactTest` ; la règle du module est prouvée par `argos-server/src/test/java/io/argos/impact/ValidationTextesImpactTest.java` | à écrire |
| COR-17-S3 | intégration | assertion présente dans `EtatTraitementImpactTest#cor10S4EcarterSansMotifEtDonneesInvalides` ; à extraire | à renommer |
| COR-18-S1, COR-18-S2 | intégration | `EtatTraitementImpactTest#invC3ImpactSansComposantNeRedevientPasActif` ; à renommer | à renommer |
| COR-18-S3 à COR-18-S6 | intégration | méthodes à écrire dans `EtatTraitementImpactTest` | à écrire |
| COR-19-S1, COR-19-S2 | intégration | méthodes à écrire dans `EtatTraitementImpactTest`, demandes lancées ensemble | à écrire |
| COR-19-S3 | intégration | assertion présente dans `EtatTraitementImpactTest#cor10S3TransitionNonPrevueEt409Idempotent` ; à extraire | à renommer |

## Documentation durable impactée

- [/docs/specifications/correlation-impact.md](/docs/specifications/correlation-impact.md) : en-tête (changement cité), règles métier (COR-06, COR-17 à COR-19), explication de DF-COR-3, critères d'acceptation, traçabilité.
- [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de la capacité et inventaire OpenSpec.
- Aucune vue dessinée : rien à reporter vers une fiche ni vers arc42.

## Questions ouvertes

Aucune : Q-1 et Q-2 de la proposition sont répondues le 2026-12-24.
