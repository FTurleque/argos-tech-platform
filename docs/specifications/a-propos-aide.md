# Fiche capacité : `a-propos-aide`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `APR` |
| Spec de référence | absente tant qu'aucun changement n'est archivé |
| Changements en cours | [`revoir-navigation-et-veille`](/openspec/changes/revoir-navigation-et-veille/proposal.md) (APR-01, APR-02, [PROPOSITION]) |
| Statut de la capacité | proposée |
| Composants (arc42 §5) | IHM `argos-ui` (couche contenu et vues), `argos-desktop` (version du client) |

## Objectif

[PROPOSITION] Dire à toute personne quelle application elle utilise, dans quel état et en quelle version, et comment s'en servir.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Personne sans session | lit l'état, les versions, le guide et la présentation | [DÉCISION] porteur, 2026-12-05 |
| Utilisateur du client desktop | lit aussi la version installée du client | [DÉCISION] porteur, 2026-12-05 |

## Périmètre et exclusions

Inclus : la page « À propos » du portail web et du client desktop. Exclu : la recherche et l'installation d'une nouvelle version du client (capacité `notifications-poste`).

## Préconditions et déclencheurs

La page s'ouvre par son menu ; elle n'exige pas de session.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Identité du serveur | nom, version, version d'API | `GET /api/v1/system/info`, public | [EXISTANT] — `argos-ui/src/api/client.ts` |
| Version du client | version de l'application desktop | transmise par le canal des réglages | [PROPOSITION] |
| Guide | une rubrique par entrée de la navigation | texte livré avec l'IHM | [PROPOSITION] |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| État, versions, présentation et licence lisibles sans session | APR-01 | porteur, 2026-12-05 | [PROPOSITION] |
| Guide complet, sans ressource extérieure | APR-02 | porteur, 2026-12-05 ; arc42 §5.4.1 | [PROPOSITION] |

## Droits d'accès et restrictions

Aucun droit requis. La page ne montre aucune donnée d'utilisateur ni d'espace.

## Effets de bord observables

Aucun, hormis la notification de test demandée par l'utilisateur.

## Qualités mesurables

Non applicable — aucune cible dans les sources.

## Diagrammes

Non applicable — une page de lecture sans enchaînement métier.

## Critères d'acceptation

APR-01-S1 à APR-01-S3, APR-02-S1 et APR-02-S2.

## Interprétations introduites par un changement

Le guide signale les entrées propres au client desktop et à l'administrateur de la plateforme.

## Écarts constatés

Aucun.

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| APR-01 | APR-01-S1 à -S3 | `revoir-navigation-et-veille`, D3, D4 | 3.1, 3.2 | à écrire |
| APR-02 | APR-02-S1, -S2 | `revoir-navigation-et-veille`, D5 | 3.3 | à écrire |
