---
paths:
  - "argos-ui/**"
---

# IHM Vue.js 3 (argos-ui)

Références : ADR-0019, ADR-0023, ADR-0033, [arc42 §5.4.1](../../docs/architecture/arc42/05-vue-blocs.md).

- Deux couches : `src/contenu` et `src/views` appellent l'API et construisent les modèles de vue avec leurs mentions obligatoires ; `src/mises-en-page` ne fait que présenter (aucun appel réseau, aucun import hors de la couche : `tests/architecture.test.mjs`).
- Les quatre mises en page reçoivent le même modèle (`mises-en-page/modele.ts`) et n'omettent aucun élément ni aucune mention.
- Statuts HTTP : constantes de `src/api/statuts-http.ts`, jamais un nombre en dur (`tests/statuts-http.test.mjs`).
- `src/api/openapi.json` est généré par le serveur : ne pas l'éditer. Régénération : `mvn -f argos-server/pom.xml clean test -Dtest=ContratClientIhmTest -Dargos.contrat.regenerer=true`.
- Une interface qui décrit un schéma de l'API porte dans son commentaire la marque « (schéma `Nom`) » (`tests/contrat-types.test.mjs`, arc42 §8.16) ; chaque chemin appelé existe dans le contrat (`tests/contrat-api.test.mjs`).
- Session : jetons en mémoire seulement ; seuls `session/session.ts` (demande transitoire de connexion) et `contenu/suivi-poste.ts` touchent au stockage du navigateur ; aucun cookie (`tests/securite-session.test.mjs`).
- Contenu externe collecté : texte échappé par Vue. Aucun `v-html` dans l'IHM (même test).
- Accessibilité (RGAA) : contrastes, clavier, focus visible, noms accessibles, lecture à 320 px sans défilement horizontal.
- Un élément qui peut être retiré pendant qu'il porte le focus (bouton, lien, bandeau) cède le focus à une cible choisie avec le porteur ; les replis communs sont dans `src/focus.ts`.
- Un test de focus sous happy-dom vérifie aussi le `tabindex` de la cible : happy-dom focalise n'importe quel élément, un navigateur ne focalise un titre ou un paragraphe que s'il en porte un.
- Aucune adresse de serveur figée au build ; aucune requête hors du serveur et de l'émetteur OIDC ; polices embarquées.
- Un geste, un libellé ou une restriction d'une page se décrit aussi dans le guide (`src/contenu/guide.ts`) : les tests ne contrôlent que la liste des entrées de menu.
- TypeScript strict, sans `// @ts-ignore` ni `any` de contournement.
- Une dépendance npm livrée a une licence permissive : `node scripts/verifier-licences-npm.mjs --paquet argos-ui`.
- Vérification : `npm --prefix argos-ui test`, `npm --prefix argos-ui run typecheck`, `npm --prefix argos-ui run build`.
