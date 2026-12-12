package io.argos.signal.web;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import org.jboss.logging.Logger;

import io.argos.commun.ErreurBase;
import io.quarkus.narayana.jta.QuarkusTransactionException;
import io.quarkus.runtime.StartupEvent;

/**
 * Reprise au démarrage des sources web à ranger (WEB-11-S1, WEB-11-S4). Le journal ne porte que des nombres : ni nom, ni
 * adresse, ni thème d'une source. Une base indisponible ne bloque pas le démarrage : les sources restent à ranger et la
 * reprise est rejouée au démarrage suivant.
 */
@ApplicationScoped
public class RepriseDesThemes {

    private static final Logger LOG = Logger.getLogger(RepriseDesThemes.class);

    @Inject
    RangementAutomatique rangement;

    void auDemarrage(@Observes StartupEvent demarrage) {
        try {
            RangementAutomatique.Bilan bilan = rangement.reprendre();
            LOG.infof("rangement automatique des sources : %d rangée(s) par sujet, %d page(s) sans thème, %d flux en attente de"
                    + " leur catégorie", bilan.parSujet(), bilan.sansTheme(), bilan.enAttente());
        } catch (ErreurBase | QuarkusTransactionException panne) {
            LOG.errorf(panne, "rangement automatique des sources impossible : repris au démarrage suivant");
        }
    }
}
