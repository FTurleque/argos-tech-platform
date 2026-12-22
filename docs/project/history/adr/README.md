# ADR historiques

Décisions sorties du registre actif : remplacées, rejetées, ou dont le contenu est tenu par une autre documentation. Le registre en vigueur est [`docs/architecture/adr/`](../../../architecture/adr/README.md).

Ces documents gardent leur numéro, leur format et leur texte d'origine ; un bandeau en tête dit ce qui les remplace. Archgate ne les lit pas ; `scripts/verifier-docs.mjs` contrôle leurs liens et compare leur statut à cet index. Un ADR qui quitte le registre arrive ici avec son bandeau et sa ligne d'index, dans le même commit.

## Remplacés

- [ADR-0001 — Adopter un monolithe modulaire pour la première version](0001-monolithe-modulaire.md) — **Remplacé** par ARCH-0053
- [ADR-0002 — Utiliser PostgreSQL comme stockage principal](0002-postgresql-stockage-principal.md) — **Remplacé** par DATA-0054
- [ADR-0003 — Introduire un modèle canonique d’événements](0003-modele-canonique-evenements.md) — **Remplacé** par BE-0058
- [ADR-0004 — Encapsuler Claude derrière un AI Gateway](0004-ai-gateway-claude.md) — **Remplacé** par BE-0029
- [ADR-0006 — Maintenir FreshRSS et changedetection.io comme systèmes séparés](0006-collecteurs-separes.md) — **Remplacé** par BE-0028 pour la veille RSS/Atom et web ; reste de la portée inchangé
- [ADR-0008 — Utiliser l’IdP d’entreprise via OIDC en première intention](0008-iam-oidc.md) — **Remplacé** par SEC-0057
- [ADR-0009 — Utiliser PolyForm Internal Use License 1.0.0](0009-licence-polyform-internal-use.md) — **Remplacé** par GEN-0062
- [ADR-0010 — Utiliser OSV comme source principale de vulnérabilités](0010-sources-vulnerabilites.md) — **Remplacé** par BE-0058
- [ADR-0011 — Utiliser CycloneDX comme inventaire SBOM de référence](0011-sbom-cyclonedx.md) — **Remplacé** par BE-0058
- [ADR-0013 — Rendre la corrélation signal ↔ projet déterministe](0013-correlation-deterministe.md) — **Remplacé** par BE-0058
- [ADR-0014 — Intégrer un serveur MCP en lecture seule via Streamable HTTP](0014-mcp-readonly-streamable-http.md) — **Remplacé** par ARCH-0059
- [ADR-0015 — Utiliser PostgreSQL FTS au MVP et différer pgvector](0015-postgresql-fts-pgvector.md) — **Remplacé** par DATA-0054
- [ADR-0016 — Cloisonner les workspaces avec RBAC et PostgreSQL RLS](0016-workspace-rbac-rls.md) — **Remplacé** par SEC-0055
- [ADR-0017 — Démarrer le POC localement puis migrer sur VM interne](0017-deploiement-vm-conteneurs.md) — **Remplacé** pour la cible d’hébergement (VM interne) ; POC local toujours valable
- [ADR-0018 — Intégrer la veille réglementaire avec validation MKP obligatoire](0018-veille-reglementaire-mkp.md) — **Remplacé** par BE-0030
- [ADR-0021 — Préserver la possibilité d'une double licence](0021-double-licence.md) — **Remplacé** par GEN-0062
- [ADR-0022 — Ajouter un client desktop Electron qui réutilise l'IHM Vue.js 3](0022-client-desktop-electron.md) — **Remplacé** par ARCH-0061
- [ADR-0024 — Décrire chaque profil de veille comme un pack déclaratif, cumulable par utilisateur](0024-profils-de-veille-extensibles.md) — **Remplacé** par ARCH-0060
- [ADR-0025 — Faire d'Argos un produit ouvert à tous les publics, porté à titre personnel](0025-produit-ouvert-projet-personnel.md) — **Remplacé** par GEN-0062
- [ADR-0027 — Authentifier les utilisateurs avec un Keycloak auto-hébergé](0027-keycloak-idp-auto-heberge.md) — **Remplacé** par SEC-0057
- [ADR-0031 — Planifier les traitements périodiques avec quarkus-scheduler dans le serveur](0031-planification-quarkus-scheduler.md) — **Remplacé** par ARCH-0053
- [ADR-0032 — Versionner le schéma PostgreSQL par des migrations SQL Flyway appliquées au démarrage](0032-migrations-flyway.md) — **Remplacé** par DATA-0054
- [ADR-0033 — Tenir la session OIDC de l'IHM en mémoire et connecter le desktop par l'interface de bouclage](0033-session-oidc-ihm-memoire-bouclage.md) — **Remplacé** par SEC-0057
- [ADR-0035 — Comptes et isolation des bases de la plateforme](0035-comptes-et-isolation-des-bases.md) — **Remplacé** par SEC-0055
- [ADR-0037 — Porter les mécanismes techniques partagés par un noyau commun du serveur](0037-noyau-commun-du-serveur.md) — **Remplacé** par ARCH-0053
- [ADR-0038 — Configuration de l'IHM lue à l'exécution dans la réponse publique du serveur](0038-configuration-ihm-a-l-execution.md) — **Remplacé** par SEC-0057
- [ADR-0039 — Exécuter hors requête les traitements longs, propager les événements selon trois styles et encadrer les appels sortants](0039-traitements-de-fond-evenements-et-appels-sortants.md) — **Remplacé** par ARCH-0053
- [ADR-0040 — Paginer les listes de l'API au format unique `page`, `size`, `{items, page, size, total}`](0040-pagination-des-listes-de-l-api.md) — **Remplacé** par ARCH-0059
- [ADR-0041 — Conserver les données journalisées pour une durée bornée par des règles déclarées par module](0041-conservation-des-donnees-journalisees.md) — **Remplacé** par DATA-0056
- [ADR-0042 — Distribuer le client desktop par GitHub Releases, mis à jour par electron-updater, sans certificat payant](0042-distribution-et-mise-a-jour-du-client-desktop.md) — **Remplacé** par ARCH-0061
- [ADR-0044 — Proposer des sujets à suivre depuis un catalogue tenu par l'exploitant](0044-catalogue-de-sujets-suivables.md) — **Remplacé** par ARCH-0060
- [ADR-0047 — Résoudre à l'exécution l'adresse du serveur et l'émetteur du client desktop](0047-adresses-du-client-desktop-resolues-a-l-execution.md) — **Remplacé** par ARCH-0061
- [ADR-0048 — Annoncer les nouvelles versions du client desktop sans les télécharger ni les installer](0048-annonce-des-versions-du-client-desktop.md) — **Remplacé** par ARCH-0061
- [ADR-0049 — Isoler chaque règle de purge de conservation, erreur imprévue comprise](0049-isolement-des-regles-de-purge.md) — **Remplacé** par DATA-0056
- [ADR-0051 — Cumuler les profils de veille actifs, en afficher un à la fois](0051-un-profil-de-veille-affiche-a-la-fois.md) — **Remplacé** par ARCH-0060

## Rejetés

- [ADR-0007 — Limiter n8n aux automatisations périphériques](0007-n8n-peripherique.md) — **Rejeté** (décision du porteur du projet, 2026-12-19 : proposition qu'aucun changement OpenSpec ne porte)
- [ADR-0012 — Garder OWASP Dependency-Track optionnel au POC](0012-dependency-track-optionnel.md) — **Rejeté** (décision du porteur du projet, 2026-12-19 : proposition qu'aucun changement OpenSpec ne porte)

## Acceptés, tenus par une autre documentation

- [ADR-0005 — Utiliser Mermaid comme source des diagrammes d’architecture](0005-mermaid-diagrammes.md) — **Accepté** ; contenu tenu par convention de diagrammes, `.claude/rules/documentation.md`
- [ADR-0020 — Spécifier les exigences avec OpenSpec et le schéma `detailed-uml`](0020-specifications-openspec-detailed-uml.md) — **Accepté** ; contenu tenu par méthode de spécification, `openspec/config.yaml` et [registre des spécifications](../../../specifications/README.md)
- [ADR-0034 — Vérifier chaque changement par GitHub Actions et suivre les dépendances avec Renovate](0034-integration-continue-github-actions-renovate.md) — **Accepté** ; contenu tenu par [arc42 §8.11](../../../architecture/arc42/08-concepts-transverses.md#intégration-continue)
- [ADR-0036 — Pile d'observabilité du serveur](0036-pile-observabilite-serveur.md) — **Accepté** ; contenu tenu par [arc42 §8.6](../../../architecture/arc42/08-concepts-transverses.md#86-observabilité)
- [ADR-0045 — Suivre des entités culturelles par leur identifiant dans une source ouverte](0045-entites-suivies-par-identifiant-externe.md) — **Accepté** ; contenu tenu par spécification [`entites-suivies`](../../../../openspec/specs/entites-suivies/spec.md)
- [ADR-0050 — Collecter les sources éditoriales des sujets comme sources web du catalogue](0050-sources-editoriales-des-sujets.md) — **Accepté** ; contenu tenu par spécification [`catalogue-sujets`](../../../../openspec/specs/catalogue-sujets/spec.md)
