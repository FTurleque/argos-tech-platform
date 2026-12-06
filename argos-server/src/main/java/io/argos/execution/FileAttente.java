package io.argos.execution;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;

import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Opérations communes aux files persistantes de signaux ({@code enrichissement_attente}, {@code correlation_attente}) :
 * report et abandon gardés par la date de demande, et décompte par état. Chaque file est un bean
 * {@code @ApplicationScoped} du module propriétaire de sa table, qui étend cette classe et lui donne les instructions
 * nommant la table ({@code UPDATE <table> } suivi de {@link #REPORTER} ou de {@link #MARQUER_ABANDON},
 * {@code SELECT } suivi de {@link #DECOMPTE_PAR_ETAT} et de la table lue), si bien que la table reste visible du
 * contrôle de propriété des tables.
 */
public abstract class FileAttente {

    /** Longueur maximale du motif d'échec enregistré. */
    private static final int MOTIF_MAX = 1000;

    /** Fin d'une mise à jour qui reporte le signal, sauf s'il a été demandé de nouveau depuis sa lecture. */
    protected static final String REPORTER = """
            SET tentatives = ?, prochain_essai_le = ?, derniere_erreur = ? WHERE signal_id = ? AND demande_le = ?
            """;

    /** Fin d'une mise à jour qui marque le signal abandonné, sauf s'il a été demandé de nouveau depuis sa lecture. */
    protected static final String MARQUER_ABANDON = """
            SET tentatives = ?, abandonne_le = ?, derniere_erreur = ? WHERE signal_id = ? AND demande_le = ?
            """;

    /** Colonnes d'un décompte des lignes par état : échues, reportées, abandonnées. */
    protected static final String DECOMPTE_PAR_ETAT = """
            count(*) FILTER (WHERE abandonne_le IS NULL AND prochain_essai_le <= ?),
            count(*) FILTER (WHERE abandonne_le IS NULL AND prochain_essai_le > ?),
            count(*) FILTER (WHERE abandonne_le IS NOT NULL)
            """;

    /** Nombre de signaux par état : échus, reportés à plus tard, abandonnés. */
    public record Profondeur(long echus, long reportes, long abandonnes) {

        private static Profondeur lire(ResultSet resultat) throws SQLException {
            return new Profondeur(resultat.getLong(1), resultat.getLong(2), resultat.getLong(3));
        }
    }

    @Inject
    protected Jdbc jdbc;

    private final String report;
    private final String abandon;
    private final String decompte;

    /**
     * @param report {@code UPDATE <table> } suivi de {@link #REPORTER}, constante du module propriétaire
     * @param abandon {@code UPDATE <table> } suivi de {@link #MARQUER_ABANDON}, constante du module propriétaire
     * @param decompte {@code SELECT } suivi de {@link #DECOMPTE_PAR_ETAT} et de la table, constante du module
     *            propriétaire
     */
    protected FileAttente(String report, String abandon, String decompte) {
        this.report = report;
        this.abandon = abandon;
        this.decompte = decompte;
    }

    /**
     * Reporte le signal à {@code prochainEssai}, avec son nombre de tentatives et le motif, sauf s'il a été demandé de
     * nouveau depuis sa lecture : il reste alors échu pour le passage suivant.
     */
    @Transactional
    public void reporter(SignalEnAttente attente, int tentatives, Instant prochainEssai, String motif) {
        jdbc.modifier(report, marquage(attente, tentatives, prochainEssai, motif));
    }

    /**
     * Marque le signal abandonné à {@code maintenant}, avec son nombre de tentatives et son dernier motif, sauf s'il a
     * été demandé de nouveau depuis sa lecture ; renvoie vrai si le signal est marqué.
     */
    @Transactional
    public boolean abandonner(SignalEnAttente attente, int tentatives, Instant maintenant, String motif) {
        return jdbc.modifier(abandon, marquage(attente, tentatives, maintenant, motif)) == 1;
    }

    /** Profondeur de la file à {@code maintenant}, par état. */
    @Transactional
    public Profondeur profondeur(Instant maintenant) {
        return jdbc.unique(decompte, Jdbc.parametres(Conversions.utc(maintenant), Conversions.utc(maintenant)),
                Profondeur::lire).orElseThrow();
    }

    /**
     * Paramètres de {@link #REPORTER} et de {@link #MARQUER_ABANDON} : tentatives, date (prochain essai ou abandon),
     * motif coupé, signal et date de sa demande lue.
     */
    private static Jdbc.Liaison marquage(SignalEnAttente attente, int tentatives, Instant date, String motif) {
        return Jdbc.parametres(tentatives, Conversions.utc(date), Conversions.couper(motif, MOTIF_MAX),
                attente.signalId(), Conversions.utc(attente.demandeLe()));
    }
}
