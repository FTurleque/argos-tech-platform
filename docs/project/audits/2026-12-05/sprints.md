# Ordre de correction — mise à jour du 2026-12-05

Le plan d'action ([plan-action.md](plan-action.md)) classe par urgence ; ce document classe par **ordre d'exécution**, qui prime en cas de divergence. Seuls les constats qui restent à traiter sont affectés à un sprint ; les constats Documentation forment le dernier sprint.

## Vue d'ensemble

| Sprint | Titre | À traiter | dont partiels | Élevée | Moyenne | Faible | Charge (j) |
|---|---|---|---|---|---|---|---|
| 1 | Connexion, preuves et garde-fous | 6 | 2 | 1 | 1 | 4 | 2,25 à 8 |
| 2 | Veille complète, traitements de fond et mention IA | 9 | 1 | 0 | 3 | 6 | 3,75 à 13 |
| 3 | Veille web sous charge | 3 | 0 | 0 | 1 | 2 | 1,5 à 5 |
| 4 | Bornes, IHM, structure et changements à solder | 9 | 1 | 0 | 0 | 9 | 3 à 11 |
| 5 | Documentation : contrôles, sécurité, exploitation et architecture | 8 | 0 | 0 | 4 | 4 | 3,5 à 12 |
| 6 | Documentation : spécifications, preuves, versions et inventaires | 6 | 2 | 0 | 2 | 4 | 2,25 à 8 |

Charge totale : **16,25 à 57 jours** — enveloppe (S 0,25 à 1 j, M 1 à 3 j, L 3 à 8 j) hors revue, allers-retours de CI et arbitrages écrits. Un constat partiel garde l'effort estimé au 17/11 : le reste à faire est souvent plus court.

## Chemin critique

- **AUD-QUA-38** (M, sprint 1) — Condition pour que le portail serve un autre poste que le serveur ; la recette de connexion du sprint 1 en dépend.
- **AUD-TST-34** (S, sprint 1) — Réparer l'essai de sauvegarde et de restauration permet de l'exécuter dans un job (AUD-DEP-03).
- **AUD-QUA-39** (S, sprint 2) — La mention « produit par l'IA » dans MCP précède la fiche qui la décrit (AUD-DOC-47).
- **AUD-TST-37** (S, sprint 5) — Le contrôle des ancres sous toutes les formes précède la correction des preuves de test citées (AUD-DOC-48).
- **AUD-DOC-50** (S, sprint 4) — Corriger les documents des changements actifs précède leur archivage (AUD-DEP-33).

## Sprint 1 — Connexion, preuves et garde-fous

**Pourquoi ici.** La connexion au portail depuis un autre poste ne fonctionne pas, et les preuves de la sauvegarde, des hooks et des installeurs restent hors service. Aucun de ces six constats n'a avancé depuis le 03/12.

**Critère de sortie.** La connexion au portail depuis un autre poste fonctionne par la voie que le guide décrit, jouée une fois ; l’essai de sauvegarde et de restauration passe en entier dans un job de CI ; un job de CI exécute les tests des hooks ; les installeurs se construisent avec le verrou de dépendances ; le client desktop publié est celui du dépôt.

**Charge.** 2,25 à 8 jours. Déjà engagés (partiels) : AUD-DEP-03, AUD-DEP-36.

**Ordre interne.** AUD-QUA-38 → AUD-TST-34 → AUD-DEP-03 → AUD-TST-35 → AUD-DEP-36 → AUD-DEP-37.
Dépendances internes : AUD-DEP-03 après AUD-TST-34.

**Prérequis des sprints antérieurs.** aucun.

| ID | Statut | Sévérité | Axes | Effort | Titre |
|---|---|---|---|---|---|
| AUD-QUA-38 | Ouvert | Élevée | Qualité, Documentation | M | La connexion au portail web échoue depuis tout autre poste en HTTP : le défi PKCE emploie crypto.subtle, absent hors contexte sécurisé |
| AUD-TST-34 | Ouvert | Moyenne | Tests, Dépendances | S | La garde de version a cassé l'essai de sauvegarde et de restauration : scripts/essai-sauvegarde-restauration.sh copie compose.yaml sans verifier-version-donnees.sh, et postgres ne démarre plus |
| AUD-DEP-03 | Partiel | Faible | Dépendances | S | L’essai de restauration n’est exécuté par aucun job et ne démarre plus |
| AUD-TST-35 | Ouvert | Faible | Tests, Sécurité | S | Les tests des hooks de l’assistant (gardes des commandes, des écritures et des secrets) ne sont exécutés par aucun job de la CI |
| AUD-DEP-36 | Partiel | Faible | Dépendances, Tests | S | L'override tar 8.0.5 impose une majeure hors de la plage d'electron-builder et de node-gyp, sans qu'aucun empaquetage ne l'ait exercée |
| AUD-DEP-37 | Ouvert | Faible | Dépendances, Documentation | S | La version 0.2.0 du client desktop, que le guide demande d’installer avec le serveur, n’est pas publiée : sa publication attend une approbation depuis le 01/12 |

## Sprint 2 — Veille complète, traitements de fond et mention IA

**Pourquoi ici.** Un avis peut sortir de la file de corrélation avec pour seule trace une ligne de journal, « Ma veille » tronque les fiches au-delà de 200, la purge des versions parcourt tous les signaux et MCP restitue un résumé de l’IA sans sa mention : ce sont les défauts qui touchent ce que l’utilisateur lit. Les faits de la source livrés le 04/12 ajoutent deux défauts sur le même écran : un Markdown réanalysé à chaque consultation et un nombre de requêtes que rien ne garde.

**Critère de sortie.** Le sort d’un signal qui épuise ses tentatives de corrélation est écrit dans la spécification correlation-impact et testé ; un test montre qu’une panne de mise en file ne perd pas la corrélation ; « Ma veille » rend un total exact au-delà de 200 fiches ; toute clé étrangère vers une table purgée est indexée ; les règles de purge et les frontières d’erreur suivent la règle décidée ; get_regulatory_changes porte la mention « produit par l’IA », testée ; l'extrait des faits de la source est calculé une fois, à la collecte ou en cache ; un test garde le nombre de requêtes d'une page de « Ma veille ».

**Charge.** 3,75 à 13 jours. Déjà engagés (partiels) : AUD-PER-37.

**Ordre interne.** AUD-QUA-31 → AUD-PER-37 → AUD-PER-39 → AUD-QUA-32 → AUD-QUA-33 → AUD-QUA-34 → AUD-QUA-39 → AUD-PER-43 → AUD-TST-39.

**Prérequis des sprints antérieurs.** aucun.

| ID | Statut | Sévérité | Axes | Effort | Titre |
|---|---|---|---|---|---|
| AUD-QUA-31 | Ouvert | Moyenne | Qualité, Architecture, Performance | M | Un signal peut sortir de la file de corrélation sans être corrélé, avec le journal pour seule trace : mise en file hors transaction, aucun rattrapage, abandon après huit tentatives (contre COR-14) |
| AUD-PER-37 | Partiel | Faible | Performance | S | « Ma veille » tronque en silence les fiches réglementaires au-delà de 200 et annonce un total faux |
| AUD-PER-39 | Ouvert | Moyenne | Performance | S | La purge des versions d'avis fait parcourir signal en entier pour chaque version supprimée : signal.current_version_id n'est pas indexé |
| AUD-QUA-32 | Ouvert | Faible | Qualité, Architecture | S | Une erreur imprévue dans une règle de purge arrête les suivantes : EXP-24 demande de poursuivre, ADR-0041 accepté demande de remonter l’erreur |
| AUD-QUA-33 | Ouvert | Faible | Qualité | M | La frontière d'erreur est écrite de deux façons et la forme manuelle classe une panne d'accès aux données en erreur imprévue |
| AUD-QUA-34 | Ouvert | Faible | Qualité | S | Deux clauses d’erreur restent non tenues : pile journalisée deux fois sur deux chemins de fond, cause d’une IOException perdue au chargement du catalogue |
| AUD-QUA-39 | Ouvert | Moyenne | Qualité, Sécurité | S | L’outil MCP get_regulatory_changes renvoie un résumé produit par l’IA sans la mention « produit par l’IA » exigée par IAG-05 |
| AUD-PER-43 | Ouvert | Faible | Performance | S | « Ma veille » réanalyse à chaque consultation jusqu’à 20 000 caractères de Markdown par avis, soit jusqu’à 4 millions de caractères pour une page de 200 éléments, sans mesure |
| AUD-TST-39 | Ouvert | Faible | Tests | S | Le nombre de requêtes de « Ma veille » n’est gardé par aucun test alors que les faits de la source y ajoutent deux lectures |

