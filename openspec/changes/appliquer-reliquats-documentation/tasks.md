# Tâches : appliquer les décisions restées en suspens après le solde documentaire du sprint 5

<!--
Constats : AUD-DOC-45, AUD-DOC-48, AUD-TST-37, AUD-DOC-41 (/docs/audit/2026-12-05/findings.md).
Décision du porteur du projet du 2026-12-05 : cinq points. Les points 1 à 3 sont appliqués sur main (commits 1ee39c59 et 387a153d) ; les points 4 et 5 restent ouverts.
Aucune migration Flyway, aucun ADR nouveau, aucune décision d'ADR modifiée.
-->

## 1. Renovate borné à la 3.40 LTS de Quarkus (ADR-0034)

- [x] 1.1 Passer la règle Quarkus de `renovate.json` à `"allowedVersions": "<3.41.0"` et réécrire sa description (correctifs de la 3.40 LTS seulement, ADR-0034), selon design.md D1 — couvre AUD-DOC-45 (ADR-0034, décision de la ligne Quarkus) — vérification : `npx --yes --package renovate -- renovate-config-validator renovate.json` sans erreur ; `git diff renovate.json` limité à la règle Quarkus ; la pull request `renovate/quarkus.platform.version` ouverte est relue contre la règle — preuve : la règle Quarkus de `renovate.json` porte `"allowedVersions": "<3.41.0"` et sa description (commit 1ee39c59, sur `origin/main`) ; le validateur n'est pas rejoué lors de cette relecture
- [x] 1.2 Remplacer la note d'écart d'ADR-0034 (`adr/0034-integration-continue-github-actions-renovate.md`) par une note datée qui décrit la règle `<3.41.0` — couvre AUD-DOC-45 — vérification : `git diff` de l'ADR limité aux notes ; `node scripts/inventaires-docs.mjs` et `node scripts/verifier-docs.mjs` sans erreur — preuve : ADR-0034 porte la « Note du 2026-12-08 » qui décrit la règle (commit 1ee39c59)

## 2. Date d'acceptation d'ADR-0025

- [x] 2.1 Passer au 2026-11-18 l'en-tête `- **Date** :` d'ADR-0025 (`adr/0025-produit-ouvert-projet-personnel.md`), sa ligne du tableau d'arc42 §9.1 (`09-decisions.md`) et réécrire la décision consignée dans arc42 §9 (acceptation le 2026-11-18, décision du porteur du projet du 2026-12-05), selon design.md D2 — couvre AUD-DOC-45 (RD-3) — vérification : `node scripts/inventaires-docs.mjs` sans erreur ; l'en-tête et ces deux lignes ne portent plus 2026-11-16 — preuve : en-tête, ligne ADR-0025 du tableau et décision consignée disent le 2026-11-18 (commit 1ee39c59) ; la seule occurrence de 2026-11-16 restante dans ADR-0025 est la date où le porteur a précisé la portée du produit (section Contexte), pas la date d'acceptation

## 3. Règle d'ADR-0031 dans `CollecteWeb` et `Enricher`

