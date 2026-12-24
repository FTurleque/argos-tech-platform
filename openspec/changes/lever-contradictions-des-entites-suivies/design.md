# Conception : lever les contradictions de la spec des entités suivies et y inscrire les refus du code

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il inscrit dans la spec `entites-suivies` des bornes et des refus que le code applique déjà, soumet deux contradictions au porteur et prévoit des tests. Ce document porte les preuves `chemin:ligne` de chaque exigence et la stratégie de vérification ; les autres sections du gabarit sont sans objet.

## Contexte technique

Tous les faits ci-dessous sont [EXISTANT], lus dans le worktree le 2026-12-24. Aucun test n'a été exécuté pour ce changement. La motivation est dans `proposal.md`.

| Sujet | Comportement du code | Preuve |
|---|---|---|
| Sources d'identifiant | dix sources : six de TMDB, `mb-artiste`, `mb-label`, `univers`, `media` | `argos-server/src/main/java/io/argos/entites/SourceEntite.java:10-20` ; `argos-server/src/test/java/io/argos/entites/IdentifiantEntiteTest.java:18-24` |
| Types d'événements par défaut | cinéma : `ACTUALITES`, `BANDES_ANNONCES`, `SORTIES` ; artiste et label : `ACTUALITES` et `PARUTIONS` ; aucun format | `argos-server/src/main/java/io/argos/entites/FamilleEvenement.java:16-37` ; `argos-server/src/main/java/io/argos/entites/OptionsSuivi.java:39-42` et `53-56` |
| Types d'événements proposés | artiste : `ACTUALITES`, `PARUTIONS`, `REEDITIONS`, `PARTICIPATIONS` ; label : les mêmes sans `PARTICIPATIONS` ; un type non proposé est refusé, option `evenements` | `argos-server/src/main/java/io/argos/entites/FamilleEvenement.java:17-28` ; `argos-server/src/main/java/io/argos/entites/OptionsSuivi.java:43-49` |
| Formats | réservés aux artistes et aux labels, parmi `VINYLE`, `CD`, `CASSETTE`, `NUMERIQUE` ; refus, option `formats` | `argos-server/src/main/java/io/argos/entites/OptionsSuivi.java:53-62` et `87-97` |
| Refus d'une option | `OptionInvalideException` devient 400 `DONNEE_INVALIDE`, l'attribut nommant l'option | `argos-server/src/main/java/io/argos/api/SuiviDesEntites.java:127-134` |
| Texte cherché | espaces de bord retirés, puis 400 `DONNEE_INVALIDE`, attribut `q`, si le texte est absent, compte moins de 2 ou plus de 100 caractères, ou porte un caractère de contrôle ; lu avant l'appel de la recherche | `argos-server/src/main/java/io/argos/api/EntitesResource.java:87-95` et `131-136` ; `argos-server/src/main/java/io/argos/entites/RechercheEntites.java:52-55` |
| Filtre `type` | absent ou vide : tous les types ; sinon nom de `TypeEntite` lu sans casse ni espaces de bord ; inconnu : 400 `DONNEE_INVALIDE`, attribut `type` | `argos-server/src/main/java/io/argos/api/EntitesResource.java:98-107` ; `argos-server/src/main/java/io/argos/entites/TypeEntite.java:5` |
| Description du paramètre `type` | cite huit types, sans `ARTISTE` ni `LABEL` ; paramètre de type chaîne dans le contrat | `argos-server/src/main/java/io/argos/api/EntitesResource.java:83` ; `argos-ui/src/api/openapi.json:4726` |
| Identifiant mal formé | l'analyse ne rend rien : 404 pour le détail, le suivi et la fin de suivi, avant tout accès à une source | `argos-server/src/main/java/io/argos/api/EntitesResource.java:188-191` |
| Identifiant musical | MBID de 36 caractères en minuscules ; tout autre texte est mal formé | `argos-server/src/main/java/io/argos/entites/IdentifiantEntite.java:20` ; `argos-server/src/test/java/io/argos/entites/IdentifiantEntiteTest.java:42-56` |
| Entité inconnue | ni copie locale ni source : 404 pour le détail et le suivi ; les options sont lues avant la résolution | `argos-server/src/main/java/io/argos/api/SuiviDesEntites.java:84-103` |
| Fin de suivi | supprime les seuls abonnements personnels de l'appelant ; sans suivi, 204 si l'entité est connue, 404 sinon | `argos-server/src/main/java/io/argos/api/SuiviDesEntites.java:111-115` ; `argos-server/src/main/java/io/argos/api/EntitesResource.java:182-186` |
| État de suivi restitué | calculé sur les abonnements personnels actifs de l'appelant seul | `argos-server/src/main/java/io/argos/api/SuiviDesEntites.java:170-183` |
| Nombre de comptes | rendu par la base pour un univers ou un média seulement, quand au moins 5 comptes distincts ont un abonnement personnel actif | `argos-server/src/main/resources/db/migration/V43__entites_suivies.sql:242-253` |
| Extrait d'un article | les 300 premiers caractères du texte brut ; un texte de 300 caractères ou moins est gardé entier | `argos-server/src/main/java/io/argos/entites/CollecteEntites.java:54` et `175` ; `argos-server/src/main/java/io/argos/commun/Conversions.java:35-37` |
| Cache MusicBrainz | une réponse n'est gardée que si l'appel nomme une ressource : l'identité (`identite-…`) et le groupe d'une édition (`groupe-edition`) ; les autres lectures passent `null` | `argos-server/src/main/java/io/argos/ingestion/musicbrainz/ClientMusicBrainz.java:146-177` et `216-229` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ENT-02 | Contexte technique (texte cherché) | DF-ENT-5 de la fiche (existant) |
| ENT-03 | Contexte technique (identifiant mal formé, entité inconnue, fin de suivi) ; D1 | DF-ENT-1 de la fiche (existant) |
| ENT-08 | Contexte technique (extrait) | aucun |
| ENT-11 | Contexte technique (nombre de comptes, état de suivi) | aucun |
| ENT-12 | Contexte technique (identifiant musical) ; D1 | DF-ENT-4 de la fiche (existant) |
| ENT-14 | Contexte technique (formats, types proposés) ; D1 | DF-ENT-4 de la fiche (existant) |
| ENT-15 | Contexte technique (types proposés) ; D1 | DF-ENT-4 de la fiche (existant) |
| ENT-23 | Contexte technique (texte cherché) ; D2 | DF-ENT-5 de la fiche (existant) |
| ENT-24 | Contexte technique (filtre `type`) ; D3 | DF-ENT-5 de la fiche (existant) |

