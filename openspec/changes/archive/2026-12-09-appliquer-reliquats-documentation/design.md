# Conception : appliquer les décisions restées en suspens après le solde documentaire du sprint 5

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — une règle de configuration, un refactoring local, des corrections documentaires et des scénarios d'un comportement livré ; seules les sections utiles sont remplies.

## Contexte technique

Faits et sources : proposal.md, « Sources et preuves ». Contrôles utiles :
- `scripts/citations-docs.mjs` résout les ancres de méthode vers une méthode déclarée d'une classe unique ; une classe homonyme non qualifiée est refusée [EXISTANT — `scripts/citations-docs.mjs`].
- `scripts/inventaires-docs.mjs` (RI-1) compare le statut de chaque ADR entre son fichier, l'index et arc42 §9.1 [EXISTANT].

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ACC-02 (S3 à S5 ajoutés) | D5 | DF-ACC-1 de la fiche `comptes-acces` (existant, relu) |

Les autres points appliquent ADR-0025, ADR-0031 et ADR-0034, sans exigence.

## Objectifs et non-objectifs

**Objectifs :**
- Les cinq décisions du porteur du projet du 2026-12-05 sont appliquées et vérifiées.

**Non-objectifs :**
- Changer un comportement observable de `CollecteWeb`, d'`Enricher` ou de l'inscription.
- Interdire par un contrôle les formes de citation autres que `paquet/Classe#méthode`.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| `signal` (`signal.web.CollecteWeb`) | déléguer la collecte planifiée à une méthode qui reçoit l'instant courant (D3) | changer la sélection des sources, les bornes d'un passage, la frontière d'erreur | modifié (refactoring) |
| `vuln-intel` (`vulnintel.Enricher`) | idem pour la mise en file et le rattrapage (D3) | changer la file, les sources, le rattrapage | modifié (refactoring) |
| Outillage Renovate (hors arc42 §5) | borner Quarkus à `<3.41.0` (D1) | toucher les autres règles | modifié |

## Modèle de domaine et invariants

Non applicable pour le modèle. Invariants vérifiables :
- RD-1 : dans `CollecteWeb` et `Enricher`, l'horloge n'est lue qu'au point d'entrée planifié ou observé, puis l'instant est passé en paramètre. La fin de passage de `CollecteWeb` fait seule exception, justifiée (D3).
- RD-2 : toute preuve de test Java d'une fiche de `docs/specifications/` s'écrit `paquet/Classe#méthode` ou `paquet/Classe`, et le contrôle la résout.
- RD-3 : la date de l'en-tête d'ADR-0025, sa ligne d'arc42 §9.1 et la décision consignée en arc42 §9 disent toutes le 2026-11-18.

## Traitements et interactions

Non applicable — aucun traitement nouveau.

## États et transitions

Non applicable.

## Contrats d'interface

Non applicable — aucun contrat ne change.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Non applicable — le refactoring garde les transactions et les verrous existants.

## Sécurité et isolation

Non applicable.

## Gestion des erreurs et reprise

Non applicable — frontières d'erreur des tâches inchangées.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Aucune rupture. Retour arrière : `git revert`.

## Décisions, alternatives et compromis

### D1 — Renovate borné à la 3.40 LTS

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-05 ; ADR-0034 (Accepté).
- **Choix** : `"allowedVersions": "<3.41.0"` dans la règle Quarkus de `renovate.json`, dont la description le dit. La note d'écart d'ADR-0034 est remplacée par une note datée qui décrit la règle.
- **Alternatives écartées** : refuser à la main les mineures — contrôle répété, contraire à la décision.
- **Compromis** : passer à une LTS suivante demande de modifier la règle.
- **ADR** : non.

### D2 — Date d'ADR-0025

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-05.
- **Choix** : l'en-tête, la ligne du tableau d'arc42 §9.1 (`09-decisions.md`) et la décision consignée en arc42 §9 disent le 2026-11-18. La décision consignée est réécrite et cite la décision du 2026-12-05 qui retient le 2026-11-18.
- **Alternatives écartées** : garder les deux dates — contraire à RD-3.
- **ADR** : non (statut et décision inchangés).

