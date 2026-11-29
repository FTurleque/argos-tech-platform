# Proposition : Fiabiliser l'outillage du client de poste et de la CI

## Why — Pourquoi

Trois faiblesses d'outillage relevées par l'audit du 2026-11-28 laissent passer des erreurs sans les signaler [EXISTANT — `/docs/audit/2026-11-28/findings.md`, AUD-QUA-27, AUD-DEP-31, AUD-TST-32 ; preuves relues le 2026-11-29] :

- `argos-desktop` est vérifié par `tsc` en `checkJs` non strict : les paramètres des gestionnaires IPC, de la connexion et du preload (frontière de sécurité Electron) restent implicitement `any`. L'audit compte 125 erreurs en mode strict, et la « strictness progressive » décidée le 2026-11-24 n'a ni échéance ni compteur (AUD-QUA-27).
- La version de Keycloak de la campagne e2e (`e2e/compose.image.yaml`) n'est pas suivie par Renovate : après une montée de version de `compose.yaml`, la CI continue de tester l'ancienne (AUD-DEP-31).
- `ContratClientIhmTest` échoue sur un poste Windows avec `core.autocrlf=true` : l'instantané `argos-ui/src/api/openapi.json` est extrait en CRLF et comparé au contrat servi en LF (AUD-TST-32).

Le sprint 2 fixe le critère de sortie : `argos-desktop` passe `tsc` en mode strict ; la version de Keycloak de l'e2e est suivie par Renovate ; la suite serveur passe sur un poste Windows avec `core.autocrlf=true` (fins de ligne fixées par `.gitattributes`) [EXIGENCE — `/docs/audit/2026-11-28/sprints.md`, « Sprint 2 », critère de sortie].

## What Changes — Changements

- `argos-desktop` : `strict: true` complet dans ce changement ; toutes les erreurs strictes sont corrigées, d'abord par annotations JSDoc (en priorité `preload.js`, `canaux.js`, `connexion.js`, `main.js`), et `npm run check` exécute `tsc` en mode strict [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1]. Aucun compteur ni période de transition.
- `renovate.json` : la règle de version de Keycloak couvre aussi `e2e/compose.image.yaml`.
- `.gitattributes` : fins de ligne LF imposées aux fichiers JSON (au moins l'instantané du contrat de l'IHM), puis renormalisation du dépôt.
- Aucun comportement applicatif modifié ; aucune exigence ajoutée (`skip_specs: true`).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — changement d'outillage, sans comportement nouveau.

### Modified Capabilities — Capacités modifiées

Non applicable — aucune exigence ne change ; `skip_specs: true` dans `.openspec.yaml`.

## Périmètre

### Inclus

- `argos-desktop/tsconfig.json`, annotations JSDoc de `argos-desktop/src/` et `argos-desktop/scripts/`, script `check` de `argos-desktop/package.json`.
- `renovate.json` (gestionnaire `regex` de la version de Keycloak).
- `.gitattributes` racine et renormalisation des fichiers concernés.
- arc42 §8 (« Typage ») et §8.11 ou §8.12 (veille des dépendances), si le texte change.

### Exclu

