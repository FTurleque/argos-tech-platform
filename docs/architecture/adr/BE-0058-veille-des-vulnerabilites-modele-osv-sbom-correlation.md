---
id: BE-0058
title: "Veille des vulnérabilités : modèle canonique, OSV, SBOM CycloneDX, corrélation déterministe"
domain: backend
rules: false
---

# Veille des vulnérabilités : modèle canonique, OSV, SBOM CycloneDX, corrélation déterministe

- **Statut** : Accepté
- **Date** : 2026-12-19
- **Décideurs** : porteur du projet (consolidation validée le 2026-12-19, sens des décisions inchangé) ; décisions d'origine : ADR-0003, ADR-0010, ADR-0011 et ADR-0013 le 2026-11-24 (propositions du 2026-09-24 pour ADR-0003 et du 2026-09-27 pour les trois autres)
- **Remplace** : [ADR-0003](archive/0003-modele-canonique-evenements.md), [ADR-0010](archive/0010-sources-vulnerabilites.md), [ADR-0011](archive/0011-sbom-cyclonedx.md), [ADR-0013](archive/0013-correlation-deterministe.md)
- **Remplacé par** : —

## Context

La valeur centrale d'ARGOS est de relier un signal externe aux projets réellement concernés, et de répondre vite à « quels projets sont touchés ? ». Il doit intégrer RSS, Web, GitHub, GitLab, CVE et d'autres sources, détecter rapidement les vulnérabilités des dépendances réelles des projets, sans reconstruire une base de vulnérabilités propriétaire (dossier v2.3 : croiser plusieurs sources).

Quatre contraintes se tiennent :

- faire dépendre les règles métier de chaque payload externe créerait un couplage durable et des divergences de comportement ;
- une déclaration manuelle des dépendances ne garantit ni fraîcheur ni exhaustivité, notamment pour les dépendances transitives ;
- la décision d'impact ne doit pas dépendre d'un LLM lorsqu'un identifiant structuré et une version sont disponibles ;
- les quotas et indisponibilités des sources externes ne doivent pas arrêter la veille.

### Critères de décision

1. Ajout simple de nouvelles sources, stabilité du domaine, évolutivité des API externes.
2. Traçabilité de la provenance, idempotence.
3. Couverture Maven, npm, PyPI et autres écosystèmes utilisés ; identifiants et plages de versions exploitables automatiquement.
4. Données publiques, traçables et intégrables ; résilience aux quotas et indisponibilités.
5. Inventaire automatisable en CI, dépendances directes et transitives, identifiants PURL, format standard et portable.
6. Explicabilité, reproductibilité, faux positifs et faux négatifs mesurables, fonctionnement sans fournisseur IA.

### Alternatives

- **Payload fournisseur directement dans le domaine** — démarrage plus rapide, mais couplage fort, duplication des règles et migration difficile. Étudiée à l'époque.
- **Schéma générique JSON sans types métier** — flexible, mais faible expressivité et validations métier difficiles. Étudiée à l'époque.
- **NVD seule** — source de référence CVE, mais mapping vers les packages et versions moins direct, dépendance plus forte aux quotas et au modèle NVD. Étudiée à l'époque.
- **Lecture des manifestes uniquement** — simple au démarrage, mais transitivité et résolution réelle moins fiables, qualité variable selon l'écosystème. Étudiée à l'époque.
- **Corrélation principalement par LLM** — souple sur le texte libre, mais moins reproductible, plus coûteuse et moins explicable. Étudiée à l'époque.

## Decision

**Les adapters convertissent les sources externes vers un modèle canonique ; OSV est la source principale, enrichie par d'autres ; la SBOM CycloneDX de la branche principale est l'inventaire de référence ; la corrélation signal ↔ projet est déterministe d'abord.**

