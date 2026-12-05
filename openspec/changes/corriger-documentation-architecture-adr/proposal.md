# Proposition : corriger arc42, ses diagrammes et les notes des ADR

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

L'audit du 2026-12-05 relève qu'arc42, ses diagrammes et le dossier qualité décrivent des comportements, des éléments ou un état de livraison que le code dément (AUD-DOC-46, 24 passages : ce qui est synchrone, calculé par l'IA, livré ou hébergé), que des ADR acceptés gardent des notes de conséquences, de validation ou de traçabilité dépassées et que la colonne Date d'arc42 §9 mêle dates de proposition et d'acceptation (AUD-DOC-45, 21 passages), et que le numéro ADR-0043 manque aux index sans explication (AUD-DOC-51) [EXISTANT — `/docs/audit/2026-12-05/README.md`, constats cités ; vérification du 05/12 dans `/docs/audit/2026-12-05/findings.md` : aucun passage corrigé].

Un lecteur prend un état de départ pour l'état présent : la vue d'exécution présente une IA qui remplace la corrélation, une évaluation des alertes synchrone, des webhooks qui n'existent pas ; un futur ADR-0043 serait daté après 0044 à 0048 sans que l'index le dise [EXISTANT — impact des constats].

Ce changement est la moitié « architecture et ADR » du lot demandé sous le nom `corriger-documentation-architecture-exploitation` ; la moitié « sécurité et exploitation » (AUD-DOC-41, AUD-DOC-42, AUD-DOC-43, AUD-DOC-53, AUD-QUA-40) est portée par `corriger-documentation-securite-exploitation` [DÉCISION — consigne de découpage du lot, 2026-12-05].

## What Changes — Changements

- Corriger, d'après le code, les passages et diagrammes d'arc42 §5, §6, §7, §8, §12, de `docs/architecture/README.md`, de `docs/architecture/quality/scenarios.md` et de `docs/architecture/risks/register.md` cités par AUD-DOC-46 [PROPOSITION — action d'AUD-DOC-46].
- Ajouter aux ADR acceptés cités par AUD-DOC-45 des notes de suivi datées, sans changer leurs décisions, et définir puis appliquer la colonne Date d'arc42 §9.1 : date du statut courant, celle de l'en-tête de l'ADR [PROPOSITION — action d'AUD-DOC-45].
- Dire dans l'index des ADR et en arc42 §9.1, par une phrase hors des entrées contrôlées, que le numéro ADR-0043 est réservé par la branche non fusionnée `claude/inscription-premiere-connexion` (inscription en libre-service) [PROPOSITION — action d'AUD-DOC-51].
- Aucun comportement du système ne change (**BREAKING** : aucun). Aucune migration Flyway, aucun ADR nouveau, aucune décision d'ADR modifiée.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — documentation d'architecture, sans comportement contractuel (`skip_specs: true` dans `.openspec.yaml`).

## Périmètre

### Inclus

