# Architecture Decision Records

Les ADR enregistrent les décisions architecturales importantes d’ARGOS.

## Statuts

- **Proposé** : décision préparée mais pas encore validée ;
- **Accepté** : décision validée et applicable ;
- **Déprécié** : encore présent pour historique mais déconseillé ;
- **Remplacé** : supplanté par un nouvel ADR ;
- **Rejeté** : option analysée puis abandonnée.

## Règles

1. Ne jamais supprimer ni renuméroter un ADR accepté ou déjà versionné.
2. En cas de changement, créer un nouvel ADR et référencer celui qu’il remplace.
3. Un ADR doit contenir contexte, critères, options, décision, conséquences et validation.
4. Les preuves dans le code, les tests et les mesures du POC doivent être ajoutées lorsqu’elles existent.
5. Le fichier `../arc42/09-decisions.md` doit rester synchronisé avec cet index.
6. Une décision du dossier de proposition qui n’a pas encore d’ADR reste une **décision proposée**, jamais un fait implémenté.
7. Un ADR appliqué passe en Accepté, ou son écart est consigné, à la fusion du changement qui l'applique ([DÉCISION] du porteur du projet, 2026-11-29).

## Quand écrire un ADR

Un ADR mémorise une **décision d'architecture durable, encore en vigueur, coûteuse à inverser**, dont les raisons se perdraient sans lui. Il répond aux trois questions, sinon ce n'est pas un ADR :

1. **Décision** : quel choix entre plusieurs options réelles est fixé ? Un constat, une mesure, un plan ou un état d'avancement n'est pas une décision.
2. **Portée et durée** : contraint-il durablement plusieurs modules, une surface publique (API REST, MCP, contrat IPC), un format persisté, un modèle d'isolation ou de sécurité, la pile technique ou la livraison ?
3. **Coût du retour arrière** : l'inverser casserait-il des données, des contrats, des garanties de sécurité ou une part importante du code ?

| Ce n'est pas un ADR | Où l'écrire |
|---|---|
| exigence et scénarios d'un comportement | `openspec/specs/` par un changement OpenSpec |
| plan, backlog, ordre de travail | un changement OpenSpec ou l'issue |
| état d'un jalon, mesure datée, audit | `docs/audit/` |
| description d'un mécanisme, mode d'emploi | `docs/architecture/arc42/`, `docs/specifications/` ou `docs/deploiement/` |
| convention locale, nommage, style | `.claude/rules/` ou une règle de contrôle |
| correctif, fonctionnalité, classe | le commit et la PR |

Une proposition qu'aucun changement OpenSpec ne porte ne reste pas indéfiniment au registre : elle est archivée `Rejeté`. Un ADR amendé ne coexiste pas avec son amendement : si l'amendement couvre toute la décision, l'ancien passe `Remplacé` ; s'il n'en couvre qu'une partie, un ADR consolidé remplace les deux.

## Format

Chaque ADR suit le format et la convention Archgate ([GEN-0063](GEN-0063-tenir-le-registre-d-adr-au-format-archgate.md)) : fichier `{PRÉFIXE}-{NNNN}-{slug}.md`, en-tête YAML en ligne 1 (`id: {PRÉFIXE}-{NNNN}` : préfixe du domaine `ARCH`, `BE`, `DATA`, `GEN` ou `SEC`, numéro unique jamais renuméroté), titre `#` égal au `title`, sections `Context`, `Decision`, `Do's and Don'ts`, `Consequences`, `Compliance and Enforcement`, `References`. Un ADR actif dont la contrainte se vérifie par lecture de fichiers porte une règle compagnon `{ID}-{slug}.rules.ts`.

## Index

Le numéro 0043 est réservé à l'ADR sur l'inscription en libre-service, en cours de rédaction dans le worktree local `inscription-premiere-connexion.local`, en fichier non suivi par Git : aucun commit ni aucune branche ne le porte [EXISTANT, vérifié par `git ls-tree` et `git log --all` le 2026-12-08].

## ADR actifs

### Architecture

