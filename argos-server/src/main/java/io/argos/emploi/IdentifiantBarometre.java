package io.argos.emploi;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Identifiant d'un baromètre : un métier du ROME et un territoire de France, écrits {@code <code ROME>:<territoire>}, valeur
 * d'un filtre {@code BAROMETRE} (ABO-12). Seule la forme est contrôlée ici ; le référentiel des métiers et le catalogue des
 * territoires disent si le métier et le territoire existent.
 *
 * @param codeRome   code ROME, une lettre majuscule et quatre chiffres
 * @param territoire {@code FR}, {@code REG-<code>} ou {@code DEP-<code>}
 */
public record IdentifiantBarometre(String codeRome, String territoire) {

    /** Séparateur du code ROME et du territoire. */
    public static final String SEPARATEUR = ":";

    private static final String FORME_TERRITOIRE = "FR|REG-[0-9A-Z]{2}|DEP-[0-9A-Z]{2,3}";
    private static final Pattern TERRITOIRE = Pattern.compile(FORME_TERRITOIRE);
    private static final Pattern FORME = Pattern.compile("([A-Z][0-9]{4})" + SEPARATEUR + "(" + FORME_TERRITOIRE + ")");

    /** Identifiant du texte ; vide si la forme n'est pas exactement {@code <code ROME>:<territoire>}. */
    public static Optional<IdentifiantBarometre> analyser(String texte) {
        if (texte == null) {
            return Optional.empty();
        }
        Matcher correspondance = FORME.matcher(texte);
        return correspondance.matches() ? Optional.of(new IdentifiantBarometre(correspondance.group(1), correspondance.group(2)))
                : Optional.empty();
    }

    /** Vrai si le texte a la forme d'un territoire de France d'Argos : {@code FR}, {@code REG-<code>} ou {@code DEP-<code>}. */
    public static boolean territoireBienForme(String texte) {
        return texte != null && TERRITOIRE.matcher(texte).matches();
    }

    /** Écriture de la valeur d'un filtre {@code BAROMETRE}. */
    public String texte() {
        return codeRome + SEPARATEUR + territoire;
    }
}
