# Conception : aligner la documentation sur le code (audit du 2026-12-14)

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — documentation et deux contrôles documentaires ; aucun code de production, aucune donnée.

## Contexte technique

- Les inventaires d'interfaces sortantes sont tenus à la main dans arc42 §1.5, §3.1, §3.3, §3.4, §3.5 et dans D-11 et D-12 ; aucun contrôle ne les compare aux adresses que le serveur configure [EXISTANT — `scripts/inventaires-docs.mjs:1-14` (RI-1 à RI-6) ; `scripts/statuts-docs.mjs:1-11` (RI-7 à RI-10)]. La même lacune a déjà touché data.culture.gouv.fr (AUD-DOC-49, audit précédent, rappelée par AUD-DOC-54).
- Adresses sortantes configurées du serveur au HEAD du 2026-12-15 (`@ConfigProperty` et `application.properties`) : `argos.sources.osv.export-url`, `argos.sources.osv.api-url`, `argos.sources.nvd.url`, `argos.sources.kev.url`, `argos.sources.epss.url`, `argos.sources.certfr.feed-url`, `argos.sources.certfr.base-url`, `argos.scm.github.url`, `argos.scm.github.web-url`, `argos.scm.gitlab.url`, `argos.radar.endoflife.url`, `argos.ia.ollama.url`, `argos.entites.tmdb.url`, `argos.entites.musicbrainz.url`, `argos.emploi.francetravail.url`, `argos.emploi.francetravail.url-jeton`, `argos.reglementaire.jorf.url`, `argos.reglementaire.legifrance.url`, et `argos.alerting.lien-base` (adresse de l'IHM dans les liens, pas un appel sortant) [EXISTANT — `argos-server/src/main/resources/application.properties:55-66`, `:131-132`, `:239`, `:253`, `:454`, `:467`, `:555`, `:561` ; `ParametresMarcheTravail.java:54-55`]. data.culture.gouv.fr est réglé par une liste d'hôtes (`argos.profil-artiste.data-culture.hotes`), les sites de la veille web par les utilisateurs.
- RI-7 lit un statut d'ADR écrit juste après l'identifiant, séparé par une parenthèse, une virgule ou une espace ; le tiret (« ARCH-0046 — <statut> ») et le verbe (« ARCH-0046 est <statut> ») ne sont pas lus [EXISTANT — `scripts/statuts-docs.mjs:9-11`, `:16-19`].
- RI-6 contrôle déjà le nombre et les noms des specs de référence dans le registre [EXISTANT — `scripts/inventaires-docs.mjs:8-9`].
- Le sprint 1 (`mutualiser-clients-sources-externes`) réunit le client France Travail, TMDB et MusicBrainz sur un socle commun, renomme le limiteur par seconde (`DebitSortant`) et étend l'exigence https à TMDB et MusicBrainz (ENT-19) ; il met à jour B13 et B14 de D-12 [EXISTANT — `openspec/changes/archive/2026-12-18-mutualiser-clients-sources-externes/proposal.md`, « What Changes » et « Impact »].

Motivation : proposal.md.

## Exigences couvertes

Aucune exigence de capacité (`skip_specs: true`). Constats couverts :

| Constat | Section(s) de conception | Diagramme(s) |
|---|---|---|
| AUD-DOC-54 | D1, D2 ; « Textes cibles » | D-11, D-12, contexte C4 d'arc42 §3.4 (modifiés) |
| AUD-DOC-55 | D4 ; « Textes cibles » | — |
| AUD-DOC-56 | D3 ; « Textes cibles » | — |
| AUD-DOC-57 | D5 ; « Textes cibles » | — |

## Objectifs et non-objectifs

**Objectifs :**
- Toute interface sortante du serveur paraît dans les inventaires d'arc42 et dans D-12 avec sa frontière ; un oubli futur est signalé par `node scripts/verifier-docs.mjs`.
- Un même ADR a le même statut partout ; RI-7 voit les formes « — statut » et « est statut ».
- Aucun nombre de spécifications recopié hors du registre.
- Le guide de déploiement ne contredit pas le modèle de configuration.

**Non-objectifs :**
- Modifier le code du serveur, `compose.yaml` ou `.env.example`.
- Contrôler les adresses réglées autrement que par une propriété d'adresse (data.culture.gouv.fr, sites des utilisateurs) : listées à la main, hors du contrôle D2.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Documentation d'architecture (arc42, D-11, D-12, ARCH-0046) | décrire le code de fin de sprint 2 | décrire un comportement non fusionné comme existant | modifié |
| Contrôles documentaires (`scripts/statuts-docs.mjs`, `scripts/inventaires-docs.mjs`, `scripts/verifier-docs.mjs`) | RI-7 élargi ; nouvelle règle des interfaces sortantes | signaler une citation conforme (faux positif) | modifié |
| README racine, README d'architecture, guide de déploiement | renvoyer au registre et au modèle de configuration | recopier un nombre ou une liste tenus ailleurs | modifié |

## Modèle de domaine et invariants

Non applicable — aucun modèle métier. Invariants des contrôles :

- **INV-1** : toute propriété d'adresse sortante du serveur est soit associée à une interface de la table de D2, soit écartée par une entrée motivée de cette table ; une propriété inconnue est un écart.
- **INV-2** : chaque interface de la table est nommée dans arc42 §3.5 « Interfaces sortantes » et dans D-12.
- **INV-3** : un statut d'ADR cité après « — » ou après « est » est comparé au statut du fichier, comme les formes déjà lues.

## Traitements et interactions

Non applicable — aucun traitement du produit. Les contrôles sont des fonctions pures appelées par `scripts/verifier-docs.mjs`, qui lit les fichiers.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

La frontière B15 décrit les mesures en place sans en ajouter : identifiant et secret du client OAuth2 lus de l'environnement, transmis dans le corps du formulaire de jeton, jeton dans l'en-tête `Authorization`, jamais dans une adresse, un message ou le journal ; adresses du service d'authentification et de l'API sans valeur par défaut, en https (http seulement vers `localhost`, `127.0.0.1`, `[::1]`), refusées autrement ; aucune redirection suivie ; délai (`PT10S`), taille de réponse (1 Mio) et débit local (8 appels par seconde, jeton compris) bornés ; code de métier et territoire contrôlés par motif ; réponse traitée comme non fiable ; sans configuration, aucune requête [EXISTANT — `ClientMarcheTravail.java:37-47`, `:118-121`, `:184` ; `ParametresMarcheTravail.java:17-31`, `:128-140` ; `ErreurMarcheTravail.java:31` ; `application.properties:503-507`]. La forme réelle des réponses n'est pas relevée (G-Q68) : la menace « contrat de l'API inconnu » figure dans la ligne.

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

- Ordre : après la fusion de `mutualiser-clients-sources-externes` et des changements du sprint 2 ; chaque texte est relu contre le code au moment de la livraison (tâche 1.1). Si `barometres-emploi` est archivé entre-temps, §5.4.6 le dit archivé.
- Branche voisine `claude/heimdall-fournisseur-63097b` : elle ajoute une ligne HEIMDALL au tableau de §3.3, modifie la ligne B8 de D-12, la ligne `ai-gateway` de §5 et ajoute deux lignes et une section au guide de déploiement (après la section « Passerelle IA ») ; les zones touchées ici sont voisines sans être les mêmes. Celle des deux qui fusionne en second rebase et reprend l'autre (HEIMDALL dans §3.5, D-11 et la table de D2 si elle est fusionnée d'abord).
- Retour arrière : revert du commit ; aucun effet hors de la documentation et des contrôles.