## Sprint 3 — Veille web sous charge

**Pourquoi ici.** Les bornes « serveur hostile » du 04/12 tiennent un serveur à la fois, mais la veille web n'a qu'une place d'analyse pour toute l'instance : un compte qui collecte des sources lentes la garde et fait refuser les collectes des autres. Le même chantier règle le motif d'un gzip trop gros et la mémoire consommée par la borne portée à 8 Mio. Vient après le sprint 2 parce que ses tests de charge réutilisent la garde du nombre de requêtes.

**Critère de sortie.** Un compte ne peut pas occuper seul la capacité d'analyse de la veille web (quota par compte ou file équitable), démontré par un test avec un serveur lent ; un contenu gzip trop gros est refusé avec le motif « contenu trop volumineux » ; la mémoire d'une analyse à 8 Mio est mesurée et bornée par une seule copie du contenu.

**Charge.** 1,5 à 5 jours.

**Ordre interne.** AUD-SEC-41 → AUD-QUA-41 → AUD-PER-42.

**Prérequis des sprints antérieurs.** aucun.

| ID | Statut | Sévérité | Axes | Effort | Titre |
|---|---|---|---|---|---|
| AUD-SEC-41 | Ouvert | Moyenne | Sécurité | M | Une seule place d'analyse pour toute la veille web : un compte qui collecte 10 fois par minute des sources lentes (10 s chacune) l'occupe en continu |
| AUD-QUA-41 | Ouvert | Faible | Qualité | S | Un contenu gzip dont la forme compressée dépasse 8 Mio est tronqué par le transport puis refusé comme « erreur réseau » au lieu de « contenu trop volumineux » |
| AUD-PER-42 | Ouvert | Faible | Performance | S | La borne de contenu web passe de 2 à 8 Mio alors qu’une récupération copie le contenu quatre fois en mémoire avant même l’arbre ROME |

## Sprint 4 — Bornes, IHM, structure et changements à solder

**Pourquoi ici.** Reliquats de moindre portée. AUD-ARC-27 déplace un enregistrement qu’importent les fichiers de la file de corrélation modifiés au sprint 2 : il passe après lui. L’archivage des changements livrés vient ici parce qu’il attend la publication du sprint 1 et que la documentation des sprints 5 et 6 décrit l’état qu’il produit ; leurs documents se corrigent juste avant (AUD-DOC-50), tant qu’ils sont contrôlés. AUD-ARC-29 sort de la couche api la règle d'atteinte des versions ajoutée par les faits de la source, après les corrections de « Ma veille » du sprint 2.

**Critère de sortie.** check_dependency et la liste des invitations sont bornés ou paginés ; la pagination des listes de l’IHM a une seule écriture ; l’écran d’intégrité et les listes paginées du radar ont un parcours E2E avec mesure d’accessibilité ; SignalEnAttente a quitté le socle technique ; les documents des quatre changements actifs décrivent le code, puis ces changements sont archivés ou leur maintien est écrit ; les deux commentaires sur la pile E2E sont exacts ; la règle d'atteinte des versions et la consigne de mise à jour vivent hors de la couche api et ne contredisent pas le niveau d'impact affiché.

**Charge.** 3 à 11 jours. Déjà engagés (partiels) : AUD-DEP-33.

**Ordre interne.** AUD-PER-40 → AUD-PER-41 → AUD-QUA-35 → AUD-TST-36 → AUD-ARC-27 → AUD-ARC-29 → AUD-DOC-50 → AUD-DEP-33 → AUD-QUA-40.
Dépendances internes : AUD-DEP-33 après AUD-DOC-50.

**Prérequis des sprints antérieurs.** AUD-DEP-37 (sprint 1), AUD-PER-43 (sprint 2)

| ID | Statut | Sévérité | Axes | Effort | Titre |
|---|---|---|---|---|---|
| AUD-PER-40 | Ouvert | Faible | Performance | S | L'outil MCP check_dependency rend toutes les failles d'un paquet sans borne et lit les signaux un par un |
| AUD-PER-41 | Ouvert | Faible | Performance | S | La liste des invitations d’un espace rend tout l’historique, sans page ni purge |
| AUD-QUA-35 | Ouvert | Faible | Qualité | S | Le composant PaginationListe introduit par le delta n'est repris que par deux listes, la pagination restant recopiée dans trois autres écrans |
| AUD-TST-36 | Ouvert | Faible | Tests | S | L’écran « Intégrité des impacts » et les listes paginées du radar sont livrés sans parcours E2E ni mesure d’accessibilité |
| AUD-ARC-27 | Ouvert | Faible | Architecture | S | Le module technique execution porte un enregistrement métier des files de signaux (SignalEnAttente) avec sa lecture JDBC |
| AUD-ARC-29 | Ouvert | Faible | Architecture | M | La couche api porte désormais une règle métier : FaitsSource recalcule l’atteinte des versions (MatchRules) et rédige la consigne de mise à jour, contre arc42 §5 |
| AUD-DOC-50 | Ouvert | Faible | Documentation | S | Les documents des quatre changements actifs gardent « à écrire », des statuts « Proposé » et des tests cités dans des classes qui ne les portent pas |
| AUD-DEP-33 | Partiel | Faible | Dépendances, Documentation | S | Quatre changements OpenSpec fusionnés restent actifs, et la spec d’inventaire cite une exigence qu’elle ne contient pas |
| AUD-QUA-40 | Ouvert | Faible | Qualité | S | Deux commentaires du code disent l’import planifié des inventaires désactivé dans la pile E2E, qui l’exécute toutes les cinq secondes |

## Sprint 5 — Documentation : contrôles, sécurité, exploitation et architecture

**Pourquoi ici.** Les contrôles d’abord, puisqu’ils mesurent la correction ; puis ce qui trompe sur la sécurité et l’exploitation, et l’architecture.

**Critère de sortie.** Un test refuse une méthode inexistante sous les trois formes de citation ; arc42 §8 décrit les rôles de V22 et un retour arrière complet ; chaque passage cité par AUD-DOC-41, 43, 45 et 46 concorde avec le code, vérifié par une relecture en entier des fichiers touchés ; l'index des ADR dit pourquoi le numéro 0043 manque ; l'instance unique du client desktop et la licence de commonmark sont documentées.

**Charge.** 3,5 à 12 jours.

**Ordre interne.** AUD-TST-37 → AUD-DOC-42 → AUD-DOC-41 → AUD-DOC-43 → AUD-DOC-46 → AUD-DOC-45 → AUD-DOC-51 → AUD-DOC-53.

**Prérequis des sprints antérieurs.** aucun.

