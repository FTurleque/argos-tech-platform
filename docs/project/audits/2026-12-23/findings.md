# Constats — audit du 23/12/2026, après-midi (base 643a68ca)

3 constats restent à traiter sur 283 (0 Critique, 0 Élevée, 0 Moyenne, 3 Faibles). Les constats Documentation viennent en dernier. Source structurée : `findings.json`.

## Constats à traiter

### AUD-TST-41 — Le changement qui retire l'attente fixe du parcours E2E est livré sans la campagne E2E complète ni la durée de l'étape relevées (tâche 5.3 non cochée)

| | |
|---|---|
| Statut | Partiel |
| Sévérité | Faible |
| Axe | Tests |
| Effort | S |
| Sprint | S1 |

**Preuve.** openspec/changes/decouper-fichiers-et-attente-e2e/tasks.md : « - [ ] 5.3 Campagne E2E complète (npm --prefix e2e test, ou job E2E de la pull request), dont chaine-automatisee.spec.ts, recherche.spec.ts et desktop/recherche.spec.ts… durée de l'étape de l'abonnement suspendu relevée » ; seules preuves : parcours chaine-automatisee seul vert en local (49,4 s) et recherche.spec.ts portail-web ; le parcours desktop de la recherche découpée n'est pas rejoué dans ce changement. Même défaut mineur : charger-vues-ihm-a-la-demande/tasks.md 5.4 (maquettes) non cochée.

