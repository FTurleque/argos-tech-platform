# Tâches : aligner la documentation sur le code (audit du 2026-12-14)

<!--
Sprint 3 de l'audit du 2026-12-14 (AUD-DOC-54 à AUD-DOC-57), skip_specs: true. Aucune migration Flyway, aucun ADR nouveau.
À livrer après les sprints 1 (`mutualiser-clients-sources-externes`) et 2. Constats : /docs/project/audits/2026-12-14/findings.md.
`.env.example` n'est ni lu ni écrit : seul le porteur du projet l'écrit, et la cadence et le cache MusicBrainz ne s'y règlent pas [DÉCISION — porteur du projet, 2026-12-15, Q-1].
-->

## 1. Préparation

- [ ] 1.1 Vérifier que `mutualiser-clients-sources-externes` et les changements du sprint 2 sont fusionnés, partir d'`origin/main` à jour, puis relire au HEAD chaque emplacement du tableau « Textes cibles » de design.md et le code qu'il décrit (clients `ingestion.tmdb`, `ingestion.musicbrainz`, `ingestion.francetravail`, socle commun, ENT-19, état de `barometres-emploi`) — couvre AUD-DOC-54 à 57 — vérification : écarts entre design.md et le HEAD consignés sous « Preuves » avant toute écriture
- [ ] 1.2 Vérifier l'état de la branche `claude/heimdall-fournisseur-63097b` (fusionnée ou non) et, si elle l'est, rebaser et reprendre HEIMDALL dans les inventaires (tâche 3.5) ; sinon, signaler dans la pull request les fichiers communs (`/docs/user/deploiement/synology-et-pc.md`, arc42 §3.3 et §5, D-12, registre) — vérification : mention sous « Preuves »

## 2. Contrôles documentaires (test d'abord)

- [ ] 2.1 Écrire d'abord dans `scripts/statuts-docs.test.mjs` les cas de design.md D4 (« — proposé » et « est `Proposé` » contre un ADR accepté : un écart chacun ; formes conformes et intitulé de lien : aucun) — couvre AUD-DOC-55 (INV-3) — vérification : `node --test scripts/statuts-docs.test.mjs` échoue sur les deux formes avant 2.2
- [ ] 2.2 Élargir le séparateur de RI-7 dans `scripts/statuts-docs.mjs` et mettre à jour l'en-tête (formes lues, limites) — couvre AUD-DOC-55 — vérification : `node --test scripts/statuts-docs.test.mjs` vert ; `node scripts/verifier-docs.mjs` signale `05-vue-blocs.md:309` et `:311` ; tout autre écart nouveau est traité (texte faux corrigé, faux positif reformulé) et listé sous « Preuves »
- [ ] 2.3 Écrire d'abord dans `scripts/inventaires-docs.test.mjs` les cas de design.md D2 : propriété d'adresse sortante absente de la table ; exclusion motivée acceptée ; interface de la table absente d'arc42 §3.5 ; absente de D-12 ; propriété lue dans `application.properties` et dans une annotation `@ConfigProperty` — couvre AUD-DOC-54 (INV-1, INV-2) — vérification : les tests échouent avant 2.4
- [ ] 2.4 Écrire la règle (prochain numéro RI libre, RI-14 au HEAD du 2026-12-15, vérifié par `git grep "RI-1[4-9]"` sur toutes les branches) dans `scripts/inventaires-docs.mjs`, sa table d'interfaces (exclusions motivées, dont `argos.alerting.lien-base`, et `argos.reglementaire.legifrance.url` après lecture de son usage) et son appel dans `scripts/verifier-docs.mjs` [DÉCISION — porteur du projet, 2026-12-15 : contrôle conservé] — couvre AUD-DOC-54 — vérification : tests de 2.3 verts ; `node scripts/verifier-docs.mjs` signale France Travail et MusicBrainz absents de §3.5 et France Travail absent de D-12 avant le groupe 3
- [ ] 2.5 Citer la nouvelle règle dans `.claude/rules/documentation.md` (« Vérifier ») — vérification : relecture

## 3. Interfaces sortantes (AUD-DOC-54)

- [ ] 3.1 arc42 §1.5 et §3.1 : TMDB, MusicBrainz et France Travail dans le périmètre et hors frontière (design.md, « Textes cibles ») — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.2 arc42 §3.3 : lignes MusicBrainz et France Travail, ligne TMDB au statut `[EXISTANT]` ; §3.4 : nœuds et flux des trois sources ; §3.5 : les trois dans « Interfaces sortantes » — vérification : diagramme de §3.4 validé par l'outil Mermaid ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.3 D-11 (`/docs/architecture/diagrams/d-11-deploiement-cible.md:34`) : les trois sources ; D-12 : nœud France Travail, flux et ligne B15 (design.md D1), numéro B15 vérifié sur toutes les branches ; B13 et B14 tels que le sprint 1 les a laissés, relus contre ENT-19 — vérification : deux diagrammes validés par l'outil Mermaid ; `node scripts/verifier-docs.mjs` sans erreur, règle de 2.4 comprise
- [ ] 3.4 arc42 §8.3 « Appels sortants » : liste des clients alignée sur le code de fin de sprint 1, si elle les énumère encore ; description de D-12 dans `/docs/architecture/diagrams/README.md` si elle cite les frontières — vérification : relecture ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 3.5 Si HEIMDALL est fusionné (tâche 1.2) : HEIMDALL dans §3.5, D-11 et la table de la règle de 2.4 (`argos.ia.heimdall.url`) — vérification : `node scripts/verifier-docs.mjs` sans erreur

