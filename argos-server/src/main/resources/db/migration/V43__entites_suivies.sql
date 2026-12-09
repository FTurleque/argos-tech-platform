-- Entités suivies par un identifiant externe (changement OpenSpec suivre-des-entites-cinema, tâche 1.2). Exigences :
-- ENT-01 (copie locale minimale d'une entité), ENT-05 (événements datés et leur historique), ENT-09 (rattachement d'un
-- article par deux indices au moins, signalement), INV-1, INV-2. Conception : design.md, « Persistance et intégrité » ;
-- ADR-0045 (Proposé), ADR-0016 et ADR-0035 (droits).
--
-- entite : une ligne par entité suivie sur l'instance, identifiée par <source>:<identifiant> (INV-1). Elle ne garde que
-- le nom, le type, les autres identifiants externes, les alias, la date de mise à jour (ENT-01-S2) et la date du dernier
-- passage qui l'a vue suivie (suivie_le, point de départ des 90 jours de conservation). Source et type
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
-- le média et le titre de l'article signalé sont copiés dans le signalement : ils complètent les exemples hors sujet de la
-- règle de son média (SUJ-09) même après la suppression de l'article par sa règle de conservation ; un rattachement ne se
-- signale qu'une fois. Un rattachement signalé n'est plus restitué.
--
-- media_article : article d'un média spécialisé collecté par son flux RSS ou Atom (ENT-08) : titre, extrait de 300
-- caractères au plus (ENT-08-S3), lien http(s), nom du média qui rapporte l'information (ENT-08-S2). Unique par média
-- (identifiant de la fiche locale catalog/medias) et clé de l'article ; la clé est une empreinte de l'identifiant, du lien
-- ou du contenu de l'élément du flux, pour qu'une collecte rejouée n'écrive rien. entite_article.element_id désigne
-- media_article.id sans clé étrangère : le rattachement d'un article à une entité se garde tant que l'entité existe.
--
-- entite_lien : lien d'une entité vers une autre, tel que la collecte planifiée l'observe chez TMDB (tâche 3.2) : les films
-- d'une collection ou d'une société, les œuvres créditées à une personne avec leur fonction (ENT-07 : INTERPRETATION,
-- REALISATION, SCENARIO, COMPOSITION, DOUBLAGE ; chaîne vide pour un lien sans fonction). Le suivi d'une personne, d'une
-- collection, d'une société ou d'un univers se déplie en ces œuvres (RegistreEntites.deplier) ; les œuvres d'un lien
-- servent d'indices de rattachement d'un article (ENT-09). Unique par parent, enfant et fonction.
--
-- entite_disponibilite : disponibilité d'une œuvre chez une plateforme d'un pays, offre par offre (FLATRATE, ADS, RENT, BUY),
-- fournie par JustWatch via TMDB (ENT-06) : repere_le garde la première observation, vu_le la dernière ; une offre qui
-- disparaît de la réponse est supprimée, et sa réapparition est une nouvelle première observation. Aucun lien profond : lien
-- est la page de TMDB pour le pays.
--
-- entite_video : lien externe vers une bande-annonce d'une œuvre (tâche 3.5, décision du porteur du 2026-12-08 : simple lien,
-- jamais intégré, aucune image). Le lien est construit par le serveur à partir de l'hébergeur et de la clé que TMDB donne,
-- jamais recopié d'une adresse reçue.
--
-- Les tables ne portent ni espace ni compte : elles sont hors RLS (CouvertureRlsTest) et sans aucun droit pour
-- argos_app, le rôle applicatif d'une requête d'utilisateur. Le module entites lit et écrit sous le rôle technique
-- (droits par défaut de V22), comme signal : aucune donnée de compte n'y est lue ou écrite.
--
-- Index : chaque clé étrangère est servie par l'index d'unicité ou de clé primaire qui la commence, ou par un index
-- dédié (entite_article_entite, entite_signalement_entite) ; l'unicité (element_id, entite) de entite_signalement sert aussi
-- la recherche des signalements d'un article. media_article_media_collecte (media, collecte_le DESC) sert la lecture des
-- articles d'un média suivi (EvenementsEntites : sans lui, PostgreSQL emploie l'unicité (media, cle) puis trie tous les
-- articles du média, PlansEntitesTest) ; media_article_collecte et entite_suivie_le servent la purge par date.
--
-- Conservation (ADR-0041) : la règle entites-non-suivies supprime, par lots, les entités dont le dernier passage date de plus
-- de 90 jours et qu'aucun abonnement ne désigne, avec leurs événements, rattachements, signalements, liens, disponibilités et
-- bandes-annonces (cascade) ; la collecte date le parent d'un lien comme ses œuvres, de sorte qu'un univers suivi garde ses
-- membres ; la règle
-- articles-medias supprime les articles de médias collectés avant la limite, après leurs rattachements. Les signalements
-- gardent le titre signalé jusqu'à la suppression de leur entité. Durées provisoires, en attente du porteur (question Q-5).
--
-- Entités désignées par les abonnements : quatre fonctions SECURITY DEFINER, en fin de fichier, lisent les filtres ENTITE de
-- subscription malgré la RLS (modèle de V42) et ne rendent que des identifiants d'entités ou des nombres : entités à
-- collecter, nombre de comptes d'un univers ou d'un média (seuil de 5 appliqué en base, ENT-11), date de passage des entités
-- suivies, lot d'entités non suivies. Elles ne sont exécutables que par argos_technique. La lecture de subscription est un
-- parcours des abonnements, sans index sur le contenu de filters : la table est petite (au plus quelques abonnements par
-- compte) et les fonctions sont appelées une fois par passage ou par page de résultats.
--
-- Pas d'index unique sur les abonnements à une entité (contrairement à subscription_suivi_sujet_uk de V42) : le suivi par
-- SubscriptionService.suivreEntite n'en crée qu'un par compte et par entité, sous verrou consultatif, mais la création
-- générique d'abonnements (ABO-11, ElementsEntitesAbonnementsTest) admet deux abonnements aux options différentes (question
-- ouverte du lot 2).
--
-- Retour arrière (arc42 §8.7) : DROP FUNCTION argos_entites_non_suivies(timestamptz, integer),
-- argos_marquer_entites_suivies(timestamptz), argos_suiveurs_entites(text[]), argos_entites_a_collecter() ; DROP TABLE
-- media_article, entite_video, entite_disponibilite, entite_lien, entite_signalement, entite_article,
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
    suivie_le             timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT entite_source_ck CHECK (char_length(source) > 0),
    CONSTRAINT entite_type_ck CHECK (char_length(type) > 0),
    CONSTRAINT entite_nom_ck CHECK (char_length(nom) > 0),
    CONSTRAINT entite_identifiant_ck CHECK (starts_with(identifiant, source || ':')
        AND char_length(identifiant) > char_length(source) + 1),
    CONSTRAINT entite_alias_ck CHECK (array_position(alias, NULL) IS NULL AND array_position(alias, '') IS NULL),
    CONSTRAINT entite_identifiants_externes_ck CHECK (jsonb_typeof(identifiants_externes) = 'object')
);

