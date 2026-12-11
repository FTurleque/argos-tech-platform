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
| Personne sans session | lit l'état, les versions et la présentation (« ARGOS en bref »), et le guide | [EXIGENCE] — APR-01, APR-02 (porteur, 2026-12-05 ; pages séparées : [PROPOSITION] `refondre-navigation-et-pages`, porteur, 2026-12-11) |
| Utilisateur du client desktop | lit aussi la version installée du client | [EXIGENCE] — APR-01 (porteur, 2026-12-05) |

## Périmètre et exclusions

Inclus : le menu « À propos » du portail web et du client desktop et ses deux pages, « ARGOS en bref » et « Guide utilisateur », captures du guide comprises. Exclu : la recherche et l'installation d'une nouvelle version du client (capacité `notifications-poste`).

## Préconditions et déclencheurs

[PROPOSITION — [`refondre-navigation-et-pages`](/openspec/changes/refondre-navigation-et-pages/proposal.md) (non archivé) ; implémentée] Les deux pages s'ouvrent par le menu « À propos » de la barre (`argos-ui/src/contenu/navigation.ts`) : « ARGOS en bref » à `#/a-propos` (`argos-ui/src/views/AProposView.vue`), « Guide utilisateur » à `#/a-propos/guide` (`argos-ui/src/views/GuideView.vue`). Ce sont deux des quatre vues publiques de `argos-ui/src/router.ts` : elles n'exigent pas de session (`argos-ui/tests/garde.test.mjs`).

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| Identité du serveur | nom, version, version d'API | `GET /api/v1/system/info`, public | [EXISTANT] — `argos-ui/src/api/client.ts` |
| Version du client | version de l'application desktop | champ `version` de la vue des réglages (`argos-desktop/src/main.js`) ; ligne absente quand le poste ne la donne pas | [EXIGENCE] — APR-01 ; implémentée |
| Guide | sommaire, rubrique « S'abonner : ce qui va où », puis une rubrique par page de la navigation et de ses sous-menus (voir « Contenu du guide ») | texte livré avec l'IHM (`argos-ui/src/contenu/guide-rubriques.json`, typé par `argos-ui/src/contenu/guide.ts`), rendu comme texte par `argos-ui/src/views/GuideView.vue` | [PROPOSITION] — APR-02 modifiée par `refondre-navigation-et-pages` ; implémentée |
| Captures du guide | une image WebP de 1440 × 900 par rubrique, avec texte alternatif et légende écrits dans `guide.ts` | fichiers de l'IHM (`argos-ui/src/assets/guide/`, 15 images), lus sans le serveur ; produites par le script Playwright `e2e/captures/guide.spec.ts` sur le jeu de démonstration de la pile E2E (comptes et données fictifs), en mise en page « classique », projet « captures » déclaré seulement avec `ARGOS_E2E_CAPTURES=1`, jamais en CI | [PROPOSITION] — APR-02-S2, S5 ; implémentée (images produites, à versionner avec le changement) |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Menu « À propos » ; « ARGOS en bref » : encadré d'état et de versions, puis présentation et licence, lisibles sans session | APR-01 | porteur, 2026-12-05 et 2026-12-11 | [PROPOSITION] — APR-01 modifiée par `refondre-navigation-et-pages` ; implémentée (`argos-ui/src/views/AProposView.vue`) ; la version de la spec de référence est [EXIGENCE] |
| Guide complet, une rubrique par page avec menu, actions pas à pas et capture légendée, sans ressource extérieure ni donnée réelle | APR-02 | porteur, 2026-12-05, 2026-12-07 et 2026-12-11 ; arc42 §5.4.1 | [PROPOSITION] — APR-02 modifiée par `refondre-navigation-et-pages` ; implémentée ; la version de la spec de référence est [EXIGENCE] |

## « ARGOS en bref »

[PROPOSITION — `refondre-navigation-et-pages`, APR-01 ; implémentée dans `argos-ui/src/views/AProposView.vue`] La page, titrée « ARGOS en bref », montre d'abord un encadré « État et versions » : client (« Portail web » ou « Application desktop ») et serveur visé, état de la connexion (« Connexion en cours… », « Connecté », ou « Hors ligne » avec le motif et le conseil de vérifier le réseau), version du serveur et de l'API, version installée du client desktop quand le poste la donne, boutons « Réessayer » et « Tester une notification ». Suit la section « ARGOS » : devise, finalité, publics, grandes fonctions (« Ma veille », « Actualités », « Inventaire », « S'abonner »), lien vers le guide utilisateur et licence (PolyForm Internal Use License 1.0.0).

## Contenu du guide

[PROPOSITION — `refondre-navigation-et-pages`, APR-02 ; implémentée dans `argos-ui/src/contenu/guide.ts`, `argos-ui/src/contenu/guide-rubriques.json` et `argos-ui/src/views/GuideView.vue`] Le guide s'ouvre sur une introduction (connexion auprès du fournisseur d'identité ; barre fixe ; ouverture des menus « S'abonner », « À propos » et de l'icône de paramétrage d'un clic ou d'Entrée, parcours par Tab, fermeture par Échap, souligné du menu qui contient la page affichée), puis un sommaire qui mène à chaque rubrique ; chaque rubrique ramène au sommaire (« Retour au sommaire »), le focus passant au titre visé sans changer l'adresse. Avant la première page de « S'abonner », la rubrique « S'abonner : ce qui va où » décrit la répartition (PRF-21) : « Ma veille » reçoit ce qui peut demander une action (avis de sécurité, nouvelles versions, correctifs, fins de support, fiches réglementaires), « Actualités » ce qui informe (articles des sources web, sorties de films et de séries, parutions musicales, baromètres de l'emploi) ; un élément ne paraît jamais dans les deux pages ; « Gérer ma veille » règle « Ma veille », « Gérer l'actualité » règle « Actualités » seule.

