---
id: GEN-0062
title: "Produit ouvert, licence PolyForm et titularité"
domain: general
rules: false
---

# Produit ouvert, licence PolyForm et titularité

- **Statut** : Accepté
- **Date** : 2026-12-19
- **Décideurs** : porteur du projet (consolidation validée le 2026-12-19, sens des décisions inchangé) ; décisions d'origine : ADR-0009 (2026-09-24, décideur non consigné), ADR-0021 (porteur du projet, acceptation du 2026-11-24), ADR-0025 (porteur du projet, 2026-11-18)
- **Remplace** : [ADR-0009](archive/0009-licence-polyform-internal-use.md), [ADR-0021](archive/0021-double-licence.md), [ADR-0025](archive/0025-produit-ouvert-projet-personnel.md)
- **Remplacé par** : —

## Context

ARGOS doit pouvoir être utilisé par son auteur à titre personnel et par une entreprise pour ses opérations internes, y compris par plusieurs collaborateurs. Le projet ne doit pas, sous sa licence publique, pouvoir être redistribué ou revendu à des tiers.

Le dossier de proposition v2.4 présente ARGOS comme une plateforme interne de Ciril : VM interne, SSO d'entreprise, GitLab interne, budget et équipes pilotes demandés à la direction, cas d'usage centrés sur les logiciels RH du secteur public. Le 2026-11-16, le porteur du projet a précisé qu'ARGOS est un produit ouvert qu'il développe pour lui-même, pas spécialement pour Ciril. Cette précision rend possibles les profils destinés à d'autres publics (artistes, comédiens, vie politique : [ARCH-0060](ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md)).

Faits établis : la PolyForm Internal Use License 1.0.0 (`LICENSE`) autorise l'usage interne et interdit la distribution ; elle n'empêche pas le titulaire d'accorder d'autres licences. Fait déclaré par le titulaire (2026-11-15) : ARGOS lui appartient et il en est le seul contributeur ; aucune vente n'est prévue à court terme, mais la possibilité de vendre ARGOS à des clients doit être préservée. Plusieurs composants envisagés par l'architecture ont des licences restrictives pour une offre commerciale : FreshRSS est sous AGPL-3.0, n8n sous Sustainable Use License (distribution gratuite et non commerciale seulement), changedetection.io sous Apache-2.0.

La vente sous une licence propre au titulaire repose sur deux conditions qui se perdent facilement : rester seul titulaire des droits sur tout le code, et n'intégrer au produit distribué aucun composant dont la licence interdit ou contraint cette distribution. Une fois perdues, elles sont coûteuses ou impossibles à rétablir (réécriture de code, accord de chaque contributeur, remplacement d'une dépendance).

### Critères de décision

1. Autoriser l'utilisation interne en entreprise et les adaptations nécessaires à cet usage.
2. Interdire la redistribution du logiciel sous la licence publique.
3. Pouvoir servir des publics extérieurs à toute entreprise, sans dépendre d'une infrastructure ou d'un annuaire propres à un employeur.
4. Permettre au titulaire de proposer une licence commerciale à tout moment, sans renégociation avec des tiers.
5. Rendre chaque introduction de dépendance ou de contribution vérifiable au regard du critère 4.
6. Ne pas engager de coûts juridiques ou commerciaux sans besoin immédiat.

### Alternatives

- **MIT** — autorise redistribution et usages commerciaux ; ne répond pas au besoin de restriction de redistribution.
- **GNU AGPLv3** — copyleft réseau, mais autorise la redistribution et les usages commerciaux sous conditions ; ne répond pas complètement au besoin.
- **Outil interne à Ciril** (cadrage du dossier v2.4) — infrastructure, SSO et équipes pilotes fournis, mais exclut les publics extérieurs et lie les droits sur le code à l'employeur.
- **Licence publique seule, sans règle de préservation** — l'option commerciale peut être perdue sans que personne ne s'en aperçoive (contribution sans cession, dépendance incompatible) ; constat tardif, au moment d'une vente.
- **Licence commerciale rédigée et publiée dès maintenant** — coût juridique sans besoin immédiat ; prix, support, garanties et responsabilité fixés avant de connaître les clients.

## Decision

ARGOS est un produit ouvert, porté à titre personnel, distribué sous la PolyForm Internal Use License 1.0.0, avec une double licence préparée.

