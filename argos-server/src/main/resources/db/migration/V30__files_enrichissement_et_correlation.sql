-- Files d'enrichissement et de corrélation (changement debloquer-file-enrichissement, COL-15, COL-17, COR-14,
-- ADR-0039).
--
-- Enrichissement : un signal abandonné garde sa ligne, datée par abandonne_le, hors des passages et du rattrapage ;
-- seule une nouvelle demande le réactive. L'index partiel suit l'ordre de service : dernière demande d'abord.
ALTER TABLE enrichissement_attente ADD COLUMN abandonne_le timestamptz;
CREATE INDEX enrichissement_attente_ordre ON enrichissement_attente (demande_le DESC, signal_id)
    WHERE abandonne_le IS NULL;

-- Corrélation : l'enregistrement d'un signal y place le signal ; la tâche planifiée impact-correlation corrèle les
-- signaux échus par lots, puis les retire, ou les reporte avec un délai croissant. Table technique d'impact, sans
-- donnée personnelle ni RLS ; argos_technique y reçoit ses droits par les privilèges par défaut (V22). La ligne
-- disparaît avec son signal.
CREATE TABLE correlation_attente (
    signal_id         uuid        PRIMARY KEY REFERENCES signal (id) ON DELETE CASCADE,
    demande_le        timestamptz NOT NULL,
    tentatives        integer     NOT NULL DEFAULT 0 CHECK (tentatives >= 0),
    prochain_essai_le timestamptz NOT NULL,
    derniere_erreur   text        CHECK (char_length(derniere_erreur) <= 1000)
);
CREATE INDEX correlation_attente_echeance ON correlation_attente (prochain_essai_le);
