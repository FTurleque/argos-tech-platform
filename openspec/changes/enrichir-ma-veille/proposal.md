# Proposition : enrichir « Ma veille » (contenu des éléments, actualités par thèmes, gazette)

## Why — Pourquoi

[DÉCISION — porteur du projet, 2026-12-03] Sur l'installation réelle, un élément de veille n'apprend presque rien : la rubrique « À savoir » reste sans contenu, et seuls la source, la date et l'origine sont lisibles. Les actualités collectées (articles, pages surveillées) ne paraissent dans aucun écran. Le décor d'avis de recherche ne convient qu'aux failles de sécurité, et la mise en page `gazette` doit se rapprocher d'une vraie composition de journal.

## What Changes — Changements

- Chaque élément de « Ma veille » porte les faits de sa source : extrait, paquets et versions touchés, version corrigée et geste à faire pour un avis.
- Au choix de l'utilisateur, un résumé en français produit par l'IA s'ajoute aux faits.
- Les actualités des sources web suivies paraissent dans la page « Actualités », séparée de « Ma veille » depuis la décision du porteur du 2026-12-07 (changement [`regrouper-navigation-et-actualites`](/openspec/changes/archive/2026-12-08-regrouper-navigation-et-actualites/proposal.md)).
- L'utilisateur range chaque source web suivie dans un thème qu'il nomme.
- « Actualités » se présente en pages par thème avec un menu (PRF-13) ; « Ma veille » peut aussi se présenter mêlée par priorité, page après page (PRF-14, question Q-10 répondue : ordre par date par défaut, priorité en option).
- La mise en page `gazette` adopte une composition de journal ; le bandeau d'avis de recherche reste réservé aux failles.
- Les valeurs ajoutées à l'API le sont en champs et paramètres nouveaux : **aucune rupture de contrat**. Un client desktop déjà publié ne reçoit aucune actualité dans « Ma veille ».

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

Non applicable — les capacités existantes portent ces comportements.

### Modified Capabilities — Capacités modifiées

