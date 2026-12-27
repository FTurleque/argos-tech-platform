# Proposition : lever les contradictions de la spec des entités suivies et y inscrire les refus du code

Type de changement : **documentaire** (spécification), avec des tests à écrire ou à renommer. Aucun code de production n'est modifié. Partie touchée (carte des parties) : **Veilles spécialisées** (`entites`), lue par les **Surfaces** (`api`).

## Why — Pourquoi

La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md), section « entites-suivies », relève deux contradictions entre exigences (ENT-01-S3 et ENT-12 sur les sources d'identifiant ; ENT-03-S4 et ENT-14, ENT-15 sur les types d'événements cochés par défaut), un écart entre la description OpenAPI du paramètre `type` de la recherche et le code, corrigé dans le code, et des bornes et des refus que le code applique sans scénario. Le porteur a décidé de traiter la revue par un changement par capacité, contradictions et écarts avec le code d'abord [DÉCISION — porteur du projet, 2026-12-24]. Pour une exigence contredite par une exigence plus récente ou par le code, le texte le plus récent et le code l'emportent [DÉCISION — porteur du projet, 2026-12-24] : ce changement réécrit ENT-01-S3 et ENT-03-S4, restreint le cache d'ENT-17 aux réponses qui ne changent pas, et inscrit ce que le code fait déjà.

## What Changes — Changements

- **ENT-01 modifiée** (scénario seulement) : ENT-01-S3 énumère les dix sources d'identifiant, les six de TMDB, `mb-artiste` et `mb-label` pour une source ouverte, `univers` et `media` pour une fiche locale (Q-1).
- **ENT-02 modifiée** (scénarios seulement) : texte de deux caractères accepté (ENT-02-S4), d'un caractère refusé en 400 (ENT-02-S5), appelant non connecté refusé en 401 (ENT-02-S6).
- **ENT-03 modifiée** (scénarios seulement) : ENT-03-S4 dit « les types d'événements cochés par défaut du type d'entité » (Q-2) ; valeurs par défaut d'un artiste et d'un label (ENT-03-S8) ; entité inconnue et identifiant mal formé refusés en 404 (ENT-03-S5, ENT-03-S6) ; « Ne plus suivre » ne touche pas le suivi d'un autre compte (ENT-03-S7).
- **ENT-08 modifiée** (scénarios seulement) : extrait de 300 caractères gardé entier (ENT-08-S4), texte de 301 caractères coupé à 300 (ENT-08-S5).
- **ENT-11 modifiée** (scénarios seulement) : nombre restitué à 5 comptes (ENT-11-S3), tu à 4 (ENT-11-S4) ; suivi d'un compte invisible d'un autre (ENT-11-S5).
- **ENT-12 modifiée** (scénario seulement) : identifiant musical mal formé refusé en 404 (ENT-12-S4).
- **ENT-14 et ENT-15 modifiées** (scénarios seulement) : format inconnu, format ou rééditions pour un film, participations pour un label, refusés en 400 (ENT-14-S2, ENT-14-S3, ENT-15-S2). Leurs valeurs par défaut sont dans ENT-03-S8.
- **ENT-17 renommée et modifiée** (Q-4) : « Débit MusicBrainz » garde le débit, le `User-Agent` et la reprise sur 503, avec ses deux scénarios ; le cache et la collecte unique par passage ont chacun leur exigence.
- **ENT-22 modifiée** (scénario seulement) : ENT-22-S2 se termine par « aucune base ni source externe n'est interrogée », comme ENT-22-S1 (Q-6).
- **ENT-23 ajoutée** : texte cherché de 100 caractères au plus, sans caractère de contrôle, refus 400 au-delà ; borne validée à sa valeur (Q-5).
- **ENT-24 ajoutée** : filtre `type` de la recherche parmi les dix types d'entité, refus 400 d'un type inconnu.
- **ENT-25 ajoutée** : cache par MBID des seules réponses de MusicBrainz qui ne changent pas, l'identité d'un artiste ou d'un label et le groupe de parutions d'une édition ; les autres réponses sont relues à chaque passage.
- **ENT-26 ajoutée** : un artiste ou un label est collecté une seule fois par passage, quel que soit le nombre de comptes qui le suivent.

