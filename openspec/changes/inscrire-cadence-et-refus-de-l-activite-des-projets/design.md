# Conception : inscrire la cadence et les refus de l'activité des projets

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il inscrit dans la spec `activite-projets` des comportements que le code applique déjà, et prévoit des tests. Ce document porte les preuves `chemin:ligne` de chaque exigence et la stratégie de vérification ; les autres sections du gabarit sont sans objet.

## Contexte technique

Tous les faits ci-dessous sont [EXISTANT], lus dans le worktree le 2026-12-24. Aucun test n'a été exécuté pour ce changement. La motivation est dans `proposal.md`.

| Sujet | Comportement du code | Preuve |
|---|---|---|
| Valeur du débit | `argos.forges.debit.requetes-par-minute`, 6 par défaut ; 100 000 sous le profil de test | `argos-server/src/main/java/io/argos/api/ActiviteResource.java:69-70` ; `argos-server/src/main/resources/application.properties:408-409` |
| Portée du débit | une instance de limiteur propre à la collecte immédiate, dont la clé est le compte de l'appelant : ni l'espace ni le projet n'entrent dans la clé | `argos-server/src/main/java/io/argos/api/ActiviteResource.java:75-76`, `81` et `124` ; `argos-server/src/main/java/io/argos/commun/securite/LimiteurDebit.java:29` |
| Opérateur de comparaison | l'appel est refusé si la fenêtre du compte contient déjà un nombre d'appels supérieur ou égal à la limite : le sixième est admis, le septième refusé | `argos-server/src/main/java/io/argos/commun/securite/LimiteurDebit.java:73-77` |
| Fenêtre | glissante, d'une minute, sur l'horloge monotone de la JVM ; un appel en sort quand il date de 60 secondes ou plus | `argos-server/src/main/java/io/argos/commun/securite/LimiteurDebit.java:24`, `38-40` et `64-72` |
| Ordre des contrôles de la collecte immédiate | authentification (401), projet inconnu (404, sans refus journalisé), appartenance (404, `NON_MEMBRE`), rôle (403, `ROLE_INSUFFISANT`), débit (429), puis collecte | `argos-server/src/main/java/io/argos/api/ActiviteResource.java:121-126` ; `argos-server/src/main/java/io/argos/api/security/Access.java:67-78` |
| Demande comptée | toute demande qui passe le contrôle du rôle est comptée, avant la collecte : une issue `SANS_DEPOT` ou `NON_ADMIS` consomme le débit | `argos-server/src/main/java/io/argos/api/ActiviteResource.java:124-125` |
| Refus de débit | 429, code `LIMITE_DEBIT`, en-tête `Retry-After: 60`, ligne au journal des refus | `argos-server/src/main/java/io/argos/api/GestionErreurs.java:88-93` |
| Compteur des imports d'inventaire | autre instance du limiteur, même propriété (INV-16) | `argos-server/src/main/java/io/argos/api/InventoryResource.java:97-104` |
| Issues de la collecte immédiate | `SANS_DEPOT` sans lecture ; `REPORTEE_QUOTA` et `ECHEC` écrivent l'état, le motif (500 caractères au plus) et la prochaine collecte sans toucher aux compteurs ni à la date de dernière mise à jour | `argos-server/src/main/java/io/argos/projectintel/CollecteActivite.java:204-236` ; `argos-server/src/main/java/io/argos/projectintel/ActiviteStore.java:96-109` |
| Consultation de l'activité et de la synthèse | appartenance à l'espace du projet contrôlée d'abord : projet inconnu 404 sans refus, autre espace 404 avec refus `NON_MEMBRE` | `argos-server/src/main/java/io/argos/api/ActiviteResource.java:90-92`, `103-109` et `128-130` ; `argos-server/src/main/java/io/argos/api/security/Access.java:87-99` |
| Période | `jours` de 1 à 397, 30 par défaut ; hors bornes, 400 `PERIODE_INVALIDE` sur l'attribut `jours` | `argos-server/src/main/java/io/argos/projectintel/ActiviteQueries.java:37` et `56-58` ; `argos-server/src/main/java/io/argos/api/ActiviteResource.java:90` |
| États de la synthèse | `SANS_DONNEES` sans collecte réussie ; `INDISPONIBLE` sans adaptateur, ou si l'appel échoue ou dépasse le délai ; `PLAFOND_ATTEINT` sans appel ; `REFUSEE` pour un texte vide ou citant un nombre absent ; la mention est toujours présente | `argos-server/src/main/java/io/argos/projectintel/SyntheseActivite.java:66-91` |
| Conservation | chaque jour, suppression des compteurs dont le jour est strictement antérieur à « aujourd'hui moins 13 mois », des jalons relevés avant minuit (fuseau commun) de ce jour, et avancée du premier jour couvert | `argos-server/src/main/java/io/argos/projectintel/PurgeActivite.java:36-57` ; `argos-server/src/main/java/io/argos/projectintel/ActiviteStore.java:117-126` ; `argos-server/src/main/resources/application.properties:331-332` |
| Collecte planifiée après une panne | une panne d'accès aux données ou une erreur imprévue est journalisée et comptée comme échec du passage ; rien n'est écrit, l'échéance du projet ne bouge pas, il est repris au passage suivant ; l'erreur imprévue est retenue puis relancée à la fin du passage, la panne d'accès aux données non ; les autres projets de la forge sont collectés | `argos-server/src/main/java/io/argos/projectintel/CollecteActivite.java:106-110` et `177-201` ; sélection des projets échus, lignes `118-125` ; cadence, `argos-server/src/main/resources/application.properties:319` ; `argos-server/src/test/java/io/argos/projectintel/ActiviteProjetsTest.java:136-167` |
| Débit des synthèses | `argos.activite.synthese.debit.requetes-par-minute`, 10 par défaut, 100 000 sous le profil de test ; limiteur propre aux synthèses, dont la clé est le compte ; la demande est comptée après le contrôle d'appartenance (404) et la lecture de l'activité (400 pour une période hors bornes), avant la production : une synthèse d'état `SANS_DONNEES` consomme le débit | `argos-server/src/main/java/io/argos/api/ActiviteResource.java:66-67`, `72-73`, `80` et `104-109` ; `argos-server/src/main/resources/application.properties:404-405` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| PIN-01 | Contexte technique (consultation, période) | DF-PIN-4 de la fiche (existant) |
| PIN-04 | Contexte technique (états de la synthèse, consultation) | DF-PIN-4 de la fiche (existant) |
| PIN-06 | Contexte technique (issues, ordre des contrôles) | DF-PIN-2 et DF-PIN-3 de la fiche (existant) |
| PIN-08 | Contexte technique (valeur, portée, opérateur, fenêtre, refus) ; D1 | DF-PIN-2 de la fiche (existant) |
| PIN-09 | Contexte technique (conservation) ; D2 | aucun |
| PIN-10 | Contexte technique (débit des synthèses, opérateur, fenêtre, refus) ; D4 | aucun |
| PIN-11 | Contexte technique (collecte planifiée après une panne) ; D5 | DF-PIN-3 de la fiche (existant) |