## 4. ARCH-0046, décompte des spécifications, guide de déploiement

- [ ] 4.1 arc42 §5.4.6 (`05-vue-blocs.md:309`, `:311`) : ARCH-0046 cité `Accepté`, statut `[EXISTANT]`, état réel de `barometres-emploi` ; ARCH-0046 ligne « Décideurs » (`:12`) : acceptation du 2026-12-09 à la fusion du lot 4 (commit `1557585f`), clarification sans changement de décision (le hook `garde-ecriture` demande confirmation) — couvre AUD-DOC-55 — vérification : `node scripts/verifier-docs.mjs` sans erreur (RI-1, RI-7 élargi)
- [ ] 4.2 `/docs/user/deploiement/synology-et-pc.md:542`, `:550`, `:567` : renvoi au modèle (design.md D5) ; phrase de `:550` : la cadence et le cache MusicBrainz se règlent par les propriétés du serveur `argos.entites.musicbrainz.cadence` et `argos.conservation.cache-musicbrainz`, sans variable `.env` ; `compose.yaml` et `.env.example` inchangés [DÉCISION — porteur du projet, 2026-12-15, Q-1] — couvre AUD-DOC-57 — vérification : `git grep -n "porte pas encore" docs/user/deploiement` vide ; `git grep -n -E "ARGOS_ENTITES_MUSICBRAINZ_CADENCE|ARGOS_CONSERVATION_CACHE_MUSICBRAINZ" docs/user/deploiement` vide ; `node scripts/verifier-docs.mjs` sans erreur
- [ ] 4.3 `README.md:15-17` et `:19-27`, `/docs/architecture/README.md:9`, arc42 §1.1 (`01-introduction-objectifs.md:15`) : renvoi au registre (design.md D3), capacités récentes et services externes facultatifs dans le README — couvre AUD-DOC-56 — vérification : `git grep -n -E "[0-9]+ spécifications principales" -- "*.md" ":!docs/project/audits" ":!openspec/changes/archive"` vide ; `node scripts/verifier-docs.mjs` sans erreur

## 5. Vérifications d'intégration

- [ ] 5.1 Valider le changement — vérification : `openspec validate aligner-documentation-audit-2026-12-14 --strict` réussit
- [ ] 5.2 Rejouer les contrôles de la documentation et des scripts — vérification : `node scripts/verifier-docs.mjs --rendu` (si `mmdc` est installé, sinon outil Mermaid pour D-11, D-12 et §3.4), `node --test scripts/*.test.mjs`, `node scripts/verifier-nommage.mjs` et `archgate check` sans erreur

## Matrice de traçabilité

| Constat | Exigence / scénario | Conception / diagramme | Tâche | Test ou preuve | État de la preuve |
|---|---|---|---|---|---|
| AUD-DOC-54 (textes) | aucune (`skip_specs`) | design.md D1, « Textes cibles » ; D-11, D-12, §3.4 | 1.1, 3.1, 3.2, 3.3, 3.4, 3.5 | relecture au HEAD ; outil Mermaid ; `node scripts/verifier-docs.mjs` | à faire |
| AUD-DOC-54 (contrôle) | aucune | design.md D2 ; INV-1, INV-2 | 2.3, 2.4, 2.5 | `scripts/inventaires-docs.test.mjs` | à écrire |
| AUD-DOC-55 | aucune | design.md D4 ; INV-3 | 2.1, 2.2, 4.1 | `scripts/statuts-docs.test.mjs` ; `node scripts/verifier-docs.mjs` | à écrire |
| AUD-DOC-56 | aucune | design.md D3 | 4.3 | `git grep` sans nombre ; `node scripts/verifier-docs.mjs` | à faire |
| AUD-DOC-57 | aucune | design.md D5 ; Q-1 | 4.2 | `git grep "porte pas encore"` vide | à faire |

## Preuves

À consigner à l'exécution : relecture de 1.1 (écarts entre design.md et le HEAD de livraison), état de la branche HEIMDALL (1.2), écarts nouveaux révélés par RI-7 élargi (2.2), sorties des contrôles (5.2). `.env.example` n'est pas relu : la preuve que le modèle porte les variables est celle du constat AUD-DOC-57.

## Workflow follow-up

- Mettre à jour le statut d'AUD-DOC-54 à AUD-DOC-57 dans le prochain état d'audit.
- Archiver le changement uniquement sur demande explicite, après revue (`openspec archive aligner-documentation-audit-2026-12-14`).
