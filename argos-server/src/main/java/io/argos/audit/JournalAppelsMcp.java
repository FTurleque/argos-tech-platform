package io.argos.audit;

import java.util.UUID;

import javax.sql.DataSource;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.commun.ErreurBase;
import io.argos.commun.Jdbc;

/**
 * Journal des appels d'outils MCP (MCP-06, ARCH-0059).
 *
 * <p>Chaque entrée enregistre le compte (ou, à défaut, le sujet OIDC), l'outil, ses paramètres
 * sérialisés en JSON et bornés, la durée et l'issue de l'appel. Le résultat renvoyé à l'assistant
 * n'est jamais recopié. L'écriture se fait dans sa propre transaction, sous l'utilisateur de
 * connexion : le rôle applicatif {@code argos_app} n'a aucun droit sur la table (migration V9).
 */
@ApplicationScoped
public class JournalAppelsMcp {

    /** Issue d'un appel. */
    public enum Issue { SUCCES, PARAMETRES_INVALIDES, INTROUVABLE, REFUS_ACCES, REFUS_LIMITE, ERREUR }

    private static final Logger LOG = Logger.getLogger(JournalAppelsMcp.class);
    private static final int LONGUEUR_MAX_OUTIL = 100;

    @Inject
    DataSource dataSource;

    /**
     * Appel à journaliser. Le sujet OIDC n'est conservé qu'à défaut de compte ; {@code parametresJson} doit être un
     * document JSON valide, déjà borné par l'appelant.
     */
    public record Appel(UUID compteId, String sujetOidc, String outil, String parametresJson, long dureeMs, Issue issue) {
    }

    /** Enregistre un appel ; un échec d'écriture est journalisé sans interrompre l'appelant. */
    public void enregistrer(Appel appel) {
        String outil = appel.outil();
        String outilBorne = outil.length() > LONGUEUR_MAX_OUTIL ? outil.substring(0, LONGUEUR_MAX_OUTIL) : outil;
        String sujetConserve = appel.compteId() == null ? appel.sujetOidc() : null;
        int dureeBornee = (int) Math.min(Math.max(appel.dureeMs(), 0), Integer.MAX_VALUE);
        Issue issue = appel.issue();
        try {
            Jdbc.surConnexion(dataSource, "écriture du journal MCP impossible", connexion -> Jdbc.modifier(connexion, """
                    INSERT INTO mcp_appel (compte_id, sujet_oidc, outil, parametres, duree_ms, issue)
                    VALUES (?, ?, ?, ?::jsonb, ?, ?)
                    """, Jdbc.parametres(appel.compteId(), sujetConserve, outilBorne, appel.parametresJson(), dureeBornee,
                    issue.name())));
        } catch (ErreurBase erreur) {
            // L'appel a déjà été traité ; l'échec de sa trace reste visible dans les journaux.
            LOG.errorf(erreur, "Appel MCP non journalisé : %s %s", outilBorne, issue);
        }
    }
}