1. **Produit ouvert.** ARGOS est destiné à des utilisateurs de tous horizons ; l'usage par une entreprise est un cas d'usage parmi d'autres. Les éléments propres à Ciril (VM interne, GitLab interne, SSO d'entreprise, modules RH, MKP) sont des exemples ou des options de déploiement, pas des hypothèses du produit.
2. **Licence publique.** ARGOS est distribué sous la **PolyForm Internal Use License 1.0.0**. Le fichier `LICENSE` à la racine contient le texte applicable. ARGOS est source-available, pas Open Source au sens de l'OSI.
3. **Licence commerciale réservée.** Le titulaire se réserve le droit de concéder ARGOS sous une licence commerciale distincte. Son texte (étendue, prix, support, garanties, responsabilité) n'est rédigé qu'à la décision de vendre, avec une revue juridique.
4. **Titularité.** Aucune contribution d'un tiers n'est intégrée sans un accord écrit (cession de droits ou accord de contribution) permettant au titulaire de la concéder sous licence commerciale. Tant qu'aucun accord type n'existe, les contributions externes ne sont pas acceptées.
5. **Dépendances du produit distribué.** Toute dépendance livrée avec ARGOS ou intégrée à son code DOIT avoir une licence compatible avec une distribution commerciale sous la licence du titulaire. Les licences permissives (par exemple MIT, Apache-2.0, BSD, PostgreSQL License) sont acceptées après vérification ; les licences copyleft (GPL, AGPL, LGPL selon le mode de liaison) et celles qui interdisent l'usage ou la distribution commerciale (par exemple Sustainable Use License) exigent une décision explicite avant introduction.
6. **Systèmes externes.** Un logiciel tiers seulement consommé comme système séparé ([ADR-0006](archive/0006-collecteurs-separes.md), [ADR-0007](archive/0007-n8n-peripherique.md)), non distribué avec ARGOS, n'entre pas dans le produit. Sa livraison à un client dans une offre commerciale exige une revue de sa licence : n8n ne peut pas être distribué dans une offre payante ; FreshRSS impose les obligations de l'AGPL-3.0 au composant livré.
7. **Registre des licences.** La licence de chaque dépendance est enregistrée au moment de son introduction.

Hors périmètre : tarification, édition commerciale, politique de support, forme juridique d'une vente, choix d'une licence open source.

## Do's and Don'ts

### Do
- Garder `LICENSE` à la racine (texte de la PolyForm Internal Use License 1.0.0) et une mention cohérente dans `README.md`, qui qualifie ARGOS de source-available.
- Obtenir un accord écrit (cession ou accord de contribution) avant d'intégrer une contribution d'un tiers.
- Vérifier et enregistrer la licence de chaque dépendance livrée ou intégrée à son introduction (manifest Maven ou npm, image de conteneur livrée).
- Soumettre à une décision explicite toute licence copyleft ou interdisant l'usage commercial.
- Présenter l'usage par une entreprise comme un cas d'usage, et les éléments de Ciril comme des exemples ou options de déploiement.

### Don't
- Ne pas accepter de contribution externe tant qu'aucun accord type n'existe.
- Ne pas livrer n8n dans une offre commerciale, ni FreshRSS sans en assumer les obligations AGPL-3.0.
- Ne pas modifier `LICENSE` sans décision du porteur.
- Ne pas rédiger la licence commerciale avant la décision de vendre.

## Consequences

### Positive
- ARGOS est utilisable dans les opérations internes d'une entreprise ; les utilisateurs peuvent l'adapter pour les usages permis.
- La redistribution n'est pas autorisée sous la licence publique ; le dépôt reste consultable.
- La vente sous licence commerciale reste possible sans accord de tiers.
- Les profils grand public sont atteignables et l'architecture ne dépend d'aucune infrastructure d'entreprise.
- Les choix de dépendances sont explicites et traçables.

### Negative
- ARGOS n'est pas Open Source au sens de l'OSI ; certaines entreprises ou communautés refusent les licences source-available.
- Les contributions externes sont bloquées tant qu'aucun accord de contribution n'existe.
- Certains composants pressentis (n8n, FreshRSS) ne peuvent pas faire partie d'une offre commerciale sans décision dédiée.
- Une revue de licence s'ajoute à chaque nouvelle dépendance.
- **Licence** : la PolyForm Internal Use License n'autorise que l'usage interne et interdit la redistribution ; elle ne convient pas telle quelle à un produit ouvert à des tiers. Le modèle de diffusion reste à choisir : service hébergé, logiciel distribué, licence commerciale, voire open source.
- **Hébergement et comptes** : inscription, authentification grand public et séparation des clients (multi-locataire) restent à traiter ([SEC-0057](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md), [GEN-0026](GEN-0026-hebergement-synology.md)).
- **Données personnelles** : le porteur devient responsable de traitement (RGPD) : registre, conditions d'utilisation, politique de confidentialité, hébergement des données.
- **Sources** : les conditions d'usage de chaque source (API Légifrance, NVD, OSV…) doivent autoriser l'usage dans un produit diffusé, éventuellement commercial.

