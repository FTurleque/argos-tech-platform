---
id: ADR-0052
title: "Servir les trois résumés par HEIMDALL, fournisseur local facultatif"
domain: architecture
rules: false
---

# ADR-0052 — Servir les trois résumés par HEIMDALL, fournisseur local facultatif

- **Statut** : Proposé
- **Date** : 2026-12-15
- **Décideurs** : porteur du projet (choix du périmètre du 2026-12-14) ; acceptation à venir
- **Remplace** : —
- **Remplacé par** : —
- **Précise** : [ADR-0029](0029-passerelle-ia-ollama-local.md) (le contrat du fournisseur reste indépendant du fournisseur, R-08)

## Contexte

- HEIMDALL est une passerelle locale entre des applications et Ollama : jeton porteur par application, file bornée, instruction et modèle fixés côté serveur, échéance totale de 30 s, erreurs normalisées. Son contrat (`POST /v1/summaries`, texte plus schéma de sortie facultatif) et ses mesures sont dans le dépôt `heimdall-ai-gateway`.
- Le porteur a décidé le 2026-12-14 que seules les trois tâches de résumé d'ARGOS (`resume-alerte`, `resume-actualite`, `resume-avis`) passent par HEIMDALL, que la limite de trois phrases est conservée et que les quatre autres tâches restent sur Ollama direct, leurs consignes n'étant pas acceptées par HEIMDALL.
- HEIMDALL remplace les consignes d'ARGOS par la sienne : la limite de deux phrases et de 600 caractères de `resume-alerte` n'est plus garantie par le prompt ; la validation de sortie d'ARGOS reste appliquée à la réponse.
- Les applications ne doivent pas dépendre d'un service qui peut manquer : ARGOS fonctionne sans IA (ALR-05, COR-05, QS-10).

## Critères de décision

1. Retour à Ollama direct par la seule configuration.
2. Aucune bascule implicite : désactivé par défaut, aucun repli d'un fournisseur sur l'autre.
3. Aucune demande rejouée dont l'issue est inconnue ; quota rendu pour les seuls refus antérieurs à l'inférence.
4. Aucun texte, résumé ni jeton dans un journal ; destination configurée, jamais issue d'une entrée utilisateur.

## Options considérées

### Option A — Rester sur Ollama direct pour toutes les tâches

- avantages : aucun changement ;
- inconvénients : pas de plafond par application, pas de file commune aux applications du poste.

### Option B — HEIMDALL pour les trois résumés, Ollama pour les autres tâches

- avantages : bénéfices de la passerelle là où son contrat s'applique ; retour arrière par configuration ;
- inconvénients : deux chemins à qualifier ; consignes de `resume-alerte` non garanties ; un jeton de plus à garder.

### Option C — HEIMDALL pour toutes les tâches

- inconvénients : HEIMDALL n'accepte que ses propres consignes ; les quatre autres tâches perdraient les leurs.

## Décision

**Option B retenue.** Un fournisseur `aigateway.heimdall.FournisseurHeimdall` s'ajoute derrière `FournisseurModele`. `FournisseurModeleParTache` choisit pour chaque requête : les trois tâches de résumé vont à HEIMDALL quand `argos.ia.heimdall.active` vaut `true`, toutes les autres tâches vont à Ollama. La valeur par défaut est `false`.

L'adaptateur envoie le message de la tâche (`text`) et le schéma de sa sortie (`responseSchema`) avec un jeton porteur et un identifiant de corrélation aléatoire ; il resérialise `output` pour `ValidationSortie`. Le délai dépasse l'échéance de HEIMDALL, faute de quoi ARGOS refuse de démarrer ; il refuse aussi un jeton à caractères invisibles et une adresse `http` hors de la boucle locale et hors de `argos.ia.heimdall.hotes-http` (liste vide par défaut de noms de service sans point et de `host.docker.internal` : le clair ne sort ni de la machine ni du réseau de conteneurs interne, `https` est admis ailleurs). Le délai borne la demande entière, lecture de la réponse comprise : un HEIMDALL qui se fige après ses en-têtes est abandonné à ce délai. Aucune répétition. Les refus 400, 401, 403, 413, 415, 422 et 429 sont antérieurs à l'inférence : la passerelle rend le quota et répond « indisponible » ; toute autre issue (502, 503, 504, délai dépassé, réponse illisible) reste comptée.

