package io.argos.testsupport;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.sql.DataSource;

/**
 * Source de données dont chaque demande de connexion échoue : simule une base injoignable pour éprouver
 * les chemins d'échec d'un composant instancié hors du conteneur, sans toucher à la base des tests.
 */
public final class DataSourceEnPanne {

    /** État SQL d'une connexion impossible (classe 08, « connection exception »). */
    public static final String ETAT_CONNEXION_IMPOSSIBLE = "08001";

    private DataSourceEnPanne() {
    }

    public static DataSource creer() {
        return (DataSource) Proxy.newProxyInstance(DataSource.class.getClassLoader(), new Class<?>[] {DataSource.class},
                (instance, methode, arguments) -> {
                    if (methode.getName().startsWith("getConnection")) {
                        throw new SQLException("base simulée injoignable", ETAT_CONNEXION_IMPOSSIBLE);
                    }
                    if ("toString".equals(methode.getName())) {
                        return "DataSourceEnPanne";
                    }
                    throw new UnsupportedOperationException(methode.getName());
                });
    }

    /**
     * Source de données dont seule la première demande de connexion échoue, les suivantes étant servies par
     * {@code reelle} : simule une base injoignable le temps d'une unité d'un passage.
     */
    public static DataSource premiereConnexionEnPanne(DataSource reelle) {
        AtomicBoolean enPanne = new AtomicBoolean(true);
        return (DataSource) Proxy.newProxyInstance(DataSource.class.getClassLoader(), new Class<?>[] {DataSource.class},
                (instance, methode, arguments) -> {
                    if (methode.getName().startsWith("getConnection") && enPanne.getAndSet(false)) {
                        throw new SQLException("base simulée injoignable", ETAT_CONNEXION_IMPOSSIBLE);
                    }
                    try {
                        return methode.invoke(reelle, arguments);
                    } catch (InvocationTargetException echec) {
                        throw echec.getCause();
                    }
                });
    }
}
