-- Sources éditoriales des sujets du catalogue (changement OpenSpec suivre-des-sujets, question Q-3 ; SUJ-12 ; ADR-0050,
-- ADR-0044, ADR-0028, ADR-0016).
--
-- Une source éditoriale (flux officiel d'un sujet) est une source web de portée CATALOGUE : ni espace, ni propriétaire,
-- ni créateur ; elle porte sa clé du catalogue (cle_catalogue) et les sujets publiés qui la déclarent (sujets), que le
-- serveur synchronise au démarrage depuis catalog/sources-editoriales.json et les fiches de sujets. Ses actualités forment
-- un troisième périmètre de déduplication (WEB-05) : ni espace, ni propriétaire, une ligne par empreinte.
--
-- Visibilité (ADR-0016) : une source du catalogue est lisible du compte courant si l'un de ses sujets est désigné par un
-- filtre SUJET d'un abonnement actif qui s'applique à lui (argos_sujets_suivis : ses abonnements personnels, et les
-- abonnements d'équipe des espaces lisibles auxquels il n'a pas renoncé, règle de SubscriptionService.activeFor). Ses
-- actualités suivent : la politique de lecture exige toujours une citation par une source lisible. Les sources d'espace et
-- personnelles gardent leurs règles ; argos_app ne crée, ne modifie ni ne supprime une source du catalogue (politiques
-- de V10 et V41 inchangées) : seul le serveur, hors contexte utilisateur (argos_technique), l'écrit.
--
-- Base remplie : colonnes ajoutées sans défaut ni réécriture ; les lignes existantes (ESPACE, PERSONNELLE) respectent les
-- contraintes nouvelles et aucune n'entre dans les index uniques partiels. Flyway applique la migration dans une seule
-- transaction, au démarrage, avant que le serveur ne serve : source_web et actualite restent sous verrou ACCESS EXCLUSIVE
-- jusqu'au commit, le temps de valider les contraintes et de créer les index, soit une passe sur chaque table (durée
-- non mesurée).
--
-- L'adresse d'une source du catalogue n'a pas d'index unique : le validateur du catalogue garantit l'unicité des adresses
-- d'une version du catalogue, et deux versions successives peuvent échanger les adresses de deux sources.
--
-- Abonnements d'équipe : argos_espaces_lisibles() se limite à l'espace courant quand il est posé ; « Actualités » lit
-- sans espace courant, donc avec tous les espaces dont le compte est membre (règle de SubscriptionService.activeFor).
--
-- Retour à la version précédente du serveur sans défaire le schéma : supprimer d'abord les sources du catalogue et leurs
-- actualités (DELETE FROM source_web WHERE portee = 'CATALOGUE' ; DELETE FROM actualite WHERE espace_id IS NULL AND
-- proprietaire_id IS NULL), que cette version ne sait ni collecter ni lister.
--
-- Retour arrière du schéma (arc42 §8.7) : après ces suppressions, recréer argos_sources_web_lisibles et les politiques
-- source_web_lecture et actualite_lecture telles que dans V48 et V10, la fonction avec search_path = public, pg_temp
-- (V54) ; DROP FUNCTION argos_sujets_suivis ; DROP INDEX actualite_catalogue_empreinte_uk, source_web_cle_catalogue_uk ;
-- rétablir actualite_perimetre_ck et source_web_portee_ck de V10 ; ALTER COLUMN cree_par SET NOT NULL ; DROP COLUMN
-- sujets, cle_catalogue ; retirer la ligne de V55 de flyway_schema_history.

ALTER TABLE source_web ADD COLUMN cle_catalogue varchar(64);
ALTER TABLE source_web ADD COLUMN sujets text[];
ALTER TABLE source_web ALTER COLUMN cree_par DROP NOT NULL;

ALTER TABLE source_web DROP CONSTRAINT source_web_portee_check;
ALTER TABLE source_web DROP CONSTRAINT source_web_portee_ck;
ALTER TABLE source_web ADD CONSTRAINT source_web_portee_ck CHECK (
    (portee = 'ESPACE' AND espace_id IS NOT NULL AND proprietaire_id IS NULL AND cree_par IS NOT NULL
        AND cle_catalogue IS NULL AND sujets IS NULL)
    OR (portee = 'PERSONNELLE' AND proprietaire_id IS NOT NULL AND espace_id IS NULL AND cree_par IS NOT NULL
        AND cle_catalogue IS NULL AND sujets IS NULL)
    OR (portee = 'CATALOGUE' AND espace_id IS NULL AND proprietaire_id IS NULL AND cree_par IS NULL
        AND cle_catalogue IS NOT NULL AND sujets IS NOT NULL)) NOT VALID;
