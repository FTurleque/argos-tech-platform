package io.argos.testsupport;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigProvider;
import org.flywaydb.core.Flyway;

/**
 * Base vide, créée dans l'instance PostgreSQL de test (Dev Services) pour migrer des données depuis un état antérieur,
 * puis supprimée à la fermeture. Créer, migrer et supprimer une base relève de l'administration de l'instance : elle
 * est jointe par le superutilisateur de la base de test, non par le rôle de connexion de l'application (ADR-0035).
 */
public final class BaseJetable implements AutoCloseable {

    private final String urlInstance;
    private final String url;
    private final String nom;
    private final String utilisateur;
    private final String motDePasse;

    private BaseJetable(String prefixe) {
        Config config = ConfigProvider.getConfig();
        urlInstance = config.getValue("quarkus.datasource.jdbc.url", String.class);
        utilisateur = config.getValue("quarkus.datasource.devservices.username", String.class);
        motDePasse = config.getOptionalValue("quarkus.datasource.devservices.password", String.class).orElse("");
        nom = prefixe + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        url = urlInstance.replaceFirst("/[^/?]+(\\?|$)", "/" + nom + "$1");
    }

    /** Crée une base vide dont le nom commence par {@code prefixe} (minuscules, chiffres et « _ »). */
    public static BaseJetable creer(String prefixe) throws SQLException {
        BaseJetable base = new BaseJetable(prefixe);
        base.administrer("CREATE DATABASE " + base.nomCite());
        return base;
    }

    /** Applique les migrations jusqu'à la version {@code cible} comprise. */
    public void migrer(String cible) {
        Flyway.configure().dataSource(url, utilisateur, motDePasse).locations("classpath:db/migration").target(cible)
                .load().migrate();
    }

    public Connection connecter() throws SQLException {
        return DriverManager.getConnection(url, utilisateur, motDePasse);
    }

    /** Instruction, avec ou sans paramètres liés, sur la connexion donnée. */
    public static void executer(Connection connexion, String sql, Object... parametres) throws SQLException {
        try (PreparedStatement requete = ParametresSql.preparer(connexion, sql, parametres)) {
            requete.execute();
        }
    }

    /** Première colonne de la première ligne, en texte. */
    public static String valeur(Connection connexion, String sql, Object... parametres) throws SQLException {
        try (PreparedStatement requete = ParametresSql.preparer(connexion, sql, parametres);
                ResultSet resultat = requete.executeQuery()) {
            resultat.next();
            return resultat.getString(1);
        }
    }

    @Override
    public void close() throws SQLException {
        administrer("DROP DATABASE IF EXISTS " + nomCite() + " WITH (FORCE)");
    }

    /** Le nom est vérifié puis cité : il n'est jamais lu tel quel. */
    private String nomCite() {
        if (!nom.matches("[a-z][a-z0-9_]*")) {
            throw new IllegalArgumentException("nom de base inattendu : " + nom);
        }
        return '"' + nom + '"';
    }

    private void administrer(String sql) throws SQLException {
        try (Connection connexion = DriverManager.getConnection(urlInstance, utilisateur, motDePasse);
                Statement requete = connexion.createStatement()) {
            requete.execute(sql);
        }
    }
}