Aucune rupture de contrat : chaque comportement écrit est celui du code livré. Le seul correctif de code, la description OpenAPI du paramètre `type`, est livré à part (Q-3, tâche 5.1).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité nouvelle.

### Modified Capabilities — Capacités modifiées

- `entites-suivies` : ENT-01, ENT-02, ENT-03, ENT-08, ENT-11, ENT-12, ENT-14, ENT-15 et ENT-22 modifiées dans leurs scénarios ; ENT-17 renommée et modifiée ; ENT-23 à ENT-26 ajoutées. ENT-23 est le premier numéro libre : la spec de référence va jusqu'à ENT-22, et ni les changements actifs, ni les archives, ni le registre [/docs/specifications/README.md](/docs/specifications/README.md) ne citent de numéro supérieur hors de ce changement (recherche du 2026-12-24 dans le worktree ; les autres branches n'ont pas été parcourues).

## Périmètre

### Inclus

| Constat de la revue | Type | Traitement |
|---|---|---|
| ENT-01-S3 : liste fermée de 8 sources, contre ENT-12 (`mb-artiste`, `mb-label`) | d | ENT-01-S3 réécrit avec les dix sources (Q-1) |
| ENT-03-S4 : « tous cochés », contre ENT-14 et ENT-15 « décochés par défaut » (F-Q47 de la fiche) | d | ENT-03-S4 réécrit, ENT-03-S8 ajouté (Q-2) |
| ENT-12 : la description OpenAPI du paramètre `type` omettait `ARTISTE` et `LABEL` à la date de la revue | g | ENT-24 écrit la liste que le code accepte ; la description nomme les dix types, correctif livré à part (Q-3, tâche 5.1) |
| ENT-02 : borne de 2 caractères sans scénario ; borne de 100 hors spec | b | ENT-02-S4, ENT-02-S5 ; ENT-23 |
| ENT-03 : refus 404 sans scénario | a | ENT-03-S5, ENT-03-S6 ; autre compte : ENT-03-S7 |
| ENT-08-S3 : « au plus 300 caractères » sans borne exacte | b | ENT-08-S4, ENT-08-S5 |
| ENT-11 : seuil de 5 sans borne exacte, autre compte | b, a | ENT-11-S3, ENT-11-S4, ENT-11-S5 |
| ENT-12, ENT-14, ENT-15 : aucun scénario de refus | a | ENT-12-S4, ENT-14-S2, ENT-14-S3, ENT-15-S2 |
| ENT-17 : cache par MBID partiel ; exigence non atomique | g, c | ENT-17 gardée pour le débit, ENT-25 pour le cache restreint, ENT-26 pour la collecte unique (Q-4) |
| ENT-22-S2 : clause non observable | c, e | ENT-22-S2 réécrit (Q-6) |

### Exclu

