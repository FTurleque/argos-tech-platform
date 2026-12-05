# Conception : revoir la navigation et les vignettes, ajouter « À propos »

**Niveau de conception** : allégée — IHM seule, sans donnée ni contrat serveur.

## Contexte technique

[EXISTANT] `argos-ui` : navigation dans `src/App.vue`, routes dans `src/router.ts` (historique « hash »), « Ma veille » et ses abonnements dans `src/views/VeilleView.vue`, profils dans `ProfilsVeilleView.vue` et `ProfilArtisteView.vue`, état du serveur dans `StatusView.vue`, éléments rendus par quatre mises en page sous `src/mises-en-page/` avec la rubrique commune `ASavoir.vue`. [EXISTANT] `argos-desktop/src/main.js` présente les réglages à l'IHM par `vueReglages()`.

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| AFF-08 | D1 | Non applicable |
| AFF-09 | D2 | Non applicable |
| PRF-18, ABO-13 | D3 | DC-1 |
| PRF-19, ART-07, ACC-07 | D3 | DC-1 |
| APR-01, APR-02 | D3, D4, D5 | DC-1 |

## Objectifs et non-objectifs

**Objectifs :** une navigation où chaque écran a un rôle ; des vignettes plus larges et plus courtes ; aucun contenu retiré de la veille.

**Non-objectifs :** refaire la composition des mises en page ; créer des abonnements depuis l'IHM ; modifier l'API.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `argos-ui` couche contenu et vues | routes, vues « Abonnements », « Profil », « À propos », texte du guide | filtrer ou retirer un élément de veille | modifié |
| `argos-ui` mises en page | colonnes bornées, repli de l'extrait | appeler l'API | modifié |
| `argos-desktop` | ajouter la version à la vue des réglages | ouvrir un canal IPC nouveau | modifié |

## Modèle de domaine et invariants

Non applicable — aucun modèle ne change.

## Traitements et interactions

DC-1 — Où mène chaque adresse ? Organigramme, cible, ACC-07, PRF-19, ABO-13, APR-01.

```mermaid
flowchart LR
  racine["#/"] --> veille["#/veille"]
  anciensProfils["#/veille/profils"] --> profil["#/profil"]
  ancienArtiste["#/profils/artiste"] --> profil
  rappel["#/profils/artiste/opportunites/{id}"] --> profil
  menuAbonnements["menu Abonnements"] --> abonnements["#/abonnements"]
  menuAPropos["menu À propos"] --> aPropos["#/a-propos (publique)"]
  veille --> garde{"session ouverte ?"}
  profil --> garde
  abonnements --> garde
  garde -- non --> connexion["#/connexion, vue demandée en retour"]
```

L'adresse d'une opportunité reste telle quelle : elle affiche la page « Profil » sans redirection.

## États et transitions

Non applicable — l'extrait n'a que les états replié et déplié, sans persistance.

## Contrats d'interface

| Élément | Valeur |
|---|---|
| API REST et MCP | aucun changement |
| IPC `argos:settings-get` et événement `argos:settings` | champ `version` (chaîne) ajouté à la vue des réglages |
| Adresses envoyées par le serveur | `/#/signaux/{id}`, `/#/espaces/{id}/radar`, `/#/profils/artiste/opportunites/{id}` inchangées |

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

La page « Profil » annule les lectures artiste en cours quand le profil artiste est désactivé, pour qu'une réponse tardive ne réaffiche pas ses sections.

## Sécurité et isolation

« À propos » est la seule vue publique avec la connexion et le refus de compte ; elle n'interroge que `GET /api/v1/system/info`, public. Le guide est un texte livré avec l'IHM, rendu comme texte : ni `v-html` ni ressource externe.

## Gestion des erreurs et reprise

Chaque vue nouvelle distingue le chargement, l'échec avec « Réessayer » et la liste vide.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable — aucune lecture nouvelle ; « Ma veille » en perd une (les abonnements restent lus pour nommer les origines).

## Compatibilité, migration et retour arrière

Le portail suit le serveur ; le client desktop embarque l'IHM et se reconstruit. Retour arrière : version précédente de l'image et de l'installeur.

