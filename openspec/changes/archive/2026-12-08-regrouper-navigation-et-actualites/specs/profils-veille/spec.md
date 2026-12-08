# Delta de spécification : profils-veille

## ADDED Requirements

### Requirement: PRF-20 Page « Actualités »
Le système DOIT (MUST) présenter dans une page « Actualités » les éléments informatifs que l'utilisateur peut voir (PRF-21), par thème, chaque thème paginé au format commun par date décroissante, avec pour chaque élément sa source, sa date, son lien, ses motifs et les faits de sa source (PRF-11). Le sous-menu « Actualités » DOIT (MUST) proposer « Toutes les actualités », chaque thème non vide avec son nombre d'éléments dans la fenêtre de veille, et « Gérer mes sujets » ; il NE DOIT PAS (MUST NOT) proposer un thème vide. Un élément reçu par plusieurs sources ou retenu par plusieurs sujets paraît une seule fois.
Source : porteur du projet, 2026-12-07 ; PRF-12 et PRF-13 (changement `enrichir-ma-veille`) ; SUJ-10. Statut : [PROPOSITION].

#### Scenario: PRF-20-S1 Thèmes du sous-menu
- **GIVEN** un utilisateur dont les sources suivies ont publié des articles rangés dans « IA » et « Java », et aucun dans « Cinéma »
- **WHEN** il ouvre le sous-menu « Actualités »
- **THEN** il voit « Toutes les actualités », « IA » et « Java » avec leurs nombres, puis « Gérer mes sujets »
- **AND** « Cinéma » n'y figure pas

#### Scenario: PRF-20-S2 Page d'un thème
- **WHEN** l'utilisateur choisit « Java »
- **THEN** la page « Actualités » n'affiche que les éléments de ce thème, du plus récent au plus ancien

#### Scenario: PRF-20-S3 Rien à lire
- **GIVEN** un utilisateur qui ne suit aucune source ni aucun sujet
- **WHEN** il ouvre « Actualités »
- **THEN** la page l'invite à choisir des sujets et propose « Gérer mes sujets »

### Requirement: PRF-21 Répartition entre « Ma veille » et « Actualités »
« Ma veille » DOIT (MUST) restituer ce qui peut demander une action : avis de sécurité, nouvelles versions, correctifs et fins de support (y compris ceux des sujets suivis, PRF-15) et fiches réglementaires. « Actualités » DOIT (MUST) restituer ce qui informe : articles des sources web, sorties et disponibilités d'œuvres, parutions musicales et baromètres de l'emploi. Un élément NE DOIT PAS (MUST NOT) paraître dans les deux. Les deux pages appliquent les mêmes règles de visibilité.
Source : porteur du projet, 2026-12-07. Statut : [PROPOSITION].

#### Scenario: PRF-21-S1 Fin de support d'un sujet suivi
- **GIVEN** `bea`, qui suit `nodejs`, et la fin de support d'une branche de Node.js
- **WHEN** elle consulte « Ma veille » puis « Actualités »
- **THEN** la fin de support paraît dans « Ma veille » et pas dans « Actualités »

#### Scenario: PRF-21-S2 Article sur le même sujet
- **GIVEN** un article d'une source suivie qui commente cette fin de support
- **WHEN** `bea` consulte les deux pages
- **THEN** l'article paraît dans « Actualités » et pas dans « Ma veille »

#### Scenario: PRF-21-S3 Baromètre de l'emploi
- **GIVEN** `bea`, qui suit un baromètre de l'emploi, et une nouvelle publication de ses indicateurs
- **WHEN** elle consulte « Actualités »
- **THEN** la publication paraît dans le thème « Emploi »
