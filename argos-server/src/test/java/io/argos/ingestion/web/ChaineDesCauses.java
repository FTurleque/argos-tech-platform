package io.argos.ingestion.web;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Messages d'un refus et de toutes ses causes, tels que le journal les écrit. */
final class ChaineDesCauses {

    /** Décision du porteur du 2026-12-03 : 200 caractères de ce que choisit le serveur distant. */
    static final int REPRIS_MAX = 200;

    private ChaineDesCauses() {
    }

    static List<String> messages(Throwable erreur) {
        List<String> messages = new ArrayList<>();
        for (Throwable cause = erreur; cause != null; cause = cause.getCause()) {
            messages.add(String.valueOf(cause.getMessage()));
        }
        return messages;
    }

    /** Aucun message ne reprend plus de {@link #REPRIS_MAX} {@code z} de suite, quelle qu'en soit la casse. */
    static void assertRepriseBornee(Throwable erreur) {
        List<String> messages = messages(erreur);
        String repriseAuDelaDeLaBorne = "z".repeat(REPRIS_MAX + 1);
        assertTrue(messages.stream()
                        .noneMatch(message -> message.toLowerCase(Locale.ROOT).contains(repriseAuDelaDeLaBorne)),
                messages::toString);
    }
}
