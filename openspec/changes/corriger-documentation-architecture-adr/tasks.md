# Tâches : corriger arc42, ses diagrammes et les notes des ADR

<!--
Changement documentaire (AUD-DOC-45, AUD-DOC-46, AUD-DOC-51), skip_specs: true ; s'y ajoutent, par décision du porteur du projet du 2026-12-05, la règle Quarkus de renovate.json (Q-2) et le refactoring à comportement constant de CollecteWeb et Enricher (Q-4).
Aucune migration Flyway, aucun ADR nouveau, aucune décision d'ADR modifiée. Constats : /docs/audit/2026-12-05/README.md (détail : findings.md).
Lignes revérifiées au HEAD 8ec6271 (identiques à 5be2c83 pour ces fichiers) ; « audit : :NN » signale une ligne de la preuve d'origine qui a bougé.
Chaque bloc Mermaid modifié est validé avant de pousser (outil de validation Mermaid ; la CI le rend avec --rendu).
-->

## 1. Vue d'exécution, arc42 §6 (AUD-DOC-46)

- [ ] 1.1 Corriger le diagramme de §6.1 de `/docs/architecture/arc42/06-vue-execution.md` — couvre AUD-DOC-46 (RD-1) — vérification : bloc validé ; aucun « ; » dans un message ; relecture contre les preuves :
  - `:24` : remplacer « soumettre l'item à classification » et le chargement des technologies référencées par l'enregistrement du signal qui émet `SignalChanged`, lequel met en file l'enrichissement et la corrélation (`signal/SignalRecorder.java:60-123`, `vulnintel/Enricher.java:90`, `impact/CorrelationEngine.java:93`) ;
  - `:34` : supprimer l'alternative « analyse IA autorisée et nécessaire » qui remplace le calcul ; la corrélation est toujours déterministe, l'analyse IA est un complément informatif, après publication, qui ne crée aucun impact (`CorrelationEngine.java:158-215`).
- [ ] 1.2 Corriger §6.1.1 — couvre AUD-DOC-46 — vérification : bloc validé ; relecture :
  - `:78` : retirer « aucune livrée : état INDISPONIBLE » ; une implémentation de `ResumeIa` est livrée (`alerting/ResumeIaPasserelle.java:31`), comme le dit `:93` ;
  - `:93` : l'évaluation est asynchrone (`MoteurAlertes.java:142`, `@ObservesAsync`) et l'envoi SMTP est fait par la tâche d'envoi, en accord avec `:43` et `:57` et arc42 §8 (`08-concepts-transverses.md:337`).
- [ ] 1.3 Corriger §6.2 `:142` : un 403 portant `Retry-After` ou un message « rate limit » est aussi un quota épuisé (`scm/ForgeHttp.java:96-119`) — couvre AUD-DOC-46 — vérification : bloc validé
- [ ] 1.4 Réécrire §6.5 (`:251-279`) d'après l'état livré (design.md D4) : `:255` et suivantes (« hypothèses à valider », services, migrations et tests « futurs ») et `:213` (« Règles proposées ») deviennent des faits avec leur preuve (ADR-0031 Accepté, `V3__collecte_avis_securite.sql`, méthodes `@Scheduled`, `chain/ResilienceTest`) ; retirer le risque de webhooks (`:272`), sans objet — couvre AUD-DOC-46 — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur (chemins cités existants)
- [ ] 1.5 Corriger §6.7 à §6.9 — couvre AUD-DOC-46 — vérification : blocs validés ; relecture :
  - `:358` : l'import planifié des inventaires est actif dans la pile E2E, toutes les 5 secondes (`e2e/support/pile.mjs:38`) ; même texte que `corriger-documentation-securite-exploitation` (tâche 4.3) ;
  - `:388` : la recorrélation s'exécute sur le fil de l'import, après validation et avant la réponse (`CorrelationEngine.java:102`, `AFTER_SUCCESS` ; arc42 §8 `:339`) : message synchrone, pas `-)` ;
  - `:418-419` : un avis différent de 1 n'est pas journalisé (`impact/SuggestionsRadar.java:115-117`) : retirer « journaliser ».

## 2. Vue de blocs, déploiement, glossaire, README d'architecture (AUD-DOC-46)

