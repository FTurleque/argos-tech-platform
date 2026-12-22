# Audit technique d'ARGOS — mise à jour du 2026-12-05

> **Tableau de bord** : [`tableau-de-bord.html`](tableau-de-bord.html), page autonome à ouvrir dans un navigateur (données de ce rapport intégrées, aucun serveur requis).

**41 constats restent à traiter sur 249** (1 Élevée, 11 Moyenne, 29 Faible).

## Contexte

Septième mise à jour de l'audit (17/11 : 9d96406 ; 20/11 : 54add78 ; 21/11 : b142695 ; 28/11 : f441c47 ; 30/11 : 8c6c5b3 ; 02/12 : cb0c1f0 ; 03/12 : adc2ca0, mise à jour ciblée sur la documentation). Référence : l'audit du 03/12 (239 constats, 35 à traiter). Delta adc2ca0..5be2c83 : 84 commits (PR #124 à #145), 170 fichiers dont 93 hors OpenSpec, outillage de l'assistant et documentation (+5 410 / −552). Il renforce la lecture de flux et de pages distants face à un serveur hostile (« R-19 » : contenu décompressé borné à 8 Mio, gzip, redirections, réponses 1xx, en-têtes, imbrication, analyses simultanées), sert et affiche les faits de la source dans « Ma veille » (« PRF-11 »), rend la veille lisible dans l'IHM, rend le client desktop mono-instance et verse les spécifications de suivi (sujets, entités, baromètres emploi, enrichissement de « Ma veille »). Tous les constats restants ont été rejoués à 5be2c83, y compris ceux hors documentation que l'audit du 03/12 avait reconduits du 02/12, puis le delta a été audité sur les sept axes. Mesures : intégration continue GitHub sur 5be2c83 (exécution 47396198614, tous jobs réussis) — serveur `mvn clean verify` (JDK 17, postgres:18) : 1 709 tests, 0 échec, 1 ignoré, puis 4 tests d'intégration ; IHM 246 tests `node --test` et 77 Vitest ; desktop 118 ; scripts 184 ; E2E 37 et accessibilité ; rejoué ici dans des copies : IHM 323/323, vue-tsc sans erreur, build (JS 250 kB, 81 kB gzippé) ; desktop 118/118 et typage strict ; scripts 184/184 ; tests des hooks 15 réussis, 2 ignorés ; `npm audit --omit=dev` : 0 vulnérabilité (IHM, desktop) ; contrôles documentaires (verifier-docs avec rendu des 174 diagrammes, nommage, configuration, royaume) sans erreur ; liens et ancres de 488 fichiers Markdown : une seule cible absente, attendue ; `gh release list` : seule la version 0.1.0 du desktop est publiée. La suite Maven lancée sur le poste du mainteneur est restée bloquée avant la compilation et n'a pas pu être relancée : la preuve serveur est celle de la CI.

## Bilan des constats

| Statut | Nombre |
|---|---|
| Fermé | 41 |
| Fermé avec réserve | 98 |
| Partiel | 6 |
| Ouvert | 35 |
| Décision documentée | 3 |
| Info | 66 |

Le delta ne corrige presque rien de ce qui restait : sur les 35 constats à traiter le 03/12, 3 sont fermés (AUD-TST-38, AUD-DOC-26 et AUD-DOC-35, par les nouveaux contrôles de statuts et de versions), 6 sont partiels — dont 2 qui avancent : l'empaquetage du desktop réussit avec l'override de tar (AUD-DEP-36) et un passage d'inventaire est corrigé (AUD-DOC-49) — et 26 sont inchangés, dont l'Élevé AUD-QUA-38 (connexion au portail en HTTP depuis un autre poste). Aucun des 137 passages documentaires relevés le 03/12 par AUD-DOC-41 à 48 et AUD-DOC-50 n'a été corrigé. En revanche, le travail neuf est solide : les bornes face à un serveur hostile existent et sont éprouvées par de vrais tests (bombe gzip, serveur brut sur socket), le Markdown des sources n'atteint jamais l'IHM sous forme de HTML, l'isolation du desktop est intacte et la base reste sur PostgreSQL 18. Le delta ajoute 10 constats, dont 9 à traiter : une Moyenne (une seule place d'analyse pour toute la veille web, qu'un compte peut monopoliser) et huit Faibles.

Détail constat par constat : [etat.md](etat.md).

## Notes par axe

Les notes du 03/12 d'Architecture, de Performance et de Dépendances reconduisaient celles du 02/12 ; celles du 05/12 sont recalculées sur tous les constats rejoués. Sécurité baisse (100 → 96) avec AUD-SEC-41, Performance (93 → 91) avec les deux constats de mémoire et d'analyse du Markdown ; Dépendances passe à 96 parce que le recalcul ne compte que les quatre constats encore ouverts, sans progrès réel depuis le 02/12.

| Axe | 17/11 | 20/11 | 21/11 | 28/11 | 30/11 | 02/12 | 03/12 | 05/12 | Élevée | Moyenne | Faible | Calcul |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Architecture | 70 | 70 | 76 | 95 | 95 | 98 | 98 | **98** | 0 | 0 | 2 | 100 − 1×2 = 98 |
| Qualité | 68 | 62 | 51 | 84 | 85 | 92 | 77 | **76** | 1 | 2 | 6 | 100 − 10×1 − 4×2 − 1×6 = 76 |
| Sécurité | 87 | 80 | 69 | 79 | 99 | 90 | 100 | **96** | 0 | 1 | 0 | 100 − 4×1 = 96 |
| Tests | 74 | 72 | 70 | 99 | 100 | 94 | 92 | **92** | 0 | 1 | 4 | 100 − 4×1 − 1×4 = 92 |
| Performance | 57 | 61 | 53 | 79 | 88 | 93 | 93 | **91** | 0 | 1 | 5 | 100 − 4×1 − 1×5 = 91 |
| Dépendances | 73 | 65 | 50 | 81 | 89 | 94 | 94 | **96** | 0 | 0 | 4 | 100 − 1×4 = 96 |
| Documentation | — | 78 | 72 | 88 | 87 | 85 | 69 | **68** | 0 | 6 | 8 | 100 − 4×6 − 1×8 = 68 |

Barème : 100 − 25 par Critique, 10 par Élevée, 4 par Moyenne, 1 par Faible, plancher 0, sur les constats non fermés (une décision documentée reste comptée) ; un constat fusionné compte une fois, dans son axe principal.

## Cinq constats majeurs

1. **AUD-QUA-38 — La connexion au portail web échoue depuis tout autre poste en HTTP : le défi PKCE emploie crypto.subtle, absent hors contexte sécurisé** (Ouvert). Inchangé depuis le 03/12 : depuis un autre poste, le portail servi en HTTP n'a pas accès à crypto.subtle, le défi PKCE échoue et l'IHM affiche « Fournisseur d'identité injoignable » ; le guide ouvre toujours le portail en http://192.168.1.20:8080.
1. **AUD-SEC-41 — Une seule place d'analyse pour toute la veille web : un compte qui collecte 10 fois par minute des sources lentes (10 s chacune) l'occupe en continu** (Ouvert). Nouveau : la veille web n'a qu'une place d'analyse pour l'instance ; un compte qui collecte dix fois par minute des sources lentes qu'il contrôle l'occupe en continu, et les autres comptes, les passages planifiés et la collecte des profils sont refusés ou remis.
1. **AUD-QUA-31 — Un signal peut sortir de la file de corrélation sans être corrélé, avec le journal pour seule trace : mise en file hors transaction, aucun rattrapage, abandon après huit tentatives (contre COR-14)** (Ouvert). Inchangé : un signal peut sortir de la file de corrélation sans être corrélé, avec le journal pour seule trace.
1. **AUD-QUA-39 — L’outil MCP get_regulatory_changes renvoie un résumé produit par l’IA sans la mention « produit par l’IA » exigée par IAG-05** (Ouvert). Inchangé : l'outil MCP get_regulatory_changes renvoie un résumé produit par l'IA sans la mention qui l'identifie comme tel.
1. **AUD-TST-34 — La garde de version a cassé l'essai de sauvegarde et de restauration : scripts/essai-sauvegarde-restauration.sh copie compose.yaml sans verifier-version-donnees.sh, et postgres ne démarre plus** (Ouvert). Inchangé : la garde de version a cassé l'essai de sauvegarde et de restauration, qu'aucun job n'exécute ; la restauration d'une sauvegarde n'est donc prouvée nulle part.

## Thèmes transverses

- **Le travail neuf est solide, l'ancien n'avance pas** — Les bornes R-19 et les faits de la source sont réels, testés et sans régression d'isolation ; mais 26 des 35 constats du 03/12 sont inchangés et 6 seulement partiels, dont l'Élevé de connexion, et aucun n'est cité par le suivi du mainteneur. (AUD-SEC-42, AUD-QUA-38, AUD-QUA-31, AUD-QUA-39, AUD-TST-34)
- **La capacité d'analyse de la veille web est partagée sans équité** — Les bornes protègent contre un serveur hostile, pas contre un compte qui garde la seule place d'analyse ; la borne portée à 8 Mio multiplie la mémoire par analyse, et un gzip trop gros est refusé sous un faux motif. (AUD-SEC-41, AUD-PER-42, AUD-QUA-41)
- **« Ma veille » s'enrichit sans garde de coût** — Les faits de la source sont lus par trois requêtes groupées, mais rien ne garde ce nombre, le Markdown est réanalysé à chaque consultation, la couche api porte désormais une règle métier, et le total reste faux au-delà de 200 fiches. (AUD-PER-43, AUD-TST-39, AUD-ARC-29, AUD-PER-37)
- **Les contrôles documentaires progressent, la documentation relevée non** — Les nouveaux contrôles ont fermé les versions et statuts recopiés (DOC-26, DOC-35, TST-38), mais aucun des passages faux relevés le 03/12 en sécurité, exploitation, architecture et spécifications n'est corrigé, et les nouveaux changements OpenSpec citent des classes de test absentes. (AUD-DOC-41, AUD-DOC-44, AUD-DOC-46, AUD-DOC-47, AUD-DOC-52)
- **Preuves d'exploitation toujours absentes** — Restauration non exécutée, tests des hooks hors CI, installeurs construits hors de la plage de tar, client 0.2.0 annoncé mais non publié. (AUD-TST-34, AUD-DEP-03, AUD-TST-35, AUD-DEP-36, AUD-DEP-37)

## Sprints

| Sprint | Titre | À traiter | Charge (j) |
|---|---|---|---|
| 1 | Connexion, preuves et garde-fous | 6 | 2,25 à 8 |
| 2 | Veille complète, traitements de fond et mention IA | 9 | 3,75 à 13 |
| 3 | Veille web sous charge | 3 | 1,5 à 5 |
| 4 | Bornes, IHM, structure et changements à solder | 9 | 3 à 11 |
| 5 | Documentation : contrôles, sécurité, exploitation et architecture | 8 | 3,5 à 12 |
| 6 | Documentation : spécifications, preuves, versions et inventaires | 6 | 2,25 à 8 |

Détail : [sprints.md](sprints.md).

## Chemin critique

- **AUD-QUA-38** — Condition pour que le portail serve un autre poste que le serveur ; la recette de connexion du sprint 1 en dépend.
- **AUD-TST-34** — Réparer l'essai de sauvegarde et de restauration permet de l'exécuter dans un job (AUD-DEP-03).
- **AUD-QUA-39** — La mention « produit par l'IA » dans MCP précède la fiche qui la décrit (AUD-DOC-47).
- **AUD-TST-37** — Le contrôle des ancres sous toutes les formes précède la correction des preuves de test citées (AUD-DOC-48).
- **AUD-DOC-50** — Corriger les documents des changements actifs précède leur archivage (AUD-DEP-33).

## Écarts restants de l'audit d'accessibilité

L'audit d'accessibilité des mises en page n'a pas été rejoué en entier ; l'E2E d'accessibilité de la CI passe sur 5be2c83. Les écarts listés le 17/11 gardent leur dernier statut.

- Lecteur d'écran : aucune restitution vérifiée avec NVDA, JAWS ou VoiceOver — **toujours ouvert**
- Espacement du texte et zoom (RGAA 10.4, 10.12) non contrôlés — **toujours ouvert**
- Polices de titrage gothiques (UnifrakturMaguntia, UnifrakturCook) : lisibilité non mesurée — **toujours ouvert**
- Thèmes RGAA sans objet dans les mises en page (cadres, multimédia, tableaux, formulaires, scripts, consultation) — **toujours ouvert**
- Veille réelle : 320 px, 375 px et mouvement réduit contrôlés sur le seul jeu d'exemple ; titres très longs non essayés sur des données de production — **partiel**
- AFF-05-S1 : la publication au catalogue serveur (catalog/mises-en-page.json) n'est pas bloquée par le contrôle de contraste du registre de l'IHM — **toujours ouvert**

## Angles morts

- Suite Maven du poste du mainteneur bloquée avant la compilation (aucune sortie après « Building ») ; son arrêt n'a pas été autorisé : la preuve serveur est l'exécution 47396198614 de la CI sur 5be2c83.
- La branche main a reçu au moins un commit après la base (8ec6271, CI en cours le 05/12 à 01:01) : il n'est pas audité.
- AUD-SEC-41 établi par lecture du code et calcul, sans serveur lent réel ; AUD-PER-42 et AUD-PER-43 non mesurés ; empaquetage desktop essayé sur Linux seulement (NSIS et DMG non essayés).
- Essais Docker (sauvegarde, restauration, garde de version) et recettes sur le NAS non joués ; connexion HTTP depuis un autre poste non rejouée de bout en bout.
- CLI OpenSpec absente : `openspec validate --strict` non rejoué ; sources externes des nouveaux changements (TMDB, MusicBrainz, France Travail) et captures du guide Keycloak non vérifiées.
- Pas de graphe d'appels complet ; Playwright et audit d'accessibilité non rejoués localement.

## Fichiers

- [etat.md](etat.md) — statut de chaque constat des audits précédents
- [findings.md](findings.md) et [findings.json](findings.json) — tous les constats, avec statut, vérification, sprint et dépendances
- [sprints.md](sprints.md) et [sprints-meta.json](sprints-meta.json) — ordre de correction
- [architecture.md](architecture.md) — découpage observé et diagramme
- [plan-action.md](plan-action.md) — classement par urgence
- [../2026-12-03/](../2026-12-03/README.md), [../2026-12-02/](../2026-12-02/README.md), [../2026-11-30/](../2026-11-30/README.md), [../2026-11-28/](../2026-11-28/README.md), [../2026-11-21/](../2026-11-21/README.md) et [../2026-11-20/](../2026-11-20/README.md) — mises à jour précédentes ; [../2026-11-17/](../2026-11-17/README.md) — audit initial
