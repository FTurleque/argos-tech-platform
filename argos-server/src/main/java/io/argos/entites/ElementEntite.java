package io.argos.entites;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Élément rattaché à une entité : un événement daté, une disponibilité, une bande-annonce ou un article (ENT-05, ENT-06,
 * ENT-09). Un article n'est ici qu'une référence à l'article collecté, avec les indices de son rattachement ; sa lecture
 * revient au module qui le détient.
 *
 * @param type     nature de l'élément
 * @param id       identifiant de l'événement, ou de l'article collecté
 * @param entite   entité à laquelle l'élément est rattaché
 * @param nom      nom de cette entité
 * @param pays     code pays d'un événement ou d'une disponibilité ; {@code null} sinon
 * @param date     date d'un événement ; jour où une disponibilité a été repérée pour la première fois ; {@code null} sinon
 * @param statut   statut d'un événement ({@code ANNONCE}, {@code REPORTE}, {@code PASSE}) ; offre d'une disponibilité
 *                 ({@code FLATRATE}, {@code ADS}, {@code RENT}, {@code BUY}) ; {@code null} sinon
 * @param indices  indices du rattachement d'un article, dans l'ordre enregistré ; vide pour un événement
 * @param instant  dernière observation d'un événement ou d'une disponibilité, publication d'une bande-annonce, ou
 *                 rattachement d'un article ; pour l'article d'un média suivi, collecte de l'article
 * @param article  contenu de l'article collecté ; {@code null} pour un autre élément, ou si l'article n'est plus conservé
 * @param complement plateforme et page de TMDB d'une disponibilité, nom et lien externe d'une bande-annonce ;
 *                 {@code null} pour un autre élément
 */
public record ElementEntite(Type type, UUID id, IdentifiantEntite entite, String nom, String pays, LocalDate date,
        String statut, List<String> indices, Instant instant, ContenuArticle article, Complement complement) {

    /**
     * Ce qu'un article collecté garde d'un média : de quoi l'afficher et renvoyer à la source (ENT-08).
     *
     * @param titre       titre
     * @param extrait     extrait de texte brut, 300 caractères au plus
     * @param lien        adresse http(s) de l'article chez le média ; {@code null} si le flux n'en donne pas
     * @param rapportePar nom du média qui rapporte l'information
     */
    public record ContenuArticle(String titre, String extrait, String lien, String rapportePar) {
    }

    /**
     * Précision d'une disponibilité ou d'une bande-annonce : données externes, restituées comme texte et comme lien externe.
     *
     * @param libelle plateforme d'une disponibilité, nom d'une bande-annonce
     * @param lien    page de TMDB d'une disponibilité (peut manquer), lien de la bande-annonce chez son hébergeur
     */
    public record Complement(String libelle, String lien) {
    }

    /** Nature d'un élément. */
    public enum Type { EVENEMENT, ARTICLE, DISPONIBILITE, BANDE_ANNONCE }
}
