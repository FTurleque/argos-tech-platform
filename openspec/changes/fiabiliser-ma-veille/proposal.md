# Proposition : fiabiliser « Ma veille » (fiches au-delà de 200, coût des textes longs, nombre de lectures)

## Why — Pourquoi

« Ma veille » tient sa promesse pour les avis de sécurité mais pas pour les fiches réglementaires : leur lecture s'arrête à 200 fiches avant le calcul du total, si bien qu'un utilisateur qui en a davantage ne voit pas les suivantes et lit un total faux ; le calendrier des entrées en vigueur a le même plafond [EXISTANT — `/docs/audit/2026-12-05/README.md`, AUD-PER-37]. Depuis l'ajout des faits de la source, chaque consultation réanalyse jusqu'à 20 000 caractères de Markdown par avis de la page, sans mesure du p95 après ce changement [EXISTANT — AUD-PER-43]. Enfin, le nombre de requêtes de la composition n'est gardé par aucun test : une lecture par élément réintroduite passerait la CI [EXISTANT — AUD-TST-39]. PRF-10 exige un total exact et chaque élément atteignable [PROPOSITION — `/openspec/specs/profils-veille/spec.md`, PRF-10].

## What Changes — Changements

- Les fiches réglementaires validées de « Ma veille » sont lues par la base jusqu'à la fin de la page demandée et comptées par la base, comme les avis impactants : `total` exact et chaque fiche atteignable au-delà de 200 (PRF-10 modifiée, scénario S5) [PROPOSITION — action d'AUD-PER-37].
- `GET /api/v1/reglementaire/calendrier` est paginé au format commun (`page`, `size`, `{items, page, size, total}`) avec un total exact, sans troncature à 200 (REG-11) [EXIGENCE — ADR-0040 (Accepté) ; action d'AUD-PER-37]. **BREAKING** (contrat REST) : la réponse passe d'un tableau à une page ; rupture acceptée, IHM et client desktop mis à jour ensemble [DÉCISION — décision du porteur du projet, 2026-12-05, Q-3] ; aucun écran de l'IHM ni du client desktop n'appelle cette route (proposal, « Écarts constatés ») ; aucun client externe ne l'appelle : la rupture est signalée dans la note de version, sans plan de migration [DÉCISION — décision du porteur du projet, 2026-12-05].
- L'extrait des faits de la source d'un avis est calculé une fois, à l'enregistrement de l'avis, et stocké (migration V37), quelle que soit la mesure ; « Ma veille » n'en coupe que le début à la lecture [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1 et Q-2]. Une campagne « pages profondes » est rejouée avec des avis longs (PRF-07 modifiée, scénario S4) [PROPOSITION — action d'AUD-PER-43].
- Une page de « Ma veille » est composée en un nombre de requêtes qui ne dépend pas du nombre d'avis ni de fiches de la page, gardé par un test (PRF-17) [PROPOSITION — action d'AUD-TST-39].

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — les comportements complètent des capacités existantes.

### Modified Capabilities — Capacités modifiées

- `profils-veille` : PRF-07 modifiée (scénario S4 : avis longs) ; PRF-10 modifiée (fiches réglementaires comptées et atteignables, scénario S5) ; ajout de PRF-17 (composition en un nombre fixe de lectures).
- `veille-reglementaire` : ajout de REG-11 (calendrier paginé, total exact).

## Périmètre

### Inclus

- Lecture et décompte en base des fiches validées des espaces de l'appelant pour « Ma veille » ; test au-delà de 200 fiches.
- Pagination de `/api/v1/reglementaire/calendrier`, contrat OpenAPI et client typé de l'IHM régénérés ; test au-delà de 200 fiches.
- Campagne pages profondes avec avis longs, résultat versionné dans `e2e/resultats/performance/` ; réduction conditionnelle du coût de l'extrait.
- Cas « Ma veille » de `chain/RequetesConstantesTest` (1 puis N avis et fiches).
- Fiches `profils-veille`, `veille-reglementaire`, `performance-api-mcp` ; diagramme DF-PRF-3.

### Exclu