- Les fichiers `*.http` des réponses enregistrées (`argos-server/src/test/resources/fixtures/scm/enregistrees/.gitattributes` : `-text`) : leurs octets CRLF sont voulus et ne doivent pas être renormalisés.
- La normalisation `\r\n` dans le test lui-même : alternative de l'audit écartée au profit de la source (design.md, D3).
- La chaîne de publication du desktop : changement `securiser-publication-desktop`. Les deux changements touchent `argos-desktop/src/` : l'ordre de fusion est à coordonner (design.md, « Risques »).
- Aucune migration de base.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Mainteneur (poste Windows) | Exécute la suite serveur sans échec dû aux fins de ligne | [EXIGENCE — `/docs/audit/2026-11-28/sprints.md`] |
| Renovate | Ouvre une seule pull request couvrant toutes les occurrences de la version de Keycloak | [PROPOSITION] |
| Porteur du projet | A tranché Q-1 le 2026-11-29 : mode strict complet dans ce changement | [DÉCISION] |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| `allowJs`, `checkJs`, `strict: false` | [EXISTANT] | `argos-desktop/tsconfig.json` |
| Strictness progressive décidée, sans échéance | [DÉCISION] | `/docs/architecture/arc42/08-concepts-transverses.md`, paragraphe « Typage » ([DÉCISION] du porteur, 2026-11-24) |
| 125 erreurs en mode strict (dont `connexion.js` 33, `canaux.js` 15, `preload.js` 13, `main.js` 9) | [EXISTANT] | `/docs/audit/2026-11-28/findings.md`, AUD-QUA-27 (mesure de l'audit, non rejouée le 2026-11-29 : TypeScript absent des `node_modules` locaux) |
| Annoter puis activer `noImplicitAny`, compteur décroissant dans `npm run check` | [PROPOSITION] | AUD-QUA-27, action — écartée au profit du mode strict complet (Q-1) |
| Keycloak `26.7.4` en dur dans `e2e/compose.image.yaml:17` | [EXISTANT] | `e2e/compose.image.yaml:17` |
| Gestionnaires `regex` limités à `compose.yaml` et `.env.example` | [EXISTANT] | `renovate.json:12`, `:22` |
| Ajouter `compose.image.yaml` aux motifs de fichiers | [PROPOSITION] | AUD-DEP-31, action |
| Lecture de l'instantané sans normalisation des fins de ligne | [EXISTANT] | `argos-server/src/test/java/io/argos/api/ContratClientIhmTest.java:61-62` |
| `.gitattributes` racine : seule règle `*.sh text eol=lf` | [EXISTANT] | `.gitattributes:1` |
| `core.autocrlf=true` sur le poste du mainteneur ; instantané en LF dans l'index, CRLF dans la copie de travail | [EXISTANT] | `git config core.autocrlf` → `true` ; `git ls-files --eol argos-ui/src/api/openapi.json` → `i/lf w/crlf` (2026-11-29) |
| `*.json text eol=lf` puis `git add --renormalize` | [PROPOSITION] | AUD-TST-32, action |
| `strict: true` complet dans ce changement, toutes les erreurs corrigées ; `noImplicitAny` puis compteur écarté | [DÉCISION] | porteur du projet, 2026-11-29, Q-1 |

## Écarts constatés

- AUD-TST-32 affirme que `.gitattributes:1` est « la seule règle » : un second fichier, `argos-server/src/test/resources/fixtures/scm/enregistrees/.gitattributes`, fixe `*.http -text`. Le constat tient pour les JSON ; la nouvelle règle ne doit pas toucher ces fixtures.
- AUD-TST-32 cite la comparaison à `ContratClientIhmTest.java:62` : la lecture est à `:61`, l'assertion à `:62` ; le constat tient.
- AUD-QUA-27 : nombre de 125 erreurs non rejoué (dépendances de développement non installées sur le poste) ; à remesurer en tâche 1.1.
- arc42 §8 (« Typage ») décrit `argos-desktop` en mode non strict, avec une strictness progressive (décision du porteur du 2026-11-24) : le texte suit la décision du mode strict complet [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] (tâche 1.5).

## Impact

- **Composants** (noms de arc42 §5) : Client desktop Electron (annotations seules, aucun comportement modifié) ; outillage de dépôt (Renovate, `.gitattributes`).
- **Contrats d'interface** : aucun.
- **Données et persistance** : aucune ; aucune migration.
- **Sécurité, confidentialité, droits** : typage de la frontière IPC et du preload (détection à la compilation d'une forme de message erronée).
- **Exploitation et observabilité** : campagne e2e alignée sur la version de Keycloak déployée.
- **Documentation durable à mettre à jour** : arc42 §8 (« Typage »), §8.11 ou §8.12 (veille des dépendances), README racine (« Vérifications locales ») si la commande de typage change.
- **ADR** : aucun nouvel ADR ; la décision de strictness progressive (arc42 §8, porteur, 2026-11-24) est remplacée par le mode strict complet [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1].

## Conception requise

Allégée : outillage sans comportement nouveau ; seules les décisions d'outillage (D1 à D3) et leurs vérifications sont décrites.

## Questions ouvertes

Aucune : Q-1 est tranchée par le porteur du projet le 2026-11-29.

| ID | Question | Réponse consignée | Destinataire |
|---|---|---|---|
| Q-1 | Passage au mode strict : **A** — `strict: true` complet dans ce changement (critère de sortie du sprint 2) ; **B** — `noImplicitAny` d'abord (erreurs majoritaires de l'audit), puis compteur décroissant des erreurs strictes restantes avec une échéance à fixer par le porteur. | tranchée [DÉCISION — porteur du projet, 2026-11-29, Q-1 ; design.md, D1] : option A, `strict: true` complet dans ce changement, toutes les erreurs strictes corrigées ; option B (`noImplicitAny` puis compteur décroissant) écartée | porteur du projet |
