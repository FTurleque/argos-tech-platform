# Delta de spécification : profils-veille

## ADDED Requirements

### Requirement: PRF-11 Faits d'un élément de veille
Le système DOIT (MUST) rendre avec chaque élément de « Ma veille » et d'« Actualités » les faits de sa source : un extrait en texte brut ; pour un avis, les paquets touchés, leurs versions affectées et la version corrigée connue ; pour une actualité, un extrait. Il NE DOIT PAS (MUST NOT) inventer un fait absent de la source.
Source : demande du porteur (2026-12-03) ; ADR-0013 ; bornes et conditions de l'action (PRF-11-S5 à S11) : [DÉCISION] porteur, 2026-12-04. Statut : [PROPOSITION].

#### Scenario: PRF-11-S1 Avis avec version corrigée
- **GIVEN** un avis qui affecte un paquet utilisé par un projet visible, dans une version touchée, avec une version corrigée
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément montre l'extrait de l'avis, le paquet, les versions affectées et la version corrigée
- **AND** l'action indique de mettre ce paquet à cette version

#### Scenario: PRF-11-S2 Avis sans version corrigée
- **GIVEN** un avis qui ne donne aucune version corrigée
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément indique qu'aucune version corrigée n'est connue de la source
- **AND** aucune action de mise à jour n'est proposée

#### Scenario: PRF-11-S3 Source sans texte
- **GIVEN** une actualité dont la source ne donne que le titre
- **WHEN** l'utilisateur ouvre « Actualités »
- **THEN** l'élément indique que la source ne donne que le titre
- **AND** aucun extrait n'est fabriqué

#### Scenario: PRF-11-S4 Texte de source mis en forme
- **GIVEN** un texte de source contenant du balisage ou un script
- **WHEN** l'élément est affiché
- **THEN** l'extrait est du texte, sans balisage interprété
- **AND** aucun script n'est exécuté

#### Scenario: PRF-11-S5 Avis qui touche beaucoup de paquets
- **GIVEN** un avis qui touche sept paquets, dont un seul est utilisé par un projet visible
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément détaille ce seul paquet et annonce six autres paquets touchés
- **AND** sans paquet utilisé, il détaille les cinq premiers de l'avis et annonce les deux autres

#### Scenario: PRF-11-S6 Longue liste de versions
- **GIVEN** un avis qui donne douze versions touchées sans intervalle
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément énumère les dix dernières et annonce deux autres

#### Scenario: PRF-11-S7 Texte long d'une source
- **GIVEN** un avis, ou le texte officiel d'une fiche réglementaire, de plus de 400 caractères
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'extrait en est le début, en 400 caractères au plus, coupé entre deux mots

#### Scenario: PRF-11-S8 Branche sans version corrigée
- **GIVEN** un avis dont les versions avant 1.5 sont corrigées en 1.5 et dont les versions à partir de 2.0 n'ont aucune version corrigée
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément montre la version corrigée 1.5 et dit qu'aucune version corrigée n'est connue à partir de 2.0
- **AND** aucune action de mise à jour n'est proposée pour ce paquet

#### Scenario: PRF-11-S9 Beaucoup d'intervalles
- **GIVEN** un avis qui donne pour un paquet douze intervalles, chacun avec sa version corrigée
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément montre les dix derniers intervalles et les dix dernières versions corrigées, et annonce deux autres

#### Scenario: PRF-11-S10 Aucun paquet utilisé
- **GIVEN** un avis dont aucun paquet n'est utilisé par un projet visible
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'élément montre les paquets et leurs versions corrigées
- **AND** aucune action n'est proposée

#### Scenario: PRF-11-S11 Version utilisée inconnue
- **GIVEN** un avis qui donne une version corrigée pour un paquet qu'un projet visible utilise dans une version inconnue ou illisible
- **AND** aucune version utilisée de ce paquet n'est établie comme touchée
- **WHEN** l'utilisateur consulte « Ma veille »
- **THEN** l'action demande de vérifier la version de ce paquet et donne la version corrigée
- **AND** aucune consigne de mise à jour n'est donnée pour ce paquet

### Requirement: PRF-12 Actualités des sources web suivies
Le système DOIT (MUST) inclure dans la page « Actualités » (PRF-20), et non dans « Ma veille », les actualités des sources web que l'utilisateur suit : ses sources personnelles et celles des espaces dont il est membre.
Source : demande du porteur (2026-12-03) ; WEB-01-S1 ; PRF-02 ; PRF-10 ; décision du porteur du projet, 2026-12-07 (PRF-21, changement `regrouper-navigation-et-actualites`). Statut : [PROPOSITION].

