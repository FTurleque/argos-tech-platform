package io.argos.testsupport;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import org.jboss.logmanager.ExtLogRecord;

/** Capture, le temps d'un test, les messages et les piles écrits au journal du serveur. */
public final class JournalCapture implements AutoCloseable {

    private record Trace(int valeurDuNiveau, String ligne) {
    }

    private final Logger racine = Logger.getLogger("");
    private final List<Trace> traces = new CopyOnWriteArrayList<>();
    private final List<Throwable> erreurs = new CopyOnWriteArrayList<>();
    private final Handler ecoute = new Handler() {
        @Override
        public void publish(LogRecord trace) {
            String message = trace instanceof ExtLogRecord etendue ? etendue.getFormattedMessage() : trace.getMessage();
            StringBuilder ligne = new StringBuilder(String.valueOf(message));
            for (Throwable cause = trace.getThrown(); cause != null; cause = cause.getCause()) {
                ligne.append('\n').append(cause);
            }
            traces.add(new Trace(trace.getLevel().intValue(), ligne.toString()));
            if (trace.getThrown() != null) {
                erreurs.add(trace.getThrown());
            }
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
        return traces.stream().anyMatch(trace -> trace.ligne().contains(fragment));
    }

    /** Vrai si une trace de ce niveau (comparé par sa valeur) contient le fragment. */
    public boolean contient(Level niveau, String fragment) {
        return traces.stream()
                .anyMatch(trace -> trace.valeurDuNiveau() == niveau.intValue() && trace.ligne().contains(fragment));
    }

    /** Erreurs journalisées avec leur pile, dans l'ordre des traces. */
    public List<Throwable> erreurs() {
        return List.copyOf(erreurs);
    }

    /** Toutes les traces capturées. */
    public String texte() {
        return traces.stream().map(Trace::ligne).collect(Collectors.joining(System.lineSeparator()));
    }

    @Override
    public void close() {
        racine.removeHandler(ecoute);
    }
}
