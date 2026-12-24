# Proposition : borner les listes et écrire les refus de la veille réglementaire

Type de changement : **documentaire** (spécification), avec des tests à écrire ou à renommer. Aucun code de production n'est modifié. Parties touchées (carte des parties) : **Veilles spécialisées** (`regintel`), **Catalogue et profils** (`catalog`, dictionnaire métier), lues par les **Surfaces** (`api`).

## Why — Pourquoi

La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md), section « veille-reglementaire », relève que la spec ne dit pas ce que le code applique : des bornes (domaines, règles, experts, jours de rappel, abandon d'un jour de collecte) n'ont ni exigence ni scénario à la borne, plusieurs refus n'ont pas de scénario, et la liste des fiches (`GET /api/v1/reglementaire/fiches`) est coupée sans le dire [EXISTANT]. Le porteur a décidé de traiter la revue par un changement par capacité, contradictions et écarts avec le code d'abord [DÉCISION — porteur du projet, 2026-12-24].

## What Changes — Changements

- **REG-01 modifiée** : REG-01-S2 nomme la source réelle, les archives du Journal officiel de la DILA, au lieu de « l'API Légifrance » (Q-1 de la fiche, répondue le 2026-11-17). L'énoncé ne change pas.
- **REG-05 modifiée** : REG-05-S3 (membre d'un autre espace : 404), REG-05-S4 (fiche déjà décidée : 409 `FICHE_DECIDEE`) et REG-05-S5 (membre non expert, fiche en attente : 404) ajoutés.
- **REG-06 modifiée** : REG-06-S3 (fiche non validée : 409 `TRANSITION_REFUSEE`), REG-06-S4 (état inconnu : 400 `ETAT_INCONNU`), REG-06-S5 (non-expert : 403) et REG-06-S6 (autre espace : 404) ajoutés.
- **REG-07 modifiée** : REG-07-S2 ajouté (jours de rappel par défaut : 90, 30 et 7).
- **REG-11 modifiée** : REG-11-S5 et REG-11-S6 (taille de page à 200 et à 201) et REG-11-S7 (espace d'un autre utilisateur : 404) ajoutés.
- **REG-15 ajoutée** : le passage à « spécifié » exige une demande d'évolution associée (409 `DEMANDE_EVOLUTION_REQUISE`).
- **REG-16, REG-17, REG-18 ajoutées** : 100 domaines au plus par espace, 200 règles et 50 experts au plus par domaine, refus 400 au-delà.
- **REG-19 ajoutée** : de 1 à 10 jours de rappel, chacun entre 0 et 365, refus 400 sinon.
- **REG-20 ajoutée** : un jour de collecte en échec est abandonné au cinquième échec consécutif ou hors de la fenêtre de reprise de 31 jours ; l'administrateur plateforme peut le rejouer.

Aucune rupture de contrat : chaque comportement est celui du code livré. La liste des fiches coupée à 200 n'est pas écrite comme exigence : elle fait l'objet de Q-1.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité nouvelle.

### Modified Capabilities — Capacités modifiées

- `veille-reglementaire` : REG-01, REG-05, REG-06, REG-07 et REG-11 modifiées ; REG-15 à REG-20 ajoutées. REG-15 est le premier numéro libre : la spec de référence va jusqu'à REG-14, et ni les changements actifs, ni les archives, ni le registre [/docs/specifications/README.md](/docs/specifications/README.md) ne citent de numéro supérieur (recherche du 2026-12-24).

## Périmètre

### Inclus

| Constat de la revue | Type | Traitement |
|---|---|---|
| REG-13 / REG-11 : liste des fiches bornée à 200, sans format paginé ni total | d, g | écart décrit ci-dessous, **Q-1** ; aucune exigence écrite |
| REG-06 : « spécifié » exige une demande d'évolution, hors exigence | g, a | REG-15 |
| REG-01 : cinquième échec et fenêtre de 31 jours hors spec | b, g | REG-20 |
| REG-01-S2 nomme « l'API Légifrance » | g | REG-01-S2 réécrit, titre conservé |
| REG-07 : J-90, J-30, J-7 hors spec | b | REG-07-S2 ; bornes de saisie : REG-19 |
| REG-11 : taille de page de 200 sans scénario à la borne | b | REG-11-S5, REG-11-S6 ; REG-11-S7 pour l'autre espace |
| REG-05 : autre espace (404) et `FICHE_DECIDEE` (409) sans scénario | a | REG-05-S3, REG-05-S4, REG-05-S5 |
| REG-12 : bornes 200, 50 et 100 hors spec, pas de scénario de refus | b, a | REG-16, REG-17, REG-18 |

### Exclu

- **REG-14** (lien d'un rappel vers la fiche) : traité par le changement `borner-envoi-et-liens-des-alertes`.
- **REG-09-S3** (le code admet aussi « spécifié » et « livré ») : l'énoncé de REG-09 dit « à l'état impact produit » ; le changer demande une décision : **Q-2**. REG-09 n'est pas recopiée dans le delta.
- **REG-04-S1** (« produite par l'IA » contre la mention `produit par l'IA`) : libellé à trancher : **Q-3**.
- **REG-05, refus `DOMAINE_REQUIS`** : aucun scénario écrit, le refus n'étant pas atteignable par l'API (voir « Écarts constatés », **Q-4**).
- **REG-01, relecture des trois derniers jours** et **REG-07, rattrapage d'un rappel dans les trois jours** : valeurs de configuration décrites par la fiche, sans constat de refus ; non inscrites ici (**Q-5**).
- **REG-07 non atomique** (calendrier et rappels) : REG-11 porte déjà le calendrier ; retirer le calendrier de REG-07 déplacerait REG-07-S1 et la Source de REG-11 et REG-14 : scission non simple, hors périmètre.
- **REG-13 non atomique** (sept comportements ; REG-13-S2 et REG-13-S4 sans `WHEN`) : la scission déplace cinq scénarios, et l'exigence porte la liste des fiches, qui attend Q-1 : hors périmètre.
- **REG-02 et REG-12 non atomiques** : leurs scénarios s'appuient sur l'énoncé entier ; hors périmètre. Les refus du dictionnaire sont portés par REG-16 à REG-18.
- **REG-11, Source « AUD-PER-37 » sans chemin** : ajouter le chemin de l'audit porte le bloc au-delà de 500 caractères ; correction de forme à faire avec une scission ultérieure.
- **REG-11 placée avant REG-10** dans la spec de référence : défaut d'ordre qu'un delta ne corrige pas.
- Longueurs des saisies de l'expert (résumé de 2 000 caractères, motif de rejet de 500, 20 domaines par correction) : présentes dans le code et, pour le motif, dans la fiche ; la revue ne les relève pas, non inscrites ici.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Administrateur de l'espace | règle domaines, règles, experts et jours de rappel, dont les bornes sont écrites (REG-16 à REG-19) | [EXISTANT] |
| Expert métier | décide et fait avancer une fiche, dont les refus sont écrits (REG-05, REG-06, REG-15) | [EXISTANT] |
| Membre de l'espace, membre d'un autre espace | reçoit les refus 403 et 404 décrits | [EXISTANT] |
| Administrateur plateforme | rejoue un jour de collecte abandonné (REG-20) | [EXISTANT] |
| Porteur du projet | a décidé le découpage de la revue ; arbitre Q-1 à Q-5 | [DÉCISION] 2026-12-24 |

Surfaces : l'API REST porte tous les refus décrits. L'IHM et le client desktop, qui l'embarque, affichent ces refus sans règle propre ; l'IHM demande la liste des fiches avec `limite=200` (`argos-ui/src/api/reglementaire.ts:11` et `235`), elle est donc concernée par Q-1. Le serveur MCP est en lecture seule (ARCH-0059) : `get_regulatory_changes` rend au plus 100 fiches validées, choisies par la base parmi les plus récentes (`argos-server/src/main/java/io/argos/mcp/OutilsReglementaires.java:80-89`) ; il n'expose aucune des écritures décrites.

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Un changement par capacité, contradictions et écarts avec le code d'abord | [DÉCISION] | porteur du projet, 2026-12-24, [/docs/specifications/revue-2026-12-24.md](/docs/specifications/revue-2026-12-24.md), « Décisions du porteur » |
| Liste des fiches : `limite` de 1 à 200 (50 par défaut), 400 hors bornes, tableau sans `total` ni `page` | [EXISTANT] | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:236-251` ; `argos-server/src/main/java/io/argos/regintel/FichesEnBase.java:42` et `205-211` |
| Les fiches réglementaires gardent le paramètre `limite` | [EXIGENCE] | ARCH-0059 (Accepté), décision, point 5 (exception du 2026-11-26) |
| Toute liste qui croît avec les données collectées est paginée | [EXIGENCE] | ARCH-0059 (Accepté), point 4 ; PERF-03 |
| Source de la collecte : archives JORF de la DILA, pas l'API Légifrance | [DÉCISION] | Q-1 de la [fiche](/docs/specifications/veille-reglementaire.md), répondue le 2026-11-17 |
| Jours de rappel J-90, J-30, J-7 par défaut, réglables | [DÉCISION] | Q-2 de la fiche, répondue le 2026-11-17 ; `argos-server/src/main/resources/application.properties:598` |
| « spécifié » exige une demande d'évolution | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/CycleVie.java:41-51` ; conception archivée [/openspec/changes/archive/2026-11-17-suivre-veille-reglementaire/design.md](/openspec/changes/archive/2026-11-17-suivre-veille-reglementaire/design.md), DC-2 |
| 100 domaines par espace, 200 règles et 50 experts par domaine | [EXISTANT] | `argos-server/src/main/java/io/argos/catalog/dictionnaire/DictionnaireMetier.java:48-54`, `127-129`, `177-179`, `245-247` ; fiche, DF-REG-5 |
| De 1 à 10 jours de rappel entre 0 et 365 | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/EcheancesReglementaires.java:42-44` et `168-181` |
| Abandon au cinquième échec et hors de la fenêtre de 31 jours | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/CollecteReglementaire.java:230-232`, `343-354` ; `argos-server/src/main/resources/application.properties:594-595` ; fiche, DF-REG-4 |
| Refus 404, 403 et 409 d'une action d'expertise | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:168-179`, `257-263`, `355-359` ; fiche, tableau de DF-REG-3 |
| Taille de page ramenée entre 1 et 200 | [EXIGENCE] | PERF-03, scénario PERF-03-S2 ; `argos-server/src/main/java/io/argos/commun/Pagination.java:20-27` |

## Écarts constatés

- **Liste des fiches coupée sans le dire** (Q-1). `GET /api/v1/reglementaire/fiches` rend un tableau d'au plus `limite` fiches (200 au plus), triées par date de publication décroissante puis référence du texte, sans `total`, sans numéro de page et sans indication qu'il en reste. Au-delà de 200 fiches visibles, les plus anciennes ne sont atteignables que par les filtres `domaine` et `etat` ; l'IHM, qui demande `limite=200`, n'affiche pas les suivantes. ARCH-0059 (Accepté) excepte le **format** de cette liste (point 5 : elle garde `limite`), mais son point 4 et PERF-03 exigent qu'une liste qui croît avec les données collectées soit paginée : les fiches croissent avec chaque collecte du Journal officiel. Le même défaut a été corrigé pour le calendrier (REG-11, « NE DOIT PAS omettre une fiche au-delà d'un nombre fixe de fiches lues ») et pour « Ma veille » (AUD-PER-37). Trois différences avec PERF-03 : une `limite` hors bornes est refusée (400) alors qu'un `size` hors bornes est ramené à la borne ; le tri ne se termine pas par l'identifiant de la fiche ; la réponse est un tableau.
- **Demande d'évolution au-delà d'« impact produit »** (Q-2). Le code admet l'association sur une fiche « impact produit », « spécifié » ou « livré » (`argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:347-353`), et la fiche le dit (« Interprétations ») ; REG-09 et REG-09-S3 disent « à l'état impact produit » et « à un autre état que impact produit ».
- **Mention de l'IA** (Q-3). REG-04-S1 écrit « produite par l'IA » ; la mention restituée est `produit par l'IA` (`argos-server/src/main/java/io/argos/aigateway/ReponseIa.java:19`).
- **Refus `DOMAINE_REQUIS` inatteignable** (Q-4). La validation refuse une fiche sans domaine (`argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:141-143`), et le tableau de DF-REG-3 de la fiche l'annonce. Or une fiche en attente n'est lisible que d'un expert d'un de ses domaines (politique `fiche_reglementaire_lecture` et fonction `argos_expert_fiche`, `argos-server/src/main/resources/db/migration/V16__veille_reglementaire.sql:201-206` et `282-283`) et une correction retient de 1 à 20 domaines (`ExpertiseFiches.java:332-335`) : une fiche sans domaine n'est visible d'aucun appelant, qui reçoit 404 avant ce contrôle. Aucun test ne produit ce refus.
- **Preuves manquantes** : aucun test ne joue les bornes exactes (100 domaines, 200 règles et 50 experts par l'API, 10 jours de rappel, 0 et 365, quatrième échec distinct du cinquième, 30 et 31 jours de fenêtre, `size` de 200 et de 201). Les tâches les ajoutent.

## Impact

- **Composants** (noms de arc42 §5) : `reg-intel` et `catalog`, sans modification de code ; tests de `argos-server`.
- **Contrats d'interface** (OpenAPI, MCP, webhooks, événements) : aucun changement ; `argos-ui/src/api/openapi.json` décrit déjà ces routes. La réponse à Q-1 peut en demander un, dans un autre changement.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : aucun changement ; les scénarios écrivent l'ordre existant des contrôles (appartenance et visibilité avant la saisie et l'état : 404 avant 400 ou 409).
- **Exploitation et observabilité** : aucun changement.
- **Documentation durable à mettre à jour** : fiche [/docs/specifications/veille-reglementaire.md](/docs/specifications/veille-reglementaire.md) (en-tête, règles métier, écarts constatés, questions, traçabilité) ; registre [/docs/specifications/README.md](/docs/specifications/README.md) (ligne de la capacité, inventaire OpenSpec).
- **ADR** : aucun dans ce changement. Paginer la liste des fiches (recommandation de Q-1) revient sur l'exception du point 5 d'ARCH-0059 (Accepté) : un ADR accepté ne change pas de décision, il faudrait donc un ADR qui le remplace ou une clarification décidée par le porteur (skill `adr-author`). Effet coûteux à inverser de cette suite : contrat REST lu par les postes desktop déjà installés.

## Conception requise

Non applicable — le changement ne modifie aucun comportement exécutable : il écrit dans la spec ce que le code fait déjà, et ajoute des tests. Les vues en vigueur (DF-REG-3, DF-REG-4, DF-REG-5 de la fiche) décrivent déjà ces comportements ; `design.md` porte les preuves `chemin:ligne`.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | [QUESTION] La liste des fiches (`GET /api/v1/reglementaire/fiches`) rend au plus 200 fiches sans total ni page. Option A (recommandée) : la paginer au format commun (`page`, `size`, `items`, `total`, tri terminé par l'identifiant), comme le calendrier (REG-11), ce qui lève l'exception du point 5 d'ARCH-0059 pour cette liste et change le contrat lu par l'IHM et les postes installés. Option B : garder `limite` (exception maintenue) et exiger que la réponse signale qu'il reste des fiches. Option C : accepter la liste bornée telle quelle et l'écrire comme exigence, avec sa valeur. | non pour ce changement ; oui pour écrire une exigence sur la liste | porteur du projet |
| Q-2 | [QUESTION] Une demande d'évolution s'associe-t-elle aussi à une fiche « spécifié » ou « livré », comme le code le permet ? Recommandation : oui, et REG-09 dit « impact produit ou au-delà » (remplacer le lien d'une demande après la spécification est utile, et la fiche le décrit déjà). | non : REG-09 n'est pas modifiée | porteur du projet |
| Q-3 | [QUESTION] REG-04-S1 doit-il reprendre la mention exacte `produit par l'IA` ? Recommandation : oui, la mention est commune à toutes les capacités (IAG-05). | non | porteur du projet |
| Q-4 | [QUESTION] Le refus `DOMAINE_REQUIS` n'est pas atteignable par l'API. Recommandation : garder le contrôle comme garde interne, retirer sa ligne du tableau de DF-REG-3 de la fiche, ne pas écrire d'exigence. | non | porteur du projet |
| Q-5 | [QUESTION] Les bornes écrites par REG-16 à REG-20 (100, 200, 50 ; 1 à 10 jours entre 0 et 365 ; cinquième échec, 31 jours) sont-elles validées à leur valeur actuelle, comme les limites de la décision du 2026-12-24 ? Faut-il inscrire aussi la relecture des trois derniers jours et le rattrapage d'un rappel dans les trois jours ? Recommandation : oui aux deux, les exigences passant de [PROPOSITION] à [EXIGENCE]. | non : statut [PROPOSITION] en attendant | porteur du projet |
