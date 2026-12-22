# Constats — audit du 19/12/2026 (base d2566f73)

14 constats restent à traiter sur 276 (0 Critique, 0 Élevée, 2 Moyennes, 12 Faibles). Les constats Documentation viennent en dernier. Source structurée : `findings.json`.

## Constats à traiter

### AUD-PER-47 — La lecture du corps d'une réponse n'a aucune échéance pour neuf appelants de LectureBornee.octets, dont les trois sources externes (TMDB, MusicBrainz, France Travail) : un serveur qui s'arrête après les en-têtes bloque la tâche planifiée

| | |
|---|---|
| Sévérité | Moyenne |
| Axe | Performance, Sécurité |
| Effort | S |
| Sprint | S1 |
| Prérequis | — |
| Débloque | — |
| Fusionné avec | AUD-SEC-46 |

**Preuve.** commun/http/LectureBornee.java : deux formes d'octets ; seule la forme avec échéance (octets(flux, tailleMax, Duration), fil de minuterie qui ferme le flux) est employée par aigateway/heimdall/FournisseurHeimdall.java:212 et aigateway/ollama/FournisseurOllama.java:100. La forme sans échéance est employée par ingestion/AppelBorne.java:109 (socle des trois sources), ingestion/HttpSourceClient.java:65,73,81, ingestion/legi/ArchivesJorf.java:155, ingestion/osv/LectureOsv.java:165, releaseradar/ClientEndoflife.java:101, scm/ForgeHttp.java:76, vulnintel/EnrichmentHttp.java:67. git grep -nE "readTimeout|orTimeout|completeOnTimeout" argos-server/src/main/java : aucun résultat ; le délai d'une requête java.net.http ne couvre que l'attente des en-têtes (Javadoc de LectureBornee.java). Le constat est déjà consigné « laissé en suite » dans openspec/changes/archive/2026-12-18-mutualiser-clients-sources-externes/tasks.md (Relectures) ; PassageCollecte ne contrôle l'échéance qu'avant chaque entité (PassageCollecte.java:60). ‖ Vu aussi par l'axe Sécurité (AUD-SEC-46) : argos-server/src/main/java/io/argos/ingestion/AppelBorne.java:108-109 (LectureBornee.octets(flux, tailleMax), forme sans échéance) ; commun/http/LectureBornee.java:19-22 et :56-73 (la javadoc établit que le délai java.net.http ne couvre que l'attente des en-têtes et fournit la forme avec échéance) ; la forme avec échéance n'est utilisée que par aigateway/heimdall/FournisseurHeimdall.java:212 et aigateway/ollama/FournisseurOllama.java:100 ; AppelBorne est utilisé par ClientTmdb, ClientMusicBrainz, ClientMarcheTravail (socle ENT-19)

**Impact.** Une source qui répond 200 puis cesse d'émettre garde le fil de la collecte sans limite ; avec concurrentExecution=SKIP, les passages suivants de cette tâche sont ignorés jusqu'au redémarrage, sans alerte (la jauge de retard de MusicBrainz ne se relève qu'en fin de passage). Contredit la lecture de AUD-PER-16 (« délais configurés partout »). Aucune occurrence observée : risque d'exploitation, non prouvé en production. ‖ Un serveur (ou un intermédiaire) qui envoie les en-têtes puis distille le corps garde le fil appelant bloqué sans fin, malgré le délai configuré. Condition : source compromise, usurpée ou mandataire défaillant ; les adresses sont fixées par l'exploitant et en https hors boucle locale. Effet : fils de requête ou de tâche planifiée retenus (recherche d'entités limitée à 60 requêtes par minute et par compte, collectes planifiées). Non mesuré.

**Action.** Passer une échéance à LectureBornee.octets dans AppelBorne (déjà sous une configuration de délai par source) puis dans les autres appelants, en réutilisant la minuterie existante ; test avec un serveur simulé qui retient le corps (modèle : FournisseurHeimdallTest) ; amender AUD-PER-16.

### AUD-TST-41 — Le changement qui retire l'attente fixe du parcours E2E est livré sans la campagne E2E complète ni la durée de l'étape relevées (tâche 5.3 non cochée)

| | |
|---|---|
| Sévérité | Faible |
| Axe | Tests |
| Effort | S |
| Sprint | S1 |
| Prérequis | — |
| Débloque | — |
| Fusionné avec | — |

**Preuve.** openspec/changes/decouper-fichiers-et-attente-e2e/tasks.md : « - [ ] 5.3 Campagne E2E complète (npm --prefix e2e test, ou job E2E de la pull request), dont chaine-automatisee.spec.ts, recherche.spec.ts et desktop/recherche.spec.ts… durée de l'étape de l'abonnement suspendu relevée » ; seules preuves : parcours chaine-automatisee seul vert en local (49,4 s) et recherche.spec.ts portail-web ; le parcours desktop de la recherche découpée n'est pas rejoué dans ce changement. Même défaut mineur : charger-vues-ihm-a-la-demande/tasks.md 5.4 (maquettes) non cochée.

**Impact.** Les statuts « Fermé » d'AUD-QUA-44 et AUD-TST-40 reposent sur des preuves locales partielles pour la partie E2E ; une régression du parcours desktop de la recherche découpée ne serait vue que par le job de la PR.

**Action.** Cocher 5.3 après lecture du job E2E de la PR (durée de l'étape comprise) ou consigner l'écart, puis archiver le changement sur demande.

### AUD-DEP-38 — Les preuves d'exploitation sur NAS et depuis un second poste (recettes R-6, R-6b, R-7) ne sont toujours pas faites

| | |
|---|---|
| Sévérité | Faible |
| Axe | Dépendances |
| Effort | M |
| Sprint | S1 |
| Prérequis | AUD-DEP-40 |
| Débloque | — |
| Fusionné avec | — |

**Preuve.** openspec/changes/recetter-deploiement-nas-et-postes/tasks.md:17 (« - [ ] 2.1 Recette R-7 depuis un second poste du réseau » non cochée) ; docs/deploiement/recette-poste.md:12-13 (R-6 et R-6b « à rejouer sur le NAS ») ; openspec/changes/archive/2026-12-09-exiger-https-portail-distant/tasks.md:33 (4.2 reportée sur cette recette) ; docs/deploiement/synology-et-pc.md:169 (accès distant en https exigé, ACC-16)

**Impact.** Le durcissement (HTTPS obligatoire hors localhost, proxy Keycloak X-Forwarded, KC_PROXY_HEADERS: xforwarded dans compose.yaml:156, chiffrement des sauvegardes) n'est vérifié que sur un PC Windows en pile isolée ; une erreur de configuration du proxy ou de la restauration sur le NAS ne serait détectée qu'à l'usage. Sans exploitation à distance connue.

**Action.** Jouer R-7 depuis un second poste en HTTPS, puis R-6 et R-6b sur le NAS, et consigner les constats datés dans recette-poste.md.

### AUD-DEP-40 — npm audit du desktop signale 2 vulnérabilités modérées dans une dépendance d'exécution (electron-updater, semver 7.7.4 : ReDoS GHSA-rfgr-cjwv-66j6) que le seuil de la CI (high) ne voit pas

| | |
|---|---|
| Sévérité | Faible |
| Axe | Dépendances |
| Effort | S |
| Sprint | S1 |
| Prérequis | — |
| Débloque | AUD-DEP-38 |
| Fusionné avec | — |

**Preuve.** commande `npm audit --omit=dev` dans argos-desktop le 2026-12-19 : « 2 moderate severity vulnerabilities » (semver 7.0.0-7.8.5 sous node_modules/electron-updater/node_modules/semver, lock : 7.7.4 ; electron-updater 6.8.12 dans le lock) ; .github/workflows/integration-continue.yml:31 (NPM_AUDIT_NIVEAU: high) et :135 ; argos-desktop/src/main.js:401 (electron-updater chargé dans l'application empaquetée) ; le constat AUD-DEP-11 du 14/12 notait « aucune vulnérabilité livrée » pour le desktop. argos-ui et e2e : 0 vulnérabilité.

**Impact.** Déni de service par expression régulière dans l'analyse de plages de versions de semver. Atteignabilité depuis electron-updater non démontrée : il analyse les versions du fichier latest*.yml publié par le mainteneur sur GitHub Releases, donc pas d'entrée d'un tiers connue. La CI reste verte, l'écart n'est visible qu'à la main.

**Action.** Forcer semver >= 7.8.6 sous electron-updater (overrides d'argos-desktop/package.json, comme déjà fait pour tar) ou attendre la montée d'electron-updater par Renovate ; ne pas appliquer `npm audit fix --force` (rétrograde electron-updater en 6.6.8). Envisager un seuil moderate pour les dépendances livrées.

### AUD-DOC-54 — Les inventaires d'interfaces sortantes d'arc42 et des diagrammes omettent France Travail (aucune frontière de confiance pour son secret OAuth2) et, selon les documents, MusicBrainz et TMDB

| | |
|---|---|
| Sévérité | Moyenne |
| Axe | Documentation |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |
| Fusionné avec | — |

**Preuve.** docs/architecture/arc42/03-contexte-perimetre.md:23-31 (liste « Hors frontière ARGOS » sans TMDB, MusicBrainz ni France Travail) et :50-58 (tableau §3.3 : TMDB présent à la ligne 52, MusicBrainz et France Travail absents) ; docs/architecture/diagrams/d-11-deploiement-cible.md:34 (sources publiques sans TMDB, MusicBrainz, France Travail) ; docs/architecture/diagrams/d-12-frontieres-confiance.md:12-13,76-77 (T = TMDB et MB = MusicBrainz, frontières B13 et B14 ; aucune frontière pour France Travail) ; docs/architecture/arc42/01-introduction-objectifs.md:56-57 (périmètre sans entités ni baromètres). Code : argos-server/src/main/java/io/argos/ingestion/francetravail/ClientMarcheTravail.java (OAuth2 client_credentials), .env.example:156-161, compose.yaml:272-277, ADR-0046 Accepté. Seuls arc42/05 et arc42/08 décrivent France Travail.

**Impact.** L'analyse de sécurité (D-12) et la vue contexte ne montrent pas un flux sortant qui porte un identifiant et un secret client : un lecteur ne voit ni la frontière, ni ses mesures (jeton, débit, redirections). L'inventaire des interfaces sortantes n'est plus la source qu'il prétend être, la même lacune qu'AUD-DOC-49 avait relevée pour data.culture.gouv.fr.

**Action.** Ajouter France Travail (frontière B15 : secret OAuth2, adresses configurées, aucune redirection, débit) et MusicBrainz à arc42 §3.1 et §3.3, TMDB, MusicBrainz et France Travail à d-11:34 et au périmètre de §1.5 ; faire contrôler la liste par inventaires-docs.mjs (une interface sortante par propriété argos.*.url).

### AUD-DOC-55 — arc42 §5.4.6 donne ADR-0046 comme « Proposé » alors qu'il est Accepté partout ailleurs, et l'ADR garde « acceptation de l'ADR à venir »

| | |
|---|---|
| Sévérité | Faible |
| Axe | Documentation |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |
| Fusionné avec | — |

**Preuve.** docs/architecture/arc42/05-vue-blocs.md:309 (titre « ADR-0046 — proposé ») et :311 (« ADR-0046 est `Proposé` ») contre docs/architecture/adr/0046-profil-emploi-et-indicateurs-officiels.md:10 (Statut : Accepté), docs/architecture/adr/README.md:76, docs/architecture/arc42/09-decisions.md:57, docs/specifications/profil-emploi.md:8, docs/specifications/catalogue-sujets.md:31. ADR-0046:12 (Décideurs) dit « acceptation de l'ADR à venir » alors que son Statut est Accepté (date 2026-11-29). `node scripts/statuts-docs.mjs` ne signale rien.

**Impact.** Deux statuts contradictoires pour une même décision dans la documentation d'architecture ; CLAUDE.md:34 traite un ADR Proposé comme une simple proposition, donc la section 5.4.6 peut conduire à écarter une décision acceptée.

**Action.** Remplacer « proposé/Proposé » par « Accepté » en arc42/05:309 et :311, corriger la ligne Décideurs d'ADR-0046, et faire reconnaître par statuts-docs.mjs la forme « est `Proposé` » après un lien d'ADR dans la prose et les titres.

### AUD-DOC-56 — Le README racine, le README d'architecture et arc42 §1 annoncent 20 spécifications principales (22 au HEAD) et le statut omet les capacités récentes

| | |
|---|---|
| Sévérité | Faible |
| Axe | Documentation |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |
| Fusionné avec | — |

**Preuve.** README.md:16, docs/architecture/README.md:9 et docs/architecture/arc42/01-introduction-objectifs.md:15 (« 20 spécifications principales ») ; ls openspec/specs : 22 dossiers portant spec.md (a-propos-aide, affichage-personnalise, catalogue-sujets, entites-suivies et profil-artiste en font partie), plus profil-emploi en fiche (docs/specifications/profil-emploi.md) et en changement actif barometres-emploi ; README.md:15-17 et :19-27 ne citent ni les entités suivies (cinéma, musique), ni les sujets, ni les baromètres emploi, ni le thème d'affichage, ni TMDB, MusicBrainz et France Travail.

**Impact.** Chiffre faux dans le point d'entrée du dépôt et dans deux documents d'architecture ; le lecteur sous-estime le périmètre livré (le registre docs/specifications/README.md, lui, est à jour).

**Action.** Remplacer le décompte par un renvoi au registre (ou 22), compléter la liste des capacités du README et ajouter les services externes optionnels ; faire contrôler le nombre par inventaires-docs.mjs.

### AUD-DOC-57 — Le guide de déploiement dit que .env.example ne porte pas encore les variables TMDB, MusicBrainz et France Travail : il les porte

| | |
|---|---|
| Sévérité | Faible |
| Axe | Documentation |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |
| Fusionné avec | — |

**Preuve.** docs/deploiement/synology-et-pc.md:542 (« .env.example ne la porte pas encore », ARGOS_ENTITES_TMDB_CLE), :550 (ARGOS_ENTITES_MUSICBRAINZ_CONTACT) et :567 (France Travail) contre .env.example:151 (ARGOS_ENTITES_TMDB_CLE), :153 (ARGOS_ENTITES_MUSICBRAINZ_CONTACT), :156-161 (ARGOS_EMPLOI_FRANCETRAVAIL_*) et compose.yaml:262-277 (variables transmises au conteneur argos).

**Impact.** L'exploitant cherche en vain ou recopie à la main des variables déjà prévues ; la phrase contredit aussi le contrôle de parité de verifier-configuration.mjs que le même guide cite (synology-et-pc.md:446).

**Action.** Remplacer la parenthèse par « renseignez-la dans .env (modèle .env.example:151) » aux trois endroits ; documenter ARGOS_ENTITES_MUSICBRAINZ_CADENCE et ARGOS_CONSERVATION_CACHE_MUSICBRAINZ dans .env.example si l'exploitant doit pouvoir les régler.

### AUD-DOC-58 — L'inventaire des diagrammes annonce les migrations « V1 à V59 » alors que le dépôt va jusqu'à V60

| | |
|---|---|
| Sévérité | Faible |
| Axe | Documentation |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |
| Fusionné avec | — |

**Preuve.** docs/architecture/diagrams/README.md:40 (« migrations V1 à V59 du dépôt (V29, V32, V38, V39, V45 et V52 n'existent pas) ») contre argos-server/src/main/resources/db/migration (54 fichiers, V1 à V60, trous 29, 32, 38, 39, 45, 52 : script de décompte) ; docs/architecture/diagrams/d-13-modele-physique.md:3 et :673-674 décrivent déjà V60 ; arc42/08-concepts-transverses.md : 54 lignes de migration, V60 comprise ; `node .claude/scripts/numeros-libres.mjs` : prochaine migration V61.

**Impact.** Chiffre périmé dans l'inventaire qui sert de point d'entrée aux diagrammes ; il contredit D-13 qu'il décrit. verifier-docs.mjs ne contrôle pas cette plage.

**Action.** Remplacer « V59 » par « V60 » et décrire V59 et V60 dans la ligne D-13 ; faire lire la plage par verifier-docs.mjs (règle sur la plus haute migration) pour que le contrôle échoue au prochain ajout.

### AUD-DOC-59 — Le registre des spécifications compte 97 fichiers .openspec.yaml au lieu de 98

| | |
|---|---|
| Sévérité | Faible |
| Axe | Documentation |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |
| Fusionné avec | — |

**Preuve.** docs/specifications/README.md:133 (« Les 97 fichiers `.openspec.yaml` des changements actifs et archivés déclarent `schema: detailed-uml` ») ; script de décompte au HEAD : 98 fichiers `.openspec.yaml`, tous en `schema: detailed-uml` (9 changements actifs et 89 des 90 archivés, `2026-12-01-appliquer-arbitrages-sprints-2-3` n'en a pas) ; docs/specifications/README.md:130-131 donnent 9 actifs et 90 archivés, exacts.

**Impact.** Un chiffre du registre contredit les deux lignes voisines (9 + 90 - 1 = 98) ; il n'a pas été recalculé à l'archivage des cinq changements du 2026-12-18. inventaires-docs.mjs, code 0, ne le voit pas.

**Action.** Remplacer 97 par 98 ou retirer le nombre au profit de la formule ; faire contrôler ce nombre par inventaires-docs.mjs.

### AUD-DOC-60 — .env.example porte deux fois le bloc HEIMDALL et plusieurs variables sans commentaire, alors que le guide dit qu'il commente les réglages

| | |
|---|---|
| Sévérité | Faible |
| Axe | Documentation, Dépendances |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |
| Fusionné avec | AUD-DEP-39 |

**Preuve.** .env.example:149-157 et :175-183 (blocs identiques ARGOS_IA_HEIMDALL_ACTIVE, _URL, _JETON, _DELAI, _HOTES_HTTP, non commentés) : script de recherche de doublons, clés en double 153/179, 154/180, 155/181, 156/182, 157/183 ; :159-162 (ARGOS_SUJETS_STATISTIQUES_CRON, ARGOS_ENTITES_TMDB_CLE, ARGOS_ENTITES_MUSICBRAINZ_CONTACT) sans commentaire ni défaut explicité ; docs/deploiement/synology-et-pc.md:447 (« réglages facultatifs commentés avec leur défaut »). `node scripts/verifier-configuration.mjs` : code 0, sans sortie. ‖ Vu aussi par l'axe Dépendances (AUD-DEP-39) : .env.example:149-157 et :175-183 (mêmes clés ARGOS_IA_HEIMDALL_ACTIVE=false, _URL, _JETON= vide, _DELAI, _HOTES_HTTP= vides, définies deux fois ; commentaire identique)

**Impact.** Le modèle copié en .env redéfinit cinq clés (la dernière gagne, mêmes valeurs aujourd'hui) ; un exploitant qui modifie la première occurrence ne change rien. Le contrôle de parité ne détecte ni les doublons ni l'absence de commentaire. ‖ Dans un fichier d'environnement Compose, la dernière définition l'emporte : activer HEIMDALL ou y poser le jeton dans le premier bloc n'a aucun effet, HEIMDALL reste désactivé sans message (échec côté sûr, mais déroutant ; le contrôle de démarrage n'est jamais atteint puisque active=false). Aucune fuite.

**Action.** Supprimer le second bloc (:175-183), documenter les lignes 159-162 comme les blocs voisins, et faire échouer verifier-configuration.mjs sur une clé définie deux fois.

### AUD-DOC-61 — arc42 §8.10 marque en [PROPOSITION] le chargement des vues à la demande, déjà livré

| | |
|---|---|
| Sévérité | Faible |
| Axe | Documentation |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |
| Fusionné avec | — |

**Preuve.** docs/architecture/arc42/08-concepts-transverses.md:405 (« Chargement de l'IHM [PROPOSITION — changement `charger-vues-ihm-a-la-demande`, AUD-PER-46] ») contre argos-ui/src/router.ts:17-26 (dix vues en `() => import(...)`), scripts/verifier-budget-ihm.mjs:2 (contrôle du budget, cité en 08:435 et README.md:97), .claude/rules/ihm-vue.md:61,70 (règle appliquée), openspec/changes/charger-vues-ihm-a-la-demande/tasks.md : 16 tâches cochées sur 17 (reste 5.4, maquettes Figma).

**Impact.** Le statut du fait ne suit pas la règle .claude/rules/documentation.md:31 ([EXISTANT] quand la preuve est versionnée) : un lecteur croit à une proposition alors que le budget bloque la CI. Le changement n'est pas archivé, donc l'écart durera.

**Action.** Passer §8.10 en [EXISTANT] avec le renvoi à router.ts et au script ; archiver le changement quand 5.4 est soldée ou la retirer des tâches.

### AUD-DOC-62 — HEIMDALL est décrit dans arc42 §3.3, §5, §8 et D-12 mais absent du README racine, d'arc42 §3.1, §3.5, §7 et de D-11

| | |
|---|---|
| Sévérité | Faible |
| Axe | Documentation |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |
| Fusionné avec | — |

**Preuve.** Présent : arc42/03-contexte-perimetre.md:49, arc42/05-vue-blocs.md:150, arc42/08-concepts-transverses.md:377, diagrams/d-12-frontieres-confiance.md:78, docs/deploiement/synology-et-pc.md:592-603, .env.example:153-157, compose.yaml:262-268, application.properties:303-307. Absent (Ollama seul) : README.md:26,41,147 ; arc42/03:24 (§3.1) et :116 (§3.5) ; arc42/06-vue-execution.md (aucune occurrence) ; arc42/07-vue-deploiement.md:50 ; diagrams/d-11-deploiement-cible.md (aucune occurrence).

**Impact.** La vue de contexte et le déploiement cible taisent une interface sortante portant un jeton porteur ; faible tant que le fournisseur est désactivé par défaut et ADR-0052 Proposé (docs/architecture/adr/0052-fournisseur-heimdall-pour-les-resumes.md:10).

**Action.** Ajouter HEIMDALL (avec la mention [PROPOSITION] et ADR-0052) à arc42 §3.1 et §3.5, D-11 et au README racine ; la tâche 3.5 du changement actif aligner-documentation-audit-2026-12-14 le prévoit pour §3.5 et D-11 seulement.

### AUD-DOC-63 — Deux skills cités par les règles et par CLAUDE.md (pr-autopilot, adr-author) n'ont aucune définition dans le dépôt

| | |
|---|---|
| Sévérité | Faible |
| Axe | Documentation |
| Effort | S |
| Sprint | S2 |
| Prérequis | — |
| Débloque | — |
| Fusionné avec | — |

**Preuve.** CLAUDE.md:41, .claude/README.md:13 et .claude/commands/livrer.md:14 imposent le skill `pr-autopilot` ; .claude/rules/documentation.md:48 et .claude/skills/nouvelle-fonctionnalite/SKILL.md:19 imposent `adr-author`. .claude/skills ne contient que huit dossiers (corriger-bug, ecrire-tests, maintenance-dependances, migration-flyway, nouvelle-fonctionnalite, point-api, refactorer, source-externe) ; .claude/README.md:17-19 et :48-51 ne rattachent ces deux noms à aucun plugin (archgate@archgate, code-supervisor@ai-toolkit-registry) ; recherche de « adr-author » et « pr-autopilot » : aucun fichier de définition.

**Impact.** Un agent ou un contributeur qui suit la règle ne trouve pas le skill ; la livraison par PR repose sur un nom que le dépôt ne définit ni ne documente. Possible : skill global du poste du porteur, non documenté.

**Action.** Dire dans .claude/README.md d'où viennent ces deux skills (plugin, poste du porteur) ou les versionner sous .claude/skills ; ajouter à verifier-docs.mjs ou aux tests de hooks un contrôle des skills cités.

## Constats fermés depuis le 14/12

Vérifiés à d2566f73 : 10 constats, dont 3 avec réserve. Les constats fermés des audits précédents restent dans `findings.json`.

| Identifiant | Sévérité | Statut | Titre | Réserve |
|---|---|---|---|---|
| AUD-QUA-42 | Moyenne | Fermé avec réserve | Les trois clients de sources externes du delta (TMDB, MusicBrainz, France Travail) recopient le même squelette : Etat et Erreur identiques ligne à ligne, Sante à 90 %, Client à un tiers | Les clients Client* gardent environ un tiers de lignes communes ; le chiffre est repris du changement OpenSpec, non remesuré. |
| AUD-QUA-43 | Faible | Fermé | ingestion.francetravail dépend du limiteur d'ingestion.tmdb, et deux classes distinctes portent le nom LimiteurDebit |  |
| AUD-QUA-44 | Faible | Fermé | Plusieurs fichiers du delta sont démesurés : vues Vue de 400 à 600 lignes, services Java de 540 à 670 lignes, méthodes d'analyse XML de plus de 100 lignes |  |
| AUD-SEC-43 | Faible | Fermé | Depuis le correctif d'AUD-SEC-41, le contenu web reçu (jusqu'à 8 Mio) attend la place d'analyse en mémoire : la borne mémoire ne dépend plus que du nombre de comptes et de passages |  |
| AUD-SEC-44 | Faible | Fermé | TMDB et MusicBrainz n'exigent pas https pour leur adresse configurée, contrairement à France Travail : le jeton TMDB peut partir en clair |  |
| AUD-SEC-45 | Faible | Fermé | Client desktop : aucune vérification de permission (setPermissionCheckHandler) ni fusibles Electron déclarés |  |
| AUD-TST-40 | Faible | Fermé | Un parcours E2E attend 5 secondes fixes pour constater une absence d'alerte |  |
| AUD-PER-44 | Faible | Fermé | La collecte MusicBrainz n'a aucun plafond de durée de passage : jusqu'à 70 requêtes à 1 par seconde par entité, entités traitées une à une |  |
| AUD-PER-45 | Faible | Fermé avec réserve | La recherche d'entités relit jusqu'à 5 000 copies locales et normalise chaque nom en Java à chaque requête | Le p95 (213,9 ms avant, 46,7 ms après, 5 000 copies) est repris de tasks.md ; les JSON de mesure n'ont pas été rouverts. |
| AUD-PER-46 | Faible | Fermé avec réserve | Le portail charge toutes ses vues dans un seul paquet : aucune importation dynamique, aucun découpage Vite | La taille du paquet initial (532 956 à 392 637 octets) est reprise de la CI ; aucun build n'a été lancé pendant l'audit. |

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
| AUD-DOC-64 | Le changement actif consolider-registre-adr cite 13 changements OpenSpec actifs (9 au HEAD) et deux décomptes d'archivage différents |
| AUD-DOC-65 | Le changement actif aligner-documentation-audit-2026-12-14 (0 tâche sur 17) cite des lignes et des préconditions périmées |
| AUD-DOC-66 | classement-adr.md renvoie à l'index des ADR d'un autre dépôt (minos-code-intelligence) comme source du filtre de classement |