Le guide compte 15 rubriques de page, dans l'ordre de la barre de navigation (AFF-10). Chacune donne le menu qui la contient, sa réserve éventuelle, son rôle, ses actions sous « Pas à pas » et une capture légendée avec texte alternatif.

| Rubrique | Position dans la navigation | Réserve |
|---|---|---|
| Ma veille | premier niveau | aucune |
| Actualités | premier niveau (filtre par thème dans la page) | aucune |
| Recherche | menu « S'abonner » | aucune |
| Gérer l'actualité | menu « S'abonner » | aucune |
| Gérer ma veille | menu « S'abonner » | aucune |
| Mes abonnements | menu « S'abonner » | aucune |
| Sources | menu « S'abonner » | aucune |
| Inventaire | premier niveau | aucune |
| Alertes | premier niveau, avec son nombre | application desktop seulement |
| ARGOS en bref | menu « À propos » | aucune |
| Guide utilisateur | menu « À propos » | aucune |
| Profils | menu « Paramètres » | aucune |
| Mise en page | menu « Paramètres » | aucune |
| Poste | menu « Paramètres » | application desktop seulement |
| Intégrité | menu « Paramètres » | administrateur de la plateforme seulement |

Le test `argos-ui/tests/vues/a-propos-desktop.spec.ts` vérifie les rubriques et leurs adresses contre la navigation affichée et la lecture du guide serveur injoignable ; `argos-ui/tests/vues/guide.spec.ts` vérifie le sommaire et le texte de la répartition ; `argos-ui/tests/guide.test.mjs` exige une capture par rubrique et une rubrique par capture, un texte alternatif et une légende, et des images WebP de 1440 × 900. Leur exécution n'est pas consignée dans cette fiche.

## Droits d'accès et restrictions

Aucun droit requis. La page ne montre aucune donnée d'utilisateur ni d'espace.

## Effets de bord observables

Aucun, hormis la notification de test demandée par l'utilisateur.

## Qualités mesurables

[QUESTION — `refondre-navigation-et-pages`, conception « Performance »] Aucun budget de poids de l'IHM ni de l'installeur desktop n'existe dans les sources ; le poids ajouté par les captures du guide est mesuré et rapporté au porteur (tâche 5.3, non faite).

## Diagrammes

Non applicable — une page de lecture sans enchaînement métier.

## Critères d'acceptation

APR-01-S1 à APR-01-S3, APR-02-S1 et APR-02-S2 de la spec de référence ; [PROPOSITION] APR-01-S1 à S3 et APR-02-S1 à S5 du [delta de `refondre-navigation-et-pages`](/openspec/changes/refondre-navigation-et-pages/specs/a-propos-aide/spec.md).

## Interprétations introduites par un changement

- Le guide signale les entrées propres au client desktop et à l'administrateur de la plateforme.
- [PROPOSITION — `refondre-navigation-et-pages`] Les captures des rubriques « Alertes » et « Poste », réservées au client desktop, sont prises sur les routes du portail web servi par la pile E2E (`#/alertes`, `#/poste`), et non dans l'application Electron.
- [PROPOSITION — `refondre-navigation-et-pages`] « S'abonner : ce qui va où » est une rubrique sans capture, placée avant la première page de « S'abonner » ; « S'abonner » n'a pas de page propre.

## Écarts constatés

- La spec de référence décrit APR-01 et APR-02 dans leur version du 2026-12-08 (« À propos » sous l'icône de paramètres, guide sans capture) : l'IHM suit la version du changement `refondre-navigation-et-pages`, non archivé.

## Questions ouvertes

Non applicable — aucune question ouverte dans les sources de la capacité.

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| APR-01 | APR-01-S1 à -S3 | `revoir-navigation-et-veille`, D3, D4 | 3.1, 3.2 | `argos-ui/tests/vues/a-propos.spec.ts`, `a-propos-desktop.spec.ts` ; `argos-desktop/test/main.test.js` (version du client) ; E2E `e2e/tests/connexion.spec.ts` (APR-01-S1) et `accessibilite-ecrans.spec.ts` |
| APR-02 | APR-02-S1, -S2 | `revoir-navigation-et-veille`, D5 ; [`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/design.md) D4 (risque : article cherché dans « Ma veille ») | 3.3 | `argos-ui/tests/vues/a-propos-desktop.spec.ts` (une rubrique par entrée de navigation et de sous-menu, guide lisible serveur injoignable) |
| APR-01 (modifiée, [PROPOSITION]) | APR-01-S1 à S3 | [`refondre-navigation-et-pages`](/openspec/changes/refondre-navigation-et-pages/design.md) « Arborescence et adresses », DC-1 | 3.5 | `argos-ui/tests/vues/a-propos.spec.ts` (S1, S3), `argos-ui/tests/vues/a-propos-desktop.spec.ts` (S2) ; E2E `e2e/tests/connexion.spec.ts` (S1) — écrits, exécution non consignée |
| APR-02 (modifiée, [PROPOSITION]) | APR-02-S1 à S5 | `refondre-navigation-et-pages` « Captures du guide », DC-1 | 5.1, 5.2 | `argos-ui/tests/vues/a-propos-desktop.spec.ts` (S1, S2), `argos-ui/tests/vues/guide.spec.ts` (S3, S4), `argos-ui/tests/guide.test.mjs` (S1, S5 : une capture par rubrique, WebP 1440 × 900) ; script `e2e/captures/guide.spec.ts` (S2, S5) — écrits, exécution non consignée |
