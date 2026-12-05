package io.argos.signal;

/**
 * Texte réduit du texte d'une source d'avis (PRF-11, PRF-11-S4, PRF-11-S7) : le début du texte, lu comme du Markdown
 * CommonMark par {@link TexteSansBalisage}, ramené à du texte brut, suivi de {@link #SUSPENSION} quand seul ce début a
 * été lu. Le texte est une donnée externe non fiable ; le résultat est destiné à un rendu comme texte, jamais comme
 * HTML.
 *
 * <p>Le texte réduit est calculé une fois, à l'enregistrement du signal ({@link SignalRecorder}, colonne
 * {@code signal.summary_reduit}) ; « Ma veille » n'en garde que le début, à la longueur de son extrait. Couper le texte
 * réduit, suspension comprise, donne le même extrait que couper le résultat de l'analyse en signalant un texte lu en
 * partie (INV-4 de {@code fiabiliser-ma-veille}).
 */
public final class TexteSource {

    /** Début du texte d'une source qui est analysé : borne le travail fait pour chaque texte. */
    public static final int ENTREE_MAX = 20_000;

    /** Signe qui termine un texte dont seul le début a été lu, ou dont seul le début est gardé. */
    public static final String SUSPENSION = "…";

    private TexteSource() {
    }

    /**
     * Texte réduit d'un texte Markdown, son HTML compris tel qu'écrit ; vide si la source ne donne aucun texte lisible,
     * sans suspension dans ce cas.
     */
    public static String reduire(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }
        String debutLu = debut(markdown, ENTREE_MAX);
        String reduit = TexteSansBalisage.reduire(debutLu);
        boolean debutSeul = debutLu.length() < markdown.length();
        return debutSeul && !reduit.isEmpty() ? reduit + SUSPENSION : reduit;
    }

    /** Au plus {@code caracteres} premiers caractères du texte, sans jamais séparer un caractère. */
    public static String debut(String texte, int caracteres) {
        return texte.codePointCount(0, texte.length()) <= caracteres
                ? texte
                : texte.substring(0, texte.offsetByCodePoints(0, caracteres));
    }
}
