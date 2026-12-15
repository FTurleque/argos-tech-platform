# Proposition : joindre HEIMDALL depuis un conteneur et borner la lecture de sa réponse

## Why — Pourquoi

[EXISTANT — dépôt HEIMDALL, rapports de qualification H-10, 2026-12-15] La qualification de la passerelle HEIMDALL sous Windows et sous Compose établit deux écarts côté ARGOS. Un ARGOS dans un conteneur joint HEIMDALL par `http://host.docker.internal:8085` (passerelle sur la boucle locale de l'hôte) ou par `http://heimdall:8085` (réseau Compose interne), mais `FournisseurHeimdall` n'admet `http` que vers `127.0.0.1`, `localhost` et `[::1]` : il refuse de démarrer. Et le délai d'une requête `java.net.http` ne couvre que l'attente des en-têtes : un serveur qui répond puis se fige bloque la lecture du corps sans fin, pour `FournisseurHeimdall` comme pour `FournisseurOllama` (essai JDK 21 du dépôt HEIMDALL, reproduit par les tests de ce changement).

## What Changes — Changements

- `argos.ia.heimdall.hotes-http` (`ARGOS_IA_HEIMDALL_HOTES_HTTP`, vide par défaut) : liste d'hôtes joints en `http` hors de la boucle locale ; chaque hôte est un nom de service sans point ou `host.docker.internal`, tout autre motif (adresse IP, nom pointé, joker, port, schéma) refuse le démarrage.
- `LectureBornee.octets(flux, tailleMax, echeance)` et `LectureTropLongue` : la lecture d'un corps se termine à l'échéance, le flux est fermé.
- `FournisseurHeimdall` et `FournisseurOllama` lisent leur réponse sous le reste de leur délai : le délai borne la demande entière.
- Test de caractérisation `ValidationSortieAvisHostilesTest` : ce que `ValidationSortie` rejette et laisse passer face à trois sorties de modèle sur des avis à consigne parasite.
- **Aucune rupture de contrat** : ni REST, ni MCP, ni base ; la valeur par défaut de la nouvelle propriété laisse le comportement actuel.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — la capacité `passerelle-ia` porte ces comportements.

### Modified Capabilities — Capacités modifiées

- `passerelle-ia` : ajoute IAG-13 (hôtes joints en clair déclarés) et IAG-14 (lecture de la réponse bornée en durée).

## Périmètre

### Inclus

- Propriété, validation au démarrage, lecture bornée en durée pour les deux fournisseurs, configuration et guide de déploiement, tests.

### Exclu

- Rattachement du conteneur d'ARGOS au réseau de HEIMDALL dans `compose.yaml` : il dépend du déploiement du porteur.
- Durcissement de `ValidationSortie` (liens, ordres) : décision du porteur, voir Q-1.
- Lecture de `X-Correlation-Id` par HEIMDALL (dépôt HEIMDALL).
- Collecte réelle d'ARGOS avec HEIMDALL arrêté et recette avec un vrai modèle : à exécuter sur l'installation du porteur (tâche 5.3 de `fournisseur-heimdall`).

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Adresses jointes depuis un conteneur (200 par `host.docker.internal` et par `http://heimdall:8085`) | [EXISTANT] | dépôt HEIMDALL, rapports de qualification Windows et Compose du dossier des mesures M1 |
| Le délai d'une requête ne borne pas la lecture du corps | [EXISTANT] | dépôt HEIMDALL, synthèse de qualification du dossier des mesures M1 ; tests `FournisseurHeimdallTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai`, `FournisseurOllamaTest#corpsInterrompuApresLesEnTetesAbandonneAuDelai` |
| La validation de sortie laisse passer un lien et une phrase injectés | [EXISTANT] | `ValidationSortieAvisHostilesTest` |

## Questions ouvertes

- **Q-1** — Durcir `ValidationSortie` contre les liens et les phrases injectés (par exemple refuser une URL absente de l'entrée) ? Recommandation : oui pour les liens, par un contrôle de non-présence dans les entrées ; décision du porteur.
- **Q-2** — `host.docker.internal` figure-t-il parmi les hôtes déclarables ? Retenu par défaut, car la passerelle sous Windows écoute sur la boucle locale de l'hôte ; à confirmer par le porteur.
