# Proposition : inscrire la cadence et les refus de l'activité des projets

Type de changement : **documentaire** (spécification), avec les tests qui la prouvent. Aucun code de production n'est modifié. Partie touchée (carte des parties) : **Veilles spécialisées** (`projectintel`), exposée par les **Surfaces** (`api`) et appuyée sur le **Socle du serveur** (`commun`, limiteur de débit).

## Why — Pourquoi

La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md), section « activite-projets », relève que la spec ne dit pas ce que le code applique : la collecte immédiate est limitée à 6 par minute sans exigence ni test, la conservation de 13 mois n'a pas d'exigence, et plusieurs refus (appelant d'un autre espace, période hors bornes, états d'échec de la synthèse, quota ou erreur de forge à la demande) n'ont pas de scénario [EXISTANT]. Le porteur a décidé de traiter la revue par un changement par capacité, a validé à leur valeur actuelle, comme exigences, la limite de 6 collectes d'activité et celle de 10 synthèses par minute et par compte, et a retenu la reprise horaire de la collecte planifiée telle que le code la fait [DÉCISION — porteur du projet, 2026-12-24].

## What Changes — Changements

- **PIN-08 ajoutée** : les demandes de collecte immédiate sont limitées à 6 par compte sur une fenêtre glissante d'une minute, tous projets confondus ; la septième reçoit 429 `LIMITE_DEBIT` sans requête vers la forge. Scénarios à la borne (sixième admise, septième refusée), par compte, projets confondus, débit retrouvé, lecteur ou appelant d'un autre espace, compteur distinct de celui des imports d'inventaire.
- **PIN-09 ajoutée** : l'historique de l'activité est conservé 13 mois, puis supprimé chaque jour ; scénarios à 13 mois exactement (conservé) et à 13 mois et un jour (supprimé).
- **PIN-10 ajoutée** [EXIGENCE] : les demandes de synthèse sont limitées à 10 par compte sur une fenêtre glissante d'une minute, tous projets confondus ; la onzième reçoit 429 `LIMITE_DEBIT` sans appel au modèle d'IA. Sept scénarios, sur le modèle de PIN-08.
- **PIN-11 ajoutée** [EXIGENCE] : un projet dont la collecte planifiée échoue sur une panne d'accès aux données ou une erreur imprévue reste échu, sans état `ECHEC` ni échéance reportée, et le passage suivant le reprend ; les autres projets du passage sont collectés.
- **PIN-01 modifiée par ajout de scénarios** : PIN-01-S2 (appelant d'un autre espace : 404, refus journalisé), PIN-01-S3 (période de 1 et de 397 jours acceptée), PIN-01-S4 (période de 0 ou de 398 jours : 400 `PERIODE_INVALIDE`). L'énoncé ne change pas.
- **PIN-04 modifiée par ajout de scénarios** : PIN-04-S2 à PIN-04-S5 (états `SANS_DONNEES`, `REFUSEE`, `INDISPONIBLE`, `PLAFOND_ATTEINT`), PIN-04-S6 (appelant d'un autre espace : 404). L'énoncé ne change pas.
- **PIN-06 modifiée par ajout de scénarios** : PIN-06-S4 (quota épuisé à la demande), PIN-06-S5 (erreur de forge à la demande, issue `ECHEC`), PIN-06-S6 (projet inexistant : 404). L'énoncé et PIN-06-S1 à PIN-06-S3 ne changent pas.

Aucune rupture de contrat : chaque comportement est celui du code livré.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité nouvelle.

### Modified Capabilities — Capacités modifiées

- `activite-projets` : PIN-01, PIN-04 et PIN-06 modifiées (scénarios ajoutés) ; PIN-08 à PIN-11 ajoutées. PIN-08 est le premier numéro libre : la spec de référence va jusqu'à PIN-07, et ni les autres changements actifs, ni les archives, ni le registre [/docs/specifications/README.md](/docs/specifications/README.md) ne citent de numéro supérieur (recherche du 2026-12-24).

## Périmètre

### Inclus

| Constat de la revue | Type | Traitement |
|---|---|---|
| PIN-01 : non-membre 404 sans scénario | a | PIN-01-S2 |
| PIN-01 : période de 1 à 397 jours sans scénario de borne | b | PIN-01-S3, PIN-01-S4 |
| PIN-04 : quatre états d'échec sans scénario | a | PIN-04-S2 à PIN-04-S5 ; PIN-04-S6 pour l'autre espace |
| PIN-06 : 6 collectes par minute (429) sans exigence ni test | g | PIN-08, sept scénarios |
| PIN-06 : `REPORTEE_QUOTA` et `ECHEC` non testés à la demande | g | PIN-06-S4, PIN-06-S5 |
| Conservation de 13 mois sans exigence | c | PIN-09, quatre scénarios |
| Collecte planifiée retentée chaque heure après une panne d'accès aux données | g | PIN-11, trois scénarios |
| 10 demandes de synthèse par minute sans exigence ni test | g | PIN-10, sept scénarios |

### Exclu

- **PIN-02 non atomique** (deux MUST NOT : pourcentage sans dénominateur, indicateur calculé par l'IA) : sa scission va dans un changement ultérieur (Q-4). Hors périmètre.
- **PIN-05 non atomique** (jeton en lecture seule, report sur quota épuisé, âge des données) : même traitement, PIN-06 et PIN-07 citant PIN-05 dans leur énoncé ; hors périmètre, Q-4.
- **PIN-03-S1 vague** (« aucun indicateur par personne n'est disponible ») : le rendre observable revient à en changer le sens ; hors périmètre, Q-4.
- **PIN-06 non atomique et PIN-06-S2 à deux cas** : l'énoncé et PIN-06-S2 sont recopiés sans modification ; PIN-06-S4 détaille seul le cas du quota épuisé. La limite de débit est une exigence distincte (PIN-08) pour ne pas alourdir PIN-06.
- **Réglage propre à l'activité pour le débit des collectes** : écarté (Q-3) ; `argos.forges.debit.requetes-par-minute` reste commun à la collecte immédiate et aux imports d'inventaire, PIN-08-S7 fixant que les compteurs sont distincts.
- **Borne de 397 jours liée au réglage de conservation** : écartée (Q-5) ; la borne reste une constante, et la fiche le consigne.
- Mise à jour de la fiche et du registre : tâches du changement ; le tableau « Inventaire OpenSpec » du registre est tenu à l'archivage.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Contributeur ou administrateur de l'espace du projet | lance la collecte immédiate, dont le débit et les issues d'échec sont précisés (PIN-06, PIN-08) | [EXISTANT] |
| Membre de l'espace du projet | consulte l'activité et la synthèse, dont le débit est précisé (PIN-01, PIN-04, PIN-10) | [EXISTANT] |
| Planificateur | collecte les projets échus et reprend au passage suivant un projet en panne (PIN-11) | [EXISTANT] |
| Utilisateur d'un autre espace, lecteur | reçoit 404 ou 403, sans consommer le débit (PIN-01-S2, PIN-04-S6, PIN-08-S6) | [EXISTANT] |
| Porteur du projet | a validé les limites de 6 collectes et de 10 synthèses par minute, la reprise horaire et le découpage de la revue ; a confirmé le rôle de contributeur ; a décidé la conservation de 13 mois | [DÉCISION] 2026-12-24 ; 2026-11-16 (Q-2) |

Surfaces : l'API REST porte tous les refus décrits. L'IHM et le client desktop, qui l'embarque, appellent la même route pour le bouton « Collecter maintenant » et reçoivent le même 429 ; ils n'ont pas de règle propre. La synthèse est demandée par l'IHM et le desktop sur la même route et reçoit le même 429 (PIN-10). Le serveur MCP est en lecture seule (ARCH-0059) et n'expose ni la collecte immédiate ni la synthèse de l'activité : aucune règle de ce changement ne le concerne. PIN-11 porte sur la tâche planifiée, sans surface.

## Sources et preuves

Chemins du serveur relatifs à `argos-server/src/main/java/io/argos/`, lus dans le worktree le 2026-12-24.

| Élément | Statut | Source |
|---|---|---|
| Limite de 6 collectes d'activité par minute validée comme exigence | [DÉCISION] | porteur du projet, 2026-12-24, [/docs/specifications/revue-2026-12-24.md](/docs/specifications/revue-2026-12-24.md), « Décisions du porteur » |
| 10 synthèses d'activité par minute et par compte validées comme exigence ; recommandation de chaque question suivie (reprise horaire inscrite telle quelle, borne de 397 jours voulue, rôle de contributeur confirmé) | [DÉCISION] | porteur du projet, 2026-12-24, même section, second tableau |
| Valeur 10, propriété `argos.activite.synthese.debit.requetes-par-minute` ; limiteur propre aux synthèses, par compte ; demande comptée après le contrôle d'appartenance (404) et de la période (400), avant la production de la synthèse | [EXISTANT] | `api/ActiviteResource.java:66-67`, `73`, `80` et `104-109` ; `argos-server/src/main/resources/application.properties:404` |
| Valeur 6, propriété `argos.forges.debit.requetes-par-minute` | [EXISTANT] | `api/ActiviteResource.java:69-70` ; `argos-server/src/main/resources/application.properties:408` |
| Portée : par compte, tous projets et tous espaces confondus ; compteur propre à la collecte immédiate | [EXISTANT] | `api/ActiviteResource.java:76`, `81` et `124` (`exiger(caller.accountId())`) ; `commun/securite/LimiteurDebit.java:29` |
| Opérateur : refus quand la fenêtre compte déjà 6 appels (`>=`), donc sixième admise et septième refusée ; un appel sort de la fenêtre à 60 secondes exactement (`<=`) | [EXISTANT] | `commun/securite/LimiteurDebit.java:70-77` |
| Contrôle du rôle avant le débit ; projet inconnu : 404 avant le débit | [EXISTANT] | `api/ActiviteResource.java:122-124` ; `api/security/Access.java:67-78` |
| 429 `LIMITE_DEBIT`, `Retry-After: 60`, refus journalisé | [EXISTANT] | `api/GestionErreurs.java:88-93` |
| Même propriété, autre compteur, pour les imports d'inventaire (INV-16) | [EXISTANT] | `api/InventoryResource.java:97-104` |
| Conservation de 13 mois, puis suppression | [DÉCISION] | porteur du projet, 2026-11-16, Q-2, [/docs/specifications/activite-projets.md](/docs/specifications/activite-projets.md), « Questions ouvertes » |
| Suppression des compteurs d'un jour strictement antérieur à « aujourd'hui moins 13 mois », des jalons relevés avant minuit de ce jour | [EXISTANT] | `projectintel/PurgeActivite.java:36-37` et `55-57` ; `projectintel/ActiviteStore.java:118-126` ; `projectintel/ActiviteProjetsTest#pin09S1AS4HistoriqueConserveTreizeMois` |
| Période de 1 à 397 jours, sinon 400 `PERIODE_INVALIDE` | [EXISTANT] | `projectintel/ActiviteQueries.java:37` et `56-58` |
| Activité et synthèse : 404 pour un non-membre, refus `NON_MEMBRE` journalisé | [EXISTANT] | `api/ActiviteResource.java:128-130` ; `api/security/Access.java:87-99` ; `projectintel/ActiviteProjetsTest#pin01S2AppelantDUnAutreEspace`, `#pin04S6SyntheseVueDUnAutreEspace` |
| États `SANS_DONNEES`, `INDISPONIBLE`, `PLAFOND_ATTEINT`, `REFUSEE` de la synthèse | [EXISTANT] | `projectintel/SyntheseActivite.java:66-91` |
| Issues `REPORTEE_QUOTA` et `ECHEC` de la collecte immédiate, données conservées | [EXISTANT] | `projectintel/CollecteActivite.java:204-236` ; `projectintel/ActiviteStore.java:96-109` |
| Collecte planifiée : panne d'accès aux données ou erreur imprévue comptée comme échec, sans écriture ni report d'échéance ; l'erreur imprévue est retenue puis relancée à la fin du passage, la panne d'accès aux données ne l'est pas | [EXISTANT] | `projectintel/CollecteActivite.java:106-110` et `177-201` (Javadoc et `catch`) ; `projectintel/ActiviteProjetsTest#pin11S1ErreurImprevuePourUnProjet` ; cadence `argos.activite.cadence=1h`, `argos-server/src/main/resources/application.properties:319` |

## Écarts constatés

- **Reprise horaire** : dans un passage planifié, une panne d'accès aux données (`ErreurBase`) ou une erreur imprévue pour un projet est journalisée et comptée comme échec, mais n'écrit ni l'état `ECHEC` ni une prochaine collecte. Le projet reste échu et il est repris au passage suivant, une heure plus tard à la cadence par défaut, tant que la panne dure. PIN-11 le porte ; `projectintel/ActiviteProjetsTest` prouve l'état inchangé, la reprise et la panne d'accès aux données (`pin11S1ErreurImprevuePourUnProjet` à `pin11S3PanneDAccesAuxDonnees`).
- **Débit consommé sans requête vers la forge** : la demande est comptée avant la collecte ; une collecte d'issue `SANS_DEPOT` ou `NON_ADMIS` consomme donc le débit du compte (`api/ActiviteResource.java:124-125`). PIN-08-S1 l'écrit (« quelle qu'en soit l'issue »).
- **Un réglage, deux compteurs** : `argos.forges.debit.requetes-par-minute` règle à la fois la collecte immédiate de l'activité et les imports d'inventaire (INV-16), chacun avec son compteur. Changer la valeur change les deux limites ; le porteur garde ce réglage commun (Q-3).
- **Borne de 397 jours figée** : `JOURS_MAX` est une constante, alors que la conservation se règle par `argos.activite.conservation-mois`. Une conservation réglée autrement que 13 mois ne déplace pas la borne de la période. C'est la valeur voulue (Q-5) ; la fiche le consigne (tâche 3.1).
- **Limite des collectes sous le profil de test** : ce profil relève le débit à 100 000 (`argos-server/src/main/resources/application.properties:409`) ; `projectintel/DebitCollecteImmediateTest` rétablit la valeur livrée par un profil dédié. Les issues `REPORTEE_QUOTA` et `ECHEC` de la route sont prouvées par `projectintel/CollecteImmediateTest`, les bornes de la période et les états de la synthèse par `projectintel/ActiviteProjetsTest`.
- **Corps des réponses 404** : un projet d'un autre espace reçoit un corps JSON `INTROUVABLE`, un projet inexistant un corps vide, pour l'activité, la synthèse et la collecte immédiate ; l'existence du projet se déduit du corps. Aucun scénario du delta ne compare les deux réponses ; écart consigné dans la fiche, correction à décider par le porteur du projet.
- **Limite des synthèses sous le profil de test** : 10 demandes par minute et par compte (`api/ActiviteResource.java:66-67` et `107`), portées par PIN-10 ; le profil de test relève ce débit à 100 000 (`argos-server/src/main/resources/application.properties:405`) ; `projectintel/DebitSyntheseActiviteTest` rétablit la valeur livrée par un profil dédié.

## Impact

- **Composants** (noms de arc42 §5) : `project-intel`, `API & Security`, sans modification de code ; tests de `argos-server`.
- **Contrats d'interface** (OpenAPI, MCP, webhooks, événements) : aucun changement ; les réponses 400, 403, 404 et 429 sont déjà déclarées par `api/ActiviteResource.java:84-121`.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : aucun changement ; les scénarios écrivent l'ordre existant des contrôles (appartenance et rôle avant le débit).
- **Exploitation et observabilité** : aucun changement.
- **Documentation durable à mettre à jour** : fiche [/docs/specifications/activite-projets.md](/docs/specifications/activite-projets.md) (en-tête, règles métier, droits d'accès, explication de DF-PIN-2, écarts constatés, traçabilité) ; registre [/docs/specifications/README.md](/docs/specifications/README.md) (ligne de la capacité, inventaire OpenSpec).
- **ADR** : aucun ; SEC-0055 (Accepté) et ARCH-0059 (Accepté) sont appliqués tels quels. Aucun effet coûteux à inverser.

## Conception requise

Non applicable — le changement ne modifie aucun comportement exécutable : il écrit dans la spec ce que le code fait déjà, et ajoute des tests. Les vues en vigueur (DF-PIN-2 et DF-PIN-3 de la fiche) décrivent déjà ces comportements ; `design.md` porte les preuves `chemin:ligne`.

## Questions ouvertes

| ID | Question | Recommandation | Bloquante ? | Destinataire |
|---|---|---|---|---|
| Q-1 | La collecte planifiée reprend à chaque passage horaire un projet dont la collecte a échoué sur une panne d'accès aux données ou une erreur imprévue, sans écrire l'état `ECHEC`. Faut-il l'inscrire comme exigence ? | oui, tel quel : la reprise horaire égale le délai après échec d'une forge (1 h), et l'état ne peut pas être écrit quand la base est en panne | non — répondue le 2026-12-24 : oui, telle que le code la fait ; PIN-11 | porteur du projet |
| Q-2 | La limite de 10 demandes de synthèse par minute et par compte doit-elle devenir une exigence, comme la limite des collectes ? | oui, à sa valeur actuelle, sur le modèle de PIN-08 | non — répondue le 2026-12-24 : oui, 10 par minute et par compte ; PIN-10 | porteur du projet |
| Q-3 | Le même réglage (`argos.forges.debit.requetes-par-minute`) sert la collecte immédiate de l'activité et les imports d'inventaire. Faut-il un réglage propre à l'activité ? | non : un réglage unique suffit à un exploitant seul ; PIN-08-S7 fixe que les compteurs sont distincts | non — répondue le 2026-12-24 : non, pas de réglage propre | porteur du projet |
| Q-4 | PIN-02, PIN-05 et PIN-03-S1 sont non atomiques ou vagues. Le porteur autorise-t-il la réécriture de leur énoncé dans un changement ultérieur ? | oui pour PIN-02 et PIN-05 (scission), après ce changement | non — répondue le 2026-12-24 : oui, PIN-02 et PIN-05 se scindent dans un changement ultérieur | porteur du projet |
| Q-5 | La période consultable est bornée à 397 jours, constante qui ne suit pas le réglage de la conservation. Est-ce la valeur voulue ? | oui : 397 jours couvrent 13 mois ; consigner dans la fiche que la borne ne suit pas le réglage | non — répondue le 2026-12-24 : oui, 397 jours est la valeur voulue ; la fiche consigne que la borne ne suit pas le réglage | porteur du projet |
| Q-6 (rappel) | Le rôle minimal de la collecte immédiate est-il bien contributeur ? Déjà posée dans la fiche (Q-1 de `alimenter-inventaire-et-completer-ihm`). | oui | non — répondue le 2026-12-24 : oui, contributeur ; la fiche retire la mention « sans réponse du porteur » | porteur du projet |
