-- Jeu de données du parcours « Suivre le marché » (barometres-emploi 4.1 ; EMP-02, EMP-03, EMP-07).
-- Un extrait du référentiel ROME, tel que l'écrit l'import (`ReferentielMetiers`) : le métier M1805 et une appellation.
-- Les colonnes `*_recherche` portent le texte comparable : minuscules, sans accent. Aucune donnée de compte : ces tables
-- n'ont pas de RLS. Idempotent : clés fixes.
BEGIN;

INSERT INTO rome_metier (code_rome, intitule, intitule_recherche, version) VALUES
  ('M1805', 'Études et développement informatique', 'etudes et developpement informatique', 'e2e')
ON CONFLICT (code_rome) DO NOTHING;

INSERT INTO rome_appellation (code_rome, appellation, appellation_recherche, version) VALUES
  ('M1805', 'Développeur informatique', 'developpeur informatique', 'e2e')
ON CONFLICT (code_rome, appellation) DO NOTHING;

COMMIT;
