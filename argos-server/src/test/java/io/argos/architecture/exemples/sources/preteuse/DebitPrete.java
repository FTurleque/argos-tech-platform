package io.argos.architecture.exemples.sources.preteuse;

/**
 * Classe d'un paquet de source factice, empruntée par un autre paquet de source factice
 * ({@link io.argos.architecture.exemples.sources.emprunteuse.SourceEmprunteuse}) : {@code PaquetsDeSourceIndependantsTest}
 * vérifie que sa règle refuse cet emprunt. Jamais exécutée.
 */
public final class DebitPrete {

    private DebitPrete() {
    }

    public static boolean prendre() {
        return true;
    }
}
