# Sprints — ordre de correction (audit du 14/12/2026)

Trois sprints ordonnés par dépendance, vérifiés par script : chaque constat à traiter est dans exactement un sprint, aucun Info n'est affecté, aucun prérequis ne se trouve dans un sprint postérieur. Charge : enveloppe S 0,25 à 1 j, M 1 à 3 j, L 3 à 8 j, hors revue, allers-retours de CI et arbitrages écrits.

**Chemin critique.**

- AUD-QUA-42 : débloque trois correctifs des clients externes (QUA-43, SEC-44, PER-44)
- AUD-DEP-38 : seule preuve réelle de la connexion depuis un second poste et de la restauration sur le NAS

| Sprint | Titre | Constats | Charge |
|---|---|---|---|
| 1 | Socle commun des clients de sources externes | 4 | 1,75 à 6 j |
| 2 | Bornes de charge, parcours et recettes | 7 | 4 à 13 j |
| 3 | Documentation alignée sur le code au HEAD | 4 | 1 à 4 j |

## Sprint 1 — Socle commun des clients de sources externes

**Pourquoi ici.** Les trois clients de sources externes (TMDB, MusicBrainz, France Travail) recopient le même squelette : tout correctif, dont l'exigence de https et le plafond de durée d'un passage, serait à écrire trois fois. Le socle commun passe donc avant les deux correctifs qui touchent ces clients.

**Critère de sortie.** L'état de santé, le motif d'erreur, l'appel borné et le limiteur de débit des trois clients vivent à un seul endroit ; aucune source n'importe le limiteur d'une autre ; une adresse configurée en http est refusée pour les trois sources ; un passage MusicBrainz a un budget de temps testé.

| Constat | Sévérité | Effort | Prérequis | Titre |
|---|---|---|---|---|
| AUD-QUA-42 | Moyenne | M | — | Les trois clients de sources externes du delta (TMDB, MusicBrainz, France Travail) recopient le même squelette : Etat et Erreur identiques ligne à ligne, Sante à 90 %, Client à un tiers |
| AUD-QUA-43 | Faible | S | AUD-QUA-42 | ingestion.francetravail dépend du limiteur d'ingestion.tmdb, et deux classes distinctes portent le nom LimiteurDebit |
| AUD-SEC-44 | Faible | S | AUD-QUA-42 | TMDB et MusicBrainz n'exigent pas https pour leur adresse configurée, contrairement à France Travail : le jeton TMDB peut partir en clair |
| AUD-PER-44 | Faible | S | AUD-QUA-42 | La collecte MusicBrainz n'a aucun plafond de durée de passage : jusqu'à 70 requêtes à 1 par seconde par entité, entités traitées une à une |

**Ordre interne.** AUD-QUA-42 d'abord ; puis AUD-QUA-43, AUD-SEC-44, AUD-PER-44.

## Sprint 2 — Bornes de charge, parcours et recettes

**Pourquoi ici.** Ces sept constats ne dépendent d'aucun autre : ils bornent la mémoire du contenu web en attente, la recherche d'entités, le chargement initial de l'IHM, les fichiers démesurés, un test à attente fixe, le durcissement du poste et les recettes réelles que les tests ne remplacent pas. Ils touchent des fichiers distincts du sprint 1.

**Critère de sortie.** La mémoire du contenu web en attente est bornée indépendamment du nombre de comptes ; la recherche d'entités filtre en base ; les vues se chargent à la demande ; aucun fichier du delta ne dépasse les seuils retenus ; aucun test n'attend un délai fixe pour constater une absence ; le poste desktop refuse les permissions non demandées ; les recettes R-7 et R-6/R-6b sont jouées et consignées.

| Constat | Sévérité | Effort | Prérequis | Titre |
|---|---|---|---|---|
| AUD-SEC-43 | Faible | S | — | Depuis le correctif d'AUD-SEC-41, le contenu web reçu (jusqu'à 8 Mio) attend la place d'analyse en mémoire : la borne mémoire ne dépend plus que du nombre de comptes et de passages |
| AUD-PER-45 | Faible | M | — | La recherche d'entités relit jusqu'à 5 000 copies locales et normalise chaque nom en Java à chaque requête |
| AUD-PER-46 | Faible | S | — | Le portail charge toutes ses vues dans un seul paquet : aucune importation dynamique, aucun découpage Vite |
| AUD-QUA-44 | Faible | M | — | Plusieurs fichiers du delta sont démesurés : vues Vue de 400 à 600 lignes, services Java de 540 à 670 lignes, méthodes d'analyse XML de plus de 100 lignes |
| AUD-TST-40 | Faible | S | — | Un parcours E2E attend 5 secondes fixes pour constater une absence d'alerte |
| AUD-SEC-45 | Faible | S | — | Client desktop : aucune vérification de permission (setPermissionCheckHandler) ni fusibles Electron déclarés |
| AUD-DEP-38 | Faible | M | — | Les preuves d'exploitation sur NAS et depuis un second poste (recettes R-6, R-6b, R-7) ne sont toujours pas faites |

**Ordre interne.** aucune dépendance interne : ordre libre.

## Sprint 3 — Documentation alignée sur le code au HEAD

**Pourquoi ici.** La documentation se corrige en dernier : elle décrit le code tel qu'il est à la fin des sprints 1 et 2, dont l'exigence de https des sources externes et leur socle commun.

**Critère de sortie.** La documentation utilisateur, développeur, projet et architecture décrit le code au HEAD de fin de sprint et ne se contredit pas : les inventaires d'interfaces sortantes citent France Travail, MusicBrainz et TMDB ; ADR-0046 a le même statut partout ; les chiffres du README sont ceux du registre ; le guide de déploiement dit que le fichier d'exemple porte les variables des trois sources.

| Constat | Sévérité | Effort | Prérequis | Titre |
|---|---|---|---|---|
| AUD-DOC-54 | Moyenne | S | — | Les inventaires d'interfaces sortantes d'arc42 et des diagrammes omettent France Travail (aucune frontière de confiance pour son secret OAuth2) et, selon les documents, MusicBrainz et TMDB |
| AUD-DOC-55 | Faible | S | — | arc42 §5.4.6 donne ADR-0046 comme « Proposé » alors qu'il est Accepté partout ailleurs, et l'ADR garde « acceptation de l'ADR à venir » |
| AUD-DOC-56 | Faible | S | — | Le README racine, le README d'architecture et arc42 §1 annoncent 20 spécifications principales (22 au HEAD) et le statut omet les capacités récentes |
| AUD-DOC-57 | Faible | S | — | Le guide de déploiement dit que .env.example ne porte pas encore les variables TMDB, MusicBrainz et France Travail : il les porte |

**Ordre interne.** aucune dépendance interne : ordre libre.

## Constats Info hors sprint

66 constats Info ne sont dans aucun sprint : ils documentent ce qui tient. Parmi eux, ne pas « corriger » ceux qui expliquent pourquoi un risque est borné (par exemple AUD-SEC-42).