## Décisions, alternatives et compromis

### D1 — France Travail : frontière B15 de D-12

- **Statut** : [PROPOSITION — action d'AUD-DOC-54]
- **Choix** : nœud `FT["«Software System» France Travail\nAPI Marché du travail, OAuth2"]` en zone 0 ; flux `ADP -->|"B15 POST jeton puis GET HTTPS,\nsecret OAuth2, débit borné, aucune redirection"| FT` ; ligne B15 du tableau (menaces : fuite de l'identifiant, du secret ou du jeton, contenu externe hostile, contrat de l'API non relevé, débit, dépendance à un tiers ; contrôles de « Sécurité et isolation » ; preuves `ClientMarcheTravailTest`, `ParametresMarcheTravailTest`, `SanteMarcheTravailTest`, `CollecteIndicateursTest`). Le libellé du nœud `ADP` cite `emploi` s'il ne nomme pas déjà le module appelant.
- **Justification** : seule source sortante qui porte un secret client sans frontière dessinée.
- **Alternatives écartées** : regrouper France Travail sous « Sources publiques » (B6) — l'accès est sur demande et authentifié, ses mesures diffèrent.
- **Compromis** : le numéro B15 est le suivant de B14 ; le vérifier sur toutes les branches à l'implémentation.
- **ADR** : non.

### D2 — Contrôle des interfaces sortantes par `inventaires-docs.mjs`

- **Statut** : contrôle conservé : [DÉCISION — porteur du projet, 2026-12-15] ; table et règle : [PROPOSITION — action d'AUD-DOC-54]
- **Choix** : nouvelle règle RI (prochain numéro libre, RI-14 au HEAD du 2026-12-15, vérifié à l'implémentation) : une table du script associe chaque préfixe de propriété d'adresse sortante au nom de l'interface (`argos.emploi.francetravail` → « France Travail », `argos.entites.musicbrainz` → « MusicBrainz », etc.) ou à un motif d'exclusion (`argos.alerting.lien-base` : adresse de l'IHM ; `argos.reglementaire.legifrance.url` : liens vers Légifrance si le code confirme qu'aucun appel n'y part). Les propriétés sont lues dans `application.properties` (clés, avec ou sans profil) et dans les `@ConfigProperty(name = "argos.…")` d'`argos-server/src/main/java` dont le dernier segment se termine par `url`. Écarts : propriété d'adresse absente de la table ; interface de la table absente d'arc42 §3.5 ou de D-12.
- **Justification** : la lacune s'est reproduite deux fois ; la table est le seul endroit à tenir, et l'oubli d'une interface nouvelle fait échouer `verifier-docs.mjs`.
- **Alternatives écartées** : comparer des hôtes — France Travail n'a pas d'adresse par défaut ; s'en tenir à la correction des textes — l'oubli suivant ne serait pas vu.
- **Compromis** : les interfaces réglées par une liste d'hôtes ou par les utilisateurs restent hors contrôle (« Non-objectifs ») ; les limites s'écrivent en tête du script, comme pour RI-1 à RI-6.
- **ADR** : non.

### D3 — Renvoi au registre plutôt qu'un nombre contrôlé

- **Statut** : [PROPOSITION — action d'AUD-DOC-56 ; option retenue parmi celles de la consigne du 2026-12-15]
- **Choix** : `README.md:16`, `/docs/architecture/README.md:9` et arc42 §1.1 (`01-introduction-objectifs.md:15`) ne donnent plus de nombre : « les spécifications principales OpenSpec (`openspec/specs/`), dont le [registre des spécifications] tient la liste et l'état ».
- **Justification** : le registre en tient déjà le nombre et les noms, contrôlés par RI-6 ; un nombre recopié trois fois de plus n'apporte rien au lecteur.
- **Alternatives écartées** : contrôler le nombre dans les trois documents par `inventaires-docs.mjs` — trois recopies de plus à tenir, sans information nouvelle.
- **Compromis** : le lecteur du README suit un lien pour connaître le nombre.
- **ADR** : non.

### D4 — RI-7 lit le tiret et le verbe « est »

- **Statut** : [PROPOSITION — action d'AUD-DOC-55]
- **Choix** : le séparateur admis entre la liste d'ADR et le statut s'étend à `\s+[—–-]\s+` et à `\s+est\s+` (après retrait des accents graves par `texteNu`) ; titres et prose sont lus de la même façon. Tests d'abord dans `scripts/statuts-docs.test.mjs` : « ### 5.4.6 Baromètres (<ADR accepté> — proposé) » et un lien vers ARCH-0046 suivi de « est `Proposé` » avec ARCH-0046 accepté donnent chacun un écart ; « ARCH-0046 — Accepté » et « ARCH-0046 est `Accepté` » n'en donnent pas ; l'intitulé d'un lien « ARCH-0046 — Profil emploi : … » n'en donne pas (réduit par `INTITULE_ADR`).
- **Justification** : la forme qui a échappé au contrôle est celle d'AUD-DOC-55.
- **Alternatives écartées** : lire tout statut présent sur la ligne d'un ADR — faux positifs sur les lignes qui citent plusieurs ADR et statuts.
- **Compromis** : une phrase « <ADR accepté> est proposé comme modèle » serait lue comme un statut ; rejouer `verifier-docs.mjs` sur tout le dépôt et traiter chaque écart nouveau (corriger le texte s'il est faux, reformuler s'il est un faux positif).
- **ADR** : non.

### D5 — Guide de déploiement : renvoi au modèle

- **Statut** : [PROPOSITION — action d'AUD-DOC-57]
- **Choix** : aux lignes `:542`, `:550` et `:567`, la parenthèse devient « (modèle : `.env.example`) », le nom du modèle portant un lien relatif vers le fichier à la racine du dépôt ; la phrase de `:550` sur la cadence et le cache cite les propriétés du serveur `argos.entites.musicbrainz.cadence` et `argos.conservation.cache-musicbrainz`, sans variable `.env` [DÉCISION — porteur du projet, 2026-12-15, Q-1].
- **Justification** : la preuve du constat montre que le modèle porte les trois groupes de variables ; le contrôle de parité cité par le guide (`synology-et-pc.md:446`) n'est plus contredit.
- **Alternatives écartées** : recopier les numéros de ligne du modèle — ils changent à chaque ajout.
- **Compromis** : aucun.
- **ADR** : non.

## Textes cibles

| Document | Emplacement au HEAD du 2026-12-15 | Correction |
|---|---|---|
| arc42 §1.1 | `01-introduction-objectifs.md:15` | D3 |
| arc42 §1.5 | `01-introduction-objectifs.md:50-61` | ajouter « entités suivies : cinéma et séries (TMDB, et JustWatch par TMDB), musique (MusicBrainz) » et « baromètres du marché du travail (API Marché du travail de France Travail) » |
| arc42 §3.1 | `03-contexte-perimetre.md:21-31` | ajouter TMDB, MusicBrainz, France Travail (service d'authentification OAuth2 et API Marché du travail) |
| arc42 §3.3 | `03-contexte-perimetre.md:45-58` | lignes MusicBrainz (recherche et parutions des artistes et labels suivis, API web v2 sans clé, contact dans le `User-Agent`, CC0 ; ADR-0045) et France Travail (indicateurs des baromètres, OAuth2 `client_credentials` et API HTTPS, identifiant et secret en secret ; ARCH-0046 ; contrat non relevé, G-Q68) ; ligne TMDB au statut `[EXISTANT]` |
| arc42 §3.4 | `03-contexte-perimetre.md:64-102` | nœuds et flux TMDB, MusicBrainz, France Travail ; diagramme validé par l'outil Mermaid |
| arc42 §3.5 | `03-contexte-perimetre.md:112-119` | TMDB, MusicBrainz, France Travail dans « Interfaces sortantes » |
| arc42 §5.4.6 | `05-vue-blocs.md:309`, `:311` | titre « (ARCH-0046, Accepté) » ; statut `[EXISTANT]` : ARCH-0046 `Accepté`, état réel de `barometres-emploi` (actif ou archivé) |
| arc42 §8.3 | `08-concepts-transverses.md:112` (« Appels sortants ») | liste des clients `java.net.http` alignée sur le code de fin de sprint 1 (MusicBrainz, France Travail) si elle est encore énumérée |
| D-11 | `d-11-deploiement-cible.md:34` | « TMDB, MusicBrainz, France Travail » dans les sources externes |
| D-12 | `d-12-frontieres-confiance.md:9-15`, `:57-58`, tableau | D1 |
| ARCH-0046 | `0046-profil-emploi-et-indicateurs-officiels.md:12` | « porteur du projet (décisions DM-1 à DM-6 du 2026-11-29 ; acceptation du 2026-12-09, à la fusion du lot 4 de `barometres-emploi`) » |
| README racine | `README.md:15-17`, `:19-27` | D3 ; capacités récentes ; services externes facultatifs (TMDB, MusicBrainz, France Travail) avec leur condition (jeton, contact, accès sur demande) |
| README d'architecture | `/docs/architecture/README.md:9` | D3 |
| Guide de déploiement | `synology-et-pc.md:542`, `:550`, `:567` | D5 |

## Risques

- Texte écrit avant la fusion des sprints 1 et 2 → il décrirait un code périmé ; la tâche 1.1 impose la relecture au HEAD de livraison.
- Faux positifs de RI-7 élargi → traités par D4 (rejouer sur tout le dépôt).

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » : variables MusicBrainz du guide non transmises (D5), statut de TMDB en §3.3, contrat France Travail non relevé.

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-DOC-54 (textes) | revue | relecture contre le code au HEAD de livraison ; `node scripts/verifier-docs.mjs` ; diagrammes validés par l'outil Mermaid | à faire |
| AUD-DOC-54 (contrôle) | unitaire | `scripts/inventaires-docs.test.mjs` : propriété absente de la table, interface absente de §3.5 ou de D-12, exclusion motivée ; échoue sur le dépôt avant la correction des textes | à écrire |
| AUD-DOC-55 | unitaire et dépôt | `scripts/statuts-docs.test.mjs` (D4) ; `node scripts/verifier-docs.mjs` signale §5.4.6 avant la correction, plus après | à écrire |
| AUD-DOC-56 | revue | `git grep -n "spécifications principales"` sans nombre ; `node scripts/verifier-docs.mjs` | à faire |
| AUD-DOC-57 | revue | `git grep -n "porte pas encore" docs/user/deploiement` vide | à faire |

## Documentation durable impactée

- arc42 §1, §3, §5.4.6, §8.3 ; D-11, D-12 et leur description dans `/docs/architecture/diagrams/README.md` si elle cite les frontières ; ARCH-0046 ; `README.md` ; `/docs/architecture/README.md` ; `/docs/user/deploiement/synology-et-pc.md`.
- `.claude/rules/documentation.md` : liste des contrôles (« Vérifier ») complétée de la règle D2.

## Questions ouvertes

Aucune. Q-1 de proposal.md (cadence et cache MusicBrainz) a sa réponse : aucun réglage par `.env`, le guide cite les propriétés du serveur [DÉCISION — porteur du projet, 2026-12-15].
