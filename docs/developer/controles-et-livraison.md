# Contrôles et livraison

## Avant de pousser

`node .claude/scripts/verifier-changements.mjs` lance les contrôles que vos fichiers demandent. La liste complète est dans le [README](../../README.md#vérifications-locales).

## Ce que vérifie l'intégration continue

Vue d'ensemble, du commit à la publication : [D-32](../architecture/arc42/08-concepts-transverses.md#d-32--du-commit-à-la-publication).

| Tâche en échec | Première chose à regarder |
|---|---|
| Serveur | le premier test en échec, puis la couverture par module |
| IHM | tests, types, budget du paquet, licences, `npm audit` |
| Desktop | `npm --prefix argos-desktop run check`, licences, `npm audit` |
| Outils | documentation, nommage, configuration, OpenSpec, sauvegarde |
| E2E | rapport et traces Playwright de l'exécution |
| Migrations | une migration fusionnée a été modifiée |
| Licences | une dépendance du serveur a une licence non admise |

Détail de chaque tâche : arc42 [Intégration continue](../architecture/arc42/08-concepts-transverses.md#intégration-continue).

Deux contrôles surprennent souvent :

- **Nommage** : aucun identifiant d'une ou deux lettres, hors `id` et types génériques. Le script ne lit que les fichiers suivis : lancez-le après `git add`.
- **Documentation** : un chemin entre accents graves doit exister, et une version citée doit être celle du dépôt.

Une panne passagère (registre injoignable, erreur 429) se relance sans rien changer. Un échec qui revient est un défaut, même s'il a l'air instable.

## Ce qui ne se fait pas

Désactiver ou affaiblir un test, baisser un seuil, taire un avertissement, ajouter une exclusion ou contourner un hook. Si un contrôle a tort, corrigez le contrôle, avec son propre test, dans une pull request qui le dit.

## Livrer

1. Une pull request par sujet. Elle dit pourquoi, ce qui change, ce que vous avez vérifié et ce que vous n'avez pas pu vérifier.
2. `main` exige une branche à jour et toutes les tâches vertes.
3. La fusion crée un commit de fusion. Supprimez ensuite la branche et la copie de travail.

Les pull requests de Renovate ne fusionnent jamais seules.

## Publier le client desktop

1. Montez la version dans `argos-desktop/package.json`, par une pull request.
2. Sur le commit fusionné, posez l'étiquette `desktop-v<version>` et poussez-la.
3. Le workflow vérifie, construit, calcule les empreintes, puis attend l'approbation de l'environnement `publication-desktop`.
4. Installez la version publiée et déroulez la [recette](../project/validation/recette-poste.md).

## Mettre à jour une installation

L'exploitant suit le [guide de déploiement](../user/deploiement/synology-et-pc.md#6-mettre-à-jour). Un changement qui demande un geste de sa part y ajoute son point d'attention, dans la même pull request.
