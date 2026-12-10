package io.argos.catalog.media;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import io.argos.catalog.ErreursFiches;
import io.argos.commun.Conversions;

/**
 * Contrôles du catalogue de médias (ENT-08-S1, SUJ-09).
 *
 * <p>Chaque erreur nomme le fichier de la fiche ({@code catalog/medias/<identifiant>.json}) et le champ fautif. Le
 * contrôle porte sur l'ensemble du catalogue : unicité des identifiants, flux obligatoire, adresses lisibles, et rejeu des
 * exemples de chaque règle de sélection.
 */
public final class ValidateurMedias {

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
            .map(FamilleMedia::valeur).collect(Collectors.joining(", "));

    private ValidateurMedias() {
    }

    /**
     * Erreurs du catalogue ; liste vide s'il est valide.
     *
     * @param fiches fiches déclarées, dans l'ordre de la configuration
     */
    public static List<String> erreurs(List<FicheMedia> fiches) {
        return ErreursFiches.controler(CatalogueMedias.DOSSIER, FicheMedia.FORMAT_COURANT, fiches, "média déclaré deux fois",
                ValidateurMedias::erreursPropres);
    }

    /** Contrôles propres à une fiche de média : famille et adresses, puis règle de sélection. */
    private static void erreursPropres(ErreursFiches erreurs, FicheMedia fiche) {
        erreursFamilleEtAdresses(erreurs, fiche);
        if (fiche.regleSelection() != null) {
            erreursRegle(erreurs, fiche, fiche.regleSelection());
        }
    }

    /** Famille, flux et conditions d'utilisation ; l'en-tête commun est contrôlé par {@link ErreursFiches#controler}. */
    private static void erreursFamilleEtAdresses(ErreursFiches erreurs, FicheMedia fiche) {
        if (fiche.famille() == null) {
            erreurs.ajouter(fiche, "famille", "absent (attendu : " + FAMILLES + ")");
        }
        erreurAdresse(erreurs, fiche, "flux", fiche.flux());
        erreurAdresse(erreurs, fiche, "conditions", fiche.conditions());
    }

    /** Adresse http ou https absolue, sans identifiants, de {@value #LONGUEUR_ADRESSE_MAX} caractères au plus. */
    private static void erreurAdresse(ErreursFiches erreurs, FicheMedia fiche, String champ, String adresse) {
        if (ErreursFiches.estVide(adresse)) {
            erreurs.ajouter(fiche, champ, "absent");
        } else if (!adresseLisible(adresse)) {
            erreurs.ajouter(fiche, champ, "adresse mal formée : " + Conversions.couper(adresse, LONGUEUR_CITEE_MAX));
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
    private static void erreursRegle(ErreursFiches erreurs, FicheMedia fiche, RegleMedia regle) {
        boolean lisible = !regle.termesInclus().isEmpty();
        if (!lisible) {
            erreurs.ajouter(fiche, CHAMP_REGLE + ".termesInclus", "aucun terme à inclure");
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
    private static boolean exemplesLisibles(ErreursFiches erreurs, FicheMedia fiche, String champ, List<String> exemples) {
        boolean lisibles = true;
        if (exemples.size() < EXEMPLES_MINIMUM) {
            erreurs.ajouter(fiche, champ, "au moins " + EXEMPLES_MINIMUM + " exemples attendus, " + exemples.size()
                    + " déclarés");
            lisibles = false;
        }
        if (exemples.stream().anyMatch(ErreursFiches::estVide)) {
            erreurs.ajouter(fiche, champ, "exemple sans titre");
            lisibles = false;
        }
        return lisibles;
    }

    /** Un exemple pertinent doit être retenu, un exemple hors sujet doit être écarté (SUJ-09-S2, S5). */
    private static void rejouer(ErreursFiches erreurs, FicheMedia fiche, RegleMedia regle) {
        for (String titre : regle.exemplesPertinents()) {
            if (!regle.retient(titre)) {
                erreurs.ajouter(fiche, CHAMP_REGLE + ".exemplesPertinents", "l'exemple « " + titre
                        + " » est écarté par la règle");
            }
        }
        for (String titre : regle.exemplesHorsSujet()) {
            if (regle.retient(titre)) {
                erreurs.ajouter(fiche, CHAMP_REGLE + ".exemplesHorsSujet", "l'exemple « " + titre
                        + " » est retenu par la règle");
            }
        }
    }

    private static void exigerTextes(ErreursFiches erreurs, FicheMedia fiche, String champ, List<String> valeurs) {
        if (valeurs.stream().anyMatch(ErreursFiches::estVide)) {
            erreurs.ajouter(fiche, champ, "valeur vide");
        }
    }
}
