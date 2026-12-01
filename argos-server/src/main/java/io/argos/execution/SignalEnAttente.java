package io.argos.execution;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.UUID;

import io.argos.commun.Conversions;

/** Signal lu dans une file persistante de traitement différé, avec la date de sa dernière demande. */
public record SignalEnAttente(UUID signalId, int tentatives, Instant demandeLe) {

    /** Lit la ligne courante, dont les colonnes sont dans l'ordre : signal, tentatives, date de la demande. */
    public static SignalEnAttente lire(ResultSet resultat) throws SQLException {
        return new SignalEnAttente(resultat.getObject(1, UUID.class), resultat.getInt(2), Conversions.instant(resultat, 3));
    }
}
