package io.argos.audit;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.commun.Conversions;
import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;

/**
 * Journal des appels et des refus de la passerelle IA (IAG-01, changement {@code encadrer-appels-ia}).
 *
 * <p>Chaque entrée enregistre la tâche, la version du prompt, le fournisseur et le modèle, l'espace
 * imputé, l'issue, les jetons, le coût, l'empreinte des entrées, le nombre de données personnelles
 * masquées et la durée. Ni les entrées ni la sortie du modèle ne sont recopiées (décision D2).
 * L'écriture se fait dans sa propre transaction, sous l'utilisateur de connexion : le rôle applicatif
 * {@code argos_app} n'a aucun droit sur la table (migration V13).
 */
@ApplicationScoped
public class JournalAppelsIa {

    /** Appel ou refus à journaliser. {@code issue} : valeur admise par la contrainte de la table. */
    public record Entree(String tache, int versionPrompt, String fournisseur, String modele, UUID espaceId,
            String issue, int jetonsEntree, int jetonsSortie, BigDecimal coutEur, String empreinteEntrees,
            int donneesMasquees, long dureeMs) {
    }

    private static final Logger LOG = Logger.getLogger(JournalAppelsIa.class);
    private static final int LONGUEUR_MAX = 100;
    private static final int LONGUEUR_MAX_MODELE = 200;

    @Inject
    DataSource dataSource;

    public void enregistrer(Entree entree) {
        try {
            Jdbc.surConnexion(dataSource, "écriture du journal IA impossible", connexion -> Jdbc.modifier(connexion, """
                    INSERT INTO ia_appel (tache, version_prompt, fournisseur, modele, espace_id, issue, jetons_entree,
                                          jetons_sortie, cout_eur, empreinte_entrees, donnees_masquees, duree_ms)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, Jdbc.parametres(borne(entree.tache(), LONGUEUR_MAX), entree.versionPrompt(),
                    borne(entree.fournisseur(), 32), borne(entree.modele(), LONGUEUR_MAX_MODELE), entree.espaceId(), entree.issue(),
                    Math.max(entree.jetonsEntree(), 0), Math.max(entree.jetonsSortie(), 0),
                    entree.coutEur() == null ? BigDecimal.ZERO : entree.coutEur(), entree.empreinteEntrees(),
                    Math.max(entree.donneesMasquees(), 0), (int) Math.min(Math.max(entree.dureeMs(), 0), Integer.MAX_VALUE))));
        } catch (ErreurBase erreur) {
            // La demande a déjà été traitée ; l'échec de sa trace reste visible dans les journaux.
            LOG.errorf(erreur, "Appel IA non journalisé : %s v%d %s", entree.tache(), entree.versionPrompt(), entree.issue());
        }
    }

    private static String borne(String valeur, int max) {
        return Conversions.couper(Objects.toString(valeur, ""), max);
    }
}
