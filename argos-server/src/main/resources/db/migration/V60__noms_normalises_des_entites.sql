-- Noms normalisés des copies d'entités (changement OpenSpec filtrer-recherche-entites-en-base ; ENT-21 ; AUD-PER-45 ;
-- ADR-0032). Conception : design.md, D1, D2 et « Persistance et intégrité ». Décision du porteur du 2026-12-15 : filtrer
-- la recherche en base sur un nom normalisé par le serveur, sans extension PostgreSQL ; numéro V60.
--
-- entite.nom_normalise et entite.alias_normalises portent le nom et chaque alias passés par
-- io.argos.catalog.TexteComparable.normaliser (décomposition NFD, marques retirées, minuscules, bords retirés), dans
-- l'ordre des alias. Le module entites les écrit dans l'instruction qui écrit nom ou alias ; la recherche les compare au
-- texte cherché par strpos, sans caractère de motif.
--
-- Colonnes nullables sans défaut : l'ajout ne réécrit pas la table. La normalisation ne se fait pas en SQL sans
-- extension : la tâche entites-reprise-noms (io.argos.entites.RepriseNomsEntites) remplit par lots les copies existantes ;
-- tant qu'une copie n'est pas reprise, la recherche la compare en Java, avec le même résultat (ENT-21-S4). Les deux
-- formes sont nulles ensemble (entite_noms_normalises_ck). Le serveur écrit un alias normalisé par alias ; la base ne
-- l'impose pas, si bien qu'un serveur antérieur gardé sur une base en V60, qui écrit alias seul, reste accepté.
--
-- Index : entite_nom_normalise sert l'ordre de la recherche (nom normalisé puis identifiant, en collation « C »,
-- c'est-à-dire par point de code, comme le tri Java) et sa borne ; entite_nom_a_normaliser ne contient que les copies
-- à reprendre et se vide avec la reprise. Une évolution de la normalisation remet les deux colonnes à NULL par une
-- nouvelle migration, pour que la reprise les recalcule.
--
-- Aucun droit ni aucune politique ne change : entite reste hors RLS, lue et écrite sous le rôle technique (V43, droits
-- par défaut de V22).
--
-- Retour arrière (arc42 §8.7) : DROP INDEX entite_nom_a_normaliser, entite_nom_normalise ; ALTER TABLE entite DROP
-- CONSTRAINT entite_noms_normalises_ck, DROP COLUMN alias_normalises, DROP COLUMN nom_normalise ; retrait de la ligne V60
-- de flyway_schema_history, sans perte de données sources. Les colonnes gardées sous un serveur antérieur, qui écrit nom
-- et alias sans elles, sont remises à NULL pour les copies modifiées depuis le retour arrière avant de revenir à une
-- version qui les lit : UPDATE entite SET nom_normalise = NULL, alias_normalises = NULL WHERE mis_a_jour_le >= <instant du
-- retour arrière>.
ALTER TABLE entite
    ADD COLUMN nom_normalise text,
    ADD COLUMN alias_normalises text[];

ALTER TABLE entite ADD CONSTRAINT entite_noms_normalises_ck CHECK ((nom_normalise IS NULL) = (alias_normalises IS NULL));

CREATE INDEX entite_nom_normalise ON entite (nom_normalise COLLATE "C", identifiant COLLATE "C");

CREATE INDEX entite_nom_a_normaliser ON entite (identifiant) WHERE nom_normalise IS NULL;