- **Réécriture des énoncés de ENT-14 et de ENT-15** : « décochés par défaut » y reste écrit et s'accorde avec ENT-03-S4 et ENT-03-S8.
- **Correctif de la description OpenAPI du paramètre `type`** : c'est une modification de code (`argos-server/src/main/java/io/argos/api/EntitesResource.java:83` et `argos-ui/src/api/openapi.json`), livrée à part avec son test, `DescriptionTypeEntiteTest` (Q-3, tâche 5.1).
- **Durée du cache MusicBrainz** (30 jours dans le code, `argos-server/src/main/java/io/argos/ingestion/musicbrainz/ClientMusicBrainz.java:65`) : absente d'ENT-25, elle reste la question F-Q53 de la fiche.
- **ENT-09 non atomique** (règle des deux indices, motif, restitution unique, signalement de l'exploitant dans les scénarios ENT-09-S3 et ENT-09-S4 sans phrase dans l'énoncé) : la scission déplacerait deux scénarios vers une exigence nouvelle, donc des retraits et des ajouts sous d'autres noms ; hors périmètre.
- **ENT-11 non atomique et tournure « NE DOIT … que »** : reformuler change le texte d'une exigence sans décision ; seuls des scénarios sont ajoutés. L'arrondi par palier du nombre (C-Q21 de la fiche) reste ouvert.
- **Reprise sur une réponse 429 de MusicBrainz** : le code la traite comme le 503 ; ENT-17 ne la nomme pas et n'est pas étendue ici.
- **Lignes Source** : ENT-19 cite EMP-04, portée par un changement actif ; ENT-01 et ENT-12 citent ADR-0045, reclassé dans l'historique des ADR le 2026-12-19 avec le statut Accepté. Corrections de forme à faire directement dans la spec de référence ; les blocs recopiés ici gardent leur ligne Source.
- **Option invalide lue avant la résolution de l'entité** (400 et non 404 pour une entité inconnue suivie avec une option invalide, `argos-server/src/main/java/io/argos/api/SuiviDesEntites.java:98-99`) : ordre des contrôles sans exigence, non inscrit.
- Questions déjà ouvertes dans la fiche (E-Q36 à E-Q46, F-Q48 à F-Q66) : non traitées ici.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur connecté | cherche, suit et ne suit plus des entités ; reçoit les refus précisés | [EXISTANT] |
| Autre compte | ne voit ni ne supprime le suivi d'un compte (ENT-03-S7, ENT-11-S5) | [EXISTANT] |
| Porteur du projet | a décidé le découpage de la revue et répondu à Q-1 à Q-6 | [DÉCISION] 2026-12-24 |

