---
id: ARCH-0023
title: "Séparer le contenu de la mise en page et laisser chaque utilisateur choisir la sienne"
domain: architecture
rules: false
---

# Séparer le contenu de la mise en page et laisser chaque utilisateur choisir la sienne

- **Statut** : Accepté
- **Date** : 2026-11-18 (acceptation ; proposition du 2026-11-15)
- **Décideurs** : porteur du projet (acceptation du 2026-11-18)
- **Remplace** : —
- **Remplacé par** : —

## Context

L'IHM est unique : le portail Vue.js 3 ([GEN-0019](GEN-0019-stack-java17-quarkus-vue3-postgresql.md)), repris par le client desktop ([ARCH-0061](ARCH-0061-client-desktop-electron.md)). Le porteur du projet souhaite une IHM « plus jolie et qui ne fasse pas penser au travail », et demande que **chaque utilisateur puisse choisir sa mise en page**. Quatre mises en page ont été maquettées le 2026-11-15 et sont retenues pour démarrer :

| Mise en page | Esprit |
|---|---|
| `classique` | application de travail : menu latéral, filtres, listes |
| `journal` | quotidien contemporain : une, rubriques, colonnes |
| `fantaisie` | magazine décalé et coloré |
| `gazette` | presse imprimée du XIXᵉ siècle : papier vieilli, gothique, avis de recherche |

Les quatre affichent **les mêmes informations** ; seules la présentation et la structure de la page changent. D'autres mises en page viendront plus tard.

Contraintes : le contenu et les droits ne dépendent jamais de l'affichage ([BE-0058](BE-0058-veille-des-vulnerabilites-modele-osv-sbom-correlation.md), [SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)) ; les mentions « résumé IA » restent visibles partout (dossier v2.4 §A.3) ; le desktop interdit les ressources distantes par sa politique de sécurité du contenu ([ARCH-0061](ARCH-0061-client-desktop-electron.md)).

### Critères de décision

1. Ajouter une mise en page sans toucher au serveur, à l'API ni au code des autres mises en page.
2. Contenu, droits et mentions identiques quelle que soit la mise en page.
3. Choix enregistré par utilisateur et partagé entre le portail web et le desktop.
4. Accessibilité tenue dans chaque mise en page.
5. Fonctionnement sans ressource externe (intranet, desktop).

### Alternatives

- **Option A — Couche de contenu commune et mises en page enregistrées dans un catalogue** (retenue) : l'IHM est découpée en une couche **contenu** (appels API, droits, tri, construction de modèles de vue : une, rubriques, articles, agenda) et une couche **mise en page** (composants Vue propres à chaque style) ; chaque mise en page est un module déclaré dans un catalogue (identifiant, nom, description, aperçu, polices, jetons de couleur). Avantages : ajout d'une mise en page = un nouveau module ; aucune duplication de logique ; contenu testable une seule fois. Inconvénients : discipline de découpage à tenir ; chaque mise en page doit couvrir tous les modèles de vue. Coût moyen au départ, faible ensuite.
- **Option B — Thèmes purement graphiques (feuilles de style et jetons)** — écartée : très simple, mais elle ne permet pas les structures différentes maquettées (une de journal, avis de recherche, colonnes) et ne répond pas à la demande.
- **Option C — Une IHM complète par style** — écartée : liberté totale, mais la logique serait dupliquée quatre fois, avec des divergences de contenu et de droits ; elle viole le critère 2.

## Decision

**Option A retenue.**

1. `argos-ui` sépare une couche contenu et une couche mise en page. Une mise en page ne fait aucun appel réseau et n'applique aucune règle de droits : elle reçoit des modèles de vue déjà filtrés.
2. Les quatre mises en page initiales sont `classique` (par défaut), `journal`, `fantaisie` et `gazette`.
3. Le choix est une **préférence utilisateur** enregistrée par le serveur (module `workspace`), donc identique sur le web et le desktop. Sans choix, ou si la mise en page choisie est retirée, `classique` s'applique.
4. Chaque mise en page affiche les mentions obligatoires (résumé IA, sources, niveau de confiance), fournies par la couche contenu sous forme de composants communs qu'elle ne peut pas omettre.
5. Les polices sont embarquées dans l'application (aucun appel à un service de polices externe). Elles doivent être sous licence compatible avec [GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md) ; les polices maquettées sont sous SIL Open Font License, à vérifier une par une à l'introduction.
6. Chaque mise en page est soumise au même contrôle d'accessibilité avant d'entrer au catalogue.

Périmètre : `argos-ui/` et la préférence d'affichage du module `workspace`. Les noms de mise en page sont des identifiants techniques ; les libellés affichés pourront évoluer.

## Do's and Don'ts

