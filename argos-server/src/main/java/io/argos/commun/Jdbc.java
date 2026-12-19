package io.argos.commun;

import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

/**
 * Utilitaire d'accès JDBC du serveur (ARCH-0053) : le SQL reste explicite, les paramètres positionnels, et une seule
 * traduction de {@link SQLException} en {@link ErreurBase}. Chaque méthode existe en deux formes : sur une connexion
 * déjà obtenue (transaction en cours, contexte RLS déjà appliqué) et sur une connexion prise à la source de données,
 * qui est celle de la transaction JTA en cours s'il y en a une.
 */
@ApplicationScoped
public class Jdbc {

    private static final int LONGUEUR_MAX_SQL_JOURNALISE = 80;

    /** Liaison des paramètres positionnels d'une requête. */
    @FunctionalInterface
    public interface Liaison {
        void lier(PreparedStatement requete) throws SQLException;
    }

    /** Lecture de la ligne courante d'un résultat. */
    @FunctionalInterface
    public interface Lecture<T> {
        T lire(ResultSet resultat) throws SQLException;
    }

    @Inject
    DataSource dataSource;

    /** Liaison d'une requête sans paramètre. */
    public static Liaison sansParametre() {
        return requete -> { };
    }

    /**
     * Tableau SQL à lier par {@link #parametres} : type PostgreSQL de ses éléments ({@code uuid}, {@code text}…) et
     * valeurs dans l'ordre, {@code null} admis.
     */
    public record Tableau(String typeElement, Collection<?> valeurs) {
    }

    /**
     * Liaison des valeurs données, dans l'ordre, à partir du premier paramètre ; un {@link Tableau} est lié comme
     * tableau SQL créé sur la connexion de la requête.
     */
    public static Liaison parametres(Object... valeurs) {
        return requete -> {
            for (int index = 0; index < valeurs.length; index++) {
                lier(requete, index + 1, valeurs[index]);
            }
        };
    }

    private static void lier(PreparedStatement requete, int position, Object valeur) throws SQLException {
        if (valeur instanceof Tableau tableauALier) {
            // Le pilote PostgreSQL lit la valeur à la liaison : le tableau est libéré aussitôt.
            try (TableauSql tableauSql = TableauSql.creer(requete.getConnection(), tableauALier)) {
                requete.setArray(position, tableauSql.valeur());
            }
        } else {
            requete.setObject(position, valeur);
        }
    }

    /** Tableau SQL d'une liaison, libéré à la fermeture. */
    private record TableauSql(Array valeur) implements AutoCloseable {

        static TableauSql creer(Connection connexion, Tableau tableauALier) throws SQLException {
            return new TableauSql(connexion.createArrayOf(tableauALier.typeElement(), tableauALier.valeurs().toArray()));
        }

        @Override
        public void close() throws SQLException {
            valeur.free();
        }
    }

    public <T> List<T> lister(String sql, Liaison liaison, Lecture<T> lecture) {
        try (Connection connexion = dataSource.getConnection()) {
            return lister(connexion, sql, liaison, lecture);
        } catch (SQLException erreur) {
            throw traduire(sql, erreur);
        }
    }

    public static <T> List<T> lister(Connection connexion, String sql, Liaison liaison, Lecture<T> lecture) {
        try (PreparedStatement requete = connexion.prepareStatement(sql)) {
            liaison.lier(requete);
            try (ResultSet resultat = requete.executeQuery()) {
                List<T> lignes = new ArrayList<>();
                while (resultat.next()) {
                    lignes.add(lecture.lire(resultat));
                }
                return lignes;
            }
        } catch (SQLException erreur) {
            throw traduire(sql, erreur);
        }
    }

    public <T> Optional<T> unique(String sql, Liaison liaison, Lecture<T> lecture) {
        try (Connection connexion = dataSource.getConnection()) {
            return unique(connexion, sql, liaison, lecture);
        } catch (SQLException erreur) {
            throw traduire(sql, erreur);
        }
    }

    /** Première ligne du résultat, ou vide s'il n'y en a pas. */
    public static <T> Optional<T> unique(Connection connexion, String sql, Liaison liaison, Lecture<T> lecture) {
        try (PreparedStatement requete = connexion.prepareStatement(sql)) {
            liaison.lier(requete);
            try (ResultSet resultat = requete.executeQuery()) {
                return resultat.next() ? Optional.ofNullable(lecture.lire(resultat)) : Optional.empty();
            }
        } catch (SQLException erreur) {
            throw traduire(sql, erreur);
        }
    }

    public int modifier(String sql, Liaison liaison) {
        try (Connection connexion = dataSource.getConnection()) {
            return modifier(connexion, sql, liaison);
        } catch (SQLException erreur) {
            throw traduire(sql, erreur);
        }
    }

    /** Exécute une écriture et rend le nombre de lignes touchées. */
    public static int modifier(Connection connexion, String sql, Liaison liaison) {
        try (PreparedStatement requete = connexion.prepareStatement(sql)) {
            liaison.lier(requete);
            return requete.executeUpdate();
        } catch (SQLException erreur) {
            throw traduire(sql, erreur);
        }
    }

    /**
     * Exécute une écriture pour chaque ligne, par lot : une seule instruction préparée, la liaison de chaque ligne
     * donnée par {@code liaison}, une seule traduction.
     */
    public static <T> int[] modifierParLot(Connection connexion, String sql, Collection<T> lignes, Function<T, Liaison> liaison) {
        try (PreparedStatement requete = connexion.prepareStatement(sql)) {
            for (T ligne : lignes) {
                liaison.apply(ligne).lier(requete);
                requete.addBatch();
            }
            return requete.executeBatch();
        } catch (SQLException erreur) {
            throw traduire(sql, erreur);
        }
    }

    /**
     * Exécute le travail sur une connexion prise à la source donnée (celle de la transaction JTA en cours s'il y en a
     * une), fermée ensuite ; tout échec SQL devient une {@link ErreurBase} qui porte le message {@code operation}.
     */
    public static <T> T surConnexion(DataSource source, String operation, ContexteBase.Travail<T> travail) {
        try (Connection connexion = source.getConnection()) {
            return travail.executer(connexion);
        } catch (SQLException erreur) {
            throw new ErreurBase(operation, erreur);
        }
    }

    /**
     * Connexion prise à la source donnée, que l'appelant garde au-delà d'un bloc (verrou de session) et rend par
     * {@link #fermer}.
     */
    public static Connection ouvrir(DataSource source, String operation) {
        try {
            return source.getConnection();
        } catch (SQLException erreur) {
            throw new ErreurBase(operation, erreur);
        }
    }

    /** Rend une connexion obtenue par {@link #ouvrir}. */
    public static void fermer(Connection connexion, String operation) {
        try {
            connexion.close();
        } catch (SQLException erreur) {
            throw new ErreurBase(operation, erreur);
        }
    }

    /** Traduction unique d'un échec SQL : le début de la requête nomme l'opération, la cause est conservée. */
    static ErreurBase traduire(String sql, SQLException cause) {
        String debut = sql.lines().map(String::strip).filter(ligne -> !ligne.isEmpty()).collect(Collectors.joining(" "));
        if (debut.length() > LONGUEUR_MAX_SQL_JOURNALISE) {
            debut = debut.substring(0, LONGUEUR_MAX_SQL_JOURNALISE) + "…";
        }
        return new ErreurBase("Accès à la base impossible : " + debut, cause);
    }
}
