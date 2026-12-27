# Conception : inscrire les limites et les refus de la veille web

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il inscrit dans la spec `veille-rss-web` des comportements que le code applique déjà, et prévoit des tests. Ce document porte les preuves `chemin:ligne` de chaque exigence et la stratégie de vérification ; les autres sections du gabarit sont sans objet.

## Contexte technique

Tous les faits ci-dessous sont [EXISTANT], lus dans le worktree le 2026-12-24 et relus le 2026-12-27. Les tests ciblés ont été exécutés le 2026-12-27 (tâche 5.4). La motivation est dans `proposal.md`.

| Sujet | Comportement du code | Preuve |
|---|---|---|
| Limite de sources personnelles, valeur | `argos.veille-web.sources-personnelles-max`, 50 par défaut dans le code et dans la configuration livrée | `argos-server/src/main/java/io/argos/signal/web/SourcesWeb.java:95-96` ; `argos-server/src/main/resources/application.properties:200` |
| Limite, comparaison | l'ajout est refusé si le nombre de sources personnelles du compte est supérieur ou égal à la limite : avec 49 il est admis, avec 50 il est refusé | `argos-server/src/main/java/io/argos/signal/web/SourcesWeb.java:229-234` et `241-245` |
| Limite, ordre | contrôle fait pour la seule portée `PERSONNELLE`, après la validation de la demande et avant la normalisation de l'adresse et toute récupération ; refait à l'insertion sous un verrou consultatif du compte | `argos-server/src/main/java/io/argos/signal/web/SourcesWeb.java:110-118` et `166-174` |
| Limite, refus | `RegleViolee` de code `LIMITE_SOURCES`, rendue en 409 | `argos-server/src/main/java/io/argos/signal/web/SourcesWeb.java:236-239` ; `argos-server/src/main/java/io/argos/api/GestionErreurs.java:70-71` |
| Adresse déjà suivie | index unique sur le couple (espace ou propriétaire, adresse) ; la violation devient `RegleViolee` `SOURCE_EXISTANTE` (409), à l'insertion, donc après la récupération de l'adresse | `argos-server/src/main/resources/db/migration/V10__veille_rss_web.sql:30` ; `argos-server/src/main/java/io/argos/signal/web/SourcesWeb.java:175-188` |
| Forme canonique | schéma et hôte en minuscules, port par défaut retiré, chemin vide remplacé par `/`, fragment retiré ; chemin et paramètres conservés | `argos-server/src/main/java/io/argos/signal/web/Deduplication.java:44-57` ; `argos-server/src/main/java/io/argos/signal/web/SourcesWeb.java:280-282` |
| Limite de débit, valeur et portée | `argos.veille-web.debit.requetes-par-minute`, 10 ; un seul compteur par compte pour l'ajout, la collecte à la demande et le résumé IA, compté avant tout autre contrôle que l'authentification | `argos-server/src/main/java/io/argos/api/VeilleWebResource.java:103-112`, `130-131`, `187-188`, `248-249` ; `argos-server/src/main/resources/application.properties:231` |
| Limite de débit, comparaison | fenêtre glissante d'une minute ; un appel daté d'une minute ou plus sort de la fenêtre ; l'appel est refusé si la fenêtre en compte déjà 10 ou plus, et seul un appel admis est compté | `argos-server/src/main/java/io/argos/commun/securite/LimiteurDebit.java:62-79` |
| Limite de débit, refus | 429 `LIMITE_DEBIT`, en-tête `Retry-After: 60`, ligne au journal des refus | `argos-server/src/main/java/io/argos/api/GestionErreurs.java:86-93` |
| Taille et profondeur d'un flux | refus quand le compteur d'éléments `item` ou `entry` dépasse la borne, ou quand la profondeur dépasse la borne : 10 000 et 512 sont admis, 10 001 et 513 refusés | `argos-server/src/main/java/io/argos/ingestion/web/BornesFlux.java:93-98` ; `argos-server/src/main/resources/application.properties:225-226` |
| Refus d'un flux à l'ajout et à la collecte | à l'ajout, le motif du refus est le code d'un 400 ; à la collecte, la source passe `EN_ERREUR` avec ce motif | `argos-server/src/main/java/io/argos/signal/web/SourcesWeb.java:153-160` ; `argos-server/src/main/java/io/argos/signal/web/StockActualites.java:256-272` |
| Passage planifié, nombre | lecture d'au plus `sources-par-passage` identifiants de sources échues, triés par échéance puis identifiant | `argos-server/src/main/java/io/argos/signal/web/StockActualites.java:194-197` ; `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java:118-119` et `151` |
| Passage planifié, durée | avant chaque source, le passage s'arrête si l'instant courant n'est pas strictement antérieur au début plus 4 minutes : à 4 minutes exactes, la source n'est pas commencée | `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java:121-122` et `147-158` |
| Ports | port hors de la liste autorisée refusé avant la résolution du nom, avec le motif `ADRESSE_INTERDITE` | `argos-server/src/main/java/io/argos/ingestion/web/GardeAdresses.java:103-108` |
| Redirections | une redirection est suivie tant que le nombre de sauts déjà faits est inférieur à 5 ; la sixième réponse de redirection est refusée `TROP_DE_REDIRECTIONS` | `argos-server/src/main/java/io/argos/ingestion/web/RecuperateurWeb.java:150-162` |
| Délai | échéance commune à toute la récupération, 10 s, refus `DELAI_DEPASSE` | `argos-server/src/main/java/io/argos/ingestion/web/RecuperateurWeb.java:149` et `268-275` ; `argos-server/src/main/resources/application.properties:202` |
| Taille d'un contenu | refus quand la longueur lue dépasse la taille maximale : 8 388 608 octets sont admis, 8 388 609 refusés | `argos-server/src/main/java/io/argos/ingestion/web/RecuperateurWeb.java:237-271` ; `argos-server/src/main/resources/application.properties:205` |
| Thème | refus quand le nom, blancs de bord retirés, compte plus de 40 caractères (points de code) | `argos-server/src/main/java/io/argos/signal/web/NomsDeTheme.java:18` et `112-114` |
| Appelant hors de l'espace ou sans le rôle | ajout dans un espace : 404 pour un non-membre, 403 pour un membre non administrateur, après la limite de débit et avant toute récupération ; collecte : source invisible, 404 | `argos-server/src/main/java/io/argos/api/VeilleWebResource.java:129-135`, `186-190`, `257-264` et `277-283` |
| Page surveillée | le premier instantané sert de référence sans actualité ; une empreinte égale ne crée rien | `argos-server/src/main/java/io/argos/signal/web/StockActualites.java:214-239` |
| Certificat d'un autre nom | refus de motif `ERREUR_RESEAU`, aucune requête HTTP reçue | `ingestion/web/TransportEpingleTest#web07S5CertificatDUnAutreNomRefuse` |
| Éléments enregistrés | la lecture d'un flux, à l'ajout comme à la collecte, ne garde que ses `elements-max` (100) premiers éléments, dans l'ordre du flux ; un flux de 100 éléments ou moins est gardé entier ; les éléments écartés ne sont pas retenus | `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java:124-125`, `302` et `361` ; `argos-server/src/main/java/io/argos/signal/web/SourcesWeb.java:148` ; `argos-server/src/main/java/io/argos/ingestion/web/LecteurFlux.java:52-55` ; `argos-server/src/main/resources/application.properties:214` |
| Contenu externe | le contenu d'une actualité et l'extrait de son résumé sont rendus avec la nature `CITATION_EXTERNE` et `fiable = false` ; l'article piégé ne crée ni ne modifie aucun impact | `argos-server/src/main/java/io/argos/signal/web/ActualitesWeb.java:45-46` et `66-67` ; `chain/VeilleWebTest#web04S1ArticlePiegeCiteSansEffetSurLesImpacts` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| WEB-14 | Contexte technique (limite) ; D1 | DF-WEB-4 de la fiche (existant) |
| WEB-15 | Contexte technique (adresse déjà suivie, forme canonique) ; D2 | DF-WEB-4 de la fiche (existant) |
| WEB-16 | Contexte technique (limite de débit) ; D3 | DF-WEB-2 de la fiche (existant) |
| WEB-17, WEB-18 | Contexte technique (flux) | DF-WEB-1 et DF-WEB-3 de la fiche (existant) |
| WEB-19, WEB-20 | Contexte technique (passage planifié) ; D4 | DF-WEB-3 de la fiche (existant) |
| WEB-21 | Contexte technique (éléments enregistrés) ; D6 | aucun |
| WEB-04 | Contexte technique (contenu externe) ; D7 | aucun |
| WEB-01, WEB-02, WEB-05, WEB-06 | Contexte technique (appelant hors de l'espace, page surveillée) ; Sécurité et isolation | DF-WEB-4 de la fiche (existant) |
| WEB-03, WEB-07, WEB-10 | Contexte technique (ports, redirections, délai, taille, certificat) | DF-WEB-1 de la fiche (existant) |
| WEB-08 | Contexte technique (thème) | aucun |
| WEB-12 | D5 | DF-WEB-2 de la fiche (existant) |

## Vues du changement

Non applicable — aucun comportement exécutable ne change, donc aucune vue nouvelle n'est à dessiner. Les vues en vigueur de la [fiche](/docs/specifications/veille-rss-web.md) couvrent déjà les exigences du delta, et en dessiner une seconde version serait une copie concurrente :

| Vue exigée par les règles | Fait qui la rend sans objet |
|---|---|
| Composants | aucune partie ni dépendance ne change |
| Séquence nominale et refus | DF-WEB-2 montre déjà l'ordre d'une demande (limite de débit, borne du compte, places) et ses refus ; DF-WEB-1 l'acceptation d'une adresse |
| Activité ou décision | DF-WEB-1 montre déjà la décision d'acceptation ; les refus `LIMITE_SOURCES` et `SOURCE_EXISTANTE` s'y ajoutent en une phrase d'explication (tâche 3.1), sans embranchement nouveau à dessiner |
| Domaine | DF-WEB-4 porte déjà l'invariant d'unicité de l'adresse ; aucun type, port ni record public ne change |
| États | DF-WEB-3 montre déjà le passage `EN_ERREUR` d'une collecte refusée et les issues qui laissent la source échue |
| Persistance, paquets, cas d'utilisation, déploiement, contexte externe | ni table, ni dépendance entre modules, ni acteur, route ou outil, ni conteneur, ni système externe ne change |

## Objectifs et non-objectifs

**Objectifs :**
- écrire les limites et les refus tels que le code les applique, avec leur preuve ;
- donner à chaque scénario nouveau un test qui le nomme.

**Non-objectifs :**
- modifier le code de production ou une valeur de configuration ;
- changer le texte d'une exigence existante hors des deux décisions du porteur (WEB-04 reformulée, WEB-08 complétée) et de la ligne Source de WEB-05 ;
- scinder WEB-03, WEB-09 ou WEB-11.

## Composants impactés, responsabilités et frontières

Non applicable — aucun composant n'est modifié ; `signal.web`, `ingestion.web` et la couche `api` sont seulement décrits.

## Modèle de domaine et invariants

Non applicable — le modèle ne change pas. L'invariant « une adresse canonique par espace ou par propriétaire » du tableau de DF-WEB-4 devient observable par WEB-15.

## Traitements et interactions

Non applicable — voir DF-WEB-2 de la fiche.

## Règles de décision

Non applicable — voir DF-WEB-1 de la fiche.

## Acteurs et cas d'utilisation

Non applicable — aucun acteur, écran, route ni outil nouveau.

## États et transitions

Non applicable — voir DF-WEB-3 de la fiche ; aucun état ni transition n'est ajouté ou retiré.

## Contrats d'interface

Aucun changement. Les réponses décrites sont déjà dans le contrat (`argos-ui/src/api/openapi.json`) : 400, 403, 404, 409, 429 et 503 de `POST /api/v1/veille-web/sources`, 404, 409, 429 et 503 de `POST /api/v1/veille-web/sources/{id}/collectes`, 429 de `POST /api/v1/veille-web/actualites/{id}/resume-ia`.

## Persistance et intégrité

Non applicable — aucune table, colonne ni contrainte ne change. WEB-15 décrit l'index unique `source_web_adresse_uk` de la migration V10.

## Transactions, concurrence et idempotence

Aucun changement. La limite de WEB-14 est vérifiée deux fois : avant la récupération, puis dans la transaction d'insertion sous un verrou consultatif propre au compte, pour que deux ajouts simultanés ne dépassent pas la limite. Deux ajouts simultanés d'un même compte sont par ailleurs exclus par WEB-09 (`ANALYSE_EN_COURS`) : aucun scénario de concurrence n'est ajouté à WEB-14.

## Sécurité et isolation

Aucun changement. Les scénarios WEB-01-S3, WEB-01-S4 et WEB-02-S4 fixent l'ordre existant : l'appartenance et le rôle sont contrôlés avant toute requête sortante, de sorte qu'un appelant sans droit ne fait émettre aucune requête par le serveur. WEB-14-S4, WEB-15-S3 et WEB-16-S5 fixent que les limites sont propres à un compte ou à un espace et ne révèlent rien d'un autre. La garde SSRF (WEB-03) reste appliquée avant ces limites pour le port et l'adresse (WEB-03-S3), sauf `LIMITE_SOURCES`, vérifiée avant elle.

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable — le refus `LIMITE_DEBIT` est déjà inscrit au journal des refus ; `LIMITE_SOURCES` et `SOURCE_EXISTANTE` sont des refus de règle, non journalisés comme refus d'accès.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Non applicable — aucun déploiement. Retour arrière : retirer le delta avant archivage.

## Déploiement et systèmes externes

Non applicable.

## Recherche dans l'existant

Non applicable — le changement n'écrit aucun mécanisme. Pour les tests, le socle fournit déjà ce qu'il faut : `argos-server/src/test/java/io/argos/testsupport/StubServer.java` (requêtes reçues par le serveur simulé, pour prouver l'absence de requête sortante), l'horloge remplaçable de `LimiteurDebit` (constructeur à horloge, `argos-server/src/test/java/io/argos/commun/securite/LimiteurDebitTest.java`), l'horloge qui avance de `argos-server/src/test/java/io/argos/signal/web/CollecteWebTest.java` pour la durée d'un passage, et le transport simulé de `argos-server/src/test/java/io/argos/ingestion/web/RecuperateurWebTest.java` pour les redirections et la taille.

## Décisions, alternatives et compromis

### D1 — WEB-14 est une exigence validée, à la valeur du code

- **Statut** : [DÉCISION] (porteur du projet, 2026-12-24).
- **Choix** : WEB-14 porte le statut [EXIGENCE] et la valeur 50 ; ses scénarios de borne sont « 49 puis un ajout admis » et « 50 puis un ajout refusé ».
- **Justification** : le code refuse quand le nombre est supérieur ou égal à 50 ; la cinquantième source est donc la dernière admise.
- **Alternatives écartées** : écrire la limite dans WEB-01 — son texte changerait sans que la décision le demande, et WEB-01 porterait deux comportements.
- **Compromis** : la valeur figure dans l'exigence alors qu'elle est paramétrable ; le scénario WEB-14-S1 cite la propriété.
- **ADR** : non : décision locale.

### D2 — WEB-15 n'exige pas l'absence de requête sortante

- **Statut** : [PROPOSITION].
- **Choix** : WEB-15 exige le refus 409 et l'absence de source créée, pas l'absence de requête vers l'adresse.
- **Justification** : le refus vient de l'index unique, après la récupération ; l'exiger sans requête décrirait un comportement que le code n'a pas.
- **Alternatives écartées** : exiger un contrôle avant la récupération — changement de code, hors de ce changement.
- **Compromis** : une adresse déjà suivie consomme une récupération et une demande de la limite de débit.
- **ADR** : non.

### D3 — WEB-16 porte la limite de débit de la capacité, résumé IA compris

- **Statut** : [DÉCISION] pour la valeur (porteur du projet, 2026-12-24) ; [PROPOSITION] pour le choix de l'exigence porteuse.
- **Choix** : une exigence de `veille-rss-web` pour le compteur commun aux trois routes.
- **Justification** : le compteur est celui de `VeilleWebResource` ; il s'applique avant tout appel à la passerelle IA. Les quotas de la passerelle (IAG-19, changement `inscrire-quotas-et-refus-de-la-passerelle-ia`) sont une autre borne, appliquée ensuite.
- **Alternatives écartées** : laisser le résumé IA hors de WEB-16 — le compteur est commun, et un scénario qui l'ignore serait faux.
- **Compromis** : deux capacités décrivent une borne de la même route ; chacune renvoie à l'autre.
- **ADR** : non.

### D4 — Deux exigences pour les bornes d'un passage

- **Statut** : [DÉCISION] pour les valeurs (porteur du projet, 2026-12-24) ; [PROPOSITION] pour le découpage.
- **Choix** : WEB-19 (nombre) et WEB-20 (durée).
- **Justification** : deux bornes, deux refus observables distincts, chacune avec ses scénarios à la valeur exacte.
- **Alternatives écartées** : une seule exigence — non atomique.
- **Compromis** : aucun.
- **ADR** : non.

### D5 — Scénarios à plusieurs cas : le titre reste, les autres cas reçoivent un identifiant

- **Statut** : [PROPOSITION].
- **Choix** : WEB-07-S4 et WEB-12-S4 gardent leur titre et leur premier cas ; WEB-07-S5, WEB-12-S8 et WEB-12-S9 portent les autres.
- **Justification** : un MODIFIED garde le nom de chaque scénario ; les tests existent par cas (`web12S4ContenuRenduApresUnSucces`, `web12S8ContenuRenduApresUnRefusDeRecuperation`, `web12S9ContenuRenduFauteDePlaceDAnalyse`).
- **Alternatives écartées** : renommer WEB-12-S4 — retrait puis ajout, et les références de la fiche et des archives deviendraient fausses.
- **Compromis** : le titre « Contenu rendu quelle que soit l'issue » de WEB-12-S4 ne décrit plus que le succès.
- **ADR** : non.

### D6 — WEB-21 porte la borne des éléments enregistrés, distincte de WEB-17

- **Statut** : [DÉCISION] pour la valeur (porteur du projet, 2026-12-24) ; [PROPOSITION] pour le choix de l'exigence porteuse.
- **Choix** : une exigence nouvelle pour les 100 éléments enregistrés par flux et par collecte, avec ses scénarios à 100 et à 101.
- **Justification** : WEB-17 refuse un flux de plus de 10 000 éléments ; WEB-21 accepte un flux de 101 éléments et n'en enregistre que 100. Deux bornes, deux résultats observables.
- **Alternatives écartées** : compléter WEB-17 — deux comportements dans un énoncé, l'un de refus, l'autre non ; compléter WEB-01 — son texte changerait sans que la décision le demande.
- **Compromis** : un article placé au-delà du centième rang d'un flux n'est enregistré que s'il remonte parmi les 100 premiers à une collecte suivante.
- **ADR** : non : décision locale.

### D7 — WEB-04 énonce ce que la restitution montre

- **Statut** : [DÉCISION] (porteur du projet, 2026-12-24).
- **Choix** : l'énoncé de WEB-04 porte trois faits observables : contenu en texte brut, nature `CITATION_EXTERNE` et `fiable = false` sur le contenu et sur l'extrait du résumé, aucun impact créé ni modifié par une consigne du contenu. WEB-04-S1 garde son titre.
- **Justification** : ce sont les assertions du test existant (`chain/VeilleWebTest#web04S1ArticlePiegeCiteSansEffetSurLesImpacts`) et la ligne « Actualité » de la fiche ; « ne pas interpréter comme une instruction » n'a pas de scénario d'échec.
- **Alternatives écartées** : garder la phrase sur la passerelle IA — le comportement d'un modèle face à la consigne n'est pas vérifiable (fiche, « Interprétations ») et le balisage du contenu transmis relève d'IAG-02.
- **Compromis** : WEB-04 ne dit rien du résumé produit par l'IA ; `passerelle-ia` le porte.
- **ADR** : non.

## Risques et parades

| Risque | Parade |
|---|---|
| Un test écrit pour un scénario échoue : le code ne fait pas ce que la lecture a conclu | l'écart est consigné dans la fiche (« Écarts constatés ») ; ni l'exigence ni le test ne sont adaptés |
| Le test de WEB-21 à la borne demande un flux de 101 articles et une lecture de 100 actualités | flux produit par le test, comme les 150 éléments de `signal/web/CollecteWebTest#lectureDUnFluxNeGardeQueSesPremiersElements` ; actualités comptées en base |

## Stratégie de vérification

Chaque scénario nouveau a une tâche de test dans `tasks.md`. Les tests d'API (`chain/VeilleWebTest`, `chain/LimiteDebitVeilleWebTest`) portent les limites et l'isolation ; les tests unitaires (`ingestion/web`, `signal/web`) portent les bornes exactes. Une assertion « aucune requête envoyée » s'apparie à un ajout admis du même montage, qui prouve que le serveur simulé reçoit bien les requêtes.

## Questions ouvertes

Aucune : Q-1 à Q-7 de la proposition sont répondues (2026-12-24).
