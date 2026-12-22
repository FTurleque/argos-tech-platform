# Constats — audit du 14/12/2026 (base c37b73dc)

15 constats restent à traiter sur 264 (0 Critique, 0 Élevée, 2 Moyennes, 13 Faibles). Les constats Documentation viennent en dernier. Source structurée : `findings.json`.

## Constats à traiter

### AUD-QUA-42 — Les trois clients de sources externes du delta (TMDB, MusicBrainz, France Travail) recopient le même squelette : Etat et Erreur identiques ligne à ligne, Sante à 90 %, Client à un tiers

| | |
|---|---|
| Sévérité | Moyenne |
| Axe | Qualité |
| Effort | M |
| Sprint | S1 |
| Prérequis | — |
| Débloque | AUD-SEC-44, AUD-QUA-43, AUD-PER-44 |

**Preuve.** Comparaison de lignes normalisées (noms de source remplacés) : EtatTmdb/EtatMusicBrainz/EtatMarcheTravail 18/18 lignes communes ; ErreurTmdb/ErreurMusicBrainz/ErreurMarcheTravail 19/19 ; Sante* 13 à 15 sur 16 ; Client* 32 à 37 sur 105-121 (ingestion/tmdb/ClientTmdb.java 219 l., ingestion/musicbrainz/ClientMusicBrainz.java 411 l., ingestion/francetravail/ClientMarcheTravail.java 247 l.). Mesure par script node ; 27 fichiers pour 3 sources.

