# Proposition : borner les listes et écrire les refus de la veille réglementaire

Type de changement : **fonctionnel** pour la liste des fiches (REG-21 et REG-22 : signalement des fiches restantes, serveur et IHM) ; **documentaire** (spécification, tests à écrire ou à renommer) pour toutes les autres exigences, dont le code est livré. Parties touchées (carte des parties) : **Veilles spécialisées** (`regintel`), **Catalogue et profils** (`catalog`, dictionnaire métier), **Surfaces** (`api`), **IHM** (`argos-ui`) et **Client desktop**, qui embarque l'IHM et lit l'API depuis l'origine `app://argos`.

## Why — Pourquoi

La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md), section « veille-reglementaire », relève que la spec ne dit pas ce que le code applique : des bornes (domaines, règles, experts, jours de rappel, abandon d'un jour de collecte) n'ont ni exigence ni scénario à la borne, plusieurs refus n'ont pas de scénario, et la liste des fiches (`GET /api/v1/reglementaire/fiches`) est coupée sans le dire [EXISTANT]. Le porteur a décidé de traiter la revue par un changement par capacité, contradictions et écarts avec le code d'abord, puis a tranché les cinq questions de cette proposition : la limite de 200 fiches est gardée et la réponse signale qu'il en reste, les bornes lues dans le code sont validées à leur valeur, et REG-09 suit le code [DÉCISION — porteur du projet, 2026-12-24].

## What Changes — Changements

- **REG-21 ajoutée** [DÉCISION] : la liste des fiches rend au plus `limite` fiches (de 1 à 200) dans un tableau et signale par l'en-tête de réponse `Argos-Fiches-Restantes: true` que d'autres fiches visibles répondent aux critères. Comportement à livrer : le serveur ne signale rien à ce jour.
- **REG-22 ajoutée** [DÉCISION] : l'IHM annonce les fiches restantes quand elle reçoit ce signalement, et seulement alors. Comportement à livrer : l'IHM l'annonce à ce jour dès que 200 fiches sont reçues.
- **REG-01 modifiée** : REG-01-S2 nomme la source réelle, les archives du Journal officiel de la DILA, au lieu de « l'API Légifrance » (Q-1 de la fiche, répondue le 2026-11-17). L'énoncé ne change pas.
- **REG-04 modifiée** : REG-04-S1 cite la mention exacte de la constante du code, `produit par l'IA`. L'énoncé ne change pas.
- **REG-05 modifiée** : REG-05-S3 (membre d'un autre espace : 404), REG-05-S4 (fiche déjà décidée : 409 `FICHE_DECIDEE`) et REG-05-S5 (membre non expert, fiche en attente : 404) ajoutés.
- **REG-06 modifiée** : REG-06-S3 (fiche non validée : 409 `TRANSITION_REFUSEE`), REG-06-S4 (état inconnu : 400 `ETAT_INCONNU`), REG-06-S5 (non-expert : 403) et REG-06-S6 (autre espace : 404) ajoutés.
- **REG-07 modifiée** : REG-07-S2 ajouté (jours de rappel par défaut : 90, 30 et 7).
- **REG-09 modifiée** : l'énoncé dit « impact produit » ou au-delà ; REG-09-S3 nomme les états refusés et le code `IMPACT_PRODUIT_REQUIS` ; REG-09-S5 ajouté (fiche « spécifié » ou « livré »).
- **REG-11 modifiée** : REG-11-S5 et REG-11-S6 (taille de page à 200 et à 201) et REG-11-S7 (espace d'un autre utilisateur : 404) ajoutés.
- **REG-15 ajoutée** : le passage à « spécifié » exige une demande d'évolution associée (409 `DEMANDE_EVOLUTION_REQUISE`).
- **REG-16, REG-17, REG-18 ajoutées** [EXIGENCE] : 100 domaines au plus par espace, 200 règles et 50 experts au plus par domaine, refus 400 au-delà.
- **REG-19 ajoutée** [EXIGENCE] : de 1 à 10 jours de rappel, chacun entre 0 et 365, refus 400 sinon.
- **REG-20 ajoutée** [EXIGENCE] : un jour de collecte en échec est abandonné au cinquième échec consécutif ou hors de la fenêtre de reprise de 31 jours ; l'administrateur plateforme peut le rejouer.
- **REG-23 ajoutée** [EXIGENCE] : chaque collecte relit les 3 derniers jours, jour courant compris, et ne télécharge que les archives non encore lues.
- **REG-24 ajoutée** [EXIGENCE] : un rappel manqué le jour prévu part lors d'un passage de l'un des 2 jours suivants, une seule fois.

Aucune rupture de contrat : le corps de la liste des fiches reste un tableau, et l'en-tête de REG-21 est un ajout qu'un client installé ignore. Tous les autres comportements sont ceux du code livré.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité nouvelle.

### Modified Capabilities — Capacités modifiées

- `veille-reglementaire` : REG-01, REG-04, REG-05, REG-06, REG-07, REG-09 et REG-11 modifiées ; REG-15 à REG-24 ajoutées. REG-15 est le premier numéro libre : la spec de référence va jusqu'à REG-14, et ni les autres changements actifs, ni les archives, ni le registre [/docs/specifications/README.md](/docs/specifications/README.md) ne citent de numéro supérieur (recherche du 2026-12-24).

## Périmètre

### Inclus

| Constat de la revue | Type | Traitement |
|---|---|---|
| REG-13 / REG-11 : liste des fiches bornée à 200, sans format paginé ni total | d, g | REG-21 (liste bornée, fiches restantes signalées) et REG-22 (annonce dans l'IHM), à livrer |
| REG-06 : « spécifié » exige une demande d'évolution, hors exigence | g, a | REG-15 |
| REG-01 : cinquième échec et fenêtre de 31 jours hors spec | b, g | REG-20 |
| REG-01-S2 nomme « l'API Légifrance » | g | REG-01-S2 réécrit, titre conservé |
| REG-07 : J-90, J-30, J-7 hors spec | b | REG-07-S2 ; bornes de saisie : REG-19 |
| REG-11 : taille de page de 200 sans scénario à la borne | b | REG-11-S5, REG-11-S6 ; REG-11-S7 pour l'autre espace |
| REG-05 : autre espace (404) et `FICHE_DECIDEE` (409) sans scénario | a | REG-05-S3, REG-05-S4, REG-05-S5 |
| REG-12 : bornes 200, 50 et 100 hors spec, pas de scénario de refus | b, a | REG-16, REG-17, REG-18 |
| REG-09-S3 : le code admet aussi « spécifié » et « livré » | g | REG-09 modifiée, REG-09-S3 réécrit, REG-09-S5 |
| REG-04-S1 : « produite par l'IA » | g | REG-04-S1 réécrit avec la mention `produit par l'IA` |
| REG-01 : relecture des trois derniers jours hors spec | b | REG-23 |
| REG-07 : rattrapage d'un rappel hors spec | b | REG-24 |

### Exclu

- **REG-14** (lien d'un rappel vers la fiche) : traité par le changement `borner-envoi-et-liens-des-alertes`.
- **REG-05, refus `DOMAINE_REQUIS`** : garde interne, sans exigence ni scénario, le refus n'étant pas atteignable par l'API (voir « Écarts constatés », Q-4) ; sa ligne quitte le tableau de DF-REG-3 de la fiche (tâche 4.1).
- **REG-07 non atomique** (calendrier et rappels) : REG-11 porte déjà le calendrier ; retirer le calendrier de REG-07 déplacerait REG-07-S1 et la Source de REG-11 et REG-14 : scission non simple, hors périmètre.
- **REG-13 non atomique** (sept comportements ; REG-13-S2 et REG-13-S4 sans `WHEN`) : la scission déplace cinq scénarios ; hors périmètre. REG-22 porte seule l'annonce des fiches restantes.
- **Pagination de la liste des fiches au format commun** : écartée par la décision du porteur (Q-1) ; l'exception du point 5 d'ARCH-0059 est gardée.
- **Outil MCP `get_regulatory_changes`** : il rend au plus 100 fiches validées sans signaler qu'il en reste ; la décision ne porte que sur la route REST, l'outil n'est pas modifié.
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
| Membre de l'espace | lit la liste des fiches et l'annonce des fiches restantes (REG-21, REG-22) | [DÉCISION] 2026-12-24 |
| Porteur du projet | a décidé le découpage de la revue et tranché Q-1 à Q-5 | [DÉCISION] 2026-12-24 |

Surfaces : l'API REST porte tous les refus décrits et le signalement de REG-21. L'IHM demande la liste des fiches avec `limite=200` (`argos-ui/src/api/reglementaire.ts:11` et `235`) et porte l'annonce de REG-22 ; elle affiche les autres refus sans règle propre. Le client desktop embarque l'IHM et lit l'API depuis l'origine `app://argos` : il ne lit un en-tête de réponse que si le serveur l'expose à cette origine (`argos-server/src/main/resources/application.properties:610-613`, aucun en-tête exposé à ce jour). Le serveur MCP est en lecture seule (ARCH-0059) : `get_regulatory_changes` rend au plus 100 fiches validées, choisies par la base parmi les plus récentes (`argos-server/src/main/java/io/argos/mcp/OutilsReglementaires.java:80-89`) ; il n'expose aucune des écritures décrites et reste hors de REG-21.

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Un changement par capacité, contradictions et écarts avec le code d'abord | [DÉCISION] | porteur du projet, 2026-12-24, [/docs/specifications/revue-2026-12-24.md](/docs/specifications/revue-2026-12-24.md), « Décisions du porteur » |
| Limite de 200 fiches gardée ; la réponse signale, par un ajout compatible avec les clients installés, que d'autres fiches existent | [DÉCISION] | porteur du projet, 2026-12-24, [/docs/specifications/revue-2026-12-24.md](/docs/specifications/revue-2026-12-24.md), « Décisions du porteur », second tableau |
| Bornes lues dans le code validées à leur valeur comme exigences (100 domaines, 200 règles, 50 experts, 1 à 10 jours de rappel entre 0 et 365) ; recommandation de chaque question suivie | [DÉCISION] | porteur du projet, 2026-12-24, même tableau |
| Liste des fiches : `limite` de 1 à 200 (50 par défaut), 400 hors bornes, tableau sans `total` ni `page`, aucun en-tête de réponse | [EXISTANT] | `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:236-251` ; `argos-server/src/main/java/io/argos/regintel/FichesEnBase.java:42` et `205-211` |
| IHM : annonce affichée dès que 200 fiches sont reçues | [EXISTANT] | `argos-ui/src/views/espace/FichesReglementaires.vue:101-103` |
| Nom de l'en-tête de signalement, `Argos-Fiches-Restantes` | [PROPOSITION] | `design.md`, D1 ; Q-6 |
| Relecture des 3 derniers jours, jour courant compris ; seules les archives non lues sont téléchargées | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/CollecteReglementaire.java:38-43`, `238` et `319-320` ; `argos-server/src/main/resources/application.properties:593` |
| Rappel J-n dû tant que le nombre de jours restants est compris entre n − 2 et n ; le plus proche de l'échéance part seul ; une clé d'idempotence empêche un second message | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/EcheancesReglementaires.java:128-155` ; `argos-server/src/main/resources/application.properties:599` |
| Demande d'évolution admise sur une fiche validée « impact produit », « spécifié » ou « livré », sinon 409 `IMPACT_PRODUIT_REQUIS` ; la demande associée est remplacée et l'association historisée | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:208-217` et `347-353` |
| Mention `produit par l'IA`, portée par la fiche tant que son résumé vient du modèle | [EXISTANT] | `argos-server/src/main/java/io/argos/aigateway/ReponseIa.java:19` ; `argos-server/src/main/java/io/argos/regintel/ConstructionFiches.java:135` |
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

- **Signalement des fiches restantes non livré** (REG-21, REG-22). `GET /api/v1/reglementaire/fiches` rend un tableau d'au plus `limite` fiches (200 au plus), triées par date de publication décroissante puis référence du texte, sans `total`, sans numéro de page et sans indication qu'il en reste. L'IHM, qui demande `limite=200`, annonce « les 200 fiches les plus récentes » dès qu'elle en reçoit 200, y compris quand l'espace en compte exactement 200. Au-delà de 200 fiches visibles, les plus anciennes sont atteignables par les filtres `domaine` et `etat`. ARCH-0059 (Accepté) excepte cette liste du format paginé (point 5 : elle garde `limite`) ; la décision du porteur garde cette exception et ajoute le signalement. Deux différences avec PERF-03 demeurent : une `limite` hors bornes est refusée (400) alors qu'un `size` hors bornes est ramené à la borne, et le tri ne se termine pas par l'identifiant de la fiche.
- **Demande d'évolution au-delà d'« impact produit »** (Q-2). Le code admet l'association sur une fiche « impact produit », « spécifié » ou « livré » (`argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:347-353`), et la fiche le dit (« Interprétations ») ; REG-09 modifiée le dit aussi. Le message du refus `IMPACT_PRODUIT_REQUIS` ne cite que « impact produit ».
- **Mention de l'IA** (Q-3). La mention restituée est `produit par l'IA` (`argos-server/src/main/java/io/argos/aigateway/ReponseIa.java:19`) ; REG-04-S1 modifié la cite.
- **Refus `DOMAINE_REQUIS` inatteignable** (Q-4). La validation refuse une fiche sans domaine (`argos-server/src/main/java/io/argos/regintel/ExpertiseFiches.java:141-143`), et le tableau de DF-REG-3 de la fiche l'annonce. Or une fiche en attente n'est lisible que d'un expert d'un de ses domaines (politique `fiche_reglementaire_lecture` et fonction `argos_expert_fiche`, `argos-server/src/main/resources/db/migration/V16__veille_reglementaire.sql:201-206` et `282-283`) et une correction retient de 1 à 20 domaines (`ExpertiseFiches.java:332-335`) : une fiche sans domaine n'est visible d'aucun appelant, qui reçoit 404 avant ce contrôle. Aucun test ne produit ce refus.
- **Durée du rattrapage d'un rappel**. Le commentaire du réglage annonce un envoi « dans les 3 jours suivants » (`argos-server/src/main/resources/application.properties:597-598`) ; le code envoie le jour prévu et les 2 jours suivants (`argos-server/src/main/java/io/argos/regintel/EcheancesReglementaires.java:152-153`), et le test le confirme (`argos-server/src/test/java/io/argos/chain/VeilleReglementaireTest.java:541-549`). REG-24 écrit la valeur du code ; le commentaire est à corriger (tâche 2.15).
- **Preuves manquantes** : aucun test ne joue les bornes exactes (100 domaines, 200 règles et 50 experts par l'API, 10 jours de rappel, 0 et 365, quatrième échec distinct du cinquième, 30 et 31 jours de fenêtre, `size` de 200 et de 201, 200 et 201 fiches dans la liste, archive tardive d'un jour sorti de la relecture, rappel rattrapé au dernier jour). Les tâches les ajoutent.

## Impact

- **Composants** (noms de arc42 §5) : `API & Security` (`ReglementaireResource`), `reg-intel` (`FichesEnBase`) et `argos-ui` (client d'API, vue des fiches) modifiés pour REG-21 et REG-22 ; `catalog` sans modification ; tests de `argos-server` et de `argos-ui`.
- **Contrats d'interface** (OpenAPI, MCP, webhooks, événements) : la réponse 200 de `GET /api/v1/reglementaire/fiches` déclare l'en-tête `Argos-Fiches-Restantes` ; `argos-ui/src/api/openapi.json` est régénéré. Corps, paramètres et codes inchangés. MCP, webhooks et événements : aucun changement.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : le signalement est calculé sous le contexte de l'appelant (RLS) : il ne révèle aucune fiche invisible (REG-21-S6, REG-21-S7). Les autres scénarios écrivent l'ordre existant des contrôles (appartenance et visibilité avant la saisie et l'état : 404 avant 400 ou 409).
- **Exploitation et observabilité** : l'en-tête s'ajoute aux en-têtes que le serveur expose aux origines autorisées (configuration CORS de `argos-server/src/main/resources/application.properties`) ; ni variable d'environnement, ni `compose.yaml`, ni guide de déploiement ne changent.
- **Documentation durable à mettre à jour** : fiche [/docs/specifications/veille-reglementaire.md](/docs/specifications/veille-reglementaire.md) (en-tête, écrans, règles métier, DF-REG-3, vue de la liste des fiches, écarts constatés, questions, traçabilité) ; registre [/docs/specifications/README.md](/docs/specifications/README.md) (ligne de la capacité, inventaire OpenSpec et inventaire des diagrammes) ; arc42 §8.10 (pagination : la liste des fiches signale les fiches restantes).
- **ADR** : aucun. ARCH-0059 (Accepté) est appliqué tel quel : son point 5 garde `limite` pour les fiches réglementaires, et son point 2 ne régit que les réponses paginées. Effet coûteux à inverser : un en-tête de réponse publié dans le contrat REST, lu par les postes desktop livrés après ce changement.

## Conception requise

Complète — REG-21 et REG-22 modifient une route de l'API et une vue de l'IHM, soit deux parties de la carte : `design.md` porte la vue de composants (DC-1) et la séquence de la liste des fiches avec ses refus (DC-2), le mécanisme de signalement (D1) et son alternative. Les autres exigences décrivent le code livré : `design.md` en porte les preuves `chemin:ligne`.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | [QUESTION] La liste des fiches (`GET /api/v1/reglementaire/fiches`) rend au plus 200 fiches sans total ni page. Option A : la paginer au format commun (`page`, `size`, `items`, `total`). Option B : garder `limite` et exiger que la réponse signale qu'il reste des fiches. Option C : accepter la liste bornée telle quelle. | non — répondue le 2026-12-24 : option B ; la limite de 200 est gardée et la réponse signale, par un ajout compatible avec les clients installés, que d'autres fiches existent (REG-21, REG-22) | porteur du projet |
| Q-2 | [QUESTION] Une demande d'évolution s'associe-t-elle aussi à une fiche « spécifié » ou « livré », comme le code le permet ? | non — répondue le 2026-12-24 : oui, le code l'emporte ; REG-09 dit « impact produit » ou au-delà et REG-09-S3 suit | porteur du projet |
| Q-3 | [QUESTION] REG-04-S1 doit-il reprendre la mention exacte `produit par l'IA` ? | non — répondue le 2026-12-24 : oui, la mention de la constante du code | porteur du projet |
| Q-4 | [QUESTION] Le refus `DOMAINE_REQUIS` n'est pas atteignable par l'API. Faut-il une exigence ? | non — répondue le 2026-12-24 : non, il reste une garde interne ; sa ligne quitte le tableau de DF-REG-3 de la fiche | porteur du projet |
| Q-5 | [QUESTION] Les bornes écrites par REG-16 à REG-20 (100, 200, 50 ; 1 à 10 jours entre 0 et 365 ; cinquième échec, 31 jours) sont-elles validées à leur valeur actuelle ? Faut-il inscrire aussi la relecture des trois derniers jours et le rattrapage d'un rappel dans les trois jours ? | non — répondue le 2026-12-24 : oui aux deux ; REG-16 à REG-20 sont des [EXIGENCE], REG-23 et REG-24 inscrivent la relecture et le rattrapage à la valeur du code | porteur du projet |
| Q-6 | [QUESTION] Le nom de l'en-tête de signalement n'est dans aucune source. Recommandation : `Argos-Fiches-Restantes`, de valeur `true`, absent quand aucune fiche ne reste (`design.md`, D1). | non : REG-21 porte le nom recommandé ; le changer avant la livraison ne touche que le delta, le contrat et deux tests | porteur du projet |
