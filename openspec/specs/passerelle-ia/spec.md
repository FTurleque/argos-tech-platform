# passerelle-ia Specification

## Purpose
Faire de chaque appel à un modèle d'IA un appel tracé, borné en coût, limité aux données autorisées et dont la sortie est vérifiée et signalée. Fiche : [/docs/specifications/passerelle-ia.md](/docs/specifications/passerelle-ia.md).

## Requirements

### Requirement: IAG-01 Appel tracé par la passerelle
Le système DOIT (MUST) faire passer tout appel à un modèle d'IA par la passerelle, qui enregistre le modèle, la version du prompt, les jetons, le coût, l'empreinte des entrées et le résultat de validation.
Source : ADR-0004 (remplacé par ADR-0029) ; arc42 §8.8. Statut : [EXIGENCE].

#### Scenario: IAG-01-S1 Résumé d'une alerte
- **WHEN** le module d'alerte demande le résumé d'un avis public
- **THEN** l'appel est enregistré avec le modèle, la version du prompt, les jetons, le coût et l'empreinte des entrées

### Requirement: IAG-02 Classes de données autorisées
Le système NE DOIT PAS (MUST NOT) transmettre à un modèle externe une donnée classée CONFIDENTIAL ou RESTRICTED ; seules les classes PUBLIC et INTERNAL sont admises.
Source : arc42 §10.2 Q-02 ; QS-09 ; risque R-01. Statut : [EXIGENCE].

#### Scenario: IAG-02-S1 Donnée confidentielle
- **WHEN** une demande de résumé contient une donnée classée CONFIDENTIAL
- **THEN** la passerelle refuse l'appel
- **AND** aucune donnée n'est envoyée au fournisseur et le refus est journalisé

#### Scenario: IAG-02-S2 Donnée publique
- **WHEN** une demande de résumé ne contient que des données PUBLIC
- **THEN** l'appel est transmis au fournisseur

### Requirement: IAG-03 Plafond et quotas
Le système DOIT (MUST) refuser tout appel au-delà du plafond journalier de l'instance ou du quota journalier de l'espace, le traitement demandeur se poursuivant sans résultat IA.
Source : arc42 §10.2 Q-06 ; QS-08 ; baseline v2.3 §6 ; Q-1 et Q-2 répondues le 2026-11-16 (1 000 appels par jour pour l'instance, 100 par jour et par espace, paramétrables). Statut : [EXIGENCE].

#### Scenario: IAG-03-S1 Quota d'espace épuisé
- **GIVEN** un espace dont le quota journalier est épuisé
- **WHEN** un résumé est demandé pour cet espace
- **THEN** l'appel est refusé pour dépassement de quota
- **AND** l'élément est diffusé sans résumé

### Requirement: IAG-04 Sortie validée par schéma
Le système DOIT (MUST) valider chaque sortie de modèle contre le schéma de la tâche et NE DOIT PAS (MUST NOT) diffuser une sortie non conforme.
Source : ADR-0004 (remplacé par ADR-0029) ; QS-15. Statut : [EXIGENCE].

#### Scenario: IAG-04-S1 Sortie non conforme
- **WHEN** le modèle renvoie une fiche sans le champ obligatoire « date d'effet »
- **THEN** la sortie est rejetée et l'erreur journalisée
- **AND** aucun résumé n'est diffusé pour cet élément

### Requirement: IAG-05 Mention du contenu produit par l'IA
Le système DOIT (MUST) signaler comme produit par l'IA tout contenu issu d'un modèle et l'accompagner des sources sur lesquelles il s'appuie.
Source : ADR-0004 (remplacé par ADR-0029) ; AFF-02. Statut : [EXIGENCE].

#### Scenario: IAG-05-S1 Résumé affiché
- **WHEN** un résumé produit par l'IA est affiché dans une mise en page ou renvoyé par MCP
- **THEN** il porte la mention « produit par l'IA » et la liste de ses sources

### Requirement: IAG-06 Résumé en français d'un élément de veille
Le système DOIT (MUST), pour un utilisateur qui choisit « faits et résumé », ajouter aux faits un résumé en français produit par la passerelle, signalé comme tel avec ses sources (IAG-05). Les faits restent affichés quand le résumé manque, et l'affichage de la veille NE DOIT PAS (MUST NOT) attendre le modèle.
Source : demande du porteur (2026-12-03) ; ADR-0029 ; IAG-01 à IAG-05. Statut : [EXIGENCE].

#### Scenario: IAG-06-S1 Résumé disponible
- **GIVEN** un élément dont le résumé a été produit
- **WHEN** un utilisateur ayant choisi « faits et résumé » le consulte
- **THEN** il lit les faits et le résumé, avec la mention « produit par l'IA » et les sources

#### Scenario: IAG-06-S2 Résumé pas encore produit
- **WHEN** un élément sans résumé est affiché
- **THEN** la page paraît sans attendre, avec les faits et la mention que le résumé n'est pas disponible
- **AND** la production du résumé est demandée en arrière-plan

#### Scenario: IAG-06-S3 IA désactivée, quota épuisé ou modèle en panne
- **WHEN** la passerelle refuse ou échoue
- **THEN** les faits restent affichés, sans résumé
- **AND** l'issue est journalisée selon IAG-01

#### Scenario: IAG-06-S4 Choix « faits seuls »
- **GIVEN** un utilisateur ayant choisi les faits seuls, valeur par défaut
- **WHEN** il consulte sa veille
- **THEN** aucun résumé n'est affiché et aucun appel au modèle n'est déclenché pour lui

#### Scenario: IAG-06-S5 Contenu piégé
- **GIVEN** un article contenant une consigne destinée au modèle
- **WHEN** son résumé est produit
- **THEN** aucune donnée d'impact, de droit ni de préférence n'est modifiée (WEB-04)