**Impact.** Chaque correctif (délai, taille max, état de santé, motifs d'erreur) est à répéter trois fois ; une quatrième source (suite de suivre-des-entites) triplera encore la dette.

**Action.** Extraire un socle générique (état de santé, motif d'erreur, appel borné par délai et taille, limiteur) dans ingestion, ne laisser à chaque source que sa spécificité (authentification, pagination, décodage) ; garder ClientsHttpCommunsTest comme garde.

### AUD-QUA-43 — ingestion.francetravail dépend du limiteur d'ingestion.tmdb, et deux classes distinctes portent le nom LimiteurDebit

| | |
|---|---|
| Sévérité | Faible |
| Axe | Qualité |
| Effort | S |
| Sprint | S1 |
| Prérequis | AUD-QUA-42 |
| Débloque | — |

**Preuve.** ingestion/francetravail/ClientMarcheTravail.java:35 (import io.argos.ingestion.tmdb.LimiteurDebit), :61,:71 ; ingestion/tmdb/LimiteurDebit.java (38 l., débit par seconde) ; homonyme commun/securite/LimiteurDebit (par minute, utilisé par 11 classes api/mcp/audit). ModuleBoundariesTest ne voit pas cette arête interne au module.

**Impact.** Couplage entre deux sources sans rapport et risque de confusion d'import entre deux limiteurs de sémantique différente.

**Action.** Déplacer le limiteur par seconde dans ingestion (racine) sous un nom distinct (par exemple DebitSortant) et l'employer pour les trois clients (cf. AUD-QUA-42).

### AUD-QUA-44 — Plusieurs fichiers du delta sont démesurés : vues Vue de 400 à 600 lignes, services Java de 540 à 670 lignes, méthodes d'analyse XML de plus de 100 lignes

| | |
|---|---|
| Sévérité | Faible |
| Axe | Qualité |
| Effort | M |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |

**Preuve.** argos-ui/src/views/RechercheView.vue 606 l. ; mises-en-page/fantaisie/MiseEnPageFantaisie.vue 479 ; gazette/MiseEnPageGazette.vue 461 ; views/RechercheEntites.vue 400 ; views/SuiviMarche.vue 395 (aucun any ni @ts-ignore dans argos-ui/src, mesuré). Java : workspace/subscription/SubscriptionService.java 668 l., mcp/OutilsSecurite.java 544 l. (seuls fichiers > 500 l.) ; ingestion/legi/LecteurJorf.java:177 debut() 124 l., :198 texte() 103 l., :217 fin() 84 l. (LecteurJorf non modifié depuis 5be2c83). CI : scripts/signaler-fichiers-longs.mjs (signale, ne bloque pas).

**Impact.** Relecture et test de ces fichiers coûteux ; aucun défaut fonctionnel établi.

**Action.** Découper RechercheView (formulaire, résultats, filtres) et SubscriptionService par responsabilité ; ne pas toucher LecteurJorf sans besoin fonctionnel.

### AUD-SEC-43 — Depuis le correctif d'AUD-SEC-41, le contenu web reçu (jusqu'à 8 Mio) attend la place d'analyse en mémoire : la borne mémoire ne dépend plus que du nombre de comptes et de passages

| | |
|---|---|
| Sévérité | Faible |
| Axe | Sécurité |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |

**Preuve.** argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java:262-272 (recuperateur.recuperer(...) puis lireOuRetablir hors place) et :329 (places.occuper(() -> lire(...)) seul sous la place) ; signal/analyse/PlacesAnalyse.java:12-18 (R-19 : « le tas du serveur ne tient pas plusieurs analyses de contenus volumineux à la fois », mais seule l'analyse est sous la place) ; application.properties:205 (taille-max-octets=8388608), :218-219 (1 place, attente 20 s), :226 (10 collectes à la demande par minute et par compte) ; Dockerfile (JAVA_OPTS -XX:MaxRAMPercentage=60) ; compose.yaml:287 (ARGOS_MEM_LIMIT:-1g)

**Impact.** Chaque compte peut avoir une récupération en cours (DemandesParCompte) dont le tableau d'octets (jusqu'à 8 Mio) est conservé en mémoire pendant l'attente de la place (20 s au plus) ; N comptes simultanés retiennent jusqu'à N x 8 Mio, sur un tas d'environ 600 Mio, hors collectes planifiées. Risque d'OutOfMemoryError (le conteneur redémarre : ExitOnOutOfMemoryError) uniquement avec de nombreux comptes actifs (inscription libre désactivée dans le royaume livré). Non mesuré.

**Action.** Borner le nombre de contenus reçus en attente de place (jeton de récupération simultanée global, par exemple égal à analyses-simultanees-max + quelques unités) ou libérer le contenu en cas d'AnalysesOccupees ; mesurer le tas avec 20 comptes aux sources de 8 Mio.

### AUD-SEC-44 — TMDB et MusicBrainz n'exigent pas https pour leur adresse configurée, contrairement à France Travail : le jeton TMDB peut partir en clair

| | |
|---|---|
| Sévérité | Faible |
| Axe | Sécurité |
| Effort | S |
| Sprint | S1 |
| Prérequis | AUD-QUA-42 |
| Débloque | — |

**Preuve.** argos-server/src/main/java/io/argos/ingestion/tmdb/ClientTmdb.java:67-72 (base = valeur de argos.entites.tmdb.url, seul traitement : suppression des barres finales) et :151 (en-tête Authorization: Bearer <clé de lecture> envoyé à cette adresse) ; ingestion/musicbrainz/ParametresMusicBrainz.java:39-57 (aucun contrôle du schéma de argos.entites.musicbrainz.url) ; contre ingestion/francetravail/ParametresMarcheTravail.java (adresseConfiguree : https exigé, http admis seulement pour localhost, 127.0.0.1, [::1]) ; application.properties:454 (https://api.themoviedb.org/3 par défaut, surchargeable par variable d'environnement)

**Impact.** Une adresse http (faute de frappe, proxy interne, variable ARGOS_ENTITES_TMDB_URL) enverrait le jeton de lecture TMDB sur le réseau en clair. Condition : réglage par l'exploitant ; le défaut est https et compose.yaml n'expose pas cette variable. Aucune redirection n'est suivie (ClientsHttp.java, constructeur : followRedirects NEVER), ce qui limite l'effet à l'adresse configurée.

**Action.** Réutiliser le contrôle d'adresse de ParametresMarcheTravail (https, ou http vers l'hôte local seulement) pour TMDB et MusicBrainz, avec test de démarrage refusé.

### AUD-SEC-45 — Client desktop : aucune vérification de permission (setPermissionCheckHandler) ni fusibles Electron déclarés

| | |
|---|---|
| Sévérité | Faible |
| Axe | Sécurité |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |

**Preuve.** argos-desktop/src/main.js:422 (seul session.defaultSession.setPermissionRequestHandler(gestionnairePermissions)) ; recherche git grep setPermissionCheckHandler|fuse dans argos-desktop/src et argos-desktop/package.json : aucune occurrence ; argos-desktop/package.json:30-72 (aucune configuration de fusibles electron-builder)

**Impact.** Aucune faille démontrée : fenêtre en sandbox, contextIsolation, nodeIntegration=false, navigation et ouverture de liens filtrées (fenetre.js:66-86, 104-110, 198-232), IPC gardés par l'émetteur (canaux.js:52-54 et :95), CSP stricte (ui-protocol.js:18-37) ; seul l'IHM embarquée charge du contenu. L'absence de gestionnaire de vérification et de fusibles (RunAsNode, NodeOptions, intégrité asar) réduit seulement la défense en profondeur si un contenu non maîtrisé était un jour chargé ou si l'installation locale était modifiée.

**Action.** Ajouter session.setPermissionCheckHandler refusant tout sauf notifications, et désactiver les fusibles inutiles (RunAsNode, EnableNodeOptionsEnvironmentVariable, EnableNodeCliInspectArguments) à l'empaquetage.

### AUD-TST-40 — Un parcours E2E attend 5 secondes fixes pour constater une absence d'alerte

| | |
|---|---|
| Sévérité | Faible |
| Axe | Tests |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |

**Preuve.** e2e/tests/chaine-automatisee.spec.ts:154 (await page.waitForTimeout(5_000)) puis :155 (expect alertePour(...) undefined) ; seule attente fixe de e2e/tests (git grep waitForTimeout -- e2e).

**Impact.** Test lent (5 s) et peu probant : une alerte produite après 5 s passerait inaperçue ; le commentaire :153 l'admet (« un délai court suffit »).

**Action.** Attendre l'état déterministe qui suit l'enregistrement des impacts (expect.poll sur la file d'alertes vide ou compteur de traitement) au lieu d'un délai.

### AUD-PER-44 — La collecte MusicBrainz n'a aucun plafond de durée de passage : jusqu'à 70 requêtes à 1 par seconde par entité, entités traitées une à une

| | |
|---|---|
| Sévérité | Faible |
| Axe | Performance |
| Effort | S |
| Sprint | S1 |
| Prérequis | AUD-QUA-42 |
| Débloque | — |

**Preuve.** entites/CollecteMusique.java:51,54 (CREDITS_MAX=50, SOUS_LABELS_MAX=5), :147-148,:154-161 (parcourir jusqu'à pages-max=10 par ressource ; application.properties:480), :105 (boucle sur toutes les entités suivies via PassageCollecte.parcourir, sans budget de temps) ; intervalle PT1S (application.properties:475) ; cadence 6 h (:483) ; @Scheduled SKIP (CollecteMusique.java:88). Pires cas : artiste ≈ 10+10+1+50 = 71 requêtes (≈ 71 s), label ≈ 10+1+5×10 = 61. Contraste : argos.veille-web.duree-max-passage=PT4M (application.properties:223) et argos.activite.duree-max-passage=PT50M (:311). Bornes atténuantes : ORDER BY parutions_collectees_le NULLS FIRST (CollecteMusique.java:111-113), cache de 30 jours annoncé (commit cdb26126, ingestion/musicbrainz/StockCacheMusicBrainz.java:27).

**Impact.** Au-delà de quelques centaines d'artistes suivis, un passage dépasse la cadence de 6 h (le suivant est ignoré par SKIP) ; l'ordre d'ancienneté évite la famine mais retarde les nouveautés.

**Action.** Ajouter argos.entites.musicbrainz.duree-max-passage sur le modèle de veille-web (ne plus commencer d'entité passé le délai) et une jauge du retard de collecte.

### AUD-PER-45 — La recherche d'entités relit jusqu'à 5 000 copies locales et normalise chaque nom en Java à chaque requête

| | |
|---|---|
| Sévérité | Faible |
| Axe | Performance |
| Effort | M |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |

**Preuve.** entites/RechercheEntites.java:51 (COPIES_MAX = 5000), :129-133 (SELECT identifiant, nom, alias FROM entite … ORDER BY nom LIMIT ?, puis filtre correspond() en mémoire avec TexteComparable.normaliser), :141-150 (fiches de médias et d'univers parcourues en entier) ; limite de débit par compte : api/LimiteDebitEntitesTest.java ; commentaire :48-50 (la conservation borne la table).

**Impact.** Coût proportionnel à la table (jusqu'à 5 000 lignes + alias) par recherche ; résultats tronqués au-delà de 5 000 copies sans indication. Non mesuré.

**Action.** Filtrer en base (colonne nom normalisé + index trigramme, ou unaccent/ILIKE) puis LIMIT ; ou mesurer le p95 avec 5 000 entités avant d'agir.

### AUD-PER-46 — Le portail charge toutes ses vues dans un seul paquet : aucune importation dynamique, aucun découpage Vite

| | |
|---|---|
| Sévérité | Faible |
| Axe | Performance |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |

**Preuve.** argos-ui/src/router.ts : 22 importations statiques de vues (git grep "^import .*View"), 0 import() ; argos-ui/vite.config.ts:11-14 (build : target es2022, sourcemap false ; ni manualChunks ni seuil de taille). Taille du paquet non mesurée (build non lancé).

**Impact.** Le premier chargement paie le code de toutes les vues (dont RechercheView 606 l. et les quatre mises en page) ; effet à mesurer avant de conclure.

**Action.** Mesurer npm run build (taille de dist/assets), puis passer les vues rares (exploitation, espaces, recherche) en component: () => import(...) et fixer un budget de taille vérifié en CI.

### AUD-DEP-38 — Les preuves d'exploitation sur NAS et depuis un second poste (recettes R-6, R-6b, R-7) ne sont toujours pas faites

| | |
|---|---|
| Sévérité | Faible |
| Axe | Dépendances |
| Effort | M |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |

**Preuve.** openspec/changes/recetter-deploiement-nas-et-postes/tasks.md:17 (« - [ ] 2.1 Recette R-7 depuis un second poste du réseau » non cochée) ; docs/deploiement/recette-poste.md:12-13 (R-6 et R-6b « à rejouer sur le NAS ») ; openspec/changes/archive/2026-12-09-exiger-https-portail-distant/tasks.md:33 (4.2 reportée sur cette recette) ; docs/deploiement/synology-et-pc.md:169 (accès distant en https exigé, ACC-16)

**Impact.** Le durcissement (HTTPS obligatoire hors localhost, proxy Keycloak X-Forwarded, KC_PROXY_HEADERS: xforwarded dans compose.yaml:156, chiffrement des sauvegardes) n'est vérifié que sur un PC Windows en pile isolée ; une erreur de configuration du proxy ou de la restauration sur le NAS ne serait détectée qu'à l'usage. Sans exploitation à distance connue.

**Action.** Jouer R-7 depuis un second poste en HTTPS, puis R-6 et R-6b sur le NAS, et consigner les constats datés dans recette-poste.md.

### AUD-DOC-54 — Les inventaires d'interfaces sortantes d'arc42 et des diagrammes omettent France Travail (aucune frontière de confiance pour son secret OAuth2) et, selon les documents, MusicBrainz et TMDB

| | |
|---|---|
| Sévérité | Moyenne |
| Axe | Documentation |
| Effort | S |
| Sprint | S3 |
| Prérequis | — |
| Débloque | — |

**Preuve.** docs/architecture/arc42/03-contexte-perimetre.md:23-31 (liste « Hors frontière ARGOS » sans TMDB, MusicBrainz ni France Travail) et :50-58 (tableau §3.3 : TMDB présent à la ligne 52, MusicBrainz et France Travail absents) ; docs/architecture/diagrams/d-11-deploiement-cible.md:34 (sources publiques sans TMDB, MusicBrainz, France Travail) ; docs/architecture/diagrams/d-12-frontieres-confiance.md:12-13,76-77 (T = TMDB et MB = MusicBrainz, frontières B13 et B14 ; aucune frontière pour France Travail) ; docs/architecture/arc42/01-introduction-objectifs.md:56-57 (périmètre sans entités ni baromètres). Code : argos-server/src/main/java/io/argos/ingestion/francetravail/ClientMarcheTravail.java (OAuth2 client_credentials), .env.example:156-161, compose.yaml:272-277, ADR-0046 Accepté. Seuls arc42/05 et arc42/08 décrivent France Travail.

**Impact.** L'analyse de sécurité (D-12) et la vue contexte ne montrent pas un flux sortant qui porte un identifiant et un secret client : un lecteur ne voit ni la frontière, ni ses mesures (jeton, débit, redirections). L'inventaire des interfaces sortantes n'est plus la source qu'il prétend être, la même lacune qu'AUD-DOC-49 avait relevée pour data.culture.gouv.fr.

**Action.** Ajouter France Travail (frontière B15 : secret OAuth2, adresses configurées, aucune redirection, débit) et MusicBrainz à arc42 §3.1 et §3.3, TMDB, MusicBrainz et France Travail à d-11:34 et au périmètre de §1.5 ; faire contrôler la liste par inventaires-docs.mjs (une interface sortante par propriété argos.*.url).

### AUD-DOC-55 — arc42 §5.4.6 donne ADR-0046 comme « Proposé » alors qu'il est Accepté partout ailleurs, et l'ADR garde « acceptation de l'ADR à venir »

| | |
|---|---|
| Sévérité | Faible |
| Axe | Documentation |
| Effort | S |
| Sprint | S3 |
| Prérequis | — |
| Débloque | — |

**Preuve.** docs/architecture/arc42/05-vue-blocs.md:309 (titre « ADR-0046 — proposé ») et :311 (« ADR-0046 est `Proposé` ») contre docs/architecture/adr/0046-profil-emploi-et-indicateurs-officiels.md:10 (Statut : Accepté), docs/architecture/adr/README.md:76, docs/architecture/arc42/09-decisions.md:57, docs/specifications/profil-emploi.md:8, docs/specifications/catalogue-sujets.md:31. ADR-0046:12 (Décideurs) dit « acceptation de l'ADR à venir » alors que son Statut est Accepté (date 2026-11-29). `node scripts/statuts-docs.mjs` ne signale rien.

**Impact.** Deux statuts contradictoires pour une même décision dans la documentation d'architecture ; CLAUDE.md:34 traite un ADR Proposé comme une simple proposition, donc la section 5.4.6 peut conduire à écarter une décision acceptée.

**Action.** Remplacer « proposé/Proposé » par « Accepté » en arc42/05:309 et :311, corriger la ligne Décideurs d'ADR-0046, et faire reconnaître par statuts-docs.mjs la forme « est `Proposé` » après un lien d'ADR dans la prose et les titres.

### AUD-DOC-56 — Le README racine, le README d'architecture et arc42 §1 annoncent 20 spécifications principales (22 au HEAD) et le statut omet les capacités récentes

| | |
|---|---|
| Sévérité | Faible |
| Axe | Documentation |
| Effort | S |
| Sprint | S3 |
| Prérequis | — |
| Débloque | — |

**Preuve.** README.md:16, docs/architecture/README.md:9 et docs/architecture/arc42/01-introduction-objectifs.md:15 (« 20 spécifications principales ») ; ls openspec/specs : 22 dossiers portant spec.md (a-propos-aide, affichage-personnalise, catalogue-sujets, entites-suivies et profil-artiste en font partie), plus profil-emploi en fiche (docs/specifications/profil-emploi.md) et en changement actif barometres-emploi ; README.md:15-17 et :19-27 ne citent ni les entités suivies (cinéma, musique), ni les sujets, ni les baromètres emploi, ni le thème d'affichage, ni TMDB, MusicBrainz et France Travail.

**Impact.** Chiffre faux dans le point d'entrée du dépôt et dans deux documents d'architecture ; le lecteur sous-estime le périmètre livré (le registre docs/specifications/README.md, lui, est à jour).

**Action.** Remplacer le décompte par un renvoi au registre (ou 22), compléter la liste des capacités du README et ajouter les services externes optionnels ; faire contrôler le nombre par inventaires-docs.mjs.

### AUD-DOC-57 — Le guide de déploiement dit que .env.example ne porte pas encore les variables TMDB, MusicBrainz et France Travail : il les porte

| | |
|---|---|
| Sévérité | Faible |
| Axe | Documentation |
| Effort | S |
| Sprint | S3 |
| Prérequis | — |
| Débloque | — |

**Preuve.** docs/deploiement/synology-et-pc.md:542 (« .env.example ne la porte pas encore », ARGOS_ENTITES_TMDB_CLE), :550 (ARGOS_ENTITES_MUSICBRAINZ_CONTACT) et :567 (France Travail) contre .env.example:151 (ARGOS_ENTITES_TMDB_CLE), :153 (ARGOS_ENTITES_MUSICBRAINZ_CONTACT), :156-161 (ARGOS_EMPLOI_FRANCETRAVAIL_*) et compose.yaml:262-277 (variables transmises au conteneur argos).

**Impact.** L'exploitant cherche en vain ou recopie à la main des variables déjà prévues ; la phrase contredit aussi le contrôle de parité de verifier-configuration.mjs que le même guide cite (synology-et-pc.md:446).

**Action.** Remplacer la parenthèse par « renseignez-la dans .env (modèle .env.example:151) » aux trois endroits ; documenter ARGOS_ENTITES_MUSICBRAINZ_CADENCE et ARGOS_CONSERVATION_CACHE_MUSICBRAINZ dans .env.example si l'exploitant doit pouvoir les régler.

## Constats fermés

Fermés depuis le 05/12 (vérifiés à c37b73dc) : 41 constats du stock du 05/12, dont 4 avec réserve. Les autres constats fermés des audits précédents restent dans `findings.json`.

| Identifiant | Sévérité | Statut | Titre | Réserve |
|---|---|---|---|---|
| AUD-QUA-38 | Élevée | Fermé avec réserve | La connexion au portail web échoue depuis tout autre poste en HTTP : le défi PKCE emploie crypto.subtle, absent hors contexte sécurisé | La connexion depuis un second poste (recette R-7) n'a pas été rejouée de bout en bout. |
| AUD-QUA-31 | Moyenne | Fermé | Un signal peut sortir de la file de corrélation sans être corrélé, avec le journal pour seule trace : mise en file hors transaction, aucun rattrapage, abandon après huit tentatives (contre COR-14) |  |
| AUD-QUA-39 | Moyenne | Fermé | L’outil MCP get_regulatory_changes renvoie un résumé produit par l’IA sans la mention « produit par l’IA » exigée par IAG-05 |  |
| AUD-SEC-41 | Moyenne | Fermé | Une seule place d'analyse pour toute la veille web : un compte qui collecte 10 fois par minute des sources lentes (10 s chacune) l'occupe en continu |  |
| AUD-TST-34 | Moyenne | Fermé avec réserve | La garde de version a cassé l'essai de sauvegarde et de restauration : scripts/essai-sauvegarde-restauration.sh copie compose.yaml sans verifier-version-donnees.sh, et postgres ne démarre plus | L'essai de sauvegarde et de restauration n'a pas été lancé pendant cet audit. |
| AUD-PER-39 | Moyenne | Fermé | La purge des versions d'avis fait parcourir signal en entier pour chaque version supprimée : signal.current_version_id n'est pas indexé |  |
| AUD-ARC-27 | Faible | Fermé | Le module technique execution porte un enregistrement métier des files de signaux (SignalEnAttente) avec sa lecture JDBC |  |
| AUD-ARC-29 | Faible | Fermé | La couche api porte désormais une règle métier : FaitsSource recalcule l’atteinte des versions (MatchRules) et rédige la consigne de mise à jour, contre arc42 §5 |  |
| AUD-QUA-32 | Faible | Fermé | Une erreur imprévue dans une règle de purge arrête les suivantes : EXP-24 demande de poursuivre, ADR-0041 accepté demande de remonter l’erreur |  |
| AUD-QUA-33 | Faible | Fermé | La frontière d'erreur est écrite de deux façons et la forme manuelle classe une panne d'accès aux données en erreur imprévue |  |
| AUD-QUA-34 | Faible | Fermé | Deux clauses d’erreur restent non tenues : pile journalisée deux fois sur deux chemins de fond, cause d’une IOException perdue au chargement du catalogue |  |
| AUD-QUA-35 | Faible | Fermé | Le composant PaginationListe introduit par le delta n'est repris que par deux listes, la pagination restant recopiée dans trois autres écrans |  |
| AUD-QUA-40 | Faible | Fermé | Deux commentaires du code disent l’import planifié des inventaires désactivé dans la pile E2E, qui l’exécute toutes les cinq secondes |  |
| AUD-QUA-41 | Faible | Fermé | Un contenu gzip dont la forme compressée dépasse 8 Mio est tronqué par le transport puis refusé comme « erreur réseau » au lieu de « contenu trop volumineux » |  |
| AUD-TST-35 | Faible | Fermé | Les tests des hooks de l’assistant (gardes des commandes, des écritures et des secrets) ne sont exécutés par aucun job de la CI |  |
| AUD-TST-36 | Faible | Fermé | L’écran « Intégrité des impacts » et les listes paginées du radar sont livrés sans parcours E2E ni mesure d’accessibilité |  |
| AUD-TST-37 | Faible | Fermé | verifier-docs ne contrôle les ancres de méthode que sous la forme chemin.java#méthode : 19 des 22 citations Classe#méthode de la documentation vivante lui échappent |  |
| AUD-TST-39 | Faible | Fermé | Le nombre de requêtes de « Ma veille » n’est gardé par aucun test alors que les faits de la source y ajoutent deux lectures |  |
| AUD-PER-37 | Faible | Fermé | « Ma veille » tronque en silence les fiches réglementaires au-delà de 200 et annonce un total faux |  |
| AUD-PER-40 | Faible | Fermé | L'outil MCP check_dependency rend toutes les failles d'un paquet sans borne et lit les signaux un par un |  |
| AUD-PER-41 | Faible | Fermé | La liste des invitations d’un espace rend tout l’historique, sans page ni purge |  |
| AUD-PER-42 | Faible | Fermé | La borne de contenu web passe de 2 à 8 Mio alors qu’une récupération copie le contenu quatre fois en mémoire avant même l’arbre ROME |  |
| AUD-PER-43 | Faible | Fermé avec réserve | « Ma veille » réanalyse à chaque consultation jusqu’à 20 000 caractères de Markdown par avis, soit jusqu’à 4 millions de caractères pour une page de 200 éléments, sans mesure | Le p95 de « Ma veille » n'a pas été remesuré. |
| AUD-DEP-03 | Faible | Fermé | L’essai de restauration n’est exécuté par aucun job et ne démarre plus |  |
| AUD-DEP-33 | Faible | Fermé | Quatre changements OpenSpec fusionnés restent actifs, et la spec d’inventaire cite une exigence qu’elle ne contient pas |  |
| AUD-DEP-36 | Faible | Fermé | L'override tar 8.0.5 impose une majeure hors de la plage d'electron-builder et de node-gyp, sans qu'aucun empaquetage ne l'ait exercée |  |
| AUD-DEP-37 | Faible | Fermé | La version 0.2.0 du client desktop, que le guide demande d’installer avec le serveur, n’est pas publiée : sa publication attend une approbation depuis le 01/12 |  |
| AUD-DOC-41 | Moyenne | Fermé | La sécurité et les droits sont décrits à tort : frontières de confiance, politiques RLS, rôles d’espace, défaut SMTP |  |
| AUD-DOC-42 | Moyenne | Fermé | arc42 §8 n’est pas à jour des migrations : les traitements techniques y tournent sous le propriétaire des tables (état d’avant V22) et le retour arrière omet des objets |  |
| AUD-DOC-43 | Moyenne | Fermé | Des procédures d’installation, d’exploitation et de test sont inapplicables ou incomplètes telles qu’écrites : clé de chiffrement, fournisseur d’identité local, tests de bout en bout |  |
| AUD-DOC-44 | Moyenne | Fermé | Des fiches de spécification présentent comme absent, à faire ou ouvert ce qui est livré ou tranché |  |
| AUD-DOC-46 | Moyenne | Fermé | arc42, ses diagrammes et le dossier qualité décrivent des comportements, des éléments ou un état de livraison que le code dément |  |
| AUD-DOC-47 | Moyenne | Fermé | Des fiches de spécification décrivent un comportement que le code ne suit plus, dont la mention IA par MCP |  |
| AUD-DOC-07 | Faible | Fermé | La fiche profils-veille dit de nouveau en attente la tâche 3.3, cochée |  |
| AUD-DOC-45 | Faible | Fermé | Des ADR acceptés gardent des notes de conséquences, de validation ou de traçabilité dépassées |  |
| AUD-DOC-48 | Faible | Fermé | Des preuves de test et des matrices de traçabilité citent des méthodes ou des classes absentes ou déplacées |  |
| AUD-DOC-49 | Faible | Fermé | Des inventaires et des listes de contrôles sont incomplets ou faux (interfaces sortantes, diagrammes, contrôles de la CI et de verifier-docs) |  |
| AUD-DOC-50 | Faible | Fermé | Les documents des quatre changements actifs gardent « à écrire », des statuts « Proposé » et des tests cités dans des classes qui ne les portent pas |  |
| AUD-DOC-51 | Faible | Fermé avec réserve | Le numéro ADR-0043 manque à l'index et à arc42 §9.1 sans réservation ni explication, alors que 0044 à 0046 sont fusionnés | Le texte qui consigne le trou ADR-0043 nomme un worktree local non versionné. |
| AUD-DOC-52 | Faible | Fermé | Les nouveaux changements de spécification citent des classes de test « étendues » qui n'existent pas, et enrichir-ma-veille garde « à écrire » pour PRF-11 livrée |  |
| AUD-DOC-53 | Faible | Fermé | Deux apports du delta ne sont décrits par aucun document : l'instance unique du client desktop et la licence de commonmark au tableau des licences livrées |  |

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
| AUD-DEP-11 | npm audit argos-desktop : aucune vulnérabilité livrée ; 11 modérées (glob, minimatch : GHSA-g3hv-75wg-m249, GHSA-c859-jr93-m5j4, GHSA-c6wh-w8c3-cv3g) via electron-builder, outil de build uniquement |
| AUD-DEP-12 | argos-ui : aucune vulnérabilité dans les dépendances livrées (vue 3.5.46, vue-router 5.5.1) ; 5 modérées dans l'outillage de test (@vue/test-utils → glob/minimatch) |
| AUD-DEP-13 | Quarkus 3.40.1.2 sur le flux LTS courant (3.40) ; Java 17 compatible jusqu'à la fin des 3.x |
| AUD-DEP-16 | Conteneurisation et assemblage Compose solides : multi-étapes, JRE seul, utilisateur non root, mem_limit, restart, healthcheck PostgreSQL, ports locaux par défaut |
| AUD-DEP-17 | Configuration par profils correcte : prod sans valeurs par défaut pour la base et l'OIDC, mailer simulé seulement en dev/test, STARTTLS exigé, aucun secret réel versionné |
| AUD-DEP-18 | Licences des dépendances livrées compatibles avec ADR-0021 (MIT/Apache-2.0/BSD) ; licences restrictives uniquement dans l'outillage de build |
| AUD-DEP-23 | Le script de contrôle des licences rejoué sur des inventaires factices donne les bons codes de sortie (1 GPL ou licence absente, 2 BOM manquant, 0 conforme) |
| AUD-DEP-28 | Profil Keycloak local bien assemblé : image épinglée par version exacte, healthcheck conforme à la recette officielle (bash /dev/tcp sur le port de gestion 9000), port lié à 127.0.0.1, mémoire bornée, dépendance facultative d'Argos, scripts montés forcés en LF |
| AUD-DEP-34 | CI et Renovate en place et atteignables : actions épinglées par empreinte, jeton en lecture seule, bash -eo pipefail, gates réels (mvn clean verify avec JaCoCo, tests IHM/desktop/scripts, npm audit high, licences npm et serveur, parité de configuration, royaume, migrations, e2e sur l'image) |
| AUD-DOC-13 | Liens et ancres sains dans tout le dépôt (390 fichiers, 931 liens) ; verifier-docs, avec et sans --rendu, et verifier-nommage passent à 8c6c5b3 |
| AUD-DOC-14 | Statuts des 44 ADR identiques dans les en-têtes, l'index et arc42 §9.1 |
| AUD-DOC-15 | Schéma et tâches planifiées documentés à jour : migrations V1 à V21 listées par arc42 §8.7 et D-13, treize tâches @Scheduled décrites |
| AUD-DOC-16 | e2e/README.md et argos-server/README.md exacts par rapport au code |
| AUD-DOC-17 | Contrats cités : outils MCP cohérents ; chiffres de performance et inventaire OpenSpec devenus incohérents (AUD-DOC-19, AUD-DOC-20) |
| AUD-DOC-18 | Traçabilité OpenSpec transparente : les cinq tâches ouvertes des changements archivés le 2026-11-20 portent une décision datée et une recette R-1 à R-5 |
| AUD-DOC-40 | Trois exigences des specs principales (AFF-05, PERF-02, PRF-07) n'ont pas le même texte que leur dernier delta archivé |
