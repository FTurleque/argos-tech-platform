# Audit technique d'ARGOS — mise à jour du 2026-12-03

> **Tableau de bord** : [`tableau-de-bord.html`](tableau-de-bord.html), page autonome à ouvrir dans un navigateur (données de ce rapport intégrées, aucun serveur requis).

**35 constats restent à traiter sur 239** (1 Élevée, 10 Moyenne, 24 Faible). **Le sprint 5 du 30/11 n'est pas clos.**

## Contexte

Mise à jour ciblée, à la demande du porteur : le sprint 5 « Documentation alignée » du 30/11 est-il clos ? Base : `origin/main` à adc2ca0 ; référence : cb0c1f0 (audit du 02/12). Le delta (73 fichiers) tient en la PR #122 (hooks de l'assistant), la PR #123 (documentation) et de nouveaux contrôles de statuts et de versions. Il ne touche ni `compose.yaml`, ni `deploiement/`, ni le code de production du serveur, de l'IHM ou du client desktop. La PR #124 (Renovate), ouverte, n'est pas dans la base.

**Ce n'est pas un audit complet.** Ont été vérifiés : le critère de sortie clause par clause, les constats que ces deux PR corrigent, et la documentation, relue en entier par sept lecteurs dont les écarts ont été contestés un à un (184 relevés, 161 retenus, dont 11 passages restent marqués « à confirmer » dans [findings.md](findings.md)). La consolidation et le découpage ont été contestés par une relecture indépendante. Les autres constats ne sont pas rejoués.

Preuve d'exécution :

- **Sur le poste, à adc2ca0** : `node scripts/verifier-docs.mjs` sans erreur (136 fichiers, 162 blocs Mermaid, sans rendu) ; `node scripts/verifier-nommage.mjs`, 911 fichiers, 0 violation ; `node scripts/verifier-configuration.mjs` sans écart ; 161 tests `node --test` des scripts et de la performance ; 17 tests des hooks. `archgate check` répond « réussi » en n'exécutant **aucune règle** : il ne prouve rien ici.
- **Par la CI GitHub, sur adc2ca0** (exécution 46982139727, réussie) : rendu des 162 diagrammes ; serveur 1 551 tests (0 échec, 1 ignoré) et 4 tests d'intégration ; E2E 37 et accessibilité 29 ; IHM 235 tests `node --test` et Vitest (15 fichiers) ; desktop 113/113 ; `npm audit` : 6 vulnérabilités modérées (desktop), 5 (IHM), 0 (e2e). Le job des licences est ignoré.
- **Non exécuté sur le poste** : rendu Mermaid (`--rendu`, `mmdc` absent), `mvn`, typecheck et builds, Docker, E2E.

## Le critère de sortie du sprint 5

| Clause (mot à mot) | Verdict |
|---|---|
| « La documentation utilisateur, développeur, projet et architecture décrit le code au HEAD de fin de sprint et ne se contredit pas » | **Non tenue** |
| « version de PostgreSQL et procédure de montée identiques au compose » | **Tenue**, avec réserve |
| « registre des spécifications conforme aux changements actifs » | **Tenue** |
| « outillage .claude/ expliqué et son dossier de rapports ignoré ou documenté » | **Tenue**, avec reliquat |
| « arc42 §8 à jour des migrations » | **Non tenue** |
| « verifier-docs contrôle les ancres de méthode de test » | **Non tenue** en lecture stricte |
| « et rend aussi les diagrammes des changements archivés » | **Tenue** |

Preuve de chaque verdict : [etat.md](etat.md). Deux clauses jugées tenues le 02/12 ne le sont plus : le texte d'arc42 §8 en cause date du 25/11, et le contrôle des ancres ne lit qu'une forme de citation (3 citations sur 22).

**Pour le clore tel qu'écrit** : AUD-TST-37, AUD-DOC-42, puis AUD-DOC-07, 26, 35, 41 et 43 à 50, avec leurs prérequis AUD-TST-38 et AUD-QUA-39, soit **16 constats et 6,25 à 22 jours**. S'y ajoutent, portés par d'autres constats, les passages du guide d'accès (AUD-QUA-38) et la citation d'INV-17, que résout l'archivage de `borner-imports-inventaire` (AUD-DEP-33).

### Les dix constats du sprint 5 du 30/11

