-- Chemin de recherche des fonctions SECURITY DEFINER (changement OpenSpec enrichir-ma-veille ; ADR-0016, ADR-0035).
--
-- Chaque routine SECURITY DEFINER du schéma public fige search_path = public, pg_temp : le schéma temporaire, placé
-- en dernier, ne masque jamais une table ou une fonction de public par un objet temporaire créé par l'appelant. Seul le
-- réglage search_path change : ni le corps, ni le propriétaire, ni les droits d'exécution (CheminDeRechercheDesFonctionsTest).
-- Aucune donnée, table, politique ni droit sur les tables ne change ; la version antérieure de l'application fonctionne
-- avec cette migration appliquée.
-- Retour arrière : inutile pour revenir à la version antérieure de l'application. S'il est voulu, ALTER FUNCTION … SET
-- search_path = public sur les seules fonctions qui le portaient avant V54 (toutes sauf argos_entites_a_collecter,
-- argos_suiveurs_entites, argos_marquer_entites_suivies, argos_entites_non_suivies et celles créées ensuite avec
-- pg_temp), puis retrait de la ligne de flyway_schema_history, sans perte de données (arc42 §8.7).
DO $$
DECLARE
    routine regprocedure;
BEGIN
    FOR routine IN
        SELECT p.oid::regprocedure
        FROM pg_proc p
        WHERE p.prosecdef AND p.pronamespace = 'public'::regnamespace
    LOOP
        EXECUTE format('ALTER ROUTINE %s SET search_path = public, pg_temp', routine);
    END LOOP;
END
$$;
