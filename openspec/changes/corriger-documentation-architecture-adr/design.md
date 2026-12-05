# Conception : corriger arc42, ses diagrammes et les notes des ADR

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — corrections documentaires, une règle Renovate et un refactoring local à comportement constant ; seules les sections utiles sont remplies.

## Contexte technique

- Les passages, leur ligne au HEAD et le texte attendu sont dans `tasks.md` ; les faits sont dans proposal.md, « Sources et preuves » [EXISTANT].
- `scripts/inventaires-docs.mjs` (RI-1) compare le statut de chaque ADR entre son fichier, l'index `adr/README.md` (entrées `- [ADR-NNNN …](…) — statut`) et arc42 §9.1 (lignes `| ADR-NNNN |`) ; une entrée sans fichier est une erreur [EXISTANT — `scripts/inventaires-docs.mjs:31`, `:42`, `:79-81`].
- `scripts/verifier-docs.mjs` refuse un « ; » dans un message ou une note de `sequenceDiagram` et, avec `--rendu`, rend les blocs Mermaid par `mmdc` [EXISTANT].
- Les ADR acceptés reçoivent des notes de suivi datées, sans changement de décision (`/docs/architecture/adr/README.md`, règles 1 et 2 ; exemple : notes du 2026-12-03 d'ADR-0028) [EXISTANT].

Motivation : proposal.md.

## Exigences couvertes

Non applicable — `skip_specs: true` ; le changement traite AUD-DOC-45, AUD-DOC-46 et AUD-DOC-51.

## Objectifs et non-objectifs

**Objectifs :**
- arc42 et ses diagrammes décrivent ce que le code fait au HEAD, et marquent le prévu comme prévu.
- Chaque ADR accepté cité dit, par une note datée, ce qui a changé depuis sa date, sans réécrire sa décision.
- Les index d'ADR expliquent le numéro manquant.
- `renovate.json` et les tâches planifiées `CollecteWeb` et `Enricher` suivent ADR-0034 et ADR-0031 [DÉCISION — décision du porteur du projet, 2026-12-05, Q-2, Q-4].

**Non-objectifs :**
- Réécrire une décision d'ADR, créer ou remplacer un ADR.
- Changer un comportement observable de `CollecteWeb` ou `Enricher` (le refactoring garde leurs tests verts sans les modifier).

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `signal` (`signal.web.CollecteWeb`) | déléguer la collecte planifiée à une méthode qui reçoit l'instant courant (D6) | changer la sélection des sources, les bornes d'un passage ou la frontière d'erreur | modifié (refactoring) |
| `vuln-intel` (`vulnintel.Enricher`) | idem pour la mise en file et le rattrapage (D6) | changer la file, les sources interrogées ou le rattrapage | modifié (refactoring) |
| Outillage Renovate (`renovate.json`, hors arc42 §5) | borner Quarkus à `<3.41.0` (D5) | toucher les autres règles | modifié |

## Modèle de domaine et invariants

Non applicable. Invariants vérifiables :
- RD-1 : aucune phrase d'arc42 corrigée ne présente comme livré ce qui ne l'est pas (hébergement sur le NAS, webhooks) ni comme « à valider » ce que le code a tranché.
- RD-2 : chaque date de la colonne Date d'arc42 §9.1 est la date de l'en-tête de l'ADR (`- **Date** :`), date du statut courant.
- RD-3 : `node scripts/inventaires-docs.mjs` reste sans erreur après la réservation d'ADR-0043.
- RD-4 : aucune méthode de `CollecteWeb` ni d'`Enricher` appelée par une tâche planifiée ne lit l'horloge en dehors de la méthode `@Scheduled` ou de l'observateur qui la délègue (D6).

## Traitements et interactions

Non applicable — aucun traitement nouveau. Diagrammes existants corrigés (identifiant inchangé) : §5 vue de niveau 1 (`:27`) et D-05.2 (`:93`), §5.4 modèle (`:328`), diagrammes de §6.1 (`:24`, `:34`), §6.1.1 (`:78`), §6.2 (`:142`), §6.8 (`:388`), §6.9 (`:418`), D-18 de §8 (`:446`).

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Non applicable.

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Aucune rupture. Retour arrière : `git revert`.

## Décisions, alternatives et compromis

### D1 — Forme des notes de suivi dans les ADR acceptés

- **Statut** : [DÉCISION] — convention du dépôt (règles 1 et 2 de `/docs/architecture/adr/README.md`).
- **Choix** : à la fin de la section concernée (Conséquences, Validation, Traçabilité), une puce « Note du AAAA-MM-JJ : … » qui dit l'état présent et sa preuve ; la phrase d'origine reste. Un « [Proposé] » de la Décision d'un ADR accepté (ADR-0026 points 5 et 6) reste, suivi de la note qui renvoie à la décision qui l'a tranché (ADR-0027 ; scripts de sauvegarde et arc42 §7).
- **Justification** : la décision et son contexte restent lisibles à leur date ; l'état présent est donné sans ambiguïté.
- **Alternatives écartées** : réécrire le passage — interdit pour un ADR accepté ; renvoyer seulement à arc42 — le lecteur d'un ADR n'y va pas.
- **Compromis** : les ADR s'allongent.
- **ADR** : non.

### D2 — Colonne Date d'arc42 §9.1

- **Statut** : [PROPOSITION] — action d'AUD-DOC-45.
- **Choix** : la colonne porte la date de l'en-tête de l'ADR, date de son statut courant (acceptation pour un ADR accepté, proposition pour un ADR proposé) ; l'en-tête du tableau le dit (« Date du statut »). Les lignes en écart (ADR-0001, 0003, 0008, 0010, 0011, 0013 à 0016, 0020 à 0022, 0034, 0035, 0038, 0040, 0041 et toute autre trouvée) reprennent la date de leur en-tête ; un en-tête qui ne distingue pas les deux dates est signalé, pas deviné. L'en-tête d'ADR-0025 passe d'abord de 2026-11-16 à 2026-11-18, date de son acceptation [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1].
- **Justification** : l'en-tête de l'ADR fait déjà foi pour le statut (RI-1) ; une seule règle, vérifiable ligne à ligne.
- **Alternatives écartées** : deux colonnes (proposition, acceptation) — dates de proposition absentes de plusieurs en-têtes, il faudrait les inventer ; date de proposition partout — perd la date de la décision.
- **Compromis** : contrôle manuel (pas d'extension de RI-1 dans ce changement).
- **ADR** : non.

### D3 — Réservation d'ADR-0043

- **Statut** : [PROPOSITION] — action d'AUD-DOC-51.
- **Choix** : une phrase, hors liste et hors tableau, après la liste des ADR de l'index et après le tableau d'arc42 §9.1 : « Le numéro ADR-0043 est réservé par la branche non fusionnée `claude/inscription-premiere-connexion` (inscription en libre-service) ; il sera indexé à sa fusion. » Aucune entrée `- [ADR-0043 …](…)` ni ligne `| ADR-0043 |`.
- **Justification** : RI-1 traite toute entrée sans fichier comme une erreur (`scripts/inventaires-docs.mjs:79-81`) ; une phrase informe sans tromper le contrôle.
- **Alternatives écartées** : étendre RI-1 aux numéros réservés — outillage pour un seul cas ; ligne « Réservé » dans le tableau — refusée par RI-1.
- **Compromis** : la phrase devra être retirée à la fusion ou à l'abandon de la branche (Workflow follow-up).
- **ADR** : non.

### D4 — Le prévu marqué comme prévu

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-05, Q-3 (actions d'AUD-DOC-46).
- **Choix** : là où un passage décrit une parade ou une hypothèse non implémentée (R-14 « ETag/cache, métriques quota », §6.5 « hypothèses à valider »), le texte dit ce qui existe, puis le prévu, marqué [PROPOSITION] (« prévu, non implémenté »), comme R-12 (`risks/register.md:18`) ; les hypothèses tranchées par un ADR ou une migration deviennent des faits avec leur preuve.
- **Alternatives écartées** : supprimer la parade prévue — perd l'intention ; laisser — l'état présent reste faux.
- **ADR** : non.

### D5 — Renovate borné à la 3.40 LTS de Quarkus

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-05, Q-2 ; ADR-0034 (Accepté, `:68`).
- **Choix** : la règle Quarkus de `renovate.json` (`:55-58`) passe de `"allowedVersions": "<4.0.0"` à `"<3.41.0"` et sa description le dit (correctifs de la 3.40 LTS seulement) ; ADR-0034 reçoit la note datée correspondante (tâche 5.1).
- **Justification** : la ligne 3.40 annoncée par ADR-0034 n'est tenue que si Renovate ne propose aucune mineure suivante.
- **Alternatives écartées** : garder `<4.0.0` et refuser les PR à la main — contrôle humain répété, contraire à la décision.
- **Compromis** : le passage à une LTS suivante demande de modifier la règle (décision explicite).
- **ADR** : non (application d'ADR-0034).

### D6 — Règle d'ADR-0031 dans `CollecteWeb` et `Enricher`

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-05, Q-4 ; ADR-0031 (Accepté, `:77`).
- **Choix** : la méthode `@Scheduled` (et, pour `Enricher`, l'observateur de `SignalChanged`) lit l'instant une fois par `horloge.instant()` et le passe à une méthode testable qui le reçoit en paramètre : `CollecteWeb` (`:128`, `:132`, borne de durée d'un passage calculée à partir de l'instant reçu et d'une lecture d'horloge pour la fin), `Enricher` (`:92`, `:155`). Les tests existants (`signal/web/CollecteWebTest`, `vulnintel/EnricherTest`, `vulnintel/RattrapageEnrichissementTest`, `chain/EnrichissementCleNvdTest`) restent verts sans modification ; un test par méthode déléguée l'appelle avec un instant fixé.
- **Justification** : la lettre de l'ADR devient vraie, sans changer le comportement (skill `refactorer`).
- **Alternatives écartées** : note seule — écartée par la décision.
- **Compromis** : la borne de durée d'un passage de `CollecteWeb` a besoin du temps qui s'écoule : la méthode déléguée reçoit l'instant de début et garde l'horloge injectée pour la seule fin de passage, écart à justifier dans la note d'ADR-0031 s'il demeure.
- **ADR** : non (application d'ADR-0031).

## Risques

- Une date d'en-tête d'ADR elle-même ambiguë → signalée, pas devinée (ADR-0025 tranchée : 2026-11-18).
- Refactoring qui change un comportement de collecte ou d'enrichissement → tests existants inchangés et verts, revue `relecteur-serveur`.
- Conflits d'édition avec `corriger-documentation-securite-exploitation` → branches rebasées.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-DOC-46 | revue, rendu | relecture contre les preuves de `tasks.md` ; diagrammes validés (outil Mermaid) ; `node scripts/verifier-docs.mjs` | à faire |
| AUD-DOC-45 | revue, contrôle | relecture ; colonne Date comparée aux en-têtes (tâche 4.1) ; `node scripts/inventaires-docs.mjs` | à faire |
| ADR-0034 (Renovate) | contrôle | `npx --yes --package renovate -- renovate-config-validator renovate.json` | à faire |
| ADR-0031 (`CollecteWeb`, `Enricher`) | unitaire, intégration | tests existants inchangés verts ; tests des méthodes déléguées ; `mvn -B -f argos-server/pom.xml clean verify` | à écrire |
| AUD-DOC-51 | contrôle | `node scripts/inventaires-docs.mjs` sans erreur (RD-3) ; `git grep -n "ADR-0043" -- docs ':!docs/audit'` rend les deux phrases | à faire |

## Documentation durable impactée

Voir proposal.md, « Inclus ». Inventaire des diagrammes inchangé.

## Questions ouvertes

Aucune : Q-1 à Q-4 de proposal.md sont tranchées [DÉCISION — décision du porteur du projet, 2026-12-05] ; elles ajoutent les tâches 4.3, 5.2, 5.3 et 5.4.
