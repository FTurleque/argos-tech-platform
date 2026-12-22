---
description: Audit ciblé d'un axe ou d'un module, en lecture seule, avec constats prouvés
argument-hint: "<securite | donnees | architecture | tests | performance | dependances | accessibilite | documentation> [module]"
---

Audit ciblé d'ARGOS : $ARGUMENTS

Un audit complet du dépôt relève du plugin `audit-application` ; propose-le plutôt que de le refaire ici.

1. Lis le dernier audit daté de `docs/project/audits/<date>/` (`etat.md`, puis `findings.json` par recherche : il pèse plusieurs centaines de kilo-octets) : ne redéclare pas un constat connu, vérifie s'il est toujours vrai et cite son identifiant `AUD-*`.
2. Mène l'axe demandé :
   - `securite` : agent `relecteur-securite` sur le module ;
   - `donnees`, `performance` : agent `relecteur-donnees`, puis arc42 §8.10 et `e2e/performance` ;
   - `architecture` : agent `relecteur-serveur`, `ModuleBoundariesTest`, arc42 §5, `archgate check` ;
   - `tests` : couverture par module (`node scripts/verifier-couverture-modules.mjs` après `mvn clean verify`), scénarios OpenSpec sans test ;
   - `dependances` : `npm audit`, licences (`scripts/verifier-licences-*.mjs`), versions et images en retard ;
   - `accessibilite` : agent `relecteur-ihm-desktop` et `npm --prefix e2e run test:accessibilite` ;
   - `documentation` : `node scripts/verifier-docs.mjs`, écarts entre arc42, ADR, fiches et code ; skills `adr-audit` et `arc42-architecture`.
3. Chaque constat : identifiant provisoire, gravité (Critique, Élevée, Moyenne, Faible), preuve `fichier:ligne` ou commande et sortie, impact, correction, effort, « confirmé » ou « à confirmer ».

Lecture seule : n'écris aucun rapport dans `docs/project/audits/` et ne corrige rien sans demande. Termine par ce qui n'a pas été examiné.
