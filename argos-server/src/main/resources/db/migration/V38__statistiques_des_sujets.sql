-- Statistiques des sujets suivables (changement OpenSpec suivre-des-sujets, tâche 5.1). Exigences : SUJ-06 (indicateurs
-- d'une vignette : éléments des 30 derniers jours, nombre de comptes seulement s'il atteint 5, aucun compte révélé),
-- INV-2 (index d'unicité du suivi), INV-3. Conception : design.md, D4 et « Sécurité et isolation » ; ADR-0016 et ADR-0035
-- (fonction SECURITY DEFINER).
--
-- sujet_statistique porte une ligne par sujet publié du catalogue : le nombre d'éléments rapprochés sur 30 jours, que
-- Java calcule, et le nombre de comptes qui suivent le sujet par un abonnement personnel actif à filtre unique SUJET,
-- que la base calcule. Cette valeur est un agrégat sans compte ni espace, lisible par tout compte : la table est une
-- donnée de référence globale (CouvertureRlsTest), hors RLS ; elle est remplacée à chaque recalcul, sa taille est celle
-- du catalogue (ConservationCompleteTest).
--
-- Le seuil de 5 est appliqué en base, à deux endroits : la fonction écrit comptes = 0 sous le seuil, et la contrainte
-- sujet_statistique_comptes_ck refuse toute valeur de 1 à 4. 0 signifie « aucun nombre à restituer », qu'il y ait eu zéro
-- ou quelques comptes : l'API ne peut pas distinguer ces cas, donc ne peut pas révéler un nombre sous le seuil.
--
-- Droits : argos_app lit seulement. L'écriture ne passe que par argos_recalculer_statistiques_sujets, SECURITY DEFINER
-- (propriété du propriétaire du schéma, qui lit subscription malgré la RLS), exécutable par argos_technique seul
-- (tâche planifiée, sans contexte utilisateur) ; les droits d'écriture que les privilèges par défaut de V22 donnent à
-- argos_technique sur la table sont retirés. La fonction reçoit les nombres d'éléments déjà calculés : elle ne lit que
-- subscription. Elle remplace l'ensemble des lignes (un sujet retiré du catalogue disparaît) par un DELETE et un
-- INSERT … ON CONFLICT, dans la transaction de l'appelant : un échec laisse les valeurs précédentes. Une liste vide est
-- refusée (elle viendrait d'un chargement défaillant du catalogue et viderait la table). Une ligne n'est remplacée ni
-- supprimée que par un calcul de date égale ou postérieure : un calcul plus ancien, terminé après un plus récent, ne
-- l'écrase pas et ne retire pas les lignes que celui-ci a écrites. La date du calcul est un paramètre (instant Java).
--
-- subscription_suivi_sujet_uk : un compte a au plus un abonnement personnel dont l'unique filtre est un sujet donné, quel
-- que soit son état (INV-2). SubscriptionService.suivreSujet le garantit déjà par un verrou consultatif de transaction ;
-- l'index est la défense en profondeur de la base. Aucune ligne existante ne le viole : le filtre SUJET naît avec ce
-- changement, qui n'est pas fusionné ; la table des abonnements est petite, la création de l'index est brève.
--
-- Lecture de subscription : un parcours des abonnements personnels une fois par jour (le filtre sur le contenu de filters
-- est celui de l'index partiel subscription_suivi_sujet_uk, qui peut le servir ; subscription_owner_user ne le sert pas, et
-- la table compte au plus un abonnement par compte et par sujet suivi). La lecture de sujet_statistique est une lecture
-- complète d'une table de la taille du catalogue.
--
-- Retour arrière (arc42 §8.7) : DROP INDEX subscription_suivi_sujet_uk ; DROP FUNCTION
-- argos_recalculer_statistiques_sujets(text[], integer[], timestamptz) ; DROP TABLE sujet_statistique ; retrait de la ligne
-- V38 de flyway_schema_history. Aucune donnée source n'est touchée ; sans la table, l'API ne restitue aucun indicateur. Les
-- abonnements à un sujet (filtre SUJET) restent en base après le DROP : le serveur précédent les ignore, ils ne retiennent
-- plus aucun élément.
CREATE TABLE sujet_statistique (
    sujet        text         PRIMARY KEY,
    elements_30j integer      NOT NULL,
    comptes      integer      NOT NULL,
    calcule_le   timestamptz  NOT NULL,
    CONSTRAINT sujet_statistique_sujet_ck CHECK (char_length(sujet) > 0),
    CONSTRAINT sujet_statistique_elements_ck CHECK (elements_30j >= 0),
    CONSTRAINT sujet_statistique_comptes_ck CHECK (comptes = 0 OR comptes >= 5)
);

CREATE UNIQUE INDEX subscription_suivi_sujet_uk ON subscription (owner_user_id, (filters -> 0 ->> 'value'))
    WHERE scope = 'PERSONAL' AND jsonb_array_length(filters) = 1 AND filters -> 0 ->> 'type' = 'SUJET';

GRANT SELECT ON sujet_statistique TO argos_app;
REVOKE INSERT, UPDATE, DELETE ON sujet_statistique FROM argos_technique;

CREATE FUNCTION argos_recalculer_statistiques_sujets(p_sujets text[], p_elements integer[], p_calcule_le timestamptz)
    RETURNS integer
    LANGUAGE plpgsql VOLATILE SECURITY DEFINER SET search_path = public
AS $fn$
DECLARE
    c_seuil CONSTANT integer := 5;
    v_ecrits integer;
BEGIN
    IF p_sujets IS NULL OR p_elements IS NULL OR p_calcule_le IS NULL
       OR coalesce(cardinality(p_sujets), 0) = 0
       OR coalesce(cardinality(p_sujets), 0) <> coalesce(cardinality(p_elements), 0) THEN
        RAISE invalid_parameter_value
            USING MESSAGE = 'statistiques de sujets invalides : sujets, éléments et date sont obligatoires, non vides, en nombre égal';
    END IF;
    IF EXISTS (SELECT 1 FROM unnest(p_sujets, p_elements) AS e(sujet, elements)
               WHERE e.sujet IS NULL OR e.sujet = '' OR e.elements IS NULL OR e.elements < 0) THEN
        RAISE invalid_parameter_value
            USING MESSAGE = 'statistiques de sujets invalides : sujet vide ou nombre d''éléments négatif';
    END IF;
    IF (SELECT count(DISTINCT e.sujet) FROM unnest(p_sujets) AS e(sujet)) <> coalesce(cardinality(p_sujets), 0) THEN
        RAISE invalid_parameter_value USING MESSAGE = 'statistiques de sujets invalides : sujet répété';
    END IF;

    DELETE FROM sujet_statistique WHERE sujet <> ALL (p_sujets) AND calcule_le <= p_calcule_le;

    INSERT INTO sujet_statistique (sujet, elements_30j, comptes, calcule_le)
    SELECT e.sujet, e.elements,
           CASE WHEN coalesce(c.comptes, 0) >= c_seuil THEN c.comptes::integer ELSE 0 END,
           p_calcule_le
    FROM unnest(p_sujets, p_elements) AS e(sujet, elements)
    LEFT JOIN (SELECT s.filters -> 0 ->> 'value' AS sujet, count(DISTINCT s.owner_user_id) AS comptes
               FROM subscription s
               WHERE s.scope = 'PERSONAL' AND s.state = 'ACTIVE' AND jsonb_array_length(s.filters) = 1
                 AND s.filters -> 0 ->> 'type' = 'SUJET'
               GROUP BY 1) c ON c.sujet = e.sujet
    ON CONFLICT (sujet) DO UPDATE
        SET elements_30j = EXCLUDED.elements_30j, comptes = EXCLUDED.comptes, calcule_le = EXCLUDED.calcule_le
        WHERE sujet_statistique.calcule_le <= EXCLUDED.calcule_le;
    GET DIAGNOSTICS v_ecrits = ROW_COUNT;
    RETURN v_ecrits;
END
$fn$;

REVOKE EXECUTE ON FUNCTION argos_recalculer_statistiques_sujets(text[], integer[], timestamptz) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION argos_recalculer_statistiques_sujets(text[], integer[], timestamptz) TO argos_technique;
