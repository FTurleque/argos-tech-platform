package io.argos.catalog.univers;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import io.argos.catalog.ErreursFiches;

/**
 * Contrôles du catalogue d'univers (ENT-04-S2).
 *
 * <p>Chaque erreur nomme le fichier de la fiche ({@code catalog/univers/<identifiant>.json}) et le champ fautif. Le
 * contrôle porte sur l'ensemble du catalogue : unicité des identifiants, au moins un membre TMDB par univers, membres
 * d'une source admise, identifiants lisibles et sans doublon.
 */
public final class ValidateurUnivers {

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
        return ErreursFiches.controler(CatalogueUnivers.DOSSIER, FicheUnivers.FORMAT_COURANT, fiches, "univers déclaré deux fois",
                (erreurs, fiche) -> {
                    erreursAlias(erreurs, fiche);
                    erreursMembres(erreurs, fiche);
                });
    }

    /** Alias non vides ; l'en-tête commun est contrôlé par {@link ErreursFiches#controler}. */
    private static void erreursAlias(ErreursFiches erreurs, FicheUnivers fiche) {
        if (fiche.alias().stream().anyMatch(ErreursFiches::estVide)) {
            erreurs.ajouter(fiche, "alias", "valeur vide");
        }
    }

    /** Au moins un membre, chacun d'une source admise, d'un identifiant lisible et d'un libellé, sans doublon. */
    private static void erreursMembres(ErreursFiches erreurs, FicheUnivers fiche) {
        if (fiche.membres().isEmpty()) {
            erreurs.ajouter(fiche, "membres", "au moins un membre (œuvre, collection, série ou société TMDB) attendu");
            return;
        }
        Set<String> vus = new HashSet<>();
        for (int rang = 0; rang < fiche.membres().size(); rang++) {
            FicheUnivers.Membre membre = fiche.membres().get(rang);
            String champ = "membres[" + rang + "]";
            if (membre == null) {
                erreurs.ajouter(fiche, champ, "membre vide");
                continue;
            }
            erreursMembre(erreurs, fiche, champ, membre);
            if (!vus.add(membre.entite())) {
                erreurs.ajouter(fiche, champ, "membre déclaré deux fois : " + membre.entite());
            }
        }
    }

    private static void erreursMembre(ErreursFiches erreurs, FicheUnivers fiche, String champ, FicheUnivers.Membre membre) {
        if (membre.source() == null || !SOURCES_ADMISES.contains(membre.source())) {
            erreurs.ajouter(fiche, champ + ".source", "source absente ou non admise : " + membre.source()
                    + " (admises : " + String.join(", ", SOURCES_ADMISES.stream().sorted().toList()) + ")");
        }
        if (membre.id() == null || !IDENTIFIANT_TMDB.matcher(membre.id()).matches()) {
            erreurs.ajouter(fiche, champ + ".id", "identifiant TMDB absent ou mal formé : " + membre.id());
        }
        if (ErreursFiches.estVide(membre.libelle())) {
            erreurs.ajouter(fiche, champ + ".libelle", "absent");
        }
    }
}
