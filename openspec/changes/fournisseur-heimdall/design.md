# Conception : fournisseur HEIMDALL

## Décisions

- **D1 Aiguillage** : `FournisseurModeleParTache` (`@Alternative @Priority(1)`) est le `FournisseurModele` que `PasserelleIa` reçoit ; il lit `argos.ia.heimdall.active` à chaque requête et choisit entre `FournisseurHeimdall` (trois tâches de résumé) et `FournisseurOllama`. Aucun repli.
- **D2 Quota** : un refus de HEIMDALL antérieur à l'inférence lève `RefusAvantInference` ; `PasserelleIa.nonTransmis` le traite comme une connexion refusée et rend la réservation. Toute autre issue (502, 503, 504, délai, réponse illisible) reste comptée.
- **D3 Délai** : `argos.ia.heimdall.delai` (`PT40S`) doit dépasser l'échéance totale de HEIMDALL (30 s), sans quoi ARGOS ne démarre pas : un délai plus court abandonnerait des travaux que HEIMDALL mène encore.
- **D4 Aucune répétition** : une seule émission par demande ; le client Java ne rejoue pas un `POST`.
- **D5 Message trop long** : au-delà de 12 000 caractères (contrat HEIMDALL), la demande est refusée avant envoi comme refus antérieur à l'inférence.
- **D6 Modèle tracé** : `heimdall`, HEIMDALL ne révélant pas le sien ; jetons et coût à zéro.

## Diagramme

### DC-1 — Choix du fournisseur et sort du quota

```mermaid
flowchart TD
    A[PasserelleIa : demande validée, quota réservé] --> B{HEIMDALL actif et tâche de résumé ?}
    B -- non --> C[FournisseurOllama]
    B -- oui --> D[FournisseurHeimdall : une seule émission]
    D -- 200 avec output --> E[ValidationSortie]
    D -- 400 401 403 413 415 422 429 --> F[Absence, quota rendu]
    D -- connexion refusée --> F
    D -- 502 503 504 délai réponse illisible --> G[Absence, quota compté]
    C --> E
```

Le même schéma de sortie valide la réponse, quel que soit le fournisseur ; une absence laisse la collecte continuer sans résumé.