Surfaces : l'API REST porte tous les refus décrits. L'IHM et le client desktop, qui l'embarque, appellent ces routes et n'ont pas de règle propre ; l'IHM borne déjà la saisie de la recherche à deux caractères (DF-ENT-1 de la fiche). Le serveur MCP n'expose ni la recherche d'entités ni le suivi : il n'est pas concerné.

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Un changement par capacité, contradictions et écarts avec le code d'abord | [DÉCISION] | porteur du projet, 2026-12-24, [/docs/specifications/revue-2026-12-24.md](/docs/specifications/revue-2026-12-24.md), « Décisions du porteur » |
| Le texte le plus récent et le code l'emportent : ENT-01-S3 (dix sources), ENT-03-S4 (options par défaut du type d'entité) | [DÉCISION] | porteur du projet, 2026-12-24, même section, second tableau |
| Texte cherché de 100 caractères, validé à sa valeur | [DÉCISION] | porteur du projet, 2026-12-24, même section, « Autres limites présentes dans le code » |
| Recommandation de chaque proposition suivie ; un correctif de code part dans une pull request à part, avec son test | [DÉCISION] | porteur du projet, 2026-12-24, même section, « Autres questions des propositions » |
| Dix sources d'identifiant, dont `mb-artiste` et `mb-label` | [EXISTANT] | `argos-server/src/main/java/io/argos/entites/SourceEntite.java:10-20` ; `IdentifiantEntiteTest#ent01S3SourcesDIdentifiant` |
| Types cochés par défaut : tous pour le cinéma, `ACTUALITES` et `PARUTIONS` pour un artiste ou un label, aucun format | [EXISTANT] | `argos-server/src/main/java/io/argos/entites/FamilleEvenement.java:16-37` ; `argos-server/src/main/java/io/argos/entites/OptionsSuivi.java:39-62` ; `OptionsSuiviTest#ent14EtEnt15LesOptionsMusicalesSontDecocheesParDefaut` |
| Texte cherché de 2 à 100 caractères, espaces de bord retirés, sans caractère de contrôle : 400, paramètre `q` | [EXISTANT] | `argos-server/src/main/java/io/argos/api/EntitesResource.java:87-95` ; `argos-server/src/main/java/io/argos/entites/RechercheEntites.java:52-55` ; `RechercheEntitesResourceTest`, scénarios ENT-02-S4, S5 et ENT-23 |
| Filtre `type` lu sans casse parmi les dix valeurs de `TypeEntite`, 400 sinon | [EXISTANT] | `argos-server/src/main/java/io/argos/api/EntitesResource.java:98-107` ; `argos-server/src/main/java/io/argos/entites/TypeEntite.java:5` ; `RechercheEntitesResourceTest`, scénarios ENT-24 |
| Description OpenAPI du paramètre `type` : les dix types | [EXISTANT] | `argos-server/src/main/java/io/argos/api/EntitesResource.java:83` ; `argos-ui/src/api/openapi.json:4726` ; `DescriptionTypeEntiteTest#laDescriptionDuTypeNommeChaqueTypeDEntite` ; le schéma `TypeEntite` du même contrat porte les dix valeurs (ligne 3956) |
| Entité inconnue ou identifiant mal formé : 404 | [EXISTANT] | `argos-server/src/main/java/io/argos/api/EntitesResource.java:188-191` ; `argos-server/src/main/java/io/argos/api/SuiviDesEntites.java:84-115` ; `EntitesResourceTest#ent03S5EntiteInconnueIntrouvable`, `#ent03S6IdentifiantMalFormeIntrouvable` |
| Suivi personnel, invisible et non supprimable par un autre compte | [EXISTANT] | `argos-server/src/main/java/io/argos/api/SuiviDesEntites.java:111-115` et `175-183` ; `EntitesResourceTest#ent03S7NePlusSuivreNeToucheQueSonPropreSuivi`, `#ent11S5SuiviInvisibleDUnAutreCompte` |
| Nombre de comptes rendu à partir de 5, pour un univers ou un média seulement | [EXISTANT] | `argos-server/src/main/resources/db/migration/V43__entites_suivies.sql:242-253` ; `EntitesSuivieesTest#ent11S3MediaSuiviParCinqComptes`, `#ent11S4UniversSuiviParQuatreComptes` |
| Extrait d'un article coupé à ses 300 premiers caractères | [EXISTANT] | `argos-server/src/main/java/io/argos/entites/CollecteEntites.java:54` et `175` ; `argos-server/src/main/java/io/argos/commun/Conversions.java:35-37` |
| Option musicale inconnue ou hors de son type : 400 qui nomme l'option | [EXISTANT] | `argos-server/src/main/java/io/argos/entites/OptionsSuivi.java:43-62` ; `EntitesResourceTest#ent14S2FormatInconnuRefuse`, `#ent14S3OptionsMusicalesRefuseesPourUnFilm`, `#ent15S2ParticipationsRefuseesPourUnLabel` |
| Cache MusicBrainz : seules l'identité d'une entité et le groupe d'une édition sont gardés, 30 jours | [EXISTANT] | `argos-server/src/main/java/io/argos/ingestion/musicbrainz/ClientMusicBrainz.java:65`, `146-177` et `216-229` ; `ClientMusicBrainzTest#ent25S1IdentiteRelueDepuisLeCache`, `#ent25S2GroupeDUneEditionReluDepuisLeCache`, `#ent25S3PageDeGroupesRelueALaSource` |
| Un artiste suivi par deux comptes est lu une seule fois par passage | [EXISTANT] | `CollecteMusiqueCreditsEtPassagesTest#ent26S1ArtisteSuiviParDeuxComptesLuUneFois`, `#ent26S2EntiteSansAbonnementNonCollectee` |
| Texte sans caractère une fois sans accents refusé avant toute lecture | [EXISTANT] | `argos-server/src/main/java/io/argos/api/EntitesResource.java:87-95` ; `argos-server/src/test/java/io/argos/entites/TexteChercheMinimalTest.java` |

