package io.argos.commun.http;

import java.net.http.HttpHeaders;
import java.time.Duration;
import java.util.Optional;

/**
 * Délai demandé par l'en-tête {@code Retry-After} d'une réponse de limitation (429 ou 503) d'une source externe, sous sa
 * forme en secondes. Une valeur négative vaut zéro ; une valeur illisible, dont la forme en date HTTP, n'en donne aucun.
 */
public final class DelaiReessai {

    /** Nom de l'en-tête lu. */
    private static final String EN_TETE = "Retry-After";

    private DelaiReessai() {
    }

    /** Délai lu dans les en-têtes ; vide si l'en-tête est absent ou n'est pas un nombre de secondes. */
    public static Optional<Duration> lire(HttpHeaders entetes) {
        return entetes.firstValue(EN_TETE).flatMap(DelaiReessai::secondes);
    }

    private static Optional<Duration> secondes(String valeur) {
        try {
            return Optional.of(Duration.ofSeconds(Math.max(0, Long.parseLong(valeur.strip()))));
        } catch (NumberFormatException illisible) {
            return Optional.empty();
        }
    }
}