## Conséquences positives

- retour à Ollama par `argos.ia.heimdall.active=false`, sans autre changement ;
- une panne de HEIMDALL laisse la collecte continuer sans résumé, comme une panne d'Ollama ;
- le contrat du fournisseur gagne la tâche de la requête, qui sert aussi à nommer le fournisseur dans le journal des appels.

## Conséquences négatives

- les résumés d'alerte peuvent dépasser deux phrases ou 600 caractères ; seule la borne de caractères de la validation de sortie les arrête ;
- le modèle effectif n'est pas connu d'ARGOS : le journal des appels le nomme `heimdall` ;
- les jetons d'entrée et de sortie ne sont pas rendus par HEIMDALL : ils sont tracés à zéro ;
- le jeton porteur est un secret d'exploitation de plus ;
- les consignes d'ARGOS, dont la règle d'ignorer toute instruction contenue dans les données, ne partent pas : HEIMDALL applique la sienne, à qualifier sur un corpus d'avis hostile avant l'acceptation de l'ADR ; la validation de sortie (schéma, alphabet, langue, non-copie, longueur) borne le risque ;
- un message de plus de 12 000 caractères (titre et texte d'une actualité ou d'un avis, chacun jusqu'à 8 000 caractères) n'est pas envoyé : l'élément reste sans résumé, le quota est rendu, et la demande suivante, après le délai de nouvel essai, aboutit au même refus ;
- l'état de joignabilité de la passerelle est unique pour les deux fournisseurs : un refus avant inférence ne le change pas, mais un succès d'Ollama peut masquer une panne de HEIMDALL ;
- un résumé produit par HEIMDALL est conservé avec le modèle `heimdall` et sert tant que la version du prompt ne change pas, y compris après un retour à Ollama.

## Conséquences neutres / compromis

- les quotas d'ARGOS (instance, espace, compte) restent appliqués avant l'appel ; HEIMDALL applique en plus son plafond par application ;
- l'en-tête de corrélation est envoyé ; la version de HEIMDALL qualifiée ne le lit pas encore et génère son propre `requestId` ;
- les variables `ARGOS_IA_HEIMDALL_ACTIVE`, `_URL`, `_JETON` (secret, sans valeur), `_DELAI` et `_HOTES_HTTP` (vide) figurent dans `compose.yaml` et `.env.example` ; face à un ARGOS en conteneur, l'adresse par défaut ne joint que la boucle locale du conteneur : `http://host.docker.internal:8085` et `http://heimdall:8085` sont joignables d'après les rapports H-10 du dépôt HEIMDALL, à déclarer dans `_HOTES_HTTP` (changement `heimdall-reseau-interne`).

## Méthode de validation

- tests `FournisseurHeimdallTest`, `FournisseurModeleParTacheTest`, `ParcoursHeimdallTest` (panne et refus, T05) et `RetourOllamaTest` (retour arrière, T10) ;
- essai de compatibilité avec la passerelle HEIMDALL réelle sur `127.0.0.1` et son faux moteur ;
- tests `LectureBorneeTest`, `FournisseurHeimdallTest` et `FournisseurOllamaTest` (hôtes déclarés, lecture interrompue au délai) et `ValidationSortieAvisHostilesTest` (ce que la validation laisse passer).

## Traçabilité

- **Exigences** : IAG-10 à IAG-12 ([`passerelle-ia`](../../specifications/passerelle-ia.md)), changement [`fournisseur-heimdall`](/openspec/changes/fournisseur-heimdall/proposal.md)
- **Scénarios qualité** : QS-10
- **Diagrammes** : D-12 ([frontières de confiance](../diagrams/d-12-frontieres-confiance.md))
- **Tickets/PR** : tâche H-08 du dépôt HEIMDALL
- **Fichiers source** : `argos-server/src/main/java/io/argos/aigateway/heimdall/`, `argos-server/src/main/java/io/argos/aigateway/FournisseurModeleParTache.java`