- `/docs/architecture/README.md`, `/docs/architecture/arc42/05-vue-blocs.md`, `06-vue-execution.md`, `07-vue-deploiement.md`, `08-concepts-transverses.md` (passages d'AUD-DOC-46), `09-decisions.md`, `12-glossaire.md`, `/docs/architecture/quality/scenarios.md`, `/docs/architecture/risks/register.md`.
- ADR acceptés 0021, 0022, 0024, 0025, 0026, 0028, 0029, 0031, 0032, 0034, 0040 (notes datées), `/docs/architecture/adr/README.md` (réservation d'ADR-0043).

### Exclu

- Les passages de sécurité et de comptes de base d'arc42 §6 (D-07 `:76`), §8.1, §8.7 et des ADR-0022 (`:111`) et ADR-0032 (`:78`) : changement `corriger-documentation-securite-exploitation`.
- Les inventaires (interfaces sortantes, diagramme de §6.7 sans identifiant, contrôles de la CI en §8.11, preuves de test de §8 `:371`) : changement `corriger-fiches-et-preuves-de-test` (AUD-DOC-48, AUD-DOC-49).
- La création du fichier ADR-0043 : elle appartient à la branche `claude/inscription-premiere-connexion`.
- Tout changement de code ou de configuration (Renovate, `Clock` des tâches) : hors de ce lot documentaire.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Lecteur de l'architecture (mainteneur, agent) | lit une vue d'exécution et des ADR conformes au code | [PROPOSITION] |
| Développeur, agent de codage | corrige les passages, valide les diagrammes | [PROPOSITION] |
| Porteur du projet | tranche Q-1 à Q-4 | [QUESTION] |

## Sources et preuves

Lignes du HEAD 8ec6271 ; aucun fichier cité n'a changé depuis 5be2c83. Le détail passage par passage est dans `tasks.md`.

| Élément | Statut | Source |
|---|---|---|
| Corrélation toujours déterministe ; l'analyse IA est un complément après publication | [EXISTANT] | `argos-server/src/main/java/io/argos/impact/CorrelationEngine.java:158-215` |
| L'enregistrement d'un signal émet `SignalChanged`, qui met en file enrichissement et corrélation | [EXISTANT] | `signal/SignalRecorder.java:60-123` ; `vulnintel/Enricher.java:90` ; `impact/CorrelationEngine.java:93` |
| Évaluation des alertes asynchrone ; envoi par la tâche d'envoi | [EXISTANT] | `alerting/MoteurAlertes.java:142` (`@ObservesAsync`) ; `06-vue-execution.md:43`, `:57` |
| `ResumeIa` implémenté | [EXISTANT] | `alerting/ResumeIaPasserelle.java:31` |
| 403 avec `Retry-After` ou « rate limit » = quota épuisé | [EXISTANT] | `scm/ForgeHttp.java:96-119` |
| Recorrélation sur le fil de l'import (`AFTER_SUCCESS`) | [EXISTANT] | `impact/CorrelationEngine.java:102` |
| Avis différent de 1 non journalisé | [EXISTANT] | `impact/SuggestionsRadar.java:115-117` |
| Aucun webhook | [EXISTANT] | `/docs/architecture/arc42/03-contexte-perimetre.md:47` ; `application.properties:125` |
| Pile E2E : import planifié toutes les 5 s, enrichissement actif | [EXISTANT] | `e2e/support/pile.mjs:21-38` |
| `age` sans contrôle de santé | [EXISTANT] | `compose.yaml:305-311` ; `d-11-deploiement-cible.md:68` |
| Débit de la collecte immédiate d'activité : 6 par minute | [EXISTANT] | `api/ActiviteResource.java:70-82`, `:127` ; `application.properties:328` |
| Garde-fous `AUCUN_AVIS_ELIGIBILITE`, `SOURCES_VERIFIEES` | [EXISTANT] | `catalog/profil/TypeGardeFou.java:11-19` ; `catalog/profils/artiste.json:20-23` |
| `signal` sans rubrique ; rubriques restituées par la veille | [EXISTANT] | `V3__collecte_avis_securite.sql:75-90` ; `api/veille/VeilleProfilsResource.java:43-46`, `:93` |
| Activité conservée en compteurs par jour | [EXISTANT] | `V14__activite_projets.sql:11-19` |
| Aucune dépendance `signal` → `releaseradar` / `regintel` | [EXISTANT] | `ModuleBoundariesTest` (table `ALLOWED`) |
| Plafond mémoire d'Ollama 2560 Mio | [EXISTANT] | `compose.yaml:291` |
| Synchronisation et import planifiés | [EXISTANT] | `signal/SynchronisationPlanifiee.java:72` ; `inventory/ImportPlanifie.java:70` |
| Chaîne de migrations jusqu'à V34 | [EXISTANT] | `argos-server/src/main/resources/db/migration/` |
| E2E et accessibilité dans la CI | [EXISTANT] | `.github/workflows/integration-continue.yml:169-216` |
| Contrôle automatisé des licences | [EXISTANT] | `argos-server/pom.xml:421-456` ; `integration-continue.yml:268-285` ; `Dockerfile:21`, `:31`, `:41` |
| Renovate bloque seulement la majeure 4 de Quarkus | [EXISTANT] | `renovate.json:55-58` |
| Numéro ADR-0043 pris par une branche non fusionnée | [EXISTANT] | `openspec/changes/securiser-publication-desktop/tasks.md:74` ; contexte d'AUD-DOC-51 (branche `claude/inscription-premiere-connexion`) |
| Contrôle des index d'ADR (RI-1) : entrée de liste `- [ADR-NNNN …](…) — statut` ou ligne de tableau `\| ADR-NNNN \|` sans fichier = erreur | [EXISTANT] | `scripts/inventaires-docs.mjs:31`, `:42`, `:79-81` |

## Écarts constatés

- **Lignes de l'audit décalées** (vérification du 05/12) : `arc42/08:146` (ex-141), `:184` (ex-179), `:431` (ex-426, deux passages), `:446` (ex-441) ; `09-decisions.md:89` (ex-86) ; `adr/0028:78` (ex-76).
- **Nuances « à confirmer » de l'audit** : `risks/register.md:20` peut décrire une parade prévue (Q-3) ; `quality/scenarios.md:32-36`, portée attendue de la liste des informations manquantes (Q-3) ; `05-vue-blocs.md:338-341`, point « à valider » auquel V10 répond ; `09-decisions.md:89`, date réelle d'acceptation d'ADR-0025 (Q-1) ; `adr/0034:68`, mineures 3.41 et suivantes (Q-2) ; `adr/0022:79`, écart `safeStorage` consigné dans ADR-0033 mais non signalé par ADR-0022 ; `adr/0024:73`, profils proposés par l'équipe non implémentés, écart consigné dans la fiche seulement.
- **ADR-0031:77** : la lettre (« reçoit l'instant courant ») n'est pas tenue par `CollecteWeb.java:99`, `:109` et `Enricher.java:154`, mais la testabilité visée l'est par l'horloge injectée (arc42/08 §8.5) : note datée, décision inchangée (Q-4).

## Impact

- **Composants** (arc42 §5) : aucun composant modifié ; D-05.2 perd deux relations qui n'existent pas.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : aucune.
- **Exploitation et observabilité** : aucune ; le README d'architecture cesse de présenter le NAS comme hébergement livré.
- **Documentation durable à mettre à jour** : voir « Inclus » ; inventaire des diagrammes inchangé (les diagrammes corrigés gardent leur identifiant).
- **ADR** : notes datées dans onze ADR acceptés ; aucune décision modifiée, aucun nouvel ADR ; ADR-0043 réservé, non créé.
- **Dépendances entre changements** : `corriger-documentation-securite-exploitation` touche aussi ADR-0022, ADR-0032, arc42 §6 et §8, et décrit la même pile E2E (`e2e/support/pile.mjs`) : appliquer sur des branches rebasées, même texte pour la pile E2E.

## Conception requise

allégée — corrections documentaires ; la conception fixe la forme des notes datées, la convention de la colonne Date et la forme de la réservation d'ADR-0043 compatible avec RI-1.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Quelle est la date réelle d'acceptation d'ADR-0025 : celle de son en-tête (2026-11-16) ou celle de la décision D1 consignée en arc42 §9 (`09-decisions.md:89`) ? | non — la ligne garde la date de l'en-tête et signale la question | porteur du projet |
| Q-2 | Comment les mineures Quarkus 3.41 et suivantes sont-elles écartées, alors que `renovate.json:55-58` n'interdit que la 4.x et qu'ADR-0034:68 annonce la ligne 3.40 ? | non — la note décrit la configuration | porteur du projet |
| Q-3 | La colonne « mitigation » du registre des risques et la liste « informations manquantes » de `quality/scenarios.md` décrivent-elles des mesures prévues ou l'état présent ? | non — la tâche écrit l'état présent et marque le prévu comme tel | porteur du projet |
| Q-4 | La règle d'ADR-0031 (« délègue à une méthode qui reçoit l'instant courant ») doit-elle être appliquée à `CollecteWeb` et `Enricher`, ou la note suffit-elle (horloge injectée) ? | non | porteur du projet |