## Vues du changement

Non applicable — aucun comportement exécutable ne change, donc aucune vue nouvelle n'est à dessiner. Les vues en vigueur de la [fiche](/docs/specifications/entites-suivies.md) couvrent déjà les exigences du delta, et en dessiner une seconde version serait une copie concurrente :

| Vue exigée par les règles | Fait qui la rend sans objet |
|---|---|
| Composants | aucune partie ni dépendance ne change |
| Séquence nominale et refus | DF-ENT-5 montre déjà la recherche et son refus 400 (texte hors de 2 à 100 caractères, type inconnu, page invalide) ; DF-ENT-1 montre le suivi. DF-ENT-1 ne montre pas le refus 404 : la tâche 3.1 l'ajoute à son explication, sans redessiner la vue |
| Domaine | DF-ENT-4 montre déjà l'identifiant, les options et les combinaisons refusées ; aucun type, port ni record public ne change |
| Activité ou décision | aucune règle de décision ne change |
| États | aucun cycle de vie ne change |
| Persistance, paquets, cas d'utilisation, déploiement, contexte externe | ni table, ni dépendance entre modules, ni acteur, route ou outil, ni conteneur, ni système externe ne change |

## Objectifs et non-objectifs

**Objectifs :**
- écrire les bornes et les refus tels que le code les applique, avec leur preuve ;
- donner à chaque scénario nouveau un test qui le nomme ;
- soumettre au porteur les deux contradictions et les écarts, avec une recommandation.

**Non-objectifs :**
- modifier le code de production, contrat OpenAPI compris ;
- réécrire ENT-01-S3, ENT-03-S4, ENT-14, ENT-15 ou ENT-17 ;
- scinder ENT-09, ENT-11 ou ENT-17.

## Composants impactés, responsabilités et frontières

Non applicable — aucun composant n'est modifié ; `entites` et la couche `api` sont seulement décrits.

## Modèle de domaine et invariants

Non applicable — le modèle ne change pas ; voir DF-ENT-4 de la fiche.

## Traitements et interactions

Non applicable — voir DF-ENT-1 et DF-ENT-5 de la fiche.

## Règles de décision

Non applicable.

## Acteurs et cas d'utilisation

Non applicable — aucun acteur, écran, route ni outil nouveau.

## États et transitions

Non applicable.

## Contrats d'interface

