-- Entités suivies par un identifiant externe (changement OpenSpec suivre-des-entites-cinema, tâche 1.2). Exigences :
-- ENT-01 (copie locale minimale d'une entité), ENT-05 (événements datés et leur historique), ENT-09 (rattachement d'un
-- article par deux indices au moins, signalement), INV-1, INV-2. Conception : design.md, « Persistance et intégrité » ;
-- ADR-0045 (Proposé), ADR-0016 et ADR-0035 (droits).
--
-- entite : une ligne par entité suivie sur l'instance, identifiée par <source>:<identifiant> (INV-1). Elle ne garde que
-- le nom, le type, les autres identifiants externes, les alias et la date de mise à jour (ENT-01-S2). Source et type
-- sont des codes que Java valide : aucune liste fermée en base, pour que d'autres sources (musique) s'ajoutent sans
-- migration de contrainte.
--
-- entite_evenement : un événement daté d'une entité, pour un pays et un type de sortie ; unique par entité, pays et type
-- (INV-2) ; un report modifie la ligne et ajoute une ligne d'historique (entite_evenement_historique). Le statut suit
-- DC-4 : ANNONCE, REPORTE, PASSE, RETIRE. Le socle n'a aucune colonne propre à une source : le changement musique y ajoute
-- les siennes.
--
-- entite_article : rattachement d'un article à une entité par au moins deux indices (ENT-09), unique par article et
-- entité. element_id désigne l'article collecté ; il n'a pas de clé étrangère, l'article appartenant à un autre module.
--
-- entite_signalement : signalement « hors sujet » de l'exploitant (ENT-09-S4), sans compte : seule la date est gardée ;
-- le titre de l'article signalé complète les exemples hors sujet de la règle de son média (SUJ-09) ; un rattachement
-- ne se signale qu'une fois.
--
-- media_article : article d'un média spécialisé collecté par son flux RSS ou Atom (ENT-08) : titre, extrait de 300
-- caractères au plus (ENT-08-S3), lien http(s), nom du média qui rapporte l'information (ENT-08-S2). Unique par média
-- (identifiant de la fiche locale catalog/medias) et clé de l'article ; la clé est une empreinte de l'identifiant, du lien
-- ou du contenu de l'élément du flux, pour qu'une collecte rejouée n'écrive rien. entite_article.element_id désigne
-- media_article.id sans clé étrangère : le rattachement d'un article à une entité se garde tant que l'entité existe.
--
-- Les tables ne portent ni espace ni compte : elles sont hors RLS (CouvertureRlsTest) et sans aucun droit pour
-- argos_app, le rôle applicatif d'une requête d'utilisateur. Le module entites lit et écrit sous le rôle technique
-- (droits par défaut de V22), comme signal : aucune donnée de compte n'y est lue ou écrite.
--
-- Index : chaque clé étrangère est servie par l'index d'unicité ou de clé primaire qui la commence, ou par un index
-- dédié (entite_article_entite, entite_signalement_entite) ; l'unicité (element_id, entite) de entite_signalement sert aussi
-- la recherche des titres signalés d'un média (SignalementsEntites). Purge : aucune règle de conservation n'existe encore ;
-- ConservationCompleteTest renvoie à la règle des entités non suivies et des articles de médias (tâche 1.10) ;
-- media_article_collecte sert la purge par date.
--
-- Retour arrière (arc42 §8.7) : DROP TABLE media_article, entite_signalement, entite_article,
-- entite_evenement_historique, entite_evenement, entite ; retrait de la ligne V43 de flyway_schema_history. Aucune
-- donnée source n'est touchée. Avant de revenir au serveur antérieur, supprimer les abonnements dont un filtre est de
-- type ENTITE (subscription.filters) : ce serveur refuse la propriété « options » qu'il ne connaît pas et la lecture de
-- tous les abonnements échouerait (arc42 §8.7). Cette suppression est irréversible.
CREATE TABLE entite (
    identifiant           text         PRIMARY KEY,
    source                text         NOT NULL,
    type                  text         NOT NULL,
    nom                   text         NOT NULL,
    alias                 text[]       NOT NULL DEFAULT '{}',
    identifiants_externes jsonb        NOT NULL DEFAULT '{}'::jsonb,
    mis_a_jour_le         timestamptz  NOT NULL,
    CONSTRAINT entite_source_ck CHECK (char_length(source) > 0),
    CONSTRAINT entite_type_ck CHECK (char_length(type) > 0),
    CONSTRAINT entite_nom_ck CHECK (char_length(nom) > 0),
    CONSTRAINT entite_identifiant_ck CHECK (starts_with(identifiant, source || ':')
        AND char_length(identifiant) > char_length(source) + 1),
    CONSTRAINT entite_alias_ck CHECK (array_position(alias, NULL) IS NULL AND array_position(alias, '') IS NULL),
    CONSTRAINT entite_identifiants_externes_ck CHECK (jsonb_typeof(identifiants_externes) = 'object')
);

