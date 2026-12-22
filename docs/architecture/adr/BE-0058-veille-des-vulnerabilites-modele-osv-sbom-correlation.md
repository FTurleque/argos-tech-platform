---
id: BE-0058
title: "Veille des vulnérabilités : modèle canonique, OSV, SBOM CycloneDX, corrélation déterministe"
domain: backend
rules: false
---

# Veille des vulnérabilités : modèle canonique, OSV, SBOM CycloneDX, corrélation déterministe

## Context

La valeur centrale d'ARGOS est de relier un signal externe aux projets concernés et de répondre vite à « quels projets sont touchés ? ». Quatre contraintes se tiennent :

- une règle métier liée au format d'un fournisseur se casse avec lui ;
- une liste de dépendances tenue à la main n'est ni fraîche ni complète, surtout pour les dépendances transitives ;
- la décision d'impact ne doit pas dépendre d'un modèle de langage quand un identifiant et une version sont connus ;
- le quota ou la panne d'une source ne doit pas arrêter la veille.

### Critères de décision

1. Rapprochement explicable, reproductible et possible sans IA (critère décisif).
2. Identifiants de paquets et plages de versions exploitables pour Maven, npm, PyPI et les autres écosystèmes employés.
3. Inventaire produit automatiquement, dépendances transitives comprises, dans un format standard.
4. Source ajoutée sans modifier le cœur ; provenance traçable, collecte idempotente.
5. Données publiques, et résilience à l'indisponibilité d'une source.

### Alternatives

- **Format du fournisseur dans le domaine** — démarrage rapide, règles copiées par source. Étudiée à l'époque (ADR-0003).
- **Schéma JSON générique** — flexible, mais sans types à valider. Étudiée à l'époque (ADR-0003).
- **NVD seule** — référence des CVE, mais correspondance indirecte avec les paquets et quotas serrés. Étudiée à l'époque (ADR-0010).
- **Lecture des manifestes seuls** — simple, mais transitivité et versions résolues incertaines. Étudiée à l'époque (ADR-0011).
- **Corrélation par un modèle de langage** — souple sur le texte libre, mais ni reproductible ni explicable. Étudiée à l'époque (ADR-0013).

## Decision

**Statut : acceptée (2026-12-19).** Porteur du projet ; consolide ADR-0003, ADR-0010, ADR-0011 et ADR-0013 (2026-11-24).

Un avis OSV, converti au modèle d'ARGOS, est comparé à la SBOM d'un projet par paquet et plage de versions. C'est l'option qui rend chaque impact vérifiable.

1. **Modèle canonique.** Un adaptateur convertit chaque source en un modèle du domaine. Le contenu brut peut être gardé à part, pour l'audit et le rejeu.
2. **Sources.** OSV est la source principale. NVD enrichit les CVE, CISA KEV signale l'exploitation avérée, FIRST EPSS sa probabilité, CERT-FR le contexte national.
3. **Inventaire.** La SBOM CycloneDX produite par la CI de la branche principale fait référence. La lecture des manifestes la remplace seulement quand elle manque. ARGOS affiche son âge et réduit la confiance si elle est absente ou périmée.
4. **Corrélation.** Pour la sécurité, le rapprochement emploie le PURL et la plage de versions ; pour les versions et les fins de support, un référentiel. Un impact est `exact`, `probable` ou `à vérifier`.
5. **Place de l'IA.** Elle n'intervient que sur un contenu non structuré et ne déclenche jamais seule une alerte critique.

Périmètre : `ingestion`, `signal`, `vulnintel`, `inventory`, `impact`. Hors périmètre : conservation ([DATA-0056](DATA-0056-conservation-et-purge-des-donnees-journalisees.md)) et passerelle IA ([BE-0029](BE-0029-passerelle-ia-ollama-local.md)).

## Do's and Don'ts

### Do
- Ajouter une source par un adaptateur qui rend un modèle du domaine (`NormalizedAdvisory` pour un avis).
- Donner à chaque impact un niveau et la raison du rapprochement.
- Continuer avec les sources disponibles quand une source secondaire tombe.

### Don't
- Ne pas lire le JSON d'un fournisseur dans une règle métier.
- Ne pas demander à une IA si une version est dans une plage.
- Ne pas saisir les dépendances à la main quand une SBOM existe.

## Consequences

### Positive
- Un impact se vérifie sur le paquet, la version et la plage qui l'ont produit.
- Les dépendances transitives sont couvertes, et l'âge de l'inventaire se mesure.
- ARGOS corrèle sans IA et sans source secondaire.

### Negative
- Le modèle canonique est à gouverner et la déduplication entre sources à maintenir.
- Un projet suivi doit produire une SBOM ; plusieurs versions de CycloneDX sont à lire.
- Chaque écosystème a ses règles de version.

### Risks
- Une couverture d'OSV jugée insuffisante sur les projets suivis rouvre le choix de la source principale.
- Le seuil de pertinence de 80 % n'est pas validé : voir la [mesure sur le jeu de référence](../quality/mesure-correlation-jeu-reference.md).

### Réversibilité
Remplacer une source revient à remplacer son adaptateur. Remplacer la corrélation demande de recalculer les impacts, possible à partir des signaux et des inventaires conservés.

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/chain/` : règles (`MatchRulesTest`), jeu de référence annoté (`JeuReferenceCorrelationTest`), aucun impact créé par l'IA (`ParcoursIaTest`), collecte idempotente (`CollecteTest`), SBOM (`CycloneDxCaracterisationTest`, `InventoryTest`).
- `argos-server/src/test/java/io/argos/impact/` : niveaux (`NiveauImpactTest`), impact devenu sans objet (`CorrelationDeterministeTest`).
- `argos-server/src/test/java/io/argos/ingestion/osv/OsvAdvisoryFeedTest.java`, `argos-server/src/test/java/io/argos/vulnintel/` : adaptateur OSV et sources secondaires.
- `argos-server/src/test/java/io/argos/architecture/ModuleBoundariesTest.java` : la couche `api` n'appelle pas `MatchRules`.

### Manual Enforcement
- La revue vérifie qu'une source passe par un adaptateur et qu'une règle d'alerte ne laisse pas l'IA décider seule.
- Reste à faire : mesure de la couverture et du délai entre source et signal sur les projets suivis.

## References

- Changement OpenSpec : fiches [`collecte-avis-securite`](../../specifications/collecte-avis-securite.md), [`inventaire-sbom`](../../specifications/inventaire-sbom.md), [`correlation-impact`](../../specifications/correlation-impact.md)
- Vues arc42 : [§4 Stratégie](../arc42/04-strategie-solution.md), [§6 Exécution](../arc42/06-vue-execution.md)
- Étude ou PR : [mesure de la corrélation](../quality/mesure-correlation-jeu-reference.md)
- Remplace : [ADR-0003](../../project/history/adr/0003-modele-canonique-evenements.md), [ADR-0010](../../project/history/adr/0010-sources-vulnerabilites.md), [ADR-0011](../../project/history/adr/0011-sbom-cyclonedx.md), [ADR-0013](../../project/history/adr/0013-correlation-deterministe.md) · Remplacé par : —
