-- Politiques de lecture des actualités calculées une fois par requête (changement OpenSpec enrichir-ma-veille, tâche 3.4 ;
-- PRF-07, PRF-12, ADR-0016, ADR-0032). Mesure : docs/architecture/quality/mesure-actualites-volume.md.
--
-- Les politiques de V10 appelaient, pour chaque ligne d'actualité lue, argos_espace_lisible et argos_actualite_lisible,
-- fonctions SECURITY DEFINER que PostgreSQL n'intègre pas à la requête : environ 80 µs par ligne sous argos_app contre
-- 1,5 µs sans RLS, soit 4 s pour 50 000 actualités visibles. Les espaces lisibles du compte courant et les sources web
-- qu'il lit sont maintenant deux tableaux, calculés une fois par requête (sous-requête scalaire, évaluée une seule fois)
-- puis comparés à chaque ligne. La visibilité ne change pas :
--   - une actualité est lisible de son propriétaire ou des membres de son espace (avec l'espace courant, s'il est
--     transmis), et si une source lisible la cite ;
--   - une citation est lisible si sa source l'est ; un rapprochement l'est des membres de son espace.
-- Une source est lisible de son propriétaire (source personnelle) ou des membres de son espace (source d'espace), sous
-- la même contrainte d'espace courant : c'est le prédicat de argos_source_web_lisible (V10), calculé pour toutes les
-- sources d'un coup.
--
-- La condition de source s'écrit par IN et non par EXISTS corrélé : le planificateur facture un EXISTS corrélé à chaque
-- ligne de actualite (coût estimé de plusieurs millions pour 50 000 lignes, d'où une compilation JIT de plus de 100 ms
-- par requête), alors qu'il évalue l'IN une fois, en table de hachage. actualite_id étant NOT NULL, les deux écritures
-- donnent les mêmes lignes. Le résultat dépend aussi de actualite_source_lecture, que la sous-requête lit sous la RLS
-- de cette table : les deux politiques gardent le même prédicat de source.
--
-- Les deux fonctions de V10 ne servent plus et sont retirées. Les nouvelles gardent leur modèle : SECURITY DEFINER,
-- chemin de recherche fixé, exécution retirée à PUBLIC et accordée à argos_app (argos_technique la reçoit par les
-- privilèges par défaut de V22 et n'en tire rien : hors contexte, les tableaux sont vides). Aucune table, aucune
-- colonne et aucun droit sur les tables ne change.
--
-- Retour arrière : recréer argos_source_web_lisible et argos_actualite_lisible telles que dans V10 (avec leurs REVOKE et
-- GRANT), rétablir les trois politiques de V10 par ALTER POLICY, puis DROP FUNCTION argos_sources_web_lisibles,
-- argos_espaces_lisibles (arc42 §8.7).

-- Espaces dont le compte courant est membre ; un espace courant transmis restreint l'ensemble à cet espace
-- (prédicat de argos_espace_lisible, V2). Tableau vide sans compte courant.
CREATE FUNCTION argos_espaces_lisibles() RETURNS uuid[]
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
AS $$
    SELECT COALESCE(array_agg(a.espace_id), '{}'::uuid[])
    FROM appartenance a
    WHERE a.compte_id = argos_compte_courant()
      AND (argos_espace_courant() IS NULL OR a.espace_id = argos_espace_courant())
$$;

-- Sources web lisibles du compte courant : ses sources personnelles et les sources des espaces lisibles.
CREATE FUNCTION argos_sources_web_lisibles() RETURNS uuid[]
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public
AS $$
    SELECT COALESCE(array_agg(s.id), '{}'::uuid[])
    FROM source_web s
    WHERE (s.portee = 'PERSONNELLE' AND s.proprietaire_id = argos_compte_courant())
       OR (s.portee = 'ESPACE' AND s.espace_id = ANY ((SELECT argos_espaces_lisibles())::uuid[]))
$$;

REVOKE EXECUTE ON FUNCTION argos_espaces_lisibles(), argos_sources_web_lisibles() FROM PUBLIC;
GRANT EXECUTE ON FUNCTION argos_espaces_lisibles(), argos_sources_web_lisibles() TO argos_app;

ALTER POLICY actualite_lecture ON actualite
    USING ((proprietaire_id = argos_compte_courant() OR espace_id = ANY ((SELECT argos_espaces_lisibles())::uuid[]))
           AND id IN (SELECT x.actualite_id FROM actualite_source x
                      WHERE x.source_id = ANY ((SELECT argos_sources_web_lisibles())::uuid[])));

ALTER POLICY actualite_source_lecture ON actualite_source
    USING (source_id = ANY ((SELECT argos_sources_web_lisibles())::uuid[]));

ALTER POLICY actualite_impact_lecture ON actualite_impact
    USING (workspace_id = ANY ((SELECT argos_espaces_lisibles())::uuid[]));

DROP FUNCTION argos_actualite_lisible(uuid);
DROP FUNCTION argos_source_web_lisible(uuid);
