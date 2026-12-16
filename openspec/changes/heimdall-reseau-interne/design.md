# Conception : joindre HEIMDALL depuis un conteneur et borner la lecture

## Décisions

- **D1 Hôtes en clair déclarés** : `argos.ia.heimdall.hotes-http` est une liste, vide par défaut. Un hôte déclaré est un libellé de service (`[a-z0-9-]`, 63 caractères au plus, sans point) ou `host.docker.internal` : un nom sans point ne peut pas désigner un site public, et l'alias de l'hôte reste sur la machine. Adresses IP, noms pointés, jokers, schémas et ports refusent le démarrage. La boucle locale reste admise sans déclaration ; `https` n'est pas concerné.
- **D2 Validation au démarrage seulement** : désactivé, HEIMDALL ne vérifie rien, déclaration comprise (IAG-10-S3).
- **D3 Lecture bornée en durée** : `LectureBornee.octets(flux, tailleMax, echeance)` programme la fermeture du flux à l'échéance sur un fil démon unique ; la lecture bloquée échoue, `LectureTropLongue` est levée. L'échéance de lecture est le reste du délai de la demande après la réception des en-têtes : le délai borne la demande entière.
- **D4 Issue ordinaire** : `LectureTropLongue` est une `IOException` ordinaire, non un refus antérieur à l'inférence : le fournisseur a pu commencer, le quota reste compté, aucune répétition.
- **D5 Caractérisation de la validation** : `ValidationSortieAvisHostilesTest` constate la phrase injectée sans la durcir et vérifie le rejet des liens absents des entrées (IAG-15, décision Q-1).

## Diagramme

### DC-1 — Lecture de la réponse sous le délai de la demande

```mermaid
flowchart TD
    A[Fournisseur : demande envoyée, délai de la demande] --> B{En-têtes reçus avant le délai ?}
    B -- non --> C[HttpTimeoutException]
    B -- oui --> D[Lecture du corps sous le reste du délai]
    D -- corps complet et sous la taille maximale --> E[Réponse lue]
    D -- au-delà de la taille maximale --> F[ReponseTropVolumineuse]
    D -- échéance atteinte, flux fermé --> G[LectureTropLongue]
```

Les trois échecs sont des `IOException` ordinaires : la passerelle traduit chacune en « indisponible », quota compté.