| Constat | Statut | Dernier verdict |
|---|---|---|
| AUD-DOC-01, 08 | Fermé | 03/12 |
| AUD-DOC-07, 26 | Partiel | 03/12 |
| AUD-DOC-30 | Fermé avec réserve | 03/12 |
| AUD-DOC-25 | Fermé | 02/12, non rejoué ; la clause sur arc42 §8, rejouée, est suivie par AUD-DOC-42 |
| AUD-DOC-27 | Fermé | 02/12, non rejoué ; la clause sur les ancres, rejouée, est suivie par AUD-TST-37 |
| AUD-DOC-28, 31, 32 | Fermé | 02/12, non rejoués ; les clauses qu'ils portent sont rejouées ci-dessus et tenues |

### Où sont les écarts de documentation

| Constat | Sujet | Passages |
|---|---|---|
| AUD-DOC-46 | arc42, diagrammes, dossier qualité | 24 |
| AUD-DOC-45 | notes d'ADR acceptés | 21 |
| AUD-DOC-44 | livré ou tranché présenté comme à faire | 19 |
| AUD-DOC-50 | documents des quatre changements actifs | 18 |
| AUD-DOC-41 | sécurité et droits | 17 |
| AUD-DOC-47, 48, 49 | comportement des fiches, preuves de test, inventaires | 11 chacun |
| AUD-DOC-42 | arc42 §8 et migrations | 9 |
| AUD-DOC-26, 43 | versions recopiées ; procédures | 7 chacun |
| AUD-DOC-35, 07 et AUD-QUA-38 | statuts d'ADR, tâche cochée, guide d'accès | 2, 1 et 2 |

Un écart relevé dans les changements actifs est suivi par AUD-DEP-33.

**Écarts introduits par les changements depuis le 02/12** : sur les 160 passages, 3 sont sur une ligne écrite entre cb0c1f0 et adc2ca0 (`git blame`) : `docs/specifications/collecte-avis-securite.md:80` (rôle OPS, AUD-DOC-41), `docs/specifications/performance-api-mcp.md:131` (PERF-01-S1, AUD-DOC-44) et `e2e/README.md:103` (verrou non décrit, AUD-DOC-43, à confirmer). Les 157 autres sont antérieurs : les mises à jour précédentes ne relisaient pas la documentation en entier. S'y ajoutent les formes que les nouveaux contrôles de statuts et de versions laissent passer (AUD-TST-38).

### Constats revérifiés

| Constat | Statut au 03/12 |
|---|---|
| AUD-DOC-01, 08, 20, 33, 34, 38, 39 | Fermé |
| AUD-DOC-19, 36, 37 | Fermé avec réserve |
| AUD-DOC-26, 35 | Partiel |
| AUD-DOC-07 (« fermé avec réserve » au 02/12) | **Partiel** |
| AUD-DOC-30 | Fermé avec réserve |
| AUD-SEC-40 | Fermé avec réserve : les hooks du dépôt n'exécutent plus le script d'un dépôt étranger, mais aucun job de CI ne lance leurs tests |

## Décisions attendues du porteur

1. **Connexion depuis un autre poste (AUD-QUA-38), avant le sprint 1** : HTTPS obligatoire hors `localhost`, ou calcul SHA-256 sans `crypto.subtle`.
2. **Périmètre du critère documentaire, avant AUD-DOC-50 au sprint 3** : corriger tous les écarts ; clore le sprint avec les écarts consignés ; ou exclure du critère les notes d'ADR acceptés et les documents des changements actifs (AUD-DOC-45 et 50, 39 passages).
3. **Clause des ancres** : telle qu'écrite (non tenue, AUD-TST-37 à faire) ou limitée à l'action d'AUD-DOC-27, qui ne visait que `chemin.java#méthode` (tenue avec réserve, lecture défendue par le contradicteur).
4. Avant le sprint 2 : le sort d'une corrélation abandonnée (AUD-QUA-31) et la conduite d'une purge sur erreur imprévue (AUD-QUA-32).

## Bilan des constats

| Statut | au 02/12 | au 03/12 |
|---|---|---|
| Fermé | 33 | 40 |
| Fermé avec réserve | 93 | 96 |
| Partiel | 8 | 6 |
| Ouvert | 22 | 29 |
| Décision documentée | 3 | 3 |
| Info | 65 | 65 |
| Total | 224 | 239 |

15 constats sont nouveaux : AUD-QUA-38 à 40, AUD-TST-37 et 38, AUD-DOC-41 à 50.

Les réserves des fermetures ne pèsent pas dans le barème : les recettes R-1 à R-5 et les essais sur le NAS restent à jouer.

## Notes par axe

