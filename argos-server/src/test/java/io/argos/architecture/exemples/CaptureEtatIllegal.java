package io.argos.architecture.exemples;

/** Exemple de violation : une frontière qui reconnaît la panne à {@link IllegalStateException}. */
public class CaptureEtatIllegal {

    public boolean directe(Runnable unite) {
        try {
            unite.run();
            return true;
        } catch (IllegalStateException erreur) {
            return false;
        }
    }

    public Runnable dansUneLambda(Runnable unite) {
        return () -> {
            try {
                unite.run();
            } catch (UnsupportedOperationException | IllegalStateException erreur) {
                Thread.currentThread().interrupt();
            }
        };
    }
}