- [x] 3.1 Écrire d'abord, dans `argos-server/src/test/java/io/argos/signal/web/CollecteWebTest.java` et `argos-server/src/test/java/io/argos/vulnintel/EnricherTest.java`, un test par méthode déléguée qui l'appelle avec un instant fixé (sélection des sources échues de `CollecteWeb` ; mise en file et rattrapage d'`Enricher`) — couvre AUD-DOC-45 (ADR-0031, RD-1) — vérification : les nouveaux tests ne compilent pas avant 3.2 (méthodes absentes) ; les tests existants sont inchangés — preuve : `CollecteWebTest` appelle `collecterSourcesEchues(Instant)` avec un instant fixé ou calculé, `EnricherTest` appelle `retryMissing(INSTANT_FIXE, 25)` (commit 387a153d)
- [x] 3.2 Refondre `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java` et `argos-server/src/main/java/io/argos/vulnintel/Enricher.java` selon design.md D3, à comportement constant (skill `refactorer`) — couvre AUD-DOC-45 (RD-1) — vérification : tests de 3.1 verts ; `signal/web/CollecteWebTest`, `vulnintel/EnricherTest`, `vulnintel/RattrapageEnrichissementTest`, `chain/EnrichissementCleNvdTest` inchangés et verts ; `mvn -B -f argos-server/pom.xml clean verify` vert ; `node .claude/scripts/verifier-changements.mjs` sans hausse de complexité ni de duplication ; revue `relecteur-serveur` — preuve : `CollecteWeb.collecterSourcesEchues(Instant)` et `Enricher.retryMissing(Instant, int)` existent (commit 387a153d, sur `origin/main`) ; l'exécution de `mvn clean verify` et la revue ne sont pas rejouées lors de cette relecture
- [x] 3.3 Remplacer la note d'écart d'ADR-0031 (`adr/0031-planification-quarkus-scheduler.md`) : `collecte-veille-web` et `vulnintel-rattrapage` reçoivent l'instant courant, avec l'exception justifiée de la fin de passage de `CollecteWeb` ; l'écart d'`argos-activite-purge` reste consigné — couvre AUD-DOC-45 — vérification : `git diff` de l'ADR limité aux notes ; `node scripts/verifier-docs.mjs` sans erreur (méthodes citées résolues) — preuve : ADR-0031 porte la « Note du 2026-12-08 » correspondante (commit 387a153d)

## 4. Forme unique des preuves des fiches

- [x] 4.1 Réécrire sous la forme `paquet/Classe#méthode` (classe seule : `paquet/Classe` ; méthode disparue : « preuve manquante ») toutes les preuves de test Java des fiches de `docs/specifications/`, selon design.md D4. Recensement du 2026-12-08 au commit 0a34569e : 14 fiches portent des citations hors de la forme retenue, ventilées par lignes ainsi :
  - `activite-projets` 16, `affichage-personnalise` 3, `alertes-digests` 6, `collecte-avis-securite` 3, `comptes-acces` 2, `correlation-impact` 3, `inventaire-sbom` 25 ;
  - `profil-artiste` 10, `profils-veille` 12, `radar-standards` 23, `recherche-veille` 11, `serveur-mcp` 10, `veille-reglementaire` 11, `veille-rss-web` 8 ;
  - compte par lignes, obtenu par ``git grep -cE '`[A-Z][A-Za-z0-9]*Test(\.[a-z]|\s:\s[a-z]|#[a-z])|`[a-z0-9_]+(\.[a-z0-9_]+)*\.[A-Z][A-Za-z0-9]*#[a-z]|\.java#[a-z]' 0a34569e -- 'docs/specifications/*.md'`` ; les fiches modifiées depuis ce commit se recomptent par `grep -cE` sur la copie de travail ;
  - y ajouter les classes de test citées seules, sans paquet.

  Couvre AUD-DOC-48 et AUD-TST-37 (RD-2). Vérification : `node scripts/verifier-docs.mjs` sans erreur (chaque ancre résolue) ; la recherche ci-dessus rend 0 pour chaque fiche ; les colonnes de preuve ne citent plus de classe `…Test` sans paquet — preuve : la recherche rend 0 sur les 18 fiches de `docs/specifications/` hors `README.md` (dont les 14 recensées) ; la classe d'une preuve est écrite avec son paquet (`paquet/Classe#méthode`, `paquet/Classe` pour une classe seule), les noms tronqués (`alr02S1…`) sont remplacés par les méthodes déclarées qui commencent par eux, et les classes homonymes sont désambiguïsées par le contexte (`CorrelationTest` : `chain/` pour la corrélation, `observabilite/` pour EXP-13 ; `JournalRefusTest` : `api/comptes/` pour ACC-06 ; `SynchronisationPlanifieeTest` : `chain/` et `signal/`) ; `node scripts/verifier-docs.mjs` sans erreur. Les préfixes de méthodes tronqués cités entre parenthèses derrière une classe citée seule (par exemple `alr01S1EtAlr06S1…` après `alerting/AlertesTest`) ne sont pas réécrits : ils ne désignent pas une ancre

## 5. Scénarios ACC-02-S3 à S5

- [x] 5.1 Reporter le delta `specs/comptes-acces/spec.md` (ACC-02 : S3 refus sans invitation, S4 administrateur plateforme initial, S5 mode `ouverte`) dans la fiche `/docs/specifications/comptes-acces.md` : critères d'acceptation, règle d'ACC-02 alignée sur les trois cas admis, matrice de traçabilité avec une ligne par scénario sous la forme de D4, marquées [PROPOSITION — `appliquer-reliquats-documentation`] ; DF-ACC-1 relu contre les trois cas — couvre ACC-02-S3 à S5 (D5) — vérification : `openspec validate appliquer-reliquats-documentation --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur — preuve : la fiche `comptes-acces` porte ACC-02-S3 à S5 (critères d'acceptation et une ligne de traçabilité par scénario de la forme `paquet/Classe#méthode`, marquées [PROPOSITION — `appliquer-reliquats-documentation`]), la règle d'inscription renvoie aux tests des trois cas et DF-ACC-1 nomme les trois cas admis ; `openspec validate appliquer-reliquats-documentation --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 5.2 Écrire le test d'ACC-02-S5 (profil de test Quarkus `argos.comptes.inscription=ouverte` : compte créé sans invitation, sans administration de la plateforme, sans espace) et compléter `api/comptes/PremiereConnexionTest#administrateurPlateformeInitial` par l'absence d'espace (ACC-02-S4) — couvre ACC-02-S4, S5 — vérification : les tests passent sur le code actuel (comportement livré, `ComptesService`, mode d'inscription) ; le test de S5 échoue si la condition `ouverte` est retirée de `creer` (essai consigné sous « Preuves », code restauré) ; `mvn -B -f argos-server/pom.xml clean verify` vert — état : aucun test du serveur ne règle `argos.comptes.inscription` (`git grep -n "argos.comptes.inscription" -- argos-server/src/test` est vide) — preuve : `api/comptes/InscriptionOuverteTest#inscriptionOuverteCreeLeCompteSansInvitationNiEspace` (profil `ModeOuverte`, utilisateur de royaume `quentin` ajouté à `argos-server/src/test/resources/keycloak/argos-realm.json`, classe ajoutée à `src/test/tests-docker.txt`) et `PremiereConnexionTest#administrateurPlateformeInitial` complété passent (2026-12-09) ; essai de mutation consigné sous « Preuves » ; `mvn -B -f argos-server/pom.xml clean verify` vert (1822 tests, 0 échec, 1 ignoré)

## 6. Vérifications d'intégration

- [x] 6.1 Valider le changement — vérification : `openspec validate appliquer-reliquats-documentation --strict` réussit ; `node scripts/verifier-docs.mjs`, `node scripts/inventaires-docs.mjs`, `node --test scripts/*.test.mjs` sans erreur ; `mvn -B -f argos-server/pom.xml clean verify` vert

## Matrice de traçabilité

| Exigence ou constat | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-45 (ADR-0034) | — | D1 | 1.1, 1.2 | `renovate.json` (règle Quarkus), note d'ADR-0034 ; `renovate-config-validator` non rejoué | réalisée (commit 1ee39c59) |
| AUD-DOC-45 (ADR-0025) | — | D2, RD-3 | 2.1 | en-tête d'ADR-0025, arc42 §9.1 et §9 | réalisée (commit 1ee39c59) |
| AUD-DOC-45 (ADR-0031) | — | D3, RD-1 | 3.1, 3.2, 3.3 | `signal/web/CollecteWebTest`, `vulnintel/EnricherTest` ; `vulnintel/RattrapageEnrichissementTest`, `chain/EnrichissementCleNvdTest` | réalisée (commit 387a153d) ; `mvn clean verify` non rejoué ici |
| AUD-DOC-48, AUD-TST-37 | — | D4, RD-2 | 4.1 | `node scripts/verifier-docs.mjs` ; recherche de 4.1 | réalisée : recherche à 0 sur les fiches |
| ACC-02 | ACC-02-S1 | D5 | 5.1 | `api/comptes/PremiereConnexionTest#premiereConnexionCreeLeCompteSansEspace` | test existant |
| ACC-02 | ACC-02-S2 | D5 | 5.1 | `api/comptes/PremiereConnexionTest#connexionRefuseeParLeFournisseur` | test existant |
| ACC-02 | ACC-02-S3 | D5 | 5.1 | `api/comptes/PremiereConnexionTest#inscriptionSansInvitationRefusee` | réalisée : passe (2026-12-09) |
| ACC-02 | ACC-02-S4 | D5 | 5.1, 5.2 | `api/comptes/PremiereConnexionTest#administrateurPlateformeInitial` (absence d'espace) | réalisée : passe (2026-12-09) |
| ACC-02 | ACC-02-S5 | D5 | 5.1, 5.2 | `api/comptes/InscriptionOuverteTest#inscriptionOuverteCreeLeCompteSansInvitationNiEspace` | réalisée : passe, échoue sans la condition `ouverte` (2026-12-09) |

## Preuves

Points 1 à 3 : preuves de chaque tâche cochée ci-dessus.

Tâches 4.1 à 6.1 (2026-12-09) :

- Essai de mutation de 5.2 : la condition `"ouverte".equalsIgnoreCase(modeInscription)` retirée de `ComptesService.creer`, `InscriptionOuverteTest` échoue (`Expected status code <200> but was <403>`, 1 échec) ; le code est restauré (`git status` sans modification de `argos-server/src/main`).
- `mvn -B -f argos-server/pom.xml clean verify` : BUILD SUCCESS, 1822 tests, 0 échec, 0 erreur, 1 ignoré ; `node scripts/verifier-couverture-modules.mjs` sans erreur.
- `openspec validate appliquer-reliquats-documentation --strict` réussit ; `openspec validate --specs --strict` : 20 sur 20 ; `node scripts/verifier-docs.mjs`, `node scripts/inventaires-docs.mjs`, `node scripts/verifier-nommage.mjs` sans erreur ; `node --test scripts/*.test.mjs` : 179 tests verts ; `archgate check` sans violation.
- `ACC-02` reste [PROPOSITION] jusqu'à l'archivage du changement (« Workflow follow-up »).

## Workflow follow-up

- Basculer la ligne Source d'ACC-02 du delta `specs/comptes-acces/spec.md` et ACC-02-S3 à S5 de la fiche `comptes-acces` de [PROPOSITION] à [EXIGENCE] maintenant que 5.1 et 5.2 sont prouvées, au moment où le changement est archivé : le statut est posé pour l'exigence entière et non par scénario (décision du porteur du projet, 2026-12-08), et une exigence d'un changement actif reste [PROPOSITION] (décision du porteur, sprint 6).
- Archiver uniquement sur demande explicite (`openspec archive appliquer-reliquats-documentation`).
- Après archivage, repointer les liens de la fiche vers la spec principale, puis exécuter `node scripts/verifier-docs.mjs`.
- Mettre à jour le statut d'AUD-DOC-45, AUD-DOC-48 et AUD-DOC-41 dans le prochain état d'audit.
