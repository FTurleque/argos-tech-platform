---
id: BE-0029
title: "Servir la passerelle IA par un modèle local Ollama"
domain: backend
rules: false
---

# Servir la passerelle IA par un modèle local Ollama

- **Statut** : Accepté
- **Date** : 2026-11-18 (acceptation ; proposition du 2026-11-16)
- **Décideurs** : porteur du projet (acceptation du 2026-11-18)
- **Remplace** : [ADR-0004](archive/0004-ai-gateway-claude.md)
- **Remplacé par** : —

## Context

- Argos est un produit ouvert porté à titre personnel ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md), Accepté) et hébergé sur le Synology du porteur ([GEN-0026](GEN-0026-hebergement-synology.md), Accepté) : tout budget d'API est personnel.
- Le porteur a tranché le 2026-11-16 (changement [`encadrer-appels-ia`](/openspec/changes/archive/2026-11-17-encadrer-appels-ia/proposal.md)) : coût nul avec le fournisseur local Ollama (MIT) et un plafond de charge de 1 000 appels par jour pour l'instance (Q-1) ; 100 appels par jour et par espace (Q-2) ; modèle par défaut `qwen2.5:1.5b` (Apache-2.0), remplaçable par tâche (Q-3) ; seules les données publiques et internes sortent vers le modèle, jamais de secrets, de jetons ni de données personnelles (Q-4).
- [GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md) (double licence) impose des composants gratuits sous licence permissive.
- La passerelle elle-même (point d'appel unique, prompts versionnés, classes de données, quotas, validation des sorties, traçabilité) est celle que décrit l'[ADR-0004](archive/0004-ai-gateway-claude.md) archivé ; cette décision fixe le fournisseur.

### Critères de décision

1. Coût d'exploitation nul et aucune clé d'API à gérer.
2. Licences permissives seulement ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)).
3. Aucune donnée ne quitte l'infrastructure du porteur (R-01, QS-02).
4. Fonctionnement intégral d'Argos sans IA (ALR-05, COR-05, QS-10).
5. Tests automatisés sans modèle réel ni requête réseau externe.

### Alternatives

- **Claude par l'API Anthropic** ([ADR-0004](archive/0004-ai-gateway-claude.md)) — coût à l'usage sur un budget personnel ; clé d'API à protéger et à faire tourner ; données envoyées à un tiers ; dépendance réseau. Avantages : qualité de résumé et d'extraction élevée, sorties structurées fiables, aucune charge sur le NAS. Étudiée à la proposition du 2026-11-16.
- **Aucune IA** — perte des résumés et des suggestions ; reste le mode dégradé obligatoire de toute façon. Avantages : aucune charge ni aucun risque de fuite. Étudiée à la proposition du 2026-11-16.

## Decision

**Un modèle local servi par Ollama alimente la passerelle IA.** Avantages : gratuit (Ollama sous MIT, modèles Qwen 2.5 sous Apache-2.0), données traitées sur le NAS, API HTTP locale simple (`POST /api/chat`) avec sortie JSON contrainte par un schéma, facile à simuler dans les tests. Inconvénients : qualité nettement inférieure des petits modèles (résumés plus plats, consignes parfois ignorées, sorties hors schéma plus fréquentes) ; charge mémoire et processeur sur le DS1522+ (processeur AMD Ryzen R1600 à deux cœurs, sans GPU ; mémoire partagée avec PostgreSQL, Keycloak et Argos) ; latence de plusieurs secondes à quelques dizaines de secondes par appel ; modèles de plusieurs gigaoctets à télécharger et à stocker.

1. La passerelle `ai-gateway` appelle un serveur Ollama local (`argos.ia.ollama.url`, par défaut `http://localhost:11434`, variable `ARGOS_OLLAMA_URL`) avec le modèle `qwen2.5:1.5b` par défaut, remplaçable par tâche (`argos.ia.modeles.<tâche>`).
2. Le service Ollama est facultatif : il figure dans `compose.yaml` sous le profil `ia`, désactivé par défaut.
3. Le plafond journalier de l'instance et le quota journalier par espace tiennent lieu de plafond de dépense ; le coût tracé de chaque appel est nul.
4. Le contrat interne de la passerelle reste indépendant du fournisseur (R-08) : un fournisseur distant ne demanderait qu'un autre adaptateur.
5. La borne mémoire par défaut du service `ollama` est de 2560 Mio (`ARGOS_OLLAMA_MEM_LIMIT`, `compose.yaml`).

