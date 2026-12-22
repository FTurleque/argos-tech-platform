# Registre des décisions d'architecture

Un ADR dit **quel choix** a été fait, **pourquoi**, et **ce qu'il oblige ou interdit**. Le fonctionnement détaillé se lit dans [arc42](../README.md) et les [spécifications](../../specifications/README.md). Les décisions remplacées ou rejetées sont dans les [ADR historiques](../../project/history/adr/README.md).

## Décisions en vigueur

### Architecture

- [ARCH-0023 — Séparer le contenu de la mise en page et laisser chaque utilisateur choisir la sienne](ARCH-0023-mises-en-page-selectionnables.md) — **Accepté**
- [ARCH-0046 — Profil emploi : indicateurs officiels du marché du travail, suivis en toute discrétion](ARCH-0046-profil-emploi-et-indicateurs-officiels.md) — **Accepté**
- [ARCH-0053 — Serveur : monolithe modulaire, noyau commun, traitements de fond et planification](ARCH-0053-serveur-monolithe-modulaire-noyau-commun-traitements-de-fond.md) — **Accepté**
- [ARCH-0059 — Surfaces exposées : API paginée au format unique, MCP en lecture seule](ARCH-0059-surfaces-exposees-api-paginee-et-mcp-lecture-seule.md) — **Accepté**
- [ARCH-0060 — Profils de veille cumulables, un seul affiché, catalogue de sujets](ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md) — **Accepté**
- [ARCH-0061 — Client desktop Electron : emballage de l'IHM, adresses à l'exécution, distribution sans signature, annonce des versions](ARCH-0061-client-desktop-electron.md) — **Accepté**

### Backend

