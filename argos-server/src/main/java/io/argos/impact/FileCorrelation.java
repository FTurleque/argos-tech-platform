package io.argos.impact;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * File persistante des signaux à corréler (table {@code correlation_attente}, COR-14, ADR-0039) : chaque opération est
 * une transaction courte. Un signal abandonné quitte la file ; sa prochaine modification l'y replace.
 */
@ApplicationScoped
public class FileCorrelation {

    /** Longueur maximale du motif d'échec enregistré. */
    private static final int MOTIF_MAX = 1000;

    /** Signal en attente de corrélation, avec la date de sa dernière demande. */
    public record Attente(UUID signalId, int tentatives, Instant demandeLe) {
    }

    /** Nombre de signaux par état : échus, reportés à plus tard. */
    public record Profondeur(long echus, long reportes) {
    }

    @Inject
    Jdbc jdbc;

    /**
     * Place le signal en file, échu à {@code maintenant} ; un signal déjà en file devient échu sans perdre ses tentatives
     * et porte la date de cette nouvelle demande.
     */
    @Transactional
    public void demander(UUID signalId, Instant maintenant) {
        jdbc.modifier("""
                INSERT INTO correlation_attente (signal_id, demande_le, tentatives, prochain_essai_le)
                VALUES (?, ?, 0, ?)
                ON CONFLICT (signal_id) DO UPDATE SET demande_le = excluded.demande_le,
                    prochain_essai_le = least(correlation_attente.prochain_essai_le, excluded.prochain_essai_le)
                """, Jdbc.parametres(signalId, Conversions.utc(maintenant), Conversions.utc(maintenant)));
    }

    /** Signaux échus à {@code maintenant}, les plus anciennement échus d'abord, au plus {@code lot}. */
    @Transactional
    public List<Attente> echus(Instant maintenant, int lot) {
        return jdbc.lister("""
                SELECT signal_id, tentatives, demande_le FROM correlation_attente WHERE prochain_essai_le <= ?
                ORDER BY prochain_essai_le, signal_id LIMIT ?
                """, Jdbc.parametres(Conversions.utc(maintenant), lot),
                resultat -> new Attente(resultat.getObject(1, UUID.class), resultat.getInt(2), Conversions.instant(resultat, 3)));
    }

    /**
     * Retire les signaux de la file (corrélés, ou leurs tentatives épuisées), sauf ceux demandés de nouveau depuis leur
     * lecture, qui restent échus pour le passage suivant.
     */
    @Transactional
    public void terminer(List<FileCorrelation.Attente> attentes) {
        jdbc.modifier("""
                DELETE FROM correlation_attente attente USING unnest(?::uuid[], ?::timestamptz[]) AS lue(signal_id, demande_le)
                WHERE attente.signal_id = lue.signal_id AND attente.demande_le = lue.demande_le
                """, Jdbc.parametres(new Jdbc.Tableau("uuid", attentes.stream().map(Attente::signalId).toList()),
                new Jdbc.Tableau("timestamptz", attentes.stream().map(attente -> Conversions.utc(attente.demandeLe())).toList())));
    }

    /** Reporte le signal à {@code prochainEssai}, avec son nombre de tentatives et le motif. */
    @Transactional
    public void reporter(UUID signalId, int tentatives, Instant prochainEssai, String motif) {
        jdbc.modifier("""
                UPDATE correlation_attente SET tentatives = ?, prochain_essai_le = ?, derniere_erreur = ?
                WHERE signal_id = ?
                """, Jdbc.parametres(tentatives, Conversions.utc(prochainEssai), Conversions.couper(motif, MOTIF_MAX), signalId));
    }

    /** Profondeur de la file à {@code maintenant}, par état. */
    @Transactional
    public Profondeur profondeur(Instant maintenant) {
        return jdbc.unique("""
                SELECT count(*) FILTER (WHERE prochain_essai_le <= ?), count(*) FILTER (WHERE prochain_essai_le > ?)
                FROM correlation_attente
                """, Jdbc.parametres(Conversions.utc(maintenant), Conversions.utc(maintenant)),
                resultat -> new Profondeur(resultat.getLong(1), resultat.getLong(2))).orElseThrow();
    }
}