Périmètre : module `ai-gateway` et service `ollama` de `compose.yaml`.

## Do's and Don'ts

### Do
- Appeler le modèle par `argos.ia.ollama.url` avec `qwen2.5:1.5b` par défaut ; surcharger le modèle par tâche avec `argos.ia.modeles.<tâche>`.
- Garder le service `ollama` sous le profil `ia`, désactivé par défaut.
- Refuser une demande comme indisponible quand Ollama n'est pas joignable, et poursuivre en mode déterministe.
- Tracer un coût nul pour chaque appel.
- Garder le contrat de la passerelle indépendant du fournisseur (R-08).
- Afficher la mention « produit par l'IA, à vérifier » et valider la sortie par schéma.
- Garder les appels IA hors du chemin critique (alertes : 10 s d'attente au plus ; résumé de veille à la demande).
- Mesurer un changement de modèle sur le même jeu de référence, avec des prompts versionnés.

### Don't
- Ne pas envoyer au modèle de secrets, de jetons ni de données personnelles ; seules les données publiques et internes sortent.
- Ne pas faire dépendre une fonction d'Argos de la disponibilité de l'IA.
- Ne pas introduire de fournisseur payant ni de clé d'API.
- Ne pas traiter plus d'une requête à la fois (`OLLAMA_NUM_PARALLEL=1`).
- Ne pas utiliser en test un modèle réel ni une requête réseau externe.

## Consequences

### Positive
- Aucun coût ni aucune clé d'API ; aucune donnée envoyée hors du NAS.
- Tests reproductibles avec l'API Ollama simulée par un serveur HTTP local.
- L'IA reste facultative : sans Ollama joignable, chaque demande est refusée comme indisponible et Argos poursuit en mode déterministe.
- Le choix du modèle par tâche est paramétrable, sans changement de code.

### Negative
- Résumés de qualité moindre : la mention « produit par l'IA, à vérifier » et la validation par schéma sont essentielles.
- Environ 2 Gio de mémoire occupés pendant qu'un modèle de 1,5 milliard de paramètres est chargé (borne `ARGOS_OLLAMA_MEM_LIMIT`, 2560 Mio par défaut) ; un modèle plus gros dépasse vite la mémoire du NAS de base.
- Appels lents : jamais sur le chemin critique.
- Une seule requête traitée à la fois (`OLLAMA_NUM_PARALLEL=1`) : les appels simultanés s'attendent.

### Risks
- Mémoire et latence de `qwen2.5:1.5b` sur le DS1522+ non mesurées : mesure à réaliser sur un jeu de référence d'avis et d'actualités.
- Qualité des résumés non évaluée : évaluation humaine à réaliser sur ce jeu.

## Compliance and Enforcement

### Automated Enforcement
- Tests de la passerelle avec l'API Ollama simulée : `argos-server/src/test/java/io/argos/aigateway/PasserelleIaTest.java` et `argos-server/src/test/java/io/argos/chain/ParcoursIaTest.java`.
- Tests du fournisseur Ollama : `argos-server/src/test/java/io/argos/aigateway/ollama/FournisseurOllamaTest.java`.
- Aucune règle Archgate ni ArchUnit propre à ce choix.

### Manual Enforcement
- La revue vérifie que le contrat de la passerelle reste indépendant du fournisseur et qu'aucune donnée hors classe publique ou interne n'est transmise.
- La mesure sur le DS1522+ de la mémoire et de la latence de `qwen2.5:1.5b`, et l'évaluation humaine de la qualité des résumés, sont à réaliser.

## References

- Exigences : IAG-01 à IAG-05 ([fiche `passerelle-ia`](../../specifications/passerelle-ia.md))
- Scénarios qualité : QS-02, QS-08, QS-09 (refus des secrets en entrée, IAG-02 ; le masquage des jetons dans les journaux relève d'[ADR-0036](archive/0036-pile-observabilite-serveur.md)), QS-10, QS-15
- Diagrammes : DC-1 du changement `encadrer-appels-ia` ; DF-IAG-1
- Fichiers source : `argos-server/src/main/java/io/argos/aigateway/`, `compose.yaml` (service `ollama`)
- Remplace : [ADR-0004](archive/0004-ai-gateway-claude.md)