Aucun changement. Les réponses décrites sont déjà dans le contrat (`argos-ui/src/api/openapi.json`) : 400, 401 et 429 de `GET /api/v1/entites`, 400, 401 et 404 de `POST /api/v1/entites/{id}/suivi`, 204 et 404 de `DELETE /api/v1/entites/{id}/suivi`. L'écart de la description du paramètre `type` est décrit dans « Écarts » et n'est pas corrigé ici (Q-3 de la proposition).

## Persistance et intégrité

Non applicable — aucune table, colonne ni contrainte ne change.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

Aucun changement. Les entités et leurs copies locales sont communes à l'instance ; seul le suivi est propre à un compte. ENT-03-S7 et ENT-11-S5 fixent le cloisonnement existant : un compte ne lit que son propre état de suivi et ne supprime que ses propres abonnements. ENT-11-S3 et ENT-11-S4 fixent le seuil sous lequel la base ne rend aucun nombre.

## Gestion des erreurs et reprise

Non applicable.

## Observabilité

Non applicable.

## Performance et stratégie de mesure

Non applicable.

## Compatibilité, migration et retour arrière

Non applicable — aucun déploiement. Retour arrière : retirer le delta avant archivage.

## Déploiement et systèmes externes

Non applicable.

## Recherche dans l'existant

Non applicable — le changement n'écrit aucun mécanisme. Pour les tests, le socle fournit déjà ce qu'il faut : `argos-server/src/test/java/io/argos/api/EntitesResourceTest.java` démarre l'application avec des jetons réels et des sources externes simulées ; `argos-server/src/test/java/io/argos/entites/CollecteEntitesTest.java` sert un flux de média et lit l'extrait gardé en base ; `argos-server/src/test/java/io/argos/entites/EntitesSuivieesTest.java` pose des suivis de plusieurs comptes.

## Décisions, alternatives et compromis

### D1 — Des scénarios ajoutés aux exigences en contradiction, sans toucher au point contesté

- **Statut** : [PROPOSITION].
- **Choix** : ENT-03, ENT-12, ENT-14 et ENT-15 reçoivent des scénarios de refus (404, 400) ; leur énoncé et ENT-03-S4 sont recopiés tels quels ; aucun scénario n'est écrit sur les valeurs par défaut d'un artiste ou d'un label, ni sur la liste des sources.
- **Justification** : les refus ne dépendent pas de l'arbitrage de Q-1 ni de Q-2 ; les écrire maintenant ne fixe aucun côté. Sert ENT-03, ENT-12, ENT-14, ENT-15.
- **Alternatives écartées** : attendre l'arbitrage pour tout le delta — les refus resteraient sans scénario ; écrire le scénario des valeurs par défaut musicales — il inscrirait ENT-14 et ENT-15 contre ENT-03-S4 avant la décision.
- **Compromis** : un second delta sur ces exigences suivra les réponses à Q-1 et à Q-2.
- **ADR** : non : décision locale.

### D2 — La borne de 100 caractères dans une exigence nouvelle

- **Statut** : [PROPOSITION].
- **Choix** : ENT-23 porte la longueur maximale, le texte absent et le caractère de contrôle ; ENT-02 garde sa borne de deux caractères et reçoit ses deux scénarios de borne.
- **Justification** : l'énoncé de ENT-02 ne dit rien d'un maximum, et y ajouter une règle changerait son texte sans décision ; il approche déjà 450 caractères.
- **Alternatives écartées** : scénarios de 100 et 101 caractères sous ENT-02 — un scénario porterait une règle absente de son exigence ; compléter ENT-22 — elle porte le décompte sans accents, décidé le 2026-12-16.
- **Compromis** : les bornes du texte se lisent dans ENT-02, ENT-22 et ENT-23 ; DF-ENT-5 les réunit.
- **ADR** : non.

### D3 — ENT-24 écrit la liste des types, le contrat n'est pas corrigé ici

- **Statut** : [PROPOSITION].
- **Choix** : ENT-24 énumère les dix types que le code accepte ; aucun scénario ne porte sur la description publiée dans le contrat.
- **Justification** : la spec ne disait rien du filtre ; la liste est le contrat lui-même (schéma `TypeEntite`). Un scénario sur la description échouerait contre le code livré, ce qui en ferait un correctif de code, hors de ce changement.
- **Alternatives écartées** : scénario « le contrat cite les dix types » — exigerait de modifier `EntitesResource` ; ne rien écrire — l'écart resterait sans exigence de référence.
- **Compromis** : la description du contrat reste fausse jusqu'au correctif de Q-3.
- **ADR** : non.

## Risques

