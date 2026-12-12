-- Jeu de démonstration des pages « Actualités », « Sources » et « Gérer l’actualité » (captures du guide utilisateur,
-- parcours tests/actualites-themes.spec.ts ; WEB-08, PRF-13) : sources web personnelles d'un compte, rangées dans deux
-- thèmes ou sans thème, et leurs actualités, écrites sous l'utilisateur de connexion, hors RLS, comme les écrit la collecte
-- web. Les adresses sont sous le domaine réservé « .example » (RFC 2606) : aucune ne se résout. La prochaine collecte est
-- fixée à une heure, la fréquence de collecte : la source n'est pas échue pendant le parcours qui vient de la préparer.
-- Idempotent : identifiants fixes, sources et actualités du compte réécrites à chaque préparation. Textes fictifs.
-- Provenance du thème (WEB-11) : automatique pour les deux premières sources, choisi pour les autres sources rangées.
-- Variables : compte (compte propriétaire des sources).
BEGIN;

CREATE TEMP TABLE e2e_proprietaire ON COMMIT DROP AS SELECT CAST(:'compte' AS uuid) AS compte;

DELETE FROM actualite WHERE proprietaire_id = (SELECT compte FROM e2e_proprietaire);
DELETE FROM source_web WHERE proprietaire_id = (SELECT compte FROM e2e_proprietaire);

-- Identifiant fixe d'une source (numéro de 1 à 9) ou d'une actualité (numéro de 11 à 99).
CREATE FUNCTION pg_temp.e2e_identifiant(numero int) RETURNS uuid LANGUAGE sql IMMUTABLE
AS $$ SELECT CAST(format('0e2e0000-0000-4000-8000-0000000007%s', lpad(numero::text, 2, '0')) AS uuid) $$;

-- Sources : numéro, page surveillée (sinon flux), adresse, libellé, thème (ou aucun), dernière erreur (source en erreur).
CREATE TEMP TABLE e2e_sources (numero int, page boolean, adresse text, libelle text, theme text, erreur text)
    ON COMMIT DROP;
INSERT INTO e2e_sources VALUES
  (1, false, 'https://journal-dev.example/flux.xml', 'Journal du développeur', 'Développement', NULL),
  (2, false, 'https://carnet-web.example/atom.xml', 'Carnet du web', 'Développement', NULL),
  (3, false, 'https://bulletin-securite.example/rss', 'Bulletin de sécurité', 'Sécurité', NULL),
  (4, true, 'https://editeur-outils.example/versions', 'Versions de l’éditeur d’outils', 'Sécurité', NULL),
  (5, false, 'https://lettre-equipe.example/flux.xml', 'Lettre de l’équipe', NULL, NULL),
  (6, false, 'https://ancien-blog.example/rss.xml', 'Ancien blog technique', NULL, 'Réponse HTTP 404 : flux introuvable');

INSERT INTO source_web (id, portee, proprietaire_id, type, adresse, libelle, theme, etat, echecs_consecutifs,
                        derniere_erreur, derniere_collecte_le, dernier_succes_le, prochaine_collecte_le, cree_par, cree_le,
                        theme_provenance)
SELECT pg_temp.e2e_identifiant(source.numero), 'PERSONNELLE', (SELECT compte FROM e2e_proprietaire),
       CASE WHEN source.page THEN 'PAGE' ELSE 'FLUX' END,
       source.adresse, source.libelle, source.theme, CASE WHEN source.erreur IS NULL THEN 'ACTIVE' ELSE 'EN_ERREUR' END,
       CASE WHEN source.erreur IS NULL THEN 0 ELSE 3 END, source.erreur,
       now() - interval '10 minutes',
       CASE WHEN source.erreur IS NULL THEN now() - interval '10 minutes' ELSE now() - interval '3 days' END,
       now() + interval '1 hour', (SELECT compte FROM e2e_proprietaire), now() - interval '30 days',
       CASE WHEN source.numero > 2 AND source.theme IS NOT NULL THEN 'CHOISI' ELSE 'AUTOMATIQUE' END
