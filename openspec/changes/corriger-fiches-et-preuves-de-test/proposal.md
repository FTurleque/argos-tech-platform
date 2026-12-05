# Proposition : corriger les fiches et les preuves de test

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

## Why — Pourquoi

L'audit du 2026-12-05 relève que les fiches de spécification ne disent plus l'état du produit : elles présentent comme absent, à faire ou ouvert ce qui est livré ou tranché (AUD-DOC-44, 19 passages ; AUD-DOC-07, tâche 3.3 dite en attente alors qu'elle est cochée), décrivent des comportements que le code ne suit plus (AUD-DOC-47, 10 passages hors mention IA par MCP), citent comme preuves des méthodes ou classes de test absentes ou déplacées (AUD-DOC-48, 11 passages) et tiennent des inventaires et des listes de contrôles incomplets (AUD-DOC-49, 11 passages et `.claude/agent-memory/`) [EXISTANT — `/docs/audit/2026-12-05/README.md`, constats cités ; vérification du 05/12 dans `/docs/audit/2026-12-05/findings.md`].

La cause commune des preuves rompues est un trou du contrôle : `scripts/verifier-docs.mjs` ne vérifie les ancres de méthode que sous la forme `chemin.java#méthode` ; 19 des 22 citations `Classe#méthode` de la documentation vivante lui échappent (AUD-TST-37). L'audit ordonne AUD-TST-37 avant AUD-DOC-48, pour que les preuves repointées soient contrôlées [EXISTANT — `/docs/audit/2026-12-05/README.md`, dépendance « AUD-TST-37 bloque AUD-DOC-48 »].

## What Changes — Changements

- Faire résoudre par `scripts/verifier-docs.mjs` les ancres `Classe#méthode` et `paquet/Classe#méthode` vers les sources Java d'`argos-server`, en refusant une classe introuvable, une classe homonyme non qualifiée (deux `CorrelationTest`, `chain` et `observabilite`) et une méthode absente, avec les cas refusés dans `scripts/verifier-docs.test.mjs` [PROPOSITION — action d'AUD-TST-37].
- Repointer chaque preuve citée par AUD-DOC-48 vers le test qui existe, sous la forme contrôlée, ou écrire « preuve manquante » ; ajouter la ligne EXP-18 à la matrice de `exploitation-plateforme` [PROPOSITION — action d'AUD-DOC-48].
- Réécrire toutes les preuves de test Java citées par les matrices de traçabilité et les colonnes de preuve des fiches de `docs/specifications/` sous la seule forme `paquet/Classe#méthode`, contrôlée par `scripts/verifier-docs.mjs` (règle D1), à la place des formes `Classe.méthode…`, `Classe : méthode, méthode` et `Classe#méthode` non qualifiée [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1].
- Fermer Q-ABO-2 (« une équipe est un espace ») et Q-INV-3 (« l'inventaire précédent reste en vigueur après un import refusé ») dans leurs fiches [DÉCISION — décision du porteur du projet, 2026-12-05, Q-2, Q-3].
- Mettre les passages d'AUD-DOC-44 et d'AUD-DOC-07 à l'état du HEAD et fermer les questions tranchées, en citant ce qui les tranche [PROPOSITION — actions d'AUD-DOC-44 et d'AUD-DOC-07].
- Corriger les passages d'AUD-DOC-47 qui décrivent un comportement abandonné, sauf la mention IA par MCP (`/docs/specifications/passerelle-ia.md:120`, changement `mentionner-ia-dans-mcp`) [PROPOSITION — action d'AUD-DOC-47].
- Compléter les inventaires et listes de contrôles d'AUD-DOC-49, ou les remplacer par un renvoi à la source qui fait foi ; décrire `.claude/agent-memory/` dans `.claude/README.md` [PROPOSITION — action d'AUD-DOC-49].
- Aucun comportement du système ne change (**BREAKING** : aucun). Aucune migration Flyway, aucun ADR.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

Aucune — fiches, documentation et outillage de contrôle documentaire, sans comportement contractuel (`skip_specs: true` dans `.openspec.yaml`).

## Périmètre

### Inclus

