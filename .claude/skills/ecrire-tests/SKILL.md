---
name: ecrire-tests
description: Écrire, compléter ou lancer les tests d'ARGOS (serveur, IHM, desktop, scripts, E2E) et choisir le bon niveau. À utiliser dès qu'on ajoute ou répare un test, qu'on cherche à couvrir un code ou à rejouer un test précis.
---

# Tests d'ARGOS

## Choisir le niveau

| À prouver | Niveau |
|---|---|
| règle pure, analyseur, décision | JUnit sans conteneur, `node --test`, vitest |
| SQL, RLS, transaction, route | `@QuarkusTest` (Docker) |
| règle d'architecture | ArchUnit ou test de source, avec exemple négatif |
| composant ou écran | vitest et `@vue/test-utils` (`argos-ui/tests/vues`) |
| jar empaqueté | `*IT` |
| parcours critique entre clients | Playwright (`e2e/README.md`) |

## Lancer un test précis

```bash
mvn -f argos-server/pom.xml clean test -Dtest=ContratClientIhmTest
mvn -f argos-server/pom.xml -P sans-docker clean test
cd argos-ui && node node_modules/vitest/vitest.mjs run tests/vues/alertes.spec.ts
cd argos-ui && node --test tests/liens.test.mjs
node --test argos-desktop/test/canaux.test.js
node --test scripts/verifier-docs.test.mjs
node --test ".claude/hooks/*.test.mjs"
npm --prefix e2e test -- -g recherche
```

## Exigences de qualité

- Le test échoue si le comportement est faux : vérifie-le en le voyant échouer.
- Attentes tirées de l'exigence, pas de la sortie observée.
- Cas obligatoires : succès, refus d'accès, autre espace, entrée invalide, bornes, dépendance en panne, erreur imprévue à une frontière, concurrence quand deux acteurs écrivent.
- Déterminisme : Awaitility, `HorlogeReglable`, ports et dossiers éphémères, aucun réseau extérieur, aucun ordre entre tests.
- Seuils : 85 % des lignes et 70 % des branches, par module (`node scripts/verifier-couverture-modules.mjs`). La couverture sert à trouver les chemins non éprouvés, pas à être gonflée.

## E2E

La pile prend les ports 55432, 8090, 8099, 5173 et 8180 ; le Keycloak du poste installé peut tenir 8180. Ne l'arrête pas sans accord.

`npm --prefix e2e run test:accessibilite` ne démarre que Vite, sur `127.0.0.1:5174`, avec le banc `argos-ui/banc/` (sans serveur, base ni Keycloak).

Un test serveur qui exige Docker (`@QuarkusTest`, Testcontainers) est inscrit dans `argos-server/src/test/tests-docker.txt` (liste tenue par `ListeTestsDockerTest`), sinon le profil `sans-docker` le lance et il échoue faute de conteneur.