## Vues du changement

Non applicable — aucun comportement exécutable ne change, donc aucune vue nouvelle n'est à dessiner. Les vues en vigueur de la [fiche](/docs/specifications/activite-projets.md) couvrent déjà les exigences du delta, et en dessiner une seconde version serait une copie concurrente :

| Vue exigée par les règles | Fait qui la rend sans objet |
|---|---|
| Composants | aucune partie ni dépendance ne change |
| Séquence nominale et refus | DF-PIN-2 montre déjà la collecte immédiate et ses refus 404, 403 et 429, dans l'ordre du code, avec chaque issue ; seule sa phrase sur la limite « portée par aucune exigence » est à corriger (tâche 3.2) |
| Activité ou décision | la purge est une comparaison de dates, sans embranchement à dessiner |
| Domaine | aucun type, port ni record public ne change ; DF-PIN-4 décrit déjà `Periode` et `Synthese` |
| États | DF-PIN-3 montre déjà les états de la collecte, les issues qui ne les changent pas et la panne sans écriture de la collecte planifiée |
| Persistance, paquets, cas d'utilisation, déploiement, contexte externe | ni table, ni dépendance entre modules, ni acteur, route ou outil, ni conteneur, ni système externe ne change |

## Objectifs et non-objectifs

**Objectifs :**
- écrire les bornes et les refus tels que le code les applique, avec leur preuve ;
- donner à chaque scénario nouveau un test qui le nomme.

**Non-objectifs :**
- modifier le code de production ;
- donner à l'activité un réglage de débit propre, ou lier la borne de 397 jours au réglage de conservation (Q-3, Q-5 de la proposition) ;
- scinder PIN-02, PIN-05 ou PIN-06.

## Composants impactés, responsabilités et frontières

Non applicable — aucun composant n'est modifié ; `project-intel`, la couche `api` et `commun` sont seulement décrits.

## Modèle de domaine et invariants

Non applicable — le modèle ne change pas.

## Traitements et interactions

