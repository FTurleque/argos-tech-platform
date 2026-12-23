# Audit technique d'ARGOS — 23/12/2026

**Base** 91ab626a (précédente : bdbecf2b, 22/12), 13 commits et 66 fichiers plus tard. **Périmètre** : profil complet, 7 axes ; les constats à traiter du 22/12 rejoués ; delta relu ; aucun code applicatif modifié.

**12 constats restent à traiter sur 282** : 0 Critique, 0 Élevée, 1 Moyenne, 11 Faibles.

## Bilan

Sur les 13 constats à traiter le 22/12, 1 est fermé avec réserve : AUD-PER-47, la lecture sans échéance des réponses externes, corrigée par EXP-30 (la fusion avec AUD-SEC-46 est soldée aussi). Les 12 autres sont ouverts et inchangés : les recettes (AUD-DEP-38), la vulnérabilité du desktop (AUD-DEP-40), les tâches OpenSpec non cochées (AUD-TST-41) et neuf écarts documentaires. Le delta ajoute une observation Info (AUD-PER-48). Aucune arête de dépendance nouvelle : les imports ajoutés ne visent que le socle commun.

## Notes par axe

| Axe | 22/12 | 23/12 | Calcul |
|---|---|---|---|
| Architecture | 100 | 100 | 100 = 100 |
| Qualité | 100 | 100 | 100 = 100 |
| Sécurité | 100 | 100 | 100 = 100 |
| Tests | 99 | 99 | 100 − 1×1 = 99 |
| Performance | 96 | 100 | 100 = 100 |
| Dépendances | 98 | 98 | 100 − 1×2 = 98 |
| Documentation | 88 | 88 | 100 − 4×1 − 1×8 = 88 |

Barème : 100 − 25 par Critique − 10 par Élevée − 4 par Moyenne − 1 par Faible, sur les constats à traiter.

## Constats majeurs

- **AUD-TST-41** (Faible) : Le changement qui retire l'attente fixe du parcours E2E est livré sans la campagne E2E complète ni la durée de l'étape relevées (tâche 5.3 non cochée)
- **AUD-DEP-38** (Faible) : Les preuves d'exploitation sur NAS et depuis un second poste (recettes R-6, R-6b, R-7) ne sont toujours pas faites
- **AUD-DEP-40** (Faible) : npm audit du desktop signale 2 vulnérabilités modérées dans une dépendance d'exécution (electron-updater, semver 7.7.4 : ReDoS GHSA-rfgr-cjwv-66j6) que le seuil de la CI (high) ne voit pas
- **AUD-DOC-54** (Moyenne) : Les inventaires d'interfaces sortantes d'arc42 et des diagrammes omettent France Travail (aucune frontière de confiance pour son secret OAuth2) et, selon les documents, MusicBrainz et TMDB
- **AUD-DOC-56** (Faible) : Le README racine, le README d'architecture et arc42 §1 annoncent 20 spécifications principales (22 au HEAD) et le statut omet les capacités récentes

## Thèmes transverses

- **Le seul constat Moyen du code est soldé en un jour.** La lecture du corps d'une réponse externe n'avait aucune échéance pour sept appelants, dont les trois sources externes (AUD-PER-47). Le changement EXP-30 la borne partout : chaque lecture réseau se fait sous le délai de sa source, et un test d'architecture interdit d'en écrire une autre. La seule lecture sans échéance restante est locale (une entrée d'archive sur disque). La fermeture garde une réserve : la suite Maven n'a pas été relancée par l'audit.
- **Les recettes réelles et la vulnérabilité du desktop attendent.** Aucune recette de la connexion depuis un second poste, de la restauration sur le NAS ou de l'installation du poste n'est consignée, et deux tâches OpenSpec livrées restent non cochées. Les deux vulnérabilités modérées d'electron-updater (semver) ont leur changement (corriger-dependance-livree-desktop, 0 tâche sur 8) mais pas leur correctif ; le seuil de la CI reste « high ».
- **La documentation attend ses deux changements.** Les liens et ancres sont intacts après la réorganisation du 22/12 et tous les gates documentaires passent, mais aucun gate ne couvre les inventaires d'interfaces sortantes (HEIMDALL absent), le statut de l'ADR-0007 encore « proposé » dans arc42, le doublon de .env.example ni les chiffres de synthèse. Les changements qui les portent (completer-documentation-audit-2026-12-22, 0 tâche sur 14 ; aligner-documentation-audit-2026-12-14, 0 sur 17) n'ont pas démarré.

## Sprints

| Sprint | Titre | Constats | Charge |
|---|---|---|---|
| 1 | Poste desktop et recettes | 3 | 1,5 à 5 j |
| 2 | Documentation alignée sur le code au HEAD | 9 | 2,25 à 9 j |

Chemin critique : AUD-DEP-40, AUD-DEP-38. Détail dans `sprints.md`.

## Preuves et angles morts

- Preuve serveur : aucun Maven ni test lancé pendant cette mise à jour ; la fermeture d'AUD-PER-47 repose sur la lecture du code, des tests ajoutés et du journal de preuves du changement. Le delta a été relu directement (13 commits, 66 fichiers), sans relecture par axe : les autres axes sont reportés du 22/12 et ne sont confirmés que par l'absence de modification des fichiers concernés.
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

## Contenu du dossier

`findings.md`, `findings.json`, `sprints.md`, `sprints-meta.json`, `plan-action.md`, `architecture.md`, `tableau-de-bord.html` (autonome, à ouvrir dans un navigateur).
