# Plan d'action — mise à jour du 2026-12-02

Classement par **urgence** des 30 constats qui restent à traiter. Ordre d'exécution, qui prime : [sprints.md](sprints.md).
Un seul constat Élevé, AUD-SEC-40, dans l’outillage de développement ; aucun Critique. « Immédiat » le regroupe avec les corrections courtes qui remettent une preuve, un garde-fou ou une publication en état.

## Immédiat

| ID | Statut | Sévérité | Effort | Sprint | Dépend de | Action |
|---|---|---|---|---|---|---|
| AUD-SEC-40 | Ouvert | Élevée | S | 1 | — | Toujours exécuter le contrôle de nommage de la copie qui porte le hook (RACINE), ou n’accepter une racine que si son git rev-parse --git-common-dir est celui de RACINE (worktrees du même dépôt) ; ajouter à .claude/hooks/hooks.test.mjs un cas avec un dépôt étranger dont le script ne doit pas être lancé. |
| AUD-TST-34 | Ouvert | Moyenne | S | 1 | — | Copier deploiement/postgres/verifier-version-donnees.sh (ou tout le dossier) dans le dossier temporaire de l'essai ; rejouer l'essai ; l'ajouter à la CI (job « outils », à côté de la garde) et au déclenchement de verifier-changements.mjs pour compose.yaml, deploiement/postgres/ et les scripts de sauvegarde. Un essai qui passe par compose.yaml lèverait aussi la réserve d'AUD-DEP-35 sur le câblage de la garde. |
| AUD-TST-35 | Ouvert | Faible | S | 1 | — | Ajouter node --test sur .claude/hooks/*.test.mjs au job des scripts, avec une référence main disponible pour que le cas conditionnel (hooks.test.mjs:169) ne soit pas ignoré en silence. |
| AUD-DEP-37 | Ouvert | Faible | S | 1 | — | Approuver la publication de desktop-v0.2.0 (décision du porteur) puis consigner l’essai R-8, ou écrire au guide qu’aucun serveur ne se met à jour avant elle. |

## Court terme (1 mois)

| ID | Statut | Sévérité | Effort | Sprint | Dépend de | Action |
|---|---|---|---|---|---|---|
| AUD-PER-39 | Ouvert | Moyenne | S | 2 | — | Nouvelle migration indexant signal(current_version_id), plus un test exigeant un index sur toute clé étrangère qui référence une table purgée ; remesurer la purge. |
| AUD-ARC-27 | Ouvert | Faible | S | 3 | — | Déplacer SignalEnAttente dans signal (ou le rendre générique : identifiant d'unité sans notion de signal) et retirer l'arête execution -> commun si elle ne sert plus ; sinon écrire l'exception en arc42 §5.6. |
| AUD-QUA-32 | Ouvert | Faible | S | 2 | — | Faire arbitrer la divergence par le porteur ; si les règles suivantes doivent s’exécuter, un nouvel ADR remplace ce point d’ADR-0041, puis la boucle isole chaque règle, un test le prouve et arc42 §8.5 inscrit la frontière ; sinon écrire l’exception dans EXP-24. |
| AUD-QUA-34 | Ouvert | Faible | S | 2 | — | Utiliser ErreursImprevues.journaliser à ces deux frontières ; pour l'événement asynchrone, tester aussi les exceptions supprimées de la CompletionException, et ajouter un test sur le modèle d'exp25S2. Passer l’IOException en cause dans CatalogueProfils. |
| AUD-QUA-35 | Ouvert | Faible | S | 3 | — | Reprendre PaginationListe dans les trois écrans et partager le calcul du nombre de pages. |
| AUD-TST-36 | Ouvert | Faible | S | 3 | AUD-TST-23 | Ajouter à accessibilite-ecrans.spec.ts l’écran d’intégrité (compte exploitant) et le radar (dettes et suggestions paginées) avec auditerZone. |
| AUD-PER-37 | Partiel | Faible | S | 2 | AUD-PER-10 | Reste à faire au 02/12 : paginer et compter en base les fiches de « Ma veille », avec un test à plus de 200 fiches validées (PRF-10 exige un total exact et chaque élément atteignable) ; même plafond sur /reglementaire/calendrier. |
| AUD-PER-40 | Ouvert | Faible | S | 3 | — | Lectures groupées (findAll existe), borne avec total ou indicateur de troncature, test au-delà de la borne. |
| AUD-PER-41 | Ouvert | Faible | S | 3 | — | Paginer la liste (ADR-0040) ou la borner aux invitations en attente, avec test. |
| AUD-DEP-03 | Partiel | Faible | S | 1 | AUD-TST-34 | Reste à faire au 02/12 : rétablir l’essai (AUD-TST-34) et fixer son exécution périodique. |
| AUD-DEP-33 | Partiel | Faible | S | 3 | AUD-DEP-37 | Reste à faire au 02/12 : Archiver les quatre changements (ou écrire pourquoi ils restent actifs). En priorité borner-imports-inventaire : le suivi de borner-memoire-lecture-inventaire demandait de l'archiver avant, et la spec de référence cite aujourd'hui une exigence INV-17 qu'elle ne contient pas. |
| AUD-DEP-36 | Ouvert | Faible | S | 1 | — | Lancer une fois « npm --prefix argos-desktop run dist » (ou electron-builder --dir) avec ce package-lock, puis ajouter à la CI un empaquetage sans publication quand package.json ou package-lock.json du desktop change ; retirer l'override dès qu'electron-builder admet tar 8. |
| AUD-DOC-33 | Ouvert | Moyenne | S | 4 | — | Corriger guide:325, refaire DF-EXP-3 (deux routes : disponibilité publique, groupe exploitation protégé) et la ligne du registre. |
| AUD-DOC-01 | Partiel | Faible | S | 4 | — | Reste à faire au 02/12 : dans docs/architecture/README.md, remplacer la liste des statuts d’ADR et les questions ouvertes par des renvois à arc42 §9, ou les faire contrôler par verifier-docs. |
| AUD-DOC-08 | Partiel | Faible | S | 4 | — | Reste à faire au 02/12 : remplacer « Proposition : » par « Décision : » dans ADR-0040 et ADR-0041. |
| AUD-DOC-19 | Partiel | Faible | S | 4 | AUD-DEP-33 | Reste à faire au 02/12 : corriger les en-têtes de ces quatre fiches et d’arc42 §8, remplacer « D-01 à D-22 » du registre par un renvoi à l’inventaire, et faire contrôler les en-têtes de fiches par verifier-docs. |
| AUD-DOC-20 | Partiel | Faible | S | 4 | — | Reste à faire au 02/12 : citer la campagne du 2026-12-01 dans les trois documents, ou conserver le rapport du 27/11 sous un nom daté. |
| AUD-DOC-26 | Partiel | Faible | S | 4 | — | Reste à faire au 02/12 : retirer le numéro du guide au profit d’un renvoi à compose.yaml, ou contrôler la concordance dans verifier-configuration. |
| AUD-DOC-34 | Ouvert | Faible | S | 4 | — | Ajouter la clé publique à l'étape 2 et le chemin de la clé privée à l'étape 5. |
| AUD-DOC-36 | Ouvert | Faible | S | 4 | — | Réduire §8.13 aux questions réellement ouvertes et réviser les points datés de §9.3. |
| AUD-DOC-37 | Ouvert | Faible | S | 4 | AUD-ARC-27 | Corriger les quatre passages ; faire compter les dépendances par un contrôle ou retirer le nombre ; commenter dans ModuleBoundariesTest que inventory vers workspace ne sert qu’à la vue espace_nom_public. |
| AUD-DOC-38 | Ouvert | Faible | S | 4 | — | Aligner D-11 sur arc42 §7.3. |
| AUD-DOC-39 | Ouvert | Faible | S | 4 | — | Compléter le paragraphe « Campagne de performance ». |

## Fond (chantiers structurels)

| ID | Statut | Sévérité | Effort | Sprint | Dépend de | Action |
|---|---|---|---|---|---|---|
| AUD-QUA-31 | Ouvert | Moyenne | M | 2 | — | Faire décider par le porteur le sort d’un signal qui épuise ses tentatives et l’écrire dans correlation-impact ; inscrire la ligne de correlation_attente dans la transaction qui enregistre le signal, ou ajouter un rattrapage périodique ; compter les abandons ; garder le report par demande_le dans les deux files et remettre les tentatives à zéro à une nouvelle demande. |
| AUD-QUA-33 | Ouvert | Faible | M | 2 | — | Faire passer ces boucles par ErreursImprevues.isoler*, qui distingue panne et erreur imprévue, et ajouter un test de panne sur les trois boucles citées. |
| AUD-DOC-35 | Ouvert | Faible | M | 4 | — | Retirer la mention du statut dans les lignes de source (le registre des ADR fait foi) ou la contrôler par verifier-docs. |
