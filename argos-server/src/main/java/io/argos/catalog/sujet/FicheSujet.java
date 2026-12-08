package io.argos.catalog.sujet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Fiche d'un sujet suivable : décrit un sujet du catalogue, publié par l'exploitant dans
 * {@code catalog/sujets/<identifiant>.json} (SUJ-01, décision D1).
 *
 * <p>Format version {@value #FORMAT_COURANT}. Une fiche n'accorde aucun droit (ABO-05) ; ses critères sont lus à
 * chaque restitution, une fiche corrigée s'applique donc à tous ses abonnés.
 *
 * @param formatFiche     version du format de fiche, {@value #FORMAT_COURANT} aujourd'hui
 * @param identifiant     identifiant stable du sujet, nom du fichier sans extension (INV-1)
 * @param libelle         nom affiché
 * @param description     description d'une phrase affichée sur la vignette
 * @param categorie       catégorie du catalogue, par exemple {@code developpement}
 * @param profil          profil de veille qui restitue le sujet, publié au catalogue des profils
 * @param icone           nom d'une icône de {@link IconesSujets}
 * @param motsCles        mots-clés de la recherche (facultatif)
 * @param criteres        critères dépliés à la restitution
 * @param regleSelection  règle de sélection des publications d'une source partagée (facultative sinon, SUJ-09)
 */
public record FicheSujet(
        int formatFiche,
        String identifiant,
        String libelle,
        String description,
        String categorie,
        String profil,
        String icone,
        List<String> motsCles,
        CriteresSujet criteres,
        RegleSelection regleSelection) {

    /** Seule version de format acceptée. */
    public static final int FORMAT_COURANT = 1;

    public FicheSujet {
        // List.copyOf refuse les éléments null : le validateur doit pouvoir les signaler.
        motsCles = motsCles == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(motsCles));
        criteres = criteres == null ? new CriteresSujet(null, null, null, null) : criteres;
    }
}