- [ ] 2.1 Corriger `/docs/architecture/arc42/05-vue-blocs.md` — couvre AUD-DOC-46 — vérification : blocs validés ; relecture :
  - `:27` : `BACK -->|HTTPS/webhooks| EXT` devient `HTTPS` ; aucun webhook émis ni reçu (`inventory/ImportPlanifie.java:27`, `:144`, `06-vue-execution.md:358`) ;
  - `:93` (D-05.2) : retirer `SIGNAL --> RELEASE` et la relation `signal` → `reg-intel` ; aucune dépendance ni flux (`ModuleBoundariesTest`, table `ALLOWED`) ;
  - `:338-341` et la relation « Workspace regroupe Source » (`:328`) : point tranché par le schéma — source d'avis globale (`V3__collecte_avis_securite.sql:5-13`), source web d'espace ou personnelle (`V10__veille_rss_web.sql:7-27`) ; aligner sur le glossaire (`12-glossaire.md:19`).
- [ ] 2.2 Corriger `/docs/architecture/arc42/07-vue-deploiement.md:75` : contrôle de santé sur chaque conteneur hors l'outil `age` (`compose.yaml:305-311`), comme D-11 (`d-11-deploiement-cible.md:68`) — couvre AUD-DOC-46 — vérification : relecture
- [ ] 2.3 Corriger `/docs/architecture/arc42/12-glossaire.md:9` (ProjectActivity) : compteurs par jour et par type, seule forme conservée (`V14__activite_projets.sql:11-19`, `:10`) ; ni événement conservé ni type « déploiement » — couvre AUD-DOC-46 — vérification : relecture
- [ ] 2.4 Corriger `/docs/architecture/README.md:9` : le Synology est la cible décidée (ADR-0026), pas un état livré ; la recette R-8 et l'exploitation sur le NAS restent à faire (`/docs/deploiement/recette-poste.md:16`, `11-risques-dette.md:43`, `07-vue-deploiement.md:114`) — couvre AUD-DOC-46 (RD-1) — vérification : relecture

## 3. Concepts transverses, qualité et risques (AUD-DOC-46)

- [ ] 3.1 Corriger `/docs/architecture/arc42/08-concepts-transverses.md` — couvre AUD-DOC-46 — vérification : relecture ; bloc D-18 validé ; `node scripts/inventaires-docs.mjs` et `node scripts/verifier-docs.mjs` sans erreur :
  - `:108` : la collecte immédiate d'activité est limitée à 6 requêtes par minute (`argos.forges.debit`, `api/ActiviteResource.java:70-82`, `:127`, `application.properties:328`) ; seule la synthèse est à 10 ;
  - `:146` (audit : :141) : « stratégie de dépréciation documentée » : aucune n'existe ; l'écrire comme manque (prévu, non documenté) ;
  - `:184` (audit : :179) : dans la pile E2E, l'enrichissement (`vulnintel-enrichissement`, 30 s, et son rattrapage) reste actif et interroge les sources simulées (`e2e/support/pile.mjs:21-54`, `application.properties:103`, `:108`) ;
  - `:431` (audit : :426), premier passage : compléter la liste des garde-fous avec `AUCUN_AVIS_ELIGIBILITE` et `SOURCES_VERIFIEES` (`catalog/profil/TypeGardeFou.java:11-19`, `catalog/profils/artiste.json:20-23`, `05-vue-blocs.md:246`) ;
  - `:431`, second passage, et `:428` : la table `signal` ne porte aucune rubrique (`V3__collecte_avis_securite.sql:75-90`) ; les rubriques viennent des manifestes et la veille les restitue (`api/veille/VeilleProfilsResource.java:43-46`, `:93`) ; supprimer la contradiction ;
  - `:446` (audit : :441, D-18) : ajouter l'étape des suggestions de l'IA que la tâche exécute (`alerting/RappelsRadar.java:121`, §6.9 `06-vue-execution.md:399-423`).
