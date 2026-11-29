# Conception : typer le contrat de l'IHM contre l'OpenAPI

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — outillage de test et refactoring local de l'IHM ; seules les sections utiles sont remplies.

## Contexte technique

- [DÉCISION — porteur du projet, 2026-11-29, Q-1 et Q-2] Publication de `required`, `nullable` et des énumérations : changement séparé ultérieur (D4) ; les cinq classes REST sans appel de l'IHM sont API seule, consignées dans leurs fiches et listées par le test (D3).
- Contrat exécutable : `/q/openapi`, instantané normalisé `argos-ui/src/api/openapi.json` (clés triées), régénéré par `-Dargos.contrat.regenerer=true` [EXISTANT — `ContratClientIhmTest`].
- Test IHM actuel (`node --test`, sans dépendance) : extrait par expressions régulières les littéraux `/api/v1…` et les appels `appelerApi` / `getJson` / `postJson` de `src/api/*.ts`, vérifie chemin et méthode contre `paths` [EXISTANT — `tests/contrat-api.test.mjs`].
- Types : interfaces écrites à la main dans `src/api/*.ts` (modèles par domaine : `artiste.ts`, `impacts-modele.ts`, `inventaire-modele.ts`…) et `src/contenu/*.ts`, commentées « (schéma `Nom`) » ; `typescript` est déjà une dépendance de développement (`vue-tsc`) [EXISTANT].
- Schémas : 144 entrées dans `components.schemas` ; propriétés typées (`string`, `integer`, `boolean`, `array`, `$ref`), sans `required` ni énumérations pour les records Java observés (`AlerteVue`) [EXISTANT].

## Exigences couvertes

Non applicable — `skip_specs: true` ; constat traité : AUD-ARC-12 (et ses fusions AUD-QUA-13, AUD-TST-30), matrice de `tasks.md`.

## Objectifs et non-objectifs

**Objectifs :**
- Toute interface marquée d'un schéma est confrontée à ce schéma dans l'instantané.
- Tout schéma de corps échangé par un appel de l'IHM est décrit par au moins une interface marquée.
- Une seule interface source par schéma ; les vues réduites en dérivent.
- Les classes REST sans client de l'IHM sont listées explicitement par le test ; toute autre classe non appelée fait échouer le test.

**Non-objectifs :**
- Générer les types (décision du porteur du 2026-11-26).
- Vérifier l'optionalité et les unions : elles relèvent du changement séparé ultérieur qui les publiera [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- Donner un client IHM aux cinq classes API seule [DÉCISION — porteur du projet, 2026-11-29, Q-2].

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| IHM — client API (`argos-ui/src/api`) | interfaces marquées, une par schéma | dupliquer un schéma | modifié |
| IHM — couche contenu (`argos-ui/src/contenu`) | vues réduites dérivées (`Pick`, `Readonly`) | importer ce que `tests/architecture.test.mjs` lui interdit | modifié |
| Test de contrat de l'IHM | confronter types et schémas ; tenir la liste des classes API seule | dépendre du serveur en marche (l'instantané suffit) | modifié |
| Fiches de capacité (`docs/specifications`) | consigner « API seule » pour les cinq classes sans client | décrire un comportement nouveau | modifié (documentation) |

## Traitements et interactions

### DC-1 — Vérification d'une interface contre son schéma

Question : à partir de quoi le test décide-t-il qu'une interface suit le contrat ? Type : organigramme. Vue cible. Constat : AUD-ARC-12.

```mermaid
flowchart TD
    A["Interface exportée<br/>de src/api ou src/contenu"] --> B{"Marque<br/>(schéma `Nom`) ?"}
    B -- "non" --> L["Type local de l'IHM<br/>non vérifié"]
    B -- "oui" --> C{"Nom présent dans<br/>components.schemas ?"}
    C -- "non" --> E1["Échec : schéma inconnu"]
    C -- "oui" --> D{"Chaque propriété<br/>existe dans le schéma ?"}
    D -- "non" --> E2["Échec : propriété inconnue"]
    D -- "oui" --> F{"Types compatibles ?"}
    F -- "non" --> E3["Échec : type divergent"]
    F -- "oui" --> OK["Conforme<br/>(interface complète ou réduite)"]
```

La lecture des interfaces passe par l'API du compilateur TypeScript (déjà installé), pas par des expressions régulières : propriétés, types imbriqués et commentaires de documentation sont lus sur l'arbre syntaxique. Correspondance des types : `string` ↔ `string` (et les références `UUID`, `Instant`, `LocalDate` publiées comme chaînes) ; `number` ↔ `integer` / `number` ; `boolean` ↔ `boolean` ; `T[]` / `ReadonlyArray<T>` ↔ `array` ; interface marquée ↔ `$ref` du même nom ; union avec `null` admise (nullabilité non publiée).

## Décisions, alternatives et compromis

### D1 — Vérifier les types existants plutôt que les générer

