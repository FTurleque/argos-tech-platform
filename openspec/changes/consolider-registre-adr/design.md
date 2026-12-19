# Conception : consolider le registre des ADR et l'aligner sur le format Archgate

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] (légende : /docs/specifications/README.md#statuts-des-informations). -->

**Niveau de conception** : allégée — gouvernance documentaire sans composant du produit ; le design porte les options de format chiffrées, le plan de migration et les risques.

## Contexte technique

- Le registre est `docs/architecture/adr/` : 51 fichiers `NNNN-slug.md` (numéros 0001 à 0052, 0043 absent), `README.md` (index par thème) et `template.md` [EXISTANT]. `.archgate/config.json` y pointe (`paths.adrs`) et ne déclare aucun domaine [EXISTANT].
- Archgate 0.61.0 liste les 51 ADR (`id: ADR-NNNN`, `domain: architecture`, `rules: false`) et signale `README.md` et `template.md` comme non lus [EXISTANT — `archgate adr list`, `archgate check`].
- Aucun fichier de `.github/workflows/` n'appelle `archgate` [EXISTANT — `.claude/README.md`] : le contrôle du registre en CI repose sur `scripts/verifier-docs.mjs`.
- Contrôles du registre dans le dépôt [EXISTANT] :
  - `scripts/verifier-docs.mjs` : RI-1 (statut de chaque ADR dans son fichier, l'index et arc42 §9.1), RI-7 et RI-8 (statuts d'ADR recopiés, décision acceptée jamais écrite comme proposition) ; `fichiersAdr()` lit les fichiers `^\d{4}-.+\.md` du dossier ;
  - `scripts/statuts-docs.mjs` et son test ;
  - `.claude/scripts/numeros-libres.mjs` (motif `(\d{4})-[^/]+\.md`) et `.claude/hooks/contexte-session.mjs` ;
  - `.claude/hooks/garde-ecriture.mjs` : demande confirmation avant d'écrire un ADR accepté (motif `^docs/architecture/adr/\d{4}-[^/]+\.md$`) ;
  - `.claude/rules/documentation.md` (section ADR) et `docs/architecture/arc42/09-decisions.md` (§9.1 à §9.5).
- Ce que minos fait [EXISTANT — lecture seule de `N:\workspace-dev\minos-code-intelligence`] : identifiant `{PRÉFIXE}-{NNNN}` par domaine (ARCH, BE, DATA, GEN, SEC), numéro unique dans tout le registre et jamais renuméroté ; fichier `{ID}-{slug}.md` ; sections `Context`, `Decision`, `Do's and Don'ts`, `Consequences`, `Compliance and Enforcement`, `References` ; dossier `archive/` non lu par Archgate, avec bandeau ; dossier `gabarit/` ; règle compagnon `{ID}-{slug}.rules.ts` seulement quand la contrainte se vérifie par lecture de fichiers.

## Exigences couvertes

Aucune exigence OpenSpec (`skip_specs: true`).

## Objectifs et non-objectifs

**Objectifs :**
- Réduire le registre actif aux décisions d'architecture durables, entre options réelles et coûteuses à inverser (18 ADR visés).
- Donner aux ADR conservés le format Archgate que le porteur retient.
- Garder l'historique : aucun ADR supprimé, un ADR accepté ne change pas de décision.

**Non-objectifs :**
- Imposer un nombre d'ADR.
- Écrire une règle Archgate qui répète un contrôle déjà tenu par ArchUnit, un test de `argos-ui`, un hook ou un script.
- Toucher au numéro 0043.

## Filtre appliqué

Trois questions, comme dans minos : quel choix entre options réelles est fixé ; contraint-il durablement plusieurs modules, une surface publique, un modèle de sécurité ou la livraison ; l'inverser casserait-il des données, des contrats, des garanties ou une part importante du code. Un ADR remplacé, une proposition que rien ne porte, une exigence, un mécanisme décrit ou une convention d'outillage de la documentation n'en est pas un. Le tableau ADR par ADR est dans [`classement-adr.md`](/openspec/changes/consolider-registre-adr/classement-adr.md).

Résultat [PROPOSITION] : 7 ADR gardés, 31 consolidés en 10 ADR, 6 archivés, 7 reclassés (51 au total), plus un ADR du registre : 18 actifs.

## Options de format, chiffrées

Mesures du 2026-12-18 [EXISTANT — `git ls-files`, motif `ADR-00nn` ou nom de fichier d'ADR, hors `docs/audit/`, `openspec/changes/archive/` et le dossier des ADR]. « Code et outillage » désigne `argos-server/src`, `argos-ui/src`, `argos-desktop`, `e2e`, `scripts/*.mjs`, `.claude/hooks` et `.github`, tests compris.

### Coût commun à toutes les options (la réduction du registre)

| Mesure | Valeur |
|---|---|
| Fichiers qui citent un ADR consolidé, archivé ou reclassé | 415, dont 279 de code et d'outillage |
| Fichiers qui ont un lien vers le fichier d'un ADR qui change de dossier (somme par ensemble, doublons possibles) | 62 |
| Fichiers qui citent un ADR gardé (0019, 0023, 0026, 0028, 0029, 0030, 0052) | 114, dont 51 de code et d'outillage ; 45 ne citent que des ADR gardés |
| Scripts à adapter | `verifier-docs.mjs` (lecture du dossier, RI-1, RI-7, RI-8, section « Archives » de l'index), `statuts-docs.mjs`, `numeros-libres.mjs`, `garde-ecriture.mjs`, leurs tests |

Un ADR archivé garde son numéro d'origine et son fichier ; les liens vers lui passent par `archive/`. Une mention textuelle `ADR-0037` dans un commentaire de code reste vraie (l'ADR archivé nomme son successeur), mais RI-7 compare les statuts cités : une mention d'ADR-0037 qui lui prête le statut Accepté après l'archivage est un écart.

### O0 — Garder le format actuel (réduire seulement)

- Format : inchangé (`ADR-NNNN`, sections françaises, `rules: false`).
- Coût : le coût commun seul ; les 10 ADR consolidés sont écrits dans le format actuel.
- Résultat : `archgate check` reste à 0 règle ; aucune section « Do's and Don'ts » (les résumés `archgate review-context` lisent ces sections d'après GEN-0073 de minos) ; l'écart de format avec les applications voisines subsiste.

### O1 — Sections Archgate, `ADR-NNNN` conservé

- Format : `id: ADR-NNNN`, sections `Context`, `Decision`, `Do's and Don'ts`, `Consequences`, `Compliance and Enforcement`, `References`, texte en français.
- Variante O1a : fichiers `NNNN-slug.md` inchangés. Variante O1b : fichiers renommés `ADR-NNNN-slug.md`, conformes à la convention `{ID}-{slug}.md` d'Archgate.
- Coût en plus du coût commun : réécriture de 18 ADR (7 gardés, 10 consolidés, 1 du registre) ; O1b ajoute le renommage de 7 fichiers gardés, 19 fichiers qui les relient, et les motifs de `verifier-docs.mjs`, `numeros-libres.mjs`, `garde-ecriture.mjs` et `statuts-docs.mjs`.
- Les 44 ADR archivés, reclassés ou consolidés gardent leur format d'origine (non lus par Archgate).

### O2 — Identifiants par domaine, comme minos

- Format : `{PRÉFIXE}-{NNNN}` (ARCH, BE, DATA, GEN, SEC), numéro unique dans tout le registre, `domains` déclaré dans `.archgate/config.json` ; sections de O1 ; fichiers `{ID}-{slug}.md`.
- Coût en plus de O1b : réécrire l'identifiant des 7 ADR gardés dans 114 fichiers (51 de code et d'outillage), en plus des liens ; deux notations coexistent dans le dépôt (`ADR-0016` pour l'archive, `SEC-0054` pour l'actif) ; chaque ADR transverse demande un choix de domaine (C1 : architecture ou data).
- Les ADR consolidés naissent déjà avec leur préfixe : leur coût ne dépend pas de l'option.

### Comparaison

| Critère | O0 | O1a | O1b | O2 |
|---|---|---|---|---|
| ADR réécrits | 10 | 18 | 18 | 18 |
| Fichiers de code et d'outillage touchés en plus du coût commun | 0 | 0 | 0 | 51 |
| Autres fichiers touchés en plus du coût commun | 0 | 0 | 19 | 19 + 63 (recoupement possible) |
| Scripts adaptés en plus du coût commun | 0 | 0 | 4 | 4 |
| Sections Archgate | non | oui | oui | oui |
| Nom de fichier selon la convention Archgate | non | non | oui | oui |
| Identifiant par domaine comme minos | non | non | non | oui |

Décision [DÉCISION — porteur du projet, 2026-12-19] : **O2**, avec l'ADR du registre (R) et sa règle compagnon. Le coût de O2 en plus de O1b est la réécriture des identifiants des 7 ADR gardés dans 114 fichiers (51 de code et d'outillage, tests compris) ; elle se fait par script, avec la table de correspondance ancien → nouveau, dans la PR 2.

## Numérotation et domaines

[DÉCISION — porteur du projet, 2026-12-19] Chaque ADR consolidé prend un numéro neuf, unique dans tout le registre, à partir du premier numéro libre ; les ADR consolidés partent dans `archive/` avec le bandeau « remplacé par ». Les numéros 0053 à 0063 sont réservés dans l'index des ADR : 0053 à 0062 pour C1 à C10, 0063 pour l'ADR du registre (R). Le numéro 0043 reste réservé. Les sept ADR gardés gardent leur numéro et prennent le préfixe de leur domaine.

Le domaine de chaque ADR et la table de correspondance figurent dans [`classement-adr.md`](/openspec/changes/consolider-registre-adr/classement-adr.md).

## Plan de migration (étape 2)

Chaque PR est livrée par le skill `pr-autopilot` ; `archgate check`, `archgate adr list`, `node scripts/verifier-docs.mjs`, `openspec validate --all --strict` et `node scripts/verifier-nommage.mjs` passent avant le push. Aucune PR ne rebase ni ne fusionne `main` de force.

| PR | Contenu | Pourquoi dans cet ordre |
|---|---|---|
| 1 | Archivage de 6 ADR (0004, 0006, 0007, 0012, 0017, 0018), reclassement de 6 ADR (0005, 0020, 0034, 0036, 0045, 0050), dossier `archive/` avec bandeaux, section « Archives » de l'index et d'arc42 §9, lecture de `archive/` par `verifier-docs.mjs` et `statuts-docs.mjs`, repointage des liens et des statuts cités | aucune décision nouvelle : le sens de chaque ADR est intact ; l'outillage apprend le dossier `archive/` avant les PR suivantes |
| 2 | Format O2 : domaines déclarés dans `.archgate/config.json`, les 10 ADR consolidés écrits et les 7 ADR gardés réécrits d'après les gabarits de `gabarit/`, archivage des 31 ADR consolidés avec bandeau, table de correspondance et repointage scripté des mentions | le contenu et le format changent ensemble pour ne réécrire chaque ADR qu'une fois ; les outils de `scripts/`, `.claude/hooks/` et `.claude/scripts/` lisent les identifiants par domaine |
| 3 | ADR du registre (R) et sa règle `.rules.ts` : identifiant égal au nom de fichier, numéro unique, ADR présent dans l'index, sections Archgate présentes, dossier `.archgate/adrs/` vide ; la règle est vue en échec sur une mutation avant le commit | seul contrôle sans équivalent existant |
| 4 | `.claude/rules/documentation.md` (section ADR), index `README.md`, arc42 §9 et §8.6 et §8.11 (reclassements), `.claude/README.md`, mémoire de l'agent | alignement de la documentation sur le registre final |

ADR-0046 reste actif jusqu'à l'archivage de `barometres-emploi`, puis se reclasse dans la spec `profil-emploi` (Q-3) dans une PR de suite.

## Décisions, alternatives et compromis

### D1 — Le registre cible garde 18 ADR actifs

- **Statut** : [PROPOSITION]
- **Choix** : 7 gardés, 10 consolidés, 1 du registre ; le chiffre résulte du filtre, il n'est pas imposé.
- **Justification** : l'ordre de 10 à 20 ADR demandé par le porteur ; les décisions regroupées partagent un sujet et un contrôle.
- **Alternatives écartées** : un ADR par ensemble de modules (plus fin) — plus de documents que de décisions distinctes ; archiver tous les ADR sans règle de code (perd les raisons des choix coûteux à inverser).
- **Compromis** : un ADR consolidé est plus long ; l'historique des décisions séparées reste dans `archive/`.
- **ADR** : R, l'ADR du registre (Q-1).

### D2 — Un ADR amendé en partie est consolidé avec son amendement

- **Statut** : [PROPOSITION], règle de minos (GEN-0073, décision 5)
- **Choix** : 0022 avec 0042, 0047, 0048 ; 0024 avec 0051 ; 0041 avec 0049.
- **Justification** : le lecteur ne reconstruit pas la décision en vigueur à partir de deux documents.
- **Alternatives écartées** : garder les ADR amendés tels quels, en s'appuyant sur les champs « Remplace » et « Remplacé par » — le lecteur doit croiser quatre ADR pour le client desktop.
- **Compromis** : l'ADR consolidé reprend la décision en vigueur sans en changer le sens ; sa rédaction demande la relecture du porteur.

### D3 — Aucune règle Archgate quand un contrôle existant porte la contrainte

- **Statut** : [PROPOSITION], règle de la politique des ADR (« ne pas réécrire le même contrôle dans deux outils »)
- **Choix** : la section `Compliance and Enforcement` d'un ADR consolidé cite le test, le hook ou le script qui tient la contrainte ; seule la règle du registre (R) est écrite.
- **Alternatives écartées** : doubler les tests ArchUnit par des règles Archgate (deux sources à tenir, aucune garantie supplémentaire) ; les règles Archgate sans CI (aucun workflow n'appelle `archgate`) — le porteur peut décider d'en ajouter un (hors périmètre).

## Risques

- **Conflits avec les changements actifs** : 13 changements OpenSpec et plusieurs worktrees citent des ADR ; la PR 2 réécrit des mentions dans tout le dépôt → atténuation : lancer la PR 2 quand peu de changements sont ouverts (Q-5), repointage scripté et rejouable sur un arbre à jour.
- **Perte de sens à la consolidation** → atténuation : chaque ADR consolidé liste les ADR qu'il remplace, ses sections reprennent les décisions numérotées ; revue du porteur avant passage à `Accepté`.
- **RI-7 et RI-8 signalent les statuts cités après l'archivage** → atténuation : adapter `statuts-docs.mjs` dans la PR 1 et exécuter `verifier-docs.mjs` avant chaque push.
- **Mémoire de l'agent et règles `.claude/`** : `.claude/rules/documentation.md` impose aujourd'hui `id: ADR-NNNN`, `domain: architecture`, `rules: false` → atténuation : PR 4, avec le hook `garde-ecriture`.

## Écarts code / tests / specs / documentation

Écart connu, accepté par le porteur : quatre ADR consolidés dépassent 10 Ko (ARCH-0053, ARCH-0060, ARCH-0061, SEC-0057) et treize sections `Decision` dépassent 2000 caractères ; `archgate check` en affiche les avertissements de briefing, qui restent visibles. Les citations « point N » d'un ADR consolidé restent sur l'ADR archivé, dont la numérotation des décisions est exacte.

Aucun écart nouveau constaté entre les ADR et le code lors de cet audit : les décisions lues sont décrites par leurs tests d'architecture (`classement-adr.md`, dernière section). Le sondage du code a porté sur les tests d'architecture et les hooks ; il ne prouve pas la conformité de chaque ADR, ce qui relève de `adr-check`.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| Registre cohérent après chaque PR | script | `node scripts/verifier-docs.mjs` sans erreur | à exécuter à chaque PR |
| ADR lus par Archgate | outil | `archgate adr list` liste les 18 ADR actifs, aucun fichier non lu hors `README.md` | à exécuter à la PR 2 |
| Règle du registre | outil | `archgate check` en échec sur une mutation (identifiant différent du nom de fichier, ADR absent de l'index), puis passant | à écrire à la PR 3 |
| Nommage | script | `node scripts/verifier-nommage.mjs` après `git add` | à exécuter à chaque PR |
| Changement valide | outil | `openspec validate consolider-registre-adr --strict` et `openspec validate --all --strict` | exécuté à l'étape 1 |

## Documentation durable impactée

- `/docs/architecture/adr/README.md`, `/docs/architecture/adr/gabarit/template.md`, `/docs/architecture/arc42/09-decisions.md`, §8.6 et §8.11 d'arc42, `/.claude/rules/documentation.md`, `/.claude/README.md`, `/.archgate/config.json`.

## Questions ouvertes

Q-1 à Q-5 de `proposal.md` sont répondues. Q-6 à Q-10 attendent la relecture du porteur après la fusion des dix ADR consolidés.
