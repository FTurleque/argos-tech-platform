# Conception : nommer « Profils » la page des profils

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — un titre de page de l'IHM ; seules les sections utiles sont remplies.

## Contexte technique

- L'entrée « Profils » du menu de paramétrage mène à `/profil` [EXISTANT — `argos-ui/src/contenu/navigation.ts:72`].
- `ProfilView` compose la page : `ChoixProfils`, qui porte le titre de niveau 1, puis `BlocArtiste` sous condition [EXISTANT — `argos-ui/src/views/ProfilView.vue`].
- Les adresses `#/veille/profils` et `#/profils/artiste` mènent à la même page (PRF-19-S3).

## Exigences couvertes

| Exigence | Fait du code | Preuve |
|---|---|---|
| PRF-19 | l'entrée du menu et le titre de la page sont « Profils » | `argos-ui/src/contenu/navigation.ts:72` ; `argos-ui/src/views/profil/ChoixProfils.vue:73` |

## Vues du changement

| Vue | Type réel | DC | Question traitée | Parties montrées | Exigences | Destination durable |
|---|---|---|---|---|---|---|
| Composants | flowchart (composants, stéréotypes C4) | Non applicable — niveau « allégée » ; aucune dépendance de l'IHM ne change | | | | |
| Séquence nominale et refus | sequenceDiagram (UML) | DC-1, « Traitements et interactions » | Quel composant donne son titre à la page ouverte par l'entrée « Profils » ? | IHM | PRF-19 | aucune : la fiche garde DF-PRF-4 |
| Activité ou décision | flowchart (activité) | Non applicable — aucune règle de décision | | | | |
| Domaine | classDiagram (UML) | Non applicable — aucun modèle, port ni record public | | | | |
| États | stateDiagram-v2 (UML) | Non applicable — aucun cycle de vie | | | | |
| Persistance | erDiagram (entité-relation) | Non applicable — aucune donnée | | | | |
| Paquets | flowchart (paquets) | Non applicable — aucun module du serveur touché | | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable — ni acteur, ni écran, ni route nouveaux | | | | |
| Déploiement | flowchart (déploiement, stéréotypes C4) | Non applicable — ni conteneur, ni réseau, ni volume, ni port | | | | |

## Objectifs et non-objectifs

- Objectif : un seul libellé, « Profils », pour l'entrée du menu, le titre de la page et PRF-19.
- Non-objectif : renommer la vue `ProfilView`, ses adresses ou les libellés qui désignent un seul profil.

## Composants impactés, responsabilités et frontières

`ChoixProfils` porte le titre de la page ; aucun autre composant ne change de responsabilité.

## Modèle de domaine et invariants

Non applicable — aucun modèle.

## Traitements et interactions

### DC-1 — Quel composant donne son titre à la page ouverte par l'entrée « Profils » ?

- **Type** : sequenceDiagram (UML). **Exigence** : PRF-19 (S1, S3).

```mermaid
sequenceDiagram
    actor Utilisateur
    participant Menu as Menu de paramétrage (navigation.ts)
    participant Routeur as Routeur (router.ts)
    participant Page as ProfilView
    participant Choix as ChoixProfils
    Utilisateur->>Menu: choisit l'entrée « Profils »
    Menu->>Routeur: adresse /profil
    Routeur->>Page: affiche la vue
    Page->>Choix: compose la première section
    Choix-->>Utilisateur: titre de niveau 1 « Profils »
    alt adresse #/veille/profils ou #/profils/artiste
        Utilisateur->>Routeur: ouvre l'ancienne adresse
        Routeur->>Page: affiche la même vue
        Choix-->>Utilisateur: titre de niveau 1 « Profils »
    end
```

Le titre vient de `ChoixProfils`, quelle que soit l'adresse d'entrée. Aucun refus : la page ne dépend d'aucune réponse du serveur pour son titre.

## Règles de décision

Non applicable — aucune.

## Acteurs et cas d'utilisation

Non applicable — aucun acteur ni écran nouveau.

## États et transitions

Non applicable — aucun.

## Contrats d'interface

Non applicable — ni route, ni outil MCP, ni canal IPC.

## Persistance et intégrité

Non applicable — aucune donnée.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Non applicable — aucun droit ni donnée ne change.

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Le client desktop installé garde le titre « Profil » jusqu'à sa prochaine version ; aucune rupture de contrat. Retour arrière : rétablir le titre.

## Déploiement et systèmes externes

Non applicable.

## Recherche dans l'existant

Les occurrences de « Profil » qui nomment la page sont dans `ChoixProfils.vue`, les commentaires de `ProfilView.vue` et `BlocArtiste.vue`, deux fichiers de tests, `e2e/captures/guide.spec.ts` et trois fiches.

## Décisions, alternatives et compromis

### D1 — « Profils » pour le menu, le titre et l'exigence

- **Statut** : [DÉCISION — porteur du projet, 2026-12-25].
- **Choix** : le titre de la page reprend le libellé du menu ; PRF-19 est renommée.
- **Alternative écartée** : « Profil » partout — la page sert à en choisir plusieurs.

## Risques

- [Un test de bout en bout cherche encore le titre « Profil »] → `e2e/captures/guide.spec.ts` est corrigé ; les autres parcours visent « Profil affiché », libellé inchangé.

## Écarts code / tests / specs / documentation

La capture `profils.webp` du guide montre encore l'ancien titre jusqu'à sa régénération.

## Stratégie de vérification

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| PRF-19-S1, PRF-19-S3 | composant (vitest) | `argos-ui/tests/vues/profil-artiste.spec.ts` : le titre de niveau 1 vaut « Profils » | écrit |

## Documentation durable impactée

- `docs/specifications/profils-veille.md`, `profil-artiste.md`, `alertes-digests.md` : nom de la page.
- `docs/specifications/README.md` : registre.

## Questions ouvertes

Aucune.
