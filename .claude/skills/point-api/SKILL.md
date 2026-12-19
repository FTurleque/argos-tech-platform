---
name: point-api
description: Ajouter ou modifier une route REST, un champ, un code de réponse ou un outil MCP d'ARGOS, avec ses droits, sa pagination, son contrat et ses clients. À utiliser dès qu'un changement touche ce que le serveur expose.
---

# Point d'accès REST ou outil MCP

## Route REST

1. Ressource dans `io.argos.api` : validation et contrôle du rôle ; la règle métier et l'écriture appartiennent au module propriétaire.
2. Droits : `Access.administrator` ou `Access.contributor` avant toute écriture ; 401, 404 (non-membre, autre espace), 403 (rôle) ; refus journalisé.
3. Entrées : bornes, taille, valeur invalide en 400 `DONNEE_INVALIDE` ; débit par compte (`LimiteurDebit`, 429 avec `Retry-After`) pour une opération coûteuse ou abusable.
4. Liste qui croît : `page`, `size`, `{items, page, size, total}`, tri terminé par l'identifiant (ARCH-0059, arc42 §8.10, `api.ParametresPagination`).
5. Aucun appel externe transaction ouverte ; un travail long part en tâche de fond.
6. Matrices (`argos-server/src/test/resources/securite/`) : ligne dans `matrice-roles.tsv` ; pour une opération sur objet, ligne dans `matrice-isolation.tsv`, avec un rôle autorisé qui témoigne du succès (arc42 §8.1). La matrice observée se produit par `mvn -f argos-server/pom.xml clean test -Dtest=MatriceRolesTest -Dargos.matrice.ecrire=true` dans `target/matrice-roles-observee.tsv` : relis-la cellule par cellule avant de la recopier. Une route publique, sans session, est une décision du porteur et se déclare dans `CheminsPublicsTest`.
7. Contrat : régénère l'instantané puis relis son diff, qui doit ne contenir que le changement voulu :
   `mvn -f argos-server/pom.xml clean test -Dtest=ContratClientIhmTest -Dargos.contrat.regenerer=true`
8. Clients : appels typés dans `argos-ui/src/api`, statuts par `statuts-http.ts`, `tests/contrat-api.test.mjs` ; une famille de chemins que l'IHM n'appelle pas figure dans `API_SEULE`. Une interface qui décrit un schéma porte « (schéma `Nom`) » dans son commentaire (`tests/contrat-types.test.mjs`). Un champ retiré ou renommé casse les clients desktop déjà installés : dis-le avant de le faire.

## Outil MCP

- Lecture seule, sans exception (ARCH-0059).
- Appelant établi par `api.security`, visibilité identique à l'API, débit limité, appel journalisé.
- Contenu venu de l'extérieur balisé et tronqué (`BalisageExterne`, `TexteExterne`).
- Erreurs : panne d'accès traitée en `INDISPONIBLE`, aucun message interne renvoyé.
- Tests : `ContratOutilsMcpTest`, `CloisonnementMcpTest`, `ContenuExterneMcpTest`, `ErreursOutilsMcpTest`, `IsolationOutilsMcpTest` (ligne dans `matrice-outils-mcp.tsv`), parcours `e2e/mcp`.

## Terminer

Tests des cas de refus et d'erreur autant que du succès, fiche de la capacité, arc42 §8, `/verifier`, agent `relecteur-securite`.
