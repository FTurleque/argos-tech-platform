package io.argos.impact;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;
import io.argos.execution.SignalEnAttente;

/**
 * File persistante des signaux à corréler (table {@code correlation_attente}, COR-14, COR-16, ADR-0039) : chaque
 * opération est une transaction courte, sauf la demande, qui rejoint la transaction de l'enregistrement du signal. Un
 * signal abandonné y garde sa ligne, hors des passages, jusqu'à une nouvelle demande. Un report ou un abandon ne
 * s'applique pas à un signal demandé de nouveau depuis sa lecture : il reste échu pour le passage suivant.
 */
@ApplicationScoped
public class FileCorrelation {

    /** Longueur maximale du motif d'échec enregistré. */
    private static final int MOTIF_MAX = 1000;

    /** Nombre de signaux par état : échus, reportés à plus tard, abandonnés. */
    public record Profondeur(long echus, long reportes, long abandonnes) {
    }

    @Inject
    Jdbc jdbc;

    /**
     * Place le signal en file, échu à {@code maintenant}, dans la transaction de l'appelant s'il en a une ; un signal
     * déjà en file, en attente ou abandonné, devient échu avec un compteur de tentatives à zéro et porte la date de cette
     * nouvelle demande. Un signal non abandonné déjà échu garde sa place dans l'ordre des échéances.
     */
    @Transactional
    public void demander(UUID signalId, Instant maintenant) {
        jdbc.modifier("""
                INSERT INTO correlation_attente (signal_id, demande_le, tentatives, prochain_essai_le)
                VALUES (?, ?, 0, ?)
                ON CONFLICT (signal_id) DO UPDATE SET demande_le = excluded.demande_le, tentatives = 0,
                    prochain_essai_le = CASE WHEN correlation_attente.abandonne_le IS NULL
                        THEN least(correlation_attente.prochain_essai_le, excluded.prochain_essai_le)
                        ELSE excluded.prochain_essai_le END,
                    abandonne_le = NULL
                """, Jdbc.parametres(signalId, Conversions.utc(maintenant), Conversions.utc(maintenant)));
    }

    /** Signaux échus à {@code maintenant} et non abandonnés, les plus anciennement échus d'abord, au plus {@code lot}. */
    @Transactional
    public List<SignalEnAttente> echus(Instant maintenant, int lot) {
        return jdbc.lister("""
                SELECT signal_id, tentatives, demande_le FROM correlation_attente
                WHERE abandonne_le IS NULL AND prochain_essai_le <= ?
                ORDER BY prochain_essai_le, signal_id LIMIT ?
                """, Jdbc.parametres(Conversions.utc(maintenant), lot),
                SignalEnAttente::lire);
    }

    /** Retire les signaux corrélés de la file, sauf ceux demandés de nouveau depuis leur lecture. */
    @Transactional
    public void terminer(List<SignalEnAttente> attentes) {
        jdbc.modifier("""
                DELETE FROM correlation_attente attente USING unnest(?::uuid[], ?::timestamptz[]) AS lue(signal_id, demande_le)
                WHERE attente.signal_id = lue.signal_id AND attente.demande_le = lue.demande_le
                """, Jdbc.parametres(new Jdbc.Tableau("uuid", attentes.stream().map(SignalEnAttente::signalId).toList()),
                new Jdbc.Tableau("timestamptz", attentes.stream().map(attente -> Conversions.utc(attente.demandeLe())).toList())));
    }

    /**
     * Reporte le signal à {@code prochainEssai}, avec son nombre de tentatives et le motif, sauf s'il a été demandé de
     * nouveau depuis sa lecture.
     */
    @Transactional
    public void reporter(SignalEnAttente attente, int tentatives, Instant prochainEssai, String motif) {
        jdbc.modifier("""
                UPDATE correlation_attente SET tentatives = ?, prochain_essai_le = ?, derniere_erreur = ?
                WHERE signal_id = ? AND demande_le = ?
                """, Jdbc.parametres(tentatives, Conversions.utc(prochainEssai), Conversions.couper(motif, MOTIF_MAX),
                attente.signalId(), Conversions.utc(attente.demandeLe())));
    }

    /**
     * Marque le signal « corrélation abandonnée » à {@code maintenant}, avec son nombre de tentatives et son dernier
     * motif, sauf s'il a été demandé de nouveau depuis sa lecture ; renvoie vrai si le signal est marqué.
     */
    @Transactional
    public boolean abandonner(SignalEnAttente attente, int tentatives, Instant maintenant, String motif) {
        return jdbc.modifier("""
                UPDATE correlation_attente SET tentatives = ?, abandonne_le = ?, derniere_erreur = ?
                WHERE signal_id = ? AND demande_le = ?
                """, Jdbc.parametres(tentatives, Conversions.utc(maintenant), Conversions.couper(motif, MOTIF_MAX),
                attente.signalId(), Conversions.utc(attente.demandeLe()))) == 1;
    }

    /** Profondeur de la file à {@code maintenant}, par état. */
    @Transactional
    public Profondeur profondeur(Instant maintenant) {
        return jdbc.unique("""
                SELECT count(*) FILTER (WHERE abandonne_le IS NULL AND prochain_essai_le <= ?),
                       count(*) FILTER (WHERE abandonne_le IS NULL AND prochain_essai_le > ?),
                       count(*) FILTER (WHERE abandonne_le IS NOT NULL)
                FROM correlation_attente
                """, Jdbc.parametres(Conversions.utc(maintenant), Conversions.utc(maintenant)),
                resultat -> new Profondeur(resultat.getLong(1), resultat.getLong(2), resultat.getLong(3))).orElseThrow();
    }
}
