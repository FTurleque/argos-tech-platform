# Conception : corriger ART-07-S3 : le résumé d'une opportunité n'est pas produit par l'IA

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il réécrit le texte de ART-07 dans la spec `profil-artiste`.

## Contexte technique

ART-07-S3 attend un résumé « marqué comme produit par l'IA lorsqu'il l'est ». Ce résumé est un gabarit rempli depuis le texte officiel, sans appel à un modèle : le cas décrit ne peut pas se produire.

## Exigences couvertes

| Exigence | Fait du code | Preuve |
|---|---|---|
| ART-07-S3 | le résumé est un gabarit sans IA, suivi d'une mention fixe | `argos-server/src/main/java/io/argos/impact/ResumeOpportunite.java` (`depuis`, `MENTION`) |

## Vues du changement

Non applicable : aucune partie, aucun flux, aucun état ni aucune donnée ne change. Les vues durables de la capacité restent celles de sa fiche.

## Objectifs et non-objectifs

- Objectif : que ART-07 ne contredise plus les exigences voisines ni le code.
- Non-objectif : modifier le code, ou traiter les autres constats de la revue pour cette capacité.

## Composants impactés, responsabilités et frontières

Sans objet : aucun comportement exécutable ne change.

## Modèle de domaine et invariants

Sans objet : aucun comportement exécutable ne change.

## Traitements et interactions

Sans objet : aucun comportement exécutable ne change.

## Règles de décision

Sans objet : aucun comportement exécutable ne change.

## Acteurs et cas d'utilisation

Sans objet : aucun comportement exécutable ne change.

## États et transitions

Sans objet : aucun comportement exécutable ne change.

## Contrats d'interface

Sans objet : aucun comportement exécutable ne change.

## Persistance et intégrité

Sans objet : aucun comportement exécutable ne change.

## Transactions, concurrence et idempotence

Sans objet : aucun comportement exécutable ne change.

## Sécurité et isolation

Sans objet : aucun comportement exécutable ne change.

## Gestion des erreurs et reprise

Sans objet : aucun comportement exécutable ne change.

## Observabilité

Sans objet : aucun comportement exécutable ne change.

## Performance et stratégie de mesure

Sans objet : aucun comportement exécutable ne change.

## Compatibilité, migration et retour arrière

Sans objet : aucun comportement exécutable ne change.

## Déploiement et systèmes externes

Sans objet : aucun comportement exécutable ne change.

## Recherche dans l'existant

Les faits cités dans « Exigences couvertes » sont lus dans le code du dépôt.

## Décisions, alternatives et compromis

### D1 — Le texte suit l'exigence la plus récente et le code

- **Décision** : Le texte le plus récent et le code l'emportent (porteur du projet, 2026-12-24, règle des contradictions).
- **Alternative écartée** : changer le code pour suivre l'ancien texte — le comportement livré est celui que les exigences voisines décrivent.
- **Compromis** : aucun.

## Risques

Aucun : le comportement livré ne change pas.

## Écarts code / tests / specs / documentation

Aucun après ce changement pour ART-07. La vue garde un champ facultatif `mentionIa` que le serveur n'envoie pas : code sans effet, consigné dans la fiche.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ART-07 | relecture | `openspec validate corriger-resume-d-opportunite-du-profil-artiste --strict` ; faits de « Exigences couvertes » | réussi |
| ART-07-S3 | vue de l'IHM | `argos-ui/tests/vues/profil-artiste.spec.ts`, « opportunité de l’adresse » : opportunité mise en avant, résumé terminé par la mention, sans marque de l'IA | réussi |
| ART-07-S3 | unité et intégration (API) | `StrategieDisciplineTerritoireTest#art06LeGabaritDeResumeNeSePrononcePasSurLEligibilite` ; `ProfilArtisteTest#art03RapprochementParDisciplineTerritoireEtDateLimite` : mention du résumé servi | réussi |

## Documentation durable impactée

- `docs/specifications/profil-artiste.md` : en-tête, règle ART-07, critères d'acceptation, écarts, traçabilité.
- `docs/specifications/README.md` : registre, à l'archivage.

## Questions ouvertes

Aucune.