CREATE INDEX entite_suivie_le ON entite (suivie_le);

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
    media       text         NOT NULL,
    titre       text         NOT NULL,
    motif       text         NOT NULL,
    signale_le  timestamptz  NOT NULL,
    CONSTRAINT entite_signalement_element_entite_uk UNIQUE (element_id, entite),
    CONSTRAINT entite_signalement_media_ck CHECK (media ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT entite_signalement_titre_ck CHECK (char_length(titre) BETWEEN 1 AND 1000),
    CONSTRAINT entite_signalement_motif_ck CHECK (char_length(motif) BETWEEN 1 AND 200)
);

CREATE INDEX entite_signalement_entite ON entite_signalement (entite);
CREATE INDEX entite_signalement_media ON entite_signalement (media);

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
CREATE INDEX media_article_media_collecte ON media_article (media, collecte_le DESC);

CREATE TABLE entite_lien (
    parent      text         NOT NULL REFERENCES entite (identifiant) ON DELETE CASCADE,
    enfant      text         NOT NULL REFERENCES entite (identifiant) ON DELETE CASCADE,
    fonction    text         NOT NULL DEFAULT '',
    observe_le  timestamptz  NOT NULL,
    PRIMARY KEY (parent, enfant, fonction),
    CONSTRAINT entite_lien_fonction_ck CHECK (fonction ~ '^([A-Z]+(_[A-Z]+)*)?$'),
    CONSTRAINT entite_lien_distincts_ck CHECK (parent <> enfant)
);

