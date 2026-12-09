package io.argos.catalog.univers;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Contrôles du catalogue d'univers (ENT-04-S2).
 *
 * <p>Chaque erreur nomme le fichier de la fiche ({@code catalog/univers/<identifiant>.json}) et le champ fautif. Le
 * contrôle porte sur l'ensemble du catalogue : unicité des identifiants, au moins un membre TMDB par univers, membres
 * d'une source admise, identifiants lisibles et sans doublon.
 */
public final class ValidateurUnivers {

    /** Identifiant d'univers : minuscules, chiffres et tirets, comme la partie locale d'un identifiant d'entité. */
    static final Pattern IDENTIFIANT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    /** Identifiant TMDB : entier positif de dix chiffres au plus. */
    private static final Pattern IDENTIFIANT_TMDB = Pattern.compile("[1-9][0-9]{0,9}");

    /** Sources qui définissent un univers : œuvres, collections, séries et sociétés (ENT-04). */
    private static final Set<String> SOURCES_ADMISES = Set.of("tmdb-film", "tmdb-collection", "tmdb-serie", "tmdb-societe");

    private ValidateurUnivers() {
    }

    /**
     * Erreurs du catalogue ; liste vide s'il est valide.
     *
     * @param fiches fiches déclarées, dans l'ordre de la configuration
     */
    public static List<String> erreurs(List<FicheUnivers> fiches) {
        List<String> erreurs = new ArrayList<>();
        Set<String> identifiants = new HashSet<>();
        for (FicheUnivers fiche : fiches) {
            if (fiche.identifiant() != null && !identifiants.add(fiche.identifiant())) {
                ajouter(erreurs, fiche, "identifiant", "univers déclaré deux fois");
            }
            erreursEntete(erreurs, fiche);
            erreursMembres(erreurs, fiche);
        }
        return erreurs;
    }

    private static void erreursEntete(List<String> erreurs, FicheUnivers fiche) {
        if (fiche.formatFiche() != FicheUnivers.FORMAT_COURANT) {
            ajouter(erreurs, fiche, "formatFiche", "format " + fiche.formatFiche() + " non pris en charge (attendu : "
                    + FicheUnivers.FORMAT_COURANT + ")");
        }
        if (fiche.identifiant() == null || !IDENTIFIANT.matcher(fiche.identifiant()).matches()) {
            ajouter(erreurs, fiche, "identifiant", "absent ou mal formé : " + fiche.identifiant());
        }
        if (estVide(fiche.libelle())) {
            ajouter(erreurs, fiche, "libelle", "absent");
        }
        if (fiche.alias().stream().anyMatch(ValidateurUnivers::estVide)) {
            ajouter(erreurs, fiche, "alias", "valeur vide");
        }
    }

    /** Au moins un membre, chacun d'une source admise, d'un identifiant lisible et d'un libellé, sans doublon. */
    private static void erreursMembres(List<String> erreurs, FicheUnivers fiche) {
        if (fiche.membres().isEmpty()) {
            ajouter(erreurs, fiche, "membres", "au moins un membre (œuvre, collection, série ou société TMDB) attendu");
            return;
        }
        Set<String> vus = new HashSet<>();
        for (int rang = 0; rang < fiche.membres().size(); rang++) {
            FicheUnivers.Membre membre = fiche.membres().get(rang);
            String champ = "membres[" + rang + "]";
            if (membre == null) {
                ajouter(erreurs, fiche, champ, "membre vide");
                continue;
            }
            erreursMembre(erreurs, fiche, champ, membre);
            if (!vus.add(membre.entite())) {
                ajouter(erreurs, fiche, champ, "membre déclaré deux fois : " + membre.entite());
            }
        }
    }

    private static void erreursMembre(List<String> erreurs, FicheUnivers fiche, String champ, FicheUnivers.Membre membre) {
        if (membre.source() == null || !SOURCES_ADMISES.contains(membre.source())) {
            ajouter(erreurs, fiche, champ + ".source", "source absente ou non admise : " + membre.source()
                    + " (admises : " + String.join(", ", SOURCES_ADMISES.stream().sorted().toList()) + ")");
        }
        if (membre.id() == null || !IDENTIFIANT_TMDB.matcher(membre.id()).matches()) {
            ajouter(erreurs, fiche, champ + ".id", "identifiant TMDB absent ou mal formé : " + membre.id());
        }
        if (estVide(membre.libelle())) {
            ajouter(erreurs, fiche, champ + ".libelle", "absent");
        }
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }

    private static void ajouter(List<String> erreurs, FicheUnivers fiche, String champ, String message) {
        String identifiant = estVide(fiche.identifiant()) ? "(sans identifiant)" : fiche.identifiant();
        erreurs.add("catalog/univers/" + identifiant + ".json : champ « " + champ + " » : " + message);
    }
}
