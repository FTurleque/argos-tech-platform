# Proposition : inscrire les limites et les refus de la veille web

Type de changement : **documentaire** (spécification), avec des tests à écrire, à renommer ou à extraire. Aucun code de production n'est modifié. Partie touchée (carte des parties) : **Veille web et recherche** (`signal`, sous-paquet `web`, et le récupérateur `ingestion.web`), lue par les **Surfaces** (`api`).

## Why — Pourquoi

La [revue des spécifications du 24 décembre 2026](/docs/specifications/revue-2026-12-24.md), section « veille-rss-web », relève que la spec ne dit pas ce que le code applique : six règles livrées n'ont pas d'exigence (50 sources personnelles, adresse déjà suivie, débit par compte, taille et profondeur d'un flux, bornes d'un passage planifié) [EXISTANT], plusieurs bornes n'ont pas de scénario à la valeur exacte, et les exigences WEB-01, WEB-02, WEB-05 et WEB-06 n'ont pas de scénario pour l'appelant d'un autre compte ou d'un autre espace. Le porteur a décidé de traiter la revue par un changement par capacité, et a validé la limite de 50 sources web personnelles à sa valeur actuelle comme exigence [DÉCISION — porteur du projet, 2026-12-24].

## What Changes — Changements

- **WEB-14 ajoutée** [EXIGENCE] : 50 sources personnelles par compte au plus ; la cinquante et unième est refusée par un 409 `LIMITE_SOURCES`, sans requête vers l'adresse.
- **WEB-15 ajoutée** : adresse déjà suivie par le même compte ou le même espace refusée par un 409 `SOURCE_EXISTANTE`, adresses comparées sous leur forme canonique.
- **WEB-16 ajoutée** : 10 demandes par compte et par minute (ajout, collecte à la demande, résumé IA), 429 `LIMITE_DEBIT` au-delà.
- **WEB-17 et WEB-18 ajoutées** : flux de plus de 10 000 éléments (`FLUX_TROP_LONG`) ou imbriqué sur plus de 512 niveaux (`FLUX_TROP_PROFOND`) refusé.
- **WEB-19 et WEB-20 ajoutées** : un passage planifié collecte au plus 200 sources et n'en commence aucune 4 minutes après son début.
- **WEB-01, WEB-02, WEB-05, WEB-06 modifiées** : scénarios de l'appelant d'un autre compte ou d'un autre espace, et cas sans effet d'une page surveillée ; texte des exigences inchangé.
- **WEB-03 modifiée** : scénarios du port non autorisé, des 5 redirections et du délai de 10 s ; texte inchangé.
- **WEB-05 modifiée** : la ligne Source renvoie à arc42 §8.3, où la déduplication est décrite, au lieu de §6.1.
- **WEB-07, WEB-12 modifiées** : WEB-07-S4 et WEB-12-S4, qui réunissaient plusieurs cas, n'en gardent qu'un ; WEB-07-S5, WEB-12-S8 et WEB-12-S9 portent les autres.
- **WEB-08, WEB-10 modifiées** : scénarios à la borne exacte et juste au-delà (40 et 41 caractères ; 8 Mio et 8 Mio plus un octet).

Aucune rupture de contrat : chaque comportement est celui du code livré.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — aucune capacité nouvelle.

### Modified Capabilities — Capacités modifiées

- `veille-rss-web` : WEB-01, WEB-02, WEB-03, WEB-05, WEB-06, WEB-07, WEB-08, WEB-10 et WEB-12 modifiées ; WEB-14 à WEB-20 ajoutées. WEB-14 est le premier numéro libre : la spec de référence va jusqu'à WEB-13, et ni les changements actifs, ni les archives, ni le registre [/docs/specifications/README.md](/docs/specifications/README.md) ne citent de numéro supérieur (recherche du 2026-12-24).

## Périmètre

### Inclus