ALTER TABLE source_web VALIDATE CONSTRAINT source_web_portee_ck;
ALTER TABLE source_web ADD CONSTRAINT source_web_cle_catalogue_ck
    CHECK (cle_catalogue IS NULL OR cle_catalogue ~ '^[a-z0-9]+(-[a-z0-9]+)*$') NOT VALID;
ALTER TABLE source_web VALIDATE CONSTRAINT source_web_cle_catalogue_ck;

CREATE UNIQUE INDEX source_web_cle_catalogue_uk ON source_web (cle_catalogue) WHERE cle_catalogue IS NOT NULL;

ALTER TABLE actualite DROP CONSTRAINT actualite_perimetre_ck;
ALTER TABLE actualite ADD CONSTRAINT actualite_perimetre_ck
    CHECK (espace_id IS NULL OR proprietaire_id IS NULL) NOT VALID;
ALTER TABLE actualite VALIDATE CONSTRAINT actualite_perimetre_ck;
CREATE UNIQUE INDEX actualite_catalogue_empreinte_uk ON actualite (empreinte)
    WHERE espace_id IS NULL AND proprietaire_id IS NULL;

-- Sujets désignés par un filtre SUJET des abonnements actifs qui s'appliquent au compte courant. Tableau vide sans compte.
CREATE FUNCTION argos_sujets_suivis() RETURNS text[]
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT COALESCE(array_agg(DISTINCT f.filtre ->> 'value'), '{}'::text[])
    FROM subscription s
    CROSS JOIN LATERAL jsonb_array_elements(s.filters) AS f(filtre)
    WHERE s.state = 'ACTIVE'
      AND f.filtre ->> 'type' = 'SUJET'
      AND ((s.scope = 'PERSONAL' AND s.owner_user_id = argos_compte_courant())
           OR (s.scope = 'TEAM' AND s.owner_workspace_id = ANY ((SELECT argos_espaces_lisibles())::uuid[])
               AND (s.mandatory OR NOT EXISTS (SELECT 1 FROM subscription_opt_out o
                                               WHERE o.subscription_id = s.id AND o.user_id = argos_compte_courant()))))
$$;

REVOKE EXECUTE ON FUNCTION argos_sujets_suivis() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION argos_sujets_suivis() TO argos_app;

-- Sources web lisibles du compte courant : ses sources personnelles, les sources des espaces lisibles et les sources du
-- catalogue de ses sujets suivis.
CREATE OR REPLACE FUNCTION argos_sources_web_lisibles() RETURNS uuid[]
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $$
    SELECT COALESCE(array_agg(s.id), '{}'::uuid[])
    FROM source_web s
    WHERE (s.portee = 'PERSONNELLE' AND s.proprietaire_id = argos_compte_courant())
       OR (s.portee = 'ESPACE' AND s.espace_id = ANY ((SELECT argos_espaces_lisibles())::uuid[]))
       OR (s.portee = 'CATALOGUE' AND s.sujets && (SELECT argos_sujets_suivis()))
$$;

ALTER POLICY source_web_lecture ON source_web
    USING ((portee = 'PERSONNELLE' AND proprietaire_id = argos_compte_courant())
           OR (portee = 'ESPACE' AND argos_espace_lisible(espace_id))
           OR (portee = 'CATALOGUE' AND sujets && (SELECT argos_sujets_suivis())));

ALTER POLICY actualite_lecture ON actualite
    USING ((proprietaire_id = argos_compte_courant() OR espace_id = ANY ((SELECT argos_espaces_lisibles())::uuid[])
            OR (espace_id IS NULL AND proprietaire_id IS NULL))
           AND id IN (SELECT x.actualite_id FROM actualite_source x
                      WHERE x.source_id = ANY ((SELECT argos_sources_web_lisibles())::uuid[])));
