-- Entités de la musique : artistes et labels suivis par leur identifiant MusicBrainz (changement OpenSpec
-- suivre-des-entites-musique). ENT-12 à ENT-18, INV-5 à INV-7, ADR-0045 (Proposé), ADR-0041 (conservation).
--
-- cache_musicbrainz : réponse de MusicBrainz gardée par identifiant (MBID) et par ressource (identité d'un artiste ou d'un
-- label, groupe de parutions d'une édition), pour que la collecte et la recherche ne rejouent pas des requêtes que la source
-- limite à une par seconde (ENT-17). Une ligne par couple (mbid, ressource), remplacée à chaque lecture de la source. Les
-- données de base de MusicBrainz sont sous licence CC0. Propriétaire : ingestion. La règle cache-musicbrainz supprime par
-- lots les lignes lues avant la limite (30 jours).
--
-- entite_evenement : huit colonnes décrivent les événements de la musique en plus des sorties du cinéma. type_evenement vaut
-- SORTIE (cinéma, valeur par défaut), PARUTION (nouveau groupe de parutions d'un artiste principal ou d'un label, INV-5),
-- EDITION (édition d'un groupe de parutions, INV-6) ou PARTICIPATION (invité ou crédit). reference porte le MBID du groupe de
-- parutions ou de l'édition (vide pour une sortie du cinéma) ; titre, format et label complètent une parution ; role vaut
-- INVITE, PRODUCTION, COMPOSITION ou ARRANGEMENT pour une participation (vide sinon) ; precision_date dit si la date de
-- MusicBrainz était complète (JOUR) ou seulement un mois ou une année, complétée alors par le premier jour ; restitue est
-- faux pour ce que la première collecte d'une entité enregistre : un nouvel abonné ne reçoit pas tout le passé. L'unicité
-- devient (entite, type_evenement, reference, role, pays, type_sortie) : pour une sortie du cinéma, elle reste (entite, pays,
-- type_sortie). Un groupe de parutions sans pays de MusicBrainz porte le code XW (monde), un code de zone de MusicBrainz est
-- admis par la contrainte de pays.
--
-- entite.parutions_collectees_le : instant de la dernière collecte des parutions de l'entité ; vide, la prochaine collecte est
-- la première et n'enregistre rien à restituer. Elle sert aussi à collecter d'abord l'entité lue le moins récemment.
--
-- Retour arrière : ALTER TABLE entite DROP COLUMN parutions_collectees_le ; supprimer les lignes d'entite_evenement dont
-- type_evenement n'est pas SORTIE, puis rétablir la contrainte UNIQUE (entite, pays, type_sortie) sous le nom
-- entite_evenement_entite_pays_type_uk, supprimer les contraintes entite_evenement_*_ck ajoutées ici et les huit colonnes ;
-- DROP TABLE cache_musicbrainz ; retrait de la ligne V44 de flyway_schema_history. Le cache se reconstruit à la demande ;
-- aucune donnée source n'est touchée.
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

ALTER TABLE entite_evenement
    ADD COLUMN type_evenement  text     NOT NULL DEFAULT 'SORTIE',
    ADD COLUMN reference       text     NOT NULL DEFAULT '',
    ADD COLUMN titre           text     NOT NULL DEFAULT '',
    ADD COLUMN format          text,
    ADD COLUMN label           text,
    ADD COLUMN role            text     NOT NULL DEFAULT '',
    ADD COLUMN precision_date  text     NOT NULL DEFAULT 'JOUR',
    ADD COLUMN restitue        boolean  NOT NULL DEFAULT true;

ALTER TABLE entite_evenement DROP CONSTRAINT entite_evenement_entite_pays_type_uk;

ALTER TABLE entite_evenement
    ADD CONSTRAINT entite_evenement_cle_uk UNIQUE (entite, type_evenement, reference, role, pays, type_sortie),
    ADD CONSTRAINT entite_evenement_type_evenement_ck
        CHECK (type_evenement IN ('SORTIE', 'PARUTION', 'EDITION', 'PARTICIPATION')),
    ADD CONSTRAINT entite_evenement_reference_ck CHECK (
        reference ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' OR reference = ''),
    ADD CONSTRAINT entite_evenement_sortie_sans_reference_ck CHECK ((type_evenement = 'SORTIE') = (reference = '')),
    ADD CONSTRAINT entite_evenement_role_ck CHECK (
        role IN ('', 'INVITE', 'PRODUCTION', 'COMPOSITION', 'ARRANGEMENT') AND ((type_evenement = 'PARTICIPATION') = (role <> ''))),
    ADD CONSTRAINT entite_evenement_precision_ck CHECK (precision_date IN ('JOUR', 'MOIS', 'ANNEE'));

ALTER TABLE entite ADD COLUMN parutions_collectees_le timestamptz;
