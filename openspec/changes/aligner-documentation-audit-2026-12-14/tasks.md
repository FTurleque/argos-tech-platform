# Tâches : aligner la documentation sur le code (audit du 2026-12-14)

<!--
Sprint 3 de l'audit du 2026-12-14 (AUD-DOC-54 à AUD-DOC-57), skip_specs: true. Aucune migration Flyway, aucun ADR nouveau.
À livrer après les sprints 1 (`mutualiser-clients-sources-externes`) et 2. Constats : /docs/project/audits/2026-12-14/findings.md.
`.env.example` n'est ni lu ni écrit : seul le porteur du projet l'écrit, et la cadence et le cache MusicBrainz ne s'y règlent pas [DÉCISION — porteur du projet, 2026-12-15, Q-1].
-->

## 1. Préparation

- [x] 1.1 Vérifier que `mutualiser-clients-sources-externes` et les changements du sprint 2 sont fusionnés, partir d'`origin/main` à jour, puis relire au HEAD chaque emplacement du tableau « Textes cibles » de design.md et le code qu'il décrit (clients `ingestion.tmdb`, `ingestion.musicbrainz`, `ingestion.francetravail`, socle commun, ENT-19, état de `barometres-emploi`) — couvre AUD-DOC-54 à 57 — vérification : écarts entre design.md et le HEAD consignés sous « Preuves » avant toute écriture
- [x] 1.2 Vérifier l'état de la branche `claude/heimdall-fournisseur-63097b` (fusionnée ou non) et, si elle l'est, rebaser et reprendre HEIMDALL dans les inventaires (tâche 3.5) ; sinon, signaler dans la pull request les fichiers communs (`/docs/user/deploiement/synology-et-pc.md`, arc42 §3.3 et §5, D-12, registre) — vérification : mention sous « Preuves »

## 2. Contrôles documentaires (test d'abord)

- [x] 2.1 Écrire d'abord dans `scripts/statuts-docs.test.mjs` les cas de design.md D4 (« — proposé » et « est `Proposé` » contre un ADR accepté : un écart chacun ; formes conformes et intitulé de lien : aucun) — couvre AUD-DOC-55 (INV-3) — vérification : `node --test scripts/statuts-docs.test.mjs` échoue sur les deux formes avant 2.2
- [x] 2.2 Élargir le séparateur de RI-7 dans `scripts/statuts-docs.mjs` et mettre à jour l'en-tête (formes lues, limites) — couvre AUD-DOC-55 — vérification : `node --test scripts/statuts-docs.test.mjs` vert ; §5.4.6 étant déjà conforme au HEAD (4.1), la preuve d'échec est celle des cas de test de 2.1 ; tout écart nouveau de `node scripts/verifier-docs.mjs` est traité (texte faux corrigé, faux positif reformulé) et listé sous « Preuves »
- [x] 2.3 Écrire d'abord dans `scripts/inventaires-docs.test.mjs` les cas de design.md D2 : propriété d'adresse sortante absente de la table ; exclusion motivée acceptée ; interface de la table absente d'arc42 §3.5 ; absente de D-12 ; propriété lue dans `application.properties` et dans une annotation `@ConfigProperty` — couvre AUD-DOC-54 (INV-1, INV-2) — vérification : les tests échouent avant 2.4
- [x] 2.4 Écrire la règle (prochain numéro RI libre, RI-14 au HEAD du 2026-12-15, vérifié par `git grep "RI-1[4-9]"` sur toutes les branches) dans `scripts/inventaires-docs.mjs`, sa table d'interfaces (exclusions motivées, dont `argos.alerting.lien-base`, et `argos.reglementaire.legifrance.url` après lecture de son usage) et son appel dans `scripts/verifier-docs.mjs` [DÉCISION — porteur du projet, 2026-12-15 : contrôle conservé] — couvre AUD-DOC-54 — vérification : tests de 2.3 verts ; `node scripts/verifier-docs.mjs` signale France Travail et MusicBrainz absents de §3.5 et France Travail absent de D-12 avant le groupe 3
- [x] 2.5 Citer la nouvelle règle dans `.claude/rules/documentation.md` (« Vérifier ») — vérification : relecture

## 3. Interfaces sortantes (AUD-DOC-54)

