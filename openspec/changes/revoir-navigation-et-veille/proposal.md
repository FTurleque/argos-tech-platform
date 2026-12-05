# Proposition : revoir la navigation, les vignettes de « Ma veille » et ajouter « À propos »

## Why — Pourquoi

[DÉCISION — porteur du projet, 2026-12-05] Sur l'installation réelle, les vignettes de « Ma veille » sont trop hautes à cinq par ligne, la boîte d'en-tête et la liste des abonnements alourdissent la page, le menu « Profil artiste » porte un nom trop étroit, et rien dans l'application n'explique comment s'en servir ni quelle version est installée.

## What Changes — Changements

- Les quatre mises en page rangent au plus trois éléments par ligne.
- L'extrait de la source d'un élément s'affiche sur quatre lignes au plus, avec « Lire la suite ».
- L'en-tête de « Ma veille » ne montre plus que les profils actifs et le nombre d'éléments ; son titre reste annoncé aux lecteurs d'écran.
- « Mes abonnements » quitte « Ma veille » pour un menu « Abonnements ».
- Le menu « Profil artiste » devient « Profil » : choix des profils actifs, puis les sections du profil artiste quand il est actif.
- Un menu « À propos » réunit l'état du serveur, les versions installées, un guide d'utilisation et la présentation d'ARGOS ; il garde « Tester une notification » et ne reprend pas la boîte « Vérification ».
- La navigation se lit : Ma veille, Abonnements, Recherche, Inventaire, Profil, Mise en page, Alertes, Poste, Intégrité, À propos.
- Le menu « État » disparaît et l'application s'ouvre sur « Ma veille ».
- Aucune rupture de contrat d'API. Les adresses `#/veille/profils` et `#/profils/artiste` redirigent vers `#/profil` ; `#/profils/artiste/opportunites/{id}`, envoyée par les rappels, reste valable.

## Capabilities — Capacités

### New Capabilities — Nouvelles capacités

- `a-propos-aide` (préfixe `APR`) : page « À propos » et guide d'utilisation.

### Modified Capabilities — Capacités modifiées

- `affichage-personnalise` : ajoute AFF-08 (trois éléments par ligne au plus) et AFF-09 (extrait replié).
- `profils-veille` : ajoute PRF-18 (en-tête de « Ma veille ») et PRF-19 (page « Profil »).
- `abonnements-veille` : ajoute ABO-13 (vue « Abonnements »).
- `profil-artiste` : modifie ART-07 (les vues du profil artiste sont dans la page « Profil »).
- `comptes-acces` : modifie ACC-07 (la vue publique d'état est « À propos »).

## Périmètre

### Inclus

- Portail web et client desktop (IHM partagée), les quatre mises en page.
- La version du client desktop transmise à l'IHM par le canal de réglages existant.

### Exclu

- Création d'un abonnement depuis l'IHM : aucune vue ne la propose, et la demande porte sur la visualisation.
- Composition de journal de la gazette (AFF-07, changement `enrichir-ma-veille`) : elle reste à livrer, dans la limite de trois éléments par ligne.
- Ligne « Abonnements personnels » du sommaire.

## Acteurs et parties prenantes

| Acteur | Rôle dans ce changement | Statut |
|---|---|---|
| Utilisateur | consulte sa veille, ses abonnements, son profil et le guide | [DÉCISION] porteur, 2026-12-05 |
| Personne sans session | lit « À propos » | [DÉCISION] porteur, 2026-12-05 |
| Porteur du projet | valide cette proposition et le texte du guide | [EXIGENCE] méthode du projet |

## Sources et preuves

| Élément | Statut | Source |
|---|---|---|
| Trois vignettes par ligne au plus, dans les quatre mises en page | [DÉCISION] | porteur, 2026-12-05 |
| Extrait sur quatre lignes avec « Lire la suite » | [DÉCISION] | porteur, 2026-12-05 |
| En-tête réduit aux profils actifs et au nombre d'éléments | [DÉCISION] | porteur, 2026-12-05 |
| Page « Profil » complète, sections artiste sous condition du profil actif | [DÉCISION] | porteur, 2026-12-05 |
| Menu dédié aux abonnements | [DÉCISION] | porteur, 2026-12-05 |
| « À propos » public avec état, versions, guide et présentation ; menu « État » retiré ; accueil « Ma veille » | [DÉCISION] | porteur, 2026-12-05 |
| Les quatre mises en page présentent les mêmes éléments et mentions | [EXIGENCE] | AFF-02, ADR-0023 (Accepté) |
| Liens des rappels vers `/#/profils/artiste/opportunites/{id}` | [EXISTANT] | `argos-server/src/main/java/io/argos/alerting/LiensIhm.java` |
| Licence PolyForm Internal Use 1.0.0 | [EXISTANT] | `LICENSE` |

## Écarts constatés

- L'IHM liste, suspend et supprime les abonnements personnels, mais n'en crée aucun (`argos-ui/src/api/veille.ts`).
- La vue d'état affiche des commandes de développement quand le serveur ne répond pas (`argos-ui/src/views/StatusView.vue`) ; « À propos » est lue par des utilisateurs, la consigne y est donc rédigée pour eux.

## Impact

- **Composants** (arc42 §5) : `argos-ui` (navigation, routes, vues, mises en page), `argos-desktop` (version dans la vue des réglages).
- **Contrats d'interface** : aucun changement REST ni MCP. Canal IPC `argos:settings-get` : champ `version` ajouté.
- **Données et persistance** : aucune.
- **Sécurité, confidentialité, droits** : « À propos » est publique et n'interroge que l'identité publique du serveur ; aucun droit ne change.
- **Exploitation et observabilité** : aucune. Le client desktop doit être reconstruit pour recevoir l'IHM.
- **Documentation durable à mettre à jour** : fiches `a-propos-aide` (nouvelle), `affichage-personnalise`, `profils-veille`, `abonnements-veille`, `profil-artiste`, `comptes-acces`, `notifications-poste` si elle cite la vue d'état ; arc42 §5.4.1 ; inventaire des diagrammes.
- **ADR** : ADR-0023 (Accepté) respecté ; aucun nouvel ADR.

## Conception requise

Allégée : changement d'IHM sans donnée ni contrat serveur, avec quatre choix locaux (colonnes, repli, routes, version du client).

## Questions ouvertes

Aucune.
