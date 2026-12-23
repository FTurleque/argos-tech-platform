---
name: archgate-portee-reelle
description: archgate check ne contrôle que le registre d'ADR et review-context rend des extraits vides ; lire les ADR et lancer le build
metadata:
  type: project
---

Un `archgate check` au vert ne dit rien du code d'ARGOS : ses 7 règles (GEN-0063) portent sur le registre d'ADR, et `total: 0` signifie qu'aucune règle n'a tourné. `archgate review-context` rend des champs `decision` et `dosAndDonts` vides pour les ADR du dépôt.

**Why:** un « pass » lu trop vite passe pour une conformité démontrée ; les invariants du code sont tenus par ArchUnit, PMD et les tests de `clean verify`.
**How to apply:** lire `total` avant `pass` ; donner aux relecteurs les fichiers d'ADR à lire, pas les extraits ; compter sur `mvn clean verify` complet, car les tests ciblés ne lancent pas les seuils PMD (`pmd:check@seuils-methodes` les joue seuls). Voir [[feedback_adr_peu_nombreux]].
