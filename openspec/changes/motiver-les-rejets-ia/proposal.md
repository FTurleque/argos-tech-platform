# Proposition : rendre observable le motif de rejet d'une sortie de modèle

## Why — Pourquoi

[EXISTANT — recette R-10 du 2026-12-13, installation du porteur, `qwen2.5:1.5b`] 32 appels de modèle sur 59 ont l'issue `SORTIE_INVALIDE`, et rien ne dit quel contrôle a rejeté la sortie : `ValidationSortie` ne journalise le motif qu'au niveau DEBUG, et le texte n'est pas conservé (IAG-01). Un refus consomme le sous-budget des résumés de veille. [DÉCISION — recette R-10] Une sortie française rejetée à tort se signale par un changement OpenSpec, ce qui suppose de connaître le motif.

## What Changes — Changements

- Chaque sortie rejetée est comptée dans `argos_ia_sorties_rejetees_total{tache, motif}`, avec cinq motifs : `JSON_ILLISIBLE` (dont le JSON coupé à la borne), `SCHEMA`, `HORS_BORNE`, `LANGUE`, `COPIE_ENTREE`.
- La ligne de journal d'un rejet, au niveau INFO, donne la tâche, la version du prompt, le motif, les jetons de sortie et la borne de la tâche.
- Ni la métrique ni le journal ne portent le texte du modèle ou les entrées.
- **Aucune rupture de contrat** : API REST, MCP, schéma de base, issues de `ia_appel` et étiquettes des métriques existantes inchangés.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — la capacité `passerelle-ia` porte ce comportement.

### Modified Capabilities — Capacités modifiées

- `passerelle-ia` : ajoute IAG-09 (motif de rejet observable).

## Périmètre

### Inclus

- Validation des sorties et passerelle : motif, compteur, ligne de journal, pour toutes les tâches.

### Exclu

- Correction des contrôles eux-mêmes (langue, copie) : elle dépend des motifs mesurés.
- Motif dans `ia_appel` (colonne ou issue nouvelle) : migration non nécessaire pour compter les rejets.
- Conservation du texte rejeté (IAG-01, décision D2 de `encadrer-appels-ia`).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Exploitant (porteur du projet) | compte les rejets par motif sur son installation | [PROPOSITION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| 32 `SORTIE_INVALIDE` sur 59 sorties, motif inconnu | [EXISTANT] | recette R-10 du 2026-12-13 ; `ValidationSortie` |
| Aucune copie des entrées ni de la sortie | [EXIGENCE] | IAG-01, IAG-04, ADR-0029 (Accepté) |
| Métriques `argos_*` à étiquettes bornées | [EXIGENCE] | ADR-0036 (Accepté) ; arc42 §8 |

## Écarts constatés

- IAG-04 prescrit de journaliser le rejet : le journal le faisait sans dire quel contrôle avait échoué.

## Impact

- **Composants** (arc42 §5) : `ai-gateway`.
- **Contrats d'interface** : aucun changement ; une série de métriques en plus sur `/q/metrics`.
- **Données et persistance** : aucune migration, aucune donnée nouvelle en base.
- **Sécurité, confidentialité, droits** : aucune donnée de plus au journal que des codes et des nombres.
- **Exploitation et observabilité** : compteur remis à zéro au redémarrage ; les lignes de journal restent dans les journaux du conteneur.
- **Documentation durable à mettre à jour** : fiche [`passerelle-ia`](/docs/specifications/passerelle-ia.md), arc42 §8 (tableau des métriques), guide [`synology-et-pc.md`](/docs/deploiement/synology-et-pc.md).
- **ADR** : ADR-0029 et ADR-0036 (Acceptés) s'appliquent sans changement ; aucune décision structurante nouvelle.

## Conception requise

allégée — un seul composant, aucun contrat externe ni schéma de base ne change.

## Questions ouvertes

Non applicable — aucun choix de ce changement ne modifie un contrat.