#### Scenario: PRF-12-S1 Source suivie
- **GIVEN** un utilisateur qui suit un flux personnel ayant publié un article
- **WHEN** il consulte « Actualités »
- **THEN** l'article paraît comme actualité, avec sa source, sa date et son lien

#### Scenario: PRF-12-S2 Source d'autrui
- **GIVEN** un article reçu seulement par la source personnelle d'un autre compte
- **WHEN** l'utilisateur consulte « Actualités »
- **THEN** l'article n'est ni affiché ni compté

#### Scenario: PRF-12-S3 Même article par deux sources
- **WHEN** un article arrive par deux sources suivies
- **THEN** il paraît une seule fois et cite les deux sources (WEB-05)
- **AND** il compte une seule fois dans le total exact (PRF-10)

### Requirement: PRF-13 Présentation par thèmes
Le système DOIT (MUST) présenter la page « Actualités » (PRF-20) en pages par thème, avec un sous-menu donnant le nombre d'éléments de chacun, chaque thème paginé au format commun, par date décroissante. Une actualité relève du thème de sa source, ou « Sans thème ».
Source : demande du porteur (2026-12-03) ; PRF-09 ; décision du porteur du projet, 2026-12-07 (PRF-21, changement `regrouper-navigation-et-actualites`). Statut : [PROPOSITION].

#### Scenario: PRF-13-S1 Menu des thèmes
- **GIVEN** des actualités de sources rangées dans « IA » et « Java »
- **WHEN** l'utilisateur ouvre le sous-menu « Actualités »
- **THEN** il propose « IA » et « Java » avec leurs totaux
- **AND** choisir « IA » n'affiche que les actualités de ce thème

#### Scenario: PRF-13-S2 Thème vide ou disparu
- **WHEN** l'utilisateur demande un thème qui n'a plus aucun élément
- **THEN** la page est vide avec un message, et le menu reste utilisable

#### Scenario: PRF-13-S3 Article reçu par deux thèmes
- **GIVEN** un article reçu par deux sources de thèmes différents
- **WHEN** l'utilisateur parcourt les thèmes
- **THEN** il paraît dans le seul thème de la source qui l'a reçu la première

#### Scenario: PRF-13-S4 Thèmes propres à certains éléments
- **GIVEN** des sorties, disponibilités et parutions, et des baromètres d'emploi
- **WHEN** l'utilisateur ouvre le sous-menu « Actualités »
- **THEN** les sorties, disponibilités et parutions relèvent des thèmes « Cinéma et séries » et « Musique »
- **AND** les baromètres relèvent du thème « Emploi »

#### Scenario: PRF-13-S5 Actualités sans thème
- **GIVEN** des actualités de sources sans thème et d'une source rangée dans « IA »
- **WHEN** l'utilisateur ouvre le sous-menu « Actualités »
- **THEN** il propose « Sans thème » en dernier, après « IA », avec le total des actualités des sources sans thème
- **AND** choisir « Sans thème » n'affiche que ces actualités
- **AND** le nom « Sans thème » est refusé à une source (décision du porteur du 2026-12-09)

### Requirement: PRF-14 Présentation par priorité
Le système DOIT (MUST) permettre de présenter « Ma veille » mêlée par priorité, en pages successives : d'abord les avis qui impactent un projet visible, du plus grave au moins grave, puis les fiches réglementaires, puis les autres éléments de « Ma veille » ; à rang égal, le plus récent d'abord. Le choix de présentation est une préférence de l'utilisateur, partagée entre web et desktop.
Source : demande et décision du porteur (2026-12-03) ; AFF-03. Statut : [PROPOSITION].

#### Scenario: PRF-14-S1 Ordre de priorité
- **GIVEN** une nouvelle version du jour, une fiche réglementaire et un avis critique ancien qui impacte un projet visible
- **WHEN** l'utilisateur consulte sa veille par priorité
- **THEN** l'avis précède la fiche, qui précède la nouvelle version

#### Scenario: PRF-14-S2 Pages stables
- **GIVEN** une veille de plus d'une page
- **WHEN** l'utilisateur lit les pages successives
- **THEN** chaque élément paraît une seule fois, dans l'ordre de priorité

#### Scenario: PRF-14-S3 Préférence retrouvée
- **GIVEN** un utilisateur qui choisit la présentation par priorité sur le web
- **WHEN** il ouvre le client desktop
- **THEN** sa veille est présentée par priorité
