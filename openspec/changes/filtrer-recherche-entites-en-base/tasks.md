# Tâches : filtrer la recherche d'entités en base

<!--
Constat source : AUD-PER-45 (/docs/audit/2026-12-14/findings.md). Décision du porteur du projet du 2026-12-15 : mesurer d'abord le p95 avec 5 000 entités, puis filtrer en base sur une colonne de nom normalisé par le serveur, avec LIMIT en base, sans extension PostgreSQL.
Migration : V60, réservée par la décision du porteur (libre au 2026-12-15 d'après node .claude/scripts/numeros-libres.mjs). Revérifier avant la fusion : node .claude/scripts/numeros-libres.mjs, changements actifs (openspec/changes/), arc42 §8.7.
-->

## 1. Mesure de départ

- [x] 1.1 Écrire le jeu de 5 000 copies locales (deux alias accentués chacune, types variés) et le script de mesure du p95 de `GET /api/v1/entites` sous `e2e/performance/` (modèle : `e2e/performance/pages-profondes.mjs`), avec les textes de design.md « Performance et stratégie de mesure », sans clé TMDB ni contact MusicBrainz, comptes et limite de débit adaptés — couvre ENT-21 (mesure) — vérification : le script s'exécute par une commande documentée dans `e2e/README.md`
- [x] 1.2 Exécuter la mesure sur la branche de base, avant tout changement du code de production, et versionner le rapport « avant » dans `e2e/resultats/performance/` — couvre ENT-21 (mesure) [DÉCISION — porteur du projet, 2026-12-15] — vérification : rapport versionné (p95 par texte, révision, environnement)

## 2. Formes normalisées en base (V60)

- [x] 2.1 Revérifier le numéro (`node .claude/scripts/numeros-libres.mjs`, changements actifs, arc42 §8.7) puis écrire d'abord le test de migration `chain/MigrationV60Test` (nom proposé, sous `argos-server/src/test/java/io/argos/`, modèle `chain/MigrationV58Test`) : `BaseJetable.migrer("59")`, copies avec et sans alias, `migrer("60")` ; colonnes nulles, contrainte `entite_noms_normalises_ck` (INV-2), index présents — couvre ENT-21-S4 (INV-2) — vérification : le test échoue avant 2.2
- [x] 2.2 Écrire `V60__noms_normalises_des_entites.sql` selon design.md « Persistance et intégrité » (skill `migration-flyway`) — couvre ENT-21 — vérification : 2.1 passe ; `CouvertureRlsTest`, `ProprieteTablesTest`, `ConservationCompleteTest` verts ; revue `relecteur-donnees`
- [x] 2.3 Écrire d'abord le test des trois écritures (`RegistreEntites.copier`, `StockMusique.enregistrer`, `StockOeuvres.assurer`) : formes normalisées égales à `TexteComparable.normaliser` du nom et de chaque alias (INV-1), puis écrire ces formes dans la même instruction — couvre ENT-21-S3 (INV-1) — vérification : le test échoue avant, passe après ; `CollecteMusiqueTest`, `CollecteSortiesTest` verts
- [x] 2.4 Écrire d'abord le test de la reprise (lots, garde sur le nom et les alias lus, copie modifiée entre la lecture et l'écriture non écrasée, frontière d'erreur par copie), puis la tâche `entites-reprise-noms` (`RepriseNomsEntites`, nom proposé) et le réglage `argos.entites.reprise-noms.cadence=1h` (`%test` : `off`) — couvre ENT-21-S4 (D2) — vérification : le test passe ; `MigrationV60Test` vérifie la recherche avant et après la reprise

## 3. Recherche filtrée en base et liste locale incomplète (ENT-21)

- [x] 3.1 Écrire d'abord `entites/RechercheEntitesTest` (nom proposé, sous `argos-server/src/test/java/io/argos/`) : 5 001 copies et « zidane » ; « BJORK » et « MUNDSDOTTIR » ; « 0% » ; 250 puis 200 copies contenant « star » ; univers `univers:star-wars` trouvé par « guerre » avec 250 copies contenant « guerre » ; copie non reprise trouvée — couvre ENT-21-S1, S2, S4 à S8 (INV-3 à INV-5) — vérification : S1 et S5 échouent avant 3.2
- [x] 3.2 Réécrire `RechercheEntites.copiesLocales` selon design.md D3 (requête filtrée, 201 lignes, copies non reprises comparées en Java, borne de 200 sur l'union), retirer `COPIES_MAX`, porter `localesIncompletes` dans `Reponse` ; normaliser les fiches publiées au chargement de `CatalogueMedias` et `CatalogueUnivers` (D4) — couvre ENT-21-S1 à S8 — vérification : 3.1 passe ; `UniversEntitesTest`, `SourceTmdbTest`, `SourceMusicBrainzTest`, `LimiteDebitEntitesTest` verts ; `EXPLAIN (ANALYZE, BUFFERS)` consigné dans la revue `relecteur-donnees`
- [x] 3.3 Écrire d'abord dans `api/EntitesResourceTest` le champ `localesIncompletes` (vrai avec 201 copies correspondantes, faux avec 200), puis l'ajouter à `EntiteVue` (`@Schema`) et à `SuiviDesEntites.rechercher` ; régénérer `argos-ui/src/api/openapi.json` et compléter `argos-ui/src/api/entites.ts` (skill `point-api`) — couvre ENT-21-S5, S6 (D5) — vérification : le test passe ; contrôle du contrat OpenAPI de l'intégration continue vert
- [x] 3.4 Écrire d'abord dans `argos-ui/tests/vues/entites.spec.ts` le message de liste locale incomplète (affiché si un résultat porte `localesIncompletes`, absent sinon, annoncé par une zone `output` comme la mention de recherche externe), puis l'ajouter à `argos-ui/src/contenu/entites.ts` et `argos-ui/src/views/RechercheEntites.vue` dans les quatre mises en page — couvre ENT-21-S5 — vérification : `npm --prefix argos-ui test`, `npm --prefix argos-ui run typecheck`, `npm --prefix argos-ui run build` verts ; revue `relecteur-ihm-desktop`
- [x] 3.5 Rejouer la mesure de 1.2 sur la branche et versionner le rapport « après » dans `e2e/resultats/performance/` — couvre ENT-21 (mesure) — vérification : rapport versionné ; p95 comparé à la cible de 500 ms [DÉCISION — porteur du projet, 2026-12-15, Q-3]
- [x] 3.6 Mettre à jour la fiche `/docs/specifications/entites-suivies.md` (en-tête : changement `filtrer-recherche-entites-en-base` ; tableau de l'API : `localesIncompletes` ; règles de recherche ; critères d'acceptation ; traçabilité ENT-21 [PROPOSITION — `filtrer-recherche-entites-en-base`] ; question sur la latence : cible de la recherche locale) — couvre ENT-21 — vérification : `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.7 Écrire d'abord `entites/TexteChercheMinimalTest` (texte vide ou d'une lettre une fois sans accents, refusé avant toute lecture), puis le refus dans `RechercheEntites.chercher`, le cas HTTP dans `api/EntitesResourceTest` et la description du contrat — couvre ENT-22-S1 (décision du porteur, 2026-12-16) — vérification : le test échoue avant, passe après
- [x] 3.8 Écrire le cas S2 de `entites/TexteChercheMinimalTest` : un texte dont le signe combinant non latin est retiré comme un accent (« का », signes thaï seuls) est refusé en 400 ; le comportement existe, le test le fige — couvre ENT-22-S2 [DÉCISION — porteur du projet, 2026-12-18 : garder la limite et la documenter] — vérification : le test passe, aucune ligne de production modifiée
- [x] 3.9 Écrire d'abord le refus d'un texte sans caractère une fois sans accents dans `CatalogueSujets.rechercher` et `api/SujetsResourceTest`, puis factoriser la règle d'ENT-22 dans `catalog.TexteCherche` (entités, métiers, sujets, territoires ; message commun) — couvre SUJ-14-S1 [DÉCISION — porteur du projet, 2026-12-18] — vérification : `CatalogueSujetsTest`, `SujetsResourceTest`, `TexteChercheTest` ; les cas échouent avant, passent après

## 4. Documentation durable et décisions

- [x] 4.1 Mettre à jour arc42 §8 (`docs/architecture/arc42/08-concepts-transverses.md` : tâche `entites-reprise-noms` dans le tableau des tâches planifiées ; ligne V60 de l'inventaire, attribution au changement, retour arrière et remise à `NULL` après un retour à un serveur antérieur, §8.7), `docs/architecture/diagrams/d-13-modele-physique.md` (colonnes et index d'`entite`) et, si la mesure y est reportée, QS-06 de `docs/architecture/quality/scenarios.md` ; inventaire des diagrammes inchangé — couvre ENT-21 — vérification : `node scripts/verifier-docs.mjs` sans erreur ; D-13 validé par l'outil Mermaid
- [x] 4.2 Aucun ADR : application d'ADR-0032 (design.md D1 à D5) — vérification : revue

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement — vérification : `openspec validate filtrer-recherche-entites-en-base --strict` réussit ; `node scripts/verifier-docs.mjs`, `node scripts/verifier-nommage.mjs`, `node scripts/verifier-configuration.mjs` sans erreur
- [x] 5.2 Revérifier le numéro V60 juste avant la fusion (`node .claude/scripts/numeros-libres.mjs`, changements actifs, arc42 §8.7) — vérification : aucune autre branche ni aucun changement actif ne porte V60
- [x] 5.3 Rejouer les contrôles de non-régression — vérification : `mvn -B -f argos-server/pom.xml clean verify` vert (intégration continue, JDK 17) ; `npm --prefix argos-ui test` et `npm --prefix e2e test` (intégration continue) verts ; `archgate check` sans erreur ; revues `relecteur-donnees`, `relecteur-serveur`, `relecteur-non-regression`

## Décisions prises pendant l'implémentation

Session pilotée : décisions réversibles prises sans le porteur, à confirmer au besoin.

- ENT-21-S2 : le texte « gudmunds » ne peut pas correspondre, car `TexteComparable.normaliser` ne décompose pas « ð » (« Guðmundsdóttir » devient « guðmundsdottir »). Le scénario cherche donc « MUNDSDOTTIR » (spec.md, 3.1). Faire traiter « ð » en « d » changerait toutes les comparaisons de texte : question au porteur, par le coordinateur.
- `RegistreEntitesTest.ent01S2CopieMinimale` : la liste exacte et fermée des colonnes d'`entite` compte `alias_normalises` et `nom_normalise`, des formes dérivées du nom et des alias, sans donnée nouvelle (ENT-01-S2). La liste n'est pas affaiblie.
- ENT-21-S4 (recherche avant et après la reprise) est prouvé par `entites/RechercheEntitesTest`, qui dispose des beans, et non par `chain/MigrationV60Test`, qui ne travaille que sur une base jetable.
- INV-2 : la contrainte `entite_noms_normalises_ck` n'impose que la nullité conjointe. Une contrainte de cardinalité refuserait la collecte musicale d'un serveur antérieur gardé sur une base en V60 ; le serveur écrit un alias normalisé par alias (`NomsNormalises`).
- Index `entite_nom_normalise (nom_normalise COLLATE "C", identifiant COLLATE "C")` : la base est créée avec la collation par défaut de l'image PostgreSQL, et l'ordre des identifiants doit suivre celui de Java pour que la borne retienne les 200 premières copies.
- `StockOeuvres.assurer` en conflit ne pose le nom normalisé que sur une copie déjà reprise : une copie non reprise garde ses deux formes nulles et reste à la tâche de reprise.
- `q` portant un caractère de contrôle : refusé en 400 `DONNEE_INVALIDE`. Le texte cherché atteint la base, qui refuse le caractère nul (`EntitesResourceTest.leTexteNePorteAucunCaractereDeControle`, 500 avant la correction).
- Tests serveur locaux : le Keycloak des Dev Services n'a pas démarré en 60 s sur le poste chargé. Les tests ont tourné contre un Keycloak de test de la même image et du même royaume (`-Dquarkus.keycloak.devservices.enabled=false -Dquarkus.oidc.auth-server-url=…`), retiré ensuite ; la CI utilise les Dev Services.
- Campagne de mesure : `ARGOS_E2E_PORT_BASE` choisit le port de la base E2E (55432 par défaut), quand Windows réserve la plage qui contient 55432.

## Preuves

- 1.2 : `e2e/resultats/performance/recherche-entites-2026-12-15-avant.json` (révision bad09e5f, 5 000 copies) : p95 213,9 ms (`an`), 211,1 ms (`zygmunt`), 192,5 ms (`hélène`), 58,8 ms (`an`, type `PERSONNE`).
- 3.5 : `e2e/resultats/performance/recherche-entites-2026-12-15-apres.json` (révision 6204d294, 5 000 copies reprises) : p95 46,7 ms (`an`), 43,5 ms (`zygmunt`), 36,3 ms (`hélène`), 34,8 ms (`an`, type `PERSONNE`), tous sous la cible de 500 ms ; `localesIncompletes` vrai pour les trois textes fréquents ; plans relevés : moins de 6 ms d'exécution en base. Les mesures du poste varient avec la charge des autres builds : une passe intermédiaire sous forte charge relevait jusqu'à 342,5 ms pour le texte avec type, sous la cible elle aussi.
- 2.1, 2.3 : avant V60 et les écritures, `MigrationV60Test` (Flyway : aucune migration 60), `NomsNormalisesEntitesTest` (5 erreurs, colonnes absentes) et `RegistreEntitesTest.ent01S2CopieMinimale` échouent ; ils passent après.
- 3.1 : avec V60 et l'ancienne recherche, `RechercheEntitesTest` échoue sur S1 (copie 9000001 absente), S5 et S8 (250 copies rendues) et sur l'union reprises et non reprises ; les 8 tests passent après 3.2.
- 3.4 : avant l'IHM, 7 tests Vitest et 1 test `node --test` échouent ; après, `npm --prefix argos-ui test` (692 tests), `typecheck` et `build` réussissent.
- 3.3 : `argos-ui/src/api/openapi.json` régénéré par `ContratClientIhmTest -Dargos.contrat.regenerer=true` : ajout de `localesIncompletes` et descriptions, rien de retiré.
- 4.1 : `node scripts/verifier-docs.mjs` sans erreur ; bloc `erDiagram` de D-13 validé par l'outil Mermaid.
- 5.1 : `openspec validate filtrer-recherche-entites-en-base --strict` valide ; `verifier-docs`, `verifier-nommage`, `verifier-configuration` sans erreur ; `archgate check` sans erreur.
- 5.3 : sur le poste (JDK 24, hors profil `integration-continue`), `mvn -B -f argos-server/pom.xml clean verify` réussit (2 943 tests, 4 tests d'intégration, PMD, seuils JaCoCo ; `verifier-couverture-modules` : `entites` 94,9 % des lignes, 87,1 % des branches) ; `npm --prefix argos-ui test`, `typecheck`, `build`, `npm --prefix e2e run typecheck`, `openspec validate --all --strict`, `archgate check` réussissent ; revues `relecteur-donnees`, `relecteur-serveur`, `relecteur-ihm-desktop`, `relecteur-non-regression` sans constat bloquant, constats corrigés ou consignés ci-dessus. Les parcours Playwright et le JDK 17 sont prouvés par l'intégration continue de la pull request, condition de sa fusion.
- 5.2 : V60 n'est portée que par cette branche (main s'arrête à V59 ; aucune branche distante, aucun worktree, aucun changement actif).

## Matrice de traçabilité

| Exigence | Scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| ENT-21 | ENT-21-S1 | D3 ; DC-1 | 3.1, 3.2 | `entites/RechercheEntitesTest` | vérifiée (échoue avant 3.2, passe après) |
| ENT-21 | ENT-21-S2 | D1, D3 ; INV-1 | 2.3, 3.1, 3.2 | `entites/RechercheEntitesTest` | vérifiée |
| ENT-21 | ENT-21-S3 | D1 ; DC-2 ; INV-1 | 2.3 | `entites/NomsNormalisesEntitesTest` | vérifiée (échoue avant 2.3, passe après) |
| ENT-21 | ENT-21-S4 | D2 ; DC-2 ; INV-3 | 2.1, 2.4, 3.1 | `chain/MigrationV60Test`, `entites/RepriseNomsEntitesTest`, `entites/RechercheEntitesTest` | vérifiée |
| ENT-21 | ENT-21-S5 | D3, D5 ; DC-1 ; INV-4 | 3.1 à 3.4 | `entites/RechercheEntitesTest`, `api/EntitesResourceTest`, `argos-ui/tests/vues/entites.spec.ts`, `argos-ui/tests/entites.test.mjs` | vérifiée (échoue avant 3.2 et 3.4, passe après) |
| ENT-21 | ENT-21-S6 | D3, D5 ; INV-4 | 3.1, 3.3 | `entites/RechercheEntitesTest`, `api/EntitesResourceTest` | vérifiée |
| ENT-21 | ENT-21-S7 | D3 ; INV-5 | 3.1, 3.2 | `entites/RechercheEntitesTest` | vérifiée |
| ENT-21 | ENT-21-S8 | D4 ; DC-1 | 3.1, 3.2 | `entites/RechercheEntitesTest` | vérifiée (échoue avant 3.2, passe après) |
| ENT-22 | ENT-22-S1, ENT-22-S2 | INV-5 | 3.7, 3.8 | `entites/TexteChercheMinimalTest`, `api/EntitesResourceTest` | vérifiée (S1 échoue avant 3.7 et passe après ; S2 passe, le comportement existe) |
| SUJ-14 | SUJ-14-S1 | INV-5 | 3.9 | `catalog/sujet/CatalogueSujetsTest`, `api/SujetsResourceTest`, `catalog/TexteChercheTest` | vérifiée (échoue avant 3.9, passe après) |
| ENT-21 | mesure (décision du porteur) | « Performance et stratégie de mesure » | 1.1, 1.2, 3.5 | rapports « avant » et « après » sous `e2e/resultats/performance/` | réalisée (p95 sous 500 ms avant et après) |

## Workflow follow-up

- Basculer dans la fiche `entites-suivies` le statut [PROPOSITION] d'ENT-21 en [EXIGENCE] ou [EXISTANT] selon les preuves obtenues.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive filtrer-recherche-entites-en-base`).
- Après archivage, remplacer dans les fiches les liens vers `/openspec/changes/filtrer-recherche-entites-en-base/` par la spec principale ou le dossier d'archive, puis exécuter `node scripts/verifier-docs.mjs`.
- Mettre à jour le statut d'AUD-PER-45 dans le prochain état d'audit.