- **Statut** : [DÉCISION] — porteur du projet, 2026-11-26 (`alimenter-inventaire-et-completer-ihm`, design.md D7).
- **Choix** : étendre le test de contrat aux corps, à partir des marques de schéma existantes.
- **Justification** : la décision est déjà prise ; les marques existent déjà sur la plupart des interfaces ; aucune dépendance nouvelle.
- **Alternatives écartées** : openapi-typescript en build — écarté par le porteur ; comparaison par expressions régulières — fragile sur les types imbriqués.
- **Compromis** : un type non marqué échappe à la vérification ; la règle de complétude (D2) borne ce risque.
- **ADR** : non : décision déjà tracée dans un changement archivé.

### D2 — Complétude par les opérations appelées

- **Statut** : [PROPOSITION]
- **Choix** : pour chaque appel recensé par le test actuel (chemin, méthode), les schémas `$ref` du corps de requête et de la réponse 2xx doivent être couverts par au moins une interface marquée.
- **Justification** : borne la vérification aux échanges réels de l'IHM, sans exiger une interface pour les 144 schémas.
- **Alternatives écartées** : une interface par schéma de l'instantané — oblige à typer des opérations que l'IHM n'appelle pas.
- **Compromis** : un appel construit dynamiquement (chemin non littéral) échappe au recensement, comme aujourd'hui.
- **ADR** : non.

### D3 — Classes REST sans client listées comme API seule

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-2] ; forme de la liste [PROPOSITION]
- **Choix** : le test de contrat tient une liste explicite des préfixes sans client de l'IHM — `/api/v1/veille-web`, `/api/v1/reglementaire`, `/api/v1/ops/sources`, `/api/v1/me/watch`, `/api/v1/invitations` — et échoue si un préfixe de premier niveau de l'instantané n'est ni appelé par l'IHM ni dans la liste, ou si un préfixe de la liste est appelé par l'IHM. Chaque fiche concernée porte la mention « API seule, sans client de l'IHM » avec la date de la décision.
- **Justification** : rend visible et voulu l'écart entre API et IHM, au lieu d'un oubli constaté par l'audit.
- **Alternatives écartées** : donner un client IHM à ces classes — écarté [DÉCISION — porteur du projet, 2026-11-29, Q-2] (changement de comportement).
- **Compromis** : liste à tenir ; `paginer-listes-restantes` pagine `me/watch` sans client IHM, la liste reste valable ; un futur client de `me/watch` retire l'entrée.
- **ADR** : non.

### D4 — Optionalité et énumérations reportées à un changement séparé

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1]
- **Choix** : ce changement confronte noms et types de base ; la publication de `required`, `nullable` et des énumérations dans `/q/openapi`, puis leur vérification par ce test, forment un changement séparé ultérieur.
- **Justification** : publier ces attributs change le contrat servi (côté serveur), hors d'un refactoring de l'IHM.
- **Alternatives écartées** : les publier dans ce changement — écarté [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- **Compromis** : unions et optionalité restent non vérifiées jusqu'à cette suite.
- **ADR** : non.

## Risques

- Le test révèle des divergences nombreuses → corrigées dans ce changement si elles sont de forme (nom, type), consignées et renvoyées à un changement fonctionnel si elles révèlent un défaut d'affichage.
- Marque de schéma ambiguë (records imbriqués Java publiés sous un nom composé, `ContenuAlerte.Element`) → le test utilise le nom exact de `components.schemas`, les marques sont corrigées.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés » (duplication HTTP d'AUD-QUA-13 déjà résorbée ; schéma servi sans `required` ni énumérations, reporté à la suite, D4).

## Stratégie de vérification

| Élément | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| Interfaces marquées conformes | contrat (node --test) | test de contrat étendu | à écrire |
| Détection d'une divergence | contrat | mutation locale : renommer une propriété de `AlerteVue` dans l'instantané → échec | à écrire |
| Complétude | contrat | retrait d'une marque → échec | à écrire |
| Classes API seule | contrat | appel fictif de `/api/v1/invitations` ajouté au client en local → échec ; préfixe retiré de la liste → échec | à écrire |
| Non-régression IHM | unitaire et composants | `npm --prefix argos-ui test`, `npm --prefix argos-ui run typecheck` | à exécuter |

## Documentation durable impactée

- arc42 §5.3 (ligne `API & Security` : forme des corps vérifiée), §8.4, §8.11 ; convention de marque `(schéma \`Nom\`)` dans arc42 §8.16.
- Fiches `veille-rss-web.md` (`/api/v1/veille-web`), `veille-reglementaire.md` (`/api/v1/reglementaire`), `collecte-avis-securite.md` (`/api/v1/ops/sources`), `abonnements-veille.md` (`/api/v1/me/watch`), `comptes-acces.md` (`/api/v1/invitations`) : mention « API seule » (D3).

## Questions ouvertes

Aucune : Q-1 et Q-2 sont tranchées le 2026-11-29 (D4, D3).
