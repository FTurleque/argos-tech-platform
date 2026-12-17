# Delta de spécification : comptes-acces

## ADDED Requirements

### Requirement: ACC-26 Cache des fichiers de l'IHM servie
Le serveur DOIT (MUST) faire revalider la page de l'IHM et ses fichiers sans empreinte à chaque ouverture, et laisser garder un an, sans revalidation, les fichiers nommés d'après leur contenu. Il NE DOIT PAS (MUST NOT) laisser garder ainsi l'absence d'un fichier.
Source : décision du porteur, 2026-12-16 ; ACC-12. Statut : [EXIGENCE].

#### Scenario: ACC-26-S1 Page revalidée
- **GIVEN** un serveur qui sert l'IHM
- **WHEN** un navigateur demande la page, par `/` ou `/index.html`, y compris par une requête conditionnelle
- **THEN** la réponse porte `Cache-Control: no-cache`
- **AND** une page inchangée est confirmée sans être renvoyée

#### Scenario: ACC-26-S2 Fichier de build gardé un an
- **GIVEN** un serveur qui sert l'IHM
- **WHEN** un navigateur demande un fichier de `/assets/` qui existe
- **THEN** la réponse porte `Cache-Control: public, max-age=31536000, immutable`

#### Scenario: ACC-26-S3 Fichier disparu
- **GIVEN** un serveur mis à jour, qui n'a plus un fichier de l'ancienne version
- **WHEN** un navigateur le demande
- **THEN** la réponse est 404
- **AND** elle ne porte pas la conservation d'un an

#### Scenario: ACC-26-S4 Fichier sans empreinte revalidé
- **GIVEN** un serveur qui sert l'IHM
- **WHEN** un navigateur demande `theme-initial.js` ou `licences-polices.txt`, dont le nom ne change pas avec le contenu
- **THEN** la réponse porte `Cache-Control: no-cache`
