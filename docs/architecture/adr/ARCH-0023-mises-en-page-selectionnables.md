---
id: ARCH-0023
title: "Séparer le contenu de la mise en page et laisser chaque utilisateur choisir la sienne"
domain: architecture
rules: false
---

# Séparer le contenu de la mise en page et laisser chaque utilisateur choisir la sienne

## Context

Le portail Vue.js 3 ([GEN-0019](GEN-0019-stack-java17-quarkus-vue3-postgresql.md)) sert aussi d'IHM au client desktop ([ARCH-0061](ARCH-0061-client-desktop-electron.md)). Le porteur veut une IHM « plus jolie et qui ne fasse pas penser au travail » et demande que chaque utilisateur choisisse sa mise en page. Quatre mises en page, maquettées le 2026-11-15, affichent les mêmes informations avec une structure de page différente ; d'autres viendront.

| Mise en page | Esprit |
|---|---|
| `classique` | application de travail : menu latéral, filtres, listes |
| `journal` | quotidien contemporain : une, rubriques, colonnes |
| `fantaisie` | magazine décalé et coloré |
| `gazette` | presse imprimée du XIXᵉ siècle |

Le contenu et les droits ne dépendent jamais de l'affichage ([SEC-0055](SEC-0055-isolation-des-donnees-roles-rbac-et-rls.md)), la mention « résumé IA » reste visible partout (dossier v2.4 §A.3) et le desktop interdit les ressources distantes.

### Critères de décision

1. Contenu, droits et mentions identiques dans toutes les mises en page (critère décisif).
2. Une mise en page s'ajoute sans toucher au serveur, à l'API ni aux autres.
3. Choix enregistré par utilisateur, partagé entre le web et le desktop.
4. Accessibilité tenue dans chaque mise en page.
5. Aucune ressource externe.

### Alternatives

- **Thèmes graphiques seuls (feuilles de style et jetons)** — très simples, mais incapables de produire une une de journal ou des colonnes. Étudiée à l'époque (2026-11-15).
- **Une IHM complète par style** — liberté totale, mais logique copiée quatre fois, donc divergences de contenu et de droits. Étudiée à l'époque (2026-11-15).

## Decision

**Statut : acceptée (2026-11-18).** Porteur du projet.

`argos-ui` sépare une couche **contenu** (appels à l'API, droits, tri, modèles de vue) d'une couche **mise en page** (composants Vue d'un style), et déclare chaque mise en page dans un catalogue. C'est la seule option qui permet des structures de page différentes sans copier la logique.

1. Une mise en page ne fait aucun appel réseau et n'applique aucune règle de droits : elle reçoit des modèles de vue déjà filtrés.
2. Le catalogue initial est `classique` (par défaut), `journal`, `fantaisie` et `gazette`.
3. Le choix est une préférence du compte, enregistrée par le serveur (module `workspace`). Sans choix, ou si la mise en page est retirée, `classique` s'applique.
4. Les mentions obligatoires (résumé IA, sources, niveau de confiance) sont des composants communs de la couche contenu, qu'une mise en page ne peut pas omettre.
5. Les polices sont embarquées, sous une licence compatible avec [GEN-0062](GEN-0062-produit-ouvert-licence-et-titularite.md), vérifiée une par une à l'introduction.
6. Une mise en page passe le même contrôle d'accessibilité que les autres avant d'entrer au catalogue.

Périmètre : `argos-ui/` et la préférence d'affichage du module `workspace`. Hors périmètre : les libellés affichés, qui peuvent évoluer.

## Do's and Don'ts

### Do
- Calculer dans la couche contenu tout ce qu'une mise en page affiche.
- Décliner un nouvel écran fonctionnel dans toutes les mises en page du catalogue.

### Don't
- Ne pas importer `src/api` ni appeler le réseau depuis `src/mises-en-page`.
- Ne pas tronquer une mention obligatoire, quelle que soit la densité de la page.
- Ne pas charger une police depuis un service externe.

## Consequences

### Positive
- L'IHM change de ton sans risque pour le contenu ni pour les droits.
- Une mise en page de plus est un travail d'IHM seulement.
- Un utilisateur retrouve la sienne sur tous ses postes.

### Negative
- Chaque nouvel écran fonctionnel coûte autant de déclinaisons qu'il y a de mises en page.
- Les polices embarquées alourdissent l'IHM.
- La densité du contenu varie d'une mise en page à l'autre.

### Risks
- Les mises en page peuvent diverger à mesure que leur nombre croît ; les tests de parité le détectent. Un coût de déclinaison jugé trop lourd rouvre la taille du catalogue.

### Réversibilité
Retirer une mise en page du catalogue suffit : ses utilisateurs reviennent à `classique`. La couche contenu reste utile avec une seule mise en page.

## Compliance and Enforcement

### Automated Enforcement
- `argos-ui/tests/architecture.test.mjs` : imports et appels réseau interdits à la couche mise en page, mentions obligatoires présentes.
- `argos-ui/tests/mises-en-page.test.mjs` : même contenu dans les quatre mises en page (AFF-02), accessibilité du HTML produit (AFF-05), repli sur `classique`.
- `argos-ui/tests/contrastes.test.mjs` et `e2e/accessibilite/` : contrastes des palettes et du rendu.
- `scripts/verifier-licences-npm.mjs` : licences permissives, `OFL-1.1` comprise pour les polices.
- `.claude/hooks/controle-apres-ecriture.mjs` signale un appel réseau écrit sous `argos-ui/src/mises-en-page/`.

### Manual Enforcement
- La revue vérifie qu'une nouvelle mise en page est déclarée au catalogue, couvre tous les modèles de vue et n'emploie que des polices à la licence vérifiée.

## References

- Changement OpenSpec : `personnaliser-profils-et-affichage` ; exigences AFF-01 à AFF-05 ([`affichage-personnalise`](../../specifications/affichage-personnalise.md))
- Vues arc42 : [§5.4 Personnalisation](../arc42/05-vue-blocs.md#54-personnalisation)
- Étude ou PR : [audit d'accessibilité des mises en page](../quality/audit-accessibilite-mises-en-page.md)
- Remplace : — · Remplacé par : —
