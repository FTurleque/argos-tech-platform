package io.argos.entites;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import io.argos.commun.Conversions;
import io.argos.commun.Jdbc;

/**
 * Signalements « hors sujet » de l'exploitant (ENT-09-S4) : un rattachement d'article à une entité jugé sans rapport. Le
 * titre de l'article signalé complète les exemples hors sujet de la règle de son média : la collecte ne garde plus un
 * article de même titre (SUJ-09) ; le média et le titre sont copiés dans le signalement. Le signalement ne porte aucune
 * donnée de compte, l'exploitant n'y est pas nommé.
 */
@ApplicationScoped
public class SignalementsEntites {

    /** Motif d'un signalement sans motif précisé. */
    public static final String MOTIF_PAR_DEFAUT = "HORS_SUJET";

    /** Titres signalés lus au plus pour un média, les plus récemment signalés d'abord. */
    static final int TITRES_MAX = 200;

    @Inject
    Jdbc jdbc;

    @Inject
    Clock horloge;

    /**
     * Enregistre le signalement du rattachement d'un article à une entité ; un rattachement déjà signalé ne l'est pas deux
     * fois, et le signalement existant est rendu.
     *
     * @return identifiant du signalement ; vide si l'article n'est pas rattaché à cette entité
     */
    public Optional<UUID> signaler(IdentifiantEntite entite, UUID article, String motif) {
        jdbc.modifier("""
                INSERT INTO entite_signalement (id, element_id, entite, media, titre, motif, signale_le)
                SELECT ?, a.element_id, a.entite, m.media, m.titre, ?, ?
                FROM entite_article a JOIN media_article m ON m.id = a.element_id
                WHERE a.element_id = ? AND a.entite = ?
                ON CONFLICT (element_id, entite) DO NOTHING
                """, Jdbc.parametres(UUID.randomUUID(), motif, Conversions.utc(horloge.instant()), article, entite.texte()));
        return jdbc.unique("SELECT id FROM entite_signalement WHERE element_id = ? AND entite = ?",
                Jdbc.parametres(article, entite.texte()), ligne -> ligne.getObject(1, UUID.class));
    }

    /**
     * Titres des articles de ce média que l'exploitant a signalés hors sujet, du plus récent signalement au plus ancien. Le
     * titre vient du signalement, qui le garde après la suppression de l'article.
     */
    List<String> titresSignales(String media) {
        return jdbc.lister("""
                SELECT titre FROM entite_signalement WHERE media = ?
                GROUP BY titre ORDER BY max(signale_le) DESC, titre LIMIT ?
                """, Jdbc.parametres(media, TITRES_MAX), ligne -> ligne.getString(1));
    }
}
