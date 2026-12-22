# Conception : compléter l'alignement de la documentation (audit du 2026-12-22)

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — documentation et contrôles documentaires ; aucun code de production.

## Contexte technique

Les contrôles sont des fonctions pures (texte en entrée, écarts en sortie) appelées par `scripts/verifier-docs.mjs` et `scripts/verifier-configuration.mjs` [EXISTANT]. RI-7 ne lit un statut que placé après l'identifiant de l'ADR [EXISTANT — `scripts/statuts-docs.mjs`, « Limites »] ; dans les tableaux d'arc42 §2 et §4, le statut est dans une cellule qui précède. Motivation : proposal.md.

## Exigences couvertes

Aucune exigence nouvelle (`skip_specs: true`).

| Constat | Section(s) de conception | Diagramme(s) |
|---|---|---|
| AUD-DOC-58 | D1 | — |
| AUD-DOC-60 | D2 | — |
| AUD-DOC-61 | « Textes cibles » | — |
| AUD-DOC-62 | « Textes cibles » | vue de déploiement d'arc42 §7.3 (modifiée) |
| AUD-DOC-63 | D3 | — |
| AUD-DOC-67 | D4 | — |

## Objectifs et non-objectifs

**Objectifs :**
- Chaque écart corrigé qui avait échappé aux contrôles fait échouer un contrôle s'il revient.

**Non-objectifs :**
- Juger du contenu des skills ou de la qualité des commentaires de `.env.example`.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Documentation (README, arc42, inventaire des diagrammes) | décrire le code au HEAD | présenter BE-0052 comme accepté | modifiée |
| Contrôles documentaires et de configuration | D1 à D4 | signaler un texte conforme | modifiés |

## Modèle de domaine et invariants

- **INV-1** : la borne haute écrite dans la ligne D-13 de l'inventaire est le plus grand numéro de migration du dépôt.
- **INV-2** : une variable est déclarée une seule fois dans `.env.example`, commentée ou non.
- **INV-3** : tout skill cité par une règle, une commande, un skill ou `CLAUDE.md` est défini sous `.claude/skills/` ou déclaré avec son origine dans `.claude/README.md`.
- **INV-4** : dans une ligne de tableau d'arc42 qui a une cellule de statut et cite un seul ADR, le statut est celui de l'ADR.

## Traitements et interactions

Non applicable — aucun traitement du produit.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

`.env.example` n'est ni lu ni écrit par l'assistant ; son texte est préparé ici. `ARGOS_IA_HEIMDALL_JETON` y reste sans valeur (contrôle existant).

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Le contrôle D2 échoue tant que `.env.example` porte le doublon : la correction du porteur du projet entre dans la même pull request, avant l'activation du contrôle. Un `.env` déjà copié n'est pas modifié. Retour arrière : revert du commit.

## Décisions, alternatives et compromis

### D1 — Plage des migrations contrôlée

