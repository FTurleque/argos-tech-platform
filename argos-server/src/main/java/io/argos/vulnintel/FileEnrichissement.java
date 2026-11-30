package io.argos.vulnintel;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * File persistante des signaux à enrichir (table {@code enrichissement_attente}, COL-04, COL-15, COL-17, ADR-0039) :
 * chaque opération est une transaction courte, jamais ouverte pendant un appel à une source secondaire. Seuls les
 * signaux porteurs d'un identifiant CVE y entrent. Un signal abandonné y garde sa ligne, hors des passages et du
 * rattrapage, jusqu'à une nouvelle demande.
 */
@ApplicationScoped
public class FileEnrichissement {

    /** Longueur maximale du motif d'échec enregistré. */
    private static final int MOTIF_MAX = 1000;

    /** Signal en attente d'enrichissement, avec la date de sa dernière demande. */
    public record Attente(UUID signalId, int tentatives, Instant demandeLe) {
    }

    /** Nombre de signaux par état : échus, reportés à plus tard, abandonnés. */
    public record Profondeur(long echus, long reportes, long abandonnes) {
    }

    @Inject
    Jdbc jdbc;

    /**
     * Place en file, échu à {@code maintenant}, un signal porteur d'un identifiant CVE ; sans effet sur un autre signal.
     * Un signal déjà en file devient échu sans perdre ses tentatives et porte la date de cette nouvelle demande ; un
     * signal abandonné est réactivé avec un compteur de tentatives à zéro.
     */
    @Transactional
    public void demander(UUID signalId, Instant maintenant) {
        jdbc.modifier("""
                INSERT INTO enrichissement_attente (signal_id, demande_le, tentatives, prochain_essai_le)
                SELECT ?::uuid, ?::timestamptz, 0, ?::timestamptz
                WHERE EXISTS (SELECT 1 FROM signal_alias a WHERE a.signal_id = ?::uuid AND a.alias LIKE 'CVE-%')
                ON CONFLICT (signal_id) DO UPDATE SET demande_le = excluded.demande_le,
                    tentatives = CASE WHEN enrichissement_attente.abandonne_le IS NULL
                        THEN enrichissement_attente.tentatives ELSE 0 END,
                    prochain_essai_le = CASE WHEN enrichissement_attente.abandonne_le IS NULL
                        THEN least(enrichissement_attente.prochain_essai_le, excluded.prochain_essai_le)
                        ELSE excluded.prochain_essai_le END,
                    abandonne_le = NULL
                """, Jdbc.parametres(signalId, Conversions.utc(maintenant), Conversions.utc(maintenant), signalId));
    }

    /** Signaux échus à {@code maintenant} et non abandonnés, dernière demande d'abord, au plus {@code lot}. */
    @Transactional
    public List<Attente> echus(Instant maintenant, int lot) {
        return jdbc.lister("""
                SELECT signal_id, tentatives, demande_le FROM enrichissement_attente
                WHERE abandonne_le IS NULL AND prochain_essai_le <= ?
                ORDER BY demande_le DESC, signal_id LIMIT ?
                """, Jdbc.parametres(Conversions.utc(maintenant), lot),
                resultat -> new Attente(resultat.getObject(1, UUID.class), resultat.getInt(2), Conversions.instant(resultat, 3)));
    }

    /**
     * Retire de la file le signal dont toutes les sources ont répondu, sauf s'il a été demandé de nouveau depuis sa
     * lecture : il reste alors échu pour le passage suivant.
     */
    @Transactional
    public void terminer(FileEnrichissement.Attente attente) {
        jdbc.modifier("DELETE FROM enrichissement_attente WHERE signal_id = ? AND demande_le = ?",
                Jdbc.parametres(attente.signalId(), Conversions.utc(attente.demandeLe())));
    }

    /** Reporte le signal à {@code prochainEssai}, avec son nombre de tentatives et le motif. */
    @Transactional
    public void reporter(UUID signalId, int tentatives, Instant prochainEssai, String motif) {
        jdbc.modifier("""
                UPDATE enrichissement_attente SET tentatives = ?, prochain_essai_le = ?, derniere_erreur = ?
                WHERE signal_id = ?
                """, Jdbc.parametres(tentatives, Conversions.utc(prochainEssai), Conversions.couper(motif, MOTIF_MAX), signalId));
    }

    /** Reporte à {@code prochainEssai}, sans compter de tentative, un signal dont une requête est différée. */
    @Transactional
    public void differer(UUID signalId, Instant prochainEssai) {
        jdbc.modifier("UPDATE enrichissement_attente SET prochain_essai_le = ? WHERE signal_id = ?",
                Jdbc.parametres(Conversions.utc(prochainEssai), signalId));
    }

    /**
     * Marque le signal abandonné à {@code maintenant}, avec son dernier motif, sauf s'il a été demandé de nouveau depuis
     * sa lecture.
     */
    @Transactional
    public void abandonner(FileEnrichissement.Attente attente, int tentatives, Instant maintenant, String motif) {
        jdbc.modifier("""
                UPDATE enrichissement_attente SET tentatives = ?, abandonne_le = ?, derniere_erreur = ?
                WHERE signal_id = ? AND demande_le = ?
                """, Jdbc.parametres(tentatives, Conversions.utc(maintenant), Conversions.couper(motif, MOTIF_MAX),
                attente.signalId(), Conversions.utc(attente.demandeLe())));
    }

    /** Profondeur de la file à {@code maintenant}, par état. */
    @Transactional
    public Profondeur profondeur(Instant maintenant) {
        return jdbc.unique("""
                SELECT count(*) FILTER (WHERE abandonne_le IS NULL AND prochain_essai_le <= ?),
                       count(*) FILTER (WHERE abandonne_le IS NULL AND prochain_essai_le > ?),
                       count(*) FILTER (WHERE abandonne_le IS NOT NULL)
                FROM enrichissement_attente
                """, Jdbc.parametres(Conversions.utc(maintenant), Conversions.utc(maintenant)),
                resultat -> new Profondeur(resultat.getLong(1), resultat.getLong(2), resultat.getLong(3))).orElseThrow();
    }

    /**
     * Replace en file, au plus {@code limite}, les signaux à identifiant CVE qui n'ont aucun enrichissement et n'ont
     * aucune ligne dans la file (un signal abandonné en a une) ; renvoie leur nombre.
     */
    @Transactional
    public int rattraper(Instant maintenant, int limite) {
        return jdbc.modifier("""
                INSERT INTO enrichissement_attente (signal_id, demande_le, tentatives, prochain_essai_le)
                SELECT DISTINCT a.signal_id, ?::timestamptz, 0, ?::timestamptz FROM signal_alias a
                WHERE a.alias LIKE 'CVE-%'
                  AND NOT EXISTS (SELECT 1 FROM enrichment e WHERE e.signal_id = a.signal_id)
                  AND NOT EXISTS (SELECT 1 FROM enrichissement_attente f WHERE f.signal_id = a.signal_id)
                LIMIT ?
                ON CONFLICT (signal_id) DO NOTHING
                """, Jdbc.parametres(Conversions.utc(maintenant), Conversions.utc(maintenant), limite));
    }
}