## Écarts constatés

- **ENT-01-S3 et ENT-12.** La spec de référence énumère huit sources dans ENT-01-S3 ; ENT-12 exige `mb-artiste:<MBID>` et `mb-label:<MBID>`, et le code connaît dix sources (`IdentifiantEntiteTest#ent01S3SourcesDIdentifiant`). Le delta écrit les dix dans ENT-01-S3 [DÉCISION — porteur du projet, 2026-12-24].
- **ENT-03-S4, ENT-14 et ENT-15.** La spec de référence dit « tous les types d'événements du type d'entité sont cochés » ; ENT-14 et ENT-15 disent trois options décochées par défaut, et le code coche tous les types pour le cinéma et, pour un artiste ou un label, `ACTUALITES` et `PARUTIONS` seulement, sans aucun format. Le delta écrit « les types cochés par défaut du type d'entité » et ajoute ENT-03-S8 [DÉCISION — porteur du projet, 2026-12-24] ; F-Q47 de la fiche est close par la tâche 3.1.
- **Contrat OpenAPI du paramètre `type`.** Clos : la description publiée citait huit types à la date de la revue ; elle nomme les dix que le code accepte (tâche 5.1, `DescriptionTypeEntiteTest`). Le paramètre reste une chaîne libre dans le contrat, alors que le schéma `TypeEntite` du même contrat énumère les dix valeurs.
- **ENT-17, cache par MBID.** La spec de référence exige de « mettre en cache les réponses par MBID ». Le code ne garde que l'identité d'un artiste ou d'un label et le groupe de parutions d'une édition ; les pages de groupes de parutions, d'éditions, les crédits et les sous-labels sont relus à chaque passage. ENT-25 écrit ce cache restreint [DÉCISION — porteur du projet, 2026-12-24]. La durée de 30 jours n'est dans aucune exigence (F-Q53 de la fiche, toujours ouverte).
- **Borne de 100 caractères.** Elle figure dans le code (`argos-server/src/main/java/io/argos/entites/RechercheEntites.java:55`), dans le contrat et dans DF-ENT-5 de la fiche ; ENT-23 la porte en [EXIGENCE] [DÉCISION — porteur du projet, 2026-12-24].
- **Preuves ajoutées par ce changement** : texte de 100 caractères exactement, type en minuscules, extrait de 300 et de 301 caractères, identifiant musical mal formé et options par défaut d'un artiste et d'un label par l'API, absence de lecture lors d'un refus ENT-22, relecture d'une page de groupes de parutions sans cache. Tous ces tests passent sur le code livré : aucun écart nouveau.

## Impact

- **Composants** (noms de arc42 §5) : `entites` et la couche `api`, sans modification de code ; tests de `argos-server`.
- **Contrats d'interface** (OpenAPI, MCP, webhooks, événements) : aucun changement ici ; la description du paramètre `type` est juste (tâche 5.1).
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : aucun changement ; ENT-03-S7 et ENT-11-S5 écrivent le cloisonnement existant entre comptes.
- **Exploitation et observabilité** : aucun changement.
- **Documentation durable à mettre à jour** : fiche [/docs/specifications/entites-suivies.md](/docs/specifications/entites-suivies.md) (en-tête, règles métier, « Écarts constatés », questions F-Q47 et F-Q53, traçabilité) ; registre [/docs/specifications/README.md](/docs/specifications/README.md) (ligne de la capacité ; l'inventaire OpenSpec se met à jour à l'archivage) ; renvois du cache `cache_musicbrainz` à ENT-25 dans arc42 §8.7 et D-13.
- **ADR** : aucun. ADR-0045 est appliqué tel quel. Aucun effet coûteux à inverser : ni migration, ni contrat, ni droit, ni dépendance.

## Conception requise