| Constat de la revue | Type | Traitement |
|---|---|---|
| 50 sources personnelles sans exigence | c | WEB-14 [EXIGENCE], scénarios à 50 et à 51 |
| `SOURCE_EXISTANTE` sans exigence | c | WEB-15 |
| 10 requêtes par minute sans exigence | c | WEB-16, scénarios à 10 et à 11 |
| 10 000 éléments, 512 niveaux sans exigence | c | WEB-17, WEB-18 |
| 200 sources et 4 minutes par passage sans exigence | c | WEB-19, WEB-20 |
| WEB-01, WEB-05, WEB-06 : pas de scénario autre espace | a | WEB-01-S3 à S5, WEB-05-S2, WEB-06-S2 et S3 |
| WEB-02 : aucun échec | a | WEB-02-S2 à S4 |
| WEB-03 : durée sans valeur (10 s, 5 redirections, ports 80 et 443) | b | WEB-03-S3 à S6, les valeurs étant dans les scénarios |
| WEB-05 : Source « arc42 §6.1 » | f | Source corrigée en arc42 §8.3 |
| WEB-07-S4 : deux scénarios en un | forme | WEB-07-S4 réduit au certificat valide, WEB-07-S5 |
| WEB-08 : borne 40 hors exigence | b | WEB-08-S5 et S6 |
| WEB-10 : 8 Mio exact | b | WEB-10-S4 et S5 |
| WEB-12-S4 : trois issues | c | WEB-12-S4 réduit au succès, WEB-12-S8 et S9 |

### Exclu

- **WEB-03, texte de l'exigence** : il réunit le refus des adresses interdites et la borne de durée, sans valeur. Y inscrire 10 s, 5 redirections et les ports change le texte d'une exigence sans décision du porteur, et la scinder déplace WEB-03-S1 et S2 : voir Q-3. Les valeurs sont dans les scénarios ajoutés.
- **WEB-03, 32 Kio d'en-têtes** : la borne exacte est appliquée par le client HTTP (`setMaxHeaderSize`), dont le comportement à 32 768 octets exacts n'a pas été vérifié ; aucun scénario de borne n'est écrit : voir Q-3.
- **WEB-04 non observable** (« ne doit pas être interprété comme une instruction ») : sa reformulation change le texte d'une exigence : voir Q-6.
- **WEB-08, texte de l'exigence** : la valeur 40 reste hors du texte : voir Q-4. WEB-08-S4 n'est pas modifié.
- **WEB-09 et WEB-11 non atomiques** : leur scission déplace leurs scénarios vers d'autres identifiants ; elle n'est pas simple.
- **WEB-12-S7** (pic du tas « consigné dans un rapport versionné », artefact de test) : recopié sans modification : voir Q-5.
- **Résumés de veille par jour et par espace** (50) : quota de la passerelle IA, changement `inscrire-quotas-et-refus-de-la-passerelle-ia` (IAG-19). WEB-16 ne porte que la limite de débit de la route, appliquée avant tout appel à la passerelle.
- **Éléments d'un flux enregistrés par collecte** (100, `argos.veille-web.elements-max`) : règle du code que ni la fiche ni la revue ne citent : voir Q-7.
- Capacité d'analyse (une analyse à la fois, 20 s d'attente), report de la collecte avant récupération, attente doublée après un échec, suppression avec le compte : règles de la fiche sans exigence, que la revue ne relève pas pour ce changement.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur | ajoute et collecte ses sources personnelles ; reçoit les refus `LIMITE_SOURCES`, `SOURCE_EXISTANTE`, `LIMITE_DEBIT` | [EXISTANT] |
| Administrateur d'espace | ajoute les sources de son espace, non comptées dans la limite personnelle | [EXISTANT] |
| Utilisateur d'un autre compte ou d'un autre espace | ne voit ni ne déclenche rien (404) | [EXISTANT] |
| Planificateur | collecte les sources échues dans les bornes d'un passage | [EXISTANT] |
| Porteur du projet | a validé la limite de 50 et le découpage de la revue | [DÉCISION] 2026-12-24 |