Non applicable — voir DF-PIN-2 de la fiche.

## Règles de décision

Non applicable.

## Acteurs et cas d'utilisation

Non applicable — aucun acteur, écran, route ni outil nouveau.

## États et transitions

Non applicable — voir DF-PIN-3 de la fiche ; aucun état ni transition n'est ajouté ou retiré.

## Contrats d'interface

Aucun changement. Les réponses décrites sont déjà déclarées par les annotations de `argos-server/src/main/java/io/argos/api/ActiviteResource.java` : 400, 401 et 404 de `GET /api/v1/projects/{projectId}/activite`, les mêmes et 429 pour `/synthese` (PIN-10), 401, 403, 404 et 429 pour `POST /api/v1/projects/{projectId}/activite/collecte`.

## Persistance et intégrité

Non applicable — aucune table, colonne ni contrainte ne change.

## Transactions, concurrence et idempotence

Aucun changement. Le compteur du débit est tenu en mémoire de l'instance, synchronisé par compte ; il repart de zéro au redémarrage du serveur. La purge rejouée ne supprime rien de plus (PIN-09-S4).

## Sécurité et isolation

Aucun changement. Les scénarios PIN-01-S2, PIN-04-S6, PIN-08-S6 et PIN-10-S6 fixent l'ordre existant : l'appelant d'un autre espace reçoit 404 avant tout contrôle de période ou de débit, de sorte qu'un 400 ou un 429 ne révèle pas l'existence d'un projet, et qu'un compte sans droit ne consomme pas le débit.

## Gestion des erreurs et reprise

Aucun changement. PIN-11 inscrit la reprise existante de la collecte planifiée, décrite dans « Contexte technique » et montrée par DF-PIN-3 de la fiche : aucune écriture pour le projet en panne, reprise au passage suivant.

## Observabilité

Non applicable — les refus `NON_MEMBRE`, `ROLE_INSUFFISANT` et `LIMITE_DEBIT` sont déjà journalisés dans `refus_acces`.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Non applicable — aucun déploiement. Retour arrière : retirer le delta avant archivage.

## Déploiement et systèmes externes

Non applicable.

## Recherche dans l'existant

Non applicable — le changement n'écrit aucun mécanisme. Pour les tests, le socle fournit déjà ce qu'il faut : un profil de test qui ramène le débit à une valeur atteignable (`argos-server/src/test/java/io/argos/chain/BornesImportsTest.java:40-55`), l'horloge remplaçable du limiteur (`argos-server/src/main/java/io/argos/commun/securite/LimiteurDebit.java:43`, employée par `argos-server/src/test/java/io/argos/commun/securite/LimiteurDebitTest.java`), les forges simulées par `StubServer` et la synthèse simulée `SimulatedSyntheseIa` (`argos-server/src/test/java/io/argos/projectintel/ActiviteProjetsTest.java`).

## Décisions, alternatives et compromis

### D1 — La limite de débit est une exigence distincte, PIN-08

- **Statut** : [DÉCISION] pour la valeur (porteur du projet, 2026-12-24) ; [PROPOSITION] pour le choix de l'exigence porteuse.
- **Choix** : PIN-08 porte la limite et ses scénarios de borne ; l'énoncé de PIN-06 n'est pas modifié.
- **Justification** : la limite a son propre refus observable (429) ; l'ajouter à PIN-06, déjà non atomique, l'alourdirait encore. INV-16 suit le même découpage pour les imports d'inventaire. PIN-08 ne contredit pas PIN-06 : « permettre de lancer » reste vrai dans la limite du débit, et PIN-08 cite PIN-06 dans sa Source.
- **Alternatives écartées** : compléter l'énoncé de PIN-06 — exigence à trois comportements ; étendre INV-16 — autre capacité, autre compteur.
- **Compromis** : la collecte immédiate se lit dans trois exigences (PIN-06, PIN-07, PIN-08) ; DF-PIN-2 les réunit.
- **ADR** : non : décision locale.

### D2 — La conservation de 13 mois est inscrite, PIN-09

- **Statut** : [DÉCISION] pour la durée (porteur du projet, 2026-11-16, Q-2) ; [PROPOSITION] pour la formulation de la borne.
- **Choix** : PIN-09 écrit la borne telle que le code l'applique : un compteur daté de 13 mois exactement est conservé, celui de la veille est supprimé.
- **Justification** : la décision existe et le test de borne aussi (`projectintel/ActiviteProjetsTest#purgeDeLHistoriqueAuDelaDeTreizeMois`) ; seule l'exigence manquait.
- **Alternatives écartées** : rattacher la durée à EXP-26 — cette exigence énumère les versions d'avis, les alertes et les impacts résolus, pas l'activité.
- **Compromis** : la durée figure dans PIN-09 et dans la propriété `argos.activite.conservation-mois` ; les scénarios nomment le réglage.
- **ADR** : non.

