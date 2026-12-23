# Audit technique d'ARGOS — 23/12/2026, après-midi

**Base** 643a68ca (passage de ce matin : 91ab626a), 22 commits et 81 fichiers plus tard. **Périmètre** : profil complet, 7 axes ; les constats à traiter de ce matin rejoués ; delta relu ; aucun code applicatif modifié.

**3 constats restent à traiter sur 283** : 0 Critique, 0 Élevée, 0 Moyenne, 3 Faibles.

## Bilan

Sur les 12 constats à traiter de ce matin, 9 sont fermés : la vulnérabilité du desktop (AUD-DEP-40), AUD-DOC-54, 56, 57, 58, 61, 62, 63 et 67. AUD-TST-41 devient partiel (tâche 5.3 cochée, maquettes Figma restantes), AUD-DEP-38 (recettes) et AUD-DOC-60 (doublon de .env.example) restent ouverts. Le delta ajoute une observation Info (AUD-DEP-42, le seuil moderate de la CI sur les dépendances livrées). Les huit gates documentaires passent.

## Notes par axe

| Axe | matin | après-midi | Calcul |
|---|---|---|---|
| Architecture | 100 | 100 | 100 = 100 |
| Qualité | 100 | 100 | 100 = 100 |
| Sécurité | 100 | 100 | 100 = 100 |
| Tests | 99 | 99 | 100 − 1×1 = 99 |
| Performance | 100 | 100 | 100 = 100 |
| Dépendances | 98 | 99 | 100 − 1×1 = 99 |
| Documentation | 88 | 99 | 100 − 1×1 = 99 |

Barème : 100 − 25 par Critique − 10 par Élevée − 4 par Moyenne − 1 par Faible, sur les constats à traiter.

## Constats restants

- **AUD-TST-41** (Faible, Partiel) : Le changement qui retire l'attente fixe du parcours E2E est livré sans la campagne E2E complète ni la durée de l'étape relevées (tâche 5.3 non cochée)
- **AUD-DEP-38** (Faible, Ouvert) : Les preuves d'exploitation sur NAS et depuis un second poste (recettes R-6, R-6b, R-7) ne sont toujours pas faites
- **AUD-DOC-60** (Faible, Ouvert) : .env.example porte deux fois le bloc HEIMDALL et plusieurs variables sans commentaire, alors que le guide dit qu'il commente les réglages

## Thèmes transverses

- **Le stock du 23/12 est soldé en une journée.** Les deux sprints de la campagne du jour ont livré : la lecture sous échéance des réponses externes (EXP-30, déjà fermée ce matin), le correctif de la dépendance vulnérable du desktop avec un seuil de CI qui l'aurait vue, et les neuf écarts documentaires (inventaires d'interfaces sortantes avec HEIMDALL, statuts, chiffres, origine des skills). Neuf constats sont fermés depuis le dernier passage, preuves de code et de documents à l'appui.
- **Ce qui reste demande un geste humain ou un gate.** Les recettes sur le NAS et depuis un second poste ne se remplacent par aucun correctif (AUD-DEP-38), les maquettes Figma attendent le quota du connecteur (AUD-TST-41), et le doublon de .env.example survit parce qu'aucun gate ne détecte une clé définie deux fois (AUD-DOC-60).

## Sprints

| Sprint | Titre | Constats | Charge |
|---|---|---|---|
| 1 | Recettes et suites OpenSpec | 2 | 1,25 à 4 j |
| 2 | Documentation alignée sur le code au HEAD | 1 | 0,25 à 1 j |

Chemin critique : AUD-DEP-38, AUD-TST-41. Détail dans `sprints.md`.

## Preuves et angles morts

- Preuve serveur : aucun Maven ni test serveur lancé pendant cette mise à jour. Rejoués : les huit gates documentaires du dépôt (tous au code 0), `npm audit --omit=dev --package-lock-only` du desktop (0 vulnérabilité) et les tests node des scripts et des hooks.
- Le delta ne touche aucun fichier Java de production : seules les sources du matin (EXP-30) sont à comparer, et elles ont été relues ce matin. Les autres axes sont reportés de ce matin ; la CI GitHub n'a pas été consultée.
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