Les notes d'Architecture, de Performance et de Dépendances reconduisent celles du 02/12 : leurs constats n'ont pas été rejoués ou n'ont pas changé de statut. Sécurité passe de 90 à 100 avec la fermeture d'AUD-SEC-40 ; Tests de 94 à 92 avec AUD-TST-37 et 38. **La note de Documentation (85 → 69) et celle de Qualité (92 → 77) baissent parce que la relecture en entier a trouvé ce que les passages précédents n'avaient pas regardé**, dont un défaut de connexion ; la note de Documentation dépend aussi du regroupement des 161 écarts en constats.

| Axe | 17/11 | 20/11 | 21/11 | 28/11 | 30/11 | 02/12 | 03/12 | Élevée | Moyenne | Faible | Calcul |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Architecture | 70 | 70 | 76 | 95 | 95 | 98 | **98** | 0 | 0 | 2 | 100 − 1×2 = 98 |
| Qualité | 68 | 62 | 51 | 84 | 85 | 92 | **77** | 1 | 2 | 5 | 100 − 10×1 − 4×2 − 1×5 = 77 |
| Sécurité | 87 | 80 | 69 | 79 | 99 | 90 | **100** | 0 | 0 | 0 | 100 = 100 |
| Tests | 74 | 72 | 70 | 99 | 100 | 94 | **92** | 0 | 1 | 4 | 100 − 4×1 − 1×4 = 92 |
| Performance | 57 | 61 | 53 | 79 | 88 | 93 | **93** | 0 | 1 | 3 | 100 − 4×1 − 1×3 = 93 |
| Dépendances | 73 | 65 | 50 | 81 | 89 | 94 | **94** | 0 | 0 | 6 | 100 − 1×6 = 94 |
| Documentation | — | 78 | 72 | 88 | 87 | 85 | **69** | 0 | 6 | 7 | 100 − 4×6 − 1×7 = 69 |

Barème : 100 − 25 par Critique, 10 par Élevée, 4 par Moyenne, 1 par Faible, plancher 0, sur les constats non fermés (une décision documentée reste comptée) ; un constat fusionné compte une fois, dans son axe principal.

## Cinq constats majeurs

1. **AUD-QUA-38 — La connexion au portail web échoue depuis tout autre poste en HTTP** (Élevée). Le défi PKCE emploie `crypto.subtle`, que le navigateur ne fournit pas hors contexte sécurisé, et le message affiché accuse le fournisseur d'identité. Le guide donne pourtant l'accès par une adresse `http`. Règle du navigateur vérifiée sur une page tierce ; connexion non rejouée sur ARGOS.
2. **AUD-QUA-39 — L'outil MCP get_regulatory_changes rend un résumé produit par l'IA sans la mention exigée par IAG-05** (Moyenne). Établi par lecture.
3. **AUD-DOC-42 — arc42 §8 décrit les rôles de base d'avant V22 et un retour arrière incomplet** (Moyenne). Il fait échouer une clause du critère.
4. **AUD-DOC-41 — La sécurité et les droits sont décrits à tort** (Moyenne) : frontières de confiance, politiques RLS, rôles d'espace, défaut SMTP.
5. **AUD-TST-34 — La garde de version a cassé l'essai de sauvegarde et de restauration** (Moyenne, non rejoué depuis le 02/12) : la seule preuve automatisée des sauvegardes s'arrête avant son premier contrôle.

## Thèmes transverses

- **La documentation n'avait pas été relue en entier** — Les mises à jour précédentes confrontaient les passages des constats connus et les inventaires contrôlés. (AUD-DOC-41 à 50)
- **Un contrôle étroit passe pour une conformité** — `verifier-docs` réussit alors que les formes d'écriture qu'il ne lit pas dérivent : ancres sans `.java`, statuts autrement écrits, versions recopiées. (AUD-TST-37, AUD-TST-38, AUD-DOC-26, AUD-DOC-35, AUD-DOC-48)
- **La documentation révèle des défauts du produit** — La confronter au code fait apparaître une connexion impossible depuis un autre poste et une mention IA absente par MCP. (AUD-QUA-38, AUD-QUA-39, AUD-QUA-40)
- **Une preuve que rien n'exécute en CI** — L'essai de sauvegarde, les tests des hooks et l'empaquetage du desktop ne sont exercés par aucun job. (AUD-TST-34, AUD-DEP-03, AUD-TST-35, AUD-DEP-36)

## Sprints

