package io.argos.architecture.exemples.transverse;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

/** Exemple refusé par la règle RM-1 : un module transverse qui lit une ligne SQL. */
public record TransverseLisantUneLigne(UUID identifiant) {

    public static TransverseLisantUneLigne lire(ResultSet resultat) throws SQLException {
        return new TransverseLisantUneLigne(resultat.getObject(1, UUID.class));
    }
}
