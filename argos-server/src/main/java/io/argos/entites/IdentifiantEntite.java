package io.argos.entites;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Identifiant unique d'une entité, {@code <source>:<identifiant>} (ENT-01) : deux homonymes ont deux identifiants. Une
 * source de TMDB désigne ses entités par un entier positif de dix chiffres au plus ; une fiche locale (univers, média)
 * par un nom en minuscules et tirets.
 *
 * @param source source de l'identifiant
 * @param valeur identifiant dans cette source
 */
public record IdentifiantEntite(SourceEntite source, String valeur) {

    private static final int LONGUEUR_MAX_VALEUR = 32;
    /** Identifiant numérique d'une source de TMDB : dix chiffres au plus, que la collecte lit en entier sans débordement. */
    private static final Pattern NUMERIQUE = Pattern.compile("[1-9][0-9]{0,9}");
    private static final Pattern NOM_LOCAL = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    /** Identifiant lu dans un texte ; vide si le texte n'est pas de la forme {@code <source>:<identifiant>} d'une source connue. */
    public static Optional<IdentifiantEntite> analyser(String texte) {
        if (texte == null) {
            return Optional.empty();
        }
        int separateur = texte.indexOf(':');
        if (separateur <= 0) {
            return Optional.empty();
        }
        Optional<SourceEntite> source = SourceEntite.depuis(texte.substring(0, separateur));
        String valeur = texte.substring(separateur + 1);
        if (source.isEmpty() || valeur.length() > LONGUEUR_MAX_VALEUR || !valeurValide(source.get(), valeur)) {
            return Optional.empty();
        }
        return Optional.of(new IdentifiantEntite(source.get(), valeur));
    }

    private static boolean valeurValide(SourceEntite source, String valeur) {
        return (source.locale() ? NOM_LOCAL : NUMERIQUE).matcher(valeur).matches();
    }

    /** Forme écrite {@code <source>:<identifiant>}. */
    public String texte() {
        return source.code() + ":" + valeur;
    }
}
