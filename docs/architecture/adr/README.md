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

## Index

Le numéro 0043 est réservé à l'ADR sur l'inscription en libre-service, en cours de rédaction dans le worktree local `inscription-premiere-connexion.local`, en fichier non suivi par Git : aucun commit ni aucune branche ne le porte [EXISTANT, vérifié par `git ls-tree` et `git log --all` le 2026-12-08].

Les numéros 0053 à 0063 sont réservés au registre consolidé du changement `consolider-registre-adr` : 0053 à 0062 pour les dix ADR de synthèse et 0063 pour l'ADR du registre.

### Baseline initiale

- [ADR-0001 — Monolithe modulaire](0001-monolithe-modulaire.md) — **Accepté**
- [ADR-0002 — PostgreSQL comme stockage principal](0002-postgresql-stockage-principal.md) — **Accepté v2.4**
- [ADR-0003 — Modèle canonique d’événements](0003-modele-canonique-evenements.md) — **Accepté**
- [ADR-0008 — IAM OIDC](0008-iam-oidc.md) — **Accepté** pour le principe (OIDC, autorisation fine dans ARGOS) ; le choix de l’IdP relève d’ADR-0027
- [ADR-0009 — PolyForm Internal Use License 1.0.0](0009-licence-polyform-internal-use.md) — **Accepté**

### Compléments issus du dossier d’architecture v2.3

- [ADR-0010 — Sources de vulnérabilités](0010-sources-vulnerabilites.md) — **Accepté**
- [ADR-0011 — SBOM CycloneDX](0011-sbom-cyclonedx.md) — **Accepté**
- [ADR-0013 — Corrélation déterministe](0013-correlation-deterministe.md) — **Accepté**
- [ADR-0014 — MCP lecture seule / Streamable HTTP](0014-mcp-readonly-streamable-http.md) — **Accepté**
- [ADR-0015 — PostgreSQL FTS / pgvector différé](0015-postgresql-fts-pgvector.md) — **Accepté**
- [ADR-0016 — Workspaces RBAC + RLS](0016-workspace-rbac-rls.md) — **Accepté**

### Décisions v2.4

- [ADR-0019 — Java 17+ / Quarkus / Vue.js 3 / PostgreSQL](0019-stack-java17-quarkus-vue3-postgresql.md) — **Accepté**

### Gouvernance documentaire


### Licence

