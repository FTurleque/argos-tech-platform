# État des constats au 2026-12-05

Vérification de chaque constat des audits précédents ([17/11](../2026-11-17/README.md), [20/11](../2026-11-20/README.md), [21/11](../2026-11-21/README.md), [28/11](../2026-11-28/README.md), [30/11](../2026-11-30/README.md), [02/12](../2026-12-02/README.md), [03/12](../2026-12-03/README.md)) dans le code à `origin/main` à 5be2c83 (PR #145). Le suivi tenu par le mainteneur dans OpenSpec (tâches citant les identifiants AUD-*) a été confronté au code : un constat n'est fermé que si la preuve d'origine a disparu, que la correction est complète et, autant que possible, protégée par un test.

| Statut | au 03/12 | au 05/12 |
|---|---|---|
| Fermé | 40 | 41 |
| Fermé avec réserve | 96 | 98 |
| Partiel | 6 | 6 |
| Ouvert | 29 | 26 |
| Décision documentée | 3 | 3 |
| Info | 65 | 65 |

Plus 10 constats nouveaux au 05/12 (delta adc2ca0..5be2c83).

| ID | Sévérité | Statut 03/12 → 05/12 | Dernier verdict |
|---|---|---|---|
| AUD-ARC-02 | Élevée | Fermé | L'IHM embarquée se charge sans jeton et ouvre sa session ; le comportement est maintenant protégé par un test serveur et par l'E2E sur l'image. |
| AUD-ARC-04 | Moyenne | Fermé | Accord avec le suivi (tâche 3.1 cochée) : le protocole RLS n'est plus écrit qu'à un endroit, les variantes partielles et la NullPointerException ont disparu, et un test de source empêche une nouvelle copie. |
| AUD-ARC-22 | Moyenne | Fermé | Les liens visent des routes existantes, servies sous / (chemin public) : la page se charge puis ouvre la session. Concordance serveur/IHM testée des deux côtés. |
| AUD-QUA-26 | Moyenne | Fermé | Une seule capture d'IllegalStateException subsiste (bibliothèque Rome), inscrite dans une liste fermée vérifiée par ArchUnit (44 sites au 30/11). Les traductions du domaine sont conditionnelles et relancent sinon. |
| AUD-PER-03 | Moyenne | Fermé | Le N+1 a disparu : verrou, rattachement, lecture des existants, upsert, réouverture et résolution sont chacun une instruction par lot. Un test d'intégration compare le nombre d'instructions pour 2 et 20 signaux. |
| AUD-PER-25 | Moyenne | Fermé | Un impact inchangé n'est plus réécrit et garde son updated_at ; testé. |
| AUD-ARC-11 | Faible | Fermé | Fermé : la recherche plein texte réside dans le module signal, comme l'annonce son package-info. |
| AUD-ARC-25 | Faible | Fermé | Les 21 modules de premier niveau ont un package-info et la phrase « Dépendances autorisées » de chacun est comparée à la table ALLOWED par un test dont les refus sont eux-mêmes testés. |
| AUD-QUA-19 | Faible | Fermé | Les six erreurs ont disparu et la vérification de types est un gate atteignable de la CI (job « outils », déclenché sur chaque pull request et push sur main, sans filtre de chemin). |
| AUD-SEC-04 | Faible | Fermé | Plus aucune adresse non vérifiée enregistrée ni utilisée ; le canal e-mail refuse un destinataire sans adresse. |
| AUD-SEC-09 | Faible | Fermé | Limites de débit en place avant tout travail, testées. |
| AUD-SEC-23 | Faible | Fermé | Corrigé et testé. |
| AUD-SEC-24 | Faible | Fermé | Plus de résolution par le PATH ni de shell: true dans la campagne. |
| AUD-SEC-36 | Faible | Fermé | Preuve d'origine disparue ; la disponibilité anonyme ne porte plus de donnée d'exploitation ; HEALTHCHECK de l'image et e2e lisent /q/health/ready, resté public. |
| AUD-TST-10 | Faible | Fermé | Corrigé : main.js et sa configuration de sécurité sont testés. |
| AUD-TST-25 | Faible | Fermé | Corrigé et testé. |
| AUD-TST-32 | Faible | Fermé | La suite serveur passe sur le poste Windows du mainteneur avec core.autocrlf=true : .gitattributes force LF sur les JSON, l'instantané OpenAPI est extrait en LF. |
| AUD-TST-38 | Faible | Ouvert → **Fermé** | Toutes les formes citées par le constat sont désormais relevées, chacune par un cas de test, et « --racine » sans fichier est refusé. |
| AUD-PER-05 | Faible | Fermé | Le radar travaille en un nombre fixe de requêtes par espace ; test dédié. |
| AUD-PER-10 | Faible | Fermé | Les listes d'exploitation (avis mis à l'écart, événements, échecs d'import) et les impacts d'un projet sont paginés en SQL. |
| AUD-PER-13 | Faible | Fermé | Plus de lecture d'échéance par projet ; les forges sont collectées en parallèle ; test dédié. |
| AUD-PER-19 | Faible | Fermé | Un import nocturne sans changement n'écrit plus et ne recorrèle plus ; tests dédiés. |
| AUD-PER-26 | Faible | Fermé | Un petit espace ne parcourt plus les impacts des autres espaces ; mesuré. |
| AUD-PER-29 | Faible | Fermé | Index redondants supprimés ; testé. |
| AUD-PER-32 | Faible | Fermé | Le traitement est rafraîchi pendant les téléchargements (index OSV ligne à ligne et copie bornée) et chaque transition exige l'état RUNNING ; le démarrage est refusé si le rafraîchissement est plus espacé que l'expiration. |
| AUD-DEP-19 | Faible | Fermé | Avis MIT (vue, vue-router) et OFL livrés dans l'image et l'installeur ; contrôle npm automatisé et testé. |
| AUD-DEP-22 | Faible | Fermé | Script testé et exécuté en CI. |
| AUD-DOC-33 | Moyenne | Fermé | Disponibilité publique et groupe « exploitation » protégé sont distingués. |
| AUD-DOC-01 | Faible | Fermé | Les listes de statuts et de questions ont laissé place à des renvois. |
| AUD-DOC-08 | Faible | Fermé | Les décisions d’ADR-0040 et ADR-0041 s’écrivent « Décision : option A ». |
| AUD-DOC-20 | Faible | Fermé | La campagne citée est celle du rapport lié. |
| AUD-DOC-23 | Faible | Fermé | Corrigé. |
| AUD-DOC-25 | Faible | Fermé | Chaque migration et chaque tâche planifiée a sa ligne, et la concordance est contrôlée en CI. |
| AUD-DOC-27 | Faible | Fermé | La référence désigne une méthode qui existe, et une référence à une méthode absente fait échouer le contrôle. |
| AUD-DOC-28 | Faible | Fermé | Les diagrammes des changements archivés sont contrôlés et rendus en CI, sans erreur. |
| AUD-DOC-29 | Faible | Fermé | Fermé : chaque chemin docs/audit/… cité par openspec/ et docs/ existe à f441c47, et le contrôle documentaire le vérifie. |
| AUD-DOC-31 | Faible | Fermé | Le registre annonce l’inventaire réel et cite chaque changement actif sur la ligne de sa capacité, sous contrôle automatique. |
| AUD-DOC-32 | Faible | Fermé | Plugins, catalogues, permissions, rapports et consigne rtk sont expliqués, et le dossier des rapports est ignoré par Git. |
| AUD-DOC-34 | Faible | Fermé | La procédure emploie la clé publique pour sauvegarder et la clé privée pour restaurer. |
| AUD-DOC-38 | Faible | Fermé | D-11 montre le volume argos-sync et le chiffrement age. |
| AUD-DOC-39 | Faible | Fermé | Les variables citées sont celles du script de mesure. |
| AUD-QUA-01 | Élevée | Fermé avec réserve | La preuve d'origine a disparu : le projet naît par l'API avec contrôle de rôle, l'import SBOM/manifestes/relance est exposé, et des tests d'intégration couvrent les parcours et les refus. |
| AUD-QUA-02 | Élevée | Fermé avec réserve | Correction réelle : un pg_dump en échec ou une archive incomplète font sortir le script en code 1 sans toucher aux sauvegardes existantes (essai reproduit avec un faux docker). La protection n'est vérifiée que par un essai manuel qui exige Docker, absent de la CI. |
| AUD-QUA-20 | Élevée | Fermé avec réserve | Un PURL mal encodé n'arrête plus la synchronisation : il est indexé par écosystème et nom, la source suivante est synchronisée, et des tests le démontrent ; les trois chaînes d'origine sont corrigées. |
| AUD-SEC-34 | Élevée | Fermé avec réserve | Correction réelle et fermée par défaut : avec un jeton, une liste vide n'admet aucun dépôt ; contrôle à la saisie (400) et dans chaque lecteur scm (fichiers, activité, demandes d'évolution), dépôts déjà rattachés compris. |
| AUD-SEC-40 | Élevée | Fermé avec réserve | Le hook lance le contrôle de nommage de sa propre copie et Git ne se lance plus que dans le dépôt du hook ; un test prouve que le script d’un dépôt étranger n’est pas exécuté. |
| AUD-TST-01 | Élevée | Fermé avec réserve | Corrigé : chaque gate déclaré appelle une commande réelle du dépôt ; les gates Node rejoués dans une copie d'audit passent tous ; le gate Maven n'est pas rejouable ici (Maven Central bloqué) et la protection de main n'est pas vérifiable. |
| AUD-DEP-01 | Élevée | Fermé avec réserve | Parité atteinte et gardée : 42 variables ${ARGOS_*} lues en %prod ou sans profil, 0 absente du service argos, 0 absente de .env.example ; le contrôle échoue sur toute régression (mutation vérifiée). |
| AUD-DEP-21 | Élevée | Fermé avec réserve | Image Docker corrigée : plus aucun émetteur figé dans le bundle ; desktop configurable et documenté, mais l'installeur publié par la CI reste figé sur localhost (AUD-DEP-29). |
| AUD-DEP-24 | Élevée | Fermé avec réserve | Même cause : l'essai qui prouve la sauvegarde et la restauration de la base keycloak s'interrompt avant son premier contrôle. La même perte de preuve touche les constats appuyés sur cet essai (AUD-QUA-02, AUD-SEC-07, EXP-01 à EXP-04 et EXP-20). |
| AUD-DEP-29 | Élevée | Fermé avec réserve | Preuve d'origine disparue : l'IHM du desktop appelle l'adresse résolue pour le poste, la même que la CSP ; le workflow contrôle l'absence d'adresse locale figée. |
| AUD-DEP-35 | Élevée | Fermé avec réserve | La preuve d'origine a disparu et les quatre points du critère de sortie sur la base sont tenus : majeure épinglée, procédure écrite (exercée par R-6c), refus de démarrage exercé en CI sur l'image réelle, Renovate bloqué sur les majeures. La CI exerce bien le script de garde, mais pas son câblage dans compose.yaml. |
| AUD-ARC-05 | Moyenne | Fermé avec réserve | Accord avec le suivi : le noyau implicite est devenu un module transverse déclaré, sans dépendance (règle NC-3 testée), et les exceptions au cas par cas ont disparu. |
| AUD-QUA-04 | Moyenne | Fermé avec réserve | Un seul modèle transactionnel (JTA déclaratif ou programmatique) ; plus aucune gestion manuelle de l'autocommit en production, et une règle d'architecture l'interdit. |
| AUD-QUA-17 | Moyenne | Fermé avec réserve | Les cinq éléments sont atteints en production ou supprimés, et une règle d'architecture empêche le retour d'une méthode publique atteinte seulement par les tests. |
| AUD-QUA-24 | Moyenne | Fermé avec réserve | Un signal en erreur persistante est reporté puis abandonné et ne reste plus en tête de file ; le comportement est testé. |
| AUD-QUA-25 | Moyenne | Fermé avec réserve | Les six boucles visées isolent puis relancent l'erreur imprévue, avec des tests nommés. Toutes les boucles par unité ont un test d'erreur imprévue sur les 17 méthodes @Scheduled ; une boucle voisine (purge de conservation) n'isole pas. |
| AUD-SEC-01 | Moyenne | Fermé avec réserve | Épinglage réel : plus aucune résolution par le client HTTP, à chaque saut ; tests de rebinding actifs. Le filtrage de sortie en hébergement en ligne reste non fait (Q-2, hors code). |
| AUD-SEC-03 | Moyenne | Fermé avec réserve | Rétention et bornage en place pour les trois journaux, testés. |
| AUD-SEC-05 | Moyenne | Fermé avec réserve | En-têtes posés sur l'IHM et l'API, testés. |
| AUD-SEC-22 | Moyenne | Fermé avec réserve | Un non-expert ne déclenche plus aucune requête vers la forge ; testé. |
| AUD-SEC-29 | Moyenne | Fermé avec réserve | Royaume livré durci et contrôlé en CI ; TLS « all » seulement par une étape manuelle documentée. |
| AUD-SEC-30 | Moyenne | Fermé avec réserve | Comptes distincts et non superutilisateurs, testés par RolesBaseTest. |
| AUD-SEC-33 | Moyenne | Fermé avec réserve | Le client n'installe plus rien : une release altérée n'est plus installée à l'insu de l'utilisateur ; aucune dépendance npm n'est exécutée dans le job qui détient contents: write et id-token: write ; l'attestation Sigstore se vérifie par gh attestation verify (documenté). |
| AUD-SEC-35 | Moyenne | Fermé avec réserve | Débit et volume bornés ; un dépassement rend REJECTED et conserve l'inventaire ; le lecteur refusé ne consomme pas le débit. |
| AUD-TST-05 | Moyenne | Fermé avec réserve | Corrigé : matrice exhaustive et fermée ; POST /ops/sources/{id}/synchronizations et PUT …/conditions-usage ont désormais leur refus 403 vérifié pour tous les rôles non exploitants. |
| AUD-PER-01 | Moyenne | Fermé avec réserve | Le lancement manuel ne retient plus le fil HTTP et l'amorçage OSV passe par l'archive ; les attentes de reprise dorment désormais sur le fil de fond (ou du planificateur), plus sur un fil de requête. |
| AUD-PER-04 | Moyenne | Fermé avec réserve | Plus de transaction ni de requête par membre ou par canal, plus d'envoi SMTP dans l'observateur ; test du nombre fixe de requêtes. |
| AUD-PER-06 | Moyenne | Fermé avec réserve | Les trois réserves du 21/11 sont levées : expressions indexées, réponse paginée, chemin des abonnements mesuré. Mesure versionnée : Ma veille p95 185,5 ms (cible 500 ms) sur un jeu avec abonnements PERSONAL et trois espaces. |
| AUD-PER-18 | Moyenne | Fermé avec réserve | Les opportunités sans date limite ne sont plus restituées indéfiniment, sont purgées et la liste est paginée. |
| AUD-PER-31 | Moyenne | Fermé avec réserve | Les trois exigences du critère de sortie (signaux sans CVE ignorés, ordre, limite de 5 requêtes par 30 s sans clé) sont tenues et testées. Le débit annoncé avec clé n'est en revanche pas atteignable avec les réglages livrés. |
| AUD-DEP-07 | Moyenne | Fermé avec réserve | Journaux structurés, métriques et santé métier présents et testés ; traçage distribué différé par décision. |
| AUD-DEP-25 | Moyenne | Fermé avec réserve | Plus de port 8088 dans le royaume livré : la configuration par défaut est cohérente. |
| AUD-DEP-30 | Moyenne | Fermé avec réserve | Gates présents et atteignables : checkout fetch-depth 0 rend origin/main disponible ; le refus d'une étiquette hors main est prouvé par une exécution réelle (run 46300483896 consigné dans tasks.md) ; publication sur needs: construction -> needs: verifications. |
| AUD-ARC-06 | Faible | Fermé avec réserve | Les lectures étrangères passent par un service du propriétaire ou une vue publiée, et un test refuse les lectures et écritures étrangères directes. |
| AUD-ARC-07 | Faible | Fermé avec réserve | La table reste fermée et la règle du module déclaré testée ; une autorisation, inventory vers workspace, ne sert toujours qu’à une lecture SQL. |
| AUD-ARC-09 | Faible | Fermé avec réserve | La chaîne radar sort de la requête HTTP : ReferentielEspace publie après la validation de sa transaction (requiringNew), RadarProjets et RappelsRadar observent en asynchrone ; la règle est écrite et protégée par un test. |
| AUD-ARC-10 | Faible | Fermé avec réserve | L'action (fabrique commune dans le module transverse) est faite et testée ; tous les clients lisent leurs réponses par LectureBornee. |
| AUD-ARC-12 | Faible | Fermé avec réserve | Les types de l'IHM sont vérifiés contre l'OpenAPI par test de contrat (aucun type généré), le cliché étant comparé au serveur. |
| AUD-ARC-14 | Faible | Fermé avec réserve | Les six ADR visés sont « Accepté » dans leur fichier et dans arc42 §9.1 ; les ADR fondateurs le sont aussi et 0004/0006 sont marqués remplacés. Seuls 0007 et 0012 restent « Proposé », sans code correspondant. |
| AUD-ARC-19 | Faible | Fermé avec réserve | Accord : l'événement sans observateur n'existe plus. |
| AUD-QUA-06 | Faible | Fermé avec réserve | Plus aucun prepareStatement/prepareCall/createStatement ni catch SQLException hors de commun (157 et 87 au 30/11), et les copies d'instant(ResultSet) ont disparu. Il reste des acquisitions de connexion non traduites et des troncatures ou conversions écrites en ligne. |
| AUD-QUA-08 | Faible | Fermé avec réserve | Les quatre preuves d'origine sont corrigées et une valeur inconnue lue en base lève une erreur explicite ; d'autres valeurs fermées de même nature restent des chaînes. |
| AUD-QUA-09 | Faible | Fermé avec réserve | Fermé avec réserve : une langue par concept dans les identifiants Java, vérifiée par le contrôle de nommage. |
| AUD-QUA-10 | Faible | Fermé avec réserve | Plus aucune lecture de l'heure système hors du paquet horloge, verrouillée par un test d'architecture ; les LocalDate.now() sans fuseau ont disparu. Un site contredit encore la règle Q-2 (« une règle qui compare une date en base à une valeur calculée en Java reçoit l'instant Java »). |
| AUD-QUA-11 | Faible | Fermé avec réserve | Plus aucun exécuteur statique ; chaque exécuteur appartient à un bean, est arrêté à la destruction et le motif d'attente est factorisé et testé. |
| AUD-QUA-18 | Faible | Fermé avec réserve | Fermé avec réserve : au plus 60 instructions par méthode et une complexité cyclomatique inférieure à 15 font échouer « mvn verify » (donc la CI). |
| AUD-QUA-23 | Faible | Fermé avec réserve | La cause est désormais passée comme Throwable : la pile est journalisée. |
| AUD-QUA-27 | Faible | Fermé avec réserve | Correction réelle : le mode strict complet passe sans aucune erreur ni contournement, et la CI l'exécute. |
| AUD-QUA-28 | Faible | Fermé avec réserve | Pour les tâches planifiées, la pile n'est journalisée qu'une fois, avec deux tests nommés. La clause générale du sprint (« une erreur n'est journalisée qu'une fois avec sa pile ») n'est pas tenue sur deux chemins de fond non planifiés. |
| AUD-QUA-29 | Faible | Fermé avec réserve | Les deux sites d'origine conservent la cause, avec des tests. Une traduction préexistante perd encore une IOException. |
| AUD-SEC-06 | Faible | Fermé avec réserve | Plus aucun repli « argos » : Compose refuse de démarrer sans mot de passe (vide compris). |
| AUD-SEC-07 | Faible | Fermé avec réserve | Plus aucun octet en clair dans le dossier des sauvegardes ; seule la clé publique vit sur le NAS ; la clé privée reste hors du NAS (guide) et n'est montée qu'en lecture seule, le temps de la restauration ; restauration vérifiée avant tout arrêt de service. |
| AUD-SEC-25 | Faible | Fermé avec réserve | Code non modifiable par l'utilisateur d'exécution, conteneurs durcis ; parité contrôlée en CI. |
| AUD-SEC-37 | Faible | Fermé avec réserve | Une matrice d'isolation sur objets réels couvre les opérations sur objet REST et les huit outils MCP, avec des tests de complétude. |
| AUD-TST-02 | Faible | Fermé avec réserve | Corrigé : seuil global bloquant et seuil par module en CI ; configuration conforme au guide Quarkus (agent + quarkus-jacoco sur le même fichier). |
| AUD-TST-03 | Faible | Fermé avec réserve | Pyramide redressée : 507 méthodes sur 1 018 (49,8 %) restent dans des classes exigeant Docker, contre 71 % au 21/11 ; la majorité tient de justesse (511 contre 507). |
| AUD-TST-04 | Faible | Fermé avec réserve | Corrigé : plus aucun module sans classe de test ; un module sous 85 % / 70 % fait échouer le job serveur. |
| AUD-TST-06 | Faible | Fermé avec réserve | Corrigé et protégé : plus aucun Thread.sleep dans argos-server/src/test, règle d'architecture avec exemple négatif. |
| AUD-TST-08 | Faible | Fermé avec réserve | Corrigé : nettoyage dérivé du schéma, exhaustivité testée. |
| AUD-TST-09 | Faible | Fermé avec réserve | Corrigé : client REST et 13 vues sur 13 testés en rendu. |
| AUD-TST-12 | Faible | Fermé avec réserve | Corrigé : le jar et l'image sont démarrés par des tests. |
| AUD-TST-19 | Faible | Fermé avec réserve | Corrigé : la CI teste sur le JDK de production et toujours après clean. |
| AUD-TST-20 | Faible | Fermé avec réserve | Corrigé dans la configuration : campagne automatisée à chaque pull request, plus de réutilisation silencieuse d'un serveur. |
| AUD-TST-23 | Faible | Fermé avec réserve | Corrigé dans le code : les trois écrans sont mesurés à chaque exécution du job e2e. |
| AUD-TST-26 | Faible | Fermé avec réserve | Corrigé : tsc --checkJs passe sans erreur et fait partie de npm run check (job desktop de la CI). |
| AUD-PER-02 | Faible | Fermé avec réserve | La corrélation ne s'exécute plus dans le fil d'ingestion : les observateurs de SignalChanged ne font que mettre en file. Prouvé par un test qui verrouille project_impact pendant la synchronisation. |
| AUD-PER-07 | Faible | Fermé avec réserve | La sélection est bornée (1 001 candidats), la pertinence n'est calculée que sur les 1 000 plus récents et le total est plafonné ; un test couvre les deux côtés du plafond. |
| AUD-PER-09 | Faible | Fermé avec réserve | Les index cités par le constat existent et un test vérifie leur présence. |
| AUD-PER-11 | Faible | Fermé avec réserve | Les réponses OSV et KEV ne sont plus lues sans plafond. |
| AUD-PER-12 | Faible | Fermé avec réserve | Les réglages demandés sont présents et la compression est testée. |
| AUD-PER-20 | Faible | Fermé avec réserve | L'insertion composant par composant a disparu. |
| AUD-PER-27 | Faible | Fermé avec réserve | La faille d'exclusion pendant l'attente est corrigée et testée. |
| AUD-PER-28 | Faible | Fermé avec réserve | Les réglages et le budget de connexions sont explicites. |
| AUD-PER-30 | Faible | Fermé avec réserve | La preuve d'origine a disparu : les archives ne vont plus dans le tmpfs compté dans mem_limit mais sur un volume disque, le tmpfs est borné, les restes d'un arrêt brutal sont supprimés, et trois tests le protègent. |
| AUD-PER-33 | Faible | Fermé avec réserve | Les trois listes visées sont paginées ou bornées : dettes d'un espace, GET /me/watch, et les impacts par projet lus par agrégat et LIMIT (plus de forProject sans page). |
| AUD-PER-34 | Faible | Fermé avec réserve | Chaque colonne filtrée par une purge est indexée et un test de plans le vérifie. |
| AUD-PER-35 | Faible | Fermé avec réserve | signal_version, alerte et les impacts résolus ont une rétention écrite et appliquée par la tâche quotidienne, avec tests. |
| AUD-PER-38 | Faible | Fermé avec réserve | Pour une SBOM et un package.json, le dépassement du plafond est refusé avant toute construction d'arbre, et un test à 10 001 composants suivis d'octets illisibles le prouve. L'action et le critère de sortie sont tenus. |
| AUD-DEP-05 | Faible | Fermé avec réserve | Veille automatisée en place et effective ; Playwright à jour ; Electron 45.4.1 alors que 45.5.0 (publiée le 24/11) est la seule mineure supportée ; aucun scan CVE des dépendances Maven. |
| AUD-DEP-08 | Faible | Fermé avec réserve | Tous les services ont un contrôle de santé et des journaux bornés ; aucune garde automatique n'empêche leur retrait. |
| AUD-DEP-20 | Faible | Fermé avec réserve | Garde atteignable sur chaque pull request et push sur main ; renommage détecté (D+A). |
| AUD-DEP-27 | Faible | Fermé avec réserve | Corrigé : variables obligatoires gardées, toutes les interpolations de compose.yaml décrites dans .env.example. |
| AUD-DEP-31 | Faible | Fermé avec réserve | La valeur par défaut ${ARGOS_KEYCLOAK_VERSION:-26.7.4} d'e2e/compose.image.yaml:17 est désormais captée par la même expression que compose.yaml:97-98 et .env.example:71. |
| AUD-DEP-32 | Faible | Fermé avec réserve | Preuve d'origine disparue ; aligné sur la CI et la publication. |
| AUD-DOC-02 | Moyenne | Fermé avec réserve | Corrigé : plus aucune mention de Claude API, FreshRSS, changedetection, IdP d'entreprise ni « lot 1 » dans §1-§3, §5, §7, §10, §11 ; un seul registre des risques, renvoyé par §11.1. |
| AUD-DOC-03 | Moyenne | Fermé avec réserve | Corrigé : les deux parcours imposent l'étape d'identité, la phrase « l'authentification n'est pas en place » a disparu, ARGOS_OIDC_URL et ARGOS_ADMIN_EMAIL figurent au tableau, la parité guide/configuration est gardée par un contrôle testé. |
| AUD-DOC-04 | Moyenne | Fermé avec réserve | Corrigé : le README du desktop existe et documente les quatre sources des deux adresses ; le guide ne présente plus l'adresse comme figée au build, ce qui concorde désormais avec le code (le client de l'API préfère l'adresse du pont). |
| AUD-DOC-30 | Moyenne | Fermé avec réserve | Les versions de PostgreSQL et la procédure de montée concordent avec compose.yaml. |
| AUD-DOC-05 | Faible | Fermé avec réserve | Corrigé : Node.js 22.18 (^22.18.0 // >=23.6.0), Docker présenté comme requis par quarkus:dev (Keycloak des Dev Services), paragraphe « Connexion en développement » (royaume de test, alice administratrice, mot de passe = identifiant), e2e décrit comme portail web, client desktop et serveur MCP. |
| AUD-DOC-06 | Faible | Fermé avec réserve | Corrigé : D-19 se rend, et le rendu est désormais un gate de CI atteignable. |
| AUD-DOC-10 | Faible | Fermé avec réserve | Corrigé : périmètre étendu (102 → 123 fichiers, argos-server/README.md et e2e/README.md compris), chemins cités vérifiés (essai : un chemin inexistant injecté dans docs/architecture/README.md est signalé « chemin cité introuvable »), gate de CI atteignable. |
| AUD-DOC-11 | Faible | Fermé avec réserve | Corrigé : plus d'exemple non rempli ni de renvoi à un fichier absent ; rôle d'Archgate documenté. |
| AUD-DOC-19 | Faible | Fermé avec réserve | Les en-têtes de fiches et arc42 §8.15 suivent les dossiers OpenSpec, sous contrôle RI-9 et RI-10. |
| AUD-DOC-24 | Faible | Fermé avec réserve | Corrigé : 44 ADR, statut identique dans le fichier, l'index et §9.1 ; ADR-0047 et ADR-0048 présents partout, « Accepté ». |
| AUD-DOC-26 | Faible | Partiel → **Fermé avec réserve** | Les 7 passages restants sont corrigés et un contrôle automatisé couvre désormais les versions recopiées (composants suivis, tags d'image, entrées des NOTICE). |
| AUD-DOC-35 | Faible | Partiel → **Fermé avec réserve** | Les 2 passages restants sont corrigés ; plus aucune mention « [PROPOSITION] — ADR-… » ne vise un ADR accepté dans docs/ et le README. |
| AUD-DOC-36 | Faible | Fermé avec réserve | arc42 §8.13 et §9.3 ne laissent plus ouvertes les questions visées. |
| AUD-DOC-37 | Faible | Fermé avec réserve | Les quatre passages d’arc42 §5 sont corrigés. |
| AUD-PER-37 | Faible | Partiel | Les avis sont paginés et comptés en base, mais les fiches réglementaires de « Ma veille » restent plafonnées à 200 et comptées après cette troncature. |
| AUD-DEP-03 | Faible | Partiel | Le reliquat reste entier : l'essai de restauration n'est lancé par aucun job et n'a pas été réparé depuis la garde de version (AUD-TST-34). Aucune citation du constat dans le suivi du mainteneur hors archives. |
| AUD-DEP-33 | Faible | Partiel | Les quatre mêmes changements restent actifs avec les six mêmes tâches non cochées, et la spec d'inventaire cite toujours INV-17 sans la contenir. |
| AUD-DEP-36 | Faible | Ouvert → **Partiel** | La compatibilité est désormais attestée sur Linux : dans une copie (npm ci du package-lock), « electron-builder --linux AppImage --publish never » réussit (rc=0, ARGOS-0.2.0.AppImage de 126 Mo) et passe par tar.extract de tar 8 (téléchargement et extraction de 7zip-linux-x64.tar.gz, app-builder-lib/out/util/electronGet.js:216-217). Reste à faire : aucun empaquetage en CI, cibles NSIS (Windows) et DMG non exercées, override toujours hors plage (dernière app-builder-lib publiée : tar ^7.5.7). |
| AUD-DOC-07 | Faible | Partiel | Le passage restant n'est pas corrigé (0 sur 1) : la fiche dit toujours la confrontation des stratégies en attente de la tâche 3.3, cochée, et se contredit avec sa ligne 84. |
| AUD-DOC-49 | Faible | Ouvert → **Partiel** | 1 passage sur 11 est corrigé en partie (le tableau du guide décrit désormais RI-7 à RI-10 ; il omet toujours les identifiants d'exigences cités, les matrices de traçabilité, les types Mermaid et l'interdiction PlantUML) ; les 10 autres et le reliquat .claude/README.md restent. |
| AUD-ARC-15 | Faible | Décision documentée | Les trois opérations d'administration restent sans client par décision écrite ; les autres points d'entrée du profil artiste ont un client. |
| AUD-DEP-06 | Faible | Décision documentée | Tient : décision H2 (tags sans empreinte) inchangée. Seuls postgres (18) et le défaut d'Ollama (0.40.19) changent. |
| AUD-DEP-15 | Faible | Décision documentée | Tient : client non signé assumé par ADR-0048 ; publication-desktop.yml inchangé ; version 0.2.0 étiquetée (desktop-v0.2.0 sur fec0f06). |
| AUD-QUA-38 | Élevée | Ouvert | Le défi PKCE dépend toujours de crypto.subtle sans repli ni message dédié, et le guide ouvre toujours le portail en HTTP depuis un autre poste. |
| AUD-QUA-31 | Moyenne | Ouvert | Mise en file toujours hors transaction et sans rattrapage, abandon après tentativesMax sur un simple WARN, report non gardé par demande_le. |
| AUD-QUA-39 | Moyenne | Ouvert | La réponse de get_regulatory_changes ne porte toujours aucun champ mentionIa : un résumé produit par le modèle est servi comme seulement validé. |
| AUD-TST-34 | Moyenne | Ouvert | L'essai copie toujours compose.yaml sans verifier-version-donnees.sh : postgres ne peut pas démarrer dans la pile jetable. |
| AUD-PER-39 | Moyenne | Ouvert | signal(current_version_id) n'est toujours pas indexé ; chaque suppression de version contrôle la clé étrangère par parcours de signal. |
| AUD-ARC-27 | Faible | Ouvert | Le module transverse execution porte toujours l'enregistrement métier des files de signaux. |
| AUD-QUA-32 | Faible | Ouvert | La boucle des règles ne capture toujours que ErreurBase : une erreur imprévue arrête les règles suivantes, contre EXP-24. |
| AUD-QUA-33 | Faible | Ouvert | Les trois boucles capturent toujours RuntimeException sans distinguer une panne de base d'une erreur imprévue ; R-19 a ajouté une capture dédiée devant, pas le classement. |
| AUD-QUA-34 | Faible | Ouvert | Les deux piles journalisées deux fois et la cause d'IOException perdue sont toujours en place. |
| AUD-QUA-35 | Faible | Ouvert | PaginationListe n'est toujours importé que par deux listes ; la recherche garde :disabled et le calcul des pages reste recopié. |
| AUD-QUA-40 | Faible | Ouvert | Les deux commentaires disent toujours l'import planifié désactivé dans la pile E2E. |
| AUD-TST-35 | Faible | Ouvert | Aucun job de la CI n'exécute les tests des hooks. |
| AUD-TST-36 | Faible | Ouvert | Ni l'écran d'intégrité ni les listes paginées du radar n'ont de parcours E2E ou de mesure d'accessibilité. |
| AUD-TST-37 | Faible | Ouvert | Seules les ancres chemin.java#méthode sont contrôlées ; Classe#méthode et paquet/Classe#méthode échappent toujours. |
| AUD-PER-40 | Faible | Ouvert | check_dependency lit toujours les signaux un par un, sans borne. |
| AUD-PER-41 | Faible | Ouvert | La liste des invitations rend toujours tout l'historique, sans page ni purge. |
| AUD-DEP-37 | Faible | Ouvert | Rien dans le dépôt n'indique la publication ; l'état des releases GitHub n'a pas pu être relu (accès à l'API GitHub refusé dans cette session). |
| AUD-DOC-41 | Moyenne | Ouvert | Aucun des 17 passages n'est corrigé à 5be2c83 : texte des lignes identique à adc2ca0, démentis toujours valables. |
| AUD-DOC-42 | Moyenne | Ouvert | Aucun des 9 passages n'est corrigé : arc42 §8.1 décrit toujours les traitements techniques sous le propriétaire et le retour arrière omet le déclencheur de V20 et la colonne de V19. |
| AUD-DOC-43 | Moyenne | Ouvert | Aucune des 7 procédures citées n'est corrigée. |
| AUD-DOC-44 | Moyenne | Ouvert | Aucun des 19 passages n'est corrigé ; le défaut de profils-veille:83 est même recopié dans la nouvelle ligne 40 (« stratégie sans implémentation » pour expert-metier, ajoutée par le delta), alors que regintel implémente le rapprochement. |
| AUD-DOC-46 | Moyenne | Ouvert | Aucun des 24 passages n'est corrigé. |
| AUD-DOC-47 | Moyenne | Ouvert | Aucun des 11 passages n'est corrigé, dont la mention IA par MCP (passerelle-ia.md:120). |
| AUD-DOC-45 | Faible | Ouvert | Aucun des 21 passages n'est corrigé. |
| AUD-DOC-48 | Faible | Ouvert | Aucun des 11 passages n'est corrigé ; la ligne WEB-03 de veille-rss-web a été prolongée par le delta (nouvelles preuves R-19, toutes existantes) mais cite toujours les deux méthodes absentes de VeilleWebTest. |
| AUD-DOC-50 | Faible | Ouvert | Aucun des 18 passages n'est corrigé. Cinq changements actifs nouveaux s'y ajoutent (neuf au total), dont l'un reproduit le même défaut (voir AUD-DOC-52). |
| AUD-ARC-01 | Info | Info | Graphe inter-modules toujours acyclique et conforme à ALLOWED : aucune arête de module ajoutée entre adc2ca0 et 5be2c83. |
| AUD-ARC-08 | Info | Info | Toujours aucun accès SQL dans api, mais une règle métier y entre (voir AUD-ARC-29). |
| AUD-ARC-13 | Info | Info | Couches de l'IHM tenues : les mises en page n'importent que leur dossier, MentionsObligatoires.vue et des polices ; contenu ne prend à mises-en-page que des types du contrat (modele). |
| AUD-ARC-18 | Info | Info | Tient : les 21 paquets de premier niveau sont dans ALLOWED et ont un package-info. |
| AUD-ARC-24 | Info | Info | Tient : les chemins publics sont /api/v1/system/info, /q/health/live, /q/health/ready et les quatre chemins statiques de l'IHM ; le reste exige une session ou le rôle administrateur. |
| AUD-ARC-26 | Info | Info | Tient et se renforce : les cinq garde-fous existent ; ProprieteTablesTest contrôle désormais les écritures et n'admet plus aucune lecture directe ; s'ajoutent AccesJdbcCommunTest, CapturesEtatIllegalTest et ConcordancePackageInfo. |
| AUD-ARC-28 | Info | Info | — |
| AUD-QUA-14 | Info | Info | Tient : aucun printStackTrace ni System.out/err, aucun marqueur TODO/FIXME réel, aucune capture large ajoutée. |
| AUD-QUA-15 | Info | Info | Tient : toute connexion ouverte est en try-with-resources ; le seul transfert de propriété est fermé par try/finally et AutoCloseable. |
| AUD-QUA-16 | Info | Info | vue-tsc sans erreur à 5be2c83. |
| AUD-QUA-30 | Info | Info | Tient : aucune cause nouvellement perdue, tests d'architecture renforcés, duplication stable, nommage sans violation. |
| AUD-QUA-36 | Info | Info | — |
| AUD-QUA-37 | Info | Info | La dépendance de CompositionVeille vers les types de la ressource s'est étendue à FaitsSource ; ElementVue est construit en positionnel à 19 arguments en cinq endroits. |
| AUD-SEC-10 | Info | Info | Tient : aucun secret réel dans les ajouts du delta ni de fichier de secret suivi ; la clé NVD est une variable vide. |
| AUD-SEC-11 | Info | Info | Toujours paramétrées : aucune concaténation de saisie. |
| AUD-SEC-12 | Info | Info | Tient : jeton OIDC exigé partout hors chemins publics inchangés. |
| AUD-SEC-13 | Info | Info | Autorisation conservée : les paquets et projets d'un avis ne viennent que des impacts des espaces dont l'appelant est membre ; les extraits de textes officiels ne sont lus que pour les fiches déjà restituées (données publiques). |
| AUD-SEC-14 | Info | Info | Garde SSRF et épinglage DNS conservés : une seule résolution contrôlée par saut, connexion à une IP de cette résolution (Host/SNI/vérification du certificat sur le nom), chaque redirection revérifiée et bornée en nombre et en longueur. |
| AUD-SEC-15 | Info | Info | XXE toujours neutralisé, désormais à deux niveaux : la pré-analyse SAX refuse le DOCTYPE (disallow-doctype-decl + FEATURE_SECURE_PROCESSING) et la construction ROME aussi, chacune testée. |
| AUD-SEC-16 | Info | Info | Tient : 8 outils, 8 appels gardés, lecture seule ; lectures par projet désormais bornées en base. |
| AUD-SEC-17 | Info | Info | Tient : la passerelle ne change que ses types d’erreur ; analyse de corrélation toujours désactivée par défaut. |
| AUD-SEC-18 | Info | Info | Isolation intacte : options de fenêtre inchangées dans fenetre.js, preload/canaux/ui-protocol non modifiés ; la seconde instance quitte sans lire les réglages ni créer de canaux IPC. Les références de ligne de la preuve ont bougé. |
| AUD-SEC-19 | Info | Info | Toujours aucun rendu HTML : extrait, paquets, versions, correctif, précision et action sont interpolés ({{ }}) ; aucun lien n'est tiré du Markdown ; seuls les liens de source passent par urlSure (http/https). Côté serveur, TexteSansBalisage réduit le CommonMark en texte et recopie le HTML comme texte. CSP serveur et desktop inchangées (script-src 'self'). |
| AUD-SEC-20 | Info | Info | Tient : exposition et durcissement conservés ; le nouveau point d’entrée de postgres garde le durcissement et monte son script en lecture seule. |
| AUD-SEC-21 | Info | Info | Ordre des contrôles conservé : conditions vérifiées avant toute récupération, hôte data.culture admis contrôlé avant recuperer, RecuperateurWeb (garde SSRF) seul transport. |
| AUD-SEC-26 | Info | Info | Tient : code de session inchangé. |
| AUD-SEC-27 | Info | Info | Tient : bornes des archives JORF inchangées ; fiches toujours doublées par la RLS. |
| AUD-SEC-28 | Info | Info | Tient : la pile E2E ne change qu’une cadence et la version de PostgreSQL ; aucune cible hors boucle locale ajoutée. |
| AUD-SEC-32 | Info | Info | Tient : royaume et service Keycloak inchangés. |
| AUD-SEC-38 | Info | Info | Tient : une étape ajoutée sans permission nouvelle ; actions épinglées par empreinte, npm avec --ignore-scripts, aucun pull_request_target. |
| AUD-SEC-39 | Info | Info | Tient : point de configuration inchangé ; seuls des commentaires changent côté IHM. |
| AUD-TST-13 | Info | Info | argos-ui : npm test passe, 323/323 (246 node --test, 77 Vitest dans 16 fichiers) ; vue-tsc et vite build passent. |
| AUD-TST-14 | Info | Info | argos-desktop : npm test 118/118 et npm run check (syntaxe, tsc, tests) passent. |
| AUD-TST-15 | Info | Info | Toujours aucun test désactivé ni focalisé ; seul MesurePerformanceRechercheTest reste conditionnel. |
| AUD-TST-16 | Info | Info | Tient : serveurs locaux et transports simulés, aucun appel externe ; deux tests mesurent une durée réelle mais seulement par une borne haute large. |
| AUD-TST-17 | Info | Info | Les tests ciblés de l'ingestion web et de la veille ont été renforcés, avec assertions réelles. |
| AUD-TST-18 | Info | Info | Tient. |
| AUD-TST-21 | Info | Info | Non rejoué à 5be2c83 (Playwright non lancé dans cette mise à jour). |
| AUD-TST-22 | Info | Info | Tient et renforcé : couverture RLS étendue aux vues. |
| AUD-TST-27 | Info | Info | Tient : la règle de lecture groupée couvre la nouvelle classe de composition ; scripts verts. |
| AUD-TST-31 | Info | Info | Les gates Node rejoués passent hors du poste du mainteneur. |
| AUD-TST-33 | Info | Info | Tient : aucun affaiblissement constaté sur les tests modifiés relus ; seuils inchangés. |
| AUD-PER-14 | Info | Info | Tient : les 17 méthodes @Scheduled déclarent SKIP, nouvelle tâche impact-correlation comprise (idempotente, retrait conditionné à demande_le) ; sync_run n'accepte plus d'écriture d'un fil remplacé. |
| AUD-PER-15 | Info | Info | Tient : exécuteurs bornés, délais et réponse IA plafonnée à 1 Mio ; QuotasIa refondu sans changement des incréments conditionnels. |
| AUD-PER-16 | Info | Info | Tient et se renforce : aucune redirection automatique, délais bornés, décompression bornée en taille et en membres vides. |
| AUD-PER-17 | Info | Info | Bundle encore léger : JS 250,1 kB (81,2 kB gzippé), CSS 35,4 kB (6,9 kB gzippé). |
| AUD-PER-23 | Info | Info | Tient : SignalRecorder n'a pas changé dans le delta ; un contenu normalisé identique ne publie pas SignalChanged, donc rien n'entre dans les files d'enrichissement ni de corrélation. |
| AUD-PER-24 | Info | Info | Tient : bornes JORF inchangées (50 Mio, 500 Mio décompressés, 50 000 entrées, 10 requêtes par minute). |
| AUD-PER-36 | Info | Info | La garde du nombre d'instructions couvre toujours corrélation, alertes et radar, pas « Ma veille » (voir AUD-TST-39). |
| AUD-DEP-11 | Info | Info | Toujours zéro vulnérabilité dans les dépendances livrées ; l'outillage d'empaquetage passe de 6 à 11 modérées, toutes dans la chaîne electron-builder (correctif proposé : rétrogradation 24.13.3, non pertinente). |
| AUD-DEP-12 | Info | Info | Toujours zéro vulnérabilité livrée et 5 modérées dans l'outillage de test (@vue/test-utils → js-beautify → editorconfig/glob/minimatch). |
| AUD-DEP-13 | Info | Info | Quarkus toujours 3.40.1.2 (flux LTS 3.40). |
| AUD-DEP-16 | Info | Info | Tient : Dockerfile inchangé ; le service postgres garde x-durcissement, user postgres, mem_limit, healthcheck et port local avec son nouveau point d'entrée. |
| AUD-DEP-17 | Info | Info | Tient : les nouveaux réglages ont des défauts sûrs ; la clé NVD est facultative (Optional), vide en test, transmise par Compose et interdite de valeur dans .env.example. |
| AUD-DEP-18 | Info | Info | Toujours compatible ADR-0021 : BSD-2-Clause figure dans la liste blanche du script et son texte est déjà livré (licenses/BSD-2-Clause.txt) ; le contrôle réel du bom.json n'a pas pu être rejoué (Maven Central bloqué). |
| AUD-DEP-23 | Info | Info | Tient : scripts de licences non modifiés, tests de scripts verts en CI, contrôle documentaire sans erreur. |
| AUD-DEP-28 | Info | Info | Tient : service keycloak inchangé (version 26.7.4, healthcheck port 9000, port local, mémoire bornée, dépendance facultative). |
| AUD-DEP-34 | Info | Info | Gates toujours réels et verts : tests de scripts 167/167 sur un clone, verifier-docs, verifier-configuration, verifier-royaume, verifier-nommage rc=0. |
| AUD-DOC-13 | Info | Info | Tient : liens, ancres et Mermaid sains à 5be2c83. |
| AUD-DOC-14 | Info | Info | Tient : statuts des 47 ADR (0001 à 0042, 0044 à 0048) identiques dans les fichiers, l'index et arc42 §9.1 ; aucun numéro en double. |
| AUD-DOC-15 | Info | Info | Tient : aucune migration ni tâche planifiée ajoutée par le delta ; les inventaires d'arc42 restent contrôlés (RI-2, RI-3) et passent. |
| AUD-DOC-16 | Info | Info | Tient : les deux modifications du delta dans argos-server/README.md (santé sur /q/health/ready, numéro de version retiré) et e2e/README.md (une ligne) restent exactes. |
| AUD-DOC-17 | Info | Info | Tient pour les routes : toute route /api/v1 citée hors archives et audits a ses segments dans un @Path, hors API externe et routes futures des cinq nouveaux changements de spécification. |
| AUD-DOC-18 | Info | Info | Non rejoué : aucun fichier de la preuve touché par le delta (changements archivés inchangés). |
| AUD-DOC-40 | Info | Info | Non rejoué : aucune spec de référence touchée par le delta. |
