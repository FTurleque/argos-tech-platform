package io.argos.api;

import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import io.argos.catalog.sujet.CatalogueSujets;
import io.argos.commun.ErreurBase;
import io.argos.signal.web.SourcesDuCatalogue;
import io.quarkus.runtime.StartupEvent;

/**
 * Sources éditoriales des sujets au démarrage (SUJ-12, ADR-0050) : les sources que désignent les sujets publiés deviennent
 * des sources web de portée {@code CATALOGUE}, collectées une fois pour l'instance. Une source qui n'est plus désignée est
 * supprimée avec ses citations. Le module {@code signal} ne dépend pas de {@code catalog} ; ce pont est porté par la couche
 * {@code api}, qui dépend des deux. Une base indisponible ne bloque pas le démarrage : les sources en place sont gardées.
 */
@ApplicationScoped
public class SynchronisationSourcesEditoriales {

    private static final Logger LOG = Logger.getLogger(SynchronisationSourcesEditoriales.class);

    @ConfigProperty(name = "argos.catalogue.sources-editoriales.synchronisation-active", defaultValue = "true")
    boolean active;

    @Inject
    CatalogueSujets catalogue;

    @Inject
    SourcesDuCatalogue sources;

    void auDemarrage(@Observes StartupEvent demarrage) {
        if (active) {
            try {
                synchroniser();
            } catch (ErreurBase panne) {
                LOG.errorf(panne, "synchronisation des sources éditoriales impossible : sources en place gardées");
            }
        }
    }

    /** Aligne les sources de portée {@code CATALOGUE} sur celles que désignent les sujets publiés. */
    public SourcesDuCatalogue.Bilan synchroniser() {
        List<SourcesDuCatalogue.Declaration> declarations = catalogue.sourcesEditoriales().stream()
                .map(designee -> new SourcesDuCatalogue.Declaration(designee.source().identifiant(),
                        designee.source().libelle(), designee.source().adresse(), designee.sujets()))
                .toList();
        return sources.synchroniser(declarations);
    }
}