- [ADR-0021 — Préserver la possibilité d'une double licence](0021-double-licence.md) — **Accepté** ; complète ADR-0009

### Clients

- [ADR-0022 — Client desktop Electron réutilisant l'IHM Vue.js 3](0022-client-desktop-electron.md) — **Accepté** ; décision 3 remplacée par ADR-0047 pour le client desktop ; point 6 précisé par ADR-0033 (`safeStorage` non mis en œuvre)
- [ADR-0042 — Distribuer le client desktop par GitHub Releases, mis à jour par electron-updater, sans certificat payant](0042-distribution-et-mise-a-jour-du-client-desktop.md) — **Accepté** ; précise ADR-0022 ; décisions 2 et 3 remplacées par ADR-0048
- [ADR-0047 — Résoudre à l'exécution l'adresse du serveur et l'émetteur du client desktop](0047-adresses-du-client-desktop-resolues-a-l-execution.md) — **Accepté** ; remplace ADR-0022 décision 3 pour l'IHM du desktop
- [ADR-0048 — Annoncer les nouvelles versions du client desktop sans les télécharger ni les installer](0048-annonce-des-versions-du-client-desktop.md) — **Accepté** ; remplace les décisions 2 et 3 d'ADR-0042

### Personnalisation

- [ADR-0023 — Mises en page sélectionnables par utilisateur](0023-mises-en-page-selectionnables.md) — **Accepté**
- [ADR-0024 — Profils de veille extensibles et cumulables](0024-profils-de-veille-extensibles.md) — **Accepté** ; point 2 remplacé en partie par ADR-0051 (affichage d'un profil à la fois)
- [ADR-0044 — Sujets à suivre depuis un catalogue tenu par l'exploitant](0044-catalogue-de-sujets-suivables.md) — Accepté ; précise ADR-0024
- [ADR-0046 — Profil emploi : indicateurs officiels du marché du travail, suivis en toute discrétion](0046-profil-emploi-et-indicateurs-officiels.md) — Accepté ; précise ADR-0024 et ADR-0044
- [ADR-0051 — Cumuler les profils de veille actifs, en afficher un à la fois](0051-un-profil-de-veille-affiche-a-la-fois.md) — Accepté ; remplace en partie le point 2 d'ADR-0024
- [ADR-0052 — Servir les trois résumés par HEIMDALL, fournisseur local facultatif](0052-fournisseur-heimdall-pour-les-resumes.md) — Proposé ; précise ADR-0029

### Positionnement

- [ADR-0025 — Produit ouvert à tous les publics, porté à titre personnel](0025-produit-ouvert-projet-personnel.md) — **Accepté** ; ADR-0008 complété par ADR-0027, ADR-0017 remplacé par ADR-0026 pour la cible VM ; ADR-0009 à revoir
- [ADR-0026 — Hébergement sur le serveur Synology du porteur](0026-hebergement-synology.md) — **Accepté** ; remplace ADR-0017 pour la VM interne

### Identité

- [ADR-0027 — Keycloak auto-hébergé comme fournisseur d'identité](0027-keycloak-idp-auto-heberge.md) — **Accepté** ; complète ADR-0008
- [ADR-0033 — Session OIDC de l'IHM en mémoire, desktop connecté par l'interface de bouclage](0033-session-oidc-ihm-memoire-bouclage.md) — **Accepté** ; complète ADR-0027, précise ADR-0022 point 6
- [ADR-0038 — Configuration de l'IHM lue à l'exécution dans la réponse publique du serveur](0038-configuration-ihm-a-l-execution.md) — **Accepté** ; complète ADR-0033

### Collecte

- [ADR-0028 — Collecteur RSS/Atom et pages surveillées intégré au serveur](0028-collecteur-veille-web-integre.md) — **Accepté** ; remplace ADR-0006 pour la veille RSS/Atom et web

### Intelligence artificielle

- [ADR-0029 — Passerelle IA servie par un modèle local Ollama](0029-passerelle-ia-ollama-local.md) — **Accepté** ; remplace ADR-0004

### Veille réglementaire

- [ADR-0030 — Veille réglementaire validée par l'expert métier, domaines par espace et données ouvertes JORF](0030-veille-reglementaire-expert-metier.md) — **Accepté** ; remplace ADR-0018

### Exploitation du serveur

- [ADR-0031 — Planifier les traitements périodiques avec quarkus-scheduler dans le serveur](0031-planification-quarkus-scheduler.md) — **Accepté**
- [ADR-0032 — Versionner le schéma PostgreSQL par des migrations SQL Flyway appliquées au démarrage](0032-migrations-flyway.md) — **Accepté**
- [ADR-0035 — Comptes et isolation des bases de la plateforme](0035-comptes-et-isolation-des-bases.md) — **Accepté** ; précise ADR-0016, ADR-0026 et ADR-0027

### Noyau du serveur

- [ADR-0037 — Porter les mécanismes techniques partagés par un noyau commun du serveur](0037-noyau-commun-du-serveur.md) — **Accepté** ; précise ADR-0001 et ADR-0016
- [ADR-0039 — Exécuter hors requête les traitements longs, propager les événements selon trois styles et encadrer les appels sortants](0039-traitements-de-fond-evenements-et-appels-sortants.md) — **Accepté** ; précise ADR-0031 et ADR-0037
- [ADR-0040 — Paginer les listes de l'API au format unique `page`, `size`, `{items, page, size, total}`](0040-pagination-des-listes-de-l-api.md) — **Accepté** ; précise arc42 §8.10
- [ADR-0041 — Conserver les données journalisées pour une durée bornée par des règles déclarées par module](0041-conservation-des-donnees-journalisees.md) — **Accepté** ; précise ADR-0031 et ADR-0037 ; 4ᵉ puce de la décision remplacée par ADR-0049
- [ADR-0049 — Isoler chaque règle de purge de conservation, erreur imprévue comprise](0049-isolement-des-regles-de-purge.md) — **Accepté** ; remplace la 4ᵉ puce de la décision d'ADR-0041 ; précise ADR-0039

### Outillage de développement


## Archives

Les ADR de [`archive/`](archive/) sont conservés pour l'historique : Archgate ne les lit plus. Ils sont remplacés, rejetés, ou reclassés dans la documentation vivante (arc42, règles de documentation, spécifications).

- [ADR-0004 — AI Gateway Claude](archive/0004-ai-gateway-claude.md) — **Remplacé par ADR-0029**
- [ADR-0005 — Mermaid pour les diagrammes](archive/0005-mermaid-diagrammes.md) — **Accepté**
- [ADR-0006 — Collecteurs séparés](archive/0006-collecteurs-separes.md) — **Remplacé par ADR-0028 pour la veille RSS/Atom et web** ; reste de la portée inchangé
- [ADR-0007 — n8n périphérique](archive/0007-n8n-peripherique.md) — **Rejeté** ; aucune dépendance à n8n dans le code livré (décision du porteur, 2026-12-19)
- [ADR-0012 — Dependency-Track optionnel](archive/0012-dependency-track-optionnel.md) — **Rejeté** ; aucune dépendance à Dependency-Track dans le code livré (décision du porteur, 2026-12-19)
- [ADR-0017 — POC local Docker puis VM interne](archive/0017-deploiement-vm-conteneurs.md) — **Remplacé** pour la cible VM interne par ADR-0026 ; POC local toujours valable
- [ADR-0018 — Veille réglementaire et validation MKP](archive/0018-veille-reglementaire-mkp.md) — **Remplacé par ADR-0030**
- [ADR-0020 — Spécifier les exigences avec OpenSpec et le schéma `detailed-uml`](archive/0020-specifications-openspec-detailed-uml.md) — **Accepté**
- [ADR-0034 — Vérifier chaque changement par GitHub Actions et suivre les dépendances avec Renovate](archive/0034-integration-continue-github-actions-renovate.md) — **Accepté**
- [ADR-0036 — Pile d'observabilité du serveur](archive/0036-pile-observabilite-serveur.md) — **Accepté**
- [ADR-0045 — Entités culturelles suivies par leur identifiant dans une source ouverte](archive/0045-entites-suivies-par-identifiant-externe.md) — Accepté ; précise ADR-0044
- [ADR-0050 — Collecter les sources éditoriales des sujets comme sources web du catalogue](archive/0050-sources-editoriales-des-sujets.md) — Accepté ; précise ADR-0028 et ADR-0044

Utiliser [`gabarit/template.md`](gabarit/template.md) (niveau Standard) pour toute nouvelle décision ; [`gabarit/adr-light.md`](gabarit/adr-light.md) et [`gabarit/adr-extended.md`](gabarit/adr-extended.md) couvrent les décisions simples et les décisions difficiles à inverser. Le choix du niveau est décrit dans le skill `adr-policy` (`templates/adr.md`).

## Outillage Archgate

Les agents Archgate (développeur, relecteur) et la CLI `archgate` lisent ce dossier : `.archgate/config.json` le désigne (`paths.adrs`) ; `.archgate/adrs/` ne contient qu'un README, car la CLI repère le projet à ce dossier. Chaque ADR commence par un en-tête YAML, que la CLI exige :

```yaml
---
id: ADR-0042
title: "Titre de la décision, sans le numéro"
domain: architecture
rules: false
---
```

- `id` et `title` reprennent le numéro et le titre de la ligne `# ADR-NNNN — …` ;
- `domain: architecture` pour les ADR existants ; `.archgate/config.json` déclare aussi le domaine `security` (préfixe `SEC`) ;
- `rules: false` tant qu'aucun fichier `.rules.ts` ne vérifie la décision.

Le statut reste porté par la ligne **Statut** du document ; l'en-tête ne le reprend pas. `archgate adr list` liste tous les ADR du dossier ; `archgate check` signale `README.md` comme non analysé, ce qui est attendu ; le sous-dossier `gabarit/` n'est pas lu.
