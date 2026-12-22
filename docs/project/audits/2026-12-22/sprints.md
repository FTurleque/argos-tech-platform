# Sprints — ordre de correction (audit du 22/12/2026)

Deux sprints ordonnés par dépendance, vérifiés par script : chaque constat à traiter est dans exactement un sprint, aucun Info n'est affecté, aucun prérequis ne se trouve dans un sprint postérieur. Charge : enveloppe S 0,25 à 1 j, M 1 à 3 j, L 3 à 8 j, hors revue, allers-retours de CI et arbitrages écrits.

**Chemin critique.**

- AUD-DEP-40 : la recette du poste (DEP-38) se joue sur la version finale du client desktop ; un override semver 7.8.6 ou plus est possible
- AUD-DEP-38 : seule preuve réelle de la connexion depuis un second poste et de la restauration sur le NAS

| Sprint | Titre | Constats | Charge |
|---|---|---|---|
| 1 | Échéance de lecture, poste desktop et recettes | 4 | 1,75 à 6 j |
| 2 | Documentation alignée sur le code au HEAD | 9 | 2,25 à 9 j |

## Sprint 1 — Échéance de lecture, poste desktop et recettes

**Pourquoi ici.** Un serveur externe qui s'arrête après les en-têtes bloque une tâche planifiée sans alerte, et le client desktop garde une dépendance transitive vulnérable (electron-updater, semver) que la CI laisse passer. La recette du poste ne vaut que sur la version finale du client : elle passe donc après la mise à jour de cette dépendance. Les suites OpenSpec non cochées (campagne e2e, maquettes) se soldent dans le même sprint.

**Critère de sortie.** Toute lecture du corps d'une réponse externe est bornée dans le temps et testée ; npm audit des dépendances de production du desktop ne signale rien de modéré ou plus ; les recettes R-7 (second poste), R-6 et R-6b (NAS) sont jouées et consignées ; les tâches ouvertes des changements decouper-fichiers-et-attente-e2e et charger-vues-ihm-a-la-demande sont cochées ou retirées.

| Constat | Sévérité | Effort | Prérequis | Titre |
|---|---|---|---|---|
| AUD-PER-47 | Moyenne | S | — | La lecture du corps d'une réponse n'a aucune échéance pour neuf appelants de LectureBornee.octets, dont les trois sources externes (TMDB, MusicBrainz, France Travail) : un serveur qui s'arrête après les en-têtes bloque la tâche planifiée |
| AUD-DEP-40 | Faible | S | — | npm audit du desktop signale 2 vulnérabilités modérées dans une dépendance d'exécution (electron-updater, semver 7.7.4 : ReDoS GHSA-rfgr-cjwv-66j6) que le seuil de la CI (high) ne voit pas |
| AUD-TST-41 | Faible | S | — | Le changement qui retire l'attente fixe du parcours E2E est livré sans la campagne E2E complète ni la durée de l'étape relevées (tâche 5.3 non cochée) |
| AUD-DEP-38 | Faible | M | AUD-DEP-40 | Les preuves d'exploitation sur NAS et depuis un second poste (recettes R-6, R-6b, R-7) ne sont toujours pas faites |

**Ordre interne.** AUD-PER-47, AUD-DEP-40, AUD-TST-41 d'abord ; puis AUD-DEP-38.

## Sprint 2 — Documentation alignée sur le code au HEAD

**Pourquoi ici.** La documentation se corrige en dernier : elle décrit le code tel qu'il est à la fin du sprint 1. Les constats se corrigent par lots de fichiers (arc42, guide de déploiement, README, .env.example, skills) et le changement aligner-documentation-audit-2026-12-14 en porte déjà une partie, sans tâche cochée. La documentation a été réorganisée par lecteur le 22/12 : les corrections se font sur les nouveaux chemins.

**Critère de sortie.** La documentation utilisateur, développeur, projet et architecture décrit le code au HEAD de fin de sprint et ne se contredit pas : les inventaires d'interfaces sortantes citent France Travail, MusicBrainz, TMDB et HEIMDALL ; l'ADR-0007 a le même statut partout ; les chiffres de synthèse (migrations, spécifications) sont ceux du dépôt ; .env.example n'a aucun doublon ; les skills cités existent ou ne sont plus cités.

| Constat | Sévérité | Effort | Prérequis | Titre |
|---|---|---|---|---|
| AUD-DOC-54 | Moyenne | S | — | Les inventaires d'interfaces sortantes d'arc42 et des diagrammes omettent France Travail (aucune frontière de confiance pour son secret OAuth2) et, selon les documents, MusicBrainz et TMDB |
| AUD-DOC-56 | Faible | S | — | Le README racine, le README d'architecture et arc42 §1 annoncent 20 spécifications principales (22 au HEAD) et le statut omet les capacités récentes |
| AUD-DOC-57 | Faible | S | — | Le guide de déploiement dit que .env.example ne porte pas encore les variables TMDB, MusicBrainz et France Travail : il les porte |
| AUD-DOC-58 | Faible | S | — | L'inventaire des diagrammes annonce les migrations « V1 à V59 » alors que le dépôt va jusqu'à V60 |
| AUD-DOC-60 | Faible | S | — | .env.example porte deux fois le bloc HEIMDALL et plusieurs variables sans commentaire, alors que le guide dit qu'il commente les réglages |
| AUD-DOC-61 | Faible | S | — | arc42 §8.10 marque en [PROPOSITION] le chargement des vues à la demande, déjà livré |
| AUD-DOC-62 | Faible | S | — | HEIMDALL est décrit dans arc42 §3.3, §5, §8 et D-12 mais absent du README racine, d'arc42 §3.1, §3.5, §7 et de D-11 |
| AUD-DOC-63 | Faible | S | — | Deux skills cités par les règles et par CLAUDE.md (pr-autopilot, adr-author) n'ont aucune définition dans le dépôt |
| AUD-DOC-67 | Faible | S | — | arc42 §2 et §4 donnent l'ADR-0007 (n8n) comme « proposé » alors que le registre historique l'a rejeté le 19/12 |

**Ordre interne.** aucune dépendance interne : ordre libre.

## Constats Info hors sprint

73 constats Info ne sont dans aucun sprint : ils documentent ce qui tient ou ce qui est à constater. Ne pas « corriger » ceux qui expliquent pourquoi un risque est borné (par exemple AUD-SEC-42, AUD-SEC-47 à AUD-SEC-49).
