# Plan d'action — mise à jour du 2026-12-03

Classement par **urgence** des 35 constats qui restent à traiter. Ordre d'exécution, qui prime : [sprints.md](sprints.md).
Un constat Élevé, AUD-QUA-38 (connexion web depuis un autre poste) ; aucun Critique. « Immédiat » le regroupe avec les corrections courtes qui remettent une preuve, une mention obligatoire ou une publication en état.

## Immédiat

| ID | Statut | Sévérité | Effort | Sprint | Dépend de | Action |
|---|---|---|---|---|---|---|
| AUD-QUA-38 | Ouvert | Élevée | M | 1 | — | Trancher entre HTTPS obligatoire hors localhost (guide et message explicite quand crypto.subtle manque) et un calcul SHA-256 sans crypto.subtle ; corriger le guide selon la décision, proxy de Keycloak compris ; ajouter un test qui retire crypto.subtle ; jouer la connexion depuis un second poste. |
| AUD-QUA-39 | Ouvert | Moyenne | S | 2 | — | Ajouter la mention (et les sources) à la réponse de l’outil quand le résumé vient du modèle, avec un test du scénario IAG-05-S1 par MCP. |
| AUD-TST-34 | Ouvert | Moyenne | S | 1 | — | Copier deploiement/postgres/verifier-version-donnees.sh (ou tout le dossier) dans le dossier temporaire de l'essai ; rejouer l'essai ; l'ajouter à la CI (job « outils », à côté de la garde) et au déclenchement de verifier-changements.mjs pour compose.yaml, deploiement/postgres/ et les scripts de sauvegarde. Un essai qui passe par compose.yaml lèverait aussi la réserve d'AUD-DEP-35 sur le câblage de la garde. |
| AUD-TST-35 | Ouvert | Faible | S | 1 | — | Ajouter node --test sur .claude/hooks/*.test.mjs au job des scripts, avec une référence main disponible pour que le cas conditionnel (hooks.test.mjs:169) ne soit pas ignoré en silence. |
| AUD-TST-37 | Ouvert | Faible | S | 4 | — | Résoudre aussi `Classe#méthode` et `paquet/Classe#méthode` vers les sources de test, en distinguant les homonymes (deux CorrelationTest : chain et observabilite), avec des cas refusés dans scripts/verifier-docs.test.mjs. |
| AUD-DEP-37 | Ouvert | Faible | S | 1 | — | Approuver la publication de desktop-v0.2.0 (décision du porteur) puis consigner l’essai R-8, ou écrire au guide qu’aucun serveur ne se met à jour avant elle. |
| AUD-DOC-42 | Ouvert | Moyenne | S | 4 | — | Réécrire arc42 §8.1 d’après V22, compléter le retour arrière de V19 et V20, aligner D-13, la fiche correlation-impact et la note d’ADR-0032. |

## Court terme (1 mois)

| ID | Statut | Sévérité | Effort | Sprint | Dépend de | Action |
|---|---|---|---|---|---|---|
| AUD-PER-39 | Ouvert | Moyenne | S | 2 | — | Nouvelle migration indexant signal(current_version_id), plus un test exigeant un index sur toute clé étrangère qui référence une table purgée ; remesurer la purge. |
| AUD-ARC-27 | Ouvert | Faible | S | 3 | — | Déplacer SignalEnAttente dans signal (ou le rendre générique : identifiant d'unité sans notion de signal) et retirer l'arête execution -> commun si elle ne sert plus ; sinon écrire l'exception en arc42 §5.6. |
| AUD-QUA-32 | Ouvert | Faible | S | 2 | — | Faire arbitrer la divergence par le porteur ; si les règles suivantes doivent s’exécuter, un nouvel ADR remplace ce point d’ADR-0041, puis la boucle isole chaque règle, un test le prouve et arc42 §8.5 inscrit la frontière ; sinon écrire l’exception dans EXP-24. |
| AUD-QUA-34 | Ouvert | Faible | S | 2 | — | Utiliser ErreursImprevues.journaliser à ces deux frontières ; pour l'événement asynchrone, tester aussi les exceptions supprimées de la CompletionException, et ajouter un test sur le modèle d'exp25S2. Passer l’IOException en cause dans CatalogueProfils. |
| AUD-QUA-35 | Ouvert | Faible | S | 3 | — | Reprendre PaginationListe dans les trois écrans et partager le calcul du nombre de pages. |
| AUD-QUA-40 | Ouvert | Faible | S | 3 | — | Corriger les deux commentaires. |
| AUD-TST-36 | Ouvert | Faible | S | 3 | — | Ajouter à accessibilite-ecrans.spec.ts l’écran d’intégrité (compte exploitant) et le radar (dettes et suggestions paginées) avec auditerZone. |
| AUD-TST-38 | Ouvert | Faible | S | 4 | — | Couvrir ces formes, avec un cas de test par forme ; refuser « --racine » sans fichier. |
| AUD-PER-37 | Partiel | Faible | S | 2 | — | Reste à faire au 02/12 : paginer et compter en base les fiches de « Ma veille », avec un test à plus de 200 fiches validées (PRF-10 exige un total exact et chaque élément atteignable) ; même plafond sur /reglementaire/calendrier. |
| AUD-PER-40 | Ouvert | Faible | S | 3 | — | Lectures groupées (findAll existe), borne avec total ou indicateur de troncature, test au-delà de la borne. |
| AUD-PER-41 | Ouvert | Faible | S | 3 | — | Paginer la liste (ADR-0040) ou la borner aux invitations en attente, avec test. |
| AUD-DEP-03 | Partiel | Faible | S | 1 | AUD-TST-34 | Reste à faire au 02/12 : rétablir l’essai (AUD-TST-34) et fixer son exécution périodique. |
| AUD-DEP-33 | Partiel | Faible | S | 3 | AUD-DEP-37, AUD-DOC-50 | Reste à faire au 02/12 : Archiver les quatre changements (ou écrire pourquoi ils restent actifs). En priorité borner-imports-inventaire : le suivi de borner-memoire-lecture-inventaire demandait de l'archiver avant, et la spec de référence cite aujourd'hui une exigence INV-17 qu'elle ne contient pas. |
| AUD-DEP-36 | Ouvert | Faible | S | 1 | — | Lancer une fois « npm --prefix argos-desktop run dist » (ou electron-builder --dir) avec ce package-lock, puis ajouter à la CI un empaquetage sans publication quand package.json ou package-lock.json du desktop change ; retirer l'override dès qu'electron-builder admet tar 8. |
| AUD-DOC-43 | Ouvert | Moyenne | S | 4 | — | Corriger les procédures et rejouer celles qui touchent les sauvegardes et les tests de bout en bout. |
| AUD-DOC-47 | Ouvert | Moyenne | S | 5 | AUD-QUA-39 | Corriger les passages cités, après AUD-QUA-39 pour la mention. |
| AUD-DOC-07 | Partiel | Faible | S | 5 | — | Reste à faire au 03/12 : dire à la ligne 57 que la tâche 3.3 est faite et ce qui reste sans confrontation (les connecteurs). |
| AUD-DOC-26 | Partiel | Faible | S | 5 | AUD-TST-38 | Reste à faire au 03/12 : corriger les sept passages cités ; remplacer les versions recopiées des NOTICE par un renvoi au verrou ou les contrôler. |
| AUD-DOC-35 | Partiel | Faible | S | 5 | AUD-TST-38 | Reste à faire au 03/12 : corriger les deux passages cités et étendre le contrôle (AUD-TST-38). |
| AUD-DOC-45 | Ouvert | Faible | S | 4 | — | Ajouter des notes de suivi datées sans changer les décisions ; aligner la colonne Date d’arc42 §9. |
| AUD-DOC-48 | Ouvert | Faible | S | 5 | AUD-TST-37 | Repointer chaque preuve ; la faire contrôler (AUD-TST-37). |
| AUD-DOC-49 | Ouvert | Faible | S | 5 | — | Compléter les listes ou les remplacer par un renvoi à la source qui fait foi ; expliquer .claude/agent-memory/ dans .claude/README.md ; listes de contrôles écrites après les jobs et contrôles ajoutés par les sprints 1 et 4. |
| AUD-DOC-50 | Ouvert | Faible | S | 3 | — | Mettre à jour design, proposal, tasks et deltas de spécification avant l’archivage, qui sort ces documents du contrôle et reporte les deltas dans les specs principales. |

## Fond (chantiers structurels)

| ID | Statut | Sévérité | Effort | Sprint | Dépend de | Action |
|---|---|---|---|---|---|---|
| AUD-QUA-31 | Ouvert | Moyenne | M | 2 | — | Faire décider par le porteur le sort d’un signal qui épuise ses tentatives et l’écrire dans correlation-impact ; inscrire la ligne de correlation_attente dans la transaction qui enregistre le signal, ou ajouter un rattrapage périodique ; compter les abandons ; garder le report par demande_le dans les deux files et remettre les tentatives à zéro à une nouvelle demande. |
| AUD-QUA-33 | Ouvert | Faible | M | 2 | — | Faire passer ces boucles par ErreursImprevues.isoler*, qui distingue panne et erreur imprévue, et ajouter un test de panne sur les trois boucles citées. |
| AUD-DOC-41 | Ouvert | Moyenne | M | 4 | — | Corriger chaque passage cité d’après le code, les migrations et compose.yaml. |
| AUD-DOC-44 | Ouvert | Moyenne | M | 5 | — | Mettre chaque passage à l’état du HEAD ; fermer les questions tranchées. |
| AUD-DOC-46 | Ouvert | Moyenne | M | 4 | — | Corriger les passages et les diagrammes cités. |
