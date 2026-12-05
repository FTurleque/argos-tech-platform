# Tâches : appliquer les décisions restées en suspens après le solde documentaire du sprint 5

<!--
Constats : AUD-DOC-45, AUD-DOC-48, AUD-TST-37, AUD-DOC-41 (/docs/audit/2026-12-05/findings.md).
Décision du porteur du projet du 2026-12-05 : cinq points, chacun vérifié non appliqué sur main (c3d58b7).
Aucune migration Flyway, aucun ADR nouveau, aucune décision d'ADR modifiée.
-->

## 1. Renovate borné à la 3.40 LTS de Quarkus (ADR-0034)

- [ ] 1.1 Passer la règle Quarkus de `renovate.json` (`:55-58`) à `"allowedVersions": "<3.41.0"` et réécrire sa description (correctifs de la 3.40 LTS seulement, ADR-0034), selon design.md D1 — couvre AUD-DOC-45 (`adr/0034:68`) — vérification : `npx --yes --package renovate -- renovate-config-validator renovate.json` sans erreur ; `git diff renovate.json` limité à la règle Quarkus ; la pull request `renovate/quarkus.platform.version` ouverte est relue contre la règle
- [ ] 1.2 Remplacer la note d'écart d'ADR-0034 (`adr/0034-integration-continue-github-actions-renovate.md:16`) par une note datée qui décrit la règle `<3.41.0` — couvre AUD-DOC-45 — vérification : `git diff` de l'ADR limité aux notes ; `node scripts/inventaires-docs.mjs` et `node scripts/verifier-docs.mjs` sans erreur

## 2. Date d'acceptation d'ADR-0025

- [ ] 2.1 Passer au 2026-11-18 l'en-tête `- **Date** :` d'ADR-0025 (`adr/0025-produit-ouvert-projet-personnel.md:11`), sa ligne du tableau d'arc42 §9.1 (`09-decisions.md:37`) et réécrire la décision consignée à `09-decisions.md:94` (acceptation le 2026-11-18, décision du porteur du projet du 2026-12-05), selon design.md D2 — couvre AUD-DOC-45 (`09-decisions.md:89`, ex-86 ; RD-3) — vérification : `node scripts/inventaires-docs.mjs` sans erreur ; aucune ligne d'ADR-0025 ne porte plus 2026-11-16 dans ces deux fichiers (`git grep -n "2026-11-16" -- docs/architecture/adr/0025-produit-ouvert-projet-personnel.md docs/architecture/arc42/09-decisions.md`)

## 3. Règle d'ADR-0031 dans `CollecteWeb` et `Enricher`