1. **Modèle canonique.** Les adapters transforment les formats externes vers des modèles normalisés propres au domaine. Le modèle réel de l'ingestion est `NormalizedAdvisory` (`io.argos.ingestion`), produit par l'adaptateur `OsvNormalizer`. Le payload brut peut être conservé séparément pour audit et retraitement ; le modèle canonique n'interdit pas de conserver un `raw_payload` JSONB.
2. **OSV source principale.** OSV sert au rapprochement package/version. Les signaux sont ensuite enrichis par NVD, CISA KEV, FIRST EPSS et CERT-FR lorsque les identifiants le permettent : NVD enrichit les CVE, KEV apporte l'exploitation avérée, EPSS la probabilité d'exploitation, CERT-FR le contexte national.
3. **SBOM CycloneDX de référence.** La SBOM CycloneDX produite par la CI de la branche principale d'un projet suivi constitue son inventaire de référence. La lecture de manifestes est un repli quand la SBOM n'est pas encore disponible. ARGOS affiche l'âge de la dernière SBOM et dégrade le niveau de confiance si elle est absente ou obsolète.
4. **Corrélation déterministe d'abord.** Pour la sécurité, le rapprochement repose sur le PURL et la plage de versions ; pour les releases et la fin de vie, sur une taxonomie ou un référentiel. L'IA n'intervient que pour les contenus non structurés. Les niveaux d'impact sont `exact`, `probable` et `à vérifier`.
5. **Aucune alerte critique par l'IA seule.** Une suggestion IA ne déclenche jamais seule une alerte critique.

Périmètre : `io.argos.ingestion`, `io.argos.signal`, `io.argos.vulnintel`, `io.argos.inventory`, `io.argos.impact`. Hors périmètre : conservation des signaux ([DATA-0056](DATA-0056-conservation-et-purge-des-donnees-journalisees.md)), passerelle IA ([BE-0029](BE-0029-passerelle-ia-ollama-local.md)).

## Do's and Don'ts

### Do
- Faire passer toute source externe par un adapter qui produit un modèle normalisé du domaine ; ajouter une source sans modifier le cœur métier.
- Rapprocher les avis de sécurité des composants par PURL et plage de versions.
- Attribuer à chaque impact un niveau parmi `exact`, `probable` et `à vérifier`.
- Utiliser la SBOM CycloneDX de la branche principale comme inventaire ; replier sur les manifestes seulement en son absence.
- Afficher l'âge de la dernière SBOM et réduire la confiance si elle est absente ou obsolète.
- Garder la corrélation fonctionnelle sans fournisseur IA.

### Don't
- Ne pas faire dépendre les règles métier du format d'un payload fournisseur.
- Ne pas laisser une suggestion IA déclencher seule une alerte critique.
- Ne pas confier à un LLM le rapprochement d'un signal qui porte un identifiant structuré et une version.
- Ne pas déclarer manuellement les dépendances quand une SBOM est disponible.

## Consequences

### Positive
- GitHub et GitLab sont interchangeables au niveau métier ; testabilité améliorée ; rejeu possible.
- Rapprochement direct avec les PURL et les SBOM ; couverture des dépendances transitives ; mesure objective de la fraîcheur de l'inventaire.
- Enrichissement multi-source, avec une meilleure tolérance à l'indisponibilité d'une source secondaire.
- Auditabilité, maîtrise du coût, dégradation sans IA possible.

### Negative
- Gouvernance du schéma canonique nécessaire ; certains champs spécifiques peuvent demander des extensions.
- Déduplication multi-source à implémenter ; règles de priorité et de fraîcheur à documenter.
- Un job CI à ajouter sur les projets suivis ; plusieurs versions du schéma CycloneDX à gérer.
- Règles à maintenir par écosystème ; dictionnaire métier nécessaire pour les signaux non techniques.

### Risks
- La source primaire peut évoluer si les mesures montrent une couverture insuffisante.
- Le seuil de pertinence de 80 % du scénario qualité n'est pas validé ; la mesure sur le jeu de référence annoté figure dans [`mesure-correlation-jeu-reference.md`](../quality/mesure-correlation-jeu-reference.md).

