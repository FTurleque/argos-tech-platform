# Conception : consigner l'administration du profil artiste comme API seule

<!-- Statuts : [EXIGENCE] [EXISTANT] [DÉCISION] [PROPOSITION] [QUESTION] — légende : /docs/specifications/README.md#statuts-des-informations. -->

**Niveau de conception** : allégée — documentation d'un écart voulu sur trois points d'entrée existants ; aucun changement de code de production ; seules les sections utiles sont remplies.

## Contexte technique

- [DÉCISION — porteur du projet, 2026-11-29, Q-1] Les trois points d'entrée d'administration du profil artiste restent réservés à l'exploitant par l'API ; aucune IHM (D1).
- Serveur : `ProfilArtisteResource` sous `/api/v1/profils/artiste`, `@Authenticated` ; les quatre opérations de sources et la collecte appellent `access.operator()` (administrateur plateforme, `403` journalisé sinon) ; collecte limitée par compte (`429`, `LimiteDebitAtteinte`) [EXISTANT — `ProfilArtisteResource.java:261-315`].
- IHM : `ProfilArtisteView.vue` charge les sources seulement si `etatSession.compte?.adminPlateforme` (l. 85) et n'affiche que les sources vérifiées (l. 49, 230-233) ; le client `argos-ui/src/api/artiste.ts` n'appelle aucun des trois points d'entrée [EXISTANT].
- Test de contrat de l'IHM : chemins et méthodes des appels du client (`tests/contrat-api.test.mjs`) ; `typer-contrat-ihm-openapi` y ajoute une liste « API seule » par préfixe de premier niveau (D3 de ce changement-là) [PROPOSITION].

## Exigences couvertes

Non applicable — `skip_specs: true` [DÉCISION — porteur du projet, 2026-11-29, Q-1]. Exigences existantes inchangées : ART-05, ART-07. Constat traité : AUD-ARC-15 (matrice de `tasks.md`).

## Objectifs et non-objectifs

**Objectifs :**
- La fiche de la capacité consigne l'écart voulu, avec la décision datée du porteur.
- L'exploitant dispose d'une documentation d'appel des trois points d'entrée.
- Le test de contrat de l'IHM, s'il tient une liste « API seule », y reconnaît les trois opérations.

**Non-objectifs :**
- Livrer une IHM d'administration des sources (écarté, D1).
- Modifier un droit, une limite ou un état côté serveur.

## Composants impactés, responsabilités et frontières

| Composant | Responsabilité dans ce changement | Ne doit pas | Statut |
|---|---|---|---|
| Fiche `profil-artiste` (`docs/specifications`) | consigner l'écart voulu et la décision | décrire un comportement nouveau | modifié (documentation) |
| Fiche `profil-artiste`, « Entrées, sorties et validations » | décrire l'appel des trois points d'entrée pour l'exploitant | dupliquer le contrat OpenAPI (renvoi à `/q/openapi` et à la fiche) | modifié (documentation) |
| Test de contrat de l'IHM | reconnaître les trois opérations comme API seule, si la liste existe | — | modifié (tests), conditionnel |
| IHM, API & Security, module `signal` | inchangés | — | existant |

## Contrats d'interface

Inchangés. Opérations documentées pour l'exploitant : `POST /api/v1/profils/artiste/sources` (schéma `DeclarationSource`, réponse `SourceProfil`, `201`, `400`, `403`, `409`), `PUT /api/v1/profils/artiste/sources/{id}/conditions-usage` (schéma `ConditionsUsage`, réponse `SourceProfil`, `400`, `403`, `404`), `POST /api/v1/profils/artiste/collectes` (rapport par source, `403`, `429` au-delà de 10 collectes par minute et par compte). Champs et contraintes : ceux de l'OpenAPI et de la fiche (« Entrées, sorties et validations ») ; le paragraphe « Appel par l'exploitant » de la fiche y renvoie sans copie divergente.

## Décisions, alternatives et compromis

### D1 — API seule, écart voulu

- **Statut** : [DÉCISION — porteur du projet, 2026-11-29, Q-1]
- **Choix** : les trois points d'entrée restent réservés à l'exploitant par l'API ; la fiche consigne l'écart voulu ; l'appel est documenté pour l'exploitant.
- **Justification** : opérations d'exploitation rares, réservées à l'administrateur plateforme ; le serveur porte déjà droits, validations et limite de débit.
- **Alternatives écartées** : livrer l'IHM d'administration des sources (ART-09, ART-10) — écartée [DÉCISION — porteur du projet, 2026-11-29, Q-1].
- **Compromis** : l'exploitant appelle l'API directement (jeton, outil HTTP).
- **ADR** : non : décision locale de périmètre.

### D2 — Reconnaissance par le test de contrat au niveau de l'opération

- **Statut** : [PROPOSITION]
- **Choix** : si le test de contrat de l'IHM tient une liste « API seule » (`typer-contrat-ihm-openapi`, D3), les trois opérations y sont inscrites par chemin et méthode, avec renvoi à la décision Q-1.
- **Justification** : le préfixe `/api/v1/profils/artiste` est appelé par l'IHM pour d'autres opérations ; une entrée par préfixe ne distinguerait pas ces trois opérations.
- **Alternatives écartées** : aucune entrée de test — l'écart resterait invisible au test.
- **Compromis** : la liste du test mélange préfixes et opérations ; tâche sans objet si la liste n'existe pas à la fusion.
- **ADR** : non.

## Risques

- La liste « API seule » du test de contrat n'accepte que des préfixes → la tâche 2.3 l'étend aux opérations, ou consigne l'écart dans ce fichier pour reprise par `typer-contrat-ihm-openapi`.

## Écarts code / tests / specs / documentation

- Exclusion de la fiche (l. 38) sans décision du porteur → consignée en « Écarts constatés » avec la décision du 2026-11-29 (tâche 2.1).
- Voir aussi proposal.md, « Écarts constatés ».

## Stratégie de vérification

| Élément | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| Écart voulu consigné | documentation | fiche `profil-artiste.md`, « Écarts constatés » ; `node scripts/verifier-docs.mjs` | à écrire |
| Documentation d'appel | documentation | fiche, « Appel par l'exploitant » ; `node scripts/verifier-docs.mjs` | à écrire |
| Trois opérations reconnues API seule | contrat (node --test) | liste « API seule » du test de contrat, si elle existe | à écrire |

## Documentation durable impactée

- `/docs/specifications/profil-artiste.md` (Écarts constatés, Périmètre et exclusions, Entrées, sorties et validations : appel par l'exploitant, Traçabilité).

## Questions ouvertes

Aucune : Q-1 est tranchée le 2026-11-29 (D1).