FROM e2e_sources AS source;

-- Actualités : numéro, changement de page (sinon article), titre, lien, âge en heures, extrait, numéros des sources qui
-- la citent. L'actualité 13 est citée par les deux sources du thème « Développement » : la page ne la montre qu'une fois.
CREATE TEMP TABLE e2e_actualites (numero int, changement boolean, titre text, lien text, heures int, texte text,
                                  sources int[]) ON COMMIT DROP;
INSERT INTO e2e_actualites VALUES
  (11, false, 'Quinze ans de compilation incrémentale : bilan d’un chantier',
   'https://journal-dev.example/2026/compilation-incrementale', 3,
   'Retour sur la refonte du cache de compilation et sur ce qu’elle a changé pour les temps de construction.', ARRAY[1]),
  (12, false, 'Tester une interface sans la rendre fragile', 'https://journal-dev.example/2026/tests-interface', 20,
   'Sélectionner par rôle et nom accessible plutôt que par classe : les tests survivent aux changements de style.',
   ARRAY[1]),
  (13, false, 'Les modules ES sont désormais la norme des bibliothèques', 'https://carnet-web.example/modules-es', 8,
   'La plupart des bibliothèques suivies publient leurs versions en modules ES seulement.', ARRAY[1, 2]),
  (14, false, 'Mises en page en grille : retours d’expérience', 'https://carnet-web.example/grilles', 44,
   'Trois équipes racontent le passage de leurs pages en grille et les pièges rencontrés sur mobile.', ARRAY[2]),
  (15, false, 'Bibliothèque de journalisation : correctif de sécurité publié',
   'https://bulletin-securite.example/avis/2026-118', 5,
   'Une version corrective ferme une faille d’injection dans le formatage des messages ; la mise à jour est conseillée.',
   ARRAY[3]),
  (16, false, 'Renouveler ses certificats sans interruption', 'https://bulletin-securite.example/guides/certificats', 30,
   'Une méthode pas à pas pour automatiser le renouvellement et vérifier la chaîne de confiance.', ARRAY[3]),
  (17, true, 'Versions de l’éditeur d’outils : page modifiée', 'https://editeur-outils.example/versions', 12,
   'Nouvelle ligne : version 4.2.1, correctif de sécurité de l’analyseur de configuration.', ARRAY[4]),
  (18, false, 'Compte rendu de la rencontre d’équipe de décembre', 'https://lettre-equipe.example/2026/decembre', 26,
   'Les sujets du trimestre, la feuille de route et les prochaines démonstrations.', ARRAY[5]);

INSERT INTO actualite (id, proprietaire_id, empreinte, type, titre, lien, texte, publie_le, recu_le)
SELECT pg_temp.e2e_identifiant(actualite_e2e.numero), (SELECT compte FROM e2e_proprietaire),
       md5('e2e-actualite-' || actualite_e2e.numero),
       CASE WHEN actualite_e2e.changement THEN 'CHANGEMENT_PAGE' ELSE 'ARTICLE' END,
       actualite_e2e.titre, actualite_e2e.lien, actualite_e2e.texte,
       actualite_e2e.publie_le, actualite_e2e.publie_le + interval '5 minutes'
FROM (SELECT numero, changement, titre, lien, texte, now() - make_interval(hours => heures) AS publie_le
      FROM e2e_actualites) AS actualite_e2e;

INSERT INTO actualite_source (actualite_id, source_id, lien, recu_le)
SELECT recue.id, pg_temp.e2e_identifiant(citante.numero), recue.lien, recue.recu_le
FROM e2e_actualites actualite_e2e
JOIN actualite recue ON recue.id = pg_temp.e2e_identifiant(actualite_e2e.numero)
JOIN LATERAL unnest(actualite_e2e.sources) AS citante(numero) ON true;

COMMIT;
