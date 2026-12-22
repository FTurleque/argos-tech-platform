# Audit technique d'ARGOS — 22/12/2026

**Base** bdbecf2b (précédente : d2566f73, 19/12), 79 commits et 627 fichiers plus tard. **Périmètre** : profil complet, 7 axes ; les constats à traiter du 19/12 rejoués ; delta audité ; aucun code applicatif modifié.

**13 constats restent à traiter sur 281** : 0 Critique, 0 Élevée, 2 Moyennes, 11 Faibles.

## Bilan

Sur les 14 constats à traiter le 19/12, 2 sont fermés (AUD-DOC-55 et AUD-DOC-59, sans réserve) ; 12 restent ouverts, inchangés : les recettes (AUD-DEP-38), la vulnérabilité du desktop (AUD-DEP-40), la lecture sans échéance (AUD-PER-47), les tâches OpenSpec non cochées (AUD-TST-41) et huit écarts documentaires. Le delta ajoute 1 constat à traiter (AUD-DOC-67, Faible) et 4 observations Info qui confirment la conformité du retrait de l'inscription ouverte, de l'arrêt des alertes des profils désactivés, de l'ADR sur l'administrateur de la plateforme et des mises à jour de dépendances. Le graphe de dépendances reste sans cycle ni violation (23 modules, 111 arêtes identiques).

## Notes par axe

| Axe | 19/12 | 22/12 | Calcul |
|---|---|---|---|
| Architecture | 100 | 100 | 100 = 100 |
| Qualité | 100 | 100 | 100 = 100 |
| Sécurité | 100 | 100 | 100 = 100 |
| Tests | 99 | 99 | 100 − 1×1 = 99 |
| Performance | 96 | 96 | 100 − 4×1 = 96 |
| Dépendances | 98 | 98 | 100 − 1×2 = 98 |
| Documentation | 87 | 88 | 100 − 4×1 − 1×8 = 88 |

Barème : 100 − 25 par Critique − 10 par Élevée − 4 par Moyenne − 1 par Faible, sur les constats à traiter.

## Constats majeurs

- **AUD-PER-47** (Moyenne) : La lecture du corps d'une réponse n'a aucune échéance pour neuf appelants de LectureBornee.octets, dont les trois sources externes (TMDB, MusicBrainz, France Travail) : un serveur qui s'arrête après les en-têtes bloque la tâche planifiée
- **AUD-TST-41** (Faible) : Le changement qui retire l'attente fixe du parcours E2E est livré sans la campagne E2E complète ni la durée de l'étape relevées (tâche 5.3 non cochée)
- **AUD-DEP-38** (Faible) : Les preuves d'exploitation sur NAS et depuis un second poste (recettes R-6, R-6b, R-7) ne sont toujours pas faites
- **AUD-DEP-40** (Faible) : npm audit du desktop signale 2 vulnérabilités modérées dans une dépendance d'exécution (electron-updater, semver 7.7.4 : ReDoS GHSA-rfgr-cjwv-66j6) que le seuil de la CI (high) ne voit pas
- **AUD-DOC-54** (Moyenne) : Les inventaires d'interfaces sortantes d'arc42 et des diagrammes omettent France Travail (aucune frontière de confiance pour son secret OAuth2) et, selon les documents, MusicBrainz et TMDB

## Thèmes transverses