- Actualités, thèmes, ordre par priorité et résumé en français : changement actif `enrichir-ma-veille` (PRF-11 à PRF-14). Ce changement n'en modifie aucune exigence.
- Outil MCP `get_regulatory_changes` : sa limite (100 au plus) reste sous le plafond de lecture ; sa mention IA relève du changement `mentionner-ia-dans-mcp`.
- Pagination des autres listes réglementaires (`/api/v1/reglementaire/fiches`) : non relevée par l'audit.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur au profil `expert-metier` | Voit toutes ses fiches validées et un total exact | [PROPOSITION — PRF-10] |
| Client de l'API réglementaire | Lit le calendrier par pages | [EXIGENCE — ADR-0040] |
| Exploitant de la plateforme | Lit le rapport de la campagne pages profondes | [PROPOSITION — PERF-02] |
| Porteur du projet | A tranché Q-1 (seuil : 500 ms), Q-2 (extrait stocké à l'enregistrement) et Q-3 (calendrier paginé accepté) le 2026-12-05 | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Fiches de « Ma veille » lues par `fiches(...)`, 200 au plus par espace puis 200 au total, avant le total | [EXISTANT] | `argos-server/src/main/java/io/argos/api/veille/CompositionVeille.java:250-268` ; `argos-server/src/main/java/io/argos/regintel/FichesEnBase.java:46`, `:106-128` |
| Total : décompte en base des seuls avis impactants, fiches comptées dans la liste lue | [EXISTANT] | `CompositionVeille.java:115-130` |
| Calendrier borné à 200, réponse en tableau | [EXISTANT] | `FichesEnBase.java:87-90`, `:157` ; `argos-server/src/main/java/io/argos/api/reglementaire/ReglementaireResource.java:327-342` |
| Aucun appel du calendrier réglementaire dans l'IHM ni le client desktop | [EXISTANT] | recherche de `reglementaire/calendrier` dans `argos-ui/src` (seul `api/openapi.json`) et `argos-desktop/src` (aucune occurrence) |
| Préfixe analysé de 20 000 caractères, analyseur CommonMark avec positions de source, à chaque avis de la page | [EXISTANT] | `argos-server/src/main/java/io/argos/api/veille/ExtraitSource.java:12`, `:26` ; `TexteSansBalisage.java:39` ; `CompositionVeille.java:235` ; `commun/Pagination.java:20` (200 par page) ; `application.properties:412` (extrait de 400) |
| Dernière mesure des pages profondes antérieure aux faits de la source (révision 0928340) | [EXISTANT] | `e2e/resultats/performance/pages-profondes-2026-12-01.json` |
| Composition par lectures groupées, aucun test du nombre de requêtes | [EXISTANT] | `CompositionVeille.java:200-211` ; `argos-server/src/test/java/io/argos/chain/RequetesConstantesTest.java` (corrélation, alertes, radar seulement) |
| Total exact et chaque élément atteignable | [PROPOSITION] | PRF-10 ; absence de profondeur maximale : décision du porteur, 2026-11-29, Q-3 |
| p95 de « Ma veille » inférieur à 500 ms | [PROPOSITION] | PRF-07 ; PERF-01 |
| Listes de l'API paginées au format commun | [EXIGENCE] | ADR-0040 (Accepté) ; PERF-03 |
| Extrait calculé et stocké à l'enregistrement de l'avis, quelle que soit la mesure | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-1) ; critère de sortie du sprint 2 de l'audit du 2026-12-05 (« l'extrait des faits de la source est calculé une fois, à la collecte ou en cache ») |
| Extrait stocké par une migration (V37, réservée au sprint 2), préfixe analysé réduit écarté | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-2) |
| Calendrier paginé (BREAKING) accepté ; IHM et desktop mis à jour ensemble | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-3) |
| Aucun client externe du calendrier : rupture signalée sans plan de migration | [DÉCISION] | décision du porteur du projet, 2026-12-05 |
| Ce changement livré avant `enrichir-ma-veille` | [DÉCISION] | décision du porteur du projet, 2026-12-05 |

## Écarts constatés

- PRF-10 ne parle que des avis (« omettre un avis au-delà d'un nombre fixe d'impacts lus ») ; la fiche `profils-veille` (ligne de PRF-10) dit le total exact sans réserve pour les fiches. Le code tronque les fiches à 200 : PRF-10 est précisée par ce changement.
- AUD-PER-37 cite « SignauxAbonnements / lecture « Ma veille » à 01fea6d » ; à HEAD 8ec6271, le plafond restant est `FichesEnBase.LIMITE_MAX` (`:46`, `:115`, `:122`) ; les avis impactants sont déjà comptés en base.
- Preuves d'AUD-TST-39 décalées d'une ligne (`CompositionVeille.java:200-211`, audit : 199-211) ; celles d'AUD-PER-43 tiennent (`ExtraitSource.java:12` et `:26`, `TexteSansBalisage.java:39`, `CompositionVeille.java:235`).
- `/reglementaire/calendrier` rend un tableau, contre ADR-0040 (Accepté) ; il n'est pas cité parmi les exemptions de l'ADR.

