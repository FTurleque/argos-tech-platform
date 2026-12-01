package io.argos.testsupport;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import org.jboss.logmanager.ExtLogRecord;

/** Capture, le temps d'un test, les messages et les piles écrits au journal du serveur. */
public final class JournalCapture implements AutoCloseable {

    private final Logger racine = Logger.getLogger("");
    private final List<String> lignes = new CopyOnWriteArrayList<>();
    private final Handler ecoute = new Handler() {
        @Override
        public void publish(LogRecord trace) {
            String message = trace instanceof ExtLogRecord etendue ? etendue.getFormattedMessage() : trace.getMessage();
            StringBuilder ligne = new StringBuilder(String.valueOf(message));
            for (Throwable cause = trace.getThrown(); cause != null; cause = cause.getCause()) {
                ligne.append('\n').append(cause);
            }
            lignes.add(ligne.toString());
        }

        @Override
        public void flush() {
            // Rien à vider : les traces sont tenues en mémoire.
        }

        @Override
        public void close() {
            // Rien à libérer.
        }
    };

    private JournalCapture() {
        racine.addHandler(ecoute);
    }

    public static JournalCapture demarrer() {
        return new JournalCapture();
    }

    public boolean contient(String fragment) {
        return lignes.stream().anyMatch(ligne -> ligne.contains(fragment));
    }

    /** Toutes les traces capturées. */
    public String texte() {
        return String.join(System.lineSeparator(), lignes);
    }

    @Override
    public void close() {
        racine.removeHandler(ecoute);
    }
}
