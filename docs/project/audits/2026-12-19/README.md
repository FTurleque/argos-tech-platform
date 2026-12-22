# Audit technique d'ARGOS — 19/12/2026

**Base** d2566f73 (précédente : c37b73dc, 14/12), 149 commits et 341 fichiers plus tard. **Périmètre** : profil complet, 7 axes ; les constats à traiter du 14/12 rejoués ; delta audité ; aucun code applicatif modifié.

**14 constats restent à traiter sur 276** : 0 Critique, 0 Élevée, 2 Moyennes, 12 Faibles.

## Bilan

Sur les 15 constats à traiter le 14/12, 10 sont fermés (7 sans réserve et 3 avec réserve) ; AUD-DEP-38 (recettes) et les quatre constats documentaires du 14/12 restent ouverts, inchangés. Le delta de 149 commits ajoute 9 constats à traiter, dont une Moyenne (AUD-PER-47) et 8 Faibles, et 3 observations Info. Le graphe de dépendances reste sans cycle ni violation (23 modules, 111 arêtes, aucune arête nouvelle ; HEIMDALL est un sous-paquet d'aigateway). npm audit ne signale rien sur argos-ui et e2e, et deux vulnérabilités modérées sur argos-desktop (AUD-DEP-40).

## Notes par axe

| Axe | 14/12 | 19/12 | Calcul |
|---|---|---|---|
| Architecture | 100 | 100 | 100 = 100 |
| Qualité | 94 | 100 | 100 = 100 |
| Sécurité | 97 | 100 | 100 = 100 |
| Tests | 99 | 99 | 100 − 1×1 = 99 |
| Performance | 97 | 96 | 100 − 4×1 = 96 |
| Dépendances | 99 | 98 | 100 − 1×2 = 98 |
| Documentation | 93 | 87 | 100 − 4×1 − 1×9 = 87 |

Barème : 100 − 25 par Critique − 10 par Élevée − 4 par Moyenne − 1 par Faible, sur les constats à traiter.

## Constats majeurs

- **AUD-PER-47** (Moyenne) : La lecture du corps d'une réponse n'a aucune échéance pour neuf appelants de LectureBornee.octets, dont les trois sources externes (TMDB, MusicBrainz, France Travail) : un serveur qui s'arrête après les en-têtes bloque la tâche planifiée
- **AUD-TST-41** (Faible) : Le changement qui retire l'attente fixe du parcours E2E est livré sans la campagne E2E complète ni la durée de l'étape relevées (tâche 5.3 non cochée)
- **AUD-DEP-38** (Faible) : Les preuves d'exploitation sur NAS et depuis un second poste (recettes R-6, R-6b, R-7) ne sont toujours pas faites
- **AUD-DEP-40** (Faible) : npm audit du desktop signale 2 vulnérabilités modérées dans une dépendance d'exécution (electron-updater, semver 7.7.4 : ReDoS GHSA-rfgr-cjwv-66j6) que le seuil de la CI (high) ne voit pas
- **AUD-DOC-54** (Moyenne) : Les inventaires d'interfaces sortantes d'arc42 et des diagrammes omettent France Travail (aucune frontière de confiance pour son secret OAuth2) et, selon les documents, MusicBrainz et TMDB

## Thèmes transverses

- **Le stock du 14/12 est presque soldé.** Dix des quinze constats à traiter du 14/12 sont fermés en cinq jours, preuves de test et mesures à l'appui : le socle commun des sources externes, https obligatoire, le plafond de durée de MusicBrainz, la borne de mémoire du contenu web, la recherche d'entités filtrée en base, les vues chargées à la demande, les fichiers découpés et les permissions du desktop. Trois fermetures gardent une réserve, faute de mesure rejouée (AUD-QUA-42, AUD-PER-45, AUD-PER-46).
- **Les bornes de taille sont posées, pas encore celles de durée.** Le corps d'une réponse externe est lu sans échéance par neuf appelants, dont les trois sources externes : un serveur qui se tait après les en-têtes bloque la tâche planifiée, le mode SKIP ignore les passages suivants sans alerte. Seuls HEIMDALL et Ollama ont une échéance de lecture.
- **Les recettes réelles restent à jouer.** Aucune recette de la connexion depuis un second poste, de la restauration sur le NAS ou de l'installation du poste n'est consignée depuis le 14/12, et des tâches OpenSpec livrées restent non cochées. Le seuil de la CI (vulnérabilités « high ») laisse passer deux vulnérabilités modérées du client desktop.
- **La documentation attend son changement.** Le changement aligner-documentation-audit-2026-12-14 porte les quatre constats documentaires du 14/12, mais aucune de ses 17 tâches n'est cochée. Entre-temps, HEIMDALL est absent de plusieurs inventaires, des chiffres de synthèse ont un cran de retard (migrations, fichiers .openspec.yaml, nombre de spécifications) et .env.example porte un bloc en double.

## Sprints

| Sprint | Titre | Constats | Charge |
|---|---|---|---|
| 1 | Échéance de lecture, poste desktop et recettes | 4 | 1,75 à 6 j |
| 2 | Documentation alignée sur le code au HEAD | 10 | 2,5 à 10 j |

Chemin critique : AUD-DEP-40, AUD-DEP-38. Détail dans `sprints.md`.

## Preuves et angles morts

- Preuve serveur : aucun Maven ni test lancé pendant cette mise à jour ; les fermetures reposent sur le code, les commits, les tests présents et les mesures archivées dans les changements OpenSpec. La PR #322 affichait 9 vérifications réussies avant fusion (page GitHub), sans le détail des jobs.
- Aucun test exécuté (Maven interdit) : la preuve de fermeture de SEC-43, SEC-44 et SEC-45 repose sur le code, les tests versionnés et les mesures archivées, pas sur une exécution au HEAD.
- Dépendances Maven non scannées (pas d'outil CVE installé) : Quarkus 3.40.2.1 et rome 2.1.2 (pom.xml, mises à jour de correctif) non rapprochés d'avis de sécurité.
- npm audit interroge la base du registre à la date du jour : les 3 résultats (argos-ui 0, e2e 0, desktop 2 modérées) sont valables au 2026-12-19 seulement ; dépendances de développement exclues (--omit=dev).
- HEIMDALL côté service (authentification du jeton, limites, journalisation) hors dépôt : non vérifié. Prompt injection non testée : seuls la validation de la sortie par schéma et l'absence de rendu HTML brut sont établies par lecture. PasserelleIa.java et ValidationSortie.java (delta de 21 et 22 lignes) lus seulement via leurs appelants.
- En-têtes Cache-Control réels non observés sur une pile en marche : lecture de EnTetesCache.java et de ses tests (EnTetesCacheTest, e2e/tests/cache-ihm.spec.ts) seulement. Comportement derrière le reverse proxy du NAS non vérifié (un proxy ou CDN pourrait réécrire l'en-tête).
- Aucun build ni test lancé (Maven interdit ; pas de node_modules dans le worktree) : tailles du paquet initial, durées de test et résultats de CI sont repris de openspec/changes/*/tasks.md et de la CI citée (PR #329), non remesurés ; les rapports JSON de recherche-entites (e2e/resultats/performance) n'ont pas été rouverts.
- Duplication entre clients non remesurée avec la méthode des lignes normalisées : chiffres repris de la section Preuves du changement mutualiser-clients-sources-externes.
- N+1 et boucles autour d'appels distants : lecture ciblée des fichiers du delta (entites, aigateway.heimdall, signal.analyse, ingestion, LectureBornee, RepriseNomsEntites) ; les 149 commits et les autres fichiers du delta (api, catalog, emploi, desktop NOT-11, e2e) n'ont pas été relus ligne à ligne.
- Longueur de méthode : heuristique par indentation (méthodes de classe à 4 espaces) ; les méthodes de classes imbriquées ne sont pas couvertes (ex. LecteurJorf, connu) ; PMD (seuils-methodes) non exécuté.
- Comptage de tests statique : sous-évalue les tests paramétrés ou en boucle (écart avec 3 018 tests Maven cités par le changement) ; tests UI : regex sur it/test en début de ligne.
- Rendu Mermaid (verifier-docs.mjs --rendu) non rejoué : mmdc non installé, aucune installation demandée ; seule la syntaxe est contrôlée.
- Faits externes non vérifiés (pas d'accès web voulu) : support LTS de Quarkus 3.40 jusqu'au 30/09/2027 (README.md), versions épinglées d'images et d'outils hors versions-docs.mjs, existence du dépôt HEIMDALL et de ses rapports H-10.
- Pas d'exécution de Maven, npm, openspec ni archgate : nombres de tests rapportés (3018, 702 Vitest, 160 desktop) lus dans les tasks.md, non rejoués ; `openspec validate` non rejoué.
- Les docs sous openspec/changes actifs ont été lues par recherche ciblée (compteurs de tâches, chiffres, renvois), pas intégralement ; idem fiches docs/specifications, guide synology-et-pc.md (≈770 lignes) et arc42/08 (550 lignes).

## Contenu du dossier

`findings.md`, `findings.json`, `sprints.md`, `sprints-meta.json`, `plan-action.md`, `architecture.md`, `tableau-de-bord.html` (autonome, à ouvrir dans un navigateur).
