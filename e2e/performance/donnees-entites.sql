-- Jeu de la campagne de la recherche d'entités (ENT-21 ; AUD-PER-45 ; changement filtrer-recherche-entites-en-base,
-- tâche 1.1). À charger sous l'utilisateur de connexion : la table entite est hors RLS. Idempotent : identifiants
-- dérivés des numéros, ON CONFLICT DO NOTHING.
-- Variable : copies (nombre total de copies locales, 5 000 par défaut dans recherche-entites.mjs).
--
-- 1. `copies` - 1 copies réparties sur six sources (personnes, films, séries, sociétés, artistes, labels), nommées
--    « <prénom> <nom> <numéro> » à partir de douze prénoms et douze noms accentués : « an » figure dans plus d'un tiers
--    des noms (Anaïs, François, Gaëtan, Ångström), « hélène » dans un douzième. Deux alias accentués chacune :
--    « <nom>, <prénom> » et « Écho <numéro> ».
-- 2. Une copie de texte rare, « Zygmunt Wójcik », trouvée seule par « zygmunt ».
BEGIN;

CREATE TEMP TABLE entites_constantes ON COMMIT DROP AS
SELECT :copies AS copies,
       ARRAY['Anaïs', 'Éloïse', 'Jérôme', 'Hélène', 'François', 'Zoé', 'Gaëtan', 'Maëlle', 'Noël', 'Agnès', 'Bruno',
             'Céline'] AS prenoms,
       ARRAY['Bérénger', 'Lefèvre', 'Dupré', 'Müller', 'Gómez', 'Nuñez', 'Šimić', 'Ångström', 'Dvořák', 'Østby',
             'Leclerc', 'Martin'] AS noms,
       ARRAY['tmdb-personne', 'tmdb-film', 'tmdb-serie', 'tmdb-societe', 'mb-artiste', 'mb-label'] AS sources,
       ARRAY['PERSONNE', 'FILM', 'SERIE', 'SOCIETE', 'ARTISTE', 'LABEL'] AS types;

CREATE TEMP TABLE entites_jeu ON COMMIT DROP AS
SELECT numero,
       k.sources[1 + numero % 6] AS source,
       k.types[1 + numero % 6] AS type,
       k.prenoms[1 + numero % 12] AS prenom,
       k.noms[1 + (numero / 12) % 12] AS nom
FROM entites_constantes k, generate_series(1, k.copies - 1) numero;

INSERT INTO entite (identifiant, source, type, nom, alias, mis_a_jour_le, suivie_le)
SELECT j.source || ':' || CASE WHEN j.source LIKE 'mb-%' THEN md5('entite-performance-' || j.numero)::uuid::text
                               ELSE (1000000 + j.numero)::text END,
       j.source, j.type, j.prenom || ' ' || j.nom || ' ' || j.numero,
       ARRAY[j.nom || ', ' || j.prenom, 'Écho ' || j.numero], now(), now()
FROM entites_jeu j
ON CONFLICT DO NOTHING;

INSERT INTO entite (identifiant, source, type, nom, alias, mis_a_jour_le, suivie_le)
VALUES ('tmdb-personne:9999999999', 'tmdb-personne', 'PERSONNE', 'Zygmunt Wójcik',
        ARRAY['Wójcik, Zygmunt', 'Zygmunt W.'], now(), now())
ON CONFLICT DO NOTHING;

COMMIT;