- [ARCH-0023 — Séparer le contenu de la mise en page et laisser chaque utilisateur choisir la sienne](ARCH-0023-mises-en-page-selectionnables.md) — **Accepté**
- [ARCH-0046 — Profil emploi : indicateurs officiels du marché du travail, suivis en toute discrétion](ARCH-0046-profil-emploi-et-indicateurs-officiels.md) — **Accepté**
- [ARCH-0053 — Serveur : monolithe modulaire, noyau commun, traitements de fond et planification](ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md) — **Accepté** ; remplace ADR-0001, ADR-0031, ADR-0037, ADR-0039
- [ARCH-0059 — Surfaces exposées : API paginée au format unique, MCP en lecture seule](ARCH-0059-surfaces-exposees-api-paginee-et-mcp-lecture-seule.md) — **Accepté** ; remplace ADR-0014, ADR-0040
- [ARCH-0060 — Profils de veille cumulables, un seul affiché, catalogue de sujets](ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md) — **Accepté** ; remplace ADR-0024, ADR-0044, ADR-0051
- [ARCH-0061 — Client desktop Electron : emballage de l'IHM, adresses à l'exécution, distribution sans signature, annonce des versions](ARCH-0061-client-desktop-electron.md) — **Accepté** ; remplace ADR-0022, ADR-0042, ADR-0047, ADR-0048

### Backend

