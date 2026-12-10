package io.argos.catalog.media;

import io.argos.catalog.ErreursFiches;

/**
 * Fiche d'un média spécialisé lu par son flux RSS ou Atom : publiée par l'exploitant dans
 * {@code catalog/medias/<identifiant>.json} (ENT-08, décision DE-3).
 *
 * <p>Format version {@value #FORMAT_COURANT}. Le flux est la seule adresse que le serveur lit : aucune page du site
 * n'est parcourue. Une fiche n'accorde aucun droit ; elle est lue à chaque collecte, une fiche corrigée s'applique donc
 * à tous les abonnés du média.
 *
 * @param formatFiche     version du format de fiche, {@value #FORMAT_COURANT} aujourd'hui
 * @param identifiant     identifiant stable du média, nom du fichier sans extension ; désigne l'entité {@code media:<identifiant>}
 * @param libelle         nom du média, cité par la mention « rapporté par »
 * @param famille         famille du média, qui range les articles d'un média suivi dans un thème (obligatoire)
 * @param flux            adresse du flux RSS ou Atom (obligatoire)
 * @param conditions      adresse des conditions d'utilisation du flux, consignées par l'exploitant
 * @param regleSelection  règle de sélection des articles du flux (facultative : sans elle, tout article est retenu)
 */
public record FicheMedia(
        int formatFiche,
        String identifiant,
        String libelle,
        FamilleMedia famille,
        String flux,
        String conditions,
        RegleMedia regleSelection) implements ErreursFiches.FicheDeclaree {

    /** Seule version de format acceptée. */
    public static final int FORMAT_COURANT = 1;

    /** Vrai si la fiche retient l'article de ce titre : toujours sans règle, selon la règle sinon. */
    public boolean retient(String titre) {
        return regleSelection == null || regleSelection.retient(titre);
    }
}
