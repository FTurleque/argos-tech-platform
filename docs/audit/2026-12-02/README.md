# Audit technique d'ARGOS — mise à jour du 2026-12-02

> **Tableau de bord** : [`tableau-de-bord.html`](tableau-de-bord.html), page autonome à ouvrir dans un navigateur (données de ce rapport intégrées, aucun serveur requis).

**30 constats restent à traiter sur 224** (1 Élevée, 4 Moyenne, 25 Faible).

## Contexte

Cinquième mise à jour de l’audit (17/11 : 9d96406 ; 20/11 : 54add78 ; 21/11 : b142695 ; 28/11 : f441c47 ; 30/11 : 8c6c5b3). Base : `origin/main` à cb0c1f0 (PR #120). Le delta compte 155 commits (PR #98 à #120, 501 fichiers dont 385 hors OpenSpec et audits) : les cinq sprints du 30/11, livrés par des changements OpenSpec archivés. Chaque constat restant a été confronté au code, puis le delta a été audité sur les sept axes. La consolidation et le découpage ont été contestés par une relecture indépendante.

Preuve d’exécution, par la CI GitHub. Sur 25d526a (exécution 46953144245), tous jobs réussis : serveur `mvn clean verify` (JDK 17, postgres:18) : 1 551 tests, 0 échec, 1 ignoré, puis 4 tests d’intégration, seuils JaCoCo tenus ; desktop 113/113 ; IHM 235 tests `node --test` et 69 tests Vitest (15 fichiers) ; scripts 145/145 ; E2E 37 et accessibilité 29 ; `npm audit` : 6 vulnérabilités modérées (desktop), 5 (IHM), 0 (e2e). La PR #120 ne change ensuite que `scripts/verifier-docs.mjs`, son test et un guide : sur cb0c1f0 (exécution 46964960296), le job de documentation rend 162 diagrammes sans erreur et passe 146 tests de scripts. Aucun `mvn` n’a été relancé sur le poste. Les règles actives de `main`, lues sur GitHub le 2026-12-02, exigent une pull request et huit contrôles, dont SonarCloud et E2E, et interdisent la suppression et le push forcé.

## Bilan des constats

| Statut | Nombre |
|---|---|
| Fermé | 33 |
| Fermé avec réserve | 93 |
| Partiel | 8 |
| Ouvert | 22 |
| Décision documentée | 3 |
| Info | 65 |

Les cinq sprints du 30/11 ont produit l’essentiel de ce qu’ils annonçaient : la montée majeure de PostgreSQL est gardée et procédurée, les frontières d’erreur capturent la hiérarchie du domaine, les files reprennent après échec, les listes visées par les constats sont paginées et les colonnes filtrées par les purges indexées, les lectures SQL entre modules passent par un service ou une vue, et l’isolation entre espaces est prouvée sur objets réels. Restent un constat Élevé nouveau dans l’outillage de développement (AUD-SEC-40), des cas voisins non couverts (fiches de « Ma veille », check_dependency, invitations, clé étrangère de signal), une preuve cassée par une correction voisine (l’essai de sauvegarde) et la documentation.

Détail constat par constat : [etat.md](etat.md).

### Sprint 5 du 30/11 (« Documentation alignée »)

**Critère de sortie non tenu.** Tenus : version de PostgreSQL et procédure de montée identiques au compose ; registre des spécifications conforme aux changements actifs ; outillage .claude/ expliqué et dossier des rapports ignoré ; arc42 §8 à jour des migrations ; ancres de méthode de test contrôlées et diagrammes des changements archivés rendus par verifier-docs (PR #120). Non tenu : « la documentation […] décrit le code au HEAD et ne se contredit pas » (AUD-DOC-01, 08, 19, 20, 26 partiels, et AUD-DOC-33 à 39 nouveaux).

| Constat | Statut au 02/12 |
|---|---|
| AUD-DOC-01 | Partiel |
| AUD-DOC-07 | Fermé avec réserve |
| AUD-DOC-08 | Partiel |
| AUD-DOC-25 | Fermé |
| AUD-DOC-26 | Partiel |
| AUD-DOC-27 | Fermé |
| AUD-DOC-28 | Fermé |
| AUD-DOC-30 | Fermé avec réserve |
| AUD-DOC-31 | Fermé |
| AUD-DOC-32 | Fermé |

## Notes par axe

Les réserves des fermetures ne pèsent pas dans le barème : recettes R-1 à R-5 et essais sur le NAS restent à jouer. Sécurité baisse à cause d’AUD-SEC-40, qui porte sur l’outillage de développement et non sur l’application servie. La note de Documentation tient aux constats portant sur des documents que les contrôles automatiques ne regardent pas.

| Axe | 17/11 | 20/11 | 21/11 | 28/11 | 30/11 | 02/12 | Élevée | Moyenne | Faible | Calcul |
|---|---|---|---|---|---|---|---|---|---|---|
| Architecture | 70 | 70 | 76 | 95 | 95 | **98** | 0 | 0 | 2 | 100 − 1×2 = 98 |
| Qualité | 68 | 62 | 51 | 84 | 85 | **92** | 0 | 1 | 4 | 100 − 4×1 − 1×4 = 92 |
| Sécurité | 87 | 80 | 69 | 79 | 99 | **90** | 1 | 0 | 0 | 100 − 10×1 = 90 |
| Tests | 74 | 72 | 70 | 99 | 100 | **94** | 0 | 1 | 2 | 100 − 4×1 − 1×2 = 94 |
| Performance | 57 | 61 | 53 | 79 | 88 | **93** | 0 | 1 | 3 | 100 − 4×1 − 1×3 = 93 |
| Dépendances | 73 | 65 | 50 | 81 | 89 | **94** | 0 | 0 | 6 | 100 − 1×6 = 94 |
| Documentation | — | 78 | 72 | 88 | 87 | **85** | 0 | 1 | 11 | 100 − 4×1 − 1×11 = 85 |

Barème : 100 − 25 par Critique, 10 par Élevée, 4 par Moyenne, 1 par Faible, plancher 0, sur les constats non fermés (une décision documentée reste comptée) ; un constat fusionné compte une fois, dans son axe principal.

## Cinq constats majeurs

1. **AUD-SEC-40 — Le hook controle-apres-ecriture exécute sans confirmation le scripts/verifier-nommage.mjs de tout dossier portant « .git » qui contient le fichier écrit** (Ouvert, Élevée). Écrire un fichier dans un dépôt tiers suffit à exécuter son script de nommage avec les droits du porteur. Établi par lecture, non rejoué. Il touche l’outillage de développement, pas l’application servie.
2. **AUD-TST-34 — La garde de version a cassé l'essai de sauvegarde et de restauration : scripts/essai-sauvegarde-restauration.sh copie compose.yaml sans verifier-version-donnees.sh, et postgres ne démarre plus** (Ouvert, Moyenne). Le point d’entrée de PostgreSQL monte un script que l’essai ne copie pas : la seule preuve automatisée des sauvegardes s’arrête avant son premier contrôle. Mécanisme reproduit sur des conteneurs jetables ; la production n’est pas touchée.
3. **AUD-QUA-31 — Un signal peut sortir de la file de corrélation sans être corrélé, avec le journal pour seule trace : mise en file hors transaction, aucun rattrapage, abandon après huit tentatives (contre COR-14)** (Ouvert, Moyenne). La mise en file suit la validation du signal et l’abandon supprime la ligne : un avis de sécurité peut ne produire aucun impact, avec le journal pour seule trace, alors que COR-14 demande la corrélation « même après un échec ou un redémarrage ».
4. **AUD-PER-39 — La purge des versions d'avis fait parcourir signal en entier pour chaque version supprimée : signal.current_version_id n'est pas indexé** (Ouvert, Moyenne). Chaque version d’avis supprimée fait parcourir tous les signaux pour vérifier la clé étrangère : coût établi par le schéma, extrapolé et non mesuré.
5. **AUD-DOC-33 — La fiche exploitation (DF-EXP-3), le registre et le guide disent que /q/health/ready sert tous les contrôles d'exploitation, alors qu'ils sont dans le groupe « exploitation » protégé** (Ouvert, Moyenne). Le guide, la fiche et le registre envoient l’exploitant chercher l’état des sources et des tâches sur une route qui ne le donne plus.

## Thèmes transverses

- **Une correction casse une preuve que rien n’exécute en CI** — L’essai de sauvegarde, les tests des hooks, l’empaquetage du desktop et les écrans neufs ne sont exercés par aucun job : leur panne ne se voit qu’au moment de s’en servir. (AUD-TST-34, AUD-DEP-03, AUD-TST-35, AUD-TST-36, AUD-DEP-36, AUD-SEC-40)
- **La règle est appliquée aux cas cités, pas à leurs voisins** — Pagination, frontières d’erreur, journalisation unique, index et bornes sont tenus là où les constats les demandaient, et manquent sur le cas d’à côté. (AUD-PER-37, AUD-PER-39, AUD-PER-40, AUD-PER-41, AUD-QUA-32, AUD-QUA-33, AUD-QUA-34, AUD-QUA-35)
- **La documentation dérive là où aucun contrôle ne regarde** — Les inventaires contrôlés (migrations, tâches, ADR, changements actifs) concordent ; les statuts recopiés, les en-têtes de fiches, les chiffres, les versions et les procédures divergent. (AUD-DOC-01, AUD-DOC-19, AUD-DOC-20, AUD-DOC-26, AUD-DOC-33, AUD-DOC-34, AUD-DOC-35, AUD-DOC-36, AUD-DOC-37, AUD-DOC-38, AUD-DOC-39)
- **Livré sur main, pas encore soldé** — Quatre changements actifs, des recettes à jouer et une publication en attente d’approbation séparent le code fusionné de son usage. (AUD-DEP-37, AUD-DEP-33)

## Sprints

| Sprint | Titre | À traiter | Charge (j) |
|---|---|---|---|
| 1 | Remettre les preuves et les garde-fous en marche | 6 | 1,5 à 6 |
| 2 | Veille complète et traitements de fond fiables | 6 | 3 à 10 |
| 3 | Bornes, IHM, structure et changements à solder | 6 | 1,5 à 6 |
| 4 | Documentation alignée | 12 | 3,75 à 14 |

Détail : [sprints.md](sprints.md).

## Chemin critique

- **AUD-SEC-40** — Le hook ne doit exécuter que le contrôle de la copie qui le porte ; aucune session ne devrait cloner un dépôt tiers avant cette correction.
- **AUD-TST-34** — Une ligne de copie rétablit l’essai qui porte la preuve d’EXP-01 à EXP-04 et EXP-20 ; AUD-DEP-03 en dépend.
- **AUD-DEP-37** — La publication du client 0.2.0 permet de clore securiser-publication-desktop, donc AUD-DEP-33.
- **AUD-DEP-33** — Archiver ou motiver les quatre changements actifs fixe l’état que le registre et les fiches décrivent (AUD-DOC-19).

## Changements OpenSpec actifs

Quatre changements restent actifs ; leurs six tâches non cochées sont :

| Changement | Tâche | Ce qui manque |
|---|---|---|
| `borner-imports-inventaire` | 4.2 | CI locale du serveur et des outils, `archgate check` |
| `durcir-sante-et-sauvegardes` | 3.4 | exercice de restauration d’une sauvegarde chiffrée consigné sur une installation complète (R-6b réussie sur pile isolée, « à rejouer ») |
| `durcir-sante-et-sauvegardes` | 5.2 | CI locale, e2e, `archgate check` |
| `restreindre-rattachement-depots` | 4.2 | CI locale, `archgate check`, matrice des rôles inchangée |
| `securiser-publication-desktop` | 4.3 | preuve des gardes : le refus d’une étiquette hors main est prouvé, le refus sur test desktop cassé (NOT-09-S2) ne l’est pas |
| `securiser-publication-desktop` | 6.2 | levée de la mesure conservatoire : version suivante annoncée sur un poste 0.1.0 et recette R-8 sur poste réempaqueté |

La CI GitHub verte couvre les contrôles que les tâches « CI locale » demandent, sauf `archgate check`. Des tâches restent aussi non cochées dans des changements archivés (`exposer-serveur-mcp`, `formaliser-chaine-securite-poc`, `notifier-sur-le-poste`, `completer-configuration-conteneurs`, `durcir-conteneurs-de-service`) : elles renvoient aux recettes R-1 à R-5, toutes « à faire », et à R-8.

## Écarts restants de l'audit d'accessibilité

L’audit d’accessibilité des mises en page (17/11) listait six écarts restants. Le delta ne modifie pas ce rapport : quatre restent ouverts, un partiel, et un est une limite de périmètre sans correction à apporter.

- Lecteur d’écran : aucune restitution vérifiée avec NVDA, JAWS ou VoiceOver — **toujours ouvert**
- Espacement du texte et zoom (RGAA 10.4, 10.12) non contrôlés — **toujours ouvert**
- Polices de titrage gothiques (UnifrakturMaguntia, UnifrakturCook) : lisibilité non mesurée — **toujours ouvert**
- Thèmes RGAA sans objet dans les mises en page (cadres, multimédia, tableaux, formulaires, scripts, consultation) — **limite de périmètre**
- Veille réelle : 320 px, 375 px et mouvement réduit contrôlés sur le seul jeu d’exemple ; titres très longs non essayés sur des données de production — **partiel**
- AFF-05-S1 : la publication au catalogue serveur n’est pas bloquée par le contrôle de contraste du registre de l’IHM — **toujours ouvert**

## Angles morts

- Aucun `mvn` ni typecheck relancé sur le poste : la preuve d’exécution est la CI ; les tests cités ont été lus.
- Essai de sauvegarde et de restauration non lancé en entier (seul le mécanisme de la panne est reproduit) ; aucun empaquetage du desktop lancé.
- Hook de contrôle après écriture, troncature des fiches et coût de la clé étrangère non indexée établis par lecture, sans reproduction ni EXPLAIN.
- NAS et recettes R-1 à R-5 et R-8 non joués ; R-6c lue, non rejouée.
- Durée des index et des purges sur une base remplie non mesurée au-delà des campagnes versionnées.
- Delta échantillonné : les 155 commits ne sont pas relus un à un ; refontes JDBC hors routes non relues ligne à ligne.
- Rendu des diagrammes non rejoué en local ; modèle physique (D-13) et séquences d’arc42 §6 non confrontés au code.
- `.env` et `.env.example` non lus ; propagation des réglages d’enrichissement et de corrélation dans les exemples de configuration non vérifiée.
- Pas de graphe d’appels complet : graphe des modules reconstruit par les imports ; code atteint par réflexion ou injection mal couvert.
- Audit d’accessibilité non rejoué.

## Fichiers

- [etat.md](etat.md) — statut de chaque constat des audits précédents
- [findings.md](findings.md) et [findings.json](findings.json) — tous les constats, avec statut, vérification, sprint et dépendances
- [sprints.md](sprints.md) et [sprints-meta.json](sprints-meta.json) — ordre de correction
- [architecture.md](architecture.md) — découpage observé et diagramme
- [plan-action.md](plan-action.md) — classement par urgence
- [../2026-11-30/](../2026-11-30/README.md), [../2026-11-28/](../2026-11-28/README.md), [../2026-11-21/](../2026-11-21/README.md) et [../2026-11-20/](../2026-11-20/README.md) — mises à jour précédentes ; [../2026-11-17/](../2026-11-17/README.md) — audit initial