- **Le delta est surtout documentaire, et le code tient.** Sur 79 commits et 627 fichiers, le code ne change que de 2 classes et 155 lignes : l'arrêt des alertes des profils désactivés (ALR-11, ALR-12) et le retrait de l'inscription ouverte (ACC-02, ACC-27). Les deux changements sont conformes à ce qu'ils annoncent, sans arête nouvelle ni cycle. Le reste est un rangement de la documentation par lecteur, la réécriture des ADR et des mises à jour de dépendances.
- **Les bornes de taille sont posées, pas encore celles de durée.** Sept appelants de LectureBornee.octets lisent encore le corps d'une réponse externe sans échéance, dont les trois sources externes : un serveur qui se tait après les en-têtes bloque la tâche planifiée. Seuls HEIMDALL et Ollama ont une échéance de lecture. Aucun correctif depuis le 19/12.
- **Les recettes réelles et la vulnérabilité du desktop attendent.** Aucune recette de la connexion depuis un second poste, de la restauration sur le NAS ou de l'installation du poste n'est consignée, et deux tâches OpenSpec livrées restent non cochées. La mise à jour d'electron et l'override de plist n'ont pas corrigé les deux vulnérabilités modérées d'electron-updater (semver) ; le seuil de la CI reste « high ».
- **La documentation a été réorganisée, ses écarts de fond subsistent.** Les liens et ancres sont intacts après le déplacement (2 140 liens relatifs contrôlés) et tous les gates documentaires passent. Aucun gate ne couvre pourtant les inventaires d'interfaces sortantes (HEIMDALL absent), le statut de l'ADR-0007 encore « proposé » dans arc42, le doublon de .env.example ni les chiffres de synthèse. Le changement aligner-documentation-audit-2026-12-14 reste à 0 tâche sur 17.

## Sprints

| Sprint | Titre | Constats | Charge |
|---|---|---|---|
| 1 | Échéance de lecture, poste desktop et recettes | 4 | 1,75 à 6 j |
| 2 | Documentation alignée sur le code au HEAD | 9 | 2,25 à 9 j |

Chemin critique : AUD-DEP-40, AUD-DEP-38. Détail dans `sprints.md`.

## Preuves et angles morts

