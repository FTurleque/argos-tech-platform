package io.argos.catalog.media;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import io.argos.commun.Conversions;

/**
 * Contrôles du catalogue de médias (ENT-08-S1, SUJ-09).
 *
 * <p>Chaque erreur nomme le fichier de la fiche ({@code catalog/medias/<identifiant>.json}) et le champ fautif. Le
 * contrôle porte sur l'ensemble du catalogue : unicité des identifiants, flux obligatoire, adresses lisibles, et rejeu des
 * exemples de chaque règle de sélection.
 */
public final class ValidateurMedias {

    /** Identifiant de média : minuscules, chiffres et tirets, comme la partie locale d'un identifiant d'entité. */
    static final Pattern IDENTIFIANT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    /** Longueur maximale d'une adresse de fiche, celle que les articles et les sources web admettent. */
    private static final int LONGUEUR_ADRESSE_MAX = 2000;

    /** Longueur maximale d'une valeur recopiée dans un message d'erreur. */
    private static final int LONGUEUR_CITEE_MAX = 120;

    /** Nombre minimal d'exemples pertinents, et de hors sujet, d'une règle de sélection. */
    private static final int EXEMPLES_MINIMUM = 2;

    private static final Set<String> SCHEMAS = Set.of("http", "https");

    private static final String CHAMP_REGLE = "regleSelection";

    /** Valeurs admises du champ {@code famille}, telles qu'une fiche les écrit. */
    private static final String FAMILLES = Arrays.stream(FamilleMedia.values())
            .map(famille -> famille.name().toLowerCase(Locale.ROOT)).collect(Collectors.joining(", "));

    private ValidateurMedias() {
    }

    /**
     * Erreurs du catalogue ; liste vide s'il est valide.
     *
     * @param fiches fiches déclarées, dans l'ordre de la configuration
     */
    public static List<String> erreurs(List<FicheMedia> fiches) {
        List<String> erreurs = new ArrayList<>();
        Set<String> identifiants = new HashSet<>();
        for (FicheMedia fiche : fiches) {
            if (fiche.identifiant() != null && !identifiants.add(fiche.identifiant())) {
                ajouter(erreurs, fiche, "identifiant", "média déclaré deux fois");
            }
            erreursEntete(erreurs, fiche);
            if (fiche.regleSelection() != null) {
                erreursRegle(erreurs, fiche, fiche.regleSelection());
            }
        }
        return erreurs;
    }

    /** Format, identifiant, libellé, famille, flux et conditions d'utilisation. */
    private static void erreursEntete(List<String> erreurs, FicheMedia fiche) {
        if (fiche.formatFiche() != FicheMedia.FORMAT_COURANT) {
            ajouter(erreurs, fiche, "formatFiche", "format " + fiche.formatFiche() + " non pris en charge (attendu : "
                    + FicheMedia.FORMAT_COURANT + ")");
        }
        if (fiche.identifiant() == null || !IDENTIFIANT.matcher(fiche.identifiant()).matches()) {
            ajouter(erreurs, fiche, "identifiant", "absent ou mal formé : " + fiche.identifiant());
        }
        if (estVide(fiche.libelle())) {
            ajouter(erreurs, fiche, "libelle", "absent");
        }
        if (fiche.famille() == null) {
            ajouter(erreurs, fiche, "famille", "absent (attendu : " + FAMILLES + ")");
        }
        erreurAdresse(erreurs, fiche, "flux", fiche.flux());
        erreurAdresse(erreurs, fiche, "conditions", fiche.conditions());
    }

    /** Adresse http ou https absolue, sans identifiants, de {@value #LONGUEUR_ADRESSE_MAX} caractères au plus. */
    private static void erreurAdresse(List<String> erreurs, FicheMedia fiche, String champ, String adresse) {
        if (estVide(adresse)) {
            ajouter(erreurs, fiche, champ, "absent");
        } else if (!adresseLisible(adresse)) {
            ajouter(erreurs, fiche, champ, "adresse mal formée : " + Conversions.couper(adresse, LONGUEUR_CITEE_MAX));
        }
    }

    private static boolean adresseLisible(String adresse) {
        if (adresse.length() > LONGUEUR_ADRESSE_MAX) {
            return false;
        }
        try {
            URI uri = new URI(adresse);
            return uri.getScheme() != null && SCHEMAS.contains(uri.getScheme().toLowerCase(Locale.ROOT))
                    && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (URISyntaxException illisible) {
            return false;
        }
    }

    /** Termes à inclure, nombre d'exemples, puis rejeu des exemples. */
    private static void erreursRegle(List<String> erreurs, FicheMedia fiche, RegleMedia regle) {
        boolean lisible = !regle.termesInclus().isEmpty();
        if (!lisible) {
            ajouter(erreurs, fiche, CHAMP_REGLE + ".termesInclus", "aucun terme à inclure");
        }
        exigerTextes(erreurs, fiche, CHAMP_REGLE + ".termesInclus", regle.termesInclus());
        exigerTextes(erreurs, fiche, CHAMP_REGLE + ".termesExclus", regle.termesExclus());
        boolean exemplesLisibles = exemplesLisibles(erreurs, fiche, CHAMP_REGLE + ".exemplesPertinents",
                regle.exemplesPertinents());
        exemplesLisibles &= exemplesLisibles(erreurs, fiche, CHAMP_REGLE + ".exemplesHorsSujet",
                regle.exemplesHorsSujet());
        if (lisible && exemplesLisibles) {
            rejouer(erreurs, fiche, regle);
        }
    }

    /** Exemples assez nombreux, chacun avec un titre ; vrai s'ils peuvent être rejoués. */
    private static boolean exemplesLisibles(List<String> erreurs, FicheMedia fiche, String champ, List<String> exemples) {
        boolean lisibles = true;
        if (exemples.size() < EXEMPLES_MINIMUM) {
            ajouter(erreurs, fiche, champ, "au moins " + EXEMPLES_MINIMUM + " exemples attendus, " + exemples.size()
                    + " déclarés");
            lisibles = false;
        }
        if (exemples.stream().anyMatch(ValidateurMedias::estVide)) {
            ajouter(erreurs, fiche, champ, "exemple sans titre");
            lisibles = false;
        }
        return lisibles;
    }

    /** Un exemple pertinent doit être retenu, un exemple hors sujet doit être écarté (SUJ-09-S2, S5). */
    private static void rejouer(List<String> erreurs, FicheMedia fiche, RegleMedia regle) {
        for (String titre : regle.exemplesPertinents()) {
            if (!regle.retient(titre)) {
                ajouter(erreurs, fiche, CHAMP_REGLE + ".exemplesPertinents", "l'exemple « " + titre
                        + " » est écarté par la règle");
            }
        }
        for (String titre : regle.exemplesHorsSujet()) {
            if (regle.retient(titre)) {
                ajouter(erreurs, fiche, CHAMP_REGLE + ".exemplesHorsSujet", "l'exemple « " + titre
                        + " » est retenu par la règle");
            }
        }
    }

    private static void exigerTextes(List<String> erreurs, FicheMedia fiche, String champ, List<String> valeurs) {
        if (valeurs.stream().anyMatch(ValidateurMedias::estVide)) {
            ajouter(erreurs, fiche, champ, "valeur vide");
        }
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    private static void ajouter(List<String> erreurs, FicheMedia fiche, String champ, String message) {
        String identifiant = estVide(fiche.identifiant()) ? "(sans identifiant)" : fiche.identifiant();
        erreurs.add("catalog/medias/" + identifiant + ".json : champ « " + champ + " » : " + message);
    }
}
