# État des constats au 2026-12-02

Vérification des constats des audits précédents ([17/11](../2026-11-17/README.md), [20/11](../2026-11-20/README.md), [21/11](../2026-11-21/README.md), [28/11](../2026-11-28/README.md), [30/11](../2026-11-30/README.md)) dans le code à `origin/main` à cb0c1f0 (PR #120). Un constat n’est fermé que si la preuve d’origine a disparu, que la correction répond à l’action et, autant que possible, qu’un test nommé la protège : une tâche cochée ne prouve rien.

| Statut | au 30/11 | au 02/12 |
|---|---|---|
| Fermé | 24 | 33 |
| Fermé avec réserve | 78 | 93 |
| Partiel | 10 | 8 |
| Ouvert | 23 | 0 |
| Décision documentée | 2 | 3 |
| Info | 61 | 61 |

Plus 26 constats nouveaux au 02/12 (delta 8c6c5b3..cb0c1f0).

Sont revérifiés : les 33 constats qui restaient à traiter le 30/11, les constats Info dont le delta touche le périmètre, et les constats fermés que le delta remet en cause. Les autres constats fermés gardent leur dernier verdict daté.

| ID | Sévérité | Statut 30/11 → 02/12 | Dernier verdict |
|---|---|---|---|
| AUD-ARC-02 | Élevée | Fermé | (28/11) L'IHM embarquée se charge sans jeton et ouvre sa session ; le comportement est maintenant protégé par un test serveur et par l'E2E sur l'image. |
| AUD-ARC-04 | Moyenne | Fermé | (28/11) Accord avec le suivi (tâche 3.1 cochée) : le protocole RLS n'est plus écrit qu'à un endroit, les variantes partielles et la NullPointerException ont disparu, et un test de source empêche une nouvelle copie. |
| AUD-ARC-22 | Moyenne | Fermé | (28/11) Les liens visent des routes existantes, servies sous / (chemin public) : la page se charge puis ouvre la session. Concordance serveur/IHM testée des deux côtés. |
| AUD-QUA-26 | Moyenne | Ouvert → **Fermé** | Une seule capture d'IllegalStateException subsiste (bibliothèque Rome), inscrite dans une liste fermée vérifiée par ArchUnit (44 sites au 30/11). Les traductions du domaine sont conditionnelles et relancent sinon. |
| AUD-PER-03 | Moyenne | Fermé | (28/11) Le N+1 a disparu : verrou, rattachement, lecture des existants, upsert, réouverture et résolution sont chacun une instruction par lot. Un test d'intégration compare le nombre d'instructions pour 2 et 20 signaux. |
| AUD-PER-25 | Moyenne | Fermé | (28/11) Un impact inchangé n'est plus réécrit et garde son updated_at ; testé. |
| AUD-ARC-11 | Faible | Fermé | (28/11) Fermé : la recherche plein texte réside dans le module signal, comme l'annonce son package-info. |
| AUD-ARC-25 | Faible | Ouvert → **Fermé** | Les 21 modules de premier niveau ont un package-info et la phrase « Dépendances autorisées » de chacun est comparée à la table ALLOWED par un test dont les refus sont eux-mêmes testés. |
| AUD-QUA-19 | Faible | Fermé | (28/11) Les six erreurs ont disparu et la vérification de types est un gate atteignable de la CI (job « outils », déclenché sur chaque pull request et push sur main, sans filtre de chemin). |
| AUD-SEC-04 | Faible | Fermé | (28/11) Plus aucune adresse non vérifiée enregistrée ni utilisée ; le canal e-mail refuse un destinataire sans adresse. |
| AUD-SEC-09 | Faible | Fermé | (28/11) Limites de débit en place avant tout travail, testées. |
| AUD-SEC-23 | Faible | Fermé | (28/11) Corrigé et testé. |
| AUD-SEC-24 | Faible | Fermé | (28/11) Plus de résolution par le PATH ni de shell: true dans la campagne. |
| AUD-SEC-36 | Faible | Fermé | (30/11) Preuve d'origine disparue ; la disponibilité anonyme ne porte plus de donnée d'exploitation ; HEALTHCHECK de l'image et e2e lisent /q/health/ready, resté public. |
| AUD-TST-10 | Faible | Fermé | (28/11) Corrigé : main.js et sa configuration de sécurité sont testés. |
| AUD-TST-25 | Faible | Fermé | (28/11) Corrigé et testé. |
| AUD-TST-32 | Faible | Fermé | (30/11) La suite serveur passe sur le poste Windows du mainteneur avec core.autocrlf=true : .gitattributes force LF sur les JSON, l'instantané OpenAPI est extrait en LF. |
| AUD-PER-05 | Faible | Fermé | (28/11) Le radar travaille en un nombre fixe de requêtes par espace ; test dédié. |
| AUD-PER-10 | Faible | Partiel → **Fermé** | Les listes d'exploitation (avis mis à l'écart, événements, échecs d'import) et les impacts d'un projet sont paginés en SQL. |
| AUD-PER-13 | Faible | Fermé | (28/11) Plus de lecture d'échéance par projet ; les forges sont collectées en parallèle ; test dédié. |
| AUD-PER-19 | Faible | Fermé | (28/11) Un import nocturne sans changement n'écrit plus et ne recorrèle plus ; tests dédiés. |
| AUD-PER-26 | Faible | Fermé | (28/11) Un petit espace ne parcourt plus les impacts des autres espaces ; mesuré. |
| AUD-PER-29 | Faible | Fermé | (28/11) Index redondants supprimés ; testé. |
| AUD-PER-32 | Faible | Ouvert → **Fermé** | Le traitement est rafraîchi pendant les téléchargements (index OSV ligne à ligne et copie bornée) et chaque transition exige l'état RUNNING ; le démarrage est refusé si le rafraîchissement est plus espacé que l'expiration. |
| AUD-DEP-19 | Faible | Fermé | (28/11) Avis MIT (vue, vue-router) et OFL livrés dans l'image et l'installeur ; contrôle npm automatisé et testé. |
| AUD-DEP-22 | Faible | Fermé | (28/11) Script testé et exécuté en CI. |
| AUD-DOC-23 | Faible | Fermé | (28/11) Corrigé. |
| AUD-DOC-25 | Faible | Ouvert → **Fermé** | Chaque migration et chaque tâche planifiée a sa ligne, et la concordance est contrôlée en CI. |
| AUD-DOC-27 | Faible | Ouvert → **Fermé** | La référence désigne une méthode qui existe, et une référence à une méthode absente fait échouer le contrôle. |
| AUD-DOC-28 | Faible | Ouvert → **Fermé** | Les diagrammes des changements archivés sont contrôlés et rendus en CI, sans erreur. |
| AUD-DOC-29 | Faible | Fermé | (28/11) Fermé : chaque chemin docs/audit/… cité par openspec/ et docs/ existe à f441c47, et le contrôle documentaire le vérifie. |
| AUD-DOC-31 | Faible | Ouvert → **Fermé** | Le registre annonce l’inventaire réel et cite chaque changement actif sur la ligne de sa capacité, sous contrôle automatique. |
| AUD-DOC-32 | Faible | Ouvert → **Fermé** | Plugins, catalogues, permissions, rapports et consigne rtk sont expliqués, et le dossier des rapports est ignoré par Git. |
| AUD-QUA-01 | Élevée | Fermé avec réserve | (28/11) La preuve d'origine a disparu : le projet naît par l'API avec contrôle de rôle, l'import SBOM/manifestes/relance est exposé, et des tests d'intégration couvrent les parcours et les refus. |
| AUD-QUA-02 | Élevée | Fermé avec réserve | (28/11) Correction réelle : un pg_dump en échec ou une archive incomplète font sortir le script en code 1 sans toucher aux sauvegardes existantes (essai reproduit avec un faux docker). La protection n'est vérifiée que par un essai manuel qui exige Docker, absent de la CI. |
| AUD-QUA-20 | Élevée | Fermé avec réserve | (28/11) Un PURL mal encodé n'arrête plus la synchronisation : il est indexé par écosystème et nom, la source suivante est synchronisée, et des tests le démontrent ; les trois chaînes d'origine sont corrigées. |
| AUD-SEC-34 | Élevée | Fermé avec réserve | (30/11) Correction réelle et fermée par défaut : avec un jeton, une liste vide n'admet aucun dépôt ; contrôle à la saisie (400) et dans chaque lecteur scm (fichiers, activité, demandes d'évolution), dépôts déjà rattachés compris. |
| AUD-TST-01 | Élevée | Fermé avec réserve | (28/11) Corrigé : chaque gate déclaré appelle une commande réelle du dépôt ; les gates Node rejoués dans une copie d'audit passent tous ; le gate Maven n'est pas rejouable ici (Maven Central bloqué) et la protection de main n'est pas vérifiable. |
| AUD-DEP-01 | Élevée | Fermé avec réserve | (28/11) Parité atteinte et gardée : 42 variables ${ARGOS_*} lues en %prod ou sans profil, 0 absente du service argos, 0 absente de .env.example ; le contrôle échoue sur toute régression (mutation vérifiée). |
| AUD-DEP-21 | Élevée | Fermé avec réserve | (28/11) Image Docker corrigée : plus aucun émetteur figé dans le bundle ; desktop configurable et documenté, mais l'installeur publié par la CI reste figé sur localhost (AUD-DEP-29). |
| AUD-DEP-24 | Élevée | Fermé avec réserve | Même cause : l'essai qui prouve la sauvegarde et la restauration de la base keycloak s'interrompt avant son premier contrôle. La même perte de preuve touche les constats appuyés sur cet essai (AUD-QUA-02, AUD-SEC-07, EXP-01 à EXP-04 et EXP-20). |
| AUD-DEP-29 | Élevée | Fermé avec réserve | (30/11) Preuve d'origine disparue : l'IHM du desktop appelle l'adresse résolue pour le poste, la même que la CSP ; le workflow contrôle l'absence d'adresse locale figée. |
| AUD-DEP-35 | Élevée | Ouvert → **Fermé avec réserve** | La preuve d'origine a disparu et les quatre points du critère de sortie sur la base sont tenus : majeure épinglée, procédure écrite (exercée par R-6c), refus de démarrage exercé en CI sur l'image réelle, Renovate bloqué sur les majeures. La CI exerce bien le script de garde, mais pas son câblage dans compose.yaml. |
| AUD-ARC-05 | Moyenne | Fermé avec réserve | (28/11) Accord avec le suivi : le noyau implicite est devenu un module transverse déclaré, sans dépendance (règle NC-3 testée), et les exceptions au cas par cas ont disparu. |
| AUD-QUA-04 | Moyenne | Fermé avec réserve | (28/11) Un seul modèle transactionnel (JTA déclaratif ou programmatique) ; plus aucune gestion manuelle de l'autocommit en production, et une règle d'architecture l'interdit. |
| AUD-QUA-17 | Moyenne | Fermé avec réserve | (28/11) Les cinq éléments sont atteints en production ou supprimés, et une règle d'architecture empêche le retour d'une méthode publique atteinte seulement par les tests. |
| AUD-QUA-24 | Moyenne | Ouvert → **Fermé avec réserve** | Un signal en erreur persistante est reporté puis abandonné et ne reste plus en tête de file ; le comportement est testé. |
| AUD-QUA-25 | Moyenne | Ouvert → **Fermé avec réserve** | Les six boucles visées isolent puis relancent l'erreur imprévue, avec des tests nommés. Toutes les boucles par unité ont un test d'erreur imprévue sur les 17 méthodes @Scheduled ; une boucle voisine (purge de conservation) n'isole pas. |
| AUD-SEC-01 | Moyenne | Fermé avec réserve | (28/11) Épinglage réel : plus aucune résolution par le client HTTP, à chaque saut ; tests de rebinding actifs. Le filtrage de sortie en hébergement en ligne reste non fait (Q-2, hors code). |
| AUD-SEC-03 | Moyenne | Fermé avec réserve | (28/11) Rétention et bornage en place pour les trois journaux, testés. |
| AUD-SEC-05 | Moyenne | Fermé avec réserve | (28/11) En-têtes posés sur l'IHM et l'API, testés. |
| AUD-SEC-22 | Moyenne | Fermé avec réserve | (28/11) Un non-expert ne déclenche plus aucune requête vers la forge ; testé. |
| AUD-SEC-29 | Moyenne | Fermé avec réserve | (28/11) Royaume livré durci et contrôlé en CI ; TLS « all » seulement par une étape manuelle documentée. |
| AUD-SEC-30 | Moyenne | Fermé avec réserve | (28/11) Comptes distincts et non superutilisateurs, testés par RolesBaseTest. |
| AUD-SEC-33 | Moyenne | Fermé avec réserve | (30/11) Le client n'installe plus rien : une release altérée n'est plus installée à l'insu de l'utilisateur ; aucune dépendance npm n'est exécutée dans le job qui détient contents: write et id-token: write ; l'attestation Sigstore se vérifie par gh attestation verify (documenté). |
| AUD-SEC-35 | Moyenne | Fermé avec réserve | (30/11) Débit et volume bornés ; un dépassement rend REJECTED et conserve l'inventaire ; le lecteur refusé ne consomme pas le débit. |
| AUD-TST-05 | Moyenne | Fermé avec réserve | (28/11) Corrigé : matrice exhaustive et fermée ; POST /ops/sources/{id}/synchronizations et PUT …/conditions-usage ont désormais leur refus 403 vérifié pour tous les rôles non exploitants. |
| AUD-PER-01 | Moyenne | Fermé avec réserve | (28/11) Le lancement manuel ne retient plus le fil HTTP et l'amorçage OSV passe par l'archive ; les attentes de reprise dorment désormais sur le fil de fond (ou du planificateur), plus sur un fil de requête. |
| AUD-PER-04 | Moyenne | Fermé avec réserve | (28/11) Plus de transaction ni de requête par membre ou par canal, plus d'envoi SMTP dans l'observateur ; test du nombre fixe de requêtes. |
| AUD-PER-06 | Moyenne | Fermé avec réserve | (28/11) Les trois réserves du 21/11 sont levées : expressions indexées, réponse paginée, chemin des abonnements mesuré. Mesure versionnée : Ma veille p95 185,5 ms (cible 500 ms) sur un jeu avec abonnements PERSONAL et trois espaces. |
| AUD-PER-18 | Moyenne | Fermé avec réserve | (28/11) Les opportunités sans date limite ne sont plus restituées indéfiniment, sont purgées et la liste est paginée. |
| AUD-PER-31 | Moyenne | Ouvert → **Fermé avec réserve** | Les trois exigences du critère de sortie (signaux sans CVE ignorés, ordre, limite de 5 requêtes par 30 s sans clé) sont tenues et testées. Le débit annoncé avec clé n'est en revanche pas atteignable avec les réglages livrés. |
| AUD-DEP-07 | Moyenne | Fermé avec réserve | (28/11) Journaux structurés, métriques et santé métier présents et testés ; traçage distribué différé par décision. |
| AUD-DEP-25 | Moyenne | Fermé avec réserve | (28/11) Plus de port 8088 dans le royaume livré : la configuration par défaut est cohérente. |
| AUD-DEP-30 | Moyenne | Fermé avec réserve | (30/11) Gates présents et atteignables : checkout fetch-depth 0 rend origin/main disponible ; le refus d'une étiquette hors main est prouvé par une exécution réelle (run 46300483896 consigné dans tasks.md) ; publication sur needs: construction -> needs: verifications. |
| AUD-ARC-06 | Faible | Partiel → **Fermé avec réserve** | Les lectures étrangères passent par un service du propriétaire ou une vue publiée, et un test refuse les lectures et écritures étrangères directes. |
| AUD-ARC-07 | Faible | Fermé avec réserve | La table reste fermée et la règle du module déclaré testée ; une autorisation, inventory vers workspace, ne sert toujours qu’à une lecture SQL. |
| AUD-ARC-09 | Faible | Fermé avec réserve | (28/11) La chaîne radar sort de la requête HTTP : ReferentielEspace publie après la validation de sa transaction (requiringNew), RadarProjets et RappelsRadar observent en asynchrone ; la règle est écrite et protégée par un test. |
| AUD-ARC-10 | Faible | Fermé avec réserve | (28/11) L'action (fabrique commune dans le module transverse) est faite et testée ; tous les clients lisent leurs réponses par LectureBornee. |
| AUD-ARC-12 | Faible | Partiel → **Fermé avec réserve** | Les types de l'IHM sont vérifiés contre l'OpenAPI par test de contrat (aucun type généré), le cliché étant comparé au serveur. |
| AUD-ARC-14 | Faible | Partiel → **Fermé avec réserve** | Les six ADR visés sont « Accepté » dans leur fichier et dans arc42 §9.1 ; les ADR fondateurs le sont aussi et 0004/0006 sont marqués remplacés. Seuls 0007 et 0012 restent « Proposé », sans code correspondant. |
| AUD-ARC-19 | Faible | Fermé avec réserve | (28/11) Accord : l'événement sans observateur n'existe plus. |
| AUD-QUA-06 | Faible | Partiel → **Fermé avec réserve** | Plus aucun prepareStatement/prepareCall/createStatement ni catch SQLException hors de commun (157 et 87 au 30/11), et les copies d'instant(ResultSet) ont disparu. Il reste des acquisitions de connexion non traduites et des troncatures ou conversions écrites en ligne. |
| AUD-QUA-08 | Faible | Fermé avec réserve | (28/11) Les quatre preuves d'origine sont corrigées et une valeur inconnue lue en base lève une erreur explicite ; d'autres valeurs fermées de même nature restent des chaînes. |
| AUD-QUA-09 | Faible | Fermé avec réserve | (28/11) Fermé avec réserve : une langue par concept dans les identifiants Java, vérifiée par le contrôle de nommage. |
| AUD-QUA-10 | Faible | Fermé avec réserve | (28/11) Plus aucune lecture de l'heure système hors du paquet horloge, verrouillée par un test d'architecture ; les LocalDate.now() sans fuseau ont disparu. Un site contredit encore la règle Q-2 (« une règle qui compare une date en base à une valeur calculée en Java reçoit l'instant Java »). |
| AUD-QUA-11 | Faible | Fermé avec réserve | (28/11) Plus aucun exécuteur statique ; chaque exécuteur appartient à un bean, est arrêté à la destruction et le motif d'attente est factorisé et testé. |
| AUD-QUA-18 | Faible | Fermé avec réserve | (28/11) Fermé avec réserve : au plus 60 instructions par méthode et une complexité cyclomatique inférieure à 15 font échouer « mvn verify » (donc la CI). |
| AUD-QUA-23 | Faible | Fermé avec réserve | (28/11) La cause est désormais passée comme Throwable : la pile est journalisée. |
| AUD-QUA-27 | Faible | Fermé avec réserve | (30/11) Correction réelle : le mode strict complet passe sans aucune erreur ni contournement, et la CI l'exécute. |
| AUD-QUA-28 | Faible | Ouvert → **Fermé avec réserve** | Pour les tâches planifiées, la pile n'est journalisée qu'une fois, avec deux tests nommés. La clause générale du sprint (« une erreur n'est journalisée qu'une fois avec sa pile ») n'est pas tenue sur deux chemins de fond non planifiés. |
| AUD-QUA-29 | Faible | Ouvert → **Fermé avec réserve** | Les deux sites d'origine conservent la cause, avec des tests. Une traduction préexistante perd encore une IOException. |
| AUD-SEC-06 | Faible | Fermé avec réserve | (28/11) Plus aucun repli « argos » : Compose refuse de démarrer sans mot de passe (vide compris). |
| AUD-SEC-07 | Faible | Fermé avec réserve | (30/11) Plus aucun octet en clair dans le dossier des sauvegardes ; seule la clé publique vit sur le NAS ; la clé privée reste hors du NAS (guide) et n'est montée qu'en lecture seule, le temps de la restauration ; restauration vérifiée avant tout arrêt de service. |
| AUD-SEC-25 | Faible | Fermé avec réserve | (28/11) Code non modifiable par l'utilisateur d'exécution, conteneurs durcis ; parité contrôlée en CI. |
| AUD-SEC-37 | Faible | Ouvert → **Fermé avec réserve** | Une matrice d'isolation sur objets réels couvre les opérations sur objet REST et les huit outils MCP, avec des tests de complétude. |
| AUD-TST-02 | Faible | Fermé avec réserve | (28/11) Corrigé : seuil global bloquant et seuil par module en CI ; configuration conforme au guide Quarkus (agent + quarkus-jacoco sur le même fichier). |
| AUD-TST-03 | Faible | Fermé avec réserve | (28/11) Pyramide redressée : 507 méthodes sur 1 018 (49,8 %) restent dans des classes exigeant Docker, contre 71 % au 21/11 ; la majorité tient de justesse (511 contre 507). |
| AUD-TST-04 | Faible | Fermé avec réserve | (28/11) Corrigé : plus aucun module sans classe de test ; un module sous 85 % / 70 % fait échouer le job serveur. |
| AUD-TST-06 | Faible | Fermé avec réserve | (28/11) Corrigé et protégé : plus aucun Thread.sleep dans argos-server/src/test, règle d'architecture avec exemple négatif. |
| AUD-TST-08 | Faible | Fermé avec réserve | (28/11) Corrigé : nettoyage dérivé du schéma, exhaustivité testée. |
| AUD-TST-09 | Faible | Fermé avec réserve | (28/11) Corrigé : client REST et 13 vues sur 13 testés en rendu. |
| AUD-TST-12 | Faible | Fermé avec réserve | (28/11) Corrigé : le jar et l'image sont démarrés par des tests. |
| AUD-TST-19 | Faible | Fermé avec réserve | (28/11) Corrigé : la CI teste sur le JDK de production et toujours après clean. |
| AUD-TST-20 | Faible | Fermé avec réserve | (28/11) Corrigé dans la configuration : campagne automatisée à chaque pull request, plus de réutilisation silencieuse d'un serveur. |
| AUD-TST-23 | Faible | Fermé avec réserve | (28/11) Corrigé dans le code : les trois écrans sont mesurés à chaque exécution du job e2e. |
| AUD-TST-26 | Faible | Fermé avec réserve | (28/11) Corrigé : tsc --checkJs passe sans erreur et fait partie de npm run check (job desktop de la CI). |
| AUD-PER-02 | Faible | Partiel → **Fermé avec réserve** | La corrélation ne s'exécute plus dans le fil d'ingestion : les observateurs de SignalChanged ne font que mettre en file. Prouvé par un test qui verrouille project_impact pendant la synchronisation. |
| AUD-PER-07 | Faible | Fermé avec réserve | (28/11) La sélection est bornée (1 001 candidats), la pertinence n'est calculée que sur les 1 000 plus récents et le total est plafonné ; un test couvre les deux côtés du plafond. |
| AUD-PER-09 | Faible | Fermé avec réserve | (28/11) Les index cités par le constat existent et un test vérifie leur présence. |
| AUD-PER-11 | Faible | Fermé avec réserve | (28/11) Les réponses OSV et KEV ne sont plus lues sans plafond. |
| AUD-PER-12 | Faible | Fermé avec réserve | (28/11) Les réglages demandés sont présents et la compression est testée. |
| AUD-PER-20 | Faible | Fermé avec réserve | (28/11) L'insertion composant par composant a disparu. |
| AUD-PER-27 | Faible | Fermé avec réserve | (28/11) La faille d'exclusion pendant l'attente est corrigée et testée. |
| AUD-PER-28 | Faible | Fermé avec réserve | (28/11) Les réglages et le budget de connexions sont explicites. |
| AUD-PER-30 | Faible | Fermé avec réserve | (30/11) La preuve d'origine a disparu : les archives ne vont plus dans le tmpfs compté dans mem_limit mais sur un volume disque, le tmpfs est borné, les restes d'un arrêt brutal sont supprimés, et trois tests le protègent. |
| AUD-PER-33 | Faible | Ouvert → **Fermé avec réserve** | Les trois listes visées sont paginées ou bornées : dettes d'un espace, GET /me/watch, et les impacts par projet lus par agrégat et LIMIT (plus de forProject sans page). |
| AUD-PER-34 | Faible | Ouvert → **Fermé avec réserve** | Chaque colonne filtrée par une purge est indexée et un test de plans le vérifie. |
| AUD-PER-35 | Faible | Ouvert → **Fermé avec réserve** | signal_version, alerte et les impacts résolus ont une rétention écrite et appliquée par la tâche quotidienne, avec tests. |
| AUD-PER-38 | Faible | Ouvert → **Fermé avec réserve** | Pour une SBOM et un package.json, le dépassement du plafond est refusé avant toute construction d'arbre, et un test à 10 001 composants suivis d'octets illisibles le prouve. L'action et le critère de sortie sont tenus. |
| AUD-DEP-05 | Faible | Fermé avec réserve | (28/11) Veille automatisée en place et effective ; Playwright à jour ; Electron 45.4.1 alors que 45.5.0 (publiée le 24/11) est la seule mineure supportée ; aucun scan CVE des dépendances Maven. |
| AUD-DEP-08 | Faible | Fermé avec réserve | (28/11) Tous les services ont un contrôle de santé et des journaux bornés ; aucune garde automatique n'empêche leur retrait. |
| AUD-DEP-20 | Faible | Fermé avec réserve | (28/11) Garde atteignable sur chaque pull request et push sur main ; renommage détecté (D+A). |
| AUD-DEP-27 | Faible | Fermé avec réserve | (28/11) Corrigé : variables obligatoires gardées, toutes les interpolations de compose.yaml décrites dans .env.example. |
| AUD-DEP-31 | Faible | Fermé avec réserve | (30/11) La valeur par défaut ${ARGOS_KEYCLOAK_VERSION:-26.7.4} d'e2e/compose.image.yaml:17 est désormais captée par la même expression que compose.yaml:97-98 et .env.example:71. |
| AUD-DEP-32 | Faible | Fermé avec réserve | (30/11) Preuve d'origine disparue ; aligné sur la CI et la publication. |
| AUD-DOC-02 | Moyenne | Fermé avec réserve | (28/11) Corrigé : plus aucune mention de Claude API, FreshRSS, changedetection, IdP d'entreprise ni « lot 1 » dans §1-§3, §5, §7, §10, §11 ; un seul registre des risques, renvoyé par §11.1. |
| AUD-DOC-03 | Moyenne | Fermé avec réserve | (28/11) Corrigé : les deux parcours imposent l'étape d'identité, la phrase « l'authentification n'est pas en place » a disparu, ARGOS_OIDC_URL et ARGOS_ADMIN_EMAIL figurent au tableau, la parité guide/configuration est gardée par un contrôle testé. |
| AUD-DOC-04 | Moyenne | Fermé avec réserve | (30/11) Corrigé : le README du desktop existe et documente les quatre sources des deux adresses ; le guide ne présente plus l'adresse comme figée au build, ce qui concorde désormais avec le code (le client de l'API préfère l'adresse du pont). |
| AUD-DOC-30 | Moyenne | Ouvert → **Fermé avec réserve** | Image, documentation et pile e2e donnent PostgreSQL 18, et la montée majeure a une procédure écrite et exercée. |
| AUD-DOC-05 | Faible | Fermé avec réserve | (28/11) Corrigé : Node.js 22.18 (^22.18.0 \|\| >=23.6.0), Docker présenté comme requis par quarkus:dev (Keycloak des Dev Services), paragraphe « Connexion en développement » (royaume de test, alice administratrice, mot de passe = identifiant), e2e décrit comme portail web, client desktop et serveur MCP. |
| AUD-DOC-06 | Faible | Fermé avec réserve | (28/11) Corrigé : D-19 se rend, et le rendu est désormais un gate de CI atteignable. |
| AUD-DOC-07 | Faible | Partiel → **Fermé avec réserve** | Les passages d’origine concordent avec la livraison et verifier-docs compare une tâche citée dans le registre à sa case. |
| AUD-DOC-10 | Faible | Fermé avec réserve | (28/11) Corrigé : périmètre étendu (102 → 123 fichiers, argos-server/README.md et e2e/README.md compris), chemins cités vérifiés (essai : un chemin inexistant injecté dans docs/architecture/README.md est signalé « chemin cité introuvable »), gate de CI atteignable. |
| AUD-DOC-11 | Faible | Fermé avec réserve | (28/11) Corrigé : plus d'exemple non rempli ni de renvoi à un fichier absent ; rôle d'Archgate documenté. |
| AUD-DOC-24 | Faible | Fermé avec réserve | (30/11) Corrigé : 44 ADR, statut identique dans le fichier, l'index et §9.1 ; ADR-0047 et ADR-0048 présents partout, « Accepté ». |
| AUD-PER-37 | Faible | Ouvert → **Partiel** | La troncature à 200 impacts est corrigée, mais « Ma veille » tronque toujours en silence les fiches réglementaires au-delà de 200 et annonce alors un total faux, contre PRF-10. |
| AUD-DEP-03 | Faible (30/11 : Moyenne) | Fermé avec réserve → **Partiel** | La séquence de restauration est documentée et le script inchangé, mais l’essai que l’action demandait d’exécuter périodiquement n’est lancé par aucun job et ne démarre plus. Le reliquat, porté avec AUD-TST-34, est classé Faible. |
| AUD-DEP-33 | Faible | Ouvert → **Partiel** | Les écarts cités par la preuve d'origine ont disparu et le registre concorde avec le dépôt. Le critère de sortie « les changements OpenSpec fusionnés sont archivés » n'est pas tenu : quatre changements dont le code est sur main restent actifs. |
| AUD-DOC-01 | Faible | Partiel | Le README racine et openspec/config.yaml décrivent le produit livré. Le point d’entrée de l’architecture présente encore six ADR acceptés comme des propositions et une question tranchée comme ouverte, ce que l’action d’origine demandait de remplacer. |
| AUD-DOC-08 | Faible | Partiel | Les deux notes conditionnelles d’origine ont disparu. Deux ADR acceptés écrivent encore leur décision « Proposition : option A », formule que l’action demandait de remplacer à l’acceptation. |
| AUD-DOC-19 | Faible (30/11 : Moyenne) | Fermé avec réserve → **Partiel** | Le registre concorde avec les dossiers OpenSpec, mais des en-têtes disent de nouveau « en cours » ou « non archivé » de changements archivés, ce qu’aucun contrôle ne regarde. Le reliquat porte sur quelques en-têtes, d’où la sévérité Faible. |
| AUD-DOC-20 | Faible | Fermé avec réserve → **Partiel** | arc42 §10, le scénario QS-06 et la fiche de performance citent les chiffres de la campagne du 27/11 en liant un rapport qui porte ceux du 01/12. Le verdict (toutes les opérations dans la cible) ne change pas. |
| AUD-DOC-26 | Faible | Ouvert → **Partiel** | Les quatre citations d’origine ont disparu. La même dérive reparaît sur Ollama, et aucun contrôle ne compare une version citée à la version employée. |
| AUD-ARC-15 | Faible | Partiel → **Décision documentée** | Les trois opérations d'administration restent sans client par décision écrite ; les autres points d'entrée du profil artiste ont un client. |
| AUD-DEP-06 | Faible | Décision documentée | Tient : décision H2 (tags sans empreinte) inchangée. Seuls postgres (18) et le défaut d'Ollama (0.40.19) changent. |
| AUD-DEP-15 | Faible | Décision documentée | Tient : client non signé assumé par ADR-0048 ; publication-desktop.yml inchangé ; version 0.2.0 étiquetée (desktop-v0.2.0 sur fec0f06). |
| AUD-ARC-01 | Info | Info | Tient : graphe Java acyclique et conforme à ALLOWED ; 98 arêtes (45 entre modules métier, inchangées ; 53 vers le socle), aucune supprimée, 6 nouvelles, toutes vers le socle. |
| AUD-ARC-08 | Info | Info | Tient : api ne contient aucun accès JDBC ou SQL. |
| AUD-ARC-13 | Info | Info | Tient : les mises en page n'importent que vue, les polices, leurs fichiers et MentionsObligatoires ; le processus principal du desktop n'appelle pas l'API. |
| AUD-ARC-18 | Info | Info | Tient : les 21 paquets de premier niveau sont dans ALLOWED et ont un package-info. |
| AUD-ARC-24 | Info | Info | Tient : les chemins publics sont /api/v1/system/info, /q/health/live, /q/health/ready et les quatre chemins statiques de l'IHM ; le reste exige une session ou le rôle administrateur. |
| AUD-ARC-26 | Info | Info | Tient et se renforce : les cinq garde-fous existent ; ProprieteTablesTest contrôle désormais les écritures et n'admet plus aucune lecture directe ; s'ajoutent AccesJdbcCommunTest, CapturesEtatIllegalTest et ConcordancePackageInfo. |
| AUD-QUA-14 | Info | Info | Tient : aucun printStackTrace, System.out/err, TODO, FIXME, XXX ou HACK, aucun catch vide ; les interruptions restaurent le drapeau ou relancent. |
| AUD-QUA-15 | Info | Info | Tient : toute connexion ouverte est en try-with-resources ; le seul transfert de propriété est fermé par try/finally et AutoCloseable. |
| AUD-QUA-16 | Info | Info | Tient : les deux seules échappatoires de typage sont les mêmes qu'au 30/11. |
| AUD-QUA-30 | Info | Info | Tient : aucune cause nouvellement perdue, tests d'architecture renforcés, duplication stable, nommage sans violation. |
| AUD-SEC-10 | Info | Info | Tient : aucun secret réel dans les ajouts du delta ni de fichier de secret suivi ; la clé NVD est une variable vide. |
| AUD-SEC-11 | Info | Info | Tient : les requêtes lues dans le delta sont paramétrées ; la seule concaténation de colonnes repose sur des littéraux. |
| AUD-SEC-12 | Info | Info | Tient : jeton OIDC exigé partout hors chemins publics inchangés. |
| AUD-SEC-13 | Info | Info | Tient : appartenance contrôlée avant lecture ou écriture, nouvelles lectures sous RLS, aucun IDOR trouvé. ABO-09 donne 404 au non-membre pour un abonnement TEAM. |
| AUD-SEC-14 | Info | Info | Tient : garde SSRF inchangée ; le transport épinglé n’essaie que les adresses de la résolution contrôlée, y compris après dépassement du délai de connexion. |
| AUD-SEC-15 | Info | Info | Tient : seule la troncature de texte change dans les lecteurs XML. |
| AUD-SEC-16 | Info | Info | Tient : 8 outils, 8 appels gardés, lecture seule ; lectures par projet désormais bornées en base. |
| AUD-SEC-17 | Info | Info | Tient : la passerelle ne change que ses types d’erreur ; analyse de corrélation toujours désactivée par défaut. |
| AUD-SEC-18 | Info | Info | Tient : sources du client Electron inchangées. |
| AUD-SEC-19 | Info | Info | Tient : aucun rendu HTML brut, nouveaux composants compris. |
| AUD-SEC-20 | Info | Info | Tient : exposition et durcissement conservés ; le nouveau point d’entrée de postgres garde le durcissement et monte son script en lecture seule. |
| AUD-SEC-21 | Info | Info | Tient : les suivis restent sous contexte RLS après refonte ; collecte toujours derrière la limite de débit. |
| AUD-SEC-26 | Info | Info | Tient : code de session inchangé. |
| AUD-SEC-27 | Info | Info | Tient : bornes des archives JORF inchangées ; fiches toujours doublées par la RLS. |
| AUD-SEC-28 | Info | Info | Tient : la pile E2E ne change qu’une cadence et la version de PostgreSQL ; aucune cible hors boucle locale ajoutée. |
| AUD-SEC-32 | Info | Info | Tient : royaume et service Keycloak inchangés. |
| AUD-SEC-38 | Info | Info | Tient : une étape ajoutée sans permission nouvelle ; actions épinglées par empreinte, npm avec --ignore-scripts, aucun pull_request_target. |
| AUD-SEC-39 | Info | Info | Tient : point de configuration inchangé ; seuls des commentaires changent côté IHM. |
| AUD-TST-13 | Info | Info | Tient : IHM verte en CI. |
| AUD-TST-14 | Info | Info | Tient : desktop 113/113. |
| AUD-TST-15 | Info | Info | Tient avec une nuance : un seul test serveur ignoré ; aucun test supprimé, désactivé ou focalisé par le delta. Un second test conditionnel apparaît, hors CI (hooks). |
| AUD-TST-16 | Info | Info | Tient : sources simulées, contrôle sans sommeil présent, nettoyage de base inchangé. |
| AUD-TST-17 | Info | Info | Tient et renforcé. |
| AUD-TST-18 | Info | Info | Tient et renforcé : 21 modules listés, concordance des package-info ajoutée. |
| AUD-TST-21 | Info | Info | Tient : 29/29. |
| AUD-TST-22 | Info | Info | Tient et renforcé : couverture RLS étendue aux vues. |
| AUD-TST-27 | Info | Info | Tient : la règle de lecture groupée couvre la nouvelle classe de composition ; scripts verts. |
| AUD-TST-31 | Info | Info | Tient : le gate ajouté est exécuté et réussit. |
| AUD-TST-33 | Info | Info | Tient : aucun affaiblissement constaté sur les tests modifiés relus ; seuils inchangés. |
| AUD-PER-14 | Info | Info | Tient : les 17 méthodes @Scheduled déclarent SKIP, nouvelle tâche impact-correlation comprise (idempotente, retrait conditionné à demande_le) ; sync_run n'accepte plus d'écriture d'un fil remplacé. |
| AUD-PER-15 | Info | Info | Tient : exécuteurs bornés, délais et réponse IA plafonnée à 1 Mio ; QuotasIa refondu sans changement des incréments conditionnels. |
| AUD-PER-16 | Info | Info | Tient : clients sortants construits par la fabrique commune, sans redirection, avec délais ; NVD gagne un limiteur par requête ; TransportEpingle garde le délai global. |
| AUD-PER-17 | Info | Info | Tient : bloc JS de 246,12 kB (80,61 kB gzip), CSS 34,71 kB (6,75 kB gzip), compression servie. Un seul bloc, sans chargement à la demande. |
| AUD-PER-23 | Info | Info | Tient : SignalRecorder n'a pas changé dans le delta ; un contenu normalisé identique ne publie pas SignalChanged, donc rien n'entre dans les files d'enrichissement ni de corrélation. |
| AUD-PER-24 | Info | Info | Tient : bornes JORF inchangées (50 Mio, 500 Mio décompressés, 50 000 entrées, 10 requêtes par minute). |
| AUD-PER-36 | Info | Info | Tient : le nombre d'instructions SQL constant reste vérifié en CI (corrélation, alertes, radar) et la campagne p95 du 2026-12-01 est entièrement dans la cible. |
| AUD-DEP-11 | Info | Info | Tient : 6 vulnérabilités modérées via electron-builder, aucune haute (obtenu grâce à l'override tar, voir nouveaux). |
| AUD-DEP-12 | Info | Info | Tient : 5 modérées dans l'outillage de test de l'IHM (@vue/test-utils), argos-ui inchangé par le delta. |
| AUD-DEP-13 | Info | Info | Tient : Quarkus et Java inchangés (pom.xml non modifié). L'existence d'une version plus récente n'a pas été vérifiée en ligne. |
| AUD-DEP-16 | Info | Info | Tient : Dockerfile inchangé ; le service postgres garde x-durcissement, user postgres, mem_limit, healthcheck et port local avec son nouveau point d'entrée. |
| AUD-DEP-17 | Info | Info | Tient : les nouveaux réglages ont des défauts sûrs ; la clé NVD est facultative (Optional), vide en test, transmise par Compose et interdite de valeur dans .env.example. |
| AUD-DEP-18 | Info | Info | Tient : aucune dépendance livrée nouvelle ; tar 8.0.5 (BlueOak-1.0.0) reste un outil de build. La réserve sur e2e/NOTICE (postgres:18) est levée. |
| AUD-DEP-23 | Info | Info | Tient : scripts de licences non modifiés, tests de scripts verts en CI, contrôle documentaire sans erreur. |
| AUD-DEP-28 | Info | Info | Tient : service keycloak inchangé (version 26.7.4, healthcheck port 9000, port local, mémoire bornée, dépendance facultative). |
| AUD-DEP-34 | Info | Info | Tient et progresse : étape « Garde de version de la base » ajoutée, majeures postgres retenues par Renovate, actions toujours épinglées par empreinte, jeton en lecture seule. |
| AUD-DOC-13 | Info | Info | Tient : liens, ancres et contrôles documentaires sains. |
| AUD-DOC-14 | Info | Info | Tient : 44 ADR concordants entre fichier, index et arc42 §9.1 (contrôle RI-1 de verifier-docs). Des discordances existent hors de ces trois endroits (voir les nouveaux constats sur docs/architecture/README.md et les mentions « Proposé »). |
| AUD-DOC-15 | Info | Info | Tient : 32 migrations listées en arc42 §8.7 et 17 tâches planifiées en §8.5. |
| AUD-DOC-16 | Info | Info | Tient avec réserve : projets Playwright, ports, fichiers de parcours, seuils JaCoCo et CycloneDX concordent. La section « Campagne de performance » d'e2e/README.md est incomplète (nouveau constat). |
| AUD-DOC-17 | Info | Info | Ne tient plus pour les chiffres de performance (voir régression AUD-DOC-20). Tient pour les 8 outils MCP, les routes citées et l'inventaire OpenSpec. |
| AUD-DOC-18 | Info | Info | Tient : les tâches ouvertes des changements archivés renvoient aux recettes R-1 à R-5, toujours « à faire » ; les deux tâches reportées plus récentes renvoient à R-8. |
