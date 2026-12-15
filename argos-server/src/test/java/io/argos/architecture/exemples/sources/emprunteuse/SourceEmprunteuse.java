package io.argos.architecture.exemples.sources.emprunteuse;

import io.argos.architecture.exemples.sources.preteuse.DebitPrete;

/**
 * Source factice qui emprunte une classe d'un autre paquet de source, contre laquelle {@code PaquetsDeSourceIndependantsTest}
 * vérifie que sa règle la refuse. Jamais exécutée.
 */
public final class SourceEmprunteuse {

    private SourceEmprunteuse() {
    }

    public static boolean appeler() {
        return DebitPrete.prendre();
    }
}