- [x] 3.1 arc42 §1.5 et §3.1 : TMDB, MusicBrainz et France Travail dans le périmètre et hors frontière (design.md, « Textes cibles ») — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.2 arc42 §3.3 : lignes MusicBrainz et France Travail, ligne TMDB au statut `[EXISTANT]` ; §3.4 : nœuds et flux des trois sources ; §3.5 : les trois dans « Interfaces sortantes » — vérification : diagramme de §3.4 validé par l'outil Mermaid ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.3 D-11 (`/docs/architecture/diagrams/d-11-deploiement-cible.md:34`) : les trois sources ; D-12 : nœud France Travail, flux et ligne B15 (design.md D1), numéro B15 vérifié sur toutes les branches ; B13 et B14 tels que le sprint 1 les a laissés, relus contre ENT-19 — vérification : deux diagrammes validés par l'outil Mermaid ; `node scripts/verifier-docs.mjs` sans erreur, règle de 2.4 comprise
- [x] 3.4 arc42 §8.3 « Appels sortants » : liste des clients alignée sur le code de fin de sprint 1, si elle les énumère encore ; description de D-12 dans `/docs/architecture/diagrams/README.md` si elle cite les frontières — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 3.5 Si HEIMDALL est fusionné (tâche 1.2) : HEIMDALL dans §3.5, D-11 et la table de la règle de 2.4 (`argos.ia.heimdall.url`) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. ARCH-0046, décompte des spécifications, guide de déploiement

- [x] 4.1 arc42 §5.4.6 (`05-vue-blocs.md:312-314`) : ARCH-0046 y est cité accepté ; statut du code décrit `[EXISTANT]`, `barometres-emploi` dit actif ; le fichier d'ARCH-0046, au gabarit, porte l'acceptation du 2026-12-09 dans sa ligne `**Statut : acceptée**` et n'a pas de ligne « Décideurs » : il ne change pas — couvre AUD-DOC-55 — vérification : `node scripts/verifier-docs.mjs` sans erreur (RI-1, RI-7 élargi)
- [x] 4.2 `/docs/user/deploiement/synology-et-pc.md:542`, `:550`, `:567` : renvoi au modèle (design.md D5) ; phrase de `:550` : la cadence et le cache MusicBrainz se règlent par les propriétés du serveur `argos.entites.musicbrainz.cadence` et `argos.conservation.cache-musicbrainz`, sans variable `.env` ; `compose.yaml` et `.env.example` inchangés [DÉCISION — porteur du projet, 2026-12-15, Q-1] — couvre AUD-DOC-57 — vérification : `git grep -n "porte pas encore" docs/user/deploiement` vide ; `git grep -n -E "ARGOS_ENTITES_MUSICBRAINZ_CADENCE|ARGOS_CONSERVATION_CACHE_MUSICBRAINZ" docs/user/deploiement` vide ; `node scripts/verifier-docs.mjs` sans erreur
- [x] 4.3 `README.md:15-17` et `:19-27`, `/docs/architecture/README.md:9`, arc42 §1.1 (`01-introduction-objectifs.md:15`) : renvoi au registre (design.md D3), capacités récentes et services externes facultatifs dans le README — couvre AUD-DOC-56 — vérification : `git grep -n -E "[0-9]+ spécifications principales" -- "*.md" ":!docs/project/audits" ":!openspec/changes"` vide ; `node scripts/verifier-docs.mjs` sans erreur

## 5. Vérifications d'intégration

- [x] 5.1 Valider le changement — vérification : `openspec validate aligner-documentation-audit-2026-12-14 --strict` réussit
- [x] 5.2 Rejouer les contrôles de la documentation et des scripts — vérification : `node scripts/verifier-docs.mjs --rendu` (si `mmdc` est installé, sinon outil Mermaid pour D-11, D-12 et §3.4), `node --test scripts/*.test.mjs`, `node scripts/verifier-nommage.mjs` et `archgate check` sans erreur

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-54 (textes) | aucune (`skip_specs`) | design.md D1, « Textes cibles » ; D-11, D-12, §3.4 | 1.1, 3.1, 3.2, 3.3, 3.4, 3.5 | relecture au HEAD ; outil Mermaid ; `node scripts/verifier-docs.mjs` | fait |
| AUD-DOC-54 (contrôle) | aucune | design.md D2 ; INV-1, INV-2 | 2.3, 2.4, 2.5 | `scripts/inventaires-docs.test.mjs` | fait |
| AUD-DOC-55 | aucune | design.md D4 ; INV-3 | 2.1, 2.2, 4.1 | `scripts/statuts-docs.test.mjs` ; `node scripts/verifier-docs.mjs` | fait |
| AUD-DOC-56 | aucune | design.md D3 | 4.3 | `git grep` sans nombre ; `node scripts/verifier-docs.mjs` | fait |
| AUD-DOC-57 | aucune | design.md D5 ; Q-1 | 4.2 | `git grep "porte pas encore"` vide | fait |

