-- Jeu de démonstration des pages « Actualités », « Sources » et « Gérer l’actualité » (captures du guide utilisateur,
-- parcours tests/actualites-themes.spec.ts ; WEB-08, PRF-13) : sources web personnelles d'un compte, rangées dans deux
-- thèmes ou sans thème, et leurs actualités, écrites sous l'utilisateur de connexion, hors RLS, comme les écrit la collecte
-- web. Les adresses sont sous le domaine réservé « .example » (RFC 2606) : aucune ne se résout. La prochaine collecte est
-- fixée à une heure, la fréquence de collecte : la source n'est pas échue pendant le parcours qui vient de la préparer.
-- Idempotent : identifiants fixes, sources et actualités du compte réécrites à chaque préparation. Textes fictifs.
-- Variables : compte (compte propriétaire des sources).
BEGIN;

DELETE FROM actualite WHERE proprietaire_id = :'compte';
DELETE FROM source_web WHERE proprietaire_id = :'compte';

-- Sources : identifiant, type, adresse, libellé, thème (ou aucun), état, dernière erreur.
CREATE TEMP TABLE e2e_sources (id uuid, type text, adresse text, libelle text, theme text, etat text, erreur text)
    ON COMMIT DROP;
INSERT INTO e2e_sources VALUES
  ('0e2e0000-0000-4000-8000-000000000701', 'FLUX', 'https://journal-dev.example/flux.xml',
   'Journal du développeur', 'Développement', 'ACTIVE', NULL),
  ('0e2e0000-0000-4000-8000-000000000702', 'FLUX', 'https://carnet-web.example/atom.xml',
   'Carnet du web', 'Développement', 'ACTIVE', NULL),
  ('0e2e0000-0000-4000-8000-000000000703', 'FLUX', 'https://bulletin-securite.example/rss',
   'Bulletin de sécurité', 'Sécurité', 'ACTIVE', NULL),
  ('0e2e0000-0000-4000-8000-000000000704', 'PAGE', 'https://editeur-outils.example/versions',
   'Versions de l’éditeur d’outils', 'Sécurité', 'ACTIVE', NULL),
  ('0e2e0000-0000-4000-8000-000000000705', 'FLUX', 'https://lettre-equipe.example/flux.xml',
   'Lettre de l’équipe', NULL, 'ACTIVE', NULL),
  ('0e2e0000-0000-4000-8000-000000000706', 'FLUX', 'https://ancien-blog.example/rss.xml',
   'Ancien blog technique', NULL, 'EN_ERREUR', 'Réponse HTTP 404 : flux introuvable');

INSERT INTO source_web (id, portee, proprietaire_id, type, adresse, libelle, theme, etat, echecs_consecutifs,
                        derniere_erreur, derniere_collecte_le, dernier_succes_le, prochaine_collecte_le, cree_par, cree_le)
SELECT id, 'PERSONNELLE', :'compte', type, adresse, libelle, theme, etat,
       CASE WHEN etat = 'EN_ERREUR' THEN 3 ELSE 0 END, erreur,
       now() - interval '10 minutes',
       CASE WHEN etat = 'EN_ERREUR' THEN now() - interval '3 days' ELSE now() - interval '10 minutes' END,
       now() + interval '1 hour', :'compte', now() - interval '30 days'
FROM e2e_sources;

-- Actualités : identifiant, type, titre, chemin du lien, âge en heures, extrait, sources qui la citent.
--   A3 est citée par deux sources du thème « Développement » : la page ne la montre qu'une fois.
CREATE TEMP TABLE e2e_actualites (id uuid, type text, titre text, chemin text, heures int, texte text, sources uuid[])
    ON COMMIT DROP;
INSERT INTO e2e_actualites VALUES
  ('0e2e0000-0000-4000-8000-000000000711', 'ARTICLE', 'Quinze ans de compilation incrémentale : bilan d’un chantier',
   'https://journal-dev.example/2026/compilation-incrementale', 3,
   'Retour sur la refonte du cache de compilation et sur ce qu’elle a changé pour les temps de construction.',
   ARRAY['0e2e0000-0000-4000-8000-000000000701']::uuid[]),
  ('0e2e0000-0000-4000-8000-000000000712', 'ARTICLE', 'Tester une interface sans la rendre fragile',
   'https://journal-dev.example/2026/tests-interface', 20,
   'Sélectionner par rôle et nom accessible plutôt que par classe : les tests survivent aux changements de style.',
   ARRAY['0e2e0000-0000-4000-8000-000000000701']::uuid[]),
  ('0e2e0000-0000-4000-8000-000000000713', 'ARTICLE', 'Les modules ES sont désormais la norme des bibliothèques',
   'https://carnet-web.example/modules-es', 8,
   'La plupart des bibliothèques suivies publient leurs versions en modules ES seulement.',
   ARRAY['0e2e0000-0000-4000-8000-000000000701', '0e2e0000-0000-4000-8000-000000000702']::uuid[]),
  ('0e2e0000-0000-4000-8000-000000000714', 'ARTICLE', 'Mises en page en grille : retours d’expérience',
   'https://carnet-web.example/grilles', 44,
   'Trois équipes racontent le passage de leurs pages en grille et les pièges rencontrés sur mobile.',
   ARRAY['0e2e0000-0000-4000-8000-000000000702']::uuid[]),
  ('0e2e0000-0000-4000-8000-000000000715', 'ARTICLE', 'Bibliothèque de journalisation : correctif de sécurité publié',
   'https://bulletin-securite.example/avis/2026-118', 5,
   'Une version corrective ferme une faille d’injection dans le formatage des messages ; la mise à jour est conseillée.',
   ARRAY['0e2e0000-0000-4000-8000-000000000703']::uuid[]),
  ('0e2e0000-0000-4000-8000-000000000716', 'ARTICLE', 'Renouveler ses certificats sans interruption',
   'https://bulletin-securite.example/guides/certificats', 30,
   'Une méthode pas à pas pour automatiser le renouvellement et vérifier la chaîne de confiance.',
   ARRAY['0e2e0000-0000-4000-8000-000000000703']::uuid[]),
  ('0e2e0000-0000-4000-8000-000000000717', 'CHANGEMENT_PAGE', 'Versions de l’éditeur d’outils : page modifiée',
   'https://editeur-outils.example/versions', 12,
   'Nouvelle ligne : version 4.2.1, correctif de sécurité de l’analyseur de configuration.',
   ARRAY['0e2e0000-0000-4000-8000-000000000704']::uuid[]),
  ('0e2e0000-0000-4000-8000-000000000718', 'ARTICLE', 'Compte rendu de la rencontre d’équipe de décembre',
   'https://lettre-equipe.example/2026/decembre', 26,
   'Les sujets du trimestre, la feuille de route et les prochaines démonstrations.',
   ARRAY['0e2e0000-0000-4000-8000-000000000705']::uuid[]);

INSERT INTO actualite (id, proprietaire_id, empreinte, type, titre, lien, texte, publie_le, recu_le)
SELECT id, :'compte', md5('e2e-actualite-' || id::text), type, titre, chemin, texte,
       now() - make_interval(hours => heures), now() - make_interval(hours => heures) + interval '5 minutes'
FROM e2e_actualites;

INSERT INTO actualite_source (actualite_id, source_id, lien, recu_le)
SELECT a.id, source, a.chemin, now() - make_interval(hours => a.heures) + interval '5 minutes'
FROM e2e_actualites a CROSS JOIN LATERAL unnest(a.sources) AS source;

COMMIT;
