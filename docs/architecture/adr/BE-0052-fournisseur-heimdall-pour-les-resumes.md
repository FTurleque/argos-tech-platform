---
id: BE-0052
title: "Servir les trois résumés par HEIMDALL, fournisseur local facultatif"
domain: backend
rules: false
---

# Servir les trois résumés par HEIMDALL, fournisseur local facultatif

- **Statut** : Proposé
- **Date** : 2026-12-15
- **Décideurs** : porteur du projet (choix du périmètre du 2026-12-14) ; acceptation à venir
- **Remplace** : —
- **Remplacé par** : —
- **Précise** : [BE-0029](BE-0029-passerelle-ia-ollama-local.md) (le contrat du fournisseur reste indépendant du fournisseur, R-08)

## Context

- HEIMDALL est une passerelle locale entre des applications et Ollama : jeton porteur par application, file bornée, instruction et modèle fixés côté serveur, échéance totale de 30 s, erreurs normalisées. Son contrat (`POST /v1/summaries`, texte plus schéma de sortie facultatif) et ses mesures sont dans le dépôt `heimdall-ai-gateway`.
- Le porteur a décidé le 2026-12-14 que seules les trois tâches de résumé d'ARGOS (`resume-alerte`, `resume-actualite`, `resume-avis`) passent par HEIMDALL, que la limite de trois phrases est conservée et que les quatre autres tâches restent sur Ollama direct, leurs consignes n'étant pas acceptées par HEIMDALL.
- HEIMDALL applique ses consignes à la place de celles d'ARGOS : la limite de deux phrases et de 600 caractères de `resume-alerte` n'est pas garantie par le prompt ; la validation de sortie d'ARGOS reste appliquée à la réponse.
- Les applications ne doivent pas dépendre d'un service qui peut manquer : ARGOS fonctionne sans IA (ALR-05, COR-05, QS-10).

### Critères de décision

1. Retour à Ollama direct par la seule configuration.
2. Aucune bascule implicite : désactivé par défaut, aucun repli d'un fournisseur sur l'autre.
3. Aucune demande rejouée dont l'issue est inconnue ; quota rendu pour les seuls refus antérieurs à l'inférence.
4. Aucun texte, résumé ni jeton dans un journal ; destination configurée, jamais issue d'une entrée utilisateur.

### Alternatives

- **Rester sur Ollama direct pour toutes les tâches** — pas de plafond par application, pas de file commune aux applications du poste. Avantage : aucun changement. Étudiée à la proposition.
- **HEIMDALL pour toutes les tâches** — HEIMDALL n'accepte que ses propres consignes ; les quatre autres tâches perdraient les leurs. Étudiée à la proposition.

## Decision

**HEIMDALL sert les trois résumés, Ollama les autres tâches.** Avantages : bénéfices de la passerelle là où son contrat s'applique ; retour arrière par configuration. Inconvénients : deux chemins à qualifier ; consignes de `resume-alerte` non garanties ; un jeton de plus à garder.

1. Un fournisseur `aigateway.heimdall.FournisseurHeimdall` s'ajoute derrière `FournisseurModele`. `FournisseurModeleParTache` choisit pour chaque requête : les trois tâches de résumé vont à HEIMDALL quand `argos.ia.heimdall.active` vaut `true`, toutes les autres tâches vont à Ollama. La valeur par défaut est `false`.
2. L'adaptateur envoie le message de la tâche (`text`) et le schéma de sa sortie (`responseSchema`) avec un jeton porteur et un identifiant de corrélation aléatoire ; il resérialise `output` pour `ValidationSortie`.
3. Le délai dépasse l'échéance de HEIMDALL, faute de quoi ARGOS refuse de démarrer. Il borne la demande entière, lecture de la réponse comprise : un HEIMDALL qui se fige après ses en-têtes est abandonné à ce délai. Aucune répétition.
4. ARGOS refuse un jeton à caractères invisibles et une adresse `http` hors de la boucle locale et hors de `argos.ia.heimdall.hotes-http` (liste vide par défaut de noms de service sans point et de `host.docker.internal` : le clair ne sort ni de la machine ni du réseau de conteneurs interne ; `https` est admis ailleurs).
5. Les refus 400, 401, 403, 413, 415, 422 et 429 sont antérieurs à l'inférence : la passerelle rend le quota et répond « indisponible ». Toute autre issue (502, 503, 504, délai dépassé, réponse illisible) reste comptée.
6. Les quotas d'ARGOS (instance, espace, compte) restent appliqués avant l'appel ; HEIMDALL applique en plus son plafond par application.
7. Les variables `ARGOS_IA_HEIMDALL_ACTIVE`, `_URL`, `_JETON` (secret, sans valeur), `_DELAI` et `_HOTES_HTTP` (vide) figurent dans `compose.yaml` et `.env.example`. Face à un ARGOS en conteneur, l'adresse par défaut ne joint que la boucle locale du conteneur : `http://host.docker.internal:8085` et `http://heimdall:8085` sont joignables d'après les rapports H-10 du dépôt HEIMDALL, à déclarer dans `_HOTES_HTTP` (changement `heimdall-reseau-interne`).

Périmètre : `argos-server/src/main/java/io/argos/aigateway/heimdall/` et `FournisseurModeleParTache`, tâches `resume-alerte`, `resume-actualite`, `resume-avis`. Hors périmètre : les quatre autres tâches, qui restent sur Ollama direct.

## Do's and Don'ts

