package io.argos.entites;

import jakarta.enterprise.context.ApplicationScoped;

import io.argos.conservation.RegleParEtapes;

/**
 * Règle de conservation des articles des médias ({@code argos.conservation.articles-medias}, DATA-0056, ENT-08) : un article
 * collecté avant la limite est supprimé, après les rattachements d'entités qui le désignent, pour qu'aucun rattachement
 * orphelin ne reste. Un article qui garde un rattachement n'est pas supprimé : le passage suivant retire d'abord le
 * rattachement. Les signalements restent : ils portent le titre signalé, qui complète les exemples hors sujet du média
 * (SUJ-09), jusqu'à la suppression de leur entité. La date retenue est celle de la collecte : un article encore présent dans un
 * flux après sa suppression est collecté de nouveau. La durée de 90 jours est une décision provisoire, en attente du porteur
 * (question Q-5 de la tranche C).
 */
@ApplicationScoped
public class ConservationArticlesMedias extends RegleParEtapes {

    /** Un lot de rattachements d'articles échus ; paramètres : limite, taille du lot. */
    static final String SUPPRESSION_RATTACHEMENTS = "DELETE FROM entite_article WHERE (element_id, entite) IN"
            + " (SELECT a.element_id, a.entite FROM entite_article a JOIN media_article m ON m.id = a.element_id"
            + " WHERE m.collecte_le < ? LIMIT ?)";

    /** Un lot d'articles échus sans rattachement ; paramètres : limite, taille du lot. */
    static final String SUPPRESSION_ARTICLES = "DELETE FROM media_article WHERE id IN"
            + " (SELECT m.id FROM media_article m WHERE m.collecte_le < ?"
            + " AND NOT EXISTS (SELECT 1 FROM entite_article a WHERE a.element_id = m.id) LIMIT ?)";

    public ConservationArticlesMedias() {
        super("articles-medias", SUPPRESSION_RATTACHEMENTS, SUPPRESSION_ARTICLES);
    }
}
