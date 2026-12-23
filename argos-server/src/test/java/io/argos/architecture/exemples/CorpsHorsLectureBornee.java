package io.argos.architecture.exemples;

import java.net.http.HttpResponse;

/**
 * Corps d'une réponse reçu en entier par {@code java.net.http}, sans taille ni échéance, contre lequel
 * {@code LectureSousEcheanceTest} vérifie que sa règle le refuse. Jamais exécuté.
 */
public final class CorpsHorsLectureBornee {

    private CorpsHorsLectureBornee() {
    }

    public static HttpResponse.BodyHandler<String> gestionnaire() {
        return HttpResponse.BodyHandlers.ofString();
    }
}