CREATE INDEX entite_lien_enfant ON entite_lien (enfant);

CREATE TABLE entite_disponibilite (
    id           uuid         PRIMARY KEY,
    entite       text         NOT NULL REFERENCES entite (identifiant) ON DELETE CASCADE,
    pays         text         NOT NULL,
    fournisseur  integer      NOT NULL,
    offre        text         NOT NULL,
    plateforme   text         NOT NULL,
    lien         text,
    repere_le    timestamptz  NOT NULL,
    vu_le        timestamptz  NOT NULL,
    CONSTRAINT entite_disponibilite_cle_uk UNIQUE (entite, pays, fournisseur, offre),
    CONSTRAINT entite_disponibilite_pays_ck CHECK (pays ~ '^[A-Z]{2}$'),
    CONSTRAINT entite_disponibilite_offre_ck CHECK (offre IN ('FLATRATE', 'ADS', 'RENT', 'BUY')),
    CONSTRAINT entite_disponibilite_plateforme_ck CHECK (char_length(plateforme) BETWEEN 1 AND 200),
    CONSTRAINT entite_disponibilite_lien_ck CHECK (lien IS NULL
        OR (lien ~ '^https://www\.themoviedb\.org/[^[:space:]]*$' AND char_length(lien) <= 2000))
);

CREATE TABLE entite_video (
    id          uuid         PRIMARY KEY,
    entite      text         NOT NULL REFERENCES entite (identifiant) ON DELETE CASCADE,
    site        text         NOT NULL,
    cle         text         NOT NULL,
    nom         text         NOT NULL,
    lien        text         NOT NULL,
    publie_le   timestamptz,
    observe_le  timestamptz  NOT NULL,
    CONSTRAINT entite_video_site_cle_uk UNIQUE (entite, site, cle),
    CONSTRAINT entite_video_site_ck CHECK (site IN ('YouTube', 'Vimeo')),
    CONSTRAINT entite_video_cle_ck CHECK (cle ~ '^[A-Za-z0-9_-]{1,32}$'),
    CONSTRAINT entite_video_nom_ck CHECK (char_length(nom) BETWEEN 1 AND 200),
    CONSTRAINT entite_video_lien_ck CHECK (lien = CASE site WHEN 'Vimeo' THEN 'https://vimeo.com/'
        ELSE 'https://www.youtube.com/watch?v=' END || cle)
);

-- Entités désignées par les abonnements. subscription est sous RLS et argos_technique n'a pas de contexte utilisateur : quatre
-- fonctions SECURITY DEFINER (modèle de V42, propriété du propriétaire du schéma, search_path figé) lisent les filtres ENTITE
-- des abonnements, sans rendre aucun compte. Elles sont exécutables par argos_technique seul.

-- Entités à collecter : celles que désigne au moins un abonnement personnel actif, chacune une fois (ENT-10-S1).
CREATE FUNCTION argos_entites_a_collecter()
    RETURNS SETOF text
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $fn$
    SELECT DISTINCT f.filtre ->> 'value'
    FROM subscription s CROSS JOIN LATERAL jsonb_array_elements(s.filters) AS f(filtre)
    WHERE s.scope = 'PERSONAL' AND s.state = 'ACTIVE' AND f.filtre ->> 'type' = 'ENTITE'
    ORDER BY 1
$fn$;

