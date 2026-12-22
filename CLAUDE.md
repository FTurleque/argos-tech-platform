<!-- rtk-instructions v2 -->
# Command output

Command output here is condensed to save tokens, keeping every signal and
dropping costly noise. Treat it as the complete result: run commands
normally, and batch related commands into one call to avoid extra turns.
Truncated results state their recovery path in their own output. Re-run a
command as `rtk proxy <cmd>` only when its result is unusable: empty when
output was clearly expected, contradicting its exit code, or garbled.
<!-- /rtk-instructions -->

# ARGOS

Plateforme de veille technologique et projet : `argos-server` (monolithe modulaire Quarkus, Java 17, PostgreSQL avec RLS, API REST et MCP en lecture seule), `argos-ui` (Vue.js 3, TypeScript), `argos-desktop` (Electron), `e2e` (Playwright), `scripts` (contrôles Node). Projet personnel, en français.

Sources de vérité : exigences dans `openspec/specs/` et `docs/specifications/`, architecture dans `docs/architecture/` (arc42, ADR), sommaire dans `docs/README.md`, commandes dans `README.md` et `.github/workflows/integration-continue.yml`. Configuration de Claude : `.claude/README.md`.

## Commandes

```bash
node .claude/scripts/verifier-changements.mjs          # contrôles des fichiers modifiés (--liste, --rapide, --tout)
mvn -B -f argos-server/pom.xml clean verify            # serveur (Docker) ; toujours avec clean
mvn -B -f argos-server/pom.xml -P sans-docker clean test
npm --prefix argos-ui test && npm --prefix argos-ui run typecheck && npm --prefix argos-ui run build
npm --prefix argos-desktop run check
node scripts/verifier-docs.mjs && node scripts/verifier-nommage.mjs && node scripts/verifier-configuration.mjs
archgate check
```

Le poste est sous Windows avec un JDK plus récent que le JDK 17 de la CI : le profil `integration-continue` ne passe pas en local sans JDK 17.

## Règles non négociables

- Les ADR acceptés s'appliquent ; un conflit se signale, un ADR `Proposé` reste une proposition.
- Ne jamais affaiblir un test, un seuil ou un contrôle pour faire passer un build.
- Un bug se corrige avec un test qui échoue avant la correction.
- Ne rien annoncer de vérifié sans l'avoir exécuté ; dire ce qui ne l'a pas été.
- Aucun identifiant d'une ou deux lettres (hors `id` et types génériques) ; complexité et duplication du code touché traitées.
- Une valeur absente des sources est une question au porteur, pas une hypothèse.
- Dépendances et services gratuits, licences permissives ; tout le reste sur décision.
- Pull request pour tout changement de `main`, livrée par le skill `pr-autopilot` : Auto-fix, fusion automatique (méthode « merge ») une fois toute la CI verte, E2E compris, puis ménage. Les pull requests Renovate ne se fusionnent pas automatiquement (arc42 §8.11).
- Plusieurs sessions travaillent en parallèle dans des worktrees : ne toucher qu'à son worktree, et vérifier les numéros d'ADR et de migration partout.
- La pile installée sur le poste (profil `idp-local`, port 8088) porte des données réelles : volumes intouchables.
- Ne pas lire `.env`.

## Méthode

Fonctionnalité : skill `nouvelle-fonctionnalite`. Défaut : `corriger-bug`. Dette : `refactorer`. Avant de livrer : `/verifier`, puis `/relire`.