- Archivage avant les réponses à Q-1 et à Q-2 → sans effet : les blocs recopiés gardent le texte en vigueur, contradictions comprises.
- Un test d'extrait qui dépend de la réduction en texte brut (ENT-08-S4, ENT-08-S5) → servir un texte sans balise ni espace de bord, et affirmer la longueur et le contenu de l'extrait.
- Un test de 100 caractères qui interroge une source externe → employer la source simulée de `EntitesResourceTest`, remise à zéro.

## Écarts code / tests / specs / documentation

| Écart | Sources comparées | Traitement |
|---|---|---|
| Huit sources dans ENT-01-S3, dix dans ENT-12 et le code | spec de référence ; `argos-server/src/main/java/io/argos/entites/SourceEntite.java:10-20` | Q-1 de la proposition |
| « Tous cochés » dans ENT-03-S4, trois options décochées dans ENT-14, ENT-15 et le code | spec de référence ; `argos-server/src/main/java/io/argos/entites/FamilleEvenement.java:35-37` | Q-2 de la proposition (F-Q47 de la fiche) |
| Description du paramètre `type` sans `ARTISTE` ni `LABEL` | `argos-server/src/main/java/io/argos/api/EntitesResource.java:83` et `98-107` | Q-3 de la proposition |
| Cache MusicBrainz limité à deux ressources, exigé « par MBID » sans réserve | ENT-17 ; `argos-server/src/main/java/io/argos/ingestion/musicbrainz/ClientMusicBrainz.java:146-177` | Q-4 de la proposition |
| Explication de DF-ENT-1 : « tous les types » par défaut, sans le cas de la musique ni le refus 404 | fiche ; code ci-dessus | tâche 3.1 |

## Stratégie de vérification

Niveau « intégration » : application démarrée et base réelle, comme `argos-server/src/test/java/io/argos/api/EntitesResourceTest.java`, qui porte déjà des preuves de même nature.

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ENT-02-S4, ENT-02-S5 | intégration | assertions présentes dans `EntitesResourceTest#leTexteCompteDeDeuxACentCaracteres` ; à extraire | à renommer |
| ENT-02-S6, ENT-03-S5, ENT-03-S6 | intégration | assertions présentes dans `EntitesResourceTest#sansJetonLaRechercheEtLeSuiviSontRefuses` et `#uneEntiteInconnueOuMalFormeeEstIntrouvable` ; à extraire | à renommer |
| ENT-03-S7, ENT-11-S5 | intégration | `EntitesResourceTest#lesSuivisSontPersonnels` ; à scinder | à renommer |
| ENT-08-S4, ENT-08-S5 | intégration | méthodes à écrire dans `CollecteEntitesTest` | à écrire |
| ENT-11-S3, ENT-11-S4 | intégration | `EntitesSuivieesTest#leSeuilEstDeCinqComptes` ; à scinder | à renommer |
| ENT-12-S4 | intégration | méthode à écrire dans `EntitesResourceTest` | à écrire |
| ENT-14-S2, ENT-14-S3, ENT-15-S2 | intégration | `EntitesResourceTest#uneOptionMusicaleInconnuePourLeTypeEstRefusee` ; à scinder | à renommer |
| ENT-23-S1, ENT-23-S5 | intégration | méthodes à écrire dans `EntitesResourceTest` | à écrire |
| ENT-23-S2, ENT-23-S3 | intégration | assertions présentes dans `EntitesResourceTest#leTexteCompteDeDeuxACentCaracteres` ; à extraire et compléter (code et attribut) | à renommer et compléter |
| ENT-23-S4 | intégration | `EntitesResourceTest#leTexteNePorteAucunCaractereDeControle` | à renommer |
| ENT-24-S1, ENT-24-S4 | intégration | `EntitesResourceTest#leTypeRestreintLaRecherche` et `#uneEntiteLocaleEtExterneNeFaitQuUnResultat` | à renommer |
| ENT-24-S2 | intégration | `EntitesResourceTest#ent12S1LesHomonymesMusicauxSontRestituesAvecLeurIndice` (type `ARTISTE`) | écrit, non exécuté pour ce changement |
| ENT-24-S3 | intégration | méthode à écrire dans `EntitesResourceTest` | à écrire |

## Documentation durable impactée

- [/docs/specifications/entites-suivies.md](/docs/specifications/entites-suivies.md) : en-tête (changement cité), règles métier (ENT-23, ENT-24), explication de DF-ENT-1, « Écarts constatés », questions ouvertes, critères d'acceptation, traçabilité.
- [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de la capacité et inventaire OpenSpec.
- Aucune vue dessinée : rien à reporter vers une fiche ni vers arc42.

## Questions ouvertes

Aucune question propre à la conception ; Q-1 à Q-6 sont dans la proposition.
