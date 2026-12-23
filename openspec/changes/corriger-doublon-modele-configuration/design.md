# Conception : retirer le doublon du modèle de configuration

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — un texte et un contrôle ; aucun code de production.

## Contexte technique

Le contrôle est une fonction pure appelée par `scripts/verifier-configuration.mjs` [EXISTANT]. Motivation : proposal.md.

## Exigences couvertes

Aucune exigence nouvelle (`skip_specs: true`). Constat couvert : AUD-DOC-60 (D1).

## Modèle de domaine et invariants

- **INV-1** : une variable est déclarée une seule fois dans `.env.example`, commentée ou non.

## Sécurité et isolation

`.env.example` n'est ni lu ni écrit par l'assistant ; son texte est préparé ici. `ARGOS_IA_HEIMDALL_JETON` y reste sans valeur (contrôle existant).

## Compatibilité, migration et retour arrière

Le contrôle échoue tant que `.env.example` porte le doublon : la correction du porteur du projet entre dans la même pull request, avant l'activation du contrôle. Un `.env` déjà copié n'est pas modifié. Retour arrière : revert du commit.

## Décisions, alternatives et compromis

### D1 — Variable en double refusée ; texte de `.env.example`

- **Statut** : contrôle : [PROPOSITION — action d'AUD-DOC-60] ; rédacteur du fichier : [DÉCISION — porteur du projet, 2026-12-15]
- **Choix** : `verifier-configuration.mjs` signale chaque variable déclarée plus d'une fois, avec ses numéros de ligne. Le porteur du projet supprime le second bloc HEIMDALL (`:175-183` au HEAD de l'audit) et place ces commentaires au-dessus des trois variables :

```text
# Calcul des statistiques des sujets, expression cron Quartz. Défaut : 0 30 5 * * ? (chaque jour à 5 h 30).
# ARGOS_SUJETS_STATISTIQUES_CRON
# Clé de l'API TMDB (cinéma et séries), facultative : sans elle, cette source reste inactive.
# ARGOS_ENTITES_TMDB_CLE
# Contact transmis à MusicBrainz dans le User-Agent (musique), facultatif : sans lui, cette source reste inactive.
# ARGOS_ENTITES_MUSICBRAINZ_CONTACT
```

  Les lignes qui nomment une variable servent de repère : la déclaration existante reste telle quelle.
- **Justification** : la dernière définition l'emporte ; une valeur écrite dans le premier bloc est sans effet.
- **Alternatives écartées** : corriger le fichier sans contrôle — le doublon est passé inaperçu une fois.
- **Compromis** : une action du porteur du projet est nécessaire. Le comportement « source inactive » est relu dans le code avant de lui remettre le texte (tâche 1.1).
- **ADR** : non.

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-DOC-60 | unitaire, dépôt | `scripts/verifier-configuration.test.mjs` ; `verifier-configuration.mjs` | à écrire |

## Questions ouvertes

Aucune.