### D3 — Règle d'ADR-0031 dans `CollecteWeb` et `Enricher`

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-05 ; ADR-0031 (Accepté).
- **Choix** : la méthode `@Scheduled`, et pour `Enricher` l'observateur de `SignalChanged`, lit l'instant une fois et le passe à une méthode qui le reçoit. Lectures concernées : `CollecteWeb.collecterSourcesEchues` et `Enricher.retryMissing`. La fin d'un passage de `CollecteWeb` dépend du temps qui s'écoule : la méthode reçoit l'instant de début et garde l'horloge injectée pour ce seul contrôle de durée, ce que la note d'ADR-0031 dit. Les tests existants restent verts sans modification ; un test par méthode déléguée l'appelle avec un instant fixé.
- **Alternatives écartées** : note seule — écartée par la décision ; passer un fournisseur d'instants — plus large que la règle.
- **Compromis** : une lecture d'horloge reste dans la boucle de `CollecteWeb`, justifiée.
- **ADR** : non.

### D4 — Forme unique des preuves des fiches

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-05.
- **Choix** : `paquet/Classe#méthode`, le paquet étant relatif à `io/argos/` ; `paquet/Classe` pour une classe citée seule ; « preuve manquante » quand la méthode n'existe plus. La forme `#méthode`, qui prolonge la classe précédente dans la même cellule, reste admise par le contrôle mais n'est pas employée : chaque ancre porte sa classe.
- **Justification** : une seule forme, lisible et résolue par `scripts/citations-docs.mjs`.
- **Alternatives écartées** : étendre le contrôle aux formes `Classe.méthode` — écartée par la décision.
- **ADR** : non.

### D5 — Scénarios S3 à S5 d'ACC-02

- **Statut** : [DÉCISION] — décision du porteur du projet, 2026-12-05.
- **Choix** : delta MODIFIED qui recopie le bloc actuel de `/openspec/specs/comptes-acces/spec.md` (description, S1, S2), complète la ligne Source, puis ajoute S3, S4 et S5. Le test du mode `ouverte` utilise un profil de test Quarkus qui règle `argos.comptes.inscription=ouverte`.
- **Justification** : les cas admis par la description sont ainsi chacun prouvés.
- **ADR** : non.

## Risques

- Le refactoring change un comportement → tests existants inchangés et verts, revue `relecteur-serveur`.
- La réécriture des fiches entre en conflit avec d'autres changements actifs → branche rebasée, `verifier-docs` après rebasage.

## Écarts code / tests / specs / documentation

Voir proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Élément | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| D1 | contrôle | `npx --yes --package renovate -- renovate-config-validator renovate.json` | règle présente (tâches 1.1 et 1.2) ; validateur non rejoué |
| D2 | contrôle | `node scripts/inventaires-docs.mjs` ; `git grep -n "2026-11-16" -- docs/architecture/adr/0025-produit-ouvert-projet-personnel.md docs/architecture/arc42/09-decisions.md` sans ligne d'ADR-0025 | réalisé (tâche 2.1) : en-tête, tableau et décision au 2026-11-18 ; la seule occurrence restante de 2026-11-16 est la date de la précision du porteur, hors acceptation |
| D3 | unitaire, intégration | `signal/web/CollecteWebTest`, `vulnintel/EnricherTest`, `vulnintel/RattrapageEnrichissementTest`, `chain/EnrichissementCleNvdTest` inchangés et verts ; tests des méthodes déléguées | réalisé (tâches 3.1 et 3.2, commit 387a153d) ; `mvn clean verify` non rejoué ici |
| D4 | contrôle | `node scripts/verifier-docs.mjs` ; recherche des formes anciennes vide (tâche 4.1) | ouvert : 14 fiches portent encore des formes à réécrire |
| ACC-02-S3, S4 | intégration (existant) | `api/comptes/PremiereConnexionTest#inscriptionSansInvitationRefusee`, `api/comptes/PremiereConnexionTest#administrateurPlateformeInitial` (absence d'espace à ajouter) | partielle : fiche sans S3 à S5 (tâche 5.1) |
| ACC-02-S5 | intégration | test du mode `ouverte` (tâche 5.2) | à écrire : aucun test ne règle `argos.comptes.inscription` |

## Documentation durable impactée

- Fiche `/docs/specifications/comptes-acces.md` ; les 14 fiches de la tâche 4.1.
- ADR-0025, ADR-0031, ADR-0034 ; arc42 §9 (`09-decisions.md`). Inventaire des diagrammes inchangé.

## Questions ouvertes

Aucune.