- [ ] 3.1 Écrire d'abord, dans `argos-server/src/test/java/io/argos/signal/web/CollecteWebTest.java` et `argos-server/src/test/java/io/argos/vulnintel/EnricherTest.java`, un test par méthode déléguée qui l'appelle avec un instant fixé (sélection des sources échues de `CollecteWeb` ; mise en file et rattrapage d'`Enricher`) — couvre AUD-DOC-45 (`adr/0031:77`, RD-1) — vérification : les nouveaux tests ne compilent pas avant 3.2 (méthodes absentes) ; les tests existants sont inchangés
- [ ] 3.2 Refondre `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java` (`:128`, `:132`) et `argos-server/src/main/java/io/argos/vulnintel/Enricher.java` (`:92`, `:155`) selon design.md D3, à comportement constant (skill `refactorer`) — couvre AUD-DOC-45 (RD-1) — vérification : tests de 3.1 verts ; `signal/web/CollecteWebTest`, `vulnintel/EnricherTest`, `vulnintel/RattrapageEnrichissementTest`, `chain/EnrichissementCleNvdTest` inchangés et verts ; `mvn -B -f argos-server/pom.xml clean verify` vert ; `node .claude/scripts/verifier-changements.mjs` sans hausse de complexité ni de duplication ; revue `relecteur-serveur`
- [ ] 3.3 Remplacer la note d'écart d'ADR-0031 (`adr/0031-planification-quarkus-scheduler.md:16`) : `collecte-veille-web` et `vulnintel-rattrapage` reçoivent l'instant courant, avec l'exception justifiée de la fin de passage de `CollecteWeb` ; l'écart d'`argos-activite-purge` reste consigné — couvre AUD-DOC-45 — vérification : `git diff` de l'ADR limité aux notes ; `node scripts/verifier-docs.mjs` sans erreur (méthodes citées résolues)

## 4. Forme unique des preuves des fiches

- [ ] 4.1 Réécrire sous la forme `paquet/Classe#méthode` (classe seule : `paquet/Classe` ; méthode disparue : « preuve manquante ») toutes les preuves de test Java des fiches de `docs/specifications/`, selon design.md D4. Recensement au 2026-12-05, sur l'arbre fusionné avec main (`c3d58b7`) : 109 citations sur 78 lignes, ventilées par fiche ainsi :
  - `activite-projets` 14, `affichage-personnalise` 3, `alertes-digests` 6, `collecte-avis-securite` 2, `comptes-acces` 1, `correlation-impact` 3, `inventaire-sbom` 3 ;
  - `profil-artiste` 6, `profils-veille` 6, `radar-standards` 8, `recherche-veille` 10, `serveur-mcp` 3, `veille-reglementaire` 10, `veille-rss-web` 3 ;
  - compte par lignes, obtenu par ``grep -cE '`[A-Z][A-Za-z0-9]*Test(\.[a-z]|\s:\s[a-z]|#[a-z])|`[a-z0-9_]+(\.[a-z0-9_]+)*\.[A-Z][A-Za-z0-9]*#[a-z]|\.java#[a-z]' docs/specifications/*.md`` ;
  - y ajouter les classes de test citées seules, sans paquet.

  Couvre AUD-DOC-48 et AUD-TST-37 (RD-2). Vérification : `node scripts/verifier-docs.mjs` sans erreur (chaque ancre résolue) ; la recherche ci-dessus rend 0 pour chaque fiche ; les colonnes de preuve ne citent plus de classe `…Test` sans paquet

## 5. Scénarios ACC-02-S3 à S5

- [ ] 5.1 Reporter le delta `specs/comptes-acces/spec.md` (ACC-02 : S3 refus sans invitation, S4 administrateur plateforme initial, S5 mode `ouverte`) dans la fiche `/docs/specifications/comptes-acces.md` : critères d'acceptation, règle de `:70` alignée sur les trois cas admis, matrice (`:226`) avec une ligne par scénario sous la forme de D4, marquées [PROPOSITION — `appliquer-reliquats-documentation`] ; DF-ACC-1 relu contre les trois cas — couvre ACC-02-S3 à S5 (D5) — vérification : `openspec validate appliquer-reliquats-documentation --strict` réussit ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 5.2 Écrire le test d'ACC-02-S5 (profil de test Quarkus `argos.comptes.inscription=ouverte` : compte créé sans invitation, sans administration de la plateforme, sans espace) et compléter `api/comptes/PremiereConnexionTest#administrateurPlateformeInitial` par l'absence d'espace (ACC-02-S4) — couvre ACC-02-S4, S5 — vérification : les tests passent sur le code actuel (comportement livré, `ComptesService.java:86`) ; le test de S5 échoue si la condition `ouverte` est retirée de `creer` (essai consigné sous « Preuves », code restauré) ; `mvn -B -f argos-server/pom.xml clean verify` vert

## 6. Vérifications d'intégration

- [ ] 6.1 Valider le changement — vérification : `openspec validate appliquer-reliquats-documentation --strict` réussit ; `node scripts/verifier-docs.mjs`, `node scripts/inventaires-docs.mjs`, `node --test scripts/*.test.mjs` sans erreur ; `mvn -B -f argos-server/pom.xml clean verify` vert

## Matrice de traçabilité

| Exigence ou constat | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-45 (ADR-0034) | — | D1 | 1.1, 1.2 | `renovate-config-validator` | non réalisée |
| AUD-DOC-45 (ADR-0025) | — | D2, RD-3 | 2.1 | `inventaires-docs` ; recherche de 2.1 | non réalisée |
| AUD-DOC-45 (ADR-0031) | — | D3, RD-1 | 3.1, 3.2, 3.3 | tests des méthodes déléguées (à écrire) ; `signal/web/CollecteWebTest`, `vulnintel/EnricherTest`, `vulnintel/RattrapageEnrichissementTest`, `chain/EnrichissementCleNvdTest` | à écrire |
| AUD-DOC-48, AUD-TST-37 | — | D4, RD-2 | 4.1 | `node scripts/verifier-docs.mjs` ; recherche de 4.1 | non réalisée |
| ACC-02 | ACC-02-S1 | D5 | 5.1 | `api/comptes/PremiereConnexionTest#premiereConnexionCreeLeCompteSansEspace` | test existant |
| ACC-02 | ACC-02-S2 | D5 | 5.1 | `api/comptes/PremiereConnexionTest#connexionRefuseeParLeFournisseur` | test existant |
| ACC-02 | ACC-02-S3 | D5 | 5.1 | `api/comptes/PremiereConnexionTest#inscriptionSansInvitationRefusee` | test existant |
| ACC-02 | ACC-02-S4 | D5 | 5.1, 5.2 | `api/comptes/PremiereConnexionTest#administrateurPlateformeInitial` (absence d'espace à ajouter) | partielle |
| ACC-02 | ACC-02-S5 | D5 | 5.1, 5.2 | test du mode `ouverte` | à écrire |

## Preuves

À consigner à l'application (tâches 1.1, 3.2, 4.1, 5.2, 6.1).

## Workflow follow-up

- Basculer ACC-02-S3 à S5 de [PROPOSITION] à [EXIGENCE] dans la fiche `comptes-acces` selon les preuves obtenues.
- Archiver uniquement sur demande explicite (`openspec archive appliquer-reliquats-documentation`).
- Après archivage, repointer les liens de la fiche vers la spec principale, puis exécuter `node scripts/verifier-docs.mjs`.
- Mettre à jour le statut d'AUD-DOC-45, AUD-DOC-48 et AUD-DOC-41 dans le prochain état d'audit.
