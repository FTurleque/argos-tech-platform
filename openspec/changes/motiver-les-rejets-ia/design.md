# Conception : rendre observable le motif de rejet d'une sortie de modèle

**Niveau de conception** : allégée — un seul composant (`ai-gateway`).

## Contexte technique

[EXISTANT] `ValidationSortie` contrôle la sortie champ par champ et rejette la sortie entière au premier échec ; `PasserelleIa` trace l'issue dans `ia_appel` et compte `argos_ia_appels_total{tache, issue}`.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| IAG-09 | D1, D2, D3 | Non applicable |

## Sécurité et isolation

Le motif est une valeur d'une liste fermée portée par une exception sans message libre ni pile : aucun chemin ne mène du texte du modèle ou des entrées à la métrique ou à la ligne de journal.

## Observabilité

- `argos_ia_sorties_rejetees_total{tache, motif}` : au plus une série par tâche et par motif.
- Ligne INFO : `sortie non conforme au schéma de la tâche <tâche> v<version> : rejetée, motif <motif> (<jetons> jetons de sortie sur <borne>)`.

## Compatibilité, migration et retour arrière

Aucune donnée persistée : le retour arrière est le retour à l'image précédente.

## Décisions, alternatives et compromis

### D1 — Compteur dédié et journal

- **Statut** : [PROPOSITION]
- **Choix** : un compteur `argos_ia_sorties_rejetees_total` et le motif dans la ligne de journal du rejet.
- **Justification** : compte par motif sans migration ni changement de contrat.
- **Alternatives écartées** : étiquette `motif` sur `argos_ia_appels_total` — change les séries d'une métrique existante ; colonne ou issue dans `ia_appel` — migration et contrat de l'issue.
- **Compromis** : le compteur repart de zéro au redémarrage et le motif n'est pas rapprochable ligne à ligne de `ia_appel`, sinon par l'horodatage du journal.
- **ADR** : ADR-0036.

### D2 — Cinq motifs, le premier contrôle qui échoue

- **Statut** : [PROPOSITION]
- **Choix** : `JSON_ILLISIBLE`, `SCHEMA`, `HORS_BORNE`, `LANGUE`, `COPIE_ENTREE`, dans l'ordre des contrôles : lecture du JSON, puis pour chaque champ type, borne, langue et copie.
- **Justification** : ce sont les corrections distinctes possibles : borne de jetons, consigne ou schéma, longueur, heuristique de langue, détection de copie.
- **Alternatives écartées** : un motif `JSON_COUPE` — les jetons et la borne écrits sur la même ligne disent si la sortie a été coupée.
- **Compromis** : une copie d'un titre anglais est comptée `LANGUE`, contrôle antérieur à la copie.
- **ADR** : non : décision locale.

### D3 — Le motif voyage dans une exception locale

- **Statut** : [PROPOSITION]
- **Choix** : `SortieNonConforme`, sans pile, levée par `ValidationSortie` et traitée par `PasserelleIa`.
- **Justification** : chaque contrôle rend sa valeur ou nomme son motif, sans type de résultat intermédiaire.
- **Alternatives écartées** : un résultat « champs ou motif » à déballer à chaque niveau de la validation.
- **ADR** : non : décision locale.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| IAG-09-S1 | unitaire | `PasserelleIaUnitaireTest#iag09S1ChaqueRejetCompteParTacheEtMotif` | exécuté |
| IAG-09-S2 | unitaire | `PasserelleIaUnitaireTest#iag09S2MotifJournaliseSansTexteDuModeleNiEntrees` | exécuté |

## Documentation durable impactée

- [`passerelle-ia`](/docs/specifications/passerelle-ia.md), arc42 §8, guide `synology-et-pc.md`.