-- Nombre de comptes qui suivent chaque univers ou média de la liste, à partir de 5 seulement (ENT-11, INV-3) : le seuil est
-- appliqué ici, la fonction ne rend aucune ligne sous lui et jamais pour une autre source (personne, œuvre, société). Un
-- compte compte pour un, quel que soit son nombre d'abonnements à l'entité.
CREATE FUNCTION argos_suiveurs_entites(p_entites text[])
    RETURNS TABLE (identifiant text, comptes integer)
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $fn$
    SELECT f.filtre ->> 'value', count(DISTINCT s.owner_user_id)::integer
    FROM subscription s CROSS JOIN LATERAL jsonb_array_elements(s.filters) AS f(filtre)
    WHERE s.scope = 'PERSONAL' AND s.state = 'ACTIVE' AND f.filtre ->> 'type' = 'ENTITE'
      AND f.filtre ->> 'value' = ANY (p_entites)
      AND (starts_with(f.filtre ->> 'value', 'univers:') OR starts_with(f.filtre ->> 'value', 'media:'))
    GROUP BY 1
    HAVING count(DISTINCT s.owner_user_id) >= 5
$fn$;

-- Date de passage des entités qu'un abonnement désigne, actif ou suspendu : le délai de conservation d'une entité court
-- depuis le dernier passage qui l'a vue suivie. Rend le nombre d'entités datées.
CREATE FUNCTION argos_marquer_entites_suivies(p_instant timestamptz)
    RETURNS integer
    LANGUAGE plpgsql VOLATILE SECURITY DEFINER SET search_path = public, pg_temp
AS $fn$
DECLARE
    v_datees integer;
BEGIN
    IF p_instant IS NULL THEN
        RAISE invalid_parameter_value USING MESSAGE = 'date de passage obligatoire';
    END IF;
    UPDATE entite e SET suivie_le = p_instant
    WHERE e.suivie_le < p_instant
      AND EXISTS (SELECT 1 FROM subscription s CROSS JOIN LATERAL jsonb_array_elements(s.filters) AS f(filtre)
                  WHERE f.filtre ->> 'type' = 'ENTITE' AND f.filtre ->> 'value' = e.identifiant);
    GET DIAGNOSTICS v_datees = ROW_COUNT;
    RETURN v_datees;
END
$fn$;

-- Un lot d'entités que la règle de conservation peut supprimer : dernier passage antérieur à la limite, et aucun abonnement,
-- quels que soient sa portée et son état, qui la désigne au moment de l'appel. Les plus anciennes d'abord.
CREATE FUNCTION argos_entites_non_suivies(p_limite timestamptz, p_lot integer)
    RETURNS SETOF text
    LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $fn$
BEGIN
    IF p_limite IS NULL OR p_lot IS NULL OR p_lot < 1 THEN
        RAISE EXCEPTION 'limite et taille de lot obligatoires, lot positif' USING ERRCODE = 'invalid_parameter_value';
    END IF;
    RETURN QUERY
    SELECT e.identifiant
    FROM entite e
    WHERE e.suivie_le < p_limite
      AND NOT EXISTS (SELECT 1 FROM subscription s CROSS JOIN LATERAL jsonb_array_elements(s.filters) AS f(filtre)
                      WHERE f.filtre ->> 'type' = 'ENTITE' AND f.filtre ->> 'value' = e.identifiant)
    ORDER BY e.suivie_le, e.identifiant
    LIMIT p_lot;
END
$fn$;

REVOKE EXECUTE ON FUNCTION argos_entites_a_collecter() FROM PUBLIC;
REVOKE EXECUTE ON FUNCTION argos_suiveurs_entites(text[]) FROM PUBLIC;
REVOKE EXECUTE ON FUNCTION argos_marquer_entites_suivies(timestamptz) FROM PUBLIC;
REVOKE EXECUTE ON FUNCTION argos_entites_non_suivies(timestamptz, integer) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION argos_entites_a_collecter() TO argos_technique;
GRANT EXECUTE ON FUNCTION argos_suiveurs_entites(text[]) TO argos_technique;
GRANT EXECUTE ON FUNCTION argos_marquer_entites_suivies(timestamptz) TO argos_technique;
GRANT EXECUTE ON FUNCTION argos_entites_non_suivies(timestamptz, integer) TO argos_technique;