### Do
- Recevoir dans une mise en page des modèles de vue déjà filtrés par la couche contenu.
- Afficher dans chaque mise en page les mentions obligatoires (résumé IA, sources, niveau de confiance) par les composants communs de la couche contenu.
- Enregistrer le choix de mise en page comme préférence utilisateur côté serveur (module `workspace`) et appliquer `classique` sans choix ou si la mise en page choisie est retirée.
- Embarquer les polices dans l'application, sous licence compatible avec [GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md), vérifiée une par une à l'introduction.
- Soumettre chaque mise en page au même contrôle d'accessibilité avant son entrée au catalogue.
- Décliner chaque nouvel écran fonctionnel dans toutes les mises en page du catalogue.

### Don't
- Ne pas faire d'appel réseau depuis une mise en page ni importer le client API (`src/api`).
- Ne pas appliquer de règle de droits dans une mise en page.
- Ne pas omettre ni tronquer les mentions obligatoires, quelle que soit la densité du contenu.
- Ne pas appeler un service de polices externe.
- Ne pas faire dépendre le contenu ou les droits de la mise en page.

## Consequences

### Positive
- L'IHM peut changer de ton sans risque pour le contenu ni pour les droits.
- Les nouvelles mises en page deviennent un travail purement front-end.
- Un même utilisateur retrouve sa mise en page sur tous ses postes.

### Negative
- Chaque nouvel écran fonctionnel doit être décliné dans toutes les mises en page du catalogue.
- Le poids de l'IHM augmente avec les polices embarquées.
- Le contenu peut être plus ou moins condensé selon la mise en page, mais jamais tronqué de ses mentions obligatoires (compromis).

### Risks
- Aucun risque n'est consigné dans la source de cette décision.

## Compliance and Enforcement

### Automated Enforcement
- `argos-ui/tests/architecture.test.mjs` (lancé par `npm --prefix argos-ui test`) : la couche `src/mises-en-page` ne fait aucun appel réseau et n'importe que `vue`, les feuilles de polices embarquées `@fontsource/<famille>/latin-<graisse>[-italic].css`, ses propres fichiers (dont `modele.ts`) et `src/contenu/MentionsObligatoires.vue` ; le client API (`src/api`) lui est interdit ; chaque mise en page (`<dossier>/MiseEnPage*.vue`) affiche chaque élément avec `MentionsObligatoires`.
- Hook `.claude/hooks/controle-apres-ecriture.mjs` (PostToolUse des outils d'écriture) : signale tout `fetch`, `XMLHttpRequest`, `WebSocket`, `EventSource` ou `sendBeacon` écrit sous `argos-ui/src/mises-en-page/`.
- `argos-ui/tests/mises-en-page.test.mjs` : rendu des quatre mises en page sur un même jeu de données (exigence AFF-02, chaque élément restitué une fois, dans l'ordre reçu) et contrôles d'accessibilité scriptés sur le HTML produit (AFF-05) ; le sélecteur central renvoie `classique` pour un identifiant inconnu.
- `argos-ui/tests/contrastes.test.mjs` : chaque couple texte/fond de chaque palette atteint 4,5:1 (texte) ou 3:1 (grand texte, composant, focus), en variante claire et sombre ; `e2e/accessibilite/` mesure le contraste rendu dans un navigateur.
- `scripts/verifier-licences-npm.mjs` (job de l'intégration continue) : n'admet que des licences permissives, dont `OFL-1.1` pour les polices ; les licences des polices sont listées dans `argos-ui/NOTICE`.

### Manual Enforcement
- La revue vérifie que le choix de mise en page est enregistré par le serveur et partagé entre le web et le desktop, qu'une nouvelle mise en page est déclarée au catalogue et couvre tous les modèles de vue, et que chaque licence de police nouvelle est vérifiée.
- Validation de la décision : bascule entre les quatre mises en page sur un même jeu de données, contenu comparé automatiquement ; audit d'accessibilité de chaque mise en page ; préférence modifiée sur le web puis constatée dans le desktop.

## References

- Exigences : `AFF-01` à `AFF-05` (changement OpenSpec `personnaliser-profils-et-affichage`)
- Diagrammes : fiche [`/docs/specifications/affichage-personnalise.md`](../../specifications/affichage-personnalise.md) (DF-AFF-1)
- Fichiers source : `argos-ui/` ; maquettes : artefact « ARGOS desktop — maquettes des écrans »
- Décisions liées : [GEN-0019](GEN-0019-stack-java17-quarkus-vue3-postgresql.md), [ARCH-0061](ARCH-0061-client-desktop-electron.md), [GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md), [SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md), [BE-0058](BE-0058-veille-des-vulnerabilites-modele-osv-sbom-correlation.md)