## Compliance and Enforcement

### Automated Enforcement
- `argos-server/src/test/java/io/argos/chain/MatchRulesTest.java` : règles déterministes de rapprochement et de niveau (COR-01, COR-02, COR-06) ; `argos-server/src/test/java/io/argos/impact/NiveauImpactTest.java` : un niveau absent ou inconnu est une erreur explicite ; `CorrelationDeterministeTest.java` (même dossier) : résolution d'un impact devenu sans objet (COR-11).
- `argos-server/src/test/java/io/argos/chain/JeuReferenceCorrelationTest.java` : corrélation de la chaîne réelle sur le jeu de référence annoté, avec écarts et métriques consignés ; `CorrelationTest.java` et `RecorrelationImportTest.java` (même dossier).
- `argos-server/src/test/java/io/argos/chain/ParcoursIaTest.java` : l'analyse complémentaire par l'IA ne crée aucun impact (COR-04).
- `argos-server/src/test/java/io/argos/architecture/ModuleBoundariesTest.java` : la couche `api` n'appelle pas la règle de rapprochement `MatchRules` (règle RM-2).
- `argos-server/src/test/java/io/argos/ingestion/osv/OsvAdvisoryFeedTest.java`, `argos-server/src/test/java/io/argos/ingestion/EmpreinteNormaliseeTest.java` et `argos-server/src/test/java/io/argos/chain/CollecteTest.java` : adaptateur OSV, normalisation, collecte idempotente.
- `argos-server/src/test/java/io/argos/vulnintel/` (`NvdSourceTest`, `KevSourceTest`, `EpssSourceTest`, `CertFrSourceTest`, `EnricherTest`) : enrichissement par les sources secondaires.
- `argos-server/src/test/java/io/argos/chain/CycloneDxCaracterisationTest.java`, `DocumentParsingTest.java`, `InventoryTest.java` : lecture de la SBOM CycloneDX et inventaire (INV-01, INV-02).

### Manual Enforcement
- La revue vérifie qu'une nouvelle source passe par un adapter et un modèle normalisé, et qu'aucune règle métier ne lit un payload fournisseur.
- La revue vérifie qu'une nouvelle règle d'alerte ne permet pas à l'IA de déclencher seule une alerte critique.
- Mesure de couverture et de délai source → signal sur les projets pilotes ; revue des règles de priorité et de fraîcheur des sources.

## References

- Exigences : F01 à F04, F11, F14 ; COL-01 à COL-06 ([`collecte-avis-securite`](/openspec/specs/collecte-avis-securite/spec.md)), INV-01 à INV-04 ([`inventaire-sbom`](/openspec/specs/inventaire-sbom/spec.md)), COR-01 à COR-06 ([`correlation-impact`](/openspec/specs/correlation-impact/spec.md)).
- Scénarios qualité : alerte sécurité < 1 h ; robustesse source indisponible ; réponse « projets touchés » < 5 min ; pertinence ≥ 80 % ; aucune alerte bloquée sans IA.
- Fiches : [`collecte-avis-securite`](/docs/specifications/collecte-avis-securite.md), [`inventaire-sbom`](/docs/specifications/inventaire-sbom.md), [`correlation-impact`](/docs/specifications/correlation-impact.md).
- Vues arc42 : [stratégie de solution](../arc42/04-strategie-solution.md), [blocs](../arc42/05-vue-blocs.md), [exécution](../arc42/06-vue-execution.md), [concepts transverses](../arc42/08-concepts-transverses.md), [contexte et périmètre](../arc42/03-contexte-perimetre.md).
- Remplace : [ADR-0003](archive/0003-modele-canonique-evenements.md), [ADR-0010](archive/0010-sources-vulnerabilites.md), [ADR-0011](archive/0011-sbom-cyclonedx.md), [ADR-0013](archive/0013-correlation-deterministe.md).
