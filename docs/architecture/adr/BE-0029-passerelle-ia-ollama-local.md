---
id: BE-0029
title: "Servir la passerelle IA par un modèle local Ollama"
domain: backend
rules: false
---

# Servir la passerelle IA par un modèle local Ollama

## Context

La passerelle IA d'ARGOS est le point d'appel unique d'un modèle : prompts versionnés, classes de données, quotas, validation des sorties, traçabilité. Il lui faut un fournisseur. ARGOS est porté à titre personnel ([GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md)) et hébergé sur un NAS sans GPU ([GEN-0026](GEN-0026-hebergement-synology.md)) : tout budget d'API serait personnel.

Le porteur a fixé le 2026-11-16 un coût nul, 1 000 appels par jour pour l'instance, 100 par espace, et la règle que seules des données publiques ou internes atteignent le modèle.

### Critères de décision

1. Aucune donnée ne quitte l'infrastructure du porteur (critère décisif).
2. Coût nul et aucune clé d'API.
3. Licences permissives.
4. ARGOS fonctionne entièrement sans IA.
5. Tests sans modèle réel.

### Alternatives

- **Claude par l'API Anthropic** — meilleure qualité et aucune charge sur le NAS, mais coût à l'usage, clé à protéger et données envoyées à un tiers. Étudiée à l'époque ([ADR-0004](../../project/history/adr/0004-ai-gateway-claude.md)).
- **Aucune IA** — ni charge ni fuite possibles, mais ni résumés ni suggestions. Étudiée à l'époque (2026-11-16) ; c'est le mode dégradé.

## Decision

**Statut : acceptée (2026-11-18).** Porteur du projet.

Un modèle local servi par Ollama (MIT) alimente la passerelle, seule option qui donne une IA sans coût ni donnée sortante.

1. **Modèle.** `qwen2.5:1.5b` (Apache-2.0) par défaut, remplaçable par tâche dans la configuration.
2. **Service facultatif.** Ollama figure dans `compose.yaml` sous le profil `ia`, désactivé par défaut. Injoignable, il rend une demande « indisponible » et ARGOS continue en mode déterministe.
3. **Plafonds.** Les quotas journaliers de l'instance et de l'espace tiennent lieu de plafond de dépense ; le coût tracé est nul.
4. **Contrat indépendant.** La passerelle ne connaît pas le fournisseur : en changer demande un adaptateur, pas une refonte.
5. **Ressources.** Le service est borné à 2560 Mio par défaut et traite une requête à la fois.
6. **Données.** Aucun secret, jeton ni donnée personnelle n'atteint le modèle.

Périmètre : module `ai-gateway` et service `ollama`. Hors périmètre : la passerelle HEIMDALL ([BE-0052](BE-0052-fournisseur-heimdall-pour-les-resumes.md), proposée).

## Do's and Don'ts

### Do
- Afficher « produit par l'IA, à vérifier » et valider chaque sortie par un schéma.
- Garder l'IA hors du chemin critique : une alerte l'attend 10 s au plus.
- Comparer deux modèles sur le même jeu de référence.

### Don't
- Ne pas faire dépendre une fonction d'ARGOS de la disponibilité de l'IA.
- Ne pas ajouter de fournisseur payant ni de clé d'API.
- Ne pas employer de modèle réel dans un test automatisé.

## Consequences

### Positive
- Aucun coût, aucune clé, aucune donnée hors du NAS.
- Tests reproductibles, avec l'API d'Ollama simulée.

### Negative
- Un petit modèle résume moins bien, ignore parfois une consigne et sort plus souvent du schéma.
- Environ 2 Gio de mémoire occupés pendant qu'un modèle est chargé.
- Un appel dure de quelques secondes à quelques dizaines de secondes, et les appels simultanés s'attendent.

### Risks
- La mémoire et la latence sur le DS1522+ ne sont pas mesurées, et la qualité des résumés n'est pas évaluée. Une qualité jugée insuffisante sur le jeu de référence rouvre le choix du modèle.

### Réversibilité
Changer de modèle est un réglage. Changer de fournisseur demande un adaptateur derrière `FournisseurModele`. Un fournisseur distant demanderait un nouvel ADR, puisque les données sortiraient.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/aigateway/PasserelleIaTest.java`, `argos-server/src/test/java/io/argos/chain/ParcoursIaTest.java` : passerelle et parcours, API d'Ollama simulée.
- `argos-server/src/test/java/io/argos/aigateway/ollama/FournisseurOllamaTest.java` : adaptateur.

### Manual Enforcement
- La revue vérifie que le contrat reste indépendant du fournisseur et qu'aucune donnée confidentielle n'est transmise.
- Reste à faire : mesure sur le NAS et évaluation humaine des résumés.

## References

- Changement OpenSpec : [`encadrer-appels-ia`](/openspec/changes/archive/2026-11-17-encadrer-appels-ia/proposal.md) ; exigences IAG-01 à IAG-05 ([`passerelle-ia`](../../specifications/passerelle-ia.md))
- Vues arc42 : [§8.8 IA et coûts](../arc42/08-concepts-transverses.md#88-ia-et-coûts)
- Étude ou PR : —
- Remplace : [ADR-0004](../../project/history/adr/0004-ai-gateway-claude.md) · Remplacé par : —