- [BE-0028 — Collecter les flux RSS/Atom et les pages surveillées dans le serveur Argos](BE-0028-collecteur-veille-web-integre.md) — **Accepté** ; remplace ADR-0006 pour la veille RSS/Atom et web
- [BE-0029 — Servir la passerelle IA par un modèle local Ollama](BE-0029-passerelle-ia-ollama-local.md) — **Accepté** ; remplace ADR-0004
- [BE-0030 — Veille réglementaire validée par l'expert métier, domaines propres à chaque espace et données ouvertes JORF](BE-0030-veille-reglementaire-expert-metier.md) — **Accepté** ; remplace ADR-0018
- [BE-0052 — Servir les trois résumés par HEIMDALL, fournisseur local facultatif](BE-0052-fournisseur-heimdall-pour-les-resumes.md) — **Proposé**
- [BE-0058 — Veille des vulnérabilités : modèle canonique, OSV, SBOM CycloneDX, corrélation déterministe](BE-0058-veille-des-vulnerabilites-modele-osv-sbom-correlation.md) — **Accepté** ; remplace ADR-0003, ADR-0010, ADR-0011, ADR-0013

### Données

- [DATA-0054 — PostgreSQL : stockage principal, recherche plein texte, migrations Flyway](DATA-0054-postgresql-stockage-recherche-et-migrations.md) — **Accepté** ; remplace ADR-0002, ADR-0015, ADR-0032
- [DATA-0056 — Conservation des données journalisées et purge isolée par règle](DATA-0056-conservation-et-purge-des-donnees-journalisees.md) — **Accepté** ; remplace ADR-0041, ADR-0049

### Général

- [GEN-0019 — Retenir Java 17+, Quarkus, Vue.js 3 et PostgreSQL](GEN-0019-stack-java17-quarkus-vue3-postgresql.md) — **Accepté**
- [GEN-0026 — Héberger Argos sur le serveur Synology du porteur avant toute offre en ligne](GEN-0026-hebergement-synology.md) — **Accepté** ; remplace ADR-0017, pour la cible d'hébergement (VM interne de Ciril)
- [GEN-0062 — Produit ouvert, licence PolyForm et titularité](GEN-0062-produit-ouvert-licence-et-titularite.md) — **Accepté** ; remplace ADR-0009, ADR-0021, ADR-0025
- [GEN-0063 — Tenir le registre d'ADR au format Archgate, un identifiant par domaine](GEN-0063-tenir-le-registre-d-adr-au-format-archgate.md) — **Accepté**

### Sécurité

- [SEC-0055 — Isolation des données : rôles applicatifs, RBAC et RLS, comptes et bases](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md) — **Accepté** ; remplace ADR-0016, ADR-0035
- [SEC-0057 — Authentification OIDC par Keycloak, session de l'IHM en mémoire, configuration lue à l'exécution](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md) — **Accepté** ; remplace ADR-0008, ADR-0027, ADR-0033, ADR-0038

## Archives

Les ADR de [`archive/`](archive/) sont conservés pour l'historique : Archgate ne les lit plus. Ils sont remplacés, rejetés, ou reclassés dans la documentation vivante (arc42, règles de documentation, spécifications).

- [ADR-0001 — Adopter un monolithe modulaire pour la première version](archive/0001-monolithe-modulaire.md) — **Remplacé** par ARCH-0053
- [ADR-0002 — Utiliser PostgreSQL comme stockage principal](archive/0002-postgresql-stockage-principal.md) — **Remplacé** par DATA-0054
- [ADR-0003 — Introduire un modèle canonique d’événements](archive/0003-modele-canonique-evenements.md) — **Remplacé** par BE-0058
- [ADR-0004 — Encapsuler Claude derrière un AI Gateway](archive/0004-ai-gateway-claude.md) — **Remplacé** par BE-0029
- [ADR-0005 — Utiliser Mermaid comme source des diagrammes d’architecture](archive/0005-mermaid-diagrammes.md) — **Accepté**
- [ADR-0006 — Maintenir FreshRSS et changedetection.io comme systèmes séparés](archive/0006-collecteurs-separes.md) — **Remplacé** par BE-0028 pour la veille RSS/Atom et web ; reste de la portée inchangé
- [ADR-0007 — Limiter n8n aux automatisations périphériques](archive/0007-n8n-peripherique.md) — **Rejeté** (décision du porteur du projet, 2026-12-19 : proposition qu'aucun changement OpenSpec ne porte)
- [ADR-0008 — Utiliser l’IdP d’entreprise via OIDC en première intention](archive/0008-iam-oidc.md) — **Remplacé** par SEC-0057
- [ADR-0009 — Utiliser PolyForm Internal Use License 1.0.0](archive/0009-licence-polyform-internal-use.md) — **Remplacé** par GEN-0062
- [ADR-0010 — Utiliser OSV comme source principale de vulnérabilités](archive/0010-sources-vulnerabilites.md) — **Remplacé** par BE-0058
- [ADR-0011 — Utiliser CycloneDX comme inventaire SBOM de référence](archive/0011-sbom-cyclonedx.md) — **Remplacé** par BE-0058
- [ADR-0012 — Garder OWASP Dependency-Track optionnel au POC](archive/0012-dependency-track-optionnel.md) — **Rejeté** (décision du porteur du projet, 2026-12-19 : proposition qu'aucun changement OpenSpec ne porte)
- [ADR-0013 — Rendre la corrélation signal ↔ projet déterministe](archive/0013-correlation-deterministe.md) — **Remplacé** par BE-0058
- [ADR-0014 — Intégrer un serveur MCP en lecture seule via Streamable HTTP](archive/0014-mcp-readonly-streamable-http.md) — **Remplacé** par ARCH-0059
- [ADR-0015 — Utiliser PostgreSQL FTS au MVP et différer pgvector](archive/0015-postgresql-fts-pgvector.md) — **Remplacé** par DATA-0054
- [ADR-0016 — Cloisonner les workspaces avec RBAC et PostgreSQL RLS](archive/0016-workspace-rbac-rls.md) — **Remplacé** par SEC-0055
- [ADR-0017 — Démarrer le POC localement puis migrer sur VM interne](archive/0017-deploiement-vm-conteneurs.md) — **Remplacé** pour la cible d’hébergement (VM interne) ; POC local toujours valable
- [ADR-0018 — Intégrer la veille réglementaire avec validation MKP obligatoire](archive/0018-veille-reglementaire-mkp.md) — **Remplacé** par BE-0030
- [ADR-0020 — Spécifier les exigences avec OpenSpec et le schéma `detailed-uml`](archive/0020-specifications-openspec-detailed-uml.md) — **Accepté**
- [ADR-0021 — Préserver la possibilité d'une double licence](archive/0021-double-licence.md) — **Remplacé** par GEN-0062
- [ADR-0022 — Ajouter un client desktop Electron qui réutilise l'IHM Vue.js 3](archive/0022-client-desktop-electron.md) — **Remplacé** par ARCH-0061
- [ADR-0024 — Décrire chaque profil de veille comme un pack déclaratif, cumulable par utilisateur](archive/0024-profils-de-veille-extensibles.md) — **Remplacé** par ARCH-0060
- [ADR-0025 — Faire d'Argos un produit ouvert à tous les publics, porté à titre personnel](archive/0025-produit-ouvert-projet-personnel.md) — **Remplacé** par GEN-0062
- [ADR-0027 — Authentifier les utilisateurs avec un Keycloak auto-hébergé](archive/0027-keycloak-idp-auto-heberge.md) — **Remplacé** par SEC-0057
- [ADR-0031 — Planifier les traitements périodiques avec quarkus-scheduler dans le serveur](archive/0031-planification-quarkus-scheduler.md) — **Remplacé** par ARCH-0053
- [ADR-0032 — Versionner le schéma PostgreSQL par des migrations SQL Flyway appliquées au démarrage](archive/0032-migrations-flyway.md) — **Remplacé** par DATA-0054
- [ADR-0033 — Tenir la session OIDC de l'IHM en mémoire et connecter le desktop par l'interface de bouclage](archive/0033-session-oidc-ihm-memoire-bouclage.md) — **Remplacé** par SEC-0057
- [ADR-0034 — Vérifier chaque changement par GitHub Actions et suivre les dépendances avec Renovate](archive/0034-integration-continue-github-actions-renovate.md) — **Accepté**
- [ADR-0035 — Comptes et isolation des bases de la plateforme](archive/0035-comptes-et-isolation-des-bases.md) — **Remplacé** par SEC-0055
- [ADR-0036 — Pile d'observabilité du serveur](archive/0036-pile-observabilite-serveur.md) — **Accepté**
- [ADR-0037 — Porter les mécanismes techniques partagés par un noyau commun du serveur](archive/0037-noyau-commun-du-serveur.md) — **Remplacé** par ARCH-0053
- [ADR-0038 — Configuration de l'IHM lue à l'exécution dans la réponse publique du serveur](archive/0038-configuration-ihm-a-l-execution.md) — **Remplacé** par SEC-0057
- [ADR-0039 — Exécuter hors requête les traitements longs, propager les événements selon trois styles et encadrer les appels sortants](archive/0039-traitements-de-fond-evenements-et-appels-sortants.md) — **Remplacé** par ARCH-0053
- [ADR-0040 — Paginer les listes de l'API au format unique `page`, `size`, `{items, page, size, total}`](archive/0040-pagination-des-listes-de-l-api.md) — **Remplacé** par ARCH-0059
- [ADR-0041 — Conserver les données journalisées pour une durée bornée par des règles déclarées par module](archive/0041-conservation-des-donnees-journalisees.md) — **Remplacé** par DATA-0056
- [ADR-0042 — Distribuer le client desktop par GitHub Releases, mis à jour par electron-updater, sans certificat payant](archive/0042-distribution-et-mise-a-jour-du-client-desktop.md) — **Remplacé** par ARCH-0061
- [ADR-0044 — Proposer des sujets à suivre depuis un catalogue tenu par l'exploitant](archive/0044-catalogue-de-sujets-suivables.md) — **Remplacé** par ARCH-0060
- [ADR-0045 — Suivre des entités culturelles par leur identifiant dans une source ouverte](archive/0045-entites-suivies-par-identifiant-externe.md) — **Accepté**
- [ADR-0047 — Résoudre à l'exécution l'adresse du serveur et l'émetteur du client desktop](archive/0047-adresses-du-client-desktop-resolues-a-l-execution.md) — **Remplacé** par ARCH-0061
- [ADR-0048 — Annoncer les nouvelles versions du client desktop sans les télécharger ni les installer](archive/0048-annonce-des-versions-du-client-desktop.md) — **Remplacé** par ARCH-0061
- [ADR-0049 — Isoler chaque règle de purge de conservation, erreur imprévue comprise](archive/0049-isolement-des-regles-de-purge.md) — **Remplacé** par DATA-0056
- [ADR-0050 — Collecter les sources éditoriales des sujets comme sources web du catalogue](archive/0050-sources-editoriales-des-sujets.md) — **Accepté**
- [ADR-0051 — Cumuler les profils de veille actifs, en afficher un à la fois](archive/0051-un-profil-de-veille-affiche-a-la-fois.md) — **Remplacé** par ARCH-0060

Utiliser [`gabarit/template.md`](gabarit/template.md) (niveau Standard) pour toute nouvelle décision ; [`gabarit/adr-light.md`](gabarit/adr-light.md) et [`gabarit/adr-extended.md`](gabarit/adr-extended.md) couvrent les décisions simples et les décisions difficiles à inverser. Le choix du niveau est décrit dans le skill `adr-policy` (`templates/adr.md`).

## Outillage Archgate

Les agents Archgate (développeur, relecteur) et la CLI `archgate` lisent ce dossier : `.archgate/config.json` le désigne (`paths.adrs`) et déclare le domaine `security` (préfixe `SEC`) ; `.archgate/adrs/` ne contient qu'un README, car la CLI repère le projet à ce dossier. Chaque ADR commence par un en-tête YAML, que la CLI exige :

```yaml
---
id: SEC-0055
title: "Titre de la décision, sans l'identifiant"
domain: security
rules: false
---
```

- `id` est l'identifiant du nom de fichier ; `title` est le titre `#` du document ;
- `domain` : `architecture` (ARCH), `backend` (BE), `data` (DATA), `general` (GEN) ou `security` (SEC) ;
- `rules: true` quand un fichier `{ID}-{slug}.rules.ts` vérifie la décision, comme pour GEN-0063.

Le statut reste porté par la ligne **Statut** du document ; l'en-tête ne le reprend pas. `archgate adr list` liste tous les ADR actifs ; `archgate check` signale `README.md` comme non analysé, ce qui est attendu ; les sous-dossiers `archive/` et `gabarit/` ne sont pas lus.