### Do
- Laisser `argos.ia.heimdall.active` à `false` par défaut.
- Router les trois tâches de résumé vers HEIMDALL et toutes les autres vers Ollama quand `argos.ia.heimdall.active` vaut `true`.
- Appliquer la validation de sortie d'ARGOS (schéma, alphabet, langue, non-copie, longueur) à la réponse de HEIMDALL.
- Envoyer un jeton porteur et un identifiant de corrélation aléatoire.
- Faire dépasser l'échéance de HEIMDALL par le délai d'ARGOS, qui borne la lecture de la réponse comprise.
- Rendre le quota pour les refus 400, 401, 403, 413, 415, 422 et 429 et répondre « indisponible ».
- Compter toute autre issue (502, 503, 504, délai dépassé, réponse illisible).
- Déclarer les hôtes `http` du réseau interne dans `argos.ia.heimdall.hotes-http`.

### Don't
- Ne pas basculer implicitement d'un fournisseur à l'autre ni replier l'un sur l'autre.
- Ne pas rejouer une demande dont l'issue est inconnue.
- Ne pas écrire de texte, de résumé ni de jeton dans un journal.
- Ne pas accepter un jeton à caractères invisibles ni une adresse `http` hors de la boucle locale et de `hotes-http`.
- Ne pas tirer la destination d'une entrée utilisateur.
- Ne pas envoyer à HEIMDALL un message de plus de 12 000 caractères ; l'élément reste sans résumé.
- Ne pas envoyer à HEIMDALL les quatre autres tâches.

## Consequences

### Positive
- Retour à Ollama par `argos.ia.heimdall.active=false`, sans autre changement.
- Une panne de HEIMDALL laisse la collecte continuer sans résumé, comme une panne d'Ollama.
- Le contrat du fournisseur gagne la tâche de la requête, qui sert aussi à nommer le fournisseur dans le journal des appels.

### Negative
- Les résumés d'alerte peuvent dépasser deux phrases ou 600 caractères ; seule la borne de caractères de la validation de sortie les arrête.
- Le modèle effectif n'est pas connu d'ARGOS : le journal des appels le nomme `heimdall`.
- Les jetons d'entrée et de sortie ne sont pas rendus par HEIMDALL : ils sont tracés à zéro.
- Le jeton porteur est un secret d'exploitation de plus.
- Un message de plus de 12 000 caractères (titre et texte d'une actualité ou d'un avis, chacun jusqu'à 8 000 caractères) n'est pas envoyé : l'élément reste sans résumé, le quota est rendu, et la demande suivante, après le délai de nouvel essai, aboutit au même refus.
- L'en-tête de corrélation est envoyé ; la version de HEIMDALL qualifiée ne le lit pas encore et génère son propre `requestId`.

### Risks
- Les consignes d'ARGOS, dont la règle d'ignorer toute instruction contenue dans les données, ne partent pas : HEIMDALL applique la sienne. Réduction : la validation de sortie (schéma, alphabet, langue, non-copie, longueur) borne le risque. Qualification sur un corpus d'avis hostile à faire avant l'acceptation de l'ADR.
- L'état de joignabilité de la passerelle est unique pour les deux fournisseurs : un refus avant inférence ne le change pas, mais un succès d'Ollama peut masquer une panne de HEIMDALL.
- Un résumé produit par HEIMDALL est conservé avec le modèle `heimdall` et sert tant que la version du prompt ne change pas, y compris après un retour à Ollama.

### Réversibilité
Retour à Ollama direct par `argos.ia.heimdall.active=false`, sans autre changement.

## Compliance and Enforcement

### Automated Enforcement
- Fournisseur, aiguillage et parcours : `argos-server/src/test/java/io/argos/aigateway/heimdall/FournisseurHeimdallTest.java`, `argos-server/src/test/java/io/argos/aigateway/FournisseurModeleParTacheTest.java`, `argos-server/src/test/java/io/argos/aigateway/ParcoursHeimdallTest.java` (panne et refus, T05).
- Retour arrière : `argos-server/src/test/java/io/argos/aigateway/RetourOllamaTest.java` (T10).
- Hôtes déclarés et lecture interrompue au délai : `argos-server/src/test/java/io/argos/commun/http/LectureBorneeTest.java`, `FournisseurHeimdallTest` et `argos-server/src/test/java/io/argos/aigateway/ollama/FournisseurOllamaTest.java`.
- Ce que la validation de sortie laisse passer face à des avis hostiles : `argos-server/src/test/java/io/argos/aigateway/ValidationSortieAvisHostilesTest.java`.
- Aucune règle Archgate ni ArchUnit propre à ce choix.

### Manual Enforcement
- L'essai de compatibilité avec la passerelle HEIMDALL réelle sur `127.0.0.1` et son faux moteur est un essai manuel.
- La qualification sur un corpus d'avis hostile précède l'acceptation de l'ADR.
- La revue vérifie qu'aucun texte, résumé ni jeton n'entre dans un journal et qu'aucun repli implicite d'un fournisseur sur l'autre n'existe.

## References

- Exigences : IAG-10 à IAG-12 ([`passerelle-ia`](../../specifications/passerelle-ia.md)), changement [`fournisseur-heimdall`](/openspec/changes/fournisseur-heimdall/proposal.md)
- Scénarios qualité : QS-10
- Diagrammes : D-12 ([frontières de confiance](../diagrams/d-12-frontieres-confiance.md))
- Tickets/PR : tâche H-08 du dépôt HEIMDALL
- Fichiers source : `argos-server/src/main/java/io/argos/aigateway/heimdall/`, `argos-server/src/main/java/io/argos/aigateway/FournisseurModeleParTache.java`
- Précise : [BE-0029](BE-0029-passerelle-ia-ollama-local.md)
