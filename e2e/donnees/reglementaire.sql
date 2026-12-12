-- Fiche réglementaire en attente des parcours « Réglementaire » (completer-le-parametrage, REG-13) : texte publié ce jour,
-- rattaché au domaine « paie » de l'espace, résumé à rédiger et date d'effet proposée par l'IA. Écrit sous l'utilisateur de
-- connexion, hors RLS, comme l'écrivent la collecte et la préparation des fiches. Texte fictif.
-- Variables : espace, texte et fiche (uuid), identifiant (référence du texte, unique), titre.
BEGIN;

INSERT INTO texte_officiel (id, identifiant, source, nature, nor, titre, date_publication, archive, collecte_le)
VALUES (:'texte', :'identifiant', 'JORF', 'DECRET', 'TEST2600002D', :'titre', current_date, 'e2e', now());

INSERT INTO fiche_reglementaire (id, texte_id, espace_id, resume_origine, date_effet_ia, cree_le, modifie_le)
VALUES (:'fiche', :'texte', :'espace', 'AUCUN', current_date + 60, now(), now());

INSERT INTO fiche_domaine (fiche_id, espace_id, domaine, origine, motif)
VALUES (:'fiche', :'espace', 'paie', 'REGLE', 'e2e');

COMMIT;