- `profils-veille` : ajoute PRF-11 (faits d'un élément), PRF-12 (actualités des sources web, servies dans « Actualités »), PRF-13 (présentation de « Actualités » par thèmes), PRF-14 (présentation par priorité).
- `veille-rss-web` : ajoute WEB-08 (thème d'une source).
- `passerelle-ia` : ajoute IAG-06 (résumé en français d'un élément de veille).
- `affichage-personnalise` : ajoute AFF-06 (décor propre à la nature) et AFF-07 (composition de la gazette).

## Périmètre

### Inclus

- Portail web et client desktop (IHM partagée), les quatre mises en page pour le contenu, `gazette` seule pour la composition.
- Préférences de contenu et de présentation, partagées entre web et desktop.

### Exclu

- Reprise d'images, de polices ou du nom d'un journal de fiction : seule la composition s'inspire des photos fournies par le porteur.
- Traduction des faits de la source : ils restent dans la langue de la source.
- Alertes et courriels : les actualités n'en déclenchent pas (WEB-06).
- Refonte de la composition de `classique`, `journal` et `fantaisie`.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur | choisit le contenu et la présentation, range ses sources personnelles | [DÉCISION] porteur, 2026-12-03 |
| Administrateur d'un espace | range les sources de l'espace | [PROPOSITION] |
| Porteur du projet | valide cette proposition | [EXIGENCE] méthode du projet |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Contenu paramétrable : faits de la source, ou faits et résumé IA en français | [DÉCISION] | porteur, 2026-12-03 |
| Pages par thème avec menu pour « Actualités » ; mélange par priorité au choix pour « Ma veille » | [DÉCISION] | porteur, 2026-12-03 ; page « Actualités » séparée de « Ma veille » : porteur, 2026-12-07 (PRF-21) |
| Un thème par source, nommé par l'utilisateur | [DÉCISION] | porteur, 2026-12-03 |
| Priorité de « Ma veille » : failles touchant ses projets (les plus graves d'abord), réglementaire, puis les autres éléments de « Ma veille » ; les actualités n'y figurent plus | [DÉCISION] | porteur, 2026-12-03 ; actualités retirées de « Ma veille » : porteur, 2026-12-07 (PRF-21) |
| Gazette : composition inspirée des photos ; avis de recherche réservé aux failles | [DÉCISION] | porteur, 2026-12-03 |
| La veille ne compose que des avis de sécurité et des fiches réglementaires ; le résumé d'un avis y est absent | [EXISTANT] | `argos-server/src/main/java/io/argos/api/veille/CompositionVeille.java` |
| Les actualités se lisent par `/api/v1/veille-web`, résumé à la demande compris | [EXISTANT] | `argos-server/src/main/java/io/argos/api/VeilleWebResource.java` |
| L'IA est désactivée par défaut | [EXISTANT] | `argos.ia.active` dans `application.properties` ; ADR-0029 |

## Écarts constatés

- `veille-rss-web` WEB-01-S1 attend que les articles d'une source apparaissent dans la veille comme actualités ; aucune vue ne les montre. PRF-12 comble l'écart, dans la page « Actualités ».
- La décision du 2026-11-29 (Q-2 de `typer-contrat-ihm-openapi`) tient `/api/v1/veille-web` hors de l'IHM. La demande du 2026-12-03 la remplace pour l'affichage des actualités et le rangement des sources.

## Impact

- **Composants** (arc42 §5) : `API & Security` (composition de la veille), `signal` (web), `ai`, `workspace` (préférences), `argos-ui`.
- **Contrats d'interface** : `GET /api/v1/me/veille` (champs `faits`, `resume`, `mentionIa` et paramètre `ordre` ajoutés ; aucune actualité), `GET /api/v1/me/actualites` et `GET /api/v1/me/actualites/themes` (livrés par `regrouper-navigation-et-actualites`), `/api/v1/preferences`, `/api/v1/veille-web/sources` (thème).
- **Données et persistance** : thème d'une source, deux préférences, résumés produits par l'IA ; migrations Flyway.
- **Sécurité, confidentialité, droits** : actualités personnelles visibles de leur seul propriétaire ; contenu externe traité comme donnée (WEB-04).
- **Exploitation et observabilité** : appels au modèle plus nombreux, bornés par les quotas d'IAG-03.
- **Documentation durable** : fiches des quatre capacités, arc42 §5, §6, §8, diagrammes.
- **ADR** : ADR-0013, ADR-0023, ADR-0028, ADR-0029 (Acceptés) s'appliquent ; aucun ADR nouveau identifié.

## Conception requise

complète — données nouvelles, composition de la veille modifiée et mesure de performance à refaire.

## Questions ouvertes

| ID | Question | Bloquante ? | Destinataire |
|---|---|---|---|
| Q-1 | Longueur maximale de l'extrait de la source affiché sur une vignette ? | répondue le 2026-12-04 : 400 caractères [DÉCISION] | porteur |
| Q-2 | Activer l'IA sur l'installation du poste (Ollama, modèle local `qwen2.5:1.5b`) ? Sans elle, le choix « faits et résumé » affiche les faits seuls. | répondue le 2026-12-08 : oui, l'IA est activée sur l'installation du poste | porteur |
| Q-3 | Longueur maximale d'un nom de thème ? | répondue le 2026-12-08 : 40 caractères | porteur |
| Q-4 | Quels paquets détailler pour un avis qui en touche beaucoup ? | répondue le 2026-12-04 : ceux des projets visibles, à défaut ceux de l'avis, 5 au plus, les autres comptés [DÉCISION] | porteur |
| Q-5 | Que montrer quand la source donne des versions sans intervalle ? | répondue le 2026-12-04 : les 10 dernières de la liste, les autres comptées [DÉCISION] | porteur |
| Q-6 | Quelle action quand une branche a un correctif et une autre non ? | répondue le 2026-12-04 : aucune pour ce paquet, l'absence de correctif est dite [DÉCISION] | porteur |
| Q-7 | Quelle borne pour les intervalles et les versions corrigées d'un paquet ? | répondue le 2026-12-04 : les 10 derniers, les autres comptés [DÉCISION] | porteur |
| Q-8 | Une action pour un avis dont aucun projet visible n'utilise un paquet ? | répondue le 2026-12-04 : aucune [DÉCISION] | porteur |
| Q-9 | Comment tirer le texte d'un avis Markdown sans altérer de fait ? | répondue le 2026-12-04 : analyseur CommonMark (`commonmark`, BSD-2-Clause), le HTML reste écrit tel quel [DÉCISION] | porteur |
| Q-10 | La préférence `presentation` valait `THEMES` (défaut) ou `PRIORITE` ; les thèmes relevant d'« Actualités », quelles valeurs et quel défaut pour la présentation de « Ma veille » (ordre par date, PRF-09, ou par priorité, PRF-14) ? | répondue le 2026-12-08 : valeurs `DATE` (défaut, PRF-09) et `PRIORITE` (PRF-14) | porteur |
| Q-11 | AFF-06 : la page « Actualités » est une liste de cartes, hors des quatre mises en page de « Ma veille » ; l'actualité y porte-t-elle un décor propre ou seulement l'intertitre de sa nature ? | répondue le 2026-12-08 : l'intertitre de la nature seul, sans décor propre | porteur |
| Q-12 | AFF-07 : le « sommaire par thème » de la gazette porte-t-il sur les rubriques des profils de « Ma veille » ou sur les thèmes relevant d'« Actualités » ? | répondue le 2026-12-08 : les rubriques des profils de « Ma veille » ; « Actualités » a son propre menu de thèmes | porteur |
| Q-13 | IAG-06 : combien de temps garder un résumé produit (`ia_resume`) ? | répondue le 2026-12-09 : 365 jours [DÉCISION] | porteur |
| Q-14 | IAG-06 : les résumés de veille partagent-ils le quota d'espace sans borne propre ? | répondue le 2026-12-09 : non, un sous-budget de résumés de veille borne ces résumés (`argos.ia.resumes.quota-jour`, 50 par jour et par espace, une portée commune sans espace) [DÉCISION] | porteur |
| Q-15 | IAG-06 : délai avant de redemander une clé en échec et taille de la file ? | répondue le 2026-12-09 : 15 minutes et 64 demandes, inchangés [DÉCISION] | porteur |
| Q-16 | IAG-06 : un avis révisé par sa source garde-t-il son ancien résumé ? | répondue le 2026-12-09 : non, l'empreinte du contenu résumé est conservée (`ia_resume.empreinte`, V52) et un contenu révisé est résumé de nouveau [DÉCISION] | porteur |
| Q-17 | IAG-06-S3 : une demande reçue IA désactivée est-elle tracée dans `ia_appel` ? | répondue le 2026-12-09 : oui, issue `DESACTIVEE` (V53), une fois par clé jusqu'au délai de reprise [DÉCISION] | porteur |
| Q-18 | IAG-06-S2 : « Résumé non disponible pour le moment » s'affiche-t-il pour tout élément ? | répondue le 2026-12-09 : non, pour les seuls éléments résumables, c'est-à-dire porteurs d'un texte [DÉCISION] | porteur |
| Q-19 | IAG-06 : les faits précèdent-ils le résumé dans les quatre mises en page ? | répondue le 2026-12-09 : oui, pour tous les éléments (INV-3) [DÉCISION] | porteur |
