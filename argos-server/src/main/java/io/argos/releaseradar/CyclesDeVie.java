package io.argos.releaseradar;

import java.sql.Connection;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.argos.commun.Conversions;
import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;
import io.argos.observabilite.ErreursImprevues;

/**
 * Copie locale du calendrier endoflife.date (données publiques, lisibles par tout compte) et fraîcheur
 * de chaque produit suivi. Une synchronisation remplace en bloc les cycles d'un produit ; un échec
 * conserve les cycles déjà connus et passe le produit {@code EN_ERREUR} avec son motif.
 */
@ApplicationScoped
public class CyclesDeVie {

    private static final Logger LOG = Logger.getLogger(CyclesDeVie.class);

    /** Longueur maximale du motif d'un échec de synchronisation. */
    private static final int MOTIF_MAX = 1000;

    /** Fraîcheur d'un produit suivi. */
    public record EtatProduit(String produit, String etat, Instant derniereSynchro, Instant dernierSucces,
            String derniereErreur) {
    }

    @Inject
    DataSource dataSource;

    @Inject
    ClientEndoflife client;

    /**
     * Synchronise chaque produit ; un échec n'interrompt pas les autres. Une erreur imprévue sur un produit est
     * journalisée avec sa cause et le produit passe {@code EN_ERREUR} ; une fois tous les produits traités, la première
     * erreur imprévue est relancée (frontière d'erreur, arc42 §8.5).
     */
    public Map<String, String> synchroniser(Collection<String> produits, Instant maintenant) {
        Map<String, String> etats = new LinkedHashMap<>();
        ErreursImprevues imprevues = new ErreursImprevues();
        for (String produit : produits) {
            try {
                List<ClientEndoflife.Cycle> cycles = client.cycles(produit);
                remplacer(produit, cycles, maintenant);
                etats.put(produit, "A_JOUR");
            } catch (ClientEndoflife.SourceIndisponible erreur) {
                LOG.warnf(erreur, "synchronisation endoflife.date du produit %s en échec : %s", produit, erreur.getMessage());
                echecOuJournaliser(produit, erreur.getMessage(), maintenant);
                etats.put(produit, "EN_ERREUR");
            } catch (ErreurBase erreur) {
                // Panne d'accès aux données : le produit passe en erreur, les autres continuent.
                LOG.errorf(erreur, "synchronisation du produit %s interrompue", produit);
                echecOuJournaliser(produit, "erreur interne de synchronisation", maintenant);
                etats.put(produit, "EN_ERREUR");
            } catch (RuntimeException imprevue) {
                LOG.errorf(imprevue, "synchronisation du produit %s interrompue par une erreur imprévue", produit);
                echecOuJournaliser(produit, "erreur interne de synchronisation", maintenant);
                etats.put(produit, "EN_ERREUR");
                imprevues.retenir(imprevue);
            }
        }
        imprevues.relancer();
        return etats;
    }

    /** Enregistre l'échec ; une panne d'accès aux données est journalisée et n'interrompt pas les autres produits. */
    private void echecOuJournaliser(String produit, String motif, Instant maintenant) {
        try {
            marquerEchec(produit, motif == null ? "motif inconnu" : motif, maintenant);
        } catch (ErreurBase erreur) {
            LOG.errorf(erreur, "échec de synchronisation du produit %s non enregistré", produit);
        }
    }

    /** Fraîcheur des produits demandés, connus d'Argos. */
    public List<EtatProduit> etats(Collection<String> produits) {
        if (produits.isEmpty()) {
            return new ArrayList<>();
        }
        return Jdbc.surConnexion(dataSource, "lecture de la fraîcheur du calendrier impossible", connexion -> Jdbc.lister(connexion,
                """
                SELECT produit, etat, derniere_synchro_le, dernier_succes_le, derniere_erreur FROM cycle_vie_produit
                WHERE produit = ANY (?) ORDER BY produit
                """, Jdbc.parametres(new Jdbc.Tableau("varchar", produits)),
                resultat -> new EtatProduit(resultat.getString(1), resultat.getString(2), Conversions.instant(resultat, 3),
                        Conversions.instant(resultat, 4), resultat.getString(5))));
    }

    private void remplacer(String produit, List<ClientEndoflife.Cycle> cycles, Instant maintenant) {
        QuarkusTransaction.requiringNew().run(() -> Jdbc.surConnexion(dataSource, "enregistrement du calendrier impossible",
                connexion -> remplacer(connexion, produit, cycles, maintenant)));
    }

    private static int[] remplacer(Connection connexion, String produit, List<ClientEndoflife.Cycle> cycles, Instant maintenant) {
        OffsetDateTime horodatage = Conversions.utc(maintenant);
        Jdbc.modifier(connexion, """
                INSERT INTO cycle_vie_produit (produit, etat, derniere_synchro_le, dernier_succes_le)
                VALUES (?, 'A_JOUR', ?, ?)
                ON CONFLICT (produit) DO UPDATE SET etat = 'A_JOUR', derniere_synchro_le = excluded.derniere_synchro_le,
                    dernier_succes_le = excluded.dernier_succes_le, derniere_erreur = NULL
                """, Jdbc.parametres(produit, horodatage, horodatage));
        Jdbc.modifier(connexion, "DELETE FROM cycle_vie WHERE produit = ?", Jdbc.parametres(produit));
        return Jdbc.modifierParLot(connexion, """
                INSERT INTO cycle_vie (produit, cycle, sortie_le, fin_support_le, en_fin_support, derniere_version,
                    derniere_version_le) VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
                """, cycles, cycle -> Jdbc.parametres(produit, cycle.cycle(), cycle.sortie(), cycle.finSupport(),
                cycle.enFinSupport(), cycle.derniereVersion(), cycle.derniereVersionLe()));
    }

    private void marquerEchec(String produit, String motif, Instant maintenant) {
        Jdbc.surConnexion(dataSource, "enregistrement de l'échec de synchronisation impossible", connexion -> Jdbc.modifier(
                connexion, """
                INSERT INTO cycle_vie_produit (produit, etat, derniere_synchro_le, derniere_erreur)
                VALUES (?, 'EN_ERREUR', ?, ?)
                ON CONFLICT (produit) DO UPDATE SET etat = 'EN_ERREUR', derniere_synchro_le = excluded.derniere_synchro_le,
                    derniere_erreur = excluded.derniere_erreur
                """, Jdbc.parametres(produit, Conversions.utc(maintenant), Conversions.couper(motif, MOTIF_MAX))));
    }
}