### D3 — Les refus existants deviennent des scénarios, sans toucher aux énoncés

- **Statut** : [PROPOSITION].
- **Choix** : PIN-01, PIN-04 et PIN-06 sont recopiées entières ; seuls des scénarios s'y ajoutent.
- **Justification** : l'énoncé d'une exigence ne change que sur décision du porteur ; les comportements ajoutés sont déjà dans le code.
- **Alternatives écartées** : écrire la borne de 397 jours dans l'énoncé de PIN-01 — réécriture sans décision (Q-5).
- **Compromis** : PIN-01-S3 et PIN-01-S4 portent une borne que l'énoncé ne nomme pas.
- **ADR** : non.

### D4 — La limite des synthèses est une exigence distincte, PIN-10

- **Statut** : [DÉCISION] pour la valeur (porteur du projet, 2026-12-24) ; [PROPOSITION] pour le choix de l'exigence porteuse.
- **Choix** : PIN-10 porte la limite de 10 synthèses par minute et par compte, sur le modèle de PIN-08 ; l'énoncé de PIN-04 n'est pas modifié.
- **Justification** : la limite a son propre refus observable (429) et son propre compteur ; PIN-04 porte la mention de l'IA et le fondement de la synthèse, pas son débit.
- **Alternatives écartées** : étendre PIN-08 aux synthèses — deux compteurs et deux valeurs dans un énoncé ; compléter PIN-04 — exigence à trois comportements.
- **Compromis** : le débit de l'activité se lit dans deux exigences (PIN-08, PIN-10) ; PIN-10-S7 fixe que leurs compteurs sont distincts.
- **ADR** : non : décision locale.

### D5 — La reprise horaire est inscrite telle que le code la fait, PIN-11

- **Statut** : [DÉCISION] (porteur du projet, 2026-12-24).
- **Choix** : PIN-11 écrit que le projet en panne reste échu, sans état `ECHEC` ni échéance reportée, et que le passage suivant le reprend ; ses scénarios distinguent l'erreur imprévue, relancée à la fin du passage (arc42 §8.5), de la panne d'accès aux données, qui ne l'est pas.
- **Justification** : l'état ne peut pas être écrit quand la base est en panne, et la cadence d'une heure égale le délai après un échec de forge.
- **Alternatives écartées** : exiger l'écriture de l'état `ECHEC` — impossible pendant une panne de la base, et changement de code ; ajouter le cas à PIN-05 — exigence déjà non atomique (Q-4).
- **Compromis** : pendant la panne, la fraîcheur affichée du projet ne dit pas que sa collecte échoue ; seul le journal du serveur le dit.
- **ADR** : non.

## Risques

- Un test de débit instable si la minute s'écoule pendant le test (PIN-08-S1 à S4, S6, S7) → n'envoyer que sept requêtes légères par cas, sur des projets sans dépôt quand l'issue n'importe pas.
- PIN-08-S5 ne peut pas être prouvé par l'API sans attendre une minute : le limiteur de la route lit l'horloge de la JVM → preuve au niveau unitaire, par l'horloge remplaçable du limiteur.
- Un test du débit qui relève la limite du profil de test pour toute la classe → profil de test dédié, pour ne pas ralentir ni faire échouer les autres classes ; même parade pour le débit des synthèses (PIN-10).
- PIN-11-S3 demande une panne d'accès aux données propre à un projet → doublure qui lève `ErreurBase` à la lecture du dépôt, sur le modèle de la doublure de `ActiviteProjetsTest#projetEnErreurImprevueNInterromptPasLePassage`, sans arrêter la base de test.

## Écarts code / tests / specs / documentation

