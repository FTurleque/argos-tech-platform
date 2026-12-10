package io.argos.catalog.univers;

import java.util.List;

import io.argos.catalog.ErreursFiches;
import io.argos.catalog.LectureCatalogue;

/**
 * Fiche d'un univers suivable, liste éditoriale de l'exploitant publiée dans {@code catalog/univers/<identifiant>.json}
 * (ENT-04, décision DE-2, ADR-0045).
 *
 * <p>Format version {@value #FORMAT_COURANT}. Aucune source ne fournit un identifiant fiable de « Marvel » ou de « Star
 * Wars » : la fiche liste les œuvres, collections, séries et sociétés TMDB qui le composent. Une fiche corrigée s'applique
 * à tous les abonnés de l'univers à la collecte suivante.
 *
 * @param formatFiche version du format de fiche, {@value #FORMAT_COURANT} aujourd'hui
 * @param identifiant identifiant stable de l'univers, nom du fichier sans extension ; désigne l'entité {@code univers:<identifiant>}
 * @param libelle     nom de l'univers
 * @param alias       autres noms de l'univers
 * @param membres     œuvres, collections, séries et sociétés TMDB de l'univers (au moins un)
 */
public record FicheUnivers(
        int formatFiche,
        String identifiant,
        String libelle,
        List<String> alias,
        List<Membre> membres) implements ErreursFiches.FicheDeclaree {

    /** Seule version de format acceptée. */
    public static final int FORMAT_COURANT = 1;

    public FicheUnivers {
        alias = LectureCatalogue.copie(alias);
        membres = LectureCatalogue.copie(membres);
    }

    /**
     * Entité TMDB qui compose un univers.
     *
     * @param source  source de l'identifiant : {@code tmdb-film}, {@code tmdb-collection}, {@code tmdb-serie} ou
     *                {@code tmdb-societe}
     * @param id      identifiant dans TMDB, entier positif
     * @param libelle titre ou nom du membre, que le rattachement d'un article compare au texte sans interroger TMDB
     */
    public record Membre(String source, String id, String libelle) {

        /** Forme écrite d'un identifiant d'entité, {@code <source>:<id>}. */
        public String entite() {
            return source + ":" + id;
        }
    }
}
