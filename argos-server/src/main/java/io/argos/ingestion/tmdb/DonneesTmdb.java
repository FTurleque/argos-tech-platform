package io.argos.ingestion.tmdb;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Ce que le client TMDB rend : des données externes non fiables, déjà bornées et nettoyées par {@link LecteurTmdb}
 * (texte brut, au plus {@value #TEXTE_MAX} caractères, identifiants numériques, listes bornées).
 */
public final class DonneesTmdb {

    /** Longueur maximale d'un texte lu. */
    public static final int TEXTE_MAX = 200;

    private DonneesTmdb() {
    }

    /** Résultat de la recherche multiple ; l'indice aide à distinguer des homonymes. */
    public record Resultat(TypeTmdb type, long id, String nom, String indice) {
    }

    /** Objet lié à un autre : la collection d'un film, une société de production. */
    public record Lien(long id, String nom) {
    }

    /** Date de sortie dans un pays ; {@code type} suit la numérotation de TMDB (1 avant-première à 6 télévision). */
    public record Sortie(String pays, int type, LocalDate date) {
    }

    /** Bande-annonce ou teaser hébergé par YouTube ou Vimeo ; le lien se construit, il ne se recopie pas. */
    public record Video(String site, String cle, String nom, Instant publieLe) {

        /** Lien externe de la vidéo, construit d'après l'hébergeur et la clé contrôlée. */
        public String lien() {
            return "Vimeo".equals(site) ? "https://vimeo.com/" + cle : "https://www.youtube.com/watch?v=" + cle;
        }
    }

    /**
     * Offre de visionnage d'une plateforme dans un pays (JustWatch via TMDB).
     *
     * @param offre FLATRATE, ADS, RENT ou BUY
     * @param lien  page de TMDB pour le pays, ou {@code null} si l'adresse reçue n'est pas de ce domaine
     */
    public record Offre(String pays, int fournisseur, String plateforme, String offre, String lien) {
    }

    /**
     * Détails d'une œuvre (film ou série) avec ses sorties, bandes-annonces et offres. Une liste {@code null} dit que la
     * réponse de TMDB n'avait pas ce bloc : l'œuvre garde alors ce qui est déjà connu, alors qu'une liste vide dit qu'il
     * n'y a plus rien.
     */
    public record Oeuvre(TypeTmdb type, long id, String titre, Lien collection, List<Lien> societes, List<Sortie> sorties,
            List<Video> videos, List<Offre> offres) {
    }

    /** Crédit d'une personne dans une œuvre. */
    public record Credit(TypeTmdb type, long id, String titre, FonctionTmdb fonction) {
    }

    /** Œuvre d'une collection ou d'une société. */
    public record OeuvreLiee(TypeTmdb type, long id, String titre) {
    }

    /** Nom d'une entité et ses autres noms. */
    public record Nom(String nom, List<String> alias) {
    }
}
