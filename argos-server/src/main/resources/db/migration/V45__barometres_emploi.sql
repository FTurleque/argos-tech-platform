-- Baromètres du marché du travail (changement OpenSpec barometres-emploi, tâches 1.4 et 2.4). Exigences : EMP-02 (référentiel
-- des métiers), EMP-04 (collecte des indicateurs), EMP-05 (comparaison de périodes), EMP-07 (nombre de personnes avec seuil),
-- INV-8. Conception : design.md, « Persistance et intégrité » ; ADR-0046 (Proposé), ADR-0016 et ADR-0035 (droits), ADR-0041
-- (conservation).
--
-- rome_metier, rome_appellation : copie versionnée du Répertoire opérationnel des métiers et des emplois (ROME) de France
-- Travail, importée par le module emploi à partir d'un fichier de l'exploitant ; chaque ligne porte la version du fichier
-- importé, et un import remplace toutes les lignes en une transaction. Le code ROME est une lettre suivie de quatre chiffres.
-- intitule_recherche et appellation_recherche gardent le texte sans accent ni majuscule, pour la recherche par mots
-- (EMP-02-S1). Un métier peut n'avoir aucune appellation. Données de référence, sans compte ni espace.
--
-- emploi_publication : un indicateur publié par France Travail pour un couple métier-territoire et une période (INV-8). Le
-- territoire est FR (France entière), REG-<code> (région) ou DEP-<code> (département). Une nouvelle période ajoute une ligne
-- sans effacer les précédentes ; une correction de la source remplace la valeur de la même période et date la correction
-- (corrige_le). La valeur est un nombre (valeur_nombre) ou un niveau publié en toutes lettres (valeur_texte) ; l'unité n'est
-- renseignée que pour un salaire (EMP-06). publie_le est la date de publication donnée par la source, vide si elle n'en donne
-- pas ; collecte_le est l'instant de la dernière lecture de la publication par la collecte (une publication inchangée est datée
-- de nouveau) et sert la conservation. Aucune ligne ne désigne un compte : seuls
-- les abonnements, sous RLS, disent qui suit quoi.
--
-- Les tables ne portent ni espace ni compte : elles sont hors RLS (CouvertureRlsTest) et sans aucun droit pour argos_app. Le
-- module emploi lit et écrit sous le rôle technique (droits par défaut de V22), comme entites.
--
-- Index : l'unicité de emploi_publication commence par le couple métier-territoire et sert la lecture d'un baromètre ;
-- emploi_publication_collecte sert la purge par date ; rome_appellation_code_rome_appellation_uk commence par la clé étrangère.
--
-- Conservation (ADR-0041) : la règle publications-emploi supprime par lots les publications collectées il y a plus de deux
-- ans, durée du design (comparaison annuelle), provisoire en attente du porteur.
--
-- Baromètres désignés par les abonnements : deux fonctions SECURITY DEFINER (modèle de V43, propriété du propriétaire du
-- schéma, search_path figé) lisent les filtres BAROMETRE de subscription malgré la RLS et ne rendent que des couples
-- métier-territoire ou des nombres : couples à collecter (EMP-04), nombre de comptes de chaque baromètre à partir de 5 (EMP-07,
-- seuil appliqué ici). Elles ne sont exécutables que par argos_technique. Aucune fonction ne rend un compte.
--
-- Retour arrière (arc42 §8.7) : DROP FUNCTION argos_suiveurs_barometres(text[]), argos_barometres_a_collecter() ; DROP TABLE
-- emploi_publication, rome_appellation, rome_metier ; retrait de la ligne V45 de flyway_schema_history. Aucune donnée source
-- n'est touchée ; le référentiel se réimporte et les publications se recollectent. Un serveur antérieur ne
-- connaît pas le type BAROMETRE : il refuse d'en créer et ne le déplie pas ; sa lecture d'un abonnement qui en porte un n'est
-- pas éprouvée. Avant de revenir au serveur antérieur, supprimer les abonnements dont un filtre est de type BAROMETRE
-- (subscription.filters) est la précaution à prendre (arc42 §8.7) ; cette suppression est irréversible.
CREATE TABLE rome_metier (
    code_rome          text  PRIMARY KEY,
    intitule           text  NOT NULL,
    intitule_recherche text  NOT NULL,
    version            text  NOT NULL,
    CONSTRAINT rome_metier_code_rome_ck CHECK (code_rome ~ '^[A-Z][0-9]{4}$'),
    CONSTRAINT rome_metier_intitule_ck CHECK (char_length(intitule) > 0),
    CONSTRAINT rome_metier_version_ck CHECK (char_length(version) > 0)
);

