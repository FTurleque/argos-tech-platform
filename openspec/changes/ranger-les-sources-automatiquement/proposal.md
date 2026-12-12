# Proposition : ranger automatiquement les sources dans un thème

## Why — Pourquoi

Une source web se range dans un thème à la main, source par source (WEB-08) [EXIGENCE] : la page « Sources » montre un champ vide et un bouton « Ranger » pour chacune [EXISTANT]. Le 2026-12-11, le porteur du projet a demandé que le rangement soit automatique et reste modifiable [EXIGENCE], par des règles déterministes : le thème du sujet auquel la source appartient, sinon la catégorie déclarée par le flux, sinon aucun thème ; un thème choisi à la main n'est jamais écrasé [DÉCISION].

## What Changes — Changements

- À l'ajout d'une source, et une fois pour les sources existantes sans thème, le serveur lui attribue un thème selon les règles ci-dessus ; un flux existant hors de tout sujet est rangé à sa collecte suivante, qui lit sa catégorie.
- Un thème attribué automatiquement est signalé comme tel ; un thème choisi ou retiré à la main ne l'est pas et n'est plus recalculé.
- La page « Sources » affiche le thème de chaque source, sa provenance (« automatique » ou « choisi ») et permet de le changer ou de le retirer.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `veille-rss-web` : WEB-11 ajoutée (thème attribué automatiquement).

## Périmètre

### Inclus

- Règles d'attribution, reprise des sources sans thème, provenance du thème, affichage dans « Sources ».

### Exclu

- Proposition de thème par l'IA (option écartée par le porteur le 2026-12-11).
- Recalcul périodique : seuls l'ajout et la reprise attribuent un thème.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Propriétaire d'une source personnelle, administrateur d'un espace | voit le thème attribué, le corrige | [EXIGENCE] — WEB-08 ; porteur, 2026-12-11 |
| Exploitant | tient les sujets du catalogue et leurs sources (ADR-0050) | [EXISTANT] — ADR-0050 |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Rangement automatique, modifiable | [EXIGENCE] | capture annotée « Sources », 2026-12-11 |
| Règles déterministes, choix manuel jamais écrasé | [DÉCISION] | réponse du porteur, 2026-12-11 |
| Thème d'une source, droits de le changer | [EXIGENCE] | WEB-08 |
| Sources éditoriales d'un sujet | [EXIGENCE] | SUJ-12 ; ADR-0050 (Accepté) |
| Thème « Emploi » réservé | [PROPOSITION] | EMP-01-S2, changement `barometres-emploi` |

## Écarts constatés

- Les catégories d'un flux étaient entièrement écartées de la lecture (R-19, [DÉCISION — porteur du projet, 2026-12-04]) : la première catégorie du flux est relevée hors de son arbre, la protection du tas est inchangée.
- Comparés sans autre écart : WEB-08, SUJ-12, `argos-server/src/main/java/io/argos/signal/web/SourceWeb.java`.

## Impact

- **Composants** (noms de arc42 §5) : Quarkus Backend : `catalog` (sources désignées par les sujets), `ingestion` (catégorie déclarée par le flux), `signal` (thème et sa provenance), `api` (champ de provenance) ; Vue.js 3 SPA (page « Sources »).
- **Contrats d'interface** : champ `themeAutomatique` (booléen) de la vue d'une source ; ajout sans rupture.
- **Données et persistance** : migration Flyway V58 (provenance du thème, reprise des sources sans thème).
- **Sécurité, confidentialité, droits** : la catégorie d'un flux est un contenu externe non fiable (WEB-04) : nettoyée, bornée à la longueur admise par WEB-08, jamais interprétée ; un thème n'accorde aucun droit.
- **Exploitation et observabilité** : nombre de sources rangées par la reprise, journalisé.
- **Documentation durable à mettre à jour** : fiche `veille-rss-web` ; arc42 §8.7 ; guide intégré.
- **ADR** : ADR-0028, ADR-0050 (Acceptés). Aucune décision candidate à un nouvel ADR.

## Conception requise

allégée — une règle déterministe et une colonne ; les points d'attention sont le contenu externe et la reprise.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Le thème tiré d'un sujet est-il son libellé (« Java ») ou sa catégorie (« Développement ») ? Recommandation : son libellé, comme les thèmes du sous-menu d'« Actualités » (PRF-20-S1) | répondue le 2026-12-11 : le libellé du sujet | porteur du projet |