Surfaces : l'API REST porte tous les refus décrits. L'IHM, et le client desktop qui l'embarque, ne lisent que la liste des sources et le rangement dans un thème (fiche, « Écarts constatés ») : l'ajout et la collecte à la demande restent à l'API. Le serveur MCP est en lecture seule (ARCH-0059) et n'expose ni ajout ni collecte : aucune de ces limites ne le concerne.

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| 50 sources web personnelles, valeur actuelle validée comme exigence | [DÉCISION] | porteur du projet, 2026-12-24, [/docs/specifications/revue-2026-12-24.md](/docs/specifications/revue-2026-12-24.md), « Décisions du porteur » ; Q-3 de la [fiche](/docs/specifications/veille-rss-web.md), 2026-11-16 |
| Valeur 50, comparaison « nombre ≥ 50 » avant toute requête, code `LIMITE_SOURCES`, réponse 409 | [EXISTANT] | `argos-server/src/main/java/io/argos/signal/web/SourcesWeb.java:95-96`, `110-118`, `229-239` ; `argos-server/src/main/resources/application.properties:200` ; `argos-server/src/main/java/io/argos/api/GestionErreurs.java:70-71` |
| Adresse déjà suivie : unicité par espace ou par propriétaire, forme canonique, 409 `SOURCE_EXISTANTE` | [EXISTANT] | `argos-server/src/main/resources/db/migration/V10__veille_rss_web.sql:30` ; `argos-server/src/main/java/io/argos/signal/web/SourcesWeb.java:183-186` et `280-282` ; `argos-server/src/main/java/io/argos/signal/web/Deduplication.java:44-57` |
| 10 demandes par minute et par compte, 429 `LIMITE_DEBIT`, `Retry-After: 60`, refus journalisé | [EXISTANT] | `argos-server/src/main/java/io/argos/api/VeilleWebResource.java:103-104`, `131`, `188`, `249` ; `argos-server/src/main/java/io/argos/commun/securite/LimiteurDebit.java:62-79` ; `argos-server/src/main/java/io/argos/api/GestionErreurs.java:86-93` |
| 10 000 éléments et 512 niveaux par flux | [DÉCISION] | porteur du projet, 2026-12-04, fiche, « Règles métier » ; `argos-server/src/main/java/io/argos/ingestion/web/BornesFlux.java:93-98` |
| 200 sources et 4 minutes par passage | [EXISTANT] | `argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java:118-122` et `147-158` ; `argos-server/src/main/java/io/argos/signal/web/StockActualites.java:194-197` |
| 5 redirections, 10 s, ports 80 et 443, 8 Mio | [EXISTANT] | `argos-server/src/main/java/io/argos/ingestion/web/RecuperateurWeb.java:150-162` et `268-271` ; `argos-server/src/main/java/io/argos/ingestion/web/GardeAdresses.java:106-108` ; `argos-server/src/main/resources/application.properties:202-211` |
| Thème de 40 caractères au plus | [DÉCISION] | porteur du projet, 2026-12-08, fiche, « Règles métier » ; `argos-server/src/main/java/io/argos/signal/web/NomsDeTheme.java:18` et `112` |
| Non-membre 404, rôle insuffisant 403, refus journalisés, avant toute récupération | [EXISTANT] | `argos-server/src/main/java/io/argos/api/VeilleWebResource.java:129-135`, `257-264` et `277-283` |
| Première lecture d'une page sans élément ; contenu inchangé sans élément | [EXISTANT] | `argos-server/src/main/java/io/argos/signal/web/StockActualites.java:214-239` |
| Déduplication décrite en arc42 §8.3 | [EXISTANT] | `docs/architecture/arc42/08-concepts-transverses.md`, ligne 133, section 8.3 « Sécurité » |

## Écarts constatés