| Sprint | Titre | À traiter | Charge (j) |
|---|---|---|---|
| 1 | Connexion, preuves et garde-fous | 6 | 2,25 à 8 |
| 2 | Veille complète, traitements de fond et mention IA | 7 | 3,25 à 11 |
| 3 | Bornes, IHM, structure et changements à solder | 8 | 2 à 8 |
| 4 | Documentation : contrôles, sécurité, exploitation et architecture | 7 | 3,25 à 11 |
| 5 | Documentation : spécifications, preuves, versions et inventaires | 7 | 2,5 à 9 |

Total : 13,25 à 47 jours. Détail : [sprints.md](sprints.md).

## Chemin critique

- **AUD-TST-37** — Le contrôle des ancres ferme une clause et protège la correction des preuves (AUD-DOC-48).
- **AUD-TST-38** — Les contrôles de statuts et de versions protègent AUD-DOC-26 et AUD-DOC-35.
- **AUD-QUA-39** — La mention IA par MCP fixe ce que les fiches doivent dire (AUD-DOC-47).
- **AUD-DOC-50** — Les documents des quatre changements actifs se corrigent avant leur archivage (AUD-DEP-33), qui les sort du contrôle et reporte leurs deltas dans les specs principales.

## Changements OpenSpec actifs

Quatre changements restent actifs, avec six tâches non cochées :

| Changement | Tâche | Ce qui manque |
|---|---|---|
| `borner-imports-inventaire` | 4.2 | CI locale du serveur et des outils, `archgate check` |
| `durcir-sante-et-sauvegardes` | 3.4 | exercice de restauration d'une sauvegarde chiffrée sur une installation complète |
| `durcir-sante-et-sauvegardes` | 5.2 | CI locale, e2e, `archgate check` |
| `restreindre-rattachement-depots` | 4.2 | CI locale, `archgate check`, matrice des rôles inchangée |
| `securiser-publication-desktop` | 4.3 | preuve du refus de publication sur test desktop cassé (NOT-09-S2) |
| `securiser-publication-desktop` | 6.2 | version suivante annoncée sur un poste 0.1.0 et recette R-8 |

La CI verte couvre les contrôles que les tâches « CI locale » demandent, sauf `archgate check`. Des tâches restent aussi non cochées dans des changements archivés (`exposer-serveur-mcp`, `formaliser-chaine-securite-poc`, `notifier-sur-le-poste`, `completer-configuration-conteneurs`, `durcir-conteneurs-de-service`) : elles renvoient aux recettes R-1 à R-5 et R-8 (constat du 02/12, non rejoué).

Seule la version `desktop-v0.1.0` est publiée ; la publication de `desktop-v0.2.0` attend une approbation depuis le 01/12 (AUD-DEP-37).

## Écarts restants de l'audit d'accessibilité

Non rejoués : le delta ne modifie ni l'IHM ni le rapport d'accessibilité. Quatre restent ouverts (restitution par un lecteur d'écran, espacement du texte et zoom, lisibilité des polices gothiques, contraste non bloquant à la publication au catalogue), un est partiel (veille réelle sur petits écrans) et un est une limite de périmètre.

## Angles morts

- Les constats hors du périmètre gardent leur dernier verdict daté.
- La relecture n'est pas une preuve d'exhaustivité : toutes les exigences MUST n'ont pas été confrontées au code, et chaque confrontation reste ciblée.
- AUD-QUA-38 : connexion non rejouée de bout en bout. AUD-QUA-39 : établi par lecture.
- Constats reconduits du 02/12 : essai de sauvegarde et de restauration non lancé en entier (AUD-TST-34) ; AUD-PER-37 et AUD-PER-39 établis par lecture, sans reproduction ni `EXPLAIN`.
- Aucune procédure du guide n'a été rejouée ; NAS et recettes non joués. Avec « SSL requis : toutes les requêtes », l'accès interne en `http` aux clés de Keycloak n'a pas été essayé.
- `.env` et `.env.example` non lus : la concordance du guide avec le modèle d'environnement n'est pas vérifiée.
- Pas de graphe d'appels complet ; audit d'accessibilité non rejoué.

## Fichiers

- [etat.md](etat.md) — verdict du sprint 5 et statut des constats
- [findings.md](findings.md) et [findings.json](findings.json) — tous les constats, avec preuve, sprint et dépendances
- [sprints.md](sprints.md) et [sprints-meta.json](sprints-meta.json) — ordre de correction
- [architecture.md](architecture.md) — découpage et diagramme
- [plan-action.md](plan-action.md) — classement par urgence
- [../2026-12-02/](../2026-12-02/README.md) — mise à jour précédente, qui renvoie aux plus anciennes
