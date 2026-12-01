package io.argos.architecture.exemples;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/** Exemple de violation : un module qui prépare lui-même une instruction SQL. */
public class PreparationDirecte {

    public void instruction(Connection connexion) throws SQLException {
        try (PreparedStatement requete = connexion.prepareStatement("SELECT 1")) {
            requete.execute();
        }
    }

    public void appel(Connection connexion) throws SQLException {
        try (CallableStatement requete = connexion.prepareCall("{call essai()}")) {
            requete.execute();
        }
    }
}