- [BE-0028 — Collecter les flux RSS/Atom et les pages surveillées dans le serveur Argos](BE-0028-collecteur-veille-web-integre.md) — **Accepté**
- [BE-0029 — Servir la passerelle IA par un modèle local Ollama](BE-0029-passerelle-ia-ollama-local.md) — **Accepté**
- [BE-0030 — Veille réglementaire validée par l'expert métier, domaines propres à chaque espace et données ouvertes JORF](BE-0030-veille-reglementaire-expert-metier.md) — **Accepté**
- [BE-0052 — Servir les trois résumés par HEIMDALL, fournisseur local facultatif](BE-0052-fournisseur-heimdall-pour-les-resumes.md) — **Proposé**
- [BE-0058 — Veille des vulnérabilités : modèle canonique, OSV, SBOM CycloneDX, corrélation déterministe](BE-0058-veille-des-vulnerabilites-modele-osv-sbom-correlation.md) — **Accepté**

### Données

- [DATA-0054 — PostgreSQL : stockage principal, recherche plein texte, migrations Flyway](DATA-0054-postgresql-stockage-recherche-et-migrations.md) — **Accepté**
- [DATA-0056 — Conservation des données journalisées et purge isolée par règle](DATA-0056-conservation-et-purge-des-donnees-journalisees.md) — **Accepté**

### Général

- [GEN-0019 — Retenir Java 17+, Quarkus, Vue.js 3 et PostgreSQL](GEN-0019-stack-java17-quarkus-vue3-postgresql.md) — **Accepté**
- [GEN-0026 — Héberger Argos sur le serveur Synology du porteur avant toute offre en ligne](GEN-0026-hebergement-synology.md) — **Accepté**
- [GEN-0062 — Produit ouvert, licence PolyForm et titularité](GEN-0062-produit-ouvert-licence-et-titularite.md) — **Accepté**
- [GEN-0063 — Tenir le registre d'ADR au format Archgate, un identifiant par domaine](GEN-0063-tenir-le-registre-d-adr-au-format-archgate.md) — **Accepté**

### Sécurité

- [SEC-0055 — Isolation des données : rôles applicatifs, RBAC et RLS, comptes et bases](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md) — **Accepté**
- [SEC-0057 — Authentification OIDC par Keycloak, session de l'IHM en mémoire, configuration lue à l'exécution](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md) — **Accepté**

## Quand écrire un ADR

Un ADR mémorise une **décision d'architecture durable, encore en vigueur, coûteuse à inverser**, dont les raisons se perdraient sans lui. Il répond aux trois questions, sinon ce n'est pas un ADR :

1. **Décision** : quel choix entre plusieurs options réelles est fixé ? Un constat, une mesure, un plan ou un état d'avancement n'est pas une décision.
2. **Portée et durée** : contraint-il durablement plusieurs modules, une surface publique (API REST, MCP, contrat IPC), un format persisté, un modèle d'isolation ou de sécurité, la pile technique ou la livraison ?
3. **Coût du retour arrière** : l'inverser casserait-il des données, des contrats, des garanties de sécurité ou une part importante du code ?

| Ce n'est pas un ADR | Où l'écrire |
|---|---|
| exigence et scénarios d'un comportement | `openspec/specs/` par un changement OpenSpec |
| plan, backlog, ordre de travail | un changement OpenSpec ou l'issue |
| état d'un jalon, audit | `docs/project/` |
| mesure datée | `docs/architecture/quality/` |
| description d'un mécanisme, mode d'emploi | `docs/architecture/arc42/`, `docs/specifications/` ou `docs/user/` |
| convention locale, nommage, style | `.claude/rules/` ou une règle de contrôle |
| correctif, fonctionnalité, classe | le commit et la PR |

## Écrire un ADR

1. Choisir le gabarit selon le risque, puis le plus court qui explique le choix :

   | Gabarit | Quand |
   |---|---|
   | [Light](gabarit/adr-light.md) | portée limitée, retour arrière simple, une alternative |
   | [Standard](gabarit/template.md) | plusieurs modules, ou plusieurs options à comparer |
   | [Extended](gabarit/adr-extended.md) | migration difficile à inverser, risque majeur ou engagement coûteux |

2. Prendre le numéro donné par `node .claude/scripts/numeros-libres.mjs`. Un numéro ne sert qu'une fois, ADR historiques compris. Le 0043 est réservé à l'ADR sur l'inscription en libre-service.
3. Nommer le fichier `{PRÉFIXE}-{NNNN}-{slug}.md`. Le préfixe est celui du domaine : `ARCH` architecture, `BE` backend, `DATA` données, `GEN` général, `SEC` sécurité. Un ADR à cheval sur deux domaines prend celui de son sujet principal, et son préfixe ne change plus.
4. Écrire le statut en tête de la section `Decision` : `**Statut : proposée (AAAA-MM-JJ).**`, suivi des responsables.
5. Ajouter la ligne d'index ici et dans [arc42 §9](../arc42/09-decisions.md), dans le même commit.

## Faire vivre un ADR

| Statut dans l'ADR | Dans les index | Sens |
|---|---|---|
| proposée | Proposé | en discussion, sans valeur d'obligation |
| acceptée | Accepté | validée par le porteur du projet, applicable |
| remplacée | Remplacé | une autre décision s'applique |
| dépréciée | Déprécié | encore présente, déconseillée |
| rejetée | Rejeté | étudiée puis écartée |

- Seul le porteur du projet accepte une décision. À la fusion du changement qui l'applique, l'ADR passe à acceptée, ou son écart est consigné.
- Une décision acceptée ne change pas de sens. Un autre choix demande un nouvel ADR, et les deux se citent. Une clarification ou un lien se corrige sur place.
- Un ADR amendé ne reste pas à côté de son amendement : un ADR qui reprend l'ensemble remplace les deux.
- Une proposition qu'aucun changement OpenSpec ne porte est rejetée.
- Un ADR remplacé, rejeté ou tenu par une autre documentation part dans les [ADR historiques](../../project/history/adr/README.md) avec un bandeau. Il n'est ni supprimé ni renuméroté.

## Contrôles

- `archgate adr list` liste les ADR lus ; `archgate check` exécute leurs règles et signale `README.md` comme non analysé, ce qui est attendu.
- `node scripts/verifier-docs.mjs` contrôle les liens et l'accord des statuts entre les ADR, cet index et arc42 §9.

Le format et ses raisons : [GEN-0063](GEN-0063-tenir-le-registre-d-adr-au-format-archgate.md).
