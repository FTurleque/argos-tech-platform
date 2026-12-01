# Conception

## Décisions

- **D1 — Pagination** : `LecturesReferentiel.historique` et `suggestions` reçoivent une `Pagination` et rendent une page ; le total est compté par la même transaction, sous le même contexte. Les tris existants, terminés par l'identifiant, sont conservés.
- **D2 — Suggestions en attente** : le tri les place en tête ; la page porte `enAttente`, ce qui permet à l'IHM de paginer les seules suggestions en attente qu'elle affiche. ADR-0040 admet un champ supplémentaire.
- **D3 — Réponse d'une décision** : la page demandée par `page` et `size` après la décision, au format de D1.
- **D4 — Refus** : la création `TEAM` passe par `Access.administrator`, qui répond 404 au non-membre et 403 au membre non administrateur, et journalise le refus.
- **D5 — Écran d'intégrité** : vue `/exploitation/integrite`, lien de navigation affiché au seul administrateur plateforme (`adminPlateforme` du compte courant) ; le serveur reste seul juge du droit. Écran technique, hors des quatre mises en page de la veille.

## Risques

- Un client tiers qui lit les anciens tableaux cesse de fonctionner : signalé dans la pull request.
- Le contrôle d'intégrité parcourt tous les impacts : il s'exécute à l'ouverture de l'écran et sur demande, jamais en boucle.