| ID | Statut | Sévérité | Axes | Effort | Titre |
|---|---|---|---|---|---|
| AUD-TST-37 | Ouvert | Faible | Tests, Documentation | S | verifier-docs ne contrôle les ancres de méthode que sous la forme chemin.java#méthode : 19 des 22 citations Classe#méthode de la documentation vivante lui échappent |
| AUD-DOC-42 | Ouvert | Moyenne | Documentation, Architecture | S | arc42 §8 n’est pas à jour des migrations : les traitements techniques y tournent sous le propriétaire des tables (état d’avant V22) et le retour arrière omet des objets |
| AUD-DOC-41 | Ouvert | Moyenne | Documentation, Sécurité | M | La sécurité et les droits sont décrits à tort : frontières de confiance, politiques RLS, rôles d’espace, défaut SMTP |
| AUD-DOC-43 | Ouvert | Moyenne | Documentation, Dépendances | S | Des procédures d’installation, d’exploitation et de test sont inapplicables ou incomplètes telles qu’écrites : clé de chiffrement, fournisseur d’identité local, tests de bout en bout |
| AUD-DOC-46 | Ouvert | Moyenne | Documentation, Architecture | M | arc42, ses diagrammes et le dossier qualité décrivent des comportements, des éléments ou un état de livraison que le code dément |
| AUD-DOC-45 | Ouvert | Faible | Documentation, Architecture | S | Des ADR acceptés gardent des notes de conséquences, de validation ou de traçabilité dépassées |
| AUD-DOC-51 | Ouvert | Faible | Documentation | S | Le numéro ADR-0043 manque à l'index et à arc42 §9.1 sans réservation ni explication, alors que 0044 à 0046 sont fusionnés |
| AUD-DOC-53 | Ouvert | Faible | Documentation | S | Deux apports du delta ne sont décrits par aucun document : l'instance unique du client desktop et la licence de commonmark au tableau des licences livrées |

## Sprint 6 — Documentation : spécifications, preuves, versions et inventaires

**Pourquoi ici.** En dernier : les fiches, les preuves, les versions et les inventaires se décrivent une fois le code, les contrôles et l’archivage fixés.

**Critère de sortie.** La documentation utilisateur, développeur, projet et architecture décrit le code au HEAD de fin de sprint et ne se contredit pas, établi par une relecture en entier contestée par un second lecteur ; verifier-docs passe avec les contrôles du sprint 5. Les changements OpenSpec actifs ne citent que des classes de test existantes.

**Charge.** 2,25 à 8 jours. Déjà engagés (partiels) : AUD-DOC-07, AUD-DOC-49.

**Ordre interne.** AUD-DOC-44 → AUD-DOC-47 → AUD-DOC-48 → AUD-DOC-07 → AUD-DOC-49 → AUD-DOC-52.

**Prérequis des sprints antérieurs.** AUD-QUA-39 (sprint 2), AUD-TST-37 (sprint 5)

| ID | Statut | Sévérité | Axes | Effort | Titre |
|---|---|---|---|---|---|
| AUD-DOC-44 | Ouvert | Moyenne | Documentation | M | Des fiches de spécification présentent comme absent, à faire ou ouvert ce qui est livré ou tranché |
| AUD-DOC-47 | Ouvert | Moyenne | Documentation | S | Des fiches de spécification décrivent un comportement que le code ne suit plus, dont la mention IA par MCP |
| AUD-DOC-48 | Ouvert | Faible | Documentation, Tests | S | Des preuves de test et des matrices de traçabilité citent des méthodes ou des classes absentes ou déplacées |
| AUD-DOC-07 | Partiel | Faible | Documentation | S | La fiche profils-veille dit de nouveau en attente la tâche 3.3, cochée |
| AUD-DOC-49 | Partiel | Faible | Documentation | S | Des inventaires et des listes de contrôles sont incomplets ou faux (interfaces sortantes, diagrammes, contrôles de la CI et de verifier-docs) |
| AUD-DOC-52 | Ouvert | Faible | Documentation | S | Les nouveaux changements de spécification citent des classes de test « étendues » qui n'existent pas, et enrichir-ma-veille garde « à écrire » pour PRF-11 livrée |

## Hors sprint

Constats Info (ce qui tient), décisions documentées et constats fermés. Ceux marqués **borne un risque** expliquent pourquoi un risque est déjà limité : ne pas les « corriger » par erreur.

