-- Entités de la musique : artistes et labels suivis par leur identifiant MusicBrainz (changement OpenSpec
-- suivre-des-entites-musique). ENT-12 à ENT-18, INV-5 à INV-7, ADR-0045 (Proposé), ADR-0041 (conservation).
--
-- cache_musicbrainz : réponse de MusicBrainz gardée par identifiant (MBID) et par ressource (identité d'un artiste ou d'un
-- label, groupe de parutions d'une édition), pour que la collecte et la recherche ne rejouent pas des requêtes que la source
-- limite à une par seconde (ENT-17). Une ligne par couple (mbid, ressource), remplacée à chaque lecture de la source. Les
-- données de base de MusicBrainz sont sous licence CC0. Propriétaire : ingestion. La règle cache-musicbrainz supprime par
-- lots les lignes lues avant la limite (30 jours).
--
-- Retour arrière : DROP TABLE cache_musicbrainz ; retrait de la ligne V44 de flyway_schema_history. Le cache se reconstruit
-- à la demande ; aucune donnée source n'est touchée.
CREATE TABLE cache_musicbrainz (
    id         uuid         PRIMARY KEY,
    mbid       text         NOT NULL,
    ressource  text         NOT NULL,
    reponse    text         NOT NULL,
    lu_le      timestamptz  NOT NULL,
    CONSTRAINT cache_musicbrainz_mbid_ressource_uk UNIQUE (mbid, ressource),
    CONSTRAINT cache_musicbrainz_mbid_ck CHECK (mbid ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'),
    CONSTRAINT cache_musicbrainz_ressource_ck CHECK (char_length(ressource) > 0)
);

CREATE INDEX cache_musicbrainz_lu ON cache_musicbrainz (lu_le);