- **Preuves manquantes** : la limite de 50 n'est testée qu'au refus (50 sources posées en base, puis un ajout refusé), sans l'ajout accepté à 49 ni l'absence de requête sortante (`argos-server/src/test/java/io/argos/chain/VeilleWebTest.java:274-287`) ; le nombre de redirections est testé avec une borne de 3, pas avec la valeur livrée ; la limite de débit est testée avec une borne de 3 et sans le résumé IA (la fiche le dit déjà) ; la durée d'un passage n'est pas testée à 4 minutes exactes ; aucun test ne récupère un contenu de 8 388 608 octets exacts. Les tâches les ajoutent.
- **Ordre des refus à l'ajout** : `SOURCE_EXISTANTE` vient de l'index unique, à l'insertion, donc après la récupération de l'adresse ; `LIMITE_SOURCES` est vérifié avant toute requête, et revérifié à l'insertion sous un verrou. WEB-15 n'exige donc pas l'absence de requête sortante ; WEB-14 l'exige.
- **Éléments enregistrés par collecte** : seuls les 100 premiers éléments d'un flux sont enregistrés (`argos-server/src/main/java/io/argos/signal/web/CollecteWeb.java:124-125` et `361`). Ni exigence, ni ligne de la fiche : voir Q-7.
- **Client de l'IHM** : écart déjà consigné dans la fiche (le préfixe `/api/v1/veille-web` est lu par l'IHM alors que la décision Q-2 de `typer-contrat-ihm-openapi` le dit « API seule ») ; non traité ici.

## Impact

- **Composants** (noms de arc42 §5) : `source-ingestion` et `signal`, sans modification de code ; tests de `argos-server`.
- **Contrats d'interface** (OpenAPI, MCP, webhooks, événements) : aucun changement ; `argos-ui/src/api/openapi.json` décrit déjà les réponses 400, 403, 404, 409, 429 et 503 de ces routes.
- **Données et persistance** : aucune migration.
- **Sécurité, confidentialité, droits** : aucun changement ; les scénarios écrivent l'ordre existant (rôle et appartenance avant toute requête sortante).
- **Exploitation et observabilité** : aucun changement.
- **Documentation durable à mettre à jour** : fiche [/docs/specifications/veille-rss-web.md](/docs/specifications/veille-rss-web.md) (en-tête, règles métier, traçabilité, écarts) ; registre [/docs/specifications/README.md](/docs/specifications/README.md) (ligne de la capacité, inventaire OpenSpec).
- **ADR** : aucun ; BE-0028 (Accepté) et SEC-0055 (Accepté) sont appliqués tels quels. Aucun effet coûteux à inverser.

## Conception requise

Non applicable — le changement ne modifie aucun comportement exécutable : il écrit dans la spec ce que le code fait déjà, et ajoute des tests. Les vues en vigueur de la fiche (DF-WEB-1 à DF-WEB-4) décrivent déjà ces comportements ; `design.md` porte les preuves `chemin:ligne`.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | La décision du 2026-12-24 valide cinq limites, dont les 50 sources personnelles ; les 10 demandes de veille web par minute et par compte n'y figurent pas. Les valider à leur valeur actuelle comme exigence (WEB-16) ? Recommandation : oui. | non : WEB-16 reste [PROPOSITION] | porteur du projet |
| Q-2 | Les 200 sources et les 4 minutes par passage planifié viennent d'un constat de relecture, sans décision. Les valider comme exigences (WEB-19, WEB-20) ? Recommandation : oui. | non : [PROPOSITION] | porteur du projet |
| Q-3 | Faut-il scinder WEB-03 pour inscrire dans une exigence les bornes d'une récupération (10 s, 5 redirections, ports 80 et 443, 32 Kio d'en-têtes) ? Recommandation : oui, dans un changement distinct, après vérification du comportement à 32 768 octets exacts. | non | porteur du projet |
| Q-4 | Inscrire « 40 caractères au plus » dans le texte de WEB-08 (décision du 2026-12-08) ? Recommandation : oui. | non : la borne est dans WEB-08-S5 et S6 | porteur du projet |
| Q-5 | WEB-12-S7 exige un rapport versionné, artefact de test. Le retirer du scénario en gardant « au plus trois contenus, pas d'arrêt du serveur » ? Recommandation : oui. | non | porteur du projet |
| Q-6 | WEB-04 n'est pas observable telle qu'écrite. La reformuler en comportements observables (contenu marqué citation non fiable, aucun impact modifié) ? Recommandation : oui, avec `passerelle-ia` (IAG-02). | non | porteur du projet |
| Q-7 | Seuls les 100 premiers éléments d'un flux sont enregistrés à chaque collecte. Est-ce une exigence à inscrire, et à cette valeur ? Recommandation : oui, après ajout de la règle à la fiche. | non | porteur du projet |
