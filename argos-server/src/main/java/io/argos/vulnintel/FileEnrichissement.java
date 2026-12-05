package io.argos.vulnintel;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;
import io.argos.execution.SignalEnAttente;
import io.argos.signal.SignalQueries;

/**
 * File persistante des signaux à enrichir (table {@code enrichissement_attente}, COL-04, COL-15, COL-17, ADR-0039) :
 * chaque opération est une transaction courte, jamais ouverte pendant un appel à une source secondaire. Seuls les
 * signaux porteurs d'un identifiant CVE y entrent. Un signal abandonné y garde sa ligne, hors des passages et du
 * rattrapage, jusqu'à une nouvelle demande. Un report, un report sans tentative ou un abandon ne s'applique pas à un
 * signal demandé de nouveau depuis sa lecture.
 */
@ApplicationScoped
public class FileEnrichissement {

    /** Longueur maximale du motif d'échec enregistré. */
    private static final int MOTIF_MAX = 1000;

    /** Signaux à alias CVE lus par page du rattrapage. */
    static final int PAGE_CANDIDATS = 1000;

    /** Borne inférieure du parcours des identifiants de signaux. */
    private static final UUID AVANT_TOUT_SIGNAL = new UUID(0L, 0L);

    /** Nombre de signaux par état : échus, reportés à plus tard, abandonnés. */
    public record Profondeur(long echus, long reportes, long abandonnes) {
    }

    @Inject
    Jdbc jdbc;

    @Inject
    SignalQueries signaux;

    /**
     * Place en file, échu à {@code maintenant}, un signal porteur d'un identifiant CVE ; sans effet sur un autre signal.
     * Un signal déjà en file devient échu sans perdre ses tentatives et porte la date de cette nouvelle demande ; un
     * signal abandonné est réactivé avec un compteur de tentatives à zéro.
     */
    @Transactional
    public void demander(UUID signalId, Instant maintenant) {
        if (!signaux.porteAliasCve(signalId)) {
            return;
        }
        jdbc.modifier("""
                INSERT INTO enrichissement_attente (signal_id, demande_le, tentatives, prochain_essai_le)
                VALUES (?, ?, 0, ?)
                ON CONFLICT (signal_id) DO UPDATE SET demande_le = excluded.demande_le,
                    tentatives = CASE WHEN enrichissement_attente.abandonne_le IS NULL
                        THEN enrichissement_attente.tentatives ELSE 0 END,
                    prochain_essai_le = CASE WHEN enrichissement_attente.abandonne_le IS NULL
                        THEN least(enrichissement_attente.prochain_essai_le, excluded.prochain_essai_le)
                        ELSE excluded.prochain_essai_le END,
                    abandonne_le = NULL
                """, Jdbc.parametres(signalId, Conversions.utc(maintenant), Conversions.utc(maintenant)));
    }

    /** Signaux échus à {@code maintenant} et non abandonnés, dernière demande d'abord, au plus {@code lot}. */
    @Transactional
    public List<SignalEnAttente> echus(Instant maintenant, int lot) {
        return jdbc.lister("""
                SELECT signal_id, tentatives, demande_le FROM enrichissement_attente
                WHERE abandonne_le IS NULL AND prochain_essai_le <= ?
                ORDER BY demande_le DESC, signal_id LIMIT ?
                """, Jdbc.parametres(Conversions.utc(maintenant), lot),
                SignalEnAttente::lire);
    }

    /**
     * Retire de la file le signal dont toutes les sources ont répondu, sauf s'il a été demandé de nouveau depuis sa
     * lecture : il reste alors échu pour le passage suivant.
     */
    @Transactional
    public void terminer(SignalEnAttente attente) {
        jdbc.modifier("DELETE FROM enrichissement_attente WHERE signal_id = ? AND demande_le = ?",
                Jdbc.parametres(attente.signalId(), Conversions.utc(attente.demandeLe())));
    }

