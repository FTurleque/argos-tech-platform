# Fiche capacité : `a-propos-aide`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `APR` |
| Spec de référence | [`a-propos-aide`](/openspec/specs/a-propos-aide/spec.md) |
| Changements en cours | [`refondre-navigation-et-pages`](/openspec/changes/refondre-navigation-et-pages/proposal.md) (APR-01, APR-02 modifiées, [PROPOSITION]) |
| Changement archivé du 2026-12-07 | [`revoir-navigation-et-veille`](/openspec/changes/archive/2026-12-07-revoir-navigation-et-veille/proposal.md) (APR-01, APR-02) |
| Changement archivé du 2026-12-08 | [`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md) (APR-02 modifiée : une rubrique par page de la navigation et de ses sous-menus, avec le menu qui y mène, et la répartition « Ma veille » / « Actualités ») |
| Statut de la capacité | **livrée**, implémentée dans `argos-ui` et `argos-desktop` |
| Composants (arc42 §5) | IHM `argos-ui` (couche contenu et vues), `argos-desktop` (version du client) |

## Objectif

[EXIGENCE — APR-01, APR-02] Dire à toute personne quelle application elle utilise, dans quel état et en quelle version, et comment s'en servir.

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Personne sans session | lit l'état, les versions, le guide et la présentation | [EXIGENCE] — APR-01, APR-02 (porteur, 2026-12-05) |
| Utilisateur du client desktop | lit aussi la version installée du client | [EXIGENCE] — APR-01 (porteur, 2026-12-05) |

## Périmètre et exclusions

Inclus : la page « À propos » du portail web et du client desktop. Exclu : la recherche et l'installation d'une nouvelle version du client (capacité `notifications-poste`).

## Préconditions et déclencheurs

La page s'ouvre par son menu ; elle n'exige pas de session.

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Identité du serveur | nom, version, version d'API | `GET /api/v1/system/info`, public | [EXISTANT] — `argos-ui/src/api/client.ts` |
| Version du client | version de l'application desktop | champ `version` de la vue des réglages (`argos-desktop/src/main.js`) ; ligne absente quand le poste ne la donne pas | [EXIGENCE] — APR-01 ; implémentée |
| Guide | une rubrique par entrée de la navigation et de ses sous-menus (voir « Contenu du guide ») | texte livré avec l'IHM (`argos-ui/src/contenu/guide.ts`), rendu comme texte | [EXIGENCE] — APR-02 ; implémentée |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| État, versions, présentation et licence lisibles sans session | APR-01 | porteur, 2026-12-05 | [EXIGENCE] — implémentée (`argos-ui/src/views/AProposView.vue`) |
| Guide complet, sans ressource extérieure | APR-02 | porteur, 2026-12-05 ; arc42 §5.4.1 | [EXIGENCE] — implémentée |

## Contenu du guide

[EXISTANT — `argos-ui/src/contenu/guide.ts`, `argos-ui/tests/vues/a-propos-desktop.spec.ts` ; changement [`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md), archivé le 2026-12-08, qui porte AFF-10, PRF-20 et PRF-21] Le guide compte 12 rubriques, dans l'ordre de la barre de navigation (AFF-10). Chacune indique le sous-menu qui la contient et, pour une entrée réservée, qu'elle l'est.

| Rubrique | Position dans la navigation | Réserve |
|---|---|---|
| Ma veille | premier niveau | aucune |
| Actualités | premier niveau, avec son sous-menu (« Toutes les actualités », thèmes non vides, « Gérer mes sujets ») | aucune |
| Découvrir | sous-menu « Suivre » | aucune |
| Abonnements | sous-menu « Suivre » | aucune |
| Recherche | sous-menu « Suivre » | aucune |
| Inventaire | premier niveau | aucune |
| Alertes | premier niveau, avec son nombre | application desktop seulement |
| Profil | sous-menu « Paramètres » | aucune |
| Mise en page | sous-menu « Paramètres » | aucune |
| Poste | sous-menu « Paramètres » | application desktop seulement |
| Intégrité | sous-menu « Paramètres » | administrateur de la plateforme seulement |
| À propos | sous-menu « Paramètres » | aucune |

L'introduction du guide décrit l'ouverture des menus « Actualités » et « Suivre » et de l'icône des paramètres (un clic ou Entrée), leur fermeture par Échap et le souligné du menu qui contient la page affichée. La rubrique « Ma veille » décrit ce qui peut demander une action (avis de sécurité, nouvelles versions, correctifs, fins de support, fiches réglementaires) ; la rubrique « Actualités » décrit ce qui informe (articles des sources web, puis sorties, parutions musicales et baromètres de l'emploi quand ils existent) et la règle qu'un élément paraît dans l'une ou l'autre page, jamais dans les deux (PRF-21). Elle donne l'exemple d'un avis ou d'une fin de support qui reste dans « Ma veille », l'article qui en parle étant dans « Actualités ». Le test `a-propos-desktop.spec.ts` vérifie les 12 rubriques et leurs adresses contre la navigation affichée ; il ne contrôle ni l'introduction ni le texte de la répartition, et son exécution n'est pas consignée dans cette fiche. « Suivre » n'a pas de rubrique propre : ses trois entrées, Découvrir (`#/decouvrir`, changement `suivre-des-sujets`), Abonnements et Recherche, ont chacune la leur.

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

Non applicable — aucune question ouverte dans les sources de la capacité.

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| APR-01 | APR-01-S1 à -S3 | `revoir-navigation-et-veille`, D3, D4 | 3.1, 3.2 | `argos-ui/tests/vues/a-propos.spec.ts`, `a-propos-desktop.spec.ts` ; `argos-desktop/test/main.test.js` (version du client) ; E2E `e2e/tests/connexion.spec.ts` (APR-01-S1) et `accessibilite-ecrans.spec.ts` |
| APR-02 | APR-02-S1, -S2 | `revoir-navigation-et-veille`, D5 ; [`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/design.md) D4 (risque : article cherché dans « Ma veille ») | 3.3 | `argos-ui/tests/vues/a-propos-desktop.spec.ts` (une rubrique par entrée de navigation et de sous-menu, guide lisible serveur injoignable ; aucun test ne contrôle le texte de la répartition « Ma veille » et « Actualités ») |
