---
id: GEN-0062
title: "Produit ouvert, licence PolyForm et titularité"
domain: general
rules: false
---

# Produit ouvert, licence PolyForm et titularité

## Context

ARGOS sert son auteur à titre personnel et doit pouvoir servir une entreprise pour ses opérations internes, sans être redistribué ni revendu par des tiers. Le dossier v2.4 le présente comme une plateforme interne de Ciril ; le porteur a précisé le 2026-11-16 qu'il développe un produit ouvert, pour lui-même. D'autres publics deviennent possibles ([ARCH-0060](ARCH-0060-profils-de-veille-et-catalogue-de-sujets.md)).

Faits établis :

- la PolyForm Internal Use License 1.0.0 (`LICENSE`) autorise l'usage interne, interdit la distribution et laisse le titulaire accorder d'autres licences ;
- le titulaire déclare (2026-11-15) être le seul contributeur ; aucune vente n'est prévue, mais la possibilité doit en être préservée.

Vendre sous une licence propre demande de rester seul titulaire de tout le code et de ne livrer aucun composant dont la licence l'interdit. Perdues, ces deux conditions coûtent cher à rétablir : réécriture, accord de chaque contributeur, remplacement d'une dépendance.

### Critères de décision

1. Usage interne en entreprise et adaptations permis.
2. Redistribution interdite sous la licence publique.
3. Publics extérieurs à toute entreprise, sans annuaire ni infrastructure d'employeur.
4. Licence commerciale possible à tout moment, sans renégociation (critère décisif pour les dépendances et les contributions).
5. Aucun coût juridique ou commercial sans besoin immédiat.

### Alternatives

- **MIT** — autorise la redistribution et la revente. Étudiée à l'époque (ADR-0009).
- **GNU AGPLv3** — autorise la redistribution et l'usage commercial sous conditions. Étudiée à l'époque (ADR-0009).
- **Outil interne à Ciril** — exclut les publics extérieurs et lie les droits à l'employeur. Étudiée à l'époque (ADR-0025).
- **Licence publique sans règle de préservation** — l'option commerciale se perd sans que personne ne le voie. Étudiée à l'époque (ADR-0021).
- **Licence commerciale rédigée dès maintenant** — prix, support et garanties fixés avant de connaître les clients. Étudiée à l'époque (ADR-0021).

## Decision

**Statut : acceptée (2026-12-19).** Porteur du projet ; consolide ADR-0009 (2026-09-24), ADR-0021 (2026-11-24) et ADR-0025 (2026-11-18).

ARGOS est un produit ouvert porté à titre personnel, distribué sous la PolyForm Internal Use License 1.0.0, avec une licence commerciale réservée au titulaire.

1. **Produit ouvert.** L'usage en entreprise est un cas parmi d'autres. Les éléments propres à Ciril sont des exemples ou des options de déploiement.
2. **Licence publique.** `LICENSE`, à la racine, porte le texte applicable. ARGOS est source-available, pas Open Source au sens de l'OSI.
3. **Licence commerciale.** Son texte n'est rédigé qu'à la décision de vendre, avec une revue juridique.
4. **Titularité.** Aucune contribution d'un tiers n'entre sans accord écrit permettant au titulaire de la concéder sous licence commerciale. Tant qu'aucun accord type n'existe, les contributions externes sont refusées.
5. **Dépendances livrées.** Leur licence doit permettre une distribution commerciale. Les licences permissives (MIT, Apache-2.0, BSD, PostgreSQL) sont admises après vérification ; une licence copyleft ou qui interdit l'usage commercial exige une décision explicite avant introduction.
6. **Systèmes externes.** Un logiciel consommé séparément et non livré n'entre pas dans le produit. Le livrer à un client exige la revue de sa licence : n8n ne peut pas figurer dans une offre payante, FreshRSS impose les obligations de l'AGPL-3.0.
7. **Registre.** La licence d'une dépendance s'enregistre à son introduction.

Périmètre : code, dépendances et images livrés. Hors périmètre : tarifs, support, forme juridique d'une vente, choix d'une licence open source.

## Do's and Don'ts

### Do
- Vérifier et enregistrer la licence de toute dépendance Maven, npm ou image de conteneur livrée.
- Obtenir un accord écrit avant d'intégrer du code d'un tiers.
- Qualifier ARGOS de source-available dans `README.md`.

### Don't
- Ne pas modifier `LICENSE` sans décision du porteur.
- Ne pas introduire une dépendance AGPL, GPL ou à usage commercial interdit sans décision explicite.
- Ne pas présenter un élément propre à une entreprise comme une hypothèse du produit.

## Consequences

### Positive
- L'usage interne est permis, la redistribution ne l'est pas, et la vente reste possible sans accord de tiers.
- L'architecture ne dépend d'aucune infrastructure d'entreprise.

### Negative
- Certaines entreprises et communautés refusent les licences source-available ; les contributions externes sont fermées.
- Chaque dépendance ajoute une revue de licence.
- L'inscription, l'authentification grand public et la séparation des clients restent à traiter.
- Servir des tiers fait du porteur un responsable de traitement au sens du RGPD et demande un modèle de diffusion que la licence publique ne fournit pas.
- Les conditions d'usage de chaque source de veille doivent permettre un produit diffusé.

### Risks
- **Titularité.** Le dossier v2.4 est signé « Fabrice Turleque — Ciril Group ». Si une partie du travail relève de l'emploi ou de ses moyens, les droits peuvent revenir à l'employeur : hypothèse à valider avec un conseil juridique, clarification écrite à obtenir avant toute diffusion.
- La protection par le droit d'auteur du code produit avec l'aide d'une IA reste une question ouverte.
- La discipline sur les dépendances peut se relâcher (risque R-07 du [registre](../risks/register.md)).
- Une décision de vendre déclenche la revue juridique de la titularité, des dépendances livrées et du texte commercial. Elle n'est pas due avant.

### Réversibilité
Une licence commerciale s'ajoute sans changer la licence publique. Une version déjà distribuée garde la licence sous laquelle elle l'a été.

## Écarts constatés

Au 2026-12-19, trois points préalables à une diffusion ne sont pas faits : le modèle de diffusion, la clarification écrite de la titularité et la revue des conditions d'usage des sources du catalogue.

## Compliance and Enforcement

### Automated Enforcement
- `scripts/verifier-licences-npm.mjs` : liste blanche des licences npm livrées (IHM et desktop), dans l'intégration continue, le `Dockerfile` et la publication du desktop.
- `scripts/verifier-licences-serveur.mjs`, par `mvn -B -f argos-server/pom.xml -P licences validate` : liste blanche, exceptions nommées et textes de licence du serveur, dans le `Dockerfile` et l'intégration continue.
- `.claude/hooks/garde-ecriture.mjs` : confirmation demandée avant toute écriture dans `LICENSE`.
- Aucun contrôle automatique de l'accord écrit d'un contributeur ni des images de conteneur.

### Manual Enforcement
- La revue vérifie la licence de chaque dépendance ou image ajoutée et l'accord écrit de chaque contribution externe.
- Avant une vente : revue juridique de la titularité, des dépendances et du contrat.

## References

- Changement OpenSpec : —
- Vues arc42 : [§2 Contraintes](../arc42/02-contraintes.md)
- Étude ou PR : risque R-07 ([registre](../risks/register.md))
- Remplace : [ADR-0009](../../project/history/adr/0009-licence-polyform-internal-use.md), [ADR-0021](../../project/history/adr/0021-double-licence.md), [ADR-0025](../../project/history/adr/0025-produit-ouvert-projet-personnel.md) · Remplacé par : —