- `scripts/verifier-docs.mjs`, `scripts/verifier-docs.test.mjs` (ancres de méthode).
- Fiches `/docs/specifications/abonnements-veille.md`, `activite-projets.md`, `alertes-digests.md`, `comptes-acces.md`, `correlation-impact.md`, `exploitation-plateforme.md`, `inventaire-sbom.md`, `notifications-poste.md`, `passerelle-ia.md` (hors `:120`), `performance-api-mcp.md`, `profils-veille.md`, `radar-standards.md`, `recherche-veille.md`, `serveur-mcp.md`, `veille-reglementaire.md`, `veille-rss-web.md`, registre `/docs/specifications/README.md`, `/docs/specifications/guide-openspec-detailed-uml.md` ; pour la seule réécriture des preuves (Q-1), aussi `affichage-personnalise.md`, `collecte-avis-securite.md` et `profil-artiste.md`.
- `/docs/architecture/arc42/02-contraintes.md`, `03-contexte-perimetre.md` (et les vues qui reprennent l'inventaire des interfaces), `08-concepts-transverses.md` (§8.11 et `:371`), `/docs/architecture/diagrams/d-12-frontieres-confiance.md:20`, `/docs/architecture/diagrams/README.md`, `/docs/architecture/adr/0033-session-oidc-ihm-memoire-bouclage.md` (note datée), `/docs/deploiement/synology-et-pc.md:421`, `README.md:87`, `.claude/commands/verifier.md`, `.claude/README.md`.

### Exclu

- La mention IA par MCP (`passerelle-ia.md:120`, IAG-05-S1 via MCP) : changement `mentionner-ia-dans-mcp`.
- Les passages de sécurité et d'exploitation des mêmes fiches (`alertes-digests.md:51`, `:85` ; `abonnements-veille.md:24`, `:63`, `:98`, `:189` ; `exploitation-plateforme.md:43-44`, `:122` ; `correlation-impact.md:247` ; `serveur-mcp.md:125`) : changement `corriger-documentation-securite-exploitation`.
- Les passages d'arc42 §5, §6, §7, §9, §12 et les notes d'ADR d'AUD-DOC-45 et AUD-DOC-46 : changement `corriger-documentation-architecture-adr`.
- Un contrôle des formes `Classe.méthode…` et `Classe : méthode, méthode` : elles sont réécrites sous la forme contrôlée, pas contrôlées [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1].
- Les documents des changements actifs (AUD-DOC-50, AUD-DOC-52).

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Lecteur des fiches et du registre | lit un état de livraison et des preuves qui existent | [PROPOSITION] |
| Développeur, agent de codage | écrit la règle et ses tests, repointe les preuves, corrige les fiches | [PROPOSITION] |
| Intégration continue | exécute `node --test scripts/*.test.mjs` et `node scripts/verifier-docs.mjs --rendu` | [EXISTANT] — `.github/workflows/integration-continue.yml` |
| Porteur du projet | a tranché Q-1 à Q-3 le 2026-12-05 | [DÉCISION — décision du porteur du projet, 2026-12-05] |

## Sources et preuves

Lignes du HEAD 8ec6271 ; aucun fichier cité n'a changé depuis 5be2c83. Le détail passage par passage est dans `tasks.md`.

| Élément | Statut | Source |
|---|---|---|
| Seules les ancres `chemin.java#méthode` sont contrôlées | [EXISTANT] | `scripts/verifier-docs.mjs:203-215` (`chemin?.endsWith('.java')`), `:230-237` ; tests `scripts/verifier-docs.test.mjs:81`, `:105` |
| Classes de test homonymes | [EXISTANT] | `argos-server/src/test/java/io/argos/chain/CorrelationTest.java`, `argos-server/src/test/java/io/argos/observabilite/CorrelationTest.java` (relevé de l'audit) |
| Citations `Classe#méthode` hors audits et archives | [EXISTANT] | décompte de l'audit : 22, dont 3 contrôlées, aucune rompue ; `git grep -E "\`[A-Za-z/]*[A-Z][A-Za-z0-9]*Test#"` au HEAD : 18 citations de classes `…Test` |
| Preuves déplacées ou supprimées | [EXISTANT] | `alerting/ResumesPeriodiquesTest.java:47` ; `scm/RepositoryActivityTest.java:369`, `:405` ; `projectintel/ActiviteProjetsTest.java:334` ; `catalog/standard/SaisieStandardTest.java` ; `ingestion/web/RecuperateurWebTest.java:149` ; `signal/web/DeduplicationTest.java:23` ; `inventory/ParseursInventaireTest.java:145` ; `inventory/CheminsEchecInventaireTest.java:79` ; `chain/VeilleWebTest.java:127`, `:354` ; `e2e/tests/veille.spec.ts:96`, `:148-149` ; `e2e/tests/connexion.spec.ts`, `e2e/desktop/connexion.spec.ts` |
| Preuves d'EXP-18 « à exécuter » | [EXISTANT] | `openspec/changes/archive/2026-12-02-fiabiliser-amorcage-osv/tasks.md:39-41` |
| Tâche 3.3 cochée (stratégies de `developpeur` branchées et testées) | [EXISTANT] | `openspec/changes/archive/2026-11-19-personnaliser-profils-et-affichage/tasks.md:34`, `:88` |
| Rapprochement réglementaire implémenté ; `domaine-metier-nor` cité par le seul manifeste | [EXISTANT] | `argos-server/src/main/java/io/argos/regintel/Qualification.java:15-44` ; `catalog/profils/expert-metier.json:15` ; aucune occurrence de `domaine-metier-nor` dans `argos-server/src/main/java` |
| Mémoire de l'agent archgate versionnée | [EXISTANT] | `git ls-files .claude/agent-memory` : neuf fichiers sous `archgate-developer/` |

## Écarts constatés

- **Lignes de l'audit décalées** (vérification du 05/12) : `abonnements-veille.md:110` ; `passerelle-ia.md:23` (ex-22) ; `profils-veille.md:83`, `:265` (ex-82, ex-253) et nouvelle occurrence `:40` ; `veille-rss-web.md:143`, `:145` (ex-132, ex-134), `:159`, `:161`, `:165` (ex-148, -150, -153) ; `arc42/08:371` (ex-366), `:383` et `:390` (ex-378, ex-385) ; `/docs/specifications/README.md:61` (ex-58) ; `synology-et-pc.md:421` (ex-420). DOC-07 : `profils-veille.md:58` contre `:83`.
- **Preuves de l'audit à préciser** : la méthode de `RecuperateurWebTest` qui prouve le refus d'une adresse privée est `adressePriveeRefuseeSansAucuneRequete` (`:149`), pas aux lignes `:133`, `:142` citées ; `pin05S1QuotaEpuiseCollecteReporteeEtAgeAffiche` est bien dans `ActiviteProjetsTest` (`projectintel/ActiviteProjetsTest.java:334`) — seule `contratGithubLectureSeuleSansRedirectionNiJeton` est dans `scm/RepositoryActivityTest` (`:369`, avec `contratGitlab` `:405`) ; la tâche 2.2 vérifie chaque méthode citée par la ligne avant de la repointer.
- **Nuances « à confirmer » de l'audit** : `veille-reglementaire.md:112-147` (DF-REG-2) est borné à REG-08 et REG-09 ; le refus REG-10 y manque peut-être par choix de portée (tâche 4.4).
- **Contrôle d'AUD-DOC-49 déjà corrigé en partie** : le tableau du guide décrit désormais RI-7 à RI-13 ; restent les identifiants d'exigences cités, les matrices de traçabilité, les types Mermaid et l'interdiction de PlantUML.

## Impact

- **Composants** (arc42 §5) : aucun composant du système ; outillage de contrôle documentaire (`scripts/verifier-docs.mjs`).
- **Contrats d'interface** : aucun ; la ligne de commande du contrôle est inchangée, de nouvelles lignes `ERREUR` peuvent apparaître.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : aucune.
- **Exploitation et observabilité** : l'étape `verifier-docs` de la CI échoue sur trois nouveaux motifs (classe introuvable, classe homonyme non qualifiée, méthode absente).
- **Documentation durable à mettre à jour** : voir « Inclus » ; description du contrôle dans `/docs/specifications/guide-openspec-detailed-uml.md` et en arc42 §8.11.
- **ADR** : ADR-0033 reçoit une note datée ; aucun nouvel ADR.
- **Dépendances entre changements** : les deux changements `corriger-documentation-*` touchent d'autres lignes des mêmes fichiers (fiches, arc42 §8) ; appliquer sur des branches rebasées. La mention IA par MCP de `passerelle-ia.md` attend `mentionner-ia-dans-mcp` (AUD-QUA-39).

## Conception requise

allégée — une règle de contrôle locale (résolution d'une classe Java par son nom) à fixer, puis des corrections de texte d'après des faits versionnés.

## Questions ouvertes

Aucune : Q-1 à Q-3 sont tranchées par le porteur du projet le 2026-12-05.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Faut-il étendre le contrôle aux formes `Classe.méthode…` et `Classe : méthode, méthode` encore employées par les matrices des fiches, ou les réécrire toutes sous la forme `paquet/Classe#méthode` au fil des corrections ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05, Q-1] : toutes les matrices sont réécrites sous la seule forme `paquet/Classe#méthode`, contrôlée par `verifier-docs`, dans ce changement (tâche 2.4) | porteur du projet |
| Q-2 | Q-ABO-2 (« une équipe correspond-elle à un espace ? ») : le code et la fiche disent qu'une équipe est un espace (`abonnements-veille.md:174`, ADR-0016) ; le porteur confirme-t-il cette réponse pour fermer la question ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05, Q-2] : Q-ABO-2 est fermée, une équipe est un espace (tâche 3.1) | porteur du projet |
| Q-3 | Q-INV-3 (inventaire précédent après un import refusé) : la spec de référence semble trancher pour les cas couverts (`/openspec/specs/inventaire-sbom/spec.md:273`, `:278`, `:331`) ; le porteur confirme-t-il la fermeture ? | tranchée [DÉCISION — décision du porteur du projet, 2026-12-05, Q-3] : Q-INV-3 est fermée, l'inventaire précédent reste en vigueur après un import refusé (tâche 3.1) | porteur du projet |
