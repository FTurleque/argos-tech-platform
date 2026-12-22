# Audit technique d'ARGOS — mise à jour du 2026-11-30

> **Tableau de bord** : [`tableau-de-bord.html`](tableau-de-bord.html), page autonome à ouvrir dans un navigateur (données de ce rapport intégrées, aucun serveur requis).

**33 constats restent à traiter sur 198** (1 Élevée, 5 Moyenne, 27 Faible).

## Contexte

Quatrième mise à jour de l'audit (17/11 : 9d96406 ; 20/11 : 54add78 ; 21/11 : b142695 ; 28/11 : 01fea6d complété à f441c47). Entre le 28 et le 29/11, 43 commits ont été intégrés (PR #88 à #97 ; 250 fichiers, +13 247 / −6 415 lignes, dont 135 fichiers hors OpenSpec et outillage) : le mainteneur a ouvert vingt changements OpenSpec, un par groupe de constats du 28/11, et mis en œuvre les sprints 1 (sécurité et exploitation, PR #93) et 2 (chaîne de publication du desktop, PR #92 et #95, ADR-0047 et ADR-0048 acceptés). Renovate a fusionné cinq mises à jour, dont l'image `postgres` passée de 18 à 19. Ce suivi a été confronté au code constat par constat, puis le delta a été audité. Mesures exécutées : `mvn -B clean verify` sur un worktree de 8c6c5b3 sur le poste Windows du mainteneur, avec core.autocrlf=true (1 301 tests unitaires et de composant, 1 ignoré, puis 4 tests d'intégration ; 0 échec ; seuils JaCoCo respectés ; BUILD SUCCESS en 18 min 54 s ; les Dev Services y démarrent postgres:18, pas la 19 du compose) ; `npm test` de l'IHM (225/225 et 58/58 Vitest, vue-tsc sans erreur) et du desktop (113/113) ; `tsc --noEmit` strict du desktop (0 erreur) ; `npm audit --omit=dev` (0 vulnérabilité pour l'IHM et le desktop) ; contrôles du dépôt rejoués (documentation avec et sans rendu des diagrammes, nommage, liens et ancres : 931 liens, 0 erreur ; statuts des 44 ADR concordants dans les deux index).

## Bilan des constats

| Statut | Nombre |
|---|---|
| Fermé | 24 |
| Fermé avec réserve | 78 |
| Partiel | 10 |
| Ouvert | 23 |
| Décision documentée | 2 |
| Info | 61 |

Les sprints 1 et 2 ont produit ce qu'ils annonçaient : sur les 43 constats qui restaient à traiter le 28/11, 15 sont réglés (2 fermés sans réserve, 12 avec réserve, 1 par décision documentée), dont les trois Élevés — lecture de dépôts privés limitée aux propriétaires admis par l'exploitant, installeur desktop qui lit l'adresse du serveur à l'exécution, archives OSV écrites sur le volume de synchronisation. Chaque correction a un test nommé qui vérifie ce qui est annoncé. Les réserves tiennent à des recettes non jouées (mise à jour d'un poste emballé, restauration chiffrée sur le NAS, amorçage OSV réel) et aux clients desktop installés avant la PR #92, qui gardent l'ancien code de mise à jour automatique jusqu'à leur réinstallation. Les sprints 3 à 6 du 28/11 ne sont que rédigés : leurs seules tâches cochées sont des décisions du porteur, et le code de leurs preuves n'a pas changé. Le delta ajoute 6 constats (5 à traiter), dont un Élevé : la montée de l'image postgres en 19, qui ferait démarrer ARGOS et Keycloak sur une base vide au prochain redéploiement.

Détail constat par constat : [etat.md](etat.md).

## Notes par axe

Sécurité (79 → 99), Performance (79 → 88) et Dépendances (81 → 89) remontent parce que les Élevés du 28/11 sont fermés ; Dépendances serait à 99 sans le nouvel Élevé AUD-DEP-35, à corriger avant tout redéploiement. Les réserves des fermetures ne pèsent pas dans le barème : une note de 99 en Sécurité ne dit pas que les recettes sur le NAS et sur un poste déjà installé ont été jouées.

| Axe | 17/11 | 20/11 | 21/11 | 28/11 | 30/11 | Élevée | Moyenne | Faible | Calcul |
|---|---|---|---|---|---|---|---|---|---|
| Architecture | 70 | 70 | 76 | 95 | **95** | 0 | 0 | 5 | 100 − 1×5 = 95 |
| Qualité | 68 | 62 | 51 | 84 | **85** | 0 | 3 | 3 | 100 − 4×3 − 1×3 = 85 |
| Sécurité | 87 | 80 | 69 | 79 | **99** | 0 | 0 | 1 | 100 − 1×1 = 99 |
| Tests | 74 | 72 | 70 | 99 | **100** | 0 | 0 | 0 | 100 |
| Performance | 57 | 61 | 53 | 79 | **88** | 0 | 1 | 8 | 100 − 4×1 − 1×8 = 88 |
| Dépendances | 73 | 65 | 50 | 81 | **89** | 1 | 0 | 1 | 100 − 10×1 − 1×1 = 89 |
| Documentation | — | 78 | 72 | 88 | **87** | 0 | 1 | 9 | 100 − 4×1 − 1×9 = 87 |

Barème : 100 − 25 par Critique, 10 par Élevée, 4 par Moyenne, 1 par Faible, plancher 0, sur les constats non fermés (une décision documentée reste comptée) ; un constat fusionné compte une fois, dans son axe principal.

## Cinq constats majeurs

1. **AUD-DEP-35 — Image postgres passée de 18 à 19 (9fb9032) sans procédure de montée de version majeure : sur un volume existant, l'image 19 initialise un cluster vide dans /var/lib/postgresql/19/docker et Argos redémarre sur une base vide** (Ouvert). Le compose démarre `postgres:19` sur un volume préparé par la 18 : l'image range les données par version majeure, le serveur 19 crée donc une base vide à côté de l'ancienne, ARGOS et Keycloak repartent sans données ni comptes, sans erreur, et la rotation des sauvegardes efface en deux semaines les archives valides. Mesure conservatoire : revenir à `postgres:18` et ne pas redéployer avant une procédure de montée.
1. **AUD-QUA-24 — La file d'enrichissement ne reporte pas un signal en erreur : il reste en tête de file (ORDER BY prochain_essai_le, lot de 5 toutes les 30 s), sans tentative comptée, et cinq signaux en échec persistant bloquent tout l'enrichissement KEV/NVD** (Ouvert). Inchangé depuis le 28/11 : un signal en erreur reste en tête de la file d'enrichissement, et cinq signaux en échec bloquent tout le reste.
1. **AUD-QUA-26 — La frontière « panne d'accès aux données » capture IllegalStateException (44 sites) et non ErreurBase : 64 traductions de SQLException lèvent encore une IllegalStateException brute, et des erreurs de programmation de même type sont absorbées sans relance** (Ouvert). Inchangé : la frontière « panne d'accès aux données » capture IllegalStateException (44 sites) et non la hiérarchie du domaine, ce qui absorbe aussi des erreurs de programmation.
1. **AUD-PER-31 — Débit de la file d'enrichissement fixé à 5 signaux toutes les 30 s (14 400 par jour), tous signaux confondus, CVE ou non : un amorçage OSV met des jours à s'écouler et retarde d'autant l'enrichissement (KEV, EPSS) des avis nouveaux** (Ouvert). Inchangé : le débit de la file d'enrichissement est fixé à 5 signaux toutes les 30 s, sans réglage ni mesure de retard.
1. **AUD-DOC-30 — Après le passage de l'image postgres en 19 (9fb9032), 11 passages de la documentation citent encore PostgreSQL 18, et la procédure « Mettre à jour » du guide (git pull, docker compose up) ne prévient pas qu'un changement de version majeure démarre une base vide** (Ouvert). La documentation cite encore PostgreSQL 18 en 11 endroits et la procédure « Mettre à jour » du guide (git pull, docker compose up) est précisément celle qui déclenche AUD-DEP-35.

## Thèmes transverses

- **Les sprints 1 et 2 sont livrés et prouvés** — Les trois Élevés du 28/11 sont fermés, chacun par un test qui exerce le cas refusé : propriétaire hors liste sans requête vers la forge, import borné, santé détaillée réservée, sauvegardes chiffrées par age, publication du desktop sous gates atteignables, client qui n'installe plus rien seul, typage strict sans erreur. (AUD-SEC-34, AUD-DEP-29, AUD-PER-30, AUD-SEC-35, AUD-SEC-36, AUD-SEC-07, AUD-SEC-33, AUD-DEP-30, AUD-QUA-27)
- **Une mise à jour automatique peut casser l'exploitation** — Renovate a proposé et la PR #91 a fusionné une montée de version majeure de la base sans procédure, sans garde au démarrage et sans règle qui réserve ces montées à une revue ; la CI ne la détecte pas, car les tests Dev Services n'épinglent pas l'image et partent d'une base vide. (AUD-DEP-35, AUD-DOC-30)
- **Les frontières d'erreur et la file d'enrichissement attendent leur sprint** — Le sprint 3 du 28/11 est rédigé mais pas commencé : la règle des frontières capture toujours IllegalStateException, six boucles planifiées y échappent, et la file d'enrichissement reste bloquable. (AUD-QUA-26, AUD-QUA-25, AUD-QUA-24, AUD-PER-31, AUD-QUA-06)
- **Le suivi OpenSpec décale du dépôt dans les deux sens** — Des décisions consignées (cinq ADR acceptés) ne sont pas reportées dans les ADR, des changements terminés ne sont pas archivés, une tâche déjà faite est décrite comme à faire, et le registre des spécifications annonce 2 changements actifs pour 20. (AUD-ARC-14, AUD-DEP-33, AUD-DOC-31)
- **Fermé sur le poste, à vérifier sur le NAS et chez les utilisateurs** — Plusieurs fermetures restent à confirmer hors du poste de développement : mise à jour d'un poste emballé (recette R-8), restauration d'une sauvegarde chiffrée sur le NAS, amorçage OSV réel, et clients desktop 0.1.0 qui installeront seuls la prochaine version sans le nouveau code. (AUD-DEP-29, AUD-SEC-07, AUD-PER-30, AUD-SEC-33)

## Sprints

| Sprint | Titre | À traiter | Charge (j) |
|---|---|---|---|
| 1 | Montée de la base et imports | 2 | 1,25 à 4 |
| 2 | Frontières d'erreur et file d'enrichissement | 9 | 6 à 19 |
| 3 | Données, isolation et contrats | 9 | 6 à 19 |
| 4 | Décisions et cohérence des modules | 3 | 0,75 à 3 |
| 5 | Documentation alignée | 10 | 3,25 à 12 |

Détail : [sprints.md](sprints.md).

## Chemin critique

- **AUD-DEP-35** — Condition de tout redéploiement sur le NAS ; débloque l'alignement de la documentation (AUD-DOC-30).
- **AUD-QUA-06** — La migration du JDBC hors noyau vers l'utilitaire commun permet de traduire les SQLException en erreurs du domaine (AUD-QUA-26), puis d'aligner les six boucles (AUD-QUA-25) et l'arc42 §8 (AUD-DOC-25).
- **AUD-DEP-33** — Archiver les changements terminés remet le registre des spécifications d'accord avec le dépôt (AUD-DOC-31).
- **AUD-PER-10** — La pagination commune des listes d'exploitation permet d'annoncer un total exact dans « Ma veille » (AUD-PER-37).

## Écarts restants de l'audit d'accessibilité

L'audit d'accessibilité des mises en page (17/11) listait six écarts restants. Le delta du 28 au 29/11 ne touche aucun d'eux : cinq restent ouverts et un partiel, comme au 28/11.

- Lecteur d'écran : aucune restitution vérifiée avec NVDA, JAWS ou VoiceOver — **toujours ouvert**
- Espacement du texte et zoom (RGAA 10.4, 10.12) non contrôlés — **toujours ouvert**
- Polices de titrage gothiques (UnifrakturMaguntia, UnifrakturCook) : lisibilité non mesurée — **toujours ouvert**
- Thèmes RGAA sans objet dans les mises en page (cadres, multimédia, tableaux, formulaires, scripts, consultation) — **toujours ouvert**
- Veille réelle : 320 px, 375 px et mouvement réduit contrôlés sur le seul jeu d'exemple ; titres très longs non essayés sur des données de production — **partiel**
- AFF-05-S1 : la publication au catalogue serveur (catalog/mises-en-page.json) n'est pas bloquée par le contrôle de contraste du registre de l'IHM — **toujours ouvert**

## Angles morts

- Exécutions GitHub Actions non observables d'ici (API bloquée) : réglages de la règle d'étiquettes et de l'environnement d'approbation vérifiés par les seules preuves écrites dans le dépôt ; cas « test cassé » et « approbation rejetée » de la publication non exercés.
- Comportement réel de `postgres:19` sur un volume de la 18 et essai de sauvegarde et de restauration non rejoués ici (pas de Docker) : AUD-DEP-35 repose sur la documentation de l'image et sur le compose.
- Recettes sur le NAS non jouées : amorçage OSV réel, restauration chiffrée, mise à jour d'un poste emballé (R-8).
- Binaire Electron non téléchargé : les tests du desktop tournent sur des doubles.
- Pas de graphe d'appels complet : graphe des modules reconstruit par les imports, sans ArchUnit ; code atteint par réflexion ou injection mal couvert ; tâches OpenSpec repérées par leurs identifiants AUD-*.
- Audit d'accessibilité non rejoué (le delta ne touche pas l'IHM au-delà des types).

## Fichiers

- [etat.md](etat.md) — statut de chaque constat des audits précédents
- [findings.md](findings.md) et [findings.json](findings.json) — tous les constats, avec statut, vérification, sprint et dépendances
- [sprints.md](sprints.md) et [sprints-meta.json](sprints-meta.json) — ordre de correction
- [architecture.md](architecture.md) — découpage observé et diagramme
- [plan-action.md](plan-action.md) — classement par urgence
- [../2026-11-28/](../2026-11-28/README.md), [../2026-11-21/](../2026-11-21/README.md) et [../2026-11-20/](../2026-11-20/README.md) — mises à jour précédentes ; [../2026-11-17/](../2026-11-17/README.md) — audit initial
