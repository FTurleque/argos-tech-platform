# Conception : corriger la dépendance vulnérable livrée avec le client desktop

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — dépendance transitive et contrôle de l'intégration continue.

## Contexte technique

Voir proposal.md, « Sources et preuves ». `electron-updater` n'est chargé que dans une application empaquetée [EXISTANT — `argos-desktop/src/main.js:393-401`] : les tests en développement ne suffisent pas à prouver la surcharge.

## Exigences couvertes

Aucune exigence nouvelle (`skip_specs: true`) ; NOT-08 reste tenue. Constat couvert : AUD-DEP-40 (D1 à D3).

## Objectifs et non-objectifs

**Objectifs :**
- `npm audit --omit=dev` sans vulnérabilité modérée ou plus pour le desktop et l'IHM.
- Un prochain avis modéré sur une dépendance livrée fait échouer la CI.

**Non-objectifs :**
- Traiter les avis de l'outillage de développement.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Client desktop | livrer `semver` corrigé | changer la recherche de version | modifié |
| `scripts/verifier-licences-npm.mjs` | refuser une dépendance livrée marquée de développement | signaler une dépendance facultative ou un pair installé pour l'outillage | modifié |
| Workflows GitHub Actions | deux seuils : livré et arbre complet | affaiblir le seuil `high` existant | modifiés |

## Modèle de domaine et invariants

- **INV-1** : les deux workflows emploient les mêmes valeurs de seuil.
- **INV-2** : aucune dépendance obligatoire livrée ne porte `dev` ou `devOptional` dans le `package-lock.json`.

## Traitements et interactions

Non applicable — aucun traitement nouveau.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

La surcharge ne vise que `semver` sous `electron-updater`. Les licences des dépendances livrées restent contrôlées par `scripts/verifier-licences-npm.mjs`.

## Gestion des erreurs et reprise

Un avis publié sans correctif disponible bloque les pull requests : la réponse est une surcharge, un remplacement ou une décision du porteur du projet, jamais une baisse du seuil.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Les clients installés gardent l'ancienne version jusqu'à une nouvelle publication. Retour arrière : revert du commit.

## Décisions, alternatives et compromis

### D1 — Surcharge ciblée de `semver`

- **Statut** : [DÉCISION — porteur du projet, 2026-12-22] ; forme : [PROPOSITION]
- **Choix** : `overrides` d'`argos-desktop/package.json` : `"electron-updater": { "semver": "^7.8.6" }`.
- **Justification** : correctif disponible dans la même version majeure, sans attendre `electron-updater`.
- **Alternatives écartées** : `npm audit fix --force` — rétrograde `electron-updater` ; attendre Renovate — aucune date ; surcharge globale — touche l'outillage sans besoin.
- **Compromis** : version hors de la plage déclarée ; à retirer quand `electron-updater` demandera une version corrigée.
- **ADR** : non.

### D2 — Seuil propre aux dépendances livrées

- **Statut** : règle : [DÉCISION — porteur du projet, 2026-12-22] ; forme : [PROPOSITION]
- **Choix** : variable `NPM_AUDIT_NIVEAU_LIVRE: moderate` et étape `npm audit --omit=dev --audit-level="$NPM_AUDIT_NIVEAU_LIVRE"` pour `argos-ui` et `argos-desktop`, avant l'étape existante, dans les deux workflows.
- **Justification** : ce qui est livré est jugé plus strictement que ce qui sert à construire.
- **Alternatives écartées** : `moderate` partout — la CI échouerait dès maintenant sur 13 avis d'outillage.
- **Compromis** : deux variables à garder égales entre les workflows (INV-1).
- **ADR** : non.

### D3 — Marques de développement du verrou

- **Statut** : [PROPOSITION]
- **Choix** : `scripts/verifier-licences-npm.mjs` compare les dépendances qu'il atteint depuis `dependencies` aux marques du verrou et échoue sur une dépendance obligatoire marquée `dev` ou `devOptional`.
- **Justification** : `npm audit --omit=dev` se fie à ces marques ; après la suppression de la copie imbriquée de `semver`, npm 11.16.0 laisse `dev` sur celle de la racine jusqu'à une seconde régénération du verrou. Le script calcule déjà l'ensemble livré, et la CI et la publication le lancent pour l'IHM et le desktop.
- **Alternatives écartées** : script séparé — referait le même parcours du verrou ; relecture du verrou — l'erreur passe inaperçue, l'audit restant vert.
- **Compromis** : une dépendance facultative ou un pair marqué `dev` n'est pas signalé, la marque y étant légitime quand seul l'outillage l'installe. `devOptional` est refusé comme marque fausse, bien que `npm audit --omit=dev` voie le paquet.
- **ADR** : non.

## Risques

- `semver` 7.8.6 incompatible avec `electron-updater` → essai sur une application emballée (tâche 1.3) avant livraison.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Constat | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| AUD-DEP-40 (dépendance) | commande | `npm audit --omit=dev --audit-level=moderate` : échec avant, succès après ; `npm ls semver` | faite |
| AUD-DEP-40 (comportement) | unitaire, poste | `argos-desktop/test/mise-a-jour.test.js` ; recherche de version dans une application emballée | faite |
| AUD-DEP-40 (seuil) | intégration continue | étape rouge avec l'ancien verrou, verte avec le nouveau | faite en local ; CI sur la pull request |
| AUD-DEP-40 (marques du verrou) | unitaire, commande | `scripts/verifier-licences-npm.test.mjs` ; script en échec sur le verrou marqué, vert sur le verrou régénéré | faite |

## Documentation durable impactée

- arc42 §8.11 (« `npm audit` », « Publication du client desktop ») ; `/docs/user/deploiement/synology-et-pc.md` (publication) ; `README.md` (vérifications locales) ; `.claude/rules/deploiement-configuration.md`.

## Questions ouvertes

Aucune.
