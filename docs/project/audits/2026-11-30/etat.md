# État des constats au 2026-11-30

Vérification de chaque constat des audits précédents ([17/11](../2026-11-17/README.md), [20/11](../2026-11-20/README.md), [21/11](../2026-11-21/README.md), [28/11](../2026-11-28/README.md)) dans le code à `origin/main` à 8c6c5b3 (PR #97). Le suivi tenu par le mainteneur dans OpenSpec (tâches citant les identifiants AUD-*) a été confronté au code : un constat n'est fermé que si la preuve d'origine a disparu, que la correction est complète et, autant que possible, protégée par un test.

| Statut | au 28/11 | au 30/11 |
|---|---|---|
| Fermé | 22 | 24 |
| Fermé avec réserve | 66 | 78 |
| Partiel | 13 | 10 |
| Ouvert | 30 | 18 |
| Décision documentée | 1 | 2 |
| Info | 60 | 60 |

Plus 6 constats nouveaux au 30/11 (delta f441c47..8c6c5b3).

| ID | Sévérité | Statut 28/11 → 30/11 | Dernier verdict |
|---|---|---|---|
| AUD-ARC-02 | Élevée | Fermé | L'IHM embarquée se charge sans jeton et ouvre sa session ; le comportement est maintenant protégé par un test serveur et par l'E2E sur l'image. |
| AUD-ARC-04 | Moyenne | Fermé | Accord avec le suivi (tâche 3.1 cochée) : le protocole RLS n'est plus écrit qu'à un endroit, les variantes partielles et la NullPointerException ont disparu, et un test de source empêche une nouvelle copie. |
| AUD-ARC-22 | Moyenne | Fermé | Les liens visent des routes existantes, servies sous / (chemin public) : la page se charge puis ouvre la session. Concordance serveur/IHM testée des deux côtés. |
| AUD-PER-03 | Moyenne | Fermé | Le N+1 a disparu : verrou, rattachement, lecture des existants, upsert, réouverture et résolution sont chacun une instruction par lot. Un test d'intégration compare le nombre d'instructions pour 2 et 20 signaux. |
| AUD-PER-25 | Moyenne | Fermé | Un impact inchangé n'est plus réécrit et garde son updated_at ; testé. |
| AUD-ARC-11 | Faible | Fermé | Fermé : la recherche plein texte réside dans le module signal, comme l'annonce son package-info. |
| AUD-QUA-19 | Faible | Fermé | Les six erreurs ont disparu et la vérification de types est un gate atteignable de la CI (job « outils », déclenché sur chaque pull request et push sur main, sans filtre de chemin). |
| AUD-SEC-04 | Faible | Fermé | Plus aucune adresse non vérifiée enregistrée ni utilisée ; le canal e-mail refuse un destinataire sans adresse. |
| AUD-SEC-09 | Faible | Fermé | Limites de débit en place avant tout travail, testées. |
| AUD-SEC-23 | Faible | Fermé | Corrigé et testé. |
| AUD-SEC-24 | Faible | Fermé | Plus de résolution par le PATH ni de shell: true dans la campagne. |
| AUD-SEC-36 | Faible | Ouvert → **Fermé** | Preuve d'origine disparue ; la disponibilité anonyme ne porte plus de donnée d'exploitation ; HEALTHCHECK de l'image et e2e lisent /q/health/ready, resté public. |
| AUD-TST-10 | Faible | Fermé | Corrigé : main.js et sa configuration de sécurité sont testés. |
| AUD-TST-25 | Faible | Fermé | Corrigé et testé. |
| AUD-TST-32 | Faible | Ouvert → **Fermé** | La suite serveur passe sur le poste Windows du mainteneur avec core.autocrlf=true : .gitattributes force LF sur les JSON, l'instantané OpenAPI est extrait en LF. |
| AUD-PER-05 | Faible | Fermé | Le radar travaille en un nombre fixe de requêtes par espace ; test dédié. |
| AUD-PER-13 | Faible | Fermé | Plus de lecture d'échéance par projet ; les forges sont collectées en parallèle ; test dédié. |
| AUD-PER-19 | Faible | Fermé | Un import nocturne sans changement n'écrit plus et ne recorrèle plus ; tests dédiés. |
| AUD-PER-26 | Faible | Fermé | Un petit espace ne parcourt plus les impacts des autres espaces ; mesuré. |
| AUD-PER-29 | Faible | Fermé | Index redondants supprimés ; testé. |
| AUD-DEP-19 | Faible | Fermé | Avis MIT (vue, vue-router) et OFL livrés dans l'image et l'installeur ; contrôle npm automatisé et testé. |
| AUD-DEP-22 | Faible | Fermé | Script testé et exécuté en CI. |
| AUD-DOC-23 | Faible | Fermé | Corrigé. |
| AUD-DOC-29 | Faible | Fermé | Fermé : chaque chemin docs/audit/… cité par openspec/ et docs/ existe à f441c47, et le contrôle documentaire le vérifie. |
| AUD-QUA-01 | Élevée | Fermé avec réserve | La preuve d'origine a disparu : le projet naît par l'API avec contrôle de rôle, l'import SBOM/manifestes/relance est exposé, et des tests d'intégration couvrent les parcours et les refus. |
| AUD-QUA-02 | Élevée | Fermé avec réserve | Correction réelle : un pg_dump en échec ou une archive incomplète font sortir le script en code 1 sans toucher aux sauvegardes existantes (essai reproduit avec un faux docker). La protection n'est vérifiée que par un essai manuel qui exige Docker, absent de la CI. |
| AUD-QUA-20 | Élevée | Fermé avec réserve | Un PURL mal encodé n'arrête plus la synchronisation : il est indexé par écosystème et nom, la source suivante est synchronisée, et des tests le démontrent ; les trois chaînes d'origine sont corrigées. |
| AUD-SEC-34 | Élevée | Ouvert → **Fermé avec réserve** | Correction réelle et fermée par défaut : avec un jeton, une liste vide n'admet aucun dépôt ; contrôle à la saisie (400) et dans chaque lecteur scm (fichiers, activité, demandes d'évolution), dépôts déjà rattachés compris. |
| AUD-TST-01 | Élevée | Fermé avec réserve | Corrigé : chaque gate déclaré appelle une commande réelle du dépôt ; les gates Node rejoués dans une copie d'audit passent tous ; le gate Maven n'est pas rejouable ici (Maven Central bloqué) et la protection de main n'est pas vérifiable. |
| AUD-DEP-01 | Élevée | Fermé avec réserve | Parité atteinte et gardée : 42 variables ${ARGOS_*} lues en %prod ou sans profil, 0 absente du service argos, 0 absente de .env.example ; le contrôle échoue sur toute régression (mutation vérifiée). |
| AUD-DEP-21 | Élevée | Fermé avec réserve | Image Docker corrigée : plus aucun émetteur figé dans le bundle ; desktop configurable et documenté, mais l'installeur publié par la CI reste figé sur localhost (AUD-DEP-29). |
| AUD-DEP-24 | Élevée | Fermé avec réserve | Base keycloak sauvegardée et restaurée avant tout réimport ; scénarios couverts par l'essai scripté. |
| AUD-DEP-29 | Élevée | Ouvert → **Fermé avec réserve** | Preuve d'origine disparue : l'IHM du desktop appelle l'adresse résolue pour le poste, la même que la CSP ; le workflow contrôle l'absence d'adresse locale figée. |
| AUD-ARC-05 | Moyenne | Fermé avec réserve | Accord avec le suivi : le noyau implicite est devenu un module transverse déclaré, sans dépendance (règle NC-3 testée), et les exceptions au cas par cas ont disparu. |
| AUD-QUA-04 | Moyenne | Fermé avec réserve | Un seul modèle transactionnel (JTA déclaratif ou programmatique) ; plus aucune gestion manuelle de l'autocommit en production, et une règle d'architecture l'interdit. |
| AUD-QUA-17 | Moyenne | Fermé avec réserve | Les cinq éléments sont atteints en production ou supprimés, et une règle d'architecture empêche le retour d'une méthode publique atteinte seulement par les tests. |
| AUD-SEC-01 | Moyenne | Fermé avec réserve | Épinglage réel : plus aucune résolution par le client HTTP, à chaque saut ; tests de rebinding actifs. Le filtrage de sortie en hébergement en ligne reste non fait (Q-2, hors code). |
| AUD-SEC-03 | Moyenne | Fermé avec réserve | Rétention et bornage en place pour les trois journaux, testés. |
| AUD-SEC-05 | Moyenne | Fermé avec réserve | En-têtes posés sur l'IHM et l'API, testés. |
| AUD-SEC-22 | Moyenne | Fermé avec réserve | Un non-expert ne déclenche plus aucune requête vers la forge ; testé. |
| AUD-SEC-29 | Moyenne | Fermé avec réserve | Royaume livré durci et contrôlé en CI ; TLS « all » seulement par une étape manuelle documentée. |
| AUD-SEC-30 | Moyenne | Fermé avec réserve | Comptes distincts et non superutilisateurs, testés par RolesBaseTest. |
| AUD-SEC-33 | Moyenne | Ouvert → **Fermé avec réserve** | Le client n'installe plus rien : une release altérée n'est plus installée à l'insu de l'utilisateur ; aucune dépendance npm n'est exécutée dans le job qui détient contents: write et id-token: write ; l'attestation Sigstore se vérifie par gh attestation verify (documenté). |
| AUD-SEC-35 | Moyenne | Ouvert → **Fermé avec réserve** | Débit et volume bornés ; un dépassement rend REJECTED et conserve l'inventaire ; le lecteur refusé ne consomme pas le débit. |
| AUD-TST-05 | Moyenne | Fermé avec réserve | Corrigé : matrice exhaustive et fermée ; POST /ops/sources/{id}/synchronizations et PUT …/conditions-usage ont désormais leur refus 403 vérifié pour tous les rôles non exploitants. |
| AUD-PER-01 | Moyenne | Fermé avec réserve | Le lancement manuel ne retient plus le fil HTTP et l'amorçage OSV passe par l'archive ; les attentes de reprise dorment désormais sur le fil de fond (ou du planificateur), plus sur un fil de requête. |
| AUD-PER-04 | Moyenne | Fermé avec réserve | Plus de transaction ni de requête par membre ou par canal, plus d'envoi SMTP dans l'observateur ; test du nombre fixe de requêtes. |
| AUD-PER-06 | Moyenne | Fermé avec réserve | Les trois réserves du 21/11 sont levées : expressions indexées, réponse paginée, chemin des abonnements mesuré. Mesure versionnée : Ma veille p95 185,5 ms (cible 500 ms) sur un jeu avec abonnements PERSONAL et trois espaces. |
| AUD-PER-18 | Moyenne | Fermé avec réserve | Les opportunités sans date limite ne sont plus restituées indéfiniment, sont purgées et la liste est paginée. |
| AUD-DEP-03 | Moyenne | Fermé avec réserve | Restauration désormais idempotente (DROP DATABASE … WITH (FORCE) puis CREATE), arrêtée à la première erreur, documentée et rejouée par un script d'essai ; mais l'essai n'est exécuté ni en CI ni périodiquement. |
| AUD-DEP-07 | Moyenne | Fermé avec réserve | Journaux structurés, métriques et santé métier présents et testés ; traçage distribué différé par décision. |
| AUD-DEP-25 | Moyenne | Fermé avec réserve | Plus de port 8088 dans le royaume livré : la configuration par défaut est cohérente. |
| AUD-DEP-30 | Moyenne | Ouvert → **Fermé avec réserve** | Gates présents et atteignables : checkout fetch-depth 0 rend origin/main disponible ; le refus d'une étiquette hors main est prouvé par une exécution réelle (run 46300483896 consigné dans tasks.md) ; publication sur needs: construction -> needs: verifications. |
| AUD-ARC-07 | Faible | Fermé avec réserve | L'action est faite et testée : un paquet io.argos non déclaré fait échouer le test. Reste une autorisation sans usage Java, que la documentation présente pourtant comme utilisée. |
| AUD-ARC-09 | Faible | Fermé avec réserve | La chaîne radar sort de la requête HTTP : ReferentielEspace publie après la validation de sa transaction (requiringNew), RadarProjets et RappelsRadar observent en asynchrone ; la règle est écrite et protégée par un test. |
| AUD-ARC-10 | Faible | Fermé avec réserve | L'action (fabrique commune dans le module transverse) est faite et testée ; tous les clients lisent leurs réponses par LectureBornee. |
| AUD-ARC-19 | Faible | Fermé avec réserve | Accord : l'événement sans observateur n'existe plus. |
| AUD-QUA-08 | Faible | Fermé avec réserve | Les quatre preuves d'origine sont corrigées et une valeur inconnue lue en base lève une erreur explicite ; d'autres valeurs fermées de même nature restent des chaînes. |
| AUD-QUA-09 | Faible | Fermé avec réserve | Fermé avec réserve : une langue par concept dans les identifiants Java, vérifiée par le contrôle de nommage. |
| AUD-QUA-10 | Faible | Fermé avec réserve | Plus aucune lecture de l'heure système hors du paquet horloge, verrouillée par un test d'architecture ; les LocalDate.now() sans fuseau ont disparu. Un site contredit encore la règle Q-2 (« une règle qui compare une date en base à une valeur calculée en Java reçoit l'instant Java »). |
| AUD-QUA-11 | Faible | Fermé avec réserve | Plus aucun exécuteur statique ; chaque exécuteur appartient à un bean, est arrêté à la destruction et le motif d'attente est factorisé et testé. |
| AUD-QUA-18 | Faible | Fermé avec réserve | Fermé avec réserve : au plus 60 instructions par méthode et une complexité cyclomatique inférieure à 15 font échouer « mvn verify » (donc la CI). |
| AUD-QUA-23 | Faible | Fermé avec réserve | La cause est désormais passée comme Throwable : la pile est journalisée. |
| AUD-QUA-27 | Faible | Ouvert → **Fermé avec réserve** | Correction réelle : le mode strict complet passe sans aucune erreur ni contournement, et la CI l'exécute. |
| AUD-SEC-06 | Faible | Fermé avec réserve | Plus aucun repli « argos » : Compose refuse de démarrer sans mot de passe (vide compris). |
| AUD-SEC-07 | Faible | Partiel → **Fermé avec réserve** | Plus aucun octet en clair dans le dossier des sauvegardes ; seule la clé publique vit sur le NAS ; la clé privée reste hors du NAS (guide) et n'est montée qu'en lecture seule, le temps de la restauration ; restauration vérifiée avant tout arrêt de service. |
| AUD-SEC-25 | Faible | Fermé avec réserve | Code non modifiable par l'utilisateur d'exécution, conteneurs durcis ; parité contrôlée en CI. |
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
| AUD-PER-07 | Faible | Fermé avec réserve | La sélection est bornée (1 001 candidats), la pertinence n'est calculée que sur les 1 000 plus récents et le total est plafonné ; un test couvre les deux côtés du plafond. |
| AUD-PER-09 | Faible | Fermé avec réserve | Les index cités par le constat existent et un test vérifie leur présence. |
| AUD-PER-11 | Faible | Fermé avec réserve | Les réponses OSV et KEV ne sont plus lues sans plafond. |
| AUD-PER-12 | Faible | Fermé avec réserve | Les réglages demandés sont présents et la compression est testée. |
| AUD-PER-20 | Faible | Fermé avec réserve | L'insertion composant par composant a disparu. |
| AUD-PER-27 | Faible | Fermé avec réserve | La faille d'exclusion pendant l'attente est corrigée et testée. |
| AUD-PER-28 | Faible | Fermé avec réserve | Les réglages et le budget de connexions sont explicites. |
| AUD-PER-30 | Faible (28/11 : Élevée) | Ouvert → **Fermé avec réserve** | La preuve d'origine a disparu : les archives ne vont plus dans le tmpfs compté dans mem_limit mais sur un volume disque, le tmpfs est borné, les restes d'un arrêt brutal sont supprimés, et trois tests le protègent. |
| AUD-DEP-05 | Faible | Fermé avec réserve | Veille automatisée en place et effective ; Playwright à jour ; Electron 45.4.1 alors que 45.5.0 (publiée le 24/11) est la seule mineure supportée ; aucun scan CVE des dépendances Maven. |
| AUD-DEP-08 | Faible | Fermé avec réserve | Tous les services ont un contrôle de santé et des journaux bornés ; aucune garde automatique n'empêche leur retrait. |
| AUD-DEP-20 | Faible | Fermé avec réserve | Garde atteignable sur chaque pull request et push sur main ; renommage détecté (D+A). |
| AUD-DEP-27 | Faible | Fermé avec réserve | Corrigé : variables obligatoires gardées, toutes les interpolations de compose.yaml décrites dans .env.example. |
| AUD-DEP-31 | Faible | Ouvert → **Fermé avec réserve** | La valeur par défaut ${ARGOS_KEYCLOAK_VERSION:-26.7.4} d'e2e/compose.image.yaml:17 est désormais captée par la même expression que compose.yaml:97-98 et .env.example:71. |
| AUD-DEP-32 | Faible | Ouvert → **Fermé avec réserve** | Preuve d'origine disparue ; aligné sur la CI et la publication. |
| AUD-DOC-02 | Moyenne | Fermé avec réserve | Corrigé : plus aucune mention de Claude API, FreshRSS, changedetection, IdP d'entreprise ni « lot 1 » dans §1-§3, §5, §7, §10, §11 ; un seul registre des risques, renvoyé par §11.1. |
| AUD-DOC-03 | Moyenne | Fermé avec réserve | Corrigé : les deux parcours imposent l'étape d'identité, la phrase « l'authentification n'est pas en place » a disparu, ARGOS_OIDC_URL et ARGOS_ADMIN_EMAIL figurent au tableau, la parité guide/configuration est gardée par un contrôle testé. |
| AUD-DOC-04 | Moyenne | Partiel → **Fermé avec réserve** | Corrigé : le README du desktop existe et documente les quatre sources des deux adresses ; le guide ne présente plus l'adresse comme figée au build, ce qui concorde désormais avec le code (le client de l'API préfère l'adresse du pont). |
| AUD-DOC-19 | Moyenne | Fermé avec réserve | Corrigé : plus aucune fiche « spec absente », « non archivée » ni « Changement en cours » pour une capacité archivée ; inventaire exact. |
| AUD-DOC-05 | Faible | Fermé avec réserve | Corrigé : Node.js 22.18 (^22.18.0 // >=23.6.0), Docker présenté comme requis par quarkus:dev (Keycloak des Dev Services), paragraphe « Connexion en développement » (royaume de test, alice administratrice, mot de passe = identifiant), e2e décrit comme portail web, client desktop et serveur MCP. |
| AUD-DOC-06 | Faible | Fermé avec réserve | Corrigé : D-19 se rend, et le rendu est désormais un gate de CI atteignable. |
| AUD-DOC-10 | Faible | Fermé avec réserve | Corrigé : périmètre étendu (102 → 123 fichiers, argos-server/README.md et e2e/README.md compris), chemins cités vérifiés (essai : un chemin inexistant injecté dans docs/architecture/README.md est signalé « chemin cité introuvable »), gate de CI atteignable. |
| AUD-DOC-11 | Faible | Fermé avec réserve | Corrigé : plus d'exemple non rempli ni de renvoi à un fichier absent ; rôle d'Archgate documenté. |
| AUD-DOC-20 | Faible | Fermé avec réserve | Corrigé dans arc42 §10 et les scénarios ; chiffres concordants avec le rapport généré. |
| AUD-DOC-24 | Faible | Ouvert → **Fermé avec réserve** | Corrigé : 44 ADR, statut identique dans le fichier, l'index et §9.1 ; ADR-0047 et ADR-0048 présents partout, « Accepté ». |
| AUD-ARC-06 | Faible | Partiel | Inchangé : la voie retenue (services et vues) n'est pas implémentée ; ProprieteTablesTest et les lectures étrangères sont identiques. |
| AUD-ARC-12 | Faible | Partiel | Inchangé : types de l'IHM écrits à la main, aucun générateur ; l'instantané openapi.json a seulement suivi le contrat (+22/−… lignes). |
| AUD-ARC-14 | Faible | Partiel | Désaccord à écrire : la décision d'accepter cinq ADR est consignée mais pas appliquée ; les six ADR restent « Proposé ». |
| AUD-ARC-15 | Faible | Partiel | La décision est prise mais l'écart n'est pas encore consigné dans la fiche ; les trois points d'administration restent sans client. |
| AUD-QUA-06 | Faible | Partiel | Inchangé sur le fond ; les compteurs bougent peu. |
| AUD-PER-02 | Faible | Partiel | Inchangé : la corrélation reste un observateur synchrone AFTER_SUCCESS sur le fil de l'ingestion ; aucune migration V30. |
| AUD-PER-10 | Faible | Partiel | Inchangé depuis le 28/11 : les listes citées sont paginées ; le reliquat est suivi par AUD-PER-33. |
| AUD-DOC-01 | Faible | Partiel | Inchangé : la section Licence du README ne renvoie toujours ni à ADR-0025 ni à ADR-0021. |
| AUD-DOC-07 | Faible | Partiel | Inchangé : le paragraphe du lot 18 du registre et la fiche profils-veille contredisent toujours la livraison. |
| AUD-DOC-08 | Faible | Partiel | Inchangé : les deux clauses conditionnelles caduques subsistent. |
| AUD-DEP-06 | Faible | Décision documentée | Toujours arbitré par la décision H2 (tags sans digest), désormais complète pour toutes les images. |
| AUD-DEP-15 | Faible | Partiel → **Décision documentée** | La signature est explicitement écartée par un ADR accepté qui assume le risque et le borne (plus d'installation automatique) ; macOS sans publication. |
| AUD-QUA-24 | Moyenne | Ouvert | Inchangé : un signal en EN_ERREUR n'est toujours ni reporté ni compté. |
| AUD-QUA-25 | Moyenne | Ouvert | Inchangé : les six boucles restent déclarées « à aligner ». |
| AUD-QUA-26 | Moyenne | Ouvert | Inchangé : ErreurBase hérite toujours d'IllegalStateException, et les frontières capturent IllegalStateException ; le delta n'ajoute aucune traduction de SQLException. |
| AUD-PER-31 | Moyenne | Ouvert | Inchangé : lot de 5 signaux toutes les 30 s, tout signal mis en file. |
| AUD-ARC-25 | Faible | Ouvert | Inchangé : aucun package-info modifié ni créé. |
| AUD-QUA-28 | Faible | Ouvert | Inchangé : double journalisation avec pile. |
| AUD-QUA-29 | Faible | Ouvert | Inchangé : les deux relances abandonnent toujours la cause. |
| AUD-SEC-37 | Faible | Ouvert | Aucun code : MatriceRolesTest.java et matrice-roles.tsv inchangés dans le delta ; matrice-isolation.tsv décidée mais absente. |
| AUD-PER-32 | Faible | Ouvert | Inchangé : pas de rafraîchissement pendant le téléchargement ; écritures finales sans garde d'état. |
| AUD-PER-33 | Faible | Ouvert | Inchangé. |
| AUD-PER-34 | Faible | Ouvert | Inchangé : aucune migration d'index ajoutée. |
| AUD-PER-35 | Faible | Ouvert | Inchangé : la liste fermée de la conservation n'a pas bougé. |
| AUD-PER-37 | Faible | Ouvert | Inchangé : troncature à 200 impacts et total faux toujours en place. |
| AUD-DEP-33 | Faible | Ouvert | Constat inchangé. |
| AUD-DOC-25 | Faible | Ouvert | Inchangé : V25 et V26 manquent toujours, la liste reste datée du 2026-11-24 et §8.5 annonce 15 tâches pour 16 identités @Scheduled. |
| AUD-DOC-26 | Faible | Ouvert | Inchangé : les quatre versions citées restent dépassées. |
| AUD-DOC-27 | Faible | Ouvert | Inchangé : la référence rompue est toujours citée et verifier-docs ne contrôle pas les ancres. |
| AUD-DOC-28 | Faible | Ouvert | Inchangé : rendu hors périmètre, 63 blocs, 4 erreurs, les mêmes. |
| AUD-ARC-01 | Info | Info | Graphe toujours acyclique ; aucune nouvelle arête métier ; ModuleBoundariesTest inchangé. |
| AUD-ARC-08 | Info | Info | La protection tient : api ne contient toujours aucun accès JDBC ou SQL. |
| AUD-ARC-13 | Info | Info | La protection tient : la couche mise en page n'importe que vue, les polices et ses fichiers (plus MentionsObligatoires) ; le processus principal du desktop n'appelle toujours pas l'API. |
| AUD-ARC-18 | Info | Info | La protection tient et s'étend : tout paquet est sous un module de la table, et un paquet non déclaré fait échouer le test. En revanche, les package-info ne suivent plus la table (AUD-ARC-25). |
| AUD-ARC-24 | Info | Info | La protection se renforce ; le test suit. |
| AUD-ARC-26 | Info | Info | — |
| AUD-QUA-14 | Info | Info | La protection tient : aucun catch vide, aucun printStackTrace, aucune exception nouvellement avalée sur le delta ; la régression signalée le 21/11 (isolation limitée à IllegalStateException) est corrigée pour les frontières inventoriées. |
| AUD-QUA-15 | Info | Info | Fermeture systématique des ressources JDBC confirmée. |
| AUD-QUA-16 | Info | Info | Typage strict tenu dans argos-ui : vue-tsc sans erreur, toujours un seul contournement réel. |
| AUD-QUA-30 | Info | Info | — |
| AUD-SEC-10 | Info | Info | Tient : aucun secret réel versionné ni dans l'historique du delta. |
| AUD-SEC-11 | Info | Info | Tient. |
| AUD-SEC-12 | Info | Info | Toujours vrai : /* authenticated, chemins publics plus restreints qu'avant. |
| AUD-SEC-13 | Info | Info | Tient : contrôle par espace dans chaque ressource ; pas d'IDOR trouvé sur les nouvelles routes (détachement de dépôt borné par project_id). |
| AUD-SEC-14 | Info | Info | Tient pour la veille web ; mais une prémisse de la preuve d'origine est tombée : il existe désormais une route de création de projet et de rattachement de dépôt (POST /api/v1/projects, /repositories). |
| AUD-SEC-15 | Info | Info | Tient. |
| AUD-SEC-16 | Info | Info | Tient : 8 outils, 8 appels garde.appeler. |
| AUD-SEC-17 | Info | Info | Tient : classes non transmissibles et secrets refusés avant transmission, sortie validée. |
| AUD-SEC-18 | Info | Info | Durcissement intact : contextIsolation, nodeIntegration false, sandbox, navigation et fenêtres secondaires bloquées ; pont gelé et en lecture seule. |
| AUD-SEC-19 | Info | Info | Tient : aucun v-html, innerHTML, eval ni new Function. |
| AUD-SEC-20 | Info | Info | Toujours vrai : utilisateur non root, ports sur 127.0.0.1, nouvel outil sans réseau. |
| AUD-SEC-21 | Info | Info | Tient. |
| AUD-SEC-26 | Info | Info | Tient. |
| AUD-SEC-27 | Info | Info | Tient pour les archives JORF et la RLS réglementaire ; la mention « aucune route d'import de SBOM » n'est plus vraie. |
| AUD-SEC-28 | Info | Info | Tient, exception AUD-SEC-24 levée. |
| AUD-SEC-32 | Info | Info | Tient : aucun mot de passe par défaut, inscription désactivée, ports sur 127.0.0.1, gestion 9000 non publiée. |
| AUD-SEC-38 | Info | Info | Renforcé : contents: read au niveau du workflow, écriture et id-token dans le seul job publication sous environnement ; 5 actions toutes épinglées par empreinte ; aucune expression d'événement interpolée dans run. |
| AUD-SEC-39 | Info | Info | Toujours sans surface d'injection : le pont ne porte que deux chaînes issues du processus principal, validées http(s) par reglages-emballes.js:39-46. |
| AUD-TST-13 | Info | Info | Toujours vert, plus de tests. |
| AUD-TST-14 | Info | Info | Toujours vert : 113 tests au lieu de 92. |
| AUD-TST-15 | Info | Info | Toujours aucun test désactivé ni focalisé côté serveur ; un seul test conditionnel. |
| AUD-TST-16 | Info | Info | Tient. |
| AUD-TST-17 | Info | Info | Tient, et la réserve du 21/11 (INDISPONIBLE non testé) est levée. |
| AUD-TST-18 | Info | Info | Tient : 21 paquets io.argos, 21 entrées dans la table, exécuté par mvn verify en CI. |
| AUD-TST-21 | Info | Info | Tient : 29/29 rejoués à 01fea6d. |
| AUD-TST-22 | Info | Info | Tient. |
| AUD-TST-27 | Info | Info | Tient. |
| AUD-TST-31 | Info | Info | — |
| AUD-PER-14 | Info | Info | La protection tient : les 16 @Scheduled déclarent SKIP ; l'attente de reprise reste RUNNING, donc sous sync_run_one_running. |
| AUD-PER-15 | Info | Info | La protection tient : files bornées, délais, réponse IA plafonnée à 1 Mio. |
| AUD-PER-16 | Info | Info | La protection tient et s'est renforcée : six usages passent par la fabrique commune ; caches KEV et CERT-FR de 6 h. |
| AUD-PER-17 | Info | Info | Le bundle reste sous le seuil de 300 kB : 240,59 kB, 78,98 kB gzippé, transféré compressé. |
| AUD-PER-23 | Info | Info | La protection tient : un avis d'empreinte normalisée identique renvoie UNCHANGED sans publier SignalChanged, donc sans mise en file d'enrichissement ni corrélation. |
| AUD-PER-24 | Info | Info | La protection tient : 50 Mio, 500 Mio décompressés, 50 000 entrées, 5 Mio par fichier, 10 requêtes par minute. |
| AUD-PER-36 | Info | Info | — |
| AUD-DEP-11 | Info | Info | Rejoué : npm audit --omit=dev desktop -> 0 ; complet -> 6 modérées (minimatch GHSA-g3hv-75wg-m249 via electron-builder), identique. |
| AUD-DEP-12 | Info | Info | Rejoué : npm audit --omit=dev IHM -> 0 ; complet -> 5 modérées d'outillage de test (glob GHSA-3g3m-2fjr-6pw4, minimatch), identique en nature. |
| AUD-DEP-13 | Info | Info | Tient : Quarkus 3.40.1.2 sur la LTS 3.40 (support 12 mois), Java 17. |
| AUD-DEP-16 | Info | Info | Toujours vrai pour l'assemblage ; voir le nouveau constat AUD-DEP-35 sur postgres:19. |
| AUD-DEP-17 | Info | Info | Toujours vrai : prod sans défaut pour la base et l'OIDC. |
| AUD-DEP-18 | Info | Info | Licence compatible ; e2e/NOTICE:21 cite encore postgres:18 alors que e2e/compose.yaml:14 utilise postgres:19. |
| AUD-DEP-23 | Info | Info | Tient : codes de sortie 1/2/0 vérifiés par les tests ; contrôle documentaire sans erreur. |
| AUD-DEP-28 | Info | Info | Tient : version exacte 26.7.4 suivie par Renovate, healthcheck port 9000, port lié à 127.0.0.1 par défaut, mémoire bornée, dépendance facultative. |
| AUD-DEP-34 | Info | Info | CI inchangée et toujours atteignable ; mais aucune règle Renovate ne retient les majeures de l'image postgres (contrairement à node, maven, eclipse-temurin), d'où AUD-DEP-35. |
| AUD-DOC-13 | Info | Info | Protection tenue : liens et ancres sains, contrôles documentaires verts, rendu compris. |
| AUD-DOC-14 | Info | Info | Protection rétablie : 44 ADR concordants (fichier, index, §9.1). |
| AUD-DOC-15 | Info | Info | Protection toujours régressée : voir AUD-DOC-25. |
| AUD-DOC-16 | Info | Info | Ne tient plus : trois versions citées par e2e/README.md et argos-server/README.md ne correspondent plus aux fichiers de verrouillage (nouveau constat AUD-DOC-26). Projets Playwright et textes de licence toujours concordants. |
| AUD-DOC-17 | Info | Info | Tient de nouveau : 8 outils MCP = « huit outils » ; inventaire OpenSpec (19 specs, 165 exigences, 2 changements actifs, 32 archivés) = dépôt ; chiffres de performance identiques entre rapport, arc42 §10 et QS-06. |
| AUD-DOC-18 | Info | Info | Tient : les tâches ouvertes archivées renvoient toujours aux recettes R-1 à R-5, toutes « à faire ». |
