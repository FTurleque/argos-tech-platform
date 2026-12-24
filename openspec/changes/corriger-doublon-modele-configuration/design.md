# Conception : retirer le doublon du modèle de configuration

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — un texte et un contrôle ; aucun code de production.

## Contexte technique

Le contrôle est une fonction pure appelée par `scripts/verifier-configuration.mjs` [EXISTANT]. Motivation : proposal.md.

## Exigences couvertes

Aucune exigence nouvelle (`skip_specs: true`). Constat couvert : AUD-DOC-60 (D1, DC-1).

## Vues du changement

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Composants | flowchart (composants, stéréotypes C4) | Non applicable — niveau « allégée » ; une fonction de plus dans un script existant | | | | |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable — le changement porte sur un script : la vue d'activité DC-1 en tient lieu | | | | |
| Activité ou décision | flowchart (activité) | DC-1, « Règles de décision » | Quand le contrôle de configuration refuse-t-il `.env.example` pour une variable en double ? | Exploitation et livraison (`scripts/verifier-configuration.mjs`) | AUD-DOC-60 ; EXP-07 (inchangée) ; INV-1 | DF-EXP-n, numéro suivant libre de la fiche `/docs/specifications/exploitation-plateforme.md` |
| Domaine | classDiagram (UML) | Non applicable — aucun type, port ni record public | | | | |
| États | stateDiagram-v2 (UML) | Non applicable — aucun cycle de vie ni statut | | | | |
| Persistance | erDiagram (entité-relation) | Non applicable — aucune table, colonne ni contrainte | | | | |
| Paquets | flowchart (paquets) | Non applicable — aucun module du serveur touché | | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable — ni acteur, ni écran, ni route, ni outil MCP | | | | |
| Déploiement | flowchart (déploiement, stéréotypes C4) | Non applicable — `compose.yaml` inchangé : ni conteneur, ni réseau, ni volume, ni port | | | | |
| Contexte externe | flowchart (contexte, stéréotypes C4) | Non applicable — aucun système externe | | | | |

## Modèle de domaine et invariants

- **INV-1** : une variable est déclarée une seule fois dans `.env.example`, commentée ou non.

## Règles de décision

### DC-1 — Quand le contrôle de configuration refuse-t-il `.env.example` pour une variable en double ?

Type : flowchart (activité) · Portée : existant et cible (`scripts/verifier-configuration.mjs`) · Exigences : AUD-DOC-60 ; EXP-07 (inchangée) ; INV-1

```mermaid
flowchart TB
    debut(["node scripts/verifier-configuration.mjs"]) --> lecture["ecartsDepot lit .env.example,<br/>compose.yaml et les propriétés"]
    lecture --> existants["Contrôles en place : parité, secrets,<br/>guide, durcissement, versions"]
    lecture -.-> declarations["Déclarations du modèle,<br/>lignes commentées comprises"]
    declarations -.-> double{"Une variable déclarée<br/>plus d'une fois ?"}
    double -.->|oui| ecart["Écart : la variable<br/>et ses numéros de ligne"]
    double -.->|non| aucun["Aucun écart de doublon"]
    existants --> bilan{"Au moins un écart ?"}
    ecart -.-> bilan
    aucun -.-> bilan
    bilan -->|oui| echec(["Code 1, une ligne par écart"])
    bilan -->|non| succes(["Code 0, sans sortie"])
```

Trait plein : le déroulement en place, où `ecartsDepot` réunit les écarts de chaque contrôle et où un seul écart suffit au code 1. Trait pointillé : le contrôle de doublon (D1), qui compte chaque déclaration `NOM=` ou `# NOM=` du modèle, la même forme que lit `variablesModele`. Un doublon commenté est refusé comme un doublon actif (INV-1). Le diagramme ne détaille pas les contrôles en place, décrits dans l'en-tête du script.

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