| Écart | Sources comparées | Traitement |
|---|---|---|
| Reprise horaire de la collecte planifiée : état inchangé, reprise et panne d'accès aux données non testés | `argos-server/src/main/java/io/argos/projectintel/CollecteActivite.java:177-201` ; `argos-server/src/test/java/io/argos/projectintel/ActiviteProjetsTest.java:136-167` ; PIN-11 | tâches 2.14 à 2.16 |
| Limite de 10 synthèses par minute, sans test | `argos-server/src/main/java/io/argos/api/ActiviteResource.java:66-67` et `107` ; `argos-server/src/main/resources/application.properties:405` ; PIN-10 | tâches 2.10 à 2.13 |
| Une propriété pour deux compteurs | `argos-server/src/main/java/io/argos/api/ActiviteResource.java:69` ; `argos-server/src/main/java/io/argos/api/InventoryResource.java:97` ; INV-16 | réglage commun gardé (Q-3) ; PIN-08-S7 |
| Borne de 397 jours indépendante de `argos.activite.conservation-mois` | `argos-server/src/main/java/io/argos/projectintel/ActiviteQueries.java:37` ; `argos-server/src/main/java/io/argos/projectintel/PurgeActivite.java:36` | valeur voulue (Q-5) ; à consigner dans la fiche (tâche 3.1) |
| La fiche dit la limite de collecte « portée par aucune exigence » | fiche, DF-PIN-2 et « Écarts constatés » ; PIN-08 | tâches 3.1 et 3.2 |
| Aucun test n'atteint la limite de débit | `argos-server/src/main/resources/application.properties:409` | tâches 2.1 à 2.6 |

## Stratégie de vérification

Niveau « intégration » : application démarrée et base réelle, comme `argos-server/src/test/java/io/argos/projectintel/CollecteImmediateTest.java` et `argos-server/src/test/java/io/argos/chain/BornesImportsTest.java`, qui portent déjà des preuves de même nature (rôles réels, refus journalisés, débit réduit par profil). Niveau « unitaire » pour la fenêtre glissante.

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| PIN-01-S2 | intégration | assertions présentes dans `projectintel/ActiviteProjetsTest#cloisonnementSousArgosAppEtRefusJournalise` ; à extraire | à renommer |
| PIN-01-S3, PIN-01-S4 | intégration | méthodes à écrire dans `ActiviteProjetsTest` ; seule la valeur 400 est testée aujourd'hui | à écrire |
| PIN-04-S2 à PIN-04-S5 | intégration | assertions présentes dans `projectintel/ActiviteProjetsTest#pin04S1SyntheseMarqueeEtFondeeSurLesIndicateurs` ; à extraire | à renommer |
| PIN-04-S6 | intégration | assertion 404 présente dans `cloisonnementSousArgosAppEtRefusJournalise` ; à extraire et compléter (aucun appel au modèle) | à renommer et compléter |
| PIN-06-S4, PIN-06-S5 | intégration | méthodes à écrire dans `CollecteImmediateTest` ; le traitement est prouvé hors route par `ActiviteProjetsTest#pin05S1QuotaEpuiseCollecteReporteeEtAgeAffiche` et `#echecDeForgeSansJetonDansLeMotifEtCollecteIdempotente` | à écrire |
| PIN-06-S6 | intégration | méthode à écrire dans `CollecteImmediateTest` | à écrire |
| PIN-08-S1 à S4, S6, S7 | intégration | classe de test à écrire, profil au débit de 6 | à écrire |
| PIN-08-S5 | unitaire | `commun/securite/LimiteurDebitTest#fenetreGlissante` (60,001 s) ; cas à 60 s exactement et à 59,999 s à ajouter | à compléter |
| PIN-09-S1 à PIN-09-S4 | intégration et unitaire | `projectintel/ActiviteProjetsTest#purgeDeLHistoriqueAuDelaDeTreizeMois`, `projectintel/PurgeActiviteTest#conservationDeTreizeMoisJusquAMinuitDuJourLimiteAParis` ; à renommer | à renommer |
| PIN-10-S1 à S4, S6, S7 | intégration | classe de test à écrire, profil au débit de 10 | à écrire |
| PIN-10-S5 | unitaire | cas à ajouter à `commun/securite/LimiteurDebitTest`, limite de 10 | à écrire |
| PIN-11-S1 | intégration | `projectintel/ActiviteProjetsTest#projetEnErreurImprevueNInterromptPasLePassage` ; à compléter (état de collecte et échéance inchangés) | à renommer et compléter |
| PIN-11-S2, PIN-11-S3 | intégration | méthodes à écrire dans `ActiviteProjetsTest` | à écrire |

## Documentation durable impactée

- [/docs/specifications/activite-projets.md](/docs/specifications/activite-projets.md) : en-tête (changement cité), règles métier (PIN-08 à PIN-11), droits d'accès, explication de DF-PIN-3 (PIN-11), explication de DF-PIN-2, écarts constatés, critères d'acceptation, traçabilité.
- [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de la capacité et inventaire OpenSpec.
- Aucune vue dessinée : rien à reporter vers une fiche ni vers arc42.

## Questions ouvertes

Aucune : Q-1 à Q-6 de la proposition sont répondues (2026-12-24).