### Risks
- **Titularité** : le dossier v2.4 est signé « Fabrice Turleque — Ciril Group » et sollicite des moyens de Ciril. Si une partie du travail a été ou est réalisée dans le cadre de l'emploi ou avec ses moyens, les droits peuvent revenir à l'employeur. Hypothèse à valider avec un conseil juridique ; clarification écrite à obtenir avant toute diffusion.
- La discipline sur les contributions et les dépendances peut ne pas être tenue lors de l'ajout d'une dépendance (risque R-07, `/docs/architecture/risks/register.md`) ; la compatibilité des licences de chaque dépendance reste à vérifier.
- La protection par le droit d'auteur du code produit avec l'aide d'outils d'IA est une question ouverte, à soumettre à la revue juridique préalable à une vente.
- Une licence perdue ou une dépendance incompatible sont coûteuses à rétablir : toute vente est précédée d'une revue juridique de la titularité, des dépendances livrées et du texte de la licence commerciale.

### Réversibilité
Le titulaire peut faire évoluer sa stratégie de licence. Une licence commerciale s'ajoute sans changer la licence publique ; une décision de vendre et le texte de la licence commerciale sont validés par le titulaire après revue juridique.

## Écarts constatés

La décision 1 appelle une revue de la licence et de la titularité (décisions 2 à 4) au regard d'un produit ouvert à des tiers. Cette revue reste à ouvrir : le modèle de diffusion, la clarification écrite de la titularité avant la première diffusion et la revue des conditions d'usage des sources du catalogue ne sont pas faits.

## Compliance and Enforcement

### Automated Enforcement
- `scripts/verifier-licences-npm.mjs` (test `scripts/verifier-licences-npm.test.mjs`) : dépendances npm livrées (IHM et desktop) ; liste blanche de licences permissives ; exécuté par `.github/workflows/integration-continue.yml` (jobs de l'IHM et du desktop), par `Dockerfile` (IHM) et par `publication-desktop.yml`.
- `scripts/verifier-licences-serveur.mjs` (test `scripts/verifier-licences-serveur.test.mjs`), lancé par le profil Maven `licences` (`mvn -B -f argos-server/pom.xml -P licences validate`, inventaire CycloneDX puis contrôle) : liste blanche, licences soumises à décision limitées aux composants nommés, texte de licence versionné pour chaque licence retenue. Exécuté par le `Dockerfile` (étage serveur) et par l'intégration continue quand `argos-server/pom.xml` ou `scripts/verifier-licences-serveur.mjs` change.
- Hook `.claude/hooks/garde-ecriture.mjs` : toute écriture sur `LICENSE` est soumise à confirmation (test dans `.claude/hooks/hooks.test.mjs`).
- Aucun contrôle ne vérifie l'accord écrit d'une contribution externe, ni la mention de la licence dans `README.md`.

### Manual Enforcement
- À chaque ajout de dépendance (manifest Maven ou npm, image de conteneur livrée), la revue vérifie et consigne sa licence.
- À chaque contribution externe, la revue vérifie l'existence d'un accord écrit.
- La revue vérifie que `README.md` mentionne la licence de façon cohérente avec `LICENSE`.
- Avant toute vente ou diffusion dans un contexte contractuel sensible : revue juridique de la titularité, des dépendances livrées et du texte de la licence commerciale.

## References

- Risque R-07 : `/docs/architecture/risks/register.md`
- Vues arc42 : [02 Contraintes](../arc42/02-contraintes.md), [09 Décisions](../arc42/09-decisions.md)
- Fichiers : `LICENSE`, `README.md`
- ADR liés : [ARCH-0060](ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md), [SEC-0057](SEC-0057-authentification-oidc-keycloak-session-et-configuration-ihm.md), [GEN-0026](GEN-0026-hebergement-synology.md), [BE-0058](BE-0058-veille-des-vulnerabilites-modele-osv-sbom-correlation.md) (SBOM CycloneDX)
- Remplace : [ADR-0009](archive/0009-licence-polyform-internal-use.md), [ADR-0021](archive/0021-double-licence.md), [ADR-0025](archive/0025-produit-ouvert-projet-personnel.md) · Remplacé par : —
