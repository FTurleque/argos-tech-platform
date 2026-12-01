---
paths:
  - "scripts/**/*.mjs"
  - "e2e/**"
  - ".claude/{hooks,scripts,lib}/*.mjs"
---

# Scripts de contrôle et parcours E2E

- Scripts en Node pur (aucune dépendance), testés par `node --test`, soumis à `node scripts/verifier-nommage.mjs`.
- Un exécutable externe est appelé par un chemin fixe ou une variable `ARGOS_*` (modèle : `scripts/verifier-nommage.mjs`, `e2e/support/docker.mjs`).
- Un contrôle échoue fort : message avec `fichier:ligne`, code de sortie non nul ; un outil absent est une erreur, jamais un succès silencieux.
- E2E : aucune requête hors de la boucle locale ; un port occupé fait échouer le lancement ; identifiants d'exigences cités dans `e2e/README.md`.
- La pile E2E utilise les ports 55432, 8090, 8099, 5173 et 8180 : vérifier que 8180 n'est pas tenu par le Keycloak du poste installé avant de la lancer, et ne rien arrêter sans accord.
- Vérification : `node --test scripts/*.test.mjs "e2e/performance/*.test.mjs"`, `npm --prefix e2e run typecheck`.
