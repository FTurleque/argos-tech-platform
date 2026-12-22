# Proposition : aligner la documentation sur le code (audit du 2026-12-14)

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

Quatre documents de référence ne décrivent pas le code au HEAD [EXISTANT — `/docs/project/audits/2026-12-14/findings.md`, AUD-DOC-54 (Moyenne), AUD-DOC-55, AUD-DOC-56, AUD-DOC-57 (Faibles) ; sprint 3 de `/docs/project/audits/2026-12-14/sprints.md`] :

- les inventaires d'interfaces sortantes (arc42 §1.5, §3.1, §3.3, §3.5, diagrammes D-11 et D-12) omettent France Travail, client OAuth2 qui porte un identifiant et un secret, et, selon les documents, MusicBrainz et TMDB ; D-12 ne montre aucune frontière pour France Travail (AUD-DOC-54) ;
- arc42 §5.4.6 donne ARCH-0046 « Proposé » alors que son fichier, l'index et arc42 §9 le disent Accepté, et l'ADR garde « acceptation de l'ADR à venir » ; le contrôle des statuts ne voit pas ces formes (AUD-DOC-55) ;
- le README racine, le README d'architecture et arc42 §1.1 annoncent 20 spécifications principales, et le README omet les capacités récentes et les services externes facultatifs (AUD-DOC-56) ;
- le guide de déploiement dit que le modèle de configuration ne porte pas encore les variables de TMDB, de MusicBrainz et de France Travail, alors qu'il les porte (AUD-DOC-57).

L'[audit du 2026-12-22](/docs/project/audits/2026-12-22/findings.md) laisse ouverts AUD-DOC-54, AUD-DOC-56 et AUD-DOC-57. Ses autres constats documentaires sont portés par [`completer-documentation-audit-2026-12-22`](/openspec/changes/completer-documentation-audit-2026-12-22/proposal.md), livré après ce changement [DÉCISION — porteur du projet, 2026-12-22].

Le sprint 3 se livre après les sprints 1 et 2 : la documentation décrit le code de fin de sprint, dont le socle commun des sources externes et l'exigence https de TMDB et MusicBrainz [EXISTANT — `/docs/project/audits/2026-12-14/sprints.md`, « Sprint 3 — Pourquoi ici » ; PROPOSITION — changement `mutualiser-clients-sources-externes`, ENT-19].

## What Changes — Changements

- **Interfaces sortantes (AUD-DOC-54)** : TMDB, MusicBrainz et France Travail entrent dans le périmètre d'arc42 §1.5, la liste « Hors frontière ARGOS » de §3.1, le tableau des systèmes externes de §3.3 (MusicBrainz et France Travail ajoutés), le diagramme de contexte de §3.4, les interfaces sortantes de §3.5, les sources publiques de D-11 ; D-12 reçoit France Travail en zone 0 et la frontière **B15 Argos → France Travail** (secret OAuth2, adresses configurées en https, aucune redirection, débit borné) [PROPOSITION — action d'AUD-DOC-54].
- **Contrôle des interfaces sortantes** : `scripts/inventaires-docs.mjs` vérifie que chaque adresse sortante configurée du serveur (`argos.<…>.url`, `url-jeton`, `api-url`, `export-url`, `base-url`, `feed-url`) correspond à une interface déclarée dans une table du script, et que chaque interface de cette table est citée par arc42 §3.5 et par D-12 [DÉCISION — porteur du projet, 2026-12-15 : contrôle conservé ; PROPOSITION pour sa forme — action d'AUD-DOC-54, design.md D2].
- **ARCH-0046 (AUD-DOC-55)** : arc42 §5.4.6 le cite Accepté ; sa ligne « Décideurs » donne la date de l'acceptation (2026-12-09, à la fusion du lot 4 de `barometres-emploi`) [EXISTANT — commit `1557585f`] ; la règle RI-7 de `scripts/statuts-docs.mjs` lit aussi un statut écrit après un tiret (« ARCH-0046 — proposé ») ou après « est » (« ARCH-0046 est `Proposé` ») [PROPOSITION — action d'AUD-DOC-55].
- **Décompte des spécifications (AUD-DOC-56)** : le README racine, le README d'architecture et arc42 §1.1 renvoient au registre des spécifications au lieu d'écrire un nombre ; le README cite les capacités récentes (entités suivies du cinéma, des séries et de la musique, sujets suivables, baromètres du marché du travail, affichage personnalisé et thème, aide) et les services externes facultatifs (TMDB, MusicBrainz, France Travail) [PROPOSITION — design.md D3].
- **Guide de déploiement (AUD-DOC-57)** : aux trois endroits, la parenthèse « ne la porte pas encore » devient un renvoi au modèle de configuration `.env.example` [EXISTANT — preuve du constat AUD-DOC-57 : `.env.example:151` (`ARGOS_ENTITES_TMDB_CLE`), `:153` (`ARGOS_ENTITES_MUSICBRAINZ_CONTACT`), `:156-161` (`ARGOS_EMPLOI_FRANCETRAVAIL_*`)].
- Aucun comportement du produit ne change : aucun code de production, aucune configuration, aucune migration. **BREAKING** : aucun.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — documentation et contrôles documentaires seulement (`skip_specs: true` dans `.openspec.yaml`).