- Preuve serveur : aucun Maven ni test lancé pendant cette mise à jour ; les fermetures et constats reposent sur la lecture du code, des commits, des tests présents et des gates documentaires rejoués. La CI GitHub n'a pas été consultée.
- Aucun test, aucun mvn : le comportement de ComptesService, d'AbonnementsDesProfils et de la matrice des rôles est établi par lecture du code et des tests, pas par exécution.
- Dépendances Maven (quarkus-mcp 2.1.1, maven-artifact 3.10.3, surefire 3.7.0, Quarkus 3.40.2.1) : lues dans pom.xml seulement, aucune CVE vérifiée (OSV inaccessible, pas de scan Maven) ; maven-artifact est livré dans l'image.
- Electron 45.8.2 : npm audit n'émet aucun avis, mais la base d'avis npm peut être en retard sur les correctifs Chromium ; non recoupé avec les notes de version Electron.
- Le delta de 627 fichiers est pour l'essentiel documentaire ou un renumérotage des références ADR dans les commentaires (≈ 200 fichiers de code à une ligne) ; sondage par statistique de diff et lecture des fichiers à changement de logique (ComptesService, alerting, hooks .claude, scripts, workflows), pas de relecture ligne à ligne des 210 fichiers de code.
- Références d'ADR obsolètes dans des commentaires et le journal de licences (ADR-0021 dans argos-server/pom.xml, ADR-0017 et ADR-0034 dans compose.yaml et renovate.json) : traçabilité documentaire, à voir par l'axe Documentation.
- Aucune exécution : pas de Maven, pas de npm, pas d'ArchUnit rejoué. L'absence de violation repose sur l'analyse des imports (io.argos.<module>) et sur ALLOWED lu dans le code ; les dépendances par nom complet sans import, par réflexion ou par SQL (vues, fonctions SECURITY DEFINER) ne sont pas vues par ce calcul.
- ResumesPeriodiques.trier (ResumesPeriodiques.java:193-205) appelle désormais AbonnementsDesProfils.repartir(Map.of(compte, espaces)) une fois par boîte (compte, canal, fréquence) : 2 requêtes de plus (abonnements actifs, préférences) à chaque composition, qui en faisait déjà 2 (espacesDe, forSignals). Le coût reste proportionnel au nombre de boîtes, comme avant ; ALR-10 ne vise que l'évaluation d'un signal (MoteurAlertes, 2 requêtes quel que soit le nombre de comptes). Non retenu comme constat : pas de mesure, pas de contrat violé. À surveiller si le nombre de destinataires de résumés croît.
- 50 références « ADR-00NN » subsistent dans le code (git grep -E "ADR-00[0-9][0-9]" argos-server/src/main/java argos-ui/src argos-desktop/src) après le renommage partiel de 17402d6c : ADR-0024 (12), ADR-0045 (12), ADR-0018 (11), ADR-0050 (9), ADR-0022/0036 (2 chacun), ADR-0004, ADR-0017. Leurs fichiers existent sous docs/project/history/adr/ ; GEN-0063 n'impose pas de réécrire le code. Dont des chaînes visibles de l'utilisateur : regintel/FicheAnalyse.java:45 et mcp/OutilsReglementaires.java:32,34 citent « ADR-0018 » dans la mention affichée des fiches. Non retenu (pas de règle violée) ; l'axe Documentation peut le reprendre.
- Je n'ai pas vérifié que chaque renommage d'identifiant d'ADR du delta (≈ 100 fichiers, 1 ligne chacun, par ex. ADR-0039→ARCH-0053, ADR-0016→SEC-0055, ADR-0041→DATA-0056, ADR-0040→ARCH-0059, ADR-0051→ARCH-0060) correspond au bon ADR consolidé ; les fichiers cibles existent dans docs/architecture/adr/.
- La documentation, openspec, .claude, argos-desktop et les mises à jour de dépendances du delta ne sont pas dans mon périmètre ; la couverture Vitest/E2E de l'IHM n'a pas bougé (compte identique), donc aucune vérification de non-régression IHM hors comptage.
- Liens et ancres : script maison sur 752 .md (hors node_modules/target/dist). Résultat hors archive : 0 lien relatif cassé après le déplacement. Faux positifs écartés : README.md:135 (ancre d'un titre contenant un lien) et openspec/schemas/detailed-uml/templates/spec.md:20 (gabarit).
- 20 liens cassés dans openspec/changes/archive/** : liens racine « /docs/architecture/adr/0028-… », « /docs/deploiement/… », « /openspec/changes/<actif devenu archivé> » vers des chemins d'avant le 22/12 (ex. 2026-12-11-suivre-des-sujets/design.md:240,280 ; 2026-12-13-fiabiliser-resumes-ia/proposal.md:82). Volontaire : docs/project/README.md:15-25 documente la table ancien chemin → emplacement ; verifier-docs.mjs exclut l'archive. Non retenu comme constat.
- Chemins anciens (docs/audit, docs/adr, docs/deploiement…) dans CLAUDE.md, README, .claude, .github, scripts : aucun hors tables de correspondance (docs/project/README.md:19-25) et fixtures de tests ; numeros-libres.mjs:12 garde docs/architecture/adr/archive volontairement (branches antérieures).
- Anciens identifiants d'ADR (ADR-0004, -0018, -0024…) encore cités dans arc42/02,04,05,08, fiches de spécification, application.properties et du code Java (≈359 occurrences dans 117 fichiers hors archives). Les ADR sont dans docs/project/history/adr avec bandeau et index « remplacé par », donc traçables ; je n'ai pas relevé un à un ceux dont le sens a changé. Piste d'un constat Info si le porteur veut un renvoi vers l'ID courant.
- Guides docs/user et docs/developer : commandes node scripts/*.mjs, scripts npm, commandes /slash, profils Compose, variables ARGOS_* vérifiés par script contre le dépôt : aucune commande ou option inexistante. ARGOS_MISE_A_JOUR existe (argos-desktop/src/mise-a-jour.js:12) et ARGOS_CONSERVATION_CACHE_MUSICBRAINZ découle de argos.conservation.cache-musicbrainz (application.properties:385). Options Maven et flags non tous recoupés ; contenu des guides non relu phrase à phrase.

## Contenu du dossier

`findings.md`, `findings.json`, `sprints.md`, `sprints-meta.json`, `plan-action.md`, `architecture.md`, `tableau-de-bord.html` (autonome, à ouvrir dans un navigateur).
