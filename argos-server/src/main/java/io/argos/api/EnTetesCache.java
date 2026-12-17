package io.argos.api;

import java.util.Optional;
import java.util.Set;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

import io.quarkus.vertx.http.runtime.filters.Filters;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.http.HttpServerResponse;
import io.vertx.ext.web.RoutingContext;

/**
 * Cache des fichiers de l'IHM servie (ACC-26). La page est revalidée à chaque ouverture : gardée après une mise à jour,
 * elle demanderait des fichiers qui n'existent plus. Les fichiers de {@code public/}, sans empreinte dans leur nom, sont
 * revalidés comme elle. Les fichiers de {@code /assets/} portent dans leur nom l'empreinte de leur contenu et se gardent
 * un an ; leur absence, elle, ne se garde pas. L'en-tête est posé à l'écriture de la réponse : il remplace alors celui
 * des ressources statiques de Quarkus, et le statut est connu.
 */
@ApplicationScoped
public class EnTetesCache {

    static final String REVALIDATION = "no-cache";
    static final String UN_AN_SANS_REVALIDATION = "public, max-age=31536000, immutable";

    private static final Set<String> CHEMINS_REVALIDES = Set.of("/", "/index.html", "/theme-initial.js", "/licences-polices.txt");
    private static final String DOSSIER_BUILD = "/assets/";
    private static final int PREMIER_STATUT_REFUS = 400;

    /** Priorité du filtre : avant les ressources statiques. */
    private static final int PRIORITE = 8_000;

    void enregistrer(@Observes Filters filtres) {
        filtres.register(this::poser, PRIORITE);
    }

    private void poser(RoutingContext contexte) {
        politique(contexte.normalizedPath())
                .ifPresent(cache -> contexte.addHeadersEndHandler(entetes -> appliquer(contexte.response(), cache)));
        contexte.next();
    }

    private static Optional<String> politique(String chemin) {
        if (CHEMINS_REVALIDES.contains(chemin)) {
            return Optional.of(REVALIDATION);
        }
        return chemin.startsWith(DOSSIER_BUILD) ? Optional.of(UN_AN_SANS_REVALIDATION) : Optional.empty();
    }

    /** Un refus ou une absence ne reçoit que la revalidation, jamais la conservation d'un an. */
    private static void appliquer(HttpServerResponse reponse, String cache) {
        if (reponse.getStatusCode() < PREMIER_STATUT_REFUS || REVALIDATION.equals(cache)) {
            reponse.putHeader(HttpHeaders.CACHE_CONTROL, cache);
        }
    }
}
