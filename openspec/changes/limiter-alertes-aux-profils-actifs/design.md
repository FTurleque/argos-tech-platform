# Conception : limiter les alertes et résumés aux profils actifs

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — filtre appliqué à une lecture existante du module `alerting`.

## Contexte technique

- `MoteurAlertes` lit en une transaction les membres, les impacts, les abonnements actifs et les alertes existantes, en un nombre fixe de requêtes (ALR-10) [EXISTANT].
- `ResumesPeriodiques` compose un résumé à partir de `resume_element`, qui ne nomme pas l'abonnement d'origine [EXISTANT].
- Les profils à appliquer dépendent du catalogue et des profils par défaut ; seul `api` fait cette confrontation (`ResolutionPreferences`), et `alerting` ne dépend pas de `catalog` [EXISTANT — `ModuleBoundariesTest`].

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ALR-11 | D1, D2 | DF-ALR-1 (modifié dans la fiche) |
| ALR-12 | D3 | — |

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `alerting.AbonnementsDesProfils` | répartir les abonnements actifs de chaque compte entre appliqués et masqués par leur profil | lire le catalogue ; décider d'un droit | [PROPOSITION] |
| `workspace.preference.ProfilsApplicables` | contrat : profils à appliquer d'après les préférences enregistrées | connaître le catalogue | [PROPOSITION] |
| `api.preference.ResolutionPreferences` | réaliser ce contrat par sa règle existante | — | [PROPOSITION] |
| `impact.ImpactQueries` | porter dans `ImpactView` la clé de paquet de l'impact (`project_impact.package_key`), ignorée à la sérialisation | changer le contrat REST ou MCP | [PROPOSITION] |
| `workspace.subscription` | inchangé : ne lit aucune préférence | — | [EXISTANT] |

## Modèle de domaine et invariants

- INV-1 : un abonnement `PERSONAL` produit un message seulement si son profil figure parmi les profils applicables de son propriétaire.
- INV-2 : un abonnement `TEAM` s'applique quel que soit le profil.

## Performance et stratégie de mesure

Une requête de plus par évaluation, quel que soit le nombre de membres (ALR-10, `RequetesConstantesTest`). La composition d'un résumé lit en plus les abonnements et les préférences du destinataire.

## Compatibilité, migration et retour arrière

Aucune migration. Retour arrière : version précédente du serveur ; seuls les éléments retirés d'un résumé ne sont pas repris.

## Décisions, alternatives et compromis

### D1 — Filtrer dans `alerting`, pas dans les requêtes d'abonnements
- **Retenu** : `alerting` lit les préférences par `PreferencesService`, comme pour les rappels réglementaires, et filtre les abonnements.
- **Écartée** : une jointure SQL dans `StockageAbonnements`. Elle ferait lire les préférences par `workspace.subscription`, isolé du reste de `workspace`, et changerait `activeFor`, dont dépend l'affichage sans profil demandé (PRF-02).

### D2 — Une seule règle de résolution des profils
- **Retenu** : le contrat `ProfilsApplicables`, réalisé par `api`. Un compte sans choix enregistré, ou dont aucun profil n'est publié, garde les alertes de ses profils par défaut.
- **Écartée** : comparer aux seuls profils enregistrés ; ces comptes perdraient leurs alertes.
- **Écartée** : une dépendance de `alerting` vers `catalog` ; elle dupliquerait la règle.

### D3 — Retirer d'un résumé ce que seul un profil inactif retient
- **Retenu** : à la composition, un élément est retiré si une règle masquée le retient et qu'aucune règle appliquée de même canal et de même fréquence ne le retient. Un élément sans règle correspondante reste : les abonnements suspendus ou supprimés gardent leur comportement, sauf si une règle masquée retient aussi l'élément.
- La règle se compare, à l'évaluation comme à la composition, à la clé de paquet normalisée enregistrée avec l'impact : le PURL déclaré par le SBOM peut en différer (`%40` d'un paquet npm à portée).
- **Écartée** : enregistrer l'abonnement dans `resume_element` ; une migration pour une information que les règles donnent.
- **Écartée** : ne filtrer qu'à l'évaluation ; un résumé hebdomadaire citerait encore, jusqu'à sept jours après, le profil désactivé.

## Risques

- La règle est rejouée sur les impacts visibles à la composition : un abonnement modifié ou un impact traité depuis l'évaluation change le résultat.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ALR-11-S1 à S5 | intégration | `alerting/AlertesProfilsActifsTest` | écrit |
| ALR-12-S1, S2 | intégration | `alerting/AlertesProfilsActifsTest` | écrit |
| ALR-10-S1 | intégration | `chain/RequetesConstantesTest` | existant |

## Documentation durable impactée

- `/docs/specifications/alertes-digests.md`, `/docs/specifications/README.md`, arc42 §5.4.1 et §8.2.

## Questions ouvertes

Aucune.