## Preuves

Relevé du 2026-12-23, branche `docs/fury-2026-12-23-s2`, qui contient `origin/main`. `.env.example` n'est pas relu : la preuve que le modèle porte les variables est celle du constat AUD-DOC-57.

- **1.1** — `mutualiser-clients-sources-externes` est archivé (`2026-12-18-mutualiser-clients-sources-externes`) ; `barometres-emploi` est actif. Écarts entre design.md et le HEAD :
  - ARCH-0046 est au gabarit, accepté, sans ligne « Décideurs » ; §5.4.6 (`05-vue-blocs.md:312-314`) dit la décision acceptée ; restait le statut `[PROPOSITION]` du code décrit ;
  - guide de déploiement : lignes `:543`, `:551` et `:568` ; la phrase de `:551` disait une entité par passage, alors que `CollecteMusique` lit les entités suivies jusqu'à `argos.entites.musicbrainz.duree-max-passage` (ENT-20) : corrigée avec elle ;
  - B13 et B14 portent déjà ENT-19 ; §8.3 cite déjà le socle commun, sa liste de clients omettait MusicBrainz et France Travail ;
  - `argos.ia.heimdall.url` s'ajoute aux adresses sortantes listées par design.md.
- **1.2** — le code de HEIMDALL est fusionné (commits `53a9cfac` et `b5997dda`) ; `fournisseur-heimdall` est actif et BE-0052 proposé : la tâche 3.5 s'applique, au statut [PROPOSITION].
- **2.1, 2.2** — avant 2.2, le cas « après un tiret ou après « est » » échoue (22 tests réussis, 1 en échec) et les deux formes, jouées séparément, ne donnent aucun écart ; après, tous réussissent. Écarts nouveaux sur le dépôt : `docs/specifications/entites-suivies.md:14`, texte faux (ADR-0045 y était dit proposé), corrigé ; design.md et proposal.md de ce changement, qui citaient les formes en exemple, reformulés.
- **2.3, 2.4** — avant 2.4, `scripts/inventaires-docs.test.mjs` échoue au chargement (`ecartsInterfacesSortantes` absente). RI-14 et B15 ne sont cités sur aucune branche hors de ce changement. `argos.reglementaire.legifrance.url` ne forme que des liens (`ConstructionFiches`, `EcheancesReglementaires`) : exclusion motivée. Le motif lit aussi `url-jeton`, que « se termine par `url` » (design.md D2) aurait écarté, et `lien-base`. Avant le groupe 3, `node scripts/verifier-docs.mjs` signale en §3.5 TMDB, MusicBrainz, France Travail, HEIMDALL et les cinq sources d'avis, et dans D-12 France Travail et les cinq sources d'avis : §3.5 et D-12 nomment chaque source d'avis depuis le groupe 3.
- **3.2, 3.3, 5.2** — le pilote a rendu §3.4, D-11 et D-12 (texte du commit `c5215aa3`) avec l'outil Mermaid du connecteur, sans erreur, le 2026-12-23 ; ces trois blocs n'ont pas changé depuis. Le nœud France Travail de D-12 s'appelle `EMPLOI`, et non `FT`, pour ne pas ajouter d'identifiant de deux lettres.
- **Relecture de `c5215aa3`** — RI-14 cherche la forge GitHub hors de « GitHub Releases », lit les seules lignes du tableau des frontières de D-12 et le `name` d'un `@ConfigProperty` à tout rang ; RI-7 lit « sont ». Quatre tests en échec avant la correction (55 réussis, 4 en échec dans les deux fichiers), réussis après. La règle a signalé huit noms absents du tableau (cinq sources d'avis, endoflife.date, JORF, Ollama), ajoutés aux lignes B6 et B8.
- **5.1, 5.2** — `openspec validate` strict réussit ; `node --test scripts/*.test.mjs` : 223 réussis ; `verifier-docs`, `verifier-nommage` et `verifier-configuration` sans erreur ; `archgate check` sort en 0 sans exécuter de règle, sa seule règle portant sur `docs/architecture/adr/` et `.archgate/`, non modifiés.
- **4.2, 4.3** — les trois `git grep` des tâches ne rendent rien.

## Workflow follow-up

- Mettre à jour le statut d'AUD-DOC-54 à AUD-DOC-57 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive aligner-documentation-audit-2026-12-14`).
