# Conception : lever les contradictions de la spec des entités suivies et y inscrire les refus du code

**Niveau de conception** : non applicable — le changement ne modifie aucun comportement exécutable. Il inscrit dans la spec `entites-suivies` des bornes et des refus que le code applique déjà, y écrit les décisions du porteur du 2026-12-24 sur deux contradictions et sur le cache MusicBrainz, et y ajoute des tests. Ce document porte les preuves `chemin:ligne` de chaque exigence et la stratégie de vérification ; les autres sections du gabarit sont sans objet.

## Contexte technique

Tous les faits ci-dessous sont [EXISTANT], lus dans le worktree le 2026-12-24. Les tests de la « Stratégie de vérification » réussissent. La motivation est dans `proposal.md`.

| Sujet | Comportement du code | Preuve |
|---|---|---|
| Sources d'identifiant | dix sources : six de TMDB, `mb-artiste`, `mb-label`, `univers`, `media` | `argos-server/src/main/java/io/argos/entites/SourceEntite.java:10-20` ; `argos-server/src/test/java/io/argos/entites/IdentifiantEntiteTest.java:18-24` |
| Types d'événements par défaut | cinéma : `ACTUALITES`, `BANDES_ANNONCES`, `SORTIES` ; artiste et label : `ACTUALITES` et `PARUTIONS` ; aucun format | `argos-server/src/main/java/io/argos/entites/FamilleEvenement.java:16-37` ; `argos-server/src/main/java/io/argos/entites/OptionsSuivi.java:39-42` et `53-56` |
| Types d'événements proposés | artiste : `ACTUALITES`, `PARUTIONS`, `REEDITIONS`, `PARTICIPATIONS` ; label : les mêmes sans `PARTICIPATIONS` ; un type non proposé est refusé, option `evenements` | `argos-server/src/main/java/io/argos/entites/FamilleEvenement.java:17-28` ; `argos-server/src/main/java/io/argos/entites/OptionsSuivi.java:43-49` |
| Formats | réservés aux artistes et aux labels, parmi `VINYLE`, `CD`, `CASSETTE`, `NUMERIQUE` ; refus, option `formats` | `argos-server/src/main/java/io/argos/entites/OptionsSuivi.java:53-62` et `87-97` |
| Refus d'une option | `OptionInvalideException` devient 400 `DONNEE_INVALIDE`, l'attribut nommant l'option | `argos-server/src/main/java/io/argos/api/SuiviDesEntites.java:127-134` |
| Texte cherché | espaces de bord retirés, puis 400 `DONNEE_INVALIDE`, attribut `q`, si le texte est absent, compte moins de 2 ou plus de 100 caractères, ou porte un caractère de contrôle ; lu avant l'appel de la recherche | `argos-server/src/main/java/io/argos/api/EntitesResource.java:87-95` et `131-136` ; `argos-server/src/main/java/io/argos/entites/RechercheEntites.java:52-55` |
| Filtre `type` | absent ou vide : tous les types ; sinon nom de `TypeEntite` lu sans casse ni espaces de bord ; inconnu : 400 `DONNEE_INVALIDE`, attribut `type` | `argos-server/src/main/java/io/argos/api/EntitesResource.java:98-107` ; `argos-server/src/main/java/io/argos/entites/TypeEntite.java:5` |
| Description du paramètre `type` | nomme les dix types ; paramètre de type chaîne dans le contrat | `argos-server/src/main/java/io/argos/api/EntitesResource.java:83` ; `argos-ui/src/api/openapi.json:4726` ; `DescriptionTypeEntiteTest` |
| Identifiant mal formé | l'analyse ne rend rien : 404 pour le détail, le suivi et la fin de suivi, avant tout accès à une source | `argos-server/src/main/java/io/argos/api/EntitesResource.java:188-191` |
| Identifiant musical | MBID de 36 caractères en minuscules ; tout autre texte est mal formé | `argos-server/src/main/java/io/argos/entites/IdentifiantEntite.java:20` ; `argos-server/src/test/java/io/argos/entites/IdentifiantEntiteTest.java:42-56` |
| Entité inconnue | ni copie locale ni source : 404 pour le détail et le suivi ; les options sont lues avant la résolution | `argos-server/src/main/java/io/argos/api/SuiviDesEntites.java:84-103` |
| Fin de suivi | supprime les seuls abonnements personnels de l'appelant ; sans suivi, 204 si l'entité est connue, 404 sinon | `argos-server/src/main/java/io/argos/api/SuiviDesEntites.java:111-115` ; `argos-server/src/main/java/io/argos/api/EntitesResource.java:182-186` |
| État de suivi restitué | calculé sur les abonnements personnels actifs de l'appelant seul | `argos-server/src/main/java/io/argos/api/SuiviDesEntites.java:170-183` |
| Nombre de comptes | rendu par la base pour un univers ou un média seulement, quand au moins 5 comptes distincts ont un abonnement personnel actif | `argos-server/src/main/resources/db/migration/V43__entites_suivies.sql:242-253` |
| Extrait d'un article | les 300 premiers caractères du texte brut ; un texte de 300 caractères ou moins est gardé entier | `argos-server/src/main/java/io/argos/entites/CollecteEntites.java:54` et `175` ; `argos-server/src/main/java/io/argos/commun/Conversions.java:35-37` |
| Cache MusicBrainz | une réponse n'est gardée que si l'appel nomme une ressource : l'identité (`identite-…`) et le groupe d'une édition (`groupe-edition`) ; les pages de groupes de parutions et d'éditions, les crédits et les sous-labels passent `null` et sont relus | `argos-server/src/main/java/io/argos/ingestion/musicbrainz/ClientMusicBrainz.java:146-177` et `216-229` ; `ClientMusicBrainzTest#ent25S1IdentiteRelueDepuisLeCache`, `#ent25S2GroupeDUneEditionReluDepuisLeCache`, `#ent25S3PageDeGroupesRelueALaSource` |
| Collecte unique par passage | un artiste suivi par deux comptes : une lecture de ses groupes de parutions et une de ses éditions ; une entité sans abonnement : aucune requête | `CollecteMusiqueCreditsEtPassagesTest#ent26S1ArtisteSuiviParDeuxComptesLuUneFois`, `#ent26S2EntiteSansAbonnementNonCollectee` |
| Texte sans caractère une fois sans accents | refusé avec l'attribut `q` par `RechercheEntites.chercher`, avant toute lecture | `TexteChercheMinimalTest` |

