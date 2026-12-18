# Delta de spécification : entites-suivies

## ADDED Requirements

### Requirement: ENT-21 Recherche des copies locales filtrée en base
La recherche DOIT (MUST) trouver toute copie locale dont le nom ou un alias contient le texte, sans casse ni accent, quel que soit leur nombre, par un filtre en base sur des noms normalisés par le serveur, sans extension PostgreSQL. Au-delà de 200 copies correspondantes, elle DOIT (MUST) rendre les 200 premières par nom et signaler la liste locale incomplète.
Source : AUD-PER-45 (/docs/audit/2026-12-14/findings.md) ; décision du porteur, 2026-12-15 (Q-1, Q-2). Statut : [PROPOSITION].

#### Scenario: ENT-21-S1 Copie au-delà des 5 000 premières par nom
- **GIVEN** 5 001 copies locales, dont « Zinedine Zidane » est la dernière dans l'ordre des noms, et aucune source externe branchée
- **WHEN** un utilisateur connecté cherche « zidane »
- **THEN** la copie « Zinedine Zidane » est restituée
- **AND** aucune donnée n'est créée ni modifiée

#### Scenario: ENT-21-S2 Casse, accents et alias
- **GIVEN** une copie locale nommée « Björk » d'alias « Björk Guðmundsdóttir »
- **WHEN** un utilisateur cherche « BJORK », puis « MUNDSDOTTIR »
- **THEN** la copie est restituée les deux fois, une seule fois par recherche

#### Scenario: ENT-21-S3 Nom changé par une collecte
- **GIVEN** une copie locale d'artiste nommée « Prince » sans alias, que la collecte des parutions renomme « The Artist »
- **WHEN** un utilisateur cherche « artist », puis « prince »
- **THEN** la copie est restituée pour « artist » et ne l'est pas pour « prince »

#### Scenario: ENT-21-S4 Copie enregistrée avant la normalisation
- **GIVEN** une copie locale « Sigourney Weaver » écrite avant la migration qui ajoute les noms normalisés, pas encore reprise
- **WHEN** un utilisateur cherche « weaver »
- **THEN** la copie est restituée
- **AND** après le passage de la reprise, ses nom et alias normalisés sont enregistrés et la copie est toujours restituée

#### Scenario: ENT-21-S5 Plus de copies correspondantes que la borne
- **GIVEN** 250 copies locales dont le nom contient « star », et aucune source externe branchée
- **WHEN** un utilisateur cherche « star »
- **THEN** les 200 premières copies dans l'ordre des noms normalisés sont restituées, au format paginé commun, avec les fiches publiées qui correspondent
- **AND** chaque résultat porte l'indication que la liste locale est incomplète, et l'IHM affiche un message invitant à préciser la recherche

#### Scenario: ENT-21-S6 Borne non atteinte
- **GIVEN** 200 copies locales exactement dont le nom contient « star »
- **WHEN** un utilisateur cherche « star »
- **THEN** les 200 copies sont restituées sans l'indication de liste locale incomplète

#### Scenario: ENT-21-S7 Caractères de motif pris à la lettre
- **GIVEN** une copie locale « 100% Rock » et une copie « Rock Band »
- **WHEN** un utilisateur cherche « 0% »
- **THEN** seule « 100% Rock » est restituée

#### Scenario: ENT-21-S8 Fiches de médias et d'univers
- **GIVEN** la fiche publiée de l'univers `univers:star-wars`, d'alias « La Guerre des étoiles », sans copie locale, et 250 copies locales dont le nom contient « guerre »
- **WHEN** un utilisateur cherche « guerre »
- **THEN** l'univers `univers:star-wars` est restitué en plus des 200 premières copies locales, la borne ne s'appliquant pas aux fiches publiées
- **AND** chaque résultat porte l'indication que la liste locale est incomplète

### Requirement: ENT-22 Texte cherché compté sans accents
La recherche d’entités DOIT (MUST) refuser (400, paramètre `q`) un texte qui compte moins de deux caractères une fois sans accents, avant toute recherche ; les signes combinants non latins (thaï, devanagari) sont retirés comme des accents.
Source : décision du porteur, 2026-12-16. Statut : [EXIGENCE].

#### Scenario: ENT-22-S1 Texte trop court une fois sans accents
- **WHEN** un utilisateur cherche un texte fait seulement d’accents détachés, ou une lettre suivie d’un accent détaché
- **THEN** la recherche est refusée en 400, le paramètre `q` nommé
- **AND** aucune base ni source externe n’est interrogée

#### Scenario: ENT-22-S2 Signes combinants non latins
- **WHEN** un utilisateur cherche « का » (dévanagari), dont le signe de voyelle est retiré comme un accent, ou un texte fait seulement de signes combinants thaï
- **THEN** la recherche est refusée en 400, le paramètre `q` nommé
- **AND** la colonne normalisée et la normalisation ne changent pas
