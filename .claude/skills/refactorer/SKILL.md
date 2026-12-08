---
name: refactorer
description: Refondre, découper, renommer ou dédupliquer du code ARGOS sans changer son comportement. À utiliser pour la dette technique, une méthode ou un fichier trop gros, une remontée de complexité ou de duplication, un déplacement entre modules.
---

# Refactorer sans régression

1. **Borner** : ce qui change de forme, ce qui ne change pas (contrats REST, MCP, IPC, schéma, configuration, messages affichés). Un changement de comportement sort du refactoring.
2. **Mesurer le filet** : quels tests couvrent le code ? Ajoute les tests de caractérisation manquants et fais-les passer sur le code actuel avant d'y toucher (skill `ecrire-tests`).
3. **Avancer par petits pas** : une transformation, compilation, tests ciblés. Relis tous les appelants (`Grep`) d'un symbole renommé ou déplacé, tests, scripts, documentation et configuration compris.
4. **Respecter les frontières** : `ModuleBoundariesTest`, `ProprieteTablesTest`, arc42 §5. Une factorisation qui viole une frontière ne se fait pas : dis-le.
5. **Seuils** : au plus 60 instructions et une complexité cyclomatique sous 15 par méthode (`argos-server/pmd-regles.xml`) ; les paramètres liés deviennent un `record`. Un fichier Java de production au-delà de 300 lignes est signalé (`node scripts/signaler-fichiers-longs.mjs`) : un découpage le ramène sous le seuil quand il suit une frontière de responsabilité.
6. **Documentation** : chemins et noms cités (`node scripts/verifier-docs.mjs`).
7. **Prouver** : `/verifier` complet, aucun test modifié dans ses attentes, agent `relecteur-non-regression`.