## Exigences couvertes

| Exigence | Section(s) de conception | Diagramme(s) |
|---|---|---|
| ENT-01 | Contexte technique (sources d'identifiant) ; D1 | DF-ENT-4 de la fiche (existant) |
| ENT-02 | Contexte technique (texte cherché) | DF-ENT-5 de la fiche (existant) |
| ENT-03 | Contexte technique (types d'événements par défaut, identifiant mal formé, entité inconnue, fin de suivi) ; D1 | DF-ENT-1 de la fiche (existant) |
| ENT-08 | Contexte technique (extrait) | aucun |
| ENT-11 | Contexte technique (nombre de comptes, état de suivi) | aucun |
| ENT-12 | Contexte technique (identifiant musical) ; D1 | DF-ENT-4 de la fiche (existant) |
| ENT-14 | Contexte technique (formats, types proposés) ; D1 | DF-ENT-4 de la fiche (existant) |
| ENT-15 | Contexte technique (types proposés) ; D1 | DF-ENT-4 de la fiche (existant) |
| ENT-17 | Contexte technique (cache MusicBrainz, collecte unique) ; D4 | aucun |
| ENT-22 | Contexte technique (texte sans caractère une fois sans accents) ; D5 | DF-ENT-5 de la fiche (existant) |
| ENT-23 | Contexte technique (texte cherché) ; D2 | DF-ENT-5 de la fiche (existant) |
| ENT-24 | Contexte technique (filtre `type`) ; D3 | DF-ENT-5 de la fiche (existant) |
| ENT-25 | Contexte technique (cache MusicBrainz) ; D4 | aucun |
| ENT-26 | Contexte technique (collecte unique par passage) ; D4 | aucun |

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
- écrire dans le delta les réponses du porteur à Q-1, Q-2, Q-4, Q-5 et Q-6 [DÉCISION — porteur du projet, 2026-12-24].

**Non-objectifs :**
- modifier le code de production, contrat OpenAPI compris ;
- réécrire l'énoncé de ENT-01, ENT-03, ENT-14 ou ENT-15 : seuls leurs scénarios changent ;
- scinder ENT-09 ou ENT-11 ;
- inscrire la durée du cache MusicBrainz, question F-Q53 de la fiche.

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

Aucun changement. Les réponses décrites sont déjà dans le contrat (`argos-ui/src/api/openapi.json`) : 400, 401 et 429 de `GET /api/v1/entites`, 400, 401 et 404 de `POST /api/v1/entites/{id}/suivi`, 204 et 404 de `DELETE /api/v1/entites/{id}/suivi`. La description du paramètre `type` nomme les dix types acceptés, correctif livré à part (Q-3 de la proposition, tâche 5.1).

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

### D1 — Le texte le plus récent et le code dans ENT-01-S3 et ENT-03-S4

- **Statut** : [DÉCISION — porteur du projet, 2026-12-24].
- **Choix** : ENT-01-S3 énumère les dix sources de `SourceEntite` ; ENT-03-S4 dit « les types d'événements cochés par défaut du type d'entité » ; ENT-03-S8 donne les valeurs d'un artiste et d'un label (`ACTUALITES` et `PARUTIONS`, aucun format). Les énoncés de ENT-01, ENT-03, ENT-12, ENT-14 et ENT-15 sont recopiés tels quels ; ENT-03, ENT-12, ENT-14 et ENT-15 reçoivent en plus leurs scénarios de refus (404, 400).
- **Justification** : ENT-12, ENT-14 et ENT-15 sont plus récentes que les scénarios qu'elles contredisent, et le code les suit (`argos-server/src/main/java/io/argos/entites/SourceEntite.java:10-20`, `argos-server/src/main/java/io/argos/entites/FamilleEvenement.java:16-37`). Sert ENT-01, ENT-03, ENT-12, ENT-14, ENT-15.
- **Alternatives écartées** : tout cocher pour la musique — contredit ENT-14 et ENT-15 et modifie le code ; scénario des valeurs par défaut sous ENT-14 et sous ENT-15 — la règle « types cochés par défaut » est celle d'ENT-03, et deux scénarios la diraient deux fois.
- **Compromis** : les valeurs par défaut de la musique se lisent dans ENT-03-S8, « décochés par défaut » dans ENT-14 et ENT-15.
- **ADR** : non : décision locale.

### D2 — La borne de 100 caractères dans une exigence nouvelle

- **Statut** : [DÉCISION — porteur du projet, 2026-12-24] pour la valeur ; [PROPOSITION] pour le rangement.
- **Choix** : ENT-23 porte la longueur maximale, le texte absent et le caractère de contrôle ; ENT-02 garde sa borne de deux caractères et reçoit ses deux scénarios de borne.
- **Justification** : l'énoncé de ENT-02 ne dit rien d'un maximum, et y ajouter une règle changerait son texte sans décision ; il approche déjà 450 caractères.
- **Alternatives écartées** : scénarios de 100 et 101 caractères sous ENT-02 — un scénario porterait une règle absente de son exigence ; compléter ENT-22 — elle porte le décompte sans accents, décidé le 2026-12-16.
- **Compromis** : les bornes du texte se lisent dans ENT-02, ENT-22 et ENT-23 ; DF-ENT-5 les réunit.
- **ADR** : non.

### D3 — ENT-24 écrit la liste des types, le contrat n'est pas corrigé ici

- **Statut** : [EXISTANT] pour la liste des types, prouvée par les tests ; [PROPOSITION] pour l'absence de scénario sur la description.
- **Choix** : ENT-24 énumère les dix types que le code accepte ; aucun scénario ne porte sur la description publiée dans le contrat.
- **Justification** : la spec ne disait rien du filtre ; la liste est le contrat lui-même (schéma `TypeEntite`). La description du contrat est un texte, que `DescriptionTypeEntiteTest` tient égal à l'énumération.
- **Alternatives écartées** : scénario « le contrat cite les dix types » — répéterait la liste d'ENT-24 ; ne rien écrire — le filtre resterait sans exigence de référence.
- **Compromis** : la description du contrat est corrigée hors de ce changement (tâche 5.1).
- **ADR** : non.

### D4 — ENT-17 scindée : débit, cache restreint, collecte unique

- **Statut** : [DÉCISION — porteur du projet, 2026-12-24] pour la restriction du cache et la scission ; [PROPOSITION] pour le découpage en trois.
- **Choix** : ENT-17, renommée « Débit MusicBrainz », garde le débit, le `User-Agent` et la reprise sur 503, avec ENT-17-S1 et ENT-17-S2 ; ENT-25 porte le cache des réponses qui ne changent pas (identité, groupe d'une édition) et interdit celui des autres ; ENT-26 porte la collecte unique par passage.
- **Justification** : l'énoncé d'origine réunit quatre comportements. Les deux scénarios existants portent sur le débit et le 503 : ils restent sous ENT-17, et aucun scénario n'est retiré. Garder 30 jours les pages de parutions masquerait les nouveautés que la collecte cherche. Sert ENT-17, ENT-25, ENT-26.
- **Alternatives écartées** : garder le cache dans ENT-17 et ne sortir que la collecte unique — l'énoncé réunirait encore débit et cache ; une exigence de plus pour la reprise sur 503 — ENT-17-S2 devrait quitter ENT-17, donc un retrait et un ajout sous un autre nom.
- **Compromis** : la durée du cache (30 jours, `argos-server/src/main/java/io/argos/ingestion/musicbrainz/ClientMusicBrainz.java:65`) n'est pas dans ENT-25 : elle n'a pas de source validée et reste la question F-Q53 de la fiche. Le titre d'ENT-17 change par une section RENAMED.
- **ADR** : non.

### D5 — ENT-22-S2 se termine comme ENT-22-S1

- **Statut** : [DÉCISION — porteur du projet, 2026-12-24].
- **Choix** : la clause « la colonne normalisée et la normalisation ne changent pas » laisse la place à « aucune base ni source externe n'est interrogée ».
- **Justification** : la première ne s'observe par aucune réponse ; la seconde est celle d'ENT-22-S1 et le refus précède toute lecture (`argos-server/src/main/java/io/argos/api/EntitesResource.java:87-95`). Sert ENT-22.
- **Alternatives écartées** : retirer la clause — le scénario perdrait son effet conservé.
- **Compromis** : l'absence de lecture se prouve par des doublures de la base, des catalogues et de la source externe, appariées à une recherche acceptée qui les interroge toutes (tâche 2.9).
- **ADR** : non.

## Risques

- Archivage du renommage d'ENT-17 → la section RENAMED s'applique avant MODIFIED : le bloc modifié porte le nouveau titre ; `openspec validate --strict` le contrôle.
- Un test d'extrait qui dépend de la réduction en texte brut (ENT-08-S4, ENT-08-S5) → servir un texte sans balise ni espace de bord, et affirmer la longueur et le contenu de l'extrait.
- Un test de 100 caractères qui interroge une source externe → employer la source simulée de `EntitesResourceTest`, remise à zéro.

## Écarts code / tests / specs / documentation

| Écart | Sources comparées | Traitement |
|---|---|---|
| Huit sources dans ENT-01-S3 de la spec de référence, dix dans ENT-12 et le code | spec de référence ; `argos-server/src/main/java/io/argos/entites/SourceEntite.java:10-20` | delta : ENT-01-S3 (D1) |
| « Tous cochés » dans ENT-03-S4 de la spec de référence, trois options décochées dans ENT-14, ENT-15 et le code | spec de référence ; `argos-server/src/main/java/io/argos/entites/FamilleEvenement.java:35-37` | delta : ENT-03-S4, ENT-03-S8 (D1) ; F-Q47 de la fiche close par la tâche 3.1 |
| Description du paramètre `type` sans `ARTISTE` ni `LABEL` à la date de la revue | `argos-server/src/main/java/io/argos/api/EntitesResource.java:83` et `98-107` | clos par la tâche 5.1 |
| Cache MusicBrainz limité à deux ressources, exigé « par MBID » sans réserve dans la spec de référence | ENT-17 ; `argos-server/src/main/java/io/argos/ingestion/musicbrainz/ClientMusicBrainz.java:146-177` | delta : ENT-25 (D4) |
| Explication de DF-ENT-1 : « tous les types » par défaut, sans le cas de la musique ni le refus 404 | fiche ; code ci-dessus | tâche 3.1 |

## Stratégie de vérification

Niveau « intégration » : application démarrée et base réelle, comme `argos-server/src/test/java/io/argos/api/EntitesResourceTest.java`. Les bornes et le filtre de la recherche ont leur classe, `argos-server/src/test/java/io/argos/api/RechercheEntitesResourceTest.java` : réunies, les deux dépasseraient 800 lignes.

| Exigence / scénario | Niveau de test | Moyen de preuve | État |
|---|---|---|---|
| ENT-02-S4, ENT-02-S5 | intégration | `RechercheEntitesResourceTest#ent02S4TexteDeDeuxCaracteresAccepte`, `#ent02S5TexteDUnCaractereRefuse` | réussi |
| ENT-02-S6, ENT-03-S5, ENT-03-S6 | intégration | `RechercheEntitesResourceTest#ent02S6RechercheSansJetonRefusee` ; `EntitesResourceTest#ent03S5EntiteInconnueIntrouvable`, `#ent03S6IdentifiantMalFormeIntrouvable` | réussi |
| ENT-01-S3 | unitaire | `IdentifiantEntiteTest#ent01S3SourcesDIdentifiant` | réussi |
| ENT-03-S4 | unitaire | `OptionsSuiviTest#ent03S4OptionsParDefaut` (cinéma), `#ent14EtEnt15LesOptionsMusicalesSontDecocheesParDefaut` (musique) | réussi |
| ENT-03-S8 | intégration | `EntitesResourceTest#ent03S8OptionsParDefautDUnArtisteEtDUnLabel` | réussi |
| ENT-03-S7, ENT-11-S5 | intégration | `EntitesResourceTest#ent03S7NePlusSuivreNeToucheQueSonPropreSuivi`, `#ent11S5SuiviInvisibleDUnAutreCompte` | réussi |
| ENT-08-S4, ENT-08-S5 | intégration | `CollecteEntitesTest#ent08S4TexteDeTroisCentsCaracteresGardeEntier`, `#ent08S5TexteDeTroisCentUnCaracteresCoupe` | réussi |
| ENT-11-S3, ENT-11-S4 | intégration | `EntitesSuivieesTest#ent11S3MediaSuiviParCinqComptes`, `#ent11S4UniversSuiviParQuatreComptes` ; par l'API, `EntitesResourceTest#ent11S3LeNombreDeComptesDUnMedia`, `#ent11S2LeNombreDeComptesDUnUnivers` | réussi |
| ENT-12-S4 | intégration | `EntitesResourceTest#ent12S4IdentifiantMusicalMalFormeIntrouvable` | réussi |
| ENT-14-S2, ENT-14-S3, ENT-15-S2 | intégration | `EntitesResourceTest#ent14S2FormatInconnuRefuse`, `#ent14S3OptionsMusicalesRefuseesPourUnFilm`, `#ent15S2ParticipationsRefuseesPourUnLabel` | réussi |
| ENT-17-S1, ENT-17-S2 | unitaire (serveur simulé) | `ClientMusicBrainzTest#ent17S1DeuxRequetesSuccessivesSontEspaceesDUneSecondeAuMoins`, `#ent17S2UneReponse503FaitAttendrePuisReprendLaMemeRequete` | réussi |
| ENT-22-S2 | unitaire | `TexteChercheMinimalTest#ent22S2UnTexteDontLesSignesCombinantsNonLatinsSontRetiresEstRefuse`, avec des doublures qui notent chaque lecture | réussi |
| ENT-25-S1, ENT-25-S2 | unitaire (serveur simulé) | `ClientMusicBrainzTest#ent25S1IdentiteRelueDepuisLeCache`, `#ent25S2GroupeDUneEditionReluDepuisLeCache` | réussi |
| ENT-25-S3 | unitaire (serveur simulé) | `ClientMusicBrainzTest#ent25S3PageDeGroupesRelueALaSource` | réussi |
| ENT-26-S1, ENT-26-S2 | intégration | `CollecteMusiqueCreditsEtPassagesTest#ent26S1ArtisteSuiviParDeuxComptesLuUneFois`, `#ent26S2EntiteSansAbonnementNonCollectee` | réussi |
| ENT-23-S1, ENT-23-S5 | intégration | `RechercheEntitesResourceTest#ent23S1TexteDeCentCaracteresAccepte`, `#ent23S5EspacesDeBordNonComptes` | réussi |
| ENT-23-S2, ENT-23-S3 | intégration | `RechercheEntitesResourceTest#ent23S2TexteDeCentUnCaracteresRefuse`, `#ent23S3TexteAbsentRefuse` | réussi |
| ENT-23-S4 | intégration | `RechercheEntitesResourceTest#ent23S4CaractereDeControleRefuse` | réussi |
| ENT-24-S1, ENT-24-S4 | intégration | `RechercheEntitesResourceTest#ent24S1RechercheRestreinteAuxFilms`, `#ent24S4TypeInconnuRefuse` | réussi |
| ENT-24-S2 | intégration | `RechercheEntitesResourceTest#ent24S2RechercheRestreinteAuxArtistes` | réussi |
| ENT-24-S3 | intégration | `RechercheEntitesResourceTest#ent24S3TypeEnMinuscules` | réussi |

## Documentation durable impactée

- [/docs/specifications/entites-suivies.md](/docs/specifications/entites-suivies.md) : en-tête (changement cité), règles métier (ENT-17, ENT-23 à ENT-26), explication de DF-ENT-1, « Écarts constatés », questions F-Q47 et F-Q53, critères d'acceptation, traçabilité.
- [/docs/specifications/README.md](/docs/specifications/README.md) : ligne de la capacité ; l'inventaire OpenSpec se met à jour à l'archivage.
- Arc42 §8.7 (ligne V44) et D-13 : le cache `cache_musicbrainz` renvoie à ENT-25.
- Aucune vue dessinée : rien à reporter vers une fiche ni vers arc42.

## Questions ouvertes

Aucune question propre à la conception ; Q-1 à Q-6 sont dans la proposition, avec leur réponse du 2026-12-24.