    /**
     * Reporte le signal à {@code prochainEssai}, avec son nombre de tentatives et le motif, sauf s'il a été demandé de
     * nouveau depuis sa lecture : il reste alors échu pour le passage suivant.
     */
    @Transactional
    public void reporter(SignalEnAttente attente, int tentatives, Instant prochainEssai, String motif) {
        jdbc.modifier("""
                UPDATE enrichissement_attente SET tentatives = ?, prochain_essai_le = ?, derniere_erreur = ?
                WHERE signal_id = ? AND demande_le = ?
                """, Jdbc.parametres(tentatives, Conversions.utc(prochainEssai), Conversions.couper(motif, MOTIF_MAX),
                attente.signalId(), Conversions.utc(attente.demandeLe())));
    }

    /**
     * Reporte à {@code prochainEssai}, sans compter de tentative, un signal dont une requête est différée, sauf s'il a été
     * demandé de nouveau depuis sa lecture : il reste alors échu pour le passage suivant.
     */
    @Transactional
    public void differer(SignalEnAttente attente, Instant prochainEssai) {
        jdbc.modifier("UPDATE enrichissement_attente SET prochain_essai_le = ? WHERE signal_id = ? AND demande_le = ?",
                Jdbc.parametres(Conversions.utc(prochainEssai), attente.signalId(), Conversions.utc(attente.demandeLe())));
    }

    /**
     * Marque le signal abandonné à {@code maintenant}, avec son dernier motif, sauf s'il a été demandé de nouveau depuis
     * sa lecture ; renvoie vrai si le signal est marqué.
     */
    @Transactional
    public boolean abandonner(SignalEnAttente attente, int tentatives, Instant maintenant, String motif) {
        return jdbc.modifier("""
                UPDATE enrichissement_attente SET tentatives = ?, abandonne_le = ?, derniere_erreur = ?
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
                FROM enrichissement_attente
                """, Jdbc.parametres(Conversions.utc(maintenant), Conversions.utc(maintenant)),
                resultat -> new Profondeur(resultat.getLong(1), resultat.getLong(2), resultat.getLong(3))).orElseThrow();
    }

    /**
     * Replace en file, au plus {@code limite}, les signaux à identifiant CVE qui n'ont aucun enrichissement et n'ont
     * aucune ligne dans la file (un signal abandonné en a une) ; renvoie leur nombre. Les signaux à alias CVE sont
     * demandés au module {@code signal} par pages (ADR-0037).
     */
    @Transactional
    public int rattraper(Instant maintenant, int limite) {
        int places = 0;
        UUID dernier = AVANT_TOUT_SIGNAL;
        List<UUID> candidats;
        do {
            candidats = signaux.signauxAvecAliasCve(dernier, PAGE_CANDIDATS);
            if (!candidats.isEmpty()) {
                places += placerSansEnrichissement(candidats, maintenant, limite - places);
                dernier = candidats.get(candidats.size() - 1);
            }
        } while (places < limite && candidats.size() == PAGE_CANDIDATS);
        return places;
    }

    /** Place en file, au plus {@code limite}, les candidats sans enrichissement et hors file ; renvoie leur nombre. */
    private int placerSansEnrichissement(List<UUID> candidats, Instant maintenant, int limite) {
        return jdbc.modifier("""
                INSERT INTO enrichissement_attente (signal_id, demande_le, tentatives, prochain_essai_le)
                SELECT c.signal_id, ?::timestamptz, 0, ?::timestamptz FROM unnest(?::uuid[]) AS c(signal_id)
                WHERE NOT EXISTS (SELECT 1 FROM enrichment e WHERE e.signal_id = c.signal_id)
                  AND NOT EXISTS (SELECT 1 FROM enrichissement_attente f WHERE f.signal_id = c.signal_id)
                LIMIT ?
                ON CONFLICT (signal_id) DO NOTHING
                """, Jdbc.parametres(Conversions.utc(maintenant), Conversions.utc(maintenant),
                        new Jdbc.Tableau("uuid", candidats), limite));
    }
}