- **Statut** : [PROPOSITION — action d'AUD-DOC-58]
- **Choix** : une règle RI (prochain numéro libre) compare « V1 à V<n> » de la ligne D-13 au plus grand numéro sous `db/migration`.
- **Justification** : le même écart renaît à chaque migration.
- **Alternatives écartées** : retirer la plage — elle dit au lecteur jusqu'où va D-13.
- **Compromis** : chaque migration met à jour cette ligne, ce que la règle rappelle.
- **ADR** : non.

### D2 — Variable en double refusée ; texte de `.env.example`

- **Statut** : contrôle : [PROPOSITION — action d'AUD-DOC-60] ; rédacteur du fichier : [DÉCISION — porteur du projet, 2026-12-15]
- **Choix** : `verifier-configuration.mjs` signale chaque variable déclarée plus d'une fois, avec ses numéros de ligne. Le porteur du projet supprime le second bloc HEIMDALL (`:175-183` au HEAD de l'audit) et place ces commentaires au-dessus des trois variables :

```text
# Calcul des statistiques des sujets, expression cron Quartz. Défaut : 0 30 5 * * ? (chaque jour à 5 h 30).
# ARGOS_SUJETS_STATISTIQUES_CRON
# Clé de l'API TMDB (cinéma et séries), facultative : sans elle, cette source reste inactive.
# ARGOS_ENTITES_TMDB_CLE
# Contact transmis à MusicBrainz dans le User-Agent (musique), facultatif : sans lui, cette source reste inactive.
# ARGOS_ENTITES_MUSICBRAINZ_CONTACT
```

  Les lignes qui nomment une variable servent de repère : la déclaration existante reste telle quelle.
- **Justification** : la dernière définition l'emporte ; une valeur écrite dans le premier bloc est sans effet.
- **Alternatives écartées** : corriger le fichier sans contrôle — le doublon est passé inaperçu une fois.
- **Compromis** : une action du porteur du projet est nécessaire. Le comportement « source inactive » est relu dans le code avant de lui remettre le texte (tâche 1.1).
- **ADR** : non.

### D3 — Origine des skills déclarée

- **Statut** : [DÉCISION — porteur du projet, 2026-12-22] ; forme du contrôle : [PROPOSITION]
- **Choix** : `.claude/README.md` reçoit un tableau « Skills du poste » (nom, origine `~/.claude/skills` du porteur, usage, solution sans lui : pour `pr-autopilot`, suivre les règles de livraison de `CLAUDE.md` ; pour `adr-author`, `archgate:adr-author` ou le gabarit du registre). Une règle RI relève les noms écrits « skill `nom` » ou « `nom` » en tête d'une étape de skill dans `CLAUDE.md` et `.claude/**/*.md`, hors mémoire des agents, et vérifie INV-3 ; un nom `plugin:skill` est admis si le plugin est dans `enabledPlugins`.
- **Justification** : aucune copie à tenir à jour ; un lecteur sans ces skills sait quoi faire.
- **Alternatives écartées** : versionner les skills — copies qui divergent.
- **Compromis** : la règle ne lit que la forme « skill `nom` » ; ses limites s'écrivent en tête du script.
- **ADR** : non.

### D4 — Statut placé avant l'ADR dans un tableau

- **Statut** : [PROPOSITION — action d'AUD-DOC-67]
- **Choix** : RI-7 lit aussi une ligne de tableau dont une cellule commence par un mot de statut (« Proposé », « Décision proposée ») et dont une autre cite un seul ADR hors parenthèses ; ADR actifs et historiques. Les deux lignes n8n deviennent « Rejeté (2026-12-19) » et le lien d'arc42 §4.6 porte « (rejeté) ».
- **Justification** : la ligne garde la trace utile d'une option écartée, avec le bon statut.
- **Alternatives écartées** : supprimer les lignes — un lecteur pourrait reproposer n8n sans voir le rejet.
- **Compromis** : les lignes qui citent plusieurs ADR restent hors contrôle.
- **ADR** : non.

## Textes cibles

| Document | Emplacement au HEAD `bdbecf2b` | Correction |
|---|---|---|
| Inventaire des diagrammes | `diagrams/README.md:40` | V60 ; dernière migration relue à la livraison |
| arc42 §8.10 | `08-concepts-transverses.md:407` | « [EXISTANT — changement `charger-vues-ihm-a-la-demande`, non archivé, AUD-PER-46] », preuve : `argos-ui/tests/vues-a-la-demande.test.mjs` |
| README racine | `README.md:26` | ligne HEIMDALL : passerelle locale facultative pour les trois résumés, désactivée par défaut, [PROPOSITION], BE-0052 |
| arc42 §3.1 | `03-contexte-perimetre.md:24` | HEIMDALL hors frontière, mêmes mentions |
| arc42 §6 | `06-vue-execution.md:98` | l'indisponibilité de l'IA couvre Ollama et HEIMDALL |
| arc42 §7.3 | `07-vue-deploiement.md:42-63` | nœud et flux HEIMDALL facultatifs, hors de la pile Compose ; diagramme validé par l'outil Mermaid |
| arc42 §2, §4 | `02-contraintes.md:37` ; `04-strategie-solution.md:62`, `:108` | D4 |
| `.claude/README.md` | section « Skills » | D3 |

## Risques

- Conflit avec `aligner-documentation-audit-2026-12-14` (RI-7, README, arc42 §3) → livraison après lui, textes relus au HEAD.
- Faux positifs des règles D3 et D4 → rejeu sur tout le dépôt, chaque écart traité avant livraison.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-DOC-58 | unitaire, dépôt | `scripts/inventaires-docs.test.mjs` ; `verifier-docs.mjs` en échec avant le texte | à écrire |
| AUD-DOC-60 | unitaire, dépôt | `scripts/verifier-configuration.test.mjs` ; `verifier-configuration.mjs` | à écrire |
| AUD-DOC-61, AUD-DOC-62 | revue | relecture contre le code ; outil Mermaid | à faire |
| AUD-DOC-63 | unitaire, dépôt | `scripts/inventaires-docs.test.mjs` | à écrire |
| AUD-DOC-67 | unitaire, dépôt | `scripts/statuts-docs.test.mjs` ; `verifier-docs.mjs` en échec avant le texte | à écrire |

## Documentation durable impactée

Celle de « Textes cibles », et `.claude/rules/documentation.md` pour les nouvelles règles.

## Questions ouvertes

Aucune.