CREATE TABLE entite_evenement (
    id           uuid         PRIMARY KEY,
    entite       text         NOT NULL REFERENCES entite (identifiant) ON DELETE CASCADE,
    pays         text         NOT NULL,
    type_sortie  text         NOT NULL,
    date_sortie  date         NOT NULL,
    statut       text         NOT NULL,
    observe_le   timestamptz  NOT NULL,
    CONSTRAINT entite_evenement_entite_pays_type_uk UNIQUE (entite, pays, type_sortie),
    CONSTRAINT entite_evenement_pays_ck CHECK (pays ~ '^[A-Z]{2}$'),
    CONSTRAINT entite_evenement_type_ck CHECK (char_length(type_sortie) > 0),
    CONSTRAINT entite_evenement_statut_ck CHECK (statut IN ('ANNONCE', 'REPORTE', 'PASSE', 'RETIRE'))
);

CREATE TABLE entite_evenement_historique (
    id            uuid         PRIMARY KEY,
    evenement_id  uuid         NOT NULL REFERENCES entite_evenement (id) ON DELETE CASCADE,
    date_avant    date         NOT NULL,
    date_apres    date         NOT NULL,
    observe_le    timestamptz  NOT NULL
);

CREATE INDEX entite_evenement_historique_evenement ON entite_evenement_historique (evenement_id, observe_le);

CREATE TABLE entite_article (
    element_id    uuid         NOT NULL,
    entite        text         NOT NULL REFERENCES entite (identifiant) ON DELETE CASCADE,
    indices       text[]       NOT NULL,
    rattache_le   timestamptz  NOT NULL,
    PRIMARY KEY (element_id, entite),
    CONSTRAINT entite_article_indices_ck CHECK (cardinality(indices) >= 2
        AND array_position(indices, NULL) IS NULL AND array_position(indices, '') IS NULL)
);

CREATE INDEX entite_article_entite ON entite_article (entite, rattache_le DESC);

CREATE TABLE entite_signalement (
    id          uuid         PRIMARY KEY,
    element_id  uuid         NOT NULL,
    entite      text         NOT NULL REFERENCES entite (identifiant) ON DELETE CASCADE,
    motif       text         NOT NULL,
    signale_le  timestamptz  NOT NULL,
    CONSTRAINT entite_signalement_element_entite_uk UNIQUE (element_id, entite),
    CONSTRAINT entite_signalement_motif_ck CHECK (char_length(motif) BETWEEN 1 AND 200)
);

CREATE INDEX entite_signalement_entite ON entite_signalement (entite);

CREATE TABLE media_article (
    id            uuid         PRIMARY KEY,
    media         text         NOT NULL,
    cle           text         NOT NULL,
    titre         text         NOT NULL,
    extrait       text         NOT NULL DEFAULT '',
    lien          text,
    publie_le     timestamptz,
    rapporte_par  text,
    collecte_le   timestamptz  NOT NULL,
    CONSTRAINT media_article_media_cle_uk UNIQUE (media, cle),
    CONSTRAINT media_article_media_ck CHECK (media ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT media_article_cle_ck CHECK (char_length(cle) BETWEEN 1 AND 128),
    CONSTRAINT media_article_titre_ck CHECK (char_length(titre) BETWEEN 1 AND 1000),
    CONSTRAINT media_article_extrait_ck CHECK (char_length(extrait) <= 300),
    CONSTRAINT media_article_lien_ck CHECK (lien IS NULL OR (lien ~* '^https?://[^[:space:]]' AND char_length(lien) <= 2000)),
    CONSTRAINT media_article_rapporte_par_ck CHECK (rapporte_par IS NULL OR char_length(rapporte_par) > 0)
);

CREATE INDEX media_article_collecte ON media_article (collecte_le);