## Décisions, alternatives et compromis

### D1 — Colonnes bornées en CSS

- **Statut** : [PROPOSITION]
- **Choix** : largeur minimale d'une colonne = le plus grand entre la largeur minimale actuelle de la mise en page et le tiers de la largeur disponible, gouttières déduites.
- **Justification** : borne à trois sans mesure en script ni point de rupture, et garde une colonne sur un téléphone.
- **Alternatives écartées** : `repeat(3, 1fr)` avec requêtes de conteneur — deux seuils à entretenir par mise en page.
- **Compromis** : la règle se répète dans quatre feuilles de style, avec une gouttière propre à chacune.
- **ADR** : non, décision locale.

### D2 — Repli de l'extrait par `line-clamp`

- **Statut** : [PROPOSITION]
- **Choix** : `ASavoir.vue` replie l'extrait en CSS sur quatre lignes et n'affiche le bouton que si le texte dépasse, mesuré après rendu et à chaque changement de largeur.
- **Justification** : le texte reste entier dans le document (AFF-02), les quatre mises en page en profitent.
- **Alternatives écartées** : couper le texte à un nombre de caractères — retire du contenu et ignore la largeur.
- **Compromis** : la mesure n’existe pas sous happy-dom ; l’apparition du bouton se prouve dans un navigateur.
- **ADR** : non.

### D3 — Routes et pages

- **Statut** : [PROPOSITION]
- **Choix** : `#/profil`, `#/abonnements`, `#/a-propos` ; redirections depuis `#/`, `#/veille/profils` et `#/profils/artiste`. La page « Profil » compose le choix des profils et un bloc artiste monté seulement si le profil est actif ou si une opportunité est demandée.
- **Justification** : les adresses déjà envoyées ou mémorisées restent valables.
- **Alternatives écartées** : garder la page artiste à part sous le nom « Profil » — le choix des profils n'aurait plus d'entrée de menu.
- **Compromis** : une adresse d'opportunité garde son préfixe `profils/artiste`.
- **ADR** : non.

### D4 — Version du client par la vue des réglages

- **Statut** : [PROPOSITION]
- **Choix** : `vueReglages()` rend `app.getVersion()`.
- **Alternatives écartées** : un canal IPC dédié — surface supplémentaire pour une chaîne.
- **ADR** : non.

### D5 — Guide en données, pas en Markdown

- **Statut** : [PROPOSITION]
- **Choix** : rubriques du guide dans `src/contenu/guide.ts` (titre, adresse du menu, paragraphes), rendues par la page « À propos » ; un test exige une rubrique par entrée de navigation.
- **Justification** : aucune dépendance ni rendu HTML ; un menu ajouté sans rubrique fait échouer le test.
- **Alternatives écartées** : Markdown rendu à l'exécution — dépendance et HTML injecté.
- **ADR** : non.

## Risques

- Le guide vieillit quand un écran change → le test couvre les entrées de menu, pas le détail des actions ; la relecture reste nécessaire.
- Des parcours E2E partent de la vue « État » → ils sont repris sur « À propos ».

## Écarts code / tests / specs / documentation

Voir la proposition.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AFF-08 | E2E de mise en page | banc `e2e/accessibilite` : éléments par ligne de 768 à 2560 px, empilement à 320 et 375 px | vert (2026-12-05) |
| AFF-09 | composant et navigateur | vitest (bouton, état annoncé) et banc | vert (2026-12-05) |
| PRF-18, PRF-19, ABO-13, APR-01, APR-02, ART-07 | composant | vitest sur les vues | vert (2026-12-05) |
| ACC-07-S5, -S6 | unitaire et E2E | `tests/garde.test.mjs`, `e2e/tests/connexion.spec.ts` | unitaire vert (2026-12-05) ; E2E à exécuter en CI |
| Version du client | unitaire | `argos-desktop` `node --test` | vert (2026-12-05) |

## Documentation durable impactée

Fiches des capacités citées, arc42 §5.4.1, inventaire des diagrammes, `e2e/README.md` si un parcours change de point de départ.

## Questions ouvertes

Aucune.