## Périmètre

### Inclus

- `/docs/architecture/arc42/01-introduction-objectifs.md` (§1.1, §1.5), `/docs/architecture/arc42/03-contexte-perimetre.md` (§3.1, §3.3, §3.4, §3.5), `/docs/architecture/arc42/05-vue-blocs.md` (§5.4.6), `/docs/architecture/arc42/08-concepts-transverses.md` (§8.3, « Appels sortants », liste des clients si elle reste au HEAD).
- `/docs/architecture/diagrams/d-11-deploiement-cible.md`, `/docs/architecture/diagrams/d-12-frontieres-confiance.md`.
- `/docs/architecture/adr/ARCH-0046-profil-emploi-et-indicateurs-officiels.md` (ligne « Décideurs »).
- `README.md`, `/docs/architecture/README.md`, `/docs/user/deploiement/synology-et-pc.md`.
- `scripts/statuts-docs.mjs` et `scripts/statuts-docs.test.mjs` ; `scripts/inventaires-docs.mjs`, `scripts/inventaires-docs.test.mjs` et l'appel dans `scripts/verifier-docs.mjs`.

### Exclu

- Les fichiers `.env.example` et `compose.yaml` : la cadence et le cache de MusicBrainz ne se règlent pas par `.env` [DÉCISION — porteur du projet, 2026-12-15, Q-1] ; seul le porteur du projet écrit `.env.example`.
- Les corrections de code des sprints 1 et 2 (socle commun, https de TMDB et MusicBrainz, durée d'un passage MusicBrainz) : changement `mutualiser-clients-sources-externes` et changements du sprint 2 ; ce changement décrit leur état fusionné.
- HEIMDALL, fournisseur d'IA facultatif : porté par la branche `claude/heimdall-fournisseur-63097b` (changement `fournisseur-heimdall`) ; s'il est fusionné avant ce changement, il entre dans les mêmes inventaires (tâche 3.5).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Lecteur de l'architecture, relecteur de sécurité | voit toutes les interfaces sortantes et la frontière de France Travail | [PROPOSITION] |
| Exploitant | sait que le modèle de configuration porte les variables des trois sources | [PROPOSITION] |
| Porteur du projet | seul rédacteur de `.env.example` ; écarte le réglage de la cadence et du cache MusicBrainz par `.env` (Q-1) ; conserve le contrôle des interfaces sortantes (design.md D2) | [DÉCISION — porteur du projet, 2026-12-15] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| §3.1 « Hors frontière » sans TMDB, MusicBrainz, France Travail ; §3.3 sans MusicBrainz ni France Travail ; §3.4 et §3.5 sans les trois | [EXISTANT] | `/docs/architecture/arc42/03-contexte-perimetre.md:21-31`, `:45-58`, `:64-102`, `:112-119` |
| §1.5 sans entités suivies ni baromètres ; §1.1 « 20 spécifications principales » | [EXISTANT] | `/docs/architecture/arc42/01-introduction-objectifs.md:15`, `:50-61` |
| D-11 : sources publiques sans les trois | [EXISTANT] | `/docs/architecture/diagrams/d-11-deploiement-cible.md:34` |
| D-12 : TMDB (B13) et MusicBrainz (B14), aucune frontière pour France Travail | [EXISTANT] | `/docs/architecture/diagrams/d-12-frontieres-confiance.md:12-13`, `:57-58`, `:76-77` |
| Client France Travail : jeton OAuth2 `client_credentials`, identifiants dans le corps du formulaire, jeton en en-tête, aucune redirection suivie, durée, taille et débit bornés, aucun secret écrit | [EXISTANT] | `argos-server/src/main/java/io/argos/ingestion/francetravail/ClientMarcheTravail.java:37-47`, `:118-121`, `:184` ; `ErreurMarcheTravail.java:31` |
| Adresses de France Travail sans défaut, https exigé sauf vers la machine locale | [EXISTANT] | `argos-server/src/main/java/io/argos/ingestion/francetravail/ParametresMarcheTravail.java:17-31`, `:128-140` ; `argos-server/src/main/resources/application.properties:490-507` |
| Variables de France Travail transmises au conteneur | [EXISTANT] | `compose.yaml:269-277` |
| Tests de France Travail | [EXISTANT] | `argos-server/src/test/java/io/argos/ingestion/francetravail/ClientMarcheTravailTest.java`, `ParametresMarcheTravailTest.java`, `SanteMarcheTravailTest.java` ; `argos-server/src/test/java/io/argos/emploi/CollecteIndicateursTest.java` |
| Forme de l'API France Travail non relevée, aucune recette contre l'API réelle | [EXISTANT] | `/docs/specifications/profil-emploi.md`, « Écarts » (G-Q68) |
| Exigence https de TMDB et MusicBrainz, socle commun des clients | [PROPOSITION] | changement `mutualiser-clients-sources-externes` (ENT-19, AUD-QUA-42, AUD-QUA-43) |
| ARCH-0046 Accepté (fichier, index, §9) ; §5.4.6 « proposé » et « est `Proposé` » ; « acceptation de l'ADR à venir » | [EXISTANT] | `/docs/architecture/adr/ARCH-0046-profil-emploi-et-indicateurs-officiels.md:10`, `:12` ; `/docs/architecture/adr/README.md:76` ; `/docs/architecture/arc42/09-decisions.md:57` ; `/docs/architecture/arc42/05-vue-blocs.md:309`, `:311` |
| Acceptation d'ARCH-0046 le 2026-12-09, à la fusion du lot 4 de `barometres-emploi` | [EXISTANT] | commit `1557585f` (« ARCH-0046 accepté à la fusion du lot 4 ») |
| RI-7 ne lit que la parenthèse, la virgule ou l'espace après l'identifiant | [EXISTANT] | `scripts/statuts-docs.mjs:1-20` (`STATUT_CITE`, « Limites ») |
| « 20 spécifications principales » ; 22 dossiers sous `openspec/specs/` ; le registre en tient le nombre, contrôlé par RI-6 | [EXISTANT] | `README.md:16` ; `/docs/architecture/README.md:9` ; `openspec/specs/` ; `/docs/specifications/README.md` (« Inventaire OpenSpec ») ; `scripts/inventaires-docs.mjs:1-10` |
| Parenthèses « ne la porte pas encore » / « ne le porte pas encore » / « ne les porte pas encore » | [EXISTANT] | `/docs/user/deploiement/synology-et-pc.md:542`, `:550`, `:567` |
| Le modèle porte les variables des trois sources | [EXISTANT] | constat AUD-DOC-57 (`.env.example:151`, `:153`, `:156-161`), non relu ici : le fichier n'est pas ouvert |

## Écarts constatés

- **Variables MusicBrainz nommées par le guide, non transmises** : `/docs/user/deploiement/synology-et-pc.md:550` cite `ARGOS_ENTITES_MUSICBRAINZ_CADENCE` et `ARGOS_CONSERVATION_CACHE_MUSICBRAINZ` ; `compose.yaml:262-277` ne transmet au conteneur `argos` que `ARGOS_ENTITES_TMDB_CLE`, `ARGOS_ENTITES_MUSICBRAINZ_CONTACT` et les variables de France Travail. Les propriétés `argos.entites.musicbrainz.cadence` (`6h`) et `argos.conservation.cache-musicbrainz` (`P30D`) existent (`argos-server/src/main/resources/application.properties:483`, `:367`), mais une valeur écrite dans `.env` n'atteint pas le serveur. Le guide cite les propriétés du serveur au lieu de ces variables ; `compose.yaml` et `.env.example` ne changent pas [DÉCISION — porteur du projet, 2026-12-15, Q-1].
- **Statut de TMDB dans §3.3** : la ligne TMDB porte `[EXIGENCE]` (changement archivé), les autres sources livrées `[EXISTANT]` ; le code et ses tests existent (`ClientTmdbTest`, D-12 B13). La ligne est alignée sur `[EXISTANT]` avec les deux nouvelles.
- **France Travail sans recette réelle** : l'interface est décrite telle que le client l'appelle ; son contrat réel n'est pas relevé (G-Q68). La ligne §3.3 et la frontière B15 le disent.

## Impact

- **Composants** (noms d'arc42 §5) : aucun composant modifié ; `source-ingestion` et `entites`, `emploi` décrits dans les inventaires.
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : la frontière B15 rend visibles le secret OAuth2 de France Travail et ses mesures ; aucun contrôle de sécurité ne change.
- **Exploitation et observabilité** : le guide renvoie au modèle de configuration.
- **Documentation durable à mettre à jour** : celle du périmètre ; inventaire des diagrammes (`/docs/architecture/diagrams/README.md`) : description de D-12 complétée si elle cite les frontières.
- **ADR** : ARCH-0046 (Accepté) : clarification de la ligne « Décideurs », sans changement de décision ; aucun nouvel ADR.
- **Dépendances entre changements** : après `mutualiser-clients-sources-externes` (sprint 1) et les changements du sprint 2 ; voisin de la branche `claude/heimdall-fournisseur-63097b`, qui modifie aussi `/docs/user/deploiement/synology-et-pc.md`, arc42 §3.3 et §5, D-12 (ligne B8) et le registre.

## Conception requise

allégée — aucune conception logicielle du produit ; deux contrôles documentaires et une frontière de confiance à décrire.

## Questions

| ID | Question | Réponse |
|---|---|---|
| Q-1 | L'exploitant doit-il pouvoir régler la cadence de collecte MusicBrainz et la durée du cache MusicBrainz par `.env` ? | [DÉCISION — porteur du projet, 2026-12-15] non : le guide cite les propriétés du serveur (`argos.entites.musicbrainz.cadence`, `argos.conservation.cache-musicbrainz`), comme les autres durées de conservation ; `compose.yaml` et `.env.example` ne changent pas |
