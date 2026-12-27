# Proposition : fournisseur HEIMDALL pour les trois résumés d'ARGOS (désactivé par défaut)

## Why — Pourquoi

[DÉCISION — porteur, 2026-12-14] Seules les trois tâches de résumé d'ARGOS (`resume-alerte`, `resume-actualite`, `resume-avis`) passent par HEIMDALL, passerelle locale vers Ollama ; la limite de trois phrases est conservée ; les quatre autres tâches (`analyse-correlation`, `fiche-reglementaire`, `domaine-reglementaire`, `suggestion-standard`) restent sur Ollama direct. [EXISTANT — dépôt HEIMDALL (heimdall-ai-gateway), étude d'intégration, tâche H-08] HEIMDALL rend le contrat `POST /v1/summaries` (texte, schéma de sortie facultatif, jeton porteur) ; la relecture humaine du 2026-12-15 ne trouve aucune invention critique.

## What Changes — Changements

- `FournisseurModele.Requete` porte le nom de la tâche ; `FournisseurModele.nom` prend la tâche en paramètre, pour nommer dans le journal le fournisseur qui l'a servie.
- Nouveau fournisseur `FournisseurHeimdall` (`io.argos.aigateway.heimdall`) : message de la demande en `text`, schéma de la tâche en `responseSchema`, jeton porteur de la configuration, corrélation aléatoire en en-tête, lecture de `output` resérialisé pour `ValidationSortie`.
- Nouveau `FournisseurModeleParTache`, injecté dans `PasserelleIa` : HEIMDALL pour les trois résumés quand `argos.ia.heimdall.active` vaut `true`, Ollama pour tout le reste.
- `FournisseurModele.RefusAvantInference` : la passerelle rend le quota pour les refus 400, 401, 403, 413, 415, 422 et 429 de HEIMDALL, antérieurs à l'inférence, et pour un message de plus de 12 000 caractères, non envoyé.
- `FournisseurModele.PanneComptee` : HEIMDALL injoignable ou sans réponse dans le délai, le quota reste compté.
- Propriétés `argos.ia.heimdall.active` (`false`), `.url` (`http://127.0.0.1:8085`), `.jeton`, `.delai` (`PT40S`, supérieur aux 30 s de HEIMDALL).
- **Aucune rupture de contrat** : ni REST, ni MCP, ni base ; le journal des appels reçoit le fournisseur `HEIMDALL` (colonne existante).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — la capacité `passerelle-ia` porte ces comportements.

### Modified Capabilities — Capacités modifiées

- `passerelle-ia` : ajoute IAG-10 (résumés par HEIMDALL), IAG-11 (panne et refus de HEIMDALL) et IAG-12 (retour à Ollama par la configuration).

## Périmètre

### Inclus

- Adaptateur, aiguillage par tâche, démarrage refusé sur configuration incomplète, tests contre un faux HEIMDALL local, essai de compatibilité avec la passerelle réelle.

### Exclu

- Les quatre tâches qui gardent leurs consignes ; toute bascule distante ; tout repli automatique d'un fournisseur sur l'autre.
- La qualification de l'adresse d'écoute de HEIMDALL face à un ARGOS en conteneur : elle relève de la tâche H-10 du dépôt HEIMDALL ; les hôtes joints en clair relèvent du changement `heimdall-reseau-interne`.
- Recette sur l'installation du porteur : tâche 2.4 de [`recetter-deploiement-nas-et-postes`](/openspec/changes/recetter-deploiement-nas-et-postes/tasks.md).

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Tableau « Ce que l'adaptateur de H-08 doit faire » | [EXISTANT] | dépôt HEIMDALL, étude d'intégration, section « Adaptateur pilote » |
| Contrat et exemples aux formes d'ARGOS | [EXISTANT] | dépôt HEIMDALL, contrat OpenAPI et exemples du dossier d'API |
| Périmètre : trois résumés | [DÉCISION] | porteur, 2026-12-14 |

## Questions ouvertes

- **Q-1** — Variable `ARGOS_IA_HEIMDALL_*` dans `compose.yaml` et `.env.example` ? [DÉCISION — porteur, 2026-12-15] oui : `ARGOS_IA_HEIMDALL_ACTIVE` (`false`), `ARGOS_IA_HEIMDALL_URL` (`http://127.0.0.1:8085`), `ARGOS_IA_HEIMDALL_JETON` (secret, sans valeur) et `ARGOS_IA_HEIMDALL_DELAI` (`PT40S`) figurent dans `application.properties`, `compose.yaml`, `.env.example` et le guide de déploiement ; la désactivation par défaut est inchangée.
- **Q-2** — Acceptation de BE-0052 ? [DÉCISION — porteur, 2026-12-27] oui.
