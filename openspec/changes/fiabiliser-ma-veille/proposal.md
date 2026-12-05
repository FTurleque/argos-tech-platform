# Proposition : fiabiliser « Ma veille » (fiches au-delà de 200, coût des textes longs, nombre de lectures)

## Why — Pourquoi

« Ma veille » tient sa promesse pour les avis de sécurité mais pas pour les fiches réglementaires : leur lecture s'arrête à 200 fiches avant le calcul du total, si bien qu'un utilisateur qui en a davantage ne voit pas les suivantes et lit un total faux ; le calendrier des entrées en vigueur a le même plafond [EXISTANT — `/docs/audit/2026-12-05/README.md`, AUD-PER-37]. Depuis l'ajout des faits de la source, chaque consultation réanalyse jusqu'à 20 000 caractères de Markdown par avis de la page, sans mesure du p95 après ce changement [EXISTANT — AUD-PER-43]. Enfin, le nombre de requêtes de la composition n'est gardé par aucun test : une lecture par élément réintroduite passerait la CI [EXISTANT — AUD-TST-39]. PRF-10 exige un total exact et chaque élément atteignable [PROPOSITION — `/openspec/specs/profils-veille/spec.md`, PRF-10].

## What Changes — Changements

- Les fiches réglementaires validées de « Ma veille » sont lues par la base jusqu'à la fin de la page demandée et comptées par la base, comme les avis impactants : `total` exact et chaque fiche atteignable au-delà de 200 (PRF-10 modifiée, scénario S5) [PROPOSITION — action d'AUD-PER-37].
- `GET /api/v1/reglementaire/calendrier` est paginé au format commun (`page`, `size`, `{items, page, size, total}`) avec un total exact, sans troncature à 200 (REG-11) [EXIGENCE — ADR-0040 (Accepté) ; action d'AUD-PER-37]. **BREAKING** (contrat REST) : la réponse passe d'un tableau à une page ; rupture acceptée, IHM et client desktop mis à jour ensemble [DÉCISION — décision du porteur du projet, 2026-12-05, Q-3] ; aucun écran de l'IHM ni du client desktop n'appelle cette route (proposal, « Écarts constatés »).
- Une campagne « pages profondes » est rejouée avec des avis longs (PRF-07 modifiée, scénario S4) [PROPOSITION — action d'AUD-PER-43]. La réduction du coût de l'extrait n'est déclenchée qu'au-delà de 500 ms de p95 (cible de PRF-07), sans seuil intermédiaire ; elle consiste alors à calculer et stocker l'extrait à l'enregistrement de la version d'avis, par une migration [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1, Q-2].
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
| Réduction de l'extrait déclenchée seulement au-delà de 500 ms de p95, sans seuil intermédiaire | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-1) |
| Réduction par extrait calculé et stocké à l'enregistrement de la version d'avis (migration, numéro non réservé) | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-2) |
| Calendrier paginé (BREAKING) accepté ; IHM et desktop mis à jour ensemble | [DÉCISION] | décision du porteur du projet, 2026-12-05 (Q-3) |

## Écarts constatés

- PRF-10 ne parle que des avis (« omettre un avis au-delà d'un nombre fixe d'impacts lus ») ; la fiche `profils-veille` (ligne de PRF-10) dit le total exact sans réserve pour les fiches. Le code tronque les fiches à 200 : PRF-10 est précisée par ce changement.
- AUD-PER-37 cite « SignauxAbonnements / lecture « Ma veille » à 01fea6d » ; à HEAD 8ec6271, le plafond restant est `FichesEnBase.LIMITE_MAX` (`:46`, `:115`, `:122`) ; les avis impactants sont déjà comptés en base.
- Preuves d'AUD-TST-39 décalées d'une ligne (`CompositionVeille.java:200-211`, audit : 199-211) ; celles d'AUD-PER-43 tiennent (`ExtraitSource.java:12` et `:26`, `TexteSansBalisage.java:39`, `CompositionVeille.java:235`).
- `/reglementaire/calendrier` rend un tableau, contre ADR-0040 (Accepté) ; il n'est pas cité parmi les exemptions de l'ADR.

## Impact

- **Composants** (noms de arc42 §5) : API & Security (composition de la veille, route du calendrier) ; reg-intel (lecture paginée et décompte des fiches validées) ; signal (extrait à l'enregistrement, seulement si la mesure le demande) ; argos-ui (client typé régénéré).
- **Contrats d'interface** : `GET /api/v1/me/veille` inchangé (total corrigé) ; `GET /api/v1/reglementaire/calendrier` paginé (**BREAKING**) ; OpenAPI régénéré.
- **Données et persistance** : aucune migration pour les fiches et le calendrier ; une colonne d'extrait précalculé sur `signal_version` seulement si la mesure dépasse 500 ms de p95 (Q-1, Q-2 tranchées) ; aucun numéro de migration n'est réservé : la tâche 3.2 prend le prochain numéro libre vérifié sur toutes les branches.
- **Sécurité, confidentialité, droits** : lectures sous la RLS et le contrôle d'appartenance existants ; aucun droit nouveau.
- **Exploitation et observabilité** : nouveau rapport de campagne versionné.
- **Documentation durable à mettre à jour** : `/docs/specifications/profils-veille.md` (PRF-07, PRF-10, PRF-17, DF-PRF-3) ; `/docs/specifications/veille-reglementaire.md` (REG-11) ; `/docs/specifications/performance-api-mcp.md` (campagne) ; `/docs/specifications/README.md` (PRF-17, REG-11).
- **ADR** : ADR-0040 (Accepté) appliqué au calendrier ; aucun nouvel ADR.

## Dépendance avec `enrichir-ma-veille`

Les deux changements modifient `CompositionVeille` et la mesure de PRF-07 (tâche 3.4 d'`enrichir-ma-veille`) ; aucun identifiant ne se recoupe (PRF-11 à PRF-14 là-bas, PRF-17 ici ; PRF-07 et PRF-10 n'y sont pas modifiées). Ordre proposé : ce changement d'abord ; la tranche « actualités dans la veille » d'`enrichir-ma-veille` (tâche 2.1, PRF-12) étend alors le décompte en base aux actualités, et sa mesure 3.4 part de la campagne de la tâche 3.1 ci-dessous. Si `enrichir-ma-veille` passe d'abord, ce changement étend PRF-17 et le décompte aux actualités.

## Conception requise

Complète — performance mesurée avec une décision conditionnelle, contrat REST modifié, composition d'une page réécrite pour les fiches.

## Questions ouvertes

Aucune : Q-1 à Q-3 sont tranchées par le porteur du projet le 2026-12-05.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Quel écart de p95 de `GET /api/v1/me/veille` avec avis longs, par rapport à la mesure du 2026-12-01 (p95 164 ms page 0, 155 ms page 19), déclenche la réduction du coût de l'extrait ? Au-delà de la cible de 500 ms de PRF-07, l'action est requise ; en deçà, aucune valeur n'est fixée par les sources | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md, D3] : la réduction n'est déclenchée qu'au-delà de 500 ms de p95 (cible de PRF-07) ; aucun seuil intermédiaire (tâche 3.2) | porteur du projet |
| Q-2 | Si la réduction est requise : extrait calculé à l'enregistrement de la version d'avis (migration), ou préfixe analysé réduit à un multiple de l'extrait — et lequel (aucune valeur dans les sources) ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md, D3] : extrait calculé et stocké à l'enregistrement de la version d'avis, par une migration ; préfixe réduit écarté ; aucun numéro réservé, la tâche 3.2 prend le prochain numéro libre vérifié sur toutes les branches | porteur du projet |
| Q-3 | Le passage du calendrier à une page (**BREAKING**) est-il accepté, ou faut-il garder un tableau accompagné d'un indicateur de troncature ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05 ; design.md, D2] : la réponse paginée (**BREAKING**) est acceptée ; IHM et client desktop sont mis à jour ensemble (tâches 4.2, 4.4) | porteur du projet |
