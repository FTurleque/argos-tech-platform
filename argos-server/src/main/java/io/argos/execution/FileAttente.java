package io.argos.execution;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Règles communes aux files persistantes de signaux ({@code enrichissement_attente}, {@code correlation_attente}) :
 * marquage d'un abandon gardé par la date de demande, et décompte par état. Le module propriétaire de chaque table
 * écrit lui-même l'instruction qui la nomme ({@code UPDATE <table> } suivi de {@link #MARQUER_ABANDON},
 * {@code SELECT } suivi de {@link #DECOMPTE_PAR_ETAT}), si bien que la table reste visible du contrôle de propriété des
 * tables.
 */
public final class FileAttente {

    /** Longueur maximale du motif d'échec enregistré. */
    public static final int MOTIF_MAX = 1000;

    /**
     * Fin d'une mise à jour qui marque le signal abandonné, sauf s'il a été demandé de nouveau depuis sa lecture ;
     * paramètres : {@link #abandon(SignalEnAttente, int, Instant, String)}.
     */
    public static final String MARQUER_ABANDON = """
            SET tentatives = ?, abandonne_le = ?, derniere_erreur = ? WHERE signal_id = ? AND demande_le = ?
            """;

    /**
     * Colonnes d'un décompte des lignes par état : échues, reportées, abandonnées ; paramètres :
     * {@link #decompte(Instant)}, lecture : {@link Profondeur#lire(ResultSet)}.
     */
    public static final String DECOMPTE_PAR_ETAT = """
            count(*) FILTER (WHERE abandonne_le IS NULL AND prochain_essai_le <= ?),
            count(*) FILTER (WHERE abandonne_le IS NULL AND prochain_essai_le > ?),
            count(*) FILTER (WHERE abandonne_le IS NOT NULL)
            """;

    /** Nombre de signaux par état : échus, reportés à plus tard, abandonnés. */
    public record Profondeur(long echus, long reportes, long abandonnes) {

        /** Lit la ligne courante d'un décompte {@link #DECOMPTE_PAR_ETAT}. */
        public static Profondeur lire(ResultSet resultat) throws SQLException {
            return new Profondeur(resultat.getLong(1), resultat.getLong(2), resultat.getLong(3));
        }
    }

    private FileAttente() {
    }

    /** Paramètres de {@link #MARQUER_ABANDON} : tentatives, date d'abandon, motif coupé, signal et date de sa demande lue. */
    public static Jdbc.Liaison abandon(SignalEnAttente attente, int tentatives, Instant maintenant, String motif) {
        return Jdbc.parametres(tentatives, Conversions.utc(maintenant), Conversions.couper(motif, MOTIF_MAX),
                attente.signalId(), Conversions.utc(attente.demandeLe()));
    }

    /** Paramètres de {@link #DECOMPTE_PAR_ETAT} à {@code maintenant}. */
    public static Jdbc.Liaison decompte(Instant maintenant) {
        return Jdbc.parametres(Conversions.utc(maintenant), Conversions.utc(maintenant));
    }
}