## Impact

- **Composants** (noms de arc42 §5) : API & Security (composition de la veille, route du calendrier) ; reg-intel (lecture paginée et décompte des fiches validées) ; signal (texte réduit de l'extrait calculé à l'enregistrement, reprise des signaux existants) ; argos-ui (client typé régénéré).
- **Contrats d'interface** : `GET /api/v1/me/veille` inchangé (total corrigé) ; `GET /api/v1/reglementaire/calendrier` paginé (**BREAKING**) ; OpenAPI régénéré.
- **Données et persistance** : aucune migration pour les fiches et le calendrier ; migration V37 (numéro réservé au sprint 2) : colonne `signal.summary_reduit`, texte réduit dont l'extrait est coupé, et index partiel des signaux à reprendre (Q-1, Q-2 tranchées).
- **Sécurité, confidentialité, droits** : lectures sous la RLS et le contrôle d'appartenance existants ; aucun droit nouveau.
- **Exploitation et observabilité** : nouveau rapport de campagne versionné ; tâche planifiée `signal-reprise-textes` (arc42 §8.5).
- **Documentation durable à mettre à jour** : `/docs/specifications/profils-veille.md` (PRF-07, PRF-10, PRF-17, DF-PRF-3) ; `/docs/specifications/veille-reglementaire.md` (REG-11) ; `/docs/specifications/performance-api-mcp.md` (campagne) ; `/docs/specifications/README.md` (PRF-17, REG-11) ; arc42 §5.3.1, §8 (faits de « Ma veille », tâches planifiées, inventaire des migrations) et modèle physique D-13 (V37).
- **ADR** : ADR-0040 (Accepté) appliqué au calendrier ; aucun nouvel ADR.

## Dépendance avec `enrichir-ma-veille`

Les deux changements modifient `CompositionVeille` et la mesure de PRF-07 (tâche 3.4 d'`enrichir-ma-veille`) ; aucun identifiant ne se recoupe (PRF-11 à PRF-14 là-bas, PRF-17 ici ; PRF-07 et PRF-10 n'y sont pas modifiées). Ordre : ce changement est livré avant `enrichir-ma-veille` [DÉCISION — décision du porteur du projet, 2026-12-05] ; la tranche « actualités dans la veille » d'`enrichir-ma-veille` (tâche 2.1, PRF-12) étend alors le décompte en base aux actualités, et sa mesure 3.4 part de la campagne de la tâche 3.1 ci-dessous.

## Conception requise

Complète — performance mesurée avec une décision conditionnelle, contrat REST modifié, composition d'une page réécrite pour les fiches.

## Questions ouvertes

Aucune : Q-1 à Q-3 sont tranchées par le porteur du projet le 2026-12-05 ; sa décision du même jour sur Q-1 remplace le déclenchement par la mesure.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Quel écart de p95 de `GET /api/v1/me/veille` avec avis longs, par rapport à la mesure du 2026-12-01 (p95 164 ms page 0, 155 ms page 19), déclenche la réduction du coût de l'extrait ? Au-delà de la cible de 500 ms de PRF-07, l'action est requise ; en deçà, aucune valeur n'est fixée par les sources | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md, D3] : l'extrait est calculé et stocké à l'enregistrement de l'avis quelle que soit la mesure, le critère de sortie du sprint l'exigeant (« l'extrait des faits de la source est calculé une fois, à la collecte ou en cache ») ; la campagne de la tâche 3.1 mesure le résultat (tâche 3.2) | porteur du projet |
| Q-2 | Si la réduction est requise : extrait calculé à l'enregistrement de la version d'avis (migration), ou préfixe analysé réduit à un multiple de l'extrait — et lequel (aucune valeur dans les sources) ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md, D3] : extrait calculé et stocké à l'enregistrement de l'avis, par la migration V37 (numéro réservé au sprint 2) ; préfixe réduit écarté | porteur du projet |
| Q-3 | Le passage du calendrier à une page (**BREAKING**) est-il accepté, ou faut-il garder un tableau accompagné d'un indicateur de troncature ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md, D2] : la réponse paginée (**BREAKING**) est acceptée ; IHM et client desktop sont mis à jour ensemble (tâches 4.2, 4.4) | porteur du projet |
