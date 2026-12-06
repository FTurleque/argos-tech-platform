-- Compléments du jeu de référence pour la campagne des pages profondes de « Ma veille » (PRF-07-S4, PRF-10-S5 ;
-- changement fiabiliser-ma-veille, tâche 3.1). À charger après donnees-performance.sql, sous l'utilisateur de connexion,
-- hors RLS, comme lui. Idempotent : identifiants dérivés des numéros (md5), ON CONFLICT DO NOTHING.
-- Variables : espace_fiches (espace créé par l'API pour les fiches), auteur (compte expert du domaine, qui
-- valide les fiches), fiches.
--
-- 1. Avis longs : le résumé de chaque avis du jeu (PERF-2099-*) devient un texte Markdown de plus de 20 000 caractères
--    (titres, listes, liens, code), et son texte réduit enregistré est effacé : « Ma veille » réduit alors le texte à la
--    lecture, jusqu'à ce que la tâche signal-reprise-textes l'enregistre.
-- 2. Fiches réglementaires : `fiches` fiches validées de l'espace des fiches, au domaine « paie », dont les dates de
--    publication se recoupent par groupes de dix (ordre de PRF-09 départagé par l'identifiant).
BEGIN;

CREATE TEMP TABLE pages_constantes ON COMMIT DROP AS
SELECT :'espace_fiches'::uuid AS espace, :'auteur'::uuid AS auteur, :fiches AS fiches, 'paie'::text AS domaine,
       'Paie'::text AS libelle, 'PERF-2099-%'::text AS avis, 'JORFTEXT7700'::text AS prefixe_texte, 60 AS sections,
       date '2026-11-01' AS publication, date '2027-01-01' AS effet, 'performance'::text AS reference;

CREATE TEMP TABLE pages_resume ON COMMIT DROP AS
SELECT string_agg(format(E'## Section %1$s : versions concernées\n\n'
    || E'La bibliothèque **org.perf:lib** accepte une entrée non bornée dans le chemin de décodage %1$s : un attaquant '
    || E'distant peut épuiser la mémoire du processus. Voir [l''avis amont](https://example.org/avis/%1$s) et le '
    || E'[correctif](https://example.org/correctif/%1$s).\n\n'
    || E'- versions antérieures à `2.0.%1$s` concernées ;\n- contournement : limiter la taille des entrées ;\n'
    || E'- correctif : passer à la version `2.0.%1$s`.\n\n'
    || E'```java\nDecodeur decodeur = Decodeur.borne(%1$s * 1024);\ndecodeur.lire(flux);\n```\n\n', section), '')
       AS texte
FROM pages_constantes k, generate_series(1, k.sections) section;

UPDATE signal s SET summary = r.texte, summary_reduit = NULL
FROM pages_resume r, pages_constantes k
WHERE s.external_id LIKE k.avis;

INSERT INTO domaine_metier (espace_id, code, libelle, modifie_par, modifie_le)
SELECT k.espace, k.domaine, k.libelle, k.auteur, now() FROM pages_constantes k
ON CONFLICT DO NOTHING;

INSERT INTO expert_domaine (espace_id, domaine, compte_id, modifie_par, modifie_le)
SELECT k.espace, k.domaine, k.auteur, k.auteur, now() FROM pages_constantes k
ON CONFLICT DO NOTHING;

INSERT INTO texte_officiel (id, identifiant, source, nature, nor, titre, date_publication, date_effet, motif_date_effet,
                            archive, collecte_le)
SELECT md5('perf-texte-' || rang)::uuid, k.prefixe_texte || lpad(rang::text, 8, '0'), 'JORF', 'DECRET', 'PERF2600001D',
       'Décret de performance ' || rang, k.publication - (rang / 10), k.effet + rang, k.reference, k.reference, now()
FROM pages_constantes k, generate_series(1, k.fiches) rang
ON CONFLICT DO NOTHING;

INSERT INTO fiche_reglementaire (id, texte_id, espace_id, etat_validation, etat_suivi, resume, resume_origine, date_effet,
                                 date_effet_origine, decide_par, decide_le, cree_le, modifie_le)
SELECT md5('perf-fiche-' || rang)::uuid, md5('perf-texte-' || rang)::uuid, k.espace, 'VALIDEE', 'NOUVEAU',
       'Fiche de performance ' || rang, 'EXPERT', k.effet + rang, 'TEXTE', k.auteur, now(), now(), now()
FROM pages_constantes k, generate_series(1, k.fiches) rang
ON CONFLICT DO NOTHING;

INSERT INTO fiche_domaine (fiche_id, espace_id, domaine, origine, motif)
SELECT md5('perf-fiche-' || rang)::uuid, k.espace, k.domaine, 'REGLE', k.reference
FROM pages_constantes k, generate_series(1, k.fiches) rang
ON CONFLICT DO NOTHING;

COMMIT;
