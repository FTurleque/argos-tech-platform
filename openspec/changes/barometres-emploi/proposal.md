# Proposition : baromètres du marché du travail (profil emploi)

## Why — Pourquoi

Le catalogue étendu fourni par le porteur du projet le 2026-11-29 propose, pour chaque domaine professionnel, deux actions indépendantes : « Suivre les offres » et « Suivre le marché » [EXIGENCE]. L'étude « Profil emploi » du même jour constate que l'API Offres d'emploi de France Travail est en accès restreint et n'est plus exposée sur francetravail.io, alors que l'API Marché du travail est ouverte [EXISTANT]. Le porteur décide le même jour de commencer par les baromètres (M1), en France entière seulement, d'attendre la réouverture publique de l'API Offres, d'afficher le nombre de personnes sur les vignettes de baromètres, de restituer uniquement dans l'application et de garder les événements emploi pour plus tard (décisions DM-1 à DM-6) [DÉCISION]. Ce changement couvre le lot M1.

## What Changes — Changements

- Un profil de veille `emploi` avec une rubrique « Marché du travail ».
- Une copie versionnée du référentiel des métiers ROME, pour chercher un métier par intitulé ou appellation.
- Des vignettes « Suivre le marché » dans la page « Découvrir » : on choisit un métier et un territoire de France (France entière, région, département).
- Suivre un baromètre crée un abonnement personnel au nouveau filtre `BAROMETRE`.
- Un connecteur vers l'API Marché du travail de France Travail : sept indicateurs par métier et territoire, collectés une fois par couple suivi.
- La page « Actualités » restitue, dans le thème « Emploi », un élément par baromètre suivi qui présente sa dernière publication avec la période précédente comparable, la période, le territoire et la source (EMP-05, PRF-21).
- Le nombre de personnes qui suivent un baromètre s'affiche à partir de 5.
- Les éléments du profil `emploi` restent dans l'application, dans « Actualités » : ni courriel, ni digest, ni notification du poste (EMP-08).

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

- `profil-emploi` (préfixe `EMP`) : profil, référentiel des métiers, suivi de baromètres, collecte et restitution des indicateurs, confidentialité.

### Modified Capabilities — Capacités modifiées

- `abonnements-veille` : ajout d'ABO-12 (filtre `BAROMETRE`).

## Périmètre

### Inclus

- Profil `emploi`, référentiel ROME, connecteur Marché du travail, filtre `BAROMETRE`, vignettes et restitution.

### Exclu

- Offres d'emploi, recherches enregistrées et suivi d'employeurs (lots M2 et M3) ; l'API Offres d'emploi attend sa réouverture publique, sans demande d'accès (DM-3).
- Territoires hors de France (DM-2).
- Courriel, digest et notification du poste pour ce profil (DM-5).
- Événements emploi : forums, jobs datings (DM-6).
- France Travail Connect et toute donnée personnelle de demandeur d'emploi.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur | suit et ne suit plus des baromètres | [EXIGENCE] — catalogue étendu du 2026-11-29 |
| Exploitant | détient l'accès à l'API Marché du travail (compte francetravail.io) | [PROPOSITION] |
| France Travail | publie le ROME et les indicateurs du marché du travail | [EXISTANT] |
| Administrateur d'espace | ne voit pas les baromètres de ses membres | [PROPOSITION] — EMP-09 |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Deux actions « Suivre les offres » / « Suivre le marché » par domaine professionnel | [EXIGENCE] | catalogue étendu fourni par le porteur du projet, 2026-11-29 |
| API Offres d'emploi : accès restreint, plus exposée sur francetravail.io | [EXISTANT] | fiche de l'API sur data.gouv.fr, consultée le 2026-11-29 |
| API Marché du travail : accès ouvert sur demande via francetravail.io, sept ressources, mise à jour trimestrielle, 10 appels par seconde | [EXISTANT] | fiche de l'API sur data.gouv.fr, consultée le 2026-11-29 |
| DM-1 : commencer par les baromètres (M1) | [DÉCISION] | étude « Profil emploi », Q1, 2026-11-29 |
| DM-2 : France entière seulement pour l'instant | [DÉCISION] | Q2 |
| DM-3 : attendre la réouverture publique de l'API Offres | [DÉCISION] | Q3 |
| DM-4 : nombre de personnes affiché sur les vignettes de baromètres, à partir de 5 | [DÉCISION] | Q4 |
| DM-5 : restitution uniquement dans l'application pour ce profil | [DÉCISION] | Q5 |
| DM-6 : événements emploi gardés pour plus tard | [DÉCISION] | Q6 |
| Page « Découvrir », comptage avec seuil de 5 | [PROPOSITION] | SUJ-02, SUJ-06 du changement `suivre-des-sujets` |

## Écarts constatés

- Aucun connecteur France Travail n'existe ; aucun profil ne couvre l'emploi.

## Impact

- **Composants** (noms de arc42 §5) : Vue.js 3 SPA (vignettes et choix du baromètre) ; Quarkus Backend : `ingestion` (connecteur Marché du travail), nouveau module `emploi` (référentiel ROME, indicateurs), `catalog` (manifeste du profil), `workspace` (filtre `BAROMETRE`), `api` (recherche de métiers, suivi, lecture d'« Actualités »), `alerting` (exclusion du profil des digests).
- **Contrats d'interface** : recherche de métiers ; suivi et fin de suivi d'un baromètre ; filtre `BAROMETRE` accepté par `POST /api/v1/subscriptions` ; publications restituées par `GET /api/v1/me/actualites` (changement `regrouper-navigation-et-actualites`), `GET /api/v1/me/veille` n'en reçoit aucune.
- **Données et persistance** : tables du référentiel ROME et des indicateurs ; migration Flyway.
- **Sécurité, confidentialité, droits** : abonnements `PERSONAL` ; aucun terme de suivi journalisé ; identifiants de l'API en secret de configuration ; aucune donnée personnelle de demandeur d'emploi.
- **Exploitation et observabilité** : santé du connecteur dans l'état des sources ; fraîcheur des indicateurs.
- **Documentation durable à mettre à jour** : nouvelle fiche profil-emploi.md (à créer) et registre des capacités ; fiche `abonnements-veille` ; arc42 §5 ; guide d'exploitation (accès francetravail.io) ; mention de France Travail.
- **ADR** : [ARCH-0046](../../../docs/architecture/adr/ARCH-0046-profil-emploi-et-indicateurs-officiels.md) (Accepté), qui précise ARCH-0060.

## Conception requise

complète — nouvelle capacité, nouveau connecteur externe avec authentification, données à caractère sensible du point de vue de la vie privée.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Conditions de réutilisation du ROME et de l'API Marché du travail (licence, mentions) : à confirmer sur francetravail.io lors de la demande d'accès | non : tâche 1.1 | exploitant |
| Q-2 | Niveaux territoriaux réellement servis par l'API (département, région, bassin d'emploi) : à vérifier contre la documentation | non : tâche 1.2 | exploitant |
| Q-3 | « Uniquement dans l'application » exclut-il aussi les notifications du poste émises par le client desktop ? Interprété comme oui (EMP-08) | répondue le 2026-12-08 : oui, aucune notification du poste (EMP-08) | porteur du projet |
