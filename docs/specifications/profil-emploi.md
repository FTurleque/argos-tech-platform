# Fiche capacité : `profil-emploi`

| Élément | Valeur |
|---|---|
| Préfixe d'exigences | `EMP` |
| Spec de référence | absente tant qu'aucun changement n'est archivé |
| Changements en cours | [`barometres-emploi`](/openspec/changes/barometres-emploi/proposal.md) (EMP-01 à EMP-09, ABO-12) |
| Décision d'architecture | [ARCH-0046](../architecture/adr/ARCH-0046-profil-emploi-et-indicateurs-officiels.md), `Accepté` |
| Statut de la capacité | livrée partiellement ; code livré sur la branche du changement, preuves exécutées en tests du serveur et de l'IHM, sans recette sur l'API réelle |
| Composants (arc42 §5) | `emploi` (référentiel des métiers, collecte, lecture des indicateurs), `ingestion` (client de l'API Marché du travail), `catalog` (territoires de France, manifeste du profil), `workspace` (abonnements sous RLS), `api` (routes et page « Actualités »), IHM `argos-ui` |

## Objectif

[PROPOSITION — `barometres-emploi`] Offrir à un utilisateur un profil `emploi` : il suit des baromètres, couples d'un métier du ROME et d'un territoire de France, et lit dans le thème « Emploi » de la page « Actualités » les indicateurs que France Travail publie pour ce couple, sans chiffre calculé par Argos (EMP-06).

## Acteurs

| Acteur | Interaction | Statut |
|---|---|---|
| Utilisateur | cherche un métier, choisit un territoire, suit ou ne suit plus un baromètre dans « Gérer l'actualité » (`#/abonner/actualite`, bouton « Suivre le marché »), lit les éléments dans « Actualités » | [PROPOSITION — `barometres-emploi`] EMP-01, EMP-03 |
| Exploitant | demande l'accès à l'API Marché du travail, fournit le fichier du ROME, règle la cadence et les plafonds de la collecte | [PROPOSITION — `barometres-emploi`] EMP-02, EMP-04 ; [QUESTION] G-Q67, G-Q69 |
| France Travail | publie l'API Marché du travail (sept indicateurs) et le ROME | [PROPOSITION — `barometres-emploi`] ARCH-0046 |

## Périmètre et exclusions

Inclus :

- le profil `emploi` du catalogue, rubrique « Marché du travail » (EMP-01) ;
- la copie versionnée du ROME et la recherche d'un métier par intitulé ou appellation (EMP-02) ;
- le suivi d'un baromètre, abonnement personnel au filtre `BAROMETRE` de valeur `<code ROME>:<territoire>` (EMP-03, ABO-12) ;
- la collecte hebdomadaire, une fois par couple suivi, et la conservation des publications (EMP-04) ;
- la restitution dans « Actualités », avec la comparaison à la période précédente de même durée (EMP-05, EMP-06) ;
- le nombre de personnes qui suivent un baromètre à partir de 5 (EMP-07).

Exclus :

- courriel, digest, alerte et notification du poste : un baromètre n'est pas un signal (EMP-08) ;
- CV, identité France Travail, position de l'appareil, offres d'emploi (EMP-09) ;
- tout calcul d'indicateur par Argos ou par l'IA (EMP-06) ;
- les abonnements d'équipe : le filtre `BAROMETRE` est refusé hors du périmètre personnel (ABO-12).

## Préconditions et déclencheurs

- Suivre : un compte authentifié ; le ROME importé (sans copie, la recherche ne rend rien) ; un territoire du catalogue de France.
- Collecter : tâche `emploi-collecte-indicateurs` (arc42 §8.5), identifiants et ressources de l'API configurés ; sans eux aucune requête ne part.
- Restituer : lecture de la page « Actualités » avec le thème « Emploi ».

## Entrées, sorties et validations

| Entrée / sortie | Contenu | Validation ou contrainte | Statut |
|---|---|---|---|
| `GET /api/v1/emploi/metiers?q=` | page de métiers (`codeRome`, `intitule`, `appellation`) | texte de 2 à 100 caractères, dont 2 au moins hors accents (EMP-02-S2), sans caractère de contrôle hors blancs, sinon 400 ; limite de débit par compte, sinon 429 | [PROPOSITION — `barometres-emploi`] ; `BarometresResourceTest` |
| `GET /api/v1/emploi/territoires?q=` | liste des territoires de France (code, libellé, niveau) | liste fixe du catalogue, non paginée ; sans texte, tous les territoires ; un texte sans caractère hors accents : 400 (EMP-03-S8) | [PROPOSITION — `barometres-emploi`] ; G-Q76 ; `BarometresResourceTest`, `CatalogueTerritoiresTest` |
| `POST /api/v1/emploi/barometres` | `{codeRome, territoire}` ; 201 créé, 200 déjà suivi (réactivé s'il était suspendu) | métier connu, territoire de France (400 sinon, EMP-03-S2) ; codes en majuscules, une saisie en minuscules est refusée sans conversion (400, EMP-03-S7, G-Q83) ; au plus 50 baromètres par compte (400 au-delà, EMP-03-S5) ; profil `emploi` activé | [PROPOSITION — `barometres-emploi`] ; `BarometresResourceTest` |
| `DELETE /api/v1/emploi/barometres/{barometre}` | 204 | forme `<code ROME>:<territoire>`, sinon 400 ; sans effet si non suivi | [PROPOSITION — `barometres-emploi`] ; `BarometresResourceTest` |
| `GET /api/v1/emploi/barometres` | page des baromètres suivis, actifs et suspendus, chacun avec son `etat` (`ACTIF` ou `SUSPENDU`, EMP-03-S6, G-Q82), `comptes` à partir de 5 seulement | tri par métier puis niveau de territoire | [PROPOSITION — `barometres-emploi`] ; `BarometresResourceTest` |
| `GET /api/v1/me/actualites?theme=Emploi` | un élément par baromètre suivi, composant `marche` (valeurs, périodes, unité d'un salaire) et attribution « France Travail » | éléments de l'appelant seul ; contenu externe marqué non fiable | [PROPOSITION — `barometres-emploi`] ; `ActualitesEmploiTest` |

## Règles métier

| Règle | Exigence(s) | Source | Statut |
|---|---|---|---|
| Un baromètre est un couple (code ROME `^[A-Z][0-9]{4}$`, territoire `FR`, `REG-<code>` ou `DEP-<code>`) | EMP-03, ABO-12 | design du changement | [PROPOSITION — `barometres-emploi`] ; `IdentifiantBarometreTest` |
| Un abonnement `BAROMETRE` est personnel et son unique filtre est le baromètre | ABO-12, EMP-09 | design du changement | [PROPOSITION — `barometres-emploi`] ; `SubscriptionTest` |
| Une collecte demande un couple une seule fois, quel que soit le nombre de ses abonnés | EMP-04-S1 | spec | [PROPOSITION — `barometres-emploi`] ; `CollecteIndicateursTest` |
| Une nouvelle période s'ajoute, une correction de la source remplace la valeur de la même période | EMP-04-S2 | spec ; INV-8 | [PROPOSITION — `barometres-emploi`] ; `CollecteIndicateursTest` |
| La comparaison ne rapproche que deux périodes de même durée, jamais une période absente | EMP-05 | spec | [PROPOSITION — `barometres-emploi`] ; `IndicateursMarcheTest`, `ActualitesEmploiTest` |
| Un salaire dit son unité telle que publiée ; une absence de publication ne donne jamais zéro | EMP-06 | spec | [PROPOSITION — `barometres-emploi`] ; `ActualitesEmploiTest` |
| Le nombre de personnes se calcule en base, à partir de 5 | EMP-07 | décision DM-4 | [PROPOSITION — `barometres-emploi`] ; `BarometresResourceTest` |
| Un baromètre ne produit aucun signal, entité, alerte, digest ni notification | EMP-08 | décision DM-5 ; Q-3 répondue | [PROPOSITION — `barometres-emploi`] ; `BarometresHorsSignauxTest`, `BarometresHorsDigestsTest` |
| Aucune ligne de journal ne porte un métier ou un territoire suivi | EMP-09-S2 | étude « Profil emploi » | [PROPOSITION — `barometres-emploi`] ; `BarometresJournauxTest`, `CollecteIndicateursTest` |

## Droits d'accès et restrictions

- Toute route exige un compte authentifié (401 sinon) ; aucun rôle d'espace n'est requis, un suivi est personnel : matrice `matrice-roles.tsv`, ligne de suppression dans `matrice-isolation.tsv`.
- Les tables `rome_metier`, `rome_appellation` et `emploi_publication` n'ont ni compte ni espace, sont hors RLS et sans droit pour le rôle `argos_app` ; le module `emploi` les lit et les écrit sous le rôle technique.
- Deux fonctions `SECURITY DEFINER` (migration V51) lisent les abonnements malgré la RLS : couples à collecter et nombre de comptes d'un baromètre à partir de 5. Aucune ne rend un compte.
- Un administrateur d'espace ne voit pas les baromètres de ses membres (EMP-09-S1).

## Effets de bord observables

- Suivre active le profil `emploi` du compte s'il ne l'est pas ; ne plus suivre ne le désactive pas.
- La collecte écrit des lignes `emploi_publication` ; la conservation supprime celles dont la dernière lecture date de plus de deux ans (G-Q73).
- Un passage de collecte journalise ses totaux et le motif d'une interruption, jamais un métier ni un territoire.

## Sécurité

- Appels sortants vers France Travail : client construit par `ClientsHttp`, jeton `client_credentials` tenu en mémoire, débit local de 8 appels par seconde sous la limite de 10 de l'API ; secrets lus de la configuration, jamais journalisés.
- Adresses de l'API et du service d'authentification : en https, http n'étant admis que vers la machine locale (EMP-04). Les paramètres de la source sont créés au démarrage du serveur : une adresse réglée invalide, ou une liste de ressources qui nomme un indicateur inconnu ou un chemin non admis, arrête le démarrage, même tant que l'accès à l'API n'est pas obtenu ; des adresses vides laissent la source non configurée [DÉCISION — porteur du projet, 2026-12-15, D3 de [`mutualiser-clients-sources-externes`](/openspec/changes/archive/2026-12-18-mutualiser-clients-sources-externes/design.md#d3--contrôle-dadresse-partagé-paramétrages-créés-au-démarrage)] ; [EXISTANT] — `AdresseSource`, `ParametresMarcheTravailTest`, `AdressesControleesAuDemarrageTest`.
- Valeurs de l'API : données externes, restituées comme contenu non fiable ; aucune adresse fournie par l'utilisateur n'intervient dans une requête sortante (le couple est validé contre le ROME et le catalogue avant tout appel).
- Limite de débit par compte sur les routes `/api/v1/emploi` (réglage `argos.emploi.debit.requetes-par-minute`).

## Qualités mesurables

Aucune cible chiffrée n'est présente dans les sources pour la restitution. Le débit de 10 appels par seconde de l'API est une donnée de la fiche publique de France Travail ; les plafonds locaux sont des questions (G-Q71, G-Q72).

## Diagrammes

### DF-EMP-1 — Du suivi à l'élément de la page Actualités

- **Question** : par quelles étapes un couple métier-territoire devient-il un élément lu par un seul compte ?
- **Type** : organigramme
- **Portée** : cible proposée
- **Exigences** : EMP-03, EMP-04, EMP-05, EMP-08

```mermaid
flowchart TD
    suivre["Un compte suit un baromètre"] --> abonnement["Abonnement personnel BAROMETRE"]
    abonnement --> couples["Couples désignés par au moins un abonnement"]
    couples --> collecte["Collecte hebdomadaire, une fois par couple"]
    collecte --> stock["Publications conservées par période"]
    stock --> lecture["Lecture de la dernière valeur et de la période précédente de même durée"]
    abonnement --> lecture
    lecture --> element["Élément du thème Emploi de la page Actualités"]
    abonnement -.-> aucun["Aucun signal, alerte, digest ni notification"]
```

L'abonnement désigne ce que le compte suit ; la collecte ne sait que les couples, pas les comptes. La lecture croise les deux pour produire les éléments d'un seul compte, et le baromètre ne rejoint aucun circuit d'alerte.

## Critères d'acceptation

Scénarios EMP-01-S1 à S3, EMP-02-S1, S2, EMP-03-S1 à S8, EMP-04-S1 à S3, EMP-05-S1 à S3, EMP-06-S1, EMP-07-S1, EMP-08-S1, EMP-09-S1 et S2, ABO-12-S1 à S4 du changement `barometres-emploi`.

## Interprétations introduites par un changement

[PROPOSITION — `barometres-emploi`]

- L'élément d'un baromètre change d'identifiant à chaque nouvelle publication ; les éléments passés ne sont pas conservés (EMP-05, G-Q75).
- Le plafond de 50 baromètres compte les suivis actifs et suspendus ; un verrou consultatif propre au compte sérialise ce décompte (EMP-03-S5).
- La liste « Mes baromètres » montre les mêmes suivis que le plafond compte, chacun avec son état ; seuls les suivis actifs donnent un élément dans le thème « Emploi » d'« Actualités » (EMP-03-S6, G-Q82).
- Un suivi unique par compte et par baromètre, sous verrou consultatif.
- Une publication inchangée ne change aucune valeur et date seulement sa lecture : la conservation compte à partir de la dernière lecture, et une période que l'API ne publie plus est supprimée deux ans après sa dernière lecture.
- La collecte prend en tête de passage les couples lus le moins récemment, ce qui fait tourner les couples quand `argos.emploi.collecte.couples-max` ou une interruption les borne.

## Écarts constatés

- Le client de l'API suit la forme provisoire décrite dans `argos-server/src/test/resources/fixtures/NOTICE` : les chemins et les réponses réels ne sont pas relevés (G-Q68). Aucune recette contre l'API réelle n'a été exécutée ; la vérification « jeton obtenu en recette » de la tâche 1.1 reste à faire par l'exploitant.
- La liste « Mes baromètres » de l'IHM lit tous les suivis par pages de 200 sans pagination à l'écran (G-Q76).
- Le client desktop 0.3.0 publié ignore le champ `etat` : un baromètre suspendu y paraît « Suivi », et sa reprise passe par « Abonnements » ; la 0.4.0 embarque l'IHM à jour (G-Q84).

## Questions ouvertes

| ID | Question | Impact | Destinataire |
|---|---|---|---|
| G-Q67 | Accès à l'API et au ROME : compte, identifiant, secret, périmètre autorisé, licence et mentions obligatoires de France Travail. Options : A, demande de l'accès avec le compte du porteur et relevé de la licence avant toute mise en service (recommandée) ; B, mise en service sans mention de licence | répondue le 2026-12-09 : A, l'accès et la licence sont demandés par le porteur ; le lot fusionne avec la tâche 1.1 ouverte, collecte inactive sans identifiants [DÉCISION] | porteur du projet, exploitant |
| G-Q68 | Chemins, paramètres et forme des réponses des sept ressources, niveaux territoriaux servis. Options : A, relever la documentation obtenue avec l'accès et ajuster le client et les fixtures (recommandée) ; B, garder la forme provisoire | répondue le 2026-12-09 : A, la documentation obtenue avec l'accès ajuste le client et les fixtures [DÉCISION] | exploitant |
| G-Q69 | Source, licence et version du fichier du ROME à importer. Options : A, fichier officiel publié par France Travail, version tenue dans `ARGOS_EMPLOI_ROME_VERSION` (recommandée) ; B, extrait restreint aux métiers du numérique | répondue le 2026-12-09 : A, fichier officiel, version tenue dans `ARGOS_EMPLOI_ROME_VERSION` [DÉCISION] | exploitant |
| G-Q70 | Périmètre géographique et codes des territoires : France entière, régions, départements d'outre-mer, Corse (2A, 2B), collectivités ; codes de l'API. Options : A, catalogue de 120 territoires (France, 18 régions, 101 départements) rapproché des codes de l'API à la recette (recommandée) ; B, niveaux régionaux seulement | répondue le 2026-12-09 : A, catalogue de 120 territoires rapproché des codes de l'API à la recette [DÉCISION] | porteur du projet |
| G-Q71 | Cadence et plafond de la collecte : hebdomadaire (`7d`), 1000 couples par passage. Un passage interrompu perd une semaine. Options : A, garder ces valeurs, l'API publiant chaque trimestre (recommandée) ; B, cadence quotidienne avec reprise du couple interrompu | répondue le 2026-12-09 : A, cadence hebdomadaire et 1000 couples par passage [DÉCISION] | porteur du projet |
| G-Q72 | Limite de débit des routes de l'API d'Argos : 60 requêtes par minute et par compte. Options : A, garder 60 (recommandée) ; B, aligner sur les routes de recherche existantes | répondue le 2026-12-09 : A, 60 requêtes par minute et par compte [DÉCISION] | porteur du projet |
| G-Q73 | Durée de conservation des publications : deux ans (`P730D`), durée du design pour la comparaison annuelle. Options : A, deux ans (recommandée) ; B, cinq ans pour des séries longues | répondue le 2026-12-09 : A, deux ans [DÉCISION] | porteur du projet |
| G-Q74 | Périodes restituées et arrondis : la période précédente est celle de même durée qui précède immédiatement ; les nombres s'affichent tels que publiés, virgule décimale. Options : A, garder (recommandée) ; B, arrondir ou grouper les milliers | répondue le 2026-12-09 : A, périodes et nombres tels que publiés [DÉCISION] | porteur du projet |
| G-Q75 | EMP-05 demande un élément à chaque nouvelle publication ; le code restitue un élément par baromètre dont l'identifiant change à chaque publication, sans historique des éléments passés. Options : A, garder et amender EMP-05 (recommandée, la page « Actualités » ne garde qu'un état courant) ; B, un élément par publication conservé | répondue le 2026-12-09 : A, un élément par baromètre suivi ; EMP-05 amendée dans le changement `barometres-emploi` [DÉCISION] | porteur du projet |
| G-Q76 | La liste des territoires n'est pas paginée (catalogue fixe de 120 entrées) et la liste « Mes baromètres » est lue par pages de 200 sans pagination à l'écran, hors ARCH-0059. Options : A, garder avec une dérogation consignée (recommandée) ; B, paginer les deux | répondue le 2026-12-09 : A, dérogation à l'ARCH-0059 consignée [DÉCISION] | porteur du projet |
| G-Q77 | Données du parcours E2E : l'extrait du ROME du jeu de test (`e2e/donnees/emploi.sql`) porte des libellés de test, pas ceux du ROME officiel. Options : A, garder des libellés de test (recommandée) ; B, importer un extrait officiel une fois la licence relevée (G-Q69) | répondue le 2026-12-09 : A, libellés de test [DÉCISION] | porteur du projet |
| G-Q78 | Plafond de baromètres suivis par compte : aucun n'est fixé, un compte peut suivre autant de couples que la limite de débit le permet (60 requêtes par minute), ce qui charge `argos.emploi.collecte.couples-max` et la lecture du thème « Emploi ». Options : A, plafond de 50 par compte, refusé en 400 au-delà (recommandée) ; B, aucun plafond, la rotation des couples de la collecte borne l'effet | répondue le 2026-12-09 : A, 50 baromètres par compte, refus en 400 au-delà (EMP-03-S5) [DÉCISION] | porteur du projet |
| G-Q79 | Un thème libre « Emploi » d'une source web existante est masqué par le thème des baromètres pour `?theme=Emploi`, comme « Musique » et « Cinéma et séries » pour leurs thèmes. Options : A, garder et réserver le nom « Emploi » (recommandée) ; B, renommer le thème des baromètres | répondue le 2026-12-09 : A, « Emploi » refusé comme thème de source web, sans distinction de casse (EMP-01-S2) [DÉCISION] | porteur du projet |
| G-Q80 | Le nombre de personnes d'un baromètre est exact dès 5 (EMP-07) : un compte qui suit et ne suit plus un baromètre peut en déduire un effectif de 4 ou 5. Options : A, garder le nombre exact, au risque d'un agrégat sans identité (recommandée, la décision DM-4 le retient) ; B, restituer des tranches (« 5 et plus », « 10 et plus ») | répondue le 2026-12-09 : A, nombre exact dès 5 selon DM-4 [DÉCISION] | porteur du projet |
| G-Q81 | Les couples dont l'API ne publie rien n'ont aucune ligne de publication : ils passent en tête de chaque passage de la collecte, au détriment des autres au-delà de `couples-max` couples. Options : A, garder, le plafond de 1000 couples étant loin d'être atteint (recommandée) ; B, une table de lecture par couple qui ne désigne aucun compte | répondue le 2026-12-09 : A, garder [DÉCISION] | porteur du projet |
| G-Q82 | La liste des baromètres suivis ne montre que les suivis actifs, alors que le plafond de 50 compte aussi les suivis suspendus : un compte refusé au-delà du plafond ne voit pas tous les suivis qui l'occupent. Options : A, lister aussi les suivis suspendus, avec leur état (recommandée) ; B, ne plus compter les suivis suspendus dans le plafond | répondue le 2026-12-10 : A, la liste et `SuiviDesBarometres.barometresSuivis` montrent les suivis suspendus avec leur état (EMP-03-S6) [DÉCISION] | porteur du projet |
| G-Q83 | Un code ROME ou de territoire saisi en minuscules (« m1805 », « dep-69 ») est refusé. Options : A, garder le refus, sans conversion (recommandée) ; B, convertir en majuscules | répondue le 2026-12-10 : A, refus sans conversion (EMP-03-S7) [DÉCISION] | porteur du projet |
| G-Q84 | Le client desktop 0.3.0 publié ignore le champ `etat` de `BarometreVue` : un baromètre suspendu y paraît « Suivi », son bouton fait « Ne plus suivre », et sa reprise passe par « Abonnements ». Options : A, l'accepter sans code, la prochaine version du desktop embarquant l'IHM à jour (recommandée) ; B, publier un desktop 0.3.1 | répondue le 2026-12-10 : A, accepté sans code, la release 0.3.0 publiée reste inchangée et la prochaine version du desktop embarque l'IHM à jour [DÉCISION] | porteur du projet |
| G-Q85 | La vignette d'un suivi suspendu n'a qu'un bouton, « Reprendre le suivi » : pour libérer une place sous le plafond de 50, il faut reprendre puis arrêter le suivi, ou passer par « Mes abonnements ». Options : A, garder un seul bouton (recommandée) ; B, ajouter « Ne plus suivre » à la vignette suspendue | répondue le 2026-12-10 : A, un seul bouton [DÉCISION] | porteur du projet |

## Traçabilité

| Exigence | Scénarios | Conception / diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| EMP-01 | S1 à S3 | DF-EMP-1 | 2.1, 3.3, 5.2 | `ManifesteEmploiTest`, `ActualitesEmploiTest`, `ThemeSourceWebTest` |
| EMP-02 | S1 | DF-EMP-1 | 1.4, 1.5 | `ReferentielMetiersTest`, `ImportReferentielMetiersTest` |
| EMP-03 | S1 à S7 | DF-EMP-1 | 2.2, 2.3, 4.1, 5.1, 6.1, 6.2 | `BarometresResourceTest`, `SubscriptionTest`, tests de l'IHM |
| EMP-04 | S1 à S3 | DF-EMP-1 | 1.2, 3.1 | `CollecteIndicateursTest`, `ClientMarcheTravailTest` |
| EMP-05 | S1 à S3 | DF-EMP-1 | 3.2, 3.3 | `IndicateursMarcheTest`, `ActualitesEmploiTest` |
| EMP-06 | S1 | DF-EMP-1 | 3.2 | `IndicateursMarcheTest`, `ActualitesEmploiTest` |
| EMP-07 | S1 | DF-EMP-1 | 2.4, 4.1 | `BarometresResourceTest` |
| EMP-08 | S1 | DF-EMP-1 | 3.4 | `BarometresHorsSignauxTest`, `BarometresHorsDigestsTest` |
| EMP-09 | S1, S2 | DF-EMP-1 | 3.5 | `SubscriptionTest`, `BarometresJournauxTest` |