- AUD-ARC-02 — Fermé — L'IHM et le desktop joignent le jeton OIDC et l'IHM embarquée est servie sans session (chemins statiques publics), sans test qui le prouve
- AUD-QUA-01 — Fermé avec réserve — La création de projet, l'ajout de dépôt et l'import manuel (SBOM, manifestes) n'ont toujours aucun point d'entrée en production ; seul l'import planifié des dépôts déjà configurés est branché
- AUD-QUA-02 — Fermé avec réserve — Le script de sauvegarde ne détecte pas l'échec de pg_dump (pas de pipefail) et sa rotation peut supprimer les bonnes sauvegardes
- AUD-QUA-20 — Fermé avec réserve — Les captures aux frontières isolent puis relancent les erreurs imprévues : un PURL mal encodé est déclaré illisible et la synchronisation continue (testé)
- AUD-SEC-34 — Fermé avec réserve — Inventaire et activité de projet : tout compte peut créer un espace, y rattacher n'importe quel dépôt GitHub/GitLab et en lire manifestes, SBOM, jalons et versions avec les jetons du serveur
- AUD-SEC-40 — Fermé avec réserve — Le hook controle-apres-ecriture exécute sans confirmation le scripts/verifier-nommage.mjs de tout dossier portant « .git » qui contient le fichier écrit
- AUD-TST-01 — Fermé avec réserve — Intégration continue en place (7 jobs sur push main et pull request) ; protection de main et exécutions non vérifiables depuis l'audit
- AUD-DEP-01 — Fermé avec réserve — compose.yaml ne transmet pas au conteneur 28 des 37 variables lues en production (SMTP, ARGOS_PUBLIC_URL, jetons de forge, audience OIDC, quotas IA, planifications) et 27 manquent dans .env.example : e-mails vers localhost:587, liens vers localhost:5173
- AUD-DEP-21 — Fermé avec réserve — L'image Docker ne fige plus l'émetteur OIDC (lu dans /api/v1/system/info) ; le desktop résout apiUrl/oidcUrl à l'emballage, mais l'adresse API de son IHM reste figée au build (AUD-DEP-29)
- AUD-DEP-24 — Fermé avec réserve — La base keycloak ajoutée dans le même PostgreSQL n'est ni sauvegardée ni restaurée : après une reprise, le royaume réimporté émet de nouveaux sujets OIDC et les comptes Argos (sujet_oidc UNIQUE) deviennent orphelins
- AUD-DEP-29 — Fermé avec réserve — L'installeur desktop publié par la CI est construit sans adresse de serveur (IHM figée sur http://localhost:8080) et remplace par mise à jour automatique tout client emballé pour un serveur distant ; ARGOS_API_URL à l'exécution, présenté comme parade, ne change que la CSP
- AUD-DEP-35 — Fermé avec réserve — Image postgres passée de 18 à 19 (9fb9032) sans procédure de montée de version majeure : sur un volume existant, l'image 19 initialise un cluster vide dans /var/lib/postgresql/19/docker et Argos redémarre sur une base vide
- AUD-ARC-04 — Fermé — Le protocole RLS « mécanisme unique » est réimplémenté quatre fois, avec des variantes divergentes
- AUD-ARC-05 — Fermé avec réserve — Un noyau partagé implicite (RLS, erreurs du domaine, appelant) est logé dans workspace et api.security, d'où cinq règles ArchUnit d'exception au cas par cas
- AUD-ARC-22 — Fermé — Les liens des alertes (signaux, radar, opportunités) visent /signaux/…, /espaces/…/radar et /profils/artiste/… : routes absentes de l'IHM (historique hash) et chemins non publics (401) ; aucune vue n'est atteignable depuis un courriel
- AUD-QUA-04 — Fermé avec réserve — Un seul modèle transactionnel JTA : plus aucun setAutoCommit en production (six au 21/11), 99 @Transactional et 21 QuarkusTransaction, verrouillé par TransactionsJtaTest
- AUD-QUA-17 — Fermé avec réserve — Fonctionnalités atteintes seulement par les tests : suggestions IA du radar jamais produites alors que leur décision est exposée en REST, collecte immédiate d'activité, trois méthodes sans appelant
- AUD-QUA-24 — Fermé avec réserve — La file d'enrichissement ne reporte pas un signal en erreur : il reste en tête de file (ORDER BY prochain_essai_le, lot de 5 toutes les 30 s), sans tentative comptée, et cinq signaux en échec persistant bloquent tout l'enrichissement KEV/NVD
- AUD-QUA-25 — Fermé avec réserve — Six boucles planifiées restent hors de la règle des frontières d'erreur (seule la panne d'accès aux données y est capturée) : une erreur imprévue à l'intégration d'une source web la laisse échue et en tête de file, si bien qu'elle interrompt chaque passage
- AUD-QUA-26 — Fermé — La frontière « panne d'accès aux données » capture IllegalStateException (44 sites) et non ErreurBase : 64 traductions de SQLException lèvent encore une IllegalStateException brute, et des erreurs de programmation de même type sont absorbées sans relance
- AUD-SEC-01 — Fermé avec réserve — Veille web : contrôle SSRF contournable par rebinding DNS (résolution vérifiée distincte de la résolution de connexion)
- AUD-SEC-03 — Fermé avec réserve — Journaux d'audit sans rétention ni bornage : un compte du fournisseur d'identité non invité écrit une ligne par requête
- AUD-SEC-05 — Fermé avec réserve — Aucun en-tête de sécurité HTTP sur l'IHM et l'API servies par Quarkus
- AUD-SEC-22 — Fermé avec réserve — Demande d'évolution : tout compte peut faire interroger GitHub/GitLab avec les jetons du serveur avant tout contrôle d'expertise (oracle d'existence sur dépôts privés, 10 appels/min/compte)
- AUD-SEC-29 — Fermé avec réserve — Royaume Keycloak livré pour l'installation (PR #28) sans protection contre la force brute ni politique de mot de passe, avec sslRequired « none » et des redirections à joker en http
- AUD-SEC-30 — Fermé avec réserve — Keycloak et Argos partagent le même compte PostgreSQL, superutilisateur de l'instance : la compromission de l'un donne la base de l'autre, clés de signature du royaume comprises, et la RLS d'Argos ne tient qu'au SET LOCAL ROLE
- AUD-SEC-33 — Fermé avec réserve — Mise à jour automatique du desktop sans authenticité : installeurs non signés, vérification Authenticode sautée faute de publisherName, empreinte SHA-512 servie par la même release
- AUD-SEC-35 — Fermé avec réserve — Import de SBOM et de manifestes sans limite de débit ni plafond de composants : corps de 24 Mio lu en mémoire et analysé en arbre JSON à chaque appel, recorrélation déclenchée
- AUD-TST-05 — Fermé avec réserve — Matrice point d'entrée × rôle versionnée (103 opérations, 6 rôles) tirée de /q/openapi
- AUD-PER-01 — Fermé avec réserve — Lancement manuel en tâche de fond (202) et amorçage OSV par archive ; les trois index modified_id.csv restent relus chaque heure
- AUD-PER-03 — Fermé — Corrélation par projet en N+1 aggravé : une transaction et une relecture du signal par signal, puis 3 à 5 instructions SQL par composant correspondant (rattachement, état précédent, upsert, transitions)
- AUD-PER-04 — Fermé avec réserve — Évaluation des alertes en N+1 par destinataire : 3 transactions et au moins 3 requêtes par membre, plus une requête par canal, synchrones dans le fil de corrélation
- AUD-PER-06 — Fermé avec réserve — « Ma veille » paginée et indexée : p95 185,5 ms sur le jeu avec abonnements et trois espaces (campagne du 2026-11-27) ; la page est extraite en mémoire d'une union bornée
- AUD-PER-18 — Fermé avec réserve — Opportunités sans date limite (toutes celles des flux RSS) restituées indéfiniment : ni LIMIT, ni pagination, ni purge
- AUD-PER-25 — Fermé — La corrélation réécrit chaque impact à chaque passage (updated_at = now() sans condition) : chaque nuit, mises à jour non HOT dans les 8 index de project_impact, et ordre « récents » de Ma veille faussé
- AUD-PER-31 — Fermé avec réserve — Débit de la file d'enrichissement fixé à 5 signaux toutes les 30 s (14 400 par jour), tous signaux confondus, CVE ou non : un amorçage OSV met des jours à s'écouler et retarde d'autant l'enrichissement (KEV, EPSS) des avis nouveaux
- AUD-DEP-07 — Fermé avec réserve — Observabilité minimale : ni journaux structurés, ni métriques, ni traçage, ni contrôle de santé métier
- AUD-DEP-25 — Fermé avec réserve — Le royaume Keycloak importé n'autorise que http://localhost:8088 en redirection et en origine, alors qu'Argos est publié par défaut sur le port 8080 : connexion refusée avec la configuration par défaut
- AUD-DEP-30 — Fermé avec réserve — Publication du client desktop sans aucun gate : sur une étiquette desktop-v* posée sur n'importe quel commit, l'installeur est construit et publié comme dernière version sans tests, sans npm audit ni vérification que le commit est sur main
- AUD-ARC-06 — Fermé avec réserve — Couplage par le schéma SQL : 12 tables partagées et 13 lectures étrangères directes admises par ProprieteTablesTest, contre la règle d'ADR-0037 (service de lecture ou vue) ; l'écriture réservée au propriétaire n'est pas vérifiée
- AUD-ARC-07 — Fermé avec réserve — La table ALLOWED est fermée (règle du module déclaré testée) ; une autorisation sur 46 (inventory → workspace) ne sert qu'à une lecture SQL non commentée
- AUD-ARC-09 — Fermé avec réserve — Deux styles de propagation d'événements CDI coexistent ; la chaîne radar s'exécute dans la requête HTTP
- AUD-ARC-10 — Fermé avec réserve — La collecte HTTP est dispersée dans sept clients répartis sur cinq modules
- AUD-ARC-11 — Fermé — Aucun objet-dieu (max. 586 lignes, InventoryQueries) ; impact (3 434 l.) porte aussi la recherche plein texte que le package-info attribue à signal
- AUD-ARC-12 — Fermé avec réserve — Le contrat client de l'IHM est vérifié contre l'OpenAPI servi (instantané et test des appels), mais ses types restent écrits à la main ; 5 classes REST sur 23 sans appel de l'IHM
- AUD-ARC-14 — Fermé avec réserve — Six ADR appliqués par le code et cités par ses tests restent « Proposé » (0034, 0035, 0038 à 0041, sur 44), alors que le porteur a décidé le 29/11 d'en accepter cinq
- AUD-ARC-15 — Décision documentée — Profil artiste livré sans IHM : six points d'entrée et la rubrique des préférences ne sont appelés par aucun client
- AUD-ARC-19 — Fermé avec réserve — L'événement AlerteEmise est publié en cinq points sans aucun observateur
- AUD-ARC-25 — Fermé — Neuf package-info sur 16 décrivent encore l'ancienne table ALLOWED (dont une règle d'exception supprimée) et les quatre modules transverses execution, horloge, observabilite et commun n'en ont pas
- AUD-QUA-06 — Fermé avec réserve — Le code JDBC brut reste majoritaire hors des modules cœur : 153 prepareStatement (31 fichiers) et 79 catch SQLException hors de l'utilitaire commun Jdbc, adopté par 35 fichiers ; 4 copies du convertisseur de date et 4 de la troncature subsistent
- AUD-QUA-08 — Fermé avec réserve — Le typage entre modules repose encore sur des chaînes : niveau d'impact en String alors que l'énumération existe, clé composite découpée par split(":"), statuts d'import et de corrélation en chaînes avec défaut silencieux
- AUD-QUA-09 — Fermé avec réserve — Le nommage mélange français et anglais sans convention, jusque dans un même concept et un même identifiant
- AUD-QUA-10 — Fermé avec réserve — Horloge commune injectée : plus aucun now() Java hors du paquet horloge (63 au 21/11), règle ArchUnit HorlogeInjecteeTest ; une expiration d'invitation reste calculée par now() SQL et comparée à l'horloge Java
- AUD-QUA-11 — Fermé avec réserve — Des exécuteurs de threads statiques, créés hors du cycle de vie CDI, ne sont jamais arrêtés
- AUD-QUA-18 — Fermé avec réserve — La taille du serveur progresse encore (22 fichiers Java de plus de 300 lignes, 21 au 21/11, 34 337 lignes) ; 7 méthodes de complexité ≥ 15, dont ValidateurManifeste.erreurs (CC 32, 74 lignes) inchangée, et aucun seuil vérifié
- AUD-QUA-19 — Fermé — Les fichiers TypeScript de e2e/ sont vérifiés en mode strict par la CI (tsc sans erreur, 3 « as unknown as » contre 17)
- AUD-QUA-23 — Fermé avec réserve — Le résumé IA indisponible est journalisé sans sa pile : MoteurAlertes passe la cause en argument de format, à l'inverse de la règle suivie par le reste du lot superviseur
- AUD-QUA-27 — Fermé avec réserve — Le client desktop est vérifié par tsc en checkJs non strict : le mode strict révèle 125 erreurs (paramètres implicitement any) dans 1 172 lignes de JavaScript
- AUD-QUA-28 — Fermé avec réserve — Une erreur imprévue d'une tâche planifiée est journalisée au moins deux fois avec sa pile : dans la boucle (LOG.errorf par unité) puis par IntercepteurTaches, qui la journalise à nouveau avant de la relancer au planificateur
- AUD-QUA-29 — Fermé avec réserve — Deux traductions d'IOException en erreur de source abandonnent la cause : ScmException(…, null) pour une réponse de forge illisible et SourceIndisponible sans constructeur à cause pour endoflife.date
- AUD-SEC-04 — Fermé — Alertes e-mail envoyées à l'adresse du jeton même non vérifiée
- AUD-SEC-06 — Fermé avec réserve — Mot de passe de base de données par défaut « argos » si .env absent
- AUD-SEC-07 — Fermé avec réserve — Sauvegardes de la base chiffrées par age (clé publique sur le NAS, clé privée hors du NAS) ; restauration éprouvée seulement par un essai manuel
- AUD-SEC-09 — Fermé — Recherche plein texte et veille personnelle (/me/veille) sans limite de débit
- AUD-SEC-23 — Fermé — Desktop : l'écoute de bouclage 127.0.0.1 accepte le premier GET /argos/retour sans comparer le state et se ferme (interruption de connexion par un processus local)
- AUD-SEC-24 — Fermé — Campagne de performance e2e : serveur lancé par « mvn.cmd » via le PATH avec shell: true sous Windows, contrairement à la règle des chemins absolus
- AUD-SEC-25 — Fermé avec réserve — Image : code de l'application modifiable par l'utilisateur d'exécution et conteneurs sans durcissement (read_only, cap_drop, no-new-privileges)
- AUD-SEC-36 — Fermé — Contrôles de santé publics sans session : état et date de dernière synchronisation de chaque source, file d'envoi des alertes et état du fournisseur IA exposés
- AUD-SEC-37 — Fermé avec réserve — MatriceRolesTest ne vérifie pas l'isolation par objet : 49 opérations sur 103 rendent le même code à tous les rôles authentifiés, dont 19 appelées sur un identifiant inexistant (404 pour tous)
- AUD-TST-02 — Fermé avec réserve — Seuil de couverture JaCoCo bloquant en CI (85 % des lignes, 70 % des branches, global et par module)
- AUD-TST-03 — Fermé avec réserve — Pyramide redressée : 49,8 % des méthodes de test serveur (507 sur 1 018) exigent encore Docker ; profil sans-docker non exécuté en CI
- AUD-TST-04 — Fermé avec réserve — Couverture par module contrôlée en CI ; tous les modules ont des classes de test dédiées
- AUD-TST-06 — Fermé avec réserve — Assertions dépendantes de l'horloge réelle et de délais fixes (sleep 5 s simulé, sleep 1 s, attente active 5 s, marge de 900 ms sur le délai IA)
- AUD-TST-08 — Fermé avec réserve — Isolation entre tests par liste TRUNCATE codée en dur ; six tables jamais vidées
- AUD-TST-09 — Fermé avec réserve — IHM : client API (10 tests) et 13 vues sur 13 testés en rendu (Vitest + happy-dom), en plus de 218 tests node --test
- AUD-TST-10 — Fermé — Desktop : main.js, fenêtre et réglages d'emballage testés (main.test.js, fenetre.test.js, reglages-emballes.test.js)
- AUD-TST-12 — Fermé avec réserve — Pas de tests d'intégration sur l'artefact empaqueté (skipITs=true, aucun *IT ni @QuarkusIntegrationTest)
- AUD-TST-19 — Fermé avec réserve — Build incrémental non fiable et tests exécutés sur un JDK différent de la production (JDK 24 local, JRE 17 en image)
- AUD-TST-20 — Fermé avec réserve — Campagne E2E (37 tests, 15 fichiers) automatisée en CI contre l'image construite ; aucune preuve d'exécution consultable
- AUD-TST-23 — Fermé avec réserve — L'audit d'accessibilité n'a pas suivi les écrans livrés après le 17/11 : vue d'inventaire, actions sur les abonnements et traitement des impacts sans mesure de contraste ni revue
- AUD-TST-25 — Fermé — PR #28 : quatre chemins publics ajoutés à la politique d'accès HTTP (/, /index.html, /assets/*, /licences-polices.txt) sans aucun test, ni de l'ouverture ni du maintien du 401 sur l'API
- AUD-TST-26 — Fermé avec réserve — argos-desktop sans vérification de types : check:syntax ne contrôle que la syntaxe ; un tsc --checkJs non strict relève 8 erreurs, dont 2 annotations JSDoc invalides sur les dépendances des canaux IPC
- AUD-TST-32 — Fermé — ContratClientIhmTest échoue sur le poste du mainteneur : core.autocrlf=true extrait l'instantané openapi.json en CRLF, et .gitattributes ne fixe les fins de ligne que pour *.sh
- AUD-TST-38 — Fermé — Les contrôles de statuts, de versions et de nommage ajoutés depuis le 02/12 laissent passer des formes courantes
- AUD-PER-02 — Fermé avec réserve — L'enrichissement passe par une file persistante traitée hors transaction et rattrapée, mais la corrélation reste synchrone, signal par signal, sur le fil de l'ingestion
- AUD-PER-05 — Fermé — Le radar charge, pour chaque espace, les composants de tous les espaces puis filtre en Java, et lit le calendrier composant par composant
- AUD-PER-07 — Fermé avec réserve — Recherche plein texte : bonne conception (tsvector généré + GIN), mais toute la sélection est matérialisée, classée et comptée à chaque page
- AUD-PER-09 — Fermé avec réserve — Index manquants : clés étrangères component_id (suppressions en cascade) et colonnes de filtre des listes d'exploitation
- AUD-PER-10 — Fermé — Listes renvoyées en entier sans pagination : listes d'exploitation (sources rejetées, événements, échecs d'import) et impacts d'un projet (GET /projects/{id}/impacts)
- AUD-PER-11 — Fermé avec réserve — Réponses des sources d'avis et d'enrichissement lues en mémoire sans plafond de taille
- AUD-PER-12 — Fermé avec réserve — Réglages JVM et pool : heap à 75 % d'une limite de 1 Gio, sans ExitOnOutOfMemoryError, et pool de connexions laissé aux valeurs par défaut
- AUD-PER-13 — Fermé — Collecte d'activité des dépôts : lecture de l'échéance projet par projet et appels de forge séquentiels
- AUD-PER-19 — Fermé — L'import quotidien réécrit et recorrèle chaque nuit tout l'inventaire de chaque projet à dépôt, même si la SBOM ou les manifestes n'ont pas changé
- AUD-PER-20 — Fermé avec réserve — Régression de l'import d'inventaire : les composants sont insérés un par un (un aller-retour SQL par composant), alors qu'ils l'étaient par lot à l'audit initial
- AUD-PER-26 — Fermé — L'index V21 (updated_at DESC, id) ne porte ni l'espace ni l'état : pour un appelant qui a peu d'impacts actifs, « Ma veille » parcourt les impacts de tous les espaces, résolus compris (22,9 ms mesurés pour 40 000 lignes écartées, coût croissant avec la table)
- AUD-PER-27 — Fermé avec réserve — Pendant l'attente de reprise (jusqu'à PT5M, 5 tentatives), le run de synchronisation passe RETRYABLE et sort de l'exclusion sync_run_one_running : un lancement manuel ou l'échéance horaire le reprend pendant que le premier fil dort, puis les deux fils synchronisent la même source sur le même run
- AUD-PER-28 — Fermé avec réserve — Profil idp-local : Keycloak ajoute un conteneur de 1 Gio et partage le PostgreSQL plafonné à 512 Mio, non réglé (max_connections par défaut). La somme des plafonds atteint 5,5 Gio avec le profil ia (2,5 Gio sans) sur un DS1522+ livré avec 8 Go
- AUD-PER-29 — Fermé — project_impact porte 8 index, dont 2 redondants : project_impact_signal (signal_id) et project_impact_project (project_id) sont couverts par project_impact_signal_etat et project_impact_projet_etat, ajoutés par V20 sans retirer les anciens
- AUD-PER-30 — Fermé avec réserve — L'amorçage OSV écrit jusqu'à trois archives all.zip (1 Gio chacune au plus) dans /tmp, un tmpfs compté dans le plafond mémoire de 1 Gio du conteneur argos, dont le tas peut prendre jusqu'à 60 %
- AUD-PER-32 — Fermé — Le traitement de synchronisation n'est pas rafraîchi pendant la lecture des index et le téléchargement des archives, et ses écritures finales n'exigent pas l'état RUNNING : au-delà de 30 minutes, un second lancement peut reprendre la même source en parallèle
- AUD-PER-33 — Fermé avec réserve — Listes encore non bornées malgré ADR-0040 : dettes de version d'un espace, GET /api/v1/me/watch, et ImpactQueries.forProject sans page, qui charge tous les impacts actifs d'un projet pour les compter ou en garder 50 en Java (MCP get_project_context, get_security_alerts, abonnements PROJECT)
- AUD-PER-34 — Fermé avec réserve — Les purges de conservation parcourent des colonnes d'horodatage non indexées (ingestion_failure.received_at, ops_event.occurred_at, inventory_import_failure.received_at, opportunite.recu_le) : chaque lot de 5 000 relance un parcours de table
- AUD-PER-35 — Fermé avec réserve — La liste fermée de la conservation exclut des tables qui croissent sans limite : toutes les versions d'avis (signal_version), les alertes (alerte) et les impacts résolus ou écartés (project_impact, 500 000 lignes dans le jeu de mesure)
- AUD-PER-38 — Fermé avec réserve — Les plafonds d'import d'inventaire (10 000 composants) ne bornent pas la mémoire : PlafondsLecture construit l'arbre JSON entier (jusqu'à 20 Mio) avant de compter, alors que sa Javadoc affirme le contraire
- AUD-DEP-05 — Fermé avec réserve — Veille automatisée par Renovate en place ; Electron 45.4.1 (45.5.0 publiée le 24/11), aucun scan CVE des dépendances Maven
- AUD-DEP-06 — Décision documentée — Images Docker en tags flottants sans digest : node:22-slim, maven:3.9-eclipse-temurin-17, eclipse-temurin:17-jre, postgres:18
- AUD-DEP-08 — Fermé avec réserve — Conteneurs argos et ollama sans healthcheck, pas de HEALTHCHECK dans le Dockerfile ni de rotation des journaux Docker
- AUD-DEP-15 — Décision documentée — Client desktop distribué sans signature de code ni mise à jour automatique
- AUD-DEP-19 — Fermé — Licences : contrôle automatisé et avis livrés pour le serveur ; IHM livrée (vue, vue-router) sans avis MIT dans l'image ni l'installeur, aucun contrôle npm
- AUD-DEP-20 — Fermé avec réserve — Migration V13 modifiée sur place avant fusion, sans garde contre la réécriture d'une migration déjà fusionnée
- AUD-DEP-22 — Fermé — Le script de contrôle des licences (440 lignes, refactorisé deux fois dans le delta) n'a aucun test automatisé et ne s'exécute qu'au build de l'image, hors de « mvn verify »
- AUD-DEP-27 — Fermé avec réserve — Profil idp-local sans garde sur ses variables obligatoires : mots de passe initial et d'administration Keycloak vides par défaut et seulement commentés dans .env.example, 3 variables Keycloak de compose.yaml absentes de .env.example, import du royaume exécuté une seule fois
- AUD-DEP-31 — Fermé avec réserve — La version de Keycloak de l'e2e (e2e/compose.image.yaml) échappe à Renovate : la CI teste 26.7.4 en dur pendant que compose.yaml et .env.example suivront les montées de version
- AUD-DEP-32 — Fermé avec réserve — Le Dockerfile installe les dépendances de l'IHM avec les scripts d'installation des paquets (npm ci sans --ignore-scripts), alors que toute la CI et la publication les désactivent
- AUD-ARC-01 — Info — Graphe inter-modules acyclique (45 arêtes métier, 46 vers les cinq modules transverses) et conforme à la table ModuleBoundariesTest
- AUD-ARC-08 — Info — Le module api reste une couche d'exposition mince, sans accès SQL
- AUD-ARC-13 — Info — Les couches de l'IHM et la séparation processus principal/IHM du desktop sont respectées
- AUD-ARC-18 — Info — Les quatre nouveaux sous-paquets et les nouvelles arêtes du lot réglementaire sont couverts par ModuleBoundariesTest, déclarés « table d'abord » — **borne un risque**
- AUD-ARC-24 — Info — L'ouverture de l'IHM servie se limite à quatre chemins statiques ; l'API et /q/openapi restent protégés — **borne un risque**
- AUD-ARC-26 — Info — Le sprint 5 a ajouté cinq garde-fous d'architecture testés : protocole RLS unique, propriété des tables, styles d'événements, fabrique HTTP unique et contrat client IHM — **borne un risque**
- AUD-ARC-28 — Info — Les vues publiées créent deux dépendances de données hors de la table ALLOWED, dont une boucle signal / impact
- AUD-QUA-14 — Info — La gestion d'erreurs côté serveur est saine : aucun catch vide, aucun printStackTrace, interruptions rétablies, messages exposés assainis
- AUD-QUA-15 — Info — Les ressources JDBC sont systématiquement fermées (try-with-resources), y compris le cas particulier du verrou consultatif
- AUD-QUA-16 — Info — Typage TypeScript strict tenu dans argos-ui (vue-tsc sans erreur, un seul contournement)
- AUD-QUA-30 — Info — Ce qui tient sur le delta : aucune exception nouvellement avalée ni cause nouvellement perdue sur 232 commits, horloge, transactions, exécuteurs et code mort verrouillés par des tests d'architecture, typage strict de argos-ui et e2e en CI — **borne un risque**
- AUD-QUA-36 — Info — Les deux files persistantes (corrélation et enrichissement) restent écrites en double au-delà des briques déjà factorisées
- AUD-QUA-37 — Info — CompositionVeille, extraite de la ressource REST, dépend en retour des types et constantes de celle-ci
- AUD-SEC-10 — Info — Aucun secret réel versionné ni dans l'historique git
- AUD-SEC-11 — Info — Requêtes SQL paramétrées ; les seules concaténations portent sur des constantes
- AUD-SEC-12 — Info — Authentification : jeton OIDC obligatoire partout, audience vérifiée, aucun mode sans authentification — **borne un risque**
- AUD-SEC-13 — Info — Autorisation par espace vérifiée dans chaque ressource REST, doublée par la RLS PostgreSQL (pas d'IDOR trouvé) — **borne un risque**
- AUD-SEC-14 — Info — Garde SSRF de la veille web complète et épinglée : plages, IPv6 embarquées, ports, une seule résolution DNS par saut, redirections revérifiées et bornées, tailles et en-têtes bornés — **borne un risque**
- AUD-SEC-15 — Info — XXE neutralisé dans la lecture RSS/Atom — **borne un risque**
- AUD-SEC-16 — Info — Serveur MCP : authentification, limitation et balisage du contenu externe en place (8 outils) — **borne un risque**
- AUD-SEC-17 — Info — Passerelle IA : données filtrées, sortie validée, fournisseur non pilotable par l'utilisateur — **borne un risque**
- AUD-SEC-18 — Info — Client Electron durci — **borne un risque**
- AUD-SEC-19 — Info — IHM Vue sans rendu HTML brut des contenus de veille
- AUD-SEC-20 — Info — Conteneurs et exposition réseau raisonnables ; CSRF non applicable — **borne un risque**
- AUD-SEC-21 — Info — Delta du lot 4 conforme : RLS sur les suivis, sources réservées à l'administrateur et collectées après vérification des conditions, hôtes data.culture filtrés, liens externes assainis — **borne un risque**
- AUD-SEC-26 — Info — Flux OIDC Authorization Code + PKCE de l'IHM et du desktop conforme (ADR-0033) : PKCE S256, state vérifié en temps constant, iss contrôlé, jetons en mémoire, redirections internes filtrées — **borne un risque**
- AUD-SEC-27 — Info — Veille réglementaire et inventaire : archives JORF bornées sans XXE ni écriture disque, routes réglementaires et impacts doublés par la RLS, aucune route d'import de SBOM — **borne un risque**
- AUD-SEC-28 — Info — Outillage e2e confiné à la boucle locale : secrets de test seulement, sources simulées sur 127.0.0.1/::1 sans traversée, docker/git/taskkill par chemin absolu — **borne un risque**
- AUD-SEC-32 — Info — Installation locale Keycloak (PR #28, #30) : aucun mot de passe par défaut pour l'administration Keycloak ni pour le compte initial, inscription libre désactivée, ports publiés sur 127.0.0.1, interface de gestion non publiée, règle publique Quarkus limitée aux fichiers statiques — **borne un risque**
- AUD-SEC-38 — Info — Workflows GitHub Actions conformes : jeton en lecture seule par défaut, 7 actions toutes épinglées par empreinte, aucun pull_request_target, aucune expression d'événement dans un script — **borne un risque**
- AUD-SEC-39 — Info — Configuration de l'IHM à l'exécution (ADR-0038) sans surface d'injection : émetteur et client lus en JSON depuis /api/v1/system/info, valeurs de l'exploitant, aucun rendu HTML — **borne un risque**
- AUD-SEC-42 — Info — Delta R-19 et PRF-11 conforme face à un serveur hostile : contenu décompressé borné à 8 Mio, gzip à 16 membres vides, 5 réponses 1xx, en-têtes 32 Kio, 512 niveaux et 10 000 éléments avant tout arbre, journal tronqué à 200 caractères, Markdown réduit en texte et affiché sans HTML
- AUD-TST-13 — Info — argos-ui : npm test passe (276/276 : 218 node --test, 58 Vitest), vue-tsc et le build passent
- AUD-TST-14 — Info — argos-desktop : npm run check passe (syntaxe, types, 92/92)
- AUD-TST-15 — Info — Aucun test désactivé ni focalisé ; un seul test conditionnel, volontaire et documenté
- AUD-TST-16 — Info — Hygiène des tests serveur solide : ports aléatoires, sources externes simulées, attente et délais simulés, courrier simulé
- AUD-TST-17 — Info — Sécurité, MCP, alerting et ingestion disposent de tests ciblés nombreux (MCP 47, comptes 59, alerting 56, ingestion web 41)
- AUD-TST-18 — Info — ModuleBoundariesTest couvre les 21 modules avec liste fermée ; exécuté par la CI (mvn verify)
- AUD-TST-21 — Info — Campagne d'accessibilité des mises en page rejouée hors du poste du mainteneur : 29/29 en 50 s, sans serveur ni base ; lancée par la CI
- AUD-TST-22 — Info — Nouveaux tests structurants dans le delta : couverture RLS générique, contrats SCM enregistrés, migrations, pont preload et fonctions pures de la campagne de performance
- AUD-TST-27 — Info — Tests du delta du 21/11 toujours actifs : règle ArchUnit de lecture groupée, comparaison de « Ma veille » à un calcul de référence, contrôle de nommage testé (75 tests de scripts)
- AUD-TST-31 — Info — Les gates déclarés par la CI sont atteignables : chaque étape appelle une commande ou un script versionné, et tous les gates Node rejoués hors du poste du mainteneur passent — **borne un risque**
- AUD-TST-33 — Info — Ce qui tient sur le delta : les tests ajoutés (49 cas dans 6 classes nouvelles) ont des assertions réelles, l'IHM passe 283 tests et le desktop 113 en mode strict, sans test désactivé
- AUD-PER-14 — Info — Les tâches planifiées sont protégées contre le chevauchement et idempotentes en base — **borne un risque**
- AUD-PER-15 — Info — Les appels IA sont bornés : exécuteurs dédiés à file bornée, délais maximaux, taille de réponse plafonnée, Ollama configuré à un modèle et une requête à la fois — **borne un risque**
- AUD-PER-16 — Info — Clients HTTP sortants : délais de connexion et de requête configurés partout, sans redirection ; caches KEV et CERT-FR avec durée de vie — **borne un risque**
- AUD-PER-17 — Info — Bundle de l'IHM encore léger : 240,6 kB, dont 79,0 kB gzippé, servi compressé
- AUD-PER-23 — Info — L'empreinte du contenu normalisé évite les versions et les événements superflus : une resynchronisation horaire d'un avis inchangé ne relance ni l'enrichissement, ni la corrélation, ni les alertes — **borne un risque**
- AUD-PER-24 — Info — La collecte JORF est bornée : archive de 50 Mio au plus, décompression en flux plafonnée à 500 Mio et 50 000 entrées, fichier XML de 5 Mio au plus, débit limité à 10 requêtes par minute — **borne un risque**
- AUD-PER-36 — Info — Garde-fous de performance actifs : nombre d'instructions SQL constant vérifié en CI pour la corrélation, les alertes et le radar, et campagne p95 versionnée sur un jeu à trois espaces, 500 000 impacts résolus et abonnements, entièrement dans la cible — **borne un risque**
- AUD-DEP-11 — Info — npm audit argos-desktop : aucune vulnérabilité livrée ; 11 modérées (glob, minimatch : GHSA-g3hv-75wg-m249, GHSA-c859-jr93-m5j4, GHSA-c6wh-w8c3-cv3g) via electron-builder, outil de build uniquement — **borne un risque**
- AUD-DEP-12 — Info — argos-ui : aucune vulnérabilité dans les dépendances livrées (vue 3.5.46, vue-router 5.5.1) ; 5 modérées dans l'outillage de test (@vue/test-utils → glob/minimatch)
- AUD-DEP-13 — Info — Quarkus 3.40.1.2 sur le flux LTS courant (3.40) ; Java 17 compatible jusqu'à la fin des 3.x
- AUD-DEP-16 — Info — Conteneurisation et assemblage Compose solides : multi-étapes, JRE seul, utilisateur non root, mem_limit, restart, healthcheck PostgreSQL, ports locaux par défaut
- AUD-DEP-17 — Info — Configuration par profils correcte : prod sans valeurs par défaut pour la base et l'OIDC, mailer simulé seulement en dev/test, STARTTLS exigé, aucun secret réel versionné — **borne un risque**
- AUD-DEP-18 — Info — Licences des dépendances livrées compatibles avec ADR-0021 (MIT/Apache-2.0/BSD) ; licences restrictives uniquement dans l'outillage de build
- AUD-DEP-23 — Info — Le script de contrôle des licences rejoué sur des inventaires factices donne les bons codes de sortie (1 GPL ou licence absente, 2 BOM manquant, 0 conforme)
- AUD-DEP-28 — Info — Profil Keycloak local bien assemblé : image épinglée par version exacte, healthcheck conforme à la recette officielle (bash /dev/tcp sur le port de gestion 9000), port lié à 127.0.0.1, mémoire bornée, dépendance facultative d'Argos, scripts montés forcés en LF — **borne un risque**
- AUD-DEP-34 — Info — CI et Renovate en place et atteignables : actions épinglées par empreinte, jeton en lecture seule, bash -eo pipefail, gates réels (mvn clean verify avec JaCoCo, tests IHM/desktop/scripts, npm audit high, licences npm et serveur, parité de configuration, royaume, migrations, e2e sur l'image) — **borne un risque**
- AUD-DOC-02 — Fermé avec réserve — arc42 (§1, §2, §3 D-01, §5.2, §7, §10, §11) et les deux registres de risques divergents ne suivent pas les ADR 0025 à 0033 ; §3 et §7 citent encore Claude API et l'IdP d'entreprise
- AUD-DOC-03 — Fermé avec réserve — Le guide de déploiement mène encore à une installation qui ne démarre pas hors du profil idp-local : parcours Synology et parcours PC de base sans étape d'identité, tableau des réglages sans ARGOS_OIDC_URL ni ARGOS_ADMIN_EMAIL, phrase « l'authentification n'est pas en place » maintenue
- AUD-DOC-04 — Fermé avec réserve — Client desktop : le guide documente désormais l'URL du serveur fixée à l'emballage (argos.apiUrl), mais ni l'émetteur OIDC (VITE_ARGOS_OIDC_ISSUER au build, argos.oidcUrl ou ARGOS_OIDC_URL à l'exécution) ni leur obligation de cohérence ; la section « viser le NAS » est inchangée
- AUD-DOC-30 — Fermé avec réserve — Après le passage de l'image postgres en 19 (9fb9032), 11 passages de la documentation citent encore PostgreSQL 18, et la procédure « Mettre à jour » du guide (git pull, docker compose up) ne prévient pas qu'un changement de version majeure démarre une base vide
- AUD-DOC-33 — Fermé — La fiche exploitation (DF-EXP-3), le registre et le guide disent que /q/health/ready sert tous les contrôles d'exploitation, alors qu'ils sont dans le groupe « exploitation » protégé
- AUD-DOC-01 — Fermé — docs/architecture/README.md présente six ADR acceptés comme proposés et une question tranchée comme ouverte
- AUD-DOC-05 — Fermé avec réserve — README racine, démarrage local : Node.js 22.12 annoncé contre ^22.18.0 exigé, Docker présenté comme requis pour les seuls tests alors que quarkus:dev démarre Keycloak, aucune mention de la connexion (royaume de test, comptes), e2e réduit au « portail web »
- AUD-DOC-06 — Fermé avec réserve — Le diagramme D-19 (arc42 §6.6, veille réglementaire) ne se rend pas : un « ; » dans un message de séquence casse l'analyse Mermaid, et le contrôle documentaire passe parce que le rendu est facultatif
- AUD-DOC-08 — Fermé — ADR-0040 et ADR-0041, acceptés, écrivent encore leur décision « Proposition : option A »
- AUD-DOC-10 — Fermé avec réserve — Le contrôle documentaire laisse passer des chemins périmés : références en code en ligne vers trois changements archivés (ADR-0027, ADR-0028), README d'argos-server et d'e2e hors périmètre, aucune exécution automatique
- AUD-DOC-11 — Fermé avec réserve — Reliquat d'outillage Archgate : un second dossier d'ADR avec l'exemple non rempli GEN-001 et une documentation de règles de lint renvoyant à un fichier absent
- AUD-DOC-19 — Fermé avec réserve — Des en-têtes de fiches et arc42 §8 disent « en cours » ou « non archivé » de changements archivés
- AUD-DOC-20 — Fermé — arc42 §10, QS-06 et la fiche de performance citent la campagne du 27/11 en liant le rapport du 01/12
- AUD-DOC-23 — Fermé — La PR #28 n'est pas reportée dans l'architecture : D-11 dit Keycloak hors de compose.yaml, D-11 et le guide (« Deux conteneurs démarrent ») ignorent keycloak, le README ne cite ni deploiement/ ni le profil idp-local
- AUD-DOC-24 — Fermé avec réserve — ADR-0042 (Accepté, distribution du client desktop) manque à arc42 §9.1 : 41 lignes pour 42 ADR
- AUD-DOC-25 — Fermé — arc42 §8 a pris du retard sur le code : tableau des migrations sans V25 ni V26 (« état au 2026-11-24 »), « 15 tâches » planifiées annoncées pour 16
- AUD-DOC-26 — Fermé avec réserve — Des versions recopiées restent fausses où aucun contrôle ne regarde : ADR-0028, fiche serveur-mcp, guide (Maven 3.9) et fichiers NOTICE
- AUD-DOC-27 — Fermé — La fiche comptes-acces cite comme preuve de QS-02 une méthode de test supprimée par la PR #79 (ParcoursIaTest#iag02S1DonneeConfidentielleRefuseeEtJournalisee) ; verifier-docs ne contrôle pas les ancres des chemins cités
- AUD-DOC-28 — Fermé — Quatre diagrammes de conception de changements archivés les 25-27 novembre ne se rendent pas, par le même « ; » que D-19 : le correctif n'a pas été généralisé et l'archive échappe au contrôle
- AUD-DOC-29 — Fermé — Vingt lignes « Source » de dix spécifications principales (et neuf passages des changements actifs) citent le rapport d'audit docs/audit/2026-11-21/, absent du dépôt et exempté du contrôle documentaire
- AUD-DOC-31 — Fermé — Le registre des spécifications est figé au 2026-11-27 : « Changements actifs : 2 » contre 20, et les lignes des capacités notifications-poste, inventaire-sbom, exploitation-plateforme et collecte-avis-securite ignorent les changements du sprint 1 et 2 que leurs fiches citent
- AUD-DOC-32 — Fermé — L'outillage d'assistant versionné par les PR #96 et #97 (.claude/settings.json : 3 plugins de 2 catalogues externes et des permissions ; .claude/supervisor.config.json) n'est documenté nulle part pour un développeur, et le dossier de rapports du superviseur tombe dans docs/ sans être ignoré
- AUD-DOC-34 — Fermé — La procédure « Passer aux comptes de base distincts » est inapplicable telle quelle depuis le chiffrement des sauvegardes
- AUD-DOC-35 — Fermé avec réserve — Des ADR acceptés ou remplacés restent dits « Proposé » ou portent des choix « [PROPOSITION] » dans la fiche profils-veille et le registre
- AUD-DOC-36 — Fermé avec réserve — arc42 §8.13 laisse ouvertes des questions déjà tranchées et livrées
- AUD-DOC-37 — Fermé avec réserve — arc42 §5 : une capacité livrée dite « à venir », une question tranchée dite ouverte, « 50 dépendances autorisées » pour 46 et un service de lecture attribué à tort à inventory
- AUD-DOC-38 — Fermé — Le diagramme de déploiement D-11 ne montre ni le volume argos-sync ni le chiffrement age des sauvegardes
- AUD-DOC-39 — Fermé — e2e/README.md décrit la campagne de performance d'avant le 27/11 : espaces volumineux et petit, et deux variables ARGOS_PERF_* absents
- AUD-DOC-13 — Info — Liens et ancres sains dans tout le dépôt (390 fichiers, 931 liens) ; verifier-docs, avec et sans --rendu, et verifier-nommage passent à 8c6c5b3
- AUD-DOC-14 — Info — Statuts des 44 ADR identiques dans les en-têtes, l'index et arc42 §9.1
- AUD-DOC-15 — Info — Schéma et tâches planifiées documentés à jour : migrations V1 à V21 listées par arc42 §8.7 et D-13, treize tâches @Scheduled décrites
- AUD-DOC-16 — Info — e2e/README.md et argos-server/README.md exacts par rapport au code
- AUD-DOC-17 — Info — Contrats cités : outils MCP cohérents ; chiffres de performance et inventaire OpenSpec devenus incohérents (AUD-DOC-19, AUD-DOC-20)
- AUD-DOC-18 — Info — Traçabilité OpenSpec transparente : les cinq tâches ouvertes des changements archivés le 2026-11-20 portent une décision datée et une recette R-1 à R-5
- AUD-DOC-40 — Info — Trois exigences des specs principales (AFF-05, PERF-02, PRF-07) n'ont pas le même texte que leur dernier delta archivé
