package io.argos.catalog;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.regex.Pattern;

/**
 * Erreurs d'un catalogue de fiches déclarées par identifiant (médias, univers) : chaque erreur nomme le fichier de la fiche
 * ({@code <dossier><identifiant>.json}) et le champ fautif. Porte les contrôles d'en-tête communs à ces catalogues :
 * identifiant unique et bien formé, format de fiche pris en charge et libellé présent ; les autres règles restent au
 * validateur de chaque catalogue.
 */
public final class ErreursFiches {

    /** Identifiant de fiche : minuscules, chiffres et tirets, comme la partie locale d'un identifiant d'entité. */
    private static final Pattern IDENTIFIANT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    /** En-tête d'une fiche, contrôlé pour chaque fiche par {@link #controler}. */
    public interface FicheDeclaree {

        int formatFiche();

        String identifiant();

        String libelle();
    }

    private final String dossier;
    private final int formatCourant;
    private final List<String> erreurs = new ArrayList<>();
    private final Set<String> identifiants = new HashSet<>();

    private ErreursFiches(String dossier, int formatCourant) {
        this.dossier = dossier;
        this.formatCourant = formatCourant;
    }

    /**
     * Erreurs d'un catalogue, dans l'ordre des fiches : pour chacune, l'en-tête commun puis les contrôles propres au
     * catalogue ; liste vide s'il est valide.
     *
     * @param dossier         dossier des fiches, terminé par une barre oblique, par exemple {@code catalog/medias/}
     * @param formatCourant   seul format de fiche pris en charge
     * @param fiches          fiches déclarées, dans l'ordre de la configuration
     * @param doublon         message d'un identifiant déclaré deux fois, par exemple {@code média déclaré deux fois}
     * @param controlesPropres contrôles propres au catalogue, qui relèvent leurs erreurs par {@link #ajouter}
     */
    public static <F extends FicheDeclaree> List<String> controler(String dossier, int formatCourant, List<F> fiches,
            String doublon, BiConsumer<ErreursFiches, F> controlesPropres) {
        ErreursFiches erreurs = new ErreursFiches(dossier, formatCourant);
        for (F fiche : fiches) {
            erreurs.entete(fiche, doublon);
            controlesPropres.accept(erreurs, fiche);
        }
        return List.copyOf(erreurs.erreurs);
    }

    /** Identifiant déjà déclaré par une fiche précédente du catalogue, format, identifiant et libellé de la fiche. */
    private void entete(FicheDeclaree fiche, String doublon) {
        if (fiche.identifiant() != null && !identifiants.add(fiche.identifiant())) {
            ajouter(fiche, "identifiant", doublon);
        }
        if (fiche.formatFiche() != formatCourant) {
            ajouter(fiche, "formatFiche", "format " + fiche.formatFiche() + " non pris en charge (attendu : " + formatCourant
                    + ")");
        }
        if (fiche.identifiant() == null || !IDENTIFIANT.matcher(fiche.identifiant()).matches()) {
            ajouter(fiche, "identifiant", "absent ou mal formé : " + fiche.identifiant());
        }
        if (estVide(fiche.libelle())) {
            ajouter(fiche, "libelle", "absent");
        }
    }

    /** Erreur du champ de cette fiche. */
    public void ajouter(FicheDeclaree fiche, String champ, String message) {
        String identifiant = estVide(fiche.identifiant()) ? "(sans identifiant)" : fiche.identifiant();
        erreurs.add(dossier + identifiant + ".json : champ « " + champ + " » : " + message);
    }

    /** Vrai pour une valeur absente ou faite de blancs. */
    public static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}
