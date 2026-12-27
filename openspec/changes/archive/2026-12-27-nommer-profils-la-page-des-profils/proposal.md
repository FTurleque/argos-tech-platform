# Proposition : nommer « Profils » la page des profils

**Statut** : proposé. **Capacité** : `profils-veille`. **Partie** : IHM.

## Why — Pourquoi

Le menu de paramétrage nomme l'entrée « Profils », alors que la page qu'elle ouvre porte le titre « Profil » et que PRF-19 écrit « Profil » pour les deux. Le porteur du projet retient « Profils » aux deux endroits (`docs/specifications/revue-2026-12-24.md`, décisions du 2026-12-25).

## What Changes — Changements

- Exigence modifiée et renommée : PRF-19, « Page « Profils » ».
- IHM : le titre de la page `#/profil` devient « Profils ».
- Le delta d'ART-07 du changement `corriger-resume-d-opportunite-du-profil-artiste` nomme la page « Profils ».

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Aucune.

### Modified Capabilities — Capacités modifiées

- `profils-veille` : PRF-19.

## Périmètre

### Inclus

- Le texte de PRF-19 et le titre de la page.
- Les fiches, commentaires et titres de tests qui nomment la page.
- La capture `profils.webp` du guide utilisateur.

### Exclu

- Le libellé « Profil » de la liste d'un abonnement (ABO-14) et le libellé « Profil affiché » de la barre (PRF-22) : ils désignent un seul profil.
- Les adresses `#/profil`, `#/veille/profils` et `#/profils/artiste`, inchangées.
- La maquette Figma, à régénérer à part.

## Acteurs et parties prenantes

| Acteur | Rôle | Statut |
|---|---|---|
| Porteur du projet | a choisi le libellé | [DÉCISION] — 2026-12-25 |

## Sources et preuves

| Exigence | Fait | Preuve |
|---|---|---|
| PRF-19 | [EXISTANT] l'entrée du menu est « Profils » | `argos-ui/src/contenu/navigation.ts:72` |
| PRF-19 | [DÉCISION] le titre de la page est « Profils » | `argos-ui/src/views/profil/ChoixProfils.vue:73` ; `argos-ui/tests/vues/profil-artiste.spec.ts` |

## Écarts constatés

Aucun écart entre le code de ce changement et le texte proposé.

## Impact

- **IHM et desktop** : un titre de page ; le client desktop embarque l'IHM et le reçoit à sa prochaine version.
- **API, MCP, base, configuration** : aucun.
- **Documentation durable** : fiches `profils-veille.md`, `profil-artiste.md`, `alertes-digests.md` et registre `docs/specifications/README.md`.

## Conception requise

Allégée : une évolution locale à l'IHM, voir `design.md`.

## Questions ouvertes

Aucune.
