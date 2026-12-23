# Sprints — ordre de correction (audit du 23/12/2026, après-midi)

Deux sprints, vérifiés par script : chaque constat à traiter est dans exactement un sprint, aucun Info n'est affecté, aucune dépendance ne subsiste (la vulnérabilité du desktop, prérequis de la recette du poste, est corrigée). Les lots sont courts : il ne reste que trois constats, tous Faibles. Charge : enveloppe S 0,25 à 1 j, M 1 à 3 j, L 3 à 8 j, hors revue, allers-retours de CI et arbitrages écrits.

**Chemin critique.**

- AUD-DEP-38 : seule preuve réelle de la connexion depuis un second poste et de la restauration sur le NAS : aucun correctif de code ne la remplace
- AUD-TST-41 : dernière tâche OpenSpec livrée non cochée (maquettes Figma), à solder avec l'archivage de charger-vues-ihm-a-la-demande

| Sprint | Titre | Constats | Charge |
|---|---|---|---|
| 1 | Recettes et suites OpenSpec | 2 | 1,25 à 4 j |
| 2 | Documentation alignée sur le code au HEAD | 1 | 0,25 à 1 j |

## Sprint 1 — Recettes et suites OpenSpec

**Pourquoi ici.** Seules restent à faire les preuves qu'aucun correctif de code ne remplace : les recettes sur le NAS et depuis un second poste, et la mise à jour des maquettes Figma. La vulnérabilité du desktop, qui devait précéder la recette du poste, est corrigée : la recette se joue sur la version finale du client.

**Critère de sortie.** Les recettes R-7 (second poste), R-6 et R-6b (NAS) sont jouées et consignées dans docs/project/validation/recette-poste.md ; la tâche 5.4 de charger-vues-ihm-a-la-demande est cochée ou retirée.

| Constat | Statut | Sévérité | Effort | Titre |
|---|---|---|---|---|
| AUD-DEP-38 | Ouvert | Faible | M | Les preuves d'exploitation sur NAS et depuis un second poste (recettes R-6, R-6b, R-7) ne sont toujours pas faites |
| AUD-TST-41 | Partiel | Faible | S | Le changement qui retire l'attente fixe du parcours E2E est livré sans la campagne E2E complète ni la durée de l'étape relevées (tâche 5.3 non cochée) |

**Ordre interne.** aucune dépendance interne : ordre libre.

## Sprint 2 — Documentation alignée sur le code au HEAD

**Pourquoi ici.** La documentation se corrige en dernier. Il ne reste qu'un écart : le bloc HEIMDALL défini deux fois dans .env.example, que le gate de configuration ne détecte pas. Il tient en un lot court, séparé du premier parce qu'il touche d'autres fichiers.

**Critère de sortie.** .env.example n'a aucune clé définie deux fois, et verifier-configuration le refuse ; la documentation décrit le code au HEAD de fin de sprint et ne se contredit pas.

| Constat | Statut | Sévérité | Effort | Titre |
|---|---|---|---|---|
| AUD-DOC-60 | Ouvert | Faible | S | .env.example porte deux fois le bloc HEIMDALL et plusieurs variables sans commentaire, alors que le guide dit qu'il commente les réglages |

**Ordre interne.** aucune dépendance interne : ordre libre.

## Constats Info hors sprint

75 constats Info ne sont dans aucun sprint : ils documentent ce qui tient ou ce qui est à constater. Ne pas « corriger » ceux qui expliquent pourquoi un risque est borné (par exemple AUD-SEC-42, AUD-SEC-47 à AUD-SEC-49, AUD-PER-48, AUD-DEP-42).