CREATE TABLE rome_appellation (
    id                     bigint  GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code_rome              text    NOT NULL REFERENCES rome_metier (code_rome) ON DELETE CASCADE,
    appellation            text    NOT NULL,
    appellation_recherche  text    NOT NULL,
    version                text    NOT NULL,
    CONSTRAINT rome_appellation_code_rome_appellation_uk UNIQUE (code_rome, appellation),
    CONSTRAINT rome_appellation_appellation_ck CHECK (char_length(appellation) > 0),
    CONSTRAINT rome_appellation_version_ck CHECK (char_length(version) > 0)
);

CREATE TABLE emploi_publication (
    id             uuid         PRIMARY KEY,
    code_rome      text         NOT NULL,
    territoire     text         NOT NULL,
    indicateur     text         NOT NULL,
    periode_debut  date         NOT NULL,
    periode_fin    date         NOT NULL,
    valeur_nombre  numeric,
    valeur_texte   text,
    unite          text,
    publie_le      date,
    corrige_le     timestamptz,
    collecte_le    timestamptz  NOT NULL,
    CONSTRAINT emploi_publication_cle_uk UNIQUE (code_rome, territoire, indicateur, periode_debut, periode_fin),
    CONSTRAINT emploi_publication_code_rome_ck CHECK (code_rome ~ '^[A-Z][0-9]{4}$'),
    CONSTRAINT emploi_publication_territoire_ck CHECK (territoire ~ '^(FR|REG-[0-9A-Z]{2}|DEP-[0-9A-Z]{2,3})$'),
    CONSTRAINT emploi_publication_indicateur_ck CHECK (indicateur IN ('DEMANDEURS_INSCRITS', 'NOUVEAUX_DEMANDEURS',
        'OFFRES_ENREGISTREES', 'EMBAUCHES', 'DYNAMIQUE_EMPLOI', 'DIFFICULTES_RECRUTEMENT', 'SALAIRE_PROPOSE')),
    CONSTRAINT emploi_publication_periode_ck CHECK (periode_fin >= periode_debut),
    CONSTRAINT emploi_publication_valeur_ck CHECK ((valeur_nombre IS NOT NULL) <> (valeur_texte IS NOT NULL)),
    CONSTRAINT emploi_publication_valeur_texte_ck CHECK (valeur_texte IS NULL OR char_length(valeur_texte) BETWEEN 1 AND 100),
    CONSTRAINT emploi_publication_unite_ck CHECK ((indicateur = 'SALAIRE_PROPOSE') = (unite IS NOT NULL)),
    CONSTRAINT emploi_publication_unite_valeur_ck CHECK (
        unite IS NULL OR unite IN ('BRUT_ANNUEL', 'BRUT_MENSUEL', 'BRUT_HORAIRE'))
);

CREATE INDEX emploi_publication_collecte ON emploi_publication (collecte_le);

-- Couples métier-territoire à collecter : ceux que désigne au moins un abonnement personnel actif, chacun une fois (EMP-04-S1).
CREATE FUNCTION argos_barometres_a_collecter()
    RETURNS TABLE (code_rome text, territoire text)
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $fn$
    SELECT DISTINCT split_part(f.filtre ->> 'value', ':', 1), split_part(f.filtre ->> 'value', ':', 2)
    FROM subscription s CROSS JOIN LATERAL jsonb_array_elements(s.filters) AS f(filtre)
    WHERE s.scope = 'PERSONAL' AND s.state = 'ACTIVE' AND f.filtre ->> 'type' = 'BAROMETRE'
    ORDER BY 1, 2
$fn$;

-- Nombre de comptes qui suivent chaque baromètre de la liste (valeur <code ROME>:<territoire>), à partir de 5 seulement
-- (EMP-07, INV-3) : le seuil est appliqué ici, la fonction ne rend aucune ligne sous lui. Un compte compte pour un, quel que
-- soit son nombre d'abonnements au baromètre.
CREATE FUNCTION argos_suiveurs_barometres(p_barometres text[])
    RETURNS TABLE (barometre text, comptes integer)
    LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public, pg_temp
AS $fn$
    SELECT f.filtre ->> 'value', count(DISTINCT s.owner_user_id)::integer
    FROM subscription s CROSS JOIN LATERAL jsonb_array_elements(s.filters) AS f(filtre)
    WHERE s.scope = 'PERSONAL' AND s.state = 'ACTIVE' AND f.filtre ->> 'type' = 'BAROMETRE'
      AND f.filtre ->> 'value' = ANY (p_barometres)
    GROUP BY 1
    HAVING count(DISTINCT s.owner_user_id) >= 5
$fn$;

REVOKE EXECUTE ON FUNCTION argos_barometres_a_collecter() FROM PUBLIC;
REVOKE EXECUTE ON FUNCTION argos_suiveurs_barometres(text[]) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION argos_barometres_a_collecter() TO argos_technique;
GRANT EXECUTE ON FUNCTION argos_suiveurs_barometres(text[]) TO argos_technique;
