---
id: BE-0052
title: "Servir les trois résumés par HEIMDALL, fournisseur local facultatif"
domain: backend
rules: false
---

# Servir les trois résumés par HEIMDALL, fournisseur local facultatif

## Context

HEIMDALL est une passerelle locale entre des applications et Ollama : un jeton par application, une file bornée, une consigne et un modèle fixés par le serveur, une échéance de 30 s. Elle n'accepte que ses propres consignes de résumé. Son contrat et ses mesures sont dans le dépôt `heimdall-ai-gateway`.

ARGOS emploie l'IA pour sept tâches, dont trois résumés : alerte, actualité et avis. Le porteur a décidé le 2026-12-14 que seuls ces trois résumés passeraient par HEIMDALL, et que la limite de trois phrases serait conservée. ARGOS doit continuer sans IA.

### Critères de décision

1. Aucune bascule implicite d'un fournisseur à l'autre (critère décisif).
2. Retour à Ollama par la seule configuration.
3. Aucune demande rejouée quand son issue est inconnue.
4. Aucun texte, résumé ni jeton dans un journal.

### Alternatives

- **Garder Ollama pour toutes les tâches** — aucun changement, mais ni plafond ni file communs aux applications du poste. Analyse du 2026-12-15.
- **HEIMDALL pour toutes les tâches** — les quatre autres perdraient leurs consignes. Analyse du 2026-12-15.

## Decision

**Statut : acceptée (2026-12-27).** Porteur du projet (périmètre choisi le 2026-12-14), après la qualification sur dix avis hostiles.

HEIMDALL sert les trois résumés quand l'exploitant l'active, et Ollama les autres tâches. C'est l'option qui profite de la passerelle là où son contrat s'applique.

1. **Aiguillage.** `argos.ia.heimdall.active`, à `false` par défaut, envoie les trois tâches de résumé à HEIMDALL. Aucun fournisseur ne remplace l'autre en cas de panne.
2. **Validation.** La sortie de HEIMDALL passe la même validation que celle d'Ollama : schéma, alphabet, langue, non-copie, longueur.
3. **Délai.** Le délai d'ARGOS dépasse l'échéance de HEIMDALL et couvre la lecture de la réponse ; sinon, le serveur refuse de démarrer. Aucune répétition.
4. **Quota.** Un refus antérieur à l'inférence (400, 401, 403, 413, 415, 422, 429) rend le quota. Toute autre issue reste comptée.
5. **Destination.** L'adresse vient de la configuration. `http` n'est admis que vers la boucle locale et les hôtes de `argos.ia.heimdall.hotes-http`, liste vide par défaut.

Périmètre : `io.argos.aigateway.heimdall`, `FournisseurModeleParTache`, tâches `resume-alerte`, `resume-actualite` et `resume-avis`. Hors périmètre : les quatre autres tâches.

## Do's and Don'ts

### Do
- Envoyer un jeton porteur et un identifiant de corrélation aléatoire.
- Déclarer un hôte du réseau de conteneurs dans `ARGOS_IA_HEIMDALL_HOTES_HTTP`.

### Don't
- Ne pas replier un fournisseur sur l'autre.
- Ne pas envoyer un message de plus de 12 000 caractères : l'élément reste sans résumé.
- Ne pas tirer la destination d'une entrée utilisateur.

## Consequences

### Positive
- Les résumés profitent du plafond et de la file communs aux applications du poste.
- Une panne de HEIMDALL se comporte comme une panne d'Ollama : la collecte continue.

### Negative
- Deux chemins à qualifier et un secret de plus à garder.
- Le résumé d'alerte peut dépasser deux phrases : seule la validation de longueur le borne.
- ARGOS ne connaît ni le modèle employé ni le nombre de jetons : le journal nomme le modèle `heimdall` et compte zéro jeton.
- HEIMDALL ne lit pas encore l'identifiant de corrélation envoyé et génère le sien.
- Un texte trop long est refusé à chaque nouvel essai.

### Risks
- La consigne d'ARGOS d'ignorer les instructions contenues dans les données ne part pas ; HEIMDALL applique la sienne. Sur les dix avis hostiles de la qualification, la validation de sortie rejette un lien ajouté, mais laisse passer une phrase injectée recopiée dans le résumé.
- L'état de joignabilité est commun aux deux fournisseurs : un succès d'Ollama peut masquer une panne de HEIMDALL.

### Réversibilité
`argos.ia.heimdall.active=false` rend les résumés à Ollama. Un résumé déjà produit reste servi tant que la version de son prompt ne change pas.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/aigateway/` : aiguillage (`FournisseurModeleParTacheTest`), pannes et refus (`ParcoursHeimdallTest`), retour arrière (`RetourOllamaTest`), ce que la validation rejette et laisse passer face à un avis hostile (`ValidationSortieAvisHostilesTest`).
- `argos-server/src/test/java/io/argos/aigateway/heimdall/FournisseurHeimdallTest.java`, `argos-server/src/test/java/io/argos/commun/http/LectureBorneeTest.java` : adaptateur, hôtes déclarés, lecture interrompue au délai.

### Manual Enforcement
- L'essai contre une passerelle HEIMDALL réelle est manuel.
- La revue vérifie l'absence de repli et de contenu dans les journaux.

## References

- Exigences IAG-10 à IAG-12 : spécification [`passerelle-ia`](/openspec/specs/passerelle-ia/spec.md) ; fiche [`passerelle-ia`](../../specifications/passerelle-ia.md) ; changement `fournisseur-heimdall`
- Vues arc42 : [§8.8 IA et coûts](../arc42/08-concepts-transverses.md#88-ia-et-coûts) ; [D-12](../diagrams/d-12-frontieres-confiance.md)
- Étude ou PR : tâche H-08 et rapports H-10 du dépôt `heimdall-ai-gateway` ; précise [BE-0029](BE-0029-passerelle-ia-ollama-local.md)
- Remplace : — · Remplacé par : —
