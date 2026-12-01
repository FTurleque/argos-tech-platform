-- Vues publiées des lectures étrangères jointes à une requête du lecteur (changement OpenSpec
-- isoler-lectures-sql-etrangeres, tâche 3.1 ; constat AUD-ARC-06 ; ADR-0037, ADR-0032). Conception : design.md, D3.
--
-- Chaque vue est publiée par le module propriétaire de la table, s'exécute avec les droits de l'appelant
-- (security_invoker, modèle V23 : la RLS de la table s'applique à argos_app comme à une lecture directe) et n'expose que
-- les colonnes lues. Aucune donnée copiée, aucune table ni politique modifiée. Les traitements techniques les lisent par
-- les droits par défaut d'argos_technique (V22). Retour arrière : DROP VIEW des vues ci-dessous, avec une application
-- qui lit les tables (arc42 §8.7).

-- Module signal : avis, paquets affectés, versions et actualités, lus par impact.
CREATE VIEW signal_public WITH (security_invoker = true) AS
    SELECT id, source, external_id, title, published_at, modified_at FROM signal;
CREATE VIEW signal_paquet_public WITH (security_invoker = true) AS
    SELECT signal_id, package_key FROM signal_package;
CREATE VIEW signal_version_public WITH (security_invoker = true) AS
    SELECT id FROM signal_version;
CREATE VIEW actualite_public WITH (security_invoker = true) AS
    SELECT id, espace_id, titre, texte, empreinte FROM actualite;

-- Module inventory : projets et composants, lus par impact.
CREATE VIEW projet_public WITH (security_invoker = true) AS
    SELECT id, workspace_id, name FROM project;
CREATE VIEW composant_public WITH (security_invoker = true) AS
    SELECT id, project_id, package_key, purl, version FROM component;

-- Module workspace : appartenances et courriels, lus par alerting ; nom des espaces, lu par inventory.
CREATE VIEW appartenance_public WITH (security_invoker = true) AS
    SELECT espace_id, compte_id FROM appartenance;
CREATE VIEW compte_courriel_public WITH (security_invoker = true) AS
    SELECT id, email FROM compte;
CREATE VIEW espace_nom_public WITH (security_invoker = true) AS
    SELECT id, nom FROM espace;

-- Module impact : état de traitement des impacts, lu par alerting.
CREATE VIEW impact_etat_public WITH (security_invoker = true) AS
    SELECT signal_id, workspace_id, state FROM project_impact;

-- Seules les vues qu'une requête lit sous le contexte d'un utilisateur sont accordées à argos_app.
GRANT SELECT ON signal_public, actualite_public, projet_public, composant_public, espace_nom_public TO argos_app;