**Vérification du 2026-12-23.** La tâche 5.3 est cochée avec ses preuves (CI de la PR 360, durée de l'étape 13,0 s) ; la tâche 5.4 (maquettes Figma) reste non cochée. openspec/changes/archive/2026-12-23-decouper-fichiers-et-attente-e2e/tasks.md:39 (« [x] 5.3 ») et :70-71 (preuves : job E2E vert sur la PR 360, durée de l'étape de l'abonnement suspendu) ; openspec/changes/charger-vues-ihm-a-la-demande/tasks.md:39 (« [ ] 5.4 Mettre à jour les maquettes Figma », quota du connecteur épuisé le 16/12).

**Impact.** Les statuts « Fermé » d'AUD-QUA-44 et AUD-TST-40 reposent sur des preuves locales partielles pour la partie E2E ; une régression du parcours desktop de la recherche découpée ne serait vue que par le job de la PR.

**Action.** Cocher 5.3 après lecture du job E2E de la PR (durée de l'étape comprise) ou consigner l'écart, puis archiver le changement sur demande.

### AUD-DEP-38 — Les preuves d'exploitation sur NAS et depuis un second poste (recettes R-6, R-6b, R-7) ne sont toujours pas faites

| | |
|---|---|
| Statut | Ouvert |
| Sévérité | Faible |
| Axe | Dépendances |
| Effort | M |
| Sprint | S1 |

**Preuve.** openspec/changes/recetter-deploiement-nas-et-postes/tasks.md:17 (« - [ ] 2.1 Recette R-7 depuis un second poste du réseau » non cochée) ; docs/deploiement/recette-poste.md:12-13 (R-6 et R-6b « à rejouer sur le NAS ») ; openspec/changes/archive/2026-12-09-exiger-https-portail-distant/tasks.md:33 (4.2 reportée sur cette recette) ; docs/deploiement/synology-et-pc.md:169 (accès distant en https exigé, ACC-16)

**Vérification du 2026-12-23.** Toujours vrai au HEAD : aucune recette R-6, R-6b ou R-7 n'est consignée. openspec/changes/recetter-deploiement-nas-et-postes/tasks.md:19 (« [ ] 2.1 Recette R-7 depuis un second poste du réseau ») ; docs/project/validation/recette-poste.md:12-16 (R-6, R-6b, R-7, R-8 « à rejouer » sur le NAS).

**Impact.** Le durcissement (HTTPS obligatoire hors localhost, proxy Keycloak X-Forwarded, KC_PROXY_HEADERS: xforwarded dans compose.yaml:156, chiffrement des sauvegardes) n'est vérifié que sur un PC Windows en pile isolée ; une erreur de configuration du proxy ou de la restauration sur le NAS ne serait détectée qu'à l'usage. Sans exploitation à distance connue.

**Action.** Jouer R-7 depuis un second poste en HTTPS, puis R-6 et R-6b sur le NAS, et consigner les constats datés dans recette-poste.md.

### AUD-DOC-60 — .env.example porte deux fois le bloc HEIMDALL et plusieurs variables sans commentaire, alors que le guide dit qu'il commente les réglages

| | |
|---|---|
| Statut | Ouvert |
| Sévérité | Faible |
| Axe | Documentation, Dépendances |
| Effort | S |
| Sprint | S2 |

**Preuve.** .env.example:149-157 et :175-183 (blocs identiques ARGOS_IA_HEIMDALL_ACTIVE, _URL, _JETON, _DELAI, _HOTES_HTTP, non commentés) : script de recherche de doublons, clés en double 153/179, 154/180, 155/181, 156/182, 157/183 ; :159-162 (ARGOS_SUJETS_STATISTIQUES_CRON, ARGOS_ENTITES_TMDB_CLE, ARGOS_ENTITES_MUSICBRAINZ_CONTACT) sans commentaire ni défaut explicité ; docs/deploiement/synology-et-pc.md:447 (« réglages facultatifs commentés avec leur défaut »). `node scripts/verifier-configuration.mjs` : code 0, sans sortie. ‖ Vu aussi par l'axe Dépendances (AUD-DEP-39) : .env.example:149-157 et :175-183 (mêmes clés ARGOS_IA_HEIMDALL_ACTIVE=false, _URL, _JETON= vide, _DELAI, _HOTES_HTTP= vides, définies deux fois ; commentaire identique)

**Vérification du 2026-12-23.** Toujours vrai au HEAD : le bloc HEIMDALL est défini deux fois dans .env.example. .env.example:149-157 et :175-183 (mêmes clés ARGOS_IA_HEIMDALL_ACTIVE, _URL, _JETON, _DELAI, _HOTES_HTTP, définies deux fois) ; :159-162 (ARGOS_SUJETS_STATISTIQUES_CRON, ARGOS_ENTITES_TMDB_CLE, ARGOS_ENTITES_MUSICBRAINZ_CONTACT) sans commentaire ; `node scripts/verifier-configuration.mjs` : code 0, sans sortie (le doublon n'est pas détecté).

**Impact.** Le modèle copié en .env redéfinit cinq clés (la dernière gagne, mêmes valeurs aujourd'hui) ; un exploitant qui modifie la première occurrence ne change rien. Le contrôle de parité ne détecte ni les doublons ni l'absence de commentaire. ‖ Dans un fichier d'environnement Compose, la dernière définition l'emporte : activer HEIMDALL ou y poser le jeton dans le premier bloc n'a aucun effet, HEIMDALL reste désactivé sans message (échec côté sûr, mais déroutant ; le contrôle de démarrage n'est jamais atteint puisque active=false). Aucune fuite.

**Action.** Supprimer le second bloc (:175-183), documenter les lignes 159-162 comme les blocs voisins, et faire échouer verifier-configuration.mjs sur une clé définie deux fois.

## Constats fermés depuis ce matin

| Identifiant | Sévérité | Statut | Titre |
|---|---|---|---|
| AUD-DEP-40 | Faible | Fermé | npm audit du desktop signale 2 vulnérabilités modérées dans une dépendance d'exécution (electron-updater, semver 7.7.4 : ReDoS GHSA-rfgr-cjwv-66j6) que le seuil de la CI (high) ne voit pas |
| AUD-DOC-54 | Moyenne | Fermé | Les inventaires d'interfaces sortantes d'arc42 et des diagrammes omettent France Travail (aucune frontière de confiance pour son secret OAuth2) et, selon les documents, MusicBrainz et TMDB |
| AUD-DOC-56 | Faible | Fermé | Le README racine, le README d'architecture et arc42 §1 annoncent 20 spécifications principales (22 au HEAD) et le statut omet les capacités récentes |
| AUD-DOC-57 | Faible | Fermé | Le guide de déploiement dit que .env.example ne porte pas encore les variables TMDB, MusicBrainz et France Travail : il les porte |
| AUD-DOC-58 | Faible | Fermé | L'inventaire des diagrammes annonce les migrations « V1 à V59 » alors que le dépôt va jusqu'à V60 |
| AUD-DOC-61 | Faible | Fermé | arc42 §8.10 marque en [PROPOSITION] le chargement des vues à la demande, déjà livré |
| AUD-DOC-62 | Faible | Fermé | HEIMDALL est décrit dans arc42 §3.3, §5, §8 et D-12 mais absent du README racine, d'arc42 §3.1, §3.5, §7 et de D-11 |
| AUD-DOC-63 | Faible | Fermé | Deux skills cités par les règles et par CLAUDE.md (pr-autopilot, adr-author) n'ont aucune définition dans le dépôt |
| AUD-DOC-67 | Faible | Fermé | arc42 §2 et §4 donnent l'ADR-0007 (n8n) comme « proposé » alors que le registre historique l'a rejeté le 19/12 |

Les constats fermés des audits précédents restent dans `findings.json`.

## Info (aucune action requise)

| Identifiant | Titre |
|---|---|
| AUD-ARC-01 | Graphe inter-modules acyclique (45 arêtes métier, 46 vers les cinq modules transverses) et conforme à la table ModuleBoundariesTest |
| AUD-ARC-08 | Le module api reste une couche d'exposition mince, sans accès SQL |
| AUD-ARC-13 | Les couches de l'IHM et la séparation processus principal/IHM du desktop sont respectées |
| AUD-ARC-18 | Les quatre nouveaux sous-paquets et les nouvelles arêtes du lot réglementaire sont couverts par ModuleBoundariesTest, déclarés « table d'abord » |
| AUD-ARC-24 | L'ouverture de l'IHM servie se limite à quatre chemins statiques ; l'API et /q/openapi restent protégés |
| AUD-ARC-26 | Le sprint 5 a ajouté cinq garde-fous d'architecture testés : protocole RLS unique, propriété des tables, styles d'événements, fabrique HTTP unique et contrat client IHM |
| AUD-ARC-28 | Les vues publiées créent deux dépendances de données hors de la table ALLOWED, dont une boucle signal / impact |
| AUD-QUA-14 | La gestion d'erreurs côté serveur est saine : aucun catch vide, aucun printStackTrace, interruptions rétablies, messages exposés assainis |
| AUD-QUA-15 | Les ressources JDBC sont systématiquement fermées (try-with-resources), y compris le cas particulier du verrou consultatif |
| AUD-QUA-16 | Typage TypeScript strict tenu dans argos-ui (vue-tsc sans erreur, un seul contournement) |
| AUD-QUA-30 | Ce qui tient sur le delta : aucune exception nouvellement avalée ni cause nouvellement perdue sur 232 commits, horloge, transactions, exécuteurs et code mort verrouillés par des tests d'architecture, typage strict de argos-ui et e2e en CI |
| AUD-QUA-36 | Les deux files persistantes (corrélation et enrichissement) restent écrites en double au-delà des briques déjà factorisées |
| AUD-QUA-37 | CompositionVeille, extraite de la ressource REST, dépend en retour des types et constantes de celle-ci |
| AUD-SEC-10 | Aucun secret réel versionné ni dans l'historique git |
| AUD-SEC-11 | Requêtes SQL paramétrées ; les seules concaténations portent sur des constantes |
| AUD-SEC-12 | Authentification : jeton OIDC obligatoire partout, audience vérifiée, aucun mode sans authentification |
| AUD-SEC-13 | Autorisation par espace vérifiée dans chaque ressource REST, doublée par la RLS PostgreSQL (pas d'IDOR trouvé) |
| AUD-SEC-14 | Garde SSRF de la veille web complète et épinglée : plages, IPv6 embarquées, ports, une seule résolution DNS par saut, redirections revérifiées et bornées, tailles et en-têtes bornés |
| AUD-SEC-15 | XXE neutralisé dans la lecture RSS/Atom |
| AUD-SEC-16 | Serveur MCP : authentification, limitation et balisage du contenu externe en place (8 outils) |
| AUD-SEC-17 | Passerelle IA : données filtrées, sortie validée, fournisseur non pilotable par l'utilisateur |
| AUD-SEC-18 | Client Electron durci |
| AUD-SEC-19 | IHM Vue sans rendu HTML brut des contenus de veille |
| AUD-SEC-20 | Conteneurs et exposition réseau raisonnables ; CSRF non applicable |
| AUD-SEC-21 | Delta du lot 4 conforme : RLS sur les suivis, sources réservées à l'administrateur et collectées après vérification des conditions, hôtes data.culture filtrés, liens externes assainis |
| AUD-SEC-26 | Flux OIDC Authorization Code + PKCE de l'IHM et du desktop conforme (ADR-0033) : PKCE S256, state vérifié en temps constant, iss contrôlé, jetons en mémoire, redirections internes filtrées |
| AUD-SEC-27 | Veille réglementaire et inventaire : archives JORF bornées sans XXE ni écriture disque, routes réglementaires et impacts doublés par la RLS, aucune route d'import de SBOM |
| AUD-SEC-28 | Outillage e2e confiné à la boucle locale : secrets de test seulement, sources simulées sur 127.0.0.1/::1 sans traversée, docker/git/taskkill par chemin absolu |
| AUD-SEC-32 | Installation locale Keycloak (PR #28, #30) : aucun mot de passe par défaut pour l'administration Keycloak ni pour le compte initial, inscription libre désactivée, ports publiés sur 127.0.0.1, interface de gestion non publiée, règle publique Quarkus limitée aux fichiers statiques |
| AUD-SEC-38 | Workflows GitHub Actions conformes : jeton en lecture seule par défaut, 7 actions toutes épinglées par empreinte, aucun pull_request_target, aucune expression d'événement dans un script |
| AUD-SEC-39 | Configuration de l'IHM à l'exécution (ADR-0038) sans surface d'injection : émetteur et client lus en JSON depuis /api/v1/system/info, valeurs de l'exploitant, aucun rendu HTML |
| AUD-SEC-42 | Delta R-19 et PRF-11 conforme face à un serveur hostile : contenu décompressé borné à 8 Mio, gzip à 16 membres vides, 5 réponses 1xx, en-têtes 32 Kio, 512 niveaux et 10 000 éléments avant tout arbre, journal tronqué à 200 caractères, Markdown réduit en texte et affiché sans HTML |
| AUD-SEC-47 | Retrait du mode d'inscription ouverte conforme : la création de compte exige une invitation en attente ou l'administrateur initial, et un réglage résiduel « ouverte » reste sans effet |
| AUD-SEC-48 | Arrêt des alertes et résumés des profils désactivés (a26d1b58) : aucune surface nouvelle, cloisonnement par espace conservé, clé de paquet non exposée par l'API |
| AUD-SEC-49 | ADR SEC-0055 : l'absence d'accès implicite de l'administrateur de la plateforme aux espaces est tenue par le code et par la RLS |
| AUD-TST-13 | argos-ui : npm test passe (276/276 : 218 node --test, 58 Vitest), vue-tsc et le build passent |
| AUD-TST-14 | argos-desktop : npm run check passe (syntaxe, types, 92/92) |
| AUD-TST-15 | Aucun test désactivé ni focalisé ; un seul test conditionnel, volontaire et documenté |
| AUD-TST-16 | Hygiène des tests serveur solide : ports aléatoires, sources externes simulées, attente et délais simulés, courrier simulé |
| AUD-TST-17 | Sécurité, MCP, alerting et ingestion disposent de tests ciblés nombreux (MCP 47, comptes 59, alerting 56, ingestion web 41) |
| AUD-TST-18 | ModuleBoundariesTest couvre les 21 modules avec liste fermée ; exécuté par la CI (mvn verify) |
| AUD-TST-21 | Campagne d'accessibilité des mises en page rejouée hors du poste du mainteneur : 29/29 en 50 s, sans serveur ni base ; lancée par la CI |
| AUD-TST-22 | Nouveaux tests structurants dans le delta : couverture RLS générique, contrats SCM enregistrés, migrations, pont preload et fonctions pures de la campagne de performance |
| AUD-TST-27 | Tests du delta du 21/11 toujours actifs : règle ArchUnit de lecture groupée, comparaison de « Ma veille » à un calcul de référence, contrôle de nommage testé (75 tests de scripts) |
| AUD-TST-31 | Les gates déclarés par la CI sont atteignables : chaque étape appelle une commande ou un script versionné, et tous les gates Node rejoués hors du poste du mainteneur passent |
| AUD-TST-33 | Ce qui tient sur le delta : les tests ajoutés (49 cas dans 6 classes nouvelles) ont des assertions réelles, l'IHM passe 283 tests et le desktop 113 en mode strict, sans test désactivé |
| AUD-PER-14 | Les tâches planifiées sont protégées contre le chevauchement et idempotentes en base |
| AUD-PER-15 | Les appels IA sont bornés : exécuteurs dédiés à file bornée, délais maximaux, taille de réponse plafonnée, Ollama configuré à un modèle et une requête à la fois |
| AUD-PER-16 | Clients HTTP sortants : délais de connexion et de requête configurés partout, sans redirection ; caches KEV et CERT-FR avec durée de vie |
| AUD-PER-17 | Bundle de l'IHM encore léger : 240,6 kB, dont 79,0 kB gzippé, servi compressé |
| AUD-PER-23 | L'empreinte du contenu normalisé évite les versions et les événements superflus : une resynchronisation horaire d'un avis inchangé ne relance ni l'enrichissement, ni la corrélation, ni les alertes |
| AUD-PER-24 | La collecte JORF est bornée : archive de 50 Mio au plus, décompression en flux plafonnée à 500 Mio et 50 000 entrées, fichier XML de 5 Mio au plus, débit limité à 10 requêtes par minute |
| AUD-PER-36 | Garde-fous de performance actifs : nombre d'instructions SQL constant vérifié en CI pour la corrélation, les alertes et le radar, et campagne p95 versionnée sur un jeu à trois espaces, 500 000 impacts résolus et abonnements, entièrement dans la cible |
| AUD-PER-48 | Une lecture sans échéance subsiste dans LectureOsv : c'est une entrée d'archive déjà copiée sur disque, exception fermée par un test d'architecture |
| AUD-DEP-11 | npm audit argos-desktop : aucune vulnérabilité livrée ; 11 modérées (glob, minimatch : GHSA-g3hv-75wg-m249, GHSA-c859-jr93-m5j4, GHSA-c6wh-w8c3-cv3g) via electron-builder, outil de build uniquement |
| AUD-DEP-12 | argos-ui : aucune vulnérabilité dans les dépendances livrées (vue 3.5.46, vue-router 5.5.1) ; 5 modérées dans l'outillage de test (@vue/test-utils → glob/minimatch) |
| AUD-DEP-13 | Quarkus 3.40.1.2 sur le flux LTS courant (3.40) ; Java 17 compatible jusqu'à la fin des 3.x |
| AUD-DEP-16 | Conteneurisation et assemblage Compose solides : multi-étapes, JRE seul, utilisateur non root, mem_limit, restart, healthcheck PostgreSQL, ports locaux par défaut |
| AUD-DEP-17 | Configuration par profils correcte : prod sans valeurs par défaut pour la base et l'OIDC, mailer simulé seulement en dev/test, STARTTLS exigé, aucun secret réel versionné |
| AUD-DEP-18 | Licences des dépendances livrées compatibles avec ADR-0021 (MIT/Apache-2.0/BSD) ; licences restrictives uniquement dans l'outillage de build |
| AUD-DEP-23 | Le script de contrôle des licences rejoué sur des inventaires factices donne les bons codes de sortie (1 GPL ou licence absente, 2 BOM manquant, 0 conforme) |
| AUD-DEP-28 | Profil Keycloak local bien assemblé : image épinglée par version exacte, healthcheck conforme à la recette officielle (bash /dev/tcp sur le port de gestion 9000), port lié à 127.0.0.1, mémoire bornée, dépendance facultative d'Argos, scripts montés forcés en LF |
| AUD-DEP-34 | CI et Renovate en place et atteignables : actions épinglées par empreinte, jeton en lecture seule, bash -eo pipefail, gates réels (mvn clean verify avec JaCoCo, tests IHM/desktop/scripts, npm audit high, licences npm et serveur, parité de configuration, royaume, migrations, e2e sur l'image) |
| AUD-DEP-41 | Mises à jour de dépendances du 19-22/12 sans régression de sécurité : electron 45.8.2, vue 3.5.48, vue-router 5.7.6, vite 8.4.4, Playwright 1.66.1, quarkus-mcp 2.1.1, maven-artifact 3.10.3, surefire 3.7.0, ollama 0.40.24 ; actions GitHub toujours épinglées |
| AUD-DOC-13 | Liens et ancres sains dans tout le dépôt (390 fichiers, 931 liens) ; verifier-docs, avec et sans --rendu, et verifier-nommage passent à 8c6c5b3 |
| AUD-DOC-14 | Statuts des 44 ADR identiques dans les en-têtes, l'index et arc42 §9.1 |
| AUD-DOC-15 | Schéma et tâches planifiées documentés à jour : migrations V1 à V21 listées par arc42 §8.7 et D-13, treize tâches @Scheduled décrites |
| AUD-DOC-16 | e2e/README.md et argos-server/README.md exacts par rapport au code |
| AUD-DOC-17 | Contrats cités : outils MCP cohérents ; chiffres de performance et inventaire OpenSpec devenus incohérents (AUD-DOC-19, AUD-DOC-20) |
| AUD-DOC-18 | Traçabilité OpenSpec transparente : les cinq tâches ouvertes des changements archivés le 2026-11-20 portent une décision datée et une recette R-1 à R-5 |
| AUD-DOC-40 | Trois exigences des specs principales (AFF-05, PERF-02, PRF-07) n'ont pas le même texte que leur dernier delta archivé |
| AUD-DOC-64 | Le changement actif consolider-registre-adr cite 13 changements OpenSpec actifs (9 au HEAD) et deux décomptes d'archivage différents |
| AUD-DOC-65 | Le changement actif aligner-documentation-audit-2026-12-14 (0 tâche sur 17) cite des lignes et des préconditions périmées |
| AUD-DOC-66 | classement-adr.md renvoie à l'index des ADR d'un autre dépôt (minos-code-intelligence) comme source du filtre de classement |
| AUD-DEP-42 | La CI échoue désormais dès un avis modéré sur les dépendances livrées de l'IHM et du desktop (angle mort du seuil « high » refermé) |