- [ ] 3.2 Corriger `/docs/architecture/quality/scenarios.md` et `/docs/architecture/risks/register.md` (design.md D4) — couvre AUD-DOC-46 — vérification : relecture :
  - `scenarios.md:10` (QS-04, « même webhook reçu plusieurs fois ») et `:18` (QS-12, « webhook avec signature invalide ») : reformuler sur les entrées réelles (même avis ou même document d'inventaire reçu plusieurs fois ; requête forgée sans jeton) ou marquer sans objet ; aucun webhook (`03-contexte-perimetre.md:47`) ;
  - `register.md:19` (R-13, « secret webhook/API ») : « secret d'API ou de forge » ;
  - `register.md:20` (R-14) : « backoff » existe ; « delta sync, ETag/cache, métriques quota » prévus, non implémentés (aucun `ETag|If-None-Match|If-Modified-Since` dans `argos-server/src/main/java`), comme R-12 `:18`, le prévu marqué [PROPOSITION] [DÉCISION — décision du porteur du projet, 2026-12-05, Q-3] ;
  - `scenarios.md:32-36` : rétention tranchée pour les données journalisées (ADR-0041 Accepté, défauts encore ouverts en §8) ; accessibilité traitée en partie (`/docs/architecture/quality/audit-accessibilite-mises-en-page.md:9`, RGAA 4.1.2) ; hébergement décidé (ADR-0026) ; chaque ligne dit l'état présent et ce qui reste manquant, le prévu marqué [PROPOSITION] [DÉCISION — décision du porteur du projet, 2026-12-05, Q-3].

## 4. Index des décisions et réservation d'ADR-0043 (AUD-DOC-45, AUD-DOC-51)

- [ ] 4.1 Appliquer design.md D2 à `/docs/architecture/arc42/09-decisions.md:9-57` : en-tête « Date du statut » ; chaque ligne reprend la date de l'en-tête `- **Date** :` de son ADR (écarts relevés : 0001, 0003, 0008, 0010, 0011, 0013 à 0016, 0020 à 0022, 0034, 0035, 0038, 0040, 0041, 0044 à 0046 à vérifier) ; la ligne d'ADR-0025 porte 2026-11-18, après la correction de son en-tête (tâche 4.3) [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1] — couvre AUD-DOC-45 (RD-2) — vérification : script ponctuel qui compare chaque ligne à l'en-tête de son fichier, résultat vide, consigné sous « Preuves » ; `node scripts/inventaires-docs.mjs` sans erreur
- [ ] 4.2 Ajouter la phrase de réservation d'ADR-0043 (design.md D3) après la liste des ADR de `/docs/architecture/adr/README.md` et après le tableau d'arc42 §9.1, sans entrée de liste ni ligne de tableau — couvre AUD-DOC-51 (RD-3) — vérification : `node scripts/inventaires-docs.mjs` sans erreur ; `git grep -n "ADR-0043" -- docs ':!docs/audit'` rend exactement les deux phrases

- [ ] 4.3 Corriger l'en-tête de `/docs/architecture/adr/0025-produit-ouvert-projet-personnel.md:11` : `- **Date** : 2026-11-18`, date de l'acceptation groupée d'ADR-0023 à ADR-0033 (arc42 §9.4, `09-decisions.md:89`) [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1] ; la décision et le statut ne changent pas — couvre AUD-DOC-45 (`09-decisions.md:89`, RD-2) — vérification : `git diff docs/architecture/adr/0025-produit-ouvert-projet-personnel.md` limité à la ligne de date ; `node scripts/inventaires-docs.mjs` sans erreur ; la comparaison scriptée de 4.1 rend 2026-11-18 pour ADR-0025 des deux côtés

## 5. ADR acceptés : notes de suivi et application (AUD-DOC-45)

- [ ] 5.1 Ajouter les notes datées (design.md D1) aux ADR suivants, décisions inchangées — couvre AUD-DOC-45 — vérification : `git diff` de chaque ADR limité à des ajouts de puces « Note du … » ; `node scripts/inventaires-docs.mjs` et `node scripts/verifier-docs.mjs` sans erreur :
  - `0021-double-licence.md:89` et `:91` : un contrôle automatisé des licences existe (profil Maven `licences`, `argos-server/pom.xml:421-456` ; job CI `integration-continue.yml:268-285` ; `Dockerfile:21`, `:31`, `:41`) ;
  - `0022-client-desktop-electron.md:79` : jetons en mémoire seule, sans `safeStorage` (aucune occurrence dans `argos-desktop/src`), précision consignée par ADR-0033 (`0033-session-oidc-ihm-memoire-bouclage.md:82`) ; `:85` et `:96` : aucun canal Teams n'existe (`09-decisions.md:74`) ;
  - `0024-profils-de-veille-extensibles.md:73` : profils proposés par une équipe non implémentés (`/docs/specifications/profils-veille.md:207-208`, `:25`) ; `:79` : le profil `artiste` est livré et publié (`application.properties:357`, `catalog/profils/artiste.json`) ; `:110` : fichiers source `argos-server/src/main/java/io/argos/catalog/profil/`, `catalog/profils/*.json`, capacité livrée (`profils-veille.md:11`) ;
  - `0025-produit-ouvert-projet-personnel.md:58` : la revue a eu lieu — ADR-0027 complète ADR-0008, ADR-0026 remplace la cible VM d'ADR-0017 (`09-decisions.md:27`, `:37`) ;
  - `0026-hebergement-synology.md:56` : fournisseur d'identité choisi, Keycloak (ADR-0027, Accepté) ; `:57` : sauvegarde décidée et mise en œuvre, archives chiffrées, restauration testée (`scripts/sauvegarder-base.sh`, `07-vue-deploiement.md:71`, `:115`, `09-decisions.md:73`) ;
  - `0028-collecteur-veille-web-integre.md:78` (audit : :76) : la passerelle est livrée et reçoit le contenu collecté comme donnée non fiable (ADR-0029 ; `signal/web/ResumesIaActualites.java:33-35`) ; la collecte n'appelle toujours aucune IA ;
  - `0029-passerelle-ia-ollama-local.md:63` : plafond par défaut 2560 Mio (`compose.yaml:291`), pas 3 Gio ;
  - `0031-planification-quarkus-scheduler.md:95` : synchronisation des sources planifiée toutes les heures et import quotidien des inventaires (`SynchronisationPlanifiee.java:72`, `ImportPlanifie.java:70`, `application.properties:79`, `:126`) ; `:77` : règle appliquée à `CollecteWeb` et `Enricher` par les tâches 5.3 et 5.4 [DÉCISION — décision du porteur du projet, 2026-12-05, Q-4] ; la note cite les méthodes déléguées et, s'il demeure, l'usage de l'horloge pour la fin d'un passage de collecte (design.md D6) ;
  - `0032-migrations-flyway.md:72` et `:86` : chaîne jusqu'à V34 (inventaire tenu en arc42 §8.7) ; `:64` : V18 ajoute des colonnes `char(64)` (`V18__automatisation_collecte_et_abonnements.sql:9-10`), écart postérieur à la règle ; `:88` : restauration testée (arc42 §7.6, « Preuves », `07-vue-deploiement.md:115`), renvoi corrigé de §7.7 vers §7.6 ;
  - `0034-integration-continue-github-actions-renovate.md:87` : E2E et accessibilité exécutées dans le workflow (`integration-continue.yml:169-216`) ; la campagne de performance reste hors workflow ; `:68` : Renovate est borné à `<3.41.0` pour Quarkus (tâche 5.2) [DÉCISION — décision du porteur du projet, 2026-12-05, Q-2] ;
  - `0040-pagination-des-listes-de-l-api.md:80` et `:64` : la recherche (`page`, `taille`) et les listes bornées par `limite` (`:74` ; `AlertesResource.java:51`, `VeilleWebResource.java:167`, `reglementaire/ReglementaireResource.java:227`) font exception à la méthode de validation.

- [ ] 5.2 Restreindre la règle Quarkus de `renovate.json` (`:55-58`) à `"allowedVersions": "<3.41.0"` et réécrire sa description (correctifs de la 3.40 LTS seulement, ADR-0034), design.md D5 [DÉCISION — décision du porteur du projet, 2026-12-05, Q-2] — couvre AUD-DOC-45 (`adr/0034:68`, nuance « mineures 3.41 et suivantes ») — vérification : `npx --yes --package renovate -- renovate-config-validator renovate.json` sans erreur ; `git diff renovate.json` limité à la règle Quarkus ; la PR Renovate `renovate/quarkus.platform.version` ouverte est relue contre la règle
- [ ] 5.3 Refondre `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java` selon ADR-0031 (`:77`), design.md D6, à comportement constant (skill `refactorer`) : `planifier()` lit l'instant et le passe à une méthode de collecte qui le reçoit (lectures d'horloge actuelles `:128`, `:132`) [DÉCISION — décision du porteur du projet, 2026-12-05, Q-4] — couvre AUD-DOC-45 (`adr/0031:77`, RD-4) — vérification : `signal/web/CollecteWebTest` inchangé et vert ; un test appelle la méthode déléguée avec un instant fixé et vérifie la sélection des sources échues ; `mvn -B -f argos-server/pom.xml clean verify` vert ; `git grep -n "horloge.instant" argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java` ne rend que la méthode planifiée (et la fin de passage si D6 la garde, justifiée dans la note d'ADR-0031)
- [ ] 5.4 Refondre `argos-server/src/main/java/io/argos/vulnintel/Enricher.java` de même (lectures d'horloge `:92`, observateur de `SignalChanged`, et `:155`, `retryMissing`) : l'instant est lu au point d'entrée et passé à une méthode qui le reçoit [DÉCISION — décision du porteur du projet, 2026-12-05, Q-4] — couvre AUD-DOC-45 (`adr/0031:77`, RD-4) — vérification : `vulnintel/EnricherTest`, `vulnintel/RattrapageEnrichissementTest` et `chain/EnrichissementCleNvdTest` inchangés et verts ; un test appelle chaque méthode déléguée avec un instant fixé ; `mvn -B -f argos-server/pom.xml clean verify` vert ; complexité et duplication du code touché sans hausse (`node .claude/scripts/verifier-changements.mjs`)

## 6. Vérifications d'intégration

- [ ] 6.1 Valider le changement et la documentation — vérification : `openspec validate corriger-documentation-architecture-adr --strict` réussit ; `node scripts/verifier-docs.mjs --rendu` (ou validation Mermaid des blocs modifiés sans `mmdc`), `node scripts/inventaires-docs.mjs`, `node --test scripts/*.test.mjs` sans erreur ; `git grep -n -i "webhook" docs/architecture` ne rend que des mentions d'absence

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-46 (§6) | aucune (`skip_specs`) | D4, RD-1 ; diagrammes de §6.1, §6.1.1, §6.2, §6.8, §6.9 | 1.1 à 1.5 | relecture ; validation Mermaid ; `verifier-docs` | non réalisée |
| AUD-DOC-46 (§5, §7, §12, README) | aucune | RD-1 ; vue de niveau 1, D-05.2 | 2.1 à 2.4 | relecture ; validation Mermaid | non réalisée |
| AUD-DOC-46 (§8, qualité, risques) | aucune | D4 ; D-18 | 3.1, 3.2 | relecture ; `inventaires-docs` | non réalisée |
| AUD-DOC-45 (colonne Date) | aucune | D2, RD-2 | 4.1 | comparaison scriptée aux en-têtes | non réalisée |
| AUD-DOC-51 | aucune | D3, RD-3 | 4.2 | `inventaires-docs` ; `git grep ADR-0043` | non réalisée |
| AUD-DOC-45 (notes d'ADR) | aucune | D1 | 5.1 | relecture ; `git diff` limité à des ajouts | non réalisée |
| AUD-DOC-45 (date d'ADR-0025) | aucune | D2 | 4.1, 4.3 | `git diff` de l'en-tête ; comparaison scriptée de 4.1 | non réalisée |
| AUD-DOC-45 (ADR-0034, Renovate) | aucune | D5 | 5.2 | `renovate-config-validator` | non réalisée |
| AUD-DOC-45 (ADR-0031) | aucune | D6, RD-4 | 5.3, 5.4 | `signal/web/CollecteWebTest`, `vulnintel/EnricherTest`, `vulnintel/RattrapageEnrichissementTest`, `chain/EnrichissementCleNvdTest` ; tests des méthodes déléguées | à écrire |

## Preuves

À consigner à l'application (tâche 4.1 : comparaison des dates ; tâche 6.1 : contrôles).

## Workflow follow-up

- À la fusion ou à l'abandon de la branche `claude/inscription-premiere-connexion`, retirer la phrase de réservation d'ADR-0043 (indexer l'ADR, ou dire le numéro abandonné).
- Mettre à jour le statut des constats dans le prochain état d'audit.
- Archiver uniquement sur demande explicite (`openspec archive corriger-documentation-architecture-adr`).