Non applicable — le changement ne modifie aucun comportement exécutable : il écrit dans la spec ce que le code fait déjà, et y ajoute des tests. Les vues en vigueur de la fiche (DF-ENT-1, DF-ENT-4, DF-ENT-5) décrivent déjà ces comportements ; `design.md` porte les preuves `chemin:ligne`.

## Questions ouvertes

Les six questions ont leur réponse [DÉCISION — porteur du projet, 2026-12-24] ; aucune ne reste ouverte. La durée du cache MusicBrainz reste la question F-Q53 de la fiche.

| ID | Question | Recommandation | Bloquante ? | Destinataire | Réponse |
|---|---|---|---|---|---|
| Q-1 | ENT-01-S3 énumère huit sources, ENT-12 en ajoute deux (`mb-artiste`, `mb-label`) et le code en connaît dix. Laquelle l'emporte ? | [PROPOSITION] ENT-12 et le code : réécrire ENT-01-S3 avec les dix sources (les six de TMDB et les deux de MusicBrainz pour une source ouverte, `univers` et `media` pour une fiche locale) | non : aucune des deux n'est réécrite ici | porteur du projet | répondue le 2026-12-24 : ENT-12 et le code l'emportent ; ENT-01-S3 liste les dix sources |
| Q-2 | ENT-03-S4 dit « tous les types cochés », ENT-14 et ENT-15 disent trois options décochées par défaut, et le code suit ENT-14 et ENT-15 (F-Q47 de la fiche). Laquelle l'emporte ? | [PROPOSITION] ENT-14, ENT-15 et le code : réécrire ENT-03-S4 en « les types d'événements cochés par défaut du type d'entité », puis ajouter le scénario des valeurs par défaut d'un artiste et d'un label | non : aucune n'est réécrite ici | porteur du projet | répondue le 2026-12-24 : ENT-14, ENT-15 et le code l'emportent ; ENT-03-S4 réécrit, ENT-03-S8 ajouté |
| Q-3 | La description OpenAPI du paramètre `type` omet `ARTISTE` et `LABEL`. Faut-il la corriger dans ce changement, à son application, ou par un correctif séparé ? | [PROPOSITION] correctif séparé et court (skills `corriger-bug` et `point-api`) : description complétée ou paramètre typé par l'énumération `TypeEntite`, contrat régénéré, test de contrat ; ENT-24 en donne la liste attendue | non | porteur du projet | répondue le 2026-12-24 : correctif de code séparé, dans une pull request à part avec son test (tâche 5.1) |
| Q-4 | ENT-17 exige un cache des réponses par MBID ; seuls l'identité et le groupe d'une édition sont gardés. Défaut de code, ou exigence trop large ? | [PROPOSITION] exigence trop large : la restreindre aux réponses qui ne changent pas (identité, groupe d'une édition) et la scinder à cette occasion ; garder 30 jours les pages de parutions masquerait les nouveautés que la collecte cherche | non : ENT-17 n'est pas modifiée | porteur du projet | répondue le 2026-12-24 : exigence restreinte aux réponses qui ne changent pas et scindée (ENT-17, ENT-25, ENT-26) |
| Q-5 | La borne de 100 caractères du texte cherché est-elle validée à sa valeur actuelle ? | [PROPOSITION] oui : ENT-23 passe alors [EXIGENCE] | non : ENT-23 reste [PROPOSITION] | porteur du projet | répondue le 2026-12-24 : borne validée à sa valeur ; ENT-23 est [EXIGENCE] |
| Q-6 | ENT-22-S2 se termine par « la colonne normalisée et la normalisation ne changent pas », qui n'est pas observable. Faut-il réécrire cette clause ? | [PROPOSITION] oui : la remplacer par « aucune base ni source externe n'est interrogée », comme ENT-22-S1 | non : hors périmètre | porteur du projet | répondue le 2026-12-24 : clause remplacée par « aucune base ni source externe n'est interrogée » |
