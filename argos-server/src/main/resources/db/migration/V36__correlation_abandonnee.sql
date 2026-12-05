-- Corrélation abandonnée (changement garantir-correlation-signaux, COR-16, AUD-QUA-31).
--
-- Un signal dont la corrélation épuise ses tentatives garde sa ligne, datée par abandonne_le, hors des passages de la
-- tâche impact-correlation ; seule une nouvelle demande le réactive, tentatives remises à zéro. L'index d'échéance ne
-- porte que les lignes non abandonnées, seules lues par les passages. Colonne nulle par défaut : ajout sans réécriture
-- de la table ; aucune donnée transformée.
ALTER TABLE correlation_attente ADD COLUMN abandonne_le timestamptz;
DROP INDEX correlation_attente_echeance;
CREATE INDEX correlation_attente_echeance ON correlation_attente (prochain_essai_le) WHERE abandonne_le IS NULL;
