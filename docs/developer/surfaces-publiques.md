# Surfaces publiques

Une surface publique a des clients que vous ne contrôlez pas. La changer demande plus de soin qu'un code interne.

| Surface | Clients | Source du contrat | Contrôle |
|---|---|---|---|
| API REST | IHM, desktops installés, scripts | `/q/openapi`, instantané `argos-ui/src/api/openapi.json` | `ContratClientIhmTest`, `contrat-api.test.mjs` |
| MCP | assistants IA | schémas des outils | `ContratOutilsMcpTest`, `e2e/mcp` |
| Canaux du desktop | IHM embarquée | `argos-desktop/src/canaux.js` | `canaux.test.js`, `preload.test.js` |
| Configuration `ARGOS_*` | exploitants | guide de déploiement | `scripts/verifier-configuration.mjs` |
| Schéma de la base | installations existantes | migrations Flyway | garde des migrations de l'intégration continue |
| Adresses de l'IHM | liens des e-mails, favoris | `argos-ui/src/router.ts`, `LiensIhm` | tests de routes |

## Changer sans casser

Le desktop publié embarque sa propre copie de l'IHM. Un poste non mis à jour continue d'appeler le serveur neuf avec l'ancien contrat.

| Changement | Effet |
|---|---|
| ajouter un champ à une réponse, un paramètre facultatif, une route | compatible |
| retirer ou renommer un champ, resserrer une borne, changer un code de réponse | rupture |
| transformer un tableau en page | rupture |
| ajouter un paramètre obligatoire | rupture |

Une rupture est une décision du porteur. Elle se documente dans [Mettre à jour](../user/deploiement/synology-et-pc.md#6-mettre-à-jour), et un client desktop compatible se publie en même temps.

## Format commun

- Une page se demande par `page` et `size`, et rend `items`, `page`, `size`, `total`. Exceptions : [ARCH-0059](../architecture/adr/ARCH-0059-surfaces-exposees-api-paginee-et-mcp-lecture-seule.md), point 5.
- Une erreur porte un code stable et un message lisible, sans détail interne.
- Une ressource d'un autre espace répond 404, comme si elle n'existait pas.
